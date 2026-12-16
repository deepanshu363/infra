package com.mcafee.mis.aasdk.sdk.v1

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.sdk.v2.AASDKv2
import groovy.json.JsonBuilder
import groovy.json.JsonOutput
import net.sf.json.util.JSONBuilder
import org.mortbay.jetty.HttpStatus
import org.mortbay.jetty.Server
import org.mortbay.jetty.servlet.Context

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse
import java.lang.reflect.Method

/**
 * Get all of the API's 
 * @version 1
 */
public class GetAllAPIs extends AASDKHttpServlet {
    /**
     * GET /GetAllAPIs
     *
     * @return Array of all API names and request type
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(getAPIs())
    }


    protected static String getAPIs(){
        Server server = new Server(Config.getAasdkPort())

        ArrayList<Context> allContexts = new ArrayList<Context>()
        allContexts.add(AASDKv1.GetContext(server))
        allContexts.add(AASDKv2.GetContext(server))

        //Core aasdk = AASDKService.getAASDK()
        Map toRet = [:]
        allContexts.each { oneCtx ->
            oneCtx.servletHandler.servletMappings.each {servlet ->
                //aasdk.Log.Info("servlet name: ${servlet.getServletName()} ")
                if(servlet.servletName != null && servlet.servletName.contains('-')) {
                    String className = servlet.getServletName().split('-')[0]
                    String path = servlet._pathSpecs.toString().tokenize('[,]')[0]
                    if(className.contains(".v1")) {
                        path = "/v1" + path
                    } else if(className.contains(".v2")) {
                        path = "/v2" + path
                    }
                    if(className != null) {
                        Class cls = Class.forName(className)
                        Method[] classMethods = cls.getMethods()
                        classMethods.findAll {it.name.contains("do")}.each {method ->
                            if(method.name.toLowerCase().contains("doget")) {
                                toRet[path] = "GET"
                            } else if(method.name.toLowerCase().contains("dopost")) {
                                toRet[path] = "POST"
                            }
                        }
                    }
                }
            }
        }
        JsonBuilder json = new JsonBuilder(toRet)
        return json
    }

}
