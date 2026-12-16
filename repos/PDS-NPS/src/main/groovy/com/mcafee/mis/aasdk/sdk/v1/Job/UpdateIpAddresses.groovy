package com.mcafee.mis.aasdk.sdk.v1.Job

import com.mcafee.mis.aasdk.common.Constants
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
 * Update the IP Addresses for all of the machines in the POD
 * @version 1
 */
class UpdateIpAddresses extends AASDKHttpServlet {
    /**
     * POST /Job/UpdateIpAddresses
     *
     * @return 200
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        boolean result = true

        try {
            Map params = AASDKService.getParamsAndRequestBody(req, false)
            int timeout = AASDKService.getIntegerParam(params, "timeout", 15)
            AASDKService.AASDK.Log.Info("Timeout is ${timeout} seconds")
            OSLayer osLayer = AASDKService.getOSLayer()
            if(osLayer.getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY).size() == 0) {
                osLayer.updatePropertiesFile(null, null, true, timeout)
            } else {
                ArrayList<Machine> allMachinesExceptCtrl = osLayer.getMachines(false)
                String newDomainName = AASDKService.AASDK.Config.getActiveDirectoryDomainName()
                osLayer.updatePropertiesFile(allMachinesExceptCtrl, newDomainName, true, timeout)
                osLayer.updatePropertiesFile(osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER), null, true, timeout)
            }
            AASDKService.AASDK.Config.loadPropsFile()
        } catch(Exception ignore) {
            result = false
        }

        JsonBuilder json = new JsonBuilder(result)
        resp.getWriter().print(json.toPrettyString())
    }
}