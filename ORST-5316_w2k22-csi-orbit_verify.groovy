/* ---------------------------------------------------------------------------
 *  ORST-5316 / ORST-5401 — w2k22-csi-orbit dependency verification
 *
 *  Provisions the w2k22-csi-orbit Windows node and verifies every dependency
 *  called out in the two tickets, prints a PASS/FAIL report, and fails the
 *  build if anything is missing. It INSTALLS NOTHING — pure read-only probe.
 *
 *    ORST-5316 "Install dependency softwares" (In Progress, P1):
 *      - Python (latest stable) + pip
 *      - Perl 5.8 or later
 *      - Perl modules: Archive::Tar, Compress::Raw::Bzip2, Digest::SHA1,
 *        IO::Compress::Bzip2, Compress::Raw::Zlib, IO::Compress::Zlib,
 *        Archive::Extract, Archive::Zip, XML::Simple, XML::Parser
 *    ORST-5401 "Install MS VS 2022, Perl" (Closed, dup of 5316):
 *      - MS Visual Studio 2022  (CSF is built with VS 2022 + Perl)
 *
 *  Notes / conventions (see .claude/knowledge/orbit-jenkinsfile-anatomy.md):
 *    - Scripted, not declarative. env.BUILDVERSION must be set top-level so the
 *      node() decorator sees it before the closure runs.
 *    - NO @Library line — pipeline-common is pre-mounted as implicit lib 'orbit'.
 *    - Windows node => bat (not sh). No -docker- in the label => NPS-VM path.
 *    - w2k22-csi-orbit is a dedicated CSI VM, NOT in the QA fleet catalog, so
 *      this almost certainly runs on PROD Jenkins. Per QA/PROD write policy,
 *      get Deepanshu's explicit OK before TRIGGERING a build here.
 * -------------------------------------------------------------------------*/

env.BUILDVERSION       = '1.0.0'   // ComponentVersion in Radar BuildRecord (REQUIRED top-level)
env.ORBIT_TEST_JOB     = 'true'    // route any artifacts/symbols to test paths
env.skipECM            = 'true'    // no eCM milestone for a diagnostic probe
env.EMAILONLYONFAILURE = 'true'    // only email if a dependency is missing
env.DEBUGLEVEL         = '4'       // DEBUG-level logs

properties([
    parameters([
        string(name: 'buildNodeLabel', defaultValue: 'w2k22-csi-orbit',
               description: 'Windows node to probe (ORST-5316 / ORST-5401 target VM)'),
    ])
])

// Perl modules from ORST-5316, in CPAN (::) form.
PERL_MODULES = [
    'Archive::Tar', 'Compress::Raw::Bzip2', 'Digest::SHA1',
    'IO::Compress::Bzip2', 'Compress::Raw::Zlib', 'IO::Compress::Zlib',
    'Archive::Extract', 'Archive::Zip', 'XML::Simple', 'XML::Parser',
]

buildnode(params.buildNodeLabel ?: 'w2k22-csi-orbit') {

    results = []

    // Run a bat probe: capture stdout, PASS on exit 0, FAIL on non-zero/throw.
    def probe = { String name, String cmd ->
        boolean ok = false
        String detail = ''
        try {
            detail = bat(script: "@echo off\r\n${cmd}", returnStdout: true).trim()
            ok = true
        } catch (ignored) {
            detail = 'NOT FOUND'
        }
        if (ok && !detail) { detail = '(present, no version reported)' }
        results << [name: name, ok: ok, detail: detail]
        log.info(String.format('%s  %-34s %s', ok ? 'PASS' : 'FAIL', name, detail))
    }

    stage('Python + pip') {
        probe('Python', 'python --version 2>&1')
        probe('pip',    'python -m pip --version 2>&1')
    }

    stage('Perl 5.8+') {
        // require 5.008 dies (non-zero exit) if perl is absent or older than 5.8.0.
        // Single-quoted Groovy string so $^V is passed literally to perl.
        probe('Perl 5.8+', 'perl -e "require 5.008; print $^V"')
    }

    stage('Perl modules') {
        // Module->VERSION works via UNIVERSAL; -M fails compile (non-zero) if missing.
        PERL_MODULES.each { m ->
            probe("Perl ${m}", "perl -M${m} -e \"print ${m}->VERSION\"")
        }
    }

    stage('Visual Studio 2022') {
        // vswhere exits 0 even when nothing matches, so treat empty output as FAIL.
        // -products * also counts Build Tools, not just the full IDE.
        String vswhere = '"C:\\Program Files (x86)\\Microsoft Visual Studio\\Installer\\vswhere.exe"'
        String out = ''
        try {
            out = bat(script: "@echo off\r\n${vswhere} -products * -version \"[17.0,18.0)\" -property catalog_productDisplayVersion",
                      returnStdout: true).trim()
        } catch (ignored) {
            out = ''
        }
        boolean ok = out as boolean
        results << [name: 'Visual Studio 2022', ok: ok,
                    detail: ok ? "VS 17.x (${out})" : 'NOT FOUND (no VS 2022 / Build Tools install)']
        log.info(String.format('%s  %-34s %s', ok ? 'PASS' : 'FAIL', 'Visual Studio 2022',
                               ok ? out : 'NOT FOUND'))
    }

    // ---- report -----------------------------------------------------------
    def failed = results.findAll { !it.ok }
    echo '\n================ w2k22-csi-orbit dependency report ================'
    results.each { r ->
        echo String.format('  [%s]  %-34s %s', r.ok ? 'PASS' : 'FAIL', r.name, r.detail)
    }
    echo '------------------------------------------------------------------'
    echo String.format('  %d/%d present   |   node: %s', results.size() - failed.size(),
                       results.size(), env.NODE_NAME)
    echo '==================================================================\n'

    if (failed) {
        error("w2k22-csi-orbit is MISSING ${failed.size()} dependency(ies): " +
              failed.collect { it.name }.join(', ') +
              "  (ORST-5316 / ORST-5401) — see report above.")
    }
    log.info('All ORST-5316 / ORST-5401 dependencies present on w2k22-csi-orbit.')
}
