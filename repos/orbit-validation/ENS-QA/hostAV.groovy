#!Groovy

/* *************************************************************************************************
     Sample Orbit Jenkinsfile
     for Job Types: "BuildAndPackage" or "Package"
     (Job Type Info https://confluence-lvs.prod.mcafee.com/pages/viewpage.action?pageId=37300576)
   *************************************************************************************************
*/

// Create an Orbit build object
// This is mandatory
buildProfile = new org.mcafee.orbitbuild()

// Orbit Job Type
//env.ORBIT_JOB_TYPE = "BuildAndPackage"

// Global Jenkins variables

// Build version
// This is mandatory - it refers to the version of the component being built
// This will appear as the component version in Radar
env.BUILDVERSION = "10.7.0"

// Log debug level (in decresing levels of verbosity):
//   Debug = "4" --> default
//   Info  = "3"
//   Warn  = "2"
//   Error = "1"
//   Fatal = "0"
env.DEBUGLEVEL = "3"
env.ORBIT_TEST_JOB=true
// Job notifications email address (comma seperated)
env.EMAIL_DL = "mohit_pawar@mcafee.com"
env.skipECM = false

// Send notification email only when Job fails
env.EMAIL_ONLY_ON_FAILURE = true

env.SUBMIT_BUILD_AGENT_INFO_TO_RADAR = true
env.CAUSECHAIN_ENABLED = 'true'

env.SWIDFILE        = "com.mcafee_Threat_Prevention.swidtag"
env.SWIDPRODUCTID   = "Threat_Prevention"

// Bugzilla information
// See https://confluence-lvs.prod.mcafee.com/display/ORBIT/How+to+include+Bugzilla+in+jenkinsfile
env.BugTrackingProductName    = ""
env.BugTrackingProductVersion = ""
env.BugTrackingComponents     = ""

WINDOWS_PATH_SEPARATOR    = "\\"
PATH                      = [:]

def CheckOutENSRepo() {
	gitbranch=env.BRANCH_NAME
	if(!utils.isNullOrEmptyString(params.gitSHA)){
	gitbranch=params.gitSHA
	}
    def checkoutFolder = "${PATH.absolute_source_dir}\\ENS\\${env.BUILD_RECORD_ID}"
    def sha = buildProfile.addGIT([
				instance: "trellix",
                project   : "/trellix-products/ENS.git",
                branch    : gitbranch,
                target    : checkoutFolder,
                lfsRepo   : "ENS-git-lfs-local"
            ])
    
    return [path : checkoutFolder, git_sha: sha]
}



def SetLogLevel(String level) {
    switch (level) {
        case "Debug":
            env.DEBUGLEVEL = 4
            log.debug("Setting log level to Debug")
            break
        case "Info":
            env.DEBUGLEVEL = 3
            log.info("Setting log level to Info")
            break
        case "Warn":
            env.DEBUGLEVEL = 2
            log.warn("Setting log level to Warn")
            break
        case "Error":
            env.DEBUGLEVEL = 1
            break
        case "Fatal":
            env.DEBUGLEVEL = 0
            break;
    }
}

