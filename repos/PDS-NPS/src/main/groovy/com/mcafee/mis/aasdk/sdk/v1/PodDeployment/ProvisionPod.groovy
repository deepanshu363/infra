package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.ProvJob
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
 * Deploy all of the machines except the controller in the POD
 * @version 1
 */
class ProvisionPod extends AASDKHttpServlet {
    /**
     * GET /PodDeployment/ProvisionPod
     *
     * @return json { 'result': boolean, 'message': String}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        boolean postResults = AASDKService.getBooleanParam(params, "postResults", false)

        String provisionMessage = Provision(AASDKService.AASDK, postResults)

        Map results = [:]
        results.put("result", null == provisionMessage)
        results.put("message", provisionMessage.toString())
        results.put("FailureCategory", AASDKService.AASDK.Log.lastFatalInfo.fatalCategory.id)
        results.put("subcategory", AASDKService.AASDK.Log.lastFatalInfo.id)

        JsonBuilder json = new JsonBuilder(results)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodDeployment.Provision
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String null if success
     */
    static String Provision(Core aasdk, boolean postResults) {
        String message = null
        try {
            ProvJob.NPS_PROV()
        } catch(Exception ex) {
            aasdk.Log.Error(ex.message)
            return aasdk.Log.lastFatal
        }
        return message
    }
}
