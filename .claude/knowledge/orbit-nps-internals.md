# NPS Internals — Node Provisioning Service

> **Source repo**: `repos/PDS-NPS/` (branch: `master`)
> **Last explored**: 2026-07-17
> **Purpose**: Provisions Jenkins build-node VMs (and test-pod VMs for CDA builds) across vSphere, AWS, GCP, and Parallels. NPS is **not** the Jenkins controller provisioner — that is orbit-provisioner. NPS provisions the *build agents* and *test infrastructure pods*.

---

## 1. Entry Point and Architecture

### Build System
- **Build tool**: Gradle, Groovy/Java fat JAR
- **Main class**: `com.mcafee.mis.aasdk.ProvJob` (`mainClassName` in `build.gradle`)
- **Default Gradle task**: `provJobEntryPoint` — runs via `javaexec`
- **Distribution artifact**: `fatZip` task — packages fat JAR + `configs/` + `appLayer/` + `bin/` + `scripts/` + shell scripts into a zip

### Command-line Parameters
NPS is invoked with these params (declared in `build.gradle`, parsed in `ProvJob.main()`):

| Param | Purpose |
|---|---|
| `--guid` | Job GUID (used to fetch PBJ from JQM) |
| `--step` | Step name to execute (e.g. `NPS_PROV`, `ORBIT_PROV`, `BUILD_CTRL`) |
| `--task` | Task type |
| `--jqmFqdn` | JQM hostname |
| `--podType` | Pod type (e.g. `ORBIT_NODE`, `CDA`) |
| `--propsFile` | Path to properties file |
| `--outputFile` | Path to output file |
| `--snapshotName` | Snapshot name (for snapshot steps) |
| `--osVersion` | OS version override |
| `--podNumber` | Pod number override |

### Key Dependencies
- **yavijava** (`lib/yavijava-7.0.00.jar`) — local shadow JAR for VMware VIM25 API
- **sshj 0.33** — SSH for Linux/Mac file transfers
- **smbj 0.10** — SMB/Windows file transfers
- **Apache HttpClient 4.5.13** — JQM, ePortal, RM REST calls
- **AWS SDK v2 ec2 2.25.0** — `software.amazon.awssdk.services.ec2`
- **google-cloud-compute BOM 26.72.0** — `com.google.cloud.compute.v1`
- **Splunk 1.6.5** — telemetry after each app install
- **JGit 5.11** — Git operations (Jenkinsfile/SCM cloning)
- **Bouncy Castle 1.65** — crypto/TLS
- **jcraft jsch 0.1.55** — SFTP fallback

