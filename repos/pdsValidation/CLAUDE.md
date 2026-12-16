# pdsValidation

**Language**: Python — **Primary purpose**: Validation automation framework for CDA, Build, and EDE services via ProTeTo (Product Testing Tool).
**Orbit role**: PDS Validation framework — hosts ProTeTo, used to drive Jenkins validation jobs and run UI/API/unit tests.

## Architecture

ProTeTo is a modular Python testing framework supporting UI automation (Selenium), API testing (requests), and unit tests. Core modules in `ProTeTo/lib/` cover CDA (pods, APIs, portal, SSO), ECM (build tracking), EDE (VM deployment), Orbit (infrastructure), and Radar (compliance). Test cases in `ProTeTo/test/app/` are organized by service and test type (portal, API, regression, unit, features). Utilities in `ProTeTo/utils/` provide SSH, PowerShell, database (pyodbc), logging, and result reporting. Docker image (ubuntu 18.04 base) bundles Python 3.8, Selenium, Chrome/Chromedriver, and all dependencies.

## Build & test

| Action | Command | Notes |
|---|---|---|
| Install | `python scripts/setup_env.py` | Validates Python 3.8+, installs requirements.txt, sets PATH for drivers |
| Run tests | `python ProTeTo/test/app/<service>/<test_module>.py` | Tests use `unittest`; sample: `ProTeTo/test/app/cda/samples/test_open_cda_portal.py` |
| Docker build | Jenkinsfile via `orbitDocker()` | Builds image per distribution (ubuntu2004) |

## Key folders

- `ProTeTo/lib/` — API clients (cda, ecm, ede, orbit, radar) and portal UI automation via Selenium
- `ProTeTo/test/app/` — Organized test suites: portal, API, regression, unit, BDD (features), organized by service (cda, ecm, ede, orbit, radar)
- `ProTeTo/utils/` — HTTP, SSH, PowerShell, database, logging, Excel/CSV parsing, Splunk ops, threading, test-result collection
- `scripts/` — Environment setup (Python, pip, drivers); `setup_env.py` handles Windows/Linux prep

## Dependencies on other Orbit repos / services

- CDA API/Portal — pod provisioning, config management, lease/free operations
- ECM — build request tracking
- EDE — VM deployment and cloning
- Radar — compliance and audit APIs
- Jenkins — drives ProTeTo via Jenkinsfile; publishes Docker image to Artifactory
- Splunk — operational logging
- MSSQL (pyodbc) — configuration and results storage

## Gotchas

- Minimum Python 3.8 required; PEP-8 style (max 120 chars/line).
- Browser drivers (Chromedriver) are version-specific; Dockerfile pins Chromedriver 86.0.4240.22.
- Tests must be run individually via direct Python invocation; no centralized test runner config found.
- Uses proprietary package index (`artifactory.trellix.com`); requires artifact access.

## Owners

Shravan Bommu (Team Lead), Ramachandra Venkobachar (Product Owner), PDS Validation Team (Trusted Committers).
