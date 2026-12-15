import asyncio, os, json, httpx
from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig

async def main():
    os.environ.setdefault("RADAR_BASE_URL", os.environ["RADAR_URL_QA"].rstrip("/") + ":8080/v1")
    config = RadarConfig()  # type: ignore[call-arg]
    http = httpx.AsyncClient(timeout=config.request_timeout_sec)
    async with RadarClient(config, AuthManager(config, http), RadarCache(), AuditLogger(config), http_client=http) as client:
        r = await client.get("/api/GithubInstance/GetAll")
        print(json.dumps(r, indent=2, default=str))
    await http.aclose()

asyncio.run(main())
