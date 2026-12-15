# Ticket 20: Jenkins Infrastructure — Master Image, Plugins, Docker

> **Prerequisites**: [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md) — read that first. This ticket goes one level deeper: actual source code, full annotated configs, Docker image hierarchy. It assumes you know what a Jenkins master is and how configure.py fits in.

---

## What This Ticket Covers

Ticket 02 explains the *what* and *why* of Jenkins master provisioning. This ticket covers the *how* at source-code level:

1. **The golden image pipeline** — Packer HCL, Ansible role execution, artifact pre-packaging
2. **configure.py in detail** — every module's actual logic, the secrets flow, the Radar calls
3. **Docker image hierarchy** — how build container images are assembled from fragments
4. **Plugin landscape** — the 10 most important plugins, their JCASC config blocks, and why each one matters

---

## Part A: The Golden Image Pipeline

### Where the code lives

```
repos/orbit-jenkins-master-legacy/
├── packer.pkr.hcl                    # Packer build definition
├── playbook.yml                      # Ansible entry point (6 roles)
├── plugins.yml                       # 86 plugin names (no versions — resolved at build)
├── packaging/
│   └── pack.sh                       # Offline packager: downloads RPM + plugins → Artifactory
├── ubuntu2404/
│   └── Dockerfile                    # Docker image that runs packer+ansible during CI
└── roles/
    ├── centos/                        # OS foundation: orbit user, Java, firewall
    ├── compliance/                    # McAfee agent installation
    ├── jenkins/                       # Jenkins RPM + plugins (from pre-packaged bundle)
    ├── agent/                         # GCP Ops Agent (log shipping)
    ├── geerlingguy.jenkins/           # Community role: service lifecycle
    └── orbit/                         # Core Orbit config: JCasC, scripts, pipeline-common
        ├── tasks/main.yml
        └── files/
            ├── configure.py           # Boot-time entry point
            ├── scripts/               # 10 Python modules imported by configure.py
            ├── jcasc/                 # 16 config files (13 static YAML + 3 Jinja2 .j2)
            └── jobs/                  # Admin Groovy job scripts
```

### The pre-packaging step — air-gapped from the internet

Before Packer can bake an image, **all artifacts must already be downloaded**. The GCP VMs used for baking have no internet access. `packaging/pack.sh` runs first (on a machine with internet access) and uploads everything to Artifactory:

```bash
# packaging/pack.sh (simplified)
JENKINS_RPM_URL="https://pkg.jenkins.io/redhat-stable/jenkins-2.541.1-1.1.noarch.rpm"
PLUGIN_MANAGER="https://github.com/jenkins-infra/plugin-installation-manager-tool/releases/download/2.13.2/jenkins-plugin-manager-2.13.2.jar"

# Download the Jenkins RPM
curl -fsSL "$JENKINS_RPM_URL" -o jenkins-2.541.1-1.1.noarch.rpm

# Resolve all plugin dependencies from plugins.yml and download them
java -jar jenkins-plugin-manager-2.13.2.jar \
    --plugin-file plugins.yml \
    --output /tmp/plugins/

# Copy in custom Orbit .hpi plugins (built from orbit-jenkins-plugins repo)
cp clean-log-plugin.hpi /tmp/plugins/
cp github-branch-build-strategies-plugin.hpi /tmp/plugins/

# Rename .hpi → .jpi (Jenkins expects .jpi internally)
rename 's/\.hpi$/.jpi/' /tmp/plugins/*.hpi

# Upload to Artifactory as a versioned package
jfrog rt upload /tmp/plugins/ ORBIT_TEST-local/ORBIT-JENKINS-PACKAGE-${VERSION}/
```

**Why this matters:** Jenkins masters bake completely offline. No network call to `plugins.jenkins.io` ever happens during VM image creation.

### The Packer HCL — annotated

```hcl
# packer.pkr.hcl
packer {
  required_plugins {
    googlecompute = { version = ">= 1.0.0",  source = "github.com/hashicorp/googlecompute" }
    ansible       = { version = ">= 1.0.0",  source = "github.com/hashicorp/ansible" }
  }
}

source "googlecompute" "orbit-jenkins" {
  project_id   = "svc-orbit-dev-11"          # Images always baked in dev project
  zone         = "us-central1-a"
  machine_type = "e2-medium"                  # 2 vCPU, 4GB RAM — only used during bake
  disk_size    = 40                           # GB; extend-disk.sh grows this at provision time

  source_image_family = "rocky-linux-9"       # Base OS (Rocky = CentOS successor, RHEL-compatible)
  ssh_username        = "packer"              # Temporary user Packer uses during the bake

  # Security: no public IP, no external access
  # Only reachable via Google IAP tunnel during bake
  use_iap             = true
  use_internal_ip     = true
  omit_external_ip    = true

  image_name   = "${var.template_name}-${replace(var.template_version, ".", "-")}"
  image_family = "orbit-jenkins-server"

  # Labels applied to the GCE image
  image_labels = {
    released     = "false"   # set to "true" by .orbit/PromoteTemplate after QA validation
    env          = "dev"
  }
}

build {
  sources = ["source.googlecompute.orbit-jenkins"]

  # Single provisioner: run Ansible playbook against the GCE VM
  provisioner "ansible" {
    playbook_file = "playbook.yml"
    extra_arguments = [
      "-e", "PIPELINE_COMMON_VERSION=${var.pipeline_common_version}",
      "-e", "ADMIN_PASS=${var.admin_pass}",
      "-e", "ARTIFACTORY_URL=${var.artifactory_url}",
      # ...plus 5 other Artifactory + package version vars
    ]
  }

  # After Ansible finishes: create a GCE instance template from the baked image
  # This template is what orbit-provisioner uses when creating new VM instances
  post-processor "shell-local" {
    command = <<EOT
      gcloud compute instance-templates create \
        ${var.template_name}-${replace(var.template_version, ".", "-")} \
        --source-instance-template=orbit-jenkins-base \
        --project=svc-orbit-dev-11
    EOT
  }
}
```

