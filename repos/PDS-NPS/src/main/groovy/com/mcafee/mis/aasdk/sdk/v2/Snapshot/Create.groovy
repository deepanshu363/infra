package com.mcafee.mis.aasdk.sdk.v2.Snapshot

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.apache.commons.lang.StringUtils
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Create a snapshot for the requested machines
 * @version 2
 */
public class Create extends HttpServlet {
    /**
     * POST /Snapshot/Create
     *
     * @param snapshotName - Name of the snapshot to create
     * @param includeMemory - (Optional) Indicate if you want a live snapshot (true/false)  Default: false
     * @param powerOn - (Optional) Indicate if you want the machines powered On after the snapshot is created (true/false)  Default: true
     *
     * @param data : { "machines": ["935EPO", "935SQL"] } - Required list of hostnames of the machines to snapshot. Needs to be sent as raw body with the request.
     *
     * @return Boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HashMap theResult = [result: true, message: ""]

        String stuffInProgress = AASDKService.getThreadHelper().anyBlockingOperations()
        if(!StringUtils.isEmpty(stuffInProgress)) {
            theResult["result"] = false
            theResult["message"] = "${stuffInProgress} operation is still in progress"
            AASDKService.writeJsonResponse(resp, theResult)
            return
        }

        Map params = AASDKService.getParamsAndRequestBody(req)
        String snapshotName = AASDKService.getStringParam(params, "snapshotName", null)

        if (null == snapshotName) {
            AASDKService.AASDK.Log.Error("Returning HTTP 400. snapshotName not provided.")
            theResult["result"] = false
            theResult["message"] = "snapshotName not provided."
            AASDKService.writeJsonResponse(resp, theResult, HttpStatus.ORDINAL_400_Bad_Request)
            return
        }

        boolean includeMemory = AASDKService.getBooleanParam(params, "includeMemory", false)
        boolean powerOn = AASDKService.getBooleanParam(params, "powerOn", true)
        ArrayList<Machine> machines = AASDKService.getOSLayer().getMachines(true)
        ArrayList<Machine> requestedMachines = new ArrayList<Machine>()
        if(null != params.get("machines")) {
            ArrayList<String> requestedMachinesname = AASDKService.getStringListParam(params, "machines", null)
            machines.each{
                if(it.getName() in requestedMachinesname){
                    requestedMachines.add(it)
                }
            }
        }
        if( requestedMachines.size() == 0 ) {
            AASDKService.AASDK.Log.Error("Returning HTTP 400. machines not provided")
            theResult["result"] = false
            theResult["message"] = "machines not provided"
            AASDKService.writeJsonResponse(resp, theResult, HttpStatus.ORDINAL_400_Bad_Request)
            return
        }

        AASDKService.AASDK.Log.Info("_Create(${snapshotName}, ${requestedMachines.collect {it.getName()}}, ${powerOn}, ${includeMemory})")
        Thread toAdd = _Create(AASDKService.AASDK, snapshotName, requestedMachines, powerOn, includeMemory)
        boolean toRet = AASDKService.getThreadHelper().addThread(toAdd)
        AASDKService.AASDK.Log.Info("From addThread: ${toRet}")
        theResult["result"] = toRet
        theResult["message"] = "CreateSnapshot started successfully"
        if(!toRet) {
            theResult["message"] = "CreateSnapshot failed"
        }

        AASDKService.AASDK.Log.Info("Return from Create: ${theResult}")
        AASDKService.writeJsonResponse(resp, theResult)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v2.Snapshot._Create
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param snapshotName - String snapshot name
     * @param requestedMachines - ArrayList<com.mcafee.mis.aasdk.os.Machine> or null for all machines
     * @param includeMemory - boolean for whether or not to include memory with the snapshot
     *
     * @return Thread for the task
     */
    public static Thread _Create(Core aasdk, String snapshotName, ArrayList<Machine> requestedMachines = null, boolean powerOn, boolean includeMemory) {
        Thread theThread = Thread.start("CreateSnapshot", {
            try {
                aasdk.Log.Info("_Create: begin")
                return AASDKService.getOSLayer().createSnapshot(snapshotName, requestedMachines, powerOn, includeMemory)
            } catch(Exception ex) {
                aasdk.Log.Error("_Create: Unable to start thread", ex)
            } finally {
                aasdk.Log.Info("_Create: end")
                aasdk.Log.syncLog()
            }
        })
        return theThread
    }
}
