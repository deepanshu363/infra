"""Pydantic schemas for BuildSystemJob CRUD + Search.

These mirror the Radar BuildSystemJob endpoint shapes:

* Input models use PascalCase aliases where the Radar API does, so the
  caller can pass either ``component_config_id`` or ``ComponentConfigId``.
* Output models accept the raw Radar JobDto JSON via ``model_validate``.

The Catalog domain (Product / ComponentConfig / GithubInstance) lives in
``radar_mcp.schemas.buildsystem`` - a sibling module. Wave-C composite tools
that need to create a ComponentConfig before a job should import from there.
"""

from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field

JobType = Literal["pipeline", "mb pipeline"]
ScmProvider = Literal["git", "github"]
ScmDiscovery = Literal["branches", "tags", "both"]
BranchBuildStrategy = Literal[
    "Default",
    "SkipInitialBuildOnFirstBranchIndexing",
    "SkipInitialBuildWhenGithubChecksAreSuccessful",
]
BuildForkTrust = Literal["everyone", "contributors", "permission", "nobody"]


class GithubInstanceRef(BaseModel):
    """The slim GithubInstance shape attached to a JobDto."""

    model_config = ConfigDict(populate_by_name=True, extra="ignore")

    id: int | None = Field(default=None, alias="Id")
    name: str | None = Field(default=None, alias="Name")
    domain: str | None = Field(default=None, alias="Domain")
    ssh_credential_id: str | None = Field(default=None, alias="SshCredentialId")
    token_credential_id: str | None = Field(default=None, alias="TokenCredentialId")
    clone_url: str | None = Field(default=None, alias="CloneUrl")
    use_proxy: bool | None = Field(default=None, alias="UseProxy")


class JobDto(BaseModel):
    """JobDto from /api/BuildSystemJob/* endpoints.

    Field names mirror the JSON keys exactly; aliases let callers pass either
    PascalCase (from raw Radar responses) or snake_case.
    """

    model_config = ConfigDict(populate_by_name=True, extra="ignore")

    id: int = Field(alias="Id")
    name: str = Field(alias="Name")
    type: JobType | str = Field(alias="Type")
    scm_provider: ScmProvider | str | None = Field(default=None, alias="ScmProvider")
    scm_discovery: ScmDiscovery | str | None = Field(default=None, alias="ScmDiscovery")
    scm_includes: str | None = Field(default=None, alias="ScmIncludes")
    scm_excludes: str | None = Field(default=None, alias="ScmExcludes")
    scm_script_path: str | None = Field(default=None, alias="ScmScriptPath")
    branch_build_strategy: BranchBuildStrategy | str | None = Field(
        default=None, alias="BranchBuildStrategy",
    )
    no_scm_trigger_branch: str | None = Field(default=None, alias="NoScmTriggerBranch")
    build_origin_pr_head: bool | None = Field(default=None, alias="BuildOriginPRHead")
    build_origin_pr_merge: bool | None = Field(default=None, alias="BuildOriginPRMerge")
    build_fork_pr_head: bool | None = Field(default=None, alias="BuildForkPRHead")
    build_fork_pr_merge: bool | None = Field(default=None, alias="BuildForkPRMerge")
    build_fork_trust: BuildForkTrust | str | None = Field(default=None, alias="BuildForkTrust")
    repo_name: str | None = Field(default=None, alias="RepoName")
    repo_owner: str | None = Field(default=None, alias="RepoOwner")
    remote_auth_token: str | None = Field(default=None, alias="RemoteAuthToken")
    active: bool | int | None = Field(default=None, alias="Active")
    product_id: int | None = Field(default=None, alias="ProductId")
    product_short_name: str | None = Field(default=None, alias="ProductShortName")
    product_long_name: str | None = Field(default=None, alias="ProductLongName")
    component_config_id: int | None = Field(default=None, alias="ComponentConfigId")
    component_config_short_name: str | None = Field(
        default=None, alias="ComponentConfigShortName",
    )
    component_config_long_name: str | None = Field(
        default=None, alias="ComponentConfigLongName",
    )
    github_instance_id: int | None = Field(default=None, alias="GithubInstanceId")
    github_instance: GithubInstanceRef | None = Field(default=None, alias="GithubInstance")
    url: str | None = Field(default=None, alias="Url")


# ----------------------------------------------------------------------- #
# Inputs.
# ----------------------------------------------------------------------- #
class ListJobsInput(BaseModel):
    """Input for ``radar_list_jobs``."""

    model_config = ConfigDict(populate_by_name=True)

    product_id: int = Field(alias="productId", description="Radar Product.Id.")


