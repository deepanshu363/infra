# orbit-pypeline

**Language**: Python — **Primary purpose**: CLI toolkit for Orbit build automation (AV scanning, NPS node provisioning, file signing, Radar BOM/build records, CDA integration).
**Orbit role**: Provides `orbit` / `orbit.cmd` CLI entry points called by Jenkins pipelines and the `pypeline` Groovy step in `pipeline-common`.

## Architecture

Top-level dispatcher in `orbit_pypeline/main.py` registers six subcommands via argparse: `avscan`, `nps`, `radar`, `signing`, `http`, `version`. Each module in `orbit_pypeline/lib/{module}/` defines its own subparsers (e.g., `avscan scan-workspace`, `radar create-build`). Integrates with Radar (BOM, build records), NPS (node provisioning), and file signing. Uses requests for HTTP, boto3 for AWS secrets, bsdiff4 for binary patching.

## Build & test

| Action | Command | Notes |
|---|---|---|
| Install | `pip install -r requirements.txt` | Uses Trellix artifactory index; requires credentials |
| Run | `python -m orbit_pypeline {module} {cmd}` or `./orbit` / `orbit.cmd` | Key subcommands: `avscan scan-workspace`, `radar create-build`, `nps provision-node`, `signing sign-file` |
| Test | `pytest --cov=orbit_pypeline tests/` | See `.ci/clean-build-test.sh` for full build, package, test pipeline |

## Key folders

- `orbit_pypeline/lib/avscan/` — Antivirus scanning (scanners: `scan_location`, `scan_workspace`, `scan_build`)
- `orbit_pypeline/lib/nps/` — Node Provisioning Service integration (`provision_node`, `connect_node`, `release_node`)
- `orbit_pypeline/lib/radar/` — Radar API (subfolders: `bom/` for BOM CRUD, `build/` for build records, `test/`, `coverity/`, `codecoverage/`, `interop/`, `protex/`, `verdir/`)
- `orbit_pypeline/lib/signing/` — File signing via signers and fs_client
- `orbit_pypeline/lib/http/` — Generic HTTP request dispatch (request file → response file)
- `orbit_pypeline/lib/common/` — Shared environment, OS, helpers

## Dependencies on other Orbit repos / services

- Radar (BOM operations, build records, milestones)
- NPS (node provisioning/release)
- CDA (implied by command reference; integration not yet exposed in CLI)
- Called from `pipeline-common/vars/pypeline.groovy` Groovy step
- Trellix artifactory for package index and distribution

## Gotchas

- **Credentials**: Jenkinsfile sets up `.netrc` for artifactory; `orbit_pypeline/__init__.py` clears `NETRC` env var post-import to prevent `requests` from reusing those credentials for user calls.
- **Versioning**: Version comes from `BUILDVERSION` and `ORBIT_BUILD_NUMBER` env vars (Jenkins); raises RuntimeError if missing.
- **Environment flag**: `-E dev/qa/prd/prod` mandatory for radar commands; `prd` is aliased to `prod`.
- **Logging**: Writes rotating log to `$WORKSPACE/.orbit/orbit-pypeline.log` (max 5MB × 10 backups).
- **Python 3.9+** required (per setup.py).

## Owners

PDS Build (`MBPDSBuild_@trellix.com`).
