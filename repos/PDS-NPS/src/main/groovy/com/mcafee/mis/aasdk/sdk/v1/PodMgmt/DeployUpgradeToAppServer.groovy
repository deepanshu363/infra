package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.appservers.AppServer
import com.mcafee.mis.aasdk.app.extensions.Extension
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse
import javax.servlet.http.HttpSession

//import javax.servlet.AsyncContext

/**
 * Deploy upgrade to AppServer appliances (MAR/DXL/TIE/ATD)
 * @version 1
 */
class DeployUpgradeToAppServer extends AASDKHttpServlet {
    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.UpgradeAppLayer <br />
     * POST Request <br /><br />
     * @param ePOHostName  <br />
     *  example:  http://9zzctrl.cda.bea.lab:7071/v1/PodMgmt/DeployUpgradeToAppServer?ePOHostName=9ZZepo <br />
     *
     * @Body
     * branch (optional) <br />
     * servers <br />
     * productName <br />
     * productVersion <br />
     * extensions  (optional - does not apply for ATD upgrades) <br />
     * packages (does not apply for ATD upgrades) <br /><br />
     *
     * DXL Example:   {"servers":["XXXDXL"], "productName":"DXL","productVersion":"4.1.0.180",, "branch": "Current", "extensions":  ["DXLBrokerMgmt", "DXLClient", "DXLClientMgmt" ], "packages": ["DXLPLAT_1000", "DXLBROKR1000" ]}<br />
     * JTI_Server Example:  {"servers":["XXXTIE"], "productName": "JTI_Server","productVersion":"2.2.0.207", "branch": "Current", "extensions":  ["TIEServerMgmt"], "packages": ["TIEPLAT_1000","TIESVR__1000"  ]}<br />
     * TDM_Server Example:  {"servers":["XXXTDM"], "productName": "TDM_Server","productVersion":"2.3.0.314", "branch": "Current", "extensions":  ["TIEServerMgmt"], "packages": ["TIEPLAT_1000","TIESVR__1000"  ]}<br />
     * Perinola Example:  {"servers":["XXXMAR"], "productName": "Perinola_Update","productVersion":"2.3.0.176", "branch": "Current", "extensions":  ["mar-client","mar-server","mar-license","mar-ui"], "packages": ["MARPLAT_1000","MARSERV1000"  ]}<br />
     * ATD Minor upgrade Example:   {"servers":["XXXATDServer"], "productName":"ATD_Upgrade","productVersion":"4.6.2.7", "application": "ATD_System" }<br /><br />
     * ATD Major upgrade Example:   {"servers":["XXXATDServer"], "productName":"ATD_Install","productVersion":"4.6.0.21", "application": "ATD_Migration" }<br /><br />
     *
     * @return String<br />
     * @return 200 400(Bad Parameters)<br />
     *
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        String result = null

        Map params = AASDKService.getParamsAndRequestBody(req)
        String ePOHostName = AASDKService.getStringParam(params, "ePOHostName", null)
        String branch = AASDKService.getStringParam(params, "branch", "Current")
        String productName = AASDKService.getStringParam(params, "productName", null)
        String productVersion = AASDKService.getStringParam(params, "productVersion", null)
        String application = AASDKService.getStringParam(params, "application", null)
        ArrayList<String> servers = AASDKService.getStringListParam(params, "servers", null)
        ArrayList<String> extensions = AASDKService.getStringListParam(params, "extensions", null)
        ArrayList<String> packages = AASDKService.getStringListParam(params, "packages", null)

        /*HttpSession sessionObj = req.getSession(true)
        int x = sessionObj.getMaxInactiveInterval()
        */

        if((null == productName || null == productVersion) ) {
            result = "productName and productVersion are required properties"
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            result = upgradeAppServer(AASDKService.getAASDK(), ePOHostName, branch,  servers, productName.toUpperCase(), productVersion, extensions, packages, application)
        }

