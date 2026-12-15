/*
 * Signing/TrustedCerts - trustedCerts.embed injects the MFEMINICERTS mini trusted-certs list into .exe files and trustedCerts.postsign gates the signed result.
 *
 * Checks: catalog/Signing.yaml (SIGN-238..SIGN-247).
 * Ported from: new (scenarios from orbit-validation scratch/pdsbuil3556_3597_trustedcerts.Jenkinsfile, PDSBUIL-3556/3597).
 * Port notes:
 *   - New job for pipeline-common 2.42.0 trustedCerts (PDSBUIL-3556 embed, PDSBUIL-3597 postsign gate).
 *   - Negative checks require the specific expected error, so a missing credential FAILS rather than
 *     passing for the wrong reason (the dev harness accepted any error).
 *   - Needs Windows: runs on w2k22-csi-orbit, not rhel81_latest.
 *   - PREREQ: Radar-vault Secret-file credential 'sample_pem' (= Musarubra_4c507.pem) must exist under the
 *     OrbitRegression product (it was created under ProTeTo on 2026-12-07).
 *   - RISK: if pipeline-common marks currentBuild FAILURE before re-throwing in postsign, the expected-
 *     failure checks still PASS but the build result is already red. Confirm on the first QA run.
 */

// ---- Standard OrbitRegression header (keep identical in every job) ------------------------
properties([
    buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '10')),
    parameters([
        string(name: 'buildNodeLabel', defaultValue: 'w2k22-csi-orbit',
               description: 'Orbit build node label (Windows: ResourceTool.exe / MiniCertVerify.exe run locally; w2k22-csi-orbit provisions on QA).'),
        string(name: 'releaseVersion', defaultValue: '0.0.1',
               description: 'Orbit release under test (e.g. 4.25.0). Becomes BUILDVERSION / Radar ComponentVersion.'),
        choice(name: 'debugLevel', choices: ['4', '3', '2', '1', '5'],
               description: 'pipeline-common log level (4 = debug).'),
        booleanParam(name: 'keepFailedNode', defaultValue: false,
                     description: 'Keep the build node alive if the build fails (for debugging).'),
        booleanParam(name: 'postToRadar', defaultValue: true,
                     description: "Post this build's check results to its Radar Test tab."),
        // ---- job-specific parameters (always with a working default) ----
        string(name: 'certCredentialId', defaultValue: 'sample_pem',
               description: 'Radar-vault Secret-file credential holding the public cert that IS in the mini-certs list (Musarubra_4C507).'),
        string(name: 'inListSignConfig', defaultValue: 'PRERELEASE',
               description: 'sha2 signing configuration whose cert is in the mini-certs list (QA: PRERELEASE = Musarubra_4C507).'),
        string(name: 'notInListSignConfig', defaultValue: 'CURRENT',
               description: 'sha2 signing configuration whose cert is NOT in the list (QA: CURRENT = Musarubra_792C9).'),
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

final String PYPELINE_ERR = 'script returned exit code'   // pypeline failures surface as a bat failure

// Runs body and fails the check unless it throws an error whose text contains `expected`.
def expectFailure(def reg, String expected, Closure body) {
    String msg = null
    try {
        body()
    } catch (org.jenkinsci.plugins.workflow.steps.FlowInterruptedException e) {
        throw e
    } catch (Throwable t) {
        msg = "${t.getClass().getSimpleName()}: ${t.getMessage()}".toString()
    }
    reg.require(msg != null, "expected a failure containing '${expected}', but the step succeeded")
    reg.require(msg.contains(expected), "failed for the wrong reason (wanted '${expected}'): ${msg.take(200)}")
    log.info("Rejected as expected: ${msg.take(200)}")
}

buildnode(params.buildNodeLabel ?: 'w2k22-csi-orbit') {
    def reg = loadRegressionLib()
    reg.init(
        component: 'Signing',
        job: 'TrustedCerts',
        purpose: "trustedCerts.embed injects the MFEMINICERTS mini trusted-certs list into .exe files and trustedCerts.postsign gates the signed result.",
        checks: [
            ['SIGN-238', 'embed without certcredentialid is rejected'],
            ['SIGN-239', 'embed rejects a non-.exe file'],
            ['SIGN-240', 'embed validates the vault cert and injects the mini-certs list into an exe'],
            ['SIGN-241', 'embed handles several exe files in one call'],
            ['SIGN-242', 'embed, sign with an in-list cert, then postsign passes'],
            ['SIGN-243', 'postsign rejects a signed exe that was never embedded'],
            ['SIGN-244', 'postsign rejects an exe signed by a cert that is not in the list'],
            ['SIGN-245', 'postsign rejects an unsigned exe'],
            ['SIGN-246', 'postsign rejects a non-.exe file'],
            ['SIGN-247', 'embed fails when the trusted-certs object does not exist'],
        ],
    )

    String cred = params.certCredentialId ?: 'sample_pem'
    String inList = params.inListSignConfig ?: 'PRERELEASE'
    String notInList = params.notInListSignConfig ?: 'CURRENT'

    prebuild() {
        buildProfile.addArtifactory([files: ['test.exe', 'test.dll'], root: 'isecg-test-appbuild-local/sign_testfiles/digitalsign/'])
        // A fresh copy per check, so checks cannot contaminate each other.
        bat('for %%n in (guard embed multi_a multi_b e2e nolist badsigner unsigned badpath) do copy /Y test.exe %%n.exe >NUL')
    }

    reg.check('SIGN-238', 'embed without certcredentialid is rejected') {
        expectFailure(reg, 'certCredentialId is required') {
            trustedCerts.embed(files: ['guard.exe'])
        }
    }

    reg.check('SIGN-239', 'embed rejects a non-.exe file') {
        expectFailure(reg, 'is not a .exe') {
            trustedCerts.embed(files: ['test.dll'], certCredentialId: cred)
        }
    }

    reg.check('SIGN-240', 'embed validates the vault cert and injects the mini-certs list into an exe') {
        trustedCerts.embed(files: ['embed.exe'], certCredentialId: cred)
    }

    reg.check('SIGN-241', 'embed handles several exe files in one call') {
        trustedCerts.embed(files: ['multi_a.exe', 'multi_b.exe'], certCredentialId: cred)
    }

    reg.check('SIGN-242', 'embed, sign with an in-list cert, then postsign passes') {
        trustedCerts.embed(files: ['e2e.exe'], certCredentialId: cred)
        signing(type: 'sha2', configuration: inList, files: ['e2e.exe'])
        trustedCerts.postsign(files: ['e2e.exe'])
        archiveArtifacts(artifacts: 'e2e.exe')
    }

    reg.check('SIGN-243', 'postsign rejects a signed exe that was never embedded') {
        signing(type: 'sha2', configuration: inList, files: ['nolist.exe'])
        expectFailure(reg, PYPELINE_ERR) {
            trustedCerts.postsign(files: ['nolist.exe'])
        }
    }

    reg.check('SIGN-244', 'postsign rejects an exe signed by a cert that is not in the list') {
        trustedCerts.embed(files: ['badsigner.exe'], certCredentialId: cred)
        signing(type: 'sha2', configuration: notInList, files: ['badsigner.exe'])
        expectFailure(reg, PYPELINE_ERR) {
            trustedCerts.postsign(files: ['badsigner.exe'])
        }
    }

    reg.check('SIGN-245', 'postsign rejects an unsigned exe') {
        trustedCerts.embed(files: ['unsigned.exe'], certCredentialId: cred)
        expectFailure(reg, PYPELINE_ERR) {
            trustedCerts.postsign(files: ['unsigned.exe'])
        }
    }

    reg.check('SIGN-246', 'postsign rejects a non-.exe file') {
        expectFailure(reg, 'is not a .exe') {
            trustedCerts.postsign(files: ['test.dll'])
        }
    }

    reg.check('SIGN-247', 'embed fails when the trusted-certs object does not exist') {
        expectFailure(reg, PYPELINE_ERR) {
            trustedCerts.embed(files: ['badpath.exe'], certCredentialId: cred,
                               trustedCertsPath: 'TRUSTEDCERTS_21.9.0/bDOESNOTEXIST/TRUSTEDCERTS_Object.zip')
        }
    }

    reg.finish()
}
