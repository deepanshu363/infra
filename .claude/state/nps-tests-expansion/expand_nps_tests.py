"""Driver for NPS_Tests Ashbourn-label expansion.

Subcommands (run via -m or python expand_nps_tests.py <cmd>):

  resolve-template   Resolve product=proteto, find NPS_Tests/w2k22-orbit job,
                     fetch full JobDto, persist to template.json.
  compute-gap        Compute MISSING_LABELS = (PDF labels) - (live NPS_Tests jobs).
                     Persists missing-labels.json. PDF labels are hardcoded below.
  create-qa          Loop radar_create_job over MISSING_LABELS on QA. Persists
                     created-qa.jsonl (one row per attempt). Resume-safe: skips
                     labels already present in created-qa.jsonl with status=ok.
  create-prod        Same as create-qa but routes to PROD and requires
                     confirm_prod_write=True per call. Run separately.

State files (all under c:/Users/DeepanshuAggarwal/jarvis/.claude/state/nps-tests-expansion/):
  template.json           - JobDto of the template, plus product_id resolved
  live-jobs-{env}.json    - NPS_Tests folder snapshot per env
  missing-labels.json     - the gap list (computed against QA live jobs by default)
  created-{env}.jsonl     - per-label create attempt log

Env vars consumed:
  RADAR_USER, RADAR_PASSWORD     - service account creds (same on QA + PROD)
  RADAR_BASE_URL                 - overridden per subcommand (qa vs prod)
"""
from __future__ import annotations

import asyncio
import json
import os
import re
import sys
from pathlib import Path
from typing import Any

import httpx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarError
from radar_mcp.schemas.buildsystem import SearchProductsInput
from radar_mcp.schemas.buildsystem_jobs import (
    CreateJobInput,
    GetJobInput,
    ListJobsInput,
    SearchJobsInput,
)
from radar_mcp.tools.buildsystem_jobs_tools import (
    radar_create_job,
    radar_get_job,
    radar_list_jobs,
    radar_search_jobs,
)
from radar_mcp.tools.buildsystem_tools import radar_search_products

STATE_DIR = Path(__file__).parent
PRODUCT_SHORT_NAME = "proteto"
TEMPLATE_JOB_NAME = "w2k22-orbit"
NPS_TESTS_FOLDER_MARKER = "NPS_Tests"  # appears in JenkinsUrl Url field

QA_BASE_URL = "https://radar-qa.orbit.corp.entsec.com"
PROD_BASE_URL = "https://radar.orbit.corp.entsec.com"

# Verbatim VM list from the Ashbourn migration PDF (case-sensitive).
PDF_LABELS: list[str] = [
    # Windows ARM / 2016
    "w11ARM64-orbit",
    "w2k16-avengine-orbit",
    "w2k16-base-orbit",
    "w2k16-bfa-orbit",
    "w2k16-dlp-orbit",
    "w2k16-DXL-orbit",
    "w2k16-ens-orbit",
    "w2k16-ensw-orbit",
    "w2k16-is12-orbit",
    "w2k16-jcmcore-orbit",
    "w2k16-latest-orbit",
    "w2k16-move-orbit",
    "w2k16-orbit",
    "w2k16-ovf-orbit",
    "w2k16-unifiedendpoint-orbit",
    "w2k16-vscore-fips-orbit",
    "w2k16-vscore-orbit",
    # Windows 2022
    "w2k22-avengine-orbit",
    "w2k22-csi-orbit",
    "w2k22-DLPAgent-orbit",
    "w2k22-dlpdiscover-orbit",
    "w2k22-docker-orbit",
    "w2k22-DXL-orbit",
    "w2k22-echelon-orbit",
    "w2k22-ensw-orbit",
    "w2k22-epo-orbit",
    "w2k22-JCM-orbit",
    "w2k22-mvepo-orbit",
    "w2k22-oneDLP-orbit",
    "w2k22-orbit",
    "w2k22-scp-orbit",
    "w2k22-siem-orbit",
    # Linux
    "linux-centos6-orbit",
    "linux-centos7x64-orbit-image-builder",
    "linux-centos9x64-orbit-image-builder",
    "linux-mlos3-orbit",
    "linux-mlos3-tie-orbit",
    "linux-rhel79-orbit",
    "linux-RHELS9x64-orbit-image-builder",
    "linux-sles15sp6x64-orbit",
    "linux-ubuntu22-orbit",
    "linux-ubuntu24-orbit",
    # macOS
    "osx11p23-x11-orbit",
    "osx11p52-x11-orbit",
    "osx11p65-x12-orbit",
    "osx11p65-x12-skyhigh-orbit",
    "osx12p5-x13-orbit",
    "osx12p66-x14-trellix-orbit",
    "osx12p66-x14-trellix-skyhigh-orbit",
    "osx12p66-x14-unifiedendpoint-orbit",
    "osx14p1-x15-orbit",
    "osx15-x26-skyhigh-orbit",
]


