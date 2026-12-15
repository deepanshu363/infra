"""Tests for the auth + permissions MCP tools.

All six tools are read-only: there is no write_guard path, no PROD-banned
script path. The tests therefore focus on:

* happy-path response shaping (pydantic validation),
* 404 + 5xx error mapping for raw-data tools,
* cache reuse for ``radar_permissions`` (second call doesn't re-hit Radar),
* the decision matrix for ``radar_check_permission`` (ROOT / global / product /
  denied-with-product / denied-without-product).
"""

from __future__ import annotations

import httpx
import pytest
import respx

from radar_mcp.errors import RadarNotFoundError, RadarServerError
from radar_mcp.schemas.permissions import CheckPermissionInput
from radar_mcp.tools.permissions_tools import (
    radar_check_permission,
    radar_get_my_product_access,
    radar_health,
    radar_list_groups,
    radar_permissions,
    radar_whoami,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"


# --------------------------------------------------------------------------- #
# Shared fixtures: a realistic LoggedInUserPermissions payload.
# --------------------------------------------------------------------------- #
_PERMS_ROOT = {
    "isRoot": True,
    "global": [],
    "productGroups": [],
}

_PERMS_NON_ROOT = {
    "isRoot": False,
    "global": [
        "buildcontroller/buildrecord",
        "membershipcontroller/users",
    ],
    "productGroups": [
        {
            "name": "PRODUCT ADMIN",
            "permissions": [
                "membershipcontroller/adduserstoproduct",
                "membershipcontroller/updateproductgroupuser",
            ],
            "productIds": [42, 99],
        },
        {
            "name": "PRODUCT WRITE",
            "permissions": [
                "buildcontroller/buildmilestone",
                "bomcontroller/bom",
            ],
            "productIds": [42],
        },
    ],
}

_GROUPS_RESP = {
    "UserGroups": [
        {
            "id": 1,
            "name": "ROOT",
            "restricted": True,
            "permissions": 117,
            "users": 4,
        },
        {
            "id": 2,
            "name": "GLOBAL PRODUCT WRITE",
            "restricted": True,
            "permissions": 15,
            "users": 12,
        },
    ],
    "ProductGroups": [
        {
            "id": 10,
            "name": "PRODUCT ADMIN",
            "restricted": True,
            "permissions": 42,
            "users": 88,
        },
        {
            "id": 11,
            "name": "PRODUCT WRITE",
            "restricted": True,
            "permissions": 39,
            "users": 314,
        },
    ],
}


# --------------------------------------------------------------------------- #
# radar_whoami
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_whoami_happy_path(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    result = await radar_whoami(client_qa)
    assert result.is_root is False
    assert result.env == "qa"
    assert result.user_label == "svc-test"
    assert result.global_permission_count == 2
    assert result.product_group_count == 2
    # Token was fetched (auth fixture mocks it) so expiry should be populated.
    assert result.token_expires_at is not None


@pytest.mark.asyncio
async def test_whoami_root_user(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_ROOT),
    )
    result = await radar_whoami(client_qa)
    assert result.is_root is True
    assert result.global_permission_count == 0


# --------------------------------------------------------------------------- #
# radar_permissions (incl. cache reuse)
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_permissions_happy_and_cached(client_qa, mock_radar) -> None:
    route = mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    first = await radar_permissions(client_qa)
    second = await radar_permissions(client_qa)
    assert first.is_root is False
    assert len(first.global_permissions) == 2
    assert first.product_groups[0].name == "PRODUCT ADMIN"
    assert first.product_groups[0].product_ids == [42, 99]
    # Cached: only one Radar round-trip even though we asked twice.
    assert route.call_count == 1
    # Same value (cache returns the same parsed dict-wrapped object).
    assert second.model_dump() == first.model_dump()


@pytest.mark.asyncio
async def test_permissions_404_raises(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(404, json={"Error": "no user"}),
    )
    with pytest.raises(RadarNotFoundError):
        await radar_permissions(client_qa)


# --------------------------------------------------------------------------- #
# radar_health
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_health_ok(client_qa, mock_radar) -> None:
    # The /User/GetUsername route in conftest already returns 200 "svc-test".
    result = await radar_health(client_qa)
    assert result.ok is True
    assert result.env == "qa"
    assert result.probe_path == "/api/User/GetUsername"
    assert result.detail == "reachable"


@pytest.mark.asyncio
async def test_health_swallows_errors(client_qa, mock_radar) -> None:
    # Override the default 200 with a 500 to prove health never throws.
    mock_radar.get(f"{QA}/api/User/GetUsername").mock(
        return_value=httpx.Response(500, json={"Error": "DB down"}),
    )
    result = await radar_health(client_qa)
    assert result.ok is False
    assert "RadarServerError" in result.detail
    # And nothing leaked as an exception - sanity:
    assert isinstance(result.detail, str)


@pytest.mark.asyncio
async def test_health_does_not_send_limit_param(client_qa, mock_radar) -> None:
    """Regression: validation found the old probe sent a no-op ?limit=1 to
    /Product/GetAllProducts that the ASP.NET signature silently dropped while
    loading the full catalog. The new probe sends no query string at all."""
    route = mock_radar.get(f"{QA}/api/User/GetUsername").mock(
        return_value=httpx.Response(200, json="svc-test"),
    )
    result = await radar_health(client_qa)
    assert result.ok is True
    assert route.called
    sent = route.calls.last.request
    assert sent.url.query == b"", (
        f"health probe must not append query params; got {sent.url.query!r}"
    )


# --------------------------------------------------------------------------- #
# radar_list_groups
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_list_groups_happy(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/Groups").mock(
        return_value=httpx.Response(200, json=_GROUPS_RESP),
    )
    result = await radar_list_groups(client_qa)
    assert len(result.user_groups) == 2
    assert result.user_groups[0].name == "ROOT"
    assert result.user_groups[0].restricted is True
    assert result.user_groups[0].permissions == 117
    assert len(result.product_groups) == 2
    assert result.product_groups[1].name == "PRODUCT WRITE"


@pytest.mark.asyncio
async def test_list_groups_server_error(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/Groups").mock(
        return_value=httpx.Response(500, json={"Error": "boom"}),
    )
    with pytest.raises(RadarServerError):
        await radar_list_groups(client_qa)


# --------------------------------------------------------------------------- #
# radar_get_my_product_access
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_my_product_access_rolls_up(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    result = await radar_get_my_product_access(client_qa)
    assert result.is_root is False
    # 2 products under PRODUCT ADMIN + 1 product under PRODUCT WRITE = 3 entries.
    assert len(result.entries) == 3
    by_pid = {(e.product_id, e.group_name) for e in result.entries}
    assert (42, "PRODUCT ADMIN") in by_pid
    assert (99, "PRODUCT ADMIN") in by_pid
    assert (42, "PRODUCT WRITE") in by_pid


@pytest.mark.asyncio
async def test_my_product_access_root_no_explicit_bindings(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_ROOT),
    )
    result = await radar_get_my_product_access(client_qa)
    assert result.is_root is True
    assert result.entries == []


# --------------------------------------------------------------------------- #
# radar_check_permission - decision matrix
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_check_permission_root_bypass(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_ROOT),
    )
    result = await radar_check_permission(
        client_qa,
        CheckPermissionInput(permission="anything/at-all"),
    )
    assert result.allowed is True
    assert result.via_path == "ROOT"


