package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.SnapshotData
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.provision.AWS
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Returns all pod snapshot data for the pod
 * @version 1
 */
public class GetPodSnapshots extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/GetPodSnapshots
     * @param (Optional)includeTime - true returns all the snapshot details. Includes snapshot name, the time when each snapshot was created and its corresponding machine list.
     * Defaults to false which returns a list of full pod snapshot names only.
     *
     * @return List of Snapshots
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AASDKService.AASDK.Log.Info("GetPodSnapshots.doGet ENTERED")

        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        boolean includeTime = AASDKService.getBooleanParam(params, "includeTime", false)

        JsonBuilder json
        if(includeTime){
            json = new JsonBuilder(GetAllSnapshotsData(AASDKService.AASDK))
        }else{
            json = new JsonBuilder(GetAllPodSnapshots(AASDKService.AASDK))
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
    * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.GetAllPodSnapshots
    *
    * * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
    *
    * @return List of string
    */
    public static ArrayList<String> GetAllPodSnapshots(Core aasdk) {
        try {
            ArrayList<SnapshotData> allSnapshots = GetAllSnapshotsData(aasdk)
            ArrayList<String> allSnapshotNames = new ArrayList<String>()
            allSnapshots.each {
                allSnapshotNames.add(it.snapshotName)
            }
            return allSnapshotNames
        } catch(Exception ex) {
            aasdk.Log.Error("Unable to to get snapshots - ${ex.message}")
        }

        return null
    }

    /**
    * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.GetAllSnapshotsData
    *
    * * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
    *
    * @return List of snapshot data
    */
    public static ArrayList<SnapshotData> GetAllSnapshotsData(Core aasdk) {
        OSLayer osLayer = AASDKService.getOSLayer()
        return osLayer.getSnapshotsData()
    }
}