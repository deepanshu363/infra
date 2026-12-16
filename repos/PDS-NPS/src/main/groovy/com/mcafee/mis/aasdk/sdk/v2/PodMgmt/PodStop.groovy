package com.mcafee.mis.aasdk.sdk.v2.PodMgmt

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.apache.commons.lang.StringUtils

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Shutdown all the machines in the pod by bootOrder
 * @version 2
 */
public class PodStop extends AASDKHttpServlet {
    /**
     * POST /PodMgmt/PodStop
     *
     * @example http://localhost:7071/v2/PodMgmt/PodStop
     *
     * @return boolean
     * @return 200
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HashMap theResult = [result: true, message: ""]

        String stuffInProgress = AASDKService.getThreadHelper().anyBlockingOperations()
        if(!StringUtils.isEmpty(stuffInProgress)) {
            theResult["result"] = false
            theResult["message"] = "${stuffInProgress} operation is still in progress"
            AASDKService.writeJsonResponse(resp, theResult)
            return
        }

        Thread toAdd = _PodStop(AASDKService.AASDK)
        boolean toRet = AASDKService.getThreadHelper().addThread(toAdd)
        AASDKService.AASDK.Log.Info("From addThread: ${toRet}")
        theResult["result"] = toRet
        theResult["message"] = "PodStop started successfully"
        if(!toRet) {
            theResult["message"] = "PodStop failed"
        }

        AASDKService.AASDK.Log.Info("Return from PodStop: ${theResult}")
        AASDKService.writeJsonResponse(resp, theResult)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v2.PodMgmt._PodStop
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return Thread
     */
    public static Thread _PodStop(Core aasdk) {
        Thread theThread = Thread.start("PodStop", {
            try {
                aasdk.Log.Info("_PodStop: begin")
                return AASDKService.getOSLayer().podStop()
            } catch (Exception ex) {
                aasdk.Log.Error("_PodStop: Unable to start machines", ex)
                return false
            } finally {
                aasdk.Log.Info("_PodStop: end")
                aasdk.Log.syncLog()
            }
        })
        return theThread
    }
}