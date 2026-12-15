#!/usr/bin/env python
"""
Probe Radar's Test tab with the exact payload trigger_master_builds.py sends.

Steps:
  1. Authenticate  (POST Membership/Authenticate -> Bearer token)
  2. Look up the target build record (GET Build/BuildRecord) so you can
     confirm it's the ProTeTo build you meant
  3. Show the build's existing Test records (GET Test/TestResults)
  4. Build the payload with the runner's own builder (radar_test_report.py)
  5. POST Test/TestRecord          (skipped with --dry-run)
  6. Re-read Test/TestResults and print the new record with the pass/fail
     counts the way radar-client computes them

QA only by default. PROD needs --env prod AND --yes-prod (each time).

Auth -- either:
  * a ready-made Radar token: $env:RADAR_TOKEN="..."  (or --token ...);
    step 1 is skipped. Get one from the Radar UI (browser dev tools ->
    any /v1/api/ request -> "Authorization: Bearer <token>") or from
    POST Membership/Authenticate.
  * username/password: $env:RADAR_USER / $env:RADAR_PASS (prompted if unset)

Usage (from anywhere):
  $env:RADAR_TOKEN="eyJ..."
  python scratch/radar_test_tab_probe.py --brid 123456 --dry-run

  $env:RADAR_USER="..."; $env:RADAR_PASS="..."
  python scratch/radar_test_tab_probe.py --brid 123456 --dry-run
  python scratch/radar_test_tab_probe.py --brid 123456
  python scratch/radar_test_tab_probe.py --brid 123456 --via-radarapi   # real RadarApi class
"""
import argparse
import getpass
import json
import os
import sys

import requests

HERE = os.path.dirname(os.path.abspath(__file__))
PROTETO = os.path.normpath(os.path.join(HERE, '..', 'repos', 'pdsValidation', 'ProTeTo'))
sys.path.insert(0, PROTETO)

from test.app.orbit.runner.models import JobResult  # noqa: E402
from test.app.orbit.runner.radar_test_report import (  # noqa: E402
    build_consolidated_payload, build_per_job_payload,
)

BASE = {
    'qa': 'https://radar-qa.orbit.corp.entsec.com:8080/v1/api/',
    'prod': 'https://radar.orbit.corp.entsec.com:8080/v1/api/',
}


def sample_jobs():
    """One pass, one red build, one Orbit-side abort -- covers every mapping."""
    return [
        JobResult(url='ProTeTo/GeneralTesting/Artifactory_Test', description='',
                  status='SUCCESS', product='proteto', duration=120),
        JobResult(url='ProTeTo/AllSigningJob/KickOffSignings', description='',
                  status='FAILURE', product='proteto', duration=900,
                  smart_error_line="signing(): server returned HTTP 500 for job 'mac_osx_bin_sign'",
                  error_message='console tail...\nStage Sign failed'),
        JobResult(url='ProTeTo/GeneralTesting/DockerImageUpload', description='',
                  status='FAILURE', product='proteto', duration=600,
                  error_message='[Pipeline] sh\n+ docker push art/img:1\n'
                                'denied: requested access to the resource is denied'),
        JobResult(url='signing-tests-dev/AllSigningQA/KickOffSignings', description='',
                  status='STUCK_PROVISIONING', product='signing-tests-dev',
                  runner_abort_reason='stall',
                  error_message=("User node never connected within 25min PROVISIONING cap (no "
                                 "'Orbit Build Record ID:' or non-pypeline 'Running on' marker in "
                                 "console). Runner called build.stop().\n\nWaiting for next available "
                                 "executor on 'mlos3_latest'")),
    ]


