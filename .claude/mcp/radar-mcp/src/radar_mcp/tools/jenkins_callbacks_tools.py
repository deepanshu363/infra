"""Jenkins-simulation tools.

These tools let an operator simulate the calls that a real Orbit Jenkins
build (via pipeline-common's ``radar.groovy``) would issue to Radar:

* ``radar_create_build_record`` -- POST /Build/Create, back-fill an entire
  BuildRecord with caller-supplied build/package numbers.
* ``radar_update_build_status`` -- POST /Build/BuildResult, mark an
  in-flight build SUCCESS / FAILURE / IN_PROGRESS.
* ``radar_add_build_step`` -- POST /Build/BuildStep, append one named
  stage result to a build.
* ``radar_post_bom_dependency`` -- POST one of the five BOM dependency
  endpoints (CodeExport / OrbitDependency / EcmDependency /
  ArtifactoryDependency / SymbolTransaction), selected by a discriminator.
* ``radar_webhook_trigger_job`` -- POST /BuildSystemJob/WebhookJobTrigger,
  the unauthenticated webhook entry point that returns the queued job's
  URL + orbitGUID.

All five tools are WRITE-shaped and route through ``client.write_guard``,
so on PROD they require ``confirm_prod_write=True``. They are powerful
and can wedge a real product's build pipeline -- use with care.
"""

from __future__ import annotations

from typing import TYPE_CHECKING, Any, Literal

from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas import (  # noqa: F401 - re-export side effect
    __name__ as _schemas_pkg,
)

# Import schemas via importlib so the hyphenated module name works.
import importlib as _importlib

_schemas = _importlib.import_module("radar_mcp.schemas.jenkins_callbacks")

AddBuildStepInput = _schemas.AddBuildStepInput
AddBuildStepResult = _schemas.AddBuildStepResult
BOM_DEPENDENCY_PATHS = _schemas.BOM_DEPENDENCY_PATHS
BOM_DEPENDENCY_REQUIRED_KEYS = _schemas.BOM_DEPENDENCY_REQUIRED_KEYS
BomDependencyType = _schemas.BomDependencyType
BuildNumberDto = _schemas.BuildNumberDto
CreateBuildRecordInput = _schemas.CreateBuildRecordInput
PostBomDependencyInput = _schemas.PostBomDependencyInput
PostBomDependencyResult = _schemas.PostBomDependencyResult
UpdateBuildStatusInput = _schemas.UpdateBuildStatusInput
UpdateBuildStatusResult = _schemas.UpdateBuildStatusResult
WebhookTriggerJobInput = _schemas.WebhookTriggerJobInput
WebhookTriggerJobResult = _schemas.WebhookTriggerJobResult


if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


# --------------------------------------------------------------------------- #
# radar_create_build_record
# --------------------------------------------------------------------------- #


async def radar_create_build_record(
    client: RadarClient,
    args: CreateBuildRecordInput,
) -> BuildNumberDto:
    """Create a BuildRecord via the back-fill flow (POST /Build/Create).

    Use this to simulate a Jenkins build start when actually running Jenkins
    is impractical -- e.g. setting up a test fixture, replaying a failed
    build, or seeding data for dependent-chain scenarios. The caller supplies
    the BuildNumber rather than letting Radar auto-generate it.

    Args:
        client: shared RadarClient.
        args: validated CreateBuildRecordInput.

    Returns:
        BuildNumberDto with the assigned BuildRecordID, BuildNumber, and
        (if a Package was created) PackageNumber.

    Errors:
        - RadarValidationError: invalid product / component / milestone /
          artifact block, or both Artifactory and Fileshare blocks set.
        - RadarNotFoundError: ProductName not found, or the named
          ArtifactoryServer is not registered in Radar.
        - RadarProdWriteRequiresConfirmation: PROD without
          ``confirm_prod_write=True``.
    """
    await client.write_guard(
        tool_name="radar_create_build_record",
        op_summary=(
            f"POST /Build/Create product={args.product_name} "
            f"component={args.component_name}@{args.component_version} "
            f"build#={args.build_number}"
        ),
        confirm_prod_write=args.confirm_prod_write,
    )
    body = args.model_dump(by_alias=True, exclude_none=True, exclude={"confirm_prod_write"})
    raw = await client.post("/api/Build/Create", json=body)
    return BuildNumberDto.model_validate(raw)


