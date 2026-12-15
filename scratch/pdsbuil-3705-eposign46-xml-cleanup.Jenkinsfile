/* ----------------------------------------------------------------------------
 *  PDSBUIL-3705 — epoSign46 source-XML cleanup: verification suite
 *
 *  Requirement under test
 *  ----------------------
 *  After epoSign46 signs a package catalog, the SOURCE PkgCatalog.xml must NOT
 *  remain on the build node. Only the signed PkgCatalog.z should survive.
 *
 *  How the cleanup works (rhel81_latest / Linux outer node)
 *  --------------------------------------------------------
 *  On a Linux outer node epoSign46 offloads the actual signing to the Windows
 *  EPO_SIGN_NODE_LABEL via stash/unstash, then deletes the source xml back on
 *  the outer node — pipeline-common/vars/signing.groovy:437-441 :
 *
 *      if (!signType.equals("encrypt"))
 *          if (fileExists(xmlName)) utils.silentCmd("rm ${xmlName}")
 *
 *  `xmlName` is resolved from the arg as-passed (a relative name stays relative,
 *  signing.groovy:366-372) and the delete runs at the CWD of the call site, so
 *  the canonical HostAV pattern is:
 *
 *      dir(<catalogDir>) { signing.epoSign46(xmlName:'PkgCatalog.xml', ...) }   // hostav.groovy:649
 *
 *  Two things about that delete make it worth a real suite rather than one call:
 *    1. It is CWD-relative  -> exercise it across many directory shapes.
 *    2. `rm ${xmlName}` is UNQUOTED -> a path/space could splat and take out
 *       neighbouring files. So we also plant decoy .xml files that MUST survive
 *       (collateral-deletion guard) and add a space-in-xmlName edge case.
 *
 *  Per case we assert:  .z present (signing happened)
 *                   AND  source PkgCatalog.xml gone
 *                   AND  decoys / sibling catalogs untouched.
 *
 *  CORE cases decide the PDSBUIL-3705 verdict (build FAILS if any CORE fails).
 *  EDGE cases are hardening probes (build goes UNSTABLE, not FAILED, if they fail).
 *
 *  rhel81_latest, QA only. Mirrors the exact call HostAV makes; epoSign46
 *  offloads to the signing service internally (do NOT reimplement strip/verify).
 * --------------------------------------------------------------------------*/

buildProfile = new org.mcafee.orbitbuild()

env.DEBUGLEVEL       = '4'
env.EMAIL_ON_STARTED = true
env.BUILDVERSION     = '1.0.0'
env.ORBIT_TEST_JOB   = 'true'

// Encrypt-target extension glob handed to epoSign46 — matches HostAV
// (hostav.groovy:651). The signer treats a bare ".mcs" as a "*.mcs" wildcard.
FILE_TO_ENCRYPT = '.mcs'
// Fixture in Artifactory: a bundle that already contains a signed PkgCatalog.z
// AND a fresh PkgCatalog.xml -> perfect for the ticket's re-sign scenario.
FIXTURE         = 'epo_sign_46.zip'

