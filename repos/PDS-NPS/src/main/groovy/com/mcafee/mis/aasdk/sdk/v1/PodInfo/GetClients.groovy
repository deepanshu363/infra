package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the list of clients listed in the POD config json file
 * @version 1
 * @deprecated  Replaced by {@link com.mcafee.mis.aasdk.sdk.v2.PodInfo.GetClients}
 */
public class GetClients extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetClients
     *
     * @return List of MachineData with all clients that are listed in the POD config { hostName: "", ipAddress: "", domain: "", password: "", username: "", fqdn: "" }
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        ArrayList<MachineData> machines

        machines = GetAllClients(AASDKService.getAASDK())

        JsonBuilder json = new JsonBuilder(machines)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetAllClients
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return ArrayList<com.mcafee.mis.aasdk.commonMachineData> containing clients listed in the json
     */
    public static ArrayList<MachineData> GetAllClients(Core aasdk) {
        ArrayList<MachineData> machines = AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.CLIENT)
        return machines
    }
}