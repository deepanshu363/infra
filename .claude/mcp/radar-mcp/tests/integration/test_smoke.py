"""Live smoke tests against a real Radar QA instance.

Gated by ``tests/integration/conftest.py``; see its docstring for the gate.

These tests are intentionally conservative:
* Reads are always safe to run.
* The audit-log test exercises a low-risk write (``radar_send_notification``)
  on QA only; the conftest aborts the session if the base URL looks like PROD.
"""

from __future__ import annotations

import json
from pathlib import Path
from typing import TYPE_CHECKING

import httpx
import pytest

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.schemas.buildsystem_jobs import ListJobsInput, SearchJobsInput
from radar_mcp.tools.buildsystem_jobs_tools import (
    radar_list_jobs,
    radar_search_jobs,
)
from radar_mcp.tools.buildsystem_tools import radar_list_products
from radar_mcp.tools.notifications_tools import radar_send_notification
from radar_mcp.tools.permissions_tools import radar_whoami
from radar_mcp.tools.tests_tools import radar_get_full_quality_summary

if TYPE_CHECKING:
    from radar_mcp.config import RadarConfig

# A known QA Jenkins URL we resolve against - product=proteto, job=Artifactory_Test.
DEMO_JENKINS_PRODUCT_SHORT = "proteto"
DEMO_JENKINS_JOB_NAME = "Artifactory_Test"


@pytest.mark.asyncio
async def test_whoami(integration_client: RadarClient) -> None:
    """Auth + identity round-trip works."""
    result = await radar_whoami(integration_client)
    # WhoAmI carries at least a username; exact field name is the schema's.
    payload = result.model_dump()
    assert payload, "whoami returned empty payload"
    # Find some username-shaped key.
    user_value = (
        payload.get("user")
        or payload.get("username")
        or payload.get("user_name")
        or payload.get("login")
    )
    assert user_value, f"whoami payload missing user field: {payload!r}"


@pytest.mark.asyncio
async def test_list_products_returns_some(integration_client: RadarClient) -> None:
    """Catalog read returns at least one product."""
    products = await radar_list_products(integration_client)
    assert len(products.products) > 0, "QA Radar should have at least one product"


@pytest.mark.asyncio
async def test_resolve_jenkinsfile_known_qa_job(
    integration_client: RadarClient,
) -> None:
    """Resolve product=proteto, job=Artifactory_Test to SCM info.

    Mirrors the resolve-Jenkinsfile flow the README documents. We don't
    assert specific repo names since they may drift; we assert the SCM
    fields are populated.
    """
    products = await radar_list_products(integration_client)
    matches = [
        p for p in products.products
        if (p.short_name or "").lower() == DEMO_JENKINS_PRODUCT_SHORT
    ]
    if not matches:
        pytest.skip(
            f"product short_name={DEMO_JENKINS_PRODUCT_SHORT!r} not present "
            "on this QA Radar; skip",
        )
    product = matches[0]

    jobs = await radar_search_jobs(
        integration_client,
        SearchJobsInput(
            product_id=product.id,
            pattern=f"^{DEMO_JENKINS_JOB_NAME}$",
            fields=["name"],
        ),
    )
    if not jobs.jobs:
        pytest.skip(
            f"job name={DEMO_JENKINS_JOB_NAME!r} not present under "
            f"product_id={product.id}; skip",
        )
    job = jobs.jobs[0]
    assert getattr(job, "scm_script_path", None), (
        "expected scm_script_path on the resolved job"
    )
    # repo_owner / repo_name should be present for a multibranch GHE job
    assert getattr(job, "repo_owner", None), "expected repo_owner"
    assert getattr(job, "repo_name", None), "expected repo_name"


@pytest.mark.asyncio
async def test_list_jobs_for_known_product(
    integration_client: RadarClient,
    integration_product_id: int | None,
) -> None:
    """list_jobs returns the cached job list for a known product."""
    if integration_product_id is None:
        pytest.skip("set RADAR_INTEGRATION_PRODUCT_ID to enable this test")
    jobs = await radar_list_jobs(
        integration_client, ListJobsInput(product_id=integration_product_id),
    )
    assert isinstance(jobs.jobs, list)
    # We don't assert >0 (some products may have no jobs); just shape.


@pytest.mark.asyncio
async def test_full_quality_summary_against_known_build(
    integration_client: RadarClient,
    integration_build_record_id: int | None,
) -> None:
    """get_full_quality_summary aggregates the five quality surfaces."""
    if integration_build_record_id is None:
        pytest.skip(
            "set RADAR_INTEGRATION_BUILD_RECORD_ID to enable this test",
        )
    # Import lazily so the schema import doesn't fail collection if the
    # tests module layout shifts in the future.
    from radar_mcp.schemas.tests import BuildRecordIdInput  # noqa: PLC0415

    summary = await radar_get_full_quality_summary(
        integration_client,
        BuildRecordIdInput(build_record_id=integration_build_record_id),
    )
    # We assert it returned a model, not specific values (data drifts).
    assert summary is not None
    # If the schema exposes a model_dump, the result should be a dict.
    if hasattr(summary, "model_dump"):
        body = summary.model_dump()
        assert isinstance(body, dict)


@pytest.mark.asyncio
async def test_audit_log_written_after_qa_write(
    integration_config: RadarConfig,
    integration_audit_log_dir: Path,
    integration_audit_marker_email: str,
) -> None:
    """A QA write (send_notification) appends one line to the audit log.

    Uses an isolated audit log path so the test does not touch the real
    ``.claude/state/radar-mcp-audit.log`` and so we can read exactly the
    line this test wrote.
    """
    audit_path = integration_audit_log_dir / "audit.log"
    cfg = integration_config.model_copy(update={"audit_log_path": audit_path})
    # QA-only guard - belt and braces, conftest already enforces this.
    if cfg.env != "qa":
        pytest.skip(f"env={cfg.env}; refuse to write on non-QA")

    http = httpx.AsyncClient(timeout=cfg.request_timeout_sec)
    auth = AuthManager(cfg, http)
    cache = RadarCache()
    audit = AuditLogger(cfg)
    try:
        async with RadarClient(cfg, auth, cache, audit, http_client=http) as client:
            # Find any product we can target.
            products = await radar_list_products(client)
            if not products.products:
                pytest.skip("no products on QA to target")
            product = products.products[0]

            from radar_mcp.schemas.notifications import SendNotificationInput  # noqa: PLC0415

            try:
                await radar_send_notification(
                    client,
                    SendNotificationInput(
                        product_id=product.id,
                        email=integration_audit_marker_email,
                        channel="email",
                    ),
                    confirm_prod_write=False,  # ignored on QA
                )
            except Exception as exc:  # noqa: BLE001 - tolerate validation errors
                # Even if Radar rejects the model (e.g. invalid channel for
                # this product), the write_guard ran first and audit was
                # appended. That's what we're testing.
                _ = exc
    finally:
        await http.aclose()

    assert audit_path.exists(), f"audit log not created at {audit_path}"
    lines = [ln for ln in audit_path.read_text(encoding="utf-8").splitlines() if ln.strip()]
    assert lines, "audit log is empty after a QA write"
    record = json.loads(lines[-1])
    assert record["tool_name"] == "radar_send_notification"
    assert record["env"] == "qa"
    assert record["status"] in {"success", "fail"}  # either is fine - guard ran
    assert record["confirm_prod_write"] == "n/a"