**Key insight:** The instance template created at the end is what `orbit-provisioner` passes to `InsertInstance()`. When a team gets a new Jenkins master, GCP clones this template into a new VM — same disk, same OS, same software. No OS install happens at provision time.

### The CI image that runs Packer

Running Packer requires `gcloud`, `ansible`, and `packer` itself. Rather than installing these on a Jenkins build agent, there's a dedicated Docker image:

```dockerfile
# repos/orbit-jenkins-master-legacy/ubuntu2404/Dockerfile
FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/ubuntu2404:v1.2.0

ENV HTTP_PROXY="http://proxy.ess.gslb.entsec.com:9090"
ENV HTTPS_PROXY="http://proxy.ess.gslb.entsec.com:9090"

# Packer 1.15.0
RUN curl "https://releases.hashicorp.com/packer/1.15.0/packer_1.15.0_linux_amd64.zip" -o packer.zip \
    && unzip packer.zip && mv packer /usr/local/bin

# Packer plugins (installed as the orbit user, stored in ~/.config/packer/plugins)
RUN su - orbit -c 'packer plugins install github.com/hashicorp/googlecompute v1.2.1' \
    && su - orbit -c 'packer plugins install github.com/hashicorp/ansible'

# Google Cloud SDK
RUN curl https://packages.cloud.google.com/apt/doc/apt-key.gpg | gpg --dearmor > /usr/share/keyrings/cloud.google.gpg \
    && echo "deb [signed-by=/usr/share/keyrings/cloud.google.gpg] https://packages.cloud.google.com/apt cloud-sdk main" \
       >> /etc/apt/sources.list.d/google-cloud-sdk.list \
    && apt-get update && apt-get install google-cloud-cli jq openjdk-17-jre ansible -y
```

This image runs inside the Jenkins multibranch pipeline for `orbit-jenkins-master-legacy`. The Jenkinsfile kicks off `pack.sh` (packaging stage) then `packer build` (bake stage) inside this container.

### What Ansible does — role by role

**Role 1: `centos`** — OS hardening and dependencies

Creates the `orbit` user who owns all runtime scripts:
```yaml
- name: Create orbit user
  user:
    name: orbit
    password: "{{ ADMIN_PASS | password_hash('sha512') }}"
    shell: /bin/bash
    groups: wheel

- name: Allow orbit sudo without password
  lineinfile:
    path: /etc/sudoers.d/orbit
    line: 'orbit   ALL=(ALL)   NOPASSWD: ALL'
```

Installs Java 21 (Jenkins runtime) and Python 3 packages that `configure.py` needs:
```yaml
- name: Install Java
  yum:
    name: java-21-openjdk

- name: Install configure.py dependencies
  pip:
    name: [gitpython, requests, requests_ntlm, jinja2, cryptography]
    executable: pip3
```

Firewall: allows only internal subnets (no public internet access):
```yaml
# Port 8080 internal only (Jenkins UI reachable only from proxy + management)
# Port 50000 internal (JNLP for build agents connecting to master)
allowed_cidrs:
  - 10.25.64.0/24    # Management / reverse proxy
  - 10.25.128.0/19   # Build nodes (Orbit 1 vSphere)
  - 10.25.160.0/23   # Build nodes (Orbit 2 vSphere)
  - 10.25.96.0/20    # CDA build nodes
  - 10.26.0.0/17     # CDA build nodes (newer range)
  - 10.17.182.0/24   # GCP Dev subnet
  - 10.17.183.0/24   # GCP Prod subnet
```

**Role 2: `compliance`** — McAfee Agent v5.8.0-161. Corporate policy: every server VM must have endpoint security. No business logic; pure compliance requirement.

**Role 3: `jenkins`** — installs from pre-packaged bundle

```yaml
# Downloads pre-packaged tarball from Artifactory (not from jenkins.io)
- name: Download Jenkins package
  get_url:
    url: "{{ ARTIFACTORY_URL }}/ORBIT_TEST-local/ORBIT-JENKINS-PACKAGE-{{ JENKINS_VERSION }}/..."
    dest: /tmp/jenkins-package.tar.gz

# Install the pre-downloaded RPM (no yum repo needed)
- name: Install Jenkins RPM
  yum:
    name: /tmp/jenkins-2.541.1-1.1.noarch.rpm
    state: present

# Rsync pre-downloaded plugins into Jenkins plugin directory
- name: Install plugins
  synchronize:
    src: /tmp/plugins/
    dest: /var/lib/jenkins/plugins/
    rsync_opts: ["--chown=jenkins:jenkins"]

# Create the config directories configure.py expects
- name: Create JCasC directory
  file:
    path: /var/jenkins_config/jcasc/
    state: directory
    owner: orbit
    group: orbit
```

**Role 4: `agent`** — GCP Ops Agent with a custom log pipeline:
```yaml
# Custom pipeline: watches Jenkins log, groups Java stack traces, extracts log level
receivers:
  jenkins_logs:
    type: files
    include_paths: [/var/log/jenkins/*.log]
processors:
  multiline_java:       # groups "at com.example.Foo" lines with their parent exception
    type: parse_multiline
    match_any: ['^\d{4}-\d{2}-\d{2}']
  parse_jenkins:
    type: parse_regex
    regex: '^(?P<time>\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2})\.\d{3}.*\[id=\d+\]\s+(?P<severity>\w+)\s+(?P<message>.*)'
```

**Role 5: `geerlingguy.jenkins`** — A single-purpose community role. Used here ONLY to start the Jenkins service and wait for it to initialize after installation. The playbook sets `jenkins_repo_url: false` to prevent it from trying to add the public Jenkins yum repo (not needed since RPM is already installed).

**Role 6: `orbit`** — The core role. Places all files that configure.py reads at boot:

