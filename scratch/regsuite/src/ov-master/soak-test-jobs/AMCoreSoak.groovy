#!Groovy

/**
 * This is the initial AMCore jenkinsfile for Windows
 * ----------------------------------------------
 * - Controling job to build AMCORE from the AMCore components
 * - This will kick off the individual component jobs or pull from a specific previous component
 * -    build as required.
 * - Performs packaging.
 * - Performs AV scan of build files delivery
 * - Uploads executable file into Artifactory and publishes URL into Radar
 * - Radar results are published here:
 *   https://radar.qa.corp.mcafee.com/Solutions/Client%20Technology/1.0.0/AMCore/1.5/AMCore/1.5.0
 */
env.skipECM = true // this is to prevent MockECM from running
env.OrbitUseProdDependencies = true
buildProfile = new org.mcafee.orbitbuild()
env.DEBUGLEVEL = '4'

env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/AMCoreSoak"
env.ORBIT_TEST_JOB = true

env.EMAIL_ONLY_ON_FAILURE = true

String projName = 'AMCore'
// Bugzilla information
env.BugTrackingProductName = ""
env.BugTrackingProductVersion = ""
env.BugTrackingComponents = ""
String orbitOverrideString = "override for an Orbit dependency in the Orbit format, Major" +
        ".Minor.Patch,Build_No) e.g. " + env.BUILDVERSION + ".11(.1)"
String ecmOverrideString = "override for an eCM dependency in the eCMformat, VERSION.BUILD(" +
        ".PACKAGE) (major version, minor version, patch version, build number(, package number)) e.g." +
        env.BUILDVERSION + ".450(.4)"
String WHQLBranchOverrideString = "Enter the branch location for the WHQL files: branches/Winqual/1.2.0.1234"
String WHQLOverrideString = "Enter the build.package number you want to use as the WHQL base using format Major" +
        ".Minor.Patch,Build_No) e.g. " + env.BUILDVERSION + ".11.1"
String BuildOverrideString = "Override the build number rather than using latest + 1. For example, to repackage " + env.BUILDVERSION + ".198.1, use 198"


properties([
// commented out for testing
//        disableConcurrentBuilds(),
//pipelineTriggers([cron('H * * * *')]),
buildDiscarder(logRotator(artifactDaysToKeepStr: '2', artifactNumToKeepStr: '', daysToKeepStr:
        '3', numToKeepStr: '10')),
[$class: 'RebuildSettings', autoRebuild: false, rebuildDisabled: false],
parameters([
        choice(
                choices: "19.5.0\n19.4.0\n19.3.0\n",
                description: 'Version',
                name: 'BUILD_VERSION'
        ),
        string(defaultValue: '', description: 'Build number override' + BuildOverrideString, name:
                'BUILD_OVERRIDE'),
        string(defaultValue: '', description: 'KERNEL Override ' + orbitOverrideString, name:
                'KERNEL_OVERRIDE'),
        string(defaultValue: '', description: 'CONTENT 32-bit Override ' + orbitOverrideString, name:
                'CONTENT_OVERRIDE32'),
        string(defaultValue: '', description: 'CONTENT 64-bit Override ' + orbitOverrideString, name:
                'CONTENT_OVERRIDE64'),
        string(defaultValue: '', description: 'MAIN 32-bit Override ' + orbitOverrideString, name:
                'MAIN_OVERRIDE32'),
        string(defaultValue: '', description: 'MAIN 64-bit Override ' + orbitOverrideString, name:
                'MAIN_OVERRIDE64'),
        string(defaultValue: '', description: 'SCANNERS 32-bit Override ' + orbitOverrideString, name:
                'SCANNERS_OVERRIDE32'),
        string(defaultValue: '', description: 'SCANNERS 64-bit Override ' + orbitOverrideString, name:
                'SCANNERS_OVERRIDE64'),
        string(defaultValue: '', description: 'UPDATE 32-bit Override ' + ecmOverrideString, name:
                'UPDATE_OVERRIDE32'),
        string(defaultValue: '', description: 'UPDATE 64-bit Override ' + ecmOverrideString, name:
                'UPDATE_OVERRIDE64'),
        string(defaultValue: '19.5.0.5002', description: 'AmCore Third Party Override ' + ecmOverrideString,
                name: 'AMCoreThirdPartyOverride'),
        string(defaultValue: '19.5.0.169.7', description: 'VSCore Version.Build.Package Override' +
                ecmOverrideString, name: 'VSCORE_OVERRIDE'),
        string(defaultValue: '', description: 'AVEngine Version.Build.Package Override' +
                ecmOverrideString, name: 'AVENGINE_OVERRIDE'),
        string(defaultValue: '10.5.0.358.1', description: 'HostCommon Override ' + ecmOverrideString, name:
                'HOSTCOMMON_OVERRIDE'),
        string(defaultValue: '', description: 'WHQL NCore Files' + WHQLBranchOverrideString, name:
                'WHQL_NCORE'),
        string(defaultValue: '', description: 'WHQL Base Build.Pkg' + WHQLOverrideString, name:
                'WHQL_BUILDPKG'),
        string(defaultValue: 'fc169637da907ce300acedcbcc4ed09e094565c5', description: 'Source Branch Override\n' +
                'will be overwritten by WHQL_NCORE for WHQL_PACKAGE', name:
                'BRANCH_OVERRIDE'),
        booleanParam(defaultValue: false, description: 'Bullseye Build?', name: 'ENABLE_BULLSEYE'),
        booleanParam(defaultValue: false, description: 'Run Coverity Analysis?', name:
                'ENABLE_COVERITY'),
        booleanParam(defaultValue: false, description: 'Use updated Manifest.pl?', name:
                'PULL_NEW_MANIFEST'),
        booleanParam(defaultValue: false, description: 'Trigger TMS daily testing?', name:
                'TMS_DAILY_TESTING'),
        choice(
                choices: "BUILD_AND_PACKAGE\nWHQL_PACKAGE\n",
                description: 'Configuration type, default BUILD_AND_PACKAGE\n ' +
                        'Default JOB TYPE FOR AMCore. For AMCore we allow for \n' +
                        'BUILD_AND_PACKAGE,\n or WHQL_PACKAGE',
                name: 'PACKAGE_TYPE'
        ),
        string(defaultValue: 'w2k8_stable', description: 'Project Build Node Label', name:
                'projNodeLabel'),
        text(defaultValue:'', description: 'Description of the build', name:'COMMENT')
])
])
def defEnvVars(Map argList){

    String buildRoot = argList.buildRoot
    String sourceCodeDir = argList.sourceCodeDir
    String VSCOREDIR = buildRoot + "\\VSCore"
    String AVEngineDIR = buildRoot + "\\AVEngine"
    String HOSTCOMMONDIR = buildRoot + "\\HOSTCommon"

    env.VSCOREDIR = VSCOREDIR
    env.VSCORE = VSCOREDIR + "\\SDK"
    env.AVENGINE = AVEngineDIR + "\\include"
    env.AMCORE_PROJECT_LIST_FILE = "projectlist_amcore_kernel.txt"
    env.BLFRAMEWORK_SDK = HOSTCOMMONDIR + "\\sdk"
    env.CASPER_CORE_BASE = sourceCodeDir
    env.CASPERCORE_COMMON = sourceCodeDir + "\\common"
    env.CASPERCORE_EVENTMANAGER = sourceCodeDir + "\\event_manager"
    env.CASPERCORE_DYNAMIC_SCAN = sourceCodeDir + "\\dynamic_scan"
    env.CASPERCORE_CSDSCOMMON = sourceCodeDir + "\\csds_common"
    env.CASPERCORE_EXTERNALSCANNERS = sourceCodeDir + "\\external_scanners"
    env.CASPERCORE_CONTENT = sourceCodeDir + "\\content"
    env.CASPERCORE_NUCLEUSCORE = sourceCodeDir + "\\nucleus_core"
    env.CASPERCORE_AVSOLUTION = sourceCodeDir + "\\av_solution"
    env.CASPERCORE_SAMPLE_PROFILER = sourceCodeDir + "\\sample_profiler"
    env.CASPERCORE_COMMONSCAN = sourceCodeDir + "\\common_scan"
    env.CASPERCORE_RAIDEN_SCANNER = sourceCodeDir + "\\raiden_scanner"
    env.COVSRCDIR = sourceCodeDir
}

