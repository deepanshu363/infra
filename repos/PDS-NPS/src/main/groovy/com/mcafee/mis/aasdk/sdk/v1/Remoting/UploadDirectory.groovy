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
 * Upload a directory to a machine in the POD from the machine running the AASDK Service
 * @version 1
 */
public class UploadDirectory extends AASDKHttpServlet {
    /**
     * POST /Remoting/UploadDirectory
     *
     * @param hostName - The host name of the system to upload the directory to
     * @param data { "sourceDir": "C:\tmp\mydir", "destinationDir": "C:\mydir\mysubdir" }
     *
     * @return Boolean indicating whether the directory was uploaded successfully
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
                result = UploadDirectoryTree(AASDKService.AASDK, hostName.toUpperCase(), sourceDir, destinationDir)
            }
        } else {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = false
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Remoting.UploadDirectoryTree
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param hostName - The host name of the system to download the file from
     * @param sourceDir - The directory on the local system
     * @param destinationDir - The directory to upload to on the remote system
     *
     * @return Boolean indicating whether the directory was uploaded successfully
     */
    public static boolean UploadDirectoryTree(Core aasdk, String hostName, String sourceDir, String destinationDir) {
        OSLayer osLayer = AASDKService.getOSLayer()

        Machine targetMachine = osLayer.getMachine(hostName)

        if (null == targetMachine) {
            return false
        }

        targetMachine.overwriteExisting = true

        return targetMachine.uploadDirectory(sourceDir, destinationDir)
    }
}
