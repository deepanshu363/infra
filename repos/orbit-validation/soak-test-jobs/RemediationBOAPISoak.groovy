#!Groovy
/**
 * This is the initial REMEDIATIONBOAPI(GwyrAPI) Direct API jenkinsfile for Windows
 * ----------------------------------------------
 * - Runs Visual Studio 2017 to compile
 * - Produces .exe file that prints "hello world"
 * - Runs Bullseye and Coverity analysis
 * - Performs dual signing of the executable file
 * - Packages artifacts in a zip file format
 * - Performs AV scan of build files pre-delivery
 * - Uploads executable file into Artifactory and publishes URL into Radar
 * - Radar results are published here:
 *   https://radar.prd.corp.mcafee.com/Solutions/Dynamic%20Endpoint/3.0.0/EndpointFutures/1/Remediation-BOAPI/1.0.0
 */

boolean buildon = true
boolean automationOn = false

/************** env variables for Bugzilla *************/

env.BugTrackingProductName      = "Endpoint Futures"
env.BugTrackingProductVersion   = "1.0"
env.BugTrackingComponents       = 'Gwyr'
/******************************************************/

buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "1.0.0"
env.majorver = null
env.minorver = null
env.subminorver = null

env.DEBUGLEVEL = '4'

env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/RemediationBOAPISoak"
env.ORBIT_TEST_JOB = true

def String ecmOverrideString = "override for an eCM dependency in the eCM format, VERSION.BUILD.PACKAGE (major version, minor version, patch version, build number, package number) e.g.,15.7.0.450.4"
def String orbitOverrideString = "Override for Orbit dependency in Orbit format - Version.build e.g 11.0.0.100"
String projName = "GWYR"

env.OrbitUseProdDependencies = false
env.skipECM = true // this is to prevent MockECM from running

String x64Build = "\\gwyr-source\\Gwyr\\x64\\Direct_API_Release\\"
String x86Build = "\\gwyr-source\\Gwyr\\x86\\Direct_API_Release\\"
String packageDir = "\\gwyr-source\\Gwyr\\Packaging\\"
String packageOutputDir = "\\gwyr-source\\Gwyr\\x64\\Packaging\\"
String packageOutputDirx86 = "\\gwyr-source\\Gwyr\\x86\\Packaging\\"

String latestDatauploaderBuildNo = null


println "We are running in: " + env.ORBIT_BUILD_ENV

properties([
		buildDiscarder(logRotator(artifactDaysToKeepStr: '2', artifactNumToKeepStr: '', daysToKeepStr: '3', numToKeepStr: '10')),
		[$class: 'RebuildSettings', autoRebuild: false, rebuildDisabled: false],
		//[$class: 'JobPropertyImpl', throttle: [count: 8, durationName: 'hour']],
		parameters([

				// BRANCH_OVERRIDE
				string(defaultValue: '00f520e2cd7913f2984bdf45ea86dbe82545b20d', description: 'branchOverride', name: 'BRANCH_OVERRIDE'),

				string(defaultValue: 'w2k8_latest', description: 'Project Build Node Label', name: 'projNodeLabel'),
				//AAC_SDK Override
				string(defaultValue: '', description: 'AAC SDK' + ecmOverrideString, name: 'AAC_SDK_OVERRIDE'),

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

				//Build Comment
				string(defaultValue: '', description: 'Build Comment (250 char limit): \n e.g., the reason for the build', name: 'BUILD_COMMENT'),
				//Kick off Down Stream Job
				booleanParam(defaultValue: false, description: 'Kick off downstream projects', name: 'KICK_OFF_DOWNSTREAM_JOB')
		]),
        //pipelineTriggers([cron('@hourly')])
])

