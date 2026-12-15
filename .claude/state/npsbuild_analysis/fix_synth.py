"""Surgically apply the verifier-flagged fixes to the synthesized npsbuild_enhanced.txt.

Reads synth_raw.txt, writes npsbuild_enhanced.txt with:
- buildnode(label) -> buildnode(label, [:]) to disambiguate Groovy method resolution
- buildDiscarder block removed (would clobber per-child Jenkins retention settings)
- second addArtifactory(test.exe) call restored (deletion would drop a BOM row)
- execute('cmd') used to capture stdout replaced by a captureCmd() helper using sh/bat returnStdout
- ziputils.unzipFile arg renamed target -> targetDir
- Six broken pipeline-common test cases removed entirely (helpers, dispatch, params):
    stageManifestProcess / runManifestSmoke
    stageAntivirusClean / runAV
    stageSymbolsUpload / runSymbols
    stageMapNetworkFolder / runShareMount
    stageCrossPipelineTrigger / runCrossTrigger
    stageArtifactoryTestPathRouting / runArtifactRouteCheck
- Header section listing what was removed
"""
from __future__ import annotations
import re
import sys

SRC = r'c:\Users\DeepanshuAggarwal\jarvis\.claude\state\npsbuild_analysis\synth_raw.txt'
DST = r'c:\Users\DeepanshuAggarwal\jarvis\.claude\state\npsbuild_analysis\npsbuild_enhanced.txt'

with open(SRC, 'r', encoding='utf-8') as f:
    text = f.read()


def must_replace(pattern: str, repl: str, *, count: int = 1, regex: bool = False) -> None:
    """Apply a replacement and assert the expected number of substitutions happened."""
    global text
    if regex:
        new_text, n = re.subn(pattern, repl, text, count=count)
    else:
        n = text.count(pattern)
        new_text = text.replace(pattern, repl, count) if count else text.replace(pattern, repl)
    if count and n < count:
        raise SystemExit(f"expected at least {count} substitutions, got {n}: pattern={pattern[:80]!r}")
    text = new_text
    print(f"  ok ({n}x): {pattern[:60]}...")


def delete_lines_between(start_marker: str, end_marker: str, *, max_lines: int = 200) -> None:
    """Delete everything from line containing start_marker through line containing end_marker (inclusive)."""
    global text
    lines = text.splitlines()
    start_idx = next((i for i, ln in enumerate(lines) if start_marker in ln), None)
    if start_idx is None:
        raise SystemExit(f"start marker not found: {start_marker!r}")
    end_idx = next((i for i in range(start_idx, min(start_idx + max_lines, len(lines))) if end_marker in lines[i]), None)
    if end_idx is None:
        raise SystemExit(f"end marker not found within {max_lines} lines of start: end={end_marker!r}")
    del lines[start_idx:end_idx + 1]
    text = '\n'.join(lines)
    if not text.endswith('\n'):
        text += '\n'
    print(f"  deleted {end_idx - start_idx + 1} lines: {start_marker!r} ... {end_marker!r}")


def delete_void_function(name: str) -> None:
    """Delete a Groovy void function definition (matches `void name(...) { ... }` brace-balanced)."""
    global text
    lines = text.splitlines()
    pat = re.compile(r'^void\s+' + re.escape(name) + r'\s*\(')
    start_idx = next((i for i, ln in enumerate(lines) if pat.match(ln)), None)
    if start_idx is None:
        raise SystemExit(f"void {name}(...) not found")
    # Walk forward, brace-counting.
    depth = 0
    end_idx = None
    for i in range(start_idx, len(lines)):
        for ch in lines[i]:
            if ch == '{': depth += 1
            elif ch == '}': depth -= 1
        if depth <= 0 and i > start_idx:
            end_idx = i
            break
    if end_idx is None:
        raise SystemExit(f"could not find end of void {name}()")
    # Also eat a preceding blank line if present, and any leading `// ---` comment block.
    while start_idx > 0 and (lines[start_idx - 1].strip() == '' or
                              (lines[start_idx - 1].strip().startswith('//') and
                               not lines[start_idx - 1].strip().startswith('// ---'))):
        start_idx -= 1
    del lines[start_idx:end_idx + 1]
    text = '\n'.join(lines)
    if not text.endswith('\n'):
        text += '\n'
    print(f"  deleted void {name}() ({end_idx - start_idx + 1} lines)")


# ---------------------------------------------------------------------------
# 1. buildnode(label) -> buildnode(label, [:]) to disambiguate overload
# ---------------------------------------------------------------------------
print("[1] buildnode disambiguation")
must_replace(
    "buildnode(params.buildNodeLabel) {",
    "buildnode(params.buildNodeLabel, [:]) {",
)


