# Radar MCP - design (for approval before build)

## Goal

Expose the Radar REST API as a Claude-callable MCP server so QA engineers can chain dependent operations across the 248 documented Radar endpoints + 10 composite flow tools, without writing PowerShell scripts each time. Drive `validate-release` Phase 2-4 from this instead of crawling Jenkins XML.

## Approval ask

This design will produce ~50 MCP tools + ~3000 LOC of Python + tests. Before building, please skim and approve the:

1. **Tech stack** (Python + httpx + pydantic + official `mcp` SDK + pytest+respx)
2. **Tool surface** (the 50 tools below — anything missing? anything you'd cut?)
3. **Project layout** (one file per Radar domain, mirrors the flow doc structure)
4. **Auth approach** (10-year service-account token from Vault, loaded from `settings.local.json`; no per-call login)
5. **Build sequencing** (3 build waves with verify gates between — described below)

If happy, reply "go". I'll burn ~3-5M tokens producing the working MCP + tests in the next message.

---

## 1. Tech stack

| Concern | Pick | Why |
|---|---|---|
| Language | Python 3.11+ | Matches pdsValidation, easier to debug than TS, fits Deepanshu's ecosystem |
| MCP SDK | Official `mcp` Python SDK | First-party, well-supported |
| HTTP client | `httpx.AsyncClient` | Async-native, retries via `tenacity`, easy to mock |
| Schemas | `pydantic` v2 | Generates JSON Schema for MCP tool inputs/outputs automatically |
| Caching | `cachetools.TTLCache` | Tiny, in-memory, no separate service |
| Tests | `pytest` + `respx` (HTTP mock) | Standard, mocks at the request layer |
| Logging | `structlog` -> `.claude/state/radar-mcp.log` | JSON logs, easy to grep |
| Distribution | stdio MCP launched from `settings.local.json` | No separate process to manage, same pattern as atlassian/github MCPs |

## 2. Tool surface (~50 tools)

Grouped by Radar domain (10 domains + composite + raw escape hatch). Each is an async Python function with pydantic input + output models, exposed as an MCP tool with a docstring Claude will see as the description.

### Auth / health (3)
- `radar_whoami` — return current user + permissions summary
- `radar_permissions` — full `LoggedInUserPermissions` response (global + per-product)
- `radar_health` — is Radar reachable + auth valid (no-op call)

### Catalog (5) — Products / Components / Github instances
- `radar_list_products` — cached 5m
- `radar_get_product(id_or_short_name)`
- `radar_list_components(productId)`
- `radar_list_github_instances` — cached 5m
- `radar_search_products(query)` — substring on ShortName / FullName

### Jobs (6) — BuildSystemJob (covers the SCM-discovery use case)
- `radar_list_jobs(productId)` — **the killer tool, replaces our 29-min catalog workflow**; returns every job with `ScmScriptPath`, `RepoOwner`, `RepoName`, etc
- `radar_get_job(id)`
- `radar_create_job(productId, componentConfigId, name, type, scmScriptPath, ...)` — **WRITE**
- `radar_update_job(id, ...)` — **WRITE**
- `radar_delete_job(id)` — **WRITE** (Jenkins job deletion propagates)
- `radar_get_job_branches(id)` — live list (proxies to Jenkins)
- `radar_search_jobs(name_pattern, productId=None)` — regex over all/per-product

### Servers (5) — Jenkins instance per product
- `radar_list_servers` — all products → URLs
- `radar_get_server_for_product(productId)`
- `radar_get_server_status(productId)` — Configuring | Ready | Error | Standby | Restarting | Terminating
- `radar_run_script_on_server(productId, groovy)` — Jenkins script console via Radar
- `radar_bulk_run_script(productIds[], groovy)` — parallel script exec, cap 16

### Builds (6) — BuildRecord lifecycle (read-side; create-side is in composite)
- `radar_get_build_record(id)` — full BuildRecord
- `radar_list_build_records(productId?, jobId?, componentName?, since?, status?, limit=50)` — search
- `radar_get_build_steps(buildRecordId)` — ordered BuildSteps + results
- `radar_get_build_artifacts(buildRecordId)`
- `radar_get_latest_build_for_job(jobId)`
- `radar_extract_build_record_id_from_console(consoleText)` — utility parser (mirrors pipeline-common pattern)

### BOM (5) — the Bill-of-Materials surface you specifically asked about
- `radar_get_bom(buildRecordId)` — full BomDto including all children
- `radar_list_bom_dependencies(buildRecordId, type='all|orbit|ecm|artifactory|code|symbol')`
- `radar_get_dependency_graph(buildRecordId, depth=2)` — recursive upstream graph
- `radar_get_external_bom(buildRecordId)` — public-shape BOM (the `/Bom/ExternalBom` view)
- `radar_compare_boms(buildRecordIdA, buildRecordIdB)` — diff two builds — composite

### Tests / Quality / Security (6)
- `radar_get_test_results(buildRecordId)`
- `radar_get_avscan_results(buildRecordId)`
- `radar_get_defects(buildRecordId)`
- `radar_get_code_coverage(buildRecordId)`
- `radar_get_security_scan(buildRecordId)`
- `radar_get_full_quality_summary(buildRecordId)` — rollup of all above in 1 tool call

### Promotion / Milestones (4)
- `radar_list_milestones`
- `radar_get_promotions(buildRecordId)`
- `radar_advance_promotion(buildRecordId, milestone)` — **WRITE**, may trigger Jenkins
- `radar_promote_with_notify(buildRecordId, milestone, slackChannel?)` — composite

### Permissions (3)
- `radar_list_groups`
- `radar_get_my_product_access` — which products can I act on
- `radar_check_permission(action, productId?)` — dry-run "would this 403?"

### Notifications / Webhooks (3)
- `radar_get_recent_notifications(productId, limit=20)`
- `radar_send_notification(productId, message, channel='gchat|slack|email')`
- `radar_subscribe_to_event(event, timeoutSec)` — long-poll for status changes

### Composite "flow" tools (10) — the high-value ones for dependent-chain testing
- `radar_resolve_jenkinsfile(jenkinsUrl)` — Jenkins URL → `{repo, branch, scmScriptPath, gheBlobUrl}` (1-call replacement for the catalog workflow)
- `radar_find_build_for_jenkins_build(jenkinsUrl, buildNumber)` — Jenkins build → Radar BuildRecord
- `radar_get_full_build_picture(buildRecordId)` — BuildRecord + steps + BOM + tests + defects in 1 response (replaces 6 separate calls)
- `radar_enumerate_active_validation_surface()` — every active job, every active product (replaces the test-suite-catalog workflow entirely)
- `radar_trigger_and_wait(jobId, params={}, timeoutSec=3600)` — trigger via WebhookJobTrigger + poll BuildRecord until complete
- `radar_full_release_audit(productId)` — all jobs + latest builds + BOM deltas vs previous release + failing tests
- `radar_find_first_failed_step(buildRecordId)` — parse BuildSteps for first FAILED
- `radar_list_recent_failures(productId, sinceHours=24)` — failed BuildRecords in window
- `radar_dependency_consumers(buildRecordId)` — who downstream depends on this build (reverse-graph)
- `radar_create_full_job(productId, componentName, jobName, repo, scmScriptPath, branch)` — end-to-end (Component + ComponentConfig + BuildSystemJob in one orchestrated call)

### Escape hatch (1)
- `radar_raw(method, path, body?, query?)` — direct authenticated call for anything not covered above. Returns raw JSON.

**Total: 56 tools.** Big but every one earns its keep based on the 84 composite suggestions from the research agents.

## 3. Project layout

```
.claude/mcp/radar-mcp/
  pyproject.toml                 # uv-managed project
  README.md                      # install / configure / tool catalog
  src/radar_mcp/
    __init__.py
    __main__.py                  # python -m radar_mcp -> stdio server
    server.py                    # MCP wiring; registers every tool from tools/*
    client.py                    # Async Radar REST client (auth, retries, error mapping, caching)
    auth.py                      # Token loading + (optional) refresh
    cache.py                     # TTLCache wrappers with named TTLs
    config.py                    # Pydantic Settings, reads RADAR_BASE_URL + RADAR_TOKEN from env
    errors.py                    # RadarAuthError / NotFound / Conflict (BomLocked) / ServerError / RadarError
    schemas/                     # Pydantic models, one file per domain
      __init__.py
      catalog.py                 # Product, Component, ComponentConfig, GithubInstance
      jobs.py                    # BuildSystemJob, JobBranch
      servers.py                 # Server, ServerStatus
      builds.py                  # BuildRecord, BuildStep, BuildArtifact
      bom.py                     # Bom, CodeExport, OrbitDependency, EcmDependency, etc
      tests.py                   # TestResult, AVScan, Defect, CodeCoverage, SecurityScan
      promotion.py
      permissions.py
      notifications.py
    domains/                     # Internal API client methods (low-level)
      __init__.py
      auth.py
      catalog.py
      jobs.py
      servers.py
      builds.py
      bom.py
      tests.py
      promotion.py
      permissions.py
      notifications.py
    tools/                       # MCP tool registration (high-level, with docstrings Claude sees)
      __init__.py
      auth_tools.py              # whoami, permissions, health
      catalog_tools.py
      jobs_tools.py
      servers_tools.py
      builds_tools.py
      bom_tools.py
      tests_tools.py
      promotion_tools.py
      permissions_tools.py
      notifications_tools.py
      composite_tools.py         # the 10 cross-domain flow tools
      raw_tool.py                # radar_raw escape hatch
  tests/
    conftest.py                  # fixtures: mocked Radar (respx), real Radar (integration marker)
    unit/
      test_auth.py
      test_cache.py
      test_client_errors.py
      test_<domain>_tools.py     # one per tools/ file - ~10 files
    integration/
      conftest.py                # only runs when RADAR_INTEGRATION_TOKEN env set
      test_smoke.py              # whoami + list_products + list_jobs_for_known_product
      test_composite_flows.py    # resolve_jenkinsfile, find_build_for_jenkins_build, etc
  scripts/
    install.ps1                  # uv venv + uv pip install + register in settings.local.json
    quickstart.py                # one-shot demo: auth + list products + resolve jenkinsfile
```

## 3a. Environment-aware write policy (NEW — per user direction)

**Rule** (locked, see `feedback_qa_prod_write_policy.md`):
- **QA**: reads + writes both auto-OK. The MCP fires writes without asking.
- **PROD**: reads auto-OK. Writes require explicit user confirmation each time.

**Detection**: at MCP startup, classify `RADAR_BASE_URL`:
- URL contains `-qa.` or `-dev.` or `qa-` → `RADAR_ENV=qa`
- otherwise → `RADAR_ENV=prod`

**Mechanism** — every write-shaped tool takes a `confirm_prod_write: bool = False` argument. Implementation:

```python
async def _write_guard(self, op_summary: str, confirm_prod_write: bool) -> None:
    if self.env == "qa":
        log.info("write_executed", op=op_summary, env="qa")
        return                              # auto-OK
    # PROD branch
    if not confirm_prod_write:
        raise RadarProdWriteRequiresConfirmation(
            f"PROD write blocked. Operation: {op_summary}. "
            f"Re-call this tool with confirm_prod_write=True ONLY after getting "
            f"explicit user approval. Do not auto-approve."
        )
    log.warning("prod_write_executed", op=op_summary, confirmed=True)
```

The error message tells Claude exactly what to do (ask the user). Claude must NEVER auto-set `confirm_prod_write=True` without user dialogue. Asking happens via `AskUserQuestion` with the exact op summary in the question text.

**Affected tools** (all PROD-write-gated):
- `radar_create_job`, `radar_update_job`, `radar_delete_job`
- `radar_advance_promotion`, `radar_promote_with_notify`
- `radar_send_notification`
- `radar_run_script_on_server`, `radar_bulk_run_script` (Jenkins script console — extra dangerous on PROD)
- `radar_trigger_and_wait` (triggers a build — a write event)
- `radar_create_full_job` (composite)
- `radar_raw` when `method` ∈ {POST, PUT, PATCH, DELETE}

**Read tools** (`radar_list_*`, `radar_get_*`, `radar_search_*`, `radar_resolve_*`, `radar_find_*`, `radar_enumerate_*`) ignore the env entirely — always run.

**One-MCP-per-env or one-MCP-for-both?** Recommend **one MCP per env, two `mcpServers` entries in settings.local.json**:

```json
"mcpServers": {
  "radar-qa":   { "command": "uv", "args": ["...", "python", "-m", "radar_mcp"],
                  "env": { "RADAR_BASE_URL": "https://radar-qa.orbit.corp.entsec.com:8080/v1",
                           "RADAR_TOKEN": "<qa token>" } },
  "radar-prod": { "command": "uv", "args": ["...", "python", "-m", "radar_mcp"],
                  "env": { "RADAR_BASE_URL": "https://radar.orbit.corp.entsec.com:8080/v1",
                           "RADAR_TOKEN": "<prod token>" } }
}
```

Tool names become `radar-qa__list_products` vs `radar-prod__list_products` so it's visually obvious which env you're hitting. The `confirm_prod_write` flag stays — defence in depth, in case someone misconfigures.

## 4. Auth approach

- **Primary**: read `RADAR_TOKEN` from env (loaded by Claude Code from `.claude/settings.local.json`). 10-year service-account token from Vault (`orbit_radar_cred`). No per-call login.
- **Fallback**: if `RADAR_USER` + `RADAR_PASS` are set instead, MCP startup calls `/Membership/AuthenticateService` once and caches the JWT.
- **Refresh**: not needed for the service-account token (10-year expiry). For password-auth fallback, call `/RefreshToken` 5 min before expiry.
- **Header**: `Authorization: Bearer <jwt>` on every request.
- **Storage**: only in memory; never written to disk; redacted from all logs.

`settings.local.json` registration:
```json
"mcpServers": {
  "radar": {
    "command": "uv",
    "args": ["--directory", "C:/Users/DeepanshuAggarwal/jarvis/.claude/mcp/radar-mcp", "run", "python", "-m", "radar_mcp"],
    "env": {
      "RADAR_BASE_URL": "https://radar.orbit.corp.entsec.com:8080/v1",
      "RADAR_TOKEN": "<from vault, paste once>"
    }
  }
}
```

## 5. Build sequencing (3 waves, with verify gates)

### Wave A — Infrastructure (1 agent + me)
Files: `pyproject.toml`, `__main__.py`, `server.py`, `client.py`, `auth.py`, `cache.py`, `config.py`, `errors.py`, `tests/conftest.py`.
Verify: `python -m radar_mcp --help` runs; unit tests for client + auth pass with mocked HTTP.

### Wave B — Domain modules (10 parallel agents)
Each agent writes one `domains/<name>.py` + one `schemas/<name>.py` + one `tools/<name>_tools.py` + one `tests/unit/test_<name>_tools.py`. Strict pydantic schemas, full docstrings, mocked tests.
Verify: full unit-test suite green; tool count matches design (56 tools registered).

### Wave C — Composite flow tools + raw + docs (2 agents + me)
- Agent 1: writes `tools/composite_tools.py` (10 cross-domain tools) + their tests.
- Agent 2: writes `tools/raw_tool.py` + tests, plus README.
- Me: writes the install script, registers in `settings.local.json`, runs integration smoke against QA Radar.

Verify: real Radar QA integration test passes for `whoami`, `list_products`, `resolve_jenkinsfile(<known QA job URL>)`, `get_full_build_picture(<known recent buildRecordId>)`.

## 6. What I'll deliver

After Wave C:
- A working `radar-mcp` Python package installable via `uv`
- All 56 tools callable from Claude in any session that has the MCP registered
- ~3000 LOC + ~1500 LOC of tests (~70% coverage target)
- README with quickstart + tool catalogue + troubleshooting
- Integration test demonstrating 3-4 of the composite flows end-to-end against real QA Radar
- A 1-page "before/after" doc showing how this replaces the catalog workflow + Jenkins XML crawls

## 7. Risks + mitigations

| Risk | Mitigation |
|---|---|
| Radar API drift (endpoint renamed) | Escape hatch (`radar_raw`) keeps the MCP usable; CI integration tests catch breakage |
| Service-account token leak (10-year expiry is scary) | Read-only env var; never logged; revoke + re-mint via `IssueToken` console app; consider rotating to a shorter-lived token if QA-only usage |
| Caching staleness (someone creates a job, MCP shows stale list for 30s) | Short TTLs (30s for jobs); explicit `radar_refresh_cache()` tool |
| Tool surface too large for Claude's context | Tools are lazily loaded per call; descriptions are short; group tools by domain so Claude can ignore irrelevant ones |
| Workflow synth-agent stalls again (like the catalog workflow) | All synthesis happens in deterministic PowerShell/Python scripts, NOT agents. Agents do code-writing in parallel; I assemble outputs. |
| Tests against real Radar hit prod by accident | Integration tests are gated on `RADAR_BASE_URL` containing `radar-dev` or `radar-qa`; refuses prod URL |

## 8. Estimated cost

- Wave A: ~300K tokens, 1 agent
- Wave B: ~3M tokens, 10 agents (each writes ~300 LOC + tests)
- Wave C: ~500K tokens, 2 agents
- Synthesis + integration: my context, ~100K tokens

Total: **~4M tokens, 1-2 hours wall-clock**, 13 agents.

---

**Ready to build?** If yes, I'll launch Wave A in the next message. If you want to cut/add tools first, tell me which.
