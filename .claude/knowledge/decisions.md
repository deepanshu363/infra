# Decisions Log

**How to update**: When the user explains *why* something is done a certain way (architecture choice, process choice, tool choice), capture it here. The "why" is what disappears from a codebase — code shows the "what."

**Format**: One section per decision, dated. Include: context, decision, alternatives considered (if known), consequences.

---

## 2026-06-08 — Jenkins is path-multiplexed, not host-multiplexed

**Context**: Orbit provisions Jenkins instances for product teams.

**Decision**: One DNS host per environment (QA, PROD); each individual Jenkins instance lives under a path prefix like `/product/<team>/`.

**Why** (inferred — confirm with user): single TLS cert per env, single ingress controller, easier centralized auth, reverse proxy can multiplex without DNS sprawl.

**Consequences**:
- `https://<host>/api/json` returns 404 — must include the instance path.
- One API token works across all instances.
- See `reference_orbit_jenkins.md` in memory for full topology notes.

---

## 2026-06-08 — Single `atlassian` MCP entry covers both Jira and Confluence

**Context**: Need MCP access for Jira (PDSVAL, PDSBUIL, ORST tickets) and Confluence (Orbit docs).

**Decision**: Configure one MCP server named `atlassian` in `.mcp.json`, pointing at the official Atlassian Remote MCP Server.

**URL**: `https://mcp.atlassian.com/v1/mcp/authv2` with `"type": "http"`.

**Why**:
- The official Atlassian Remote MCP Server is unified — one OAuth flow grants access to all Jira projects + all Confluence spaces the authenticated user can see.
- Splitting into two named entries (`jira`, `confluence`) pointing at the same URL would force two separate OAuth flows for zero benefit.
- The old `/v1/sse` endpoint is deprecated June 30, 2026 — switched proactively to `/v1/mcp/authv2`.

**Consequences**:
- One `/mcp` → Authenticate click covers everything Atlassian-side.
- If access scope ever needs to differ between Jira and Confluence (e.g., write to one, read-only on other), revisit then.

---

## 2026-06-08 — No GitHub MCP in `.mcp.json`; REST is the canonical GHE path

**Context**: Initially registered `github` MCP at `https://api.githubcopilot.com/mcp/` in `.mcp.json`.

**Decision**: Removed it. Only `atlassian` remains in `.mcp.json`.

**Why**:
- `api.githubcopilot.com/mcp/` is the **GitHub.com Copilot MCP** — it requires a Copilot subscription and **does NOT support GitHub Enterprise Server** (like `github.trellix.com`).
- We already pivoted to direct REST (`.claude/skills/pr-context/scripts/pr.ps1`) which works perfectly against GHE.
- Keeping a broken MCP entry pollutes `claude mcp list` and `/mcp` UI with permanent "failed" status.

**Consequences**:
- All GHE access goes through REST via the `pr-context` skill (and other scripts that wrap GHE).
- If GitHub ever ships a GHE-compatible remote MCP, revisit.

---

## 2026-06-08 — Build nodes are dynamically provisioned via NPS, not statically named hosts

**Context**: Pre-NPS, build nodes were statically allocated Jenkins agents you'd target by hostname.

**Decision**: All VM build nodes (Windows, OSX, Linux) are provisioned on demand from a **template** by NPS (Node Provisioning Service in `orbit_pypeline/nps/`). The Jenkinsfile picks a **label** (e.g. `w2k22-orbit`) and Jenkins+NPS spin up a fresh VM in vsphere VLAN37000 (or GCP post-migration).

**Why** (from Orbit Build Nodes Confluence page):
- Eliminates "noisy neighbor" / stuck-agent issues — each build gets a clean VM.
- Templates can carry product-specific tool installs without polluting other teams.
- Required step in the Jenkinsfile is `buildnode('<label>') { ... }` — `stage('<label>')` won't work because Jenkins can't resolve the label that way.

**Consequences**:
- VM label names are part of the product team's API surface — deprecations are announced with a date column in the Confluence table.
- Per-VM installed-tool listings live at `docs.orbit.corp.entsec.com/nodes/<os>/<TEMPLATE>/` — not in the repo.
- Linux builds are encouraged to use **Docker containers** (cheaper, faster), not VMs. Container list lives in Radar at `/Admin/Docker`.

---

## 2026-06-08 — Docker images use `stable-X.Y.Z` tags, not `latest`

**Context**: Orbit's Docker base/slave images live in `artifactory.trellix.com/orbit-docker-local/`. The "latest" tag was previously the canonical reference.

**Decision**: Reference `stable-X.Y.Z` tags for anything you want reproducible. `latest` is allowed but understood to be a moving target — overwritten on every master-branch build.

**Why**:
- "latest" tracks master HEAD and gets re-tagged constantly. Builds that pulled `:latest` an hour apart get different images, breaking reproducibility.
- Two-tier hierarchy: distro **base** image (`orbit-base/<distro>:stable-X.Y.Z`) → Jenkins-agent **slave** image (`orbit-slave/<distro>:stable-X.Y.Z`) → optional customer image FROM the slave.
- Promoting a slave image to "stable" is a manual artifact property in Artifactory (Confluence "Orbit Docker Release process").

**Consequences**:
- `latest` is generated only from master, never from feature branches.
- When debugging "build worked yesterday, fails today" against a `:latest` Docker label, suspect a slave image bump first.

---

## 2026-06-08 — Promotion is a numeric state, 0–525

**Context**: Validation needs to know when a build is ready to test, when it's RTS-ready, etc.

**Decision**: Radar tracks every build's lifecycle as a numeric **promotion state** (`BuildMilestone` in API). Validation gates and downstream consumers (CDA) trigger off specific states.

**Key inflection points** (full table on Confluence "Orbit Build Milestones"):
- `100` = **RTQA** (Released to QA) — validation work starts here
- `200` = BVT PASSED
- `420` = RC (Release Candidate)
- `500` = RTS / RTP / RTW (released)

**Why this matters for us**:
- When writing validation that polls Radar, key off these exact integers — they're stable across Orbit versions.
- When the user says "build is RTQA," they mean state=100, not just "passed."

---

## 2026-06-08 — Atlassian / Jira integration removed from Orbit in 4.19.0

**Context**: Earlier Orbit versions had a direct Jira integration (Radar could link/create issues).

**Decision** (in Orbit 4.19.0 release notes): Jira integration **removed**.

**Why** (inferred — not stated in the notes): integration upkeep cost vs. usage; teams can link Jira manually in PR descriptions / commit messages.

**Consequences**:
- Don't expect Radar to surface Jira links anymore. If a validation script depended on this, it'll break on 4.19.0+.
- Jira ↔ work tracking happens via the `jira-to-validation` skill and explicit `[PROJ-1234]` PR titles.

---

## 2026-06-08 — pr-context skill uses REST, not `gh` CLI

**Context**: Designed `pr-context` to wrap `gh pr view`.

**Decision**: Pivoted to direct GHE REST via PowerShell (`.claude/skills/pr-context/scripts/pr.ps1`).

**Why**: Corp network blocks downloads from `github.com/releases/...` (504 Gateway Timeout). `winget install GitHub.cli` also hung. REST has zero install cost and the PAT is already wired.

**Consequences**:
- No `gh` dependency anywhere in the system.
- All GHE access is `https://github.trellix.com/api/v3/...` with `Bearer $env:GITHUB_PAT`.
- If a future skill needs `gh`-specific features (e.g. `gh pr review`), it must call REST equivalents.
