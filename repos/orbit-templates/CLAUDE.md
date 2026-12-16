# orbit-templates

**Language**: Groovy (templates) + HTML/CSS (email) + XML (SWID) — **Primary purpose**: Reference templates that Orbit teams copy and adapt when authoring a new Jenkinsfile, configuring notification emails, signing SWID tags, or writing platform-specific test scripts.
**Orbit role**: Pure pattern library. No runtime code, no `pipeline-common`-style library, no build/test/deploy pipeline of its own. The README is one line pointing at Confluence — these templates ARE the docs.

## Architecture

Five flat category directories, each holding a small set of self-contained files. No internal cross-references; each template is meant to be copied into a product team's own repo and edited inline. No CI, no `.orbit/` directory, no `Jenkinsfile`.

```
orbit-templates/
├── README.md                 ← one-line pointer to Confluence
├── jenkinsfile-templates/    ← 5 Jenkinsfile patterns (the main payload)
│   ├── basic-orbit-jenkinsfile.groovy   ← annotated walkthrough of all 6 stages
│   └── jobTypes/
│       ├── default/          ← env.ORBIT_JOB_TYPE unset
│       ├── build/            ← env.ORBIT_JOB_TYPE = "Build" (compile only, skips packaging)
│       ├── package/          ← env.ORBIT_JOB_TYPE = "Package" (re-package a prior build, skips compile)
│       ├── buildAndPackage/  ← env.ORBIT_JOB_TYPE = "BuildAndPackage" (full lifecycle, conditional)
│       └── dockerBuild/      ← uses orbitDocker() helper instead of the 6-stage pattern
├── email/                    ← Orbit's default notification templates (Orbit-side, %VAR% substitution)
│   ├── default.html.template
│   ├── success.html.template
│   └── whitelisting.html.template
├── email-templates/          ← Sample for teams writing their own (template.html + .css + .csv)
├── test-templates/           ← Per-OS test runners using buildKPIs() (linux.groovy, mac.groovy, windows.groovy)
├── swid/                     ← SWID (ISO/IEC 19770-2) tag XML templates
│   ├── com.mcafee_template.swidtag
│   └── regid.1995-01.com.mcafee_template.swidtag
└── wiki/public/              ← JPG screenshots referenced from Confluence pages
```

## Build & test

| Action | Command | Notes |
|---|---|---|
| Build | — | None. No pipeline. |
| Test | — | None. No tests. |
| Lint | — | None. Manual review only. |

Treat as a docs / sample repository. Never deployed; never consumed at runtime; teams `git clone` and copy-paste.

## What each Jenkinsfile template actually teaches

| Template | Job type | Key idioms it demonstrates |
|---|---|---|
| `basic-orbit-jenkinsfile.groovy` | Default | The mandatory `buildProfile = new org.mcafee.orbitbuild()` + the 6 standard stage closures (`prebuild`, `compile`, `testing`, `prepackage`, `packaging`, `delivery`) with extensive comments explaining what Orbit does automatically at each boundary (Radar build record, BOM, milestone updates) |
| `jobTypes/default/` | Default | More realistic version with `env.BUILDVERSION`, `env.DEBUGLEVEL=4`, `env.EMAIL_DL`, `env.EMAIL_ONLY_ON_FAILURE=true`; demonstrates `buildProfile.addECM(...)` for fetching a versioned dependency (e.g. VSCore zip), `addGIT(...)` for cloning a sister repo, `visualstudio(...)` build step with parallel Bullseye option, `verdir.runVerdir(...)`, `signing.SignLssMcAfeeSHA1(...)`, `ziputils.createZip(...)`, `buildProfile.stashForUpload(...)`, and the canonical delivery pair `uploadToArtifactory()` + `publishBuildInfo()` |
| `jobTypes/build/` | Build | Same shape as default but sets `env.ORBIT_JOB_TYPE = "Build"` and uses `buildProfile.skipStage("Packaging")` — a "Build" job only produces the unpackaged build output, then a separate "Package" job repackages it later |
| `jobTypes/package/` | Package | `env.ORBIT_JOB_TYPE = "Package"`. Skips Compile + Prepackage via `buildProfile.skipStage(...)`. Uses `buildProfile.addOrbitBuild(...)` to fetch a prior build's artifacts as input. Demonstrates `env.buildToPackage ?: env.ORBIT_BUILD_NUMBER_ONLY` for "repackage me or the current build" |
| `jobTypes/buildAndPackage/` | BuildAndPackage | Combines both — branches on `env.ORBIT_JOB_TYPE` inside each stage. Most realistic for teams with both flows |
| `jobTypes/dockerBuild/jenkinsFile.groovy` | BuildAndPackage (docker) | Skips the 6-stage pattern; just calls `orbitDocker([project, distribution, image_tag])` after a `prebuild { addGIT(...) }`. Selects a Linux image-builder node via a parameter choice |

## What each test-template teaches

