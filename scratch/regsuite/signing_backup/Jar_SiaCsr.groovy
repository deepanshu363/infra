/*
 * Signing/Jar_SiaCsr - signing(type: 'sia_csr_sign') turns each SIA certificate signing request into a signed .pem.cer.
 *
 * Checks: catalog/Signing.yaml (SIGN-228).
 * Ported from: orbit-validation@master All signings/siacsrSigning.txt
 * Port notes:
 *   - Old job called the deprecated shim signing.SIACSRSign(); ported to signing(type: 'sia_csr_sign').
 *   - Old job downloaded tychon.csr from Artifactory but then signed masign_req_illumio.csr from the
 *     personal repo trellix-utilities/daggarwa-test. The personal repo is dropped; the Artifactory CSR
 *     (param inputArtifact) is signed instead. UNVERIFIED on QA: confirm tychon.csr is accepted.
 *   - Old node rhel7.7_latest (retired label) -> rhel81_latest. Old job archived the .pem.cer without
 *     checking it; the check now asserts each .pem.cer exists and is non-empty.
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
        string(name: 'inputArtifact', defaultValue: 'isecg-test-appbuild-local/sign_testfiles/siacsr/tychon.csr',
               description: 'Artifactory path of the certificate signing request (.csr).'),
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
        job: 'Jar_SiaCsr',
        purpose: "signing(type: 'sia_csr_sign') turns each SIA certificate signing request into a signed .pem.cer.",
        checks: [
            ['SIGN-228', 'sia_csr_sign returns a signed .pem.cer for each csr'],
        ],
    )

    String input = ''
    prebuild() {
        String artifact = params.inputArtifact ?: 'isecg-test-appbuild-local/sign_testfiles/siacsr/tychon.csr'
        input = artifact.tokenize('/').last()
        buildProfile.addArtifactory([root: artifact.substring(0, artifact.lastIndexOf('/') + 1), files: [input]])
        reg.require(fileExists(input), "${input} was not downloaded from Artifactory")
    }

    reg.check('SIGN-228', 'sia_csr_sign returns a signed .pem.cer for each csr') {
        // Two names, one with extra underscores, as in the old job.
        List csrs = makeCopies(input, ['hello.csr', 'hello_testet_gsdfgs.csr'])
        signing(type: 'sia_csr_sign', configuration: 'CURRENT', files: csrs)
        List certs = []
        List missing = []
        for (String csr in csrs) {
            String cer = csr.replace('.csr', '.pem.cer')
            certs << cer
            if (!fileExists(cer) || !readFile(cer).trim()) {
                missing << cer
            }
        }
        reg.require(!missing, "no (or empty) signed certificate: ${missing.join(', ')}")
        archiveArtifacts(artifacts: certs.join(','))
    }

    reg.finish()
}
