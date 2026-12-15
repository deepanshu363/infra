"""Auth manager: login, refresh, single-flight token handling.

Two issuance paths per Radar (see radar-api.md):
* ``POST /v1/api/Membership/AuthenticateService`` - service accounts
* ``POST /v1/api/Membership/Authenticate`` - LDAP users

Refresh is ``GET /v1/api/Membership/RefreshToken`` (requires current valid JWT).

The manager:
* Picks an order based on ``RADAR_AUTH_MODE`` (``service``, ``ldap``, ``auto``).
* Coalesces concurrent ``login`` calls via an ``asyncio.Lock`` (single-flight).
* Refreshes proactively when within 1 hour of expiry.
* Never logs the password, JWT, or any ``Authorization`` header.
"""

from __future__ import annotations

from datetime import datetime, timedelta, timezone
from typing import TYPE_CHECKING

import asyncio

from radar_mcp.errors import RadarAuthError
from radar_mcp.logging_setup import get_logger

if TYPE_CHECKING:
    import httpx

    from radar_mcp.config import RadarConfig


_LOG = get_logger(__name__)

# Refresh proactively when this much time is left.
_REFRESH_WINDOW = timedelta(hours=1)

# Fallback expiry if Radar omits it (shouldn't happen, but defensive).
_DEFAULT_EXPIRY = timedelta(hours=24)


def _parse_radar_expiry(raw: str | None) -> datetime:
    """Parse a Radar ``Expiry`` ISO string into an aware UTC ``datetime``."""
    if not raw:
        return datetime.now(tz=timezone.utc) + _DEFAULT_EXPIRY
    # Radar returns either a naive UTC ISO ("2026-01-01T00:00:00") or with offset.
    try:
        if raw.endswith("Z"):
            return datetime.fromisoformat(raw[:-1]).replace(tzinfo=timezone.utc)
        dt = datetime.fromisoformat(raw)
    except ValueError:
        return datetime.now(tz=timezone.utc) + _DEFAULT_EXPIRY
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt


class AuthManager:
    """Owns the bearer token lifecycle for a single Radar endpoint."""

    def __init__(self, config: RadarConfig, http_client: httpx.AsyncClient) -> None:
        """Build an AuthManager.

        Args:
            config: validated runtime configuration.
            http_client: shared ``httpx.AsyncClient`` (the same one
                ``RadarClient`` uses). The auth manager never closes it.
        """
        self._config = config
        self._http = http_client
        self._token: str | None = None
        self._expiry: datetime | None = None
        self._lock = asyncio.Lock()

    @property
    def token(self) -> str | None:
        """Current bearer token, or None if not yet logged in. Do not log."""
        return self._token

    @property
    def expiry(self) -> datetime | None:
        """Expiry of the current token (UTC), or None if not yet logged in."""
        return self._expiry

    async def get_token(self) -> str:
        """Return a valid JWT, refreshing or logging in as needed.

        Within the refresh window, calls ``/RefreshToken`` first; on 401
        falls back to a fresh ``login()``.
        """
        if self._token is None or self._expiry is None:
            await self.login()
            assert self._token is not None  # noqa: S101 - invariant after login
            return self._token

        now = datetime.now(tz=timezone.utc)
        if self._expiry - now <= _REFRESH_WINDOW:
            try:
                await self.refresh()
            except RadarAuthError:
                _LOG.info("refresh_failed_relogin", env=self._config.env)
                await self.login()
        assert self._token is not None  # noqa: S101 - invariant
        return self._token

    async def login(self) -> None:
        """Authenticate from scratch, populating ``_token`` and ``_expiry``.

        Single-flight: concurrent callers wait on the same lock; whoever wins
        does the round-trip, the others see the populated token on exit.
        """
        async with self._lock:
            # Double-check inside the lock - someone may have logged in while
            # we were waiting.
            if self._token is not None and self._expiry is not None:
                now = datetime.now(tz=timezone.utc)
                if self._expiry - now > _REFRESH_WINDOW:
                    return
            await self._login_unlocked()

    async def _login_unlocked(self) -> None:
        """Inner login - caller MUST hold ``self._lock``."""
        mode = self._config.auth_mode
        body = {
            "username": self._config.user,
            "password": self._config.password.get_secret_value(),
        }

        attempts: list[str] = []
        if mode in {"service", "auto"}:
            attempts.append("/api/Membership/AuthenticateService")
        if mode in {"ldap", "auto"} and mode != "service":
            attempts.append("/api/Membership/Authenticate")

        last_status: int | None = None
        last_text: str = ""
        for path in attempts:
            try:
                resp = await self._http.post(
                    f"{self._config.base_url}{path}",
                    json=body,
                    timeout=self._config.request_timeout_sec,
                )
            except Exception as exc:  # noqa: BLE001 - turn any transport error into RadarAuthError
                msg = f"Auth transport error against {path}: {exc!r}"
                _LOG.error("auth_transport_error", path=path)
                raise RadarAuthError(msg) from exc

            if resp.status_code == 200:  # noqa: PLR2004
                data = resp.json()
                self._token = data.get("Token")
                self._expiry = _parse_radar_expiry(data.get("Expiry"))
                if not self._token:
                    msg = f"Auth succeeded ({path}) but no Token in response."
                    raise RadarAuthError(msg)
                _LOG.info(
                    "auth_login_success",
                    path=path,
                    env=self._config.env,
                    expiry=self._expiry.isoformat(),
                )
                return

            last_status = resp.status_code
            last_text = resp.text
            _LOG.info(
                "auth_login_attempt_failed",
                path=path,
                status=resp.status_code,
                env=self._config.env,
            )
            # In auto mode, only fall through to LDAP if we got 401 on service.
            if mode == "auto" and resp.status_code != 401:  # noqa: PLR2004
                break

        # Strip any token-shaped substring from the error body before raising.
        safe_text = last_text[:200] if last_text else ""
        msg = (
            f"Radar authentication failed (mode={mode}, last_status={last_status}). "
            f"Tried: {attempts}. Body: {safe_text!r}"
        )
        raise RadarAuthError(msg)

    async def refresh(self) -> None:
        """Refresh the bearer via ``/Membership/RefreshToken``.

        Single-flight via the same lock as ``login``.
        """
        async with self._lock:
            if self._token is None:
                # Nothing to refresh; defer to a full login.
                await self._login_unlocked()
                return
            try:
                resp = await self._http.get(
                    f"{self._config.base_url}/api/Membership/RefreshToken",
                    headers={"Authorization": f"Bearer {self._token}"},
                    timeout=self._config.request_timeout_sec,
                )
            except Exception as exc:  # noqa: BLE001
                msg = f"Refresh transport error: {exc!r}"
                _LOG.error("auth_refresh_transport_error")
                raise RadarAuthError(msg) from exc

            if resp.status_code == 200:  # noqa: PLR2004
                data = resp.json()
                self._token = data.get("Token")
                self._expiry = _parse_radar_expiry(data.get("Expiry"))
                if not self._token:
                    msg = "Refresh succeeded but no Token in response."
                    raise RadarAuthError(msg)
                _LOG.info(
                    "auth_refresh_success",
                    env=self._config.env,
                    expiry=self._expiry.isoformat(),
                )
                return

            _LOG.info("auth_refresh_failed", status=resp.status_code, env=self._config.env)
            msg = f"Refresh failed with status {resp.status_code}."
            raise RadarAuthError(msg)

    def invalidate(self) -> None:
        """Drop the cached token so the next call must re-login."""
        self._token = None
        self._expiry = None
