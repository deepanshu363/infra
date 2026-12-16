package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Get the Pod Datastore (Non-Mac Only) for the CDA run
 * @version 1
 */
public class GetDatastore extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetDatastore
     *
     * @return String containing the Pod Datastore (Non-Mac Only) for the CDA run
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(GetPreferredDatastore(AASDKService.getAASDK()))
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetPreferredDatastore
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing the datastore name for the CDA pod.
     */
    public static String GetPreferredDatastore(Core aasdk) {
        return aasdk.Config.getDatastoreName()
    }
}