### Package Structure (top-level)
```
src/main/groovy/com/mcafee/mis/aasdk/
  ProvJob.groovy              ← main entry point (2960 lines)
  common/
    Constants.groovy          ← all platform enums (~1700 lines)
    Core.groovy               ← AASDK singleton (config, logging)
    MachineInfo.groovy        ← per-VM metadata from PBJ
    NetworkAdapter.groovy
    GcpRestHelper.groovy
    http/                     ← HttpBuilder, decorators
  os/
    Machine.groovy            ← per-machine ops (provision + NRA + files)
    OSLayer.groovy            ← pod-level orchestration
    provision/
      Provision.groovy        ← interface all provisioners implement
      VSphere.groovy          ← VMware vSphere (yavijava VIM25)
      VSphereBase.groovy
      AWS.groovy              ← Amazon EC2 (AWS SDK v2)
      AWSBase.groovy
      GCP.groovy              ← Google Cloud Compute v1
      GCPBase.groovy
      Parallels.groovy        ← Parallels for Mac
      WADK.groovy             ← Windows ARM Dev Kit
      NoOperation.groovy      ← No-op (for testing/passthrough)
      vsphere/VCenterBase.groovy
      aws/AWSBase.groovy
      gcp/GCPBase.groovy
    remoting/
      NRAgent.groovy          ← NRA HTTP REST client
      Files.groovy            ← file transfer (SSH/SMB/NRA)
  app/
    AppLayer.groovy           ← deployment orchestration
    AppLayerHelper.groovy
    DeployerLoader.groovy
    Deployer.groovy           ← base class for all deployers
    applications/
      Application.groovy      ← generic .exe/.msi/.rpm/.deb/.dmg installer
      Extension.groovy        ← ePO extension checkin
      Package.groovy          ← ePO package checkin
      AppServer.groovy        ← ISO/appliance installer base
      BackendService.groovy
      EPO.groovy              ← ePO server install
      HXAgent*.groovy         ← Fireeye HX agent variants
      LinuxKernels*.groovy    ← Linux kernel build node setup
      NodeProv.groovy         ← Orbit node provisioning appLayer
      PDSProv.groovy          ← PDS provisioning appLayer
      (100+ product-specific classes)
    epo/
      EPORemoteCommands.groovy
  sdk/
    AASDKService.groovy       ← Jetty HTTP servlet container
    AASDKHttpServlet.groovy
    v1/
      Job/
        BuildDone.groovy      ← releases build mutex in RM
        LeasePod.groovy
        PostResults.groovy
        UpdateIpAddresses.groovy
      PodDeployment/
        ProvisionPod.groovy
        DeployAppLayer.groovy
        CleanupEnvironment.groovy
        CreateSnapShot.groovy
        RevertToSnapShot.groovy
        ValidatePod.groovy
      PodInfo/
        GetMachines.groovy
        GetCredentials.groovy
        GetEpoDetails.groovy
      PodMgmt/
        AddMachines.groovy
        CheckInPackage.groovy
        DeployPackageToEndPoints.groovy
        PodSnapshotCreate.groovy
        PodSnapshotRevert.groovy
      Build/
        SetPromotionState.groovy
      (100+ product SDK endpoints)
```

---

## 2. Step Dispatch — What ProvJob Does

`ProvJob.main()` → `bigTryCatch()` → switch on `--step`:

| Step name | Method | Purpose |
|---|---|---|
| `NPS_PROV` | `NPS_PROV(outputFile)` | Provision CDA test pod (multi-VM environment) |
| `BUILD_CTRL` | `jobBuildController(outputFile)` | Deploy controller appLayer after pod is up |
| `CLEAN_ENV` | `jobReapPod(outputFile)` | Tear down / clean environment |
| `NPS_DESTROY` | `NPS_DESTROY(outputFile)` | Destroy pod VMs |
| `ORBIT_PROV` | `ORBIT_PROV()` | Provision Jenkins build node (HotSpare or standard) |
| `RED_MOVE` | `RED_MOVE()` | Migrate VMs to isolated red-zone vCenter |
| `RED_CONF` | `RED_CONF()` | Configure machines in red zone |
| `NPS_SNAPSHOT_*` | `createPodReuseSnapshot()` | Create pod reuse snapshot (POSTPROVISION or POSTDEPLOY) |

---

## 3. The Pod Build JSON (PBJ) — Central Data Document

NPS fetches the **PBJ** (Pod Build JSON) from JQM by GUID at startup via `bootstrapPBJ()`. It is POSTed as `{guid}.json` to the working directory. All machine configuration, credentials, and deployment items come from this document.

### Top-level PBJ fields
```json
{
  "jobGuid": "...",
  "aasdkPort": 7071,
  "automationDir": "C:\\Automation",
  "automationName": "Nimbus",
  "automationType": "CstStaging",
  "baseSnapshotName": "Base",
  "createSnapshots": true,
  "createSnapshotNamePrefix": "...",
  "VCenterInfo": { ... },
  "machines": [ ... ],
  "networks": [ ... ],
  "clusters": [ ... ],
  "datastores": [ ... ],
  "appLayer": [ ... ],
  "GEO": "...",
  "cdaPodNumbers": [ ... ],
  "cdaResources": { ... },
  "appLayerCacheLocation": "...",
  "allowPerMachineOverride": true
}
```

