# update-progress.ps1 - deterministic per-ticket .md mutator + release-level progress.md generator.
#
# Pre-requisite: <StateDir>/jira-snapshot.json exists (written by the refresh workflow).
# Optional:    <StateDir>/jira-snapshot.prev.json (last snapshot, for delta).
#
# For each ticket whose .md exists under <StateDir>/tickets/<KEY>.md:
#   1. Prepend "**Jira:** [<KEY>](<url>) - <status> - last updated <date>" right after the H1 if missing/stale.
#   2. Insert/replace "## Progress" section just before the "## Review provenance" footer (or at end if missing).
#      Progress section reflects: status change vs. prev snapshot, new comments since prev snapshot,
#      currently outstanding dev questions, currently outstanding QA questions, deep-review verdicts.
#
# Then generate <StateDir>/progress.md - the release-level rollup.

[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$StateDir,
    [string]$JiraBase = 'https://enterprisetools.atlassian.net/browse'
)

$ErrorActionPreference = 'Stop'

if (-not (Test-Path $StateDir)) { Write-Output "ERR state-dir-missing $StateDir"; exit 1 }

$snapPath  = Join-Path $StateDir 'jira-snapshot.json'
$prevPath  = Join-Path $StateDir 'jira-snapshot.prev.json'
if (-not (Test-Path $snapPath)) { Write-Output "ERR snapshot-missing $snapPath - run the refresh workflow first"; exit 1 }

$snap = Get-Content $snapPath -Raw | ConvertFrom-Json
$prev = if (Test-Path $prevPath) { Get-Content $prevPath -Raw | ConvertFrom-Json } else { $null }

$prevByTicket = @{}
if ($prev) {
    foreach ($t in $prev.tickets) { $prevByTicket[$t.ticket] = $t }
}

$nowIso = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")

$ticketsDir = Join-Path $StateDir 'tickets'
$ticketSummaries = New-Object System.Collections.Generic.List[object]

