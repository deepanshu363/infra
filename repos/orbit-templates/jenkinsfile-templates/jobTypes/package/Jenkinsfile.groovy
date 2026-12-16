#!Groovy

/* *************************************************************************************************
     Sample Orbit Jenkinsfile
     for Job Type: Package"
     https://docs.orbit.corp.entsec.com/public/orbit/prod/
     https://confluence.trellix.com/display/PDS/Orbit+Build+Nodes+-+Integrated+with+NPS
   *************************************************************************************************
*/

// Create an Orbit build object
// This is mandatory
buildProfile = new org.mcafee.orbitbuild()

// Orbit Job Type
env.ORBIT_JOB_TYPE = "Package"

// If you want to create a package based off a different job, you'll need to
// override the env.JOB_NAME value
// e.g. env.JOB_NAME = "Shared_Technology_Platforms/1.0.0/MA/5.6.0/MA/"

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

// Job notifications email address (comma seperated)
env.EMAIL_DL = "<email address>"

// Send notification email only when Job fails
env.EMAIL_ONLY_ON_FAILURE = true

// Job properties
properties(
    [
        // Job parameters
        parameters(
            [
                // Build to re-package (if Job Type == 'Package')
                string(
                    defaultValue: "",
                    description: "Build # to re-package",
                    name: "buildToPackage"
                ),
                // Build Node
                // See https://confluence.trellix.com/display/PDS/Orbit+Build+Nodes+-+Integrated+with+NPS
                string(
                    defaultValue: "ubuntu22",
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

    /*
    * **********************************************************************************************
         PREBUILD STAGE
         1. Add this job's build artifacts to consume if Job Type == "Package"
         2. Add eCM dependencies
         3. Add git dependencies
         4. Unzip dependencies
       *********************************************************************************************
    */
    prebuild() {
         // Checkout git dependencies
         // e.g. orbit-docker
         buildProfile.addGIT([
            project: "trellix-utilities/orbit-docker",
            branch: env.BRANCH_NAME,
            instance: "trellix",
        ])

         // Download the build to package
        // Use env.buildToPackage if this variable has a value,
        // otherwise use env.ORBIT_BUILD_NUMBER_ONLY (the current build)
        buildProfile.addOrbitBuild(
            [
                solution         : "CM",
                solutionVersion  : "1.0",
                project          : "CMTest",
                projectVersion   : "0.0",
                component        : "TestCMProject",
                componentVersion : env.BUILDVERSION,
                buildNumber      : env.buildToPackage ?: env.ORBIT_BUILD_NUMBER_ONLY,
                targetLocation   : "dependencies\\ORBIT\\"
            ]
        )
        // Unzip the build zip file to the job root folder
        utils.unzipFile([
            fileName: "dependencies\\ORBIT\\TestCMProject*.zip" ,
            targetDir: env.WORKSPACE
        ])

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
         No packaging tasks required here. Stage is skipped.
       *********************************************************************************************
    */
    buildProfile.skipStage("Compile")

    /*
    * **********************************************************************************************
         PREPACKAGING STAGE
         No packaging tasks required here. Stage is skipped.
       *********************************************************************************************
    */
    buildProfile.skipStage("Prepackage")

    /*
    * **********************************************************************************************
         PACKAGING STAGE
         1. Zip notional packageable files into PKG.zip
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
