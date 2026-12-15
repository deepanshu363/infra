---
name: find-bug-source
description: Given an error message, stack trace, log line, or user-described symptom, locate the responsible code across all Orbit repos and explain why it's the cause. Use when the user pastes an error or asks "why is X happening?"
---

# find-bug-source

Bug-to-line locator across the multi-repo workspace.

## Inputs

Any of:
- Stack trace (Java/Python/JS/Groovy)
- Error message string
- User-described symptom (e.g. "the Jenkinsfile fails when the team flag is missing")

## Procedure

1. **Classify the signal.**
   - Stack trace? Extract the topmost project-owned frame (skip `node_modules`, `site-packages`, JDK frames).
   - Plain message? Pull out the most distinctive substring (>4 words, contains identifiers).
   - Symptom only? Ask 1 clarifying question if there's no signal at all to grep.
2. **Wide grep across `repos/`** using the Grep tool with that signal.
3. **Rank suspects.** Files matching exact strings > files matching identifier names > files matching paraphrases. Cap at top 5.
4. **Read top 1–3 files** around the matched lines (±20 lines).
5. **Verdict.** Identify the most likely responsible line(s), explain the causal chain, cite as `repos/<repo>/path/to/file.ext:LINE`.
6. **Confidence note.** Be explicit: high / medium / low, and *why*.

## Guardrails

- Do not propose fixes here — that's a separate task. Locate first, fix second.
- If nothing matches, say so plainly and ask whether the relevant repo is missing from `repos/`.
