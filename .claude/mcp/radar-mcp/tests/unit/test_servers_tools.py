"""Tests for the Servers + Provisioning + Script-console tool module."""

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
    RadarProdScriptForbidden,
    RadarProdWriteRequiresConfirmation,
)
from radar_mcp.schemas.servers import (
    BulkRunScriptInput,
    GetServerForProductInput,
    GetServerStatusInput,
    ListServersInput,
    RunScriptOnServerInput,
)
from radar_mcp.tools.servers_tools import (
    radar_bulk_run_script,
    radar_get_server_for_product,
    radar_get_server_status,
    radar_list_servers,
    radar_run_script_on_server,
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


def _auth_route(router: respx.MockRouter, base: str) -> None:
    router.post(f"{base}/api/Membership/AuthenticateService").mock(
        return_value=httpx.Response(200, json={"Token": "JWT", "Expiry": "2099"}),
    )


# ====================================================================== #
# radar_list_servers
# ====================================================================== #
@pytest.mark.asyncio
async def test_list_servers_happy_path(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, QA)
        router.get(f"{QA}/api/Product/Servers").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {"Id": 1, "ProductId": 10, "Status": "Ready", "Active": True},
                    {"Id": 2, "ProductId": 11, "Status": "Standby", "Active": False},
                ],
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_list_servers(client, ListServersInput())
            assert out.count == 2
            assert out.servers[0].product_id == 10
            assert out.servers[0].status == "Ready"
            assert out.servers[1].active is False


