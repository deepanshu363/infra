buildProfile = new org.mcafee.orbitbuild()
env.ORBIT_JOB_TYPE = "Build"
env.BUILDVERSION = "1.0.0"
env.skipECM = true
env.JOB_NAME = 'Notarization/MAC_Notarization/Notarization_Job'

properties([
    parameters([
        booleanParam(
            name: 'execute',
            defaultValue: false,
            description: '''
                Check this box or set the value to "true" to execute the notarization.
                Triggering a build without any parameters allows for the parameters to get populated
                without any side effects. This is useful on newly provisioned Jenkins servers.
            '''
        ),
        choice(
            choices: ['mlos3_latest', 'orbit_docker'].join("\n"),
            description: 'Node Label',
            name: 'helperNodeLabel'
        ),
        choice(
            choices: ['ORBIT', 'ECM', 'CUSTOM'].join("\n"),
            description: '*Required* Job Type',
            name: 'jobType'
        ),
        string(
            defaultValue: '',
            description: '*Required Only for ecm  builds*, Project Name of ecm build, eg MSC-Cons',
            name: 'ecmProjectName'
        ),
        string(
            defaultValue: '',
            description: '*Required for ecm builds* Build Override for ECM Project, eg., 5.6.0.10.1 component/buildversion.buildnumber.packagenumber or component/buildversion.buildnumber',
            name: 'ecmBuildOverrride'
        ),
        string(
            defaultValue: '',
            description: '*Required for custom environment builds* Artifactory Root eg., Notarization/files where Notarization is repo name in artifactory and files is the directory name where files exists',
            name: 'customBuildParameters'
        ),
        string(
            defaultValue: '',
            description: '*Required only for orbit builds* Component Name of orbit build, eg MNE_mac',
            name: 'orbitComponentName'
        ),
        string(
            defaultValue: '',
            description: '*Required for orbit builds* Build override of the orbit project, eg., 5.6.0,10 buildversion,buildnumber',
            name: 'orbitBuildOverrride'
        ),
        string(
            defaultValue: '',
            description: '*Required for orbit builds* Artifactory Repository of the Orbit Project i.e., <RepoName>/<ComponentName>_<Version> eg., MNE_MAC-local/MNE_mac_5.0.2',
            name: 'artifactoryRepository'
        ),
        string(
            defaultValue: '',
            description: '*Required* Comma separated relative path to the files which needs to be notarized(case Sensitive), eg., "file.kext.zip,file.app.zip,file.dmg,file.pkg',
            name: 'files'
        ),
        string(
            defaultValue: '',
            description: '*Required* Email DL of dev team',
            name: 'devEmailDL'
        ),
        string(
            defaultValue: "",
            description: "Optional Parameter for GUID dont put any value here",
            name: "orbitGUID"
        ),
    ]),
    pipelineTriggers([])
])

if (!params.execute) {
    println 'Exiting because the "execute" parameter is set to "false".'
    println 'Re-trigger the build and set the "execute" parameter to "true".'
    currentBuild.result = 'UNSTABLE'
    return
}

List filesToNotarize = []
env.SIGNING_SERVER="10.37.115.9"

