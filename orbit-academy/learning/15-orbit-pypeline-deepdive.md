# Ticket 15: orbit-pypeline — The CLI That Does The Work

> **Prerequisites:** [03 — Build Node Provisioning](03-build-node-provisioning.md), [04 — Two-Agent Dance](04-two-agent-dance.md), [05 — Radar Overview](05-radar-overview.md)

---

## Layer 1 — The Foundation (explain it to a 10th grader)

### What is orbit-pypeline?

Every Jenkins pipeline step that actually *does* something — request a build node, sign a file, run a virus scan, talk to Radar — runs through a single Python CLI called **orbit-pypeline**.

Think of it like the crew's toolkit. The Jenkins pipeline (written in Groovy) is the project manager handing out work orders. orbit-pypeline is the actual toolbox — it contains a wrench, a screwdriver, a multimeter. When the pipeline says "scan this workspace for viruses," it runs `orbit avscan scan-workspace`. When it says "provision a build node," it runs `orbit nps provision-node`.

```
 Groovy pipeline
       │
       │  calls
       ▼
 orbit <subcommand> <subsubcommand> [args]
       │
       ├──  orbit avscan scan-workspace  →  runs McAfee scanner, uploads log, reports to Radar
       ├──  orbit nps provision-node     →  requests VM from NPS, waits, returns IP
       ├──  orbit nps connect-node       →  tells Windows VM to connect to Jenkins
       ├──  orbit nps release-node       →  frees the lease when done
       ├──  orbit radar create-build     →  creates a Radar build record
       ├──  orbit signing sign-file      →  signs executables (Windows, Mac, Linux)
       ├──  orbit http <request.json>    →  makes an HTTP call (used when Groovy can't)
       └──  orbit version               →  prints installed version
```

The CLI runs in two physical locations:
- **Pypeline container** (K8s pod on the Jenkins master host) — orchestration commands that talk to Radar, NPS, and CDA
- **Build node VM** — scan, sign, and artifact operations that need to touch the actual built files

### How is it installed?

The shell wrappers (`orbit` on Linux/Mac, `orbit.cmd` on Windows) handle everything:

1. Check `ORBIT_PYPELINE_VERSION` environment variable (set by Jenkinsfile)
2. If `APP_HOME/venvs/{version}/` doesn't exist, create a Python virtual environment
3. Install from Trellix's internal Artifactory PyPI
4. Run `python -m orbit_pypeline "$@"`

This means every build uses a pinned version — no drift, no "it works on my machine."

---

## Layer 2 — The Intermediate View (how it actually works)

### CLI architecture: argparse dispatch

orbit-pypeline uses **argparse** (Python standard library), not click or typer. The entry point is `orbit_pypeline/main.py`:

```python
# orbit_pypeline/main.py
def main():
    parser = argparse.ArgumentParser(prog='orbit', ...)
    subparsers = parser.add_subparsers()

    # Each module registers its own subcommand and sub-subcommands
    avscan.add_parser(subparsers)   # → orbit avscan [scan-workspace|scan-location|scan-build]
    http.add_parser(subparsers)     # → orbit http <request_file> <response_file>
    nps.add_parser(subparsers)      # → orbit nps [provision-node|connect-node|release-node]
    radar.add_parser(subparsers)    # → orbit radar [create-build|update-build|create-bom|...]
    signing.add_parser(subparsers)  # → orbit signing [sign-file|...]
    version.add_parser(subparsers)  # → orbit version

    args = parser.parse_args()

    # Environment flag: dev/qa/prd/prod — normalizes 'prd' → 'prod'
    if 'environment' in args:
        if args.environment == 'prd':
            args.environment = 'prod'
        env.setenv(args.environment)
        del args.environment

    # Logging: rotating file at $WORKSPACE/.orbit/orbit-pypeline.log
    # maxBytes=5MB, backupCount=10, level from -L/--log-level flag

    # Invoke the function set by parser.set_defaults(func=...)
    if 'func' in args:
        func = args.func
        del args.func
        if 'split_args' in args:
            # split_args=True → pass each arg as a keyword argument
            del args.split_args
            func(**vars(args))           # used by: version
        else:
            func(vars(args))             # used by: everyone else (payload dict)
    else:
        parser.print_help(); exit(1)
```

