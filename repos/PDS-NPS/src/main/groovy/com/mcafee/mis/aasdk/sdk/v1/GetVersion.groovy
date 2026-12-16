package com.mcafee.mis.aasdk.sdk.v1

import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Return version of the AASDK Service that is running
 * @version 1
 */
public class GetVersion extends AASDKHttpServlet {
    /**
     * GET /GetVersion
     *
     * @return String indicating the version of the AASDK Service that is running
     * @return 200 404(Service Not Running)
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        Package objPackage = this.getClass().getPackage()

        String fullVersion = objPackage.getSpecificationVersion() + "." + objPackage.getImplementationVersion()
        JsonBuilder json = new JsonBuilder(fullVersion)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().println(json.toPrettyString())
    }
}

