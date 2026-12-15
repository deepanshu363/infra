"""Auth + Permissions tools for the Radar MCP.

Six read-only tools that surface the identity & permission picture without
ever mutating Radar state:

* ``radar_whoami`` - identity + token expiry snapshot.
* ``radar_permissions`` - full LoggedInUserPermissions response (cached).
* ``radar_health`` - cheap reachability + JWT validity probe.
* ``radar_list_groups`` - global Groups + ProductGroup templates with counts.
* ``radar_get_my_product_access`` - per-product access roll-up for the caller.
* ``radar_check_permission`` - dry-run: would the user be authorized?

All tools read Radar permissions via ``/api/Membership/LoggedInUserPermissions``
which is cached in the ``permissions`` cache for 60 seconds (matching the
``RadarCache`` default). The dry-run permission check is computed entirely
client-side from that response - no target endpoint is ever invoked.
"""

from __future__ import annotations

from typing import TYPE_CHECKING, Any

from radar_mcp.errors import RadarError
from radar_mcp.logging_setup import get_logger
from radar_mcp.schemas.permissions import (
    CheckPermissionInput,
    CheckPermissionResult,
    GroupsListing,
    HealthStatus,
    MyProductAccess,
    ProductAccess,
    UserPermissions,
    WhoAmI,
)

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)

# The single source of truth - every other tool composes this response.
_PERMS_PATH = "/api/Membership/LoggedInUserPermissions"
_GROUPS_PATH = "/api/Membership/Groups"
# Validated against radar-client (src/test/network/user.ts:6 - the UI's lightest
# authenticated GET). Returns a tiny username string instead of the full
# product list, so the probe stays cheap. The legacy
# `/api/Product/GetAllProducts?limit=1` path silently dropped the `limit` query
# param (the ASP.NET action signature does not declare it) and loaded the
# entire product catalog on every health check.
_HEALTH_PROBE_PATH = "/api/User/GetUsername"

# Cache key for the per-process permissions cache. The cache is keyed per
# (env, username) implicitly because each RadarClient is one env+identity.
_PERMS_CACHE_KEY = "self"


async def _fetch_permissions(client: RadarClient) -> UserPermissions:
    """Fetch + cache the LoggedInUserPermissions response.

    Cached in the ``permissions`` named cache (60s TTL) keyed by the
    constant ``'self'`` because each MCP process is bound to one identity.
    """

    async def _compute() -> dict[str, Any]:
        return await client.get(_PERMS_PATH)

    raw = await client.cache.get_or_compute(
        "permissions", _PERMS_CACHE_KEY, _compute,
    )
    return UserPermissions.model_validate(raw)


# --------------------------------------------------------------------------- #
# radar_whoami
# --------------------------------------------------------------------------- #
async def radar_whoami(client: RadarClient) -> WhoAmI:
    """Return the current authenticated identity and JWT expiry.

    Calls ``/Membership/LoggedInUserPermissions`` (cached) to confirm the
    identity has a live session, then introspects the ``AuthManager`` for
    the JWT expiry. The user label is the configured Radar username (we do
    not currently round-trip the user record to fetch a display name).

    Returns:
        WhoAmI: identity summary + token expiry.

    Errors:
        - RadarAuthError: if authentication fails (token issuance / refresh).
        - RadarServerError: if Radar is unreachable or returns 5xx.
    """
    perms = await _fetch_permissions(client)
    # AuthManager has been populated by the cached fetch above.
    expiry = client._auth.expiry  # noqa: SLF001 - intentional introspection
    return WhoAmI(
        is_root=perms.is_root,
        user_label=client.config.user,
        env=client.env,
        token_expires_at=expiry,
        global_permission_count=len(perms.global_permissions),
        product_group_count=len(perms.product_groups),
    )


# --------------------------------------------------------------------------- #
# radar_permissions
# --------------------------------------------------------------------------- #
async def radar_permissions(client: RadarClient) -> UserPermissions:
    """Return the full LoggedInUserPermissions response for the calling user.

    The response is cached for 60 seconds in the ``permissions`` cache;
    repeated calls within the TTL return the same object without hitting
    Radar. Use ``radar_refresh_cache`` (when available) or wait out the TTL
    to force a fresh read.

    Returns:
        UserPermissions: ``{is_root, global_permissions[], product_groups[]}``.

    Errors:
        - RadarAuthError: bad/expired credentials.
        - RadarServerError: Radar 5xx.
    """
    return await _fetch_permissions(client)


