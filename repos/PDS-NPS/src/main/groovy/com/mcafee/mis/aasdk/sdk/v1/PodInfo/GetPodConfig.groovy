package com.mcafee.mis.aasdk.sdk.v1.PodInfo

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
 * Provide the POD config as json
 * @version 1
 */
public class GetPodConfig extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetPodConfig
     *
     * @return Raw POD config as json
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        def config = GetRawPodConfig(AASDKService.getAASDK())
        JsonBuilder json = new JsonBuilder(config)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetRawPodConfig
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return Raw POD config as Object
     */
    public static Object GetRawPodConfig(Core aasdk) {
        return aasdk.Config.getRawConfig()
    }
}