def GetBuildOverrides(Map argList) {
    def overridesMap = [:]

    def variableMap = [:]
    def String overrides = argList.buildRoot + "\\" + argList.projName + "\\ecm_components.env"
    def overrideString = readFile overrides
    log.info("prebuild() reading ecm_components.env :\n" + overrideString )
    def String[] lines = overrideString.split("\n")
    for(String each : lines) {
        if(!each.startsWith("REM") && each.size() > 0 && each.split("=").size() == 2)
        {
            variableMap[each.split("=")[0]] = each.split("=")[1].trim()
        }
    }
    if(utils.isNullOrEmptyString(params.VSCORE_OVERRIDE) &&
            variableMap.containsKey("_VSCOREVER_") &&
            variableMap.containsKey("_VSCOREBLD_") &&
            variableMap.containsKey("_VSCOREPKG_") ) {
        overridesMap['VSCORE_OVERRIDE'] = variableMap.get("_VSCOREVER_").trim() + "." + variableMap.get("_VSCOREBLD_").trim() + "." + variableMap.get("_VSCOREPKG_").trim()
    } else {
        overridesMap['VSCORE_OVERRIDE'] = params.VSCORE_OVERRIDE
    }

    if(utils.isNullOrEmptyString(params.HOSTCOMMON_OVERRIDE) &&
            variableMap.containsKey("_HOSTCOMMONVER_") &&
            variableMap.containsKey("_HOSTCOMMONBLD_") &&
            variableMap.containsKey("_HOSTCOMMONPKG_") ) {
        overridesMap['HOSTCOMMON_OVERRIDE'] = variableMap.get("_HOSTCOMMONVER_").trim() + "." + variableMap.get("_HOSTCOMMONBLD_").trim() + "." + variableMap.get("_HOSTCOMMONPKG_").trim()
    } else {
        overridesMap['HOSTCOMMON_OVERRIDE'] = params.HOSTCOMMON_OVERRIDE
    }

//  if(utils.isNullOrEmptyString(params.AVENGINE_OVERRIDE) &&
//      variableMap.containsKey("_AVENGINEVER_") &&
//      variableMap.containsKey("_AVENGINEBLD_") &&
//      variableMap.containsKey("_AVENGINEPKG_") ) {
//      env.AVENGINE_OVERRIDE = variableMap.get("_AVENGINEVER_").trim() + "." + variableMap.get("_AVENGINEBLD_").trim() + "." + variableMap.get("_AVENGINEPKG_").trim()
//  } else {
    overridesMap['AVENGINE_OVERRIDE'] = params.AVENGINE_OVERRIDE
//  }

    return overridesMap
}
env.BUILDVERSION = params.BUILD_VERSION
env._VERSION_ = params.BUILD_VERSION
// If the build number has been overridden by the configuration, set it here.
env.buildToPackage = params.BUILD_OVERRIDE ? params.BUILD_OVERRIDE : ""
env.ORBIT_JOB_TYPE = params.BUILD_OVERRIDE ?"PACKAGE":"BUILDANDPACKAGE"
env.KickOffComment = params.COMMENT ?:env.KickOffComment
buildnode(params.projNodeLabel) {
// Setup local variables
    global()
// Constants
    String buildRoot = env.WORKSPACE
    String amcKernel = "AMCORE_KERNEL"
    String amcContent = "AMCORE_CONTENT"
    String amcMain = "AMCORE_MAIN"
    String amcScanners = "AMCORE_SCANNERS"
    String amcUpdate = "AMCORE_UPDATE"
    String amcContent32 = "AMCORE_CONTENT32"
    String amcMain32 = "AMCORE_MAIN32"
    String amcScanners32 = "AMCORE_SCANNERS32"
    String amcUpdate32 = "AMCORE_UPDATE32"
    String amcContent64 = "AMCORE_CONTENT64"
    String amcMain64 = "AMCORE_MAIN64"
    String amcScanners64 = "AMCORE_SCANNERS64"
    String amcUpdate64 = "AMCORE_UPDATE64"
    String avEngine32 = "AVENGINE32"
    String avEngine64 = "AVENGINE64"
    String release32 = "release32"
    String release64 = "release64"
    String release = "release"
    // Using the PACKAGE_TYPE param, determine the ORBIT_JOB_TYPE
    String packageType = params.PACKAGE_TYPE ?: "BUILD_AND_PACKAGE"
    Boolean packageOnly = true
    // Set packageOnly false if BUILD_AND_PACKAGE selected
    packageOnly = packageType == "BUILD_AND_PACKAGE" ? false : true

    // Set WHQLPackage flag for use in packaging
    Boolean WHQLPackage = packageType == "WHQL_PACKAGE" ? true : false


    String contentBuildOverride32 = params.CONTENT_OVERRIDE32 ?: ""
    String contentBuildOverride64 = params.CONTENT_OVERRIDE64 ?: ""
    String kernelBuildOverride = params.KERNEL_OVERRIDE ?: ""
    String mainBuildOverride32 = params.MAIN_OVERRIDE32 ?: ""
    String mainBuildOverride64 = params.MAIN_OVERRIDE64 ?: ""
    String scannersBuildOverride32 = params.SCANNERS_OVERRIDE32 ?: ""
    String scannersBuildOverride64 = params.SCANNERS_OVERRIDE64 ?: ""
    String updateBuildOverride32 = params.UPDATE_OVERRIDE32 ?: ""
    String updateBuildOverride64 = params.UPDATE_OVERRIDE64 ?: ""

    // Verify required variables set if re-packaging
    if (packageType == "WHQL_PACKAGE") {
        env.packageType = "WHQL Package"
        env.ORBIT_JOB_TYPE = "PACKAGE"

        assert !utils.isNullOrEmptyString(params.KERNEL_OVERRIDE): "Must provide KERNEL_OVERRIDE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.CONTENT_OVERRIDE32): "Must provide CONTENT_OVERRIDE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.CONTENT_OVERRIDE64): "Must provide CONTENT_OVERRIDE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.MAIN_OVERRIDE32): "Must provide MAIN_OVERRIDE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.MAIN_OVERRIDE64): "Must provide MAIN_OVERRIDE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.SCANNERS_OVERRIDE32): "Must provide SCANNERS_OVERRIDE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.SCANNERS_OVERRIDE64): "Must provide SCANNERS_OVERRIDE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.UPDATE_OVERRIDE32): "Must provide UPDATE_OVERRIDE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.UPDATE_OVERRIDE64): "Must provide UPDATE_OVERRIDE for WHQL packaging"

        assert !utils.isNullOrEmptyString(params.WHQL_NCORE): "Must provide WHQL_NCORE for WHQL packaging"
        assert !utils.isNullOrEmptyString(params.WHQL_BUILDPKG): "Must provide WHQL_BUILDPKG for WHQL packaging"
    }

    String sourceCodeDir = buildRoot + '\\' + projName
    String packagingDir = buildRoot + "\\Packaging"
    String zipFilesDir = buildRoot + "\\ZipFiles"
    String zipFilesIntDir = buildRoot + "\\ZipFilesInt"
    String install32FilesDir = buildRoot + "\\Install32Files"
    String install64FilesDir = buildRoot + "\\Install64Files"

    // ************************************************************
    String VSCOREDIR = buildRoot + "\\VSCore"
    String AVEngineDIR = buildRoot + "\\AVEngine"
    String HOSTCOMMONDIR = buildRoot + "\\HOSTCommon"

    /**
     * Verify params
     * packageType - BUILD_AND_PACKAGE
     * -->
     *
     * packageType - WHQL_PACKAGE
     * -->
     *      BRANCH_OVERRIDE will be overwritten by WHQL_NCORE
     *      KERNEL_OVERRIDE ignored
     *      CONTENT_OVERRIDE ignored
     *      MAIN_OVERRIDE ignored
     *      SCANNERS_OVERRIDE ignored
     *      UPDATE_OVERRIDE ignored
     *      ENABLE_COVERITY ignored
     *      ENABLE_BULLSEYE ignored
     */

    defEnvVars([
            sourceCodeDir: sourceCodeDir,
            buildRoot: buildRoot
    ])
    // Setup environment variable strings for packaging directory structures
    // the base directory for MAIN build
    // Perl Scripts to run
    String controlManifest = "control_manifest.pl"
    String packagingManifest = "new_manifest.pl"
    String updateHashsScript = "update_hashes.pl"
    String gitSHA = ""

    def overridesMap = [:]

    prebuild() {
        // Checkout source code and dependencies

        log.info("Executing closure inside of prebuild().")

        gitSHA = buildProfile.addGIT([
                project    : 'shared/amcore',
                branch     : params.BRANCH_OVERRIDE,
                target     : projName
        ])

        overridesMap = GetBuildOverrides([
                buildRoot: buildRoot,
                projName: projName
        ])
    }
    compile() {
        log.info("Executing closure inside of compile().")

        // Ensure that we're pulling the same SHA 256 or tag for each component we're building.
        // AMCore_AMCore_v19.4.0_b25.1
        svnTagToCheckout = utils.isNullOrEmptyString(gitSHA)? "${projName}_${projName}_v${env.BUILDVERSION}_b${env.ORBIT_BUILD_NUMBER}" : gitSHA
        log.info("Setting svnTagToCheckout to : " + svnTagToCheckout)

        String amcKernelJob = '../Orbit_Soak_Tests/AMCORE_build'

        try {
            parallel(
                    'Kernel': {
                        if (utils.isNullOrEmptyString(params.KERNEL_OVERRIDE)) {
                            def buildDetails = build job: amcKernelJob,
                                    wait: true,
                                    parameters: [string(name: 'projNodeLabel', value: params.projNodeLabel),
                                                 string(name: 'BUILD_VERSION', value: env.BUILDVERSION),
                                                 string(name: 'Component', value: 'kernel'),
                                                 string(name: 'Processor', value: 'release'),
                                                 string(name: 'VSCORE_OVERRIDE', value: params.VSCORE_OVERRIDE),
                                                 string(name: 'HOSTCOMMON_OVERRIDE', value: params.HOSTCOMMON_OVERRIDE),
                                                 string(name: 'AVENGINE_OVERRIDE', value: params.AVENGINE_OVERRIDE),
                                                 string(name: 'BRANCH_OVERRIDE', value: svnTagToCheckout),
                                                 booleanParam(name: 'ENABLE_BULLSEYE', value: params.ENABLE_BULLSEYE),
                                                 booleanParam(name: 'ENABLE_COVERITY', value: params.ENABLE_COVERITY),
                                                 booleanParam(name: 'ENABLE_GIT', value: true)
                                    ]
                            kernelBuildOverride = env.BUILDVERSION + "," + buildDetails.displayName
                        }
                    }, failFast: false)

            if (utils.isNullOrEmptyString(kernelBuildOverride) ) {
                error "ERROR : kernelBuildOverride not set, AMCore_kernel component failed to compile."
            }
        }
        catch (err) {
            log.error("Amcore component failed to build : " + err.properties)
            error("ERROR : Amcore component failed to build : " + err.properties)
        }
    }
    prepackage() {
        // Tasks prior to packaging and delivery e.g.
        // Ensure that the required files are in the relevant folders for creation of the packaging.
        // Pull down any dependencies required for packaging.
        // This pulls down the artifacts from the component jobs which either ran during compile()
        // or from the override value.
        log.info("Executing closure inside of prepackage().")

        def vscoreObject = buildProfile.addECM([
                buildOverride       : overridesMap.VSCORE_OVERRIDE,
                project             : 'VSCORE',
                version             : env.BUILDVERSION,
                packageNumber       : 'latest',
                promotionStateNumber: '20',
                files               : [
                        ("VSCore SDK*.zip"): "dependencies\\"
                ]
        ])
//        def vscoreObject = buildProfile.addOrbit(
//                [
//                        buildOverride   : overridesMap.VSCORE_OVERRIDE,
//                        project         : "MPT",
//                        component       : "VSCORE",
//                        componentVersion: env.BUILDVERSION,
//                        files           : "VSCore SDK*.zip",
//                        targetLocation  : "dependencies\\"
//                ]
//        )
        def avEngine = buildProfile.addECM([
                buildOverride       : overridesMap.AVENGINE_OVERRIDE,
                project             : 'AVEngine',
                version             : '6010',
                language            : 'Multi-Language',
                packageNumber       : '4',
                promotionStateNumber: '300',
                files               : [
                        ("s*.zip"): "dependencies\\"
                ]
        ])
        AVENGINE_VER = avEngine.VERSION + "." + avEngine.BUILDNUMBER
        ziputils.unzipFile(
                [
                        files: [
                                [
                                        fileName : "dependencies\\VSCORE*.zip",
                                        targetDir: VSCOREDIR
                                ],
                                [
                                        fileName : "dependencies\\swin*.zip",
                                        targetDir: packagingDir + "\\" + avEngine32
                                ],
                                [
                                        fileName : "dependencies\\sa64*.zip",
                                        targetDir: packagingDir + "\\" + avEngine64
                                ]
                        ]
                ]
        )

        writeContentList([
                sourceCodeDir: sourceCodeDir,
                contentBuildOverride32: contentBuildOverride32,
                contentBuildOverride64: contentBuildOverride64,
                mainBuildOverride32: mainBuildOverride32,
                mainBuildOverride64: mainBuildOverride64,
                kernelBuildOverride: kernelBuildOverride,
                updateBuildOverride32: updateBuildOverride32,
                updateBuildOverride64: updateBuildOverride64,
                scannersBuildOverride32: scannersBuildOverride32,
                scannersBuildOverride64: scannersBuildOverride64,
                vscoreObject: vscoreObject,
                avEngine: avEngine,
                buildProfile: buildProfile
        ])

        if (WHQLPackage) {

            def splitVersion = params.WHQL_BUILDPKG.split(/\./)
            String WHQL_parent = splitVersion[0] + "." + splitVersion[1] + "." + splitVersion[2] + "," + splitVersion[3] + "," + splitVersion[4]

            content = buildProfile.addOrbit(
                    [
                            buildOverride   : WHQL_parent,
                            project         : "AMCore",
                            component       : "AMCore",
                            componentVersion: env.BUILDVERSION,
                            targetLocation  : "dependencies\\",
                            files           : "*.log"
                    ]
            )
            buildProfile.addGIT([
                    project    : 'newco/amcore-winqual',
                    branch     : params.WHQL_NCORE,
                    target     : "dependencies\\winqual"
            ])
            utils.runRobocopy([
                    src: "dependencies\\winqual\\nucleus_core\\winqual",
                    dest: "nucleus_core\\winqual",
                    file: "*.*",
                    flags: ""
            ])



        }
        dir(buildRoot) {
            makePackagingDirs(amcContent)
            makePackagingDirs(amcKernel)
            makePackagingDirs(amcMain)
            makePackagingDirs(amcScanners)
            makePackagingDirs(amcUpdate)
            makePackagingDirs(amcContent32)
            makePackagingDirs(amcMain32)
            makePackagingDirs(amcScanners32)
            makePackagingDirs(amcUpdate32)
            makePackagingDirs(amcContent64)
            makePackagingDirs(amcMain64)
            makePackagingDirs(amcScanners64)
            makePackagingDirs(amcUpdate64)
            makePackagingDirs(avEngine32)
            makePackagingDirs(avEngine64)
        }

        content32 = buildProfile.addOrbit(
                [
                        buildOverride   : "19.5.0,57",
                        project         : "AMCore",
                        component       : "AMCore_Content",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcContent + "*.zip",
                ]
        )
        content64 = buildProfile.addOrbit(
                [
                        buildOverride   : "19.5.0,58",
                        project         : "AMCore",
                        component       : "AMCore_Content",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcContent + "*.zip",
                ]
        )
        kernel = buildProfile.addOrbit(
                [
                        buildOverride   : "19.5.0,29",
                        project         : "AMCore",
                        component       : "AMCore_Kernel",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcKernel + "*.zip",
                ]
        )
        main32 = buildProfile.addOrbit(
                [
                        buildOverride   :  "19.5.0,56",
                        project         : "AMCore",
                        component       : "AMCore_Main",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcMain + "*.zip",
                ]
        )
        main64 = buildProfile.addOrbit(
                [
                        buildOverride   :  "19.5.0,57",
                        project         : "AMCore",
                        component       : "AMCore_Main",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcMain + "*.zip",
                ]
        )
        scanners32 = buildProfile.addOrbit(
                [
                        buildOverride   :  "19.5.0,58",
                        project         : "AMCore",
                        component       : "AMCore_Scanners",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcScanners + "*.zip",
                ]
        )
        scanners64 = buildProfile.addOrbit(
                [
                        buildOverride   :  "19.5.0,57",
                        project         : "AMCore",
                        component       : "AMCore_Scanners",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcScanners + "*.zip",
                ]
        )
        update32 = buildProfile.addOrbit(
                [
                        buildOverride   :  "19.5.0,60",
                        project         : "AMCore",
                        component       : "AMCore_Update",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcUpdate + "*.zip",
                ]
        )
        update64 = buildProfile.addOrbit(
                [
                        buildOverride   :  "19.5.0,59",
                        project         : "AMCore",
                        component       : "AMCore_Update",
                        componentVersion: env.BUILDVERSION,
                        targetLocation  : "dependencies\\",
                        files           : amcUpdate + "*.zip",
                ]
        )

        // Unzip components to directories for packaging
        ziputils.unzipFile([
                files: [
                        [
                                fileName : "dependencies\\" + amcContent + "*32.zip",
                                targetDir: packagingDir + "\\" + amcContent32
                        ],
                        [
                                fileName : "dependencies\\" + amcContent + "*64.zip",
                                targetDir: packagingDir + "\\" + amcContent64
                        ],
                        [
                                fileName : "dependencies\\" + amcKernel + "*.zip",
                                targetDir: packagingDir + "\\" + amcKernel
                        ],
                        [
                                fileName : "dependencies\\" + amcMain + "*32.zip",
                                targetDir: packagingDir + "\\" + amcMain32
                        ],
                        [
                                fileName : "dependencies\\" + amcMain + "*64.zip",
                                targetDir: packagingDir + "\\" + amcMain64
                        ],
                        [
                                fileName : "dependencies\\" + amcScanners + "*32.zip",
                                targetDir: packagingDir + "\\" + amcScanners32
                        ],
                        [
                                fileName : "dependencies\\" + amcScanners + "*64.zip",
                                targetDir: packagingDir + "\\" + amcScanners64
                        ],
                        [
                                fileName : "dependencies\\" + amcUpdate + "*32.zip",
                                targetDir: packagingDir + "\\" + amcUpdate32
                        ],
                        [
                                fileName : "dependencies\\" + amcUpdate + "*64.zip",
                                targetDir: packagingDir + "\\" + amcUpdate64
                        ]
                ]
        ]
        )

        // Setup the verdirExclusionsFile to use, and Execute verdir
        /** TODO - need to get a generic AMCore verdir file, which combines,
         *     CONTENT, KERNEL, MAIN, SCANNERS, UPDATE -
         *     # Build specific exclusions
         *     VSCore R Project dependency, files not under AMCore control
         *     HostCommon R Project dependency, files not under AMCore control
         *     openssl R Project dependency, files not under AMCore control
         *     Done:  AMCore_18.11.0_exclusions.txt
         *     Manually writing for now rather than do another git checkout.
         */
        String verdirExclusionsFile = "AMCore.txt"
        log.info("verdirExclusionsFile : " + verdirExclusionsFile)


        try {
            verdir.runVerdir([targetFile: verdirExclusionsFile, targetDir: sourceCodeDir])
            buildProfile.stashForUpload([includes: "verdir.log"])
            buildProfile.stashForUpload([includes: "verdir.exclusions"])
            buildProfile.stashForUpload([includes: "**\\" + verdirExclusionsFile])
        }
        catch (Throwable err) {
            log.error( "Verdir exclusion file not configured - " + err.message)
        }
    }

    packaging() {
        log.info("Executing closure inside of packaging().")
        // Create all the packages for AMCore. Run through control_manifest.pl to get each package required.
        // From this, create all the packages.
        String manifestEnv = sourceCodeDir
        String temporaryCabRoot = "temporaryCabRoot"

        def packagesToCreate = [ ]

        String WHQLName = ""
        if (WHQLPackage) {

            packagesToCreate = [
                    [ "AMCORE_INSTALL.X86_32.cpy",				"AMCORE_INSTALL.X86_32-Winqual.cpy",							"Intermediate32",		"No" ],
                    [ "AMCORE_INSTALL.X86_32-Winqual.XML",		"AMCORE_INSTALL.X86_32-Winqual.XML",							"Intermediate32",		"No" ],
                    [ "AMCORE_INSTALL.X86_64.cpy",				"AMCORE_INSTALL.X86_64-Winqual.cpy",							"Intermediate64",		"No" ],
                    [ "AMCORE_INSTALL.X86_64-Winqual.XML",		"AMCORE_INSTALL.X86_64-Winqual.XML",							"Intermediate64",		"No" ],
                    [ "AMCore_Content_Deployment.zip",			"AMCore_Content_Deployment.zip",								"ContDeplFiles",		"Yes" ],
                    [ "AMCore_MDBS_Core.zip",					"AMCore_MDBS_Core.zip",											"ContMDBSCoreFiles",	"Yes" ],
                    [ "AMCore_MDBS_Deployment.zip",				"AMCore_MDBS_Deployment.zip",									"ContMDBSDeplFiles",	"Yes" ],
                    [ "AMCore_MDBS_Other.zip",					"AMCore_MDBS_Other.zip",										"ContMDBSOtherFiles",	"Yes" ],
                    [ "Internal CasperCore SDK..cpy",			"Internal CasperCore SDK." + env.BUILDVERSION + "-Winqual.cpy",	"ZipFilesInt",			"No" ],
                    [ "Internal CasperCore SDK.-Winqual.zip",	"Internal CasperCore SDK." + env.BUILDVERSION + "-Winqual.zip",	"ZipFilesInt",			"Yes" ],
                    [ "CASPERCORE SDK..cpy",					"CASPERCORE SDK." + env.BUILDVERSION + "-Winqual.cpy",			"ZipFiles",				"No" ],
                    [ "CASPERCORE SDK.-Winqual.ZIP",			"CASPERCORE SDK." + env.BUILDVERSION + "-Winqual.ZIP",			"ZipFiles",				"Yes" ],
                    [ "CONTENT_SCANNER_INSTALL.ZIP",			"CONTENT_SCANNER_INSTALL.ZIP",									"ContScnFiles",			"Yes" ],
                    [ "AMCORE_INSTALL..X86_32.cpy",				"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_32.cpy",			"Install32Files",		"No" ],
                    [ "AMCORE_INSTALL..X86_32-Winqual.CAB",		"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_32-Winqual.CAB",	"Install32Files",		"Yes" ],
                    [ "AMCORE_INSTALL..X86_64.cpy",				"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_64.cpy",			"Install64Files",		"No" ],
                    [ "AMCORE_INSTALL..X86_64-Winqual.CAB",		"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_64-Winqual.CAB",	"Install64Files",		"Yes" ],
                    [ "AMCORE_OEM_CONTENT..CAB",				"AMCORE_OEM_CONTENT." + env.BUILDVERSION + ".CAB",				"InstallOEMFiles",		"Yes" ],
                    [ "AMCORE_INSTALL..X86_32.cpy",				"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_32-Winqual.cpy",	"Install32Files",		"No" ],
                    [ "AMCORE_INSTALL..X86_32-Winqual.ZIP",		"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_32-Winqual.ZIP",	"Install32Files",		"Yes" ],
                    [ "AMCORE_INSTALL..X86_64.cpy",				"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_64-Winqual.cpy",	"Install64Files",		"No" ],
                    [ "AMCORE_INSTALL..X86_64-Winqual.ZIP",		"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_64-Winqual.ZIP",	"Install64Files",		"Yes" ],
                    [ "AMCORE_OEM_CONTENT..ZIP",				"AMCORE_OEM_CONTENT." + env.BUILDVERSION + ".ZIP",				"InstallOEMFiles",		"Yes" ],
                    [ "AMCORE_INSTALL_PROD_QA.ZIP",				"AMCORE_INSTALL_PROD_QA.ZIP",									"ProductionQA",			"Yes" ],
                    [ "AMCORE_TELEMETRY_SDK.ZIP",				"AMCORE_TELEMETRY_SDK.ZIP",										"TelemetrySDK",			"Yes" ],
                    [ "PackageDefinition.zip",					"PackageDefinition.zip",										"PackageDefinition",	"Yes" ]
            ]
        } else {

            packagesToCreate = [
                    [ "AMCORE_INSTALL.X86_32.XML",				"AMCORE_INSTALL.X86_32.XML",									"Intermediate32",		"No" ],
                    [ "AMCORE_INSTALL.X86_64.XML",				"AMCORE_INSTALL.X86_64.XML",									"Intermediate64",		"No" ],
                    [ "AMCore_Content_Deployment.zip",			"AMCore_Content_Deployment.zip",								"ContDeplFiles",		"Yes" ],
                    [ "AMCore_MDBS_Core.zip",					"AMCore_MDBS_Core.zip",											"ContMDBSCoreFiles",	"Yes" ],
                    [ "AMCore_MDBS_Deployment.zip",				"AMCore_MDBS_Deployment.zip",									"ContMDBSDeplFiles",	"Yes" ],
                    [ "AMCore_MDBS_Other.zip",					"AMCore_MDBS_Other.zip",										"ContMDBSOtherFiles",	"Yes" ],
                    [ "Internal CasperCore SDK..zip",			"Internal CasperCore SDK." + env.BUILDVERSION + ".zip",			"ZipFilesInt",			"Yes" ],
                    [ "CASPERCORE SDK..ZIP",					"CASPERCORE SDK." + env.BUILDVERSION + ".ZIP",					"ZipFiles",				"Yes" ],
                    [ "CONTENT_SCANNER_INSTALL.ZIP",    		"CONTENT_SCANNER_INSTALL.ZIP",									"ContScnFiles",			"Yes" ],
                    [ "AMCORE_INSTALL..X86_32.CAB",				"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_32.CAB",			"Install32Files",		"Yes" ],
                    [ "AMCORE_INSTALL..X86_64.CAB",				"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_64.CAB",			"Install64Files",		"Yes" ],
                    [ "AMCORE_OEM_CONTENT..CAB",				"AMCORE_OEM_CONTENT." + env.BUILDVERSION + ".CAB",				"InstallOEMFiles",		"Yes" ],
                    [ "AMCORE_INSTALL..X86_32.ZIP",				"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_32.ZIP",			"Install32Files",		"Yes" ],
                    [ "AMCORE_INSTALL..X86_64.ZIP",				"AMCORE_INSTALL." + env.BUILDVERSION + ".X86_64.ZIP",			"Install64Files",		"Yes" ],
                    [ "AMCORE_OEM_CONTENT..ZIP",				"AMCORE_OEM_CONTENT." + env.BUILDVERSION + ".ZIP",				"InstallOEMFiles",		"Yes" ],
                    [ "AMCORE_INSTALL_PROD_QA.ZIP",				"AMCORE_INSTALL_PROD_QA.ZIP",									"ProductionQA",			"Yes" ],
                    [ "AMCORE_TELEMETRY_SDK.ZIP",				"AMCORE_TELEMETRY_SDK.ZIP",										"TelemetrySDK",			"Yes" ],
                    [ "PackageDefinition.zip",					"PackageDefinition.zip",										"PackageDefinition",	"Yes" ]
            ]
        }

        def packageFiles = []
        def pkgType = []
        String pkgDir = ""
        String archivePkgFlag = "no"

        String origPkgName = ""
        // Loop through packages listed in controlManifest
        for (each in packagesToCreate) {
            PACKAGENAME = each[0].trim() // the base directory of the UPDATE build
            origPkgName = each[1] // zip & cab files will be renamed to origPkgName for delivery
            PACKAGENAME = PACKAGENAME.toLowerCase()
            // set to lowercase for createzip functionality later.
            pkgDir = each[2]
            archivePkgFlag = each[3].trim()
            archivePkgFlag = archivePkgFlag.toLowerCase()

            bat 'if not exist ' + pkgDir + ' mkdir ' + pkgDir

            // manifestEnv is a string of environment varibales which are passed to the manifest perl script as
            // paramaters
            manifestEnv = getManifestEnv([
                    packagingDir: packagingDir,
                    sourceCodeDir: sourceCodeDir,
                    buildRoot: buildRoot,
                    packageType: packageType,
                    packageName: PACKAGENAME,
                    avengineVersion: AVENGINE_VER
            ])

            packageFiles = packageFiles + each[1]
            def packages
            dir(buildRoot + "\\" + projName + '\\av_solution') {
                packages = manifest.processManifestMultidimensional(packagingManifest, manifestEnv)
            }

            // Process packagingManifest for each package listed in controlManifest.
            // Copy the files to the required destination for packaging
            String copyCmd = ""
            for (i = 0; i < packages.size(); i++) {
                copyCmd = "echo f | xcopy /Y " + packages[i][0] + " " + packages[i][1]
                bat copyCmd
            }

            // generate xml files by executing updateHashsScript
            if (PACKAGENAME.contains("xml")) {
                String updateHashsParams = " nowinqual " + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + " " + AVENGINE_VER
                if (WHQLPackage) {
                    updateHashsParams = " winqual " + params.WHQL_BUILDPKG + " " + AVENGINE_VER
                }

                dir(buildRoot + "\\" + pkgDir) {
                    def returnStatus = utils.silentCmdWithStatus(global.path.WIN_PERL_EXE + ' ' +
                            updateHashsScript +  updateHashsParams)

                    if (returnStatus == 0) {
                        log.info('Create Hashes ok')
                    } else {
                        log.error('Failed to create hashes')
                        error("ERROR : Failed to create hashes")
                    }
                }
            }
            // generate cab file & sign the file.
            if (PACKAGENAME.contains("cab")) {
                bat 'if not exist ' + temporaryCabRoot + ' mkdir ' + temporaryCabRoot
                String fileLoc = buildRoot + "\\" + pkgDir
                utils.runCabArcOnFiles(origPkgName, fileLoc, temporaryCabRoot)

                def filesToSign = []
                dir(temporaryCabRoot) {
                    filesToSign = filesToSign + origPkgName
                }
                bat 'move \"' + temporaryCabRoot + '\\' + origPkgName + "\" \"" + buildRoot + "\\" + origPkgName + "\""
            }
            // generate zip file
            if (PACKAGENAME.contains("zip")) {
                dir(pkgDir) {
                    ziputils.createZip([
                            fileName: PACKAGENAME,
                            input   : "."
                    ])
                    bat 'move \"' + PACKAGENAME + "\" \"" + buildRoot + "\\" + origPkgName + "\""
                }
            }

            // archive files for delivery
            dir(buildRoot) {
                if (archivePkgFlag.equals("yes")) {
                    archive origPkgName
                    buildProfile.stashForUpload([includes: origPkgName])
                }
            }
        }
    }

    delivery() {
        // Archive and upload artifacts into Artifactory

        log.info("Executing closure inside of delivery().")

        // This method body has been deleted to prevent unecessary Artifactory/Radar uploads.
    }
