package com.mcafee.mis.aasdk.sdk.v1.Job

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator
import org.eclipse.jgit.util.StringUtils
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse


/**
 * Call to convert the current test run into a lease
 */
class LeasePod extends AASDKHttpServlet {
    /**
     * POST /Job/LeasePod
     *
     * @return {result: true}
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        boolean result = true
        resp.setStatus(convertExecutionToLease())
        result = resp.getStatus() == 200

        Map results = [:]
        results['result'] = result
        JsonBuilder json = new JsonBuilder(results)
        resp.getWriter().print(json.toPrettyString())
    }

    private int convertExecutionToLease() {
        Core aasdk = AASDKService.getAASDK()
        HttpResponseDecorator response = Helper.doEportalCall(aasdk, "/Services/Provisioning/CDA/convertExecutionToLease", ["jobId": aasdk.Config.getJobGuid()], [:])
        if (null != response) {
            aasdk.Log.Trace("convertExecutionToLease(): Success!, got httpStatus=${response.statusLine}, content=${response.getData()}")
            return response.getStatus()
        } else {
            return 404
        }
    }
}