def _set_env_for(env: str) -> None:
    """Mutate process env so RadarConfig picks up the right base URL."""
    os.environ["RADAR_BASE_URL"] = QA_BASE_URL if env == "qa" else PROD_BASE_URL
    os.environ.setdefault("RADAR_AUTH_MODE", "auto")
    os.environ.setdefault("RADAR_LOG_LEVEL", "INFO")
    os.environ["RADAR_AUDIT_LOG_PATH"] = str(
        STATE_DIR / f"radar-audit-{env}.log"
    )


async def _client_ctx(env: str):
    _set_env_for(env)
    config = RadarConfig()  # type: ignore[call-arg]
    http = httpx.AsyncClient(timeout=config.request_timeout_sec)
    auth = AuthManager(config, http)
    cache = RadarCache()
    audit = AuditLogger(config)
    client = RadarClient(config, auth, cache, audit, http_client=http)
    return client, http


def _print(label: str, payload: Any) -> None:
    print(f"\n=== {label} ===")
    if hasattr(payload, "model_dump_json"):
        print(payload.model_dump_json(indent=2))
    else:
        print(json.dumps(payload, indent=2, default=str))


def _is_nps_tests_url(url: str | None) -> bool:
    return bool(url) and f"/job/{NPS_TESTS_FOLDER_MARKER}/" in url


async def _resolve_product_id(client: RadarClient, short_name: str) -> int:
    products = await radar_search_products(client, SearchProductsInput(query=short_name))
    # Newer schema uses .hits, older quickstart used .products. Try both.
    rows = getattr(products, "hits", None) or getattr(products, "products", None) or []
    for row in rows:
        if (getattr(row, "short_name", "") or "").lower() == short_name.lower():
            return int(row.id)
    raise RuntimeError(
        f"no product with short_name={short_name!r} in search results: "
        f"{[getattr(r, 'short_name', '?') for r in rows]}"
    )


async def cmd_resolve_template(env: str = "qa") -> int:
    client, http = await _client_ctx(env)
    try:
        async with client:
            product_id = await _resolve_product_id(client, PRODUCT_SHORT_NAME)
            print(f"product_id({PRODUCT_SHORT_NAME})={product_id}")

            # Search jobs whose name exactly matches the template.
            search = await radar_search_jobs(
                client,
                SearchJobsInput(
                    product_id=product_id,
                    pattern=f"^{re.escape(TEMPLATE_JOB_NAME)}$",
                    fields=["name"],
                ),
            )
            # Filter to NPS_Tests folder via JenkinsUrl.
            candidates = [j for j in search.jobs if _is_nps_tests_url(j.url)]
            if not candidates:
                # Fall back to any match — log all.
                print(f"WARN: no NPS_Tests-scoped match; raw matches:")
                for j in search.jobs:
                    print(f"  id={j.id} name={j.name} url={j.url}")
                if not search.jobs:
                    return 2
                candidates = search.jobs

            template = candidates[0]
            print(f"template job: id={template.id} name={template.name} url={template.url}")

            # Re-fetch via GetJob for the freshest, fully-hydrated DTO.
            full = await radar_get_job(client, GetJobInput(id=template.id))
            out = {
                "product_id": product_id,
                "template": full.model_dump(by_alias=False),
            }
            out_name = "template.json" if env == "qa" else f"template-{env}.json"
            (STATE_DIR / out_name).write_text(
                json.dumps(out, indent=2, default=str), encoding="utf-8"
            )
            _print(f"template ({env}) saved to {out_name}", out)
            return 0
    finally:
        await http.aclose()


