"""Pydantic-settings configuration loaded from environment variables."""

from __future__ import annotations

from pathlib import Path
from typing import Literal

from pydantic import Field, SecretStr, computed_field, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class RadarConfig(BaseSettings):
    """Runtime configuration for the Radar MCP.

    All values come from environment variables prefixed with ``RADAR_``.
    The base URL is also used to classify the target as QA vs PROD, which
    in turn drives the write-guard policy.
    """

    model_config = SettingsConfigDict(
        env_prefix="RADAR_",
        env_file=None,
        extra="ignore",
        case_sensitive=False,
    )

    base_url: str = Field(..., description="Radar base URL, e.g. https://radar-qa.../v1")
    user: str = Field(..., description="Radar username (service or LDAP)")
    password: SecretStr = Field(..., description="Radar password; never logged")

    auth_mode: Literal["service", "ldap", "auto"] = Field(
        default="auto",
        description="Auth strategy: 'service' (AuthenticateService only), "
        "'ldap' (Authenticate only), or 'auto' (service first, fall back to ldap on 401).",
    )

    request_timeout_sec: int = Field(default=30, ge=1, le=600)
    cache_ttl_sec: int = Field(default=300, ge=1)
    log_level: str = Field(default="INFO")
    audit_log_path: Path = Field(
        default=Path(".claude/state/radar-mcp-audit.log"),
        description="JSON-lines audit log path; auto-created with mode 0o600.",
    )

    @field_validator("base_url")
    @classmethod
    def _require_https(cls, v: str) -> str:
        """Reject http:// URLs - all Radar traffic must be TLS."""
        if not v.startswith("https://"):
            msg = f"RADAR_BASE_URL must start with https:// (got: {v!r})"
            raise ValueError(msg)
        return v.rstrip("/")

    @field_validator("log_level")
    @classmethod
    def _validate_log_level(cls, v: str) -> str:
        """Coerce log level to upper-case and validate."""
        up = v.upper()
        if up not in {"DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL"}:
            msg = f"Invalid RADAR_LOG_LEVEL: {v!r}"
            raise ValueError(msg)
        return up

    @computed_field  # type: ignore[prop-decorator]
    @property
    def env(self) -> Literal["qa", "prod"]:
        """Classify the target environment from the base URL.

        URL contains ``-qa.`` or ``-dev.`` or ``qa-`` -> ``qa``; else ``prod``.
        """
        low = self.base_url.lower()
        if "-qa." in low or "-dev." in low or "qa-" in low:
            return "qa"
        return "prod"

    @computed_field  # type: ignore[prop-decorator]
    @property
    def is_prod(self) -> bool:
        """True when this MCP is talking to a PROD Radar instance."""
        return self.env == "prod"
