"""Generates orbit-regression Signing/*.groovy (batch B) + catalog/.parts/Signing-B.yaml from one table.

Body placeholders: @@0@@, @@1@@ ... are replaced by reg.check('SIGN-NNN', '<title>').
"""
import os

REPO = 'C:/Users/DeepanshuAggarwal/jarvis/repos/orbit-regression'
FIRST_ID = 200

HEADER = r'''// ---- Standard OrbitRegression header (keep identical in every job) ------------------------
properties([
    buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '10')),
    parameters([
        string(name: 'buildNodeLabel', defaultValue: '@@LABEL@@',
               description: '@@LABELDESC@@'),
        string(name: 'releaseVersion', defaultValue: '0.0.1',
               description: 'Orbit release under test (e.g. 4.25.0). Becomes BUILDVERSION / Radar ComponentVersion.'),
        choice(name: 'debugLevel', choices: ['4', '3', '2', '1', '5'],
               description: 'pipeline-common log level (4 = debug).'),
        booleanParam(name: 'keepFailedNode', defaultValue: false,
                     description: 'Keep the build node alive if the build fails (for debugging).'),
        booleanParam(name: 'postToRadar', defaultValue: true,
                     description: "Post this build's check results to its Radar Test tab."),
        // ---- job-specific parameters (always with a working default) ----
@@PARAMS@@    ])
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
'''

LINUX_LABEL_DESC = 'Orbit build node label this job runs on (signing is service-side; any Linux node works).'

# Shared helpers for Linux signing jobs (the regression lib has no file-hash helper).
LINUX_HELPERS = r"""
// Copies src to every path in names (one shell call; creates parent folders).
List makeCopies(String src, List names) {
    writeFile(file: '.copy-list.txt', text: names.join('\n') + '\n', encoding: 'UTF-8')
    withEnv(["COPY_SRC=${src}"]) {
        sh(label: "copy ${src} x${names.size()}", script: '''
            while IFS= read -r f; do mkdir -p "$(dirname "$f")"; cp -f "$COPY_SRC" "$f"; done < .copy-list.txt
        ''')
    }
    return names
}

// sha256 of each file, in order; 'MISSING' when a file does not exist.
List sha256Of(List files) {
    writeFile(file: '.hash-list.txt', text: files.join('\n') + '\n', encoding: 'UTF-8')
    String out = sh(label: "sha256 x${files.size()}", returnStdout: true, script: '''
        while IFS= read -r f; do
            if [ -f "$f" ]; then sha256sum < "$f" | cut -d' ' -f1; else echo MISSING; fi
        done < .hash-list.txt
    ''')
    return out.readLines()
}

// Calls signing(signArgs + files) and fails the check unless every file still exists
// and was changed by the signing service (an unchanged file was not signed).
def signAndAssert(def reg, List files, Map signArgs) {
    List before = sha256Of(files)
    signing(signArgs + [files: files])
    List after = sha256Of(files)
    List missing = []
    List unchanged = []
    for (int i = 0; i < files.size(); i++) {
        if (after[i] == 'MISSING') {
            missing << files[i]
        } else if (after[i] == before[i]) {
            unchanged << files[i]
        }
    }
    reg.require(!missing, "${missing.size()} file(s) missing after signing(), e.g. ${missing.take(3).join(', ')}")
    reg.require(!unchanged, "signing() returned ${unchanged.size()} of ${files.size()} file(s) unchanged, e.g. ${unchanged.take(3).join(', ')}")
}
"""

FETCH_ZIP = r'''
    String input = ''
    prebuild() {
        String artifact = params.inputArtifact ?: '@@ART@@'
        input = artifact.tokenize('/').last()
        buildProfile.addArtifactory([root: artifact.substring(0, artifact.lastIndexOf('/') + 1), files: [input]])
        reg.require(fileExists(input), "${input} was not downloaded from Artifactory")
    }
'''

ZIP_ART = 'isecg-test-appbuild-local/epoExtSigning/testfile1.zip'
APK_ART = 'isecg-test-appbuild-local/sign_testfiles/apksign/SecureAssist-release-unsigned.apk'
EXE_ART = 'isecg-test-appbuild-local/sign_testfiles/digitalsign/test.exe'


def input_param(default, desc):
    return ("        string(name: 'inputArtifact', defaultValue: '%s',\n"
            "               description: '%s'),\n" % (default, desc))


def three_config_body(prefix, ext, sign_type, extra='', offset=0):
    """CURRENT / NEXT / PREVIOUS checks for one signing type, two copies each (as the old jobs did)."""
    out = ''
    for i, cfg in enumerate(['CURRENT', 'NEXT', 'PREVIOUS']):
        low = cfg.lower()
        out += r'''
    @@%d@@ {
        List files = makeCopies(input, ['%s_%s_1.%s', '%s_%s_2.%s'])
        signAndAssert(reg, files, [type: '%s', configuration: '%s'%s])
        archiveArtifacts(artifacts: files.join(','))
    }
''' % (i + offset, prefix, low, ext, prefix, low, ext, sign_type, cfg, extra)
    return out


def three_titles(sign_type, what):
    return [
        ('%s signs %s with the current certificate' % (sign_type, what), ['smoke', 'hf', 'full']),
        ('%s signs %s with the next certificate' % (sign_type, what), ['hf', 'full']),
        ('%s signs %s with the previous certificate' % (sign_type, what), ['full']),
    ]


JOBS = []

# ------------------------------------------------------------------------------------ Jar_Sha256
JOBS.append(dict(
    name='Jar_Sha256', label='rhel81_latest', minutes=10,
    purpose="signing(type: 'jar_sign_256') signs jar/zip files with each certificate configuration.",
    ported='orbit-validation@master:All signings/jar256.txt',
    notes=[
        "Old job called the deprecated shim signing.jarSign256(); ported to signing(type: 'jar_sign_256'),",
        "  which is exactly what the shim forwards to.",
        "Old job only archived the files; each check now also asserts the files came back changed.",
        "Input download moved from a raw Artifactory.server('TRELLIX_PROD') spec into prebuild()",
        "  via buildProfile.addArtifactory; println / archive replaced by log.info / archiveArtifacts.",
    ],
    params=input_param(ZIP_ART, 'Artifactory path of the zip used as the jar payload.'),
    helpers=LINUX_HELPERS,
    body=FETCH_ZIP.replace('@@ART@@', ZIP_ART) + three_config_body('jar256', 'zip', 'jar_sign_256'),
    checks=three_titles('jar_sign_256', 'jar files'),
))

