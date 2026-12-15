#!Groovy
/* ============================================================================
 *  PDSBUIL-3705 — epoSign46 re-sign cleanup regression test
 *
 *  BUG UNDER TEST
 *    signing.epoSign46 removes the source PkgCatalog.xml on a FRESH sign
 *    (dir has PkgCatalog.xml, no pre-existing PkgCatalog.z), but LEAVES it
 *    behind on a RE-SIGN (dir already contains a PkgCatalog.z from a prior
 *    invocation and a fresh PkgCatalog.xml is dropped beside it). The stale
 *    .xml then ships inside ENS HostAV TP.zip on repackage builds.
 *
 *  WHAT THIS JOB DOES
 *    Drives epoSign46 exactly as HostAV does
 *    (repos/orbit-validation/ENS-QA/hostAV.groovy:649) TWICE against the same
 *    directory and asserts PkgCatalog.xml is gone BOTH times:
 *
 *      Gate A (fresh sign) : expected PASS on current pipeline-common
 *      Gate B (re-sign)    : expected FAIL on current pipeline-common  <-- the bug
 *                            expected PASS once the PDSBUIL-3705 fix ships
 *
 *  INPUTS
 *    By default a *synthetic* PkgCatalog.xml + .mcs are fabricated. eposignse
 *    may reject a fabricated catalog — if the FRESH sign fails with a
 *    "catalog does not exist" / ".z creation failed" error, re-run with
 *    SAMPLE_URL pointing at a real HostAV full_zip payload (a .zip that
 *    contains a real PkgCatalog.xml + *.mcs). See the ticket's linked job:
 *    ENSW/HostAV/BuildHostAV/bug/ENSW-132523-FixTP-Repackaging.
 *
 *  RUN TARGET
 *    QA Jenkins, a Windows build node (w2k16_latest) — same node class HostAV
 *    signs on (the pure-Windows epoSign46 path where the bug lives).
 *    Do NOT run on PROD without explicit approval.
 *    NEVER push this file into trellix-utilities/orbit-validation directly —
 *    15 QA + 3 PROD multibranch watchers auto-fire on every push. Use a fork.
 * ==========================================================================*/

// Mandatory Orbit globals — scripted, set at top level BEFORE buildnode.
env.BUILDVERSION          = '0.0.0.0'   // ComponentVersion in the Radar BuildRecord
env.DEBUGLEVEL            = '3'
env.ORBIT_TEST_JOB        = 'true'      // test-mode: no real Artifactory upload
env.EMAIL_ONLY_ON_FAILURE = 'true'
env.skipECM               = 'true'

properties([
    parameters([
        choice(
            name: 'buildNodeLabel',
            choices: "w2k16_latest\nw2k12_latest",
            description: 'Windows build node label — must have eposignse (same class HostAV uses).'
        ),
        string(
            name: 'SAMPLE_URL',
            defaultValue: '',
            description: 'OPTIONAL. URL to a .zip containing a REAL PkgCatalog.xml + *.mcs. ' +
                         'If set, these override the synthetic inputs. Use this when the ' +
                         'synthetic FRESH sign is rejected by eposignse.'
        )
    ])
])

// Placeholder catalog. eposignse is likely to reject this — it exists so the
// job is runnable end to end; supply SAMPLE_URL with a real catalog if the
// FRESH sign fails. Intentionally minimal.
String SYNTH_CATALOG = '''<?xml version="1.0" encoding="UTF-8"?>
<PackageCatalog>
  <Product ProductName="PDSBUIL3705Test" ProductVersion="0.0.0.0" DistributionType="LICENSED">
    <File Name="Setup.mcs" Type="Data"/>
  </Product>
</PackageCatalog>
'''

