"""Tests for the BOM (Bill of Materials) MCP tools.

All five BOM tools are read-only -- no write_guard, no PROD policy. So
the test matrix focuses on:

(a) happy path -> pydantic-shape parsing of the
    ``/Bom/BuildDependencyTable`` payload (the radar-client-aligned
    dependency aggregate)
(b) 404 path  -> radar_get_bom + radar_get_bom_summary tolerate
                 "no BOM yet"; radar_get_external_bom +
                 radar_get_dependency_graph raise RadarNotFoundError
                 (their endpoints semantically require a BOM)
(c) filter semantics for radar_list_bom_dependencies -- including the
    new ``upstream_orbit`` and ``git`` selectors
(d) composite math for radar_get_bom_summary (counts; bom_locked is
    always None because there is no read-only lock endpoint)
(e) graph schema -- LegendEntry uses ``group`` on the wire, not
    ``name``; alphanumeric EcmMasterId values parse as strings.
"""

from __future__ import annotations

import httpx
import pytest
import respx

from radar_mcp.errors import RadarNotFoundError
from radar_mcp.schemas.bom import (
    AllBuildDependenciesDto,
    BomDependenciesList,
    BomSummary,
    DependencyGraph,
    ExternalBomDto,
    GetBomInput,
    GetBomSummaryInput,
    GetDependencyGraphInput,
    GetExternalBomInput,
    ListBomDependenciesInput,
)
from radar_mcp.tools.bom_tools import (
    radar_get_bom,
    radar_get_bom_summary,
    radar_get_dependency_graph,
    radar_get_external_bom,
    radar_list_bom_dependencies,
)

QA = "https://radar-qa.orbit.corp.entsec.com:8080/v1"


def _sample_dependencies_payload() -> dict:
    """Realistic-shape Radar /Bom/BuildDependencyTable JSON.

    Mirrors ``mock_all_dependencies`` in
    ``radar-client/src/test/mocks/build.ts``: one artifactory dep, one
    ecm dep (with alphanumeric-style string EcmMasterId), one
    downstream-orbit dep, two upstream-orbit deps, one git checkout
    with a QwietAI scan attached.
    """
    return {
        "ArtifactoryDependencies": [
            {
                "Id": 1,
                "Url": "http://artifactory.example.com/",
                "Root": "libs-release-local/mylib",
                "Files": ["mylib.dll", "mylib.pdb"],
                "Timestamp": "2020-02-02",
            },
        ],
        "EcmDependencies": [
            {
                "EcmBuildNumber": 42,
                "EcmMasterId": "ECM-555-A",
                "EcmPackageNumber": 7,
                "EcmProjectName": "MyProj",
                "EcmVersion": "1.0",
                "Link": "http://ecm.example.com",
                "TimeStamp": "2020-02-02",
            },
        ],
        "OrbitDependencies": [
            {
                "BuildMilestone": "RELEASE",
                "BuildNumber": "1.0.0.99",
                "ComponentLongName": "DownstreamComp",
                "ComponentVersion": "1.0.0",
                "DependencyBuildRecordId": 99997,
                "Link": "http://orbit/build/99997",
                "ProductLongName": "Downstream Product",
                "TimeStamp": "2020-02-02",
                "Type": "Build",
            },
        ],
        "UpstreamOrbitDependencies": [
            {
                "BuildMilestone": "RELEASE",
                "BuildNumber": "2.0.0.10",
                "ComponentLongName": "UpstreamComp",
                "ComponentVersion": "2.0.0",
                "DependencyBuildRecordId": 99999,
                "Link": "http://orbit/build/99999",
                "ProductLongName": "Upstream Product",
                "TimeStamp": "2020-02-02",
                "Type": "Build",
            },
            {
                "BuildMilestone": "RELEASE",
                "BuildNumber": "2.0.0.11",
                "ComponentLongName": "UpstreamComp2",
                "ComponentVersion": "2.0.1",
                "DependencyBuildRecordId": 99998,
                "Link": "http://orbit/build/99998",
                "ProductLongName": "Upstream Product 2",
                "TimeStamp": "2020-02-02",
                "Type": "Build",
            },
        ],
        "GitCheckouts": [
            {
                "CodeExportId": 1,
                "Branch": "master",
                "GithubInstanceName": "github.trellix.com",
                "Hash": "abcd1234",
                "Path": "trellix-utilities/orbit",
                "Url": "http://github.example.com/",
                "QwietAIScans": [
                    {
                        "AppName": "test app name",
                        "Id": 123,
                        "Url": "https://shiftleft.example.com",
                        "Location": "test location",
                        "Timestamp": "2022-02-02T02:02:02.000Z",
                        "Branch": "master",
                        "SourceCode": None,
                    },
                ],
            },
        ],
    }


