#!Groovy
import groovy.json.JsonSlurperClassic
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import groovy.json.JsonOutput
import java.io.File

buildProfile = new org.mcafee.orbitbuild()

// Global Jenkins variables

// Log level
env.DEBUGLEVEL = "4"

env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/JCMCoreSoak"
env.ORBIT_TEST_JOB = true

env.OrbitUseProdDependencies = true

// Ensure packages are copied to packagemaster as well as artifactory.
env.skipECM = true // this is to prevent MockECM from running
/////////////////////////////////////////////////////////////////////////////
/////////////////////////////////////////////////////////////////////////////
////                                                                     ////
//// This section is the equivalent to the Build Script Environment File ////
//// for eCM builds.                                                     ////
////                                                                     ////
//// Update the dependent component version/build/package numbers as     ////
//// required and commit to change the version of a dependent component  ////
//// in the Orbit builds.                                                ////
////                                                                     ////
/////////////////////////////////////////////////////////////////////////////
/////////////////////////////////////////////////////////////////////////////

// * Currently only the build number can be overridden in build params

// JCMCore version
env.BUILDVERSION = "19.9.0"

// JCMContent
env.JCMCONTENTVER = "1.0.0"
env.JCMCONTENTBLD = "723"
env.JCMCONTENTPKG = "1"

// VSCore Version Details
env.VSCOREVER = "19.9.0"
env.VSCOREBLD = "131"
env.VSCOREPKG = "1"

// HostCommon Version Details
env.HOSTCOMMONVER = "10.7.0"
env.HOSTCOMMONBLD = "1204"
env.HOSTCOMMONPKG = "1"

// AMCore Version Details - changed these variables to point to a build that is shown as RTM in Radar
env.AMCOREVER = "19.9.0"
env.AMCOREBLD = "108"
env.AMCOREPKG = "1"
env.AMCOREZIP = "Internal CasperCore SDK.${env.AMCOREVER}.zip"

// AMCore Third Party Version Details
env.AMCORE_THIRDPARTYVER = env.AMCOREVER

// DXL Version Details
env.DXLVER = "4.1.2"
env.DXLBLD = "123"
env.DXLPKG = "1"

// HostCommon Bullseye Version Details
env.HOSTCOMMONBULLSEYEVER = "10.5.1"
env.HOSTCOMMONBULLSEYEBLD = "1100"
env.HOSTCOMMONBULLSEYEPKG = "1"

/////////////////////////////////////////////////////////////////////////////
/////////////////////////////////////////////////////////////////////////////
////                                                                     ////
//// End of component version section. Don't edit beneath this!          ////
////                                                                     ////
/////////////////////////////////////////////////////////////////////////////
/////////////////////////////////////////////////////////////////////////////


// Bugzilla information
// * Dev team to confirm BZ product/version details
env.BugTrackingProductName    = ""
env.BugTrackingProductVersion = ""
env.BugTrackingComponents     = ""

// Build parameter descriptions
def ecmOverrideString = "Override for an eCM dependency in the eCM format, VERSION.BUILD.PACKAGE (major version, minor version, patch version, build number, package number) e.g.,15.7.0.450.4"
def branchOverride    = "Source branch to use instead of trunk e.g. branches/patch1 for "

// Job properties
properties(
    [
        buildDiscarder(
            logRotator(
                artifactDaysToKeepStr: "2",
                artifactNumToKeepStr : "",
                daysToKeepStr        : "3",
                numToKeepStr         : "10"
            )
        ),
        [
            $class         : "RebuildSettings",
            autoRebuild    : false,
            rebuildDisabled: false
        ],
        parameters(
            [
                // Job Type
                choice(
                    choices    : "BuildAndPackage\nPackage\n",
                    description: "Job Type",
                    name       : "ORBIT_JOB_TYPE"
                ),
                // Build to re-package (if Job Type == 'Package')
                string(
                    defaultValue: "",
                    description : "Build # to re-package",
                    name        : "buildToPackage"
                ),
                // Release Build
                booleanParam(
                    defaultValue: true,
                    description : "Create a Release Build",
                    name        : "RELEASE_BUILD"
                ),
                // Debug Build
                booleanParam(
                    defaultValue: false,
                    description : "Create a Debug Build",
                    name        : "DEBUG_BUILD"
                ),
                // Coverity Build
                booleanParam(
                    defaultValue: false,
                    description : "Create a Coverity Build",
                    name        : "COVERITY_BUILD"
                ),
                // Bullseye Build
                booleanParam(
                    defaultValue: false,
                    description : "Create a Bullseye Build",
                    name        : "BULLSEYE_BUILD"
                ),
                // VSCore Override
                string(
                    defaultValue: "",
                    description : "VSCore " + ecmOverrideString,
                    name        : "VSCORE_OVERRIDE"
                ),
                // AMCore Override
                string(
                    defaultValue: "",
                    description : "AMCore " + ecmOverrideString,
                    name        : "AMCORE_OVERRIDE"
                ),
                // HostCommon Override
                string(
                    defaultValue: "",
                    description : "HostCommon " + ecmOverrideString,
                    name        : "HOSTCOMMON_OVERRIDE"
                ),
                // JCMContent Override
                string(
                    defaultValue: "",
                    description : "JCMContent " + ecmOverrideString,
                    name        : "JCMCONTENT_OVERRIDE"
                ),
                // HostSharedSource Override
                string(
                    defaultValue: "master",
                    description : branchOverride + "HostSharedSource ",
                    name        : "HOSTSHAREDSOURE_BRANCH_OVERRIDE"
                ),
                // JCMCore Override
                string(
                    defaultValue: "42ff94a6da331c38a463d3fc87b1f7a887a77141",
                    description : branchOverride+ "JCMCORE ",
                    name        : "JCMCORE_BRANCH_OVERRIDE"
                ),
                //JSON Payload
                string(
                    defaultValue: "",
                    description : "The JSON payload sent via a POST request by the GitHub web Hook",
                    name        : "payload"
                ),
                // Build Notes
                string(
                    defaultValue: "",
                    description : "Build notes",
                    name        : "BUILD_NOTES"
                ),
                // Build Node
                string(
                    defaultValue: "w2k8_latest",
                    description : "Orbit Build Node Label. Change this value to fix builds to run on a specific build node",
                    name        : "buildNodeLabel"
                ),
            ]
        )
    ]
)

