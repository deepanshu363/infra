// Over-ride `node` so that pipeline-common stays out of the way
void node(def label, def body) {
    steps.node(label, body)
}

pipeline {
  agent {
    kubernetes {
      inheritFrom 'ubuntu_with_node'
    }
  }
  stages {
    stage('Install') {
      steps {
        container('build-container') {
          sh 'yarn install --immutable --immutable-cache'
        }
      }
    }
    stage('Parallel') {
      options {
        timeout(time: 20)
        retry(3)
      }
      parallel {
        stage('Build') {
          steps {
            container('build-container') {
              sh 'yarn build'
            }
          }
        }
        stage('Test') {
          steps {
            container('build-container') {
              sh 'yarn ci'
            }
          }
        }
      }
    }
  }
}