# ------------------------------------------------------------------------------------ Jar_Android
android_calls = [
    # (file prefix, cfg, customCert as old job passed it, title)
    ('apk', 'CURRENT', None, 'android_sign signs apks with the default certificate (current)', ['smoke', 'hf', 'full']),
    ('apk', 'NEXT', None, 'android_sign signs apks with the default certificate (next)', ['hf', 'full']),
    ('apk', 'PREVIOUS', None, 'android_sign signs apks with the default certificate (previous)', ['full']),
    ('apk_mea', 'CURRENT', 'mea', 'android_sign signs apks with the mea certificate (current)', ['hf', 'full']),
    ('apk_mea', 'NEXT', 'mea', 'android_sign signs apks with the mea certificate (next)', ['full']),
    ('apk_mea', 'PREVIOUS', 'mea', 'android_sign signs apks with the mea certificate (previous)', ['full']),
    ('apk_mes', 'CURRENT', 'mes', 'android_sign signs apks with the mes certificate (current)', ['hf', 'full']),
    ('apk_mes', 'NEXT', 'meS', 'android_sign accepts a mixed-case mes certificate name (next)', ['full']),
    ('apk_mes', 'PREVIOUS', 'MeS', 'android_sign accepts a mixed-case mes certificate name (previous)', ['full']),
    ('apk_mmm', 'CURRENT', 'MMm', 'android_sign accepts a mixed-case mmm certificate name (current)', ['hf', 'full']),
    ('apk_mmm', 'NEXT', 'mMm', 'android_sign accepts a mixed-case mmm certificate name (next)', ['full']),
    ('apk_mmm', 'PREVIOUS', 'MMM', 'android_sign accepts a mixed-case mmm certificate name (previous)', ['full']),
]
android_body = FETCH_ZIP.replace('@@ART@@', APK_ART)
for i, (pfx, cfg, cert, _t, _tiers) in enumerate(android_calls):
    certArg = (", customCert: '%s'" % cert) if cert else ''
    low = cfg.lower()
    android_body += r'''
    @@%d@@ {
        List files = makeCopies(input, ['%s_%s_1.apk', '%s_%s_2.apk'])
        signAndAssert(reg, files, [type: 'android_sign', configuration: '%s'%s])
        archiveArtifacts(artifacts: files.join(','))
    }
''' % (i, pfx, low, pfx, low, cfg, certArg)
JOBS.append(dict(
    name='Jar_Android', label='rhel81_latest', minutes=20,
    purpose="signing(type: 'android_sign') signs apks with the default, mea, mes and mmm certificates in every configuration.",
    ported='orbit-validation@master:All signings/android.txt',
    notes=[
        "Old job called the deprecated shim signing.androidSign(customCert:, certConfig:); ported to",
        "  signing(type: 'android_sign', customCert:, configuration:), which is what the shim forwards to.",
        "The old job passed mixed-case cert names for mes/mmm ('meS', 'MeS', 'MMm', 'mMm', 'MMM'). That is",
        "  kept verbatim as explicit checks that the Radar cert lookup is case-insensitive.",
        "Each check now asserts the apks came back changed (old job only archived them).",
    ],
    params=input_param(APK_ART, 'Artifactory path of the unsigned apk.'),
    helpers=LINUX_HELPERS,
    body=android_body,
    checks=[(t, tiers) for (_p, _c, _x, t, tiers) in android_calls],
))

# ------------------------------------------------------------------------------- Jar_EpoExtension
JOBS.append(dict(
    name='Jar_EpoExtension', label='rhel81_latest', minutes=10,
    purpose="signing(type: 'epo_ext_sign') signs ePO extension zips with each certificate configuration.",
    ported='orbit-validation@master:All signings/epoextension.txt',
    notes=[
        "Old job called the deprecated shim signing.ePoExtSignAFile(); ported to signing(type: 'epo_ext_sign').",
        "Each check now asserts the zips came back changed (old job only archived them).",
    ],
    params=input_param(ZIP_ART, 'Artifactory path of the ePO extension zip.'),
    helpers=LINUX_HELPERS,
    body=FETCH_ZIP.replace('@@ART@@', ZIP_ART) + three_config_body('epoext', 'zip', 'epo_ext_sign'),
    checks=three_titles('epo_ext_sign', 'epo extension zips'),
))

# --------------------------------------------------------------------------- Jar_EpoFipsExtension
JOBS.append(dict(
    name='Jar_EpoFipsExtension', label='rhel81_latest', minutes=10,
    purpose="signing(type: 'fips_sig_ext_sign') signs ePO FIPS signature-extension zips with each certificate configuration.",
    ported='orbit-validation@master:All signings/epofipsextension.txt',
    notes=[
        "Old job called the deprecated shim signing.ePOFipsSigExtSignAFile(); ported to",
        "  signing(type: 'fips_sig_ext_sign').",
        "Old job signed one file per configuration; two copies per call here, matching the other Jar_* jobs.",
        "Old elapsed-time println dropped (each check's duration is in the results JSON).",
    ],
    params=input_param(ZIP_ART, 'Artifactory path of the ePO extension zip.'),
    helpers=LINUX_HELPERS,
    body=FETCH_ZIP.replace('@@ART@@', ZIP_ART) + three_config_body('epofipssigext', 'zip', 'fips_sig_ext_sign'),
    checks=three_titles('fips_sig_ext_sign', 'epo fips extension zips'),
))

