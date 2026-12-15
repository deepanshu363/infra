param(
    [string]$BaseFolder = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo',
    [string]$SandboxName = 'Sandbox',
    [string]$JobName = 'Smoke',
    [string]$Branch = 'sandbox/deepanshu/smoke-jenkinsfile',
    [string]$ScriptPath = 'sandbox/deepanshu/Jenkinsfile',
    [string]$InstanceRoot = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto'
)

$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\..\scripts\load-env.ps1"

if (-not $env:JENKINS_USER -or -not $env:JENKINS_TOKEN) { throw "JENKINS_USER/TOKEN not set" }

if ($PSVersionTable.PSVersion.Major -lt 7) {
    if (-not ('TrustAllCertsPolicy' -as [type])) {
        Add-Type @"
            using System.Net;
            using System.Security.Cryptography.X509Certificates;
            public class TrustAllCertsPolicy : ICertificatePolicy {
                public bool CheckValidationResult(ServicePoint sp, X509Certificate cert, WebRequest req, int prob) { return true; }
            }
"@
    }
    [System.Net.ServicePointManager]::CertificatePolicy = New-Object TrustAllCertsPolicy
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
}

$pair = "$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($pair))
$auth = @{ Authorization = "Basic $basic" }

# Fresh session for each verb to avoid poisoning.
function New-Session {
    $s = $null
    $cr = Invoke-RestMethod -Uri "$InstanceRoot/crumbIssuer/api/json" -Headers $auth -Method GET -SessionVariable s
    return @{ Session = $s; CrumbHeader = @{ $cr.crumbRequestField = $cr.crumb } }
}

function Has-Child($parentUrl, $name) {
    $r = Invoke-RestMethod -Uri "$parentUrl/api/json?tree=jobs[name]" -Headers $auth -Method GET
    foreach ($j in $r.jobs) { if ($j.name -eq $name) { return $true } }
    return $false
}

function Post-Xml($uri, $bodyXml) {
    $ctx = New-Session
    $h = @{ Authorization = $auth.Authorization } + $ctx.CrumbHeader
    try {
        Invoke-RestMethod -Uri $uri -Headers $h -Method POST -Body $bodyXml -ContentType 'application/xml' -WebSession $ctx.Session | Out-Null
    } catch {
        # Jenkins on PS 5.1 often closes the connection after createItem completes —
        # check the parent listing to see if the item is actually there.
        Write-Host "  POST raised: $($_.Exception.Message) — verifying via parent listing"
    }
}

# ---- 1. Folder ----
$folderUrl = "$BaseFolder/job/$SandboxName"
if (Has-Child $BaseFolder $SandboxName) {
    Write-Host "[1] Folder already exists: $folderUrl"
} else {
    $folderXml = @'
<?xml version='1.1' encoding='UTF-8'?>
<com.cloudbees.hudson.plugins.folder.Folder>
  <description>Sandbox for ad-hoc experimental jobs (Deepanshu / Claude).</description>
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
'@
    Write-Host "[1] Creating folder: $folderUrl"
    Post-Xml "$BaseFolder/createItem?name=$SandboxName" $folderXml
    if (-not (Has-Child $BaseFolder $SandboxName)) { throw "Folder still missing after create" }
    Write-Host "    Verified folder exists"
}

# ---- 2. Pipeline-from-SCM job ----
$jobUrl = "$folderUrl/job/$JobName"
if (Has-Child $folderUrl $JobName) {
    Write-Host "[2] Job already exists: $jobUrl"
} else {
    $jobTpl = @'
<?xml version='1.1' encoding='UTF-8'?>
<flow-definition plugin="workflow-job">
  <description>__DESC__</description>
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
          <name>__BRANCH__</name>
        </hudson.plugins.git.BranchSpec>
      </branches>
      <doGenerateSubmoduleConfigurations>false</doGenerateSubmoduleConfigurations>
      <submoduleCfg class="list"/>
      <extensions/>
    </scm>
    <scriptPath>__SCRIPTPATH__</scriptPath>
    <lightweight>true</lightweight>
  </definition>
  <triggers/>
  <disabled>false</disabled>
</flow-definition>
'@
    $desc = 'Minimal smoke pipeline from ' + $Branch + ' (' + $ScriptPath + ')'
    $jobXml = $jobTpl.Replace('__DESC__', $desc).Replace('__BRANCH__', $Branch).Replace('__SCRIPTPATH__', $ScriptPath)
    Write-Host "[2] Creating job: $jobUrl"
    Post-Xml "$folderUrl/createItem?name=$JobName" $jobXml
    if (-not (Has-Child $folderUrl $JobName)) { throw "Job still missing after create" }
    Write-Host "    Verified job exists"
}

# ---- 3. Trigger build ----
Write-Host "[3] Triggering build: $jobUrl/build"
$ctx = New-Session
$h = @{ Authorization = $auth.Authorization } + $ctx.CrumbHeader
try {
    $resp = Invoke-WebRequest -Uri "$jobUrl/build" -Headers $h -Method POST -UseBasicParsing -WebSession $ctx.Session
    $queueLoc = $resp.Headers['Location']
    if ($queueLoc -is [System.Array]) { $queueLoc = $queueLoc[0] }
    Write-Host "    HTTP $($resp.StatusCode); Queue: $queueLoc"
} catch {
    $msg = $_.Exception.Message
    Write-Host "    Trigger POST raised: $msg"
    $resp2 = $_.Exception.Response
    if ($resp2) {
        $sc = [int]$resp2.StatusCode
        Write-Host "    HTTP status: $sc"
    }
}

[PSCustomObject]@{
    FolderUrl = $folderUrl
    JobUrl    = $jobUrl
} | Format-List
