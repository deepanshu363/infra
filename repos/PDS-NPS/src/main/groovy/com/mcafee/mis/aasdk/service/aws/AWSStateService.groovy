package com.mcafee.mis.aasdk.service.aws

import com.amazonaws.services.ec2.model.Instance
import com.amazonaws.util.StringUtils
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.applications.MVisionEPOSetupExe
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.service.aws.utils.StateFileHandlerFactory
import org.apache.http.client.methods.CloseableHttpResponse
import org.apache.http.client.methods.HttpPost
import org.apache.http.entity.StringEntity
import org.apache.http.impl.client.CloseableHttpClient
import org.apache.http.impl.client.HttpClients

class AWSStateService implements Runnable{
    private Core m_aasdk
    private AppLayer m_appLayer
    private String monitorFileName = Constants.AWS_STATE_MONITOR_FILE
    boolean awsOnAction
    int checkEveryXSeconds
    int retryCount
    JsonObject processInfo

    enum MonitorState { WAITING, CHECKING, RUNNING, STOPPED, FAILED, GOING_TO_SLEEP, WAKING_UP, COMPLETED}
    // For testing/invoking induvidual services only
    AWSStateService(AResult result, Core core, AppLayer appLayer,boolean awsOnAction, checkEveryXSeconds = 60,retryCount = 30){
        this.m_aasdk = core
        this.m_appLayer = appLayer
        this.checkEveryXSeconds = checkEveryXSeconds
        this.retryCount = retryCount
        this.awsOnAction = awsOnAction
        processInfo = createMonitorFile(result, monitorFileName)
    }

    AWSStateService(Core core, AppLayer appLayer, checkEveryXSeconds = 60,retryCount = 30){
        this.m_aasdk = core
        this.m_appLayer = appLayer
        this.checkEveryXSeconds = checkEveryXSeconds
        this.retryCount = retryCount
        this.awsOnAction = awsOnAction
        processInfo = fromMonitorFile(monitorFileName)
    }

    JsonObject fromMonitorFile(String monitorFileName) {
        String procesInfoText = StateFileHandlerFactory.getInstance(monitorFileName, m_aasdk).readAsText()
        JsonObject processInfo = new JsonParser().parse(procesInfoText).getAsJsonObject()
        return processInfo
    }

    JsonObject createMonitorFile(AResult aResult, String monitorFileName) {
        JsonObject processInfo =  new JsonObject()
        processInfo.addProperty("Process_Pid", aResult.getPID())
        processInfo.addProperty("Process_StartTime", aResult.getStartTime())
        processInfo.addProperty("Process_State", aResult.getFinished() ? MonitorState.COMPLETED.toString() : MonitorState.RUNNING.toString())
        processInfo.addProperty("AWS_State", awsOnAction ? MonitorState.WAKING_UP.toString() : MonitorState.GOING_TO_SLEEP.toString())
        processInfo.addProperty("AWS_Resource_State", awsOnAction ? MonitorState.STOPPED.toString() : MonitorState.RUNNING.toString())
        processInfo.addProperty("EPOCoreReady_State", awsOnAction ? MonitorState.STOPPED.toString() : MonitorState.RUNNING.toString())
        processInfo.addProperty("WhoIsMonitoring", Thread.currentThread().getName())
        processInfo.addProperty("LastUpdatedOn", System.currentTimeMillis())
        StateFileHandlerFactory.getInstance(monitorFileName, m_aasdk).writeToFile(processInfo.toString(), false)
        return processInfo
    }

