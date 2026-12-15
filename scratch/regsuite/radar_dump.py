import os, json, sys, ssl, urllib.request
B="https://radar-qa.orbit.corp.entsec.com:8080/v1/api/"
ctx=ssl._create_unverified_context()
def call(path, data=None, tok=None):
    req=urllib.request.Request(B+path, data=json.dumps(data).encode() if data is not None else None,
        headers={"Content-Type":"application/json", **({"Authorization":"Bearer "+tok} if tok else {})})
    return json.loads(urllib.request.urlopen(req, context=ctx, timeout=60).read() or "null")
r=call("Membership/Authenticate", {"Username":os.environ["RADAR_USER"],"Password":os.environ["RADAR_PASSWORD"]})
tok=r.get("Token") or r.get("token")
out={}
for pid in (365,524):
    out[pid]=call(f"BuildSystemJob/GetBuildSystemJobsByProductId?productId={pid}", tok=tok)
json.dump(out, open(sys.argv[1],"w"), indent=1)
for pid,v in out.items(): print(pid, type(v).__name__, len(v) if hasattr(v,'__len__') else v)