class GetJobInput(BaseModel):
    """Input for ``radar_get_job``."""

    model_config = ConfigDict(populate_by_name=True)

    id: int = Field(description="BuildSystemJob.Id.")


class GetJobBranchesInput(BaseModel):
    """Input for ``radar_get_job_branches``."""

    model_config = ConfigDict(populate_by_name=True)

    id: int = Field(description="BuildSystemJob.Id of a multibranch job.")


class CreateJobInput(BaseModel):
    """Input for ``radar_create_job``.

    Maps 1:1 onto Radar's ``CreateJobModel`` (see
    ``BuildSystemJobController.Create``). Assumes the ComponentConfig
    already exists; Wave-C composite tools create that first.
    """

    model_config = ConfigDict(populate_by_name=True)

    component_config_id: int = Field(alias="ComponentConfigId")
    name: str = Field(alias="Name", description="Job name (unique per ComponentConfig).")
    type: JobType = Field(alias="Type")
    scm_provider: ScmProvider = Field(alias="ScmProvider")
    scm_script_path: str = Field(alias="ScmScriptPath", description="Jenkinsfile path.")
    scm_discovery: ScmDiscovery = Field(alias="ScmDiscovery")
    scm_includes: str = Field(alias="ScmIncludes", description="Wildcard branch include filter.")
    scm_excludes: str | None = Field(default=None, alias="ScmExcludes")
    repo_name: str = Field(alias="RepoName")
    repo_owner: str = Field(alias="RepoOwner")
    build_fork_trust: BuildForkTrust | None = Field(default=None, alias="BuildForkTrust")
    build_origin_pr_head: bool = Field(default=False, alias="BuildOriginPRHead")
    build_origin_pr_merge: bool = Field(default=False, alias="BuildOriginPRMerge")
    build_fork_pr_head: bool = Field(default=False, alias="BuildForkPRHead")
    build_fork_pr_merge: bool = Field(default=False, alias="BuildForkPRMerge")
    active: bool = Field(default=True, alias="Active")
    branch_build_strategy: BranchBuildStrategy = Field(
        default="Default", alias="BranchBuildStrategy",
    )
    no_scm_trigger_branch: str | None = Field(default=None, alias="NoScmTriggerBranch")
    github_instance_id: int = Field(alias="GithubInstanceId")


class UpdateJobInput(CreateJobInput):
    """Input for ``radar_update_job``.

    Identical to CreateJobInput plus the Id of the job to mutate.
    """

    id: int = Field(alias="Id", description="BuildSystemJob.Id to update.")


class DeleteJobInput(BaseModel):
    """Input for ``radar_delete_job``."""

    model_config = ConfigDict(populate_by_name=True)

    id: int = Field(alias="Id", description="BuildSystemJob.Id to delete.")


class SearchJobsInput(BaseModel):
    """Input for ``radar_search_jobs`` (local regex over cached jobs)."""

    model_config = ConfigDict(populate_by_name=True)

    pattern: str = Field(description="Python regex tested against several job fields.")
    product_id: int = Field(
        alias="productId",
        description=(
            "Scope search to a single product. Required; cross-product search "
            "needs the product catalog and is left to Wave C composite tools."
        ),
    )
    case_insensitive: bool = Field(default=True, alias="caseInsensitive")
    fields: list[str] | None = Field(
        default=None,
        description=(
            "Optional override of which JobDto fields the pattern is tested "
            "against. Defaults to name, repo_owner, repo_name, scm_script_path, "
            "scm_includes, component_config_short_name."
        ),
    )


# ----------------------------------------------------------------------- #
# Outputs.
# ----------------------------------------------------------------------- #
class JobListOutput(BaseModel):
    """List of jobs returned by listing/search tools."""

    jobs: list[JobDto]


class CreateJobOutput(BaseModel):
    """JenkinsUrlDto-shaped response from create/update."""

    model_config = ConfigDict(populate_by_name=True, extra="ignore")

    id: int | None = Field(default=None, alias="Id")
    jenkins_url: str | None = Field(default=None, alias="JenkinsUrl")


class DeleteJobOutput(BaseModel):
    """SuccessResponse from /Delete (Message may note cascade-deleted triggers)."""

    model_config = ConfigDict(populate_by_name=True, extra="ignore")

    message: str | None = Field(default=None, alias="Message")


class JobBranchesOutput(BaseModel):
    """Live branch list from Jenkins for a multibranch job."""

    branches: list[str]
