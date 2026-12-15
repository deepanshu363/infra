#requires -Version 5.1
<#
.SYNOPSIS
    Install the radar-mcp package and print the settings.local.json snippet.

.DESCRIPTION
    Checks for Python >= 3.11 and uv, creates a uv-managed venv, installs
    radar-mcp + dev extras editable, validates the install by running
    `python -m radar_mcp --version`, and prints the JSON snippet to paste
    into .claude/settings.local.json.

    This script does NOT write your Radar credentials anywhere. It prints
    a template with placeholders; you paste it manually.

.EXAMPLE
    cd C:\Users\DeepanshuAggarwal\jarvis\.claude\mcp\radar-mcp
    .\scripts\install.ps1
#>

[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'

function Write-Step($msg)  { Write-Host "[install] $msg" -ForegroundColor Cyan }
function Write-Ok($msg)    { Write-Host "[install] OK: $msg" -ForegroundColor Green }
function Write-Warn2($msg) { Write-Host "[install] WARN: $msg" -ForegroundColor Yellow }
function Write-Err($msg)   { Write-Host "[install] ERROR: $msg" -ForegroundColor Red }

# ---------------------------------------------------------------------------
# Locate the MCP root (parent of this script).
# ---------------------------------------------------------------------------
$ScriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$McpRoot    = Split-Path -Parent $ScriptRoot
Write-Step "MCP root: $McpRoot"

if (-not (Test-Path (Join-Path $McpRoot 'pyproject.toml'))) {
    Write-Err "pyproject.toml not found at $McpRoot. Aborting."
    exit 1
}

# ---------------------------------------------------------------------------
# 1. Python >= 3.11
# ---------------------------------------------------------------------------
Write-Step "Checking Python >= 3.11..."
$pythonCmd = Get-Command python -ErrorAction SilentlyContinue
if (-not $pythonCmd) {
    Write-Err "python not on PATH. Install Python 3.11+ first (https://www.python.org/downloads/)."
    exit 1
}
$pyVer = & python --version 2>&1
if (-not ($pyVer -match 'Python (\d+)\.(\d+)\.(\d+)')) {
    Write-Err "Could not parse python version: $pyVer"
    exit 1
}
$major = [int]$Matches[1]; $minor = [int]$Matches[2]
if ($major -lt 3 -or ($major -eq 3 -and $minor -lt 11)) {
    Write-Err "Python $major.$minor found; need 3.11+. Upgrade Python."
    exit 1
}
Write-Ok "Python $major.$minor.$($Matches[3]) at $($pythonCmd.Source)"

# ---------------------------------------------------------------------------
# 2. uv (install if missing)
# ---------------------------------------------------------------------------
Write-Step "Checking uv..."
$uvCmd = Get-Command uv -ErrorAction SilentlyContinue
if (-not $uvCmd) {
    Write-Warn2 "uv not found; installing via the Astral installer..."
    try {
        Invoke-RestMethod -Uri https://astral.sh/uv/install.ps1 | Invoke-Expression
    } catch {
        Write-Err "uv install failed: $($_.Exception.Message)"
        Write-Err "Install manually: https://docs.astral.sh/uv/"
        exit 1
    }
    # Re-resolve uv after install (it lands in %USERPROFILE%\.local\bin).
    $env:Path = "$HOME\.local\bin;$env:Path"
    $uvCmd = Get-Command uv -ErrorAction SilentlyContinue
    if (-not $uvCmd) {
        Write-Err "uv installed but still not on PATH. Open a new shell and re-run."
        exit 1
    }
}
Write-Ok "uv at $($uvCmd.Source)"

# ---------------------------------------------------------------------------
# 3. Create venv + install editable with dev extras.
# ---------------------------------------------------------------------------
Push-Location $McpRoot
try {
    Write-Step "Creating uv venv..."
    & uv venv
    if ($LASTEXITCODE -ne 0) {
        Write-Err "uv venv failed (exit $LASTEXITCODE)"
        exit 1
    }
    Write-Ok "venv created"

    Write-Step "Installing radar-mcp[dev] editable..."
    & uv pip install -e ".[dev]"
    if ($LASTEXITCODE -ne 0) {
        Write-Err "uv pip install failed (exit $LASTEXITCODE)"
        exit 1
    }
    Write-Ok "package installed"

    # ---------------------------------------------------------------------------
    # 4. Validate the install.
    # ---------------------------------------------------------------------------
    Write-Step "Validating: python -m radar_mcp --version"
    $versionOutput = & uv run python -m radar_mcp --version 2>&1
    if ($LASTEXITCODE -ne 0) {
        Write-Err "validation failed (exit $LASTEXITCODE):"
        Write-Err $versionOutput
        exit 1
    }
    Write-Ok $versionOutput
} finally {
    Pop-Location
}

# ---------------------------------------------------------------------------
# 5. Print the settings.local.json snippet.
# ---------------------------------------------------------------------------
Write-Host ""
Write-Host "================================================================" -ForegroundColor Magenta
Write-Host "  NEXT STEP: register the MCP in .claude/settings.local.json    " -ForegroundColor Magenta
Write-Host "================================================================" -ForegroundColor Magenta
Write-Host ""
Write-Host "Add the following under your existing 'mcpServers' object."     -ForegroundColor White
Write-Host "Replace <RADAR_USER> and <RADAR_PASSWORD> with creds from vault."-ForegroundColor White
Write-Host "(Vault entry: orbit_radar_cred)"                                 -ForegroundColor White
Write-Host ""

$snippet = @'
"radar-qa": {
  "command": "uv",
  "args": [
    "--directory",
    "C:/Users/DeepanshuAggarwal/jarvis/.claude/mcp/radar-mcp",
    "run",
    "python",
    "-m",
    "radar_mcp"
  ],
  "env": {
    "RADAR_BASE_URL": "https://radar-qa.orbit.corp.entsec.com:8080/v1",
    "RADAR_USER": "<RADAR_USER>",
    "RADAR_PASSWORD": "<RADAR_PASSWORD>"
  }
},
"radar-prod": {
  "command": "uv",
  "args": [
    "--directory",
    "C:/Users/DeepanshuAggarwal/jarvis/.claude/mcp/radar-mcp",
    "run",
    "python",
    "-m",
    "radar_mcp"
  ],
  "env": {
    "RADAR_BASE_URL": "https://radar.orbit.corp.entsec.com:8080/v1",
    "RADAR_USER": "<RADAR_USER>",
    "RADAR_PASSWORD": "<RADAR_PASSWORD>"
  }
}
'@
Write-Host $snippet -ForegroundColor Gray
Write-Host ""
Write-Host "(Same template lives at settings.local.json.template)"          -ForegroundColor DarkGray
Write-Host ""

# ---------------------------------------------------------------------------
# 6. Next-steps.
# ---------------------------------------------------------------------------
Write-Host "================================================================" -ForegroundColor Magenta
Write-Host "  After pasting the snippet:                                    " -ForegroundColor Magenta
Write-Host "================================================================" -ForegroundColor Magenta
Write-Host ""
Write-Host "  1. Smoke-test creds + connectivity WITHOUT the MCP:"           -ForegroundColor White
Write-Host '     $env:RADAR_BASE_URL = "https://radar-qa.orbit.corp.entsec.com:8080/v1"' -ForegroundColor Gray
Write-Host '     $env:RADAR_USER     = "svc-pdsval-test"'                    -ForegroundColor Gray
Write-Host '     $env:RADAR_PASSWORD = "<from vault>"'                        -ForegroundColor Gray
Write-Host '     uv run python scripts\quickstart.py'                         -ForegroundColor Gray
Write-Host ""
Write-Host "  2. Restart Claude Code, then run /mcp - radar-qa and radar-prod should be green." -ForegroundColor White
Write-Host ""
Write-Host "  3. Run the unit tests:"                                         -ForegroundColor White
Write-Host '     uv run pytest tests\unit -x'                                 -ForegroundColor Gray
Write-Host ""

Write-Ok "Install complete."
exit 0
