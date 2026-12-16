//file:noinspection GrUnnecessaryPublicModifier
//The above line eliminates warnings about unnecessary public modifiers on methods that are implicitly public
package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

//FutureBill:  Refactor this solution so we have an InstallForeignEPOAgents and InstallForeignHXAgents POST targets
//FutureBill:  Refactor the API so we separate the EPO and HX foreign agent installers.  Rework ePortal to use them independently.

/**
 * Installs agents from this controller's pod's EPO and/or HXSERVER machines onto client machines in another pod
 * @version 1
 */
public class InstallForeignAgents extends AASDKHttpServlet {

    /**
     * POST /PodMgmt/InstallForeignAgents
     * @param podList - A list of (foreign) pod numbers to install the local pod's agents on
     * @param installEPOAgents - Boolean instructing whether to install EPO agents on the foreign pod clients
     * @param installHXAgents - Boolean instructing whether to install EPO agents on the foreign pod clients
     *
     * @return JSON containing keys for HX, HXFailed, ePO, and ePOFailed.  Each key contains a list of machine IP's onto which the corresponding agent was loaded or failed to load.
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Core aasdk = AASDKService.getAASDK()
        aasdk.Log.Info("Handling POST to /v1.0/PodMgmt/InstallForeignAgents")

        int status = HttpStatus.ORDINAL_200_OK
        Map ePOAgentInstallResults = null
        Map hxAgentInstallResults = null

        Map params = AASDKService.getParamsAndRequestBody(req)
        if (params != null) {
            aasdk.Log.Trace("InstallForeignAgents POST parameters: " + Arrays.toString(params.entrySet().toArray()))

            ArrayList<String> podList = AASDKService.getStringListParam(params, "podList", null)
            if(podList != null) {
                aasdk.Log.Info("Pod list for receiving foreign agents:  [${podList.join(", ")}]")

                if(AASDKService.getBooleanParam(params, "installEPOAgents", false)) {
                   ePOAgentInstallResults = InstallForeignEPOAgents.installEPOAgentsOnPodClients(podList, true, false, false)
                    if (ePOAgentInstallResults == null) {
                        aasdk.Log.Error("InstallForeignEPOAgents.installAgentOnPodClients returned null")
                    }
                } else {
                    aasdk.Log.Warn("installEPOAgents parameter not found in parameters to POST InstallForeignAgents")
                }

                if(AASDKService.getBooleanParam(params, "installHXAgents", false)) {
                    hxAgentInstallResults = InstallForeignHXAgents.installHXAgentsOnPodClients(podList, true, true, true)
                    if (hxAgentInstallResults == null) {
                        aasdk.Log.Error("InstallForeignHXAgents.installAgentOnPodClients returned null")
                    }
                } else {
                    aasdk.Log.Warn("installHXAgents parameter not found in parameters to POST InstallForeignAgents")
                }

            } else {
                aasdk.Log.Error("Failed to find podList in input parameters to InstallForeignAgents POST")
            }
        } else {
            aasdk.Log.Error("Could not parse parameters from InstallForeignAgents POST request")
        }

        Map returnResult = [:]
        if (ePOAgentInstallResults) {
            returnResult.put("ePO", [])
            returnResult.put("ePOFailed", [])
            if(ePOAgentInstallResults.containsKey("installed"))
                returnResult.put("ePO", ePOAgentInstallResults["installed"])
            if(ePOAgentInstallResults.containsKey("failed"))
                returnResult.put("ePOFailed", ePOAgentInstallResults["failed"])
        }

        if (hxAgentInstallResults) {
            returnResult.put("HX", [])
            returnResult.put("HXFailed", [])
            if(hxAgentInstallResults.containsKey("installed"))
                returnResult.put("HX", hxAgentInstallResults["installed"])
            if(hxAgentInstallResults.containsKey("failed"))
                returnResult.put("HXFailed", hxAgentInstallResults["failed"])
        }

        JsonBuilder json = new JsonBuilder(returnResult)
        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

}