foreach ($t in $snap.tickets) {
    $key   = $t.ticket
    $mdPath = Join-Path $ticketsDir "$key.md"
    if (-not (Test-Path $mdPath)) {
        $ticketSummaries.Add([pscustomobject]@{
            ticket = $key; status = $t.status; updated = $t.updated
            md_path = $null; has_writeup = $false
            outstanding_dev_q = 0; outstanding_qa_q = 0; new_comments = 0; status_changed = $false
            risk_level = $null; correctness_verdict = $null; completeness_verdict = $null
        })
        continue
    }

    $url = "$JiraBase/$key"
    $statusLine = "**Jira:** [$key]($url) | Status: **$($t.status)** | Updated: $($t.updated) | Refreshed: $nowIso"
    if ($t.assignee) { $statusLine += " | Assignee: $($t.assignee)" }

    $md = Get-Content $mdPath -Raw
    $lines = $md -split "`r?`n"

    # 1. Header rewrite. Find first non-empty line after H1; if it's already a "**Jira:**" line, replace it. Otherwise insert.
    $h1Idx = -1
    for ($i = 0; $i -lt $lines.Length; $i++) {
        if ($lines[$i] -match '^#\s+') { $h1Idx = $i; break }
    }
    if ($h1Idx -ge 0) {
        # find next non-empty line
        $nextIdx = $h1Idx + 1
        while ($nextIdx -lt $lines.Length -and $lines[$nextIdx].Trim() -eq '') { $nextIdx++ }
        if ($nextIdx -lt $lines.Length -and $lines[$nextIdx] -match '^\*\*Jira:\*\*') {
            # replace existing
            $lines[$nextIdx] = $statusLine
        } else {
            # insert: blank, statusLine, blank
            $before = $lines[0..$h1Idx]
            $after  = if ($h1Idx + 1 -lt $lines.Length) { $lines[($h1Idx+1)..($lines.Length-1)] } else { @() }
            $lines = $before + @('', $statusLine) + $after
        }
    }

    # 2. Delta vs. prev snapshot
    $prevTicket = $prevByTicket[$key]
    $newComments = @()
    $statusChanged = $false
    $prevStatus = $null
    if ($prevTicket) {
        $prevStatus = $prevTicket.status
        if ($prevTicket.status -ne $t.status) { $statusChanged = $true }
        # New comments: any in current snapshot whose 'created' timestamp is after the latest seen in prev snapshot
        $prevCommentIds = @{}
        if ($prevTicket.comments) {
            foreach ($c in $prevTicket.comments) { $prevCommentIds[$c.id] = $true }
        }
        if ($t.comments) {
            foreach ($c in $t.comments) {
                if (-not $prevCommentIds.ContainsKey($c.id)) { $newComments += $c }
            }
        }
    } else {
        # First refresh - establish baseline. No "new comments" delta to surface.
    }

    # 3. Extract outstanding dev-questions and qa-questions from the existing .md (count bullet/line items).
    $mdJoined = $lines -join "`n"
    $devQCount = 0; $qaQCount = 0
    if ($mdJoined -match '(?ms)## Questions for the dev\s*\r?\n(.+?)(?=\n## |\n---|\z)') {
        $section = $matches[1]
        $devQCount = ([regex]::Matches($section, '(?m)^\s*[-*]\s+|^\s*\d+\.\s+')).Count
        if ($devQCount -eq 0 -and $section -notmatch '(?i)^None\b' -and $section.Trim()) { $devQCount = 1 }
    }
    if ($mdJoined -match '(?ms)## Questions for QA \(you[^\)]*\)\s*\r?\n(.+?)(?=\n## |\n---|\z)') {
        $section = $matches[1]
        $qaQCount = ([regex]::Matches($section, '(?m)^\s*[-*]\s+|^\s*\d+\.\s+')).Count
        if ($qaQCount -eq 0 -and $section -notmatch '(?i)^None\b' -and $section.Trim()) { $qaQCount = 1 }
    }

    # 4. Extract verdicts from "## Review provenance" footer (if present)
    $corrV = $null; $compV = $null
    if ($mdJoined -match 'Correctness reviewer:\s*([^\r\n]+)') { $corrV = $matches[1].Trim() }
    if ($mdJoined -match 'Completeness reviewer:\s*([^\r\n]+)') { $compV = $matches[1].Trim() }

    # 5. Pull risk_level from light-pass JSON if available
    $riskLevel = $null
    $lightPath = Join-Path $ticketsDir "$key-light.json"
    if (Test-Path $lightPath) {
        try { $riskLevel = (Get-Content $lightPath -Raw | ConvertFrom-Json).risk_level } catch {}
    }

    # 6. Build Progress section
    $progLines = New-Object System.Collections.Generic.List[string]
    $progLines.Add("## Progress")
    $progLines.Add("")
    $progLines.Add("_Last refreshed: ${nowIso}_")
    $progLines.Add("")
    $progLines.Add("**Current state:**")
    $progLines.Add("- Jira status: **$($t.status)**" + $(if ($statusChanged) { " (was: $prevStatus)" } else { "" }))
    $riskDisplay = if ($riskLevel) { $riskLevel } else { 'unknown' }
    $progLines.Add("- Risk (deep-review): **$riskDisplay**")
    if ($corrV) { $progLines.Add("- Correctness verdict: $corrV") }
    if ($compV) { $progLines.Add("- Completeness verdict: $compV") }
    $progLines.Add("- Outstanding Questions for dev: **$devQCount**")
    $progLines.Add("- Outstanding Questions for QA: **$qaQCount**")
    $progLines.Add("")

    if ($newComments.Count -gt 0) {
        $progLines.Add("**New Jira comments since last refresh ($($newComments.Count)):**")
        $progLines.Add("")
        foreach ($c in $newComments) {
            $body = if ($c.body) { ($c.body -replace '\s+', ' ').Trim() } else { '(empty body)' }
            if ($body.Length -gt 280) { $body = $body.Substring(0, 280) + '...' }
            $progLines.Add("- **$($c.author)** _($($c.created))_: $body")
        }
        $progLines.Add("")
        $progLines.Add("> Check the comments above. If the dev answered any of your 'Questions for the dev', strike them out in that section and move the answer here.")
        $progLines.Add("")
    } elseif ($prev) {
        $progLines.Add("**No new Jira comments since last refresh.**")
        $progLines.Add("")
    } else {
        $progLines.Add("**Initial refresh - baseline established. Future refreshes will show new comments / status changes here.**")
        $progLines.Add("")
    }

    if ($statusChanged) {
        $progLines.Add("**STATUS CHANGED: $prevStatus -> $($t.status)** - re-confirm whether the deep-review writeup is still accurate.")
        $progLines.Add("")
    }

    $progLines.Add("**QA validation log (fill in as you test):**")
    $progLines.Add("")
    $progLines.Add("- [ ] Reviewed deep-review writeup")
    $progLines.Add("- [ ] Asked dev outstanding questions")
    $progLines.Add("- [ ] Ran proposed Jenkins jobs for this ticket")
    $progLines.Add("- [ ] Manual validation steps completed")
    $progLines.Add("- [ ] Signed off")
    $progLines.Add("")

    $progressBlock = ($progLines -join "`n")

    # 7. Insert/replace Progress section in the .md.
    $newMd = $lines -join "`n"
    if ($newMd -match '(?ms)(\n## Progress\s*\r?\n.*?)(?=\n## |\n---\s*\n## Review provenance|\z)') {
        $newMd = $newMd -replace '(?ms)(\n## Progress\s*\r?\n.*?)(?=\n## |\n---\s*\n## Review provenance|\z)', "`n$progressBlock`n"
    } elseif ($newMd -match '(?ms)\n---\s*\n## Review provenance') {
        $newMd = $newMd -replace '(?ms)(\n---\s*\n## Review provenance)', "`n$progressBlock`n`$1"
    } else {
        $newMd = $newMd.TrimEnd() + "`n`n$progressBlock`n"
    }

    Set-Content $mdPath -Value $newMd -Encoding utf8 -NoNewline:$false

    $ticketSummaries.Add([pscustomobject]@{
        ticket = $key
        status = $t.status
        prev_status = $prevStatus
        status_changed = $statusChanged
        updated = $t.updated
        assignee = $t.assignee
        md_path = $mdPath
        has_writeup = $true
        outstanding_dev_q = $devQCount
        outstanding_qa_q = $qaQCount
        new_comments = $newComments.Count
        risk_level = $riskLevel
        correctness_verdict = $corrV
        completeness_verdict = $compV
    })

    Write-Output "OK $mdPath"
}

