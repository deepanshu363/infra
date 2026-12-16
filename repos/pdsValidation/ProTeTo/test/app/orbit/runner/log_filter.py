"""
Non-destructive console log filtering.

Replaces the lossy substitution-based filter at
``ProTeTo/utils/filter_logs.py`` for runner output. The legacy filter
substitutes ``\\d+`` -> 'X' and URLs -> 'URL' BEFORE returning lines,
producing the famous "X Client Error: Not Found for url: URL" mess in
GChat.

This module:
  1. Uses the substituted form ONLY for deduplication (the hash key).
  2. Returns the ORIGINAL line text so the operator sees the real URL,
     status code, file path, etc.
  3. Strips timestamp + log-level prefixes for readability without
     touching the actual message content.

The legacy ``utils.filter_logs.filter_logs`` is still imported by
``trigger_master_builds.py`` for the parent-failure ``error_message`` path;
the new code uses ``dedup_error_lines`` here instead.
"""
from __future__ import annotations

import re
from collections import OrderedDict
from typing import List


# Lines containing these substrings are skipped entirely. Add new
# noise patterns here as pipeline-common log formats evolve.
_NOISE_SUBSTRINGS = (
    "Did you forget the `def` keyword",
    "WARN [node()] getUserId()",
    "ERROR [node()] currentBuild.result : FAILURE",
    "ERROR [utils.stageFinal()]",
    "currentBuild.result: FAILURE",
    "PREBUILD: Body Properties",
    "PREBUILD: Error Properties:",
    "DEBUG [node()] env.BUILD_COMMENT",
    "[rethrow.sendErrorNotification()]",
    "COMPILE: Body Properties",
    "DEBUG [notify.notifyBuild()]",
    "COMPILE: Error Properties:",
    "DEBUG [radar.updateJobStatusInRadar()]",
    "DEBUG [radar.markBuildStep()]",
    "suppressed:",
    "updateJobStatusInRadar",
    "Sending email",
    "updateBuildMileStoneInRadar",
    "[buildStatus:FAILED]",
    "DELIVERY: Body Properties",
    "[radar.addBuildSigningInRadar()]",
    "DELIVERY : markBuildComplete",
    '"StepResult":',
    "INFO [node()]",
    "PACKAGE: Body Properties",
    "INFO: Parsing the logfile:",
    # Pipeline housekeeping
    "[Pipeline] {",
    "[Pipeline] }",
    "[Pipeline] // ",
    "Finished: ",                # Jenkins "Finished: FAILURE" line
    # Common pipeline-common decorator chatter
    "Masking supported pattern",
    "Loading library orbit",
    "FSSCM.checkout",
    "FSSCM.check completed",
)


# Lines that don't match these substrings are filtered out.
_ERROR_KEYWORDS = (
    "error", "exception", "failed", "fatal",
    "aborted", "refused", "denied", "timeout",
    "traceback", "cannot", "not found",
)


# Prefixes to strip BEFORE displaying the line (purely cosmetic, never alters
# the substantive message). Each is a regex anchored at line start.
_PREFIX_PATTERNS = (
    re.compile(r"^\[\d{4}-\d{2}-\d{2}T[\d:.]+Z?\]\s*"),   # ISO 8601 timestamp
    re.compile(r"^\[\d{1,2}:\d{2}:[\d.]+\]\s*"),           # HH:MM:SS.fff
    re.compile(r"^\d{4}-\d{2}-\d{2}\s+\d{1,2}:\d{2}:[\d,.]+\s+--\s+[\w-]+\s+--\s+\w+\s+--\s*"),
    re.compile(r"^(?:DEBUG|INFO|WARN|WARNING|ERROR|FATAL|CRITICAL)\s+\[.*?\]\s*"),
    re.compile(r"^(?:DEBUG|INFO|WARN|WARNING|ERROR|FATAL|CRITICAL):\s*"),
)


def _strip_prefixes(line: str) -> str:
    """Remove timestamp / log-level decorations without touching the message."""
    out = line
    # Apply in order; a line may have a timestamp THEN a log level.
    for pat in _PREFIX_PATTERNS:
        out = pat.sub("", out, count=1)
    return out


def _is_noise(line: str) -> bool:
    """True iff this line should be dropped entirely (pure pipeline chatter)."""
    return any(noise in line for noise in _NOISE_SUBSTRINGS)


def _is_error_like(line_lower: str) -> bool:
    """True iff this line contains at least one error-indicating keyword."""
    return any(kw in line_lower for kw in _ERROR_KEYWORDS)


