# Stop hook — fires when a Claude Code conversation ends.
#
# Compares mtimes against .claude/state/session-start.stamp (written by SessionStart)
# and emits a "Session discoveries" summary listing knowledge/memory files
# modified during this session. Writes the summary to
# .claude/state/pending-distillation.json so the NEXT SessionStart can surface it
# for user confirm/edit.

$ErrorActionPreference = 'SilentlyContinue'

$stateDir = ".claude/state"
$stamp    = "$stateDir/session-start.stamp"
$pending  = "$stateDir/pending-distillation.json"

if (-not (Test-Path $stateDir)) { New-Item -ItemType Directory -Path $stateDir | Out-Null }

# Determine session-start time (default: 4h ago if no stamp)
$startTime = if (Test-Path $stamp) {
    (Get-Item $stamp).LastWriteTime
} else {
    (Get-Date).AddHours(-4)
}

# Collect modified files since session start
$scanDirs = @(".claude/knowledge", "$env:USERPROFILE/.claude/projects/c--Users-DeepanshuAggarwal-jarvis/memory")
$changes = @()
foreach ($d in $scanDirs) {
    if (-not (Test-Path $d)) { continue }
    Get-ChildItem -Path $d -Filter *.md -Recurse -ErrorAction SilentlyContinue |
        Where-Object { $_.LastWriteTime -gt $startTime } |
        ForEach-Object {
            $rel = $_.FullName.Replace((Get-Location).Path, '.').Replace('\', '/')
            $changes += [PSCustomObject]@{
                path = $rel
                modified = $_.LastWriteTime.ToString('o')
                size = $_.Length
            }
        }
}

if (-not $changes -or $changes.Count -eq 0) {
    # Refresh stamp for next session even when nothing changed
    Set-Content -Path $stamp -Value (Get-Date).ToString('o') -Encoding utf8
    exit 0
}

# Emit the summary to stdout (visible in transcript)
Write-Output "=== Session discoveries ==="
Write-Output "These files were created or updated this session:"
foreach ($c in $changes) {
    Write-Output ("  - {0}  ({1} bytes)" -f $c.path, $c.size)
}
Write-Output ""
Write-Output "Review on next session start. To discard, delete .claude/state/pending-distillation.json"

# Persist for next SessionStart to surface
$payload = [PSCustomObject]@{
    capturedAt = (Get-Date).ToString('o')
    changes    = $changes
}
$payload | ConvertTo-Json -Depth 4 | Set-Content -Path $pending -Encoding utf8

# Refresh stamp for the next session
Set-Content -Path $stamp -Value (Get-Date).ToString('o') -Encoding utf8

exit 0
