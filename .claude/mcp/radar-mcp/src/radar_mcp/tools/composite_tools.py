"""Composite tools - cross-domain orchestrations.

Wave-C composite tools that chain together multiple Radar API calls into a
single MCP-visible operation. They exist to remove the n+1 lookup problem
from Claude's workflow: instead of asking the model to do
``list_servers -> match -> list_jobs -> match -> get_record``, the model
calls a single ``radar_*`` and gets back a fully resolved object.

Conventions:

* Read tools never call ``write_guard``; writes always do, as their first line.
* Composites only ever call ``client.get`` / ``client.post`` directly; they do
  NOT import sibling ``tools/*`` modules.
* When a composite hits something the underlying domain caches (products,
  servers, jobs_per_product, github_instances) it uses the shared
  ``client.cache`` rather than rolling its own.
* Tools that accept a product identifier accept either ``product_id`` or
  ``product_short_name``; supplying both or neither raises
  ``RadarValidationError``.

Endpoint conventions (validated against radar-client):

* Query params on read-by-id endpoints are PascalCase with a trailing
  lowercase d - ``BuildRecordId`` (not ``buildRecordId``). The MCP normalises
  to this form everywhere.
* Build listing for a component is ``POST build/GetBuildsForComponent`` with
  body ``{product, component, sortColumn, sortAscending, skip, take, filters}``
  returning ``{Builds, Columns, Count}`` - there is NO global
  ``Build/BuildRecords`` GET endpoint in radar-client; that path is a
  fabrication and was removed from these composites.
* ``radar_dependency_consumers`` calls ``GET /api/Bom/BuildDependencyTable``
  (the same endpoint radar-client uses for the build Dependencies tab) and
  returns the ``OrbitDependencies`` array - the downstream consumers.
* ``radar_trigger_and_wait`` uses
  ``POST /api/BuildSystemJob/WebhookJobTrigger?jobId=N&branch=B&<param>=...``
  matching the URL radar-client generates in the webhook modal (query string
  parameters, no JSON body), then polls ``POST build/GetBuildsForComponent``
  for the matching record using the job's cached component name.
"""

from __future__ import annotations

import asyncio
import re
import time
from typing import TYPE_CHECKING, Any
from urllib.parse import unquote

from radar_mcp.errors import (
    RadarError,
    RadarNotFoundError,
    RadarServerError,
    RadarValidationError,
)
from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.bom import BomDto
from radar_mcp.schemas.builds import (
    BuildArtifactArtifactory,
    BuildArtifactFileshare,
    BuildArtifacts,
    BuildRecordDto,
    BuildRecordListItem,
    BuildStep,
)
from radar_mcp.schemas.buildsystem import (
    ComponentConfig,
    GithubInstance,
    ProductListItem,
)
from radar_mcp.schemas.buildsystem_jobs import JobDto
from radar_mcp.schemas.composite import (
    CreateFullJobInput,
    CreateFullJobOutput,
    DependencyConsumerRow,
    DependencyConsumersInput,
    DependencyConsumersOutput,
    EnumerateValidationSurfaceInput,
    EnumerateValidationSurfaceOutput,
    FindBuildForJenkinsBuildInput,
    FindBuildForJenkinsBuildOutput,
    FindFirstFailedStepInput,
    FindFirstFailedStepOutput,
    FirstFailedStep,
    FullBuildPictureInput,
    FullBuildPictureOutput,
    FullReleaseAuditInput,
    FullReleaseAuditOutput,
    ListRecentFailuresInput,
    ListRecentFailuresOutput,
    RecentFailureRow,
    ReleaseAuditRow,
    ResolveJenkinsfileInput,
    ResolveJenkinsfileOutput,
    TriggerAndWaitInput,
    TriggerAndWaitOutput,
    ValidationSurfaceRow,
)
from radar_mcp.schemas.servers import ServerDto
from radar_mcp.schemas.tests import (
    AvScanResultsOutput,
    CodeCoverageOutput,
    CodeCoverageResultDto,
    CoverityResultDto,
    DefectsOutput,
    QwietAiScanDto,
    SecurityScanOutput,
    TestRecordDto,
    TestResultsOutput,
    _coerce_list,
)

if TYPE_CHECKING:
    from datetime import datetime

    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


# Concurrency cap for full-release-audit fan-out: stops us from stampeding
# Radar (and the cached jobs list) when a product owns hundreds of jobs.
_AUDIT_CONCURRENCY = 10

# Terminal BuildMilestone names the trigger-and-wait poller treats as final.
# Confirmed against /api/Build/BuildMilestone on radar-qa (2026-06-10 smoke).
# The 34-milestone catalogue includes in-flight states (QUEUED, BUILD STARTED,
# SMOKE-TEST: IN-PROGRESS, ...) and terminal states (the ones below).
# In-flight states are deliberately NOT in this set so trigger_and_wait keeps
# polling. CANCELLED / ABORTED / ERROR are defensive - not observed in the
# 2026-06-10 smoke but kept in case Radar reports them.
_TERMINAL_MILESTONES: frozenset[str] = frozenset(
    {
        "BUILD PASSED",
        "BUILD FAILED",
        "SMOKE-TEST PASSED",
        "SMOKE-TEST FAILED",
        "RELEASED TO QA (RTQA)",
        "RELEASED TO SUPPORT (RTS)",
        "RELEASED TO WEB (RTW)",
        "CANCELLED",
        "ABORTED",
        "ERROR",
    },
)


async def _get_builds_for_component(
    client: RadarClient,
    *,
    product: str,
    component: str,
    take: int = 200,
    sort_column: str | None = "BuildStartTime",
    sort_ascending: bool = False,
    filters: list[dict[str, Any]] | None = None,
) -> list[dict[str, Any]]:
    """POST /api/build/GetBuildsForComponent and return the ``Builds`` array.

    Matches radar-client's ``fetchBuildsEpic`` request shape (see
    ``src/redux/epics/builds/fetchBuildsEpic.ts``). Backend returns
    ``{Builds, Columns, Count}`` - we unwrap to ``Builds`` for callers.
    """
    body: dict[str, Any] = {
        "product": product,
        "component": component,
        "sortColumn": sort_column,
        "sortAscending": sort_ascending,
        "skip": 0,
        "take": take,
        "filters": filters or [],
    }
    try:
        raw = await client.post("/api/build/GetBuildsForComponent", json=body)
    except RadarNotFoundError:
        return []
    if isinstance(raw, dict):
        builds = raw.get("Builds")
        return builds if isinstance(builds, list) else []
    if isinstance(raw, list):  # defensive: some servers may return bare array
        return raw
    return []


# --------------------------------------------------------------------------- #
# Internal cache helpers.
# --------------------------------------------------------------------------- #


async def _cached_products(client: RadarClient) -> list[ProductListItem]:
    """Cached list of products (5 min TTL via the shared ``products`` cache)."""

    async def _compute() -> list[ProductListItem]:
        raw = await client.get("/api/Product/GetAllProducts")
        rows = raw if isinstance(raw, list) else []
        return [ProductListItem.model_validate(r) for r in rows]

    return await client.cache.get_or_compute("products", "all", _compute)


async def _cached_servers(client: RadarClient) -> list[ServerDto]:
    """Cached list of servers (5 min TTL via the shared ``servers`` cache)."""

    async def _compute() -> list[ServerDto]:
        raw = await client.get("/api/Product/Servers")
        rows = raw if isinstance(raw, list) else []
        return [ServerDto.model_validate(r) for r in rows]

    return await client.cache.get_or_compute("servers", "all", _compute)


async def _cached_jobs(client: RadarClient, product_id: int) -> list[JobDto]:
    """Cached per-product job list (30s TTL via ``jobs_per_product``)."""

    async def _compute() -> list[JobDto]:
        raw = await client.get(
            "/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": product_id},
        )
        rows = raw if isinstance(raw, list) else []
        return [JobDto.model_validate(r) for r in rows]

    return await client.cache.get_or_compute(
        "jobs_per_product",
        product_id,
        _compute,
    )


