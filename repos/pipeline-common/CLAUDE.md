# pipeline-common

**Language**: Groovy — **Primary purpose**: Shared Jenkins pipeline library providing unified build tooling, quality control, and integration with Orbit infrastructure.
**Orbit role**: The shared Jenkins library every team's Jenkinsfile loads via `@Library('pipeline-common')`. 54 callable steps catalogued in `.claude/knowledge/groovy-vars.md`.

## Architecture

Jenkins shared library (Jenkinsfile loads via `@Library` annotation). `vars/` contains 54 global pipeline steps callable from any Jenkinsfile. `src/` provides supporting classes in `com.mcafee.orbit.*` (build config, artifact handling, logging, credentials, utilities) and `org.mcafee.*` (orbitbuild driver, CauseChain). `resources/` bundles Gradle init scripts, Perl manifest drivers, and notification templates loaded via `libraryResource()`. Tests use Spock framework covering Coverage, Log, and Utils packages.

## Build & test

| Action | Command | Notes |
|---|---|---|
| Build | `gradle clean build test jacocoTestReport --info` | Requires Artifactory credentials; runs in `.orbit/Jenkinsfile` |
| Run tests | `gradle test` | Spock tests in `test/com/mcafee/orbit/` |
| Lint | N/A | Groovy style enforced via Orbit standards |

## Key folders

- `vars/` — 54 pipeline steps (catalog: `.claude/knowledge/groovy-vars.md`)
- `src/com/mcafee/orbit/` — Build config, Artifact, Build, Credentials, Log, Process, Runner, Utils, Parameters, Coverage, Pipeline context
- `src/org/mcafee/` — `orbitbuild.groovy` (main build profile), `CauseChain`
- `test/` — Spock BDD tests for Coverage, Log, Utils
- `resources/org/mcafee/` — Gradle `init.gradle`, Perl manifest driver, email templates (default/success/triggerfailure)

## Dependencies on other Orbit repos / services

- Radar (config values, build metadata, telemetry via `config`, `bom`, `antivirus`, `bullseye`, `artifacts`)
- Artifactory (upload/download, credentials)
- eCM (package/build job details, network share access)
- CDA/ECM integrations (package signing, deployment)
- GitHub (LFS-aware git clones)
- Docker registry (multi-registry image publishing via `orbitDocker`)

## Gotchas

- Deprecated steps present: `buildnode`, `coverity`, `globalyzer`, `gpg`, `httpwrapper` — use modern replacements.
- `libraryResource()` requires exact resource paths under `resources/org/mcafee/` — case-sensitive on Linux agents.
- Requires Artifactory credentials in `.gradle/gradle.properties` for builds.
- Groovy CPS (flow control) constraints: avoid certain Groovy constructs in pipeline step bodies.

## Owners

Orbit team — contact via Orbit Support (Public) Google Chat, MB PDS Build notification list, or [ORST JIRA](https://enterprisetools.atlassian.net/jira/software/c/projects/ORST/issues).
