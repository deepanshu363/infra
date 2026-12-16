package com.mcafee.mis.aasdk.sdk.v1.Remoting

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Execute a command on a machine in the POD
 * @version 1
 */
public class Execute extends AASDKHttpServlet {
    /**
     * POST /Remoting/Execute
     *
     * @example http://localhost:7071/v1/Remoting/Execute?hostName=MYHOST&timeout=60&prependCmd=true
     * POST data = { "command": "C:\mydir\myexe.exe" }
     *
     * @param hostName - The host name of the system to execute the command on
     * @param timeout - Number of seconds to wait for the command to complete
     * @param prependCmd - Whether to prepend cmd.exe /c to the front of the command, ignored on *nix
     * @param data { "command": "C:\mydir\myexe.exe" }
     *
     * @return AResult Object as json {'outputFile': '', 'stdErr': '', '' '', 'PID': 1, 'resultType': 'SUCCESS', 'finished': False, 'result': '', 'startTime': 1, 'message': '', 'httpStatusCode': 200, 'exitCode': 0}
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        AResult result

        Map params = AASDKService.getParamsAndRequestBody(req)
        String hostName = AASDKService.getStringParam(params, "hostName", null)
        if (null != hostName) {
            int timeout = AASDKService.getIntegerParam(params, "timeout", 60)
            boolean prependCmd = AASDKService.getBooleanParam(params, "prependCmd", false)
            String command = AASDKService.getStringParam(params, "command", null)
            if (null == command || "" == command) {
                resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
                result = new AResult(Constants.RESULT_TYPE.ERROR, "Missing json data: command", null)
            } else {
                result = ExecuteCommand(AASDKService.AASDK, hostName.toUpperCase(), command, timeout, prependCmd)
            }
        } else {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = new AResult(Constants.RESULT_TYPE.ERROR, "Missing Parameter: hostName", null)
        }

        // TODO: If the hostName is *not* running, this somehow still returns HTTP 200.  Find out why.
        JsonBuilder json = new JsonBuilder(result)

        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Remoting.ExecuteCommand
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param hostName - The host name of the system to download the file from
     * @param command - The command to run, use prependCmd if you need a shell on windows
     * @param timeout - The number of seconds to wait until timing out
     * @param prependCmd - Whether to prepend cmd.exe /c to the front of the command, ignored on *nix
     *
     * @return AResult - com.mcafee.mis.aasdk.common.AResult
     */
    public static AResult ExecuteCommand(Core aasdk, String hostName, String command, int timeout, boolean prependCmd = false) {
        OSLayer osLayer = AASDKService.getOSLayer()

        Machine targetMachine = osLayer.getMachine(hostName)

        if (null == targetMachine) {
            return new AResult(Constants.RESULT_TYPE.ERROR, "Unable to find target machine: ${hostName}", null)
        }

        // TODO: If the hostName is *not* running, this somehow still returns HTTP 200.  Find out why.
        return targetMachine.execute(command, timeout, prependCmd)
    }
}