package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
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
 * Provides a list of all packages that have been checked into ePO
 * @version 1
 */
class GetAllCheckedInPackages extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetAllCheckedInPackages
     *
     * @param ( Optional ) branch - Current, Evaluation, Previous; ommitting branch defaults to Current
     *
     * @return A list of all packages that have been checked into ePO
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // TODO: PERDP
        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        ArrayList result = []

        String branch = AASDKService.getStringParam(params, "branch", "Current")

        if((branch != "Current") && (branch != "Previous") && (branch != "Evaluation")) {
            status = HttpStatus.ORDINAL_400_Bad_Request
            result = ['Invalid value for parameter: branch']
        } else {
            result = GetAllCheckedInPackageData(AASDKService.getAASDK(), branch)
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetAllCheckedInPackageData
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param branch - Current, Eval, Previous
     *
     * @return List of all packages checked into ePO
     */
    static ArrayList GetAllCheckedInPackageData(Core aasdk, String branch) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk)

        return remoteCommands.getProductsFromMasterRepoByBranch(branch)
    }
}