buildnode(params.helperNodeLabel) {
    assert !utils.isNullOrEmptyString(params.files): utils.getErrorMessage("NOTARIZATION JOB ERROR :files is null/empty")
    assert !utils.isNullOrEmptyString(params.devEmailDL): utils.getErrorMessage("NOTARIZATION JOB ERROR :devEmailDL is null/empty")
    env.EMAIL_DL = params.devEmailDL

    String projectName = params.ecmProjectName
    String artifactoryRoot = params.customBuildParameters
    String orbitComponentVersion
    String buildJobType = params.jobType.toLowerCase()
    String buildOverride
    if (buildJobType == "orbit") {
        utils.silentCmdWithStatus("mkdir -p upload/notarizedFiles-b${env.ORBIT_BUILD_NUMBER}")
        buildOverride = params.orbitBuildOverrride
    } else {
        utils.silentCmdWithStatus("mkdir -p upload/notarizedFiles")
        buildOverride = params.ecmBuildOverrride
    }

    String filesPathProvided = params.files
    filesToNotarize = filesPathProvided.tokenize(',')
    String fileName
    String currentBuildNumber = env.ORBIT_BUILD_NUMBER

    String description = "Job Type: CUSTOM"
    if(params.jobType.toLowerCase() == "ecm"){
        description = "Job Type: ${params.jobType} <br> " +
            "Project: ${params.ecmProjectName} <br>" +
            "Version Override: ${params.ecmBuildOverrride} "
    } else if (params.jobType.toLowerCase() == "orbit"){
        description = "Job Type: ${params.jobType} <br>" +
            "Component: ${params.orbitComponentName} <br>" +
            "Version Override: ${params.orbitBuildOverrride}"
    }
    currentBuild.description = description

    prebuild() {
        try {
            sshagent(['macsigningserver_ssh']) {
                env.PROCESS_DIRECTORY = "/Users/orbit/Notarization_Job_Orbit_" + Math.abs(new Random().nextInt() % 1000) + 1
                createDir = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} /bin/mkdir -p ${env.PROCESS_DIRECTORY}"
                log.info("Creating process directory on the server: ${createDir}")
                utils.silentCmdWithStatus(createDir)
            }
            for (int i = 0; i < filesToNotarize.size(); i++) {
                boolean isZip
                String fileRelPath = filesToNotarize[i]
                fileName = this.getFileName(fileRelPath)
                log.info("Checking for the extension of file...")
		if (fileName.endsWith(".zip")) {
                    isZip = true
                }
                
                if (!(fileName.endsWith(".kext.zip")) && !(fileName.endsWith(".dmg")) && !(fileName.endsWith(".app.zip")) && !(fileName.endsWith(".pkg"))) {
                    utils.getErrorMessage("Notarization can be done for kext, app, dmg & pkg for now. Kext and app needs to be " +
                            "provided in the format of .zip & dmg can be provided as it is. Please provide a file with correct extension." +
                            "If support for any other extension is required, please raise a jira for the same.")
                }
                String filePath = "${env.PROCESS_DIRECTORY}/${fileName}"
                //Remove all the special characters from file name to get a valid bundle ID
                String bundleFileName = fileName.replaceAll("[^a-zA-Z0-9]", "")
                String uniqueID = Math.abs(new Random().nextInt() % 1000) + 1
                String bundleID = "com.mcafee.${uniqueID}.${bundleFileName}"


                stage("Notarization: File-${i+1}") {
                    //Get the required files from artifactory
                    if (buildJobType == "ecm") {
                        assert !utils.isNullOrEmptyString(projectName): utils.getErrorMessage("JOBERROR : ecmProjectName is null/empty")
                        assert !utils.isNullOrEmptyString(buildOverride): utils.getErrorMessage("JOBERROR : ecmBuildOverrride is null/empty")
                        String fileFormattedPath = utils.formatPathForOS(fileRelPath)
                        buildProfile.addECM([
                                buildOverride: buildOverride,
                                project      : projectName,
                                recursive    : true,
                                files        : [
                                        (fileFormattedPath): "source\\"
                                ]
                        ])
                        dir("source") {
                            println "Content of directory:"
                            sh 'ls'
                        }
                    } else if (buildJobType == "orbit") {
                        assert !utils.isNullOrEmptyString(buildOverride): utils.getErrorMessage("JOBERROR : orbitBuildOverrride is null/empty")
                        assert !utils.isNullOrEmptyString(params.orbitComponentName): utils.getErrorMessage("JOBERROR : orbitComponentName is null/empty")
                        Map orbitBuildOverride = utils.splitOrbitOverride(params.orbitBuildOverrride)
                        orbitComponentVersion = orbitBuildOverride.component
                        String packageNumber = orbitBuildOverride.package
                        env.orbitBuildNumber = orbitBuildOverride.build + (!utils.isNullOrEmptyString(packageNumber) ? ".${packageNumber}" : "")
                        env.ARTIFACTORY_REPOSITORY_OVERRIDE = params.artifactoryRepository
                        String fileFormattedPath = utils.formatPathForOS(fileRelPath)
                        artifacts.download([
                                component  : params.orbitComponentName,
				artifactoryInstance:"TRELLIX_PROD",
                                version    : orbitComponentVersion,
                                buildNumber: env.orbitBuildNumber,
                                files      : ["${fileFormattedPath}"],
                                target     : "source"
                        ])

                    } else if (buildJobType == "custom") {
                        assert !utils.isNullOrEmptyString(artifactoryRoot): utils.getErrorMessage("JOBERROR :customBuildParameters is null/empty")
                        buildProfile.addArtifactory([
                                files : ["${fileRelPath}"],
                                root  : "${artifactoryRoot}/",
                                target: "source"
                        ])
                    }

                    String notarizationFile = "notarize_" + Math.abs(new Random().nextInt() % 1000) + 1 + ".log"
                    String validationFile = "validation_" + Math.abs(new Random().nextInt() % 1000) + 1 + ".log"


                    //Complete the notarization
                    sshagent(['macsigningserver_ssh']) {
                        String copyFileToServer = "scp -r \"./source/${fileName}\" orbit@${env.SIGNING_SERVER}:${env.PROCESS_DIRECTORY}"
                        utils.silentCmdWithStatus(copyFileToServer)

                        //Execute the notarization command
                        withCredentials([
                                usernamePassword(
                                        credentialsId: 'notarization_cred',
                                        usernameVariable: 'USERNAME',
                                        passwordVariable: 'PASSWORD'
                                )
                        ]) {
                            
                                String notarizeCmd = "xcrun notarytool submit '\"${filePath}\"' --no-progress --team-id P2BNL68L2C --wait --apple-id \"${USERNAME}\"" +
                                        " --password \"${PASSWORD}\"  > ${notarizationFile} 2>&1"
                                cmd = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} ${notarizeCmd}"
                                try {
                                    log.info("Executing the command: ${cmd}")
                                    int returnStatus = utils.silentCmdWithStatus(cmd)
                                    String fileData = readFile(file: "${notarizationFile}")
                                    log.info("Output returned from the execution of Notarization command:\n ${fileData}")
                                    if (returnStatus != 0) {
                                        String errmsg = "${fileName} not notarized successfully, error in executing notarization command"
                                        throw new RuntimeException(errmsg)
                                    }
                                } catch (innererr) {
                                    rethrow(innererr)
                                }
                            

                            log.info("Output of notarization command: ")
                            utils.silentCmd("cat ${notarizationFile}")
                            String UUIDValue=""
                            String statusValue=""
                            (UUIDValue,statusValue) = this.getID(notarizationFile)
			    log.info("Status Value ${statusValue}")
			    log.info("Id Value ${UUIDValue}")
                            
                                String notartlogCmd = "xcrun notarytool log '\"${UUIDValue}\"' --team-id P2BNL68L2C --apple-id \"${USERNAME}\"" +
                                        " --password \"${PASSWORD}\"  > ${fileName}.log 2>&1"
                                cmd = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} ${notartlogCmd}"
                                try {
                                    log.info("Executing the log command: ${cmd}")
                                    int returnStatus = utils.silentCmdWithStatus(cmd)
				    log.info("Return Status,${returnStatus}")
                                    String fileData = readFile(file: "${fileName}.log")
				    String copyCommand ="cp ${fileName}.log upload/notarizedFiles-b${env.ORBIT_BUILD_NUMBER}"
			            utils.silentCmdWithStatus(copyCommand)
                                    log.info("Output returned from the execution of Notarization command:\n ${fileData}")
			            if(statusValue=="Invalid"){
                                    String errmsg = "${fileName} not notarized successfully, error in executing notarization command"
				    dir("upload") {
					    if (buildJobType == "orbit") {
						env.ORBIT_BUILD_NUMBER = env.orbitBuildNumber
							artifacts.upload([
								files      : "notarizedFiles-b${currentBuildNumber}/**",
								buildNumber: "${env.ORBIT_BUILD_NUMBER}",
								flat       : "false",
								recursive  : "true"
							])
						    } else {
							dir("notarizedFiles") {
							    artifacts.upload([
								    files: "**"
							    ])
							}
						    }
					}
                                     throw new RuntimeException(errmsg)
				    }
                                    
                                } catch (innererr) {
                                    rethrow(innererr)
                                }

                            

                        }

                        //Staple
                        //1. Unzip the file. 2. Staple it. 3. Create the zip back mfeaac_dev.kext.zip
                        if ((fileName == "AACDevKext.kext.zip") || (fileName == "mfeaac_dev.kext.zip")) {
                            this.stapleAndDeliverExceptionFile([
                                    filePath: filePath,
                                    fileName: fileName,
                            ])
                        } else {
                            String staplefileName = filePath
                            if (isZip) {
                                String unzipFile = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} unzip ${filePath} -d ${env.PROCESS_DIRECTORY}/."
                                utils.silentCmdWithStatus(unzipFile)
                                staplefileName = filePath.replaceAll(".zip", "")
                            }

                            if (isZip) {
                                
                                String stapleCmd = "xcrun stapler staple --verbose '\"${staplefileName}\"'"
                                cmd = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} ${stapleCmd}"
                                try {
                                    log.info("Executing staple command: ${cmd}")
                                    returnStatus = utils.silentCmdWithStatus(cmd)
                                    log.info("Staple command returned: ${returnStatus}")
                                    if (returnStatus != 0) {
                                        String errmsg = "Stapling is not successful..."
                                        throw new RuntimeException(errmsg)
                                    }
                                } catch (innererr) {
                                    rethrow(innererr)
                                }
                            }

                            if (isZip) {
                                //Remove the zip file and create the zip again
                                log.info("Removing existing zip file")
                                utils.silentCmdWithStatus("ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} rm ${filePath}")
                                String zipDirName = fileName.replaceAll(".zip", "")
                                String createZip = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} \"bash -c 'cd ${env.PROCESS_DIRECTORY} && zip -r \"${fileName}\" \"${zipDirName}\"/'\""
                                utils.silentCmdWithStatus(createZip)
                            }
                        }
                        if(buildJobType == "orbit") {
                            String copyFileToNode = "scp -r orbit@${env.SIGNING_SERVER}:'\"${filePath}\"' \"./upload/notarizedFiles-b${env.ORBIT_BUILD_NUMBER}/${fileName}\""
                            utils.silentCmdWithStatus(copyFileToNode)
                        } else {
                            String copyFileToNode = "scp -r orbit@${env.SIGNING_SERVER}:'\"${filePath}\"' \"./upload/notarizedFiles/${fileName}\""
                            utils.silentCmdWithStatus(copyFileToNode)
                        }

                    }
                }
                log.info("Adding build signing information to Radar for Notarization Job")
                radar.addBuildSigningInRadar([
                    buildRecordID: "${env.BUILD_RECORD_ID}",
                    CertificateIdentity: "notarizeFiles",
                    Tool: "Notarization_Job",
                    Status: "Success",
                    FileName: "${fileName}",
                ])

            }
        } catch (err) {
            //Send failed status to user
            this.sendEmailUpdate([
                    attachLog : true,
                    file      : "${fileName}",
                    errMessage: "${err}",
                    subject   : "Notarization job failed",
                    message   : "Notarization job has failed for file \"${fileName}\" due to an unexpected issue."
            ])
            log.info("Adding build signing information to Radar for Notarization Job")
            radar.addBuildSigningInRadar([
            buildRecordID: "${env.BUILD_RECORD_ID}",
                    CertificateIdentity: "notarizeFiles",
                    Tool: "Notarization_Job",
                    Status: "Failure",
                    Message: "${err}",
                    FileName: "${fileName}",
            ])
            rethrow(err)
        } finally {
            String cleanDir = "rm -rf ${env.PROCESS_DIRECTORY}"
            sshagent(['macsigningserver_ssh']) {
                String cmd = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} ${cleanDir}"
                log.info("Cleaning the directory: ${cmd}")
                utils.silentCmdWithStatus(cmd)
            }
        }
    }

    //deliver all the files in the artifactory repository
    delivery() {
        if (utils.isNullOrEmptyString(env.ARTIFACTORY_REPOSITORY_OVERRIDE)) {
            artifactoryPath = "https://artifactory-lvs.corpzone.internalzone.com/artifactory/MAC_NOTARIZATION-local/MAC_Notarization_1.0.0/b${env.ORBIT_BUILD_NUMBER}"
        } else {
            artifactoryPath = "https://artifactory-lvs.corpzone.internalzone.com/artifactory/${env.ARTIFACTORY_REPOSITORY_OVERRIDE}" +
                    "/b${env.orbitBuildNumber}/notarizedFiles-b${currentBuildNumber}/"
        }
        dir("upload") {
            if (buildJobType == "orbit") {
                env.ORBIT_BUILD_NUMBER = env.orbitBuildNumber
                artifacts.upload([
                        files      : "notarizedFiles-b${currentBuildNumber}/**",
                        buildNumber: "${env.ORBIT_BUILD_NUMBER}",
                        flat       : "false",
                        recursive  : "true"
                ])
            } else {
                dir("notarizedFiles") {
                    artifacts.upload([
                            files: "**"
                    ])
                }
            }
        }

        this.sendEmailUpdate([
                attachLog: true,
                file     : "${fileName}",
                subject  : "Notarization Successful for file ${fileName}",
                message  : "Notarization, Validation & Staple complete for file \"${fileName}\"",
                repoPath : artifactoryPath
        ])
    }
}

