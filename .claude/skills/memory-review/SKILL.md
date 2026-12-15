---
name: memory-review
description: Review everything saved to memory + .claude/knowledge/ in the last N days. Flag duplicates, suggest merges, let user prune. Use when the user says "/memory-review" or periodically to keep the knowledge base clean.
---

# memory-review

Periodic janitor over the knowledge base. Auto-save during chats is on, so things accumulate — this skill keeps it from drifting.

## Input

Optional: `-Days N` (default 7).

## Procedure

1. **Collect candidates**:
   - All files under `~/.claude/projects/c--Users-DeepanshuAggarwal-jarvis/memory/` modified in the last N days.
   - All files under `jarvis/.claude/knowledge/` modified in the last N days.

2. **For each file**: print a small block:
   ```
   <relative-path>  (modified <date>)
   ---
   <first 20 lines preview>
   ---
   <suggested action: KEEP | MERGE WITH <other> | DROP | EDIT>
   ```

3. **Detect duplicates / overlaps**:
   - If two memory entries share >70% of unique nouns, flag as candidate merge.
   - If a memory entry duplicates a glossary row or decisions log entry, flag for DROP from memory (knowledge file is canonical).

4. **Surface the summary** to the user as a list of proposed actions; do NOT execute any deletions or edits without explicit user OK.

5. **On user approval** of specific actions: apply them one at a time, reporting each.

## Guardrails

- Never delete a memory file or knowledge file without explicit user OK (one confirmation per file or one bulk OK).
- Never edit a knowledge file's *content* without showing the diff first.
- This skill is high-trust — when in doubt, default to KEEP and let the user decide.
- Remember: removing wrong/stale memories is as valuable as adding new ones. Don't be timid about flagging staleness.
