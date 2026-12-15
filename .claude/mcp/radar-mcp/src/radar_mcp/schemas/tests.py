"""Pydantic schemas for the Test / AVScan / Defect / Coverage / Security domain.

Covers the read-side DTOs for the eight quality surfaces hung off a
``BuildRecord`` in Radar, plus the composite ``radar_get_full_quality_summary``
output that fans them all out in parallel.

Field aliases use Radar's PascalCase wire format; ``populate_by_name=True``
lets callers construct the models from either snake_case or PascalCase.
"""

from __future__ import annotations

from typing import Any

from pydantic import AliasChoices, BaseModel, ConfigDict, Field

# --------------------------------------------------------------------------- #
# Common input.
# --------------------------------------------------------------------------- #


class BuildRecordIdInput(BaseModel):
    """Input shape for every per-build read tool in this domain."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(
        ...,
        validation_alias=AliasChoices("BuildRecordId", "buildRecordId", "build_record_id"),
        serialization_alias="BuildRecordId",
        description="Radar BuildRecord primary key.",
    )


# --------------------------------------------------------------------------- #
# Test results (TestRecord / TestSuite / TestCaseResult).
# --------------------------------------------------------------------------- #


class TestCaseResultDto(BaseModel):
    """One test-case row (Result is upper-cased by Radar on read)."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    test_result_id: int | None = Field(default=None, alias="TestResultId")
    name: str | None = Field(default=None, alias="Name")
    result: str | None = Field(default=None, alias="Result")


class TestSuiteDto(BaseModel):
    """One suite within a TestRecord.

    radar-client mock (src/test/mocks/build.ts) confirms the server returns
    Result/Passed/Pending/Failed/Skipped/TotalTests in addition to
    TotalNumberOfTests + TestRecordId. Surface them as typed fields rather
    than relying on ``extra="allow"`` to keep them queryable.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    test_suite_id: int | None = Field(default=None, alias="TestSuiteId")
    test_record_id: int | None = Field(default=None, alias="TestRecordId")
    test_suite_name: str | None = Field(default=None, alias="TestSuiteName")
    result: str | None = Field(default=None, alias="Result")
    passed: int | None = Field(default=None, alias="Passed")
    pending: int | None = Field(default=None, alias="Pending")
    failed: int | None = Field(default=None, alias="Failed")
    skipped: int | None = Field(default=None, alias="Skipped")
    total_tests: int | None = Field(default=None, alias="TotalTests")
    total_number_of_tests: int | None = Field(
        default=None, alias="TotalNumberOfTests",
    )
    test_case_results: list[TestCaseResultDto] = Field(
        default_factory=list, alias="TestCaseResults",
    )


class TestRecordDto(BaseModel):
    """One TestRecord (e.g. one BVT run) with nested suites + cases."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    test_record_id: int | None = Field(default=None, alias="TestRecordId")
    build_record_id: int | None = Field(default=None, alias="BuildRecordId")
    test_type: str | None = Field(default=None, alias="TestType")
    platform: str | None = Field(default=None, alias="Platform")
    architecture: str | None = Field(default=None, alias="Architecture")
    url: str | None = Field(
        default=None,
        validation_alias=AliasChoices("URL", "Url"),
        serialization_alias="URL",
    )
    result: str | None = Field(default=None, alias="Result")
    test_suites: list[TestSuiteDto] = Field(
        default_factory=list, alias="TestSuites",
    )


class TestResultsOutput(BaseModel):
    """Wrapper returned from ``radar_get_test_results``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    records: list[TestRecordDto] = Field(default_factory=list)
    not_found: bool = Field(
        default=False,
        description=(
            "True when Radar returned 404 for this build's test results. "
            "The build itself may still exist - this scan was just not run."
        ),
    )


# --------------------------------------------------------------------------- #
# AV scan results (lives on BuildRecord columns + ScannedArtifact list).
# --------------------------------------------------------------------------- #


class ScannedArtifactDto(BaseModel):
    """One artifact path/checksum registered for AV scanning."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    id: int | None = Field(default=None, alias="Id")
    path: str | None = Field(default=None, alias="Path")
    checksum: str | None = Field(default=None, alias="Checksum")


