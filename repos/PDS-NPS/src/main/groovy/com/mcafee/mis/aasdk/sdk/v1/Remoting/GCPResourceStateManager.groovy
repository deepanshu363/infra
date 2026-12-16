package com.mcafee.mis.aasdk.sdk.v1.Remoting

import com.google.gson.JsonObject
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.provision.GCP
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService

import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * POST /Remoting/GCPResourceStateManager [toggleGcpResourceState=on|off] Change the state of GCP Pod VM instances
 * GET /Remoting/GCPResourceStateManager Gets the state of GCP instances
 * @version 1
 */
class GCPResourceStateManager extends AASDKHttpServlet {

    /**
     * POST /Remoting/GCPResourceStateManager [toggleGcpResourceState=on|off] Change the state of GCP Pod VM instances
     *
     * @param toggleGcpResourceState - Action to be taken on GCP [on|off]
     *
     * @return A json object having status, message* and AResult conditionally
     * @return 202 (Valid request and process initiated) 400(Bad Parameters)
     */


    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        Map params = AASDKService.getParamsAndRequestBody(req)

        JsonObject response = new JsonObject()

        if(!params.containsKey("toggleGcpResourceState")){
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            response.addProperty("Status", "Error")
            response.addProperty("Message", "Parameter missing - toggleGcpResourceState [on|off]")
            resp.getWriter().print(response.toString())
            return
        }

        boolean turnOffGCPResources = (AASDKService.getStringParam(params,"toggleGcpResourceState","on").toLowerCase() == "off")

        // check current state and decide
        JsonObject gcpState = getGCPResourceState()  // RUNNING, TERMINATED, or PARTIALlY_RUNNING

        if("running".equalsIgnoreCase(gcpState.get("GCP_Pod_State").getAsString())){
            if(!turnOffGCPResources){
                resp.setStatus(HttpStatus.ORDINAL_200_OK)
                response.addProperty("Status", "Success")
                response.addProperty("Message", "GCP Resources already in running state")
            }else{
                response = changeGCPResourceState(turnOffGCPResources)
                resp.setStatus(HttpStatus.ORDINAL_202_Accepted)
            }

        } else if("terminated".equalsIgnoreCase(gcpState.get("GCP_Pod_State").getAsString())){
            if(turnOffGCPResources){
                resp.setStatus(HttpStatus.ORDINAL_200_OK)
                response.addProperty("Status", "Success")
                response.addProperty("Message", "GCP Resources already in terminated state")
            }else{
                response = changeGCPResourceState(turnOffGCPResources)
                resp.setStatus(HttpStatus.ORDINAL_202_Accepted)
            }

        } else{
            // Intermidiate state
            response = changeGCPResourceState(turnOffGCPResources)
            resp.setStatus(HttpStatus.ORDINAL_202_Accepted)
            response.addProperty("Status", "Success")
            response.addProperty("Message", "GCP Resources were partially running so we have ${if(turnOffGCPResources) "terminated remaining resources" else "started remaining resources"}")
        }
        resp.getWriter().print(response.toString())
    }


    static JsonObject changeGCPResourceState(Boolean turnOffGCPResources){
        JsonObject response = new JsonObject()
        Core aasdk = AASDKService.getAASDK()
        OSLayer osLayer = AASDKService.getOSLayer()
        String podNum = aasdk.Config.getPodNumber()
        if(turnOffGCPResources) {
            if(osLayer.podStop()) {
                //TODO - May need to refresh the terraform state here by calling "terraform apply -refresh-only -auto-approve" or set a flag and make a call at end of method
                aasdk.Log.Trace("successfully changed GCP pod resources to terminated state for pod ${podNum}")
                response.addProperty("Status", "Success")
                response.addProperty("Message", "GCP Resources changed to terminated state")
            }else{
                aasdk.Log.Trace("failed to change GCP pod resources to terminated state for pod ${podNum}")
                response.addProperty("Status", "Failed")
                response.addProperty("Message", "Failed to change GCP Resources to terminated state")
            }
        }else{
            if(osLayer.podStart()) {
                //TODO - May need to refresh the terraform state here by calling "terraform apply -refresh-only -auto-approve" or set a flag and make a call at end of method
                aasdk.Log.Trace("successfully changed GCP pod resources to running state for pod ${podNum}")
                response.addProperty("Status", "Success")
                response.addProperty("Message", "GCP Resources changed to running state")
            }else{
                aasdk.Log.Trace("failed to change GCP pod resources to running state for pod ${podNum}")
                response.addProperty("Status", "Failed")
                response.addProperty("Message", "Failed to change GCP Resources to running state")
            }
        }
        return response
    }


    /**
     * GET /Remoting/GCPResourceStateManager Gets the state of GCP instances.
     * @return A json object having status, GCP VM instance state
     * @return 200
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        JsonObject gcpState = getGCPResourceState()
        AASDKService.AASDK.Log.Info("GCP state ${gcpState.toString()}")
        resp.getWriter().print(gcpState)
    }


    /*
    Example response object
        {
            "GCP_POD_State": "PARTIALLY_RUNNING",
            "GCP_POD_Instances": {
            "01fw2k10": "running",
            "01fepo": "terminated"
            }
        }
     */
    static JsonObject getGCPResourceState(){

        JsonObject jsonObj = new JsonObject()
        Core aasdk = AASDKService.getAASDK()
        OSLayer osLayer = AASDKService.getOSLayer()
        Map<String, String> instanceMap = new HashMap<>()
        String state
        aasdk.Log.Info("starting getGCPResourceState()")
        ArrayList<Machine> podMachines = osLayer.getMachines()

        podMachines.each { mach ->
            GCP gcp = new GCP(aasdk,mach.machineInfo)
            state = gcp.isPoweredOn() ? "RUNNING": "TERMINATED"
            instanceMap[mach.name] = state
        }

        Integer runCount = 0
        Integer totalMachines = 0
        instanceMap.each {k,v ->
            jsonObj.addProperty(k,v)
            totalMachines++
            if(v.toLowerCase() == "running"){
                runCount++
            }
        }

        String podState = "RUNNING"
        if(runCount == 0){
            podState = "TERMINATED"
        } else if(runCount != totalMachines){
            podState = "PARTIALlY_RUNNING "
        }

        JsonObject response = new JsonObject()
        response.addProperty("GCP_Pod_State",podState )
        response.add("GCP_Pod_Instances", jsonObj)
        aasdk.Log.Info("gcp resource state: ${JsonObject.toString()}")
        return response
    }

}
