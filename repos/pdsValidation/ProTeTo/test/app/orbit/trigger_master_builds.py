import argparse
import concurrent.futures
import re
import traceback
from typing import List, Dict, Union
import os
from time import time
from datetime import timedelta, datetime
import threading
from queue import Queue
from pytz import timezone

# Jenkins related imports
from jenkinsapi.jenkins import Jenkins
from jenkinsapi.build import Build
from jenkinsapi.queue import QueueItem

# Custom library imports
from lib.radar.api.services import RadarApi
from lib.orbit.api.services import OrbitApi
from test.app.radar.api.input_config.docker_endpoint_test_config import jenkins_server_url, job_name
# Credentials come from --orbit-user/--orbit-password and --radar-user/--radar-password
# CLI args (wired via Jenkins withCredentials in the pipeline). The legacy
# .pyc-only credential modules (RadarCred at test.app.radar.config.get_radar_cred
# and OrbitPortalCred at test.app.orbit.config.orbit_portal_cred) were compiled
# with Python 3.8 and don't load under Python 3.9; they were also base64-obfuscated
# hardcoded creds -- not real secret management. Removed both imports; the
# argparse defaults + validation below now REQUIRE the CLI args instead.
from test.app.orbit.config.trigger_master_build_config import job_configs, PDSVAL_GCHAT_WEB_HOOK, env

# Utility imports
from utils.test_result import TestResults
from utils.logger import Log
from utils.filter_logs import filter_logs, extract_build_record_id
from utils.proteto_exception import ProtetoException
from utils.google_chat import GoogleChat

# Runner overhaul (PR1: exp-test/runner-timeout-and-stallguard)
from test.app.orbit.runner.job_executor import (
    DEFAULT_STALL_THRESHOLD_SECONDS,
    DEFAULT_TIMEOUT_SECONDS,
    JobExecutor,
)
from test.app.orbit.runner.models import JobResult
from test.app.orbit.runner.classifier import FailureClassifier
from test.app.orbit.runner.renderer import SummaryRenderer
from test.app.orbit.runner.radar_test_report import report_to_radar

# Outer-wait budget. PR1n: raised to 5400s (90min) so it never collides
# with the per-job 60min OVERALL cap. Build #16 (full QA, 12 top-level
# jobs, 3 parents fanning out ~110 children) showed delta=5 at the old
# 3600s outer-wait -- the long-tail signing parents legitimately need
# more than 60min. Per-job OVERALL caps still fire at their own 60min
# threshold, so a single job can't run away; the outer wait is now a
# defensive backstop that should rarely fire.
OUTER_WAIT_TIMEOUT_SECONDS = 5400

