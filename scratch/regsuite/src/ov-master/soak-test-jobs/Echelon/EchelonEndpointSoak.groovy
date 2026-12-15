#!Groovy
/**
 * This is the MVISION Endpoint jenkinsfile for Windows
 * ----------------------------------------------
 * - Runs Visual Studio 2019 to compile
 * - Runs Bullseye and Coverity analysis
 * - Performs dual signing of the executable file
 * - Packages artifacts in a zip file format
 * - Performs AV scan of build files pre-delivery
 * - Uploads executable file into Artifactory and publishes URL into Radar
 * - Radar results are published here:
 *   https://radar.prd.corp.mcafee.com/Solutions/Echelon/1.0.0/Echelon/1.0/Echelon-Endpoint/1.0.0
 */
import groovy.json.JsonSlurper
import static groovy.json.JsonOutput.toJson
import java.text.SimpleDateFormat
import java.text.DateFormat
import java.text.ParseException

jsonText = null
env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/EchelonEndpointSoak"
env.ORBIT_TEST_JOB = true
env.OrbitUseProdDependencies = true
env.skipECM = true // this is to stop MockECM!!!

buildProfile = new org.mcafee.orbitbuild()
env.majorver = null
env.minorver = null
env.subminorver = null

env.DEBUGLEVEL = '4'

String buildOutput      = "\\source_code\\endpoint\\BuildResults\\Output"
String x86ReleaseBuild  = buildOutput + "\\x86\\Release\\"
String x64ReleaseBuild  = buildOutput + "\\x64\\Release\\"
String x86DebugBuild    = buildOutput + "\\x86\\Debug\\"
String x64DebugBuild    = buildOutput + "\\x64\\Debug\\"
String unitTestBuild    = buildOutput + "\\x64\\UnitTest\\"
String packageDir       = "\\source_code\\endpoint\\Packaging\\"
String packageOutputDir = "\\source_code\\endpoint\\BuildResults\\Packaging\\"

String ecmOverrideString            = " override for an eCM dependency in the format, VERSION.BUILD.PACKAGE (major version, minor version, subminor version, build number, package number) e.g.,15.7.0.450.4"
String orbitOverrideString          = " override for dependency built in Orbit in the format VERSION,BUILD,PACKAGE .e.g. 1.0.0,800,1"
String branchOverride               = "Source branch to use instead of default shown"
String buildVersionOverrideString   = "Override the major, minor and sub-minor version for the build in the format MAJOR.MINOR.SUBMINOR"
String productVersionOverrideString = "Override the Product Version for the build in the format YYMM."
String latestDatauploaderBuildNo    = null

properties([
        buildDiscarder(logRotator(artifactDaysToKeepStr: '5', artifactNumToKeepStr: '5', daysToKeepStr: '30', numToKeepStr: '20')),
        [$class: 'RebuildSettings', autoRebuild: false, rebuildDisabled: false],

        parameters([

                string(
                        defaultValue: 'w10_echelon_latest',
                        description: 'Project Build Node Label',
                        name: 'projNodeLabel'
                ),

                // BUILD VERSION
                string(
                        defaultValue: '20.7.0',
                        description: buildVersionOverrideString,
                        name: 'MVE_BUILD_VERSION_OVERRIDE'
                ),

                // PRODUCT VERSION
                string(
                        defaultValue: "2007",
                        description: productVersionOverrideString,
                        name: 'PRODUCT_VERSION_OVERRIDE'
                ),

                // Evaluation Build
                booleanParam(
                        defaultValue: false,
                        description: 'Generate Evaluation Build',
                        name: 'EVALUATION_BUILD'
                ),

                // Evaluation Date
                string(
                        defaultValue: "yyyy-MM-dd",
                        description: 'Please enter a date 3 months from today - Ignored if EVALUATION_BUILD is not checked',
                        name: 'EVALUATION_DATE'
                ),

                booleanParam(
                        defaultValue: false,
                        description: 'Run debug build - also generated if Bullseye is enabled',
                        name: 'DEBUG_BUILD'
                ),

                // Coverity Build
                booleanParam(
                        defaultValue: false,
                        description: "Run Coverity build",
                        name: "COVERITY_BUILD"
                ),

                // Bullseye Build
                booleanParam(
                        defaultValue: false,
                        description: "Run Bullseye build",
                        name: "BULLSEYE_BUILD"
                ),

                // Run Globalyzer
                booleanParam(
                        defaultValue: true,
                        description: "Run Globalyzer",
                        name: 'RUN_GLOBALYZER'
                )
        ])

])

env.BUILDVERSION    = params.MVE_BUILD_VERSION_OVERRIDE
env.PRODUCTVERSION  = params.PRODUCT_VERSION_OVERRIDE
//env.KickOffComment  = params.BUILD_COMMENT