@pytest.mark.asyncio
async def test_check_permission_global_hit(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    result = await radar_check_permission(
        client_qa,
        CheckPermissionInput(permission="BuildController/BuildRecord"),
    )
    assert result.allowed is True
    assert result.via_path == "global"
    # Validation finding: when no product_id is supplied the global-only
    # decision is advisory only - the reason must surface the [ProductAction]
    # caveat so callers don't trust an `allowed=True` that the backend may
    # still deny at runtime.
    assert "[ProductAction]" in result.reason
    assert "product_id" in result.reason


@pytest.mark.asyncio
async def test_check_permission_global_hit_with_product_id_no_caveat(
    client_qa, mock_radar,
) -> None:
    """If the caller supplies product_id, the global-only verdict is reliable
    enough that we drop the [ProductAction] caveat from the reason text."""
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    result = await radar_check_permission(
        client_qa,
        CheckPermissionInput(
            permission="BuildController/BuildRecord",
            product_id=42,
        ),
    )
    assert result.allowed is True
    assert result.via_path == "global"
    assert "[ProductAction]" not in result.reason


@pytest.mark.asyncio
async def test_check_permission_product_hit(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    result = await radar_check_permission(
        client_qa,
        CheckPermissionInput(
            permission="membershipcontroller/adduserstoproduct",
            product_id=42,
        ),
    )
    assert result.allowed is True
    assert result.via_path == "product"
    assert result.via_group == "PRODUCT ADMIN"


@pytest.mark.asyncio
async def test_check_permission_wrong_product(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    result = await radar_check_permission(
        client_qa,
        CheckPermissionInput(
            permission="membershipcontroller/adduserstoproduct",
            product_id=1234,
        ),
    )
    assert result.allowed is False
    assert result.via_path == "none"
    assert "PRODUCT ADMIN" in result.reason
    assert "1234" in result.reason


@pytest.mark.asyncio
async def test_check_permission_no_product_id_with_pg_perm(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    result = await radar_check_permission(
        client_qa,
        CheckPermissionInput(permission="bomcontroller/bom"),
    )
    # Held via PRODUCT WRITE but caller didn't supply product_id.
    assert result.allowed is False
    assert "no product_id was supplied" in result.reason


@pytest.mark.asyncio
async def test_check_permission_total_miss(client_qa, mock_radar) -> None:
    mock_radar.get(f"{QA}/api/Membership/LoggedInUserPermissions").mock(
        return_value=httpx.Response(200, json=_PERMS_NON_ROOT),
    )
    result = await radar_check_permission(
        client_qa,
        CheckPermissionInput(
            permission="nonexistentcontroller/donothing",
            product_id=42,
        ),
    )
    assert result.allowed is False
    assert result.via_path == "none"
    assert "not held" in result.reason