buildnode(params.projNodeLabel) {

	// Setup local variables
	global()
	def workspaceDir                = "${env.WORKSPACE}"
	def buildRoot                   = env.WORKSPACE
	def dataUploaderDirectory       = "${env.WORKSPACE}" + "\\DataUploader";
	def insrtuUnitTestBuildResults  = "${env.WORKSPACE}" + "\\insrtuUnitTestBuildResults";
	def instruBuildResults          = "${env.WORKSPACE}" + "\\instruBuildResults";

	//environment variables:
	def AAC_SDK_PATH 	= buildRoot + "\\SDKs\\SysCore"

	/*
    // This is for ISO compatibility:
    def swidLoc = buildRoot + packageDir
    // TO DO: check if we need unique number:
    def tagFile = 'regid.1995-01.com.mcafee_' + projName + '.swidtag'
    env.SWIDFILE = swidLoc + tagFile
    */

	// This is for ISO compatibility:
	def swidLoc         = buildRoot + packageDir
	def tagFile         = 'com.mcafee_' + projName + '.swidtag'
	env.SWIDLOCATION    = swidLoc
	env.SWIDFILE        = tagFile
	env.SWIDPRODUCTID   = "GWYR"


	if(buildon){
		prebuild() {
			print "branch name is :" + env.BRANCH_NAME

			// Checkout source code and dependencies

			println "INFO: Testing from inside of prebuild()."

			// Pull down source code for compilation
			buildProfile.addGIT([
					project: "/shared/gwyr",
					branch : params.BRANCH_OVERRIDE,
					server : "ssh://git@github-lvs.corpzone.internalzone.com",
					target : "gwyr-source"
			])

			print "Download VSCORE dependencies"
			buildProfile.addECM([
					buildOverride       : env.AAC_SDK_OVERRIDE,
					project     		: 'VSCORE',
					version     		: '15.8.0',
					buildState  		: 'Released WHQL-signed to QA (RTQA_WHQL)',
					packageNumber  		: "latest",
					files               : [
							("VSCore*.zip"): "dependencies\\syscore_packages\\"
					]
			])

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

			println "Datauploader build is:" + latestDatauploaderBuildNo

			// Unzip dependent SDK's to
			utils.unzipFile(
					[
							files: [
									[
											fileName : "dependencies\\syscore_packages\\VSCore*.zip",
											targetDir: AAC_SDK_PATH
									]
							]
					]
			)

			//parse the buildversion number, getting major, minor and subminor version numbers
			fnParseString(env.BUILDVERSION)

			// Generate required versioning files for applying version info to compiled binaries.

			dir("gwyr-source/gwyr/version") {
				def tokenReplacement = [_MAJORVER_       : env.majorver,
										_MINORVER_       : env.minorver,
										_SUBMINORVER_    : env.subminorver,
										_PRODUCT_VERSION_: env.BUILDVERSION,
										_BUILDNUM_       : env.ORBIT_BUILD_NUMBER
				]
				println "Token Replacement finished "
				def inputFile = "version.int"
				def outputFile = "version.ver"
				visualstudio.updateVersionInfo(inputFile, tokenReplacement, outputFile)
				archive 'version.ver'
				println "Before stash for upload "
				buildProfile.stashForUpload([includes: "version.ver"])
			}

		}

		compile() {
			// Compile source code and generate required artifacts
			println "INFO: Testing from inside of compile()."

			// Run Bullseye and Coverity analysis in parallel to the standard build
			timeout(time: 1, unit: 'HOURS') {

				env.AAC_SDK_HOME 	= AAC_SDK_PATH + "\\SDK"  // the zip contains the toplevel SDK folder

				println "ENV the AAC SDK home is : " + env.AAC_SDK_HOME

				def slnFile = buildRoot + "\\gwyr-source\\gwyr\\Gwyr.sln"
				dir(pwd()) {
					/*AAC_SDK_PATH:
					E:\workspace\Echelon\1.0.0\Echelon\1.0\Echelon-Endpoint\SDKs\SysCore

					env.AAC_SDK_HOME:
					E:\workspace\Echelon\1.0.0\Echelon\1.0\Echelon-Endpoint\SDKs\SysCore/SDK
					*/

					//TO DO: fix paths, dont hardcode!!!
					withEnv(["AAC_SDK_HOME=${workspaceDir}\\SDKs\\SysCore\\SDK"]) {
						// sleep time: 40, unit: 'MINUTES'
						println "printing out SDK paths: "
						bat 'echo %AAC_SDK_HOME%'

						println "INFO: Building in visualStudio."

						visualstudio([
								version         : "15",
								solutionFile    : slnFile,
								targets         : "Direct_API_Release|x64",
								enableCoverity: false,
								enableBullseye: false,
								logName         : "remediation_boapi-x64-directapirelease.log",
								stashForTest    : true,
								filesToBackup   : 'gwyr-source\\Gwyr\\x64\\Direct_API_Release\\'

						])

						visualstudio([
								version         : "15",
								solutionFile    : slnFile,
								targets         : "Direct_API_Release|x86",
								enableCoverity: false,
								enableBullseye: false,
								logName         : "remediation_boapi-x86-directapirelease.log",
								stashForTest    : true,
								filesToBackup   : 'gwyr-source\\Gwyr\\x86\\Direct_API_Release\\'

						])

						visualstudio([
								version : "15",
								solutionFile: slnFile,
								targets : "Direct_API_Debug|x64",
								enableCoverity: false,
								enableBullseye: false,
								logName : "remediation_boapi-x64-directapidebug.log",
								stashForTest    : true,
								filesToBackup   : 'gwyr-source\\Gwyr\\x64\\Direct_API_Debug\\'
						])

						visualstudio([
								version : "15",
								solutionFile: slnFile,
								targets : "Direct_API_Debug|x86",
								enableCoverity: false,
								enableBullseye: false,
								logName : "remediation_boapi-x86-directapidebug.log",
								stashForTest    : true,
								filesToBackup   : 'gwyr-source\\Gwyr\\x86\\Direct_API_Debug\\'
						])

						visualstudio([
								version         : "15",
								solutionFile    : slnFile,
								targets         : "Direct_API_UnitTest|x64",
								enableCoverity  : false,
								enableBullseye  : false,
								logName         : "remediation_boapi-x64-directapiunit.log",
								stashForTest    : true,
								filesToBackup   : 'gwyr-source\\Gwyr\\x64\\Direct_API_UnitTest\\'
						])

						visualstudio([
								version         : "15",
								solutionFile    : slnFile,
								targets         : "Direct_API_UnitTest|x86",
								enableCoverity  : false,
								enableBullseye  : false,
								logName         : "remediation_boapi-x86-directapiunit.log",
								stashForTest    : true,
								filesToBackup   : 'gwyr-source\\Gwyr\\x86\\Direct_API_UnitTest\\'
						])
					}
				}
			}
			println "INFO: Finished with visualStudio."
		}

		testing('Unit Test', true) {

			def envVariables = [:]

			envVariables['BUILDRECORDID'] = env.BUILD_RECORD_ID

			/***********************************************************************************************************************/

			// Run the unit tests (get run on x64 OS!!!):
			dir(buildRoot + "/gwyr-source/gwyr/x64/Direct_API_UnitTest") {
				// Runs the unit tests for x64
				fnProcessUnitTests(dataUploaderDirectory, envVariables, 'x64',buildProfile, buildRoot + "\\gwyr-source\\gwyr\\x64\\Direct_API_UnitTest")
			}

		}


		prepackage() {
			// Tasks prior to packaging and delivery e.g. signing files
			// Setup the verdirExclusionsFile to use, and Execute verdir
			println "INFO: Testing from inside of prepackage()."

			//bat 'mkdir build'
			//bat 'move ' + projName + '\\x64 build\\x64'

			// Create list of files for signing
			def filesToSign = ["GwyrBO.dll", "GwyrInj32.dll" , "GwyrInj64.dll" ]

			/******* call the method to production sign exe's **************/
			fnSignFiles(env.WORKSPACE + "/gwyr-source/gwyr/x64/Direct_API_Release/", filesToSign, true )
			/**************************************************************/

			// this includes Direct API for Release, Debug, and Unit Test
			dir(buildRoot + "/gwyr-source/gwyr/x64"){
				utils.createZip([
						fileName: "REMEDIATIONBOAPIx64-build.zip",
						input   : "."
				])

				buildProfile.stashForUpload([includes: "REMEDIATIONBOAPIx64-build.zip"])
				archive 'REMEDIATIONBOAPIx64-build.zip'

			}

			/******* call the method to production sign exe's **************/
			fnSignFiles(env.WORKSPACE + "/gwyr-source/gwyr/x86/Direct_API_Release/", filesToSign, true )
			/**************************************************************/

			// this includes Direct API for Release, Debug, and Unit Test
			dir(buildRoot + "/gwyr-source/gwyr/x86"){
				utils.createZip([
						fileName: "REMEDIATIONBOAPIx86-build.zip",
						input   : "."
				])

				buildProfile.stashForUpload([includes: "REMEDIATIONBOAPIx86-build.zip"])
				archive 'REMEDIATIONBOAPIx86-build.zip'

			}
		}

		packaging() {

			println "INFO: Testing from inside of packaging()."

			global()

			def pkgNameString = env.BUILD_PARAM_COMPONENT + " " + env.BUILDVERSION + " Build " + env.ORBIT_BUILD_NUMBER  // this should be "RemediationBOAPI 1.0.0 Build XX"

			// Package artifacts for consumption or release

			println "INFO: Testing from inside of packaging()."

			def currentPackageType = "Direct_API_Release"
			def packageLog = 'Packaging_' + currentPackageType + '.log'

			dir( buildRoot + packageDir){
				println "INFO: Testing from inside of packaging directory()."
				bat 'mkdir x64'
				bat 'mkdir x86'
				def x64Pkg = buildRoot + packageDir + "x64"
				def x86Pkg = buildRoot + packageDir + "x86"

				println "x64Pkg location is : " + x64Pkg
				println "x86Pkg location is : " + x86Pkg

			}
			dir( buildRoot + x64Build){

				println "INFO: Testing copying files to x64 packaging output directory()."

				bat 'copy /y GwyrBO.dll ..\\..\\Packaging\\x64'
				bat 'copy /y GwyrBO.lib ..\\..\\Packaging\\x64'
				bat 'copy /y GwyrTool.exe ..\\..\\Packaging\\x64'
				bat 'copy /y GwyrInj64.dll ..\\..\\Packaging\\x64'
				bat 'copy /y GwyrInj32.dll ..\\..\\Packaging\\x64'
				bat 'copy /y vcruntime140.dll ..\\..\\Packaging\\x64'
				bat 'copy /y msvcp140.dll ..\\..\\Packaging\\x64'

				//TODDO: dont have manifest file yet!!!
				//bat 'copy /y ' + packageDir + "Manifest.xml " + pkgDir

				dir( buildRoot + packageDir + "/x64") {
					println "INFO: Testing x64 creating packaging zip folder()."
					utils.createZip([
							fileName: projName + 'x64' + ".zip",
							input   : "."
					])

					// Stash deliverables for upload to artifactory
					buildProfile.stashForUpload([includes: "*.zip"])
				}

			}

			dir( buildRoot + x86Build){

				println "INFO: Testing copying files to x86 packaging output directory()."

				bat 'copy /y GwyrBO.dll ..\\..\\Packaging\\x86'
				bat 'copy /y GwyrBO.lib ..\\..\\Packaging\\x86'
				bat 'copy /y GwyrTool.exe ..\\..\\Packaging\\x86'
				bat 'copy /y GwyrInj32.dll ..\\..\\Packaging\\x86'
				bat 'copy /y vcruntime140.dll ..\\..\\Packaging\\x86'
				bat 'copy /y msvcp140.dll ..\\..\\Packaging\\x86'

				//TODDO: dont have manifest file yet!!!
				//bat 'copy /y ' + packageDir + "Manifest.xml " + pkgDir

				dir( buildRoot + packageDir + "/x86") {
					println "INFO: Testing x86 creating packaging zip folder()."
					utils.createZip([
							fileName: projName + 'x86' + ".zip",
							input   : "."
					])

					// Stash deliverables for upload to artifactory
					buildProfile.stashForUpload([includes: "*.zip"])

				}

			}

			/********************************************* Verdir Scan *********************************************************************************/
			println "Now going to do VERDIR scan!!!"

			/*
            try {

                //this verdirExclusionsFile refers to the content inside the cloned git repo that contains exclusions.txt for each project
                timeout(10) {
                    def verdirTargetDir = "${x64Build}"
                    println 'Running verdir to target dlls, exes and installers built...' + verdirTargetDir

                    dir(buildRoot) {
                        verdir.runVerdir([targetFile: "GwyrAPI_1.0.0_exclusions.txt", targetDir: verdirTargetDir])
                        buildProfile.stashForUpload([includes: "verdir.log"])
                        buildProfile.stashForUpload([includes: "verdir.exclusions"])
                    }
                }

            }
            catch (err) {
                println "Verdir exclusion file not configured - " + err
            }


            */

		}

		delivery() {
			// Archive and upload artifacts into Artifactory
			// This method body has been deleted to prevent unecessary Artifactory/Radar uploads.
		}
	}

	if(env.KICK_OFF_DOWNSTREAM_JOB){
		if (automationOn){

			println "Radar ID is: " + env.BUILD_RECORD_ID
			println "Build number is: " + env.ORBIT_BUILD_NUMBER
			println "Build version is: " + env.BUILDVERSION

			/* orbit.updateBuildMileStoneInRadar([buildMilestone: "Smoke-test: In-Progress", username: "svcacct-orbit-build", comment: "Smoke Test in Progress"]) */

			/* CURL Stuff:
			 *
			 * -H is custom header
			 * -X specify request command to use: GET or POST
			 * -u username
			 * -k insecure - Allow connections to SSL sites without certs (H)
			 *
			 */
			/*
			https://orbit.build.st.corp.mcafee.com/job/Dynamic_Endpoint/job/3.0.0/job/EndpointFutures/job/1/job/Remediation-BOAPI/job/Automation/job/Remediation-BOAPI_Smoke_Tests/job/LAUNCH_SMOKE_TEST_AUTOMATION/
			buildnode('mlos3_latest') {

					sh "curl -k -X POST" +
					" -H `curl -k -u 'jcrowley:d5a3111b62fe17ba1831a1540d2f1602' -X GET 'https://orbit.build.st.corp.mcafee.com/crumbIssuer/api/xml?xpath=concat(//crumbRequestField,%22:%22,//crumb)'` " +
					'https://orbit.build.st.corp.mcafee.com/job/Dynamic_Endpoint/job/3.0.0/job/EndpointFutures/job/1/job/Remediation-BOAPI/job/Automation/job/Remediation-BOAPI_Smoke_Tests/job/LAUNCH_SMOKE_TEST_AUTOMATION/build --user jcrowley:d5a3111b62fe17ba1831a1540d2f1602 ' +
					'--data-urlencode ' +
					'json=\'{"parameter": [{"name":"BUILDRECORDID", "value":"' + env.BUILD_RECORD_ID + '"},{"name":"BUILDRECORDNUMBER", "value":"' + env.ORBIT_BUILD_NUMBER + '"},{"name":"BUILDVERSION", "value":"' + env.BUILDVERSION + '"},{"name":"ONECLOUDVMS", "value":"Smoke_Test*"},{"name":"AUTOMATION_URL", "value":"https://orbit.base.corp.mcafee.com/Remedediation-BOAPI_SmokeTest/remediation-boapi_installer"}, {"name":"ROBOT_COMMAND", "value":"run.bat"},{"name":"BUILDVERSION", "value":"' + latestDatauploaderBuildNo + '"},{"name":"ISINSTRUMENTED", "value":"false"}]}\''

				} */

		}

	}
}

