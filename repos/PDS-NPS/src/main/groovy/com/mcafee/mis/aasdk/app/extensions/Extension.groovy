package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.deployer.EpoDeployer
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MvisionData
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils

import java.text.SimpleDateFormat
import java.time.Duration
import java.time.Instant

/**
 * Extension base class
 */
class Extension extends EpoDeployer {
    HashMap<String,String> m_errorMessages = new HashMap<String,String>()

    Extension(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure(){
        return jsonConfig();
    }

    boolean doMVisionConfigure(){
        return true
    }

    boolean jsonConfig(){
        m_aasdk.Log.Info("inside jsonConfig()")
        boolean toReturn = true
        String file = null,filePath
        List fileList = [], sortedfileList = []

        if (appLayerItem.name == "DLPHost" || appLayerItem.name == "DLPeAgent" || appLayerItem.name == "UDLP" || appLayerItem.name == "UDLP_Extension" ) {
            appLayerItem.name = "UDLP"
        }

        String productFolder = "${m_aasdk.Config.projectRoot}\\configs\\product\\" + appLayerItem.name + "\\" + appLayerItem.artifactId + "\\"
        File product_config_folder = new File(productFolder)
        if (product_config_folder.exists()) {
            fileList = product_config_folder.listFiles().collect {it.name.take(it.name.lastIndexOf('.'))}
            sortedfileList = m_aasdk.Helper.sortedVersions(fileList)
            file = m_aasdk.Helper.mostrecentVersion(sortedfileList, appLayerItem.version )
        }
        if(null != file){
        filePath = "${product_config_folder}\\" +file
            m_aasdk.Log.Info("jsonConfig(): Configuring $appLayerItem.artifactId using \"$filePath\" ")
            try {
                String ePOUserName= m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS).username
                String ePOUserPassword = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS).password
                String isCloud = "false"
                int ePOPort =  8443
                ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
                ePOMachines.each {singleEPO ->
                    JsonSlurper cmdjson = new JsonSlurper()
                    Map usr = [:]
                    usr.put("ePOUserName",ePOUserName)
                    usr.put("ePOUserPassword",ePOUserPassword)
                    usr.put("ePOPort", ePOPort)
                    usr.put("ePOURL", singleEPO.fqdn)
                    usr.put("isCloud", isCloud)
                    def json = JsonOutput.prettyPrint(JsonOutput.toJson(usr+cmdjson.parse(new File(filePath))))
                    EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.getName())
                    try {
                        remoteCommands.getConnectorService().handleJsonRequest(json)
                        m_aasdk.Log.Info("jsonConfig(): Successfully configured $appLayerItem.artifactId")
                    } catch (AssertionError e) {
                        m_aasdk.Log.Info("Failed to configure $appLayerItem.artifactId")
                        m_aasdk.Log.Error("AssertionError: " + e.getMessage())
                        remoteCommands.getConnectorService().close();
                        remoteCommands.getConnectorService().connectToePO();
                        toReturn = false
                    }
                }
            } catch (Exception ex) {
                m_aasdk.Log.Info("Failed to configure $appLayerItem.artifactId")
                m_aasdk.Log.Error("Exception: " + ex.getMessage())
                toReturn = false
            }
        } else {
            m_aasdk.Log.Info("jsonConfig(): Configuration json file not found, skipping configuration for $appLayerItem.artifactId")
        }
        return toReturn
    }

    boolean doCheckIn(String branch = null) {
        boolean overallResult = false

        String extensionPath = getAppLayer().downloadAppLayerItem(appLayerItem)
        // download extension
        if(extensionPath == null) {
            suggestedFatal = Constants.FATAL_MESSAGE.APPLAYERLOCATE
            return false
        }

        // splunk data
        Map checkInData = [:]
        checkInData.put("extensionName",appLayerItem.name)
        checkInData.put("extensionVersion",appLayerItem.artifactVersion)
        ArrayList<Map> epoResults = new ArrayList<Map>()
        //------------------------------

        machineList.each {epoMachine ->
            m_aasdk.Log.Info("Checking in Extension: ${extensionPath} to ${epoMachine.name}")

            if(!new File(extensionPath).exists()){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, "${extensionPath} does not exist ")
            }
            // check the extension into ePO
            RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, epoMachine.name)
            AResult remoteCommandOut
            int retries

            if(appLayerItem.name == "TEF") {
                if(remoteCommands.InstallTEF(extensionPath).ResultType == Constants.RESULT_TYPE.SUCCESS) {
                    //Get extensions installed with ePO here
                    overallResult =  true
                    int attempts = 0
                    String fullExtensionList = remoteCommands.GetFullExtList()
                    while(StringUtils.isEmpty(fullExtensionList) && attempts < 3) {
                        m_aasdk.Log.Trace("full extension list from epo is null. Sleep at bit and retry")
                        Thread.sleep(2500)
                        attempts += 1
                        fullExtensionList = remoteCommands.GetFullExtList()
                    }
                    m_aasdk.Log.Info("full extension list from epo after epo install is ${fullExtensionList}")
                    File fullExtensionNames = new File(m_aasdk.Config.getAutomationDir() + "\\extensionList.txt")
                    if(StringUtils.isEmpty(fullExtensionList)) {
                        m_aasdk.Log.Trace("Setting fullExtensionList to blank string to avoid NPE in File.write()")
                        fullExtensionList = ""
                    }
                    fullExtensionNames.write(fullExtensionList)
                    ArrayList<Machine> controllerMachines = getAppLayer().getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
                    if(!controllerMachines.isEmpty()) {
                        if(m_aasdk.Config.isDev()) {
                            m_aasdk.Log.Info("we are running from dev box , hence upload file ${fullExtensionNames} ")
                            m_aasdk.Log.Info("Uploading extension list file ${fullExtensionNames.toString()} to controller path ${fullExtensionNames.toString()}")
                            controllerMachines[0].uploadFile(fullExtensionNames.toString(), fullExtensionNames.toString())
                        }
                    }
                    return
                }
            } else {
                String previousError

                if(!isExtensionVersionGreater(remoteCommands, extensionPath)) {
                    overallResult =  true
                    return
                }

                sleep(15000)
                for (retries = 0; retries <5; retries++) {
                    try {
                        //capture data for splunk
                        Map checkInResults = [:]
                        checkInResults.put("epoName",epoMachine.name)
                        checkInResults.put("machineOS",epoMachine.machineInfo.os_version)
                        checkInResults.put("bitness",epoMachine.machineInfo.bitness)
                        checkInResults.put("machineLanguage",epoMachine.machineInfo.osLanguage)
                        checkInResults.put("masterVM",epoMachine.machineInfo.masterVM)

                        Instant deployPushTime = Instant.now()
                        AResult installRes = remoteCommands.InstallExtension(extensionPath)
                        m_aasdk.Log.Trace("Result from running ext.install is ${installRes}")
                        checkInResults.put("checkInTime",Duration.between(deployPushTime,Instant.now()).getSeconds())

                        if(installRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                            m_aasdk.Log.Info("Checked in extension: ${extensionPath} | Result: ${installRes.result.toString()}")
                            overallResult =  true
                            checkInResults.put("result","success")
                            epoResults.add(checkInResults)
                            break
                        }
                        checkInResults.put("result","fail")
                        epoResults.add(checkInResults)

                        remoteCommandOut = remoteCommands.MigrateExtension(extensionPath)
                        m_aasdk.Log.Trace("Result from running ext.migrate is ${remoteCommandOut}")

                        if(remoteCommandOut.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                            m_aasdk.Log.Info("Migrated extension: ${extensionPath}")
                            overallResult =  true
                        }

                        // if we get the same message and it is not Job paused, bail
                        if(previousError != null) {
                            if((!remoteCommandOut.result.toString().contains("Job paused") &&
                                !remoteCommandOut.result.toString().contains("The INSERT statement conflicted with the FOREIGN KEY")
                               ) && previousError == remoteCommandOut.result.toString()) {
                                m_aasdk.Log.Error("Received same error message multiple times: ${remoteCommandOut.result.toString()}")
                                if(null != installRes.suggestedFatal) {
                                    m_aasdk.Log.Trace("Using suggestedFatal from InstallExtension: ${installRes.suggestedFatal.id.toString()}")
                                    suggestedFatal = installRes.suggestedFatal
                                }
                                setFailureMessage(remoteCommandOut.result.toString().replace("Error 0 :", ""))
                                overallResult = false
                                break
                            }
                        }
                        previousError = remoteCommandOut.result.toString()
                    } catch(IOException io) {
                        m_aasdk.Log.Trace(io.toString())
                        if(previousError != null && previousError == io.toString()) {
                            m_aasdk.Log.Error("Received same exception message multiple times: ${io.toString()}")
                            suggestedFatal = Constants.FATAL_MESSAGE.UNKNOWN
                            setFailureMessage("Unexpected error")
                            overallResult = false
                            break
                        }
                        previousError = io.toString()
                    }
                    sleep(15000)
                }
            }
        }

        checkInData.put("epoMachines",epoResults)
        if(appLayerItem.name != "TEF" && checkInData.size() > 0) {
            m_aasdk.Splunk.sendExtensionData(checkInData)
        }
        m_aasdk.Log.Info("Check in result ${overallResult} for: ${extensionPath}")
        return overallResult
    }

    boolean doCheckInForMvisionEpo(String branch = null) {

        boolean overallStatus = false
        ArrayList<Machine> controllers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        Machine ctrlMachine = null
        if(!controllers.isEmpty()) {
            ctrlMachine = controllers.first()
        } else {
            m_aasdk.Log.Info("no controller machine found so we can not continue.")
            return false
        }

        String localGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")
        MvisionData mvisionData =  new MvisionData(m_aasdk,appLayer)
        String s3Bucket = mvisionData.getMvisionPodInfo("S3_Bucket")
        String solutionCode = mvisionData.getMvisionPodInfo("Solution_code")
        String region = mvisionData.getMvisionPodInfo("AWS_Region")

        String podName = "${m_aasdk.Config.getMvisionPodName().toLowerCase()}"
        String accessKey = m_aasdk.Config.getUserParamItem("aws_access_key")
        String secretAccessKey = m_aasdk.Config.getUserParamItem("aws_secret_access_key")
        String partition = "${podName}0"

        String targetDir = "${localGitAWSDir}\\s3-files\\${partition}"
        String createPodCommand
        String podSize = m_aasdk.Config.getMVisionPodSize()

        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk,null)
        // download extension
        String extensionPath = getAppLayer().downloadAppLayerItem(appLayerItem)
        if(extensionPath == null) {
            return false
        }
        if(!new File(extensionPath).exists()) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, "${extensionPath} does not exist ")
        }

        machineList.each {epoMachine ->
            m_aasdk.Log.Info("Checking in Extension: ${extensionPath} to ${epoMachine.name}")

            if(!isExtensionVersionGreater(remoteCommands, extensionPath)) {
                overallStatus = true
                return
            }

            // Update the CDAExtensions.ps1 file
            String goldMasterExtensionPath = "C:\\setup\\files\\Extensions\\"
            String awsLocationExtensions = m_aasdk.Config.joinPaths(localGitAWSDir, "scripts", "CDAExtensions.ps1")
            File cdaExtensionsFile = new File(awsLocationExtensions)
            if(!cdaExtensionsFile.exists()){
                m_aasdk.Log.Warn("cdaExtensionsFile file does not exist ")
                //Fetch CDAExtensions
                String localFile =  m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "mvisionEpo", "CDAExtensions.ps1")
                m_aasdk.Log.Info("Moving cdaExtensionsFile from "+localFile+" to "+awsLocationExtensions)
                ctrlMachine.uploadFile(localFile, awsLocationExtensions)
                cdaExtensionsFile = new File(awsLocationExtensions)
            }
            String relativeArtifactPath = appLayerItem.relativeLocalPathToActualArtifact().split("\\\\").last()
            cdaExtensionsFile.text = "Import-Module ePOHelper\n" +
                    "Import-Module WindowsHelper\n" +
                    "CheckinExtension \""+goldMasterExtensionPath+relativeArtifactPath+"\""
            m_aasdk.Log.Info("Extension checkin path on GoldMaster VM: \n"+cdaExtensionsFile.text.toString())

            // Install CDA Extensions
            String cdaExtensionsCommand = "cd ${localGitAWSDir} && powershell -File \"${localGitAWSDir}\\scripts\\update-mvision-gov.ps1\" -PodName ${podName} -UpdateModule update-target -TargetKey \"tag:Role\" -TargetValue \"${podName}-epo-${partition}-gold_master\" -Region ${region} -DocumentType AWS-RunPowerShellScript -ScriptFile \"${localGitAWSDir}\\scripts\\CDAExtensions.ps1\""
            m_aasdk.Log.Info("Add CDA Extensions command: "+cdaExtensionsCommand)
            AResult res2 = ctrlMachine.execute(cdaExtensionsCommand, 1800, true)
            m_aasdk.Log.Info("AResult from cdaExtensionsCommand is ${res2.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
            if(res2.ResultType  == Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Info("Succesfully checked in extension ${extensionPath} to the MvisionEPO")
                overallStatus = true
            } else{
                //Let's try one more time
                m_aasdk.Log.Info("We failed to check-in the extension, so we will try one more time.")
                res2 = ctrlMachine.execute(cdaExtensionsCommand, 1800, true)
                m_aasdk.Log.Info("AResult from cdaExtensionsCommand is ${res2.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
                if(res2.ResultType  == Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Info("Succesfully checked in extension ${extensionPath} to the MvisionEPO")
                    overallStatus = true
                } else {
                    m_aasdk.Log.Info("Installing CDA extensions failed")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOEXTENSIONCHECKIN, appLayerItem.artifactId, epoMachine.name)
                }
            }
        }
        return overallStatus
    }


    boolean isExtensionVersionGreater(RemoteCommands remoteCommands, String extensionPath) {
        String extensionNameFromAppLayerItem
        if(null != appLayerItem.artifactId) {
            extensionNameFromAppLayerItem = appLayerItem.artifactId
        } else {
            extensionNameFromAppLayerItem = appLayer.GetExtensionNameFromZip(extensionPath)[0]
        }
        m_aasdk.Log.Debug("extensionNameFromAppLayerItem: ${extensionNameFromAppLayerItem}")

        if(null != extensionNameFromAppLayerItem) {
            String extensionVersionFromAppLayerItem
            if(null != appLayerItem.artifactVersion) {
                extensionVersionFromAppLayerItem = appLayerItem.artifactVersion
            } else {
                extensionVersionFromAppLayerItem = appLayer.GetExtensionVersionFromZip(extensionPath)[0]
            }
            m_aasdk.Log.Debug("extensionVersionFromAppLayerItem: ${extensionVersionFromAppLayerItem}")

            String versionInEPO = remoteCommands.GetExtVersion(extensionNameFromAppLayerItem)
            m_aasdk.Log.Debug("versionInEPO: ${versionInEPO} extensionVersionFromAppLayerItem: ${extensionVersionFromAppLayerItem}")
            if(null != versionInEPO && null != extensionVersionFromAppLayerItem) {
                // We already have that extension installed.  Find the version in ePO
                if(!m_aasdk.Helper.compareVersions(versionInEPO, extensionVersionFromAppLayerItem)) {
                    m_aasdk.Log.Debug("Skipped extension installation because the version in ePO  (${versionInEPO}) is greater than or equal to the version specified in the configuration:(${extensionVersionFromAppLayerItem})")
                    String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                    m_errorMessages.put(timeStamp,"Skipped extension installation because the version in ePO  (${versionInEPO}) is greater than the version specified in the configuration: ${appLayerItem.artifactId} (${extensionVersionFromAppLayerItem})")
                    return false
                }
            }
            return true
        }
        return false
    }

    boolean doUpgrade(String branch = null) {
        boolean overallResult = false

        String extensionPath = getAppLayer().downloadAppLayerItem(appLayerItem)
        // download extension
        if(extensionPath == null) {
            return false
        }

        machineList.each {epoMachine ->
            m_aasdk.Log.Info("Upgrade Extension: ${extensionPath} to ${epoMachine.name}")

            // Upgrade the extension in ePO
            RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, epoMachine.name)
            AResult remoteCommandOut
            int retries
            String previousError

            if(!isExtensionVersionGreater(remoteCommands, extensionPath)) {
                overallResult =  true
                return
            }

            sleep(15000)
            for(retries = 0; retries < 5; retries++) {
                try {
                    remoteCommandOut = remoteCommands.MigrateExtension(extensionPath)
                    if(remoteCommandOut.ResultType == Constants.RESULT_TYPE.SUCCESS && remoteCommandOut.result.toString().contains("OK:")) {
                        m_aasdk.Log.Info("Migrated extension: ${extensionPath}")
                        overallResult = true
                        break
                    } else {
                        // if we get the same error message, bail
                        if(previousError != null) {
                            if(previousError == remoteCommandOut.result.toString()) {
                                m_aasdk.Log.Error("Received same error message multiple times: ${remoteCommandOut.result.toString()}")
                                setFailureMessage(remoteCommandOut.result.toString().replace("Error 0 :", ""))
                                overallResult = false
                                break
                            }
                        }
                        previousError = remoteCommandOut.result.toString()
                        m_aasdk.Log.Error("ext.migrate for upgrade of ${appLayerItem.artifactId} to ${appLayerItem.artifactVersion} returned: ${remoteCommandOut.result.toString()}")
                    }
                } catch(IOException io) {
                    m_aasdk.Log.Trace(io.toString())
                    if(previousError != null && previousError == io.toString()) {
                        m_aasdk.Log.Error("Received same exception message multiple times: ${io.toString()}")
                        setFailureMessage("Unexpected error")
                        overallResult = false
                        break
                    }
                    previousError = io.toString()
                }
                sleep(5000)
            }
        }
        m_aasdk.Log.Info("Upgrade result ${overallResult} for: ${extensionPath}")
        return overallResult
    }

    boolean doValidate(String fullExtensionList) {
        Machine epoMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0]
        HashMap<String,String> messagesToReturn = compareExtensionsFromJsonWithExtensionsFromEpo(epoMachine, fullExtensionList)
        if(!messagesToReturn.isEmpty()) {
            appLayer.writePodBuildResultsFile(messagesToReturn)
        }
        return true
    }

    protected HashMap compareExtensionsFromJsonWithExtensionsFromEpo(Machine epoMachine, String fullExtensionListFromEpo) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, epoMachine.name)
        m_aasdk.Log.Debug("epo name is " + epoMachine.name)
        m_aasdk.Log.Debug("epo role is " + epoMachine.getRole())
        String timeStamp

        //String fullExtensionListFromEpo = remoteCommands.ExtensionList().result
        ArrayList<AppLayerItem> extensionsWeShouldHaveInEpo = getAppLayer().getExtensionsForMachine(epoMachine)
        if(!extensionsWeShouldHaveInEpo.contains(appLayerItem)) {
            m_aasdk.Log.Warn("Configuration item is either a duplicate or: ${appLayerItem.artifactId} ${appLayerItem.artifactVersion} is a lower version than the extension version we expect for ePO:: ${extensionsWeShouldHaveInEpo.collect{it.artifactIdAndVbp}}")
            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
            m_errorMessages.put(timeStamp,"Configuration item is either a duplicate or ${appLayerItem.artifactId} ${appLayerItem.artifactVersion} is a lower version than the extension version we expect for ePO: ${extensionsWeShouldHaveInEpo.collect{it.artifactIdAndVbp}}")
        } else {
            m_aasdk.Log.Info("Getting extension version for ${appLayerItem}")
            String epoExtVersion = remoteCommands.GetExtVersion(appLayerItem.artifactId, fullExtensionListFromEpo)
            String jsonExtensionVersion = appLayerItem.artifactVersion
            if(epoExtVersion != jsonExtensionVersion) {
                String epoBundledExtVersion = getExtVersionBundledWithEpo(remoteCommands, appLayerItem.artifactId)
                m_aasdk.Log.Info("epo bundled product version for ${appLayerItem.artifactId} is ${epoBundledExtVersion}")
                m_aasdk.Log.Info("comparing versions " + epoBundledExtVersion + ":::::" + jsonExtensionVersion)
                if(epoBundledExtVersion && epoExtVersion == epoBundledExtVersion && !m_aasdk.Helper.compareVersions(epoBundledExtVersion, jsonExtensionVersion)) {
                    m_aasdk.Log.Warn("Extension version installed is one bundled with ePO since that is a higher version than the one specified in the configuration. ${appLayerItem.artifactId} ePOBundledVersion:${epoBundledExtVersion} && JsonVersion:$epoExtVersion")
                    timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                    m_errorMessages.put(timeStamp, "Extension version installed is one bundled with ePO since that is a higher version than the one specified in the configuration. ${appLayerItem.artifactId} ePOBundledVersion:${epoBundledExtVersion} && JsonVersion:$epoExtVersion")
                } else {
                    if(epoExtVersion == null) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MISSINGEXTENSION, appLayerItem.artifactId, epoMachine.getName())
                    }
                    timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                    m_errorMessages.put(timeStamp, "Extension version mismatch for ${appLayerItem.artifactId} ePOVersion:${epoExtVersion} && JsonVersion:${jsonExtensionVersion}. Review the software assignments to ensure the correct version of the extension is specified.")
                    //errorMessages.add("Extension version mismatch for ${oneExtItem.artifactId} ePOVersion:${epoExtVersion} && JsonVersion:$oneExtItem.artifactVersion")
                    m_aasdk.Log.Warn("Extension version mismatch for ${appLayerItem.artifactId} ePOVersion:${epoExtVersion} && JsonVersion:${jsonExtensionVersion}. Review the software assignments to ensure the correct version of the extension is specified.")
                }
            } else {
                m_aasdk.Log.Info("Extension version matched for ${appLayerItem.artifactId} ePOVersion:${epoExtVersion} && JsonVersion:${jsonExtensionVersion}")
            }
        }
        return m_errorMessages
    }

    private String getExtVersionBundledWithEpo(EPORemoteCommands remoteCommands, String extName) {
        ArrayList<Machine> controllerMachines = getAppLayer().getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        File fullExtensionFile = new File(m_aasdk.Config.getAutomationDir() + "\\extensionList.txt")
        String extVersion = null
        if((fullExtensionFile.exists())) {
            String fullExtNmaes = fullExtensionFile.getText()
            if(!controllerMachines.isEmpty()) {
                extVersion = remoteCommands.GetExtVersion(extName, fullExtNmaes)
                m_aasdk.Log.Info("extension version bundled with epo for ${extName} is ${extVersion}")
            }
        }
        return extVersion

    }
}
