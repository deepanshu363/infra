"""Pydantic schemas for the Wave-C composite tools.

These models are inputs/outputs for the 10 cross-domain orchestration tools
defined in ``radar_mcp.tools.composite_tools``. Composites compose other
domains, so the output models reference per-domain DTOs (BuildRecord, JobDto,
BomDto, ...) from the sibling ``schemas/*`` modules.

Every model uses ``ConfigDict(extra='ignore', populate_by_name=True)`` so they
can be hydrated from raw Radar JSON (PascalCase) or constructed in Python
(snake_case).
"""

from __future__ import annotations

from typing import Any

from pydantic import BaseModel, ConfigDict, Field

from radar_mcp.schemas.bom import BomDto
from radar_mcp.schemas.builds import (
    BuildArtifacts,
    BuildRecordDto,
    BuildRecordListItem,
    BuildStep,
    BuildStepList,
)
from radar_mcp.schemas.buildsystem_jobs import JobDto
from radar_mcp.schemas.tests import (
    AvScanResultsOutput,
    CodeCoverageOutput,
    DefectsOutput,
    SecurityScanOutput,
    TestResultsOutput,
)


class _CompositeModel(BaseModel):
    """Shared base for every composite input/output model."""

    model_config = ConfigDict(extra="ignore", populate_by_name=True)


# --------------------------------------------------------------------------- #
# 1. radar_resolve_jenkinsfile
# --------------------------------------------------------------------------- #


class ResolveJenkinsfileInput(_CompositeModel):
    """Input for ``radar_resolve_jenkinsfile``."""

    jenkins_url: str = Field(
        ...,
        description=(
            "Any Jenkins URL pointing at a job or one of its builds, "
            "e.g. https://jenkins.../job/<product>/job/<component>/job/<job>/123/"
        ),
    )


class ResolveJenkinsfileOutput(_CompositeModel):
    """Output for ``radar_resolve_jenkinsfile``.

    Fields are populated best-effort: when the parsed Jenkins URL maps cleanly
    onto a Radar product + job, all fields are filled. When the URL maps to a
    product whose job catalog has no row matching the parsed folder path,
    job-level fields are ``None`` and ``matched`` is False.
    """

    jenkins_url: str
    matched: bool = Field(
        default=False,
        description=(
            "True when the parsed URL resolved to a concrete BuildSystemJob row "
            "in Radar's catalog."
        ),
    )
    product_id: int | None = None
    product_short_name: str | None = None
    component_config_id: int | None = None
    component_short_name: str | None = None
    job_id: int | None = None
    job_name: str | None = None
    repo_owner: str | None = None
    repo_name: str | None = None
    scm_script_path: str | None = None
    branch: str | None = None
    build_number: int | None = None
    ghe_blob_url: str | None = Field(
        default=None,
        description=(
            "Constructed https://<gh-domain>/<owner>/<repo>/blob/<branch>/"
            "<scm_script_path> link; useful for jumping straight to the "
            "Jenkinsfile in GHE."
        ),
    )


# --------------------------------------------------------------------------- #
# 2. radar_find_build_for_jenkins_build
# --------------------------------------------------------------------------- #


class FindBuildForJenkinsBuildInput(_CompositeModel):
    """Input for ``radar_find_build_for_jenkins_build``."""

    jenkins_url: str = Field(
        ...,
        description="Jenkins URL of the job (or of one of its builds).",
    )
    build_number: int = Field(
        ...,
        description="Jenkins build number (e.g. 123) to find the BuildRecord for.",
    )


class FindBuildForJenkinsBuildOutput(_CompositeModel):
    """Output for ``radar_find_build_for_jenkins_build``.

    ``record`` is ``None`` when no BuildRecord matches; that may mean either the
    build was triggered outside of pipeline-common's radar.call() flow (so no
    Radar row was ever created) or the build number is wrong.
    """

    jenkins_url: str
    build_number: int
    job_id: int | None = None
    record: BuildRecordListItem | None = None


# --------------------------------------------------------------------------- #
# 3. radar_get_full_build_picture
# --------------------------------------------------------------------------- #


class FullBuildPictureInput(_CompositeModel):
    """Input for ``radar_get_full_build_picture``."""

    build_record_id: int = Field(..., description="Radar BuildRecord primary key.")


class FullBuildPictureOutput(_CompositeModel):
    """Output for ``radar_get_full_build_picture``.

    Every sub-resource is fanned out in parallel. Missing/404 sub-resources
    become ``None`` rather than raising; sections that fail with a non-404 are
    surfaced as a key in ``fetch_errors``.
    """

    build_record_id: int
    build_record: BuildRecordDto | None = None
    steps: list[BuildStep] = Field(default_factory=list)
    artifacts: BuildArtifacts | None = None
    bom: BomDto | None = None
    test_results: TestResultsOutput | None = None
    avscan: AvScanResultsOutput | None = None
    defects: DefectsOutput | None = None
    code_coverage: CodeCoverageOutput | None = None
    security_scan: SecurityScanOutput | None = None
    fetch_errors: dict[str, str] = Field(default_factory=dict)