**The `split_args` convention:** Most subcommands receive a single `payload` dict (all CLI args bundled together). The `version` command uses `split_args=True` so it can be called as `main()` with no arguments — it just reads from `pkg_resources`.

### Critical bootstrap: NETRC clearing

Before any module runs, `orbit_pypeline/__init__.py` fires:

```python
# orbit_pypeline/__init__.py
from orbit_pypeline.lib.common.os import is_posix
import os

temp_folder = '/tmp' if is_posix() else 'C:\\Windows\\TEMP'
os.environ['NETRC'] = ''   # <-- critical: clears NETRC at import time
```

**Why this matters:** Jenkins sets up `.netrc` with Artifactory credentials so `pip install` works. If `requests` sees a `.netrc` file, it will inject those credentials into *every* HTTP call the CLI makes — including calls to Radar, NPS, and signing services. Clearing the env var prevents this credential leakage without touching the file itself.

### Lazy config: Radar as config store

All CDA endpoint URLs, timeouts, and API keys live in Radar, not in config files. The `config.py` module fetches them lazily on first use:

```python
# orbit_pypeline/lib/common/config.py
values = None   # module-level singleton

def get_value(key):
    global values
    if values is None:
        # Fetches ALL ORBIT_PYPELINE config from Radar in one call
        values = build_configuration.get_values_for_group('ORBIT_PYPELINE')
    return values[key]  # raises KeyError if missing — fails loud

def get_env_or_value(key):
    # Env var wins over Radar config (useful for local testing)
    return os.environ[key] if os.getenv(key, False) else get_value(key)
```

Keys fetched from Radar include: `CDA_WIN_CONFIGID`, `CDA_LINUX_CONFIGID`, `CDA_POLLING_WAIT`, `CDA_POLLING_RETRIES`, and more.

### Radar authentication: 3-tier priority

```python
# orbit_pypeline/lib/radar/common/auth.py
def get_token(environment):
    # Tier 1: direct token in env var
    token = os.getenv('RADAR_TOKEN')
    if token:
        return token

    # Tier 2: token path in env var → read file
    token_file = os.getenv('RADAR_TOKEN_FILE')
    if token_file:
        return open(token_file).read().strip()

    # Tier 3: username/password auth
    account_type = os.getenv('RADAR_ACCOUNT', 'USER')   # USER or SERVICE
    if account_type == 'SERVICE':
        return authenticate_service(...)  # POST /membership/authenticateservice
    else:
        return authenticate(...)          # POST /membership/authenticate
```

### HTTP session reuse

All HTTP calls go through a wrapper that maintains a persistent `requests.Session()`:

```python
# orbit_pypeline/lib/common/requests.py
_session = requests.Session()
atexit.register(_session.close)   # cleaned up on process exit

def get(url, **kwargs):
    return _session.get(url, **kwargs)
# ... post, put, delete, patch follow same pattern
```

This gives connection pool reuse — important for the signing service which may make dozens of API calls during a single file upload.

### Proxy routing: internal vs cloud

Two proxy helpers control whether calls go through the corporate proxy:

```python
# orbit_pypeline/lib/common/proxy_exceptions.py
def no_proxy():
    # Bypasses proxy for internal calls (Radar, NPS, CDA)
    return {'http': '', 'https': ''}

def use_proxy():
    # Routes through corporate proxy for cloud signing S3 uploads
    return {
        'http': 'http://proxy.ess.gslb.entsec.com:9090',
        'https': 'http://proxy.ess.gslb.entsec.com:9090'
    }
```

---

## Layer 3 — The Advanced View (every subcommand in depth)

### `orbit version`

**What:** Prints the installed package version. No args, no payload.

**Code:**
```python
# orbit_pypeline/lib/version/main.py
def main():
    print(pkg_resources.require('orbit_pypeline')[0].version)
```

**Version format:** `{BUILDVERSION}.{ORBIT_BUILD_NUMBER}` — set at package build time from Jenkins env vars. Example: `5.2.1.47`. The `.47` is the Jenkins build number.

