"""Tests for the Wave-C composite tools.

Pattern mirrors ``test_buildsystem_jobs_tools.py`` - we hand-build a
RadarClient targeting a respx-mocked Radar so each test pins exactly the
endpoints it cares about.

Coverage per tool:
  * radar_resolve_jenkinsfile - happy path + URL parse failure.
  * radar_find_build_for_jenkins_build - happy path + no-match returns None.
  * radar_get_full_build_picture - happy path with all sections + per-section
    404 leaves not_found=True without raising.
  * radar_enumerate_active_validation_surface - happy path (multi-product) +
    short-name filter narrows result.
  * radar_trigger_and_wait (WRITE):
      - QA immediate-success (terminal milestone on first poll).
      - QA timeout raises RadarServerError.
      - PROD no-confirm raises and does not trigger.
      - PROD with-confirm triggers + succeeds.
  * radar_full_release_audit - happy path + empty-product (no jobs) returns
    empty rows without error.
  * radar_find_first_failed_step - happy path + no-failure returns None.
  * radar_list_recent_failures - happy path filters by time + component.
  * radar_dependency_consumers - happy path + 404 endpoint returns empty list.
  * radar_create_full_job (WRITE):
      - QA happy path creates Component + ComponentConfig + Job.
      - PROD no-confirm raises and does not call any create endpoint.
      - PROD with-confirm succeeds.
"""

from __future__ import annotations

from typing import Any

import httpx
import pytest
import respx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import (
    RadarProdWriteRequiresConfirmation,
    RadarServerError,
    RadarValidationError,
)
from radar_mcp.schemas.composite import (
    CreateFullJobInput,
    DependencyConsumersInput,
    EnumerateValidationSurfaceInput,
    FindBuildForJenkinsBuildInput,
    FindFirstFailedStepInput,
    FullBuildPictureInput,
    FullReleaseAuditInput,
    ListRecentFailuresInput,
    ResolveJenkinsfileInput,
    TriggerAndWaitInput,
)
from radar_mcp.tools.composite_tools import (
    radar_create_full_job,
    radar_dependency_consumers,
    radar_enumerate_active_validation_surface,
    radar_find_build_for_jenkins_build,
    radar_find_first_failed_step,
    radar_full_release_audit,
    radar_get_full_build_picture,
    radar_list_recent_failures,
    radar_resolve_jenkinsfile,
    radar_trigger_and_wait,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
PROD = "https://radar.orbit.corp.entsec.com:8080/v1"

JENKINS_HOST = "jenkins-orbit.corp.entsec.com"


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


def _product_row(
    *,
    product_id: int = 33,
    short_name: str = "orbit",
    active: bool = True,
) -> dict[str, Any]:
    return {
        "Id": product_id,
        "ShortName": short_name,
        "FullName": short_name.title(),
        "Active": active,
    }


def _server_row(
    *,
    product_id: int = 33,
    short_name: str = "orbit",
    url: str = f"https://{JENKINS_HOST}/orbit/",
) -> dict[str, Any]:
    return {
        "Id": product_id,
        "ServerId": product_id,
        "ProductId": product_id,
        "ProductShortName": short_name,
        "Status": "Ready",
        "Url": url,
        "Active": True,
    }


def _job_row(
    *,
    job_id: int = 11,
    name: str = "build",
    product_id: int = 33,
    component_short_name: str = "radar",
    repo_owner: str = "trellix-utilities",
    repo_name: str = "orbit-validation",
    script_path: str = "Jenkinsfile",
    type_: str = "mb pipeline",
    url: str | None = None,
) -> dict[str, Any]:
    final_url = (
        url
        if url is not None
        else f"https://{JENKINS_HOST}/job/orbit/job/{component_short_name}/job/{name}/"
    )
    return {
        "Id": job_id,
        "Name": name,
        "Type": type_,
        "ScmProvider": "github",
        "ScmDiscovery": "branches",
        "ScmIncludes": "*",
        "ScmScriptPath": script_path,
        "BranchBuildStrategy": "Default",
        "RepoName": repo_name,
        "RepoOwner": repo_owner,
        "Active": True,
        "ProductId": product_id,
        "ProductShortName": "orbit",
        "ComponentConfigId": 22,
        "ComponentConfigShortName": component_short_name,
        "GithubInstanceId": 1,
        "GithubInstance": {
            "Id": 1,
            "Name": "trellix",
            "Domain": "github.trellix.com",
            "CloneUrl": "git@{0}:{1}/{2}.git",
            "UseProxy": False,
        },
        "Url": final_url,
    }


def _build_record_row(
    *,
    build_record_id: int = 555,
    build_number: int = 42,
    component_name: str = "radar",
    milestone: str = "BUILD PASSED",
) -> dict[str, Any]:
    return {
        "BuildRecordId": build_record_id,
        "ComponentName": component_name,
        "ComponentVersion": "1.0",
        "BuildNumber": build_number,
        "BuildMilestoneName": milestone,
        "TimeStamp": "2026-06-09T12:00:00Z",
        "BuildUrl": f"https://{JENKINS_HOST}/job/orbit/job/{component_name}/job/build/{build_number}/",
    }


# =========================================================================== #
# 1. radar_resolve_jenkinsfile
# =========================================================================== #


@pytest.mark.asyncio
async def test_resolve_jenkinsfile_happy_path(tmp_audit) -> None:
    url = f"https://{JENKINS_HOST}/job/orbit/job/radar/job/build/42/"
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Product/Servers").mock(
            return_value=httpx.Response(200, json=[_server_row()]),
        )
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=[_product_row()]),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(return_value=httpx.Response(200, json=[_job_row()]))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_resolve_jenkinsfile(
                client, ResolveJenkinsfileInput(jenkins_url=url),
            )
    assert out.matched is True
    assert out.product_id == 33
    assert out.product_short_name == "orbit"
    assert out.job_id == 11
    assert out.repo_name == "orbit-validation"
    assert out.scm_script_path == "Jenkinsfile"
    assert out.build_number == 42
    assert out.ghe_blob_url is not None
    assert "github.trellix.com" in out.ghe_blob_url


