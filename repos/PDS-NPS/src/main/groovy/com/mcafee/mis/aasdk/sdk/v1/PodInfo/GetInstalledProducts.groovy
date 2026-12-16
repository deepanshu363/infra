package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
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
 * NOT IMPLEMENTED
 * @version 1
 */
public class GetInstalledProducts extends AASDKHttpServlet {
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        ArrayList<Machine> machines

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String roleType = AASDKService.getStringParam(params, "roleType", null)
        if (null != roleType) {
            machines = GetMachinesByRoleType(AASDKService.getAASDK(), Constants.ROLE_TYPE.valueOf(roleType.toUpperCase()))
        } else {
            machines = GetAllMachines(AASDKService.getAASDK())
        }

        JsonBuilder json = new JsonBuilder(machines)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    public static ArrayList<Machine> GetMachinesByRoleType(Core aasdk, Constants.ROLE_TYPE roleType) {
        ArrayList<Machine> machines = AASDKService.getOSLayer().getMachinesByRole(roleType)
        return machines
    }

    public static ArrayList<Machine> GetAllMachines(Core aasdk) {
        ArrayList<Machine> machines = AASDKService.getOSLayer().getMachines()
        return machines
    }
}
