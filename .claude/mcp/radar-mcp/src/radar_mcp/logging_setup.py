"""Structlog setup with secret-redaction processor.

Anything that walks through this pipeline gets its password / token / bearer
strings replaced with ``"<redacted>"`` before being serialized. This is the
single chokepoint for redaction; do not bypass it.
"""

from __future__ import annotations

import logging
import re
from typing import TYPE_CHECKING, Any

import structlog

if TYPE_CHECKING:
    from structlog.typing import EventDict, WrappedLogger

_REDACT = "<redacted>"

# Match common JWT shapes (3 dot-separated base64url segments).
_JWT_RE = re.compile(r"eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+")

# Match ``Bearer <token>`` substrings.
_BEARER_RE = re.compile(r"(?i)(bearer\s+)([A-Za-z0-9._-]+)")

# Key names whose values must always be redacted regardless of content.
_SENSITIVE_KEYS = frozenset(
    {
        "password",
        "token",
        "jwt",
        "authorization",
        "bearer",
        "secret",
        "api_key",
        "apikey",
        "credential",
        "credentials",
        "radar_password",
        "radar_token",
    }
)


def _scrub_value(value: Any) -> Any:  # noqa: ANN401
    """Best-effort redaction of strings without changing other types."""
    if isinstance(value, str):
        v = _JWT_RE.sub(_REDACT, value)
        v = _BEARER_RE.sub(rf"\1{_REDACT}", v)
        return v
    if isinstance(value, dict):
        return {k: _scrub_dict_entry(k, v) for k, v in value.items()}
    if isinstance(value, list):
        return [_scrub_value(v) for v in value]
    return value


def _scrub_dict_entry(key: object, value: Any) -> Any:  # noqa: ANN401
    """Redact a dict entry, honoring the sensitive-key list."""
    if isinstance(key, str) and key.lower() in _SENSITIVE_KEYS:
        return _REDACT
    return _scrub_value(value)


def redact_secrets(
    _logger: WrappedLogger,
    _method: str,
    event_dict: EventDict,
) -> EventDict:
    """Structlog processor that redacts secrets in keys and free-text fields."""
    cleaned: EventDict = {}
    for k, v in event_dict.items():
        if isinstance(k, str) and k.lower() in _SENSITIVE_KEYS:
            cleaned[k] = _REDACT
        else:
            cleaned[k] = _scrub_value(v)
    return cleaned


def configure_logging(level: str = "INFO") -> None:
    """Idempotent structlog + stdlib-logging configuration."""
    logging.basicConfig(
        format="%(message)s",
        level=level.upper(),
    )
    structlog.configure(
        processors=[
            structlog.contextvars.merge_contextvars,
            structlog.processors.add_log_level,
            structlog.processors.TimeStamper(fmt="iso", utc=True),
            redact_secrets,
            structlog.processors.JSONRenderer(),
        ],
        wrapper_class=structlog.make_filtering_bound_logger(
            logging.getLevelName(level.upper()),
        ),
        logger_factory=structlog.PrintLoggerFactory(),
        cache_logger_on_first_use=True,
    )


def get_logger(name: str) -> structlog.stdlib.BoundLogger:
    """Return a structlog logger by name."""
    return structlog.get_logger(name)