### `machines[]` entry fields
```json
{
  "name": "pod42-ctrl01",
  "masterVM": "Win2019-Base-Template",
  "role": "controller",
  "provisioning": "vsphere",
  "os_type": "WINDOWS",
  "os_version": "WIN2K19",
  "bitness": "X64",
  "memory": 8192,
  "cpus": 4,
  "ip": "10.x.x.x",
  "managed": true,
  "delayProvision": false,
  "bootOrder": 0,
  "deploymentItems": [
    {
      "artifactID": "MA-10.7.0",
      "artifactType": "Application",
      "cdaProductID": 123
    }
  ]
}
```

### `appLayer[]` entry fields (top-level product stacks)
```json
{
  "Name": "ENS",
  "Version": "10.7.0.1234",
  "BlsBuildId": "build-9999",
  "BlsProjectId": "project-42",
  "BuildSearchInfo": { "ProductName": "ENS", "ProductVersion": "10.7", "cdaProductID": 456 },
  "Folder": "\\\\share\\builds\\ENS\\10.7",
  "ResolvedBAS": {
    "BAS": {
      "Applications": [ ... ],
      "Extensions": [ ... ],
      "Packages": [ ... ]
    }
  }
}
```

---

## 4. NPS_PROV Flow (CDA Test Pod Provisioning)

```
NPS_PROV(outputFile)
  ↓
bootstrapPBJ()          ← GET PBJ JSON from JQM by GUID
setJobInProgress()      ← mark INPROGRESS in JQM + ePortal
handlePodReuse()
  ├── New pod: inject NPS_SNAPSHOT_POSTPROV + NPS_SNAPSHOT_POSTDEPLOY steps into JQM queue
  └── Rebuilt pod: revertToSnapshot(baseSnapshotName)
resetIpAddressesInJson  ← clear stale IPs from PBJ
setupNraFiles()         ← stage NRA binaries for each machine
if (!rebuilt):
  removeAllVmsFromDc()  ← clean up any lingering VMs
  Thread.start("ProvMach") { osLayer.provisionEntirePod() }  ← parallel VM clone+config
  join thread
DNS verification loop:
  tracert + nslookup per machine, retry every 60s up to 10 minutes
  (skipped for ORBIT_NODE pod type)
updatePropertiesFile()  ← write IPs / names to propsFile
postUpdatedPbjToJqm()  ← PATCH PBJ with real IPs back to JQM

FINALLY block:
  addJobQueueData()
  BuildDone.callBuildDone()   ← POST /builddone to RM (release build mutex)
  finishStep()                ← mark COMPLETED/FAILED in JQM + ePortal
```

---

## 5. ORBIT_PROV Flow (Jenkins Build Node Provisioning)

Used for provisioning Jenkins build-agent VMs. Supports two sub-modes: **HotSpare create** and **HotSpare consume**.

### HotSpare Create (pre-baking warm VMs)
```
ORBIT_PROV (isHotSpareCreate=true)
  ↓
setupNraFiles()
checkVMExists()          ← if VM already exists, skip
if not found:
  provisionEntirePod()   ← clone + configure VM
  createSnapshotEx(HOTSPARE)  ← snapshot the ready VM
  powerOn()
  waitForNra()           ← block until NRA HTTP endpoint responds
  freeLease()            ← call ePortal freeLease to store as warm spare
```

### HotSpare Consume (assign existing warm VM)
```
ORBIT_PROV (isHotSpareConsume=true)
  ↓
findVMByMoRefId()        ← locate warm spare VM by moRef
rename VM to target name
waitForNra()             ← NRA already running from bake step
→ node immediately available
```

### Standard ORBIT_PROV (no HotSpare)
```
ORBIT_PROV (neither flag set)
  ↓
provisionEntirePod()     ← full provision from template
waitForNra()             ← wait for NRA
→ node ready
```

**Important**: NPS does NOT directly register the agent with Jenkins. NPS confirms the VM is alive by verifying NRA responds (`waitForNra()`). The Jenkins connect-back (JNLP agent or SSH connection) is handled externally by orbit-pypeline / the Jenkins controller after NPS signals completion.

DNS checks are skipped for `ORBIT_NODE` pod type (line 2277 in ProvJob.groovy).

---

## 6. Pod Reuse and Snapshot System

