package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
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
 * Deploy the requested AppLayerItem to the machines that are configured for it in the POD
 * @version 1
 */
class DeployAppLayerItem extends AASDKHttpServlet {
    /**
     * GET /PodDeployment/DeployAppLayerItem
     *
     * @param appLayerItem - Name of the appLayerItem from the POD build json
     *
     * @return json { 'result': boolean, 'message': String}
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Map results = [:]

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String appLayerItem = AASDKService.getStringParam(params, "appLayerItem", null)
        if (null == appLayerItem) {
            status = HttpStatus.ORDINAL_400_Bad_Request
            results.put("result", false)
            results.put("message", "Requires parameter appLayerItem")
        } else {
            String deployMessage = DeployAppLayerItemFromName(AASDKService.AASDK, appLayerItem)

            results.put("result", null == deployMessage)
            results.put("message", deployMessage.toString())
        }

        JsonBuilder json = new JsonBuilder(results)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodDeployment.DeployAppLayerItemFromName
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String null if success
     */
    public static String DeployAppLayerItemFromName(Core aasdk, String appLayerItemName) {
        AppLayer appLayer = new AppLayer(aasdk)
        ArrayList<AppLayerItem> items = aasdk.Config.getAppLayerItemsByName(appLayerItemName)
        if (items.size() == 0) {
            return "Unable to locate item(s) for: ${appLayerItemName}"
        }

        String message = null
        try {
            appLayer.deployAppStackByItems(items)
        } catch(Exception ex) {
            aasdk.Log.Error(ex.message)
            return aasdk.Log.lastFatal
        }
        return message
    }
}