buildnode(params.projNodeLabel) {

    print "branch name is :" + env.BRANCH_NAME

    // Setup local variables
    global()
    def workspaceDir                = "${env.WORKSPACE}"
    def buildRoot                   =  env.WORKSPACE
    def dataUploaderDirectory       = "${env.WORKSPACE}" + "\\DataUploader";
    def insrtuUnitTestBuildResults  = "${env.WORKSPACE}" + "\\insrtuUnitTestBuildResults";
    def instruBuildResults          = "${env.WORKSPACE}" + "\\instruBuildResults";

    //environment variables:
    def AAC_SDK_PATH                = buildRoot + "\\SDKs\\SysCore"
    def JTI_SDK_PATH                = buildRoot + "\\SDKs\\JTI_SDK"
    def JCM_SDK_PATH                = buildRoot + "\\SDKs\\Rep_BO_SDK"
    def MA_SDK_PATH                 = buildRoot + "\\SDKs\\MA_SDK"
    def JCMCONTENT_PATH             = buildRoot + "\\SDKs\\JCMCONTENT"
    def RP_SDK_PATH                 = buildRoot + "\\SDKs\\RealProtectSDK64"
    def WINDOWS_SDK_DIR_WIX         = "C:\\Program Files (x86)\\Microsoft SDKs"
    def HERMINE_PATH                = buildRoot + "\\SDKs\\Hermine"
    def GWYR_PATH                   = buildRoot + "\\SDKs\\GWYR"
    def EUA_PATH                    = buildRoot + "\\SDKs\\EUA"
    def AMCORE_SDK_PATH             = buildRoot + "\\SDKs\\AMCore"
    def E2E_SDK_PATH                = buildRoot + "\\SDKs\\E2E"
    def AVENGINE_SDK_PATH           = buildRoot + "\\SDKs\\AVEngine"
    def MVE_EDR_HOME                = buildRoot + "\\SDKs\\EDR"

    // This is for ISO compatibility:
    def projName        = "MVISION_Endpoint"
    def swidLoc         = buildRoot + packageDir
    def tagFile         = 'com.mcafee_' + projName + '.swidtag'
    env.SWIDLOCATION    = swidLoc
    env.SWIDFILE        = tagFile
    env.SWIDPRODUCTID   = "MVISIONEndpoint"

    prebuild()
            {
                print "Branch name is :" + env.BRANCH_NAME

                if(env.EVALUATION_BUILD && env.EVALUATION_DATE != "yyyy-MM-dd")
                {
                    print "Checking if Evaluation Date entered is a valid date"
                    DateFormat format = new SimpleDateFormat("yyyy-MM-dd");
                    format.setLenient(false);
                    try
                    {
                        evalDate = format.parse(env.EVALUATION_DATE)
                        today = new Date();

                        if(today > evalDate)
                        {
                            throw new ParseException();
                        }

                        print "Date " + env.EVALUATION_DATE + " entered is valid. Continuing with build.."
                        env.EVALUATION_DATE = '/DMVE_EXPIRY_DATE=\\"' + env.EVALUATION_DATE + '\\"'
                        print "Compiler Value: " + env.EVALUATION_DATE
                    }
                    catch(ParseException dateParseError)
                    {
                        print "ERROR: Evaluation Date entered is not valid - Please use the yyyy-MM-dd format and enter a date greater than today."
                        throw dateParseError
                    }
                }
                else
                {
                    // For licensed the evaluation date should be defined as empty
                    print "Build will be a licensed build."
                    env.EVALUATION_DATE = " "
                }

                // Checkout source code and download dependencies

                buildProfile.addGIT([
                        project: "/shared/echelon",
                        branch : "7854766449659338a81fb63719bd4ffb2cec6f70",
                        server : "ssh://git@github-lvs.corpzone.internalzone.com",
                        target : "source_code"
                ])

                dir(buildRoot + "\\source_code")
                        {
                            bat global.path.WIN_GIT_EXE + " submodule update"
                        }

                print "Download VSCORE dependencies"
                buildProfile.addECM([
                        project             : 'VSCORE',
                        version             : '20.4.0',
                        buildNumber         : '155',
                        packageNumber       : '5',
                        files               : [
                                ("VSCore*.zip"): "dependencies\\syscore_packages\\"
                        ]
                ])

                print 'Download JCMCore Packages'
                repbo = buildProfile.addOrbitPackage(
                        [
                                project         : "JCMCore",
                                component       : "JCMCore",
                                componentVersion: "20.4.0",
                                buildNumber     : "98",
                                packageNumber   : "1",
                                files           : "JTIScanner_SDK_ECM.zip, RepBO_SDK_ECM.zip",
                                useExactMilestone: false,
                                targetLocation  : "dependencies\\jcm_packages\\"
                        ]
                )

                jcmcontent = buildProfile.addOrbitPackage(
                        [
                                project         : "JTI_Content",
                                component       : "jcmcontent",
                                componentVersion: "1.0.0",
                                buildNumber     : "1199",
                                packageNumber   : "1",
                                files           : "Release/jcmcontent*-RELEASE.zip",
                                useExactMilestone: false,
                                targetLocation  : "dependencies\\jcmcontent_packages\\"
                        ]
                )

                print 'Download MA dependencies'
                buildProfile.addECM([
                        project             : 'MA',
                        version             : '5.6.1',
                        buildNumber         : '298',
                        packageNumber       : '1',
                        files               : [
                                ("SDK\\ma_sdk*_win.zip"): "dependencies\\ma_packages\\"
                        ]
                ])

                print 'Download Real Protect dependencies'
                buildProfile.addECM([
                        project                 : 'RAPTORCLNT',
                        version                 : '1.1.0',
                        buildNumber             : '6745',
                        files                   : [
                                ("RealProtectSDK64*.zip") : "dependencies\\real_protect_packages\\"
                        ],
                        recursive: true
                ])

                print 'Download Hermine dependencies'
                buildProfile.addECM([
                        project         : 'Hermine',
                        version         : '1.0.0',
                        buildNumber     : '222',
                        packageNumber   : '1',
                        files           : [
                                ("Credential_Theft_Protection*.zip") : "dependencies\\hermine_packages\\"
                        ]
                ])

                print 'Download AMCore dependencies (used for Quarentine)'
                amcore = buildProfile.addOrbitPackage(
                        [
                                project         : "AMCore",
                                component       : "AMCore",
                                componentVersion: "20.3.0",
                                buildNumber     : "123",
                                packageNumber   : "15",
                                files           : "CASPERCORE*.ZIP",
                                useExactMilestone: false,
                                targetLocation  : "dependencies\\amcore_packages\\"
                        ]
                )

                println "Downloading Remediation BO"
                remediationbo = buildProfile.addOrbit(
                        [
                                project         : "EndpointFutures",
                                component       : "Remediation-BOAPI",
                                componentVersion: "20.3.0",
                                buildNumber     : "74",
                                useExactMilestone: false,
                                files           : "GwyrSDK.zip",
                                targetLocation  : "dependencies\\gwyr_packages\\"
                        ]
                )

                println "Downloading EPR"
                eua = buildProfile.addOrbit(
                        [
                                project         : "EUA",
                                component       : "EUA_Engine",
                                componentVersion: "20.4.0",
                                buildNumber     : "17",
                                useExactMilestone: false,
                                files           : "mfesetup.exe",
                                targetLocation  : EUA_PATH
                        ]
                )

                println "Downloading Mfeepmpk Utility"
                mfeepmpk = buildProfile.addOrbit(
                        [
                                project         : "EUA",
                                component       : "EPR",
                                componentVersion: "2.6.0",
                                buildNumber     : "25",
                                useExactMilestone: false,
                                files           : "mfeepmpk_utility.exe",
                                targetLocation  : EUA_PATH
                        ]
                )

                def datauploaderBuild = buildProfile.addOrbit(
                        [
                                project         : "Generic_Tools",
                                component       : "DataUploader",
                                componentVersion: "1.0.0",
                                milestone       : "RELEASED TO WEB (RTW)",
                                targetLocation  : dataUploaderDirectory
                        ]
                )

                print 'Download EppToEdr dependencies'
                e2e = buildProfile.addOrbit(
                        [
                                project         : "EppToEdr",
                                component       : "EppToEdr",
                                componentVersion: "1.0.0",
                                buildNumber     : "147",
                                useExactMilestone: false,
                                files           : "EppToEdr_*.zip",
                                targetLocation  : "dependencies\\e2e_package\\"
                        ]
                )

                print 'Download AV Engine dependencies'
                buildProfile.addECM([
                        project                 : 'AVEngine',
                        version                 : '6010',
                        buildNumber	            : '8670',
                        packageNumber           : '4',
                        files                   : [
                                ("ia64*.zip")       : "dependencies\\avengine_packages\\"
                        ]
                ])

                print 'Download EDR dependencies'
                // Uncomment when MVEEDR goes back in
                /*buildProfile.addECM([
                    buildOverride   : params.EDR_OVERRIDE,
                    project         : 'MVEDRAGENT',
                    version         : '3.1.0',    // Update EDR version parameter below as well!!
                    buildNumber     : '468',
                    packageNumber   : '2',
                    files           : [
                        ("WinUnifiedClient_MVEDR*.zip") : "dependencies\\edr_packages\\"
                    ]
                ])*/

                env.EDR_VERSION = '/DEDR_VERSION=\\"3.1.0.468\\"'

                if(params.EDR_OVERRIDE)
                {
                    env.EDR_VERSION = '/DEDR_VERSION=\\"' + params.EDR_OVERRIDE + '\\"'
                }

                print "EDR VERSION Parameter: ${env.EDR_VERSION}"

                latestDatauploaderBuildNo = datauploaderBuild.BUILDNUMBER

                // Unzip dependent SDK's
                ziputils.unzipFile(
                        [
                                files:
                                        [
                                                [
                                                        fileName : "dependencies\\syscore_packages\\VSCore*.zip",
                                                        targetDir: AAC_SDK_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\jcm_packages\\RepBO_SDK*.zip",
                                                        targetDir: JCM_SDK_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\jcm_packages\\JTIScanner_SDK*.zip",
                                                        targetDir: JTI_SDK_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\ma_packages\\ma_sdk500_win.zip",
                                                        targetDir: MA_SDK_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\jcmcontent_packages\\jcmcontent-*.zip",
                                                        targetDir: JCMCONTENT_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\real_protect_packages\\Release\\RealProtectSDK64*.zip",
                                                        targetDir: RP_SDK_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\hermine_packages\\Credential_Theft_Protection*.zip",
                                                        targetDir: HERMINE_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\gwyr_packages\\GwyrSDK.zip",
                                                        targetDir: GWYR_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\amcore_packages\\CASPERCORE*.zip",
                                                        targetDir: AMCORE_SDK_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\e2e_package\\EppToEdr_*.zip",
                                                        targetDir: E2E_SDK_PATH
                                                ],
                                                [
                                                        fileName : "dependencies\\avengine_packages\\ia64*.zip",
                                                        targetDir: AVENGINE_SDK_PATH
                                                ]
                                                // Uncomment when MVEEDR goes back in
                                                /*,
                                                [
                                                    fileName : "dependencies\\edr_packages\\WinUnifiedClient_MVEDR*.zip",
                                                    targetDir: MVE_EDR_HOME
                                                ]*/
                                        ]
                        ]
                )

                //parse the buildversion number, getting major, minor and subminor version numbers
                fnParseString(env.BUILDVERSION)


                // Generate required versioning files for applying version info to compiled binaries.
                dir("source_code/endpoint/version")
                        {
                            def tokenReplacement = [_MAJORVER_       : env.majorver,
                                                    _MINORVER_       : env.minorver,
                                                    _SUBMINORVER_    : env.subminorver,
                                                    _BUILDNUM_       : env.ORBIT_BUILD_NUMBER,
                                                    _PRODUCTVERSION_ : env.PRODUCTVERSION
                            ]

                            def inputFile = "version.int"
                            def outputFile = "version.ver"
                            visualstudio.updateVersionInfo(inputFile, tokenReplacement, outputFile)
                        }

                if(params.RUN_GLOBALYZER){
                    println "Running Globalyzer"
                    // Run Globalyzer - if it fails to run, build will continue.
                    // L10n engineer includes Globalyzer as follows:
                    // - Commit Globalyzer project file, project.gproj in \L10N\Globalyzer
                    // - Set project name globalyzer.globalyzerPn.
                    // - Set scan names globalyzer.globalyzerSn in comma-separated format e.g. globalyzer.globalyzerSn = "CPP,HTML,JavaScript"

                    try {
                        dir(buildRoot + "\\source_code") {
                            globalyzer.globalyzerPn = "Echelon"
                            globalyzer.globalyzerSn = "CPP"
                            globalyzer.globalyzerVerOverride = "5.2"
                            globalyzer.runGlobalyzer()

                            // Stash Globalyzer Report Files (detailed .xls reports).
                            try {
                                //buildProfile.stashForUpload([includes: "L10N\\Globalyzer\\*.xls", catchFail: true])
                                println "Globalyzer Detailed Reports upload to Artifactory"
                            }
                            catch (err) {
                                log.debug("Failed to upload globalyzer results, possible error while generating them: " + err)
                            }
                        }
                    }
                    catch (err) {
                        println "Globalyzer failed to run - " +  err
                    }

                }

            }

    compile()
            {
                // Compile source code and generate required artifacts

                bat 'dir /s/b'
                println "INFO: Testing from inside of compile()."

                // Run Bullseye and Coverity analysis in parallel to the standard build
                timeout(time: 4, unit: 'HOURS')
                        {

                            env.AAC_SDK_HOME 	= AAC_SDK_PATH + "\\SDK"
                            env.JCM_SDK_HOME 	= JCM_SDK_PATH
                            env.JTI_SDK_HOME 	= JTI_SDK_PATH
                            env.JCM_CONTENT		= JCMCONTENT_PATH
                            env.MA_SDK_HOME		= MA_SDK_PATH
                            env.RP_SDK_HOME		= RP_SDK_PATH
                            env.WINDOWS_SDK_WIX	= WINDOWS_SDK_DIR_WIX
                            env.CTP_SDK_HOME	= HERMINE_PATH + "\\SDK"
                            env.GWYR_SDK_HOME   = GWYR_PATH
                            env.AMCORE_SDK_HOME	= AMCORE_SDK_PATH + "\\SDK"
                            env.E2E_SDK_HOME	= E2E_SDK_PATH + "\\SDK"
                            env.AVENGINE_SDK_HOME = AVENGINE_SDK_PATH

                            println "ENV the AAC SDK home is : " + env.AAC_SDK_HOME

                            def slnFile = "source_code\\endpoint\\MVISIONEndpoint.sln"
                            dir(pwd())
                                    {

                                        //TO DO: fix paths, dont hardcode!!!
                                        withEnv([
                                                "_BUILDNUMBER_=${env.ORBIT_BUILD_NUMBER}",
                                                "_VERSION_=${env.BUILDVERSION}",
                                                "_PRODUCTVERSION_=${env.PRODUCTVERSION}",
                                                "AAC_SDK_HOME=${workspaceDir}\\SDKs\\SysCore\\SDK",
                                                "JCM_SDK_HOME=${workspaceDir}\\SDKs\\Rep_BO_SDK",
                                                "JTI_SDK_HOME=${workspaceDir}\\SDKs\\JTI_SDK",
                                                "JCM_CONTENT=${workspaceDir}\\SDKs\\JCMCONTENT",
                                                "MA_SDK_HOME=${workspaceDir}\\SDKs\\MA_SDK",
                                                "RP_SDK_HOME=${workspaceDir}\\SDKs\\RealProtectSDK64",
                                                "CTP_SDK_HOME=${workspaceDir}\\SDKs\\Hermine\\SDK",
                                                "GWYR_SDK_HOME=${workspaceDir}\\SDKs\\GWYR",
                                                "EUA_SDK_HOME=${workspaceDir}\\SDKs\\EUA",
                                                "AMCORE_SDK_HOME=${workspaceDir}\\SDKs\\AMCore\\SDK",
                                                "E2E_SDK_HOME=${workspaceDir}\\SDKs\\E2E\\SDK",
                                                "AVENGINE_SDK_HOME=${workspaceDir}\\SDKs\\AVEngine",
                                                "MVE_DEV_BUILD=0",
                                                //"CL=${env.EVALUATION_DATE}",
                                                // Uncomment when MVEEDR goes back in
                                                //"CL=${env.EDR_VERSION}",
                                                "MVE_EDR_HOME=${workspaceDir}\\SDKs\\EDR"])
                                                {

                                                    println "printing out SDK paths: "
                                                    bat 'echo %AAC_SDK_HOME%'

                                                    dir(buildRoot + '/source_code/endpoint/pwduninstall'){

                                                        bat 'SetAppVersion.bat'

                                                    }


                                                    println "INFO: Building in visualStudio."

                                                    x64ReleaseBuildResultStatus = visualstudio([
                                                            version         : "16",
                                                            solutionFile    : slnFile,
                                                            targets         : "Release|x64",
                                                            enableCoverity  : params.COVERITY_BUILD,
                                                            enableBullseye  : false,
                                                            logName         : "MVISION_Endpoint_x64_release.log",
                                                            stashForTest    : true,
                                                            filesToBackup   : 'source_code\\endpoint\\BuildResults\\Output\\x64\\Release'

                                                    ])

                                                    x86ReleaseBuildResultStatus = visualstudio([
                                                            version         : "16",
                                                            solutionFile    : slnFile,
                                                            targets         : "Release|Win32",
                                                            enableCoverity  : params.COVERITY_BUILD,
                                                            enableBullseye  : false,
                                                            logName         : "MVISION_Endpoint_x86_release.log",
                                                            stashForTest    : true,
                                                            filesToBackup   : 'source_code\\endpoint\\BuildResults\\Output\\x86\\Release'

                                                    ])

                                                    if(params.DEBUG_BUILD || params.BULLSEYE_BUILD)
                                                    {
                                                        x64DebugBuildResultStatus = visualstudio([
                                                                version : "16",
                                                                solutionFile: slnFile,
                                                                targets : "Debug|x64",
                                                                enableCoverity: false,
                                                                enableBullseye: params.BULLSEYE_BUILD,
                                                                logName : "MVISION_Endpoint_x64_debug.log",
                                                                bullseyeCovFile : "${workspaceDir}\\x64_bullseye.cov",
                                                                stashForTest    : true,
                                                                filesToBackup   : 'source_code\\endpoint\\BuildResults\\Output\\x64\\Debug'
                                                        ])

                                                        x86DebugBuildResultStatus = visualstudio([
                                                                version : "16",
                                                                solutionFile: slnFile,
                                                                targets : "Debug|Win32",
                                                                enableCoverity: false,
                                                                enableBullseye: params.BULLSEYE_BUILD,
                                                                logName : "MVISION_Endpoint_x86_debug.log",
                                                                bullseyeCovFile : "${workspaceDir}\\x86_bullseye.cov",
                                                                stashForTest    : true,
                                                                filesToBackup   : 'source_code\\endpoint\\BuildResults\\Output\\x86\\Debug'
                                                        ])
                                                    }

                                                    //if bullseye build this is built in parallel machine, and then results copied back to main node so unit tests are run!
                                                    x64UnitTestBuildResultStatus = visualstudio([
                                                            version         : "16",
                                                            solutionFile    : slnFile,
                                                            targets         : "UnitTest|x64",
                                                            enableCoverity  : false,
                                                            enableBullseye  : params.BULLSEYE_BUILD,
                                                            logName         : "MVISION_Endpoint_x64_unittest.log",
                                                            bullseyeCovFile : "${workspaceDir}\\unittest_bullseye.cov",
                                                            stashForTest    : true,
                                                            filesToBackup   : 'source_code\\endpoint\\BuildResults\\Output\\x64\\UnitTest'

                                                    ])


                                                    if (x64ReleaseBuildResultStatus != 0 || x86ReleaseBuildResultStatus != 0 || x64UnitTestBuildResultStatus != 0)
                                                    {
                                                        currentBuild.result = 'FAILURE'
                                                    }

                                                    if(params.DEBUG_BUILD && (x64DebugBuildResultStatus != 0 || x86DebugBuildResultStatus != 0))
                                                    {
                                                        currentBuild.result = 'FAILURE'
                                                    }
                                                }
                                    }
                        }
                println "INFO: Finished with visualStudio."
            }



    prepackage() {
        // Tasks prior to packaging and delivery e.g. signing files
        // Setup the verdirExclusionsFile to use, and Execute verdir
        println "INFO: Testing from inside of prepackage()."


        def x64FilesToProdSign = [
                "mfemve.exe",
                "notificationui.exe" ,
                "mfemvesetup.exe" ,
                "localpolicyconfig.exe",
                "pwduninstall.exe",
                "resources.dll",
                "mveproviders64.dll",
                "mveamsiguard64.dll"
        ]

        def x32BitFilesToSign = [
                "mveproviders32.dll",
                "mveamsiguard32.dll"
        ]

        // this includes Release, Debug, and Unit Test
        dir(buildRoot + "/source_code/endpoint/BuildResults/Output")
                {
                    ziputils.createZip([
                            fileName: "MVISION_Endpoint_BuildResults_${env.BUILDVERSION}.${env.ORBIT_BUILD_NUMBER}.zip",
                            input   : "."
                    ])

                    zipName = "MVISION_Endpoint_BuildResults_${env.BUILDVERSION}.${env.ORBIT_BUILD_NUMBER}.zip"
                    //buildProfile.stashForUpload([includes: zipName.toString()])
                    //archive 'MVISION_Endpoint_BuildResults_${env.BUILDVERSION}.${env.ORBIT_BUILD_NUMBER}.zip'

                }

        dir(buildRoot + "\\source_code\\Packaging\\DAC")
                {
                    def corporatePath = "/corporate/products/protected/MVISION_Endpoint/Multi-Language/"+env.BUILDVERSION+"/Licensed/"+env.ORBIT_BUILD_NUMBER+"/"
                    def mveclientCatFileName = "mveclient_cat.xml.template"
                    def mveclientPartnerCatFileName = "partner_mveclient_cat.xml.template"
                    def mveclientPackage = "mveclient_"+env.BUILDVERSION+"."+env.ORBIT_BUILD_NUMBER+".zip"
                    def ePOClientPackageName = "MVISION_Endpoint_Installer_x64_Release_${env.PRODUCTVERSION}_${env.BUILDVERSION}.${env.ORBIT_BUILD_NUMBER}.zip"
                    utils.searchAndReplace(
                            [
                                    fileToReplace  : mveclientCatFileName,
                                    replacementFile: mveclientCatFileName,
                                    input          : [
                                            _PRODUCT_VERSION_	: env.BUILDVERSION,
                                            _BUILDNUM_			: env.ORBIT_BUILD_NUMBER,
                                            _FILE_              : ePOClientPackageName,
                                            _PATH_              : corporatePath
                                    ]
                            ]
                    )
                    //archive 'mveclient_cat.xml.template'

                    utils.searchAndReplace(
                            [
                                    fileToReplace  : mveclientPartnerCatFileName,
                                    replacementFile: mveclientPartnerCatFileName,
                                    input          : [
                                            _PRODUCT_VERSION_	: env.BUILDVERSION,
                                            _BUILDNUM_			: env.ORBIT_BUILD_NUMBER,
                                            _FILE_              : ePOClientPackageName,
                                            _PATH_              : corporatePath
                                    ]
                            ]
                    )
                    //archive 'partner_mveclient_cat.xml.template'

                    ziputils.createZip([
                            fileName: mveclientPackage,
                            input   : mveclientCatFileName+","+mveclientPartnerCatFileName
                    ])

                    /*buildProfile.stashForUpload(
                            [
                                    includes: mveclientPackage
                            ]
                    )*/
                }

    }

    packaging()
            {

                println "INFO: Testing from inside of package()."


                /******************** call packaging methods here**********************/


                def envVariables = [:]
                envVariables['buildRoot']           = buildRoot
                envVariables['workspaceDir']        = workspaceDir
                envVariables['packageDir']          = packageDir
                envVariables['packageOutputDir']    = packageOutputDir
                envVariables['x86ReleaseBuild']     = x86ReleaseBuild
                envVariables['x64ReleaseBuild']     = x64ReleaseBuild
                envVariables['x86DebugBuild']       = x86DebugBuild
                envVariables['x64DebugBuild']       = x64DebugBuild
                envVariables['instruBuildResults']  = instruBuildResults

                //Release package
                fnPackage(false, 'Release', envVariables, buildProfile)

                if(params.BULLSEYE_BUILD)
                {
                    // Debug instrumented package:
                    fnPackage(true, 'Debug(Instrumented)', envVariables, buildProfile)
                }

                /*********************************************************************/

                // Package Automation

                buildProfile.addGIT([
                        project: "/shared/Echelon",
                        branch : "Orbit",
                        server : "ssh://git@github-lvs.corpzone.internalzone.com",
                        target : "Automation"
                ])

                dir(workspaceDir + "\\Automation\\Automation\\echelon_auto_tests")
                        {
                            ziputils.createZip([
                                    fileName: "MVISION_Endpoint_Automation.zip",
                                    input   : "."
                            ])

                            //buildProfile.stashForUpload([includes: "*.zip"])
                        }
            }

    delivery()
            {

                println "Running symbols upload"

            }
}