`test-templates/linux.groovy`, `mac.groovy`, `windows.groovy` — each is a more advanced Jenkinsfile that uses `buildnode(label)` (instead of `node(label)`), `buildKPIs([buildCommand, enableBullseye, enableCoverity, filesToBackup, logName], preBuildClosure)` for parallel build+coverage, and full `addGIT` + `buildKPIs` + `ziputils.createZip` + `stashForUpload` patterns. These are "hello world" samples that build a single C/C++ binary and publish it to Radar at `radar.qa.corp.mcafee.com`.

## Key files / folders

- `jenkinsfile-templates/basic-orbit-jenkinsfile.groovy` — start here when writing a new Jenkinsfile; comments are tutorial-style.
- `jenkinsfile-templates/jobTypes/<type>/Jenkinsfile.groovy` — production-shaped templates per job type.
- `email/default.html.template` — Orbit's default notification HTML; uses `%STATUS%`, `%JOBNAME%`, `%BUILDNUMBER%`, `%BUILDURL%` placeholders. This is the template Orbit emits if a team hasn't overridden it.
- `email/whitelisting.html.template` — for whitelisting-approval notifications (a specific milestone-driven flow).
- `email-templates/template.html` + `.css` + `.csv` — sample for teams writing their own email template (CSV is a data fixture for testing).
- `test-templates/<os>.groovy` — copy these when bootstrapping a CI for a new C/C++ component.
- `swid/com.mcafee_template.swidtag` + `regid.1995-01.com.mcafee_template.swidtag` — copy and edit `<SoftwareIdentity name=...>` for new components; pipeline-common's signing flow consumes these.

## Dependencies on other Orbit repos / services

- **`pipeline-common`** — every Jenkinsfile template uses its DSL: `org.mcafee.orbitbuild`, `prebuild/compile/testing/prepackage/packaging/delivery`, `visualstudio`, `verdir`, `signing.SignLssMcAfeeSHA1` / `signing.dualSigning`, `ziputils.createZip`, `utils.unzipFile`, `buildKPIs`, `orbitDocker`. Templates don't import pipeline-common explicitly — they assume the runtime Jenkins instance has it on the global library path (it does, per orbit-provisioner's JCasc setup).
- **Radar** — every template calls `buildProfile.publishBuildInfo()` in delivery, which posts to `radar.orbit.corp.entsec.com` under the hood. The dockerBuild template surfaces this less directly via `orbitDocker(...)`.
- **Artifactory** — `buildProfile.uploadToArtifactory()` in delivery; auth via `artifactory_trellix_cred` (the team's BYOC entry).
- **eCM** — `buildProfile.addECM(...)` for fetching versioned binary dependencies (e.g. VSCore).
- **GHE** — `buildProfile.addGIT(project: "trellix-utilities/orbit-docker", branch: env.BRANCH_NAME, instance: "trellix")`.
- **SVN** — `buildProfile.addSVN(...)` is shown in buildAndPackage; still supported, though discouraged for new code.
- **Prior Orbit builds** — `buildProfile.addOrbitBuild(...)` (Package job type) fetches artifacts from a previously-published build.

## Gotchas

- The README points at the **old (pre-migration) Confluence URL** (`confluence-lvs.prod.mcafee.com/display/ORBIT/...`). The current canonical Confluence is `enterprisetools.atlassian.net` (PDSI/PDS spaces — see [[reference-confluence-spaces]]). Treat the README link as historical.
- **Two email directories** (`email/` and `email-templates/`) sound identical but aren't. `email/` holds Orbit's *own default* templates (deployed by orbit-provisioner; teams typically override them); `email-templates/` is a *sample* for teams writing their own (note the `template.csv` data fixture).
- The dockerBuild template uses lowercase filename `jenkinsFile.groovy` (camelCase) while all others use `Jenkinsfile.groovy` (capital J). Probably an accident; harmless because Jenkins resolves by content, not filename — but if you copy the path, mind the case on case-sensitive filesystems.
- `test-templates/linux.groovy` clones a repo from `ssh://git@github-lvs.corpzone.internalzone.com` — the legacy GHE hostname. Modern templates should use `git@github.trellix.com`. Pre-migration leftover; flag if you adopt this template.
- Templates set `env.EMAIL_DL = "<email address>"` as a placeholder. If a team copies and forgets to set it, `notify.notifyBuild()` will log `DO NOT NOTIFY` and silently skip emails ([[failure-modes]]).
- The dockerBuild template hardcodes `env.EMAIL_DL = "_19ad99@trellix.com"` (an obscured DL). If a team copies this template wholesale, they'll route their emails to that DL — change it.
- No CI on this repo means typos in templates aren't caught. PRs land via manual review only.

## Owners

Per [[people]]: owner row is currently `TBD` — README names nobody. Inferred ownership: **Orbit platform team** (Diarmuid Lane and Gary Harte authored many of the related Confluence pages; the dev team listed in [CLAUDE.md](../../CLAUDE.md)'s repo map fits). Treat changes as needing platform-team review; route via Orbit Support (Public) Google Chat or the `MBPDSBuild_@trellix.com` DL.
