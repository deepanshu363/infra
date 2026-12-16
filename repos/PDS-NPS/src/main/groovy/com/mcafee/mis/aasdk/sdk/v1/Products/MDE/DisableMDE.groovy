package com.mcafee.mis.aasdk.sdk.v1.Products.MDE

import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetReportedProducts
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * DisableMDE
 * @version 1
 */
class DisableMDE extends AASDKHttpServlet {
    /**
     * GET /Products/MDE/DisableMDE
     *
     * @param machines (optional) - String that contains a comma separated list of machines on which the required task should run
     * @return Task details {"Name":"","Status":boolean,"Details":""}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        ArrayList<String> allMachineList = []
        def result = new JsonBuilder()
        def retValue = false

        Map<String,Map<String,String>> reportedProducts = GetReportedProducts.GetAllReportedProducts(AASDKService.AASDK)

        for (Map.Entry<String, Map> entry : reportedProducts.entrySet()) {
            String machineName = entry.getKey()
            Map<String,String> value = entry.getValue()
            for (String productName : value.keySet()) {
                if(productName.contains("EEPC") || productName.contains("DE______8000"))
                    allMachineList.add(machineName)
            }
        }

        def root
        if(allMachineList.isEmpty()) {
            root = result Name: "Disable MDE", Status: false, Details: "No machines have MDE installed on them."
        }
        else {
            Map params = AASDKService.getParamsAndRequestBody(req, false)
            ArrayList<String> machinesToOperateOn = AASDKService.getStringListParam(params, "machines", allMachineList, ",")
            machinesToOperateOn.retainAll(allMachineList)
            retValue = disableMDEOnSelectedMachines(AASDKService.AASDK, machinesToOperateOn.join(","))

            if(retValue) {
                root = result Name: "Disable MDE", Status: true, Details: "Policy to disable MDE has been pushed."
            }
            else {
                root = result Name: "Disable MDE", Status: false, Details: "Failed to disable MDE. Unable to create policy or push it."
            }

        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Products.MDE.disableMDEOnSelectedMachines
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param machines - String that contains a comma separated list of machines on which the required task should run
     *
     * @return Booleam true/false
     */
    public static boolean disableMDEOnSelectedMachines(Core aasdk, String machines) {

        ArrayList<MachineData> epoMachines =  AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        aasdk.Log.Info(epoMachines.toString())

        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk, epoMachines[0].hostName)

        // Check for "Disable_MDE" policy
        ArrayList<Map> policies = remoteCommands.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: "Disable_MDE", "EEADMIN_1000")
        aasdk.Log.Info("Disable_MDE: Found policies")
        aasdk.Log.Info(policies.toString())
        if(policies.isEmpty()) {
            aasdk.Log.Info("Disable_MDE policy does not exist. Creating this policy.")

            // Duplicate the "My Default" policy to "Disable_MDE"
            policies = remoteCommands.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: "My Default", "EEADMIN_1000")
            aasdk.Log.Info("My Default: Found policies")
            aasdk.Log.Info(policies.toString())
            policies.each {onePolicy ->
                if(!remoteCommands.duplicatePolicy(onePolicy, "Disable_MDE")) {
                    aasdk.Log.Error("Unable to duplicate MDE Policy.")
                    return false
                }
            }

            // Change the policy to disable MDE
            if(!remoteCommands.disableMDEViaPolicy("Disable_MDE")) {
                aasdk.Log.Error("Could not modify policy to disable MDE.")
                return false
            } else {
                aasdk.Log.Info("MDEConfig: disableMDEViaPolicy() true")
            }
        }
        else {
            aasdk.Log.Info("Disable_MDE policy is already present. Assigning it to selected machines.")
        }

        //  Assign this policy to selected machines.
        policies.clear()
        policies = remoteCommands.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: "Disable_MDE", "EEADMIN_1000")
        def failedMachines = []
        policies.each {onePolicy ->
            machines.split(',').each {
                if(!remoteCommands.assignPolicyToMachine(onePolicy,it.toString())) {
                    failedMachines.push(it.toString())
                    aasdk.Log.Error("Unable to assign encryption policy to machine: "+it.toString())
                }
                else {
                    // Doing a wake-up agent to enforce policy
                    remoteCommands.WakeUpAgent(it.toString())
                }
            }
        }

        if(failedMachines.isEmpty()) {
            return true
        }
        else {
            return false
        }

    }
}