@pytest.mark.asyncio
async def test_resolve_jenkinsfile_invalid_url_raises(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _client(QA, http, tmp_audit)
        with pytest.raises(RadarValidationError):
            await radar_resolve_jenkinsfile(
                client, ResolveJenkinsfileInput(jenkins_url="not-a-url"),
            )


# =========================================================================== #
# 2. radar_find_build_for_jenkins_build
# =========================================================================== #


@pytest.mark.asyncio
async def test_find_build_for_jenkins_build_happy_path(tmp_audit) -> None:
    url = f"https://{JENKINS_HOST}/job/orbit/job/radar/job/build/"
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Product/Servers").mock(
            return_value=httpx.Response(200, json=[_server_row()]),
        )
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=[_product_row()]),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(return_value=httpx.Response(200, json=[_job_row()]))
        # Wave-D fix: client now POSTs build/GetBuildsForComponent and unwraps
        # the {Builds, Columns, Count} response.
        router.post(f"{QA}/api/build/GetBuildsForComponent").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Builds": [
                        _build_record_row(build_record_id=999, build_number=41),
                        _build_record_row(build_record_id=555, build_number=42),
                    ],
                    "Columns": [],
                    "Count": 2,
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_find_build_for_jenkins_build(
                client,
                FindBuildForJenkinsBuildInput(jenkins_url=url, build_number=42),
            )
    assert out.record is not None
    assert out.record.build_record_id == 555
    assert out.job_id == 11


@pytest.mark.asyncio
async def test_find_build_for_jenkins_build_no_match_returns_none(tmp_audit) -> None:
    url = f"https://{JENKINS_HOST}/job/orbit/job/radar/job/build/"
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Product/Servers").mock(
            return_value=httpx.Response(200, json=[_server_row()]),
        )
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=[_product_row()]),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(return_value=httpx.Response(200, json=[_job_row()]))
        router.post(f"{QA}/api/build/GetBuildsForComponent").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Builds": [
                        _build_record_row(build_record_id=999, build_number=41),
                    ],
                    "Columns": [],
                    "Count": 1,
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_find_build_for_jenkins_build(
                client,
                FindBuildForJenkinsBuildInput(jenkins_url=url, build_number=42),
            )
    assert out.record is None
    assert out.job_id == 11


