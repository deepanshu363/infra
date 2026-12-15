"""BuildSystemJob CRUD + Search tools.

Seven tools that map the BuildSystemJob plane of Radar:

* ``radar_list_jobs`` - every job under a product (cached 30s).
* ``radar_get_job`` - single hydrated JobDto.
* ``radar_create_job`` - POST /BuildSystemJob/Create (write).
* ``radar_update_job`` - POST /BuildSystemJob/Update (write).
* ``radar_delete_job`` - POST /BuildSystemJob/Delete (write; cascades to triggers).
* ``radar_get_job_branches`` - live Jenkins branch list (mb pipeline only).
* ``radar_search_jobs`` - local regex over the cached per-product jobs.

The Catalog tools (Products / ComponentConfigs / GithubInstances) live in
``radar_mcp.tools.buildsystem_tools`` - this module focuses purely on the
job entities. Wave-C composite tools (e.g. ``radar_create_full_job``) wire
those two layers together.
"""

from __future__ import annotations

import re
from typing import TYPE_CHECKING, Any

from radar_mcp.errors import RadarValidationError
from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.buildsystem_jobs import (
    BranchBuildStrategy,
    BuildForkTrust,
    CreateJobInput,
    CreateJobOutput,
    DeleteJobInput,
    DeleteJobOutput,
    GetJobBranchesInput,
    GetJobInput,
    JobBranchesOutput,
    JobDto,
    JobListOutput,
    JobType,
    ListJobsInput,
    ScmDiscovery,
    ScmProvider,
    SearchJobsInput,
    UpdateJobInput,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)

_JOBS_CACHE = "jobs_per_product"

_DEFAULT_SEARCH_FIELDS: tuple[str, ...] = (
    "name",
    "repo_owner",
    "repo_name",
    "scm_script_path",
    "scm_includes",
    "component_config_short_name",
)


# --------------------------------------------------------------------------- #
# Helpers
# --------------------------------------------------------------------------- #


async def _fetch_jobs_for_product(client: RadarClient, product_id: int) -> list[JobDto]:
    """Fetch and validate the per-product jobs list (cached 30s)."""

    async def _compute() -> list[JobDto]:
        raw = await client.get(
            "/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": product_id},
        )
        if not isinstance(raw, list):
            return []
        return [JobDto.model_validate(row) for row in raw]

    return await client.cache.get_or_compute(_JOBS_CACHE, product_id, _compute)


def _invalidate_jobs_cache(client: RadarClient, product_id: int | None) -> None:
    """Drop the per-product cache entry (or all of them if product_id is None)."""
    client.cache.invalidate(_JOBS_CACHE, key=product_id)


# --------------------------------------------------------------------------- #
# Read tools.
# --------------------------------------------------------------------------- #


async def radar_list_jobs(client: RadarClient, args: ListJobsInput) -> JobListOutput:
    """List every BuildSystemJob under a Radar product.

    Single round-trip to ``GET /api/BuildSystemJob/GetBuildSystemJobsByProductId``;
    response is cached per-product for 30 seconds. This is the canonical entry
    point for release-validation flows because each row carries the SCM
    coordinates (RepoOwner/RepoName/ScmScriptPath/ScmIncludes) plus the
    embedded GithubInstance config and computed Jenkins URL.

    Args:
        product_id: numeric Radar Product.Id.

    Returns:
        JobListOutput.jobs - a list of fully hydrated JobDto rows. Empty when
        the product has no jobs.

    Errors:
        - RadarAuthError: token rejected.
        - RadarServerError: Radar 5xx.
    """
    jobs = await _fetch_jobs_for_product(client, args.product_id)
    return JobListOutput(jobs=jobs)


