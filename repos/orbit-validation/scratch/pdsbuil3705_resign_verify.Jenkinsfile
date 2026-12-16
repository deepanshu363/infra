/* ----------------------------------------------------------------------------
 *  PDSBUIL-3705 - fix verification suite (is the source PkgCatalog.xml removed?)
 *
 *  Requirement under test:
 *    After epoSign46() signs the catalog, the source PkgCatalog.xml MUST NOT be
 *    left behind on the build node - only the signed PkgCatalog.z should remain.
 *
 *  What the real product does (verified against source, do NOT re-implement here):
 *    - HostAV calls it at ENS-QA/hostAV.groovy:649  ->  fileToEncrypt:'.mcs'
 *    - On a Linux node (isUnix), epoSign46 (pipeline-common vars/signing.groovy)
 *        1. stash '**'  (RELATIVE to the current dir())          [line 385]
 *        2. offload to the Windows signer, build PkgCatalog.z    [lines 386-435]
 *        3. unstash the signed files back                        [line 436]
 *        4. remove the source xml:                               [lines 438-439]
 *               if (fileExists(xmlName)) utils.silentCmd("rm ${xmlName}")
 *      Step 4 is the exact behaviour PDSBUIL-3705 is about.
 *
 *  Because step 1 stashes RELATIVE to dir(), the only supported call shape is
 *      dir(<catalog-dir>) { signing.epoSign46(xmlName:'PkgCatalog.xml') }
 *  i.e. a BARE xmlName. So we exercise "complex subdirectory names" by varying
 *  the dir() path itself (deep nesting, spaces, parens, dots, mixed case, long
 *  names) while keeping xmlName bare - and assert the xml is gone in every case,
 *  for both a fresh sign and the ticket's re-sign (a prior .z already present).
 *
 *  Verdict per case:
 *    FIXED     = PkgCatalog.xml removed, PkgCatalog.z present
 *    NOT FIXED = PkgCatalog.xml left behind
 *    ERROR     = no PkgCatalog.z produced (cannot assess the fix)
 *
 *  !! WHICH epoSign46 RUNS decides whether this suite can PASS at all !!
 *    There are TWO epoSign46 implementations, and they differ on the exact
 *    behaviour under test:
 *      (A) OLD (local development signing.groovy): stash '**' -> Windows node ->
 *          eposignse, and it DELETES the source xml itself -
 *              Linux outer : rm ${xmlName}    (~signing.groovy:439, UNQUOTED)
 *              Windows     : del ${xmlName}   (~signing.groovy:528, UNQUOTED)
 *          PDSBUIL-3705 (the .xml-left-behind bug + its fix) lives HERE.
 *      (B) DEPLOYED on QA (pipeline-common 2.39.0): SERVICE-based - zips the
 *          workspace, calls the centralized AWS signing service, and merges the
 *          result back with `7za x` (OVERLAY, never deletes). Empirically it
 *          NEVER removes the source PkgCatalog.xml, fresh OR re-sign
 *          (amazon_linux2 #8, BuildRecord 2109216, 2026-09-09).
 *    => On stock QA 2.39.0 this suite will report NOT FIXED for EVERY case, and
 *       that is the runtime, not a suite defect. Only run it where a pipeline-
 *       common that CONTAINS the fix is loaded (check the build's
 *       `Loading library orbit@Pipeline-common-<ver>` line first).
 *
 *  Why xmlName stays BARE (do not "improve" it to a subdir path):
 *    On (A) the two removal commands are UNQUOTED, so an xmlName with spaces
 *    would split into two args and miss. We keep xmlName as the fixed ePO
 *    convention 'PkgCatalog.xml' and push ALL awkwardness into the dir() path
 *    (Jenkins handles that correctly) - exactly how real ePO packaging works
 *    (fixed catalog name, product subdir) and the only shape that survives
 *    (A)'s stash-relative / root-staged .z round-trip. 'sub dir/PkgCatalog.xml'
 *    would fail on the .z copy long before removal, so it cannot test this.
 *
 *  rhel81_latest; epoSign46 offloads to the signing service. QA only.
 * --------------------------------------------------------------------------*/

buildProfile = new org.mcafee.orbitbuild()

