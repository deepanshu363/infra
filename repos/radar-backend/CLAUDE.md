# radar-backend

**Language**: C# (.NET 8) — **Primary purpose**: ASP.NET Core 8 REST API + MSSQL store for Orbit's build-reporting, BOM, credential vault, Jenkins-server provisioning queue, and downstream consumer hooks (CDA, validation, signing, AV).
**Orbit role**: The system of record. Every Orbit Jenkins job writes to it (`radar.*()` Groovy steps → `orbit http` → these endpoints). CDA reads it to know what to deploy. Radar Vault is the credentials backbone. Hosted in GCP at `radar.orbit.corp.entsec.com:8080/v1/api/`.

For the REST API surface map see [[radar-api]]; for credential flow [[orbit-credentials]]; for how a build calls these endpoints in sequence [[orbit-lifecycle]].

## Solution structure (`RadarBackend.sln`)

| Project | Type | Purpose |
|---|---|---|
| **RadarBackend** | ASP.NET Core 8 Web API | 36 controllers, EF Core 9.0.5, AWS SDK v4, RabbitMQ 7.2, Serilog → GCP Cloud Logging, MailKit, Swashbuckle |
| **RadarTests** | NUnit + NSubstitute | Mirrors production layer structure; uses `MockContext` (in `RadarBackend/Mocks/`) to substitute the DbContext, `FakeTimeProvider` for time, `Substitute.For<I*>()` for every service interface |
| **IssueToken** | .NET 8 console app | CLI to mint long-lived JWTs for service accounts (`dotnet run IssueToken -- --user <id> --name <username> --uid <unique>`); prints token to stdout |

Key NuGet packages: `AWSSDK.SecretsManager`, `AWSSDK.Batch`, `RabbitMQ.Client`, `Serilog.AspNetCore`, `EFCore.SqlServer`, `MailKit`/`MimeKit`, `Liquid.Core` (email templating), `Swashbuckle`, `coverlet.collector`, `JUnitTestLogger`.

## Layered architecture — Controller → Service → Repository → EF → MSSQL

The system has a strict 4-layer pattern. DI registers interfaces in `RadarBackend/Dependencies.cs`; everything is Scoped except the AWS credential holders, RabbitMQ connection factory, and IOptions<T> bindings (Singletons).

### Three representative request flows

**`POST /v1/api/Build/BuildRecord`** (create-build) — the most-trafficked endpoint:
```
BuildController.BuildRecord(BuildRecordModel)
  → IBuildService.AddNewBuildRecord(model)
      → IProductRepository.GetProductId(productName)
      → IComponentRepository.getComponentConfigByProductIdAndName(...)
      → IBuildRepository.CreateBuildRecord(BuildRecord entity)
          → context.BuildRecords.Add(); context.SaveChanges()
          → INSERT INTO BuildRecords
```

**`POST /v1/api/Bom/CodeExport`** (BOM write — multiple inserts in one request):
```
BomController.Bom(model)  // gated by [ProductAction] attribute
  → IBomService.CreateBom(bom)       → INSERT Boms
  → IBomService.CreateCodeExportRecord(codeExport)  → INSERT CodeExports
      (if git tag requested) → IGithubInstanceService.TagGithubRef(...)
  → IBomService.CreateOrbitDependencyRecord(...)    → INSERT OrbitDependencies
```

**`POST /v1/api/Credential/Create`** (Vault write — hits AWS SM, not MSSQL primarily):
```
CredentialController.Create(JenkinsCredentialModel)
  → ICredentialConfigService.Create(model)
      → IAwsSecretService.Create(credentialModel)
          → IAmazonSecretsManager.CreateSecretAsync(CreateSecretRequest {
              Name = "radar_{env}_{productId}_{credentialId}",
              SecretString = JSON{username, secret, type, description},
              Tags = [ {"orbit:product:id", productId} ]
            })
      → ICredentialConfigRepository.Get(model.Id)  // optional INSERT CredentialConfigs
      → return CredentialDto.Create(config, model)
```
Note: **secret values live in AWS SM**, indexed by tag `orbit:product:id` for fast per-product listing. MSSQL only holds metadata. There is **no local cache** — every credential read hits AWS live.

