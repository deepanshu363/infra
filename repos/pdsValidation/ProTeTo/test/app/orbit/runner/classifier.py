"""
Failure classifier for the Orbit Jenkins fanout runner.

Takes a console + status + (was_runner_aborted, abort_reason) tuple and
returns a Classification with category, headline, cause, action, runbook
fields suitable for direct rendering in the GChat summary card.

Match semantics
---------------
Substring-based, NOT regex. Each signature can declare:

  match_any           : ANY substring must be present in the console
  match_all           : ALL substrings must be present
  must_mention_any    : at least one must also be present (additional guard)
  not_match           : if ANY of these substrings is present, rule DOES NOT
                        fire (used to prevent generic rules shadowing more
                        specific ones for the same surface message)

Rules are evaluated in DESCENDING priority order; first match wins.
"""
from __future__ import annotations

from typing import Optional

from .failure_signatures import Signature, signatures
from .log_filter import dedup_error_lines


class Classification:
    """The result of classifying one build's failure.

    Designed for direct consumption by the GChat renderer; field names are
    deliberately operator-facing English.
    """

    __slots__ = (
        "signature_id", "category", "emoji", "headline",
        "cause", "action", "runbook",
        "evidence_line",     # the specific log line that matched (or top error if UNKNOWN)
        "surface_might_say", # the misleading surface message if rule has one
    )

    def __init__(
        self,
        signature_id,
        category,
        emoji,
        headline,
        cause=None,
        action=None,
        runbook=None,
        evidence_line=None,
        surface_might_say=None,
    ):
        self.signature_id = signature_id
        self.category = category
        self.emoji = emoji
        self.headline = headline
        self.cause = cause
        self.action = action
        self.runbook = runbook
        self.evidence_line = evidence_line
        self.surface_might_say = surface_might_say


# --- Pre-defined classifications for runner-issued aborts -----------------
# These are NOT looked up by console match; the orchestrator passes the
# runner_abort_reason and we return the matching Classification directly.

RUNNER_ABORT_CLASSIFICATIONS = {
    "stall": Classification(
        signature_id="__runner_stuck_provisioning",
        category="STUCK_PROVISIONING",
        emoji="🟠",
        headline="User node never connected within 25min provisioning cap",
        cause=(
            "Either the pypeline helper pod is up but no user build node "
            "(NPS VM / SSH agent) ever connected, OR no node-allocation "
            "marker was emitted at all. BuildRecord ID never appeared in "
            "console past the runner's 25min provisioning ceiling."
        ),
        action=(
            "Likely NPS / k8s capacity issue on the affected build label, "
            "or CDA poll stuck waiting on a VM that never came ready. "
            "Check ePortal queue / kubernetes-plugin cloud config / CDA "
            "node pool. See console-tail in the entry for the last calls."
        ),
    ),
    # PR1i: new canonical key for the 60min OVERALL runtime cap. Replaces
    # the old per-class 'timeout'. The 'timeout' key is kept as a back-compat
    # alias below so any caller still passing the old reason still routes
    # to a sensible classification.
    "overall_timeout": Classification(
        signature_id="__runner_overall_timeout",
        category="ABORTED_OVERALL_TIMEOUT",
        emoji="🟠",
        headline="1 hour timeout passed; runner aborted the build",
        cause=(
            "Build was still running 60 min after it left the queue. "
            "Uniform hard cap applied to every parent, child, and normal job."
        ),
        action=(
            "If this work legitimately needs >60min, the runner cap (or its "
            "per-job override) needs to be raised. Check the console-tail in "
            "the entry to see where the build was when the cap fired."
        ),
    ),
    # Back-compat: anything still passing 'timeout' gets the same message.
    "timeout": Classification(
        signature_id="__runner_overall_timeout",
        category="ABORTED_OVERALL_TIMEOUT",
        emoji="🟠",
        headline="1 hour timeout passed; runner aborted the build",
        cause=(
            "Build was still running 60 min after it left the queue. "
            "Uniform hard cap applied to every parent, child, and normal job."
        ),
        action=(
            "If this work legitimately needs >60min, the runner cap (or its "
            "per-job override) needs to be raised. Check the console-tail in "
            "the entry to see where the build was when the cap fired."
        ),
    ),
    "budget": Classification(
        signature_id="__runner_outer_budget",
        category="ABORTED_RUNNER_BUDGET",
        emoji="🟠",
        headline="Outer runner wait expired before this job completed",
        cause="The orchestrator's wall-clock budget for the entire run expired with this job still in flight; Jenkins keeps running it",
        action="Check whether the master job needs a longer outer wait, or whether the job itself runs longer than expected",
    ),
    "stale_build_handle": Classification(
        signature_id="__runner_stale_handle",
        category="RUNNER_ERROR",
        emoji="🟠",
        headline="Runner detected a stale build handle from jenkinsapi",
        cause="block_until_building returned a build that already had a terminal status -- almost certainly the PREVIOUS build of this job",
        action="Likely a jenkinsapi race; transient. Re-trigger the master job",
    ),
    "jenkins_unreachable": Classification(
        signature_id="__runner_jenkins_unreachable",
        category="RUNNER_ERROR",
        emoji="🟠",
        headline="Runner could not reach Jenkins for many consecutive polls",
        cause="Console fetch failed N times in a row; runner gave up tracking this build",
        action="Check Jenkins controller health; the build itself may still complete",
    ),
    "runner_exception": Classification(
        signature_id="__runner_unhandled_exception",
        category="RUNNER_ERROR",
        emoji="🟠",
        headline="Runner abandoned this job due to unhandled exception in its poll loop",
        cause="See captured_errors on the JobResult for the Python exception class and message",
        action="Check runner log for the traceback; the build itself may still complete in Jenkins",
    ),
}


