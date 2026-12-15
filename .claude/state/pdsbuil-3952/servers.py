import asyncio, json, os, sys
import httpx
from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig

async def main():
    cfg = RadarConfig()
    http = httpx.AsyncClient(timeout=60, verify=False)
    auth = AuthManager(cfg, http)
    async with RadarClient(cfg, auth, RadarCache(), AuditLogger(cfg), http_client=http) as c:
        raw = await c.get("/api/Product/Servers")
    rows = [(s.get("productShortName") or s.get("ProductShortName"), s.get("vmSize") or s.get("VMSize") or s.get("vmsize"), s.get("status") or s.get("Status"), s.get("active", s.get("Active")), s.get("templateVersion") or s.get("TemplateVersion")) for s in raw]
    for r in sorted(rows, key=lambda r: (str(r[1]), str(r[0]))): print("\t".join(map(str, r)))
    if raw: print("KEYS:", list(raw[0].keys()), file=sys.stderr)
asyncio.run(main())