# --------------------------------------------------------------------------- #
# radar_health
# --------------------------------------------------------------------------- #
async def radar_health(client: RadarClient) -> HealthStatus:
    """Probe Radar reachability and JWT validity.

    Calls ``/User/GetUsername`` - the lightest authenticated GET the radar
    UI uses (src/test/network/user.ts:6). A 2xx response means: (a) Radar
    is reachable from this host, (b) DNS/TLS are healthy, and (c) our JWT
    (or refresh path) is working. We previously probed
    ``/Product/GetAllProducts?limit=1`` but that action does not accept a
    ``limit`` query param (ASP.NET silently ignored it), so the probe
    loaded the entire product catalog each time.

    Returns:
        HealthStatus: ``{ok, env, base_url, probe_path, detail}``.
        ``ok=False`` carries the exception summary in ``detail`` rather
        than raising - the whole point of a health check is to never throw.
    """
    base_url = client.config.base_url
    try:
        await client.get(_HEALTH_PROBE_PATH)
    except RadarError as exc:
        _LOG.info("health_probe_failed", env=client.env, error=str(exc))
        return HealthStatus(
            ok=False,
            env=client.env,
            base_url=base_url,
            probe_path=_HEALTH_PROBE_PATH,
            detail=f"{type(exc).__name__}: {exc}",
        )
    return HealthStatus(
        ok=True,
        env=client.env,
        base_url=base_url,
        probe_path=_HEALTH_PROBE_PATH,
        detail="reachable",
    )


# --------------------------------------------------------------------------- #
# radar_list_groups
# --------------------------------------------------------------------------- #
async def radar_list_groups(client: RadarClient) -> GroupsListing:
    """List every global Group and every ProductGroup template with counts.

    Calls ``/Membership/Groups``. Returns counts only (number of permissions,
    number of users) - to drill into a specific group's permission list or
    members, use the future ``radar_get_group`` tool (not yet built) or hit
    ``/Membership/Group?groupId=N`` via ``radar_raw``.

    Returns:
        GroupsListing: ``{user_groups[], product_groups[]}``.

    Errors:
        - RadarAuthError, RadarServerError.
    """
    raw = await client.get(_GROUPS_PATH)
    return GroupsListing.model_validate(raw)


# --------------------------------------------------------------------------- #
# radar_get_my_product_access
# --------------------------------------------------------------------------- #
async def radar_get_my_product_access(client: RadarClient) -> MyProductAccess:
    """Return the calling user's per-product access roll-up.

    Walks the cached LoggedInUserPermissions response and emits one entry
    per (product_id, group_name) binding. Does NOT resolve product names -
    that would require an extra ``/Product/GetAllProducts`` round-trip per
    product; callers who need names can correlate against the products list
    themselves.

    For ROOT users the entries list reflects only EXPLICIT product bindings
    (since ROOT users implicitly have access to every product). The
    ``is_root`` flag is the signal to use for "has access to all products".

    Returns:
        MyProductAccess: ``{is_root, entries[]}``.

    Errors:
        - RadarAuthError, RadarServerError.
    """
    perms = await _fetch_permissions(client)
    entries: list[ProductAccess] = []
    for pg in perms.product_groups:
        for pid in pg.product_ids:
            entries.append(
                ProductAccess(
                    product_id=pid,
                    product_name=None,
                    group_name=pg.name,
                    permissions=list(pg.permissions),
                ),
            )
    return MyProductAccess(is_root=perms.is_root, entries=entries)


