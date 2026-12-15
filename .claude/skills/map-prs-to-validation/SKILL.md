---
name: map-prs-to-validation
description: Given a list of changed files (from PR diffs) for an Orbit release, propose which validation jobs on QA Jenkins should be triggered. Hybrid two-pass — hardcoded path-pattern rules in `rules.json` plus LLM-based proposals for unmatched files. Read-only; no Jenkins triggers from this skill. Use after `pr-context` has produced changed-file lists and before `validate-release` triggers jobs.
---

# map-prs-to-validation

Turns "what changed" into "what to test."

Two-pass strategy:
1. **Rule-based** (`rules.json` in this skill dir) — fast, deterministic. Maps file-path patterns to validation job URLs on QA Jenkins.
2. **LLM-proposed** — for files no rule matched, the orchestrator asks itself "which jobs cover this?" and proposes additions with a confidence score. Always lower-confidence than rule matches; always requires inclusion in the Gate-1 human approval.

## Inputs

JSON (via stdin or `-InputFile`):
```json
{
  "release_version": "4.19.0",
  "baseline_tests": [
    { "name": "Jenkins Validation", "job_url": "https://jenkins-qa.../job/ProTeTo/job/Generic/job/JenkinsValidation/" },
    { "name": "Radar Validation", "job_url": "..." }
  ],
  "prs": [
    {
      "ticket": "PDSBUIL-3551",
      "pr_url": "https://github.trellix.com/trellix-utilities/radar-backend/pull/142",
      "changed_files": [
        "RadarBackend/Controllers/BuildController.cs",
        "RadarBackend/Services/impl/BuildService.cs",
        "RadarTests/Controllers/BuildControllerTest.cs"
      ]
    }
  ]
}
```

Where:
- `baseline_tests` is the list from the QA-side testing doc's "Generic Validation" section (`confluence-release-page` produces this).
- `prs` is the list from per-ticket PR analysis (`jira-to-validation` + `pr-context` produce this).

## Procedure

1. Load `rules.json` from this skill's directory.
2. **Pass 1 — rules**: for each PR, for each changed file, match against `rules[*].pattern` (regex). On match, add the rule's `jobs` to the candidate set, tagged `source: "rule"` and `confidence: <rule's confidence>`.
3. **Pass 2 — LLM**: collect files that matched NO rule. If empty, skip. Otherwise, the orchestrator prompts itself (or invokes a sub-Agent) with:
   > "These files changed in release X.Y.Z and don't match any pattern rule: [...]. Given the Orbit job catalog (use `jenkins-job -Action jobs -Url https://jenkins-qa.../product/proteto/job/ProTeTo`), which leaf jobs are most likely to exercise these files? Return JSON: `[{job_url, why, confidence: 0..100}]`. Don't propose jobs that already covered other files in the rule pass. Confidence above 60 only — skip if unsure."
4. **Merge + dedupe**: union of `baseline_tests` ∪ rule-matched jobs ∪ LLM-proposed jobs. Each entry carries `source ∈ {"qa-doc", "rule", "llm"}` and provenance (which PR/file triggered the inclusion).
5. **Output**:
```json
{
  "release_version": "4.19.0",
  "plan": [
    { "job_url": "...", "name": "Jenkins Validation", "source": "qa-doc", "confidence": 100, "why": "Generic baseline" },
    { "job_url": "...", "name": "Radar API Smoke", "source": "rule", "confidence": 90, "why": "matched pattern RadarBackend/Controllers/Build*; PR PDSBUIL-3551" },
    { "job_url": "...", "name": "BOM Lifecycle", "source": "llm", "confidence": 70, "why": "BomService.cs changed; this job exercises the BOM endpoints end-to-end" }
  ],
  "unmatched_files": [
    { "file": "weird/path.go", "pr": "PDSBUIL-9999", "reason": "no rule matched and LLM did not propose with sufficient confidence" }
  ]
}
```

## rules.json format

```json
{
  "version": 1,
  "rules": [
    {
      "id": "radar-build-api",
      "pattern": "^repos/radar-backend/RadarBackend/(Controllers|Services|Repositories)/Build",
      "jobs": [
        { "job_url": "https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic/job/RadarValidation/", "name": "Radar Validation" }
      ],
      "confidence": 90,
      "why": "Build controller/service changes — exercise Radar API end-to-end"
    }
  ]
}
```

To extend: add a new entry to `rules` and commit. No code change needed.

## Procedure for typical callers

**`validate-release` orchestrator** calls this once per release, after PRs have been enumerated and before Gate 1. The output's `plan` array drives the human-confirmation prompt at Gate 1.

## Guardrails

- **Read-only**. This skill never triggers Jenkins; it only proposes.
- LLM proposals are clearly tagged `source: "llm"` so the human reviewer can scrutinize them more strictly at Gate 1.
- Confidence floor on LLM proposals: 60. Anything lower is dropped (logged to `unmatched_files`).
- If `rules.json` is malformed, fail loudly with the parse error — don't silently skip the rules pass.