# ----- Generate release-level progress.md -----
$progressPath = Join-Path $StateDir 'progress.md'
$release = $snap.version
$total = $ticketSummaries.Count
$withWriteup = ($ticketSummaries | Where-Object has_writeup).Count

$totalDevQ = ($ticketSummaries | Measure-Object outstanding_dev_q -Sum).Sum
$totalQaQ  = ($ticketSummaries | Measure-Object outstanding_qa_q -Sum).Sum
$totalNewComments = ($ticketSummaries | Measure-Object new_comments -Sum).Sum
$statusChangedCount = ($ticketSummaries | Where-Object status_changed).Count

$blockers = $ticketSummaries | Where-Object {
    $_.has_writeup -and $_.risk_level -eq 'high' -and $_.status -notin @('Done','Closed','Resolved')
}

$rl = "`n"
$out = New-Object System.Collections.Generic.List[string]
$out.Add("# Orbit Release $release - validation progress")
$out.Add("")
$out.Add("_Last refreshed: ${nowIso}_")
$out.Add("")
$out.Add("This document is the **living rollup** of the release validation. Re-run the refresh workflow to update Jira state and recompute deltas.")
$out.Add("")
$out.Add("- **Tickets in scope:** $total")
$out.Add("- **Deep writeups generated:** $withWriteup / $total")
$out.Add("- **Outstanding Questions for dev (total):** $totalDevQ")
$out.Add("- **Outstanding Questions for QA (total):** $totalQaQ")
$out.Add("- **New Jira comments since last refresh:** $totalNewComments")
$out.Add("- **Status changes since last refresh:** $statusChangedCount")
$out.Add("- **Blockers (HIGH risk, not Done):** $($blockers.Count)")
$out.Add("")

