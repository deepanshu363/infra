"""BOM (Bill of Materials) MCP tools.

All read-only. The BOM domain has plenty of mutating endpoints
(``/api/Bom/Bom`` POST, ``/api/Bom/CodeExport`` POST, ``/api/Bom/LockBom``
POST etc.) but those are driven by the build pipeline
(``pipeline-common``, ``orbit-pypeline``) and are NOT exposed here --
this MCP serves QA/operator read scenarios.

Endpoint choice rationale:

* ``radar_get_bom`` / ``radar_list_bom_dependencies`` / ``radar_get_bom_summary``
  back onto ``GET /api/Bom/BuildDependencyTable`` -- the UI-aligned
  dependency aggregate consumed by radar-client's build-dependencies
  tab. The other server-side aggregate (``GET /api/Bom/Bom``, BomDto)
  is a pipeline-side view that no UI page renders and that omits
  ``UpstreamOrbitDependencies`` and ``GitCheckouts``.
* ``radar_get_dependency_graph`` backs onto
  ``GET /api/Bom/BuildDependencyGraph`` -- same endpoint the UI
  uses for the graph view.
* ``radar_get_external_bom`` backs onto ``GET /api/Bom/ExternalBom``,
  the flat external-audit view. No UI consumer; schema is validated
  against the backend C# DTO only.

Five tools:

* ``radar_get_bom``               - assembled dependency aggregate for one build
* ``radar_list_bom_dependencies`` - filtered list per dependency class
* ``radar_get_dependency_graph``  - depth-bounded upstream graph (Orbit + ECM)
* ``radar_get_external_bom``      - external-audit flat BOM view
* ``radar_get_bom_summary``       - composite: counts by class (lock unknown)
"""

from __future__ import annotations

from typing import TYPE_CHECKING, Any

