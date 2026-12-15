"""Append-only JSON-lines audit log for write operations and PROD blocks.

Every line is a self-contained JSON object so a tail-and-grep workflow works.
Writes are serialized within this process via an ``asyncio.Lock``; the parent
directory is created on first use, and the file is created mode ``0o600``.
"""

from __future__ import annotations

import json
import os
from datetime import datetime, timezone
from pathlib import Path
from typing import TYPE_CHECKING, Literal

import asyncio

from radar_mcp.logging_setup import get_logger

if TYPE_CHECKING:
    from radar_mcp.config import RadarConfig


_LOG = get_logger(__name__)

AuditStatus = Literal["success", "fail", "blocked"]


class AuditLogger:
    """Append-only JSON-lines audit logger."""

    def __init__(self, config: RadarConfig) -> None:
        """Build the audit logger.

        Args:
            config: runtime config; we read ``audit_log_path``, ``env``,
                ``user`` from it.
        """
        self._config = config
        self._path: Path = config.audit_log_path
        self._lock = asyncio.Lock()
        self._initialized = False

    def _ensure_file(self) -> None:
        """Create the parent dir and an empty file with restrictive mode."""
        if self._initialized and self._path.exists():
            return
        parent = self._path.parent
        parent.mkdir(parents=True, exist_ok=True)
        if not self._path.exists():
            # Create with restrictive mode if the OS supports it.
            try:
                # os.O_CREAT | os.O_WRONLY; mode honored only on first creation.
                fd = os.open(
                    str(self._path),
                    os.O_CREAT | os.O_WRONLY,
                    0o600,
                )
                os.close(fd)
            except OSError:
                # Best-effort: fall back to plain touch.
                self._path.touch(exist_ok=True)
        self._initialized = True

    async def log_write(
        self,
        tool_name: str,
        op_summary: str,
        status: AuditStatus,
        confirm_prod_write: bool | None,
        error: BaseException | None = None,
    ) -> None:
        """Append one audit record.

        Args:
            tool_name: e.g. ``"radar_create_job"``.
            op_summary: short human-readable description.
            status: ``success`` | ``fail`` | ``blocked``.
            confirm_prod_write: True / False for write tools on PROD;
                None on QA (logged as ``"n/a"``).
            error: optional exception to record class + message.
        """
        record: dict[str, object] = {
            "timestamp": datetime.now(tz=timezone.utc).isoformat(),
            "env": self._config.env,
            "tool_name": tool_name,
            "op_summary": op_summary,
            "status": status,
            "confirm_prod_write": (
                "n/a" if confirm_prod_write is None else bool(confirm_prod_write)
            ),
            "user": self._config.user,
        }
        if error is not None:
            record["error_class"] = type(error).__name__
            record["error_message"] = str(error)

        line = json.dumps(record, separators=(",", ":"), default=str)

        async with self._lock:
            self._ensure_file()
            # Sync write inside the async lock - audit volume is low, the
            # cost of a thread pool round-trip per line isn't worth it.
            with self._path.open("a", encoding="utf-8") as fh:
                fh.write(line + "\n")
        _LOG.info(
            "audit_recorded",
            tool_name=tool_name,
            status=status,
            env=self._config.env,
        )