async def _cached_github_instances(client: RadarClient) -> list[GithubInstance]:
    """Cached list of GithubInstances (5 min TTL)."""

    async def _compute() -> list[GithubInstance]:
        raw = await client.get("/api/GithubInstance/GetAll")
        rows = raw if isinstance(raw, list) else []
        return [GithubInstance.model_validate(r) for r in rows]

    return await client.cache.get_or_compute("github_instances", "all", _compute)


async def _resolve_product_id(
    client: RadarClient,
    product_id: int | None,
    product_short_name: str | None,
) -> tuple[int, str | None]:
    """Resolve (product_id, product_short_name) accepting either form.

    Raises:
        RadarValidationError: both or neither supplied.
        RadarNotFoundError: short name does not match any cached product.
    """
    if (product_id is None) == (product_short_name is None):
        raise RadarValidationError(
            "Provide exactly one of product_id or product_short_name.",
        )
    if product_id is not None:
        # Best-effort attach the short name from the cache; not fatal if missing.
        products = await _cached_products(client)
        for p in products:
            if p.id == product_id:
                return product_id, p.short_name
        return product_id, None

    needle = (product_short_name or "").casefold()
    products = await _cached_products(client)
    for p in products:
        if p.short_name.casefold() == needle:
            return p.id, p.short_name
    raise RadarNotFoundError(resource="Product", identifier=product_short_name)


# --------------------------------------------------------------------------- #
# Jenkins URL parsing.
# --------------------------------------------------------------------------- #

# Matches  http(s)://host[:port]/job/<a>/job/<b>/.../job/<n>[/<build>][/...]
_JENKINS_PATH_RX = re.compile(
    r"^(?P<scheme>https?)://(?P<host>[^/]+)(?P<path>/.*)$",
    re.IGNORECASE,
)
_JOB_SEGMENT_RX = re.compile(r"/job/([^/]+)")
# Trailing /NN/ build-number (optional).
_BUILD_NO_RX = re.compile(r"/(\d+)(?:/|$)")


def _parse_jenkins_url(jenkins_url: str) -> dict[str, Any]:
    """Decompose a Jenkins URL into its (folder_segments, build_number) parts.

    Returns ``{"host", "scheme", "folders":[...], "build_number":int|None}``.

    The folder list is in nesting order; for a typical Orbit URL
    ``/job/<product>/job/<component>/job/<jobname>/`` we get
    ``["<product>", "<component>", "<jobname>"]``.

    Raises:
        RadarValidationError: URL is not recognizable as a Jenkins job URL.
    """
    m = _JENKINS_PATH_RX.match(jenkins_url.strip())
    if not m:
        raise RadarValidationError(
            f"radar_resolve_jenkinsfile: not a valid http(s) URL: {jenkins_url!r}",
        )
    path = m.group("path")
    folders = [unquote(seg) for seg in _JOB_SEGMENT_RX.findall(path)]
    if not folders:
        raise RadarValidationError(
            f"radar_resolve_jenkinsfile: no /job/ segments in {jenkins_url!r}",
        )
    bn = None
    bn_match = _BUILD_NO_RX.search(path)
    if bn_match:
        try:
            bn = int(bn_match.group(1))
        except ValueError:  # pragma: no cover - regex guarantees digits
            bn = None
    return {
        "host": m.group("host"),
        "scheme": m.group("scheme").lower(),
        "folders": folders,
        "build_number": bn,
    }


def _ghe_blob_url(
    github_instance: GithubInstance | None,
    repo_owner: str | None,
    repo_name: str | None,
    branch: str | None,
    scm_script_path: str | None,
) -> str | None:
    """Construct an https://<gh-domain>/<owner>/<repo>/blob/<branch>/<path> URL."""
    if not (github_instance and repo_owner and repo_name and scm_script_path):
        return None
    domain = github_instance.domain
    if not domain:
        return None
    # Domain may already include scheme; normalize.
    if domain.startswith(("http://", "https://")):
        base = domain.rstrip("/")
    else:
        base = f"https://{domain.rstrip('/')}"
    b = branch or "main"
    return f"{base}/{repo_owner}/{repo_name}/blob/{b}/{scm_script_path}"


# --------------------------------------------------------------------------- #
# 1. radar_resolve_jenkinsfile
# --------------------------------------------------------------------------- #


async def radar_resolve_jenkinsfile(
    client: RadarClient,
    args: ResolveJenkinsfileInput,
) -> ResolveJenkinsfileOutput:
    """Resolve a Jenkins URL to its Radar BuildSystemJob + SCM info.

    Parses the URL into folder segments + an optional build number, finds the
    matching product (root folder match against cached servers/products),
    enumerates its jobs (cached), substring-matches the remaining folder path
    against each job's ``Url`` field, and returns the full SCM coordinates
    plus a constructed GHE blob link to the Jenkinsfile.

    This single call replaces a 4-call chain (servers + products + jobs +
    matching) that QA workflows hit on every "what is this build doing?"
    investigation - typically <1s versus several minutes of manual catalog
    exploration.

    Args:
        jenkins_url: any Jenkins URL pointing at a job or one of its builds.

    Returns:
        ResolveJenkinsfileOutput with ``matched=True`` when a Radar row was
        found. When matched=False, the URL parsed but no Radar job catalog
        entry corresponds to it (e.g. the job exists in Jenkins but Radar's
        ``Active`` filter excludes it, or it was created out-of-band).

    Errors:
        - RadarValidationError: URL is not a recognizable Jenkins job URL.
        - RadarAuthError, RadarServerError: from the underlying read calls.
    """
    parsed = _parse_jenkins_url(args.jenkins_url)
    folders = parsed["folders"]
    build_number = parsed["build_number"]
    host = parsed["host"]
    # Build a path with /job/ wrappers for substring matching against JobDto.url.
    job_path_fragment = "/" + "/".join(f"job/{f}" for f in folders)

    out = ResolveJenkinsfileOutput(
        jenkins_url=args.jenkins_url,
        build_number=build_number,
    )

    # Pick the product whose server URL/short-name matches the Jenkins host
    # or whose short name matches the root folder. Servers are cached.
    servers = await _cached_servers(client)
    products = await _cached_products(client)

    root_folder = folders[0].casefold()
    candidate_product_id: int | None = None
    candidate_product_short_name: str | None = None

    # 1) Prefer a host match against ServerDto.url.
    for s in servers:
        url = (s.url or "").casefold()
        if host.casefold() in url and s.product_short_name:
            if s.product_short_name.casefold() == root_folder:
                candidate_product_id = s.product_id
                candidate_product_short_name = s.product_short_name
                break

    # 2) Fall back to short-name match against the products catalog.
    if candidate_product_id is None:
        for p in products:
            if p.short_name.casefold() == root_folder:
                candidate_product_id = p.id
                candidate_product_short_name = p.short_name
                break

    if candidate_product_id is None:
        return out

    out.product_id = candidate_product_id
    out.product_short_name = candidate_product_short_name

    # Now match the job by substring on its .Url field.
    jobs = await _cached_jobs(client, candidate_product_id)
    matched_job: JobDto | None = None
    for job in jobs:
        if not job.url:
            continue
        # Substring match works for either /job/x/job/y/job/z or /x/y/z forms.
        if job_path_fragment.casefold() in job.url.casefold():
            matched_job = job
            break

    # Secondary fallback: match by trailing job name only.
    if matched_job is None and len(folders) >= 1:
        leaf = folders[-1].casefold()
        for job in jobs:
            if job.name.casefold() == leaf:
                matched_job = job
                break

    if matched_job is None:
        return out

    out.matched = True
    out.job_id = matched_job.id
    out.job_name = matched_job.name
    out.component_config_id = matched_job.component_config_id
    out.component_short_name = matched_job.component_config_short_name
    out.repo_owner = matched_job.repo_owner
    out.repo_name = matched_job.repo_name
    out.scm_script_path = matched_job.scm_script_path
    # Branch is one of the parsed folder segments between component and leaf
    # (or before the build number) on multibranch URLs. Heuristic: when there
    # are >=4 folder segments, the second-to-last is the branch.
    if len(folders) >= 4:
        out.branch = folders[-2]
    out.ghe_blob_url = _ghe_blob_url(
        matched_job.github_instance,
        matched_job.repo_owner,
        matched_job.repo_name,
        out.branch,
        matched_job.scm_script_path,
    )
    return out