## Dependency injection cheat sheet

| Interface | Implementation | Lifetime | Notes |
|---|---|---|---|
| `IBuildService` | `BuildService` | Scoped | Deps: `IBuildRepository`, `IBomRepository`, `IProductRepository`, `IComponentRepository`, `IRadarConfiguration`, `TimeProvider` |
| `IBomService` | `BomService` | Scoped | Includes `IGithubInstanceRepository`, `IGraphHelper`, `IEcmConfiguration` |
| `ICredentialConfigService` | `CredentialConfigService` | Scoped | Deps: `IAwsSecretService`, `ICredentialConfigRepository`, `IProductService` |
| `IMembershipService` | `MembershipService` | Scoped | Includes `IAuthenticationConfiguration`, LDAP wrapper |
| `IProductService` | `ProductService` | Scoped | Includes `ITaxonomyConfiguration` |
| `IJenkinsService` | `JenkinsService` | Scoped | No SDK — talks to Jenkins via the **reverse proxy** at `Integrations.JenkinsReverseProxy`; raw HTTP |
| `IAwsSecretService` | `AwsSecretService` | Scoped | Deps on singleton `IAmazonSecretsManager` |
| `IProvisioningService` | `ProvisioningService` | Scoped | Deps on `IMessageQueue` — publishes provision/configure/destroy/restart to RabbitMQ |
| `IMessageQueue` | `MessageQueue` | Scoped | RabbitMQ 7.2 client; gets channel from singleton `IMessageQueueConnectionProvider` |
| `ITokenService` | `TokenService` | Scoped | JWT issuance — used both by login flow and by the IssueToken console app |
| `IAuthorizationHelper` | `AuthorizationHelper` | Scoped | The brain behind the `[ProductAction]` attribute filter |
| `ISmtpService` | `SmtpService` | Scoped | MailKit + Liquid templating |
| `IAmazonSecretsManager` / `IAmazonBatch` | AWS SDK clients | Singleton | Credentials via `IAwsSecretServiceCredentials` / `IAwsBatchCredentials` (env vars `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`) |
| `IConnectionFactory` / `IMessageQueueConnectionProvider` | RabbitMQ wiring | Singleton | Host from `Integrations.ProvisionerMessageQueueHostname` |
| All `IOptions<TConfig>` bindings | (built-in) | Singleton | See Configuration below |

## Models layout (`Models/`)

Three-way split:
- `Models/Entities/` — 90+ EF-mapped entities (BuildRecord, Bom, CodeExport, OrbitDependency, Product, Component, ComponentConfig, CredentialConfig, Server, DockerImage, Provisioning, CoverityResult, ProtexResult, QwietAiResult, VerDirResult, User, Group, ProductGroupPermission, BuildSystemJob, BuildConfigurationValue, ...). PK convention: `<Entity>Id` (int, auto-inc). FK same name. Audit fields: `CreatedOn`/`CreatedBy`/`UpdatedOn`/`UpdatedBy`. **No soft deletes**. EF Core also maps SQL views (`V_HighLevelBuildReportsForComponent`, `VBuildRecordWithComponentAndMilestoneInfo`) for read-only queries.
- `Models/Local/` — request/domain models (`BuildRecordModel`, `BomModel`, `JenkinsCredentialModel`). What controllers accept from the wire.
- `Models/Output/` — flat response DTOs (`BuildRecordDto`, `BomDto`, `CredentialDto`). Often built via static factories (`CredentialDto.Create(config, credential)`).

## Configuration system (IOptions<T> bound from `appsettings.json`)

| Section | Class | Used for |
|---|---|---|
| `Authentication` | `AuthenticationConfiguration` | SAML SSO, LDAP bind creds, JWT signing key |
| `Ecm` | `EcmConfiguration` | ECM REST API URL + basic auth creds (used by `BomService` + `IEcmApiHelper`) |
| `Integrations` | `IntegrationConfiguration` | Jenkins reverse-proxy URL, RabbitMQ host + creds, provisioner API |
| `Network` | `NetworkConfiguration` | HTTP proxy settings |
| `Radar` | `RadarConfiguration` | **Milestone action chain** (`MileStoneChangeAction = "420:SetRetainPermanentlyFlag,90:TriggerJob,21:Notify"` — priority-ordered) and **validator chain** (`MileStoneChangeValidation`); token expiration; environment name |
| `Smtp` | `SmtpConfiguration` | Mail relay host (`smtp-relay.gmail.com:587`) |
| `Taxonomy` | `TaxonomyConfiguration` | Regex validators, taxonomy mapper registration |

