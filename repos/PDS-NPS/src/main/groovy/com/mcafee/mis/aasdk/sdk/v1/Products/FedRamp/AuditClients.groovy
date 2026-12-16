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

class AuditClients extends AASDKHttpServlet {
    /**
     * POST /Products/FedRamp/AuditClients <br />
     * Example data:<br />
     * <pre>
     * {
     *   "machines": "9NXW10RS4X86, 9NXSQL",
     *   "validate": "true",
     *   "includeServers": "false"
     * }
     * </pre>
     * Example response:<br />
     * <pre>
     * {
     *   "success": "false",
     *   "validate": "true",
     *   "details": {
     *     "9NXW10RS4X86": {
     *       "audit": true,
     *       "result": "false"
     *     }
     *   }
     * }
     * </pre>
     * @params data: (optional) json formatted map containing csv formatted string of machines and an audit validation boolean. Defaults to all client AD machines. Use includeServers to allow non-client targeting. Use allowUnsupported to allow for unsupported machine targeting.
     * @return JSON formatted map of results detailing success overall, per audit, per machine.
     * @return 200 (OK) or 404 (Machine not found)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        Map params = AASDKService.getParamsAndRequestBody(req)
        ArrayList<String> targetHostnames = AASDKService.getStringListParam(params, "machines", new ArrayList<String>(), ",")
        targetHostnames = targetHostnames.collect{it.trim()}
        boolean validate = AASDKService.getBooleanParam(params, "validate", false)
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
        AASDKService.AASDK.Log.Info("Dropping incompatible hosts from audit request: ACTIVEDIRECTORY")
        verifiedMachines -= os.getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)
        if(!shootYourselfInFoot) {
            AASDKService.AASDK.Log.Info("Dropping incompatible hosts from audit request: WINXP, WIN7, WIN8, WIN81, WIN10, WIN2K3, WIN2K8, WIN2K8R2,WIN2K12R2, LINUX, MAC")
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
            AASDKService.AASDK.Log.Info("Including servers in audit as per includeServers value (defaults to false)")
        } else {
            AASDKService.AASDK.Log.Info("Dropping servers from audit as per includeServers value (defaults to false)")
            List verifiedHostNames = verifiedMachines.findAll{it.getName()}
            Boolean reduced = verifiedMachines.retainAll{it.getRole() == Constants.ROLE_TYPE.CLIENT}
            if(reduced) {
                AASDKService.AASDK.Log.Info("Changing targets from '${verifiedHostNames.join(', ')}' to '${verifiedMachines.findAll{it.getName()}.join(', ')}'")
            } else {
                AASDKService.AASDK.Log.Info("No change of targets after server removal: '${verifiedMachines.findAll{it.getName()}.join(', ')}'")
            }
        }

        ConcurrentHashMap response = _AuditClients(AASDKService.AASDK, verifiedMachines, validate)

        JsonBuilder json = new JsonBuilder(response)
        AASDKService.AASDK.Log.Info("Returning AuditClients response ${json.toString()}")
        resp.getWriter().print(json.toPrettyString())
    }

    /*
     * com.mcafee.mis.aasdk.sdk.v1.Products.FedRamp.AuditClients
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param machines - ArrayList of machines on which the required audit should run
     * @param validate - boolean that will set success based on all audits passing (true) rather than running (false)
     * @return ConcurrentHashMap with success, details per machine (audit boolean, result boolean/false), and value of validate
     */
    static ConcurrentHashMap _AuditClients(Core aasdk, ArrayList<Machine> verifiedMachines, Boolean validate = false) {
        ConcurrentHashMap overallResultSet = new ConcurrentHashMap()
        ArrayList<AppLayerItem> matchingAppLayerItems = aasdk.Config.getAppLayerItemsByName("FedRamp")
        overallResultSet.success = false
        overallResultSet.details = new ConcurrentHashMap()
        overallResultSet.validate = validate

        if(matchingAppLayerItems.isEmpty()){
            aasdk.Log.Error("Failed to perform audit")
            overallResultSet.details = "Failure: The FedRamp artifact is missing from the POD configuration"
            return overallResultSet
        }
        String artifactPath = aasdk.Config.getAppLayerItemDownloadDirectory(matchingAppLayerItems.first())

        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        verifiedMachines.each {verifiedMachine ->
            Thread myThing = Thread.start {
                HashMap<String, Boolean> currentResult = [audit: false, result: false]
                try {
                    String command = "powershell.exe -ExecutionPolicy Unrestricted -File \"${artifactPath}\\FedRamp_zip\\FedRamp.ps1\""
                    command += verifiedMachine.getOSVersion().getId().startsWith("WIN10") ? " -W10" : " -Audit"
                    aasdk.Log.Info("Running audit on ${verifiedMachine.getName()}")
                    AResult auditRes = verifiedMachine.execute(command, 300, true)
                    aasdk.Log.Info("${verifiedMachine.getName()} auditRes.exitCode: ${auditRes.exitCode}")
                    currentResult.audit = verifiedMachine.fileExists("${artifactPath}\\FedRamp_zip\\FedRamp.log")
                    currentResult.result = verifiedMachine.fileExists("${artifactPath}\\FedRamp_zip\\DONE.txt")
                    //FIXME: Temporary pending AUTOMATIOO-7184, We can probably use: currentResult.result = auditRes.exitCode == 0
                } catch(Throwable ex) {
                    aasdk.Log.Error("Failed to perform audit")
                    currentResult.audit = false
                    currentResult.result = false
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

        // This will set success true if every audit is true, or every result if validate is true
        overallResultSet.success = overallResultSet.details.collect {
            if(validate) {
                return it.value.result
            } else {
                return it.value.audit
            }
        }.every() ?: false
        return overallResultSet
    }
}
