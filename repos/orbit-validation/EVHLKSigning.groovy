buildProfile = new org.mcafee.orbitbuild()
env.ORBIT_JOB_TYPE = "Build"
env.skipECM = true

properties([

        parameters([
                choice(
                        choices: ['EV', 'HLK'].join("\n"),
                        description: '*Required* Signing Method: EV supports: .cab, .exe and .sys . HLK supports .hlkx and .hckx',
                        name: 'signMethod'),
                choice(
                        choices: ['ORBIT', 'ECM', 'CUSTOM'].join("\n"),
                        description: '*Required* Project Type',
                        name: 'projectType'),
                string(
                        defaultValue: '',
                        description: '*Required* Project Name, eg. MA. Make sure you create directory with same name in artifactory HLKEVSIGNING-local/unsigned/.',
                        name: 'projectName'),
                string(
                        defaultValue: '',
                        description: '*Required* Project Version, eg. 6.0.0. Make sure you create directory with same name in artifactory HLKEVSIGNING-local/unsigned/projectName/.',
                        name: 'projectVersion'),
                string(
                        defaultValue: '',
                        description: '*Required* Comma separated file name(s) which need to be signed(case-sensitive), eg. "file1.hlkx,file2.hckx OR file1.cab,file2.exe',
                        name: 'files'),
                string(
                        defaultValue: '',
                        description: '*Required* Email DL to get signing job updates',
                        name: 'emailDL'),
        ]),
])
List filesToSign = []
List filesList = []

assert !utils.isNullOrEmptyString(params.projectName): utils.getErrorMessage("SIGNING JOB ERROR :projectName is null/empty")
assert !utils.isNullOrEmptyString(params.projectVersion): utils.getErrorMessage("SIGNING JOB ERROR :projectVersion is null/empty")
assert !utils.isNullOrEmptyString(params.files): utils.getErrorMessage("SIGNING JOB ERROR :files is null/empty")
assert !utils.isNullOrEmptyString(params.emailDL): utils.getErrorMessage("SIGNING JOB ERROR :emailDL is null/empty")
env.BUILDVERSION = params.projectName


    buildnode("w2k16_latest") {
        env.EMAIL_DL = params.emailDL
        
        String projectName = params.projectName
        String projectVersion = params.projectVersion
        String buildJobType = params.projectType.toLowerCase()
        String signMethod = params.signMethod.toLowerCase()
        filesToSign = params.files.tokenize(',')
        String fileName = ""
        String artifactoryFullPath = "HLKEVSIGNING-local/unsigned/${projectName}/${projectVersion}/"

        prebuild() {
            try {
                utils.silentCmdWithStatus("mkdir unsignedFiles")
                utils.silentCmdWithStatus("mkdir signedFiles")
                //Validate file extension
                filesList = this.validateFileName(filesToSign)

                //Get the required files from artifactory
                buildProfile.addArtifactory([
                        files : filesToSign,
                        root  : "${artifactoryFullPath}",
                        target: "unsignedFiles"
                ])

                for (int i = 0; i < filesList.size(); i++) {
                    fileName = filesList[i]

                    stage("Signing: File-${i + 1}") {
                        String signLogFile = "sign_" + Math.abs(new Random().nextInt() % 1000) + 1 + ".log"
                        //Execute the Signing command
                        int sleepTime = 0
                    
                            dir("unsignedFiles") {
                                retry(5) {
                                    log.info("Sleeping for ${sleepTime} minutes before executing the signing command")
                                    sleep(sleepTime * 60)
                                    sleepTime = 2
                                    if (signMethod == "hlk") {
                                       signing.HLKSign([files: ["${fileName}"]])
                                    } else {
                                        signing.EVSign([files: ["${fileName}"]])
                                    }

                                   
                                }
                            }
                        

                    }
                }
                utils.silentCmdWithStatus("xcopy /y ${env.WORKSPACE}\\unsignedFiles\\** ${env.WORKSPACE}\\signedFiles")
                log.info("Adding build signing information to Radar for EVHLKSigning Job")
                radar.addBuildSigningInRadar([
                    buildRecordID: "${env.BUILD_RECORD_ID}",
                    CertificateIdentity: "ev_hlk_cert_hash",
                    Tool: "EVHLKSigning",
                    Status: "Success",
                    FileName: "${fileName}",
                ])
            } catch (err) {
                //Send failed status to user
                this.sendEmailUpdate([
                        attachLog : true,
                        file      : "${fileName}",
                        errMessage: "${err}",
                        subject   : "Signing job failed",
                        message   : "Signing job has failed for file \"${fileName}\" due to an unexpected issue."
                ])
                log.info("Adding build signing information to Radar for EVHLKSigning Job")
                radar.addBuildSigningInRadar([
                    buildRecordID: "${env.BUILD_RECORD_ID}",
                    CertificateIdentity: "ev_hlk_cert_hash",
                    Tool: "EVHLKSigning",
                    Status: "Failure",
                    FileName: "${fileName}",
                ])
                rethrow(err)
            }
        }

        //deliver all the files in the artifactory repository
        delivery() {
            def splitJobName = utils.splitJenkinsJobName(env.JOB_NAME)
            String componentName = splitJobName.component
            Boolean testJob = env.ORBIT_TEST_JOB?.toBoolean() ?: false
            String repositoryRelPath = componentName.toUpperCase() + "-local" + "/" + componentName + "_" + env.BUILDVERSION + "/b" + env.ORBIT_BUILD_NUMBER + "/"
            if (env.ORBIT_BUILD_ENV?.toUpperCase() != "PROD" || testJob) {
                repositoryRelPath = "isecg-test-appbuild-local" + "/" + componentName + "_" + env.BUILDVERSION + "/b" + env.ORBIT_BUILD_NUMBER + "/"
            }
            artifactoryPath = "https://artifactory-lvs.corpzone.internalzone.com/artifactory/${repositoryRelPath}"

            dir("signedFiles") {
                buildProfile.stashForUpload([includes: '**'])
            }
            buildProfile.uploadToArtifactory()
            buildProfile.publishBuildInfo()

            this.sendEmailUpdate([
                    attachLog: true,
                    file     : "${params.files}",
                    subject  : "Signing Successful for file ${params.files}",
                    message  : "Signing complete for file \"${params.files}\"",
                    repoPath : artifactoryPath
            ])
        }
    }



