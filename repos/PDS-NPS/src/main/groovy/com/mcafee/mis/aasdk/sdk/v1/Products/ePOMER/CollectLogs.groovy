// TODO: Replace "ePO" with "Web" from the package name to avoid confusion
package com.mcafee.mis.aasdk.sdk.v1.Products.ePOMER

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

import com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetReportedProducts
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.remoting.SmbFilesTwo
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.AppLayerItemDownloader

/**
 * CollectLogs
 * @version 1
 */
class CollectLogs extends AASDKHttpServlet {
    /**
     * GET /Products/ePOMER/CollectLogs
     *
     * @param machines (optional) - String that contains a comma separated list of machines on which the required task should run, default to all Windows
     * @param waitTime (optional) - Minutes we wait for MER process to finish on endpoints, defaults to 60 mins
     * @param keepLocalLogs (optional) - Boolean, when false will empty the MER logs folder on controller, defaults to true
     * @return pretty printed JSON. ex: {"message": "Successfully ran MER on [90TW7X64]", "result": "", "success": true, "resultType": "SUCCESS"}
     * @return HTTP status codes - 200, 400, 424
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ArrayList<String> allMachineList = []
        
        /*
         Use this if we plan to use ePO MER. Otherwise we don't need it
        Map<String,Map<String,String>> reportedProducts = GetReportedProducts.GetAllReportedProducts(AASDKService.AASDK)

        for (Map.Entry<String, Map> entry : reportedProducts.entrySet()) {
            String machineName = entry.getKey()
            Map<String,String> value = entry.getValue()
            for (String productName : value.keySet()) {
                if(productName.contains("SUPPCLNT1000"))
                    allMachineList.add(machineName)
            }
        }
        */

        /*
         Use this if we plan to use ePO MER. Otherwise we don't need it
        if(allMachineList.isEmpty()) {
            def root = result Name: "Collect MER Logs", Status: false, Details: "No machines have ePO MER installed on them."
            status = HttpStatus.ORDINAL_400_Bad_Request
        }
        else {
        }
        */

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        ArrayList<String> machinesToOperateOn = AASDKService.getStringListParam(params, "machines", allMachineList, ",")
        String nodeNames = machinesToOperateOn.join(",")

        /*
          Use this if we plan to use ePO MER. Otherwise we don't need it
        // Run the client task on each ePO
        // TODO: Consider a parameter to choose between running using Standalone v/s ePO and uncomment the below ePO route
        ArrayList<MachineData> epoMachines =  AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        AASDKService.AASDK.Log.Info("epoMachines: " + epoMachines.toString())
        epoMachines.each {
            EPORemoteCommands remoteCommands = new EPORemoteCommands(AASDKService.AASDK, it.hostName)
            retValue = createScanTask(AASDKService.AASDK, remoteCommands, "AASDK_Collect_MERLogs")
            retValue = remoteCommands.runClientTask("AASDK_Collect_MERLogs", nodeNames, "SUPPCLNT1000", Constants.minutesToMilliseconds(waitTime))
            //retValue = setupPolicy(AASDKService.AASDK, remoteCommands, "My Default")
        }
        */
        boolean keepLocalLogs = AASDKService.getBooleanParam(params, "keepLocalLogs", true)

        int waitTimeMins = AASDKService.getIntegerParam(params, "waitTime", 60)
        long waitTime = Constants.minutesToMilliseconds(waitTimeMins)
        AResult toReturn = RunWebmer(AASDKService.AASDK, nodeNames, waitTime, keepLocalLogs)
        
        resp.setContentType("application/json")
        if(toReturn.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            resp.setStatus(HttpStatus.ORDINAL_200_OK)
        } else if(toReturn.ResultType == Constants.RESULT_TYPE.ERROR) {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
        } else {
            // TODO: What should be the status? not HTTP_200
            resp.setStatus(HttpStatus.ORDINAL_424_Failed_Dependency)
        }