# =========================================================================== #
# 3. radar_get_full_build_picture
# =========================================================================== #


@pytest.mark.asyncio
async def test_full_build_picture_happy_path(tmp_audit) -> None:
    brid = 555
    # Wave-D fix: query param is `BuildRecordId` (PascalCase + trailing lowercase d),
    # AVScan fields read directly off BuildRecord, /Build/Get and
    # /Artifacts/Artifacts are no longer called, /Bom/Bom replaced by
    # /Bom/BuildDependencyTable.
    qp = {"BuildRecordId": str(brid)}
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Build/BuildRecord", params=qp).mock(
            return_value=httpx.Response(
                200,
                json={
                    "BuildRecordID": brid,
                    "BuildNumber": 1,
                    "ComponentName": "radar",
                    "BuildMilestone": "BUILD PASSED",
                    "ArtifactoryURL": "https://artifactory/foo",
                    "ArtifactsRoot": "radar/main",
                    "AVScanStatus": "Successful",
                    "AvScanError": None,
                    "BuildSteps": [
                        {"StepName": "Checkout", "StepResult": "SUCCESS"},
                        {"StepName": "Build", "StepResult": "SUCCESS"},
                    ],
                },
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable", params=qp).mock(
            return_value=httpx.Response(
                200,
                json={
                    "ArtifactoryDependencies": [],
                    "EcmDependencies": [],
                    "OrbitDependencies": [],
                    "UpstreamOrbitDependencies": [],
                    "GitCheckouts": [],
                },
            ),
        )
        router.get(f"{QA}/api/Test/TestResults", params=qp).mock(
            return_value=httpx.Response(200, json=[]),
        )
        router.get(f"{QA}/api/Coverity/CoverityResults", params=qp).mock(
            return_value=httpx.Response(200, json=[]),
        )
        router.get(f"{QA}/api/CodeCoverage/CodeCoverageResults", params=qp).mock(
            return_value=httpx.Response(200, json=[]),
        )
        router.get(f"{QA}/api/QwietAi/Scans", params=qp).mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_get_full_build_picture(
                client, FullBuildPictureInput(build_record_id=brid),
            )
    assert out.build_record is not None
    assert out.build_record.build_record_id == brid
    assert out.bom is not None
    # BuildDependencyTable does not have a BomLocked field; that signal is no
    # longer reachable. We assert structural presence instead.
    assert len(out.steps) == 2
    assert out.avscan is not None
    assert out.avscan.status == "Successful"
    assert out.avscan.artifactory_url == "https://artifactory/foo"
    assert out.artifacts is not None
    assert out.artifacts.artifactory is not None
    assert out.fetch_errors == {}


@pytest.mark.asyncio
async def test_full_build_picture_partial_404(tmp_audit) -> None:
    brid = 555
    qp = {"BuildRecordId": str(brid)}
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Build/BuildRecord", params=qp).mock(
            return_value=httpx.Response(
                200, json={"BuildRecordID": brid, "BuildMilestone": "BUILD PASSED"},
            ),
        )
        # Every other endpoint 404s.
        for path in (
            "/api/Bom/BuildDependencyTable",
            "/api/Test/TestResults",
            "/api/Coverity/CoverityResults",
            "/api/CodeCoverage/CodeCoverageResults",
            "/api/QwietAi/Scans",
        ):
            router.get(f"{QA}{path}", params=qp).mock(
                return_value=httpx.Response(404, text="not found"),
            )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_get_full_build_picture(
                client, FullBuildPictureInput(build_record_id=brid),
            )
    # Build record populated, others None / not_found=True; no fetch errors.
    assert out.build_record is not None
    assert out.bom is None
    # AVScan is now derived from BuildRecord directly - present even if fields
    # are None.
    assert out.avscan is not None
    assert out.fetch_errors == {}


# =========================================================================== #
# 4. radar_enumerate_active_validation_surface
# =========================================================================== #


