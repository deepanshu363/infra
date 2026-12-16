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
 * Get the file name of the test wrapper to call for the job
 * @version 1
 */
public class GetTestWrapper extends AASDKHttpServlet {
    /**
     * GET /Job/GetTestWrapper
     *
     * @return String containing the filename of the test wrapper to call
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(GetTestWrapperScript(AASDKService.getAASDK()))
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Job.GetTestWrapperScript
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing file name of the test wrapper script
     */
    public static String GetTestWrapperScript(Core aasdk) {
        ArrayList<String> wrappers = aasdk.Config.getTestWrapper()
        if(wrappers != null && wrappers.size() > 0) {
            return wrappers.get(0)
        }
        return null
    }
}