# ------------------------------------------------------------------------------ Jar_FipsExtension
fips_body = FETCH_ZIP.replace('@@ART@@', ZIP_ART) + r'''
    @@0@@ {
        // Kept on purpose: the old job exercised this legacy single-String overload by name.
        List files = makeCopies(input, ['fipsext_legacy_1.zip'])
        List before = sha256Of(files)
        signing.epoFipsExtSignAFile(files[0])
        List after = sha256Of(files)
        reg.require(after[0] != 'MISSING', "${files[0]} missing after signing")
        reg.require(after[0] != before[0], "${files[0]} came back unchanged")
        archiveArtifacts(artifacts: files.join(','))
    }
''' + three_config_body('fipsext', 'zip', 'fips_ext_sign', offset=1)
JOBS.append(dict(
    name='Jar_FipsExtension', label='rhel81_latest', minutes=10,
    purpose="signing(type: 'fips_ext_sign') signs ePO FIPS extension zips with each certificate configuration.",
    ported='orbit-validation@master:All signings/fipsextention.txt',
    notes=[
        "Old job called the deprecated shim signing.epoFipsExtSignAFile(Map); ported to signing(type: 'fips_ext_sign').",
        "The old job also called the legacy signing.epoFipsExtSignAFile(String) overload. That deprecated call",
        "  is itself what was tested, so it stays as its own check (first check).",
    ],
    params=input_param(ZIP_ART, 'Artifactory path of the ePO extension zip.'),
    helpers=LINUX_HELPERS,
    body=fips_body,
    checks=[('deprecated epofipsextsignafile(string) overload still signs a file', ['full'])]
           + three_titles('fips_ext_sign', 'epo fips extension zips'),
))

# ------------------------------------------------------------------------------- Jar_SiaExtension
JOBS.append(dict(
    name='Jar_SiaExtension', label='rhel81_latest', minutes=10,
    purpose="signing(type: 'sia_ext_sign') signs SIA extension zips with each certificate configuration.",
    ported='orbit-validation@master:All signings/siaextention.txt',
    notes=[
        "Old job called the deprecated shim signing.SIAExtSign(); ported to signing(type: 'sia_ext_sign').",
        "Each check now asserts the zips came back changed (old job only archived them).",
    ],
    params=input_param(ZIP_ART, 'Artifactory path of the SIA extension zip.'),
    helpers=LINUX_HELPERS,
    body=FETCH_ZIP.replace('@@ART@@', ZIP_ART) + three_config_body('sia', 'zip', 'sia_ext_sign'),
    checks=three_titles('sia_ext_sign', 'sia extension zips'),
))

# ------------------------------------------------------------------------------------- Jar_SiaCsr
CSR_ART = 'isecg-test-appbuild-local/sign_testfiles/siacsr/tychon.csr'
JOBS.append(dict(
    name='Jar_SiaCsr', label='rhel81_latest', minutes=10,
    purpose="signing(type: 'sia_csr_sign') turns each SIA certificate signing request into a signed .pem.cer.",
    ported='orbit-validation@master:All signings/siacsrSigning.txt',
    notes=[
        "Old job called the deprecated shim signing.SIACSRSign(); ported to signing(type: 'sia_csr_sign').",
        "Old job downloaded tychon.csr from Artifactory but then signed masign_req_illumio.csr from the",
        "  personal repo trellix-utilities/daggarwa-test. The personal repo is dropped; the Artifactory CSR",
        "  (param inputArtifact) is signed instead. UNVERIFIED on QA: confirm tychon.csr is accepted.",
        "Old node rhel7.7_latest (retired label) -> rhel81_latest. Old job archived the .pem.cer without",
        "  checking it; the check now asserts each .pem.cer exists and is non-empty.",
    ],
    params=input_param(CSR_ART, 'Artifactory path of the certificate signing request (.csr).'),
    helpers=LINUX_HELPERS,
    body=FETCH_ZIP.replace('@@ART@@', CSR_ART) + r'''
    @@0@@ {
        // Two names, one with extra underscores, as in the old job.
        List csrs = makeCopies(input, ['hello.csr', 'hello_testet_gsdfgs.csr'])
        signing(type: 'sia_csr_sign', configuration: 'CURRENT', files: csrs)
        List certs = []
        List missing = []
        for (String csr in csrs) {
            String cer = csr.replace('.csr', '.pem.cer')
            certs << cer
            if (!fileExists(cer) || !readFile(cer).trim()) {
                missing << cer
            }
        }
        reg.require(!missing, "no (or empty) signed certificate: ${missing.join(', ')}")
        archiveArtifacts(artifacts: certs.join(','))
    }
''',
    checks=[('sia_csr_sign returns a signed .pem.cer for each csr', ['smoke', 'hf', 'full'])],
))

# ------------------------------------------------------------------------------------ Mac inputs
MAC_PARAMS = (
    "        string(name: 'inputRepo', defaultValue: '/trellix-utilities/daggarwa-test',\n"
    "               description: 'GitHub (trellix) repo holding trellix_osx_sign/{codesign,packagesign} test inputs.'),\n"
    "        string(name: 'inputBranch', defaultValue: 'master', description: 'Branch of inputRepo.'),\n"
)
MAC_FETCH = r'''
    prebuild() {
        buildProfile.addGIT([
            instance: 'trellix',
            project : params.inputRepo ?: '/trellix-utilities/daggarwa-test',
            branch  : params.inputBranch ?: 'master',
            target  : 'inputs',
        ])
        reg.require(fileExists('inputs/trellix_osx_sign/codesign'), 'inputs/trellix_osx_sign/codesign not found in inputRepo')
        reg.require(fileExists('inputs/trellix_osx_sign/packagesign'), 'inputs/trellix_osx_sign/packagesign not found in inputRepo')
    }
'''
CODESIGN = 'inputs/trellix_osx_sign/codesign'
PKGSIGN = 'inputs/trellix_osx_sign/packagesign'


def mac_check(idx, folder, src_dir, files, sign_type, cert, setup=''):
    flist = ', '.join("'%s'" % f for f in files)
    return r'''
    @@%d@@ {
        List files = [%s]
        dir('%s') {
            sh(label: 'fresh inputs', script: 'cp -R ../%s/. .%s')
            signAndAssert(reg, files, [type: '%s', configuration: 'CURRENT', customCert: %s])
        }
        archiveArtifacts(artifacts: '%s')
    }
''' % (idx, flist, folder, src_dir, setup, sign_type, cert, ','.join(folder + '/' + f for f in files))


SENSOR_BIN = ['SensorApp.app/Contents/MacOS/Sensorapp_controller', 'libboost_log.dylib', 'libboost_log_setup.dylib',
              'libboost_signals.dylib', 'libcurl.4.dylib', 'VSDatEngineValidate.tar.gz', 'scp.tar.gz', 'scp.tar/scp.tar',
              'XMPFilesPlugins.tar.gz', 'TrellixSafariHost.app.tar', 'safariapp.tar.gz', 'scp.tgz']
