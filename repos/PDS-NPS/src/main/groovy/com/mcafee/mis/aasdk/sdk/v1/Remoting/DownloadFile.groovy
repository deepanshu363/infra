package com.mcafee.mis.aasdk.sdk.v1.Remoting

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
 * Download a file from a machine in the POD to the machine running the AASDK Service
 * @version 1
 */
public class DownloadFile  extends AASDKHttpServlet {
    /**
     * POST /Remoting/DownloadFile
     *
     * @param hostName - The host name of the system to download the file from
     * @param data { "sourceFile": "C:\tmp\myfile.txt", "destinationFile": "C:\mydir\myfile.txt" }
     *
     * @return Boolean indicating whether the file was downloaded successully
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        boolean result

        Map params = AASDKService.getParamsAndRequestBody(req)
        String hostName = AASDKService.getStringParam(params, "hostName", null)
        if (null != hostName) {
            String sourceFile = AASDKService.getStringParam(params, "sourceFile", null)
            String destinationFile = AASDKService.getStringParam(params, "destinationFile", null)
            if (null == sourceFile || "" == sourceFile) {
                resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
                result = false
            } else if (null == destinationFile || "" == destinationFile) {
                resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
                result = false
            } else {
                result = DownloadRemoteFile(AASDKService.AASDK, hostName.toUpperCase(), sourceFile, destinationFile)
            }
        } else {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = false
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Remoting.DownloadRemoteFile
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param hostName - The host name of the system to download the file from
     * @param sourceFile - The file on the remote system
     * @param destinationFile - The full path and filename to put the file on the local machine
     *
     * @return Boolean indicating whether the file was downloaded successully
     */
    public static boolean DownloadRemoteFile(Core aasdk, String hostName, String sourceFile, String destinationFile) {
        OSLayer osLayer = AASDKService.getOSLayer()

        Machine targetMachine = osLayer.getMachine(hostName)

        if (null == targetMachine) {
            return false
        }

        targetMachine.overwriteExisting = true

        return targetMachine.downloadFile(sourceFile, destinationFile)
    }
}