Three snapshot types managed via `Constants.PODREUSE_SNAPSHOTNAMES`:

| Snapshot | When Created | Purpose |
|---|---|---|
| `HOTSPARE` | ORBIT_PROV HotSpare create | Warm spare for immediate build-node assignment |
| `POSTPROVISION` | After NPS_PROV VM clone, before appLayer | Reuse for new builds needing same OS baseline |
| `POSTDEPLOY` | After full appLayer deployment | Reuse for builds needing same software stack |

**Dynamic step injection**: For new pods, NPS calls JQM to dynamically inject `NPS_SNAPSHOT_POSTPROV` and `NPS_SNAPSHOT_POSTDEPLOY` into the step queue. For rebuilt pods, `handlePodReuse()` reverts the snapshot instead of reprovisioning.

**RM snapshot permission**: Before creating any snapshot, NPS calls `BuildDone.callGetSnapshotPermission()` → GET `/snapshotpermission` on RM to check concurrency limits.

---

## 7. Cloud Provider Abstraction

All provisioners implement `Provision.groovy` interface. Machine selection is in `Machine.getProvision()` based on `MachineInfo.provisioning` enum value.

### Provision Interface
```groovy
interface Provision {
    boolean reboot()
    boolean resetHard()
    boolean shutdown() / shutdownAsync()
    boolean powerOn(checkFirst, resetIfNotReady)
    boolean powerOnAsync(checkFirst)
    boolean powerOff()
    boolean provision()           // create VM from template/AMI
    boolean delete()              // destroy VM
    boolean isValid()
    boolean isPoweredOn()
    Boolean setEfiBoot()
    Boolean setDiskIOPs(iopsLimit)
    String getEsxHostName()
    String getIpAddress(timeout)
    ArrayList<String> getIpAddresses()
    ArrayList<NetworkAdapter> getNetworkAdapters()
    String getName()
    long startProgramInGuest(mapProgramSpec)
    int getExitCode(process, userName, password)
    String getCloneTicket()
    int checkIfVMExists()         // -1=error, 0=absent, 1=exists
}
```

### VSphere (`VSphere.groovy extends VSphereBase implements Provision`)
- Uses yavijava VIM25 API (`lib/yavijava-7.0.00.jar`) for vCenter interaction
- Key ops: `primeThePump(machines)`, `createFolderStructureInVSphere()`, `deletePodFolder()`, `DeletePodByNumber(podNumber)`, `migrateMachine(destVC, destDC, destCluster, destDatastore, destVLAN)`
- Snapshot support: full snapshot tree (HOTSPARE/POSTPROVISION/POSTDEPLOY)
- `migrateMachine()` is used by `RED_MOVE` step to move VMs cross-vCenter into isolated red-zone network

### AWS (`AWS.groovy extends AWSBase implements Provision`)
- Uses `software.amazon.awssdk.services.ec2`
- `provision()` → `createEc2()`
- `delete()` → `terminateInstance()` + `deleteAllVolumes()` + `deleteAllSnapshots()` + orphan volume/snapshot cleanup
- `getIpAddress()` returns `instance.privateIpAddress()`
- `getAMI()` returns `m_machineInfo.getMorId()` (morId field repurposed as AMI ID in AWS context)

### GCP (`GCP.groovy extends GCPBase implements Provision`)
- Uses `com.google.cloud.compute.v1.InstancesClient`
- `checkIfVMExists()` → `InstancesClient.get(projectId, zone, instanceName)`, catches `NotFoundException`
- `isGuestAgentRunning()` polls serial port for `"GCEGuestAgent: GCE Agent Started"` string
- `provision()` → checks instance doesn't already exist → `createInstance()`
- VMPowerState enum: `STAGING`, `RUNNING`, `STOPPING`, `TERMINATED`
- `getIpAddress()` → `instance.getNetworkInterfaces(0).getNetworkIP()` (private IP)
- Snapshot support: `createSnapshot(name)`, `deleteSnapshot(name)`, `revertToSnapshot(snapName)`, `deleteAllSnapshots()`
- `setEfiBoot()` → `updateShieldedConfig()` (shielded instance config)
- `setDiskIOPs()` not implemented on GCP

