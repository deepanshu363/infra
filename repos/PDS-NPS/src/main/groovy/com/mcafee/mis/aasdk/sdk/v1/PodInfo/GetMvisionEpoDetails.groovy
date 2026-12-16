package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MvisionData
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService

import groovy.json.JsonOutput

import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the list of ePO Urls and Login creds for the auto generated email in ePortal
 * @version 1
 */
class GetMvisionEpoDetails extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetMvisionEpoDetails
     *
     *
     * @return List of Urls and creds in json form { url: "", username: "", password: "", isCloud: boolean }
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        Map<String, String> mvisionEPODetails = GetMvisionEpoLoginDetails(AASDKService.getAASDK())

        resp.setContentType("application/json")
        resp.setStatus(status)
        def parsedJson = JsonOutput.toJson(mvisionEPODetails)
        resp.setStatus(status)
        resp.getWriter().print(JsonOutput.prettyPrint(parsedJson))

    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetEpoUrlsAndCreds
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return ArrayList<com.mcafee.mis.aasdk.common.EpoData> containing machines listed in the json
     */
    public static Map<String, String> GetMvisionEpoLoginDetails(Core aasdk) {

        Map<String, String> mvisionEPODetails = aasdk.getConfig().getMvisionPodInfo()
        if(mvisionEPODetails.isEmpty()) {
            AppLayer appLayer = new AppLayer(aasdk)
            MvisionData mvisionData = new MvisionData(aasdk, appLayer)
            mvisionEPODetails = mvisionData.parseMvisionPodOutput()
        }
        aasdk.Log.Info("Output from calling parseMvisionPodOutput() is ${mvisionEPODetails}")
        return mvisionEPODetails
    }
}
