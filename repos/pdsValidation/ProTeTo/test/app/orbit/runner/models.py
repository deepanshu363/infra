"""
Dataclasses for richer per-job result capture.

Backwards-compatible with the legacy JobResult shape used by
trigger_master_builds.py:
- All legacy field names are preserved.
- New fields are additive with safe defaults so existing _handle_success /
  _handle_failure code paths keep working without modification.

Status taxonomy (str values stored in JobResult.status):
- 'SUCCESS'                : Jenkins reported the build green
- 'FAILURE' / 'ABORTED' / 'UNSTABLE'
                            : Jenkins-side terminal states
- 'ABORTED_OVERALL_TIMEOUT': runner's 60min OVERALL cap was hit; runner
                              called build.stop() (PR1i; renamed from
                              'ABORTED_TIMEOUT' which is kept as back-compat
                              alias in renderer.py)
- 'STUCK_PROVISIONING'     : user node never connected within 25min
                              PROVISIONING cap; runner aborted (PR1i;
                              previously 10min)
- 'ABORTED_RUNNER_BUDGET'  : outer orchestrator wait() expired with the
                              worker still in flight
- 'ERROR'                  : Python exception in the runner itself
"""
from dataclasses import dataclass, field
from typing import Any, Dict, List, Optional, Union


@dataclass
class CapturedError:
    """A Python-side exception observed inside the runner."""
    captured_at: str            # e.g. 'trigger' | 'wait_for_build' | 'poll' | 'fetch_console'
    exception_class: str        # e.g. 'requests.exceptions.ConnectionError'
    exception_message: str
    traceback: str              # full traceback.format_exception output
    correlation_id: str         # uuid per job invocation


@dataclass
class PhaseTransition:
    """One row of the QUEUED -> PROVISIONING -> RUNNING -> TERMINAL state machine."""
    phase: str
    at_utc: str
    note: str = ""


# --- Legacy JobResult kept intact; runner code reads these names today --------
# We are NOT renaming any existing field in PR1. New fields are additive.

@dataclass
class JobResult:
    """Data class to store job execution results.

    Existing fields (kept verbatim for backwards compatibility):
        url, description, status, product, build_number, error_message,
        build_record_id, failed_stage, component_name, component_version,
        duration, child_failures
    """
    url: str
    description: str
    status: str
    product: str
    build_number: Union[int, None] = None
    error_message: str = ""
    build_record_id: Union[int, None] = None
    failed_stage: str = ""
    component_name: str = ""
    component_version: str = ""
    duration: float = 0
    child_failures: List[Dict] = field(default_factory=list)

    # --- New fields (PR1, all optional) ---------------------------------------
    correlation_id: str = ""
    timeout_seconds: Optional[float] = None
    stall_threshold_seconds: Optional[float] = None
    phase_transitions: List[PhaseTransition] = field(default_factory=list)
    captured_errors: List[CapturedError] = field(default_factory=list)
    runner_abort_reason: Optional[str] = None   # e.g. 'timeout', 'stall', 'budget'
    console_url: str = ""                       # populated when build_number is known

    # --- PR1g additions (child watcher + classifier) -------------------------
    classification: Optional[object] = None      # classifier.Classification or None
    aborted_children: List['AbortedChild'] = field(default_factory=list)
    classified_child_failures: List['ChildFailureRecord'] = field(default_factory=list)
    # PR1l: full list of children that finished SUCCESS. Renderer uses this
    # to populate the collapsible PASSED section per-test list.
    passed_children: List['PassedChild'] = field(default_factory=list)

    # --- PR1i additions (tail-console for runner-aborted jobs) ----------------
    # Last N meaningful console lines captured at abort time. Only populated
    # when the runner itself aborted the build (STUCK_PROVISIONING or
    # ABORTED_OVERALL_TIMEOUT). Kept for back-compat; renderer no longer
    # uses this (smart_error_line below is the operator-facing line).
    last_console_lines: List[str] = field(default_factory=list)

    # --- PR1k additions (flat-list card UX) ----------------------------------
    # Single-line operator-facing error from abort_extractor.extract_abort_cause.
    # For aborted/failed top-level jobs: populated at runner-abort or
    # terminal-failure time. For parent jobs with children: optional summary
    # (e.g. "1 child failed, 4 aborted").
    smart_error_line: str = ""
    abort_pattern_id: str = ""
    # PR1p: detail_lines for [See more logs] inline-expand. 6-10 structured
    # key:value lines that let a triager detect root cause without leaving GChat.
    detail_lines: List[str] = field(default_factory=list)
    # Children-pass-rate breakdown for parent jobs (those that fanned out).
    # Renderer shows "Children: 45/56 passed" beside the parent's URL.
    # Empty/zero for normal jobs.
    children_summary: Dict[str, int] = field(default_factory=dict)


# === PR1g additions ==========================================================

