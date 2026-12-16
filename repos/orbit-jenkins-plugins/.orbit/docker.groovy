def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = 'docker'
env.DEBUGLEVEL = 4
env.ARTIFACTORY_REPOSITORY_OVERRIDE = 'orbit-repo-local/orbit-jenkins-plugins/docker'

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
      utils.checkoutBuildSHA('.')
  }
  dir('.orbit') {
    orbitDocker(
      project: 'orbit-pipelines',
      distribution: 'ubuntu2404',
      image_tag: params.image_tag,
    )
  }
}
