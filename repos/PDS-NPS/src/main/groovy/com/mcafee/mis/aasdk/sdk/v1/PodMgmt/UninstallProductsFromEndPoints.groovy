package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Uninstall a product from a list of endpoints; will default to all endpoints associated with the given ePO.
 * @version 1
 */
class UninstallProductsFromEndPoints extends AASDKHttpServlet {
    /**
     * POST /PodMgmt/UninstallProductsFromEndPoints
     * Note: Works only with ePO 5.9 and above
     *
     * Data to be sent in the POST body =>  { "packageName": "DXL_____1000", "version": "3.0.0.334", "machines": ["935W7X64", "935W7X32"] }
     *  "machines": is optional DEFAULTS to all clients
     *
     * @param ePOHostName - ePO Host Name, 123EPO
     * @param branch - Branch to check the package into, Current(Optional)
     * @param timeout - Number of seconds to wait for the point product to report its install/upgrade status; defaults to 300 seconds (Optional)
     * @return boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        boolean result = false

        Map params = AASDKService.getParamsAndRequestBody(req)

        String ePOHostName = AASDKService.getStringParam(params, "ePOHostName", null)
        String branch = AASDKService.getStringParam(params, "branch", "Current")
        branch = branch.substring(0, 1).toUpperCase() + branch.substring(1).toLowerCase() //Since this parameter is case sensitive
        int timeout = AASDKService.getIntegerParam(params, "timeout", 300)

        // Will probably remove packageName and packageVersion as parameters
        String packageName = AASDKService.getStringParam(params, "packageName", null)
        String productVersion = AASDKService.getStringParam(params, "version", null)
        ArrayList<Machine> machines = AASDKService.getStringListParam(params, "machines", null)

        // Validate parameters
        if(null == ePOHostName || ePOHostName == "" || null == packageName || null == productVersion) {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            result = uninstallPackageFromClients(AASDKService.AASDK, machines, ePOHostName, branch, packageName, productVersion, timeout)
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.uninstallPackageFromClients
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param machines - ArrayList<String> of host-names
     * @param ePOHostName - The ePO that you want to use
     * @param branch - Current, Eval, Previous
     * @param packageName - Product code of the package to uninstall
     * @param productVersion - Full version of the product to uninstall
     * @param timeout - integer (in seconds)
     * @return boolean
     */
    static boolean uninstallPackageFromClients(Core aasdk, ArrayList<String> machines, String ePOHostName, String branch, String packageName, String productVersion, int timeout) {
        AppLayer appLayer = new AppLayer(aasdk)
        ArrayList<String> machinesToDeploy = []
        EPORemoteCommands remoteCommands
        boolean isEPOVersionBelow53 = false

        // Check if the requested ePO is actually present in the POD
        ArrayList<MachineData> epoMachines =  AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        aasdk.Log.Info(epoMachines.toString())
        boolean isEpoPresent = false
        for(epoMachine in epoMachines) {
            if(epoMachine.hostName == ePOHostName) {
                isEpoPresent = true
                remoteCommands = new EPORemoteCommands(aasdk, ePOHostName)
                break
            }
        }

        // Check ePO version for the requested ePO
        String epoVersion = remoteCommands.GetEpoVersion()
        ArrayList<String> epoVersionSplit = new ArrayList<String>()
        if(null != epoVersion) {
            epoVersionSplit = epoVersion.tokenize(".")
            if((Integer.parseInt(epoVersionSplit[0]) == 5 && Integer.parseInt(epoVersionSplit[1]) <= 3) || (Integer.parseInt(epoVersionSplit[0]) < 5)) {
                isEPOVersionBelow53 = true
            }
        }

        // If machines is null, add all client machines
        if (null == machines) {
            machines = []
            AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT).each { machineObj ->
                machines.add(machineObj.name.toString())
            }
        }

        // Trim down for version check
        String trimmedProductVersion
        ArrayList<String> productVersionTuple = productVersion.tokenize(".")
        if (productVersionTuple.size() > 4) {
            trimmedProductVersion = productVersionTuple.subList(0,4).join(".")
        } else {
            trimmedProductVersion = productVersion
        }
        aasdk.Log.Info("trimmedProductVersion: "+trimmedProductVersion)

        if(isEpoPresent) {
            // Validate if the current version of the product exists in the mentioned machines.
            machines.each { machineName ->
                String obtainedVersion = remoteCommands.GetProductVersionByCode(machineName, packageName)
                if(obtainedVersion && obtainedVersion.startsWith(productVersion.trim())) {
                    machinesToDeploy.add(machineName)
                } else {
                    aasdk.Log.Warn(machineName+" does not have the product: "+packageName+" with version: "+productVersion)
                    aasdk.Log.Warn("Removing this machine from the list.")
                }
            }
            if(machinesToDeploy.size() == 0){
                aasdk.Log.Error("None of the machines contain the specified version of the product. Exiting call.")
                return false
            }

            if(isEPOVersionBelow53 && packageName != "EPOAGENT3000") {
                String now = new Date().format("yyyyMMdd-HHmmss", TimeZone.getTimeZone('UTC'))
                String deploymentName = "Uninstall-" + packageName + "-" + now
                aasdk.Log.Info(machinesToDeploy.join(","))
                return appLayer.productInstallOrUpgrade(packageName, branch, machinesToDeploy.join(","), deploymentName , false)
            }

            return remoteCommands.uninstallProduct(packageName, machinesToDeploy, branch, timeout)
        }
        else {
            return false
        }
    }
}
