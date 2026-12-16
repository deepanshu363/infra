package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletException
import javax.servlet.http.*

/**
 * Provide a clone ticket from vcenter
 * @version 1
 */
public class GetCloneTicket extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetCloneTicket
     *
     * @return A string containing a clone ticket
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        String cloneTicket;
        cloneTicket = GetVsphereCloneTicket(AASDKService.getAASDK())

        JsonBuilder json = new JsonBuilder(cloneTicket)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetCloneTicket
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String cloneTicket containing clone ticket
     */
    public static String GetVsphereCloneTicket(Core aasdk) {
        String cloneticket = AASDKService.getOSLayer().getCloneTicket(Constants.ROLE_TYPE.CONTROLLER)
        return cloneticket
    }
}