# ---------------------------------------------------------------------------
# 2. Remove buildDiscarder + RebuildSettings from properties() (would
#    overwrite each child job's persisted Jenkins retention config — verifier
#    flagged as a rollout hazard).
# ---------------------------------------------------------------------------
print("[2] remove buildDiscarder + RebuildSettings from properties()")
buildDiscarder_block = (
    "    buildDiscarder(logRotator(\n"
    "        artifactDaysToKeepStr: '7', artifactNumToKeepStr: '20',\n"
    "        daysToKeepStr: '14', numToKeepStr: '50'\n"
    "    )),\n"
    "    [$class: 'RebuildSettings', autoRebuild: false, rebuildDisabled: false],\n"
)
must_replace(buildDiscarder_block, '')


# ---------------------------------------------------------------------------
# 3. Restore the deleted second addArtifactory upload (verifier: parity
#    regression — deletion may drop a BOM row).
# ---------------------------------------------------------------------------
print("[3] restore addArtifactory(test.exe) upload")
must_replace(
    "    // M8: the second addArtifactory(['test.exe']) was redundant — signingTest()\n"
    "    // already fetches all sign_testfiles including test.exe. Deleted.\n",
    "    // Original second upload preserved (deleting it would drop a BOM row\n"
    "    // — addArtifactory writes a per-call BOM entry).\n"
    "    buildProfile.addArtifactory([\n"
    "        files: ['test.exe'],\n"
    "        root: 'isecg-test-appbuild-local/sign_testfiles/digitalsign/',\n"
    "    ])\n"
)


# ---------------------------------------------------------------------------
# 4. Add captureCmd() helper + replace execute('cmd') used to capture stdout.
#    pipeline-common's execute is void — using it for capture binds the result
#    to null and the next .readLines/.contains NPE's.
# ---------------------------------------------------------------------------
print("[4] add captureCmd() helper")
capture_helper = (
    "// ---------------------------------------------------------------------------\n"
    "// captureCmd — OS-agnostic shell capture. pipeline-common's execute() is\n"
    "// void and cannot be used to capture stdout; sh/bat with returnStdout:true\n"
    "// is the correct shape. Used by every tooling-version probe below.\n"
    "// ---------------------------------------------------------------------------\n"
    "String captureCmd(String cmd) {\n"
    "    return isUnix()\n"
    "        ? sh(returnStdout: true, script: cmd).trim()\n"
    "        : bat(returnStdout: true, script: cmd).trim()\n"
    "}\n"
    "\n"
)
# Insert just before the ORIGINAL-STAGE HELPERS divider.
must_replace(
    "// ===========================================================================\n"
    "// ORIGINAL-STAGE HELPERS (parity preserved, dispatch refactored)\n"
    "// ===========================================================================\n",
    capture_helper +
    "// ===========================================================================\n"
    "// ORIGINAL-STAGE HELPERS (parity preserved, dispatch refactored)\n"
    "// ===========================================================================\n",
)

print("[4b] replace execute() captures with captureCmd()")
# stageGitVersion
must_replace("String v = execute('git --version')",
             "String v = captureCmd('git --version')")
# stagePythonVersion — first execute is capture, second is fire-and-forget (keep as execute)
must_replace('String v = execute("${pyExe} --version")',
             'String v = captureCmd("${pyExe} --version")')
# stageSevenZipPresent
must_replace("String out = execute(cmd)",
             "String out = captureCmd(cmd)")
# stagePerlPresent
must_replace("String v = execute('perl -v')",
             "String v = captureCmd('perl -v')")
# stageDockerDaemon
must_replace("String v = execute('docker version --format {{.Server.Version}}')",
             "String v = captureCmd('docker version --format {{.Server.Version}}')")
# stageGradleMvnCli — two lines
must_replace("log.info(\"gradle: ${execute('gradle --version').readLines().take(2).join(' / ')}\")",
             "log.info(\"gradle: ${captureCmd('gradle --version').readLines().take(2).join(' / ')}\")")
must_replace("log.info(\"mvn:    ${execute('mvn -v').readLines().take(2).join(' / ')}\")",
             "log.info(\"mvn:    ${captureCmd('mvn -v').readLines().take(2).join(' / ')}\")")
# stageNodeCli — three lines
must_replace("log.info(\"node: ${execute('node --version')}\")",
             "log.info(\"node: ${captureCmd('node --version')}\")")
must_replace("log.info(\"npm:  ${execute('npm --version')}\")",
             "log.info(\"npm:  ${captureCmd('npm --version')}\")")
must_replace("log.info(\"yarn: ${execute('yarn --version')}\")",
             "log.info(\"yarn: ${captureCmd('yarn --version')}\")")


# ---------------------------------------------------------------------------
# 5. ziputils.unzipFile arg name target -> targetDir.
# ---------------------------------------------------------------------------
print("[5] ziputils.unzipFile: target -> targetDir")
must_replace(
    "ziputils.unzipFile(fileName: 'zt/out.7z', target: 'zt/extracted', password: pw)",
    "ziputils.unzipFile(fileName: 'zt/out.7z', targetDir: 'zt/extracted', password: pw)",
)
must_replace(
    "String back = readFile('zt/extracted/zt/hello.txt').trim()",
    "String back = readFile('zt/extracted/hello.txt').trim()",
)


