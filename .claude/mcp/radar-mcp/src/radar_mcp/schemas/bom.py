"""Pydantic schemas for the BOM (Bill of Materials) domain.

These mirror the shapes that ``radar-client`` actually consumes from
``radar-backend``. Two endpoints back the BOM tools:

* ``GET /api/Bom/BuildDependencyTable?BuildRecordId=N`` -- the canonical
  UI dependency view (``AllBuildDependenciesDto``). This is what the
  build-page "Dependencies" tab is built from and is the source of truth
  for ``radar_get_bom``, ``radar_list_bom_dependencies`` and
  ``radar_get_bom_summary``. See
  ``src/redux/epics/build/fetchDependenciesEpic.ts`` (radar-client) and
  ``src/redux/slices/build/types.ts`` (the ``Dependencies`` TypeScript
  type) for ground truth.
* ``GET /api/Bom/ExternalBom?buildRecordId=N`` -- a flat external-audit
  view (``ExternalBomDto``). No radar-client epic consumes it; schema is
  validated against the C# backend DTO only.
* ``GET /api/Bom/BuildDependencyGraph?buildRecordId=N&depth=K`` -- the
  renderable graph (``DependencyGraph``). See ``fetchGraphEpic.ts``.

Backend C# uses ``PropertyNamingPolicy = null`` so JSON keys are the
C# property names verbatim (a mix of PascalCase, ``Id``/``Url`` short
forms, and lowercase for the graph payload). Aliases below copy those
keys literally.

``populate_by_name=True`` lets tests build models with snake_case kwargs
while ``model_validate`` still accepts the wire payloads. Unknown fields
are permitted (``extra='allow'``).
"""

from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field


class _RadarModel(BaseModel):
    """Base model: alias-aware, accept either form, allow extras."""

    model_config = ConfigDict(populate_by_name=True, extra="allow")


# --------------------------------------------------------------------------- #
# Child DTOs that appear inside AllBuildDependenciesDto.
#
# Field names + aliases are copied verbatim from the wire shapes in
# `src/redux/slices/build/types.ts` (Dependencies) and the matching
# `src/test/mocks/build.ts` mock objects in radar-client.
# --------------------------------------------------------------------------- #
class ArtifactoryDependencyDto(_RadarModel):
    """One Artifactory root that fed the build.

    Wire shape (from ``types.ts:ArtifactoryDependency`` + mock):
        {"Id": int, "Url": str, "Root": str, "Files": [str, ...],
         "Timestamp": str}
    """

    id: int | None = Field(default=None, alias="Id")
    url: str | None = Field(default=None, alias="Url")
    root: str | None = Field(default=None, alias="Root")
    files: list[str] = Field(default_factory=list, alias="Files")
    timestamp: str | None = Field(default=None, alias="Timestamp")


class EcmDependencyDto(_RadarModel):
    """ECM-system dependency row.

    Wire shape (from ``types.ts:EcmDependency`` + mock):
        {"EcmBuildNumber": int, "EcmMasterId": str (alphanumeric!),
         "EcmPackageNumber": int, "EcmProjectName": str,
         "EcmVersion": str, "Link": str, "TimeStamp": str}

    ``EcmMasterId`` is a string on the wire even when it parses as a
    number -- the mock uses ``"123"``. Typing it as ``str`` avoids
    pydantic validation failures on alphanumeric ids.
    """

    ecm_build_number: int | None = Field(default=None, alias="EcmBuildNumber")
    ecm_master_id: str | None = Field(default=None, alias="EcmMasterId")
    ecm_package_number: int | None = Field(default=None, alias="EcmPackageNumber")
    ecm_project_name: str | None = Field(default=None, alias="EcmProjectName")
    ecm_version: str | None = Field(default=None, alias="EcmVersion")
    link: str | None = Field(default=None, alias="Link")
    time_stamp: str | None = Field(default=None, alias="TimeStamp")


