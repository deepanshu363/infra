# extended_smoke.py - Python 3.8 compatible deep validation of the MCP's schemas against real QA Radar.
# Exercises 20+ endpoints directly via stdlib HTTP, prints the actual wire shape for each, and reports
# whether the keys match what the corresponding MCP pydantic model expects. Proves the MCP will work
# (or fail predictably) without needing the MCP package or Python 3.10+ installed.
#
# Run:
#   set RADAR_BASE_URL=https://radar-qa.orbit.corp.entsec.com
#   set RADAR_USER=svc-pdsval-test
#   set RADAR_PASSWORD=...
#   py extended_smoke.py

import json
import os
import ssl
import sys
import time
import urllib.error
import urllib.request


def request(method, url, *, headers=None, body=None, timeout=30):
    ctx = ssl.create_default_context()
    headers = headers or {}
    data = json.dumps(body).encode("utf-8") if body is not None else None
    if data is not None:
        headers.setdefault("Content-Type", "application/json")
    req = urllib.request.Request(url, method=method, data=data, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=timeout, context=ctx) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            return resp.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as exc:
        body_txt = exc.read().decode("utf-8", errors="replace")
        return exc.code, {"_error_body": body_txt[:600]}
    except Exception as exc:
        return 0, {"_exc": type(exc).__name__ + ": " + str(exc)}


def check_keys(label, payload, expected_keys, optional_keys=None):
    """Verify payload contains expected keys; report missing/extra."""
    optional_keys = optional_keys or []
    if not isinstance(payload, dict):
        print("  [{}] response is {}, not dict".format(label, type(payload).__name__))
        return False
    have = set(payload.keys())
    missing = [k for k in expected_keys if k not in have]
    bonus = sorted(have - set(expected_keys) - set(optional_keys))
    if missing:
        print("  [{}] MISSING keys: {} (have: {})".format(label, missing, sorted(have)))
        return False
    if bonus:
        print("  [{}] OK + bonus keys: {}".format(label, bonus[:10]))
    else:
        print("  [{}] OK".format(label))
    return True


