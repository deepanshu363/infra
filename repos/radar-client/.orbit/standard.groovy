def buildProfile = new org.mcafee.orbitbuild()

/**
 * Orbit multi-branch pipeline job.
 * Runs unit tests and coverage.
 * Compiles production docker image and pushes it to artifactory.
 */
env.skipECM = true
env.DEBUGLEVEL = 1
env.BUILDVERSION = env.BRANCH_NAME

if (!!env.CHANGE_ID) {
  error 'Refusing to build a pull request. Use the CI job for continuous integration.'
}

node('orbit-image-builder') {
  def tag

  prebuild {
    // Run Orbit git checkout
    buildProfile.addGIT([
      project: "trellix-utilities/radar-client",
      branch: env.BRANCH_NAME,
      instance: 'trellix',
    ])
    // Download radar-uploader tool
    buildProfile.addOrbitBuild([
      project: "Radar",
      component: "Radar_Uploader",
      componentVersion: "1.0.0",
      milestone: "RELEASED TO WEB (RTW)",
      files: "build/linux/radar-uploader",
    ])
    // Make the radar-uploader executable
    sh 'chmod u+x radar-uploader'
    // Login to artifactory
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
    // The commands to execute.
    // These are just to make sure the unit tests pass
    // and to have the test and coverage data to post to radar.
    def commands = [
      'yarn install --immutable --immutable-cache',
      'yarn build',
      'yarn ci',
    ].join(';')
    // Execute the commands in a docker container that has node and yarn installed
    sh "docker run -v .:/app -w /app artifactory.trellix.com/orbit-dockerhub-remote/node:23.6-alpine /bin/sh -c '${commands}'"
  }

  prepackage {
    // Post test and coverage data to radar
    withCredentials([
      usernamePassword(
        credentialsId: 'orbit_radar_cred',
        passwordVariable: "ORBIT_TOKEN",
        usernameVariable: "USERNAME"
      )
    ]) {
      // Upload test results
      sh "./radar-uploader test" +
        " -xml=junit" +
        " -env=prd" +
        " -file=\"coverage/unit-test-results.xml\"" +
        " -arch=x64" +
        " -id=" + env.BUILD_RECORD_ID +
        " -platform=\"Linux\"" +
        " -type=\"Unit Tests\"" +
        " -token=" + env.ORBIT_TOKEN
      // Upload coverage results
      sh "./radar-uploader coverage" +
        " -xml=clover" +
        " -env=prd" +
        " -file=\"coverage/clover.xml\"" +
        " -id=" + env.BUILD_RECORD_ID +
        " -tool=Jest -version=24" +
        " -type=\"Unit Tests\"" +
        " -mincov=50" + // Minimum clover coverage percentage allowed
        " -token=" + env.ORBIT_TOKEN
    }
  }

  packaging {
    // Set all required environment variables
    def job = env.JOB_NAME.split('/')
    def product = job[0]
    def component = job[1]
    def version = sh(
      script: 'node -p -e "require(\'./package.json\').version"',
      returnStdout: true,
    ).trim()

    // Create node env build variables in .env
    sh "grep VITE_ .env | grep -v VITE_APP_VERSION > .env.tmp"
    sh "echo VITE_APP_PRODUCT=${product} >> .env.tmp"
    sh "echo VITE_APP_VERSION=${version} >> .env.tmp"
    sh "echo VITE_APP_COMPONENT=${component} >> .env.tmp"
    sh "echo VITE_APP_COMPONENT_VERSION=${env.BUILDVERSION} >> .env.tmp"
    sh "echo VITE_APP_BRANCH=${env.BRANCH_NAME} >> .env.tmp"
    sh "echo VITE_APP_BUILD_NUMBER=${env.ORBIT_BUILD_NUMBER} >> .env.tmp"
    sh 'mv .env.tmp .env'

    // Create the package
    tag = "artifactory.trellix.com/orbit-docker-local/radar/client:${version}.${env.ORBIT_BUILD_NUMBER}"
    sh "docker build -t $tag ."
  }

  delivery {
    sh "docker push $tag"
  }
}
