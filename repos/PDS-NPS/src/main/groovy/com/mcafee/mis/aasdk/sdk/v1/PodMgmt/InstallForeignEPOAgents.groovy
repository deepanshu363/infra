//file:noinspection GrUnnecessaryPublicModifier
//The above line eliminates warnings about unnecessary public modifiers on methods that are implicitly public
package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.os.provision.NoOperation
import com.mcafee.mis.aasdk.os.remoting.NRAgent
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Installs agents from this controller's pod's EPO onto client machines in another pod
 * @version 1
 */
public class InstallForeignEPOAgents extends AASDKHttpServlet {

    /**
     * POST /Agent/InstallForeignEPOAgents
     * @param podList - A list of (foreign) pod numbers to install the local pod's EPO agents on
     * @param installWinAgents - Boolean instructing whether to install EPO agents on the foreign pod Windows clients
     * @param installMacAgents - Boolean instructing whether to install EPO agents on the foreign pod Mac clients
     * @param installLinuxAgents - Boolean instructing whether to install EPO agents on the foreign pod Linux clients
     *
     * @return JSON containing keys for installed, and failed.  Each key contains a list of machine IP's onto which the corresponding agent was loaded or failed to load.
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Map returnResult = [:]
        Core aasdk = AASDKService.getAASDK()

        aasdk.Log.Info("Handling POST to /v1.0/Agent/InstallForeignEPOAgents")

        Map params = AASDKService.getParamsAndRequestBody(req)
        if (params != null) {
            aasdk.Log.Trace("InstallForeignEPOAgents POST parameters: " + Arrays.toString(params.entrySet().toArray()))

            ArrayList<String> podList = AASDKService.getStringListParam(params, "podList", null)
            if(podList != null) {
                aasdk.Log.Info("Pod list for receiving EPO foreign agents:  [${podList.join(", ")}]")

                returnResult = installEPOAgentsOnPodClients(podList,
                        AASDKService.getBooleanParam(params, "installWinAgents", false),
                        AASDKService.getBooleanParam(params, "installMacAgents", false),
                        AASDKService.getBooleanParam(params, "installLinuxAgents", false))

                if (returnResult == null) {
                    aasdk.Log.Error("installEPOAgentsOnPodClients returned null")
                }
            } else {
                aasdk.Log.Error("Failed to find podList in input parameters to InstallForeignEPOAgents POST")
            }
        } else {
            aasdk.Log.Error("Could not parse parameters from InstallForeignEPOAgents POST request")
        }

        JsonBuilder json = new JsonBuilder(returnResult)
        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    public static Map<String, ArrayList<String>> installEPOAgentsOnPodClients( ArrayList<String> podList, boolean installWinAgents, boolean installMacAgents, boolean installLinuxAgents) {
        Core aasdk = AASDKService.getAASDK()
        aasdk.Log.Info("InstallForeignEPOAgents started")

        ArrayList<String> agentsRequested  = new ArrayList<String>()
        ArrayList<String> agentsEligible  = new ArrayList<String>()
        ArrayList<String> agentsInstalled  = new ArrayList<String>()
        ArrayList<String> agentsFailed  = new ArrayList<String>()

        if (podList && podList.size()>0) {
            aasdk.Log.Info("InstallForeignEPOAgents pod list: ${Arrays.toString(podList.toArray())}")

            String EPOServerIP = StaticPodInfo.findLocalMachineIPByRole(Constants.ROLE_TYPE.EPO)
            if(EPOServerIP) {

                String ctrlFqdn = StaticPodInfo.findLocalMachineFQDNByRole(Constants.ROLE_TYPE.CONTROLLER)
                if(ctrlFqdn) {

                    podList.each {
                        //Target controller fqdn's only differ by pod#
                        String ctrl = "${it}${ctrlFqdn.substring(3)}".toUpperCase()
                        aasdk.Log.Info("Installing foreign ePO agents to pod controlled by ${ctrl}")

                        //For now, we only install ePO agents on Windows machines.
                        //FutureBill:  Add ability to install ePO agent on non-windows clients

                        ArrayList<MachineInfo> ctrlClients = new ArrayList<String>()
                        ArrayList<MachineInfo> ctrlClientsIneligible = new ArrayList<MachineInfo>()

                        if (installWinAgents) {
                            ctrlClients.addAll(StaticPodInfo.getControllersClients(ctrl, Constants.OSTYPE.WINDOWS))
                        }
                        if (installMacAgents) {
                            ctrlClientsIneligible.addAll(StaticPodInfo.getControllersClients(ctrl, Constants.OSTYPE.MAC))
                            aasdk.Log.Error("Mac installation of EPO Agents on foreign pods is not supporte (yet)")
                        }
                        if (installLinuxAgents) {
                            ctrlClientsIneligible.addAll(StaticPodInfo.getControllersClients(ctrl, Constants.OSTYPE.LINUX))
                            aasdk.Log.Error("Linux installation of EPO Agents on foreign pods is not supporte (yet)")
                        }

                        //Track requested clients and ineligible clients
                        ctrlClients.each {
                            agentsEligible.add(it.getIpAddress())
                            agentsRequested.add(it.getIpAddress())
                        }
                        ctrlClientsIneligible.each { agentsRequested.add(it.getIpAddress())}

                        //Get the local ePO creds for installing framepkg on foreign client
                        Credential creds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)

                        //Use NRA execute to have the endpoint retrieve and run epo framepkg from the local epo

                        //FutureBill:  We have a problem here... not all clients have curl!!!  Need to download the framepkg for all win clients and then upload to each
                        //  Rework this if lack of curl is an issue...Maybe we get lucky?
                        String cmd = "cmd.exe /c \"(curl -k https://${EPOServerIP}:443/Software/Current/EPOAGENT3000/Install/0409/FramePkg.exe --output c:\\Automation\\FramePkg.exe & c:\\Automation\\FramePkg.exe /INSTALL=AGENT /DOMAIN=${creds.getDomain()} /USERNAME=${creds.getUsername()} /PASSWORD=${creds.getPassword()} /FORCEINSTALL /INSTDIR=C:\\Automation\\TrellixAgent /SILENT)\""
                        aasdk.Log.Trace("Foreign ePO agent installer command:  " + cmd)
                        ctrlClients.each {
                            NRAgent nraAgent = new NRAgent(aasdk, it, new NoOperation(it))
                            if (nraAgent) {
                                boolean execFail
                                AResult execresult = nraAgent.executeAsync(cmd, 600)
                                execFail = (execresult.ResultType != Constants.RESULT_TYPE.SUCCESS)
                                if (!execFail) {
                                    Thread.sleep(1500)
                                    execresult = nraAgent.waitForExecuteAsync(execresult.PID, execresult.StartTime, 600)
                                    execFail = (execresult.ResultType != Constants.RESULT_TYPE.SUCCESS)
                                }
                                if (!execFail) {
                                    aasdk.Log.Info("ePO Agent installed on endpoint at ${it.getIpAddress()}")
                                    agentsInstalled.add(it.getIpAddress())
                                } else {
                                    aasdk.Log.Error("ePO Agent installation failed for endpoint at ${it.getIpAddress}: ${execresult.toString()}")
                                    agentsFailed.add(it.getIpAddress())
                                }
                            }
                        }

                        //FutureBill: Update ePO MA Agent installer to handle foreign agents and then change this code to use it. (like we do with HX)
                        //FutureBill: Use local AASDK DeployPackageToEndpoints (or epoRemoteConnector) to cause new clients to get the epo client products?
                        // Need to query the ePO for current products and install them on endpoints.  That way we can do dynamic ePO after original pod build
                    }
                } else {
                    aasdk.Log.Error("InstallForeignEPOAgents:  Could not locate local controller's FQDN")
                }
            } else {
                aasdk.Log.Error("InstallForeignEPOAgents:  Could not locate local EPO machine's IP address")
            }
        } else {
            aasdk.Log.Warn("InstallForeignEPOAgents:  Pod List not provided or empty")
        }

        Map<String, ArrayList<String>> returnResult = [:]
        returnResult.put("requested", agentsRequested)
        returnResult.put("eligible", agentsEligible)
        returnResult.put("installed", agentsInstalled)
        returnResult.put("failed", agentsFailed)
        return returnResult
    }
}

