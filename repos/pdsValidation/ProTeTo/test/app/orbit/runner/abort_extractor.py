"""
Smart abort-cause extractor (PR1q: raw console lines in detail_lines).

Each known abort/failure pattern returns:
  (pattern_id, short_line, detail_lines)

  * pattern_id   : short id (e.g. 'cda_vm_stall') for telemetry/grouping
  * short_line   : one operator-facing line for the GChat card rollup
                   (interpretive — same one PR1k put in bottomLabel)
  * detail_lines : up to 10 RAW verbatim console lines lifted from the
                   build log, most-recent first. NO synthesized
                   'Diagnosis:' / 'Recommended:' / 'Pipeline-common:'
                   templates -- the operator sees actual log text.

For UNKNOWN (no pattern matched) the fallback uses smart error-line
extraction: last Python traceback as an atomic block + strong-signal
error/exception/HTTP-4xx-5xx lines, deduped and capped at 10.

API
---
  extract_abort_cause(console_text) -> (pattern_id, short_line, detail_lines)
  extract_abort_cause_safe(console_text) -> same, never raises
"""
from __future__ import annotations

import re
from typing import Callable, Dict, List, Optional, Tuple

from .log_filter import dedup_error_lines, tail_meaningful_lines


# ---------------------------------------------------------------------------
# Shared helpers
# ---------------------------------------------------------------------------

_ANSI_RE = re.compile(r"\x1b\[[0-9;?]*[ -/]*[@-~]")


def _strip_ansi(s: str) -> str:
    """Strip ANSI escape sequences (CSI / SGR / cursor moves)."""
    if not s:
        return s
    return _ANSI_RE.sub("", s)


def _truncate_line(line: str, n: int = 200) -> str:
    if not line:
        return ""
    line = _strip_ansi(line).rstrip()
    if len(line) <= n:
        return line
    return line[: n - 1] + "…"


def _re_first(pattern: str, text: str, group: int = 1, flags: int = 0) -> str:
    """Find first match of a regex group in text, or empty string."""
    m = re.search(pattern, text, flags)
    if not m:
        return ""
    try:
        return m.group(group).strip()
    except (IndexError, AttributeError):
        return ""


def _re_count(pattern: str, text: str, flags: int = 0) -> int:
    return len(re.findall(pattern, text, flags))


# ---------------------------------------------------------------------------
# Raw-line extraction core (used by UNKNOWN and by per-pattern fallbacks)
# ---------------------------------------------------------------------------

MAX_LINES = 10
MAX_TB_LINES = 6

_INCLUDE_PATTERNS = [
    r"(?<![A-Za-z])ERROR(?![A-Za-z])",
    r"(?<![A-Za-z])(FAILED|FAILURE)(?![A-Za-z])",
    r"\bException(?:\s|:|$)",
    r"\b[A-Z][A-Za-z0-9_]*(Error|Exception)\b\s*:",
    r"Traceback \(most recent call last\):",
    r"\b(404|401|403|409|429|500|502|503|504)\b\s+(Client|Server)\s+Error",
    r"HTTPError\b",
    r"\b(Connection refused|Connection reset|Connection timed out|Connection aborted)\b",
    r"\b(timed out|timeout)\b\s*(after|waiting|exceeded)",
    r"\bPermission denied\b",
    r"\b(cannot find|No such (file|directory|host|table)|not found)\b",
    r'"Status"\s*:\s*"Error"',
    r'"error"\s*:\s*"',
    r'"errors?"\s*:\s*\[',
    r"(?i)\bstage\b.*\b(failed|aborted)\b",
    r"(?i)\bbuild step .*\bfailed\b",
    r"(?i)\baborted by\b",
    r"(?i)\bbuild (was )?aborted\b",
    r"exit code\s+[1-9][0-9]*",
    r"(returned|exited with) non-?zero",
    r"Process exited with code\s+[1-9]",
    r"Finished:\s+(FAILURE|ABORTED|UNSTABLE)",
    r"AssertionError\b",
    r"(?i)fatal:?\s+",
    r"(?i)\bpanic:\s+",
    r"(?i)\bOOMKilled\b|\bOutOfMemoryError\b|\bMemory cgroup out of memory\b",
    r"(?i)\bSegmentation fault\b|\bcore dumped\b",
    r"(?i)access denied|unauthorized|forbidden",
    r"(?i)\bnot authori[sz]ed\b",
    r"(?i)\b(could not|unable to|failed to)\s+(connect|resolve|authenticate|download|upload|create|delete|read|write|find|open|locate|load|start|stop|provision|allocate|reserve|lease)",
    r"\bnot reachable\b|\bunreachable\b",
    r"\b(npm|pip|yarn|mvn|gradle)\s+ERR(OR)?!",
    r"(?i)\bdocker:\s+error\b",
    r"(?i)\bImagePullBackOff\b|\bCrashLoopBackOff\b|\bErrImagePull\b",
    r"(?i)\bcompilation failed\b|\bsyntax error\b",
    r"(?i)\btest(s)?\s+failed\b|\b\d+\s+(test|spec)s?\s+failed\b",
    r"(?i)\bsignature (verification )?failed\b|\bchecksum (mismatch|failed)\b",
]

