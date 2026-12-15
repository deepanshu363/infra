"""Tests for the radar_raw escape-hatch tool."""

from __future__ import annotations

import httpx
import pytest
import respx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarProdWriteRequiresConfirmation
from radar_mcp.tools.raw_tool import RadarRawInput, radar_raw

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


@pytest.mark.asyncio
async def test_get_passes_through(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=[{"Id": 1}]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_raw(
                client,
                RadarRawInput(method="GET", path="/api/Product/GetAllProducts"),
            )
            assert result == [{"Id": 1}]


@pytest.mark.asyncio
async def test_post_on_prod_without_confirm_raises(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{PROD}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        # Should NEVER be called - the guard fires first.
        target = router.post(f"{PROD}/api/Product/Create").mock(
            return_value=httpx.Response(200, json={"Id": 9}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_raw(
                    client,
                    RadarRawInput(method="POST", path="/api/Product/Create", body={"ShortName": "x"}),
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_post_on_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{PROD}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        router.post(f"{PROD}/api/Product/Create").mock(
            return_value=httpx.Response(200, json={"Id": 9}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            result = await radar_raw(
                client,
                RadarRawInput(
                    method="POST",
                    path="/api/Product/Create",
                    body={"ShortName": "x"},
                    confirm_prod_write=True,
                ),
            )
            assert result == {"Id": 9}
        # Audit log must show success + confirm true.
        body = tmp_audit.read_text(encoding="utf-8")
        assert '"confirm_prod_write":true' in body
        assert '"status":"success"' in body


@pytest.mark.asyncio
async def test_post_on_qa_does_not_require_confirm(tmp_audit) -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
        )
        router.post(f"{QA}/api/Product/Create").mock(
            return_value=httpx.Response(200, json={"Id": 9}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_raw(
                client,
                RadarRawInput(method="POST", path="/api/Product/Create", body={"ShortName": "x"}),
            )
            assert result == {"Id": 9}
