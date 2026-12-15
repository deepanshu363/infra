---
name: run-validation
description: Run a validation test (single test, file, or suite) from the validation repo, parse results, and surface failures with file:line context. Use when the user asks to run/execute/validate a test, or after jira-to-validation has identified the right case.
---

# run-validation

Local execution wrapper around the validation suite.

## Inputs

- A test selector: filename, test name, tag, or "all".
- Optional `--remote` to trigger a Jenkins validation job instead (uses `jenkins-job`).

## Procedure

1. **Locate validation repo.** Read top-level `CLAUDE.md` "Repo map" — find the entry tagged as the validation repo. Default: `repos/orbit-validation/`.
2. **Find the runner.** Look in this order:
   - `pyproject.toml` → `pytest`
   - `package.json` → check `scripts.test` or `scripts.validate`
   - `Makefile` → `make test` / `make validate`
   - `Jenkinsfile` → fall back to remote trigger
3. **Run.** Use the matching command with the selector. Cap stdout at 500 lines; if longer, save to `.claude/state/last-run.log` and surface only failures.
4. **Parse failures.**
   - pytest: collect `FAILED` lines, then `AssertionError` blocks.
   - mocha/jest: collect `✗` / `failing` blocks.
5. **Report.** Pass count, fail count, per-failure: test name + first assertion + file:line. If 0 failures, one-line green report.

## Guardrails

- Never run with destructive flags (`--lf` is fine; anything that wipes state requires user OK).
- If selector matches >50 tests, confirm with user before running.
- `--remote` always confirms before triggering.
