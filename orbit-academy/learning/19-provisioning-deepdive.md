# Ticket 19 — Provisioning Deep Dive

*Source repos: `repos/orbit-provisioner/` (C# .NET 8) and `repos/PDS-NPS/` (Groovy/Java)*

This ticket tears open both provisioning systems and reads the actual code — no paraphrasing. After reading this you should be able to trace a VM from "Radar publishes a message" to "build agent reports ready" at the source-code level for both paths.

---

## Part A: orbit-provisioner

### Layer 1 — Basic: What It Does

orbit-provisioner is a **C# ASP.NET Core 8 web service** that turns RabbitMQ messages into GCP virtual machines.

**One-line job:** Radar Backend publishes an AMQP message → orbit-provisioner creates (or deletes, restarts, reconfigures) a GCP VM → SSHes in to run `configure.py` → reports status back to Radar.

**The four operations, and what each does:**

| AMQP Queue | What triggers it | What happens |
|---|---|---|
| `provision` | Radar decides a new VM is needed | Clone GCE instance from template → get IP → if Active: chain to `configure` queue; if Standby: mark StandBy in Radar |
| `configure` | Provisioner chains from `provision`, or Radar re-configures | SSH in as root → SFTP `payload.json` → run `configure.py` → mark Ready |
| `destroy` | Build done, or Radar admin deletes | `gceInstanceUtils.DeleteInstance(name)` — no Radar update on success |
| `restart` | Jenkins unhealthy, manual bounce | Stop instance → Start instance → mark Ready |

**Where it lives in the Orbit topology:**

```
Radar Backend
    │
    │ publishes AMQP messages to RabbitMQ
    ▼
orbit-provisioner (ASP.NET Core 8, deployed as Docker container)
    │
    ├── creates/destroys/restarts GCP VMs via Google Cloud Compute V1 SDK
    ├── SSHes into VMs via SSH.NET to run configure.py
    └── reports all state transitions back to Radar REST API
```

**What it is NOT:**
- Not a scheduler — it doesn't decide when to provision; Radar does.
- Not a Jenkins plugin — it has no Jenkins awareness.
- Not an NPS replacement yet — it handles GCP only; vSphere/AWS/Parallels go through NPS.

---

### Layer 2 — Intermediate: AMQP Consumer + GCP SDK Code Annotated

#### The MessageListener Pattern

Every queue is served by one instance of this generic BackgroundService:

```csharp
// Provisioner/Processors/MessageListener.cs
public class MessageListener<T, P>(IServiceScopeFactory factory, ISettings settings)
    : BackgroundService
    where T : WithTrace        // T = message DTO (e.g. MachineProvisionRequest)
    where P : IProcessor<T>    // P = processor (e.g. ProvisionProcessor)
{
    protected override async Task ExecuteAsync(CancellationToken token)
    {
        while (!token.IsCancellationRequested)
        {
            try
            {
                using var scope = factory.CreateScope();
                var amqp = scope.ServiceProvider.GetRequiredService<IAmqpWrapper>();

                // Outer AMQP connection — reconnects every 5s on failure
                amqp.Consume(settings.QueueName, async (body) =>
                {
                    var payload = JsonSerializer.Deserialize<T>(body)!;
                    using var innerScope = factory.CreateScope();
                    var processor = innerScope.ServiceProvider.GetRequiredService<P>();
                    await processor.Action(payload);
                });

                await Task.Delay(Timeout.Infinite, token);
            }
            catch (Exception ex) when (!token.IsCancellationRequested)
            {
                // Connection lost — wait 5 seconds, then reconnect
                await Task.Delay(5000, token);
            }
        }
    }
}
```

**Critical: `autoAck: true`** — from AmqpWrapper.cs:

```csharp
// Provisioner/Libraries/impl/AmqpWrapper.cs
public void Consume(string queue, Func<byte[], Task> action)
{
    var factory = new ConnectionFactory { Uri = new Uri(AmqpUrl) };
    var connection = factory.CreateConnection();
    var channel = connection.CreateModel();

    channel.QueueDeclare(
        queue: queue,
        durable: false,   // Queue not persisted across broker restart
        exclusive: false,
        autoDelete: false
    );

    var consumer = new EventingBasicConsumer(channel);
    consumer.Received += async (_, ea) =>
    {
        var body = ea.Body.ToArray();
        await action(body);
    };

    // autoAck: true — message is acknowledged BEFORE processing starts.
    // If the provisioner crashes mid-configure, the message is lost.
    channel.BasicConsume(queue, autoAck: true, consumer: consumer);
}
```

**What autoAck:true means operationally:** If orbit-provisioner crashes after receiving a `configure` message but before `configure.py` finishes, the message is gone — RabbitMQ won't redeliver it. The VM sits in "Provisioning" state in Radar forever until someone manually triggers reconfiguration. This is a known design choice (simpler code, acceptable for infrequent provisioning).

**New connection per outbound message:**

```csharp
// Provisioner/Libraries/impl/AmqpWrapper.cs — SendMessage
public void SendMessage(string queue, byte[] message)
{
    // Creates a NEW connection for every outbound message — not reused.
    // For the provision→configure chain this is called once per VM.
    var factory = new ConnectionFactory { Uri = new Uri(AmqpUrl) };
    using var connection = factory.CreateConnection();
    using var channel = connection.CreateModel();
    channel.QueueDeclare(queue, durable: false, exclusive: false, autoDelete: false);
    var properties = channel.CreateBasicProperties();
    channel.BasicPublish(exchange: "", routingKey: queue, basicProperties: null, body: message);
}
```

#### The GcpProvisioner — ProvisionVM Annotated

```csharp
// Provisioner/GCP/GcpProvisioner.cs — simplified
public async Task ProvisionVM(MachineProvisionRequest request)
{
    // 1. Validate input, check Radar for existing provisioning
    await radar.ReportAsync(request.Id, "Provisioning");

    // 2. Find the GCE instance template by name convention:
    //    template name = "{MachineName}-{Version-with-dots-replaced-by-dashes}"
    //    e.g. "orbit-agent-4-19-0" for version "4.19.0"
    var template = await gceTemplateUtils.GetInstanceTemplate(
        $"{request.Name}-{request.Version.Replace('.', '-')}"
    );

    // 3. Create the GCE instance from the template
    var vm = await gceInstanceUtils.CreateInstanceFromTemplate(
        request.VMSize, request.MachineName, template
    );

    // 4. Get the internal IP (assigned by GCP DHCP within the subnet)
    var ip = await gceInstanceUtils.GetIpAddress(request.MachineName);

    // 5. Report IP back to Radar
    await radar.ReportSuccessAsync(request.Id, "Provisioning", ip);

    // 6. Branch on Active flag
    if (request.Active)
    {
        // Chain to configure queue — provision and configure are separate messages
        var configMsg = new MachineConfigureRequest { /* ... */ };
        var bytes = JsonSerializer.SerializeToUtf8Bytes(configMsg);
        amqp.SendMessage(Queues.CONFIGURE, bytes);
    }
    else
    {
        // StandBy: VM exists, not configured. Radar knows IP, can chain later.
        await radar.ReportSuccessAsync(request.Id, "StandBy", ip);
    }
}
```

#### GCE Instance Creation — LRO Polling

```csharp
// Provisioner/Libraries/Gce/impl/GceInstanceUtils.cs
public async Task<Operation> CreateInstanceFromTemplate(
    string vmSize, string name, InstanceTemplate template)
{
    // Map size → machine type + disk
    var instanceResource = templateUtils.ConfigureInstanceResource(vmSize, name, template);
    // small  → n2-standard-2,  200 GB
    // medium → n2-standard-4,  400 GB
    // large  → n2-standard-8,  600 GB

    var request = new InsertInstanceRequest
    {
        Project = settings.GcpProjectId,   // "svc-orbit-dev-11" (dev) or "svc-orbit-prod-11" (prod)
        Zone    = settings.GcpZone,        // "us-central1-a"
        InstanceResource = instanceResource
    };

    var operation = await client.InsertAsync(request);

    // GCP Long-Running Operation — poll every 10 seconds, timeout after 10 minutes.
    // If GCP returns Faulted state, throws OperationException.
    var result = await operation.PollUntilCompletedAsync(Polling.TEN_MINUTES);

    if (result.IsFaulted)
        throw new OperationException(result.Exception);

    return result.Result;
}

// PollSettings.cs — the polling parameters
public static class Polling
{
    public static PollSettings TEN_MINUTES => new(
        expiration: Expiration.FromTimeout(TimeSpan.FromSeconds(600)),
        delay: TimeSpan.FromSeconds(10)
    );
}
```

#### ConfigureVM — The SSH Upload + configure.py

```csharp
// Provisioner/GCP/GcpProvisioner.cs — ConfigureVM
public async Task ConfigureVM(MachineConfigureRequest request)
{
    await radar.ReportAsync(request.Id, "Configuring");

    var ip = await gceInstanceUtils.GetIpAddress(request.MachineName);

    // 1. Build and SFTP payload.json to the VM
    await ssh.UploadAsync(ip, request);

    // 2. Secure the file — only the orbit user can read it
    await ssh.ExecuteAsync(ip, "chmod 600 /home/orbit/payload.json");

    // 3. Run configure.py, capturing output to log
    await ssh.ExecuteAsync(ip, "./configure.py | tee /tmp/configure.log");

    await radar.ReportSuccessAsync(request.Id, "Ready", ip);
}
```

#### SSH Retry Mechanism

```csharp
// Provisioner/Factories/impl/SshFactory.cs
public async Task<ISshClient> CreateSshClient(string ip)
{
    var keyFile = new PrivateKeyFile(settings.SshKeyPath); // /home/orbit/.ssh/id_rsa
    var authMethod = new PrivateKeyAuthenticationMethod("root", keyFile);
    // Note: connects as "root", not "orbit". The VM's root authorized_keys
    // must contain the orbit-provisioner's SSH public key.

    var connectionInfo = new ConnectionInfo(ip, "root", authMethod);
    var client = new SshClient(connectionInfo);

    for (int attempt = 0; attempt < settings.MaxRetries; attempt++) // MaxRetries = 12
    {
        try
        {
            await client.ConnectAsync(CancellationToken.None);
            return client;
        }
        catch (Exception)
        {
            if (attempt >= settings.MaxRetries - 1) throw;
            await Task.Delay(TimeSpan.FromSeconds(settings.SshDelaySeconds)); // 10 seconds
        }
    }
    throw new ApplicationException($"SSH connection failed after {settings.MaxRetries} attempts");
}
```

**Why 12 retries / 10s delay?** GCP VMs take 60-120 seconds after `InsertInstance` completes before sshd is ready. 12 × 10s = 120 seconds of retry window covers normal GCE boot time.

#### The payload.json — 19 Secrets Assembled

```csharp
// Provisioner/Libraries/impl/Ssh.cs — UploadAsync
public async Task UploadAsync(string ip, MachineConfigureRequest data)
{
    // Gather credentials from multiple sources before building the payload
    var signingServiceToken       = signing.GenerateSigningServiceToken(data.ProductName);
    var kubernetesCertificate     = kubernetes.GetCertificate(data.Id, data.ProductName);
    var signingServerCredential   = await signing.GetSigningServerCredential(data.Id, data.ProductName);
    var cdaCredential             = await cda.GetTokenAsync(data.Id, data.ProductName);

    var payload = new ConfigurationSshPayload
    {
        Action           = data.Action,           // "PROVISION", "RECONFIGURE", "RENAME"
        OrbitEnvironment = settings.OrbitEnvironment, // "dev", "qa", "prod"
        ProductId        = data.ProductId,
        ProductName      = data.ProductName,
        IpAddress        = ip,
        VmSize           = data.VMSize,           // "small", "medium", "large"

        Secrets = new ConfigurationSecretsPayload
        {
            // AWS — for Secrets Manager access on the Jenkins master
            AwsAccessKey                 = settings.AwsAccessKey,
            AwsSecretKey                 = settings.AwsSecretKey,

            // CDA — acquired fresh per-provision via Cda.cs → CreateForOrbit
            CdaUsername                  = cdaCredential.User,   // "{env}_{productName}_Orbit"
            CdaPassword                  = cdaCredential.Token,  // ephemeral token from CDA

            // ECM — Endpoint Control Manager local credential
            EcmLocalCred                 = settings.EcmLocalCred,

            // JCasC hot-reload — needed by configure.py's fixJavaOptions() step
            JcascReloadToken             = settings.JcascReloadToken,

            // Kubernetes — GKE cluster access for pod-based builds
            KubernetesCertificate        = kubernetesCertificate, // from Radar via kubernetes.GetCertificate()
            KubernetesToken              = settings.KubernetesToken,

            // LDAP — for Jenkins security.yaml (authenticating users)
            LdapBindUsername             = settings.LdapBindUsername,
            LdapBindPassword             = settings.LdapBindPassword,

            // BMPM — McAfee Build Package Manager service account
            OrbitBmpmServiceAccUsername  = settings.BmpmServiceAccUsername,
            OrbitBmpmServiceAccPassword  = settings.BmpmServiceAccPassword,

            // Artifactory — for orbit-pypeline installation on the master
            PypelineArtifactoryUsername  = settings.PypelineArtifactoryUsername,
            PypelineArtifactoryToken     = settings.PypelineArtifactoryToken,

            // Radar — so Jenkins master can call back to Radar APIs
            RadarToken                   = data.Token,

            // Signing — code signing service (two layers: internal signing service + Trellix server)
            SigningServiceUsername        = data.ProductName,
            SigningServicePassword        = signingServiceToken,  // generated JWT
            TrellixSigningServerUsername  = signingServerCredential.User,
            TrellixSigningServerPassword  = signingServerCredential.Token,
        }
    };

    var json = JsonSerializer.Serialize(payload, new JsonSerializerOptions { WriteIndented = true });
    using var ms   = new MemoryStream(Encoding.UTF8.GetBytes(json));
    using var sftp = await factory.CreateSfptClient(ip);
    sftp.OperationTimeout = TimeSpan.FromSeconds(settings.SshTimeout); // 120s
    await sftp.UploadFileAsync(ms, "/home/orbit/payload.json");
    // File is chmod 600 immediately after — see ConfigureVM()
}
```

**CDA credential acquisition** (one of the more interesting flows):

```csharp
// Provisioner/Libraries/impl/Cda.cs
public async Task<Credential> GetTokenAsync(int productId, string productName)
{
    // Fetch CDA URL from Radar config (not hardcoded — looked up per request)
    var cdaUrl = await radar.GetCdaUrl(productId);

    // POST form data to CDA's CreateForOrbit endpoint
    var desiredUsername = $"{settings.OrbitEnvironment}_{productName}_Orbit";
    // → e.g. "qa_ProTeTo_Orbit" or "prod_ENS_Orbit"

    var content = new FormUrlEncodedContent(new Dictionary<string, string>
    {
        ["desiredUsername"] = desiredUsername
    });

    var response = await httpClient.PostAsync(
        $"{cdaUrl}/Services/CDA/Users/CreateForOrbit",
        content
    );

    var result = await response.Content.ReadFromJsonAsync<CdaResponse>();
    return new Credential { User = result.Username, Token = result.Token };
    // Token is ephemeral — expires. configure.py uses it to connect to CDA.
}
```

#### GCE Template Lookup

```csharp
// Provisioner/Libraries/Gce/impl/GceTemplateUtils.cs
public async Task<InstanceTemplate> GetInstanceTemplate(string templateName)
{
    var request = new GetRegionInstanceTemplateRequest
    {
        Project              = settings.GcpProjectId,
        Region               = settings.GcpRegion,  // "us-central1"
        InstanceTemplate     = templateName          // e.g. "orbit-agent-4-19-0"
    };
    return await client.GetAsync(request);
}

// Template parsing (used when listing available versions):
private List<TemplateInfo> ParseTemplates(IEnumerable<InstanceTemplate> templates)
{
    return templates
        .Where(t => t.Labels.ContainsKey("name") && t.Labels.ContainsKey("version"))
        .Where(t => !t.Labels.ContainsKey("deprecated"))   // Skip deprecated
        .GroupBy(t => t.Labels["name"])
        .Select(group =>
        {
            // Sort versions numerically (not lexicographically)
            // "4.9.0" must sort BEFORE "4.10.0" — so split and compare as int tuples
            var sorted = group.OrderByDescending(t =>
            {
                var parts = t.Labels["version"].Split('.');
                return (
                    int.Parse(parts[0]), int.Parse(parts[1]),
                    int.Parse(parts[2]),
                    parts.Length > 3 ? int.Parse(parts[3]) : 0,
                    parts.Length > 4 ? int.Parse(parts[4]) : 0
                );
            }).ToList();

            var latest = sorted.First();
            return new TemplateInfo
            {
                Name      = group.Key,
                Snapshots = sorted.Where(t => !t.Labels.ContainsKey("released")).ToList(),
                Released  = sorted.FirstOrDefault(t => t.Labels.ContainsKey("released"))
            };
        })
        .ToList();
}
```

---

### Layer 3 — Advanced: State Machine, configure.py, Error Recovery

#### The Full State Machine

```
                     Radar publishes
                  MachineProvisionRequest
                           │
                    [provision queue]
                           │
                    ┌──────▼────────┐
                    │  Provisioning │   ← Radar state while GCE CreateInstance LRO runs
                    └──────┬────────┘
                           │  LRO completes → IP assigned
                    ┌──────┴──────────────────┐
                    │                          │
               Active=true               Active=false
                    │                          │
             [configure queue]         ┌───────▼──────┐
                    │                  │   StandBy    │  ← VM exists, not yet configured.
             ┌──────▼────────┐         │              │    Radar can trigger configure later.
             │  Configuring  │         └──────────────┘
             └──────┬────────┘
                    │  SSH upload + configure.py completes
             ┌──────▼────────┐
             │    Ready      │  ← Jenkins master running, accepting builds
             └──────┬────────┘
                    │
        ┌───────────┼────────────┐
        │           │            │
   [destroy]    [restart]    Radar triggers
   queue msg    queue msg    reconfigure
        │           │            │
 ┌──────▼──┐  ┌─────▼──────┐  [configure queue]
 │Destroyed│  │ Restarting │        │
 │(no Radar│  └─────┬──────┘  ┌────▼──────┐
 │ update) │        │         │Configuring│ → Ready
 └─────────┘  ┌─────▼──────┐  └───────────┘
              │   Ready    │
              └────────────┘
```

**Radar state machine transitions:**

| Event | State reported to Radar |
|---|---|
| Provision message received | "Provisioning" |
| GCE instance created, IP found | "Provisioning" (with IP) |
| Configure started | "Configuring" |
| configure.py succeeded | "Ready" |
| Restart message received | "Restarting" |
| Restart complete | "Ready" |
| Destroy complete | *(no Radar call)* |
| Active=false | "StandBy" |

**Radar state is authoritative** — the Jenkins master's own health is not checked; Radar assumes Ready means healthy. If configure.py fails, the state stays Configuring forever (no timeout).

#### configure.py Integration — The Handoff

orbit-provisioner's role ends when it calls `./configure.py | tee /tmp/configure.log`. At that point control transfers entirely to configure.py, which runs ten steps to transform the golden image into a product-specific Jenkins master. The full ten-step sequence is documented in [Ticket 2 — Layer 3](02-jenkins-multi-tenancy.md#configurepy-the-10-step-boot-sequence).

What orbit-provisioner contributes to that sequence:

| configure.py step | What orbit-provisioner provided |
|---|---|
| `configureSecrets()` | `secrets` block in payload.json — 19 credentials for 16 JCasC token replacements |
| `fixJavaOptions()` | `JCASC_RELOAD_TOKEN` for JCasC hot-reload endpoint auth |
| `configureAuthMatrix()` | `RADAR_TOKEN` for Radar API calls (Membership, UsersInProduct) |
| `configureJenkins()` | `KUBERNETES_SERVER_CERTIFICATE`, `KUBERNETES_TOKEN`, `RADAR_TOKEN` |
| `configureJobs()` | `RADAR_TOKEN` for job registration |
| `installPypeline()` | `PYPELINE_ARTIFACTORY_TOKEN` + `PYPELINE_ARTIFACTORY_USERNAME` |
| `extendDisk()` | `vm_size` field — determines how large to extend LVM partition |

**The `action` field** controls which steps run:
- `PROVISION` → all 10 steps including `extendDisk()` and `configureJobs()`
- `RECONFIGURE` → all except `extendDisk()` and `configureJobs()`; uses JCasC hot-reload instead of full restart
- `RENAME` → all except `extendDisk()` and `configureJobs()`; full restart

#### Error Recovery — What Breaks and What Doesn't

**autoAck + crash:** If orbit-provisioner crashes after consuming a message but before completing the operation, the message is not requeued. The VM is left in whatever intermediate state Radar was last told. Manual recovery: Radar admin triggers a new `configure` message.

**SSH connection failure:** Retry logic covers transient VM boot delays (12 retries × 10s = 120s window). If SSH fails all 12 attempts, `ApplicationException` propagates out of `ConfigureVM`, the exception is caught by `MessageListener`, and the service continues processing other messages. Radar stays in "Configuring" state.

**configure.py exits non-zero:** `ExecuteAsync` checks `cmd.ExitStatus != 0` and throws `ApplicationException`. Same outcome as SSH failure — Radar stays in "Configuring", service continues.

**GCE LRO timeout (10 min):** `PollUntilCompletedAsync` with `Polling.TEN_MINUTES` throws `OperationException`. The VM may or may not have been created — GCP's fault domain. Radar stays in "Provisioning". The GCE instance may need manual cleanup.

**Destroy with no Radar update:** `DestroyVM` calls `gceInstanceUtils.DeleteInstance()` and returns. If the delete fails, Radar still shows the VM as "Ready". This creates a ghost entry — Radar thinks the VM exists; GCP doesn't.

**VM sizing lookup:** `VmConfiguration.cs` does a `ToLowerInvariant()` switch. Any unrecognized size string (e.g. `"LARGE"` with wrong casing) returns the default (small). No error is thrown.

**Template deprecation:** If the requested version is deprecated (`deprecated` label present), `GetInstanceTemplate` by name still finds it — the deprecation filter in `ParseTemplates` only applies when listing all templates, not direct lookup.

---

## Part B: PDS-NPS / AASDK

### Layer 1 — Basic: What It Does

PDS-NPS (also called AASDK — Automated Automation SDK) is a **Groovy/Java monolith with 437+ classes** in the `com.mcafee.mis.aasdk` package. It's the legacy production workhorse that handles all non-GCP VM provisioning for Orbit builds and CDA test pod provisioning.

**One-line job:** Gets a job description (PBJ — Pod Build JSON) from JQM → clones VMs from templates across vSphere/AWS/GCP/Parallels/WADK → waits for NRA to respond on port 7071 → reports back to ePortal.

**How it gets work** (this is different from orbit-provisioner's AMQP approach):

```
orbit-pypeline (Python) calls CDA HTTP API:
    POST /createPod → returns jobGuid

CDA internally launches NPS:
    java -jar nps.jar --guid {jobGuid} --step ORBIT_PROV --jqmFqdn {jqmHost}

NPS boot:
    1. Connects to JQM at http://{jqmHost}:9090/
    2. GET /api/PodBuildJSON/findByJobID?id={guid} → fetches the full PBJ document
    3. Dispatches to step method based on --step argument
```

**NOT RabbitMQ/AMQP.** NPS uses **JQM (Job Queue Manager)** — an HTTP REST service on port 9090. NPS polls JQM for its work description, updates step status via PATCH, and injects new steps by POST.

**Orbit-specific step:** `ORBIT_PROV` — provisions a single build-node VM for an Orbit build. This is distinct from `NPS_PROV` (which provisions full multi-VM CDA test pods).

---

### Layer 2 — Intermediate: JQM Polling + GCP Provider Code

#### ProvJob.main() — Entry Point

```groovy
// repos/PDS-NPS/src/main/groovy/com/mcafee/mis/aasdk/ProvJob.groovy
class ProvJob {
    static Core    m_aasdk              // singleton: Config, Log, Helper, Splunk
    static def     theWork              // JQM work map (parsed PBJ)
    static String  m_jobGuid
    static String  m_stepName
    static boolean callFreeLeaseInEportal = false  // set by ORBIT_PROV if creating HotSpare

    static void main(String[] args) {
        // Parse args: --guid, --step, --jqmFqdn, --radarfqdn, etc.
        def parsedArgs = parseArgs(args)
        m_jobGuid  = parsedArgs.guid
        m_stepName = parsedArgs.step

        // Initialize Core: sets up Config, Log (writes to /npsjobs/{guid}/), Helper, Splunk
        m_aasdk = new Core(m_jobGuid, m_stepName, parsedArgs.jqmFqdn)

        // Fetch PBJ from JQM — this is the full provisioning specification
        theWork = m_aasdk.Helper.getJobQueueData(m_jobGuid)
        // → HTTP GET http://{jqmFqdn}:9090/api/PodBuildJSON/findByJobID?id={guid}
        // → returns JSON parsed into a Map

        try {
            bigTryCatch(args)   // dispatches to step method (ORBIT_PROV, NPS_PROV, etc.)
        } finally {
            // Always runs, even on exception:
            m_aasdk.Helper.addJobQueueData(m_jobGuid, m_stepName, exitCode)
            // → PATCH http://{jqmFqdn}:9090/api/JobQueueManagement/update
            //   Updates this step's status: SUCCESS, FAILURE, or EXCEPTION

            BuildDone.callBuildDone()   // notifies Resource Manager that this slot is free

            doEportalReportIn()         // reports step completion to ePortal

            finishStep()                // JQM step finalization

            // HotSpare-specific: if ORBIT_PROV created a HotSpare snapshot,
            // tell ePortal that a warm VM is available for lease
            if (0 == exitCode && callFreeLeaseInEportal && !isDev()) {
                Helper.doEportalFreeLease(m_aasdk, m_aasdk.Config.getJobGuid())
                // → GET https://{eportalHost}/Services/Provisioning/CDAAPI/freeLease/{jobGuid}
            }
        }
    }
}
```

#### JQM REST API Pattern

NPS communicates with JQM exclusively via HTTP REST:

```
JQM URL: http://{jqmFqdn}:9090

Fetch PBJ:
  GET  /api/PodBuildJSON/findByJobID?id={guid}
  → Returns resolvedPodBuildJSON (full JSON string, double-encoded in some fields)
  → Also written to disk: /npsjobs/{guid}/{guid}.json

Update step status:
  PATCH /api/JobQueueManagement/update
  Body: { jobGuid, stepName, status, exitCode, ... }

Inject new steps:
  POST /api/JobQueueManagement/inject
  Body: { jobGuid, stepName, stepType, ... }
  Used by: createPodReuseSnapshot() to inject NPS_SNAPSHOT_POSTPROV after provision

Check snapshot permission:
  GET /snapshotpermission?jobGuid={guid}
  → Returns 200 if OK to snapshot now, non-200 if concurrency limit hit
```

#### GCP.groovy — The Actual VM Operations

```groovy
// repos/PDS-NPS/src/main/groovy/com/mcafee/mis/aasdk/os/provision/GCP.groovy
// Extends GCPBase, implements Provision interface

// VM existence check — used before provision to avoid duplicate creation
int checkIfVMExists() {
    try {
        def instance = m_gcpRest.executeRest("instances", "get")
        // → GET https://compute.googleapis.com/compute/v1/projects/{project}/zones/{zone}/instances/{name}
        return instance ? 1 : 0  // 1=exists, 0=not found
    } catch (NotFoundException ex) {
        return 0  // GCP 404 → VM doesn't exist
    } catch (Exception ex) {
        return -1 // Other error
    }
}

// Full provision: clone from template
boolean provision() {
    // First check — skip if VM already exists (idempotent)
    def exists = lookupInstanceAllZones()  // searches all zones in project
    if (exists) {
        m_log.info("VM ${m_machineName} already exists — skipping provision")
        return true
    }
    return createInstance()  // creates from template/snapshot
}

// Graceful shutdown with poll loop
boolean _shutdown(boolean waitForShutdown) {
    m_gcpRest.executeRest("instances", "stop")
    // → POST https://compute.googleapis.com/.../instances/{name}/stop

    if (!waitForShutdown) return true

    // Poll for TERMINATED state — max 120s, 5s intervals = 24 polls
    def maxWait = 120
    def interval = 5
    def elapsed = 0
    while (elapsed < maxWait) {
        def status = m_gcpRest.executeRest("instances", "get")?.status
        if (status == "TERMINATED") return true
        Thread.sleep(interval * 1000)
        elapsed += interval
    }
    return false  // Timeout — VM may still be running
}

// Power on with guest agent readiness check
boolean _powerOnSingleVm(boolean waitForRunning) {
    m_gcpRest.executeRest("instances", "start")
    // → POST https://compute.googleapis.com/.../instances/{name}/start

    if (!waitForRunning) return true

    // Poll for guest agent (RUNNING state + guest agent responding)
    // Max 180s, 5s intervals = 36 polls
    def maxWait = 180
    def interval = 5
    def elapsed = 0
    while (elapsed < maxWait) {
        if (isGuestAgentRunning()) return true  // checks GuestAttributes
        Thread.sleep(interval * 1000)
        elapsed += interval
    }
    return false
}

// Snapshot operations (for CDA pod reuse — not used in standard ORBIT_PROV)
boolean createSnapshot(String snapshotName) {
    // → POST .../disks/{disk}/createSnapshot
    // Gates on Resource Manager permission first: GET /snapshotpermission
    def permitted = m_rm.requestSnapshotPermission(m_jobGuid)
    if (!permitted) {
        m_log.warn("Snapshot permission denied by Resource Manager")
        return false
    }
    m_gcpRest.executeRest("disks", "createSnapshot", [name: snapshotName])
    return true
}
```

#### Constants.groovy — Key Enums for Orbit

```groovy
// repos/PDS-NPS/src/main/groovy/com/mcafee/mis/aasdk/common/Constants.groovy

// Pod types — what kind of environment NPS is provisioning
enum POD_TYPE {
    NPS_POD,          // CDA multi-VM test pod
    ORBIT_NODE,       // ← Orbit build node (single VM, routed to ORBIT_PROV step)
    ORBIT_CONTROLLER, // Jenkins controller VM
    HOTSPARE_POD,     // Pre-baked snapshot pod
    // ... others
}

// Snapshot tiers for pod reuse
enum PODREUSE_SNAPSHOTNAMES {
    POSTPROVISION,  // After VM clone, before software install — reuse OS baseline
    EPO,            // After ePO agent install
    APPSERVERS,     // After app servers deploy
    ENDPOINTPRODUCT,// After endpoint product deploy
    POSTDEPLOY,     // After full deploy — reuse complete stack
    POSTDEPLOYRED,  // After red-zone move
    HOTSPARE        // Pre-provisioned warm VM — instant assignment (seconds)
}

// Network types — determines VLAN/subnet allocation
enum NETWORK_TYPE {
    VSPHERE_IPv4,    // Legacy vSphere internal network
    ORBIT_IPv4,      // ← Orbit-specific vSphere VLAN
    ORBIT_GCP,       // ← Orbit GCP subnet (us-central1)
    CDA_IPv4,        // CDA test network
    RED_NETWORK,     // Isolated security test network
    // ... others
}

// Cloud Logging / GChat webhooks per environment
enum CHAT_SPACE {
    DEV   ("https://chat.googleapis.com/v1/spaces/.../messages?key=..."),
    QA    ("https://chat.googleapis.com/v1/spaces/.../messages?key=..."),
    PROD  ("https://chat.googleapis.com/v1/spaces/.../messages?key=..."),
    // ...
}
```

#### ORBIT_PROV — Three Sub-Modes

The `ORBIT_PROV` step in ProvJob.groovy executes one of three paths depending on flags in the PBJ:

```groovy
void ORBIT_PROV() {
    def pbj = theWork  // the full PBJ parsed from JQM

    if (pbj.isHotSpareConsume) {
        // PATH 1: Instant — consume a pre-baked HotSpare snapshot
        def moRefId = pbj.hotSpare.moRefId  // managed-object ID of the pre-baked VM
        def vm = findVMByMoRefId(moRefId)   // locate it in vSphere/GCP
        renameVM(vm, pbj.machines[0].name)  // claim it for this build
        waitForNra(vm.getIpAddress(), timeout: 300)  // NRA already running from bake
        // Done — VM is immediately available

    } else if (pbj.isHotSpareCreate) {
        // PATH 2: Bake — create a HotSpare for future consumption
        setupNraFiles()                              // stage NRA binaries
        if (checkVMExists() == 0) {
            provisionEntirePod()                     // clone + configure from template
        }
        createSnapshotEx(PODREUSE_SNAPSHOTNAMES.HOTSPARE)  // snapshot the ready state
        powerOn()
        waitForNra(getIpAddress(), timeout: 600)
        callFreeLeaseInEportal = true  // triggers freeLease in finally block

    } else {
        // PATH 3: Standard — full clone (minutes)
        provisionEntirePod()                         // clone from template
        waitForNra(getIpAddress(), timeout: 900)     // wait up to 15 min for NRA
        // Jenkins connect-back happens externally via orbit-pypeline / JNLP
    }
}
```

#### freeLease — The HotSpare Registration

After a HotSpare is baked (PATH 2 above), the finally block in `main()` calls:

```groovy
// ProvJob.groovy — finally block
if (0 == exitCode && callFreeLeaseInEportal && !isDev()) {
    Helper.doEportalFreeLease(m_aasdk, m_aasdk.Config.getJobGuid())
}

// Helper.groovy — doEportalFreeLease
static void doEportalFreeLease(Core aasdk, String jobGuid) {
    def eportalHost = aasdk.Config.getEportalFqdn()
    def url = "https://${eportalHost}/Services/Provisioning/CDAAPI/freeLease/${jobGuid}"
    // HTTP GET — ePortal stores the VM as a warm spare available for instant assignment
    def response = aasdk.Helper.doHttpGet(url)
    aasdk.Log.info("freeLease response: ${response.status}")
}
```

**Why GET, not POST?** ePortal's `freeLease` is designed as a side-effect endpoint — the job GUID is the only needed parameter (ePortal already knows the VM details from the original job allocation).

---

### Layer 3 — Advanced: HotSpare Lifecycle, Snapshot System, External Dependencies

#### HotSpare Full Lifecycle

```
BAKE PHASE (hours before a build):
┌──────────────────────────────────────────────────────────────┐
│  ORBIT_PROV (isHotSpareCreate=true)                          │
│                                                              │
│  1. provisionEntirePod()                                     │
│     → clone VM from vSphere template or GCP image            │
│     → configure network, storage, OS-level settings          │
│                                                              │
│  2. setupNraFiles()                                          │
│     → SFTP NRA binary + config to the VM via NRA client      │
│     → Start NRA service (listens on port 7071)               │
│                                                              │
│  3. createSnapshotEx(HOTSPARE)                               │
│     → request RM permission (serializes concurrent snapshots)│
│     → create VM snapshot with name "HOTSPARE"                │
│     → the snapshot captures NRA installed + ready state      │
│                                                              │
│  4. freeLease()                                              │
│     → GET ePortal /freeLease/{guid}                          │
│     → ePortal records: guid → VM moRefId, IP, state=WARM     │
└──────────────────────────────────────────────────────────────┘

CONSUME PHASE (at build start — seconds):
┌──────────────────────────────────────────────────────────────┐
│  orbit-pypeline → CDA createPod → NPS ORBIT_PROV             │
│  (isHotSpareConsume=true, hotSpare.moRefId from ePortal)     │
│                                                              │
│  1. findVMByMoRefId(moRefId)                                 │
│     → locate the warm VM in GCP/vSphere by managed-object ID │
│                                                              │
│  2. renameVM(vm, targetName)                                 │
│     → claim the VM for this specific build                   │
│                                                              │
│  3. waitForNra(ip, timeout=300)                              │
│     → NRA is already running from the bake step               │
│     → typically responds in <5 seconds                       │
│                                                              │
│  → node immediately available for Jenkins agent connection   │
└──────────────────────────────────────────────────────────────┘
```

#### Snapshot System — Three Tiers

```
VM provisioned from template
         │
         │  (NPS creates snapshot)
         ▼
┌──────────────────────────┐
│  POSTPROVISION snapshot  │   ← Skip clone on next build; reuse OS baseline
│  (OS + NRA installed)    │     Saves: ~5-10 minutes (clone time)
└──────────────┬───────────┘
               │  (AppLayer deploys software)
               ▼
┌──────────────────────────┐
│  POSTDEPLOY snapshot     │   ← Skip clone AND deploy on next build
│  (OS + tools + products) │     Saves: ~30-60 minutes (deploy time)
└──────────────────────────┘

HOTSPARE snapshot — separate pool:
┌──────────────────────────┐
│  HOTSPARE snapshot       │   ← Pre-provisioned, NRA running, ready for instant
│  (same as POSTPROVISION  │     assignment without any clone or boot wait
│   but held as warm spare)│     Saves: everything — from minutes to seconds
└──────────────────────────┘
```

**Snapshot injection pattern:** After `POSTPROVISION` snapshot is created, NPS calls JQM to inject a `NPS_SNAPSHOT_POSTPROV` step into the queue for the NEXT build. On the next invocation, NPS checks for existing snapshots via `handlePodReuse()` and reverts instead of cloning.

#### NRA — Native Rest Agent

NRA (Native Rest Agent) is NPS's remote execution mechanism. It's deployed onto every provisioned VM and provides a lightweight HTTP endpoint for command execution and file transfer:

```
VM (any OS)
┌─────────────────────────────────────────────────────┐
│  NRA process                                         │
│  Listening on port 7071                              │
│                                                      │
│  Endpoints:                                          │
│    POST /execute    → run a command, return stdout   │
│    POST /upload     → receive a file via HTTP        │
│    GET  /download   → serve a file via HTTP          │
│    GET  /ping       → health check (used by          │
│                       waitForNra())                  │
└─────────────────────────────────────────────────────┘
```

**NRA deployment paths:**

| Trigger | How NRA gets onto VM |
|---|---|
| Standard ORBIT_PROV | `setupNraFiles()` SFTPs binary; `m_nra.startService()` launches it |
| HotSpare Consume | Already running from bake — just ping to confirm |
| K8s container agent | Not used — Jenkins connects via SSH directly |

**`waitForNra(ip, timeout)` loop:**

```groovy
// Simplified from NPS internals
void waitForNra(String ip, int timeout) {
    def start = System.currentTimeMillis()
    while ((System.currentTimeMillis() - start) < timeout * 1000) {
        try {
            def resp = doHttpGet("http://${ip}:7071/ping")
            if (resp.status == 200) return  // "NRA has arrived"
        } catch (ConnectException ignored) {
            // Not ready yet — normal during boot
        }
        Thread.sleep(5000)
    }
    throw new Exception("NRA never appeared on ${ip}:7071 after ${timeout}s")
}
```

**Why NRA and not SSH?** NRA handles Windows without requiring OpenSSH (which was problematic on older Windows Server versions). It also supports file transfer with progress tracking and structured exit codes. SSH connection setup on Windows is non-trivial and inconsistent. On Linux, both work; NPS uses NRA for uniformity across OS types.

#### External Service Dependency Map

```
NPS (ProvJob) calls:

JQM (port 9090)
  - GET  findByJobID       → fetch PBJ at startup
  - PATCH update           → step status updates (start, progress, done)
  - POST inject            → add snapshot steps for future builds

ePortal (HTTPS)
  - POST reportIn          → "I started this step" notification
  - GET  freeLease/{guid}  → "HotSpare is ready for assignment"

Resource Manager (HTTP)
  - GET  /snapshotpermission → serializes concurrent snapshot creation
  - GET  /builddone          → releases the build slot (retries 5x, 3s delay)
  - POST /podStorage         → stores pod metadata for future reuse

Radar (HTTP)  [via Resource Manager bridge — not called directly by NPS]
  - RM notifies Radar of build completion via internal API

vSphere / GCP / AWS / Parallels / WADK
  - Cloud-provider-specific VM lifecycle APIs (create, start, stop, snapshot)
```

#### Core.groovy — The Static Container

```groovy
// repos/PDS-NPS/src/main/groovy/com/mcafee/mis/aasdk/common/Core.groovy
class Core {
    static Config  Config   // wraps properties.json, exposes getJobGuid(), getJqmFqdn(), etc.
    static Log     Log      // writes to /npsjobs/{guid}/ on Linux, C:\npsjobs\{guid}\ on Windows
    static Helper  Helper   // HTTP utilities, JQM polling, ePortal calls
    static Splunk  Splunk   // telemetry shipping

    // The log directory path is OS-sensitive:
    // Linux: /npsjobs/{jobGuid}/
    // Windows: C:\npsjobs\{jobGuid}\
    // The NPS process writes all step output here, separate from the Jenkins console
}
```

**Config.groovy schema versions:** Config supports PBJ schemas v1–v4. Older builds emit v1; newer CDA builds emit v4. NPS validates the schema version at startup and routes parsing accordingly.

---

## Part C: Node Image Anatomy

What's actually on a fresh Orbit build node or Jenkins master after provisioning completes — every file, every setting, and the code that put it there.

### C.1 — Jenkins Master VM (orbit-provisioner path)

A newly provisioned Jenkins master starts from the **golden image** (baked by orbit-jenkins-master-legacy using Packer + Ansible on Rocky Linux 9). orbit-provisioner then SSHes in and runs configure.py. Here's the complete filesystem state after `configure.py` completes:

```
/
├── home/orbit/
│   ├── configure.py                    [pre-baked by Ansible 'orbit' role]
│   ├── scripts/                        [12 Python modules for configure.py steps]
│   │   ├── disk.py                     [extendDisk — LVM partition + XFS grow]
│   │   ├── secrets.py                  [configureSecrets — JCasC token replacement]
│   │   ├── jenkins.py                  [fixJavaOptions, configureUrl, restartJenkins]
│   │   ├── auth.py                     [configureAuthMatrix, deleteAuthMatrix]
│   │   ├── jcasc.py                    [configureJenkins — K8s + Artifactory templates]
│   │   ├── jobs.py                     [configureJobs — Radar job registration]
│   │   ├── pypeline.py                 [installPypeline — orbit-pypeline version install]
│   │   └── ...5 more modules
│   ├── payload.json                    [DELETED after configure.py — chmod 600 while alive]
│   │   # Written by orbit-provisioner/Ssh.cs:UploadAsync()
│   │   # Contains 19 secrets: AWS keys, CDA token, LDAP, K8s, signing, BMPM, Artifactory, Radar
│   ├── .ssh/
│   │   ├── id_rsa                      [orbit-provisioner's SSH key for VM access — root auth]
│   │   └── authorized_keys             [orbit-provisioner's public key — set during image bake]
│   ├── extend-disk.sh                  [pre-baked — called by disk.py in step 1]
│   ├── static-ip.sh                    [pre-baked — called by jenkins.py for static IP config]
│   └── jenkins_config/                 [staging area for JCasC files — pre-baked templates]
│       ├── jcasc/                      [16 JCasC YAML files with %PLACEHOLDER% tokens]
│       │   ├── jenkins.yaml
│       │   ├── security.yaml           [LDAP dual-config]
│       │   ├── authorization.yaml      [DELETED by step 10 after Jenkins loads it]
│       │   ├── kubernetes.j2           [Jinja2 → rendered by jcasc.py from Radar API]
│       │   ├── artifactory.j2          [Jinja2 → rendered by jcasc.py from Radar API]
│       │   ├── shared-libraries.j2     [Jinja2 → rendered with PIPELINE_COMMON_VERSION]
│       │   └── ...10 more yaml files
│       ├── jobs/
│       │   ├── removeIdleNodes.groovy          [Admin job: cron every 2h]
│       │   └── uploadConsoleTextToArtifactory.groovy [Admin job: manual]
│       └── netrc                       [Artifactory auth template — filled by secrets.py]
│
├── var/
│   ├── jenkins_config/                 [FINAL JCasC location — written by configure.py secrets.py]
│   │   ├── jcasc/
│   │   │   ├── jenkins.yaml            [%JENKINS_URL% replaced with product URL]
│   │   │   ├── security.yaml           [%LDAP_BIND_PASSWORD% replaced]
│   │   │   ├── kubernetes.yaml         [rendered from kubernetes.j2 with real image list]
│   │   │   ├── artifactory.yaml        [rendered from artifactory.j2 with real Artifactory URLs]
│   │   │   ├── shared-libraries.yml    [rendered: name=orbit, defaultVersion=2.37.x]
│   │   │   ├── ssh-credentials.yaml    [%SSH_PRIVATE_KEY% = freshly generated RSA-4096]
│   │   │   └── ...11 more yaml files
│   │   ├── pipeline-common/            [pre-baked, READ-ONLY (mode 555/dirs, 444/files)]
│   │   │   ├── vars/                   [~80 Groovy step files — the implicit 'orbit' library]
│   │   │   └── src/                   [Groovy classes for complex pipeline steps]
│   │   └── netrc                       [configured Artifactory auth]
│   └── lib/jenkins/
│       ├── plugins/                    [86 plugins + transitive dependencies, pre-baked]
│       │   ├── configuration-as-code.jpi
│       │   ├── kubernetes.jpi
│       │   ├── filesystem_scm.jpi      [mounts pipeline-common via FSSCM]
│       │   ├── clean-log-plugin.jpi    [custom: sanitized log endpoint]
│       │   ├── github-branch-build-strategies-plugin.jpi [custom: skip-if-green]
│       │   └── ...81 more
│       └── jobs/
│           ├── ADMIN/
│           │   ├── removeIdleNodes/
│           │   └── uploadConsoleTextToArtifactory/
│           └── ...product jobs registered by configureJobs()
│
├── etc/
│   ├── systemd/system/jenkins.service.d/
│   │   └── override.conf               [written by fixJavaOptions() step 3]
│   │       # -Xms2g -Xmx2g -XX:+UseG1GC
│   │       # -Dpermissive-script-security.enabled=no_security
│   │       # -Dcasc.reload.token={JcascReloadToken from payload.json}
│   │       # -Dhudson.TcpSlaveAgentListener.hostName={VM_IP}
│   │       # JENKINS_PREFIX=/product/{productName}/
│   └── orbit/  (via corporate CA install in 'centos' Ansible role)
│       └── chain.pem                   [corporate CA chain — downloaded from files.orbit.corp.entsec.com]
│
└── tmp/
    └── configure.log                   [all configure.py output — tee'd by orbit-provisioner]
```

**Who wrote what:**

| File/Dir | Written by | When |
|---|---|---|
| `/home/orbit/configure.py` + `scripts/` | Ansible 'orbit' role | Image bake |
| `/var/jenkins_config/pipeline-common/` | Ansible 'orbit' role | Image bake |
| `/var/lib/jenkins/plugins/` | Ansible 'jenkins' role | Image bake |
| `/home/orbit/payload.json` | orbit-provisioner `Ssh.cs:UploadAsync()` | Provision |
| `/var/jenkins_config/jcasc/*.yaml` | configure.py `secrets.py` | Boot via configure.py |
| `/var/jenkins_config/jcasc/kubernetes.yaml` | configure.py `jcasc.py` (Radar API + Jinja2) | Boot via configure.py |
| `/etc/systemd/…/override.conf` | configure.py `jenkins.py` | Boot via configure.py |
| `/etc/ssh/ssh_host_*` (new keypair) | configure.py `secrets.py` (ssh-keygen) | Boot via configure.py |
| `/tmp/configure.log` | orbit-provisioner (`tee` redirect) | Provision |
| Authorization entries in `authorization.yaml` → Jenkins internal | configure.py `auth.py` (Radar API) | Boot via configure.py |

### C.2 — Build Agent VM (NPS path, vSphere or GCP)

A build agent VM cloned by NPS from a PDS-templates vSphere template:

```
/
├── home/{user}/                    [template-defined user]
│   └── .ssh/authorized_keys        [orbit node SSH public key — injected via CDA createPod
│                                    PUBLIC_KEY parameter in orbit-pypeline helpers.py]
│
├── {automationDir}/                [set in PBJ, e.g. /home/orbit/ on Linux]
│   ├── NRA/                        [deployed by NPS setupNraFiles()]
│   │   ├── nra.jar (or .exe)       [the Native Rest Agent binary]
│   │   └── nra.conf                [port=7071, logging config]
│   └── nra.pid                     [written when NRA starts]
│
├── etc/
│   ├── yum.conf                    [proxy: http://proxy.trellix.com:3128 — from kickstart]
│   └── profile.d/
│       └── proxy.sh                [HTTP_PROXY env var — from kickstart template]
│
└── (build toolchain from PDS-templates Ansible playbook)
    ├── Java (JDK — version per template)
    ├── Git, Python3, curl, wget
    ├── Platform-specific compilers (gcc, cmake on Linux; MSVC on Windows)
    └── McAfee Agent (compliance requirement)
```

**Key difference from K8s container agents:** VM agents have NRA. Container agents don't — Jenkins connects to containers via SSH (listening on port 22 in the Dockerfile with `CMD ["/usr/sbin/sshd", "-D"]`).

### C.3 — Container Build Agent (K8s pod, orbit-docker path)

Container agents are built from orbit-docker's Dockerfiles. No NPS, no NRA, no payload.json:

```
Container filesystem (e.g. rhel81 image):

/
├── home/orbit/                     [orbit user: UID/GID 1000]
│   └── .ssh/
│       └── authorized_keys         [SSH public key baked into image at build time]
│                                   [from orbit-docker/rhel81/config/authorized_keys]
│
├── usr/
│   ├── local/
│   │   ├── bin/git                 [git 2.21 compiled from source — distro git too old]
│   │   └── orbit/pypeline/
│   │       └── orbit               [copied from k8-init-tools initContainer]
│   └── sbin/
│       └── sshd                    [started as CMD — Jenkins connects via SSH]
│
├── opt/
│   └── BullseyeCoverage/           [code coverage tool — installed via RPM in Dockerfile]
│
└── usr/share/java/
    └── java-11-openjdk/            [Java — installed via yum/apt in Dockerfile]

Environment variables (set in Dockerfile ENV):
  http_proxy=http://proxy.trellix.com:3128
  https_proxy=http://proxy.trellix.com:3128
  JAVA_HOME=/usr/lib/jvm/java-11-openjdk

sshd_config highlights (from __common__/Dockerfile.ssh):
  Port 22
  PasswordAuthentication no
  PubkeyAuthentication yes
  PermitRootLogin no
  AuthorizedKeysFile /home/orbit/.ssh/authorized_keys
```

**Connection flow:** Jenkins controller (on the master VM) connects to the pod via SSH using the `orbit_node_ssh` credential (RSA-4096 keypair generated at master provision time by configure.py). The pod's `authorized_keys` matches the master's public key — configured during image bake, consistent across all pods.

**orbit-pypeline arrival:** The `k8-init-tools` initContainer runs first, copies the `orbit` binary into a shared `emptyDir` volume, then exits. The build container mounts the same volume and finds `orbit` at `/usr/local/orbit/pypeline/orbit` (symlinked to PATH).

---

## Cross-System Quick Reference

| Question | orbit-provisioner answer | PDS-NPS answer |
|---|---|---|
| What triggers it? | AMQP message from Radar | `java -jar nps.jar --guid X --step ORBIT_PROV` via CDA |
| Transport | RabbitMQ (AMQP) | JQM HTTP REST on port 9090 |
| Language | C# .NET 8 | Groovy/Java |
| Cloud targets | GCP only | vSphere, AWS, GCP, Parallels, WADK |
| VM type | GCP n2-standard-* with LVM disk | vSphere clone / GCP clone / AWS AMI |
| Configures VM how? | SSH + SFTP payload.json + configure.py | NRA binary deployed; JCasC not involved |
| Reports status to | Radar (direct REST calls) | JQM (step status) + ePortal (reportIn/freeLease) |
| VM ready signal | configure.py exit code 0 | NRA responds on port 7071 |
| Retry on failure | SSH: 12 retries × 10s | waitForNra: polls up to 15 minutes |
| Message loss on crash | Yes (autoAck:true) | No (JQM retains job; NPS can be re-invoked) |
| HotSpare support | No (every VM fully provisioned) | Yes (bake + consume sub-modes) |
| Snapshot support | No | Yes (POSTPROVISION, POSTDEPLOY, HOTSPARE) |

---

*Next: [Ticket 20](20-radar-deep-dive.md) — Radar internals: the 36-controller REST API, build record lifecycle, product registry, and the Radar → AMQP → orbit-provisioner chain from the Radar side.*