### Parallels (`Parallels.groovy implements Provision`)
- For Mac build nodes
- Provisions Parallels virtual machines on Mac hosts

### WADK (`WADK.groovy implements Provision`)
- Windows ARM Dev Kit provisioning

### NoOperation (`NoOperation.groovy implements Provision`)
- Passthrough / testing — no actual cloud ops performed

---

## 8. NRA — Native Rest Agent

NRA is an HTTP REST agent deployed onto provisioned VMs. It is the **primary remote execution mechanism** — NPS deploys it, waits for it, then uses it for all subsequent command execution and file operations.

### NRA Paths by OS
| OS | NRA location |
|---|---|
| Windows | `{automationDir}\NRA\` |
| Linux | `{automationDir}/` |
| Mac | `{automationDir}/NRA/` |

### NRA URL
- Dev/stage: `http://{ip}:{aasdkPort}` (port from PBJ `aasdkPort`, default 7071)
- Production: FQDN-based URL

### Key NRAgent methods (`NRAgent.groovy`)
- `waitForNra(timeoutSeconds)` — polls NRA HTTP endpoint until it responds (used by both ORBIT_PROV and NPS_PROV)
- `execute(cmd, timeoutMin, waitForResult)` — run command on remote VM
- `getMachineIp()` — fetches IP from `m_prov.getNetworkAdapters()`
- File upload / download — transfers files to/from remote VM

### Log message on NRA arrival
```
"NRA has arrived." (line 1615 ProvJob.groovy)
"NRA never appeared." (line 1618 ProvJob.groovy — triggers failure)
```

---

## 9. AppLayer — Software Deployment Framework

After VMs are provisioned, `AppLayer` deploys the product software stack. Orchestrated by `AppLayer.groovy`, executed by per-type `Deployer` subclasses.

### Deployer types

| Class | Artifact extension | Install method |
|---|---|---|
| `Application` | `.exe`, `.bat` | cmd /c |
| `Application` | `.msi` | msiexec /i |
| `Application` | `.msu` | wusa + wuauserv restart |
| `Application` | `.rpm` | rpm |
| `Application` | `.tar.gz` | yum/dpkg |
| `Application` | `.deb` | dpkg |
| `Application` | `.dmg` | custom dmginstall.sh script |
| `Application` | `.ps1` | powershell -File |
| `Application` | `.hexlic` | file copy only |
| `Extension` | ePO extension | ePO REST checkin |
| `Package` | ePO package | ePO productInstallOrUpgrade |
| `AppServer` | ISO/appliance | role-specific subclass |
| `BackendService` | — | backend service deploy |

### Application install timeout
- Default: **1800 seconds** (30 minutes) per artifact
- `RebootIfNeeded()`: reboots if `REBOOT` attribute present, waits up to **1200 seconds** for comeback, retries 3×

### Parallel execution
`Application.doInstall()` uses `ExecutorServiceHelper` for parallel multi-machine installs.

### Splunk telemetry
After each install, `Application` sends telemetry to Splunk (install result, timing, artifact name).

### AppLayer deployment routing
```
AppLayer.deployToEndpoints()
  ├── cloud (AWS) path
  └── on-prem (ePO-based) path:
      groupDeployToEndpointsOnPrem()
        → deploy MA first (McAfee Agent, required by ePO)
        → deploy other packages via ePO productInstallOrUpgrade()
```

### Custom AppServer subclass loading
`getAppServerForAppLayerItem()` dynamically loads a product-specific `AppServer` subclass by `artifactId` at runtime. Hundreds of products have their own `AppServer` implementation in `app/applications/`.

---

## 10. OSLayer — Pod-Level Orchestration

`OSLayer.groovy` sits between `ProvJob` and individual `Machine` instances. It orchestrates multi-VM operations.

