"""Create OrbitRegression product + components on Radar QA (idempotent)."""
import os, json, ssl, sys, urllib.request, urllib.error
B = "https://radar-qa.orbit.corp.entsec.com:8080/v1/api/"
ctx = ssl._create_unverified_context()
TOK = None
def call(path, data=None):
    h = {"Content-Type": "application/json"}
    if TOK: h["Authorization"] = "Bearer " + TOK
    req = urllib.request.Request(B + path, data=json.dumps(data).encode() if data is not None else None, headers=h)
    try:
        body = urllib.request.urlopen(req, context=ctx, timeout=60).read()
        return json.loads(body) if body else None
    except urllib.error.HTTPError as e:
        raise SystemExit(f"{path} -> HTTP {e.code}: {e.read().decode()[:500]}")

PRODUCT = {"ShortName": "OrbitRegression", "LongName": "Orbit Platform Regression Suite"}
COMPONENTS = [
    ("Suites",            "Regression Suites - entry points"),
    ("NodeProvisioning",  "Node Provisioning - NPS CDA fleet"),
    ("SourceAcquisition", "Source Acquisition - Git"),
    ("BuildLifecycle",    "Build Lifecycle - pipeline stages and triggers"),
    ("RadarIntegration",  "Radar Integration - API and records"),
    ("Dependencies",      "Dependencies - addOrbit addEcm addArtifactory"),
    ("Artifactory",       "Artifactory - upload and publish"),
    ("Signing",           "Signing - all signing types"),
    ("Notarization",      "Notarization - Apple"),
    ("DockerImages",      "Docker Images - build and publish"),
    ("SymbolServer",      "Symbol Server - uploadSymbols"),
    ("AvScan",            "AV Scan - scan and status API"),
    ("CodeScans",         "Code Scans - QwietAI Coverity Protex Bullseye"),
    ("Toolchains",        "Toolchains - node image tools"),
    ("Credentials",       "Credentials - Vault BYOC"),
    ("EndToEnd",          "End To End - full product builds"),
    ("ReleaseSpecific",   "Release Specific - per-ticket tests"),
]

r = call("Membership/Authenticate", {"Username": os.environ["RADAR_USER"], "Password": os.environ["RADAR_PASSWORD"]})
TOK = r.get("Token") or r.get("token")

# find existing product by short name via QueryProducts
existing = None
for p in call("Product/GetAllProducts") or []:
    name = p.get("ProductShortName") or p.get("ShortName") or p.get("Name")
    if name and name.lower() == PRODUCT["ShortName"].lower():
        existing = p
if existing:
    pid = existing["ProductID"]
    print("product exists:", pid)
else:
    pid = call("Product/Create", PRODUCT)["Id"]
    print("product created:", pid)

have = {c.get("ComponentName") for c in (call(f"Component/GetComponentsByProductId?productId={pid}") or [])}
out = {"productId": pid, "components": {}}
for short, long_ in COMPONENTS:
    if short in have:
        print("  exists  ", short); continue
    cid = call("Component/CreateConfig", {"productId": pid, "shortName": short, "longName": long_,
              "whitelistingPromotionState": None, "active": True, "whitelistingExclusions": []})["Id"]
    out["components"][short] = cid
    print("  created ", short, cid)
for c in call(f"Component/GetComponentsByProductId?productId={pid}") or []:
    out["components"][c.get("ComponentName")] = c.get("ComponentConfigId")
json.dump(out, open("orbitregression_qa_ids.json", "w"), indent=1)
print(json.dumps(out, indent=1))