async def radar_get_job(client: RadarClient, args: GetJobInput) -> JobDto:
    """Fetch one BuildSystemJob by id with full detail.

    Hits ``GET /api/BuildSystemJob/GetBuildSystemJobByJobId``; not cached so
    this always reflects the latest backend state (use this rather than
    ``radar_list_jobs`` when reading a job you just mutated).

    Args:
        id: numeric BuildSystemJob.Id.

    Returns:
        Fully hydrated JobDto, including the embedded GithubInstance.

    Errors:
        - RadarNotFoundError: no job with that id (Radar 404).
        - RadarAuthError, RadarServerError.
    """
    raw = await client.get(
        "/api/BuildSystemJob/GetBuildSystemJobByJobId",
        params={"id": args.id},
    )
    return JobDto.model_validate(raw)


async def radar_get_job_branches(
    client: RadarClient,
    args: GetJobBranchesInput,
) -> JobBranchesOutput:
    """Live-query Jenkins for the branches discovered on a multibranch job.

    Calls ``GET /api/JobTriggerConfig/GetJobBranches`` which Radar proxies to
    the per-product Jenkins server's ``/api/json`` endpoint. This is the only
    way to enumerate live branches on a multibranch job - the backend does
    not persist them.

    Requires the job to be Type=='mb pipeline'; otherwise Radar returns 400
    surfaced as RadarValidationError. The product's Jenkins server must also
    be in status=='ready'.

    Args:
        id: numeric BuildSystemJob.Id of a multibranch job.

    Returns:
        JobBranchesOutput.branches - URL-decoded branch names, in Jenkins
        discovery order.

    Errors:
        - RadarValidationError: job is not 'mb pipeline' or server not ready.
        - RadarNotFoundError: job id does not exist.
        - RadarAuthError, RadarServerError.
    """
    raw = await client.get(
        "/api/JobTriggerConfig/GetJobBranches",
        params={"id": args.id},
    )
    branches = list(raw) if isinstance(raw, list) else []
    return JobBranchesOutput(branches=branches)


async def radar_search_jobs(
    client: RadarClient,
    args: SearchJobsInput,
) -> JobListOutput:
    """Local regex search over the cached per-product jobs.

    Fetches (or reuses) the cached jobs for ``product_id`` and tests the
    regex pattern against a configurable set of fields on each row. No Radar
    round-trip when the cache is hot. Useful for "find every job whose
    Jenkinsfile path matches X" or "find the job for repo Y" without paging
    through ``radar_list_jobs``.

    Args:
        pattern: Python regex (``re.search`` semantics).
        product_id: numeric Radar Product.Id - required to keep the lookup
            bounded. Cross-product search is intentionally deferred to a
            Wave-C composite tool that knows the product catalog.
        case_insensitive: default True. Maps to ``re.IGNORECASE``.
        fields: optional override of JobDto fields to match against. Defaults
            to name / repo_owner / repo_name / scm_script_path / scm_includes
            / component_config_short_name.

    Returns:
        JobListOutput.jobs - matching JobDto rows in their cached order.

    Errors:
        - RadarValidationError: pattern fails to compile, or an unknown field
          name is supplied.
        - RadarAuthError, RadarServerError (only if the cache must be warmed).
    """
    flags = re.IGNORECASE if args.case_insensitive else 0
    try:
        rx = re.compile(args.pattern, flags=flags)
    except re.error as exc:
        raise RadarValidationError(
            f"radar_search_jobs: invalid regex {args.pattern!r}: {exc}",
        ) from exc

    fields = tuple(args.fields) if args.fields else _DEFAULT_SEARCH_FIELDS
    valid_fields = set(JobDto.model_fields)
    bad = [f for f in fields if f not in valid_fields]
    if bad:
        raise RadarValidationError(
            f"radar_search_jobs: unknown JobDto field(s) {bad!r}. "
            f"Valid fields: {sorted(valid_fields)}",
        )

    jobs = await _fetch_jobs_for_product(client, args.product_id)
    hits: list[JobDto] = []
    for job in jobs:
        for f in fields:
            value = getattr(job, f, None)
            if value is None:
                continue
            if rx.search(str(value)):
                hits.append(job)
                break
    return JobListOutput(jobs=hits)


# --------------------------------------------------------------------------- #
# Write tools.
# --------------------------------------------------------------------------- #


