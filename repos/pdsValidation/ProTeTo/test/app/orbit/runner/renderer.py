"""
GChat Cards V2 renderer for runner output (PR1l).

Per Deepanshu's approved v2 preview (msg id 8QJdP8Z-RQI, 2026-06-27):

  HEADER:    title + subtitle (verdict + scope + duration)

  SECTION 1: one-line top stats --
             "📊 N total jobs · ✅ N passed (P%) · ❌ N failed · 🟠 N aborted"
             Total = normal jobs + ALL parent-triggered children.

  SECTION 2: ❌ Failed (N) -- auto-collapsible if N > 4
             (uncollapsibleWidgetsCount=4 keeps first 4 visible)

  SECTION 3: 🟠 Runner-aborted (N) -- auto-collapsible if N > 4

  SECTION 4: ✅ Passed (N) -- ALWAYS collapsible at 1
             First widget = rollup line "N children green ..." (always visible)
             Following widgets = per-child PassedChild rows (expand to see)

  SECTION 5: Footer -- buttonList [Open Jenkins build] [Open Radar]

Each entry inside Failed/Aborted is a decoratedText widget:
  startIcon: knownIcon (DESCRIPTION / CLOCK / STAR -- monochrome but readable)
  topLabel:  short category tag ("CDA_MACHINE_NOT_FOUND" / "STUCK PROVISIONING - OSX")
  text:      <b>job path #N</b>
  bottomLabel: smart_error_line (the operator-facing one-liner)
  button:    "Console" -> openLink to the Jenkins console URL

Returns a FULL Cards V2 payload dict ready for
GoogleChat.send_cards_v2_payload (added in PR1l):
  {
    "fallbackText": "...",  -- shown on mobile push notifications
    "text":         "...",  -- leading plain-text line above the card
    "cardsV2": [{"cardId": "...", "card": {...}}],
  }
"""
from __future__ import annotations

import os
import re
import uuid
from datetime import datetime
from typing import Dict, List, Optional, Tuple  # noqa: F401 - Tuple used in render()

from pytz import timezone


# --- Tunables -------------------------------------------------------------
# A section's per-entry list collapses if it has more than this many entries.
# Failed + Aborted use this threshold; first N entries stay visible.
COLLAPSE_THRESHOLD = 4

# Hard caps imposed by Google Chat (see PR1l research workflow ws1wzejmr):
#   100 widgets per card (silently drops the offending section + every
#   section after it), 32 KB total payload.
# We aim for 80 widgets / 28 KB max as a defensive ceiling.
MAX_WIDGETS_DEFENSIVE = 80

# If the Passed list would push us over the widget cap, truncate to this
# many and add an "+N more" footer line.
PASSED_LIST_HARD_CAP = 60

_DARK_RED = "#d93025"
_DARK_AMBER = "#f9ab00"
_DARK_GREEN = "#188038"
_GREY = "#5f6368"


def _ist_now() -> str:
    return datetime.now(timezone("Asia/Kolkata")).strftime(
        "%d-%b-%Y %I:%M:%S %p IST"
    )


def _fmt_duration(seconds: float) -> str:
    s = int(seconds or 0)
    h, rem = divmod(s, 3600)
    m, s = divmod(rem, 60)
    if h:
        return f"{h}h {m}m {s}s"
    if m:
        return f"{m}m {s}s"
    return f"{s}s"


