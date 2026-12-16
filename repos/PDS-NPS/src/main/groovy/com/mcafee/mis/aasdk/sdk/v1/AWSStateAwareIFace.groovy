package com.mcafee.mis.aasdk.sdk.v1

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.service.aws.AWSStateService
import com.mcafee.mis.aasdk.service.aws.utils.StateFileHandler
import com.mcafee.mis.aasdk.service.aws.utils.StateFileHandlerFactory
import org.apache.commons.lang.StringUtils
import org.mortbay.jetty.HttpStatus

import javax.servlet.http.HttpServletResponse

trait AWSStateAwareIFace {
    boolean canRun(Core aasdk, HttpServletResponse resp){
        if(!aasdk.Config.isMvisionEPO_AWS()) return true

        StateFileHandler fileHandler = StateFileHandlerFactory.getInstance(Constants.AWS_STATE_MONITOR_FILE, AASDKService.AASDK)
        String procesInfoText = fileHandler.readAsText()

        // If file present, check for the state. Otherwise assume good
        if(!StringUtils.isEmpty(procesInfoText)) {
            JsonObject processInfo = new JsonParser().parse(procesInfoText).getAsJsonObject()
            if(!AWSStateService.MonitorState.RUNNING.toString().equalsIgnoreCase(processInfo.get("AWS_State").getAsString())) {
                resp.setContentType("application/json")
                resp.setStatus(HttpStatus.ORDINAL_405_Method_Not_Allowed)
                resp.getWriter().print("AWS Resources of the Pod aren't up. Please use /v1/Remoting/AWSResourceStateManager API to know the status")
                return false
            }
        }
        return true
    }
}