// Over-ride `node` so that pipeline-common stays out of the way
void node(def label, def body) {
    steps.node(label, body)
}

/**
 * Checks out the base branch of a git repository.
 * If `pr` is `true`, then the pull request `id` will
 * be merged into the checked out branch.
 *
 * @param base The base branch against which the pull request has been opened
 * @param id The number of the pull request
 * @param pr Whether to checkout the pull request or the base branch
 */
def gitCheckout(String base, String id, def pr) {
  def refspec = '+refs/pull/' + id + '/head:refs/remotes/origin/pr '
  refspec += 'refs/heads/' + base + ':refs/remotes/origin/' + base
  def extensions = []
  if (pr) {
    extensions = [
      [
        $class: 'UserIdentity',
        email: 'noreply@trellix.com',
        name: 'Orbit'
      ],
      [
        $class: 'PreBuildMerge',
        options: [
          mergeRemote: 'remotes/origin',
          mergeTarget: 'pr'
        ]
      ]
    ]
  }
  checkout([
    $class: 'GitSCM',
    branches: [
      [name: base]
    ],
    extensions: extensions,
    userRemoteConfigs: [
      [
        credentialsId: 'ghe_trellix_ssh',
        name: 'origin',
        refspec: refspec,
        url: 'git@github.trellix.com:trellix-utilities/radar-client'
      ]
    ]
  ])
}

/**
 * Run the tests to get the coverage
 */
def runTests() {
  container('build-container') {
    sh 'yarn install --immutable --immutable-cache'
    sh 'yarn ci'
  }
}

/**
 * Parses clover XML to get the total coverage value.
 *
 * @param xml The XML string to parse
 * @return The total coverage as a number
 */
@NonCPS
def getCoverage(String xml) {
  def coverage = new XmlSlurper().parseText(xml)
  def covered = coverage.project.metrics['@coveredelements'].text() as Float
  def total = coverage.project.metrics['@elements'].text() as Float
  def value = (covered / total * 100)
  return value.round(2)
}

/**
 * Create comment to add to the pull request
 *
 * @param pr The pull request object we downloaded from github
 * @param head The coverage for the head revision
 * @param base The coverage for the base revision
 */
def createComment(def pr, def head, def base) {
  def comment = '<!-- COVERAGE -->\n\n'
  def prefix = "After merging `$pr.head.label` into `$pr.base.label` "
  if (base == head) {
    comment += ":yellow_circle: $prefix coverage has remained the same at `$base%`.\n\n"
  } else if (head > base) {
    comment += ":green_circle: $prefix coverage has increased from `$base%` to `$head%`.\n\n"
  } else {
    comment += ":red_circle: $prefix coverage has decreased from `$base%` to `$head%`.\n\n"
  }
  comment += "_:robot: Beep boop, I'm a bot. I will update this comment if more changes are pushed to this pull request._"
  writeJSON file: 'comment.json', json: [body: comment]
}

/**
 * Searches for the id of a comment made by the bot in the list
 * of comments for a pull request downloaded from github.
 *
 * @return The id of the comment or null
 */
def findComment() {
  def comments = readJSON file: 'comments.json'
  int size = comments.size()
  for (int i = 0; i < size; i++) {
    def comment = comments[i]
    if (comment.user.login == "svc-ghe-orbit-build" && comment.body.contains('<!-- COVERAGE -->')) {
      return comment.id
    }
  }
}

/**
 * The Jenkins pipeline starts here
 */
pipeline {
  agent {
    kubernetes {
      inheritFrom 'ubuntu_with_node'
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
          if (!env.CHANGE_ID) {
            error "Doesn't look like this build is for a pull request..."
          }
        }
      }
    }
    stage('Get refs') {
      steps {
        container('build-container') {
          sh 'curl -u "$GITHUB_CRED_USR:$GITHUB_CRED_PSW" "$GITHUB_API/pulls/$CHANGE_ID" > pr.json'
          archiveArtifacts artifacts: 'pr.json'
          script {
            pr = readJSON file: 'pr.json'
          }
        }
      }
    }
    stage('Parallel') {
      options {
        timeout(time: 20)
        retry(3)
      }
      parallel {
        stage('Head') {
          steps {
            dir('head') {
              gitCheckout(pr.base.ref, env.CHANGE_ID, true)
              runTests()
            }
            archiveArtifacts artifacts: 'head/coverage/**'
          }
        }
        stage('Base') {
          steps {
            dir('base') {
              gitCheckout(pr.base.ref, env.CHANGE_ID, false)
              runTests()
            }
            archiveArtifacts artifacts: 'base/coverage/**'
          }
        }
      }
    }
    stage('Compare') {
      steps {
        container('build-container') {
          script {
            def baseXml = readFile('base/coverage/clover.xml')
            def base = getCoverage(baseXml)
            def headXml = readFile('head/coverage/clover.xml')
            def head = getCoverage(headXml)
            createComment(pr, head, base)
            archiveArtifacts artifacts: 'comment.json'
            sh 'curl -u "$GITHUB_CRED_USR:$GITHUB_CRED_PSW" "$GITHUB_API/issues/$CHANGE_ID/comments" > comments.json'
            archiveArtifacts artifacts: 'comments.json'
            def id = findComment()
            if (id) {
              sh 'curl -X PATCH -d "@comment.json" -u "$GITHUB_CRED_USR:$GITHUB_CRED_PSW" "$GITHUB_API/issues/comments/' + id + '"'
            } else {
              sh 'curl -X POST -d "@comment.json" -u "$GITHUB_CRED_USR:$GITHUB_CRED_PSW" "$GITHUB_API/issues/$CHANGE_ID/comments"'
            }
          }
        }
      }
    }
  }
}