    void run(){
        long startTime = System.currentTimeMillis()
        m_aasdk.Log.Debug("AWSStateService -> run()")

        Runtime.addShutdownHook {
            processInfo.addProperty("WhoIsMonitoring", "None")
            StateFileHandlerFactory.getInstance(monitorFileName, m_aasdk).writeToFile(processInfo.toString(), false)
        }

        try {
            // Get running state of process
            processInfo.addProperty("WhoIsMonitoring", Thread.currentThread().getName())

            m_aasdk.Log.Info("processInfo : ${processInfo.toString()}")

            boolean goToNextStep = true
            if(!waitForProcessToFinish())
                goToNextStep = false

            if(goToNextStep && !waitForAWSResourcesToArriveAtAskState(this.awsOnAction))
                goToNextStep = false

            if(goToNextStep) {
                if(this.awsOnAction ) {
                    writeToStateMonitorFile("EPOCoreReady_State", MonitorState.CHECKING.toString())
                    m_aasdk.Log.Info("Ensure the EPOCoreReady is reached by waiting for up to 180 minutes.")
                    if(!this.m_appLayer.appLayerHelper.waitForEPOCoreReadyStatus(180)) {
                        m_aasdk.Log.Error("AWSStateService -> run() failed to reach EPOCoreReadyStatus=OK status.Please visit the logs")
                        goToNextStep = false
                        writeToStateMonitorFile("EPOCoreReady_State", MonitorState.FAILED.toString())
                    } else {
                        writeToStateMonitorFile("EPOCoreReady_State", MonitorState.RUNNING.toString())
                        // For AUTOMATIOO-7604
                        String localGitAWSDir = this.m_aasdk.Config.getAutomationDir() + File.separator + "AWS"
                        ArrayList<Machine> controllers = this.m_appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
                        if(!controllers.isEmpty()) { // overhead
                            Machine ctrlMachine = controllers[0]

                            // lets ignore the output as we don't care
                            MVisionEPOSetupExe.createRDGFile(ctrlMachine, localGitAWSDir, m_aasdk.Config.getMvisionPodName().toLowerCase(), m_aasdk.Log)
                        }
                    }
                }else
                    writeToStateMonitorFile("EPOCoreReady_State", MonitorState.STOPPED.toString())
            }

            //TODO Tell ePortal about status
            if(goToNextStep) {
                writeToStateMonitorFile("AWS_State", this.awsOnAction ? MonitorState.RUNNING.toString() : MonitorState.STOPPED.toString())
            }
            else{
                writeToStateMonitorFile("AWS_State", MonitorState.FAILED.toString())
                m_aasdk.Log.Error("AWSStateService -> run() failed to complete successfully.Please visit the logs")
             }

        }catch(Exception e){
            writeToStateMonitorFile("AWS_State", MonitorState.FAILED.toString())
            m_aasdk.Log.Error("AWSStateService -> run() failed to complete successfully. Exception: ${e.getMessage()}")
        }finally{
            writeToStateMonitorFile("WhoIsMonitoring", "None")
            writeToStateMonitorFile("LastUpdatedOn", System.currentTimeMillis().toString())
        }
        notifyCDAPortal()
        m_aasdk.Log.Info("AWSStateService.run() has taken ${System.currentTimeMillis() - startTime} ms")
    }

