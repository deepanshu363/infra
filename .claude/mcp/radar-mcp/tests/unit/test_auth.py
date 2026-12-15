"""Tests for AuthManager: service-first, LDAP fallback, refresh, single-flight, redaction."""

from __future__ import annotations

import asyncio
import io
import logging

import httpx
import pytest
import respx

from radar_mcp.auth import AuthManager
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarAuthError
from radar_mcp.logging_setup import configure_logging

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"


def _cfg(mode: str = "auto") -> RadarConfig:
    return RadarConfig(
        base_url=QA,
        user="svc",
        password="topsecret-PW-9342",  # type: ignore[arg-type]
        auth_mode=mode,  # type: ignore[arg-type]
    )


@pytest.mark.asyncio
async def test_service_login_succeeds_first_try() -> None:
    with respx.mock() as router:
        svc = router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200,
                json={"Token": "svc-jwt", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        ldap = router.post(f"{QA}/api/Membership/Authenticate").mock(
            return_value=httpx.Response(500),
        )
        async with httpx.AsyncClient() as http:
            mgr = AuthManager(_cfg("auto"), http)
            await mgr.login()
            assert mgr.token == "svc-jwt"
        assert svc.call_count == 1
        assert ldap.call_count == 0


@pytest.mark.asyncio
async def test_auto_falls_back_to_ldap_on_401() -> None:
    with respx.mock() as router:
        svc = router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(401),
        )
        ldap = router.post(f"{QA}/api/Membership/Authenticate").mock(
            return_value=httpx.Response(
                200,
                json={"Token": "ldap-jwt", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        async with httpx.AsyncClient() as http:
            mgr = AuthManager(_cfg("auto"), http)
            await mgr.login()
            assert mgr.token == "ldap-jwt"
        assert svc.call_count == 1
        assert ldap.call_count == 1


@pytest.mark.asyncio
async def test_service_mode_never_tries_ldap() -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(401),
        )
        ldap = router.post(f"{QA}/api/Membership/Authenticate").mock(
            return_value=httpx.Response(200, json={"Token": "x", "Expiry": "2099"}),
        )
        async with httpx.AsyncClient() as http:
            mgr = AuthManager(_cfg("service"), http)
            with pytest.raises(RadarAuthError):
                await mgr.login()
        assert ldap.call_count == 0


@pytest.mark.asyncio
async def test_ldap_mode_never_tries_service() -> None:
    with respx.mock() as router:
        svc = router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "wrong", "Expiry": "2099"}),
        )
        router.post(f"{QA}/api/Membership/Authenticate").mock(
            return_value=httpx.Response(200, json={"Token": "ldap-only", "Expiry": "2099"}),
        )
        async with httpx.AsyncClient() as http:
            mgr = AuthManager(_cfg("ldap"), http)
            await mgr.login()
            assert mgr.token == "ldap-only"
        assert svc.call_count == 0


@pytest.mark.asyncio
async def test_refresh_replaces_token() -> None:
    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(200, json={"Token": "old", "Expiry": "2099-01-01T00:00:00Z"}),
        )
        router.get(f"{QA}/api/Membership/RefreshToken").mock(
            return_value=httpx.Response(200, json={"Token": "new", "Expiry": "2099-02-01T00:00:00Z"}),
        )
        async with httpx.AsyncClient() as http:
            mgr = AuthManager(_cfg(), http)
            await mgr.login()
            assert mgr.token == "old"
            await mgr.refresh()
            assert mgr.token == "new"


@pytest.mark.asyncio
async def test_refresh_failure_falls_back_to_relogin() -> None:
    # Force the token's expiry into the refresh window so get_token triggers refresh.
    with respx.mock() as router:
        login_route = router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200,
                # 10 minutes in the future = inside the 1-hour refresh window.
                json={"Token": "soon-expires", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        refresh_route = router.get(f"{QA}/api/Membership/RefreshToken").mock(
            return_value=httpx.Response(401),
        )
        async with httpx.AsyncClient() as http:
            mgr = AuthManager(_cfg(), http)
            await mgr.login()
            # Manually nudge expiry inside the refresh window.
            from datetime import datetime, timedelta, timezone

            mgr._expiry = datetime.now(tz=timezone.utc) + timedelta(minutes=10)
            token = await mgr.get_token()
            assert token == "soon-expires"
        assert login_route.call_count == 2  # initial + relogin after refresh 401
        assert refresh_route.call_count == 1


@pytest.mark.asyncio
async def test_single_flight_login_one_request_for_many_callers() -> None:
    request_count = 0

    async def slow_login(_request: httpx.Request) -> httpx.Response:
        nonlocal request_count
        request_count += 1
        await asyncio.sleep(0.05)
        return httpx.Response(200, json={"Token": "shared", "Expiry": "2099"})

    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(side_effect=slow_login)
        async with httpx.AsyncClient() as http:
            mgr = AuthManager(_cfg(), http)
            results = await asyncio.gather(*[mgr.login() for _ in range(8)])
            assert all(r is None for r in results)
            assert mgr.token == "shared"
        assert request_count == 1


@pytest.mark.asyncio
async def test_password_and_token_never_appear_in_logs(caplog: pytest.LogCaptureFixture) -> None:
    """The shared structlog pipeline must redact passwords/JWTs."""
    # Configure structlog to write through stdlib so caplog sees it.
    sink = io.StringIO()
    handler = logging.StreamHandler(sink)
    handler.setLevel(logging.DEBUG)
    root = logging.getLogger()
    root.addHandler(handler)
    root.setLevel(logging.DEBUG)
    configure_logging("DEBUG")

    with respx.mock() as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.signaturepart",
                    "Expiry": "2099-01-01T00:00:00Z",
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            mgr = AuthManager(_cfg(), http)
            await mgr.login()

    captured = sink.getvalue() + "".join(r.getMessage() for r in caplog.records)
    assert "topsecret-PW-9342" not in captured
    assert "eyJhbGciOiJIUzI1NiJ9" not in captured
    root.removeHandler(handler)
