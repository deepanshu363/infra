"""
Runner package for trigger_master_builds.

Houses building blocks introduced by the runner-overhaul plan
(exp-test/runner-timeout-and-stallguard branch).

PR1 scope:
- exceptions.py     : structured exception hierarchy
- models.py         : dataclasses for richer job-result capture
- job_executor.py   : controlled trigger w/ per-job timeout + console-based stall guard
"""
