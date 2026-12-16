package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Adds new NIC to machine
 * @version 1
 */
public class AddNicToMachine extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/AddNicToMachine
     * @param hostName - Machine to which you add a new NIC
     * @param (Optional)nicType - Optional - default value is "VMXNET3"
     *
     * @return List of Snapshots
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String hostName = AASDKService.getStringParam(params, "hostName", null)
        String nicType = AASDKService.getStringParam(params, "nicType", "VMXNET3")

        JsonBuilder json
        if(hostName != null){
            json = new JsonBuilder(AddNewNIC(AASDKService.AASDK, hostName, nicType))
        }else{
            String errorMessage = "Machine not specified..."
            json = new JsonBuilder(errorMessage)
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.AddNewNIC
     *
     * * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return
     */
    public static boolean AddNewNIC(Core aasdk, String hostName, String nicType) {
        aasdk.Log.Info("Attempting to add NIC of type ${nicType} to ${hostName} ...")

        ArrayList<Machine> machines = AASDKService.getOSLayer().getMachines(true)
        Machine machineToAdd = null
        machines.each {
            if(it.getName().toLowerCase() == hostName.toLowerCase()){
                machineToAdd = it
            }
        }

        if(machineToAdd == null) {
            aasdk.Log.Error("Unable to find machine: ${hostName} ...")
            return false
        } else {
            return AASDKService.getOSLayer().addNicToMachine(machineToAdd,nicType)
        }
    }
}