buildnode('rhel81_latest') {

    buildProfile.addArtifactory([
        files : [FIXTURE],
        root  : 'isecg-test-appbuild-local/sign_testfiles/xmlsign/'
    ])

    // One result map per case: [name, group('CORE'|'EDGE'), ok, detail]
    results = []

    // --- helpers (closures so they capture the bindings above) ----------------

    // Parent path of a relative name ('' when there is no separator).
    parentOf = { String p ->
        String q = p.replace('\\', '/')
        int i = q.lastIndexOf('/')
        return (i < 0) ? '' : q.substring(0, i)
    }

    // Lay the fixture down into <home>. freshSign drops the pre-signed .z so the
    // case exercises a first-time sign; otherwise the fixture .z is kept (re-sign).
    // decoys are extra files planted alongside that must survive the cleanup.
    stageFixture = { String home, boolean freshSign, List decoys ->
        sh(script: """
            set -eu
            mkdir -p '${home}'
            unzip -o '${FIXTURE}' -d '${home}'
        """)
        if (freshSign) {
            sh(script: "set -eu; rm -f '${home}/PkgCatalog.z'")
        }
        for (d in decoys) {
            writeFile file: "${home}/${d}", text: 'DECOY-KEEP-ME'
        }
    }

    // Run one case end to end. Never throws mid-suite — records PASS/FAIL so
    // every case runs and the summary is complete.
    //   c.name     display name
    //   c.group    'CORE' | 'EDGE'
    //   c.base     isolation dir (wiped before the case)
    //   c.signDir  dir() we cd into before calling epoSign46
    //   c.xmlRel   xmlName arg (relative to signDir); default 'PkgCatalog.xml'
    //   c.fresh    true => remove prior .z first (first-time sign)
    //   c.decoys   extra files in the catalog dir that must survive
    //   c.sibling  another catalog dir staged but NOT signed; its xml must remain
    runCase = { Map c ->
        String signDir = c.signDir
        String xmlRel  = c.xmlRel ?: 'PkgCatalog.xml'
        String sub     = parentOf(xmlRel)
        String catHome = sub ? "${signDir}/${sub}" : signDir     // where PkgCatalog.* live
        List   decoys  = c.decoys ?: []
        boolean fresh  = c.fresh ?: false

        echo "================ ${c.group} case: ${c.name} ================"
        boolean ok = true
        String  detail = ''
        try {
            sh(script: "set -eu; rm -rf '${c.base}'")
            stageFixture(catHome, fresh, decoys)
            if (c.sibling) {
                stageFixture(c.sibling, false, [])
            }

            echo "[${c.name}] catalog dir before sign (expect PkgCatalog.xml${fresh ? '' : ' + PkgCatalog.z'}):"
            sh(script: "ls -la '${catHome}'/PkgCatalog.* 2>/dev/null || true")

            dir(signDir) {
                signing.epoSign46([signType     : 'autopackage',
                                   fileToEncrypt: FILE_TO_ENCRYPT,
                                   xmlName      : xmlRel,
                                   licenseType  : 'LICENSED'])
            }

            echo "[${c.name}] catalog dir after sign (expect PkgCatalog.z only):"
            sh(script: "ls -la '${catHome}'/PkgCatalog.* 2>/dev/null || true")

            boolean zPresent = fileExists("${catHome}/PkgCatalog.z")
            boolean xmlLeft  = fileExists("${catHome}/PkgCatalog.xml")
            if (!zPresent) { ok = false; detail += 'no .z produced (cannot assess fix); ' }
            if (xmlLeft)   { ok = false; detail += 'source PkgCatalog.xml LEFT BEHIND; ' }

            for (d in decoys) {
                if (!fileExists("${catHome}/${d}")) {
                    ok = false; detail += "decoy '${d}' was collaterally deleted; "
                }
            }
            if (c.sibling && !fileExists("${c.sibling}/PkgCatalog.xml")) {
                ok = false; detail += "sibling catalog xml was collaterally deleted; "
            }
            if (ok) detail = '.z present, source .xml removed, neighbours intact'
        } catch (Throwable e) {
            ok = false
            detail = "threw: ${e.getMessage()}"
        }
        results.add([name: c.name, group: c.group, ok: ok, detail: detail])
        echo "[${c.name}] => ${ok ? 'PASS' : 'FAIL'} : ${detail}"
    }

    // --- the matrix -----------------------------------------------------------

    // CORE 1 — the literal ticket scenario: re-sign (prior .z present), flat dir.
    runCase(name: 'flat re-sign', group: 'CORE', base: 'c1',
            signDir: 'c1/full_zip', fresh: false)

    // CORE 2 — first-time sign: no prior .z, only the source xml present.
    runCase(name: 'fresh sign', group: 'CORE', base: 'c2',
            signDir: 'c2/full_zip', fresh: true)

    // CORE 3 — deep nesting with spaces in every segment.
    runCase(name: 'deep nested + spaces', group: 'CORE', base: 'c3',
            signDir: 'c3/EPO 4.6 Release/Build Results/Full Zip', fresh: false)

    // CORE 4 — special characters: dashes, dots, parentheses, plus, spaces.
    runCase(name: 'special chars', group: 'CORE', base: 'c4',
            signDir: 'c4/build-results.v2_final (LICENSED)+pkg', fresh: false)

    // CORE 5 — collateral-deletion guard: decoy .xml files in the SAME dir must
    //          survive. Proves the delete targets exactly PkgCatalog.xml and does
    //          not glob/splat (the unquoted `rm ${xmlName}` risk), even though the
    //          catalog dir name itself contains a space.
    runCase(name: 'collateral guard', group: 'CORE', base: 'c5',
            signDir: 'c5/full zip', fresh: false,
            decoys: ['keep me.xml', 'PkgCatalog.xml.bak', 'sibling.xml', 'notes.xml'])

    // CORE 6 — independence: two catalogs, sign only one; the other's xml must
    //          remain untouched.
    runCase(name: 'sibling untouched', group: 'CORE', base: 'c6',
            signDir: 'c6/pkg A', fresh: false,
            sibling: 'c6/pkg B')

    // EDGE 7 — space INSIDE the xmlName arg (relative subpath). This is the case
    //          that directly stresses the unquoted `rm ${xmlName}` in the fix:
    //          the delete becomes `rm Pkg Catalog Dir/PkgCatalog.xml`. If the fix
    //          does not quote the path this fails -> hardening gap (build UNSTABLE),
    //          distinct from the ticket's own scenario being fixed.
    runCase(name: 'spaced xmlName subpath', group: 'EDGE', base: 'c7',
            signDir: 'c7', xmlRel: 'Pkg Catalog Dir/PkgCatalog.xml', fresh: false)

    // --- verdict --------------------------------------------------------------

    int coreFail = 0, edgeFail = 0
    echo '================= PDSBUIL-3705 verification summary ================='
    for (r in results) {
        String pad = (r.name + '                         ').substring(0, 25)
        echo "  [${r.ok ? 'PASS' : 'FAIL'}] ${r.group}  ${pad} ${r.detail}"
        if (!r.ok && r.group == 'CORE') coreFail++
        if (!r.ok && r.group == 'EDGE') edgeFail++
    }
    echo '===================================================================='

    if (coreFail > 0) {
        error("NOT FIXED — ${coreFail} CORE case(s) left PkgCatalog.xml behind (or failed). PDSBUIL-3705 is still open.")
    }
    if (edgeFail > 0) {
        currentBuild.result = 'UNSTABLE'
        echo "FIXED for all CORE scenarios, but ${edgeFail} EDGE hardening case(s) failed — " +
             "the source-xml delete is not robust to spaces in xmlName (unquoted `rm ${'$'}{xmlName}` " +
             "at signing.groovy:439). Ticket scenario is resolved; consider quoting the path."
    } else {
        echo 'FIXED — epoSign46 removed the source PkgCatalog.xml in every scenario (flat, nested, ' +
             'spaced, special-char, re-sign & fresh) and deleted nothing it should not have. ' +
             'PDSBUIL-3705 is resolved.'
    }
}
