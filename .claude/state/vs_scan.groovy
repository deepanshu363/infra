/* Minimal read-only probe: find EVERY Visual Studio / Build Tools install on
 * w2k22-csi-orbit by searching the whole C: drive (not just Program Files).
 * vswhere first (authoritative), then a full-drive `where /R C:\` for the key
 * VS executables. Installs/changes nothing. (ORST-5316 / ORST-5401) */

env.BUILDVERSION       = '1.0.0'
env.ORBIT_TEST_JOB     = 'true'
env.skipECM            = 'true'
env.EMAILONLYONFAILURE = 'true'
env.DEBUGLEVEL         = '4'

buildnode('w2k22-csi-orbit') {
    stage('VS scan (full C:)') {
        bat(script: '''@echo off
echo ===== vswhere: all VS/BuildTools installs (version ^| name ^| path) =====
if exist "C:\\Program Files (x86)\\Microsoft Visual Studio\\Installer\\vswhere.exe" (
  "C:\\Program Files (x86)\\Microsoft Visual Studio\\Installer\\vswhere.exe" -all -prerelease -products * -format value -property catalog_productDisplayVersion
  echo --- displayName ---
  "C:\\Program Files (x86)\\Microsoft Visual Studio\\Installer\\vswhere.exe" -all -prerelease -products * -format value -property displayName
  echo --- installationPath ---
  "C:\\Program Files (x86)\\Microsoft Visual Studio\\Installer\\vswhere.exe" -all -prerelease -products * -format value -property installationPath
) else (
  echo vswhere.exe NOT present
)
echo.
echo ===== full C: search: devenv.exe (VS IDE) =====
where /R C:\\ devenv.exe 2>nul || echo devenv.exe NOT FOUND anywhere on C:
echo.
echo ===== full C: search: VsDevCmd.bat (VS dev shell) =====
where /R C:\\ VsDevCmd.bat 2>nul || echo VsDevCmd.bat NOT FOUND anywhere on C:
echo.
echo ===== full C: search: MSBuild.exe (incl. Build Tools) =====
where /R C:\\ MSBuild.exe 2>nul || echo MSBuild.exe NOT FOUND anywhere on C:
echo.
echo ===== full C: search: cl.exe (MSVC compiler) =====
where /R C:\\ cl.exe 2>nul || echo cl.exe NOT FOUND anywhere on C:
echo.
echo ===== any top-level *Visual Studio* folders on C: =====
dir /b /s /ad "C:\\*Visual Studio*" 2>nul || echo no Visual Studio folders found
''', returnStatus: true)
    }
}
