/*
 * Signing/Mac_Codesign - signing(type: 'mac_osx_bin_sign' / 'mac_osx_pkg_sign') signs macOS binaries, a whole .app bundle and installer pkgs with the fireeye and skyhigh certs.
 *
 * Checks: catalog/Signing.yaml (SIGN-229..SIGN-233).
 * Ported from: orbit-validation@master All signings/mac_osx_signing
 * Port notes:
 *   - Old node mlos3_latest (broken on QA) -> rhel81_latest; the signing itself is service-side.
 *   - Old job signed the same files with fireeye then re-signed them with skyhigh. Each cert now gets its
 *     own fresh copy of the inputs, so each check proves its own signature.
 *   - Old job re-tarred SensorApp.app UNCOMPRESSED (tar -cvf) before signing it; the service wrapper
 *     untars with `tar -xvpzf`, so it is now gzipped (SensorApp.app.tar.gz).
 *   - UNVERIFIED: the binary list (kept verbatim) still holds plain tars ('scp.tar/scp.tar',
 *     'TrellixSafariHost.app.tar'); if the service rejects them, drop them from the list.
 *   - Inputs still come from the personal repo trellix-utilities/daggarwa-test (param inputRepo); they
 *     should move to Artifactory sign_testfiles/.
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
        job: 'Mac_Codesign',
        purpose: "signing(type: 'mac_osx_bin_sign' / 'mac_osx_pkg_sign') signs macOS binaries, a whole .app bundle and installer pkgs with the fireeye and skyhigh certs.",
        checks: [
            ['SIGN-229', 'mac_osx_bin_sign signs macos binaries and archives with the fireeye cert'],
            ['SIGN-230', 'mac_osx_bin_sign signs macos binaries and archives with the skyhigh cert'],
            ['SIGN-231', 'mac_osx_bin_sign signs a whole gzipped .app bundle'],
            ['SIGN-232', 'mac_osx_pkg_sign signs installer pkgs with the fireeye cert'],
            ['SIGN-233', 'mac_osx_pkg_sign signs installer pkgs with the skyhigh cert'],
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

    reg.check('SIGN-229', 'mac_osx_bin_sign signs macos binaries and archives with the fireeye cert') {
        List files = ['SensorApp.app/Contents/MacOS/Sensorapp_controller', 'libboost_log.dylib', 'libboost_log_setup.dylib', 'libboost_signals.dylib', 'libcurl.4.dylib', 'VSDatEngineValidate.tar.gz', 'scp.tar.gz', 'scp.tar/scp.tar', 'XMPFilesPlugins.tar.gz', 'TrellixSafariHost.app.tar', 'safariapp.tar.gz', 'scp.tgz']
        dir('bin_fireeye') {
            sh(label: 'fresh inputs', script: 'cp -R ../inputs/trellix_osx_sign/codesign/. . && tar -xf SensorApp.app.tar SensorApp.app')
            signAndAssert(reg, files, [type: 'mac_osx_bin_sign', configuration: 'CURRENT', customCert: 'fireeye'])
        }
        archiveArtifacts(artifacts: 'bin_fireeye/SensorApp.app/Contents/MacOS/Sensorapp_controller,bin_fireeye/libboost_log.dylib,bin_fireeye/libboost_log_setup.dylib,bin_fireeye/libboost_signals.dylib,bin_fireeye/libcurl.4.dylib,bin_fireeye/VSDatEngineValidate.tar.gz,bin_fireeye/scp.tar.gz,bin_fireeye/scp.tar/scp.tar,bin_fireeye/XMPFilesPlugins.tar.gz,bin_fireeye/TrellixSafariHost.app.tar,bin_fireeye/safariapp.tar.gz,bin_fireeye/scp.tgz')
    }

    reg.check('SIGN-230', 'mac_osx_bin_sign signs macos binaries and archives with the skyhigh cert') {
        List files = ['SensorApp.app/Contents/MacOS/Sensorapp_controller', 'libboost_log.dylib', 'libboost_log_setup.dylib', 'libboost_signals.dylib', 'libcurl.4.dylib', 'VSDatEngineValidate.tar.gz', 'scp.tar.gz', 'scp.tar/scp.tar', 'XMPFilesPlugins.tar.gz', 'TrellixSafariHost.app.tar', 'safariapp.tar.gz', 'scp.tgz']
        dir('bin_skyhigh') {
            sh(label: 'fresh inputs', script: 'cp -R ../inputs/trellix_osx_sign/codesign/. . && tar -xf SensorApp.app.tar SensorApp.app')
            signAndAssert(reg, files, [type: 'mac_osx_bin_sign', configuration: 'CURRENT', customCert: 'skyhigh'])
        }
        archiveArtifacts(artifacts: 'bin_skyhigh/SensorApp.app/Contents/MacOS/Sensorapp_controller,bin_skyhigh/libboost_log.dylib,bin_skyhigh/libboost_log_setup.dylib,bin_skyhigh/libboost_signals.dylib,bin_skyhigh/libcurl.4.dylib,bin_skyhigh/VSDatEngineValidate.tar.gz,bin_skyhigh/scp.tar.gz,bin_skyhigh/scp.tar/scp.tar,bin_skyhigh/XMPFilesPlugins.tar.gz,bin_skyhigh/TrellixSafariHost.app.tar,bin_skyhigh/safariapp.tar.gz,bin_skyhigh/scp.tgz')
    }

    reg.check('SIGN-231', 'mac_osx_bin_sign signs a whole gzipped .app bundle') {
        // The service untars with `tar -xvpzf`, so the bundle is handed over gzipped.
        dir('bundle_fireeye') {
            sh(label: 'gzip SensorApp.app', script: 'cp ../inputs/trellix_osx_sign/codesign/SensorApp.app.tar . && tar -xf SensorApp.app.tar SensorApp.app && tar -czf SensorApp.app.tar.gz SensorApp.app')
            signAndAssert(reg, ['SensorApp.app.tar.gz'], [type: 'mac_osx_bin_sign', configuration: 'CURRENT', customCert: 'fireeye'])
        }
        archiveArtifacts(artifacts: 'bundle_fireeye/SensorApp.app.tar.gz')
    }

    reg.check('SIGN-232', 'mac_osx_pkg_sign signs installer pkgs with the fireeye cert') {
        List files = ['MSM.pkg', 'ScpDistribution.pkg']
        dir('pkg_fireeye') {
            sh(label: 'fresh inputs', script: 'cp -R ../inputs/trellix_osx_sign/packagesign/. .')
            signAndAssert(reg, files, [type: 'mac_osx_pkg_sign', configuration: 'CURRENT', customCert: 'fireeye'])
        }
        archiveArtifacts(artifacts: 'pkg_fireeye/MSM.pkg,pkg_fireeye/ScpDistribution.pkg')
    }

    reg.check('SIGN-233', 'mac_osx_pkg_sign signs installer pkgs with the skyhigh cert') {
        List files = ['MSM.pkg', 'ScpDistribution.pkg']
        dir('pkg_skyhigh') {
            sh(label: 'fresh inputs', script: 'cp -R ../inputs/trellix_osx_sign/packagesign/. .')
            signAndAssert(reg, files, [type: 'mac_osx_pkg_sign', configuration: 'CURRENT', customCert: 'skyhigh'])
        }
        archiveArtifacts(artifacts: 'pkg_skyhigh/MSM.pkg,pkg_skyhigh/ScpDistribution.pkg')
    }

    reg.finish()
}