Per-env config comes from **environment variables + secrets**, not `appsettings.{Environment}.json` (no such files committed).

## Data layer

- EF Core **9.0.5** (latest stable). `BaseContext` (abstract, declares all DbSets) → `RadarContext` (concrete, SQL Server provider). Connection string: `ConnectionStrings.DefaultConnection`.
- **Migrations live in `RadarBackend/Migrations/`** — 60+ files (most recent: `AddTerminatingServerStatus`, `DroppedIpConfig`, `BuildMilestoneAborted`, `ServerVmNameIsNotNull`).
- **Migration workflow**: dev does `dotnet ef migrations add <Name>` → committed; Dockerfile bakes a self-contained `efbundle` binary; at deploy, container launches with arg `migrate` to apply pending migrations (then a second container start runs the app).
- Two logical DBs historically (Radar + RadarTaxonomy), but only `RadarContext` is defined here — taxonomy lives in the same DB or is wired via views (unclear — see Gaps).
- Repositories call `SaveChanges()` immediately after entity ops (eager, not batched).

## AWS integration (`Aws/`)

- **`AwsSecretService`** → `IAmazonSecretsManager`. Vault writes/reads/lists. Tag filter `orbit:product:id = {productId}` for per-product scoping. AWS SDK v4.0.0.5.
- **`AwsBatchJob`** → `IAmazonBatch`. `AvScanService` submits AV scan jobs via Batch (job definition + queue from `appsettings.Aws.AvScanJobDefinition` / `AvScanJobQueue`).
- Credential acquisition: env vars (`AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`) or IRSA in K8s. Singleton credential providers.

## Auth + authorization pipeline

Request order:
1. `HttpRequestSummaryMiddleware` — logs method, path, query.
2. `ExceptionHandlingMiddleware` — catches all, returns `ErrorResponse` (simple) or `ProblemDetails` (RFC 7807).
3. `UseAuthentication()` — validates JWT (`Authorization: Bearer ...`). Secret key from `JWT_SECRET` env var (base64). Issuer `radar`. 24-hour default token; service-account tokens (`IsServiceAccount=true`) are **non-expiring** (10-year).
4. `UseAuthorization()` — ASP.NET built-in `[Authorize]`.
5. **Custom `[ProductAction]` filter** (in controllers): extracts `ProductId` from request body/query/route via `AuthorizationArgumentsType` enum → `IAuthorizationHelper.GetPermission(context)` → `IMembershipService.GetProductGroupsByPermission(perm)` → checks `ProductGroupUser` join. Returns `403 Forbid` if user not in any authorized group.
6. **SAML SSO**: `MembershipController.Login` → `ISamlRequestWrapper` / `ISamlResponseWrapper`; on validation success → LDAP lookup → issue JWT.
7. **LDAP** via `System.DirectoryServices.Protocols` (`ILdapConnectionWrapper`).

## Messaging — RabbitMQ publisher

Radar is a **publisher only**; orbit-provisioner consumes. Four queues, all on the same RabbitMQ instance:

| Queue | Message type | Published from | Purpose |
|---|---|---|---|
| `provision` | `ProvisionMessage { RequestId, Id, VMName, ProductName, ProductId, VMSize, Token, Action, Name, Version, Active }` | `ProvisioningService.ProvisionServerAsync()` | New Jenkins server VM |
| `configure` | `ReconfigureMessage` | `ProvisioningService.ReconfigureServerAsync()` | Re-run configure.py on an existing server |
| `restart` / `reboot` | `OperationMessage { RequestId, Id, VMName }` | `ProvisioningService.RebootServerAsync()` | Reboot |
| `destroy` | `OperationMessage` | `ProvisioningService.DestroyServerAsync()` | Tear down |

