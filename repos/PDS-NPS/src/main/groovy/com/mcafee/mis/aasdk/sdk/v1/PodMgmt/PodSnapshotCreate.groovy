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
 * Create a snapshot for the requested machines
 *
 * @deprecated This API has been deprecated. Please use /v2/Snapshot/Create for snapshot creation
 *
 * @version 1
 */

@Deprecated
public class PodSnapshotCreate extends AASDKHttpServlet {
    /**
     * POST /PodMgmt/PodSnapshotCreate
     *
     * @param name - Name of the snapshot to create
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
            result = _PodSnapshotCreate(AASDKService.AASDK, snapshotName) ? "True" : "False"
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt._PodSnapshotCreate
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param snapShotName - String snapshot name
     *
     * @return boolean
     */
    public static boolean _PodSnapshotCreate(Core aasdk, String snapShotName) {
        OSLayer osLayer = AASDKService.getOSLayer()
        return osLayer.createSnapshot(snapShotName, osLayer.getMachines())
    }
}