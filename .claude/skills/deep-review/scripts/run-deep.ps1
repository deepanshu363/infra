# run-deep.ps1 - deep-pass prep/check for one ticket.
#
# Two actions:
#   -Action check  -> decide one of: SKIP exists | STUB trivial-bumps | STUB no-prs | READY <bundle-path>
#                     Writes the stub .md itself if STUB; emits a bundle.json describing the diff fetches
#                     Claude needs to perform when READY.
#   -Action finalize -> after Claude has fetched diffs into <KEY>.diffs/ and dispatched the subagent, this
#                       writes the subagent's reply to <KEY>.md and runs the grep-validate pass on citations.

[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('check','finalize')][string]$Action,
    [Parameter(Mandatory)][string]$Ticket,
    [Parameter(Mandatory)][string]$StateDir,
    [int]$MaxDiffLines = 1500,
    [switch]$Force,
    # finalize-only:
    [string]$SubagentReplyFile
)

$ErrorActionPreference = 'Stop'

$ticketsDir = Join-Path $StateDir 'tickets'
if (-not (Test-Path $ticketsDir)) { New-Item -ItemType Directory -Path $ticketsDir -Force | Out-Null }
$mdPath = Join-Path $ticketsDir "$Ticket.md"
$diffsDir = Join-Path $ticketsDir "$Ticket.diffs"

if ($Action -eq 'check') {
    if ((Test-Path $mdPath) -and -not $Force) { Write-Output "SKIP exists $mdPath"; exit 0 }

    $prsPath = Join-Path $StateDir 'prs.json'
    if (-not (Test-Path $prsPath)) { Write-Output "ERR prs-json-missing"; exit 1 }
    $prsDoc = Get-Content $prsPath -Raw | ConvertFrom-Json
    $entry = $prsDoc.ticket_prs | Where-Object { $_.ticket -eq $Ticket } | Select-Object -First 1

    # No PRs - emit stub directly
    if (-not $entry -or -not $entry.prs -or $entry.prs.Count -eq 0) {
        $stub = @"
# $Ticket - (no PRs found)

## Status

No PRs were discovered for this ticket as of the discovery pass. Three possibilities:

1. Dev work not yet pushed to GitHub Enterprise.
2. PRs exist in a repo that is not crawled by the release-discovery search.
3. The Jira ticket is mis-linked, or the work happens outside GHE entirely.

Recommended: ask the assignee before Gate 1 approval. Do not assume the release is shippable
without confirmation that the change set is empty by design.

## Purpose

(See the Jira ticket - no PR-level analysis possible without code.)

## Issue

(See the Jira ticket description.)

## Questions for the dev

- Has the work for this ticket been pushed yet? If yes, in which repo and PR number?
- If the work is out of scope for code changes (e.g. config-only, manual ops), what was actually done?
- Should this ticket still be part of the 4.x.y release, or should it be moved out of the fixVersion?

## Questions for QA (you)

- Is there a repo not currently crawled by the release-discovery search that this work might live in? If yes, the repo list in the discovery agent needs extending.
- If the dev confirms no code change is needed, what manual validation step (if any) should be recorded against this ticket?
"@
        $stub | Set-Content $mdPath -Encoding utf8
        Write-Output "STUB no-prs $mdPath"
        exit 0
    }

    # Trivial-dependency-bump detection
    $bumpPattern = '^(package\.json|package-lock\.json|.*\.csproj|requirements\.txt|go\.mod|go\.sum|Gemfile\.lock|poetry\.lock|pnpm-lock\.yaml|yarn\.lock)$'
    $allTrivial = $true
    foreach ($pr in $entry.prs) {
        foreach ($f in $pr.changed_files) {
            $leaf = ($f -split '/')[-1]
            if ($leaf -notmatch $bumpPattern) { $allTrivial = $false; break }
        }
        if (-not $allTrivial) { break }
    }
    if ($allTrivial) {
        $lines = @("# $Ticket - dependency bump", '', '## What dev changed', '')
        foreach ($pr in $entry.prs) {
            $lines += "- PR #$($pr.number) [$($pr.repo)]: $($pr.title) - $($pr.changed_files.Count) lockfile/manifest files only"
        }
        $lines += @(
            '', '## Expert correctness opinion', '',
            'Verdict: looks correct (dependency-bump-only change, no behavioral diff to review).',
            '', '## Questions for the dev', '',
            'None - dependency-only bump; intent is clear from the lockfile changes.',
            '', '## What QA should test', '',
            '1. Confirm baseline jobs still pass on the bumped versions. No targeted test needed.',
            '', '## Questions for QA (you)', '',
            'None - existing baseline coverage should catch any regression introduced by the bumped versions.'
        )
        ($lines -join "`n") | Set-Content $mdPath -Encoding utf8
        Write-Output "STUB trivial-bumps $mdPath"
        exit 0
    }

    # READY: prepare bundle describing diffs Claude needs to fetch
    if (-not (Test-Path $diffsDir)) { New-Item -ItemType Directory -Path $diffsDir -Force | Out-Null }
    $bundle = [ordered]@{
        ticket = $Ticket
        diffs_dir = $diffsDir
        md_out = $mdPath
        max_diff_lines = $MaxDiffLines
        prs = @()
    }
    foreach ($pr in $entry.prs) {
        $bundle.prs += [ordered]@{
            url = $pr.url
            repo = $pr.repo
            number = $pr.number
            title = $pr.title
            ref = "trellix-utilities/$($pr.repo)#$($pr.number)"
            diff_path = (Join-Path $diffsDir "$($pr.repo)-$($pr.number).diff")
            changed_files = $pr.changed_files
        }
    }
    $bundlePath = Join-Path $ticketsDir "$Ticket.bundle.json"
    $bundle | ConvertTo-Json -Depth 8 | Set-Content $bundlePath -Encoding utf8
    Write-Output "READY $bundlePath"
    exit 0
}

if ($Action -eq 'finalize') {
    if (-not $SubagentReplyFile) { Write-Output "ERR finalize-needs-SubagentReplyFile"; exit 1 }
    if (-not (Test-Path $SubagentReplyFile)) { Write-Output "ERR reply-file-missing $SubagentReplyFile"; exit 1 }

    $reply = Get-Content $SubagentReplyFile -Raw

    # Grep-validate: every `path/something.ext:NN` citation must appear in one of the spooled diffs.
    $warnings = @()
    if (Test-Path $diffsDir) {
        $diffText = (Get-ChildItem $diffsDir -Filter *.diff -ErrorAction SilentlyContinue | Get-Content -Raw) -join "`n"
        # Match patterns like `Provisioner/Foo.cs:42` or `src/routes/App.tsx:10-15`
        $citations = [regex]::Matches($reply, '`([A-Za-z0-9_./\\-]+\.[A-Za-z0-9]+)(:\d+(-\d+)?)?`') |
            ForEach-Object { $_.Groups[1].Value } |
            Sort-Object -Unique
        foreach ($cite in $citations) {
            $leaf = ($cite -split '[\\/]')[-1]
            if ($diffText -notmatch [regex]::Escape($leaf)) {
                $warnings += "cited path not found in spooled diffs: $cite"
            }
        }
    } else {
        $warnings += "no diffs directory found - all citations unverified"
    }

    if ($warnings.Count -gt 0) {
        $reply += "`n`n## Verification warnings`n`n"
        foreach ($w in $warnings) { $reply += "- $w`n" }
    }

    $reply | Set-Content $mdPath -Encoding utf8
    Write-Output "OK $mdPath ($($warnings.Count) warnings)"
    exit 0
}