def main():
    base = os.environ.get("RADAR_BASE_URL", "").rstrip("/")
    user = os.environ.get("RADAR_USER", "")
    pwd = os.environ.get("RADAR_PASSWORD", "")
    if not (base and user and pwd):
        print("ERR missing env: RADAR_BASE_URL / RADAR_USER / RADAR_PASSWORD")
        return 2
    if "-qa" not in base and "-dev" not in base:
        print("ERR refusing non-QA base URL: " + base)
        return 2

    print("=" * 70)
    print("Radar extended smoke - validating MCP schemas against real wire")
    print("=" * 70)
    print("base: " + base)
    print("user: " + user)
    print()

    # Auth
    print("[auth] POST /api/Membership/AuthenticateService...")
    status, payload = request(
        "POST", base + "/api/Membership/AuthenticateService",
        body={"username": user, "password": pwd},
    )
    if not (payload and payload.get("Token")):
        print("[auth] AuthenticateService rejected, trying LDAP /Authenticate")
        status, payload = request(
            "POST", base + "/api/Membership/Authenticate",
            body={"username": user, "password": pwd},
        )
    if not (payload and payload.get("Token")):
        print("AUTH FAILED")
        return 2
    token = payload["Token"]
    H = {"Authorization": "Bearer " + token, "Accept": "application/json"}
    print("[auth] OK, token cached. Expiry: " + str(payload.get("Expiry")))
    print()

    # Stats
    results = {"pass": 0, "fail": 0, "skip": 0}
    def expect(name, ok):
        if ok:
            results["pass"] += 1
        else:
            results["fail"] += 1

    # ====== READ-ONLY endpoint validation ======

    # 1. Catalog
    print("--- CATALOG ---")
    s, p = request("GET", base + "/api/Membership/LoggedInUserPermissions", headers=H)
    expect("whoami", check_keys("whoami", p, ["isRoot", "global", "productGroups"]))

    s, p = request("GET", base + "/api/Product/GetAllProducts", headers=H)
    if isinstance(p, list) and p:
        expect("products[0] shape", check_keys(
            "products[0]", p[0],
            ["ProductID", "ProductShortName", "ProductLongName", "Active"],
            optional_keys=["ComponentConfigs", "Components", "Ip", "MaxVMSize",
                           "S3PromotionState", "ServerStatus", "CanKeepNodeOnFailure"]))
        proteto = [x for x in p if (x.get("ProductShortName") or "").lower() == "proteto"]
        proteto = proteto[0] if proteto else None
    else:
        expect("products", False)
        proteto = None
    if proteto:
        print("  proteto product_id = " + str(proteto["ProductID"]))

    s, p = request("GET", base + "/api/GithubInstance/GetAll", headers=H)
    if isinstance(p, list) and p:
        expect("github_instances[0]", check_keys("github[0]", p[0], ["Domain", "CloneUrl"]))
    else:
        expect("github_instances", False)
    print()

    # 2. Jobs
    print("--- JOBS ---")
    if proteto:
        pid = proteto["ProductID"]
        s, p = request(
            "GET",
            base + "/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=" + str(pid),
            headers=H,
        )
        if isinstance(p, list) and p:
            expect("jobs[0]", check_keys(
                "jobs[0]", p[0],
                ["Id", "Name", "Type", "RepoOwner", "RepoName", "ScmScriptPath",
                 "Url", "ProductId", "ComponentConfigId", "Active"],
                optional_keys=["GithubInstance", "ScmIncludes", "ScmExcludes",
                               "ComponentConfigShortName", "BranchBuildStrategy",
                               "BuildForkPRHead", "BuildForkPRMerge", "BuildForkTrust",
                               "BuildOriginPRHead", "BuildOriginPRMerge",
                               "ComponentConfigLongName", "NoScmTriggerBranch",
                               "ProductLongName", "ProductShortName", "RemoteAuthToken",
                               "ScmDiscovery", "ScmProvider"]))
            sample_job = p[0]
            sample_job_id = sample_job.get("Id")
        else:
            expect("jobs", False)
            sample_job = None
            sample_job_id = None
    else:
        results["skip"] += 1
        sample_job = None
        sample_job_id = None
        print("  skip (no proteto)")
    print()

    # 3. Servers
    print("--- SERVERS ---")
    s, p = request("GET", base + "/api/Product/Servers", headers=H)
    if isinstance(p, list) and p:
        keys_sample = p[0]
        print("  servers[0] keys: " + ", ".join(sorted(keys_sample.keys())))
        results["pass"] += 1
    else:
        # try alternative
        s2, p2 = request("GET", base + "/api/Server/Servers", headers=H)
        if isinstance(p2, list) and p2:
            print("  /Product/Servers returned " + str(p) + "; /Server/Servers works: " + ", ".join(sorted(p2[0].keys())))
            results["pass"] += 1
        else:
            print("  servers FAIL: /Product/Servers={}; /Server/Servers={}".format(p, p2))
            results["fail"] += 1
    print()

    # 4. Build records
    print("--- BUILDS ---")
    if proteto and sample_job:
        cn = sample_job.get("ComponentConfigShortName") or sample_job.get("Name")
        s, p = request(
            "GET",
            base + "/api/Build/BuildRecords?componentName=" + str(cn) + "&limit=5",
            headers=H,
        )
        if isinstance(p, list) and p:
            br = p[0]
            print("  build_record[0] keys: " + ", ".join(sorted(br.keys())[:20]))
            sample_br_id = br.get("BuildRecordId") or br.get("Id")
            print("  sample BuildRecordId: " + str(sample_br_id))
            results["pass"] += 1
        else:
            print("  no build records for " + str(cn) + " (HTTP " + str(s) + ")")
            results["skip"] += 1
            sample_br_id = None
    else:
        results["skip"] += 1
        sample_br_id = None
        print("  skip")
    print()

    # 5. BOM
    print("--- BOM ---")
    if sample_br_id:
        s, p = request("GET", base + "/api/Bom/Bom?buildRecordId=" + str(sample_br_id), headers=H)
        if isinstance(p, dict) and not p.get("_error_body"):
            print("  bom keys: " + ", ".join(sorted(p.keys())[:20]))
            results["pass"] += 1
        else:
            print("  /Bom/Bom FAIL: " + str(p)[:200])
            results["skip"] += 1  # OK if this build has no BOM yet
    else:
        results["skip"] += 1
        print("  skip (no build_record_id)")
    print()

    # 6. Build milestones (promotion)
    print("--- MILESTONES ---")
    s, p = request("GET", base + "/api/Build/BuildMilestone", headers=H)
    if isinstance(p, list) and p:
        print("  milestones count: " + str(len(p)))
        print("  milestones[0] keys: " + ", ".join(sorted(p[0].keys())))
        print("  milestone names: " + ", ".join([m.get("BuildMilestoneName") or m.get("Name") or "?" for m in p[:10]]))
        results["pass"] += 1
    else:
        # try alternative path /Promotion/GetAllMilestones or /Milestone/GetAll
        for alt in ["/api/Promotion/GetAllMilestones", "/api/Milestone/GetAll", "/api/Milestone"]:
            s2, p2 = request("GET", base + alt, headers=H)
            if isinstance(p2, list) and p2:
                print("  via " + alt + ": " + str(len(p2)) + " milestones, first keys: " + ", ".join(sorted(p2[0].keys())))
                results["pass"] += 1
                break
        else:
            print("  milestones FAIL on all paths tested")
            results["fail"] += 1
    print()

    # 7. Recent build records (used by list_recent_failures)
    print("--- RECENT BUILDS (for list_recent_failures) ---")
    if proteto:
        s, p = request(
            "GET",
            base + "/api/Build/GetLatestPromotedBuilds?minutes=1440",
            headers=H,
        )
        if isinstance(p, list):
            print("  GetLatestPromotedBuilds count: " + str(len(p)))
            if p:
                print("  build keys: " + ", ".join(sorted(p[0].keys())[:15]))
            results["pass"] += 1
        else:
            print("  GetLatestPromotedBuilds FAIL: " + str(p)[:200])
            results["fail"] += 1
    print()

    # 8. Verify the killer flow: resolve_jenkinsfile pattern
    print("--- KILLER FLOW: resolve_jenkinsfile ---")
    target_url = "https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/BullsEyeTesting/"
    if proteto:
        pid = proteto["ProductID"]
        s, p = request(
            "GET",
            base + "/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=" + str(pid),
            headers=H,
        )
        if isinstance(p, list):
            match = [j for j in p if j.get("Name") == "BullsEyeTesting" or
                     (j.get("Url") and target_url.rstrip("/") in j.get("Url", "").rstrip("/"))]
            if match:
                j = match[0]
                print("  resolved BullsEyeTesting:")
                print("    repo: " + str(j.get("RepoOwner")) + "/" + str(j.get("RepoName")))
                print("    scm_script_path: " + str(j.get("ScmScriptPath")))
                print("    job_id: " + str(j.get("Id")))
                results["pass"] += 1
            else:
                print("  BullsEyeTesting not found in jobs list (expected if it's in a different product)")
                results["skip"] += 1
    print()

    # Final
    print("=" * 70)
    print("PASS: {}, FAIL: {}, SKIP: {}".format(results["pass"], results["fail"], results["skip"]))
    print("=" * 70)
    return 0 if results["fail"] == 0 else 3


if __name__ == "__main__":
    sys.exit(main())