**Failure mode:** `DistributionNotFound` if orbit_pypeline isn't installed as a package (e.g., running from source without `pip install -e .`).

---

### `orbit http` — The Groovy-to-Python HTTP Bridge

**What:** Enables Groovy pipeline code to make authenticated HTTP calls through Python's `requests` library. Groovy writes a JSON request file, calls `orbit http`, reads back a JSON response file.

**Why this exists:** Groovy's built-in HTTP client (`HttpURLConnection`, `JsonSlurper`) can be cumbersome for complex auth flows, and the Jenkins sandbox restricts many Java HTTP libraries. Python's `requests` is simpler and already knows the Orbit proxy settings.

**Interface contract:**

```
orbit http <request_file> <response_file>
```

Request file schema (written by Groovy):
```json
{
  "url": "https://radar.orbit.corp.entsec.com:8080/v1/api/...",
  "method": "GET",
  "headers": {"Content-Type": "application/json"},
  "params": {"key": "value"},
  "json": {"body": "field"},
  "data": null
}
```

Response file schema (written by Python, read by Groovy):
```json
{
  "status": 200,
  "body": {"result": "..."}
}
```

**Code:**
```python
# orbit_pypeline/lib/http/helpers.py
def parse_request_options(request_file):
    with open(request_file, 'r', encoding='utf-8') as file:
        data = json.load(file)
        data['headers'] = parse_dict(data, 'headers')  # default {}
        data['params'] = parse_dict(data, 'params')    # default {}
        data['json'] = data.get('json', None)
        data['data'] = data.get('data', None)
        add_credentials(data)   # inject auth headers
        return data

def add_credentials(data):
    # Priority: BEARER token → BASIC username/password
    token = os.getenv('REQUEST_TOKEN')
    if token:
        data['headers']['Authorization'] = f'Bearer {token}'
    else:
        username = os.getenv('REQUEST_USERNAME')
        password = os.getenv('REQUEST_PASSWORD')
        if username and password:
            creds = base64.b64encode(f"{username}:{password}".encode()).decode()
            data['headers']['Authorization'] = f'Basic {creds}'

def write_response(response, response_file):
    payload = {'status': response.status_code}
    content_type = response.headers.get('content-type', '')
    if content_type.startswith('application/json'):
        payload['body'] = response.json()
    else:
        payload['body'] = response.text
    with open(response_file, 'w') as file:
        json.dump(payload, file)
```

**Failure modes:**
- Request file missing/malformed → `FileNotFoundError` / `json.JSONDecodeError` before any HTTP call
- `url` field missing → `KeyError` in `parse_request_options`
- Server returns non-2xx → response file still written with the actual status code (caller must check `status`)
- Response file location unwritable → `PermissionError`

---

### `orbit nps` — Node Provisioning

**Subcommands:** `provision-node`, `connect-node`, `release-node`

#### `provision-node`

**What:** Sends a `createPod` request to CDA, then polls until the node is ready (or times out and auto-releases).

**Full createPod payload (annotated):**

