# master-run-report.ps1
# Fetches all child jobs of an Orbit fan-out parent (e.g. load_main_job),
# classifies each as SUCCESS / FAILURE / BUILDING (or STUCK when the node
# never came online), extracts known root causes for failures, and writes
# a GChat-ready Markdown report.
#
# Usage:
#   powershell -NoProfile -File master-run-report.ps1 `
#     -Url https://jenkins.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/8/ `
#     [-OutFile <path>] [-IgnoreSigning] [-TailLines 2000]
#
# -Url         Full parent-build URL (must include the build number, e.g. .../8/)
# -OutFile     Where to write the markdown. Default: reports/load_main_job-<env><build>-gchat.md
# -IgnoreSigning  Exclude AWS SHA2 signing and Mac OSX signing failures from the report
# -TailLines   Console tail size to fetch per child (default 2000)

param(
  [Parameter(Mandatory=$true)][string]$Url,
  [string]$OutFile = '',
  [switch]$IgnoreSigning,
  [int]$TailLines = 2000
)

$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\..\..\..\scripts\load-env.ps1"

# ---------- parse URL: <host>/product/<inst>/job/.../job/<parent>/<build>/
if ($Url -notmatch '^(https?://[^/]+)/(.+?/job/[^/]+)/(\d+)/?$') {
  throw "URL must look like https://<jenkins>/.../job/<parent>/<build>/  — got: $Url"
}
$hostBase = $Matches[1]
$parentPath = $Matches[2]     # e.g. product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job
$parentBuild = [int]$Matches[3]
$envName = if ($hostBase -match 'jenkins-qa') { 'qa' } else { 'prod' }
$parentApiRoot = "$hostBase/$parentPath"

# ---------- auth
$pair = "$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$auth = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($pair))
$headers = @{ Authorization = $auth }

# ---------- 1) parent console → child list  (Starting building: X #N)
Write-Host "Fetching parent console to extract child list..."
$parentConsoleUrl = "$parentApiRoot/$parentBuild/consoleText"
$parentConsole = (Invoke-WebRequest -Uri $parentConsoleUrl -Headers $headers -TimeoutSec 120 -UseBasicParsing).Content
$children = @()
foreach ($line in ($parentConsole -split "`n")) {
  if ($line -match 'Starting building:\s+\S+\s+.\s+\S+\s+.\s+(\S+)\s+#(\d+)') {
    $children += [pscustomobject]@{ Name=$Matches[1]; Build=[int]$Matches[2] }
  }
}
$children = $children | Sort-Object Name -Unique
if (-not $children) { throw "No child builds found in parent console" }

# Sibling folder for the leaf jobs. Parent leaf path is .../job/load_main_job
# Children live at .../<leaf-folder>/<child-name>
$leafFolder = ($parentPath -replace '/job/[^/]+$', '')
$childBase = "$hostBase/$leafFolder/job"
Write-Host ("Found {0} children under {1}" -f $children.Count, $childBase)

# ---------- 2) per-child status
$rows = @()
foreach ($c in $children) {
  $encName = [uri]::EscapeDataString($c.Name)
  $apiUrl  = "$childBase/$encName/$($c.Build)/api/json?tree=result,building,duration,executor%5B_class%5D,builtOn,url"
  try {
    $r = Invoke-RestMethod -Uri $apiUrl -Headers $headers -TimeoutSec 30
    $result = if ($r.building) { 'BUILDING' } else { $r.result }
    $rows += [pscustomobject]@{
      Name       = $c.Name
      Build      = $c.Build
      Result     = $result
      DurationS  = [math]::Round($r.duration/1000, 0)
      Building   = $r.building
      BuiltOn    = $r.builtOn
      Url        = $r.url
    }
  } catch {
    $rows += [pscustomobject]@{
      Name=$c.Name; Build=$c.Build; Result='ERR'; DurationS=0; Building=$false; BuiltOn=''
      Url="$childBase/$encName/$($c.Build)/"
    }
  }
}

