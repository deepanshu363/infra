"""One-shot: dump Radar BuildConfiguration entries in CDA_TEMPLATES group(s).

Mirrors resolve_one.py setup, points at radar-qa, reads /api/BuildConfiguration/GetValues
and filters to rows whose Group matches /CDA.*TEMPLATE/i. Prints Name + first 200
chars of Value for each match.

READ-only.
"""
from __future__ import annotations

import asyncio
import json
import os
import re
import sys

import httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig


GROUP_RE = re.compile(r"CDA.*TEMPLATE", re.IGNORECASE)


def _row_field(row: dict, *names: str):
    """Return first present field from row, case-insensitive."""
    if not isinstance(row, dict):
        return None
    lower = {k.lower(): v for k, v in row.items()}
    for n in names:
        if n.lower() in lower:
            return lower[n.lower()]
    return None


async def main() -> int:
    os.environ.setdefault(
        "RADAR_BASE_URL", os.environ["RADAR_URL_QA"].rstrip("/") + ":8080/v1"
    )
    config = RadarConfig()  # type: ignore[call-arg]
    http = httpx.AsyncClient(timeout=config.request_timeout_sec)
    auth = AuthManager(config, http)
    cache = RadarCache()
    audit = AuditLogger(config)

    async with RadarClient(config, auth, cache, audit, http_client=http) as client:
        # Try both with and without leading /api — RadarConfig.base_url may already
        # include /v1, and BuildConfiguration is at /api/...
        paths_to_try = [
            "/api/BuildConfiguration/GetValues",
            "api/BuildConfiguration/GetValues",
        ]
        data = None
        last_err = None
        for p in paths_to_try:
            try:
                data = await client.get(p)
                print(f"# Fetched from path: {p}", file=sys.stderr)
                break
            except Exception as e:  # noqa: BLE001
                last_err = e
                print(f"# Path {p} failed: {e}", file=sys.stderr)
        if data is None:
            print(f"ERROR: all paths failed. last error: {last_err}", file=sys.stderr)
            await http.aclose()
            return 1

        # Normalize to a list of dict rows.
        rows = data
        if isinstance(data, dict):
            for key in ("Values", "values", "items", "Items", "data", "results"):
                if key in data and isinstance(data[key], list):
                    rows = data[key]
                    break

        if not isinstance(rows, list):
            print(
                f"# Unexpected payload shape ({type(data).__name__}); raw keys: "
                f"{list(data.keys()) if isinstance(data, dict) else 'n/a'}",
                file=sys.stderr,
            )
            print(json.dumps(data, indent=2)[:2000])
            await http.aclose()
            return 2

        total = len(rows)
        print(f"# Total rows returned: {total}", file=sys.stderr)

        # Show first row shape so we can find the right field names.
        if rows:
            sample = rows[0]
            if isinstance(sample, dict):
                print(
                    f"# Sample row keys: {list(sample.keys())}",
                    file=sys.stderr,
                )
                print(f"# Sample row: {json.dumps(sample)[:400]}", file=sys.stderr)
            else:
                print(f"# Sample row type: {type(sample).__name__} = {sample!r}", file=sys.stderr)

        # Collect distinct Groups membership counts.
        groups_seen: dict[str, int] = {}
        for r in rows:
            gs = _row_field(r, "Groups", "groups", "Group", "GroupName") or []
            if isinstance(gs, str):
                gs = [gs]
            for g in gs:
                groups_seen[str(g)] = groups_seen.get(str(g), 0) + 1
        sorted_groups = dict(sorted(groups_seen.items(), key=lambda kv: -kv[1]))
        print(
            f"# Distinct group memberships ({len(sorted_groups)}): "
            f"{json.dumps(sorted_groups, indent=2)}",
            file=sys.stderr,
        )

        matches = []
        for r in rows:
            gs = _row_field(r, "Groups", "groups", "Group", "GroupName") or []
            if isinstance(gs, str):
                gs = [gs]
            if any(GROUP_RE.search(str(g)) for g in gs):
                matches.append(r)

        print(f"# Matched CDA*TEMPLATE rows: {len(matches)}", file=sys.stderr)
        print("=" * 80)
        for r in matches:
            name = _row_field(r, "Key", "Name", "name", "key")
            value = _row_field(r, "Value", "value", "Data", "data")
            groups = _row_field(r, "Groups", "groups", "Group", "GroupName")
            v_str = "" if value is None else str(value)
            preview = v_str[:200].replace("\n", "\\n")
            print(f"[groups={groups}] name={name!r}")
            print(f"  value({len(v_str)} chars): {preview}")
            print("-" * 80)

    await http.aclose()
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