class AvScanResultsOutput(BaseModel):
    """AV scan snapshot for a build.

    Three AV columns live on ``BuildRecord`` itself (``AVScanStatus`` all caps,
    ``AvScanError``, ``AvScanDatVersion`` per radar-client BuildRecord type at
    src/redux/slices/build/types.ts:209-249 + mock at src/test/mocks/build.ts:77).
    There is NO ``AvScanJobId`` on BuildRecord - the field was dropped.

    The artifacts list is a separate query against ``/api/Artifacts/Artifacts``
    (radar-backend ArtifactsController returns ``ScannedArtifactsDto`` with
    ``Url``, ``Root``, ``Artifacts``). radar-client itself does not use this
    endpoint - the UI reads ``ArtifactoryURL`` and ``ArtifactsRoot`` directly
    off the BuildRecord - but the backend exposes it so we keep using it for
    the richer per-file checksum list.
    """

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    status: str | None = Field(
        default=None,
        description="AVScanStatus from BuildRecord (e.g. Submitted, In Progress, Successful, Failed).",
    )
    error: str | None = Field(default=None, description="AvScanError, if any.")
    dat_version: str | None = Field(
        default=None, description="AvScanDatVersion - the signature version used.",
    )
    artifactory_url: str | None = Field(
        default=None,
        description=(
            "ArtifactoryURL from BuildRecord (preferred) or Url from the "
            "ScannedArtifactsDto fallback."
        ),
    )
    artifactory_root: str | None = Field(
        default=None,
        description=(
            "ArtifactsRoot from BuildRecord (preferred) or Root from the "
            "ScannedArtifactsDto fallback."
        ),
    )
    artifacts: list[ScannedArtifactDto] = Field(default_factory=list)
    not_found: bool = Field(
        default=False,
        description="True when neither BuildRecord nor any AV data was found for this id.",
    )


# --------------------------------------------------------------------------- #
# Defects.
#
# There is no DefectController. The two real defect surfaces are:
#   * BuildRecord.OpenProjectDefects (denormalized count from Jira at build creation)
#   * Coverity's OutstandingDefects + per-defect CoverityFailure rows.
# We return both here so callers see "defects" as a single concept.
# --------------------------------------------------------------------------- #


class CoverityFailureDto(BaseModel):
    """One Coverity defect.

    radar-client slice type + mock (src/test/mocks/build.ts:473-491) shows the
    server returns Category, Cid, Classification, File, Impact, Severity, Type
    only - no CoverityFailureId is delivered to clients. We accept it via
    ``extra="allow"`` if a future backend version exposes it but do not type it.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    cid: int | None = Field(default=None, alias="Cid")
    severity: str | None = Field(default=None, alias="Severity")
    classification: str | None = Field(default=None, alias="Classification")
    impact: str | None = Field(default=None, alias="Impact")
    file: str | None = Field(default=None, alias="File")
    category: str | None = Field(default=None, alias="Category")
    type: str | None = Field(default=None, alias="Type")


class CoverityResultDto(BaseModel):
    """Per-target Coverity scan summary."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    coverity_result_id: int | None = Field(default=None, alias="CoverityResultId")
    build_record_id: int | None = Field(default=None, alias="BuildRecordId")
    files_analyzed: int | None = Field(default=None, alias="FilesAnalyzed")
    total_loc_analyzed: int | None = Field(default=None, alias="TotalLOCAnalyzed")
    functions_analyzed: int | None = Field(default=None, alias="FunctionsAnalyzed")
    paths_analyzed: int | None = Field(default=None, alias="PathsAnalyzed")
    duration: str | None = Field(default=None, alias="Duration")
    url: str | None = Field(
        default=None,
        validation_alias=AliasChoices("URL", "Url"),
        serialization_alias="URL",
    )
    new_defects_found: int | None = Field(default=None, alias="NewDefectsFound")
    outstanding_defects: int | None = Field(
        default=None,
        validation_alias=AliasChoices("OutstandingDefectsFound", "OutstandingDefects"),
        serialization_alias="OutstandingDefectsFound",
    )
    build_target: str | None = Field(default=None, alias="BuildTarget")
    defects_list: list[CoverityFailureDto] = Field(
        default_factory=list, alias="DefectsList",
    )


