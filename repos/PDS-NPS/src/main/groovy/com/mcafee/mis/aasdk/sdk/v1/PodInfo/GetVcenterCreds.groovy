package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse


public class GetVcenterCreds extends AASDKHttpServlet  {

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        if(req.getHeader("guid") != AASDKService.AASDK.Config.getMasterKey()){
            resp.setStatus(HttpStatus.ORDINAL_401_Unauthorized)
            return
        }
        resp.setContentType("application/json")
        resp.setStatus(status)
        Credential vCenterCreds = AASDKService.getAASDK().Config.getCredentials(Constants.CREDENTIAL_TYPE.VSPHERE)
        vCenterCreds.hostname = AASDKService.AASDK.Config.getVCenterfqdn()
        JsonBuilder json = new JsonBuilder(vCenterCreds)
        resp.getWriter().print(json.toPrettyString())
    }
}
