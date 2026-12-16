package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the version of a product package that is checked into ePO
 * @version 1
 */
class GetCheckedInPackage extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetCheckedInPackage
     *
     * @param productCode - ePO product code for the package, i.e. EPOAGENT3000
     * @param ( Optional ) branch - Current, Eval, Previous
     *
     * @return Version string from ePO "1.1.1.101"
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // TODO: PERDP
        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String productCode = AASDKService.getStringParam(params, "productCode", "")
        String branch = AASDKService.getStringParam(params, "branch", "Current")
        String version = ""

        if(productCode == "") {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            version = GetCheckedInProductVersion(AASDKService.getAASDK(), productCode, branch)
            println version
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(version)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetCheckedInProductVersion
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param productCode - ePO product code for the package, i.e. EPOAGENT3000
     * @param branch - Current, Eval, Previous
     *
     * @return Version string from ePO "1.1.1.101"
     */
    static String GetCheckedInProductVersion(Core aasdk, String productCode, String branch) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk)

        return remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(productCode, branch)
    }
}