# --------------------------------------------------------------------------- #
# radar_get_bom
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_get_bom_happy_path(client_qa) -> None:
    """200 OK + full payload -> populated AllBuildDependenciesDto."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(200, json=_sample_dependencies_payload()),
        )

        deps = await radar_get_bom(client_qa, GetBomInput(build_record_id=12345))

        assert isinstance(deps, AllBuildDependenciesDto)
        assert len(deps.artifactory_dependencies) == 1
        assert deps.artifactory_dependencies[0].url == "http://artifactory.example.com/"
        assert deps.artifactory_dependencies[0].files == ["mylib.dll", "mylib.pdb"]
        assert len(deps.ecm_dependencies) == 1
        # Alphanumeric EcmMasterId must parse as str (regression: was int).
        assert deps.ecm_dependencies[0].ecm_master_id == "ECM-555-A"
        assert deps.ecm_dependencies[0].link == "http://ecm.example.com"
        assert len(deps.orbit_dependencies) == 1
        assert deps.orbit_dependencies[0].component_long_name == "DownstreamComp"
        assert deps.orbit_dependencies[0].dependency_build_record_id == 99997
        assert len(deps.upstream_orbit_dependencies) == 2
        assert deps.upstream_orbit_dependencies[0].dependency_build_record_id == 99999
        assert len(deps.git_checkouts) == 1
        assert deps.git_checkouts[0].github_instance_name == "github.trellix.com"
        assert deps.git_checkouts[0].hash == "abcd1234"
        assert len(deps.git_checkouts[0].qwiet_ai_scans) == 1
        assert deps.git_checkouts[0].qwiet_ai_scans[0].app_name == "test app name"


@pytest.mark.asyncio
async def test_get_bom_returns_none_on_404(client_qa) -> None:
    """No BOM yet -> tool returns None, NOT an exception."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(404, json={"Error": "BomNotFound"}),
        )

        result = await radar_get_bom(client_qa, GetBomInput(build_record_id=99999))

        assert result is None


# --------------------------------------------------------------------------- #
# radar_list_bom_dependencies
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_list_dependencies_all(client_qa) -> None:
    """type='all' populates every list (including upstream_orbit + git)."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(200, json=_sample_dependencies_payload()),
        )

        out = await radar_list_bom_dependencies(
            client_qa,
            ListBomDependenciesInput(build_record_id=12345, type="all"),
        )

        assert isinstance(out, BomDependenciesList)
        assert out.type == "all"
        assert len(out.orbit) == 1
        assert len(out.upstream_orbit) == 2
        assert len(out.ecm) == 1
        assert len(out.artifactory) == 1
        assert len(out.git) == 1


@pytest.mark.asyncio
async def test_list_dependencies_filter_orbit_only(client_qa) -> None:
    """type='orbit' populates only the (downstream) orbit list."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(200, json=_sample_dependencies_payload()),
        )

        out = await radar_list_bom_dependencies(
            client_qa,
            ListBomDependenciesInput(build_record_id=12345, type="orbit"),
        )

        assert out.type == "orbit"
        assert len(out.orbit) == 1
        # Critical: 'orbit' must NOT also include upstream_orbit
        # (regression -- the UI distinguishes them; prior MCP couldn't).
        assert out.upstream_orbit == []
        assert out.ecm == []
        assert out.artifactory == []
        assert out.git == []


