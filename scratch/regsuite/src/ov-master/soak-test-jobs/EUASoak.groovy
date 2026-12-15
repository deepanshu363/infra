#!Groovy
/**
 * EPR Build for Windows
 * ----------------------------------------------
 * Author: Sheamus Roche
 * Date: 20/09/2017
 * Job:
 * - Checks out source code
 * - Runs Visual Studio 2015 to compile
 * - Runs Verdir and Coverity analysis
 * - Performs dual signing on required binary files
 * - Performs encryption, signing and packaging taks
 * - Performs AV scan of build files pre-delivery
 * - Uploads artifacts into Artifactory
 * - Publishes results in Radar
 */


buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "2.1.0"
env.DEBUGLEVEL = '4'

env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/EUASoak"
env.ORBIT_TEST_JOB = true

env.skipECM = true // this is to prevent MockECM from running

// Bugzilla data can be displayed in Radar at a Product level on request with the Radar team.
// User can then choose to display component level BZ data by including ProductName, ProductVersion and Component, as listed in Bugzilla, below.
env.BugTrackingProductName = "EUA"
env.BugTrackingProductVersion = "2.0.0"
env.BugTrackingComponents = "EPR Tool"

// Properties and parameters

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
                    string(defaultValue: 'w2k8_latest', description: 'Project Build Node Label', name: 'projNodeLabel'),

                    // BRANCH_OVERRIDE
				string(
					defaultValue: '6b9eb6a18e26e416f6259f53631ef7b7eb1dd0e0',
					description: "Source branch to use instead of default shown",
					name: 'BRANCH_OVERRIDE'
				),

				// Coverity Build
				booleanParam(
					defaultValue: false,
					description: "Create a Coverity Build",
					name: "COVERITY_BUILD"
				)
			]
		),
    //pipelineTriggers([cron('@hourly')])
	]
)

