"""Create ComponentConfig 'testenhancements' + BuildSystemJob 'NpsEnhancedCanary'
via radar-qa MCP, then trigger and wait.

Layout:
  Product:         ProTeTo (id=365)
  ComponentConfig: testenhancements (NEW — POST /api/Component/CreateConfig)
  BuildSystemJob:  NpsEnhancedCanary (POST /api/BuildSystemJob/Create)
  SCM:             trellix-utilities/orbit-validation @ test-branch-nps-enhanced
  ScriptPath:      NPS/npsbuild_enhanced.txt
  GithubInstance:  Id=2 (Trellix; EXPLICIT to avoid stale-token auto-pick)
"""
from __future__ import annotations
import asyncio, os, sys, json, httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarError
from radar_mcp.schemas.composite import TriggerAndWaitInput
from radar_mcp.tools.composite_tools import radar_trigger_and_wait

PRODUCT_ID = 365
COMPONENT_SHORT = "testenhancements"
COMPONENT_LONG = "Test Enhancements"
JOB_NAME = "NpsEnhancedCanary"
BRANCH = "test-branch-nps-enhanced"
REPO_OWNER = "trellix-utilities"
REPO_NAME = "orbit-validation"
SCRIPT_PATH = "NPS/npsbuild_enhanced.txt"
GITHUB_INSTANCE_ID = 2


async def find_existing_cc(client: RadarClient, short_name: str) -> int | None:
    rows = await client.get(
        f"/api/Component/GetComponentConfigsByProductId?productId={PRODUCT_ID}"
    )
    if isinstance(rows, list):
        for r in rows:
            if isinstance(r, dict) and r.get("ShortName", "").lower() == short_name.lower():
                return int(r["Id"])
    return None


async def find_existing_job(client: RadarClient, cc_id: int, name: str) -> dict | None:
    rows = await client.get(
        f"/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId={PRODUCT_ID}"
    )
    if isinstance(rows, list):
        for r in rows:
            if (isinstance(r, dict)
                    and r.get("ComponentConfigId") == cc_id
                    and r.get("Name", "").lower() == name.lower()):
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
        cc_id = await find_existing_cc(client, COMPONENT_SHORT)
        if cc_id is not None:
            print(f"[1] ComponentConfig '{COMPONENT_SHORT}' already exists: id={cc_id}")
        else:
            print(f"[1] POST /api/Component/CreateConfig (product {PRODUCT_ID}, short {COMPONENT_SHORT!r})")
            body = {
                "productId": PRODUCT_ID,
                "shortName": COMPONENT_SHORT,
                "longName": COMPONENT_LONG,
                "active": True,
                "whitelistingExclusions": [],
            }
            resp = await client.post("/api/Component/CreateConfig", json=body)
            print(f"    -> {resp}")
            cc_id = int(resp["Id"])

        # --- 2. BuildSystemJob (idempotent) ---
        existing = await find_existing_job(client, cc_id, JOB_NAME)
        if existing:
            job_id = int(existing["Id"])
            print(f"[2] BuildSystemJob '{JOB_NAME}' already exists: id={job_id}")
        else:
            print(f"[2] POST /api/BuildSystemJob/Create (cc {cc_id}, name {JOB_NAME!r})")
            job_body = {
                "ComponentConfigId": cc_id,
                "Name": JOB_NAME,
                "Type": "mb pipeline",
                # ScmProvider 'git' (NOT 'github') skips Radar's backendHelper
                # .SearchForRepoForOwner pre-check at BuildSystemJobController.cs:129,
                # which 401s today because GithubInstance Id=2's stored PAT is stale.
                # Jenkins still clones via SSH at runtime using ghe_trellix_ssh.
                "ScmProvider": "git",
                "ScmScriptPath": SCRIPT_PATH,
                "ScmDiscovery": "branches",
                "ScmIncludes": "*",
                "RepoName": REPO_NAME,
                "RepoOwner": REPO_OWNER,
                "Active": True,
                "BranchBuildStrategy": "Default",
                "GithubInstanceId": GITHUB_INSTANCE_ID,
                "BuildOriginPRHead": False,
                "BuildOriginPRMerge": False,
                "BuildForkPRHead": False,
                "BuildForkPRMerge": False,
            }
            try:
                resp = await client.post("/api/BuildSystemJob/Create", json=job_body)
                print(f"    -> {json.dumps(resp, indent=2)}")
                job_id = int(resp["Id"])
            except RadarError as exc:
                print(f"    BuildSystemJob/Create FAILED: {exc}")
                return 1

        client.cache.invalidate("jobs_per_product", key=PRODUCT_ID)

        # --- 3. Trigger + wait ---
        print(f"\n[3] radar_trigger_and_wait(job_id={job_id}, branch={BRANCH!r})")
        try:
            out = await radar_trigger_and_wait(
                client,
                TriggerAndWaitInput(
                    job_id=job_id,
                    branch=BRANCH,
                    timeout_sec=1500,
                    poll_interval_sec=15,
                ),
            )
            print(out.model_dump_json(indent=2))
        except RadarError as exc:
            print(f"trigger FAILED: {exc}")
            return 1
    await http.aclose()
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
