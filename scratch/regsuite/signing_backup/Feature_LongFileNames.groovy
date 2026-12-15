/*
 * Signing/Feature_LongFileNames - signing() splits a long command line so very many files with very long names are all signed (PDSBUIL-3176).
 *
 * Checks: catalog/Signing.yaml (SIGN-253..SIGN-257).
 * Ported from: orbit-validation@master All signings/Signinglongfilesnames
 * Port notes:
 *   - BUG FIXED: the old job computed sha1 before/after but its checkSigning closure was never called, so
 *     it asserted nothing. Every check now asserts every file came back changed.
 *   - BUG FIXED: the old job re-signed the already-signed files in the per-batch calls, so a no-op
 *     would have looked fine. The single-call check and the batch checks now use separate copies.
 *   - Old job used raw node('w2k16-orbit') (not buildnode, Windows, not provisionable on QA) and bat;
 *     moved to buildnode on rhel81_latest with sh. The signing node still sees the long names.
 *   - Old env.BUILDVERSION 'PDSBUIL-3176' replaced by the standard releaseVersion parameter.
 *   - Note: in the old job the 'small' and 'extreme' batches used the same padding (x15); kept as-is.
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

// "<root>/<batch>/SignTest_<pad x padRepeat>_<i>.exe" for i in 0..count-1
List longNames(String root, String batch, int count, int padRepeat) {
    String pad = '0000000000_' * padRepeat
    List names = []
    for (int i = 0; i < count; i++) {
        names << "${root}/${batch}/SignTest_${pad}_${i}.exe".toString()
    }
    return names
}

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Feature_LongFileNames',
        purpose: "signing() splits a long command line so very many files with very long names are all signed (PDSBUIL-3176).",
        checks: [
            ['SIGN-253', 'one sha2 call signs all 135 long-named files'],
            ['SIGN-254', 'sha2 signs a batch of 80 medium-length names'],
            ['SIGN-255', 'sha2 signs a batch of 40 very long names'],
            ['SIGN-256', 'sha2 signs a batch of 10 extremely long names'],
            ['SIGN-257', 'sha2 signs the edge-case batch of 5 extremely long names'],
        ],
    )

    // batch -> [file count, padding repeats], as in the old job (PDSBUIL-3176)
    Map batches = [large: [80, 10], medium: [40, 15], small: [10, 15], extreme: [5, 15]]

    prebuild() {
        buildProfile.addArtifactory([files: ['test.exe'], root: 'isecg-test-appbuild-local/sign_testfiles/digitalsign/'])
        reg.require(fileExists('test.exe'), 'test.exe was not downloaded from Artifactory')
    }

    reg.check('SIGN-253', 'one sha2 call signs all 135 long-named files') {
        List all = []
        for (String b in batches.keySet()) {
            all.addAll(longNames('single', b, batches[b][0], batches[b][1]))
        }
        makeCopies('test.exe', all)
        log.info("Signing ${all.size()} long-named files in one call")
        signAndAssert(reg, all, [type: 'sha2'])
    }

    reg.check('SIGN-254', 'sha2 signs a batch of 80 medium-length names') {
        signAndAssert(reg, makeCopies('test.exe', longNames('batch', 'large', batches.large[0], batches.large[1])), [type: 'sha2'])
    }

    reg.check('SIGN-255', 'sha2 signs a batch of 40 very long names') {
        signAndAssert(reg, makeCopies('test.exe', longNames('batch', 'medium', batches.medium[0], batches.medium[1])), [type: 'sha2'])
    }

    reg.check('SIGN-256', 'sha2 signs a batch of 10 extremely long names') {
        signAndAssert(reg, makeCopies('test.exe', longNames('batch', 'small', batches.small[0], batches.small[1])), [type: 'sha2'])
    }

    reg.check('SIGN-257', 'sha2 signs the edge-case batch of 5 extremely long names') {
        signAndAssert(reg, makeCopies('test.exe', longNames('batch', 'extreme', batches.extreme[0], batches.extreme[1])), [type: 'sha2'])
    }

    reg.finish()
}