_EXCLUDE_PATTERNS = [
    r"^\s*\[Pipeline\]",
    r"^\s*\+\s+(set\s+[+-]x|/|cd\s|export\s)",
    r"^\s*DEBUG[:\s]",
    r"^\s*INFO[:\s]",
    r"^\s*\[\d{1,2}:\d{2}:\d{2}(\.\d+)?\]\s+INFO\b",
    r"^\s*\[\d{1,2}:\d{2}:\d{2}(\.\d+)?\]\s+DEBUG\b",
    r"^\s*Masking supported pattern matches",
    r"^\s*Loading library\b",
    r"^\s*FSSCM\.",
    r"^\s*Processed \d+ files",
    r"^\s*Still waiting to schedule",
    r"^\s*All nodes of label",
    r"^\s*Agent\s+\S+\s+is provisioned from template",
    r"^\s*Running on\s+\S+\s+in\s+/",
    r"^\s*Looking in indexes:",
    r"^\s*Collecting\s+\S",
    r"^\s*Using cached\s+http",
    r"^\s*Downloading\s+http",
    r"^\s*Requirement already satisfied",
    r"^\s*Successfully installed\b",
    r"^\s*Successfully uninstalled\b",
    r"^\s*Attempting uninstall:",
    r"^\s*Found existing installation:",
    r"^\s*Uninstalling\s+\S+:",
    r"^\s*Removing file or directory",
    r"^\s*changing mode of\s+/",
    r"^\s*Installing collected packages:",
    r"Link requires a different Python",
    r"^\s*Did you forget the `def` keyword",
    r"^\s*Obtained\s+\S+\s+from git",
    r"^\s*Started by\b",
    r"^\s*originally caused by:",
    r"(?i)deprecat(ed|ion)",
    r"(?i)^\s*notice:",
    r"(?i)Retrying\b\s*\(Retry\(",
    r"^\s*Timeout set to expire",
    r"^\s*Using pip\s+\d",
    r"^\s*at\s+(java|sun|jdk|org\.jenkins|hudson|jenkins|com\.cloudbees)\.",
    r"^\s*\.{3}\s+\d+\s+more\s*$",
    r"^\s*$",
]

_INCLUDE_RE = re.compile("|".join(f"(?:{p})" for p in _INCLUDE_PATTERNS))
_EXCLUDE_RE = re.compile("|".join(f"(?:{p})" for p in _EXCLUDE_PATTERNS))
_WARN_HARD_RE = re.compile(
    r"(?i)(^\s*\[?WARN(ING)?\b|\bWARN(ING)?\s*[:\]]|\]\s+WARN(ING)?\b)"
)
_TB_START_RE = re.compile(r"^\s*Traceback \(most recent call last\):\s*$")
_TB_END_RE = re.compile(
    r"^\s*([A-Za-z_][A-Za-z0-9_.]*)(Error|Exception|Interrupt|Exit|Warning):"
)
_TB_FRAME_FILE_RE = re.compile(r'^\s*File "[^"]+", line \d+')
_TS_STRIP_RE = re.compile(r"^\s*\[\d{1,2}:\d{2}:\d{2}(?:\.\d+)?\]\s*")
_JAVA_STACK_RE = re.compile(r"^\s*(at\s+\S+\.|PluginClassLoader for\s)")
_TERMINAL_RE = re.compile(
    r"^(Finished:\s+(FAILURE|ABORTED|UNSTABLE)|ERROR:\s+script returned exit code\s+\d+)\s*$"
)