mac_body = MAC_FETCH
mac_body += mac_check(0, 'bin_fireeye', CODESIGN, SENSOR_BIN, 'mac_osx_bin_sign', "'fireeye'",
                      ' && tar -xf SensorApp.app.tar SensorApp.app')
mac_body += mac_check(1, 'bin_skyhigh', CODESIGN, SENSOR_BIN, 'mac_osx_bin_sign', "'skyhigh'",
                      ' && tar -xf SensorApp.app.tar SensorApp.app')
mac_body += r'''
    @@2@@ {
        // The service untars with `tar -xvpzf`, so the bundle is handed over gzipped.
        dir('bundle_fireeye') {
            sh(label: 'gzip SensorApp.app', script: 'cp ../%s/SensorApp.app.tar . && tar -xf SensorApp.app.tar SensorApp.app && tar -czf SensorApp.app.tar.gz SensorApp.app')
            signAndAssert(reg, ['SensorApp.app.tar.gz'], [type: 'mac_osx_bin_sign', configuration: 'CURRENT', customCert: 'fireeye'])
        }
        archiveArtifacts(artifacts: 'bundle_fireeye/SensorApp.app.tar.gz')
    }
''' % CODESIGN
mac_body += mac_check(3, 'pkg_fireeye', PKGSIGN, ['MSM.pkg', 'ScpDistribution.pkg'], 'mac_osx_pkg_sign', "'fireeye'")
mac_body += mac_check(4, 'pkg_skyhigh', PKGSIGN, ['MSM.pkg', 'ScpDistribution.pkg'], 'mac_osx_pkg_sign', "'skyhigh'")
JOBS.append(dict(
    name='Mac_Codesign', label='rhel81_latest', minutes=25,
    purpose="signing(type: 'mac_osx_bin_sign' / 'mac_osx_pkg_sign') signs macOS binaries, a whole .app bundle and installer pkgs with the fireeye and skyhigh certs.",
    ported='orbit-validation@master:All signings/mac_osx_signing',
    notes=[
        "Old node mlos3_latest (broken on QA) -> rhel81_latest; the signing itself is service-side.",
        "Old job signed the same files with fireeye then re-signed them with skyhigh. Each cert now gets its",
        "  own fresh copy of the inputs, so each check proves its own signature.",
        "Old job re-tarred SensorApp.app UNCOMPRESSED (tar -cvf) before signing it; the service wrapper",
        "  untars with `tar -xvpzf`, so it is now gzipped (SensorApp.app.tar.gz).",
        "UNVERIFIED: the binary list (kept verbatim) still holds plain tars ('scp.tar/scp.tar',",
        "  'TrellixSafariHost.app.tar'); if the service rejects them, drop them from the list.",
        "Inputs still come from the personal repo trellix-utilities/daggarwa-test (param inputRepo); they",
        "  should move to Artifactory sign_testfiles/.",
    ],
    params=MAC_PARAMS,
    helpers=LINUX_HELPERS,
    body=mac_body,
    checks=[
        ('mac_osx_bin_sign signs macos binaries and archives with the fireeye cert', ['smoke', 'hf', 'full']),
        ('mac_osx_bin_sign signs macos binaries and archives with the skyhigh cert', ['hf', 'full']),
        ('mac_osx_bin_sign signs a whole gzipped .app bundle', ['hf', 'full']),
        ('mac_osx_pkg_sign signs installer pkgs with the fireeye cert', ['hf', 'full']),
        ('mac_osx_pkg_sign signs installer pkgs with the skyhigh cert', ['full']),
    ],
))


def brand_job(name, brand, cert, script, ported, codefiles, extra_note):
    params = MAC_PARAMS + (
        "        string(name: 'customCert', defaultValue: '%s',\n"
        "               description: 'Radar customCert short name for the %s macOS certificate.'),\n" % (cert, brand))
    certExpr = "params.customCert ?: '%s'" % cert
    body = MAC_FETCH
    body += mac_check(0, 'bin', CODESIGN, codefiles, 'mac_osx_bin_sign', certExpr)
    body += mac_check(1, 'pkg', PKGSIGN, ['MSM.pkg', 'ScpDistribution.pkg'], 'mac_osx_pkg_sign', certExpr)
    return dict(
        name=name, label='rhel81_latest', minutes=15,
        purpose="signing() signs %s macOS binaries/archives (mac_osx_bin_sign) and installer pkgs (mac_osx_pkg_sign) with the %s certificate." % (brand, brand),
        ported=ported,
        notes=[
            "The old job did NOT use pipeline-common signing: it ran signing_automation/scripts/%s" % script,
            "  directly on a Mac node (osx10p15-x10-latest) through deprecated utils.silentCmd*. That legacy",
            "  script is not an Orbit step, so the same capability (%s-cert code + installer signing)" % brand,
            "  is ported to the Orbit equivalent signing(type: 'mac_osx_bin_sign' | 'mac_osx_pkg_sign').",
            "UNVERIFIED: customCert '%s' is assumed to be the %s cert in Radar (param customCert)." % (cert, brand),
            "The old installersign request also sent VSDatEngineValidate.tar.gz, which is not a pkg and was",
            "  never archived/checked; it is dropped from the pkg check.",
        ] + extra_note + [
            "Inputs still come from the personal repo trellix-utilities/daggarwa-test (param inputRepo).",
        ],
        params=params, helpers=LINUX_HELPERS, body=body,
        checks=[
            ('mac_osx_bin_sign signs %s dylibs and tarballs' % brand.lower(), ['smoke', 'hf', 'full']),
            ('mac_osx_pkg_sign signs %s installer pkgs' % brand.lower(), ['hf', 'full']),
        ],
    )


JOBS.append(brand_job('Mac_Trellix', 'Trellix', 'fireeye', 'trellix_osx_sign_request.bash',
                      'orbit-validation@master:All signings/trellix_osx_signing.txt',
                      ['libcrypto.1.0.0.dylib', 'libcurl.4.dylib', 'scp.tar.gz', 'dlp-signing-test.tar.gz'],
                      ["Overlaps Mac_Codesign's fireeye checks; kept separate for the Trellix input set (DLP tarball)."]))
JOBS.append(brand_job('Mac_Skyhigh', 'Skyhigh', 'skyhigh', 'skyhigh_osx_sign_request.bash',
                      'orbit-validation@master:All signings/skyhigh_osx_signing.txt',
                      ['libcrypto.1.0.0.dylib', 'libcurl.4.dylib', 'scp.tar.gz'],
                      []))

