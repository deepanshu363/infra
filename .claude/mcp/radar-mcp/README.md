# radar-mcp

MCP server that exposes the Orbit Radar REST API as Claude-callable tools. Wires the 248-endpoint Radar surface (BuildSystemJob, BuildRecord, BOM, promotions, notifications, Jenkins callbacks, permissions) into a single stdio MCP that any Claude Code session can register and call.

## What it is

`radar-mcp` is a Python (3.11+) MCP server, launched via `uv` from `.claude/settings.local.json`. It speaks stdio to Claude, holds a JWT bearer per Radar host (QA or PROD), and exposes 53 typed tools whose docstrings double as the LLM-visible descriptions. Every Radar response is parsed through pydantic; every write goes through a single chokepoint (`RadarClient.write_guard`) that enforces the QA/PROD policy and appends to an audit log.

## Why it exists

We used to crawl Jenkins XML through a 29-minute PowerShell catalog workflow to answer "what Jenkinsfile does this job use?". Radar already knows the answer in a single REST call (`/api/BuildSystemJob/GetBuildSystemJobsByProductId` returns `RepoOwner`, `RepoName`, `ScmScriptPath`, `ScmIncludes` per job). Wrapping that in an MCP collapses the catalog workflow to sub-second and makes the rest of the Radar surface chainable from a chat session - resolve a Jenkins URL, find the matching BuildRecord, pull its BOM, diff against the previous release, all without leaving the chat.

This MCP is also the backbone for `validate-release` Phase 2-4 (job discovery, trigger-and-wait, audit).

## Install

### Prerequisites

- Python 3.11 or newer on `PATH`
- `uv` (the install script will fetch it if missing)
- Service-account credentials for Radar (the same `svc-pdsval-test` used for Jenkins)

### Bootstrap

From a fresh PowerShell shell:

```powershell
cd C:\Users\DeepanshuAggarwal\jarvis\.claude\mcp\radar-mcp
.\scripts\install.ps1
```

The script will:

1. Verify Python 3.11+.
2. Install `uv` if missing.
3. Create a `.venv` and `uv pip install -e .[dev]`.
4. Run `python -m radar_mcp --version` to confirm import.
5. Print the JSON snippet to paste into `.claude/settings.local.json`.

It will NOT write your credentials anywhere - you paste those manually.

### Register in settings.local.json

Recommended: two entries, one per environment, so tool names show the env explicitly.

```json
"mcpServers": {
  "radar-qa": {
    "command": "uv",
    "args": [
      "--directory",
      "C:/Users/DeepanshuAggarwal/jarvis/.claude/mcp/radar-mcp",
      "run",
      "python",
      "-m",
      "radar_mcp"
    ],
    "env": {
      "RADAR_BASE_URL": "https://radar-qa.orbit.corp.entsec.com:8080/v1",
      "RADAR_USER": "svc-pdsval-test",
      "RADAR_PASSWORD": "<paste from vault: orbit_radar_cred>"
    }
  },
  "radar-prod": {
    "command": "uv",
    "args": [
      "--directory",
      "C:/Users/DeepanshuAggarwal/jarvis/.claude/mcp/radar-mcp",
      "run",
      "python",
      "-m",
      "radar_mcp"
    ],
    "env": {
      "RADAR_BASE_URL": "https://radar.orbit.corp.entsec.com:8080/v1",
      "RADAR_USER": "svc-pdsval-test",
      "RADAR_PASSWORD": "<paste from vault: orbit_radar_cred>"
    }
  }
}
```

The same shape is in [settings.local.json.template](settings.local.json.template) as a copy-paste source.

After saving, run `/mcp` in Claude Code to verify both `radar-qa` and `radar-prod` come up green.

### Environment variables

| Name | Required | Default | Notes |
|---|---|---|---|
| `RADAR_BASE_URL` | yes | - | Must start with `https://`. Used to classify QA vs PROD. |
| `RADAR_USER` | yes | - | Service or LDAP user (e.g. `svc-pdsval-test`). |
| `RADAR_PASSWORD` | yes | - | Held as pydantic `SecretStr`; never logged. |
| `RADAR_AUTH_MODE` | no | `auto` | `service` (AuthenticateService only), `ldap` (Authenticate only), or `auto` (service first, fall back to LDAP on 401). |
| `RADAR_REQUEST_TIMEOUT_SEC` | no | `30` | httpx per-request timeout. |
| `RADAR_CACHE_TTL_SEC` | no | `300` | Default TTL for catalog caches. |
| `RADAR_LOG_LEVEL` | no | `INFO` | `DEBUG`, `INFO`, `WARNING`, `ERROR`, `CRITICAL`. |
| `RADAR_AUDIT_LOG_PATH` | no | `.claude/state/radar-mcp-audit.log` | JSON-lines audit log. |

