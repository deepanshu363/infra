# Ticket 9: Credentials & Security — How Secrets Stay Secret

> **Prerequisites**: [00-foundations](00-foundations.md) (secrets management basics), [01-orbit-overview](01-orbit-overview.md) (platform components), [06-radar-backend](06-radar-backend.md) (Radar API), [08-pipeline-common](08-pipeline-common.md) (how pipeline steps consume credentials)

---

## Layer 1 — The Hotel Safe Deposit System

### What Problem Does This Solve?

Orbit runs 100+ product teams' builds. Each build needs passwords, API keys, SSH keys, and signing certificates. But:

- Team A's Artifactory password must **never** be visible to Team B
- A build running on a temporary VM must be able to use secrets — but the VM is destroyed after the build
- If one password expires, it should be easy to rotate without touching Jenkins or restarting anything
- Infrastructure passwords (LDAP, Kubernetes, AWS) need to work everywhere without being scattered across 100 Jenkins instances

### The Analogy: Hotel Safe Deposit Boxes

Imagine a hotel chain (Orbit) with 100 rooms (product teams).

**Each guest gets their own safe deposit box** (Radar Vault per product) in a high-security underground vault (AWS Secrets Manager). The guest controls what goes in the box — room keys, jewelry, passports — and can replace items at any time. The hotel front desk (Radar) keeps a card index of which box belongs to whom, but never sees the contents.

**The hotel also has a master safe** containing building-wide keys: the elevator override key, the fire alarm code, the HVAC system password. These are managed by the hotel's maintenance crew (the Orbit team) and are copied into each room's utility panel (Jenkins instance) when a room is prepared.

When a guest needs something from their safe deposit box during checkout (build time):
1. They ask the front desk (Jenkins credential resolver)
2. The front desk checks their identity (product ID scoping)
3. The front desk retrieves the item from the vault (AWS Secrets Manager API call)
4. The item is handed over in a sealed envelope (environment variable, masked in logs)
5. After checkout, the envelope is destroyed (environment variables cleared)

**The key design choice:** The hotel has **no copy** of guest valuables. If a guest loses their safe deposit box key, they must get a new one — the hotel can't help. This is by design: fewer copies of secrets = fewer ways to leak them.

---

## Layer 2 — Architecture and Flows

### The Two Scopes of Secrets

Every secret in Orbit falls into one of two categories:

```
┌─────────────────────────────────────────────────────────────┐
│                     ORBIT SECRETS                           │
│                                                             │
│  ┌──────────────────────┐  ┌─────────────────────────────┐  │
│  │  ORBIT-OWNED (Scope B)│  │  TEAM-OWNED / BYOC (Scope A)│  │
│  │                      │  │                             │  │
│  │  Managed by Orbit    │  │  Managed by each team       │  │
│  │  team centrally      │  │  independently              │  │
│  │                      │  │                             │  │
│  │  Examples:           │  │  Examples:                  │  │
│  │  • AWS access keys   │  │  • ghe_trellix_ssh          │  │
│  │  • LDAP bind creds   │  │  • git_trellix_cred         │  │
│  │  • K8s bearer token  │  │  • artifactory_trellix_cred │  │
│  │  • Signing service   │  │  • shiftleft_token          │  │
│  │  • CDA credentials   │  │                             │  │
│  │  • GCP service acct  │  │                             │  │
│  │                      │  │                             │  │
│  │  Stored in:          │  │  Stored in:                 │  │
│  │  orbit-provisioner   │  │  Radar Vault (AWS SM)       │  │
│  │  appsettings.json    │  │  per-product namespace      │  │
│  │                      │  │                             │  │
│  │  Delivered via:      │  │  Delivered via:             │  │
│  │  payload.json → VM   │  │  Jenkins credential provider│  │
│  │  at provision time   │  │  at build time (live call)  │  │
│  └──────────────────────┘  └─────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

### How Radar Vault Works

The "Vault" tab in each product's Radar UI page is a thin wrapper around AWS Secrets Manager:

```mermaid
sequenceDiagram
    participant Team as Product Team
    participant UI as Radar UI
    participant API as Radar Backend
    participant DB as MSSQL
    participant SM as AWS Secrets Manager

    Team->>UI: Create credential "artifactory_trellix_cred"
    UI->>API: POST /Credential/Create
    API->>DB: Store metadata (id, type, description, username)
    Note over DB: Secret VALUE is NOT stored here
    API->>SM: AwsSecretService.Create()
    Note over SM: Stored as: prod/123/artifactory_trellix_cred
    SM-->>API: OK
    API-->>UI: Credential created

    Note over Team,SM: Later, during a build...

    participant JK as Jenkins Master
    participant Node as Build Node

    JK->>SM: withCredentials lookup via credential provider
    Note over JK,SM: AWS SM key = {env}/{productId}/{credentialId}
    SM-->>JK: Secret value
    JK->>Node: Inject as masked environment variable
    Node->>Node: Build uses the credential
    Note over Node: Variable cleared after withCredentials block