# ----------------------------------------------------------------------------------- TrustedCerts
TC_PARAMS = (
    "        string(name: 'certCredentialId', defaultValue: 'sample_pem',\n"
    "               description: 'Radar-vault Secret-file credential holding the public cert that IS in the mini-certs list (Musarubra_4C507).'),\n"
    "        string(name: 'inListSignConfig', defaultValue: 'PRERELEASE',\n"
    "               description: 'sha2 signing configuration whose cert is in the mini-certs list (QA: PRERELEASE = Musarubra_4C507).'),\n"
    "        string(name: 'notInListSignConfig', defaultValue: 'CURRENT',\n"
    "               description: 'sha2 signing configuration whose cert is NOT in the list (QA: CURRENT = Musarubra_792C9).'),\n"
)
TC_HELPERS = r'''
final String PYPELINE_ERR = 'script returned exit code'   // pypeline failures surface as a bat failure

// Runs body and fails the check unless it throws an error whose text contains `expected`.
def expectFailure(def reg, String expected, Closure body) {
    String msg = null
    try {
        body()
    } catch (org.jenkinsci.plugins.workflow.steps.FlowInterruptedException e) {
        throw e
    } catch (Throwable t) {
        msg = t.toString()   // "<ExceptionClass>: <message>"; getClass() is sandbox-blocked
    }
    reg.require(msg != null, "expected a failure containing '${expected}', but the step succeeded")
    reg.require(msg.contains(expected), "failed for the wrong reason (wanted '${expected}'): ${msg.take(200)}")
    log.info("Rejected as expected: ${msg.take(200)}")
}
'''
TC_BODY = r'''
    String cred = params.certCredentialId ?: 'sample_pem'
    String inList = params.inListSignConfig ?: 'PRERELEASE'
    String notInList = params.notInListSignConfig ?: 'CURRENT'

    prebuild() {
        buildProfile.addArtifactory([files: ['test.exe', 'test.dll'], root: 'isecg-test-appbuild-local/sign_testfiles/digitalsign/'])
        // A fresh copy per check, so checks cannot contaminate each other.
        bat('for %%n in (guard embed multi_a multi_b e2e nolist badsigner unsigned badpath) do copy /Y test.exe %%n.exe >NUL')
    }

    @@0@@ {
        expectFailure(reg, 'certCredentialId is required') {
            trustedCerts.embed(files: ['guard.exe'])
        }
    }

    @@1@@ {
        expectFailure(reg, 'is not a .exe') {
            trustedCerts.embed(files: ['test.dll'], certCredentialId: cred)
        }
    }

    @@2@@ {
        trustedCerts.embed(files: ['embed.exe'], certCredentialId: cred)
    }

    @@3@@ {
        trustedCerts.embed(files: ['multi_a.exe', 'multi_b.exe'], certCredentialId: cred)
    }

    @@4@@ {
        trustedCerts.embed(files: ['e2e.exe'], certCredentialId: cred)
        signing(type: 'sha2', configuration: inList, files: ['e2e.exe'])
        trustedCerts.postsign(files: ['e2e.exe'])
        archiveArtifacts(artifacts: 'e2e.exe')
    }

    @@5@@ {
        signing(type: 'sha2', configuration: inList, files: ['nolist.exe'])
        expectFailure(reg, PYPELINE_ERR) {
            trustedCerts.postsign(files: ['nolist.exe'])
        }
    }

    @@6@@ {
        trustedCerts.embed(files: ['badsigner.exe'], certCredentialId: cred)
        signing(type: 'sha2', configuration: notInList, files: ['badsigner.exe'])
        expectFailure(reg, PYPELINE_ERR) {
            trustedCerts.postsign(files: ['badsigner.exe'])
        }
    }

    @@7@@ {
        trustedCerts.embed(files: ['unsigned.exe'], certCredentialId: cred)
        expectFailure(reg, PYPELINE_ERR) {
            trustedCerts.postsign(files: ['unsigned.exe'])
        }
    }

    @@8@@ {
        expectFailure(reg, 'is not a .exe') {
            trustedCerts.postsign(files: ['test.dll'])
        }
    }

    @@9@@ {
        expectFailure(reg, PYPELINE_ERR) {
            trustedCerts.embed(files: ['badpath.exe'], certCredentialId: cred,
                               trustedCertsPath: 'TRUSTEDCERTS_21.9.0/bDOESNOTEXIST/TRUSTEDCERTS_Object.zip')
        }
    }
'''
JOBS.append(dict(
    name='TrustedCerts', label='w2k22-csi-orbit', minutes=30,
    label_desc='Orbit build node label (Windows: ResourceTool.exe / MiniCertVerify.exe run locally; w2k22-csi-orbit provisions on QA).',
    purpose="trustedCerts.embed injects the MFEMINICERTS mini trusted-certs list into .exe files and trustedCerts.postsign gates the signed result.",
    ported='new',
    ported_header='new (scenarios from orbit-validation scratch/pdsbuil3556_3597_trustedcerts.Jenkinsfile, PDSBUIL-3556/3597).',
    notes=[
        "New job for pipeline-common 2.42.0 trustedCerts (PDSBUIL-3556 embed, PDSBUIL-3597 postsign gate).",
        "Negative checks require the specific expected error, so a missing credential FAILS rather than",
        "  passing for the wrong reason (the dev harness accepted any error).",
        "Needs Windows: runs on w2k22-csi-orbit, not rhel81_latest.",
        "PREREQ: Radar-vault Secret-file credential 'sample_pem' (= Musarubra_4c507.pem) must exist under the",
        "  OrbitRegression product (it was created under ProTeTo on 2026-12-07).",
        "RISK: if pipeline-common marks currentBuild FAILURE before re-throwing in postsign, the expected-",
        "  failure checks still PASS but the build result is already red. Confirm on the first QA run.",
    ],
    params=TC_PARAMS,
    helpers=TC_HELPERS,
    body=TC_BODY,
    status='incubating',
    checks=[
        ('embed without certcredentialid is rejected', ['full']),
        ('embed rejects a non-.exe file', ['full']),
        ('embed validates the vault cert and injects the mini-certs list into an exe', ['hf', 'full']),
        ('embed handles several exe files in one call', ['full']),
        ('embed, sign with an in-list cert, then postsign passes', ['smoke', 'hf', 'full']),
        ('postsign rejects a signed exe that was never embedded', ['hf', 'full']),
        ('postsign rejects an exe signed by a cert that is not in the list', ['hf', 'full']),
        ('postsign rejects an unsigned exe', ['full']),
        ('postsign rejects a non-.exe file', ['full']),
        ('embed fails when the trusted-certs object does not exist', ['full']),
    ],
))

