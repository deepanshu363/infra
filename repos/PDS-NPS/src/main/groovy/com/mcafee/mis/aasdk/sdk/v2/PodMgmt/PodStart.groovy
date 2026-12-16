package com.mcafee.mis.aasdk.sdk.v2.PodMgmt

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.apache.commons.lang.StringUtils

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Start all the machines in the pod by bootOrder
 * @version 2
 */
public class PodStart extends AASDKHttpServlet {
    /**
     * POST /PodMgmt/PodStart
     *
     * @example http://localhost:7071/v2/PodMgmt/PodStart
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

        Thread toAdd = _PodStart(AASDKService.AASDK)
        boolean toRet = AASDKService.getThreadHelper().addThread(toAdd)
        AASDKService.AASDK.Log.Trace("From addThread: ${toRet}")
        theResult["result"] = toRet
        theResult["message"] = "PodStart started successfully"
        if(!toRet) {
            theResult["message"] = "PodStart failed"
        }

        AASDKService.AASDK.Log.Info("Return from PodStart: ${theResult}")
        AASDKService.writeJsonResponse(resp, theResult)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v2.PodMgmt._PodStart
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return Thread
     */
    public static Thread _PodStart(Core aasdk) {
        Thread theThread = Thread.start("PodStart", {
            try {
                aasdk.Log.Info("_PodStart: begin")
                return AASDKService.getOSLayer().podStart()
            } catch(Exception ex) {
                aasdk.Log.Error("_PodStart: Unable to start machines", ex)
                return false
            } finally {
                aasdk.Log.Info("_PodStart: end")
                aasdk.Log.syncLog()
            }
        })
        return theThread
    }
}