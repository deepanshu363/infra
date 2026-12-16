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
public class CleanupEnvironment extends AASDKHttpServlet {
    /**
     * POST /PodDeployment/CleanupEnvironment
     * HEADER guid {job-guid}
     * @return Boolean whether the cleanup was successful
     * @return 200 | 202
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Boolean ret = true

        Core aasdk = AASDKService.getAASDK()
        resp.setContentType("application/json")
        if(!CleanupPOD(aasdk)){
            status = HttpStatus.ORDINAL_202_Accepted
            ret = false
        }

        aasdk.Log.Trace("completed CleanupEnvironment with return value of ${Boolean.toString(ret)}")
        resp.setStatus(status)
        resp.getWriter().print( Boolean.toString(ret))
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Job.GetJobGuid
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing the Guid for the CDA run
     */
    public static boolean CleanupPOD(Core aasdk) {
        try {
            aasdk.Log.Info("Inside cleanupEnvironment: environmentClass ${aasdk.Config.getPodType()}")

            AppLayer appLayer = new AppLayer(aasdk)
            Environment environmentInstance = new Helper(aasdk.Log).getClassForEnvironment(aasdk.Config.getPodType()).newInstance(aasdk, appLayer) as Environment
            return environmentInstance.Cleanup()
        } catch(Exception ignore) {
            aasdk.Log.Trace("No cleanup method for ${aasdk.Config.getPodType()}")
            return true
        }
    }
}
