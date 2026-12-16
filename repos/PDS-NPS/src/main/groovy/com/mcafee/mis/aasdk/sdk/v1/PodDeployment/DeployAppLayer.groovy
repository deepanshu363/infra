package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.app.AppLayer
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
 * Deploy all of the AppLayerItems for the POD
 * @version 1
 */
public class DeployAppLayer extends AASDKHttpServlet {
    /**
     * GET /PodDeployment/DeployAppLayer
     *
     * @return json { 'result': boolean, 'message': String}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        String deployMessage = DeployAppStack(AASDKService.AASDK)

        Map results = [:]
        results.put("result", null == deployMessage)
        results.put("message", deployMessage.toString())

        JsonBuilder json = new JsonBuilder(results)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodDeployment.DeployAppStack
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String null if success
     */
    public static String DeployAppStack(Core aasdk) {
        AppLayer appLayer = new AppLayer(aasdk)
        String message = null
        try {
            appLayer.deployAppStack()
        } catch(Exception ex) {
            aasdk.Log.Error(ex.message)
            return aasdk.Log.lastFatal
        }
        return message
    }
}