@pytest.mark.asyncio
async def test_list_servers_cached(tmp_audit) -> None:
    """Second call hits the cache, not the network."""
    with respx.mock() as router:
        _auth_route(router, QA)
        route = router.get(f"{QA}/api/Product/Servers").mock(
            return_value=httpx.Response(200, json=[{"Id": 1}]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            await radar_list_servers(client, ListServersInput())
            await radar_list_servers(client, ListServersInput())
            assert route.call_count == 1


# ====================================================================== #
# radar_get_server_for_product
# ====================================================================== #
@pytest.mark.asyncio
async def test_get_server_for_product_happy(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, QA)
        router.get(f"{QA}/api/Product/Server").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Id": 7,
                    "ProductId": 42,
                    "ProductShortName": "orbit-demo",
                    "Status": "Ready",
                    "Active": True,
                    "VMName": "orbit-jenkins-demo-202601",
                    "Url": "https://jenkins/product/demo",
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            dto = await radar_get_server_for_product(
                client, GetServerForProductInput(product_id=42),
            )
            assert dto.id == 7
            assert dto.product_short_name == "orbit-demo"
            assert dto.status == "Ready"
            assert dto.vm_name == "orbit-jenkins-demo-202601"


@pytest.mark.asyncio
async def test_get_server_for_product_404(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, QA)
        router.get(f"{QA}/api/Product/Server").mock(
            return_value=httpx.Response(404, json={"Error": "no server"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_server_for_product(
                    client, GetServerForProductInput(product_id=42),
                )


# ====================================================================== #
# radar_get_server_status
# ====================================================================== #
@pytest.mark.asyncio
async def test_get_server_status_extracts_status(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, QA)
        router.get(f"{QA}/api/Product/Server").mock(
            return_value=httpx.Response(
                200,
                json={
                    "Id": 7,
                    "ServerId": 7,
                    "ProductId": 42,
                    "Status": "Configuring",
                    "Active": True,
                },
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_get_server_status(
                client, GetServerStatusInput(product_id=42),
            )
            assert out.product_id == 42
            assert out.status == "Configuring"
            assert out.server_id == 7
            assert out.active is True


@pytest.mark.asyncio
async def test_get_server_status_404(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, QA)
        router.get(f"{QA}/api/Product/Server").mock(
            return_value=httpx.Response(404, json={"Error": "nope"}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            with pytest.raises(RadarNotFoundError):
                await radar_get_server_status(
                    client, GetServerStatusInput(product_id=999),
                )


# ====================================================================== #
# radar_run_script_on_server  (PROD-banned write)
# ====================================================================== #
@pytest.mark.asyncio
async def test_run_script_qa_happy(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, QA)
        target = router.post(f"{QA}/api/Server/RunScript").mock(
            return_value=httpx.Response(
                200,
                json={"productId": 42, "result": "ok", "error": None},
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_run_script_on_server(
                client,
                RunScriptOnServerInput(
                    product_id=42,
                    script_name="getQueueDepth",
                    parameters={"foo": "bar"},
                ),
            )
            assert target.call_count == 1
            assert out.product_id == 42
            assert out.error is None
            assert out.result == "ok"
            assert out.raw["result"] == "ok"


@pytest.mark.asyncio
async def test_run_script_request_body_is_camelcase(tmp_audit) -> None:
    """Regression: request body MUST be camelCase {productId, scriptName, parameters}.

    ASP.NET's default [FromBody] JSON binding is case-sensitive, so PascalCase
    would land as null fields and trigger 400 BadRequest server-side. radar-client
    sends camelCase (see src/redux/epics/scripts/executeScriptEpic.ts).
    """
    import json

    captured: dict[str, object] = {}

    def _capture(request: httpx.Request) -> httpx.Response:
        captured.update(json.loads(request.content.decode("utf-8")))
        return httpx.Response(200, json={"productId": 42, "result": "ok"})

    with respx.mock() as router:
        _auth_route(router, QA)
        router.post(f"{QA}/api/Server/RunScript").mock(side_effect=_capture)
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            await radar_run_script_on_server(
                client,
                RunScriptOnServerInput(
                    product_id=42,
                    script_name="getQueueDepth",
                    parameters={"foo": "bar"},
                ),
            )
    assert captured == {
        "productId": 42,
        "scriptName": "getQueueDepth",
        "parameters": {"foo": "bar"},
    }
    # No PascalCase leakage.
    assert "ProductId" not in captured
    assert "ScriptName" not in captured
    assert "Parameters" not in captured


@pytest.mark.asyncio
async def test_run_script_prod_blocked_no_confirm(tmp_audit) -> None:
    """PROD invocation MUST raise RadarProdScriptForbidden regardless of confirm."""
    with respx.mock() as router:
        _auth_route(router, PROD)
        target = router.post(f"{PROD}/api/Server/RunScript").mock(
            return_value=httpx.Response(200, json={"productId": 42}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdScriptForbidden):
                await radar_run_script_on_server(
                    client,
                    RunScriptOnServerInput(
                        product_id=42, script_name="x", parameters={},
                    ),
                    confirm_prod_write=False,
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_run_script_prod_blocked_even_with_confirm(tmp_audit) -> None:
    """PROD-banned: confirm_prod_write=True does NOT bypass."""
    with respx.mock() as router:
        _auth_route(router, PROD)
        target = router.post(f"{PROD}/api/Server/RunScript").mock(
            return_value=httpx.Response(200, json={"productId": 42}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdScriptForbidden):
                await radar_run_script_on_server(
                    client,
                    RunScriptOnServerInput(
                        product_id=42, script_name="x", parameters={},
                    ),
                    confirm_prod_write=True,
                )
        assert target.call_count == 0


# ====================================================================== #
# radar_bulk_run_script  (PROD-banned write)
# ====================================================================== #
@pytest.mark.asyncio
async def test_bulk_run_script_qa_happy(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, QA)
        target = router.post(f"{QA}/api/Server/BulkRunScript").mock(
            return_value=httpx.Response(
                200,
                json=[
                    {"productId": 1, "result": "ok", "error": None},
                    {"productId": 2, "result": None, "error": "boom"},
                ],
            ),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            out = await radar_bulk_run_script(
                client,
                BulkRunScriptInput(
                    product_ids=[1, 2],
                    script_name="getQueueDepth",
                    parameters={},
                ),
            )
            assert target.call_count == 1
            assert out.count == 2
            assert out.results[0].result == "ok"
            assert out.results[0].error is None
            assert out.results[1].error == "boom"
            assert out.results[1].result is None


@pytest.mark.asyncio
async def test_bulk_run_script_request_body_is_camelcase(tmp_audit) -> None:
    """Regression: bulk request body MUST be camelCase {productIds, scriptName, parameters}.

    Source-of-truth: radar-client src/redux/epics/scripts/executeScriptEpic.ts:22-26
    emits {scriptName, parameters, productIds}. PascalCase keys are silently dropped
    by ASP.NET's case-sensitive System.Text.Json default and produce 400 BadRequest.
    """
    import json

    captured: dict[str, object] = {}

    def _capture(request: httpx.Request) -> httpx.Response:
        captured.update(json.loads(request.content.decode("utf-8")))
        return httpx.Response(200, json=[])

    with respx.mock() as router:
        _auth_route(router, QA)
        router.post(f"{QA}/api/Server/BulkRunScript").mock(side_effect=_capture)
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            await radar_bulk_run_script(
                client,
                BulkRunScriptInput(
                    product_ids=[1, 2, 3],
                    script_name="getQueueDepth",
                    parameters={"k": "v"},
                ),
            )
    assert captured == {
        "productIds": [1, 2, 3],
        "scriptName": "getQueueDepth",
        "parameters": {"k": "v"},
    }
    assert "ProductIds" not in captured
    assert "ScriptName" not in captured
    assert "Parameters" not in captured


@pytest.mark.asyncio
async def test_bulk_run_script_prod_blocked_no_confirm(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, PROD)
        target = router.post(f"{PROD}/api/Server/BulkRunScript").mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdScriptForbidden):
                await radar_bulk_run_script(
                    client,
                    BulkRunScriptInput(
                        product_ids=[1, 2], script_name="x", parameters={},
                    ),
                    confirm_prod_write=False,
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_bulk_run_script_prod_blocked_even_with_confirm(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, PROD)
        target = router.post(f"{PROD}/api/Server/BulkRunScript").mock(
            return_value=httpx.Response(200, json=[]),
        )
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdScriptForbidden):
                await radar_bulk_run_script(
                    client,
                    BulkRunScriptInput(
                        product_ids=[1], script_name="x", parameters={},
                    ),
                    confirm_prod_write=True,
                )
        assert target.call_count == 0


@pytest.mark.asyncio
async def test_bulk_run_script_validation_caps_at_16() -> None:
    """Schema enforces the 1..16 product_ids cap that mirrors Radar's parallelism."""
    from pydantic import ValidationError as _PVE

    with pytest.raises(_PVE):
        BulkRunScriptInput(
            product_ids=list(range(1, 18)),  # 17 items
            script_name="x",
            parameters={},
        )
    with pytest.raises(_PVE):
        BulkRunScriptInput(product_ids=[], script_name="x", parameters={})


# ====================================================================== #
# Sanity: write_guard still fires on PROD for non-script-banned writes.
# We don't have a non-banned write in this domain, but we verify the
# write_guard is in the right place by checking the QA path audits.
# ====================================================================== #
@pytest.mark.asyncio
async def test_run_script_qa_audit_records_success(tmp_audit) -> None:
    with respx.mock() as router:
        _auth_route(router, QA)
        router.post(f"{QA}/api/Server/RunScript").mock(
            return_value=httpx.Response(200, json={"productId": 1}),
        )
        async with httpx.AsyncClient() as http:
            client = _client(QA, http, tmp_audit)
            await radar_run_script_on_server(
                client,
                RunScriptOnServerInput(
                    product_id=1, script_name="x", parameters={},
                ),
            )
    body = tmp_audit.read_text(encoding="utf-8")
    assert '"tool_name":"radar_run_script_on_server"' in body
    assert '"status":"success"' in body


@pytest.mark.asyncio
async def test_run_script_prod_does_not_audit_as_write_blocked(tmp_audit) -> None:
    """PROD-banned tool short-circuits BEFORE write_guard runs, so no write-guard
    audit entry is created (the assert_not_prod_script log line is at WARNING)."""
    with respx.mock() as router:
        _auth_route(router, PROD)
        async with httpx.AsyncClient() as http:
            client = _client(PROD, http, tmp_audit)
            with pytest.raises(RadarProdScriptForbidden):
                await radar_run_script_on_server(
                    client,
                    RunScriptOnServerInput(
                        product_id=1, script_name="x", parameters={},
                    ),
                )
    # write_guard never ran, so no audit-log "blocked"/"success" entry for this tool.
    body = tmp_audit.read_text(encoding="utf-8") if tmp_audit.exists() else ""
    assert "radar_run_script_on_server" not in body
    # And we definitely did NOT raise the wrong exception class.
    assert "RadarProdWriteRequiresConfirmation" not in body
    # Ensure the import is reachable (defensive - keeps the test file's imports honest).
    assert RadarProdWriteRequiresConfirmation is not None