# Substitution patterns used ONLY to compute dedup keys -- the result is
# never returned to the caller. Two lines that differ only by a build
# number or a timestamp collapse to the same key, so we report each
# distinct error class only once.
_DEDUP_NUMBER_RE = re.compile(r"\d+")
_DEDUP_URL_RE = re.compile(r"https?://\S+")
_DEDUP_PATH_RE = re.compile(r"/\S+/")
_DEDUP_HEX_RE = re.compile(r"\b[0-9a-fA-F]{8,}\b")


def _dedup_key(line: str) -> str:
    """Compute a dedup key from a line by stripping variable bits.

    NEVER returned to the caller; used only as the hash key for
    OrderedDict membership.
    """
    key = _DEDUP_NUMBER_RE.sub("#", line)
    key = _DEDUP_URL_RE.sub("<url>", key)
    key = _DEDUP_PATH_RE.sub("<path>", key)
    key = _DEDUP_HEX_RE.sub("<hex>", key)
    return key


def dedup_error_lines(console_text: str, max_lines: int = 12) -> List[str]:
    """Return a deduplicated list of error-like lines from console_text.

    Lines are returned VERBATIM (with only timestamp/log-level prefixes
    stripped for readability). Two lines that differ only in numbers, URLs,
    or paths are treated as duplicates and only the first occurrence is
    returned.

    Parameters
    ----------
    console_text : str
        Raw console text (may be empty).
    max_lines : int
        Maximum number of distinct lines to return (default 12).

    Returns
    -------
    List[str]
        Distinct error lines in the order they appeared in the console.
    """
    if not console_text:
        return []

    # OrderedDict preserves insertion order so the first occurrence wins.
    seen = OrderedDict()

    for raw_line in console_text.splitlines():
        line = _strip_prefixes(raw_line).rstrip()
        if not line:
            continue
        if _is_noise(line):
            continue
        if not _is_error_like(line.lower()):
            continue

        key = _dedup_key(line)
        if key in seen:
            continue
        seen[key] = line
        if len(seen) >= max_lines:
            break

    return list(seen.values())


def primary_error_line(console_text: str) -> str:
    """Return the single most-useful error line, or empty string.

    Convenience wrapper for the common case of "I just want one line of
    evidence to show the operator." Currently returns the FIRST distinct
    error line; future versions may rank by error severity.
    """
    lines = dedup_error_lines(console_text, max_lines=1)
    return lines[0] if lines else ""


# --- PR1i: console tail for runner-abort messages ---------------------------
#
# When the runner aborts a build (provisioning stall OR overall timeout),
# we want the GChat card to show the LAST few console lines so the
# operator sees where the build was stuck without opening Jenkins.
#
# Distinct from dedup_error_lines: that returns ERROR-like lines from
# anywhere in the console (good for triage of completed failures). This
# returns the TAIL of the console regardless of error-likeness, so the
# operator sees the last call/loop the build was in.

# Pure-housekeeping lines we drop even from the tail, since they convey
# no signal about where the build was stuck.
_TAIL_NOISE_SUBSTRINGS = (
    "[Pipeline] {",
    "[Pipeline] }",
    "[Pipeline] // ",
    "[Pipeline] echo",
    "[Pipeline] script",
    "[Pipeline] stage",
    "[Pipeline] node",
    "[Pipeline] withCredentials",
    "[Pipeline] timeout",
    "[Pipeline] withEnv",
    "[Pipeline] sh",
    "Masking supported pattern",
)


def _is_tail_noise(line: str) -> bool:
    return any(noise in line for noise in _TAIL_NOISE_SUBSTRINGS)


def tail_meaningful_lines(console_text: str, n: int = 10) -> List[str]:
    """Return the last `n` non-empty, non-pure-housekeeping console lines.

    Used by the runner when it aborts a build (provisioning stall or
    overall timeout) so the operator sees where the build was when the
    abort fired -- e.g. polling CDA getJobStatus, waiting on signing
    server, downloading artifacts.

    Lines are returned VERBATIM (with only timestamp / log-level prefixes
    stripped for readability; same cleaner as dedup_error_lines).

    Parameters
    ----------
    console_text : str
        Raw console text (may be empty).
    n : int
        Maximum number of tail lines to return (default 10).

    Returns
    -------
    List[str]
        Tail lines in original (top-down) order.
    """
    if not console_text or n <= 0:
        return []
    tail: List[str] = []
    # Walk from the end so we can stop as soon as we have n. The whole
    # console may be many MB; this avoids materialising every line first.
    for raw_line in reversed(console_text.splitlines()):
        line = _strip_prefixes(raw_line).rstrip()
        if not line:
            continue
        if _is_tail_noise(line):
            continue
        tail.append(line)
        if len(tail) >= n:
            break
    tail.reverse()  # restore top-down order
    return tail
