package com.mcafee.mis.aasdk.app.epo

//import com.intel.utils.epo.connector.util.ConfigUtil
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Constants.OSLANGUAGE
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils

import java.time.Instant
import java.time.Duration

class EPORemoteCommands extends EPORemoteCommand {
    EPORemoteCommands(Core aasdk, String epoHostName = null, String cloudTenent = null) {
        super(aasdk, epoHostName, cloudTenent)
    }

    // smarty
    EPORemoteCommands(Core theCore, boolean isOpsUser, String ePOUserName, String ePOPassword, String epoHostName = null) {
        super(theCore, isOpsUser, ePOUserName, ePOPassword, epoHostName)
    }

    AResult CoreHelp() {
        return Run(RemoteCommand: "core.help")
    }

    AResult CoreHelp(String command) {
        return Run(RemoteCommand: "core.help", command: command)
    }

    AResult CheckInPackage(String file, String branch) {
        String fileName = "file:///" + file.replace("\\", "/")
        AResult aResult = Run(RemoteCommand: "repository.checkInPackage", file: ConfigUtil.getFileParameter(fileName), branch: branch, force: "true")
        if(aResult.result && aResult.result.toString().contains("Job paused"))
            return aResult
        else
            return errorCheck(aResult)
    }

    AResult InstallExtension(String extension) {
        ArrayList<Tuple> errMsgs = new ArrayList<Tuple>()
        errMsgs.add(new Tuple("dependencies are required by extension", Constants.FATAL_MESSAGE.PRODUCT_COMPATIBILITY))
        errMsgs.add(new Tuple("following error occurred while executing this line", Constants.FATAL_MESSAGE.EPOEXTENSIONCHECKIN))
        errMsgs.add(new Tuple("com.mcafee.orion.core.cmd.ErrorCodeCommandException", Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND))
        errMsgs.add(new Tuple("statement conflicted with the FOREIGN KEY constraint"))
        errMsgs.add(new Tuple("Job paused"))
        errMsgs.add(new Tuple("FIPS140", Constants.FATAL_MESSAGE.PRODUCT_COMPATIBILITY))
        errMsgs.add(new Tuple("has been chosen as the deadlock victim"))
        errMsgs.add(new Tuple("Failed to get a connection", Constants.FATAL_MESSAGE.EPOEXTENSIONCHECKIN))
        errMsgs.add(new Tuple("is not compatible with this version of ePolicy Orchestrator", Constants.FATAL_MESSAGE.PRODUCT_COMPATIBILITY))
        String fileName = "file:///" + extension.replace("\\", "/")
        AResult aResult = Run(RemoteCommand: "ext.install", deleteIfExists: "true", extension: ConfigUtil.getFileParameter(fileName))
        return errorCheck(aResult, errMsgs)
    }

    AResult MigrateExtension(String extension) {
        String fileName = "file:///" + extension.replace("\\", "/")
        return Run(RemoteCommand: "ext.migrate", extension: ConfigUtil.getFileParameter(fileName))
    }

    AResult UninstallExtension(String extensionName) {
        return Run(RemoteCommand: "ext.uninstall", UID: extensionName)
    }

    AResult RepositoryReplicate() {
        return Run(RemoteCommand: "repository.replicate", incremental: false)
    }

    AResult ExtensionList() {
        return Run(RemoteCommand: "ext.list")
    }

    AResult ImportPolicy(String fileName) {
        fileName = "file:///" + fileName.replace("\\", "/")
        return Run(RemoteCommand: "policy.importPolicy", file: ConfigUtil.getFileParameter(fileName), force: "true")
    }

