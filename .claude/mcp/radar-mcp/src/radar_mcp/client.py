"""Async HTTP client wrapping httpx with retry, auth, error mapping, and policy guards.

This is the single chokepoint every domain tool uses to talk to Radar.
Three reasons it exists:

1. **Auth**: pulls a bearer from ``AuthManager`` and refreshes once on 401.
2. **Error mapping**: 400/401/403/404/409/5xx -> typed ``Radar*Error``.
3. **Policy**: ``write_guard`` is the SINGLE source of truth for QA/PROD write
   policy. Every domain tool calls it before mutating. ``assert_not_prod_script``
   does the same for the two script-console tools.

The ``confirm_prod_write`` flag flows from the MCP tool boundary in to here;
no module other than this one should examine it.
"""

from __future__ import annotations

import time
from contextlib import suppress
from typing import TYPE_CHECKING, Any, Self

import httpx
from tenacity import (
    AsyncRetrying,
    retry_if_exception_type,
    stop_after_attempt,
    wait_exponential,
)

from radar_mcp.errors import (
    RadarAuthError,
    RadarConflictError,
    RadarNotFoundError,
    RadarProdScriptForbidden,
    RadarProdWriteRequiresConfirmation,
    RadarServerError,
    RadarValidationError,
)
from radar_mcp.logging_setup import get_logger

if TYPE_CHECKING:
    from collections.abc import Iterable

    from radar_mcp.audit import AuditLogger
    from radar_mcp.auth import AuthManager
    from radar_mcp.cache import RadarCache
    from radar_mcp.config import RadarConfig


_LOG = get_logger(__name__)

_RETRYABLE_STATUSES = frozenset({502, 503, 504})


class _RetryableStatus(Exception):
    """Internal sentinel: a 5xx we want tenacity to retry on."""

    def __init__(self, status: int) -> None:
        self.status = status
        super().__init__(f"retryable status {status}")


