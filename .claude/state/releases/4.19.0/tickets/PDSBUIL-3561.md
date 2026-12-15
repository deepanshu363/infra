# PDSBUIL-3561 - Ship dockerized service logs (Radar backend, Provisioner, reverse proxies) to GCP Cloud Logging as structured JSON

**Jira:** [PDSBUIL-3561](https://enterprisetools.atlassian.net/browse/PDSBUIL-3561) | Status: **Done** | Updated: 2026-05-28T15:03:15.387-0400 | Refreshed: 2026-06-09T12:40:49Z | Assignee: Rouslan Placella

## Purpose
Right now application logs for radar, provisioner and the orbit/radar nginx proxies live only inside each container and are lost when the container restarts. This ticket pipes those logs into GCP Cloud Logging by (a) installing the Google Cloud Ops Agent on every Radar VM and every orbit-proxy VM via Ansible, (b) reformatting all container output as structured JSON that the Ops Agent can parse (`GcpLogFormatter` in radar-backend, `json_analytics` log_format in both nginx configs), and (c) labeling each container so the Ops Agent can route its log stream to the correct GCP pipeline. The end state: every service produces structured JSON on stdout/stderr, the Ops Agent forwards it to GCP with proper `severity`, `httpRequest`, and Orbit-specific fields (`buildRecordId`, `productId`, `userName`, `tokenId`).

## Issue / Core problem
From the Jira description: *"Right now the application logs for radar, provisioner and orbit proxy are only available in the application, but we should upload them to cloud logging in gcp, so that they can be parsed and aggregated."* Concretely: container logs were unstructured text (radar-backend used a bespoke `[{timestamp}] [{ip}] [{id}] [{user}] [{buildRecordId}] {message}` template via `LoggerWrapper<T>`, nginx used the default `combined` log format), there was no Ops Agent installed, and Docker logs were not labeled so the agent could not tell which container produced which line.

## Requirements (what "done" means)
- Google Cloud Ops Agent is installed on `radar_servers` and `orbit_proxies` hosts (inferred from PRs).
- An ops-agent config exists for each VM type that knows which container is which (inferred from PRs).
- Every dockerized service (`radar-backend`, `radar-client`, `radar-proxy`, `orbit-proxy`, `provisioner-api`, `rabbitmq`) runs with `--label app=<name>` and `--log-opt labels=app` so the label survives into the docker json log file (inferred from PRs). **Note:** memcached (orbit-proxy stack) is NOT in the diff and may end up as `unlabeled_container` in GCP - flagged for QA.
- Radar-backend writes one JSON object per log event with GCP-shaped fields (`severity`, `httpRequest.*`, `buildRecordId`, `userName`, ...) on stdout (inferred from PRs).
- Both nginx configs write per-request access logs in JSON to stdout (inferred from PRs).
- Per-VM ops-agent pipelines route, filter, parse, and re-shape these JSON lines into GCP's expected `severity` + `httpRequest` schema before forwarding (inferred from PRs).
- **Behavioral requirement (systemd):** every service unit now has `StandardOutput=null` / `StandardError=null`. This means `journalctl -u radar-backend` (and similar) will return nothing after this release. Container logs are reached only through the Docker json-file driver and the Ops Agent. QA / operator runbooks that used journalctl need migration.
- **Behavioral requirement (log loss under burst):** every container uses `--log-opt mode=non-blocking --log-opt max-buffer-size=4m`. Under a log-write spike the Docker daemon will DROP log lines rather than block the writing service. This trade-off is now policy.

## What dev changed - per PR

### PR #19 [orbit-delivery]: "[PDSBUIL-3561] Added ops agent"
**Files touched:**
- `Jenkinsfile` (l.5-14) - replace one-off `community.docker` install with `ansible-galaxy install --force -r requirements.yml` so collections AND roles are installed.
- `requirements.yml` (new, l.62-71) - declares the new `googlecloudplatform.google_cloud_ops_agents` role + the existing `community.docker` collection.
- `playbook.yml` (l.42-60) - adds the new `agent` role to both `radar_servers` and `orbit_proxies` plays. Order matters: `agent` runs first so the ops-agent binary AND its `/etc/google-cloud-ops-agent/` config directory exist before per-service roles try to drop their `ops-agent.yaml` into that directory.
- `roles/agent/tasks/main.yml`, `roles/agent/handlers/main.yml` (new) - thin wrapper that calls `googlecloudplatform.google_cloud_ops_agents` with `agent_type: ops-agent`; handler restarts `google-cloud-ops-agent` systemd unit.
- `roles/orbit-proxy/files/ops-agent.yaml` (new, l.99-184) - first cut of the agent config for orbit-proxy VMs: parses Docker JSON logs, splits stdout vs stderr, maps nginx severities.
- `roles/radar/files/ops-agent.yaml` (new, l.356-396) - first cut for radar VMs: parses Docker JSON, fills `jsonPayload.app` from `jsonPayload.attrs.app` (the label), forwards hostmetrics.
- `roles/{orbit-proxy,provisioner,radar-proxy,radar}/files/*.service.j2` - every systemd unit gets `StandardOutput=null` / `StandardError=null` (systemd journal was capturing nothing useful and is now expressly silenced), `--label app=<name>`, `--log-opt max-buffer-size=4m`, `--log-opt mode=non-blocking`, `--log-opt labels=app` on the docker run. Provisioner role also gets `--label app={{ item.service_name }}` (one provisioner.service.j2 is templated per service in `loop`).
- `roles/orbit-proxy/tasks/main.yml`, `roles/radar/tasks/main.yml` - copy the new `ops-agent.yaml` to `/etc/google-cloud-ops-agent/config.yaml` and notify the restart handler.
- `roles/radar-proxy/files/nginx.conf` (l.279-323) - reshapes the inline radar-side nginx to write structured JSON to `/dev/stdout` via a new `log_format json_analytics`. Also raises `error_log /dev/stderr info;` from the default `warn` level (this is the source of the keepalive / dropped-connection noise that PR #21's `parse_keepalives` and `parse_dropped_connections` parsers exist to handle). Drops the `user nginx;` and `pid /run/nginx.pid;` directives - nginx now runs as the container's default user; verify any mounted certs / conf.d files are readable by that user.
- `group_vars/{dev,prod,qa}/orbit_proxy.yml` - bumps `orbit_reverse_proxy_version` 1.0.0.62 -> 1.0.0.64.

**In plain English:** This is the infrastructure half. It installs the Ops Agent on every relevant VM, labels every container so the agent knows which app it came from, switches container logging to non-blocking with a buffer (so a slow agent can never wedge a service), silences systemd's journal capture of these services, and lays down the first version of the per-VM ops-agent pipelines. Side-effect: nginx error verbosity is raised to `info`, which produces visibly more stderr - the second PR (#21) handles that.

### PR #21 [orbit-delivery]: "[PDSBUIL-3561] Added log ingestion pipelines"
**Files touched:**
- `roles/orbit-proxy/files/ops-agent.yaml` - replaces the single regex-based stderr parser with four parsers (`parse_lua_errors`, `parse_nginx_errors`, `parse_dropped_connections`, `parse_keepalives`) tried in order, adds a `set_gcp_http_request_fields` processor that promotes the JSON fields from access-log lines into GCP's well-known `httpRequest.*` shape (so the GCP UI shows them in the dedicated columns), and changes the default `severity` fallback from ERROR to INFO so a parser miss isn't flagged as an error.
- `roles/radar/files/ops-agent.yaml` - rewrites the radar-VM pipeline from a single `docker_stdout` pipeline into 5 named pipelines, one per (container, stream): `radar_backend_log`, `radar_client_access_log`, `radar_client_error_log`, `radar_proxy_access_log`, `radar_proxy_error_log`. Each uses a `filter_radar_*` "include only this app" processor so cross-container leaks are impossible. Adds a `promote_gcp_fields` processor that lifts radar-backend's pre-shaped `httpRequest`/`severity`/`trace`/etc. out of jsonPayload to top-level GCP fields.
- `roles/radar-proxy/files/nginx.conf` (l.193-201) - `request_time` is wrapped in quotes and given the `s` suffix so it becomes a GCP `Duration` string (`"0.0123s"`) instead of a bare number.
- `roles/orbit-proxy/files/orbit-proxy.service.j2` - adds `--label app=orbit-proxy` + `--log-opt labels=app` (orbit-proxy service was missed in PR #19).
- `group_vars/{dev,prod,qa}/orbit_proxy.yml` - bumps reverse-proxy 1.0.0.64 -> 1.0.0.65 (picks up PR #39).
- `group_vars/dev/radar.yml` - `backend_version: 0.0.0.772 -> 0.0.0.793` (picks up PRs #870 and #872). **Diff does NOT show `group_vars/qa/radar.yml` or `group_vars/prod/radar.yml` being bumped.** If only `dev` got the bump, the Serilog/GcpLogFormatter code path is NOT live in QA/PROD until a follow-up version bump - critical for test planning (see QA Question).

**In plain English:** This is the second-pass tuning of the agent pipelines now that the dev has seen real log lines flowing through. The radar-side pipeline is split per container so each can be parsed differently, and the GCP `httpRequest` shape is produced explicitly so the GCP UI lights up the request explorer. The radar-backend version bump is only confirmed for `dev`.

### PR #38 [orbit-reverse-proxy]: "[PDSBUIL-3561] Write logs in JSON format"
**Files touched:**
- `src/nginx.conf` - swaps the default `access_log /dev/stdout;` for an explicit `log_format json_analytics escape=json` block (same shape as the radar-proxy config in PR #19) and points access_log at it.

**In plain English:** Makes the orbit-reverse-proxy container emit access logs as JSON, matching the format the new ops-agent pipeline expects.

### PR #39 [orbit-reverse-proxy]: "[PDSBUIL-3561] Updated `request_time` to gcp format"
**Files touched:**
- `src/nginx.conf` (l.9) - one-liner: `'"request_time":$request_time,'` -> `'"request_time":"${request_time}s",'`. Same fix as the radar-proxy half of PR #21.

**In plain English:** Trivial fix-up: GCP expects `httpRequest.latency` as a duration string ("0.0123s"), not a number. Same wrap as PR #21's radar-proxy fix. The intermediate `1.0.0.63` image (PR #38 only, before #39) was never deployed to any environment - the `group_vars` jumps go 1.0.0.62 -> 1.0.0.64 -> 1.0.0.65, skipping .63.

### PR #870 [radar-backend]: "[PDSBUIL-3561] Use serilog"
**Files touched (largest in this ticket; the meaningful structural changes):**
- `RadarBackend/Helpers/GcpLogFormatter.cs` (new, l.825-969) - implements `Serilog.Formatting.ITextFormatter`. For every Serilog log event it writes a single JSON object with `message`, `severity` (GCP-cased: `INFO|WARNING|ERROR|CRITICAL|DEBUG`), `timestamp` (ISO 8601), optional `exception` string, then all log-event properties camelCased. If the event is a request-summary (has `RequestMethod` + `StatusCode` + `Elapsed`) it builds a `httpRequest` object with `requestMethod`, `requestUrl`, `status`, and `latency` formatted as `"0.1234s"`.
- `RadarBackend/Exceptions/IRadarException.cs` (new) - introduces an interface with two members: `LogLevel Severity` and `HttpStatusCode StatusCode`. Every domain exception now implements this so a single generic handler in `LoggingAndExceptionFilter.cs` (the `IRadarException` catch is in the hunk `@@ -130,49 +116,16 @@`, around new-file line 139-142) can dispatch via the marker interface instead of a chain of `if (ex is BadRequestException) ... else if (ex is ForbiddenException) ...` branches. **4 of 5** deleted top-level exceptions are recreated under `Exceptions/impl/`: `BadRequestException`, `ConflictException`, `ForbiddenException`, `PropertyInModelException` (plus the moved `NotFoundException`). **`SecurityException` is deleted with NO replacement** under `impl/`. Either the codebase had no remaining references (the build would have failed otherwise) or the type was renamed to one of the others - QA should grep `repos/radar-backend` for `SecurityException` references post-merge to confirm. All 20 controllers + helpers update their `using` from `RadarBackend.Exceptions` to `RadarBackend.Exceptions.impl`.
- `RadarBackend/Filters/LoggingAndExceptionFilter.cs` - `OnActionExecuted` is removed (no more "Finished - X.Y" log). Per-exception-type if/else collapsed to one branch on `IRadarException` (l.139). `Error()` helper renamed to `LogException()` and now dispatches `Info` / `Warn` / `Error` based on the exception's declared `Severity`.
- `RadarBackend/Libraries/impl/LoggerWrapper.cs` - completely rewrites the wrapper to use `logger.BeginScope(GetScope(buildRecordId))` instead of a string template. Scope is a dictionary with `userName`, `tokenId`, `httpRequest.remoteIp`, optional `buildRecordId`. This is what `GcpLogFormatter` later flattens into the JSON.
- `RadarBackend/Program.cs` - registers a Serilog logger with `MinimumLevel.Information`, overrides Microsoft/System at Warning, `Enrich.FromLogContext()`, and writes async to console using `new GcpLogFormatter()`.

**In plain English:** Radar-backend stops writing free-form text logs and starts producing one JSON object per log event in GCP's expected shape (severity, httpRequest, custom fields). The exception filter is simplified from a hard-coded `if (ex is FooException) {code=Bad} else if ...` chain into a marker-interface dispatch. Note: the `SecurityException` type was deleted entirely and has no `impl/` replacement, while the other 4 do.

### PR #872 [radar-backend]: "[PDSBUIL-3561] Updated logging"
**Files touched (follow-up that goes much further than "updated logging"):**
- `RadarBackend/Libraries/impl/LoggerWrapper.cs` and `RadarBackend/Libraries/ILoggerWrapper.cs` - **deleted entirely**. Every consumer (~20 services, controllers, repositories, actions) now takes a plain `ILogger<T>` and calls `LogInformation`/`LogWarning`/`LogError` directly. Calls that used to pass `buildRecordId` as a positional arg now drop it (e.g. `RadarBackend/Controllers/BuildController.cs:289`: `logger.Info($"Started validation {validationClassName}.", record.BuildRecordId)` -> `logger.LogInformation($"Started validation {validationClassName}.")`).
- `RadarBackend/Filters/LogEnrichmentFilter.cs` (new) - replaces `LoggingAndExceptionFilter` as the per-controller `[ActionFilter]`. On `OnActionExecuting` it sets `actionParameters` on the Serilog `IDiagnosticContext` (so the request-summary log line has the parameters) and stashes `buildRecordId` / `productId` on `HttpContext.Items`. **Important nuance:** parameters are read via `GetIntegerParameterValueFromRequest` which only finds `buildRecordId` / `productId` when the route has a parameter LITERALLY named that (case-insensitive) OR an argument object has a property by that exact name. `BuildController.BuildMilestone` uses `BuildRecordID` (uppercase ID) which matches via IgnoreCase, so it works there. Callers with custom-named fields (`recordId`, nested-deeper) will silently lose enrichment.
- `RadarBackend/Middlewares/LogEventEnricher.cs` (new) - registered globally (via `Enrich.With(new LogEventEnricher(...))` in `Program.cs`). For every log event, if `HttpContext.Items["buildRecordId"]` / `productId` are set, it adds them to the event. It also pulls `userId`, `userName`, `tokenId` from `IClaimHandler` and attaches them.
- `RadarBackend/Middlewares/ExceptionHandlingMiddleware.cs` (new) - moves the exception-to-response mapping out of `LoggingAndExceptionFilter` and into actual ASP.NET middleware. Same `RetainedWithErrorsException` / `WebException` / `IRadarException` / fallback dispatch.
- `RadarBackend/Middlewares/HttpRequestSummaryMiddleware.cs` (new) - adds `userAgent`, `referer`, `remoteIp` to the Serilog diagnostic context so they show up on `UseSerilogRequestLogging()`'s built-in request summary line.
- `RadarBackend/Controllers/BaseController.cs` - swaps `[LoggingAndExceptionFilter]` for `[LogEnrichmentFilter]`.
- `RadarBackend/Filters/LoggingAndExceptionFilter.cs` - **deleted entirely**.
- `RadarBackend/Repositories/impl/BomRepository.cs` - the per-method `try/catch logger.Error/return null` swallowing pattern is removed from `IsBomLocked`, `GetOrbitDependenciesByBuildId`, `GetFlatOrbitDependenciesByBuildId`, `GetEcmDependenciesByBuildId`. Exceptions now propagate (and get caught by the middleware).
- `RadarBackend/Program.cs` - `Log.Logger = ...` is moved to *after* `builder.Build()` so the enricher can read from `app.Services`. `app.UseMiddleware<HttpRequestSummaryMiddleware>()` + `app.UseMiddleware<ExceptionHandlingMiddleware>()` registered after auth.
- `IssueToken/Program.cs` and `RadarBackend/Dependencies.cs` - removed the `ILoggerWrapper<>` DI registrations. **Open question:** the diff does not show whether `IssueToken/Program.cs` got its own Serilog `GcpLogFormatter` registration. If not, IssueToken's stdout shape will differ from radar-backend's and may surface as unparseable lines in GCP (see Dev Question).

**In plain English:** Burns the in-house logger abstraction and the controller-level exception filter; replaces them with stock Serilog scopes/enrichers and a real ASP.NET middleware. Per-call `buildRecordId` arguments disappear because the new `LogEventEnricher` injects them from `HttpContext.Items` automatically - WHEN the parameter name matches the filter's lookup rule. Several `BomRepository` methods stop silently returning null on error.

## What LLM (me) thinks - assessment

**Verdict: minor gap (specify).** The architectural direction is sound and well executed. The strongest concerns below are the SecurityException deletion (build/runtime break if references remain), the `LogEventEnricher` unguarded claim calls (every log event could be killed by an auth-side error), and the QA/PROD radar version not being bumped in PR #21.

- **SecurityException deleted with no replacement.** `radar-backend-870.diff` l.355-373 removes `RadarBackend/Exceptions/SecurityException.cs` and no `Exceptions/impl/SecurityException.cs` is created. Either no code still references it (build passes) or the rename to a different exception was done silently. QA should grep `repos/radar-backend` after merge.
- **`LogEventEnricher` claim calls are not try/catch'd.** `radar-backend-872.diff` lines 1138-1147: `claimHandler.GetLoggedInUsername()` and `claimHandler.GetTokenId()` are called bare. Only `GetLoggedInUserId()` is wrapped. The previous `LoggerWrapper` explicitly caught these and substituted empty strings (`radar-backend-870.diff` lines 1024-1042 of the old `LoggerWrapper`). If a request reaches the logging path with no authenticated user or a malformed JWT, every log event for that request will throw inside the enricher, killing the Serilog event. This is the highest-risk runtime concern in this ticket.
- **`ExceptionHandlingMiddleware` HasStarted edge.** `radar-backend-872.diff` lines 1023-1025 calls `response.WriteAsJsonAsync(message)` unconditionally inside the catch block. If a downstream middleware already flushed the response headers (e.g. a streaming endpoint), `WriteAsJsonAsync` will throw `InvalidOperationException` and that throw is NOT caught. The old per-controller filter avoided this because response writing happened inside ASP.NET's controlled action-result lifecycle. Worth a QA test with any streaming endpoint that can fail mid-stream.
- **`ExceptionHandlingMiddleware` WebException null-Response.** `radar-backend-872.diff` lines 999-1013: the `WebException` branch does not explicitly assign `code = HttpStatusCode.InternalServerError` for the null-Response case; it relies on the initializer default. The body is still written, but if pipeline continuation semantics differ from the old filter (which marked `ExceptionHandled`), behavior may diverge. Trigger any path that makes an outbound HTTP call to a downed service and confirm a sane 500 is returned.
- **`BomRepository` swallow-on-error removed.** Behavioral change: callers that previously got `null` on a DB error now get an exception. Routed through `ExceptionHandlingMiddleware` -> 500 - more correct, but any caller that null-checked `GetOrbitDependenciesByBuildId(...)` and treated null as "no deps" will now 500 instead. The diff doesn't show those callers; QA should hit BOM-graph endpoints with a known-broken record (if such a fixture exists).
- **`LogEnrichmentFilter.GetIntegerParameterValueFromRequest` is name-coupled.** `radar-backend-872.diff` lines 486-540: enrichment only fires when a parameter is literally named `buildRecordId` / `productId` (case-insensitive) on the route or one level deep into an argument object. Any controller that uses a differently-named identifier (or wraps it deeper than one level) silently loses the enrichment - GCP logs for those calls will be missing `buildRecordId`. The primary impact is "logs are harder to filter for those endpoints", not a 500.
- **`orbit-delivery-19.diff` `roles/provisioner/files/provisioner.service.j2:241`** adds `--label app={{ item.service_name }}` but the existing template (l.250) already references `{{ item.service }}`. Two different attribute names on the same loop item. If `item.service_name` doesn't exist on the loop var, the label evaluates to empty and the agent's `ensure_app_field` falls back to `unlabeled_container`. Worth confirming against `group_vars/all/provisioner_services.yml` (not in the diff).
- **QA/PROD radar version may not be bumped.** `orbit-delivery-21.diff` only updates `group_vars/dev/radar.yml`. If `group_vars/{qa,prod}/radar.yml` were not bumped in this or a separate PR, the new Serilog/GCP code never deploys outside dev - and the QA test plan below will silently fail in that case. Confirm before testing.

## Cross-check (security / errors / tests / edges)

- **Security**: no plaintext secrets added. `LogEnrichmentFilter.GetParameters` (radar-backend-872 diff l.439-456) preserves the pre-existing `[MaskValueInLogs]` attribute masking, so passwords/tokens declared with that attribute still print `******`. **Cross-repo concern (not gating):** the new structured logs include `userName`, `tokenId`, `remoteIp` on every log line - these go to GCP Cloud Logging. The dev didn't change project-level retention or IAM, so this is a generic compliance follow-up rather than a release-blocker, but the data-flow is new and worth raising once.
- **Error handling**:
  - `BomRepository` (radar-backend-872): 4 methods stop swallowing - already surfaced above.
  - `LogEventEnricher` (radar-backend-872 l.1089-1151): unguarded claim calls - surfaced above.
  - `ExceptionHandlingMiddleware` WebException null-Response & response-already-started: surfaced above.
  - `GcpLogFormatter.Format` (radar-backend-870.diff l.850-901) has zero try/catch - any exception in `valueFormatter.Format` (corrupt property) could crash the log pipeline. Serilog typically catches formatter exceptions, but worth confirming.
  - `GcpLogFormatter` status-field shape (radar-backend-870.diff l.896): status is written as a bare numeric (`"status":{statusCode}`), and `GetScalarString` returns empty when `StatusCode` is missing. For a request that throws before status is set, the line becomes `"status":,` - invalid JSON. The ops-agent would log a parse failure into its own diagnostic log. Worth a test that triggers an exception before any status is assigned.
  - `GcpLogFormatter` comma sequencing (radar-backend-870.diff l.866-885): the foreach writes `,` BEFORE each property; the four request-summary-only keys are skipped via `continue`. If the only properties are the four skipped ones, the comma sequence still works because the httpRequest block writes its own preceding comma. Edge case is safe but needs a unit test.
  - Ops Agent reload is fire-and-forget: the Ansible handler `restart-ops-agent` reloads systemd, but if the agent fails to come up the playbook still succeeds (no `wait_for`). **Recommend** a follow-up check: after Ansible runs, SSH in and `systemctl status google-cloud-ops-agent`.
- **Tests**:
  - radar-backend-870.diff & 872.diff together touch ~100 test files (per `prs.json`). The new logging components (`GcpLogFormatter`, `LogEnrichmentFilter`, `LogEventEnricher`, `HttpRequestSummaryMiddleware`, `ExceptionHandlingMiddleware`) have **no unit-test coverage** in the diff. This is the entire observability surface for the release: a formatter that off-by-ones one comma silently breaks every line; an enricher that throws kills every log event for that request. **Strong recommendation:** treat the absence of unit tests as a release-risk and either author smoke tests for the formatter (varied property shapes) and the enricher (no-context / no-auth path) or file a follow-up ticket.
  - Ops Agent YAML and nginx.conf have no automated tests (expected - they're config). Real-world validation only on the deployed VM.
- **Edge cases**:
  - Container `--label app=...` and `--log-opt labels=app` interaction: Docker writes the label as `attrs.app` in its JSON log file; the agent's `ensure_app_field` processor (orbit-delivery-21.diff l.16-22 of the radar ops-agent yaml) moves `jsonPayload.attrs.app` -> `jsonPayload.app`. Containers started **without** `--label app=...` get `default_value: "unlabeled_container"` and the `filter_radar_*` processors will then drop those logs entirely. The provisioner service template's `{{ item.service_name }}` (see assessment) and the missing memcached service unit (no `memcached.service.j2` update in the diff) are both candidates to land as `unlabeled_container`.
  - `LogEventEnricher` from a background task: `BackgroundWorker` (radar-backend-872 around l.791) now takes `ILogger<BackgroundWorker>` directly. There is no `HttpContext` on background-task threads, so the enricher's `if (contextAccessor.HttpContext != null)` guard correctly skips for those. In-request logs always traverse the (unguarded) claim calls - the combined risk is described above.
  - `Program.cs` Log.Logger ordering: `Log.Logger = ...` is now reassigned after `builder.Build()`. `builder.Host.UseSerilog()` (parameterless) reads `Log.Logger` lazily on each sink-write, so runtime logs pick up the new GCP formatter. Any logs emitted *during* `builder.Build()` (DI registration, EF model creation) use the default static logger and may not be GCP-formatted. In practice `builder.Build()` produces little user-visible output; the concern is whether startup logs show up in GCP at all - worth a one-time `docker logs radar-backend | head` after deploy to confirm.

## Questions for the dev

- `roles/provisioner/files/provisioner.service.j2:241` references `{{ item.service_name }}` for the label, but `:250` references `{{ item.service }}`. Is `item.service_name` the same field as `item.service`, or do both keys exist? If `service_name` is missing the label becomes empty and the agent's filter drops the logs.
- `RadarBackend/Exceptions/SecurityException.cs` is deleted in PR #870 with no `Exceptions/impl/SecurityException.cs` replacement. Was `SecurityException` confirmed unused before deletion, or renamed to one of the other 4 impls? A surviving reference would have failed the build, so this is mostly about confirming intent.
- `RadarBackend/Program.cs` (PR #872) sets `Log.Logger` AFTER `builder.Build()` and after `builder.Host.UseSerilog()`. Was this intentional (so the enricher can resolve `IHttpContextAccessor` from `app.Services`)? If yes, are startup-phase logs visible in GCP, or are they only shown locally in the unformatted default Serilog console sink?
- The 4 `BomRepository` methods (`IsBomLocked`, `GetOrbitDependenciesByBuildId`, `GetFlatOrbitDependenciesByBuildId`, `GetEcmDependenciesByBuildId`) used to silently return `null` on error. Were all callers audited to confirm they don't rely on the null return path? Specifically, does the BOM graph endpoint render gracefully when the underlying call throws?
- `LogEventEnricher` calls `claimHandler.GetLoggedInUsername()` and `claimHandler.GetTokenId()` unguarded. The previous `LoggerWrapper` wrapped these in try/catch and substituted empty strings. Was the removal intentional, or do these need the same defensive guard?
- The new logging components (`GcpLogFormatter`, `LogEnrichmentFilter`, `LogEventEnricher`, `HttpRequestSummaryMiddleware`, `ExceptionHandlingMiddleware`) have no test files. Was this intentional, or are tests planned for a follow-up ticket?
- Did `group_vars/qa/radar.yml` and `group_vars/prod/radar.yml` get the `backend_version` bump to 0.0.0.793, or only `dev`? If only `dev`, what is the rollout sequence and when does QA see the Serilog code path?
- Memcached runs in the orbit-proxy stack but there is no `memcached.service.j2` change in PR #19. Intentional (memcached logs not wanted)? If yes, is there an `exclude_logs` for it in `ops-agent.yaml`? If no, memcached lines will land in GCP as `unlabeled_container`.
- The `error_log /dev/stderr info;` directive in radar-proxy `nginx.conf` raises verbosity from `warn` (default) to `info`. What's the expected impact on log volume, and was the level deliberate (probably yes, since PR #21's parsers expect the noise)?
- Did the `user nginx;` and `pid /run/nginx.pid;` removals in radar-proxy `nginx.conf` affect file ownership for any mounted volumes (certs, conf.d)? Tests presumably passed; worth confirming the default user can read everything needed.
- Was `IssueToken` (the second service in the radar-backend solution that had its `ILoggerWrapper<>` DI removed) updated to use the same Serilog/`GcpLogFormatter` setup as `RadarBackend`? If not, does IssueToken still emit usable logs and do they parse in the ops-agent pipeline?

## What QA should test - concrete plan

1. **Confirm the radar-backend version bump actually reached QA.** Before any other test, open `repos/orbit-delivery/group_vars/qa/radar.yml` and confirm `backend_version >= 0.0.0.793`. If it is still `0.0.0.772`, the new Serilog/GCP code is not deployed to QA and tests 4-8 below will fail silently or pass trivially. If only `dev` was bumped, file a blocker.
2. **Smoke-test orbit-proxy logging.** Deploy PR #19+#21 to a QA orbit-proxy VM. `curl` the proxy a few times (mix of 200, 404, 503 responses if synthesizable). On the VM: `tail -f /var/lib/docker/containers/*/*.log` and confirm each container line is JSON with an `attrs.app` field set to `orbit-proxy`, `radar-proxy`, `radar-backend`, `radar-client`, `provisioner-api`, or `rabbitmq` (no `unlabeled_container`).
3. **Check memcached container labeling.** On a QA orbit-proxy VM: `docker inspect $(docker ps -q --filter name=memcached) --format '{{.Config.Labels}}'`. Confirm whether `app` label is present. If missing, GCP filter `jsonPayload.app="unlabeled_container"` should return memcached lines - file a follow-up.
4. **Verify ops-agent is healthy.** SSH the same VM, `systemctl status google-cloud-ops-agent` - state must be `active (running)`. Then `journalctl -u google-cloud-ops-agent | tail -100` and look for parse errors or pipeline-rejection warnings (especially for `parse_lua_errors` / `parse_nginx_errors` regexes). Cross-check `/var/log/google-cloud-ops-agent/subagents/logging-module.log` for any parse failures during the first hour - any pre-existing pre-JSON container logs still in rotation will fail to parse and surface here.
5. **Confirm GCP IAM is granted.** Verify the radar VM's service account has `roles/logging.logWriter` on the project. If not, the agent silently 403s and only the agent's own logging-module.log shows the failures.
6. **Reboot test.** Reboot a QA radar VM and confirm `google-cloud-ops-agent` comes back automatically: `systemctl is-enabled google-cloud-ops-agent` must be `enabled`.
7. **Ansible idempotency.** Run the orbit-delivery playbook twice in succession. Second run must report 0 changes for the `agent` role and the `ops-agent.yaml` copy task. If not, every deploy triggers a needless ops-agent restart (brief log gap).
8. **Confirm logs reach GCP.** Open GCP Cloud Logging. Filter `resource.type="gce_instance" AND jsonPayload.app="radar-backend"`. Trigger a request that hits `BuildController.BuildMilestone` - confirm the entry appears within ~10s with `httpRequest.requestMethod="POST"`, `httpRequest.status=200|400|...`, `buildRecordId=<the id you passed>`, `userName=<your user>`, `severity=INFO`.
9. **Verify request-summary `latency` formatting.** In the same view, confirm `httpRequest.latency` is a string like `"0.1234s"` not a number or empty. Pull 5-10 calls of varying duration.
10. **Verify exception-flow severity dispatch (full matrix).** Trigger each of the 5 implemented IRadarException types (BadRequest, Conflict, Forbidden, NotFound, PropertyInModel) and one fallback unhandled exception. Record GCP `severity` + HTTP status for each row. Expected: each row's `severity` equals the value declared on the corresponding `Exceptions/impl/*.cs Severity` property; status equals `StatusCode`. Specifically confirm `NotFoundException` -> `severity=INFO`, 404; `ForbiddenException` -> `severity=WARNING`, 403; unhandled -> `severity=ERROR`, 500.
11. **Verify `MaskValueInLogs` still masks.** Call an endpoint that takes a `[MaskValueInLogs]`-decorated parameter. Confirm the GCP entry's `actionParameters` shows `******` for that parameter, NOT the raw value.
12. **Verify BOM repository error path.** If a fixture exists for a build record whose BOM is missing, hit `IsBomLocked`. Pre-PR this returned `false`; post-PR it should bubble through `ExceptionHandlingMiddleware` and return 500. Confirm the Radar UI handles this without a white screen.
13. **Verify nginx access logs.** `curl https://<radar-qa-host>/api/Test` and on the VM confirm the radar-proxy container's stdout contains a JSON line with `request_method`, `request_uri`, `status`, `request_time` as `"<n>s"` string.
14. **Provisioner container label sanity.** On a QA provisioner VM: `for c in $(docker ps --filter label=app -q); do docker inspect $c --format '{{.Name}} {{.Config.Labels.app}}'; done`. Expect a row per provisioner service with a non-empty `app=<service_name>`. An empty `app` confirms the `item.service_name` vs `item.service` Jinja mismatch flagged in the assessment.
15. **Buffered/non-blocking log drop behavior.** Run a small load test (`wrk -t4 -c100 -d30s https://<qa-radar>/api/Test`). Check the docker container's stderr for `Log buffer full, dropping` messages, and compare the GCP-side log line count to the request count. Document the acceptable drop rate.
16. **Nginx error_log verbosity flooding.** After deploy, `docker logs --since 1m radar-proxy 2>&1 | wc -l`. If this is >> a few hundred lines/min from keepalive/dropped-connection noise alone, GCP cost will spike - file a follow-up.
17. **Startup-phase log capture.** `docker logs radar-backend 2>&1 | head -50` immediately after start. Confirm whether startup lines (DI registration, Kestrel binding) appear as JSON or plain text - then check GCP for the same lines. If only post-`Build()` lines reach GCP, document startup as unobservable in GCP.
18. **Ops Agent quota / rate limits.** After 24h of live QA traffic, check the GCP project's Logs Router metrics for `dropped_log_entry_count`. GCP has a per-resource ingest cap; the new per-request info-level logs may push close to it on busy services.
19. **Grep existing journald consumers.** `grep -r "journalctl -u radar-backend\|journalctl -u orbit-proxy\|journalctl -u provisioner" repos/orbit-delivery repos/pdsValidation` (and any operator runbook locations you know of). Any hit is broken by the `StandardOutput=null` change and needs migration to GCP.
20. **Cat the deployed ops-agent config.** On the radar VM after the playbook runs, `cat /etc/google-cloud-ops-agent/config.yaml` and confirm it matches `roles/radar/files/ops-agent.yaml` from the repo byte-for-byte (no template surprises).

**Jenkins jobs to consider** (from `plan.json` entries that cite PDSBUIL-3561): Jenkins Server Provisioning, Radar Validation, BOM Lifecycle, Vault Validation, Auth & SSO Validation, PreReleaseSpotChek. The PreReleaseSpotChek + Radar Validation pair is the highest-leverage broad smoke - it exercises the new exception filter on every Radar controller. Jenkins Server Provisioning re-runs the orbit-delivery ansible end-to-end, which is where ops-agent install failures would surface.

## Questions for QA (you / Deepanshu)

- Is there an existing validation test that asserts GCP log shape (e.g. parses Cloud Logging output and checks for `httpRequest.requestMethod`)? If not, the closest existing surface is probably manual GCP UI inspection - is that acceptable for this release, or should we propose a new `pdsValidation` test (`test_gcp_log_ingestion.py`) that hits known radar endpoints and queries Cloud Logging via the GCP Logging API?
- Do we have GCP Cloud Logging API read access from the QA pdsValidation test runner (a service account with `roles/logging.viewer` on the dev/qa project)? If not, automated assertion of log shape is blocked on access provisioning.
- Are there alerting / log-based-metric rules already provisioned in GCP that depend on the OLD unstructured radar-backend log format? If yes, they will silently stop firing after this release.
- Is there a Cloud Logging cost budget for the dev/qa/prod projects? Adding structured per-request info-level logs for every Radar request materially increases ingest volume.
- Do we have a fixture (or scripted way) to trigger each of the 5 IRadarException types (BadRequest, Conflict, Forbidden, NotFound, PropertyInModel) plus an unhandled fallback against deployed radar-backend, or do we need to author one?
- After this release, what is the canonical way for QA to find logs for a specific `buildRecordId`? A saved Logs Explorer query? Worth a runbook entry.
- Does the QA-doc baseline `Radar Validation` job exercise enough endpoints to confirm the exception-filter behavior change (specifically that 404 / 403 / 500 still come out as the right status codes)? If it only hits happy-paths, we may want to add a sad-path smoke.
- The provisioner `--label app={{ item.service_name }}` ambiguity - do you have a copy of `group_vars/all/provisioner_services.yml` somewhere you can grep, or should this go on the question list for Rouslan (assignee)?
- Is anyone currently dashboarding against the *old* unstructured radar-backend log format (`[timestamp] [ip] [id] [user] [buildRecordId] message`)? If yes, those dashboards need migration before/with this release.

## Learning notes for QA

The Radar backend lives in `repos/radar-backend/RadarBackend/` and is a standard ASP.NET Core service bootstrapped from `Program.cs`. The startup order is: register DI in `Dependencies.cs` -> call `builder.Build()` -> register middleware in pipeline order (`UseAuthentication` -> `UseAuthorization` -> the new `HttpRequestSummaryMiddleware` -> the new `ExceptionHandlingMiddleware` -> `MapControllers`). Controllers all inherit `BaseController`, which now applies `[LogEnrichmentFilter]` to every action: that filter stashes `buildRecordId` / `productId` on `HttpContext.Items` (when an argument with that exact name exists), and `LogEventEnricher` later pulls them off whenever Serilog formats a log event. So when you read a radar-backend log entry in GCP with `buildRecordId`, the chain that put it there is: route arg named `buildRecordId` -> filter -> `HttpContext.Items` -> enricher -> Serilog property -> `GcpLogFormatter` -> JSON.

On the VM side, every Orbit-provisioned Jenkins server (technically: every host in the Ansible inventory groups `radar_servers` and `orbit_proxies`) runs a handful of containers managed by systemd unit files in `repos/orbit-delivery/roles/<role>/files/*.service.j2`. Each unit calls `docker run` with `--log-driver json-file` (Docker's default), so Docker writes every container's stdout/stderr line into `/var/lib/docker/containers/<id>/<id>-json.log` as one JSON object per line in the shape `{log, stream, time, attrs:{app:...}}`. The Google Cloud Ops Agent's built-in `parse_docker` processor reads these files and unpacks them into `jsonPayload.{log, stream, time, attrs.{app}}`. The per-VM `ops-agent.yaml` pipeline then runs custom processors: `ensure_app_field` promotes `attrs.app` to top-level `app`; `parse_json_log` re-parses `log` (the inner application log string, which is itself JSON for radar-backend / structured nginx) into the event; severity / httpRequest mapping happens last. The whole pipeline ships to GCP Cloud Logging.

Important ordering points in the Ansible role layout: in `playbook.yml`, the `agent` role MUST come before the per-service roles (radar / orbit-proxy / etc.) because (a) the ops-agent install creates the `/etc/google-cloud-ops-agent/` directory and the systemd unit, and (b) each per-service role copies its `ops-agent.yaml` into that directory and notifies the handler. If the order were inverted, the copy would fail (no dir) or the handler would fire against a missing service.

The `--label app=<name>` + `--log-opt labels=app` combo is what lets the agent tell containers apart - without that label every container's logs would be indistinguishable. The agent then routes via `filter_radar_*` (radar VM) or stream-split (orbit-proxy VM) processors. Anything that isn't labeled OR doesn't match a `filter_radar_*` predicate gets DROPPED, not just left unlabeled.

Three operational specifics worth remembering:
- **First place to look when GCP is empty:** `/var/log/google-cloud-ops-agent/subagents/logging-module.log` on the VM - parse errors, IAM 403s, pipeline rejections all surface here.
- **`journalctl -u radar-backend` no longer works** (services explicitly route stdout/stderr to `null` in systemd). Use Docker logs locally or GCP Cloud Logging remotely.
- **Log loss under burst is now policy:** the `mode=non-blocking max-buffer-size=4m` config means a slow agent leads to dropped lines, not blocked services. Acceptable trade-off, but if a critical event coincides with a spike, it can be missing.

This connects to Orbit operationally because Radar is the central console for every Orbit-provisioned product (ProTeTo, ECM, etc.) and silent failures used to be invisible past a container restart; now they're queryable in GCP across the whole fleet - provided the labels, parsers, and IAM all line up.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Done**
- Risk (deep-review): **high**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **11**
- Outstanding Questions for QA: **9**

**Initial refresh - baseline established. Future refreshes will show new comments / status changes here.**

**QA validation log (fill in as you test):**

- [ ] Reviewed deep-review writeup
- [ ] Asked dev outstanding questions
- [ ] Ran proposed Jenkins jobs for this ticket
- [ ] Manual validation steps completed
- [ ] Signed off


---
## Review provenance

This writeup was produced by a 3-stage cross-validated pipeline:
1. **Primary reviewer** drafted the writeup from the diffs.
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 3 factual issues / 2 hallucinated citations / 4 weak verdicts / 8 missing concerns.
3. **Adversarial completeness reviewer** flagged 3 missing requirements / 5 weak PR summaries / 11 missing test steps / 6 missing dev-questions / 5 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




