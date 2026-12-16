#!Groovy
/**
 * This is a sample Hello World project (Windows)
 * ----------------------------------------------
 * - Runs Visual Studio 2015 to compile
 * - Produces .exe file that prints "hello world"
 * - Runs Bullseye and Coverity analysis
 * - Performs dual signing of the executable file
 * - Packages artifacts in a zip file format
 * - Performs AV scan of build files pre-delivery
 * - Uploads executable file into Artifactory and publishes URL into Radar
 * - Radar results are published here:
 *   https://radar.qa.corp.mcafee.com/Solutions/Engineering%20Services%20Tools/1.0.0/Orbit/1.0/hello_world/1.0.0
 */
buildProfile = new org.mcafee.orbitbuild()
env.ORBIT_TEST_JOB = true
env.BUILDVERSION = "3.1.1"
env.DEBUGLEVEL = 4
env.CAUSECHAIN_ENABLED = false
env.skipECM = true
env.ORBIT_BUILD_TYPE = "BUILD"
env.EMAIL_ONLY_ON_FAILURE = true

properties(
        [
//                buildDiscarder(logRotator(artifactDaysToKeepStr: '2', artifactNumToKeepStr: '1', daysToKeepStr: '5', numToKeepStr: '2')),
//                disableConcurrentBuilds(),
                [$class: 'RebuildSettings', autoRebuild: false, rebuildDisabled: false],
                [$class: 'JobRestrictionProperty'],
                parameters(
                        [
                                string(defaultValue: 'w2k8_latest', description: 'Project Build Node Label', name: 'projNodeLabel'),
                                string(defaultValue: 'Default', description: 'Orbit job type. Default, Build, Package, BuildAndPackage', name: 'ORBIT_JOB_TYPE'),
                                string(defaultValue: '2015', description: 'Version of Visual Studio to compile with. e.g 2015, 2017 etc', name: 'vs_version'),
                                string(defaultValue: 'Professional', description: 'Edition of Visual Studio. Applies only to 2017 and newer', name: 'vs_edition'),
                                string(defaultValue: '', description: 'Build number to package (Optional)', name: 'buildToPackage'),
                                string(defaultValue: '', description: 'Latest build number to package by milestone (Optional)', name: 'buildMileStoneOfBuildToPackage'),
                                string(defaultValue: '', description: 'Package type (Optional)', name: 'packageType')
                        ]
                ),
                pipelineTriggers([])
        ]
)

try {
    buildnode(params.projNodeLabel) {
        global()
        env.SWIDPRODUCTID="Orbit_Secret_CM_Windows"
        def projName = "SecretCM"
        int version = params.vs_version ?: 2015
        // The following identify where your swidtag template file existis in your respository.
        // Once the env.SWIDFILE variable is set, Orbit will replace the tokens in your template with build specific values to generate a .swidtag file for your product.
        // This is to comply with ISO/IEC 19770-2:2015
        // The template can be found at https://github-lvs.corpzone.internalzone.com/newco/orbit-templates/blob/master/swid/regid.1995-01.com.mcafee_template.swidtag

        prebuild() {
            log.info("Testing from inside of prebuild().")

            // Set the distribution name in the build description
            String buildDescription = currentBuild.description + "\nNode: " + params.projNodeLabel + "\n${params.branch} >> ${params.sha1.substring(0, 8)}\nVS Version: ${version}"
            currentBuild.description = "${buildDescription}"

            buildProfile.addGIT([
                    project: "/newco/secret-cm.git",
                    branch : "ORPL-269",
                    server : "ssh://git@github-lvs.corpzone.internalzone.com",
            ])

            /* Uncomment for addECM
            buildProfile.addECM([
                    buildOverride: env.EPO_OVERRIDE,
                    project      : 'EPO',
                    version      : '5.2.0',
                    configType   : 'Release',
                    files        : [
                            ("Release\\naepodal.dll"): "epo\\"
                    ]
            ])
            */

            /* Uncomment this for addOrbitBuild
            Map pipelineCommon = buildProfile.addOrbitBuild([
                    solution : "Client Technology",
                    solutionVersion : "1.0.0",
                    project         : "MPT",
                    projectVersion  : "1.0.0",
                    component       : "VSCORE",
                    componentVersion: "15.7.0",
                    milestone       : "BUILD PASSED",
                    targetLocation  : "buildToRepackage\\"
            ])
            */

//            log.debug("pipelineCommon from buildProfile.addOrbitBuild([]): ${pipelineCommon}")
//            assert pipelineCommon["VERSION"] == "15.7.0": "ERROR: addOrbitBuild returned the incorrect VERSION is incorrect"

        }

        compile() {
            // Compile source code and generate required artifacts
            log.info("Testing from inside of compile().")

            // Run Bullseye and Coverity analysis in parallel to the standard build
            visualstudio([
                    version       : "${version}",
                    solutionFile  : pwd() + "\\Windows\\VS${version}.sln",
                    targets       : "RELEASE|Win32",
                    logName       : "helloWorld_windows.log",
                    vsEdition     : params.vs_edition
             ])
        }

        prepackage() {
            // Tasks prior to packaging and delivery e.g. signing files
            log.info("Testing from inside of prepackage().")

            String version_name = version >= 2017 ? '-2017' : ''
            def filesToSign = ["Windows\\Release\\SecretCMProject${version_name}.exe"]

//            signing.dualSigning([filesToSign: filesToSign])
        }

        packaging() {
            // Package artifacts for consumption or release
            log.info("Testing from inside of packaging().")

            ziputils.createZip([
                    fileName: "Windows\\Release\\output.zip",
                    input   : "Windows\\Release\\*"
            ])
        }
        delivery() {
            // Archive and upload artifacts into Artifactory
            log.info("Testing from inside of delivery().")

            buildProfile.stashForUpload([includes: 'Windows\\Release\\output.zip'])
            buildProfile.uploadToArtifactory()
            buildProfile.publishBuildInfo()
        }
    }
}
catch (err) {
    rethrow(err)
}
