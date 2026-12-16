package com.mcafee.mis.aasdk.sdk.v1

import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Return whether the AASDK Service is running
 * @version 1
 */
public class GetStatus extends AASDKHttpServlet {
    /**
     * GET /GetStatus
     *
     * @return Boolean indicating that the AASDK Service is running
     * @return 200 404(Service Not Running)
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        JsonBuilder json = new JsonBuilder(true)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().println(json.toPrettyString())
    }
}
