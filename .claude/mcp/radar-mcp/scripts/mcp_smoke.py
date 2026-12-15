# mcp_smoke.py - exercise the actual MCP tool layer (not raw HTTP) against real QA Radar.
# Constructs a RadarClient via the same boot graph the MCP server uses, then calls the
# read-side functions directly. Validates the full schema + auth + cache + audit stack.
#
# Run:  py -3.14 mcp_smoke.py

import asyncio
import os
import sys


async def main() -> int:
    os.environ.setdefault("RADAR_BASE_URL", "https://radar-qa.orbit.corp.entsec.com")
    os.environ.setdefault("RADAR_AUTH_MODE", "auto")
    if not (os.environ.get("RADAR_USER") and os.environ.get("RADAR_PASSWORD")):
        print("ERR set RADAR_USER + RADAR_PASSWORD")
        return 2

    import httpx
    from radar_mcp.audit import AuditLogger
    from radar_mcp.auth import AuthManager
    from radar_mcp.cache import RadarCache
    from radar_mcp.client import RadarClient
    from radar_mcp.config import RadarConfig
    from radar_mcp.logging_setup import configure_logging

    configure_logging("WARNING")  # quiet for smoke
    config = RadarConfig()  # reads env
    print(f"env={config.env}  base={config.base_url}")
    assert config.env == "qa", f"refusing non-qa env: {config.env}"

    async with httpx.AsyncClient(timeout=30) as http:
        auth = AuthManager(config, http)
        cache = RadarCache()
        audit = AuditLogger(config)
        client = RadarClient(config, auth, cache, audit, http_client=http)

        results = {"pass": [], "fail": [], "skip": []}

        async def call(label, fn):
            try:
                r = await fn()
                results["pass"].append(label)
                return r
            except Exception as e:
                results["fail"].append((label, f"{type(e).__name__}: {str(e)[:200]}"))
                return None

        # Import tool functions (the same ones the MCP server registers)
        from radar_mcp.tools import (
            buildsystem_tools, buildsystem_jobs_tools, permissions_tools,
            servers_tools, bom_tools, builds_tools, composite_tools,
        )
        from radar_mcp.schemas.buildsystem import GetProductInput
        from radar_mcp.schemas.composite import ResolveJenkinsfileInput

        # 1. whoami
        whoami = await call("radar_whoami", lambda: permissions_tools.radar_whoami(client))
        if whoami:
            print(f"  whoami: user={getattr(whoami, 'user', '?')}  is_root={getattr(whoami, 'is_root', '?')}")

        def unwrap(x):
            """Get the iterable from a pydantic list wrapper, or x if already a list."""
            if x is None:
                return []
            for attr in ("products", "items", "jobs", "servers", "results", "data", "root"):
                v = getattr(x, attr, None)
                if v is not None:
                    return v
            return x if isinstance(x, list) else [x]

        # 2. list_products
        products_raw = await call("radar_list_products", lambda: buildsystem_tools.radar_list_products(client))
        products = unwrap(products_raw)
        if products:
            print(f"  list_products: {len(products)} returned (first short_name: {getattr(products[0], 'short_name', '?')})")

        # 3. get_product by short_name (uses the cached list)
        proteto = await call(
            "radar_get_product(short_name=proteto)",
            lambda: buildsystem_tools.radar_get_product(
                client, GetProductInput(short_name="proteto"),
            ),
        )
        pid = None
        if proteto:
            pid = getattr(proteto, "id", None) or getattr(proteto, "product_id", None)
            print(f"  get_product(proteto): id={pid}")

        # 4. list_jobs
        if pid is not None:
            jobs_raw = await call(
                f"radar_list_jobs(product_id={pid})",
                lambda: buildsystem_jobs_tools.radar_list_jobs(client, pid),
            )
            jobs = unwrap(jobs_raw)
            if jobs:
                print(f"  list_jobs(proteto): {len(jobs)} jobs (sample: {getattr(jobs[0], 'name', '?')})")

        # 5. list_servers
        servers_raw = await call("radar_list_servers", lambda: servers_tools.radar_list_servers(client))
        servers = unwrap(servers_raw)
        if servers:
            print(f"  list_servers: {len(servers)} servers")

        # 6. THE killer flow: resolve_jenkinsfile
        target = "https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/GeneralTesting/job/BullsEyeTesting/"
        resolved = await call(
            "radar_resolve_jenkinsfile(BullsEyeTesting)",
            lambda: composite_tools.radar_resolve_jenkinsfile(
                client, ResolveJenkinsfileInput(jenkins_url=target),
            ),
        )
        if resolved:
            print(f"  resolved: repo={getattr(resolved,'repo_owner','?')}/{getattr(resolved,'repo_name','?')}")
            print(f"            scm_script_path={getattr(resolved,'scm_script_path','?')}")
            print(f"            job_id={getattr(resolved,'job_id','?')}")

        # 7. list_milestones (uses the BuildMilestone endpoint)
        from radar_mcp.tools import promotion_tools
        ms_raw = await call("radar_list_milestones", lambda: promotion_tools.radar_list_milestones(client))
        milestones = unwrap(ms_raw)
        if milestones:
            print(f"  list_milestones: {len(milestones)} milestones")

        # 8. permissions check
        perms = await call(
            "radar_permissions",
            lambda: permissions_tools.radar_permissions(client),
        )
        if perms:
            print(f"  permissions: is_root={getattr(perms, 'is_root', '?')}")

        print()
        print(f"PASS: {len(results['pass'])}  FAIL: {len(results['fail'])}  SKIP: {len(results['skip'])}")
        for label in results["pass"]:
            print(f"  PASS  {label}")
        for label, err in results["fail"]:
            print(f"  FAIL  {label}: {err}")
        return 0 if not results["fail"] else 3


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
