package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.remoting.SmbFilesTwo
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Deploys SSMS to the SQL Server machine(s) in the pod
 * @version 1
 */
class DeploySQLServerMgmtStudio extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/DeploySQLServerMgmtStudio
     * @param hostname - Host name for the machine to install SSMS on
     *
     * @return boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String hostname = AASDKService.getStringParam(params, "hostname", "")

        boolean ret = _DeploySQLServerMgmtStudio(AASDKService.getAASDK(), hostname)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(ret)
    }

    static boolean _DeploySQLServerMgmtStudio(Core aasdk, String hostname) {
        /**
         * com.mcafee.mis.aasdk.sdk.v1.PodMgmt/_DeploySQLServerMgmtStudio
         *
         * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
         * @param hostname - Host name for the machine to install SSMS on
         *
         * @return boolean
         */
        boolean retVal = true

        String name = "SQLServerManagementStudio"
        String version = ""
        String folder = "\\\\filemaster.${aasdk.Config.getCorpzoneDomain()}\\MIS\\3rdPartyBinsForBls\\SQLServerManagementStudio\\"
        String path = "SSMS-Setup-ENU.exe"
        String fileShare = "\\\\filemaster.${aasdk.Config.getCorpzoneDomain()}\\MIS"

        Machine machine = AASDKService.getOSLayer().getMachine(hostname)

        aasdk.Log.Info("Installing SSMS to ${machine.name}")
        String SSMSConfigDir = "${aasdk.Config.getAutomationDir()}\\SSMS\\"

        String executableName = path.toString()

        aasdk.Log.Info("SSMS location is ${folder}")

        //Connect to the netshare
        if(!machine.connectToShare(fileShare, Constants.CREDENTIAL_TYPE.CDASERVICE)) {
            aasdk.Log.Warn("Connecting to share ${fileShare} failed")
            return false
        }

        String dir = "dir ${folder}"
        AResult res = machine.execute(dir, 60, true)
        def match = res.result.toString() =~ /\d+\.\d+\.\d+\.\d+/
        while(match.find()) version = match.group()
        folder = folder + version

        String pathToSQL = folder + "\\${executableName}"
        aasdk.Log.Info("SSMS file ${pathToSQL}")
        fileShare = folder

        String copyCommand = "echo d | XCOPY /E /I /Y ${pathToSQL} ${SSMSConfigDir}"
        AResult result = machine.execute(copyCommand, 600, true)
        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            aasdk.Log.Info("Copying from  ${fileShare}  to ${SSMSConfigDir} succeeded: ${result} and ${result.exitCode}")
        } else {
            aasdk.Log.Error("Copying from  ${fileShare}  to ${SSMSConfigDir} failed: Result: ${result} and ${result.exitCode}")
            return false
        }


        if(!machine.disconnectShare(fileShare)) {
            aasdk.Log.Warn("Deleting the connection to ${fileShare} failed")
        }

        String installCommand = "${SSMSConfigDir}\\${executableName} /install /quiet /passive /norestart"

        //run SQL installer
        aasdk.Log.Debug("SQLConfigDir is ${SSMSConfigDir} and filename is ${executableName}")
        aasdk.Log.Info("Running Installer: ${installCommand}")
        result = machine.execute(installCommand, 3600, true)
        if(result.exitCode == 3010 || result.exitCode == 0) {
            aasdk.Log.Info("SSMS installation Succeeded: ${result} and ${result.exitCode}")
        } else {
            aasdk.Log.Error("Result: ${result} and ${result.exitCode}")
            return false
        }

        return true
    }
}
