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
 * Get list of packages for a Product, optionally specifying the Product version, Package Name and Package version
 * @version 1
 */
class GetPackages extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/GetPackages
     *
     * param - productName
     * param - productVersion (Optional/3.0.1.186)
     * param - packageName (Optional/DXL_____1000)
     * param - packageVersion (Optional/3.0.1)
     *
     * @return json data ArrayList<AppLayerItem> { [ {
     "path": "DXL_3.0.1_Build_186_Package_1_(ENU-LICENSED-RELEASE-BRANCH).zip",
     "extensionName": null,
     "skipPackageCheckIn": false,
     "attrs": [
     "ENDPOINT",
     "WINDOWS",
     "LINUX"
     ],
     "options": [
     ],
     "version": "3.0.1.186",
     "skipVerification": false,
     "deploymentType": "PACKAGE",
     "packageVersion": "3.0.1",
     "buildNumber": "186",
     "folder": "\\\\packagemaster.corp.nai.org\\DXL\\3.0.1.ver\\English\\186.bld\\Package_1",
     "commandLineParams": null,
     "cDAProductId": 525,
     "extensionVersion": null,
     "name": "DXL",
     "productCode": "DXL_____1000",
     "skipVersionCheck": false,
     "roleType": null,
     "applicationName": null,
     "packageName": "DXL_____1000",
     "artifactVersion": "3.0.1.186.1",
     "artifactId": "DXL_____1000"
     } }
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String productName = AASDKService.getStringParam(params, "productName", null)
        String productVersion = AASDKService.getStringParam(params, "productVersion", null)
        String packageName = AASDKService.getStringParam(params, "packageName", null)
        String packageVersion = AASDKService.getStringParam(params, "packageVersion", null)
        ArrayList<AppLayerItem> packages = null

        if(null == productName || productName == "") {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            packages = GetAppLayerPackages(AASDKService.getAASDK(), productName, productVersion, packageName, packageVersion)
        }

        // hacky stuff until trunk refactor(1.7.1)
        /*packages.each { thePackage ->
            thePackage.version = thePackage.artifactVersion
        }*/

        JsonBuilder json = new JsonBuilder(packages)


        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.GetAppLayerPackages
     *
     * param - productName
     * param - productVersion (Optional)
     * param - packageName (Optional)
     * param - packageVersion (Optional)
     *
     * @return ArrayList<AppLayerItem>
     */
    static ArrayList<AppLayerItem> GetAppLayerPackages(Core aasdk, String productName, String productVersion = null, String packageName = null, String packageVersion = null) {
        String trimmedProductVersion
        if(null != productVersion) {
            ArrayList<String> productVersionTuple = productVersion.tokenize(".")

            if(productVersionTuple.size() > 4) {
                trimmedProductVersion = productVersionTuple.subList(0,4).join(".")
            } else {
                trimmedProductVersion = productVersion
            }
        } else {
            trimmedProductVersion = productVersion
        }

        String trimmedPackageVersion
        if(null != packageVersion) {
            ArrayList<String> packageVersionTuple = packageVersion.tokenize(".")

            if(packageVersionTuple.size() > 3) {
                trimmedPackageVersion = packageVersionTuple.subList(0,3).join(".")
            } else {
                trimmedPackageVersion = packageVersion
            }
        } else {
            trimmedPackageVersion = packageVersion
        }

        return aasdk.Config.getPackagesByProductNameAndVersion(productName, trimmedProductVersion, packageName, trimmedPackageVersion)
    }
}