def _normalize(s: str) -> str:
    s = _TS_STRIP_RE.sub("", s)
    s = re.sub(r"\s+", " ", s).strip().rstrip(".:;,")
    return s.lower()


def _is_excluded(line: str) -> bool:
    if _WARN_HARD_RE.search(line):
        return True
    return bool(_EXCLUDE_RE.search(line))


def _extract_last_traceback(lines: List[str]) -> List[Tuple[int, str]]:
    """Return [(lineno, text)] for the last Python traceback, capped at MAX_TB_LINES."""
    start_idx = -1
    for i in range(len(lines) - 1, -1, -1):
        if _TB_START_RE.match(lines[i]):
            start_idx = i
            break
    if start_idx < 0:
        return []
    block: List[Tuple[int, str]] = [(start_idx, lines[start_idx])]
    for j in range(start_idx + 1, min(len(lines), start_idx + 200)):
        block.append((j, lines[j]))
        if _TB_END_RE.match(lines[j]):
            break
    if len(block) <= MAX_TB_LINES:
        return block
    header = block[0]
    final = block[-1]
    frames = [b for b in block[1:-1] if _TB_FRAME_FILE_RE.match(b[1])]
    keep_frames = (
        frames[-(MAX_TB_LINES - 2):]
        if frames
        else block[1:-1][-(MAX_TB_LINES - 2):]
    )
    return [header, *keep_frames, final]


def _extract_raw_error_lines(
    console_text: str, max_lines: int = MAX_LINES
) -> List[str]:
    """Return up to max_lines RAW verbatim lines from the console that
    look like real failures (errors/exceptions/HTTP-4xx-5xx/tracebacks).

    Most-recent first. Strips ANSI. Drops WARN/WARNING/INFO/DEBUG/Pipeline
    scaffolding. Last traceback is extracted as an atomic block (up to 6
    lines). Falls back to last non-empty/non-excluded lines if no strong
    matches; last-resort returns the literal last non-empty lines.
    """
    if not console_text:
        return []
    text = _strip_ansi(console_text)
    raw_lines = text.splitlines()
    n = len(raw_lines)
    if n == 0:
        return []

    selected: Dict[str, Tuple[int, str]] = {}

    # 1. Last traceback as atomic block
    for ln, txt in _extract_last_traceback(raw_lines):
        if _WARN_HARD_RE.search(txt):
            continue
        key = _normalize(txt)
        if key and key not in selected:
            selected[key] = (ln, txt)

    # 2. Reverse scan for strong-signal lines (latest wins on cap)
    java_stack_run_seen = False
    for i in range(n - 1, -1, -1):
        line = raw_lines[i]
        if not line.strip():
            continue
        if _is_excluded(line):
            if _JAVA_STACK_RE.match(line) and not java_stack_run_seen:
                java_stack_run_seen = True
                key = "__java_stack_representative__"
                if key not in selected:
                    selected[key] = (i, line)
            continue
        if _TERMINAL_RE.match(line):
            key = _normalize(line)
            if key not in selected:
                selected[key] = (i, line)
            continue
        if _INCLUDE_RE.search(line):
            key = _normalize(line)
            if not key:
                continue
            if key not in selected:
                selected[key] = (i, line)
            if len(selected) >= max_lines * 2:
                break

    # 3. Fallback: no matches at all -> last non-empty non-excluded lines
    if not selected:
        tail: List[Tuple[int, str]] = []
        for i in range(n - 1, -1, -1):
            line = raw_lines[i]
            if not line.strip():
                continue
            if _is_excluded(line):
                continue
            tail.append((i, line))
            if len(tail) >= max_lines:
                break
        if not tail:
            # Last resort: literal last N non-empty
            for i in range(n - 1, -1, -1):
                line = raw_lines[i]
                if line.strip():
                    tail.append((i, line))
                    if len(tail) >= max_lines:
                        break
        tail.sort(key=lambda t: t[0])
        # Most-recent first per requirement #4
        tail.reverse()
        return [_truncate_line(t[1]) for t in tail]

    # 4. Rank: prefer failure-window lines, then by recency
    items = list(selected.values())
    failure_window_start = max(0, n - 100)
    items.sort(key=lambda t: (0 if t[0] >= failure_window_start else 1, -t[0]))
    items = items[:max_lines]

    # 5. Output most-recent first
    items.sort(key=lambda t: -t[0])
    return [_truncate_line(t[1]) for t in items]


