/* ============================================================================
 *  ENSW BUILD-NODE TOOL PREFLIGHT  —  ORST-5528 / ORST-5389
 * ----------------------------------------------------------------------------
 *  Runs ON the ENSW build node and prints a complete, copy-pasteable inventory
 *  of every tool the ENSW team requires (per BUILD_NODE_REQUIREMENTS.md on
 *  ORST-5389) with its PRESENCE, VERSION and PATH.
 *
 *  WHY THIS EXISTS
 *    ORST-5528 is stuck in a "it's promoted" / "no, IsCmdBld.exe is still
 *    missing" loop with no evidence from the node itself. This job provisions
 *    the node through the SAME path real ENSW builds use (buildnode(label)) and
 *    reports exactly what is — and isn't — installed, so the ticket can be
 *    resolved with facts. Output is also archived as a .md you can attach to
 *    ORST-5528.
 *
 *  TARGET NODES (set via the buildNodeLabel param):
 *    w2k22-ensw-orbit   (default — the promoted node under dispute)
 *    w2k16-ensw-orbit   (the old stable replica — run to diff the two)
 *
 *  SAFETY: pure read-only. Queries tool versions / registry / filesystem only.
 *          No writes, no builds, no installs. Every check is try/caught so one
 *          missing tool never aborts the rest of the inventory.
 *
 *  REQUIRED TOOLSET (from ORST-5389 thread + BUILD_NODE_REQUIREMENTS.md):
 *    Git ...................... §6  (missing per ORST-5528)
 *    InstallShield IsCmdBld ... §8  (missing per ORST-5528 — Abhijeet/Aditya)
 *    Visual Studio 2022 ....... full + Build Tools + C++ workload + MSVC + Win11 SDK
 *    Flutter SDK .............. 3.44.6  @ C:\Tools\flutter\flutter\bin
 *    Azul Zulu JDK 8 (x64) .... JAVA_HOME, Ant/JAR runtime
 *    Apache Ant ............... ANT_HOME
 *    BullseyeCoverage ......... 9.24.3 Windows  (the reason for the node migration)
 *    7-Zip, Python ............ Orbit tooling baseline
 *
 *  USAGE
 *    Do NOT push to trellix-utilities/orbit-validation (18 multibranch watchers
 *    auto-fire). Instead:
 *      - paste into a "Pipeline script" scratch job on the ENSW PROD Jenkins, OR
 *      - Replay an existing ENSW job with this script.
 *    These nodes live on jenkins.orbit.corp.entsec.com (PROD) — this job only
 *    provisions a node and reads from it; it triggers no downstream builds.
 *
 *  NOTE (CPS ordering): TOOLCHECK_PS is assigned ABOVE buildnode() on purpose.
 *    A scripted pipeline runs top-to-bottom; a binding referenced inside the
 *    buildnode{} closure must already be assigned when the closure runs, else
 *    "MissingPropertyException: No such property: TOOLCHECK_PS".
 * ==========================================================================*/

env.BUILDVERSION       = '0.0.0'   // REQUIRED — ComponentVersion in BuildRecord
env.EMAILONLYONFAILURE = 'true'    // suppress success/started emails
env.ORBIT_TEST_JOB     = 'true'    // mark test-mode
env.skipECM            = 'true'    // skip eCM milestone
env.DEBUGLEVEL         = '4'       // DEBUG logs

properties([
    parameters([
        string(defaultValue: 'w2k22-ensw-orbit',
               description: 'ENSW build node label to inventory (e.g. w2k22-ensw-orbit, w2k16-ensw-orbit)',
               name: 'buildNodeLabel'),
        string(defaultValue: '', description: 'GHE webhook payload (unused)', name: 'payload')
    ])
])

