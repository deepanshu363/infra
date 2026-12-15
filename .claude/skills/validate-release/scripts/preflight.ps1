#Requires -Version 5.1
<#
.SYNOPSIS
  Pre-flight checks for the validate-release orchestrator.
  Validates: Atlassian MCP auth (smoke test via /api/whoami via Confluence resource list), GitHub PAT, Jenkins token.

.DESCRIPTION
  Returns a single JSON object on stdout with `ready: true|false` and a `checks` array.
  Exit code 0 if ready, 1 if any check failed.

.PARAMETER Version
  Release version (X.Y.Z) — used only to compute the would-be state-dir path; not validated against Confluence here.
#>
[CmdletBinding()]
param(
    [string]$Version
)

$ErrorActionPreference = 'Stop'
$results = @()

# Load env from settings.local.json
$envScript = Join-Path $PSScriptRoot '..\..\..\scripts\load-env.ps1'
if (Test-Path $envScript) {
    . $envScript
}

function Test-EnvVar([string]$Name) {
    $val = [Environment]::GetEnvironmentVariable($Name)
    return [bool]$val -and $val.Length -gt 0
}

# 1. GHE PAT presence
$results += @{
    check = 'github_pat'
    ok    = Test-EnvVar 'GITHUB_PAT'
    detail = if (Test-EnvVar 'GITHUB_PAT') { 'GITHUB_PAT set' } else { 'GITHUB_PAT missing; set in .claude/settings.local.json' }
}

# 2. Jenkins creds present + reachable
$jenkinsOk = $false
$jenkinsDetail = 'JENKINS_USER/JENKINS_TOKEN/JENKINS_URL_QA missing'
if ((Test-EnvVar 'JENKINS_USER') -and (Test-EnvVar 'JENKINS_TOKEN') -and (Test-EnvVar 'JENKINS_URL_QA')) {
    $url = "$env:JENKINS_URL_QA/product/proteto/api/json?tree=description"
    try {
        $pair = "$env:JENKINS_USER`:$env:JENKINS_TOKEN"
        $b64 = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($pair))
        $headers = @{ Authorization = "Basic $b64" }
        $null = Invoke-RestMethod -Uri $url -Headers $headers -TimeoutSec 10 -ErrorAction Stop
        $jenkinsOk = $true
        $jenkinsDetail = "Reachable: $url"
    } catch {
        $jenkinsDetail = "Auth/connectivity failed against $url : $($_.Exception.Message)"
    }
}
$results += @{ check = 'jenkins_qa'; ok = $jenkinsOk; detail = $jenkinsDetail }

# 3. Atlassian MCP — cannot smoke-test from a script (MCP only available inside Claude).
#    Surface the requirement to the orchestrator, which will call mcp__atlassian__atlassianUserInfo itself.
$results += @{
    check  = 'atlassian_mcp'
    ok     = $null      # unknown from here
    detail = 'Orchestrator must verify via mcp__atlassian__atlassianUserInfo before any Confluence/Jira call.'
}

# 4. State dir writability
$stateRoot = Join-Path $PSScriptRoot '..\..\..\state\releases'
$stateOk = $false
$stateDetail = ''
try {
    if (-not (Test-Path $stateRoot)) { New-Item -ItemType Directory -Path $stateRoot -Force | Out-Null }
    $probe = Join-Path $stateRoot ".probe-$([guid]::NewGuid())"
    Set-Content -Path $probe -Value 'probe' -ErrorAction Stop
    Remove-Item -Path $probe -Force
    $stateOk = $true
    $stateDetail = "Writable: $stateRoot"
} catch {
    $stateDetail = "State dir not writable: $($_.Exception.Message)"
}
$results += @{ check = 'state_dir'; ok = $stateOk; detail = $stateDetail }

$ready = ($results | Where-Object { $_.ok -eq $false }).Count -eq 0

$out = @{
    ready       = $ready
    version     = $Version
    state_dir   = if ($Version) { (Join-Path $stateRoot $Version) } else { $null }
    checks      = $results
}

$out | ConvertTo-Json -Depth 5
exit ($(if ($ready) { 0 } else { 1 }))
