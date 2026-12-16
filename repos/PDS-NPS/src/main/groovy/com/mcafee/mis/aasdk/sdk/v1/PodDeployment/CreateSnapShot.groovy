package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.sdk.v1.Job.BuildDone
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Create a snapshot for the requested machines
 *
 * @deprecated This API has been deprecated. Please use /v2/Snapshot/Create for creating snapshots
 *
 * @version 1
 */

@Deprecated
public class CreateSnapShot extends AASDKHttpServlet {
    /**
     * POST /PodDeployment/CreateSnapShot
     *
     * @param name - Name of the snapshot to create
     * @param includeMemory - (Optional) Indicate if you want a live snapshot (true/false)
     *
     * @param data : { "machines": ["935EPO", "935SQL"] } - Optional list of hostnames of the machines to snapshot, defaults to all. Need to be sent as raw body with the request.
     *
     * @return Boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_500_Internal_Server_Error
        boolean result = false

        Map params = AASDKService.getParamsAndRequestBody(req)
        String snapShotName = AASDKService.getStringParam(params, "name", null)
        boolean verboseReturn = AASDKService.getBooleanParam(params, "verboseReturn", false)

        if (null == snapShotName) {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            boolean includeMemory = AASDKService.getBooleanParam(params, "includeMemory", false)
            if(includeMemory){
                AASDKService.AASDK.Log.Info("Asking for permission to take with-memory snapshot")
                String tmp = BuildDone.callGetSnapshotPermission(AASDKService.AASDK)
                if(!tmp.startsWith("Success")) {
                    AASDKService.AASDK.Log.Error("Failed to get permission to take with-memory snapshot")
                    if(!verboseReturn) {
                        tmp = false
                    }
                    JsonBuilder json = new JsonBuilder(tmp)
                    resp.setContentType("application/json")
                    resp.setStatus(HttpStatus.ORDINAL_507_Insufficient_Storage)
                    resp.getWriter().print(json.toPrettyString())
                    return
                }
            }
            OSLayer osLayer = AASDKService.getOSLayer()
            ArrayList<Machine> machines = osLayer.getMachines()
            ArrayList<Machine> requestedMachines = new ArrayList<Machine>()
            if(null == params.get("machines")) {
                requestedMachines = machines
            } else {
                ArrayList<String> requestedMachinesname = AASDKService.getStringListParam(params, "machines", null)
                machines.each{
                    if(it.getName() in requestedMachinesname){
                        requestedMachines.add(it)
                    }
                }
                snapShotName = "VM_" + snapShotName
            }
            if(requestedMachines.size()==0){
                status = HttpStatus.ORDINAL_400_Bad_Request
            }else{
                result = CreateNamedSnapShot(AASDKService.AASDK, snapShotName, requestedMachines, includeMemory)
                status = HttpStatus.ORDINAL_200_OK
            }
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodDeployment.CreateSnapShot
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param snapShotName - String snapshot name
     * @param requestedMachines - ArrayList<com.mcafee.mis.aasdk.os.Machine> or null for all machines
     *
     * @return Raw POD config as Object
     */
    public static boolean CreateNamedSnapShot(Core aasdk, String snapShotName, ArrayList<Machine> requestedMachines = null, boolean memory) {
        try {
            OSLayer osLayer = AASDKService.getOSLayer()
            return osLayer.createSnapshot(snapShotName, requestedMachines, memory)
        } catch(Exception ex) {
            aasdk.Log.Error("Unable to create snapshot")
            aasdk.Log.Error(ex.message)
            return false
        }
    }
}