# --------------------------------------------------------------------------- #
# 2. radar_find_build_for_jenkins_build
# --------------------------------------------------------------------------- #


async def radar_find_build_for_jenkins_build(
    client: RadarClient,
    args: FindBuildForJenkinsBuildInput,
) -> FindBuildForJenkinsBuildOutput:
    """Jenkins URL + build number -> matching Radar BuildRecord.

    Resolves the URL to a job (via ``radar_resolve_jenkinsfile`` internals)
    then POSTs ``build/GetBuildsForComponent`` with the product + component
    pair derived from the resolved job, and scans for
    ``BuildNumber == build_number``.

    Matches radar-client's ``fetchBuildsEpic`` exactly - the same body shape,
    the same response unwrap of ``{Builds, Columns, Count}``.

    Returns ``record=None`` when nothing matches (the build was triggered
    outside of pipeline-common's radar.call(), the build number is wrong,
    or the BuildRecord has been cleaned up).

    Args:
        jenkins_url: any URL pointing at the job in Jenkins.
        build_number: the Jenkins build number to match.

    Returns:
        FindBuildForJenkinsBuildOutput. ``job_id`` is filled when the URL
        resolved, even if no matching build was found.
    """
    resolved = await radar_resolve_jenkinsfile(
        client,
        ResolveJenkinsfileInput(jenkins_url=args.jenkins_url),
    )
    out = FindBuildForJenkinsBuildOutput(
        jenkins_url=args.jenkins_url,
        build_number=args.build_number,
        job_id=resolved.job_id,
        record=None,
    )
    if not resolved.matched or resolved.job_id is None:
        return out

    # Look up the job to find its component name, then list builds and filter.
    jobs = await _cached_jobs(client, resolved.product_id or 0)
    job: JobDto | None = next((j for j in jobs if j.id == resolved.job_id), None)
    component_name = (
        job.component_config_short_name if job is not None else None
    )
    product_short_name = resolved.product_short_name
    if not component_name or not product_short_name:
        return out

    rows = await _get_builds_for_component(
        client,
        product=product_short_name,
        component=component_name,
        take=200,
    )
    for row in rows:
        if not isinstance(row, dict):
            continue
        bn = row.get("BuildNumber") or row.get("buildNumber")
        try:
            bn_int = int(bn) if bn is not None else None
        except (TypeError, ValueError):
            bn_int = None
        if bn_int == args.build_number:
            out.record = BuildRecordListItem.model_validate(row)
            return out
    return out


# --------------------------------------------------------------------------- #
# 3. radar_get_full_build_picture
# --------------------------------------------------------------------------- #


def _extract_artifactory_obj(raw: dict[str, Any]) -> BuildArtifactArtifactory | None:
    nested = raw.get("BuildArtifactArtifactory")
    if isinstance(nested, dict):
        return BuildArtifactArtifactory.model_validate(nested)
    if raw.get("ArtifactoryUrl"):
        return BuildArtifactArtifactory.model_validate(raw)
    return None


def _extract_fileshare_obj(raw: dict[str, Any]) -> BuildArtifactFileshare | None:
    nested = raw.get("BuildArtifactFileshare")
    if isinstance(nested, dict):
        return BuildArtifactFileshare.model_validate(nested)
    return None


async def _safe_get(
    client: RadarClient,
    path: str,
    *,
    params: dict[str, Any] | None = None,
) -> tuple[Any, str | None]:
    """GET wrapper that converts 404 to (None, None) and other errors to
    (None, "ErrType: msg")."""
    try:
        return await client.get(path, params=params), None
    except RadarNotFoundError:
        return None, None
    except RadarError as exc:
        return None, f"{type(exc).__name__}: {exc}"


async def radar_get_full_build_picture(
    client: RadarClient,
    args: FullBuildPictureInput,
) -> FullBuildPictureOutput:
    """Aggregate every Radar fact about a single BuildRecord into one response.

    Fans out 6 reads in parallel (matching the endpoints radar-client itself
    uses on the Build page):
        - GET Build/BuildRecord?BuildRecordId=N (steps + Artifactory + AVScan
          fields are EMBEDDED on this response per radar-client's BuildRecord
          type; we do not call Build/Get or Artifacts/Artifacts separately).
        - GET Bom/BuildDependencyTable?BuildRecordId=N (dependencies; replaces
          the previous unverified /Bom/Bom call).
        - GET Test/TestResults?BuildRecordId=N
        - GET Coverity/CoverityResults?BuildRecordId=N
        - GET CodeCoverage/CodeCoverageResults?BuildRecordId=N
        - GET QwietAi/Scans?BuildRecordId=N

    Missing/404 sub-resources are returned as ``None`` rather than raising,
    so callers always get back a partial picture. Non-404 errors are surfaced
    as entries in ``fetch_errors``.

    Args:
        build_record_id: numeric BuildRecord.Id.

    Returns:
        FullBuildPictureOutput with every section populated best-effort.
    """
    brid = args.build_record_id

    # Query parameter is `BuildRecordId` (PascalCase + trailing lowercase d)
    # to match radar-client's epic URLs exactly.
    qp: dict[str, Any] = {"BuildRecordId": brid}

    (
        (br_raw, br_err),
        (bom_raw, bom_err),
        (tests_raw, tests_err),
        (coverity_raw, coverity_err),
        (coverage_raw, coverage_err),
        (security_raw, security_err),
    ) = await asyncio.gather(
        _safe_get(client, "/api/Build/BuildRecord", params=qp),
        _safe_get(client, "/api/Bom/BuildDependencyTable", params=qp),
        _safe_get(client, "/api/Test/TestResults", params=qp),
        _safe_get(client, "/api/Coverity/CoverityResults", params=qp),
        _safe_get(client, "/api/CodeCoverage/CodeCoverageResults", params=qp),
        _safe_get(client, "/api/QwietAi/Scans", params=qp),
    )

    fetch_errors: dict[str, str] = {}
    for key, err in (
        ("build_record", br_err),
        ("bom", bom_err),
        ("test_results", tests_err),
        ("defects", coverity_err),
        ("code_coverage", coverage_err),
        ("security_scan", security_err),
    ):
        if err is not None:
            fetch_errors[key] = err

    out = FullBuildPictureOutput(
        build_record_id=brid,
        fetch_errors=fetch_errors,
    )

    if isinstance(br_raw, dict):
        out.build_record = BuildRecordDto.model_validate(br_raw)
        steps_raw = br_raw.get("BuildSteps") or br_raw.get("buildSteps") or []
        if isinstance(steps_raw, list):
            out.steps = [BuildStep.model_validate(s) for s in steps_raw]
        artifactory = _extract_artifactory_obj(br_raw)
        fileshare = _extract_fileshare_obj(br_raw)
        if artifactory is not None or fileshare is not None:
            out.artifacts = BuildArtifacts(
                build_record_id=brid,
                artifactory=artifactory,
                fileshare=fileshare,
            )
        # AVScan fields are top-level on BuildRecord per radar-client's
        # BuildRecord type - no separate /Build/Get or /Artifacts/Artifacts
        # endpoint is needed (those calls were unverified and likely 404).
        out.avscan = AvScanResultsOutput(
            build_record_id=brid,
            status=br_raw.get("AVScanStatus") or br_raw.get("AvScanStatus"),
            error=br_raw.get("AvScanError") or br_raw.get("AVScanError"),
            dat_version=(
                br_raw.get("AvScanDatVersion")
                or br_raw.get("AVScanDatVersion")
            ),
            job_id=None,  # AvScanJobId is not a documented field on BuildRecord
            artifactory_url=br_raw.get("ArtifactoryURL") or br_raw.get("ArtifactoryUrl"),
            artifactory_root=br_raw.get("ArtifactsRoot"),
            artifacts=[],
            not_found=False,
        )
    else:
        out.avscan = AvScanResultsOutput(build_record_id=brid, not_found=True)

    if isinstance(bom_raw, dict):
        out.bom = BomDto.model_validate(bom_raw)

    # tests
    if tests_err is not None:
        out.test_results = TestResultsOutput(build_record_id=brid, records=[], not_found=False)
    else:
        records = [TestRecordDto.model_validate(r) for r in _coerce_list(tests_raw)]
        out.test_results = TestResultsOutput(
            build_record_id=brid,
            records=records,
            not_found=tests_raw is None and tests_err is None,
        )

    # defects (Coverity)
    coverity_rows = [
        CoverityResultDto.model_validate(r) for r in _coerce_list(coverity_raw)
    ]
    out.defects = DefectsOutput(
        build_record_id=brid,
        coverity_results=coverity_rows,
        total_outstanding_coverity_defects=sum(
            (r.outstanding_defects or 0) for r in coverity_rows
        ),
        total_new_coverity_defects=sum(
            (r.new_defects_found or 0) for r in coverity_rows
        ),
        not_found=coverity_raw is None and coverity_err is None,
    )

    # code coverage
    coverage_rows = [
        CodeCoverageResultDto.model_validate(r) for r in _coerce_list(coverage_raw)
    ]
    out.code_coverage = CodeCoverageOutput(
        build_record_id=brid,
        results=coverage_rows,
        not_found=coverage_raw is None and coverage_err is None,
    )

    # security (Qwiet)
    security_rows = [
        QwietAiScanDto.model_validate(r) for r in _coerce_list(security_raw)
    ]
    out.security_scan = SecurityScanOutput(
        build_record_id=brid,
        scans=security_rows,
        not_found=security_raw is None and security_err is None,
    )

    return out