Publish shape: `JsonSerializer.Serialize(message)` → UTF-8 bytes → `channel.BasicPublishAsync(string.Empty, queueName, ...)`. Fire-and-forget; no publisher confirms; orbit-provisioner is responsible for retry / DLQ (not visible in this repo).

## External integrations (non-AWS, non-RabbitMQ)

- **Jenkins** — via the **reverse proxy** at `Integrations.JenkinsReverseProxy` (`jenkins-dev.orbit.corp.entsec.com`). No Jenkins.Net library. `IJenkinsService` methods: `GetServerUrl()`, `FolderExists/Create/Delete`, `TriggerBuild(productShortName, username, jobPath, parameters)`, `GetConsoleLogResponse(productShortName, url)` — the last one is what `BuildController.ConsoleLog` proxies to the UI.
- **ECM** — `IEcmApiHelper` → REST + basic auth at `Ecm.ApiUrl` (`ecm.corp.entsec.com/api`). `UpdateEcmBuildMilestone(masterRecordId, milestone, comment)`.
- **SMTP** — MailKit + MimeKit. Templates are `.liquid` files rendered via `FluidParserWrapper` (Liquid.Core 2.24). Used by `NotificationService` on milestone-driven events.
- **Scan tools** (Coverity, Protex, QwietAi, VerDir, CodeCoverage) — **inbound only**. The tool POSTs results to a controller; Radar persists to MSSQL. Validators in the milestone chain check those results when promoting a build.

## IssueToken console app

```
dotnet run --project IssueToken -- --user 123 --name svcacct-orbit-build --uid <uid>
# stdout: <JWT_TOKEN>
```
Spins up a minimal DI scope (just `ITokenService` + `IMembershipService` + config), calls `GetToken(userId, userName, uid)` with `isServiceAccount=true` (non-expiring). Output token goes into Radar Vault as `orbit_radar_cred` and gets injected into Jenkins envs as `RADAR_TOKEN` for orbit-pypeline.

## Cross-cutting concerns

- **Logging**: Serilog 4.3.1 + Serilog.AspNetCore 10. Sink: async console with custom `GcpLogFormatter` (structured JSON for GCP Cloud Logging). Enrichment via `IHttpContextAccessor` adds userId/path/status. `UseSerilogRequestLogging()` auto-logs every request.
- **Errors**: Domain exceptions in `RadarBackend.Exceptions.impl/` (`BuildNotFoundException`, `BomNotFoundException`, `BadRequestException`, ...). `ValidateModelFilter` serializes `ModelState` errors.
- **OpenAPI**: Swashbuckle 8.1. JWT bearer scheme registered. XML doc comments included. CI generates `api.json` post-publish via MSBuild target — that's what gets pushed to `docs.orbit.corp.entsec.com/radar/<version>/`.
- **CORS**: `AllowAll` in dev; `AllowDocsServer` (only `docs.orbit.corp.entsec.com`) in prod. Toggled by `RadarConfiguration.Environment`.
- **No caching layer**, **no rate limiting**, **no `/health` endpoint** observed.

## Build & test

| Action | Command | Notes |
|---|---|---|
| Build | `dotnet build RadarBackend/RadarBackend.csproj` | Or open `RadarBackend.sln` in VS 2022 |
| Test (local) | `dotnet test RadarTests/RadarTests.csproj` | NUnit + NSubstitute; uses `MockContext` (no real SQL needed) |
| Test (CI shape) | `./build.sh test-image` | Runs tests inside the Dockerfile's build stage; emits `TestResults.xml` + `coverage.xml` |
| Coverage | (collected by `coverlet.collector` + `MS Code Coverage`) | Cobertura XML; **80% minimum** enforced by PR checklist (not by pipeline gate) |
| Local run | F5 in VS 2022 | Swagger UI at `http://localhost:5289/` after login. Requires local SQL Server 2019, TCP 1433, mixed-mode auth, restored Radar DB |
| Docker build | `./build.sh <image-name>` | Multi-stage; extracts `api.json`/`coverage.xml`/`TestResults.xml` from the build container |
| Format | `dotnet csharpier .` | Auto-runs on `pre-commit` via Husky.NET |
| Migration add | `dotnet ef migrations add <Name> --context RadarContext` | |
| Migration apply | `./efbundle --connection "..."` | At deploy time via `entrypoint.sh migrate` |