def _grep_lines(
    console_text: str,
    patterns: List[str],
    max_lines: int = MAX_LINES,
    flags: int = re.IGNORECASE,
) -> List[str]:
    """Return verbatim console lines matching ANY of `patterns`,
    most-recent first, deduped by normalized form, capped at max_lines.
    Drops empty/WARN/INFO/DEBUG/Pipeline scaffolding lines."""
    if not console_text or not patterns:
        return []
    text = _strip_ansi(console_text)
    raw_lines = text.splitlines()
    combined = re.compile("|".join(f"(?:{p})" for p in patterns), flags)
    seen: Dict[str, Tuple[int, str]] = {}
    for i in range(len(raw_lines) - 1, -1, -1):
        line = raw_lines[i]
        if not line.strip():
            continue
        if _WARN_HARD_RE.search(line):
            continue
        if not combined.search(line):
            continue
        key = _normalize(line)
        if not key or key in seen:
            continue
        seen[(key)] = (i, line)
        if len(seen) >= max_lines:
            break
    items = list(seen.values())
    # Most-recent first
    items.sort(key=lambda t: -t[0])
    return [_truncate_line(t[1]) for t in items]


def _merge_capped(
    *lists: List[str], cap: int = MAX_LINES
) -> List[str]:
    """Merge several lists of strings preserving order, dedupe, cap."""
    seen: Dict[str, None] = {}
    out: List[str] = []
    for lst in lists:
        for ln in lst:
            key = _normalize(ln)
            if not key or key in seen:
                continue
            seen[key] = None
            out.append(ln)
            if len(out) >= cap:
                return out
    return out


# ---------------------------------------------------------------------------
# Per-pattern detail extractors -- all return RAW console lines
# ---------------------------------------------------------------------------

def _detail_cda_vm_stall(console: str, groups: Dict[str, str]) -> List[str]:
    """CDA accepted createPod, returned JobGuid, but VM never came ready.
    Lift the actual provision-node command, createPod ack, getJobStatus
    polls (first + last), the abort/interrupt lines."""
    patterns = [
        r"orbit pypeline:.*provision-node[^\n]*",
        r'"POST /Services/Provisioning/CDAAPI/createPod HTTP/1\.\d"\s+\d{3}',
        r'"GET /Services/Provisioning/CDAAPI/getJobStatus\?JobGuid=[0-9a-f-]+ HTTP/1\.\d"\s+\d{3}',
        r"Waiting for node to become ready",
        r"(?i)\bAborted by\b",
        r"CpsFlowExecution\.interrupt",
        r"Sending interrupt signal to process",
        r"Build failed",
        r"ERROR\s*\[node\(\)\]",
        r"Finished:\s+(FAILURE|ABORTED)",
    ]
    lifted = _grep_lines(console, patterns, max_lines=MAX_LINES)
    if not lifted:
        return _extract_raw_error_lines(console, max_lines=MAX_LINES)
    return lifted


