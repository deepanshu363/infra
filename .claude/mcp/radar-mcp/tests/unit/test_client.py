"""Tests for RadarClient: retry, 401-refresh-retry, error mapping, write_guard, script-block."""

from __future__ import annotations

import httpx
import pytest
import respx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import (
    RadarAuthError,
    RadarConflictError,
    RadarNotFoundError,
    RadarProdScriptForbidden,
    RadarProdWriteRequiresConfirmation,
    RadarServerError,
    RadarValidationError,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
PROD = "https://radar.orbit.corp.entsec.com:8080/v1"


def _build_client(base_url: str, http: httpx.AsyncClient, tmp_audit) -> RadarClient:
    cfg = RadarConfig(
        base_url=base_url,
        user="svc",
        password="pw",  # type: ignore[arg-type]
        audit_log_path=tmp_audit,
    )
    auth = AuthManager(cfg, http)
    cache = RadarCache()
    audit = AuditLogger(cfg)
    return RadarClient(cfg, auth, cache, audit, http_client=http)


@pytest.mark.asyncio
async def test_get_passes_bearer_and_returns_json(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        called = router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=[{"Id": 1}]),
        )
        async with httpx.AsyncClient() as http:
            client = _build_client(QA, http, tmp_audit)
            data = await client.get("/api/Product/GetAllProducts")
            assert data == [{"Id": 1}]
        sent = called.calls.last.request
        assert sent.headers["Authorization"] == "Bearer JWT"


@pytest.mark.asyncio
async def test_retry_on_503_then_success(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        route = router.get(f"{QA}/api/X").mock(
            side_effect=[
                httpx.Response(503),
                httpx.Response(503),
                httpx.Response(200, json={"ok": True}),
            ],
        )
        async with httpx.AsyncClient() as http:
            client = _build_client(QA, http, tmp_audit)
            data = await client.get("/api/X")
            assert data == {"ok": True}
        assert route.call_count == 3


@pytest.mark.asyncio
async def test_no_retry_on_4xx(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        route = router.get(f"{QA}/api/X").mock(return_value=httpx.Response(400, json={"e": "bad"}))
        async with httpx.AsyncClient() as http:
            client = _build_client(QA, http, tmp_audit)
            with pytest.raises(RadarValidationError):
                await client.get("/api/X")
        assert route.call_count == 1


@pytest.mark.asyncio
async def test_401_triggers_refresh_and_retry_once(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "OLD", "Expiry": "2099"}),
        )
        router.get(f"{QA}/api/Membership/RefreshToken").mock(
            return_value=httpx.Response(200, json={"Token": "NEW", "Expiry": "2099"}),
        )
        route = router.get(f"{QA}/api/Y").mock(
            side_effect=[httpx.Response(401), httpx.Response(200, json={"after_refresh": True})],
        )
        async with httpx.AsyncClient() as http:
            client = _build_client(QA, http, tmp_audit)
            data = await client.get("/api/Y")
            assert data == {"after_refresh": True}
        assert route.call_count == 2


@pytest.mark.asyncio
async def test_404_maps_to_notfound(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        router.get(f"{QA}/api/Missing").mock(return_value=httpx.Response(404))
        async with httpx.AsyncClient() as http:
            client = _build_client(QA, http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await client.get("/api/Missing")


@pytest.mark.asyncio
async def test_409_maps_to_conflict(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        router.post(f"{QA}/api/Locked").mock(
            return_value=httpx.Response(409, json={"e": "BomIsLockedException"}),
        )
        async with httpx.AsyncClient() as http:
            client = _build_client(QA, http, tmp_audit)
            with pytest.raises(RadarConflictError):
                await client.post("/api/Locked", json={})


@pytest.mark.asyncio
async def test_500_with_correlation_id(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        router.get(f"{QA}/api/Boom").mock(
            return_value=httpx.Response(500, headers={"X-Correlation-Id": "abc123"}, text="boom"),
        )
        async with httpx.AsyncClient() as http:
            client = _build_client(QA, http, tmp_audit)
            with pytest.raises(RadarServerError) as ei:
                await client.get("/api/Boom")
            assert ei.value.correlation_id == "abc123"


@pytest.mark.asyncio
async def test_403_maps_to_authn(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        router.get(f"{QA}/api/Forbidden").mock(return_value=httpx.Response(403))
        async with httpx.AsyncClient() as http:
            client = _build_client(QA, http, tmp_audit)
            with pytest.raises(RadarAuthError):
                await client.get("/api/Forbidden")


@pytest.mark.asyncio
async def test_write_guard_qa_passes_without_confirm(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _build_client(QA, http, tmp_audit)
        await client.write_guard("radar_create_job", "create job foo", confirm_prod_write=False)
    # And the audit log must have a "success" record on QA.
    body = tmp_audit.read_text(encoding="utf-8")
    assert '"status":"success"' in body
    assert '"env":"qa"' in body


@pytest.mark.asyncio
async def test_write_guard_prod_blocks_without_confirm(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _build_client(PROD, http, tmp_audit)
        with pytest.raises(RadarProdWriteRequiresConfirmation) as ei:
            await client.write_guard("radar_create_job", "create job foo", confirm_prod_write=False)
    assert "create job foo" in str(ei.value)
    body = tmp_audit.read_text(encoding="utf-8")
    assert '"status":"blocked"' in body


@pytest.mark.asyncio
async def test_write_guard_prod_passes_with_confirm(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _build_client(PROD, http, tmp_audit)
        await client.write_guard("radar_create_job", "create job foo", confirm_prod_write=True)
    body = tmp_audit.read_text(encoding="utf-8")
    assert '"status":"success"' in body
    assert '"confirm_prod_write":true' in body


@pytest.mark.asyncio
async def test_assert_not_prod_script_on_prod(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _build_client(PROD, http, tmp_audit)
        with pytest.raises(RadarProdScriptForbidden):
            client.assert_not_prod_script("radar_run_script_on_server")


@pytest.mark.asyncio
async def test_assert_not_prod_script_passes_on_qa(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _build_client(QA, http, tmp_audit)
        client.assert_not_prod_script("radar_run_script_on_server")  # no raise