def _html_escape_text(s: str) -> str:
    return (s or "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def _html_escape_attr(s: str) -> str:
    return (
        _html_escape_text(s)
        .replace('"', "&quot;")
        .replace("'", "&#x27;")
    )


def _bold(t: str) -> str:
    return f"<b>{t}</b>"


def _color(t: str, hex_: str) -> str:
    return f'<font color="{hex_}">{t}</font>'


def _truncate(s: str, n: int) -> str:
    if not s:
        return ""
    if len(s) <= n:
        return s
    return s[: n - 1] + "…"


def _safe_url(url: Optional[str]) -> str:
    """Return a valid HTTPS URL or empty (button widget needs URL or omit it)."""
    if not url:
        return ""
    u = str(url).strip()
    if u.startswith("http://") or u.startswith("https://"):
        return u
    return ""


def _console_text_url(console_url: Optional[str]) -> str:
    """Convert a Jenkins /console URL to /consoleText (raw plain text).
    Loads in <1s on mobile and is the most operator-friendly view for
    full logs when the inline detail isn't enough.
    Returns empty string for unsafe input.
    """
    safe = _safe_url(console_url)
    if not safe:
        return ""
    if safe.endswith("/console"):
        return safe[:-len("/console")] + "/consoleText"
    if safe.endswith("/console/"):
        return safe[:-len("/console/")] + "/consoleText"
    # Already consoleText, or some other shape -- leave as-is
    return safe


# --- Per-entry widget factories -------------------------------------------


def _build_decorated_text(
    *,
    icon_known: str,
    top_label: str,
    text: str,
    bottom_label: Optional[str] = None,
    button_url: Optional[str] = None,
    button_text: str = "Console",
) -> Dict:
    w = {
        "decoratedText": {
            "startIcon": {"knownIcon": icon_known},
            "text": text,
            "wrapText": True,
        }
    }
    # PR1m FIX #3: only emit topLabel when non-empty so we don't render
    # an empty grey line above the text.
    top_label_val = _truncate(top_label or "", 120)
    if top_label_val:
        w["decoratedText"]["topLabel"] = top_label_val
    if bottom_label:
        w["decoratedText"]["bottomLabel"] = _truncate(bottom_label, 280)
    safe = _safe_url(button_url)
    if safe:
        w["decoratedText"]["button"] = {
            "text": button_text,
            "onClick": {"openLink": {"url": safe}},
        }
    return w


def _failed_entry_widget(r, *, is_top_level: bool,
                          parent_desc: Optional[str] = None) -> Dict:
    """One decoratedText for a failed entry.

    PR1o: parent_desc adds "what was being tested" context to the topLabel.
      - For a CHILD entry: parent_desc is the parent JobResult.description
        -> topLabel format: '{PATTERN} · part of "{parent_desc}"'
      - For a NORMAL top-level job: parent_desc is the job's OWN description
        -> topLabel format: 'FAILED · {PATTERN} · "{desc}"'
      - For a PARENT top-level job: parent_desc is the parent's OWN description
        -> topLabel format: 'PARENT FAILED · {PATTERN} · "{desc}"'

    is_top_level: True -> r is JobResult (parent OR normal).
                  False -> r is ChildFailureRecord.
    """
    desc_clause = f' · "{parent_desc}"' if parent_desc else ""
    if is_top_level:
        url = _safe_url(getattr(r, "console_url", "")) or _safe_url(r.url)
        smart = (getattr(r, "smart_error_line", "") or "").strip()
        cs = getattr(r, "children_summary", {}) or {}
        is_parent = bool(cs.get("total", 0))
        if not smart and is_parent and cs:
            f = cs.get("failed", 0)
            a = cs.get("runner_aborted", 0)
            bits = []
            if f: bits.append(f"{f} child failed")
            if a: bits.append(f"{a} aborted")
            smart = "; ".join(bits) if bits else "(no error details)"
        if not smart:
            emsg = (getattr(r, "error_message", "") or "").splitlines()
            smart = emsg[0].strip() if emsg else "(no error details)"
        if is_parent:
            pat = getattr(r, "abort_pattern_id", "") or "CHILD_CASCADE"
            top = f"PARENT FAILED · {pat.upper()}{desc_clause}"
        else:
            pat = (getattr(r, "abort_pattern_id", "") or "").strip()
            base = f"FAILED · {pat.upper()}" if pat else "FAILED"
            top = f"{base}{desc_clause}"
        return _build_decorated_text(
            icon_known="DESCRIPTION",
            top_label=top,
            text=_bold(r.url),
            bottom_label=smart,
            button_url=url,
        )
    # r is a ChildFailureRecord
    smart = (getattr(r, "smart_error_line", "") or "").strip()
    if not smart:
        cls = getattr(r, "classification", None)
        if cls is not None:
            smart = (getattr(cls, "headline", "") or
                     getattr(cls, "evidence_line", "") or "").strip()
    if not smart:
        smart = f"(Jenkins reported {getattr(r, 'jenkins_status', 'FAILURE')}; no extractor pattern matched)"
    pat = (getattr(r, "abort_pattern_id", "") or "unknown").upper()
    # PR1o: child entries show "{PATTERN} · part of {parent_desc}" to give
    # the reader the context of which test suite they belong to.
    parent_clause = f' · part of "{parent_desc}"' if parent_desc else ""
    name = f"{r.job_path} #{r.build_number}"
    return _build_decorated_text(
        icon_known="DESCRIPTION",
        top_label=f"{pat}{parent_clause}",
        text=_bold(name),
        bottom_label=smart,
        button_url=_safe_url(r.console_url),
    )


def _aborted_entry_widget(child, *, is_top_level: bool = False,
                           parent_desc: Optional[str] = None) -> Dict:
    """One decoratedText for a runner-aborted job (top-level OR child).

    PR1o: parent_desc threads through the same way as _failed_entry_widget.
    """
    desc_clause = f' · "{parent_desc}"' if parent_desc else ""
    if is_top_level:
        url = _safe_url(getattr(child, "console_url", "")) or _safe_url(child.url)
        smart = (getattr(child, "smart_error_line", "") or "").strip()
        if not smart:
            reason = (getattr(child, "runner_abort_reason", "") or "").lower()
            if reason in ("overall_timeout", "timeout"):
                smart = "Hit 60min OVERALL cap; runner stopped the build"
            elif reason == "stall":
                smart = "User node never connected within 25min PROVISIONING cap"
            elif reason == "budget":
                smart = "Outer runner wait expired before this job completed"
            else:
                smart = f"Runner abort (reason={reason or 'unknown'})"
        pat = (getattr(child, "abort_pattern_id", "") or "RUNNER_ABORT").upper()
        return _build_decorated_text(
            icon_known="CLOCK",
            top_label=f"{pat}{desc_clause}",
            text=_bold(child.url),
            bottom_label=smart,
            button_url=url,
        )
    # child is an AbortedChild
    smart = (getattr(child, "smart_error_line", "") or "").strip()
    if not smart:
        reason = (getattr(child, "reason", "") or "").lower()
        elapsed = _fmt_duration(getattr(child, "building_elapsed_seconds", 0) or 0)
        if reason == "overall_timeout":
            smart = f"Ran past 60min OVERALL cap (built for {elapsed})"
        else:
            smart = (f"User node never connected within 25min PROVISIONING cap "
                     f"(built for {elapsed})")
    pat = (getattr(child, "abort_pattern_id", "") or "STUCK_PROVISIONING").upper()
    family = _label_family(child.job_path)
    family_clause = f" — {family}" if family else ""
    parent_clause = f' · part of "{parent_desc}"' if parent_desc else ""
    elapsed = _fmt_duration(getattr(child, "building_elapsed_seconds", 0) or 0)
    name = f"{child.job_path} #{child.build_number}"
    bottom = f"{smart}  ·  Aborted at {elapsed}"
    return _build_decorated_text(
        icon_known="CLOCK",
        top_label=f"{pat}{family_clause}{parent_clause}",
        text=name,
        bottom_label=bottom,
        button_url=_safe_url(child.console_url),
    )


def _passed_child_widget(child) -> Dict:
    """One decoratedText per PassedChild for the per-parent collapsible section."""
    last = (child.job_path or "").rsplit("/", 1)[-1]
    name = f"{last} #{child.build_number}" if child.build_number else last
    return _build_decorated_text(
        icon_known="STAR",
        top_label="",
        text=name,
        bottom_label=None,
        button_url=_safe_url(child.console_url),
    )


def _passed_normal_job_widget_v2(r) -> Dict:
    """Per-job passed widget for a normal (non-parent) job in the
    'Other passes' section. PR1o: description in topLabel, path as text."""
    desc = (r.description or "").strip()
    top = f'"{desc}"' if desc else ""
    return _build_decorated_text(
        icon_known="STAR",
        top_label=top,
        text=r.url,
        bottom_label=None,
        button_url=_console_text_url(getattr(r, "console_url", "")),
    )


# === PR1p per-entry section (Failed/Aborted) =================================
# Each failed/aborted entry becomes its OWN collapsible section.
#   header   : empty (just thin row separator)
#   widget[0] (uncollapsible): rollup decoratedText with smart_error_line
#              + [Console] button → consoleText raw URL
#   widget[1] (collapsed):     textParagraph with detail_lines (6-10 lines)
# collapseControl provides custom labels [▾ See more logs] / [▴ Hide logs]
# which GChat renders as a toggle in the section footer.
#
# This satisfies Deepanshu's two requirements: every failed/aborted entry
# (no overflow grouping) gets the SAME affordances: inline detail expand
# + raw consoleText button.

def _per_entry_failed_section(r_or_child, *, is_top_level: bool,
                                parent_desc: Optional[str] = None) -> Dict:
    """One collapsible section per failed entry."""
    if is_top_level:
        # r is JobResult (parent OR normal failed)
        r = r_or_child
        console_url = _safe_url(getattr(r, "console_url", "")) or _safe_url(r.url)
        smart = (getattr(r, "smart_error_line", "") or "").strip()
        details = list(getattr(r, "detail_lines", []) or [])
        cs = getattr(r, "children_summary", {}) or {}
        is_parent = bool(cs.get("total", 0))
        if not smart and is_parent and cs:
            f = cs.get("failed", 0); a = cs.get("runner_aborted", 0)
            bits = []
            if f: bits.append(f"{f} child failed")
            if a: bits.append(f"{a} aborted")
            smart = "; ".join(bits) if bits else "(no error details)"
        if not smart:
            emsg = (getattr(r, "error_message", "") or "").splitlines()
            smart = emsg[0].strip() if emsg else "(no error details)"
        if is_parent:
            pat = getattr(r, "abort_pattern_id", "") or "CHILD_CASCADE"
            top = f"PARENT FAILED · {pat.upper()}"
        else:
            pat = (getattr(r, "abort_pattern_id", "") or "").strip()
            base = f"FAILED · {pat.upper()}" if pat else "FAILED"
            desc_clause = f' · "{parent_desc}"' if parent_desc else ""
            top = f"{base}{desc_clause}"
        name = r.url
    else:
        # r is ChildFailureRecord
        child = r_or_child
        console_url = _safe_url(getattr(child, "console_url", ""))
        smart = (getattr(child, "smart_error_line", "") or "").strip()
        details = list(getattr(child, "detail_lines", []) or [])
        if not smart:
            cls = getattr(child, "classification", None)
            if cls is not None:
                smart = (getattr(cls, "headline", "") or
                         getattr(cls, "evidence_line", "") or "").strip()
        if not smart:
            smart = f"(Jenkins reported {getattr(child, 'jenkins_status', 'FAILURE')})"
        pat = (getattr(child, "abort_pattern_id", "") or "unknown").upper()
        parent_clause = f' · part of "{parent_desc}"' if parent_desc else ""
        top = f"{pat}{parent_clause}"
        name = f"{child.job_path} #{child.build_number}"
    rollup = _build_decorated_text(
        icon_known="DESCRIPTION",
        top_label=top,
        text=_bold(name),
        bottom_label=smart,
        button_url=_console_text_url(console_url),
        button_text="Console",
    )
    return _wrap_in_collapsible_entry(rollup, details)


def _per_entry_aborted_section(child_or_r, *, is_top_level: bool,
                                 parent_desc: Optional[str] = None) -> Dict:
    """One collapsible section per runner-aborted entry."""
    if is_top_level:
        child = child_or_r  # JobResult
        console_url = _safe_url(getattr(child, "console_url", "")) or _safe_url(child.url)
        smart = (getattr(child, "smart_error_line", "") or "").strip()
        details = list(getattr(child, "detail_lines", []) or [])
        if not smart:
            reason = (getattr(child, "runner_abort_reason", "") or "").lower()
            if reason in ("overall_timeout", "timeout"):
                smart = "Hit 60min OVERALL cap; runner stopped the build"
            elif reason == "stall":
                smart = "User node never connected within 25min PROVISIONING cap"
            elif reason == "budget":
                smart = "Outer runner wait expired before this job completed"
            else:
                smart = f"Runner abort (reason={reason or 'unknown'})"
        pat = (getattr(child, "abort_pattern_id", "") or "RUNNER_ABORT").upper()
        desc_clause = f' · "{parent_desc}"' if parent_desc else ""
        top = f"{pat}{desc_clause}"
        name = child.url
    else:
        child = child_or_r  # AbortedChild
        console_url = _safe_url(getattr(child, "console_url", ""))
        smart = (getattr(child, "smart_error_line", "") or "").strip()
        details = list(getattr(child, "detail_lines", []) or [])
        if not smart:
            reason = (getattr(child, "reason", "") or "").lower()
            elapsed = _fmt_duration(getattr(child, "building_elapsed_seconds", 0) or 0)
            if reason == "overall_timeout":
                smart = f"Ran past 60min OVERALL cap (built for {elapsed})"
            else:
                smart = (f"User node never connected within 25min PROVISIONING cap "
                         f"(built for {elapsed})")
        pat = (getattr(child, "abort_pattern_id", "") or "STUCK_PROVISIONING").upper()
        family = _label_family(child.job_path)
        family_clause = f" — {family}" if family else ""
        parent_clause = f' · part of "{parent_desc}"' if parent_desc else ""
        top = f"{pat}{family_clause}{parent_clause}"
        elapsed = _fmt_duration(getattr(child, "building_elapsed_seconds", 0) or 0)
        smart_with_elapsed = f"{smart}  ·  Aborted at {elapsed}"
        smart = smart_with_elapsed
        name = f"{child.job_path} #{child.build_number}"
    rollup = _build_decorated_text(
        icon_known="CLOCK",
        top_label=top,
        text=_bold(name),
        bottom_label=smart,
        button_url=_console_text_url(console_url),
        button_text="Console",
    )
    return _wrap_in_collapsible_entry(rollup, details)


def _wrap_in_collapsible_entry(rollup_widget: Dict, detail_lines: List[str]) -> Dict:
    """Wrap a rollup + detail textParagraph in a collapsible section
    with custom [▾ See more logs] / [▴ Hide logs] toggle."""
    # Build the detail block (HTML-escape, join with <br>)
    if detail_lines:
        safe_lines = [_html_escape_text(ln) for ln in detail_lines[:10]]
        detail_text = "<br>".join(safe_lines)
    else:
        detail_text = "<i>(no extra detail available — tap Console for full logs)</i>"
    detail = {"textParagraph": {"text": f"<i>{detail_text}</i>"}}
    return {
        "header": "",
        "collapsible": True,
        "uncollapsibleWidgetsCount": 1,
        "collapseControl": {
            "horizontalAlignment": "START",
            "expandButton":   {"text": "▾ See more logs"},
            "collapseButton": {"text": "▴ Hide logs"},
        },
        "widgets": [rollup_widget, detail],
    }


def _passed_normal_job_widget(r) -> Dict:
    """One decoratedText for a normal (non-parent) job that passed."""
    url = _safe_url(getattr(r, "console_url", ""))
    return _build_decorated_text(
        icon_known="STAR",
        top_label="",
        text=r.description or r.url,
        bottom_label=None,
        button_url=url,
    )


# --- Label family heuristic (used to enrich aborted top labels) -----------


_LABEL_FAMILY_RES = (
    (re.compile(r"^(.*?/)?osx", re.I), "OSX"),
    (re.compile(r"^(.*?/)?w(\d+|11|10|in)", re.I), "Windows"),
    (re.compile(r"^(.*?/)?(linux|rhel|ubuntu|debian|centos|sles|amazon|oel|mlos)", re.I), "Linux"),
)


def _label_family(job_path: str) -> str:
    last = (job_path or "").rsplit("/", 1)[-1]
    for rx, fam in _LABEL_FAMILY_RES:
        if rx.match(last):
            return fam
    return ""


# --- Auto-collapsible section builder -------------------------------------


def _auto_collapsible(header: str, widgets: List[Dict],
                       *, threshold: int = COLLAPSE_THRESHOLD) -> Dict:
    sec = {"header": header, "widgets": widgets}
    if len(widgets) > threshold:
        sec["collapsible"] = True
        sec["uncollapsibleWidgetsCount"] = threshold
    return sec


# === SummaryRenderer =======================================================


class SummaryRenderer:
    """Top-level Cards V2 payload builder for the flat-list UX (PR1l)."""

    def __init__(self, gchat, env_name: str, classifier=None):
        self._gchat = gchat  # kept for back-compat; not used in PR1l
        self._env_name = env_name

    # --- public ----------------------------------------------------------------

    def render(self, job_results: list, run_duration_seconds: float) -> Dict:
        """Return a Cards V2 payload dict ready for
        GoogleChat.send_cards_v2_payload.

        PR1o layout:
          - Stats line (totals incl. children)
          - ❌ Failed       (auto-collapse if > 4)
          - 🟠 Runner-aborted (auto-collapse if > 4)
          - ✅ <parent_desc> (N/M)   -- one section PER parent, collapsible at 1
                                       (rollup visible; up to 10 children + "+N more"
                                       on expand)
          - ✅ Other passes  (normal jobs only; collapsible if > 4)
          - NO footer buttons (per Deepanshu's PR1o spec)
        """
        # PR1p: Failed/Aborted are now lists of SECTIONS (not widgets).
        # Each section is its own collapsible per-entry block.
        failed_sections: List[Dict] = []
        aborted_sections: List[Dict] = []
        normal_passed_entries: List[Dict] = []
        # PR1o: per-parent passed mapping. Keyed by parent JobResult (id),
        # value is (parent_jobresult, sorted_list_of_PassedChild).
        per_parent_passes: List[Tuple] = []  # [(jobresult, [PassedChild])]

        # Totals
        total_normal = 0
        total_children = 0
        passed_normal = 0
        passed_children = 0
        failed_normal = 0
        failed_children = 0
        aborted_normal = 0
        aborted_children = 0

        for r in job_results:
            cs = getattr(r, "children_summary", {}) or {}
            is_parent = bool(cs.get("total", 0))
            child_total = int(cs.get("total", 0) or 0)
            child_passed = int(cs.get("passed", 0) or 0)
            child_failed = int(cs.get("failed", 0) or 0)
            child_aborted = int(cs.get("runner_aborted", 0) or 0)

            if is_parent:
                total_children += child_total
                passed_children += child_passed
                failed_children += child_failed
                aborted_children += child_aborted
            else:
                total_normal += 1

            # PR1o: parent description used as "what was being tested"
            # context for both this parent's children AND (for normal
            # jobs, where it's the job's OWN description).
            own_desc = (getattr(r, "description", "") or "").strip()

            # Bucket the top-level job entry
            bucket = self._top_level_bucket(r)
            if bucket == "failed":
                if not is_parent:
                    failed_normal += 1
                parent_with_child_issues = (
                    is_parent and (child_failed > 0 or child_aborted > 0)
                )
                if not parent_with_child_issues:
                    # PR1p: per-entry collapsible section instead of widget
                    failed_sections.append(_per_entry_failed_section(
                        r, is_top_level=True, parent_desc=own_desc,
                    ))
            elif bucket == "aborted":
                if not is_parent:
                    aborted_normal += 1
                aborted_sections.append(_per_entry_aborted_section(
                    r, is_top_level=True, parent_desc=own_desc,
                ))
            else:  # passed
                if not is_parent:
                    passed_normal += 1
                    normal_passed_entries.append(_passed_normal_job_widget_v2(r))

            # Children (regardless of parent's bucket) -- pass parent's
            # description so the topLabel reads e.g.
            # `CDA_MACHINE_NOT_FOUND · part of "Test to check NPS functionality"`
            for child in getattr(r, "classified_child_failures", None) or []:
                failed_sections.append(_per_entry_failed_section(
                    child, is_top_level=False, parent_desc=own_desc,
                ))
            for child in getattr(r, "aborted_children", None) or []:
                aborted_sections.append(_per_entry_aborted_section(
                    child, is_top_level=False, parent_desc=own_desc,
                ))

            # PR1o: collect passed_children grouped by parent for per-parent
            # collapsible sections. Sort alphabetically (deterministic +
            # scannable). Skip if no passed children OR if this isn't a
            # parent (normal job passes go into normal_passed_entries).
            passed_kids = list(getattr(r, "passed_children", None) or [])
            if passed_kids and is_parent:
                sorted_kids = sorted(
                    passed_kids,
                    key=lambda c: (c.job_path or "").rsplit("/", 1)[-1].lower(),
                )
                per_parent_passes.append((r, sorted_kids))

        total_jobs = total_normal + total_children
        total_passed = passed_normal + passed_children
        total_failed = failed_normal + failed_children
        total_aborted = aborted_normal + aborted_children

        # --- Build sections ---
        sections: List[Dict] = []
        sections.append(self._stats_section(
            total_jobs, total_passed, total_failed, total_aborted,
            run_duration_seconds,
        ))

        # PR1p: per-entry sections for Failed/Aborted (each entry is its
        # own collapsible section with inline detail_lines expand). We
        # prepend a one-line "marker" section as the bucket header so the
        # operator still sees "❌ Failed (3)" as a divider.
        if failed_sections:
            sections.append({"widgets": [{"textParagraph": {
                "text": _bold(f"❌ Failed ({len(failed_sections)})")}}]})
            sections.extend(failed_sections)
        if aborted_sections:
            sections.append({"widgets": [{"textParagraph": {
                "text": _bold(f"🟠 Runner-aborted ({len(aborted_sections)})")}}]})
            sections.extend(aborted_sections)
        # PR1o: one collapsible section per parent (rollup line + top N kids)
        for parent, sorted_kids in per_parent_passes:
            sections.append(self._per_parent_passed_section(parent, sorted_kids))
        # Other passes (normal jobs that passed)
        if normal_passed_entries:
            other_sec = {
                "header": f"✅ Other passes ({len(normal_passed_entries)})",
                "widgets": normal_passed_entries,
            }
            if len(normal_passed_entries) > COLLAPSE_THRESHOLD:
                other_sec["collapsible"] = True
                other_sec["uncollapsibleWidgetsCount"] = COLLAPSE_THRESHOLD
            sections.append(other_sec)
        # PR1o: NO footer buttons (per Deepanshu's explicit request)

        # --- Compose card ---
        # PR1r: dropped "— FAIL" / "— PASS" suffix from title AND the
        # verdict prefix from subtitle. The stats section at the top of
        # the card body ("📊 N total · ✅ N passed · ❌ N failed · 🟠 N aborted")
        # already conveys the verdict; the title/subtitle no longer repeat it.
        title = "Orbit Test Run"
        subtitle = (
            f"{total_jobs} total jobs  ·  "
            f"{_fmt_duration(run_duration_seconds)}  ·  "
            f"{self._env_name.upper()}  ·  {_ist_now()}"
        )
        fallback = (
            f"Orbit Run [{self._env_name.upper()}]: "
            f"{total_passed}/{total_jobs} passed · "
            f"{total_failed} failed · {total_aborted} aborted "
            f"({_fmt_duration(run_duration_seconds)})"
        )

        card = {
            "cardId": f"orbit-run-{uuid.uuid4().hex[:8]}",
            "card": {
                "header": {
                    "title": title,
                    "subtitle": subtitle,
                    "imageType": "CIRCLE",
                },
                "sections": sections,
            },
        }

        # Final safety: enforce widget cap defensively
        actual_widgets = _count_widgets(card)
        if actual_widgets > MAX_WIDGETS_DEFENSIVE:
            # Trim the passed section first (least critical) -- the
            # PASSED_LIST_HARD_CAP above usually keeps us safe, but if
            # multiple parents each contributed many passes we may still
            # blow through. Add a footer warning.
            card = self._trim_to_widget_cap(card, actual_widgets)

        return {
            "fallbackText": fallback,
            "text": f"🤖 Orbit run summary — {fallback}",
            "cardsV2": [card],
        }

    # --- bucket classification ------------------------------------------------

    @staticmethod
    def _top_level_bucket(r) -> str:
        reason = getattr(r, "runner_abort_reason", None)
        if reason in ("stall", "overall_timeout", "timeout", "budget"):
            return "aborted"
        if r.status in (
            "STUCK_PROVISIONING",
            "ABORTED_OVERALL_TIMEOUT",
            "ABORTED_TIMEOUT",
            "ABORTED_RUNNER_BUDGET",
        ):
            return "aborted"
        if r.status == "SUCCESS":
            return "passed"
        return "failed"

    # --- section builders -----------------------------------------------------

    def _stats_section(self, total: int, passed: int, failed: int,
                       aborted: int, duration_s: float) -> Dict:
        if total == 0:
            text = "📊 No jobs ran."
        else:
            pct = lambda n: f"{(n / total * 100):.1f}%"  # noqa: E731
            text = (
                f"📊 {_bold(str(total))} total jobs  ·  "
                f"{_color('✅ ' + _bold(f'{passed} passed ({pct(passed)})'), _DARK_GREEN)}"
                + (f"  ·  {_color('❌ ' + str(failed) + f' failed ({pct(failed)})', _DARK_RED)}" if failed else "")
                + (f"  ·  {_color('🟠 ' + str(aborted) + f' aborted ({pct(aborted)})', _DARK_AMBER)}" if aborted else "")
            )
        return {"widgets": [{"textParagraph": {"text": text}}]}

    PER_PARENT_PASSED_CHILD_CAP = 10  # PR1o: top-N children shown per parent on expand

    def _per_parent_passed_section(self, parent, sorted_kids: list) -> Dict:
        """PR1o: one collapsible Passed section per parent.

        Layout:
          - Rollup widget (uncollapsible): "✅ {description} ({passed}/{total})"
          - Up to PER_PARENT_PASSED_CHILD_CAP child widgets (alphabetical)
          - "+N more" widget if truncated
        """
        desc = (getattr(parent, "description", "") or "").strip() or parent.url
        cs = getattr(parent, "children_summary", {}) or {}
        passed_n = int(cs.get("passed", len(sorted_kids)) or 0)
        total_n = int(cs.get("total", len(sorted_kids)) or 0)
        parent_url = _safe_url(getattr(parent, "console_url", "")) or _safe_url(parent.url)
        # Rollup widget -- always visible
        rollup = {
            "decoratedText": {
                "startIcon": {"knownIcon": "STAR"},
                "topLabel": f'PASSED · "{desc}"',
                "text": _bold(f"{passed_n}/{total_n} children passed"),
                "bottomLabel": f"{parent.url}"
                + (f" #{parent.build_number}" if parent.build_number else ""),
                "wrapText": True,
            }
        }
        if parent_url:
            rollup["decoratedText"]["button"] = {
                "text": "Parent console",
                "onClick": {"openLink": {"url": parent_url}},
            }
        widgets = [rollup]
        # Per-child widgets (top N alphabetical)
        shown = sorted_kids[: self.PER_PARENT_PASSED_CHILD_CAP]
        for child in shown:
            widgets.append(_passed_child_widget(child))
        extra = len(sorted_kids) - len(shown)
        if extra > 0:
            widgets.append({
                "decoratedText": {
                    "startIcon": {"knownIcon": "STAR"},
                    "text": f"+{extra} more — see the parent's Jenkins console for the full list",
                }
            })
        return {
            "header": f"✅ {desc} ({passed_n}/{total_n})",
            "collapsible": True,
            "uncollapsibleWidgetsCount": 1,
            "widgets": widgets,
        }

    # --- defensive trim ------------------------------------------------------

    @staticmethod
    def _trim_to_widget_cap(card: Dict, actual_widgets: int) -> Dict:
        """If a card exceeds the defensive widget cap, drop the tail of
        the LARGEST ✅ section first (per-parent Passed sections are
        the bucket-of-last-resort in PR1o)."""
        excess = actual_widgets - MAX_WIDGETS_DEFENSIVE
        sections = card["card"]["sections"]
        # Find the largest ✅ section that has > 1 widget
        candidates = [
            (i, sec) for i, sec in enumerate(sections)
            if sec.get("header", "").startswith("✅")
            and len(sec.get("widgets", [])) > 1
        ]
        if not candidates:
            return card
        candidates.sort(key=lambda iv: -len(iv[1].get("widgets", [])))
        _, sec = candidates[0]
        widgets = sec["widgets"]
        keep = max(1, len(widgets) - excess)
        truncated = len(widgets) - keep
        sec["widgets"] = widgets[:keep]
        # Update rollup bottomLabel to reflect truncation
        if sec["widgets"]:
            roll = sec["widgets"][0].get("decoratedText", {})
            roll["bottomLabel"] = (
                f"showing first {keep - 1} below; +{truncated} more truncated "
                "(card widget cap)"
            )
        return card


# --- widget counter (defensive cap check) ---------------------------------


def _count_widgets(node) -> int:
    n = 0
    if isinstance(node, dict):
        if any(k in node for k in (
            "textParagraph", "decoratedText", "buttonList",
            "columns", "divider", "image",
        )):
            n += 1
        for v in node.values():
            n += _count_widgets(v)
    elif isinstance(node, list):
        for v in node:
            n += _count_widgets(v)
    return n