- Static `m_machines: ArrayList<Machine>` — all machines in the pod
- Constructor iterates `m_aasdk.Config.machineInfos` to build the machine list
- Key methods:
  - `getMachines(includeController)` — filter machine list
  - `getMachinesByRole()` — filter by ROLE_TYPE
  - `getMachinesByOSType()` — filter by OSTYPE
  - `provisionEntirePod()` — clone all VMs in parallel from template
  - `powerOnVMs()` — power on all VMs
  - `revertToSnapshot()` — revert all VMs to named snapshot
  - `deleteSnapshotChildren()` — clean up child snapshots
  - `createSnapshotEx(snapshotType)` — create pod reuse snapshot
  - `setupNraFiles()` — stage NRA binaries on all machines
  - `deployNRA()` — deploy NRA to all VMs
  - `rebootMachines()` — reboot all or subset
  - `updatePropertiesFile()` — write IP/name mapping to propsFile
  - `deleteMachines()` — destroy all VMs

---

## 11. External Service Interactions

### JQM (Job Queue Manager)
Central orchestration service. NPS is a JQM worker.

| NPS call | HTTP verb | Purpose |
|---|---|---|
| `bootstrapPBJ()` | GET | Fetch PBJ JSON by GUID |
| `setJobInProgress()` | POST/PUT | Mark step INPROGRESS |
| `finishStep()` | POST/PUT | Mark COMPLETED/FAILED/TIMEDOUT |
| `injectSteps()` | POST | Inject NPS_SNAPSHOT steps into queue |
| `postUpdatedPbjToJqm()` | PATCH | Update PBJ with real IPs after provision |

### ePortal
Secondary coordination system.

| NPS call | Purpose |
|---|---|
| `doEportalReportIn()` | Report step status at start and end |
| `freeLease()` | For ORBIT_PROV HotSpare: call ePortal to store warm spare |

### Resource Manager (RM)
Manages pod storage/reuse concurrency. All RM calls go through `BuildDone.callResourceManager()` with `JobGUID` header, 5 retries.

| RM endpoint | HTTP verb | Purpose |
|---|---|---|
| `/builddone` | POST | Release build concurrency mutex |
| `/getpodnumber` | GET | Look up pod number for GUID |
| `/releasehost` | POST | Free the actual host slot |
| `/storepod` | POST | Ask RM if storage is allowed |
| `/storedpod/{bool}` | POST | Notify RM of storage outcome |
| `/snapshotpermission` | GET | Check if allowed to snapshot (concurrency limit) |

---

## 12. Key Constants and Enums (Constants.groovy)

### PROVISION_TYPE (line 842)
`WADK`, `AWS`, `AZURE`, `GCP`, `VSPHERE`, `VSPHERE_WINARM`, `PARALLELS`, `NO_OP`

### ROLE_TYPE (line 873)
Full list (each has: id, desc, AppServer class name, product name, path search string, delayProvision flag, isInfrastructure flag):

`ACTIVEDIRECTORY`, `AGENTHANDLER`, `APPCREATOR`, `ATDSERVER`, `ATDINSTALL`, `ATD`, `CLIENT`, `CONTROLLER`, `DATABASE`, `DXLBROKER`, `EPO`, `HXSERVER`, `NXSERVER`, `VXSERVER`, `EXSERVER`, `CMSSERVER`, `MVISION_EPO`, `MARSERVER`, `MWG`, `TDMSERVER`, `TIESERVER`, `SWG`, `INTEROPJMS`, `INTEROPJMA`, `IOL`, `INTEROPREAPER`, `INTEROPCAAS`, `INTEROPBSTAR`, `BLS`, `BAX`, `SIEM`, `SOSERVER`, `EDRSERVER`, `EXCHANGESERVER`, `VLANROUTER`, `STAGEDEVONLY`, `UNKNOWN`

Common roles in real PBJs: `controller`, `epo`, `client`, `database`, `dxlbroker`, `marserver`, `tieserver`, `interopjms`

### FATAL_CATEGORY (line 969)
`INFRASTRUCTURE_FAILURE`, `DEPENDENT_INFRASTRUCTURE_FAILURE`, `INVALID_CONFIG_FAILURE`, `SOFTWARE_DEPLOYMENT_FAILURE`, `TEST_WRAPPER_FAILURE`, `FORCE_FAILURE`, `SUCCESS`, `UNKNOWN`