def _detail_cda_machine_not_found(
    console: str, groups: Dict[str, str]
) -> List[str]:
    """CDA returned 404 to createPod -- machine name not in catalog.
    Lift the provision command, the 404 line, the JSON error body, the
    Python frames in helpers.py / provision_node.py, the HTTPError, and
    the exit-code line."""
    patterns = [
        r"orbit pypeline:.*provision-node[^\n]*",
        r"nps\s+-E\s+\S+\s+provision-node\s+--label\s+\S+",
        r'"POST /Services/Provisioning/CDAAPI/createPod HTTP/1\.\d"\s+404',
        r'"Status"\s*:\s*"Error"\s*,\s*"Message"\s*:\s*"CDA Machine not found',
        r"CDA Machine not found",
        r"orbit_pypeline/lib/nps/helpers\.py.*in create_pod",
        r"orbit_pypeline/lib/nps/provision_node\.py.*in main",
        r"requests\.exceptions\.HTTPError:\s*404[^\n]*",
        r"ERROR\s*\[node\(\)\][^\n]*exit code\s+\d+",
        r"Finished:\s+FAILURE",
    ]
    lifted = _grep_lines(console, patterns, max_lines=MAX_LINES)
    if not lifted:
        return _extract_raw_error_lines(console, max_lines=MAX_LINES)
    return lifted


def _detail_pypeline_wait_timeout(
    console: str, groups: Dict[str, str]
) -> List[str]:
    """LEGACY path: pypeline's wait_for_node raised TimeoutError before
    the runner's 25-min cap fired. Lift the provision command, the last
    Python traceback (anchored on wait_for_node), the TimeoutError line."""
    tb_lines = _extract_last_traceback(_strip_ansi(console).splitlines())
    tb_text = [_truncate_line(t[1]) for t in tb_lines]
    patterns = [
        r"orbit pypeline:.*provision-node[^\n]*",
        r"nps\s+-E\s+\S+\s+provision-node\s+--label\s+\S+",
        r"Waiting for node to become ready",
        r"TimeoutError:\s*Timed out while waiting for the node[^\n]*",
        r"orbit_pypeline/lib/nps/helpers\.py.*wait_for_node",
        r"ERROR\s*\[node\(\)\][^\n]*",
        r"Build failed",
        r"Finished:\s+FAILURE",
    ]
    lifted = _grep_lines(console, patterns, max_lines=MAX_LINES)
    merged = _merge_capped(tb_text, lifted, cap=MAX_LINES)
    if not merged:
        return _extract_raw_error_lines(console, max_lines=MAX_LINES)
    return merged


def _detail_radar_404(console: str, groups: Dict[str, str]) -> List[str]:
    """Genuine Radar API 404 -- lift the Radar request, the 404 status,
    the HTTPError, surrounding Python frames."""
    tb_lines = _extract_last_traceback(_strip_ansi(console).splitlines())
    tb_text = [_truncate_line(t[1]) for t in tb_lines]
    patterns = [
        r'"(GET|POST|PUT|DELETE|PATCH)\s+/v1/api/[^"]+ HTTP/1\.\d"\s+404',
        r"radar[-a-z0-9.]*\.orbit\.corp\.entsec\.com[^\n]*404",
        r"HTTPError:\s*404[^\n]*",
        r"404\s+Client\s+Error[^\n]*radar[^\n]*",
        r"\"Status\"\s*:\s*\"Error\"[^\n]*",
        r"\"error\"\s*:\s*\"[^\"]+\"",
        r"ERROR\s*\[node\(\)\][^\n]*",
        r"Build failed",
        r"Finished:\s+FAILURE",
    ]
    lifted = _grep_lines(console, patterns, max_lines=MAX_LINES)
    merged = _merge_capped(tb_text, lifted, cap=MAX_LINES)
    if not merged:
        return _extract_raw_error_lines(console, max_lines=MAX_LINES)
    return merged


def _detail_pipeline_declarative_timeout(
    console: str, groups: Dict[str, str]
) -> List[str]:
    """Jenkins declarative `timeout {}` block fired."""
    patterns = [
        r"Cancelling nested steps due to timeout",
        r"Sending interrupt signal to process",
        r"Timeout has been exceeded",
        r"after\s+\d+\s+(min|minutes|sec|seconds)",
        r"script returned exit code\s+\d+",
        r"(?i)\bAborted by\b",
        r"ERROR\s*\[node\(\)\][^\n]*",
        r"Build failed",
        r"Finished:\s+(FAILURE|ABORTED)",
    ]
    lifted = _grep_lines(console, patterns, max_lines=MAX_LINES)
    if not lifted:
        return _extract_raw_error_lines(console, max_lines=MAX_LINES)
    return lifted