@pytest.mark.asyncio
async def test_list_dependencies_filter_upstream_orbit(client_qa) -> None:
    """New filter type 'upstream_orbit' returns only upstream deps."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(200, json=_sample_dependencies_payload()),
        )

        out = await radar_list_bom_dependencies(
            client_qa,
            ListBomDependenciesInput(
                build_record_id=12345, type="upstream_orbit",
            ),
        )

        assert out.type == "upstream_orbit"
        assert len(out.upstream_orbit) == 2
        assert out.orbit == []
        assert out.git == []


@pytest.mark.asyncio
async def test_list_dependencies_filter_git(client_qa) -> None:
    """New filter type 'git' returns GitCheckouts -- the UI source-control view."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(200, json=_sample_dependencies_payload()),
        )

        out = await radar_list_bom_dependencies(
            client_qa,
            ListBomDependenciesInput(build_record_id=12345, type="git"),
        )

        assert out.type == "git"
        assert len(out.git) == 1
        assert out.git[0].branch == "master"
        assert out.git[0].path == "trellix-utilities/orbit"
        assert out.orbit == []


@pytest.mark.asyncio
async def test_list_dependencies_no_bom_returns_empty(client_qa) -> None:
    """No BOM yet -> every list empty, no exception."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(404, json={"Error": "BomNotFound"}),
        )

        out = await radar_list_bom_dependencies(
            client_qa,
            ListBomDependenciesInput(build_record_id=99999, type="all"),
        )

        assert out.orbit == []
        assert out.upstream_orbit == []
        assert out.ecm == []
        assert out.artifactory == []
        assert out.git == []


# --------------------------------------------------------------------------- #
# radar_get_dependency_graph
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_get_dependency_graph_happy_path(client_qa) -> None:
    """Graph payload parses into DependencyGraph.

    Legend entry uses ``group`` on the wire (matches the radar-client
    mock + the backend ``LegendEntry.cs``), NOT ``name``.
    """
    payload = {
        "depth": 2,
        "nodes": [
            {"id": 12345, "name": "THIS", "group": "THIS_BUILD", "color": "#1f77b4"},
            {"id": 99999, "name": "UP-A", "group": "ORBIT_BUILD", "color": "#2ca02c"},
            {"id": -555, "name": "ECM-A", "group": "ECM_BUILD", "color": "#9467bd"},
        ],
        "edges": [[12345, 99999], [12345, -555]],
        "groups": ["THIS_BUILD", "ORBIT_BUILD", "ECM_BUILD"],
        "tooltips": {"12345": "<b>THIS</b>"},
        "urls": {"99999": "https://radar/build/99999"},
        # Legend entry shape: {group, color} -- NOT {name, color}
        "legend": [{"group": "Orbit build", "color": "#2ca02c"}],
    }
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyGraph").mock(
            return_value=httpx.Response(200, json=payload),
        )

        graph = await radar_get_dependency_graph(
            client_qa,
            GetDependencyGraphInput(build_record_id=12345, depth=2),
        )

        assert isinstance(graph, DependencyGraph)
        assert graph.depth == 2
        assert len(graph.nodes) == 3
        assert graph.nodes[2].id == -555
        assert graph.edges == [[12345, 99999], [12345, -555]]
        assert graph.tooltips["12345"] == "<b>THIS</b>"
        # Regression: legend.group must be populated, not legend.name.
        assert len(graph.legend) == 1
        assert graph.legend[0].group == "Orbit build"
        assert graph.legend[0].color == "#2ca02c"


@pytest.mark.asyncio
async def test_get_dependency_graph_404_raises(client_qa) -> None:
    """No BOM -> RadarNotFoundError."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyGraph").mock(
            return_value=httpx.Response(404, json={"Error": "BomNotFound"}),
        )

        with pytest.raises(RadarNotFoundError):
            await radar_get_dependency_graph(
                client_qa,
                GetDependencyGraphInput(build_record_id=99999, depth=1),
            )


def test_get_dependency_graph_depth_bounds() -> None:
    """Schema rejects depth outside [1, 10]."""
    with pytest.raises(ValueError):
        GetDependencyGraphInput(build_record_id=1, depth=0)
    with pytest.raises(ValueError):
        GetDependencyGraphInput(build_record_id=1, depth=11)


