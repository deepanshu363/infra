#!Groovy
def buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "linux"
env.DEBUGLEVEL = 4
env.CAUSECHAIN_ENABLED = "false"
env.skipECM = true
//env.ARTIFACTORY_REPOSITORY_OVERRIDE="ORBIT_TEST-local/linux"

library(
    identifier: 'orbit-tester@master-MM',
    retriever: modernSCM([
        $class: 'GitSCMSource',
        remote: 'git@github.trellix.com:trellix-utilities/orbit-tester.git',
        credentialsId: 'ghe_trellix_ssh',
    ])
)

properties([
    pipelineTriggers([
        cron('H/20 * * * *'),
    ]),
    buildDiscarder(
        logRotator(
            artifactDaysToKeepStr: '2',
            artifactNumToKeepStr: '',
            daysToKeepStr: '3',
            numToKeepStr: '30',
        )
    ),
    parameters([
        string(
            defaultValue: "mlos3_latest",
            description: "Project Build Node Label",
            name: "projNodeLabel",
        )
    ])
])

node(params.projNodeLabel) {
    // Create new test using context & currentBuild objects 
    def test = tester("linux", this, currentBuild, buildProfile)
        
    stage("initial-tests") {
        // Set the build record id in the test
        println "Debugging: Executing initial_test"
        test.setBuildRecordId(env.BUILD_RECORD_ID)
        test.run("initial_test")
    }

    prebuild() {
        buildProfile.addGIT([
                instance : "trellix",
                project: "/trellix-utilities/secret-cm.git",
                branch : "master",
        ])

        buildProfile.addECM([
                project      : "EPO",
                version      : "5.2.0",
                configType   : "Release",
                files        : [("\\Release\\naepodal.dll"): "epo\\"]
        ])

        buildProfile.addOrbitBuild([
                project          : "TEST RESOURCES",
                component        : "COMPONENT_1",
                componentVersion : "1.0.0",
                files            : "component-1.txt",
                milestone        : "RELEASED TO POINT-PRODUCTS (RTP)",
                useExactMilestone: "true"
        ])

        buildProfile.addArtifactory([
                files: ["MDCC_5.3.1.zip"],
                root : "isecg-test-appbuild-local/epoExtSigning/",
        ])

        test.run("prebuild_test")
    }

    compile() {
        String buildCommand = "make -C Linux"
        Closure preBuildClosure = {
            return {
                log.info("Testing from inside of preBuildClosure.")
                sh "env"
            }
        }
        String filesToBackup = "bullseye.cov"

        simpleworkflow([
                buildCommand : buildCommand,
                filesToBackup: filesToBackup,
                buildLog     : "helloWorld_linux.log"
        ], preBuildClosure)

        buildKPIs([
                buildCommand:"echo Hello World!",
                buildLog:"buildKPI_build.log"
        ])

        test.run("compile_test")
    }

    prepackage() {
        test.run("prepackage_test")
    }

    packaging() {
        ziputils.createZip([
                fileName: "Linux/output.zip",
                input   : "Linux/main"
        ])
        // Stash a small file for upload
        writeFile file: "test.txt", text: "Test file"
        buildProfile.stashForUpload([includes: "test.txt"])
        test.run("packaging_test")
    }

    delivery() {
        buildProfile.uploadToArtifactory()
        buildProfile.publishBuildInfo()
        test.run("delivery_test")
    }

    stage("final-tests") {
        test.run("final_test")
        test.printResult()
    }
}

/* Execute different types of signing, it is going to fail if any signing fails as
   it is being handled internally from signing methods*/
def executeSigning(){
    def filesToSign = ["MDCC_5.3.1.zip"]
    signing.ePoExtSignAFile([files: filesToSign])
}
