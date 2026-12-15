# run-light.ps1 - light-pass risk triage for one ticket.
# Pure data manipulation: reads prs.json + plan.json + injected Jira summary;
# applies the heuristic in SKILL.md; writes tickets/<KEY>-light.json.

[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Ticket,
    [Parameter(Mandatory)][string]$StateDir,
    [string]$JiraSummary = '',
    [string]$JiraStatus = '',
    [switch]$Force
)

$ErrorActionPreference = 'Stop'

if (-not (Test-Path $StateDir)) { Write-Output "ERR state-dir-missing $StateDir"; exit 1 }
$prsPath = Join-Path $StateDir 'prs.json'
if (-not (Test-Path $prsPath)) { Write-Output "ERR prs-json-missing $prsPath"; exit 1 }

$ticketsDir = Join-Path $StateDir 'tickets'
if (-not (Test-Path $ticketsDir)) { New-Item -ItemType Directory -Path $ticketsDir -Force | Out-Null }

$outPath = Join-Path $ticketsDir "$Ticket-light.json"
if ((Test-Path $outPath) -and -not $Force) { Write-Output "SKIP exists $outPath"; exit 0 }

$prsDoc = Get-Content $prsPath -Raw | ConvertFrom-Json
$entry = $prsDoc.ticket_prs | Where-Object { $_.ticket -eq $Ticket } | Select-Object -First 1

$planJobs = @()
$planPath = Join-Path $StateDir 'plan.json'
if (Test-Path $planPath) {
    try {
        $planDoc = Get-Content $planPath -Raw | ConvertFrom-Json
        $planJobs = $planDoc.plan | Where-Object { $_.why -match [regex]::Escape($Ticket) }
    } catch {}
}

$timestamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")

# Branch 1: no PRs for this ticket (entry missing OR empty prs array)
$hasPrs = $entry -and $entry.prs -and ($entry.prs.Count -gt 0)
if (-not $hasPrs) {
    $devDoneStatuses = @('Done','Ready for Testing','In Testing','Closed','Resolved')
    $riskLevel = if ($devDoneStatuses -contains $JiraStatus) { 'high' } else { 'med' }
    $obj = [ordered]@{
        ticket = $Ticket
        generated_at = $timestamp
        mode = 'light'
        summary = if ($JiraSummary) { $JiraSummary } else { '(no Jira summary provided)' }
        jira_status = $JiraStatus
        risk_level = $riskLevel
        risk_reasons = @('No PRs linked - dev code not pushed, ticket mis-linked, or work in a repo not crawled')
        pr_count = 0
        merged_pr_count = 0
        open_pr_count = 0
        top_changed_areas = @()
        qa_test_suggestions = @('Confirm with assignee before signing off release')
        notes_for_deep_pass = 'Deep pass will emit a stub - no diffs to review.'
    }
    $obj | ConvertTo-Json -Depth 6 | Set-Content $outPath -Encoding utf8
    Write-Output "OK $outPath"
    exit 0
}

# Branch 2: regular path. Apply heuristic.
$allFiles = @()
$repoSet = New-Object System.Collections.Generic.HashSet[string]
$mergedCount = 0
$openCount = 0
foreach ($pr in $entry.prs) {
    $repoSet.Add($pr.repo) | Out-Null
    if ($pr.state -eq 'merged') { $mergedCount++ }
    elseif ($pr.state -eq 'open') { $openCount++ }
    foreach ($f in $pr.changed_files) {
        $allFiles += [pscustomobject]@{ repo = $pr.repo; file = $f; full = "$($pr.repo)/$f" }
    }
}

# Risk level
$riskReasons = New-Object System.Collections.Generic.List[string]
$riskLevel = 'low'