def PopulateVersionInfo() {
    def versionMap = ens_common.VersionStringToMap(env.BUILDVERSION)
	build_number = env.ORBIT_BUILD_NUMBER_ONLY

    def versionInfo = [
        _MAJORVER_ : versionMap.major,
        _MINORVER_ : versionMap.minor,
        _SUBMINVER_: versionMap.patch,
        _BUILDNUM_ : build_number,
		_PKGNUM_   : env.ORBIT_PACKAGE_NUMBER,
		_PACKAGENUM_ : env.ORBIT_PACKAGE_NUMBER,
        _AMCORE_PACKAGED_VERSION_ : env.AMCORE_TO_CONSUME,
        _VERSIONBUILDNUM_: "${versionMap.major}.${versionMap.minor}.${versionMap.patch}"
    ]

    log.info("Version info :: ${versionInfo}")
    dir("${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\common") {
        visualstudio.updateVersionInfo("version.int", versionInfo, "version.txt", 'windows-1252')
        buildProfile.stashForUpload([includes: "version.txt", artifactType: "Build"])
    }
	dir("${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\windows") {
        visualstudio.updateVersionInfo("version.int", versionInfo, "version.txt", 'windows-1252')
    }
	dir("${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\installer\\bootstrapper\\setupsp\\setupsp") {
        visualstudio.updateVersionInfo("versionInfo.int", versionInfo, "versionInfo.h", 'UTF-8')
    }
	dir("${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\ePOScripts\\ENDP_AM_1000\\Install") {
        visualstudio.updateVersionInfo("PkgCatalog.xml", versionInfo, "PkgCatalog.xml", 'UTF-8')
    }
	dir("${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\Installer") {
        visualstudio.updateVersionInfo("MasterAM_Harvey_x86.ism", versionInfo, "MasterAM_Harvey_x86.ism", 'UTF-8')
		visualstudio.updateVersionInfo("MasterAM_Harvey_x64.ism", versionInfo, "MasterAM_Harvey_x64.ism", 'UTF-8')
    }
	dir("${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\Installer\\MergeModules") {
        visualstudio.updateVersionInfo("Common_x64_MSM.ism", versionInfo, "Common_x64_MSM.ism", 'UTF-8')
		visualstudio.updateVersionInfo("Common_MSM.ism", versionInfo, "Common_MSM.ism", 'UTF-8')
    }
    dir("${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\Installer\\BootStrapper\\setupSP\\setupSP") {
        visualstudio.updateVersionInfo("setupSP.h", versionInfo, "setupSP.h", 'UTF-8')
    }
    dir("${ens_common.COMMON_PATHS.ens_source_dir}\\hostips\\Windows") {
        visualstudio.updateVersionInfo("version_res.int", versionInfo, "version_res.ver", 'windows-1252')
    }
}

def ArchiveBuildResults() {
    ziputils.createZip(
            [
                fileName: "BuildResults.zip",
                input:  "${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults\\."
            ]
        )    
}

def ArchiveFullZip() {
    ziputils.createZip(
            [
                fileName: "TP.zip",
                input:  "${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults\\full_zip\\."
            ]
        )    
}


