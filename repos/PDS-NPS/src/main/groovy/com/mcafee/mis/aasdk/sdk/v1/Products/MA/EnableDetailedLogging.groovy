package com.mcafee.mis.aasdk.sdk.v1.Products.MA

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands

/**
 * EnableDetailedLogging
 * @version 1
 */
class EnableDetailedLogging extends AASDKHttpServlet {
    /**
     * GET /Products/MA/EnableDetailedLogging
     * @param policyName (Optional) - String (Default = "CDADefault")
     * @return Task details {"Name":"","Status":boolean,"Details":""}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        JsonBuilder result = new JsonBuilder()

        Map params = AASDKService.getParamsAndRequestBody(req)
        String policyName = AASDKService.getStringParam(params, "policyName", "CDADefault")

        ArrayList<MachineData> epoMachines = AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        AASDKService.AASDK.Log.Info(epoMachines.toString())

        epoMachines.each { epoMachine ->
            EPORemoteCommands remoteCommands = new EPORemoteCommands(AASDKService.AASDK, epoMachine.hostName)
            if(remoteCommands.enableMADetailedLogging(policyName)) {
                AASDKService.AASDK.Log.Info("Successfully modified McAfee Agent policy to enable detailed-logging.")
                result Name: "EnableDetailedLogging", Status: true, Details: "EnableDetailedLogging successful."
            } else {
                AASDKService.AASDK.Log.Error("Failed to modify McAfee Agent policy to enable detailed-logging.")
                result Name: "EnableDetailedLogging", Status: false, Details: "EnableDetailedLogging failed."
            }
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result.toPrettyString())
    }
}
