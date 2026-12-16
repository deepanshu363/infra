package com.mcafee.mis.aasdk.sdk.v1.Job

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Get the full path to the AASDK Service Log File
 * @version 1
 */
public class GetLogPath extends AASDKHttpServlet {
    /**
     * GET /Job/GetLogPath
     *
     * @return String containing the full path to the AASDK Service Log File
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(GetLogFile(AASDKService.getAASDK()))
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Job.GetLogFile
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing the full path to the AASDK Service Log File
     */
    public static String GetLogFile(Core aasdk) {
        return aasdk.Log.getLogFileName()
    }
}