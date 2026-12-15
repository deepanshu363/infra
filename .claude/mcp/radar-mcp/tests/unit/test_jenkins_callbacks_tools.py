"""Tests for the Jenkins-simulation tools (jenkins_callbacks_tools).

One test per tool minimum, with the PROD/QA guard matrix per the universal
rules:
    - read tools: 404 -> RadarNotFoundError
    - write tools: PROD-no-confirm -> RadarProdWriteRequiresConfirmation
    - write tools: PROD-with-confirm -> success
    - write tools: QA -> success
"""

from __future__ import annotations

import importlib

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

# Hyphenated module name -> importlib.
_tools = importlib.import_module("radar_mcp.tools.jenkins_callbacks_tools")
_schemas = importlib.import_module("radar_mcp.schemas.jenkins_callbacks")

radar_create_build_record = _tools.radar_create_build_record
radar_update_build_status = _tools.radar_update_build_status
radar_add_build_step = _tools.radar_add_build_step
radar_post_bom_dependency = _tools.radar_post_bom_dependency
radar_webhook_trigger_job = _tools.radar_webhook_trigger_job

CreateBuildRecordInput = _schemas.CreateBuildRecordInput
UpdateBuildStatusInput = _schemas.UpdateBuildStatusInput
AddBuildStepInput = _schemas.AddBuildStepInput
PostBomDependencyInput = _schemas.PostBomDependencyInput
WebhookTriggerJobInput = _schemas.WebhookTriggerJobInput


QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
PROD = "https://radar.orbit.corp.entsec.com:8080/v1"


def _client(base_url: str, http: httpx.AsyncClient, audit_path) -> RadarClient:
    """Build a wired-up RadarClient pointing at base_url, sharing http."""
    cfg = RadarConfig(
        base_url=base_url,
        user="svc",
        password="pw",  # type: ignore[arg-type]
        audit_log_path=audit_path,
    )
    auth = AuthManager(cfg, http)
    return RadarClient(cfg, auth, RadarCache(), AuditLogger(cfg), http_client=http)


def _mock_auth(router: respx.MockRouter, base: str) -> None:
    """Standard auth route mock."""
    router.post(f"{base}/api/Membership/AuthenticateService").mock(
        return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
    )


# --------------------------------------------------------------------------- #
# radar_create_build_record
# --------------------------------------------------------------------------- #


def _valid_create_input(**overrides) -> CreateBuildRecordInput:
    base = {
        "product_name": "ENS",
        "component_name": "ens-windows",
        "component_version": "10.8.0",
        "build_number": 1234,
        "build_milestone": "BUILD PASSED",
        "build_url": "http://example/build/1",
        "build_result": "SUCCESS",
        "build_system_name": "jenkins",
        "build_system_version": "2.426",
        "original_identifier": "orig-1",
    }
    base.update(overrides)
    return CreateBuildRecordInput.model_validate(base)