//    TriggerFileJob([
//        projName: projName,
//        projNodeLabel: params.projNodeLabel,
//        TMS_DAILY_TESTING: params.TMS_DAILY_TESTING,
//    ])
}

void TriggerFileJob(Map argList)
{
    //Trigger Job to create trigger file for BVT
    String triggerJob = argList.projName + '/AMCore-Smoke_Test/Create_Trigger'
    def splitVersion = env.ORBIT_BUILD_NUMBER.split(/\./)
    int versionSize = splitVersion.size()
    String buildNum = splitVersion[versionSize - 2]
    String pkgNum = splitVersion[versionSize - 1]

    try {
        def buildDetails = build job: triggerJob,
                wait: false,
                parameters: [string(name: 'projNodeLabel', value: argList.projNodeLabel),
                             string(name: 'versionNum', value: env.BUILDVERSION),
                             string(name: 'buildNum', value: buildNum),
                             string(name: 'packageNum', value: pkgNum),
                             booleanParam(name: 'TMS_DAILY_TESTING', value: argList.TMS_DAILY_TESTING)
                ]
    }
    catch (err) {
        log.error("Amcore component failed to build : " + err.properties)
        error("ERROR : Amcore component failed to build : " + err.properties)
    }
}

/**
 *  Creates the required directories if they don't already exist in the required base directory @projDir for packaging
 * @param projDir
 */
