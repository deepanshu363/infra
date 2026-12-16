def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = env.BRANCH_NAME
if (!(env.BUILDVERSION ==~ /\d+\.\d+\.\d+/)) {
    log.warn('Branch name does not match expected version pattern: using 0.0.0 instead.')
    env.BUILDVERSION = '0.0.0'
}

// Allow user to over-ride the log level
properties([parameters([string(defaultValue: "3", name: "DEBUGLEVEL")])])

buildnode('orbit-image-builder') {
    def version = env.BUILDVERSION + '.' + env.ORBIT_BUILD_NUMBER_ONLY
    def image = "artifactory.trellix.com/orbit-docker-local/radar/backend:$version"
    prebuild {
        // Checkout source code
        checkout scm
        // Patch the assembly version
        utils.searchAndReplace(
            fileToReplace: 'RadarBackend\\RadarBackend.csproj',
            input: ['0.0.0.0': version],
            encoding: 'UTF-8',
        )
        // Download `radar-uploader` tool.
        buildProfile.addOrbitBuild(
            project: "Radar",
            component: "Radar_Uploader",
            componentVersion: "1.0.0",
            milestone: "RELEASED TO WEB (RTW)",
            files: "build/linux/radar-uploader",
        )
        // docker login
        withCredentials([
            usernamePassword(
                credentialsId: 'artifactory_trellix_cred',
                usernameVariable: 'ARTIFACTORY_USERNAME',
                passwordVariable: 'ARTIFACTORY_PASSWORD',
            )
        ]) {
            sh 'echo "$ARTIFACTORY_PASSWORD" | docker login -u "$ARTIFACTORY_USERNAME" --password-stdin artifactory.trellix.com'
        }
    }
    compile {
        // Create the docker image and artifacts
        sh "./build.sh $image"
        archiveArtifacts(artifacts: '*.xml')
        archiveArtifacts(artifacts: 'api.json')
    }
    prepackage {
        // Upload results to radar
        withCredentials([
            usernamePassword(
                credentialsId: 'orbit_radar_cred',
                passwordVariable: "ORBIT_TOKEN",
                usernameVariable: "USERNAME",
            )
        ]) {
            // Make the uploader binary executable
            sh 'chmod u+x radar-uploader'
            // Upload test results
            sh "./radar-uploader test" +
                " -xml=junit" +
                " -env=prd" +
                " -file=\"TestResults.xml\"" +
                " -arch=x64" +
                " -id=" + env.BUILD_RECORD_ID +
                " -platform=\"Linux\"" +
                " -type=\"Unit Tests\"" +
                " -token=" + env.ORBIT_TOKEN
            // Upload coverage results
            sh "./radar-uploader coverage" +
                " -xml=cobertura" +
                " -env=prd" +
                " -file=\"coverage.xml\"" +
                " -id=" + env.BUILD_RECORD_ID +
                " -tool=OpenCover -version=9.0.1" +
                " -type=\"Unit Tests\"" +
                " -mincov=1" + // Minimum coverage percentage allowed
                " -token=" + env.ORBIT_TOKEN
        }
    }
    delivery {
        sh "docker push $image"
    }
}
