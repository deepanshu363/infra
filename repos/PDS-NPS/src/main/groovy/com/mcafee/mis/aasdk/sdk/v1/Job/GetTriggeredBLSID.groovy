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
 * Get the BLS ID of the product that triggered the Job or null if the job was not triggered
 * @version 1
 */
public class GetTriggeredBLSID extends AASDKHttpServlet {
    /**
     * GET /Job/GetTriggeredBLSID
     *
     * @return String containing BLS ID of the product that triggered the Job or null
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(_GetTriggeredBLSID(AASDKService.getAASDK()))
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Job._GetTriggeredBLSID
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing BLS ID of the product that triggered the Job or null
     */
    public static String _GetTriggeredBLSID(Core aasdk) {
        String blsid = aasdk.Config.getTriggeredBLSIDs()
        if( blsid != null && blsid.isNumber() )
            return blsid
        else
            return null
    }
}

