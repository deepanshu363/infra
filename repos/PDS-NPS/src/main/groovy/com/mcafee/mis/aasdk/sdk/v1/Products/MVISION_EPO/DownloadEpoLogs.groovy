package com.mcafee.mis.aasdk.sdk.v1.Products.MVISION_EPO

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonOutput
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Download ePO logs from "the" aws s3 bucket to a local path on the pod controller
 * Notes: Calls C:\Automation\AWS\GetPartitionLogs-<parition_name>.ps1 with pod specific aws data
 * @version 1
 */
class DownloadEpoLogs extends AASDKHttpServlet {
    /**
     * GET /Products/MVISION_EPO/DownloadEpoLogs
     * param 1: downloadPath - full path to the directory where you want the ePO logs to be downloaded. Defaults to C:\Automation\logs
     *
     *
     * @responseContent AResult json data as returned by invocation of cmd.exe
     *                  The keys "stdOut" or "stdErr" should have more details on the outcome
     * @responseStatus number. Value depends on powershell invocation - 200 (succees), 500 (failure)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Core aasdk = AASDKService.getAASDK()
        Map params = AASDKService.getParamsAndRequestBody(req)
        // TODO: Do we need to change default path here???
        String downloadPath = AASDKService.getStringParam(params, "downloadPath", aasdk.Config.joinPaths(aasdk.Config.getAutomationDir(), "logs"))

        AResult returnStatus = InvokePSCommand(aasdk, downloadPath)

        resp.setContentType("application/json")
        if(returnStatus.ResultType == Constants.RESULT_TYPE.SUCCESS && returnStatus.getExitCode() == 0) {
            resp.setStatus(HttpStatus.ORDINAL_200_OK)
        } else {
            resp.setStatus(HttpStatus.ORDINAL_500_Internal_Server_Error)
        }
        def parsedJson = JsonOutput.toJson(returnStatus)
        resp.getWriter().print(JsonOutput.prettyPrint(parsedJson))

    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Products.MVISION_EPO.PodActions
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return boolean result of the call to C:\Automation\AWS\GetPartitionLogs-<parition_name>.ps1
     */
    public static AResult InvokePSCommand(Core aasdk, String downloadPath = ".") {
        AResult returnStatus
        OSLayer osLayer = AASDKService.getOSLayer()
        ArrayList<Machine> virtualMvisionEpos = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        Machine virtualMvisionePOMachine = null
        if(!virtualMvisionEpos.isEmpty()) {
            virtualMvisionePOMachine = virtualMvisionEpos[0]
            String commandLine = GetPSCommand(aasdk, downloadPath)
            // TODO: Do we need to log the access/secret key? I went with NO, though it can be figured out in successive lines or in NRA logs ;-)
            aasdk.Log.Info("MV_EPO.GetLogs(): Executing powershell script (that calls aws cli to download logs) on ${virtualMvisionePOMachine.name}")
            returnStatus =  virtualMvisionePOMachine.execute(commandLine, Constants.minutesToSeconds(5), true, 0)
        } else {
            returnStatus.message = "Did not find a machine with role=CONTROLLER"
        }
        return returnStatus
    }

    private static String GetPSCommand(Core aasdk, String downloadPath) {
        StringBuilder command = new StringBuilder("powershell -File ")

        command.append(aasdk.Config.joinPaths(aasdk.Config.getAutomationDir(), "AWS", "GetPartitionLogs-${aasdk.Config.getMvisionPodName()}.ps1"))
        // TODO: This code needs updates if partition name changes in future
        command.append(" -PartitionName ${aasdk.Config.getMvisionPodName()}0")
        command.append(" -aws_access_key ${aasdk.Config.getUserParamItem("aws_access_key")}")
        command.append(" -aws_secret_key ${aasdk.Config.getUserParamItem("aws_secret_access_key")}")
        command.append(" -aws_region ${aasdk.Config.getUserParamItem("aws_default_region")}")

        if (null !=downloadPath && !downloadPath.isEmpty()) {
            command.append(" -DownloadPath ${downloadPath}")
        }

        return command.toString()
    }
}
