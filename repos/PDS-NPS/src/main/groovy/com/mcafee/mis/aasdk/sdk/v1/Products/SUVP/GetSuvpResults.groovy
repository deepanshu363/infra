package com.mcafee.mis.aasdk.sdk.v1.Products.SUVP


import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Get the SUVP Results from an SUVP Pod install
 * @version 1
 */
public class GetSuvpResults extends AASDKHttpServlet {
    /**
     * GET /Products/SUVP/GetSuvpResults
     *
     *
     * @return List of OSVersion-->Bitness-->KB-->Status {"SUVP_RESULTS":{"WIN2K12R2":{"X64":{"KB5003671":"installed","KB5003636":"installed"}}}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      try {
          int status = HttpStatus.ORDINAL_200_OK
          File suvpResultsFile = new File("${AASDKService.getAASDK().Config.getAutomationDir()}\\SUVP_Results.json")
          resp.setContentType("application/json")

          if(suvpResultsFile.exists()) {
              JsonSlurper jsonSlurper = new JsonSlurper()
              def data = jsonSlurper.parse(suvpResultsFile)
              JsonBuilder json = new JsonBuilder(data)
              resp.setContentType("application/json")
              resp.setStatus(status)
              resp.getWriter().print(json)
          } else {
              status = HttpStatus.ORDINAL_404_Not_Found
              resp.setStatus(status)
              resp.getWriter().print("SUVP_Results.json file was not found on the controller")
          }
      } catch(Exception e){
         // AASDKService.getAASDK().Log.Error("An exception occurred in GetSuvpResults(); exception ${e.message}")
          status = HttpStatus.ORDINAL_999_Unknown
          resp.setStatus(status)
          resp.getWriter().print("An unknown exception has occurred")
      }
    }
}