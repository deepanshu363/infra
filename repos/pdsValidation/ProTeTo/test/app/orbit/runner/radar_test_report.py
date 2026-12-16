"""
Radar "Test" tab reporting for a trigger_master_builds.py release run.

When --release-version is supplied, every job the runner executed is posted to
Radar's Test controller (POST Test/TestRecord -- the same target radar-uploader
writes to), stamped with the release, so the run's results show on a Radar
build's "Test" tab under the label "Orbit Release <version>".

Two modes, picked by whether the master job's own build record id is known:

  CONSOLIDATED (preferred) -- --radar-build-record-id <id>
      ONE test record on the master job's build record:
          TestType  = "Orbit Release 4.25.0"
          Suites    = one per product (proteto, signing-tests-dev, ...)
          TestCases = one per job: name = job path, result = Passed/Failed;
                      failed cases get "[STATUS] - <one-line reason>" appended
                      (Radar's Test API has no error field)
          Result    = Passed only if every job passed
      With the masterjob's BUILDVERSION set to the release, the build appears
      under that version in the ProTeTo product, and its Test tab lists every
      test executed for the release.

  PER-JOB (fallback) -- no master build record id
      One test record per job on that job's OWN build record (1 suite, 1
      case). Jobs whose build record id was never resolved are skipped.

Status mapping: SUCCESS -> Passed; anything else (FAILURE, UNSTABLE, ABORTED*,
STUCK_PROVISIONING, HANDLER_ERROR, ERROR) -> Failed. The runner validates
Orbit itself, so a stuck/aborted job is an Orbit failure, not "pending".

Never raises: reporting must not change the runner's verdict/exit code.
"""
import re
from collections import OrderedDict
from typing import Dict, Iterable, List, Optional

PASSED = 'Passed'
FAILED = 'Failed'

# Radar column limits (radar-backend Models/Local/Test/*.cs).
_MAX_TEST_TYPE = 100
_MAX_URL = 1000
_MAX_SUITE_NAME = 500
_MAX_CASE_NAME = 1000
# Error reason appended to a failed case's name; kept short so the
# suite-details table stays readable (full log = record URL / Logs tab).
_MAX_REASON = 300
_WHITESPACE = re.compile(r'\s+')


def test_type_for(release_version: str) -> str:
    return f"Orbit Release {release_version}"[:_MAX_TEST_TYPE]


def _case_result(job) -> str:
    return PASSED if (job.status or '').upper() == 'SUCCESS' else FAILED


def _error_reason(job) -> str:
    """One-line failure reason for a failed job ('' if none known).

    Radar's Test API has no error/log field (a case is just name + result),
    so the reason rides in the case name -- visible in the suite-details
    modal. Full logs stay reachable via the record URL / Radar Logs tab.

    Preference: smart_error_line (the GChat card's one-liner) -> for
    runner aborts, the first line of error_message (the synthesized
    explanation) -> otherwise the last non-empty error_message line
    (handler exceptions / filtered console tail end there).
    """
    text = (getattr(job, 'smart_error_line', '') or '').strip()
    if not text:
        lines = [ln.strip() for ln in (getattr(job, 'error_message', '') or '').splitlines()
                 if ln.strip()]
        if lines:
            text = lines[0] if getattr(job, 'runner_abort_reason', None) else lines[-1]
    text = _WHITESPACE.sub(' ', text).strip()
    if len(text) > _MAX_REASON:
        text = text[:_MAX_REASON - 3].rstrip() + '...'
    return text


def _case_name(job) -> str:
    """Job path, plus status and a short error reason when it didn't pass."""
    name = job.url
    if _case_result(job) == FAILED:
        if job.status:
            name = f"{name} [{job.status}]"
        reason = _error_reason(job)
        if reason:
            name = f"{name} - {reason}"
    return name[:_MAX_CASE_NAME]