/* *************************************************************************************************
     ORBIT BUILD
     1. Set up build variables
     2. Prebuild stage
     3. Compile stage
     4. Prepackage stage
     5. Packaging stage
     6. Delivery stage
   *************************************************************************************************
*/
buildnode(params.buildNodeLabel) {
    // Make Orbit global variables available
    global()

    // Access the JSON payload if it's not empty or null
    if (params.payload.trim()) {
        def jsonSlurperClassic = new JsonSlurperClassic()
        def payload = jsonSlurperClassic.parseText(params.payload)
        //def prettyPayload = JsonOutput.prettyPrint(payload)
        //println "Web hook payload: " + prettyPayload
    }

    // Release config types
    def releaseTypes = []

    // Release config types
    if (params.RELEASE_BUILD == true) {
        releaseTypes.push("Release")
    }
    if (params.DEBUG_BUILD == true) {
        // Allow either release or debug release type, not both together
        if (params.RELEASE_BUILD == true) {
            error("\\nRelease type must be either release or debug, not both.\\n")
        }
        releaseTypes.push("Debug")
    }
    // At least one Release Type should be selected
    if (releaseTypes.size() == 0) {
        error("\\nBuild aborted. No Release Types selected.\\n")
    }

    // Build architectures supported
    def architectures = ["Win32", "x64"]

    // Array of build functions (i.e. builds to be excuted in parallel)
    def builds = [:]

    // Split version numbers
    def version = env.BUILDVERSION.split("\\.")
    def compilationCountr = 0

    // Job variables
    def job = [:]
    job.ROOT                 = env.WORKSPACE + "\\JCMCore"
    job.DOXYGENFOLDER        = env.WORKSPACE + "\\JCMCore\\Doxygen\\"
    job.PROJECT_MAJORVERSION = version[0]
    job.PROJECT_MINORVERSION = version[1]
    job.PROJECT_PATCHVERSION = version[2]
    job.PACKAGE_OUTPUT       = env.WORKSPACE + "\\Output\\Package"

    // Environment variables required for building
    env.SYSCORE                     = job.ROOT + "\\VSCore\\SDK"
    env.AMCORE                      = job.ROOT + "\\AMCore\\SDK\\internalpublic"
    env.BLFRAMEWORKSDK              = job.ROOT + "\\HostCommon\\sdk"
    env.EPHOSTSHAREDSOURCE          = env.WORKSPACE + "\\ENS\\HostSharedSource"
    env.DXLSDK                      = job.ROOT + "\\DXL"
    env.MSWDK                       = "E:\\Tools\\winkit_8.0\\8.0"
    env._AMCORE_THIRDPARTYLOCATION_ = env.WORKSPACE + "\\AMCore_ThirdParty"

    // VerDir Exclusions File
    // * Dev team to confirm correct exclusion file
    job.VERDIREXCLUSIONSFILE = "JCMCore_2.1.1_exclusions.txt"

    // Doxygen tool
    String DOXYGENEXE = "E:\\tools\\Doxygen-1.8.7\\bin\\doxygen.exe"
    // Python
    String PYTHONEXE = "E:\\tools\\Python_279_win\\python.exe"

    /*
    * **********************************************************************************************
         PREBUILD STAGE
         1. Add Orbit build dependencies if Job Type == "Package"
         2. Add eCM dependencies
         3. Add SVN dependencies
         4. Unzip dependencies
       *********************************************************************************************
    */
    prebuild() {
        // Download build to package
        // Use env.buildToPackage if this variable has a value,
        // otherwise use env.ORBIT_BUILD_NUMBER_ONLY (the current build)
        if(env.ORBIT_JOB_TYPE == "Package")
        {
            buildProfile.addOrbitBuild(
                    [
                            solution         : "Client Technology",
                            solutionVersion  : "0.0",
                            project          : "JCMCore",
                            projectVersion   : "0.0",
                            component        : "JCMCore",
                            componentVersion : env.BUILDVERSION,
                            buildNumber      : env.buildToPackage ?: env.ORBIT_BUILD_NUMBER_ONLY,
                            targetLocation   : "dependencies\\ORBIT\\"
                    ]
            )
            // Unzip the build zip file to the job root folder
            ziputils.unzipFile([
                    fileName : "dependencies\\ORBIT\\JCMCore*.zip" ,
                    targetDir: job.ROOT
            ])

        }else{
            // Copy eCM dependencies
            // VSCore
            buildProfile.addECM(
                    [
                            buildOverride: params.VSCORE_OVERRIDE,
                            project      : "VSCORE",
                            version      : env.VSCOREVER ,
                            buildNumber  : env.VSCOREBLD,
                            packageNumber: env.VSCOREPKG,
                            files        : [
                                    "VSCore*.zip": "ZIPs\\"
                            ]
                    ]
            )
            // HostCommon
            buildProfile.addECM(
                    [
                            buildOverride: params.HOSTCOMMON_OVERRIDE,
                            project      : "HostCommon",
                            version      : env.HOSTCOMMONVER,
                            language     : 'Multi-Language',
                            buildNumber  : env.HOSTCOMMONBLD,
                            packageNumber: env.HOSTCOMMONPKG,
                            files        : [
                                    "BLFrameworkSDK*.zip": "ZIPs\\"
                            ]
                    ]
            )
            // AMCore
            buildProfile.addOrbit(
                    [
                            buildOverride    : params.AMCORE_OVERRIDE,
                            project          : "AMCore",
                            component        : "AMCore",
                            componentVersion : env.AMCOREVER,
                            buildNumber      : env.AMCOREBLD,
                            packageNumber    : env.AMCOREPKG,
                            jobType          : "Package",
                            useExactMilestone: false,
                            targetLocation   : env.WORKSPACE + "\\ZIPs",
                            files            : env.AMCOREZIP
                    ]
            )
            // AMCore ThirdParty
            def amcoreThirdParty = buildProfile.addECM([
                    project      : 'AMCore_ThirdParty',
                    version      : env.AMCORE_THIRDPARTYVER,
                    language     : 'English',
                    files        : [
                            "Release\\*.*" : "AMCore_ThirdParty\\"
                    ],
                    recursive    : true
            ])
            // DXL
            buildProfile.addECM(
                    [
                            project      : "DXL",
                            version      : env.DXLVER,
                            buildNumber  : env.DXLBLD,
                            packageNumber: env.DXLPKG,
                            files        : [
                                    "public\\client_sdk_cpp-windows-*.zip": "ZIPs\\"
                            ]
                    ]
            )
            // JCMContent <-- CHANGE THIS TO ADD ORBIT BUILD!!
            buildProfile.addECM(
                    [
                            buildOverride: params.JCMCONTENT_OVERRIDE,
                            project      : "jcmcontent",
                            version      : env.JCMCONTENTVER,
                            buildNumber  : env.JCMCONTENTBLD,
                            packageNumber: env.JCMCONTENTPKG,
                            recursive    : "true",
                            files        : [
                                    "Release\\*.*" : "JCMContent\\Release",
                                    "Release\\LAMPackage\\*.*" : "JCMContent\\Release\\LAMPackage",
                                    "MIA\\*.*" : "JCMContent\\MIA",
                                    "MIA\\LAMPackage\\*.*" : "JCMContent\\MIA\\LAMPackage",
                                    "Debug\\*.*" : "JCMContent\\Debug",
                                    "Debug\\LAMPackage\\*.*" : "JCMContent\\Debug\\LAMPackage"
                            ]
                    ]
            )

            // Checkout dependencies
            // JCMCore
            buildProfile.addGIT([
                    project: "/shared/jcmcore",
                    branch : params.JCMCORE_BRANCH_OVERRIDE,
                    server : "ssh://git@github-lvs.corpzone.internalzone.com",
                    target : "jcmcore"
            ])
            // HostSharedSource
//            buildProfile.addGIT([
//                    project: "/newco/ENS",
//                    branch : params.HOSTSHAREDSOURE_BRANCH_OVERRIDE,
//                    server : "ssh://git@github-lvs.corpzone.internalzone.com",
//                    target : "ENS"
//            ])
//            buildProfile.addSVN(
//                    [
//                            project    : "hostsharedsource",
//                            branch     : 'trunk',
//                            checkoutDir: "HostSharedSource",
//                            applyTag : false
//                    ]
//            )

            env.EPHOSTSHAREDSOURCE = env.WORKSPACE + "\\HostSharedSource"
            utils.runRobocopy(
                    [
                            src         : env.WORKSPACE + "\\jcmcore\\3rdparty\\HostSharedSource",
                            dest        : env.EPHOSTSHAREDSOURCE,
                            file        : "*.*",
                            flags       : "/mt /R:5 /W:60 /v /s",
                            replaceFlags: true
                    ]
            )

            // Unzip dependencies
            dir("ZIPs") {
                ziputils.unzipFile(
                        [
                                fileName : "VSCore*.zip",
                                targetDir: "..\\JCMCore\\VSCORE"
                        ]
                )

                ziputils.unzipFile(
                        [
                                fileName : "BLFrameworkSDK*.zip",
                                targetDir: "..\\JCMCore\\HostCommon"
                        ]
                )

                ziputils.unzipFile(
                        [
                                fileName : "client_sdk_cpp-windows-*.zip",
                                targetDir: "..\\JCMCore\\DXL"
                        ]
                )

                ziputils.unzipFile(
                        [
                                fileName : env.AMCOREZIP,
                                targetDir: "..\\JCMCore\\AMCORE"
                        ]
                )
            }
        }
    }

    /*
    * **********************************************************************************************
         COMPILE STAGE
         Run the following if the Job Type == "BuildAndPackage"
         1. Update version.ver
         2. Define required build commands
         3. Run builds in parallel
       *********************************************************************************************
    */
    compile() {
        if(env.ORBIT_JOB_TYPE == "BuildAndPackage")
        {
            // Update version.ver with correct release & build versions
            def inputFilePath = job.ROOT + "\\Common\\version\\version.int"
            def outputFilePath = job.ROOT + "\\Common\\version\\version.ver"
            def tokenReplacement = [
                _MAJORVER_        : job.PROJECT_MAJORVERSION,
                _MINORVER_        : job.PROJECT_MINORVERSION,
                _SUBMINVER_       : job.PROJECT_PATCHVERSION,
                _BUILDNUM_        : env.ORBIT_BUILD_NUMBER_ONLY,
                _PRODUCT_VERSION_ : env.BUILDVERSION
            ]
            visualstudio.updateVersionInfo(inputFilePath, tokenReplacement, outputFilePath, 'ISO-8859-1')

            // Create build functions for each release type & architecture
            for (int i = 0; i < releaseTypes.size(); i++) {
                for (int j = 0; j < architectures.size(); j++) {

                    String relType = releaseTypes[i]
                    String buildArch = architectures[j]
                    relType  = relType ? relType.toLowerCase() : ""
                    buildArch = buildArch ? buildArch.toLowerCase() : ""

                    // Log file name
                    // Release type value
                    String logNameType = relType
                    // Architecture value
                    String logNameArch = ""
                    if (buildArch == "win32") {
                        logNameArch = "x86"
                    } else {
                        logNameArch = buildArch
                    }

                    // Compilation log file
                    String logFileName = logNameArch + "-" + logNameType + "-compile.log"

                    Boolean enableCoverity = params.COVERITY_BUILD == true && relType== "release" && buildArch == "x64"
                    Boolean enableBullseye = params.BULLSEYE_BUILD == true

                    // Bullseye files to backup
                    String filesToBackup = ""

                    if (enableBullseye) {
                        filesToBackup = "bullseye.cov"
                    }

                    String buildTargets = relType + "|" + buildArch
                    //println "current iteration target for "+compilationCountr+" is "+buildTargets
                    // Run build
                    visualstudio(
                        [
                            version        : "14",
                            solutionFile   : "JCMCore\\jti.sln",
                            targets        : buildTargets,
                            enableCoverity : enableCoverity,
                            enableBullseye : enableBullseye,
                            filesToBackup  : filesToBackup,
                            logName        : logFileName,
                            errorString    : "[1-9][0-9]* failed"
                        ]
                    )
                }
            }
        }
    }

    /*
    * **********************************************************************************************
         PREPACKAGE STAGE
         Run the following if the Job Type == "BuildAndPackage"
         1. If build type = 'Release', run VerDir & Signing
         2. Create zip files of build artifacts for each release type
         3. Run UpdateUploadManifest.py
         4. Create documentation with Doxygen
       *********************************************************************************************
    */
    prepackage() {
        if(env.ORBIT_JOB_TYPE == "BuildAndPackage")
        {
            // Run KPI analysis & signing if release type selected
            if (releaseTypes.find { it.toLowerCase() == "release" } != null) {

                // Verdir analysis
                try {
                    dir(env.WORKSPACE) {
                        verdir.runVerdir(
                            [
                                targetFile: job.VERDIREXCLUSIONSFILE,
                                targetDir : job.ROOT
                            ]
                        )
                    }
                }
                catch (err) {
                    println "Verdir error: " + err
                }

                // Doxygen run
                dir(env.WORKSPACE + "\\JCMCore\\Doxygen\\jcm") {
                    def doxygenResult = bat(
                        returnStatus: true,
                        script: DOXYGENEXE + " jcm-doxygen-public.cfg " + " >> Doxygen.log 2>&1"
                    )
                    if (doxygenResult > 0) {
                        error("Build aborted. Doxygen failed. Config file: " + doxygenProject[1])
                    }
                }

                // Sign files - only if Coverity is not selected
                if (!params.COVERITY_BUILD) {
                    def dualSignFileList = []
                    def singleSignFileList = []

                    def manifestFile = job.ROOT + "\\BuildScripts\\signing_manifest.pl"
                    def manifestEnv = job.ROOT + " Release"

                    // .dll, .exe, .sys files are dual signed
                    def dualSignPattern = /(?i).*\.dll$|.*\.exe$|.*\.sys$/

                    // .dat, .bin, .xml files are single signed
                    def singleSignPattern = /(?i).*\.dat$|.*\.bin$|.*\.xml$/

                    // Retrieve an array of signable files from the Signing manifest file
                    def filesToSign = manifest.processManifestList(manifestFile, manifestEnv)

                    // Iterate over signable files, determine type of signing required
                    for (int x = 0; x < filesToSign.size(); x++) {
                        if (filesToSign[x] ==~ dualSignPattern) {
                            // Add file to the dual sign list
                            dualSignFileList.push(filesToSign[x])
                        } else if (filesToSign[x] ==~ singleSignPattern) {
                            // Add file to the single file list
                            singleSignFileList.push(filesToSign[x])
                        }
                    }
                }
            }

            dir(env.WORKSPACE) {
                // Create build zips
                String buildFileName = ""
                if (releaseTypes.size() > 0) {
                    for (int a = 0; a < releaseTypes.size(); a++) {
                        buildFileName = "JCMCore " + env.BUILDVERSION + " Build " + env.ORBIT_BUILD_NUMBER_ONLY + " (ENU-" + releaseTypes[a] + "-MAIN).zip"
                        ziputils.createZip(
                            [
                                fileName: buildFileName,
                                input   : job.ROOT + "\\" + releaseTypes[a]
                            ]
                        )
                        // Stash build output file to Artifactory
                        buildProfile.stashForUpload([includes: buildFileName])
                    }
                }
            }

            // Run UpdateUploadManifest.py
            def updateUploadManifestResult = bat(
                returnStatus: true,
                script: PYTHONEXE + " " + job.ROOT + "\\BuildScripts\\UpdateUploadManifest.py" +
                    " --version=" + env.BUILDVERSION + " --build=" + env.ORBIT_BUILD_NUMBER_ONLY +
                    " --package=" + env.ORBIT_PACKAGE_NUMBER + " >> Python.log 2>&1"
            )
            if (updateUploadManifestResult > 0) {
                error("Build aborted. UpdateUploadManifest.py failed.")
            }
            println "updateUploadManifestResult =" + updateUploadManifestResult
        }
    }

    /*
    * **********************************************************************************************
         PACKAGING STAGE
         1. Run makeSDK.bat
         2. Create JTIRulesSDK zip file
         3. For each release type:
           - Copy and zip necessary files
           - For each zip file in the job package:
             * Run delivery-manifest.pl
             * Copy & zip necessary files into zip file
             * Copy zip file to an 'output' folder
           - Stash all zip files in 'output' folder for upload to Artifactory
       *********************************************************************************************
    */
    packaging() {
        dir(job.ROOT) {
            // Run makeSDK file
            bat "makeSDK.bat"

            // Create JTIRules SDK zip
            ziputils.createZip(
                [
                    fileName: "JTIRulesSDK.zip",
                    input   : job.ROOT + "\\rulessdk"
                ]
            )

            // Zip files to be included in package zips
            String ZIPFILES               = env.WORKSPACE + "\\ZipFiles"
            String ZIPFILECORE            = "jcmcoresdk.zip"
            String ZIPFILEPROFILER        = "JCMProfiler-" + env.BUILDVERSION + ".zip"
            String ZIPFILECONTENT         = "JCMContent-" + env.JCMCONTENTVER + ".zip"
            String ZIPFILEDOCUMENTS       = "jcmdocuments.zip"
            String ZIPFILESAMPLEFILES     = "jcmsamplefiles.zip"
            String JCMCONTENT_PKGLOC      = env.WORKSPACE + "\\JCMContent"
            String LAMPACKAGE_ZIPFILENAME = "JCMContent-" + env.JCMCONTENTVER + "." + env.JCMCONTENTBLD + ".zip"

            // Delivery manifest file
            String deliveryManifestFile = job.ROOT + "\\BuildScripts\\delivery-manifest.pl"

            // Iterate over all release types for this job
            for (int r = 0; r < releaseTypes.size(); r++) {
                /*************
                 Core files
                 *************/
                // Win32
                utils.runRobocopy(
                    [
                        src         : job.ROOT + "\\" + releaseTypes[r] + "\\Win32",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\core\\x86",
                        file        : "*.pdb",
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )
                // x64
                utils.runRobocopy(
                    [
                        src         : job.ROOT + "\\" + releaseTypes[r] + "\\x64",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\core\\amd64rel",
                        file        : "*.pdb",
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )
                // Copy the .pdb files to a "debug" location
                utils.runRobocopy(
                    [
                        src         : job.ROOT + "\\" + releaseTypes[r] + "\\Win32",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\core\\x86\\debug",
                        file        : "*.pdb",
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )
                utils.runRobocopy(
                    [
                        src         : job.ROOT + "\\" + releaseTypes[r] + "\\x64",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\core\\amd64rel\\debug",
                        file        : "*.pdb",
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )
                // Create Core zip file
                ziputils.createZip(
                    [
                        fileName  : ZIPFILECORE,
                        input     : ZIPFILES + "\\" + releaseTypes[r] + "\\core",
                        exclusions: "core\\amd64rel\\debug\\TestPrograms,core\\amd64rel\\TestPrograms,core\\x86\\debug\\TestPrograms,core\\x86\\TestPrograms"
                    ]
                )
                // Copy Core zip file to final folder
                utils.runRobocopy(
                    [
                        src         : ZIPFILES + "\\" + releaseTypes[r] + "\\core",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\final",
                        file        : ZIPFILECORE,
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )

                /****************
                 Profiler files
                 *****************/
                // Win32
                utils.runRobocopy(
                    [
                        src         : job.ROOT + "\\" + releaseTypes[r] + "\\Win32",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\profile\\jcm\\x86_32",
                        file        : "JcmProfiler.dll",
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )
                // x64
                utils.runRobocopy(
                    [
                        src         : job.ROOT + "\\" + releaseTypes[r] + "\\x64",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\profile\\jcm\\x86_64",
                        file        : "JcmProfiler.dll",
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )
                // Rename .dat files to .dll
                dir(ZIPFILES + "\\" + releaseTypes[r] + "\\profile\\jcm\\x86_32") {
                    bat "rename JcmProfiler.dll JcmProfiler.dat"
                }
                dir(ZIPFILES + "\\" + releaseTypes[r] + "\\profile\\jcm\\x86_64") {
                    bat "rename JcmProfiler.dll JcmProfiler.dat"
                }
                // Create Profiler zip file
                ziputils.createZip(
                    [
                        fileName  : ZIPFILEPROFILER,
                        input     : ZIPFILES + "\\" + releaseTypes[r] + "\\profile",
                        exclusions: "profile\\jcm\\x86_64\\TestPrograms,profile\\jcm\\x86_32\\TestPrograms"
                    ]
                )
                // Copy Profiler zip file to final folder
                utils.runRobocopy(
                    [
                        src : job.ROOT,
                        dest: ZIPFILES + "\\" + releaseTypes[r] + "\\final",
                        file: ZIPFILEPROFILER
                    ]
                )

                /*******************
                 JCMContent files
                 *******************/
                // Copy LAMPackage zip file to final folder
                utils.runRobocopy(
                    [
                        src         : JCMCONTENT_PKGLOC + "\\" + releaseTypes[r] + "\\LAMPackage",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\final",
                        file        : LAMPACKAGE_ZIPFILENAME,
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )
                // Rename LAMPackage zip file
                dir(ZIPFILES + "\\" + releaseTypes[r] + "\\final") {
                    bat "rename " + LAMPACKAGE_ZIPFILENAME + " " + ZIPFILECONTENT
                }

                /*****************
                 Document files
                 *****************/
                // Create Documents zip file
                ziputils.createZip(
                    [
                        fileName: ZIPFILEDOCUMENTS,
                        input   : job.ROOT + "\\Documents"
                    ]
                )
                // Copy Documents zip file to final folder
                utils.runRobocopy(
                    [
                        src         : job.ROOT,
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\final",
                        file        : ZIPFILEDOCUMENTS,
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )

                /********************
                 JTIRules SDK files
                 ********************/
                // Copy JTIRulesSDK zip file to final folder
                utils.runRobocopy(
                    [
                        src         : job.ROOT + "\\rulessdk",
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\final",
                        file        : "JTIRulesSDK.zip",
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )

                /******************
                 JCMSample files
                 ******************/
                // Copy jcmsamplefiles zip file to final folder
                utils.runRobocopy(
                    [
                        src         : job.ROOT + "\\" + releaseTypes[r] + "\\Win32",
                        dest        : job.ROOT + "\\SampleFiles\\g-unittests",
                        file        : "UnsignedSampleApp.exe",
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )
                // Create Sample files zip file
                ziputils.createZip(
                    [
                        fileName  : ZIPFILESAMPLEFILES,
                        input     : job.ROOT + "\\SampleFiles",
                        exclusions: "SampleFiles\\g-unittests\\TestPrograms"
                    ]
                )
                // Copy Samples file zip to final folder
                utils.runRobocopy(
                    [
                        src         : job.ROOT,
                        dest        : ZIPFILES + "\\" + releaseTypes[r] + "\\final",
                        file        : ZIPFILESAMPLEFILES,
                        flags       : "/mt /R:5 /W:60 /v /s",
                        replaceFlags: true
                    ]
                )

                // Define array of zip files to be included in final package
                def ZIP_NAMES = [
                    "RepBO_BLF_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "RepBO_SDK_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "RepBO_SDK_ECM.zip",
                    "RepBO_Content_Pluggable_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "JTIScannerBO_BLF_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "JTIScanner_SDK_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "JTIScanner_SDK_ECM.zip",
                    "JTIScanner_Content_Pluggable_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "JTIScanner_Content_NonPluggable_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "Internal_Tools_Tests_Etc_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "DebugSymbols_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                    "JTIRulesSDK_" + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + ".zip",
                ]

                // Process delivery manifest file (for release type)
                String deliveryManifestFileTemp = job.ROOT + "\\BuildScripts\\delivery-manifest-" + releaseTypes[r] + ".pl"

                // Copy original delivery manifest file to a temp file for this release type
                bat "copy /y " + deliveryManifestFile + " " + deliveryManifestFileTemp

                // Replace job variables in delivery manifest file
                utils.searchAndReplace(
                    [
                        fileToReplace: deliveryManifestFileTemp,
                        input        : [
                            "\\\$_VERSION_"       : env.BUILDVERSION,
                            "\\\$_BUILDNUMBER_"   : env.ORBIT_BUILD_NUMBER_ONLY,
                            "\\\$_PACKAGENUMBER_" : env.ORBIT_PACKAGE_NUMBER
                        ]
                    ]
                )

                // Iterate over package zip files
                for (int z = 0; z < ZIP_NAMES.size(); z++) {
                    // Parameters to be passed to Orbit processManifestList function
                    def params = job.ROOT + "\\" + releaseTypes[r] + " " + ZIPFILES + "\\" + releaseTypes[r] + "\\" + ZIP_NAMES[z] + " " + ZIP_NAMES[z]

                    // Run delivery-manifest.pl, returns array of src & dest files
                    // to be copied to package
                    def deliveryManifest = manifest.processManifestList(
                        deliveryManifestFileTemp,
                        params
                    )

                    // Iterate over file items in manifest
                    for (int d = 0; d < deliveryManifest.size(); d++) {
                        // Check if file item has a value
                        if (deliveryManifest[d]) {
                            // Split item
                            def file = deliveryManifest[d].split("\\,")
                            def src = file[0]
                            def dest = file[1]

                            // src filename (i.e. paths not ending with a `\`)
                            def filename = src.substring(src.lastIndexOf("\\") + 1)
                            // src path
                            def srcPath = src.take(src.lastIndexOf("\\"))
                            def finalSrcPath = srcPath.replace(releaseTypes[r] + "\\..\\", "") // remove the Release\..\ from the source path if it's there
                            // dest path
                            def destPath = dest.take(dest.lastIndexOf("\\"))
                            def finalDestPath = destPath.replace("\\.", "") // remoce the \. from the end of the destination path if it's there
                            //def destFilename = dest.File.getName()
                            def destFilename = dest.drop(dest.lastIndexOf("\\")).drop(1)

                            //println "src          : " + file
                            //println "dest         : " + dest
                            //println "filename     : " + filename
                            //println "destFilename : " + destFilename
                            //println "srcPath      : " + srcPath
                            println "finalSrcPath : " + finalSrcPath
                            //println "destPath     : " + destPath
                            println "finalDestPath: " + finalDestPath

                            // Copy from src to dest
                            if (destFilename != "") {
                                // Try to create the destination folder. If this fails then it means the folder already exists and we can go ahead and copy the file
                                returnStatus = utils.silentCmdWithStatus("mkdir " + finalDestPath)
                                if (returnStatus != 0) {
                                    println finalDestPath + " already exists"
                                } else {
                                    println finalDestPath + " created"
                                }
                                returnStatus = utils.silentCmdWithStatus("copy /y " + finalSrcPath + "\\" + filename + " " + finalDestPath + "\\" + destFilename)
                            } else {
                                // Try to copy the folder. If it fails it's an empty folder so just create the destination folder.
                                returnStatus = utils.silentCmdWithStatus("robocopy " + finalSrcPath + " " + finalDestPath + " /mt /R:5 /W:60 /v /s /e")
                                if (returnStatus != 0) {
                                    returnStatus = utils.silentCmdWithStatus("mkdir " + finalDestPath)
                                }
                            }
                        } else {
                            // File item value is empty - fail build
                            error("Build aborted. Cannot parse delivery-manifest.py file")
                        }
                    }

                    // Create zip of files in package
                    ziputils.createZip(
                        [
                            fileName  : ZIP_NAMES[z],
                            input     : ZIPFILES + "\\" + releaseTypes[r] + "\\" +  ZIP_NAMES[z] + "\\*",
                            exclusions: "TestPrograms"
                        ]
                    )
                    // Copy package zip to the output folder
                    bat "xcopy /y " + ZIP_NAMES[z] + " " + job.PACKAGE_OUTPUT + "\\" + releaseTypes[r] + "\\*"
                }
            }

            // If this is a Bullseye build, override the Host Common verison with the Bullseye version to be used on the test system.
            Boolean enableBullseye = params.BULLSEYE_BUILD == true
            if (enableBullseye) {
                println "Bullseye build: Overriding the Host Common version with the Bullseye version"
                env.HOSTCOMMONVER = env.HOSTCOMMONBULLSEYEVER
                env.HOSTCOMMONBLD = env.HOSTCOMMONBULLSEYEBLD
                env.HOSTCOMMONPKG = env.HOSTCOMMONBULLSEYEPKG
            } else {
                println "Normal build: Not overriding the Host Common version"
            }

            // Create the versionInfo.json file
            string versionInfoJsonString = '''
{
    "amcore": {
        "build": "''' + env.AMCOREBLD + '''", 
        "pkg": "''' + env.AMCOREPKG + '''", 
        "version": "''' + env.AMCOREVER + '''"
    },
    "artifactorypath": {
        "path": "''' + env.ARTIFACTORY_URL + '''/webapp/#/builds/JCMCore_''' + env.BUILDVERSION + '''/''' + env.ORBIT_BUILD_NUMBER_ONLY + '''.''' + env.ORBIT_PACKAGE_NUMBER + '''"
    }, 
    "buildmasterid": {
        "id": "''' + env.BUILD_RECORD_ID + '''"
    }, 
    "buildnotes": {
        "notes": "''' + params.BUILD_NOTES + '''"
    }, 
    "buildpath": {
        "path": "''' + env.BUILD_URL + '''"
    }, 
    "dxl": {
        "build": "''' + env.DXLBLD + '''", 
        "pkg": "''' + env.DXLPKG + '''", 
        "version": "''' + env.DXLVER + '''"
    },
    "packagefiles": {
        "RepBO_BLF": "RepBO_BLF_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "RepBO_SDK": "RepBO_SDK_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "RepBO_SDK_ECM": "RepBO_SDK_ECM.zip",
        "RepBO_Content_Pluggable": "RepBO_Content_Pluggable_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "JTIScannerBO_BLF": "JTIScannerBO_BLF_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "JTIScanner_SDK": "JTIScanner_SDK_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "JTIScanner_SDK_ECM": "JTIScanner_SDK_ECM.zip",
        "JTIScanner_Content_Pluggable": "JTIScanner_Content_Pluggable_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "JTIScanner_Content_NonPluggable": "JTIScanner_Content_NonPluggable_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "Internal_Tools_Tests_Etc": "Internal_Tools_Tests_Etc_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "DebugSymbols": "DebugSymbols_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip",
        "JTIRulesSDK": "JTIRulesSDK_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER + '''.zip"
    },
    "hostcommon": {
        "build": "''' + env.HOSTCOMMONBLD + '''", 
        "pkg": "''' + env.HOSTCOMMONPKG + '''", 
        "syms": "D:\\\\Repository\\\\HostCommon\\\\''' + env.HOSTCOMMONVER + '''.ver\\\\Multi-Language\\\\''' + env.HOSTCOMMONBLD + '''.bld\\\\Package_''' + env.HOSTCOMMONPKG + '''\\\\BLFrameworkSDK.''' + env.HOSTCOMMONVER + '''.zip", 
        "version": "''' + env.HOSTCOMMONVER + '''"
    }, 
    "hostsharedsourcebranch": {
        "branch": "trunk"
    }, 
    "jcmcontent": {
        "build": "''' + env.JCMCONTENTBLD + '''", 
        "orbit": false, 
        "pkg": "''' + env.JCMCONTENTPKG + '''", 
        "version": "''' + env.JCMCONTENTVER + '''"
    }, 
    "jcmcore": {
        "build": "''' + env.ORBIT_BUILD_NUMBER_ONLY + '''", 
        "isAppVerifier": false, 
        "isBullseye": ''' + params.BULLSEYE_BUILD + ''', 
        "isCoverity": ''' + params.COVERITY_BUILD + ''', 
        "pkg": "''' + env.ORBIT_PACKAGE_NUMBER + '''", 
        "syms": "D:\\\\Repository\\\\JCMCore\\\\''' + env.BUILDVERSION + '''.ver\\\\English\\\\''' + env.ORBIT_BUILD_NUMBER_ONLY + '''.bld\\\\Package_''' + env.ORBIT_PACKAGE_NUMBER + '''\\\\DebugSymbols_''' + env.BUILDVERSION + '''.''' + env.ORBIT_BUILD_NUMBER_ONLY + '''.''' + env.ORBIT_PACKAGE_NUMBER + '''.zip", 
        "version": "''' + env.BUILDVERSION + '''"
    }, 
    "packagebranch": {
        "branch": "''' + params.JCMCORE_BRANCH_OVERRIDE + '''"
    }, 
    "packagemasterid": {
        "id": "''' + env.BUILD_RECORD_ID + '''"
    }, 
    "packagenotes": {
        "notes": "''' + params.BUILD_NOTES + '''"
    }, 
    "packagepath": {
        "path": "\\\\\\\\packagemaster.corp.nai.org\\\\JCMCore\\\\''' + env.BUILDVERSION + '''.ver\\\\English\\\\''' + env.ORBIT_BUILD_NUMBER_ONLY + '''.bld\\\\Package_''' + env.ORBIT_PACKAGE_NUMBER + '''",
        "orbitpath": "\\\\\\\\packagemaster.corp.nai.org\\\\Orbit\\\\JCMCore\\\\''' + env.BUILDVERSION + '''.ver\\\\English\\\\''' + env.ORBIT_BUILD_NUMBER_ONLY + '''.bld\\\\Package_''' + env.ORBIT_PACKAGE_NUMBER + '''"
    }, 
    "radarpath": {
        "path": "''' + env.defaultRadarURLBase + '''/Products/JCMCore/JCMCore/''' + env.BUILDVERSION + '''/JCMCORE/''' + env.ORBIT_BUILD_NUMBER_ONLY + '''.''' + env.ORBIT_PACKAGE_NUMBER + '''"
    }, 
    "svnProject": {
        "branch": "''' + params.JCMCORE_BRANCH_OVERRIDE + '''"
    }, 
    "vscore": {
        "build": "''' + env.VSCOREBLD + '''", 
        "pkg": "''' + env.VSCOREPKG + '''", 
        "syms": "D:\\\\Repository\\\\VSCORE\\\\''' + env.VSCOREVER + '''.ver\\\\English\\\\''' + env.VSCOREBLD + '''.bld\\\\Package_''' + env.VSCOREPKG + '''\\\\VSCore SDK.''' + env.VSCOREVER + '''.zip", 
        "version": "''' + env.VSCOREVER + '''"
    }
}
            '''
            writeFile(file: "versionInfo.json", text: versionInfoJsonString)
            // Stash build output file to Artifactory
            buildProfile.stashForUpload([includes: "versionInfo.json"])
        }
        for (int r = 0; r < releaseTypes.size(); r++) {
            // Stash output folder for upload
            dir(env.WORKSPACE + "\\Output\\Package\\" + releaseTypes[r] + "\\") {
                buildProfile.stashForUpload(
                    [
                        includes: "*.zip"
                    ]
                )
            }
        }
    }

    /* *********************************************************************************************
         DELIVERY STAGE
         1. Upload build artifacts
         2. Update Radar with build data
         (Orbit also runs AV scans in this stage)
       *********************************************************************************************
    */

    delivery() {
        // Archive and upload artifacts into Artifactory
		// This method body has been deleted to prevent unecessary Artifactory/Radar uploads.
    }
}