String getID(String file) {
    String fileName = file
    if (!fileExists(fileName)) {
        utils.getErrorMessage("File \"${fileName}\" cannot be found in the working directory, unable to get the notarization UUID... failing the build")
    }
    String getUUIDCmd = "egrep -i -m 1 \"id:\" \"${env.WORKSPACE}/${fileName}\" > output.log"
	String getStatus = "egrep -i -m 1 \"status:\" \"${env.WORKSPACE}/${fileName}\" > status.log"
    utils.silentCmdWithStatus(getUUIDCmd)
	utils.silentCmdWithStatus(getStatus)
    String fileData = readFile(file: "output.log")
	String statusData =readFile(file: "status.log")
    // Replace all the white spaces and "RequestUUID=" from the string
    fileData = fileData.replaceAll(" ", "")
    fileData = fileData.replaceAll("id:", "")
    fileData = fileData.trim()
	statusData = statusData.replaceAll(" ", "")
    statusData = statusData.replaceAll("status:", "")
    statusData = statusData.trim()
    log.info("ID: ${fileData}")
	log.info("ID: ${statusData}")
    return [fileData,statusData]
}

void sendEmailUpdate(Map args) {
    //if(env.ORBIT_BUILD_ENV == "Prod") {
    boolean attachLogValue = args.attachLog.toBoolean()
    emailext attachLog: attachLogValue,
            body: """
            UPDATE ON NOTARIZATION JOB for file ${args.file}.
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
    //}
}

String getFileName(String fileRelPath) {
    fileRelPath = utils.formatPathForOS(fileRelPath)
    List splitFilePath = fileRelPath.split('/')
    int val = splitFilePath.size()
    String file = splitFilePath[val - 1]
    log.info("getFileName: ${file}")
    return file
}

private int checkNotarizationStatus(String fileName) {
    if (!fileExists(fileName)) {
        utils.getErrorMessage("File \"${fileName}\" cannot be found in the working directory, unable to check the Notarization status... failing the build")
    }
    String getStatus = "egrep -i \"Status:\" \"${fileName}\" > checkStatus.log"
    utils.silentCmdWithStatus(getStatus)
    String getStatusMessage = "egrep -i \"Status Message:\" \"${fileName}\" > checkStatusMessage.log"
    utils.silentCmdWithStatus(getStatusMessage)

    String status = readFile(file: "checkStatus.log")
    String statusMessage = readFile(file: "checkStatusMessage.log")
    // Replace all the white spaces and get the status
    status = status.replaceAll(" ", "")
    status = status.replaceAll("Status:", "")
    status = status.trim()
    // Replace all the white spaces and get the statusMessage
    statusMessage = statusMessage.replaceAll("Status Message:", "")
    statusMessage = statusMessage.replaceAll(" ", "")
    statusMessage = statusMessage.trim()
    log.info("checkNotarizationStatus: Got notarization status as: ${status} and Status Message as: ${statusMessage}")
    if (status.contains("invalid") && statusMessage.contains("Package Invalid")){
        return 2
    }
    if (status.contains("success") && statusMessage.contains("PackageApproved")) {
        return 0
    }
    return 1
}

//Method for stapling exception file AACDEVKext.kext.zip, this method will be removed once MA moves for notarization. See ORST-802 for further details
private void stapleAndDeliverExceptionFile(Map args) {
    String unzipFile = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} tar -zxvf ${args.filePath} -C ${env.PROCESS_DIRECTORY}/."
    utils.silentCmdWithStatus(unzipFile)
    retry(5) {
        String stapleCmd = "xcrun stapler staple \"${env.PROCESS_DIRECTORY}/mfeaac.kext/\""
        cmd = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} ${stapleCmd}"
        try {
            log.info("Executing staple command")
            returnStatus = utils.silentCmdWithStatus(cmd)
            log.info("Staple command returned: ${returnStatus}")
        } catch (innererr) {
            throw innererr
        }
    }
    //Remove the zip file and create the zip again
    log.info("Removing existing zip file")
    utils.silentCmdWithStatus("ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} rm ${args.filePath}")
    String createZip = "ssh -o StrictHostKeychecking=no orbit@${env.SIGNING_SERVER} \"bash -c 'cd ${env.PROCESS_DIRECTORY} && zip -r ${args.fileName} mfeaac.kext//'\""
    utils.silentCmdWithStatus(createZip)
}
