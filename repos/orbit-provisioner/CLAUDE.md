# orbit-provisioner

> **RETIRED / CORRECTED (2026-12-14).**
> - This service provisioned Jenkins **controller** VMs, not build agents.
> - PDSBUIL-3653 (commits 09c9703 and ce1c29b, 2026-07-02; in PROD since 4.21) moved that work into radar-backend `RadarBackend/Provisioner/GcpProvisioner.cs`, running on an in-memory BackgroundWorker. RabbitMQ was removed.
> - The orbit-delivery `provisioner` role now only stops and disables this service.
> - See `.claude/knowledge/orbit-platform-deep-dive.md` §3.3.

**Language**: C# (.NET 8) — **Primary purpose**: Provision, configure, restart, lookup and destroy GCP Jenkins virtual machines that become Orbit build agents.
**Orbit role**: Listens to AMQP message queues from Radar; provisions VMs via GCP API; integrates with CDA (deployment ops), Signing, Kubernetes, and SSH.

## Architecture

ASP.NET Core 8 web service with hosted AMQP message listeners for provision/configure/destroy/restart operations. Exposes HTTP APIs via `ProvisionerController` for manual provisioning. Uses GCP Compute Engine APIs to manage instance templates and instances. Logs via Serilog to GCP Cloud Logging format. Integrates with Radar for activity tracking, CDA for deployment ops, and SSH.NET for machine access.

## Build & test

| Action | Command | Notes |
|---|---|---|
| Build | `dotnet build` | Requires .NET SDK 8.0.407 |
| Test | `dotnet test` | xUnit tests in `ProvisionerTests/` |
| Publish | `dotnet publish` | |
| CI/CD | Jenkinsfile → Docker | Published to Artifactory `orbit-docker-local` |

## Key folders

- `Provisioner/` — Main ASP.NET service: `Api` (HTTP controller), `Config`, `GCP` (Compute API wrappers), `Middlewares` (auth), `Models` (request/response DTOs), `Processors` (provision/configure/destroy/restart logic), `Libraries` (AMQP, CDA, Radar, SSH, Kubernetes), `Helpers`, `Factories`
- `ProvisionerTests/` — xUnit integration/unit tests

## Dependencies on other Orbit repos / services

- **Radar** — write provision activity logs
- **CDA** — deployment operations
- **Signing** — code signing
- **GCP** — Compute Engine API (instances, templates, addresses)
- **AMQP** — RabbitMQ message queue (`MachineProvisionRequest`, `MachineConfigureRequest`, `MachineOperationRequest`)
- **Kubernetes** — cluster integration
- **SSH.NET** — remote machine access

## Gotchas

- Same stack and spirit as `radar-backend` — refer to its wiki for dev setup.
- Radar backend writes directly to AMQP queues; provisioner listens and processes.
- Husky git hooks auto-install on restore (disabled in container builds).

## Owners

Orbit Support (Public) — see README for wiki and contact info.