# ------------------------------------------------------------------------------ Feature_LargeFiles
JOBS.append(dict(
    name='Feature_LargeFiles', label='rhel81_latest', minutes=45,
    purpose="signing() streams a multi-GB batch of large files through the signing service without timing out.",
    ported='orbit-validation@signing-changes:All signings/timeouttest',
    notes=[
        "Old job called the deprecated shim signing.ePOFipsSigExtSignAFile(); ported to signing(type: 'fips_sig_ext_sign').",
        "Old job bloated the zip with `dd >> testfile1.zip`, which appends garbage after the zip's central",
        "  directory and leaves an invalid zip (the service could fail on the zip, not on size). The filler",
        "  is now added as a stored zip entry (zip, else python3 zipfile), so the archive stays valid.",
        "File count and size are parameters (defaults 20 x 100 MB, as before). The old try/catch only",
        "  printed and re-threw; the check now asserts every file came back signed.",
    ],
    params=input_param(ZIP_ART, 'Artifactory path of the base zip.') + (
        "        string(name: 'fileCount', defaultValue: '20', description: 'Number of large files signed in one call.'),\n"
        "        string(name: 'fileSizeMb', defaultValue: '100', description: 'Approximate size of each file in MB.'),\n"),
    helpers=LINUX_HELPERS,
    body=FETCH_ZIP.replace('@@ART@@', ZIP_ART).rstrip('\n').rstrip('}').rstrip() + r'''
        int mb = (params.fileSizeMb ?: '100').toInteger()
        sh(label: "build a ${mb} MB zip", script: """
            head -c ${mb}M /dev/urandom > filler.bin
            cp -f '${input}' large_base.zip
            if command -v zip >/dev/null 2>&1; then
                zip -q -0 large_base.zip filler.bin
            else
                python3 -c "import zipfile; z = zipfile.ZipFile('large_base.zip', 'a'); z.write('filler.bin'); z.close()"
            fi
            rm -f filler.bin
            ls -l large_base.zip
        """)
    }

    @@0@@ {
        int count = (params.fileCount ?: '20').toInteger()
        List files = []
        for (int i = 1; i <= count; i++) {
            files << "large_${i}.zip".toString()
        }
        makeCopies('large_base.zip', files)
        long t0 = System.currentTimeMillis()
        signAndAssert(reg, files, [type: 'fips_sig_ext_sign', configuration: 'CURRENT'])
        log.info("Signed ${count} large files in ${(System.currentTimeMillis() - t0).intdiv(1000)} s")
    }
''',
    checks=[('fips_sig_ext_sign signs a batch of large files without timing out', ['hf', 'full'])],
    # only check -> becomes smoke? It is slow (2 GB); keep it out of smoke.
))

# ---------------------------------------------------------------------------- Feature_Subdirectory
sub_body = r'''
    prebuild() {
        buildProfile.addArtifactory([files: ['ma_msgbus_auth.xml'], root: 'isecg-test-appbuild-local/sign_testfiles/masign/'])
        reg.require(fileExists('ma_msgbus_auth.xml'), 'ma_msgbus_auth.xml was not downloaded from Artifactory')
    }
'''
for i, cfg in enumerate(['CURRENT', 'PREVIOUS', 'NEXT', 'PRERELEASE']):
    sub_body += r'''
    @@%d@@ {
        masignInSubdirectory(reg, '%s')
    }
''' % (i, cfg)
SUB_HELPERS = LINUX_HELPERS + r'''
// Signs copies placed in a subdirectory and fails unless every .sig lands next to its file.
def masignInSubdirectory(def reg, String cfg) {
    String sub = 'signing_targets'
    int copies = (params.copiesPerFile ?: '2').toInteger()
    List files = []
    List sigs = []
    for (int i = 1; i <= copies; i++) {
        String f = "${sub}/ma_msgbus_auth_masign_${cfg.toLowerCase()}_${i}.xml".toString()
        files << f
        sigs << f.replace('.xml', '.sig')
    }
    makeCopies('ma_msgbus_auth.xml', files)
    signing(type: 'masign', configuration: cfg, files: files)
    List missing = []
    List leaked = []
    for (String sig in sigs) {
        if (!fileExists(sig)) {
            missing << sig
            String inRoot = sig.tokenize('/').last()
            if (fileExists(inRoot)) {
                leaked << inRoot
            }
        }
    }
    reg.require(!leaked, "signature written to the workspace root instead of ${sub}/: ${leaked.join(', ')}")
    reg.require(!missing, "signature not found: ${missing.join(', ')}")
    archiveArtifacts(artifacts: sigs.join(','))
}
'''
JOBS.append(dict(
    name='Feature_Subdirectory', label='rhel81_latest', minutes=15,
    purpose="signing() writes masign .sig files next to inputs that live in a subdirectory, for every certificate configuration.",
    ported='orbit-validation@signing-changes:All signings/client-subdirectory-test',
    notes=[
        "Old node osx11p52-x11-orbit (Mac) -> rhel81_latest: the signing client behaviour under test is not",
        "  macOS-specific. UNVERIFIED: if the original bug only reproduced on Mac, run with buildNodeLabel set",
        "  to a Mac label.",
        "Old `ls -RlhG` workspace dumps and `sw_vers` dropped (diagnostics only).",
        "Kept: a .sig found in the workspace root instead of the subdirectory is reported as such.",
    ],
    params="        string(name: 'copiesPerFile', defaultValue: '2', description: 'Number of copies signed per configuration.'),\n",
    helpers=SUB_HELPERS,
    body=sub_body,
    checks=[
        ('masign writes .sig next to files in a subdirectory (current)', ['smoke', 'hf', 'full']),
        ('masign writes .sig next to files in a subdirectory (previous)', ['full']),
        ('masign writes .sig next to files in a subdirectory (next)', ['hf', 'full']),
        ('masign writes .sig next to files in a subdirectory (prerelease)', ['full']),
    ],
))