class OrbitDependencyDto(_RadarModel):
    """Edge to another Orbit build that this build depended on.

    Wire shape (from ``types.ts:OrbitDependency`` + mock):
        {"BuildMilestone": str, "BuildNumber": str,
         "ComponentLongName": str, "ComponentVersion": str,
         "DependencyBuildRecordId": int, "Link": str,
         "ProductLongName": str, "TimeStamp": str, "Type": str}

    Note: there is NO ``OrbitDependencyId`` or ``BuildRecordId`` on this
    wire shape -- the backend pivots on
    ``DependencyBuildRecordId`` for identity.
    """

    build_milestone: str | None = Field(default=None, alias="BuildMilestone")
    build_number: str | None = Field(default=None, alias="BuildNumber")
    component_long_name: str | None = Field(default=None, alias="ComponentLongName")
    component_version: str | None = Field(default=None, alias="ComponentVersion")
    dependency_build_record_id: int | None = Field(
        default=None, alias="DependencyBuildRecordId",
    )
    link: str | None = Field(default=None, alias="Link")
    product_long_name: str | None = Field(default=None, alias="ProductLongName")
    time_stamp: str | None = Field(default=None, alias="TimeStamp")
    # ``type`` shadows the builtin; alias keeps the wire key literal.
    type_: str | None = Field(default=None, alias="Type")


class QwietAiScanDto(_RadarModel):
    """A QwietAI scan associated with a Git checkout.

    Wire shape (from ``types.ts:QwietAiScan``):
        {"AppName": str, "Id": int, "Branch": str | None, "Url": str,
         "Location": str, "Timestamp": str, "SourceCode": null}

    Note: in ``GitCheckout.QwietAIScans`` the ``SourceCode`` field is
    always ``null`` on the wire (see mock + types).
    """

    app_name: str | None = Field(default=None, alias="AppName")
    id: int | None = Field(default=None, alias="Id")
    branch: str | None = Field(default=None, alias="Branch")
    url: str | None = Field(default=None, alias="Url")
    location: str | None = Field(default=None, alias="Location")
    timestamp: str | None = Field(default=None, alias="Timestamp")
    source_code: None = Field(default=None, alias="SourceCode")


class GitCheckoutDto(_RadarModel):
    """One Git checkout that fed the build.

    Wire shape (from ``types.ts:GitCheckout`` + mock):
        {"CodeExportId": int, "Branch": str | None,
         "GithubInstanceName": str, "Hash": str, "Path": str,
         "Url": str, "QwietAIScans": [QwietAiScan, ...]}
    """

    code_export_id: int | None = Field(default=None, alias="CodeExportId")
    branch: str | None = Field(default=None, alias="Branch")
    github_instance_name: str | None = Field(
        default=None, alias="GithubInstanceName",
    )
    hash: str | None = Field(default=None, alias="Hash")
    path: str | None = Field(default=None, alias="Path")
    url: str | None = Field(default=None, alias="Url")
    qwiet_ai_scans: list[QwietAiScanDto] = Field(
        default_factory=list, alias="QwietAIScans",
    )


# --------------------------------------------------------------------------- #
# Top-level UI dependency aggregate.
#
# This is what /Bom/BuildDependencyTable returns -- the shape that
# radar-client's build-dependencies tab is rendered from. The BomDto
# served by /Bom/Bom is a pipeline-side aggregate (CodeExports,
# SymbolTransactions, whitelist) the UI does NOT call; we deliberately
# pivot to the UI-validated endpoint here.
# --------------------------------------------------------------------------- #
class AllBuildDependenciesDto(_RadarModel):
    """Dependency-table response served from ``/Bom/BuildDependencyTable``.

    Wire shape (from ``types.ts:Dependencies`` + ``mock_all_dependencies``):
        {"ArtifactoryDependencies": [ArtifactoryDependency, ...],
         "EcmDependencies": [EcmDependency, ...],
         "OrbitDependencies": [OrbitDependency, ...],
         "UpstreamOrbitDependencies": [OrbitDependency, ...],
         "GitCheckouts": [GitCheckout, ...]}
    """

    artifactory_dependencies: list[ArtifactoryDependencyDto] = Field(
        default_factory=list, alias="ArtifactoryDependencies",
    )
    ecm_dependencies: list[EcmDependencyDto] = Field(
        default_factory=list, alias="EcmDependencies",
    )
    orbit_dependencies: list[OrbitDependencyDto] = Field(
        default_factory=list, alias="OrbitDependencies",
    )
    upstream_orbit_dependencies: list[OrbitDependencyDto] = Field(
        default_factory=list, alias="UpstreamOrbitDependencies",
    )
    git_checkouts: list[GitCheckoutDto] = Field(
        default_factory=list, alias="GitCheckouts",
    )


