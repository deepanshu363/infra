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
 * SetAutoRebootDuringProductDeployment
 * @version 1
 */
class SetAutoRebootDuringProductDeployment extends AASDKHttpServlet {
    /**
     * GET /Products/MA/SetAutoRebootDuringProductDeployment
     * @param allowReboot (Optional) - true/false (Default = true)
     * @param policyName (Optional) - String (Default = "My Default")
     * @return Task details {"Name":"","Status":boolean,"Details":""}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        def result = new JsonBuilder()
        def finalResult = false
        def root

        Map params = AASDKService.getParamsAndRequestBody(req)
        boolean allowReboot = AASDKService.getBooleanParam(params, "allowReboot", true)
        String policyName = AASDKService.getStringParam(params, "policyName", "My Default")

        ArrayList<MachineData> epoMachines = AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        AASDKService.AASDK.Log.Info(epoMachines.toString())

        EPORemoteCommands remoteCommands = new EPORemoteCommands(AASDKService.AASDK, epoMachines[0].hostName)

        if(!remoteCommands.updateMAPoliciesToSetRebootDuringProductDeployment(policyName,allowReboot)) {
            AASDKService.AASDK.Log.Error("Allowing auto-reboot for products that require a reboot after deployment FAILED.")
            finalResult = false
        } else {
            AASDKService.AASDK.Log.Info("Allowing auto-reboot for products that require a reboot after deployment PASSED.")
            finalResult = true
        }

        if(finalResult) {
            root = result Name: "SetAutoRebootDuringProductDeployment", Status: true, Details: "SetAutoRebootDuringProductDeployment successful."
        } else {
            root = result Name: "SetAutoRebootDuringProductDeployment", Status: false, Details: "SetAutoRebootDuringProductDeployment failed."
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result.toPrettyString())
    }
}
