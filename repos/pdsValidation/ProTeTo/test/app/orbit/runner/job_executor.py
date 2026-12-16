"""
JobExecutor: controlled trigger + per-job timeout + provisioning-stall guard.

Why this exists
---------------
Legacy `OrbitApi.trigger_jenkins_job(..., wait=True)` calls
`build.block_until_complete()` underneath. That call has no timeout,
no phase awareness, and gives the caller no `Build` handle until after
it returns. As a result:

  * a Jenkins child that hangs in NPS / CDA VM provisioning pins a worker
    for the full Jenkins-side timeout (~30 min executor / 5h stage), and
  * the parent `wait(timeout=3600)` in trigger_master_builds.py silently
    drops the still-pending future on outer timeout, losing the entry
    from the GChat summary entirely.

`JobExecutor` runs the build itself (bypassing trigger_jenkins_job's
wait=True path), so it can:

  1. Enforce a per-job wall-clock ceiling and `build.stop()` on expiry.
  2. Detect "stuck in provisioning": if no `Orbit Build Record ID:`
     marker appears in the build's console past a stall threshold
     (default 10 min), the build has never made it past NPS provisioning
     into our pipeline-common stages -> abort early and surface
     STUCK_PROVISIONING.
  3. Record phase transitions for the upcoming JSON artifact.

This module deliberately uses `jenkinsapi` primitives directly via the
`OrbitApi.server` handle rather than touching `OrbitApi` itself, so PR1
stays scoped to `test/app/orbit/` and does not modify any lib/ code.
"""
from __future__ import annotations

import re
import threading
import time
import traceback
import uuid
from datetime import datetime, timezone
from typing import Optional

from utils.logger import Log

from .exceptions import (
    JenkinsApiError,
    JobTimeout,
    ProvisioningStall,
    RunnerError,
)
from .log_filter import tail_meaningful_lines
from .models import CapturedError, ExecutionOutcome, PhaseTransition

# --- PR1i: uniform timeouts for EVERY job (parent / child / normal) ----------
# Per user spec (2026-06-26):
#   * 25 min PROVISIONING cap: if no past-provisioning marker by then,
#     stop_build and surface STUCK_PROVISIONING with console tail.
#   * 60 min OVERALL cap: if build still running for ANY reason by then,
#     stop_build and surface ABORTED_OVERALL_TIMEOUT with console tail.
# Per-class knobs in trigger_master_build_config.py are now ignored unless
# explicitly overridden (we accept them only as an escape hatch).
DEFAULT_TIMEOUT_SECONDS = 60 * 60                 # 60 min OVERALL hard ceiling
DEFAULT_STALL_THRESHOLD_SECONDS = 25 * 60         # 25 min PROVISIONING hard ceiling
DEFAULT_POLL_INTERVAL_SECONDS = 30                # how often we check status + console
DEFAULT_QUEUE_WAIT_SECONDS = 15 * 60              # how long we'll wait for build to START
DEFAULT_TAIL_LINES = 10                           # PR1i: console-tail length on abort

# PR1i.1: CANONICAL 2-signal past-provisioning detector.
#
# Per Deepanshu 2026-06-26: BuildRecord ID is the ultimate truth. If
# pipeline-common's node() decorator successfully ran on the user node,
# it logs `INFO [node()] Running on node: <NAME>` from INSIDE the
# wrapped block (so it only fires AFTER user-node attach + decorator
# setup). The exception is fan-out parents that run `parallel { build
# job: }` on the Jenkins master with no node() block at all -- those
# never emit Signal A by design, but they DO emit `Scheduling project:`
# per Jenkins's downstream-queue logging.
#
# Validated against real build #12 consoles:
#
#   Job                                          Signal A   Signal B   Verdict
#   -----------------------------------------    --------   --------   --------
#   rhel81_latest #36 (healthy)                  YES        NO         SUCCESS
#   osx12p66-x14-trellix-skyhigh-orbit #36       NO         NO         stuck -> abort
#   DockerImageUpload #38                        NO         NO         stuck -> abort
#   NPS_Tests/load_main_job #36 (fan-out parent) NO         YES (67x)  healthy parent
#
# Everything else -- raw `Running on`, `is provisioned from template`,
# `[Pipeline] stage|echo|sh|withCredentials|withEnv` -- was either
# helper-pod noise (the orbit two-agent dance allocates `pypeline-XXX`
# helper FIRST + emits all those markers for ITSELF, before the user
# node is requested) or master-side pre-node noise (pipeline-common's
# `radar()` and `withCredentials` calls fire on Jenkins master while
# the build is still in queue for a node). The PR1i HIGH-severity
# review fix that added _STAGE_PROGRESS_MARKERS was based on that
# misunderstanding; this version drops them all.
_PYPELINE_POD_PREFIX = "pypeline-"

