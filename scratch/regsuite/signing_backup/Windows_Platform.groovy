/*
 * Signing/Windows_Platform - signing() with customCert 'platform' signs .exe files for every sha2 variant the old job covered.
 *
 * Checks: catalog/Signing.yaml (SIGN-024..SIGN-033).
 * Ported from: orbit-validation@master:All signings/PlatformSign.txt
 * Port notes:
 *   - The old job only used the deprecated signing.PlatformSign shim. Each combination now calls
 *     signing(type: sha2|sha2_ph|sha2_cs|sha2_csph, customCert: 'platform'); the shim keeps one check
 *     (SIGN-033).
 *   - Old bugs: 'PlatformSign_PH_NEXT_*' actually ran crossSign without pageHash (it is SIGN-030
 *     here), the CSPH/NEXT block ran twice, and PH/CURRENT reused the CURRENT file names (archives
 *     overwrote). Unique combinations are kept, each once; no new combinations were added.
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
final List<String> TEST_FILES = ['test.exe']

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Windows_Platform',
        purpose: "signing() with customCert 'platform' signs .exe files for every sha2 variant the old job covered.",
        checks: [
            ['SIGN-024', 'files are signed with the current platform certificate'],
            ['SIGN-025', 'files are signed with the previous platform certificate'],
            ['SIGN-026', 'files are signed with the next platform certificate'],
            ['SIGN-027', 'files are signed with page hashes using the current platform certificate'],
            ['SIGN-028', 'files are signed with page hashes using the previous platform certificate'],
            ['SIGN-029', 'files are cross-signed with the previous platform certificate'],
            ['SIGN-030', 'files are cross-signed with the next platform certificate'],
            ['SIGN-031', 'files are cross-signed with page hashes using the previous platform certificate'],
            ['SIGN-032', 'files are cross-signed with page hashes using the next platform certificate'],
            ['SIGN-033', 'deprecated PlatformSign shim signs with the current platform certificate'],
        ],
    )

    prebuild() {
        buildProfile.addArtifactory([files: TEST_FILES, root: TEST_FILES_ROOT])
    }

    reg.check('SIGN-024', 'files are signed with the current platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_current', 2)) { f ->
            signing(type: 'sha2', customCert: 'platform', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-025', 'files are signed with the previous platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_previous', 2)) { f ->
            signing(type: 'sha2', customCert: 'platform', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-026', 'files are signed with the next platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_next', 2)) { f ->
            signing(type: 'sha2', customCert: 'platform', configuration: 'next', files: f)
        }
    }

    reg.check('SIGN-027', 'files are signed with page hashes using the current platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_ph_current', 2)) { f ->
            signing(type: 'sha2_ph', customCert: 'platform', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-028', 'files are signed with page hashes using the previous platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_ph_previous', 2)) { f ->
            signing(type: 'sha2_ph', customCert: 'platform', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-029', 'files are cross-signed with the previous platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_cs_previous', 2)) { f ->
            signing(type: 'sha2_cs', customCert: 'platform', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-030', 'files are cross-signed with the next platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_cs_next', 2)) { f ->
            signing(type: 'sha2_cs', customCert: 'platform', configuration: 'next', files: f)
        }
    }

    reg.check('SIGN-031', 'files are cross-signed with page hashes using the previous platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_csph_previous', 2)) { f ->
            signing(type: 'sha2_csph', customCert: 'platform', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-032', 'files are cross-signed with page hashes using the next platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'platform_sha2_csph_next', 2)) { f ->
            signing(type: 'sha2_csph', customCert: 'platform', configuration: 'next', files: f)
        }
    }

    reg.check('SIGN-033', 'deprecated PlatformSign shim signs with the current platform certificate') {
        requireSignedInPlace(reg, freshCopies(TEST_FILES, 'shim_current', 2)) { f ->
            signing.PlatformSign(files: f)
        }
    }

    reg.finish()
}
