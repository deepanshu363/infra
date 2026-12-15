"""Create ProTeTo/Sandbox/NpsbuildEnhanced + trigger it on mlos3_latest.

The job is a Pipeline-from-SCM that pulls the Jenkinsfile from the sandbox
branch we just pushed.  buildNodeLabel default = mlos3_latest per the user's
explicit request, even though failure-modes.md flags mlos3 as having a stale
pip config — we use this run as a probe to see whether the platform team has
refreshed the image since 2026-06-09.
"""
from __future__ import annotations

import base64
import os
import sys
import time

import httpx

BASE        = "https://jenkins-qa.orbit.corp.entsec.com/product/proteto"
FOLDER_URL  = f"{BASE}/job/ProTeTo/job/Sandbox"
JOB_NAME    = "NpsbuildEnhanced"
JOB_URL     = f"{FOLDER_URL}/job/{JOB_NAME}"
BRANCH      = "sandbox/deepanshu/npsbuild-enhanced"
SCRIPT_PATH = "NPS/npsbuild_enhanced.txt"

JOB_XML = f"""<?xml version='1.1' encoding='UTF-8'?>
<flow-definition plugin="workflow-job">
  <description>Fleet-smoke probe v2 — runs NPS/npsbuild_enhanced.txt from branch {BRANCH}. Defaults to mlos3_latest; switch buildNodeLabel param to rhel81_latest if the known mlos3 stale-pip-config error reappears (failure-modes.md L18).</description>
  <keepDependencies>false</keepDependencies>
  <properties>
    <org.jenkinsci.plugins.workflow.job.properties.DisableConcurrentBuildsJobProperty/>
  </properties>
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
          <name>*/{BRANCH}</name>
        </hudson.plugins.git.BranchSpec>
      </branches>
      <doGenerateSubmoduleConfigurations>false</doGenerateSubmoduleConfigurations>
      <submoduleCfg class="list"/>
      <extensions/>
    </scm>
    <scriptPath>{SCRIPT_PATH}</scriptPath>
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


def has_child(client: httpx.Client, parent: str, name: str) -> bool:
    r = client.get(f"{parent}/api/json", params={"tree": "jobs[name]"})
    r.raise_for_status()
    return any(j.get("name") == name for j in r.json().get("jobs", []))


def fetch_crumb(client: httpx.Client) -> dict:
    r = client.get(f"{BASE}/crumbIssuer/api/json")
    r.raise_for_status()
    j = r.json()
    return {j["crumbRequestField"]: j["crumb"]}


def create_or_update_job(client: httpx.Client) -> None:
    if has_child(client, FOLDER_URL, JOB_NAME):
        print(f"[1] Job exists — UPDATING config: {JOB_URL}")
        crumb = fetch_crumb(client)
        headers = {"Content-Type": "application/xml", **crumb}
        r = client.post(f"{JOB_URL}/config.xml", content=JOB_XML, headers=headers)
        if r.status_code not in (200, 201):
            raise RuntimeError(f"config update -> {r.status_code}: {r.text[:300]}")
    else:
        print(f"[1] Creating job: {JOB_URL}")
        crumb = fetch_crumb(client)
        headers = {"Content-Type": "application/xml", **crumb}
        r = client.post(
            f"{FOLDER_URL}/createItem",
            params={"name": JOB_NAME},
            content=JOB_XML,
            headers=headers,
        )
        if r.status_code not in (200, 201, 302):
            raise RuntimeError(f"createItem -> {r.status_code}: {r.text[:300]}")
        assert has_child(client, FOLDER_URL, JOB_NAME), "job missing after create"
    print(f"    {JOB_URL}/config.xml in place")


def trigger(client: httpx.Client) -> str | None:
    crumb = fetch_crumb(client)
    # First build of a freshly-created Pipeline-from-SCM has no registered
    # params; /build works. If the pipeline declares params{} in its body,
    # subsequent builds need /buildWithParameters. Handle both transparently.
    r = client.post(f"{JOB_URL}/build", headers=crumb)
    if r.status_code == 400 and "Nothing is submitted" in r.text:
        r = client.post(f"{JOB_URL}/buildWithParameters", headers=crumb)
    if r.status_code not in (200, 201, 302):
        raise RuntimeError(f"trigger -> {r.status_code}: {r.text[:300]}")
    loc = r.headers.get("Location")
    print(f"[2] Triggered. Queue: {loc}")
    return loc


def wait_for_build_number(client: httpx.Client, since: int, timeout: int = 180) -> int | None:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        r = client.get(
            f"{JOB_URL}/api/json",
            params={"tree": "lastBuild[number],nextBuildNumber"},
        )
        if r.status_code == 200:
            lb = (r.json().get("lastBuild") or {}).get("number")
            if lb is not None and lb > since:
                return lb
        time.sleep(3)
    return None


def main() -> int:
    auth = get_auth()
    with httpx.Client(verify=False, timeout=30, follow_redirects=False,
                      headers={"Authorization": auth}) as client:
        create_or_update_job(client)

        # Capture current lastBuild number (for first run it's 0/None).
        r = client.get(f"{JOB_URL}/api/json",
                       params={"tree": "lastBuild[number],nextBuildNumber"})
        since = 0
        if r.status_code == 200:
            since = (r.json().get("lastBuild") or {}).get("number", 0) or 0
        print(f"[1.5] lastBuild before trigger: #{since}")

        trigger(client)

        new_no = wait_for_build_number(client, since, timeout=180)
        if new_no is None:
            print("[3] No build number appeared within 180s — check queue manually.")
            return 1
        print(f"[3] Build #{new_no} STARTED.  URL: {JOB_URL}/{new_no}/")
        print(f"    Console (live): {JOB_URL}/{new_no}/console")
        return 0


if __name__ == "__main__":
    sys.exit(main())
