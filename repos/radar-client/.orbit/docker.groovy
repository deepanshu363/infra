def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = env.BRANCH_NAME
env.DEBUGLEVEL = 4
env.ARTIFACTORY_REPOSITORY_OVERRIDE = 'RADAR_CLIENT-local/Radar_Client_docker_image'

properties([
  parameters([
    string(
      defaultValue: '',
      description: 'tag name for image (optional), defaults to branch_name.build_number',
      name: 'image_tag',
    ),
  ])
])

node('orbit_image_builder') {
  prebuild {
    withCredentials([
        usernamePassword(
            credentialsId: 'artifactory_trellix_cred',
            usernameVariable: 'ARTIFACTORY_USERNAME',
            passwordVariable: 'ARTIFACTORY_PASSWORD',
        )
    ]) {
        sh 'echo "$ARTIFACTORY_PASSWORD" | docker login -u "$ARTIFACTORY_USERNAME" --password-stdin artifactory.trellix.com'
    }
    buildProfile.addGIT(
      project: 'trellix-utilities/radar-client',
      branch : env.BRANCH_NAME,
      instance: 'trellix',
    )
  }
  dir('.orbit') {
    orbitDocker(
      project: 'radar-client',
      distribution: 'ubuntu2204',
      image_tag: params.image_tag,
    )
  }
}
