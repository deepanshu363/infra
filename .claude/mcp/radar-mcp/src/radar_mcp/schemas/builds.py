"""Pydantic schemas for the BuildRecord read-side domain.

Models for the six BuildRecord read tools:

* ``BuildRecordDto`` - the flat composite returned by GET /Build/BuildRecord.
* ``BuildRecordListItem`` - one row from
  ``BuildRecordWithComponentAndMilestoneDto`` (GET /Build/BuildRecords or
  GET /Build/GetLatestPromotedBuilds).
* ``BuildStep`` and ``BuildStepList`` - per-step result rows.
* ``BuildArtifactArtifactory`` / ``BuildArtifactFileshare`` and the
  ``BuildArtifacts`` envelope which unifies both.
* Input models for tool arguments.

Radar serializes BuildRecord-domain payloads in PascalCase. radar-backend uses
``PropertyNamingPolicy = null`` so JSON keys are the C# property names verbatim.
DTOs in radar-backend are the source of truth for casing (notably ``URL`` and
``ID`` are ALLCAPS in the wire); these aliases are copied character-for-character
from ``RadarBackend/Models/Output/Build/BuildRecordDto.cs`` and
``BuildRecordWithComponentAndMilestoneDto.cs``. ``populate_by_name=True`` keeps
Python-side construction ergonomic (handy for tests).
"""

from __future__ import annotations

from pydantic import BaseModel, ConfigDict, Field


class _RadarModel(BaseModel):
    """Base: PascalCase aliases populate from JSON; snake_case in Python; extras ignored."""

    model_config = ConfigDict(populate_by_name=True, extra="ignore")


# --------------------------------------------------------------------------- #
# BuildArtifact sub-records (used by BuildRecordDto and BuildArtifacts envelope)
# --------------------------------------------------------------------------- #


class BuildArtifactFileshare(_RadarModel):
    """``BuildArtifactFileshareDto`` from radar-backend.

    Shape (per ``Models/Output/Build/BuildArtifactFileshareDto.cs``):

    * ``FullPath``  - canonical UNC path (the only field the radar-client UI
      consumes).
    * ``Server``    - server hostname.
    * ``RelativePath`` - share-relative path.

    The client (``slices/build/types.ts``) only models ``FullPath``; the other
    two are populated by the backend but ignored UI-side. We expose all three
    here for callers that want them.
    """

    full_path: str | None = Field(default=None, alias="FullPath")
    server: str | None = Field(default=None, alias="Server")
    relative_path: str | None = Field(default=None, alias="RelativePath")


class BuildArtifactArtifactory(_RadarModel):
    """Artifactory artifact info.

    ``BuildRecordDto`` flattens Artifactory fields onto the record itself, so
    this model is constructed from those flat fields (``ArtifactoryURL``,
    ``ArtifactoryBuildURL``, ``ArtifactoryServer``,
    ``ArtifactoryServerCredentialId``, ``ArtifactsRoot``). Backend casing uses
    ALLCAPS ``URL`` per ``BuildRecordDto.cs``.
    """

    artifactory_url: str | None = Field(default=None, alias="ArtifactoryURL")
    artifactory_build_url: str | None = Field(default=None, alias="ArtifactoryBuildURL")
    artifactory_server: str | None = Field(default=None, alias="ArtifactoryServer")
    artifactory_server_credential_id: str | None = Field(
        default=None,
        alias="ArtifactoryServerCredentialId",
    )
    artifacts_root: str | None = Field(default=None, alias="ArtifactsRoot")


# --------------------------------------------------------------------------- #
# BuildStep
# --------------------------------------------------------------------------- #


class BuildStep(_RadarModel):
    """One BuildStep row (per Jenkins stage).

    Wire shape from ``BuildStepDto.cs`` is ``{BuildStepId, StepName, StepResult,
    TimeStamp}``. The radar-client mock (``test/mocks/build.ts``) additionally
    shows ``BuildRecordId`` echoed on each step - that comes from the entity
    when the dto path isn't used; we tolerate it.
    """

    build_step_id: int | None = Field(default=None, alias="BuildStepId")
    build_record_id: int | None = Field(default=None, alias="BuildRecordId")
    step_name: str = Field(alias="StepName")
    step_result: str | None = Field(default=None, alias="StepResult")
    timestamp: str | None = Field(default=None, alias="TimeStamp")


class BuildStepList(_RadarModel):
    """Envelope returned by ``radar_get_build_steps``."""

    build_record_id: int
    steps: list[BuildStep]


# --------------------------------------------------------------------------- #
# BuildRecord (full) - GET /api/Build/BuildRecord
# --------------------------------------------------------------------------- #


