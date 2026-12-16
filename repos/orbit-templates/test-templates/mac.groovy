#!Groovy
/**
 * This is a sample Hello World project (Mac)
 * --------------------------------------------
 * - Builds a simple Object-C based program with xcode
 * - Produces a binary file called "HelloWorld.App" which displays a window with "Hello, world!"
 * - Runs Bullseye and Coverity analysis (WIP)
 * - Packages artifacts in a zip file format(WIP)
 * - Performs AV scan of build files pre-delivery (WIP)
 * - Uploads executable file into Artifactory and publishes URL into Radar
 * - Radar results are published here:
 *   https://radar.qa.corp.mcafee.com/Solutions/Engineering%20Services%20Tools/1.0.0/Orbit/1.0/hello_world_mac/1.0.0
 */
buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "3.1.1"
env.DEBUGLEVEL = '4'
env.EMAIL_ONLY_ON_FAILURE = true

env.ORBIT_TEST_JOB = true
// Optional: Pass node label as parameter to use for this project
properties(
        [
//                buildDiscarder(
//                        logRotator(
//                                artifactDaysToKeepStr: '2',
//                                artifactNumToKeepStr: '1',
//                                daysToKeepStr: '5',
//                                numToKeepStr: '2'
//                        )
//                ),
//                disableConcurrentBuilds(),
                [$class: 'RebuildSettings', autoRebuild: false, rebuildDisabled: false],
                [$class: 'JobRestrictionProperty'],
                parameters(
                        [
                                string(
                                        defaultValue: 'mac_109',
                                        description: 'Project Build Node Label',
                                        name: 'projNodeLabel',
                                        branch: 'n/a',
                                        sha: 'n/a'
                                )
                        ]
                ), pipelineTriggers([])
        ]
)


buildnode(params.projNodeLabel) {
    global()
    env.SWIDPRODUCTID="Orbit_Secret_CM_MAC"
    String osxDir = "Osx"
    prebuild() {
        log.info("Testing from inside of prebuild().")

        // Set the distribution name in the build description
        String buildDescription = currentBuild.description + "\nNode: " + params.projNodeLabel + "\n${params.branch} >> ${params.sha1.substring(0, 8)}"
        currentBuild.description = "${buildDescription}"

        buildProfile.addGIT(
                [
                        project: "/newco/secret-cm.git",
                        branch : "master",
                        server : "ssh://git@github-lvs.corpzone.internalzone.com",
                ]
        )
    }

    compile() {
        log.info("Testing from inside of compile().")
        dir(osxDir) {
            String xcodeCmd = "xcodebuild -project HelloWorld.xcodeproj/"
            try {
                utils.silentCmd(xcodeCmd)
            } catch (err) {
                utils.getErrorMessage("Xcode compilation Failed")
            }
        }
    }
    prepackage() {
        log.info("Testing from inside of prepackage().")
    }

    packaging() {
        // Package artifacts for consumption or release
        log.info("Testing from inside of packaging().")
        dir(osxDir) {
            String pkgCmd = "hdiutil create -fs HFS+ " +
                    "-srcfolder  build/Release -volname HelloWorld helloworld.dmg"
            try {
                utils.silentCmd(pkgCmd)
            } catch (err) {
                utils.getErrorMessage("Could Not Package")
            }
        }
    }
    delivery() {
        // Archive and upload artifacts into Artifactory
        log.info("Testing from inside of delivery().")

//        buildProfile.stashForUpload([includes: 'build/Release -volname HelloWorld helloworld.dmg'])
//        buildProfile.uploadToArtifactory()
//        buildProfile.publishBuildInfo()
    }
}
