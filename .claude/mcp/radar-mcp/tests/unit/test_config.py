"""Tests for RadarConfig: env classification, https requirement, log-level."""

from __future__ import annotations

from pathlib import Path

import pytest
from pydantic import ValidationError

from radar_mcp.config import RadarConfig


def _cfg(url: str) -> RadarConfig:
    return RadarConfig(
        base_url=url,
        user="u",
        password="p",  # type: ignore[arg-type]
        audit_log_path=Path("/tmp/audit.log"),  # noqa: S108
    )


@pytest.mark.parametrize(
    ("url", "expected_env"),
    [
        ("https://radar-qa.orbit.corp.entsec.com:8080/v1", "qa"),
        ("https://radar-dev.orbit.corp.entsec.com:8080/v1", "qa"),
        ("https://qa-radar.example.com/v1", "qa"),
        ("https://radar.orbit.corp.entsec.com:8080/v1", "prod"),
        ("https://radar-prod.orbit.corp.entsec.com/v1", "prod"),
    ],
)
def test_env_classification(url: str, expected_env: str) -> None:
    cfg = _cfg(url)
    assert cfg.env == expected_env
    assert cfg.is_prod == (expected_env == "prod")


def test_http_url_rejected() -> None:
    with pytest.raises(ValidationError):
        _cfg("http://radar-qa.orbit.corp.entsec.com/v1")


def test_trailing_slash_stripped() -> None:
    cfg = _cfg("https://radar-qa.orbit.corp.entsec.com/v1/")
    assert cfg.base_url.endswith("/v1")
    assert not cfg.base_url.endswith("/")


def test_log_level_validation() -> None:
    cfg = RadarConfig(
        base_url="https://radar-qa.x/v1",
        user="u",
        password="p",  # type: ignore[arg-type]
        log_level="debug",
        audit_log_path=Path("/tmp/audit.log"),  # noqa: S108
    )
    assert cfg.log_level == "DEBUG"
    with pytest.raises(ValidationError):
        RadarConfig(
            base_url="https://radar-qa.x/v1",
            user="u",
            password="p",  # type: ignore[arg-type]
            log_level="TRACE",
            audit_log_path=Path("/tmp/audit.log"),  # noqa: S108
        )


def test_password_redaction_via_secretstr() -> None:
    cfg = _cfg("https://radar-qa.x/v1")
    # SecretStr.__repr__ / __str__ must not leak.
    assert "p" not in repr(cfg.password)
    assert cfg.password.get_secret_value() == "p"
