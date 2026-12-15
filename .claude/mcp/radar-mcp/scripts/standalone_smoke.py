# standalone_smoke.py - Python 3.8 compatible smoke test that bypasses the MCP package.
# Uses only stdlib (urllib + ssl + json) so it runs against the corp-installed Python 3.8
# even without uv / Python 3.11 / the radar_mcp package. Proves creds work and Radar responds.
#
# Run:
#   set RADAR_BASE_URL=https://radar-qa.orbit.corp.entsec.com:8080/v1
#   set RADAR_USER=...
#   set RADAR_PASSWORD=...
#   py standalone_smoke.py
#
# Exits 0 on full success, 2 on auth fail, 3 on any read fail.

import json
import os
import ssl
import sys
import urllib.error
import urllib.parse
import urllib.request


def _redact(s):
    if not s:
        return "(empty)"
    return s[:4] + "..." + s[-4:] if len(s) > 12 else "***"


def request(method, url, *, headers=None, body=None, timeout=30):
    """Plain urllib HTTPS call. Returns (status, parsed_json)."""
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
        return exc.code, {"_error_body": body_txt[:400]}


def main():
    base = os.environ.get("RADAR_BASE_URL", "").rstrip("/")
    user = os.environ.get("RADAR_USER", "")
    pwd = os.environ.get("RADAR_PASSWORD", "")
    if not (base and user and pwd):
        print("ERR missing env: RADAR_BASE_URL / RADAR_USER / RADAR_PASSWORD")
        return 2

    # Safety: refuse PROD URLs
    if "-qa" not in base and "-dev" not in base:
        print("ERR refusing to run smoke against non-QA base URL: " + base)
        return 2

    print("---------- Radar standalone smoke ----------")
    print("base url      : " + base)
    print("user          : " + user)
    print("password      : " + _redact(pwd))
    print()

    # 1. Authenticate (try AuthenticateService first; fall back to LDAP /Authenticate)
    print("[1/4] POST /api/Membership/AuthenticateService")
    auth_body = {"username": user, "password": pwd}
    status, payload = request(
        "POST", base + "/api/Membership/AuthenticateService", body=auth_body,
    )
    if status >= 400 and status != 401:
        print("  HTTP {}: {}".format(status, json.dumps(payload)[:300]))
        return 2
    if status == 401 or not payload or "Token" not in payload:
        print("  AuthenticateService rejected. Trying LDAP /Authenticate")
        status, payload = request(
            "POST", base + "/api/Membership/Authenticate", body=auth_body,
        )
        if status >= 400 or not payload or "Token" not in payload:
            print("  AUTH FAILED status={} body={}".format(status, json.dumps(payload)[:300]))
            return 2
        print("  authenticated via LDAP")
    else:
        print("  authenticated via AuthenticateService")
    token = payload["Token"]
    expiry = payload.get("Expiry") or payload.get("expiry")
    print("  token         : " + _redact(token))
    print("  expiry        : " + str(expiry))

    headers = {"Authorization": "Bearer " + token, "Accept": "application/json"}

    # 2. LoggedInUserPermissions (whoami equivalent)
    print()
    print("[2/4] GET /api/Membership/LoggedInUserPermissions")
    status, payload = request(
        "GET", base + "/api/Membership/LoggedInUserPermissions", headers=headers,
    )
    if status != 200:
        print("  FAIL status={} body={}".format(status, json.dumps(payload)[:300]))
        return 3
    print("  isRoot           : " + str(payload.get("isRoot")))
    print("  global perms     : " + str(len(payload.get("global") or [])))
    print("  product groups   : " + str(len(payload.get("productGroups") or [])))

    # 3. GetAllProducts - the killer endpoint underlying many MCP tools
    print()
    print("[3/4] GET /api/Product/GetAllProducts")
    status, payload = request(
        "GET", base + "/api/Product/GetAllProducts", headers=headers,
    )
    if status != 200:
        print("  FAIL status={} body={}".format(status, json.dumps(payload)[:300]))
        return 3
    products = payload if isinstance(payload, list) else (payload.get("Products") or [])
    print("  product count    : " + str(len(products)))
    if products:
        first = products[0]
        # Surface the EXACT key names so we can see if Wave-F's fix is correct
        print("  first product keys: " + ", ".join(sorted(first.keys())))
        for k in ("ProductID", "ProductShortName", "ProductLongName", "Active"):
            if k in first:
                print("    {:20s} = {}".format(k, first[k]))
        # Also try the old wrong aliases just to confirm they are NOT present
        for k in ("Id", "ShortName", "FullName"):
            if k in first:
                print("    [WARN unexpected] {} = {}".format(k, first[k]))

    # 4. Resolve a known QA Jenkins URL -> SCM info (calls /BuildSystemJob/GetBuildSystemJobsByProductId)
    print()
    print("[4/4] resolve-jenkinsfile demo for ProTeTo/Artifactory_Test")
    proteto = None
    for p in products:
        sn = p.get("ProductShortName") or p.get("ShortName") or ""
        if sn.lower() == "proteto":
            proteto = p
            break
    if not proteto:
        print("  SKIP (no 'proteto' product visible to this account)")
        return 0
    pid = proteto.get("ProductID") or proteto.get("Id")
    print("  proteto product id: " + str(pid))
    status, payload = request(
        "GET",
        base + "/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=" + str(pid),
        headers=headers,
    )
    if status != 200:
        print("  FAIL status={} body={}".format(status, json.dumps(payload)[:300]))
        return 3
    jobs = payload if isinstance(payload, list) else []
    print("  job count: " + str(len(jobs)))
    if jobs:
        first = jobs[0]
        print("  first job keys: " + ", ".join(sorted(first.keys())))
        # Look for Artifactory_Test
        targets = [
            j for j in jobs
            if "Artifactory_Test" in (j.get("Name") or "") or "Artifactory_Test" in (j.get("Url") or "")
        ]
        if targets:
            t = targets[0]
            print("  Artifactory_Test job match:")
            for k in ("Name", "Type", "RepoOwner", "RepoName", "ScmScriptPath", "Url",
                      "ComponentConfigShortName"):
                if k in t:
                    print("    {:30s} = {}".format(k, t[k]))
        else:
            print("  Artifactory_Test job not in this product (may live under a different product)")

    print()
    print("---------- SMOKE COMPLETE ----------")
    return 0


if __name__ == "__main__":
    sys.exit(main())
