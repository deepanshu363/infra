def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = 'documentation'
env.ARTIFACTORY_REPOSITORY_OVERRIDE = 'isecg-test-appbuild-local/documentation'

// Allow user to over-ride the log level and force overwrite
properties([parameters([
    string(defaultValue: "1", name: "DEBUGLEVEL"),
    booleanParam(defaultValue: false, name: "FORCE"),
])])

node('orbit-image-builder') {
    def branch = env.BRANCH_NAME
    def version = '0.0.0.' + env.ORBIT_BUILD_NUMBER_ONLY
    prebuild {
        buildProfile.checkoutBuildSHA('backend')
        buildProfile.addGIT(
            instance: 'trellix',
            project: 'trellix-utilities/orbit-documentation',
            branch: 'master',
            target: 'documentation',
        )
    }
    testing {
        if (branch ==~ /\d+\.\d+\.\d+/) {
            if (!params.FORCE && fileExists("documentation/roles/documentation/files/html/radar/$branch")) {
                error("Folder '$branch' already exists in documentation. Use the 'FORCE' parameter to overwrite.")
            }
            version = branch
        } else if (!params.FORCE && branch != 'development') {
            error("Branch '$branch' does not match the semantic versioning pattern 'x.x.x'.")
        }
    }
    compile {
        dir('backend') {
            // Patch the assembly version
            utils.searchAndReplace(
                fileToReplace: 'RadarBackend\\RadarBackend.csproj',
                input: ['0.0.0.0': version],
                encoding: 'UTF-8',
            )
            // Create the docker image and artifacts
            sh "./build.sh documentation"
            archiveArtifacts(artifacts: 'api.json')
        }
    }
    delivery {
        // The generated swagger spec is missing the base url. We need to patch
        // it ourselves before commiting the file to the documentation repo.
        def swaggerSpec = readJSON(file: 'backend/api.json')
        swaggerSpec['servers'] = [
            [
                url: 'https://radar.orbit.corp.entsec.com:8080/v1/',
                description: 'Radar production server',
            ]
        ]
        swaggerSpec['info'] = [
            title: 'RadarBackend',
            version: version,
        ]
        writeJSON(file: 'backend/api.json', json: swaggerSpec)
        sh "mkdir -p documentation/roles/documentation/files/html/radar/$branch"
        sh "mv backend/api.json documentation/roles/documentation/files/html/radar/$branch"
        dir('documentation') {
            sh 'ssh-keyscan github.trellix.com >> /home/orbit/.ssh/known_hosts'
            sh 'git config --global user.email "noreply@trellix.com"'
            sh 'git config --global user.name "Orbit service account"'
            sh "git add roles/documentation/files/html/radar/$branch"
            sh "git commit -m 'Update for radar $branch'"
            sshagent(['ghe_trellix_ssh']) {
                sh 'git push origin HEAD:master'
            }
        }
    }
}