```yaml
# Stage JCASC files with %PLACEHOLDER% tokens (configure.py replaces them)
- name: Copy JCasC templates
  copy:
    src: "{{ item }}"
    dest: /home/orbit/jenkins_config/jcasc/
  with_fileglob: [files/jcasc/*]

# Place the 10-module Python application
- name: Copy configure.py
  copy:
    src: files/configure.py
    dest: /home/orbit/configure.py
    mode: '0744'

- name: Copy Python modules
  copy:
    src: "{{ item }}"
    dest: /home/orbit/scripts/
  with_fileglob: [files/scripts/*.py]

# Bake pipeline-common into the image (read-only)
- name: Sync pipeline-common
  synchronize:
    src: files/pipeline-common/
    dest: /var/jenkins_config/pipeline-common/
    rsync_opts: ["--chmod=D555,F444", "--chown=orbit:orbit"]

# Patch the version string inside global.groovy to match this bake's version
- name: Stamp pipeline-common version
  replace:
    path: /var/jenkins_config/pipeline-common/vars/global.groovy
    regexp: "(public final def getBuildSystemVersion\\(\\) \\{ ')[^']+'"
    replace: "\\1{{ lookup('env','PIPELINE_COMMON_VERSION') }}'"

# Make pypeline available on PATH
- name: Add pypeline to PATH
  copy:
    dest: /etc/profile.d/orbit_pypeline.sh
    content: 'PATH=$PATH:/usr/local/orbit/pypeline'
```

---

## Part B: configure.py — The Boot-Time Configuration Engine

### Module map

```
/home/orbit/
├── configure.py          # Entry point: calls the 10 steps in order
└── scripts/
    ├── __init__.py
    ├── constants.py       # Path constants (SOURCE/TARGET_CONFIG_FOLDER, JENKINS_URL)
    ├── payload.py         # Reads + validates payload.json (19 secrets + metadata)
    ├── disk.py            # Extends /dev/sda partition (PROVISION only)
    ├── secrets.py         # Copies JCasC files, replaces %PLACEHOLDER% tokens
    ├── ssh_keys.py        # Generates RSA-4096 keypair for node SSH auth
    ├── jenkins.py         # Patches systemd override, restarts Jenkins, polls readiness
    ├── auth.py            # Fetches LDAP users from Radar, patches authorization.yaml
    ├── jcasc.py           # Renders kubernetes.j2 + artifactory.j2, replaces config tokens
    ├── radar.py           # All Radar API calls (GET/POST with Bearer token)
    ├── jobs.py            # Calls Radar createJobsForProduct
    ├── pypeline.py        # Fetches pypeline version from Radar, triggers install
    ├── proxies.py         # Returns {'http': None, 'https': None} to bypass proxies
    └── util.py            # copyFiles(), replaceInFiles(), lockPermissionsOnFiles()
```

### constants.py — the two critical paths

```python
SOURCE_CONFIG_FOLDER = '/home/orbit/jenkins_config'   # Ansible placed files here (staging)
TARGET_CONFIG_FOLDER = '/var/jenkins_config'           # Jenkins reads configs from here
JENKINS_URL          = 'http://localhost:8080/'
JENKINS_SYSCONFIG    = '/etc/systemd/system/jenkins.service.d/override.conf'
```

The two-path design is deliberate: Ansible places files in `/home/orbit/` (owned by orbit user) and configure.py copies them to `/var/jenkins_config/` (the live config location Jenkins reads). This lets configure.py control exactly when the live config is updated.

### payload.py — what arrives from orbit-provisioner

`payload.json` is SFTP'd to `/home/orbit/payload.json` with `chmod 600` before configure.py runs. It contains everything configure.py needs to know about this specific product:

```python
# scripts/payload.py
import json
from types import SimpleNamespace

with open('/home/orbit/payload.json') as f:
    data = json.load(f)

# Validate critical fields
assert data['orbit_environment'] in ['dev', 'qa', 'prod']
assert data['vm_size'] in ['small', 'medium', 'large']

# Expose as module-level namespace (all other modules import from here)
options = SimpleNamespace(
    orbit_environment = data['orbit_environment'],   # dev | qa | prod
    product_id        = data['product_id'],          # int — Radar product ID
    product_name      = data['product_name'],         # str — used in Jenkins URL path
    ip_address        = data['ip_address'],           # str — this VM's IP
    action            = data['action'],               # PROVISION | RECONFIGURE | RENAME
    vm_size           = data['vm_size'],

    # Derived booleans based on action type
    skip_jobs    = data['action'] in ['RENAME', 'RECONFIGURE'],
    extend_disk  = data['action'] in ['PROVISION'],

    # Nested namespace for 19 secrets (each accessed as options.secrets.FOO)
    secrets = SimpleNamespace(**data['secrets'])
)
```

Every other module imports `from .payload import options`. This is why `options.secrets.RADAR_TOKEN` works everywhere.

### secrets.py — the token replacement flow

```python
def configureSecrets():
    # 1. Copy staging JCasC files to live location
    copyFiles('/home/orbit/jenkins_config/jcasc/*.*', '/var/jenkins_config/jcasc/')
    copyFiles('/home/orbit/jenkins_config/jobs/*.*',  '/var/jenkins_config/jobs/')
    copyFiles('/home/orbit/jenkins_config/netrc',      '/var/jenkins_config/netrc')

    # 2. Replace %PLACEHOLDER% tokens in netrc (Artifactory username/password)
    replaceInFiles('/var/jenkins_config/netrc', options.secrets)

    # 3. Lock netrc: only jenkins user can read it
    lockPermissionsOnFiles('/var/jenkins_config/netrc')

    # 4. Replace all %PLACEHOLDER% tokens in every JCasC YAML file
    #    options.secrets is a SimpleNamespace — replaceInFiles iterates its attributes
    replaceInFiles('/var/jenkins_config/jcasc/*.*', options.secrets)

    # 5. Generate a fresh RSA-4096 SSH keypair for this master's node authentication
    private_key, public_key = generate_keys()   # from ssh_keys.py

    # 6. Replace the SSH key placeholders (separate from the payload secrets)
    replaceInFiles('/var/jenkins_config/jcasc/*.*', {
        'ORBIT_NODE_SSH_PLACEHOLDER':        private_key,   # private key (Jenkins credential)
        'ORBIT_NODE_PUBLIC_SSH_PLACEHOLDER': public_key,    # public key (authorized_keys on nodes)
    })
```

