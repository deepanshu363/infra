"""End-to-end smoke check for the Radar MCP without going through MCP.

Loads ``RADAR_BASE_URL`` / ``RADAR_USER`` / ``RADAR_PASSWORD`` from env,
constructs the same dependency graph ``server.serve()`` builds, and runs:

1. ``radar_whoami`` - confirm auth round-trip.
2. ``radar_list_products`` - confirm catalog read + caching path.
3. Resolve a known QA Jenkins URL to its SCM coordinates.

This is the script the install flow points at to verify creds + connectivity
before you commit to the MCP integration. It is not part of the installable
package; run it with ``uv run python scripts/quickstart.py``.

The third step mimics the Wave-C ``radar_resolve_jenkinsfile`` composite by
chaining primitives directly. Once that tool ships, this script will switch
to a single call.
"""

from __future__ import annotations

import asyncio
import json
import os
import sys
from typing import Any

import httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarError
from radar_mcp.tools.buildsystem_jobs_tools import (
    radar_list_jobs,
    radar_search_jobs,
)
from radar_mcp.tools.buildsystem_tools import (
    radar_list_products,
    radar_search_products,
)
from radar_mcp.tools.permissions_tools import radar_whoami
from radar_mcp.schemas.buildsystem_jobs import ListJobsInput, SearchJobsInput
from radar_mcp.schemas.buildsystem import SearchProductsInput

# A known QA Jenkins URL we can resolve. Picked because the path is stable
# (product=proteto, folder=ProTeTo/GeneralTesting, job=Artifactory_Test).
DEMO_JENKINS_URL = (
    "https://jenkins-qa.orbit.corp.entsec.com/"
    "product/proteto/job/ProTeTo/job/GeneralTesting/job/Artifactory_Test"
)


def _pretty(label: str, payload: Any) -> None:
    """Print a section header and the payload as indented JSON."""
    print(f"\n=== {label} ===")
    try:
        text = (
            payload.model_dump_json(indent=2)
            if hasattr(payload, "model_dump_json")
            else json.dumps(payload, indent=2, default=str)
        )
    except Exception:  # noqa: BLE001 - fallback to repr
        text = repr(payload)
    print(text)


def _build_config() -> RadarConfig:
    """Construct a RadarConfig from env, exiting with a clear message on miss."""
    missing = [v for v in ("RADAR_BASE_URL", "RADAR_USER", "RADAR_PASSWORD") if not os.environ.get(v)]
    if missing:
        sys.stderr.write(
            "quickstart: missing env vars: " + ", ".join(missing) + "\n"
            "  set them and retry, e.g.:\n"
            '    $env:RADAR_BASE_URL = "https://radar-qa.orbit.corp.entsec.com:8080/v1"\n'
            '    $env:RADAR_USER     = "svc-pdsval-test"\n'
            '    $env:RADAR_PASSWORD = "<from vault>"\n',
        )
        sys.exit(2)
    # The standard pydantic-settings loader.
    return RadarConfig()  # type: ignore[call-arg]


def _extract_product_short_name(jenkins_url: str) -> str | None:
    """Parse ``/product/<short_name>/...`` out of a Jenkins URL.

    Returns None if the URL does not match the Orbit pattern.
    """
    parts = jenkins_url.split("/product/", 1)
    if len(parts) != 2:
        return None
    tail = parts[1]
    return tail.split("/", 1)[0] or None


def _extract_job_leaf_name(jenkins_url: str) -> str | None:
    """Parse the final ``/job/<name>`` segment, URL-encoded."""
    segs = [s for s in jenkins_url.rstrip("/").split("/") if s]
    if not segs:
        return None
    # Walk from the right; the leaf name is whatever follows the last `job`.
    for i in range(len(segs) - 1, -1, -1):
        if segs[i] == "job" and i + 1 < len(segs):
            return segs[i + 1]
    return None


async def _resolve_jenkinsfile(client: RadarClient, jenkins_url: str) -> dict[str, Any]:
    """Demo composite: Jenkins URL -> {repo, branch, scm_script_path, ...}.

    This is the Wave-C ``radar_resolve_jenkinsfile`` flow expressed in
    primitives. Real composite tool will land in Wave C.
    """
    short_name = _extract_product_short_name(jenkins_url)
    job_leaf   = _extract_job_leaf_name(jenkins_url)
    if not short_name or not job_leaf:
        return {"error": f"could not parse product / job from URL: {jenkins_url!r}"}

    # 1. Resolve product by short_name.
    products = await radar_search_products(
        client, SearchProductsInput(query=short_name),
    )
    matches = [p for p in products.products if p.short_name.lower() == short_name.lower()]
    if not matches:
        return {"error": f"no product with short_name={short_name!r}"}
    product = matches[0]

    # 2. Find the job by name within the product.
    jobs = await radar_search_jobs(
        client,
        SearchJobsInput(
            product_id=product.id,
            pattern=f"^{job_leaf}$",
            fields=["name"],
        ),
    )
    if not jobs.jobs:
        return {
            "error": f"no job named {job_leaf!r} under product {short_name!r}",
            "product_id": product.id,
        }
    job = jobs.jobs[0]
    return {
        "jenkins_url": jenkins_url,
        "product": {"id": product.id, "short_name": product.short_name},
        "job": {
            "id": job.id,
            "name": job.name,
            "type": getattr(job, "type", None),
        },
        "scm": {
            "provider": getattr(job, "scm_provider", None),
            "repo_owner": getattr(job, "repo_owner", None),
            "repo_name": getattr(job, "repo_name", None),
            "scm_script_path": getattr(job, "scm_script_path", None),
            "scm_includes": getattr(job, "scm_includes", None),
            "github_instance_id": getattr(job, "github_instance_id", None),
        },
    }


async def _run() -> int:
    config = _build_config()
    print(f"quickstart: env={config.env} base_url={config.base_url}")

    http = httpx.AsyncClient(timeout=config.request_timeout_sec)
    auth  = AuthManager(config, http)
    cache = RadarCache()
    audit = AuditLogger(config)

    try:
        async with RadarClient(config, auth, cache, audit, http_client=http) as client:
            # 1. whoami
            whoami = await radar_whoami(client)
            _pretty("radar_whoami", whoami)

            # 2. list_products (count + first 5)
            products = await radar_list_products(client)
            summary = {
                "total_products": len(products.products),
                "first_5": [
                    {"id": p.id, "short_name": p.short_name, "full_name": p.full_name}
                    for p in products.products[:5]
                ],
            }
            _pretty("radar_list_products (summary)", summary)

            # 3. Resolve a known Jenkins URL (Wave-C composite, here built from primitives).
            resolved = await _resolve_jenkinsfile(client, DEMO_JENKINS_URL)
            _pretty("resolve_jenkinsfile (demo)", resolved)
    except RadarError as exc:
        sys.stderr.write(f"\nquickstart: RadarError - {type(exc).__name__}: {exc}\n")
        return 1
    except Exception as exc:  # noqa: BLE001 - operator output
        sys.stderr.write(f"\nquickstart: unexpected error: {type(exc).__name__}: {exc}\n")
        return 1
    finally:
        await http.aclose()

    print("\nquickstart: OK")
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(_run()))