```

**AWS Secrets Manager naming convention:** `{RadarEnvironment}/{ProductId}/{CredentialId}`

Example: `prod/123/artifactory_trellix_cred`

**AWS SM tags** carry Jenkins integration metadata:
- `orbit:product:id` → scoping filter
- `jenkins:credentials:type` → `usernamePassword` | `sshUserPrivateKey` | `string`
- `jenkins:credentials:username` → username (for username+password types)

**Critical design choice:** Radar does NOT cache secrets locally. Every credential read = a live call to AWS SM. This means:
- Secrets are always fresh (no stale cache after rotation)
- AWS SM outage = builds block (no fallback path)
- Rotation takes effect immediately (no restart needed)

### How Orbit-Owned Secrets Reach Jenkins

When orbit-provisioner stands up or reconfigures a Jenkins master VM:

```mermaid
sequenceDiagram
    participant Radar as Radar
    participant OP as orbit-provisioner
    participant AS as appsettings.json
    participant VM as Jenkins VM
    participant CP as configure.py

    Radar->>OP: AMQP: "Configure Jenkins for product X"
    OP->>AS: Read infrastructure credentials
    OP->>OP: Build ConfigurationSshPayload JSON
    OP->>VM: SCP payload.json (chmod 600)
    OP->>VM: SSH: run /home/orbit/configure.py payload.json
    CP->>CP: Parse payload.json
    CP->>CP: Seed Jenkins via JCasC (env vars + built-in cred store)
    Note over VM: payload.json remains on disk (security gap!)
```

### The Seven Credential Types

| Type | Jenkins Resolution | Example Credential IDs |
|---|---|---|
| **Username + Password** | `withCredentials([usernamePassword(...)])` | `artifactory_trellix_cred`, `git_trellix_cred`, `bmpm_cred`, `cda_cred` |
| **SSH Private Key** | `withCredentials([sshUserPrivateKey(...)])` | `ghe_trellix_ssh`, `orbit_node_ssh` |
| **Secret Text** | `withCredentials([string(...)])` | `shiftleft_token`, `orbit_radar_cred` |
| **Certificate** | File-based injection | Signing certificates |
| **AWS Credentials** | Environment variables | `AwsAccessKey` / `AwsSecretKey` |
| **Azure Credentials** | Environment variables | (available but rarely used) |
| **File** | `withCredentials([file(...)])` | Binary blobs, keystores |

### End-to-End Credential Flow — Worked Example

The most-rotated credential in Orbit is `artifactory_trellix_cred` (JFrog enforces annual token expiry). Tracing it end-to-end shows how every piece connects:

```
Step 1: JFrog sends 30-day expiry warning email
     ↓
Step 2: Team generates new token in JFrog UI
     ↓
Step 3: Team updates Radar Vault → Radar stores in AWS SM
     ↓
Step 4: Next build runs → Jenkins resolves credential
     ↓
Step 5: withCredentials injects ARTIFACTORY_USERNAME + ARTIFACTORY_PASSWORD
     ↓
