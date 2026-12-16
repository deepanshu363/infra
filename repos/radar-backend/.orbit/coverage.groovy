def buildProfile = new org.mcafee.orbitbuild()
def repo = 'trellix-utilities/radar-backend'
env.BUILDVERSION = '0.0.0'
env.DEBUGLEVEL = 4

/**
 * Checks out the base branch of a git repository.
 * If `pr` is `true`, then the pull request `id` will
 * be merged into the checked out branch.
 *
 * @param repo The name of the github repository
 * @param base The base branch against which the pull request has been opened
 * @param id The number of the pull request
 * @param pr Whether to checkout the pull request or the base branch
 */
def gitCheckout(String repo, String base, String id, def pr) {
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
                url: "git@github.trellix.com:$repo"
            ]
        ]
    ])
}

/**
 * Run the tests to get the coverage
 */
def runTests() {
    sh './build.sh test-image'
}

/**
 * Parses clover XML to get the total coverage value.
 *
 * @param xml The XML string to parse
 * @return The total coverage as a number
 */
@NonCPS
def getCoverage(String xml) {
    def coverage = new XmlSlurper().parseText(xml.replaceAll('^\uFEFF', ''))
    def covered = (coverage.'@lines-covered'.text() as Float) + (coverage.'@branches-covered'.text() as Float)
    def total = (coverage.'@lines-valid'.text() as Float) + (coverage.'@branches-valid'.text() as Float)
    println "DEBUG: Backend calculated Covered: ${covered}, Total: ${total} (Ratio: ${total > 0 ? (covered/total)*100 : 0}%)"
    return [covered: covered, total: total]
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
node('orbit-image-builder') {
    withCredentials([
        usernamePassword(
            credentialsId: 'git_trellix_cred',
            passwordVariable: 'GITHUB_CRED_PSW',
            usernameVariable: 'GITHUB_CRED_USR',
        )
    ]) {
        withEnv([
            "GITHUB_API=https://github.trellix.com/api/v3/repos/$repo",
            "no_proxy=localhost,127.0.0.1,github.trellix.com",
            "NO_PROXY=localhost,127.0.0.1,github.trellix.com",
        ]) {
            stage('Check') {
                if (!env.CHANGE_ID) {
                    error "Doesn't look like this build is for a pull request..."
                }
            }
            stage('Get refs') {
                sh 'curl -u "$GITHUB_CRED_USR:$GITHUB_CRED_PSW" "$GITHUB_API/pulls/$CHANGE_ID" > pr.json'
                archiveArtifacts artifacts: 'pr.json'
                pr = readJSON file: 'pr.json'
            }
            timeout(20) {
                parallel([
                    'head': {
                        stage('Head') {
                            dir('head') {
                                gitCheckout(repo, pr.base.ref, env.CHANGE_ID, true)
                                runTests()
                            }
                            archiveArtifacts artifacts: 'head/coverage.xml'
                        }
                    },
                    'base': {
                        stage('Base') {
                            dir('base') {
                                gitCheckout(repo, pr.base.ref, env.CHANGE_ID, false)
                                runTests()
                            }
                            archiveArtifacts artifacts: 'base/coverage.xml'
                        }
                    },
                ])
            }
            stage('Compare') {
                def baseXml = readFile('base/coverage.xml')
                def base = getCoverage(baseXml)
                def headXml = readFile('head/coverage.xml')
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
