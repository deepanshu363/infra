package com.mcafee.mis.aasdk.sdk.v1.Job

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonOutput
import net.sf.json.util.JSONBuilder
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Received the test parameters supplied by the user in the UI
 * @version 1
 */
public class GetWrapperParameters extends AASDKHttpServlet {
    /**
     * GET /Job/GetTestWrapper
     *
     * @return String containing the test parameters
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        def ret = GetWrapperParams(AASDKService.getAASDK())
        JsonBuilder json = new JsonBuilder(ret)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Job.GetWrapperParams
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing the parameters to be passed to the wrapper
     */
    public static Object GetWrapperParams(Core aasdk) {
        def parser = new JsonSlurper()
        try{
            if(aasdk.Config.getWrapperParameters() != null && aasdk.Config.getWrapperParameters().containsKey("tempkey")) {
                aasdk.Config.getWrapperParameters().remove("tempkey")
                return aasdk.Config.getWrapperParameters()
            }else{
                // Retrun {} if null
                if(aasdk.Config.getWrapperParameters() != null){
                    return aasdk.Config.getWrapperParameters()
                }else{
                    return [:]
                }
            }
        }catch(Exception ex){
            // Retrun {} if null
            if(aasdk.Config.getWrapperParameters() != null){
                return aasdk.Config.getWrapperParameters()
            }else{
                return [:]
            }
        }
    }
}