# ---------- 3) classify BUILDING vs STUCK
#   Duration 0 + still building → very likely stuck waiting on a provisioned but offline node.
#   We confirm by pulling the tail and matching "is offline" / "Still waiting to schedule task".
#   Anything else building is genuinely mid-flight.
$outDir = Join-Path (Split-Path -Parent $PSCommandPath) "_logs_$envName$parentBuild"
if (-not (Test-Path $outDir)) { New-Item -ItemType Directory $outDir | Out-Null }

function Fetch-Tail($row, $tail) {
  # We fetch the FULL console (so mid-log markers like "FAILURE IN Signing Test"
  # or "Cannot connect to proxy" are always found), but only persist $tail lines
  # to disk for later inspection. The classifier runs against the full text.
  $encName = [uri]::EscapeDataString($row.Name)
  $u = "$childBase/$encName/$($row.Build)/consoleText"
  try {
    $r = Invoke-WebRequest -Uri $u -Headers $headers -TimeoutSec 120 -UseBasicParsing
    $r.Content
  } catch { '' }
}

# ---------- 4) known-error classifiers
#   Each classifier returns @{ category=<label>; reason=<short one-liner>; evidence=<key line(s)> }
#   OR $null if it doesn't match. Order matters — first match wins.
function Classify($text, $row) {
  if (-not $text) { return $null }

  # STUCK: node provisioned but never came online in Jenkins.
  # Jenkins wraps the node name in fancy Unicode quotes (U+2018 / U+2019) — allow both.
  if ($row.Building -and $text -match "Still waiting to schedule task" -and $text -match "[‘'`"]?([\w\-\.]+)[’'`"]? is offline") {
    $nodeName = $Matches[1]
    $ip = ''
    if ($text -match '"IpAddress":\s*"([^"]+)"') { $ip = $Matches[1] }
    $guid = ''
    if ($text -match '"JobGuid":\s*"([^"]+)"') { $guid = $Matches[1] }
    return @{ category='STUCK: node offline'; reason="Node '$nodeName' provisioned by CDA but never connected to Jenkins as agent."; evidence="Node: $nodeName ($ip)  JobGuid: $guid" }
  }
  # STUCK: hanging on a step but no clear reason
  if ($row.Building) {
    return @{ category='STUCK: hanging'; reason='Job is still running but making no progress. Check node health and the last Radar/orbit.cmd call in the console.'; evidence='' }
  }

  # CDA machine deprecated
  if ($text -match 'is deprecated as of ([\d/]+)') {
    $when = $Matches[1]
    return @{ category='CDA machine deprecated'; reason="CDA rejected the createPod (HTTP 400). Machine deprecated as of $when."; evidence="`"userErrors`":[`"ERROR: Machine Orbit - $($row.Name) is deprecated as of $when.`"]" }
  }
  # CDA machine not found
  if ($text -match 'CDA Machine not found! machine Name=([\w\-]+)') {
    $mn = $Matches[1]
    return @{ category='CDA machine missing'; reason="CDA returned HTTP 404. Machine name '$mn' is not registered in CDA config."; evidence="`"Message`":`"CDA Machine not found! machine Name=$mn`"" }
  }
  # NPS provisioning failure
  if ($text -match "COMPLETED_WITH_ERROR" -and $text -match "ORBIT_PROV Failed") {
    $pod = if ($text -match "'Pod_Number':\s*'([^']+)'") { $Matches[1] } else { '?' }
    $sub = if ($text -match "'Comments':\s*'Failed to Provision (\w+)\(\)") { $Matches[1] } else { 'provisioning' }
    return @{ category='NPS provisioning failed'; reason="$sub() failed on pod $pod. State: ORBIT_PROV Failed."; evidence="Pod: $pod  Sub-step: $sub()" }
  }
  # AWS SHA2 signing timeout (Musarubra sha2 via execute-api).
  # Stage name varies across Jenkinsfile versions: "Signing Test" (older) or
  # "AWS SHA2 Signing Test" (newer/patched). Match either.
  if ($text -match "execute-api\.us-\S+\.amazonaws\.com" -and $text -match "FAILURE IN (AWS SHA2 )?Signing Test") {
    $winerr = if ($text -match "WinError \d+") { $Matches[0] } elseif ($text -match "Errno \d+") { $Matches[0] } else { 'timeout' }
    return @{ category='AWS SHA2 signing timeout'; reason="Signing Test step could not reach the AWS signing VPC endpoint ($winerr)."; evidence='Endpoint: execute-api...amazonaws.com:443 (/create/new/sha2/Musarubra_792C9)' }
  }
  # Mac OSX signing server timeout
  if ($text -match "mac-fastsigningsvr" -and $text -match "FAILURE IN Mac OSX Signing") {
    return @{ category='Mac signing server timeout'; reason='Mac OSX Signing step could not reach the on-prem signing server.'; evidence='Endpoint: mac-fastsigningsvr-qa.corp.entsec.com:4567' }
  }
  # Pip / Artifactory / proxy issue
  if ($text -match "Could not find a version that satisfies the requirement orbit_pypeline") {
    $flavor = if ($text -match 'Cannot connect to proxy') { 'ProxyError (Cannot connect to proxy)' } elseif ($text -match 'artifactory\.trellix.*timed out') { 'ConnectTimeout to artifactory.trellix.com' } else { 'pip install failed' }
    return @{ category='Artifactory / pip proxy'; reason="pip cannot install orbit_pypeline==2.15.0.1 → $flavor. Every downstream orbit.cmd then fails."; evidence='ERROR: No matching distribution found for orbit_pypeline==2.15.0.1' }
  }
  # ABORTED: killed by parent
  if ($row.Result -eq 'ABORTED') {
    return @{ category='ABORTED by parent'; reason="Parent job killed this child mid-run (usually after 'Load Testing Failed: One or more child jobs failed')."; evidence='Finished: ABORTED' }
  }
  # Fallback: last stack trace line
  $lastErr = ($text -split "`n") | Where-Object { $_ -match 'RuntimeError|Exception:|Error:|error:' } | Select-Object -Last 1
  $tail = if ($lastErr) { $lastErr.Trim() } else { '' }
  return @{ category='Unknown failure'; reason='No known error pattern matched.'; evidence=$tail }
}

# ---------- 5) fetch tails + classify for FAILURE / ABORTED / BUILDING(=STUCK candidates)
foreach ($r in $rows) {
  if ($r.Result -in @('FAILURE','ABORTED','BUILDING','ERR')) {
    Write-Host ("Fetching {0} #{1}..." -f $r.Name, $r.Build)
    $text = Fetch-Tail -row $r -tail $TailLines
    # Persist only the last $TailLines to disk (for inspection). Classifier
    # gets the FULL text.
    $lines = $text -split "`n"
    $persist = if ($lines.Count -gt $TailLines) { ($lines | Select-Object -Last $TailLines) -join "`n" } else { $text }
    $out = Join-Path $outDir "$($r.Name)_$($r.Build).log"
    $persist | Out-File -FilePath $out -Encoding utf8
    $c = Classify -text $text -row $r
    $cat = if ($c -and $c.category) { $c.category } else { '' }
    $rea = if ($c -and $c.reason)   { $c.reason }   else { '' }
    $evi = if ($c -and $c.evidence) { $c.evidence } else { '' }
    $r | Add-Member -MemberType NoteProperty -Name Category -Value $cat
    $r | Add-Member -MemberType NoteProperty -Name Reason   -Value $rea
    $r | Add-Member -MemberType NoteProperty -Name Evidence -Value $evi
  } else {
    $r | Add-Member -MemberType NoteProperty -Name Category -Value ''
    $r | Add-Member -MemberType NoteProperty -Name Reason   -Value ''
    $r | Add-Member -MemberType NoteProperty -Name Evidence -Value ''
  }
}

# ---------- 6) split final buckets
$passed = $rows | Where-Object { $_.Result -eq 'SUCCESS' } | Sort-Object Name
$stuck  = $rows | Where-Object { $_.Result -eq 'BUILDING' } | Sort-Object Name
$failed = $rows | Where-Object { $_.Result -in @('FAILURE','ABORTED','ERR') } | Sort-Object Name

if ($IgnoreSigning) {
  $failed = $failed | Where-Object { $_.Category -notin @('AWS SHA2 signing timeout','Mac signing server timeout') }
}

# ---------- 7) render markdown
$parentUrl = "$parentApiRoot/$parentBuild/"
$envUp = $envName.ToUpper()
$md = New-Object System.Text.StringBuilder
[void]$md.AppendLine("*ProTeTo NPS_Tests — Master Run #$parentBuild ($envUp)*")
[void]$md.AppendLine("Link: $parentUrl")
[void]$md.AppendLine("")
[void]$md.AppendLine("✅ $($passed.Count) passed  |  ❌ $($failed.Count) failed  |  🕐 $($stuck.Count) stuck")
if ($IgnoreSigning) { [void]$md.AppendLine("(AWS SHA2 signing and Mac OSX signing failures ignored — known infra issue.)") }
[void]$md.AppendLine("")

# Group failures by category so identical errors collapse into one bullet.
if ($failed.Count -gt 0) {
  [void]$md.AppendLine("*Failed:*")
  [void]$md.AppendLine("")
  $groups = $failed | Group-Object Category | Sort-Object Count -Descending
  foreach ($g in $groups) {
    $labels = ($g.Group | ForEach-Object { $_.Name } | Sort-Object -Unique) -join ', '
    $sample = $g.Group[0]
    [void]$md.AppendLine("• *$labels* — $($sample.Category). $($sample.Reason)")
    if ($sample.Evidence) { [void]$md.AppendLine("  ``$($sample.Evidence)``") }
    [void]$md.AppendLine("")
  }
}

if ($stuck.Count -gt 0) {
  [void]$md.AppendLine("*Stuck:*")
  [void]$md.AppendLine("")
  foreach ($s in $stuck) {
    [void]$md.AppendLine("• *$($s.Name)* — $($s.Reason)")
    if ($s.Evidence) { [void]$md.AppendLine("  ``$($s.Evidence)``") }
  }
  [void]$md.AppendLine("")
  [void]$md.AppendLine("The stuck jobs need someone to kill them (they hold CDA leases) and infra to investigate.")
}

# Optional: passed list — collapsed, one line per OS family so it doesn't dominate the report
if ($passed.Count -gt 0) {
  $lin = ($passed | Where-Object { $_.Name -notmatch '^(w|osx)' } | ForEach-Object { $_.Name }) -join ', '
  $osx = ($passed | Where-Object { $_.Name -match '^osx' } | ForEach-Object { $_.Name }) -join ', '
  $win = ($passed | Where-Object { $_.Name -match '^w'   } | ForEach-Object { $_.Name }) -join ', '
  [void]$md.AppendLine("")
  [void]$md.AppendLine("<details><summary>*Passed ($($passed.Count))*</summary>")
  if ($lin) { [void]$md.AppendLine("Linux — $lin") }
  if ($osx) { [void]$md.AppendLine("OSX — $osx") }
  if ($win) { [void]$md.AppendLine("Windows — $win") }
  [void]$md.AppendLine("</details>")
}

# ---------- 8) write output
if (-not $OutFile) {
  $reportsDir = Join-Path (Get-Location).Path 'reports'
  if (-not (Test-Path $reportsDir)) { New-Item -ItemType Directory $reportsDir | Out-Null }
  $OutFile = Join-Path $reportsDir "load_main_job-$envName$parentBuild-gchat.md"
}
$md.ToString() | Out-File -FilePath $OutFile -Encoding utf8

Write-Host ""
Write-Host "=== Summary ==="
Write-Host ("PASS   : {0}" -f $passed.Count)
Write-Host ("FAIL   : {0}{1}" -f $failed.Count, $(if ($IgnoreSigning) { '  (signing ignored)' } else { '' }))
Write-Host ("STUCK  : {0}" -f $stuck.Count)
Write-Host ""
Write-Host "Report: $OutFile"
Write-Host "Logs  : $outDir"
