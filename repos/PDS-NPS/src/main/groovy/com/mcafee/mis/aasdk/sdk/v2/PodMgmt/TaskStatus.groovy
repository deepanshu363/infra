package com.mcafee.mis.aasdk.sdk.v2.PodMgmt

import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Get a list of all tasks (threads) in progress
 * @version 2
 */
public class TaskStatus extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/TaskStatus
     *
     * @example http://localhost:7071/v2/PodMgmt/TaskStatus
     *
     * @return boolean
     * @return 200
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        ArrayList<String> running = AASDKService.getThreadHelper().getRunningThreadNames()

        HashMap theResult = [result: true, message: running.join(",")]
        AASDKService.AASDK.Log.Info("From doGet: ${theResult}")

        JsonBuilder json = new JsonBuilder(theResult)
        resp.getWriter().print(json.toPrettyString())
    }
}