# Back-compat alias: callers that imported ``BomDto`` keep working and
# now receive the UI dependency aggregate (which is what they want).
BomDto = AllBuildDependenciesDto


# --------------------------------------------------------------------------- #
# DependencyGraph (BuildDependencyGraph endpoint).
#
# Wire keys for this endpoint are lowercase (see fetchGraphEpic + mock).
# --------------------------------------------------------------------------- #
class GraphNode(_RadarModel):
    """One node in the dependency graph."""

    id: int = Field(..., alias="id")
    name: str | None = Field(default=None, alias="name")
    group: str | None = Field(default=None, alias="group")
    color: str | None = Field(default=None, alias="color")


class GraphLegendEntry(_RadarModel):
    """One legend row.

    Wire shape (backend ``LegendEntry.cs`` + radar-client mock):
        {"group": str, "color": str}

    There is NO ``name`` field. The legend's user-visible label is
    ``group``; ``color`` is the matching swatch.
    """

    group: str | None = Field(default=None, alias="group")
    color: str | None = Field(default=None, alias="color")


class DependencyGraph(_RadarModel):
    """Renderable dependency graph for a build.

    Wire shape (backend ``DependencyGraph.cs`` -- the C# DTO is the
    source of truth; the TypeScript declaration in ``types.ts`` types
    ``tooltips``/``urls`` as ``string[]`` but the C# serializes
    ``Dictionary<int,string>`` as ``{"1": "text"}`` objects).
    """

    depth: int | None = Field(default=None, alias="depth")
    nodes: list[GraphNode] = Field(default_factory=list, alias="nodes")
    edges: list[list[int]] = Field(default_factory=list, alias="edges")
    groups: list[str] = Field(default_factory=list, alias="groups")
    tooltips: dict[str, str] = Field(default_factory=dict, alias="tooltips")
    urls: dict[str, str] = Field(default_factory=dict, alias="urls")
    legend: list[GraphLegendEntry] = Field(default_factory=list, alias="legend")


# --------------------------------------------------------------------------- #
# ExternalBomDto.
#
# Schema validated against C# backend (ExternalBomDto.cs +
# ExternalBomDependencyDto.cs) since no radar-client epic consumes
# /Bom/ExternalBom.
# --------------------------------------------------------------------------- #
class ExternalBomDependencyDto(_RadarModel):
    """Per-dep external row with click-through Trellix URL."""

    id: int | None = Field(default=None, alias="Id")
    source: str | None = Field(default=None, alias="Source")
    name: str | None = Field(default=None, alias="Name")
    version: str | None = Field(default=None, alias="Version")
    build_number: str | None = Field(default=None, alias="BuildNumber")
    build_milestone: str | None = Field(default=None, alias="BuildMilestone")
    link: str | None = Field(default=None, alias="Link")
    dependency_build_record_id: int | None = Field(
        default=None, alias="DependencyBuildRecordId",
    )


class ExternalBomDto(_RadarModel):
    """External-audit flat BOM (less detail; safe for sharing)."""

    name: str | None = Field(default=None, alias="Name")
    build_record_id: int | None = Field(default=None, alias="BuildRecordID")
    build_number: str | None = Field(default=None, alias="BuildNumber")
    build_milestone: str | None = Field(default=None, alias="BuildMilestone")
    build_system: str | None = Field(default=None, alias="BuildSystem")
    build_date: str | None = Field(default=None, alias="BuildDate")
    build_script_scm_sha: str | None = Field(
        default=None, alias="BuildScriptScmSHA",
    )
    source_code_scm_sha: list[str] = Field(
        default_factory=list, alias="SourceCodeScmSHA",
    )
    dependencies: list[ExternalBomDependencyDto] = Field(
        default_factory=list, alias="Dependencies",
    )


