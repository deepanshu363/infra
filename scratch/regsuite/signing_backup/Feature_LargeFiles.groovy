/*
 * Signing/Feature_LargeFiles - signing() streams a multi-GB batch of large files through the signing service without timing out.
 *
 * Checks: catalog/Signing.yaml (SIGN-248).
 * Ported from: orbit-validation@signing-changes All signings/timeouttest
 * Port notes:
 *   - Old job called the deprecated shim signing.ePOFipsSigExtSignAFile(); ported to signing(type: 'fips_sig_ext_sign').
 *   - Old job bloated the zip with `dd >> testfile1.zip`, which appends garbage after the zip's central
 *     directory and leaves an invalid zip (the service could fail on the zip, not on size). The filler
 *     is now added as a stored zip entry (zip, else python3 zipfile), so the archive stays valid.
 *   - File count and size are parameters (defaults 20 x 100 MB, as before). The old try/catch only
 *     printed and re-threw; the check now asserts every file came back signed.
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
               description: 'Artifactory path of the base zip.'),
        string(name: 'fileCount', defaultValue: '20', description: 'Number of large files signed in one call.'),
        string(name: 'fileSizeMb', defaultValue: '100', description: 'Approximate size of each file in MB.'),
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
        job: 'Feature_LargeFiles',
        purpose: "signing() streams a multi-GB batch of large files through the signing service without timing out.",
        checks: [
            ['SIGN-248', 'fips_sig_ext_sign signs a batch of large files without timing out'],
        ],
    )

    String input = ''
    prebuild() {
        String artifact = params.inputArtifact ?: 'isecg-test-appbuild-local/epoExtSigning/testfile1.zip'
        input = artifact.tokenize('/').last()
        buildProfile.addArtifactory([root: artifact.substring(0, artifact.lastIndexOf('/') + 1), files: [input]])
        reg.require(fileExists(input), "${input} was not downloaded from Artifactory")
        int mb = (params.fileSizeMb ?: '100').toInteger()
        sh(label: "build a ${mb} MB zip", script: """
            head -c ${mb}M /dev/urandom > filler.bin
            cp -f '${input}' large_base.zip
            if command -v zip >/dev/null 2>&1; then
                zip -q -0 large_base.zip filler.bin
            else
                python3 -c "import zipfile; z = zipfile.ZipFile('large_base.zip', 'a'); z.write('filler.bin'); z.close()"
            fi
            rm -f filler.bin
            ls -l large_base.zip
        """)
    }

    reg.check('SIGN-248', 'fips_sig_ext_sign signs a batch of large files without timing out') {
        int count = (params.fileCount ?: '20').toInteger()
        List files = []
        for (int i = 1; i <= count; i++) {
            files << "large_${i}.zip".toString()
        }
        makeCopies('large_base.zip', files)
        long t0 = System.currentTimeMillis()
        signAndAssert(reg, files, [type: 'fips_sig_ext_sign', configuration: 'CURRENT'])
        log.info("Signed ${count} large files in ${(System.currentTimeMillis() - t0).intdiv(1000)} s")
    }

    reg.finish()
}