/*
 *call this method to create ePO package, and self extracting installer!!!
 *
 */
def fnPackage(isInstrumented = false, configType, envVariables,buildProfile ) {


    def buildRoot           = envVariables['buildRoot']
    def workspaceDir        = envVariables['workspaceDir']
    def packageDir          = envVariables['packageDir']
    def packageOutputDir    = envVariables['packageOutputDir']
    def x64ReleaseBuild     = envVariables['x64ReleaseBuild']
    def x86ReleaseBuild     = envVariables['x86ReleaseBuild']
    def x64DebugBuild       = envVariables['x64DebugBuild']
    def x86DebugBuild       = envVariables['x86DebugBuild']
    def instruBuildResults  = envVariables['instruBuildResults']
    def currentPackageType  = configType
    def packageLog          = 'Packaging_' + currentPackageType + '.log'

    def paramList = [:]
    paramList['buildRoot']           = buildRoot
    paramList['workspaceDir']        = workspaceDir
    paramList['packageDir']          = packageDir
    paramList['packageOutputDir']    = packageOutputDir
    paramList['x86DebugBuild']       = x86DebugBuild
    paramList['x64DebugBuild']       = x64DebugBuild

    if(isInstrumented)
    {
        bat 'rd /s /q ' + buildRoot + x64DebugBuild
        bat 'mkdir '    + buildRoot + x64DebugBuild
        bat 'rd /s /q ' + buildRoot + x86DebugBuild
        bat 'mkdir '    + buildRoot + x86DebugBuild

        utils.defineBuildParameters()
        buildProfile.downloadFromArtifactory(
                [
                        "component"   : env.BUILD_PARAM_COMPONENT,
                        "version"     : env.BUILD_PARAM_COMPONENT_VERSION,
                        "buildNumber" : env.ORBIT_BUILD_NUMBER,
                        "target"      : instruBuildResults
                ]
        )



        //unzip files:
        ziputils.unzipFile([
                fileName : "${workspaceDir}\\instruBuildResults\\Echelon-Endpoint_Debug-x64_bullseyeBackup.zip",
                targetDir: buildRoot + x64DebugBuild
        ])

        //unzip files:
        ziputils.unzipFile([
                fileName : "${workspaceDir}\\instruBuildResults\\Echelon-Endpoint_Debug-Win32_bullseyeBackup.zip",
                targetDir: buildRoot + x86DebugBuild
        ])


        dir(buildRoot + x64DebugBuild){

            bat 'move source_code\\endpoint\\BuildResults\\Output\\x64\\Debug\\* .'
            bat 'rd /s /q source_code'

            println "Release directory listing post move is: "
            bat 'dir /s/b'

        }

        dir(buildRoot + x86DebugBuild){

            bat 'move source_code\\endpoint\\BuildResults\\Output\\x86\\Debug\\* .'
            bat 'rd /s /q source_code'

            println "Release directory listing post move is: "
            bat 'dir /s/b'

        }

        def x64FilesToProdSign = ["mfemve.exe", "notificationui.exe" , "mfemvesetup.exe" , "localpolicyconfig.exe", "pwduninstall.exe", "resources.dll", "mveproviders64.dll", "mveamsiguard64.dll"]
        //def x64FilesToPPLSign = ["mfemve.exe","resources.dll", "localpolicyconfig.exe", "mveproviders64.dll", "mveamsiguard64.dll"]
        /******* Call the method to test sign files **************/
        //Commenting this out to reduce signing overhead
        //fnTestSignFiles(paramList, env.WORKSPACE + "/source_code/endpoint/BuildResults/Output/x64/Debug/", x64FilesToProdSign)
        //fnTestPPLSignFiles(paramList, env.WORKSPACE + "/source_code/endpoint/BuildResults/Output/x64/Debug/", x64FilesToPPLSign)
        /**************************************************************/

        def x86FilesToSign = ["mveproviders32.dll", "mveamsiguard32.dll" ]

        /******* Call the method to test sign files **************/
        //Commenting this out to reduce signing overhead
        //fnTestSignFiles(paramList, env.WORKSPACE + "/source_code/endpoint/BuildResults/Output/x86/Debug/", x86FilesToSign)
        //fnTestPPLSignFiles(paramList, env.WORKSPACE + "/source_code/endpoint/BuildResults/Output/x86/Debug/", x86FilesToSign)
        /**************************************************************/

    }

    /*
	bat "move /Y ${workspaceDir}\\SDKs\\JCMCONTENT\\JcmContent.dll_x64 ${workspaceDir}\\SDKs\\JCMCONTENT\\JcmContent.dll"
    bat "move /Y ${workspaceDir}\\SDKs\\RealProtectSDK64\\scriptmodel.dat ${workspaceDir}\\SDKs\\RealProtectSDK64\\scriptmodel.dll"
    bat "move /Y ${workspaceDir}\\SDKs\\RealProtectSDK64\\nonpemodels.dat ${workspaceDir}\\SDKs\\RealProtectSDK64\\nonpemodels.dll"

    // Have to PPL sign all dependencies before they are added to the MSI
    def dependenciesPPLSign = [
        "${workspaceDir}\\SDKs\\Rep_BO_SDK\\ReputationBO\\x64\\ReputationProvider.dll",
        "${workspaceDir}\\SDKs\\Rep_BO_SDK\\ReputationBO\\x64\\JcmRts.dll",
        "${workspaceDir}\\SDKs\\Rep_BO_SDK\\ReputationBO\\x64\\ReputationCommunicator.dll",
        "${workspaceDir}\\SDKs\\Rep_BO_SDK\\ReputationBO\\x64\\ReputationCoreRules.dll",
        "${workspaceDir}\\SDKs\\Rep_BO_SDK\\ReputationBO\\x64\\TIC.dll",
        "${workspaceDir}\\SDKs\\JTI_SDK\\jtiscanner\\x64\\JTIScanner.dll",
        "${workspaceDir}\\SDKs\\JTI_SDK\\jtiscanner\\x64\\JcmProfiler.dll",
        "${workspaceDir}\\SDKs\\JCMCONTENT\\JcmContent.dll",
        "${workspaceDir}\\SDKs\\RealProtectSDK64\\sm.dll",
        "${workspaceDir}\\SDKs\\RealProtectSDK64\\rp.dll",
        "${workspaceDir}\\SDKs\\RealProtectSDK64\\scriptmodel.dll",
        "${workspaceDir}\\SDKs\\RealProtectSDK64\\nonpemodels.dll",
        "${workspaceDir}\\SDKs\\Hermine\\SDK\\amd64rel\\McCTP32.dll",
        "${workspaceDir}\\SDKs\\Hermine\\SDK\\amd64rel\\McCTP64.dll",
        "${workspaceDir}\\SDKs\\Hermine\\SDK\\amd64rel\\McCTPHost.dll",
        "${workspaceDir}\\SDKs\\GWYR\\x64\\DeepRem.dll",
        "${workspaceDir}\\SDKs\\GWYR\\x64\\mfedeeprem32.dll",
        "${workspaceDir}\\SDKs\\GWYR\\x64\\mfedeeprem64.dll",
        "${workspaceDir}\\SDKs\\GWYR\\x64\\ARR.dll",
        "${workspaceDir}\\SDKs\\GWYR\\x64\\Matching.dll",
        "${workspaceDir}\\SDKs\\AMCore\\SDK\\amd64rel\\quarantine.dll",
		"${workspaceDir}\\SDKs\\E2E\\sdk\\bin\\x64\\e2e.dll"
    ]

    signing.serverSignFiles([
        files: dependenciesPPLSign,
        signingInboxName: "PPL_In",
        signingOutboxName: "PPL_Out"
    ])

    bat "move /Y ${workspaceDir}\\SDKs\\JCMCONTENT\\JcmContent.dll ${workspaceDir}\\SDKs\\JCMCONTENT\\JcmContent.dll_x64"
    bat "move /Y ${workspaceDir}\\SDKs\\RealProtectSDK64\\scriptmodel.dll ${workspaceDir}\\SDKs\\RealProtectSDK64\\scriptmodel.dat"
    bat "move /Y ${workspaceDir}\\SDKs\\RealProtectSDK64\\nonpemodels.dll ${workspaceDir}\\SDKs\\RealProtectSDK64\\nonpemodels.dat"
    */

    // set environment variables for packaging:
    withEnv([
            "_BUILDNUMBER_=${env.ORBIT_BUILD_NUMBER}",
            "_VERSION_=${env.BUILDVERSION}",
            "_PRODUCTVERSION_=${env.PRODUCTVERSION}",
            "EPO_TOOLS_DIR=${global.path.WIN_EPO46_EPOSIGNSE_DIR}",
            "AAC_SDK_HOME=${workspaceDir}\\SDKs\\SysCore\\SDK",
            "JCM_SDK_HOME=${workspaceDir}\\SDKs\\Rep_BO_SDK",
            "JTI_SDK_HOME=${workspaceDir}\\SDKs\\JTI_SDK",
            "JCM_CONTENT=${workspaceDir}\\SDKs\\JCMCONTENT",
            "MA_SDK_HOME=${workspaceDir}\\SDKs\\MA_SDK",
            "RP_SDK_HOME=${workspaceDir}\\SDKs\\RealProtectSDK64",
            "WIX_PATH=E:\\tools\\wix311",
            "CTP_SDK_HOME=${workspaceDir}\\SDKs\\Hermine\\SDK",
            "GWYR_SDK_HOME=${workspaceDir}\\SDKs\\GWYR",
            "EUA_SDK_HOME=${workspaceDir}\\SDKs\\EUA",
            "AMCORE_SDK_HOME=${workspaceDir}\\SDKs\\AMCore\\SDK",
            "E2E_SDK_HOME=${workspaceDir}\\SDKs\\E2E\\SDK",
            "AVENGINE_SDK_HOME=${workspaceDir}\\SDKs\\AVEngine",
            "MVE_DEV_BUILD=0",
            "NSIS_HOME=E:\\tools\\nsis-3.0",
            //"CL=${env.EVALUATION_DATE}"])
            "CL=${env.EDR_VERSION}",
            "MVE_EDR_HOME=${workspaceDir}\\SDKs\\EDR"])
            {
                global()

                dir( buildRoot + packageDir)
                        {

                            try
                            {
                                bat 'cmd /c CreateMveCab.bat'
                            }
                            catch (err)
                            {
                                println "ERROR: CreateMveCab.bat has reported an error."
                                throw err
                            }

                            if(isInstrumented)
                            {
                                try
                                {
                                    bat 'cmd /c CreateMveCab.bat --debug'
                                }
                                catch (err)
                                {
                                    println "ERROR: CreateMveCab.bat --debug has reported an error."
                                    throw err
                                }
                            }

                            /***************************************************************************************************/

                            if(isInstrumented == true)
                            {
                                def theFilesToSign = ["mveinstaller.cab"]
                                //Commenting this out to reduce signing overhead
                                //fnTestSignFiles(paramList, buildRoot + packageOutputDir + "MveCab\\Debug\\", theFilesToSign)
                            }
                            else
                            {
                                def theFilesToSign = ["mveinstaller.cab"]
                                //Comenting this out to reduce signing overhead
                                //fnProdSignFiles(buildRoot + packageOutputDir + "MveCab\\", theFilesToSign, false)
                            }

                            /******** Create MVISION Endpoint Installer Package **********************************************************/

                            try
                            {
                                // this will copy files to location \\BuildResults\\Packaging\\Installer
                                bat 'cmd /c CreateMveInstaller.bat >> ' + workspaceDir + '\\' + "Installer_" + packageLog + ' 2>&1'
                                bat 'type ' + workspaceDir + '\\' + "Installer_" + packageLog
                                //archive "Installer_" + packageLog

                                // Uncomment when MVEEDR goes back in
                                //def theFilesToSign = ["edrinstaller.cab"]
                                //fnProdSignFiles(buildRoot + packageOutputDir + "Installer\\", theFilesToSign, false)
                            }
                            catch (err)
                            {
                                println "ERROR: CreateMveInstaller.bat has reported an error."
                                throw err
                            }

                            if(isInstrumented)
                            {
                                try
                                {
                                    // this will copy files to location \\BuildResults\\Packaging\\Installer\\Debug
                                    bat 'cmd /c CreateMveInstaller.bat --debug >> ' + workspaceDir + '\\' + "InstallerDebug_" + packageLog + ' 2>&1'

                                    bat 'type ' + workspaceDir + '\\' + "InstallerDebug_" + packageLog
                                    //archive "InstallerDebug_" + packageLog

                                    def theFilesToSign = ["edrinstaller.cab"]
                                    //Comenting this out to reduce signing overhead
                                    //fnProdSignFiles(buildRoot + packageOutputDir + "Installer\\", theFilesToSign, false)
                                }
                                catch (err)
                                {
                                    println "ERROR: CreateMveInstaller.bat --debug has reported an error."
                                    bat 'type ' + workspaceDir + '\\' + "InstallerDebug_" + packageLog
                                    throw err
                                }
                            }

                            /******************************************************************************************************/


                            /******** Create MVISION Endpoint ePO Package *****************************************************************/

                            try
                            {
                                // this creates a folder called "EpoPackage" under Packaging, where all required files are copied to.
                                bat 'cmd /c CreateMveEpoDeploymentPackage.bat >> ' + workspaceDir + '\\' + "ePOPackage_"  + packageLog + ' 2>&1'

                                bat 'type ' + workspaceDir + '\\' + "ePOPackage_"  + packageLog
                                //archive "ePOPackage_"  + packageLog
                            }
                            catch (err) {
                                println "ERROR: CreateMveEpoDeploymentPackage.bat has reported an error."
                                bat 'type ' + workspaceDir + '\\' + "ePOPackage_"  + packageLog
                                throw err
                            }
                            /******************************************************************************************************/

                            if(isInstrumented)
                            {
                                dir(buildRoot + packageOutputDir + "Installer\\Debug")
                                        {
                                            ziputils.createZip([
                                                    fileName: "MVISION_Endpoint_Installer_x64_DEBUG_${env.PRODUCTVERSION}_${env.BUILDVERSION}.${env.ORBIT_BUILD_NUMBER}.zip",
                                                    input   : "."
                                            ])

                                            bat "move MVISION_Endpoint_Installer_x64_DEBUG_${env.PRODUCTVERSION}_${env.BUILDVERSION}.${env.ORBIT_BUILD_NUMBER}.zip ..\\.."
                                        }
                            }

                            else
                            {
                                /************************ Create Self extracting installer ***************************************************/

                                try
                                {
                                    // Create the self extracting installer
                                    bat 'cmd /c CreateMveClientInstaller.bat >> ' + workspaceDir + '\\' + "Self_Extracting_Installer_"  + packageLog + ' 2>&1'

                                    bat 'type ' + workspaceDir + '\\' + "Self_Extracting_Installer_"  + packageLog
                                    //archive "Self_Extracting_Installer_"  + packageLog
                                }
                                catch (err) {
                                    println "ERROR: CreateMveClientInstaller.bat has reported an error."
                                    bat 'type ' + workspaceDir + '\\' + "Self_Extracting_Installer_"  + packageLog
                                    //archive "Self_Extracting_Installer_"  + packageLog
                                    throw err
                                }

                                dir(buildRoot + packageOutputDir)
                                        {
                                            bat 'mkdir ..\\selfExtractingInstaller'
                                            clientInstallerfileList = findFiles(glob: '**/MVISION_Endpoint_Installer_*.exe')
                                            bat "move ${clientInstallerfileList[0].name} ..\\selfExtractingInstaller"
                                            fileToSign = [clientInstallerfileList[0].name]

                                            //Comenting this out to reduce signing overhead
                                            //fnProdSignFiles(buildRoot + "\\source_code\\endpoint\\BuildResults\\selfExtractingInstaller\\", fileToSign, false)
                                        }
                                dir(buildRoot + "\\source_code\\endpoint\\BuildResults\\selfExtractingInstaller")
                                        {
                                            //buildProfile.stashForUpload([includes: "*.exe"])
                                        }
                                /******************************************************************************************************/

                            }

                            dir(buildRoot + packageOutputDir){
                                if(isInstrumented){
                                    def instruPackageName = "MVISION_Endpoint_Instrumented_INTERNAL_USE_ONLY_${env.PRODUCTVERSION}_${env.BUILDVERSION}.${env.ORBIT_BUILD_NUMBER}.zip"
                                    bat "rename MVISION_Endpoint_Installer_x64_DEBUG_${env.PRODUCTVERSION}_${env.BUILDVERSION}.${env.ORBIT_BUILD_NUMBER}.zip " + instruPackageName

                                }

                                // Stash deliverables for upload to artifactory
                                //buildProfile.stashForUpload([includes: "*.zip"])
                            }
                        }

                dir(buildRoot + packageOutputDir){

                    println "Packaging: Directory listing is: "
                    bat 'dir /s/b'
                }

                if(!isInstrumented){
                    /********************************************* Verdir Scan *********************************************************************************/
                    println "Now going to run VERDIR scan!!!"

                    // need to copy over files from BuildResults to Packaging dir before running Verdir
                    dir( buildRoot + x64ReleaseBuild){

                        bat 'copy /y mfemve.exe ' + buildRoot + packageOutputDir
                        bat 'copy /y notificationui.exe ' + buildRoot + packageOutputDir
                        bat 'copy /y pwduninstall.exe ' + buildRoot + packageOutputDir
                        bat 'copy /y resources.dll ' + buildRoot + packageOutputDir
                        bat 'copy /y mveproviders64.dll ' + buildRoot + packageOutputDir
                        bat 'copy /y mveamsiguard64.dll ' + buildRoot + packageOutputDir
                    }

                    // need to copy over files from BuildResults to Packaging dir before running Verdir
                    dir( buildRoot + x86ReleaseBuild){


                        bat 'copy /y mveproviders32.dll ' + buildRoot + packageOutputDir
                        bat 'copy /y mveamsiguard32.dll ' + buildRoot + packageOutputDir
                    }

                    try
                    {

                        //this verdirExclusionsFile refers to the content inside the cloned git repo that contains exclusions.txt for each project
                        timeout(10)
                                {
                                    def verdirTargetDir = buildRoot + packageOutputDir
                                    println 'Running verdir to target dlls, exes and installers built...' + verdirTargetDir

                                    dir(buildRoot)
                                            {
                                                verdir.runVerdir([targetFile: "MVISION_Endpoint_1.0.0_exclusions.txt", targetDir: verdirTargetDir])
                                                //buildProfile.stashForUpload([includes: "verdir.log"])
                                            }
                                }
                    }
                    catch (err) {
                        println "Verdir exclusion file not configured - " + err
                    }

                    /******************************************** END OF VERDIR SCAN *************************************************************************************/
                }
            }

    if(!isInstrumented)
    {
        // Create package for localpolicyconfig tool:
        dir(workspaceDir + "/source_code/endpoint/BuildResults/Output/x64/Release/")
                {

                    bat 'mkdir tools'
                    bat 'copy /y localpolicyconfig.exe tools'
                }

        dir(workspaceDir + "/source_code/endpoint/BuildResults/Output/x64/Release/tools")
                {
                    ziputils.createZip([
                            fileName: "tools.zip",
                            input   : "."
                    ])

                    //buildProfile.stashForUpload([includes: "tools.zip"])
                    //archive 'tools.zip'
                }
    }
}