def build_consolidated_payload(job_results: Iterable, build_record_id: int,
                               release_version: str, platform: str,
                               architecture: str, url: str = '') -> Dict:
    """One record, one suite per product, one case per job."""
    by_product = OrderedDict()
    for job in job_results:
        by_product.setdefault(job.product or 'unknown', []).append(job)

    suites = []
    all_passed = True
    for product, jobs in by_product.items():
        cases = [{"TestCaseName": _case_name(j), "TestCaseResult": _case_result(j)}
                 for j in jobs]
        all_passed = all_passed and all(c["TestCaseResult"] == PASSED for c in cases)
        suites.append({
            "TestSuiteName": product[:_MAX_SUITE_NAME],
            "TotalNumberOfTests": len(cases),
            "TestCases": cases,
        })

    payload = {
        "BuildRecordID": int(build_record_id),
        "TestType": test_type_for(release_version),
        "Platform": platform,
        "Architecture": architecture,
        "Suites": suites,
        "Result": PASSED if (suites and all_passed) else FAILED,
    }
    if url:
        payload["URL"] = url[:_MAX_URL]
    return payload


def build_per_job_payload(job, release_version: str, platform: str,
                          architecture: str) -> Optional[Dict]:
    """One record on the job's own build record; None if it has no BRID."""
    brid = getattr(job, 'build_record_id', None)
    if not brid:
        return None
    result = _case_result(job)
    payload = {
        "BuildRecordID": int(brid),
        "TestType": test_type_for(release_version),
        "Platform": platform,
        "Architecture": architecture,
        "Suites": [{
            "TestSuiteName": (job.product or 'unknown')[:_MAX_SUITE_NAME],
            "TotalNumberOfTests": 1,
            "TestCases": [{"TestCaseName": _case_name(job), "TestCaseResult": result}],
        }],
        "Result": result,
    }
    url = getattr(job, 'console_url', '') or ''
    if url:
        payload["URL"] = url[:_MAX_URL]
    return payload


def _record_id(resp) -> Optional[int]:
    """TestRecordId from a RadarApi response dict (case-insensitive key)."""
    if not (isinstance(resp, dict) and resp.get('status_code') == 200):
        return None
    body = resp.get('response')
    if isinstance(body, dict):
        for key, value in body.items():
            if key.lower() == 'testrecordid':
                return value
    return None


def report_to_radar(radar_api, job_results: Iterable, release_version: str,
                    platform: str = 'linux', architecture: str = 'x64',
                    master_build_record_id: Optional[int] = None,
                    url: str = '', logger=None) -> List[int]:
    """Post the run's results to Radar's Test tab. Returns created record ids."""
    def log(level, msg):
        if logger:
            getattr(logger, level)(f"[RadarTest] {msg}")

    created = []
    try:
        job_results = list(job_results)
        if not release_version:
            log('info', "No --release-version; skipping Radar Test reporting.")
            return created
        if not job_results:
            log('warn', "No job results to report.")
            return created
        # RadarApi stores the int 1 as its token when login failed; every call
        # would then die on 'Bearer ' + 1. Say so plainly instead.
        get_token = getattr(radar_api, 'get_token', None)
        if callable(get_token) and not isinstance(get_token(), str):
            log('warn', "Radar authentication failed (no valid token) -- skipping. "
                        "Pass --radar-token (Jenkins orbit_radar_cred) or fix "
                        "--radar-user/--radar-password.")
            return created

        if master_build_record_id:
            payloads = [build_consolidated_payload(
                job_results, master_build_record_id, release_version,
                platform, architecture, url)]
            log('info', f"Consolidated mode: {len(job_results)} job(s) -> "
                        f"build record {master_build_record_id}")
        else:
            payloads = []
            for job in job_results:
                p = build_per_job_payload(job, release_version, platform, architecture)
                if p is None:
                    log('warn', f"Skipping {job.url} ({job.product}): no build record id.")
                else:
                    payloads.append(p)
            log('info', f"Per-job mode: {len(payloads)}/{len(job_results)} job(s) "
                        f"have a build record id.")

        for p in payloads:
            label = f"BRID {p['BuildRecordID']} '{p['TestType']}'"
            try:
                resp = radar_api.post_test_record(p)
            except Exception as e:
                log('warn', f"POST Test/TestRecord raised for {label}: {e}")
                continue
            rid = _record_id(resp)
            if rid:
                created.append(rid)
                log('info', f"Created test record {rid} on {label} -> {p['Result']}")
            else:
                log('warn', f"POST Test/TestRecord failed for {label}: {resp}")
    except Exception as e:  # never fatal
        log('warn', f"Radar Test reporting aborted: {e}")
    return created
