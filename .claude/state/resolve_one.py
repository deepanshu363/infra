"""One-shot: resolve a Jenkins URL to its Radar SCM info + GHE blob link."""
from __future__ import annotations

import asyncio
import json
import os
import sys

import httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.schemas.composite import ResolveJenkinsfileInput
from radar_mcp.tools.composite_tools import radar_resolve_jenkinsfile


async def main(url: str) -> int:
    os.environ.setdefault("RADAR_BASE_URL", os.environ["RADAR_URL_QA"].rstrip("/") + ":8080/v1")
    config = RadarConfig()  # type: ignore[call-arg]
    http = httpx.AsyncClient(timeout=config.request_timeout_sec)
    auth = AuthManager(config, http)
    cache = RadarCache()
    audit = AuditLogger(config)
    async with RadarClient(config, auth, cache, audit, http_client=http) as client:
        out = await radar_resolve_jenkinsfile(client, ResolveJenkinsfileInput(jenkins_url=url))
        print(out.model_dump_json(indent=2))
    await http.aclose()
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main(sys.argv[1])))