async def cmd_compute_gap(env: str = "qa") -> int:
    client, http = await _client_ctx(env)
    try:
        async with client:
            # For PROD env, re-resolve the product_id locally — template.json may
            # have been written from QA and product_ids could differ across envs.
            if env == "qa":
                template_blob = json.loads((STATE_DIR / "template.json").read_text("utf-8"))
                product_id = int(template_blob["product_id"])
            else:
                product_id = await _resolve_product_id(client, PRODUCT_SHORT_NAME)
            all_jobs = await radar_list_jobs(client, ListJobsInput(product_id=product_id))
            nps_jobs = [j for j in all_jobs.jobs if _is_nps_tests_url(j.url)]
            live_names = {j.name for j in nps_jobs}
            (STATE_DIR / f"live-jobs-{env}.json").write_text(
                json.dumps(
                    [
                        {"id": j.id, "name": j.name, "url": j.url}
                        for j in nps_jobs
                    ],
                    indent=2,
                ),
                encoding="utf-8",
            )

            missing = [name for name in PDF_LABELS if name not in live_names]
            collisions = [name for name in PDF_LABELS if name in live_names]
            payload = {
                "env": env,
                "product_id": product_id,
                "pdf_label_count": len(PDF_LABELS),
                "live_nps_tests_count": len(live_names),
                "already_present_count": len(collisions),
                "already_present": collisions,
                "missing_count": len(missing),
                "missing_labels": missing,
            }
            out_name = "missing-labels.json" if env == "qa" else f"missing-labels-{env}.json"
            (STATE_DIR / out_name).write_text(
                json.dumps(payload, indent=2), encoding="utf-8"
            )
            _print(f"gap summary ({env})", payload)
            return 0
    finally:
        await http.aclose()


def _load_already_done(env: str) -> set[str]:
    path = STATE_DIR / f"created-{env}.jsonl"
    if not path.exists():
        return set()
    done: set[str] = set()
    for line in path.read_text("utf-8").splitlines():
        if not line.strip():
            continue
        try:
            row = json.loads(line)
        except json.JSONDecodeError:
            continue
        if row.get("status") == "ok" and row.get("name"):
            done.add(row["name"])
    return done


def _append_jsonl(env: str, row: dict) -> None:
    path = STATE_DIR / f"created-{env}.jsonl"
    with path.open("a", encoding="utf-8") as f:
        f.write(json.dumps(row, default=str) + "\n")


def _build_create_input(template: dict, new_name: str) -> CreateJobInput:
    t = template
    gh_id = t.get("github_instance_id")
    if gh_id in (None, "", 0):
        nested = t.get("github_instance") or {}
        gh_id = nested.get("id")
    if gh_id in (None, "", 0):
        raise RuntimeError(
            f"template missing github_instance_id (and nested github_instance.id): "
            f"{json.dumps(t, default=str)[:300]}"
        )
    # build_fork_trust enum is lowercase in CreateJobInput but the read DTO
    # returns title-case ("Permission"). Normalize.
    fork_trust = t.get("build_fork_trust")
    if isinstance(fork_trust, str):
        fork_trust = fork_trust.lower()
    return CreateJobInput(
        component_config_id=int(t["component_config_id"]),
        name=new_name,
        type=t.get("type") or "pipeline",
        scm_provider=t.get("scm_provider") or "git",
        scm_script_path=t["scm_script_path"],
        scm_discovery=t.get("scm_discovery") or "branches",
        scm_includes=t.get("scm_includes") or "*",
        scm_excludes=t.get("scm_excludes") or None,
        repo_name=t["repo_name"],
        repo_owner=t["repo_owner"],
        build_fork_trust=fork_trust,
        build_origin_pr_head=bool(t.get("build_origin_pr_head") or False),
        build_origin_pr_merge=bool(t.get("build_origin_pr_merge") or False),
        build_fork_pr_head=bool(t.get("build_fork_pr_head") or False),
        build_fork_pr_merge=bool(t.get("build_fork_pr_merge") or False),
        active=True,
        branch_build_strategy=t.get("branch_build_strategy") or "Default",
        no_scm_trigger_branch=t.get("no_scm_trigger_branch") or None,
        github_instance_id=int(gh_id),
    )


