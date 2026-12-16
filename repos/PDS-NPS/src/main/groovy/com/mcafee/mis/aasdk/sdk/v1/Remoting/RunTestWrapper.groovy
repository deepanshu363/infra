package com.mcafee.mis.aasdk.sdk.v1.Remoting

import com.mcafee.mis.aasdk.common.AResult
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
import java.text.SimpleDateFormat

/**
 * Execute a wrapper based on parameter passed in
 * @version 1
 */
public class RunTestWrapper extends AASDKHttpServlet {
    /**
     * GET /Remoting/RunTestWrapper
     *
     * @example http://localhost:7071/v1/Remoting/RunTestWrapper?wrapperName=DE_SVT&timeout=3600
     *
     * @param wrapperName - The name of the wrapper to be executed without the .py
     * @param timeout - Number of seconds to wait for the command to complete
     *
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
        String wrapperName = AASDKService.getStringParam(params, "wrapperName", null)

        // This allows for this API to be called without parameters
        // on pods that have a wrapper in the JSON, rerun scenario
        if(wrapperName == null) {
            //v2 RunTestWrapper API supports running multiple test wrappers, this doesn't.
            List<String> testWrappers = AASDKService.getAASDK().Config.getTestWrapper()
            if(testWrappers.size() > 0) {
                wrapperName = testWrappers.get(0)
            }
        } else {
            wrapperName = wrapperName.toUpperCase() + ".py"
        }

        if(null != wrapperName) {
            int timeout = AASDKService.getIntegerParam(params, "timeout", 172800)
            result = RunAutomation(AASDKService.getAASDK(), timeout, wrapperName)
        } else {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = new AResult(Constants.RESULT_TYPE.ERROR, "No wrapper defined in JSON or in parameter wrapperName", null)
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Remoting.RunAutomation
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param timeout - The number of seconds to wait until timing out
     * @param wrapper - The filename of the wrapper to run
     *
     * @return AResult - com.mcafee.mis.aasdk.common.AResult
     */
    public static AResult RunAutomation(Core aasdk, int timeout=172800, String wrapper=null) {
        // This case is for when the pod build calls this function directly
        if( wrapper == null ){
            List<String> testWrappers = AASDKService.getAASDK().Config.getTestWrapper()
            if(testWrappers.size() > 0) {
                wrapper = testWrappers.get(0)
            }
        }

        String wrapperPath = "${aasdk.Config.getAutomationDir()}\\Automation\\wrappers\\automation\\${wrapper}"

        // Increasing timeout for PPC run refer issue https://jira-lvs.prod.mcafee.com/browse/AUTOMATIOO-2839
        if( wrapper == "SPC.py" )
        {
            timeout=432000
        }

        aasdk.Log.Info("Executing test wrapper ${wrapperPath} with a timeout of ${timeout.toString()}")
        SimpleDateFormat fileDateFormatter = new SimpleDateFormat(Constants.LogFileNameDateFormat)
        String wrapperLogLocation = "${aasdk.Config.getWrapperLogDirectory()}/${wrapper[0..-4]}-${fileDateFormatter.format(new Date())}.log"
        String wrapperErrorLogLocation = "${aasdk.Config.getWrapperLogDirectory()}/${wrapper[0..-4]}-STDERR-${fileDateFormatter.format(new Date())}.log"
        try {
            new File(aasdk.Config.getWrapperLogDirectory()).mkdirs()

            File wrapperLog = new File(wrapperLogLocation)
            File wrapperErrorLog = new File(wrapperErrorLogLocation)

            if(!wrapperLog.exists()){
                wrapperLog.createNewFile()
            }
            if(!wrapperErrorLog.exists()){
                wrapperErrorLog.createNewFile()
            }

            def p = new ProcessBuilder('python.exe', wrapperPath)
                .redirectOutput(wrapperLog)
                .redirectError(wrapperErrorLog)
                .start()
            p.waitForOrKill(timeout * 1000)

            AResult result = new AResult()
            result.OutputFile = wrapperLogLocation
            result.Finished = !p.isAlive()
            if(p.exitValue() != 0) {
                result.success = false
                result.message = "Failed to run: ${wrapper}"
                result.exitCode = p.exitValue()
            } else {
                result.success = true
                result.message = "Ran: ${wrapperPath}"
                result.exitCode = 0
                result.ResultType = Constants.RESULT_TYPE.SUCCESS
            }

            aasdk.Log.Info("Completed execution of test wrapper; the result message is ${result.message}")
            aasdk.Log.Info("Test wrapper log located at ${result.OutputFile}")

            return result
        } catch (Exception ex) {
            aasdk.Log.Error(ex.message)
            return new AResult(Constants.RESULT_TYPE.ERROR, "Unable to execute test wrapper. Test wrapper log located at ${wrapperLogLocation}", null)
        }
    }
}