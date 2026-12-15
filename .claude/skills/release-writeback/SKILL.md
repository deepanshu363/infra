---
name: release-writeback
description: Post Jira comments on PDSBUIL tickets and update the QA-side Confluence testing document with validation findings for an Orbit release. Always shows a diff preview before writing. Default mode is dry-run; explicit `-Apply` required to actually write. Use after `validate-release` Phase 4 (results collected) and only after the user has confirmed the report at Gate 2.
---

# release-writeback

The only skill in the release-validation pipeline that mutates Jira or Confluence. Heavy guardrails apply.

## Inputs

- `-Version <X.Y.Z>` — release version. Used for sanity-checking the target Confluence page title.
- `-StateDir <path>` — defaults to `.claude/state/releases/<version>/`. Must contain `discovery.json`, `plan.json`, `results.json`.
- `-Mode {dry-run | preview | apply}` — default `dry-run`.
  - `dry-run` — emit markdown showing what would be written. No MCP write calls.
  - `preview` — same as dry-run, but additionally fetches the current Confluence page HTML and shows a unified diff against the proposed update. No writes.
  - `apply` — write for real (after the orchestrator's Gate 2 already confirmed).

## What it writes

### A) Jira comments (per touched PDSBUIL ticket)
One single comment per ticket. Template (markdown via `mcp__atlassian__addCommentToJiraIssue` with `contentFormat: "markdown"`):

```
**Validation for Orbit X.Y.Z** — automated by `/validate-release`

- ✅ PASSED: <job-name> ([build #N](console-url))
- ❌ FAILED: <job-name> ([build #N](console-url)) — <one-line failure summary>
- ⏭️  SKIPPED: <job-name> — <reason>

Full plan: `.claude/state/releases/<version>/plan.json`
Findings: `.claude/state/releases/<version>/report.md`
```

If the ticket already has a comment from a prior run for the same version, **update** that comment via `commentId` rather than appending a duplicate.

### B) QA Confluence testing-doc update
Fetch the current `Orbit Release X.Y.Z - Testing Document` page (HTML format). For each row in the validation tables that matches a job in `results.json`:
- Replace ONLY the `Status` and `Comments` columns.
- Leave the `Test Name`, `Description`, and `Validate By` columns **unchanged**.
- Map `result` → status text: `Passed` (green), `Failed` (red), `Skipped` (yellow), `Running` (don't write — wait for next run).

After the table update, push the page back via `mcp__atlassian__updateConfluencePage` with `contentFormat: "html"`.

## Procedure

1. **Pre-flight**:
   - Verify MCP auth (`mcp__atlassian__atlassianUserInfo`). Fail loud if not authenticated.
   - Verify state dir contains the three required JSONs. If any missing, abort with a list of what's missing.
   - Verify `-Version` matches the version inside `discovery.json` (defense against pointing at the wrong release dir).
2. **Resolve target Confluence page** by calling `confluence-release-page -Version <X.Y.Z> -PageType qa` (or `qa-hf` if `discovery.json` says `is_hotfix: true`). Get its `page_id` + `page_title`.
3. **Sanity-check title regex**: the page title MUST match `^Orbit Release (HF )?<exact-version> - Testing Document$`. If not, abort. This prevents accidentally writing to a wrong-named page (e.g. a draft).
4. **Build the planned Jira comments + Confluence diff** without writing anything yet. Persist preview to `<state-dir>/writeback-preview.md`.
5. **If `-Mode dry-run` or `preview`**: print the preview path and stop.
6. **If `-Mode apply`**:
   - For each Jira comment: POST via MCP. Capture commentId for future updates. Log to `<state-dir>/writeback-applied.json`.
   - For Confluence page update:
     - Fetch the page CURRENT version (we may be racing with a human edit).
     - If the page's current version differs from what we read at step 2 → **abort the Confluence write** (don't clobber a concurrent edit) and re-emit as dry-run markdown for human paste.
     - Else: push the updated HTML.
   - Final summary: `{jira_comments_posted, confluence_page_updated, confluence_page_url}`.

## Safety guardrails (non-negotiable)

- **Default mode is `dry-run`.** Apply is opt-in.
- **Title-regex sanity check.** No write proceeds unless `^Orbit Release (HF )?<exact-version> - Testing Document$` matches.
- **No row deletion, ever.** Only Status/Comments cell content is updated.
- **No cross-version writes.** The state dir's version, the `-Version` argument, and the Confluence page title's version must all agree.
- **Concurrency**: if the Confluence page version number has changed between step 2 and step 6, abort and fall back to dry-run.
- **One Jira comment per ticket per version.** Update by `commentId`, never duplicate.
- **MCP auth required.** Anonymous fallback is not attempted.
- **Never writes to dev-side page.** This skill is QA-side only.

## Output

`stdout`: a JSON summary:
```json
{
  "mode": "apply",
  "version": "4.19.0",
  "jira_comments_posted": 12,
  "jira_comments_skipped": 1,
  "confluence_page_updated": true,
  "confluence_page_url": "https://...",
  "preview_path": ".claude/state/releases/4.19.0/writeback-preview.md",
  "applied_log_path": ".claude/state/releases/4.19.0/writeback-applied.json"
}
```

## Guardrails (for the orchestrator)

`validate-release` MUST call this skill in `preview` mode first (during Gate 2 setup), show the preview to the user, get confirmation, THEN call again with `apply`. Never go straight to apply.
