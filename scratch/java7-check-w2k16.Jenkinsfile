/* ============================================================================
 *  JAVA 7 PRESENCE PROBE  —  w2k16-latest-orbit
 * ----------------------------------------------------------------------------
 *  Provisions w2k16-latest-orbit through the SAME path real builds use
 *  (buildnode(label)) and reports whether a Java 7 (1.7 / "7") runtime or JDK
 *  is available on the node — with its EXACT version, vendor and PATH.
 *
 *  WHY THIS EXISTS
 *    We already know Java 11 lives at C:\Tools\Java\11 on this node
 *    (ORST-5359). This probe answers the separate question: is Java *7* also
 *    installed and reachable? It checks JAVA_HOME, PATH, the C:\Tools\Java
 *    layout, the standard Oracle/Azul install dirs, and the JavaSoft registry
 *    keys, so the answer is backed by evidence from the node itself.
 *
 *  SAFETY: pure read-only. Queries env vars, filesystem, registry and runs
 *          `java -version` only. No writes, no installs, no downstream builds.
 *          Every check is try/caught and the job always exits 0 (it is an
 *          inventory, not a gate) — read the SUMMARY line / archived report.
 *
 *  TARGET NODE (via buildNodeLabel param): w2k16-latest-orbit (PROD-provisionable).
 *
 *  USAGE
 *    Do NOT push to trellix-utilities/orbit-validation (18 multibranch watchers
 *    auto-fire on push). Instead either:
 *      - paste into a "Pipeline script" scratch job on jenkins.orbit.corp.entsec.com, OR
 *      - Replay an existing job on that instance with this script.
 *    This only provisions a node and reads from it; it triggers no builds.
 *
 *  CPS note: JAVA7_PS is assigned ABOVE buildnode() on purpose — a scripted
 *    pipeline runs top-to-bottom, so a binding referenced inside the closure
 *    must already be assigned, else MissingPropertyException.
 * ==========================================================================*/

env.BUILDVERSION       = '0.0.0'   // REQUIRED — ComponentVersion in BuildRecord
env.EMAILONLYONFAILURE = 'true'    // suppress success/started emails
env.ORBIT_TEST_JOB     = 'true'    // mark test-mode
env.skipECM            = 'true'    // skip eCM milestone
env.DEBUGLEVEL         = '4'       // DEBUG logs

properties([
    parameters([
        string(defaultValue: 'w2k16-latest-orbit',
               description: 'Build node label to probe for Java 7',
               name: 'buildNodeLabel'),
        string(defaultValue: '', description: 'GHE webhook payload (unused)', name: 'payload')
    ])
])