`ssh_keys.py` uses Python's `cryptography` library to generate the keypair:
```python
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives import serialization

def generate_keys():
    private_key = rsa.generate_private_key(
        public_exponent=65537,
        key_size=4096,
        backend=default_backend()
    )
    # Return as strings: private in PEM, public in OpenSSH format
    # Newlines escaped as \n so they can be embedded in a single YAML string value
    private_pem = private_key.private_bytes(
        encoding=serialization.Encoding.PEM,
        format=serialization.PrivateFormat.TraditionalOpenSSL,
        encryption_algorithm=serialization.NoEncryption()
    ).decode('utf-8').replace('\n', '\\n')

    public_ssh = private_key.public_key().public_bytes(
        encoding=serialization.Encoding.OpenSSH,
        format=serialization.PublicFormat.OpenSSH
    ).decode('utf-8')

    return private_pem, public_ssh
```

**Why a fresh keypair every provision?** Security. If the same keypair were baked into the image, it would be shared across all Jenkins masters. A compromised master's private key could be used to SSH into build nodes belonging to other product teams. Fresh keypair = per-master node authentication.

### jcasc.py — the dynamic template renderer

This is the most complex module. It fetches live data from Radar and renders Jinja2 templates into JCasC YAML:

```python
def configureJenkins():
    # Step A: Fetch config tokens from Radar (fills env.yaml, string placeholders)
    config_values = radar.getJenkinsConfiguration()  # GET /buildConfiguration/GetValuesForGroup?group=JENKINS_CONFIG
    for item in config_values:
        replace_token_in_all_jcasc(item['key'], item['value'])
    # config_values includes: defaultRadarURLBase, RADAR_API, ORBIT_PYPELINE_VERSION,
    #   KUBERNETES_SERVER_GKE, kubernetes_token_gke, kubernetes_token_eks, ...

    # Step B: Fetch Docker images and render kubernetes.j2
    docker_images = radar.getDockerImages()  # GET /dockerImage/images?productName=<name>
    # Returns: [{ "Label": "centos7", "NodeKey": "centos", "Image": "orbit-docker-local/centos7:v2.1" }, ...]

    gke_templates = []
    eks_templates = []
    for image in docker_images:
        cloud, node_type = _classify(image['NodeKey'])
        # Override pypeline image version (from Radar, not the 'latest' tag)
        image['Image'] = map_image(image['Image'])
        if cloud == 'gke':
            gke_templates.append((image, node_type))
        else:
            eks_templates.append((image, node_type))

    jinja_env = Environment(loader=FileSystemLoader('/var/jenkins_config/jcasc/'))
    template = jinja_env.get_template('kubernetes.j2')
    rendered = template.render(
        gke_images=gke_templates,
        eks_images=eks_templates,
        kubernetes_server_gke=config_values['KUBERNETES_SERVER_GKE'],
        kubernetes_server_eks=config_values['KUBERNETES_SERVER_EKS'],
    )
    with open('/var/jenkins_config/jcasc/kubernetes.yaml', 'w') as f:
        f.write(rendered)

    # Step C: Fetch Artifactory instances and render artifactory.j2
    artifactory_instances = radar.getArtifactoryInstance()
    template = jinja_env.get_template('artifactory.j2')
    rendered = template.render(instances=artifactory_instances)
    with open('/var/jenkins_config/jcasc/artifactory.yaml', 'w') as f:
        f.write(rendered)

    # Step D: Delete the .j2 templates — Jenkins should only see the rendered .yaml
    os.remove('/var/jenkins_config/jcasc/kubernetes.j2')
    os.remove('/var/jenkins_config/jcasc/artifactory.j2')


def _classify(nodekey):
    EKS_NODE_KEYS = {'arm-rh', 'arm-al', 'linux-arm64'}
    GKE_NODE_KEYS = {'centos', 'rhel', 'linux-amd64'}
    if nodekey in EKS_NODE_KEYS:
        return 'eks', 'linux-arm64'     # EKS workers all have label nodeType=linux-arm64
    elif nodekey in GKE_NODE_KEYS:
        return 'gke', 'linux-amd64'    # GKE workers all have label nodeType=linux-amd64
    else:
        print(f'WARNING: unknown nodekey {nodekey}, defaulting to GKE')
        return 'gke', 'linux-amd64'


def map_image(image_name):
    # Replace the :latest tag on pypeline sidecar images with the version from Radar
    pypeline_version = radar.getConfigurationValue('ORBIT_PYPELINE_VERSION')
    if 'orbit-slave/pypeline:latest' in image_name:
        return image_name.replace(':latest', f':{pypeline_version}')
    return image_name
```

### auth.py — per-product RBAC injection

