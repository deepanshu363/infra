/*
 * Signing/Mac_Trellix - signing() signs Trellix macOS binaries/archives (mac_osx_bin_sign) and installer pkgs (mac_osx_pkg_sign) with the Trellix certificate.
 *
 * Checks: catalog/Signing.yaml (SIGN-234..SIGN-235).
 * Ported from: orbit-validation@master All signings/trellix_osx_signing.txt
 * Port notes:
 *   - The old job did NOT use pipeline-common signing: it ran signing_automation/scripts/trellix_osx_sign_request.bash
 *     directly on a Mac node (osx10p15-x10-latest) through deprecated utils.silentCmd*. That legacy
 *     script is not an Orbit step, so the same capability (Trellix-cert code + installer signing)
 *     is ported to the Orbit equivalent signing(type: 'mac_osx_bin_sign' | 'mac_osx_pkg_sign').
 *   - UNVERIFIED: customCert 'fireeye' is assumed to be the Trellix cert in Radar (param customCert).
 *   - The old installersign request also sent VSDatEngineValidate.tar.gz, which is not a pkg and was
 *     never archived/checked; it is dropped from the pkg check.
 *   - Overlaps Mac_Codesign's fireeye checks; kept separate for the Trellix input set (DLP tarball).
 *   - Inputs still come from the personal repo trellix-utilities/daggarwa-test (param inputRepo).
 */

// ---- Standard OrbitRegression header (keep identical in every job) ------------------------
properties([
    buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '10')),
    parameters([
        string(name: 'buildNodeLabel', defaultValue: 'rhel81_latest',
               description: 'Orbit build node label this job runs on (signing is service-side; any Linux node works).'),
        string(name: 'releaseVersion', defaultValue: '0.0.1',
               description: 'Orbit release under test (e.g. 4.25.0). Becomes BUILDVERSION / Radar ComponentVersion.'),
        choice(name: 'debugLevel', choices: ['4', '3', '2', '1', '5'],
               description: 'pipeline-common log level (4 = debug).'),
        booleanParam(name: 'keepFailedNode', defaultValue: false,
                     description: 'Keep the build node alive if the build fails (for debugging).'),
        booleanParam(name: 'postToRadar', defaultValue: true,
                     description: "Post this build's check results to its Radar Test tab."),
        // ---- job-specific parameters (always with a working default) ----
        string(name: 'inputRepo', defaultValue: '/trellix-utilities/daggarwa-test',
               description: 'GitHub (trellix) repo holding trellix_osx_sign/{codesign,packagesign} test inputs.'),
        string(name: 'inputBranch', defaultValue: 'master', description: 'Branch of inputRepo.'),
        string(name: 'customCert', defaultValue: 'fireeye',
               description: 'Radar customCert short name for the Trellix macOS certificate.'),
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

def buildProfile = new org.mcafee.orbitbuild()

// Copies src to every path in names (one shell call; creates parent folders).
List makeCopies(String src, List names) {
    writeFile(file: '.copy-list.txt', text: names.join('\n') + '\n', encoding: 'UTF-8')
    withEnv(["COPY_SRC=${src}"]) {
        sh(label: "copy ${src} x${names.size()}", script: '''
            while IFS= read -r f; do mkdir -p "$(dirname "$f")"; cp -f "$COPY_SRC" "$f"; done < .copy-list.txt
        ''')
    }
    return names
}

// sha256 of each file, in order; 'MISSING' when a file does not exist.
List sha256Of(List files) {
    writeFile(file: '.hash-list.txt', text: files.join('\n') + '\n', encoding: 'UTF-8')
    String out = sh(label: "sha256 x${files.size()}", returnStdout: true, script: '''
        while IFS= read -r f; do
            if [ -f "$f" ]; then sha256sum < "$f" | cut -d' ' -f1; else echo MISSING; fi
        done < .hash-list.txt
    ''')
    return out.readLines()
}

// Calls signing(signArgs + files) and fails the check unless every file still exists
// and was changed by the signing service (an unchanged file was not signed).
def signAndAssert(def reg, List files, Map signArgs) {
    List before = sha256Of(files)
    signing(signArgs + [files: files])
    List after = sha256Of(files)
    List missing = []
    List unchanged = []
    for (int i = 0; i < files.size(); i++) {
        if (after[i] == 'MISSING') {
            missing << files[i]
        } else if (after[i] == before[i]) {
            unchanged << files[i]
        }
    }
    reg.require(!missing, "${missing.size()} file(s) missing after signing(), e.g. ${missing.take(3).join(', ')}")
    reg.require(!unchanged, "signing() returned ${unchanged.size()} of ${files.size()} file(s) unchanged, e.g. ${unchanged.take(3).join(', ')}")
}

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Mac_Trellix',
        purpose: "signing() signs Trellix macOS binaries/archives (mac_osx_bin_sign) and installer pkgs (mac_osx_pkg_sign) with the Trellix certificate.",
        checks: [
            ['SIGN-234', 'mac_osx_bin_sign signs trellix dylibs and tarballs'],
            ['SIGN-235', 'mac_osx_pkg_sign signs trellix installer pkgs'],
        ],
    )

    prebuild() {
        buildProfile.addGIT([
            instance: 'trellix',
            project : params.inputRepo ?: '/trellix-utilities/daggarwa-test',
            branch  : params.inputBranch ?: 'master',
            target  : 'inputs',
        ])
        reg.require(fileExists('inputs/trellix_osx_sign/codesign'), 'inputs/trellix_osx_sign/codesign not found in inputRepo')
        reg.require(fileExists('inputs/trellix_osx_sign/packagesign'), 'inputs/trellix_osx_sign/packagesign not found in inputRepo')
    }

    reg.check('SIGN-234', 'mac_osx_bin_sign signs trellix dylibs and tarballs') {
        List files = ['libcrypto.1.0.0.dylib', 'libcurl.4.dylib', 'scp.tar.gz', 'dlp-signing-test.tar.gz']
        dir('bin') {
            sh(label: 'fresh inputs', script: 'cp -R ../inputs/trellix_osx_sign/codesign/. .')
            signAndAssert(reg, files, [type: 'mac_osx_bin_sign', configuration: 'CURRENT', customCert: params.customCert ?: 'fireeye'])
        }
        archiveArtifacts(artifacts: 'bin/libcrypto.1.0.0.dylib,bin/libcurl.4.dylib,bin/scp.tar.gz,bin/dlp-signing-test.tar.gz')
    }

    reg.check('SIGN-235', 'mac_osx_pkg_sign signs trellix installer pkgs') {
        List files = ['MSM.pkg', 'ScpDistribution.pkg']
        dir('pkg') {
            sh(label: 'fresh inputs', script: 'cp -R ../inputs/trellix_osx_sign/packagesign/. .')
            signAndAssert(reg, files, [type: 'mac_osx_pkg_sign', configuration: 'CURRENT', customCert: params.customCert ?: 'fireeye'])
        }
        archiveArtifacts(artifacts: 'pkg/MSM.pkg,pkg/ScpDistribution.pkg')
    }

    reg.finish()
}
