#!Groovy
/**
 * Quarantine Management Extension
 * ------------------------------------------------------------------------------------------------
 * Author: Andre Oliveira
 * Date: 15/06/2018
 * Job:
 * - Checks out source code and downloads required dependencies
 * - Runs ant build and sign for ePO extension build
 * - Allows optional running of Coverity and Bullseye builds
 * - Runs Verdir analysis
 * - Performs post-build signing of ePO extension builds
 * - Uploads artifacts to Artifactory
 * - Performs automatic AV scan of source code and artifacts
 * - Publishes results in Radar
 */

import groovy.json.JsonSlurper
import static groovy.json.JsonOutput.toJson

/************** env variables for Bugzilla *************/

env.BugTrackingProductName      = "Echelon"
env.BugTrackingProductVersion   = "19.3"
env.BugTrackingComponents       = 'Management UI'

/******************************************************/

env.OrbitUseProdDependencies = false
env.skipECM = true // this is to prevent MockECM from running

buildProfile = new org.mcafee.orbitbuild()

env.DEBUGLEVEL = '4'

env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/EchelonQuarantineSoak"
env.ORBIT_TEST_JOB = true

String ecmOverrideString = "override for an eCM dependency in the eCM format, VERSION.BUILD " +
        "(Version, Build number) e.g. 5.1.0.523 (Version 5.1.0, Build 523)"
String dxlOverrideString = "override for a DXL dependency"
String branchOverride = "Source branch to use instead of default shown"
String productVersionOverrideString = "Override the Product Version for the build in the format YYMM."
String md5deepLocation = "E:\\Tools\\md5deep\\md5deep"

String latestDatauploaderBuildNo    = null
String latestEchelonBuildNo         = null


properties(
        [
                buildDiscarder(
                        logRotator(
                                artifactDaysToKeepStr: '2',
                                artifactNumToKeepStr: '',
                                daysToKeepStr: '3',
                                numToKeepStr: '10'
                        )
                ),
                [$class: 'RebuildSettings', autoRebuild: false, rebuildDisabled: false],
                parameters(
                        [
                                string(defaultValue: 'w10_latest', description: 'Project Build Node Label', name: 'projNodeLabel'),

                                // BRANCH_OVERRIDE
                                string(
                                        defaultValue: '30f97468ddb35139065a20e5b08eab0f6efb243e',
                                        description: branchOverride,
                                        name: 'BRANCH_OVERRIDE'
                                ),

                                // BUILD VERSION
                                string(
                                        defaultValue: '19.3.0',
                                        description: branchOverride,
                                        name: 'BUILD_VERSION_OVERRIDE'
                                ),

                                // PRODUCT VERSION
                                string(
                                        defaultValue: "1903",
                                        description: productVersionOverrideString,
                                        name: 'PRODUCT_VERSION_OVERRIDE'
                                ),

                                // EPO OVERRIDE
                                string(
                                        defaultValue: '',
                                        description: 'EPO ' + ecmOverrideString,
                                        name: 'EPO_OVERRIDE'
                                ),

                                string(
                                        defaultValue: '',
                                        description: 'DXL ' + dxlOverrideString,
                                        name: 'DXL_OVERRIDE'
                                ),

                                // Coverity Build
                                booleanParam(
                                        defaultValue: false,
                                        description: "Create a Coverity Build",
                                        name: 'COVERITY_BUILD'
                                ),

                                // Run API Scanner
                                booleanParam(
                                        defaultValue: true,
                                        description: "Run API Scanner",
                                        name: 'RUN_APISCANNER'
                                ),

                                // Run GLOBALYZER
                                booleanParam(
                                        defaultValue: true,
                                        description: "Run GLOBALYZER",
                                        name: 'RUN_GLOBALYZER'
                                ),



                                //Kick off Down Stream Job
                                booleanParam(defaultValue: false, description: 'Kick off downstream projects', name: 'KICK_OFF_DOWNSTREAM_JOB')

                        ]
                )//,



//                pipelineTriggers([cron('@midnight'), pollSCM('H/60 * * * *')])




        ]
)


env.BUILDVERSION    = params.BUILD_VERSION_OVERRIDE
env.PRODUCTVERSION  = params.PRODUCT_VERSION_OVERRIDE
env.BRANCH_NAME     = params.BRANCH_OVERRIDE