// Job properties
properties(
    [
        // Job parameters
        parameters(
            [
                // Job Type
                choice(
                    choices: ["BuildAndPackage", "Package"],
                    description: """ 
                        BuildAndPackage - Build from source and package in a single run.
                        Package - Package (or re-package) an existing build.
                    """,
                    name: "ORBIT_JOB_TYPE"
                ),
                string(
                    defaultValue: "",
                    description: """
						MANDATORY parameter if ORBIT_JOB_TYPE = Package.
                        Build number to package in BuildVersion(10.7.0),BuildNumber(5100) format. e.g. 10.7.0,5100.
						""",						
                    name: "buildToPackage"
                ),
                string(
                    defaultValue: "",
                    description: """
                        VSCore version to consume in the Orbit format major.minor.patch.build.package. e.g. 21.4.0.130.5  
                        The default value is set to the currently pinned VSCore version as defined in common_config.json. 
                        Change this value if you want the build to consume a different VSCore version.""",
                    name: "VSCORE_TO_CONSUME"
                ),
		    
		    string(
                    defaultValue: env.BRANCH_NAME,
                    description: """
                        Git Branch to consume source code""",
                    name: "gitSHA"
                ), 
		   string(
				defaultValue: "10.7.0", 
				description: "Build Version", 
				name: "buildVersion"
			),
                string(
                    defaultValue: "",
                    description: """
                        AMCore version to consume in the Orbit format major.minor.patch.build.package. e.g. 21.4.0.130.5  
                        The default value is set to the currently pinned VSCore version as defined in common_config.json. 
                        Change this value if you want the build to consume a different VSCore version.""",
                    name: "AMCORE_TO_CONSUME"
                ),
                string(
                    defaultValue: "",
                    description: """
                        JCMCore version to consume in the Orbit format major.minor.patch.build.package. e.g. 21.4.0.85.1 
                        The default value is set to the currently pinned JCMCore version as defined in common_config.json. 
                        Change this value if you want the build to consume a different JCMCore version.""",
                    name: "JCMCORE_TO_CONSUME"
                ),
                string(
                    defaultValue: "",
                    description: """
                        Epp2Edr version to consume in the Orbit format major.minor.patch.build e.g. 1.0.0.222 
                        The default value is set to the currently pinned EppToEdr version as defined in common_config.json. 
                        Change this value if you want the build to consume a different EppToEdr version.""",
                    name: "EPPTOEDR_TO_CONSUME"
                ),
                string(
                    defaultValue: "",
                    description: """
                        MA version to consume in the eCM format major.minor.patch.build.package. e.g. 6.0.0.386.1 
                        The default value is set to the currently pinned MA version as defined in common_config.json. 
                        Change this value if you want the build to consume a different MA version.""",
                    name: "MA_TO_CONSUME"
                ),
                text(
                    defaultValue: "",
                    description: """
                        KickOff comment. This will show up on Radar. Make it as descriptive as possible.
                    """,
                    name: "KICKOFF_COMMENT"
                ),
                choice(
                    choices: ["Info", "Debug", "Warn", "Error", "Fatal"],
                    description: """ 
                        Build log level. Default is Info
                    """,
                    name: "BUILD_LOG_LEVEL"
                ),
                // Coverity Build
                booleanParam(
                    defaultValue: false,
                    description: "Create a Coverity Build",
                    name: "COVERITY_BUILD"
                ),
                // Bullseye Build
                booleanParam(
                    defaultValue: false,
                    description: "Create a Bullseye Build",
                    name: "BULLSEYE_BUILD"
                ),
                booleanParam(
                    defaultValue: false,
                    description: "Skip release signing. All binaries will be test signed.",
                    name: "SKIP_SIGNING"
                ),
                booleanParam(
                    defaultValue: false,
                    description: "Zip and upload SDKs used for this build to Artifactory",
                    name: "UPLOAD_SDKS"
                ),
                booleanParam(
                    defaultValue: true,
                    description: "If true, Pick WHQL'd EPDriver and Agent DLLs. Else, use same files generated in build process",
                    name: "WHQL_DLLs"
                ),				
                // Build Node
                // See https://confluence-lvs.prod.mcafee.com/display/ORBIT/Orbit+Build+Node+Label+Definitions
                choice(
                    choices: "w2k16_latest\nw2k12_latest",
                    description : "Orbit Build Node Label. Change this value to fix builds to run on a specific build node",
                    name: "buildNodeLabel"
                )
            ]
        ),
		buildDiscarder(logRotator(artifactDaysToKeepStr: '2', artifactNumToKeepStr: '1', daysToKeepStr: '5', numToKeepStr: '2'))
    ]
)

env.KickOffComment = params.KICKOFF_COMMENT
String jobType = params.ORBIT_JOB_TYPE
env.ORBIT_JOB_TYPE = jobType
if(jobType == "Package" && params.buildToPackage){
	env.buildToPackage = params.buildToPackage.split(",")[1]
}
println "Setting jobType as: ${jobType}"

/* *************************************************************************************************
     ORBIT Job Steps
     1. Set up job variables
     2. Prebuild stage [MANDATORY]
     3. Compile stage
     4. Prepackage stage
     5. Packaging stage
     6. Delivery stage [MANDATORY]
   *************************************************************************************************
*/

env.BUILDVERSION=params.buildVersion