**Tooling versions** (pinned):
- .NET SDK `8.0.407` (in `global.json` — exact version pin, ensures CI matches local)
- CSharpier formatter — 140 col, 4-space indent, CRLF endings (`.csharpierrc.json`)
- Husky.NET — `pre-commit` runs CSharpier on staged `*.cs` / `*.csproj` files
- Fine Code Coverage — IDE-side; configured threshold 0 (the 80% rule is PR-enforced)

## .orbit/ Groovy CI pipelines

All four use `pipeline-common` + the `orbit-image-builder` build-node label (Windows + Docker capable).

| File | Trigger | What it does |
|---|---|---|
| **`.orbit/ci.groovy`** | Every PR to `development` | `prebuild`: checkout SHA. `compile`: `./build.sh ci`. Fast local test loop for PR feedback. Env: `BUILDVERSION=ci`, `ARTIFACTORY_REPOSITORY_OVERRIDE=isecg-test-appbuild-local/ci` |
| **`.orbit/coverage.groovy`** | Every PR | Builds head + base **in parallel** (each in Docker via `./build.sh test-image`), parses both `coverage.xml` files (Cobertura), formats a delta (🟢/🟡/🔴), and **creates/updates a GitHub PR comment** via `git_trellix_cred`. Custom helpers: `getCoverage(xml)`, `createComment(pr, head, base)`, `gitCheckout(repo, base, id, pr)` |
| **`.orbit/documentation.groovy`** | Push to `development` or semver branches | Builds, generates Swagger `api.json`, clones the `orbit-documentation` repo, commits the spec to `roles/documentation/files/html/radar/<version>/`, pushes via SSH agent `ghe_trellix_ssh`. This is what publishes the docs at `docs.orbit.corp.entsec.com/radar/...`. Rejects if the version folder already exists unless `FORCE=true` |
| **`.orbit/standard.groovy`** | Push to release branches (semver, e.g. `1.2.0`) | Patches assembly version (`0.0.0.0` → `<branch>.<build_number>`), downloads `radar-uploader` from Orbit (RTW milestone), `./build.sh <image>`, uploads JUnit + Cobertura results to Orbit via `radar-uploader` (auth: `orbit_radar_cred`), `docker push` to `artifactory.trellix.com/orbit-docker-local/radar/backend:<version>.<buildno>` |

## Docker build chain

**`Dockerfile`** — 4 stages:
1. **base** — `mcr.microsoft.com/dotnet/aspnet:8.0` runtime.
2. **build** — `mcr.microsoft.com/dotnet/sdk:8.0`. Restores both `.csproj`, runs `dotnet build`, runs `dotnet test` with JUnit logger + Cobertura coverage (excludes `[*]*.Migrations.*`).
3. **publish** — `dotnet publish` + `dotnet ef migrations bundle --self-contained --context RadarContext -r linux-x64 -o /efbundle` (produces standalone migration executable, no .NET runtime needed at deploy time).
4. **final** — base + `libldap-2.5-0` + DLLs + `efbundle` + `entrypoint.sh`. Entrypoint: `./entrypoint.sh`.

**`build.sh`**:
```bash
docker build -t $1 .
ID=$(docker create $1)
docker cp $ID:/build/api.json ./api.json
docker cp $ID:/build/coverage.xml ./coverage.xml
docker cp $ID:/build/TestResults.xml ./TestResults.xml
```
That's it. Called from every `.orbit/*.groovy` and from local dev.

**`entrypoint.sh`**:
```bash
if [ "$1" == "migrate" ]; then
    ./efbundle --connection "$ConnectionStrings__DefaultConnection"
else
    dotnet RadarBackend.dll
fi
```
**Deploy pattern**: run the container once with `migrate` (applies any pending migrations), then start the long-running app instance with no arg.

## Test patterns (`RadarTests/`)

