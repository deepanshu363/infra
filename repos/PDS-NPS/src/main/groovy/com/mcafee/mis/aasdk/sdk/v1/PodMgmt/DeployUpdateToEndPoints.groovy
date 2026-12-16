package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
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
 * Deploy a package update or hotfix from a given ePO to a list of endpoints, will default to all endpoints associated with the given ePO
 * @version 1
 */
class DeployUpdateToEndPoints extends AASDKHttpServlet implements AWSStateAwareIFace{
    /**
     * POST /PodMgmt/DeployUpdateToEndPoints
     *
     * @param ePOHostName - ePO Host Name, 123EPO
     * @param branch - Branch to check the update into, Current(Optional)
     * POST data = { "taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "DXL", "version": "3.0.0.334", "packageName": "DXL_____1000", "packageVersion": "3.0.0" }
     *  "taskName": is optional DEAFULTS to auto generated string "AASDK Deploy PRODUCTNAME VERSION ATTRIBUTES"
     *  "machines": is optional DEFAULTS to all clients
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
        String taskName = AASDKService.getStringParam(params, "taskName", null)
        ArrayList<String> machines = AASDKService.getStringListParam(params, "machines", null)

        if(null == ePOHostName || ePOHostName == "" || null == productName || null == productVersion || null == packageName || null == packageVersion) {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            result = UpgradePackage(AASDKService.getAASDK(), machines, ePOHostName, branch, productName, productVersion, packageName, packageVersion, taskName)
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.UpgradePackage
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param machines -
     * @param ePOHostName -
     * @param branch - Current, Eval, Previous
     * @param productName -
     * @param productVersion -
     * @param packageName -
     * @param packageVersion -
     *
     * @return boolean
     */
    static boolean UpgradePackage(Core aasdk, ArrayList<String> machines, String ePOHostName, String branch, String productName, String productVersion, String packageName, String packageVersion, String taskName = null) {
        AppLayer appLayer = new AppLayer(aasdk)
        ArrayList<Machine> machinesToDeploy

        String trimmedProductVersion
        ArrayList<String> productVersionTuple = productVersion.tokenize(".")

        if (productVersionTuple.size() > 4) {
            trimmedProductVersion = productVersionTuple.subList(0,4).join(".")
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

        Machine ePOMachine = appLayer.OSLayer.getMachine(ePOHostName)
        if (null == machines) {
            machinesToDeploy = AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        } else {
            machinesToDeploy = AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT).findAll { machines.contains(it.name) }
        }
        AppLayerItem packageData = aasdk.Config.getPackagesByProductNameAndVersion(productName, trimmedProductVersion, packageName, trimmedPackageVersion)[0]

        Package packageDeployer = new Package(aasdk, appLayer, packageData, machinesToDeploy, false)
        if (!packageDeployer.CheckIn(branch)) {
            aasdk.Log.Error("Failed to check in the package")
            return false
        }

        return appLayer.productUpdate(packageData.artifactId, machinesToDeploy.collect{ it.name }.join(","), taskName)
    }
}