```python
# orbit_pypeline/lib/nps/helpers.py — get_payload()
{
    'Config_Id': config.get_value(f'CDA_{node_os}_CONFIGID'),
    # ^ Radar-fetched ID that maps to the correct VM template in vSphere.
    #   e.g. CDA_WIN_CONFIGID → Windows 10 x64 image, CDA_LINUX_CONFIGID → CentOS 7.
    #   Different per environment (QA vs PROD use different vSphere clusters).

    'Execute_Inputs': {
        'Type': 'LEASE',
        # ^ Tells CDA this is a time-limited lease, not a permanent allocation.
        #   LEASE nodes are auto-freed when the lease expires (24h hard ceiling
        #   enforced in node.groovy on the Jenkins side — not configurable here).
    },

    'Modify_Inputs': {
        'Cost_Center_Info': {
            'Cost_Center':    cost_center_details['CostCenter'],
            'Business_Group': cost_center_details['BusinessGroup'],
            'Business_Unit':  cost_center_details['BusinessUnit'],
            # ^ Billing allocation. Retrieved from a separate CDA cost center API.
            #   Without this, CDA rejects the request.
        },
        'Product_Changes': [],
        # ^ Always empty — placeholder for product-specific image customizations
        #   that are not used in the standard flow.

        'Machine_Changes': [{
            'Name':   options['label'],        # e.g. 'win10-x64', 'debian11-x64'
            # ^ The build-node label from the Jenkinsfile. Must match a label CDA
            #   knows about; mismatches cause silent failures where CDA provisions
            #   the wrong image.
            'Action': 'singlevm',              # always 'singlevm' (one VM per request)
            'Attributes': {
                'cpus':   cpu,                 # int, e.g. 4
                'memory': memory * 1024,       # converted GB→MB, e.g. 8192 for 8GB
                # ^ Memory must be in MB; the Groovy caller passes GB; conversion
                #   happens here so callers don't need to know CDA's unit convention.
            }
        }],

        'User_Parameters': {
            'OrbitProduct':  options['product_name'],
            # ^ Product name string (e.g. 'ProTeTo'). Appears in CDA audit logs
            #   and Radar build records for cost attribution.

            'ORBIT_ENV':     options['vsphere_folder'],
            # ^ One of: DEV, STAGE, PROD, TEST. Controls which vSphere folder
            #   the VM is created in. Pipelines pass this from $ORBIT_ENV env var.

            'PUBLIC_KEY':    public_key,
            # ^ SSH public key from ORBIT_NODE_PUBLIC_SSH env var. CDA injects it
            #   into the VM's authorized_keys so the pypeline container can SSH in
            #   without a password. Missing key → SSH connections fail silently.
        }
    }
}
```

**Polling loop:**
```python
def wait_for_node(job_guid):
    wait    = int(config.get_value('CDA_POLLING_WAIT'))      # seconds between polls
    retries = int(config.get_value('CDA_POLLING_RETRIES'))   # max attempts

    ready = is_node_ready(job_guid)
    while not ready and retries > 0:
        time.sleep(wait)
        ready = is_node_ready(job_guid)
        retries -= 1

    if not ready:
        release_node(job_guid)   # auto-release to avoid lease leak
        raise TimeoutError('Timed out while waiting for the node.')
```

**Failure modes:**
- `CDA_*_CONFIGID` missing from Radar config → `KeyError` from `config.get_value`
- `ORBIT_NODE_PUBLIC_SSH` env var unset → `None` injected as `PUBLIC_KEY` → VM provisions but SSH fails
- CDA returns non-ready status after all retries → `TimeoutError` + auto-release (no leaked lease)
- CDA request rejected (wrong cost center, malformed label) → HTTP 4xx from CDA API

#### `connect-node`

**What:** For Windows VMs only. Tells the provisioned VM to connect its JNLP agent to the Jenkins master.

**Code:**
```python
# orbit_pypeline/lib/nps/connect_node.py
def main(payload):
    # Every Windows Orbit VM runs a small HTTP server on port 9092.
    # We POST a command string to it — the VM executes it as a Windows cmd.
    url = f"http://{payload['ip_address']}:9092/v1.0/execute"
    command = [
        'C:\\windows\\system32\\cmd.exe', '/c', 'start',
        'C:\\Users\\Orbit\\Desktop\\connect-agent-to-jenkins.cmd',
        payload['jenkins_url'],   # e.g. https://jenkins-qa.orbit.corp.entsec.com/
        payload['node_name'],     # Jenkins node name (pre-registered)
        payload['jnlp_secret'],   # JNLP authentication secret from Jenkins
    ]
    return requests.post(url, data=' '.join(command), proxies=no_proxy())
```

**Linux/macOS connect flow:** SSH-based — handled in Groovy (`pypeline.groovy`), not Python.

**Failure modes:**
- Port 9092 not reachable (firewall, VM not fully booted) → `ConnectionRefusedError`
- Wrong `jnlp_secret` → VM connects but Jenkins rejects it; node appears offline
- `ip_address` field missing from payload → `KeyError`

#### `release-node`

**What:** Calls CDA `freeLease` to return the VM to the pool. Called at end of build or on timeout.

---

### `orbit radar` — Radar Integration

**Subcommands** (non-exhaustive):

