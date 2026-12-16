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
 * Revert requested machines to a snapshot
 * @version 2
 */
public class Revert extends HttpServlet {
    /**
     * POST /Snapshot/Revert
     *
     * @param snapshotName - Name of the snapshot to revert to
     *
     * @param data : { "machines": ["935EPO", "935SQL"] } - Required list of hostnames of the machines to revert. Need to be sent as raw body with the request.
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
            AASDKService.writeJsonResponse(resp, theResult, HttpStatus.ORDINAL_400_Bad_Request)
            return
        }

        Map params = AASDKService.getParamsAndRequestBody(req)
        String snapshotName = AASDKService.getStringParam(params, "snapshotName", null)

        if (null == snapshotName) {
            AASDKService.AASDK.Log.Error("Returning HTTP 400. snapshotName not provided")
            theResult["result"] = false
            theResult["message"] = "snapshotName not provided."
            AASDKService.writeJsonResponse(resp, theResult, HttpStatus.ORDINAL_400_Bad_Request)
            return
        }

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

        AASDKService.AASDK.Log.Info("_Revert(${snapshotName}, ${requestedMachines.collect {it.getName()}})")
        Thread toAdd = _Revert(AASDKService.AASDK, snapshotName, requestedMachines)
        boolean toRet = AASDKService.getThreadHelper().addThread(toAdd)
        AASDKService.AASDK.Log.Info("From addThread: ${toRet}")
        theResult["result"] = toRet
        theResult["message"] = "RevertSnapshot started successfully"
        if(!toRet) {
            theResult["message"] = "RevertSnapshot failed"
        }

        AASDKService.AASDK.Log.Info("Return from Revert: ${theResult}")
        AASDKService.writeJsonResponse(resp, theResult)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v2.Snapshot._Revert
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param snapshotName - String snapshot name
     * @param requestedMachines - ArrayList<com.mcafee.mis.aasdk.os.Machine> or null for all machines
     *
     * @return Thread for the task
     */
    static Thread _Revert(Core aasdk, String snapshotName, ArrayList<Machine> requestedMachines = null) {
        Thread theThread = Thread.start("RevertSnapshot", {
            try {
                aasdk.Log.Info("_Revert: begin")
                return AASDKService.getOSLayer().revertToSnapshot(snapshotName, requestedMachines, true, true, true)
            } catch(Exception ex) {
                aasdk.Log.Error("_Revert: Unable to start thread", ex)
            } finally {
                aasdk.Log.Info("_Revert: end")
                aasdk.Log.syncLog()
            }
        })
        return theThread
    }
}
