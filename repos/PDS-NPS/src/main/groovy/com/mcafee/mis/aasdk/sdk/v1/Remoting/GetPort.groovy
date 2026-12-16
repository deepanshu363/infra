package com.mcafee.mis.aasdk.sdk.v1.Remoting

import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the operating Port for the Native Rest Agent
 * @version 1
 */
public class GetPort extends AASDKHttpServlet {
    /**
     * GET /Remoting/GetPort
     *
     * @return String indicating the Port that Native Rest Agents are listening on in the POD
     * @return 200
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // hard coded for now until we allow configuring the NRA port from the json
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        resp.getWriter().print(AASDKService.getAASDK().Config.getNRAPort())
    }
}
