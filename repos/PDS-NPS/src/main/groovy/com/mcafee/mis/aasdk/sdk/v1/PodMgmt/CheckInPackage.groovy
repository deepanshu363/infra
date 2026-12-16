package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.packages.Package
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
 * Check in a package to the given ePO
 * @version 1
 */
class CheckInPackage extends AASDKHttpServlet implements AWSStateAwareIFace{
    /**
     * POST /PodMgmt/CheckInPackage
     *
     * @param ePOHostName - ePO Host Name, 123EPO
     * @param branch - Branch to check the package into, Current(Optional)
     * POST data = { "name": "DXL", "version": "3.0.0.334", "packageName": "DXL_____1000", "packageVersion": "3.0.0" }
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
        String branch = AASDKService.getStringParam(params, "branch", "Current")
        String productName = AASDKService.getStringParam(params, "name", null)
        String productVersion = AASDKService.getStringParam(params, "version", null)
        String packageName = AASDKService.getStringParam(params, "artifactId", null)
        if (null == packageName) {
            packageName = AASDKService.getStringParam(params, "packageName", null)
        }
        String packageVersion = AASDKService.getStringParam(params, "artifactVersion", null)
        if (null == packageVersion) {
            packageVersion = AASDKService.getStringParam(params, "packageVersion", null)
        }

        if(null == ePOHostName || ePOHostName == "" || null == productName || null == productVersion || null == packageName || null == packageVersion) {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            result = CheckInPackageToEpo(AASDKService.getAASDK(), ePOHostName, branch, productName, productVersion, packageName, packageVersion)
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.CheckInPackageToEpo
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param ePOHostName -
     * @param branch - Current, Eval, Previous
     * @param productName -
     * @param productVersion -
     * @param packageName -
     * @param packageVersion -
     *
     * @return boolean
     */
    static boolean CheckInPackageToEpo(Core aasdk, String ePOHostName, String branch, String productName, String productVersion, String packageName, String packageVersion) {
        AppLayer appLayer = new AppLayer(aasdk)

        String trimmedProductVersion
        ArrayList<String> productVersionTuple = productVersion.tokenize(".")

        if (productVersionTuple.size() > 4) {
            trimmedProductVersion =  productVersionTuple.subList(0,4).join(".")
        } else {
            trimmedProductVersion = productVersion
        }

        String trimmedPackageVersion
        ArrayList<String> packageVersionTuple = packageVersion.tokenize(".")

        if (packageVersionTuple.size() > 3) {
            trimmedPackageVersion = packageVersionTuple.subList(0,3).join(".")
        } else {
            trimmedPackageVersion = packageVersion
        }

        ArrayList<Machine> ePOMachines
        if(aasdk.Config.isMvisionEPO_AWS()) {
            ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        } else {
            ePOMachines = [appLayer.OSLayer.getMachine(ePOHostName)]
        }
        AppLayerItem packageData = aasdk.Config.getPackagesByProductNameAndVersion(productName, trimmedProductVersion, packageName, trimmedPackageVersion)[0]
        Package packageDeployer = appLayer.deployerLoader.GetPackageDeployerForAppLayerItem(packageData, ePOMachines)
        packageDeployer.setForceCheckin(true)

        if (null == packageData) {
            aasdk.Log.Info("Failed to locate package: ${packageName} ${trimmedPackageVersion} for product: ${productName} ${trimmedProductVersion}")
            return false
        }
        aasdk.Log.Info(packageData)
        return packageDeployer.CheckIn(branch)
    }
}
