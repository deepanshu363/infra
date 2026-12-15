"""radar-mcp: MCP server exposing the Orbit Radar REST API."""

from radar_mcp.client import RadarClient

__version__ = "0.1.0"

__all__ = ["RadarClient", "__version__"]