# Signal A regex: pipeline-common's vars/node.groovy logs this from
# inside the user-side wrapper after the executor attaches. The pattern
# is the literal:
#     INFO [node()] Running on node: <NODE_NAME>
# We accept it iff <NODE_NAME> does NOT start with `pypeline-`, because
# the pypeline helper pod also enters a `node('pypeline')` block (for
# its own provisioning work) and would otherwise satisfy the regex.
_USER_NODE_RUNNING_RE = re.compile(
    r"INFO\s+\[node\(\)\]\s+Running on node:\s*(\S+)"
)

# Signal B literal: Jenkins emits one `Scheduling project: <child>` per
# downstream `build job:` invocation. Only fan-out parents produce this.
# A normal job could in theory print the literal in its own output and
# false-pass, but the 60min OVERALL cap is the backstop.
_SCHEDULING_LITERAL = "Scheduling project:"


def _user_node_connected(console_text: str) -> bool:
    """Return True iff the build has progressed past initial node
    provisioning, using ONLY the two canonical signals (see module
    commentary above for the design rationale).
    """
    if not console_text:
        return False
    # Signal B is a cheap substring test; try it first.
    if _SCHEDULING_LITERAL in console_text:
        return True
    # Signal A: walk the regex matches and skip pypeline-helper names.
    for m in _USER_NODE_RUNNING_RE.finditer(console_text):
        name = m.group(1)
        if not name.startswith(_PYPELINE_POD_PREFIX):
            return True
    return False


# Executor-starvation detector (QA Master_Job/test #4, 2026-12-04).
#
# When a pipeline reaches `node('<label>')` and every executor/pod for that
# label is busy, Jenkins prints
#     Still waiting to schedule task
#     Waiting for next available executor on '<label>'
# and then NOTHING until an executor frees up. That is a CAPACITY queue, not
# a stuck provisioning: on QA ProTeTo only ~3 mlos3_latest pods ran at once,
# 6 healthy jobs sat in this state, and the 25min provisioning cap killed
# them all before a pod freed up. Time spent in this state is therefore
# excluded from the provisioning (stall) clock. The 60min OVERALL cap still
# counts it, so a label with zero capacity cannot hang the runner forever.
#
# "There are no nodes with the label" (label doesn't exist / no cloud) is
# deliberately NOT matched -- that is a real misconfiguration.
_EXECUTOR_WAIT_RE = re.compile(
    r"Waiting for next available executor on\s+['‘’\"]?([^'‘’\"\s]+)"
)
# Any of these AFTER the last wait line means an executor was assigned.
_EXECUTOR_ASSIGNED_MARKERS = ("Running on ", "is provisioned from template")


def _waiting_for_executor(console_text: str) -> Optional[str]:
    """Return the label the build is CURRENTLY queued on, else None.

    "Currently" = the last 'Waiting for next available executor' line has
    no executor-assigned marker after it.
    """
    if not console_text:
        return None
    last = None
    for last in _EXECUTOR_WAIT_RE.finditer(console_text):
        pass
    if last is None:
        return None
    tail = console_text[last.end():]
    if any(marker in tail for marker in _EXECUTOR_ASSIGNED_MARKERS):
        return None
    return last.group(1)


# Back-compat re-exports for child_watcher.py et al. The historical
# NODE_PROVISIONED_MARKERS tuple is preserved as documentation only --
# child_watcher imports it but never iterates it (the detector is the
# function above). _node_is_provisioned remains a function-level alias.
NODE_PROVISIONED_MARKERS = (
    "INFO [node()] Running on node:",
    "Scheduling project:",
)
_node_is_provisioned = _user_node_connected


def _utc_now_iso() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


