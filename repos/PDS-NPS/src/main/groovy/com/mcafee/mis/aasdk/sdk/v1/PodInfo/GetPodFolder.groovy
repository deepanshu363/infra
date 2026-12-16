package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Get the Pod folder from VSphere for the CDA run
 * @version 1
 */
public class GetPodFolder extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetPodFolder
     *
     * @return String containing the Pod Folder for the CDA run
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(GetPodParentFolder(AASDKService.getAASDK()))

    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetPodParentFolder
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing the parent folder of the pod
     */
    public static String GetPodParentFolder(Core aasdk) {
        return aasdk.Config.getPodParentFolder()
    }
}
