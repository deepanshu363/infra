# Ticket 6: Radar — The Brain of Orbit

> **Prerequisites:** [00 — Foundations](00-foundations.md) (REST APIs, message queues, databases), [01 — Orbit Universe](01-orbit-overview.md) (Radar's role in the platform), [04 — Two-Agent Dance](04-two-agent-dance.md) (build lifecycle concepts), [05 — Networking](05-networking.md) (radar-proxy routing)

---

## Layer 1 — The Foundation (explain it to a 10th grader)

### The Airport Control Tower Analogy

Imagine a busy international airport. Hundreds of flights (builds) take off and land every day across dozens of runways (Jenkins masters). Without a control tower, chaos — planes collide, nobody knows which gate is open, passengers get lost.

```
  ┌──────────────────────────────────────────────────────────────────┐
  │                    RADAR = AIRPORT CONTROL TOWER                  │
  │                                                                    │
  │  📋 Flight Registry         "Every airline, every plane,          │
  │     (Products & Jobs)        every runway — we know them all"     │
  │                                                                    │
  │  ✈️  Flight Tracker          "Flight 2029073 just departed         │
  │     (BuildRecords)           runway 5, currently at 15,000 ft"    │
  │                                                                    │
  │  🔐 Passport Control        "This pilot is authorized to fly      │
  │     (Credentials)           this route with these clearances"     │
  │                                                                    │
  │  🏗️ Airport Expansion       "Build a new runway at terminal 3"    │
  │     (Server Provisioning)   → message to construction crew        │
  │                                                                    │
  │  📊 Dashboard Screens       "All flights: 47 on time, 3 delayed,  │
  │     (Radar UI)              1 cancelled"                          │
  └──────────────────────────────────────────────────────────────────┘
```

**Radar is the system of record for everything in Orbit.** It knows about:
- **Who** — every product team, user, service account
- **What** — every product, component, job, Jenkins server
- **When** — every build that ever ran, what happened, when it happened
- **Where** — which Jenkins master runs which product, which credentials each team uses
- **Why** — milestone tracking to know if a build is ready for QA, staging, or production

### What Radar Does NOT Do

Radar doesn't actually BUILD anything. It doesn't run Jenkins, provision VMs, or deploy software. Think of it as the **observer and coordinator** — it records what happened, stores configuration, and passes messages to other systems. The actual work is done by Jenkins (builds), NPS (provisioning), orbit-provisioner (server creation), and pipeline-common (build logic).

### The Three-Part System

Radar has three main pieces:

1. **Radar Backend** — A C# web API (the "brain"). Stores and retrieves data, enforces rules, sends messages.
2. **Radar Client** — A React web app (the "face"). What engineers see when they open `radar.orbit.corp.entsec.com` in a browser.
3. **The Database** — SQL Server (the "memory"). Stores everything permanently.

---

## Layer 2 — How It Works (architecture and flows)

### Technology Stack

| Layer | Technology | Version | Purpose |
|---|---|---|---|
| Web API | ASP.NET Core | .NET 8 | REST API endpoints |
| ORM | Entity Framework Core | **9.0.5** | Database queries and migrations |
| Database | SQL Server | — | Persistent storage |
| Messaging | RabbitMQ | via MassTransit | Async communication with orbit-provisioner |
| Secrets | AWS Secrets Manager | — | Store actual credential values |
| Auth | JWT Tokens | — | API authentication |
| Logging | Serilog | — | Structured logging |
| Frontend | React 18 + TypeScript | 4.39.0 | Radar UI dashboard |
| Bundler | Vite | 7.x | Dev server + production build |
| State Mgmt | Redux Toolkit + Redux Observable (RxJS) | — | Client-side state + async side effects |
| Routing | Wouter | 3.6.0 | Client page navigation (lightweight, not react-router) |
| HTTP Client | RxJS `ajax` | — | API calls (not axios/fetch) |
| UI Kit | React Bootstrap + SCSS | — | Component library |

### Radar's Four Responsibilities

```
  ┌──────────────────────────────────────────────────────────────┐
  │                      RADAR BACKEND                            │
  │                                                                │
  │  ┌─────────────────┐  ┌─────────────────┐                    │
  │  │ 1. CATALOG       │  │ 2. BUILD         │                    │
  │  │                   │  │    TRACKING       │                    │
  │  │ Products          │  │                   │                    │
  │  │ Components        │  │ BuildRecords      │                    │
  │  │ ComponentConfigs  │  │ BuildSteps        │                    │
  │  │ BuildSystemJobs   │  │ BuildMilestones   │                    │
  │  │ JenkinsServers    │  │ BomRecords        │                    │
  │  │ GitHubInstances   │  │ TestResults       │                    │
  │  └─────────────────┘  │ SigningRecords     │                    │
  │                        │ AVScanResults      │                    │
  │  ┌─────────────────┐  └─────────────────┘                    │
  │  │ 3. CREDENTIALS   │                                          │
  │  │                   │  ┌─────────────────┐                    │
  │  │ CredentialVault   │  │ 4. INFRA          │                    │
  │  │ → AWS Secrets     │  │    LIFECYCLE       │                    │
  │  │   Manager (actual │  │                   │                    │
  │  │   secret values)  │  │ Server provision  │                    │
  │  │ 7 credential      │  │ Server promote    │                    │
  │  │   types           │  │ Server destroy    │                    │
  │  └─────────────────┘  │ → RabbitMQ msgs   │                    │
  │                        └─────────────────┘                    │
  └──────────────────────────────────────────────────────────────┘
```

### The Data Model — How Everything Connects

```
  Product (top-level org unit)
  │
  ├── Server (0..1 active — one Jenkins master per product)
  │
  ├── ComponentConfig (1:many — the BUILD TEMPLATE, version-independent)
  │   │  e.g. "Agent-linux-x64", "Scanner-windows"
  │   │
  │   ├── BuildSystemJob (1:many — Jenkins multibranch job definitions)
  │   │   └── GithubInstance (FK — which GHE server)
  │   │
  │   └── Component (1:many — versioned INSTANCES of the config)
  │       e.g. "Agent-linux-x64 @ v3.2", "Agent-linux-x64 @ v3.3"
  │       │
  │       └── BuildRecord (1:many — individual build runs)
  │           ├── BuildStep (prebuild, compile, packaging, …)
  │           ├── Bom (artifact inventory header)
  │           │   └── OrbitDependency (cross-build deps)
  │           ├── BuildArtifactArtifactory (1:1 optional, if artifacts uploaded)
  │           ├── BuildNode (which agent ran this build)
  │           │   └── BuildSigning (per-file signing results)
  │           ├── BuildMilestone (FK lookup — current promotion level)
  │           ├── BuildMilestonesRecord (audit log of transitions)
  │           │   └── BuildMilestonesAction (actions fired per transition)
  │           └── WhitelistingStatus (FK lookup — promotion eligibility)
  │
  ├── CredentialConfig (1:many — secret metadata; values in AWS SM)
  └── User (1:many — human users and service accounts)
```

> **Critical distinction: ComponentConfig vs Component.** ComponentConfig is the *template* — it holds the build configuration, owns the Jenkins job definitions, and is shared across all versions. Component is a *versioned instance* of that template (e.g., v3.2 vs v3.3). BuildSystemJobs are attached to ComponentConfig (not Component) because a multibranch pipeline serves all branches/versions from one job definition.

**Key entities explained:**

- **ComponentConfig** — the reusable template: which Jenkinsfile path, which signing type, which node label. Created once per "flavor" of a component. C# class: `ComponentConfig`, UNIQUE on `(ShortName, ProductId)`.
- **Component** — one version of that template: `ComponentConfigId` + `ComponentVersion` (e.g., `"3.2"`). Owns a `NextBuildNumber` counter. C# class: `Component`.
- **BuildSystemJob** — the Jenkins job definition stored in Radar: `ScmScriptPath` (Jenkinsfile path), `RepoOwner/RepoName`, branch filters, PR build flags. C# class: `BuildSystemJob`.
- **BuildRecord** — one execution of a job: globally unique `BuildRecordId`, `BuildResult` (string, not enum), `BuildMilestone` (current level FK), `RetainPermanently` flag. C# class: `BuildRecord`. See [16 — Data Model](16-radar-data-model.md) for the full field list.

For the complete entity map with every C# field name, FK relationship, and design rationale, see **[16 — Radar Data Model](16-radar-data-model.md)**.

### How Jenkins Talks to Radar During a Build

Every Orbit build makes ~17 Radar API calls. Here's the journey:

```
  Jenkins Build Starts
  │
  ├─ 1. POST /api/BuildRecord/          ──── "Build #2029073 starting"
  │      Creates a new BuildRecord
  │
  ├─ 2. PUT /api/BuildRecord/{id}       ──── "Node: linux-rhel8, Branch: main"
  │      Updates with node label, SCM info
  │
  ├─ 3. POST /api/BuildStep/            ──── "prebuild: STARTED"
  │      Records each stage start
  │
  ├─ 4. PUT /api/BuildStep/{id}         ──── "prebuild: PASSED (42s)"
  │      Records each stage result + duration
  │
  ├─ 5. POST /api/Bom/                  ──── "artifact: agent-v3.2.exe, sha256: abc..."
  │      Records every artifact in the Bill of Materials
  │
  ├─ 6. POST /api/Signing/              ──── "agent-v3.2.exe signed with SHA2 cert"
  │      Records signing results
  │
  ├─ 7. POST /api/AVScan/               ──── "agent-v3.2.exe: CLEAN"
  │      Records antivirus scan results
  │
  ├─ 8. POST /api/TestResult/           ──── "127 tests passed, 0 failed"
  │      Records test execution results
  │
  ├─ 9. PUT /api/BuildMilestone/        ──── "Advance to RTQA (milestone 100)"
  │      Moves the build through promotion gates
  │
  └─ 10. PUT /api/BuildRecord/{id}      ──── "Build COMPLETED, status: SUCCESS"
         Final status update
```

### The Radar UI — What Engineers See

The Radar Client is a React 18 + TypeScript single-page application. When engineers open `radar.orbit.corp.entsec.com`, radar-proxy routes:
- `/` → the React app (static files from radar-client container)
- `/api/*` → the ASP.NET Core backend

**Main pages:**

| Page | Route | What It Shows |
|---|---|---|
| Products | `/products` | List of all product teams, their Jenkins server status, build counts |
| Product Detail | `/product/:id` | Components, jobs, recent builds, credentials, settings |
| Builds | `/builds` | Recent builds across all products with filtering |
| Build Detail | `/build/:id` | Full timeline: stages, steps, BOM, test results, signing, milestone history |
| Servers | `/servers` | All Jenkins master VMs — IP, status, version, uptime |
| Credentials | `/credentials` | Credential vault management (CRUD for secrets) |
| Admin | `/admin` | User management, system configuration, GitHub instances |

### Milestone / Promotion State Machine

Builds progress through numbered milestone levels representing quality gates:

```
  THROW-AWAY (0) ─── default / discarded build
       │
       ▼
  Build Started (5) ── pipeline has begun execution
       │
       ▼
  BUILD PASSED (20) ── compilation + basic steps succeeded
       │                 ↳ triggers: downstream jobs, AV scan, notification
       ▼
  RTQA (100) ───────── "Ready to QA" — build uploaded, team says it's testable
       │
       ▼
  BVT (200) ────────── Build Verification Test passed
       │
       ▼
  RC (420) ─────────── Release Candidate — sets RetainPermanently flag
       │
       ▼
  RTS (500) ────────── "Ready to Ship" — final QA signoff
       │
       ▼
  RTM (525) ────────── "Ready to Market" — publicly available to customers
```

**Milestone 5 ("Build Started") is set automatically** by pipeline-common when the build begins. **Milestone 20 ("BUILD PASSED") is also automatic** on successful build completion. Everything from RTQA (100) onward is **manual** — a human must explicitly advance the build through each gate in the Radar UI.

The milestone system is **config-driven**, not hard-coded. Validators run before each transition (e.g., `MilestoneProgressionValidator` enforces forward-only progression, `AvScanStatusMilestoneValidator` blocks promotion if AV scan hasn't passed). Actions fire after valid transitions (e.g., at milestone 20: trigger downstream jobs + AV scan; at milestone 420: set the retain-permanently flag).

---

## Layer 3 — Under the Hood (expert implementation details)

### Backend Architecture — Project Structure

```
  radar-backend/
  ├── Controllers/           36 API controllers (one per resource type)
  │   ├── ProductController.cs
  │   ├── BuildRecordController.cs
  │   ├── BuildStepController.cs
  │   ├── CredentialController.cs
  │   ├── JenkinsServerController.cs
  │   ├── BuildSystemJobController.cs
  │   ├── BomController.cs
  │   ├── MembershipController.cs
  │   └── ... (28 more)
  │
  ├── Services/              Business logic layer
  │   ├── BuildRecordService.cs
  │   ├── ProductService.cs
  │   ├── CredentialService.cs
  │   ├── JenkinsServerService.cs
  │   └── ...
  │
  ├── Models/                Entity classes (EF Core)
  │   ├── Product.cs
  │   ├── BuildRecord.cs
  │   ├── ComponentConfig.cs
  │   └── ...
  │
  ├── Dto/                   Data Transfer Objects (API request/response shapes)
  │   ├── ProductDto.cs
  │   ├── BuildRecordDto.cs
  │   └── ...
  │
  ├── Migrations/            EF Core database migrations
  ├── Consumers/             RabbitMQ message consumers (MassTransit)
  ├── Hubs/                  SignalR hubs (real-time WebSocket)
  └── Program.cs             Application startup and DI configuration
```

### The 36 Controllers — Grouped by Responsibility

**Catalog (what exists):**

| Controller | Key Endpoints | Purpose |
|---|---|---|
| ProductController | CRUD, `GetByShortName`, search | Product team registry |
| ComponentController | CRUD, `GetByProductId` | Buildable units within products |
| ComponentConfigController | CRUD, `GetByComponentId` | Build configurations (label, signing, etc.) |
| BuildSystemJobController | CRUD, `GetByProductId`, `GetByComponentConfigId` | Jenkins job definitions |
| JenkinsServerController | CRUD, `GetByProductId`, `Provision`, `Promote`, `Destroy` | Jenkins master VMs |
| GithubInstanceController | CRUD | GitHub Enterprise server registry |

**Build lifecycle (what happened):**

| Controller | Key Endpoints | Purpose |
|---|---|---|
| BuildRecordController | Create, Update, `GetByJobId`, search, filters | Individual build runs |
| BuildStepController | Create, Update, `GetByBuildRecordId` | Per-stage tracking (prebuild, compile, etc.) |
| BuildMilestoneController | Create, `AdvanceMilestone`, `GetByBuildRecordId` | Promotion gate tracking |
| BomController | Create, `GetByBuildRecordId` | Bill of Materials (artifact inventory) |
| TestResultController | Create, `GetByBuildRecordId` | Unit test / integration test results |
| SigningController | Create, `GetByBuildRecordId` | Code signing records |
| AVScanController | Create, `GetByBuildRecordId` | Antivirus scan results |
| CoverityController | Create, `GetByBuildRecordId` | Static analysis results |
| FortifyController | Create, `GetByBuildRecordId` | Security scanning results |

**Identity & access:**

| Controller | Key Endpoints | Purpose |
|---|---|---|
| MembershipController | Login, `SSOCallback`, token refresh | Authentication (JWT) |
| UserController | CRUD, `GetByProductId` | User management |
| ServiceAccountController | CRUD | Non-human API callers |
| RoleController | CRUD | Permission roles |

**Credentials:**

| Controller | Key Endpoints | Purpose |
|---|---|---|
| CredentialController | CRUD, `GetByProductId`, `GetSecret` | Credential metadata + secret retrieval |

**Infrastructure & admin:**

| Controller | Key Endpoints | Purpose |
|---|---|---|
| HealthController | `GetHealth` | Health check endpoint |
| VersionController | `GetVersion` | Build version reporting |
| NotificationController | CRUD | System notifications |
| ConfigurationController | CRUD | System-wide settings |

### High-Traffic Endpoints (the "hot path")

During a single build, these endpoints are called most frequently:

| Endpoint | Calls/Build | Caller | Criticality |
|---|---|---|---|
| `POST /api/BuildStep` | 5-10 | pipeline-common | Every stage start |
| `PUT /api/BuildStep/{id}` | 5-10 | pipeline-common | Every stage end |
| `POST /api/Bom` | 1-50+ | pipeline-common | Each artifact in the build |
| `PUT /api/BuildRecord/{id}` | 3-5 | pipeline-common | Status updates |
| `GET /api/Product/GetByShortName` | 1 per cache miss | orbit-reverse-proxy | User request routing |
| `POST /api/BuildRecord` | 1 | pipeline-common | Build start |
| `PUT /api/BuildMilestone` | 1-3 | pipeline-common | Promotion gates |

With 100+ concurrent builds, Radar can receive hundreds of API calls per minute on these endpoints.

### Authentication — JWT Tokens

Radar uses JWT (JSON Web Tokens) for API authentication:

1. **Human users** authenticate via SSO (SAML) → Radar issues a JWT
2. **Service accounts** (Jenkins masters, orbit-pypeline) authenticate with a username/password → Radar issues a JWT
3. **JWTs are signed** with a shared secret configured in `appsettings.json`
4. All API calls include `Authorization: Bearer <token>` header

**Known issue:** JWTs are configured with a **10-year expiration**. This is a significant security concern — industry standard is minutes to hours. The long expiration means compromised tokens remain valid essentially forever. This was likely set during early development and never tightened.

Service accounts used by Jenkins masters are configured per-product with a specific Radar role. The `svc-orbit-build` account is used by most pipeline-common Groovy steps when calling Radar APIs.

### Credential Vault — AWS Secrets Manager Integration

Radar implements a two-layer credential system:

**Layer 1 — Metadata (SQL Server):**
Radar stores credential metadata in the database: name, type, product association, who created it, when. No secret values in SQL Server.

**Layer 2 — Secret values (AWS Secrets Manager):**
Actual secrets (passwords, keys, certificates) are stored in AWS Secrets Manager. Radar calls the AWS SDK to store/retrieve them.

**7 credential types:**

| Type | What It Stores | Common Use |
|---|---|---|
| `UsernamePassword` | Username + password | Service accounts, database logins |
| `SecretText` | A single secret string | API keys, tokens |
| `SSHKey` | Private key + passphrase | Git clone authentication |
| `Certificate` | PFX/P12 certificate + password | Code signing, TLS client auth |
| `AWSCredentials` | Access Key ID + Secret Access Key | AWS API access |
| `AzureCredentials` | Tenant + Client ID + Client Secret | Azure API access |
| `File` | Arbitrary file content | Config files, keytabs, etc. |

**Flow when a build needs credentials:**

```
  Build starts
  │
  ├─ pipeline-common/vars/credentials.groovy
  │  calls Radar: GET /api/Credential/GetByProductId
  │  → returns list of credential metadata (names, types, IDs)
  │
  ├─ For each credential the Jenkinsfile requests:
  │  calls Radar: GET /api/Credential/GetSecret/{id}
  │  → Radar calls AWS Secrets Manager → returns decrypted value
  │  → Injected into Jenkins environment via withCredentials {}
  │
  └─ Credentials available as environment variables during build
     (masked in console output by Jenkins credential plugin)
```

**AWS Secrets Manager naming convention:**
```
  Secret Name:  {environment}/{productId}/{credentialId}
  Example:      prod/365/credential-ssh-key-42
```

Each secret is tagged with metadata for discovery and audit:
- `orbit:product:id` → links back to the Radar product
- `jenkins:credentials:type` → `usernamePassword`, `sshUserPrivateKey`, `string`, etc.
- `jenkins:credentials:username` → for username/password types

**Implementation:** `AwsSecretService` (148 lines) implements `IAwsSecretService`:
- `Create` → `CreateSecretAsync` with the naming convention above + tags
- `Get` → `ListSecretsAsync` with tag filters, paginated, filtered by environment prefix
- `Update` → `UpdateSecretAsync` + `TagResourceAsync`
- `Delete` → `DeleteSecretAsync` with `ForceDeleteWithoutRecovery=true` (no recovery window)

**Important detail:** There is no local cache. Every credential retrieval makes a live call to AWS Secrets Manager. During a build with 10 credentials, that's 10 AWS SDK calls. This is by design (always get the latest value) but adds latency and creates a hard dependency on AWS availability.

**Bring Your Own Credentials (BYOC):**
Product teams can add their own credentials via the Radar UI. These are scoped to their product — no other product team can access them. The Radar permission model enforces this at the API level.

### RabbitMQ Integration — Asynchronous Messaging

Radar uses **MassTransit** (a .NET messaging abstraction) with RabbitMQ as the transport for three specific operations:

1. **Provision a Jenkins server** — When a new product needs a Jenkins master
2. **Promote a Jenkins server** — When a server moves from dev to QA to prod
3. **Destroy a Jenkins server** — When a product is decommissioned

```
  Radar Backend                    RabbitMQ                 orbit-provisioner
  ┌──────────────┐                ┌──────────┐             ┌──────────────────┐
  │              │  AMQP publish  │          │ AMQP consume│                  │
  │ JenkinsServer│──────────────→ │  Queue   │────────────→│ GcpProvisioner   │
  │ Controller   │  (fire-and-    │          │             │                  │
  │              │   forget)      │          │             │ Creates/destroys │
  │              │                │          │             │ GCP VMs          │
  └──────────────┘                └──────────┘             └──────────────────┘
```

**This is the ONLY asynchronous communication in Orbit.** Everything else (Jenkins → Radar, proxy → Radar, UI → backend) is synchronous REST.

**Four queue operations** (in `MessageQueue.cs`):

| Method | Queue | Message Type | Fields |
|---|---|---|---|
| `ProvisionServerAsync` | `provision` | `ProvisionMessage` | VMName, ProductName, Token, Version, Active (13 fields total) |
| `ReconfigureServerAsync` | `configure` | `ReconfigureMessage` | Resend config to an existing server |
| `DestroyServerAsync` | `destroy` | `OperationMessage` | RequestId, Id, VMName |
| `RebootServerAsync` | `restart` | `OperationMessage` | RequestId, Id, VMName |

Each method serializes the message to JSON → UTF-8 encodes → publishes via `BasicPublishAsync`. Connection: `rabbitmq.service:5672` with default `guest/guest` credentials. **No publisher confirms, no dead-letter queue** — if the message is lost, the provisioning request is silently dropped.

Radar is **publisher-only**. There are no message consumers in the radar-backend codebase — orbit-provisioner is the sole consumer.

**Why not REST for provisioning?** Creating a Jenkins server takes 10-15 minutes (spin up VM, install software, configure). A REST call would time out. The message queue decouples the request from the execution — Radar says "provision this" and moves on; orbit-provisioner processes it at its own pace and updates the JenkinsServer record directly in the database when done.

### Milestone State Machine — Actual Code

The state machine lives in `Services/impl/BuildService.cs` as `CheckBuildMilestoneProgressionIsValid`. It is called by `MilestoneProgressionValidator` before every milestone advance:

```csharp
// BuildService.cs:CheckBuildMilestoneProgressionIsValid
public bool CheckBuildMilestoneProgressionIsValid(int currentId, int newId) {
    var currentMilestone = buildRepository.GetBuildMilestoneById(currentId);
    var newMilestone     = buildRepository.GetBuildMilestoneById(newId);

    // CASE 1: Forward progression — any level >= current is allowed
    if (newMilestone.BuildMilestoneLevel >= currentMilestone.BuildMilestoneLevel)
        return true;

    // CASE 2: Backward to the configured "repeat" level (abort/retry recovery)
    if (currentMilestone.CanRepeatMilestoneLevel == newMilestone.BuildMilestoneLevel)
        return true;

    return false;  // all other backward transitions are blocked
}
```

**`CanRepeatMilestoneLevel`** is a nullable integer on the `BuildMilestone` lookup-table row. It allows exactly one backward step — the "retry after failure" escape hatch. Example: if a build sits at RTQA (100) and something went wrong during the QA gate, the RTQA milestone config can have `CanRepeatMilestoneLevel = 20` (BUILD PASSED), letting the team step it back and re-advance.

**`GetAllowedBuildMilestoneProgressions`** uses the same predicate:
```csharp
// Returns all milestones you CAN advance to from the current one (used by the UI dropdown)
buildRepository.GetAllowedBuildMilestoneProgressions(m =>
    (m.BuildMilestone.BuildMilestoneLevel >= currentMilestone.BuildMilestoneLevel
     || currentMilestone.CanRepeatMilestoneLevel == m.BuildMilestone.BuildMilestoneLevel)
    && m.BuildMilestone.Active == 1   // only show active milestones
)
```

### Milestone Validators and Actions (Config-Driven)

The milestone system's behavior is defined in `appsettings.json`, not in compiled code:

**Validator config format** (`MileStoneChangeValidation` key):
```
"{promotionState},{ClassName},{buildSystem1~buildSystem2}:{...}"
// Split by ':' → per-validator triplets; then by ',' → 3 fields; then by '~' → build system list
// A validator only runs when:
//   - the build's BOM.BuildSystem is in the build system list AND
//   - the new milestone level >= the validator's threshold
```

**Validators** (checked before a transition is allowed):

| Validator | Applied At | What It Checks |
|---|---|---|
| `CleanedUpRecordValidator` | All transitions | Build record is in valid state |
| `MilestoneProgressionValidator` | All transitions | Forward-only progression (uses `CheckBuildMilestoneProgressionIsValid` above) |
| `AvScanStatusMilestoneValidator` | Milestone 100+ | AV scan passed — but **only if** `BuildArtifactArtifactory != null` (builds with no Artifactory upload are exempt) |

**Action config format** (`MileStoneChangeAction` key):
```
"{promotionState}:{ClassName},{promotionState}:{ClassName}"
// GetMilestoneActionConfigs(state) returns only rows where PromotionState == state
// Actions fire sequentially after a successful milestone transition
```

**Actions** (triggered after a valid transition):

| Action | Fires At | What It Does |
|---|---|---|
| `TriggerJob` | 20 (BUILD PASSED) | Triggers downstream Jenkins jobs using reflection-based parameter assembly (4 types: Literal, BuildReflection, ComponentReflection, ProductReflection) |
| `TriggerAvScan` | 20 (BUILD PASSED) | Submits artifacts for AV scanning via AWS Batch |
| `Notify` | 21 | Sends email notification via MailKit + Liquid.Core templates |
| `TagGithub` | 90 | Tags the GHE repo with the build version |
| `SetRetainPermanentlyFlag` | 420 (RC) | Sets `BuildRecord.RetainPermanently = 1` — build is never garbage-collected |

**Adding a new validator or action requires zero changes to `BuildController.cs`:**
1. Create the class in `Validators/impl/` or `Actions/impl/`
2. Register it in `Program.cs` DI
3. Add its name to the config string in `appsettings.json`

The `TriggerJob` action uses reflection (`model.GetType().GetProperty(propertyName)?.GetValue(model)`) to map build/component/product DTO properties to Jenkins job parameters. For full detail on the 4 parameter types and `TriggerSingleJob` flow, see [17 — API Deep Dive](17-radar-api-deepdive.md).

### Server Lifecycle State Machine

Jenkins servers tracked by Radar progress through states:

```
  Requested ──→ Provisioning ──→ Ready ──→ Promoting ──→ Active
                    │                                       │
                    └── Failed                              └── Destroying ──→ Destroyed
```

- **Requested**: Admin clicked "Provision" in Radar UI
- **Provisioning**: orbit-provisioner is creating the GCP VM
- **Ready**: VM exists and Jenkins is running, but not yet receiving traffic
- **Promoting**: Adding to reverse proxy routing
- **Active**: Live and receiving builds
- **Destroying**: VM is being torn down
- **Destroyed**: VM deleted, record kept for history

### SignalR — Real-Time Updates

Radar backend includes **SignalR hubs** for pushing real-time updates to the UI:

- Build status changes (started, step completed, failed)
- Server provisioning progress
- Notification broadcasts

The React client subscribes to these hubs so the dashboard updates live without polling. When a build step completes, the backend pushes a SignalR event, and the UI updates the build detail page instantly.

### Entity Framework Core Migrations

Database schema changes are managed through EF Core migrations in the `Migrations/` folder. During deployment:

1. The `efbundle` container runs first (before radar-backend starts)
2. It applies any pending migrations to SQL Server
3. If migration fails, deployment stops (forward-only — no automatic rollback)

This is managed by the `efbundle` Ansible role in orbit-delivery. The migration container is a standalone executable built from the radar-backend project with `dotnet ef migrations bundle`.

### Radar Client — The React Frontend

**Tech stack:** React 18, TypeScript, Vite 7.x (bundler), Redux Toolkit + Redux Observable (RxJS for async), Wouter (routing), React Bootstrap + SCSS. **1,144 TypeScript files.** Yarn 4 PnP (no `node_modules/`).

**Project structure:**
```
  radar-client/src/
  ├── redux/
  │   ├── slices/       26 Redux slices (one per domain)
  │   │   ├── build.ts, builds.ts, product.ts, vault.ts, ...
  │   ├── epics/        23 epic groups (RxJS-based side effects)
  │   │   ├── build.ts (14+ epics: fetchRecord, fetchCoverage, ...)
  │   ├── helpers/
  │   │   ├── requestFactory.ts   — builds AjaxRequest, attaches Bearer token
  │   │   └── ajaxEpicFactory.ts  — generic epic factory for GET/POST
  │   └── store/        Store config with epic middleware + localStorage persistence
  │
  ├── routes/           Route-level page components (organized by URL)
  │   ├── Home/         Landing page with product cards
  │   ├── Auth/         SignIn, SignOut, Callback, RequireAuth, SingleSignOn
  │   ├── Build/        Single build view (11 sub-tabs: Details, Coverage, Logs, ...)
  │   ├── Builds/       Build list for component+version
  │   ├── Product/      Product-scoped pages (Server, Jobs, Triggers, Vault, ...)
  │   ├── Launchpad/    Product/component/version browser
  │   ├── Admin/        Users, Permissions, Products, Servers, Configuration, ...
  │   └── App.tsx       Root component with Wouter router
  │
  ├── hooks/            usePageSize, usePermissions, useRouteParams, useSelector
  ├── utilities/        breadcrumbs, navigation, cookies, versionSort, ...
  ├── types/            Shared type definitions
  ├── test/             MSW handlers, epic testers, mock data
  └── styles/           SCSS + theme tokens
```

**Key routes:**

| Route | Page | Purpose |
|---|---|---|
| `/` | Home | Landing with product cards |
| `/Launchpad/Products` | Launchpad | Browse products → components → versions |
| `/Product/:name/Server` | Server | Jenkins server status for a product |
| `/Product/:name/Jobs` | Jobs | Build system jobs for a product |
| `/Product/:name/Vault` | Vault | Credential management (BYOC) |
| `/Product/:name/Builds/:comp/:ver` | Builds | Build list with filtering |
| `/Product/:name/Builds/:comp/:ver/:branch/:build` | Build | Single build detail (11 tabs) |
| `/Admin/Servers` | Servers | All Jenkins master VMs |
| `/Admin/Users` | Users | User management |
| `/Auth/SignIn` | SignIn | SSO login flow |

**API communication pattern (Redux Observable):**
Each page dispatches an action → an RxJS epic intercepts → builds request via `requestFactory` (attaches Bearer token from cookie) → fires `rxjs/ajax` call → dispatches fulfilled/rejected → Redux slice updates → React re-renders. 401 responses auto-dispatch `REAUTHENTICATE`.

```
  React Component          Redux Observable          RxJS ajax       radar-proxy     radar-backend
  ┌──────────────┐     ┌──────────────────┐      ┌──────────┐    ┌──────────┐    ┌──────────────┐
  │ onClick()    │────→│ dispatch(action) │─────→│ GET /api/ │───→│ nginx    │───→│ Controller   │
  │              │     │ epic intercepts  │      │ + Bearer  │    │ :443     │    │              │
  │ useSelector()│←────│ dispatch(        │←─────│ response  │←───│          │←───│ Service      │
  │ re-renders   │     │   fulfilled)     │      │ JSON      │    │          │    │ → EF Core    │
  └──────────────┘     └──────────────────┘      └──────────┘    └──────────┘    └──────────────┘
```

**Auth token storage:** `js-cookie` library stores the JWT in a cookie named `AuthToken`. Domain configured via `VITE_COOKIE_DOMAIN` env var. `requestFactory.ts` reads this cookie and attaches `Authorization: Bearer <token>` to every API request.

### Build Detail Page — What Users See at Each Milestone

The build detail page at `/Product/:name/Builds/:comp/:ver/:branch/:build` loads in two phases driven by the milestone state and the counts from `GetHighLevelBuildReport`.

**Phase 1 — High-level report (always loaded first):** A single GET to `Build/HighLevelBuildReport` returns a thin summary with count fields (`Promotions`, `Parameters`, `CodeCoverageScans`, `ProtexScans`, etc.). The page renders immediately from this.

**Phase 2 — Conditional tab data:** The `loadAllDataEpics` epic fires immediately on `FETCH_BUILD_FULFILLED` and conditionally dispatches secondary fetches based on the count fields:

```
report.data.Promotions > 0          → loads Milestone History tab
report.data.Parameters > 0          → loads Parameters tab
report.data.Upstream + Downstream>0 → loads Dependencies tab + graph
report.data.CodeCoverageScans > 0   → loads Coverage tab
report.data.ProtexScans > 0         → loads Protex tab
report.data.QwietAiScans > 0        → loads QwietAI tab
report.data.VerDirFailures != null  → loads VerDir tab
report.data.CoverityOutstandingDefects != null → loads Coverity tab
report.data.InterTestOpResult truthy → loads Interop tab
report.data.TestingResult truthy    → loads Tests tab
```

Tabs with no data (count = 0) are simply not shown — they don't appear in the tab bar. This is why a smoke build with no test results shows a different tab set than a product build with full coverage, Coverity, and Protex data.

**What the milestone dropdown shows:**
The UI reads from `GET /build/buildmilestones` which returns `MilestoneWithActions[]`. Each `MilestoneAction` has a `MinPromotionState` — the milestone dropdown only shows options whose `MinPromotionState <= current milestone`. The backend validates the transition via `CheckBuildMilestoneProgressionIsValid` (forward-only + one configured backward step via `CanRepeatMilestoneLevel`). On success, the slice optimistically updates `report.data.MileStone` locally without a re-fetch.

**Milestone states → what the build detail page shows:**

| Milestone | Page State | What's Visible |
|-----------|-----------|----------------|
| 0 (THROW-AWAY) | Discarded state badge | No tabs enabled; page shows "discarded" indicator |
| 5 (Build Started) | In-progress spinner | Stage timeline in Details tab fills in real-time via SignalR |
| 20 (BUILD PASSED) | Green badge | Full Details tab, BOM tab (if artifacts), AV Scan status; milestone form enabled |
| 100 (RTQA) | RTQA badge | All tabs available; "Ready to QA" displayed in header |
| 200 (BVT) | BVT badge | BVT-related test tabs highlighted |
| 420 (RC) | RC badge | RetainPermanently = 1 (build never garbage collected); RC ribbon on header |
| 500 (RTS) | RTS badge | Final QA signoff shown; milestone form shows only RTM as next option |
| 525 (RTM) | RTM badge | Final state; milestone form disabled (nothing to advance to) |

**Real-time updates via SignalR:**
While a build is at milestone 5 (in progress), the page subscribes to a SignalR hub. Stage transitions (`BuildStep` updates from pipeline-common) arrive as server-push events — the build step timeline updates without the user polling or refreshing. This is the only server-push path in the system; all other data comes from explicit user-triggered fetches.

For the full Redux slice structure, epic wiring, and `loadAllDataEpics` conditional chain, see **[18 — Radar UI](18-radar-ui.md)**.

### Build Record Lifecycle — Detailed API Calls

A complete build lifecycle as seen by Radar (exact endpoint calls from pipeline-common):

| Step | HTTP Method | Endpoint | Payload Summary | Groovy Step |
|---|---|---|---|---|
| Build start | POST | `/api/BuildRecord` | jobId, branch, buildVersion, triggerType | `radar.createBuildRecord()` |
| Node assigned | PUT | `/api/BuildRecord/{id}` | nodeLabel, nodeIP | `radar.updateBuildRecord()` |
| Stage start | POST | `/api/BuildStep` | buildRecordId, stepName, status='Started' | `radar.createBuildStep()` |
| Stage end | PUT | `/api/BuildStep/{id}` | status='Passed'/'Failed', duration | `radar.updateBuildStep()` |
| Artifact | POST | `/api/Bom` | buildRecordId, fileName, sha256, size, path | `radar.createBom()` |
| Signing | POST | `/api/Signing` | buildRecordId, artifact, certType, status | `radar.createSigning()` |
| AV scan | POST | `/api/AVScan` | buildRecordId, artifact, scanResult | `radar.createAVScan()` |
| Tests | POST | `/api/TestResult` | buildRecordId, passed, failed, skipped | `radar.createTestResult()` |
| Milestone | PUT | `/api/BuildMilestone` | buildRecordId, milestone (numeric) | `radar.advanceMilestone()` |
| Build end | PUT | `/api/BuildRecord/{id}` | status='Completed'/'Failed', duration | `radar.updateBuildRecord()` |

### Job Materialization — How Radar Creates Jenkins Jobs

When a product team creates a new BuildSystemJob in Radar, the system generates a Jenkins job configuration:

1. Team fills in: GitHub repo, Jenkinsfile path (`ScmScriptPath`), branch filter, build node label
2. Radar stores this as a `BuildSystemJob` entity
3. When the Jenkins master boots (or `configure.py` runs), it queries Radar: `GET /api/BuildSystemJob/GetByProductId`
4. For each job, it generates Jenkins XML configuration using templates + the Radar data
5. Jenkins creates/updates the multibranch pipeline job

**ScmScriptPath** is the critical field — it tells Jenkins where to find the Jenkinsfile:
- Example: `Jenkinsfile` (root of repo)
- Example: `ci/Build/Jenkinsfile` (nested path)
- This is resolved by Radar, not Jenkins — so `radar_resolve_jenkinsfile` (Radar MCP tool) can answer "which Jenkinsfile does this job use?" in milliseconds without crawling Jenkins.

### Known Architectural Characteristics

**Strengths:**
- Clean REST API with consistent patterns across all 36 controllers
- EF Core provides type-safe database access and migration management
- SignalR gives real-time dashboard updates without polling
- MassTransit abstracts away RabbitMQ complexity for provisioning messages
- Credential separation (metadata in SQL, values in AWS SM) follows defense-in-depth

**Known gaps and tech debt:**

| Issue | Impact | Severity |
|---|---|---|
| 10-year JWT expiration | Compromised tokens remain valid indefinitely | High |
| No audit logging for credential access | Can't track who read which secret when | High |
| No rate limiting on API | Misbehaving client can flood Radar | Medium |
| No API versioning | All clients must be updated simultaneously | Medium |
| No caching layer | Every API call hits the database | Medium |
| Forward-only migrations | Bad migration requires manual DB intervention | Medium |
| Single SQL Server instance | No read replicas, no failover | High |
| No secret rotation automation | Credentials are set once and never rotated | Medium |

### Design Decisions and Trade-offs

**Why ASP.NET Core + C#?**

Alternative: Node.js, Go, Java Spring Boot.

Orbit chose C# because:
- Strong typing and compile-time safety for a critical system-of-record
- Entity Framework Core provides migrations, LINQ queries, change tracking
- The Orbit development team has deep .NET expertise
- MassTransit (RabbitMQ abstraction) is a mature .NET library

Trade-off: Smaller hiring pool for C# compared to JS/Python. Heavier runtime than Go.

**Why SQL Server?**

Alternative: PostgreSQL (free), MongoDB (document store).

SQL Server was chosen because:
- Existing organizational licensing and expertise
- Strong EF Core support
- Relational model fits Radar's data well (products → components → jobs → builds)

Trade-off: License cost, harder to containerize than PostgreSQL. Single instance with no replicas.

**Why MassTransit + RabbitMQ instead of direct REST for provisioning?**

Alternative: POST to orbit-provisioner directly and poll for completion.

Message queue was chosen because:
- Provisioning takes 10-15 minutes — REST timeout would be problematic
- Decoupling: Radar doesn't need to know provisioner's address or health
- Retry semantics: if provisioner is down, messages queue up and get processed when it recovers

Trade-off: More infrastructure to maintain (RabbitMQ). Harder to debug than synchronous calls. Message ordering complexity.

**Why store credential values in AWS SM instead of the database?**

Alternative: Encrypted column in SQL Server.

AWS Secrets Manager was chosen because:
- Dedicated secrets service with IAM access control
- Encryption at rest with AWS KMS
- Audit trail via AWS CloudTrail
- Separation of concerns: DB admin can't access secrets

Trade-off: AWS dependency. Network call for every secret retrieval (slower than local DB read). Cost per secret.

---

## Quick Reference

### API Cheat Sheet by Use Case

| I want to... | Method | Endpoint |
|---|---|---|
| Look up a product by name | GET | `/api/Product/GetByShortName?shortName=<name>` |
| List all products | GET | `/api/Product` |
| Get jobs for a product | GET | `/api/BuildSystemJob/GetByProductId?productId=<id>` |
| Get recent builds for a job | GET | `/api/BuildRecord/GetByJobId?jobId=<id>` |
| Get build details | GET | `/api/BuildRecord/{id}` |
| Get build steps/stages | GET | `/api/BuildStep/GetByBuildRecordId?buildRecordId=<id>` |
| Get build artifacts (BOM) | GET | `/api/Bom/GetByBuildRecordId?buildRecordId=<id>` |
| Get credentials for a product | GET | `/api/Credential/GetByProductId?productId=<id>` |
| Retrieve a secret value | GET | `/api/Credential/GetSecret/{id}` |
| Get Jenkins server for product | GET | `/api/JenkinsServer/GetByProductId?productId=<id>` |
| Get milestone history | GET | `/api/BuildMilestone/GetByBuildRecordId?buildRecordId=<id>` |

### Entity Hierarchy

```
  Product (top-level)
  │
  ├── Server (0..1 active Jenkins master)
  │
  ├── ComponentConfig (template — UNIQUE(ShortName, ProductId))
  │   ├── BuildSystemJob (Jenkins job — owns ScmScriptPath, GithubInstance)
  │   └── Component (versioned instance — e.g. ComponentVersion="3.2")
  │       └── BuildRecord (one per build run; BuildRecordId is globally unique)
  │           ├── BuildResult: string — "IN_PROGRESS" / "SUCCESS" / "FAILURE"
  │           ├── BuildMilestone (FK → lookup table, NOT enum)
  │           │   levels: 5=Started, 20=Passed, 100=RTQA, 200=BVT, 420=RC, 500=RTS, 525=RTM
  │           ├── BuildStep[] (prebuild, compile, packaging, …)
  │           ├── Bom[] → OrbitDependency[] (artifact inventory + cross-build deps)
  │           ├── BuildNode[] → BuildSigning[] (per-file signing results)
  │           ├── BuildArtifactArtifactory (1:1 optional — Artifactory upload data)
  │           ├── BuildMilestonesRecord[] (milestone transition audit log)
  │           │   └── BuildMilestonesAction[] (actions fired per transition)
  │           └── WhitelistingStatus (FK lookup)
  │
  ├── CredentialConfig[] (string PK — metadata only; values in AWS SM)
  └── User[] (IsServiceAccount bool; service accounts get 10-year JWT)
```

> For full field lists and design rationale see **[16 — Radar Data Model](16-radar-data-model.md)**.

### Key Files

| File | Purpose |
|---|---|
| `repos/radar-backend/Controllers/` | 36 REST API controllers |
| `repos/radar-backend/Services/` | Business logic layer |
| `repos/radar-backend/Models/` | EF Core entity models |
| `repos/radar-backend/Dto/` | API request/response shapes |
| `repos/radar-backend/Consumers/` | RabbitMQ message handlers |
| `repos/radar-backend/Hubs/` | SignalR real-time hubs |
| `repos/radar-backend/Migrations/` | Database schema evolution |
| `repos/radar-client/src/redux/epics/` | RxJS Observable side effects (API calls via `rxjs/ajax`) |
| `repos/radar-client/src/redux/slices/` | Redux state slices |
| `repos/radar-client/src/pages/` | Route-level page components |

### Glossary (terms introduced in this ticket)

| Term | Meaning |
|---|---|
| **Radar** | Orbit's system-of-record — tracks products, builds, credentials, servers, and users |
| **BuildRecord** | A single build execution record in Radar, identified by a numeric ID |
| **BuildStep** | One stage within a build (prebuild, compile, packaging, etc.) |
| **BuildMilestone** | A promotion gate level (RTQA=100, BVT=200, RC=420, RTS=500, RTM=525) |
| **BomRecord** | A Bill of Materials entry — one artifact produced by a build |
| **ComponentConfig** | A specific build configuration for a component (OS + architecture + settings) |
| **BuildSystemJob** | A Jenkins job definition stored in Radar, linked to a Jenkinsfile and GitHub repo |
| **ScmScriptPath** | The path to the Jenkinsfile within a GitHub repository |
| **BYOC** | Bring Your Own Credentials — teams add their own secrets via the Radar UI |
| **MassTransit** | .NET library that abstracts RabbitMQ messaging |
| **SignalR** | ASP.NET Core library for WebSocket-based real-time push notifications |
| **efbundle** | Standalone migration runner that applies EF Core database changes |
| **RTQA / RTS / RTM** | Ready To QA / Ready To Support / Ready To Market — milestone names |

---

*Next: [07 — Complete Build Lifecycle](07-build-lifecycle-e2e.md) — The end-to-end journey from code push to signed, scanned, delivered artifact.*
