#!Groovy
/**
 * Build Orbit Jenkins Docker Image and Push to Artifactory
 * ---------------------------------------------------------
 */

buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "1.0.0"
env.DEBUGLEVEL = '4'
env.EMAIL_ONLY_ON_FAILURE = 'true'
env.EMAIL_DL = "_19ad99@trellix.com"
properties([
    buildDiscarder(
        logRotator(
            artifactDaysToKeepStr: '5',
            artifactNumToKeepStr: '5',
            daysToKeepStr: '20',
            numToKeepStr: '20'
        )
    ),
    [$class         : 'RebuildSettings',
     autoRebuild    : false,
     rebuildDisabled: false
    ],
    [$class: 'JobRestrictionProperty'],
    parameters([
        string(
            defaultValue: '',
            description: 'Project name (optional), defaults to product name',
            name: 'project'
        ),
        booleanParam(
	    defaultValue: false, 
            description: 'Skip tagging and pushing tag name as latest (for use on master branch)', 
            name: 'SkipLatestTag'
        ),
        string(
            defaultValue: '',
            description: "tag name for image (optional)",
            name: 'image_tag'
        ),
        string(
            defaultValue: '',
            description: 'distribution type e.g.  alma_linux, amazon_linux2023',
            name: 'distribution'
        ),
        choice(
            choices: 'linux-centos9x64-orbit-image-builder\nlinux-RHELS9x64-orbit-image-builder\nlinux-SLES15sp4-orbit-image-builder\nlinux-SLES12sp4-orbit-image-builder\nlinuxarm-al2023x64-orbit-image-builder\nlinuxarm-rh9x64-orbit-image-builder',
            description: 'Project Build Node Label',
            name: 'projNodeLabel'
        ),
    ]),
    pipelineTriggers([])
])
env.BUILDVERSION = params.distribution
assert !(utils.isNullOrEmptyString(params.distribution)) // Distribution is a required param.

node(params.projNodeLabel) {
    global()
    env.ORBIT_JOB_TYPE = 'BuildAndPackage'
    env.packageType = params.distribution ?: ""
    def imageTag = params.image_tag
    // This section required to initialiaze with Radar and create the BOM required for recording the build.
    prebuild() {
        // Checkout your source-code where your Dockerfiles exist.
        // Must be in the format of:
        //   distribution_1
        //      Dockerfile
        //      Any Other files required
        //   distribution_x
        //      Dockerfile
        //      Any Other files required
        //   Jenkinsfile
        buildProfile.addGIT([
            project: "PRODUCT_REPO", // e.g. trellix-utilities/orbit-docker
            branch: env.BRANCH_NAME,
            instance: "trellix",
        ])
        // Copy common files - if you have config files you want to include in your image, you can use the following example.
        // sh "mkdir -p ${params.distribution}/config"
        // sh "cp -R __common__/. ${params.distribution}/config"

    }

    withEnv(['DOCKER_BUILDKIT=1']) {
        /**
        This library call uses the orbit library orbitDocker() to execute the following stages:
        1. Build docker image
        2. Test docker image
        3. Publish docker image
        */
        orbitDocker([
            project: params.project,
            distribution: params.distribution,
            image_tag: imageTag,
        ])
    }
}
