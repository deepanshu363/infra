package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.EpoData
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
 * Provide the ePO Connector Proxy Url
 * @version 1
 */
class GetEpoConnectorProxyUrl extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetEpoConnectorProxyUrl
     *
     *
     * @return Url and creds json form { url: "", username: "", password: "", isCloud: boolean, tenants: [ { username: "", password: "" } ] }* @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        EpoData epoData

        epoData = GetEpoConnectorProxyUrlAndCreds(AASDKService.getAASDK())

        JsonBuilder json = new JsonBuilder(epoData)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetEpoConnectorProxyUrlAndCreds
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return com.mcafee.mis.aasdk.common.EpoData
     */
    public static EpoData GetEpoConnectorProxyUrlAndCreds(Core aasdk) {
        Credential adminCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS)

        ArrayList<Credential> allTenantCreds = aasdk.Config.getTenantCredentials()

        OSLayer osLayer = AASDKService.getOSLayer()
        String controllerFqdn = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0).fqdn
        if (null == controllerFqdn || "" == controllerFqdn)
            controllerFqdn = "localhost"

        return new EpoData("http://${controllerFqdn}:${aasdk.Config.getAasdkPort()}/remote/", adminCreds.username, adminCreds.password, "", allTenantCreds, false, null)
    }
}