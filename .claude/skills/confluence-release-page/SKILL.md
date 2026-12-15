---
name: confluence-release-page
description: Read an Orbit release-related Confluence page (dev-side `Orbit X.Y.Z Release Notes` in PDS, or QA-side `Orbit Release X.Y.Z - Testing Document` in PDSI) and return its structured contents as JSON — version, dates, component-version table, linked Jira keys, test-tracker rows. Read-only; uses the Atlassian MCP. Use when another skill (especially `validate-release`) needs to discover what tickets/components/tests belong to a release.
---

# confluence-release-page

Read-only Confluence parser for Orbit release pages. The two page families it handles:

| Family | Space | Title pattern | Example id |
|---|---|---|---|
| Dev release notes | `PDS` | `Orbit X.Y.Z Release Notes` (plus `Orbit X.Y.Z HF Release Notes`) | `842203206` for 4.18.0 |
| QA testing document | `PDSI` | `Orbit Release X.Y.Z - Testing Document` (plus `HF` variant) | `884113409` for 4.18.0 |

Parent listing pages (for enumeration):
- PDS: `Orbit 4.x.x Release Notes` (id `658849226`)
- PDSI: parent of the testing-document family (id to be confirmed via `getConfluencePageDescendants`)

## Setup

Loads env vars from `.claude/settings.local.json`:
- `ATLASSIAN_SITE` = `enterprisetools.atlassian.net`
- Atlassian MCP must be authenticated (`/mcp atlassian`) before invocation.
- Confluence `cloudId` is auto-discovered via `mcp__atlassian__getAccessibleAtlassianResources` and cached for the session.

## Inputs

One of:
- `-Url <full-confluence-url>` — paste any of the page URLs above.
- `-Version <X.Y.Z> -PageType {dev|qa|qa-hf|dev-hf}` — looked up by title in the right space.
- `-PageId <numeric>` — direct numeric id.

## Procedure

1. **Verify MCP auth** with `mcp__atlassian__atlassianUserInfo`. If it errors, surface `Atlassian MCP not authenticated. Run /mcp and re-authorize atlassian, then retry.` and stop. Do NOT proceed.
2. **Resolve page id**:
   - From `-Url`: extract the numeric id between `/pages/` and the next `/`.
   - From `-Version + -PageType`: call `mcp__atlassian__searchConfluenceUsingCql` with `cql: 'space = {space} AND title = "{exact title}"'`. Title patterns:
     - `dev` → `Orbit X.Y.Z Release Notes` in `PDS`
     - `dev-hf` → `Orbit X.Y.Z HF Release Notes` in `PDS`
     - `qa` → `Orbit Release X.Y.Z - Testing Document` in `PDSI`
     - `qa-hf` → `Orbit Release HF X.Y.Z - Testing Document` in `PDSI`
   - If multiple hits, prefer exact title match; if zero, return `{error: "page not found"}`.
3. **Fetch the page** via `mcp__atlassian__getConfluencePage` with `contentFormat: "html"`. **Always use html, never markdown** — markdown mangles the component-version table macros and Jira smartlinks.
4. **Parse** by invoking `scripts/parse-page.ps1` with the page body. The parser handles both page families and emits a single JSON shape (see below). If the parser doesn't recognize the page structure (e.g. someone created a non-standard release page), fall back to returning the raw HTML with a `parsed: false` flag and a `reason`.
5. **Output** the JSON to stdout (and optionally to `-OutFile`).

## Output JSON shape

```json
{
  "page_id": "842203206",
  "page_title": "Orbit 4.18.0 Release Notes",
  "page_type": "dev",
  "version": "4.18.0",
  "is_hotfix": false,
  "parent_page_id": "658849226",
  "url": "https://enterprisetools.atlassian.net/wiki/spaces/PDS/pages/842203206",

  "dev_only": {
    "release_to_qa_date": "2026-04-02",
    "release_date": "2026-04-22",
    "components": [
      { "name": "Radar", "version": "4.38.0", "jira_jql": "fixVersion IN ('4.38.0 (Radar)')", "jira_keys": ["PDSBUIL-3551", "..."] },
      { "name": "Jenkins Template", "version": "4.18.0", "jira_jql": "...", "jira_keys": [...] }
    ],
    "umbrella_jira_keys": ["..."],
    "highlights": ["bullet 1", "bullet 2"]
  },

  "qa_only": {
    "linked_dev_page_url": "https://enterprisetools.atlassian.net/wiki/spaces/PDS/pages/842203206",
    "tests_release_specific": [
      { "row_index": 0, "name": "AWS Signing Server Load Test", "description": "...", "validate_by": "Deepanshu Aggarwal", "current_status": "Passed", "comments": "..." }
    ],
    "tests_generic": [
      { "row_index": 0, "name": "Jenkins Validation", "description": "...", "validate_by": "Deepanshu Aggarwal", "current_status": "Passed", "comments": "..." }
    ],
    "deployment_notes_chronological": [
      { "date": "2026-04-01", "note": "Daragh deployed Orbit 4.18 to the QA environment." }
    ]
  }
}
```

Exactly one of `dev_only` / `qa_only` is populated based on `page_type`.

## Procedure for typical callers

**`validate-release` orchestrator** calls this twice per run:
1. `confluence-release-page -Version 4.19.0 -PageType dev` → enumerates components + Jira keys.
2. `confluence-release-page -Version 4.19.0 -PageType qa` → enumerates baseline tests.

## Guardrails

- **Read-only**. Never call `createConfluencePage` / `updateConfluencePage` from this skill. Writes belong to `release-writeback`.
- MCP auth check is mandatory — never skip; never try to fall back to anonymous HTTP.
- If the page title doesn't match `Orbit (Release )?(HF )?X\.Y\.Z` patterns, return `parsed: false` rather than guessing.
- Output JSON only — no narration in stdout. (Narrate via stderr if `-Verbose` is passed.)
