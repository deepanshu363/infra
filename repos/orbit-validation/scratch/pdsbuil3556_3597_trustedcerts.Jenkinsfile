/* ----------------------------------------------------------------------------
 *  PDSBUIL-3556 (trustedCerts.embed) + PDSBUIL-3597 (trustedCerts.postsign)
 *  QA validation of pipeline-common PR #773 (first in Pipeline-common-2.42.0)
 *  + orbit-pypeline PR #228 (`trustedcerts embed|postsign`).
 *
 *  Scenario ids S1..S14 mirror the dev's test list in PR #773. X1/X2 are extra.
 *
 *    S1  embed, no certCredentialId          -> rejected (assert)
 *    S2  embed + validate, vault cert         -> OK
 *    S3  embed, pinned trustedCertsPath       -> OK
 *    S4  embed, multiple .exe in one call     -> OK
 *    S5  embed -> sign sha2 PRERELEASE (4C507) -> postsign  -> OK   (full E2E)
 *    S6  embed non-.exe                       -> rejected (assert)
 *    S7  embed, unknown credential id         -> CredentialNotFound
 *    S8  embed, bad trustedCertsPath          -> rejected (Artifactory 404)
 *    S9  embed, bad sdkPath                   -> rejected (Artifactory 404)
 *    S10 embed, cert NOT in mini-certs list   -> rejected (MCV exit 1)  [optional 2nd cred]
 *    S11 postsign non-.exe                    -> rejected (assert)
 *    S12 postsign, no files                   -> rejected (ArgumentHandler)
 *    S13 postsign on an unsigned .exe         -> rejected
 *    S14 postsign, bad sdkPath                -> rejected (Artifactory 404)
 *    X1  sign (no embed) -> postsign          -> rejected (no MFEMINICERTS)
 *    X2  embed -> sign sha2 CURRENT (792C9) -> postsign
 *                                             -> rejected: real signer NOT in list
 *        (the exact failure of dev run #8 - here it is the EXPECTED outcome,
 *         proving the PDSBUIL-3597 gate catches an unauthorised signer)
 *
 *  Certificates (QA Radar signing config, sha2):
 *    PRERELEASE -> Musarubra_4C507  = the cert in TRUSTEDCERTS_21.9.0/b74 list
 *    CURRENT    -> Musarubra_792C9  = NOT in that list
 *
 *  Inputs (job params if present, else defaults):
 *    CERT_CRED_ID       QA ProTeTo Radar-Vault FILE credential = Musarubra_4c507.pem
 *                       (default 'sample_pem')
 *    BAD_CERT_CRED_ID   optional FILE credential holding a cert NOT in the list
 *                       (e.g. Musarubra_792C9 public cert) - enables S10.
 *
 *  Windows node required (ResourceTool.exe / MiniCertVerify.exe run locally).
 *  Run by REPLAY on QA - never push to orbit-validation.
 * --------------------------------------------------------------------------*/

buildProfile = new org.mcafee.orbitbuild()

env.DEBUGLEVEL       = '4'
env.EMAIL_ON_STARTED = true
env.BUILDVERSION     = '1.0.0'
env.ORBIT_TEST_JOB   = 'true'

String NODE_LABEL       = (params?.nodeLabel && params.nodeLabel != 'w2k16_latest') ? params.nodeLabel : 'w2k22-csi-orbit'
String CERT_CRED_ID     = params?.CERT_CRED_ID ?: 'sample_pem'
String BAD_CERT_CRED_ID = params?.BAD_CERT_CRED_ID ?: ''

String SIGN_CFG_IN_LIST     = 'PRERELEASE'   // -> Musarubra_4C507 (in list)
String SIGN_CFG_NOT_IN_LIST = 'CURRENT'      // -> Musarubra_792C9 (not in list)

