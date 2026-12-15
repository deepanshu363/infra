"""Create Sandbox folder + Smoke job under ProTeTo, trigger, tail console."""
from __future__ import annotations

import base64
import os
import re
import sys
import time

import httpx

BASE = "https://jenkins-qa.orbit.corp.entsec.com/product/proteto"
PARENT = f"{BASE}/job/ProTeTo"
SANDBOX = "Sandbox"
JOB = "Smoke"
FOLDER_URL = f"{PARENT}/job/{SANDBOX}"
JOB_URL = f"{FOLDER_URL}/job/{JOB}"

FOLDER_XML = """<?xml version='1.1' encoding='UTF-8'?>
<com.cloudbees.hudson.plugins.folder.Folder>
  <description>Sandbox for ad-hoc experimental jobs.</description>
  <properties/>
  <folderViews class="com.cloudbees.hudson.plugins.folder.views.DefaultFolderViewHolder">
    <views>
      <hudson.model.AllView>
        <name>All</name>
        <filterExecutors>false</filterExecutors>
        <filterQueue>false</filterQueue>
        <properties class="hudson.model.View$PropertyList"/>
      </hudson.model.AllView>
    </views>
    <tabBar class="hudson.views.DefaultViewsTabBar"/>
  </folderViews>
  <healthMetrics/>
  <icon class="com.cloudbees.hudson.plugins.folder.icons.StockFolderIcon"/>
</com.cloudbees.hudson.plugins.folder.Folder>
"""

JOB_XML = """<?xml version='1.1' encoding='UTF-8'?>
<flow-definition plugin="workflow-job">
  <description>Minimal smoke pipeline from sandbox/deepanshu/smoke-jenkinsfile</description>
  <keepDependencies>false</keepDependencies>
  <properties/>
  <definition class="org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition" plugin="workflow-cps">
    <scm class="hudson.plugins.git.GitSCM" plugin="git">
      <configVersion>2</configVersion>
      <userRemoteConfigs>
        <hudson.plugins.git.UserRemoteConfig>
          <url>git@github.trellix.com:trellix-utilities/orbit-validation.git</url>
          <credentialsId>ghe_trellix_ssh</credentialsId>
        </hudson.plugins.git.UserRemoteConfig>
      </userRemoteConfigs>
      <branches>
        <hudson.plugins.git.BranchSpec>
          <name>sandbox/deepanshu/smoke-jenkinsfile</name>
        </hudson.plugins.git.BranchSpec>
      </branches>
      <doGenerateSubmoduleConfigurations>false</doGenerateSubmoduleConfigurations>
      <submoduleCfg class="list"/>
      <extensions/>
    </scm>
    <scriptPath>sandbox/deepanshu/Jenkinsfile</scriptPath>
    <lightweight>true</lightweight>
  </definition>
  <triggers/>
  <disabled>false</disabled>
</flow-definition>
"""


def get_auth() -> str:
    user = os.environ["JENKINS_USER"]
    tok = os.environ["JENKINS_TOKEN"]
    return "Basic " + base64.b64encode(f"{user}:{tok}".encode()).decode()


def has_child(client: httpx.Client, parent_url: str, name: str) -> bool:
    r = client.get(f"{parent_url}/api/json", params={"tree": "jobs[name]"})
    r.raise_for_status()
    for j in r.json().get("jobs", []):
        if j.get("name") == name:
            return True
    return False


def fetch_crumb(client: httpx.Client) -> dict:
    r = client.get(f"{BASE}/crumbIssuer/api/json")
    r.raise_for_status()
    j = r.json()
    return {j["crumbRequestField"]: j["crumb"]}


def create_item(client: httpx.Client, parent_url: str, name: str, body: str) -> None:
    crumb = fetch_crumb(client)
    headers = {"Content-Type": "application/xml", **crumb}
    r = client.post(
        f"{parent_url}/createItem",
        params={"name": name},
        content=body,
        headers=headers,
    )
    if r.status_code not in (200, 201, 302):
        raise RuntimeError(f"createItem {parent_url}/{name} -> {r.status_code}: {r.text[:300]}")


