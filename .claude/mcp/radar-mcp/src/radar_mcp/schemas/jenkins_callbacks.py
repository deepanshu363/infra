"""Schemas for Jenkins-simulation tools.

These tools simulate the calls that a Jenkins build (via pipeline-common's
``radar.groovy``) would normally make to Radar, plus the
``WebhookJobTrigger`` entry point used by GitHub / Artifactory webhooks.

Every model uses ``populate_by_name=True`` so callers can pass either the
Python snake_case name or the Radar PascalCase alias.
"""

from __future__ import annotations

from typing import Any, Literal

from pydantic import BaseModel, ConfigDict, Field

# --------------------------------------------------------------------------- #
# Build/Create -- back-fill BuildRecord with caller-supplied numbers.
# --------------------------------------------------------------------------- #


class ArtifactoryArtifactBlock(BaseModel):
    """Optional BuildArtifactArtifactory block on CreateBuildRecordModel."""

    model_config = ConfigDict(populate_by_name=True)

    artifactory_build_url: str = Field(alias="ArtifactoryBuildURL")
    artifactory_server: str = Field(alias="ArtifactoryServer")
    artifactory_url: str = Field(alias="ArtifactoryURL")
    artifacts_root: str = Field(alias="ArtifactsRoot")


class FileshareArtifactBlock(BaseModel):
    """Optional BuildArtifactFileshare block on CreateBuildRecordModel."""

    model_config = ConfigDict(populate_by_name=True)

    server: str = Field(alias="Server")
    relative_path: str = Field(alias="RelativePath")


class CreateBuildRecordInput(BaseModel):
    """Input for ``radar_create_build_record`` (POST /Build/Create)."""

    model_config = ConfigDict(populate_by_name=True)

    product_name: str = Field(alias="ProductName")
    component_name: str = Field(alias="ComponentName")
    component_version: str = Field(alias="ComponentVersion")
    build_number: int = Field(alias="BuildNumber")
    build_milestone: str = Field(alias="BuildMilestone")
    build_url: str = Field(alias="BuildUrl")
    build_result: str = Field(alias="BuildResult")
    build_system_name: str = Field(alias="BuildSystemName")
    build_system_version: str = Field(alias="BuildSystemVersion")
    original_identifier: str = Field(alias="OriginalIdentifier")
    package_number: int | None = Field(default=None, alias="PackageNumber")
    branch: str | None = Field(default=None, alias="Branch")
    build_milestone_history: list[str] | None = Field(
        default=None, alias="BuildMilestoneHistory",
    )
    type: str | None = Field(default=None, alias="Type")
    build_system_job_name: str | None = Field(
        default=None, alias="BuildSystemJobName",
    )
    bom_locked: bool | None = Field(default=None, alias="BOMLocked")
    build_artifact_artifactory: ArtifactoryArtifactBlock | None = Field(
        default=None, alias="BuildArtifactArtifactory",
    )
    build_artifact_fileshare: FileshareArtifactBlock | None = Field(
        default=None, alias="BuildArtifactFileshare",
    )
    confirm_prod_write: bool = False


class BuildNumberDto(BaseModel):
    """Response from /Build/Create -- BuildNumberDto<int>."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(alias="BuildRecordID")
    build_number: int = Field(alias="BuildNumber")
    package_number: int | None = Field(default=None, alias="PackageNumber")


# --------------------------------------------------------------------------- #
# Build/UpdateStatus -- the canonical BuildResult update.
# Radar exposes this as POST /Build/BuildResult (BuildResultModel).
# --------------------------------------------------------------------------- #


class UpdateBuildStatusInput(BaseModel):
    """Input for ``radar_update_build_status`` (POST /Build/BuildResult)."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(alias="BuildRecordID")
    build_result: str = Field(alias="BuildResult")
    build_comment: str | None = Field(default=None, alias="BuildComment")
    confirm_prod_write: bool = False


class UpdateBuildStatusResult(BaseModel):
    """Response envelope for ``radar_update_build_status`` (Radar returns 204)."""

    ok: bool = True
    build_record_id: int


# --------------------------------------------------------------------------- #
# Build/AddStep -- one named build stage / step.
# Radar exposes this as POST /Build/BuildStep (BuildStepModel).
# --------------------------------------------------------------------------- #