# --------------------------------------------------------------------------- Feature_LongFileNames
LONG_HELPERS = LINUX_HELPERS + r'''
// "<root>/<batch>/SignTest_<pad x padRepeat>_<i>.exe" for i in 0..count-1
List longNames(String root, String batch, int count, int padRepeat) {
    String pad = '0000000000_' * padRepeat
    List names = []
    for (int i = 0; i < count; i++) {
        names << "${root}/${batch}/SignTest_${pad}_${i}.exe".toString()
    }
    return names
}
'''
LONG_BODY = r'''
    // batch -> [file count, padding repeats], as in the old job (PDSBUIL-3176)
    Map batches = [large: [80, 10], medium: [40, 15], small: [10, 15], extreme: [5, 15]]

    prebuild() {
        buildProfile.addArtifactory([files: ['test.exe'], root: 'isecg-test-appbuild-local/sign_testfiles/digitalsign/'])
        reg.require(fileExists('test.exe'), 'test.exe was not downloaded from Artifactory')
    }

    @@0@@ {
        List all = []
        for (String b in batches.keySet()) {
            all.addAll(longNames('single', b, batches[b][0], batches[b][1]))
        }
        makeCopies('test.exe', all)
        log.info("Signing ${all.size()} long-named files in one call")
        signAndAssert(reg, all, [type: 'sha2'])
    }

    @@1@@ {
        signAndAssert(reg, makeCopies('test.exe', longNames('batch', 'large', batches.large[0], batches.large[1])), [type: 'sha2'])
    }

    @@2@@ {
        signAndAssert(reg, makeCopies('test.exe', longNames('batch', 'medium', batches.medium[0], batches.medium[1])), [type: 'sha2'])
    }

    @@3@@ {
        signAndAssert(reg, makeCopies('test.exe', longNames('batch', 'small', batches.small[0], batches.small[1])), [type: 'sha2'])
    }

    @@4@@ {
        signAndAssert(reg, makeCopies('test.exe', longNames('batch', 'extreme', batches.extreme[0], batches.extreme[1])), [type: 'sha2'])
    }
'''
JOBS.append(dict(
    name='Feature_LongFileNames', label='rhel81_latest', minutes=25,
    purpose="signing() splits a long command line so very many files with very long names are all signed (PDSBUIL-3176).",
    ported='orbit-validation@master:All signings/Signinglongfilesnames',
    notes=[
        "BUG FIXED: the old job computed sha1 before/after but its checkSigning closure was never called, so",
        "  it asserted nothing. Every check now asserts every file came back changed.",
        "BUG FIXED: the old job re-signed the already-signed files in the per-batch calls, so a no-op",
        "  would have looked fine. The single-call check and the batch checks now use separate copies.",
        "Old job used raw node('w2k16-orbit') (not buildnode, Windows, not provisionable on QA) and bat;",
        "  moved to buildnode on rhel81_latest with sh. The signing node still sees the long names.",
        "Old env.BUILDVERSION 'PDSBUIL-3176' replaced by the standard releaseVersion parameter.",
        "Note: in the old job the 'small' and 'extreme' batches used the same padding (x15); kept as-is.",
    ],
    params='',
    helpers=LONG_HELPERS,
    body=LONG_BODY,
    checks=[
        ('one sha2 call signs all 135 long-named files', ['smoke', 'hf', 'full']),
        ('sha2 signs a batch of 80 medium-length names', ['full']),
        ('sha2 signs a batch of 40 very long names', ['full']),
        ('sha2 signs a batch of 10 extremely long names', ['full']),
        ('sha2 signs the edge-case batch of 5 extremely long names', ['full']),
    ],
))

# ------------------------------------------------------------------------------------ Feature_Bulk
JOBS.append(dict(
    name='Feature_Bulk', label='rhel81_latest', minutes=15,
    purpose="signing() signs a bulk batch of files in a single call.",
    ported='orbit-validation@master:All signings/bulk-signing',
    notes=[
        "Old job called the deprecated shim signing.digitalSignSHA256(); ported to signing(type: 'sha2').",
        "Old parameter `copy` renamed fileCount (default 10, as before).",
        "The check now asserts every file came back changed (old job only timed the call).",
    ],
    params=input_param(EXE_ART, 'Artifactory path of the exe that is copied and signed.') +
           "        string(name: 'fileCount', defaultValue: '10', description: 'Number of files sent in one signing call.'),\n",
    helpers=LINUX_HELPERS,
    body=FETCH_ZIP.replace('@@ART@@', EXE_ART) + r'''
    @@0@@ {
        int count = (params.fileCount ?: '10').toInteger()
        List files = []
        for (int i = 1; i <= count; i++) {
            files << "bulk_sha2_${i}.exe".toString()
        }
        makeCopies(input, files)
        long t0 = System.currentTimeMillis()
        signAndAssert(reg, files, [type: 'sha2'])
        log.info("Signed ${count} files in ${(System.currentTimeMillis() - t0).intdiv(1000)} s")
    }
''',
    checks=[('sha2 signs a bulk batch of files in one call', ['smoke', 'hf', 'full'])],
))

