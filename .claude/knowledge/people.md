# Orbit People & Ownership

**How to update**: When you discover who owns/maintains/is-the-expert-on something, add a row. Don't speculate — only add when there's a documented source (README, CODEOWNERS, ticket, or user told you).

## Roles

| Name | Role | Owns / expert on | Source |
|---|---|---|---|
| Deepanshu Aggarwal | QA / Validation Engineer | The whole `jarvis/` workspace; primary validator on PDSVAL/PDSBUIL/ORST; co-owner of `orbit-validation` | user |
| Anurag Pattanayak | QA / Validation Engineer | Co-owner of `orbit-validation`; author of in-flight PRs (#14 etc.) on `orbit-validation` and PDSBUIL-2677 branches in BUILD-TRIGGER | orbit-validation repo activity |
| Shravan Bommu | Team Lead | ProTeTo (`pdsValidation/`) | `pdsValidation/README.md` |
| Ramachandra Venkobachar | Product Owner | ProTeTo / PDS Validation product direction; author of "Orbit Validation for GCP Migration" Confluence pages | `pdsValidation/README.md`; PDSI Confluence |
| Diarmuid Lane | Orbit Dev/PM | Author/maintainer of most Orbit infra Confluence pages (docker release, git repos, migration tracker, BOM diagrams) | PDSI Confluence page history |
| Rouslan Placella | Orbit Release Manager | Authors the "Orbit X.Y.Z Release Notes" pages in PDS space | PDS Confluence page history |
| Daragh OKeeffe | Orbit Deployments | Deploys Orbit releases to QA (mentioned in 4.18.0 testing doc) | PDSI Confluence |
| Ashwath Manimudi | Orbit Support | Owns "Orbit Support Notes" page; on Build Sync meetings | PDSI Confluence |
| Sheamus Roche | Orbit Support | On Build Sync meetings (credential/CDA issues triage) | PDSI Build Sync notes |
| Chandra Shekhar Gupta | Github IT | Github contact at Trellix IT | Orbit Support Notes |
| Radar Team | Team | `radar-backend`, `radar-client`, `radar-uploader` deployments; PR approvals | `radar-backend/CONTRIBUTING.md` |
| Orbit Team | Team | `pipeline-common`, `orbit-provisioner`, Orbit platform | `pipeline-common/README.md` |
| PDS Validation Team | Team | Trusted committers on `pdsValidation` | `pdsValidation/README.md` |

## Repo ownership

| Repo | Owners / maintainers | Source |
|---|---|---|
| `orbit-validation` | Deepanshu Aggarwal, Anurag Pattanayak | repo activity |
| `pdsValidation` | Shravan Bommu (lead), Ramachandra Venkobachar (PO), PDS Validation Team | README |
| `pipeline-common` | Orbit team (group ownership) | README |
| `orbit-templates` | Orbit platform team (no explicit owner in README; inferred from Confluence page authorship by Diarmuid Lane / Gary Harte) | README + repo CLAUDE.md |
| `orbit-pypeline` | PDS Build (`MBPDSBuild_@trellix.com`) | README |
| `orbit-provisioner` | Orbit Support (Public) | README |
| `radar-backend` | Radar team | CONTRIBUTING.md |
| `radar-client` | Radar team | CONTRIBUTING.md |

## Channels

| Channel | Purpose | Source |
|---|---|---|
| Orbit Support (Public) Google Chat | General Orbit questions | various READMEs |
| `MBPDSBuild_@trellix.com` | PDS Build announcements (mailing list / DL) | various READMEs |
| Confluence: Orbit / PDS / Orbit Radar Home | Long-form docs (Orbit Confluence: `confluence-lvs.prod.mcafee.com/display/ORBIT/`) | README references |
| Jira: ORST (Orbit Support), PDSBUIL (PDS Build), PDSVAL (PDS Validation) | Issue tracking | Atlassian projects |
| `radar.orbit.corp.entsec.com` | Radar production UI | radar-backend README |
| `radar.qa.corp.mcafee.com` | Radar QA — where orbit-validation publishes soak results | orbit-validation jobs |

## How to use this file

When work touches a repo or area with a known owner, mention them once early in the response: *"Touching `orbit-pypeline` — PDS Build owns this; CC `MBPDSBuild_@trellix.com` on the PR."* Don't re-mention every turn.