void makePackagingDirs(String projDir) {
    bat 'if not exist Packaging mkdir Packaging'
    dir("Packaging") {
        bat 'if not exist ' + projDir + ' mkdir ' + projDir
    }
}


void writeContentList(Map argList) {
    String shaDir = 'sha'
    String sourceCodeDir = argList.sourceCodeDir
    String contentBuildOverride32 = argList.contentBuildOverride32
    String contentBuildOverride64 = argList.contentBuildOverride64
    String mainBuildOverride32 = argList.mainBuildOverride32
    String mainBuildOverride64 = argList.mainBuildOverride64
    String kernelBuildOverride = argList.kernelBuildOverride
    String updateBuildOverride32 = argList.updateBuildOverride32
    String updateBuildOverride64 = argList.updateBuildOverride64
    String scannersBuildOverride32 = argList.scannersBuildOverride32
    String scannersBuildOverride64 = argList.scannersBuildOverride64
    Map vscoreObject = argList.vscoreObject
    Map avEngine = argList.avEngine
    def buildProfile = argList.buildProfile

    String appendConsumed = '>> ConsumedComp.txt'
    String prependConsumed = '> ConsumedComp.txt'

    utils.silentCmdWithStatus('mkdir sha')
    utils.silentCmdWithStatus('copy ' + sourceCodeDir + '\\av_solution\\InstallScripts\\update_hashes.pl sha\\')
    utils.silentCmdWithStatus('copy ' + sourceCodeDir + '\\tools\\sha256deep.exe sha\\')
    utils.silentCmdWithStatus('copy ' + sourceCodeDir + '\\av_solution\\InstallScripts\\mfeavsconfig.xml sha\\')
    utils.silentCmdWithStatus('copy ' + sourceCodeDir + '\\av_solution\\InstallScripts\\mfeavsinst_sc.xml sha\\')
    utils.silentCmdWithStatus('echo Consumed Components for AMCore ' + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + prependConsumed)
    utils.silentCmdWithStatus('echo AMCore-Content 32-bit ' + env.BUILDVERSION + " " + contentBuildOverride32 + appendConsumed)
    utils.silentCmdWithStatus('echo AMCore-Content 64-bit ' + env.BUILDVERSION + " " + contentBuildOverride64 + appendConsumed)
    utils.silentCmdWithStatus('echo AMCore-MAIN 32-bit ' + env.BUILDVERSION + " " + mainBuildOverride32 + appendConsumed)
    utils.silentCmdWithStatus('echo AMCore-MAIN 64-bit ' + env.BUILDVERSION + " " + mainBuildOverride64 + appendConsumed)
    utils.silentCmdWithStatus('echo AMCore-KERNEL ' + env.BUILDVERSION + " " + kernelBuildOverride + appendConsumed)
    utils.silentCmdWithStatus('echo AMCore-UPDATE 32-bit ' + env.BUILDVERSION + " " + updateBuildOverride32 + appendConsumed)
    utils.silentCmdWithStatus('echo AMCore-UPDATE 64-bit ' + env.BUILDVERSION + " " + updateBuildOverride64 + appendConsumed)
    utils.silentCmdWithStatus('echo AMCore_SCANNERS 32-bit ' + env.BUILDVERSION + " " + scannersBuildOverride32 + appendConsumed)
    utils.silentCmdWithStatus('echo AMCore_SCANNERS 64-bit ' + env.BUILDVERSION + " " + scannersBuildOverride64 + appendConsumed)
    utils.silentCmdWithStatus('echo VSCORE ' + vscoreObject.VERSION + " " + vscoreObject.BUILDNUMBER + appendConsumed)
    utils.silentCmdWithStatus('echo AVEngine ' + avEngine.VERSION + " " + avEngine.BUILDNUMBER + "." + avEngine.PACKAGENUMBER + appendConsumed)
    buildProfile.stashForUpload([includes: "ConsumedComp.txt"])

}