@dataclass
class AbortedChild:
    """A child build the runner aborted (stop_build) due to a stall or timeout.

    Distinct from a child that genuinely failed in Jenkins -- the runner
    actively killed this one because either:
      * its user node never came online within the provisioning timeout
        (reason='provisioning_stall'), OR
      * the overall build runtime exceeded the runner's hard ceiling
        (reason='overall_timeout', PR1i).

    Populated only by ChildWatcher; appears on the PARENT's JobResult.
    """
    job_path: str                           # e.g. ProTeTo/NPS_Tests/w2k16-orbit
    build_number: Optional[int] = None
    console_url: str = ""
    building_elapsed_seconds: float = 0.0   # how long the child built before we aborted it
    stall_threshold_seconds: float = 0.0    # the threshold that fired
    reason: str = "provisioning_stall"      # 'provisioning_stall' | 'overall_timeout'
    # PR1i: tail of child's console captured at abort time. Kept for
    # back-compat / debugging. The renderer no longer prints this --
    # smart_error_line below is the operator-facing summary.
    last_console_lines: List[str] = field(default_factory=list)
    # PR1k: pre-extracted single-line error message from abort_extractor.
    # Populated by ChildWatcher at abort time; rendered verbatim in the
    # GChat card so the triager can understand the failure without
    # opening Jenkins.
    smart_error_line: str = ""
    # PR1k: which catalog pattern matched (e.g. 'cda_vm_stall',
    # 'cda_machine_not_found', 'unknown'). Useful for telemetry +
    # automated grouping/triage downstream.
    abort_pattern_id: str = ""
    # PR1p: 6-10 structured key:value detail lines for the [See more logs]
    # inline-expand in the GChat card. Lets a triager detect root cause
    # without opening Jenkins consoleText.
    detail_lines: List[str] = field(default_factory=list)


@dataclass
class PassedChild:
    """A child build that finished Jenkins-side SUCCESS.

    Captured at terminal time by ChildWatcher so the PR1l flat-list GChat
    card can render the full per-test PASSED list (collapsible) -- not
    just the count. The team explicitly wants to expand and see exactly
    which children passed.
    """
    job_path: str                           # e.g. ProTeTo/NPS_Tests/rhel81_latest
    build_number: Optional[int] = None
    console_url: str = ""


@dataclass
class ChildFailureRecord:
    """A child build that ended in a non-SUCCESS Jenkins terminal state,
    enriched with classifier output for clean rendering.

    Distinct from `AbortedChild` (which the runner killed) and from
    `JobResult.child_failures` (the legacy untyped dict list produced by
    the existing console-scrape detector). This is the new typed list
    that the GChat renderer uses for the "🔴 Real failures" sub-section.

    Populated by ChildWatcher when a tracked child terminates non-SUCCESS.
    """
    job_path: str
    build_number: Optional[int] = None
    console_url: str = ""
    jenkins_status: str = ""                # FAILURE / ABORTED / UNSTABLE
    classification: Optional[object] = None  # classifier.Classification (legacy)
    # PR1k: pre-extracted single-line error message from abort_extractor.
    # Same field as on AbortedChild so the renderer can treat both
    # buckets uniformly.
    smart_error_line: str = ""
    abort_pattern_id: str = ""
    # PR1p: detail_lines for [See more logs] inline-expand.
    detail_lines: List[str] = field(default_factory=list)


@dataclass
class ExecutionOutcome:
    """What job_executor.JobExecutor.run() returns to the orchestrator.

    Separate from JobResult so the executor stays decoupled from the
    legacy summary-rendering code (the orchestrator copies relevant
    fields onto JobResult).
    """
    status: str                              # see status taxonomy above
    build_number: Optional[int] = None
    duration_seconds: float = 0.0
    console_text: str = ""                   # last fetched console snapshot (may be empty)
    runner_abort_reason: Optional[str] = None
    phase_transitions: List[PhaseTransition] = field(default_factory=list)
    captured_errors: List[CapturedError] = field(default_factory=list)
    extra: Dict[str, Any] = field(default_factory=dict)

    # PR1g: child watcher results populated only when JobExecutor spawned one
    aborted_children: List[AbortedChild] = field(default_factory=list)
    classified_child_failures: List[ChildFailureRecord] = field(default_factory=list)
    # PR1l: list of children that finished SUCCESS. Drives the collapsible
    # PASSED section in the GChat card so the team can expand and see
    # exactly which fanout-children worked.
    passed_children: List[PassedChild] = field(default_factory=list)

    # PR1i: tail of TOP-LEVEL (parent / normal job) console at abort time.
    # Only populated when the runner aborted this build itself; empty
    # otherwise. Kept for back-compat / debugging.
    last_console_lines: List[str] = field(default_factory=list)

    # PR1k: pre-extracted operator-facing one-line error message + the
    # catalog pattern id that matched. For parent jobs, may carry a
    # synthetic summary like "1 child failed, 4 aborted".
    smart_error_line: str = ""
    abort_pattern_id: str = ""
    # PR1p: detail_lines for [See more logs] inline-expand.
    detail_lines: List[str] = field(default_factory=list)
    # PR1k: per-parent children rollup (set by ChildWatcher.harvest).
    # Shape: {"passed": int, "failed": int, "runner_aborted": int,
    #         "total": int, "in_flight": int}.
    children_summary: Dict[str, int] = field(default_factory=dict)
