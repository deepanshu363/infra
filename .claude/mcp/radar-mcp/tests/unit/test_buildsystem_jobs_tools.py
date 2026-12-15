"""Tests for the BuildSystemJob CRUD + Search tools.

Pattern mirrors ``test_raw_tool.py`` - we stand up a respx-mocked Radar and
a manually constructed RadarClient (rather than the shared fixture) so each
test can pin its own auth + endpoint expectations.

Coverage:
  * radar_list_jobs - happy path + cache reuse.
  * radar_get_job - happy path + 404 -> RadarNotFoundError.
  * radar_get_job_branches - happy path.
  * radar_search_jobs - matches + invalid regex + unknown field.
  * radar_create_job / update / delete - QA succeeds; PROD without confirm
    raises and never reaches the endpoint; PROD with confirm succeeds.
"""

from __future__ import annotations

import httpx
import pytest
import respx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import (
    RadarNotFoundError,
    RadarProdWriteRequiresConfirmation,
    RadarValidationError,
)
from radar_mcp.schemas.buildsystem_jobs import (
    CreateJobInput,
    DeleteJobInput,
    GetJobBranchesInput,
    GetJobInput,
    ListJobsInput,
    SearchJobsInput,
    UpdateJobInput,
)
from radar_mcp.tools.buildsystem_jobs_tools import (
    radar_create_job,
    radar_delete_job,
    radar_get_job,
    radar_get_job_branches,
    radar_list_jobs,
    radar_search_jobs,
    radar_update_job,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
PROD = "https://radar.orbit.corp.entsec.com:8080/v1"


def _client(base_url: str, http: httpx.AsyncClient, audit_path) -> RadarClient:
    cfg = RadarConfig(
        base_url=base_url,
        user="svc",
        password="pw",  # type: ignore[arg-type]
        audit_log_path=audit_path,
    )
    auth = AuthManager(cfg, http)
    return RadarClient(cfg, auth, RadarCache(), AuditLogger(cfg), http_client=http)


def _stub_auth(router: respx.MockRouter, base: str) -> None:
    router.post(f"{base}/api/Membership/AuthenticateService").mock(
        return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
    )


def _job_row(
    *,
    job_id: int = 11,
    name: str = "build",
    component_config_id: int = 22,
    product_id: int = 33,
    repo_owner: str = "trellix-utilities",
    repo_name: str = "orbit-validation",
    script_path: str = "Jenkinsfile",
    type_: str = "mb pipeline",
    component_short_name: str = "radar",
) -> dict:
    """Build a JobDto-shaped dict matching Radar's PascalCase response."""
    return {
        "Id": job_id,
        "Name": name,
        "Type": type_,
        "ScmProvider": "github",
        "ScmDiscovery": "branches",
        "ScmIncludes": "*",
        "ScmExcludes": None,
        "ScmScriptPath": script_path,
        "BranchBuildStrategy": "Default",
        "BuildOriginPRHead": True,
        "BuildOriginPRMerge": False,
        "BuildForkPRHead": False,
        "BuildForkPRMerge": False,
        "BuildForkTrust": "contributors",
        "RepoName": repo_name,
        "RepoOwner": repo_owner,
        "Active": True,
        "ProductId": product_id,
        "ProductShortName": "orbit",
        "ProductLongName": "Orbit",
        "ComponentConfigId": component_config_id,
        "ComponentConfigShortName": component_short_name,
        "ComponentConfigLongName": "Radar",
        "GithubInstanceId": 1,
        "GithubInstance": {
            "Id": 1,
            "Name": "trellix",
            "Domain": "github.trellix.com",
            "SshCredentialId": "ssh-cred",
            "TokenCredentialId": "token-cred",
            "CloneUrl": "git@{0}:{1}/{2}.git",
            "UseProxy": False,
        },
        "Url": "https://jenkins/orbit/radar/build",
    }


# --------------------------------------------------------------------------- #
# radar_list_jobs
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_list_jobs_happy_path_and_caches(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        route = router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(return_value=httpx.Response(200, json=[_job_row(), _job_row(job_id=12)]))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            r1 = await radar_list_jobs(client, ListJobsInput(product_id=33))
            r2 = await radar_list_jobs(client, ListJobsInput(product_id=33))
        assert len(r1.jobs) == 2
        assert r1.jobs[0].id == 11
        assert r1.jobs[0].repo_owner == "trellix-utilities"
        assert r1.jobs[0].github_instance is not None
        assert r1.jobs[0].github_instance.name == "trellix"
        # Cache: 2 calls but 1 round-trip.
        assert route.call_count == 1
        assert r2.jobs[0].id == 11


# --------------------------------------------------------------------------- #
# radar_get_job
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_job_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobByJobId",
            params={"id": "11"},
        ).mock(return_value=httpx.Response(200, json=_job_row()))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            job = await radar_get_job(client, GetJobInput(id=11))
        assert job.id == 11
        assert job.repo_name == "orbit-validation"


@pytest.mark.asyncio
async def test_get_job_404_raises_not_found(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobByJobId",
            params={"id": "9999"},
        ).mock(return_value=httpx.Response(404, text="missing"))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_job(client, GetJobInput(id=9999))


# --------------------------------------------------------------------------- #
# radar_get_job_branches
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_job_branches_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(
            f"{QA}/api/JobTriggerConfig/GetJobBranches",
            params={"id": "11"},
        ).mock(return_value=httpx.Response(200, json=["main", "release/4.19"]))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_get_job_branches(client, GetJobBranchesInput(id=11))
        assert result.branches == ["main", "release/4.19"]


# --------------------------------------------------------------------------- #
# radar_search_jobs
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_search_jobs_matches_by_default_fields(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(
            return_value=httpx.Response(
                200,
                json=[
                    _job_row(job_id=1, repo_name="radar-backend"),
                    _job_row(job_id=2, repo_name="orbit-validation"),
                    _job_row(job_id=3, repo_name="something-else"),
                ],
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_search_jobs(
                client,
                SearchJobsInput(pattern="orbit|radar-back", product_id=33),
            )
        assert sorted(j.id for j in result.jobs) == [1, 2]


@pytest.mark.asyncio
async def test_search_jobs_invalid_regex_raises(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _client(QA, http, "/tmp/never.log")
        with pytest.raises(RadarValidationError):
            await radar_search_jobs(
                client,
                SearchJobsInput(pattern="(unclosed", product_id=33),
            )


@pytest.mark.asyncio
async def test_search_jobs_unknown_field_raises(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _client(QA, http, "/tmp/never.log")
        with pytest.raises(RadarValidationError):
            await radar_search_jobs(
                client,
                SearchJobsInput(
                    pattern=".",
                    product_id=33,
                    fields=["not_a_real_field"],
                ),
            )


# --------------------------------------------------------------------------- #
# radar_create_job
# --------------------------------------------------------------------------- #


def _create_args() -> CreateJobInput:
    return CreateJobInput(
        component_config_id=22,
        name="my-job",
        type="mb pipeline",
        scm_provider="github",
        scm_script_path="Jenkinsfile",
        scm_discovery="branches",
        scm_includes="*",
        repo_name="orbit-validation",
        repo_owner="trellix-utilities",
        github_instance_id=1,
    )


@pytest.mark.asyncio
async def test_create_job_on_qa_no_confirm_required(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        route = router.post(f"{QA}/api/BuildSystemJob/Create").mock(
            return_value=httpx.Response(200, json={"Id": 77, "JenkinsUrl": "https://j/x"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_create_job(client, _create_args())
        assert out.id == 77
        assert out.jenkins_url == "https://j/x"
        assert route.call_count == 1


@pytest.mark.asyncio
async def test_create_job_on_prod_without_confirm_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        target = router.post(f"{PROD}/api/BuildSystemJob/Create").mock(
            return_value=httpx.Response(200, json={"Id": 77, "JenkinsUrl": "https://j/x"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_create_job(client, _create_args())
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_create_job_on_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        router.post(f"{PROD}/api/BuildSystemJob/Create").mock(
            return_value=httpx.Response(200, json={"Id": 77, "JenkinsUrl": "https://j/x"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            out = await radar_create_job(
                client, _create_args(), confirm_prod_write=True,
            )
        assert out.id == 77
        body = tmp_audit.read_text(encoding="utf-8")
        assert '"tool_name":"radar_create_job"' in body
        assert '"confirm_prod_write":true' in body


# --------------------------------------------------------------------------- #
# radar_update_job
# --------------------------------------------------------------------------- #


def _update_args() -> UpdateJobInput:
    base = _create_args().model_dump()
    return UpdateJobInput(id=11, **base)


@pytest.mark.asyncio
async def test_update_job_on_qa_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.post(f"{QA}/api/BuildSystemJob/Update").mock(
            return_value=httpx.Response(200, json={"JenkinsUrl": "https://j/x"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_update_job(client, _update_args())
        assert out.jenkins_url == "https://j/x"


@pytest.mark.asyncio
async def test_update_job_on_prod_without_confirm_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        target = router.post(f"{PROD}/api/BuildSystemJob/Update").mock(
            return_value=httpx.Response(200, json={"JenkinsUrl": "https://j/x"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_update_job(client, _update_args())
        assert target.call_count == 0


# --------------------------------------------------------------------------- #
# radar_delete_job
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_delete_job_on_qa_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.post(f"{QA}/api/BuildSystemJob/Delete").mock(
            return_value=httpx.Response(
                200, json={"Message": "Deleted job and 2 trigger configs"},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_delete_job(client, DeleteJobInput(id=11))
        assert out.message and "Deleted" in out.message


@pytest.mark.asyncio
async def test_delete_job_on_prod_without_confirm_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        target = router.post(f"{PROD}/api/BuildSystemJob/Delete").mock(
            return_value=httpx.Response(200, json={"Message": "ok"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_delete_job(client, DeleteJobInput(id=11))
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_delete_job_on_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        router.post(f"{PROD}/api/BuildSystemJob/Delete").mock(
            return_value=httpx.Response(200, json={"Message": "ok"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            out = await radar_delete_job(
                client, DeleteJobInput(id=11), confirm_prod_write=True,
            )
        assert out.message == "ok"
