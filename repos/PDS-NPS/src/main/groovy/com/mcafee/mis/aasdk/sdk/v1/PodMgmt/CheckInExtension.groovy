package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.extensions.Extension
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.sdk.v1.AWSStateAwareIFace
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Check in an extension to the given ePO
 * @version 1
 */
class CheckInExtension extends AASDKHttpServlet implements  AWSStateAwareIFace {
    /**
     * POST /PodMgmt/CheckInExtension
     *
     * @param ePOHostName - ePO Host Name, 123EPO
     * POST data = { "name": "DXL", "version": "3.0.0.334.1", "extensionName": "dxl_help", "extensionVersion": "3.0.0.022" }
     *
     * @return boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if(!canRun(AASDKService.getAASDK(), resp))
            return

        int status = HttpStatus.ORDINAL_200_OK
        boolean result = false
        Map params = AASDKService.getParamsAndRequestBody(req)
        String ePOHostName = AASDKService.getStringParam(params, "ePOHostName", null)
        String productName = AASDKService.getStringParam(params, "name", null)
        String productVersion = AASDKService.getStringParam(params, "version", null)
        String extensionName = AASDKService.getStringParam(params, "artifactId", null)
        if (null == extensionName) {
            extensionName = AASDKService.getStringParam(params, "extensionName", null)
        }
        String extensionVersion = AASDKService.getStringParam(params, "artifactVersion", null)
        if (null == extensionVersion) {
            extensionVersion = AASDKService.getStringParam(params, "extensionVersion", null)
        }
        if(null == ePOHostName || ePOHostName == "" || null == productName || null == productVersion || null == extensionName || null == extensionVersion) {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            result = CheckInExtensionToEpo(AASDKService.getAASDK(), ePOHostName, productName, productVersion, extensionName, extensionVersion)
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.CheckInExtension
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param ePOHostName -
     * @param productName -
     * @param productVersion -
     * @param extensionName -
     * @param extensionVersion -
     *
     * @return boolean
     */
    static boolean CheckInExtensionToEpo(Core aasdk, String ePOHostName, String productName, String productVersion, String extensionName, String extensionVersion) {
        AppLayer appLayer = new AppLayer(aasdk)

        String trimmedExtensionVersion
        if(null != extensionVersion) {
            ArrayList<String> extensionVersionTuple = extensionVersion.tokenize(".")

            if(extensionVersionTuple.size() > 4) {
                trimmedExtensionVersion = extensionVersionTuple.subList(0,4).join(".")
            } else {
                trimmedExtensionVersion = extensionVersion
            }
        } else {
            trimmedExtensionVersion = extensionVersion
        }

        ArrayList<Machine> ePOMachine
        if(aasdk.Config.isMvisionEPO_AWS()) {
            ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        } else {
            ePOMachine = [appLayer.OSLayer.getMachine(ePOHostName)]
        }
        AppLayerItem extensionData = aasdk.Config.getExtensionsByProductNameAndVersion(productName, productVersion, extensionName, trimmedExtensionVersion)[0]
        Extension extension = appLayer.getExtensionDeployerForAppLayerItem(extensionData, ePOMachine)

        return extension.CheckIn()
    }
}