def fnTestSignFiles(envVariables, path, listOfFiles)
{

    def buildRoot           = envVariables['buildRoot']
    def signToolFolder      = buildRoot + '/source_code/sign/'
    def mcafeePFXFile       = buildRoot + "\\SDKs\\SysCore\\SDK\\test_signing\\mcafeetest.pfx"

    def filesForSigning = []
    for (String item : listOfFiles)
    {
        fileToSign = path + item
        filesForSigning.add(fileToSign)
    }

    //Commenting this out to reduce signing overhead
    /*for(String signFile : filesForSigning)
    {
        bat signToolFolder + 'signtool.exe sign /fd sha1 /f ' + mcafeePFXFile + ' ' + signFile
    }*/
}

/*
 *call this method to sign files before we package, take a string , which is path, and a list of files
 *
 */
def fnProdSignFiles(path, listOfFiles, highIntegrity){

    def filesForSigning = []
    for (String item : listOfFiles)
    {
        fileToSign = path + item
        filesForSigning.add(fileToSign)
    }

}

def fnParseString(String buildversion){

    println "about to parse string"
    println "build version is: " + buildversion

    String[] tokens = buildversion.split("\\.");

    env.majorver = tokens[0];
    env.minorver = tokens[1];
    env.subminorver = tokens[2];

    println "majorver is: " + env.majorver
    println "minorver is: " + env.minorver
    println "subminorver is: " + env.subminorver

}