# --------------------------------------------------------------------------- #
# 4. radar_enumerate_active_validation_surface
# --------------------------------------------------------------------------- #


class EnumerateValidationSurfaceInput(_CompositeModel):
    """Input for ``radar_enumerate_active_validation_surface``."""

    product_short_names: list[str] | None = Field(
        default=None,
        description=(
            "Optional filter list of product short names. When None or empty, "
            "every active product is included."
        ),
    )


class ValidationSurfaceRow(_CompositeModel):
    """One row of the flattened validation surface (a single job)."""

    product_id: int | None = None
    product_short_name: str | None = None
    component_config_id: int | None = None
    component_short_name: str | None = None
    job_id: int
    job_name: str
    type: str | None = None
    repo_owner: str | None = None
    repo_name: str | None = None
    scm_script_path: str | None = None
    jenkins_url: str | None = None
    active: bool | None = None


class EnumerateValidationSurfaceOutput(_CompositeModel):
    """Output for ``radar_enumerate_active_validation_surface``."""

    products_scanned: int
    rows: list[ValidationSurfaceRow] = Field(default_factory=list)


# --------------------------------------------------------------------------- #
# 5. radar_trigger_and_wait
# --------------------------------------------------------------------------- #


class TriggerAndWaitInput(_CompositeModel):
    """Input for ``radar_trigger_and_wait`` (WRITE)."""

    job_id: int = Field(..., description="BuildSystemJob.Id to trigger.")
    params: dict[str, Any] | None = Field(
        default=None,
        description="Optional parameter dict forwarded to /WebhookJobTrigger.",
    )
    branch: str | None = Field(
        default=None,
        description="Optional branch (required for multibranch pipelines).",
    )
    timeout_sec: int = Field(
        default=3600,
        ge=1,
        le=86400,
        description="Max seconds to poll before raising RadarServerError.",
    )
    poll_interval_sec: int = Field(
        default=15,
        ge=1,
        le=300,
        description="Seconds between BuildRecord polls.",
    )


class TriggerAndWaitOutput(_CompositeModel):
    """Output for ``radar_trigger_and_wait``."""

    job_id: int
    triggered: bool
    build_record: BuildRecordDto | None = None
    final_status: str | None = Field(
        default=None,
        description="BuildMilestone name at terminal state (e.g. BUILD PASSED).",
    )
    elapsed_sec: int
    polled: int = Field(
        default=0,
        description="Number of BuildRecord polls executed before terminal state.",
    )


# --------------------------------------------------------------------------- #
# 6. radar_full_release_audit
# --------------------------------------------------------------------------- #


class FullReleaseAuditInput(_CompositeModel):
    """Input for ``radar_full_release_audit``.

    Accepts EITHER a numeric ``product_id`` or a ``product_short_name``; the
    tool resolves the short name to id via the cached products list.
    """

    product_id: int | None = None
    product_short_name: str | None = None


class ReleaseAuditRow(_CompositeModel):
    """One job's release-readiness summary line."""

    job_id: int
    job_name: str
    component_short_name: str | None = None
    latest_build_record_id: int | None = None
    latest_build_number: int | None = None
    latest_build_milestone: str | None = None
    test_passed: int = 0
    test_failed: int = 0
    outstanding_coverity_defects: int = 0
    has_bom: bool = False
    bom_locked: bool = False
    error: str | None = Field(
        default=None,
        description="Per-row error message captured without failing the audit.",
    )


class FullReleaseAuditOutput(_CompositeModel):
    """Output for ``radar_full_release_audit``."""

    product_id: int
    product_short_name: str | None = None
    rows: list[ReleaseAuditRow] = Field(default_factory=list)
    jobs_scanned: int = 0


# --------------------------------------------------------------------------- #
# 7. radar_find_first_failed_step
# --------------------------------------------------------------------------- #


class FindFirstFailedStepInput(_CompositeModel):
    """Input for ``radar_find_first_failed_step``."""

    build_record_id: int


class FirstFailedStep(_CompositeModel):
    """A single failed BuildStep + its 0-based index in the steps array."""

    index: int
    step: BuildStep
    log_snippet: str | None = Field(
        default=None,
        description=(
            "Optional snippet of console log near the failed step. Currently "
            "always None - Radar's ConsoleLog endpoint is line-oriented, not "
            "step-keyed, so a precise excerpt requires the caller to pull the "
            "console separately. Field reserved for future enrichment."
        ),
    )


class FindFirstFailedStepOutput(_CompositeModel):
    """Output for ``radar_find_first_failed_step``."""

    build_record_id: int
    total_steps: int
    first_failed: FirstFailedStep | None = None


# --------------------------------------------------------------------------- #
# 8. radar_list_recent_failures
# --------------------------------------------------------------------------- #


class ListRecentFailuresInput(_CompositeModel):
    """Input for ``radar_list_recent_failures``.

    Accepts EITHER ``product_id`` or ``product_short_name``.
    """

    product_id: int | None = None
    product_short_name: str | None = None
    since_hours: int = Field(
        default=24,
        ge=1,
        le=720,
        description="Lookback window in hours. Max 30 days.",
    )