## QA / PROD policy

The server classifies the target environment from `RADAR_BASE_URL` at startup. URLs containing `-qa.`, `-dev.`, or `qa-` are `qa`; everything else is `prod`. Policy then differs per tool class:

| Tool class | QA behavior | PROD behavior |
|---|---|---|
| Reads (`radar_list_*`, `radar_get_*`, `radar_search_*`, `radar_whoami`, `radar_permissions`, `radar_health`) | Auto-fires. | Auto-fires. |
| Writes (job CRUD, promotions, notifications, Jenkins callbacks, `radar_raw` with POST/PUT/PATCH/DELETE) | Auto-fires; logged to audit. | Requires `confirm_prod_write=True`. Without it, the call raises `RadarProdWriteRequiresConfirmation` and the audit log records a `blocked` entry. Claude must call `AskUserQuestion` to get explicit yes before retrying with `confirm_prod_write=True`. |
| Script-console (`radar_run_script_on_server`, `radar_bulk_run_script`) | Auto-fires; logged. | BANNED outright. Raises `RadarProdScriptForbidden`. There is no confirmation flag - PROD script execution is not available through this MCP. Use the `jenkins-job` skill if truly required. |

The contract is in `RadarClient.write_guard` (single source of truth) and `RadarClient.assert_not_prod_script`. No domain tool re-implements it.

## Tool catalog

53 tools across 11 modules. Names are stable; descriptions come from the docstrings the LLM sees at registration time.

### Permissions / health (6) - `tools/permissions_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_whoami` | R | Current authenticated identity + JWT expiry. |
| `radar_permissions` | R | Full `LoggedInUserPermissions` response (cached 60s). |
| `radar_health` | R | Probe Radar reachability and JWT validity. |
| `radar_list_groups` | R | Every global Group + ProductGroup template with counts. |
| `radar_get_my_product_access` | R | Per-product access roll-up for the calling user. |
| `radar_check_permission` | R | Dry-run "would this 403?" check. |

### Catalog - products, components, GHE instances (5) - `tools/buildsystem_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_list_products` | R | Every Radar product (cached 5m). |
| `radar_get_product` | R | Resolve one product by id or short_name. |
| `radar_list_components` | R | ComponentConfig rows under a product. |
| `radar_list_github_instances` | R | Active GHE-instance configs (cached 5m). |
| `radar_search_products` | R | Substring search over cached products. |

### Jobs - BuildSystemJob (7) - `tools/buildsystem_jobs_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_list_jobs` | R | Every BuildSystemJob under a product. Carries SCM coordinates (RepoOwner/RepoName/ScmScriptPath). Replaces the Jenkins-XML catalog crawl. Cached 30s. |
| `radar_get_job` | R | One BuildSystemJob by id, fully hydrated. Uncached - reflects latest backend state. |
| `radar_get_job_branches` | R | Live Jenkins branch list (mb pipeline jobs only). |
| `radar_search_jobs` | R | Local regex over cached per-product jobs. |
| `radar_create_job` | W | POST `/BuildSystemJob/Create` - creates Jenkins job + DB row. |
| `radar_update_job` | W | POST `/BuildSystemJob/Update` - re-pushes Jenkins XML. |
| `radar_delete_job` | W | POST `/BuildSystemJob/Delete` - cascade-deletes triggers. |

### Servers - per-product Jenkins (5) - `tools/servers_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_list_servers` | R | Every Jenkins server across all products. |
| `radar_get_server_for_product` | R | Active Jenkins server row for a single product. |
| `radar_get_server_status` | R | Lifecycle status (`Configuring`/`Ready`/`Error`/`Standby`/`Restarting`/`Terminating`). |
| `radar_run_script_on_server` | W | Run a named Groovy script on the product's Jenkins script console. **BANNED on PROD.** |
| `radar_bulk_run_script` | W | Same in parallel across many products. **BANNED on PROD.** |

### Builds - BuildRecord read surface (6) - `tools/builds_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_get_build_record` | R | One BuildRecord by id (or by component+version+buildNumber). |
| `radar_list_build_records` | R | Search/filter BuildRecords (productId, jobId, componentName, since, status). |
| `radar_get_build_steps` | R | Ordered BuildSteps + results. |
| `radar_get_build_artifacts` | R | Artifactory/Fileshare info. |
| `radar_get_latest_build_for_job` | R | Most recent BuildRecord for a BuildSystemJob id. |
| `radar_extract_build_record_id_from_console` | R | Local utility - parse Jenkins console log for the printed BuildRecordId. |