class BuildRecordDto(_RadarModel):
    """Flat composite returned by GET /api/Build/BuildRecord.

    Mirrors ``RadarBackend/Models/Output/Build/BuildRecordDto.cs``. Note the
    backend ALLCAPS conventions: ``BuildRecordID``, ``ProductID``,
    ``ComponentID``, ``BuildURL``, ``ArtifactoryURL``, ``ArtifactoryBuildURL``,
    ``RadarBuildURL``, ``AVScanStatus``, ``GUID``. These differ from snake-case
    intuition and pydantic alias matching IS case-sensitive, so any
    typo silently nulls the field.
    """

    build_record_id: int = Field(alias="BuildRecordID")
    build_system: str | None = Field(default=None, alias="BuildSystem")
    build_system_version: str | None = Field(default=None, alias="BuildSystemVersion")
    product_id: int | None = Field(default=None, alias="ProductID")
    component_id: int | None = Field(default=None, alias="ComponentID")
    component_name: str | None = Field(default=None, alias="ComponentName")
    component_version: str | None = Field(default=None, alias="ComponentVersion")
    build_number: int | None = Field(default=None, alias="BuildNumber")
    type_: str | None = Field(default=None, alias="Type")
    package_number: int | None = Field(default=None, alias="PackageNumber")
    package_type: str | None = Field(default=None, alias="PackageType")
    build_system_number: int | None = Field(default=None, alias="BuildSystemNumber")
    build_milestone: str | None = Field(default=None, alias="BuildMilestone")
    promotion_state: int | None = Field(default=None, alias="PromotionState")
    branch: str | None = Field(default=None, alias="Branch")
    timestamp: str | None = Field(default=None, alias="Timestamp")
    radar_build_url: str | None = Field(default=None, alias="RadarBuildURL")
    build_url: str | None = Field(default=None, alias="BuildURL")
    artifactory_url: str | None = Field(default=None, alias="ArtifactoryURL")
    artifactory_build_url: str | None = Field(default=None, alias="ArtifactoryBuildURL")
    artifactory_server: str | None = Field(default=None, alias="ArtifactoryServer")
    artifactory_server_credential_id: str | None = Field(
        default=None,
        alias="ArtifactoryServerCredentialId",
    )
    artifacts_root: str | None = Field(default=None, alias="ArtifactsRoot")
    build_artifact_fileshare: BuildArtifactFileshare | None = Field(
        default=None,
        alias="BuildArtifactFileshare",
    )
    build_result: str | None = Field(default=None, alias="BuildResult")
    build_comment: str | None = Field(default=None, alias="BuildComment")
    bug_tracking_project_name: str | None = Field(default=None, alias="BugTrackingProjectName")
    bug_tracking_project_version: str | None = Field(
        default=None,
        alias="BugTrackingProjectVersion",
    )
    bug_tracking_components: str | None = Field(default=None, alias="BugTrackingComponents")
    open_project_defects: int | None = Field(default=None, alias="OpenProjectDefects")
    build_steps: list[BuildStep] | None = Field(default=None, alias="BuildSteps")
    kick_off_comment: str | None = Field(default=None, alias="KickOffComment")
    user_info: str | None = Field(default=None, alias="UserInfo")
    retain_permanently: int | None = Field(default=None, alias="RetainPermanently")
    whitelisting_status: str | None = Field(default=None, alias="WhitelistingStatus")
    build_system_job_name: str | None = Field(default=None, alias="BuildSystemJobName")
    av_scan_status: str | None = Field(default=None, alias="AVScanStatus")
    av_scan_error: str | None = Field(default=None, alias="AvScanError")
    av_scan_dat_version: str | None = Field(default=None, alias="AvScanDatVersion")
    is_retainable: bool | None = Field(default=None, alias="isRetainable")
    s3_copied: bool | None = Field(default=None, alias="S3Copied")
    guid: str | None = Field(default=None, alias="GUID")


# --------------------------------------------------------------------------- #
# BuildRecord list view -
# GET /api/Build/BuildRecords  and  GET /api/Build/GetLatestPromotedBuilds
# --------------------------------------------------------------------------- #