def _detail_jenkinsfile_load_error(
    console: str, groups: Dict[str, str]
) -> List[str]:
    """Failed to load Jenkinsfile (Groovy parse/runtime error). Lift the
    WorkflowScript line(s) and any 'unable to resolve class' / parse
    errors."""
    patterns = [
        r"WorkflowScript:\s*\d+:[^\n]*",
        r"^\s*\^\s*$",  # the caret pointer line under a Groovy error
        r"unable to resolve class[^\n]*",
        r"groovy\.lang\.\S+Exception[^\n]*",
        r"org\.codehaus\.groovy\.control\.MultipleCompilationErrorsException[^\n]*",
        r"\bMethodMissingException\b[^\n]*",
        r"\bMissingPropertyException\b[^\n]*",
        r"\bMissingMethodException\b[^\n]*",
        r"ERROR\s*\[node\(\)\][^\n]*",
        r"Finished:\s+FAILURE",
    ]
    lifted = _grep_lines(console, patterns, max_lines=MAX_LINES)
    if not lifted:
        return _extract_raw_error_lines(console, max_lines=MAX_LINES)
    return lifted


def _detail_unknown(console: str, groups: Dict[str, str]) -> List[str]:
    """Generic Jenkins-side failure with no specific Orbit pattern matched.
    Delegate to the shared raw-line extractor."""
    return _extract_raw_error_lines(console, max_lines=MAX_LINES)


def _detail_empty_console(console: str, groups: Dict[str, str]) -> List[str]:
    return ["(console was empty)"]


# ---------------------------------------------------------------------------
# Pattern catalog (priority order -- first match wins)
# ---------------------------------------------------------------------------

PATTERNS: List[Dict] = [
    {
        "id": "cda_vm_stall",
        "required": [
            re.compile(
                r"orbit pypeline:.*provision-node[^\]]*--label,\s*"
                r"(?P<label>[A-Za-z0-9._-]+)"
                r"[^\]]*--os,\s*(?P<os>[A-Za-z0-9._-]+)",
                re.IGNORECASE,
            ),
            re.compile(r"CDAAPI/getJobStatus\?JobGuid=", re.IGNORECASE),
        ],
        "not_match": ["CDA Machine not found"],
        "counter": re.compile(r"CDAAPI/getJobStatus\?JobGuid=", re.IGNORECASE),
        "template": (
            "CDA stall: provision-node --label {label} --os {os} polled "
            "getJobStatus {polls}x and never got a ready VM; runner aborted "
            "at the 25-min provisioning cap"
        ),
        "detail_fn": _detail_cda_vm_stall,
    },
    {
        "id": "cda_machine_not_found",
        "required": [
            re.compile(
                r'"Status"\s*:\s*"Error"\s*,\s*"Message"\s*:\s*"CDA Machine '
                r'not found!\s*machine Name=(?P<machine>[^"]+)"',
                re.IGNORECASE,
            ),
        ],
        "template": (
            "CDA createPod 404: machine '{machine}' not found in CDA "
            "catalog -- check CDA machine config for this label"
        ),
        "detail_fn": _detail_cda_machine_not_found,
    },
    {
        "id": "pypeline_wait_timeout",
        "required": [
            re.compile(
                r"orbit_pypeline/lib/nps/helpers\.py.*wait_for_node",
                re.DOTALL,
            ),
            re.compile(r"TimeoutError:\s*Timed out while waiting for the node"),
        ],
        "not_match": [],
        "template": (
            "Pypeline wait_for_node TimeoutError -- CDA never delivered a "
            "ready VM within pypeline's retry budget; build failed before "
            "runner could intervene"
        ),
        "detail_fn": _detail_pypeline_wait_timeout,
    },
    {
        "id": "pipeline_declarative_timeout",
        "required": [
            re.compile(r"Cancelling nested steps due to timeout"),
        ],
        "template": (
            "Pipeline declarative timeout fired -- a `timeout {{}}` block in "
            "the Jenkinsfile elapsed before the wrapped steps completed"
        ),
        "detail_fn": _detail_pipeline_declarative_timeout,
    },
    {
        "id": "radar_404",
        "required": [
            re.compile(
                r"HTTPError:\s*404[^\n]*?(?P<url>https?://radar[^\s\"']+/v1/api/\S+)",
                re.IGNORECASE,
            ),
        ],
        "template": (
            "Radar API 404 at {url} -- BuildRecord/Component/Build_Guid "
            "lookup failed; check that referenced entities exist in Radar"
        ),
        "detail_fn": _detail_radar_404,
    },
    {
        "id": "jenkinsfile_load_error",
        "required": [
            re.compile(r"WorkflowScript:\s*\d+:\s*(?P<msg>[^\n]+)"),
        ],
        "template": "Jenkinsfile load error: {msg}",
        "detail_fn": _detail_jenkinsfile_load_error,
    },
]


