package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the environment that the POD was built for
 * @version 1
 */
public class GetEnvironment extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetEnvironment
     *
     * @return String indicating the type of environment for the POD. GENERIC_CLOUD, DYNAMIC_ENDPOINT, NIMBUS_CLOUD, GENERIC_ONPREM, PERDP"
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(AASDKService.getAASDK().Config.podType.toString())
    }
}