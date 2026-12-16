"""
ChildWatcher: tracks each child build a parent fans out and aborts ones
whose provisioning never completes within the child stall threshold.

When to spawn one
-----------------
JobExecutor spawns ONE watcher per parent the moment the first
``Scheduling project: ...`` line appears in the parent's console. Each
watcher runs in its own daemon thread and polls every 60s for the lifetime
of the parent.

What it watches
---------------
For each tracked child:

  * Discovery   : ``Scheduling project: <path>`` line in parent's console
                  registers the child as QUEUED.
  * Build #     : looked up via two sources, in priority order:
                    1. ``Starting building: <path> #<N>`` line in parent
                       console (fastest + most reliable when present).
                    2. Jenkins API query on the child job for its latest
                       build whose ``causes.upstreamProject`` matches our
                       parent's path AND ``upstreamBuild`` matches our
                       parent's build number.
  * Provisioning: same 4-marker detector used by JobExecutor for parents
                  (NODE_PROVISIONED_MARKERS).
  * Stall       : if no marker after stall_threshold_seconds of
                  child-building-time AND child still running, call
                  ``stop_build`` on the child + record in
                  ``aborted_children``.
  * Terminal    : if Jenkins returns a non-None status, classify the
                  child's console and (when non-SUCCESS) record in
                  ``classified_child_failures``.

Threading model
---------------
The watcher uses its own threading.Event for cooperative shutdown. The
parent's JobExecutor calls ``ChildWatcher.stop()`` when its own poll loop
exits (terminal / timeout / stall / cancel). After stop, the watcher
flushes any in-progress decisions, joins, and the parent reads
``watcher.aborted_children`` and ``watcher.classified_child_failures``.

We deliberately do NOT call stop_build on tracked children when the
watcher is stopped due to parent terminal; the parent's own
build job: wait:true semantics will have already reaped any active
children.

What we DON'T touch
-------------------
  * Children past the provisioning marker (Jenkins owns the rest of their
    lifecycle; we never time them out)
  * Children whose Jenkins status is SUCCESS (no classification, nothing
    to report)
  * Children whose console fetch fails consistently (we keep retrying;
    we never abort what we can't read)
"""
from __future__ import annotations

import re
import threading
import time
import traceback
from typing import Dict, Optional

from utils.logger import Log

from .abort_extractor import extract_abort_cause_safe
from .classifier import FailureClassifier
from .job_executor import (
    NODE_PROVISIONED_MARKERS,
    _node_is_provisioned,
    _user_node_connected,
    _utc_now_iso,
)
from .log_filter import tail_meaningful_lines
from .models import AbortedChild, CapturedError, ChildFailureRecord, PassedChild


# --- PR1i defaults (uniform with JobExecutor): every child gets ------------
# both a 25min provisioning cap and a 60min overall cap. The first one to
# fire wins. Helper-pod-only console state does NOT count as past
# provisioning (see _child_user_node_connected below + the shared
# _user_node_connected in job_executor.py).

DEFAULT_CHILD_POLL_INTERVAL_SECONDS = 60         # how often we re-check each child
DEFAULT_CHILD_STALL_THRESHOLD_SECONDS = 25 * 60  # PR1i: 25min PROVISIONING cap
DEFAULT_CHILD_OVERALL_TIMEOUT_SECONDS = 60 * 60  # PR1i: 60min OVERALL cap
DEFAULT_TAIL_LINES = 10                          # PR1i: tail-console length on abort

# Parent console line patterns we look for
_SCHED_RE = re.compile(r"Scheduling project:\s+(.+?)(?:\s*$)", re.MULTILINE)
_STARTING_RE = re.compile(r"Starting building:\s+(.+?)\s+#(\d+)", re.MULTILINE)

# PR1i.1: child-side detector is the SAME canonical 2-signal detector
# used for parents and normal jobs (lives in job_executor as
# _user_node_connected). Kept as a thin alias for historical name. See
# job_executor.py's _user_node_connected docstring + validation table
# for the design rationale (Signal A regex on `INFO [node()] Running
# on node: <non-pypeline>` + Signal B literal on `Scheduling project:`).
_child_user_node_connected = _user_node_connected


