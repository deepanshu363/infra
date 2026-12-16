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
 * Download a directory from a machine in the POD to the machine running the AASDK Service
 * @version 1
 */
class DownloadDirectory extends AASDKHttpServlet {
    /**
     * POST /Remoting/DownloadDirectory
     *
     * @param hostName - The host name of the system to upload the directory to
     * @param data { "sourceDir": "C:\tmp\mydir", "destinationDir":  "C:\mydir\mysubdir" }
     *
     * @return Boolean indicating whether the directory was downloaded successfully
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
            String sourceDir = AASDKService.getStringParam(params, "sourceDir", null)
            String destinationDir = AASDKService.getStringParam(params, "destinationDir", null)
            if (null == sourceDir || "" == sourceDir) {
                resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
                result = false
            } else if (null == destinationDir || "" == destinationDir) {
                resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
                result = false
            } else {
                result = DownloadDirectoryTree(AASDKService.AASDK, hostName.toUpperCase(), sourceDir, destinationDir)
            }
        } else {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = false
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Remoting.DownloadDirectoryTree
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param hostName - The host name of the system to download the file from
     * @param sourceDir - The directory on the local system
     * @param destinationDir - The directory to upload to on the remote system
     *
     * @return Boolean indicating whether the directory was uploaded successfully
     */
    public static boolean DownloadDirectoryTree(Core aasdk, String hostName, String sourceDir, String destinationDir) {
        OSLayer osLayer = AASDKService.getOSLayer()

        Machine targetMachine = osLayer.getMachine(hostName)

        if (null == targetMachine) {
            return false
        }

        targetMachine.overwriteExisting = true

        if(targetMachine.downloadDirectory(sourceDir, destinationDir)) {
            aasdk.Log.Info("Cheking if file counts match.")
            if(targetMachine.checkFileCountInDirectories(sourceDir, destinationDir)){
                aasdk.Log.Info("The downloaded directory matches the original.")
            } else {
                aasdk.Log.Warn("The downloaded directory DOES NOT MATCH with scource directory. Please verify if Windows case sensitivity is enabled on the source directory.")
            }
            return true
        } else {
            return false
        }
    }
}