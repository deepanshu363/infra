/*
 * Signing/Feature_MultiFileAws - signing(type: 'sha2') signs many files in one call whose names contain spaces, #, %, &, brackets and non-ASCII characters.
 *
 * Checks: catalog/Signing.yaml (SIGN-259).
 * Ported from: orbit-validation@master ENS-QA/aws_sign_test
 * Port notes:
 *   - Old node mlos3_latest (broken on QA) -> rhel81_latest.
 *   - BUG FIXED: old addArtifactory target "${WORKSPACE}\\downloaded" used a Windows separator on a Linux
 *     node. Only test.exe was ever used, so only test.exe is fetched (old job fetched 9 files).
 *   - Dropped: unused checkout of the personal repo daggarwa-test, and stashForUpload/uploadToArtifactory
 *     of the signed files (publishing is not the capability under test; it polluted Artifactory).
 *   - The check now asserts every file came back changed (old job only checked the call returned).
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
        string(name: 'inputArtifact', defaultValue: 'isecg-test-appbuild-local/sign_testfiles/digitalsign/test.exe',
               description: 'Artifactory path of the exe that is copied under each special name.'),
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
        job: 'Feature_MultiFileAws',
        purpose: "signing(type: 'sha2') signs many files in one call whose names contain spaces, #, %, &, brackets and non-ASCII characters.",
        checks: [
            ['SIGN-259', 'sha2 signs files whose names contain spaces, #, %, & and non-ascii characters'],
        ],
    )

    String input = ''
    prebuild() {
        String artifact = params.inputArtifact ?: 'isecg-test-appbuild-local/sign_testfiles/digitalsign/test.exe'
        input = artifact.tokenize('/').last()
        buildProfile.addArtifactory([root: artifact.substring(0, artifact.lastIndexOf('/') + 1), files: [input]])
        reg.require(fileExists(input), "${input} was not downloaded from Artifactory")
    }

    reg.check('SIGN-259', 'sha2 signs files whose names contain spaces, #, %, & and non-ascii characters') {
        // Names exactly as in the old job (each with a _1 suffix); they must reach the signing service intact.
        List names = [
            'normal_file_1.exe',
            'file with spaces_1.exe',
            'file#with#hash_1.exe',
            'multiple.extensions_1.exe',
            'file_with_%_sign_1.exe',
            '混合语言file名_1.exe',
            'emojifile_1.exe',
            'very_long_file_length_1.exe',
            'file_with_#%_signs_1.exe',
            'file with spaces and #hash_1.exe',
            'file_with_%20_encoded_space_1.exe',
            'file_with_&_and_#_signs_1.exe',
            '#file_starting_with_hash_1.exe',
            'file_ending_with_hash#_1.exe',
            'file#with#multiple#hashes_1.exe',
            'file_#_with_#_spaced_#_hashes_1.exe',
            '%file_starting_with_percent_1.exe',
            'file_ending_with_percent%_1.exe',
            'file%with%multiple%percent_signs_1.exe',
            'file_%_with_%_spaced_%_percents_1.exe',
            'mix#of#hash#and%percent%signs_1.exe',
            '#%#%alternating#%#%signs_1.exe',
            'file_with_#_%_adjacent_signs_1.exe',
            '####file_with_many_leading_hashes_1.exe',
            '%%%%file_with_many_leading_percents_1.exe',
            'file_with_many_trailing_hashes####_1.exe',
            'file_with_many_trailing_percents%%%%_1.exe',
            '#file#name#with#hashes#throughout#_1.exe',
            '%file%name%with%percents%throughout%_1.exe',
            'file_#1_%2_#3_%4_numbered_1.exe',
            '#_%_#_%_#_%_pattern_1.exe',
            'strange##%%##%%file%%##%%##_1.exe',
            'MA-WIN%205.8.2%20Build%201010%20Package%20#1%20(ENU-LICENSED-RELEASE-MAIN-EMBEDDED)_1.exe',
            'TIEServerMgmt_3.4.0_Build_174_Package_%231_%28ENU-LICENSED-RELEASE-MAIN%29_1.exe'
        ]
        dir('multiple_copies') {
            makeCopies("../${input}", names)
            signAndAssert(reg, names, [type: 'sha2'])
        }
        archiveArtifacts(artifacts: 'multiple_copies/*.exe')   // a glob, because the names contain spaces
    }

    reg.finish()
}
