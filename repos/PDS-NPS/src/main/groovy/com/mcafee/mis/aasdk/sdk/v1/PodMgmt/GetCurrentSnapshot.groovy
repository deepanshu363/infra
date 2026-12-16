package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Returns the current snapshot for a single VM
 *
 * @deprecated This API has been deprecated, please use /v2/Snapshot/GetCurrent for the same functionality.
 *
 * @version 1
 */

@Deprecated
public class GetCurrentSnapshot extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/GetCurrentSnapshot
     * @param hostName - Hostname for the system you want to return the snapshots for
     *
     * @return Current Snapshot name
     * @return 200 400(Bad Parameters) 404(Not Found)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String hostName = AASDKService.getStringParam(params, "hostName", null)

        String curSnapName = ""
        if (hostName != null && !hostName.isEmpty()) {
            Machine host = OSLayer.getMachine(hostName)
            if(host != null) {
                curSnapName = _GetCurrentSnapshot(AASDKService.AASDK, host)
            } else {
                status = HttpStatus.ORDINAL_404_Not_Found
            }
        }else{
            status = HttpStatus.ORDINAL_400_Bad_Request
        }

        if(curSnapName == null){
            status = HttpStatus.ORDINAL_400_Bad_Request
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(curSnapName)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt._GetCurrentSnapshot
     *
     * * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * * @param host - Machine object of the host to get the current snapshot on
     *
     * @return String snapshot name
     */
    public static String _GetCurrentSnapshot(Core aasdk, Machine host) {
        if (host != null) {
            try {
                return host.getVSphereMachine().getCurrentSnapshotName()
            } catch(Exception ex) {
                aasdk.Log.Error("Unable to to get current snapshot for ${host.name} - ${ex.message}")
            }
        }
        return null
    }
}