# --------------------------------------------------------------------------- #
# 4. radar_enumerate_active_validation_surface
# --------------------------------------------------------------------------- #


async def radar_enumerate_active_validation_surface(
    client: RadarClient,
    args: EnumerateValidationSurfaceInput,
) -> EnumerateValidationSurfaceOutput:
    """Flatten every active job across every (filtered) active product.

    Walks the products catalog (cached 5 min), filters to active (and to the
    optional short-name allow-list), then fans out cached per-product job
    lookups in parallel. Each result row carries enough info to drive a
    validation harness (repo, branch hints, Jenkinsfile path, Jenkins URL).

    Replaces the entire "list test-suite catalog jobs" workflow that
    previously took 5+ minutes of manual exploration.

    Args:
        product_short_names: optional allow-list. When None/empty, every active
            product is scanned.

    Returns:
        EnumerateValidationSurfaceOutput with one row per active job.
    """
    products = await _cached_products(client)
    allow: set[str] | None = None
    if args.product_short_names:
        allow = {n.casefold() for n in args.product_short_names if n}
    filtered: list[ProductListItem] = []
    for p in products:
        if p.active is False:
            continue
        if allow is not None and p.short_name.casefold() not in allow:
            continue
        filtered.append(p)

    async def _one(p: ProductListItem) -> list[ValidationSurfaceRow]:
        try:
            jobs = await _cached_jobs(client, p.id)
        except RadarError as exc:
            _LOG.warning(
                "validation_surface_product_failed",
                product_id=p.id,
                error=str(exc),
            )
            return []
        rows: list[ValidationSurfaceRow] = []
        for j in jobs:
            # Skip rows that explicitly aren't active.
            if j.active is False or j.active == 0:
                continue
            rows.append(
                ValidationSurfaceRow(
                    product_id=p.id,
                    product_short_name=p.short_name,
                    component_config_id=j.component_config_id,
                    component_short_name=j.component_config_short_name,
                    job_id=j.id,
                    job_name=j.name,
                    type=j.type,
                    repo_owner=j.repo_owner,
                    repo_name=j.repo_name,
                    scm_script_path=j.scm_script_path,
                    jenkins_url=j.url,
                    active=bool(j.active) if j.active is not None else None,
                ),
            )
        return rows

    nested = await asyncio.gather(*(_one(p) for p in filtered))
    flat: list[ValidationSurfaceRow] = [row for rows in nested for row in rows]
    return EnumerateValidationSurfaceOutput(
        products_scanned=len(filtered),
        rows=flat,
    )


# --------------------------------------------------------------------------- #
# 5. radar_trigger_and_wait (WRITE)
# --------------------------------------------------------------------------- #


def _is_terminal_milestone(name: str | None) -> bool:
    if not name:
        return False
    return name.strip().upper() in _TERMINAL_MILESTONES


