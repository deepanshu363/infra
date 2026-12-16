package com.mcafee.mis.aasdk.sdk.v1.Products.FedRamp

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse
import java.util.concurrent.ConcurrentHashMap

class HardenClients extends AASDKHttpServlet {
    /**
     * POST /Products/FedRamp/HardenClients <br />
     * Example data:<br />
     * <pre>
     * {
     *   "machines": "9NXW10RS4X86, 9NXSQL",
     *   "includeServers": "false"
     * }
     * </pre>
     * Example response:<br />
     * <pre>
     * {
     *   "success": "true",
     *   "details": {
     *     "9NXW10RS4X86": "true"
     *   },
     *   "machines": "9NXW10RS4X86"
     * }
     * </pre>
     * @params data: (optional) json formatted map containing csv formatted string of machines. Defaults to all client AD machines. Use includeServers to allow non-client targeting. Use allowUnsupported to allow for unsupported machine targeting.
     * @return JSON formatted map of results detailing overall success, details per machine, and csv of hostnames just moved
     * @return 200 (OK) or 404 (Machine not found)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        Map params = AASDKService.getParamsAndRequestBody(req)
        ArrayList<String> targetHostnames = AASDKService.getStringListParam(params, "machines", new ArrayList<String>(), ",")
        targetHostnames = targetHostnames.collect{it.trim()}
        boolean shootYourselfInFoot = AASDKService.getBooleanParam(params, "allowUnsupported", false)
        boolean includeServers = AASDKService.getBooleanParam(params, "includeServers", false)
        OSLayer os = AASDKService.getOSLayer()
        Machine dc = os.getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY).first()
        ArrayList<Machine> verifiedMachines = os.getMachinesJoinedToDC(dc)

        //FIXME: Refactor later... this block is WET between AuditClients and HardenClients
        if(!targetHostnames.isEmpty()) {
            verifiedMachines.retainAll{targetHostnames.contains(it.getName())}
            ArrayList<String> remaining = targetHostnames - verifiedMachines.collect{it.getName()}
            //Hostnames exist, try to add them all
            if(remaining){
                AASDKService.AASDK.Log.Error("The requested machines: '${remaining.join(' ')}' are not joined to the DC")
                resp.setStatus(HttpStatus.ORDINAL_404_Not_Found)
            }
        }

        //Remove incompatible or unintended targets
        AASDKService.AASDK.Log.Info("Dropping incompatible hosts from hardening request: ACTIVEDIRECTORY")
        verifiedMachines -= os.getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)
        if(!shootYourselfInFoot) {
            AASDKService.AASDK.Log.Info("Dropping incompatible hosts from hardening request: WINXP, WIN7, WIN8, WIN81, WIN10, WIN2K3, WIN2K8, WIN2K8R2, WIN2K12R2, LINUX, MAC")
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN10) //AUTOMATIOO-7379
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN81)
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN8)
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN7)
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WINXP)
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN2K12R2)
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN2K12)
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN2K8R2)
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN2K8)
            verifiedMachines -= os.getMachinesByOSVersion(Constants.OSVERSION.WIN2K3)
            verifiedMachines -= os.getMachinesByOSType(Constants.OSTYPE.LINUX)
            verifiedMachines -= os.getMachinesByOSType(Constants.OSTYPE.MAC)
        }

        if(includeServers) {
            AASDKService.AASDK.Log.Info("Including servers in hardening as per includeServers value (defaults to false)")
        } else {
            AASDKService.AASDK.Log.Info("Dropping servers from hardening as per includeServers value (defaults to false)")
            List verifiedHostNames = verifiedMachines.findAll{it.getName()}
            Boolean reduced = verifiedMachines.retainAll{it.getRole() == Constants.ROLE_TYPE.CLIENT}
            if(reduced) {
                AASDKService.AASDK.Log.Info("Changing targets from '${verifiedHostNames.join(', ')}' to '${verifiedMachines.findAll{it.getName()}.join(', ')}'")
            } else {
                AASDKService.AASDK.Log.Info("No change of targets after server removal: '${verifiedMachines.findAll{it.getName()}.join(', ')}'")
            }
        }
        ConcurrentHashMap result = _HardenClients(AASDKService.AASDK, verifiedMachines, dc)
        HashMap resultSet = [
                'success': result?.values()?.every() ?: false, //True if all machines moved
                'details': result?.details ?: [:],
                'machines': result?.details instanceof String ? "" : result?.details?.keySet()?.join(', ') ?: "" //CSV of machines just moved, ready for audit
        ]
        JsonBuilder json = new JsonBuilder(resultSet)
        resp.getWriter().print(json.toPrettyString())
    }

    /*
     * com.mcafee.mis.aasdk.sdk.v1.Products.FedRamp.HardenClients
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param machines - ArrayList of machines that should be moved into the Clones OU, have GPO applied, and rebooted
     * @return ConcurrentHashMap hostname keys and success boolean values
     */
    ConcurrentHashMap _HardenClients(Core aasdk, ArrayList<Machine> verifiedMachines, Machine dc) {
        ConcurrentHashMap overallResultSet = new ConcurrentHashMap()
        String ouPath = 'OU=Clones,DC=' + aasdk.Config.getCredentialsForActiveDirectory().getDomain().tokenize('.').join(',DC=')
        ArrayList<AppLayerItem> matchingAppLayerItems = aasdk.Config.getAppLayerItemsByName("FedRamp")
        overallResultSet.success = false
        overallResultSet.details = new ConcurrentHashMap()

        if(matchingAppLayerItems.isEmpty()){
            aasdk.Log.Error("Failed to perform hardening")
            overallResultSet.details = "Failure: The FedRamp artifact is missing from the POD configuration"
            return overallResultSet
        }

        //Move targets to Clones OU, one at a time
        verifiedMachines.each{ verifiedMachine ->
            String moveToOu = "Get-ADComputer ${verifiedMachine.getName()} | Move-ADObject -TargetPath '${ouPath}'"
            aasdk.Log.Info("Moving ${verifiedMachine.getName()} to the Clones OU")
            boolean currentResult = false
            try {
                AResult moveRes = dc.execute("powershell.exe -ExecutionPolicy Unrestricted -Command \"${moveToOu}\"", 300, true)
                if(moveRes.ResultType != Constants.RESULT_TYPE.SUCCESS || moveRes.exitCode != 0) {
                    aasdk.Log.Warn("Unable to move VM ${verifiedMachine.getName()} to the Clones OU.")
                    aasdk.Log.Trace("moveRes.result = ${moveRes.result}")
                } else {
                    aasdk.Log.Info("Successfully moved ${verifiedMachine.getName()} to the Clones OU")
                    currentResult = true
                }
            } catch(Throwable ex) {
                aasdk.Log.Error("Failed with: ${ex.message}")
            } finally {
                overallResultSet.details.put(verifiedMachine.name.toString(), currentResult)
            }
        }
        overallResultSet.success = overallResultSet?.details?.values()?.every() ?: false

        //If all succeeded, go ahead and apply GPO and reboot in parallel
        if(overallResultSet.success){
            ArrayList<Thread> myThreads = new ArrayList<Thread>()
            verifiedMachines.each {verifiedMachine ->
                Thread myThing = Thread.start {
                    boolean currentResult = false
                    try {
                        if(verifiedMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
                            aasdk.Log.Info("Attempting to perform GPO update and reboot on ${verifiedMachine.getName()}")
                            if(verifiedMachine.updateGPOandReboot()) {
                                aasdk.Log.Info("Successfully performed updateGPOandReboot on ${verifiedMachine.getName()}")
                                currentResult = true
                            } else {
                                aasdk.Log.Error("Failed performing updateGPOandReboot on ${verifiedMachine.getName()}")
                            }
                        } else {
                            aasdk.Log.Info("Attempting to perform reboot on ${verifiedMachine.getName()}")
                            if(verifiedMachine.rebootAndWaitForNra()) {
                                aasdk.Log.Info("Successfully performed reboot on ${verifiedMachine.getName()}")
                                currentResult = true
                            } else {
                                aasdk.Log.Error("Failed to perform reboot on ${verifiedMachine.getName()}")
                            }
                        }
                    } catch(Throwable ex) {
                        aasdk.Log.Error("_HardenClients Failed with: ${ex.message}")
                        currentResult = false
                    } finally {
                        overallResultSet.details.put(verifiedMachine.name.toString(), currentResult)
                        aasdk.Log.syncLog()
                    }
                }
                myThreads.add(myThing)
            }
            myThreads.each {
                it.join()
            }
        }
        //Recheck per machine success to inform overall success
        overallResultSet.success = overallResultSet?.details?.values()?.every() ?: false
        return overallResultSet
    }
}