class BuildRecordListItem(_RadarModel):
    """One row from the BuildRecords / GetLatestPromotedBuilds endpoints.

    Mirrors ``RadarBackend/Models/Output/Build/BuildRecordWithComponentAndMilestoneDto.cs``.
    Casing carefully: the list DTO uses ``BuildRecordID`` (ALLCAPS), ``BuildURL``
    (ALLCAPS), ``ArtifactoryURL`` (ALLCAPS), ``ProductID``, ``ComponentID``,
    ``TimeStamp`` (capital S). It also has the milestone joined as
    ``BuildMilestoneId`` (regular case) + ``BuildMilestoneName``. ``S3Copied`` is
    a byte (0/1) on the backend; we model as int to avoid losing the tri-state
    semantics.

    These endpoints are NOT exercised by the radar-client UI (the UI uses
    POST /build/GetBuildsForComponent[Version] which returns a totally
    different envelope ``{Builds, Columns, Count}``). They DO exist server-side
    (see ``BuildController.BuildRecords`` line 535 and
    ``BuildController.GetLatestPromotedBuilds`` line 577) but the response shape
    here is verified against the backend DTO only.
    """

    build_record_id: int = Field(alias="BuildRecordID")
    product_id: int | None = Field(default=None, alias="ProductID")
    component_id: int | None = Field(default=None, alias="ComponentID")
    component_name: str | None = Field(default=None, alias="ComponentName")
    component_version: str | None = Field(default=None, alias="ComponentVersion")
    build_number: int | None = Field(default=None, alias="BuildNumber")
    package_number: int | None = Field(default=None, alias="PackageNumber")
    type_: str | None = Field(default=None, alias="Type")
    package_type: str | None = Field(default=None, alias="PackageType")
    build_system_number: int | None = Field(default=None, alias="BuildSystemNumber")
    build_milestone_name: str | None = Field(default=None, alias="BuildMilestoneName")
    build_milestone_id: int | None = Field(default=None, alias="BuildMilestoneId")
    promotion_state: int | None = Field(default=None, alias="PromotionState")
    branch: str | None = Field(default=None, alias="Branch")
    timestamp: str | None = Field(default=None, alias="TimeStamp")
    build_url: str | None = Field(default=None, alias="BuildURL")
    artifactory_url: str | None = Field(default=None, alias="ArtifactoryURL")
    build_result: str | None = Field(default=None, alias="BuildResult")
    build_comment: str | None = Field(default=None, alias="BuildComment")
    kick_off_comment: str | None = Field(default=None, alias="KickOffComment")
    user_info: str | None = Field(default=None, alias="UserInfo")
    whitelisting_status: int | None = Field(default=None, alias="WhitelistingStatus")
    whitelisting_promotion_state: int | None = Field(
        default=None,
        alias="WhitelistingPromotionState",
    )
    retain_permanently: int | None = Field(default=None, alias="RetainPermanently")
    s3_copied: int | None = Field(default=None, alias="S3Copied")
    s3_promotion_state: int | None = Field(default=None, alias="S3PromotionState")
    open_project_defects: int | None = Field(default=None, alias="OpenProjectDefects")


class BuildRecordList(_RadarModel):
    """Envelope returned by ``radar_list_build_records``."""

    records: list[BuildRecordListItem]


# --------------------------------------------------------------------------- #
# Build artifacts envelope (composite, derived from BuildRecordDto)
# --------------------------------------------------------------------------- #


class BuildArtifacts(_RadarModel):
    """Envelope returned by ``radar_get_build_artifacts``.

    Both fields default to None. Artifactory info is built from the flat
    ``ArtifactoryURL`` / ``ArtifactoryBuildURL`` / ``ArtifactoryServer`` /
    ``ArtifactsRoot`` fields on the BuildRecord. Fileshare is the nested
    ``BuildArtifactFileshare`` sub-object when present.
    """

    build_record_id: int
    artifactory: BuildArtifactArtifactory | None = None
    fileshare: BuildArtifactFileshare | None = None


# --------------------------------------------------------------------------- #
# Tool inputs
# --------------------------------------------------------------------------- #


class GetBuildRecordInput(BaseModel):
    """Args for ``radar_get_build_record``.

    Exactly one of ``build_record_id`` or the full
    (component_name, component_version, build_number [+ package_number,type])
    tuple must be supplied.
    """

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int | None = None
    component_name: str | None = None
    component_version: str | None = None
    build_number: int | None = None
    package_number: int | None = None
    type_: str | None = None


class ListBuildRecordsInput(BaseModel):
    """Args for ``radar_list_build_records``.

    Wraps GET /api/Build/BuildRecords. ``component_name`` is REQUIRED by the
    underlying endpoint (``[Required] string componentName`` in
    ``BuildController.BuildRecords``); the convenience filters map through.
    """

    model_config = ConfigDict(populate_by_name=True)

    product_id: int | None = None
    job_id: int | None = None
    component_name: str | None = None
    component_version: str | None = None
    since: str | None = Field(
        default=None,
        description="ISO 8601 timestamp; if set, the call routes to /Build/GetLatestPromotedBuilds.",
    )
    status: str | None = Field(
        default=None,
        description="BuildMilestone name to filter by (e.g. 'BUILD PASSED').",
    )
    limit: int = Field(default=50, ge=1, le=1000)


class GetBuildStepsInput(BaseModel):
    """Args for ``radar_get_build_steps``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int


class GetBuildArtifactsInput(BaseModel):
    """Args for ``radar_get_build_artifacts``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int


class GetLatestBuildForJobInput(BaseModel):
    """Args for ``radar_get_latest_build_for_job``."""

    model_config = ConfigDict(populate_by_name=True)

    build_system_job_id: int


class ExtractBuildRecordIdInput(BaseModel):
    """Args for ``radar_extract_build_record_id_from_console``."""

    model_config = ConfigDict(populate_by_name=True)

    console_text: str = Field(
        ...,
        description="Jenkins console log text to scan for the printed BuildRecordId.",
    )


class ExtractBuildRecordIdResult(BaseModel):
    """Result for ``radar_extract_build_record_id_from_console``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int | None = Field(
        default=None,
        description="The first BuildRecordId matched in the console text, or None if none found.",
    )
    matched_pattern: str | None = Field(
        default=None,
        description="Which regex pattern produced the match (for diagnostics).",
    )


class LatestBuildForJobResult(BaseModel):
    """Result for ``radar_get_latest_build_for_job``.

    ``record`` is None when the job has no builds yet.
    """

    model_config = ConfigDict(populate_by_name=True)

    build_system_job_id: int
    record: BuildRecordListItem | None = None
