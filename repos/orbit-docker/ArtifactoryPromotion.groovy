#!Groovy

env.BUILDVERSION = "1.0.0"
env.DEBUGLEVEL = '4'
env.EMAIL_ONLY_ON_FAILURE = 'true'
env.EMAIL_DL = "_19ad99@McAfee.com"
properties([
	parameters([
		string(defaultValue: 'artifactory.trellix.com/orbit-docker-local', description: 'Destination (optional), defaults to artifactory.trellix.com/orbit-docker-local', name: 'destination'),
		string(defaultValue: 'orbit-slave', description: 'Project name (optional), defaults to orbit-slave', name: 'project'),
		string(defaultValue: '', description: 'distribution type e.g. centos7, mlos3, mlos2, debian', name: 'distribution'),
		string(defaultValue: '', description: 'tag name for image', name: 'image_tag'),
		string(defaultValue: 'linux-centos7x64-orbit-image-builder', description: 'Project Build Node Label', name: 'projNodeLabel')
	]),
])

buildnode(params.projNodeLabel) {
    String artifactory_repo = "${params.destination}/${params.project}/${params.distribution}:"
    sh """
      docker pull ${artifactory_repo}${params.image_tag}
      docker tag ${artifactory_repo}${params.image_tag} ${artifactory_repo}latest
      docker push ${artifactory_repo}latest
    """
}

