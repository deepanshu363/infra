"""Audit Radar QA state for canary BuildSystemJob creation.

Calls:
  - radar_whoami (auth check)
  - GET /api/GithubInstance/GetAll
  - GET /api/Component/GetComponentConfigsByProductId?productId=365   (ProTeTo)
  - GET /api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=365
"""
from __future__ import annotations

import asyncio
import json
import os

import httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig


async def main() -> int:
    os.environ.setdefault(
        "RADAR_BASE_URL", os.environ["RADAR_URL_QA"].rstrip("/") + ":8080/v1"
    )
    config = RadarConfig()  # type: ignore[call-arg]
    http = httpx.AsyncClient(timeout=config.request_timeout_sec)
    auth = AuthManager(config, http)
    cache = RadarCache()
    audit = AuditLogger(config)
    out: dict = {}
    async with RadarClient(config, auth, cache, audit, http_client=http) as client:
        # 1. whoami
        try:
            me = await client.get("/api/User/Current")  # common Radar pattern
            out["whoami_current_user"] = me
        except Exception as e:
            out["whoami_current_user_error"] = repr(e)
        # also try simple ping
        try:
            ping = await client.get("/api/Product/GetAll")
            out["product_count"] = len(ping) if isinstance(ping, list) else "non-list"
        except Exception as e:
            out["product_get_all_error"] = repr(e)

        # 2. github instances
        try:
            ghs = await client.get("/api/GithubInstance/GetAll")
            out["github_instances"] = ghs
        except Exception as e:
            out["github_instances_error"] = repr(e)

        # 3. ProTeTo component configs (productId=365)
        try:
            ccs = await client.get(
                "/api/Component/GetComponentConfigsByProductId",
                params={"productId": 365},
            )
            out["proteto_component_configs"] = ccs
        except Exception as e:
            out["proteto_component_configs_error"] = repr(e)

        # 4. ProTeTo BuildSystemJobs
        try:
            jobs = await client.get(
                "/api/BuildSystemJob/GetBuildSystemJobsByProductId",
                params={"productId": 365},
            )
            out["proteto_build_system_jobs"] = jobs
        except Exception as e:
            out["proteto_build_system_jobs_error"] = repr(e)

    await http.aclose()
    print(json.dumps(out, indent=2, default=str))
    return 0


if __name__ == "__main__":
    raise SystemExit(asyncio.run(main()))
