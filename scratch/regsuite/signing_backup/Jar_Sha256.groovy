/*
 * Signing/Jar_Sha256 - signing(type: 'jar_sign_256') signs jar/zip files with each certificate configuration.
 *
 * Checks: catalog/Signing.yaml (SIGN-200..SIGN-202).
 * Ported from: orbit-validation@master All signings/jar256.txt
 * Port notes:
 *   - Old job called the deprecated shim signing.jarSign256(); ported to signing(type: 'jar_sign_256'),
 *     which is exactly what the shim forwards to.
 *   - Old job only archived the files; each check now also asserts the files came back changed.
 *   - Input download moved from a raw Artifactory.server('TRELLIX_PROD') spec into prebuild()
 *     via buildProfile.addArtifactory; println / archive replaced by log.info / archiveArtifacts.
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
        string(name: 'inputArtifact', defaultValue: 'isecg-test-appbuild-local/epoExtSigning/testfile1.zip',
               description: 'Artifactory path of the zip used as the jar payload.'),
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
        job: 'Jar_Sha256',
        purpose: "signing(type: 'jar_sign_256') signs jar/zip files with each certificate configuration.",
        checks: [
            ['SIGN-200', 'jar_sign_256 signs jar files with the current certificate'],
            ['SIGN-201', 'jar_sign_256 signs jar files with the next certificate'],
            ['SIGN-202', 'jar_sign_256 signs jar files with the previous certificate'],
        ],
    )

    String input = ''
    prebuild() {
        String artifact = params.inputArtifact ?: 'isecg-test-appbuild-local/epoExtSigning/testfile1.zip'
        input = artifact.tokenize('/').last()
        buildProfile.addArtifactory([root: artifact.substring(0, artifact.lastIndexOf('/') + 1), files: [input]])
        reg.require(fileExists(input), "${input} was not downloaded from Artifactory")
    }

    reg.check('SIGN-200', 'jar_sign_256 signs jar files with the current certificate') {
        List files = makeCopies(input, ['jar256_current_1.zip', 'jar256_current_2.zip'])
        signAndAssert(reg, files, [type: 'jar_sign_256', configuration: 'CURRENT'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-201', 'jar_sign_256 signs jar files with the next certificate') {
        List files = makeCopies(input, ['jar256_next_1.zip', 'jar256_next_2.zip'])
        signAndAssert(reg, files, [type: 'jar_sign_256', configuration: 'NEXT'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-202', 'jar_sign_256 signs jar files with the previous certificate') {
        List files = makeCopies(input, ['jar256_previous_1.zip', 'jar256_previous_2.zip'])
        signAndAssert(reg, files, [type: 'jar_sign_256', configuration: 'PREVIOUS'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.finish()
}
