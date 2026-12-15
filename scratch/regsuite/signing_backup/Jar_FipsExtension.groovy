/*
 * Signing/Jar_FipsExtension - signing(type: 'fips_ext_sign') signs ePO FIPS extension zips with each certificate configuration.
 *
 * Checks: catalog/Signing.yaml (SIGN-221..SIGN-224).
 * Ported from: orbit-validation@master All signings/fipsextention.txt
 * Port notes:
 *   - Old job called the deprecated shim signing.epoFipsExtSignAFile(Map); ported to signing(type: 'fips_ext_sign').
 *   - The old job also called the legacy signing.epoFipsExtSignAFile(String) overload. That deprecated call
 *     is itself what was tested, so it stays as its own check (first check).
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
               description: 'Artifactory path of the ePO extension zip.'),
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
        job: 'Jar_FipsExtension',
        purpose: "signing(type: 'fips_ext_sign') signs ePO FIPS extension zips with each certificate configuration.",
        checks: [
            ['SIGN-221', 'deprecated epofipsextsignafile(string) overload still signs a file'],
            ['SIGN-222', 'fips_ext_sign signs epo fips extension zips with the current certificate'],
            ['SIGN-223', 'fips_ext_sign signs epo fips extension zips with the next certificate'],
            ['SIGN-224', 'fips_ext_sign signs epo fips extension zips with the previous certificate'],
        ],
    )

    String input = ''
    prebuild() {
        String artifact = params.inputArtifact ?: 'isecg-test-appbuild-local/epoExtSigning/testfile1.zip'
        input = artifact.tokenize('/').last()
        buildProfile.addArtifactory([root: artifact.substring(0, artifact.lastIndexOf('/') + 1), files: [input]])
        reg.require(fileExists(input), "${input} was not downloaded from Artifactory")
    }

    reg.check('SIGN-221', 'deprecated epofipsextsignafile(string) overload still signs a file') {
        // Kept on purpose: the old job exercised this legacy single-String overload by name.
        List files = makeCopies(input, ['fipsext_legacy_1.zip'])
        List before = sha256Of(files)
        signing.epoFipsExtSignAFile(files[0])
        List after = sha256Of(files)
        reg.require(after[0] != 'MISSING', "${files[0]} missing after signing")
        reg.require(after[0] != before[0], "${files[0]} came back unchanged")
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-222', 'fips_ext_sign signs epo fips extension zips with the current certificate') {
        List files = makeCopies(input, ['fipsext_current_1.zip', 'fipsext_current_2.zip'])
        signAndAssert(reg, files, [type: 'fips_ext_sign', configuration: 'CURRENT'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-223', 'fips_ext_sign signs epo fips extension zips with the next certificate') {
        List files = makeCopies(input, ['fipsext_next_1.zip', 'fipsext_next_2.zip'])
        signAndAssert(reg, files, [type: 'fips_ext_sign', configuration: 'NEXT'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.check('SIGN-224', 'fips_ext_sign signs epo fips extension zips with the previous certificate') {
        List files = makeCopies(input, ['fipsext_previous_1.zip', 'fipsext_previous_2.zip'])
        signAndAssert(reg, files, [type: 'fips_ext_sign', configuration: 'PREVIOUS'])
        archiveArtifacts(artifacts: files.join(','))
    }

    reg.finish()
}
