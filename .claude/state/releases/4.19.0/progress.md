# Orbit Release 4.19.0 - validation progress

_Last refreshed: 2026-06-09T12:40:49Z_

This document is the **living rollup** of the release validation. Re-run the refresh workflow to update Jira state and recompute deltas.

- **Tickets in scope:** 14
- **Deep writeups generated:** 14 / 14
- **Outstanding Questions for dev (total):** 124
- **Outstanding Questions for QA (total):** 98
- **New Jira comments since last refresh:** 0
- **Status changes since last refresh:** 0
- **Blockers (HIGH risk, not Done):** 6

## Per-ticket status

| Ticket | Risk | Jira status | Correctness | Completeness | Dev Q | QA Q | New comments | Writeup |
|---|---|---|---|---|---:|---:|---:|---|
| [PDSBUIL-3416](https://enterprisetools.atlassian.net/browse/PDSBUIL-3416) | HIGH | Done | - | - | 3 | 2 | 0 | [link](tickets/PDSBUIL-3416.md) |
| [PDSBUIL-3462](https://enterprisetools.atlassian.net/browse/PDSBUIL-3462) | HIGH | Ready for Testing | - | - | 3 | 2 | 0 | [link](tickets/PDSBUIL-3462.md) |
| [PDSBUIL-3515](https://enterprisetools.atlassian.net/browse/PDSBUIL-3515) | HIGH | Done | draft has minor issues | usable but gappy | 14 | 9 | 0 | [link](tickets/PDSBUIL-3515.md) |
| [PDSBUIL-3561](https://enterprisetools.atlassian.net/browse/PDSBUIL-3561) | HIGH | Done | draft has minor issues | usable but gappy | 11 | 9 | 0 | [link](tickets/PDSBUIL-3561.md) |
| [PDSBUIL-3605](https://enterprisetools.atlassian.net/browse/PDSBUIL-3605) | HIGH | Ready for Testing | draft has minor issues | usable but gappy | 10 | 9 | 0 | [link](tickets/PDSBUIL-3605.md) |
| [PDSBUIL-3612](https://enterprisetools.atlassian.net/browse/PDSBUIL-3612) | HIGH | Ready for Testing | draft has minor issues | usable but gappy | 14 | 9 | 0 | [link](tickets/PDSBUIL-3612.md) |
| [PDSBUIL-3627](https://enterprisetools.atlassian.net/browse/PDSBUIL-3627) | HIGH | Ready for Testing | draft is solid | usable but gappy | 10 | 10 | 0 | [link](tickets/PDSBUIL-3627.md) |
| [PDSBUIL-3632](https://enterprisetools.atlassian.net/browse/PDSBUIL-3632) | HIGH | Ready for Testing | draft has minor issues | usable but gappy | 9 | 7 | 0 | [link](tickets/PDSBUIL-3632.md) |
| [PDSBUIL-3663](https://enterprisetools.atlassian.net/browse/PDSBUIL-3663) | HIGH | Ready for Testing | - | - | 3 | 2 | 0 | [link](tickets/PDSBUIL-3663.md) |
| [PDSBUIL-3293](https://enterprisetools.atlassian.net/browse/PDSBUIL-3293) | MED | Ready for Testing | draft has minor issues | usable but gappy | 13 | 10 | 0 | [link](tickets/PDSBUIL-3293.md) |
| [PDSBUIL-3357](https://enterprisetools.atlassian.net/browse/PDSBUIL-3357) | MED | Done | draft has minor issues | usable but gappy | 11 | 8 | 0 | [link](tickets/PDSBUIL-3357.md) |
| [PDSBUIL-3504](https://enterprisetools.atlassian.net/browse/PDSBUIL-3504) | MED | Ready for Testing | draft has minor issues | usable but gappy | 8 | 8 | 0 | [link](tickets/PDSBUIL-3504.md) |
| [PDSBUIL-3531](https://enterprisetools.atlassian.net/browse/PDSBUIL-3531) | MED | Ready for Testing | draft has minor issues | usable but gappy | 8 | 6 | 0 | [link](tickets/PDSBUIL-3531.md) |
| [PDSBUIL-3573](https://enterprisetools.atlassian.net/browse/PDSBUIL-3573) | MED | Ready for Testing | draft has minor issues | usable but gappy | 7 | 7 | 0 | [link](tickets/PDSBUIL-3573.md) |

## Blockers

Tickets flagged HIGH risk that are still in flight. These need either dev answers, a clarified scope, or active QA validation before release sign-off:

- **[PDSBUIL-3462](https://enterprisetools.atlassian.net/browse/PDSBUIL-3462)** _(Ready for Testing)_ - 3 open dev question(s), 2 open QA question(s). See [tickets/PDSBUIL-3462.md](tickets/PDSBUIL-3462.md)
- **[PDSBUIL-3605](https://enterprisetools.atlassian.net/browse/PDSBUIL-3605)** _(Ready for Testing)_ - 10 open dev question(s), 9 open QA question(s). See [tickets/PDSBUIL-3605.md](tickets/PDSBUIL-3605.md)
- **[PDSBUIL-3612](https://enterprisetools.atlassian.net/browse/PDSBUIL-3612)** _(Ready for Testing)_ - 14 open dev question(s), 9 open QA question(s). See [tickets/PDSBUIL-3612.md](tickets/PDSBUIL-3612.md)
- **[PDSBUIL-3627](https://enterprisetools.atlassian.net/browse/PDSBUIL-3627)** _(Ready for Testing)_ - 10 open dev question(s), 10 open QA question(s). See [tickets/PDSBUIL-3627.md](tickets/PDSBUIL-3627.md)
- **[PDSBUIL-3632](https://enterprisetools.atlassian.net/browse/PDSBUIL-3632)** _(Ready for Testing)_ - 9 open dev question(s), 7 open QA question(s). See [tickets/PDSBUIL-3632.md](tickets/PDSBUIL-3632.md)
- **[PDSBUIL-3663](https://enterprisetools.atlassian.net/browse/PDSBUIL-3663)** _(Ready for Testing)_ - 3 open dev question(s), 2 open QA question(s). See [tickets/PDSBUIL-3663.md](tickets/PDSBUIL-3663.md)

## How to use this file

1. **Per-ticket review:** open the `tickets/<KEY>.md` files (sorted by risk above). Each contains the full cross-validated deep writeup PLUS a `## Progress` section reflecting current state.
2. **Refresh:** re-run the refresh workflow when you want to pull the latest Jira state. New comments and status changes will be surfaced in the Progress sections + here.
3. **Sign-off:** a ticket is sign-off-ready when its Progress checklist is complete and no open dev/QA questions remain.

---
_Generated by `deep-review/scripts/update-progress.ps1`. Snapshot at `jira-snapshot.json`. To diff against the previous refresh, see `jira-snapshot.prev.json`._