### FATAL_MESSAGE (line 996)
Template-based error codes used in JQM reporting. Format: `%%ITEM%%` and `%%TARGET%%` placeholders. Examples:
- `NRADEPLOY` — "Failed to deploy the Native Rest Agent to %%ITEM%% %%TARGET%%"
- `PROVISION` — "Failed to Provision %%ITEM%% on %%TARGET%%"
- `APPLAYERDEPLOY` — "Deploy Failure - %%ITEM%% to %%TARGET%%"
- `AASDKDEPLOY` — "Failed to Install or Start AASDK Service"
- `VSPHERE` — "VSphere failure."

### PODREUSE_SNAPSHOTNAMES (line 1456)
`HOTSPARE`, `POSTPROVISION`, `POSTDEPLOY`

### POD_TYPE (line 1539)
`ORBIT_NODE` — checked in ProvJob line 2277 to skip DNS verification

### OSTYPE (line ~50)
`WINDOWS`, `MAC`, `LINUX`, `UNKNOWN`

### OSVERSION (~40+ versions)
`WINXP`, `WIN7`, `WIN8`, `WIN81`, `WIN10`, `WIN11`, `WIN2K3`, `WIN2K8`, `WIN2K8R2`, `WIN2K12`, `WIN2K12R2`, `WIN2K16`, `WIN2K19`, `WIN2K22`, `CENTOS6X`, `CENTOS7X`, `CENTOS8X`, `REDHAT6X`, `REDHAT7X`, and more

### NETWORK_TYPE
`CDA_IPv4`, `CDA_IPv6`, `CDA_DUAL`, `RED_INFRA`, `ORBIT_IPv4`, `AWS`, `GCP`, `CDA_GCP_IPv4`, `ORBIT_GCP`

### Domain constants
```groovy
CDAonCDADomain   = "cda.bea.lab"
EdeDomain        = "ede.bea.lab"
corpzoneDomain   = "corpzone.internalzone.com"
entsecDomain     = "corp.entsec.com"
```

---

## 13. Configuration Files

### `configs/infrastructure/`
vCenter connection JSON files:
- `bancda-vc01.json`, `cda-vc01.json`, `cda-vc02.json`, `cda-vc03.json`

### `configs/schemas/`
JSON schemas for PBJ validation (v1–v4):
- `credentials.json.schema`
- `machines.json.schema`
- `properties.json.schema` (v1–v3)
- `environment.json.schema` (v1 only)

### `configs/mocks/unitmock1.json`
Representative full PBJ document (3395 lines). Contains a realistic multi-machine pod: controller + EPO + SQL server + client VMs + DXL broker + TIE server + MAR server + interop JMS. Used for unit testing.

### `configs/properties/` and product-specific JSON files
Per-product configuration (100+ product JSON configs) providing default install parameters, paths, and behavior overrides.

---

## 14. RED_MOVE / RED_CONF Steps

For "red zone" isolated-network testing:

**RED_MOVE**: Migrates VMs cross-vCenter using `VSphere.migrateMachine(destVC, destDC, destCluster, destDatastore, destVLAN)`. Changes VLAN, renames machines, waits for NRA to re-appear on new network.

**RED_CONF**: Configures machines after move to red zone (network reconfiguration, credential updates).

---

## 15. SDK HTTP Servlet Layer

NPS embeds a Jetty HTTP server (`AASDKService.groovy` + `AASDKHttpServlet.groovy`). The `sdk/v1/` servlet classes expose NPS functionality as REST endpoints to callers (orbit-pypeline, JQM, external consumers):

Key servlet groups:
- **Job**: `BuildDone`, `LeasePod`, `PostResults`, `UpdateIpAddresses`
- **PodDeployment**: `ProvisionPod`, `DeployAppLayer`, `CleanupEnvironment`, `CreateSnapShot`, `RevertToSnapShot`, `ValidatePod`
- **PodInfo**: `GetMachines`, `GetCredentials`, `GetEpoDetails`
- **PodMgmt**: `AddMachines`, `CheckInPackage`, `DeployPackageToEndPoints`, `PodSnapshotCreate`, `PodSnapshotRevert`
- **Build**: `SetPromotionState`

