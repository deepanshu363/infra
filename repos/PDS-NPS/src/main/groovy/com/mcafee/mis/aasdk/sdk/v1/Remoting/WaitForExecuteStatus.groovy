package com.mcafee.mis.aasdk.sdk.v1.Remoting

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
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Wait for the status of a command that was run via ExecuteAsync
 * @version 1
 */
class WaitForExecuteStatus  extends AASDKHttpServlet {
    /**
     * GET /Remoting/WaitForExecuteStatus
     *
     * @example http://localhost:7071/v1/Remoting/WaitForExecuteStatus?hostName=MYHOST&PID=11408&startTime=1487268008&timeout=60
     *
     * @param hostName - The host name of the system to execute the command on
     * @param PID - The PID returned by the execute async call
     * @param startTime - The startTime for the execute async call
     *
     * @return AResult Object as json {'outputFile': '', 'stdErr': '', '' '', 'PID': 1, 'resultType': 'SUCCESS', 'finished': False, 'result': '', 'startTime': 1, 'message': '', 'httpStatusCode': 200, 'exitCode': 0}
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        AResult result

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String hostName = AASDKService.getStringParam(params, "hostName", null)
        int pid = AASDKService.getIntegerParam(params, "PID", -1)
        int startTime = AASDKService.getIntegerParam(params, "startTime", -1)
        int timeout = AASDKService.getIntegerParam(params, "timeout", -1)

        if (null != hostName) {
            if (-1 == pid) {
                resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
                result = new AResult(Constants.RESULT_TYPE.ERROR, "Missing Parameter: PID", null)
            } else if (-1 == startTime) {
                resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
                result = new AResult(Constants.RESULT_TYPE.ERROR, "Missing Parameter: startTime", null)
            } else if (-1 == timeout) {
                resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
                result = new AResult(Constants.RESULT_TYPE.ERROR, "Missing Parameter: timeout", null)
            } else {
                result = WaitForExecuteAsyncStatus(AASDKService.AASDK, hostName.toString(), pid, startTime, timeout)
            }
        } else {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = new AResult(Constants.RESULT_TYPE.ERROR, "Missing Parameter: hostName", null)
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Remoting.WaitForExecuteAsyncStatus
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param hostName - The host name of the system to get the status on
     * @param PID - The PID returned by the execute async call
     * @param startTime - The startTime for the execute async call
     * @param timeout - The number of seconds to wait for the Async call to finish
     *
     * @return AResult - com.mcafee.mis.aasdk.common.AResult containing the status of the command
     */
    public static AResult WaitForExecuteAsyncStatus(Core aasdk, String hostName, int pid, int startTime, int timeout) {
        OSLayer osLayer = AASDKService.getOSLayer()

        Machine targetMachine = osLayer.getMachine(hostName)

        if (null == targetMachine) {
            return new AResult(Constants.RESULT_TYPE.ERROR, "Unable to find target machine: ${hostName}", null)
        }

        return targetMachine.waitForExecuteAsync(pid, startTime, timeout, true)
    }
}