def _normalize_jenkins_path(human_path: str) -> str:
    """Convert Jenkins's display path 'A » B » C' to URL path 'A/B/C'.

    Jenkins logs separators with U+00BB (right-pointing double angle
    quotation mark) plus spaces around it. The Jenkins API and our
    OrbitApi.get_jenkins_job_console want forward slashes.
    """
    if not human_path:
        return ""
    # Replace » (with surrounding whitespace) with /
    cleaned = re.sub(r"\s*[»>]\s*", "/", human_path)
    return cleaned.strip().strip("/")


class _ChildState:
    """Per-child tracking state. Internal to ChildWatcher."""

    __slots__ = (
        "job_path",          # normalized e.g. ProTeTo/NPS_Tests/w2k16-orbit
        "build_number",      # int or None until first 'Starting building' seen
        "build_start",       # monotonic timestamp of when we first knew build #
        "phase",             # 'QUEUED' | 'BUILDING' | 'PAST_PROVISIONING' | 'TERMINAL' | 'ABORTED_BY_RUNNER'
        "last_console",      # last fetched console snapshot (or '')
        "terminal_status",   # Jenkins status if terminal
    )

    def __init__(self, job_path: str):
        self.job_path = job_path
        self.build_number = None
        self.build_start = None
        self.phase = "QUEUED"
        self.last_console = ""
        self.terminal_status = None


