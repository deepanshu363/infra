/*
 * Signing/Windows_Ev - signing() with customCert 'evsign' EV-signs files with the current, next and previous certificates.
 *
 * Checks: catalog/Signing.yaml (SIGN-034..SIGN-037).
 * Ported from: orbit-validation@master:All signings/ev.txt
 * Port notes:
 *   - The old job only used the deprecated signing.EVSign shim; it now calls signing(type: 'sha2',
 *     customCert: 'evsign', ...) (what the shim dispatches to). The shim keeps SIGN-037.
 *   - Artifactory.server('TRELLIX_PROD').download(spec) at the top of buildnode ->
 *     buildProfile.addArtifactory in prebuild() (records the Radar dependency).
 *   - println debug lines dropped; deprecated archive -> archiveArtifacts; empty
 *     prepackage()/delivery() stages dropped. Every signing call signs its own fresh copies; each
 *     check asserts the files changed and archives them.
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
final List<String> TEST_FILES = ['test.cab']

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Windows_Ev',
        purpose: "signing() with customCert 'evsign' EV-signs files with the current, next and previous certificates.",
        checks: [
            ['SIGN-034', 'files are EV-signed with the current certificate'],
            ['SIGN-035', 'files are EV-signed with the next certificate'],
            ['SIGN-036', 'files are EV-signed with the previous certificate'],
            ['SIGN-037', 'deprecated EVSign shim signs with the current certificate'],
        ],
    )

    prebuild() {
        buildProfile.addArtifactory([files: TEST_FILES, root: TEST_FILES_ROOT])
    }

    reg.check('SIGN-034', 'files are EV-signed with the current certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'ev_current', 2)) { f ->
            signing(type: 'sha2', customCert: 'evsign', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-035', 'files are EV-signed with the next certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'ev_next', 2)) { f ->
            signing(type: 'sha2', customCert: 'evsign', configuration: 'next', files: f)
        }
    }

    reg.check('SIGN-036', 'files are EV-signed with the previous certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'ev_previous', 2)) { f ->
            signing(type: 'sha2', customCert: 'evsign', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-037', 'deprecated EVSign shim signs with the current certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'shim_current', 2)) { f ->
            signing.EVSign(files: f)
        }
    }

    reg.finish()
}