async def cmd_create(env: str, only: list[str] | None = None) -> int:
    # Template is always read from the env-matching file — ids differ across
    # Radar backends (QA's component_config_id != PROD's, even for the same
    # logical NPS_Tests ComponentConfig).
    template_name = "template.json" if env == "qa" else f"template-{env}.json"
    template_blob = json.loads((STATE_DIR / template_name).read_text("utf-8"))
    template = template_blob["template"]

    missing_path = STATE_DIR / (
        "missing-labels.json" if env == "qa" else f"missing-labels-{env}.json"
    )
    missing_blob = json.loads(missing_path.read_text("utf-8"))
    targets: list[str] = list(missing_blob["missing_labels"])
    if only:
        targets = [name for name in targets if name in only]
        if not targets:
            print(f"no targets after --only filter: {only}")
            return 2

    done = _load_already_done(env)
    targets = [name for name in targets if name not in done]
    print(f"env={env} template_id={template['id']} pending={len(targets)} skipping_done={len(done)}")

    if not targets:
        print("nothing to do")
        return 0

    client, http = await _client_ctx(env)
    confirm_prod = env == "prod"
    try:
        async with client:
            for i, name in enumerate(targets, 1):
                payload = _build_create_input(template, name)
                print(f"\n[{i}/{len(targets)}] {env} create {name!r} ...")
                try:
                    res = await radar_create_job(
                        client, payload, confirm_prod_write=confirm_prod
                    )
                    row = {
                        "status": "ok",
                        "env": env,
                        "name": name,
                        "id": res.id,
                        "jenkins_url": res.jenkins_url,
                    }
                    print(f"  -> id={res.id} url={res.jenkins_url}")
                except RadarError as exc:
                    row = {
                        "status": "error",
                        "env": env,
                        "name": name,
                        "error_type": type(exc).__name__,
                        "error": str(exc),
                    }
                    print(f"  -> ERROR {type(exc).__name__}: {exc}")
                except Exception as exc:  # noqa: BLE001
                    row = {
                        "status": "error",
                        "env": env,
                        "name": name,
                        "error_type": type(exc).__name__,
                        "error": str(exc),
                    }
                    print(f"  -> UNEXPECTED {type(exc).__name__}: {exc}")
                _append_jsonl(env, row)
            return 0
    finally:
        await http.aclose()


def _usage() -> int:
    print(
        "usage: expand_nps_tests.py <resolve-template|compute-gap|create-qa|create-prod> [--only name1,name2]",
        file=sys.stderr,
    )
    return 2


def main() -> int:
    if len(sys.argv) < 2:
        return _usage()
    cmd = sys.argv[1]
    only = None
    for arg in sys.argv[2:]:
        if arg.startswith("--only="):
            only = [s.strip() for s in arg.split("=", 1)[1].split(",") if s.strip()]
    if cmd == "resolve-template":
        return asyncio.run(cmd_resolve_template("qa"))
    if cmd == "resolve-template-prod":
        return asyncio.run(cmd_resolve_template("prod"))
    if cmd == "compute-gap":
        return asyncio.run(cmd_compute_gap("qa"))
    if cmd == "compute-gap-prod":
        return asyncio.run(cmd_compute_gap("prod"))
    if cmd == "create-qa":
        return asyncio.run(cmd_create("qa", only=only))
    if cmd == "create-prod":
        return asyncio.run(cmd_create("prod", only=only))
    return _usage()


if __name__ == "__main__":
    sys.exit(main())