        resp.setContentType("text/plain")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }


    static String upgradeAppServer(Core aasdk, String ePOHostName, String branch,  ArrayList<String> servers = null,  String productName, String productVersion, ArrayList<String> extensions, ArrayList<String> packages, String application) {

        AppLayer appLayer = new AppLayer(aasdk)
        ArrayList<Machine> serversToDeploy = new ArrayList<Machine>()
        ArrayList<Constants.ROLE_TYPE> roles = new ArrayList<Constants.ROLE_TYPE>()
        Machine ePOMachine;
        if(ePOHostName == null){
            ePOMachine = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)[0]
            ePOHostName = ePOMachine.name.toUpperCase()
        } else {
            ePOMachine = appLayer.OSLayer.getMachine(ePOHostName)
        }
        String ret = ""

        if(productName == "PERINOLA_UPDATE") {
            roles.add(Constants.ROLE_TYPE.MARSERVER)
            roles.add(Constants.ROLE_TYPE.TDMSERVER)
        } else if(productName == "DXL" || productName == "DXL_CLIENT" || productName == "DXL_BROKER") {
            roles.add(Constants.ROLE_TYPE.DXLBROKER)
            roles.add(Constants.ROLE_TYPE.TDMSERVER)
        } else if(productName == "TIE_SERVER" || productName == "JTI_SERVER" || productName == "TDM_SERVER") {
            roles.add(Constants.ROLE_TYPE.TIESERVER)
            roles.add(Constants.ROLE_TYPE.TDMSERVER)
        } else if(productName == "ATD" || productName == "ATDSERVER" || "ATD_UPGRADE" || "ATD_INSTALL" ) {
            roles.add(Constants.ROLE_TYPE.ATDSERVER)
        } else {
            aasdk.Log.Warn("Unable to upgrade AppLayer for ${productName}")
            return "Unable to upgrade AppLayer for ${productName}"
        }

        aasdk.Log.Info("Attempting to upgrade ${productName} to version ${productVersion}.")
        if(null == servers) {
            roles.each {
                ArrayList<Machine> mach = AASDKService.getOSLayer().getMachinesByRole(it)
                if(mach != null) {
                    serversToDeploy.addAll(mach)
                }
            }
        } else {
            roles.each { role ->
                ArrayList<Machine> mach = AASDKService.getOSLayer().getMachinesByRole(role).findAll { servers.contains(it.name.toUpperCase())}
                if(mach != null) {
                    serversToDeploy.addAll(mach)
                }
            }
        }

        aasdk.Log.Trace("Servers to deploy upgrade package to ${serversToDeploy}")
        if(serversToDeploy == null || serversToDeploy.size() == 0){
            ret = "Unable to locate a server in the list of servers provided ${servers} of role type ${roles}"
            aasdk.Log.Error(ret)
            return ret
        }

        if(!roles.contains(Constants.ROLE_TYPE.ATDSERVER)) {
            if(extensions != null && extensions.size() > 0) {
                ret = checkInExtensions(aasdk, productName, extensions, productVersion, ePOMachine)
                if(!ret.isEmpty()){
                    return ret
                }
            }

            if(packages != null && packages.size() > 0) {
                ret = installPackagesToEndPoints(aasdk, productName, packages, productVersion, ePOHostName, branch, serversToDeploy, "${productName}_Upgrade")
                if(!ret.isEmpty()) {
                    return ret
                }
            }
        } else {
            //upgrading an ATD
            ArrayList<AppLayerItem> upgradeArtifact = new ArrayList<AppLayerItem>()
            ArrayList<AppLayerItem> items = aasdk.Config.getAppLayerItemsByDeploymentTypeAndName(Constants.DEPLOYMENT_TYPE.APPLICATION, productName)
            items.each {
                if(( it.artifactId == application) && (it.version == productVersion )) {
                    upgradeArtifact.add(it)
                }
            }

            if((upgradeArtifact.size() > 0) && (serversToDeploy.size() > 0)) {
                AppServer theInstance = new Helper(aasdk.Log).getClassForAppServer(roles[0].appServer.toString()).newInstance(aasdk, appLayer, serversToDeploy, upgradeArtifact[0], false) as AppServer
                if(!theInstance.doUpgrade(upgradeArtifact[0])){
                    ret = "failed to upgrade ATD server"
                    aasdk.Log.Error(ret)
                    return ret
                }
            } else {
                ret = "Unable to upgrade AppServer.  Artifact or Server not found"
                aasdk.Log.Error(ret)
                return ret
            }
        }
    return "${productName} was sucessfully upgraded."
    }


    static String checkInExtensions(Core aasdk, String productName, ArrayList<String> extensions, String productVersion, Machine  ePOMachine ) {
        String ret = ""
        AppLayer appLayer = new AppLayer(aasdk)
        ArrayList<AppLayerItem> upgradeExtensions = new ArrayList<AppLayerItem>()

        try {
            extensions.each {  extName ->
                upgradeExtensions.addAll(aasdk.Config.getAppLayerItemsByDeploymentTypeAndExtensionName(Constants.DEPLOYMENT_TYPE.EXTENSION, extName).findAll {
                    it.version == productVersion
                })
            }

            if(upgradeExtensions.size() == 0) {
                aasdk.Log.Error("${productName} product version ${productVersion} does not contain the necessary extension artifacts to perform an upgrade")
                throw new Exception("${productName} product version ${productVersion} does not contain the necessary extension artifacts to perform an upgrade")
            }

           extensions.each {extName ->
                aasdk.Log.Info("Checking in extension ${extName}")
                AppLayerItem extensionData = upgradeExtensions.findAll {
                   it.artifactId.toString().toLowerCase() == extName.toLowerCase() &&
                   it.version == productVersion
                }[0]
                if(extensionData == null) {
                    aasdk.Log.Error("Uable to locate extension ${extName} for version ${productVersion}")
                    throw new Exception("Uable to locate extension ${extName} for version ${productVersion}")
                } else {
                    aasdk.Log.Info("We were able to locate extension ${extName} for version ${productVersion}")
                }
                Extension extension = appLayer.getExtensionDeployerForAppLayerItem(extensionData, [ePOMachine])
                if(!extension.CheckIn()) {
                    aasdk.Log.Error("Check in of ${extName} failed.")
                    throw new Exception("Check in of ${extName} failed.")
                }
            }
        } catch(Exception e) {
                aasdk.Log.Error("Exception in checkInExtensions();  Exception ${e.message}")
                ret = "Exception in checkInExtensions();  Exception ${e.message}"
        }
        return ret
    }


    static String installPackagesToEndPoints(Core aasdk,String productName, ArrayList<String> packages,  String productVersion, String  ePOHostName, String branch, ArrayList<Machine> serversToDeploy, String taskName  ){

        String ret = ""
        int timeout = 600
        AppLayer appLayer = new AppLayer(aasdk)
        ArrayList<AppLayerItem> upgradePackages = new ArrayList<AppLayerItem>()
        aasdk.Log.Info("Beginning ${productName} package installs into ePO.")

        try {
            upgradePackages.addAll(aasdk.Config.getAppLayerItemsByDeploymentTypeAndName(Constants.DEPLOYMENT_TYPE.PACKAGE, productName).findAll {it.version == productVersion})

            if(upgradePackages.size() == 0) {
                aasdk.Log.Error("${productName} product version ${productVersion} does not contain the necessary package artifacts to perform an upgrade")
                return  "${productName} product version ${productVersion} does not contain the necessary package artifacts to perform an upgrade"
            }

            ArrayList<Machine> ePOMachines = [appLayer.OSLayer.getMachine(ePOHostName)]

            packages.each {packageItem ->
                AppLayerItem packageData = upgradePackages.find {it.artifactId.toUpperCase() == packageItem.toUpperCase()}
                if(packageData == null){
                    ret = "unable to find package ${packageItem}"
                    aasdk.Log.Error(ret)
                    throw new Exception(ret)
                }

                Package packageDeployer = appLayer.deployerLoader.GetPackageDeployerForAppLayerItem(packageData, ePOMachines)
                packageDeployer.setForceCheckin(true)

                if(!packageDeployer.CheckIn(branch)) {
                    ret =  "Package ${packageData} failed to install"
                    aasdk.Log.Error(ret)
                    throw new Exception(ret)
                }

                if(!packageDeployer.Deploy(serversToDeploy, "${taskName}_${packageData.artifactId}", Constants.secondsToMilliseonds(timeout))) {
                    ret = "Unable to deploy package ${packageData.artifactId}"
                    aasdk.Log.Error(ret)
                    throw new Exception(ret)
                }
            }

            //platform upgrades require a reboot for the new Kernel
             serversToDeploy.each {
                 !it.rebootAndWaitForNra(120)
             }
        } catch(Exception e) {
            aasdk.Log.Error("Exception in installPackagesToEndPoints();  Exception ${e.message}")
            ret =  "Exception in installPackagesToEndPoints();  Exception ${e.message}"
        }
        return ret
    }

}
