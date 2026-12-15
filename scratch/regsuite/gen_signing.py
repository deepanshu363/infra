"""Generates orbit-regression Signing jobs (patterned ones) + catalog/Signing.yaml from one spec.

Run: python gen_signing.py <orbit-regression root>
"""
import sys
from pathlib import Path

ROOT = Path(sys.argv[1])
SIGN = ROOT / "Signing"
SRC_MASTER = "orbit-validation@master:All signings/"
SRC_SC = "orbit-validation@signing-changes:All signings/"

HEADER = '''
// ---- Standard OrbitRegression header (keep identical in every job) ------------------------
properties([
    buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '10')),
    parameters([
        string(name: 'buildNodeLabel', defaultValue: 'rhel81_latest',
               description: 'Orbit build node label this job runs on (signing is service-side, so Linux is fine).'),
        string(name: 'releaseVersion', defaultValue: '0.0.1',
               description: 'Orbit release under test (e.g. 4.25.0). Becomes BUILDVERSION / Radar ComponentVersion.'),
        choice(name: 'debugLevel', choices: ['4', '3', '2', '1', '5'],
               description: 'pipeline-common log level (4 = debug).'),
        booleanParam(name: 'keepFailedNode', defaultValue: false,
                     description: 'Keep the build node alive if the build fails (for debugging).'),
        booleanParam(name: 'postToRadar', defaultValue: true,
                     description: "Post this build's check results to its Radar Test tab."),
@@EXTRA_PARAMS@@    ])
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

HELPERS = '''
// ---- Signing helpers (identical in every Signing job) --------------------------------------
/** Copies each source to <name>_<tag>[_<n>].<ext> so every signing call gets fresh, unsigned input. */
List<String> freshCopies(List<String> sources, String tag, int count = 1) {
    List<String> out = []
    for (String src in sources) {
        int dot = src.lastIndexOf('.')
        String base = dot > 0 ? src.substring(0, dot) : src
        String ext = dot > 0 ? src.substring(dot) : ''
        for (int i = 1; i <= count; i++) {
            String dst = base + '_' + tag + (count > 1 ? "_${i}" : '') + ext
            sh "cp -f '${src}' '${dst}'"
            out << dst
        }
    }
    return out
}

String sha256Of(String path) {
    return sh(script: "sha256sum '${path}' | cut -d' ' -f1", returnStdout: true).trim()
}

