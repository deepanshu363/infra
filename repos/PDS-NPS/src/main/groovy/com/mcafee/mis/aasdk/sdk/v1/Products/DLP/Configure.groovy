package com.mcafee.mis.aasdk.sdk.v1.Products.DLP

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.extensions.Extension
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.Machine

/**
 * DLP Configure
 * @version 1
 */
class Configure extends AASDKHttpServlet {
    /**
     * GET /Products/DLP/Configure
     *
     * @return True or False depending on the success of the configure call.
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        def retValue = false

        retValue = _Configure(AASDKService.AASDK)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(retValue)
    }

    boolean _Configure(Core aasdk) {
        AppLayer appLayer = new AppLayer(aasdk)
        ArrayList<AppLayerItem> appLayerItems = aasdk.Config.getAppLayerItems()
        AppLayerItem dlp = null
        ArrayList<Machine> machines = AASDKService.getOSLayer().getMachines()

        appLayerItems.each { api ->
            if( ( api.name.contains("DLPHost") || api.name.contains("DLP_Host") || api.name.contains("DLPeAgent") || api.name.contains("UDLP") ) && api.deploymentType.id == "Extension") {
                dlp = api
            }
        }
        if( dlp ) {
            Extension ex = appLayer.getExtensionDeployerForAppLayerItem(dlp, machines)
            return ex.doConfigure()
        } else {
            aasdk.Log.Warn("DLP not found, Skipping configuration.")
            return false
        }

    }
}
