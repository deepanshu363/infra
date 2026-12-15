# Orbit Credentials, Vault, Service Accounts, BYOC

**Source of truth**: derived from reading `repos/radar-backend/Aws/`, `radar-backend/Controllers/CredentialController.cs`, `repos/orbit-provisioner/Provisioner/{Libraries/impl/Ssh.cs, Models/ConfigurationSecretsPayload.cs, GCP/GcpProvisioner.cs}`, `repos/orbit-pypeline/orbit_pypeline/lib/radar/common/auth.py`, and the Confluence "Managing Credentials for Orbit" page (id 658848941). Where the source code didn't confirm something, I've marked it `(inferred)`.

**How to update**: When a credential ID changes, when a new service account joins the ecosystem, or when the rotation cadence changes, edit the relevant section. Don't try to enumerate every team's per-product BYOC creds — record the pattern.

Cross-refs: [[orbit-architecture#credentials-model-radar-vault]] for the high-level table; [[radar-api#identity--credentials]] for the Credential controller API; [[orbit-lifecycle]] for how credentials get used during a build.

---

## The Vault — what it actually is

The "Vault" tab in the Radar UI per product is a thin wrapper around **AWS Secrets Manager**. When a team creates a credential via Vault:

1. **Metadata** lands in MSSQL — `CredentialConfig` table (id, type, description, username, optional flag). Values are NOT stored here.
2. **Secret value** is pushed to AWS Secrets Manager via [`AwsSecretService.Create()`](../../repos/radar-backend/RadarBackend/Aws/impl/AwsSecretService.cs).
3. **AWS SM naming**: `{RadarEnvironment}/{ProductId}/{CredentialId}` — e.g. `prod/123/artifactory_trellix_cred`.
4. **AWS SM tags** carry the Jenkins integration metadata:
   - `orbit:product:id` → product filter
   - `jenkins:credentials:type` → `usernamePassword` | `sshUserPrivateKey` | `string` | `file` (`file` added by PDSBUIL-3272, radar-backend #910, 2026-08-27: raw bytes stored as AWS SM `SecretBinary`, client sends base64. Used by `trustedCerts.embed`'s `certCredentialId`)
   - `jenkins:credentials:username` → username (for username+password creds)
5. **Encryption** is AWS SM default (KMS-managed). Radar's IAM access uses `AwsAccessKey`/`AwsSecretKey` from its `appsettings.json`.

**Important**: Radar does **not cache** secrets locally. Every credential read = a live call to AWS SM. AWS SM outage = builds block. No fallback path.

---

## The two scopes of secrets

Orbit secrets fall into one of two storage scopes — confusingly both are sometimes called "the Vault":

### A) Team-owned secrets (BYOC) — in **Radar Vault** (AWS SM)
Per-product. Visible only to that product's team. IT has **no copy**. Examples:
- `ghe_trellix_ssh` — GHE SSH key
- `git_trellix_cred` — GHE PAT
- `artifactory_trellix_cred` — JFrog token (annual rotation)
- `shiftleft_token` — Qwiet AI CI token

### B) Orbit-owned secrets — in **orbit-provisioner `appsettings.json`** + AWS Secrets Manager (separate scope)
Cross-cutting infra credentials shared across all products. Managed by the Orbit team. Examples:
- `AwsAccessKey`/`AwsSecretKey` — orbit-provisioner's AWS access
- `LdapBindUsername`/`LdapBindPassword` — LDAP for Jenkins-server auth setup
- `KubernetesToken` — K8s API for cluster operations
- `JcascReloadToken` — Jenkins config-as-code reload trigger
- `SigningServiceSecret` — fastsigningsvr access
- `CdaUsername`/`CdaPassword` — CDA API
- `PypelineArtifactoryToken` — pip install of orbit-pypeline from Trellix Artifactory
- `BmpmServiceAccUsername`/`Password` — BuildMaster/PackageMaster network shares
- `OrbitServiceAccountName`/`Password` — `svc-orbit-radar` internal Radar auth
- `ServiceAccountEmail` — GCP service account for Compute provisioning

When orbit-provisioner stands up a fresh Jenkins server (see [[orbit-architecture#orbit-provisioner—what-it-actually-does]]), it bundles (B) into `payload.json`, SCPs it to the VM, and runs `/home/orbit/configure.py` which seeds Jenkins via JCasc.

---

## End-to-end credential flow — worked example: `artifactory_trellix_cred`

This is the most-rotated credential (annual JFrog policy). Tracing it end-to-end is the easiest way to understand how Vault → Jenkins → orbit-pypeline → Artifactory hangs together.

| Step | Actor | Action |
|---|---|---|
| 1. Token expiry approaching | Team | JFrog emits a 30-day expiry warning email |
| 2. Generate new token | Team | Log into `artifactory.trellix.com` as the team's service account → User Profile → Generate Identity Token; copy the new value |
| 3. Update Vault | Team | Radar UI → Product → Vault → edit `artifactory_trellix_cred` → paste new password → Save |
| 4. radar-backend stores | Radar | `CredentialController.Update()` → `CredentialConfigService.Update()` writes metadata to MSSQL, pushes secret value to AWS SM `prod/<productId>/artifactory_trellix_cred` (with tags) |
| 5. Jenkins instance picks up new value | Jenkins | Jenkins' custom credential provider (likely a plugin reading from AWS SM via the tags) sees the updated value on next resolution. **No restart needed.** |
| 6. Build runs | Jenkinsfile | `withCredentials([usernamePassword(credentialsId: 'artifactory_trellix_cred', usernameVariable: 'U', passwordVariable: 'P')]) { ... }` — Jenkins injects the cred as env vars in the build step |
| 7. orbit-pypeline reads | orbit-pypeline | `ARTIFACTORY_USERNAME_<INSTANCE>` and `ARTIFACTORY_PASSWORD_<INSTANCE>` env vars consumed by `lib/artifactory/artifactory_credentials.py` |
| 8. Artifactory accepts | Artifactory | `PUT artifactory.trellix.com/<repo>/...` with `Authorization: Basic <base64(user:newtoken)>` |

**If the team forgets step 2-3**: builds 401 silently on upload — see [[failure-modes]] and [[orbit-lifecycle#known-gotchas]].

---

## Credential type taxonomy

| Type | Examples | Issuer | Lifetime | Storage | Jenkins resolution |
|---|---|---|---|---|---|
| **Long-lived JWT** | `orbit_radar_cred`, `RADAR_TOKEN` for service accounts | Radar `IssueToken/` console app | 10 years (`nonExpiring=true`) | Radar Vault + AWS SM; injected into Jenkins env | env var in build step |
| **Short JWT (interactive)** | UI user session token | `POST /Membership/Authenticate` | Browser session (~30 min) | Browser cookie `AuthToken` | n/a |
| **SSH key** | `ghe_trellix_ssh`, `orbit_node_ssh` | Team generates (`ssh-keygen -t ed25519`); public half registered with the target system | Until rotated | Radar Vault (secret = private key); Jenkins built-in store mirrors | Jenkins SSH credentials plugin |
| **API token / PAT** | `git_trellix_cred`, `artifactory_trellix_cred`, `shiftleft_token` | Generated in the target system (GHE, JFrog, Qwiet) by the team's service account | Per-service (JFrog: ~1yr); rest are long-lived until rotated | Radar Vault | Jenkins `withCredentials([usernamePassword(...)])` or `string(...)` |
| **Basic auth (user+pass)** | `CDA_USERNAME`/`CDA_PASSWORD`, `LdapBindUsername`/`Password` | CDA / LDAP admins | Long-lived | orbit-provisioner appsettings → payload.json → env var on Jenkins VM | env var in build step |
| **AWS access keys** | `AwsAccessKey`/`AwsSecretKey` for orbit-provisioner; for Radar AWS SM access | AWS IAM | Long-lived (org rotation cadence) | orbit-provisioner appsettings; radar-backend appsettings | n/a (used by services, not Jenkinsfiles) |
| **GCP service-account key** | orbit-provisioner's GCP SA | GCP IAM | Long-lived | orbit-provisioner runtime (likely Workload Identity, not a file) | n/a |
| **K8s bearer token** | `KubernetesToken` | K8s cluster admin | Per token | orbit-provisioner appsettings | n/a |

---

## Service account census

Three flavors of accounts coexist; the naming is similar enough to confuse readers.

### Orbit-managed (centrally controlled by the Orbit team)

| Account | System | Scope | Credential | Where the cred lives | Notes |
|---|---|---|---|---|---|
| **`svc-ghe-orbit-build`** | GHE (`github.trellix.com`) | Git tagging on team repos during release | SSH key + PAT (in Orbit's separate Vault scope) | Orbit team's Vault / orbit-provisioner config | Teams grant via Okta group `grp-ud-gh_orbit-svcacct_write` — Orbit doesn't own teams' repos, but this account needs collaborator/write access |
| **`svcacct-orbit-build`** | Radar (internal) | Username Radar records when posting `BuildMilestone` and other internal pipeline events | JWT (10-year, issued via `IssueToken` console app) | Embedded in Jenkins `withCredentials` (`orbit_radar_cred`) | The "Orbit build pipeline" identity inside Radar; distinct from the GHE account |
| **`svc-orbit-radar`** | Radar (service-to-service) | orbit-provisioner → Radar callbacks (`/Provisioning/Success`/`Error`) | Username + password (basic auth) | orbit-provisioner appsettings (`OrbitServiceAccountName`/`Password`) | (inferred) Used by the provisioner to authenticate as itself to Radar |
| **`<gcp-sa>@svc-orbit-<env>-NN.iam.gserviceaccount.com`** | GCP Compute Engine | Provision/manage Jenkins-server VMs in GCP | GCP service-account JSON key (or Workload Identity binding) | orbit-provisioner runtime (`ServiceAccountEmail` references it) | Per environment (dev/qa/prod) |
| **`<radar-aws-sa>`** | AWS Secrets Manager (us-west-2 inferred) | Read/write Vault entries | AWS access key + secret | radar-backend appsettings | One per environment |
| **`guest`** | RabbitMQ | Provision/Configure/Destroy/Restart queues | basic auth | orbit-provisioner appsettings `AmqpUrl` | Dev default `amqp://guest:guest@localhost:5672`; prod presumably uses a real account |
| **`<ldap-bind>`** | Trellix LDAP / AD | Jenkins-server LDAP auth setup | username + password | orbit-provisioner appsettings (`LdapBindUsername`/`Password`) | Generic service account; not team-owned |
| **`<signing-svc>`** | Signing services (fastsigningsvr) | Code signing | shared secret / API token | orbit-provisioner appsettings (`SigningServiceSecret`) | Used by `orbit signing sign-file` |
| **`<k8s-sa>`** | GCP K8s cluster | K8s API access for the pypeline pod and Linux build containers | bearer token | orbit-provisioner appsettings (`KubernetesToken`) | |
| **`<jcasc-reloader>`** | Jenkins (per-instance) | Trigger Jenkins config-as-code reload after re-configure | API token | orbit-provisioner appsettings (`JcascReloadToken`) | |
| **`<bmpm-share>`** | BuildMaster/PackageMaster network shares | Map drives during builds | username + password | orbit-provisioner appsettings (`BmpmServiceAccUsername`/`Password`) | Jenkins cred ID: `bmpm_cred`; used by `pipeline-common/vars/ecm.groovy` |

### Team-managed (BYOC — per-product)

| Account pattern | System | Owner | Notes |
|---|---|---|---|
| `svc-ghe-<team>@trellix.com` | GHE | Product team | Team admin creates; team owns SSH key + PAT. No central registry — IT keeps no record |
| `svc-artifactory-<team>` (inferred — naming convention not strictly enforced) | Trellix Artifactory | Product team | Team rotates JFrog API token annually |
| `<team>_ci_token` | Qwiet AI | Product team | Per Confluence "Managing Credentials" page guidance, request via Qwiet form with this naming |

### External (queryable) — used by validation people

| Account | System | Used by |
|---|---|---|
| **`svc-pdsval-test`** | Jenkins API token user (works on all Orbit Jenkins instances via the shared service-account token) | Deepanshu's `jenkins-job` skill, validation queries. Lives in `$env:JENKINS_TOKEN` |

---

## payload.json — what orbit-provisioner ships to a fresh Jenkins VM

> **Corrections from code (2026-12-14, orbit-provisioner `Ssh.cs` and friends):**
> - The upload goes over **SFTP**.
> - The CDA and fast-signing accounts are created **per product** (`{env}_{product}_Orbit`).
> - The signing password is a **SHA-256 token derived per product**. The raw shared secret is never shipped.
> - `orbit_node_ssh` is generated by the controller at boot. Teams do not create it.
> - The Jenkins credential provider is the **`aws-secrets-manager-credentials-provider`** plugin (confirmed).
> - The SSH timeout is 120 s in code and 360 s in the deployed environment file.
> - Where the list below disagrees with these points, these points win.

When `orbit-provisioner` provisions or re-configures a Jenkins server, it builds a `ConfigurationSshPayload` object, serializes to JSON, SCPs to `/home/orbit/payload.json` with 600 perms, and runs `/home/orbit/configure.py payload.json`. Inferred shape (from [`Ssh.cs`](../../repos/orbit-provisioner/Provisioner/Libraries/impl/Ssh.cs) + [`ConfigurationSecretsPayload.cs`](../../repos/orbit-provisioner/Provisioner/Models/ConfigurationSecretsPayload.cs)):

```jsonc
{
  "action": "CONFIGURE",                  // or PROVISION
  "orbit_environment": "prod",
  "ip_address": "10.x.x.x",
  "product_id": 123,
  "product_name": "example-product",
  "vm_size": "n2-standard-4",
  "secrets": {
    "AWS_ACCESS_KEY": "...",              // from appsettings
    "AWS_SECRET_KEY": "...",
    "CDA_USERNAME": "...",                // fetched from Cda service at configure time
    "CDA_PASSWORD": "...",
    "JCASC_RELOAD_TOKEN": "...",          // from appsettings
    "RADAR_TOKEN": "...",                 // from MachineConfigureRequest.Token (per-VM, freshly issued)
    "LDAP_BIND_USERNAME": "...",          // from appsettings
    "LDAP_BIND_PASSWORD": "...",
    "KUBERNETES_TOKEN": "...",
    "SIGNING_SERVICE_SECRET": "...",
    "PYPELINE_ARTIFACTORY_TOKEN": "...",
    "BMPM_SERVICE_ACC_USERNAME": "...",
    "BMPM_SERVICE_ACC_PASSWORD": "..."
  }
}
```

**Important**: `payload.json` contains **only Orbit-owned secrets**. Team-owned creds (`ghe_trellix_ssh`, `artifactory_trellix_cred`, etc.) are NOT in here — those are resolved on demand by Jenkins from AWS SM via the custom credential provider.

**Security caveat (flagged)**: `payload.json` is not auto-shredded after `configure.py` runs (gap — confirm with infra team). It contains long-lived secrets and persists on the VM disk.

---

## Jenkins-side credential resolution (how `withCredentials` finds a cred)

When a Jenkinsfile says:

```groovy
withCredentials([usernamePassword(credentialsId: 'artifactory_trellix_cred',
                                  usernameVariable: 'U', passwordVariable: 'P')]) {
    sh 'curl -u "$U:$P" https://artifactory.trellix.com/...'
}
```

The credential ID is resolved by **Jenkins' credential provider stack**:

1. Built-in Jenkins credential store (configured by `configure.py` via JCasc at first boot).
2. A **custom AWS-Secrets-Manager-backed credential provider plugin** (inferred from the AWS SM tagging scheme — `jenkins:credentials:type` and `jenkins:credentials:username` strongly suggest the official AWS SM credentials provider plugin).
3. Lookup is performed at build time, scoped by product ID (the AWS SM key prefix `{env}/{productId}/...`).

**The actual `configure.py` source isn't in any of our local repos** — it's preinstalled in the GCP instance template (built by `orbit-jenkins-master-template-builder`, inferred). Read it if you need to confirm the JCasc + credential-provider bootstrap.

---

## BYOC — Bring Your Own Credentials

### The model

Every Orbit-onboarded team owns its own GHE service account, Artifactory token, and (optionally) Qwiet token. Orbit IT has **zero record** of which team owns which account — by design. The team is fully responsible for the lifecycle.

### Onboarding checklist (new team)

1. **Create GHE service account**: `svc-ghe-<team>@trellix.com` (admin in `github.trellix.com`). Grant collaborator on team repos.
2. **Generate SSH key** for the service account: `ssh-keygen -t ed25519 -C svc-ghe-<team>@trellix.com`. Upload public half to GHE service-account SSH settings.
3. **Generate PAT** in the GHE service account: Settings → Developer settings → Personal access tokens (classic) → Generate. Scopes: `repo`, `project`, optionally `write:org`. **No expiration** if your team's policy permits.
4. **Generate Artifactory API token**: log into `artifactory.trellix.com` as the service account → User Profile → Generate Identity Token. **Set a calendar reminder for ~11 months from now** — JFrog tokens expire annually.
5. **Request Qwiet CI token** (if doing static analysis): submit Google form, name it `<team>_ci_token`.
6. **Populate Radar Vault** (Radar UI → Product → Vault → Create):
   - `ghe_trellix_ssh` (type: ssh user private key, username = service account name)
   - `git_trellix_cred` (type: username+password, password = the PAT)
   - `artifactory_trellix_cred` (type: username+password, password = JFrog token)
   - `shiftleft_token` (type: string)
7. **Grant Orbit's git-tag service account access** to your repos: add Okta group `grp-ud-gh_orbit-svcacct_write` OR add user `svc-ghe-orbit-build` directly. (Required for Orbit to tag releases.)
8. **Verify**: trigger a build; check that `withCredentials([..., 'artifactory_trellix_cred', ...])` resolves and the upload succeeds.

### Naming conventions

| Object | Pattern | Example |
|---|---|---|
| GHE service account | `svc-ghe-<team>@trellix.com` | `svc-ghe-radar@trellix.com` |
| Okta group (write) | `grp-ud-gh_<team>-svcacct_write` (inferred — confirm in your team's Okta) | `grp-ud-gh_radar-svcacct_write` |
| Orbit's git-tag group | `grp-ud-gh_orbit-svcacct_write` (fixed) | n/a |
| Radar Vault key | `<purpose>_<scope>_<type>` — fixed names, no team prefix | `artifactory_trellix_cred` (same key in every team's Vault) |

### Rotation cheat sheet

| Credential | Expiry symptom | Recovery |
|---|---|---|
| `ghe_trellix_ssh` | `Permission denied (publickey)` on clone/push | Regenerate key, upload new public to GHE, update Vault secret |
| `git_trellix_cred` | `401 Unauthorized` on PR/branch fetch | Regenerate PAT in GHE, update Vault |
| `artifactory_trellix_cred` | `401`/`403` on PUT to Artifactory; 30-day pre-expiry email from JFrog | **Regenerate before expiry**; no grace period. Re-issue Identity Token in JFrog UI, update Vault |
| `shiftleft_token` | Qwiet scan fails 401/403 | Regenerate in Qwiet, update Vault |
| GHE service account deleted / employee left | Everything GHE breaks | Create new GHE service account, generate fresh SSH+PAT, update Vault |

### Critical implications of "IT keeps no record"

- No central inventory of `svc-ghe-<team>` accounts exists. If an employee creates one and leaves Trellix, only their team knows it exists. Periodic team-level audit recommended.
- No credential escrow. A lost PAT or SSH key cannot be recovered — must regenerate.
- Vault provides **no expiry tracking or rotation reminders**. Annual JFrog rotation is a calendar discipline, not a tool feature.

### Shared (github.com SaaS) vs team-owned (github.trellix.com)

- **GHE = team-owned (BYOC)**. Each team has its own `svc-ghe-<team>`.
- **github.com (SaaS) = shared corporate account**. Creds `ghe_shared_ssh` and `shared_github_api_token` are managed by Orbit centrally for external integrations / open-source mirroring. Teams reference these but don't own them.

---

## Per-environment differences

| Environment | Radar URL | AWS SM prefix | orbit-provisioner | Notes |
|---|---|---|---|---|
| **DEV** | `radar-dev.orbit.corp.entsec.com` | `dev/<productId>/<key>` | Separate deployment in dev GCP project | Long-lived service tokens are dev-only |
| **QA** | `radar-qa.orbit.corp.entsec.com` | `qa/<productId>/<key>` | Separate deployment in qa GCP project | |
| **PROD** | `radar.orbit.corp.entsec.com` | `prod/<productId>/<key>` | Separate deployment in prod GCP project | |

A token issued for DEV does NOT authenticate to PROD — they're separate Radar instances with separate AWS SM scopes. The `RADAR_ACCOUNT={USER|SERVICE}` env var (consumed by `orbit-pypeline/lib/radar/common/auth.py`) pivots the **auth flow** (interactive vs service-account), but the credential value is still environment-locked.

---

## Open questions / gaps

1. **`payload.json` persistence on Jenkins VM** — is it shredded after `configure.py` completes, or does it sit on disk indefinitely? The current code doesn't show a delete. Worth confirming before doing any forensic work on a Jenkins VM disk image.
2. **Jenkins credential provider plugin name** — strongly inferred to be AWS Secrets Manager credentials provider plugin (the official open-source one), but no JCasc YAML in our local repos confirms it. Read the deployed `configure.py` or check a Jenkins instance's Manage Jenkins → Plugins.
3. **Production RabbitMQ creds** — orbit-provisioner appsettings shows `guest:guest` (dev default). What's in production? Likely a K8s secret mount or environment-injected value.
4. **GCP service-account key material** — `ServiceAccountEmail` is the only reference in code. Actual key is either GCP Workload Identity (no file on disk) or mounted via K8s secret. Confirm before assuming key rotation policy.
5. **AWS account ID for Secrets Manager** — region inferred as us-west-2; account ID never appears in code. Needed if you ever have to file an AWS support ticket.
6. **Rotation cadence for Orbit-owned infra creds** — JFrog is annual, but `AwsAccessKey`, `KubernetesToken`, `JcascReloadToken`, etc. have no documented schedule. Likely "rotate on incident" rather than calendar.
7. **Okta group naming for team-owned access** — `grp-ud-gh_<team>-svcacct_write` pattern is inferred from the Orbit `grp-ud-gh_orbit-svcacct_write`. Actual team groups may diverge. Check with IT before quoting this to a new team.
8. **What happens when a team's BYOC credential is shared across environments** — if a team puts the same `artifactory_trellix_cred` in DEV/QA/PROD Vaults, they're three separate AWS SM entries. Rotating one doesn't propagate. (Inferred; confirm with someone who's actually rotated one.)
