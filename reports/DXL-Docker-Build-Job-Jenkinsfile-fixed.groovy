#!Groovy
import com.mcafee.orbit.Utils.StringUtils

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
            defaultValue: 'Debian',
            description: 'REQUIRED: distribution type (e.g., Debian, Ubuntu, SLOS, etc)',
            name: 'distribution'
        ),
        string(
            defaultValue: 'latest',
            description: 'REQUIRED: tag to specify for the image',
            name: 'image_tag'
        ),
        choice(
            choices: 'linux-centos9x64-orbit-image-builder\nlinux-centos7x64-orbit-image-builder\nlinux-RHELS9x64-orbit-image-builder\nlinux-SLES15sp4-orbit-image-builder\nlinux-SLES12sp4-orbit-image-builder\nlinuxarm-al2023x64-orbit-image-builder\nlinuxarm-rh9x64-orbit-image-builder',
            description: 'Project Build Node Label',
            name: 'projNodeLabel'
        ),
    ]),
    pipelineTriggers([])
])

env.BUILDVERSION = params.distribution

buildnode(params.projNodeLabel) {
    global()
    env.ORBIT_JOB_TYPE = 'BuildAndPackage'

    if (!params.distribution || !params.image_tag) {
        error "BUILD FAILED: Both 'distribution' and 'image_tag' parameters must be provided."
    }

    def projectName  = 'dxl'
    def distribution = params.distribution
    def imageTag     = params.image_tag
    def registry     = 'artifactory.trellix.com'
    def dockerName   = "${registry}/orbit-docker-local/${projectName}/${distribution.toLowerCase()}:${imageTag}"

    prebuild() {
        buildProfile.addGIT([
            project : "trellix-products/dxl-messaging-dxl-tools",
            branch  : env.BRANCH_NAME,
            instance: "trellix",
        ])
    }

    withCredentials([
        usernamePassword(
            credentialsId   : 'artifactory_trellix_cred',
            usernameVariable: 'ARTIFACTORY_USERNAME',
            passwordVariable: 'ARTIFACTORY_PASSWORD',
        )
    ]) {
        sh '''
            set +x
            echo "$ARTIFACTORY_PASSWORD" | docker login -u "$ARTIFACTORY_USERNAME" --password-stdin artifactory.trellix.com
        '''

        try {
            stage('DockerBuild') {
                withEnv(['DOCKER_BUILDKIT=0']) {
                    execute("docker build -f Dockerfiles/${distribution}/Dockerfile -t ${dockerName} .")
                }
            }

            stage('DockerTest') {
                def container_name = "test_container_" + StringUtils.getPaddedRandomNumber()

                try {
                    sh(
                        script: "docker run -d --name ${container_name} --entrypoint tail ${dockerName} -f /dev/null",
                        returnStdout: true
                    )
                    log.info("Started dormant docker container ${container_name}")

                    execute("docker exec ${container_name} /bin/echo OKAY", "Docker exec failed")
                    execute("docker top ${container_name}", "Docker top failed")
                } catch (Throwable e) {
                    log.error(e.getMessage())
                    currentBuild.result = 'FAILURE'
                    throw e
                } finally {
                    execute("docker stop ${container_name} || true", "Docker stop failed")
                    execute("docker rm ${container_name} || true", "Docker rm failed")
                }
            }

            stage('DockerPublish') {
                withEnv(['DOCKER_CONTENT_TRUST=0', 'DOCKER_BUILDKIT=0']) {
                    sh "docker push ${dockerName}"
                }

                try {
                    log.info("Docker prune ${distribution}")
                    execute('docker image prune -f')
                } catch (Throwable e) {
                    log.error('Docker prune error')
                    log.error(e.getMessage())
                }
            }
        } finally {
            sh "docker logout ${registry} || true"
        }
    }
}
