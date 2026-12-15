"""MCP tool modules.

Each submodule exposes ``register(server, client)`` which the server bootstrap
calls at startup. Wave A only registers ``raw_tool``; Wave B agents add the
domain modules (catalog, jobs, builds, bom, ...).
"""