    void notifyCDAPortal(){
        //TODO https ?
        String apiURL = "${this.m_aasdk.Config.getResultsURL()}/Services/Provisioning/CDA/reportAWSStatus"
        JsonObject results = new JsonObject()
        results.add("AWS_State_Monitor", processInfo)
        results.addProperty("JobGuid", m_aasdk.getConfig().getJobGuid())
        results.addProperty("PodNumber", m_aasdk.getConfig().getPodNumber())

        // Get latest state of EC2 instances, UI might use it
        List<Instance> instances = this.m_appLayer.appLayerHelper.createAWSService().getEC2InstancesForPod("aa" + m_aasdk.getConfig().getPodNumber())
        Map<String, String> instanceStateMapping = AWSService.getInstanceNameStateMapping(instances)
        JsonObject ec2InstanceJson = new JsonObject()
        instanceStateMapping.each {k,v ->
            ec2InstanceJson.addProperty(k,v)
        }
        results.add("EC2_Instances", ec2InstanceJson)

        CloseableHttpClient client = HttpClients.createDefault()
        try{
            HttpPost httpPost = new HttpPost(apiURL)

            String json = results.toString()
            StringEntity entity = new StringEntity(json)
            httpPost.setEntity(entity)
            httpPost.setHeader("Accept", "application/json")
            httpPost.setHeader("Content-type", "application/json")

            CloseableHttpResponse response = client.execute(httpPost)
            m_aasdk.Log.Info("AWSStateService.notifyCDAPortal() done! Response ${response.getStatusLine()}")
        }catch(Exception e){
            m_aasdk.Log.Error("AWSStateService.notifyCDAPortal() failed! Exception${e.message}")
            e.printStackTrace()
        }finally{
            client.close()
        }
    }
    boolean waitForAWSResourcesToArriveAtAskState(boolean awsOnAction) {
        m_aasdk.Log.Info("waitForAWSResourcesToArriveAtAskState() | awsOnAction:${awsOnAction}")
        try {
            String expectedNextState = awsOnAction ? "running" : "terminated"
            writeToStateMonitorFile("AWS_Resource_State", awsOnAction ? MonitorState.CHECKING.toString() : MonitorState.STOPPED.toString())
            AWSService awsService = this.m_appLayer.appLayerHelper.createAWSService()
            if(awsOnAction) { // We don't care if it is terminating few EC2 instances
                Set<String> machinesWeCare = generateListOfDesiredMachineNames(m_aasdk.getConfig().getMvisionPodName().toLowerCase())
                m_aasdk.Log.Info("Machines we care about ${machinesWeCare}")

                int awsRetryCount = retryCount

                while(awsRetryCount > 0) {

                    // Check EC2 Instance state and ensure the interested machines have reached expected state
                    List<Instance> instances = awsService.getEC2InstancesForPod(m_aasdk.getConfig().getMvisionPodName(), expectedNextState, true)
                    Map<String, String> instanceStateMapping = AWSService.getInstanceNameStateMapping(instances)
                    m_aasdk.Log.Info("waitForAWSResourcesToArriveAtAskState() | PodNumber:${m_aasdk.getConfig().getPodNumber()}, instanceState:${expectedNextState}, instanceStateMapping:${instanceStateMapping}")

                    boolean isAllDone = true
                    for(String macName : machinesWeCare) {
                        if(!instanceStateMapping.containsKey(macName) || instanceStateMapping.get(macName) != expectedNextState) {
                            isAllDone = false
                            break
                        }
                    }

                    if(isAllDone) {
                        // if here means we have all our machinesWeCare in expected state. Lets break the loop
                        break
                    }
                    awsRetryCount--
                    m_aasdk.Log.Info("waitForAWSResourcesToArriveAtAskState() | PodNumber:${m_aasdk.getConfig().getPodNumber()}, Lest sleep for :${checkEveryXSeconds} seconds before we check AWS again. awsRetryCount: ${awsRetryCount}")
                    writeToStateMonitorFile("LastUpdatedOn", System.currentTimeMillis().toString())
                    Thread.sleep(checkEveryXSeconds * 1000)
                }

                if(awsRetryCount == 0) {
                    writeToStateMonitorFile("AWS_Resource_State", MonitorState.FAILED.toString())
                    m_aasdk.Log.Error("waitForAWSResourcesToArriveAtAskState() | process:AWS Resource(s) failed to change state in ${retryCount * checkEveryXSeconds} seconds")
                    return false
                }

                // Turn on CloudWatch monitoring for all ec2 instances if enabled (Idempotent method)
                String aws_enable_ec2_detailed_monitoring = m_aasdk.Config.getUserParamItem("aws_enable_ec2_detailed_monitoring")
                if(null == aws_enable_ec2_detailed_monitoring || "True".equalsIgnoreCase(aws_enable_ec2_detailed_monitoring))
                    awsService.enableCloudWatchDetailedMonitoring(m_aasdk.getConfig().getMvisionPodName())

                writeToStateMonitorFile("AWS_Resource_State",MonitorState.RUNNING.toString())
                m_aasdk.Log.Info("waitForAWSResourcesToArriveAtAskState() | AWS Resource(s) reached expected state : ${expectedNextState}")
            }else{
                // Turn off CloudWatch monitoring for all ec2 instances (Idempotent method)
                awsService.disableCloudWatchDetailedMonitoring(m_aasdk.getConfig().getMvisionPodName())
            }

        }catch(Exception e){
            writeToStateMonitorFile("AWS_Resource_State", MonitorState.FAILED.toString())
            m_aasdk.Log.Error("waitForAWSResourcesToArriveAtAskState() | Failed to check AWS resource state. Exception: ${e.getMessage()}")
            e.printStackTrace()
            return false
        }finally{
            writeToStateMonitorFile("LastUpdatedOn", System.currentTimeMillis().toString())
        }
        return true
    }

