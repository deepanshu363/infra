"""Create the BuildSystemJob via radar-qa, bypassing the broken
radar_create_full_job composite (calls non-existent /Component/Create).

Sandbox ComponentConfig 718 already exists, so we just POST
/api/BuildSystemJob/Create directly with ComponentConfigId=718.

Passes GithubInstanceId=2 EXPLICITLY (don't trust the auto-pick — the
stale-token incident on 2026-06-10 happened because composite_tools.py
picks the first active=true instance, and that one's token had expired).
"""
from __future__ import annotations
import asyncio, os, sys, json, httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarError


async def main() -> int:
    os.environ.setdefault(
        "RADAR_BASE_URL",
        os.environ["RADAR_URL_QA"].rstrip("/") + ":8080/v1",
    )
    config = RadarConfig()  # type: ignore[call-arg]
    http = httpx.AsyncClient(timeout=config.request_timeout_sec)
    auth = AuthManager(config, http)
    cache = RadarCache()
    audit = AuditLogger(config)

    body = {
        "ComponentConfigId": 718,                # Sandbox under ProTeTo
        "Name": "NpsbuildEnhancedV2",
        "Type": "mb pipeline",                   # multibranch
        "ScmProvider": "github",
        "ScmScriptPath": "NPS/npsbuild_enhanced.txt",
        "ScmDiscovery": "branches",
        "ScmIncludes": "*",
        "RepoName": "nps-jenkinsfile-canary",
        "RepoOwner": "deepanshu-aggarwal",
        "Active": True,
        "BranchBuildStrategy": "Default",
        "GithubInstanceId": 2,                   # Trellix (EXPLICIT)
        "BuildOriginPRHead": False,
        "BuildOriginPRMerge": False,
        "BuildForkPRHead": False,
        "BuildForkPRMerge": False,
    }

    print("POST /api/BuildSystemJob/Create with body:")
    print(json.dumps(body, indent=2))
    print()

    async with RadarClient(config, auth, cache, audit, http_client=http) as client:
        try:
            r = await client.post("/api/BuildSystemJob/Create", json=body)
            print("=== SUCCESS ===")
            print(json.dumps(r, indent=2))
            # Invalidate cache so radar_resolve_jenkinsfile sees the new row
            client.cache.invalidate("jobs_per_product", key=365)
            return 0
        except RadarError as exc:
            print(f"\n=== FAILED ===")
            print(f"{type(exc).__name__}: {exc}")
            return 1
    await http.aclose()


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
