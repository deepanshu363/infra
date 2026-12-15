"""MCP server bootstrap.

Constructs config + http client + auth manager + cache + audit + RadarClient,
imports every ``tools/*`` module that exposes ``register(server, client)``,
and starts the stdio loop.

Wave A registers only the ``radar_raw`` escape-hatch tool. Wave B agents will
drop additional ``tools/<domain>_tools.py`` modules and add them to
``_TOOL_MODULES`` below.
"""

from __future__ import annotations

import importlib
import sys
from typing import TYPE_CHECKING

import httpx
from pydantic import ValidationError

from radar_mcp.audit import AuditLogger
from radar_mcp.auth import AuthManager
from radar_mcp.cache import RadarCache
from radar_mcp.client import RadarClient
from radar_mcp.config import RadarConfig
from radar_mcp.errors import RadarConfigError
from radar_mcp.logging_setup import configure_logging, get_logger

if TYPE_CHECKING:
    pass

_LOG = get_logger(__name__)

# Tool modules that Wave A ships with. Wave B agents add to this list.
_TOOL_MODULES: tuple[str, ...] = (
    "radar_mcp.tools.raw_tool",
    "radar_mcp.tools.notifications_tools",
    "radar_mcp.tools.buildsystem_tools",
    "radar_mcp.tools.servers_tools",
    "radar_mcp.tools.permissions_tools",
    "radar_mcp.tools.bom_tools",
    "radar_mcp.tools.tests_tools",
    "radar_mcp.tools.jenkins_callbacks_tools",
    "radar_mcp.tools.promotion_tools",
    "radar_mcp.tools.buildsystem_jobs_tools",
    "radar_mcp.tools.builds_tools",
    "radar_mcp.tools.composite_tools",
)


def _load_config() -> RadarConfig:
    """Load and validate configuration; map validation errors to RadarConfigError."""
    try:
        return RadarConfig()  # type: ignore[call-arg]
    except ValidationError as exc:
        msg = f"Invalid Radar MCP configuration:\n{exc}"
        raise RadarConfigError(msg) from exc


def _register_tools(server: object, client: RadarClient) -> int:
    """Import every tool module and call its ``register(server, client)``.

    Returns:
        the number of modules registered.
    """
    n = 0
    for mod_name in _TOOL_MODULES:
        mod = importlib.import_module(mod_name)
        register = getattr(mod, "register", None)
        if register is None:
            _LOG.warning("tool_module_missing_register", module=mod_name)
            continue
        register(server, client)
        n += 1
    return n


async def serve() -> None:
    """Boot the MCP server and run the stdio loop until shutdown."""
    try:
        config = _load_config()
    except RadarConfigError as exc:
        # Print to stderr (not structlog) so the operator sees it even
        # before logging is configured.
        sys.stderr.write(f"[radar-mcp] startup error: {exc}\n")
        sys.exit(2)

    configure_logging(config.log_level)
    _LOG.info(
        "starting",
        env=config.env,
        base_url=config.base_url,
        auth_mode=config.auth_mode,
    )

    # Build the dependency graph.
    http_client = httpx.AsyncClient(timeout=config.request_timeout_sec)
    auth = AuthManager(config, http_client)
    cache = RadarCache()
    audit = AuditLogger(config)
    client = RadarClient(config, auth, cache, audit, http_client=http_client)

    # Import the MCP SDK lazily so tests / --help don't require it.
    try:
        from mcp.server import Server
        from mcp.server.stdio import stdio_server
    except ImportError as exc:  # pragma: no cover - real runtime dependency
        sys.stderr.write(
            "[radar-mcp] mcp SDK not installed; install with `uv sync` and retry.\n"
            f"  underlying error: {exc}\n",
        )
        sys.exit(3)

    server: Server = Server("radar-mcp")
    n_modules = _register_tools(server, client)
    _LOG.info("tools_registered", modules=n_modules)

    async with client:
        async with stdio_server() as (read_stream, write_stream):
            await server.run(
                read_stream,
                write_stream,
                server.create_initialization_options(),
            )
