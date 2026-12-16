import java.nio.charset.StandardCharsets;

/**
 * This pipeline is used to upload the console log file from a build to Artifactory.
 */
properties([
    buildDiscarder(
        logRotator(
            artifactDaysToKeepStr: '1',
            artifactNumToKeepStr: '1',
            daysToKeepStr: '2',
            numToKeepStr: '30',
        )
    ),
    parameters([
        string(
            name: 'ArtifactoryUrl',
            description: 'The artifactory location to upload the file',
            defaultValue: '',
        ),
        string(
            name: 'BuildUrl',
            description: 'The URL of the build to get the console log for',
            defaultValue: '',
        ),
        string(
            name: 'CredentialId',
            description: 'The credential to use for the upload to artifactory',
            defaultValue: '',
        ),
    ]),
])

@NonCPS
def sanitizeLogText(def text) {
    def creds = com.cloudbees.plugins.credentials.CredentialsProvider.lookupCredentials(
        com.cloudbees.plugins.credentials.Credentials.class
    )
    for (def c in creds) {
        if (c.properties.password && c.password != null && c.password.toString() != '') {
            text = text.replace(c.password.toString(), '[REDACTED]')
        }
        if (c.properties.passphrase && c.passphrase != null && c.passphrase.toString() != '') {
            text = text.replace(c.passphrase.toString(), '[REDACTED]')
        }
        if (c.properties.secret && c.secret != null && c.secret.toString() != '') {
            text = text.replace(c.secret.toString(), '[REDACTED]')
        }
        if (c.properties.secretBytes && c.secretBytes != null && c.secretBytes.toString() != '') {
            text = text.replace(new String(c.secretBytes.getPlainData(), StandardCharsets.UTF_8), '[REDACTED]')
        }
        if (c.properties.privateKeySource && c.privateKeySource != null && c.privateKeySource.toString() != '') {
            text = text.replace(c.getPrivateKey().toString(), '[REDACTED]')
        }
        if (c.properties.apiToken && c.apiToken != null && c.apiToken.toString() != '') {
            text = text.replace(c.apiToken.toString(), '[REDACTED]')
        }
        if (c.properties.token && c.token != null && c.token.toString() != '') {
            text = text.replace(c.token.toString(), '[REDACTED]')
        }
        if (c.properties.subscriptionId && c.subscriptionId != null && c.subscriptionId.toString() != '') {
            text = text.replace(c.subscriptionId.toString(), '[REDACTED]')
        }
        if (c.properties.clientSecret && c.clientSecret != null && c.clientSecret.toString() != '') {
            text = text.replace(c.clientSecret.toString(), '[REDACTED]')
        }
        if (c.properties.plainClientSecret && c.plainClientSecret != null && c.plainClientSecret.toString() != '') {
            text = text.replace(c.plainClientSecret.toString(), '[REDACTED]')
        }
    }
    return text
}

@NonCPS
def getBuild(def buildPath, def buildNumber) {
    println "Loading job from '$buildPath'..."
    def job = Jenkins.instance.getItemByFullName(buildPath)
    if (!job) {
        throw new RuntimeException("Unable to find job at '$buildPath'")
    }
    println "Loading build '$buildNumber' from '$buildPath'..."
    def build = job.getBuild(buildNumber)
    if (!build) {
        throw new RuntimeException("Unable to find build '$buildNumber' at '$buildPath'")
    }
    return build
}

@NonCPS
def isBuildComplete(def buildPath, def buildNumber) {
    getBuild(buildPath, buildNumber).result.isCompleteBuild()
}

@NonCPS
def getBuildLog(def buildPath, def buildNumber) {
    def build = getBuild(buildPath, buildNumber)
    def stream = new StringWriter()
    build.logText.writeLogTo(0, stream)
    return stream.toString()
}

println 'Checking for empty parameters...'
assert params.ArtifactoryUrl : "Required parameter 'ArtifactoryUrl' is empty."
assert params.BuildUrl : "Required parameter 'BuildUrl' is empty."

env.DEBUGLEVEL = 3

steps.node('orbit_cm') {
    container('build-container') {
        global()

        println 'Validating build URL parameter...'
        if (!params.BuildUrl.startsWith(env.JENKINS_URL)) {
            throw new RuntimeException(
                "BuildUrl parameter must start with '$env.JENKINS_URL', " +
                "but instead we received '$params.BuildUrl'."
            )
        }

        println 'Parsing job URL into parts...'
        def parts = (params.BuildUrl - env.JENKINS_URL).tokenize('/')
        def buildNumber = parts.last()
        def buildPath = []
        for (def i=1; i<parts.size(); i+=2) {
            buildPath += parts[i]
        }
        buildPath = buildPath.join('/')

        println 'Checking the result of parent build...'
        def retries = 5
        def isComplete = isBuildComplete(buildPath, buildNumber)
        while (retries-- && !isComplete) {
            def minutes = 5 - retries
            println "Parent build not complete, sleeping for $minutes minutes..."
            sleep(time: minutes, unit: 'MINUTES')
            println 'Retrying...'
            isComplete = isBuildComplete(buildPath, buildNumber)
        }
        if (!retries) {
            throw new RuntimeException("The build '$buildNumber' at '$buildPath' has not completed.")
        }

        println 'Writing the console log text to a local file...'
        def log = getBuildLog(buildPath, buildNumber)

        println 'Remove any passwords from the console log before uploading...'
        log = sanitizeLogText(log)

        println 'Uploading the log to artifactory...'
        retry(5) {
            try {
                request.put(
                    url: params.ArtifactoryUrl,
                    user: params.CredentialId,
                    data: log,
                )
            } catch (Throwable e) {
                println 'Failed to upload the console log to artifactory...'
                println e
                sleep(time: 5, unit: 'MINUTES')
                println 'Retrying...'
                throw new Exception('Failed to upload the console log to artifactory.')
            }
        }
    }
}
