# PreToolUse hook for Bash — blocks obviously destructive commands.
# Receives JSON on stdin with tool_input.command; exit 2 blocks the call.

$ErrorActionPreference = 'Stop'
try {
    $payload = [Console]::In.ReadToEnd() | ConvertFrom-Json
} catch {
    exit 0   # malformed payload — don't break the session
}

$cmd = $payload.tool_input.command
if (-not $cmd) { exit 0 }

# Patterns we never want to run silently.
$blocked = @(
    'rm\s+-rf\s+/',
    'rm\s+-rf\s+~',
    'rm\s+-rf\s+\$',
    'git\s+push\s+.*--force(?!-with-lease)',
    'git\s+reset\s+--hard\s+origin',
    'kubectl\s+delete.*--all',
    'DROP\s+DATABASE',
    'TRUNCATE\s+TABLE',
    ':\(\)\{\s*:\|:&\s*\};:'    # fork bomb
)

foreach ($pattern in $blocked) {
    if ($cmd -match $pattern) {
        Write-Error "guard-bash: refusing command matching /$pattern/ — ask the user to run it themselves if intentional."
        exit 2
    }
}

exit 0
