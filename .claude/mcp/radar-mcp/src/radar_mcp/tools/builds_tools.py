"""BuildRecord read-side tools.

Six read-only tools that cover the BuildRecord read surface:

* ``radar_get_build_record`` - GET /Build/BuildRecord (by id, or by
  component+version+buildNumber tuple).
* ``radar_list_build_records`` - GET /Build/BuildRecords (or
  /Build/GetLatestPromotedBuilds when ``since`` is supplied). NB the radar-client
  UI does NOT use these endpoints (it uses POST /build/GetBuildsForComponent
  which returns a different paged envelope). Both endpoints exist server-side
  (see ``BuildController.cs`` lines 535 / 577) but the response shape is
  validated against the backend DTO only.
* ``radar_get_build_steps`` - extract BuildSteps from the full record.
* ``radar_get_build_artifacts`` - extract Artifactory/Fileshare info from
  the full record.
* ``radar_get_latest_build_for_job`` - resolve a BuildSystemJob id to its
  (component, version) and return the most recent BuildRecord. The first hop
  uses GET /BuildSystemJob/GetBuildSystemJobByJobId, whose parameter is
  ``id`` (not ``jobId``) per ``BuildSystemJobController.cs`` line 485.
* ``radar_extract_build_record_id_from_console`` - pure utility regex.

None of these tools mutate, so none invoke ``write_guard``; reads are audited
at INFO via ``RadarClient.request``.
"""

from __future__ import annotations

import re
from typing import TYPE_CHECKING, Any