        resp.getWriter().print((new JsonBuilder(toReturn.getProperties().subMap(["resultType", "message", "result", "success"]))).toPrettyString())
    }

    /**
     * This method invokes the standalone MER.exe like how EDE does
     */
    public static AResult RunWebmer(Core aasdk, String selectedMachines, long waitTime, boolean keepLocalLogs = false) {
        AResult toReturn
        Map<String, ArrayList<String>> failures = ["copy_MER": [], "start_MER": [], "run_MER": []]
        OSLayer osLayer = AASDKService.getOSLayer()
        
        /*
         *  If user specifies a list then use it, and don't simply run on all Windows endpoints.
         *  This also removes duplicate values that user may specify, so we avoid running multiple MER processes on a single endpoint
         */
        ArrayList<Machine> machinesToOperateOn = osLayer.getMachinesByOSType(Constants.OSTYPE.WINDOWS)
        if(selectedMachines) {
            machinesToOperateOn.removeAll({!selectedMachines.toUpperCase().split(",").contains(it.getName().toUpperCase())})
        }
        
        aasdk.Log.Trace("RunWebmer(): machinesToOperateOn - " + machinesToOperateOn.toString())
        if(!machinesToOperateOn) {
            aasdk.Log.Error("RunWebmer(): Invalid machine names passed")
            return new AResult(Constants.RESULT_TYPE.ERROR, "Invalid machine names ${selectedMachines}", "")
        }

        /*
         *  Note: Automating download from www.mer.mcafee.com is a pain :-(, so using static blob from CDA cache
         */
        /*
        String downloadDir = aasdk.Config.artifactDirectory + "\\WebMER"
        String webmerSource = m_aasdk.Config.joinPaths(m_aasdk.Config.getCaasFQDNEx(aasdk.jqmFqdn), "WebMER", "4", "1", "0", "6403")
        aasdk.Log.Debug("RunWebmer(): Downloading WebMER from:${webmerSource} to downloadDir: ${downloadDir}")
        String webmerLocation = osLayer.downloadSingleFile(webmerSource, downloadDir, "MER.exe")
        */
        Map mockAli = ["Name": "WebMER", "ParentProjectName" : "WebMER", "Version" : "4.1.0.6403"]
        Map mockElement = ["path" : "MER.exe"]
        AppLayerItem ali = new AppLayerItem(Constants.DEPLOYMENT_TYPE.APPLICATION, mockAli, mockElement)
        AppLayerItemDownloader aliDownloader = new AppLayerItemDownloader(aasdk, ali)
        String webmerLocation = aliDownloader.downloadFromCache()

        aasdk.Log.Debug("RunWebmer(): Downloaded MER.exe to ${webmerLocation}")
        if(StringUtils.isEmpty(webmerLocation)) {
            aasdk.Log.Error("RunWebmer(): Error downloading WebMER from cache")
            return new AResult(Constants.RESULT_TYPE.ERROR, "Error downloading WebMER from cache", "")
        }

        /*
         *  We need to skip the clients where we could not copy MER.exe
         */
        Iterator mIterator = machinesToOperateOn.iterator() 
        mIterator.each { oneMachine ->
            aasdk.Log.Debug("RunWebmer(): Copy MER.exe onto machine : ${oneMachine.getName()}")
            if(!oneMachine.uploadFile(webmerLocation, "C:\\McAfee_WebMER.exe")) {
                aasdk.Log.Error("RunWebmer(): Failed to upload/copy MER.exe to ${oneMachine.getName()}")
                failures["copy_MER"].add(oneMachine.getName())
                mIterator.remove()
            }
        }
        if(!machinesToOperateOn) {
            aasdk.Log.Error("RunWebmer(): Could not copy MER to any endpoints")
            return new AResult(Constants.RESULT_TYPE.ERROR, "Could not copy MER to any endpoints", "")
        }
        
        /*
         * By default MER.exe will create logs in %temp% folder with a unique name, which we don't want to go with. We don't want to discover this file path.
         * Instead I specify pass UNC path where MER *should* place its file, so I can copy over this folder
         */
        String controllerFqdn = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0).fqdn
        String logsDumpFolder =  aasdk.Config.getAutomationDir() + "\\AASDK\\Logs\\WebMERLogs"
        if(!new File(logsDumpFolder).exists()) {
            new File(logsDumpFolder).mkdirs()
        } else {
            // Empty logsDumpFolder if the caller wants (to free disk space on controller?).
            if(!keepLocalLogs) {
                new File(logsDumpFolder).eachFile {it.delete()}
            }
        }

        // TODO: Do we accept <no_of_days> parameter to /logs, so user can decide how far back he wants the logs collected??
        Credential ctrlCred = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)
        String webmerCmd = "net use \\\\${controllerFqdn}\\C\$ /user:${ctrlCred.getDomain()}\\${ctrlCred.getUsername()} ${ctrlCred.getPassword()} && C:\\McAfee_WebMER.exe /logs 1 1 -1 /save \"\\\\${controllerFqdn}\\${logsDumpFolder.replace(':', '$')}\\%COMPUTERNAME%_%RANDOM%.tgz\" /detected /silent"

        //String webmerCmd = "C:\\McAfee_WebMER.exe /logs 1 1 -1 /save \"\\\\${controllerFqdn}\\${logsDumpFolder.replace(':', '$')}\\%COMPUTERNAME%_%RANDOM%.tgz\" /detected /silent"
        aasdk.Log.Trace("RunWebmer(): WebMER command line: ${webmerCmd}")
        
        /*
         * We want to continue on failure so we can at least collect logs from endpoints which responded
         */
        mIterator = machinesToOperateOn.iterator()
        mIterator.each { oneMachine ->
            AResult initialResult = oneMachine.executeAsync(webmerCmd, 10, true)
            if(initialResult.getResultType() == Constants.RESULT_TYPE.ERROR) {
                aasdk.Log.Error("RunWebmer(): Error running webmerCmd on ${oneMachine.getName()} PID: ${initialResult.getPID()} message: ${initialResult.getMessage()}")
                mIterator.remove()
                failures["start_MER"].add(oneMachine.getName())
            } else {
                aasdk.Log.Debug("RunWebmer(): Started webmerCmd on ${oneMachine.getName()} got initialResult: ${initialResult.toString()}")
                // TODO: Daiker wanted me to add this - to use the metaClass in Async calls elsewhere (where we are currently using a tuple of AResult) 
                oneMachine.metaClass.initialResult = initialResult
            }
        }
        if(!machinesToOperateOn) {
            aasdk.Log.Error("RunWebmer(): Could not start MER on any endpoints")
            return new AResult(Constants.RESULT_TYPE.ERROR, "Could not start MER on any endpoints", "")
        }
        
        /*
         * Poll results to check if they are done.
         * TODO: Implement large sleepTime initially and then chop this as we move closer to endTime, so activity picks up pace at the end
         */
        long endTime = System.currentTimeMillis() + waitTime
        int pollTimeout = 1
        AResult result
        long sleepTime = Constants.secondsToMilliseonds(30)
        ArrayList successfulMachines = machinesToOperateOn.collect{it.getName()}
        while(machinesToOperateOn && System.currentTimeMillis() < endTime) {
            aasdk.Log.Debug("RunWebmer(): Checking if MER run has finished on ${machinesToOperateOn}")
            mIterator = machinesToOperateOn.iterator()
            mIterator.each { oneMachine ->
                result = oneMachine.waitForExecuteAsync(oneMachine.initialResult, pollTimeout, true)
                if(result.Finished) {
                    // TODO: How do I cleanup the per endpoint folder that is created in C:\Automation\AASDK\Logs\ (has NRA proc output log)? I don't need this
                    if(result.getExitCode() != 0) {
                        aasdk.Log.Error("RunWebmer(): Error executing webmerCmd on ${oneMachine.getName()} got ExitCode: ${result.getExitCode()} Message: ${result.getMessage()} StdOut: ${result.getStdOut()}")
                        failures["run_MER"].add(oneMachine.getName()) 
                    } else {
                        aasdk.Log.Debug("RunWebmer(): Successfully executed webmerCmd on ${oneMachine.getName()}, message: ${result.getMessage()}")
                    }
                    mIterator.remove()
                }
            }
            Thread.sleep(sleepTime)
        }
        if(successfulMachines.size() == failures["run_MER"].size()) {
            aasdk.Log.Error("RunWebmer(): Could not run MER successfully on any of ${successfulMachines}")
            return new AResult(Constants.RESULT_TYPE.FAILURE, "Could not run MER successfully on any of ${successfulMachines}", "")
        }
 
        
        /*
         * We can have a variety of outcomes - success on all, failures on some, timeout on some. Prepare a summary of the outcome
         */
        if(!machinesToOperateOn && !failures.values().flatten()) {
            toReturn = new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully ran MER on ${successfulMachines}", "")
            aasdk.Log.Debug("RunWebmer(): Successfully ran MER on ${successfulMachines}")
            toReturn.result += "WebMER logs location on pod controller is ${logsDumpFolder}"
        } else {
            toReturn = new AResult(Constants.RESULT_TYPE.WARNING, "", "")
             
            failures.each {reason, machines ->
                if(!machines)
                    return
                if(toReturn.message)
                    toReturn.message += ", "
                reason = reason.replace("_", " ")
                toReturn.message += "Failed to ${reason} on ${machines}"
                successfulMachines.removeAll(machines)
            }
            
            if(machinesToOperateOn) {
                // Timed-out cases and I'm append to toReturn.message to not overwrite the failed cases message from earlier
                if(toReturn.message)
                    toReturn.message += ", "
                Tuple timedoutMachines = machinesToOperateOn.collect{it.getName()}
                toReturn.message += "Timeout waiting for MER to finish on ${timedoutMachines}"
                successfulMachines.removeAll(timedoutMachines)
            }
            if(successfulMachines) {
                toReturn.message = "Partial success with your request. Successfully ran MER on ${successfulMachines}, " + toReturn.message
                aasdk.Log.Warn("RunWebmer(): ${toReturn.message}")
                toReturn.result += "WebMER logs location on pod controller is ${logsDumpFolder}"
            }
        }
        
        /*
         * NOTE: No SMB fileshare in CleanLab and IT SFTP is not an option, so commenting this out
         * For now copy the MER logs to {podGEO}mislib01
         */
        /*
        String dumpServer = aasdk.Config.getPodLocation().id.toLowerCase() + "mislib01.corpzone.internalzone.com"
        String dumpMerSubfolderPath = "Automation\\CDA\\WebMERLogs\\${aasdk.Config.getJobGuid()}"
        String dumpMerFullPath = "\\\\${dumpServer}\\${dumpMerSubfolderPath}"
        aasdk.Log.Debug("RunWebmer(): Will copy MER Logs to ${dumpMerFullPath}")
        Credential corpzoneCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICE)
        SmbFilesTwo misLib = new SmbFilesTwo(dumpServer, corpzoneCreds.domain, corpzoneCreds.username, corpzoneCreds.password, aasdk)

        // Communicate the result of copy operation using the "result" attribute of AResult
        if(misLib.uploadDirectory(logsDumpFolder, dumpMerSubfolderPath)) {
            aasdk.Log.Trace("RunWebmer(): Successfully copied ${logsDumpFolder} to ${dumpMerFullPath}")
            toReturn.result = "Successfully copied MER logs to ${dumpMerFullPath}"
        } else {
            aasdk.Log.Error("RunWebmer(): Unable to copy ${logsDumpFolder} to ${dumpMerFullPath}")
            toReturn = new AResult(Constants.RESULT_TYPE.ERROR, toReturn.message, "Unable to copy ${logsDumpFolder} to ${dumpMerFullPath}")
        }
        */

        return toReturn
    }
    

    public static boolean createScanTask(Core aasdk, EPORemoteCommands remoteCommands, String taskName) {
        /*
         * Create a new ePO MER scan client task. This task initiates MER.exe on the endpoint and collects product logs for us
         */
        String response

        try {
            String taskType = "ScanTask"
            String requiredKey = remoteCommands.getClientTaskTypeId(taskType)
            
            if(!requiredKey) {
                aasdk.Log.Error("Unable to fetch Task Type ID for ${taskType}")
                return false
            }
            
            aasdk.Log.Trace("createScanTask() ${taskType} Key: ${requiredKey}")
            
            Map params = ["treeIndex": "0SUPPCLNT1000", "ajaxMode": "standard"]
            response = remoteCommands.getConnectorService().executeRequest("/PolicyMgmt/setSelectedNode.do", params)
            
            params.clear()
            params = ["typeSelected": requiredKey, "taskType": requiredKey, "returnTo": "/PolicyMgmt/TaskCatalog.do"]
            //params.put("nodeID", "")
            response = remoteCommands.getConnectorService().executeRequest("/PolicyMgmt/newTask.do", params)
            
            String supportedProducts = response.find(/"box1List" value='(.+)'/).tokenize("'")[1].replace("|", ",")
            
            params.clear()
            params = ["taskname": taskName, "taskdesc": "Client task for running ePO MER Scan Task.", "chkcollectforall": "on", "box1List": supportedProducts, "box2List": ""]
            //params.put("ajaxMode", "standard")
            response = remoteCommands.getConnectorService().executeRequest("/PolicyMgmt/saveTask.do", params)
        } catch (AssertionError ex) {
            aasdk.Log.Error("Failed to create ${taskName} task: ${ex.message}")
            return false
        }

        aasdk.Log.Trace("createScanTask() Client task \"${taskName}\" creation got response: " + response)            
        aasdk.Log.Debug("createScanTask() Checking if the task ${taskName} exists")
        String taskObject = remoteCommands.getClientTaskId(taskName)
        
        if(taskObject)
            return true
        else
            return false
    }
}