# --------------------------------------------------------------------------- #
# radar_update_build_status
# --------------------------------------------------------------------------- #


async def radar_update_build_status(
    client: RadarClient,
    args: UpdateBuildStatusInput,
) -> UpdateBuildStatusResult:
    """Update the overall build result (POST /Build/BuildResult).

    Conventional values are SUCCESS / FAILURE / IN_PROGRESS but the field is
    a free-form string on the Radar side. Use ``radar_add_build_step`` to
    record per-stage outcomes; this call sets the build-level result.

    Args:
        client: shared RadarClient.
        args: validated UpdateBuildStatusInput.

    Returns:
        UpdateBuildStatusResult with ``ok=True`` and the build_record_id
        echoed back -- Radar returns 204 on success.

    Errors:
        - RadarNotFoundError: build_record_id does not exist.
        - RadarValidationError: malformed payload.
        - RadarProdWriteRequiresConfirmation: PROD without
          ``confirm_prod_write=True``.
    """
    await client.write_guard(
        tool_name="radar_update_build_status",
        op_summary=(
            f"POST /Build/BuildResult buildRecordId={args.build_record_id} "
            f"result={args.build_result}"
        ),
        confirm_prod_write=args.confirm_prod_write,
    )
    body = args.model_dump(by_alias=True, exclude_none=True, exclude={"confirm_prod_write"})
    await client.post("/api/Build/BuildResult", json=body)
    return UpdateBuildStatusResult(ok=True, build_record_id=args.build_record_id)


# --------------------------------------------------------------------------- #
# radar_add_build_step
# --------------------------------------------------------------------------- #


async def radar_add_build_step(
    client: RadarClient,
    args: AddBuildStepInput,
) -> AddBuildStepResult:
    """Add or update one named build step (POST /Build/BuildStep).

    Steps are arbitrary (e.g. ``Compile``, ``Test``, ``Sign``) with results
    like ``Pass`` / ``Fail`` / ``InProgress``. pipeline-common calls this
    from every stage wrapper in ``stage.groovy``; this tool replays the
    same call for simulation.

    Args:
        client: shared RadarClient.
        args: validated AddBuildStepInput.

    Returns:
        AddBuildStepResult with ``ok=True`` and the step name -- Radar
        returns 204 on success.

    Errors:
        - RadarNotFoundError: build_record_id does not exist.
        - RadarValidationError: malformed payload.
        - RadarProdWriteRequiresConfirmation: PROD without
          ``confirm_prod_write=True``.
    """
    await client.write_guard(
        tool_name="radar_add_build_step",
        op_summary=(
            f"POST /Build/BuildStep buildRecordId={args.build_record_id} "
            f"step={args.step_name}={args.step_result}"
        ),
        confirm_prod_write=args.confirm_prod_write,
    )
    body = args.model_dump(by_alias=True, exclude_none=True, exclude={"confirm_prod_write"})
    await client.post("/api/Build/BuildStep", json=body)
    return AddBuildStepResult(
        ok=True, build_record_id=args.build_record_id, step_name=args.step_name,
    )


# --------------------------------------------------------------------------- #
# radar_post_bom_dependency
# --------------------------------------------------------------------------- #


