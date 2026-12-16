#!Groovy
/**
 * This is a sample Hello World project (Linux)
 * --------------------------------------------
 * - Runs gcc compiler using makefile
 * - Produces a binary file called "main" which prints "Hello, world!"
 * - Runs Bullseye and Coverity analysis (WIP)
 * - Packages artifacts in a zip file format
 * - Performs AV scan of build files pre-delivery (WIP)
 * - Uploads executable file into Artifactory and publishes URL into Radar
 * - Radar results are published here:
 *   https://radar.qa.corp.mcafee.com/Solutions/Engineering%20Services%20Tools/1.0.0/Orbit/1.0/hello_world_linux/1.0.0
 */
buildProfile = new org.mcafee.orbitbuild()
env.ORBIT_TEST_JOB = true
env.BUILDVERSION = "3.1.1"
env.DEBUGLEVEL = 4
env.CAUSECHAIN_ENABLED = 'false'
env.skipECM = true
env.ORBIT_BUILD_TYPE = "BUILDANDPACKAGE"
env.EMAIL_ONLY_ON_FAILURE = true

// Optional: Pass node label as parameter to use for this project
properties(
        [
//                buildDiscarder(logRotator(artifactDaysToKeepStr: '2', artifactNumToKeepStr: '1', daysToKeepStr: '5', numToKeepStr: '2')),
                [$class: 'RebuildSettings', autoRebuild: false, rebuildDisabled: false],
                [$class: 'JobRestrictionProperty'],
                parameters([
                        string(
                                defaultValue: 'mlos3_latest',
                                description: 'Project Build Node Label',
                                name: 'projNodeLabel',
                                sha: 'n/a',
                                branch: 'n/a'
                        )
                ]),
                pipelineTriggers([])
        ]
)

try {
    buildnode(params.projNodeLabel) {

        def projName = "SecretCM"
        env.SWIDPRODUCTID="Orbit_Secret_CM_Linux"

        prebuild() {
            // Set the distribution name in the build description
            String buildDescription = currentBuild.description + "\nNode: " + params.projNodeLabel + "\n${params.branch} >> ${params.sha1.substring(0, 8)}"
            currentBuild.description = "${buildDescription}"

            buildProfile.addGIT([
                    project: "/newco/secret-cm.git",
                    branch : "master",
                    server : "ssh://git@github-lvs.corpzone.internalzone.com",
            ])

//            def DXL = buildProfile.addECM([
//                    project      : 'DXL',
//                    version      : '4.0.0',
//                    build        : '416',
//                    packageNumber: '1',
//                    files        : [
//                            ("libdxlclientjni.so"): "DXLCLIENT\\"
//                    ]
//            ])
//

//            Map pipelineCommon = buildProfile.addOrbitBuild([
//                    solution : "Client Technology",
//                    solutionVersion : "1.0.0",
//                    project         : "MPT",
//                    projectVersion  : "1.0.0",
//                    component       : "VSCORE",
//                    componentVersion: "15.7.0",
//                    milestone       : "BUILD PASSED",
//                    targetLocation  : "buildToRepackage\\"
//            ])
//
//            log.debug("pipelineCommon from buildProfile.addOrbitBuild([]): ${pipelineCommon}")
//            assert pipelineCommon["VERSION"] == "15.7.0": "ERROR: addOrbitBuild returned the incorrect VERSION is incorrect"

        }

        compile() {
            // Compile source code and generate required artifacts
            log.info("Testing from inside of compile().")
            String buildCommand = 'make -C Linux'
            Closure preBuildClosure = {
                return {
                    log.info("Testing from inside of preBuildClosure.")
                    sh 'env'
                }
            }
            String filesToBackup = "bullseye.cov"

            //with closure
            buildKPIs([
                    buildCommand  : buildCommand,
                    enableCoverity: false,
                    enableBullseye: true,
                    filesToBackup : filesToBackup,
                    logName       : "helloWorld_linux.log"
            ], preBuildClosure)
        }

        prepackage() {
            // Tasks prior to packaging and delivery e.g. signing files
            log.info("Testing from inside of prepackage().")
        }

        packaging() {
            // Package artifacts for consumption or release
            log.info("Testing from inside of packaging().")
            ziputils.createZip([
                    fileName: "Linux/output.zip",
                    input   : "Linux/main"
            ])
        }
        delivery() {
            // Archive and upload artifacts into Artifactory
            log.info("Testing from inside of delivery().")

//            buildProfile.stashForUpload([includes: 'Linux/output.zip'])
//            buildProfile.uploadToArtifactory()
//            buildProfile.publishBuildInfo()
        }
    }
}
catch (err) {
    rethrow(err)
}
