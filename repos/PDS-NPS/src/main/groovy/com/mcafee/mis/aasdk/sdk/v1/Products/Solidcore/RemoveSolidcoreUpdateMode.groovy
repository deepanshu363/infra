package com.mcafee.mis.aasdk.sdk.v1.Products.Solidcore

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
 * RemoveSolidcoreUpdateMode
 * @version 1
 */
class RemoveSolidcoreUpdateMode extends AASDKHttpServlet {
    /**
     * GET /Products/Solidcore/RemoveSolidcoreUpdateMode
     *
     * @param machines (optional) - String that contains a comma separated list of machines on which the required task should run
     * @return Task details {"Name":"","Status":boolean,"Details":""}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        ArrayList<String> allMachineList = []
        def result = new JsonBuilder()

        Map<String,Map<String,String>> reportedProducts = GetReportedProducts.GetAllReportedProducts(AASDKService.AASDK)

        for (Map.Entry<String, Map> entry : reportedProducts.entrySet()) {
            String machineName = entry.getKey()
            Map<String,String> value = entry.getValue()
            for (String productName : value.keySet()) {
                if(productName.contains("SOLIDCOR"))
                    allMachineList.add(machineName)
            }
        }

        if(allMachineList.isEmpty()) {
            def root = result Name: "Stop Update Mode", Status: false, Details: "No machines have solidcore installed on them."
        }
        else {
            Map params = AASDKService.getParamsAndRequestBody(req, false)
            ArrayList<String> machinesToOperateOn = AASDKService.getStringListParam(params, "machines", allMachineList, ",")
            machinesToOperateOn.retainAll(allMachineList)
            result = solidcoreUpdateModeRemove(AASDKService.AASDK, machinesToOperateOn.join(","))
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Products.Solidcore.RemoveSolidcoreUpdateMode
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param machines - String that contains a comma separated list of machines on which the required task should run
     *
     * @return JsonBuilder with taskName, Status (true/false), Details (JSON string with task details).
     */
    public static JsonBuilder solidcoreUpdateModeRemove(Core aasdk, String machines) {

        String taskName = "Stop Update Mode"
        ArrayList<MachineData> epoMachines =  AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        aasdk.Log.Info(epoMachines.toString())
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk, epoMachines[0].hostName)

        //boolean result = remoteCommands.removeSolidcoreUpdateMode(machines)
        boolean result = remoteCommands.runSolidcoreClientTask(taskName, machines)
        String taskDetails = remoteCommands.getServerTaskInfo(remoteCommands.getServerTaskUIDFromTaskLog(taskName))

        def resultJson = new JsonBuilder()
        def root = resultJson Name: taskName, Status: result, Details: taskDetails

        return resultJson
    }
}