# High-risk only when a path strongly signals secret material, auth code, or infra-as-code.
# Deliberately NOT included (too broad / too common): appsettings.json, *Settings.cs, *Permissions* paths -
# every .NET PR touches appsettings, "Settings" is a Provisioner namespace, "Permissions" is a feature name.
# These show up correctly as MED via cross-repo / file-count thresholds instead.
$highPatterns = '(?i)(/auth/|/security/|/crypto/|Credential|Vault|/Secret|secrets\.ya?ml|\.env(\.|$|\.j2$)|\.tf$|terraform/|service-account)'
$highHits = $allFiles | Where-Object { $_.full -match $highPatterns } | Select-Object -First 5
if ($highHits) {
    $riskLevel = 'high'
    $sample = ($highHits | ForEach-Object { $_.file } | Select-Object -First 3) -join ', '
    $riskReasons.Add("touches sensitive paths (security / settings / IaC): $sample")
}

# Per-repo "big change with no tests" check
$byRepo = $allFiles | Group-Object repo
foreach ($g in $byRepo) {
    if ($g.Count -gt 10) {
        $hasTests = $g.Group | Where-Object { $_.file -match '(?i)test|spec' }
        if (-not $hasTests) {
            $riskLevel = 'high'
            $riskReasons.Add("$($g.Name) has $($g.Count) changed files with zero test files")
        }
    }
}

if ($riskLevel -ne 'high') {
    # Med checks
    if ($repoSet.Count -ge 2) {
        $riskLevel = 'med'
        $riskReasons.Add("cross-repo: spans $($repoSet.Count) repos ($(($repoSet) -join ', '))")
    }
    if ($allFiles.Count -gt 20) {
        $riskLevel = 'med'
        $riskReasons.Add("large change: $($allFiles.Count) total files")
    }
    $pipelineHits = $allFiles | Where-Object { $_.full -match '(?i)Jenkinsfile|pipeline-common/vars/|\.groovy$' }
    if ($pipelineHits) {
        $riskLevel = 'med'
        $names = ($pipelineHits | ForEach-Object { $_.file } | Select-Object -First 3 | Sort-Object -Unique) -join ', '
        $riskReasons.Add("touches pipeline / Groovy: $names")
    }
}

if ($riskReasons.Count -eq 0) {
    $riskReasons.Add("small, single-repo change with no sensitive-path matches")
}

# Top changed areas - group by repo/<first-segment>
$areaKey = {
    param($f)
    $parts = $f.file -split '/'
    if ($parts.Count -ge 2) { "$($f.repo)/$($parts[0])" } else { $f.repo }
}
$areas = $allFiles | Group-Object -Property { & $areaKey $_ } |
    Sort-Object Count -Descending |
    Select-Object -First 5 |
    ForEach-Object { "$($_.Name) ($($_.Count) files)" }

# QA test suggestions - lift from plan.json entries that mention this ticket
$qaSuggestions = @()
if ($planJobs) {
    $qaSuggestions = $planJobs | ForEach-Object { $_.name } | Sort-Object -Unique | Select-Object -First 5
}
if (-not $qaSuggestions) {
    $qaSuggestions = @('See plan.json after Phase 2 for proposed jobs')
}

# Summary - prefer Jira if given, else compose from PR titles
$summary = if ($JiraSummary) { $JiraSummary } else {
    "(no Jira summary) - PRs: " + (($entry.prs | ForEach-Object { $_.title } | Select-Object -First 2) -join ' / ')
}

$obj = [ordered]@{
    ticket = $Ticket
    generated_at = $timestamp
    mode = 'light'
    summary = $summary
    jira_status = $JiraStatus
    risk_level = $riskLevel
    risk_reasons = @($riskReasons)
    pr_count = $entry.prs.Count
    merged_pr_count = $mergedCount
    open_pr_count = $openCount
    top_changed_areas = @($areas)
    qa_test_suggestions = @($qaSuggestions)
    notes_for_deep_pass = ''
}

$obj | ConvertTo-Json -Depth 6 | Set-Content $outPath -Encoding utf8
Write-Output "OK $outPath"
