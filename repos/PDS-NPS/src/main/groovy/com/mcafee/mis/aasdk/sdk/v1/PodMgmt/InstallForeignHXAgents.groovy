//file:noinspection GrUnnecessaryPublicModifier
//The above line eliminates warnings about unnecessary public modifiers on methods that are implicitly public
package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.applications.HXAgentBase
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Installs agents from this controller's pod's EPO and/or HXSERVER machines onto client machines in another pod
 * @version 1
 */
public class InstallForeignHXAgents extends AASDKHttpServlet {

    /**
     * POST /Agent/InstallForeignHXAgents
     * @param podList - A list of (foreign) pod numbers to install the local pod's HX agents on
     * @param installWinAgents - Boolean instructing whether to install HX agents on the foreign pod Windows clients
     * @param installMacAgents - Boolean instructing whether to install HX agents on the foreign pod Mac clients
     * @param installLinuxAgents - Boolean instructing whether to install HX agents on the foreign pod Linux clients
     *
     * @return JSON containing keys for installed, and failed.  Each key contains a list of machine IP's onto which the corresponding agent was loaded or failed to load.
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Core aasdk = AASDKService.getAASDK()
        aasdk.Log.Info("Handling POST to /v1.0/Agent/InstallForeignHXAgents")

        int status = HttpStatus.ORDINAL_200_OK
        Map returnResult = [:]

        Map params = AASDKService.getParamsAndRequestBody(req)
        if (params != null) {
            aasdk.Log.Trace("InstallForeignHXAgents POST parameters: " + Arrays.toString(params.entrySet().toArray()))

            ArrayList<String> podList = AASDKService.getStringListParam(params, "podList", null)
            if(podList != null) {
                aasdk.Log.Info("Pod list for receiving foreign HX agents: [${podList.join(", ")}]")

                returnResult = installHXAgentsOnPodClients(podList,
                        AASDKService.getBooleanParam(params, "installWinAgents", false),
                        AASDKService.getBooleanParam(params, "installMacAgents", false),
                        AASDKService.getBooleanParam(params, "installLinuxAgents", false))
                if (returnResult == null) {
                    aasdk.Log.Error("installAgentsOnPodClients returned null")
                }
            } else {
                aasdk.Log.Error("Failed to find podList in input parameters to InstallForeignAgents POST")
            }
        } else {
            aasdk.Log.Error("Could not parse parameters from InstallForeignAgents POST request")
        }

        JsonBuilder json = new JsonBuilder(returnResult)
        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    public static Map installHXAgentsOnPodClients( ArrayList<String> podList, boolean installWinAgents, boolean installMacAgents, boolean installLinuxAgents) {
        Core aasdk = AASDKService.getAASDK()
        aasdk.Log.Info("installHXAgentsOnPodClients started")

        Map<String, ArrayList<String>> returnResult = ["requested":new ArrayList<String>(),
                                                       "eligible":new ArrayList<String>(),
                                                       "installed":new ArrayList<String>(),
                                                       "failed":new ArrayList<String>()]

        if (podList && podList.size()>0) {
            aasdk.Log.Info("installHXAgentsOnPodClients pod list: ${Arrays.toString(podList.toArray())}")

            String HXServerIP = StaticPodInfo.findLocalMachineIPByRole(Constants.ROLE_TYPE.HXSERVER)
            if(HXServerIP) {

                String ctrlFqdn = StaticPodInfo.findLocalMachineFQDNByRole(Constants.ROLE_TYPE.CONTROLLER)
                if(ctrlFqdn) {
                    podList.each {
                        //Target controller fqdn's only differ by pod#
                        String ctrl = "${it}${ctrlFqdn.substring(3)}".toUpperCase()
                        aasdk.Log.Info("Installing foreign HX Agents to pod controlled by ${ctrl}")

                        ArrayList<MachineInfo> ctrlClients = new ArrayList<MachineInfo>()
                        if(installWinAgents) {
                            ctrlClients.addAll(StaticPodInfo.getControllersClients(ctrl, Constants.OSTYPE.WINDOWS))
                        }
                        if(installMacAgents) {
                            ctrlClients.addAll(StaticPodInfo.getControllersClients(ctrl, Constants.OSTYPE.MAC))
                        }
                        if(installLinuxAgents) {
                            ctrlClients.addAll(StaticPodInfo.getControllersClients(ctrl, Constants.OSTYPE.LINUX))
                        }

                        Map<String, ArrayList<String>> installResults = HXAgentBase.InstallHXAgentOnClients(ctrlClients, null, null)
                        returnResult.keySet().each { String key->
                            if (key in installResults.keySet())
                                returnResult[key].addAll(installResults[key])
                        }
                    }

                    returnResult["installed"].each { String ip ->
                        aasdk.Log.Info("HXAgent installed on endpoint at ${ip}")
                    }
                    returnResult["failed"].each { String ip ->
                        aasdk.Log.Error("HXAgent installed failed on endpoint at ${ip}")
                    }

                } else {
                    aasdk.Log.Error("installHXAgentsOnPodClients:  Could not locate local controller's FQDN")
                }
            } else {
                aasdk.Log.Error("installHXAgentsOnPodClients:  Could not locate local HXServer in the local pod")
            }
        } else {
            aasdk.Log.Warn("installHXAgentsOnPodClients:  Pod List not provided or empty")
        }

        return returnResult
    }
}