def client_counts(suite):
    """Mirror radar-client helpers.ts getTestSuiteCounts()."""
    c = {'Passed': 0, 'Failed': 0, 'Skipped': 0}
    for case in suite.get('TestCaseResults') or []:
        r = str(case.get('Result', '')).strip().lower()
        if r.startswith('fail'):
            c['Failed'] += 1
        elif r.startswith('pass'):
            c['Passed'] += 1
        elif r.startswith('skip'):
            c['Skipped'] += 1
    total = suite.get('TotalNumberOfTests', 0)
    c['Pending'] = total - c['Passed'] - c['Failed'] - c['Skipped']
    c['Total'] = total
    return c


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--brid', type=int, required=True, help='Target build record id')
    ap.add_argument('--release', default='0.0.99', help='Release label (default 0.0.99 = obviously fake)')
    ap.add_argument('--env', choices=['qa', 'prod'], default='qa')
    ap.add_argument('--yes-prod', action='store_true', help='Required to write to PROD')
    ap.add_argument('--platform', default='linux')
    ap.add_argument('--arch', default='x64', choices=['x86', 'x64'])
    ap.add_argument('--mode', choices=['consolidated', 'per-job'], default='consolidated',
                    help='per-job = single-case record, as the fallback path posts')
    ap.add_argument('--dry-run', action='store_true', help='Auth + lookups + print payload, no POST')
    ap.add_argument('--via-radarapi', action='store_true',
                    help='POST through the real lib.radar.api.services.RadarApi class')
    ap.add_argument('--insecure', action='store_true', help='Skip TLS verification')
    ap.add_argument('--token', default='',
                    help='Radar bearer token (else $RADAR_TOKEN; else user/password login). '
                         'Prefer the env var -- a CLI arg lands in shell history.')
    args = ap.parse_args()

    if args.env == 'prod' and not args.dry_run and not args.yes_prod:
        sys.exit('Refusing to write to PROD Radar without --yes-prod.')

    base = BASE[args.env]
    verify = not args.insecure
    if args.insecure:
        requests.packages.urllib3.disable_warnings()

    # 1. auth -- token if given, else username/password
    token = (args.token or os.environ.get('RADAR_TOKEN', '')).strip()
    if token.lower().startswith('bearer '):
        token = token[7:].strip()
    user = pwd = None
    if token:
        print(f"\n[1] Using supplied token ({len(token)} chars) -- skipping Membership/Authenticate")
    else:
        user = os.environ.get('RADAR_USER') or input('Radar user: ')
        pwd = os.environ.get('RADAR_PASS') or getpass.getpass('Radar password: ')
        print(f"\n[1] POST {base}Membership/Authenticate")
        r = requests.post(base + 'Membership/Authenticate', json={'username': user, 'password': pwd},
                          verify=verify, timeout=30)
        print(f"    -> HTTP {r.status_code}")
        if r.status_code != 200:
            sys.exit(f"    auth failed: {r.text[:300]}")
        token = r.json()['Token']
    headers = {'Authorization': 'Bearer ' + token, 'Content-Type': 'application/json'}

    # 2. build record
    print(f"\n[2] GET Build/BuildRecord?buildRecordId={args.brid}")
    r = requests.get(base + 'Build/BuildRecord', params={'buildRecordId': args.brid},
                     headers=headers, verify=verify, timeout=30)
    print(f"    -> HTTP {r.status_code}")
    if r.status_code == 401:
        sys.exit("    401 Unauthorized -- token expired/invalid; grab a fresh one.")
    if r.status_code != 200:
        sys.exit(f"    build record not found / not readable: {r.text[:300]}")
    br = r.json()
    for k in ('BuildRecordID', 'ProductID', 'ComponentName', 'ComponentVersion',
              'BuildNumber', 'BuildMilestone', 'Branch'):
        print(f"    {k:16} {br.get(k)}")

    # 3. existing tests
    def get_tests():
        resp = requests.get(base + 'Test/TestResults', params={'buildRecordId': args.brid},
                            headers=headers, verify=verify, timeout=30)
        return resp.status_code, (resp.json() if resp.status_code == 200 else resp.text)

    code, before = get_tests()
    print(f"\n[3] GET Test/TestResults -> HTTP {code}, {len(before) if isinstance(before, list) else '?'} existing record(s)")
    before_ids = {t.get('TestRecordId') for t in before} if isinstance(before, list) else set()

    # 4. payload
    jobs = sample_jobs()
    if args.mode == 'consolidated':
        payload = build_consolidated_payload(jobs, args.brid, args.release, args.platform,
                                             args.arch, url='https://example.invalid/probe')
    else:
        jobs[0].build_record_id = args.brid
        payload = build_per_job_payload(jobs[0], args.release, args.platform, args.arch)
    print(f"\n[4] Payload ({args.mode}):")
    print(json.dumps(payload, indent=2))

    if args.dry_run:
        print("\n--dry-run: not posting.")
        return

    # 5. post
    print("\n[5] POST Test/TestRecord" + (" (via RadarApi)" if args.via_radarapi else ""))
    if args.via_radarapi:
        from lib.radar.api.services import RadarApi
        if user and pwd:
            api = RadarApi(user, pwd, environment='Staging' if args.env == 'qa' else 'Production')
        else:
            # RadarApi.__init__ always logs in with user/password; with a bare
            # token, build the instance by hand (probe-only shortcut).
            from utils.http_connection import HttpConnection
            api = RadarApi.__new__(RadarApi)
            api._RadarApi__endpoint = base
            api._RadarApi__username = api._RadarApi__password = None
            api._RadarApi__token = token
            api._RadarApi__http_connection = HttpConnection(endpoint=base)
        resp = api.post_test_record(payload)
        print(f"    -> {resp}")
        ok = isinstance(resp, dict) and resp.get('status_code') == 200
    else:
        r = requests.post(base + 'Test/TestRecord', json=payload, headers=headers,
                          verify=verify, timeout=60)
        print(f"    -> HTTP {r.status_code} {r.text[:500]}")
        ok = r.status_code == 200
    if not ok:
        sys.exit("    POST failed -- see response above (400 'Invalid test platform' => try --platform Linux/windows).")

    # 6. verify
    code, after = get_tests()
    new = [t for t in after if t.get('TestRecordId') not in before_ids] if isinstance(after, list) else []
    print(f"\n[6] GET Test/TestResults -> HTTP {code}, {len(new)} new record(s)")
    for t in new:
        print(f"    TestRecordId={t.get('TestRecordId')} TestType='{t.get('TestType')}' "
              f"Result={t.get('Result')} Platform={t.get('Platform')} Arch={t.get('Architecture')}")
        for s in t.get('TestSuites') or []:
            print(f"      suite '{s.get('TestSuiteName')}': {client_counts(s)}")
            for c in s.get('TestCaseResults') or []:
                print(f"        - {c.get('Result'):7} {c.get('Name')}")
    print("\nNow open this build in Radar QA -> Test tab and look for "
          f"'Orbit Release {args.release}'.")


if __name__ == '__main__':
    main()