def trigger_build(client: httpx.Client, job_url: str) -> str | None:
    crumb = fetch_crumb(client)
    # Try /build first; on 400 ("Nothing is submitted"), fall back to /buildWithParameters
    r = client.post(f"{job_url}/build", headers=crumb)
    if r.status_code == 400 and "Nothing is submitted" in r.text:
        r = client.post(f"{job_url}/buildWithParameters", headers=crumb)
    if r.status_code not in (200, 201, 302):
        raise RuntimeError(f"build trigger -> {r.status_code}: {r.text[:300]}")
    return r.headers.get("Location")


def wait_for_build_number(client: httpx.Client, job_url: str, since: int, timeout: int = 60) -> int | None:
    """Poll until the next build number appears."""
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        r = client.get(f"{job_url}/api/json", params={"tree": "lastBuild[number],nextBuildNumber"})
        if r.status_code == 200:
            j = r.json()
            lb = (j.get("lastBuild") or {}).get("number")
            if lb is not None and lb > since:
                return lb
        time.sleep(2)
    return None


def tail_console(client: httpx.Client, job_url: str, build_no: int, timeout: int = 300) -> None:
    """Stream progressiveText until x-more-data: false."""
    deadline = time.monotonic() + timeout
    offset = 0
    while time.monotonic() < deadline:
        r = client.get(f"{job_url}/{build_no}/logText/progressiveText", params={"start": offset})
        if r.status_code != 200:
            print(f"[logText -> {r.status_code}]")
            return
        text = r.text
        if text:
            sys.stdout.write(text)
            sys.stdout.flush()
        more = r.headers.get("X-More-Data", "false").lower() == "true"
        new_offset = r.headers.get("X-Text-Size")
        if new_offset:
            offset = int(new_offset)
        if not more:
            return
        time.sleep(2)
    print("\n[console tail timed out]")


def main() -> int:
    auth = get_auth()
    with httpx.Client(verify=False, timeout=30, follow_redirects=False, headers={"Authorization": auth}) as client:
        # Step 1: Folder
        if has_child(client, PARENT, SANDBOX):
            print(f"[1] Folder exists: {FOLDER_URL}")
        else:
            print(f"[1] Creating folder: {FOLDER_URL}")
            create_item(client, PARENT, SANDBOX, FOLDER_XML)
            assert has_child(client, PARENT, SANDBOX), "folder still missing after create"

        # Step 2: Job
        if has_child(client, FOLDER_URL, JOB):
            print(f"[2] Job exists: {JOB_URL}")
        else:
            print(f"[2] Creating job: {JOB_URL}")
            create_item(client, FOLDER_URL, JOB, JOB_XML)
            assert has_child(client, FOLDER_URL, JOB), "job still missing after create"

        # Step 3: Find current last build number, then trigger
        r = client.get(f"{JOB_URL}/api/json", params={"tree": "lastBuild[number],nextBuildNumber"})
        if r.status_code == 200:
            since = (r.json().get("lastBuild") or {}).get("number", 0) or 0
        else:
            since = 0
        print(f"[3] Last build before trigger: #{since}")
        queue = trigger_build(client, JOB_URL)
        print(f"    Triggered. Queue: {queue}")

        # Step 4: Wait for build number, then tail console
        new_no = wait_for_build_number(client, JOB_URL, since, timeout=120)
        if new_no is None:
            print("    No build number appeared within 120s — check queue manually.")
            return 1
        print(f"[4] Build #{new_no} started. Tailing console...\n" + "-" * 60)
        tail_console(client, JOB_URL, new_no, timeout=600)
        print("-" * 60)

        # Step 5: Final status
        r = client.get(f"{JOB_URL}/{new_no}/api/json", params={"tree": "result,duration,fullDisplayName"})
        if r.status_code == 200:
            j = r.json()
            print(f"[5] Result: {j.get('result')}  duration={j.get('duration')} ms  ({j.get('fullDisplayName')})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
