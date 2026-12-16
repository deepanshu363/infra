#!Groovy
/**
 * This is the initial AMCore_kernel jenkinsfile for Windows
 * ----------------------------------------------
 * - Checks
 * - Runs Bullseye and Coverity analysis
 * - Performs dual signing of the executable file
 * - Packages artifacts in a zip file format
 * - Performs AV scan of build files pre-delivery
 * - Uploads executable file into Artifactory and publishes URL into Radar
 * - Radar results are published here:
 *   https://radar.qa.corp.mcafee.com/Solutions/Dynamic%20Endpoint/3.0.0/GWYR/0.9/GWYR/1.0.0
 */
buildProfile = new org.mcafee.orbitbuild()
env.DEBUGLEVEL = '4'

env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/AMCORE_build"
env.ORBIT_TEST_JOB = true

env.EMAIL_ONLY_ON_FAILURE = true
env.skipECM = true // this is to prevent MockECM from running
env.OrbitUseProdDependencies = false
env.BugTrackingProductName = ""
env.BugTrackingProductVersion = ""
env.BugTrackingComponents = ""
String ecmOverrideString = "override for an eCM dependency in the eCMformat, VERSION.BUILD(" +
        ".PACKAGE) (major version, minor version, patch version, build number(, package number)) e.g." +
        env.BUILDVERSION + ".450(.4)"

properties(
        [
                //        disableConcurrentBuilds(),
                buildDiscarder(
                        logRotator(
                                artifactDaysToKeepStr: '2',
                                artifactNumToKeepStr: '',
                                daysToKeepStr: '3',
                                numToKeepStr: '10'
                        )
                ),
                [
                        $class: 'RebuildSettings',
                        autoRebuild: false,
                        rebuildDisabled: false],
                parameters(
                        [
                                choice(
                                        choices: "19.5.0\n19.4.0\n19.3.0\n19.2.0\n",
                                        description: 'Version',
                                        name: 'BUILD_VERSION'
                                ),
                                choice( choices: "content\nkernel\nmain\nscanners\nupdate\n",
                                        description: "Project to build content|kernel|main|scanners|update",
                                        name: 'Component'
                                ),
                                choice( choices: "32\n64\nrelease\n",
                                        description: "Platform to build 32|64|release",
                                        name: 'Processor'
                                ),
                                string(defaultValue: '19.5.0.5002',
                                        description: 'AmCore Third Party Override ' + ecmOverrideString,
                                        name: 'AMCoreThirdPartyOverride'
                                ),
                                string(defaultValue: '19.5.0.156.1',
                                        description: 'VSCore Override ' + ecmOverrideString, name:
                                        'VSCORE_OVERRIDE'
                                ),
                                string(defaultValue: '10.5.0.358.1',
                                        description: 'HostCommon Override ' + ecmOverrideString, name:
                                        'HOSTCOMMON_OVERRIDE'
                                ),
                                string(defaultValue: '',
                                        description: 'AVEngine Override ' + ecmOverrideString, name:
                                        'AVENGINE_OVERRIDE'
                                ),
                                string(defaultValue: 'AMCore_RTQA_19.5.0.50',
                                        description: 'Source Branch Override', name:
                                        'BRANCH_OVERRIDE'
                                ),
                                booleanParam(defaultValue: false,
                                        description: 'Bullseye Build?',
                                        name: 'ENABLE_BULLSEYE'
                                ),
                                booleanParam(defaultValue: false,
                                        description: 'Run Coverity Analysis?',
                                        name: 'ENABLE_COVERITY'
                                ),
                                booleanParam(defaultValue: false,
                                        description: 'Use updated Manifest.pl?',
                                        name:'PULL_NEW_MANIFEST'
                                ),
                                booleanParam(defaultValue: true,
                                        description: 'Use GIT?',
                                        name:'ENABLE_GIT'
                                ),
                                string(defaultValue: 'w2k8_stable',
                                        description: 'Project Build Node Label',
                                        name: 'projNodeLabel'
                                ),
                        ])
        ])

