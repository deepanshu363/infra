package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provides a list of all extensions that have been installed in ePO
 * @version 1
 */
class FindMachine extends AASDKHttpServlet {
    /**
     * GET /PodInfo/FindMachine
     *
     * @return Get machine Id by Name
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // TODO: PERDP
        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)

        EPORemoteCommands remoteCommands = null

        if(Constants.POD_TYPE.MVISION_EPO_AWS == AASDKService.getAASDK().getConfig().getPodType()) {
            remoteCommands = new EPORemoteCommands(AASDKService.getAASDK(), false, AASDKService.getAASDK().getConfig().getMVisionTenantUserName(1), AASDKService.getAASDK().getConfig().getMVisionTenantPassword(1))
        }
        else
            remoteCommands = new EPORemoteCommands(AASDKService.getAASDK())

        String Id = remoteCommands.getSystemIdFromName(params["searchText"].hasProperty("searchText") ? params["searchText"] : "")

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print("Got this:" + Id)
    }

}
