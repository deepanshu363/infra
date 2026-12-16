package com.mcafee.mis.aasdk.sdk.v1

import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Return whether the AASDK Service is running
 * @version 1
 */
public class ResetService extends AASDKHttpServlet {
    /**
     * GET /GetStatus
     *
     * @return Boolean indicating that the AASDK Service is running
     * @return 200 404(Service Not Running)
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        boolean wasSuccess = true
        int status = HttpStatus.ORDINAL_200_OK

        try {
            AASDKService.resetService()
        } catch (Exception ex) {
            status = HttpStatus.ORDINAL_500_Internal_Server_Error
            wasSuccess = false
        }
        JsonBuilder json = new JsonBuilder(wasSuccess)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().println(json.toPrettyString())
    }
}