async def radar_trigger_and_wait(
    client: RadarClient,
    args: TriggerAndWaitInput,
    confirm_prod_write: bool = False,
) -> TriggerAndWaitOutput:
    """Trigger a Radar BuildSystemJob and poll until a terminal milestone.

    Fires ``POST /api/BuildSystemJob/WebhookJobTrigger?jobId=N&branch=B&...``
    (query-string parameters, no JSON body - exactly the URL shape radar-client
    generates in the webhook modal, see ``src/redux/slices/webhook/index.ts``).

    Polls with ``POST /api/build/GetBuildsForComponent`` using the product +
    component derived from the cached job catalog, and filters by build number
    (when reported by the trigger response) or by most-recent record otherwise.
    Loops until the build reaches a terminal BuildMilestone (BUILD PASSED,
    BUILD FAILED, SMOKE-TEST PASSED, SMOKE-TEST FAILED, RELEASED TO QA
    (RTQA), RELEASED TO SUPPORT (RTS), RELEASED TO WEB (RTW), plus CANCELLED
    / ABORTED / ERROR defensive matches) or ``timeout_sec`` elapses.

    Times out by raising ``RadarServerError`` with a clear message so callers
    can distinguish "still running" from "errored".

    Args:
        job_id: BuildSystemJob.Id to trigger.
        params: optional parameter dict (forwarded as query-string params).
        branch: optional branch (multibranch jobs).
        timeout_sec: hard ceiling on total wall time (default 3600).
        poll_interval_sec: seconds between polls (default 15).
        confirm_prod_write: required True on PROD; never auto-set.

    Returns:
        TriggerAndWaitOutput with the final BuildRecord, the terminal
        BuildMilestone name, and basic poll telemetry.

    Errors:
        - RadarProdWriteRequiresConfirmation: PROD without confirmation.
        - RadarServerError: trigger or poll timed out.
        - RadarAuthError, RadarValidationError, RadarNotFoundError: passed
          through from Radar.
    """
    await client.write_guard(
        "radar_trigger_and_wait",
        f"trigger job id={args.job_id} and wait up to {args.timeout_sec}s",
        confirm_prod_write,
    )

    # Resolve the job's product + component BEFORE triggering so we can poll
    # correctly. We hunt across the cached jobs of every product (no
    # single-job-by-id endpoint exists in radar-client).
    job: JobDto | None = None
    product_short_name: str | None = None
    products = await _cached_products(client)
    for p in products:
        try:
            jobs = await _cached_jobs(client, p.id)
        except RadarError:
            continue
        for j in jobs:
            if j.id == args.job_id:
                job = j
                product_short_name = p.short_name
                break
        if job is not None:
            break

    component_name = job.component_config_short_name if job else None

    # Build the webhook URL exactly like radar-client does: jobId then optional
    # branch then each param as URL-encoded key=value. We pass these via httpx
    # `params=` rather than baking the QS into the path so that httpx handles
    # the URL encoding.
    webhook_params: dict[str, Any] = {"jobId": args.job_id}
    if args.branch:
        webhook_params["branch"] = args.branch
    if args.params:
        for k, v in args.params.items():
            # All param values are stringified on the wire per the client.
            webhook_params[k] = "" if v is None else str(v)

    trigger_raw = await client.post(
        "/api/BuildSystemJob/WebhookJobTrigger",
        params=webhook_params,
        json=None,
    )

    out = TriggerAndWaitOutput(
        job_id=args.job_id,
        triggered=True,
        elapsed_sec=0,
        polled=0,
    )

    # Best-effort extract a build number from the trigger response so we can
    # match the right row on the polling list.
    build_number: int | None = None
    if isinstance(trigger_raw, dict):
        bn_raw = (
            trigger_raw.get("BuildNumber") or trigger_raw.get("buildNumber")
        )
        try:
            build_number = int(bn_raw) if bn_raw is not None else None
        except (TypeError, ValueError):
            build_number = None

    deadline = time.monotonic() + args.timeout_sec
    polls = 0
    while True:
        polls += 1
        record: BuildRecordDto | None = None

        if product_short_name and component_name:
            rows = await _get_builds_for_component(
                client,
                product=product_short_name,
                component=component_name,
                take=50,
            )
            for row in rows:
                if not isinstance(row, dict):
                    continue
                if build_number is not None:
                    bn = row.get("BuildNumber") or row.get("buildNumber")
                    try:
                        if int(bn) == build_number:
                            record = BuildRecordDto.model_validate(row)
                            break
                    except (TypeError, ValueError):
                        continue
                else:
                    # No build number known - take the most recent row.
                    record = BuildRecordDto.model_validate(row)
                    break

        if record is not None:
            milestone = record.build_milestone
            if _is_terminal_milestone(milestone):
                out.build_record = record
                out.final_status = milestone
                out.elapsed_sec = int(args.timeout_sec - max(deadline - time.monotonic(), 0))
                out.polled = polls
                return out
            out.build_record = record  # keep most-recent for timeout path
            out.final_status = milestone

        if time.monotonic() >= deadline:
            out.elapsed_sec = args.timeout_sec
            out.polled = polls
            raise RadarServerError(
                f"radar_trigger_and_wait: timeout after {args.timeout_sec}s "
                f"waiting for job id={args.job_id} (last milestone={out.final_status!r})",
            )

        await asyncio.sleep(args.poll_interval_sec)


# --------------------------------------------------------------------------- #
# 6. radar_full_release_audit
# --------------------------------------------------------------------------- #


async def _get_latest_build_for_job(
    client: RadarClient,
    job: JobDto,
    product_short_name: str | None,
) -> BuildRecordListItem | None:
    """Resolve job -> most recent BuildRecord. Returns None when none exist.

    Uses radar-client's ``build/GetBuildsForComponent`` POST shape.
    """
    component_name = job.component_config_short_name
    if not component_name or not product_short_name:
        return None
    rows = await _get_builds_for_component(
        client,
        product=product_short_name,
        component=component_name,
        take=1,
    )
    if not rows:
        return None
    return BuildRecordListItem.model_validate(rows[0])


async def _quality_summary(
    client: RadarClient,
    build_record_id: int,
) -> dict[str, int | bool]:
    """Pull tests + Coverity + dependency-table (parallel), roll up numbers.

    The ``has_bom`` / ``bom_locked`` fields are derived from whether
    ``Bom/BuildDependencyTable`` returned a populated payload - the previous
    ``/Bom/Bom`` endpoint is not used by radar-client and was unverified.
    The new signal is "did the build successfully publish a dependency
    table" rather than the older BOM-lock flag.
    """
    qp: dict[str, Any] = {"BuildRecordId": build_record_id}
    tests_co = _safe_get(client, "/api/Test/TestResults", params=qp)
    coverity_co = _safe_get(client, "/api/Coverity/CoverityResults", params=qp)
    bom_co = _safe_get(client, "/api/Bom/BuildDependencyTable", params=qp)
    (tests_raw, _t_err), (coverity_raw, _c_err), (bom_raw, _b_err) = await asyncio.gather(
        tests_co, coverity_co, bom_co,
    )

    passed = 0
    failed = 0
    for rec in _coerce_list(tests_raw):
        for suite in rec.get("TestSuites") or []:
            for case in suite.get("TestCaseResults") or []:
                result = str(case.get("Result") or "").strip().lower()
                if result == "passed":
                    passed += 1
                elif result == "failed":
                    failed += 1

    outstanding = 0
    for row in _coerce_list(coverity_raw):
        try:
            outstanding += int(row.get("OutstandingDefects") or 0)
        except (TypeError, ValueError):
            pass

    has_bom = isinstance(bom_raw, dict) and bool(
        bom_raw.get("OrbitDependencies")
        or bom_raw.get("UpstreamOrbitDependencies")
        or bom_raw.get("ArtifactoryDependencies")
        or bom_raw.get("EcmDependencies")
        or bom_raw.get("GitCheckouts"),
    )
    # bom_locked is no longer derivable from BuildDependencyTable (which has
    # no BomLocked column). Keep the field for backwards compatibility but
    # report False; callers should treat it as "unknown" going forward.
    bom_locked = False

    return {
        "test_passed": passed,
        "test_failed": failed,
        "outstanding_coverity_defects": outstanding,
        "has_bom": has_bom,
        "bom_locked": bom_locked,
    }


async def radar_full_release_audit(
    client: RadarClient,
    args: FullReleaseAuditInput,
) -> FullReleaseAuditOutput:
    """One-shot release readiness summary for an entire product.

    For each job under the product:
      - Resolve the latest BuildRecord (1 call per job).
      - For each latest build, fetch tests + Coverity + BOM in parallel,
        then aggregate pass/fail/defect counts + BOM lock state.

    Concurrency is capped at 10 simultaneous jobs to avoid stampeding Radar
    on products that own hundreds of jobs.

    Args:
        product_id: numeric Product.Id.
        product_short_name: alternative lookup (one of the two required).

    Returns:
        FullReleaseAuditOutput with one ReleaseAuditRow per job. Rows without
        a latest build still appear with their fields ``None`` and counts ``0``.
        Per-row errors are captured into ``ReleaseAuditRow.error`` without
        failing the audit overall.
    """
    product_id, product_short_name = await _resolve_product_id(
        client, args.product_id, args.product_short_name,
    )
    jobs = await _cached_jobs(client, product_id)

    sem = asyncio.Semaphore(_AUDIT_CONCURRENCY)

    async def _row(job: JobDto) -> ReleaseAuditRow:
        async with sem:
            row = ReleaseAuditRow(
                job_id=job.id,
                job_name=job.name,
                component_short_name=job.component_config_short_name,
            )
            try:
                latest = await _get_latest_build_for_job(
                    client, job, product_short_name,
                )
            except RadarError as exc:
                row.error = f"{type(exc).__name__}: {exc}"
                return row
            if latest is None:
                return row
            row.latest_build_record_id = latest.build_record_id
            row.latest_build_number = latest.build_number
            row.latest_build_milestone = latest.build_milestone_name
            try:
                summary = await _quality_summary(client, latest.build_record_id)
            except RadarError as exc:
                row.error = f"{type(exc).__name__}: {exc}"
                return row
            row.test_passed = int(summary["test_passed"])
            row.test_failed = int(summary["test_failed"])
            row.outstanding_coverity_defects = int(
                summary["outstanding_coverity_defects"],
            )
            row.has_bom = bool(summary["has_bom"])
            row.bom_locked = bool(summary["bom_locked"])
            return row

    rows = await asyncio.gather(*(_row(j) for j in jobs))
    return FullReleaseAuditOutput(
        product_id=product_id,
        product_short_name=product_short_name,
        rows=list(rows),
        jobs_scanned=len(jobs),
    )


