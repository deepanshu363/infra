"""
Exception hierarchy for the master-builds runner.

Used by job_executor and the runner orchestrator to distinguish
retry-eligible transient errors from terminal config/usage errors,
and from our own deliberate aborts (timeout / stall / runner budget).
"""


class RunnerError(Exception):
    """Base for every error raised by the runner package."""


class TransientError(RunnerError):
    """Retry-eligible: network blip, Jenkins crumb expiry, Radar 5xx, ..."""


class JenkinsApiError(TransientError):
    """jenkinsapi call failed in a way that may succeed on retry."""


class RadarApiError(TransientError):
    """Radar HTTP call failed in a way that may succeed on retry."""


class ConfigError(RunnerError):
    """Bad input / config — never retry, surface to user immediately."""


# --- Deliberate aborts the runner itself issues -------------------------------
# These are NOT failures of the runner; they are how the runner controls
# wall-clock budget and stuck-provisioning. They flow back to the summary as
# distinct statuses so triagers can tell them apart from Jenkins-side failures.

class RunnerAbort(RunnerError):
    """Base for runner-issued aborts."""

    abort_status = "ABORTED_RUNNER"


class JobTimeout(RunnerAbort):
    """Overall wall-clock ceiling (default 60min) exceeded; runner called build.stop().

    PR1i: renamed user-facing status from ABORTED_TIMEOUT to
    ABORTED_OVERALL_TIMEOUT so the GChat card distinguishes this from
    Jenkins-side ABORTED (user-cancelled) and STUCK_PROVISIONING.
    """

    abort_status = "ABORTED_OVERALL_TIMEOUT"


class ProvisioningStall(RunnerAbort):
    """Build never advanced past node-provisioning within provisioning timeout
    (default 25min); runner aborted."""

    abort_status = "STUCK_PROVISIONING"


class RunnerBudgetExceeded(RunnerAbort):
    """Outer orchestrator wait() expired with this job's future still pending."""

    abort_status = "ABORTED_RUNNER_BUDGET"
