/*
 * Signing/Feature_Subdirectory - signing() writes masign .sig files next to inputs that live in a subdirectory, for every certificate configuration.
 *
 * Checks: catalog/Signing.yaml (SIGN-249..SIGN-252).
 * Ported from: orbit-validation@signing-changes All signings/client-subdirectory-test
 * Port notes:
 *   - Old node osx11p52-x11-orbit (Mac) -> rhel81_latest: the signing client behaviour under test is not
 *     macOS-specific. UNVERIFIED: if the original bug only reproduced on Mac, run with buildNodeLabel set
 *     to a Mac label.
 *   - Old `ls -RlhG` workspace dumps and `sw_vers` dropped (diagnostics only).
 *   - Kept: a .sig found in the workspace root instead of the subdirectory is reported as such.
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
        string(name: 'copiesPerFile', defaultValue: '2', description: 'Number of copies signed per configuration.'),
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

// Signs copies placed in a subdirectory and fails unless every .sig lands next to its file.
def masignInSubdirectory(def reg, String cfg) {
    String sub = 'signing_targets'
    int copies = (params.copiesPerFile ?: '2').toInteger()
    List files = []
    List sigs = []
    for (int i = 1; i <= copies; i++) {
        String f = "${sub}/ma_msgbus_auth_masign_${cfg.toLowerCase()}_${i}.xml".toString()
        files << f
        sigs << f.replace('.xml', '.sig')
    }
    makeCopies('ma_msgbus_auth.xml', files)
    signing(type: 'masign', configuration: cfg, files: files)
    List missing = []
    List leaked = []
    for (String sig in sigs) {
        if (!fileExists(sig)) {
            missing << sig
            String inRoot = sig.tokenize('/').last()
            if (fileExists(inRoot)) {
                leaked << inRoot
            }
        }
    }
    reg.require(!leaked, "signature written to the workspace root instead of ${sub}/: ${leaked.join(', ')}")
    reg.require(!missing, "signature not found: ${missing.join(', ')}")
    archiveArtifacts(artifacts: sigs.join(','))
}

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Feature_Subdirectory',
        purpose: "signing() writes masign .sig files next to inputs that live in a subdirectory, for every certificate configuration.",
        checks: [
            ['SIGN-249', 'masign writes .sig next to files in a subdirectory (current)'],
            ['SIGN-250', 'masign writes .sig next to files in a subdirectory (previous)'],
            ['SIGN-251', 'masign writes .sig next to files in a subdirectory (next)'],
            ['SIGN-252', 'masign writes .sig next to files in a subdirectory (prerelease)'],
        ],
    )

    prebuild() {
        buildProfile.addArtifactory([files: ['ma_msgbus_auth.xml'], root: 'isecg-test-appbuild-local/sign_testfiles/masign/'])
        reg.require(fileExists('ma_msgbus_auth.xml'), 'ma_msgbus_auth.xml was not downloaded from Artifactory')
    }

    reg.check('SIGN-249', 'masign writes .sig next to files in a subdirectory (current)') {
        masignInSubdirectory(reg, 'CURRENT')
    }

    reg.check('SIGN-250', 'masign writes .sig next to files in a subdirectory (previous)') {
        masignInSubdirectory(reg, 'PREVIOUS')
    }

    reg.check('SIGN-251', 'masign writes .sig next to files in a subdirectory (next)') {
        masignInSubdirectory(reg, 'NEXT')
    }

    reg.check('SIGN-252', 'masign writes .sig next to files in a subdirectory (prerelease)') {
        masignInSubdirectory(reg, 'PRERELEASE')
    }

    reg.finish()
}
