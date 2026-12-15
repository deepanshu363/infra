"""Integration test gating + shared fixtures.

These tests hit a real Radar QA instance. They are skipped unless
``RADAR_INTEGRATION=1`` AND ``RADAR_BASE_URL`` contains ``-qa`` or ``-dev``.
If the env says ``RADAR_INTEGRATION=1`` but the base URL looks like PROD,
the whole session is aborted - we never want these tests to mutate PROD.
"""

from __future__ import annotations

import os
from collections.abc import AsyncIterator
from pathlib import Path

import httpx
import pytest
import pytest_asyncio

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig


def _is_qa_or_dev(url: str) -> bool:
    low = url.lower()
    return "-qa." in low or "-dev." in low or "qa-" in low


def pytest_collection_modifyitems(
    config: pytest.Config,  # noqa: ARG001
    items: list[pytest.Item],
) -> None:
    """Skip integration tests unless RADAR_INTEGRATION=1 (and not on PROD)."""
    if os.environ.get("RADAR_INTEGRATION") != "1":
        skip = pytest.mark.skip(reason="RADAR_INTEGRATION!=1; integration suite gated.")
        for item in items:
            item.add_marker(skip)
        return

    base_url = os.environ.get("RADAR_BASE_URL", "")
    if not _is_qa_or_dev(base_url):
        pytest.exit(
            f"ABORT: RADAR_INTEGRATION=1 but RADAR_BASE_URL={base_url!r} "
            f"does not look like QA/dev. Refusing to run integration tests "
            f"against a non-QA Radar.",
            returncode=3,
        )


@pytest.fixture(scope="session")
def integration_config() -> RadarConfig:
    """Build a RadarConfig from the live env vars."""
    return RadarConfig()  # type: ignore[call-arg]


@pytest_asyncio.fixture
async def integration_client(
    integration_config: RadarConfig,
    tmp_path_factory: pytest.TempPathFactory,
) -> AsyncIterator[RadarClient]:
    """A wired RadarClient pointing at the live QA Radar.

    Uses a per-test audit log path so test runs do not pollute the real
    ``.claude/state/radar-mcp-audit.log``.
    """
    audit_dir = tmp_path_factory.mktemp("radar-audit")
    # Override only the audit log path; everything else from env.
    cfg = integration_config.model_copy(update={"audit_log_path": audit_dir / "audit.log"})
    http = httpx.AsyncClient(timeout=cfg.request_timeout_sec)
    auth = AuthManager(cfg, http)
    cache = RadarCache()
    audit = AuditLogger(cfg)
    async with RadarClient(cfg, auth, cache, audit, http_client=http) as client:
        yield client
    await http.aclose()


@pytest.fixture(scope="session")
def integration_product_id() -> int | None:
    """Optional product id (e.g. proteto) for jobs-listing tests."""
    raw = os.environ.get("RADAR_INTEGRATION_PRODUCT_ID")
    return int(raw) if raw and raw.strip() else None


@pytest.fixture(scope="session")
def integration_build_record_id() -> int | None:
    """Optional recent BuildRecord id for the quality-summary test."""
    raw = os.environ.get("RADAR_INTEGRATION_BUILD_RECORD_ID")
    return int(raw) if raw and raw.strip() else None


@pytest.fixture(scope="session")
def integration_audit_marker_email() -> str:
    """Low-risk write target for the audit-log smoke test."""
    return os.environ.get(
        "RADAR_INTEGRATION_EMAIL",
        "svc-pdsval-test@trellix.com",
    )


@pytest.fixture(scope="session")
def integration_audit_log_dir(tmp_path_factory: pytest.TempPathFactory) -> Path:
    """Session-scoped audit log dir used by the audit-write check."""
    return tmp_path_factory.mktemp("radar-audit-session")
