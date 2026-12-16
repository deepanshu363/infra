package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.SnapshotData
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
 * Returns all VM snapshot data for the pod or a specific host
 * @version 1
 */
public class GetVMSnapshots extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/GetVMSnapshots
     * @param (Optional)hostName - Optional hostname for the system you want to return the snapshots of
     *
     * @return List of Snapshots
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String hostName = AASDKService.getStringParam(params, "hostName", null)

        JsonBuilder json
        if(hostName != null){
            json = new JsonBuilder(GetSpecificVMSnapshots(AASDKService.AASDK, hostName))
        }else{
            json = new JsonBuilder(GetAllVMSnapshots(AASDKService.AASDK))
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.GetAllVMSnapshots
     *
     * * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return List of snapshots in JSON
     */
    public static ArrayList<String> GetAllVMSnapshots(Core aasdk) {
        OSLayer osLayer = AASDKService.getOSLayer()
        return osLayer.getVMSnapshotsData()
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.GetSpecificVMSnapshots
     *
     * * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return List of snapshot data for the desired hostName
     */
    public static ArrayList<String> GetSpecificVMSnapshots(Core aasdk, String hostName) {
        OSLayer osLayer = AASDKService.getOSLayer()
        ArrayList<String> allSnaps = osLayer.getVMSnapshotsData()
        ArrayList<String> vmSnaps = new ArrayList<>()

        allSnaps.each{ snap ->
            if( snap["machineslist"].contains(hostName) ){
                vmSnaps.add(snap)
            }
        }

        return vmSnaps
    }
}