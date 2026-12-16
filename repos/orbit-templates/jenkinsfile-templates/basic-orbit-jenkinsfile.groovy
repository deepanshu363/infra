#!Groovy

/* *************************************************************************************************
   Basic Orbit Jenkinsfile Template
   Job Type: Default
   https://docs.orbit.corp.entsec.com/public/orbit/prod/
   https://confluence.trellix.com/display/PDS/Orbit+Build+Nodes+-+Integrated+with+NPS
   *************************************************************************************************
*/

// Create an Orbit build object [Mandatory]
buildProfile = new org.mcafee.orbitbuild()

// Create Job properties. See examples: https://jenkins.io/doc/book/pipeline/syntax/
properties(
    [
        // Parameters block - Handles the user defined parameters in the Jenkins UI.
        parameters([
            string(defaultValue: "2.0.0", description: "Build Version", name: "BUILDVERSION")
        ]),
        // Job triggers (Using cron, run every day @midnight i.e. 0 0 * * *)
        pipelineTriggers([
            cron("@midnight")
        ]),
        // Discard old Jobs
        // See https://github.com/jenkinsci/jenkins/blob/master/core/src/main/java/hudson/tasks/LogRotator.java#L53
        buildDiscarder(
            logRotator(
                artifactDaysToKeepStr: '2',
                artifactNumToKeepStr: '1',
                daysToKeepStr: '5',
                numToKeepStr: '2'
            )
        )
    ]
)

/* *************************************************************************************************
   Execute your Job on an Orbit build node "OrbitBuildNodeName" 
   buildnode() replaces the standard Jenkins node() method
   *************************************************************************************************
*/
node("OrbitBuildNodeName") {
    /* *********************************************************************************************
       PREBUILD STAGE
       Orbit creates Radar record, creates BOM record & sends "Build Started"
       milestone status to Radar & updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */
    prebuild() {
        // User can add build dependencies here, preparing the build environment,
        // copying and unzipping files where necessary
        // Checkout git dependencies
        // e.g. orbit-docker
        buildProfile.addGIT([
            project: "trellix-utilities/orbit-docker",
            branch: env.BRANCH_NAME,
            instance: "trellix",
        ])

    }

    /* *********************************************************************************************
       COMPILE STAGE
       Orbit creates the SWID file & updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */
    compile() {
        // User can run Standard/Coverity/Bullseye builds here
    }

    /* *********************************************************************************************
       TESTING STAGE
       Parameters:
           "Stage name" - String: the name of the test execution
           "Fail build on exception" - Boolean: if true, when closure throws exception,
                Orbit will send a "Build Failed" milestone status to Radar
                & mark build as complete
       Orbit updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */
    testing("Unit Test", true) {
        // User can run unit tests here
    }

    /* *********************************************************************************************
       PREPACKAGE STAGE
       Orbit updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */
    prepackage() {
        // User will run signing & verdir here & execute post compilation steps
    }

    /* *********************************************************************************************
       PACKAGING STAGE
       Orbit updates Job stage status in Radar
       Executes the closure body
       *********************************************************************************************
    */
    packaging() {
        // User can copy & zip necessary files into package(s)
    }

    /* *********************************************************************************************
       DELIVERY STAGE
       Executes the closure body
       Sends "Build Succeeded" or "Build Failed" milestone status to Radar, marks build as complete
       *********************************************************************************************
    */
    delivery() {
        // User can upload stashed artifacts to Artifactory & call Radar to publish build info
    }
}
