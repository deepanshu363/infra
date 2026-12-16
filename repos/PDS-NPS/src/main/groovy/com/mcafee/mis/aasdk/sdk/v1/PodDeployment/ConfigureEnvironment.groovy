package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.environment.Environment
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Cleanup the POD's environment so that resources aren't left around
 * @version 1
 */
public class ConfigureEnvironment extends AASDKHttpServlet {
    /**
     * POST /PodDeployment/ConfigureEnvironment
     * HEADER guid {job-guid}
     * @return Boolean whether the cleanup was successful
     * @return 200
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(ConfigurePOD(AASDKService.getAASDK()))
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Job.ConfigurePOD
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return true if there is no Configure or it succeeds, false otherwise
     */
    public static boolean ConfigurePOD(Core aasdk) {
        try {
            aasdk.Log.Info("Attempting to load: ${aasdk.Config.getPodType()}")

            AppLayer appLayer = new AppLayer(aasdk)
            Environment environmentInstance = new Helper(aasdk.Log).getClassForEnvironment(aasdk.Config.getPodType()).newInstance(aasdk, appLayer) as Environment

            return environmentInstance.Configure()
        } catch(Exception ignore) {
            aasdk.Log.Trace("No Configure method for ${aasdk.Config.getPodType()}")
            return true
        }
    }
}