| Subcommand | Purpose |
|---|---|
| `create-build` | Create a Radar build record (returns build ID) |
| `update-build` | Advance build status/milestone |
| `create-bom` | Create Bill of Materials record |
| `update-bom` | Add entries to a BOM |
| `create-verdir` | Create verified directory entry |
| `add-test-result` | Post test pass/fail counts |
| `add-code-coverage` | Post coverage metrics |

**Environment routing:**
```python
# orbit_pypeline/lib/radar/common/url.py
def get_base_url(environment):
    if environment == 'prod':
        return 'https://radar.orbit.corp.entsec.com:8080/v1/api/'
    else:
        return f'https://radar-{environment}.orbit.corp.entsec.com:8080/v1/api/'
        # dev  → https://radar-dev.orbit.corp.entsec.com:8080/v1/api/
        # qa   → https://radar-qa.orbit.corp.entsec.com:8080/v1/api/
```

**Failure modes:**
- Wrong `-E` environment flag → calls wrong Radar instance; build records created in wrong DB
- Token expired (Radar tokens have limited TTL) → HTTP 401; retry with fresh token
- Missing required fields → HTTP 422 with field-level validation errors

---

### `orbit signing` — File Signing

**What:** Signs executables, libraries, and packages. Supports Windows (authenticode, SHA2), macOS (Apple signing), and Linux (kernel module signing). Routes to **cloud** or **on-premises** signing infrastructure based on Radar configuration.

#### Routing decision: cloud vs on-prem

```python
# orbit_pypeline/lib/signing/signers/sign_file.py
def main(payload):
    sign_type = payload['sign_type']   # e.g. 'sha2', 'masign', 'linux_kernel'

    # Ask Radar: is this signing type hosted in the cloud?
    service = radar.get_signing_service(sign_type)
    # GET /signing/service?Type={sign_type} → {"IsCloud": true/false, "ServiceUrl": "..."}

    if service['IsCloud']:
        os.environ['SIGNING_SERVICE_API_BASE'] = service['ServiceUrl']
        _sign_cloud(payload)
    else:
        fs_client.sign_file.main(payload)
```

#### Cloud signing path

```
Upload file chunks (5MB multipart, S3 presigned URLs)
    → finalize_upload()
    → poll get_signing_status(group) [15 retries, 2s backoff]
    → download_signed_file()
        if file_difference=True:
            apply bsdiff4 binary patch   # patch not full file
        else:
            write full signed file
```

Key detail: cloud signing returns a *binary diff* (bsdiff4 format), not the full signed file. This reduces transfer size for large binaries.

```python
# orbit_pypeline/lib/signing/common/signer.py
def download_signed_file(signed_url, original_file, output_file):
    response = requests.get(signed_url, proxies=use_proxy())  # uses corporate proxy
    if response.json().get('file_difference'):
        # Apply binary patch to original file
        bsdiff4.file_patch_inplace(original_file, patch_data)
    else:
        with open(output_file, 'wb') as f:
            f.write(response.content)
```

**Failure states:** `['failed', 'error']` in `get_signing_status` response → raise immediately (do not keep polling).

#### On-premises signing path (fs_client)

```
POST multipart to signFile → returns {uuid: filepath} map
    → poll getSignStatus every 10s [timeout = signing_timeout * 10 seconds]
    → GET getFile (handles extension transforms: .masign, .sia_csr_sign, .elf_sign)
    → MD5 verification (64KB chunks)
```

Server selection:
```python
# orbit_pypeline/lib/signing/fs_client/utils/url.py
def get_signing_server(sign_type):
    mac_types   = ['masign', 'sia_csr_sign']
    linux_types = ['elf_sign', 'linux_kernel']

    if sign_type in mac_types:
        return config.get_value('MACOS_SIGNING_SERVER')   # Mac signing host
    elif sign_type in linux_types:
        return config.get_value('LINUX_SIGNING_SERVER')   # Linux signing host
    else:
        return config.get_value('WINDOWS_SIGNING_SERVER') # Windows default
```

Authentication uses a module-level token cache (POST to `{server}:4567/token` once per session).

**Failure modes:**
- `signing_timeout` too low for large files → polling exits before signing completes → stale file
- bsdiff4 patch applied to wrong base file → corrupted output (silent — no checksum on cloud path)
- MAC signing: `customCert:'fireeye'` + `configuration:'CURRENT'` required in payload; missing → `KeyError`