# --------------------------------------------------------------------------- #
# radar_check_permission
# --------------------------------------------------------------------------- #
async def radar_check_permission(
    client: RadarClient,
    args: CheckPermissionInput,
) -> CheckPermissionResult:
    """Dry-run: would the current user be authorized for ``<permission>``?

    Mirrors the backend's AuthorizationFilter logic against the cached
    LoggedInUserPermissions response. The target endpoint is NEVER invoked -
    this is a pure client-side computation, safe to call repeatedly.

    **ADVISORY ONLY for ``via_path='global'`` results.** The MCP cannot
    introspect the backend's ``[ProductAction]`` controller-method metadata,
    so it does not know which permission strings demand a per-product
    binding at runtime. A permission that is only held in a global Group
    will be reported as ``allowed=True via_path='global'`` here, but the
    real backend call will still be **denied** if the target endpoint is
    decorated with ``[ProductAction]`` and no per-product binding exists.
    To get a faithful verdict for product-scoped permissions, always pass
    ``product_id``. See ``radar-client/src/hooks/helpers/permissions.ts``
    (the canonical client-side reference) - it evaluates ``{endpoint,
    productId}`` pairs together for any per-product call.

    Decision order matches the backend's non-ProductAction path:

    1. If the user is in ROOT - allowed via 'ROOT'.
    2. Else if ``permission`` is in ``global_permissions`` - allowed via
       'global' (with the caveat above).
    3. Else if ``product_id`` is supplied AND some ProductGroup holds the
       permission AND the user is bound to ``product_id`` via that group -
       allowed via 'product'.
    4. Else - denied with a specific reason.

    The permission string is compared case-INsensitively against the cached
    catalog (radar-client tests at src/hooks/helpers/permissions.test.ts
    use mixed-case strings like ``'ProductController/ProductMethod1'``).
    We lower-case both sides to match.

    Args:
        permission: e.g. ``'membershipcontroller/adduserstoproduct'``.
        product_id: optional product ID for per-product checks.

    Returns:
        CheckPermissionResult: ``{allowed, reason, via_path, via_group?}``.

    Errors:
        - RadarAuthError, RadarServerError on the underlying perms fetch.
    """
    perms = await _fetch_permissions(client)
    needle = args.permission.strip().lower()

    if perms.is_root:
        return CheckPermissionResult(
            allowed=True,
            reason="User is in ROOT - full bypass.",
            via_path="ROOT",
            via_group="ROOT",
        )

    if needle in {p.lower() for p in perms.global_permissions}:
        reason = f"Permission '{needle}' granted by a global Group."
        if args.product_id is None:
            reason += (
                " NOTE: this dry-run cannot detect whether the target backend "
                "endpoint is decorated with [ProductAction]. If it is, the call "
                "will still be denied without a per-product binding. Re-run "
                "with product_id to get a per-product verdict."
            )
        return CheckPermissionResult(
            allowed=True,
            reason=reason,
            via_path="global",
            via_group=None,
        )

    if args.product_id is None:
        # Could still be granted per-product, but caller didn't ask.
        held_in_any_pg = any(
            needle in {p.lower() for p in pg.permissions}
            for pg in perms.product_groups
        )
        if held_in_any_pg:
            reason = (
                f"Permission '{needle}' is held via a ProductGroup, but no "
                "product_id was supplied - cannot confirm per-product binding."
            )
        else:
            reason = (
                f"Permission '{needle}' is not held globally or via any "
                "ProductGroup the user belongs to."
            )
        return CheckPermissionResult(
            allowed=False,
            reason=reason,
            via_path="none",
            via_group=None,
        )

    for pg in perms.product_groups:
        if needle not in {p.lower() for p in pg.permissions}:
            continue
        if args.product_id in pg.product_ids:
            return CheckPermissionResult(
                allowed=True,
                reason=(
                    f"Permission '{needle}' granted by ProductGroup "
                    f"'{pg.name}' which is bound to product {args.product_id}."
                ),
                via_path="product",
                via_group=pg.name,
            )

    # Did the user hold the permission via SOME group but not for this product?
    holding_groups = [
        pg.name
        for pg in perms.product_groups
        if needle in {p.lower() for p in pg.permissions}
    ]
    if holding_groups:
        reason = (
            f"Permission '{needle}' is held via ProductGroup(s) "
            f"{holding_groups}, but the user is not bound to product "
            f"{args.product_id} through any of them."
        )
    else:
        reason = (
            f"Permission '{needle}' is not held by the user globally or via "
            "any ProductGroup."
        )
    return CheckPermissionResult(
        allowed=False, reason=reason, via_path="none", via_group=None,
    )


# --------------------------------------------------------------------------- #
# MCP registration.
# --------------------------------------------------------------------------- #
def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register every permissions tool against the MCP server.

    The MCP SDK is duck-typed so this module imports cleanly in tests
    without instantiating an MCP server.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(name="radar_whoami", description=radar_whoami.__doc__ or "")
    async def _whoami_tool() -> WhoAmI:
        return await radar_whoami(client)

    @decorator(name="radar_permissions", description=radar_permissions.__doc__ or "")
    async def _permissions_tool() -> UserPermissions:
        return await radar_permissions(client)

    @decorator(name="radar_health", description=radar_health.__doc__ or "")
    async def _health_tool() -> HealthStatus:
        return await radar_health(client)

    @decorator(name="radar_list_groups", description=radar_list_groups.__doc__ or "")
    async def _list_groups_tool() -> GroupsListing:
        return await radar_list_groups(client)

    @decorator(
        name="radar_get_my_product_access",
        description=radar_get_my_product_access.__doc__ or "",
    )
    async def _my_access_tool() -> MyProductAccess:
        return await radar_get_my_product_access(client)

    @decorator(
        name="radar_check_permission",
        description=radar_check_permission.__doc__ or "",
    )
    async def _check_perm_tool(
        permission: str,
        product_id: int | None = None,
    ) -> CheckPermissionResult:
        return await radar_check_permission(
            client,
            CheckPermissionInput(permission=permission, product_id=product_id),
        )
