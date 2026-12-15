---
name: jira-to-validation
description: From a Jira ticket key or URL, pull the ticket, find linked PRs, understand the code change in context of the Orbit codebase, locate or draft the matching validation case, and run it. Use whenever the user provides a Jira link/key and asks to validate, test, or "look at" it.
---

# jira-to-validation

End-to-end: Jira ticket → linked PR → validation run.

## Inputs

- A Jira key like `ORBIT-1234` or a full URL like `https://<site>.atlassian.net/browse/ORBIT-1234`.

## Procedure

1. **Normalize input.** Extract the issue key. If only a URL was given, extract the key from the path.
2. **Fetch the ticket.** Use the `atlassian` MCP (`getJiraIssue` / `searchJiraIssues`). Capture: summary, description, status, fixVersion, components, acceptance criteria, comments mentioning PRs.
3. **Find linked PRs.**
   - Check the "development" panel (the MCP exposes it as linked PRs).
   - Otherwise grep the description + comments for `https://<GHE_HOST>/.../pull/<N>`.
4. **Pull the PR(s).** For each PR, invoke the `pr-context` skill (REST-based — see `.claude/skills/pr-context/scripts/pr.ps1`). Get `view` for metadata + `files` for the churn-ranked file list.
5. **Identify the affected subsystem.** Cross-reference changed file paths against the repo map in `/CLAUDE.md`. State which Orbit subsystem(s) the change touches.
6. **Locate the matching validation case.**
   - Look in `repos/orbit-validation/` (or whatever validation repo the top-level CLAUDE.md names) for tests touching the same area.
   - Strategy: grep for the changed function names, class names, or feature flags.
7. **Decide: run existing or draft new.**
   - If an existing case covers it → run via the `run-validation` skill.
   - If not → propose a new test file in the right directory, *show the diff to the user before writing*.
8. **Report.** Output: ticket summary, PR summary, subsystem, test taken/proposed, run results (pass/fail + first failing assertion).

## Guardrails

- Never push to a PR or comment on Jira without explicit user OK.
- If the ticket has no linked PR, say so and ask the user to point you at the change.
- If the Atlassian MCP isn't connected, fail loudly with `Run /mcp and authenticate atlassian first.`