Step 6: orbit-pypeline reads env vars → authenticates to Artifactory
     ↓
Step 7: Artifacts uploaded successfully with new token
```

**If the team forgets to rotate:** builds fail with `401 Unauthorized` on artifact upload — the most common credential failure mode.

---

## Layer 3 — Deep Implementation Details

### The CredentialStore — Centralized Credential ID Registry

All credential IDs used by pipeline-common are centralized in a single file: `src/com/mcafee/orbit/Credentials/CredentialStore.groovy`. This is an enum-like final class with static string constants:

| Constant | Credential ID | Used By |
|---|---|---|
| `BMPM_CRED` | `bmpm_cred` | `ecm.groovy` — eCM/BuildMaster network shares |
| `ART_INTEL_CRED` | `art_intel_cred` | Artifactory Intelligence (internal) |
| `ARTIFACTORY_TRELLIX_CRED` | `artifactory_trellix_cred` | `artifacts.groovy` — all Artifactory operations |
| `ECM_LOCAL_CRED` | `ecm_local_cred` | `ecm.groovy` — local eCM access |
| `ORBIT_RADAR_CRED` | `orbit_radar_cred` | `request.groovy` — every Radar API call |
| `ARTIFACTORY_API_TOKEN` | `artifactory_api_token` | Artifactory alternative auth |
| `CDA_CRED` | `cda_cred` | CDA API access |
| `TRELLIX_SIGNING_SERVER` | `trellix_signing_server` | `signing.groovy` — signing service auth |
| `SIGNING_SERVICE_CREDENTIAL` | `signing_service_credential` | Signing service alternative |
| `ORBIT_NODE_PUBLIC_SSH` | `orbit_node_public_ssh` | Public SSH key for build nodes |
| `ORBIT_NODE_SSH` | `orbit_node_ssh` | Private SSH key for build node connections |

**Why centralize?** Without this, credential IDs would be scattered across 54 vars/ files as magic strings. A rename or rotation would require finding every hardcoded reference. With CredentialStore, you change one file.

### How `withCredentials` Actually Works in Pipeline-Common

When pipeline-common code needs a credential, the pattern is always:

```groovy
withCredentials([usernamePassword(
    credentialsId: CredentialStore.ARTIFACTORY_TRELLIX_CRED,
    usernameVariable: 'ARTIFACTORY_USERNAME',
    passwordVariable: 'ARTIFACTORY_PASSWORD'
)]) {
    // Inside this block, env.ARTIFACTORY_USERNAME and env.ARTIFACTORY_PASSWORD exist
    // Jenkins masks these values in console output (shows *****)
    sh "curl -u $ARTIFACTORY_USERNAME:$ARTIFACTORY_PASSWORD https://..."
}
// Outside this block, the variables no longer exist
```

**The credential provider stack** (in resolution order):
1. Jenkins built-in credential store (seeded by `configure.py` via JCasC at first boot)
2. AWS Secrets Manager credential provider plugin (reads from `{env}/{productId}/...`)
3. Product-scoped lookup based on the Jenkins instance's product ID

**Important:** The AWS SM credential provider plugin is inferred from the AWS SM tagging scheme (`jenkins:credentials:type`, `jenkins:credentials:username`). The exact plugin name isn't confirmed in our local repos — it's baked into the Jenkins golden image.

### How `request.groovy` Handles Radar Auth

Every Radar API call goes through `request.groovy`, which uses `orbit_radar_cred` (a 10-year JWT):

```groovy
// Simplified flow in request.groovy
def call(Map options) {
    withCredentials([string(credentialsId: CredentialStore.ORBIT_RADAR_CRED,
                           variable: 'RADAR_TOKEN')]) {
        // Write request JSON to file
        def requestFile = "${WORKSPACE}/.orbit/http-${randomId}-request.json"
        writeJSON(file: requestFile, json: [
            url: options.url,
            method: options.method,
            headers: [Authorization: "Bearer ${RADAR_TOKEN}"],
            body: options.body
        ])
        
        // Delegate to pypeline CLI
        pypeline.executeOnNode("orbit http -i ${requestFile} -o ${responseFile}")
        
        // Read and return response
        return readJSON(file: responseFile)
    }
}
```

**Two execution lanes** (inherited from pypeline.groovy):
- `master: false` (default) — runs on the build node. Used during the build itself.
- `master: true` — runs on the Jenkins controller. Used during provisioning (before a build node exists). Uses `new File()` I/O instead of workspace files.

### The Service Account Census

Orbit has three categories of service accounts — the naming is deliberately similar and easily confused:

#### Orbit-Managed Accounts (centrally controlled)

| Account | System | Purpose | Credential Type | Where Stored | Lifetime |
|---|---|---|---|---|---|
| `svc-ghe-orbit-build` | GHE | Git tagging on team repos during release | SSH key + PAT | Orbit's separate Vault scope | Until rotated |
| `svcacct-orbit-build` | Radar | "Orbit build pipeline" identity for posting BuildMilestone events | JWT (10-year) | Jenkins `orbit_radar_cred` | 10 years |
| `svc-orbit-radar` | Radar (S2S) | orbit-provisioner → Radar callbacks | Username + password | orbit-provisioner appsettings | Until rotated |
| `<gcp-sa>@svc-orbit-*.iam` | GCP Compute | Provision/manage Jenkins VMs | GCP SA JSON key or Workload Identity | orbit-provisioner runtime | Per environment |
| `<radar-aws-sa>` | AWS SM | Read/write Vault entries | AWS access key + secret | radar-backend appsettings | Per org rotation cadence |
| `guest` → (prod: real account) | RabbitMQ | Provision/Configure/Destroy queues | Basic auth | orbit-provisioner appsettings | Indefinite |
| `<ldap-bind>` | Trellix LDAP/AD | Jenkins LDAP auth setup | Username + password | orbit-provisioner appsettings | Indefinite |
| `<signing-svc>` | Signing services | Code signing | Shared secret / API token | orbit-provisioner appsettings | Until rotated |
| `<k8s-sa>` | GCP K8s cluster | K8s API access | Bearer token | orbit-provisioner appsettings | Until rotated |
| `<jcasc-reloader>` | Jenkins (per-instance) | Trigger JCasC reload | API token | orbit-provisioner appsettings | Indefinite |
| `<bmpm-share>` | BuildMaster shares | Map network drives during builds | Username + password | orbit-provisioner appsettings | Indefinite |

#### Team-Managed Accounts (BYOC — Bring Your Own Credentials)

| Account Pattern | System | Owner | Notes |
|---|---|---|---|
| `svc-ghe-<team>@trellix.com` | GHE | Product team | Team admin creates; team owns SSH key + PAT |
| `svc-artifactory-<team>` | Trellix Artifactory | Product team | Annual JFrog token rotation required |
| `<team>_ci_token` | Qwiet AI | Product team | Requested via Google form |

#### Validation / External

| Account | System | Used By |
|---|---|---|
| `svc-pdsval-test` | Jenkins API | QA validation (Deepanshu's `jenkins-job` skill). Token in `$env:JENKINS_TOKEN` |

### The BYOC Model — Why IT Keeps No Records

**The design philosophy:** Each team owns their own service accounts and credentials. Orbit's IT team has **zero record** of which team owns which account. This is intentional:

- **Security:** Fewer people with access to credentials = fewer leak vectors
- **Autonomy:** Teams can rotate credentials on their own schedule without waiting for IT
- **Blast radius:** One team's compromised credential doesn't affect other teams

**The trade-offs of this design:**

| Benefit | Cost |
|---|---|
| Teams rotate independently | No central inventory — if an employee leaves, only their team knows the accounts exist |
| Fewer copies of secrets | Lost PAT or SSH key cannot be recovered — must regenerate |
| Fast onboarding (self-service) | No expiry tracking or rotation reminders from the platform |
| Small blast radius per team | Annual JFrog rotation is a calendar discipline, not a tool feature |
| Simple architecture | Periodic team-level audit required (but rarely done) |

### BYOC Onboarding Checklist (New Team)

1. **Create GHE service account**: `svc-ghe-<team>@trellix.com` in `github.trellix.com`. Grant collaborator access on team repos.
2. **Generate SSH key**: `ssh-keygen -t ed25519 -C svc-ghe-<team>@trellix.com`. Upload public key to GHE.
3. **Generate GHE PAT**: Settings → Developer settings → Personal access tokens (classic). Scopes: `repo`, `project`. No expiration if policy permits.
4. **Generate Artifactory token**: Log into `artifactory.trellix.com` as service account → User Profile → Generate Identity Token. **Set a calendar reminder for 11 months.**
5. **Request Qwiet CI token** (if using SAST): Submit Google form, name it `<team>_ci_token`.
6. **Populate Radar Vault** (UI → Product → Vault → Create):
   - `ghe_trellix_ssh` (type: SSH user private key)
   - `git_trellix_cred` (type: username+password, password = PAT)
   - `artifactory_trellix_cred` (type: username+password, password = JFrog token)
   - `shiftleft_token` (type: string)
7. **Grant Orbit's git-tag service account**: Add Okta group `grp-ud-gh_orbit-svcacct_write` or user `svc-ghe-orbit-build` to repos.
8. **Verify**: Trigger a build; check that artifact upload succeeds.

### payload.json — What orbit-provisioner Ships to Each Jenkins VM

When orbit-provisioner provisions or reconfigures a Jenkins server, it builds a JSON payload containing all Orbit-owned secrets:

```json
{
  "action": "CONFIGURE",
  "orbit_environment": "prod",
  "ip_address": "10.x.x.x",
  "product_id": 123,
  "product_name": "example-product",
  "vm_size": "n2-standard-4",
  "secrets": {
    "AWS_ACCESS_KEY": "...",
    "AWS_SECRET_KEY": "...",
    "CDA_USERNAME": "...",
    "CDA_PASSWORD": "...",
    "JCASC_RELOAD_TOKEN": "...",
    "RADAR_TOKEN": "...",
    "LDAP_BIND_USERNAME": "...",
    "LDAP_BIND_PASSWORD": "...",
    "KUBERNETES_TOKEN": "...",
    "SIGNING_SERVICE_SECRET": "...",
    "PYPELINE_ARTIFACTORY_TOKEN": "...",
    "BMPM_SERVICE_ACC_USERNAME": "...",
    "BMPM_SERVICE_ACC_PASSWORD": "..."
  }
}
```

**What's in payload.json:** Only Orbit-owned infrastructure secrets.

**What's NOT in payload.json:** Team-owned BYOC credentials (`ghe_trellix_ssh`, `artifactory_trellix_cred`, etc.) — those are resolved on demand from AWS SM at build time.

**Delivery:** SCP with `chmod 600` → runs `configure.py payload.json` → configure.py seeds Jenkins via JCasC.

### The Credential Type Taxonomy

| Type | Examples | Issuer | Lifetime | Where Stored | Risk |
|---|---|---|---|---|---|
| **Long-lived JWT** | `orbit_radar_cred` | Radar `IssueToken` console app | **10 years** (`nonExpiring=true`) | Radar Vault + AWS SM → Jenkins env | **HIGH** — a single token compromises all Radar API access for a product |
| **Short JWT (interactive)** | UI session token | `POST /Membership/Authenticate` | ~30 min | Browser cookie `AuthToken` | LOW — short-lived, scoped to one user |
| **SSH key** | `ghe_trellix_ssh`, `orbit_node_ssh` | Team generates (`ssh-keygen -t ed25519`) | Until rotated | Vault (private key); GHE (public key) | MEDIUM — long-lived, but scoped |
| **API token / PAT** | `git_trellix_cred`, `artifactory_trellix_cred` | Generated in target system (GHE, JFrog) | JFrog: ~1yr; GHE: no expiry | Radar Vault | MEDIUM — JFrog has forced rotation; GHE does not |
| **Basic auth** | `CDA_USERNAME`/`CDA_PASSWORD`, LDAP creds | CDA / LDAP admins | Long-lived | orbit-provisioner appsettings → payload.json | MEDIUM — on disk in payload.json |
| **AWS access keys** | `AwsAccessKey`/`AwsSecretKey` | AWS IAM | Long-lived (org rotation) | Service appsettings | HIGH — controls Secrets Manager access |
| **GCP service account** | orbit-provisioner GCP SA | GCP IAM | Long-lived | Runtime (possibly Workload Identity) | HIGH — controls VM provisioning |
| **K8s bearer token** | `KubernetesToken` | K8s cluster admin | Per token | orbit-provisioner appsettings | MEDIUM — scoped to cluster API |

### Per-Environment Isolation

| Environment | Radar URL | AWS SM Prefix | Isolation |
|---|---|---|---|
| **DEV** | `radar-dev.orbit.corp.entsec.com` | `dev/<productId>/<key>` | Separate Radar instance, separate AWS SM scope |
| **QA** | `radar-qa.orbit.corp.entsec.com` | `qa/<productId>/<key>` | Separate Radar instance, separate AWS SM scope |
| **PROD** | `radar.orbit.corp.entsec.com` | `prod/<productId>/<key>` | Separate Radar instance, separate AWS SM scope |

**A token issued for DEV does NOT authenticate to PROD.** They're separate Radar instances with separate AWS SM scopes. Cross-environment credential rotation requires updating each environment's Vault independently.

The `RADAR_ACCOUNT` env var (`USER` vs `SERVICE`) pivots the auth flow — interactive vs service-account — but the credential value is still environment-locked.

### Code Signing Security

Code signing is the most security-sensitive operation in any build. Here's how it works in Orbit:

```mermaid
sequenceDiagram
    participant JF as Jenkinsfile
    participant SG as signing.groovy
    participant RD as Radar
    participant PP as pypeline.signing()
    participant SS as Signing Server

    JF->>SG: signing(type:'sha2', customCert:'skyhigh', files:[...])
    SG->>RD: getSigningConfiguration(type, config, cert)
    RD-->>SG: {certName, serverUrl, signingType}
    SG->>PP: pypeline.signing(cert, type, files, removeExisting)
    PP->>SS: orbit signing sign-file (via signing server URL)
    SS-->>PP: Signed binaries
    PP-->>SG: Success
    SG->>RD: addBuildSigningInRadar({cert, type, result})
    RD-->>SG: Recorded
