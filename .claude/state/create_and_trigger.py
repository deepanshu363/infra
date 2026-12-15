"""Create Sandbox component-config + Smoke job, then trigger and wait.

Bypasses radar_create_full_job because that helper calls the wrong endpoint
(`/Component/Create` -> 404). Real endpoint per ComponentController.cs is
`POST /api/Component/CreateConfig` which creates BOTH Component +
ComponentConfig in one shot.
"""
from __future__ import annotations

import asyncio
import os
import sys

import httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.schemas.composite import TriggerAndWaitInput
from radar_mcp.tools.composite_tools import radar_trigger_and_wait

PRODUCT_ID = 365  # ProTeTo
COMPONENT_SHORT = "Sandbox"
COMPONENT_LONG = "Sandbox"
JOB_NAME = "Smoke"
BRANCH = "sandbox/deepanshu/smoke-jenkinsfile"
SCRIPT_PATH = "sandbox/deepanshu/Jenkinsfile"


async def find_existing_component_config(client: RadarClient, short_name: str) -> int | None:
    rows = await client.get(f"/api/Component/GetComponentConfigsByProductId?productId={PRODUCT_ID}")
    if not isinstance(rows, list):
        return None
    for r in rows:
        if isinstance(r, dict) and r.get("ShortName", "").lower() == short_name.lower():
            return int(r["Id"])
    return None


async def find_existing_job(client: RadarClient, cc_id: int, job_name: str) -> dict | None:
    rows = await client.get(f"/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId={PRODUCT_ID}")
    if not isinstance(rows, list):
        return None
    for r in rows:
        if (isinstance(r, dict)
                and r.get("ComponentConfigId") == cc_id
                and r.get("Name", "").lower() == job_name.lower()):
            return r
    return None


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

    async with RadarClient(config, auth, cache, audit, http_client=http) as client:
        # --- 1. ComponentConfig (idempotent) ---
        cc_id = await find_existing_component_config(client, COMPONENT_SHORT)
        if cc_id is not None:
            print(f"[1] ComponentConfig already exists: id={cc_id}")
        else:
            print(f"[1] Creating ComponentConfig '{COMPONENT_SHORT}' under product {PRODUCT_ID}")
            cc_body = {
                "productId": PRODUCT_ID,
                "shortName": COMPONENT_SHORT,
                "longName": COMPONENT_LONG,
                "active": True,
                "whitelistingExclusions": [],
            }
            cc_resp = await client.post("/api/Component/CreateConfig", json=cc_body)
            print(f"    response: {cc_resp}")
            cc_id = int(cc_resp["Id"])

        # --- 2. BuildSystemJob (idempotent) ---
        existing = await find_existing_job(client, cc_id, JOB_NAME)
        if existing:
            job_id = int(existing["Id"])
            jenkins_url = existing.get("JenkinsUrl") or existing.get("Url")
            print(f"[2] Job already exists: id={job_id} url={jenkins_url}")
        else:
            print(f"[2] Creating BuildSystemJob '{JOB_NAME}' under cc_id={cc_id}")
            # Fetch first active github instance.
            instances = await client.get("/api/GithubInstance/GetAll")
            gh_id = next(i["Id"] for i in instances if i.get("Active") is not False)
            job_body = {
                "ComponentConfigId": cc_id,
                "Name": JOB_NAME,
                "Type": "mb pipeline",
                "ScmProvider": "github",
                "ScmScriptPath": SCRIPT_PATH,
                "ScmDiscovery": "branches",
                "ScmIncludes": "*",
                "RepoName": "orbit-validation",
                "RepoOwner": "trellix-utilities",
                "Active": True,
                "BranchBuildStrategy": "Default",
                "GithubInstanceId": gh_id,
                "BuildOriginPRHead": False,
                "BuildOriginPRMerge": False,
                "BuildForkPRHead": False,
                "BuildForkPRMerge": False,
            }
            job_resp = await client.post("/api/BuildSystemJob/Create", json=job_body)
            print(f"    response: {job_resp}")
            job_id = int(job_resp["Id"])

        client.cache.invalidate("jobs_per_product", key=PRODUCT_ID)

        # --- 3. Trigger + wait ---
        print(f"\n[3] Trigger + wait (job_id={job_id}, branch={BRANCH})")
        trig_out = await radar_trigger_and_wait(
            client,
            TriggerAndWaitInput(
                job_id=job_id,
                branch=BRANCH,
                timeout_sec=600,
                poll_interval_sec=15,
            ),
        )
        print(trig_out.model_dump_json(indent=2))
    await http.aclose()
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