def splitVersion = params.BUILD_VERSION.split(/\./)
env.MAJOR = splitVersion[0].trim()
env.MINOR = splitVersion[1].trim()
env.PATCH = splitVersion[2].trim()
env.BUILDVERSION = params.BUILD_VERSION

buildnode(projNodeLabel) {
    // Setup local variables

    global()
    def buildRoot = env.WORKSPACE
    String component = params?.Component.toLowerCase() ?: "kernel"
    String projName = 'AMCORE_' + component.toUpperCase()
    String target = "release"
    boolean enableCoverity = params.ENABLE_COVERITY
    boolean enableBullseye = params.ENABLE_BULLSEYE
    String componentToBuild = params?.Component.toLowerCase() ?: "kernel"
    boolean dependsAVEngine = false
    boolean dependsHostCommon = false
    boolean dependsVSCore = true
    boolean dependsThirdParty = false
    switch (params.Processor) {
        case ['32']:
            target = "release32"
            enableCoverity = false
            break
        case ['64']:
            target = "release64"
            break
        default:
            target = "release"
            break
    }
    switch (componentToBuild) {
        case ['content']:
            break
        case ['kernel']:
            break
        case ['main']:
            dependsHostCommon = true
            dependsAVEngine = true
            break
        case ['scanners']:
            dependsAVEngine = true
            dependsHostCommon = true
            dependsThirdParty = true
            break
        case ['update']:
            dependsAVEngine = true
            dependsThirdParty = true
            break
    }

    String sourceCodeDir = buildRoot + '\\' + projName
    String manifestEnv = sourceCodeDir + " " + projName + " " + target
    String fileName = projName + "_" + target
    String logName = fileName + '.log'
    String destDir = sourceCodeDir + "\\" + target
    String signingManifestEnv = sourceCodeDir + " " + target
    // ************************************************************
    String VSCOREDIR = buildRoot + "\\VSCore"
    String AVEngineDIR = buildRoot + "\\AVEngine"
    String HOSTCOMMONDIR = buildRoot + "\\HOSTCommon"

    String MSVSTUDIO = "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0"
    String MSSDK = "C:\\Program Files (x86)\\Microsoft SDKs\\Windows\\v7.1A"
    String MSSDK_WIN8 = "C:\\Program Files (x86)\\Windows Kits\\8.1"

    String WINKITS_81 = "C:\\Program Files (x86)\\Windows Kits\\8.1"
    String MSVS2012 = "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0\\VC"
    String MSVS2003 = "E:\\Tools\\Microsoft Visual Studio .NET 2003\\SDK\\v1.1"

    String DOTNET_30319 = "C:\\Windows\\Microsoft.NET\\Framework\\v4.0.30319;"

    String MSSDK_LIB = MSSDK + "\\lib;"
    String MSVS2012_LIB = MSVS2012 + "\\LIB;"
    String MSVS2012_ALIB = MSVS2012 + "\\ATLMFC\\LIB;"
    String WINKITS_81LIB = WINKITS_81 + "\\lib\\winv6.3\\um\\x86;"
    String MSVS2003_LIB = MSVS2003 + "\\LIB;"
    String MSWDK_6001_LIB = global.path.MSWDK_6001 + "lib;"
    String MSSDK_EX = "C:\\Program Files (x86)\\Microsoft SDKs\\Windows\\v8" +
            ".1\\ExtensionSDKs\\Microsoft.VCLibs\\12.0\\References\\CommonConfiguration\\neutral;"

    String MSSDK_INC = MSSDK + "\\include;"
    String MSWDK_6001_INC = global.path.MSWDK_6001 + "include;"
    String MSVS2012_INC = MSVS2012 + "\\INCLUDE;"
    String MSVS2012_AINC = MSVS2012 + "\\ATLMFC\\INCLUDE;"
    String MSVS2003_INC = MSVS2003 + "\\INCLUDE;"
    String WINKITS_81REF = WINKITS_81 + "\\References\\CommonConfiguration\\Neutral;"
    String WINKITS_81SHARED = WINKITS_81 + "\\include\\shared;"
    String WINKITS_81UM = WINKITS_81 + "\\include\\um;"
    String WINKITS_81WINRT = WINKITS_81 + "\\include\\winrt;"

    env.AVENGINEDIR = AVEngineDIR
    env.VSCOREDIR = VSCOREDIR
    env.AVENGINE = AVEngineDIR + "\\include"
    env.VSCORE = VSCOREDIR + "\\SDK"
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
    env.MSDDK = "E:\\Tools\\wdk_6001"
    env.MSSDK = MSSDK
    env.MSSDK_V7 = MSSDK
    env.MSSDK_WIN8 = MSSDK_WIN8
    env.MSWDK_6001 = "E:\\Tools\\wdk_6001"
    env.MSWDK_7600 = "E:\\Tools\\wdk_7600"
    env.MSVSTUDIO = MSVSTUDIO
    env.VS110COMNTOOLS = "C:\\Program Files (x86)\\Microsoft Visual Studio 11.0\\Common7\\Tools"
    env.VS120COMNTOOLS = "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0\\Common7\\Tools"
    env.VS90COMNTOOLS = "C:\\Program Files (x86)\\Microsoft Visual Studio 9.0\\Common7\\Tools"
    env.VSINSTALLDIR = "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0"
    env.VCINSTALLDIR = "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0\\VC"
    env.VisualStudioVersion = "12.0"
    env.WindowsSdkDir = "C:\\Program Files (x86)\\Microsoft SDKs\\Windows\\v8.1A\\bin\\NETFX 4.5" +
            ".1 Tools\\x64"
    env.WindowsSDK_ExecutablePath_x64 = "C:\\Program Files (x86)\\Microsoft SDKs\\Windows\\v8" +
            ".1A\\bin\\NETFX 4.5.1 Tools"
//TODO :::: C:\Windows\Microsoft.NET\Framework\v4.0.30319

    String updatePATH = "C:\\Program Files (x86)\\Microsoft Visual Studio 12" +
            ".0\\Common7\\IDE\\CommonExtensions\\Microsoft\\TestWindow;" +
            "C:\\Program Files (x86)\\Microsoft SDKs\\F#\\3.1\\Framework\\v4.0;" +
            "C:\\Program Files (x86)\\MSBuild\\12.0\\Bin;" +
            "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0\\Common7\\IDE;" +
            "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0\\VC\\bin;" +
            "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0\\Common7\\Tools;" +
            "C:\\Windows\\Microsoft.NET\\Framework\\v4.0.30319;" +
            "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0\\VC\\vcpackages;" +
            "C:\\Program Files (x86)\\HTML Help Workshop;" +
            "C:\\Program Files (x86)\\Microsoft Visual Studio 12.0\\Team Tools\\Performance " +
            "Tools;" +
            "C:\\Program Files (x86)\\Windows Kits\\8.1\\bin\\x86;" +
            "C:\\Program Files (x86)\\Microsoft SDKs\\Windows\\v8.1A\\bin\\NETFX 4.5.1 Tools;" +
            "E:\\tools\\BullseyeCoverage\\bin;" +
            "C:\\Windows\\system32;" +
            "C:\\Windows;" +
            "C:\\Windows\\System32\\Wbem;" +
            "C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\;" +
            "C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\;" +
            "c:\\Program Files (x86)\\Microsoft SQL Server\\100\\Tools\\Binn\\;" +
            "c:\\Program Files\\Microsoft SQL Server\\100\\Tools\\Binn\\;" +
            "c:\\Program Files\\Microsoft SQL Server\\100\\DTS\\Binn\\;" +
            "C:\\Program Files\\Microsoft\\Web Platform Installer\\;" +
            "C:\\Program Files (x86)\\Microsoft ASP.NET\\ASP.NET Web Pages\\v1.0\\;" +
            "C:\\Program Files\\Microsoft SQL Server\\110\\Tools\\Binn\\;" +
            "C:\\Users\\orbit\\.dnx\\bin;" +
            "C:\\Program Files\\Microsoft DNX\\Dnvm\\;" +
            "C:\\Program Files\\Microsoft SQL Server\\130\\Tools\\Binn\\;" +
            "C:\\Program Files (x86)\\Windows Kits\\10\\Windows Performance Toolkit\\;" +
            "C:\\Program Files\\doxygen\\bin;" +
            "C:\\Program Files\\nodejs\\;" +
            "C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\;" +
            "E:\\Tools\\StrawberryPerl\\c\\bin;" +
            "E:\\Tools\\StrawberryPerl\\perl\\site\\bin;" +
            "E:\\Tools\\StrawberryPerl\\perl\\bin;" +
            "E:\\Tools\\Git\\cmd;" +
            "E:\\Tools\\TortoiseSVN\\bin;" +
            "E:\\Tools\\svn\\bin;" +
            "E:\\Tools\\jdk1.8.0_77-x64\\bin;" +
            "E:\\Tools\\Groovy\\Groovy-2.4.7\\bin;" +
            "C:\\Program Files (x86)\\Microsoft SQL Server\\90\\Tools\\binn\\;" +
            "C:\\Program Files (x86)\\MSBuild\\14.0\\Bin;" +
            "C:\\Users\\orbit\\AppData\\Local\\Programs\\Python\\Python36\\Scripts\\;" +
            "C:\\Users\\orbit\\AppData\\Local\\Programs\\Python\\Python36\\;" +
            "C:\\Users\\orbit\\AppData\\Roaming\\npm"

    String envINCLUDE = MSSDK_INC +
            MSWDK_6001_INC +
            MSVS2012_INC +
            MSVS2012_AINC +
            WINKITS_81SHARED +
            WINKITS_81UM +
            WINKITS_81WINRT +
            MSVS2003_INC

    String envLIB = MSSDK_LIB +
            MSWDK_6001_LIB +
            MSVS2012_LIB +
            MSVS2012_ALIB +
            WINKITS_81LIB +
            MSVS2003_LIB
    String envLIBPATH = DOTNET_30319 +
            MSVS2012_LIB +
            MSVS2012_ALIB +
            WINKITS_81REF +
            MSSDK_EX


    String signingManifest = "signing_manifest_" + params.Component.toLowerCase() + ".pl"
    switch (params.Component.toLowerCase()) {
        case ['kernel']:
            envLIB = MSSDK_LIB + MSWDK_6001_LIB
            envINCLUDE = MSSDK_INC + MSWDK_6001_INC
            break
// This can be implemented if a flag is added to build the avengine based on the flag,
// else, keep separate.
// However, for update, we need to modify the env PATH,
// which means the jenkinsfile gets more complex as the setting of PATH would need to be added in the switch statements
// above, along with updating the "withEnv" in the compile stage. All this would need to be verified for the other components.
        case ['update']:
            envPath = updatePATH
            break
    }
    env.ExtensionSdkDir = "C:\\Program Files (x86)\\Microsoft SDKs\\Windows\\v8.1\\ExtensionSDKs"
    // Setup environment variable strings for packaging directory structures

    // Perl Scripts to run
    String buildCopyManifest = "build_copy_manifest.pl"
    String errorString = " Recoverable errors"

    // ************************************************************

    prebuild() {

        log.info("Checkout source code and dependencies")
        // Pull down source code for compilation
        if(params.ENABLE_GIT)
        {
            buildProfile.addGIT([
                    project    : 'shared/amcore',
                    branch     : params.BRANCH_OVERRIDE,
                    target     : projName
            ])
        }
        else
        {
            buildProfile.addSVN([
                    project    : 'amcore',
                    branch     : params.BRANCH_OVERRIDE,
                    checkoutDir: projName
            ])
        }
        def variableMap = [:]
        def String overrides = buildRoot + "\\" + projName + "\\ecm_components.env"
        def overrideString = readFile overrides
        log.info("prebuild() reading ecm_components.env :\n" + overrideString )
        def String[] lines = overrideString.split("\n")
        for(String each : lines) {
            if(!each.startsWith("REM") && each.size() > 0 && each.split("=").size() == 2)
            {
                variableMap[each.split("=")[0]] = each.split("=")[1].trim()
            }
        }
        if(dependsVSCore) {
            if(utils.isNullOrEmptyString(params.VSCORE_OVERRIDE) &&
                    variableMap.containsKey("_VSCOREVER_") &&
                    variableMap.containsKey("_VSCOREBLD_") &&
                    variableMap.containsKey("_VSCOREPKG_") ) {
                env.VSCORE_OVERRIDE = variableMap.get("_VSCOREVER_").trim() + "." + variableMap.get("_VSCOREBLD_").trim() + "." + variableMap.get("_VSCOREPKG_").trim()
            } else {
                env.VSCORE_OVERRIDE = params.VSCORE_OVERRIDE
            }

            // Pull down dependencies. Currently using ECM builds
            def vscoreObject = buildProfile.addECM([
                    buildOverride       : env.VSCORE_OVERRIDE,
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
            //                        buildOverride   : env.VSCORE_OVERRIDE,
            //                        solution        : "Client_Technology",
            //                        solutionVersion : "1.0.0",
            //                        project         : "MPT",
            //                        projectVersion  : "1.0.0",
            //                        component       : "VSCORE",
            //                        componentVersion: env.BUILDVERSION,
            //                        files           : "VSCore SDK*.zip",
            //                        targetLocation  : "dependencies\\"
            //                ]
            //        )
            ziputils.unzipFile([files:  [
                    [
                            fileName : "dependencies\\VSCORE*.zip",
                            targetDir: VSCOREDIR
                    ],
            ]
            ])
        }
        if(dependsHostCommon) {
            if(utils.isNullOrEmptyString(params.HOSTCOMMON_OVERRIDE) &&
                    variableMap.containsKey("_HOSTCOMMONVER_") &&
                    variableMap.containsKey("_HOSTCOMMONBLD_") &&
                    variableMap.containsKey("_HOSTCOMMONPKG_") ) {
                env.HOSTCOMMON_OVERRIDE = variableMap.get("_HOSTCOMMONVER_").trim() + "." + variableMap.get("_HOSTCOMMONBLD_").trim() + "." + variableMap.get("_HOSTCOMMONPKG_").trim()
            } else {
                env.HOSTCOMMON_OVERRIDE = params.HOSTCOMMON_OVERRIDE
            }
            def hostCommon = buildProfile.addECM([
                    buildOverride       : env.HOSTCOMMON_OVERRIDE,
                    project             : 'HostCommon',
                    version             : '10.5.0',
                    //buildNumber         : '133',
                    language            : 'Multi-Language',
                    packageNumber       : 'latest',
                    promotionStateNumber: '20',
                    files               : [
                            ("BLFrameworkSDK*.zip"): "dependencies\\"
                    ]
            ])
            ziputils.unzipFile([files:  [
                    [
                            fileName : "dependencies\\BLFrameworkSDK*.zip",
                            targetDir: HOSTCOMMONDIR
                    ]
            ]
            ])
        }
        if(dependsAVEngine){
//          if(utils.isNullOrEmptyString(params.AVENGINE_OVERRIDE) &&
//              variableMap.containsKey("_AVENGINEVER_") &&
//              variableMap.containsKey("_AVENGINEBLD_") &&
//              variableMap.containsKey("_AVENGINEPKG_") ) {
//              env.AVENGINE_OVERRIDE = variableMap.get("_AVENGINEVER_").trim() + "." + variableMap.get("_AVENGINEBLD_").trim() + "." + variableMap.get("_AVENGINEPKG_").trim()
//          } else {
            env.AVENGINE_OVERRIDE = params.AVENGINE_OVERRIDE
//          }
            def avEngine = buildProfile.addECM([
                    buildOverride       : env.AVENGINE_OVERRIDE,
                    project             : 'AVEngine',
                    version             : '6010',
                    language            : 'Multi-Language',
                    packageNumber       : 'latest',
                    promotionStateNumber: '300',
                    files               : [
                            ("sa64*.zip"): "dependencies\\"
                    ]
            ])
            ziputils.unzipFile([files:  [
                    [
                            fileName : "dependencies\\sa64*.zip",
                            targetDir: AVEngineDIR
                    ]
            ]
            ])
        }
        if(dependsThirdParty){
            def amcoreThirdParty = buildProfile.addECM([
                    buildOverride: env.AMCoreThirdPartyOverride,
                    project      : 'AMCore_ThirdParty',
                    version      : env.BUILDVERSION,
                    language     : 'English',
                    recursive    : true
            ])
            utils.runRobocopy([
                    src : "Release\\common_scan",
                    dest: env.CASPERCORE_COMMONSCAN
            ])
        }
        utils.silentCmdWithStatus("del dependencies\\*.zip")

        // Generate required versioning files for applying version info to compiled binaries.
        dir(projName + "\\make") {
            def tokenReplacement = [_MAJORVER_ : env.MAJOR,
                                    _MINORVER_ : env.MINOR,
                                    _SUBMINVER_: env.PATCH,
                                    _BUILDNUM_ : env.BUILD_DISPLAY_NAME
            ]
            def inputFile = "version.int"
            def outputFile = "version.txt"
            visualstudio.updateVersionInfo(inputFile, tokenReplacement, outputFile)
            archive 'version.txt'
            buildProfile.stashForUpload([includes: "version.txt"])
        }
    }

    compile() {
        // Compile source code and generate required artifacts
        log.info("Testing from inside of " + "compile().")

        // Run Bullseye and Coverity analysis in parallel to the standard build
        timeout(time: 2, unit: 'HOURS') {
            dir(projName) {

                if( componentToBuild == 'update' )
                {
                    // manifestEnv is a string of environment varibales which are passed
                    // to the manifest perl script as paramaters

                    try {
                        withEnv(["LIBPATH=${envLIBPATH}", "LIB=${envLIB}",
                                 "INCLUDE=${envINCLUDE}"]) {
                            String buildCommand = 'build.bat ' + 'maplugin' + ' ' + target
                            buildKPIs([
                                    buildDir      : buildRoot + "\\" + projName,
                                    buildCommand  : buildCommand,
                                    buildTarget   : target,
                                    buildLog      : logName,
                                    enableCoverity: enableCoverity,
                                    enableBullseye: enableBullseye,
                                    errorString   : errorString
                            ])
                        }
                    }
                    catch (err) {
                        log.error(err.properties)
                        throw err
                    }
                }
                // manifestEnv is a string of environment varibales which are passed
                // to the manifest perl script as paramaters

                try {
                    withEnv(["LIBPATH=${envLIBPATH}", "LIB=${envLIB}",
                             "INCLUDE=${envINCLUDE}"]) {
                        String buildCommand = 'build.bat ' + componentToBuild + ' ' + target
                        buildKPIs([
                                buildDir      : buildRoot + "\\" + projName,
                                buildCommand  : buildCommand,
                                buildTarget   : target,
                                buildLog      : logName,
                                enableCoverity: enableCoverity,
                                enableBullseye: enableBullseye,
                                errorString   : errorString
                        ])
                    }
                }
                catch (err) {
                    log.error(err.properties)
                    throw err
                }
            }
        }
    }

    packaging() {

        log.info("Testing from inside of packaging().")

        //Signing and moving/stashing for upload logic removed from here as it is not needed

    }
    delivery() {
        // Archive and upload artifacts into Artifactory

        log.info("Testing from inside of delivery().")

        // This method body has been deleted to prevent unecessary Artifactory/Radar uploads.
    }

}