void sendEmailUpdate(Map args) {
    boolean attachLogValue = args.attachLog.toBoolean()
    emailext attachLog: attachLogValue,
            body: """
            UPDATE ON SIGNING JOB for file ${args.file}.
        Message : ${args.message}
        Error Message : ${args.errMessage}                   
        ORBIT BUILD NUMBER : ${env.BUILD_DISPLAY_NAME}
        JOB_NAME : ${env.JOB_NAME}
        JOB_URL : ${env.JOB_URL}    
        BUILD URL : ${env.BUILD_URL}
        ARTIFCATORY PATH FOR ARTIFACTS : ${args.repoPath}
        """,
            recipientProviders: [[$class: 'CulpritsRecipientProvider']],
            replyTo: 'orbit.core.team@mcafee.com',
            subject: "${args.subject}",
            mimeType: 'text/plain',
            to: "${env.EMAIL_DL}"
}

List validateFileName(List passedFilesList) {
    List validateFilesList = []
    for (int i = 0; i < passedFilesList.size(); i++) {
        fileRelPath = utils.formatPathForOS(passedFilesList[i])
        List splitFilePath = fileRelPath.split('/')
        int val = splitFilePath.size()
        String file = splitFilePath[val - 1].trim()
        log.info("FileName: ${file}")
        log.info("Validating the extension of file...")
        if (params.signMethod.toLowerCase() == "hlk"){
            if (!(file.endsWith(".hlkx")) && !(file.endsWith(".hckx"))) {
                utils.getErrorMessage("HLK Signing can be done for .hlkx, .hckx. Please provide a file with correct extension.")
            }
        } else if (params.signMethod.toLowerCase() == "ev"){
            if (!(file.endsWith(".cab")) && !(file.endsWith(".exe")) && !(file.endsWith(".sys"))) {
                utils.getErrorMessage("EV Signing can be done for .cab, .exe and .sys only. Please provide a file with correct extension.")
            }
        }
        else {
            utils.getErrorMessage("Invalid File. Please provide a file with correct extension.")
        }

        validateFilesList.add(file)
    }
    return validateFilesList
}
