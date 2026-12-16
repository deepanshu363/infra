package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

class GetKernelDebuggingTargets extends AASDKHttpServlet {

    /**
     * GET /PodInfo/GetKernelDebuggingTargets
     *
    */

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)

        def portNumberMap = getPortInformation(AASDKService.getAASDK())
        JsonBuilder json = new JsonBuilder(portNumberMap)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.getPortInformation
     *
     * @return ArrayList<RadarItem>
     */
    static def getPortInformation(Core aasdk) {

        ArrayList<Machine> machines = new ArrayList<Machine>()
        ArrayList<Machine> failedMachines = new ArrayList<Machine>()
        def portNumberMap = [:]

        machines = AASDKService.getOSLayer().getMachinesByRoleandOSType(Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE.WINDOWS)
        machines.each {
            String command = "bcdedit /dbgsettings"
            AResult result = it.execute(command, 60, true)
            def resultMap = [:]
            if(0 != result.exitCode) {
                aasdk.Log.Warn("Result: ${result}")
            } else {
                if (result.getStdOut().contains("The operation completed successfully")) {
                    String[] restltString = result.getStdOut().replace("The operation completed successfully.","").trim().split("\n")
                    restltString.each {
                        resultMap[it.split("\\s+").first()] = it.split("\\s+",2).last()
                    }
                }
            }
            portNumberMap[it.getName()] = resultMap
        }

        return portNumberMap
    }
}