# --------------------------------------------------------------------------- #
# radar_get_external_bom
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_get_external_bom_happy_path(client_qa) -> None:
    """External BOM payload parses into ExternalBomDto.

    Includes the ``Id`` field on each dependency row -- previously
    missing from the MCP model and silently dropped.
    """
    payload = {
        "Name": "MyProduct",
        "BuildRecordID": 12345,
        "BuildNumber": "4.19.0.42",
        "BuildMilestone": "RELEASE",
        "BuildSystem": "Orbit",
        "BuildDate": "2026-06-01T00:00:00Z",
        "BuildScriptScmSHA": "ffff9999",
        "SourceCodeScmSHA": ["abcd1234", "abcd5678"],
        "Dependencies": [
            {
                "Id": 7,
                "Source": "Orbit",
                "Name": "UpstreamLib",
                "Version": "1.0",
                "BuildNumber": "1.0.0.99",
                "BuildMilestone": "RELEASE",
                "Link": "https://radar/build/99999",
                "DependencyBuildRecordId": 99999,
            },
        ],
    }
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/ExternalBom").mock(
            return_value=httpx.Response(200, json=payload),
        )

        ext = await radar_get_external_bom(
            client_qa,
            GetExternalBomInput(build_record_id=12345),
        )

        assert isinstance(ext, ExternalBomDto)
        assert ext.name == "MyProduct"
        assert ext.build_record_id == 12345
        assert ext.build_script_scm_sha == "ffff9999"
        assert ext.source_code_scm_sha == ["abcd1234", "abcd5678"]
        assert len(ext.dependencies) == 1
        # Regression: Id is now typed; previously dropped to extras.
        assert ext.dependencies[0].id == 7
        assert ext.dependencies[0].dependency_build_record_id == 99999


@pytest.mark.asyncio
async def test_get_external_bom_404_raises(client_qa) -> None:
    """No BOM -> RadarNotFoundError."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/ExternalBom").mock(
            return_value=httpx.Response(404, json={"Error": "BomNotFound"}),
        )

        with pytest.raises(RadarNotFoundError):
            await radar_get_external_bom(
                client_qa,
                GetExternalBomInput(build_record_id=99999),
            )


# --------------------------------------------------------------------------- #
# radar_get_bom_summary
# --------------------------------------------------------------------------- #
@pytest.mark.asyncio
async def test_get_bom_summary_with_bom(client_qa) -> None:
    """Summary computes counts from the dependency table.

    ``bom_locked`` is always ``None`` because no read-only Radar
    endpoint exposes lock state; counts cover the UI partition
    (orbit / upstream_orbit / ecm / artifactory / git).
    """
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(200, json=_sample_dependencies_payload()),
        )

        summary = await radar_get_bom_summary(
            client_qa, GetBomSummaryInput(build_record_id=12345),
        )

        assert isinstance(summary, BomSummary)
        assert summary.build_record_id == 12345
        # Lock state is intentionally unknowable via read-only endpoints.
        assert summary.bom_locked is None
        assert summary.counts.orbit == 1
        assert summary.counts.upstream_orbit == 2
        assert summary.counts.ecm == 1
        assert summary.counts.artifactory == 1
        assert summary.counts.git == 1


@pytest.mark.asyncio
async def test_get_bom_summary_no_bom(client_qa) -> None:
    """No BOM yet -> bom_locked None and all counts 0."""
    with respx.mock(assert_all_called=False) as router:
        router.post(f"{QA}/api/Membership/AuthenticateService").mock(
            return_value=httpx.Response(
                200, json={"Token": "JWT", "Expiry": "2099-01-01T00:00:00Z"},
            ),
        )
        router.get(f"{QA}/api/Bom/BuildDependencyTable").mock(
            return_value=httpx.Response(404, json={"Error": "BomNotFound"}),
        )

        summary = await radar_get_bom_summary(
            client_qa, GetBomSummaryInput(build_record_id=99999),
        )

        assert summary.bom_locked is None
        assert summary.counts.orbit == 0
        assert summary.counts.upstream_orbit == 0
        assert summary.counts.ecm == 0
        assert summary.counts.artifactory == 0
        assert summary.counts.git == 0