String getManifestEnv(Map argList) {
    String amcKernel = "AMCORE_KERNEL"
    String amcContent32 = "AMCORE_CONTENT32"
    String amcMain32 = "AMCORE_MAIN32"
    String amcScanners32 = "AMCORE_SCANNERS32"
    String amcUpdate32 = "AMCORE_UPDATE32"
    String amcContent64 = "AMCORE_CONTENT64"
    String amcMain64 = "AMCORE_MAIN64"
    String amcScanners64 = "AMCORE_SCANNERS64"
    String amcUpdate64 = "AMCORE_UPDATE64"
    String avEngine32 = "AVENGINE32"
    String avEngine64 = "AVENGINE64"
    String VSCOREDIR = argList.buildRoot + "\\VSCore"

    String MAINDIR = argList.packagingDir + "\\" + amcMain64
    // the base directory for KERNEL build
    String KERNDIR = argList.packagingDir + "\\" + amcKernel
    // the base directory for external_scanners
    String ENGINEDIR = argList.sourceCodeDir + "\\" + "external_scanners"
    // the base directory of the vscore SDK.
    String VSCORE = VSCOREDIR + "\\SDK"
    // the base directory of the CONTENT build
    String CONTENTDIR = argList.packagingDir + "\\" + amcContent64
    // the base directory of the UPDATE build
    String PACKAGENAME = argList.packageName
    // the base directory of the METRO build
    String METRODIR = argList.sourceCodeDir + "\\" + "external_scanners"
    // the base directory of the SCANNERS build
    String SCANNERSDIR = argList.packagingDir + "\\" + amcScanners64
    // the base directory of the UPDATE build
    String UPDATEDIR = argList.packagingDir + "\\" + amcUpdate64

    String SAMPLEDIR = argList.packagingDir

    String MAINDIR32 = argList.packagingDir + "\\" + amcMain32
    String MAINDIR64 = argList.packagingDir + "\\" + amcMain64
    String KERNDIR32 = KERNDIR
    String KERNDIR64 = KERNDIR
    String ENGINEDIR32 = argList.sourceCodeDir + "\\" + "external_scanners"
    String ENGINEDIR64 = argList.sourceCodeDir + "\\" + "external_scanners"
    String VSCORE32 = VSCORE
    String VSCORE64 = VSCORE
    String CONTENTDIR32 = argList.packagingDir + "\\" + amcContent32
    String CONTENTDIR64 = argList.packagingDir + "\\" + amcContent64
    String SAMPLEDIR32 = argList.packagingDir
    String SAMPLEDIR64 = argList.packagingDir
    String SCANNERSDIR32 = argList.packagingDir + "\\" + amcScanners32
    String SCANNERSDIR64 = argList.packagingDir + "\\" + amcScanners64
    String UPDATEDIR32 = argList.packagingDir + "\\" + amcUpdate32
    String UPDATEDIR64 = argList.packagingDir + "\\" + amcUpdate64
    String AVENGINE32 = argList.packagingDir + "\\" + avEngine32
    String AVENGINE64 = argList.packagingDir + "\\" + avEngine64
    String AVENGINE_VER = argList.avengineVersion

    String manifestEnv = argList.buildRoot + " " +
            MAINDIR + " " +
            KERNDIR + " " +
            ENGINEDIR + " " +
            VSCORE + " " +
            CONTENTDIR + " " +
            "\"" + PACKAGENAME + "\" " + // Updated to wrap PACKAGENAME in "" to pass as a single param.
            SAMPLEDIR + " " +
            METRODIR + " " +
            SCANNERSDIR + " " +
            UPDATEDIR + " " +
            MAINDIR32 + " " +
            MAINDIR64 + " " +
            KERNDIR32 + " " +
            KERNDIR64 + " " +
            ENGINEDIR32 + " " +
            ENGINEDIR64 + " " +
            VSCORE32 + " " +
            VSCORE64 + " " +
            CONTENTDIR32 + " " +
            CONTENTDIR64 + " " +
            SAMPLEDIR32 + " " +
            SAMPLEDIR64 + " " +
            SCANNERSDIR32 + " " +
            SCANNERSDIR64 + " " +
            UPDATEDIR32 + " " +
            UPDATEDIR64 + " " +
            AVENGINE32 + " " +
            AVENGINE64 + " " +
            AVENGINE_VER

    return manifestEnv
}
