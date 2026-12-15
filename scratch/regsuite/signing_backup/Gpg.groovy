/*
 * Signing/Gpg - signing() GPG-signs RPM (rpm_sign) and Debian (deb_sign) packages with the current certificate.
 *
 * Checks: catalog/Signing.yaml (SIGN-065..SIGN-067).
 * Ported from: orbit-validation@master:All signings/gpg_signing_all
 * Port notes:
 *   - The old job only used the deprecated signing.signRPM / signing.signDeb shims; it now calls
 *     signing(type: 'rpm_sign' | 'deb_sign'). The shims keep SIGN-067.
 *   - Node label mlos3_latest (broken on QA) -> rhel81_latest; signing is service-side.
 *   - The old delivery() uploaded the signed packages to Artifactory
 *     (stashForUpload/uploadToArtifactory/publishBuildInfo). That tests Artifactory upload, not
 *     signing, and is dropped; the packages are archived.
 *   - Artifactory.server('TRELLIX_PROD').download(spec) at the top of buildnode ->
 *     buildProfile.addArtifactory in prebuild() (records the Radar dependency).
 *   - Every signing call signs its own fresh copies; each check asserts the files changed and archives
 *     them.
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

final List<String> RPM_FILES = ['Unsigned_Test.rpm']
final List<String> DEB_FILES = ['Unsigned_Test.deb']

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Gpg',
        purpose: "signing() GPG-signs RPM (rpm_sign) and Debian (deb_sign) packages with the current certificate.",
        checks: [
            ['SIGN-065', 'rpm package is gpg-signed with the current certificate'],
            ['SIGN-066', 'deb package is gpg-signed with the current certificate'],
            ['SIGN-067', 'deprecated signRPM and signDeb shims sign packages with the current certificate'],
        ],
    )

    prebuild() {
        buildProfile.addArtifactory([files: RPM_FILES, root: 'isecg-test-appbuild-local/sign_testfiles/rpmsign/'])
        buildProfile.addArtifactory([files: DEB_FILES, root: 'isecg-test-appbuild-local/sign_testfiles/debsign/'])
    }

    reg.check('SIGN-065', 'rpm package is gpg-signed with the current certificate') {
        requireSignedInPlace(reg, freshCopies(RPM_FILES, 'current')) { f ->
            signing(type: 'rpm_sign', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-066', 'deb package is gpg-signed with the current certificate') {
        requireSignedInPlace(reg, freshCopies(DEB_FILES, 'current')) { f ->
            signing(type: 'deb_sign', configuration: 'current', files: f)
        }
    }

    reg.check('SIGN-067', 'deprecated signRPM and signDeb shims sign packages with the current certificate') {
        requireSignedInPlace(reg, freshCopies(RPM_FILES, 'shim')) { f ->
            signing.signRPM(filesToSign: f)
        }
        requireSignedInPlace(reg, freshCopies(DEB_FILES, 'shim')) { f ->
            signing.signDeb(filesToSign: f)
        }
    }

    reg.finish()
}