# --------------------------------------------------------------------------- #
# 7. radar_find_first_failed_step
# --------------------------------------------------------------------------- #


async def radar_find_first_failed_step(
    client: RadarClient,
    args: FindFirstFailedStepInput,
) -> FindFirstFailedStepOutput:
    """First BuildStep with StepResult == 'FAILED' for a build, with its index.

    Pulls the full BuildRecord, extracts the embedded BuildSteps array, and
    linearly scans for the first failure. Returns ``first_failed=None`` when
    no failure exists (or when the build hasn't reported any steps yet).

    Args:
        build_record_id: numeric BuildRecord.Id.

    Returns:
        FindFirstFailedStepOutput with the failure (if any) and total step
        count for quick "X/Y steps complete" diagnostics.
    """
    try:
        raw = await client.get(
            "/api/Build/BuildRecord",
            params={"BuildRecordId": args.build_record_id},
        )
    except RadarNotFoundError:
        return FindFirstFailedStepOutput(
            build_record_id=args.build_record_id,
            total_steps=0,
            first_failed=None,
        )
    if not isinstance(raw, dict):
        return FindFirstFailedStepOutput(
            build_record_id=args.build_record_id,
            total_steps=0,
            first_failed=None,
        )

    steps_raw = raw.get("BuildSteps") or raw.get("buildSteps") or []
    steps = [BuildStep.model_validate(s) for s in steps_raw if isinstance(s, dict)]
    total = len(steps)
    for idx, step in enumerate(steps):
        result = (step.step_result or "").strip().upper()
        # radar-client mocks show 'SUCCESS' / 'FAILED' as the canonical
        # values. Treat ABORTED/UNSTABLE as failures as well since they are
        # standard Jenkins step results an operator would want flagged.
        if result in {"FAILED", "ABORTED", "UNSTABLE"}:
            return FindFirstFailedStepOutput(
                build_record_id=args.build_record_id,
                total_steps=total,
                first_failed=FirstFailedStep(index=idx, step=step, log_snippet=None),
            )
    return FindFirstFailedStepOutput(
        build_record_id=args.build_record_id,
        total_steps=total,
        first_failed=None,
    )


# --------------------------------------------------------------------------- #
# 8. radar_list_recent_failures
# --------------------------------------------------------------------------- #


def _parse_iso_or_none(s: str | None) -> datetime | None:
    """Parse an ISO 8601 timestamp into datetime; tolerates Z suffix."""
    if not s:
        return None
    from datetime import datetime as _dt
    from datetime import timezone as _tz

    iso = s.rstrip("Z")
    try:
        dt = _dt.fromisoformat(iso)
        if dt.tzinfo is None:
            dt = dt.replace(tzinfo=_tz.utc)
        return dt
    except ValueError:
        return None


async def radar_list_recent_failures(
    client: RadarClient,
    args: ListRecentFailuresInput,
) -> ListRecentFailuresOutput:
    """Failed BuildRecords for a product in the last N hours.

    There is no global cross-component BuildRecords endpoint in radar-client
    (the previous ``GET /api/Build/BuildRecords?milestoneHistory=BUILD FAILED``
    path was a fabrication). Instead we fan out per-component POSTs to
    ``build/GetBuildsForComponent`` with a BuildMilestone filter -
    matching the same shape radar-client uses for the per-component Builds
    table - and merge the results.

    This is N+1 (one POST per component) so we cap concurrency to keep Radar
    happy. The cleaner alternative is a dedicated backend endpoint; until
    that exists this is the only path that uses verified client conventions.

    Args:
        product_id: numeric Product.Id.
        product_short_name: alternative lookup.
        since_hours: lookback window (default 24, max 720 = 30 days).

    Returns:
        ListRecentFailuresOutput.failures - newest first.
    """
    from datetime import datetime as _dt
    from datetime import timedelta as _td
    from datetime import timezone as _tz

    product_id, prod_short_name = await _resolve_product_id(
        client, args.product_id, args.product_short_name,
    )
    if not prod_short_name:
        # Resolution didn't return a short name (product not in cache); we
        # cannot call GetBuildsForComponent without a product short name.
        return ListRecentFailuresOutput(
            product_id=product_id,
            since_hours=args.since_hours,
            failures=[],
        )

    jobs = await _cached_jobs(client, product_id)
    # Map component short name -> job (first wins; multiple jobs may target
    # the same component).
    comp_to_job: dict[str, JobDto] = {}
    for j in jobs:
        key = (j.component_config_short_name or "").casefold()
        if key and key not in comp_to_job:
            comp_to_job[key] = j

    cutoff = _dt.now(tz=_tz.utc) - _td(hours=args.since_hours)
    sem = asyncio.Semaphore(_AUDIT_CONCURRENCY)

    # The filter shape mirrors radar-client's BuildsSearchCriteria (Column +
    # Criteria). Backend validation of unknown columns is forgiving on the
    # observed servers, but if it tightens the fallback is to drop the
    # filter and do the milestone match client-side below.
    failed_filter = [{"Column": "BuildMilestone", "Criteria": "BUILD FAILED"}]

    async def _component_failures(comp: str) -> list[dict[str, Any]]:
        async with sem:
            try:
                return await _get_builds_for_component(
                    client,
                    product=prod_short_name,
                    component=comp,
                    take=50,
                    filters=failed_filter,
                )
            except RadarError as exc:
                _LOG.warning(
                    "list_recent_failures_component_failed",
                    product=prod_short_name,
                    component=comp,
                    error=str(exc),
                )
                return []

    # One POST per unique component on the product.
    per_comp = await asyncio.gather(
        *(_component_failures(c) for c in comp_to_job),
    )

    failures: list[RecentFailureRow] = []
    for rows in per_comp:
        for row in rows:
            if not isinstance(row, dict):
                continue
            comp_raw = str(row.get("ComponentName") or "").casefold()
            ts = _parse_iso_or_none(row.get("TimeStamp") or row.get("Timestamp"))
            if ts is not None and ts < cutoff:
                continue
            # Defensive client-side milestone check (in case the server
            # ignored our filter).
            milestone = str(
                row.get("BuildMilestoneName") or row.get("BuildMilestone") or "",
            ).strip().upper()
            if milestone and milestone != "BUILD FAILED":
                continue
            job = comp_to_job.get(comp_raw)
            try:
                brid = int(
                    row.get("BuildRecordId")
                    or row.get("BuildRecordID")
                    or 0,
                )
            except (TypeError, ValueError):
                continue
            if brid <= 0:
                continue
            failures.append(
                RecentFailureRow(
                    build_record_id=brid,
                    component_name=row.get("ComponentName"),
                    component_version=row.get("ComponentVersion"),
                    build_number=row.get("BuildNumber"),
                    job_id=job.id if job else None,
                    job_name=job.name if job else None,
                    timestamp=row.get("TimeStamp") or row.get("Timestamp"),
                    build_milestone_name=row.get("BuildMilestoneName")
                    or row.get("BuildMilestone"),
                    build_url=row.get("BuildUrl"),
                ),
            )

    # Newest first: sort by timestamp descending where possible.
    failures.sort(
        key=lambda f: (_parse_iso_or_none(f.timestamp) or _dt.min.replace(tzinfo=_tz.utc)),
        reverse=True,
    )

    return ListRecentFailuresOutput(
        product_id=product_id,
        since_hours=args.since_hours,
        failures=failures,
    )