String DEFAULT_TC_PATH = 'TRUSTEDCERTS_21.9.0/b74/TRUSTEDCERTS_Object.zip'
String BOGUS_TC_PATH   = 'TRUSTEDCERTS_21.9.0/bDOESNOTEXIST/TRUSTEDCERTS_Object.zip'
String BOGUS_SDK_PATH  = 'SYSCORE_27.2.0/bDOESNOTEXIST/SysCore SDK.27.2.0.zip'

// orbit-pypeline failures (Artifactory 404, MiniCertVerify non-zero) reach
// Groovy only as a bat failure.
String PYPELINE_ERR = 'script returned exit code 1'
String CRED_ERR     = 'Could not find credentials'

def results = [:]   // insertion-ordered

// expectErr == null -> body must succeed.
// expectErr != null -> body must throw an error containing expectErr.
// An EXPECTED error is matched first (so S7 can expect the credential error);
// any other credential error is BLOCKED - the logic under test never ran.
def check = { String id, String expectErr, Closure body ->
    try {
        body()
        results[id] = expectErr ? 'FAIL (succeeded, expected an error)' : 'PASS'
    } catch (Throwable t) {
        String full = "${t.class.simpleName}: ${t.message}"
        String msg  = full.take(300)
        if (expectErr && full.contains(expectErr)) {
            results[id] = "PASS (rejected as expected -> ${msg})"
        } else if (full.contains(CRED_ERR) || full.contains('CredentialNotFound')) {
            results[id] = "BLOCKED (credential missing - logic under test never reached: ${msg})"
        } else if (expectErr) {
            results[id] = "FAIL (wrong error, wanted '${expectErr}': ${msg})"
        } else {
            results[id] = "FAIL (${msg})"
        }
    }
    echo "[${id}] ${results[id]}"
}

