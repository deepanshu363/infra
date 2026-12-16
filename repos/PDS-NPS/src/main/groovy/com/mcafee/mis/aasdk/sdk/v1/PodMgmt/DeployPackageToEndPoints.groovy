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
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Deploy a package from a given ePO to a list of endpoints, will default to all endpoints associated with the given ePO
 * @version 1
 */
class DeployPackageToEndPoints extends AASDKHttpServlet {
    /**
     * POST /PodMgmt/DeployPackageToEndPoints
     *
     * @param ePOHostName - ePO Host Name, 123EPO
     * @param branch - Branch to check the package into, Current(Optional)
     * @param timeout - Number of seconds to wait for the point product to report its install/upgrade status, defaults to 600 seconds (Optional)
     * @param retries -(Deprecated parameter) Number of retries for the client task run to succeed, defaults to 3 retries
     * POST data = { "taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "DXL", "version": "3.0.0.334", "packageName": "DXL_____1000", "packageVersion": "3.0.0" }
     * or POST data = { "taskName": "MY TASK NAME", "machines": ["935W7X64", "935W7X32"], "name": "EPSetup_Full", "version": "10.7.0.302.3", "packageName": "ENS_____1070", "packageVersion": "10.7.0", "cmdLineArgs": "MODULES=\"atp,fw,wc\""}
     *  "taskName": is optional DEAFULTS to auto generated string "AASDK Deploy PRODUCTNAME VERSION ATTRIBUTES"
     *  "machines": is optional DEFAULTS to all clients
     *  "cmdLineArgs": is optional DEFAULTS to "". Passed to the command line field during the creation of the product deployment client task.
     * @return boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        boolean result = false

        Map params = AASDKService.getParamsAndRequestBody(req)
        String ePOHostName = AASDKService.getStringParam(params, "ePOHostName", null)
        String branch = AASDKService.getStringParam(params, "branch", "Current")
        int timeout = AASDKService.getIntegerParam(params, "timeout", 600)
        int retries = AASDKService.getIntegerParam(params, "retries", 3)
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

        String cmdLineArgs = AASDKService.getStringParam(params, "cmdLineArgs", null)
        Map<String, String> deployPackageActions = new HashMap<>()
        deployPackageActions.put("retries", String.valueOf(retries))
        if(cmdLineArgs != null) {
            deployPackageActions.put("cmdLineArgs", cmdLineArgs)
        }

        if(null == ePOHostName || ePOHostName == "" || null == productName || null == productVersion || null == packageName || null == packageVersion) {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            result = DeployPackage(AASDKService.getAASDK(), machines, ePOHostName, branch, productName, productVersion, packageName, packageVersion, taskName, timeout, deployPackageActions)
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.DeployPackage
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param machines -
     * @param ePOHostName -
     * @param branch - Current, Eval, Previous
     * @param productName -
     * @param productVersion -
     * @param packageName -
     * @param packageVersion -
     * @param timeout -
     * @param deployProductActions -
     *
     * @return boolean
     */
    static boolean DeployPackage(Core aasdk, ArrayList<String> machines, String ePOHostName, String branch, String productName, String productVersion, String packageName, String packageVersion, String taskName = null, int timeout, Map<String, String> deployProductActions) {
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

        ArrayList<Machine> ePOMachines
        if(aasdk.Config.isMvisionEPO_AWS()) {
            ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        } else {
            ePOMachines = [appLayer.OSLayer.getMachine(ePOHostName)]
        }
        ArrayList<AppLayerItem> packageDatas = aasdk.Config.getPackagesByProductNameAndVersion(productName, trimmedProductVersion, packageName, trimmedPackageVersion)

        if (packageDatas.size() == 0) {
            aasdk.Log.Error("Unable to find the requested package")
            return false
        }
        Package packageDeployer = appLayer.deployerLoader.GetPackageDeployerForAppLayerItem(packageDatas.get(0), ePOMachines)
        //removing this option add below since it appears to have only been used in deployToEndPointsOnCloud() but is no longer used there.
        //packageDatas.get(0).options.add("SINGLE_DEPLOYMENT")
        packageDeployer.setForceCheckin(true)

        aasdk.Log.Info(packageDatas.get(0))
        if (null == machines) {
            machinesToDeploy = AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        } else {
            machinesToDeploy = AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT).findAll { machines.contains(it.name) }
        }

        if(machinesToDeploy == null || machinesToDeploy.size() == 0){
            aasdk.Log.Error("no machines provided to deploy to or clients assigned in json")
            return false
        }

        //TODO - MODIFY THIS TO ALLOW USER TO USE CURRENT OR PROVIDED BRANCH FROM JSON POST.   CURRENTLY THE AGENT DEPLOYMENT URL
        //TODO - ONLY ALLOWS THREE MA'S, SO THE CHANGE WOULD NEED TO OCCURR IN THAT CODE
        if(packageName == "EPOAGENT3000") {
            aasdk.Log.Info("Checking if we have more than 3 packages for MA in the JSON")
            String branchFound = aasdk.getConfig().findPackageBranchByProductCodeAndVersionBuild(packageName, productVersion)
            if(null == branchFound) {
                aasdk.Log.Error("More than three ${packageName} in JSON")
                return false
            }
        }

        if (!packageDeployer.CheckIn(branch)) {
            aasdk.Log.Error("Failed to check in the package")
            return false
        }

        return packageDeployer.Deploy(machinesToDeploy, taskName, Constants.secondsToMilliseonds(timeout), deployProductActions)
    }
}
