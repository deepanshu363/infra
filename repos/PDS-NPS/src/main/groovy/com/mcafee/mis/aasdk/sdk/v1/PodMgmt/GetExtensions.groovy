package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.AppLayerItem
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
 * Get list of extensions for a Product, optionally specifying the Product version, Extension Name and Extension version
 * @version 1
 */
class GetExtensions extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/GetExtensions
     *
     * param - productName
     * param - productVersion (Optional)
     * param - extensionName (Optional)
     * param - extensionVersion (Optional)
     *
     * @return json data ArrayList<AppLayerItem> { [ {
         "path": "extensions\\help_dxl_300.zip",
         "extensionName": "dxl_help",
         "skipPackageCheckIn": false,
         "attrs": [],
         "options": [],
         "version": "3.0.0.334.1",
         "skipVerification": false,
         "deploymentType": "EXTENSION",
         "packageVersion": null,
         "buildNumber": null,
         "folder": "\\\\packagemaster.corp.nai.org\\DXL\\3.0.0.ver\\English\\334.bld\\Package_1",
         "commandLineParams": null,
         "cDAProductId": 515,
         "extensionVersion": "3.0.0.022",
         "name": "DXL",
         "productCode": null,
         "skipVersionCheck": false,
         "roleType": null,
         "applicationName": null,
         "packageName": null,
         "artifactVersion": "3.0.0.334.1",
         "artifactId": "dxl_help" }
     ] }
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String productName = AASDKService.getStringParam(params, "productName", null)
        String productVersion = AASDKService.getStringParam(params, "productVersion", null)
        String extensionName = AASDKService.getStringParam(params, "extensionName", null)
        String extensionVersion = AASDKService.getStringParam(params, "extensionVersion", null)
        ArrayList<AppLayerItem> extensions = null

        if(null == productName || productName == "") {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            extensions = GetAppLayerExtensions(AASDKService.getAASDK(), productName, productVersion, extensionName, extensionVersion)
        }
        JsonBuilder json = new JsonBuilder(extensions)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.GetAppLayerExtensions
     *
     * param - productName
     * param - productVersion (Optional)
     * param - extensionName (Optional)
     * param - extensionVersion (Optional)
     *
     * @return ArrayList<AppLayerItem>
     */
    static ArrayList<AppLayerItem> GetAppLayerExtensions(Core aasdk, String productName, String productVersion = null, String extensionName = null, String extensionVersion = null) {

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

        return aasdk.Config.getExtensionsByProductNameAndVersion(productName, productVersion, extensionName, trimmedExtensionVersion)
    }
}