async def radar_create_job(
    client: RadarClient,
    args: CreateJobInput,
    confirm_prod_write: bool = False,
) -> CreateJobOutput:
    """Create a Jenkins job + DB row for an existing ComponentConfig.

    Dual write: POSTs ``CreateJobModel`` to ``/api/BuildSystemJob/Create``
    which validates the model, calls GitHub to verify the repo exists (when
    ScmProvider='github'), ensures the product/component Jenkins folders
    exist, pushes the Jenkins job XML, and only then inserts the SQL row.
    Radar's controller hard-codes Active=1 on insert regardless of the input
    flag (the Update path honors it).

    Preconditions:
      * The ComponentConfig identified by ``component_config_id`` already
        exists - this tool does NOT create it. Wave-C ``radar_create_full_job``
        is the composite that orchestrates Component + ComponentConfig + job.
      * The product's Jenkins server must be in status=='ready'.
      * For ScmProvider='github', Radar must be able to reach the GHE repo
        using ``GithubInstance.Token``.
      * Per Radar validation, ScmProvider='github' requires Type='mb pipeline'.

    Args:
        component_config_id: existing ComponentConfig.Id.
        name: job name (unique per ComponentConfig).
        type: 'pipeline' or 'mb pipeline'.
        scm_provider: 'git' or 'github'.
        scm_script_path: Jenkinsfile path inside the repo.
        scm_discovery: 'branches' | 'tags' | 'both'.
        scm_includes: wildcard branch include filter (e.g. '*').
        scm_excludes: wildcard branch exclude filter.
        repo_name / repo_owner: GHE coordinates.
        build_fork_trust: optional 'everyone'|'contributors'|'permission'|'nobody'.
        build_origin_pr_head / build_origin_pr_merge / build_fork_pr_head /
            build_fork_pr_merge: PR discovery flags (map to strategyId 1/2/3).
        active: requested active state (Radar may override on create).
        branch_build_strategy: 'Default' (default) | 'SkipInitial...'.
        no_scm_trigger_branch: optional branch name to install
            NoTriggerBranchProperty on.
        github_instance_id: existing GithubInstance.Id (use
            ``radar_list_github_instances`` to look up).
        confirm_prod_write: required True on PROD; never auto-set.

    Returns:
        CreateJobOutput with the JenkinsUrl and the newly assigned BuildSystemJob.Id.

    Errors:
        - RadarValidationError: model rejected (bad enum, name collision via
          AlreadyExists, 'github only supports multi branch jobs', etc).
        - RadarNotFoundError: ComponentConfig or GithubInstance not found.
        - RadarConflictError: 409 from Radar (rare).
        - RadarProdWriteRequiresConfirmation: PROD without confirmation.
        - RadarAuthError, RadarServerError.
    """
    await client.write_guard(
        "radar_create_job",
        f"create BuildSystemJob {args.name!r} under ComponentConfig {args.component_config_id}",
        confirm_prod_write,
    )
    body = args.model_dump(by_alias=True, exclude_none=True)
    raw = await client.post("/api/BuildSystemJob/Create", json=body)
    # Invalidate the cached jobs list for any product this might affect.
    # We don't know the productId without re-reading the ComponentConfig, so
    # wipe the whole jobs_per_product cache to be safe.
    _invalidate_jobs_cache(client, product_id=None)
    if isinstance(raw, dict):
        return CreateJobOutput.model_validate(raw)
    return CreateJobOutput()