---

### `orbit avscan` — Antivirus Scanning

**Subcommands:** `scan-workspace`, `scan-location`, `scan-build`

**What:** Runs the McAfee/Trellix AV scanner against build artifacts. Downloads fresh DAT files from McAfee's update servers, runs the scan, uploads the log to Artifactory, and reports to Radar. If malware is detected, powers off the build node.

#### DAT file management

```python
# orbit_pypeline/lib/avscan/dat/download.py
DAT_CACHE_MAX_AGE = 24 * 60 * 60   # 1 day in seconds

def get_dat_file(os_type):
    cache_path = get_cache_path(os_type)  # OS-specific temp location
    if is_cache_valid(cache_path):        # modified < 24h ago
        return cache_path
    # Download fresh DAT from update.nai.com
    url = f'https://update.nai.com/products/datfiles/4.x/naidat.ini'
    # ... download, extract to temp, cache
    return cache_path
```

#### Scan lifecycle

```python
# orbit_pypeline/lib/avscan/scanners/scan_workspace.py
def main(payload):
    # 1. Tell Radar: scan is In Progress
    radar.update_build_status(build_id, 'InProgress')

    # 2. Run scanner binary with DAT file and log file
    # AV binary path and scan flags are OS-specific constants:
    # Windows: C:\Program Files\...\scan32.exe --ANALYZE --RPTALL {DATFILE} {LOGFILE}
    # Linux:   /usr/local/uvscan/uvscan --analyze --rptall --dat {DATFILE} {LOGFILE}
    result = run_scanner(dat_file, log_file, workspace)

    # 3. Record DAT version in Radar
    radar.update_dat_version(build_id, dat_version)

    # 4. Upload scan log to Artifactory (if configured)
    if payload.get('log_upload_url'):
        artifactory.upload(log_file, payload['log_upload_url'])

    # 5. Handle result
    if result.detections:
        # MALWARE FOUND: power off the node immediately, then raise
        nps.power_off(payload['node_name'])
        raise MalwareDetectedError(result.detections)

    elif result.returncode != 0:
        # Scanner error (not a detection): respect KeepFailedNode
        if payload.get('keep_failed_node'):
            nps.keep_node(payload['node_name'])
        else:
            nps.release_node(payload['node_name'])
        raise ScannerError(result.stderr)

    else:
        # Success: set Successful in Radar, release node
        radar.update_build_status(build_id, 'Successful')
        nps.release_node(payload['node_name'])
```