env.DEBUGLEVEL       = '4'
env.EMAIL_ON_STARTED = true
env.BUILDVERSION     = '1.0.0'
env.ORBIT_TEST_JOB   = 'true'

// --- Test matrix: awkward directory names x sign-state -----------------------
// resign=false : fresh sign (only PkgCatalog.xml present going in)
// resign=true  : re-sign     (a prior PkgCatalog.z sits next to a fresh .xml)  <- ticket case
def CASES = [
    [dir: 'flat',
     resign: false, desc: 'baseline flat dir, fresh sign (sanity)'],

    [dir: 'Level One/Level Two (final)/v1.2.3-rc.4',
     resign: true,  desc: 'deep nesting + spaces + parens + dots + hyphen, re-sign'],

    [dir: 'a b c/d.e.f/g (h) i/deep nest here',
     resign: true,  desc: 'kitchen-sink deeply nested path, re-sign'],

    [dir: 'MixedCase And Spaces',
     resign: false, desc: 'mixed case + spaces, fresh sign'],

    [dir: 'really_long_directory_name_with_underscores_and-hyphens.and.dots.v2026.09.23',
     resign: true,  desc: 'very long name + hyphens + dots, re-sign'],

    [dir: 'spaces   multiple',
     resign: false, desc: 'multiple consecutive spaces, fresh sign'],
]

