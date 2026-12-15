/*
 * Signing/Linux_Kernel - signing(type: 'linux_kernel_sign') appends a module signature to kernel modules
 * passed as relative paths in nested folders, and stays reliable over repeated requests.
 *
 * Checks: catalog/Signing.yaml (SIGN-071..SIGN-072).
 * Ported from: orbit-validation@master:All signings/linuxKernalSign.txt
 * Port notes:
 *   - The old job copied the .ko into tempFolder/folderN/subfolderN 20 times and, inside folderN,
 *     signed 'subfolderN/<ko>' with configuration 'current', asserting nothing. Same layout and calls
 *     here: SIGN-071 is the first request, SIGN-072 the remaining (signingRepeats - 1).
 *   - Added: each signed module must end with the kernel's "~Module signature appended~" marker
 *     (read-only check of the output, no re-implementation of signing).
 *   - utils.silentCmdWithStatus mkdir/cp/"cd ../../" -> sh 'mkdir -p'/cp; the global loop variable
 *     'kofile' and findFiles lookup are replaced by the known path.
 *   - Node label mlos3_latest (broken on QA) -> rhel81_latest; signing is service-side. The unused
 *     node loop and payload/debuglevel params are dropped. println -> echo.
 */

// ---- Standard OrbitRegression header (keep identical in every job) ------------------------
properties([
    buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '10')),
    parameters([
        string(name: 'buildNodeLabel', defaultValue: 'rhel81_latest',
               description: 'Orbit build node label this job runs on (signing is service-side, so Linux is fine).'),
        string(name: 'releaseVersion', defaultValue: '0.0.1',
               description: 'Orbit release under test (e.g. 4.25.0). Becomes BUILDVERSION / Radar ComponentVersion.'),
        choice(name: 'debugLevel', choices: ['4', '3', '2', '1', '5'],
               description: 'pipeline-common log level (4 = debug).'),
        booleanParam(name: 'keepFailedNode', defaultValue: false,
                     description: 'Keep the build node alive if the build fails (for debugging).'),
        booleanParam(name: 'postToRadar', defaultValue: true,
                     description: "Post this build's check results to its Radar Test tab."),
        string(name: 'signingRepeats', defaultValue: '20',
               description: 'Total number of linux_kernel_sign requests (SIGN-071 is the first, SIGN-072 the rest).'),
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

final String KO_ROOT = 'isecg-test-appbuild-local/sign_testfiles/linuxkernelsign/'
final String KO = 'mfe_aac_1007141206.ko'
final String MARKER = '~Module signature appended~'

/** Copies the module to tempFolder/folder<i>/subfolder<i>/, signs it by a path relative to folder<i>, checks the marker. */
void signNested(def reg, String ko, String marker, int i) {
    String folder = "tempFolder/folder${i}"
    String rel = "subfolder${i}/${ko}"
    sh "mkdir -p '${folder}/subfolder${i}' && cp -f '${ko}' '${folder}/${rel}'"
    dir(folder) {
        signing(type: 'linux_kernel_sign', configuration: 'current', files: [rel])
        reg.require(fileExists(rel), "${folder}/${rel} is missing after signing")
        int rc = sh(script: "tail -c ${marker.length()} '${rel}' | grep -qF '${marker}'", returnStatus: true)
        reg.require(rc == 0, "${folder}/${rel} has no '${marker}' trailer: module was not signed")
    }
}

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'Linux_Kernel',
        purpose: "signing(type: 'linux_kernel_sign') appends a module signature to kernel modules in nested folders, repeatedly.",
        checks: [
            ['SIGN-071', 'kernel module in a nested folder is signed with the current certificate'],
            ['SIGN-072', 'repeated kernel module signing requests all succeed'],
        ],
    )

    int repeats = (params.signingRepeats ?: '20') as int

    prebuild() {
        buildProfile.addArtifactory([files: [KO], root: KO_ROOT])
    }

    reg.check('SIGN-071', 'kernel module in a nested folder is signed with the current certificate') {
        signNested(reg, KO, MARKER, 0)
        archiveArtifacts(artifacts: "tempFolder/folder0/subfolder0/${KO}", fingerprint: false)
    }

    reg.check('SIGN-072', 'repeated kernel module signing requests all succeed') {
        if (repeats < 2) {
            return reg.skipped("signingRepeats=${repeats}: no repeated requests")
        }
        for (int i = 1; i < repeats; i++) {
            signNested(reg, KO, MARKER, i)
        }
        echo "${repeats - 1} repeated linux_kernel_sign requests succeeded."
    }

    reg.finish()
}