class AddBuildStepInput(BaseModel):
    """Input for ``radar_add_build_step`` (POST /Build/BuildStep)."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(alias="BuildRecordID")
    step_name: str = Field(alias="StepName")
    step_result: str = Field(alias="StepResult")
    confirm_prod_write: bool = False


class AddBuildStepResult(BaseModel):
    """Response envelope for ``radar_add_build_step`` (Radar returns 204)."""

    ok: bool = True
    build_record_id: int
    step_name: str


# --------------------------------------------------------------------------- #
# BOM dependency endpoints -- single tool with a discriminator ``type``.
# Supported targets: CodeExport, OrbitDependency, EcmDependency,
# ArtifactoryDependency, SymbolTransaction.
# --------------------------------------------------------------------------- #


BomDependencyType = Literal[
    "CodeExport",
    "OrbitDependency",
    "EcmDependency",
    "ArtifactoryDependency",
    "SymbolTransaction",
]


# Map discriminator -> (Radar path suffix, set of required body keys).
# The path is appended to ``/api/Bom/``.
BOM_DEPENDENCY_PATHS: dict[str, str] = {
    "CodeExport": "/api/Bom/CodeExport",
    "OrbitDependency": "/api/Bom/OrbitDependency",
    "EcmDependency": "/api/Bom/EcmDependency",
    "ArtifactoryDependency": "/api/Bom/ArtifactoryDependency",
    "SymbolTransaction": "/api/Bom/SymbolTransaction",
}


BOM_DEPENDENCY_REQUIRED_KEYS: dict[str, frozenset[str]] = {
    "CodeExport": frozenset(
        {"BuildRecordId", "BomType", "ScmType", "ScmCommit", "ScmUrl"},
    ),
    "OrbitDependency": frozenset(
        {"BuildRecordId", "BomType", "DependencyBuildRecordId"},
    ),
    "EcmDependency": frozenset(
        {
            "BuildRecordId",
            "BomType",
            "EcmMasterId",
            "EcmProjectName",
            "EcmBuildNumber",
        },
    ),
    "ArtifactoryDependency": frozenset(
        {"BuildRecordId", "ArtifactoryInstanceName", "Root", "Files"},
    ),
    "SymbolTransaction": frozenset({"BuildRecordId", "TransactionId"}),
}


class PostBomDependencyInput(BaseModel):
    """Input for ``radar_post_bom_dependency``.

    A single tool that routes to one of the five BOM dependency endpoints
    selected by ``type``. The full body is passed through verbatim under
    ``payload`` to keep the schema simple while still letting Radar's
    request models do their own validation.
    """

    model_config = ConfigDict(populate_by_name=True)

    type: BomDependencyType
    payload: dict[str, Any] = Field(
        description=(
            "Full request body for the chosen endpoint. Keys must match "
            "the Radar request model exactly (PascalCase)."
        ),
    )
    confirm_prod_write: bool = False


class PostBomDependencyResult(BaseModel):
    """Response envelope for ``radar_post_bom_dependency``.

    Most BOM endpoints return 204; CodeExport returns a SourceCodeDto. We
    surface whatever Radar returned under ``response`` plus the type used.
    """

    type: BomDependencyType
    path: str
    response: Any = None


# --------------------------------------------------------------------------- #
# WebhookJobTrigger -- the canonical "trigger this job" call.
# --------------------------------------------------------------------------- #


class WebhookTriggerJobInput(BaseModel):
    """Input for ``radar_webhook_trigger_job``.

    Posts to ``/api/BuildSystemJob/WebhookJobTrigger`` with a JSON body that
    must contain ``jobId`` (and usually ``branch``). The endpoint is
    ``[AllowEveryone]`` on the Radar side, but this MCP still write-guards
    it because triggering builds is a real-world write.
    """

    model_config = ConfigDict(populate_by_name=True)

    job_id: int = Field(alias="jobId")
    branch: str | None = None
    parameters: dict[str, Any] | None = Field(
        default=None,
        description=(
            "Extra parameters merged into the body alongside jobId and "
            "branch. The Radar endpoint accepts arbitrary keys."
        ),
    )
    confirm_prod_write: bool = False


class WebhookTriggerJobResult(BaseModel):
    """Response from /BuildSystemJob/WebhookJobTrigger -- TriggerBuildDto."""

    model_config = ConfigDict(populate_by_name=True)

    job_url: str = Field(alias="JobUrl")
    orbit_guid: str = Field(alias="orbitGUID")