    private AResult errorCheck(AResult theInitialResult, ArrayList<Tuple> errMsgToCheckFor = [new Tuple("Error 0")]) {
        AResult toReturn = theInitialResult
        errMsgToCheckFor.each { oneTuple ->
            String toCheck = oneTuple.get(0)
            if(theInitialResult.result.toString().toString().contains(toCheck)) {
                aasdk.Log.Error("Failure from running remote command: ${theInitialResult}")
                toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "Failure from running remote command:${theInitialResult.result.toString()}", theInitialResult.result)
                try {
                    if(null != oneTuple.get(1)) {
                        toReturn.suggestedFatal = Constants.FATAL_MESSAGE.getFatalEnum(oneTuple.get(1) as String)
                        aasdk.Log.Trace("Set suggestedFatal from errorCheck: ${toReturn.suggestedFatal.id.toString()}")
                    }
                } catch (Exception ignore) {

                }
            }
        }
        return toReturn
    }

    AResult FindSystem(String systemName) {
        return Run(RemoteCommand: "system.find", searchText: systemName)
    }

    AResult isNodeInEpoSystemTree(String systemName) {
        AResult epoResponse = Run(RemoteCommand: "system.find", searchText: systemName, ":output": "json")
        if (epoResponse.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            try {
                List<Map> systemDetails = new JsonSlurper().parseText(epoResponse.result.toString().replaceFirst("OK:\r\n", ""))
                if(null == systemDetails) {
                    epoResponse.message = "isNodeInEpoSystemTree | Failure | Parsed Json Map is null"
                    epoResponse.ResultType = Constants.RESULT_TYPE.FAILURE
                } else if(systemDetails.isEmpty()) {
                    epoResponse.message = "isNodeInEpoSystemTree | Info | Parsed Json Map is empty"
                    epoResponse.ResultType = Constants.RESULT_TYPE.INFO
                } else {
                    Map matchingNode = systemDetails.findAll{oneNode -> systemName.equalsIgnoreCase(oneNode.get("EPOComputerProperties.ComputerName", ""))}.last()
                    if(!matchingNode.isEmpty()) {
                        epoResponse.message = "isNodeInEpoSystemTree | Success | " + "Found systemName=" + systemName
                        epoResponse.result = matchingNode
                    } else {
                        epoResponse.message = "isNodeInEpoSystemTree | Warn | Unexpected state finding systemName=" + systemName
                        epoResponse.ResultType = Constants.RESULT_TYPE.WARNING
                    }
                }
            } catch(ex) {
                epoResponse.message = "isNodeInEpoSystemTree | Error | JsonParse | " + ex.getMessage()
                epoResponse.ResultType = Constants.RESULT_TYPE.ERROR
            }
        } else {
            epoResponse.message = "isNodeInEpoSystemTree | Error | No success running ePO remote command system.find"
            epoResponse.ResultType = Constants.RESULT_TYPE.ERROR
        }
        return epoResponse
    }

    /*AResult WakeUpAgentInAws(String systemName, Boolean opsAdmin) {
        return Run(RemoteCommand: "system.wakeupAgent", names: systemName, fullProps: "true", superAgent: "true", opsAdmin)
    }*/


    AResult WakeUpAgent(String systemName, Integer abortTimeout = 5) {
        return Run(RemoteCommand: "system.wakeupAgent", names: systemName, fullProps: "true", forceFullPolicyUpdate: "true", abortAfterMinutes: Integer.toString(abortTimeout), useAllHandlers: "true")
    }

    AResult cancelServerTask(String taskLogId) {
        return Run(RemoteCommand: "scheduler.cancelServerTask", taskLogId: taskLogId)
    }

    AResult UpdateServerTask(String taskName, String status = "disabled") {
        return Run(RemoteCommand: "scheduler.updateServerTask", taskName: taskName, status: status)
    }

    AResult moveSystems(String systemName, Integer groupId) {
        return Run(RemoteCommand: "system.move", names: systemName, parentGroupId: groupId)
    }

    AResult EpoVersion() {
        return Run(RemoteCommand: "epo.getVersion")
    }

    AResult AddSystems(ArrayList<String> systemNames, String branchNodeID, String pushAgentPackagePath, String pushAgentUserName, String pushAgentPassword, String pushAgentDomainName = "", boolean pushAgent = true) {
        Map params = [:]
        params.put("RemoteCommand", "system.importSystem")
        params.put("names", systemNames.join(","))
        params.put("branchNodeID", branchNodeID)
        params.put("pushAgentPackagePath", pushAgentPackagePath)
        params.put("pushAgentUserName", pushAgentUserName)
        params.put("pushAgentPassword", pushAgentPassword)
        if(pushAgentDomainName != "")
            params.put("pushAgentDomainName", pushAgentDomainName)
        params.put("pushAgent", pushAgent.toString())

        return Run(params)
    }

    AResult deployAgent(ArrayList<String> systemNames, String username, String password, String agentPackage) {
        Map params = [:]
        params.put("RemoteCommand", "system.deployAgent")
        params.put("names", systemNames.join(","))
        params.put("username", username)
        params.put("password", password)
        params.put("agentPackage", agentPackage)

        params.put("useAllHandlers", "true".toString())
        params.put("useSsh", "true".toString())
        params.put("attempts", 1)
        params.put("abortAfterMinutes", 5)

        return Run(params)
    }

    AResult CreateProductDeploymentTask(ArrayList<String> systemIds, String deploymentName, ArrayList<String> productCodes, ArrayList<String> packageBranches, String commandLineParams = null) {
        Map params = [:]
        params.put("RemoteCommand", "ProductDeployment.createProductDeploymentTask")
        params.put("systemIds", systemIds.join(","))
        params.put("deploymentName", deploymentName)
        params.put("productCodes", productCodes.join(","))
        params.put("packageBranches", packageBranches.join(","))
        if(null != commandLineParams && "" != commandLineParams) {
            params.put("commandLineParams", commandLineParams)
        }
        params.put("actionsChosen", "Install")
        return Run(params)
    }

    AResult DeleteProductDeploymentTask(ArrayList<String> deploymentIDs) {
        return Run([RemoteCommand: "ProductDeployment.deleteProductDeploymentTask", deploymentIDs: deploymentIDs.join(",")])
    }

    int GetProductDeploymentTaskId(String taskName) {
        AResult aResult = Run(RemoteCommand: "ProductDeployment.listAllDeploymentTasks", ":output": "json")
        if (aResult.resultType == Constants.RESULT_TYPE.SUCCESS) {
            String remoteCommandJson = aResult.result.toString().replaceFirst("OK:", "")
            try {
                Map theTask = new JsonSlurper().parseText(remoteCommandJson).find{ it instanceof Map && it.get("name", "") == taskName }
                if (null != theTask && !theTask.isEmpty() && theTask.containsKey("deploymentID")) {
                    return theTask.get("deploymentID") as Integer
                }
            } catch (Exception ex) {
                aasdk.Log.Info("GetProductDeploymentTaskId | Warn | ex:" + ex.getMessage() + ", json=" + remoteCommandJson)
            }
        } else {
            aasdk.Log.Warn("GetProductDeploymentTaskId | Warn | Error running remote command, got result:" + aResult.properties.toMapString())
        }
        return -1
    }

    String DxlClientGetStatusReport() {
        String statusReport
        AResult result = Run([RemoteCommand: "DxlClient.getStatusReport"])

        statusReport = result.result.toString()
        return statusReport
    }

    String TieGetHealth() {
        String statusReport
        AResult result = Run([RemoteCommand: "tie.health"])
        if(result.result.toString().startsWith("OK:")) {
            statusReport = result.result.toString().replaceFirst("OK:", "")
        } else {
            statusReport = result.result.toString()
        }
        return statusReport
    }

    String FindSystemProp(String systemName, String propName) {
        String toReturn = null
        AResult theRes = this.Run(RemoteCommand: "system.find", searchText: systemName, ":output": "json")
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            String resultText = theRes.result.toString()
            if(resultText.startsWith("OK:")) {
                resultText = resultText.replaceFirst("OK:", "")
            }
            JsonSlurper jsonSlurper = new JsonSlurper()
            def parsedJson = jsonSlurper.parseText(resultText)
            try {
                toReturn = parsedJson.find {it.get(propName)}.get(propName)
            } catch(Exception e) {
                aasdk.Log.Trace(e.toString())
            }
        }

        return toReturn
    }

    String GetEpoVersion() {
        AResult theRes = this.EpoVersion()
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            String resultText = theRes.result.toString()
            if(resultText.startsWith("OK:\r\n")) {
                resultText = resultText.replaceFirst("OK:\r\n", "")
            }
            aasdk.Log.Info("result: ${resultText}")
            return resultText
        } else {
            return null
        }
    }

    def GetIPV6Enabled(String ipStack) {
        if(ipStack.toString().equalsIgnoreCase("IPV6")) {
            AResult theRes = this.Run(RemoteCommand: "tie.ipv6mode", operation: true, ":output": "json")
            if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                String resultText = theRes.result.toString()
                aasdk.Log.Info("the result::"+resultText)
            } else {
                aasdk.Log.Warn("ipv6 enable was not successful: ${theRes.result.toString()}")
                return null
            }
        }
        else {
            AResult theRes = this.Run(RemoteCommand: "tie.ipv6mode", operation: false, ":output": "json")
            if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                String resultText = theRes.result.toString()
                aasdk.Log.Info("the result::"+resultText)
            } else {
                aasdk.Log.Warn("ipv6 disable was not successful: ${theRes.result.toString()}")
                return null
            }

        }
    }

    def GetProductProperties(String nodeName) {
        AResult theRes = this.Run(RemoteCommand: "mis.getProductProperties", nodeName: nodeName.toLowerCase(), ":output": "json")
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            String resultText = theRes.result.toString()
            if(resultText.startsWith("OK:")) {
                resultText = resultText.replaceFirst("OK:", "")
            }
            try {
                JsonSlurper jsonSlurper = new JsonSlurper()
                return jsonSlurper.parseText(resultText)
            } catch(Exception e) {
                aasdk.Log.Error(e.message)
                aasdk.Log.Error(resultText)
                return null
            }
        } else {
            aasdk.Log.Warn("mis.getProductProperties was not successful: ${theRes.result.toString()}")
            return null
        }
    }

    String GetProductVersionByCode(String nodeName, String productCode) {
        String productVersion = null
        try {
            def parsedJson = this.GetProductProperties(nodeName)
            if(null == parsedJson) {
                throw new Exception("GetProductProperties returned null")
            }
            //MOVE MP packages have weird behavior wherein the product code for artifacts is different
            //in Master Repository and the Product Properties when deployed on the client machine. Hence,
            //hardcoding the product code depending on the Artifact name for MOVE when checking the version post deployment
            String[] moveModifyCodes = ["MOVEOSS_2600", "MOVEVOFF2600","MOVE_MP_SVM","MOVE_MP_CLIENT"]
            if(productCode in moveModifyCodes){
                aasdk.Log.Info("${productCode} is a MOVE Artifact. Getting the Product Version with the modiified Product Code. ")
                String moveProductCode = null
                if (productCode == "MOVEOSS_2600") {
                    moveProductCode = "MOVE_MP_SVM"
                }
                else if(productCode == "MOVEVOFF2600"){
                    moveProductCode = "MOVE_MP_CLIENT"
                }
                else{
                    moveProductCode = productCode
                }
                parsedJson.each {
                    if(it.value.get("ProductProperties").get("General.ProductCode") != null){
                        if(it.value.get("ProductProperties").get("General.ProductCode").get("PValue").toString() == moveProductCode) {
                            productVersion = it.value.get("ProductProperties").get("productversion").get("PValue").toString()
                            aasdk.Log.Info("Product version for ${productCode} on ${nodeName}: ${productVersion}")
                            return productVersion
                        }
                    }

                }
            }
                //for msme, the package name is diffeent from the product name that gets installed
            else if(productCode.equalsIgnoreCase("MSME8820x64L")){

                aasdk.Log.Info(parsedJson)
                parsedJson.each {
                    if(it.value.get("ProductProperties").get("ProductCode").get("PValue").toString() == "MSME____8800") {
                        productVersion = it.value.get("ProductProperties").get("productversion").get("PValue").toString()
                        aasdk.Log.Info("${productVersion}")
                        aasdk.Log.Info("Product version for MSME____8800 on ${nodeName}: ${productVersion}")
                        return productVersion
                    }
                }

            }
            else{
                parsedJson.each {
                    if(it.value.get("ProductProperties").get("ProductCode").get("PValue").toString() == productCode) {
                        productVersion = it.value.get("ProductProperties").get("productversion").get("PValue").toString()
                        aasdk.Log.Info("Product version for ${productCode} on ${nodeName}: ${productVersion}")
                        return productVersion
                    }
                }
            }
        } catch(Exception e) {
            aasdk.Log.Warn("Unable to determine version for '${productCode}' on ${nodeName}: ${e.toString()}")
        }
        return productVersion
    }

    String GetProductUpgradeStatus(String nodeName, String productCode) {
        String upgradeStatus = null
        try {
            def parsedJson = this.GetProductProperties(nodeName)
            if(null == parsedJson) {
                throw new Exception("GetProductProperties returned null")
            }

            parsedJson.find {
                if(it.value.get("ProductProperties").get("ProductCode").get("PValue").toString() == productCode && it.value.get("ProductProperties").get("General.upgrade_status") != null) {
                    upgradeStatus = it.value.get("ProductProperties").get("General.upgrade_status").get("PValue").toString()
                    aasdk.Log.Info("Upgrade status for ${productCode} on ${nodeName}: ${upgradeStatus}")
                    return true
                }
            }
        } catch(Exception e) {
            aasdk.Log.Warn("Unable to determine upgrade status for '${productCode}' on ${nodeName}: ${e.toString()}")
        }
        return upgradeStatus
    }

    String GetProductVersion(String nodeName, String productName) {
        return this.GetProductPropertyByProductName(nodeName, productName, "productversion")
    }

    private String GetProductPropertyByProductName(String nodeName, String productName, String productProperty) {
        String productProp = null
        try {
            def parsedJson = this.GetProductProperties(nodeName)
            productProp = parsedJson.get(productName).get("ProductProperties").get(productProperty).get("PValue").toString()
            if(productProp != null) {
                aasdk.Log.Info("Product ${productProperty}  on ${nodeName} for ${productName} is ${productProp}")
            }
        } catch(Exception e) {
            aasdk.Log.Warn("Unable to determine ${productProperty} for '${productName}' on ${nodeName}: ${e.toString()}")
        }

        // TODO: if this is empty string return null
        return productProp
    }

    String getProductPropertyContinuously(String nodeName, String productName, Integer sleepIntervalSeconds, Integer totalSleepSeconds, String productProperty) {
        Integer sleepInterval = Constants.secondsToMilliseonds(sleepIntervalSeconds)
        Integer totalSleep = Constants.secondsToMilliseonds(totalSleepSeconds)
        Integer elapsedSleep = 0
        this.aasdk.Log.Info("Checking ${nodeName} for ${productName} ${productProperty}")
        String productProp = this.GetProductPropertyByProductName(nodeName, productName, productProperty)

        while(productProp == null && elapsedSleep <= totalSleep) {
            this.aasdk.Log.Warn("Unable to find ${productName} ${productProperty} on ${nodeName}")
            this.aasdk.Log.Info("Waking MA on ${nodeName} with MA")
            AResult remoteCommandOut = this.WakeUpAgent(nodeName)
            this.aasdk.Log.Debug(remoteCommandOut)

            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepInterval)} seconds and trying again...")
            elapsedSleep += sleepInterval
            Thread.sleep(sleepInterval)
            productProp = this.GetProductPropertyByProductName(nodeName, productName, productProperty)
        }

        return productProp
    }

    String getMultiProductPropertyContinuously(String nodeName, String[] productNames, Integer sleepIntervalSeconds, Integer totalSleepSeconds, String productProperty) {
        Integer sleepInterval = Constants.secondsToMilliseonds(sleepIntervalSeconds)
        Integer totalSleep = Constants.secondsToMilliseonds(totalSleepSeconds)
        Integer elapsedSleep = 0
        this.aasdk.Log.Info("Checking ${nodeName} for ${productNames.toString()} ${productProperty}")

        String productProp = null  //this.GetProductPropertyByProductName(nodeName, productName, productProperty)
        for(String oneName : productNames) {
            productProp = this.GetProductPropertyByProductName(nodeName, oneName, productProperty)
            if(productProp != null)
                break
        }

        while(productProp == null && elapsedSleep <= totalSleep) {
            this.aasdk.Log.Warn("Unable to find ${productNames.toString()} ${productProperty} on ${nodeName}")
            this.aasdk.Log.Info("Waking MA on ${nodeName} with MA")
            AResult remoteCommandOut = this.WakeUpAgent(nodeName)
            this.aasdk.Log.Debug(remoteCommandOut)

            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepInterval)} seconds and trying again...")
            elapsedSleep += sleepInterval
            Thread.sleep(sleepInterval)

            for(String oneName : productNames) {
                productProp = this.GetProductPropertyByProductName(nodeName, oneName, productProperty)
                if(productProp != null)
                    break
            }
        }

        return productProp
    }

    String getProductVersionContinuously(String nodeName, String productName, Integer sleepIntervalSeconds, Integer totalSleepSeconds) {
        return this.getProductPropertyContinuously(nodeName, productName, sleepIntervalSeconds, totalSleepSeconds, "productversion")
    }

    String getMultiProductVersionContinuously(String nodeName, String[] productNames, Integer sleepIntervalSeconds, Integer totalSleepSeconds) {
        return this.getMultiProductPropertyContinuously(nodeName, productNames, sleepIntervalSeconds, totalSleepSeconds, "productversion")
    }


    AResult UpdateVseDats(String sourceRepo, boolean deletePackageBeforeUpdate = false, boolean moveToPrevious = false) {
        if(deletePackageBeforeUpdate) {
            String deletePackageString = deletePackage("VSCANDAT1000", "DAT").result.toString()
            aasdk.Log.Info("Result deleting VSCANDAT1000 package: ${deletePackageString}")
            if(!deletePackageString.contains("true")) {
                aasdk.Log.Warn("Failed to delete VSCANDAT1000 package!")
            }
        }
        return Run(RemoteCommand: "repository.pull", sourceRepository: sourceRepo, targetBranch: "Current", moveToPrevious: moveToPrevious, productList: "VSCANDAT1000")
    }

    AResult UpdateAMCoreDats(String sourceRepo, boolean deletePackageBeforeUpdate = false, boolean moveToPrevious = false) {
        if(deletePackageBeforeUpdate) {
            String deletePackageString = deletePackage("AMCORDAT2000", "DAT").result.toString()
            aasdk.Log.Info("Result deleting AMCORDAT2000 package: ${deletePackageString}")
            if(!deletePackageString.contains("true")) {
                aasdk.Log.Warn("Failed to delete AMCORDAT2000 package!")
            }
        }
        return Run(RemoteCommand: "repository.pull", sourceRepository: sourceRepo, targetBranch: "Current", moveToPrevious: moveToPrevious, productList: "AMCORDAT2000")
    }

    AResult deleteRepository(String sourceRepo) {
        return Run(RemoteCommand: "RepositoryMgmt.deleteRepository", id: sourceRepo)
    }

    AResult deletePackage(String productId, String packageType, String branch = "Current") {
        return Run(RemoteCommand: "repository.deletePackage", productId: productId, packageType: packageType, branch: branch)
    }

    String GetAgentGuid(String nodeName) {
        String productName = "Agent"
        String productVersion = null
        try {
            def parsedJson = this.GetProductProperties(nodeName)
            productVersion = parsedJson.get(productName).get("ProductProperties").get("General.AgentGUID").get("PValue").toString()
            if(productVersion != null) {
                aasdk.Log.Info("Agent GUID for ${nodeName} is ${productVersion}")
            }
        } catch(Exception e) {
            aasdk.Log.Error("Unable to determine Agent GUID for '${productName}' on ${nodeName}: ${e.toString()}")
        }

        return productVersion
    }

    String GetExtVersion(String extName, String fullExtensionList = null) {
        String extVersion = null

        if(null == fullExtensionList) {
            AResult theRes = this.Run(RemoteCommand: "ext.list", ":output": "verbose")
            if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result.toString()) {
                String resultText = theRes.result.toString()
                if(resultText.startsWith("OK:")) {
                    resultText = resultText.replaceFirst("OK:", "")
                    fullExtensionList = resultText
                }
            } else {
                aasdk.Log.Error(theRes)
            }
        }

        if(null != fullExtensionList) {
            fullExtensionList.eachLine {oneLine ->
                ArrayList<String> extData = oneLine.tokenize("\t")
                if(extData != null && extData.size() > 0 && extData[0].toLowerCase() == extName.toLowerCase()) {
                    extVersion = extData[1].toString()
                }
            }
        }

        return extVersion
    }

    boolean uninstallProduct(String productName, ArrayList<String> machines, String packageBranch="Current", timeout=300) {
        String actionsChosen = "Uninstall"
        String now = new Date().format("yyyyMMdd-HHmmss", TimeZone.getTimeZone('UTC'))
        String deploymentName = "Uninstall-" + productName + "-" + now
        def uninstallStatus = [:]

        // Get system IDs from system names and set uninstallStatus
        ArrayList<String> systemIds = []
        machines.each { machine ->
            uninstallStatus[machine] = false
            String value = getSystemIdFromName(machine).toString()
            if(value != "-1") {
                systemIds.add(value)
            }
        }

        // Uninstall product:
        // For MA: remove system from system tree and uninstall MA
        // For other products: using deployment task
        AResult theRes
        if(productName == "EPOAGENT3000") {
            // system.delete names [uninstall] [computerIds] [inputType]
            theRes = this.Run(RemoteCommand: "system.delete", names: machines.join(","), uninstall: true, ":output": "json")
            if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
                aasdk.Log.Info("Sleeping for timeout seconds. Then check if the machine is back under system tree.")
                sleep(timeout*1000)
                // Check for uninstall
                machines.each { machineName ->
                    String value = getSystemIdFromName(machineName).toString()
                    if(value == "-1") {
                        uninstallStatus[machineName] = true
                    }
                }
            }
            else {
                aasdk.Log.Error("Error running remote command: system.delete to uninstall MA.")
                return false
            }
        } else {
            theRes = this.Run(RemoteCommand: "ProductDeployment.createProductDeploymentTask", systemIds: systemIds.join(","), deploymentName: deploymentName, productCodes: productName, packageBranches: packageBranch, actionsChosen: actionsChosen, ":output": "json")
            if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
                String resultText = theRes.result.toString()
                aasdk.Log.Info(resultText)
                if(resultText.startsWith("OK:")) {
                    resultText = resultText.replaceFirst("OK:", "")
                }
                try {
                    JsonSlurper jsonSlurper = new JsonSlurper()
                    int deploymentId = jsonSlurper.parseText(resultText)["deploymentID"]
                } catch(Exception e) {
                    aasdk.Log.Error(e.message)
                    aasdk.Log.Error(resultText)
                    return false
                }

                // Wake up agent for all the endpoints
                machines.each { machineName ->
                    aasdk.Log.Info("Waking MA on ${machineName} with MA")
                    AResult remoteCommandOut = this.WakeUpAgent(machineName)
                    aasdk.Log.Debug(remoteCommandOut)
                }

                // Check for uninstall
                long timeoutEnd = System.currentTimeSeconds() + timeout
                while(uninstallStatus.containsValue(false) && System.currentTimeSeconds() < timeoutEnd) {
                    machines.each {machineName ->
                        def productVersion = this.GetProductVersionByCode(machineName, productName)
                        if(!productVersion) {
                            uninstallStatus[machineName] = true
                        }
                    }
                    sleep(5000)
                }
            }
            else {
                aasdk.Log.Error("Error running remote command: ProductDeployment.createProductDeploymentTask")
                return false
            }
        }

        // Check for successful product uninstall
        if(uninstallStatus.containsValue(false)) {
            aasdk.Log.Info("uninstallStatus contains value: false.")
            uninstallStatus.each{ k, v -> aasdk.Log.Info("${k}:${v}") }
            return false
        } else {
            aasdk.Log.Info("uninstallStatus does not contain value: false.")
            uninstallStatus.each{ k, v -> aasdk.Log.Info("${k}:${v}") }
            return true
        }
    }

    Map installProductUsingProductDeployment(String productName, ArrayList<Machine> machineObjects, Map inputParams) {
        Expando deployParams = new Expando(
                actionsChosen: inputParams.actionsChosen ?: "Install",
                packageBranch: inputParams.packageBranch ?: "Current",
                deploymentName: inputParams.deploymentName ?: "default",
                skipProductPropsCheck: inputParams.skipProductPropsCheck ?: false,
                skipPDPercentCheck: inputParams.skipPDPercentCheck ?: false,
                nudgeMAFullProps: inputParams.nudgeMAFullProps ?: true,
                startTime: inputParams.startTime ?: System.currentTimeSeconds(),
                timeoutSecs: inputParams.timeoutSecs ?: 600,
                endTime: inputParams.startTime + inputParams.timeoutSecs,
                lastDeployStatus: inputParams.lastDeployStatus ?: [:],
                systemIds: inputParams.systemIds ?: "",
                cmdLineArgs: inputParams.cmdLineArgs ?: "",
                lastDeployTimes: inputParams.lastDeployTimes ?: [:]
        )

        def returnStatus = ["statusMessage": "", "deployStatus": [:], "deployData": [:], "deployTimes": [:]]

        // Check input values
        if(deployParams.deploymentName=="default") {
            String now = new Date().format("yyyyMMdd-HHmmss", TimeZone.getTimeZone('UTC'))
            deployParams.deploymentName = "Install-" + productName + "-" + now
        }
        int deploymentId = -1
        Map deployStatus = new TreeMap<>(String.CASE_INSENSITIVE_ORDER)
        Map deployTimestamps = new TreeMap<>(String.CASE_INSENSITIVE_ORDER)
        /*
          Choosing to resend deploy task to prior successfull nodes as well, otherwise we loose history in ePO UI as we delete earlier deploy task below
          //String[] machineNames = machineObjects.grep{machine -> !deployParams.lastDeployStatus.get(machine.getName(), false)}.collect() {it.getName()}
         */
        String[] machineNames = machineObjects.collect() {it.getName()}
        ArrayList<String> hostsNoNewEvents = machineNames
        Map deployStatusToReturn = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        deployStatusToReturn.putAll( machineObjects.collectEntries { machine -> [machine.getName(), deployParams.lastDeployStatus.get(machine.getName(), false)] } )
        deployTimestamps.putAll( machineObjects.collectEntries { machine -> [machine.getName(), deployParams.lastDeployTimes.get(machine.getName(), "0")] } )
        if(!StringUtils.isNotBlank(deployParams.systemIds)) {
            aasdk.Log.Error("installProductUsingProductDeployment | FATAL | No valid systemIds passed in deployParams")
            returnStatus["statusMessage"] = "Systems to deploy not available on ePO"
            returnStatus["deployStatus"] = deployStatusToReturn
            returnStatus["deployTimes"] = deployTimestamps
            return returnStatus
        }

        // If Client task already exists then delete it
        String taskId = getClientTaskId(deployParams.deploymentName)
        if(taskId != null) {
            aasdk.Log.Info("Attempting to delete existing ePO client task name=${deployParams.deploymentName}, id=${taskId}...")
            if(!deleteClientTask(taskId)){
                deployParams.deploymentName = deployParams.deploymentName + "-" + now
                aasdk.Log.Warn("Failed to delete existing ePO client task id=${taskId}. Continuing with new taskName=${deployParams.deploymentName}...")
            }
        }

        // Delete any existing Product Deployment entry to avoid violating of UNIQUE KEY constraint on dbo.EPOTagMT
        aasdk.Log.Info("installProductUsingProductDeployment | Checking for pre-existing deployment tasks")
        deploymentId = GetProductDeploymentTaskId(deployParams.deploymentName)
        if(deploymentId > 0) {
            DeleteProductDeploymentTask([deploymentId.toString()])
        }

        int sleepTimeSecs = 30
        aasdk.Log.StartTiming(deployParams.deploymentName)
        AResult remoteCommandOut = this.Run(RemoteCommand: "ProductDeployment.createProductDeploymentTask", systemIds: deployParams.systemIds, deploymentName: deployParams.deploymentName, productCodes: productName, packageBranches: deployParams.packageBranch, actionsChosen: deployParams.actionsChosen, commandLineParams: deployParams.cmdLineArgs, ":output": "json")
        Instant deployPushTime = Instant.now()
        if(remoteCommandOut.ResultType == Constants.RESULT_TYPE.SUCCESS && null != remoteCommandOut.result) {
            String resultText = remoteCommandOut.result.toString()
            aasdk.Log.Info("createProductDeploymentTask | ePO Response=" + resultText)
            if(resultText.startsWith("OK:")) {
                resultText = resultText.replaceFirst("OK:", "")
            }
            try {
                deploymentId = new JsonSlurper().parseText(resultText)["deploymentID"]
            } catch(Exception ex) {
                aasdk.Log.Error("createProductDeploymentTask | ePO returned invalid Json response=" + resultText + ", exception=" + ex.message)
                returnStatus["statusMessage"] = "Failed to create-start product deployment task"
                returnStatus["deployStatus"] = deployStatusToReturn
                returnStatus["deployTimes"] = deployTimestamps
                return returnStatus
            }

            // Wake up agent for all the endpoints
            aasdk.Log.Info("installProductUsingProductDeployment | Waking MA on " + machineNames.toArrayString())
            remoteCommandOut = this.WakeUpAgent(machineNames.join(","))
            if (remoteCommandOut.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                aasdk.Log.Warn("installProductUsingProductDeployment | FAILURE | WakeUpAgent got " + remoteCommandOut.properties.toMapString())
            }

            // Check Deployment Status and loop between checking for new product install events in ePO
            while (System.currentTimeSeconds() < deployParams.endTime) {
                deployStatus.putAll(getProductDeploymentStatus(deploymentId))
                aasdk.Log.Info("installProductUsingProductDeployment | deployStatus=" +
                        // Filter verbose info to only what is important
                        deployStatus.findAll{it.key.startsWith("system") || it.key == "percentComplete"}.toMapString()
                )

                // Adding timestamp for machines for whom we see a success or failure message we see a succe
                String[] taskCompleteMachines = deployStatus.get("nodeLevelStatus", [:]).findAll{ it instanceof Map.Entry && it.value =~ /(?i)(Fail|Success)/ }.keySet()
                taskCompleteMachines.each { hostname ->
                    if(deployTimestamps.get(hostname,"0") == "0")   {
                        deployTimestamps.replace(hostname, Duration.between(deployPushTime,Instant.now()).getSeconds().toString())
                    }
                }

                if (deployStatus.get("percentComplete") == "100%") {
                    aasdk.Log.Trace("installProductUsingProductDeployment | Deploy is 100% complete. Bailing early.")
                    break
                }
                if (deployStatus.get("systemsPending") == 0) {
                    aasdk.Log.Trace("installProductUsingProductDeployment | No more systems pending. Bailing early.")
                    break
                }

                if (hostsNoNewEvents.size() == 0 && deployParams.skipPDPercentCheck) {
                    /*
                     Workaround ePO/product jira EPO-6105 so we don't waste time waiting for status change when it never going to happen
                     Details: Try running SQL DB table valued function dbo.epofn_GetPrdIdVerFromPkgId() for affected products like EEPC, MACC
                     */
                    break
                } else {
                    // Check if we got new Product Install Events
                    checkProductInstallEvents(hostsNoNewEvents, productName, deployParams.startTime)
                }

                if (hostsNoNewEvents.size() > 0) {
                    // Nudge MA to send events on machines with no new events
                    aasdk.Log.Trace("checkProductInstallEvents | productCode=" + productName + " | Nudge MA to send events on machines=" + hostsNoNewEvents.toListString())
                    ArrayList<Machine> toAsk = machineObjects.findAll{ machine ->
                        hostsNoNewEvents.contains(machine.getName())
                    }
                    aasdk.Helper.cmdAgentSendEventsThreaded(toAsk)
                } else {
                    /*
                         Nudge MA to send full props if "nudgeMAFullProps" is true.
                         This helps with ePO updating the Percent complete since ePO also checks product properties
                         Note if product install reboots the endpoint this NRA execute may fail
                     */
                    if (deployParams.nudgeMAFullProps) {
                        String[] pendingMachines = deployStatus.get("nodeLevelStatus", [:]).findAll{ it instanceof Map.Entry && it.value =~ /(?i)Pending/ }.keySet()
                        aasdk.Log.Info("installProductUsingProductDeployment | Nudge MA to send Full props to ePO on " + pendingMachines.toArrayString())
                        ArrayList<Machine> toAsk = machineObjects.findAll{ machine ->
                            pendingMachines.collect{it.toUpperCase()}.contains(machine.getName().toUpperCase())
                        }
                        aasdk.Helper.cmdAgentCollectPropertiesThreaded(toAsk)
                    }
                }

                Thread.sleep(Constants.secondsToMilliseonds(sleepTimeSecs))
                sleepTimeSecs = Math.min(sleepTimeSecs + 10, 60)
            }
        } else {
            aasdk.Log.Error("Error running ePO remote command: ProductDeployment.createProductDeploymentTask | productCode=${productName}" +
                    " | deployParams=" + deployParams.toMapString() + " | remoteCommandOut=" + remoteCommandOut.properties.toMapString()
            )
            returnStatus["statusMessage"] = "Failed to create-start product deployment task"
            returnStatus["deployStatus"] = deployStatusToReturn
            returnStatus["deployTimes"] = deployTimestamps
            return returnStatus
        }

        // Final check to see if your deployed product is listed in the product list for each OS - Repeat till timeout
        deployStatus = deployStatus ?: [:]
        aasdk.Log.Info("installProductUsingProductDeployment | Done waiting for Product Deployment completion" +
                " | productCode=${productName} | skipPDPercentCheck=${deployParams.skipPDPercentCheck}" +
                " | hostsNoNewEvents=" + hostsNoNewEvents.toListString() + " | deployStatus=${deployStatus}")
        if (deployParams.skipPDPercentCheck || !deployParams.skipProductPropsCheck) {
            /*
             For deployParams.skipPDPercentCheck case (EEPC, SolidCore, ENS 10.5+ePO 5.9.1) we HAVE to verify Product Properties to confirm deploy
             Additionally, only if NOT a skipPDPercentCheck case, lets allow option to skip this check for others since ePO already checked Prod Props
             */
            sleepTimeSecs = 30
            // If MA->ePO messaging says install failed then don't bother checking props. Mostly when skipPDPercentCheck
            ArrayList<String> machinesToCheckProps = machineNames.grep { machineName ->
                deployStatus.get("nodeLevelStatus", [:]).get(machineName, "") != "Failed"
            }
            while(deployStatusToReturn.containsValue(false)) {
                machinesToCheckProps.each { machineName ->
                    // TODO: Accept an expected version and do version matching here
                    if(StringUtils.isNotEmpty(GetProductVersionByCode(machineName, productName))) {
                        deployStatusToReturn[machineName] =  true
                        if(deployTimestamps.get( machineName,"0") == "0")   {
                            deployTimestamps.replace(machineName, Duration.between(deployPushTime,Instant.now()).getSeconds().toString())
                }
                    }
                }

                // Retain only machineNames where related product props are not available
                machinesToCheckProps.retainAll { machineName ->
                    deployStatusToReturn.get(machineName) != true
                }

                if (machinesToCheckProps.size() == 0 || deployStatusToReturn.grep{it.value != true}.size() == 0) {
                    aasdk.Log.Info("installProductUsingProductDeployment | Done checking product properties | productCode=" + productName)
                    break
                } else {
                    // Nudge MA once to send full props if "nudgeMAFullProps" is true
                    if (deployParams.nudgeMAFullProps) {
                        aasdk.Log.Info("installProductUsingProductDeployment | Nudge MA to send Full props to ePO on " + machinesToCheckProps.toListString())
                        ArrayList<Machine> toAsk = machineObjects.findAll{
                            machine -> machinesToCheckProps.contains(machine.getName())
                        }
                        aasdk.Helper.cmdAgentCollectPropertiesThreaded(toAsk)
                    }
                }

                if (System.currentTimeSeconds() < deployParams.endTime) {
                    Thread.sleep(Constants.secondsToMilliseonds(sleepTimeSecs))
                    sleepTimeSecs = Math.min(sleepTimeSecs + 10, 60)
                } else {
                    aasdk.Log.Warn("Timeout waiting for productName=" + productName + " to appear in ePO product props on machines=" +
                            deployStatusToReturn.grep{ entry -> entry.value == false }.collect{ it.key }.toListString()
                    )
                    deployStatusToReturn.grep{ entry -> entry.value == false }.collect{ it.key }.each {
                        if(deployTimestamps.get(it,"0") == "0")   {
                            deployTimestamps.replace(it, Duration.between(deployPushTime,Instant.now()).getSeconds().toString())
                        }
                    }
                    returnStatus["statusMessage"] = "Timeout waiting for product props."
                    returnStatus["deployData"].put("systemsPropertyCheckTimeout", deployStatusToReturn.grep{ entry -> entry.value == false }.collect{ it.key })
                    returnStatus["deployTimes"] = deployTimestamps
                    break
                }
            }
            aasdk.Log.StopTiming(deployParams.deploymentName)
            List<String> successList=[]
            List<String> failList=[]
            List<String> pendingList=[]
            if(!deployStatusToReturn.containsValue(false)) {
                returnStatus["statusMessage"] = "Product deployment successful"
                successList.addAll(deployStatus.get("nodeLevelStatus", [:]).keySet())
            } else {
            deployStatus.get("nodeLevelStatus", [:]).each { machine ->
                    if(machine.value.toUpperCase().contains("FAIL"))
                        failList.add(machine.key.toUpperCase())
            }
                deployStatusToReturn.each { key, value ->
                    if(value) {
                        successList.add(key.toString().toUpperCase())
                    } else if(!failList.contains(key.toString().toUpperCase())) {
                        pendingList.add(key.toString().toUpperCase())
                    }
                }
            }

            returnStatus["deployStatus"] = deployStatusToReturn
            returnStatus["deployData"].put("percentComplete", deployStatus.get("percentComplete", "unknown"))
            returnStatus["deployData"].put("systemsSuccess", successList)
            returnStatus["deployData"].put("systemsFailed", failList)
            returnStatus["deployData"].put("systemsPending", pendingList)
            returnStatus["deployData"].put("systemsAll", deployStatus.get("nodeLevelStatus", [:]).keySet())
            returnStatus["deployData"].put("systemsPendingInstallEvent", hostsNoNewEvents)
            returnStatus["deployData"].put("timingName",deployParams.deploymentName)
            returnStatus["deployTimes"] = deployTimestamps
            return returnStatus
        } else if (deployStatus.get("percentComplete") == "100%") {
            // The deploy has passed ePO PD checks - props and new events!!
            aasdk.Log.Info("installProductUsingProductDeployment | SUCCESS | productCode=" + productName)
            returnStatus["statusMessage"] = "Product deployment successful"
        } else {
            // The deploy has FAILED ePO PD checks - props and new events
            if (System.currentTimeSeconds() > deployParams.endTime) {
                aasdk.Log.Warn("installProductUsingProductDeployment | TIMEOUT | productCode=" + productName)
                returnStatus["statusMessage"] = "Task timed out"
            } else {
                aasdk.Log.Warn("installProductUsingProductDeployment | FAILURE | productCode=" + productName)
                returnStatus["statusMessage"] = "Task failed"
            }
        }

        returnStatus["deployTimes"] = deployTimestamps

        List<String> successList=[]
        List<String> failList=[]
        List<String> pendingList=[]
        deployStatus.get("nodeLevelStatus", [:]).each { machine ->
            if(machine.value.toUpperCase().contains("SUCCESS"))
                successList.add(machine.key.toUpperCase())
            else if(machine.value.toUpperCase().contains("PENDING"))
                pendingList.add(machine.key.toUpperCase())
            else failList.add(machine.key.toUpperCase())
        }

        returnStatus["deployData"].put("percentComplete", deployStatus.get("percentComplete", "unknown"))
        returnStatus["deployData"].put("systemsSuccess", successList)
        returnStatus["deployData"].put("systemsFailed", failList)
        returnStatus["deployData"].put("systemsPending", pendingList)
        returnStatus["deployData"].put("systemsAll", deployStatus.get("nodeLevelStatus", [:]).keySet())
        returnStatus["deployData"].put("systemsPendingInstallEvent", hostsNoNewEvents)

        machineObjects.each { machine ->
            Map nodeLevelStatus = new TreeMap<>(String.CASE_INSENSITIVE_ORDER)
            nodeLevelStatus.putAll(deployStatus.get("nodeLevelStatus", [:]))
            returnStatus["deployStatus"].put(machine.getName(), (nodeLevelStatus.get(machine.getName(), "empty") =~ /(?i)Success/).asBoolean() )
        }
        return returnStatus
    }

    String getSystemIdFromName(String systemName) {
        int systemId = -1
        AResult theRes = this.Run(RemoteCommand: "system.find", searchText: systemName, ":output": "json")
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
            String resultText = theRes.result.toString()
            aasdk.Log.Info(resultText)
            if(resultText.startsWith("OK:")) {
                resultText = resultText.replaceFirst("OK:", "")
            }
            try {
                JsonSlurper jsonSlurper = new JsonSlurper()
                if(jsonSlurper.parseText(resultText).size() > 0) {
                    systemId = jsonSlurper.parseText(resultText)[0]["EPOComputerProperties.ParentID"]
                }
            } catch(Exception e) {
                aasdk.Log.Error(e.message)
                aasdk.Log.Error(resultText)
                return -1
            }
        }
        aasdk.Log.Info("System ID: ")
        aasdk.Log.Info(systemId)
        return systemId
    }

    boolean setMAAsciInterval(int minutes) {
        boolean retStatus = true
        ArrayList<Map> policies = this.policyFind(objectName: "CDADefault", "McAfee Agent")

        String seconds = Integer.toString(minutes*60)

        policies.each{ policy ->
            try {
                if(!modifyPolicy(policy, "PropertyService", "PropertyCollectionTimeout", Integer.toString(minutes), "PropertyCollectionTimeout: " + minutes)) {
                    retStatus &= false
                }
                if(!modifyPolicy(policy, "Network", "CheckNetworkMessageInterval", seconds, "CheckNetworkMessageInterval: " + seconds)) {
                    retStatus &= false
                }
            } catch(Exception ex) {
                aasdk.Log.Warn("Unable to set the Asci interval")
                aasdk.Log.Trace(ex.stackTrace)
                retStatus &= false
            }
        }

        return retStatus
    }

    boolean updateFirewallAdaptiveMode(boolean firewallStatus = false) {
        ArrayList<Map> policies = this.policyFind(featureName: "Firewall", typeName: "Options", objectName: "My Default", "Endpoint Security Firewall ")
        String status = "0"
        if(firewallStatus) {
            status = "1"
        }
        boolean retStatus = true
        policies.each {onePolicy ->
            if(!this.modifyPolicy(onePolicy, "8", "FWStatus", status, "FWStatus: " + status)) {
                retStatus = false
            }
        }
        aasdk.Log.Debug("retStatus: ${retStatus}")
        return retStatus
    }

    ArrayList<Map> policyFind(Map kwargs, String searchText) {
        ArrayList<Map> matchingPolicies = new ArrayList<Map>()
        AResult theRes = this.Run(RemoteCommand: "policy.find", searchText: searchText, ":output": "json")

        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
            String resultText = theRes.result.toString()
            if(resultText.startsWith("OK:")) {
                resultText = resultText.replaceFirst("OK:", "")
            }
            try {
                JsonSlurper jsonSlurper = new JsonSlurper()
                matchingPolicies = (ArrayList<Map>) jsonSlurper.parseText(resultText)
            } catch(Exception e) {
                aasdk.Log.Error(e.message)
                aasdk.Log.Error(resultText)
                return new ArrayList<Map>()
            }

        }

        return matchingPolicies.findAll {
            if(kwargs.every {key, value -> it.containsKey(key) && value == it[key]}) {
                return it
            }
        }
    }

    boolean assignPolicyToMachine(Map policyToAssign, String machine) {
        AResult theRes = this.Run(RemoteCommand: "policy.assignToSystem", names: machine, productId: policyToAssign.get("productId").toString(), typeId: policyToAssign.get("typeId").toString(), objectId: policyToAssign.get("objectId").toString(), resetInheritance: false, ":output": "json")
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && theRes.result.toString().contains("Assign policy succeeded")){
            aasdk.Log.Info("policyName=${policyToAssign.get("objectName")} - ${machine} - " + theRes.message + " ")
            return true
        }
        else {
            aasdk.Log.Info("policyName=${policyToAssign.get("objectName")} assignment to ${machine} failed.")
            return false
        }
    }

    private boolean modifyPolicy(Map policy, String sectionName, String settingName, String settingValue, String verificationMsg) {
        AResult theRes = this.Run(RemoteCommand: "mis.modifyPolicy", policyID: policy.get("objectId").toString(), sectionName: sectionName, settingName: settingName, settingValue: settingValue)
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            if(theRes.result && theRes.result.toString().contains(verificationMsg)) {
                aasdk.Log.Info("policyName=${policy.get("objectName")} updated ${theRes.message}")
                return true
            } else {
                aasdk.Log.Error("Error when attempting to update policyName=${policy.get("objectName")} ${theRes.message} ${theRes.result}")
                return false
            }
        }
        return false
    }

    boolean disableMDEViaPolicy(String policyName = "My Default") {
        ArrayList<Map> policies = this.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: policyName, "EEADMIN_1000")
        //aasdk.Log.Debug("list of policies" + policies)
        boolean editStatus = false
        policies.each {onePolicy ->
            aasdk.Log.Debug("debug..." + onePolicy)
            editStatus = this.modifyPolicy(onePolicy, "General", "EnableEncryption", "false", "EnableEncryption: false")
        }
        return (editStatus)
    }

    boolean updateMDEDriveEncryptionPolicies(String policyName = "My Default") {
        ArrayList<Map> policies = this.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: policyName, "EEADMIN_1000")
        //aasdk.Log.Debug("list of policies" + policies)
        boolean firstCall = false
        boolean secondCall = false
        boolean thirdCall = false
        boolean fourthCall = false
        policies.each {onePolicy ->
            aasdk.Log.Debug("debug..." + onePolicy)
            firstCall = this.modifyPolicy(onePolicy, "Encryption", "Encrypt", "All Disks", "EnableEncryption: true")
            secondCall = this.modifyPolicy(onePolicy, "LogOnEndPointEncryption", "InactivityTimeoutMins", "1", "InactivityTimeoutMins: 1")
            thirdCall = this.modifyPolicy(onePolicy, "LogOnEndPointEncryption", "AddLocalDomainUsers", "true", "AddLocalDomainUsers: true")
            fourthCall = this.modifyPolicy(onePolicy, "Encryption", "SkipUnusedSectors", "true", "SkipUnusedSectors: true")
        }

        return (firstCall && secondCall && thirdCall && fourthCall)
    }

    boolean addMDEUser(String policyName = "My Default"){
        ArrayList<Map> policies = this.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: policyName, "EEADMIN_1000")
        //aasdk.Log.Debug("list of policies" + policies)
        boolean toReturn = true
        policies.each {onePolicy ->
            //aasdk.Log.Debug("debug..." + onePolicy)
            toReturn &= this.modifyPolicy(onePolicy, "LogOnEndPointEncryption", "InactivityTimeoutMins", "1", "InactivityTimeoutMins: 1")
            toReturn &= this.modifyPolicy(onePolicy, "LogOnEndPointEncryption", "AddLocalDomainUsers", "true", "AddLocalDomainUsers: true")
        }

        return (toReturn)
    }

    boolean disableMDEPrebootScreen(String policyName = "My Default") {
        ArrayList<Map> policies = this.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: policyName, "EEADMIN_1000")
        //aasdk.Log.Debug("list of policies" + policies)
        boolean toReturn = false
        policies.each {onePolicy ->
            //aasdk.Log.Debug("debug..." + onePolicy)
            toReturn = this.modifyPolicy(onePolicy, "LogOnEndPointEncryption", "AutomaticBootingEnabled", "true", "AutomaticBootingEnabled: true")
        }

        return (toReturn)
    }

    boolean mdeUseOnlyUsedSectorsForEncryption(String policyName = "My Default") {
        ArrayList<Map> policies = this.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: policyName, "EEADMIN_1000")
        boolean toReturn = false
        policies.each {onePolicy ->
            toReturn = this.modifyPolicy(onePolicy, "Encryption", "SkipUnusedSectors", "true", "SkipUnusedSectors: true")
        }
        return (toReturn)
    }

    boolean setMNEEncryptUsedSpaceOnly(String policyName = "My Default") {
        ArrayList<Map> policies = this.policyFind(featureName: "Policy", typeName: "BitLocker Product Settings", objectName: policyName, "MNE_____META")
        boolean toReturn = false
        policies.each {onePolicy ->
            toReturn = this.modifyPolicy(onePolicy, "BitLockerAdvanced_V4", "EncryptUsedSpaceFixed", "1", "EncryptUsedSpaceFixed: 1")
            toReturn &= this.modifyPolicy(onePolicy, "BitLockerAdvanced_V4", "EncryptUsedSpaceOS", "1", "EncryptUsedSpaceOS: 1")
        }
        return (toReturn)
    }

    boolean updateMAPoliciesToSetRebootDuringProductDeployment(String policyName = "My Default",  boolean allowReboot = true, String typeName = "General") {
        String rebootTimeOut
        if(allowReboot) {
            rebootTimeOut = "10"
        } else {
            rebootTimeOut = "-1"
        }

        boolean toReturn = true
        ArrayList<Map> policies = this.policyFind(featureName: "McAfee Agent", typeName: typeName, objectName: policyName, "EPOAGENTMETA")

        if(policies.isEmpty()) {
            aasdk.Log.Warn("Policy not found.")
            toReturn = false
        } else {
            policies.each {onePolicy ->
                aasdk.Log.Debug("debug..." + onePolicy)
                toReturn &= this.modifyPolicy(onePolicy, typeName, "RebootTimeOut", rebootTimeOut, "RebootTimeOut: " + rebootTimeOut)
                toReturn &= this.modifyPolicy(onePolicy, "UpdaterService", "RebootTimeOut", rebootTimeOut, "RebootTimeOut: " + rebootTimeOut)
            }
        }

        return (toReturn)
    }

    boolean enableMADetailedLogging(String policyName = "My Default",  String typeName = "General") {
        boolean toReturn = true
        ArrayList<Map> policies = this.policyFind(featureName: "McAfee Agent", typeName: typeName, objectName: policyName, "EPOAGENTMETA")

        if(policies.isEmpty()) {
            aasdk.Log.Warn("Policy not found.")
            toReturn = false
        } else {
            policies.each {onePolicy ->
                aasdk.Log.Debug("debug..." + onePolicy)
                toReturn &= this.modifyPolicy(onePolicy, "AgentLogging", "bVerbose", "1", "bVerbose: 1")
                toReturn &= this.modifyPolicy(onePolicy, "AgentLogging", "LogSizeLimit", "20", "LogSizeLimit: 20")
                toReturn &= this.modifyPolicy(onePolicy, "General", "bAllowMcTrayRDP", "1", "bAllowMcTrayRDP: 1")
                toReturn &= this.modifyPolicy(onePolicy, "LoggerService", "bVerbose", "1", "bVerbose: 1")
                toReturn &= this.modifyPolicy(onePolicy, "LoggerService", "LogSizeLimit", "20", "LogSizeLimit: 20")
                toReturn &= this.modifyPolicy(onePolicy, "LoggerService", "LogFilterPattern", "*.Debug", "")
            }
        }

        return (toReturn)
    }

    boolean enableOrDisablePeerToPeerCommunication(String policyName = "My Default", String typeName = "General", boolean disablePeer = true) {
        String enableClient
        String enableServing
        if(disablePeer) {
            enableClient = "0"
            enableServing = "0"
        } else {
            enableClient = "1"
            enableServing = "1"
        }

        boolean toReturn = true
        ArrayList<Map> policies = this.policyFind(featureName: "McAfee Agent", typeName: typeName, objectName: policyName, "EPOAGENTMETA")

        if(policies.isEmpty()) {
            aasdk.Log.Warn("Policy not found.")
            toReturn = false
        } else {
            policies.each {onePolicy ->
                aasdk.Log.Debug("debug..." + onePolicy)
                toReturn &= this.modifyPolicy(onePolicy, "P2pService", "EnableClient", enableClient, "EnableClient: " + enableClient)
                toReturn &= this.modifyPolicy(onePolicy, "P2pService", "EnableServing", enableServing, "EnableServing: " + enableServing)
            }
        }

        return (toReturn)
    }

    boolean assignPolicyToSystems(String policyName, String featureName, String polcyProductType, String policyType, String machineNames) {

        boolean toReturn = true
        ArrayList<Map> policies = this.policyFind(featureName: featureName, typeName: policyType, objectName: policyName, polcyProductType)

        if(policies.isEmpty()) {
            aasdk.Log.Warn("Policy not found.")
            toReturn = false
        } else {
            policies.each {onePolicy ->
                aasdk.Log.Debug("debug..." + onePolicy)
                if(!this.assignPolicyToMachine(onePolicy, machineNames)) {
                    aasdk.Log.Error("applying policy ${policyName} to systems ${machineNames} Failed")
                    toReturn = false
                } else {
                    aasdk.Log.Info("applying policy ${policyName} to systems ${machineNames} succeeded")
                }
            }
        }

        return (toReturn)
    }

    boolean assignPolicyToGroup(String policyName, String featureName, String polcyProductType, String policyType, String groupName) {

        boolean toReturn = true

        Integer groupId = this.getGroupId(groupName)
        if(groupId < 0){
            aasdk.Log.Error("group id is not valid ${groupId}")
            return false
        }
        ArrayList<Map> policies = this.policyFind(featureName: featureName, typeName: policyType, objectName: policyName, polcyProductType)

        if(policies.isEmpty()) {
            aasdk.Log.Warn("Policy not found.")
            toReturn = false
        } else {
            policies.each {onePolicy ->
                aasdk.Log.Debug("debug..." + onePolicy)
                AResult theRes = this.Run(RemoteCommand: "policy.assignToGroup", groupId: groupId, productId: onePolicy.get("productId"), typeId: onePolicy.get("typeId"), objectId: onePolicy.get("objectId"), resetInheritance: false, ":output": "json")
                if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && theRes.result.toString().contains("true")) {
                    aasdk.Log.Info("applying policy ${policyName} to groupName ${groupName} succeeded with result ${theRes.result}")
                } else {
                    aasdk.Log.Error("applying policy ${policyName} to systems ${groupName} Failed with result ${theRes.result}")
                    toReturn = false
                }
            }
        }

        return (toReturn)
    }


    ArrayList<String> getPackageListFromEpo(String productCode) {
        ArrayList<String> packageData = new ArrayList<>()
        AResult theRes = this.Run(RemoteCommand: "repository.findPackages", "searchText": productCode)
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
            String resultText = theRes.result
            if(resultText.startsWith("OK:")) {
                resultText = resultText.replaceFirst("OK:", "")
                //Check for the desired pattern in each line
                //noinspection GroovyMissingReturnStatement
                resultText.eachLine {oneLine ->
                    if(oneLine =~ /productDetectionProductVersion/) {
                        packageData.add(oneLine.replaceAll(" ", "").toString())
                    }
                    if(oneLine =~ /buildNumber/) {
                        packageData.add(oneLine.replaceAll(" ", "").toString())
                    }
                }
            }
        } else {
            aasdk.Log.Error(theRes.ResultType)
            aasdk.Log.Error("${productCode} is missing from ePO")
            return null
        }
        return packageData
    }

    String GetFullExtList() {

        String fullExtensionList = null
        AResult theRes = this.Run(RemoteCommand: "ext.list", ":output": "verbose")
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
            String resultText = theRes.result
            if(resultText.startsWith("OK:")) {
                resultText = resultText.replaceFirst("OK:", "")
                fullExtensionList = resultText
            } else {
                aasdk.Log.Error(theRes)
            }
        }
        return fullExtensionList
    }

    String getMasterRepoKeyFromProductCodeAndParameters(String productCode, Map params, String key) {
        ArrayList<HashMap<String, String>> packageMap = this.getPackageMapFromEpo(productCode)
        return parseKeyValuesFromPackageMap(packageMap, params, key)
    }

    String parseKeyValuesFromPackageMap(ArrayList<HashMap<String, String>> packageMap, Map params, String key) {
        if(null == packageMap || packageMap.isEmpty()) {
            aasdk.Log.Error("Getting information from epo master repository failed")
            return null
        } else {
            aasdk.Log.Info("map from epo is ${packageMap}")
        }
        String value = null

        packageMap.each {oneMap ->
            // TODO: In trunk, the 'if' statement should maybe look like this: if(null != value && compareMaps(params, oneMap))
            if(compareMaps(params, oneMap)) {
                aasdk.Log.Debug("values from oneMap ${oneMap} matches with what is in ${params}")
                if(oneMap.containsKey(key) && "" != oneMap[key]) {
                    aasdk.Log.Debug("returning key:value pair ${key}:${oneMap[key]}")
                    value = oneMap[key]
                } else {
                    aasdk.Log.Error("${key} doesn't exist in ${oneMap}")
                }
            }
        }
        return value
    }

    private boolean compareMaps(Map source, Map target) {
        for(e in source) {
            if(target.containsKey(e.key)) {
                aasdk.Log.Trace(target[e.key] + " : " + e.value)
                if(target[e.key] == e.value) {
                    aasdk.Log.Trace("PASS:Found extVersion = " + e.key + " : " + target[e.key])
                } else {
                    aasdk.Log.Debug("FAILED: Wrong version installed, Found version = " + e.key + " : " + target[e.key])
                    aasdk.Log.Debug("Instead of version = " + e.key + ":" + source[e.key])
                    return false
                }
            } else {
                return false
            }
        }
        return true
    }

    String getProductNameFromMasterRepoByProductCodeAndVersion(String productCode, String detectionVersion) {
        String productName

        Map<String, String> argsToMatch = [:]

        argsToMatch.put("productID", productCode)
        argsToMatch.put("productDetectionProductVersion", detectionVersion)

        productName = this.getMasterRepoKeyFromProductCodeAndParameters(productCode, argsToMatch, "productName")

        if(null == productName) {
            aasdk.Log.Trace("productName (${productName}) was null... so no dice, kid.")
        }

        return productName
    }

    String getProductVersionFromMasterRepoByProductCodeAndBranch(String productCode, String branch, boolean clientTask = false) {
        String fullVersion = null
        if(null == branch || "" == branch) {
            branch = "Current"
        }

        Map<String, String> argsToMatch = [:]

        argsToMatch.put("productID", productCode)
        argsToMatch.put("packageBranch", branch)

        String strVersion = this.getMasterRepoKeyFromProductCodeAndParameters(productCode, argsToMatch, "productDetectionProductVersion")
        String strBuild = this.getMasterRepoKeyFromProductCodeAndParameters(productCode, argsToMatch, "buildNumber")

        if(null != strVersion && null != strBuild) {
            // Set the fullVersion
            fullVersion = strVersion
            if("" != strBuild) {
                if(clientTask) {
                    fullVersion += "${strBuild}"
                } else {
                    fullVersion += ".${strBuild}"
                }
            }
        } else {
            aasdk.Log.Trace("strVersion (${strVersion}) or strBuild (${strBuild}) are null... so no dice, kid.")
        }

        // DLP, for whatever reason, seems to prefer the full four-tuple version when creating a client task.  Who knew?
        if(clientTask && strVersion.tokenize(".").size() == 4) {
            // Handle the 4-tuple case (DLP)
            fullVersion = strVersion
        }

        // Handle the case for AMCORDAT2000's buildNumber value being forever blank.
        if (null != strVersion && productCode.contains("AMCORDAT2000")) {
            fullVersion = strVersion
            aasdk.Log.Trace("fullVersion is the strVersion (${strVersion}) cuz strBuild is expected to be (${strBuild}).")
        }

        return fullVersion
    }

    ArrayList getAllPackageMapFromEpoInBranch(ArrayList<HashMap<String, String>> packageMap, Map params) {
        ArrayList<HashMap<String, String>> packageMapByBranch = new ArrayList()
        if(null == packageMap || packageMap.isEmpty()) {
            aasdk.Log.Error("Getting information from epo master repository failed")
            return packageMapByBranch
        } else {
            aasdk.Log.Info("map from epo is ${packageMap}")
        }

        // for each package in tbe map, see if it has the correct branch, then add it to the list to return

        packageMap.each {oneMap ->
            // TODO: In trunk, the 'if' statement should maybe look like this: if(null != value && compareMaps(params, oneMap))
            if(compareMaps(params, oneMap)) {
                aasdk.Log.Debug("values from oneMap ${oneMap} matches with what is in ${params}")
                packageMapByBranch.add(oneMap)
            }
        }
        return packageMapByBranch
    }

    ArrayList getProductsFromMasterRepoByBranch(String branch, boolean clientTask = false) {
        if(null == branch || "" == branch) {
            branch = "Current"
        }

        Map<String, String> argsToMatch = [:]

        argsToMatch.put("packageBranch", branch)

        ArrayList<HashMap<String, String>> packageMap = this.getAllPackageMapFromEpo()

        ArrayList<HashMap<String, String>> branchPackageMap = this.getAllPackageMapFromEpoInBranch(packageMap, argsToMatch)

        return branchPackageMap
    }

    boolean addRegisteredLDAPServer(Machine ePOMachine) {
        boolean retStatus = false
        Credential ldapCreds = ePOMachine.getCredentials()
        String domain = ldapCreds.getDomain()
        String username = ldapCreds.getUsername()
        String password = ldapCreds.getPassword()

        // If LDAP server already exists, then remove the existing server
        aasdk.Log.Info("Checking to see if LDAP already exists.")
        AResult theRes = this.Run(RemoteCommand: "rs.rm-server", name: "ldap-" + aasdk.Config.podNumber)
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            aasdk.Log.Info("Existing LDAP server removed.")
        }
        else {
            aasdk.Log.Error("Failed to remove existing LDAP.")
            aasdk.Log.Error("Error " + theRes.result + " " + theRes.message)
        }

        aasdk.Log.Info("Adding a new LDAP server.")
        String domainAltered = aasdk.Config.getDomainShortname(domain)
        aasdk.Log.Info("Domain short-name: "+domainAltered)

        //Old: theRes = this.Run(RemoteCommand: "mis.addRegisteredServer", name: "ldap-" + aasdk.Config.podNumber, desc: "Added by AASDK.", type: "ldap", protocol: "https", serverAddress: domain, userName: domain.replaceAll(".lab", "") + "\\" + username, password: password, ldapType: "activeDirectory", domainName: domain, chaseReferrals: "false", serverNameType: "domain")
        theRes = this.Run(RemoteCommand: "mis.addRegisteredServer", name: "ldap-" + aasdk.Config.podNumber, desc: "Added by AASDK.", type: "ldap", protocol: "https", serverAddress: domain, userName: domainAltered + "\\" + username, password: password, ldapType: "activeDirectory", domainName: domain, chaseReferrals: "false", serverNameType: "domain")

        String resultText = theRes.result
        if(resultText && resultText.startsWith("Error 0 :")) {
            resultText = resultText.replaceFirst("Error 0 :", "")
            if(resultText.isAllWhitespace()) {
                aasdk.Log.Info("Result from running remote command mis.addRegisteredServer: " + theRes.result.toString() + ", message:" + theRes.message)
                retStatus = true
            }
        } else if(resultText && resultText.startsWith("OK:") && resultText.contains("created RegisteredServer")) {
            aasdk.Log.Info("mis.addRegisteredServer remote command result: " + theRes.result + ", message:" + theRes.message)
            retStatus = true
        } else {
            aasdk.Log.Error("Error from running remote command mis.addRegisteredServer, result: " + theRes.result.toString() + ", message:" + theRes.message)
        }

        aasdk.Log.Info("Sync. LDAP Server.")
        theRes = this.Run(RemoteCommand: "EEADMIN.SyncLdapRegisteredServersCmd")
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            resultText = theRes.result
            aasdk.Log.Info("EEADMIN.SyncLdapRegisteredServersCmd remote command result:" + theRes.result + ", message: " + theRes.message)
            if(resultText.startsWith("Error 0 :")) {
                resultText = resultText.replaceFirst("Error 0 :", "").replace("null", "")
                if(resultText.isAllWhitespace()) {
                    aasdk.Log.Info("EEADMIN.SyncLdapRegisteredServersCmd Succeeded")
                }
            }
        }
        else {
            aasdk.Log.Error("Error from running remote command EEADMIN.SyncLdapRegisteredServersCmd, result:" + theRes.result + ", message: " + theRes.message)
        }

        return retStatus
    }

    boolean runServerTaskByName(String taskName) {
        boolean ret=false
        try {
            String taskUID = getServerTaskUID(taskName)
            if (taskUID!=null) {
                ret = runServerTaskId(taskUID)
            }
        } catch (AssertionError ae) {
            aasdk.Log.Warn("getServerTaskUID for ePO task '${taskName}' threw an assertion: ${ae.toString()}")
        }
        return ret
    }

    boolean runServerTaskByTaskName(String taskName) {
        boolean retStatus = false
        AResult theRes = this.Run(RemoteCommand: "scheduler.runServerTask", taskName: taskName)
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
            String resultText = theRes.result
            if(resultText.startsWith("OK:")) {
                aasdk.Log.Info("result from running remote command scheduler.runServerTask with task log id" + theRes.result + " " + theRes.message + " ")
                retStatus = true
            }
        } else {
            aasdk.Log.Error("Error " + theRes.result + " " + theRes.message)
            retStatus = false
        }

        return retStatus
    }

    boolean runServerTaskId(String taskId) {
        boolean retStatus = false
        try {
            AResult theRes = this.Run(RemoteCommand: "scheduler.runServerTask", taskId: taskId)
            if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
                String resultText = theRes.result
                if(resultText.startsWith("OK:")) {
                    aasdk.Log.Info("result from running remote command scheduler.runServerTask " + theRes.result + " " + theRes.message + " ")
                    retStatus = true
                }
            } else {
                aasdk.Log.Error("Error " + theRes.result + " " + theRes.message)
                retStatus = false
            }
        } catch (Exception ex) {
            aasdk.Log.Trace("Exception executing taskId ${taskId}", ex)
        }

        return retStatus
    }
    boolean waitForAllServerTasks() {
        int totalSleepMS = Constants.minutesToMilliseconds(10) //Realistically, this can take about 7-8 minutes for server backup/restore tasks
        int sleepIntervalMS = Constants.secondsToMilliseonds(30)
        int elapsedSleepMS = 0

        this.aasdk.Log.Info("Wating for all running server tasks to finish on EPO: ${m_epoHostName}")
        AResult remoteCommand = this.Run(RemoteCommand: "scheduler.listRunningServerTasks")
        while ((remoteCommand.ResultType != Constants.RESULT_TYPE.SUCCESS || !(remoteCommand.result.toString().replaceAll("[^A-Za-z0-9]", "").toLowerCase() == "ok")) && elapsedSleepMS <= totalSleepMS )  {
            this.aasdk.Log.Warn("Waiting for server tasks to finish on machine: ${m_epoHostName}")
            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepIntervalMS)} seconds and trying again...")
            elapsedSleepMS += sleepIntervalMS
            Thread.sleep(sleepIntervalMS)
            remoteCommand = this.Run(RemoteCommand: "scheduler.listRunningServerTasks")
        }

        if(elapsedSleepMS > totalSleepMS){
            this.aasdk.Log.Error("Running tasks were not finished within sleep time of ${totalSleepMS}ms on epo ${m_epoHostName}")
            return false
        } else {
            this.aasdk.Log.Info("No running tasks Found on ${m_epoHostName}")
            return true
        }
    }

    boolean waitForSystemInSystemTree(Machine theMachine) {
        String machineName = theMachine.getName()
        int totalSleepMS = Constants.minutesToMilliseconds(6)
        int sleepIntervalMS = Constants.secondsToMilliseonds(30)
        int elapsedSleepMS = 0

        this.aasdk.Log.Info("Ensuring ${machineName} appears in EPO System Tree")
        AResult remoteCommandOut = this.FindSystem(machineName)
        this.aasdk.Log.Info("remoteCommandOut is ${remoteCommandOut} and ${remoteCommandOut.result}")
        while ((remoteCommandOut.ResultType != Constants.RESULT_TYPE.SUCCESS || !(remoteCommandOut.result.toString().toLowerCase().contains("system name: ${machineName.toLowerCase()}"))) && elapsedSleepMS <= totalSleepMS )  {
            this.aasdk.Log.Warn("Unable to find ${machineName} in ePO System Tree")
            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepIntervalMS)} seconds and trying again...")
            elapsedSleepMS += sleepIntervalMS
            Thread.sleep(sleepIntervalMS)
            remoteCommandOut = this.FindSystem(machineName)
            if (remoteCommandOut.ResultType != Constants.RESULT_TYPE.SUCCESS && elapsedSleepMS >= totalSleepMS.intdiv(2).intValue()) {
                theMachine.cmdAgentCollectProperties()
            }
        }

        if(elapsedSleepMS > totalSleepMS){
            this.aasdk.Log.Error("Could not find ${machineName} in the EPO System Tree, instead found this ${remoteCommandOut}")
            return false
        } else {
            this.aasdk.Log.Info("Found ${machineName} in the EPO System Tree")
            return true
        }
    }

    @Deprecated
    boolean waitForSystemInTree(Machine theMachine) {
        String machineName = theMachine.getName()
        int totalSleepMS = Constants.minutesToMilliseconds(6)
        int sleepIntervalMS = Constants.secondsToMilliseonds(30)
        int elapsedSleepMS = 0

        this.aasdk.Log.Info("Ensuring ${machineName} appears in EPO System Tree")
        AResult remoteCommandOut = this.FindSystem(machineName)
        while (remoteCommandOut.ResultType != Constants.RESULT_TYPE.SUCCESS && elapsedSleepMS <= totalSleepMS) {
            this.aasdk.Log.Warn("Unable to find ${machineName} in ePO System Tree")
            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepIntervalMS)} seconds and trying again...")
            elapsedSleepMS += sleepIntervalMS
            Thread.sleep(sleepIntervalMS)
            remoteCommandOut = this.FindSystem(machineName)
            if (remoteCommandOut.ResultType != Constants.RESULT_TYPE.SUCCESS && elapsedSleepMS >= totalSleepMS.intdiv(2).intValue()) {
                theMachine.cmdAgentCollectProperties()
            }
        }
        if(Constants.RESULT_TYPE.SUCCESS == remoteCommandOut.ResultType) {
            this.aasdk.Log.Info("Found ${machineName} in the EPO System Tree")
            return true
        }

        this.aasdk.Log.Error("Unable to find ${machineName} in the EPO System Tree")
        return false
    }

    boolean waitForTagOnSystem(Machine theMachine, String tagName, int totalSleepMinutes = 6) {
        String machineName = theMachine.getName()
        int totalSleepMS = Constants.minutesToMilliseconds(totalSleepMinutes)
        int sleepIntervalMS = Constants.secondsToMilliseonds(30)
        int elapsedSleepMS = 0

        this.aasdk.Log.Info("Ensuring ${machineName} is tagged with ${tagName} in ePO")
        String tagsString = this.FindSystemProp(machineName, "EPOLeafNode.Tags")
        while((null == tagsString || !tagsString.contains(tagName)) && elapsedSleepMS <= totalSleepMS) {
            this.aasdk.Log.Debug("Unable to find '${tagName}' tag on ${machineName}")
            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepIntervalMS)} seconds and trying again...")
            elapsedSleepMS += sleepIntervalMS
            Thread.sleep(sleepIntervalMS)
            tagsString = this.FindSystemProp(machineName, "EPOLeafNode.Tags")
        }

        if(null != tagsString && tagsString.contains(tagName)) {
            this.aasdk.Log.Info("${this.getClass().getSimpleName()} ${machineName} is tagged with '${tagName}'")
            return true
        } else {
            this.aasdk.Log.Error("${this.getClass().getSimpleName()} ${machineName} is NOT tagged with '${tagName}'")
        }
        return false
    }

    boolean waitForTieServerHealth(int totalSleepMinutes = 10) {
        int totalSleepMS = Constants.minutesToMilliseconds(totalSleepMinutes)
        int sleepIntervalMS = Constants.secondsToMilliseonds(30)
        int elapsedSleepMS = 0

        this.aasdk.Log.Info("Ensuring Tie Server status is OK")

        String statusReport = TieGetHealth()
        JsonSlurper jsonSlurper = new JsonSlurper()
        Map statusMap = jsonSlurper.parseText(statusReport) as Map
        this.aasdk.Log.Info(statusMap.get('status'))

        while((null == statusMap.get('status') || statusMap.get('status') != "OK") && elapsedSleepMS <= totalSleepMS) {
            this.aasdk.Log.Debug("Tie server has not reported status as OK")
            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepIntervalMS)} seconds and trying again...")
            elapsedSleepMS += sleepIntervalMS
            Thread.sleep(sleepIntervalMS)
            statusReport = TieGetHealth()
            statusMap = jsonSlurper.parseText(statusReport) as Map
        }

        if(statusMap.get('status') == "OK") {
            this.aasdk.Log.Info("Tie Server status was OK")
            return true
        } else {
            this.aasdk.Log.Error("Tie Server status was not OK")
            this.aasdk.Log.Error(statusReport)
        }
        return false
    }

    boolean waitForDxlBrokerConnected(int totalSleepMinutes = 30) {
        int totalSleepMS = Constants.minutesToMilliseconds(totalSleepMinutes)
        int sleepIntervalMS = Constants.secondsToMilliseonds(30)
        int elapsedSleepMS = 0

        this.aasdk.Log.Info("Ensuring Dxl Client for ePO reports that it is connected in ePO")

        String statusReport = DxlClientGetStatusReport()

        while((null == statusReport || !statusReport.contains("connected: true")) && elapsedSleepMS <= totalSleepMS) {
            this.aasdk.Log.Debug("Dxl Client has not reported that it is connected")
            this.aasdk.Log.Debug(statusReport)
            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepIntervalMS)} seconds and trying again...")
            elapsedSleepMS += sleepIntervalMS
            Thread.sleep(sleepIntervalMS)
            statusReport = DxlClientGetStatusReport()
        }

        if(statusReport.contains("connected: true")) {
            this.aasdk.Log.Info("Dxl Client for ePO reported that it was connected to a Broker")
            return true
        } else {
            this.aasdk.Log.Error("Dxl Client for ePO failed to report that it was connected to a Broker")
            this.aasdk.Log.Error(statusReport)
        }
        return false
    }

    Boolean getDxlBrokerStatus(Integer totalSleepMinutes = 30) {
        this.aasdk.Log.Info("Ensuring Dxl Broker is connected ")
        int totalSleepMS = Constants.minutesToMilliseconds(totalSleepMinutes)
        int sleepIntervalMS = Constants.secondsToMilliseonds(30)
        int elapsedSleepMS = 0
        String res
        AResult result = Run([RemoteCommand: "DxlClient.queryBrokerRegistry"])
        res = result.result.toString()

        while((null == res || !res.contains("status: CONNECTED")) && elapsedSleepMS <= totalSleepMS) {
            this.aasdk.Log.Debug("Dxl Broker has not reported that it is connected")
            this.aasdk.Log.Debug(res)
            this.aasdk.Log.Info("Sleeping ${Constants.millisecondsToSeconds(sleepIntervalMS)} seconds and trying again...")
            elapsedSleepMS += sleepIntervalMS
            Thread.sleep(sleepIntervalMS)
            result = Run([RemoteCommand: "DxlClient.queryBrokerRegistry"])
            res = result.result.toString()
        }

        if(res.contains("status: CONNECTED")) {
            this.aasdk.Log.Info("Dxl Broker status is CONNECTED")
            return true
        } else {
            this.aasdk.Log.Error("Dxl Broker status is not connected")
            this.aasdk.Log.Error(res)
        }
        return false
    }


    boolean applyTagToClients(String clientName, String tagName) {
        boolean retStatus = false
        AResult theRes = this.Run(RemoteCommand: "system.applyTag", names: clientName, tagName: tagName)
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
            String resultText = theRes.result
            if(resultText.startsWith("OK:")) {
                aasdk.Log.Info("result from running remote command system.applyTag" + theRes.result + " " + theRes.message + " ")
                retStatus = true
            }
        } else {
            aasdk.Log.Error("Error " + theRes.result + " " + theRes.message)
            retStatus = false
        }

        return retStatus
    }

    boolean dxlClientUpdatePolicy() {
        boolean retStatus = false
        AResult theRes = this.Run(RemoteCommand: "dxl.client.updatePolicy")
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS && null != theRes.result) {
            String resultText = theRes.result
            if(resultText.startsWith("OK:")) {
                aasdk.Log.Info("result from running remote command dxl.client.updatePolicy" + theRes.result + " " + theRes.message + " ")
                retStatus = true
            }
        } else {
            aasdk.Log.Error("Error " + theRes.result + " " + theRes.message)
            retStatus = false
        }
        return retStatus
    }


    boolean startePOService(ArrayList<Machine> ePOMachines) {
        ArrayList<String> epoSplitVBP = new ArrayList<String>()
        String epoVersionBuildPackage = aasdk.Config.getVersionBuildPackage("EPO")
        if(null != epoVersionBuildPackage) {
            epoSplitVBP = epoVersionBuildPackage.tokenize(".")
        }
        if(epoSplitVBP.size() != 5) {
            throw new Exception("Cannot determine ePO version: ${epoVersionBuildPackage}  Split: ${epoSplitVBP.size()}")
        }

        String epo_version = epoSplitVBP[0] + "." + epoSplitVBP[1] + "." + epoSplitVBP[2]
        boolean overallSuccess = true
        //String epoServiceName = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(ePOMachine.getOSLanguage(),"EPOSERVER")

        ePOMachines.each {oneEpo ->
            String epoApplicationName = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(oneEpo.getOSLanguage(),"EPOAPPLICATION")
            epoApplicationName = epoApplicationName.replace("!!version",epo_version)

            aasdk.Log.Info("Waiting for McAfee ePolicy Orchestrator* services to be started")
            AResult startedServices = oneEpo.execute("net start", 5, true)
            if(!startedServices.getStdOut().contains("McAfee ePolicy Orchestrator")) {
                startedServices = oneEpo.execute("net start \"${epoApplicationName}\"", 130, true)
                if(startedServices.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    overallSuccess = false
                }
                long maxTimeoutMS = Constants.secondsToMilliseonds(600)
                long elapsedTimeoutMS = 0
                while(!startedServices.getStdOut().contains("McAfee ePolicy Orchestrator") && !startedServices.getStdOut().contains("${epoApplicationName}") && elapsedTimeoutMS < maxTimeoutMS) {
                    aasdk.Log.Debug("Sleeping 15 more seconds waiting for ePO Application Server to start...")
                    elapsedTimeoutMS += Constants.secondsToMilliseonds(15)
                    Thread.sleep(Constants.secondsToMilliseonds(15))
                    startedServices = oneEpo.execute("net start", 5, true)
                }
            }

        }

        return overallSuccess
    }

    public ArrayList<HashMap<String, String>> getPackageMapFromEpo(String searchText) {
        ArrayList<HashMap<String, String>> packageMap = new ArrayList<HashMap<String, String>>()

        AResult theRes = this.Run(RemoteCommand: "repository.findPackages", "searchText": searchText, ":output": "json")
        if(Constants.RESULT_TYPE.SUCCESS == theRes.ResultType && null != theRes.result) {
            String resultText = theRes.result.toString()
            //aasdk.Log.Info("RawText=${resultText}")
            //packageMap = parseEpoJsonToPackageMapUsingTokenizer(resultText)
            packageMap = parseEpoJsonToPackageMapUsingJson(resultText)
        } else {
            aasdk.Log.Error(theRes.ResultType)
            aasdk.Log.Error("${searchText} is missing from ePO remote command output ")
            return null
        }
        return packageMap
    }

    public ArrayList<HashMap<String, String>> getAllPackageMapFromEpo() {
        ArrayList<HashMap<String, String>> packageMap = new ArrayList<HashMap<String, String>>()

        AResult theRes = this.Run(RemoteCommand: "repository.findPackages", ":output": "json")
        if(Constants.RESULT_TYPE.SUCCESS == theRes.ResultType && null != theRes.result) {
            String resultText = theRes.result.toString()
            //aasdk.Log.Info("RawText=${resultText}")
            //packageMap = parseEpoJsonToPackageMapUsingTokenizer(resultText)
            packageMap = parseEpoJsonToPackageMapUsingJson(resultText)
        } else {
            aasdk.Log.Error(theRes.ResultType)
            aasdk.Log.Error("Package Map was not successfully obtained from ePO ")
        }
        return packageMap
    }

    // This is only public so it can be unit tested.
    // We use the JsonSluper here, which does *not* handle 'conflictingPackageItems' as an Array. Instead, it's a giant string.
    public static ArrayList<HashMap<String, String>> parseEpoJsonToPackageMapUsingJson(String rawText) {
        ArrayList<HashMap<String, String>> toRet = new ArrayList<HashMap<String, String>>()

        if(rawText.startsWith("OK:")) {
            rawText = rawText.replaceFirst("OK:", "")
        }

        JsonSlurper jsonSlurper = new JsonSlurper()
        def parsedJson = jsonSlurper.parseText(rawText)

        parsedJson.each { oneItem ->
            HashMap<String, String> oneFullItem = new HashMap<String, String>()
            Set<String> theKeys = oneItem.keySet()
            theKeys.each { oneKey ->
                String theActualKey = oneKey.toString().trim()
                String theActualValue = ""
                // Ensure our 'actualValue' is a String
                if(null != oneItem[theActualKey])
                    theActualValue = oneItem[theActualKey].toString()
                oneFullItem[theActualKey] = theActualValue
            }
            if(oneFullItem.size() > 0) {
                toRet.push(oneFullItem)
                oneFullItem = new HashMap<String, String>()
            }
        }
        return toRet
    }

    // This is only public so it can be unit tested.
    // We tokenize/split the response here, which allows us (somehow) to interpret the 'conflictingPackageItems' as an Array
    public static ArrayList<HashMap<String, String>> parseEpoJsonToPackageMapUsingTokenizer(String rawText) {
        ArrayList<HashMap<String, String>> toRet = new ArrayList<HashMap<String, String>>()

        if(rawText.startsWith("OK:")) {
            rawText = rawText.replaceFirst("OK:", "")
        }

        JsonSlurper jsonSlurper = new JsonSlurper()
        def parsedJson = jsonSlurper.parseText(rawText)

        parsedJson.each { oneItem ->
            // Trim the leading and trailing braces {} before we tokenize each 'item'
            String justTheString = oneItem.toString().replaceFirst(/^\{/, "")
            justTheString = justTheString.replaceFirst(/}$/, "")
            ArrayList<String> keyValuePairsStr = justTheString.tokenize(",")

            HashMap<String, String> oneFullItem = new HashMap<String, String>()
            keyValuePairsStr.each { onePair ->
                // We have to use 'split' here so we can limit to *only* 2 tokens.
                // Otherwise the 'signingKeyHash' might be tokenized into 3 or more items... which is bad.
                ArrayList<String> splitLine = onePair.toString().split("=", 2)
                String key = ""
                String value = ""
                if(splitLine.size() > 0)
                    key = splitLine[0].trim()
                if(splitLine.size() > 1)
                    value = splitLine[1]

                if("" != key && null != key)
                    oneFullItem[key] = value
            }
            if(oneFullItem.size() > 0) {
                toRet.push(oneFullItem)
                oneFullItem = new HashMap<String, String>()
            }
        }
        return toRet
    }

    ArrayList <HashMap<String, String>>getExtensionListFromEpo(Map params, String, key) {
        ArrayList<HashMap<String, String>> extensionMap = this.getAllExtensionsFromEpo()
        return parseKeyValuesFromExtensionMap(extensionMap, params, key)
    }

    public ArrayList<HashMap<String, String>> getAllExtensionsFromEpo() {
        ArrayList<HashMap<String, String>> extensionMap = new ArrayList<HashMap<String, String>>()

        AResult theRes = this.Run(RemoteCommand: "ext.list")
        if(Constants.RESULT_TYPE.SUCCESS == theRes.ResultType && null != theRes.result) {
            String resultText = theRes.result.toString()
            extensionMap = parseEpoJsonToExtensionMapUsingJson(resultText)
        } else {
            aasdk.Log.Error(theRes.ResultType)
            aasdk.Log.Error("Extension Map was not successfully obtained from ePO ")
        }
        return extensionMap
    }

    String parseKeyValuesFromExtensionMap(ArrayList<HashMap<String, String>> extensionMap, Map params, String key) {
        if(null == extensionMap || extensionMap.isEmpty()) {
            aasdk.Log.Error("Getting extensions from ePO failed")
            return null
        } else {
            aasdk.Log.Info("Extension map from epo is ${extensionMap}")
        }
        String value = null

        extensionMap.each {oneMap ->
            if(compareMaps(params, oneMap)) {
                aasdk.Log.Debug("values from oneMap ${oneMap} matches with what is in ${params}")
                if(oneMap.containsKey(key) && "" != oneMap[key]) {
                    aasdk.Log.Debug("returning key:value pair ${key}:${oneMap[key]}")
                    value = oneMap[key]
                } else {
                    aasdk.Log.Error("${key} doesn't exist in ${oneMap}")
                }
            }
        }
        return value
    }

    // This is only public so it can be unit tested.
    public static ArrayList<HashMap<String, String>> parseEpoJsonToExtensionMapUsingJson(String rawText) {
        ArrayList<HashMap<String, String>> toRet = new ArrayList<HashMap<String, String>>()

        if(rawText.startsWith("OK:")) {
            rawText = rawText.replaceFirst("OK:", "")
        }

        /* get rid of a couple of leading characters first */
        rawText = rawText.replaceFirst('\r', '')
        rawText = rawText.replaceFirst('\n', '')
        def list = rawText.readLines()
        def theValues
        def theKeys = ["extName", "extVersion", "status", "installedBy", "installDate"]
        int i

        list.each {singleLine ->
            theValues = singleLine.split('\t')

            if (theValues.size() == 5) {

                HashMap<String, String> oneFullItem = new HashMap<String, String>()

                for(i = 0; i < 5; i++) {
                    String theActualKey = theKeys[i].toString().trim()
                    String theActualValue = ""
                    // Ensure our 'actualValue' is a String
                    if(null != theValues[i])
                        theActualValue = theValues[i].toString()
                    oneFullItem[theActualKey] = theActualValue
                }

                if(oneFullItem.size() > 0) {
                    /* add a new line to our ArrayList */
                    toRet.push(oneFullItem)
                }
            }
        }
        return toRet
    }

    String getExtensionInfo(OSLANGUAGE oslanguage, String key, String extensionName) {

        String toreturn = null

        if(null == oslanguage || null == oslanguage.lang){
            aasdk.Log.Debug("We have oslaguage: ${oslanguage} set to null")
            return toreturn
        }

        //lang is optional, remote command returns based on the oslanguage of the installed image
        AResult theRes = this.Run(RemoteCommand: "mis.getI18NText", key: key, extensionName: extensionName, lang: oslanguage.lang.toString())
        if(theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            aasdk.Log.Trace("Results from the remote command call is ${theRes}")

            if(theRes.result.toString().startsWith("OK:")) {
                toreturn = theRes.result.toString().replaceFirst("OK:", "").trim()
            } else {
                toreturn = theRes.result.toString().trim()
            }
        }
        aasdk.Log.Debug("results from the remote command call is ${theRes}")
        return toreturn
    }
}