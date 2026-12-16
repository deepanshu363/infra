def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = 'docker'
env.DEBUGLEVEL = 4
env.ARTIFACTORY_REPOSITORY_OVERRIDE = 'isecg-test-appbuild-local/pipeline-common'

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
    buildProfile.addGIT(
      project: 'trellix-utilities/pipeline-common',
      branch : env.BRANCH_NAME,
      instance: 'trellix',
    )
  }
  dir('.orbit') {
    orbitDocker(
      project: 'pipeline-common',
      distribution: 'ubuntu2204',
      image_tag: params.image_tag,
    )
  }
}
