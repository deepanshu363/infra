package com.mcafee.mis.aasdk.app

import com.mcafee.mis.aasdk.app.environment.Environment
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.extensions.Extension
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.app.appservers.FEServerBase
import groovy.json.JsonSlurper
import com.mcafee.mis.aasdk.common.AASDKHTTPBuilder
import groovyx.net.http.HttpResponseException
import org.apache.http.conn.ConnectTimeoutException

import java.text.SimpleDateFormat

import static groovyx.net.http.ContentType.JSON
import static groovyx.net.http.Method.POST

/**
 * Validate that the POD was deployed correctly
 */

class PodValidator {

    private static Core m_aasdk = null
    private boolean m_bps = false
    private AppLayer m_appLayer = null


    private HashMap<String,String> m_MessagesToReturn =  new HashMap<>()

    private ArrayList<String> m_errorMessages = new ArrayList<String>()

    PodValidator(Core aasdk, AppLayer appLayer) {
        m_aasdk = aasdk
        m_appLayer = appLayer
    }

    ArrayList<String> validate() {

        String timeStamp

        // TODO: check that applications are installed on correct machines

        // Validate AASDK REST API
        if(!validateRestAPI()) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_VALIDATE,"Validating rest API has failed")
        }

        boolean returnValue  = true

        ArrayList<Machine> linuxMachines = m_appLayer.getOSLayer().getMachinesByOSType(Constants.OSTYPE.LINUX)
        ArrayList<Machine> failedMachines = new ArrayList<Machine>()
        //We are executing command here via NRA  to catch cases when we skip provisioning DXL/MAR/TIE/SO appservers
        String[] siemTypeMachines = ["SIEM","SDSM","SAPM","SERC","SELM","SELS","SELMERC","SACE","SETM","SVMETM","SENMELM","SENMELS","SERU","SKID"]
        m_appLayer.getOSLayer().getMachinesByOSType(Constants.OSTYPE.LINUX).each {oneMachine ->
            boolean skipNRACheck = false
            siemTypeMachines.each { siemType ->
                //For some reason the skipNraCheck variable is getting reset to false. Append below if statement with || oneMachine.skipNraCheck once you figure out why.
                if(oneMachine.name.toUpperCase().contains(siemType)){
                    skipNRACheck = true
                }
            }
            //Skip verification via NRA for SOSERVER, SWG, and FEServer roles with full config disabled
            if(oneMachine.name.toUpperCase().contains("EDRSERVER") || oneMachine.name.toUpperCase().contains("SOSERVER") || oneMachine.name.toUpperCase().contains("SWG")
                || (FEServerBase.isFEServerRole(oneMachine.getRole())
                    && FEServerBase.isRoleFullConfigurationDisabled(oneMachine.getRole(), m_aasdk))){
                skipNRACheck = true
            }
            //Skip verification via NRA if specific user parameters are present in Configuration
            if(oneMachine.role.toString().equalsIgnoreCase("TIESERVER")){
                if(null != Config.nullOrValue(Config.getUserParamItem("ConfigureTIE"))) {
                    if(Config.getUserParamItem("ConfigureTIE").toString().toLowerCase() == "false") {
                        m_aasdk.Log.Info("PodValidator(): ConfigureTIE is set to false...")
                        skipNRACheck = true
                    }
                }
            }
            if (skipNRACheck) {
                m_aasdk.Log.Info("Skipping NRA check for ${oneMachine.name}")
            } else {
                m_aasdk.Log.Info("Executing commands via NRA in ${oneMachine.name}")
                String command = "ifconfig"
                AResult result = oneMachine.execute(command, 30, true)
                if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Error("Executing commands via NRA has failed in ${oneMachine.name}")
                    failedMachines.add(oneMachine)
                    returnValue = false
                }
            }
        }

        if(!returnValue){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_VALIDATE,"Executing NRA in Linux Machines has failed" , failedMachines)
        }


        try {
            Environment environmentInstance = new Helper(m_aasdk.Log).getClassForEnvironment(m_aasdk.Config.getPodType()).newInstance(m_aasdk, m_appLayer) as Environment
            String msg = "solution validation has failed, It will be necessary to verify the pod configuration."
            if(!environmentInstance.Validate()) {
                m_aasdk.Log.Warn(m_aasdk.Config.getPodType().toString() + msg)
                timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                m_MessagesToReturn.put(timeStamp, m_aasdk.Config.getPodType().toString() + " " + msg)
            }
        } catch(Exception ignore) {
            m_aasdk.Log.Info("No environment class found for ${m_aasdk.Config.getPodType()}. Skipping environment.Validate()")
        }


        if(m_MessagesToReturn.size() > 0) {
            m_aasdk.Log.Warn("POD Validator failed with the following errors:")
            m_MessagesToReturn.each {
                m_aasdk.Log.Error(" ${it}")
                timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                m_MessagesToReturn.put(timeStamp, it.toString())
                m_appLayer.writePodBuildResultsFile(m_MessagesToReturn)
            }
        }
        // No errors.  Yay!
        return new ArrayList<String>()
    }

    private boolean espIsHere() {
        boolean esp = false
        m_appLayer.getConfig().getAppLayerItems().find() {
            if(it.name.toUpperCase().contains("ESP_INSTALLER".toUpperCase())) {
                esp = true
            }
        }
        return esp
    }

    /* private comparePackagesFromJsonWithPackagesFromEpo(Machine ePO) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePO.getName())
        ArrayList<AppLayerItem> packagesThatShouldBeInePO = new ArrayList<AppLayerItem>()

        ArrayList<AppLayerItem> allPackages = m_aasdk.Config.getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE.PACKAGE)
        allPackages.each {ali ->
            if(m_appLayer.getMachinesForAppLayerItem(ali).size() > 0) {
                packagesThatShouldBeInePO.add(ali)
            }
        }

        packagesThatShouldBeInePO.each {pkgItem ->
            ArrayList<String> epoPackageList = remoteCommands.getPackageListFromEpo(pkgItem.artifactId)
            m_aasdk.Log.Debug("comparing packages for ${pkgItem}")
            m_aasdk.Log.Debug("comparing packages for ${epoPackageList}")
            if(epoPackageList?.isEmpty()) {
                m_errorMessages.add("This ${pkgItem} is missing from ePO")
                m_aasdk.Log.Error("This ${pkgItem} is missing from ePO")
            } else {
                if(pkgItem.skipVersionCheck) {
                    m_aasdk.Log.Warn("Skipping version check for ${pkgItem.artifactId}")
                } else {
                    ArrayList<String> jsonPackageList = getJsonPackageMap(pkgItem)
                    if(!(jsonPackageList) && (packageListCompare(jsonPackageList, epoPackageList))) {
                        m_errorMessages.add("This pkgItem ${pkgItem} has a version mismatch ${jsonPackageList}:${epoPackageList}")
                        m_aasdk.Log.Error("This pkgItem has a version mismatch ${jsonPackageList}:${epoPackageList}")
                    } else {
                        m_aasdk.Log.Info("This pkgItem version succefully matched ${jsonPackageList}:${epoPackageList}")
                    }
                }
            }
        }
    }

    private compareExtensionsFromJsonWithExtensionsFromEpo(Machine epoMachine) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, epoMachine.name)
        m_aasdk.Log.Info("debug epo name is " + epoMachine.name)
        m_aasdk.Log.Info("debug epo role is " + epoMachine.getRole())

        String fullExtensionListFromEpo = remoteCommands.ExtensionList().result
        ArrayList<AppLayerItem> extensionsWeShouldHaveInEpo = m_appLayer.getExtensionsForMachine(epoMachine)

        extensionsWeShouldHaveInEpo.each {oneExtItem ->
            m_aasdk.Log.Info("Getting extension version for ${oneExtItem}")
            String epoExtVersion = remoteCommands.GetExtVersion(oneExtItem.artifactId, fullExtensionListFromEpo)
            if(epoExtVersion != oneExtItem.artifactVersion) {
                String epoBundledExtVersion =  getExtVersionBundledWithEpo(remoteCommands, oneExtItem.artifactId)
                String integerExtensionEpoBundleVersion =  m_appLayer.integerVersionFromVBP(epoBundledExtVersion)
                String jsonExtensionIntegerVersion =   m_appLayer.integerVersionFromVBP(oneExtItem.artifactVersion)
                m_aasdk.Log.Info("epo bundled product version for ${oneExtItem.artifactId} is ${epoBundledExtVersion}")
                m_aasdk.Log.Info("comparing strings " + integerExtensionEpoBundleVersion + ":::::" + jsonExtensionIntegerVersion )
                if(epoBundledExtVersion && epoExtVersion == epoBundledExtVersion && integerExtensionEpoBundleVersion > jsonExtensionIntegerVersion ){
                    m_aasdk.Log.Warn("Extension version installed is one bundled with epo ${oneExtItem.artifactId} ePOBundledVersion:${epoBundledExtVersion} && JsonVersion:$oneExtItem.artifactVersion")
                } else {
                    m_errorMessages.add("Extension version mismatch for ${oneExtItem.artifactId} ePOVersion:${epoExtVersion} && JsonVersion:$oneExtItem.artifactVersion")
                    m_aasdk.Log.Error("Extension version mismatch for ${oneExtItem.artifactId} ePOVersion:${epoExtVersion} && JsonVersion:$oneExtItem.artifactVersion")
                }
            } else {
                m_aasdk.Log.Info("Extension version matched for ${oneExtItem.artifactId} ePOVersion:${epoExtVersion} && JsonVersion:$oneExtItem.artifactVersion")
            }
        }
    }
*/

    private boolean validateRestAPI() {

        boolean returnValue = true
        m_appLayer.getOSLayer().getMachinesByRole(m_appLayer.getEpoListRoleType(false)[0]).each {
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.name)
            if(!getEpoVersionAndCompareWithJson(remoteCommands)) {
                m_aasdk.Log.Error("Validating reported products from rest API versus JSON has failed")
                returnValue = false
            }
        }

        //Validate execute in controller
        ArrayList<Machine> controllerMachines = m_appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        controllerMachines.each {oneMachine ->
            m_aasdk.Log.Info("Executing commands via rest api in ${oneMachine.name}")
            if(!postRestServiceCall(oneMachine.name, "ipconfig.exe")) {
                m_aasdk.Log.Error("Executing commands via rest api has failed in ${oneMachine.name}")
                returnValue = false
            }
        }

        //Validate execute in Windows machines
        m_appLayer.getOSLayer().getMachinesByOSType(Constants.OSTYPE.WINDOWS).each {oneMachine ->
            m_aasdk.Log.Info("Executing commands via rest api in ${oneMachine.name}")
            if(!postRestServiceCall(oneMachine.name, "ipconfig.exe")) {
                m_aasdk.Log.Error("Executing commands via rest api has failed in ${oneMachine.name}")
                returnValue = false
            }
        }

        //Validate execute in Linux Machines
        m_appLayer.getOSLayer().getMachinesByOSType(Constants.OSTYPE.LINUX).each {oneMachine ->
            m_aasdk.Log.Info("Executing commands via rest api in ${oneMachine.name}")
            if(!postRestServiceCall(oneMachine.name, "ifconfig")) {
                m_aasdk.Log.Error("Executing commands via rest api has failed in ${oneMachine.name}")
                returnValue = false
            }
        }

        return returnValue
    }



    private static ArrayList<String> getBuildVersion(ArrayList<String> List) {
        String strVersion
        String strBuild
        ArrayList<String> fullVersion = new ArrayList<String>()

        for(int i = 0; i < List.size(); i = i + 2) {
            //List.each { oneLine ->
            if(List[i + 1].contains("productDetectionProductVersion")) {
                ArrayList<String> extData = List[i + 1].tokenize(":")
                strVersion = extData[1].toString().trim()
            }
            if(List[i].contains("buildNumber")) {
                ArrayList<String> extData = List[i].tokenize(":")
                strBuild = extData[1].toString().trim()
            }

            if(strVersion != null && strBuild != null) {
                if(strBuild.trim() == "" || strBuild.trim() == "null") {
                    fullVersion.add("${strVersion}")
                } else {
                    fullVersion.add("${strVersion}.${strBuild}")
                }
            }
        }
        return fullVersion
    }

    private static ArrayList<String> getBuildVersionFromRestService(String getReportedProductsByHostName) {
        ArrayList<String> restVersion = new ArrayList<>()
        getReportedProductsByHostName.readLines().each {oneLine ->
            ArrayList<String> List = oneLine.split(":")
            if((List.size() >= 2)) {
                restVersion.add(List[0].toString().replaceAll("\"", "").replaceAll(",", "").trim() + ":" + List[1].toString().replaceAll("\"", "").replaceAll(",", "").trim())
            }
        }
        return restVersion
    }

    private boolean getEpoVersionAndCompareWithJson(EPORemoteCommands remoteCommands) {

        boolean failedToMatch = false
        String timeStamp
        //Verify for clients
        ArrayList<Machine> clientMachines = m_appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        //Verify for ePO
        ArrayList<Machine> EPOMachines = m_appLayer.getOSLayer().getMachinesByRole(m_appLayer.getEpoListRoleType(false)[0])
        if(!(EPOMachines.isEmpty())) {
            EPOMachines.each {
                ArrayList<String> epoSplitVBP = new ArrayList<String>()
                ArrayList<AppLayerItem> epoAppItems =  m_appLayer.getAppLayerItemsForMachine(it).findAll{it.name.toUpperCase().contains("EPO")}
                m_aasdk.Log.Info("EPO App items are ${epoAppItems}")
                String epoVersionBuildPackage = null

                Machine epoMachine = it;

                epoAppItems.each{
                    m_aasdk.Log.Info("epo name and version is ${it.name} and ${it.version}")
                    epoVersionBuildPackage = it.version

                    if(null != epoVersionBuildPackage) {
                        epoSplitVBP = epoVersionBuildPackage.tokenize(".")
                    }
                    if(it.name.toUpperCase().equals("EPO") && epoSplitVBP.size() != 5 ||
                            it.name.toUpperCase().equals("EPOCUTOOL") && epoSplitVBP.size() != 4 ) {
                        throw new Exception("Cannot determine ePO version: ${epoVersionBuildPackage}  Split: ${epoSplitVBP.size()}")
                    }

                    // PodInfo/GetReportedProducts query only reports EPO, not ePOCUTool, so only process EPO
                    if (it.name.toUpperCase().equals("EPO")) {
                        String epo_version = epoSplitVBP[0] + "." + epoSplitVBP[1] + "." + epoSplitVBP[2]
                        def getReportedProductsByHostName = restServiceGetReportedProductsByHostName(epoMachine.name.toString())
                        if(null == getReportedProductsByHostName || null == getReportedProductsByHostName.getAt(it.name)) {
                            // sleep for 30 seconds and try again
                            m_aasdk.Log.Warn("Getting ePO version for comparison has failed ${getReportedProductsByHostName} sleeping 60 seconds and trying one more time...")
                            Thread.sleep(60000)
                            getReportedProductsByHostName = restServiceGetReportedProductsByHostName(epoMachine.name.toString())
                        }

                        if(null == getReportedProductsByHostName || getReportedProductsByHostName.getAt(it.name) == null || !getReportedProductsByHostName.getAt(it.name).toString().contains(epo_version)) {
                            m_aasdk.Log.Error("Comparing Product version in  ePO  with JSon have failed ${getReportedProductsByHostName} with JSON ${epo_version}")
                            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                            m_MessagesToReturn.put(timeStamp, "The version in ePO does not match the version specified in the configuration. ")
                            failedToMatch = true
                        }
                    }
                }

            }
        }

        return !failedToMatch
    }

    private static String returnJsonServerVersion(String productName) {
        String jsonServerVersion = null
        m_aasdk.Config.getAppLayerItems().each {oneItem ->

            if(oneItem.getPath().contains("iso") && oneItem.getPath().contains(productName)) {
                String versionPath = oneItem.getPath().tokenize("\\").last()
                //TIEServer_2.0.0.653.x86_64.iso
                jsonServerVersion = versionPath.replace("-", ".").replace("_", ".").replace(productName + ".", "").replace(".x86.64.iso", "")
            }
        }
        return jsonServerVersion

    }

    //Get rest service call
    private static def restServiceGetReportedProductsByHostName(String hostName) {
        try {
            def http = new AASDKHTTPBuilder('http://localhost:7071/')
            String result = null
            http.get(path: '/v1/PodInfo/GetReportedProducts', query: [hostName: hostName])
                    {resp ->
                        result = resp.entity.content.text
                    }
            if (null != result) {
                JsonSlurper jsonSlurper = new JsonSlurper()
                return jsonSlurper.parseText(result)
            }
        }
        catch(HttpResponseException e) {
            if (e instanceof ConnectTimeoutException) {
                m_aasdk.Log.Warn("ConnectTimeoutException PodValidator.restServiceGetReportedProductsByHostName()")
            }
            m_aasdk.Log.Debug("error from rest call ${e.toString()}")
            m_aasdk.Log.Debug("Unexpected response error: ${e.statusCode}")
        }
        return null
    }

    //Post service call
    // TODO: This should return a boolean...
    private String postRestServiceCall(String hostName, String command) {
        m_aasdk.Log.Info("command is ${command} and hostName is ${hostName}")
        boolean executed = false
        // TODO: If the hostName is *not* running, this somehow still returns HTTP 200.  Find out why.
        try {
            new AASDKHTTPBuilder('http://localhost:7071/v1/Remoting/Execute?hostName=' + hostName + '').request(POST, JSON) {
                body = [command: command]
                response.success = {resp ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200) {
                        m_aasdk.Log.Info("POST response status: ${resp.statusLine}")
                        m_aasdk.Log.Info("POST response status: ${resp.statusLine.statusCode}")
                        executed = true
                    } else {
                        m_aasdk.Log.Error("POST response status: ${resp.statusLine}")
                        m_aasdk.Log.Error("POST response status: ${resp.statusLine.statusCode}")
                        executed = false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode}")
        } catch(ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException PodValidator.postRestServiceCall()")
            m_aasdk.Log.Debug(ex)
        }

        return executed
    }



}