# ---------------------------------------------------------------------------
# Public API
# ---------------------------------------------------------------------------

def extract_abort_cause(console_text: str) -> Tuple[str, str, List[str]]:
    """Return (pattern_id, short_line, detail_lines) for the given console.

    Walks the catalog in priority order; first match wins.
    For UNKNOWN (no pattern matched), uses _detail_unknown which extracts
    the last Python traceback + strong-signal error lines, deduped and
    capped at 10.

    Empty/None console -> ('empty_console', short_msg, ['(console was empty)']).
    """
    if not console_text:
        return (
            "empty_console",
            "Console was empty when runner aborted",
            _detail_empty_console("", {}),
        )

    for pat in PATTERNS:
        not_match = pat.get("not_match") or []
        if any(needle in console_text for needle in not_match):
            continue
        all_groups: Dict[str, str] = {}
        all_matched = True
        for regex in pat["required"]:
            m = regex.search(console_text)
            if not m:
                all_matched = False
                break
            for k, v in (m.groupdict() or {}).items():
                if k not in all_groups and v is not None:
                    all_groups[k] = v
        if not all_matched:
            continue
        counter_re = pat.get("counter")
        if counter_re is not None:
            all_groups["polls"] = str(len(counter_re.findall(console_text)))
        try:
            short = pat["template"].format(**all_groups)
        except (KeyError, IndexError):
            continue
        detail_fn = pat.get("detail_fn")
        details: List[str] = []
        if detail_fn is not None:
            try:
                details = detail_fn(console_text, all_groups) or []
            except Exception as exc:  # noqa: BLE001
                details = [
                    f"(detail extractor raised {type(exc).__name__}: {exc})",
                ]
        return (pat["id"], short, details)

    # UNKNOWN fallback
    details = _detail_unknown(console_text, {})
    # Build a short line from the most diagnostic raw line we lifted
    short = ""
    for ln in details:
        low = ln.lower()
        if (
            "traceback" in low
            or "error:" in low
            or "exception" in low
            or "http error" in low
            or "httperror" in low
            or "failed" in low
            or "aborted" in low
        ):
            short = ln
            break
    if not short:
        first_err = dedup_error_lines(console_text, max_lines=1)
        short = first_err[0] if first_err else "(no clear error line in console)"
    return ("unknown", short + " -- tap See more logs for context", details)


def extract_abort_cause_safe(
    console_text: Optional[str],
) -> Tuple[str, str, List[str]]:
    """Wrapper that never raises. Use in runner code where the caller
    cannot tolerate exceptions disrupting the abort flow."""
    try:
        return extract_abort_cause(console_text or "")
    except Exception as exc:  # noqa: BLE001
        return (
            "extractor_exception",
            f"abort_extractor raised {type(exc).__name__}: {exc}",
            [
                f"abort_extractor crashed: {type(exc).__name__}: {exc}",
                "Check the runner logs for the full traceback.",
            ],
        )