class RecentFailureRow(_CompositeModel):
    """One failed build row with the joined job + component info."""

    build_record_id: int
    component_name: str | None = None
    component_version: str | None = None
    build_number: int | None = None
    job_id: int | None = None
    job_name: str | None = None
    timestamp: str | None = None
    build_milestone_name: str | None = None
    build_url: str | None = None


class ListRecentFailuresOutput(_CompositeModel):
    """Output for ``radar_list_recent_failures``."""

    product_id: int
    since_hours: int
    failures: list[RecentFailureRow] = Field(default_factory=list)


# --------------------------------------------------------------------------- #
# 9. radar_dependency_consumers
# --------------------------------------------------------------------------- #


class DependencyConsumersInput(_CompositeModel):
    """Input for ``radar_dependency_consumers``."""

    build_record_id: int = Field(
        ...,
        description=(
            "The upstream BuildRecord.Id. The tool returns every downstream "
            "build that listed this as an OrbitDependency."
        ),
    )


class DependencyConsumerRow(_CompositeModel):
    """One downstream BuildRecord that consumes the queried build."""

    build_record_id: int
    component_name: str | None = None
    component_version: str | None = None
    build_number: int | None = None
    build_milestone: str | None = None
    timestamp: str | None = None


class DependencyConsumersOutput(_CompositeModel):
    """Output for ``radar_dependency_consumers``."""

    build_record_id: int
    consumers: list[DependencyConsumerRow] = Field(default_factory=list)
    endpoint_used: str = Field(
        default="",
        description="Path that was queried, for diagnostics.",
    )


# --------------------------------------------------------------------------- #
# 10. radar_create_full_job
# --------------------------------------------------------------------------- #


class CreateFullJobInput(_CompositeModel):
    """Input for ``radar_create_full_job`` (WRITE).

    Drives a 3-step orchestration: ensure Component exists, ensure
    ComponentConfig exists, then create the BuildSystemJob.
    """

    product_id: int = Field(..., description="Radar Product.Id.")
    component_name: str = Field(..., description="Long name for the Component.")
    component_short_name: str = Field(
        ...,
        description="Short name used as ComponentConfig.ShortName and the Jenkins folder.",
    )
    job_name: str = Field(..., description="BuildSystemJob.Name (unique per ComponentConfig).")
    repo_owner: str
    repo_name: str
    scm_script_path: str = Field(
        ...,
        description="Path of the Jenkinsfile within the repo (e.g. '.orbit/standard.groovy').",
    )
    branch_strategy: str = Field(
        default="mb",
        description=(
            "'mb' => 'mb pipeline' (multibranch); 'single' => 'pipeline'. Other "
            "values raise RadarValidationError."
        ),
    )
    component_config_short_name: str | None = Field(
        default=None,
        description=(
            "Optional override for the ComponentConfig short name. Defaults to "
            "``component_short_name`` when None."
        ),
    )
    github_instance_id: int | None = Field(
        default=None,
        description=(
            "Existing GithubInstance.Id. When None, the first active "
            "GithubInstance is used."
        ),
    )


class CreateFullJobOutput(_CompositeModel):
    """Output for ``radar_create_full_job``.

    On partial failure (e.g. ComponentConfig created but job creation fails)
    the tool returns with ``error`` populated and the partial-state fields set
    so the operator can manually finish or roll back. The tool does NOT
    automatically roll back.
    """

    product_id: int
    component_id: int | None = None
    component_config_id: int | None = None
    job_id: int | None = None
    jenkins_url: str | None = None
    component_created: bool = False
    component_config_created: bool = False
    job_created: bool = False
    error: str | None = None


# --------------------------------------------------------------------------- #
# Re-exports (so callers can `from schemas.composite import *`).
# --------------------------------------------------------------------------- #


__all__ = [
    "BuildStepList",  # re-exported for convenience
    "CreateFullJobInput",
    "CreateFullJobOutput",
    "DependencyConsumerRow",
    "DependencyConsumersInput",
    "DependencyConsumersOutput",
    "EnumerateValidationSurfaceInput",
    "EnumerateValidationSurfaceOutput",
    "FindBuildForJenkinsBuildInput",
    "FindBuildForJenkinsBuildOutput",
    "FindFirstFailedStepInput",
    "FindFirstFailedStepOutput",
    "FirstFailedStep",
    "FullBuildPictureInput",
    "FullBuildPictureOutput",
    "FullReleaseAuditInput",
    "FullReleaseAuditOutput",
    "JobDto",  # convenience
    "ListRecentFailuresInput",
    "ListRecentFailuresOutput",
    "RecentFailureRow",
    "ReleaseAuditRow",
    "ResolveJenkinsfileInput",
    "ResolveJenkinsfileOutput",
    "TriggerAndWaitInput",
    "TriggerAndWaitOutput",
    "ValidationSurfaceRow",
]
