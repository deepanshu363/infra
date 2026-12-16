package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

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
 * Delete a snapshot for the requested machines
 *
 * @deprecated This API has been deprecated. Please use /v2/Snapshot/Delete for deleting snapshots
 *
 * @version 1
 */

@Deprecated
public class PodSnapshotDelete extends AASDKHttpServlet {
    /**
     * POST /PodMgmt/PodSnapshotDelete
     *
     * @param name - Name of the snapshot to delete.
     *
     * @return String
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        String result

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String snapshotName = AASDKService.getStringParam(params, "name", null)
        if (null == snapshotName) {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = "Required Parameter Missing: name"
        } else {
            result = _PodSnapshotDelete(AASDKService.AASDK, snapshotName) ? "True" : "False"
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt._PodSnapshotDelete
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param snapShotName - String snapshot name
     *
     * @return boolean
     */
    public static boolean _PodSnapshotDelete(Core aasdk, String snapShotName) {
        try {
            OSLayer osLayer = AASDKService.getOSLayer()
            return osLayer.deleteSnapshot(snapShotName, osLayer.getMachines())
        } catch(Exception ex) {
            aasdk.Log.Error("Unable to delete snapshot")
            aasdk.Log.Error(ex.message)
            return false
        }
    }
}