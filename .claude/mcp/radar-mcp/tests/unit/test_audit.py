"""Tests for AuditLogger: JSON-lines shape, parent-dir creation, redaction."""

from __future__ import annotations

import json
from pathlib import Path

import pytest

from radar_mcp.audit import AuditLogger
from radar_mcp.config import RadarConfig


def _cfg(audit_path: Path, env: str = "qa") -> RadarConfig:
    base = (
        "https://radar-qa.orbit.corp.entsec.com:8080/v1"
        if env == "qa"
        else "https://radar.orbit.corp.entsec.com:8080/v1"
    )
    return RadarConfig(
        base_url=base,
        user="svc-test",
        password="should-not-appear",  # type: ignore[arg-type]
        audit_log_path=audit_path,
    )


@pytest.mark.asyncio
async def test_parent_dir_auto_created(tmp_path: Path) -> None:
    nested = tmp_path / "a" / "b" / "audit.log"
    audit = AuditLogger(_cfg(nested))
    await audit.log_write("radar_create_job", "create job foo", "success", confirm_prod_write=None)
    assert nested.parent.is_dir()
    assert nested.exists()


@pytest.mark.asyncio
async def test_jsonl_record_shape(tmp_path: Path) -> None:
    path = tmp_path / "audit.log"
    audit = AuditLogger(_cfg(path, env="qa"))
    await audit.log_write(
        tool_name="radar_create_job",
        op_summary="create job foo in product P",
        status="success",
        confirm_prod_write=None,
    )
    lines = path.read_text(encoding="utf-8").splitlines()
    assert len(lines) == 1
    rec = json.loads(lines[0])
    for key in ("timestamp", "env", "tool_name", "op_summary", "status", "confirm_prod_write", "user"):
        assert key in rec, f"missing key: {key}"
    assert rec["env"] == "qa"
    assert rec["tool_name"] == "radar_create_job"
    assert rec["status"] == "success"
    # On QA, confirm_prod_write is logged as the string "n/a".
    assert rec["confirm_prod_write"] == "n/a"
    assert rec["user"] == "svc-test"


@pytest.mark.asyncio
async def test_prod_blocked_records_confirm_false(tmp_path: Path) -> None:
    path = tmp_path / "audit.log"
    audit = AuditLogger(_cfg(path, env="prod"))
    await audit.log_write(
        tool_name="radar_create_job",
        op_summary="create job",
        status="blocked",
        confirm_prod_write=False,
    )
    rec = json.loads(path.read_text(encoding="utf-8").splitlines()[0])
    assert rec["status"] == "blocked"
    assert rec["confirm_prod_write"] is False
    assert rec["env"] == "prod"


@pytest.mark.asyncio
async def test_password_does_not_leak_into_audit(tmp_path: Path) -> None:
    path = tmp_path / "audit.log"
    audit = AuditLogger(_cfg(path))
    await audit.log_write(
        tool_name="radar_raw",
        op_summary="POST /api/Membership/Authenticate",
        status="success",
        confirm_prod_write=None,
    )
    body = path.read_text(encoding="utf-8")
    assert "should-not-appear" not in body


@pytest.mark.asyncio
async def test_error_class_recorded(tmp_path: Path) -> None:
    path = tmp_path / "audit.log"
    audit = AuditLogger(_cfg(path))
    await audit.log_write(
        tool_name="radar_raw",
        op_summary="POST /x",
        status="fail",
        confirm_prod_write=None,
        error=ValueError("boom"),
    )
    rec = json.loads(path.read_text(encoding="utf-8").splitlines()[0])
    assert rec["error_class"] == "ValueError"
    assert "boom" in rec["error_message"]


@pytest.mark.asyncio
async def test_multiple_writes_append(tmp_path: Path) -> None:
    path = tmp_path / "audit.log"
    audit = AuditLogger(_cfg(path))
    for i in range(5):
        await audit.log_write(
            tool_name="t",
            op_summary=f"op-{i}",
            status="success",
            confirm_prod_write=None,
        )
    lines = path.read_text(encoding="utf-8").splitlines()
    assert len(lines) == 5
    for i, line in enumerate(lines):
        assert json.loads(line)["op_summary"] == f"op-{i}"