async def radar_post_bom_dependency(
    client: RadarClient,
    args: PostBomDependencyInput,
) -> PostBomDependencyResult:
    """Append one dependency row to a build's BOM.

    Single tool covering the five BOM dependency endpoints under
    ``/api/Bom/`` -- ``CodeExport``, ``OrbitDependency``, ``EcmDependency``,
    ``ArtifactoryDependency``, ``SymbolTransaction``. The discriminator
    ``type`` selects the endpoint; the full PascalCase request body is
    passed through under ``payload``.

    Requires the build's BOM to have been initialized (POST /Bom/Bom). For
    every type except ArtifactoryDependency the BOM must also not yet be
    locked; Radar raises 409 BomIsLockedException otherwise.

    Args:
        client: shared RadarClient.
        args: validated PostBomDependencyInput.

    Returns:
        PostBomDependencyResult carrying the type, the path that was hit,
        and whatever Radar returned (a SourceCodeDto for CodeExport; None
        for the 204-returning siblings).

    Errors:
        - RadarValidationError: required keys missing for the chosen type.
        - RadarNotFoundError: BOM not initialized for the build, or a
          referenced ArtifactoryInstance / GithubInstance is unknown.
        - RadarConflictError: BOM is locked.
        - RadarProdWriteRequiresConfirmation: PROD without
          ``confirm_prod_write=True``.
    """
    path = BOM_DEPENDENCY_PATHS[args.type]
    required = BOM_DEPENDENCY_REQUIRED_KEYS[args.type]
    missing = required - set(args.payload.keys())
    if missing:
        # Surface as a validation error before we even reach Radar -- the
        # error includes the exact key names the caller needs to supply.
        from radar_mcp.errors import RadarValidationError

        msg = (
            f"radar_post_bom_dependency type={args.type} is missing required "
            f"payload keys: {sorted(missing)}"
        )
        raise RadarValidationError(msg, details={"missing": sorted(missing)})

    build_record_id = args.payload.get("BuildRecordId") or args.payload.get(
        "BuildRecordID",
    )
    await client.write_guard(
        tool_name="radar_post_bom_dependency",
        op_summary=(
            f"POST {path} buildRecordId={build_record_id} type={args.type}"
        ),
        confirm_prod_write=args.confirm_prod_write,
    )
    raw = await client.post(path, json=args.payload)
    return PostBomDependencyResult(type=args.type, path=path, response=raw)


# --------------------------------------------------------------------------- #
# radar_webhook_trigger_job
# --------------------------------------------------------------------------- #


async def radar_webhook_trigger_job(
    client: RadarClient,
    args: WebhookTriggerJobInput,
) -> WebhookTriggerJobResult:
    """Trigger an Orbit Jenkins job through Radar's webhook endpoint.

    POSTs to ``/api/BuildSystemJob/WebhookJobTrigger`` with a body of
    ``{jobId, branch, ...parameters}``. The Radar endpoint is
    ``[AllowEveryone]`` (no auth required server-side) but this MCP still
    write-guards the call because triggering a real build mutates state in
    Jenkins, Radar, and downstream systems.

    Args:
        client: shared RadarClient.
        args: validated WebhookTriggerJobInput.

    Returns:
        WebhookTriggerJobResult with ``job_url`` (Jenkins URL of the queued
        build) and ``orbit_guid`` (the GUID Radar will key the resulting
        BuildRecord by once the build starts).

    Errors:
        - RadarNotFoundError: job_id does not match a registered
          BuildSystemJob.
        - RadarValidationError: branch missing for an mb-pipeline job, or
          the product's Jenkins server is not in 'ready' status.
        - RadarProdWriteRequiresConfirmation: PROD without
          ``confirm_prod_write=True``.
    """
    body: dict[str, Any] = {"jobId": args.job_id}
    if args.branch is not None:
        body["branch"] = args.branch
    if args.parameters:
        # Merge parameters last so explicit keys win.
        for k, v in args.parameters.items():
            body[k] = v

    await client.write_guard(
        tool_name="radar_webhook_trigger_job",
        op_summary=(
            f"POST /BuildSystemJob/WebhookJobTrigger jobId={args.job_id} "
            f"branch={args.branch or '(none)'}"
        ),
        confirm_prod_write=args.confirm_prod_write,
    )
    raw = await client.post("/api/BuildSystemJob/WebhookJobTrigger", json=body)
    return WebhookTriggerJobResult.model_validate(raw)


