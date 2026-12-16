package com.mcafee.mis.aasdk.sdk.v1.PodMgmt.Ede

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletException
import javax.servlet.http.*


/**
 * Add The Ede Deployment Key to the PBJ
 * @version 1
 */
class AddDeploymentKey extends AASDKHttpServlet {

    /**
     * POST /PodMgmt/Ede/AddDeploymentKey
     *
     *
     POST data =
     {
     "deploymentKey": "A1"
     }
     * @return Object {
     * message : "Added successfully"
     * deploymentKey : "A1"
     * }
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

        Core aasdk = AASDKService.getAASDK()
        Config config = aasdk.getConfig()

        resp.setContentType("application/json")
        def response = [:]
        try {
            Map params = AASDKService.getParamsAndRequestBody(req)
            String deploymentKey = params.get('deploymentKey', null)
            response.deploymentKey = deploymentKey
            if (deploymentKey == null || deploymentKey.length() != 2) {
                throw new Exception("Invalid Deployment Key. should only be 2 alphanumeric characters")
            } else {
                if (config.addEdeDeploymentKey(deploymentKey)) {
                    response.message = "Added successfully"
                    aasdk.Log.Info("All POD DeploymentKeys : ${config.jsonProps.deploymentKeys}")
                    resp.setStatus(HttpStatus.ORDINAL_200_OK)
                } else {
                    response.error = "Failed to add Deployment Key and persist it to AASDK"
                    resp.setStatus(HttpStatus.ORDINAL_500_Internal_Server_Error)
                }
            }
        } catch (Exception e) {
            aasdk.Log.Error("Message : ", e)
            // Create and send Response
            response.error = e.toString()
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
        }
        resp.getWriter().print(new JsonBuilder(response).toPrettyString())
    }
}