buildnode('rhel81_latest') {

    buildProfile.addArtifactory([
        files : ['epo_sign_46.zip'],
        root  : 'isecg-test-appbuild-local/sign_testfiles/xmlsign/'
    ])

    packaging() {

        // --- Stage the real, valid catalog once --------------------------------
        // The signing service rejects invalid catalogs (0x80004005 - see
        // eposign46_service_flow), so every case must sign a genuine catalog.
        sh 'rm -rf _src && mkdir _src && unzip -o epo_sign_46.zip -d _src'
        echo '[stage] fixture contents:'
        sh 'find _src -type f | sort'

        String catXml = sh(script: "find _src -name PkgCatalog.xml | head -1", returnStdout: true).trim()
        if (!catXml) {
            error('epo_sign_46.zip contains no PkgCatalog.xml - cannot run the suite.')
        }
        String catRoot = sh(script: "dirname '${catXml}'", returnStdout: true).trim()
        echo "[stage] catalog root = ${catRoot}"

        // Mirror HostAV: encrypt the .mcs data files. If the fixture has none,
        // seed a dummy so the signer's "copy *.mcs" / "/autopackage .mcs" step
        // has a target and the mechanics still exercise end-to-end.
        String mcsCount = sh(script: "find '${catRoot}' -name '*.mcs' | wc -l", returnStdout: true).trim()
        String ENCRYPT_EXT = '.mcs'
        if (mcsCount == '0') {
            echo "[stage] WARN: no .mcs in fixture - seeding dummy.mcs so the .mcs path is exercised."
            sh "printf 'dummy-payload' > '${catRoot}/dummy.mcs'"
        } else {
            echo "[stage] found ${mcsCount} .mcs file(s) in fixture."
        }

        Map signArgs = [signType: 'autopackage', fileToEncrypt: ENCRYPT_EXT,
                        xmlName: 'PkgCatalog.xml', licenseType: 'LICENSED']

        // --- Produce ONE canonical signed .z to reuse as the "prior .z" --------
        // The re-sign cases need a genuine prior PkgCatalog.z sitting next to a
        // fresh .xml. Rather than pay an offloaded signing-node round-trip per
        // re-sign case, sign the pristine fixture once here and copy the result.
        String seedZ = "${pwd()}/_seed/PkgCatalog.z"
        sh "rm -rf _seed && mkdir -p _seed && cp -a '${catRoot}/.' _seed/"
        dir('_seed') {
            echo '[seed] producing the canonical prior PkgCatalog.z (one-time sign)...'
            signing.epoSign46(signArgs)
        }
        if (!fileExists(seedZ)) {
            error('Could not produce a seed PkgCatalog.z - signing service issue ' +
                  '(invalid catalog => 0x80004005; see eposign46_service_flow). ' +
                  'Cannot run the re-sign cases.')
        }
        echo "[seed] canonical prior .z ready at ${seedZ}"

        def results = []

        // --- Run every case -----------------------------------------------------
        for (int i = 0; i < CASES.size(); i++) {
            Map tc        = CASES[i]
            String root   = "case_${i}"
            String work   = "${root}/${tc.dir}"   // the complex-named catalog dir
            String decoy  = "${work}/extra dir (data)/nested one/keep me.txt"

            echo "\n########## CASE ${i}: ${tc.desc} ##########"
            echo "work dir : ${work}"
            echo "resign   : ${tc.resign}"

            // Fresh, self-contained catalog dir with the awkward path.
            sh "rm -rf '${root}'"
            sh "mkdir -p '${work}'"
            sh "cp -a '${catRoot}/.' '${work}/'"          // full catalog (xml + data)
            sh "rm -f '${work}/PkgCatalog.z'"             // start from a clean state
            // A complex-named decoy tree that must survive the stash/unstash round-trip.
            sh "mkdir -p '${work}/extra dir (data)/nested one'"
            sh "printf keep > '${decoy}'"

            // Re-sign scenario (the ticket case): drop the real canonical prior
            // .z next to the still-pristine .xml. The xml was never touched (we
            // only copied the fixture + rm'd any .z above), so no restore needed.
            if (tc.resign) {
                sh "cp -a '${seedZ}' '${work}/PkgCatalog.z'"   // a real prior signed .z
                echo '[seed] re-sign state ready (prior PkgCatalog.z + fresh PkgCatalog.xml).'
            }

            boolean zPresent   = false
            boolean xmlLeft    = true
            boolean decoyKept  = false

            // --- The measured sign -------------------------------------------------
            dir(work) {
                echo '[before] PkgCatalog.* :'
                sh 'ls -la PkgCatalog.* 2>/dev/null || true'

                signing.epoSign46(signArgs)

                echo '[after] PkgCatalog.* :'
                sh 'ls -la PkgCatalog.* 2>/dev/null || true'

                zPresent  = fileExists('PkgCatalog.z')
                xmlLeft   = fileExists('PkgCatalog.xml')
                decoyKept = fileExists('extra dir (data)/nested one/keep me.txt')
            }

            String verdict
            if (!zPresent) {
                verdict = 'ERROR(no .z)'
            } else if (xmlLeft) {
                verdict = 'NOT FIXED'
            } else {
                verdict = 'FIXED'
            }

            echo '---------------- case result ----------------'
            echo "PkgCatalog.z present : ${zPresent}"
            echo "PkgCatalog.xml left  : ${xmlLeft}    (fixed = false)"
            echo "decoy tree survived  : ${decoyKept}"
            echo "verdict              : ${verdict}"
            echo '---------------------------------------------'

            results << [idx: i, desc: tc.desc, dir: tc.dir, resign: tc.resign,
                        zPresent: zPresent, xmlLeft: xmlLeft, decoyKept: decoyKept,
                        verdict: verdict]
        }

        // --- Summary ------------------------------------------------------------
        echo '\n================ PDSBUIL-3705 suite summary ================'
        boolean anyBad     = false
        boolean anyDecoy   = false
        for (int i = 0; i < results.size(); i++) {
            def r = results[i]
            echo String.format('case %-2d  resign=%-5s  z=%-5s  xmlLeft=%-5s  %-11s  %s',
                    r.idx, r.resign.toString(), r.zPresent.toString(),
                    r.xmlLeft.toString(), r.verdict, r.desc)
            if (r.verdict != 'FIXED') anyBad = true
            if (!r.decoyKept)         anyDecoy = true
        }
        echo '==========================================================='

        if (anyDecoy) {
            echo 'WARN: a complex-named decoy tree did not survive stash/unstash (secondary check).'
        }
        if (anyBad) {
            error('PDSBUIL-3705 NOT fully fixed - at least one case left PkgCatalog.xml ' +
                  'behind (or produced no .z). See the summary above.')
        }
        echo 'ALL CASES FIXED - epoSign46 removed the source PkgCatalog.xml in every ' +
             'scenario (fresh + re-sign, across complex directory names). PDSBUIL-3705 resolved.'
    }
}
