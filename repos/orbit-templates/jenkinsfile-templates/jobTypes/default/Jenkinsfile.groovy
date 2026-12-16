#!Groovy

/* *************************************************************************************************
     Sample Orbit Jenkinsfile
     for Job Type: "Default"
   *************************************************************************************************
*/

// Create an Orbit build object
// This is mandatory
buildProfile = new org.mcafee.orbitbuild()

// Global Jenkins variables

// Build version
// This is mandatory - it refers to the version of the component being built
// This will appear as the component version in Radar
env.BUILDVERSION = "1.0.0"

// Log debug level (in decresing levels of verbosity):
//   Debug = "4" --> default
//   Info  = "3"
//   Warn  = "2"
//   Error = "1"
//   Fatal = "0"
env.DEBUGLEVEL = "4"

// Job notifications email address, comma separated
env.EMAIL_DL = "<email address 1>,<email address 2>"

// Send notification email only when Job fails
env.EMAIL_ONLY_ON_FAILURE = true

// Job properties
properties(
    [
        // Job parameters
        parameters(
            [
                // Bullseye Build
                booleanParam(
                    defaultValue: false,
                    description: "Create a Bullseye Build",
                    name: "BULLSEYE_BUILD"
                ),
                // VSCore Override
                string(
                    defaultValue: "",
                    description: "VSCore version override in the eCM format " +
                      "(major version, minor version, patch version, build number, " +
                      "package number) e.g. 15.7.0.450.4",
                    name: "VSCORE_OVERRIDE"
                ),
                // Build Node
                // See https://confluence-lvs.prod.mcafee.com/display/ORBIT/Orbit+Build+Node+Label+Definitions
                string(
                    defaultValue: "w2k16-latest-orbit",
                    description : "Orbit Build Node Label. Change this value to fix builds to run" +
                       "on a specific build node",
                    name: "buildNodeLabel"
                )
            ]
        )
    ]
)

/* *************************************************************************************************
     ORBIT Job Steps
     1. Set up job variables
     2. Prebuild stage 
     3. Compile stage
     4. Prepackage stage
     5. Packaging stage
     6. Delivery stage
   *************************************************************************************************
*/
node(params.buildNodeLabel) {
    // Make Orbit global variables available
    global()

    // Job variables
    def job = [:]

    // Split build version numbers
    def version = env.BUILDVERSION.split("\\.")

    // Job Version: Major.Minor.Patch
    job.PROJECT_MAJORVERSION = version[0]
    job.PROJECT_MINORVERSION = version[1]
    job.PROJECT_PATCHVERSION = version[2]

    /*
    * **********************************************************************************************
         PREBUILD STAGE
         1. Add eCM dependencies
         3. Unzip dependencies
       *********************************************************************************************
    */
    prebuild() {
        // Download eCM dependencies
        // e.g. VSCore
        buildProfile.addECM(
            [
                buildOverride: params.VSCORE_OVERRIDE,
                project      : "VSCORE",
                version      : "15.8.0",
                buildNumber  : "349",
                packageNumber: "12",
                files        : [
                    "VSCore*.zip": "ZIPs\\"
                ]
            ]
        )

        // Checkout git dependencies
        // e.g. orbit-docker
        buildProfile.addGIT([
            project: "trellix-utilities/orbit-docker",
            branch: env.BRANCH_NAME,
            instance: "trellix",
        ])

        // Unzip eCM dependency
        dir("ZIPs") {
            utils.unzipFile(
                [
                    fileName : "VSCore*.zip",
                    targetDir: env.WORKSPACE
                ]
            )
        }
    }

    /*
    * **********************************************************************************************
         COMPILE STAGE
         1. Update version.ver
         2. Run Standard/Coverity/Bullseye builds in parallel
       *********************************************************************************************
    */
    compile() {
        // Bullseye files to backup
        String filesToBackup = ""
        if (params.BULLSEYE_BUILD) {
            filesToBackup = "bullseye.cov"
        }

        // Compile build
        visualstudio(
            [
                version        : "14",
                solutionFile   : "TestCMProject.sln",
                targets        : "RELEASE|Win32",
                enableCoverity : params.COVERITY_BUILD, // if true, run Coverity build in parallel
                enableBullseye : params.BULLSEYE_BUILD, // if true, run Bullseye build in parallel
                filesToBackup  : filesToBackup,
                logName        : "build.log",
                errorString    : "[1-9][0-9]* failed"
            ]
        )
    }

    /*
    * **********************************************************************************************
         PREPACKAGE STAGE
         1. Run VerDir & Signing
         2. Zip necessary files into BUILD.zip
         3. Stash the build zip file for upload to Artifactory
       *********************************************************************************************
    */
    prepackage() {
        // Verdir analysis
        try {
            verdir.runVerdir(
                    [
                            targetFile: "verdir_exclusions_file.txt",
                            targetDir : "build_output"
                    ]
            )
        }
        catch (err) {
            utils.printDebug([debugString: "Verdir error: " + err])
        }

        // stash files related to verdir, catchFail is set to true so failure to stash will not fail the build
        buildProfile.stashForUpload([includes: "verdir.log", catchFail: true])
        buildProfile.stashForUpload([includes: "cm_utils\\verdir.exclusions", catchFail: true])
        buildProfile.stashForUpload([includes: "verdir_exclusions_file.txt", catchFail: true])

        // Signing
        // Single sign files
        signing.SignLssMcAfeeSHA1([
            files: "file1.dat, file2.bin"
        ])

        // Dual sign files
//        signing.dualSigning([
//            filesToSign: "file3.dll, file4.exe"
//        ])

        // Create build zips
        ziputils.createZip(
            [
                fileName: "BUILD.ZIP",
                input   : "build_output"
            ]
        )
        // Stash build output file to Artifactory
        buildProfile.stashForUpload([includes: "BUILD.ZIP"])
    }

    /*
    * **********************************************************************************************
         PACKAGING STAGE
         1. Zip necessary files into PKG.zip
         2. Stash the package zip file for upload to Artifactory
       *********************************************************************************************
    */
    packaging() {
        // Create zip of package files
        utils.createZip(
            [
                fileName: "PKG.zip",
                input   :"pkg_output\\*"
            ]
        )

        // Stash build output for upload
        buildProfile.stashForUpload(
            [
                includes: "PKG.zip"
            ]
        )
    }

    /* *********************************************************************************************
         DELIVERY STAGE
         1. Upload job artifacts
         2. Update Radar with job data
         (Orbit also runs AV scans in this stage)
       *********************************************************************************************
    */
    delivery() {
        // Upload stashed artifacts to Artifactory
        buildProfile.uploadToArtifactory()
        // Publish job info in Artifactory & update Radar
        buildProfile.publishBuildInfo()
    }
}
