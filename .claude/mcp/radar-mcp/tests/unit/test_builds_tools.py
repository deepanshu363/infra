"""Tests for the BuildRecord read-side tools.

Wire payloads in these tests mirror the actual radar-backend DTOs
(``BuildRecordDto``, ``BuildRecordWithComponentAndMilestoneDto``, ``JobDto``).
Casing matches the C# property names verbatim (backend's PropertyNamingPolicy
is null). Notably: ``BuildRecordID``, ``BuildURL``, ``ArtifactoryURL``,
``ProductID``, ``ComponentID``, ``AVScanStatus``, ``Timestamp`` (capital T on
BuildRecord), ``TimeStamp`` (capital S on BuildSteps and on the list DTO).
"""

from __future__ import annotations

from datetime import datetime, timedelta, timezone

import httpx
import pytest
import respx

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarNotFoundError, RadarValidationError
from radar_mcp.schemas.builds import (
    ExtractBuildRecordIdInput,
    GetBuildArtifactsInput,
    GetBuildRecordInput,
    GetBuildStepsInput,
    GetLatestBuildForJobInput,
    ListBuildRecordsInput,
)
from radar_mcp.tools.builds_tools import (
    radar_extract_build_record_id_from_console,
    radar_get_build_artifacts,
    radar_get_build_record,
    radar_get_build_steps,
    radar_get_latest_build_for_job,
    radar_list_build_records,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"


# --------------------------------------------------------------------------- #
# Sample payloads - match the radar-backend BuildRecordDto exactly
# (Models/Output/Build/BuildRecordDto.cs)
# --------------------------------------------------------------------------- #


_BUILD_RECORD_PAYLOAD = {
    "BuildRecordID": 680191,
    "BuildSystem": "Jenkins",
    "BuildSystemVersion": "2.401",
    "ProductID": 12,
    "ComponentID": 33,
    "ComponentName": "radar-be",
    "ComponentVersion": "1.2.3",
    "BuildNumber": 42,
    "Type": "Build",
    "PackageNumber": None,
    "PackageType": "",
    "BuildSystemNumber": 100,
    "BuildMilestone": "BUILD PASSED",
    "PromotionState": 5,
    "Branch": "main",
    "Timestamp": "2026-06-01T00:00:00Z",
    "RadarBuildURL": "https://radar/.../680191",
    "BuildURL": "https://jenkins-qa.orbit/.../42",
    "ArtifactoryURL": "https://artifactory/.../42",
    "ArtifactoryBuildURL": "https://artifactory/.../build/42",
    "ArtifactoryServer": "artifactory.trellix.com",
    "ArtifactoryServerCredentialId": "art-cred",
    "ArtifactsRoot": "components/radar-be/42",
    "BuildArtifactFileshare": {
        "FullPath": "\\\\fileserver\\share\\radar-be\\42",
        "Server": "fileserver",
        "RelativePath": "share\\radar-be\\42",
    },
    "BuildResult": "SUCCESS",
    "BuildComment": "",
    "BugTrackingProjectName": "PDSBUIL",
    "BugTrackingProjectVersion": "",
    "BugTrackingComponents": "",
    "OpenProjectDefects": 0,
    "BuildSteps": [
        {"BuildStepId": 1, "BuildRecordId": 680191, "StepName": "checkout", "StepResult": "Pass", "TimeStamp": "2026-06-01T00:00:01Z"},
        {"BuildStepId": 2, "BuildRecordId": 680191, "StepName": "compile", "StepResult": "Pass", "TimeStamp": "2026-06-01T00:00:02Z"},
        {"BuildStepId": 3, "BuildRecordId": 680191, "StepName": "test", "StepResult": "Pass", "TimeStamp": "2026-06-01T00:00:03Z"},
    ],
    "KickOffComment": "manual",
    "UserInfo": "deepanshu",
    "RetainPermanently": 0,
    "WhitelistingStatus": "approved",
    "BuildSystemJobName": "build-radar-be",
    "AVScanStatus": "successful",
    "AvScanError": "",
    "AvScanDatVersion": "10.0.0",
    "isRetainable": True,
    "S3Copied": True,
    "GUID": "abc-123",
}


# BuildRecord that ONLY has a fileshare (no artifactory) - exercises the
# previously-broken {FullPath} extraction path.
_BUILD_RECORD_FILESHARE_ONLY_PAYLOAD = {
    "BuildRecordID": 680200,
    "ComponentName": "radar-be",
    "ComponentVersion": "1.2.3",
    "BuildNumber": 99,
    "BuildArtifactFileshare": {
        # Mirrors the radar-client mock shape (test/mocks/build.ts) - the UI
        # only models FullPath, so this case is the one most likely to be hit
        # by the backend when Server/RelativePath aren't populated.
        "FullPath": "\\\\fileserver\\share\\radar-be\\99",
    },
}


# BuildRecordWithComponentAndMilestoneDto shape - what /Build/BuildRecords and
# /Build/GetLatestPromotedBuilds return. Uses BuildRecordID (ALLCAPS), BuildURL
# (ALLCAPS), ArtifactoryURL (ALLCAPS), TimeStamp (capital S), ProductID,
# ComponentID.
_BUILD_RECORDS_LIST_PAYLOAD = [
    {
        "BuildRecordID": 680191,
        "ProductID": 12,
        "ComponentID": 33,
        "ComponentName": "radar-be",
        "ComponentVersion": "1.2.3",
        "BuildNumber": 42,
        "BuildMilestoneName": "BUILD PASSED",
        "BuildMilestoneId": 7,
        "PromotionState": 5,
        "TimeStamp": "2026-06-01T00:00:00Z",
        "BuildURL": "https://jenkins-qa/.../42",
        "ArtifactoryURL": "https://artifactory/.../42",
        "BuildResult": "SUCCESS",
        "S3Copied": 1,
    },
    {
        "BuildRecordID": 680190,
        "ProductID": 12,
        "ComponentID": 33,
        "ComponentName": "radar-be",
        "ComponentVersion": "1.2.3",
        "BuildNumber": 41,
        "BuildMilestoneName": "BUILD FAILED",
        "BuildMilestoneId": 8,
        "PromotionState": 0,
        "TimeStamp": "2026-05-31T23:00:00Z",
        "BuildURL": "https://jenkins-qa/.../41",
        "BuildResult": "FAILED",
        "S3Copied": 0,
    },
]


# JobDto shape - what /BuildSystemJob/GetBuildSystemJobByJobId returns.
# Component identity comes from ``ComponentConfigShortName`` (NOT
# ``ComponentName``); see RadarBackend/Models/Output/Job/JobDto.cs.
_BUILD_SYSTEM_JOB_PAYLOAD = {
    "Id": 555,
    "Name": "build-radar-be",
    "Type": "freestyle",
    "Active": True,
    "ProductId": 12,
    "ProductShortName": "proteto",
    "ProductLongName": "ProTeTo",
    "ComponentConfigId": 99,
    "ComponentConfigShortName": "radar-be",
    "ComponentConfigLongName": "Radar Backend",
    "Url": "https://jenkins-qa/job/proteto/job/radar-be/job/build-radar-be/",
}


# --------------------------------------------------------------------------- #
# Fixture helpers
# --------------------------------------------------------------------------- #


def _client(http: httpx.AsyncClient, audit_path) -> RadarClient:
    cfg = RadarConfig(
        base_url=QA,
        user="svc",
        password="pw",  # type: ignore[arg-type]
        audit_log_path=audit_path,
    )
    auth = AuthManager(cfg, http)
    return RadarClient(cfg, auth, RadarCache(), AuditLogger(cfg), http_client=http)


def _mock_auth(router: respx.MockRouter) -> None:
    router.post(f"{QA}/api/Membership/AuthenticateService").mock(
        return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
    )


# --------------------------------------------------------------------------- #
# radar_get_build_record
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_build_record_by_id_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORD_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_build_record(
                client,
                GetBuildRecordInput(build_record_id=680191),
            )
            assert result.build_record_id == 680191
            assert result.component_name == "radar-be"
            assert result.build_milestone == "BUILD PASSED"
            # Critical: previously-broken aliases. These must populate
            # because the wire keys are ALLCAPS (ArtifactoryURL, BuildURL,
            # AVScanStatus, ComponentID, ProductID).
            assert result.artifactory_url == "https://artifactory/.../42"
            assert result.build_url == "https://jenkins-qa.orbit/.../42"
            assert result.av_scan_status == "successful"
            assert result.component_id == 33
            assert result.product_id == 12
            # New fields that the MCP previously dropped.
            assert result.build_system == "Jenkins"
            assert result.kick_off_comment == "manual"
            assert result.user_info == "deepanshu"
            assert result.artifactory_server == "artifactory.trellix.com"
            assert result.is_retainable is True
            assert result.guid == "abc-123"


@pytest.mark.asyncio
async def test_get_build_record_by_id_sends_pascal_case_query(tmp_audit) -> None:
    """radar-client uses 'BuildRecordId=N' (PascalCase) per fetchRecordEpic.ts."""
    with respx.mock() as router:
        _mock_auth(router)
        route = router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORD_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            await radar_get_build_record(
                client,
                GetBuildRecordInput(build_record_id=680191),
            )
            qs = dict(route.calls.last.request.url.params)
            assert qs.get("BuildRecordId") == "680191"


@pytest.mark.asyncio
async def test_get_build_record_by_component_tuple(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        route = router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORD_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_build_record(
                client,
                GetBuildRecordInput(
                    component_name="radar-be",
                    component_version="1.2.3",
                    build_number=42,
                ),
            )
            assert result.build_record_id == 680191
            # Ensure the lookup-form query string went out.
            assert route.called
            qs = dict(route.calls.last.request.url.params)
            assert qs.get("componentName") == "radar-be"
            assert qs.get("buildNumber") == "42"


@pytest.mark.asyncio
async def test_get_build_record_requires_one_lookup_form(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _client(http, tmp_audit)
        with pytest.raises(RadarValidationError):
            await radar_get_build_record(client, GetBuildRecordInput())


@pytest.mark.asyncio
async def test_get_build_record_404_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(404, json={"Error": "not found"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_build_record(
                    client,
                    GetBuildRecordInput(build_record_id=999_999),
                )


# --------------------------------------------------------------------------- #
# radar_list_build_records
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_list_build_records_by_component(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        route = router.get(f"{QA}/api/Build/BuildRecords").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORDS_LIST_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_list_build_records(
                client,
                ListBuildRecordsInput(component_name="radar-be", limit=10),
            )
            assert len(result.records) == 2
            # Critical: the list DTO uses BuildRecordID (ALLCAPS) per
            # BuildRecordWithComponentAndMilestoneDto.cs.
            assert result.records[0].build_record_id == 680191
            assert result.records[0].build_milestone_name == "BUILD PASSED"
            assert result.records[0].build_url == "https://jenkins-qa/.../42"
            assert result.records[0].artifactory_url == "https://artifactory/.../42"
            assert result.records[0].product_id == 12
            assert result.records[0].component_id == 33
            qs = dict(route.calls.last.request.url.params)
            assert qs.get("componentName") == "radar-be"


@pytest.mark.asyncio
async def test_list_build_records_with_version_filter(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        route = router.get(f"{QA}/api/Build/BuildRecords").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORDS_LIST_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            await radar_list_build_records(
                client,
                ListBuildRecordsInput(
                    component_name="radar-be",
                    component_version="1.2.3",
                ),
            )
            qs = dict(route.calls.last.request.url.params)
            assert qs.get("componentVersion") == "1.2.3"


@pytest.mark.asyncio
async def test_list_build_records_with_since_routes_to_latest_promoted(tmp_audit) -> None:
    since = (datetime.now(tz=timezone.utc) - timedelta(minutes=30)).isoformat()
    with respx.mock() as router:
        _mock_auth(router)
        promoted = router.get(f"{QA}/api/Build/GetLatestPromotedBuilds").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORDS_LIST_PAYLOAD),
        )
        # Should NOT be called when since is present.
        not_called = router.get(f"{QA}/api/Build/BuildRecords").mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_list_build_records(
                client,
                ListBuildRecordsInput(since=since),
            )
            assert len(result.records) == 2
            assert promoted.called
            assert not_called.call_count == 0


@pytest.mark.asyncio
async def test_list_build_records_bad_since_raises(tmp_audit) -> None:
    async with httpx.AsyncClient() as http:
        client = _client(http, tmp_audit)
        with pytest.raises(RadarValidationError):
            await radar_list_build_records(
                client,
                ListBuildRecordsInput(since="not-a-timestamp"),
            )


# --------------------------------------------------------------------------- #
# radar_get_build_steps
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_build_steps_extracts_from_record(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORD_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_build_steps(
                client,
                GetBuildStepsInput(build_record_id=680191),
            )
            assert result.build_record_id == 680191
            assert len(result.steps) == 3
            assert result.steps[0].step_name == "checkout"
            assert result.steps[0].step_result == "Pass"
            assert result.steps[0].timestamp == "2026-06-01T00:00:01Z"


@pytest.mark.asyncio
async def test_get_build_steps_404_raises(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(404, json={"Error": "nf"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_build_steps(
                    client,
                    GetBuildStepsInput(build_record_id=1),
                )


# --------------------------------------------------------------------------- #
# radar_get_build_artifacts
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_build_artifacts_returns_artifactory(tmp_audit) -> None:
    """Artifactory fields are flattened on the BuildRecord using ALLCAPS URL keys."""
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORD_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_build_artifacts(
                client,
                GetBuildArtifactsInput(build_record_id=680191),
            )
            assert result.artifactory is not None
            # Critical: these previously returned None because the MCP alias
            # was 'ArtifactoryUrl' (mixed case) while the wire is
            # 'ArtifactoryURL' (ALLCAPS).
            assert result.artifactory.artifactory_url == "https://artifactory/.../42"
            assert result.artifactory.artifactory_build_url == "https://artifactory/.../build/42"
            assert result.artifactory.artifactory_server == "artifactory.trellix.com"
            assert result.artifactory.artifacts_root == "components/radar-be/42"
            # Fileshare ALSO present in this payload (full record contains both).
            assert result.fileshare is not None
            assert result.fileshare.full_path == "\\\\fileserver\\share\\radar-be\\42"


@pytest.mark.asyncio
async def test_get_build_artifacts_fileshare_only_full_path_shape(tmp_audit) -> None:
    """Previously-broken path: BuildArtifactFileshare = {FullPath} (no Server/RelativePath).

    The radar-client mock (test/mocks/build.ts) shows this shape. The earlier
    MCP schema expected {Server, RelativePath} and would have produced a
    Fileshare object with both fields None. After the fix the FullPath
    populates and Server/RelativePath default to None.
    """
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORD_FILESHARE_ONLY_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_build_artifacts(
                client,
                GetBuildArtifactsInput(build_record_id=680200),
            )
            assert result.artifactory is None
            assert result.fileshare is not None
            assert result.fileshare.full_path == "\\\\fileserver\\share\\radar-be\\99"
            assert result.fileshare.server is None
            assert result.fileshare.relative_path is None


@pytest.mark.asyncio
async def test_get_build_artifacts_returns_none_when_neither(tmp_audit) -> None:
    minimal = {"BuildRecordID": 1, "ComponentName": "x", "BuildNumber": 1}
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=minimal),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_build_artifacts(
                client,
                GetBuildArtifactsInput(build_record_id=1),
            )
            assert result.artifactory is None
            assert result.fileshare is None


# --------------------------------------------------------------------------- #
# radar_get_latest_build_for_job
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_latest_build_for_job_happy_path(tmp_audit) -> None:
    """Critical fix: JobDto exposes the component as ComponentConfigShortName
    (per ``RadarBackend/Models/Output/Job/JobDto.cs``), NOT ``ComponentName``.
    Also the controller param is ``id`` (not ``jobId``) per line 485 of
    ``BuildSystemJobController.cs``.
    """
    with respx.mock() as router:
        _mock_auth(router)
        job_route = router.get(f"{QA}/api/BuildSystemJob/GetBuildSystemJobByJobId").mock(
            return_value=httpx.Response(200, json=_BUILD_SYSTEM_JOB_PAYLOAD),
        )
        builds_route = router.get(f"{QA}/api/Build/BuildRecords").mock(
            return_value=httpx.Response(200, json=_BUILD_RECORDS_LIST_PAYLOAD),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_latest_build_for_job(
                client,
                GetLatestBuildForJobInput(build_system_job_id=555),
            )
            assert result.build_system_job_id == 555
            assert result.record is not None
            assert result.record.build_record_id == 680191
            # First hop must use ``id`` param (not ``jobId``).
            job_qs = dict(job_route.calls.last.request.url.params)
            assert job_qs.get("id") == "555"
            # Second hop must use the resolved ComponentConfigShortName.
            builds_qs = dict(builds_route.calls.last.request.url.params)
            assert builds_qs.get("componentName") == "radar-be"


@pytest.mark.asyncio
async def test_get_latest_build_for_job_empty_returns_none(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/BuildSystemJob/GetBuildSystemJobByJobId").mock(
            return_value=httpx.Response(200, json=_BUILD_SYSTEM_JOB_PAYLOAD),
        )
        router.get(f"{QA}/api/Build/BuildRecords").mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            result = await radar_get_latest_build_for_job(
                client,
                GetLatestBuildForJobInput(build_system_job_id=555),
            )
            assert result.record is None


@pytest.mark.asyncio
async def test_get_latest_build_for_job_404_on_job(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/BuildSystemJob/GetBuildSystemJobByJobId").mock(
            return_value=httpx.Response(404, json={"Error": "nf"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_latest_build_for_job(
                    client,
                    GetLatestBuildForJobInput(build_system_job_id=42_424),
                )


# --------------------------------------------------------------------------- #
# radar_extract_build_record_id_from_console (pure utility)
# --------------------------------------------------------------------------- #


@pytest.mark.parametrize(
    ("console_text", "expected_id", "expected_pattern"),
    [
        ("[INFO] BuildRecordId=680191", 680191, "BuildRecordID-equals"),
        ("Got BuildRecordID: 680191 back", 680191, "BuildRecordID-equals"),
        ('{"BuildRecordID":680191}', 680191, "BuildRecordID-equals"),
        ('Response was {"BuildRecordID": 680191, "BuildNumber": 42}', 680191, "BuildRecordID-equals"),
        ("Stored build_record_id: 680191 in workspace", 680191, "build_record_id-snake"),
        ("buildrecordid=680191", 680191, "BuildRecordID-equals"),
    ],
)
def test_extract_build_record_id_matches_known_shapes(
    console_text: str,
    expected_id: int,
    expected_pattern: str,
) -> None:
    result = radar_extract_build_record_id_from_console(
        ExtractBuildRecordIdInput(console_text=console_text),
    )
    assert result.build_record_id == expected_id
    assert result.matched_pattern == expected_pattern


def test_extract_build_record_id_no_match_returns_none() -> None:
    result = radar_extract_build_record_id_from_console(
        ExtractBuildRecordIdInput(
            console_text="Nothing useful here - just a normal Jenkins log line.",
        ),
    )
    assert result.build_record_id is None
    assert result.matched_pattern is None


def test_extract_build_record_id_first_match_wins() -> None:
    # When multiple patterns match, the first found by .search() wins.
    text = (
        "Line one: build_record_id: 111\n"
        "Line two: BuildRecordId=222\n"
    )
    result = radar_extract_build_record_id_from_console(
        ExtractBuildRecordIdInput(console_text=text),
    )
    # The first pattern in the tuple is BuildRecordID-equals; .search returns
    # the earliest text match for that pattern, which is on line two (222).
    # The snake-case pattern wouldn't be tried because the first pattern
    # already matched.
    assert result.build_record_id == 222
    assert result.matched_pattern == "BuildRecordID-equals"