    void writeToStateMonitorFile(String key, String val) {
        processInfo.addProperty(key, val)
        StateFileHandlerFactory.getInstance(monitorFileName, m_aasdk).writeToFile(processInfo.toString(), false)
    }

    Set<String> generateListOfDesiredMachineNames(String podPrefix) {
        Set<String> machines = new HashSet<>()
        String podSize = m_aasdk.Config.getMVisionPodSize()
        if(podSize.contains("small")) {
                machines.add(podPrefix + "-doci_opscon")
        }
        // These 5 remain common for both dev and small pod size
        machines.add(podPrefix + "-doci_chefsrv")
        machines.add(podPrefix + "-doci_rdp_bastion")
        machines.add(podPrefix + "-epo-" + podPrefix + "0_as")
        machines.add(podPrefix + "-epo-" + podPrefix + "0_ah")
        machines.add(podPrefix + "-epo-" + podPrefix + "0_repo")
        return machines
    }

    boolean waitForProcessToFinish() {
        try{
            int pid = processInfo.get("Process_Pid").getAsInt()
            MonitorState processState =  MonitorState.valueOf(processInfo.get("Process_State").getAsString().toUpperCase())

            m_aasdk.Log.Info("waitForProcessToFinish() | The process pid:${pid} is in state: ${processState}")

            // If process hasn't completed, wait for it to be done
            if( MonitorState.COMPLETED != processState) {
                writeToStateMonitorFile("Process_State", MonitorState.CHECKING.toString())
                int processRetryCount = retryCount
                int processStartTime = processInfo.get("Process_StartTime").getAsInt()

                m_aasdk.Log.Info("waitForProcessToFinish() | The process pid:${pid} is still running. Lets wait till it finishes")
                ArrayList<Machine> controllerMachines = m_appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)

                if(controllerMachines.isEmpty()) {
                    m_aasdk.Log.Fatal("waitForProcessToFinish() | ola! couldnot find Ctrl machine")
                    return false
                }

                Machine ctrlMachine = controllerMachines[0]

                AResult result = ctrlMachine.waitForExecuteAsync(pid, processStartTime, checkEveryXSeconds)
                while(!result.finished && --processRetryCount > 0) {
                    m_aasdk.Log.Info("waitForProcessToFinish() | process:${pid}, state:${result.finished}, processRetryCount:${processRetryCount}, TimeLeft:${processRetryCount * checkEveryXSeconds} seconds") // It is an every minute log, so INFO is good
                    result = ctrlMachine.waitForExecuteAsync(pid, processStartTime, checkEveryXSeconds)
                    writeToStateMonitorFile("LastUpdatedOn", System.currentTimeMillis().toString())
                }

                if(processRetryCount == 0) {
                    m_aasdk.Log.Error("waitForProcessToFinish() | process:${pid} failed to complete in ${retryCount * checkEveryXSeconds} seconds")
                    return false
                }

                m_aasdk.Log.Info("waitForProcessToFinish() | process:${pid}, state:${result.finished}, ${result.resultType}, Message: ${result.message}")
                processState = result.resultType == Constants.RESULT_TYPE.SUCCESS ? MonitorState.COMPLETED : MonitorState.FAILED

                writeToStateMonitorFile("Process_State", processState.toString())

                if(MonitorState.COMPLETED != processState)
                    m_aasdk.Log.Error("ProcessMonitor -> call() | process:${pid} failed to complete successfully")
            }

            return MonitorState.COMPLETED == processState

        }catch(Exception e){
            m_aasdk.Log.Error("waitForProcessToFinish() | Failed to check Process state. Exception:${e.getMessage()}")
            e.printStackTrace()
            return false
        }finally{
            writeToStateMonitorFile("LastUpdatedOn", System.currentTimeMillis().toString())
        }
    }
}
