package com.mcafee.mis.aasdk.sdk.v1.Remoting

import com.amazonaws.services.ec2.model.Instance
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.service.aws.AWSService
import com.mcafee.mis.aasdk.service.aws.AWSStateService
import com.mcafee.mis.aasdk.service.aws.utils.StateFileHandler
import com.mcafee.mis.aasdk.service.aws.utils.StateFileHandlerFactory
import org.apache.commons.lang.StringUtils
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * POST /Remoting/AWSResourceStateManager [turnOffAWSResources=true|false] Change the state of AWS EC2 instances
 * GET /Remoting/AWSResourceStateManager Gets the state of AWS instances
 * @version 1
 */
class AWSResourceStateManager extends AASDKHttpServlet implements SchedulableEndPointIFace {

    /**
     * POST /Remoting/AWSResourceStateManager [turnOffAWSResources=true|false] Change the state of AWS EC2 instances
     *
     * @param turnOffAWSResources - Action to be taken on AWS [true|false]
     *
     *  @return A json object having status, message* and AResult conditionally
     * @return 202 (Valid request and process initiated) 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        Map params = AASDKService.getParamsAndRequestBody(req)

        JsonObject response = new JsonObject()

        if(!params.containsKey("turnOffAWSResources")){
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            response.addProperty("Status", "Error")
            response.addProperty("Message", "Parameter missing - turnOffAWSResources [true|false]")
        }
        boolean turnOffAWSResources = AASDKService.getBooleanParam(params, "turnOffAWSResources", false) // PowerOn or PowerOff or true/false

        // check current state and decide
        JsonObject awsState = getAWSResourceState()

        if("running".equalsIgnoreCase(awsState.get("AWS_State").getAsString())){
            if(!turnOffAWSResources){
                resp.setStatus(HttpStatus.ORDINAL_200_OK)
                response.addProperty("Status", "Success")
                response.addProperty("Message", "AWS Resources already in running state")
            }else{
                AResult result = changeAWSResourceState(AASDKService.AASDK, new AppLayer(AASDKService.AASDK), turnOffAWSResources)
                new Thread(new AWSStateService(result, AASDKService.AASDK, new AppLayer(AASDKService.AASDK), false)).start()
                resp.setStatus(HttpStatus.ORDINAL_202_Accepted)
                buildGoodResponse(response, result)
            }

        }else if("stopped".equalsIgnoreCase(awsState.get("AWS_State").getAsString())){
            if(turnOffAWSResources){
                resp.setStatus(HttpStatus.ORDINAL_200_OK)
                response.addProperty("Status", "Success")
                response.addProperty("Message", "AWS Resources already in stopped state")
            }else{
                AResult result = changeAWSResourceState(AASDKService.AASDK, new AppLayer(AASDKService.AASDK), turnOffAWSResources)
                new Thread(new AWSStateService(result, AASDKService.AASDK, new AppLayer(AASDKService.AASDK), true)).start()
                resp.setStatus(HttpStatus.ORDINAL_202_Accepted)
                buildGoodResponse(response, result)
            }

        }else{
            // Intermediate state
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            response.addProperty("Status", "Error")
            response.addProperty("Message", "AWS Resources changing state. Please call back again")
        }

        resp.getWriter().print(response.toString())
    }

    void buildGoodResponse(JsonObject response, AResult result) {
        response.addProperty("Status", "Success")
        response.addProperty("Process_id", result.getPID())
        response.addProperty("Process_startTime", result.getStartTime())
    }

    AResult changeAWSResourceState(Core aasdk, AppLayer appLayer, boolean shutdown = true) {

        String localGitAWSDir = aasdk.Config.joinPaths(aasdk.Config.getAutomationDir(), "AWS")
        ArrayList<Machine> controllers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        if(controllers.isEmpty()) {
            aasdk.Log.Error("changeAWSResourceState() | ola! Could not find Ctrl machine")
            return new AResult(Constants.RESULT_TYPE.ERROR, "Unable to find the controller machine", "")
        }

        Machine ctrlMachine = controllers[0]

        String status = 1
        String state =  "poweron"
        if(shutdown) {
            status = 0
            state =  "poweroff"
        }

        updatePodInstanceConf(aasdk, localGitAWSDir, status)

        //call a bat file
        File awsApply = new File(localGitAWSDir + "//apply.bat")
        if(!awsApply.exists()) {
            aasdk.Log.Error("changeAWSResourceState() ->  Installing mvision epo failed, ${awsApply} file does not exist ")
        }

        aasdk.Log.Debug("file name is ${awsApply.name}")

        String applyCommand = "cd ${localGitAWSDir} && ${localGitAWSDir}\\apply.bat -auto-approve"

        AResult applyResult = ctrlMachine.executeAsync(applyCommand, 60, true)
        aasdk.Log.Info("Result from the command is ${applyResult}")
        if(applyResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            aasdk.Log.Error("changeAWSResourceState() ->  Installing mvision epo failed. Pod ${aasdk.Config.getMvisionPodName().toLowerCase()} did not get to this state ${state}\", \"Failed to reach the state ${state}")
        }

        return applyResult
    }

    /**
     * GET /Remoting/AWSResourceStateManager Gets the state of AWS instances. The call defies rules of GET method as it kickstarts additional monitoring thread if needed.
     * This shall help when the client has automated checking the AWS resource status and would wait for ever
     * @return A json object having status, EC2 instance state
     * @return 200
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        JsonObject awsState = getAWSResourceState(true)
        AASDKService.AASDK.Log.Info("AWS state ${awsState.toString()}")
        resp.getWriter().print(awsState)
    }

    JsonObject getAWSResourceState(boolean loadEC2InstanceState = false){
        StateFileHandler fileHandler = StateFileHandlerFactory.getInstance(Constants.AWS_STATE_MONITOR_FILE, AASDKService.AASDK)
        String procesInfoText = fileHandler.readAsText()
        JsonObject response = new JsonObject()

        if(!StringUtils.isEmpty(procesInfoText)){
            AASDKService.AASDK.Log.Info("The process monitor state file data : ${procesInfoText}")
            JsonObject processInfo = new JsonParser().parse(procesInfoText).getAsJsonObject()
            response.add("MonitorState", processInfo)
            response.addProperty("AWS_State" , processInfo.get("AWS_State").getAsString())

            handleLongIdleIntermittentStates(processInfo)
        }else
            response.addProperty("AWS_State" , AWSStateService.MonitorState.RUNNING.toString())

        if(loadEC2InstanceState) {
            // Populate EC2 instance state for corss-validation
            AppLayer appLayer = new AppLayer(AASDKService.AASDK)
            List<Instance> instances = appLayer.appLayerHelper.createAWSService().getEC2InstancesForPod("aa" + AASDKService.AASDK.getConfig().getPodNumber().toLowerCase())
            Map<String, String> instanceStateMapping = AWSService.getInstanceNameStateMapping(instances)
            AASDKService.AASDK.Log.Info("getAWSResourceState() | PodNumber:${AASDKService.AASDK.getConfig().getPodNumber()}, instanceStateMapping:${instanceStateMapping}")
            JsonObject ec2InstanceJson = new JsonObject()
            instanceStateMapping.each {k,v ->
                ec2InstanceJson.addProperty(k,v)
            }
            response.add("EC2_Instances", ec2InstanceJson)
        }
        return response
    }

    void handleLongIdleIntermittentStates(JsonObject processInfo) {

        // Here if the status is 'Failed' we would like to re-attempt the status check. Might be an issue not in our control :?
        AWSStateService.MonitorState awsState = AWSStateService.MonitorState.valueOf(processInfo.get("AWS_State").getAsString().toUpperCase())
        if(awsState != AWSStateService.MonitorState.STOPPED && awsState != AWSStateService.MonitorState.RUNNING){
            // check the time when the process was last checked
            long lastUpdateTimeMills = processInfo.get("LastUpdatedOn").asLong

            // No change in status in last 2 hour, lets start another process to update status. The batch file takes about 15 minutes + EPOCoreReady takes about 50 minutes
            if(System.currentTimeMillis() - lastUpdateTimeMills > 2 * 60 * 60 * 1000){
                AASDKService.AASDK.Log.Warn("The process monitor is possible dead. Adding new monitor thread")
                new Thread(new AWSStateService(AASDKService.AASDK, new AppLayer(AASDKService.AASDK))).start()
            }
        }
    }

    List<SchedulableEndPointModel> getExecutables(){
        List<SchedulableEndPointModel>  endpoints = new ArrayList<>()

        if(AASDKService.AASDK.Config.getPodType() != Constants.POD_TYPE.MVISION_EPO_AWS) { // TODO it after dev
            return endpoints
        }
        SchedulableEndPointModel turnOffAWSEndpoint = new SchedulableEndPointModel()
        turnOffAWSEndpoint.name = AASDKService.AASDK.Config.getAASDKInput("AWS_Cost_Control_Mode_Enter") ?: "AWS_Cost_Control_Mode_Enter"
        turnOffAWSEndpoint.method = "POST"
        turnOffAWSEndpoint.uri = "http://localhost:${AASDKService.AASDK.Config.getAasdkPort()}/v1/Remoting/AWSResourceStateManager" // TODO generalize it
        turnOffAWSEndpoint.body = "{\"turnOffAWSResources\":\"true\"}"
        endpoints.add(turnOffAWSEndpoint)

        SchedulableEndPointModel turnOnAWSEndpoint = new SchedulableEndPointModel()
        turnOnAWSEndpoint.name = AASDKService.AASDK.Config.getAASDKInput("AWS_Cost_Control_Mode_Exit") ?: "AWS_Cost_Control_Mode_Exit"
        turnOnAWSEndpoint.method = "POST"
        turnOnAWSEndpoint.uri = "http://localhost:${AASDKService.AASDK.Config.getAasdkPort()}/v1/Remoting/AWSResourceStateManager" // TODO generalize it
        turnOnAWSEndpoint.body = "{\"turnOffAWSResources\":\"false\"}"
        endpoints.add(turnOnAWSEndpoint)

        return endpoints
    }

    void updatePodInstanceConf(Core aasdk, String localGitAWSDir, String status) {
        String fileName
        String podSize = aasdk.Config.getMVisionPodSize()
        File awsCreate = new File(localGitAWSDir + "//pod-instance_conf.tf")
        //Assumption is that we are running locally from the controller
        if(!awsCreate.exists()) {
            aasdk.Log.Error("updatePodInstanceConf() -> ${awsCreate} file does not exist ")
            throw new IllegalStateException("File doesn't exist ${awsCreate.getAbsolutePath()}")
        }
        //String podName = "${aasdk.Config.getMvisionPodName().toLowerCase()}"

        String fileContents = awsCreate.getText()

        fileContents = fileContents.replaceAll(/rdp_bastion_min.*/, "rdp_bastion_min                 = \"${status}\"")
        fileContents = fileContents.replaceAll(/rdp_bastion_max.*/, "rdp_bastion_max                 = \"${status}\"")
        fileContents = fileContents.replaceAll(/repo_min.*/, "repo_min                        = \"${status}\"")
        fileContents = fileContents.replaceAll(/repo_max.*/, "repo_max                        = \"${status}\"")
        fileContents = fileContents.replaceAll(/ah_min.*/, "ah_min                          = \"${status}\"")
        fileContents = fileContents.replaceAll(/ah_max.*/, "ah_max                          = \"${status}\"")
        fileContents = fileContents.replaceAll(/as_min.*/, "as_min                          = \"${status}\"")
        fileContents = fileContents.replaceAll(/as_max.*/, "as_max                          = \"${status}\"")

        // Additionally update the opscon and cdssrv configuration for small pod type. This is not applicable for dev pod type (default).
        if(podSize.contains("small")) {
            fileContents = fileContents.replaceAll(/opscon_min.*/, "opscon_min                      = \"${status}\"")
            fileContents = fileContents.replaceAll(/opscon_max.*/, "opscon_max                      = \"${status}\"")
            fileContents = fileContents.replaceAll(/cdssrv_min.*/, "cdssrv_min                      = \"${status}\"")
            fileContents = fileContents.replaceAll(/cdssrv_max.*/, "cdssrv_max                      = \"${status}\"")
        }

        awsCreate.setText(fileContents)
        fileName = awsCreate.name.toString()
        aasdk.Log.Debug("updatePodInstanceConf() -> Updated config file: ${fileName}")
    }
}
