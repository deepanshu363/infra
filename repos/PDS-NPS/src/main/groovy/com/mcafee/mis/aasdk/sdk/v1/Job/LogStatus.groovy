package com.mcafee.mis.aasdk.sdk.v1.Job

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
class LogStatus extends AASDKHttpServlet {
    /**
     * POST /Job/LogStatus
     *
     * @param percentage - The Percentage to Log for status
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        boolean result
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String percentage = AASDKService.getStringParam(params, "percentage", null)
        if(null != percentage) {
            AASDKService.AASDK.Log.Info(percentage)
            result = true
        } else {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = false
        }

        Map results = [:]
        results['result'] = result
        JsonBuilder json = new JsonBuilder(results)
        resp.getWriter().print(json.toPrettyString())
    }
}