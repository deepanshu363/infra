/*
 * Signing/Jar_Android - signing(type: 'android_sign') signs apks with the default, mea, mes and mmm certificates in every configuration.
 *
 * Checks: catalog/Signing.yaml (SIGN-203..SIGN-214).
 * Ported from: orbit-validation@master All signings/android.txt
 * Port notes:
 *   - Old job called the deprecated shim signing.androidSign(customCert:, certConfig:); ported to
 *     signing(type: 'android_sign', customCert:, configuration:), which is what the shim forwards to.
 *   - The old job passed mixed-case cert names for mes/mmm ('meS', 'MeS', 'MMm', 'mMm', 'MMM'). That is
 *     kept verbatim as explicit checks that the Radar cert lookup is case-insensitive.
 *   - Each check now asserts the apks came back changed (old job only archived them).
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
        string(name: 'inputArtifact', defaultValue: 'isecg-test-appbuild-local/sign_testfiles/apksign/SecureAssist-release-unsigned.apk',
               description: 'Artifactory path of the unsigned apk.'),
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
        job: 'Jar_Android',
        purpose: "signing(type: 'android_sign') signs apks with the default, mea, mes and mmm certificates in every configuration.",
        checks: [
            ['SIGN-203', 'android_sign signs apks with the default certificate (current)'],
            ['SIGN-204', 'android_sign signs apks with the default certificate (next)'],
            ['SIGN-205', 'android_sign signs apks with the default certificate (previous)'],
            ['SIGN-206', 'android_sign signs apks with the mea certificate (current)'],
            ['SIGN-207', 'android_sign signs apks with the mea certificate (next)'],
            ['SIGN-208', 'android_sign signs apks with the mea certificate (previous)'],
            ['SIGN-209', 'android_sign signs apks with the mes certificate (current)'],
            ['SIGN-210', 'android_sign accepts a mixed-case mes certificate name (next)'],
            ['SIGN-211', 'android_sign accepts a mixed-case mes certificate name (previous)'],
            ['SIGN-212', 'android_sign accepts a mixed-case mmm certificate name (current)'],
            ['SIGN-213', 'android_sign accepts a mixed-case mmm certificate name (next)'],
            ['SIGN-214', 'android_sign accepts a mixed-case mmm certificate name (previous)'],
        ],
    )

    String input = ''
    prebuild() {
        String artifact = params.inputArtifact ?: 'isecg-test-appbuild-local/sign_testfiles/apksign/SecureAssist-release-unsigned.apk'
        input = artifact.tokenize('/').last()
        buildProfile.addArtifactory([root: artifact.substring(0, artifact.lastIndexOf('/') + 1), files: [input]])
        reg.require(fileExists(input), "${input} was not downloaded from Artifactory")
    }

    reg.check('SIGN-203', 'android_sign signs apks with the default certificate (current)') {
        List files = makeCopies(input, ['apk_current_1.apk', 'apk_current_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'CURRENT'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-204', 'android_sign signs apks with the default certificate (next)') {
        List files = makeCopies(input, ['apk_next_1.apk', 'apk_next_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'NEXT'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-205', 'android_sign signs apks with the default certificate (previous)') {
        List files = makeCopies(input, ['apk_previous_1.apk', 'apk_previous_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'PREVIOUS'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-206', 'android_sign signs apks with the mea certificate (current)') {
        List files = makeCopies(input, ['apk_mea_current_1.apk', 'apk_mea_current_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'CURRENT', customCert: 'mea'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-207', 'android_sign signs apks with the mea certificate (next)') {
        List files = makeCopies(input, ['apk_mea_next_1.apk', 'apk_mea_next_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'NEXT', customCert: 'mea'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-208', 'android_sign signs apks with the mea certificate (previous)') {
        List files = makeCopies(input, ['apk_mea_previous_1.apk', 'apk_mea_previous_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'PREVIOUS', customCert: 'mea'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-209', 'android_sign signs apks with the mes certificate (current)') {
        List files = makeCopies(input, ['apk_mes_current_1.apk', 'apk_mes_current_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'CURRENT', customCert: 'mes'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-210', 'android_sign accepts a mixed-case mes certificate name (next)') {
        List files = makeCopies(input, ['apk_mes_next_1.apk', 'apk_mes_next_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'NEXT', customCert: 'meS'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-211', 'android_sign accepts a mixed-case mes certificate name (previous)') {
        List files = makeCopies(input, ['apk_mes_previous_1.apk', 'apk_mes_previous_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'PREVIOUS', customCert: 'MeS'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-212', 'android_sign accepts a mixed-case mmm certificate name (current)') {
        List files = makeCopies(input, ['apk_mmm_current_1.apk', 'apk_mmm_current_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'CURRENT', customCert: 'MMm'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-213', 'android_sign accepts a mixed-case mmm certificate name (next)') {
        List files = makeCopies(input, ['apk_mmm_next_1.apk', 'apk_mmm_next_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'NEXT', customCert: 'mMm'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-214', 'android_sign accepts a mixed-case mmm certificate name (previous)') {
        List files = makeCopies(input, ['apk_mmm_previous_1.apk', 'apk_mmm_previous_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: 'PREVIOUS', customCert: 'MMM'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.finish()
}
