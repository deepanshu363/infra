/* ---------------------------------------------------------------------------
 *  ORST-5316 / ORST-5401 — w2k22-csi-orbit dependency verification (REPLAY copy)
 *  Run via `replay` of ProTeTo/Tools_Validation/VisualStudioTest so it reuses
 *  that job's Radar row + provisions the same node. No properties() block here
 *  (replay would otherwise persist param-def changes onto the shared job); the
 *  node label is hardcoded to the ORST target. Canonical source lives at
 *  jarvis/ORST-5316_w2k22-csi-orbit_verify.groovy.
 * -------------------------------------------------------------------------*/

env.BUILDVERSION       = '1.0.0'
env.ORBIT_TEST_JOB     = 'true'
env.skipECM            = 'true'
env.EMAILONLYONFAILURE = 'true'
env.DEBUGLEVEL         = '4'

PERL_MODULES = [
    'Archive::Tar', 'Compress::Raw::Bzip2', 'Digest::SHA1',
    'IO::Compress::Bzip2', 'Compress::Raw::Zlib', 'IO::Compress::Zlib',
    'Archive::Extract', 'Archive::Zip', 'XML::Simple', 'XML::Parser',
]

buildnode('w2k22-csi-orbit') {

    results = []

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
        probe('Perl 5.8+', 'perl -e "require 5.008; print $^V"')
    }

    stage('Perl modules') {
        PERL_MODULES.each { m ->
            probe("Perl ${m}", "perl -M${m} -e \"print ${m}->VERSION\"")
        }
    }

    stage('Visual Studio 2022') {
        String vswhere = '"C:\\Program Files (x86)\\Microsoft Visual Studio\\Installer\\vswhere.exe"'
        String out = ''
        try {
            out = bat(script: "@echo off\r\n${vswhere} -products * -version \"[17.0,18.0)\" -property catalog_productDisplayVersion",
                      returnStdout: true).trim()
        } catch (ignored) {
            out = ''
        }
        // also capture edition/path for the report
        String where = ''
        try {
            where = bat(script: "@echo off\r\n${vswhere} -products * -version \"[17.0,18.0)\" -property installationPath",
                        returnStdout: true).trim()
        } catch (ignored) { }
        boolean ok = out as boolean
        results << [name: 'Visual Studio 2022', ok: ok,
                    detail: ok ? "VS 17.x ${out} @ ${where}" : 'NOT FOUND (no VS 2022 / Build Tools install)']
        log.info(String.format('%s  %-34s %s', ok ? 'PASS' : 'FAIL', 'Visual Studio 2022', ok ? out : 'NOT FOUND'))
    }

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
