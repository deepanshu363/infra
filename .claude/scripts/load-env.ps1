# Load env vars from .claude/settings.local.json into the current session.
# Dot-source from any script that needs them:
#   . "$PSScriptRoot\..\..\scripts\load-env.ps1"
# Or interactively:
#   . .claude\scripts\load-env.ps1

param([string]$SettingsPath = "$PSScriptRoot\..\settings.local.json")

if (-not (Test-Path $SettingsPath)) {
    Write-Warning "load-env: $SettingsPath not found; skipping."
    return
}

try {
    $cfg = Get-Content $SettingsPath -Raw | ConvertFrom-Json
} catch {
    Write-Warning "load-env: failed to parse settings.local.json: $($_.Exception.Message)"
    return
}

if (-not $cfg.env) { return }

foreach ($prop in $cfg.env.PSObject.Properties) {
    $key = $prop.Name
    $val = $prop.Value
    if ($val -match '^<TODO') {
        # Skip placeholders so we don't pollute env with "<TODO: ...>"
        continue
    }
    if (-not [Environment]::GetEnvironmentVariable($key, 'Process')) {
        [Environment]::SetEnvironmentVariable($key, $val, 'Process')
    }
}
