"""Entry point for ``python -m radar_mcp`` / ``radar-mcp`` console script."""

from __future__ import annotations

import argparse
import asyncio
import sys

from radar_mcp import __version__


def _build_parser() -> argparse.ArgumentParser:
    """Construct the CLI argument parser."""
    parser = argparse.ArgumentParser(
        prog="radar-mcp",
        description="MCP server for the Orbit Radar REST API.",
    )
    parser.add_argument(
        "--version",
        action="version",
        version=f"radar-mcp {__version__}",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    """Run the MCP server. Returns a process exit code."""
    parser = _build_parser()
    parser.parse_args(argv)

    # Import lazily so ``--help`` / ``--version`` do not require all deps.
    from radar_mcp.server import serve

    try:
        asyncio.run(serve())
    except KeyboardInterrupt:
        return 130
    return 0


if __name__ == "__main__":
    sys.exit(main())
