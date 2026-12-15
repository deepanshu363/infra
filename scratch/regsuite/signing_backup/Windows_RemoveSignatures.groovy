/*
 * Signing/Windows_RemoveSignatures - signing(removeExistingSignatures: true) re-signs an already-signed file;
 * without it, signing an already-signed file is rejected.
 *
 * Checks: catalog/Signing.yaml (SIGN-068..SIGN-070).
 * Ported from: orbit-validation@master:All signings/removeTestSignatures
 * Port notes:
 *   - Renamed from RemoveTestSignature: "Test" is a banned job-name segment.
 *   - The old job ran all three calls on the SAME file, so an unexpected success in call 1 or 2 changed
 *     the input of the next call. Each check now signs its own copy of the pre-signed fixture.
 *   - Expected failures catch only signing errors; a user abort / timeout is re-thrown, not counted
 *     as "failed as expected".
 *   - The fixture still comes from orbit-validation@master "All signings/signed-test-file.exe" via
 *     buildProfile.addGIT (now into ./orbit-validation, in prebuild()), like the old job.
 *   - The COPIES_PER_FILE parameter was never used and is dropped.
 *   - configuration 'CURRENT' -> 'current' (documented spelling); println / archive -> archiveArtifacts.
 *   - Uncertain: if pipeline-common marks the build FAILURE before throwing on a rejected signing
 *     request, SIGN-068/069 would still pass but the build result would be red. The old job had the
 *     same exposure and was green, so this is not expected.
 */

// ---- Standard OrbitRegression header (keep identical in every job) ------------------------
properties([
    buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '10')),
    parameters([
        string(name: 'buildNodeLabel', defaultValue: 'rhel81_latest',
               description: 'Orbit build node label this job runs on (signing is service-side, so Linux is fine).'),
        string(name: 'releaseVersion', defaultValue: '0.0.1',
               description: 'Orbit release under test (e.g. 4.25.0). Becomes BUILDVERSION / Radar ComponentVersion.'),
        choice(name: 'debugLevel', choices: ['4', '3', '2', '1', '5'],
               description: 'pipeline-common log level (4 = debug).'),
        booleanParam(name: 'keepFailedNode', defaultValue: false,
                     description: 'Keep the build node alive if the build fails (for debugging).'),
        booleanParam(name: 'postToRadar', defaultValue: true,
                     description: "Post this build's check results to its Radar Test tab."),
    ])
])

env.BUILDVERSION       = params.releaseVersion ?: '0.0.1'   // must be set before buildnode()
env.DEBUGLEVEL         = params.debugLevel ?: '4'
env.KeepFailedNode     = params.keepFailedNode ? 'true' : 'false'
env.ORBIT_TEST_JOB     = 'true'
env.skipECM            = 'true'
env.EMAILONLYONFAILURE = 'true'

def loadRegressionLib() {
    dir('.orbit-regression') { checkout scm }
    return load('.orbit-regression/lib/OrbitRegression.groovy')
}
// --------------------------------------------------------------------------------------------

// ---- Signing helpers (identical in every Signing job) --------------------------------------
/** Copies each source to <name>_<tag>[_<n>].<ext> so every signing call gets fresh, unsigned input. */
List<String> freshCopies(List<String> sources, String tag, int count = 1) {
    List<String> out = []
    for (String src in sources) {
        int dot = src.lastIndexOf('.')
        String base = dot > 0 ? src.substring(0, dot) : src
        String ext = dot > 0 ? src.substring(dot) : ''
        for (int i = 1; i <= count; i++) {
            String dst = base + '_' + tag + (count > 1 ? "_${i}" : '') + ext
            sh "cp -f '${src}' '${dst}'"
            out << dst
        }
    }
    return out
}

String sha256Of(String path) {
    return sh(script: "sha256sum '${path}' | cut -d' ' -f1", returnStdout: true).trim()
}

/** Runs sign(files); every file must still exist and differ from its unsigned input. Archives them. */
void requireSignedInPlace(def reg, List<String> files, Closure sign) {
    Map<String, String> before = [:]
    for (String f in files) { before[f] = sha256Of(f) }
    sign(files)
    for (String f in files) {
        reg.require(fileExists(f), "${f} is missing after signing")
        reg.require(sha256Of(f) != before[f], "${f} is unchanged after signing: no signature was applied")
    }
    archiveArtifacts(artifacts: files.join(','), fingerprint: false)
}
// --------------------------------------------------------------------------------------------

/** Runs body; returns the error message if it failed, null if it succeeded. Aborts are re-thrown. */
String failureOf(Closure body) {
    try {
        body()
    } catch (org.jenkinsci.plugins.workflow.steps.FlowInterruptedException e) {
        throw e
    } catch (Throwable e) {
        return e.message ?: e.toString()
    }
    return null
}

def buildProfile = new org.mcafee.orbitbuild()

final String FIXTURE = 'orbit-validation/All signings/signed-test-file.exe'   // already Authenticode-signed

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Windows_RemoveSignatures',
        purpose: 'signing(removeExistingSignatures: true) re-signs an already-signed file; without it, signing an already-signed file fails.',
        checks: [
            ['SIGN-068', 'signing an already-signed file fails by default'],
            ['SIGN-069', 'signing an already-signed file fails with removeExistingSignatures false'],
            ['SIGN-070', 'removeExistingSignatures true re-signs an already-signed file'],
        ],
    )

    prebuild() {
        buildProfile.addGIT([
            instance: 'trellix',
            project : '/trellix-utilities/orbit-validation',
            branch  : 'master',
            target  : 'orbit-validation',
        ])
        if (!fileExists(FIXTURE)) {
            error("Fixture ${FIXTURE} not found in the orbit-validation checkout.")
        }
        sh "cp -f '${FIXTURE}' signed-test-file.exe"
        archiveArtifacts(artifacts: 'signed-test-file.exe', fingerprint: false)
    }

    reg.check('SIGN-068', 'signing an already-signed file fails by default') {
        List<String> f = freshCopies(['signed-test-file.exe'], 'default')
        String err = failureOf { signing(type: 'sha2', configuration: 'current', files: f) }
        reg.require(err != null, 'signing() succeeded on an already-signed file; it should have been rejected')
        echo "Rejected as expected: ${err}"
    }

    reg.check('SIGN-069', 'signing an already-signed file fails with removeExistingSignatures false') {
        List<String> f = freshCopies(['signed-test-file.exe'], 'keep')
        String err = failureOf {
            signing(type: 'sha2', configuration: 'current', removeExistingSignatures: false, files: f)
        }
        reg.require(err != null, 'signing(removeExistingSignatures: false) succeeded on an already-signed file; it should have been rejected')
        echo "Rejected as expected: ${err}"
    }

    reg.check('SIGN-070', 'removeExistingSignatures true re-signs an already-signed file') {
        requireSignedInPlace(reg, freshCopies(['signed-test-file.exe'], 'resigned')) { f ->
            signing(type: 'sha2', configuration: 'current', removeExistingSignatures: true, files: f)
        }
    }

    reg.finish()
}
