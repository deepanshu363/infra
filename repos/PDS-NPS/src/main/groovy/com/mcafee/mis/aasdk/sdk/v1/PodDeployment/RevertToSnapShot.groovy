package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Revert request machines to a snapshot
 * @version 1
 */
public class RevertToSnapShot extends AASDKHttpServlet {
    /**
     * POST /PodDeployment/RevertToSnapShot
     *
     * @param name - Name of the snapshot to revert to
     * @param isPodSnapshot - (Optional) Indicates if the snapshot you are reverting to is a complete POD snapshot (true/false)
     *
     * @param data : { "machines": ["935EPO", "935SQL"] } - Optional list of hostnames of the machines to revert, defaults to all. Need to be sent as raw body with the request.
     *
     * @return Boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_400_Bad_Request
        boolean result = false

        Map params = AASDKService.getParamsAndRequestBody(req)
        ArrayList<Machine> requestedMachines = new ArrayList<Machine>()
        OSLayer osLayer = AASDKService.getOSLayer()
        ArrayList<Machine> machines = osLayer.getMachines()

        if(null == params.get("machines")) {
            requestedMachines = machines
        } else {
            ArrayList<String> requestedMachinename = AASDKService.getStringListParam(params, "machines", null)
            machines.each{
                if(it.getName() in requestedMachinename){
                    requestedMachines.add(it)
                }
            }
        }

        String snapShotName = AASDKService.getStringParam(params, "name", null)
        if (null == snapShotName) {
            AASDKService.AASDK.Log.Debug("No snapshotname found")
        } else {
            boolean isWholePodSnap = AASDKService.getBooleanParam(params, "isPodSnapshot", false)
            if(!isWholePodSnap){
                snapShotName = "VM_" + snapShotName
            }
            AASDKService.AASDK.Log.Debug("snapshotname:" + snapShotName)
            AASDKService.AASDK.Log.Debug("requested machines: " + requestedMachines)
            try{
                result = RevertToNamedSnapShot(AASDKService.AASDK, snapShotName, requestedMachines)
                if(result){
                    status = HttpStatus.ORDINAL_200_OK
                }
            }catch(Exception ex){
                AASDKService.AASDK.Log.Error(ex.message)
            }
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodDeployment.RevertToNamedSnapShot
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param snapShotName - String snapshot name
     * @param requestedMachines - ArrayList<com.mcafee.mis.aasdk.os.Machine> or null for all machines
     *
     * @return boolean
     */
    public static boolean RevertToNamedSnapShot(Core aasdk, String snapShotName, ArrayList<Machine> requestedMachines = null) {
        try {
            OSLayer osLayer = AASDKService.getOSLayer()
            aasdk.Log.Debug ("Parameters: " + snapShotName + ", " + requestedMachines )
            return osLayer.revertToSnapshot(snapShotName, requestedMachines, true, true, true)
        } catch(Exception ex) {
            aasdk.Log.Error("Unable to revert to snapshot")
            aasdk.Log.Error(ex.message)
            return false
        }
    }
}
