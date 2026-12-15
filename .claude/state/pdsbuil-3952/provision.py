import asyncio, json, sys
import httpx
from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
NAME = "Gabi-QA"; DO = len(sys.argv) > 1 and sys.argv[1] == "apply"
async def main():
    cfg = RadarConfig(); assert cfg.env == "qa", cfg.env
    http = httpx.AsyncClient(timeout=120, verify=False)
    async with RadarClient(cfg, AuthManager(cfg, http), RadarCache(), AuditLogger(cfg), http_client=http) as c:
        srv = [s for s in await c.get("/api/Product/Servers") if s["ProductShortName"] == NAME][0]
        prod = await c.get("/api/Product/Get", params={"id": srv["ProductId"]}, expect_status=(200,404,405))
        print("SERVER", json.dumps({k: v for k, v in srv.items() if k != "Logs"}))
        print("PRODUCT", json.dumps(prod)[:600])
        body = {k: v for k, v in srv.items() if k != "Logs"}
        body.update(VMSize="medium", Active=True, ProductId=srv["ProductId"])
        print("BODY", json.dumps(body))
        if DO:
            r = await c.post("/api/Provisioning/Provision", json=body)
            print("RESULT", json.dumps(r)[:800])
asyncio.run(main())
