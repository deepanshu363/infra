/* ----------------------------------------------------------------------------
 *  PDSX-383 — sign SafariApp.app (incl. the new SafariWebExtension.appex) via the
 *  Orbit signing service, archive the signed bundle, then notarize it.
 *
 *  The signing service does all the internal work (untar, walk, sign the app +
 *  its appex with their registered entitlements). This job just:
 *      1. sign   -> signing(type:'mac_osx_bin_sign')
 *      2. archive the signed bundle
 *      3. notarize -> signing.notarizeFiles()
 *
 *  Input: trellix-utilities/orbit-validation @ master
 *         trellix_osx_sign/codesign/SafariApp.app.zip
 * --------------------------------------------------------------------------*/

buildProfile = new org.mcafee.orbitbuild()

env.BUILDVERSION       = "0.0.1"
env.EMAILONLYONFAILURE = 'true'
env.ORBIT_TEST_JOB     = 'true'
env.skipECM            = true

properties([
    parameters([
        string(defaultValue: 'mlos3_latest', description: 'Build Node Label', name: 'buildNodeLabel'),
        choice(choices: ['4', '3', '2', '1', '0'].join("\n"), description: 'Debug Level', name: 'debuglevel'),
        booleanParam(defaultValue: true, description: 'Trigger Notarization Job after signing', name: 'triggerAutomatedNotarization'),
        string(defaultValue: '', description: 'The JSON payload sent via a POST request by the GitHub Web Hook', name: 'payload')
    ])
])
env.DEBUGLEVEL = params.debuglevel

def SRC_DIR      = 'trellix_osx_sign/codesign'
def signedZipRel = null

buildnode(params.buildNodeLabel) {

    prebuild() {
        buildProfile.addGIT([
            instance: "trellix",
            project : "/trellix-utilities/orbit-validation",
            branch  : "master"
        ])
    }

    // 1. Sign the whole bundle via the Orbit signing service, then 2. archive it.
    prepackage() {
        dir("${env.WORKSPACE}/${SRC_DIR}") {
            sh """
                set -eux
                rm -rf SafariApp.app SafariApp.app.tar.gz signed
                unzip -oq SafariApp.app.zip
                tar -czf SafariApp.app.tar.gz SafariApp.app
            """

            signing(type: 'mac_osx_bin_sign', configuration: 'CURRENT', customCert: 'fireeye', files: ['SafariApp.app.tar.gz'])

            // Repackage the signed bundle as a .zip (notarize needs .zip; keep the
            // basename == inner .app dir so the downstream stapler can find it).
            sh """
                set -eux
                mkdir signed
                tar -xzf SafariApp.app.tar.gz -C signed
                rm -f SafariApp.app.zip
                ( cd signed && zip -qry ../SafariApp.app.zip SafariApp.app )
            """

            archiveArtifacts artifacts: 'SafariApp.app.zip', fingerprint: true
            signedZipRel = "${SRC_DIR}/SafariApp.app.zip"
        }
    }

    // 3. Send the signed bundle for notarization.
    delivery() {
        if (params.triggerAutomatedNotarization) {
            log.info("Notarizing: ${signedZipRel}")
            signing.notarizeFiles([files: signedZipRel, mailDL: "deepanshu.aggarwal@trellix.com"], true)
        }
    }
}