```python
def configureAuthMatrix():
    # Fetch the list of LDAP users for this product from Radar
    product_users = radar.getUsersInProduct()
    # GET /api/Membership/UsersInProduct?productId=42
    # Filters to type='LDAP', maps to .buildSystemLogin strings

    root_admins = radar.getUsersByGroup('ROOT')
    # GET /api/membership/group?name=ROOT
    # Platform-wide admins, same across all Jenkins masters

    writeConfiguration(product_users, root_admins)


def writeConfiguration(product_users, root_admins):
    # authorization.yaml was placed by configureSecrets() with placeholder role entries:
    #   - name: "admin"
    #     entries: []         ← we inject here
    #   - name: "product_user"
    #     entries: []         ← and here
    #
    # We patch the file directly (not via template) because the rest of the file is complex YAML
    with open('/var/jenkins_config/jcasc/authorization.yaml', 'r') as f:
        content = f.read()

    admin_entries = '\n'.join(f'        - type: USER\n          name: "{u}"'
                              for u in root_admins)
    user_entries  = '\n'.join(f'        - type: USER\n          name: "{u}"'
                              for u in product_users)

    content = content.replace(
        '- name: "admin"\n        entries: []',
        f'- name: "admin"\n        entries:\n{admin_entries}'
    )
    content = content.replace(
        '- name: "product_user"\n        entries: []',
        f'- name: "product_user"\n        entries:\n{user_entries}'
    )

    with open('/var/jenkins_config/jcasc/authorization.yaml', 'w') as f:
        f.write(content)


def deleteAuthMatrix():
    # Called as step 10, after restartJenkins() has loaded the config
    # Jenkins has internalized the user list into its own DB — the file is no longer needed
    os.remove('/var/jenkins_config/jcasc/authorization.yaml')
```

### jenkins.py — system restart and readiness poll

```python
def fixJavaOptions():
    with open(JENKINS_SYSCONFIG, 'r') as f:
        content = f.read()

    # The image was baked with CSRF disabled (to allow Ansible config during bake).
    # Remove that flag for production operation.
    content = content.replace('-Dhudson.security.csrf.GlobalCrumbIssuerConfiguration.DISABLE_CSRF_PROTECTION=true ', '')

    # Inject the real JCasC reload token (from payload.json)
    content = content.replace('CASC_RELOAD_TOKEN_PLACEHOLDER', options.secrets.JCASC_RELOAD_TOKEN)

    # Set the JNLP hostname to this VM's actual IP (needed for build agents to connect back)
    content = content.replace('JNLP_HOSTNAME_PLACEHOLDER', options.ip_address)

    with open(JENKINS_SYSCONFIG, 'w') as f:
        f.write(content)


def restartJenkins():
    if options.action == 'RECONFIGURE':
        # Hot-reload: no service restart, just reload JCasC via REST
        token = options.secrets.JCASC_RELOAD_TOKEN
        url = f'{JENKINS_URL}reload-configuration-as-code/?casc-reload-token={token}'
        requests.post(url)
    else:
        # Full restart: needed when systemd override changes (URL, JNLP host)
        subprocess.run(['systemctl', 'restart', 'jenkins'])
        waitForJenkins()


def waitForJenkins():
    for attempt in range(30):             # 30 × 20s = 10 minutes max
        time.sleep(20)
        try:
            r = requests.get(JENKINS_URL, timeout=10)
            # Jenkins returns 200 when ready, 503 while loading
            if r.status_code == 200 and 'Please wait' not in r.text:
                return
        except requests.ConnectionError:
            pass
    raise RuntimeError('Jenkins did not become ready within 10 minutes')
```

### radar.py — the Radar API client

```python
def getUrl(endpoint):
    env = options.orbit_environment
    hostmap = {
        'dev':  'radar-dev.orbit.corp.entsec.com',
        'qa':   'radar-qa.orbit.corp.entsec.com',
        'prod': 'radar.orbit.corp.entsec.com',
    }
    return f'https://{hostmap[env]}/api/{endpoint}'

def makeGetRequest(url):
    headers = {'authorization': f'Bearer {options.secrets.RADAR_TOKEN}'}
    r = requests.get(url, headers=headers, proxies={'http': None, 'https': None})
    r.raise_for_status()
    return r.json()

# Radar API endpoints called by configure.py:
# GET /api/Membership/UsersInProduct?productId={id}    → auth.py: RBAC users
# GET /api/membership/group?name=ROOT                   → auth.py: admin users
# GET /api/buildConfiguration/GetValuesForGroup?group=JENKINS_CONFIG  → jcasc.py: tokens
# GET /api/buildConfiguration/GetValue?key={key}        → jcasc.py: single value lookup
# GET /api/dockerImage/images?productName={name}        → jcasc.py: pod template images
# GET /api/ArtifactoryInstance/getAll                   → jcasc.py: Artifactory config
# POST /api/product/createJobsForProduct                → jobs.py: register Jenkins jobs
```

---

## Part C: Docker Image Hierarchy

### Overview

Orbit maintains its own Docker image stack for build containers. All images live in the `orbit-docker` repo and are published to `artifactory.trellix.com/orbit-docker-local/`.

```
orbit-docker/
├── __common__/
│   ├── config/
│   │   ├── Dockerfile          # Installs apt proxy config (applies to all)
│   │   ├── debian/
│   │   │   ├── Dockerfile.before   # orbit user + base packages (Debian-flavored)
│   │   │   └── Dockerfile.after    # Ant, Maven, coverage tools, sshd CMD
│   │   └── ubuntu/
│   │       ├── Dockerfile.before   # orbit user + base packages (Ubuntu-flavored)
│   │       └── Dockerfile.after    # Same as debian.after
│   │   └── Dockerfile.ssh          # sshd hardening (shared by all)
│   │   └── Dockerfile.masign       # Mac signing certificates (for linux signing images)
│   │   └── install-python.sh       # Installs Python 3.10 from source
│   │
├── ubuntu2204/Dockerfile        # build-container for Ubuntu 22.04 builds
├── ubuntu2004/Dockerfile        # build-container for Ubuntu 20.04 builds
├── centos7/Dockerfile           # build-container for CentOS 7 builds
├── rhel81/Dockerfile            # build-container for RHEL 8.1 builds
├── debian11/Dockerfile          # build-container for Debian 11 builds
├── windows2019/Dockerfile       # build-container for Windows 2019 builds (rare K8s path)
├── k8-init-tools/Dockerfile     # Ultra-minimal: ONLY the orbit binary (amd64)
├── k8-init-tools-arm/Dockerfile # Same but --platform=linux/arm64
└── (ubuntu2404/Dockerfile)      # Special: runs packer+ansible (in orbit-jenkins-master-legacy)
```