class RadarClient:
    """The single HTTP client every Radar tool uses."""

    def __init__(
        self,
        config: RadarConfig,
        auth: AuthManager,
        cache: RadarCache,
        audit: AuditLogger,
        http_client: httpx.AsyncClient | None = None,
    ) -> None:
        """Wire up the client.

        Args:
            config: validated configuration.
            auth: token manager. Owns the JWT lifecycle.
            cache: shared TTL cache container (used by composite tools).
            audit: write-audit logger.
            http_client: optional shared ``httpx.AsyncClient`` (handy for
                tests via ``respx``). If omitted, a fresh one is constructed
                in ``__aenter__`` and closed in ``__aexit__``.
        """
        self._config = config
        self._auth = auth
        self._cache = cache
        self._audit = audit
        self._http = http_client
        self._owns_http = http_client is None

    # ------------------------------------------------------------------ #
    # Properties so tools can reach the shared helpers without imports.
    # ------------------------------------------------------------------ #
    @property
    def config(self) -> RadarConfig:
        """Runtime configuration."""
        return self._config

    @property
    def cache(self) -> RadarCache:
        """Shared TTL-cache container."""
        return self._cache

    @property
    def audit(self) -> AuditLogger:
        """Write-audit logger."""
        return self._audit

    @property
    def env(self) -> str:
        """Convenience: ``'qa'`` or ``'prod'``."""
        return self._config.env

    @property
    def http(self) -> httpx.AsyncClient:
        """The active httpx.AsyncClient. Raises if not entered yet."""
        if self._http is None:
            msg = "RadarClient.http accessed before __aenter__/init."
            raise RuntimeError(msg)
        return self._http

    # ------------------------------------------------------------------ #
    # Context manager lifecycle.
    # ------------------------------------------------------------------ #
    async def __aenter__(self) -> Self:
        """Construct an httpx.AsyncClient if one wasn't injected."""
        if self._http is None:
            self._http = httpx.AsyncClient(timeout=self._config.request_timeout_sec)
        return self

    async def __aexit__(self, exc_type: object, exc: object, tb: object) -> None:
        """Close the httpx.AsyncClient if we own it."""
        if self._owns_http and self._http is not None:
            await self._http.aclose()
            self._http = None

    # ------------------------------------------------------------------ #
    # Workhorse request.
    # ------------------------------------------------------------------ #
    async def request(
        self,
        method: str,
        path: str,
        *,
        json: Any | None = None,  # noqa: ANN401
        params: dict[str, Any] | None = None,
        expect_status: Iterable[int] = (200, 201, 204),
    ) -> Any:  # noqa: ANN401
        """Issue an HTTP request to Radar with full policy applied.

        Args:
            method: HTTP verb (``GET``, ``POST``, ...).
            path: API path beginning with ``/`` (e.g. ``/api/Product/GetAllProducts``).
            json: JSON-encodable body.
            params: query parameters.
            expect_status: tuple of acceptable status codes. Anything else
                triggers retry (5xx subset) or error mapping (4xx/other 5xx).

        Returns:
            Parsed JSON body, or ``None`` for ``204`` responses.

        Raises:
            RadarAuthError, RadarNotFoundError, RadarConflictError,
            RadarValidationError, RadarServerError.
        """
        url = f"{self._config.base_url}{path}"
        expected = frozenset(expect_status)

        # Outer tenacity retry covers 502/503/504. Internally we raise
        # _RetryableStatus to signal "retry me".
        async for attempt in AsyncRetrying(
            stop=stop_after_attempt(3),
            wait=wait_exponential(multiplier=0.5, min=0.5, max=4),
            retry=retry_if_exception_type(_RetryableStatus),
            reraise=True,
        ):
            with attempt:
                return await self._single_request(method, url, path, json, params, expected)
        # Unreachable; tenacity always returns or raises.
        msg = "tenacity loop exited without value"
        raise RuntimeError(msg)

    async def _single_request(  # noqa: PLR0913
        self,
        method: str,
        url: str,
        path_for_log: str,
        json: Any,  # noqa: ANN401
        params: dict[str, Any] | None,
        expected: frozenset[int],
    ) -> Any:  # noqa: ANN401
        """One round-trip, with the on-401-refresh-once policy."""
        token = await self._auth.get_token()
        headers = {"Authorization": f"Bearer {token}"}
        start = time.monotonic()
        resp = await self.http.request(
            method.upper(),
            url,
            headers=headers,
            json=json,
            params=params,
        )
        duration_ms = int((time.monotonic() - start) * 1000)

        # On 401: refresh and retry exactly once (still within this attempt).
        if resp.status_code == 401:  # noqa: PLR2004
            _LOG.info(
                "request_unauthorized_refreshing",
                method=method.upper(),
                path=path_for_log,
                duration_ms=duration_ms,
            )
            self._auth.invalidate()
            token = await self._auth.get_token()
            headers["Authorization"] = f"Bearer {token}"
            start = time.monotonic()
            resp = await self.http.request(
                method.upper(),
                url,
                headers=headers,
                json=json,
                params=params,
            )
            duration_ms = int((time.monotonic() - start) * 1000)

        _LOG.info(
            "request_complete",
            method=method.upper(),
            path=path_for_log,
            status=resp.status_code,
            duration_ms=duration_ms,
        )

        if resp.status_code in expected:
            if resp.status_code == 204:  # noqa: PLR2004
                return None
            if not resp.content:
                return None
            try:
                return resp.json()
            except ValueError:
                return resp.text

        self._raise_for_status(resp)
        # _raise_for_status always raises; this is unreachable.
        return None

    def _raise_for_status(self, resp: httpx.Response) -> None:
        """Map a non-expected status to the appropriate ``Radar*Error``."""
        status = resp.status_code
        body_preview = ""
        with suppress(Exception):
            body_preview = resp.text[:500]

        if status == 400:  # noqa: PLR2004
            details: object | None = None
            with suppress(Exception):
                details = resp.json()
            raise RadarValidationError(
                f"Radar 400 validation error: {body_preview!r}",
                details=details,
            )
        if status in {401, 403}:
            raise RadarAuthError(f"Radar {status} on {resp.request.url.path}: {body_preview!r}")
        if status == 404:  # noqa: PLR2004
            raise RadarNotFoundError(
                resource=str(resp.request.url.path),
                identifier=str(resp.request.url.query) or "(no query)",
            )
        if status == 409:  # noqa: PLR2004
            raise RadarConflictError(f"Radar 409 conflict: {body_preview!r}")
        if status in _RETRYABLE_STATUSES:
            raise _RetryableStatus(status)
        if 500 <= status < 600:  # noqa: PLR2004
            correlation = resp.headers.get("X-Correlation-Id") or resp.headers.get(
                "X-Request-Id",
            )
            raise RadarServerError(
                f"Radar {status} server error: {body_preview!r}",
                correlation_id=correlation,
            )
        # Other unexpected statuses (e.g. 418) - treat as server error so
        # callers see a structured exception.
        raise RadarServerError(f"Radar unexpected status {status}: {body_preview!r}")

    # ------------------------------------------------------------------ #
    # Convenience verbs.
    # ------------------------------------------------------------------ #
    async def get(
        self,
        path: str,
        *,
        params: dict[str, Any] | None = None,
        expect_status: Iterable[int] = (200,),
    ) -> Any:  # noqa: ANN401
        """GET wrapper around ``request``."""
        return await self.request("GET", path, params=params, expect_status=expect_status)

    async def post(
        self,
        path: str,
        *,
        json: Any | None = None,  # noqa: ANN401
        params: dict[str, Any] | None = None,
        expect_status: Iterable[int] = (200, 201, 204),
    ) -> Any:  # noqa: ANN401
        """POST wrapper around ``request``."""
        return await self.request(
            "POST", path, json=json, params=params, expect_status=expect_status,
        )

    async def put(
        self,
        path: str,
        *,
        json: Any | None = None,  # noqa: ANN401
        params: dict[str, Any] | None = None,
        expect_status: Iterable[int] = (200, 204),
    ) -> Any:  # noqa: ANN401
        """PUT wrapper around ``request``."""
        return await self.request(
            "PUT", path, json=json, params=params, expect_status=expect_status,
        )

    async def patch(
        self,
        path: str,
        *,
        json: Any | None = None,  # noqa: ANN401
        params: dict[str, Any] | None = None,
        expect_status: Iterable[int] = (200, 204),
    ) -> Any:  # noqa: ANN401
        """PATCH wrapper around ``request``."""
        return await self.request(
            "PATCH", path, json=json, params=params, expect_status=expect_status,
        )

    async def delete(
        self,
        path: str,
        *,
        params: dict[str, Any] | None = None,
        expect_status: Iterable[int] = (200, 204),
    ) -> Any:  # noqa: ANN401
        """DELETE wrapper around ``request``."""
        return await self.request(
            "DELETE", path, params=params, expect_status=expect_status,
        )

    # ------------------------------------------------------------------ #
    # Policy gates - the single source of truth for QA/PROD write rules.
    # ------------------------------------------------------------------ #
    async def write_guard(
        self,
        tool_name: str,
        op_summary: str,
        confirm_prod_write: bool,
    ) -> None:
        """Enforce env-aware write policy. Audit the outcome either way.

        Args:
            tool_name: the MCP tool name (for the audit record).
            op_summary: one-sentence description of the write.
            confirm_prod_write: caller's flag; must be ``True`` on PROD.

        Raises:
            RadarProdWriteRequiresConfirmation: PROD + ``confirm_prod_write=False``.
        """
        if self._config.env == "qa":
            await self._audit.log_write(
                tool_name=tool_name,
                op_summary=op_summary,
                status="success",
                confirm_prod_write=None,
            )
            return

        # PROD branch.
        if not confirm_prod_write:
            await self._audit.log_write(
                tool_name=tool_name,
                op_summary=op_summary,
                status="blocked",
                confirm_prod_write=False,
            )
            raise RadarProdWriteRequiresConfirmation(op_summary)

        await self._audit.log_write(
            tool_name=tool_name,
            op_summary=op_summary,
            status="success",
            confirm_prod_write=True,
        )
        _LOG.warning(
            "prod_write_executed",
            tool_name=tool_name,
            op_summary=op_summary,
            env="prod",
        )

    def assert_not_prod_script(self, tool_name: str) -> None:
        """Block script-console tools when targeting PROD.

        Use from ``radar_run_script_on_server`` / ``radar_bulk_run_script``.
        Cannot be confirmed past - PROD script execution is denied outright.

        Args:
            tool_name: for diagnostics.

        Raises:
            RadarProdScriptForbidden: on PROD.
        """
        if self._config.env == "prod":
            _LOG.warning("prod_script_blocked", tool_name=tool_name)
            raise RadarProdScriptForbidden