class ChildWatcher:
    """Per-parent watcher; spawn one per parent JobExecutor."""

    def __init__(
        self,
        orbit_api,                            # OrbitApi instance (thread-local per worker)
        parent_correlation_id: str,
        parent_job_path: str,                 # parent's own URL path
        parent_console_provider,              # callable returning latest parent console snapshot
        classifier: Optional[FailureClassifier] = None,
        poll_interval_seconds: float = DEFAULT_CHILD_POLL_INTERVAL_SECONDS,
        stall_threshold_seconds: float = DEFAULT_CHILD_STALL_THRESHOLD_SECONDS,
        overall_timeout_seconds: float = DEFAULT_CHILD_OVERALL_TIMEOUT_SECONDS,
        env_url_base: str = "",               # for building console URLs
    ):
        self._orbit_api = orbit_api
        self._parent_corr = parent_correlation_id
        self._parent_path = parent_job_path
        self._parent_console_provider = parent_console_provider
        self._classifier = classifier or FailureClassifier()
        self._poll_interval = float(poll_interval_seconds)
        self._stall_threshold = float(stall_threshold_seconds)
        # PR1i: 60min OVERALL cap per child (in addition to the 25min
        # provisioning cap). Either firing causes stop_build.
        self._overall_timeout = float(overall_timeout_seconds)
        self._env_url_base = env_url_base.rstrip("/")

        self._children: Dict[str, _ChildState] = {}
        self._lock = threading.Lock()         # guards _children dict
        self._stop_event = threading.Event()
        self._thread: Optional[threading.Thread] = None

        # Outputs (read by parent JobExecutor after stop())
        self.aborted_children: list = []
        self.classified_child_failures: list = []
        self.captured_errors: list = []
        # PR1k: per-bucket counters used by the renderer to show the
        # parent's "Children: 45/56 passed" rollup. Incremented inside
        # _handle_child_terminal + _abort_child as states transition.
        self.success_count: int = 0
        self.failure_count: int = 0
        self.aborted_count: int = 0
        # PR1l: full list of children that finished SUCCESS, so the new
        # collapsible PASSED section can show the per-test list (not just
        # the count). Populated alongside success_count.
        self.passed_children: list = []

    # --- public ---------------------------------------------------------------

    def start(self) -> None:
        """Spawn the daemon thread. Idempotent."""
        if self._thread is not None:
            return
        self._thread = threading.Thread(
            target=self._run,
            name=f"ChildWatcher-{self._parent_corr}",
            daemon=True,
        )
        self._thread.start()

    def stop(self, join_timeout: float = 10.0) -> None:
        """Signal shutdown and wait for the thread to flush. Idempotent."""
        self._stop_event.set()
        if self._thread is not None:
            self._thread.join(timeout=join_timeout)

    # --- main poll loop -------------------------------------------------------

    def _run(self) -> None:
        """Background loop: discover + track until parent signals stop."""
        Log.info(
            f"[{self._parent_corr}] ChildWatcher started "
            f"(parent={self._parent_path}, poll={self._poll_interval:.0f}s, "
            f"provisioning_cap={self._stall_threshold / 60:.0f}min, "
            f"overall_cap={self._overall_timeout / 60:.0f}min)"
        )
        try:
            while not self._stop_event.is_set():
                try:
                    self._do_one_pass()
                except Exception as exc:  # noqa: BLE001 - never let watcher die silently
                    self._capture("watcher_poll", exc)
                    Log.warn(
                        f"[{self._parent_corr}] ChildWatcher pass raised "
                        f"{type(exc).__name__}: {exc}"
                    )
                # cooperative wait that respects stop_event
                self._stop_event.wait(timeout=self._poll_interval)
        finally:
            Log.info(
                f"[{self._parent_corr}] ChildWatcher stopped "
                f"(tracked={len(self._children)}, "
                f"aborted={len(self.aborted_children)}, "
                f"failed={len(self.classified_child_failures)})"
            )

    def _do_one_pass(self) -> None:
        """One discovery + per-child poll cycle."""
        # 1. Discover new children from parent's console
        parent_console = self._safe_parent_console()
        if parent_console:
            self._discover_from_console(parent_console)
            self._resolve_build_numbers_from_console(parent_console)

        # 2. For each tracked child still in flight: check status / provisioning
        with self._lock:
            children_snapshot = list(self._children.values())

        for child in children_snapshot:
            if self._stop_event.is_set():
                return
            # Skip children we've already resolved.
            # PR1i: PAST_PROVISIONING children are STILL polled because the
            # OVERALL 60min cap applies to them too (and we still want to
            # classify their eventual terminal status). _poll_child handles
            # the phase logic.
            if child.phase in ("TERMINAL", "ABORTED_BY_RUNNER"):
                continue
            try:
                self._poll_child(child)
            except Exception as exc:  # noqa: BLE001
                self._capture(f"poll_child:{child.job_path}", exc)
                Log.warn(
                    f"[{self._parent_corr}] poll_child({child.job_path}) raised "
                    f"{type(exc).__name__}: {exc}"
                )

    # --- discovery ------------------------------------------------------------

    def _discover_from_console(self, parent_console: str) -> None:
        """Scan parent console for new 'Scheduling project:' lines."""
        for match in _SCHED_RE.finditer(parent_console):
            raw_path = match.group(1).strip()
            path = _normalize_jenkins_path(raw_path)
            if not path:
                continue
            # Skip self-reference (parents sometimes log their own queue)
            if path == self._parent_path:
                continue
            with self._lock:
                if path not in self._children:
                    self._children[path] = _ChildState(job_path=path)
                    Log.info(
                        f"[{self._parent_corr}] ChildWatcher: discovered child "
                        f"{path} (queued)"
                    )

    def _resolve_build_numbers_from_console(self, parent_console: str) -> None:
        """Scan for 'Starting building: <path> #<N>' lines to resolve build #s."""
        for match in _STARTING_RE.finditer(parent_console):
            raw_path = match.group(1).strip()
            path = _normalize_jenkins_path(raw_path)
            try:
                build_num = int(match.group(2))
            except (TypeError, ValueError):
                continue
            with self._lock:
                child = self._children.get(path)
                if child is None:
                    # Sometimes 'Starting' arrives before 'Scheduling' in
                    # buffered consoles -- register on the fly.
                    child = _ChildState(job_path=path)
                    self._children[path] = child
                if child.build_number is None:
                    child.build_number = build_num
                    child.build_start = time.monotonic()
                    child.phase = "BUILDING"
                    Log.info(
                        f"[{self._parent_corr}] ChildWatcher: {path} build "
                        f"#{build_num} started (begin stall countdown)"
                    )

    # --- per-child poll -------------------------------------------------------

    def _poll_child(self, child: _ChildState) -> None:
        """Check one child's status; abort if PROV-stalled or OVERALL-timed-out.

        PR1i: two independent hard caps -- 25min provisioning + 60min overall.
        Whichever fires first wins. The OVERALL cap applies regardless of
        whether the child has connected its user node; provisioning-only
        applies pre-user-node-connect.
        """
        if child.build_number is None:
            # Still queued; nothing to poll. We've already attempted to
            # resolve via console scan in _do_one_pass; nothing more to try
            # without a Jenkins API query (kept out of this PR for cost).
            return

        # 1. Is it terminal?
        terminal_status = self._safe_get_status(child.job_path, child.build_number)
        if terminal_status is not None:
            self._handle_child_terminal(child, terminal_status)
            return

        # 2. Not terminal. Fetch console; check provisioning state.
        # PR1i: use canonical _user_node_connected detector (helper-pod
        # markers do NOT count).
        console = self._safe_get_console(child.job_path, child.build_number)
        if console:
            child.last_console = console
            if _user_node_connected(console):
                if child.phase != "PAST_PROVISIONING":
                    child.phase = "PAST_PROVISIONING"
                    Log.info(
                        f"[{self._parent_corr}] ChildWatcher: {child.job_path} "
                        f"#{child.build_number} user node connected "
                        f"(runner stops watching for prov stall)"
                    )

        # 3. PR1i: OVERALL timeout (60min) -- applies regardless of phase.
        #    Fires for any child still running past the cap, even one that
        #    has passed provisioning. The user spec: "1 hour is the hard
        #    timeout for all jobs."
        if child.build_start is not None:
            building_elapsed = time.monotonic() - child.build_start
            if building_elapsed > self._overall_timeout:
                self._abort_child_for_overall_timeout(child, building_elapsed)
                return

            # 4. PROVISIONING timeout (25min) -- only fires when child is
            #    still in provisioning (user node never connected).
            if (
                child.phase != "PAST_PROVISIONING"
                and building_elapsed > self._stall_threshold
            ):
                self._abort_child_for_stall(child, building_elapsed)

    def _handle_child_terminal(self, child: _ChildState, status: str) -> None:
        """Record terminal child; classify if non-SUCCESS."""
        child.phase = "TERMINAL"
        child.terminal_status = status
        Log.info(
            f"[{self._parent_corr}] ChildWatcher: {child.job_path} "
            f"#{child.build_number} terminal status={status}"
        )
        if status == "SUCCESS":
            # PR1k: count for the parent's children-rollup line
            self.success_count += 1
            # PR1l: also record the full PassedChild entry so the
            # renderer can list every passed test (collapsible) in the
            # GChat card rather than just emitting "N passed".
            self.passed_children.append(PassedChild(
                job_path=child.job_path,
                build_number=child.build_number,
                console_url=self._build_console_url(child.job_path, child.build_number),
            ))
            return  # nothing else to report
        # Non-SUCCESS terminal -> count as failure for the rollup. Note
        # that runner-aborted children take the _abort_child path (which
        # increments aborted_count) -- this branch only handles Jenkins-
        # side FAILURE / UNSTABLE / Jenkins-cancelled ABORTED.
        self.failure_count += 1
        # PR1m FIX #1: always fetch FRESH console on terminal-failure.
        # The previous `child.last_console or self._safe_get_console(...)`
        # short-circuited to a STALE cached snapshot from the last poll
        # cycle, which often didn't yet contain the final error lines
        # (e.g. CDA "Status":"Error" JSON body). The cached console is
        # only a fallback if the fresh fetch fails.
        # Verified against build #15 centos9 #39: the cda_machine_not_found
        # pattern fires on the fresh console but missed on the stale one,
        # causing the smart_error_line to fall through to UNKNOWN.
        fresh_console = self._safe_get_console(child.job_path, child.build_number)
        console = fresh_console or child.last_console or ""
        classification = self._classifier.classify(
            console_text=console,
            status=status,
            runner_abort_reason=None,  # this was Jenkins-side, not runner-aborted
        )
        # PR1k: ALSO run the smart extractor to get the operator-facing
        # one-line error. This is what the new flat-list renderer prints.
        # PR1p: extractor now returns 3-tuple (pattern_id, short, detail_lines).
        pattern_id, smart_line, detail_lines = extract_abort_cause_safe(console)
        self.classified_child_failures.append(ChildFailureRecord(
            job_path=child.job_path,
            build_number=child.build_number,
            console_url=self._build_console_url(child.job_path, child.build_number),
            jenkins_status=status,
            classification=classification,
            smart_error_line=smart_line,
            abort_pattern_id=pattern_id,
            detail_lines=detail_lines,
        ))

    def _abort_child_for_stall(self, child: _ChildState, building_elapsed: float) -> None:
        """Call stop_build on the child + record AbortedChild (provisioning).

        PR1g post-review (H4): re-confirm the build is STILL running before
        stopping it. The parent console snapshot we used to discover this
        child can be minutes stale.
        """
        self._abort_child(
            child,
            building_elapsed=building_elapsed,
            reason="provisioning_stall",
            threshold_seconds=self._stall_threshold,
            log_phrase=(
                f"stuck in provisioning for {building_elapsed:.0f}s "
                f"(>{self._stall_threshold:.0f}s)"
            ),
        )

    def _abort_child_for_overall_timeout(
        self, child: _ChildState, building_elapsed: float
    ) -> None:
        """PR1i: child exceeded the OVERALL runtime cap (60min default)."""
        self._abort_child(
            child,
            building_elapsed=building_elapsed,
            reason="overall_timeout",
            threshold_seconds=self._overall_timeout,
            log_phrase=(
                f"overall runtime {building_elapsed:.0f}s exceeded "
                f"60min cap (>{self._overall_timeout:.0f}s)"
            ),
        )

    def _abort_child(
        self,
        child: _ChildState,
        building_elapsed: float,
        reason: str,
        threshold_seconds: float,
        log_phrase: str,
    ) -> None:
        """Shared abort path for provisioning_stall AND overall_timeout.

        Steps:
          1. Confirmation read (H4) -- if child reached terminal between
             polls, promote to TERMINAL + classify; do NOT stop_build.
          2. Call stop_build (best-effort; record intent even on failure).
          3. Capture last 10 meaningful console lines (PR1i) so the GChat
             card shows where the child was when we killed it.
          4. Record AbortedChild on the parent's outcome.
        """
        current_status = self._safe_get_status(child.job_path, child.build_number)
        if current_status is not None:
            Log.info(
                f"[{self._parent_corr}] ChildWatcher: {child.job_path} "
                f"#{child.build_number} reached terminal "
                f"status={current_status} between polls -- not stopping"
            )
            self._handle_child_terminal(child, current_status)
            return

        Log.warn(
            f"[{self._parent_corr}] ChildWatcher: {child.job_path} "
            f"#{child.build_number} {log_phrase} -> stop_build (reason={reason})"
        )
        try:
            self._orbit_api.stop_build(child.job_path, child.build_number)
        except Exception as exc:  # noqa: BLE001
            Log.error(
                f"[{self._parent_corr}] ChildWatcher: stop_build({child.job_path} "
                f"#{child.build_number}) raised {type(exc).__name__}: {exc}"
            )
            # Even if stop_build failed, record the intent so the operator sees it
        child.phase = "ABORTED_BY_RUNNER"
        # PR1k: count for the parent's children-rollup line
        self.aborted_count += 1
        # PR1i: capture child's console tail at abort time. Try a fresh
        # fetch first so we get the most recent state; fall back to the
        # last cached snapshot if Jenkins is unreachable right now.
        fresh_console = self._safe_get_console(child.job_path, child.build_number)
        if fresh_console:
            child.last_console = fresh_console
        full_console = child.last_console or ""
        tail = tail_meaningful_lines(full_console, DEFAULT_TAIL_LINES)
        # PR1k: run the smart extractor on the FULL captured console
        # (not just the tail -- the cause line is usually far above
        # Jenkins's own cleanup chatter at the bottom).
        # PR1p: extractor now returns 3-tuple (pattern_id, short, detail_lines).
        pattern_id, smart_line, detail_lines = extract_abort_cause_safe(full_console)
        self.aborted_children.append(AbortedChild(
            job_path=child.job_path,
            build_number=child.build_number,
            console_url=self._build_console_url(child.job_path, child.build_number),
            building_elapsed_seconds=building_elapsed,
            stall_threshold_seconds=threshold_seconds,
            reason=reason,
            last_console_lines=tail,
            smart_error_line=smart_line,
            abort_pattern_id=pattern_id,
            detail_lines=detail_lines,
        ))

    # --- I/O helpers ----------------------------------------------------------

    def _safe_parent_console(self) -> str:
        try:
            return self._parent_console_provider() or ""
        except Exception as exc:  # noqa: BLE001
            self._capture("parent_console_provider", exc)
            return ""

    def _safe_get_status(self, job_path: str, build_number: int):
        """Return terminal status string, or None if still running / unknown.

        PR1g post-review (H3): if the first attempt raises (often because
        jenkinsapi's session has gone stale on a long-lived watcher
        thread), reinit the server ONCE and retry. We still NEVER abort
        based on a failed status query -- but the reinit lets us recover
        from sticky 401/403 + cookie-jar drift that otherwise persists
        for the lifetime of the watcher.
        """
        try:
            build = self._orbit_api.server[job_path].get_build(build_number)
            try:
                build.poll()
            except Exception:  # noqa: BLE001
                pass
            return build.get_status()
        except Exception as exc:  # noqa: BLE001
            Log.debug(
                f"[{self._parent_corr}] ChildWatcher: get_status({job_path} "
                f"#{build_number}) raised {type(exc).__name__}: {exc}; reinit + retry"
            )
        # Single reinit + retry. Failure on retry returns None (caller never aborts).
        try:
            self._orbit_api._initialize_server()  # noqa: SLF001 - intentional
        except Exception as exc:  # noqa: BLE001
            Log.warn(
                f"[{self._parent_corr}] ChildWatcher: orbit_api reinit raised "
                f"{type(exc).__name__}: {exc}"
            )
            return None
        try:
            build = self._orbit_api.server[job_path].get_build(build_number)
            try:
                build.poll()
            except Exception:  # noqa: BLE001
                pass
            return build.get_status()
        except Exception as exc:  # noqa: BLE001
            Log.debug(
                f"[{self._parent_corr}] ChildWatcher: get_status({job_path} "
                f"#{build_number}) failed AFTER reinit: {type(exc).__name__}: {exc}"
            )
            return None

    def _safe_get_console(self, job_path: str, build_number: int) -> str:
        try:
            return self._orbit_api.get_jenkins_job_console(job_path, build_number) or ""
        except Exception as exc:  # noqa: BLE001
            Log.debug(
                f"[{self._parent_corr}] ChildWatcher: get_console({job_path} "
                f"#{build_number}) raised {type(exc).__name__}: {exc}"
            )
            return ""

    def _build_console_url(self, job_path: str, build_number: int) -> str:
        if not self._env_url_base or build_number is None:
            return ""
        # Mirror trigger_master_builds.py _create_jenkins_job_url
        url_path = job_path.replace("/", "/job/")
        prefix = job_path.split("/")[0].lower()
        return f"{self._env_url_base}/product/{prefix}/job/{url_path}/{build_number}/console"

    def _capture(self, where: str, exc: BaseException) -> None:
        self.captured_errors.append(CapturedError(
            captured_at=f"child_watcher:{where}",
            exception_class=f"{exc.__class__.__module__}.{exc.__class__.__name__}",
            exception_message=str(exc),
            traceback="".join(
                traceback.format_exception(type(exc), exc, exc.__traceback__)
            ),
            correlation_id=self._parent_corr,
        ))