def fnProcessUnitTests(dataUploaderDirectory, envVariables, platform , thisBuildProfile, String targetUTDir) {
	println "Entering fnProcessUnitTests"
	targetUTDir = targetUTDir.replaceAll("\\\\","/").trim()
	if(! targetUTDir.endsWith('/')){ targetUTDir = targetUTDir + "/" }

	def artifactoryServer = Artifactory.server('TRELLIX_PROD')
	def buildInfo = Artifactory.newBuildInfo()
	def buildProfile = thisBuildProfile
	def remediationboapix64results = "remediationboapix64_unit_test_results_" + platform + ".xml"
	def unitTestResult = ""

	try {
		// Run the Unit Tests for Gwyr:
		bat '\"GwyrTool.exe\" unittests --gtest_output=\"xml\"'


	}
	catch (error) {
		unitTestResult = "Unit tests for " + platform + " failed: " + error.message
		println(unitTestResult)
		throw error

	}



	finally {

		// Rename the unit test result file to a more meaningful name.
		bat 'rename test_detail.xml ' + remediationboapix64results

		//mark for upload to artifactory:
		buildProfile.stashForUpload([includes:remediationboapix64results,target:"Direct_API_Unit_Tests/Windows_10/x64"])

		//upload to Radar:
		try {
			//bat '\"' + dataUploaderDirectory + '\\DataUploader.exe\" -b ' + envVariables['BUILDRECORDID'] + ' -t \"Unit Tests (RemediationBOAPI)\" -u  \"null\"' + ' -p \"windows 10\" -a x64 -i ' + remediationboapix64results + ' -e ' + env.ORBIT_BUILD_ENV
			println 'Unit Test results have been uploaded to Radar.'
		}
		catch (e) {
			println 'Error with Radar upload: ' + err

			dir (dataUploaderDirectory) {
				archiveArtifacts 'Main.log'
			}
		}
	}
}


/*
 *call this method to sign files before we package, take a string , which is path, and a list of files
 *
 */
def fnSignFiles(path, listOfFiles, dualSign){

	def filesForSigning = []
	for (String item : listOfFiles) {

		fileToSign = path + item
		filesForSigning.add(fileToSign)

	}

	for (String item : filesForSigning) {

		println "List of files to sign: " + item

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
