"""Exception hierarchy for the Radar MCP.

Every error carries a message intended both for logs and for the LLM that sees
the tool error. The write-guard errors in particular include explicit
instructions to Claude so it does the right thing.
"""

from __future__ import annotations


class RadarError(Exception):
    """Base class for every Radar MCP exception."""


class RadarConfigError(RadarError):
    """Raised when configuration is missing or invalid (startup-time)."""


class RadarAuthError(RadarError):
    """Raised on 401/403 from Radar or when an auth flow fails."""


class RadarNotFoundError(RadarError):
    """Raised on 404. Captures the resource type and id for clarity."""

    def __init__(self, resource: str, identifier: object) -> None:
        """Build a 404 error.

        Args:
            resource: human label, e.g. ``"BuildSystemJob"``.
            identifier: id, key, or path that was not found.
        """
        self.resource = resource
        self.identifier = identifier
        super().__init__(f"{resource} not found: {identifier!r}")


class RadarConflictError(RadarError):
    """Raised on 409 (e.g. ``BomIsLockedException``)."""


class RadarServerError(RadarError):
    """Raised on 5xx from Radar. Carries the correlation id when available."""

    def __init__(self, message: str, *, correlation_id: str | None = None) -> None:
        """Build a 5xx error, optionally carrying a Radar correlation id."""
        self.correlation_id = correlation_id
        full = f"{message} (correlation_id={correlation_id})" if correlation_id else message
        super().__init__(full)


class RadarValidationError(RadarError):
    """Raised on 400 from Radar with the validation messages parsed out."""

    def __init__(self, message: str, *, details: object | None = None) -> None:
        """Build a 400 error with parsed validation details."""
        self.details = details
        super().__init__(message)


class RadarProdWriteRequiresConfirmation(RadarError):
    """Raised when a write tool is invoked on PROD without explicit confirmation.

    The message is written specifically so Claude knows what to do next:
    ask the user via ``AskUserQuestion``, then re-call with
    ``confirm_prod_write=True`` only after explicit human approval.
    """

    def __init__(self, op_summary: str) -> None:
        """Build the write-blocked error.

        Args:
            op_summary: one-sentence description of the would-be operation.
        """
        self.op_summary = op_summary
        super().__init__(
            f"PROD write blocked. Operation: {op_summary}. "
            "Do NOT auto-set confirm_prod_write=True. Ask the user via "
            "AskUserQuestion with the exact operation summary in the question text, "
            "and only re-call with confirm_prod_write=True after explicit user yes."
        )


class RadarProdScriptForbidden(RadarError):
    """Raised when a script-console tool is invoked on PROD.

    Unlike write tools, this one cannot be confirmed past - script-console
    access on PROD is denied outright by this MCP.
    """

    def __init__(self) -> None:
        """Build the script-forbidden error."""
        super().__init__(
            "radar_run_script_on_server and radar_bulk_run_script are blocked outright "
            "on PROD. Use the jenkins-job skill directly if Jenkins script-console "
            "access is truly required and approved."
        )