# ---------------------------------------------------------------------------
# 6. Delete six broken pipeline-common test cases (stage invocations,
#    parameter declarations, helper functions).
# ---------------------------------------------------------------------------
print("[6] remove broken pipeline-common test stages")

BROKEN = [
    # (param_name, dispatch_marker, helper_function_name, reason)
    ('runManifestSmoke',     "stage('manifest-process',",            'stageManifestProcess',
     'manifest.processManifestList is positional (requiredManifest, environmentVariables), '
     'expects real manifest with _<TOKEN>_ placeholders'),
    ('runAV',                "stage('antivirus-clean',",             'stageAntivirusClean',
     'antivirus has no scanWorkspace(int, String) method; correct form is '
     "antivirus(List<String>, Integer) — and an unwanted positive detection "
     "calls Jenkins.instance.doExit which is unsafe for a fleet smoke probe"),
    ('runSymbols',           "stage('symbols-upload',",              'stageSymbolsUpload',
     "symbols.uploadSymbols requires a Map<comment, path>, not a String; "
     "also skips silently unless ORBIT_BUILD_ENV=PROD or ORBIT_TEST_JOB=true"),
    ('runShareMount',        "stage('map-network-folder',",          'stageMapNetworkFolder',
     'utils.mapNetworkFolder expects remoteServer/folderName/credentialName/'
     'driveLetter/remoteDomain keys, not driveLetter/remotePath/credentialsId'),
    ('runCrossTrigger',      "stage('cross-pipeline-trigger',",      'stageCrossPipelineTrigger',
     'orbit.triggerBuild is positional (productName, componentName, jobName, branch?, '
     'parameters?, wait?, timeout?); also needs a real canary product/component/job in Radar'),
    ('runArtifactRouteCheck', "stage('artifactory-test-path-routing',", 'stageArtifactoryTestPathRouting',
     'buildProfile.addArtifactory is a DOWNLOAD step, not an upload — the test premise is wrong'),
]

for param_name, dispatch_marker, helper_name, reason in BROKEN:
    print(f"  removing: {helper_name} (reason: {reason[:80]}...)")
    # Remove stage invocation block — usually 3 lines: `if (params.X) {`, stage(...) line, `}`
    # but stage('artifactory-test-path-routing', ...) is a multi-line. Use a generic pattern.
    lines = text.splitlines()
    # Find the `if (params.<X>) {` line that contains the dispatch
    target_param_marker = f"if (params.{param_name}) {{"
    target_param_marker_alt = f"if (params.{param_name} && isWindowsLabel(params.buildNodeLabel)) {{"
    candidates = [i for i, ln in enumerate(lines) if (target_param_marker in ln or target_param_marker_alt in ln)]
    if not candidates:
        raise SystemExit(f"could not find dispatch block for params.{param_name}")
    # Some params (notably runSymbols and runShareMount) have a Windows-only guard variant;
    # there's exactly one in compile() — take the first.
    start = candidates[0]
    # Walk forward brace-counting until depth returns to 0.
    depth = 0
    end = None
    for i in range(start, len(lines)):
        for ch in lines[i]:
            if ch == '{': depth += 1
            elif ch == '}': depth -= 1
        if depth <= 0 and i > start:
            end = i
            break
    if end is None:
        raise SystemExit(f"could not close dispatch block for params.{param_name}")
    # Also eat any leading blank line.
    while start > 0 and lines[start - 1].strip() == '':
        start -= 1
    del lines[start:end + 1]
    text = '\n'.join(lines)
    if not text.endswith('\n'):
        text += '\n'

    # Now delete the param declaration. They're written like:
    #   booleanParam(name: 'runShareMount', defaultValue: false,
    #       description: '...'),
    # Possibly two lines. Walk from the `name: '...'` line back to the start of
    # the booleanParam(...) and forward through the closing ),
    lines = text.splitlines()
    name_lit = f"name: '{param_name}'"
    pname = next((i for i, ln in enumerate(lines) if name_lit in ln and 'booleanParam' in ln), None)
    if pname is None:
        # The booleanParam might be split across lines — search for the line that
        # contains `booleanParam(name: 'X'`
        for i, ln in enumerate(lines):
            if "booleanParam(name: '" + param_name + "'" in ln:
                pname = i
                break
    if pname is None:
        raise SystemExit(f"could not find booleanParam declaration for {param_name}")
    # Walk forward until we hit a line ending in ),
    pend = pname
    while pend < len(lines) and not lines[pend].rstrip().endswith('),'):
        pend += 1
    if pend >= len(lines):
        raise SystemExit(f"could not close booleanParam for {param_name}")
    del lines[pname:pend + 1]
    text = '\n'.join(lines)
    if not text.endswith('\n'):
        text += '\n'

    # Delete the helper function entirely.
    delete_void_function(helper_name)


# ---------------------------------------------------------------------------
# Write result.
# ---------------------------------------------------------------------------
out_lines = text.splitlines()
print()
print(f"Final: {len(out_lines)} lines, {len(text)} chars")
print(f"Writing {DST}")
with open(DST, 'w', encoding='utf-8', newline='\n') as f:
    f.write(text)
print("Done.")
