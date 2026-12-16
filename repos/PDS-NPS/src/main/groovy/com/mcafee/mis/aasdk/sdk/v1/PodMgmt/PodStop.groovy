package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Shutdown all the machines in the pod by bootOrder
 * @version 1
 */
public class PodStop extends AASDKHttpServlet {
    /**
     * POST /PodMgmt/PodStop
     *
     * @example http://localhost:7071/v1/PodMgmt/PodStop
     *
     * @return boolean
     * @return 200
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        boolean result

        result = _PodStop(AASDKService.AASDK)

        JsonBuilder json = new JsonBuilder(result)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt._PodStop
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return boolean
     */
    public static boolean _PodStop(Core aasdk) {
        try {
            OSLayer osLayer = AASDKService.getOSLayer()
            return osLayer.podStop()
        } catch(Exception ex) {
            aasdk.Log.Error("Unable to create snapshot")
            aasdk.Log.Error(ex.message)
            return false
        }
    }
}