```

**Certificate configurations:** `current` / `previous` / `next` / `test`
Teams rotate certificates without Jenkinsfile changes — they just update which configuration is "current" in Radar.

**Per-platform signing types:**
- **Windows:** `sha2`, `sha2_cs` (cross-signed), `ev_sign`, `hlk_sign`
- **macOS:** `mac` (includes notarization as a separate step)
- **Linux:** `linux_kernel`, `rpm`, `deb`, `elf`
- **Cross-platform:** `jar`, `android`

### Known Security Gaps

These are documented issues that represent technical debt or risk:

| Gap | Risk Level | Impact | Mitigation |
|---|---|---|---|
| **10-year JWT tokens** | HIGH | A leaked `orbit_radar_cred` grants Radar API access for a decade | Should be hours, not years. `IssueToken` console app passes `nonExpiring=true` |
| **payload.json not shredded** | MEDIUM | Long-lived infra secrets persist on Jenkins VM disks | `configure.py` doesn't delete `payload.json` after use. File sits on disk indefinitely with `chmod 600` |
| **No credential access audit logging** | MEDIUM | No record of which builds read which credentials | AWS SM has CloudTrail logs, but they're not correlated to builds |
| **No secret scanning in pipelines** | LOW | A team could accidentally echo a credential in a `sh` step | Jenkins masks `withCredentials` values, but not if the team hardcodes a secret |
| **RabbitMQ `guest:guest` in dev** | LOW | Default credentials for message queue | Only in dev; prod presumably uses a real account (unconfirmed) |
| **No rotation automation** | MEDIUM | All rotation is manual, calendar-based | JFrog sends 30-day warnings; everything else relies on team discipline |
| **No credential escrow** | LOW | Lost PAT/SSH key cannot be recovered | By design — but means a departed employee can leave a team locked out |
| **Static JVM-wide config cache** | LOW | `config.Cache.values` is shared across all builds on same Jenkins master | Not a credential leak, but config values persist until Jenkins restart |

### Rotation Cheat Sheet

| Credential | Expiry Signal | Recovery Steps |
|---|---|---|
| `ghe_trellix_ssh` | `Permission denied (publickey)` on clone/push | Regenerate key → upload new public to GHE → update Vault |
| `git_trellix_cred` | `401 Unauthorized` on PR/branch fetch | Regenerate PAT in GHE → update Vault |
| `artifactory_trellix_cred` | `401`/`403` on Artifactory PUT; 30-day pre-expiry email | **Regenerate BEFORE expiry** — no grace period. Re-issue Identity Token in JFrog → update Vault |
| `shiftleft_token` | Qwiet scan fails 401/403 | Regenerate in Qwiet → update Vault |
| `orbit_radar_cred` | Unlikely (10-year token) but if revoked: all Radar calls fail | Re-issue via `IssueToken` console app → update Vault |
| GHE service account deleted | Everything GHE-related breaks for that team | Create new GHE service account → generate fresh SSH+PAT → update Vault |

---

## The Complete Credential Lifecycle Diagram

```mermaid
flowchart TB
    subgraph Creation ["Secret Creation"]
        UI[Radar UI: Vault tab]
        API[Radar Backend: CredentialController]
        DB[(MSSQL: metadata only)]
        SM[(AWS Secrets Manager: actual value)]
        
        UI -->|POST /Credential/Create| API
        API -->|Metadata| DB
        API -->|Secret value| SM
    end
    
    subgraph Storage ["Storage & Scoping"]
        SM_KEY["AWS SM Key: {env}/{productId}/{credId}"]
        SM_TAGS["AWS SM Tags:\norbit:product:id\njenkins:credentials:type"]
        
        SM --> SM_KEY
        SM --> SM_TAGS
    end
    
    subgraph Resolution ["Build-Time Resolution"]
        JK[Jenkins Master]
        CP_PLUGIN[Credential Provider Plugin]
        WC[withCredentials block]
        ENV["Env vars (masked)"]
        
        JK -->|Credential lookup| CP_PLUGIN
        CP_PLUGIN -->|AWS SM API| SM
        CP_PLUGIN -->|Inject| WC
        WC -->|Set| ENV
    end
    
    subgraph Usage ["Runtime Usage"]
        PC[pipeline-common step]
        PP[pypeline CLI]
        EXT["External system\n(Artifactory, Radar, GHE, etc.)"]
        
        ENV -->|Read| PC
        PC -->|Pass| PP
        PP -->|Authenticate| EXT
    end
    
    subgraph Cleanup ["Cleanup"]
        CLR["Variables cleared\n(end of withCredentials block)"]
        MASK["Console output masked\n(shows *****)"]
        
        WC -->|Block ends| CLR
        WC -->|Log filter| MASK
    end
    
    style SM fill:#d32f2f,color:#fff
    style ENV fill:#f57f17,color:#fff
    style CLR fill:#388e3c,color:#fff
```

---

## Cross-References

- **How credentials get used during a build**: [07-build-lifecycle-e2e](07-build-lifecycle-e2e.md)
- **The pipeline steps that consume credentials**: [08-pipeline-common](08-pipeline-common.md)
- **Radar's Credential API**: [06-radar-backend](06-radar-backend.md)
- **Jenkins instances where credentials are resolved**: [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md)
- **How orbit-provisioner delivers payload.json**: [03-build-node-provisioning](03-build-node-provisioning.md)
- **How Orbit deploys itself (where infra secrets live)**: [10-self-deployment](10-self-deployment.md) (next)