### Jenkins callbacks - write-side BuildRecord (5) - `tools/jenkins_callbacks_tools.py`

These mirror the calls a Jenkins job's `pipeline-common` steps would make. All are writes.

| Tool | R/W | Purpose |
|---|---|---|
| `radar_create_build_record` | W | POST `/Build/Create` - back-fill a BuildRecord. |
| `radar_update_build_status` | W | POST `/Build/BuildResult` - overall build result. |
| `radar_add_build_step` | W | POST `/Build/BuildStep` - add or update one named build step. |
| `radar_post_bom_dependency` | W | Append one dependency row to a build's BOM. |
| `radar_webhook_trigger_job` | W | Trigger an Orbit Jenkins job through Radar's webhook endpoint. |

### BOM (5) - `tools/bom_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_get_bom` | R | Full assembled BOM for a build. Returns `None` on 404. |
| `radar_list_bom_dependencies` | R | One (or every) dependency class - `orbit`/`ecm`/`artifactory`/`code`/`symbol`/`all`. |
| `radar_get_dependency_graph` | R | Renderable upstream dependency graph. |
| `radar_get_external_bom` | R | External-audit BOM view (`/Bom/ExternalBom`). |
| `radar_get_bom_summary` | R | One-shot summary - lock state + dependency counts by class. |

### Tests / quality / security (6) - `tools/tests_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_get_test_results` | R | Functional test records with nested suites + cases. |
| `radar_get_avscan_results` | R | AV scan status + scanned artifacts. |
| `radar_get_defects` | R | Defects / findings. |
| `radar_get_code_coverage` | R | Code coverage results. |
| `radar_get_security_scan` | R | Qwiet AI (ShiftLeft) security scan pointers. |
| `radar_get_full_quality_summary` | R | Rollup of all five above in one call. |

### Promotion / milestones (4) - `tools/promotion_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_list_milestones` | R | All active build milestones. |
| `radar_get_promotions` | R | Full milestone-transition history for one build. |
| `radar_advance_promotion` | W | Advance a build to a new milestone. May trigger downstream Jenkins. |
| `radar_promote_with_notify` | W | Composite - advance milestone, then send notification on success. |

### Notifications / events (3) - `tools/notifications_tools.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_get_recent_notifications` | R | List recent notifications for a product. |
| `radar_send_notification` | W | Subscribe an email to a Radar notification channel. |
| `radar_subscribe_to_event` | R | Long-poll for a milestone change. Read-shaped (no Radar mutation). |

### Escape hatch (1) - `tools/raw_tool.py`

| Tool | R/W | Purpose |
|---|---|---|
| `radar_raw` | R+W | Direct authenticated call to any Radar endpoint. GETs skip the write-guard; POST/PUT/PATCH/DELETE flow through it (so PROD writes still need `confirm_prod_write=True`). |

**Total: 53 tools.** Composite "flow" tools (`radar_resolve_jenkinsfile`, `radar_find_build_for_jenkins_build`, `radar_trigger_and_wait`, `radar_full_release_audit`, etc.) are Wave-C; this README will be updated when they land.

## Common flows

These are real chains a Claude Code session is expected to execute. Each step is a single MCP tool call unless noted.

### Find the Jenkinsfile for a Jenkins job URL

The original 29-minute catalog workflow, now sub-second:

1. `radar_list_products` -> map URL segment `/product/proteto/` to `product.id`.
2. `radar_search_jobs(product_id=<id>, pattern="Artifactory_Test", fields=["name"])` -> JobDto.
3. Read `scm_script_path`, `repo_owner`, `repo_name` directly from the returned row.

Or (when the URL has the full path), do step 1 then `radar_list_jobs` and walk the rows once.

### Audit a release

1. `radar_get_product(short_name="proteto")` -> `product.id`.
2. `radar_list_jobs(product_id=<id>)` -> every active job.
3. For each `job.id`, `radar_get_latest_build_for_job(job_id)` -> latest `buildRecordId`.
4. For each build, `radar_get_full_quality_summary(build_record_id)` -> tests + AV + defects + coverage + security rollup.
5. `radar_get_bom_summary` to confirm BOMs are locked and dependency counts match prior release.

### Trigger and wait for a build (QA only)

