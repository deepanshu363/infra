package com.mcafee.mis.aasdk.sdk.v1.Products.MCP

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
 * MCP Configure
 * @version 1
 */
class Configure extends AASDKHttpServlet {
    /**
     * GET /Products/MCP/Configure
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


    // TODO: When we have multiple versions for branch testing, we will need a new way to grab which extension is currently installed
    boolean _Configure(Core aasdk) {
        AppLayer appLayer = new AppLayer(aasdk)
        ArrayList<AppLayerItem> appLayerItems = aasdk.Config.getAppLayerItems()
        AppLayerItem mcp = null
        ArrayList<Machine> machines = AASDKService.getOSLayer().getMachines()

        appLayerItems.each { api ->
            if( api.name.contains("mcp-win") && api.deploymentType.id == "Extension" && api.artifactId == "MCPSRVER1000" ) {
                mcp = api
            }
        }
        if( mcp ) {
            Extension ex = appLayer.getExtensionDeployerForAppLayerItem(mcp, machines)
            return ex.doConfigure()
        } else {
            aasdk.Log.Warn("MCP not found, Skipping configuration.")
            return false
        }
    }
}