# --------------------------------------------------------------------------- #
# 9. radar_dependency_consumers
# --------------------------------------------------------------------------- #


async def radar_dependency_consumers(
    client: RadarClient,
    args: DependencyConsumersInput,
) -> DependencyConsumersOutput:
    """Reverse-dependency graph: which downstream builds list THIS one as a dep?

    Calls ``GET /api/Bom/BuildDependencyTable?BuildRecordId=N`` (the same
    endpoint radar-client uses for the build Dependencies tab) and returns
    the ``OrbitDependencies`` array. In radar-client's data model
    ``OrbitDependencies`` is rendered on the ``Downstream`` table - i.e.
    these are the consumers of the queried build.

    The previous ``/Bom/OrbitDependency/Consumers`` path was unverified and
    is not used by radar-client; it has been removed.

    Args:
        build_record_id: the upstream BuildRecord whose consumers we want.

    Returns:
        DependencyConsumersOutput with one row per downstream BuildRecord
        and the path that was queried.
    """
    path = "/api/Bom/BuildDependencyTable"
    out = DependencyConsumersOutput(
        build_record_id=args.build_record_id,
        endpoint_used=path,
    )
    try:
        raw = await client.get(
            path,
            params={"BuildRecordId": args.build_record_id},
        )
    except RadarNotFoundError:
        return out

    if not isinstance(raw, dict):
        return out
    # The downstream consumers live in the OrbitDependencies array per
    # radar-client's Downstream.tsx route. UpstreamOrbitDependencies are NOT
    # consumers (they are this build's own dependencies) and are skipped.
    rows = raw.get("OrbitDependencies") or []
    if not isinstance(rows, list):
        return out
    consumers: list[DependencyConsumerRow] = []
    for row in rows:
        if not isinstance(row, dict):
            continue
        # OrbitDependency wire shape (see src/redux/slices/build/types.ts:289):
        #   {BuildMilestone, BuildNumber, ComponentLongName, ComponentVersion,
        #    DependencyBuildRecordId, Link, ProductLongName, TimeStamp, Type}
        try:
            brid = int(row.get("DependencyBuildRecordId") or 0)
        except (TypeError, ValueError):
            continue
        if brid <= 0:
            continue
        # BuildNumber arrives as a string in the client type; coerce to int
        # when possible so downstream consumers can do math, fall back to
        # the raw string otherwise.
        bn_raw = row.get("BuildNumber")
        build_number: int | None
        try:
            build_number = int(bn_raw) if bn_raw is not None else None
        except (TypeError, ValueError):
            build_number = None
        consumers.append(
            DependencyConsumerRow(
                build_record_id=brid,
                component_name=row.get("ComponentLongName"),
                component_version=row.get("ComponentVersion"),
                build_number=build_number,
                build_milestone=row.get("BuildMilestone"),
                timestamp=row.get("TimeStamp"),
            ),
        )
    out.consumers = consumers
    return out


# --------------------------------------------------------------------------- #
# 10. radar_create_full_job (WRITE)
# --------------------------------------------------------------------------- #


def _branch_strategy_to_job_type(strategy: str) -> str:
    """Map our 'mb'|'single' shorthand to Radar's 'mb pipeline'|'pipeline'."""
    s = strategy.strip().lower()
    if s in ("mb", "multibranch", "mb pipeline"):
        return "mb pipeline"
    if s in ("single", "pipeline"):
        return "pipeline"
    raise RadarValidationError(
        f"radar_create_full_job: branch_strategy={strategy!r} must be 'mb' or 'single'.",
    )


async def _ensure_component(
    client: RadarClient,
    product_id: int,
    name: str,
    short_name: str,
) -> tuple[int | None, bool]:
    """Return (component_id, created_flag).

    Looks up an existing Component by short name on the product. If absent,
    POSTs to ``/api/Component/Create`` and returns the new id with
    created=True. Missing endpoints (404 on list or create) surface as
    ``RadarError`` to the caller.

    UNVERIFIED: ``/api/Component/GetComponentsByProductId`` and
    ``/api/Component/Create`` are not used by radar-client (no fetch epic
    found). They may exist as backend-only admin endpoints; if they do not,
    the create-job composite will fail at the component-ensure step with a
    clear error. The BuildSystemJob/Create call at the end of the chain is
    verified against ``src/redux/epics/jobs/createJobEpic.ts``.
    """
    # Try fetching the existing components first.
    try:
        raw = await client.get(
            "/api/Component/GetComponentsByProductId",
            params={"productId": product_id},
        )
    except RadarNotFoundError:
        raw = []
    rows = raw if isinstance(raw, list) else []
    for row in rows:
        if not isinstance(row, dict):
            continue
        existing_short = (row.get("ShortName") or row.get("Name") or "").casefold()
        if existing_short == short_name.casefold():
            try:
                return int(row.get("Id")), False
            except (TypeError, ValueError):
                continue

    body = {
        "ProductId": product_id,
        "Name": name,
        "ShortName": short_name,
    }
    created = await client.post("/api/Component/Create", json=body)
    if isinstance(created, dict):
        new_id = created.get("Id")
        try:
            return int(new_id), True
        except (TypeError, ValueError):
            return None, True
    return None, True


async def _ensure_component_config(
    client: RadarClient,
    product_id: int,
    component_id: int | None,
    short_name: str,
    long_name: str,
) -> tuple[int | None, bool]:
    """Return (component_config_id, created_flag) for a ComponentConfig."""
    raw = await client.get(
        "/api/Component/GetComponentConfigsByProductId",
        params={"productId": product_id},
    )
    rows = raw if isinstance(raw, list) else []
    for row in rows:
        if not isinstance(row, dict):
            continue
        existing_short = (row.get("ShortName") or "").casefold()
        if existing_short == short_name.casefold():
            try:
                return int(row.get("Id")), False
            except (TypeError, ValueError):
                continue

    body: dict[str, Any] = {
        "ProductId": product_id,
        "ShortName": short_name,
        "LongName": long_name,
    }
    if component_id is not None:
        body["ComponentId"] = component_id
    created = await client.post("/api/Component/CreateConfig", json=body)
    if isinstance(created, dict):
        new_id = created.get("Id")
        try:
            return int(new_id), True
        except (TypeError, ValueError):
            return None, True
    return None, True