- **Framework: NUnit** (not xUnit, despite older docs claiming otherwise). Attributes: `[Test]`, `[TestFixture]`. Assertions: `Assert.DoesNotThrow`, `Assert.Throws<T>`, `Assert.AreEqual`. **Update the old "xUnit not NUnit" gotcha.**
- **TestBundle pattern** — each controller test has a private `TestBundle` class holding mocked deps + the controller under test. A static `GetBundle()` resolves them via the test-side DI container.
- **NSubstitute** mocks every service interface: `var svc = Substitute.For<IBomService>(); svc.SomeMethod(...).Returns(...);`. Verify with `svc.Received().SomeMethod(Arg.Is<T>(...))`.
- **`MockContext`** (in `RadarBackend/Mocks/MockContext.cs`) substitutes `BaseContext` in DI for tests — **no MSSQL touched in unit tests**. (Implementation details not fully traced — possibly an in-memory EF provider or a pure mock).
- **`FakeTimeProvider`** injected so tests control time.
- **Auth faking**: `Substitute.For<IHttpContextAccessor>()` returning a `DefaultHttpContext()`; no ASP.NET pipeline involvement.
- **Coverage**: `coverlet.collector` + `MS Code Coverage`. Excludes `*/Migrations/*`. Threshold enforced on PR (manual reviewer check) — not gated by pipeline yet.

## Key folders / files

- [Program.cs](RadarBackend/Program.cs) — startup, auth, middleware pipeline
- [Dependencies.cs](RadarBackend/Dependencies.cs) — full DI wiring (services, IOptions, AWS, RabbitMQ)
- [Controllers/](RadarBackend/Controllers/) — 36 REST controllers (see [[radar-api]])
- [Services/](RadarBackend/Services/) — interfaces + `impl/` subdir for implementations
- [Repositories/](RadarBackend/Repositories/) — EF data access (one repo per aggregate)
- [Models/Entities/](RadarBackend/Models/Entities/) — 90+ EF entities (database-mapped)
- [Models/Local/](RadarBackend/Models/Local/) — request/domain models
- [Models/Output/](RadarBackend/Models/Output/) — response DTOs
- [Configuration/](RadarBackend/Configuration/) — IOptions<T> classes + bindings
- [Aws/impl/](RadarBackend/Aws/impl/) — `AwsSecretService`, `AwsBatchJob`, credential providers
- [Attributes/ProductAction.cs](RadarBackend/Attributes/ProductAction.cs) — the custom per-product authorization filter
- [Queue/impl/MessageQueue.cs](RadarBackend/Queue/impl/MessageQueue.cs) — RabbitMQ publisher
- [Data/RadarContext.cs](RadarBackend/Data/RadarContext.cs) — EF DbContext
- [Migrations/](RadarBackend/Migrations/) — 60+ EF migrations
- [EmailTemplates/](RadarBackend/EmailTemplates/) — Liquid templates rendered by `FluidParserWrapper`
- [IssueToken/Program.cs](IssueToken/Program.cs) — CLI for service-account JWT issuance
- [RadarTests/](RadarTests/) — NUnit + NSubstitute test mirror
- [Mocks/MockContext.cs](RadarBackend/Mocks/MockContext.cs) — fake DbContext for tests
- [Dockerfile](Dockerfile), [build.sh](build.sh), [entrypoint.sh](entrypoint.sh) — build chain
- [.orbit/](.orbit/) — `ci.groovy`, `coverage.groovy`, `documentation.groovy`, `standard.groovy`
- [CONTRIBUTING.md](CONTRIBUTING.md) — branching, PR format, coverage rules

## Dependencies on other Orbit repos / services

- **`pipeline-common`** — every `.orbit/*.groovy` uses it
- **`radar-client`** — the UI; consumes this API
- **`radar-uploader`** — used by `.orbit/standard.groovy` to push test/coverage results to Orbit at release time
- **`orbit-pypeline`** — calls this API via the `orbit radar *` subcommands and the `orbit http` bridge
- **`orbit-provisioner`** — consumer of the four RabbitMQ queues this publishes to
- **`orbit-documentation`** — destination repo for the Swagger spec published by `.orbit/documentation.groovy`
- **Jenkins** — talks via the `Integrations.JenkinsReverseProxy` URL; called by `IJenkinsService` for folder/job CRUD + console-log proxy + script execution
- **ECM** — REST API at `Ecm.ApiUrl`; called by `BomService` to push milestones
- **AWS Secrets Manager** — credential storage (Vault)
- **AWS Batch** — AV-scan job submission
- **RabbitMQ** — message bus to orbit-provisioner
- **MSSQL 2019** — primary persistence
- **SMTP relay** (`smtp-relay.gmail.com:587`) — notifications

