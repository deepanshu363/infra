package com.mcafee.mis.aasdk.sdk.v1.Products.MVISION_EDR

import com.mcafee.mis.aasdk.app.epo.EPORemoteCommand
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.common.MachineData

import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Configure MVision EDR
 * @version 1
 */
class ConfigureMVisionEDR extends AASDKHttpServlet {
    /**
     * GET Products/MVISION_EDR/ConfigureMVisionEDR
     *
     * @return Task details {"Name":"", "Status":boolean, "Details":""}
     * @return 200
     */

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        def result = new JsonBuilder()
        def finalResult = false
        def root

        AASDKService.AASDK.Log.Info("Started")
        ArrayList<MachineData> epoMachines =  AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        AASDKService.AASDK.Log.Info(epoMachines.toString())

        EPORemoteCommand remoteCommand = new EPORemoteCommand(AASDKService.AASDK, epoMachines[0].hostName)

        if(remoteCommand.setDXLCloudDataBusUrl(false, true).ResultType
                == Constants.RESULT_TYPE.SUCCESS) {
            AASDKService.AASDK.Log.Info("EDRConfig: setDXLCloudDataBusUrl() true")
            finalResult = true
        } else {
            AASDKService.AASDK.Log.Error("EDRConfig: setDXLCloudDataBusUrl() failed")
        }

        if(finalResult && remoteCommand.updateProxySettings()) {
            AASDKService.AASDK.Log.Info("EDRConfig: updateProxySettings successful")
            finalResult = true
        } else {
            AASDKService.AASDK.Log.Error(" EDRConfig: updateProxySettings failed")
            finalResult = false
        }

        if(finalResult && remoteCommand.setDatabusCloudTokenType()) {
            AASDKService.AASDK.Log.Info("EDRConfig: setDatabusCloudTokenType() true")
            finalResult = true
        } else {
            AASDKService.AASDK.Log.Error("EDRConfig: setDatabusCloudTokenType() failed")
            finalResult = false
        }

        if(finalResult && remoteCommand.getEDRConnectionStatus().ResultType == Constants.RESULT_TYPE.SUCCESS) {
            AASDKService.AASDK.Log.Info("EDRConfig: getEDRConnectionStatus() successful")
            finalResult = true
        } else {
            AASDKService.AASDK.Log.Error("EDRConfig: getEDRConnectionStatus() failed")
            finalResult = false
        }

        if(finalResult) {
            root = result Name: "Setup EDR", Status: true, Details: "EDR Setup and synchronization successful."
        } else {
            root = result Name: "Setup EDR", Status: false, Details: "EDR Setup and synchronization failed."
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result.toPrettyString())
    }
}