buildnode(params.projNodeLabel)
        {


            def dataUploaderDirectory = "${env.WORKSPACE}" + "\\DataUploader";

            println "Environment is : " +  env.ORBIT_BUILD_ENV

            // Make Orbit global variables available
            global()
            // Used in prebuild drive mapping
            def mappedDriveLetter = utils.getAnAvailableScratchPadDriveLetter()
            // Workspace root variable
            def buildRoot = env.WORKSPACE
            String packageDir       = "\\echelon-source\\endpoint\\Packaging\\"
            // Use for Verdir and Globalyzer (if ever added)
            def thisProject = "Quarantine-Mgmt"





            prebuild() {
                // Checkout source code and download dependencies (EPO and APISCANNER) from eCM
                // Set and generate build.properties files for ant build and signing in compile stage
                utils.printDebug([debugLevel: global.ORBIT_INFO, debugString: "Checkout source code"])






                buildProfile.addGIT([
                        project: "/shared/echelon",
                        branch :  params.BRANCH_OVERRIDE,
                        server : "ssh://git@github-lvs.corpzone.internalzone.com",
                        target : "echelon-source"
                ])

                // Download eCM dependencies, ePO and APISCANNER
                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "Download ePO dependencies"]
                )

                def datauploaderBuild = buildProfile.addOrbit(
                        [
                                solution        : "Engineering_Services_Tools",
                                solutionVersion : "1.0.0",
                                project         : "Generic_Tools",
                                projectVersion  : "1.0",
                                component       : "DataUploader",
                                componentVersion: "1.0.0",
                                milestone       : "RELEASED TO WEB (RTW)",
                                targetLocation  : dataUploaderDirectory
                        ]
                )



                latestDatauploaderBuildNo = datauploaderBuild.BUILDNUMBER
                println "datauploader build is:" + latestDatauploaderBuildNo


                // Download from BuildMaster!!!
                buildProfile.addECM(
                        [
                                buildOverride: params.EPO_OVERRIDE,
                                project         : 'EPO',
                                version         : '5.9.1',
                                //buildNumber     : '251',
                                buildState      : 'Released to Web (RTW)',
                                files           : [

                                        ("Release\\lib\\**")                         			: "epo\\lib\\",
                                        ("Release\\server\\bin\\**")                         	: "epo\\server\\bin\\",
                                        ("Release\\server\\lib\\**")							: "epo\\server\\lib\\",
                                        ("Release\\compile\\lib\\epo\\**")						: "epo\\compile\\lib\\epo\\",
                                        ("Release\\extensions\\core\\EPOCore.zip")           	: "epo\\Server\\extensions\\installed\\",
                                        ("Release\\extensions\\core\\ComputerMgmt.zip")      	: "epo\\Server\\extensions\\installed\\",
                                        ("Release\\extensions\\core\\CommonEvents.zip")      	: "epo\\Server\\extensions\\installed\\",
                                        ("Release\\extensions\\core\\PolicyMgmt.zip")        	: "epo\\Server\\extensions\\installed\\",
                                        ("Release\\extensions\\core\\RepositoryMgmt.zip")    	: "epo\\Server\\extensions\\installed\\"


                                ]
                        ]
                )

                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "Download DXL dependencies"]
                )

                buildProfile.addECM(
                        [
                                buildOverride: params.DXL_OVERRIDE,
                                project      			: 'DXL',
                                version      			: '4.1.0',
                                buildState              : 'Released to Web (RTW)',
                                packageNumber       	: 'latest',
                                files        : [
                                        ("extensions\\**")                         			: "epo\\Server\\extensions\\installed\\",
                                ]
                        ]
                )

                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "Download APISCANNER dependencies"]
                )

                // Get APISCANNER
                buildProfile.addECM(
                        [
                                buildOverride: params.APISCANNER_OVERRIDE,
                                project      			: 'APISCANNER',
                                version      			: '4.6.0',
                                //buildNumber		    : '',
                                packageNumber       	: 'latest',
                                promotionStateNumber	: '500',
                                files        : [
                                        ("ApiScannerSDK.zip"): "epo\\apiscanner\\"
                                ]
                        ]
                )

                utils.printDebug([debugLevel: global.ORBIT_INFO, debugString: "Unzip eCM dependencies"])
                utils.unzipFile(
                        [
                                files: [


                                        [
                                                fileName : buildRoot + "\\epo\\Server\\extensions\\installed\\EPOCore.zip",
                                                targetDir: buildRoot + "\\epo\\Server\\extensions\\installed\\EPOCore"
                                        ],
                                        [
                                                fileName : buildRoot + "\\epo\\Server\\extensions\\installed\\ComputerMgmt.zip",
                                                targetDir: buildRoot + "\\epo\\Server\\extensions\\installed\\ComputerMgmt"
                                        ],
                                        [
                                                fileName : buildRoot + "\\epo\\Server\\extensions\\installed\\CommonEvents.zip",
                                                targetDir: buildRoot + "\\epo\\Server\\extensions\\installed\\CommonEvents"
                                        ],

                                        [
                                                fileName : buildRoot + "\\epo\\Server\\extensions\\installed\\PolicyMgmt.zip",
                                                targetDir: buildRoot + "\\epo\\Server\\extensions\\installed\\PolicyMgmt"
                                        ],
                                        [
                                                fileName : buildRoot + "\\epo\\Server\\extensions\\installed\\RepositoryMgmt.zip",
                                                targetDir: buildRoot + "\\epo\\Server\\extensions\\installed\\RepositoryMgmt"
                                        ],
                                        [
                                                fileName : buildRoot + "\\epo\\apiscanner\\ApiScannerSDK.zip",
                                                targetDir: buildRoot + "\\epo\\apiscanner"
                                        ],
                                        [
                                                fileName : buildRoot + "\\epo\\Server\\extensions\\installed\\\\DXLBrokerMgmtExt*.zip",
                                                targetDir: buildRoot + "\\epo\\Server\\extensions\\installed\\DXLBrokerMgmt"
                                        ],
                                        [
                                                fileName : buildRoot + "\\epo\\Server\\extensions\\installed\\\\DXLClientMgmtExt*.zip",
                                                targetDir: buildRoot + "\\epo\\Server\\extensions\\installed\\DXLClientMgmt"
                                        ],
                                        [
                                                fileName : buildRoot + "\\epo\\Server\\extensions\\installed\\\\DXLClientExt*.zip",
                                                targetDir: buildRoot + "\\epo\\Server\\extensions\\installed\\DXLClient"
                                        ]

                                ]
                        ]
                )


                // Set build.properties files for ePO extension ant build and sign
                // Values need to be set as shown in build.properties
                def ProducVersion = env.BUILDVERSION
                def ProductBuildNumber = env.ORBIT_BUILD_NUMBER
                def fipssignextensionskeystore = mappedDriveLetter + ":/BServer/Orion/ext-mcafee" +
                        ".keystore"
                def fipssignbinarykeystore = mappedDriveLetter + ":/BServer/Orion/bin-sign.keystore"

                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "Set build.properties for ePO " +
                                "extension build"]
                )
                secureenv() {
                    def fipssignextensionskeystorepwd = "${FIPSEXTKEYPW}"
                    def fipssignbinarykeystorepwd = "${FIPSBINKEYPW}"

                    String ePO_PATH = buildRoot.replace("\\", "/") + "/epo"

                    println "ePO_PATH is: " +  ePO_PATH 

                    dir(buildRoot + "\\echelon-source\\quarantine_ext") {
                        utils.searchAndReplace(
                                [
                                        fileToReplace  : "build.properties.cm",
                                        replacementFile: "build.properties",
                                        input          : [
                                                _EPOPATH_         : ePO_PATH

                                        ]
                                ]
                        )

                        //archive this file so we can view it
                        archive 'build.properties'

                    }



                    dir(buildRoot + "\\echelon-source\\quarantine_ext\\install",) {
                        utils.searchAndReplace(
                                [
                                        fileToReplace  : "extension.properties.cm",
                                        replacementFile: "extension.properties",
                                        input          : [
                                                _PRODUCT_VERSION_	: env.BUILDVERSION,
                                                _BUILDNUM_			: env.ORBIT_BUILD_NUMBER,
                                                _PRODUCTVERSION_    : env.PRODUCTVERSION
                                        ]
                                ]
                        )

                        //archive this file so we can view it
                        archive 'extension.properties'


                        // Delete file so its not packaged!!!
                        bat "del /f extension.properties.cm"

                    }


                }



                // Just generate build.properties from build.properties.cm (no settings need changing)
                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "Create build.properties for common " +
                                "console"]
                )



                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "build.properties setting complete"]
                )

                if(params.RUN_GLOBALYZER){
                    println "Running Globalyzer"
                    // Run Globalyzer - if it fails to run, build will continue.
                    // L10n engineer includes Globalyzer as follows:
                    // - Commit Globalyzer project file, project.gproj in \L10N\Globalyzer
                    // - Set project name globalyzer.globalyzerPn.
                    // - Set scan names globalyzer.globalyzerSn in comma-separated format e.g. globalyzer.globalyzerSn = "CPP,HTML,JavaScript"

                    try {
                        dir(buildRoot + "\\echelon-source") {
                            globalyzer.globalyzerPn = "Echelon"
                            globalyzer.globalyzerSn = "Java"
                            globalyzer.globalyzerVerOverride = "5.2"
                            globalyzer.runGlobalyzer()

                            // Stash Globalyzer Report Files (detailed .xls reports).
                            try {
                                buildProfile.stashForUpload([includes: "L10N\\Globalyzer\\*.xls", catchFail: true])
                                println "Globalyzer Detailed Reports upload to Artifactory"
                            }
                            catch (err) {
                                utils.printDebug(
                                        [debugLevel: global.ORBIT_WARN, debugString: "Failed to upload globalyzer results, possible error while generating them: " + err]
                                )
                            }
                        }
                    }
                    catch (err) {
                        println "Globalyzer failed to run - " +  err
                    }

                }


            }

            compile() {
                // Compile source code and generate required artifacts
                // Map drive to location of the Orion key on Buildmaster, for use with the ANT script.
                // Define all env variables needed for build
                // Run ant builds for ePO extension build and signing


                println "Going to build the extension"

                // Define all env variables needed for build
                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "Define all env variables needed for" +
                                " build"]
                )


                env.EPOFILES = buildRoot + "\\ePO"


                env.EPO_VERSION = "4.6"
                //env.JAVA_HOME = "E:\\Tools\\jdk1.7.0_07-x64"
                env.JAVA_HOME = "E:\\tools\\openjdk1.8.0_152"


                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "PATH has been reset to: " + env.PATH]
                )

                // Run ant builds for ePO extension build and signing
                utils.printDebug(
                        [debugLevel: global.ORBIT_INFO, debugString: "Run ant build for ePO extension " +
                                "build"]
                )

                def antBuildCommand = 'E:\\Tools\\ANT_182\\bin\\ant.bat dist'


                simpleworkflow(
                        [
                                buildCommand  : antBuildCommand,
                                buildDir      : buildRoot + '\\echelon-source\\quarantine_ext',
                                buildLog      : 'antBuild.log',
                                errorString   : 'BUILD FAILED',
                                enableCoverity: params.COVERITY_BUILD

                        ]
                )


                dir(buildRoot + "\\echelon-source\\quarantine_ext") {

                    bat 'xcopy /Y /I /E build Release_Build'

                }
            }

            prepackage() {
                // Tasks prior to packaging and delivery
                // Post build signing of builds
                // Stash artifacts for artifactory upload
                // Run Verdir
                // Post build signing of builds
                // Run APISCANNER

                //bat 'set path "%path%;E:\\Tools\\ANT_182\\bin"'

                String myPath=env.PATH +";E:\\Tools\\ANT_182\\bin"

                withEnv(["ANT_HOME=E:\\Tools\\ANT_182","PATH=${myPath}"]) {

                    if(params.RUN_APISCANNER){
                        println "Going to run apiscanner"
                        dir(buildRoot + "\\epo\\apiscanner"){
                            int returnStatus
                            try{

                                def cmdString = 'McAfee_Internal_ViolationScan.bat ' + buildRoot + "\\echelon-source\\quarantine_ext\\Release_Build\\QTN_MGT_1000.zip"
                                // Will return zero if all is ok!!!
                                returnStatus = utils.silentCmdWithStatus(cmdString)
                                println "return code from api scanner call is: " + returnStatus


                                //bat 'McAfee_Internal_ViolationScan.bat ' + buildRoot + "\\echelon-source\\extension\\Release_Build\\ECHELON_1000.zip"
                            }
                            catch(error){

                                println 'Error with apiscanner: ' + error


                            }

                            if (returnStatus != 0){
                                log.error "ERROR: APISCANNNER: McAfee_Internal_ViolationScan.bat execution failed"
                                //currentBuild.result = 'FAILURE'

                            }

                            //create a zip with output
                            utils.createZip([
                                    fileName: "api_scanner_results.zip",
                                    input   : "ExtensionMetrics.xml,ExtensionPluginMetrics.txt"
                            ])

                            //Archive the output:
                            buildProfile.stashForUpload(
                                    [
                                            includes: "api_scanner_results.zip"
                                    ]
                            )


                        }

                    }

                    utils.printDebug(
                            [debugLevel: global.ORBIT_INFO, debugString: "Sign ePO extension build"]
                    )

                    println "Going to sign "


                    //rename the zip file:
                    println "Renaming the zip file"
                    dir(buildRoot + "\\echelon-source\\quarantine_ext\\Release_Build") {

                        bat 'rename QTN_MGT_1000.zip ' + "Quarantine_Mgmt_epo_extn_" + env.PRODUCTVERSION + "_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip"

                    }


                    utils.printDebug([debugLevel: global.ORBIT_INFO, debugString: "End build signing"])

                    // Stash builds for artifactory upload
                    dir(buildRoot + "\\echelon-source\\quarantine_ext\\Release_Build") {
                        buildProfile.stashForUpload(
                                [
                                        includes: "Quarantine_Mgmt_epo_extn_" + env.PRODUCTVERSION + "_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip"
                                ]
                        )

                    }



                    // Run Verdir
                    println "Running Verdir scan!!!"

                    utils.printDebug([debugLevel: global.ORBIT_INFO, debugString: "Execute verdir"])


                    productExclusionsFile = thisProject + "_1.0.0_exclusions.txt"

                    utils.printDebug(
                            [debugLevel: global.ORBIT_INFO, debugString: "Product Exclusions File : " +
                                    productExclusionsFile]
                    )
                    try {
                        dir(buildRoot) {
                            verdir.runVerdir(
                                    [
                                            targetDir : buildRoot + "\\echelon-source\\quarantine_ext\\Release_Build"
                                    ]
                            )
                            buildProfile.stashForUpload([includes: "verdir.log", catchFail: "true"])
                            buildProfile.stashForUpload([includes: "verdir.exclusions", catchFail: "true"])
                            buildProfile.stashForUpload([includes: "cm_utils\\verdir.exclusions", catchFail: "true"])
                            //buildProfile.stashForUpload([includes: "**\\" + productExclusionsFile])

                        }
                    }
                    catch (err) {
                        utils.printDebug(
                                [debugLevel: global.ORBIT_INFO, debugString: "Product Exclusions File not " +
                                        "configured - " + err]
                        )
                    }

                    //Run md5deep on everything and log the result
                    dir(buildRoot) {
                        bat md5deepLocation + " -r *.* >> md5sumswinbuild.log"
                        archive 'md5sumswinbuild.log'
                        buildProfile.stashForUpload([includes: 'md5sumswinbuild.log'])
                    }
                }

            }

            packaging() {
                // Package artifacts for consumption or release
                // For this product final artifacts are ready from prepackage stage, no further
                // packaging is needed
            }

            delivery() {
                // Upload artifacts into Artifactory
                // Automatic AV Scan run on source code and artifacts
                utils.printDebug([debugLevel: global.ORBIT_INFO, debugString: "Artifactory upload"])
                // The two lines below have been commented to prevent unecessary Artifactory/radar uploads.
                // buildProfile.uploadToArtifactory()
                // buildProfile.publishBuildInfo()
            }



            if(env.KICK_OFF_DOWNSTREAM_JOB){

                println "Radar ID is: " + env.BUILD_RECORD_ID
                println "Build number is: " + env.ORBIT_BUILD_NUMBER
                println "Build version is: " + env.BUILDVERSION
                println "datauploader build is:" + latestDatauploaderBuildNo


                //orbit.updateBuildMileStoneInRadar([buildMilestone: "Smoke-test: In-Progress", username: "svcacct-orbit-build", comment: "Smoke Test in Progress"])

                /* CURL Stuff:
                 *
                 * -H is custom header
                 * -X specify request command to use: GET or POST
                 * -u username
                 * -k insecure - Allow connections to SSL sites without certs (H)
                 *
                 */

                /*
                buildnode('mlos3_latest') {

                        sh "curl -k -X POST" +
                        " -H `curl -k -u 'jcrowley:d5a3111b62fe17ba1831a1540d2f1602' -X GET 'https://orbit.build.st.corp.mcafee.com/crumbIssuer/api/xml?xpath=concat(//crumbRequestField,%22:%22,//crumb)'` " +
                        'https://orbit.build.st.corp.mcafee.com/job/Echelon/job/Automation/job/Launch_Extension_Testing/build --user jcrowley:d5a3111b62fe17ba1831a1540d2f1602 ' +
                        '--data-urlencode ' +
                        'json=\'{"parameter": [{"name":"BUILDRECORDID", "value":"' + env.BUILD_RECORD_ID + '"},{"name":"BUILDRECORDNUMBER", "value":"' + env.ORBIT_BUILD_NUMBER + '"},{"name":"BUILDVERSION", "value":"' + env.BUILDVERSION + '"},{"name":"ONECLOUDVMS", "value":""},{"name":"AUTOMATION_URL", "value":"http://10.33.124.53/extension_builds/"}, {"name":"ROBOT_COMMAND", "value":""},{"name":"DATAUPLOADERBUILD", "value":"' + latestDatauploaderBuildNo + '"},{"name":"ISINSTRUMENTED", "value":"false"}]}\''


                    }*/



            }



        }










