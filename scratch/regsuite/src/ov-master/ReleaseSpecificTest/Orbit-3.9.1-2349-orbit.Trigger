buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "orbit.triggerbuild"
env.EMAILONLYONFAILURE = 'true'
env.ORBIT_TEST_JOB = 'true'
env.skipECM = true
env.ORBIT_JOB_TYPE = "default"

properties([
        parameters([
                string(
                        defaultValue: 'mlos3_latest',
                        description: 'Build Node Label',
                        name: 'buildNodeLabel'
                ),
                choice(
                        choices: ['4', '3', '2', '1', '0'].join("\n"),
                        description: 'Debug Level',
                        name: 'debuglevel'
                ),
                booleanParam(
                        defaultValue: true,
                        description: 'Do you want to wait for the job',
                        name: 'wait'
                ),
                string(
                        defaultValue: "",
                        description: "Optional Parameter for GUID dont put any value here",
                        name: "orbitGUID"
                )
        ])
])
env.DEBUGLEVEL = params.debuglevel



buildnode(params.buildNodeLabel) {
    prebuild(){
        sh 'env'
        println "Getting files from artifactory"
        buildProfile.addArtifactory([
                files : ["McAfee-MacInstaller-3.3-700.dmg", "DynamicBranding.pkg"],
                root : "isecg-test-appbuild-local/epoExtSigning/"                
        ])        
        log.info("Debugging: Directroy Content after downloading from artifactory")
        if(isUnix()){
            sh 'pwd'
            sh 'ls'
        } else {
            bat 'dir'
        }
        log.info("Copying DynamicBranding.pkg")
        dir("${env.WORKSPACE}/files/toNotarize") {
            utils.silentCmdWithStatus("cp ${env.WORKSPACE}/DynamicBranding.pkg ./")
            sh 'pwd'
            sh 'ls'
        }        
        
    }
    buildProfile.skipStage("Compile")
    prepackage() {
        log.info("Inside prepackage") 
         orbit.triggerBuild(
            "ProTeTo",
            "GeneralTesting",
            "BasicAnyNodeTest",
            null,
            [
               buildNodeLabel : "mlos3_latest"
            ],
            params.wait
        )
    }
    delivery() {
        println "Inside delivery"         
        // Archiving dmg and pkg file for testing purpose        
}
}
