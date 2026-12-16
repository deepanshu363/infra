package com.mcafee.mis.aasdk.sdk.v2.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the list of clients listed in the POD config json file
 * @version 2
 */
public class GetClients extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetClients
     *
     * @param (Optional)returnCapabilities - true, false
     *
     * @return List of MachineData with all clients that are listed in the POD config { hostName: "", ipAddress: "", domain: "", password: "", username: "", fqdn: "" }
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        ArrayList<MachineData> machines

        Map params = AASDKService.getParamsAndRequestBody(req, false)

        boolean returnCapabilities = AASDKService.getBooleanParam(params, "returnCapabilities", false)

        if(returnCapabilities) {
            AASDKService.getAASDK().Log.Info("Fetching Machine Capabilities.")
        }

        machines = AASDKService.getOSLayer().getMachineDatasByRoleTypeEx(Constants.ROLE_TYPE.CLIENT, false, returnCapabilities)

        JsonBuilder json = new JsonBuilder(machines)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }
}