class EnhancedJenkinsJobRunner:
    """Main class for running Jenkins jobs and handling their results"""
    
    def __init__(self, args):
        """Initialize the Jenkins job runner with command line arguments"""
        self.args = args
        webhook_url = args.webhook or PDSVAL_GCHAT_WEB_HOOK[args.env]
        if not webhook_url:
            raise ValueError("No webhook URL provided. Please provide a webhook URL either as an argument or in the configuration file.")
        
        self.gchat = GoogleChat(webhook_url)
        self.test_result_obj = TestResults("General Orbit Testing Summary")
        # PR1b: resolve creds ONCE here (cred fetch may be expensive/rate-limited)
        # so per-thread OrbitApi construction is just an HTTP-session spin-up.
        # Credentials MUST come from --orbit-user/--orbit-password (wired via
        # Jenkins withCredentials in the pipeline). The legacy fallback to
        # OrbitPortalCred.get_cred() was removed along with its orphan .pyc.
        if not (self.args.orbit_user and self.args.orbit_password):
            raise ValueError(
                "--orbit-user and --orbit-password are required. "
                "Wire them via Jenkins withCredentials in the pipeline "
                "(the OrbitPortalCred .pyc fallback is gone)."
            )
        self._orbit_creds = (self.args.orbit_user, self.args.orbit_password)
        # Kept for backwards-compatibility with any in-tree callers that read
        # this dict; PR1b's _run_single_job no longer uses it directly --
        # each worker grabs its OWN OrbitApi via _get_thread_local_orbit_api
        # so the shared requests.Session in jenkinsapi isn't mutated
        # concurrently from 10 worker threads.
        self.jenkins_instances = {}
        for product in args.products:
            self.jenkins_instances[product] = self._setup_jenkins(product)
        self.radar_portal = self._setup_radar_portal()
        self.job_results: List[JobResult] = []
        self.job_results_queue = Queue()
        self.job_results_lock = threading.Lock()
        self.start_time = time()
        # PR1: outer-wait budget signal. When the orchestrator's wall-clock
        # ceiling expires, this event flips and every in-flight JobExecutor
        # bails with status ABORTED_RUNNER_BUDGET.
        self.global_cancel_event = threading.Event()
        # PR1: keep a global registry of in-flight job futures so we can
        # account for ones still pending when outer wait times out.
        # Key: (product, job_key). Value: concurrent.futures.Future.
        self._inflight_jobs: Dict[tuple, concurrent.futures.Future] = {}
        self._inflight_jobs_lock = threading.Lock()
        self._pending_job_configs: Dict[tuple, Dict] = {}
        # PR1b: thread-local OrbitApi cache. Each worker thread builds its
        # own client lazily (1 per (thread, product)) so jenkinsapi's
        # requests.Session is single-consumer per HTTP connection. This
        # eliminates the "5 of 12 jobs fabricated terminal" class of bug
        # caused by concurrent mutation of the shared session.
        self._tls = threading.local()

    def _setup_jenkins(self, product):
        """Setup Jenkins instance for a specific product"""
        username, password = self._orbit_creds
        return OrbitApi(url=env[f"{self.args.env}"],
                       username=username,
                       password=password,
                       productname=product)

    def _get_thread_local_orbit_api(self, product):
        """Return a per-thread OrbitApi for `product`, creating on first use.

        Each worker thread gets ITS OWN jenkinsapi.Jenkins instance (and
        therefore its own requests.Session) so concurrent polls from sibling
        workers don't corrupt shared HTTP state.
        """
        cache = getattr(self._tls, 'orbit_apis', None)
        if cache is None:
            cache = {}
            self._tls.orbit_apis = cache
        if product not in cache:
            cache[product] = self._setup_jenkins(product)
        return cache[product]

    def _setup_radar_portal(self):
        """Setup Radar portal connection.

        Credentials MUST come from --radar-user/--radar-password (wired via
        Jenkins withCredentials in the pipeline). The legacy fallback to
        RadarCred.get_cred() was removed along with its orphan .pyc.
        """
        radar_env = "Production" if self.args.env == "prod" else "Staging"
        # Preferred: a ready-made bearer token (Jenkins `orbit_radar_cred`,
        # same as radar-uploader) -- no Membership/Authenticate round-trip.
        radar_token = (getattr(self.args, 'radar_token', '') or '').strip()
        if radar_token:
            return RadarApi(None, None, environment=radar_env, token=radar_token)
        if not (self.args.radar_user and self.args.radar_password):
            raise ValueError(
                "--radar-token, or --radar-user and --radar-password, are required. "
                "Wire them via Jenkins withCredentials in the pipeline "
                "(the RadarCred .pyc fallback is gone)."
            )
        username, password = self.args.radar_user, self.args.radar_password
        return RadarApi(username, password, environment=radar_env)

    def run_jenkins_jobs(self):
        """Run all Jenkins jobs concurrently.

        PR1 change: when the outer ceiling expires, signal global_cancel_event
        so every in-flight JobExecutor bails with ABORTED_RUNNER_BUDGET. The
        inner pool's `with` block then completes promptly instead of pinning
        the master job until Jenkins-side stage timeout.
        """
        outer_start = time()
        with concurrent.futures.ThreadPoolExecutor(
            max_workers=max(1, len(self.args.products))
        ) as product_executor:
            product_futures = [
                product_executor.submit(self._run_product_jobs, product)
                for product in self.args.products
            ]
            done, not_done = concurrent.futures.wait(
                product_futures, timeout=OUTER_WAIT_TIMEOUT_SECONDS
            )
            if not_done:
                elapsed = time() - outer_start
                Log.warn(
                    f"Outer wait expired after {elapsed:.0f}s with "
                    f"{len(not_done)} product future(s) still running; "
                    f"signaling global cancel so per-job executors bail"
                )
                self.global_cancel_event.set()
                # Best-effort: account for any per-job futures still pending.
                self._record_pending_as_runner_budget_aborted()
                # Outer `with` will now wait on the (cancel-aware) inner
                # workers; they should return within poll_interval seconds.

        # Collect results from queue
        while not self.job_results_queue.empty():
            self.job_results.append(self.job_results_queue.get())

        expected = len(self._pending_job_configs)
        Log.info(
            f"Collected {len(self.job_results)} job results "
            f"(expected {expected}, delta {expected - len(self.job_results)})"
        )

    def _record_pending_as_runner_budget_aborted(self):
        """Add ABORTED_RUNNER_BUDGET entries for any per-job futures still in flight."""
        with self._inflight_jobs_lock:
            for (product, job_key), fut in list(self._inflight_jobs.items()):
                if fut.done():
                    continue
                cfg = self._pending_job_configs.get((product, job_key), {})
                job_url = cfg.get('url', job_key)
                description = cfg.get('description', '')
                Log.warn(
                    f"Marking {product}/{job_key} as ABORTED_RUNNER_BUDGET "
                    f"(outer wait expired)"
                )
                self.job_results_queue.put(JobResult(
                    url=job_url,
                    description=description,
                    status='ABORTED_RUNNER_BUDGET',
                    product=product,
                    error_message=(
                        "Outer runner wait of "
                        f"{OUTER_WAIT_TIMEOUT_SECONDS}s expired before this job "
                        "completed; runner-side cancel was signalled."
                    ),
                    runner_abort_reason='budget',
                ))

    def _run_product_jobs(self, product):
        """Run all jobs for a specific product"""
        job_configs_to_run = self._get_job_configs(product)
        Log.info(f"Starting {len(job_configs_to_run)} jobs for product {product}")

        with concurrent.futures.ThreadPoolExecutor(max_workers=10) as job_executor:
            job_futures = []
            for job_key, job_config in job_configs_to_run.items():
                fut = job_executor.submit(
                    self._run_single_job, product, job_key, job_config
                )
                with self._inflight_jobs_lock:
                    self._inflight_jobs[(product, job_key)] = fut
                    self._pending_job_configs[(product, job_key)] = job_config
                job_futures.append(fut)
            concurrent.futures.wait(job_futures)

    def _get_job_configs(self, product):
        """Get job configurations for a specific product"""
        env_product_job_configs = job_configs[self.args.env].get(product, {})

        if self.args.joblist and self.args.default == 'true':
            return {
                **env_product_job_configs,
                **{job: env_product_job_configs.get(job, {"url": f"{product}/{job}", "description": ""}) 
                   for job in self.args.joblist}
            }
        elif self.args.joblist and self.args.default == 'false':
            return {
                job: env_product_job_configs.get(job, {"url": f"{product}/{job}", "description": ""}) 
                for job in self.args.joblist
            }
        else:
            return env_product_job_configs

    def _run_single_job(self, product, job_key, job_config):
        """Run a single Jenkins job and handle its result.

        PR1i: uses JobExecutor for controlled trigger + uniform 25min
        PROVISIONING cap + uniform 60min OVERALL cap. Per-job overrides
        in job_config are still accepted as escape hatches (rarely used
        in PR1i; defaults apply uniformly):

            'timeout_minutes'           (default 60 -- OVERALL cap)
            'stall_threshold_minutes'   (default 25 -- PROVISIONING cap)
        """
        Log.info(f"Starting job: {job_config['url']} for product {product}")

        timeout_seconds, stall_seconds = self._resolve_job_timeouts(job_config)
        # PR1b: use a per-thread OrbitApi (NOT the shared instance from
        # __init__). Eliminates the concurrent-requests.Session-mutation bug
        # that caused 5 of 12 jobs in build #4 to be falsely declared terminal.
        worker_orbit_api = self._get_thread_local_orbit_api(product)
        executor = JobExecutor(
            orbit_api=worker_orbit_api,
            job_path=job_config['url'],
            timeout_seconds=timeout_seconds,
            stall_threshold_seconds=stall_seconds,
            cancel_event=self.global_cancel_event,
            # PR1g: enable per-child watcher (spawns lazily on first
            # 'Scheduling project:' OR 'Starting building:' line so normal
            # jobs pay nothing). The factory hands the watcher its OWN
            # OrbitApi so its background thread doesn't share a
            # requests.Session with this worker thread.
            enable_child_watcher=True,
            env_url_base=env[self.args.env],
            orbit_api_factory=lambda p=product: self._setup_jenkins(p),
        )

        try:
            outcome = executor.run(params_dict={})
        except Exception as e:
            # JobExecutor.run() promises not to raise; this is defensive.
            Log.error(
                f"Unexpected error running job {job_config['url']} for product "
                f"{product}: {type(e).__name__}: {e}"
            )
            self.job_results_queue.put(JobResult(
                url=job_config['url'],
                description=job_config['description'],
                status='ERROR',
                error_message=f"{type(e).__name__}: {e}",
                product=product,
                correlation_id=executor.correlation_id,
                timeout_seconds=timeout_seconds,
                stall_threshold_seconds=stall_seconds,
            ))
            return

        job_result = JobResult(
            url=job_config['url'],
            description=job_config['description'],
            status=outcome.status,
            product=product,
            build_number=outcome.build_number,
            duration=outcome.duration_seconds,
            correlation_id=executor.correlation_id,
            timeout_seconds=timeout_seconds,
            stall_threshold_seconds=stall_seconds,
            phase_transitions=outcome.phase_transitions,
            captured_errors=outcome.captured_errors,
            runner_abort_reason=outcome.runner_abort_reason,
            # PR1g: propagate child watcher results onto the parent's JobResult
            aborted_children=list(getattr(outcome, 'aborted_children', []) or []),
            classified_child_failures=list(
                getattr(outcome, 'classified_child_failures', []) or []
            ),
            # PR1l: pass-through the list of children that succeeded so
            # the renderer can list them individually in the collapsible
            # PASSED section.
            passed_children=list(getattr(outcome, 'passed_children', []) or []),
            # PR1i: propagate top-level console tail (populated only when the
            # runner aborted this build itself).
            last_console_lines=list(
                getattr(outcome, 'last_console_lines', []) or []
            ),
            # PR1k: flat-list card UX fields. smart_error_line +
            # abort_pattern_id are filled by the extractor for any
            # runner-aborted top-level job. children_summary carries
            # the {passed/failed/aborted/total/in_flight} rollup for
            # parent jobs that spawned a ChildWatcher.
            smart_error_line=str(getattr(outcome, 'smart_error_line', '') or ''),
            abort_pattern_id=str(getattr(outcome, 'abort_pattern_id', '') or ''),
            # PR1p: pass-through detail_lines for the [See more logs] inline expand.
            detail_lines=list(getattr(outcome, 'detail_lines', []) or []),
            children_summary=dict(getattr(outcome, 'children_summary', {}) or {}),
        )
        # PR1g: attach console snapshot so SummaryRenderer can classify
        # without an extra Jenkins API call (renderer reads _console_snapshot)
        try:
            setattr(job_result, '_console_snapshot', outcome.console_text or "")
        except Exception:  # noqa: BLE001 - dataclass field already covers it
            pass
        if outcome.build_number is not None:
            job_result.console_url = self._create_jenkins_job_url(
                job_config['url'], outcome.build_number
            )

        # PR1q: terminal-handler dispatch wrapped in try/except so a handler
        # exception (e.g. Radar ingestion-lag KeyError in _handle_success,
        # console-fetch failure in _handle_failure, abort_extractor raising on
        # malformed console text) NEVER drops the JobResult. Without this,
        # the future parks the exception, _run_product_jobs's
        # concurrent.futures.wait(...) returns normally without calling
        # future.result(), the put() + "Finished job:" log below never run,
        # and the MainThread queue drain under-counts (QA build #18: delta=5).
        try:
            if outcome.status == 'SUCCESS':
                self._handle_success(job_result, product)
            elif outcome.runner_abort_reason is not None:
                # Runner-issued abort (timeout / stall / budget) -- skip Jenkins-side
                # _handle_failure (its console fetch is redundant; we already have
                # one) and synthesize a clear error_message instead.
                self._handle_runner_abort(job_result, product, outcome)
            else:
                self._handle_failure(job_result, product)
        except Exception as handler_exc:  # noqa: BLE001
            Log.error(
                f"Terminal handler raised for {job_config['url']} ({product}): "
                f"{type(handler_exc).__name__}: {handler_exc}"
            )
            Log.error(traceback.format_exc())
            # Demote so a half-processed success is never shipped as green.
            job_result.status = 'HANDLER_ERROR'
            prev_msg = job_result.error_message or ''
            job_result.error_message = (
                f"{prev_msg}\nTerminal handler exception: "
                f"{type(handler_exc).__name__}: {handler_exc}"
            ).strip()
        finally:
            self.job_results_queue.put(job_result)
            try:
                dur = outcome.duration_seconds if outcome.duration_seconds is not None else 0.0
                Log.info(
                    f"Finished job: {job_config['url']} for product {product} "
                    f"- Status: {job_result.status} - Duration: {dur:.2f}s"
                )
            except Exception:  # noqa: BLE001 - log format must never kill the worker
                Log.info(f"Finished job: {job_config['url']} for product {product}")

    @staticmethod
    def _resolve_job_timeouts(job_config):
        """Resolve (timeout_seconds, stall_seconds) for a job, with defaults."""
        timeout_minutes = job_config.get('timeout_minutes')
        stall_minutes = job_config.get('stall_threshold_minutes')
        timeout_seconds = (
            float(timeout_minutes) * 60.0
            if timeout_minutes is not None
            else float(DEFAULT_TIMEOUT_SECONDS)
        )
        stall_seconds = (
            float(stall_minutes) * 60.0
            if stall_minutes is not None
            else float(DEFAULT_STALL_THRESHOLD_SECONDS)
        )
        # Stall threshold can never exceed total timeout.
        stall_seconds = min(stall_seconds, timeout_seconds)
        return timeout_seconds, stall_seconds

    def _handle_runner_abort(self, job_result, product, outcome):
        """Populate JobResult fields for a runner-issued abort.

        Reuses Radar build-record lookup when we have console + build number
        so the failed-step / component-version fields are still set when
        possible (a stall aborts pre-pipeline-common, so build-record likely
        does NOT exist -- handled defensively).
        """
        reason = outcome.runner_abort_reason
        # PR1i: 'overall_timeout' is the new canonical reason name; 'timeout'
        # kept as alias for back-compat.
        if reason in ('overall_timeout', 'timeout'):
            primary = (
                f"1 hour timeout passed; runner aborted the build "
                f"({(job_result.timeout_seconds or 0) / 60:.0f}min OVERALL cap). "
                "Runner called build.stop()."
            )
        elif reason == 'stall':
            primary = (
                f"User node never connected within "
                f"{(job_result.stall_threshold_seconds or 0) / 60:.0f}min "
                f"PROVISIONING cap (no 'Orbit Build Record ID:' or non-pypeline "
                f"'Running on' marker in console). Runner called build.stop()."
            )
        elif reason == 'budget':
            primary = (
                f"Outer runner wait of {OUTER_WAIT_TIMEOUT_SECONDS}s expired "
                "before this job completed."
            )
        elif reason == 'runner_exception':
            # Unhandled Python exception in the JobExecutor poll loop.
            # Surface the captured exception class+message so triager has
            # something actionable instead of "Unknown error".
            cap_summary = ""
            if outcome.captured_errors:
                e = outcome.captured_errors[0]
                cap_summary = (
                    f" Captured: {e.exception_class}: {e.exception_message}"
                )
            primary = (
                "Runner abandoned this job due to an unhandled exception in "
                "its poll loop. Build was NOT aborted by the runner -- "
                "Jenkins may still complete it." + cap_summary
            )
        elif reason == 'jenkins_unreachable':
            primary = (
                "Runner could not reach Jenkins for several consecutive polls "
                "and abandoned this job. Build was NOT aborted -- Jenkins "
                "may still complete it."
            )
        elif reason == 'stale_build_handle':
            primary = (
                "Runner detected a stale build handle (jenkinsapi returned a "
                "build that already had a terminal status -- almost certainly "
                "the PREVIOUS build of this job, not the one we queued). "
                "Refusing to commit a bogus verdict. The actual build we "
                "queued is likely still running in Jenkins."
            )
        else:
            primary = f"Runner-issued abort (reason={reason})."

        # Best-effort: if we have a console snapshot, run it through filter_logs
        # so triager still has the last meaningful errors visible.
        console = outcome.console_text or ""
        last_lines = ""
        if console:
            try:
                last_lines = "\n".join(filter_logs(console)[:5])
            except Exception:  # noqa: BLE001
                last_lines = ""
            # Also try to lift a BuildRecordID if we made it that far (stall
            # path usually has none; timeout path often does).
            try:
                brid = extract_build_record_id(console)
                if brid:
                    job_result.build_record_id = brid
                    info = self.radar_portal.get_build_record(brid)
                    job_result.failed_stage = self._get_failed_step(
                        info['response'].get('BuildSteps', [])
                    )
                    job_result.component_name = info['response'].get('ComponentName', '')
                    job_result.component_version = info['response'].get(
                        'ComponentVersion', ''
                    )
            except Exception as e:  # noqa: BLE001
                Log.debug(
                    f"[{job_result.correlation_id}] Radar lookup skipped during "
                    f"runner-abort handling: {type(e).__name__}: {e}"
                )

        job_result.error_message = (
            primary + ("\n\n" + last_lines if last_lines else "")
        )
        test_id = self.test_result_obj.add_test_case(
            f"Job {outcome.status} - {job_result.url} ({product})"
        )
        self.test_result_obj.update_test_case_status(test_id, status="Fail")

    def _handle_success(self, job_result, product):
        """Handle successful job execution with Artifactory performance analysis"""
        Log.info(f'Build successful for {job_result.url} in product {product}')
        # PR1b: thread-local OrbitApi (see _get_thread_local_orbit_api docstring)
        api = self._get_thread_local_orbit_api(product)
        # PR1b: prefer JobExecutor-resolved build number (precise, no race) over
        # post-hoc get_build_number(); fall back only if missing.
        if job_result.build_number is None:
            build_no = api.get_build_number(job_result.url)
            job_result.build_number = build_no[0] if build_no else None
        job_result.build_record_id = extract_build_record_id(
            api.get_jenkins_job_console(job_result.url, job_result.build_number)
        )

        if job_result.build_record_id:
            build_info = self.radar_portal.get_build_record(job_result.build_record_id)
            job_result.component_name = build_info['response']['ComponentName']
            job_result.component_version = build_info['response']['ComponentVersion']

        # Add performance comment for Artifactory test
        if "Artifactory_Test" in job_result.url:
            performance_comment = self._get_artifactory_performance(job_result.duration)
            job_result.description += f" ({performance_comment})"

        test_id = self.test_result_obj.add_test_case(f"Job Passed - {job_result.url} ({product})")
        self.test_result_obj.update_test_case_status(test_id, status="Pass")

    def _get_artifactory_performance(self, duration_seconds):
        """Analyze Artifactory performance based on duration"""
        duration_minutes = duration_seconds /60  # Convert seconds to minutes
        
        if duration_minutes <= 4:
            return "🟢 Above average performance"
        elif 4 < duration_minutes < 10:
            return "🟠 Average performance"
        else:
            return "🔴 Below average performance"

    def _get_child_failures(self, console_text, product):
        """Extract failed child jobs from the parent console log"""
        child_failures = []
        found_jobs = set()
        
        # Patterns for different trigger methods
        # 1. Custom Library: triggerBuild arguments provided: Product name: ..., Job name: ...
        trigger_args_pattern = r"triggerBuild arguments provided:.*?Job name:\s+([^,]*)"
        # 2. Trigger Failure: Failed to trigger build: ...
        trigger_fail_pattern = r"Failed to trigger build:\s+(.*)"
        # 3. Standard Jenkins: Scheduling project: ...
        scheduling_pattern = r"Scheduling project:\s+(.*)"
        # 4. Completed: Build ... completed: FAILURE
        completed_pattern = r"Build\s+(.*?)\s+#?\d+\s+completed:\s+(FAILURE|ABORTED|UNSTABLE)"
        # 5. Explicit Failure: Job '...' failed with error/message
        explicit_fail_pattern = r"Job\s+'?(.*?)'?(?:\s+failed\s+with\s+(?:error|message)|:\s+FAILURE)"

        lines = console_text.splitlines()
        last_attempted_job = None

        # Pass 1: Look for trigger-time failures (never started)
        for line in lines:
            # Check for orbit.triggerBuild
            arg_match = re.search(trigger_args_pattern, line)
            if arg_match:
                last_attempted_job = arg_match.group(1).strip()
                continue
            
            # Check for Scheduling project
            sched_match = re.search(scheduling_pattern, line)
            if sched_match:
                raw_path = sched_match.group(1).strip()
                last_attempted_job = re.sub(r"\s+[^\w\s/]\s+", "/", raw_path).strip()
                continue

            # Check for Trigger Failure
            fail_match = re.search(trigger_fail_pattern, line)
            if fail_match and last_attempted_job:
                job_name = last_attempted_job
                if job_name not in found_jobs:
                    child_failures.append({
                        "job_name": job_name,
                        "build_number": "N/A",
                        "error": f"Trigger Failed: {fail_match.group(1).strip()}",
                        "url": f"{env[self.args.env]}/product/{product}/job/{product}/job/{job_name}"
                    })
                    found_jobs.add(job_name)
                last_attempted_job = None

        # Pass 2: Look for jobs that started but failed later
        for match in re.finditer(completed_pattern, console_text):
            raw_path = match.group(1)
            status = match.group(2)
            job_name = re.sub(r"\s+[^\w\s/]\s+", "/", raw_path).strip()
            
            if job_name in found_jobs: continue
            found_jobs.add(job_name)

            Log.info(f"Detected child {status}: {job_name}. Resolving build...")
            try:
                build_no = self._get_thread_local_orbit_api(product).get_build_number(job_name)
                child_build_number = build_no[0]
                if not child_build_number:
                    num_match = re.search(re.escape(raw_path) + r"\s+#?(\d+)", console_text)
                    if num_match: child_build_number = int(num_match.group(1))
                
                if child_build_number:
                    self._add_child_failure(child_failures, product, job_name, job_name, child_build_number)
            except Exception as e:
                Log.error(f"Error resolving build for {job_name}: {str(e)}")

        # Pass 3: Explicit failure fallbacks
        for match in re.finditer(explicit_fail_pattern, console_text):
            job_name_raw = match.group(1).strip()
            job_name = re.sub(r"\s+[^\w\s/]\s+", "/", job_name_raw).strip()
            
            if any(job_name in f for f in found_jobs): continue
                
            Log.info(f"Detected child failure via Pass 3: {job_name}")
            try:
                build_no = self._get_thread_local_orbit_api(product).get_build_number(job_name)
                child_build_number = build_no[0]
                if child_build_number:
                    self._add_child_failure(child_failures, product, job_name, job_name, child_build_number)
                    found_jobs.add(job_name)
            except Exception: pass

        return child_failures

    def _add_child_failure(self, child_failures, product, job_name, full_path, build_number):
        """Helper to fetch child console and add to results"""
        try:
            api = self._get_thread_local_orbit_api(product)
            child_console = api.get_jenkins_job_console(job_name, build_number)
            child_error = "\n".join(filter_logs(child_console))
            
            child_failures.append({
                "job_name": job_name,
                "build_number": build_number,
                "error": self._format_error_message(child_error),
                "url": self._create_jenkins_job_url(full_path, build_number)
            })
        except Exception as e:
            Log.error(f"Failed to get console for child job {job_name}: {str(e)}")
            child_failures.append({
                "job_name": job_name,
                "build_number": build_number,
                "error": "Could not retrieve child job logs",
                "url": self._create_jenkins_job_url(full_path, build_number)
            })

    def _handle_failure(self, job_result, product):
        """Handle failed job execution"""
        Log.info(f'Build failed for {job_result.url} in product {product}')
        # PR1b: thread-local OrbitApi + prefer JobExecutor-resolved build number.
        api = self._get_thread_local_orbit_api(product)
        if job_result.build_number is None:
            build_no = api.get_build_number(job_result.url)
            job_result.build_number = build_no[0] if build_no else None
        console_text = api.get_jenkins_job_console(job_result.url, job_result.build_number)
        job_result.error_message = "\n".join(filter_logs(console_text))
        job_result.build_record_id = extract_build_record_id(console_text)

        # PR1k: populate the operator-facing one-liner used by the
        # flat-list GChat card. Only set if it's empty (the executor
        # may have already populated it for runner-aborted top-level
        # builds; we don't want to overwrite that).
        # PR1p: extractor now returns 3-tuple (id, short, detail_lines);
        # also populate detail_lines for the [See more logs] expand.
        if not getattr(job_result, 'smart_error_line', None):
            try:
                from runner.abort_extractor import extract_abort_cause_safe
                pid, smart, details = extract_abort_cause_safe(console_text)
                job_result.smart_error_line = smart
                job_result.abort_pattern_id = pid
                job_result.detail_lines = details
            except Exception as e:  # noqa: BLE001
                Log.debug(
                    f"smart extractor failed for {job_result.url}: "
                    f"{type(e).__name__}: {e}"
                )

        # Look for child failures if this is a parent job failure
        job_result.child_failures = self._get_child_failures(console_text, product)

        if job_result.build_record_id:
            build_info = self.radar_portal.get_build_record(job_result.build_record_id)
            job_result.failed_stage = self._get_failed_step(build_info['response']['BuildSteps'])
            job_result.component_name = build_info['response']['ComponentName']
            job_result.component_version = build_info['response']['ComponentVersion']

        test_id = self.test_result_obj.add_test_case(f"Job Failed - {job_result.url} ({product})")
        self.test_result_obj.update_test_case_status(test_id, status="Fail")

    def _get_failed_step(self, steps):
        """Get the name of the failed build step"""
        for step in steps:
            if step["StepResult"] == "FAILED":
                return step["StepName"]
        return "Not Known"

    def _format_duration(self, seconds):
        """Format duration in a readable way"""
        hours = int(seconds // 3600)
        minutes = int((seconds % 3600) // 60)
        seconds = int(seconds % 60)
        
        if hours > 0:
            return f"{hours}h {minutes}m {seconds}s"
        elif minutes > 0:
            return f"{minutes}m {seconds}s"
        else:
            return f"{seconds}s"

    def _format_error_message(self, error_message):
        """Format error message to be highly concise and high-signal"""
        if not error_message:
            return "Unknown error"
        
        lines = [line.strip() for line in error_message.split('\n') if line.strip()]
        
        # Priority tiers for errors
        critical_keywords = ['fatal:', 'exception:', 'runtimeerror:', 'runtime error:']
        high_signal_keywords = ['error:', 'aborted by', 'caused by:']
        standard_keywords = ['failed:', 'failed with', 'exit code']
        
        # Filter out generic/low-signal Jenkins boilerplate
        noise_filters = ['script returned exit code', 'finished: failure', 'one or more child jobs failed']
        
        # Clean timestamps and log prefixes from lines for cleaner output
        cleaned_lines = []
        for line in lines:
            # Remove timestamps like [06:39:29.149]
            clean = re.sub(r"^\[\d{2}:\d{2}:.*?\]\s*", "", line)
            # Remove log categories like INFO [node()]
            clean = re.sub(r"^(?:INFO|ERROR|WARN|DEBUG)\s+\[.*?\]\s*", "", clean)
            cleaned_lines.append(clean.strip())

        # Try to find the best error by priority
        for tier in [critical_keywords, high_signal_keywords, standard_keywords]:
            # Look from bottom up within each tier to get the most recent relevant error
            for line in reversed(cleaned_lines):
                if any(k in line.lower() for k in tier):
                    # Ensure we aren't picking up a noise line if we have better options
                    if not any(noise in line.lower() for noise in noise_filters) or tier == standard_keywords:
                        return line
        
        # Fallback to the last line that isn't noise
        for line in reversed(cleaned_lines):
            if not any(noise in line.lower() for noise in noise_filters):
                return line
                
        return cleaned_lines[-1] if cleaned_lines else "Unknown error"

    def _create_jenkins_job_url(self, job_name, build_no):
        """Create the Jenkins job URL"""
        job_name = job_name.replace("/", "/job/")
        prefix = job_name.split('/')[0].lower()
        return f"{env[self.args.env]}/product/{prefix}/job/{job_name}/{build_no}/console"

    def _create_summary_card(self, successful_jobs, failed_jobs):
        sections = []
        
        # Get current time in IST
        ist = timezone('Asia/Kolkata')
        current_time = datetime.now(ist).strftime("%d-%b-%Y %I:%M:%S %p IST")
        title = f"Job Summary - {self.args.env.upper()} - {current_time}"

        # Calculate statistics
        total_jobs = len(successful_jobs) + len(failed_jobs)
        success_percentage = (len(successful_jobs) / total_jobs * 100) if total_jobs > 0 else 0
        failure_percentage = (len(failed_jobs) / total_jobs * 100) if total_jobs > 0 else 0

        # Create compact summary statistics section
        stats_text = (
            f"📊 Total: {total_jobs} | "
            f"❌ Failed: {len(failed_jobs)} ({failure_percentage:.1f}%) | "
            f"✅ Passed: {len(successful_jobs)} ({success_percentage:.1f}%)"
        )
        sections.append(self.gchat.create_section([
            self.gchat.create_text_paragraph(stats_text)
        ]))

        # Create failed jobs section first
        if failed_jobs:
            failure_text = "🔴 FAILED JOBS\n\n"
            for job in failed_jobs:
                failure_text += f"• {self.gchat.create_clickable_text(job.url, self._create_jenkins_job_url(job.url, job.build_number), color='#EA4335')}\n"
                failure_text += f"  Description: {job.description}\n"
                failure_text += f"  Stage: {job.failed_stage}\n"
                failure_text += f"  Error: {self._format_error_message(job.error_message)}\n"
                
                if job.child_failures:
                    failure_text += "  ↳ Child Job Failures:\n"
                    for child in job.child_failures:
                        failure_text += f"    - {self.gchat.create_clickable_text(child['job_name'], child['url'], color='#EA4335')} #{child['build_number']}\n"
                        failure_text += f"      Reason: {child['error']}\n"
                failure_text += "\n"
            
            sections.append(self.gchat.create_section([
                self.gchat.create_text_paragraph(failure_text)
            ]))

        # Create successful jobs section with Artifactory tests at the top
        if successful_jobs:
            # Separate Artifactory tests but maintain single section for all passed jobs
            artifactory_jobs = [job for job in successful_jobs if "Artifactory_Test" in job.url]
            other_jobs = [job for job in successful_jobs if job not in artifactory_jobs]

            success_text = "🟢 PASSED JOBS\n\n"
            
            # Add Artifactory jobs first if they exist
            for job in artifactory_jobs:
                success_text += f"• {self.gchat.create_clickable_text(job.description, self._create_jenkins_job_url(job.url, job.build_number))}\n"

            # Add all other jobs without a separate header
            for job in other_jobs:
                success_text += f"• {self.gchat.create_clickable_text(job.description, self._create_jenkins_job_url(job.url, job.build_number))}\n"
            
            sections.append(self.gchat.create_section([
                self.gchat.create_text_paragraph(success_text)
            ]))

        # Add execution time
        total_time = time() - self.start_time
        formatted_duration = self._format_duration(total_time)
        total_time_text = f"⏱️ Duration: {formatted_duration}"
        sections.append(self.gchat.create_section([
            self.gchat.create_text_paragraph(total_time_text)
        ]))

        return self.gchat.create_card(title, sections)

    def post_summary(self):
        """Post the summary to Google Chat.

        PR1g: uses the new SummaryRenderer with classifier + grouped
        per-child failure rendering. The legacy _create_summary_card
        (one-line-per-failure + lossy filter_logs) is kept on the class for
        rollback / debugging but not called by default.
        """
        Log.info(
            f"Posting summary for {len(self.job_results)} jobs "
            f"across {len(self.args.products)} products"
        )
        try:
            run_duration = time() - self.start_time
            renderer = SummaryRenderer(
                gchat=self.gchat,
                env_name=self.args.env,
                classifier=FailureClassifier(),
            )
            # PR1l: renderer.render() now returns a FULL Cards V2 payload
            # (dict with cardsV2 + fallbackText + text) so the new send
            # method posts it as-is without V1 wrapping.
            summary_payload = renderer.render(self.job_results, run_duration)
            self.gchat.send_cards_v2_payload(summary_payload)

            Log.info("Summary card posted successfully")
            self.test_result_obj.save_test_results(publish=True, webhook=self.args.webhook)

        except Exception as e:
            Log.error(f"Failed to post summary: {str(e)}")
            raise ProtetoException(f"Failed to post summary: {str(e)}")

def main():
    """Main entry point of the script"""
    parser = argparse.ArgumentParser(description="Jenkins Job Runner")
    parser.add_argument('--default', type=str, default='false',
                      help='Whether to use default job configurations')
    parser.add_argument('--products', nargs='+', required=True,
                      help='List of products to test')
    parser.add_argument('--joblist', nargs='*', default=[],
                      help='List of specific jobs to run')
    parser.add_argument('--webhook', type=str, default='',
                      help='Google Chat webhook URL')
    parser.add_argument('--env', type=str, default="qa",
                      help='Environment (qa/prod)')
    parser.add_argument('--orbit-user', type=str, default='',
                      help='Orbit Jenkins username (REQUIRED; wire via Jenkins withCredentials)')
    parser.add_argument('--orbit-password', type=str, default='',
                      help='Orbit Jenkins password (REQUIRED; wire via Jenkins withCredentials)')
    parser.add_argument('--radar-user', type=str, default='',
                      help='Radar API username (REQUIRED; wire via Jenkins withCredentials)')
    parser.add_argument('--radar-password', type=str, default='',
                      help='Radar API password (REQUIRED; wire via Jenkins withCredentials)')
    parser.add_argument('--radar-token', type=str, default='',
                      help='Radar bearer token (Jenkins orbit_radar_cred password, as used by '
                           'radar-uploader). Takes precedence over --radar-user/--radar-password.')
    parser.add_argument('--release-version', type=str, default='',
                      help='Orbit release version under validation (e.g. 4.25.0). '
                           "When set, the run's results are posted to Radar's Test tab "
                           'as "Orbit Release <version>". Empty: no Radar reporting.')
    parser.add_argument('--radar-build-record-id', type=int, default=0,
                      help='Build record id of the master (wrapper) job itself '
                           '(Jenkins env.BUILD_RECORD_ID). When set, ONE consolidated '
                           'test record (suite per product, case per job) is posted on '
                           'it. When 0, falls back to one record per child job on its '
                           'own build record. Must live in the same Radar as --env.')
    parser.add_argument('--radar-platform', type=str, default='linux',
                      help="Test record Platform; must exist in Radar's OS-platform "
                           'taxonomy. Default: linux.')
    parser.add_argument('--radar-architecture', type=str, default='x64',
                      choices=['x86', 'x64'],
                      help='Test record Architecture (Radar accepts x86/x64). Default: x64.')
    parser.add_argument('--radar-url', type=str, default='',
                      help='URL stored on the consolidated test record (e.g. the master '
                           "job's BUILD_URL). Default: $BUILD_URL if set.")

    args = parser.parse_args()
    
    try:
        # Validate environment
        if args.env not in ["qa", "prod"]:
            raise ValueError(f"Invalid environment: {args.env}. Must be either 'qa' or 'prod'")

        # Validate products
        available_products = set(job_configs[args.env].keys())
        invalid_products = set(args.products) - available_products
        if invalid_products:
            raise ValueError(f"Invalid products: {', '.join(invalid_products)}. "
                           f"Available products: {', '.join(available_products)}")

        # Log start of execution
        Log.info("Starting Jenkins job execution")
        Log.info(f"Environment: {args.env}")
        Log.info(f"Products: {', '.join(args.products)}")
        if args.joblist:
            Log.info(f"Job list: {', '.join(args.joblist)}")
        
        # Initialize and run jobs
        runner = EnhancedJenkinsJobRunner(args)
        
        Log.info("Starting job execution")
        runner.run_jenkins_jobs()
        Log.info("Job execution completed")

        # Radar Test-tab reporting -- BEFORE the GChat summary so a summary
        # failure can't lose the Radar results. No-op without
        # --release-version; never raises.
        if args.release_version.strip():
            report_to_radar(
                runner.radar_portal,
                runner.job_results,
                release_version=args.release_version.strip(),
                platform=args.radar_platform,
                architecture=args.radar_architecture,
                master_build_record_id=args.radar_build_record_id or None,
                url=args.radar_url or os.environ.get('BUILD_URL', ''),
                logger=Log,
            )
        
        Log.info("Posting summary to Google Chat")
        runner.post_summary()
        Log.info("Summary posted successfully")
        
        # Check for any failed jobs and exit accordingly
        failed_jobs = [job for job in runner.job_results if job.status != 'SUCCESS']
        if failed_jobs:
            Log.info(f"{len(failed_jobs)} jobs failed")
            exit(1)
        else:
            Log.info("All jobs completed successfully")
            exit(0)
            
    except ValueError as ve:
        Log.error(f"Validation error: {str(ve)}")
        exit(1)
    except ProtetoException as pe:
        Log.error(f"Proteto error: {str(pe)}")
        exit(1)
    except Exception as e:
        Log.error(f"Unexpected error: {str(e)}")
        exit(1)
    finally:
        Log.info("Script execution completed")

if __name__ == "__main__":
    main()