buildnode(params.buildNodeLabel,[lfsRepo: 'ENS-git-lfs-local']) {

    // Make Orbit global variables available
    global()

    PATH = [
            absolute_sdk_dir    : "${env.WORKSPACE}\\sdks",
            absolute_zip_dir    : "${env.WORKSPACE}\\zips",
            absolute_source_dir : "${env.WORKSPACE}\\source",
            sdk_dir             : "sdks",
            zip_dir             : "zips",
            source_dir          : "source",
            ens_source_dir      : ""
        ]

    def ens_src       = [:]
    def rsa_sdk       = [:]
    def win8_sdk      = [:]
    def cppunit_sdk   = [:]

    SetLogLevel(params.BUILD_LOG_LEVEL)
    log.info("Experimental :: ")
    log.info("${env.JOB_NAME}")
    log.info("${env.JOB_NAME.substring(JOB_NAME.lastIndexOf('/') + 1, JOB_NAME.length())}")

    ens_src = CheckOutENSRepo()
   
    ens_common = load "${ens_src.path}\\buildscripts\\ens-common.groovy"
    ens_common.test1()
    ens_common.test2()

    ens_common.COMMON_PATHS.ens_source_dir = ens_src.path
    ens_common.COMMON_PATHS.buildscripts_dir = "${ens_src.path}\\buildscripts\\"
    
    PATH.ens_source_dir = ens_src.path
    ens_root = ens_src.path
	
	
	def common_config

	dir("${ens_common.COMMON_PATHS.buildscripts_dir}") {
		common_config = readJSON file: "common_config.json"
		log.info("common config json")
		log.info(common_config)
	}

	//Fail builds if SKIP SIGNING = TRUE. It defaults to false. Please comment below line if its needed. 
	assert "${params.SKIP_SIGNING}": "ERROR: Failing build as SKIP SIGNING = TRUE. Remove SKIP_SIGNING option and trigger again. Change in buildscript if SKIP SIGNING is needed."	

	AMCORE_VERSION               = common_config.core_components.amcore.version
	VSCORE_VERSION               = common_config.core_components.vscore.version
	JCMCORE_VERSION              = common_config.core_components.jcmcore.version
	EPPTOEDR_VERSION             = common_config.core_components.epptoedr.version
	MA_VERSION                   = common_config.core_components.ma.version
	MCTRAY_VERSION               = common_config.core_components.mctray.version
	TS_SDK_VERSION               = common_config.core_components.tssdk.version
    HOSTCOMMON_BLF_SDK_VERSION   = common_config.core_components.blframework.version

	if(ens_common.IsPackage()) {
		assert !utils.isNullOrEmptyString(params.buildToPackage): "ERROR: Provide buildToPackage in BuildVersion(10.7.0),BuildNumber(5100) format for packaging Ex: 10.7.0,5100"	
		println("Downloading HostAV from Orbit build")
		buildProfile.addOrbit([
				project : "ENSW",
				component : "HostAV",
				componentVersion: env.BUILDVERSION,
				useExactMilestone: false,
				buildNumber: env.buildToPackage,
				files : "**",
				targetLocation	: "${ens_common.COMMON_PATHS.ens_source_dir}"
		])
		ziputils.unzipFile([
			fileName: "${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults.zip",
			targetDir: "${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults"
		])
		utils.runRobocopy([
            src: "${ens_common.COMMON_PATHS.ens_source_dir}",
			file: "com.mcafee*",
            dest: "${env.WORKSPACE}"
        ])
		utils.runRobocopy([
            src: "${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults\\full_zip",
			file: "setupTP.exe",
            dest: "${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\Installer\\BootStrapper\\setupSP\\Release"
        ])		
	}
    
    /*
    * **********************************************************************************************
         PREBUILD STAGE
         1. Add this job's build artifacts to consume if Job Type == "Package"
         2. Add eCM dependencies
         3. Add SVN dependencies
         4. Unzip dependencies
       *********************************************************************************************
    */
    prebuild() {
			log.info("prebuild :: " + env.BUILD_RECORD_ID)

			log.debug("ENS source dir :: ${ens_common.COMMON_PATHS.ens_source_dir}")
			log.debug("ENS source sha :: ${ens_src.git_sha}")
			
			
			HOSTCOMMON_TO_CONSUME   = ens_common.FallbackToPinnedVersionIfInvalid(params.HOSTCOMMON_TO_CONSUME,HOSTCOMMON_BLF_SDK_VERSION)
			VSCORE_TO_CONSUME       = ens_common.FallbackToPinnedVersionIfInvalid(params.VSCORE_TO_CONSUME,VSCORE_VERSION)
			AMCORE_TO_CONSUME       = ens_common.FallbackToPinnedVersionIfInvalid(params.AMCORE_TO_CONSUME,AMCORE_VERSION)
			env.AMCORE_TO_CONSUME = AMCORE_TO_CONSUME
			JCMCORE_TO_CONSUME      = ens_common.FallbackToPinnedVersionIfInvalid(params.JCMCORE_TO_CONSUME,JCMCORE_VERSION)
			EPPTOEDR_TO_CONSUME     = ens_common.FallbackToPinnedVersionIfInvalid(params.EPPTOEDR_TO_CONSUME,EPPTOEDR_VERSION)
			MA_TO_CONSUME           = ens_common.FallbackToPinnedVersionIfInvalid(params.MA_TO_CONSUME,MA_VERSION)
			
			parallel(
				'Download eCM and Orbit dependencies': {
					ens_common.DownloadBLFrameworkSDK(common_config.core_components.blframework, HOSTCOMMON_TO_CONSUME)
			ens_common.DownloadHCObjectzip()
					ens_common.DownloadVSCoreSDK(common_config.core_components.vscore, VSCORE_TO_CONSUME)
					ens_common.DownloadAMCoreSDK(common_config.core_components.amcore, AMCORE_TO_CONSUME)
					ens_common.DownloadJCMCoreSDK(common_config.core_components.jcmcore, JCMCORE_TO_CONSUME)
					ens_common.DownloadEppToEdrSDK(common_config.core_components.epptoedr, EPPTOEDR_TO_CONSUME)
					ens_common.DownloadMASDKs(common_config.core_components.ma, MA_TO_CONSUME)
					ens_common.DownloadMECR()
					win8_sdk = ens_common.DownloadWin8SDK()
				},
				'Download GitHub dependencies': {
					cppunit_sdk   = ens_common.CheckOutCppUnitSDK()
				}
			)

			dir(ens_common.COMMON_PATHS.zip_dir) {
				bat 'dir'
			}

			ens_common.UnzipAllZipsInDir(ens_common.COMMON_PATHS.zip_dir, ens_common.COMMON_PATHS.absolute_sdk_dir)
			ens_common.UnzipAllZipsInDir(ens_common.COMMON_PATHS.buildscripts_dir, "${ens_common.COMMON_PATHS.buildscripts_dir}\\pwsh")
			if(params.UPLOAD_SDKS == true) {
				ens_common.ArchiveSDKs()
			}
		}

    /*
    * **********************************************************************************************
         COMPILE STAGE
         Run the following if the Job Type == "BuildAndPackage"
         1. Update version.ver
         2. Run Standard/Coverity/Bullseye builds in parallel
       *********************************************************************************************
    */
if(ens_common.IsBuildAndPackage()) {		
    compile() {
        log.info("mohit compile :: " + env.BUILD_RECORD_ID)
        log.debug(ens_common.GetUnzipFolderName(ens_common.GetBLFrameworkSDKFileName(HOSTCOMMON_TO_CONSUME)))
        log.debug(ens_common.GetUnzipFolderName(ens_common.GetVSCoreSDKFileName(VSCORE_TO_CONSUME)))
        log.debug(ens_common.GetUnzipFolderName(ens_common.GetAMCoreSDKFileName(AMCORE_TO_CONSUME)))
        log.debug(ens_common.GetUnzipFolderName(ens_common.GetJCMCoreSDKFileName()))
        log.debug(ens_common.GetUnzipFolderName(ens_common.GetEppToEdrSDKFileName(EPPTOEDR_TO_CONSUME)))
        log.debug(ens_common.GetUnzipFolderName(ens_common.GetMSA480SDKFileName()))
        log.debug(ens_common.GetUnzipFolderName(ens_common.GetMASDKWinFileName()))
        log.debug(ens_common.GetUnzipFolderName(ens_common.GetMASDK50WinFileName()))
        
        def envVariables = [
            "EP_OutDir=${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults",
            "EP_IntDir=${ens_common.COMMON_PATHS.ens_source_dir}\\BuildIntermediate",
            "EPHOSTSHAREDSOURCEDIR=${ens_common.COMMON_PATHS.ens_source_dir}\\hostsharedsource",
			"EPHOSTSHAREDSOURCE=${ens_common.COMMON_PATHS.ens_source_dir}\\hostsharedsource",
            "SYSCORE=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetVSCoreSDKFileName(VSCORE_TO_CONSUME))}\\sdk",
            "CPPUNIT=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${cppunit_sdk.path}",
            "MA_SDK=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetMASDKWinFileName())}",
            "REPBO_SDK=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetJCMCoreSDKFileName())}",
            "CMA=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetMSA480SDKFileName())}",
            "MA_MSGBUS_SDK=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetMASDK50WinFileName())}",
            "EPPTOEDR=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetEppToEdrSDKFileName(EPPTOEDR_TO_CONSUME))}\\sdk",
            "MSSDK_V8=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${win8_sdk.path}",
            "VSE9_HOSTIPS=${ens_common.COMMON_PATHS.ens_source_dir}\\hostips",
            "CASPER=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetAMCoreSDKFileName(AMCORE_TO_CONSUME))}\\sdk",
            "BLFRAMEWORK_SDK=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetBLFrameworkSDKFileName(HOSTCOMMON_TO_CONSUME))}\\sdk",
            "MSSDK_V7=${ens_common.COMMON_PATHS.tools_dir}\\MSSDK_WIN7",
            "MSWDK_V7=${ens_common.COMMON_PATHS.tools_dir}\\wdk_7600",
            "baseDir=${env.WORKSPACE}\\TPPackage",
            "buildFiles=${env.WORKSPACE}\\TPPackage\\BuildFiles",
			"orbit_build_number=${env.ORBIT_BUILD_NUMBER_ONLY}",
			"orbit_package_number=${env.ORBIT_PACKAGE_NUMBER}"
        ]

        log.info("envVariables :: ${envVariables}")

        PopulateVersionInfo()

        withEnv(envVariables) {
            dir("${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults") {
                compile_status = bat(returnStatus:true, script:"${ens_common.COMMON_PATHS.buildscripts_dir}\\pwsh\\PowerShell-7.2.0-win-x64\\pwsh.exe -File ..\\buildscripts\\hostav_pipeline.ps1 -Operation Start-BuildHostAV")
                
                if (compile_status == 0) {
                  log.info("Operation Start-BuildHostAV is a success")
                }
                else {
                  log.error("Operation Start-BuildHostAV failed")
                  ArchiveBuildResults()
                  buildProfile.stashForUpload([includes: "*.log", artifactType: "Build"])
                  buildProfile.uploadToArtifactory()
                  buildProfile.publishBuildInfo()
                  error("Operation Start-BuildHostAV failed")
                }
                ArchiveBuildResults()
                buildProfile.stashForUpload([includes: "BuildResults.zip", artifactType: "Build"])
            }
        }
    }
}

    /*
    * **********************************************************************************************
         PREPACKAGE STAGE
         Run the following if the Job Type == "BuildAndPackage"
         1. Run VerDir & Signing
         2. Zip necessary files into BUILD.zip
         3. Stash the build zip file for upload to Artifactory
       *********************************************************************************************
    */
    prepackage() {
			copy_status = bat(returnStatus:true, script:"${ens_common.COMMON_PATHS.buildscripts_dir}\\pwsh\\PowerShell-7.2.0-win-x64\\pwsh.exe -File ${ens_common.COMMON_PATHS.ens_source_dir}\\buildscripts\\hostav_pipeline.ps1 -Operation CopyWHQLFiles")  
			if (copy_status == 0) {
			  log.info("Operation CopyWHQLFiles is a success")
			}
			else {
			  log.error("Operation CopyWHQLFiles failed")
			} 		

			dir("${ens_common.COMMON_PATHS.ens_source_dir}\\buildscripts") {
                def signing_manifest = readJSON file: "hostav_config.json"
                log.info("Signing manifest :: ${signing_manifest}" )
                dir("${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults") {
                    if(params.SKIP_SIGNING == false) {
                        def files_list = signing_manifest.signing.release_sign.files
                        for ( String fileName : files_list ) {
                            log.info(fileName)
                            signing.digitalSignSHA256([
                                files: [fileName]
                            ])
						}
						files_list = signing_manifest.signing.dual_sign.files
                        for ( String fileName : files_list ) {
                            log.info(fileName)
                            signing.SignLssMcAfeeSHA2_CS([
                                files: [fileName]
                            ])
						}
						files_list = signing_manifest.signing.ppl_sign.files
                        for ( String fileName : files_list ) {
                            log.info(fileName)
                            signing.SignLssMcAfeeSHA2_CS([
                                files: [fileName]
                            ])
							signing.PPLSigning([
                                files: [fileName]								
                            ])
                        }
                    } else {
                        log.info("Signing is disabled. Using test certificates to sign binaries")
                        testcert = "${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetVSCoreSDKFileName(VSCORE_TO_CONSUME))}\\sdk\\test_signing\\mcafeetestsha256.pfx"
                        signing_status = bat(returnStatus:true, script:"${ens_common.COMMON_PATHS.buildscripts_dir}\\pwsh\\PowerShell-7.2.0-win-x64\\pwsh.exe -File ..\\buildscripts\\hostav_pipeline.ps1 -Operation Start-TestSigning -CertificatePath \"${testcert}\"")
                    }
                }
			}
		}

    /*
    * **********************************************************************************************
         PACKAGING STAGE
         1. Zip notional packageable files into PKG.zip
         2. Stash the package zip file for upload to Artifactory
       *********************************************************************************************
    */
    packaging() {

			def envVariables = [
                "EP_OutDir=${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults",
                "EP_IntDir=${ens_common.COMMON_PATHS.ens_source_dir}\\BuildIntermediate",
                "EPHOSTSHAREDSOURCEDIR=${ens_common.COMMON_PATHS.ens_source_dir}\\hostsharedsource",
                "SYSCORE=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetVSCoreSDKFileName(VSCORE_TO_CONSUME))}\\sdk",
                "CPPUNIT=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${cppunit_sdk.path}",
                "MA_SDK=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetMASDKWinFileName())}",
                "REPBO_SDK=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetJCMCoreSDKFileName())}",
                "CMA=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetMSA480SDKFileName())}",
                "MA_MSGBUS_SDK=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetMASDK50WinFileName())}",
				"MASDK500WIN=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetMASDK50WinFileName())}",
                "EPPTOEDR=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetEppToEdrSDKFileName(EPPTOEDR_TO_CONSUME))}\\sdk",
                "MSSDK_V8=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${win8_sdk.path}",
                "VSE9_HOSTIPS=${ens_common.COMMON_PATHS.ens_source_dir}\\hostips",
                "CASPER=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetAMCoreSDKFileName(AMCORE_TO_CONSUME))}\\sdk",
                "BLFRAMEWORK_SDK=${ens_common.COMMON_PATHS.absolute_sdk_dir}\\${ens_common.GetUnzipFolderName(ens_common.GetBLFrameworkSDKFileName(HOSTCOMMON_TO_CONSUME))}\\sdk",
                "MSSDK_V7=${ens_common.COMMON_PATHS.tools_dir}\\MSSDK_WIN7",
                "MSWDK_V7=${ens_common.COMMON_PATHS.tools_dir}\\wdk_7600",
                "baseDir=${env.WORKSPACE}\\TPPackage",
                "buildFiles=${env.WORKSPACE}\\TPPackage\\BuildFiles",
				"orbit_build_number=${env.ORBIT_BUILD_NUMBER_ONLY}",
				"orbit_package_number=${env.ORBIT_PACKAGE_NUMBER}",
				"WHQL_DLLs=${params.WHQL_DLLs}"
           ]

            log.info("envVariables :: ${envVariables}")

			if(ens_common.IsPackage()){
				log.info("calling populateversioninfo to update files with versions during re-package")
				PopulateVersionInfo()
			}

            withEnv(envVariables) {
                dir("${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults") {
				
					masign_status = bat(returnStatus:true, script:"${ens_common.COMMON_PATHS.buildscripts_dir}\\pwsh\\PowerShell-7.2.0-win-x64\\pwsh.exe -File ..\\buildscripts\\hostav_pipeline.ps1 -Operation Start-MASign-Cat")
					signing.MASigning([ files: ["Release32\\ma_msgbus_auth.xml","Release64\\ma_msgbus_auth.xml" ],
				                    certConfig: "CURRENT"
					])
					
					signing.digitalSignSHA256([
                                    files: ["Release32\\all_x86.cat","Release64\\all_x64.cat"]
                                ])
					
					signing.digitalSignSHA256([
                        files: ["${ens_common.COMMON_PATHS.ens_source_dir}\\hostav\\Installer\\BootStrapper\\setupSP\\Release\\setupTP.exe"]
                    ])
					
                    pack_status = bat(returnStatus:true, script:"${ens_common.COMMON_PATHS.buildscripts_dir}\\pwsh\\PowerShell-7.2.0-win-x64\\pwsh.exe -File ..\\buildscripts\\hostav_pipeline.ps1 -Operation Start-PackageHostAV")
                    
                    if (pack_status == 0) {
                      log.info("Operation Start-PackageHostAV is a success")
                    }
                    else {
                      log.error("Operation Start-PackageHostAV failed")
                    }   
                }
            }
			
			log.info("Test EPOSIGNING Started: Create PkgCatalog.z and encrypt .mcs files")
			dir("${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults\\full_zip") 
			{
				def lines = readFile(file:"ENSPD.dat")
				String encoded = lines.bytes.encodeBase64().toString()
				writeFile(file:"ENSPD.dat", text: encoded, encoding: "UTF-8")
				
				signing.epoSign46([
						signType     : "autopackage",
						fileToEncrypt: ".mcs",
						xmlName      : "PkgCatalog.xml",
						licenseType  :  'LICENSED'
				])
			log.info("Debugging: EPOSIGNING with autopackage and Licensed complete")
			}

            ziputils.createZip([
				fileName: "${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults\\full_zip\\TP.zip",
				input:  "${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults\\full_zip\\."
			])
			dir("${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults"){
				buildProfile.stashForUpload([includes: "Object.zip", artifactType: "Build"])
			}
			dir("${ens_common.COMMON_PATHS.ens_source_dir}\\BuildResults\\full_zip"){
				buildProfile.stashForUpload([includes: "TP.zip", artifactType: "Build"])
				buildProfile.stashForUpload([includes: "TP_Migration_Plugin.zip", artifactType: "Build"])
			}				
		}

    /* *********************************************************************************************
         DELIVERY STAGE
         1. Upload job artifacts
         2. Update Radar with job data
         (Orbit also runs AV scans in this stage)
       *********************************************************************************************
    */
    delivery() {
        // // Upload stashed artifacts to Artifactory
        buildProfile.uploadToArtifactory()
        // // Publish job info in Artifactory & update Radar
        buildProfile.publishBuildInfo()
    }
}
