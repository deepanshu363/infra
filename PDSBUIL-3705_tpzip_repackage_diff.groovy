/* ----------------------------------------------------------------------------
 *  PDSBUIL-3705 — HostAV repackage TP.zip diff validator
 *
 *  Automates steps 4-6 of the ticket's "Steps To Reproduce": given the TP.zip
 *  from a FRESH BuildAndPackage build (.1) and the TP.zip from a subsequent
 *  Package/repackage build (.2), extract both listings and assert the contract:
 *
 *    - repackage TP.zip has the SAME file set as fresh (ticket: 21 files)
 *    - PkgCatalog.z present in both
 *    - PkgCatalog.xml absent in both  <-- the bug: re-sign leaves .xml behind,
 *                                          giving 22 files instead of 21
 *
 *  No signing infra / valid catalog needed — this validates the OUTPUT of the
 *  two builds, which is exactly what the ticket's Expected/Actual describes.
 *
 *  Prereq: run the two HostAV builds first (ticket steps 1-3), then pass their
 *  TP.zip Artifactory paths below. Runs on rhel81_latest (Linux). QA only;
 *  do not push into orbit-validation directly (multibranch watchers).
 * --------------------------------------------------------------------------*/

buildProfile = new org.mcafee.orbitbuild()

env.DEBUGLEVEL       = '3'
env.EMAIL_ON_STARTED = true
env.BUILDVERSION     = '1.0.0'
env.ORBIT_TEST_JOB   = 'true'

properties([
    parameters([
        string(name: 'FRESH_TPZIP',  defaultValue: '',
               description: 'Artifactory path to the FRESH BuildAndPackage TP.zip (build .1).'),
        string(name: 'REPACK_TPZIP', defaultValue: '',
               description: 'Artifactory path to the REPACKAGE (Package) TP.zip (build .2).')
    ])
])

buildnode('rhel81_latest') {

    def artifactoryServer = Artifactory.server('TRELLIX_PROD')
    def buildInfo = Artifactory.newBuildInfo()

    prebuild() { println 'prebuild()' }

    packaging() {
        assert params.FRESH_TPZIP?.trim()  : 'FRESH_TPZIP is required'
        assert params.REPACK_TPZIP?.trim() : 'REPACK_TPZIP is required'

        sh 'rm -rf fresh repack && mkdir -p fresh repack'
        artifactoryServer.download(
            "{\"files\":[{\"pattern\":\"${params.FRESH_TPZIP}\",\"target\":\"fresh/\",\"flat\":true}]}", buildInfo)
        artifactoryServer.download(
            "{\"files\":[{\"pattern\":\"${params.REPACK_TPZIP}\",\"target\":\"repack/\",\"flat\":true}]}", buildInfo)

        // Filename-only listings, sorted, for a stable comparison.
        sh 'cd fresh  && unzip -Z1 TP.zip | sort > ../fresh.txt'
        sh 'cd repack && unzip -Z1 TP.zip | sort > ../repack.txt'

        def freshList  = readFile('fresh.txt').trim().readLines()
        def repackList = readFile('repack.txt').trim().readLines()

        def extraInRepack   = repackList - freshList
        def missingInRepack = freshList  - repackList
        boolean repackHasXml = repackList.any { it.toLowerCase().endsWith('pkgcatalog.xml') }
        boolean repackHasZ   = repackList.any { it.toLowerCase().endsWith('pkgcatalog.z') }

        echo '================ PDSBUIL-3705 TP.zip diff ================'
        echo "FRESH  : ${freshList.size()} files"
        echo "REPACK : ${repackList.size()} files"
        if (extraInRepack)   { echo "Extra in REPACK  : ${extraInRepack}" }
        if (missingInRepack) { echo "Missing in REPACK: ${missingInRepack}" }
        echo "REPACK PkgCatalog.z  present: ${repackHasZ}"
        echo "REPACK PkgCatalog.xml present: ${repackHasXml}"
        echo '========================================================='

        if (!repackHasZ) {
            error('REPACK TP.zip is missing PkgCatalog.z — the package was not signed; cannot assess the bug.')
        }
        if (repackHasXml || repackList.size() != freshList.size()) {
            error("PDSBUIL-3705 REPRODUCED — repackage TP.zip has ${repackList.size()} files vs fresh " +
                  "${freshList.size()}, PkgCatalog.xml present=${repackHasXml}. epoSign46 left the source " +
                  '.xml behind on re-sign.')
        }
        echo "PASS — repackage TP.zip matches fresh (${freshList.size()} files, no PkgCatalog.xml). " +
             'PDSBUIL-3705 is fixed.'
    }

    delivery() { println 'delivery()' }
}