async def radar_update_job(
    client: RadarClient,
    args: UpdateJobInput,
    confirm_prod_write: bool = False,
) -> CreateJobOutput:
    """Modify an existing BuildSystemJob and re-push its Jenkins XML.

    POSTs to ``/api/BuildSystemJob/Update`` with the full UpdateJobModel
    (CreateJobModel + Id). Backend side-effects:
      * If Type changed, the old Jenkins job is deleted before the new XML
        is pushed (config.xml cannot switch project types in place).
      * If Name changed, the Jenkins folder is renamed via confirmRename.
      * Otherwise the XML is re-pushed via config.xml.
      * The DB row is updated last, after Jenkins succeeds.

    Args:
        id: BuildSystemJob.Id to update.
        ...all CreateJobInput fields...
        confirm_prod_write: required True on PROD; never auto-set.

    Returns:
        CreateJobOutput (JenkinsUrlDto - includes the new JenkinsUrl).

    Errors:
        - RadarNotFoundError: job id does not exist.
        - RadarValidationError: invalid enum / 'github only supports multi
          branch jobs' / server not ready.
        - RadarProdWriteRequiresConfirmation: PROD without confirmation.
        - RadarAuthError, RadarServerError.
    """
    await client.write_guard(
        "radar_update_job",
        f"update BuildSystemJob id={args.id} (name={args.name!r})",
        confirm_prod_write,
    )
    body = args.model_dump(by_alias=True, exclude_none=True)
    raw = await client.post("/api/BuildSystemJob/Update", json=body)
    _invalidate_jobs_cache(client, product_id=None)
    if isinstance(raw, dict):
        return CreateJobOutput.model_validate(raw)
    return CreateJobOutput()


async def radar_delete_job(
    client: RadarClient,
    args: DeleteJobInput,
    confirm_prod_write: bool = False,
) -> DeleteJobOutput:
    """Delete a BuildSystemJob (Jenkins + DB + cascade-delete its triggers).

    POSTs ``{Id}`` to ``/api/BuildSystemJob/Delete``. Backend behavior:
      * Verifies the per-product Jenkins server is in status=='ready'.
      * Calls Jenkins ``doDelete`` to remove the job from
        ``/job/<product>/job/<component>/job/<jobName>``.
      * Cascade-deletes every JobTriggerConfig that referenced this job and
        sends a notification email per affected ComponentConfig listing the
        deleted trigger names.
      * Removes the SQL row.

    The returned Message may include text noting that downstream
    JobTriggerConfigs were also deleted.

    Args:
        id: BuildSystemJob.Id to delete.
        confirm_prod_write: required True on PROD; never auto-set.

    Returns:
        DeleteJobOutput with the success message.

    Errors:
        - RadarValidationError: server not ready.
        - RadarNotFoundError: job id does not exist.
        - RadarProdWriteRequiresConfirmation: PROD without confirmation.
        - RadarAuthError, RadarServerError.
    """
    await client.write_guard(
        "radar_delete_job",
        f"delete BuildSystemJob id={args.id}",
        confirm_prod_write,
    )
    raw = await client.post("/api/BuildSystemJob/Delete", json={"Id": args.id})
    _invalidate_jobs_cache(client, product_id=None)
    if isinstance(raw, dict):
        return DeleteJobOutput.model_validate(raw)
    return DeleteJobOutput()