@pytest.mark.asyncio
async def test_enumerate_validation_surface_two_products(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(
                200,
                json=[
                    _product_row(product_id=33, short_name="orbit"),
                    _product_row(product_id=44, short_name="proteto"),
                ],
            ),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(
            return_value=httpx.Response(
                200, json=[_job_row(job_id=1), _job_row(job_id=2, name="qa")],
            ),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "44"},
        ).mock(return_value=httpx.Response(200, json=[_job_row(job_id=3, product_id=44)]))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_enumerate_active_validation_surface(
                client, EnumerateValidationSurfaceInput(),
            )
    assert out.products_scanned == 2
    assert len(out.rows) == 3
    assert {r.job_id for r in out.rows} == {1, 2, 3}


@pytest.mark.asyncio
async def test_enumerate_validation_surface_short_name_filter(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(
                200,
                json=[
                    _product_row(product_id=33, short_name="orbit"),
                    _product_row(product_id=44, short_name="proteto"),
                ],
            ),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(return_value=httpx.Response(200, json=[_job_row(job_id=1)]))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_enumerate_active_validation_surface(
                client,
                EnumerateValidationSurfaceInput(product_short_names=["orbit"]),
            )
    assert out.products_scanned == 1
    assert [r.job_id for r in out.rows] == [1]


# =========================================================================== #
# 5. radar_trigger_and_wait (WRITE)
# =========================================================================== #


def _trigger_args() -> TriggerAndWaitInput:
    return TriggerAndWaitInput(
        job_id=11,
        params={"FOO": "bar"},
        timeout_sec=5,
        poll_interval_sec=1,
    )


def _stub_trigger_lookups(router: respx.MockRouter, base: str) -> None:
    """Common stubs: products + jobs cache so the tool can find the job's
    product short name + component short name."""
    router.get(f"{base}/api/Product/GetAllProducts").mock(
        return_value=httpx.Response(200, json=[_product_row()]),
    )
    router.get(
        f"{base}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
        params={"productId": "33"},
    ).mock(return_value=httpx.Response(200, json=[_job_row(job_id=11)]))


@pytest.mark.asyncio
async def test_trigger_and_wait_qa_immediate_success(tmp_audit) -> None:
    # Wave-D fix: webhook trigger now uses query-string params (no JSON body);
    # polling uses POST build/GetBuildsForComponent.
    with respx.mock() as router:
        _stub_auth(router, QA)
        _stub_trigger_lookups(router, QA)
        router.post(f"{QA}/api/BuildSystemJob/WebhookJobTrigger").mock(
            return_value=httpx.Response(
                200, json={"BuildNumber": 42},
            ),
        )
        router.post(f"{QA}/api/build/GetBuildsForComponent").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Builds": [
                        {
                            "BuildRecordID": 555,
                            "BuildMilestone": "BUILD PASSED",
                            "BuildNumber": 42,
                        },
                    ],
                    "Columns": [],
                    "Count": 1,
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_trigger_and_wait(client, _trigger_args())
    assert out.triggered is True
    assert out.final_status == "BUILD PASSED"
    assert out.build_record is not None
    assert out.build_record.build_record_id == 555


@pytest.mark.asyncio
async def test_trigger_and_wait_webhook_uses_query_params(tmp_audit) -> None:
    """Wave-D regression: the webhook trigger must be a query-string POST
    (matching radar-client's webhook URL), NOT a path-parameter POST with a
    JSON body."""
    with respx.mock() as router:
        _stub_auth(router, QA)
        _stub_trigger_lookups(router, QA)
        target = router.post(f"{QA}/api/BuildSystemJob/WebhookJobTrigger").mock(
            return_value=httpx.Response(200, json={"BuildNumber": 1}),
        )
        router.post(f"{QA}/api/build/GetBuildsForComponent").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Builds": [
                        {
                            "BuildRecordID": 1,
                            "BuildMilestone": "BUILD PASSED",
                            "BuildNumber": 1,
                        },
                    ],
                    "Columns": [],
                    "Count": 1,
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            await radar_trigger_and_wait(
                client,
                TriggerAndWaitInput(
                    job_id=11,
                    params={"FOO": "bar"},
                    branch="main",
                    timeout_sec=5,
                    poll_interval_sec=1,
                ),
            )
        called = target.calls.last.request
        # jobId / branch / params must be on the query string, not the body.
        qs = called.url.query.decode("utf-8")
        assert "jobId=11" in qs
        assert "branch=main" in qs
        assert "FOO=bar" in qs
        # The original path-parameter form (/11) must not appear.
        assert "/WebhookJobTrigger/11" not in str(called.url)
        # No JSON body on the request.
        assert called.content in (b"", b"null")