## Gotchas

- **Tests are NUnit, not xUnit.** The previous CLAUDE.md claimed xUnit; the actual test attributes are `[Test]` (NUnit). Don't write new tests in xUnit style.
- **SQL Server setup is non-trivial** for local dev: SQL Server 2019, mixed-mode auth, TCP 1433 enabled, database restore + user/login creation. See CONTRIBUTING.md.
- **Migrations as a bundle, not at-startup**: `efbundle` is generated in the Dockerfile and applied via `entrypoint.sh migrate` *before* the app starts. The app itself never runs `dbContext.Database.Migrate()`. Means migrations are a separate deploy step.
- **No CD pipeline.** Manual deploys by the Radar team after PR approval. No tag-triggered release. `.orbit/standard.groovy` only builds + pushes the image — actual deploy happens elsewhere (likely Helm in K8s; not in this repo).
- **80% coverage is a PR-checklist rule, not a CI gate.** The coverage tools collect data but don't fail the build at <80%. Reviewer enforces.
- **Branching: `development` is the integration branch**, not `main`/`master`. Release branches follow semver (`1.2.0`).
- **PR title format**: `PDSBUIL-1234: Brief summary`. Commits squashed on merge.
- **The milestone action/validator chain is config-driven**, not code-driven. `appsettings.Radar.MileStoneChangeAction = "420:SetRetainPermanentlyFlag,90:TriggerJob,21:Notify"` — priority-ordered, comma-separated, with `priority:actionName`. New actions are registered via `IActionFactory` + the config string; you don't recompile to change ordering.
- **AWS SM secrets are tagged, not name-parsed.** Per-product listing uses tag filter `orbit:product:id = N`, not a string-split on the secret name. Add the tag when you create new secrets manually.
- **No request cache.** Repeated reads of the same product/component metadata hit MSSQL every time. No `IDistributedCache` or `IMemoryCache` registration.
- **Fire-and-forget RabbitMQ publish** — no publisher confirms; if orbit-provisioner is down, messages queue indefinitely with no DLQ behavior visible in this repo.
- **CORS in prod allows only `docs.orbit.corp.entsec.com`** — the Radar UI itself is served from the same origin, so this is fine; but a future external integration won't work without a CORS change.
- **Husky.NET pre-commit hook reformats `.cs` + `.csproj` on every commit.** If you commit without running CSharpier, the hook will modify your working tree. Build the muscle of running CSharpier before staging.

## Gaps worth confirming

- **`MockContext` implementation** — is it in-memory EF Core provider, or pure mock? Affects whether tests catch SQL-translation bugs.
- **RadarTaxonomy DB** — older docs mention two databases; only `RadarContext` is defined here. Either the second DB is gone or its data lives in views.
- **PR merge strategy** in GitHub UI — `squash and merge` assumed per CONTRIBUTING.md, but not verified against branch protection settings.
- **Deploy mechanism** — what runs after `docker push`? Helm? kubectl? gcloud? Lives in a separate ops repo, not this one.
- **Multiple Artifactory registry paths** — code mentions Artifactory; the migration map mentions GCP Artifact Registry. Are both used?
- **Provisioning state machine** — `ProvisioningAction` entity exists but the state transitions (pending → running → success/failed) are not fully traced here.
- **Caching / rate-limiting / health endpoint** — none observed. May exist via reverse-proxy / sidecar.

## Owners

Radar team. Contacts:
- **MB PDS Build** mailing list / DL: `MBPDSBuild_@trellix.com`
- **Orbit Support (Public)** Google Chat
- **PDSBUIL** JIRA project for tickets

No individual maintainers named in repo metadata. Per [[people]], no specific person is recorded as owner of `radar-backend` — go through Orbit Support if you need a sync.
