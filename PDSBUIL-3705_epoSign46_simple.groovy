/* ----------------------------------------------------------------------------
 *  PDSBUIL-3705 — fix verification (is the bug fixed?)
 *
 *  Re-sign scenario (the ticket's failing case):
 *    epo_sign_46.zip already contains a signed PkgCatalog.z AND a fresh
 *    PkgCatalog.xml -> exactly "a prior .z present, a fresh .xml alongside it".
 *  Call epoSign46 on it, then check the source PkgCatalog.xml:
 *
 *    FIXED     = PkgCatalog.xml removed after signing (only PkgCatalog.z remains)
 *    NOT FIXED = PkgCatalog.xml left behind
 *
 *  Runs the exact call HostAV makes (hostav.groovy:830). rhel81_latest;
 *  epoSign46 offloads to the signing service. QA only.
 * --------------------------------------------------------------------------*/

buildProfile = new org.mcafee.orbitbuild()

env.DEBUGLEVEL       = '4'
env.EMAIL_ON_STARTED = true
env.BUILDVERSION     = '1.0.0'
env.ORBIT_TEST_JOB   = 'true'

buildnode('rhel81_latest') {

    buildProfile.addArtifactory([
        files : ['epo_sign_46.zip'],
        root  : 'isecg-test-appbuild-local/sign_testfiles/xmlsign/'
    ])

    packaging() {
        sh 'rm -rf pkg && mkdir pkg && unzip -o epo_sign_46.zip -d pkg'

        dir('pkg') {
            echo '[re-sign] before sign (expect BOTH PkgCatalog.z and a fresh PkgCatalog.xml present):'
            sh 'ls -la PkgCatalog.* 2>/dev/null || true'

            signing.epoSign46([signType: 'autopackage', fileToEncrypt: '.xml',
                               xmlName: 'PkgCatalog.xml', licenseType: 'LICENSED'])

            boolean zPresent = fileExists('PkgCatalog.z')
            boolean xmlLeft  = fileExists('PkgCatalog.xml') 

            echo '[re-sign] after sign:'
            sh 'ls -la PkgCatalog.* 2>/dev/null || true'

            echo '================ PDSBUIL-3705 fix check ================'
            echo "PkgCatalog.z present : ${zPresent}"
            echo "PkgCatalog.xml left  : ${xmlLeft}    (fixed = false)"
            echo '======================================================='

            if (!zPresent) {
                error('Signing did not produce PkgCatalog.z — cannot assess the fix.')
            }
            if (xmlLeft) {
                error('NOT FIXED — epoSign46 left PkgCatalog.xml behind on a re-sign (PkgCatalog.z already present). PDSBUIL-3705 is still open.')
            }
            echo 'FIXED — epoSign46 removed the source PkgCatalog.xml on a re-sign. PDSBUIL-3705 is resolved.'
        }
    }
}
