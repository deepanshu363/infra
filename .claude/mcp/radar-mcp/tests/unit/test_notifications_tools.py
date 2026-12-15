"""Tests for the notifications + events tools."""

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
    RadarNotFoundError,
    RadarProdWriteRequiresConfirmation,
    RadarValidationError,
)
from radar_mcp.schemas.notifications import (
    GetRecentNotificationsInput,
    SendNotificationInput,
    SubscribeToEventInput,
)
from radar_mcp.tools.notifications_tools import (
    radar_get_recent_notifications,
    radar_send_notification,
    radar_subscribe_to_event,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
PROD = "https://radar.orbit.corp.entsec.com:8080/v1"


def _client(base_url: str, http: httpx.AsyncClient, audit_path) -> RadarClient:
    cfg = RadarConfig(
        base_url=base_url,
        user="svc",
        password="pw",  # type: ignore[arg-type]
        audit_log_path=audit_path,
    )
    auth = AuthManager(cfg, http)
    return RadarClient(cfg, auth, RadarCache(), AuditLogger(cfg), http_client=http)


def _auth_mock(router: respx.MockRouter, base: str) -> None:
    router.post(f"{base}/api/Membership/AuthenticateService").mock(
        return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
    )


# ---------------------------------------------------------------- get_recent #


@pytest.mark.asyncio
async def test_get_recent_notifications_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Notification/Subscriptions").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {"Id": 1, "Name": "Milestone Change", "Description": "d1", "Email": "a@trellix.com"},
                    {"Id": 2, "Name": "Trigger Job Failure", "Description": "d2", "Email": None},
                ],
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_get_recent_notifications(
                client, GetRecentNotificationsInput(product_id=42, limit=20),
            )
        assert out.product_id == 42
        assert len(out.notifications) == 2
        assert out.notifications[0].name == "Milestone Change"
        assert out.notifications[0].email == "a@trellix.com"
        assert out.notifications[1].email is None


