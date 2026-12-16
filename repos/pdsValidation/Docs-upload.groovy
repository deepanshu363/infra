#!Groovy
/**
 * This job checksout source code from pdsValidation, generates documentation using pydoc and
 * uploads the documentation to https://orbit.base.corp.mcafee.com/validation/
 */


buildProfile = new org.mcafee.orbitbuild()
env.DEBUGLEVEL=4
env.EMAIL_DL="Munichandra_Yadam@mcafee.com"
env.BUILDVERSION="1.0.0"
env.artifactory_repository_override="ORBIT_SLAVE-local"

properties([
	parameters([
		string(defaultValue: 'master', description: 'Release tag name to checkout', name: 'release_tag'),
		string(defaultValue: 'master', description: 'Branch to checkout', name: 'branch')
	])

])

buildnode('proteto_latest') {

	prebuild() {
		
		println "repo checkout stage"
		buildProfile.addGIT([
                project: "/trellix-utilities/pdsValidation",
                branch: params.branch,
                server: "ssh://git@github.trellix.com"
         ])
	}
	
	compile() {
		
		env.SWIDFILE = env.WORKSPACE + "\\docs-upload.swidtag"
		
		dir("${env.WORKSPACE}") {
		
			sh "git checkout ${release_tag}"
			sh "git branch"
			sh "rm -rf ProTeTo//test"
			sh "ls -l ProTeTo"
			sh "pip install -r ProTeTo//requirements.txt"
			sh "export PYTHONPATH=${env.WORKSPACE}/ProTeTo; pdoc ProTeTo --html -o docs"
			sh "ls -l docs/ProTeTo"
		}
	}
	
    String docsServer = 'OrbitDocumentation.beaeng.mfeeng.org'

    def srcDir = "${env.WORKSPACE}" + "/docs/ProTeTo"
    def docsWebRoot = '/home/orbit/nginx/html/'
    def DocsDestDir = docsWebRoot + "validation" + "/"
    
    try {
        dir(srcDir) {
            sshagent(['orbit_docker_ssh']) {
                def createDir = ' ssh -o StrictHostKeychecking=no ' + docsServer +
                    ' \" ' + 'rm -vfr ' + ' ' + DocsDestDir +
                    ' && mkdir -p ' + DocsDestDir +  '\" '
                sh createDir

                def uploadDocs = 'scp -o StrictHostKeyChecking=no -r ' + srcDir + '/* ' + docsServer + ':' + DocsDestDir
                sh uploadDocs
            }
        }
    } catch (e) {
        log.error('Failed to push docs to server')
        throw e
    }

 }