// ============================================================================
//  PowerShell inventory script — DEFINED BEFORE buildnode() (see CPS note above).
//  Emits a human-readable log AND writes ENSW_TOOL_REPORT.md to the workspace.
//  Exits 0 always (inventory, not a gate) — read the summary table / report.
// ============================================================================
TOOLCHECK_PS = '''
$ErrorActionPreference = 'Continue'
$ProgressPreference    = 'SilentlyContinue'

$results = New-Object System.Collections.Generic.List[object]
function Add-Result([string]$Name, [string]$Required, [bool]$Found, [string]$Version, [string]$Path, [string]$Note='') {
    $script:results.Add([pscustomobject]@{
        Tool     = $Name
        Required = $Required
        Status   = $(if ($Found) { 'OK' } else { 'MISSING' })
        Version  = $Version
        Path     = $Path
        Note     = $Note
    })
}

# Run an executable and capture its --version-style output (first non-empty line).
function Get-ToolVersion([string]$Exe, [string[]]$VerArgs) {
    try {
        $out = & $Exe @VerArgs 2>&1 | Out-String
        $line = ($out -split "`r?`n" | Where-Object { $_.Trim() -ne '' } | Select-Object -First 1)
        return $line.Trim()
    } catch { return '' }
}

function Resolve-Exe([string]$Name) {
    $c = Get-Command $Name -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($c) { return $c.Source } else { return '' }
}

Write-Host "=============================================================="
Write-Host " ENSW BUILD-NODE TOOL PREFLIGHT"
Write-Host " Node   : $env:NODE_NAME"
Write-Host " Host   : $(hostname)"
Write-Host " User   : $env:USERNAME"
Write-Host " OS     : $((Get-CimInstance Win32_OperatingSystem).Caption) $((Get-CimInstance Win32_OperatingSystem).Version)"
Write-Host " Time   : $(Get-Date -Format o)"
Write-Host " WS     : $env:WORKSPACE"
Write-Host "=============================================================="
Write-Host "Key env vars:"
foreach ($v in 'JAVA_HOME','ANT_HOME','ANT_194','BULLSEYE_HOME','COVFILE','ANDROID_HOME','ANDROID_SDK_ROOT','FLUTTER_HOME') {
    $val = [Environment]::GetEnvironmentVariable($v)
    Write-Host ("  {0,-18} = {1}" -f $v, $(if ($val) { $val } else { '<not set>' }))
}
Write-Host "--------------------------------------------------------------"

# -----------------------------------------------------------------------------
# 1. GIT  (ORST-5528 §6 — reported missing)
# -----------------------------------------------------------------------------
$gitExe = Resolve-Exe 'git'
if (-not $gitExe) {
    foreach ($p in 'C:\\Program Files\\Git\\cmd\\git.exe','C:\\Program Files\\Git\\bin\\git.exe','C:\\Tools\\git\\cmd\\git.exe') {
        if (Test-Path $p) { $gitExe = $p; break }
    }
}
if ($gitExe) { Add-Result 'Git' 'ORST-5389 §6' $true (Get-ToolVersion $gitExe @('--version')) $gitExe }
else         { Add-Result 'Git' 'ORST-5389 §6' $false '' '' 'not on PATH / not in default install dirs' }

# -----------------------------------------------------------------------------
# 2. INSTALLSHIELD — IsCmdBld.exe  (ORST-5528 §8 — reported missing)
#    Never on PATH by default, so glob the install dir + registry, not just `where`.
# -----------------------------------------------------------------------------
$isCmd = Resolve-Exe 'IsCmdBld.exe'
if (-not $isCmd) {
    $globs = @(
        'C:\\Program Files (x86)\\InstallShield\\*\\System\\IsCmdBld.exe',
        'C:\\Program Files\\InstallShield\\*\\System\\IsCmdBld.exe'
    )
    foreach ($g in $globs) {
        $hit = Get-ChildItem -Path $g -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($hit) { $isCmd = $hit.FullName; break }
    }
}
if ($isCmd) {
    $ver = ''
    try { $ver = (Get-Item $isCmd).VersionInfo.ProductVersion } catch {}
    Add-Result 'InstallShield (IsCmdBld.exe)' 'ORST-5389 §8' $true $ver $isCmd
} else {
    # Last resort: registry uninstall keys (tells us if ANY InstallShield is installed).
    $reg = Get-ItemProperty 'HKLM:\\SOFTWARE\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\*','HKLM:\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\*' -ErrorAction SilentlyContinue |
           Where-Object { $_.DisplayName -like '*InstallShield*' } | Select-Object -First 1
    if ($reg) { Add-Result 'InstallShield (IsCmdBld.exe)' 'ORST-5389 §8' $false '' '' "InstallShield present in registry ($($reg.DisplayName) $($reg.DisplayVersion)) but IsCmdBld.exe NOT found — check 'Automation Interface' / Standalone Build feature" }
    else      { Add-Result 'InstallShield (IsCmdBld.exe)' 'ORST-5389 §8' $false '' '' 'IsCmdBld.exe not found and no InstallShield in registry' }
}

# -----------------------------------------------------------------------------
# 3. VISUAL STUDIO 2022 (+ C++ workload / MSVC / Win11 SDK)
# -----------------------------------------------------------------------------
$vswhere = 'C:\\Program Files (x86)\\Microsoft Visual Studio\\Installer\\vswhere.exe'
if (Test-Path $vswhere) {
    $vsPath = (& $vswhere -latest -products * -property installationPath 2>&1 | Select-Object -First 1)
    $vsVer  = (& $vswhere -latest -products * -property catalog_productDisplayVersion 2>&1 | Select-Object -First 1)
    if ($vsPath) {
        Add-Result 'Visual Studio 2022' 'ORST-5389 (vs2022.vsconfig)' $true $vsVer $vsPath
        # C++ toolset (MSVC)
        $hasCpp = (& $vswhere -latest -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath 2>&1 | Select-Object -First 1)
        Add-Result 'VS C++ MSVC toolset' 'ORST-5389 (vs2022.vsconfig)' ([bool]$hasCpp) '' $(if ($hasCpp) { $hasCpp } else { '' }) 'Component.VC.Tools.x86.x64'
        # Any Windows 11 SDK component
        $hasSdk = (& $vswhere -latest -requires Microsoft.VisualStudio.Component.Windows11SDK.22621 -property installationPath 2>&1 | Select-Object -First 1)
        Add-Result 'Windows 11 SDK' 'ORST-5389 (vs2022.vsconfig)' ([bool]$hasSdk) '' $(if ($hasSdk) { $hasSdk } else { '' }) 'Windows11SDK.22621 (adjust build if a different SDK is pinned)'
        # MSBuild
        $msb = Get-ChildItem -Path (Join-Path $vsPath 'MSBuild\\Current\\Bin\\MSBuild.exe') -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($msb) { Add-Result 'MSBuild' 'ORST-5389 (VS2022)' $true (Get-ToolVersion $msb.FullName @('-version','-nologo')) $msb.FullName }
        else      { Add-Result 'MSBuild' 'ORST-5389 (VS2022)' $false '' '' }
    } else {
        Add-Result 'Visual Studio 2022' 'ORST-5389 (vs2022.vsconfig)' $false '' '' 'vswhere present but no VS install reported'
    }
} else {
    Add-Result 'Visual Studio 2022' 'ORST-5389 (vs2022.vsconfig)' $false '' '' 'vswhere.exe not found'
}

# -----------------------------------------------------------------------------
# 4. FLUTTER SDK  (ORST-5443, folded into this node — expected 3.44.6)
# -----------------------------------------------------------------------------
$flutter = Resolve-Exe 'flutter'
if (-not $flutter) {
    foreach ($p in 'C:\\Tools\\flutter\\flutter\\bin\\flutter.bat','C:\\Tools\\flutter\\bin\\flutter.bat') {
        if (Test-Path $p) { $flutter = $p; break }
    }
}
if ($flutter) { Add-Result 'Flutter SDK' 'ORST-5389 / ORST-5443 (3.44.6)' $true (Get-ToolVersion $flutter @('--version')) $flutter 'flutter doctor previously flagged Android SDK missing' }
else          { Add-Result 'Flutter SDK' 'ORST-5389 / ORST-5443 (3.44.6)' $false '' '' 'expected at C:\\Tools\\flutter\\flutter\\bin' }

# -----------------------------------------------------------------------------
# 5. JAVA — Azul Zulu JDK 8 (x64)  (JAVA_HOME, Ant/JAR runtime)
# -----------------------------------------------------------------------------
$javaExe = ''
if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\\java.exe'))) { $javaExe = Join-Path $env:JAVA_HOME 'bin\\java.exe' }
if (-not $javaExe) { $javaExe = Resolve-Exe 'java' }
if ($javaExe) {
    $jv = Get-ToolVersion $javaExe @('-version')
    $isZulu8 = ($jv -match 'Zulu' -or $jv -match 'Azul') -and ($jv -match '1\\.8|"8')
    Add-Result 'Java (Azul Zulu JDK 8 x64)' 'ORST-5389 (Zulu 8)' $true $jv $javaExe $(if ($isZulu8) { 'Zulu 8 confirmed' } else { 'present but NOT clearly Azul Zulu 8 — verify vendor/version' })
} else {
    Add-Result 'Java (Azul Zulu JDK 8 x64)' 'ORST-5389 (Zulu 8)' $false '' '' 'java not found and JAVA_HOME unset/invalid'
}

# -----------------------------------------------------------------------------
# 6. APACHE ANT  (ANT_HOME)
# -----------------------------------------------------------------------------
$antCmd = ''
foreach ($h in $env:ANT_HOME, $env:ANT_194) {
    if ($h -and (Test-Path (Join-Path $h 'bin\\ant.bat'))) { $antCmd = Join-Path $h 'bin\\ant.bat'; break }
}
if (-not $antCmd) { $antCmd = Resolve-Exe 'ant' }
if (-not $antCmd) {
    $hit = Get-ChildItem -Path 'C:\\Tools\\*ant*\\bin\\ant.bat','C:\\Tools\\ANT_*\\bin\\ant.bat' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($hit) { $antCmd = $hit.FullName }
}
if ($antCmd) { Add-Result 'Apache Ant' 'ORST-5389 (Ant/JAR)' $true (Get-ToolVersion $antCmd @('-version')) $antCmd }
else         { Add-Result 'Apache Ant' 'ORST-5389 (Ant/JAR)' $false '' '' 'ant not found; ANT_HOME/ANT_194 unset' }

# -----------------------------------------------------------------------------
# 7. BULLSEYE COVERAGE  (expected 9.24.3 — the reason for the node migration)
# -----------------------------------------------------------------------------
$cov = Resolve-Exe 'covselect'
if (-not $cov -and $env:BULLSEYE_HOME) {
    $p = Join-Path $env:BULLSEYE_HOME 'bin\\covselect.exe'
    if (Test-Path $p) { $cov = $p }
}
if (-not $cov) {
    $hit = Get-ChildItem -Path 'C:\\BullseyeCoverage*\\bin\\covselect.exe','C:\\Program Files*\\BullseyeCoverage*\\bin\\covselect.exe' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($hit) { $cov = $hit.FullName }
}
if ($cov) { Add-Result 'BullseyeCoverage' 'ORST-5389 (9.24.3)' $true (Get-ToolVersion $cov @('--version')) $cov }
else      { Add-Result 'BullseyeCoverage' 'ORST-5389 (9.24.3)' $false '' '' 'covselect not found; BULLSEYE_HOME unset' }

# -----------------------------------------------------------------------------
# 8. ORBIT TOOLING BASELINE — 7-Zip, Python  (used by pipeline-common)
# -----------------------------------------------------------------------------
$sevenZip = if (Test-Path 'C:\\Tools\\7-Zip\\7z.exe') { 'C:\\Tools\\7-Zip\\7z.exe' } else { Resolve-Exe '7z' }
if ($sevenZip) { Add-Result '7-Zip' 'Orbit ziputils' $true (Get-ToolVersion $sevenZip @() | Out-String).Trim().Split("`n")[0] $sevenZip }
else           { Add-Result '7-Zip' 'Orbit ziputils' $false '' '' 'expected C:\\Tools\\7-Zip\\7z.exe' }

$py = Resolve-Exe 'python'
if (-not $py) { $py = Resolve-Exe 'python3' }
if ($py) { Add-Result 'Python' 'Orbit pypeline' $true (Get-ToolVersion $py @('--version')) $py }
else     { Add-Result 'Python' 'Orbit pypeline' $false '' '' '' }

# -----------------------------------------------------------------------------
# SUMMARY
# -----------------------------------------------------------------------------
Write-Host ""
Write-Host "=============================== SUMMARY ==============================="
$results | Format-Table Tool, Status, Version, Required, Path -AutoSize | Out-String -Width 400 | Write-Host

$missing = $results | Where-Object { $_.Status -eq 'MISSING' }
Write-Host "----------------------------------------------------------------------"
if ($missing) {
    Write-Host ("[RESULT] MISSING on {0}: {1}" -f $env:NODE_NAME, (($missing | ForEach-Object { $_.Tool }) -join ', '))
} else {
    Write-Host ("[RESULT] All required tools present on {0}." -f $env:NODE_NAME)
}
Write-Host "======================================================================"

# -----------------------------------------------------------------------------
# Markdown report (archived as artifact for attaching to ORST-5528)
# -----------------------------------------------------------------------------
$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine("# ENSW Build-Node Tool Report")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("- **Node:** $env:NODE_NAME ($(hostname))")
[void]$sb.AppendLine("- **Label:** $env:REUSE_LABEL")
[void]$sb.AppendLine("- **OS:** $((Get-CimInstance Win32_OperatingSystem).Caption) $((Get-CimInstance Win32_OperatingSystem).Version)")
[void]$sb.AppendLine("- **Captured:** $(Get-Date -Format o)")
[void]$sb.AppendLine("- **Tickets:** ORST-5528, ORST-5389")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("| Tool | Status | Version | Required (ref) | Path | Note |")
[void]$sb.AppendLine("|---|---|---|---|---|---|")
foreach ($r in $results) {
    $mark = if ($r.Status -eq 'OK') { 'OK' } else { '**MISSING**' }
    [void]$sb.AppendLine("| $($r.Tool) | $mark | $($r.Version) | $($r.Required) | $($r.Path) | $($r.Note) |")
}
[void]$sb.AppendLine("")
if ($missing) { [void]$sb.AppendLine("**MISSING:** " + (($missing | ForEach-Object { $_.Tool }) -join ', ')) }
else          { [void]$sb.AppendLine("**All required tools present.**") }

$reportPath = Join-Path $env:WORKSPACE 'ENSW_TOOL_REPORT.md'
$sb.ToString() | Out-File -FilePath $reportPath -Encoding utf8
Write-Host "[INFO] Markdown report written to $reportPath"
'''

buildnode(params.buildNodeLabel) {

    // prebuild is mandatory per pipeline-common docs; nothing to prep here.
    prebuild() {
        log.info("ENSW tool preflight on node label '${params.buildNodeLabel}' — read-only inventory")
    }

    stage('ENSW tool inventory') {
        powershell(label: "inventory ${params.buildNodeLabel}", script: TOOLCHECK_PS)

        // Keep the report with the build so it can be attached to ORST-5528.
        archiveArtifacts artifacts: 'ENSW_TOOL_REPORT.md', allowEmptyArchive: true, fingerprint: true
    }
}