@pytest.mark.asyncio
async def test_get_recent_notifications_404_raises_not_found(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Notification/Subscriptions").mock(
            return_value=httpx.Response(404, json={"Error": "not found"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_recent_notifications(
                    client, GetRecentNotificationsInput(product_id=999),
                )


@pytest.mark.asyncio
async def test_get_recent_notifications_limit_caps_rows(tmp_audit) -> None:
    rows = [{"Id": i, "Name": f"n{i}", "Email": None} for i in range(50)]
    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Notification/Subscriptions").mock(
            return_value=httpx.Response(200, json=rows),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_get_recent_notifications(
                client, GetRecentNotificationsInput(product_id=1, limit=5),
            )
        assert len(out.notifications) == 5


# ----------------------------------------------------------------- send #


@pytest.mark.asyncio
async def test_send_notification_qa_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Notification/Subscriptions").mock(
            return_value=httpx.Response(
                200,
                json=[{"Id": 7, "Name": "Milestone Change", "Email": None}],
            ),
        )
        target = router.post(f"{QA}/api/Notification/Subscription").mock(
            return_value=httpx.Response(
                200,
                json={"Id": 7, "Name": "Milestone Change", "Email": "qa@trellix.com"},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_send_notification(
                client,
                SendNotificationInput(
                    product_id=42,
                    notification_name="Milestone Change",
                    email="qa@trellix.com",
                ),
            )
        assert target.called
        assert out.subscribed is True
        assert out.notification_id == 7
        assert out.email == "qa@trellix.com"


@pytest.mark.asyncio
async def test_send_notification_prod_without_confirm_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_mock(router, PROD)
        target = router.post(f"{PROD}/api/Notification/Subscription").mock(
            return_value=httpx.Response(200, json={}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_send_notification(
                    client,
                    SendNotificationInput(
                        product_id=1,
                        notification_name="Milestone Change",
                        email="x@trellix.com",
                    ),
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_send_notification_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_mock(router, PROD)
        router.get(f"{PROD}/api/Notification/Subscriptions").mock(
            return_value=httpx.Response(
                200, json=[{"Id": 3, "Name": "Milestone Change", "Email": None}],
            ),
        )
        router.post(f"{PROD}/api/Notification/Subscription").mock(
            return_value=httpx.Response(
                200, json={"Id": 3, "Name": "Milestone Change", "Email": "p@trellix.com"},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            out = await radar_send_notification(
                client,
                SendNotificationInput(
                    product_id=1,
                    notification_name="Milestone Change",
                    email="p@trellix.com",
                ),
                confirm_prod_write=True,
            )
        assert out.notification_id == 3
        body = tmp_audit.read_text(encoding="utf-8")
        assert '"confirm_prod_write":true' in body
        assert '"status":"success"' in body


@pytest.mark.asyncio
async def test_send_notification_unsupported_channel_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_mock(router, QA)
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarValidationError):
                await radar_send_notification(
                    client,
                    SendNotificationInput(
                        product_id=1,
                        notification_name="Milestone Change",
                        email="x@trellix.com",
                        channel="slack",
                    ),
                )


@pytest.mark.asyncio
async def test_send_notification_unknown_name_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Notification/Subscriptions").mock(
            return_value=httpx.Response(
                200, json=[{"Id": 1, "Name": "Milestone Change", "Email": None}],
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarValidationError):
                await radar_send_notification(
                    client,
                    SendNotificationInput(
                        product_id=1,
                        notification_name="Nonexistent",
                        email="x@trellix.com",
                    ),
                )


# ----------------------------------------------------------------- subscribe #


@pytest.mark.asyncio
async def test_subscribe_to_event_detects_change(tmp_audit) -> None:
    """Baseline returns one row; next poll returns a NEW row -> event emitted.

    Uses the ACTUAL server shape (BuildMilestonesRecordId,
    PreviousBuildMilestone string name, NewBuildMilestone string name).
    """
    calls = {"n": 0}

    def history_responder(_request: httpx.Request) -> httpx.Response:
        calls["n"] += 1
        if calls["n"] == 1:
            # baseline
            return httpx.Response(
                200,
                json=[
                    {
                        "BuildMilestonesRecordId": 100,
                        "BuildRecordId": 555,
                        "Timestamp": "2026-01-01T00:00:00Z",
                        "PreviousBuildMilestone": None,
                        "NewBuildMilestone": "Built",
                        "Username": "svc",
                        "Actions": [],
                    },
                ],
            )
        # subsequent poll: new milestone row appears
        return httpx.Response(
            200,
            json=[
                {
                    "BuildMilestonesRecordId": 100,
                    "BuildRecordId": 555,
                    "Timestamp": "2026-01-01T00:00:00Z",
                    "PreviousBuildMilestone": None,
                    "NewBuildMilestone": "Built",
                    "Username": "svc",
                    "Actions": [],
                },
                {
                    "BuildMilestonesRecordId": 101,
                    "BuildRecordId": 555,
                    "Timestamp": "2026-01-01T00:01:00Z",
                    "PreviousBuildMilestone": "Built",
                    "NewBuildMilestone": "Tested",
                    "Username": "svc",
                    "Comment": "ok",
                    "Actions": [{"Name": "Notify"}],
                },
            ],
        )

    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Build/BuildMilestoneHistory").mock(side_effect=history_responder)
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_subscribe_to_event(
                client,
                SubscribeToEventInput(
                    build_record_id=555,
                    timeout_sec=5,
                    poll_interval_sec=1,
                ),
            )
        assert out.timed_out is False
        assert out.change is not None
        assert out.change.new_milestone_name == "Tested"
        assert out.change.previous_milestone_name == "Built"
        # *_milestone_id always None - server doesn't expose them on history rows.
        assert out.change.new_milestone_id is None
        assert out.change.previous_milestone_id is None
        assert out.change.actions == [{"Name": "Notify"}]


@pytest.mark.asyncio
async def test_subscribe_to_event_times_out(tmp_audit) -> None:
    """History never changes -> timeout returned with change=None."""
    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Build/BuildMilestoneHistory").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {
                        "BuildMilestonesRecordId": 100,
                        "BuildRecordId": 555,
                        "Timestamp": "2026-01-01T00:00:00Z",
                        "PreviousBuildMilestone": None,
                        "NewBuildMilestone": "Built",
                        "Actions": [],
                    },
                ],
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_subscribe_to_event(
                client,
                SubscribeToEventInput(
                    build_record_id=555,
                    timeout_sec=2,
                    poll_interval_sec=1,
                ),
            )
        assert out.timed_out is True
        assert out.change is None
        assert out.elapsed_sec >= 2


@pytest.mark.asyncio
async def test_subscribe_to_event_uses_pascalcase_query_key(tmp_audit) -> None:
    """Wire shape regression: query param key must be 'BuildRecordId' (matching
    radar-client), not 'buildRecordId'. Also covers _row_signature using
    'BuildMilestonesRecordId' (canonical row id) rather than 'Id'."""
    captured_params: list[dict[str, str]] = []

    def history_responder(request: httpx.Request) -> httpx.Response:
        captured_params.append(dict(request.url.params))
        # Two rows with same Timestamp but different BuildMilestonesRecordId -
        # without the correct id key the signatures would collide.
        if len(captured_params) == 1:
            return httpx.Response(
                200,
                json=[
                    {
                        "BuildMilestonesRecordId": 200,
                        "BuildRecordId": 777,
                        "Timestamp": "2026-01-01T00:00:00Z",
                        "PreviousBuildMilestone": None,
                        "NewBuildMilestone": "Built",
                        "Actions": [],
                    },
                ],
            )
        return httpx.Response(
            200,
            json=[
                {
                    "BuildMilestonesRecordId": 200,
                    "BuildRecordId": 777,
                    "Timestamp": "2026-01-01T00:00:00Z",
                    "PreviousBuildMilestone": None,
                    "NewBuildMilestone": "Built",
                    "Actions": [],
                },
                {
                    "BuildMilestonesRecordId": 201,
                    "BuildRecordId": 777,
                    "Timestamp": "2026-01-01T00:00:00Z",  # same ts on purpose
                    "PreviousBuildMilestone": "Built",
                    "NewBuildMilestone": "Tested",
                    "Actions": [],
                },
            ],
        )

    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Build/BuildMilestoneHistory").mock(
            side_effect=history_responder,
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_subscribe_to_event(
                client,
                SubscribeToEventInput(
                    build_record_id=777,
                    timeout_sec=5,
                    poll_interval_sec=1,
                ),
            )
        # The first captured query param dict is the baseline call.
        assert captured_params, "no requests captured"
        for params in captured_params:
            assert "BuildRecordId" in params
            assert "buildRecordId" not in params
            assert params["BuildRecordId"] == "777"
        # New milestone row was detected even though it shared the timestamp.
        assert out.change is not None
        assert out.change.new_milestone_name == "Tested"


@pytest.mark.asyncio
async def test_subscribe_to_event_404_raises_not_found(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_mock(router, QA)
        router.get(f"{QA}/api/Build/BuildMilestoneHistory").mock(
            return_value=httpx.Response(404, json={"Error": "no such build"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_subscribe_to_event(
                    client,
                    SubscribeToEventInput(
                        build_record_id=999,
                        timeout_sec=2,
                        poll_interval_sec=1,
                    ),
                )
