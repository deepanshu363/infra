"""Unit tests for the Promotion + Milestones domain tools."""

from __future__ import annotations

from typing import Any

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
)
from radar_mcp.schemas.promotion import (
    AdvancePromotionInput,
    GetPromotionsInput,
    ListMilestonesInput,
    PromoteWithNotifyInput,
)
from radar_mcp.tools.promotion_tools import (
    radar_advance_promotion,
    radar_get_promotions,
    radar_list_milestones,
    radar_promote_with_notify,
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


def _mock_auth(router: respx.MockRouter, base: str) -> None:
    router.post(f"{base}/api/Membership/AuthenticateService").mock(
        return_value=httpx.Response(
            200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
        ),
    )


# ---------------------------------------------------------------------------- #
# radar_list_milestones
# ---------------------------------------------------------------------------- #


_PROGRESSIONS_RESP = [
    {
        "BuildMileStoneId": 1,
        "BuildMilestoneName": "BUILD PASSED",
        "BuildMileStoneLevel": 30,
        "PromotionState": 20,
        "Actions": [
            {
                "Id": 1,
                "Name": "Notify",
                "Description": "send mail",
                "MinPromotionState": 1,
            },
        ],
    },
    {
        "BuildMileStoneId": 2,
        "BuildMilestoneName": "RTQA",
        "BuildMileStoneLevel": 50,
        "PromotionState": 90,
        "Actions": [],
    },
]


@pytest.mark.asyncio
async def test_list_milestones_returns_progressions_for_build(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        target = router.get(
            f"{QA}/api/Build/BuildMilestoneProgressions",
            params={"BuildRecordId": "42"},
        ).mock(return_value=httpx.Response(200, json=_PROGRESSIONS_RESP))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_list_milestones(
                client, ListMilestonesInput(build_record_id=42),
            )
        assert target.called
        assert out.build_record_id == 42
        assert [m.build_milestone_name for m in out.milestones] == [
            "BUILD PASSED",
            "RTQA",
        ]
        assert out.milestones[1].promotion_state == 90
        # Catalog Actions shape: {Id, Name, Description, MinPromotionState}.
        first = out.milestones[0]
        assert first.actions is not None
        assert first.actions[0].name == "Notify"
        assert first.actions[0].description == "send mail"
        assert first.actions[0].min_promotion_state == 1


@pytest.mark.asyncio
async def test_list_milestones_min_promotion_state_filters(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.get(
            f"{QA}/api/Build/BuildMilestoneProgressions",
            params={"BuildRecordId": "42"},
        ).mock(return_value=httpx.Response(200, json=_PROGRESSIONS_RESP))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_list_milestones(
                client,
                ListMilestonesInput(build_record_id=42, min_promotion_state=90),
            )
        assert [m.build_milestone_name for m in out.milestones] == ["RTQA"]


# ---------------------------------------------------------------------------- #
# radar_get_promotions
# ---------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_promotions_returns_history(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.get(f"{QA}/api/Build/BuildMilestoneHistory").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {
                        "BuildMilestonesRecordId": 9,
                        "BuildRecordId": 42,
                        "PreviousBuildMilestone": "BUILD KICKED OFF",
                        "NewBuildMilestone": "BUILD PASSED",
                        "Username": "svc",
                        "Comment": "smoke green",
                        "Timestamp": "2026-06-10T10:00:00Z",
                        "Actions": [
                            {
                                "Id": 1,
                                "Name": "Notify",
                                "Type": "Info",
                                "Message": "Sent",
                            },
                        ],
                    },
                ],
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_get_promotions(
                client, GetPromotionsInput(build_record_id=42),
            )
        assert out.build_record_id == 42
        assert len(out.history) == 1
        assert out.history[0].new_build_milestone == "BUILD PASSED"
        assert out.history[0].actions[0].name == "Notify"


@pytest.mark.asyncio
async def test_get_promotions_unknown_build_raises_not_found(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.get(f"{QA}/api/Build/BuildMilestoneHistory").mock(
            return_value=httpx.Response(404, json={"Error": "no such build"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_promotions(
                    client, GetPromotionsInput(build_record_id=999),
                )


# ---------------------------------------------------------------------------- #
# radar_advance_promotion
# ---------------------------------------------------------------------------- #


_ADVANCE_RESP_BODY = [
    {
        "BuildMilestonesRecordId": 12,
        "BuildRecordId": 42,
        "PreviousBuildMilestone": "BUILD KICKED OFF",
        "NewBuildMilestone": "BUILD PASSED",
        "Username": "svc",
        "Comment": "promote",
        "Timestamp": "2026-06-10T10:01:00Z",
        "Actions": [],
    },
]


@pytest.mark.asyncio
async def test_advance_promotion_qa_succeeds_without_confirm(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        target = router.post(f"{QA}/api/Build/BuildMilestone").mock(
            return_value=httpx.Response(200, json=_ADVANCE_RESP_BODY),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_advance_promotion(
                client,
                AdvancePromotionInput(
                    BuildRecordId=42,
                    BuildMilestone="BUILD PASSED",
                    Comment="promote",
                ),
            )
        assert target.called
        assert out.history[0].new_build_milestone == "BUILD PASSED"


@pytest.mark.asyncio
async def test_advance_promotion_sends_buildrecordid_and_customtag(tmp_audit) -> None:
    """Wire shape regression: body must use 'BuildRecordId' (not 'BuildRecordID')
    and 'CustomTag' must always be present (empty string when unset)."""
    import json

    captured: dict[str, Any] = {}

    def _capture(request: httpx.Request) -> httpx.Response:
        captured["body"] = json.loads(request.content)
        return httpx.Response(200, json=_ADVANCE_RESP_BODY)

    with respx.mock() as router:
        _mock_auth(router, QA)
        router.post(f"{QA}/api/Build/BuildMilestone").mock(side_effect=_capture)
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            await radar_advance_promotion(
                client,
                AdvancePromotionInput(
                    BuildRecordId=42,
                    BuildMilestone="BUILD PASSED",
                    Comment="promote",
                ),
            )
        body = captured["body"]
        assert "BuildRecordId" in body
        assert "BuildRecordID" not in body  # old wrong alias not used
        assert body["BuildRecordId"] == 42
        assert body["BuildMilestone"] == "BUILD PASSED"
        assert body["Comment"] == "promote"
        assert body["TagGithub"] is False
        # Client always sends CustomTag - empty string when not set.
        assert body["CustomTag"] == ""


@pytest.mark.asyncio
async def test_advance_promotion_prod_without_confirm_blocked(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        target = router.post(f"{PROD}/api/Build/BuildMilestone").mock(
            return_value=httpx.Response(200, json=_ADVANCE_RESP_BODY),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_advance_promotion(
                    client,
                    AdvancePromotionInput(
                        BuildRecordID=42,
                        BuildMilestone="BUILD PASSED",
                        Comment="promote",
                    ),
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_advance_promotion_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        router.post(f"{PROD}/api/Build/BuildMilestone").mock(
            return_value=httpx.Response(200, json=_ADVANCE_RESP_BODY),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            out = await radar_advance_promotion(
                client,
                AdvancePromotionInput(
                    BuildRecordId=42,
                    BuildMilestone="BUILD PASSED",
                    Comment="promote",
                ),
                confirm_prod_write=True,
            )
        assert out.history[0].build_record_id == 42
        body = tmp_audit.read_text(encoding="utf-8")
        assert '"tool_name":"radar_advance_promotion"' in body
        assert '"confirm_prod_write":true' in body


# ---------------------------------------------------------------------------- #
# radar_promote_with_notify
# ---------------------------------------------------------------------------- #


_SUB_RESP_BODY = {
    "Id": 7,
    "Name": "Milestone Change",
    "Description": "Promotion events",
    "Email": "qa@trellix.com",
}


@pytest.mark.asyncio
async def test_promote_with_notify_qa_runs_both_writes(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        adv = router.post(f"{QA}/api/Build/BuildMilestone").mock(
            return_value=httpx.Response(200, json=_ADVANCE_RESP_BODY),
        )
        sub = router.post(f"{QA}/api/Notification/Subscription").mock(
            return_value=httpx.Response(200, json=_SUB_RESP_BODY),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_promote_with_notify(
                client,
                PromoteWithNotifyInput(
                    build_record_id=42,
                    build_milestone="BUILD PASSED",
                    comment="promote",
                    product_id=5,
                    notification_id=7,
                    channel_email="qa@trellix.com",
                ),
            )
        assert adv.called
        assert sub.called
        assert out.subscription.email == "qa@trellix.com"
        assert out.history[0].new_build_milestone == "BUILD PASSED"


@pytest.mark.asyncio
async def test_promote_with_notify_handles_empty_list_subscription_response(
    tmp_audit,
) -> None:
    """The subscription POST may return [] (per client mock). Tool should
    succeed with subscription=None rather than raising ValidationError."""
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.post(f"{QA}/api/Build/BuildMilestone").mock(
            return_value=httpx.Response(200, json=_ADVANCE_RESP_BODY),
        )
        router.post(f"{QA}/api/Notification/Subscription").mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_promote_with_notify(
                client,
                PromoteWithNotifyInput(
                    build_record_id=42,
                    build_milestone="BUILD PASSED",
                    comment="promote",
                    product_id=5,
                    notification_id=7,
                    channel_email="qa@trellix.com",
                ),
            )
        assert out.subscription is None
        assert out.history[0].new_build_milestone == "BUILD PASSED"


@pytest.mark.asyncio
async def test_promote_with_notify_prod_without_confirm_blocked(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        adv = router.post(f"{PROD}/api/Build/BuildMilestone").mock(
            return_value=httpx.Response(200, json=_ADVANCE_RESP_BODY),
        )
        sub = router.post(f"{PROD}/api/Notification/Subscription").mock(
            return_value=httpx.Response(200, json=_SUB_RESP_BODY),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_promote_with_notify(
                    client,
                    PromoteWithNotifyInput(
                        build_record_id=42,
                        build_milestone="BUILD PASSED",
                        comment="promote",
                        product_id=5,
                        notification_id=7,
                        channel_email="qa@trellix.com",
                    ),
                )
        assert adv.call_count == 0
        assert sub.call_count == 0


@pytest.mark.asyncio
async def test_promote_with_notify_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        router.post(f"{PROD}/api/Build/BuildMilestone").mock(
            return_value=httpx.Response(200, json=_ADVANCE_RESP_BODY),
        )
        router.post(f"{PROD}/api/Notification/Subscription").mock(
            return_value=httpx.Response(200, json=_SUB_RESP_BODY),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            out = await radar_promote_with_notify(
                client,
                PromoteWithNotifyInput(
                    build_record_id=42,
                    build_milestone="BUILD PASSED",
                    comment="promote",
                    product_id=5,
                    notification_id=7,
                    channel_email="qa@trellix.com",
                ),
                confirm_prod_write=True,
            )
        assert out.subscription.id == 7
        body = tmp_audit.read_text(encoding="utf-8")
        # Both writes must show up as confirmed PROD writes.
        assert body.count('"tool_name":"radar_promote_with_notify"') >= 2
        assert body.count('"confirm_prod_write":true') >= 2