buildnode(params.projNodeLabel) {
    global()
    def buildRoot = env.WORKSPACE
    def thisProject = "EPR"
    String Win32Release = "build\\Release\\Win32\\"
    String Win32Debug = "build\\Debug\\Win32\\"

    prebuild() {
    // Checkout source code and download dependencies
        // Checkout source code - hardcoded the sha in the "branch" variable for release "EUA_EPR_TOOL_v19.8.0_b47" to ensure stability checking out code.
        println "Checkout source code"
        buildProfile.addGIT([
                project: "/newco/epr",
                branch : params.BRANCH_OVERRIDE,
                server : "ssh://git@github-lvs.corpzone.internalzone.com",
        ])

        println "Download eCM dependencies"
        buildProfile.addECM([
                buildOverride: env.EPINSTTOOLS_OVERRIDE,
                project      : 'EpInstallerTools',
                version      : '1.0.0',
                buildState   : "Released to QA (RTQA)",
                packageNumber: "latest",
                files        : [
                        ("*.zip"): "dependencies\\EpInstallerTools\\"
                ]
        ])

        // Unzip eCM dependency to
        utils.unzipFile(
                [
                        files: [
                                [
                                        fileName : "dependencies\\EpInstallerTools\\EpInstallerTools*.zip",
                                        targetDir: buildRoot + "\\dependencies\\EpInstallerTools"
                                ],
                        ]
                ]
        )

		bat 'copy dependencies\\EpInstallerTools\\Win32\\MfeSysPrep.exe src\\EUAPackageCreator\\MfeSysPrep_x86.exe /y'
        bat 'copy dependencies\\EpInstallerTools\\x64\\MfeSysPrepX64.exe src\\EUAPackageCreator\\MfeSysPrep_x64.exe /y'

		println "Download eCM dependencies"
        buildProfile.addECM([
                project      : 'HostCommon',
                version      : '10.7.0',
                buildNumber  : '125',
                files        : [
                        ("Release32\\MfeDriverUpgradeHelper.exe"): "dependencies\\HostCommon\\x86\\",
						("Release64\\MfeDriverUpgradeHelper.exe"): "dependencies\\HostCommon\\x64\\",
                ]
        ])

		// Signing - Dual sign binaries
            println "Dual sign binaries"

            def filesToSign = ["dependencies\\HostCommon\\x86\\MfeDriverUpgradeHelper.exe",
							   "dependencies\\HostCommon\\x64\\MfeDriverUpgradeHelper.exe"
            ]

    bat 'copy dependencies\\HostCommon\\x86\\MfeDriverUpgradeHelper.exe src\\EUAPackageCreator\\MfeDriverUpgradeHelper_x86.exe /y'
    bat 'copy dependencies\\HostCommon\\x64\\MfeDriverUpgradeHelper.exe src\\EUAPackageCreator\\MfeDriverUpgradeHelper_x64.exe /y'

    println "Running Globalyzer"
    // Run Globalyzer - if it fails to run, build will continue.
    // L10n engineer includes Globalyzer as follows:
    // - Commit Globalyzer project file, project.gproj in \L10N\Globalyzer
    // - Set project name globalyzer.globalyzerPn.
    // - Set scan names globalyzer.globalyzerSn in comma-separated format e.g. globalyzer.globalyzerSn = "CPP,HTML,JavaScript"

    try {
        dir(buildRoot) {
            globalyzer.globalyzerPn = "EPR"
            globalyzer.globalyzerSn = "CPP"
            globalyzer.globalyzerVerOverride = "5.2"
            globalyzer.runGlobalyzer()

     // Stash Globalyzer Report Files (detailed .xls reports).
        buildProfile.stashForUpload([includes: "L10N\\Globalyzer\\*.xls"])
        println "Globalyzer Detailed Reports upload to Artifactory"
        }
    }
    catch (err) {
        println "Globalyzer failed to run - " +  err
    }

    // Generate required versioning files for versioning compiled binaries.
    dir (buildRoot + "\\src") {
        def inputFilePath = "version.int"
        def tokenReplacement = [_MAJORVER_       : '2',
                                _MINORVER_       : '1',
                                _SUBMINORVER_    : '0',
                                _BUILDNUM_       : env.ORBIT_BUILD_NUMBER
        ]
        visualstudio.updateVersionInfo(inputFilePath, tokenReplacement)

        archive 'version.ver'
        buildProfile.stashForUpload([includes:"version.ver"])
    }
}

compile() {
// Compile source code and generate required artifacts
// Include Coverity and Bullseye in parallel to the standard build as shown
        println "Compiling Release builds."
        visualstudio([
                version     	: "14",
                solutionFile	: "src\\EPR.sln",
                targets     	: "RELEASE|x86",
                enableCoverity 	: params.COVERITY_BUILD,
                logName     	: "epr-x86-release-compile.log"
        ])

        println "Finished compiling EPR Release build."


        println "Compiling Debug builds."
        visualstudio([
                version     : "14",
                solutionFile: "src\\EPR.sln",
                targets     : "DEBUG|x86",
                logName     : "epr-x86-debug-compile.log"
        ])
          println "Finished compiling EPR Debug build."

        //Create and sign MSI before Package Creator is compiled.
        println 'Deliver EUA.MSI'

        // First set _PRODUCT_VERSION_ in eua.wxs.
        def EuaWxsReplacement = ["_PRODUCT_VERSION_" : env.BUILDVERSION
        ]

        dir(buildRoot + "\\pkg") {
            utils.searchAndReplace(
                    fileToReplace: "eua.wxs",
                    input   : EuaWxsReplacement
            )
        }

        // Signing - Dual Plugin DLL
        println "Dual sign Plugin DLL"
        def filesToSign1 = [buildRoot + "\\" + Win32Release + "MFEOneBuildPlugin.dll"
        ]

        // Create EUA.MSI
        bat global.path.WIN_WIX_3_10_DIR + '\\bin\\candle.exe pkg\\eua.wxs -o ' + Win32Release + 'eua.wixobj'
        bat global.path.WIN_WIX_3_10_DIR + '\\bin\\light.exe ' + Win32Release + 'eua.wixobj -o ' + Win32Release + 'eua.msi'
        println 'EUA.MSI created'

        println "Start compiling EPRPD Release build."
        visualstudio([
                version     	: "14",
                solutionFile	: "src\\EPRPD.sln",
                targets     	: "RELEASE|x86",
                enableCoverity 	: params.COVERITY_BUILD,
                logName     	: "eprpd-x86-release-compile.log"
        ])
        println "Finished compiling EPRPD Release build."

        println "Start compiling EPRPD Debug build."
        visualstudio([
                version     : "14",
                solutionFile: "src\\EPRPD.sln",
                targets     : "DEBUG|x86",
                logName     : "eprpd-x86-debug-compile.log"
        ])
        println "Finished compiling EPRD Debug build."

        println "Start compiling Log Reader build."
        visualstudio([
                version     : "14",
                solutionFile: "Log Reader\\Log Reader\\Log Reader.sln",
                targets     : "RELEASE",
                logName     : "logreader-release-compile.log"
        ])
        println "Finished compiling Log Reader Release build."


        println "INFO: Finished with visualStudio."


}
prepackage() {
    node.init() //Adding this to perform checkout of cm_utils to run verdir
    // Tasks prior to packaging and delivery e.g. signing files, encryption, installer (e.g. .msi) creation.

    println 'Dual sign binaries from EPRPD build (EUAPackageCreator.exe)'

    def filesToSign_PackageCreator = [buildRoot + "\\" + Win32Release + "package_designer\\EUAPackageCreator.exe"
    ]


    println 'EUAPackageCreator.exe signed'

    // Deliver PkgCatalog.xml
    println 'Deliver PkgCatalog.xml'

    // Insert the License Type in PkgCatalog.xml
    bat global.path.WIN_EPO46_EPOSIGNSE_EXE + ' /UpdatePkgCatalog pkg\\PkgCatalog.xml /DistributionType:LICENSED'
    println 'PkgCatalog.xml delivered'

    // Set _PRODUCT_VERSION_ and _BUILDNUM_ in PkgCatalog.xml
    def PkgCatalogXmlReplacement = ["_PRODUCT_VERSION_" : env.BUILDVERSION,
                                    "_BUILDNUM_" : env.ORBIT_BUILD_NUMBER
    ]

    dir(buildRoot + "\\pkg") {
        utils.searchAndReplace(
                fileToReplace: "PkgCatalog.xml",
                input   : PkgCatalogXmlReplacement)
    }

    // Copy xml files to build output
    bat 'copy src\\EPR\\epr.xml ' + Win32Release
    bat 'copy src\\EPR\\epr.xml ' + Win32Debug
    bat 'copy src\\OneBuild\\onebuild.xml ' + Win32Release
    bat 'copy src\\OneBuild\\onebuild.xml ' + Win32Debug

    // Copy config.ini to build output
    bat 'copy pkg\\config.ini ' + Win32Release
    bat 'copy pkg\\config.ini ' + Win32Debug

    // Create ePOPackage
    println "Create ePOPackage"
    bat 'md ' + Win32Release + 'epopackage'

    // Copy files for epopackage
    bat 'copy src\\EUAPackageCreator\\MfeSysPrep_x86.exe ' + Win32Release + 'epopackage'
    bat 'copy src\\EUAPackageCreator\\MfeSysPrep_x64.exe ' + Win32Release + 'epopackage'
    bat 'copy src\\EUAPackageCreator\\MfeDriverUpgradeHelper_x86.exe ' + Win32Release + 'epopackage'
    bat 'copy src\\EUAPackageCreator\\MfeDriverUpgradeHelper_x64.exe ' + Win32Release + 'epopackage'
    bat 'copy '+ Win32Release + 'mfesetup.exe ' + Win32Release + 'epopackage'
    bat 'copy '+ Win32Release + 'mfeonebuild.exe '+ Win32Release + 'epopackage'
    bat 'copy '+ Win32Release + 'MFEOneBuildPlugin.dll '+ Win32Release + 'epopackage'
    bat 'copy '+ Win32Release + 'eua.msi '+ Win32Release + 'epopackage'
    bat 'copy pkg\\EPRRun.mcs ' + Win32Release + 'epopackage'
    bat 'copy pkg\\EPRDet.mcs ' + Win32Release + 'epopackage'
    bat 'copy pkg\\PkgCatalog.xml ' + Win32Release + 'epopackage'
    bat 'copy pkg\\config.ini ' + Win32Release + 'epopackage'

    // Deliver PkgCatalog.z
    // Create PkgCatalog.z and encrypt .mcs files.
    println "Create PkgCatalog.z and encrypt .mcs files."

    bat global.path.WIN_EPO46_EPOSIGNSE_EXE + ' /autopackage ' + Win32Release + 'epopackage\\PkgCatalog.xml .mcs'

    println "PkgCatalog.z created, MCS files encrypted"

    // Sign PkgCatalog.z
    println "Sign PkgCatalog.z."

    bat global.path.WIN_EPO46_EPOSIGNSE_EXE + ' /sign ' + Win32Release + 'epopackage\\PkgCatalog.z /RSA2048:' + global.path.WIN_EPO46_EPOSIGNSE_DIR + '\\sm2048McAfee.zip /DSA1024:' + global.path.WIN_EPO46_EPOSIGNSE_DIR + '\\smMcAfee.zip'

    println "PkgCatalog.z signed"

    // Remove unneeded files from epopackage folder
    bat 'del ' + Win32Release + 'epopackage\\PkgCatalog.xml'

    //Execute Verdir
    println "Execute verdir."
    try {
            verdir.runVerdir(
                [
                    targetFile: thisProject + "_" + env.BUILDVERSION + "_exclusions.txt"
                ]
            )
    }
    catch (err) {
        println "Issue Running Verdir - " +  err
    }

    // Do the Localization step "MoveResources batch file"
    dir(buildRoot + "\\src\\Localisation\\Binaries") {
        bat 'Buildme.bat'
    }

    println "epopackage finalized for packaging stage"
}

packaging() {
// Package artifacts for consumption or release
    //Create epopackage.zip
    dir(buildRoot + "\\" + Win32Release + "epopackage"){
        utils.createZip([
            fileName: "epopackage.zip",
            input   : "."
        ])

        buildProfile.stashForUpload([includes: "epopackage.zip"])
    }

    //Create Release_Win32.zip
    dir(buildRoot + "\\" + Win32Release){
        utils.createZip([
                fileName: "EUA_Release_Win32_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                input   : "."
        ])
        buildProfile.stashForUpload([includes: "EUA_Release_Win32_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip"])
    }

    //Create Debug_Win32.zip
    dir(buildRoot + "\\" + Win32Debug){
        utils.createZip([
                fileName: "EUA_Debug_Win32_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                input   : "."
        ])
        buildProfile.stashForUpload([includes: "EUA_Debug_Win32_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip"])
    }

}

delivery() {
    // Archive and upload artifacts into Artifactory
    // This method body has been deleted to prevent unecessary Artifactory/Radar uploads.
}

}