@pytest.mark.asyncio
async def test_trigger_and_wait_qa_timeout_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        _stub_trigger_lookups(router, QA)
        router.post(f"{QA}/api/BuildSystemJob/WebhookJobTrigger").mock(
            return_value=httpx.Response(200, json={}),
        )
        # Always return a non-terminal milestone.
        router.post(f"{QA}/api/build/GetBuildsForComponent").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Builds": [
                        {"BuildRecordID": 1, "BuildMilestone": "BUILDING"},
                    ],
                    "Columns": [],
                    "Count": 1,
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarServerError):
                await radar_trigger_and_wait(
                    client,
                    TriggerAndWaitInput(job_id=11, timeout_sec=1, poll_interval_sec=1),
                )


@pytest.mark.asyncio
async def test_trigger_and_wait_prod_no_confirm_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        target = router.post(f"{PROD}/api/BuildSystemJob/WebhookJobTrigger").mock(
            return_value=httpx.Response(200, json={}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_trigger_and_wait(client, _trigger_args())
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_trigger_and_wait_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        _stub_trigger_lookups(router, PROD)
        router.post(f"{PROD}/api/BuildSystemJob/WebhookJobTrigger").mock(
            return_value=httpx.Response(200, json={}),
        )
        router.post(f"{PROD}/api/build/GetBuildsForComponent").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Builds": [
                        {"BuildRecordID": 555, "BuildMilestone": "BUILD PASSED"},
                    ],
                    "Columns": [],
                    "Count": 1,
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            out = await radar_trigger_and_wait(
                client, _trigger_args(), confirm_prod_write=True,
            )
    assert out.triggered is True
    assert out.final_status == "BUILD PASSED"


# =========================================================================== #
# 6. radar_full_release_audit
# =========================================================================== #


@pytest.mark.asyncio
async def test_full_release_audit_happy_path(tmp_audit) -> None:
    # Wave-D fix: latest-build now POSTs build/GetBuildsForComponent and
    # /Bom/Bom is replaced by /Bom/BuildDependencyTable. bom_locked is no
    # longer derivable from the dependency table.
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=[_product_row()]),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(return_value=httpx.Response(200, json=[_job_row(job_id=11)]))
        router.post(f"{QA}/api/build/GetBuildsForComponent").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Builds": [_build_record_row()],
                    "Columns": [],
                    "Count": 1,
                },
            ),
        )
        router.get(f"{QA}/api/Test/TestResults").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {
                        "TestRecordId": 1,
                        "TestSuites": [
                            {
                                "TestSuiteName": "BVT",
                                "TestCaseResults": [
                                    {"Name": "t1", "Result": "Passed"},
                                    {"Name": "t2", "Result": "Failed"},
                                ],
                            },
                        ],
                    },
                ],
            ),
        )
        router.get(f"{QA}/api/Coverity/CoverityResults").mock(
            return_value=httpx.Response(
                200, json=[{"OutstandingDefects": 3}],
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(
                200,
                json={
                    "OrbitDependencies": [{"DependencyBuildRecordId": 1}],
                    "UpstreamOrbitDependencies": [],
                    "ArtifactoryDependencies": [],
                    "EcmDependencies": [],
                    "GitCheckouts": [],
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_full_release_audit(
                client, FullReleaseAuditInput(product_id=33),
            )
    assert out.jobs_scanned == 1
    assert len(out.rows) == 1
    row = out.rows[0]
    assert row.latest_build_record_id == 555
    assert row.test_passed == 1
    assert row.test_failed == 1
    assert row.outstanding_coverity_defects == 3
    # bom_locked is no longer derivable from BuildDependencyTable; has_bom
    # is the new signal (True when any dependency category is populated).
    assert row.has_bom is True
    assert row.bom_locked is False


@pytest.mark.asyncio
async def test_full_release_audit_no_jobs(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=[_product_row()]),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(return_value=httpx.Response(200, json=[]))
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_full_release_audit(
                client, FullReleaseAuditInput(product_id=33),
            )
    assert out.jobs_scanned == 0
    assert out.rows == []


# =========================================================================== #
# 7. radar_find_first_failed_step
# =========================================================================== #


@pytest.mark.asyncio
async def test_find_first_failed_step_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(
                200,
                json={
                    "BuildRecordID": 555,
                    "BuildSteps": [
                        {"StepName": "Checkout", "StepResult": "PASSED"},
                        {"StepName": "Build", "StepResult": "FAILED"},
                        {"StepName": "Test", "StepResult": "SKIPPED"},
                    ],
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_find_first_failed_step(
                client, FindFirstFailedStepInput(build_record_id=555),
            )
    assert out.total_steps == 3
    assert out.first_failed is not None
    assert out.first_failed.index == 1
    assert out.first_failed.step.step_name == "Build"


@pytest.mark.asyncio
async def test_find_first_failed_step_no_failure(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(
                200,
                json={
                    "BuildRecordID": 555,
                    "BuildSteps": [
                        {"StepName": "Checkout", "StepResult": "PASSED"},
                    ],
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_find_first_failed_step(
                client, FindFirstFailedStepInput(build_record_id=555),
            )
    assert out.first_failed is None
    assert out.total_steps == 1


# =========================================================================== #
# 8. radar_list_recent_failures
# =========================================================================== #


@pytest.mark.asyncio
async def test_list_recent_failures_happy_path(tmp_audit) -> None:
    # Wave-D fix: iterates per-component using POST build/GetBuildsForComponent
    # with a BuildMilestone=BUILD FAILED filter, rather than a fabricated
    # global /Build/BuildRecords endpoint.
    from datetime import datetime, timezone

    recent_ts = datetime.now(tz=timezone.utc).isoformat()
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Product/GetAllProducts").mock(
            return_value=httpx.Response(200, json=[_product_row()]),
        )
        router.get(
            f"{QA}/api/BuildSystemJob/GetBuildSystemJobsByProductId",
            params={"productId": "33"},
        ).mock(return_value=httpx.Response(200, json=[_job_row()]))
        # One POST per component-on-product (the test product has only the
        # "radar" component).
        router.post(f"{QA}/api/build/GetBuildsForComponent").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Builds": [
                        {
                            "BuildRecordId": 555,
                            "ComponentName": "radar",
                            "BuildNumber": 42,
                            "TimeStamp": recent_ts,
                            "BuildMilestoneName": "BUILD FAILED",
                        },
                    ],
                    "Columns": [],
                    "Count": 1,
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_list_recent_failures(
                client,
                ListRecentFailuresInput(product_id=33, since_hours=24),
            )
    assert len(out.failures) == 1
    assert out.failures[0].build_record_id == 555
    assert out.failures[0].job_name == "build"


# =========================================================================== #
# 9. radar_dependency_consumers
# =========================================================================== #


@pytest.mark.asyncio
async def test_dependency_consumers_happy_path(tmp_audit) -> None:
    # Wave-D fix: now uses /Bom/BuildDependencyTable and pulls
    # OrbitDependencies (downstream) - matches radar-client's
    # fetchDependenciesEpic + Downstream.tsx route.
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(
                200,
                json={
                    "OrbitDependencies": [
                        {
                            "DependencyBuildRecordId": 600,
                            "ComponentLongName": "downstream",
                            "ComponentVersion": "1.0",
                            "BuildNumber": "7",
                            "BuildMilestone": "BUILD PASSED",
                            "ProductLongName": "Orbit",
                            "TimeStamp": "2026-06-09T12:00:00Z",
                            "Type": "Default",
                            "Link": "/build/600",
                        },
                    ],
                    "UpstreamOrbitDependencies": [
                        {
                            "DependencyBuildRecordId": 999,
                            "ComponentLongName": "upstream-not-a-consumer",
                            "BuildNumber": "1",
                            "BuildMilestone": "BUILD PASSED",
                        },
                    ],
                    "ArtifactoryDependencies": [],
                    "EcmDependencies": [],
                    "GitCheckouts": [],
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_dependency_consumers(
                client, DependencyConsumersInput(build_record_id=555),
            )
    # Only the OrbitDependencies (downstream) entries become consumers; the
    # UpstreamOrbitDependencies row must NOT appear.
    assert len(out.consumers) == 1
    assert out.consumers[0].build_record_id == 600
    assert out.consumers[0].component_name == "downstream"
    assert out.consumers[0].build_number == 7
    assert out.endpoint_used.endswith("/BuildDependencyTable")


@pytest.mark.asyncio
async def test_dependency_consumers_endpoint_404_returns_empty(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(404, text="missing"),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_dependency_consumers(
                client, DependencyConsumersInput(build_record_id=555),
            )
    assert out.consumers == []


# =========================================================================== #
# 10. radar_create_full_job (WRITE)
# =========================================================================== #


def _create_full_job_args() -> CreateFullJobInput:
    return CreateFullJobInput(
        product_id=33,
        component_name="Radar",
        component_short_name="radar",
        job_name="build",
        repo_owner="trellix-utilities",
        repo_name="orbit-validation",
        scm_script_path="Jenkinsfile",
        branch_strategy="mb",
        github_instance_id=1,
    )


def _stub_create_full_job_lookups(router: respx.MockRouter, base: str) -> None:
    """Common stubs: empty component list, empty config list (so both are created)."""
    router.get(
        f"{base}/api/Component/GetComponentsByProductId",
        params={"productId": "33"},
    ).mock(return_value=httpx.Response(200, json=[]))
    router.get(
        f"{base}/api/Component/GetComponentConfigsByProductId",
        params={"productId": "33"},
    ).mock(return_value=httpx.Response(200, json=[]))
    router.post(f"{base}/api/Component/Create").mock(
        return_value=httpx.Response(200, json={"Id": 100}),
    )
    router.post(f"{base}/api/Component/CreateConfig").mock(
        return_value=httpx.Response(200, json={"Id": 200}),
    )


@pytest.mark.asyncio
async def test_create_full_job_qa_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, QA)
        _stub_create_full_job_lookups(router, QA)
        create_job = router.post(f"{QA}/api/BuildSystemJob/Create").mock(
            return_value=httpx.Response(
                200, json={"Id": 999, "JenkinsUrl": "https://j/x"},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_create_full_job(client, _create_full_job_args())
    assert out.component_id == 100
    assert out.component_created is True
    assert out.component_config_id == 200
    assert out.component_config_created is True
    assert out.job_id == 999
    assert out.jenkins_url == "https://j/x"
    assert out.error is None
    assert create_job.call_count == 1


@pytest.mark.asyncio
async def test_create_full_job_prod_no_confirm_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        # Mark all create endpoints so we can verify they were NOT called.
        comp = router.post(f"{PROD}/api/Component/Create").mock(
            return_value=httpx.Response(200, json={"Id": 100}),
        )
        cc = router.post(f"{PROD}/api/Component/CreateConfig").mock(
            return_value=httpx.Response(200, json={"Id": 200}),
        )
        job = router.post(f"{PROD}/api/BuildSystemJob/Create").mock(
            return_value=httpx.Response(200, json={"Id": 999}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_create_full_job(client, _create_full_job_args())
        assert comp.call_count == 0
        assert cc.call_count == 0
        assert job.call_count == 0


@pytest.mark.asyncio
async def test_create_full_job_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _stub_auth(router, PROD)
        _stub_create_full_job_lookups(router, PROD)
        router.post(f"{PROD}/api/BuildSystemJob/Create").mock(
            return_value=httpx.Response(
                200, json={"Id": 999, "JenkinsUrl": "https://j/x"},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            out = await radar_create_full_job(
                client, _create_full_job_args(), confirm_prod_write=True,
            )
    assert out.job_id == 999
    assert out.error is None
    body = tmp_audit.read_text(encoding="utf-8")
    assert '"tool_name":"radar_create_full_job"' in body
    assert '"confirm_prod_write":true' in body