# --- Generic UNKNOWN fallback when no signature matches ------------------

def _unknown_classification(evidence_line: Optional[str]) -> Classification:
    return Classification(
        signature_id="__unknown",
        category="UNKNOWN",
        emoji="❓",
        headline="Unclassified failure",
        cause=evidence_line or "No error line found in console",
        action="Manual triage. If this pattern is recurring, add a signature to failure_signatures.py",
        evidence_line=evidence_line,
    )


# --- The classifier --------------------------------------------------------

class FailureClassifier:
    """Stateless classifier; safe to share one instance across all workers."""

    def __init__(self, sigs=None):
        self._signatures = sigs if sigs is not None else signatures()

    def classify(
        self,
        console_text: str,
        status: str,
        runner_abort_reason: Optional[str] = None,
    ) -> Classification:
        """Return a Classification for a non-SUCCESS build outcome.

        Caller should only invoke for non-SUCCESS (this never returns a
        Classification for a SUCCESS build). SUCCESS rendering goes through
        a separate code path.

        Parameters
        ----------
        console_text : str
            Full console text (or last-known snapshot). May be empty.
        status : str
            The terminal status string from JobExecutor (FAILURE, ABORTED,
            UNSTABLE, STUCK_PROVISIONING, ABORTED_TIMEOUT, ERROR, etc.).
        runner_abort_reason : Optional[str]
            If the runner aborted the build, the abort reason
            (stall / timeout / budget / stale_build_handle /
            jenkins_unreachable / runner_exception). Wins over console match
            because the runner knows authoritatively why it aborted.
        """
        # Runner-issued aborts: short-circuit to the pre-defined classification.
        # Runner knows exactly why it aborted; no need to grep the console.
        if runner_abort_reason and runner_abort_reason in RUNNER_ABORT_CLASSIFICATIONS:
            return RUNNER_ABORT_CLASSIFICATIONS[runner_abort_reason]

        # Console-based classification: walk signatures in priority order.
        # _matches handles all the match_any / match_all / not_match logic.
        if console_text:
            for sig in self._signatures:
                if self._matches(sig, console_text):
                    return self._signature_to_classification(sig, console_text)

        # No signature matched: fall back to best-effort error line extraction.
        # dedup_error_lines is NON-DESTRUCTIVE so the original line is shown.
        evidence = None
        if console_text:
            lines = dedup_error_lines(console_text)
            if lines:
                evidence = lines[0]
        return _unknown_classification(evidence)

    # --- internals ---------------------------------------------------------

    @staticmethod
    def _matches(sig: Signature, console: str) -> bool:
        """Return True iff this signature's match rules all pass for console."""
        # not_match guard: if ANY of these substrings is present, the rule
        # is SUPPRESSED. Used so generic rules don't shadow specific ones
        # that share the same surface message.
        if sig.not_match and any(needle in console for needle in sig.not_match):
            return False

        # match_any: at least one of these substrings must be present
        if sig.match_any and not any(needle in console for needle in sig.match_any):
            return False

        # match_all: ALL must be present
        if sig.match_all and not all(needle in console for needle in sig.match_all):
            return False

        # must_mention_any: at least one additional context substring
        if sig.must_mention_any and not any(
            needle in console for needle in sig.must_mention_any
        ):
            return False

        # If the rule has no positive matchers at all, it matches nothing
        # (defensive against a misconfigured signature in the catalog).
        if not (sig.match_any or sig.match_all):
            return False

        return True

    @staticmethod
    def _signature_to_classification(sig: Signature, console: str) -> Classification:
        """Build a Classification from a matched signature, pulling the first
        matching line out of console as evidence so the operator sees the
        actual text that triggered the match."""
        evidence_line = None
        # The evidence line is the FIRST occurrence of any positive match
        # in the console. This is the line that PROVES this rule applies.
        # We do NOT use the deduper here because we want the verbatim line.
        for needle in list(sig.match_all) + list(sig.match_any):
            idx = console.find(needle)
            if idx != -1:
                # Extract the surrounding line (between two newlines)
                line_start = console.rfind("\n", 0, idx) + 1
                line_end = console.find("\n", idx)
                if line_end == -1:
                    line_end = len(console)
                evidence_line = console[line_start:line_end].strip()
                if evidence_line:
                    break

        return Classification(
            signature_id=sig.id,
            category=sig.category,
            emoji=sig.emoji,
            headline=sig.headline,
            cause=sig.cause,
            action=sig.action,
            runbook=sig.runbook,
            evidence_line=evidence_line,
            surface_might_say=sig.surface_might_say,
        )