### The `dockerfile-plus` INCLUDE+ pattern

Instead of duplicating 200 lines of setup in every Dockerfile, Orbit uses the [dockerfile-plus](https://github.com/edrevo/dockerfile-plus) syntax extension to compose Dockerfiles from fragments:

```dockerfile
# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/ubuntu:22.04

# Paste the contents of config/Dockerfile here (proxy settings)
INCLUDE+ config/Dockerfile

# Paste the contents of config/ubuntu/Dockerfile.before here (orbit user + base packages)
INCLUDE+ config/ubuntu/Dockerfile.before

# OS-specific packages for Ubuntu 22.04
RUN apt-get install -y \
    openjdk-8-jdk openjdk-11-jdk openjdk-17-jdk \
    golang-go npm python3-venv p7zip-full \
    libssl-dev libffi-dev ruby-full \
    mono-complete powershell

# SSH hardening
INCLUDE+ config/Dockerfile.ssh

# Ant, Maven, coverage tools, EXPOSE 22, CMD sshd -D
INCLUDE+ config/ubuntu/Dockerfile.after
```

**Why INCLUDE+ instead of multi-stage builds?** Multi-stage builds in Docker are for reducing final image size. INCLUDE+ is for code reuse across images that share setup steps. Orbit's build containers are not size-optimized — they intentionally include every tool that might be needed.

### Common fragments annotated

**`__common__/config/ubuntu/Dockerfile.before`** — creates the `orbit` user:
```dockerfile
# Create orbit group and user with fixed UID/GID 1000
# Fixed UID/GID ensures file ownership is consistent between containers and build node VMs
RUN groupadd -r orbit -g 1000 && \
    useradd -u 1000 -r -g orbit -d /home/orbit -s /bin/bash orbit && \
    mkdir -p /home/orbit/.ssh && \
    touch /home/orbit/.ssh/authorized_keys && \
    chmod 700 /home/orbit/.ssh && \
    chown -R orbit:orbit /home/orbit

# Sudoers: orbit user can run any command as root without password
# Required for builds that install packages or need root operations
RUN echo "orbit    ALL=(ALL)    NOPASSWD: ALL" >> /etc/sudoers.d/orbit

# Apt proxy configuration (9 lines — routes through internal proxy)
RUN echo 'Acquire::http::proxy "http://proxy.ess.gslb.entsec.com:9090/";' > /etc/apt/apt.conf.d/99orbit-proxy
# ... (similar lines for https, ftp)

# Base packages common to all Ubuntu build containers
RUN apt-get update && apt-get install -y \
    git git-lfs python3 python3-pip python3-venv \
    build-essential curl wget unzip sudo openssh-server \
    ca-certificates gnupg lsb-release
```

**`__common__/config/ubuntu/Dockerfile.after`** — finishes the image:
```dockerfile
# Build tool baselines (exact versions for reproducibility)
RUN wget https://archive.apache.org/dist/ant/binaries/apache-ant-1.9.4-bin.tar.gz && \
    tar xzf apache-ant-1.9.4-bin.tar.gz -C /opt/ && \
    ln -s /opt/apache-ant-1.9.4/bin/ant /usr/local/bin/ant

RUN wget https://archive.apache.org/dist/maven/maven-3/3.3.9/binaries/apache-maven-3.3.9-bin.tar.gz && \
    tar xzf apache-maven-3.3.9-bin.tar.gz -C /opt/ && \
    ln -s /opt/apache-maven-3.3.9/bin/mvn /usr/local/bin/mvn

# Bullseye (coverage) tool
RUN wget http://files.orbit.corp.entsec.com/bullseye/... && chmod +x ...

# Git identity for automated commits during builds
RUN git config --global user.name "Orbit Core Team" && \
    git config --global user.email "orbit@trellix.com"

# SSH server for Jenkins to connect to this container as a build agent
EXPOSE 22
CMD ["/usr/sbin/sshd", "-D"]
```

### The init-container image — k8-init-tools

This is the smallest image in the hierarchy. Its only job is to carry the `orbit` binary and copy it into a shared volume when the pod starts:

```dockerfile
# repos/orbit-docker/k8-init-tools/Dockerfile

# Stage 1: Alpine downloads the orbit binary from internal file server
FROM alpine:3.20 AS downloader
RUN apk add --no-cache curl

# The binary URL is baked at build time; the version is set by CI
ARG PYPELINE_URL=https://files.orbit.corp.entsec.com/pypeline/orbit

RUN mkdir -p /staging/usr/local/orbit/pypeline \
 && curl -fsSL --retry 3 -o /staging/usr/local/orbit/pypeline/orbit "${PYPELINE_URL}" \
 && chmod 0755 /staging/usr/local/orbit/pypeline/orbit \
 && chmod -R a+rX /staging

# Stage 2: Just busybox + the one file
# busybox:1.36-musl: ~1.3 MB compressed; the orbit binary is the only user content
FROM busybox:1.36-musl
COPY --from=downloader /staging/ /

# No ENTRYPOINT, no CMD — this image is invoked by Kubernetes as:
#   command: ["cp", "-rp", "/usr/local/orbit/pypeline/.", "/shared-pypeline/"]
# The /shared-pypeline emptyDir volume is then mounted into the build-container
```

**ARM variant (`k8-init-tools-arm/Dockerfile`):** identical logic but with `--platform=linux/arm64` on both FROM lines. Used for EKS Graviton pods.

### Image publication flow

```
orbit-docker repo push
    → Jenkins multibranch pipeline (in orbit-jenkins)
    → docker build -t artifactory.trellix.com/orbit-docker-local/orbit-slave/<os>:<version>
    → docker push
    → Radar UI: register new image in dockerImage catalog with Label + NodeKey
    → Next Jenkins master boot: configure.py fetches updated catalog → new pod template
```

Teams don't update their pod templates directly. They request a new Docker image from the Orbit team, the Orbit team publishes it, and Radar becomes the single source of truth.

---

## Part D: The Plugin Landscape

### The 10 most important plugins and their JCASC config

Every Jenkins master has exactly 86 plugins. Here are the 10 that matter most operationally, with actual JCASC configuration:

#### 1. `configuration-as-code` (JCasC)

The foundation. Without this, Jenkins would require clicking through the UI for every setting. JCasC lets configure.py place YAML files that Jenkins reads at startup (and on hot-reload).

```yaml
# All JCasC files go in /var/jenkins_config/jcasc/
# Jenkins loads them all at startup if CASC_JENKINS_CONFIG points to the directory
# env.yaml (set by playbook.yml):
#   CASC_JENKINS_CONFIG=/var/jenkins_config/jcasc/
```

The hot-reload endpoint (`/reload-configuration-as-code/?casc-reload-token=<token>`) is what the RECONFIGURE action uses — allows updating config without a full Jenkins restart.

#### 2. `kubernetes` — cloud agent provisioning

The plugin that makes K8s builds possible. Its JCasC config is rendered from `kubernetes.j2`:

```yaml
# kubernetes.yaml (rendered by jcasc.py from Radar data)
jenkins:
  clouds:
    - kubernetes:
        name: "gke"
        serverUrl: "https://KUBERNETES_SERVER_GKE"      # GKE API server URL
        credentialsId: "kubernetes_token_gke"            # Bearer token from JCasC string-credentials
        namespace: "default"
        podTemplates:
          - name: "centos7"
            label: "centos7 kubernetes_agent"
            containers:
              - name: "jnlp"                             # Auto-injected by kubernetes plugin
                resourceRequestCpu: "200m"
                resourceRequestMemory: "256Mi"
              - name: "build-container"
                image: "artifactory.trellix.com/orbit-docker-local/orbit-slave/centos7:v2.1"
                command: "sleep"
                args: "9999999"
                privileged: true
                runAsUser: "1000"
                resourceRequestCpu: "1"
                resourceRequestMemory: "2Gi"
                resourceLimitEphemeralStorage: "5Gi"
                envVars: []
                volumeMounts:
                  - name: shared-pypeline
                    mountPath: /usr/local/orbit/pypeline
            initContainers:
              - name: init-tools
                image: "artifactory.trellix.com/orbit-docker-local/k8-init-tools:v1.0.3"
                command: "cp"
                args: "-rp /usr/local/orbit/pypeline/. /shared-pypeline/"
                resourceRequestCpu: "50m"
                resourceRequestMemory: "64Mi"
                volumeMounts:
                  - name: shared-pypeline
                    mountPath: /shared-pypeline
            volumes:
              - emptyDirVolume:
                  name: shared-pypeline
                  memory: false
            imagePullSecrets:
              - name: "artifactorycred"
            activeDeadlineSeconds: 172800
            nodeSelector: "nodeType=linux-amd64"
            alwaysPullImage: true
    - kubernetes:
        name: "eks"
        # ... same structure, arm64 images, nodeType=linux-arm64
```

#### 3. `filesystem_scm` — shared library mount

The plugin that enables the FSSCM (FileSystem SCM) retriever in the global library config:

```yaml
# shared-libraries.yml (rendered from shared-libraries.j2 at bake time)
unclassified:
  globalLibraries:
    libraries:
      - name: "orbit"                              # Library name — NOT "pipeline-common"
        defaultVersion: "2.37.0"                  # Stamped at bake time
        implicit: true                             # Auto-loaded — no @Library annotation needed
        includeInChangesets: false
        retriever:
          legacySCM:
            scm:
              filesystem:
                clearWorkspace: false
                copyHidden: false
                path: "/var/jenkins_config/pipeline-common"  # Local filesystem path
```

**Why this plugin is critical:** Without `filesystem_scm`, every Jenkins master would need to clone pipeline-common from Git on every build. With it, the already-on-disk copy is used — no network dependency, no version drift.

#### 4. `role-strategy` — per-product RBAC

Provides the Role-Based Access Control engine. Two global roles per master:

```yaml
# authorization.yaml (before configure.py's auth.py injects user lists)
jenkins:
  authorizationStrategy:
    roleBased:
      roles:
        global:
          - name: "admin"
            permissions:
              - "Overall/Administer"
              - "Job/Build"
              - "Job/Read"
              # ... 36 more
            entries:
              - type: USER
                name: "svc-pdsval-admin"     # Injected by auth.py from Radar ROOT group
              - type: USER
                name: "orbit-platform-admin"  # etc.
          - name: "product_user"
            permissions:
              - "Job/Build"
              - "Job/Read"
              - "Job/Cancel"
              - "Run/Replay"
            pattern: "^(?!ADMIN).*$"         # Regex: all folders EXCEPT ADMIN/
            entries:
              - type: USER
                name: "teamA.dev@trellix.com"  # Injected from Radar product membership
```

#### 5. `aws-secrets-manager-credentials-provider` — product secrets

Allows Jenkins pipelines to use AWS Secrets Manager secrets as credentials. Filtered to only expose secrets belonging to this product:

```yaml
# aws-secrets.yaml
unclassified:
  awsCredentialsProvider:
    filters:
      - filter:
          tag:
            key: "orbit:product:id"
            value: "${PRODUCT_ID}"
      - filter:
          tag:
            key: "jenkins:credentials:type"
            value: "String"
    # Strip the environment/product prefix from secret names
    # So a secret named "prod/42/MY_API_KEY" appears as "MY_API_KEY" in Jenkins
    namingStrategy:
      stripPrefix:
        prefix: "${ENVIRONMENT}/${PRODUCT_ID}/"
```

#### 6. `ghprb` — GitHub PR builds

The GitHub Pull Request Builder plugin. Enables automatic build-on-PR-open/update flows. Configured per-master via:

```yaml
# github.yaml (contains two GitHub Enterprise instances)
unclassified:
  githubPluginConfig:
    configs:
      - name: "McAfee GHE"
        apiUrl: "https://github.corp.entsec.com/api/v3"
        credentialsId: "github_token_mcafee"
      - name: "Trellix GHE"
        apiUrl: "https://github.trellix.com/api/v3"
        credentialsId: "github_token_trellix"
```

#### 7. `permissive-script-security` — sandbox bypass

Disables the Groovy script security sandbox. Configured via JVM argument (not a JCASC block):

```
-Dpermissive-script-security.enabled=no_security
```

Set in `playbook.yml` inside the `JAVA_OPTS` environment variable for the Jenkins systemd service. Without this, every `sh`, `git`, and HTTP call in pipeline-common would be blocked by the sandbox until explicitly approved.

#### 8. `pipeline-multibranch-defaults` — default Jenkinsfile injection

Allows defining a "default Jenkinsfile" that runs when a repo has no Jenkinsfile of its own. Not widely used in Orbit today, but installed for teams that want to enforce a standard pipeline without requiring repos to have a Jenkinsfile.

#### 9. `job-dsl` — seed job pattern

The Job DSL plugin executes Groovy scripts that create Jenkins jobs programmatically. Used for the admin jobs (removeIdleNodes, uploadConsoleTextToArtifactory):

```yaml
# admin-jobs.yaml
jobs:
  - file: "admin-jobs.groovy"
    # admin-jobs.groovy contains:
    # pipelineJob('ADMIN/removeIdleNodes') {
    #   triggers { cron('H/120 * * * *') }   // every 2 hours
    #   definition { cpsScriptSource { ... } }
    # }
```

#### 10. Custom: `clean-log-plugin` (orbit-jenkins-plugins)

Exposes a sanitized console log API. Every build automatically gets a `/cleanLogText/progressiveText` endpoint that strips Jenkins' binary `ConsoleNote` annotations:

```java
// CleanLogActionFactory.java — attaches to every build via @Extension
@Extension
public class CleanLogActionFactory extends TransientActionFactory<Run> {
    @Override
    public Collection<? extends Action> createFor(Run run) {
        return Collections.singleton(new CleanLogAction(run));
    }
}

// CleanLogAction.java — the actual endpoint
public class CleanLogAction implements Action {
    @JavaScriptMethod
    public HttpResponse doProgressiveText(@QueryParameter("start") long start) {
        // Reads run.getLogText() with AnnotatedLargeText
        // Converts each ConsoleNote to plain text via ConsoleAnnotator
        // Returns start + data with X-Text-Size and X-More-Data headers
    }
}
```

**Why a custom plugin instead of the built-in `/logText/progressiveText`?** The built-in endpoint returns Jenkins-annotated text with embedded binary `ConsoleNote` objects that external tools (Radar, pdsValidation scripts) can't parse. The custom plugin strips them, returning genuinely plain text.

---

## Summary Diagram: Full Lifecycle

```
BAKE TIME (once per version)
───────────────────────────────────────────────────────────────────────
  pack.sh           Packer + Ansible                     GCE Image
  ─────────         ─────────────────                    ─────────
  Download:         Rocky Linux 9 VM:                    orbit-jenkins-4-19-0
  • Jenkins RPM     • centos role: orbit user, Java 21   released=false
  • 86 plugins      • compliance: McAfee agent
  • Custom .hpi     • jenkins: RPM + plugins (rsynced)   +
  Upload to         • agent: GCP log shipping            Instance Template
  Artifactory       • orbit: JCasC templates,
                           configure.py, pipeline-common ───────────────────

PROVISION TIME (once per product team)
───────────────────────────────────────────────────────────────────────
  orbit-provisioner      GCE VM             configure.py
  ─────────────────      ──────             ────────────
  InsertInstance()   →   Boot from      →   10 steps:
  SFTP payload.json      golden image       1. extendDisk
  SSH: configure.py                         2. configureSecrets (token replace)
                                            3. fixJavaOptions (CSRF, JCasC token)
                                            4. configureAuthMatrix (Radar → RBAC)
                                            5. configureUrlAndUrlPrefix
                                            6. configureJenkins (Jinja2 render)
                                            7. restartJenkins + wait
                                            8. configureJobs (Radar)
                                            9. installPypeline
                                           10. deleteAuthMatrix
                                            ↓
                                           Jenkins live at
                                           /product/TeamA/

BUILD TIME (every build)
───────────────────────────────────────────────────────────────────────
  Jenkins Master         Kubernetes             Build Container
  ──────────────         ──────────             ───────────────
  Receives build    →    Schedule pod:     →    Init: cp orbit binary
  request               1. k8-init-tools        to shared volume
  (label=centos7)        2. jnlp             →  Build: orbit-slave/centos7
                         3. build-container     (gets orbit from shared vol)
                                                 Run pipeline steps
                                                 inside container('build-container')
```

---

## Cross-References

- **How provisioning is triggered from Radar**: [19-provisioning-deepdive](19-provisioning-deepdive.md)
- **How builds run on K8s pods**: [11-kubernetes](11-kubernetes.md)
- **What pipeline-common provides to builds**: [08-pipeline-common](08-pipeline-common.md)
- **How build nodes (non-K8s) are provisioned**: [03-build-node-provisioning](03-build-node-provisioning.md)
- **Credential storage and flow**: [09-credentials-security](09-credentials-security.md)
- **Multi-tenancy — why and how it works**: [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md)

*After reading this ticket you should be able to:*
- *Trace an artifact from `pack.sh` download → Packer bake → Ansible role → GCE image → VM instance*
- *Name every Python module in configure.py's `scripts/` directory and what it does*
- *Explain why a fresh SSH keypair is generated at provision time (not baked into the image)*
- *Read the kubernetes.j2 rendered output and know which Radar API call supplied each value*
- *Name the 3 Jinja2 templates and their data sources*
- *Explain why the Groovy sandbox is disabled and what the security trade-off is*
- *Describe the k8-init-tools init container pattern: Dockerfile → pod spec → shared volume flow*