---

## 16. Relationship to Other Orbit Components

| Component | Relationship |
|---|---|
| **orbit-pypeline** | Python CLI that triggers NPS steps. After NPS signals node ready, orbit-pypeline connects Jenkins agent. Drives ORBIT_PROV step sequence. |
| **Radar** | Records build metadata. NPS build steps are tracked as Radar build records. Radar routes provisioning requests to NPS via AMQP (for orbit-provisioner path) but for NPS directly, JQM is the orchestrator. |
| **JQM (Job Queue Manager)** | NPS's primary orchestrator. JQM provides the PBJ, receives step status updates, manages the multi-step queue including injected snapshot steps. |
| **ePortal** | Secondary status coordination. NPS reports step start/end to ePortal. HotSpare free-lease calls also go to ePortal. |
| **Resource Manager (RM)** | Concurrency gating for pod builds. NPS calls RM to release build mutex (`builddone`), free host slots (`releasehost`), and check snapshot concurrency (`snapshotpermission`). |
| **orbit-provisioner** | Separate service — provisions GCP Jenkins **controller** VMs via Radar→AMQP→GcpProvisioner. NPS provisions **build-agent** VMs. These are distinct systems. |
| **Jenkins** | NPS provisions the VMs that become Jenkins agents. NPS does not register agents — the JNLP connect-back or SSH connection is handled by Jenkins/orbit-pypeline after NPS completes. |

---

## 17. Common Failure Modes

| Symptom | FATAL_MESSAGE code | Root cause |
|---|---|---|
| NRA never responds | `NRADEPLOY` | VM booted but NRA binary failed to start; firewall blocking port 7071; wrong automationDir path |
| DNS check timeout | `DEPENDENT_INFRASTRUCTURE` | vCenter DHCP not registering IP in DNS within 10 min window |
| Clone failed | `PROVISION` / `VSPHERE` | Template snapshot locked, insufficient datastore space, vCenter API timeout |
| AppLayer deploy timeout | `APPLAYER_TIMEOUT` | Installer hung; 1800s default — check if REBOOT needed mid-install |
| RM builddone fails | `JQM_FAILURE` | RM unreachable; retries 5× with 3s sleep |
| Snapshot permission denied | — (RM returns 404/non-200) | Too many concurrent snapshots; RM concurrency limit hit |
| HotSpare VM not found | — | moRefId in PBJ points to deleted/renamed VM; HotSpare bake step may have failed |

---

## Quick Reference

| Question | Answer |
|---|---|
| What is NPS? | Groovy/Java fat JAR that provisions VMs for Jenkins builds and CDA test pods |
| Main class | `com.mcafee.mis.aasdk.ProvJob` |
| How is NPS invoked? | `java -jar nps.jar --guid {guid} --step {step} --jqmFqdn {host} ...` |
| Where does it get its data? | PBJ JSON fetched from JQM by GUID |
| How does it execute remote commands? | In-VM agent HTTP endpoint on PBJ `aasdkPort` (default 7071, the AASDK service). **Note (2026-12-14):** Orbit's Windows JNLP hand-off uses a different port: `orbit-pypeline nps connect-node` POSTs to **:9092**. Linux and Mac nodes skip that wait and use SSH. See `orbit-platform-deep-dive.md` §8. |
| What cloud providers? | vSphere (VMware), AWS (EC2), GCP (Compute v1), Parallels (Mac), WADK (ARM) |
| Does NPS register Jenkins agents? | No — NPS confirms NRA is up; Jenkins connect-back is handled by orbit-pypeline |
| What is HotSpare? | Pre-provisioned warm VMs available for instant assignment (snapshot → powerOn → store) |
| What is RM? | Resource Manager — concurrency gating service for pod build slots |
| Where are pod reuse snapshots? | HOTSPARE, POSTPROVISION, POSTDEPLOY (injected as dynamic JQM steps) |