buildnode(params.buildNodeLabel) {

    // Populate global.path.WIN_EPO46_EPOSIGNSE_DIR / _EXE etc.
    global()

    String workDir = 'epoSign46_resign_test'

    // ---- helpers ----------------------------------------------------------

    // (Re)seed a FRESH PkgCatalog.xml + .mcs into workDir, PRESERVING any
    // existing PkgCatalog.z so the second call is a genuine re-sign.
    def seedInputs = {
        dir(workDir) {
            if (params.SAMPLE_URL?.trim()) {
                // copy fresh inputs from the staged sample; keep the .z in place
                bat 'if exist ..\\_sample\\PkgCatalog.xml copy /Y ..\\_sample\\PkgCatalog.xml .'
                bat 'copy /Y ..\\_sample\\*.mcs . 2>nul & exit /b 0'
            } else {
                writeFile file: 'PkgCatalog.xml', text: SYNTH_CATALOG
                writeFile file: 'Setup.mcs',      text: 'synthetic mcs payload for PDSBUIL-3705'
            }
        }
    }

    // Snapshot the two files the contract cares about, and dump the listing.
    def inspect = { String phase ->
        boolean z = false
        boolean xml = false
        dir(workDir) {
            z   = fileExists('PkgCatalog.z')
            xml = fileExists('PkgCatalog.xml')
            echo "[${phase}] PkgCatalog.z=${z}  PkgCatalog.xml=${xml}"
            bat 'echo --- dir listing --- & dir /b'
        }
        return [z: z, xml: xml]
    }

    // The exact call HostAV makes (hostAV.groovy:649).
    def doSign = {
        dir(workDir) {
            signing.epoSign46([
                signType     : 'autopackage',
                fileToEncrypt: '.mcs',
                xmlName      : 'PkgCatalog.xml',
                licenseType  : 'LICENSED'
            ])
        }
    }
    // -----------------------------------------------------------------------

    def resultFresh
    def resultResign

    stage('Prepare') {
        bat "if exist ${workDir} rmdir /s /q ${workDir}"
        bat "mkdir ${workDir}"
        if (params.SAMPLE_URL?.trim()) {
            echo "Staging real sample from ${params.SAMPLE_URL}"
            bat 'if exist _sample rmdir /s /q _sample'
            bat 'mkdir _sample'
            powershell """
                \$ErrorActionPreference = 'Stop'
                Invoke-WebRequest -UseBasicParsing -Uri '${params.SAMPLE_URL}' -OutFile '_sample\\sample.zip'
                Expand-Archive -Force -Path '_sample\\sample.zip' -DestinationPath '_sample'
            """
        }
        seedInputs()
        inspect('prepared')
    }

    stage('Gate A - fresh sign') {
        try {
            doSign()
            resultFresh = inspect('after-fresh-sign')
        } catch (Throwable e) {
            error("FRESH sign failed (${e.message}). If this is a 'catalog does not exist' / " +
                  "'.z creation failed' error, the synthetic inputs were rejected by eposignse — " +
                  "re-run with SAMPLE_URL pointing at a real HostAV full_zip payload.")
        }
    }

    stage('Gate B - re-sign') {
        // PkgCatalog.z from Gate A is still in workDir. Drop a fresh .xml (+ .mcs)
        // beside it — this is the exact re-sign scenario from PDSBUIL-3705.
        seedInputs()
        inspect('before-resign')
        resultResign = null
        doSign()
        resultResign = inspect('after-resign')
    }

    stage('Verdict') {
        boolean freshOk  = resultFresh?.z  && !resultFresh?.xml
        boolean resignOk = resultResign?.z && !resultResign?.xml

        echo '================ PDSBUIL-3705 epoSign46 re-sign test ================'
        echo "Gate A (fresh) : .z=${resultFresh?.z}  .xml=${resultFresh?.xml}  -> ${freshOk  ? 'PASS' : 'FAIL'}"
        echo "Gate B (resign): .z=${resultResign?.z} .xml=${resultResign?.xml} -> ${resignOk ? 'PASS' : 'FAIL'}"
        echo '===================================================================='

        if (!freshOk) {
            error("Gate A FAILED — fresh sign did not produce a clean result " +
                  "(.z=${resultFresh?.z}, .xml=${resultFresh?.xml}). Cannot assess the re-sign bug; " +
                  "fix the fresh-sign inputs (SAMPLE_URL) first.")
        }
        if (!resignOk) {
            error("Gate B FAILED — PkgCatalog.xml LEFT BEHIND after re-sign " +
                  "(.xml=${resultResign?.xml}). This REPRODUCES PDSBUIL-3705. " +
                  "Expected to pass once the fix is deployed to pipeline-common.")
        }
        echo 'Both gates PASS — PDSBUIL-3705 is fixed: source .xml is cleaned on fresh AND re-sign.'
    }
}
