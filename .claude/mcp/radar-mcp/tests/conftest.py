"""Shared test fixtures: mocked Radar + config + client builders."""

from __future__ import annotations

from collections.abc import AsyncIterator, Iterator
from pathlib import Path

import httpx
import pytest
import pytest_asyncio
import respx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig

QA_BASE = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
PROD_BASE = "https://radar.orbit.corp.entsec.com:8080/v1"


def _make_config(base_url: str, tmp_path: Path) -> RadarConfig:
    """Build a RadarConfig pointing at the given base URL + a tmp audit file."""
    return RadarConfig(
        base_url=base_url,
        user="svc-test",
        password="hunter2",  # type: ignore[arg-type]  # SecretStr coerced from str
        auth_mode="auto",
        request_timeout_sec=5,
        cache_ttl_sec=60,
        log_level="DEBUG",
        audit_log_path=tmp_path / "audit.log",
    )


@pytest.fixture
def tmp_audit(tmp_path: Path) -> Path:
    """Path to a not-yet-created audit log file in a tmp dir."""
    return tmp_path / "audit.log"


@pytest.fixture
def config_qa(tmp_path: Path) -> RadarConfig:
    """RadarConfig for QA."""
    return _make_config(QA_BASE, tmp_path)


@pytest.fixture
def config_prod(tmp_path: Path) -> RadarConfig:
    """RadarConfig for PROD."""
    return _make_config(PROD_BASE, tmp_path)


@pytest.fixture
def mock_radar() -> Iterator[respx.MockRouter]:
    """respx mock router with the four standard auth/catalog routes set up.

    Routes are matched per-base-url so both QA and PROD fixtures work.
    """
    with respx.mock(assert_all_called=False) as router:
        for base in (QA_BASE, PROD_BASE):
            router.post(f"{base}/api/Membership/AuthenticateService").mock(
                return_value=httpx.Response(
                    200,
                    json={"Token": "svc-jwt-token", "Expiry": "2099-01-01T00:00:00Z"},
                ),
            )
            router.post(f"{base}/api/Membership/Authenticate").mock(
                return_value=httpx.Response(401, json={"Error": "ldap mocked off"}),
            )
            router.get(f"{base}/api/Membership/RefreshToken").mock(
                return_value=httpx.Response(
                    200,
                    json={"Token": "refreshed-jwt-token", "Expiry": "2099-01-01T00:00:00Z"},
                ),
            )
            router.get(f"{base}/api/Product/GetAllProducts").mock(
                return_value=httpx.Response(200, json=[]),
            )
            router.get(f"{base}/api/User/GetUsername").mock(
                return_value=httpx.Response(200, json="svc-test"),
            )
        yield router


@pytest_asyncio.fixture
async def client_qa(
    config_qa: RadarConfig,
    mock_radar: respx.MockRouter,  # noqa: ARG001
) -> AsyncIterator[RadarClient]:
    """A wired-up RadarClient targeting QA, sharing the mock httpx transport."""
    http = httpx.AsyncClient(timeout=config_qa.request_timeout_sec)
    auth = AuthManager(config_qa, http)
    cache = RadarCache()
    audit = AuditLogger(config_qa)
    async with RadarClient(config_qa, auth, cache, audit, http_client=http) as client:
        yield client
    await http.aclose()


@pytest_asyncio.fixture
async def client_prod(
    config_prod: RadarConfig,
    mock_radar: respx.MockRouter,  # noqa: ARG001
) -> AsyncIterator[RadarClient]:
    """A wired-up RadarClient targeting PROD, sharing the mock httpx transport."""
    http = httpx.AsyncClient(timeout=config_prod.request_timeout_sec)
    auth = AuthManager(config_prod, http)
    cache = RadarCache()
    audit = AuditLogger(config_prod)
    async with RadarClient(config_prod, auth, cache, audit, http_client=http) as client:
        yield client
    await http.aclose()