class DefectsOutput(BaseModel):
    """Composite defects view for a build."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    coverity_results: list[CoverityResultDto] = Field(default_factory=list)
    total_outstanding_coverity_defects: int = 0
    total_new_coverity_defects: int = 0
    not_found: bool = Field(
        default=False,
        description="True when Radar returned 404 for Coverity results for this build.",
    )


# --------------------------------------------------------------------------- #
# Code coverage.
# --------------------------------------------------------------------------- #


class CodeCoverageResultDto(BaseModel):
    """One code-coverage measurement row."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    code_coverage_result_id: int | None = Field(
        default=None, alias="CodeCoverageResultId",
    )
    build_record_id: int | None = Field(default=None, alias="BuildRecordId")
    function_coverage: float | None = Field(default=None, alias="FunctionCoverage")
    uncovered_functions: int | None = Field(default=None, alias="UncoveredFunctions")
    decision_coverage: float | None = Field(default=None, alias="DecisionCoverage")
    uncovered_decision: int | None = Field(default=None, alias="UncoveredDecision")
    coverage_type: str | None = Field(default=None, alias="CoverageType")
    coverage_tool: str | None = Field(default=None, alias="CoverageTool")
    coverage_tool_version: str | None = Field(
        default=None, alias="CoverageToolVersion",
    )
    url: str | None = Field(
        default=None,
        validation_alias=AliasChoices("URL", "Url"),
        serialization_alias="URL",
    )


class CodeCoverageOutput(BaseModel):
    """Wrapper for ``radar_get_code_coverage``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    results: list[CodeCoverageResultDto] = Field(default_factory=list)
    not_found: bool = False


# --------------------------------------------------------------------------- #
# Security scan (Qwiet AI / ShiftLeft).
#
# Radar stores only AppName + Id (Qwiet scan id) and builds the URL on read.
# No findings/severities/CVEs live in Radar.
# --------------------------------------------------------------------------- #


class SourceCodeRefDto(BaseModel):
    """Nested source-code reference embedded in a QwietAiScan.

    Shape from radar-client mock src/test/mocks/build.ts:528-534 -
    GithubInstanceName, Id, Hash, Path, Url. May be null on the wire when the
    scan has no associated checkout.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    id: int | None = Field(default=None, alias="Id")
    github_instance_name: str | None = Field(
        default=None, alias="GithubInstanceName",
    )
    hash: str | None = Field(default=None, alias="Hash")
    path: str | None = Field(default=None, alias="Path")
    url: str | None = Field(default=None, alias="Url")


class QwietAiScanDto(BaseModel):
    """One Qwiet AI scan pointer.

    radar-client mock (src/test/mocks/build.ts:522-547) shows the wire shape
    is a nested ``SourceCode`` object (or null) - NOT a flat ``SourceCodeId``.
    Url here is PascalCase ``Url`` (NOT ``URL``) per the same mock.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    id: int | None = Field(default=None, alias="Id")
    app_name: str | None = Field(default=None, alias="AppName")
    branch: str | None = Field(default=None, alias="Branch")
    timestamp: str | None = Field(default=None, alias="Timestamp")
    location: str | None = Field(default=None, alias="Location")
    build_record_id: int | None = Field(default=None, alias="BuildRecordId")
    source_code: SourceCodeRefDto | None = Field(
        default=None, alias="SourceCode",
    )
    url: str | None = Field(default=None, alias="Url")


class SecurityScanOutput(BaseModel):
    """Wrapper for ``radar_get_security_scan``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    scans: list[QwietAiScanDto] = Field(default_factory=list)
    not_found: bool = False


# --------------------------------------------------------------------------- #
# Composite full-quality summary.
# --------------------------------------------------------------------------- #


class FullQualitySummary(BaseModel):
    """Aggregated quality view: tests + av + defects + coverage + security."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    tests: TestResultsOutput
    av_scan: AvScanResultsOutput
    defects: DefectsOutput
    coverage: CodeCoverageOutput
    security: SecurityScanOutput
    any_failures: bool = Field(
        ...,
        description=(
            "True if any sub-section indicates a failure or non-clean state: "
            "an AV scan in Failed state, any failed test case, or outstanding "
            "Coverity defects > 0."
        ),
    )
    fetch_errors: dict[str, str] = Field(
        default_factory=dict,
        description=(
            "Map of section name -> error message for sections that raised "
            "non-404 errors. Sections that 404'd are NOT errors - they are "
            "represented by not_found=True on the section."
        ),
    )


def _coerce_list(payload: Any) -> list[dict[str, Any]]:  # noqa: ANN401
    """Tolerate either a bare list or a {Results:[...]} envelope from Radar."""
    if payload is None:
        return []
    if isinstance(payload, list):
        return [item for item in payload if isinstance(item, dict)]
    if isinstance(payload, dict):
        for key in ("Results", "Items", "Data", "Records"):
            inner = payload.get(key)
            if isinstance(inner, list):
                return [item for item in inner if isinstance(item, dict)]
        # Single object response.
        return [payload]
    return []