from radar_mcp.errors import RadarNotFoundError, RadarValidationError
from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.builds import (
    BuildArtifactArtifactory,
    BuildArtifactFileshare,
    BuildArtifacts,
    BuildRecordDto,
    BuildRecordList,
    BuildRecordListItem,
    BuildStep,
    BuildStepList,
    ExtractBuildRecordIdInput,
    ExtractBuildRecordIdResult,
    GetBuildArtifactsInput,
    GetBuildRecordInput,
    GetBuildStepsInput,
    GetLatestBuildForJobInput,
    LatestBuildForJobResult,
    ListBuildRecordsInput,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


# --------------------------------------------------------------------------- #
# Console-log parser regex set
# --------------------------------------------------------------------------- #
#
# pipeline-common's vars/radar.groovy reads the response.BuildRecordID directly
# from the Radar HTTP response - it does not always print a canonical
# "BuildRecordId=NNN" line. However, several downstream steps in pipeline-common
# and ProTeTo write the id to console either as JSON field, as the
# build_record_id.txt content, or via log lines such as "BuildRecordID: 12345".
# We accept the union of these shapes and return the first match.

_CONSOLE_PATTERNS: tuple[tuple[str, re.Pattern[str]], ...] = (
    (
        "BuildRecordID-equals",
        re.compile(r"BuildRecord(?:ID|Id)\s*[:=]\s*(\d+)", re.IGNORECASE),
    ),
    (
        "BuildRecordID-json",
        re.compile(r'"BuildRecord(?:ID|Id)"\s*:\s*(\d+)', re.IGNORECASE),
    ),
    (
        "build_record_id-snake",
        re.compile(r"build[_-]?record[_-]?id\s*[:=]\s*(\d+)", re.IGNORECASE),
    ),
)


# --------------------------------------------------------------------------- #
# Helpers
# --------------------------------------------------------------------------- #


def _extract_steps_from_record(raw: dict[str, Any]) -> list[BuildStep]:
    """Pull BuildSteps out of the BuildRecordDto JSON. Accepts both shapes."""
    steps_raw = raw.get("BuildSteps") or raw.get("buildSteps") or []
    if not isinstance(steps_raw, list):
        return []
    return [BuildStep.model_validate(row) for row in steps_raw]


def _extract_artifactory(raw: dict[str, Any]) -> BuildArtifactArtifactory | None:
    """Pull a BuildArtifactArtifactory from the BuildRecordDto JSON.

    ``BuildRecordDto`` flattens the Artifactory fields onto the top of the
    record as ``ArtifactoryURL`` / ``ArtifactoryBuildURL`` / ``ArtifactoryServer``
    / ``ArtifactoryServerCredentialId`` / ``ArtifactsRoot`` (note ALLCAPS
    ``URL``). Some older payloads may use the mixed-case ``ArtifactoryUrl``
    variant; we accept both as a guard against backend version drift, and also
    pick up a nested ``BuildArtifactArtifactory`` object if one is ever sent.
    """
    nested = raw.get("BuildArtifactArtifactory")
    if isinstance(nested, dict):
        return BuildArtifactArtifactory.model_validate(nested)
    if raw.get("ArtifactoryURL") or raw.get("ArtifactoryUrl"):
        return BuildArtifactArtifactory.model_validate(raw)
    return None


def _extract_fileshare(raw: dict[str, Any]) -> BuildArtifactFileshare | None:
    """Pull a BuildArtifactFileshare from the BuildRecordDto JSON.

    The backend ``BuildRecordDto.BuildArtifactFileshare`` is a nested object
    of shape ``{FullPath, Server, RelativePath}`` (per
    ``BuildArtifactFileshareDto.cs``). The radar-client UI's TypeScript type
    only models ``FullPath`` but the wire object has all three fields - we
    keep them all.
    """
    nested = raw.get("BuildArtifactFileshare")
    if isinstance(nested, dict):
        return BuildArtifactFileshare.model_validate(nested)
    return None


# --------------------------------------------------------------------------- #
# Tool implementations
# --------------------------------------------------------------------------- #


async def radar_get_build_record(
    client: RadarClient,
    args: GetBuildRecordInput,
) -> BuildRecordDto:
    """Fetch one BuildRecord by id, or by component+version+buildNumber.

    Wraps GET /api/Build/BuildRecord. Either supply ``build_record_id``, OR
    the (component_name, component_version, build_number) tuple (optionally
    plus ``package_number`` and ``type_``). Returns the flat composite that
    Radar joins together from BuildRecord + Component + ComponentConfig +
    Product + BuildMilestone + Artifactory + WhitelistingStatus.

    Args:
        build_record_id: numeric BuildRecord.Id (preferred - this is the only
            form the radar-client UI uses).
        component_name, component_version, build_number: alternative lookup
            (server-side only; not exercised by the UI).
        package_number: optional sub-build number for Package-type builds.
        type_: 'Default', 'Build', 'Package', or 'BuildAndPackage'.

    Returns:
        BuildRecordDto with the full flat record. Field aliases mirror the
        backend ``BuildRecordDto`` C# class - notably ALLCAPS URL/ID suffixes
        (``BuildURL``, ``ArtifactoryURL``, ``BuildRecordID``, ``ProductID``,
        ``ComponentID``, ``AVScanStatus``, ``GUID``).

    Errors:
        - RadarValidationError: neither lookup form supplied (or both).
        - RadarNotFoundError: no matching build.
        - RadarAuthError, RadarServerError.
    """
    if args.build_record_id is not None and (
        args.component_name or args.component_version or args.build_number
    ):
        raise RadarValidationError(
            "radar_get_build_record accepts either build_record_id or the "
            "(component_name, component_version, build_number) tuple, not both.",
        )
    if args.build_record_id is None and not (
        args.component_name and args.component_version and args.build_number
    ):
        raise RadarValidationError(
            "radar_get_build_record requires build_record_id OR the trio "
            "(component_name, component_version, build_number).",
        )

    params: dict[str, Any] = {}
    if args.build_record_id is not None:
        # radar-client uses PascalCase 'BuildRecordId=N' (see
        # src/redux/epics/build/fetchRecordEpic.ts:10). ASP.NET model binding
        # is case-insensitive but we mirror the client convention to match
        # what shows up in network logs.
        params["BuildRecordId"] = args.build_record_id
    else:
        params["componentName"] = args.component_name
        params["componentVersion"] = args.component_version
        params["buildNumber"] = args.build_number
        if args.package_number is not None:
            params["packageNumber"] = args.package_number
        if args.type_ is not None:
            params["type"] = args.type_

    raw = await client.get("/api/Build/BuildRecord", params=params)
    if not isinstance(raw, dict):
        raise RadarNotFoundError(
            resource="BuildRecord",
            identifier=args.build_record_id or params,
        )
    return BuildRecordDto.model_validate(raw)


async def radar_list_build_records(
    client: RadarClient,
    args: ListBuildRecordsInput,
) -> BuildRecordList:
    """Search/filter BuildRecords.

    When ``since`` is supplied this routes to GET
    /api/Build/GetLatestPromotedBuilds (which takes a ``minutes`` window).
    Otherwise it calls GET /api/Build/BuildRecords; ``component_name`` is
    required by that endpoint so callers without it will get a Radar 400.

    Neither endpoint is exercised by the radar-client UI (the UI uses POST
    /build/GetBuildsForComponent[Version] which returns ``{Builds, Columns,
    Count}``). Both endpoints DO exist in the backend
    (``BuildController.BuildRecords`` line 535 returns
    ``IEnumerable<BuildRecordWithComponentAndMilestoneDto>``;
    ``GetLatestPromotedBuilds`` line 577 returns the same shape).

    Args:
        product_id: optional filter (not honored by all underlying endpoints).
        job_id: optional BuildSystemJob id (not honored by the BuildRecords
            endpoint - included for caller convenience and forward-compat).
        component_name: required by GET /Build/BuildRecords; one of the few
            mandatory filters on the read side.
        component_version: optional version narrowing.
        since: ISO 8601 timestamp. When present the call routes to
            /Build/GetLatestPromotedBuilds with the elapsed minutes.
        status: BuildMilestone name to filter by (e.g. 'BUILD PASSED').
        limit: max rows (1..1000, default 50).

    Returns:
        BuildRecordList wrapping a list of BuildRecordListItem (the
        ``BuildRecordWithComponentAndMilestoneDto`` shape).

    Errors:
        - RadarValidationError: bad filter combination (e.g. since cannot be
          parsed as ISO).
        - RadarAuthError, RadarServerError.
    """
    if args.since is not None:
        # Translate the ISO timestamp to "minutes since now" for the
        # GetLatestPromotedBuilds endpoint. We accept ISO-8601 with or without
        # the trailing Z.
        try:
            from datetime import datetime, timezone

            iso = args.since.rstrip("Z")
            when = datetime.fromisoformat(iso).replace(tzinfo=timezone.utc)
            minutes = max(
                1,
                int((datetime.now(tz=timezone.utc) - when).total_seconds() // 60),
            )
        except ValueError as exc:
            raise RadarValidationError(
                f"radar_list_build_records: cannot parse since={args.since!r} as ISO 8601.",
            ) from exc
        params: dict[str, Any] = {"minutes": minutes}
        raw = await client.get("/api/Build/GetLatestPromotedBuilds", params=params)
    else:
        params = {"limit": args.limit}
        if args.component_name is not None:
            params["componentName"] = args.component_name
        if args.component_version is not None:
            params["componentVersion"] = args.component_version
        if args.status is not None:
            # The BuildRecords endpoint filters by milestone NAME via a join;
            # callers pass the name and we translate to the BuildMilestone
            # param. (The endpoint also accepts milestoneId, but resolving
            # the id is a separate concern; we forward the name.)
            params["milestoneHistory"] = args.status
        raw = await client.get("/api/Build/BuildRecords", params=params)

    if not isinstance(raw, list):
        return BuildRecordList(records=[])
    records = [BuildRecordListItem.model_validate(row) for row in raw[: args.limit]]
    return BuildRecordList(records=records)


async def radar_get_build_steps(
    client: RadarClient,
    args: GetBuildStepsInput,
) -> BuildStepList:
    """Ordered BuildSteps + their results for a buildRecordId.

    Radar does not expose a dedicated GET steps-by-build endpoint; the steps
    are embedded in the full BuildRecord payload (BuildRecordDto.BuildSteps).
    This tool fetches the record and pulls them out.

    Args:
        build_record_id: numeric BuildRecord.Id.

    Returns:
        BuildStepList wrapping build_record_id and the steps array.

    Errors:
        - RadarNotFoundError: no build with that id.
        - RadarAuthError, RadarServerError.
    """
    raw = await client.get(
        "/api/Build/BuildRecord",
        params={"BuildRecordId": args.build_record_id},
    )
    if not isinstance(raw, dict):
        raise RadarNotFoundError(resource="BuildRecord", identifier=args.build_record_id)
    steps = _extract_steps_from_record(raw)
    return BuildStepList(build_record_id=args.build_record_id, steps=steps)


async def radar_get_build_artifacts(
    client: RadarClient,
    args: GetBuildArtifactsInput,
) -> BuildArtifacts:
    """Artifactory/Fileshare info for a buildRecordId.

    Returns whichever artifact backend the build has (mutually exclusive); if
    artifacts have not yet been pushed, both fields will be None. Pulls from
    the flattened BuildRecordDto (Radar embeds the artifact info there -
    Artifactory fields are flat on the record, Fileshare is a nested object).

    Args:
        build_record_id: numeric BuildRecord.Id.

    Returns:
        BuildArtifacts with optional ``artifactory`` and ``fileshare`` sub-models.

    Errors:
        - RadarNotFoundError: no build with that id.
        - RadarAuthError, RadarServerError.
    """
    raw = await client.get(
        "/api/Build/BuildRecord",
        params={"BuildRecordId": args.build_record_id},
    )
    if not isinstance(raw, dict):
        raise RadarNotFoundError(resource="BuildRecord", identifier=args.build_record_id)
    return BuildArtifacts(
        build_record_id=args.build_record_id,
        artifactory=_extract_artifactory(raw),
        fileshare=_extract_fileshare(raw),
    )


async def radar_get_latest_build_for_job(
    client: RadarClient,
    args: GetLatestBuildForJobInput,
) -> LatestBuildForJobResult:
    """Most recent BuildRecord for a given BuildSystemJob id.

    Radar has no direct "latest build for job" endpoint, so this tool:

    1. Resolves the BuildSystemJob to its component via
       GET /api/BuildSystemJob/GetBuildSystemJobByJobId?id=N. NOTE the param
       name is ``id`` (not ``jobId``) per
       ``BuildSystemJobController.GetBuildSystemJobByJobId`` line 485.
       Response is a ``JobDto`` whose component identifier is
       ``ComponentConfigShortName`` (NOT ``ComponentName``).
    2. Calls GET /api/Build/BuildRecords with that component name.
    3. Returns the first (most recent) row.

    The radar-client UI does not use ``GetBuildSystemJobByJobId`` (it uses the
    list endpoints ``getBuildSystemJobs?product=&component=`` instead) so the
    behavior here is verified against the backend controller only.

    If the job has no builds, ``record`` is None (no exception).

    Args:
        build_system_job_id: numeric BuildSystemJob.Id.

    Returns:
        LatestBuildForJobResult with the job id echoed and an optional record.

    Errors:
        - RadarNotFoundError: the job id itself does not exist.
        - RadarAuthError, RadarServerError.
    """
    job_raw = await client.get(
        "/api/BuildSystemJob/GetBuildSystemJobByJobId",
        params={"id": args.build_system_job_id},
    )
    if not isinstance(job_raw, dict):
        raise RadarNotFoundError(
            resource="BuildSystemJob",
            identifier=args.build_system_job_id,
        )
    # JobDto exposes the component identity as ``ComponentConfigShortName``
    # (see RadarBackend/Models/Output/Job/JobDto.cs). Older or alternate
    # shapes may use ``ComponentName``; accept both.
    component_name = (
        job_raw.get("ComponentConfigShortName")
        or job_raw.get("componentConfigShortName")
        or job_raw.get("ComponentName")
        or job_raw.get("componentName")
    )
    if not component_name:
        # Job exists but we cannot resolve its component; treat as no build.
        return LatestBuildForJobResult(
            build_system_job_id=args.build_system_job_id,
            record=None,
        )

    params: dict[str, Any] = {"componentName": component_name, "limit": 1}
    # JobDto has no per-version field (one job → many versions); skip
    # componentVersion narrowing on this hop.

    builds_raw = await client.get("/api/Build/BuildRecords", params=params)
    if not isinstance(builds_raw, list) or not builds_raw:
        return LatestBuildForJobResult(
            build_system_job_id=args.build_system_job_id,
            record=None,
        )
    record = BuildRecordListItem.model_validate(builds_raw[0])
    return LatestBuildForJobResult(
        build_system_job_id=args.build_system_job_id,
        record=record,
    )


def radar_extract_build_record_id_from_console(
    args: ExtractBuildRecordIdInput,
) -> ExtractBuildRecordIdResult:
    """Parse a Jenkins console log for the printed BuildRecordId.

    Pure utility - no Radar HTTP call. Scans the text for the first match of
    several known shapes used by pipeline-common and ProTeTo log output:

    * ``BuildRecordId=12345`` or ``BuildRecordID: 12345``
    * ``"BuildRecordID": 12345`` (JSON-shaped responses echoed to console)
    * ``build_record_id: 12345`` (snake_case, used by Python tooling and the
      ``build_record_id.txt`` artifact written by pipeline-common's node.groovy)

    Args:
        console_text: Jenkins console log text.

    Returns:
        ExtractBuildRecordIdResult. ``build_record_id`` is None when no
        pattern matches; ``matched_pattern`` names the matching pattern when
        a match was found.
    """
    for name, pattern in _CONSOLE_PATTERNS:
        match = pattern.search(args.console_text)
        if match:
            return ExtractBuildRecordIdResult(
                build_record_id=int(match.group(1)),
                matched_pattern=name,
            )
    return ExtractBuildRecordIdResult(build_record_id=None, matched_pattern=None)


# --------------------------------------------------------------------------- #
# MCP registration
# --------------------------------------------------------------------------- #


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register every BuildRecord read tool against the MCP server.

    The MCP SDK is duck-typed here so this module can be imported in tests
    without instantiating an MCP server.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(
        name="radar_get_build_record",
        description=radar_get_build_record.__doc__ or "",
    )
    async def _get_build_record_tool(
        build_record_id: int | None = None,
        component_name: str | None = None,
        component_version: str | None = None,
        build_number: int | None = None,
        package_number: int | None = None,
        type_: str | None = None,
    ) -> dict[str, Any]:
        result = await radar_get_build_record(
            client,
            GetBuildRecordInput(
                build_record_id=build_record_id,
                component_name=component_name,
                component_version=component_version,
                build_number=build_number,
                package_number=package_number,
                type_=type_,
            ),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_list_build_records",
        description=radar_list_build_records.__doc__ or "",
    )
    async def _list_build_records_tool(
        product_id: int | None = None,
        job_id: int | None = None,
        component_name: str | None = None,
        component_version: str | None = None,
        since: str | None = None,
        status: str | None = None,
        limit: int = 50,
    ) -> dict[str, Any]:
        result = await radar_list_build_records(
            client,
            ListBuildRecordsInput(
                product_id=product_id,
                job_id=job_id,
                component_name=component_name,
                component_version=component_version,
                since=since,
                status=status,
                limit=limit,
            ),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_get_build_steps",
        description=radar_get_build_steps.__doc__ or "",
    )
    async def _get_build_steps_tool(build_record_id: int) -> dict[str, Any]:
        result = await radar_get_build_steps(
            client,
            GetBuildStepsInput(build_record_id=build_record_id),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_get_build_artifacts",
        description=radar_get_build_artifacts.__doc__ or "",
    )
    async def _get_build_artifacts_tool(build_record_id: int) -> dict[str, Any]:
        result = await radar_get_build_artifacts(
            client,
            GetBuildArtifactsInput(build_record_id=build_record_id),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_get_latest_build_for_job",
        description=radar_get_latest_build_for_job.__doc__ or "",
    )
    async def _get_latest_build_for_job_tool(build_system_job_id: int) -> dict[str, Any]:
        result = await radar_get_latest_build_for_job(
            client,
            GetLatestBuildForJobInput(build_system_job_id=build_system_job_id),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_extract_build_record_id_from_console",
        description=radar_extract_build_record_id_from_console.__doc__ or "",
    )
    async def _extract_build_record_id_tool(console_text: str) -> dict[str, Any]:
        # Pure-function: no client/network call; wrap in async for MCP shape.
        result = radar_extract_build_record_id_from_console(
            ExtractBuildRecordIdInput(console_text=console_text),
        )
        return result.model_dump(by_alias=False)
