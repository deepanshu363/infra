"""Catalog (Products / Components / GithubInstances) read tools.

Five read-only tools that map the Radar catalog plane:

* ``radar_list_products`` - cached list of products (5 min).
* ``radar_get_product`` - resolve by id OR short_name (short_name uses the
  dedicated ``Product/GetProductByShortName`` endpoint when the cache is cold).
* ``radar_list_components`` - ComponentConfigs under a product. Sourced from
  the nested ``Product.ComponentConfigs`` array on the cached product payload
  (mirrors radar-client; no dedicated /Component endpoint exists in the
  client's known surface).
* ``radar_list_github_instances`` - cached GHE config rows (5 min).
* ``radar_search_products`` - in-process substring search over the products
  cache; no Radar round-trip when the cache is hot.

All endpoints verified against radar-client epics/mocks. None of these tools
write, so none call ``write_guard``; they're audited at INFO via the client.
"""

from __future__ import annotations

from typing import TYPE_CHECKING, Any

from radar_mcp.errors import RadarNotFoundError, RadarValidationError
from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.buildsystem import (
    ComponentConfigList,
    GetProductInput,
    GithubInstance,
    GithubInstanceList,
    ListComponentsInput,
    ProductList,
    ProductListItem,
    SearchProductsInput,
    SearchProductsResult,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


_PRODUCTS_CACHE = "products"
_GITHUB_INSTANCES_CACHE = "github_instances"

# The same products payload is used by list/get/search; keying on a constant
# lets all three share the in-flight dedup lock.
_PRODUCTS_CACHE_KEY = "all"
_GITHUB_INSTANCES_CACHE_KEY = "all"


# --------------------------------------------------------------------------- #
# Helpers
# --------------------------------------------------------------------------- #


async def _fetch_products(client: RadarClient) -> list[ProductListItem]:
    """Fetch and validate the cached product list."""

    async def _compute() -> list[ProductListItem]:
        # Path uses PascalCase; ASP.NET routing is case-insensitive so it
        # resolves to the same controller as the client's lowercase variant
        # (``product/getAllProducts``).
        raw = await client.get("/api/Product/GetAllProducts")
        if not isinstance(raw, list):
            return []
        return [ProductListItem.model_validate(row) for row in raw]

    return await client.cache.get_or_compute(
        _PRODUCTS_CACHE,
        _PRODUCTS_CACHE_KEY,
        _compute,
    )


async def _fetch_github_instances(client: RadarClient) -> list[GithubInstance]:
    """Fetch and validate the cached GitHub-instance list."""

    async def _compute() -> list[GithubInstance]:
        raw = await client.get("/api/GithubInstance/GetAll")
        if not isinstance(raw, list):
            return []
        return [GithubInstance.model_validate(row) for row in raw]

    return await client.cache.get_or_compute(
        _GITHUB_INSTANCES_CACHE,
        _GITHUB_INSTANCES_CACHE_KEY,
        _compute,
    )


# --------------------------------------------------------------------------- #
# Tool implementations
# --------------------------------------------------------------------------- #


async def radar_list_products(client: RadarClient) -> ProductList:
    """List every Radar product.

    Returns the catalog of products (top of the four-level hierarchy
    Product -> ComponentConfig -> BuildSystemJob -> Component). The full list
    is cached for 5 minutes; concurrent callers share one round-trip.

    Returns:
        ProductList with the products array. Each entry has id, short_name,
        full_name (when known), active, can_keep_node_on_failure, max_vm_size,
        guid, server_status, and the nested component_configs array.

    Errors:
        - RadarAuthError: token rejected.
        - RadarServerError: Radar 5xx.
    """
    products = await _fetch_products(client)
    return ProductList(products=products)


async def radar_get_product(
    client: RadarClient,
    args: GetProductInput,
) -> ProductListItem:
    """Resolve one product by id or short_name.

    Exactly one of ``id`` or ``short_name`` must be supplied. The id path is
    served from the products cache. The short_name path uses the dedicated
    ``GET /api/Product/GetProductByShortName?shortName=<value>`` endpoint
    (matches radar-client's ``fetchProductEpic``) which returns the same
    Product shape. Short name lookup is case-insensitive at the cache level
    when a match exists; the dedicated endpoint is only hit when the cache is
    cold.

    Args:
        id: numeric product id.
        short_name: product short name (e.g. ``"proteto"``).

    Returns:
        The matching ProductListItem.

    Errors:
        - RadarValidationError: neither or both of id/short_name supplied.
        - RadarNotFoundError: no product matches.
    """
    if (args.id is None) == (args.short_name is None):
        raise RadarValidationError(
            "radar_get_product requires exactly one of id or short_name.",
        )

    # ID lookup: always go through the cache (no by-id endpoint in client).
    if args.id is not None:
        products = await _fetch_products(client)
        for p in products:
            if p.id == args.id:
                return p
        raise RadarNotFoundError(resource="Product", identifier=args.id)

    needle = (args.short_name or "").casefold()

    # Short-name fast path: check the cache first (no HTTP if warm),
    # then fall back to the dedicated endpoint when nothing matches.
    cached = await _fetch_products(client)
    for p in cached:
        if p.short_name.casefold() == needle:
            return p

    # Cache miss: call the dedicated short-name endpoint (matches client).
    # Returns 404 -> client.get raises RadarNotFoundError automatically.
    raw = await client.get(
        "/api/Product/GetProductByShortName",
        params={"shortName": args.short_name},
    )
    if not isinstance(raw, dict):
        raise RadarNotFoundError(resource="Product", identifier=args.short_name)
    return ProductListItem.model_validate(raw)


async def radar_list_components(
    client: RadarClient,
    args: ListComponentsInput,
) -> ComponentConfigList:
    """List the ComponentConfig rows under a product.

    A ComponentConfig is one buildable target inside the product (e.g. the
    ``radar`` component under product ``proteto``). Use the returned ids
    when calling BuildSystemJob endpoints (Wave C) or composite tools.

    Sourced from the nested ``Product.ComponentConfigs`` array on the cached
    product payload. This mirrors radar-client (no dedicated /Component
    endpoint exists in the client's known surface; the data is already
    returned in the GetAllProducts payload).

    Args:
        product_id: numeric Product.Id.

    Returns:
        ComponentConfigList wrapping product_id and the components array.

    Errors:
        - RadarNotFoundError: product id not present in the catalog.
        - RadarAuthError, RadarServerError.
    """
    products = await _fetch_products(client)
    for p in products:
        if p.id == args.product_id:
            return ComponentConfigList(
                product_id=args.product_id,
                components=list(p.component_configs),
            )
    raise RadarNotFoundError(resource="Product", identifier=args.product_id)


async def radar_list_github_instances(client: RadarClient) -> GithubInstanceList:
    """List active GitHub-instance configurations.

    Each row is a per-GHE-server entry (domain + clone URL template +
    credential ids + polling interval) injected into Jenkins job XML when
    a BuildSystemJob is provisioned. Active=false rows are filtered out by
    the backend. Cached for 5 minutes.

    Returns:
        GithubInstanceList wrapping the instances array.

    Errors:
        - RadarAuthError, RadarServerError.
    """
    instances = await _fetch_github_instances(client)
    return GithubInstanceList(instances=instances)


async def radar_search_products(
    client: RadarClient,
    args: SearchProductsInput,
) -> SearchProductsResult:
    """Substring search over the cached products list.

    Matches the query (case-insensitive) against both short_name and
    full_name. Does not hit Radar when the products cache is warm. Mirrors
    radar-client's in-memory UI filter behavior (no server-side search
    endpoint exists).

    Args:
        query: substring to match. Required, non-empty.
        limit: maximum number of hits (default 25, max 200).

    Returns:
        SearchProductsResult with the query echoed and a hits array
        (truncated to ``limit``).

    Errors:
        - RadarAuthError, RadarServerError (only if the cache must be warmed).
    """
    products = await _fetch_products(client)
    needle = args.query.casefold()
    hits: list[ProductListItem] = []
    for p in products:
        short_match = needle in p.short_name.casefold()
        full_match = bool(p.full_name and needle in p.full_name.casefold())
        if short_match or full_match:
            hits.append(p)
            if len(hits) >= args.limit:
                break
    return SearchProductsResult(query=args.query, hits=hits)


# --------------------------------------------------------------------------- #
# MCP registration
# --------------------------------------------------------------------------- #


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register every catalog tool against the MCP server.

    The MCP SDK is duck-typed here so this module can be imported in tests
    without instantiating an MCP server.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(
        name="radar_list_products",
        description=radar_list_products.__doc__ or "",
    )
    async def _list_products_tool() -> dict[str, Any]:
        result = await radar_list_products(client)
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_get_product",
        description=radar_get_product.__doc__ or "",
    )
    async def _get_product_tool(
        id: int | None = None,
        short_name: str | None = None,
    ) -> dict[str, Any]:
        result = await radar_get_product(
            client,
            GetProductInput(id=id, short_name=short_name),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_list_components",
        description=radar_list_components.__doc__ or "",
    )
    async def _list_components_tool(product_id: int) -> dict[str, Any]:
        result = await radar_list_components(
            client,
            ListComponentsInput(product_id=product_id),
        )
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_list_github_instances",
        description=radar_list_github_instances.__doc__ or "",
    )
    async def _list_github_instances_tool() -> dict[str, Any]:
        result = await radar_list_github_instances(client)
        return result.model_dump(by_alias=False)

    @decorator(
        name="radar_search_products",
        description=radar_search_products.__doc__ or "",
    )
    async def _search_products_tool(
        query: str,
        limit: int = 25,
    ) -> dict[str, Any]:
        result = await radar_search_products(
            client,
            SearchProductsInput(query=query, limit=limit),
        )
        return result.model_dump(by_alias=False)