1. `radar_webhook_trigger_job(job_id, params)` -> Jenkins kicks the build.
2. Poll: `radar_get_latest_build_for_job(job_id)` until the BuildRecord id advances past the pre-trigger snapshot.
3. `radar_subscribe_to_event(build_record_id, target_milestone="BuildCompleted")` -> long-poll until done or timeout.
4. `radar_get_full_quality_summary(build_record_id)` for the verdict.

### Create a job end-to-end (QA only)

(Wave-C `radar_create_full_job` will collapse these; for now do it manually.)

1. `radar_list_components(product_id)` -> verify the ComponentConfig exists.
2. `radar_list_github_instances` -> pick the right `github_instance_id`.
3. `radar_create_job(...)` with the SCM coordinates and the `component_config_id`.
4. `radar_get_job(id=<new id>)` to confirm and grab the JenkinsUrl.

### Diff BOMs between two builds

(Wave-C `radar_compare_boms` will collapse these.)

1. `radar_get_bom(build_record_id=A)` and `radar_get_bom(build_record_id=B)`.
2. For each `dependency_class`, set-diff by `(name, version)` to surface added / removed / version-changed entries.
3. Pair with `radar_get_dependency_graph` if the chain matters (e.g. why did this transitive dep change?).

### Resolve a console-log mention to a BuildRecord

Many `pipeline-common` steps log `BuildRecordId=<int>` near the end. To pivot from a Jenkins console tail to Radar:

1. `radar_extract_build_record_id_from_console(console_text)` -> id (local parse, no Radar call).
2. `radar_get_build_record(id)` for the full record.

### Find the most recent failed build of a job

1. `radar_get_latest_build_for_job(job_id)` -> latest.
2. If `status != "Success"`, `radar_get_build_steps(build_record_id)` and find the first failing step.
3. `radar_get_defects` and `radar_get_test_results` to see what tripped.

### Send a release notification (PROD requires confirmation)

1. `radar_send_notification(product_id, email, channel)` on QA: auto-fires.
2. On PROD: first call returns `RadarProdWriteRequiresConfirmation`. Ask the user via `AskUserQuestion` with the exact op summary, then retry with `confirm_prod_write=True`.

### Cheap permission probe before a write

1. `radar_check_permission(action="CreateJob", product_id=<id>)` -> bool.
2. If true, proceed with `radar_create_job`; otherwise stop and surface the missing role to the user.

### Catalogue the active validation surface

1. `radar_list_products` -> all products.
2. For each active product, `radar_list_jobs` -> all jobs.
3. Filter to `is_active=true` and group by `scm_script_path` to spot stale Jenkinsfiles.

## Errors

All errors are subclasses of `RadarError` (in `radar_mcp.errors`):

| Class | Trigger | What it means |
|---|---|---|
| `RadarConfigError` | Startup | Missing or invalid `RADAR_*` env vars. Server exits 2. |
| `RadarAuthError` | 401, 403, or transport error during auth | Token rejected or credentials wrong. Re-check vault entry. |
| `RadarNotFoundError` | 404 | Resource not found. Carries `resource` and `identifier`. |
| `RadarConflictError` | 409 | E.g. `BomIsLockedException` - the BOM is sealed. |
| `RadarValidationError` | 400 | Backend rejected the model. Carries parsed `details` when present. |
| `RadarServerError` | 5xx (and unmapped statuses) | Carries `correlation_id` from `X-Correlation-Id`/`X-Request-Id` when Radar emits one. 502/503/504 are retried 3x with exponential backoff before surfacing. |
| `RadarProdWriteRequiresConfirmation` | Write tool on PROD without `confirm_prod_write=True` | Carries the `op_summary`. Message tells Claude to ask the user via `AskUserQuestion` before retrying. |
| `RadarProdScriptForbidden` | `radar_run_script_on_server` or `radar_bulk_run_script` on PROD | Cannot be confirmed past. Use the `jenkins-job` skill if Jenkins script-console access is truly required. |

## Caching

In-memory TTL caches (`cachetools.TTLCache`) keyed per cache name, with per-key in-flight deduplication (concurrent calls share one round-trip). Defined in `radar_mcp/cache.py`:

| Cache | Max entries | TTL | Used by |
|---|---|---|---|
| `products` | 256 | 300s | `radar_list_products`, `radar_search_products`, `radar_get_product`. |
| `servers` | 256 | 300s | (reserved for `radar_list_servers`). |
| `github_instances` | 64 | 300s | `radar_list_github_instances`. |
| `jobs_per_product` | 1024 | 30s | `radar_list_jobs`, `radar_search_jobs`. Invalidated by `radar_create_job`/`radar_update_job`/`radar_delete_job`. |
| `permissions` | 64 | 60s | `radar_whoami`, `radar_permissions`, `radar_get_my_product_access`, `radar_check_permission`. |