# --------------------------------------------------------------------------- #
# MCP registration
# --------------------------------------------------------------------------- #


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register every BuildSystemJob tool against the MCP server.

    The MCP SDK is duck-typed here so this module can be imported in tests
    without instantiating an MCP server.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(name="radar_list_jobs", description=radar_list_jobs.__doc__ or "")
    async def _list_jobs_tool(product_id: int) -> dict[str, Any]:
        result = await radar_list_jobs(client, ListJobsInput(product_id=product_id))
        return result.model_dump(by_alias=False)

    @decorator(name="radar_get_job", description=radar_get_job.__doc__ or "")
    async def _get_job_tool(id: int) -> dict[str, Any]:
        result = await radar_get_job(client, GetJobInput(id=id))
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_get_job_branches",
        description=radar_get_job_branches.__doc__ or "",
    )
    async def _get_job_branches_tool(id: int) -> dict[str, Any]:
        result = await radar_get_job_branches(client, GetJobBranchesInput(id=id))
        return result.model_dump(by_alias=False)

    @decorator(name="radar_search_jobs", description=radar_search_jobs.__doc__ or "")
    async def _search_jobs_tool(
        pattern: str,
        product_id: int,
        case_insensitive: bool = True,
        fields: list[str] | None = None,
    ) -> dict[str, Any]:
        result = await radar_search_jobs(
            client,
            SearchJobsInput(
                pattern=pattern,
                product_id=product_id,
                case_insensitive=case_insensitive,
                fields=fields,
            ),
        )
        return result.model_dump(by_alias=False)

    @decorator(name="radar_create_job", description=radar_create_job.__doc__ or "")
    async def _create_job_tool(  # noqa: PLR0913
        component_config_id: int,
        name: str,
        type: JobType,
        scm_provider: ScmProvider,
        scm_script_path: str,
        scm_discovery: ScmDiscovery,
        scm_includes: str,
        repo_name: str,
        repo_owner: str,
        github_instance_id: int,
        scm_excludes: str | None = None,
        build_fork_trust: BuildForkTrust | None = None,
        build_origin_pr_head: bool = False,
        build_origin_pr_merge: bool = False,
        build_fork_pr_head: bool = False,
        build_fork_pr_merge: bool = False,
        active: bool = True,
        branch_build_strategy: BranchBuildStrategy = "Default",
        no_scm_trigger_branch: str | None = None,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_create_job(
            client,
            CreateJobInput(
                component_config_id=component_config_id,
                name=name,
                type=type,
                scm_provider=scm_provider,
                scm_script_path=scm_script_path,
                scm_discovery=scm_discovery,
                scm_includes=scm_includes,
                scm_excludes=scm_excludes,
                repo_name=repo_name,
                repo_owner=repo_owner,
                build_fork_trust=build_fork_trust,
                build_origin_pr_head=build_origin_pr_head,
                build_origin_pr_merge=build_origin_pr_merge,
                build_fork_pr_head=build_fork_pr_head,
                build_fork_pr_merge=build_fork_pr_merge,
                active=active,
                branch_build_strategy=branch_build_strategy,
                no_scm_trigger_branch=no_scm_trigger_branch,
                github_instance_id=github_instance_id,
            ),
            confirm_prod_write=confirm_prod_write,
        )
        return result.model_dump(by_alias=False)

    @decorator(name="radar_update_job", description=radar_update_job.__doc__ or "")
    async def _update_job_tool(  # noqa: PLR0913
        id: int,
        component_config_id: int,
        name: str,
        type: JobType,
        scm_provider: ScmProvider,
        scm_script_path: str,
        scm_discovery: ScmDiscovery,
        scm_includes: str,
        repo_name: str,
        repo_owner: str,
        github_instance_id: int,
        scm_excludes: str | None = None,
        build_fork_trust: BuildForkTrust | None = None,
        build_origin_pr_head: bool = False,
        build_origin_pr_merge: bool = False,
        build_fork_pr_head: bool = False,
        build_fork_pr_merge: bool = False,
        active: bool = True,
        branch_build_strategy: BranchBuildStrategy = "Default",
        no_scm_trigger_branch: str | None = None,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_update_job(
            client,
            UpdateJobInput(
                id=id,
                component_config_id=component_config_id,
                name=name,
                type=type,
                scm_provider=scm_provider,
                scm_script_path=scm_script_path,
                scm_discovery=scm_discovery,
                scm_includes=scm_includes,
                scm_excludes=scm_excludes,
                repo_name=repo_name,
                repo_owner=repo_owner,
                build_fork_trust=build_fork_trust,
                build_origin_pr_head=build_origin_pr_head,
                build_origin_pr_merge=build_origin_pr_merge,
                build_fork_pr_head=build_fork_pr_head,
                build_fork_pr_merge=build_fork_pr_merge,
                active=active,
                branch_build_strategy=branch_build_strategy,
                no_scm_trigger_branch=no_scm_trigger_branch,
                github_instance_id=github_instance_id,
            ),
            confirm_prod_write=confirm_prod_write,
        )
        return result.model_dump(by_alias=False)

    @decorator(name="radar_delete_job", description=radar_delete_job.__doc__ or "")
    async def _delete_job_tool(
        id: int,
        confirm_prod_write: bool = False,
    ) -> dict[str, Any]:
        result = await radar_delete_job(
            client,
            DeleteJobInput(id=id),
            confirm_prod_write=confirm_prod_write,
        )
        return result.model_dump(by_alias=False)
