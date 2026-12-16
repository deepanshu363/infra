package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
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
 * Provides a list of all extensions that have been installed in ePO
 * @version 1
 */
class GetAllInstalledExtensions extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetAllInstalledExtensions
     *
     * @return A list of all extensions that have been installed ePO
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // TODO: PERDP
        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        ArrayList extensions = []
        String allExtensions = ""

        extensions = GetAllInstalledExtensionData(AASDKService.getAASDK())

        JsonBuilder json = new JsonBuilder(extensions)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetAllInstalledExtensionData
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core

     * @return List of all extensions installed in ePO
     */
    static ArrayList<HashMap<String, String>> GetAllInstalledExtensionData(Core aasdk) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk)

        return remoteCommands.getAllExtensionsFromEpo()
    }
}