buildnode(NODE_LABEL) {

    buildProfile.addArtifactory([
        files : ['test.exe', 'test.dll'],
        root  : 'isecg-test-appbuild-local/sign_testfiles/digitalsign/',
    ])

    packaging() {
        echo "node=${NODE_LABEL} CERT_CRED_ID=${CERT_CRED_ID} BAD_CERT_CRED_ID=${BAD_CERT_CRED_ID ?: '(unset)'}"

        // Fresh copy per case so cases cannot contaminate each other.
        ['s2', 's3', 's4a', 's4b', 's5', 's8', 's9', 's10', 's13', 'x1', 'x2'].each { n ->
            bat "copy /Y test.exe ${n}.exe >NUL"
        }

        // ---------------- embed: argument guards ----------------
        check('S1  embed no certCredentialId', 'certCredentialId is required') {
            trustedCerts.embed(files: ['s2.exe'])
        }
        check('S6  embed non-.exe', 'is not a .exe') {
            trustedCerts.embed(files: ['test.dll'], certCredentialId: CERT_CRED_ID)
        }
        check('S7  embed unknown credential id', CRED_ERR) {
            trustedCerts.embed(files: ['s2.exe'], certCredentialId: 'pdsval_no_such_cred_3556')
        }

        // ---------------- embed: happy paths ----------------
        check('S2  embed + validate (vault cert)', null) {
            trustedCerts.embed(files: ['s2.exe'], certCredentialId: CERT_CRED_ID)
        }
        check('S3  embed pinned trustedCertsPath', null) {
            trustedCerts.embed(files: ['s3.exe'], certCredentialId: CERT_CRED_ID,
                               trustedCertsPath: DEFAULT_TC_PATH)
        }
        check('S4  embed multiple .exe', null) {
            trustedCerts.embed(files: ['s4a.exe', 's4b.exe'], certCredentialId: CERT_CRED_ID)
        }
        check('S5  embed -> sign PRERELEASE -> postsign', null) {
            trustedCerts.embed(files: ['s5.exe'], certCredentialId: CERT_CRED_ID)
            signing(files: ['s5.exe'], type: 'sha2', configuration: SIGN_CFG_IN_LIST)
            trustedCerts.postsign(files: ['s5.exe'])
        }

        // ---------------- embed: negative ----------------
        check('S8  embed bad trustedCertsPath', PYPELINE_ERR) {
            trustedCerts.embed(files: ['s8.exe'], certCredentialId: CERT_CRED_ID,
                               trustedCertsPath: BOGUS_TC_PATH)
        }
        check('S9  embed bad sdkPath', PYPELINE_ERR) {
            trustedCerts.embed(files: ['s9.exe'], certCredentialId: CERT_CRED_ID,
                               sdkPath: BOGUS_SDK_PATH)
        }
        if (BAD_CERT_CRED_ID) {
            check('S10 embed cert NOT in list', PYPELINE_ERR) {
                trustedCerts.embed(files: ['s10.exe'], certCredentialId: BAD_CERT_CRED_ID)
            }
        } else {
            results['S10 embed cert NOT in list'] = 'SKIPPED (BAD_CERT_CRED_ID not set)'
            echo "[S10] ${results['S10 embed cert NOT in list']}"
        }

        // ---------------- postsign ----------------
        check('S11 postsign non-.exe', 'is not a .exe') {
            trustedCerts.postsign(files: ['test.dll'])
        }
        // ArgumentHandler rejects an empty list before trustedCerts' own assert.
        check('S12 postsign no files', 'Failed to parse arguments') {
            trustedCerts.postsign(files: [])
        }
        check('S13 postsign unsigned .exe', PYPELINE_ERR) {
            // embed must SUCCEED; only the gate may fail (cred error -> BLOCKED).
            trustedCerts.embed(files: ['s13.exe'], certCredentialId: CERT_CRED_ID)
            echo '[S13] embed OK, now gating the UNSIGNED exe'
            trustedCerts.postsign(files: ['s13.exe'])
        }
        check('S14 postsign bad sdkPath', PYPELINE_ERR) {
            trustedCerts.postsign(files: ['test.exe'], sdkPath: BOGUS_SDK_PATH)
        }
        check('X1  sign (no embed) -> postsign', PYPELINE_ERR) {
            signing(files: ['x1.exe'], type: 'sha2', configuration: SIGN_CFG_IN_LIST)
            trustedCerts.postsign(files: ['x1.exe'])
        }
        check('X2  embed -> sign CURRENT -> postsign', PYPELINE_ERR) {
            // embed + sign must SUCCEED; only the gate may fail.
            trustedCerts.embed(files: ['x2.exe'], certCredentialId: CERT_CRED_ID)
            signing(files: ['x2.exe'], type: 'sha2', configuration: SIGN_CFG_NOT_IN_LIST)
            echo '[X2] embed + CURRENT sign OK, now gating (signer expected NOT in list)'
            trustedCerts.postsign(files: ['x2.exe'])
        }

        // ---------------- evidence ----------------
        bat(returnStatus: true, script: 'powershell -NoProfile -Command "foreach ($f in \'s5.exe\',\'x1.exe\',\'x2.exe\') { if (Test-Path $f) { $s = Get-AuthenticodeSignature $f; Write-Output (\'{0}: {1} | {2} | thumb={3}\' -f $f, $s.Status, $s.SignerCertificate.Subject, $s.SignerCertificate.Thumbprint) } }"')
        archiveArtifacts artifacts: 's5.exe,s4a.exe,s4b.exe,x1.exe,x2.exe', allowEmptyArchive: true

        echo '================ PDSBUIL-3556 / 3597 SUMMARY ================'
        results.each { k, v -> echo String.format('%-40s %s', k, v) }
        int failed  = results.count { k, v -> v.startsWith('FAIL') }
        int blocked = results.count { k, v -> v.startsWith('BLOCKED') }
        int skipped = results.count { k, v -> v.startsWith('SKIPPED') }
        int passed  = results.size() - failed - blocked - skipped
        echo "=== ${passed} passed, ${failed} failed, ${blocked} blocked, ${skipped} skipped (of ${results.size()}) ==="
        if (failed || blocked) {
            error("trustedCerts: ${failed} failed, ${blocked} blocked - see summary above")
        }
    }
}