Cache busting: write tools that affect a cached surface call `client.cache.invalidate(...)` themselves; consumers do not need to think about it. A future `radar_refresh_cache` tool will wrap `RadarCache.refresh_all()` to wipe everything.

## Audit log

Append-only JSON-lines file, default path `.claude/state/radar-mcp-audit.log` (auto-created with mode `0o600`). One record per write-shaped invocation, written before the HTTP call so blocked PROD writes are also recorded.

Record shape:

```json
{
  "timestamp": "2026-06-10T14:23:01.482000+00:00",
  "env": "qa",
  "tool_name": "radar_create_job",
  "op_summary": "create BuildSystemJob 'Artifactory_Test' under ComponentConfig 12345",
  "status": "success",
  "confirm_prod_write": "n/a",
  "user": "svc-pdsval-test"
}
```

Status is one of `success` | `fail` | `blocked`. `confirm_prod_write` is `"n/a"` on QA, `true`/`false` on PROD. Errors include `error_class` and `error_message`. Writes are serialized within the process via an `asyncio.Lock`.

There is no retention policy in the MCP itself - the file grows forever. Rotate manually or via OS-level logrotate when needed. Tail with `Get-Content -Wait` for live monitoring.

## Troubleshooting

**`radar-mcp` not showing in `/mcp`** - check `.claude/settings.local.json` is valid JSON. Run the command from a terminal: `uv --directory C:/Users/DeepanshuAggarwal/jarvis/.claude/mcp/radar-mcp run python -m radar_mcp --version` should print `radar-mcp 0.1.0`.

**`RadarConfigError: RADAR_BASE_URL must start with https://`** - http is rejected. Set the full QA or PROD URL.

**`RadarAuthError` on every call** - the service-account password expired or rotated. Re-fetch from vault `orbit_radar_cred`, update the env block in `.claude/settings.local.json`, and restart Claude Code (the MCP process is started fresh per session).

**Slow first call (~2-3s)** - normal. The MCP lazy-logs-in on the first request and caches the JWT for the rest of the session. Subsequent calls are fast.

**`RadarProdWriteRequiresConfirmation`** - not a bug. PROD writes need explicit yes from the user. Use `AskUserQuestion` with the op summary, then retry with `confirm_prod_write=True`.

**`RadarProdScriptForbidden`** - not a bug, by design. The script-console tools are read-blocked on PROD entirely. Use the `jenkins-job` skill.

**Audit log missing** - check the parent dir exists and is writable. The MCP creates it on first write; if it cannot, it logs an `OSError` to stderr.

**`mcp SDK not installed`** at startup - rerun `uv pip install -e .[dev]` inside the MCP directory; the SDK is in the runtime deps but a partial install can miss it.

**Token refresh loops** - if you see repeated `auth_refresh_failed` in stderr, the proactive refresh path is failing. Check the JWT clock skew (Radar gates `RefreshToken` on the bearer being currently valid).

## Development

### Test

Unit tests (mocked Radar via `respx`):

```powershell
uv run pytest tests/unit -x
```

Integration tests against real Radar QA (gated; refuses to run if `RADAR_BASE_URL` points at PROD):

```powershell
$env:RADAR_INTEGRATION = "1"
$env:RADAR_BASE_URL = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
$env:RADAR_USER = "svc-pdsval-test"
$env:RADAR_PASSWORD = "<from vault>"
# Optional, enables more tests:
$env:RADAR_INTEGRATION_PRODUCT_ID = "<a QA product id>"
$env:RADAR_INTEGRATION_BUILD_RECORD_ID = "<a recent QA build id>"
uv run pytest tests/integration -x
```

### Lint / typecheck

```powershell
uv run ruff check .
uv run ruff format --check .
uv run mypy
```

### Add a new tool

See [CONTRIBUTING.md](CONTRIBUTING.md). Short version: schema in `schemas/<domain>.py`, async function in `tools/<domain>_tools.py` that takes `(client, args)`, register block, unit test with `respx`. Writes MUST call `client.write_guard` first.

### Quickstart (no MCP wiring)

To verify creds + connectivity without going through Claude Code, run the bundled quickstart:

```powershell
$env:RADAR_BASE_URL = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
$env:RADAR_USER = "svc-pdsval-test"
$env:RADAR_PASSWORD = "<from vault>"
uv run python scripts/quickstart.py
```

It logs in, lists products, and (if reachable) walks the resolve-Jenkinsfile flow against a known QA job URL.
