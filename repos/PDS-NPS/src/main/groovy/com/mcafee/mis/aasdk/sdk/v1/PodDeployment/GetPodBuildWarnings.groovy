package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Created by psankara on 12/4/2017.
 */
class GetPodBuildWarnings extends AASDKHttpServlet {
/**
 * GET /PodDeployment/GetPodBuildWarnings
 *
 * @return List of String in json form containing any warnings found during pod deployment
 * @return 200
 */

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        File resultsPath = new File(Config.getAutomationDir() + "\\podBuildResults.json")
        ArrayList<String> warnings = null

        if(resultsPath.exists()) {
            warnings = resultsPath.readLines()
        }
        boolean result = false
        def results = [:]

        if (null == warnings || warnings.size() == 0) {
            result = true
        } else {
            AASDKService.AASDK.Log.Info("Found Warnings during POD Build:")
            warnings.each {
                AASDKService.AASDK.Log.Info(it)
            }
        }

        results['result'] = result
        results['warnings'] = warnings
        if (null == warnings || warnings.size() == 0) {
            results['message'] = warnings
        } else {
            results['message'] = warnings.pop()
        }
        JsonBuilder json = new JsonBuilder(results)

        AASDKService.AASDK.Log.Info(json.toPrettyString())


        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())

    }
}