**Failure modes:**
- DAT download server unreachable → uses stale cache if < 24h old; fails if cache expired
- Scanner binary missing from PATH → `FileNotFoundError` before scan starts
- Malware detected → node powered off immediately (not just released — destroyed so malware can't spread)
- Scanner exits non-zero without detection → treated as infrastructure failure, not malware

---

## AWS Secrets Manager integration

For Artifactory credentials, orbit-pypeline checks AWS Secrets Manager before falling back to environment variables:

```python
# orbit_pypeline/lib/aws/secrets.py
import boto3

def get_secret(secret_name):
    client = boto3.client("secretsmanager")
    # Region from env var AWS_DEFAULT_REGION or IAM role — not hardcoded

    secret_response  = client.get_secret_value(SecretId=secret_name)
    describe_response = client.describe_secret(SecretId=secret_name)

    # Username is stored as a TAG on the secret, not in the secret value itself
    tags = describe_response.get('Tags', [])
    username = next(
        (tag['Value'] for tag in tags
         if tag['Key'] == 'jenkins:credentials:username'),
        None
    )
    if not username:
        raise ValueError("The username has no value or is missing.")

    return username, secret_response["SecretString"]
```

**Design note:** Storing the username as a tag (not in the secret value) means the secret value can be rotated without changing the username reference. It also means listing secret names gives you usernames — they're not considered sensitive.

**Credential resolution order for Artifactory:**
```python
# orbit_pypeline/lib/artifactory/artifactory_credentials.py
def get_credentials(instance_name):
    try:
        # Try AWS Secrets Manager first
        secret_name = config.get_value(f'ARTIFACTORY_{instance_name.upper()}_SECRET')
        return aws_secrets.get_secret(secret_name)
    except Exception:
        # Fall back to env vars: ARTIFACTORY_USERNAME_<INSTANCE>, ARTIFACTORY_PASSWORD_<INSTANCE>
        username = os.environ[f'ARTIFACTORY_USERNAME_{instance_name.upper()}']
        password = os.environ[f'ARTIFACTORY_PASSWORD_{instance_name.upper()}']
        return username, password
```

---

## Shell wrapper bootstrap sequence

### Linux/Mac (`orbit` bash script)

```bash
#!/bin/bash
# 1. Require ORBIT_PYPELINE_VERSION
if [ -z "$ORBIT_PYPELINE_VERSION" ]; then
    echo "ORBIT_PYPELINE_VERSION is not set"; exit 1
fi

# 2. Version-pinned venv path
VENV_DIR="$APP_HOME/venvs/$ORBIT_PYPELINE_VERSION"

# 3. Create venv if it doesn't exist
if [ ! -d "$VENV_DIR" ]; then
    /usr/local/orbit/python/bin/python -m venv "$VENV_DIR"
    # Install from Trellix Artifactory internal PyPI index
    "$VENV_DIR/bin/pip" install orbit-pypeline==$ORBIT_PYPELINE_VERSION \
        --index-url https://artifactory.trellix.com/artifactory/api/pypi/pypi/simple
fi

# 4. Run
"$VENV_DIR/bin/python" -m orbit_pypeline "$@"
```

### Windows (`orbit.cmd`)

Same logic, Windows paths:
- Python: `C:\Tools\orbit-pypeline\Python3\python.exe`
- Venvs: `%APP_HOME%\venvs\%ORBIT_PYPELINE_VERSION%\`

### Docker (Dockerfile)

```dockerfile
FROM python:3.9.18-alpine
RUN addgroup -S orbit && adduser -S orbit -G orbit -u 1000
# Pypeline is bootstrapped during image build (not at runtime)
# .netrc is deleted after pip install to prevent credential persistence
RUN pip install orbit-pypeline && rm -f ~/.netrc
```

---

## Package dependencies

| Package | Version | Role |
|---|---|---|
| `boto3` | 1.34.159 | AWS Secrets Manager for credentials |
| `bsdiff4` | 1.2.4 | Apply binary patches from cloud signing |
| `requests` | 2.31.0 | All HTTP calls (session-based) |
| `requests-toolbelt` | 1.0.0 | Multipart streaming for file uploads |
| `setuptools` | 75.1.0 | Package metadata (version lookup) |

Python ≥ 3.9 required.

---

## Command tree (complete)

```
orbit
├── version
├── http  <request_file>  <response_file>
├── nps
│   ├── provision-node  -E <env>  --label <label>  --os <os>  ...
│   ├── connect-node    -E <env>  --ip-address <ip>  --node-name <name>  ...
│   └── release-node    -E <env>  --job-guid <guid>
├── radar
│   ├── create-build     -E <env>  [many fields]
│   ├── update-build     -E <env>  --build-id <id>  --status <status>
│   ├── create-bom       -E <env>  ...
│   ├── update-bom       -E <env>  ...
│   ├── create-verdir    -E <env>  ...
│   ├── add-test-result  -E <env>  ...
│   ├── add-code-coverage  -E <env>  ...
│   └── [more — see orbit radar -h]
├── signing
│   └── sign-file  -E <env>  --sign-type <type>  --file <path>  ...
└── avscan
    ├── scan-workspace  -E <env>  --build-id <id>  --workspace <path>  ...
    ├── scan-location   -E <env>  ...
    └── scan-build      -E <env>  ...
```

`-E` / `--environment` is required for all subcommands except `version` and `http`.

---

> **See also:** [03-build-node-provisioning.md](03-build-node-provisioning.md) for the full createPod flow in context. [04-two-agent-dance.md](04-two-agent-dance.md) for where orbit-pypeline runs (pypeline pod vs build node). [radar-api.md](../../.claude/knowledge/radar-api.md) for the full Radar API surface.
