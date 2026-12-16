package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Get the DXL Broker Port for the CDA pod
 * @version 1
 */
public class GetDxlBrokerPort extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetDxlBrokerPort
     *
     * @return String containing the DXL Broker Port for the CDA pod
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(GetBrokerPort(AASDKService.getAASDK()))

    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetBrokerPort
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing the port for the DXL Brokers
     */
    public static String GetBrokerPort(Core aasdk) {
        return aasdk.Config.getDxlBrokerPort()
    }
}
