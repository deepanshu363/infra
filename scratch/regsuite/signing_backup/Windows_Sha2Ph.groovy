/*
 * Signing/Windows_Sha2Ph - signing(type: 'sha2_ph') signs Windows files with page hashes using every sha2 configuration.
 *
 * Checks: catalog/Signing.yaml (SIGN-019..SIGN-023).
 * Ported from: orbit-validation@master:All signings/sha2_ph.txt
 * Port notes:
 *   - The old job signed the SAME copies with signing() and then again with the deprecated
 *     signing.digitalSignSHA256(pageHash: true) shim. Every signing call signs its own fresh copies;
 *     each check asserts the files changed and archives them.
 *   - The shim was deliberately tested, so it stays as its own check (SIGN-023), incl. TEST.
 *   - The old job fetched 9 test files but only signed test.cab and test.cat; only those are fetched.
 *   - println debug lines dropped; deprecated archive -> archiveArtifacts; empty
 *     prepackage()/delivery() stages dropped.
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

def buildProfile = new org.mcafee.orbitbuild()

final String TEST_FILES_ROOT = 'isecg-test-appbuild-local/sign_testfiles/digitalsign/'
final List<String> TEST_FILES = ['test.cab', 'test.cat']

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Windows_Sha2Ph',
        purpose: "signing(type: 'sha2_ph') signs Windows files with page hashes using every sha2 configuration.",
        checks: [
            ['SIGN-019', 'files are signed with page hashes using the current certificate'],
            ['SIGN-020', 'files are signed with page hashes using the previous certificate'],
            ['SIGN-021', 'files are signed with page hashes using the next certificate'],
            ['SIGN-022', 'files are signed with page hashes using the test certificate'],
            ['SIGN-023', 'deprecated digitalSignSHA256 pageHash shim signs with current, previous, next and test certificates'],
        ],
    )

    prebuild() {
        buildProfile.addArtifactory([files: TEST_FILES, root: TEST_FILES_ROOT])
    }

    reg.check('SIGN-019', 'files are signed with page hashes using the current certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'ph_current')) { f ->
            signing(type: 'sha2_ph', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-020', 'files are signed with page hashes using the previous certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'ph_previous')) { f ->
            signing(type: 'sha2_ph', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-021', 'files are signed with page hashes using the next certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'ph_next')) { f ->
            signing(type: 'sha2_ph', configuration: 'next', files: f)
        }
    }

    reg.check('SIGN-022', 'files are signed with page hashes using the test certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'ph_test')) { f ->
            signing(type: 'sha2_ph', configuration: 'test', files: f)
        }
    }

    reg.check('SIGN-023', 'deprecated digitalSignSHA256 pageHash shim signs with current, previous, next and test certificates') {
        for (String certConfig in ['CURRENT', 'PREVIOUS', 'NEXT', 'TEST']) {
            requireSignedInPlace(reg, freshCopies(TEST_FILES, "shim_${certConfig}")) { f ->
                signing.digitalSignSHA256(files: f, pageHash: true, certConfig: certConfig)
            }
        }
    }

    reg.finish()
}