@pytest.mark.asyncio
async def test_create_build_record_qa_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.post(f"{QA}/api/Build/Create").mock(
            return_value=httpx.Response(
                200,
                json={"BuildRecordID": 42, "BuildNumber": 1234, "PackageNumber": None},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_create_build_record(client, _valid_create_input())
            assert result.build_record_id == 42
            assert result.build_number == 1234


@pytest.mark.asyncio
async def test_create_build_record_prod_no_confirm_blocks(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        target = router.post(f"{PROD}/api/Build/Create").mock(
            return_value=httpx.Response(
                200, json={"BuildRecordID": 1, "BuildNumber": 1},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_create_build_record(client, _valid_create_input())
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_create_build_record_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        router.post(f"{PROD}/api/Build/Create").mock(
            return_value=httpx.Response(
                200,
                json={"BuildRecordID": 7, "BuildNumber": 1, "PackageNumber": 1},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            result = await radar_create_build_record(
                client, _valid_create_input(confirm_prod_write=True),
            )
            assert result.build_record_id == 7
            assert result.package_number == 1


# --------------------------------------------------------------------------- #
# radar_update_build_status
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_update_build_status_qa_204(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.post(f"{QA}/api/Build/BuildResult").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_update_build_status(
                client,
                UpdateBuildStatusInput(
                    build_record_id=99, build_result="SUCCESS",
                ),
            )
            assert result.ok is True
            assert result.build_record_id == 99


@pytest.mark.asyncio
async def test_update_build_status_prod_no_confirm_blocks(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        target = router.post(f"{PROD}/api/Build/BuildResult").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_update_build_status(
                    client,
                    UpdateBuildStatusInput(
                        build_record_id=99, build_result="FAILURE",
                    ),
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_update_build_status_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        router.post(f"{PROD}/api/Build/BuildResult").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            result = await radar_update_build_status(
                client,
                UpdateBuildStatusInput(
                    build_record_id=99,
                    build_result="SUCCESS",
                    confirm_prod_write=True,
                ),
            )
            assert result.ok is True


@pytest.mark.asyncio
async def test_update_build_status_404_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.post(f"{QA}/api/Build/BuildResult").mock(
            return_value=httpx.Response(404, json={"Error": "not found"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_update_build_status(
                    client,
                    UpdateBuildStatusInput(
                        build_record_id=9999, build_result="SUCCESS",
                    ),
                )


# --------------------------------------------------------------------------- #
# radar_add_build_step
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_add_build_step_qa_204(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.post(f"{QA}/api/Build/BuildStep").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_add_build_step(
                client,
                AddBuildStepInput(
                    build_record_id=12, step_name="Compile", step_result="Pass",
                ),
            )
            assert result.ok is True
            assert result.step_name == "Compile"


@pytest.mark.asyncio
async def test_add_build_step_prod_no_confirm_blocks(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        target = router.post(f"{PROD}/api/Build/BuildStep").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_add_build_step(
                    client,
                    AddBuildStepInput(
                        build_record_id=12,
                        step_name="Compile",
                        step_result="Pass",
                    ),
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_add_build_step_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        router.post(f"{PROD}/api/Build/BuildStep").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            result = await radar_add_build_step(
                client,
                AddBuildStepInput(
                    build_record_id=12,
                    step_name="Test",
                    step_result="Pass",
                    confirm_prod_write=True,
                ),
            )
            assert result.ok is True


# --------------------------------------------------------------------------- #
# radar_post_bom_dependency
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_post_bom_dependency_code_export_qa(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.post(f"{QA}/api/Bom/CodeExport").mock(
            return_value=httpx.Response(
                200,
                json={"SourceCodeId": 7, "ScmCommit": "abc"},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_post_bom_dependency(
                client,
                PostBomDependencyInput(
                    type="CodeExport",
                    payload={
                        "BuildRecordId": 1,
                        "BomType": "BomComponentBuild",
                        "ScmType": "git",
                        "ScmCommit": "abc",
                        "ScmUrl": "https://github.example/o/r.git",
                    },
                ),
            )
            assert result.type == "CodeExport"
            assert result.path == "/api/Bom/CodeExport"
            assert result.response == {"SourceCodeId": 7, "ScmCommit": "abc"}


@pytest.mark.asyncio
async def test_post_bom_dependency_missing_keys_raises_validation(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        # Should never reach Radar -- validation fires before write_guard's audit
        # call too, but the audit-log impact is unrelated here.
        target = router.post(f"{QA}/api/Bom/OrbitDependency").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarValidationError):
                await radar_post_bom_dependency(
                    client,
                    PostBomDependencyInput(
                        type="OrbitDependency",
                        payload={"BuildRecordId": 1},  # missing BomType + dep id
                    ),
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_post_bom_dependency_prod_no_confirm_blocks(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        target = router.post(f"{PROD}/api/Bom/OrbitDependency").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_post_bom_dependency(
                    client,
                    PostBomDependencyInput(
                        type="OrbitDependency",
                        payload={
                            "BuildRecordId": 1,
                            "BomType": "BomComponentBuild",
                            "DependencyBuildRecordId": 7,
                        },
                    ),
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_post_bom_dependency_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        router.post(f"{PROD}/api/Bom/SymbolTransaction").mock(
            return_value=httpx.Response(204),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            result = await radar_post_bom_dependency(
                client,
                PostBomDependencyInput(
                    type="SymbolTransaction",
                    payload={"BuildRecordId": 1, "TransactionId": "txn-xyz"},
                    confirm_prod_write=True,
                ),
            )
            assert result.type == "SymbolTransaction"
            assert result.path == "/api/Bom/SymbolTransaction"


# --------------------------------------------------------------------------- #
# radar_webhook_trigger_job
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_webhook_trigger_job_qa_happy(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, QA)
        router.post(f"{QA}/api/BuildSystemJob/WebhookJobTrigger").mock(
            return_value=httpx.Response(
                200,
                json={
                    "JobUrl": "https://jenkins/job/x/123/",
                    "orbitGUID": "guid-1",
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            result = await radar_webhook_trigger_job(
                client,
                WebhookTriggerJobInput(job_id=5, branch="main"),
            )
            assert result.job_url == "https://jenkins/job/x/123/"
            assert result.orbit_guid == "guid-1"


@pytest.mark.asyncio
async def test_webhook_trigger_job_prod_no_confirm_blocks(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        target = router.post(
            f"{PROD}/api/BuildSystemJob/WebhookJobTrigger",
        ).mock(
            return_value=httpx.Response(200, json={"JobUrl": "u", "orbitGUID": "g"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdWriteRequiresConfirmation):
                await radar_webhook_trigger_job(
                    client,
                    WebhookTriggerJobInput(job_id=5, branch="main"),
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_webhook_trigger_job_prod_with_confirm_succeeds(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router, PROD)
        router.post(
            f"{PROD}/api/BuildSystemJob/WebhookJobTrigger",
        ).mock(
            return_value=httpx.Response(
                200,
                json={"JobUrl": "https://j/build/1", "orbitGUID": "g-2"},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            result = await radar_webhook_trigger_job(
                client,
                WebhookTriggerJobInput(
                    job_id=5,
                    branch="release/4.19",
                    parameters={"extra": "val"},
                    confirm_prod_write=True,
                ),
            )
            assert result.orbit_guid == "g-2"
