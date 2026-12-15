#!Groovy

buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "19.5.0"
env.DEBUGLEVEL = '4'
env.EMAIL_ONLY_ON_FAILURE = true
env.skipECM = true
env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/AMCore_Thirdparty"
env.ORBIT_TEST_JOB = true
env.OrbitUseProdDependencies = true

// Bugzilla information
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
                                artifactDaysToKeepStr: '50',
                                artifactNumToKeepStr: '',
                                daysToKeepStr: '5',
                                numToKeepStr: '50'
                        )
                ),
                [
                        $class: 'RebuildSettings',
                        autoRebuild: false,
                        rebuildDisabled: false],
                parameters(
                        [
								choice(
										choices: "19.5.0\n19.4.0\n19.3.0\n",
										description: 'Version',
										name: 'BUILD_VERSION'
								),
                                string(defaultValue: '2b8ee0ad3c73cc13dc014a0815b56453e32caf96',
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
                                string(defaultValue: 'w10_stable',
                                        description: 'Project Build Node Label',
                                        name: 'projNodeLabel'
                                ),
                        ])
        ])

buildnode(params.projNodeLabel) {
	// Setup local variables
	def splitVersion = params.BUILD_VERSION.split(/\./)
	env.MAJOR = splitVersion[0].trim()
	env.MINOR = splitVersion[1].trim()
	env.PATCH = splitVersion[2].trim()
	env.BUILDVERSION = params.BUILD_VERSION

	global()
    def buildRoot = env.WORKSPACE
    String projName = 'AMCORE-THIRD_PARTY'
    String target = "release"
    boolean enableCoverity = params.ENABLE_COVERITY
    boolean enableBullseye = params.ENABLE_BULLSEYE
    
   
    String sourceCodeDir = buildRoot + '\\'
    String manifestEnv = sourceCodeDir + " " + projName + " " + target
    String fileName = projName + "_" + target
    String logName = fileName + '.log'
    String destDir = sourceCodeDir + "\\" + target
    String signingManifestEnv = sourceCodeDir + " " + target
    // ************************************************************

    String MSVS2017 = "C:\\Program Files (x86)\\Microsoft Visual Studio\\2017"
    String MSVSTUDIO = MSVS2017

    String MSSDK_V7 = "C:\\Program Files (x86)\\Microsoft SDKs\\Windows\\v7.1A"
    String MSSDK_WIN8 = "C:\\Program Files (x86)\\Windows Kits\\8.1"
    String MSSDK = MSSDK_V7

    env.CASPER_CORE_BASE = sourceCodeDir
    env.CASPERCORE_COMMON = sourceCodeDir + "\\common"
    env.CASPERCORE_EVENTMANAGER = sourceCodeDir + "\\event_manager"
    env.CASPERCORE_DYNAMIC_SCAN = sourceCodeDir + "\\dynamic_scan"
    env.CASPERCORE_CSDSCOMMON = sourceCodeDir + "\\csds_common"
    env.CASPERCORE_EXTERNALSCANNERS = sourceCodeDir + "\\external_scanners"
    env.CASPERCORE_CONTENT = sourceCodeDir + "\\content"
    env.CASPERCORE_NUCLEUSCORE = sourceCodeDir + "\\nucleus_core"
    env.CASPERCORE_AVSOLUTION = sourceCodeDir + "\\av_solution"
    env.CASPERCORE_COMMONSCAN = sourceCodeDir + "\\common_scan"
    env.COVSRCDIR = sourceCodeDir
    env.MSSDK = MSSDK
    env.MSSDK_V7 = MSSDK_V7
    env.MSSDK_WIN8 = MSSDK_WIN8
    env.MSVSTUDIO = MSVSTUDIO

    String envPATH = "E:\\tools\\BullseyeCoverage\\bin;" +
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
            "C:\\Users\\orbit\\AppData\\Local\\Programs\\Python\\Python36\\Scripts\\;" +
            "C:\\Users\\orbit\\AppData\\Local\\Programs\\Python\\Python36\\;" +
            "C:\\Users\\orbit\\AppData\\Roaming\\npm"

    // Setup environment variable strings for packaging directory structures

    // Perl Scripts to run
    String buildCopyManifest = "build_copy_manifest.pl"
    String errorString = " Recoverable errors"

    // ************************************************************

    prebuild() {

        log.info("Checkout source code and dependencies")
        // Pull down source code for compilation
		buildProfile.addGIT([
				project    : 'shared/amcore_third_party',
				branch     : params.BRANCH_OVERRIDE
		])
    }

    compile() {
        // Compile source code and generate required artifacts
        log.info("Testing from inside of " + "compile().")

        // Run Bullseye and Coverity analysis in parallel to the standard build
        timeout(time: 2, unit: 'HOURS') {
            dir(sourceCodeDir) {

                // manifestEnv is a string of environment varibales which are passed
                // to the manifest perl script as paramaters

                try {
                    withEnv(["PATH=${envPATH}"]) {
                        String buildCommand = 'build.bat thirdparty release'
                        buildKPIs([
                                buildDir      : sourceCodeDir,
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


    }
    delivery() {
        // Archive and upload artifacts into Artifactory

        log.info("Testing from inside of delivery().")

    }

}




