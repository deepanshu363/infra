"""``radar_raw`` escape-hatch tool.

Direct authenticated call to any Radar endpoint. Use when no first-class
tool exists yet, or when chasing an unusual response shape.

* GET requests skip the write-guard (still audited at INFO).
* POST/PUT/PATCH/DELETE go through ``client.write_guard`` so PROD writes
  require ``confirm_prod_write=True`` and are recorded in the audit log.

The tool is exposed via the standard ``register(server, client)`` pattern.
"""

from __future__ import annotations

from typing import TYPE_CHECKING, Any, Literal

from pydantic import BaseModel, Field

from radar_mcp.logging_setup import get_logger

if TYPE_CHECKING:
    from radar_mcp.client import RadarClient


_LOG = get_logger(__name__)


_WRITE_METHODS = frozenset({"POST", "PUT", "PATCH", "DELETE"})


class RadarRawInput(BaseModel):
    """Input schema for ``radar_raw``."""

    method: Literal["GET", "POST", "PUT", "PATCH", "DELETE"] = Field(
        ..., description="HTTP method.",
    )
    path: str = Field(
        ...,
        description="API path beginning with '/', e.g. '/api/Product/GetAllProducts'.",
    )
    body: dict[str, Any] | None = Field(
        default=None, description="JSON-encodable request body (POST/PUT/PATCH).",
    )
    query: dict[str, Any] | None = Field(
        default=None, description="Query-string parameters.",
    )
    confirm_prod_write: bool = Field(
        default=False,
        description=(
            "Required True on PROD for write methods. Claude must NEVER auto-set "
            "this; ask the user via AskUserQuestion first."
        ),
    )


async def radar_raw(
    client: RadarClient,
    args: RadarRawInput,
) -> Any:  # noqa: ANN401 - raw passthrough
    """Direct authenticated call to a Radar endpoint.

    For write methods on PROD, requires ``confirm_prod_write=True``; the
    operation summary is recorded in the audit log either way.
    """
    method = args.method.upper()
    op_summary = f"{method} {args.path}"

    if method in _WRITE_METHODS:
        await client.write_guard(
            tool_name="radar_raw",
            op_summary=op_summary,
            confirm_prod_write=args.confirm_prod_write,
        )
    else:
        _LOG.info("radar_raw_read", op=op_summary, env=client.env)

    return await client.request(
        method=method,
        path=args.path,
        json=args.body,
        params=args.query,
    )


def register(server: Any, client: RadarClient) -> None:  # noqa: ANN401
    """Register ``radar_raw`` against the MCP server.

    The MCP SDK is duck-typed here so this module can be imported in tests
    without instantiating an MCP server.
    """
    decorator = getattr(server, "tool", None)
    if decorator is None:  # pragma: no cover - SDK version mismatch
        _LOG.warning("server_missing_tool_decorator")
        return

    @decorator(name="radar_raw", description=radar_raw.__doc__ or "")
    async def _radar_raw_tool(
        method: Literal["GET", "POST", "PUT", "PATCH", "DELETE"],
        path: str,
        body: dict[str, Any] | None = None,
        query: dict[str, Any] | None = None,
        confirm_prod_write: bool = False,
    ) -> Any:  # noqa: ANN401
        """MCP entry point for ``radar_raw``."""
        return await radar_raw(
            client,
            RadarRawInput(
                method=method,
                path=path,
                body=body,
                query=query,
                confirm_prod_write=confirm_prod_write,
            ),
        )
