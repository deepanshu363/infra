"""Tests for the Test / AVScan / Defect / Coverage / Security domain tools.

Each read tool gets at minimum:
  * happy-path: 200 returns a populated pydantic model.
  * 404-path: returns the wrapper with ``not_found=True``, never raises.

The composite ``radar_get_full_quality_summary`` is tested for:
  * full success path with realistic per-section fixtures.
  * mixed 404 + success path (partial dossier).
  * any_failures flag derived correctly from av status, failed tests,
    and Coverity outstanding defects.

Mock payloads use the EXACT field casing radar-client confirms (see
src/test/mocks/build.ts): ``URL`` (all caps) on Coverity/Coverage/TestRecord;
``Url`` (PascalCase) on QwietAi/Artifacts; ``OutstandingDefectsFound`` (not
``OutstandingDefects``); ``AVScanStatus`` (all caps) on BuildRecord; ``SourceCode``
nested object (not ``SourceCodeId``).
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
from radar_mcp.schemas.tests import BuildRecordIdInput
from radar_mcp.tools.tests_tools import (
    radar_get_avscan_results,
    radar_get_code_coverage,
    radar_get_defects,
    radar_get_full_quality_summary,
    radar_get_security_scan,
    radar_get_test_results,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"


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
        return_value=httpx.Response(
            200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
        ),
    )


# --------------------------------------------------------------------------- #
# radar_get_test_results
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_test_results_happy(tmp_audit) -> None:
    payload = [
        {
            "TestRecordId": 11,
            "BuildRecordId": 5,
            "TestType": "BVT",
            "Platform": "win64",
            "Architecture": "x86_64",
            # radar-client mock uses URL (all caps) for TestRecord, see
            # src/test/mocks/build.ts:666.
            "URL": "https://j/123",
            "Result": "PASSED",
            "TestSuites": [
                {
                    "TestSuiteId": 99,
                    "TestRecordId": 11,
                    "TestSuiteName": "suite-a",
                    "Result": "Passed",
                    "Passed": 2,
                    "Pending": 0,
                    "Failed": 0,
                    "Skipped": 0,
                    "TotalTests": 2,
                    "TotalNumberOfTests": 2,
                    "TestCaseResults": [
                        {"TestResultId": 1, "Name": "tc1", "Result": "PASSED"},
                        {"TestResultId": 2, "Name": "tc2", "Result": "PASSED"},
                    ],
                },
            ],
        },
    ]
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Test/TestResults").mock(
            return_value=httpx.Response(200, json=payload),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_test_results(
                client, BuildRecordIdInput(build_record_id=5),
            )
    assert out.build_record_id == 5
    assert out.not_found is False
    assert len(out.records) == 1
    assert out.records[0].test_record_id == 11
    # Regression: TestRecord.url MUST resolve from the all-caps `URL` key the
    # server actually sends. Before the fix this was silently None.
    assert out.records[0].url == "https://j/123"
    assert out.records[0].test_suites[0].test_case_results[0].name == "tc1"
    # Suite-level counts now typed (Passed/Pending/Failed/Skipped/TotalTests).
    assert out.records[0].test_suites[0].passed == 2
    assert out.records[0].test_suites[0].total_tests == 2
    assert out.records[0].test_suites[0].result == "Passed"


@pytest.mark.asyncio
async def test_get_test_results_404(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Test/TestResults").mock(
            return_value=httpx.Response(404, json={"Error": "no results"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_test_results(
                client, BuildRecordIdInput(build_record_id=999),
            )
    assert out.not_found is True
    assert out.records == []


# --------------------------------------------------------------------------- #
# radar_get_avscan_results
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_avscan_results_happy(tmp_audit) -> None:
    # BuildRecord shape per radar-client mock src/test/mocks/build.ts:77-132.
    build_payload = {
        "BuildRecordID": 7,
        "AVScanStatus": "Successful",
        "AvScanError": None,
        "AvScanDatVersion": "10000",
        "ArtifactoryURL": "https://artifactory/build-record",
        "ArtifactsRoot": "build-record-root",
    }
    artifacts_payload = {
        "Url": "https://artifactory/x",
        "Root": "root",
        "Artifacts": [
            {"Id": 1, "Path": "a.zip", "Checksum": "deadbeef"},
            {"Id": 2, "Path": "b.zip", "Checksum": "cafef00d"},
        ],
    }
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=build_payload),
        )
        router.get(f"{QA}/api/Artifacts/Artifacts").mock(
            return_value=httpx.Response(200, json=artifacts_payload),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_avscan_results(
                client, BuildRecordIdInput(build_record_id=7),
            )
    assert out.not_found is False
    # Regression: status reads from `AVScanStatus` (all caps) per BuildRecord.
    assert out.status == "Successful"
    assert out.dat_version == "10000"
    # BuildRecord ArtifactoryURL is preferred over the ScannedArtifactsDto Url.
    assert out.artifactory_url == "https://artifactory/build-record"
    assert out.artifactory_root == "build-record-root"
    assert len(out.artifacts) == 2
    assert out.artifacts[0].path == "a.zip"


@pytest.mark.asyncio
async def test_get_avscan_results_build_404(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(404, json={"Error": "no build"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_avscan_results(
                client, BuildRecordIdInput(build_record_id=999),
            )
    assert out.not_found is True
    assert out.status is None
    assert out.artifacts == []


@pytest.mark.asyncio
async def test_get_avscan_results_artifacts_404_ok(tmp_audit) -> None:
    """Build exists, artifacts list 404s -> still returns build-derived fields."""
    build_payload = {
        "BuildRecordID": 8,
        "AVScanStatus": "Submitted",
        "AvScanError": None,
        "AvScanDatVersion": None,
        "ArtifactoryURL": "https://artifactory/only-from-build",
        "ArtifactsRoot": "br-root",
    }
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=build_payload),
        )
        router.get(f"{QA}/api/Artifacts/Artifacts").mock(
            return_value=httpx.Response(404, json={"Error": "no artifacts"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_avscan_results(
                client, BuildRecordIdInput(build_record_id=8),
            )
    assert out.not_found is False
    assert out.status == "Submitted"
    assert out.artifactory_url == "https://artifactory/only-from-build"
    assert out.artifactory_root == "br-root"
    assert out.artifacts == []


@pytest.mark.asyncio
async def test_get_avscan_results_artifacts_url_fallback(tmp_audit) -> None:
    """If BuildRecord lacks ArtifactoryURL, fall back to ScannedArtifactsDto Url."""
    build_payload = {
        "BuildRecordID": 9,
        "AVScanStatus": "Successful",
    }
    artifacts_payload = {
        "Url": "https://artifactory/fallback",
        "Root": "fb-root",
        "Artifacts": [],
    }
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(200, json=build_payload),
        )
        router.get(f"{QA}/api/Artifacts/Artifacts").mock(
            return_value=httpx.Response(200, json=artifacts_payload),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_avscan_results(
                client, BuildRecordIdInput(build_record_id=9),
            )
    assert out.artifactory_url == "https://artifactory/fallback"
    assert out.artifactory_root == "fb-root"


# --------------------------------------------------------------------------- #
# radar_get_defects
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_defects_happy(tmp_audit) -> None:
    # Coverity wire shape per radar-client mock src/test/mocks/build.ts:468-502:
    # `OutstandingDefectsFound` (not `OutstandingDefects`), `URL` (all caps).
    payload = [
        {
            "CoverityResultId": 1,
            "BuildRecordId": 10,
            "FilesAnalyzed": 100,
            "OutstandingDefectsFound": 3,
            "NewDefectsFound": 1,
            "URL": "https://coverity.example/1",
            "BuildTarget": "Default",
            "DefectsList": [
                {"Cid": 555, "Severity": "High", "File": "x.c", "Type": "MISSING_RETURN"},
            ],
        },
        {
            "CoverityResultId": 2,
            "BuildRecordId": 10,
            "OutstandingDefectsFound": 5,
            "NewDefectsFound": 2,
            "URL": "https://coverity.example/2",
            "BuildTarget": "Linux",
        },
    ]
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Coverity/CoverityResults").mock(
            return_value=httpx.Response(200, json=payload),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_defects(
                client, BuildRecordIdInput(build_record_id=10),
            )
    assert out.not_found is False
    assert len(out.coverity_results) == 2
    # Regression: this was always 0 before the OutstandingDefectsFound alias fix.
    assert out.total_outstanding_coverity_defects == 8
    assert out.total_new_coverity_defects == 3
    # Regression: URL (all caps) now resolves through the URL alias.
    assert out.coverity_results[0].url == "https://coverity.example/1"
    assert out.coverity_results[0].defects_list[0].cid == 555


@pytest.mark.asyncio
async def test_get_defects_tolerates_legacy_field_names(tmp_audit) -> None:
    """Defense-in-depth: a server still sending old `OutstandingDefects`/`Url` works."""
    payload = [
        {
            "CoverityResultId": 1,
            "BuildRecordId": 11,
            "OutstandingDefects": 7,
            "NewDefectsFound": 2,
            "Url": "https://coverity.legacy/1",
        },
    ]
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Coverity/CoverityResults").mock(
            return_value=httpx.Response(200, json=payload),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_defects(
                client, BuildRecordIdInput(build_record_id=11),
            )
    assert out.total_outstanding_coverity_defects == 7
    assert out.coverity_results[0].url == "https://coverity.legacy/1"


@pytest.mark.asyncio
async def test_get_defects_404(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Coverity/CoverityResults").mock(
            return_value=httpx.Response(404, json={"Error": "no coverity"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_defects(
                client, BuildRecordIdInput(build_record_id=999),
            )
    assert out.not_found is True
    assert out.coverity_results == []
    assert out.total_outstanding_coverity_defects == 0


# --------------------------------------------------------------------------- #
# radar_get_code_coverage
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_code_coverage_happy(tmp_audit) -> None:
    # Coverage wire shape per radar-client mock src/test/mocks/build.ts:453-466:
    # field is `URL` (all caps), not `Url`.
    payload = [
        {
            "CodeCoverageResultId": 1,
            "BuildRecordId": 5,
            "FunctionCoverage": 87.5,
            "UncoveredFunctions": 10,
            "DecisionCoverage": 71.2,
            "UncoveredDecision": 22,
            "CoverageType": "Unit",
            "CoverageTool": "Cobertura",
            "CoverageToolVersion": "1.2.3",
            "URL": "https://coverage.example/1",
        },
    ]
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/CodeCoverage/CodeCoverageResults").mock(
            return_value=httpx.Response(200, json=payload),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_code_coverage(
                client, BuildRecordIdInput(build_record_id=5),
            )
    assert out.not_found is False
    assert len(out.results) == 1
    assert out.results[0].function_coverage == 87.5
    assert out.results[0].coverage_tool == "Cobertura"
    # Regression: URL alias now picks up the all-caps key.
    assert out.results[0].url == "https://coverage.example/1"


@pytest.mark.asyncio
async def test_get_code_coverage_404(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/CodeCoverage/CodeCoverageResults").mock(
            return_value=httpx.Response(404, json={"Error": "no coverage"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_code_coverage(
                client, BuildRecordIdInput(build_record_id=999),
            )
    assert out.not_found is True
    assert out.results == []


# --------------------------------------------------------------------------- #
# radar_get_security_scan
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_get_security_scan_happy(tmp_audit) -> None:
    # Qwiet wire shape per radar-client mock src/test/mocks/build.ts:522-547:
    # SourceCode is a NESTED object (or null) - not a flat SourceCodeId.
    payload = [
        {
            "Id": 42,
            "AppName": "orbit-component",
            "Branch": "main",
            "Timestamp": "2026-01-01T00:00:00Z",
            "Location": "scan-loc",
            "BuildRecordId": 5,
            "SourceCode": {
                "GithubInstanceName": "ghe.example",
                "Id": 999,
                "Hash": "abcdef0123",
                "Path": "owner/repo",
                "Url": "https://ghe.example/owner/repo",
            },
            "Url": "https://app.shiftleft.io/apps/orbit-component/summary?scan=42",
        },
        {
            "Id": 43,
            "AppName": "orbit-other",
            "Branch": "dev",
            "Timestamp": "2026-01-02T00:00:00Z",
            "Location": "scan-loc-2",
            "BuildRecordId": 5,
            "SourceCode": None,
            "Url": "https://app.shiftleft.io/apps/orbit-other/summary?scan=43",
        },
    ]
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/QwietAi/Scans").mock(
            return_value=httpx.Response(200, json=payload),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_security_scan(
                client, BuildRecordIdInput(build_record_id=5),
            )
    assert out.not_found is False
    assert len(out.scans) == 2
    assert out.scans[0].app_name == "orbit-component"
    assert "shiftleft.io" in (out.scans[0].url or "")
    # Regression: nested SourceCode now parsed correctly.
    assert out.scans[0].source_code is not None
    assert out.scans[0].source_code.id == 999
    assert out.scans[0].source_code.hash == "abcdef0123"
    assert out.scans[0].source_code.github_instance_name == "ghe.example"
    # Null SourceCode tolerated.
    assert out.scans[1].source_code is None


@pytest.mark.asyncio
async def test_get_security_scan_404(tmp_audit) -> None:
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/QwietAi/Scans").mock(
            return_value=httpx.Response(404, json={"Error": "no scans"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            out = await radar_get_security_scan(
                client, BuildRecordIdInput(build_record_id=999),
            )
    assert out.not_found is True
    assert out.scans == []


# --------------------------------------------------------------------------- #
# radar_get_full_quality_summary
# --------------------------------------------------------------------------- #


@pytest.mark.asyncio
async def test_full_quality_summary_clean(tmp_audit) -> None:
    """All sections succeed, no failures - any_failures stays False."""
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Test/TestResults").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {
                        "TestRecordId": 1,
                        "BuildRecordId": 5,
                        "TestType": "BVT",
                        "Result": "PASSED",
                        "URL": "https://t/1",
                        "TestSuites": [
                            {
                                "TestSuiteId": 1,
                                "TestRecordId": 1,
                                "TestSuiteName": "s",
                                "Result": "Passed",
                                "TotalNumberOfTests": 1,
                                "TestCaseResults": [
                                    {"TestResultId": 1, "Name": "tc", "Result": "PASSED"},
                                ],
                            },
                        ],
                    },
                ],
            ),
        )
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(
                200,
                json={
                    "BuildRecordID": 5,
                    "AVScanStatus": "Successful",
                    "AvScanError": None,
                    "AvScanDatVersion": "10000",
                    "ArtifactoryURL": "https://artifactory/clean",
                    "ArtifactsRoot": "clean-root",
                },
            ),
        )
        router.get(f"{QA}/api/Artifacts/Artifacts").mock(
            return_value=httpx.Response(
                200, json={"Url": "https://x", "Root": "/r", "Artifacts": []},
            ),
        )
        router.get(f"{QA}/api/Coverity/CoverityResults").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {
                        "CoverityResultId": 1,
                        "BuildRecordId": 5,
                        "OutstandingDefectsFound": 0,
                        "NewDefectsFound": 0,
                        "URL": "https://coverity/clean",
                    },
                ],
            ),
        )
        router.get(f"{QA}/api/CodeCoverage/CodeCoverageResults").mock(
            return_value=httpx.Response(200, json=[]),
        )
        router.get(f"{QA}/api/QwietAi/Scans").mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            summary = await radar_get_full_quality_summary(
                client, BuildRecordIdInput(build_record_id=5),
            )

    assert summary.build_record_id == 5
    assert summary.any_failures is False
    assert summary.tests.not_found is False
    assert summary.av_scan.status == "Successful"
    assert summary.av_scan.artifactory_url == "https://artifactory/clean"
    assert summary.defects.total_outstanding_coverity_defects == 0
    assert summary.fetch_errors == {}


@pytest.mark.asyncio
async def test_full_quality_summary_failures_detected(tmp_audit) -> None:
    """A failed test + a failed AV scan + outstanding defects all flip any_failures.

    This is the regression test for the previously-broken composite: before the
    fixes, the AV (Build/Get -> 404) and Coverity (OutstandingDefects mis-alias)
    signals were silently dropped, so any_failures only flipped on the test
    record. We now verify all three independently flip it.
    """
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Test/TestResults").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {
                        "TestRecordId": 1,
                        "BuildRecordId": 5,
                        "TestType": "BVT",
                        "Result": "FAILED",
                        "URL": "https://t/1",
                        "TestSuites": [],
                    },
                ],
            ),
        )
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(
                200,
                json={
                    "BuildRecordID": 5,
                    "AVScanStatus": "Failed",
                    "AvScanError": "scanner crashed",
                    "AvScanDatVersion": None,
                    "ArtifactoryURL": "https://artifactory/failed",
                    "ArtifactsRoot": "fail-root",
                },
            ),
        )
        router.get(f"{QA}/api/Artifacts/Artifacts").mock(
            return_value=httpx.Response(404, json={"Error": "none"}),
        )
        router.get(f"{QA}/api/Coverity/CoverityResults").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {
                        "CoverityResultId": 1,
                        "BuildRecordId": 5,
                        "OutstandingDefectsFound": 4,
                        "NewDefectsFound": 1,
                        "URL": "https://coverity/fail",
                    },
                ],
            ),
        )
        router.get(f"{QA}/api/CodeCoverage/CodeCoverageResults").mock(
            return_value=httpx.Response(404, json={"Error": "none"}),
        )
        router.get(f"{QA}/api/QwietAi/Scans").mock(
            return_value=httpx.Response(404, json={"Error": "none"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            summary = await radar_get_full_quality_summary(
                client, BuildRecordIdInput(build_record_id=5),
            )

    assert summary.any_failures is True
    assert summary.av_scan.status == "Failed"
    assert summary.coverage.not_found is True
    assert summary.security.not_found is True
    assert summary.defects.total_outstanding_coverity_defects == 4


@pytest.mark.asyncio
async def test_full_quality_summary_coverity_alone_flips_any_failures(tmp_audit) -> None:
    """Regression: Coverity outstanding defects ALONE must flip any_failures.

    Before the OutstandingDefectsFound alias fix this scenario returned
    any_failures=False because total_outstanding_coverity_defects was 0 (the
    OutstandingDefects alias silently missed the OutstandingDefectsFound key).
    """
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Test/TestResults").mock(
            return_value=httpx.Response(200, json=[]),
        )
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(
                200,
                json={
                    "BuildRecordID": 5,
                    "AVScanStatus": "Successful",
                },
            ),
        )
        router.get(f"{QA}/api/Artifacts/Artifacts").mock(
            return_value=httpx.Response(404, json={"Error": "none"}),
        )
        router.get(f"{QA}/api/Coverity/CoverityResults").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {
                        "CoverityResultId": 1,
                        "BuildRecordId": 5,
                        "OutstandingDefectsFound": 12,
                        "NewDefectsFound": 0,
                    },
                ],
            ),
        )
        router.get(f"{QA}/api/CodeCoverage/CodeCoverageResults").mock(
            return_value=httpx.Response(200, json=[]),
        )
        router.get(f"{QA}/api/QwietAi/Scans").mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            summary = await radar_get_full_quality_summary(
                client, BuildRecordIdInput(build_record_id=5),
            )

    assert summary.defects.total_outstanding_coverity_defects == 12
    assert summary.any_failures is True


@pytest.mark.asyncio
async def test_full_quality_summary_section_5xx_captured(tmp_audit) -> None:
    """A 5xx on one section -> fetch_errors records it, other sections still populate."""
    with respx.mock() as router:
        _mock_auth(router)
        router.get(f"{QA}/api/Test/TestResults").mock(
            return_value=httpx.Response(200, json=[]),
        )
        router.get(f"{QA}/api/Build/BuildRecord").mock(
            return_value=httpx.Response(404, json={"Error": "no build"}),
        )
        # Coverity returns a hard 500 (after retries) - tenacity retries on 502/503/504,
        # but a plain 500 is mapped straight to RadarServerError.
        router.get(f"{QA}/api/Coverity/CoverityResults").mock(
            return_value=httpx.Response(500, json={"Error": "boom"}),
        )
        router.get(f"{QA}/api/CodeCoverage/CodeCoverageResults").mock(
            return_value=httpx.Response(200, json=[]),
        )
        router.get(f"{QA}/api/QwietAi/Scans").mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(http, tmp_audit)
            summary = await radar_get_full_quality_summary(
                client, BuildRecordIdInput(build_record_id=5),
            )

    assert "defects" in summary.fetch_errors
    assert summary.defects.not_found is True
    assert summary.av_scan.not_found is True  # build 404 -> not_found
    assert summary.tests.not_found is False