# --------------------------------------------------------------------------- #
# register()
# --------------------------------------------------------------------------- #


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register all five Jenkins-simulation tools against the MCP server.

    The MCP SDK is duck-typed (``server.tool``) so this module imports
    without requiring the SDK at test time.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(
        name="radar_create_build_record",
        description=radar_create_build_record.__doc__ or "",
    )
    async def _create_build_record(
        product_name: str,
        component_name: str,
        component_version: str,
        build_number: int,
        build_milestone: str,
        build_url: str,
        build_result: str,
        build_system_name: str,
        build_system_version: str,
        original_identifier: str,
        package_number: int | None = None,
        branch: str | None = None,
        build_milestone_history: list[str] | None = None,
        type: str | None = None,  # noqa: A002 - field name matches Radar
        build_system_job_name: str | None = None,
        bom_locked: bool | None = None,
        build_artifact_artifactory: dict[str, Any] | None = None,
        build_artifact_fileshare: dict[str, Any] | None = None,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_create_build_record(
            client,
            CreateBuildRecordInput.model_validate(
                {
                    "product_name": product_name,
                    "component_name": component_name,
                    "component_version": component_version,
                    "build_number": build_number,
                    "build_milestone": build_milestone,
                    "build_url": build_url,
                    "build_result": build_result,
                    "build_system_name": build_system_name,
                    "build_system_version": build_system_version,
                    "original_identifier": original_identifier,
                    "package_number": package_number,
                    "branch": branch,
                    "build_milestone_history": build_milestone_history,
                    "type": type,
                    "build_system_job_name": build_system_job_name,
                    "bom_locked": bom_locked,
                    "build_artifact_artifactory": build_artifact_artifactory,
                    "build_artifact_fileshare": build_artifact_fileshare,
                    "confirm_prod_write": confirm_prod_write,
                },
            ),
        )
        return result.model_dump(by_alias=True, exclude_none=True)

    @decorator(
        name="radar_update_build_status",
        description=radar_update_build_status.__doc__ or "",
    )
    async def _update_build_status(
        build_record_id: int,
        build_result: str,
        build_comment: str | None = None,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_update_build_status(
            client,
            UpdateBuildStatusInput.model_validate(
                {
                    "build_record_id": build_record_id,
                    "build_result": build_result,
                    "build_comment": build_comment,
                    "confirm_prod_write": confirm_prod_write,
                },
            ),
        )
        return result.model_dump()

    @decorator(
        name="radar_add_build_step",
        description=radar_add_build_step.__doc__ or "",
    )
    async def _add_build_step(
        build_record_id: int,
        step_name: str,
        step_result: str,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_add_build_step(
            client,
            AddBuildStepInput.model_validate(
                {
                    "build_record_id": build_record_id,
                    "step_name": step_name,
                    "step_result": step_result,
                    "confirm_prod_write": confirm_prod_write,
                },
            ),
        )
        return result.model_dump()

    @decorator(
        name="radar_post_bom_dependency",
        description=radar_post_bom_dependency.__doc__ or "",
    )
    async def _post_bom_dependency(
        type: Literal[  # noqa: A002 - this is the discriminator field
            "CodeExport",
            "OrbitDependency",
            "EcmDependency",
            "ArtifactoryDependency",
            "SymbolTransaction",
        ],
        payload: dict[str, Any],
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_post_bom_dependency(
            client,
            PostBomDependencyInput(
                type=type, payload=payload, confirm_prod_write=confirm_prod_write,
            ),
        )
        return result.model_dump()

    @decorator(
        name="radar_webhook_trigger_job",
        description=radar_webhook_trigger_job.__doc__ or "",
    )
    async def _webhook_trigger_job(
        job_id: int,
        branch: str | None = None,
        parameters: dict[str, Any] | None = None,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_webhook_trigger_job(
            client,
            WebhookTriggerJobInput(
                job_id=job_id,
                branch=branch,
                parameters=parameters,
                confirm_prod_write=confirm_prod_write,
            ),
        )
        return result.model_dump(by_alias=True, exclude_none=True)