// ============================================================================
//  PowerShell Java-7 probe — DEFINED BEFORE buildnode() (see CPS note above).
//  Emits a human-readable log AND writes JAVA7_REPORT.md to the workspace.
//  Always exits 0 — read the [RESULT] line and the archived report.
// ============================================================================
JAVA7_PS = '''
$ErrorActionPreference = 'Continue'
$ProgressPreference    = 'SilentlyContinue'

$found = New-Object System.Collections.Generic.List[object]
function Add-Java([string]$Source, [string]$HomeOrExe, [string]$Version, [bool]$Is7, [string]$Note='') {
    $script:found.Add([pscustomobject]@{
        Source  = $Source
        Location= $HomeOrExe
        Version = $Version
        IsJava7 = $Is7
        Note    = $Note
    })
}

# Run <java.exe> -version and return the full (multi-line) banner. java prints to stderr.
function Get-JavaBanner([string]$JavaExe) {
    try { return (& $JavaExe -version 2>&1 | Out-String).Trim() } catch { return '' }
}
# True if a -version banner / path denotes Java 7 (1.7.x or feature-version 7).
function Test-Is7([string]$Text) {
    if (-not $Text) { return $false }
    return ($Text -match '1\\.7\\.' -or $Text -match '(?i)version "7' -or $Text -match '(?i)\\bjdk-?1?7\\b' -or $Text -match '(?i)jre7')
}

Write-Host "=============================================================="
Write-Host " JAVA 7 PRESENCE PROBE"
Write-Host " Node : $env:NODE_NAME"
Write-Host " Host : $(hostname)"
Write-Host " User : $env:USERNAME"
Write-Host " OS   : $((Get-CimInstance Win32_OperatingSystem).Caption) $((Get-CimInstance Win32_OperatingSystem).Version)"
Write-Host " Time : $(Get-Date -Format o)"
Write-Host "=============================================================="
Write-Host "JAVA_HOME = $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { '<not set>' })"
Write-Host "--------------------------------------------------------------"

# -----------------------------------------------------------------------------
# 1. JAVA_HOME
# -----------------------------------------------------------------------------
if ($env:JAVA_HOME) {
    $jh = Join-Path $env:JAVA_HOME 'bin\\java.exe'
    if (Test-Path $jh) {
        $b = Get-JavaBanner $jh
        Add-Java 'JAVA_HOME' $jh ($b -split "`r?`n" | Select-Object -First 1) (Test-Is7 "$b $jh")
    } else {
        Add-Java 'JAVA_HOME' $env:JAVA_HOME '' $false 'JAVA_HOME set but bin\\java.exe missing'
    }
}

# -----------------------------------------------------------------------------
# 2. java on PATH
# -----------------------------------------------------------------------------
$onPath = Get-Command java -ErrorAction SilentlyContinue | Select-Object -First 1
if ($onPath) {
    $b = Get-JavaBanner $onPath.Source
    Add-Java 'PATH' $onPath.Source ($b -split "`r?`n" | Select-Object -First 1) (Test-Is7 "$b $($onPath.Source)")
} else {
    Write-Host '[INFO] no `java` on PATH'
}

# -----------------------------------------------------------------------------
# 3. C:\\Tools\\Java layout (Java 11 is known to live at C:\\Tools\\Java\\11 here)
# -----------------------------------------------------------------------------
$toolDirs = Get-ChildItem -Path 'C:\\Tools\\Java' -Directory -ErrorAction SilentlyContinue
foreach ($d in $toolDirs) {
    $exe = Join-Path $d.FullName 'bin\\java.exe'
    if (Test-Path $exe) {
        $b = Get-JavaBanner $exe
        Add-Java "C:\\Tools\\Java\\$($d.Name)" $exe ($b -split "`r?`n" | Select-Object -First 1) (Test-Is7 "$b $($d.FullName)")
    }
}

# -----------------------------------------------------------------------------
# 4. Standard Oracle / Azul install dirs (glob for 1.7 / jre7 / jdk7 / zulu7)
# -----------------------------------------------------------------------------
$globs = @(
    'C:\\Program Files\\Java\\jdk1.7*\\bin\\java.exe',
    'C:\\Program Files\\Java\\jre7*\\bin\\java.exe',
    'C:\\Program Files (x86)\\Java\\jdk1.7*\\bin\\java.exe',
    'C:\\Program Files (x86)\\Java\\jre7*\\bin\\java.exe',
    'C:\\Program Files\\Zulu\\zulu-7*\\bin\\java.exe',
    'C:\\Program Files\\*\\jdk-7*\\bin\\java.exe'
)
foreach ($g in $globs) {
    foreach ($hit in (Get-ChildItem -Path $g -ErrorAction SilentlyContinue)) {
        $b = Get-JavaBanner $hit.FullName
        Add-Java 'install-dir glob' $hit.FullName ($b -split "`r?`n" | Select-Object -First 1) (Test-Is7 "$b $($hit.FullName)")
    }
}

# -----------------------------------------------------------------------------
# 5. JavaSoft registry (JDK + JRE, 32- and 64-bit views)
# -----------------------------------------------------------------------------
$regRoots = @(
    'HKLM:\\SOFTWARE\\JavaSoft\\Java Development Kit',
    'HKLM:\\SOFTWARE\\JavaSoft\\JDK',
    'HKLM:\\SOFTWARE\\JavaSoft\\Java Runtime Environment',
    'HKLM:\\SOFTWARE\\WOW6432Node\\JavaSoft\\Java Development Kit',
    'HKLM:\\SOFTWARE\\WOW6432Node\\JavaSoft\\Java Runtime Environment'
)
foreach ($root in $regRoots) {
    foreach ($k in (Get-ChildItem -Path $root -ErrorAction SilentlyContinue)) {
        if ($k.PSChildName -like '1.7*' -or $k.PSChildName -like '7*') {
            $jhome = (Get-ItemProperty $k.PSPath -ErrorAction SilentlyContinue).JavaHome
            Add-Java "registry: $root" $jhome $k.PSChildName $true 'registered Java 7 key'
        }
    }
}

# -----------------------------------------------------------------------------
# SUMMARY
# -----------------------------------------------------------------------------
Write-Host ""
Write-Host "=============================== JAVA RUNTIMES FOUND ==================="
if ($found.Count -gt 0) {
    $found | Format-Table Source, IsJava7, Version, Location, Note -AutoSize | Out-String -Width 400 | Write-Host
} else {
    Write-Host "  (no java.exe found in any checked location)"
}

$java7 = $found | Where-Object { $_.IsJava7 }
Write-Host "----------------------------------------------------------------------"
if ($java7) {
    Write-Host ("[RESULT] JAVA 7 IS AVAILABLE on {0}: {1}" -f $env:NODE_NAME, (($java7 | ForEach-Object { $_.Location }) -join '; '))
} else {
    Write-Host ("[RESULT] JAVA 7 is NOT available on {0} (checked JAVA_HOME, PATH, C:\\Tools\\Java, standard install dirs, JavaSoft registry)." -f $env:NODE_NAME)
}
Write-Host "======================================================================"

# -----------------------------------------------------------------------------
# Markdown report (archived as artifact)
# -----------------------------------------------------------------------------
$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine("# Java 7 Presence Report")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("- **Node:** $env:NODE_NAME ($(hostname))")
[void]$sb.AppendLine("- **Label:** $env:REUSE_LABEL")
[void]$sb.AppendLine("- **OS:** $((Get-CimInstance Win32_OperatingSystem).Caption) $((Get-CimInstance Win32_OperatingSystem).Version)")
[void]$sb.AppendLine("- **Captured:** $(Get-Date -Format o)")
[void]$sb.AppendLine("- **JAVA_HOME:** $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { '<not set>' })")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("| Source | Java 7? | Version | Location | Note |")
[void]$sb.AppendLine("|---|---|---|---|---|")
foreach ($r in $found) {
    $mark = if ($r.IsJava7) { '**YES**' } else { 'no' }
    [void]$sb.AppendLine("| $($r.Source) | $mark | $($r.Version) | $($r.Location) | $($r.Note) |")
}
[void]$sb.AppendLine("")
if ($java7) { [void]$sb.AppendLine("**RESULT: Java 7 IS available.**") }
else        { [void]$sb.AppendLine("**RESULT: Java 7 is NOT available.**") }

$reportPath = Join-Path $env:WORKSPACE 'JAVA7_REPORT.md'
$sb.ToString() | Out-File -FilePath $reportPath -Encoding utf8
Write-Host "[INFO] Markdown report written to $reportPath"
'''

buildnode(params.buildNodeLabel) {

    // prebuild is mandatory per pipeline-common docs; nothing to prep here.
    prebuild() {
        log.info("Java 7 probe on node label '${params.buildNodeLabel}' — read-only inventory")
    }

    stage('Java 7 check') {
        powershell(label: "java7 probe ${params.buildNodeLabel}", script: JAVA7_PS)

        archiveArtifacts artifacts: 'JAVA7_REPORT.md', allowEmptyArchive: true, fingerprint: true
    }
}
