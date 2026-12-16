def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = 'groovydocs'
env.DEBUGLEVEL = 4
env.ARTIFACTORY_REPOSITORY_OVERRIDE = 'isecg-test-appbuild-local/groovydocs'

node('ubuntu_with_gradle') {
    def branch = env.BRANCH_NAME
    prebuild {
        buildProfile.addGIT(
            instance: 'trellix',
            project: 'trellix-utilities/pipeline-common',
            branch: branch,
            target: 'pipeline-common',
        )
        buildProfile.addGIT(
            instance: 'trellix',
            project: 'trellix-utilities/orbit-documentation',
            branch: 'master',
            target: 'documentation',
        )
    }
    testing {
        if (fileExists("documentation/roles/documentation/files/html/orbit/$branch")) {
            error "File documentation/roles/documentation/files/html/orbit/$branch already exists."
        }
        if (!(branch ==~ /Pipeline-common-\d+\.\d+\.\d+/)) {
            error "Branch $branch does not match regex."
        }
    }
    compile {
        sh "mkdir documentation/roles/documentation/files/html/orbit/$branch"
        dir('pipeline-common') {
            sh "groovy .orbit/groovydoc.groovy > ../documentation/roles/documentation/files/html/orbit/$branch/index.html"
        }
        sh "cp pipeline-common/.orbit/assets/prism.* documentation/roles/documentation/files/html/orbit/$branch"
    }
    delivery {
        dir('documentation') {
            sh 'ssh-keyscan github.trellix.com >> /home/orbit/.ssh/known_hosts'
            sh 'git config --global user.email "noreply@trellix.com"'
            sh 'git config --global user.name "Orbit service account"'
            sh "git add roles/documentation/files/html/orbit/$branch"
            sh "git commit -m 'Update for orbit $branch'"
            sshagent(['ghe_trellix_ssh']) {
                sh 'git push origin HEAD:master'
            }
        }
    }
}
