/*
 * Signing/Windows_Sha2 - signing(type: 'sha2') Authenticode-signs Windows files with every sha2
 * certificate configuration and with the skyhigh custom certificate.
 *
 * Checks: catalog/Signing.yaml (SIGN-001..SIGN-010).
 * Ported from: orbit-validation@master:All signings/sha2.txt
 * Port notes:
 *   - The old job signed the SAME copies twice: first with signing(), then again with the deprecated
 *     signing.digitalSignSHA256 shim, so a broken signing() was masked by the shim (and vice versa).
 *     Every call now signs its own fresh copies and asserts the file changed.
 *   - signing.digitalSignSHA256 is @Deprecated but it was deliberately tested (default, upper-case
 *     certConfig, mixed-case customCert), so it stays as SIGN-008..010.
 *   - The old job fetched 9 test files but only signed test.cab and test.cat; only those are fetched.
 *   - certificate: 'skyhigh' (undocumented back-compat name) -> customCert: 'skyhigh'.
 *   - println debug lines dropped; deprecated archive -> archiveArtifacts; empty delivery() dropped.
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
        job: 'Windows_Sha2',
        purpose: "signing(type: 'sha2') signs Windows files with every sha2 configuration and the skyhigh certificate.",
        checks: [
            ['SIGN-001', 'files are signed with the current sha2 certificate'],
            ['SIGN-002', 'files are signed with the previous sha2 certificate'],
            ['SIGN-003', 'files are signed with the next sha2 certificate'],
            ['SIGN-004', 'files are signed with the test sha2 certificate'],
            ['SIGN-005', 'files are signed with the current skyhigh certificate'],
            ['SIGN-006', 'files are signed with the previous skyhigh certificate'],
            ['SIGN-007', 'files are signed with the next skyhigh certificate'],
            ['SIGN-008', 'deprecated digitalSignSHA256 shim signs with the current certificate'],
            ['SIGN-009', 'deprecated digitalSignSHA256 shim honours upper-case certConfig previous, next and test'],
            ['SIGN-010', 'deprecated digitalSignSHA256 shim accepts customCert in any letter case'],
        ],
    )

    prebuild() {
        buildProfile.addArtifactory([files: TEST_FILES, root: TEST_FILES_ROOT])
    }

    reg.check('SIGN-001', 'files are signed with the current sha2 certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'current')) { f ->
            signing(type: 'sha2', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-002', 'files are signed with the previous sha2 certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'previous')) { f ->
            signing(type: 'sha2', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-003', 'files are signed with the next sha2 certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'next')) { f ->
            signing(type: 'sha2', configuration: 'next', files: f)
        }
    }

    reg.check('SIGN-004', 'files are signed with the test sha2 certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'test')) { f ->
            signing(type: 'sha2', configuration: 'test', files: f)
        }
    }

    reg.check('SIGN-005', 'files are signed with the current skyhigh certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'skyhigh_current')) { f ->
            signing(type: 'sha2', customCert: 'skyhigh', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-006', 'files are signed with the previous skyhigh certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'skyhigh_previous')) { f ->
            signing(type: 'sha2', customCert: 'skyhigh', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-007', 'files are signed with the next skyhigh certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'skyhigh_next')) { f ->
            signing(type: 'sha2', customCert: 'skyhigh', configuration: 'next', files: f)
        }
    }

    reg.check('SIGN-008', 'deprecated digitalSignSHA256 shim signs with the current certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'shim_current')) { f ->
            signing.digitalSignSHA256(files: f)
        }
    }

    reg.check('SIGN-009', 'deprecated digitalSignSHA256 shim honours upper-case certConfig previous, next and test') {
        for (String certConfig in ['PREVIOUS', 'NEXT', 'TEST']) {
            requireSignedInPlace(reg, freshCopies(TEST_FILES, "shim_${certConfig}")) { f ->
                signing.digitalSignSHA256(files: f, certConfig: certConfig)
            }
        }
    }

    reg.check('SIGN-010', 'deprecated digitalSignSHA256 shim accepts customCert in any letter case') {
        // Same three calls as the old job: skyhigh/CURRENT, skyHigh/PREVIOUS, SkYhigH/NEXT.
        for (List c in [['skyhigh', 'CURRENT'], ['skyHigh', 'PREVIOUS'], ['SkYhigH', 'NEXT']]) {
            String cert = c[0]
            String certConfig = c[1]
            requireSignedInPlace(reg, freshCopies(TEST_FILES, "shim_${cert}_${certConfig}")) { f ->
                signing.digitalSignSHA256(files: f, customCert: cert, certConfig: certConfig)
            }
        }
    }

    reg.finish()
}
