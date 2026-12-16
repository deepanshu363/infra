package com.mcafee.mis.aasdk.sdk

import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Override HttpServlet to enable guid authentication
 */
class AASDKHttpServlet extends HttpServlet {

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if(AASDKService.AASDK.Config.getEnableApiAuth()) {
            if(!req.getHeader("Host").contains("localhost")) {
                // if the guid is null OR the guid does not match the current job guid AND the master key, say NO!
                if(null == req.getHeader("guid") ||
                        (req.getHeader("guid").toUpperCase() != AASDKService.AASDK.Config.getJobGuid().toUpperCase() &&
                                req.getHeader("guid").toUpperCase() != AASDKService.AASDK.Config.getMasterKey())) {
                    resp.setStatus(HttpStatus.ORDINAL_401_Unauthorized)
                    return
                }
            }
        }
        super.service(req, resp)
    }
}
