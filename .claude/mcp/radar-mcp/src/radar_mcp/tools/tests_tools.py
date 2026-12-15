"""Read tools for the Test / AVScan / Defect / Coverage / Security domain.

Each per-build read endpoint may legitimately 404 when the corresponding scan
was never run for that build, even though the build itself exists. These tools
therefore CATCH ``RadarNotFoundError`` and return their output models with
``not_found=True`` (or empty list contents) rather than re-raising.

The composite ``radar_get_full_quality_summary`` fans out all five reads in
parallel via ``asyncio.gather`` and aggregates an ``any_failures`` boolean.
"""

from __future__ import annotations

import asyncio
from typing import TYPE_CHECKING, Any

from radar_mcp.errors import RadarNotFoundError
from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.tests import (
    AvScanResultsOutput,
    BuildRecordIdInput,
    CodeCoverageOutput,
    CodeCoverageResultDto,
    CoverityResultDto,
    DefectsOutput,
    FullQualitySummary,
    QwietAiScanDto,
    ScannedArtifactDto,
    SecurityScanOutput,
    TestRecordDto,
    TestResultsOutput,
    _coerce_list,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


# --------------------------------------------------------------------------- #
# Test results.
# --------------------------------------------------------------------------- #


async def radar_get_test_results(
    client: RadarClient,
    args: BuildRecordIdInput,
) -> TestResultsOutput:
    """Get all functional test records (with nested suites + cases) for a build.

    Wraps ``GET /api/Test/TestResults?BuildRecordId=N`` (the same endpoint
    radar-client uses at src/redux/epics/build/fetchTestsEpic.ts:9-16).
    Returns an empty list with ``not_found=True`` when Radar returns 404 -
    the build may exist but no functional tests were ever reported for it.

    Wire shape per radar-client mock (src/test/mocks/build.ts:566-688):
    each TestRecord returns ``URL`` (all caps), ``Result`` and a list of
    ``TestSuites`` (each with ``Result``/``Passed``/``Pending``/``Failed``/
    ``Skipped``/``TotalTests``/``TotalNumberOfTests`` plus
    ``TestCaseResults``). The schema aliases handle the all-caps ``URL``.

    Args:
        args: ``BuildRecordIdInput`` with the target ``build_record_id``.

    Returns:
        ``TestResultsOutput`` with ``records`` populated; ``not_found=True``
        when the upstream returned 404.

    Errors:
        - RadarAuthError: bad credentials / 401-403.
        - RadarServerError: 5xx from Radar.
    """
    try:
        raw = await client.get(
            "/api/Test/TestResults",
            params={"BuildRecordId": args.build_record_id},
        )
    except RadarNotFoundError:
        return TestResultsOutput(
            build_record_id=args.build_record_id,
            records=[],
            not_found=True,
        )

    records = [TestRecordDto.model_validate(item) for item in _coerce_list(raw)]
    return TestResultsOutput(
        build_record_id=args.build_record_id,
        records=records,
        not_found=False,
    )


# --------------------------------------------------------------------------- #
# AV scan results.
# --------------------------------------------------------------------------- #


async def radar_get_avscan_results(
    client: RadarClient,
    args: BuildRecordIdInput,
) -> AvScanResultsOutput:
    """Get AV scan status + scanned-artifact list for a build.

    Composite read: there is NO dedicated AVScan endpoint on radar-backend.
    Instead this tool joins two calls the way the UI would assemble the data:

    1. ``GET /api/Build/BuildRecord?BuildRecordId=N`` -- the canonical lookup
       used by radar-client (src/redux/epics/build/fetchRecordEpic.ts:9-16).
       The BuildRecord row carries the AV columns ``AVScanStatus`` (all caps),
       ``AvScanError``, ``AvScanDatVersion`` plus ``ArtifactoryURL`` and
       ``ArtifactsRoot``. Note: there is NO ``AvScanJobId`` on BuildRecord.
    2. ``GET /api/Artifacts/Artifacts?BuildRecordId=N`` -- the backend
       ``ArtifactsController`` returns a ``ScannedArtifactsDto`` with ``Url``,
       ``Root`` and the per-file ``Artifacts`` list (Id/Path/Checksum). The UI
       does not call this; we do, because it carries the per-artifact
       checksums that the BuildRecord row does not.

    Both sources can 404 independently:

    * BuildRecord 404 -> the build id is wrong: returns ``not_found=True``
      with all fields ``None``.
    * Artifacts 404 -> the build exists but no artifacts were ever registered:
      returns the BuildRecord-derived fields populated and ``artifacts=[]``.

    Args:
        args: ``BuildRecordIdInput`` with the target ``build_record_id``.

    Returns:
        ``AvScanResultsOutput`` describing the AV state for the build.

    Errors:
        - RadarAuthError: bad credentials / 401-403.
        - RadarServerError: 5xx from Radar.
    """
    build: dict[str, Any] | None = None
    try:
        raw_build = await client.get(
            "/api/Build/BuildRecord",
            params={"BuildRecordId": args.build_record_id},
        )
        if isinstance(raw_build, dict):
            build = raw_build
    except RadarNotFoundError:
        return AvScanResultsOutput(
            build_record_id=args.build_record_id,
            not_found=True,
        )

    artifactory_url_fallback: str | None = None
    artifactory_root_fallback: str | None = None
    artifacts: list[ScannedArtifactDto] = []
    try:
        raw_artifacts = await client.get(
            "/api/Artifacts/Artifacts",
            params={"BuildRecordId": args.build_record_id},
        )
    except RadarNotFoundError:
        raw_artifacts = None

    if isinstance(raw_artifacts, dict):
        # ScannedArtifactsDto from radar-backend serializes `Url` and `Root`.
        artifactory_url_fallback = raw_artifacts.get("Url")
        artifactory_root_fallback = raw_artifacts.get("Root")
        inner = raw_artifacts.get("Artifacts")
        if isinstance(inner, list):
            artifacts = [
                ScannedArtifactDto.model_validate(a)
                for a in inner
                if isinstance(a, dict)
            ]

    def _pick(*keys: str) -> Any:  # noqa: ANN401
        if build is None:
            return None
        for k in keys:
            if k in build:
                return build[k]
        return None

    # BuildRecord is authoritative for URL/Root (matches what radar-client
    # surfaces); fall back to the ScannedArtifactsDto values if absent.
    artifactory_url = _pick("ArtifactoryURL", "ArtifactoryUrl") or artifactory_url_fallback
    artifactory_root = _pick("ArtifactsRoot") or artifactory_root_fallback

    return AvScanResultsOutput(
        build_record_id=args.build_record_id,
        status=_pick("AVScanStatus", "AvScanStatus"),
        error=_pick("AvScanError", "AVScanError"),
        dat_version=_pick("AvScanDatVersion", "AVScanDatVersion"),
        artifactory_url=artifactory_url,
        artifactory_root=artifactory_root,
        artifacts=artifacts,
        not_found=False,
    )


# --------------------------------------------------------------------------- #
# Defects.
# --------------------------------------------------------------------------- #


async def radar_get_defects(
    client: RadarClient,
    args: BuildRecordIdInput,
) -> DefectsOutput:
    """Get Coverity defects/findings for a build.

    There is NO dedicated ``DefectController`` on radar-backend. The canonical
    "defects" surface that radar-client exposes (via
    src/redux/epics/build/fetchCoverityEpic.ts:9-16) is Coverity static-analysis
    findings, so this tool wraps
    ``GET /api/Coverity/CoverityResults?BuildRecordId=N`` and aggregates
    outstanding / new defect counts across all build targets.

    Wire-shape gotchas (from radar-client mock src/test/mocks/build.ts:468-502):
    Coverity rows return ``OutstandingDefectsFound`` (NOT ``OutstandingDefects``)
    and ``URL`` (all caps, NOT ``Url``). The schema aliases handle both.

    Args:
        args: ``BuildRecordIdInput`` with the target ``build_record_id``.

    Returns:
        ``DefectsOutput`` with per-target ``coverity_results`` plus rolled-up
        totals. ``not_found=True`` when Coverity was never run for this build.

    Errors:
        - RadarAuthError: bad credentials / 401-403.
        - RadarServerError: 5xx from Radar.
    """
    try:
        raw = await client.get(
            "/api/Coverity/CoverityResults",
            params={"BuildRecordId": args.build_record_id},
        )
    except RadarNotFoundError:
        return DefectsOutput(
            build_record_id=args.build_record_id,
            coverity_results=[],
            total_outstanding_coverity_defects=0,
            total_new_coverity_defects=0,
            not_found=True,
        )

    results = [
        CoverityResultDto.model_validate(item) for item in _coerce_list(raw)
    ]
    total_outstanding = sum((r.outstanding_defects or 0) for r in results)
    total_new = sum((r.new_defects_found or 0) for r in results)

    return DefectsOutput(
        build_record_id=args.build_record_id,
        coverity_results=results,
        total_outstanding_coverity_defects=total_outstanding,
        total_new_coverity_defects=total_new,
        not_found=False,
    )


# --------------------------------------------------------------------------- #
# Code coverage.
# --------------------------------------------------------------------------- #


async def radar_get_code_coverage(
    client: RadarClient,
    args: BuildRecordIdInput,
) -> CodeCoverageOutput:
    """Get code coverage results for a build.

    Wraps ``GET /api/CodeCoverage/CodeCoverageResults?buildRecordId=N``.
    A build may have multiple coverage rows (one per CoverageType / tool); all
    are returned. ``not_found=True`` when no coverage was ever submitted.

    Args:
        args: ``BuildRecordIdInput`` with the target ``build_record_id``.

    Returns:
        ``CodeCoverageOutput`` with all per-tool coverage rows for this build.

    Errors:
        - RadarAuthError: bad credentials / 401-403.
        - RadarServerError: 5xx from Radar.
    """
    try:
        raw = await client.get(
            "/api/CodeCoverage/CodeCoverageResults",
            params={"BuildRecordId": args.build_record_id},
        )
    except RadarNotFoundError:
        return CodeCoverageOutput(
            build_record_id=args.build_record_id,
            results=[],
            not_found=True,
        )

    results = [
        CodeCoverageResultDto.model_validate(item) for item in _coerce_list(raw)
    ]
    return CodeCoverageOutput(
        build_record_id=args.build_record_id,
        results=results,
        not_found=False,
    )


# --------------------------------------------------------------------------- #
# Security scan (Qwiet AI / ShiftLeft).
# --------------------------------------------------------------------------- #


async def radar_get_security_scan(
    client: RadarClient,
    args: BuildRecordIdInput,
) -> SecurityScanOutput:
    """Get Qwiet AI (ShiftLeft) security scan pointers for a build.

    Wraps ``GET /api/QwietAi/Scans?buildRecordId=N``. Note Radar stores only
    AppName + scan id; the actual findings live in Qwiet's SaaS at
    ``https://app.shiftleft.io/apps/{AppName}/summary?scan={Id}``. The ``url``
    field on each scan is computed by Radar on read.

    Args:
        args: ``BuildRecordIdInput`` with the target ``build_record_id``.

    Returns:
        ``SecurityScanOutput`` with one entry per registered Qwiet scan.

    Errors:
        - RadarAuthError: bad credentials / 401-403.
        - RadarServerError: 5xx from Radar.
    """
    try:
        raw = await client.get(
            "/api/QwietAi/Scans",
            params={"BuildRecordId": args.build_record_id},
        )
    except RadarNotFoundError:
        return SecurityScanOutput(
            build_record_id=args.build_record_id,
            scans=[],
            not_found=True,
        )

    scans = [QwietAiScanDto.model_validate(item) for item in _coerce_list(raw)]
    return SecurityScanOutput(
        build_record_id=args.build_record_id,
        scans=scans,
        not_found=False,
    )


# --------------------------------------------------------------------------- #
# Composite: full quality summary.
# --------------------------------------------------------------------------- #


def _has_failed_test(records: list[TestRecordDto]) -> bool:
    """Inspect TestRecord results + nested case results for any failure."""
    for rec in records:
        if (rec.result or "").strip().lower() == "failed":
            return True
        for suite in rec.test_suites:
            for case in suite.test_case_results:
                if (case.result or "").strip().lower() == "failed":
                    return True
    return False


async def radar_get_full_quality_summary(
    client: RadarClient,
    args: BuildRecordIdInput,
) -> FullQualitySummary:
    """Aggregate every quality surface for a build into one call.

    Fans out the five per-build read tools in parallel:

    * ``radar_get_test_results``
    * ``radar_get_avscan_results``
    * ``radar_get_defects``
    * ``radar_get_code_coverage``
    * ``radar_get_security_scan``

    Sub-calls that 404 are NOT errors - they are reflected as ``not_found=True``
    on the relevant section. Non-404 errors (5xx, auth, etc.) are captured in
    the ``fetch_errors`` map without raising, so the user always gets back a
    partial dossier.

    ``any_failures`` is True when any of the following hold:

    * AV scan status is ``"Failed"`` (case-insensitive).
    * Any TestRecord overall result is ``"Failed"`` or any nested test case is
      ``"Failed"``.
    * Total outstanding Coverity defects > 0.

    Args:
        args: ``BuildRecordIdInput`` with the target ``build_record_id``.

    Returns:
        ``FullQualitySummary`` containing all five sections.

    Errors:
        Does not raise for per-section 404 or per-section non-404 errors;
        only configuration / wiring errors propagate (e.g. auth refresh fails
        before the first request can be sent).
    """
    results = await asyncio.gather(
        radar_get_test_results(client, args),
        radar_get_avscan_results(client, args),
        radar_get_defects(client, args),
        radar_get_code_coverage(client, args),
        radar_get_security_scan(client, args),
        return_exceptions=True,
    )

    fetch_errors: dict[str, str] = {}
    section_names = ("tests", "av_scan", "defects", "coverage", "security")
    section_defaults: dict[str, Any] = {
        "tests": TestResultsOutput(
            build_record_id=args.build_record_id, records=[], not_found=True,
        ),
        "av_scan": AvScanResultsOutput(
            build_record_id=args.build_record_id, not_found=True,
        ),
        "defects": DefectsOutput(
            build_record_id=args.build_record_id, not_found=True,
        ),
        "coverage": CodeCoverageOutput(
            build_record_id=args.build_record_id, results=[], not_found=True,
        ),
        "security": SecurityScanOutput(
            build_record_id=args.build_record_id, scans=[], not_found=True,
        ),
    }

    resolved: dict[str, Any] = {}
    for name, value in zip(section_names, results, strict=True):
        if isinstance(value, BaseException):
            _LOG.warning(
                "quality_section_failed",
                section=name,
                error=str(value),
            )
            fetch_errors[name] = f"{type(value).__name__}: {value}"
            resolved[name] = section_defaults[name]
        else:
            resolved[name] = value

    tests: TestResultsOutput = resolved["tests"]
    av: AvScanResultsOutput = resolved["av_scan"]
    defects: DefectsOutput = resolved["defects"]

    any_failures = False
    if (av.status or "").strip().lower() == "failed":
        any_failures = True
    if not tests.not_found and _has_failed_test(tests.records):
        any_failures = True
    if defects.total_outstanding_coverity_defects > 0:
        any_failures = True

    return FullQualitySummary(
        build_record_id=args.build_record_id,
        tests=tests,
        av_scan=av,
        defects=defects,
        coverage=resolved["coverage"],
        security=resolved["security"],
        any_failures=any_failures,
        fetch_errors=fetch_errors,
    )


# --------------------------------------------------------------------------- #
# MCP registration.
# --------------------------------------------------------------------------- #


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register all six tools against the MCP server.

    Mirrors the duck-typed pattern from ``raw_tool.register`` so this module
    can be imported in tests without instantiating an MCP server.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(
        name="radar_get_test_results",
        description=radar_get_test_results.__doc__ or "",
    )
    async def _test_results_tool(build_record_id: int) -> TestResultsOutput:
        return await radar_get_test_results(
            client, BuildRecordIdInput(build_record_id=build_record_id),
        )

    @decorator(
        name="radar_get_avscan_results",
        description=radar_get_avscan_results.__doc__ or "",
    )
    async def _avscan_tool(build_record_id: int) -> AvScanResultsOutput:
        return await radar_get_avscan_results(
            client, BuildRecordIdInput(build_record_id=build_record_id),
        )

    @decorator(
        name="radar_get_defects",
        description=radar_get_defects.__doc__ or "",
    )
    async def _defects_tool(build_record_id: int) -> DefectsOutput:
        return await radar_get_defects(
            client, BuildRecordIdInput(build_record_id=build_record_id),
        )

    @decorator(
        name="radar_get_code_coverage",
        description=radar_get_code_coverage.__doc__ or "",
    )
    async def _coverage_tool(build_record_id: int) -> CodeCoverageOutput:
        return await radar_get_code_coverage(
            client, BuildRecordIdInput(build_record_id=build_record_id),
        )

    @decorator(
        name="radar_get_security_scan",
        description=radar_get_security_scan.__doc__ or "",
    )
    async def _security_tool(build_record_id: int) -> SecurityScanOutput:
        return await radar_get_security_scan(
            client, BuildRecordIdInput(build_record_id=build_record_id),
        )

    @decorator(
        name="radar_get_full_quality_summary",
        description=radar_get_full_quality_summary.__doc__ or "",
    )
    async def _summary_tool(build_record_id: int) -> FullQualitySummary:
        return await radar_get_full_quality_summary(
            client, BuildRecordIdInput(build_record_id=build_record_id),
        )
