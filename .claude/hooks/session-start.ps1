# SessionStart hook — gives Claude immediate context on where you are.
# Emits to stdout, which Claude Code injects as additional context.

$ErrorActionPreference = 'SilentlyContinue'
$lines = @()
$lines += "=== Orbit workspace status ==="

# Active focus
$focusFile = ".claude/state/focus.json"
if (Test-Path $focusFile) {
    try {
        $focus = Get-Content $focusFile -Raw | ConvertFrom-Json
        if ($focus.jira) { $lines += "Active Jira: $($focus.jira)" }
        if ($focus.pr)   { $lines += "Active PR:   $($focus.pr)" }
        if ($focus.note) { $lines += "Note:        $($focus.note)" }
    } catch {}
}

# Per-repo git status — only repos that are git checkouts
$reposDir = "repos"
if (Test-Path $reposDir) {
    Get-ChildItem -Directory $reposDir | ForEach-Object {
        $r = $_.FullName
        if (Test-Path (Join-Path $r ".git")) {
            Push-Location $r
            $branch = (git rev-parse --abbrev-ref HEAD 2>$null)
            $dirty  = (git status --short 2>$null)
            $line = "  [$($_.Name)] branch=$branch"
            if ($dirty) {
                $count = ($dirty -split "`n").Count
                $line += " dirty=$count"
            }
            $lines += $line
            Pop-Location
        }
    }
}

# Recently modified knowledge (top 3, last 7 days)
$kDir = ".claude/knowledge"
if (Test-Path $kDir) {
    $recent = Get-ChildItem -Path $kDir -Filter *.md -ErrorAction SilentlyContinue |
        Where-Object { $_.LastWriteTime -gt (Get-Date).AddDays(-7) } |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 3
    if ($recent) {
        $lines += ""
        $lines += "Recent knowledge updates (last 7 days):"
        foreach ($f in $recent) {
            $lines += ("  - .claude/knowledge/$($f.Name)  ({0:yyyy-MM-dd})" -f $f.LastWriteTime)
        }
    }
}

# Top knowledge gaps (up to 3) — via gaps.ps1 if present
$gapsScript = ".claude/skills/knowledge-gaps/scripts/gaps.ps1"
if (Test-Path $gapsScript) {
    try {
        $gaps = & powershell -NoProfile -ExecutionPolicy Bypass -File $gapsScript 2>$null |
            Select-String -Pattern '^=== ' |
            Select-Object -First 3
        if ($gaps) {
            $lines += ""
            $lines += "Open knowledge gaps (run /knowledge-gaps for full list):"
            foreach ($g in $gaps) { $lines += ("  $($g.Line)") }
        }
    } catch {}
}

# Pending distillation from previous session
$pending = ".claude/state/pending-distillation.json"
if (Test-Path $pending) {
    $lines += ""
    $lines += "*** Pending distillation from previous session - review .claude/state/pending-distillation.json ***"
}

# MCP reminder if nothing configured yet
if (-not (Test-Path ".mcp.json")) {
    $lines += ""
    $lines += "(no .mcp.json yet - Jira/GitHub MCPs not wired)"
}

$lines | ForEach-Object { Write-Output $_ }
