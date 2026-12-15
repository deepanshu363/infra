/*
 * Signing/Windows_Masign - signing(type: 'masign') creates a .sig for each MA XML file with the current,
 * previous and next certificates.
 *
 * Checks: catalog/Signing.yaml (SIGN-050..SIGN-053).
 * Ported from: orbit-validation@master:All signings/masign
 * Port notes:
 *   - The old job only used the deprecated signing.MASigning shim; it now calls signing(type: 'masign')
 *     (what the shim dispatches to). The shim keeps SIGN-053.
 *   - The old fetch list had a trailing space ("ma_msgbus_auth.xml "), fixed.
 *   - Node label mlos3_latest (broken on QA) -> rhel81_latest; signing is service-side. The unused
 *     payload/debuglevel params are dropped.
 *   - masign writes <name>.sig next to <name>.xml (orbit-pypeline get_signed_file); the old job only
 *     archived the .sig files, so each check now requires every .sig to exist and archives it.
 *   - println debug lines dropped; deprecated archive -> archiveArtifacts; empty stages dropped.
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

/** Runs sign(xmlFiles); masign must write <name>.sig for every <name>.xml. Archives the .sig files. */
void requireSigFiles(def reg, List<String> xmlFiles, Closure sign) {
    sign(xmlFiles)
    List<String> sigs = []
    for (String f in xmlFiles) {
        String sig = f.substring(0, f.lastIndexOf('.')) + '.sig'
        reg.require(fileExists(sig), "${sig} was not created for ${f}")
        sigs << sig
    }
    archiveArtifacts(artifacts: sigs.join(','), fingerprint: false)
}

def buildProfile = new org.mcafee.orbitbuild()

final String TEST_FILES_ROOT = 'isecg-test-appbuild-local/sign_testfiles/masign/'
final List<String> TEST_FILES = ['ma_msgbus_auth.xml']

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Windows_Masign',
        purpose: "signing(type: 'masign') creates a .sig for each MA XML file with the current, previous and next certificates.",
        checks: [
            ['SIGN-050', 'masign creates a .sig with the current certificate'],
            ['SIGN-051', 'masign creates a .sig with the previous certificate'],
            ['SIGN-052', 'masign creates a .sig with the next certificate'],
            ['SIGN-053', 'deprecated MASigning shim creates a .sig with the current certificate'],
        ],
    )

    prebuild() {
        buildProfile.addArtifactory([files: TEST_FILES, root: TEST_FILES_ROOT])
    }

    reg.check('SIGN-050', 'masign creates a .sig with the current certificate') {
        requireSigFiles(reg, freshCopies(TEST_FILES, 'masign_current', 2)) { f ->
            signing(type: 'masign', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-051', 'masign creates a .sig with the previous certificate') {
        requireSigFiles(reg, freshCopies(TEST_FILES, 'masign_previous', 2)) { f ->
            signing(type: 'masign', configuration: 'previous', files: f)
        }
    }

    reg.check('SIGN-052', 'masign creates a .sig with the next certificate') {
        requireSigFiles(reg, freshCopies(TEST_FILES, 'masign_next', 2)) { f ->
            signing(type: 'masign', configuration: 'next', files: f)
        }
    }

    reg.check('SIGN-053', 'deprecated MASigning shim creates a .sig with the current certificate') {
        requireSigFiles(reg, freshCopies(TEST_FILES, 'shim_current', 2)) { f ->
            signing.MASigning(files: f)
        }
    }

    reg.finish()
}