class JobExecutor:
    """Run a single Jenkins job with controlled wait + timeout + stall guard.

    Threadsafe with respect to one (orbit_api, job_path) pair per executor;
    callers should construct one executor per worker.
    """

    def __init__(
        self,
        orbit_api,
        job_path: str,
        timeout_seconds: float = DEFAULT_TIMEOUT_SECONDS,
        stall_threshold_seconds: float = DEFAULT_STALL_THRESHOLD_SECONDS,
        poll_interval_seconds: float = DEFAULT_POLL_INTERVAL_SECONDS,
        queue_wait_seconds: float = DEFAULT_QUEUE_WAIT_SECONDS,
        cancel_event: Optional[threading.Event] = None,
        # PR1g: enable per-child watching. When True, spawn a ChildWatcher
        # the moment the first 'Scheduling project:' OR 'Starting building:'
        # line appears in this build's console. env_url_base is needed so the
        # watcher can build operator-friendly console URLs.
        enable_child_watcher: bool = True,
        env_url_base: str = "",
        # PR1g (post-review H1 fix): ChildWatcher MUST have its OWN OrbitApi
        # (own requests.Session) -- sharing self.orbit_api with a background
        # thread reintroduces the same concurrent-mutation race that PR1b's
        # thread-local fix eliminated (saw 5/12 fabricated terminals on
        # build #4 PROD).
        #
        # The factory is a zero-arg callable returning a fresh OrbitApi for
        # this (env, product) tuple. When None, the watcher will NOT spawn
        # (we refuse to risk the race) and a warning is logged.
        orbit_api_factory=None,
    ):
        self.orbit_api = orbit_api
        self.job_path = job_path
        self.timeout_seconds = float(timeout_seconds)
        self.stall_threshold_seconds = float(stall_threshold_seconds)
        self.poll_interval_seconds = float(poll_interval_seconds)
        self.queue_wait_seconds = float(queue_wait_seconds)
        self.cancel_event = cancel_event or threading.Event()
        self.correlation_id = uuid.uuid4().hex[:12]
        self._phase_transitions: list[PhaseTransition] = []
        self._captured_errors: list[CapturedError] = []
        self._enable_child_watcher = bool(enable_child_watcher)
        self._env_url_base = env_url_base
        self._orbit_api_factory = orbit_api_factory
        self._child_watcher = None              # spawned lazily on first marker
        self._last_console_for_watcher = ""     # snapshot exposed to ChildWatcher

    # --- public ---------------------------------------------------------------
    def run(self, params_dict: Optional[dict] = None) -> ExecutionOutcome:
        """Trigger, wait, time-box. Returns ExecutionOutcome; never raises Jenkins errors."""
        start_wall = time.monotonic()
        self._record_phase("QUEUED")

        try:
            job, queue_item = self._invoke_job(params_dict or {})
        except Exception as exc:  # noqa: BLE001 - we want to capture anything
            self._capture("trigger", exc)
            return self._make_outcome(
                status="ERROR",
                duration=time.monotonic() - start_wall,
            )

        # Wait for queue -> running transition (bounded)
        try:
            build = self._wait_for_build_to_start(queue_item)
        except Exception as exc:  # noqa: BLE001
            self._capture("wait_for_build", exc)
            return self._make_outcome(
                status="ERROR",
                duration=time.monotonic() - start_wall,
            )

        if build is None:
            # Queue wait timed out -> nothing to abort; surface as ERROR for now
            Log.error(
                f"[{self.correlation_id}] {self.job_path} did not leave the queue "
                f"within {self.queue_wait_seconds:.0f}s"
            )
            return self._make_outcome(
                status="ERROR",
                duration=time.monotonic() - start_wall,
            )

        build_number = self._safe_get_build_number(queue_item)
        # PR1c diagnostic: log the resolved identity of the build we're about
        # to track. Build URL is the SOURCE OF TRUTH; build_number from the
        # queue item can be stale under load (jenkinsapi may return the
        # previous build's number before the executor is assigned).
        build_url = self._safe_build_url(build)
        Log.info(
            f"[{self.correlation_id}] {self.job_path} #{build_number} is building "
            f"(timeout={self.timeout_seconds:.0f}s, "
            f"stall={self.stall_threshold_seconds:.0f}s) "
            f"build_url={build_url}"
        )

        # PR1c sanity check: after block_until_building returned, immediately
        # ask Jenkins whether the build is in fact running. If get_status() is
        # not None right now, jenkinsapi handed us a STALE Build (likely the
        # previous build of the same job). Refuse to trust the cached handle
        # in that case and re-fetch by URL.
        sanity_status = None
        try:
            try:
                build.poll()
            except Exception:  # noqa: BLE001
                pass
            sanity_status = build.get_status()
        except Exception as exc:  # noqa: BLE001
            Log.warn(
                f"[{self.correlation_id}] sanity-check get_status raised: "
                f"{type(exc).__name__}: {exc}"
            )
        if sanity_status is not None:
            Log.error(
                f"[{self.correlation_id}] {self.job_path} #{build_number} "
                f"SANITY CHECK FAILED: block_until_building handed back a "
                f"build that already reports status={sanity_status!r}. "
                f"This is almost certainly a stale handle to the PREVIOUS "
                f"build. Will treat as runner_exception so the orchestrator "
                f"does not commit this bogus verdict."
            )
            self._capture(
                "sanity_check",
                RuntimeError(
                    f"stale build handle: queue_item.block_until_building "
                    f"returned a build that already has status={sanity_status}"
                ),
            )
            self._record_phase(
                "RUNNER_ERROR",
                note=f"stale build handle (already status={sanity_status})",
            )
            return self._make_outcome(
                status="ERROR",
                build_number=build_number,
                duration=time.monotonic() - start_wall,
                console_text="",
                runner_abort_reason="stale_build_handle",
            )

        self._record_phase("PROVISIONING", note=f"build #{build_number}")

        # PR1d: capture build-start time SEPARATELY from run() start time.
        # The timeout and stall thresholds MUST be measured from when the build
        # actually started executing in Jenkins -- NOT from when run() began.
        #
        # Previous bug (seen in build #7): signing-tests-dev waited ~29 min in
        # the Jenkins queue before getting an executor. By the time
        # block_until_building returned, `time.monotonic() - start_wall` was
        # already > 900s, so the very first poll check after that triggered
        # the stall guard and falsely aborted a build that had just begun.
        building_start_wall = time.monotonic()

        # --- poll loop --------------------------------------------------------
        provisioning_phase_done = False
        last_console = ""
        # Executor-starvation accounting (see _waiting_for_executor): seconds
        # this build spent queued on a busy label; excluded from the stall clock.
        executor_wait_seconds = 0.0
        waiting_label: Optional[str] = None
        last_poll_wall = building_start_wall
        # Bug #1 hardening: count consecutive poll cycles where we couldn't
        # determine the build state. After enough, we give up and surface ERROR
        # rather than spinning forever -- but we NEVER fabricate a terminal
        # verdict from a single failed poll (the v1 bug that orphaned builds).
        max_consecutive_unknown = max(
            10,
            int(self.timeout_seconds // self.poll_interval_seconds // 4) or 10,
        )
        consecutive_unknown = 0
        try:
            while True:
                if self.cancel_event.is_set():
                    raise RunnerError("cancelled by orchestrator")

                # `elapsed` is the TOTAL wall-clock time (queue wait + build
                # time); used for the duration field in the outcome.
                # `building_elapsed` is the time since the build actually
                # started executing; used for timeout + stall checks so queue
                # latency is never counted against the build's budget.
                elapsed = time.monotonic() - start_wall
                building_elapsed = time.monotonic() - building_start_wall

                # PR1i review-fix MEDIUM-2: terminal-status check goes
                # FIRST so a build that genuinely succeeded right at the
                # 60min OVERALL boundary is not retroactively marked as
                # ABORTED_OVERALL_TIMEOUT.
                #
                # 1. Check Jenkins for terminal status FIRST.
                #    _poll_terminal_status returns None for "still running OR
                #    unknown" and a status string only on positive
                #    confirmation of completion.
                status = self._poll_terminal_status(build, build_number)
                if status is not None:
                    # Confirmed terminal. Refresh console one last time so the
                    # outcome carries the FINAL console (not a mid-flight tail).
                    final_console = self._fetch_console_safely(build_number)
                    if final_console:
                        last_console = final_console
                    self._record_phase(status)
                    Log.info(
                        f"[{self.correlation_id}] {self.job_path} #{build_number} "
                        f"terminal status={status} after {elapsed:.0f}s"
                    )
                    return self._make_outcome(
                        status=status,
                        build_number=build_number,
                        duration=elapsed,
                        console_text=last_console,
                    )

                # 2. Still running per Jenkins -- NOW check OVERALL cap.
                #    If we're at the boundary and a status update is in
                #    flight, the next poll catches it and we don't falsely
                #    abort.
                if building_elapsed > self.timeout_seconds:
                    Log.warn(
                        f"[{self.correlation_id}] {self.job_path} #{build_number} "
                        f"exceeded OVERALL timeout {self.timeout_seconds:.0f}s "
                        f"(building_elapsed={building_elapsed:.0f}s, "
                        f"executor_wait={executor_wait_seconds:.0f}s"
                        f"{f', still queued on {waiting_label!r}' if waiting_label else ''}"
                        f") -> stop_build"
                    )
                    self._abort_build(build_number)
                    queued_note = (
                        f"; still waiting for an executor on '{waiting_label}' "
                        f"(label at capacity) after {executor_wait_seconds / 60:.0f}min"
                        if waiting_label else ""
                    )
                    raise JobTimeout(
                        f"overall timeout {self.timeout_seconds / 60:.0f}min exceeded"
                        f"{queued_note}"
                    )

                # 3. Refresh console (used for stall detection + last-known tail).
                console = self._fetch_console_safely(build_number)
                if console:
                    last_console = console
                    # PR1g: expose latest snapshot to ChildWatcher thread.
                    # str assignment is atomic in CPython so no lock needed.
                    self._last_console_for_watcher = console
                    consecutive_unknown = 0  # we can talk to Jenkins
                else:
                    console = last_console
                    consecutive_unknown += 1

                # 4. PR1i: Has the build progressed past node-provisioning?
                #    Canonical detector -- user node connected OR fan-out started.
                #    The pypeline helper pod is deliberately NOT counted as
                #    past-provisioning (see _user_node_connected docstring).
                if not provisioning_phase_done and _user_node_connected(console):
                    provisioning_phase_done = True
                    self._record_phase(
                        "RUNNING",
                        note="user node connected (or fan-out started)",
                    )

                # 4a. Executor starvation: while Jenkins says the build is
                #     waiting for an executor, pause the provisioning clock.
                #     The interval since the previous poll is attributed to
                #     the state seen NOW (poll granularity, ~30s).
                now_wall = time.monotonic()
                poll_delta = now_wall - last_poll_wall
                last_poll_wall = now_wall
                current_wait = (
                    None if provisioning_phase_done else _waiting_for_executor(console)
                )
                if current_wait:
                    executor_wait_seconds += poll_delta
                    if current_wait != waiting_label:
                        Log.info(
                            f"[{self.correlation_id}] {self.job_path} #{build_number} "
                            f"waiting for an executor on '{current_wait}' "
                            f"(label at capacity) -> provisioning clock paused"
                        )
                elif waiting_label:
                    Log.info(
                        f"[{self.correlation_id}] {self.job_path} #{build_number} "
                        f"executor on '{waiting_label}' assigned after "
                        f"{executor_wait_seconds:.0f}s total executor wait"
                    )
                waiting_label = current_wait
                provisioning_elapsed = building_elapsed - executor_wait_seconds

                # 4b. PR1g: spawn ChildWatcher lazily on first 'Scheduling
                #     project:' line. Only parent jobs emit it; normal jobs
                #     never trigger the spawn.
                self._maybe_spawn_child_watcher(console, build_number)

                # 5. PR1i: PROVISIONING timeout (25min default).
                #    Past threshold of BUILD time AND user node never
                #    connected -> abort. Helper-pod-only markers don't
                #    count (see _user_node_connected).
                #    Time queued for an executor (4a) is excluded.
                if (
                    not provisioning_phase_done
                    and not current_wait
                    and provisioning_elapsed > self.stall_threshold_seconds
                ):
                    Log.warn(
                        f"[{self.correlation_id}] {self.job_path} #{build_number} "
                        f"user node not connected after "
                        f"{self.stall_threshold_seconds:.0f}s of build time "
                        f"(building_elapsed={building_elapsed:.0f}s, "
                        f"executor_wait={executor_wait_seconds:.0f}s excluded); neither "
                        f"'INFO [node()] Running on node: <non-pypeline>' nor "
                        f"'Scheduling project:' seen -> stop_build"
                    )
                    self._abort_build(build_number)
                    raise ProvisioningStall(
                        f"no canonical past-provisioning marker after "
                        f"{self.stall_threshold_seconds / 60:.0f}min of build time"
                    )

                # 6. Escape hatch: too many consecutive poll cycles where we
                #    couldn't even fetch console (Jenkins effectively unreachable
                #    for this worker). Bail with ERROR rather than spinning.
                if consecutive_unknown >= max_consecutive_unknown:
                    Log.error(
                        f"[{self.correlation_id}] {self.job_path} #{build_number} "
                        f"unable to fetch console for {consecutive_unknown} "
                        f"consecutive polls; bailing without aborting the build "
                        f"(Jenkins may still complete it)"
                    )
                    still_running_note = self._best_effort_is_still_running(build_number)
                    self._record_phase(
                        "RUNNER_ERROR",
                        note=(
                            f"jenkins unreachable for {consecutive_unknown} "
                            f"polls | {still_running_note}"
                        ),
                    )
                    return self._make_outcome(
                        status="ERROR",
                        build_number=build_number,
                        duration=elapsed,
                        console_text=last_console,
                        runner_abort_reason="jenkins_unreachable",
                    )

                time.sleep(self.poll_interval_seconds)

        except JobTimeout as exc:
            self._record_phase("ABORTED_OVERALL_TIMEOUT", note=str(exc))
            return self._make_outcome(
                status=JobTimeout.abort_status,
                build_number=build_number,
                duration=time.monotonic() - start_wall,
                console_text=last_console,
                runner_abort_reason="overall_timeout",
                last_console_lines=tail_meaningful_lines(last_console, DEFAULT_TAIL_LINES),
            )
        except ProvisioningStall as exc:
            self._record_phase("STUCK_PROVISIONING", note=str(exc))
            return self._make_outcome(
                status=ProvisioningStall.abort_status,
                build_number=build_number,
                duration=time.monotonic() - start_wall,
                console_text=last_console,
                runner_abort_reason="stall",
                last_console_lines=tail_meaningful_lines(last_console, DEFAULT_TAIL_LINES),
            )
        except RunnerError as exc:
            # orchestrator cancelled us
            self._record_phase("ABORTED_RUNNER_BUDGET", note=str(exc))
            return self._make_outcome(
                status="ABORTED_RUNNER_BUDGET",
                build_number=build_number,
                duration=time.monotonic() - start_wall,
                console_text=last_console,
                runner_abort_reason="budget",
            )
        except Exception as exc:  # noqa: BLE001
            # PR1b: unhandled exception in the poll loop. The previous version
            # silently returned status=ERROR with no Log.error, no
            # runner_abort_reason, and no captured detail -- causing
            # _run_single_job to route through _handle_failure on a build that
            # was probably still running in Jenkins, producing "Unknown error"
            # in the GChat summary.
            #
            # Three fixes here:
            #   1. Log the exception LOUDLY with class + message + traceback.
            #   2. Mark runner_abort_reason='runner_exception' so the
            #      orchestrator routes through _handle_runner_abort (clear
            #      messaging) instead of _handle_failure (lossy console scrape).
            #   3. Best-effort: ask Jenkins whether the build is STILL running.
            #      If yes, log that we're abandoning a live build so the
            #      operator knows what happened. NEVER call stop_build here --
            #      Jenkins may still complete cleanly.
            self._capture("poll", exc)
            # NOTE: project's utils.logger.Log.error(msg) takes ONLY msg --
            # no exc_info kwarg. Format the traceback inline instead.
            tb_str = "".join(
                traceback.format_exception(type(exc), exc, exc.__traceback__)
            )
            Log.error(
                f"[{self.correlation_id}] {self.job_path} #{build_number} "
                f"unhandled exception in poll loop -> abandoning "
                f"(build may still be running in Jenkins): "
                f"{type(exc).__name__}: {exc}\n{tb_str}"
            )
            still_running_note = self._best_effort_is_still_running(build_number)
            self._record_phase(
                "RUNNER_ERROR",
                note=f"{type(exc).__name__}: {exc} | {still_running_note}",
            )
            return self._make_outcome(
                status="ERROR",
                build_number=build_number,
                duration=time.monotonic() - start_wall,
                console_text=last_console,
                runner_abort_reason="runner_exception",
            )

    # --- internals ------------------------------------------------------------
    def _invoke_job(self, params_dict: dict):
        """Direct jenkinsapi invoke so we get the QueueItem back."""
        server = self.orbit_api.server
        try:
            job = server[self.job_path]
        except Exception as exc:
            # Try one reinit + retry — matches OrbitApi._initialize_server pattern
            Log.warn(
                f"[{self.correlation_id}] reinit-server after access error on "
                f"{self.job_path}: {exc}"
            )
            self.orbit_api._initialize_server()  # noqa: SLF001 - intentional
            server = self.orbit_api.server
            try:
                job = server[self.job_path]
            except Exception as exc2:
                raise JenkinsApiError(f"cannot access job {self.job_path}: {exc2}") from exc2

        queue_item = job.invoke(build_params=params_dict)
        return job, queue_item

    def _wait_for_build_to_start(self, queue_item):
        """Bounded wait for the queue item to become a running Build."""
        deadline = time.monotonic() + self.queue_wait_seconds
        while time.monotonic() < deadline:
            if self.cancel_event.is_set():
                raise RunnerError("cancelled by orchestrator")
            try:
                build = queue_item.block_until_building(delay=5)
                if build is not None:
                    return build
            except Exception as exc:
                Log.warn(
                    f"[{self.correlation_id}] block_until_building raised "
                    f"({type(exc).__name__}: {exc}); retrying"
                )
                time.sleep(5)
        return None

    @staticmethod
    def _safe_get_build_number(queue_item) -> Optional[int]:
        try:
            return queue_item.get_build_number()
        except Exception:  # noqa: BLE001
            return None

    @staticmethod
    def _safe_build_url(build) -> str:
        for attr in ("baseurl", "url", "_baseurl"):
            try:
                v = getattr(build, attr, None)
                if v:
                    return str(v)
            except Exception:  # noqa: BLE001
                continue
        return "<unknown>"

    def _fetch_console_safely(self, build_number: Optional[int]) -> str:
        if build_number is None:
            return ""
        try:
            return self.orbit_api.get_jenkins_job_console(self.job_path, build_number) or ""
        except Exception as exc:  # noqa: BLE001
            Log.debug(
                f"[{self.correlation_id}] console fetch failed "
                f"({type(exc).__name__}: {exc}); will retry next poll"
            )
            return ""

    def _poll_terminal_status(self, build, build_number: Optional[int]) -> Optional[str]:
        """Return the build's terminal status, or None if still running / unknown.

        Jenkins semantics this respects (the previous _is_running + _final_status
        split got these wrong, fabricating FAILURE on a still-running build under
        transient jenkinsapi errors):

          * `Build.get_status()` returns `None` while the build is running, and
            the terminal result string ("SUCCESS" / "FAILURE" / "ABORTED" /
            "UNSTABLE" / ...) once the build is done. `None` is NOT a failure.
          * If our handle is stale, refresh it from the server before re-asking.
          * If both the cached and the freshly-fetched handle raise, we DO NOT
            know whether the build is running -- the correct answer is `None`
            (keep polling), not a fabricated terminal verdict.

        Returns the terminal status string only when we have positive evidence
        of completion from Jenkins. Otherwise returns None so the caller keeps
        polling.
        """
        # 1. Try the cached handle first. Force a refresh via .poll() so we
        #    re-read the build's `result` field instead of stale cached data.
        try:
            try:
                build.poll()
            except Exception:  # noqa: BLE001
                pass  # poll() failure is fine; get_status() will re-fetch
            status = build.get_status()
            if status:
                # PR1c diagnostic: log loudly when we declare terminal so we
                # can correlate against Jenkins-side truth.
                Log.info(
                    f"[{self.correlation_id}] {self.job_path} #{build_number} "
                    f"_poll_terminal_status: CACHED handle returned "
                    f"status={status!r} url={self._safe_build_url(build)}"
                )
                return str(status)
            # status is None -> still running, keep polling
            return None
        except Exception as cached_exc:  # noqa: BLE001
            Log.debug(
                f"[{self.correlation_id}] cached build handle get_status raised "
                f"({type(cached_exc).__name__}: {cached_exc}); refreshing"
            )

        # 2. Cached handle failed. Re-fetch the build from the server.
        try:
            fresh = self.orbit_api.server[self.job_path].get_build(build_number)
            try:
                fresh.poll()
            except Exception:  # noqa: BLE001
                pass
            status = fresh.get_status()
            if status:
                Log.info(
                    f"[{self.correlation_id}] {self.job_path} #{build_number} "
                    f"_poll_terminal_status: FRESH handle returned "
                    f"status={status!r} url={self._safe_build_url(fresh)}"
                )
                return str(status)
            return None  # still running per fresh handle
        except Exception as fresh_exc:  # noqa: BLE001
            # We DON'T know if the build is running. Keep polling rather than
            # fabricating a terminal verdict.
            Log.warn(
                f"[{self.correlation_id}] {self.job_path} #{build_number} "
                f"status check failed on BOTH cached and fresh handle "
                f"({type(fresh_exc).__name__}: {fresh_exc}); will retry next poll"
            )
            return None

    def _best_effort_is_still_running(self, build_number: Optional[int]) -> str:
        """Diagnostic-only: tell the operator whether Jenkins still thinks
        the build is running, so they know whether the runner is abandoning
        a live build. Always returns a string (never raises).
        """
        if build_number is None:
            return "jenkins-side state: unknown (no build number)"
        try:
            fresh = self.orbit_api.server[self.job_path].get_build(build_number)
            try:
                fresh.poll()
            except Exception:  # noqa: BLE001
                pass
            status = fresh.get_status()
            if status is None:
                return "jenkins-side state: STILL RUNNING (build not aborted by runner)"
            return f"jenkins-side state: terminal={status}"
        except Exception as exc:  # noqa: BLE001
            return f"jenkins-side state check failed: {type(exc).__name__}: {exc}"

    def _abort_build(self, build_number: Optional[int]) -> None:
        if build_number is None:
            return
        try:
            self.orbit_api.stop_build(self.job_path, build_number)
        except Exception as exc:  # noqa: BLE001
            Log.error(
                f"[{self.correlation_id}] stop_build failed for "
                f"{self.job_path} #{build_number}: {type(exc).__name__}: {exc}"
            )

    # --- recordkeeping --------------------------------------------------------
    def _record_phase(self, phase: str, note: str = "") -> None:
        self._phase_transitions.append(
            PhaseTransition(phase=phase, at_utc=_utc_now_iso(), note=note)
        )

    def _capture(self, where: str, exc: BaseException) -> None:
        self._captured_errors.append(
            CapturedError(
                captured_at=where,
                exception_class=f"{exc.__class__.__module__}.{exc.__class__.__name__}",
                exception_message=str(exc),
                traceback="".join(
                    traceback.format_exception(type(exc), exc, exc.__traceback__)
                ),
                correlation_id=self.correlation_id,
            )
        )

    def _make_outcome(
        self,
        status: str,
        build_number: Optional[int] = None,
        duration: float = 0.0,
        console_text: str = "",
        runner_abort_reason: Optional[str] = None,
        last_console_lines: Optional[list] = None,
    ) -> ExecutionOutcome:
        # PR1g: stop the child watcher (if one was spawned) BEFORE harvesting
        # so the watcher thread has flushed its in-progress decisions.
        # Idempotent: subsequent _make_outcome calls (shouldn't happen) are
        # no-ops on the watcher side.
        self._stop_child_watcher_if_any()
        aborted_children, classified_child_failures = self._harvest_child_watcher()
        # PR1l: also harvest the list of passed children for the GChat
        # collapsible PASSED section.
        passed_children = []
        if self._child_watcher is not None:
            passed_children = list(getattr(self._child_watcher, "passed_children", []) or [])
        # Roll watcher-side captured errors into the outcome alongside ours
        watcher_errors = []
        children_summary = {}
        if self._child_watcher is not None:
            watcher_errors = list(getattr(self._child_watcher, "captured_errors", []) or [])
            # PR1k: parent rollup for "Children: 45/56 passed" line.
            passed = int(getattr(self._child_watcher, "success_count", 0) or 0)
            failed = int(getattr(self._child_watcher, "failure_count", 0) or 0)
            aborted = int(getattr(self._child_watcher, "aborted_count", 0) or 0)
            total_tracked = len(getattr(self._child_watcher, "_children", {}) or {})
            resolved = passed + failed + aborted
            in_flight = max(0, total_tracked - resolved)
            children_summary = {
                "passed": passed,
                "failed": failed,
                "runner_aborted": aborted,
                "in_flight": in_flight,
                "total": total_tracked,
            }
        # PR1k: smart extraction for TOP-LEVEL aborts (parents + normal
        # jobs that the runner itself stopped). Same extractor the
        # child watcher uses, so the GChat card is uniform.
        # PR1p: extractor now returns 3-tuple (pattern_id, short, detail_lines).
        smart_line, pattern_id = "", ""
        detail_lines: list = []
        if runner_abort_reason and console_text:
            try:
                from .abort_extractor import extract_abort_cause_safe
                pattern_id, smart_line, detail_lines = extract_abort_cause_safe(console_text)
            except Exception:  # noqa: BLE001 - defensive
                pattern_id, smart_line = "extractor_exception", ""
                detail_lines = []
        return ExecutionOutcome(
            status=status,
            build_number=build_number,
            duration_seconds=duration,
            console_text=console_text,
            runner_abort_reason=runner_abort_reason,
            phase_transitions=list(self._phase_transitions),
            captured_errors=list(self._captured_errors) + watcher_errors,
            aborted_children=aborted_children,
            classified_child_failures=classified_child_failures,
            passed_children=passed_children,
            last_console_lines=list(last_console_lines or []),
            smart_error_line=smart_line,
            abort_pattern_id=pattern_id,
            detail_lines=list(detail_lines or []),
            children_summary=children_summary,
        )

    # --- PR1g: ChildWatcher lifecycle helpers --------------------------------

    def _maybe_spawn_child_watcher(self, console: str, build_number: Optional[int]) -> None:
        """Spawn the child watcher on first evidence of fan-out.

        Idempotent: subsequent calls are no-ops once the watcher exists.
        No-op if child watching is disabled, or if we haven't yet observed
        evidence of fan-out (saves the cost of a watcher thread on normal /
        non-parent jobs).

        PR1g (post-review fixes):
          * H6: trigger on BOTH 'Scheduling project:' AND 'Starting building:'
            so a truncated console that elides the Scheduling line still
            spawns the watcher.
          * H1: refuse to spawn without an orbit_api_factory (would share
            the parent's requests.Session with a background thread -- the
            exact bug that produced 5/12 fabricated terminals on build #4).
        """
        if self._child_watcher is not None:
            return
        if not self._enable_child_watcher:
            return
        if not console:
            return
        if ("Scheduling project:" not in console
                and "Starting building:" not in console):
            return
        if self._orbit_api_factory is None:
            Log.warn(
                f"[{self.correlation_id}] {self.job_path} would spawn ChildWatcher "
                f"but no orbit_api_factory was passed -- refusing to share "
                f"orbit_api with a background thread. Child failures will not be "
                f"classified for this parent."
            )
            return
        # Create a dedicated OrbitApi for the watcher (own requests.Session).
        try:
            watcher_orbit_api = self._orbit_api_factory()
        except Exception as exc:  # noqa: BLE001
            self._capture("watcher_orbit_api_factory", exc)
            Log.warn(
                f"[{self.correlation_id}] orbit_api_factory raised: "
                f"{type(exc).__name__}: {exc}. ChildWatcher not spawned."
            )
            return
        # Lazy import to avoid the circular dependency between job_executor.py
        # and child_watcher.py.
        try:
            from .child_watcher import ChildWatcher
            self._child_watcher = ChildWatcher(
                orbit_api=watcher_orbit_api,
                parent_correlation_id=self.correlation_id,
                parent_job_path=self.job_path,
                parent_console_provider=self._get_last_console_for_watcher,
                env_url_base=self._env_url_base,
            )
            self._child_watcher.start()
            Log.info(
                f"[{self.correlation_id}] {self.job_path} #{build_number} "
                f"spawned ChildWatcher (fan-out detected; own OrbitApi)"
            )
        except Exception as exc:  # noqa: BLE001
            self._capture("spawn_child_watcher", exc)
            Log.warn(
                f"[{self.correlation_id}] failed to spawn ChildWatcher: "
                f"{type(exc).__name__}: {exc}"
            )
            self._child_watcher = None

    def _stop_child_watcher_if_any(self) -> None:
        """Signal + join the watcher thread. Idempotent.

        PR1g post-review (H2): 5s join timeout (was 15s). Limits worker-side
        shutdown stall to 5s × number-of-parents. The watcher thread is
        daemon=True so any thread we abandon dies on process exit.
        """
        if self._child_watcher is None:
            return
        try:
            self._child_watcher.stop(join_timeout=5.0)
        except Exception as exc:  # noqa: BLE001
            Log.warn(
                f"[{self.correlation_id}] stop_child_watcher raised "
                f"{type(exc).__name__}: {exc}"
            )

    def _harvest_child_watcher(self):
        """Read out child watcher results AFTER it has stopped.

        Always safe; returns ([], []) if no watcher was spawned.
        """
        if self._child_watcher is None:
            return [], []
        return (
            list(getattr(self._child_watcher, "aborted_children", []) or []),
            list(getattr(self._child_watcher, "classified_child_failures", []) or []),
        )

    def _get_last_console_for_watcher(self) -> str:
        """Callable passed to ChildWatcher so it can pull the latest console
        snapshot without re-fetching from Jenkins (we already poll)."""
        return self._last_console_for_watcher or ""