from radar_mcp.errors import RadarNotFoundError
from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.bom import (
    AllBuildDependenciesDto,
    BomDependenciesList,
    BomDependencyCounts,
    BomSummary,
    DependencyGraph,
    DependencyType,
    ExternalBomDto,
    GetBomInput,
    GetBomSummaryInput,
    GetDependencyGraphInput,
    GetExternalBomInput,
    ListBomDependenciesInput,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


# --------------------------------------------------------------------------- #
# Internal helpers.
# --------------------------------------------------------------------------- #
async def _fetch_dependencies(
    client: RadarClient, build_record_id: int,
) -> AllBuildDependenciesDto | None:
    """GET /Bom/BuildDependencyTable.

    Returns ``None`` if Radar responds 404 (build has no BOM yet).

    Wire path / params match the radar-client epic exactly
    (``Bom/BuildDependencyTable?BuildRecordId=N`` -- ASP.NET routing
    is case-insensitive so the MCP's lowercase param name also works,
    but we use the PascalCase that the UI uses for parity).
    """
    try:
        raw = await client.get(
            "/api/Bom/BuildDependencyTable",
            params={"BuildRecordId": build_record_id},
        )
    except RadarNotFoundError:
        return None
    if raw is None:
        return None
    return AllBuildDependenciesDto.model_validate(raw)


# --------------------------------------------------------------------------- #
# radar_get_bom
# --------------------------------------------------------------------------- #
async def radar_get_bom(
    client: RadarClient,
    args: GetBomInput,
) -> AllBuildDependenciesDto | None:
    """Fetch the assembled dependency aggregate for a build.

    Returns the full ``AllBuildDependenciesDto`` consumed by the
    radar-client build page: ArtifactoryDependencies, EcmDependencies,
    OrbitDependencies (downstream), UpstreamOrbitDependencies,
    GitCheckouts.

    Args:
        args: ``GetBomInput`` with ``build_record_id``.

    Returns:
        ``AllBuildDependenciesDto`` if the build has dependencies
        recorded, ``None`` if Radar replies 404 (no BOM yet).

    Errors:
        - RadarAuthError: auth failure talking to Radar.
        - RadarServerError: 5xx from Radar.
    """
    return await _fetch_dependencies(client, args.build_record_id)


# --------------------------------------------------------------------------- #
# radar_list_bom_dependencies
# --------------------------------------------------------------------------- #
async def radar_list_bom_dependencies(
    client: RadarClient,
    args: ListBomDependenciesInput,
) -> BomDependenciesList:
    """List one (or every) dependency class for a build.

    Backed by ``GET /api/Bom/BuildDependencyTable`` server-side -- the
    controller assembles every dependency class on the read; this tool
    filters down to what the caller asked for.

    Args:
        args: ``ListBomDependenciesInput`` with ``build_record_id`` and
            ``type`` in {all, orbit, upstream_orbit, ecm, artifactory,
            git}.

    Returns:
        ``BomDependenciesList`` -- empty lists when no BOM exists; the
        field matching the requested ``type`` (or all of them, if
        ``type='all'``) is populated.

    Errors:
        - RadarAuthError, RadarServerError: as for radar_get_bom.
    """
    deps = await _fetch_dependencies(client, args.build_record_id)
    out = BomDependenciesList(
        build_record_id=args.build_record_id,
        type=args.type,
    )
    if deps is None:
        return out

    t: DependencyType = args.type
    if t in ("all", "orbit"):
        out.orbit = list(deps.orbit_dependencies)
    if t in ("all", "upstream_orbit"):
        out.upstream_orbit = list(deps.upstream_orbit_dependencies)
    if t in ("all", "ecm"):
        out.ecm = list(deps.ecm_dependencies)
    if t in ("all", "artifactory"):
        out.artifactory = list(deps.artifactory_dependencies)
    if t in ("all", "git"):
        out.git = list(deps.git_checkouts)
    return out


# --------------------------------------------------------------------------- #
# radar_get_dependency_graph
# --------------------------------------------------------------------------- #
async def radar_get_dependency_graph(
    client: RadarClient,
    args: GetDependencyGraphInput,
) -> DependencyGraph:
    """Fetch the renderable upstream dependency graph for a build.

    Wraps ``GET /api/Bom/BuildDependencyGraph?buildRecordId=N&depth=K``.
    Includes both Orbit upstreams (positive ids) and ECM upstreams
    (negative ids = ECM master id * -1). Server caps depth at 10.

    Args:
        args: ``GetDependencyGraphInput`` with ``build_record_id`` and
            ``depth`` (1-10, default 1).

    Returns:
        ``DependencyGraph`` with nodes, edges, groups, tooltips, urls, legend.

    Errors:
        - RadarNotFoundError: BOM does not exist for the build.
        - RadarAuthError, RadarServerError.
    """
    raw = await client.get(
        "/api/Bom/BuildDependencyGraph",
        params={"buildRecordId": args.build_record_id, "depth": args.depth},
    )
    return DependencyGraph.model_validate(raw or {})


# --------------------------------------------------------------------------- #
# radar_get_external_bom
# --------------------------------------------------------------------------- #
async def radar_get_external_bom(
    client: RadarClient,
    args: GetExternalBomInput,
) -> ExternalBomDto:
    """Fetch the external-audit BOM view for a build.

    Wraps ``GET /api/Bom/ExternalBom?buildRecordId=N``. This view is the
    safe-to-share flattened representation: product long name, build
    number + milestone, build-script SHA, source-code SHAs, and a
    single combined Ecm + Orbit dependency list each with a Trellix-URL
    click-through.

    No radar-client epic consumes this endpoint; the schema is
    validated against the backend C# DTO only.

    Args:
        args: ``GetExternalBomInput`` with ``build_record_id``.

    Returns:
        ``ExternalBomDto``.

    Errors:
        - RadarNotFoundError: BOM does not exist for the build (Radar
          returns 404 when ``BomService.GetExternalBom`` finds no BOM
          row).
        - RadarAuthError, RadarServerError.
    """
    raw = await client.get(
        "/api/Bom/ExternalBom",
        params={"buildRecordId": args.build_record_id},
    )
    return ExternalBomDto.model_validate(raw or {})


# --------------------------------------------------------------------------- #
# radar_get_bom_summary
# --------------------------------------------------------------------------- #
async def radar_get_bom_summary(
    client: RadarClient,
    args: GetBomSummaryInput,
) -> BomSummary:
    """One-shot summary: dependency counts by class.

    Convenience composite over ``GET /api/Bom/BuildDependencyTable``.
    Cheaper than ``radar_get_bom`` for callers who only want headline
    numbers (e.g. a pre-lock health check or a release-validation
    dashboard tile).

    ``bom_locked`` is always ``None`` -- no read-only Radar endpoint
    exposes BOM lock state (it is only knowable by attempting a
    mutating call and catching ``400 BomIsLockedException``, which
    would be a destructive probe and is therefore intentionally not
    performed here).

    If the build has no BOM yet, every count is ``0`` and ``bom_locked``
    is ``None`` -- the tool does not raise.

    Args:
        args: ``GetBomSummaryInput`` with ``build_record_id``.

    Returns:
        ``BomSummary`` with ``build_record_id``, ``bom_locked`` (always
        ``None``), and ``counts`` (orbit / upstream_orbit / ecm /
        artifactory / git).

    Errors:
        - RadarAuthError, RadarServerError.
    """
    deps = await _fetch_dependencies(client, args.build_record_id)
    if deps is None:
        return BomSummary(
            build_record_id=args.build_record_id,
            bom_locked=None,
            counts=BomDependencyCounts(),
        )
    return BomSummary(
        build_record_id=args.build_record_id,
        bom_locked=None,
        counts=BomDependencyCounts(
            orbit=len(deps.orbit_dependencies),
            upstream_orbit=len(deps.upstream_orbit_dependencies),
            ecm=len(deps.ecm_dependencies),
            artifactory=len(deps.artifactory_dependencies),
            git=len(deps.git_checkouts),
        ),
    )


# --------------------------------------------------------------------------- #
# MCP registration.
# --------------------------------------------------------------------------- #
def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register every BOM tool against the MCP server.

    The MCP SDK is duck-typed here so this module can be imported in
    tests without instantiating an MCP server.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(name="radar_get_bom", description=radar_get_bom.__doc__ or "")
    async def _get_bom_tool(
        build_record_id: int,
    ) -> AllBuildDependenciesDto | None:
        return await radar_get_bom(client, GetBomInput(build_record_id=build_record_id))

    @decorator(
        name="radar_list_bom_dependencies",
        description=radar_list_bom_dependencies.__doc__ or "",
    )
    async def _list_bom_dependencies_tool(
        build_record_id: int,
        type: DependencyType = "all",  # noqa: A002 - matches schema field
    ) -> BomDependenciesList:
        return await radar_list_bom_dependencies(
            client,
            ListBomDependenciesInput(build_record_id=build_record_id, type=type),
        )

    @decorator(
        name="radar_get_dependency_graph",
        description=radar_get_dependency_graph.__doc__ or "",
    )
    async def _get_dependency_graph_tool(
        build_record_id: int,
        depth: int = 1,
    ) -> DependencyGraph:
        return await radar_get_dependency_graph(
            client,
            GetDependencyGraphInput(build_record_id=build_record_id, depth=depth),
        )

    @decorator(
        name="radar_get_external_bom",
        description=radar_get_external_bom.__doc__ or "",
    )
    async def _get_external_bom_tool(build_record_id: int) -> ExternalBomDto:
        return await radar_get_external_bom(
            client,
            GetExternalBomInput(build_record_id=build_record_id),
        )

    @decorator(
        name="radar_get_bom_summary",
        description=radar_get_bom_summary.__doc__ or "",
    )
    async def _get_bom_summary_tool(build_record_id: int) -> BomSummary:
        return await radar_get_bom_summary(
            client,
            GetBomSummaryInput(build_record_id=build_record_id),
        )
