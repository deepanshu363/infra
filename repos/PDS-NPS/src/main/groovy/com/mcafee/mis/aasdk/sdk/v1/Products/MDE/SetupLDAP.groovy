package com.mcafee.mis.aasdk.sdk.v1.Products.MDE

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands

/**
 * SetupLDAP
 * @version 1
 */
class SetupLDAP extends AASDKHttpServlet {
    /**
     * GET /Products/MDE/SetupLDAP
     *
     * @return Task details {"Name":"","Status":boolean,"Details":""}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        def result = new JsonBuilder()
        def finalResult = false
        def root

        AASDKService.AASDK.Log.Info("Started")
        ArrayList<Machine> epoMachines =  AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
        AASDKService.AASDK.Log.Info(epoMachines.toString())

        EPORemoteCommands remoteCommands = new EPORemoteCommands(AASDKService.AASDK, epoMachines[0].name)

        if(remoteCommands.addRegisteredLDAPServer(epoMachines[0])) {
            AASDKService.AASDK.Log.Info("MDEConfig: addRegisteredServer() true")
            finalResult = true
        } else {
            AASDKService.AASDK.Log.Error("MDEConfig: addRegisteredServer() failed")
        }

        if(finalResult && remoteCommands.runServerTaskByName("LdapSync.servertasks.ldapsync")) {
            AASDKService.AASDK.Log.Info("MDEConfig: runServerTask(taskUID) true")
        } else {
            AASDKService.AASDK.Log.Error(" MDEConfig: runServerTask(taskUID) failed")
            finalResult = false
        }

        if(finalResult) {
            root = result Name: "Setup LDAP", Status: true, Details: "LDAP creation and synchronization successful."
        } else {
            root = result Name: "Setup LDAP", Status: false, Details: "LDAP creation and synchronization failed."
        }


        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result.toPrettyString())
    }
}
