

buildProfile = new org.mcafee.orbitbuild()
env.DEBUGLEVEL = "4"
env.ORBIT_TEST_JOB = true
env.skipECM = true
env.BUILDVERSION = "soakMain"

def emailTargets = "_23eb6c@trellix.com"
def termsList = ["JNLP4-connect", "Finished: FAILURE"]

def jobNames = [
        // More jobs to be added here as required
        "ProTeTo/Orbit_Soak_Tests/AMCoreSoak",
        //"SoakTests/JCMCoreSoak/JCMCoreSoak", //PDSBUIL-1778 Remove until test is working
        "ProTeTo/Orbit_Soak_Tests/EUASoak",
        "ProTeTo/Orbit_Soak_Tests/RemediationBOAPISoak",
        //"SoakTests/EchEndpointSoak/EchelonEndpointSoak",
        //"SoakTests/EchelonMgmtSoak/EchelonMgmtSoak",
        //"SoakTests/EchQuarantineSoak/EchelonQuarantineSoak"
]

def notifyOnLogParseMatch = { notifyEmail, searchList, buildObject = currentBuild ->
    results = []
    searchList.each{ match ->
        if(buildObject.rawBuild.log.contains(match)){
            results << match
            println "Found searchList match in LOG: " + match
        }
    }
    if(results){
        emailext(
                mimeType: 'text/html',
                replyTo: notifyEmail,
                subject: "Found Notification Match ${results}",
                to: notifyEmail,
                body: "Found Notification Match ${results} in ${env.BUILD_URL}",
                attachLog: true,
                compressLog: true
        )
    }
}

properties([
        buildDiscarder(
                logRotator(
                        artifactDaysToKeepStr: '2',
                        artifactNumToKeepStr: '',
                        daysToKeepStr: '3',
                        numToKeepStr: '10'
                )
        ),
        pipelineTriggers([
                cron('H */2 * * *')
        ])
])

buildnode('orbit_docker') {
    prebuild() {
        //Prebuild Stage
        println "inside prebuild..."

        def builds = [:]
        jobNames.each { jobName ->
            buildName = jobName.tokenize("/").last()
            builds[buildName] = {
                timeout(time: 4, unit: 'HOURS') {
                    def result = build job: jobName
                    notifyOnLogParseMatch(emailTargets, termsList, result)
                }
            }
        }
        builds.failFast = false
        parallel builds
    }
    delivery() {
        println "inside delivery..."
        println "Build Complete"
    }
}