# --------------------------------------------------------------------------- #
# Tool inputs.
#
# ``DependencyType`` mirrors the UI partitioning of
# AllBuildDependenciesDto:
#   - artifactory -> ArtifactoryDependencies
#   - ecm         -> EcmDependencies
#   - orbit       -> OrbitDependencies (downstream)
#   - upstream_orbit -> UpstreamOrbitDependencies
#   - git         -> GitCheckouts (replaces the pre-existing ``code`` /
#                    ``symbol`` types which were never UI-aligned -- the
#                    UI sees git checkouts, not CodeExports / symbols)
#   - all         -> every list populated
# --------------------------------------------------------------------------- #
DependencyType = Literal[
    "all", "orbit", "upstream_orbit", "ecm", "artifactory", "git",
]


class GetBomInput(BaseModel):
    """Input for ``radar_get_bom``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(..., description="Radar BuildRecord id.")


class ListBomDependenciesInput(BaseModel):
    """Input for ``radar_list_bom_dependencies``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(..., description="Radar BuildRecord id.")
    type: DependencyType = Field(
        default="all",
        description=(
            "Which dependency class to return: 'all' (every class), "
            "'orbit' (downstream Orbit builds), 'upstream_orbit' "
            "(upstream Orbit builds), 'ecm', 'artifactory', or 'git' "
            "(GitCheckouts)."
        ),
    )


class GetDependencyGraphInput(BaseModel):
    """Input for ``radar_get_dependency_graph``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(..., description="Radar BuildRecord id.")
    depth: int = Field(
        default=1,
        ge=1,
        le=10,
        description=(
            "How many upstream levels to walk. Radar caps this at 10 server-side."
        ),
    )


class GetExternalBomInput(BaseModel):
    """Input for ``radar_get_external_bom``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(..., description="Radar BuildRecord id.")


class GetBomSummaryInput(BaseModel):
    """Input for ``radar_get_bom_summary``."""

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int = Field(..., description="Radar BuildRecord id.")


# --------------------------------------------------------------------------- #
# Tool outputs that are *not* a straight passthrough.
# --------------------------------------------------------------------------- #
class BomDependencyCounts(BaseModel):
    """Dependency counts by class for the summary tool.

    Mirrors the UI partition of ``AllBuildDependenciesDto``.
    """

    model_config = ConfigDict(populate_by_name=True)

    orbit: int = 0
    upstream_orbit: int = 0
    ecm: int = 0
    artifactory: int = 0
    git: int = 0


class BomSummary(BaseModel):
    """Result of ``radar_get_bom_summary``.

    ``bom_locked`` is ``None`` because no read-only Radar endpoint
    exposes BOM lock state -- it is only knowable by attempting a
    mutating call and observing a ``400 BomIsLockedException``. The
    field is kept on the response (typed ``bool | None``) so future
    callers can rely on its presence; today it is always ``None``.
    """

    model_config = ConfigDict(populate_by_name=True)

    build_record_id: int
    bom_locked: bool | None = None
    counts: BomDependencyCounts


class BomDependenciesList(BaseModel):
    """Result of ``radar_list_bom_dependencies``.

    Exactly one of the lists is populated per call (other than
    ``type='all'``, which populates every list). The ``type`` field
    echoes the request.
    """

    model_config = ConfigDict(populate_by_name=True, extra="allow")

    build_record_id: int
    type: DependencyType
    orbit: list[OrbitDependencyDto] = Field(default_factory=list)
    upstream_orbit: list[OrbitDependencyDto] = Field(default_factory=list)
    ecm: list[EcmDependencyDto] = Field(default_factory=list)
    artifactory: list[ArtifactoryDependencyDto] = Field(default_factory=list)
    git: list[GitCheckoutDto] = Field(default_factory=list)


__all__ = [
    "AllBuildDependenciesDto",
    "ArtifactoryDependencyDto",
    "BomDependenciesList",
    "BomDependencyCounts",
    "BomDto",
    "BomSummary",
    "DependencyGraph",
    "DependencyType",
    "EcmDependencyDto",
    "ExternalBomDependencyDto",
    "ExternalBomDto",
    "GetBomInput",
    "GetBomSummaryInput",
    "GetDependencyGraphInput",
    "GetExternalBomInput",
    "GitCheckoutDto",
    "GraphLegendEntry",
    "GraphNode",
    "ListBomDependenciesInput",
    "OrbitDependencyDto",
    "QwietAiScanDto",
]