$out.Add("## Per-ticket status")
$out.Add("")
$out.Add("| Ticket | Risk | Jira status | Correctness | Completeness | Dev Q | QA Q | New comments | Writeup |")
$out.Add("|---|---|---|---|---|---:|---:|---:|---|")
foreach ($s in ($ticketSummaries | Sort-Object @{e={ $rmap = @{high=0;med=1;low=2}; if ($_.risk_level -and $rmap.ContainsKey($_.risk_level)) { $rmap[$_.risk_level] } else { 3 } }}, ticket)) {
    $tk = $s.ticket
    $st = if ($s.status_changed) { "**$($s.status)** (was: $($s.prev_status))" } else { $s.status }
    $wu = if ($s.has_writeup) { "[link](tickets/$tk.md)" } else { "_no writeup_" }
    $jiraLink = "[$tk]($JiraBase/$tk)"
    $rl2 = if ($s.risk_level) { $s.risk_level.ToUpper() } else { "-" }
    $cv = if ($s.correctness_verdict) { $s.correctness_verdict } else { "-" }
    $cp = if ($s.completeness_verdict) { $s.completeness_verdict } else { "-" }
    $nc = if ($s.new_comments -gt 0) { "**$($s.new_comments)**" } else { "0" }
    $out.Add("| $jiraLink | $rl2 | $st | $cv | $cp | $($s.outstanding_dev_q) | $($s.outstanding_qa_q) | $nc | $wu |")
}
$out.Add("")

if ($blockers.Count -gt 0) {
    $out.Add("## Blockers")
    $out.Add("")
    $out.Add("Tickets flagged HIGH risk that are still in flight. These need either dev answers, a clarified scope, or active QA validation before release sign-off:")
    $out.Add("")
    foreach ($b in $blockers) {
        $out.Add("- **[$($b.ticket)]($JiraBase/$($b.ticket))** _($($b.status))_ - $($b.outstanding_dev_q) open dev question(s), $($b.outstanding_qa_q) open QA question(s). See [tickets/$($b.ticket).md](tickets/$($b.ticket).md)")
    }
    $out.Add("")
}

# Tickets without writeups (no-PR stubs aside, this would be a coverage gap)
$noWriteup = $ticketSummaries | Where-Object { -not $_.has_writeup }
if ($noWriteup.Count -gt 0) {
    $out.Add("## Tickets without a writeup")
    $out.Add("")
    foreach ($n in $noWriteup) {
        $out.Add("- [$($n.ticket)]($JiraBase/$($n.ticket)) ($($n.status)) - deep-review did not produce a .md for this ticket. Re-run deep-review or investigate why.")
    }
    $out.Add("")
}

# Recent Jira activity summary
$ticketsWithComments = $ticketSummaries | Where-Object { $_.new_comments -gt 0 }
if ($ticketsWithComments.Count -gt 0) {
    $out.Add("## Recent Jira activity since last refresh")
    $out.Add("")
    foreach ($s in $ticketsWithComments) {
        $out.Add("- **[$($s.ticket)]($JiraBase/$($s.ticket))**: $($s.new_comments) new comment(s) - see [tickets/$($s.ticket).md](tickets/$($s.ticket).md) Progress section for details")
    }
    $out.Add("")
} elseif ($prev) {
    $out.Add("## Recent Jira activity since last refresh")
    $out.Add("")
    $out.Add("_No new comments or status changes on any ticket._")
    $out.Add("")
}

$out.Add("## How to use this file")
$out.Add("")
$out.Add('1. **Per-ticket review:** open the `tickets/<KEY>.md` files (sorted by risk above). Each contains the full cross-validated deep writeup PLUS a `## Progress` section reflecting current state.')
$out.Add('2. **Refresh:** re-run the refresh workflow when you want to pull the latest Jira state. New comments and status changes will be surfaced in the Progress sections + here.')
$out.Add('3. **Sign-off:** a ticket is sign-off-ready when its Progress checklist is complete and no open dev/QA questions remain.')
$out.Add("")
$out.Add("---")
$out.Add('_Generated by `deep-review/scripts/update-progress.ps1`. Snapshot at `jira-snapshot.json`. To diff against the previous refresh, see `jira-snapshot.prev.json`._')

Set-Content -Path $progressPath -Value ($out -join "`n") -Encoding utf8
Write-Output "OK $progressPath ($($ticketSummaries.Count) tickets summarized)"
