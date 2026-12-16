// Over-ride `node` so that pipeline-common stays out of the way
void node(def label, def body) {
    steps.node(label, body)
}

pipeline {
  agent {
    kubernetes {
      inheritFrom 'radar-client'
    }
  }
  environment {
    GITHUB_API = "https://github.trellix.com/api/v3/repos/trellix-utilities/radar-client"
    GITHUB_CRED = credentials('git_trellix_cred')
    no_proxy="localhost,127.0.0.1,github.trellix.com"
    NO_PROXY="localhost,127.0.0.1,github.trellix.com"
  }
  stages {
    stage('Check') {
      steps {
        script {
          if (env.CHANGE_ID) {
            error "This looks like a pull request, we don't build those here!"
          }
        }
      }
    }
    stage('Checkout repo') {
      steps {
        checkout([
          $class: 'GitSCM',
          branches: [[name: 'master']],
          userRemoteConfigs: [[
            credentialsId: 'ghe_trellix_ssh',
            name: 'origin',
            refspec: '+refs/pull/*/head:refs/remotes/origin/pr/* refs/heads/*:refs/remotes/origin/*',
            url: 'git@github.trellix.com:trellix-utilities/radar-client'
          ]]
        ])
      }
    }
    stage('Download pulls') {
      steps {
        container('build-container') {
          sh 'curl -u "$GITHUB_CRED_USR:$GITHUB_CRED_PSW" "$GITHUB_API/pulls" > pulls.json'
          archiveArtifacts artifacts: 'pulls.json'
        }
      }
    }
    stage('Check pulls') {
      steps {
        container('build-container') {
          script {
            def exitCode = 1
            def pulls = readJSON file: 'pulls.json'
            int size = pulls.size()
            for (int i = 0; i < size; i++) {
              def pull = pulls[i]
              if (pull.state == 'open') {
                if (pull.base.ref != env.BRANCH_NAME) {
                  println "⚠️ The base for pull request #$pull.number '$pull.base.ref' does not match our branch '$env.BRANCH_NAME'"
                } else {
                  exitCode = sh(
                    script: "git merge-base --is-ancestor origin/$pull.base.ref origin/pr/$pull.number",
                    returnStatus: true
                  )
                  if (exitCode == 0) {
                    println "✅ Nothing to do, pull request #$pull.number is already up to date with base '$pull.base.ref'"
                  } else if (exitCode == 1) {
                    println "❌ Pull request #$pull.number is out of date with base '$pull.base.ref'"
                    sh "git reset --hard origin/pr/$pull.number > /dev/null"
                    exitCode = sh(
                      script: "git merge --no-edit origin/$pull.base.ref > /dev/null",
                      returnStatus: true
                    )
                    if (exitCode == 0) {
                      println "    ✅ Can merge $pull.number into $pull.base.ref"
                      // Send a request to update the pull request via the API
                      sh 'curl -X PUT -u "$GITHUB_CRED_USR:$GITHUB_CRED_PSW" -H "Accept: application/vnd.github.lydian-preview+json" "$GITHUB_API/pulls/' + pull.number + '/update-branch"'
                    } else if (exitCode == 1) {
                      println "    ❌ Can't merge $pull.number into $pull.base.ref"
                    } else {
                      error "Received unexpected exit code from git-merge: $exitCode"
                    }
                  } else {
                    error "Received unexpected exit code from git-merge-base: $exitCode"
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