/** Runs sign(files); every file must still exist and differ from its unsigned input. Archives them. */
void requireSignedInPlace(def reg, List<String> files, Closure sign) {
    Map<String, String> before = [:]
    for (String f in files) { before[f] = sha256Of(f) }
    sign(files)
    for (String f in files) {
        reg.require(fileExists(f), "${f} is missing after signing")
        reg.require(sha256Of(f) != before[f], "${f} is unchanged after signing: no signature was applied")
    }
    archiveArtifacts(artifacts: files.join(','), fingerprint: false)
}
// --------------------------------------------------------------------------------------------
'''

COMMON_NOTE = "println debug lines dropped; deprecated archive -> archiveArtifacts; empty prepackage()/delivery() stages dropped."
FETCH_NOTE = ("Artifactory.server('TRELLIX_PROD').download(spec) at the top of buildnode -> "
              "buildProfile.addArtifactory in prebuild() (records the Radar dependency).")
FRESH_NOTE = "Every signing call signs its own fresh copies; each check asserts the files changed and archives them."

S, H, F = ["smoke", "hf", "full"], ["hf", "full"], ["full"]


def chk(cid, title, tag, call, tiers, count=None, body=None):
    return dict(id=cid, title=title, tag=tag, call=call, tiers=tiers, count=count, body=body)


JOBS = []


def job(**kw):
    kw.setdefault("node", "rhel81_latest")
    kw.setdefault("count", 1)
    kw.setdefault("gen", True)
    kw.setdefault("extra_params", "")
    kw.setdefault("extra_setup", "")
    JOBS.append(kw)


DIGI = "isecg-test-appbuild-local/sign_testfiles/digitalsign/"
CAB_CAT = ["test.cab", "test.cat"]

# ---------------------------------------------------------------- Windows_Sha2 (hand-written)
job(name="Windows_Sha2", gen=False, minutes=15, src=SRC_MASTER + "sha2.txt",
    purpose="signing(type: 'sha2') signs Windows files with every sha2 configuration and the skyhigh certificate.",
    checks=[
        chk("SIGN-001", "files are signed with the current sha2 certificate", "", "", S),
        chk("SIGN-002", "files are signed with the previous sha2 certificate", "", "", H),
        chk("SIGN-003", "files are signed with the next sha2 certificate", "", "", H),
        chk("SIGN-004", "files are signed with the test sha2 certificate", "", "", F),
        chk("SIGN-005", "files are signed with the current skyhigh certificate", "", "", H),
        chk("SIGN-006", "files are signed with the previous skyhigh certificate", "", "", F),
        chk("SIGN-007", "files are signed with the next skyhigh certificate", "", "", F),
        chk("SIGN-008", "deprecated digitalSignSHA256 shim signs with the current certificate", "", "", F),
        chk("SIGN-009", "deprecated digitalSignSHA256 shim honours upper-case certConfig previous, next and test", "", "", F),
        chk("SIGN-010", "deprecated digitalSignSHA256 shim accepts customCert in any letter case", "", "", F),
    ])


def shim_loop(call):
    return ("        for (String certConfig in ['CURRENT', 'PREVIOUS', 'NEXT']) {\n"
            "            requireSignedInPlace(reg, freshCopies(TEST_FILES, \"shim_${certConfig}\")) { f ->\n"
            f"                {call}\n"
            "            }\n"
            "        }\n")


# ---------------------------------------------------------------- Windows_Sha2Cs
job(name="Windows_Sha2Cs", minutes=10, src=SRC_MASTER + "sha2_cs.txt", root=DIGI, files=CAB_CAT,
    one_liner="signing(type: 'sha2_cs') cross-signs Windows files with the current, previous and next certificates.",
    purpose="signing(type: 'sha2_cs') cross-signs Windows files with the current, previous and next certificates.",
    notes=["The old job signed the SAME copies with signing() and then again with the deprecated "
           "signing.digitalSignSHA256(crossSign: true) shim, so one masked the other. " + FRESH_NOTE,
           "The shim was deliberately tested, so it stays as its own check (SIGN-014).",
           COMMON_NOTE],
    checks=[
        chk("SIGN-011", "files are cross-signed with the current sha2 certificate", "cs_current",
            "signing(type: 'sha2_cs', configuration: 'current', files: f)", S),
        chk("SIGN-012", "files are cross-signed with the previous sha2 certificate", "cs_previous",
            "signing(type: 'sha2_cs', configuration: 'previous', files: f)", F),
        chk("SIGN-013", "files are cross-signed with the next sha2 certificate", "cs_next",
            "signing(type: 'sha2_cs', configuration: 'next', files: f)", H),
        chk("SIGN-014", "deprecated digitalSignSHA256 crossSign shim signs with current, previous and next certificates",
            None, None, F, body=shim_loop("signing.digitalSignSHA256(files: f, crossSign: true, certConfig: certConfig)")),
    ])

# ---------------------------------------------------------------- Windows_Sha2CsPh
job(name="Windows_Sha2CsPh", minutes=10, src=SRC_MASTER + "sha2_csph.txt", root=DIGI, files=CAB_CAT,
    purpose="signing(type: 'sha2_csph') cross-signs with page hashes using the current, previous and next certificates.",
    notes=["The old job signed the SAME copies with signing() and then again with the deprecated "
           "signing.digitalSignSHA256(crossSign: true, pageHash: true) shim. " + FRESH_NOTE,
           "The shim was deliberately tested, so it stays as its own check (SIGN-018).",
           COMMON_NOTE],
    checks=[
        chk("SIGN-015", "files are cross-signed with page hashes using the current certificate", "csph_current",
            "signing(type: 'sha2_csph', configuration: 'current', files: f)", S),
        chk("SIGN-016", "files are cross-signed with page hashes using the next certificate", "csph_next",
            "signing(type: 'sha2_csph', configuration: 'next', files: f)", H),
        chk("SIGN-017", "files are cross-signed with page hashes using the previous certificate", "csph_previous",
            "signing(type: 'sha2_csph', configuration: 'previous', files: f)", F),
        chk("SIGN-018", "deprecated digitalSignSHA256 crossSign + pageHash shim signs with current, previous and next certificates",
            None, None, F,
            body=shim_loop("signing.digitalSignSHA256(files: f, crossSign: true, pageHash: true, certConfig: certConfig)")),
    ])

# ---------------------------------------------------------------- Windows_Sha2Ph
job(name="Windows_Sha2Ph", minutes=12, src=SRC_MASTER + "sha2_ph.txt", root=DIGI, files=CAB_CAT,
    purpose="signing(type: 'sha2_ph') signs Windows files with page hashes using every sha2 configuration.",
    notes=["The old job signed the SAME copies with signing() and then again with the deprecated "
           "signing.digitalSignSHA256(pageHash: true) shim. " + FRESH_NOTE,
           "The shim was deliberately tested, so it stays as its own check (SIGN-023), incl. TEST.",
           "The old job fetched 9 test files but only signed test.cab and test.cat; only those are fetched.",
           COMMON_NOTE],
    checks=[
        chk("SIGN-019", "files are signed with page hashes using the current certificate", "ph_current",
            "signing(type: 'sha2_ph', configuration: 'current', files: f)", S),
        chk("SIGN-020", "files are signed with page hashes using the previous certificate", "ph_previous",
            "signing(type: 'sha2_ph', configuration: 'previous', files: f)", F),
        chk("SIGN-021", "files are signed with page hashes using the next certificate", "ph_next",
            "signing(type: 'sha2_ph', configuration: 'next', files: f)", H),
        chk("SIGN-022", "files are signed with page hashes using the test certificate", "ph_test",
            "signing(type: 'sha2_ph', configuration: 'test', files: f)", F),
        chk("SIGN-023", "deprecated digitalSignSHA256 pageHash shim signs with current, previous, next and test certificates",
            None, None, F,
            body=("        for (String certConfig in ['CURRENT', 'PREVIOUS', 'NEXT', 'TEST']) {\n"
                  "            requireSignedInPlace(reg, freshCopies(TEST_FILES, \"shim_${certConfig}\")) { f ->\n"
                  "                signing.digitalSignSHA256(files: f, pageHash: true, certConfig: certConfig)\n"
                  "            }\n"
                  "        }\n")),
    ])

# ---------------------------------------------------------------- Windows_Platform
def plat(cid, title, typ, conf, tiers):
    tag = f"platform_{typ}_{conf}"
    return chk(cid, title, tag, f"signing(type: '{typ}', customCert: 'platform', configuration: '{conf}', files: f)", tiers)


job(name="Windows_Platform", minutes=15, src=SRC_MASTER + "PlatformSign.txt", root=DIGI, files=["test.exe"], count=2,
    purpose="signing() with customCert 'platform' signs .exe files for every sha2 variant the old job covered.",
    notes=["The old job only used the deprecated signing.PlatformSign shim. Each combination now calls "
           "signing(type: sha2|sha2_ph|sha2_cs|sha2_csph, customCert: 'platform'); the shim keeps one check (SIGN-033).",
           "Old bugs: 'PlatformSign_PH_NEXT_*' actually ran crossSign without pageHash (it is SIGN-030 here), "
           "the CSPH/NEXT block ran twice, and PH/CURRENT reused the CURRENT file names (archives overwrote). "
           "Unique combinations are kept, each once; no new combinations were added.",
           COMMON_NOTE + " " + FRESH_NOTE],
    checks=[
        plat("SIGN-024", "files are signed with the current platform certificate", "sha2", "current", S),
        plat("SIGN-025", "files are signed with the previous platform certificate", "sha2", "previous", F),
        plat("SIGN-026", "files are signed with the next platform certificate", "sha2", "next", H),
        plat("SIGN-027", "files are signed with page hashes using the current platform certificate", "sha2_ph", "current", H),
        plat("SIGN-028", "files are signed with page hashes using the previous platform certificate", "sha2_ph", "previous", F),
        plat("SIGN-029", "files are cross-signed with the previous platform certificate", "sha2_cs", "previous", F),
        plat("SIGN-030", "files are cross-signed with the next platform certificate", "sha2_cs", "next", F),
        plat("SIGN-031", "files are cross-signed with page hashes using the previous platform certificate", "sha2_csph", "previous", F),
        plat("SIGN-032", "files are cross-signed with page hashes using the next platform certificate", "sha2_csph", "next", F),
        chk("SIGN-033", "deprecated PlatformSign shim signs with the current platform certificate", "shim_current",
            "signing.PlatformSign(files: f)", F),
    ])

# ---------------------------------------------------------------- Windows_Ev
job(name="Windows_Ev", minutes=8, src=SRC_MASTER + "ev.txt", root=DIGI, files=["test.cab"], count=2,
    purpose="signing() with customCert 'evsign' EV-signs files with the current, next and previous certificates.",
    notes=["The old job only used the deprecated signing.EVSign shim; it now calls "
           "signing(type: 'sha2', customCert: 'evsign', ...) (what the shim dispatches to). The shim keeps SIGN-037.",
           FETCH_NOTE, COMMON_NOTE + " " + FRESH_NOTE],
    checks=[
        chk("SIGN-034", "files are EV-signed with the current certificate", "ev_current",
            "signing(type: 'sha2', customCert: 'evsign', configuration: 'current', files: f)", S),
        chk("SIGN-035", "files are EV-signed with the next certificate", "ev_next",
            "signing(type: 'sha2', customCert: 'evsign', configuration: 'next', files: f)", H),
        chk("SIGN-036", "files are EV-signed with the previous certificate", "ev_previous",
            "signing(type: 'sha2', customCert: 'evsign', configuration: 'previous', files: f)", F),
        chk("SIGN-037", "deprecated EVSign shim signs with the current certificate", "shim_current",
            "signing.EVSign(files: f)", F),
    ])

# ---------------------------------------------------------------- Windows_Hlk
job(name="Windows_Hlk", minutes=8, src=SRC_MASTER + "hlk.txt",
    root="isecg-test-appbuild-local/sign_testfiles/hlksign/", files=["mfeelam_ARMx64_1.0.0.918.hlkx"], count=2,
    purpose="signing(type: 'hlk_sign') signs HLK packages with the current, next and previous certificates.",
    notes=["The old job only used the deprecated signing.HLKSign shim; it now calls signing(type: 'hlk_sign'). "
           "The shim keeps SIGN-041.",
           FETCH_NOTE, COMMON_NOTE + " " + FRESH_NOTE],
    checks=[
        chk("SIGN-038", "hlkx packages are signed with the current certificate", "hlk_current",
            "signing(type: 'hlk_sign', configuration: 'current', files: f)", S),
        chk("SIGN-039", "hlkx packages are signed with the next certificate", "hlk_next",
            "signing(type: 'hlk_sign', configuration: 'next', files: f)", H),
        chk("SIGN-040", "hlkx packages are signed with the previous certificate", "hlk_previous",
            "signing(type: 'hlk_sign', configuration: 'previous', files: f)", F),
        chk("SIGN-041", "deprecated HLKSign shim signs with the current certificate", "shim_current",
            "signing.HLKSign(files: f)", F),
    ])

# ---------------------------------------------------------------- Windows_Ppl
job(name="Windows_Ppl", minutes=8, src=SRC_MASTER + "ppl.txt", root=DIGI, files=["test.exe"], count=2,
    purpose="signing(type: 'ppl_sign') PPL-signs .exe files with the current, previous and next certificates.",
    notes=["The old job only used the deprecated signing.PPLSigning shim; it now calls signing(type: 'ppl_sign'). "
           "The shim keeps SIGN-045.",
           COMMON_NOTE + " " + FRESH_NOTE],
    checks=[
        chk("SIGN-042", "files are PPL-signed with the current certificate", "ppl_current",
            "signing(type: 'ppl_sign', configuration: 'current', files: f)", S),
        chk("SIGN-043", "files are PPL-signed with the previous certificate", "ppl_previous",
            "signing(type: 'ppl_sign', configuration: 'previous', files: f)", F),
        chk("SIGN-044", "files are PPL-signed with the next certificate", "ppl_next",
            "signing(type: 'ppl_sign', configuration: 'next', files: f)", H),
        chk("SIGN-045", "deprecated PPLSigning shim signs with the current certificate", "shim_current",
            "signing.PPLSigning(files: f)", F),
    ])

# ---------------------------------------------------------------- Windows_PplPh
job(name="Windows_PplPh", minutes=8, src=SRC_MASTER + "ppl_ph.txt", root=DIGI, files=["test.exe"], count=2,
    purpose="signing(type: 'ppl_sign_ph') PPL-signs with page hashes using the current, previous and next certificates.",
    notes=["The old job only used the deprecated signing.PPLSigning(pageHash: true, crossSign: true) shim; "
           "it now calls signing(type: 'ppl_sign_ph'). The shim ignores crossSign (PPLSigning only maps pageHash), "
           "so crossSign is dropped. The shim keeps SIGN-049.",
           COMMON_NOTE + " " + FRESH_NOTE],
    checks=[
        chk("SIGN-046", "files are PPL-signed with page hashes using the current certificate", "pplph_current",
            "signing(type: 'ppl_sign_ph', configuration: 'current', files: f)", S),
        chk("SIGN-047", "files are PPL-signed with page hashes using the previous certificate", "pplph_previous",
            "signing(type: 'ppl_sign_ph', configuration: 'previous', files: f)", F),
        chk("SIGN-048", "files are PPL-signed with page hashes using the next certificate", "pplph_next",
            "signing(type: 'ppl_sign_ph', configuration: 'next', files: f)", H),
        chk("SIGN-049", "deprecated PPLSigning pageHash shim signs with the current certificate", "shim_current",
            "signing.PPLSigning(files: f, pageHash: true)", F),
    ])

# ---------------------------------------------------------------- Windows_Masign (hand-written)
job(name="Windows_Masign", gen=False, minutes=8, src=SRC_MASTER + "masign",
    purpose="signing(type: 'masign') creates a .sig for each MA XML file with the current, previous and next certificates.",
    checks=[
        chk("SIGN-050", "masign creates a .sig with the current certificate", "", "", S),
        chk("SIGN-051", "masign creates a .sig with the previous certificate", "", "", F),
        chk("SIGN-052", "masign creates a .sig with the next certificate", "", "", H),
        chk("SIGN-053", "deprecated MASigning shim creates a .sig with the current certificate", "", "", F),
    ])

# ---------------------------------------------------------------- Pcl
job(name="Pcl", minutes=8, src=SRC_MASTER + "pcl.txt",
    root="isecg-test-appbuild-local/sign_testfiles/pclsign/", files=["productcompatibilitylist.xml"],
    purpose="signing(type: 'pcl_sign') signs product compatibility list XML with the current, next and previous certificates.",
    notes=["The old job only used the deprecated signing.PCLSign shim; it now calls signing(type: 'pcl_sign'). "
           "The shim keeps SIGN-057. The current-config call still signs 4 files in one request, like the old job.",
           FETCH_NOTE, COMMON_NOTE + " " + FRESH_NOTE],
    checks=[
        chk("SIGN-054", "four pcl files in one request are signed with the current certificate", "pcl_current",
            "signing(type: 'pcl_sign', configuration: 'current', files: f)", S, count=4),
        chk("SIGN-055", "pcl files are signed with the next certificate", "pcl_next",
            "signing(type: 'pcl_sign', configuration: 'next', files: f)", H, count=2),
        chk("SIGN-056", "pcl files are signed with the previous certificate", "pcl_previous",
            "signing(type: 'pcl_sign', configuration: 'previous', files: f)", F, count=2),
        chk("SIGN-057", "deprecated PCLSign shim signs with the current certificate", "shim_current",
            "signing.PCLSign(files: f)", F, count=2),
    ])

# ---------------------------------------------------------------- Xml
job(name="Xml", minutes=10, src=SRC_MASTER + "xml.txt",
    root="isecg-test-appbuild-local/sign_testfiles/xmlsign/", files=["McAfee_Cloud_Redirect_GovCloud_Prod.xml"], count=2,
    purpose="signing(type: 'xml_sign') signs XML with the default and the platform certificate in every configuration the old job used.",
    notes=["The old job used the deprecated signing.XMLSign shim for the default certificate; it now calls "
           "signing(type: 'xml_sign'). The shim keeps SIGN-064.",
           "certificate: 'platform' (undocumented back-compat name) -> customCert: 'platform'.",
           FETCH_NOTE, COMMON_NOTE + " " + FRESH_NOTE],
    checks=[
        chk("SIGN-058", "xml files are signed with the current certificate", "xml_current",
            "signing(type: 'xml_sign', configuration: 'current', files: f)", S),
        chk("SIGN-059", "xml files are signed with the next certificate", "xml_next",
            "signing(type: 'xml_sign', configuration: 'next', files: f)", H),
        chk("SIGN-060", "xml files are signed with the previous certificate", "xml_previous",
            "signing(type: 'xml_sign', configuration: 'previous', files: f)", F),
        chk("SIGN-061", "xml files are signed with the next platform certificate", "xml_platform_next",
            "signing(type: 'xml_sign', customCert: 'platform', configuration: 'next', files: f)", F),
        chk("SIGN-062", "xml files are signed with the previous platform certificate", "xml_platform_previous",
            "signing(type: 'xml_sign', customCert: 'platform', configuration: 'previous', files: f)", F),
        chk("SIGN-063", "xml files are signed with the current platform certificate", "xml_platform_current",
            "signing(type: 'xml_sign', customCert: 'platform', configuration: 'current', files: f)", H),
        chk("SIGN-064", "deprecated XMLSign shim signs with the current certificate", "shim_current",
            "signing.XMLSign(files: f)", F),
    ])

# ---------------------------------------------------------------- Gpg
job(name="Gpg", minutes=8, src=SRC_MASTER + "gpg_signing_all",
    fetch=[("isecg-test-appbuild-local/sign_testfiles/rpmsign/", ["Unsigned_Test.rpm"]),
           ("isecg-test-appbuild-local/sign_testfiles/debsign/", ["Unsigned_Test.deb"])],
    purpose="signing() GPG-signs RPM (rpm_sign) and Debian (deb_sign) packages with the current certificate.",
    notes=["The old job only used the deprecated signing.signRPM / signing.signDeb shims; it now calls "
           "signing(type: 'rpm_sign' | 'deb_sign'). The shims keep SIGN-067.",
           "Node label mlos3_latest (broken on QA) -> rhel81_latest; signing is service-side.",
           "The old delivery() uploaded the signed packages to Artifactory (stashForUpload/uploadToArtifactory/"
           "publishBuildInfo). That tests Artifactory upload, not signing, and is dropped; the packages are archived.",
           FETCH_NOTE, FRESH_NOTE],
    checks=[
        chk("SIGN-065", "rpm package is gpg-signed with the current certificate", "current",
            "signing(type: 'rpm_sign', configuration: 'current', files: f)", S, body="RPM"),
        chk("SIGN-066", "deb package is gpg-signed with the current certificate", "current",
            "signing(type: 'deb_sign', configuration: 'current', files: f)", H, body="DEB"),
        chk("SIGN-067", "deprecated signRPM and signDeb shims sign packages with the current certificate", None, None, F,
            body=("        requireSignedInPlace(reg, freshCopies(RPM_FILES, 'shim')) { f ->\n"
                  "            signing.signRPM(filesToSign: f)\n"
                  "        }\n"
                  "        requireSignedInPlace(reg, freshCopies(DEB_FILES, 'shim')) { f ->\n"
                  "            signing.signDeb(filesToSign: f)\n"
                  "        }\n")),
    ])

# ---------------------------------------------------------------- RemoveTestSignature (hand-written)
job(name="Windows_RemoveSignatures", gen=False, minutes=8, src=SRC_MASTER + "removeTestSignatures",
    purpose="signing(removeExistingSignatures: true) re-signs an already-signed file; without it, signing an already-signed file fails.",
    checks=[
        chk("SIGN-068", "signing an already-signed file fails by default", "", "", H),
        chk("SIGN-069", "signing an already-signed file fails with removeExistingSignatures false", "", "", F),
        chk("SIGN-070", "removeExistingSignatures true re-signs an already-signed file", "", "", S),
    ])

# ---------------------------------------------------------------- Linux_Kernel (hand-written)
job(name="Linux_Kernel", gen=False, minutes=15, src=SRC_MASTER + "linuxKernalSign.txt",
    purpose="signing(type: 'linux_kernel_sign') appends a module signature to kernel modules in nested folders, repeatedly.",
    checks=[
        chk("SIGN-071", "kernel module in a nested folder is signed with the current certificate", "", "", S),
        chk("SIGN-072", "repeated kernel module signing requests all succeed", "", "", F),
    ])

# ---------------------------------------------------------------- Ovf
job(name="Ovf", minutes=10, src=SRC_MASTER + "ovf-signing",
    root="isecg-test-appbuild-local/sign_testfiles/ovfsign/", files=["MOVE-AV-AL_SVM_OVF_4.10.0.116.zip"],
    purpose="signing(type: 'ovf_sign') signs a zipped OVF appliance with the current certificate.",
    notes=["Node label mlos3_latest (broken on QA) -> rhel81_latest; the unused node loop and payload/debuglevel "
           "params are dropped.",
           "The old job signed the downloaded zip and asserted nothing; it now signs a copy and asserts it changed.",
           "Only 'current' is signed, like master (signing-changes adds 'prerelease'; not ported).",
           FETCH_NOTE, COMMON_NOTE],
    checks=[
        chk("SIGN-073", "ovf zip is signed with the current certificate", "current",
            "signing(type: 'ovf_sign', configuration: 'current', files: f)", S),
    ])

# ---------------------------------------------------------------- Ova
job(name="Ova", minutes=10, src=SRC_SC + "ova-signing",
    root="isecg-test-appbuild-local/sign_testfiles/ovfsign/", files=["eop-va.ova"],
    purpose="signing(type: 'ova_sign') signs an OVA appliance with the current certificate.",
    notes=["Exists only on the signing-changes branch.",
           "Node label mlos3_latest (broken on QA) -> rhel81_latest; the unused node loop and payload/debuglevel "
           "params are dropped.",
           "configuration 'CURRENT' -> 'current' (documented spelling).",
           FETCH_NOTE, COMMON_NOTE],
    checks=[
        chk("SIGN-074", "ova appliance is signed with the current certificate", "current",
            "signing(type: 'ova_sign', configuration: 'current', files: f)", S),
    ])


# ================================================================ render
def gq(s):
    return s.replace("\\", "\\\\").replace("'", "\\'")


def render(j):
    lines = []
    ids = [c["id"] for c in j["checks"]]
    lines.append("/*")
    lines.append(f" * Signing/{j['name']} - {j['purpose']}")
    lines.append(" *")
    lines.append(f" * Checks: catalog/Signing.yaml ({ids[0]}..{ids[-1]})." if len(ids) > 1
                 else f" * Checks: catalog/Signing.yaml ({ids[0]}).")
    lines.append(f" * Ported from: {j['src']}")
    lines.append(" * Port notes:")
    import textwrap
    for n in j["notes"]:
        wrapped = textwrap.wrap(n, 96)
        lines.append(" *   - " + wrapped[0])
        for w in wrapped[1:]:
            lines.append(" *     " + w)
    lines.append(" */")
    out = "\n".join(lines) + "\n"
    out += HEADER.replace("@@EXTRA_PARAMS@@", j["extra_params"])
    out += HELPERS
    out += "\ndef buildProfile = new org.mcafee.orbitbuild()\n\n"
    if "fetch" in j:  # Gpg
        out += "final List<String> RPM_FILES = ['Unsigned_Test.rpm']\n"
        out += "final List<String> DEB_FILES = ['Unsigned_Test.deb']\n"
    else:
        out += f"final String TEST_FILES_ROOT = '{j['root']}'\n"
        out += "final List<String> TEST_FILES = [" + ", ".join(f"'{gq(x)}'" for x in j["files"]) + "]\n"
    out += f"\nbuildnode(params.buildNodeLabel ?: '{j['node']}') {{\n"
    out += "    def reg = loadRegressionLib()\n"
    out += "    reg.init(\n"
    out += "        component: 'Signing',\n"
    out += f"        job: '{j['name']}',\n"
    out += f"        purpose: \"{j['purpose']}\",\n"
    out += "        checks: [\n"
    for c in j["checks"]:
        out += f"            ['{c['id']}', '{gq(c['title'])}'],\n"
    out += "        ],\n    )\n\n"
    out += "    prebuild() {\n"
    if "fetch" in j:
        for root, files in j["fetch"]:
            out += f"        buildProfile.addArtifactory([files: {'RPM_FILES' if 'rpm' in root else 'DEB_FILES'}, root: '{root}'])\n"
    else:
        out += "        buildProfile.addArtifactory([files: TEST_FILES, root: TEST_FILES_ROOT])\n"
    out += "    }\n"
    for c in j["checks"]:
        out += f"\n    reg.check('{c['id']}', '{gq(c['title'])}') {{\n"
        if c["body"] and c["call"] is None:
            out += c["body"]
        else:
            src = {"RPM": "RPM_FILES", "DEB": "DEB_FILES"}.get(c["body"], "TEST_FILES")
            cnt = c["count"] or j["count"]
            cnt_arg = f", {cnt}" if cnt != 1 else ""
            out += f"        requireSignedInPlace(reg, freshCopies({src}, '{c['tag']}'{cnt_arg})) {{ f ->\n"
            out += f"            {c['call']}\n"
            out += "        }\n"
        out += "    }\n"
    out += "\n    reg.finish()\n}\n"
    return out


def fix_fetch(text):
    # Groovy list literal for the Gpg fetch lines.
    return text.replace("['Unsigned_Test.rpm'].replace('\"', \"'\")", "['Unsigned_Test.rpm']") \
               .replace("['Unsigned_Test.deb'].replace('\"', \"'\")", "['Unsigned_Test.deb']")


def ystr(s):
    if any(ch in s for ch in ":#'\"{}[],&*!|>%@`") or s.strip() != s:
        return "'" + s.replace("'", "''") + "'"
    return s


def catalog():
    y = ["component: Signing", "area: SIGN",
         "purpose: signing() and its deprecated shims sign files through the Orbit signing service for every signing type, certificate and configuration.",
         "owner: QA (Deepanshu Aggarwal)", "jobs:",
         "  _RunAll:",
         "    purpose: Runs every Signing job; one result per job.",
         "    node_label: rhel81_latest",
         "    tiers: [full]"]
    for j in JOBS:
        y.append(f"  {j['name']}:")
        y.append(f"    purpose: {ystr(j['purpose'])}")
        y.append(f"    node_label: {j['node']}")
        y.append(f"    expected_minutes: {j['minutes']}")
        y.append(f"    ported_from: {ystr(j['src'])}")
        y.append("    checks:")
        for c in j["checks"]:
            y.append(f"      - id: {c['id']}")
            y.append(f"        title: {ystr(c['title'])}")
            y.append("        status: regression")
            y.append(f"        tiers: [{', '.join(c['tiers'])}]")
    return "\n".join(y) + "\n"


for j in JOBS:
    if j["gen"]:
        (SIGN / f"{j['name']}.groovy").write_bytes(fix_fetch(render(j)).encode("utf-8"))
(ROOT / "catalog" / "Signing.yaml").write_bytes(catalog().encode("utf-8"))
print("ok", len(JOBS), "jobs")
