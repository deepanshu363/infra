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
 * Get the results URL for posting test results
 * @version 1
 */
public class GetResultsUrl extends AASDKHttpServlet {
    /**
     * GET /Job/GetResultsUrl
     *
     * @return String containing the url to post test results to
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(GetResultsURL(AASDKService.getAASDK()))
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Job.GetResultsURL
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing the url to post test results to
     */
    public static String GetResultsURL(Core aasdk) {
        return aasdk.Config.getResultsURL()
    }
}