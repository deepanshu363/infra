package com.mcafee.mis.aasdk.sdk.v1.Products.MDE

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

import com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetReportedProducts
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands

/**
 * DecryptClient
 * @version 1
 */
class DecryptClient extends AASDKHttpServlet {
    /**
     * GET /Products/MDE/DecryptClient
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
            root = result Name: "Decrypt client", Status: false, Details: "No machines have MDE installed on them."
        }
        else {
            Map params = AASDKService.getParamsAndRequestBody(req, false)
            ArrayList<String> machinesToOperateOn = AASDKService.getStringListParam(params, "machines", allMachineList, ",")
            machinesToOperateOn.retainAll(allMachineList)
            retValue = decryptClientMachines(AASDKService.AASDK, machinesToOperateOn.join(","))

            if(retValue) {
                root = result Name: "Decrypt client", Status: true, Details: "Decryption of machines started. Please wait a while for completion."
            }
            else {
                root = result Name: "Decrypt client", Status: false, Details: "Decryption of machines failed."
            }

        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Products.MDE.decryptClientMachines
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param machines - String that contains a comma separated list of machines on which the required task should run
     *
     * @return Booleam true/false
     */
    public static boolean decryptClientMachines(Core aasdk, String machines) {

        ArrayList<MachineData> epoMachines =  AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        aasdk.Log.Info(epoMachines.toString())
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk, epoMachines[0].hostName)

        // Assign "My Default" back to the selected machines.
        ArrayList<Map> policies = remoteCommands.policyFind(featureName: "Drive Encryption", typeName: "Product Settings", objectName: "My Default", "EEADMIN_1000")
        def failedMachines = []
        policies.each {onePolicy ->
            machines.split(',').each {
                if(!remoteCommands.assignPolicyToMachine(onePolicy,it.toString())) {
                    failedMachines.push(it.toString())
                    aasdk.Log.Error("Unable to revert MDE policy to 'My Default' on: "+it.toString())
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

        //TODO: Wait for decryption to finish?

    }
}
