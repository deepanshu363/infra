param(
    [Parameter(Mandatory=$true)][ValidateSet('view','files','diff','checks','linkedJira')]
    [string]$Action,
    [Parameter(Mandatory=$true)][string]$Ref,   # full PR URL, org/repo#N, or owner/repo + -Number
    [int]$Number = 0,
    [int]$MaxDiffLines = 2000
)

$ErrorActionPreference = 'Stop'

# Auto-load secrets from settings.local.json if env vars not already set.
. "$PSScriptRoot\..\..\..\scripts\load-env.ps1"

if (-not $env:GITHUB_PAT)  { Write-Error "GITHUB_PAT is not set. Fill it in .claude/settings.local.json."; exit 1 }
if (-not $env:GHE_HOST)    { Write-Error "GHE_HOST is not set. Fill it in .claude/settings.local.json."; exit 1 }

# Parse $Ref into owner/repo/number.
$owner = $repo = $null; $num = $Number
if ($Ref -match '^https?://([^/]+)/([^/]+)/([^/]+)/pull/(\d+)') {
    $owner = $matches[2]; $repo = $matches[3]; $num = [int]$matches[4]
} elseif ($Ref -match '^([^/]+)/([^/#]+)#(\d+)$') {
    $owner = $matches[1]; $repo = $matches[2]; $num = [int]$matches[3]
} elseif ($Ref -match '^([^/]+)/([^/]+)$' -and $Number -gt 0) {
    $owner = $matches[1]; $repo = $matches[2]; $num = $Number
} else {
    Write-Error "Unrecognized ref: '$Ref'. Use a PR URL, owner/repo#N, or owner/repo with -Number."
    exit 1
}

$base = "https://$($env:GHE_HOST)/api/v3"
$repoPath = "$base/repos/$owner/$repo"
$prPath   = "$repoPath/pulls/$num"

function Invoke-GH($url, $accept = 'application/vnd.github+json') {
    $headers = @{
        Authorization = "Bearer $($env:GITHUB_PAT)"
        Accept        = $accept
        'User-Agent'  = 'orbit-qa-cli'
    }
    return Invoke-RestMethod -Uri $url -Headers $headers -Method GET
}

switch ($Action) {
    'view' {
        $pr = Invoke-GH $prPath
        $checks = $null
        try { $checks = Invoke-GH "$repoPath/commits/$($pr.head.sha)/status" } catch {}
        [PSCustomObject]@{
            Number       = $pr.number
            Title        = $pr.title
            State        = $pr.state
            Draft        = $pr.draft
            Author       = $pr.user.login
            BaseRef      = $pr.base.ref
            HeadRef      = $pr.head.ref
            HeadSha      = $pr.head.sha
            Url          = $pr.html_url
            ChangedFiles = $pr.changed_files
            Additions    = $pr.additions
            Deletions    = $pr.deletions
            Mergeable    = $pr.mergeable
            CiState      = if ($checks) { $checks.state } else { 'unknown' }
            Body         = $pr.body
        } | Format-List
    }
    'files' {
        $files = Invoke-GH "$prPath/files?per_page=100"
        $files | Sort-Object -Property @{e='changes';Descending=$true} | Select-Object filename, status, additions, deletions, changes | Format-Table -AutoSize
    }
    'diff' {
        # Raw diff via custom Accept header
        $diff = Invoke-GH $prPath 'application/vnd.github.diff'
        $lines = $diff -split "`n"
        if ($lines.Count -gt $MaxDiffLines) {
            ($lines | Select-Object -First $MaxDiffLines) -join "`n"
            Write-Output "`n--- TRUNCATED: $($lines.Count) total lines, showing first $MaxDiffLines ---"
        } else {
            $diff
        }
    }
    'checks' {
        $pr = Invoke-GH $prPath
        $status = Invoke-GH "$repoPath/commits/$($pr.head.sha)/status"
        [PSCustomObject]@{ State = $status.state; Total = $status.total_count } | Format-List
        $status.statuses | Select-Object context, state, description | Format-Table -AutoSize
    }
    'linkedJira' {
        $pr = Invoke-GH $prPath
        $keys = $env:JIRA_PROJECT_KEYS -split ','
        $pattern = '(' + (($keys | ForEach-Object { [regex]::Escape($_.Trim()) }) -join '|') + ')-\d+'
        $haystack = "$($pr.title) $($pr.body) $($pr.head.ref)"
        $found = [regex]::Matches($haystack, $pattern) | ForEach-Object { $_.Value } | Sort-Object -Unique
        if ($found) { $found } else { Write-Output "(no Jira keys matched in title/body/branch)" }
    }
}
