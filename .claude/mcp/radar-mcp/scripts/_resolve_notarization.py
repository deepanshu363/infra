"""One-off: resolve the Notarization job under ProTeTo to its Jenkinsfile coords.

Mirrors quickstart.py's _resolve_jenkinsfile flow against the user's URL.
"""

from __future__ import annotations

import asyncio
import json
import sys

import httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarError
from radar_mcp.schemas.buildsystem import SearchProductsInput
from radar_mcp.schemas.buildsystem_jobs import SearchJobsInput
from radar_mcp.tools.buildsystem_jobs_tools import radar_search_jobs
from radar_mcp.tools.buildsystem_tools import radar_search_products

URL = (
    "https://jenkins-qa.orbit.corp.entsec.com/"
    "product/proteto/job/ProTeTo/job/GeneralTesting/job/Notarization/"
)
SHORT_NAME = "proteto"
JOB_LEAF = "Notarization"


async def _run() -> int:
    config = RadarConfig()  # type: ignore[call-arg]
    print(f"env={config.env} base_url={config.base_url}", file=sys.stderr)

    http = httpx.AsyncClient(timeout=config.request_timeout_sec)
    auth = AuthManager(config, http)
    cache = RadarCache()
    audit = AuditLogger(config)

    try:
        async with RadarClient(config, auth, cache, audit, http_client=http) as client:
            products = await radar_search_products(client, SearchProductsInput(query=SHORT_NAME))
            matches = [p for p in products.products if p.short_name.lower() == SHORT_NAME]
            if not matches:
                print(json.dumps({"error": f"no product short_name={SHORT_NAME}"}, indent=2))
                return 1
            product = matches[0]

            jobs = await radar_search_jobs(
                client,
                SearchJobsInput(
                    product_id=product.id,
                    pattern=f"^{JOB_LEAF}$",
                    fields=["name"],
                ),
            )
            if not jobs.jobs:
                print(json.dumps({"error": f"no job {JOB_LEAF} under {SHORT_NAME}", "product_id": product.id}, indent=2))
                return 1
            job = jobs.jobs[0]
            out = {
                "jenkins_url": URL,
                "product": {"id": product.id, "short_name": product.short_name, "full_name": product.full_name},
                "job": {
                    "id": job.id,
                    "name": job.name,
                    "type": getattr(job, "type", None),
                    "is_active": getattr(job, "is_active", None),
                },
                "scm": {
                    "provider": getattr(job, "scm_provider", None),
                    "github_instance_id": getattr(job, "github_instance_id", None),
                    "repo_owner": getattr(job, "repo_owner", None),
                    "repo_name": getattr(job, "repo_name", None),
                    "branch": getattr(job, "scm_branch", None) or getattr(job, "branch", None),
                    "scm_script_path": getattr(job, "scm_script_path", None),
                    "scm_includes": getattr(job, "scm_includes", None),
                },
            }
            print(json.dumps(out, indent=2, default=str))
            return 0
    except RadarError as exc:
        print(f"RadarError {type(exc).__name__}: {exc}", file=sys.stderr)
        return 1
    finally:
        await http.aclose()


if __name__ == "__main__":
    sys.exit(asyncio.run(_run()))