async def radar_create_full_job(
    client: RadarClient,
    args: CreateFullJobInput,
    confirm_prod_write: bool = False,
) -> CreateFullJobOutput:
    """End-to-end Component + ComponentConfig + BuildSystemJob creation.

    Idempotent at each step: if a Component / ComponentConfig with the
    requested short name already exists under the product, it is reused;
    otherwise it is created. The BuildSystemJob is always created (we do not
    try to detect duplicates by name - that's Radar's job and it returns 409).

    On partial failure (e.g. ComponentConfig created but job creation fails)
    the tool returns with ``error`` populated and the partial-state fields set
    so the operator can finish manually. It does NOT automatically roll back.

    Args:
        product_id: numeric Product.Id (must already exist).
        component_name: long name for the Component (used when creating).
        component_short_name: short name for both Component and ComponentConfig.
        job_name: BuildSystemJob.Name (unique per ComponentConfig).
        repo_owner / repo_name: GHE coordinates.
        scm_script_path: Jenkinsfile path inside the repo.
        branch_strategy: 'mb' (default; multibranch) or 'single'.
        component_config_short_name: optional override; defaults to
            ``component_short_name``.
        github_instance_id: optional GithubInstance.Id; defaults to the first
            active instance returned by Radar.
        confirm_prod_write: required True on PROD; never auto-set.

    Returns:
        CreateFullJobOutput with the (possibly-partial) chain of resource
        IDs + the constructed JenkinsUrl on full success.

    Errors:
        - RadarProdWriteRequiresConfirmation: PROD without confirmation.
        - RadarValidationError: bad branch_strategy.
        - RadarAuthError, RadarServerError: from underlying calls; surfaced
          via the ``error`` field rather than raising once any partial state
          has been created.
    """
    op_summary = (
        f"create full job: product={args.product_id} "
        f"component={args.component_short_name!r} job={args.job_name!r}"
    )
    await client.write_guard("radar_create_full_job", op_summary, confirm_prod_write)

    job_type = _branch_strategy_to_job_type(args.branch_strategy)
    cc_short_name = args.component_config_short_name or args.component_short_name

    out = CreateFullJobOutput(product_id=args.product_id)

    # Resolve a github instance id when not supplied.
    github_instance_id = args.github_instance_id
    if github_instance_id is None:
        instances = await _cached_github_instances(client)
        active = next((g for g in instances if g.active is not False), None)
        if active is None:
            out.error = "No active GithubInstance found and none supplied."
            return out
        github_instance_id = active.id

    # 1) Component
    try:
        component_id, component_created = await _ensure_component(
            client, args.product_id, args.component_name, args.component_short_name,
        )
    except RadarError as exc:
        out.error = f"component step: {type(exc).__name__}: {exc}"
        return out
    out.component_id = component_id
    out.component_created = component_created

    # 2) ComponentConfig
    try:
        cc_id, cc_created = await _ensure_component_config(
            client,
            args.product_id,
            component_id,
            cc_short_name,
            args.component_name,
        )
    except RadarError as exc:
        out.error = f"component_config step: {type(exc).__name__}: {exc}"
        return out
    out.component_config_id = cc_id
    out.component_config_created = cc_created
    if cc_id is None:
        out.error = "ComponentConfig create did not return an Id."
        return out

    # 3) BuildSystemJob
    job_body: dict[str, Any] = {
        "ComponentConfigId": cc_id,
        "Name": args.job_name,
        "Type": job_type,
        "ScmProvider": "github",
        "ScmScriptPath": args.scm_script_path,
        "ScmDiscovery": "branches",
        "ScmIncludes": "*",
        "RepoName": args.repo_name,
        "RepoOwner": args.repo_owner,
        "Active": True,
        "BranchBuildStrategy": "Default",
        "GithubInstanceId": github_instance_id,
        "BuildOriginPRHead": False,
        "BuildOriginPRMerge": False,
        "BuildForkPRHead": False,
        "BuildForkPRMerge": False,
    }
    try:
        created = await client.post("/api/BuildSystemJob/Create", json=job_body)
    except RadarError as exc:
        out.error = f"job step: {type(exc).__name__}: {exc}"
        # Invalidate the cached jobs list so re-tries see fresh state.
        client.cache.invalidate("jobs_per_product", key=args.product_id)
        return out

    if isinstance(created, dict):
        new_id_raw = created.get("Id")
        try:
            out.job_id = int(new_id_raw) if new_id_raw is not None else None
        except (TypeError, ValueError):
            out.job_id = None
        out.jenkins_url = created.get("JenkinsUrl")
        out.job_created = out.job_id is not None
    else:
        out.error = "BuildSystemJob/Create did not return a dict."

    # Always invalidate jobs cache for this product so list_jobs sees the new row.
    client.cache.invalidate("jobs_per_product", key=args.product_id)
    return out


# --------------------------------------------------------------------------- #
# MCP registration
# --------------------------------------------------------------------------- #


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register every composite tool against the MCP server.

    The MCP SDK is duck-typed here so this module imports without the SDK.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(
        name="radar_resolve_jenkinsfile",
        description=radar_resolve_jenkinsfile.__doc__ or "",
    )
    async def _resolve_jenkinsfile_tool(jenkins_url: str) -> dict[str, Any]:
        result = await radar_resolve_jenkinsfile(
            client, ResolveJenkinsfileInput(jenkins_url=jenkins_url),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_find_build_for_jenkins_build",
        description=radar_find_build_for_jenkins_build.__doc__ or "",
    )
    async def _find_build_tool(jenkins_url: str, build_number: int) -> dict[str, Any]:
        result = await radar_find_build_for_jenkins_build(
            client,
            FindBuildForJenkinsBuildInput(
                jenkins_url=jenkins_url, build_number=build_number,
            ),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_get_full_build_picture",
        description=radar_get_full_build_picture.__doc__ or "",
    )
    async def _full_build_picture_tool(build_record_id: int) -> dict[str, Any]:
        result = await radar_get_full_build_picture(
            client, FullBuildPictureInput(build_record_id=build_record_id),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_enumerate_active_validation_surface",
        description=radar_enumerate_active_validation_surface.__doc__ or "",
    )
    async def _enumerate_surface_tool(
        product_short_names: list[str] | None = None,
    ) -> dict[str, Any]:
        result = await radar_enumerate_active_validation_surface(
            client,
            EnumerateValidationSurfaceInput(product_short_names=product_short_names),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_trigger_and_wait",
        description=radar_trigger_and_wait.__doc__ or "",
    )
    async def _trigger_and_wait_tool(  # noqa: PLR0913
        job_id: int,
        params: dict[str, Any] | None = None,
        branch: str | None = None,
        timeout_sec: int = 3600,
        poll_interval_sec: int = 15,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_trigger_and_wait(
            client,
            TriggerAndWaitInput(
                job_id=job_id,
                params=params,
                branch=branch,
                timeout_sec=timeout_sec,
                poll_interval_sec=poll_interval_sec,
            ),
            confirm_prod_write=confirm_prod_write,
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_full_release_audit",
        description=radar_full_release_audit.__doc__ or "",
    )
    async def _full_release_audit_tool(
        product_id: int | None = None,
        product_short_name: str | None = None,
    ) -> dict[str, Any]:
        result = await radar_full_release_audit(
            client,
            FullReleaseAuditInput(
                product_id=product_id, product_short_name=product_short_name,
            ),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_find_first_failed_step",
        description=radar_find_first_failed_step.__doc__ or "",
    )
    async def _first_failed_tool(build_record_id: int) -> dict[str, Any]:
        result = await radar_find_first_failed_step(
            client, FindFirstFailedStepInput(build_record_id=build_record_id),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_list_recent_failures",
        description=radar_list_recent_failures.__doc__ or "",
    )
    async def _recent_failures_tool(
        product_id: int | None = None,
        product_short_name: str | None = None,
        since_hours: int = 24,
    ) -> dict[str, Any]:
        result = await radar_list_recent_failures(
            client,
            ListRecentFailuresInput(
                product_id=product_id,
                product_short_name=product_short_name,
                since_hours=since_hours,
            ),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_dependency_consumers",
        description=radar_dependency_consumers.__doc__ or "",
    )
    async def _dependency_consumers_tool(build_record_id: int) -> dict[str, Any]:
        result = await radar_dependency_consumers(
            client, DependencyConsumersInput(build_record_id=build_record_id),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_create_full_job",
        description=radar_create_full_job.__doc__ or "",
    )
    async def _create_full_job_tool(  # noqa: PLR0913
        product_id: int,
        component_name: str,
        component_short_name: str,
        job_name: str,
        repo_owner: str,
        repo_name: str,
        scm_script_path: str,
        branch_strategy: str = "mb",
        component_config_short_name: str | None = None,
        github_instance_id: int | None = None,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_create_full_job(
            client,
            CreateFullJobInput(
                product_id=product_id,
                component_name=component_name,
                component_short_name=component_short_name,
                job_name=job_name,
                repo_owner=repo_owner,
                repo_name=repo_name,
                scm_script_path=scm_script_path,
                branch_strategy=branch_strategy,
                component_config_short_name=component_config_short_name,
                github_instance_id=github_instance_id,
            ),
            confirm_prod_write=confirm_prod_write,
        )
        return result.model_dump(by_alias=False)
