"""Servers + Provisioning + Script-console MCP tools.

Five tools:
  - ``radar_list_servers``           (read, cached)
  - ``radar_get_server_for_product`` (read)
  - ``radar_get_server_status``      (read; thin wrapper over the above)
  - ``radar_run_script_on_server``   (write, PROD-banned)
  - ``radar_bulk_run_script``        (write, PROD-banned)

The two script-console tools call ``client.assert_not_prod_script`` BEFORE
``client.write_guard``. PROD invocation is rejected outright, regardless of
``confirm_prod_write``. See ``radar_mcp.errors.RadarProdScriptForbidden``.
"""

from __future__ import annotations

from typing import TYPE_CHECKING, Any

from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.servers import (
    BulkRunScriptInput,
    BulkRunScriptOutput,
    GetServerForProductInput,
    GetServerStatusInput,
    GetServerStatusOutput,
    ListServersInput,
    ListServersOutput,
    RunScriptOnServerInput,
    RunScriptOnServerOutput,
    ServerDto,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


# ====================================================================== #
# Reads
# ====================================================================== #
async def radar_list_servers(
    client: RadarClient,
    args: ListServersInput,  # noqa: ARG001 - reserved for future filters
) -> ListServersOutput:
    """List every Jenkins server provisioned across all products.

    Calls GET /api/Product/Servers. Cached for 5 minutes via the
    ``servers`` named cache; concurrent callers share the in-flight fetch.

    Returns:
        ListServersOutput with one ServerDto per row in Radar's Servers
        table. Use this for cross-product overviews; for a single
        product use ``radar_get_server_for_product``.

    Errors:
        - RadarAuthError: token rejected.
        - RadarServerError: 5xx from Radar.
    """

    async def _fetch() -> ListServersOutput:
        raw = await client.get("/api/Product/Servers")
        rows = raw if isinstance(raw, list) else []
        servers = [ServerDto.model_validate(r) for r in rows]
        return ListServersOutput(servers=servers, count=len(servers))

    return await client.cache.get_or_compute("servers", "all", _fetch)


async def radar_get_server_for_product(
    client: RadarClient,
    args: GetServerForProductInput,
) -> ServerDto:
    """Fetch the Active Jenkins server row for a single product.

    Calls GET /api/Product/Server?productId=N. Returns the live (un-cached)
    ServerDto so callers polling for status changes see fresh values.

    Args:
        args: product_id - the Radar Product.Id.

    Returns:
        The ServerDto of the product's currently Active server.

    Errors:
        - RadarNotFoundError: product has no server, or product_id unknown.
        - RadarAuthError: token rejected.
    """
    raw = await client.get(
        "/api/Product/Server",
        params={"productId": args.product_id},
    )
    return ServerDto.model_validate(raw or {})


async def radar_get_server_status(
    client: RadarClient,
    args: GetServerStatusInput,
) -> GetServerStatusOutput:
    """Return just the lifecycle status of a product's server.

    Convenience wrapper around ``radar_get_server_for_product`` that
    extracts the Status string so callers polling for transitions don't
    need to deserialize the full DTO.

    Args:
        args: product_id - the Radar Product.Id.

    Returns:
        GetServerStatusOutput with status in:
        None | Configuring | Ready | Standby | Restarting | Error | Terminating.

    Errors:
        - RadarNotFoundError: product has no server.
        - RadarAuthError: token rejected.
    """
    dto = await radar_get_server_for_product(
        client,
        GetServerForProductInput(product_id=args.product_id),
    )
    return GetServerStatusOutput(
        product_id=args.product_id,
        status=dto.status or "",
        server_id=dto.server_id if dto.server_id is not None else dto.id,
        active=dto.active,
    )


# ====================================================================== #
# Writes (both PROD-banned)
# ====================================================================== #
async def radar_run_script_on_server(
    client: RadarClient,
    args: RunScriptOnServerInput,
    confirm_prod_write: bool = False,
) -> RunScriptOnServerOutput:
    """Run a named stored Groovy script on a product's Jenkins script console.

    BLOCKED OUTRIGHT on PROD: this tool calls
    ``client.assert_not_prod_script`` before anything else and will raise
    ``RadarProdScriptForbidden`` regardless of ``confirm_prod_write``. On QA
    it still flows through ``client.write_guard`` for audit logging.

    Calls POST /api/Server/RunScript. Radar resolves the script body from
    the JenkinsScripts table, substitutes <%placeholders%> from the
    Parameters dict, wraps in try/catch, and POSTs to the product's Jenkins
    /scriptText endpoint. Requires the product's server status to be
    ``Ready``.

    Args:
        args: product_id, script_name, parameters dict.
        confirm_prod_write: ignored on PROD (still rejected); must NOT be
            auto-set by Claude.

    Returns:
        RunScriptOnServerOutput with Jenkins's parsed JenkinsResponse, plus
        the raw dict under ``.raw``. If Jenkins returned non-JSON output,
        Radar surfaces it as ``.error``.

    Errors:
        - RadarProdScriptForbidden: invoked on PROD.
        - RadarNotFoundError: script or product not found.
        - RadarValidationError: required parameter missing, server not Ready.
    """
    client.assert_not_prod_script("radar_run_script_on_server")
    op_summary = (
        f"run jenkins script {args.script_name!r} on product {args.product_id}"
    )
    await client.write_guard(
        tool_name="radar_run_script_on_server",
        op_summary=op_summary,
        confirm_prod_write=confirm_prod_write,
    )

    body = {
        "productId": args.product_id,
        "scriptName": args.script_name,
        "parameters": args.parameters,
    }
    raw = await client.post("/api/Server/RunScript", json=body)
    raw_dict: dict[str, Any] = raw if isinstance(raw, dict) else {}
    return RunScriptOnServerOutput(
        product_id=raw_dict.get("productId"),
        error=raw_dict.get("error"),
        result=raw_dict.get("result"),
        raw=raw_dict,
    )


async def radar_bulk_run_script(
    client: RadarClient,
    args: BulkRunScriptInput,
    confirm_prod_write: bool = False,
) -> BulkRunScriptOutput:
    """Run a stored Groovy script in parallel across many products' Jenkins servers.

    BLOCKED OUTRIGHT on PROD: calls ``client.assert_not_prod_script``
    first and will raise ``RadarProdScriptForbidden`` regardless of
    ``confirm_prod_write``. On QA it flows through ``client.write_guard``.

    Calls POST /api/Server/BulkRunScript. Radar uses Parallel.ForEach with
    ``MaxDegreeOfParallelism=16``; we cap the request at 16 product IDs in
    the schema to mirror that. Per-product failures appear as ``{error,
    productId}`` entries; the request itself does not throw on per-item
    errors.

    Args:
        args: product_ids (1-16), script_name, parameters dict.
        confirm_prod_write: ignored on PROD (still rejected).

    Returns:
        BulkRunScriptOutput with one RunScriptOnServerOutput per product
        id. Order is NOT guaranteed (Radar uses a ConcurrentBag).

    Errors:
        - RadarProdScriptForbidden: invoked on PROD.
        - RadarValidationError: script name unknown, parameter missing.
    """
    client.assert_not_prod_script("radar_bulk_run_script")
    op_summary = (
        f"bulk-run jenkins script {args.script_name!r} on {len(args.product_ids)} "
        f"products: {args.product_ids}"
    )
    await client.write_guard(
        tool_name="radar_bulk_run_script",
        op_summary=op_summary,
        confirm_prod_write=confirm_prod_write,
    )

    body = {
        "productIds": args.product_ids,
        "scriptName": args.script_name,
        "parameters": args.parameters,
    }
    raw = await client.post("/api/Server/BulkRunScript", json=body)
    rows = raw if isinstance(raw, list) else []
    results = [
        RunScriptOnServerOutput(
            product_id=(r or {}).get("productId"),
            error=(r or {}).get("error"),
            result=(r or {}).get("result"),
            raw=r if isinstance(r, dict) else {},
        )
        for r in rows
    ]
    return BulkRunScriptOutput(results=results, count=len(results))


# ====================================================================== #
# MCP registration
# ====================================================================== #
def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register all five servers/provisioning tools against the MCP server.

    The MCP SDK is duck-typed so this module imports without the SDK
    installed (tests).
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(
        name="radar_list_servers",
        description=radar_list_servers.__doc__ or "",
    )
    async def _list_servers_tool() -> ListServersOutput:
        """MCP entry point for radar_list_servers."""
        return await radar_list_servers(client, ListServersInput())

    @decorator(
        name="radar_get_server_for_product",
        description=radar_get_server_for_product.__doc__ or "",
    )
    async def _get_server_for_product_tool(product_id: int) -> ServerDto:
        """MCP entry point for radar_get_server_for_product."""
        return await radar_get_server_for_product(
            client,
            GetServerForProductInput(product_id=product_id),
        )

    @decorator(
        name="radar_get_server_status",
        description=radar_get_server_status.__doc__ or "",
    )
    async def _get_server_status_tool(product_id: int) -> GetServerStatusOutput:
        """MCP entry point for radar_get_server_status."""
        return await radar_get_server_status(
            client,
            GetServerStatusInput(product_id=product_id),
        )

    @decorator(
        name="radar_run_script_on_server",
        description=radar_run_script_on_server.__doc__ or "",
    )
    async def _run_script_tool(
        product_id: int,
        script_name: str,
        parameters: dict[str, str] | None = None,
        confirm_prod_write: bool = False,
    ) -> RunScriptOnServerOutput:
        """MCP entry point for radar_run_script_on_server."""
        return await radar_run_script_on_server(
            client,
            RunScriptOnServerInput(
                product_id=product_id,
                script_name=script_name,
                parameters=parameters or {},
            ),
            confirm_prod_write=confirm_prod_write,
        )

    @decorator(
        name="radar_bulk_run_script",
        description=radar_bulk_run_script.__doc__ or "",
    )
    async def _bulk_run_script_tool(
        product_ids: list[int],
        script_name: str,
        parameters: dict[str, str] | None = None,
        confirm_prod_write: bool = False,
    ) -> BulkRunScriptOutput:
        """MCP entry point for radar_bulk_run_script."""
        return await radar_bulk_run_script(
            client,
            BulkRunScriptInput(
                product_ids=product_ids,
                script_name=script_name,
                parameters=parameters or {},
            ),
            confirm_prod_write=confirm_prod_write,
        )
