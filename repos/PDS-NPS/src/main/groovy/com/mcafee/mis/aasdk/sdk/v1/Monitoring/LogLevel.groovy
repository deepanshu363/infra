package com.mcafee.mis.aasdk.sdk.v1.Monitoring

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.applications.EPO
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

public class LogLevel extends AASDKHttpServlet {

    /**
     * POST /Monitoring/LogLevel
     *
     * @param productName - name of the product (Supported products: EPO)
     * @param logLevel - log level to be set for the product (Supported log levels for ePO: debug, info, warn, error)
     *
     * @return boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        boolean result = false
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String productName  = AASDKService.getStringParam(params, "productName", null)
        String logLevel  = AASDKService.getStringParam(params, "logLevel", null)

        if(null == productName || productName.isEmpty() || null == logLevel || logLevel.isEmpty()) {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            result = SetLogLevel(AASDKService.getAASDK(), productName, logLevel)
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.DeployPackage
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param productName -
     * @param logLevel -
     *
     * @return boolean
     */
    static boolean SetLogLevel(Core aasdk, String productName, String logLevel) {
        boolean overallResult = false
        AppLayer appLayer = new AppLayer(aasdk)
        if(productName.toLowerCase() == "epo"){
            Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
            ArrayList<AppLayerItem> epoDatas = aasdk.Config.getAppLayerItemsByDeploymentTypeAndName(Constants.DEPLOYMENT_TYPE.APPLICATION, productName)
            if (epoDatas.size() == 0) {
                aasdk.Log.Error("Unable to find the requested applayer item")
                return overallResult
            }
            EPO application = appLayer.deployerLoader.GetApplicationForAppLayerItem(epoDatas[0])
            boolean setLogLevelResult = application.setLogLevel(ePOMachine, logLevel)
            if(setLogLevelResult) {
                overallResult = application.restartEPOApplicationServer(ePOMachine)
            }
        }
        return overallResult
    }
}