# ---------------------------------------------------------------------------- Feature_MultiFileAws
AWS_NAMES = [
    "normal_file.exe", "file with spaces.exe", "file#with#hash.exe", "multiple.extensions.exe",
    "file_with_%_sign.exe", "\u6df7\u5408\u8bed\u8a00file\u540d.exe", "emojifile.exe", "very_long_file_length.exe",
    "file_with_#%_signs.exe", "file with spaces and #hash.exe", "file_with_%20_encoded_space.exe",
    "file_with_&_and_#_signs.exe", "#file_starting_with_hash.exe", "file_ending_with_hash#.exe",
    "file#with#multiple#hashes.exe", "file_#_with_#_spaced_#_hashes.exe", "%file_starting_with_percent.exe",
    "file_ending_with_percent%.exe", "file%with%multiple%percent_signs.exe", "file_%_with_%_spaced_%_percents.exe",
    "mix#of#hash#and%percent%signs.exe", "#%#%alternating#%#%signs.exe", "file_with_#_%_adjacent_signs.exe",
    "####file_with_many_leading_hashes.exe", "%%%%file_with_many_leading_percents.exe",
    "file_with_many_trailing_hashes####.exe", "file_with_many_trailing_percents%%%%.exe",
    "#file#name#with#hashes#throughout#.exe", "%file%name%with%percents%throughout%.exe",
    "file_#1_%2_#3_%4_numbered.exe", "#_%_#_%_#_%_pattern.exe", "strange##%%##%%file%%##%%##.exe",
    "MA-WIN%205.8.2%20Build%201010%20Package%20#1%20(ENU-LICENSED-RELEASE-MAIN-EMBEDDED).exe",
    "TIEServerMgmt_3.4.0_Build_174_Package_%231_%28ENU-LICENSED-RELEASE-MAIN%29.exe",
]
aws_list = ',\n'.join("            '%s'"% n.replace('.exe', '_1.exe') for n in AWS_NAMES)
JOBS.append(dict(
    name='Feature_MultiFileAws', label='rhel81_latest', minutes=15,
    purpose="signing(type: 'sha2') signs many files in one call whose names contain spaces, #, %, &, brackets and non-ASCII characters.",
    ported='orbit-validation@master:ENS-QA/aws_sign_test',
    notes=[
        "Old node mlos3_latest (broken on QA) -> rhel81_latest.",
        "BUG FIXED: old addArtifactory target \"${WORKSPACE}\\\\downloaded\" used a Windows separator on a Linux",
        "  node. Only test.exe was ever used, so only test.exe is fetched (old job fetched 9 files).",
        "Dropped: unused checkout of the personal repo daggarwa-test, and stashForUpload/uploadToArtifactory",
        "  of the signed files (publishing is not the capability under test; it polluted Artifactory).",
        "The check now asserts every file came back changed (old job only checked the call returned).",
    ],
    params=input_param(EXE_ART, 'Artifactory path of the exe that is copied under each special name.'),
    helpers=LINUX_HELPERS,
    body=FETCH_ZIP.replace('@@ART@@', EXE_ART) + r'''
    @@0@@ {
        // Names exactly as in the old job (each with a _1 suffix); they must reach the signing service intact.
        List names = [
''' + aws_list + r'''
        ]
        dir('multiple_copies') {
            makeCopies("../${input}", names)
            signAndAssert(reg, names, [type: 'sha2'])
        }
        archiveArtifacts(artifacts: 'multiple_copies/*.exe')   // a glob, because the names contain spaces
    }
''',
    checks=[('sha2 signs files whose names contain spaces, #, %, & and non-ascii characters', ['smoke', 'hf', 'full'])],
))


# =================================================================================== generate
def main():
    os.makedirs(os.path.join(REPO, 'Signing'), exist_ok=True)
    os.makedirs(os.path.join(REPO, 'catalog', '.parts'), exist_ok=True)
    next_id = FIRST_ID
    yaml = ['# Signing batch B (jar / android / mac / trustedCerts / feature jobs). Merged into catalog/Signing.yaml by the lead.',
            'jobs:']
    for j in JOBS:
        ids = []
        for _ in j['checks']:
            ids.append('SIGN-%03d' % next_id)
            next_id += 1
        checks = [(ids[i], t, tiers) for i, (t, tiers) in enumerate(j['checks'])]

        body = j['body']
        for i, (cid, title, _t) in enumerate(checks):
            token = '@@%d@@' % i
            assert body.count(token) == 1, (j['name'], token, body.count(token))
            body = body.replace(token, "reg.check('%s', '%s')" % (cid, title))
        assert '@@' not in body, j['name']

        init_checks = '\n'.join("            ['%s', '%s']," % (cid, t) for cid, t, _ in checks)
        notes = '\n'.join(' *   - ' + n if not n.startswith('  ') else ' *     ' + n.strip() for n in j['notes'])
        rng = ids[0] if len(ids) == 1 else '%s..%s' % (ids[0], ids[-1])
        ported_hdr = j.get('ported_header') or j['ported'].replace('@master:', '@master ').replace('@signing-changes:', '@signing-changes ')
        header_comment = '/*\n * Signing/%s - %s\n *\n * Checks: catalog/Signing.yaml (%s).\n * Ported from: %s\n * Port notes:\n%s\n */\n\n' % (
            j['name'], j['purpose'], rng, ported_hdr, notes)

        hdr = HEADER.replace('@@LABEL@@', j['label']) \
                    .replace('@@LABELDESC@@', j.get('label_desc', LINUX_LABEL_DESC)) \
                    .replace('@@PARAMS@@', j['params'])
        groovy = header_comment + hdr + '\n' + 'def buildProfile = new org.mcafee.orbitbuild()\n'
        if j.get('pre'):
            groovy += j['pre']
        groovy += j['helpers'] + '\n'
        groovy += "buildnode(params.buildNodeLabel ?: '%s') {\n" % j['label']
        groovy += "    def reg = loadRegressionLib()\n    reg.init(\n"
        groovy += "        component: 'Signing',\n        job: '%s',\n" % j['name']
        groovy += "        purpose: \"%s\",\n" % j['purpose'].replace('"', '\\"')
        groovy += "        checks: [\n%s\n        ],\n    )\n" % init_checks
        groovy += body.rstrip('\n') + '\n\n    reg.finish()\n}\n'
        with open(os.path.join(REPO, 'Signing', j['name'] + '.groovy'), 'w', encoding='utf-8', newline='\n') as f:
            f.write(groovy)

        status = j.get('status', 'regression')
        yaml.append('  %s:' % j['name'])
        yaml.append('    purpose: "%s"' % j['purpose'].replace('"', '\\"'))
        yaml.append('    file: Signing/%s.groovy' % j['name'])
        yaml.append('    node_label: %s' % j['label'])
        yaml.append('    expected_minutes: %d' % j['minutes'])
        yaml.append('    ported_from: "%s"' % j['ported'])
        yaml.append('    checks:')
        for cid, title, tiers in checks:
            yaml.append('      - id: %s' % cid)
            yaml.append('        title: "%s"' % title)
            yaml.append('        status: %s' % status)
            if status == 'incubating':
                yaml.append('        introduced_in: 4.25.0')
                yaml.append('        jira: PDSBUIL-3556')
            yaml.append('        tiers: [%s]' % ', '.join(tiers))
    with open(os.path.join(REPO, 'catalog', '.parts', 'Signing-B.yaml'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(yaml) + '\n')
    print('last id', 'SIGN-%03d' % (next_id - 1))


main()
