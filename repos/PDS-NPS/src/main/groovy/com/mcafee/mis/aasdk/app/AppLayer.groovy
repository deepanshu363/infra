package com.mcafee.mis.aasdk.app

import com.mcafee.mis.aasdk.app.applications.Application
import com.mcafee.mis.aasdk.app.applications.EPO
import com.mcafee.mis.aasdk.app.appservers.AppServer
import com.mcafee.mis.aasdk.app.appservers.FEServerBase
import com.mcafee.mis.aasdk.app.backendservices.BackendService
import com.mcafee.mis.aasdk.app.deployer.Deployer
import com.mcafee.mis.aasdk.app.deployer.DeployerLoader
import com.mcafee.mis.aasdk.app.environment.Environment
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.extensions.Extension
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.common.database.MicrosoftSQL
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKInstaller
import groovy.json.JsonOutput
import groovy.io.FileType
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils
import org.apache.commons.io.FileUtils
import org.apache.http.conn.ConnectTimeoutException

import javax.net.ssl.HttpsURLConnection

/**
 * State machine for deploying the AppLayer for a CDA Interop Pod
 */
class AppLayer {
    private OSLayer m_osLayer = null
    private static Core m_aasdk = null
    private boolean m_limitToControllerOnly = false
    private boolean m_bps
    private boolean m_failEarly
    private boolean m_downloadItems
    private boolean m_nraCheckAfterAppItemDeploy

    DeploymentTimings deploymentTimings
    XUnitLogger xUnitLogger
    private boolean m_postResults
    DeployerLoader deployerLoader = null
    AppLayerHelper appLayerHelper = null

    AppLayer(Core aasdk, boolean failEarly = true, boolean postResults = false, boolean downloadItems = true) {
        m_aasdk = aasdk
        m_bps = false
        m_failEarly = failEarly
        m_downloadItems = downloadItems
        this.m_osLayer = new OSLayer(m_aasdk)
        m_postResults = postResults
        xUnitLogger = new XUnitLogger(m_aasdk.Config.getLogDirectory())
        deploymentTimings = new DeploymentTimings()
        deployerLoader = new DeployerLoader(m_aasdk, this, m_bps)
        appLayerHelper = new AppLayerHelper(m_aasdk, m_osLayer, m_limitToControllerOnly, m_bps)
        m_nraCheckAfterAppItemDeploy = m_aasdk.Config.getNRACheckAfterProductDeploy()

        String adDomain = m_aasdk.Config.getUserParamItem("activeDirectoryDomain")
        if (adDomain) {
            m_aasdk.Log.Info("Found activeDirectoryDomain user parameter.  Setting AD domain to ${adDomain}")
            Config.setActiveDirectoryDomainName(adDomain)
        }
    }

    void finalize() throws Throwable {
        if (this.m_osLayer != null) {
            this.m_osLayer.finalize()
        }
    }

    OSLayer getOSLayer() {
        return this.m_osLayer
    }

    private ArrayList<Deployer> getBackEndServiceAndAppServerDeployers(ArrayList<AppLayerItem> appLayerItems) {
        ArrayList<Deployer> deployers = new ArrayList<Deployer>()

        appLayerItems.each { appLayerItem ->
            if (appLayerItem.deploymentType == Constants.DEPLOYMENT_TYPE.APPSERVER) {
                deployers.add(getAppServerForAppLayerItem(appLayerItem))
            } else if (appLayerItem.deploymentType == Constants.DEPLOYMENT_TYPE.BACKENDSERVICE) {
                deployers.add(getBackEndServiceForAppLayerItem(appLayerItem))
            }
        }

        return deployers
    }

    private AppServer getAppServerForAppLayerItem(AppLayerItem appLayerItem) {
        try {
            Object theInstance = new Helper(m_aasdk.Log).getClassForAppServer(appLayerItem.artifactId).newInstance(m_aasdk, this, null, appLayerItem, m_bps)
            m_aasdk.Log.Info("Overriding AppServer Installer: ${appLayerItem.artifactId}")
            return theInstance as AppServer
        } catch(Exception ex) {
            m_aasdk.Log.Trace(ex.message)
            return new AppServer(m_aasdk, this, null, appLayerItem, m_bps)
        }
    }

    private BackendService getBackEndServiceForAppLayerItem(AppLayerItem appLayerItem) {
        try {
            Object theInstance = new Helper(m_aasdk.Log).getClassForBackendService(appLayerItem.artifactId).newInstance(m_aasdk, this, appLayerItem, null, m_bps)
            m_aasdk.Log.Info("Overriding AppServer Installer: ${appLayerItem.artifactId}")
            return theInstance as BackendService
        } catch(Exception ex) {
            m_aasdk.Log.Trace(ex.message)
            return new BackendService(m_aasdk, this, appLayerItem, null, m_bps)
        }
    }

    boolean groupDeployToEndpointsOnPrem(ArrayList<AppLayerItem> appLayerItems) {

        ArrayList<Machine> machines = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        boolean overAllResult = true
        machines.each {oneClient ->
            // create deployment task per machine
            EPORemoteCommands remoteCommands

            ArrayList<AppLayerItem> appLayerItemsForMachine = getAppLayerItemsForMachine(oneClient)
            ArrayList<AppLayerItem> appLayerItemsToDeploy = new ArrayList<AppLayerItem>()
            ArrayList<AppLayerItem> MAappLayerItems = new ArrayList<AppLayerItem>()
            appLayerItemsForMachine.each {oneAppLayerItem ->
                if(oneAppLayerItem.deploymentType == Constants.DEPLOYMENT_TYPE.PACKAGE) {
                    if(oneAppLayerItem.artifactId.contains("EPOAGENT3000") || (oneAppLayerItem.artifactId.contains("EPOAGENT3700LYNX")) || (oneAppLayerItem.artifactId.contains("EPOAGENT9000LYNX")) || (oneAppLayerItem.artifactId.contains("EPOAGENT9000")) || (oneAppLayerItem.artifactId.contains("EPOAGENT3700MACX")) || (oneAppLayerItem.artifactId.contains("EPOAGENT4600MLOS"))) {
                        MAappLayerItems.add(oneAppLayerItem)
                    } else {
                        appLayerItemsToDeploy.add(oneAppLayerItem)
                    }
                }
            }

            //Deploy MA first
            MAappLayerItems.each {MAappItem ->
                ArrayList<Machine> ePOmachines = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
                m_aasdk.Log.Info("starting MA deployment on ${oneClient.name} for applayer item ${MAappItem}")
                //ArrayList<Machine> targetMachines = getMachinesForAppLayerItem(MAappItem)
                ArrayList<Machine> targetMachines = new ArrayList<Machine>()
                targetMachines.add(oneClient)
                if(!deployerLoader.GetPackageDeployerForAppLayerItem(MAappItem, ePOmachines).Deploy(targetMachines, MAappItem.generateDeployTaskName())) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "Deploying MA to endpoint ${oneClient.name} didn't work as expected")
                }
            }

            // start timing
            deploymentTimings.startTiming(Constants.TIMING_TYPE.PACKAGE_DEPLOYMENT, "group")

            //Deploy all other products to endpoints
            Map<String, Map> productCodesAndActions = [:]
            remoteCommands = new EPORemoteCommands(m_aasdk, this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].getName())

            appLayerItemsToDeploy.each {appLayerItem ->
                Map argsToMatch = [:]
                argsToMatch.put("productID", appLayerItem.artifactId)
                argsToMatch.put("productDetectionProductVersion", appLayerItem.artifactVersion)
                String branch = remoteCommands.getMasterRepoKeyFromProductCodeAndParameters(appLayerItem.artifactId, argsToMatch, "packageBranch")
                if(branch == null) {
                    m_aasdk.Log.Error("getting branch for ${appLayerItem.artifactId} is ${branch}")
                    overAllResult = false
                } else {
                    productCodesAndActions.put(appLayerItem.artifactId, ["branch": branch, "install": true])
                }
            }

            if(!appLayerItemsToDeploy.isEmpty()) {
                //create client tasks in ePO
                if(!productInstallOrUpgrade(productCodesAndActions, oneClient.name, oneClient.name)) {
                    m_aasdk.Log.Error("Failed to deploy all requested packages to end point ${oneClient.name}")
                    overAllResult = false
                } else {
                    remoteCommands.WakeUpAgent(oneClient.getName(), 3)
                    ArrayList<Tuple> failedAppLayerItems = validateAppStackItems(appLayerItemsForMachine, oneClient)
                    if(failedAppLayerItems.isEmpty()){
                        m_aasdk.Log.Info("Succesfully deployed  all requested packages to end point ${oneClient.name}")
                    } else {
                        m_aasdk.Log.Error("Failed to validate all requested packages are deployed to end point ${oneClient.name}")
                        overAllResult = false
                    }
                }
            }
        }

        // stop timing for group deploy
        deploymentTimings.stopTiming(Constants.TIMING_TYPE.PACKAGE_DEPLOYMENT, "group")

        return overAllResult
    }

    boolean deployToEndpoints(AppLayerItem appLayerItem, ArrayList<Machine> machinesToDeploy, String taskName) {
        if( m_aasdk.Config.isMvisionEPO_AWS()){
            if(!deployToEndPointsOnCloud(appLayerItem, machinesToDeploy, taskName, true)) {
                m_aasdk.Log.Error("deploying ${appLayerItem} to AWS failed")
                return false
            }
            return true
        } else {
            ArrayList<Machine> ePOmachines = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
            ArrayList<Machine> targetMachines = appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
            return deployerLoader.GetPackageDeployerForAppLayerItem(appLayerItem, ePOmachines).Deploy(targetMachines, appLayerItem.generateDeployTaskName())
        }
    }

    boolean deployAppStack() {

        ArrayList<AppLayerItem> appLayerItems = m_aasdk.Config.getAppLayerItems()
        ArrayList<AppLayerItem> toActuallyDeploy = new ArrayList<AppLayerItem>()
        appLayerItems.each {
            m_aasdk.Log.Trace("We are adding this ALI to the list of things to deploy: ${it.name}")
            toActuallyDeploy.add(it)
        }

        // allow user to define if SUVP should be deployed first before other products by using user param
        boolean forceFirstSuvp = Boolean.parseBoolean(m_aasdk.Config.getUserParamItem("ForceFirstSUVP"))
        if(forceFirstSuvp){
            m_aasdk.Log.Trace("found user parameter flag 'ForceFirstSUVP' set to true, so will move SUVP to be deployed first.")
            AppLayerItem suvpAli = toActuallyDeploy.find {it.artifactId == "SUVP"}
            if(suvpAli){
                toActuallyDeploy.removeAll { it.artifactId == "SUVP"}
                toActuallyDeploy.add(0, suvpAli)
            }
        }

        boolean result = deployAppStackByItems(toActuallyDeploy)
        if (result) {
            if((this.config.getPodType() != Constants.POD_TYPE.CDA_ON_CDA) && (getConfig().getPodType() != Constants.POD_TYPE.MVISION_EPO_AWS)) {
                // set MA wakeup to 60 minutes for all onPrem ePO's
                if(m_aasdk.Config.isOnPrem()) {
                    this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).each {
                        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.name)
                        remoteCommands.setMAAsciInterval(60)
                        //Not needed since we are not disabling MA P2P policy
                       // remoteCommands.enableOrDisablePeerToPeerCommunication("CDADefault",false )
                        // TODO: get clients for the above ePO
                        this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT).each {
                            it.cmdAgentCheckPolicies()
                            it.cmdAgentEnforcePolicies()
                        }
                    }
                }

                if(this.config.getPerfectPodRequested()){
                    if(!validateAppStack()) {
                        m_aasdk.Log.Error("validating appstack failed")
                        result = false
                    }
                }else{
                    m_aasdk.Log.Info("Skipping validation because Perfect POD wasn't requested")
                }
            }

            try {
                Environment environmentInstance = new Helper(m_aasdk.Log).getClassForEnvironment(m_aasdk.Config.getPodType()).newInstance(m_aasdk, this) as Environment
                environmentInstance.Configure()
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Failed to configure Environment ${m_aasdk.Config.getPodType()}")
                m_aasdk.Log.Trace(ex.message)
            }
        }

        return result
    }

    static boolean cleanOldAASDK(String aasdkDir) {
        boolean toRet = true
        File aasdkPath = new File(aasdkDir)
        m_aasdk.Log.Info("Cleaning AASDK directory: ${aasdkDir}")

        try {
            if(aasdkPath.exists()) {
                m_aasdk.Log.Debug("Deleting all the files and directories under ${aasdkDir}")
                boolean deleteResult
                aasdkPath.listFiles().each {file ->
                    m_aasdk.Log.Debug("Deleting: ${file.getAbsolutePath()}")
                    if(file.isDirectory()) {
                        deleteResult = file.deleteDir()
                    } else {
                        deleteResult = file.delete()
                    }
                    if(!deleteResult) {
                        m_aasdk.Log.Warn("Unable to delete ${file.getAbsolutePath()}")
                        toRet = false
                    }
                }
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("cleanOldAASDK(): ${ex.message}")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "Unable to clean up directory: ${aasdkPath.getPath()}")
        }
        return toRet
    }

    public static File getLastModified(String directoryFilePath)
    {
        File directory = new File(directoryFilePath)
        File[] files = directory.listFiles()
        long lastModifiedTime = Long.MIN_VALUE
        File chosenFile = null
        if (files != null)
        {
            for (File file : files)
            {
                if (file.lastModified() > lastModifiedTime)
                {
                    chosenFile = file
                    lastModifiedTime = file.lastModified()
                }
            }
        }
        return chosenFile
    }

    String downloadAASDKServicePackage() {
        String zipFile = ""
        // determine directory
        AppLayerItem aasdkItem = m_aasdk.Config.getAppLayerItemsByName("AASDKbld").get(0)
        if (null == aasdkItem) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "Unable to find AASDK in the software list.")
            return zipFile
        }

        int loops = 0
        String jmaPath = System.getProperty("user.dir")
        m_aasdk.Log.Info("jmaPath: ${jmaPath}")
        while(new File(jmaPath).getCanonicalPath().contains("AASDK") && loops <= 5) {
            jmaPath = new File(jmaPath + "\\..\\").getCanonicalPath()
            loops++
            m_aasdk.Log.Info("loops: ${loops} jmaAASDKPath: ${jmaPath}")
        }

        m_aasdk.Log.Info("jmaPath here is ${jmaPath}")
        String aasdkDir = new File(m_aasdk.Config.joinPaths(jmaPath, "AASDK"))

        // Only clean the AASDK dir if we're non-dev. Otherwise, we may nuke 'AASDK-' named things on peoples dev boxes. Haha.
        if(!m_aasdk.Config.isDev()) {
            // TODO: Remove clean up for C:\Automation\JMA0x\AASDK directory with 2.3 Update 12, we don't copy builds there to create the AASDK package anymore and the directory would be cleaned up by then.
            if(!cleanOldAASDK(aasdkDir)) {
                m_aasdk.Log.Error("We encountered some type of error cleaning: ${aasdkDir}")
            }
        }

        //Run the fatZip task right before running the jobBuildController task from your dev box, so it gets picked up n pushed to the CTRL.
        if(m_aasdk.Config.isDev()) {
            String aasdkZipFolder = m_aasdk.Helper.joinPaths(System.getProperty("user.dir"), "build", "fatZip")
            File asdf = getLastModified(aasdkZipFolder)
            if(asdf != null && asdf.getName().startsWith("AASDK") && asdf.getName().endsWith(".zip")) {
                m_aasdk.Log.Info("aasdkZipFile got back local build: ${asdf.getAbsolutePath()}")
                return asdf.getAbsolutePath()
            }
        }
        /* TODO: Instead of deleting old jobs, archive it!
        boolean cleanUpResult = cleanUpFilesOnTheJMA(jmaPath)
        if(!cleanUpResult) {
            m_aasdk.Log.Error("We encountered some type of error cleaning: ${jmaPath}")
        }
        */
        // make sure we have the AASDK build and calculate the path to the zip file.
        String aasdkZipFile = downloadAppLayerItem(aasdkItem)
        m_aasdk.Log.Info("aasdkZipFile got back from downloadAppLayerItem() is ${aasdkZipFile}")
        if(!new File(aasdkZipFile).exists()) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "Failed to download AASDK ${aasdkItem.version}.")
            return zipFile
        }

        // return "" if we failed, the full path to the package directory otherwise
        return aasdkZipFile
    }

    boolean cleanUpFilesOnTheJMA(String jmaPath){
        boolean deleteResult = false
        String jobsPath = new File(jmaPath).getParent()
        try {
            m_aasdk.Log.Info("Deleting jobs older than 30 days from ${jobsPath}")
            new File(jobsPath).listFiles().each {file ->
                if(m_aasdk.Helper.isFileOlderThanNDays(file, 30)) {
                    if(file.isDirectory()) {
                        deleteResult = file.deleteDir()
                    } else {
                        deleteResult = file.delete()
                    }
                    if(!deleteResult) {
                        m_aasdk.Log.Warn("Unable to delete ${file.getAbsolutePath()}")
                    }
                }
            }
        } catch(Exception e) {
            m_aasdk.Log.Warn("Exception ${e.toString()} thrown cleaning up job directories or artifacts. Check logs above for more details.")
            m_aasdk.Log.Debug(e.printStackTrace())
        }
    }

    static boolean downloadAppLayerItemsThreaded(ArrayList<AppLayerItem> alItems, int retries = 3){
        ArrayList<Thread> allThreads = new ArrayList<Thread>()
        ArrayList<String> errors = new ArrayList<String>()
        final Object messageLock = new Object()

        // we need to clone the applayeritems and use that for download since it's being sorted, if not then install orders will be whacky
        ArrayList<AppLayerItem> items = new ArrayList<>()
        items = (ArrayList<AppLayerItem>) alItems.clone()
        items.sort {it.parentProjectName}
        HashMap<String, ArrayList<AppLayerItem>> groupedAli = (HashMap)items.groupBy {it.parentProjectName}

        groupedAli.each { oneKey, aliGroup ->
            String keyAsStr = oneKey as String
            m_aasdk.Log.Info("Processing Parent ${keyAsStr} with ${aliGroup.size()} items")
            //groupsThreads[keyAsStr] = new ArrayList<Thread>()
            Thread thread = Thread.start("Download-${keyAsStr}", {
                m_aasdk.Log.Info("Starting download thread for ALI ${keyAsStr}")
                ((ArrayList<AppLayerItem>)aliGroup).each { item ->
                    try {
                        if(!(item.attrs.contains("SKIPDOWNLOAD")))
                        {
                            m_aasdk.Log.Debug("downloading item:  ${item.artifactId}")
                            AppLayerItemDownloader appLayerItemDownloader =  new AppLayerItemDownloader(m_aasdk, item)
                            String res = appLayerItemDownloader.downloadFromCache(retries)
                            if(StringUtils.isEmpty(res)) {
                                synchronized(messageLock) {
                                    String errMsg = "downloadFromCache(): Failed for ${keyAsStr}..."
                                    m_aasdk.Log.Error(errMsg)
                                    errors.add(errMsg)
                                }
                            }
                        }
                    } catch (Exception ex) {
                        synchronized(messageLock) {
                            String errMsg = "downloadFromCache(): Exception for ${keyAsStr}..."
                            m_aasdk.Log.Error(errMsg, ex)
                            errors.add(ex.message)
                        }
                    }
                }
                m_aasdk.Log.syncLog()
            })
            allThreads.add(thread)
        }
        m_aasdk.Log.Info("downloadAppLayerItemsThreaded: joining on ${allThreads.size()} threads")
        allThreads.each {
            it.join()
        }

        if(errors.size() > 0) {
            m_aasdk.Log.Error("downloadAppLayerItemsThreaded: Failed to download at least one ALI")
            errors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        return errors.size() == 0
    }

    static String downloadAppLayerItem(AppLayerItem itemData, int retries = 3){
        AppLayerItemDownloader appLayerItemDownloader =  new AppLayerItemDownloader(m_aasdk,itemData)
        return appLayerItemDownloader.downloadFromCache(retries)
    }

    boolean deployControllerAppStack(String aasdkZipFile) {
        String remoteAasdkBasePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK")
        this.appLayerHelper.setControllerOnly(true)
        boolean toReturn = true

        ArrayList<Machine> controllerMachines = this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)

        controllerMachines.each {
            m_aasdk.Log.Info("Setting up AASDK for Controller: ${it.getName()}")

            // Try to stop the service if it's already running.
            it.execute("sc stop AASDKService", 10, true)
            Thread.sleep(Constants.secondsToMilliseonds(5))

            if(m_aasdk.config.getPodRebuilt()) {

                m_aasdk.Log.Info("Stopping and uninstalling AASDK as part of pod restore")
                String action = "DS"
                String theClasspath = m_aasdk.Config.joinPaths(remoteAasdkBasePath, "libs", m_aasdk.BouncyCastleJar)
                theClasspath += ";" + m_aasdk.Config.joinPaths(remoteAasdkBasePath, "AASDK-all.jar")

                AASDKInstaller aasdkInstaller = new AASDKInstaller(m_aasdk)
                String serviceName = aasdkInstaller.m_serviceName
                //Delete the service
                String uninstallCommand = "${remoteAasdkBasePath}\\AASDKService.exe //${action}//${serviceName}"

                // uninstall aasdk service
                m_aasdk.Log.Info("Deleting AASDK Service: ${uninstallCommand}")
                AResult res = it.execute(uninstallCommand, 60, true)
                m_aasdk.Log.Info("output from uninstall command" + res.message)
                toReturn &= (res.exitCode == 0)

                //delete directory
                if(it.dirExists(remoteAasdkBasePath)) {
                    m_aasdk.Log.Info("Deleting directory ${remoteAasdkBasePath} from controller")
                    boolean ret = it.getNra().deleteDirectory(remoteAasdkBasePath) //Delete once without catching error
                    m_aasdk.Log.Trace("value from deleteDirectory()  is ${ret}")

                    //This is to get around the directory is not empty error
                    if(it.getNra().directoryExists(remoteAasdkBasePath)) {
                        m_aasdk.Log.Warn("Failed to delete the old AASDK package.")
                    }
                }
            } else {
                m_aasdk.Log.Info("Skipping uninstallation of AASDK")
            }

            // upload the package file
            String justTheFilename = new File(aasdkZipFile).getName()
            m_aasdk.Log.Info("justTheFilename = ${justTheFilename}")
            String zipFileOnRemote = m_aasdk.Config.joinPaths("C:\\Automation", justTheFilename)
            m_aasdk.Log.Info("zipFileOnRemote = ${zipFileOnRemote}")

            if (!it.uploadFile(aasdkZipFile, zipFileOnRemote)) {
                m_aasdk.Log.Error("Unable to upload ${aasdkZipFile} to ${zipFileOnRemote}")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "Failed to upload the AASDK package to the Controller.")
            }
            if(!it.unzip(zipFileOnRemote, remoteAasdkBasePath)) {
                m_aasdk.Log.Error("Unable to unzip ${aasdkZipFile} to ${remoteAasdkBasePath}")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "Failed to unzip the AASDK package.")
            }
            // copy the props file
            String propsFileSrc = m_aasdk.Config.joinPaths(m_aasdk.Config.projectRoot, m_aasdk.Config.getPropertiesFile())
            String propsFileDest = m_aasdk.Config.joinPaths(remoteAasdkBasePath, m_aasdk.Config.getPropertiesFile())
            m_aasdk.Log.Info("Copying json file ${propsFileSrc} to file: ${propsFileDest}")
            it.uploadFile(propsFileSrc, propsFileDest)
            if(!it.fileExists(propsFileDest)) {
                throw new Exception("Unable to copy props file to ${propsFileDest} on ${it.getName()}")
            }

            if(m_aasdk.config.getPodRebuilt()) {
                m_aasdk.Log.Info("Skiping deployment of appStackItems in case of pod restore")
            } else {
                ArrayList<AppLayerItem> aliToDeployForMachine = getAppLayerItemsForMachine(it)
                ArrayList<AppLayerItem> toActuallyDeploy = new ArrayList<AppLayerItem>()
                aliToDeployForMachine.each {
                    //if("BEAENG_ePO_MA".toUpperCase() != it.name.toString().toUpperCase()) {
                        toActuallyDeploy.add(it)
                    //}
                }

                // We won't do individual reboots here, to save time.
                toReturn &= deployAppStackByItems(toActuallyDeploy, false)
                if(!toReturn) {
                    m_aasdk.Log.Error("We failed to install some piece of the Controller AppStack. Bailing out.")
                    return false
                }

                boolean doReboot = false
                if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.MVISION_EPO_AWS) {

                    String jmaPath = System.getProperty("user.dir")

                    if(!preReqForAWS(it,jmaPath)){
                        m_aasdk.Log.Error("We couldn't run SetupMvisionOpscon.ps1 successfully, bailing out here ")
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "Failed to run the SetupMvisionOpscon.ps1", it.name)
                    }

                    doReboot = true
                }

                m_aasdk.Log.Info("Checking ${aliToDeployForMachine.size()} appLayerItems for a REBOOT attr.")
                ArrayList<AppLayerItem> alisRequestingReboot = aliToDeployForMachine.findAll { it.attrs.contains("REBOOT")}
                if(alisRequestingReboot.size() > 0 || doReboot) {
                    m_aasdk.Log.Info("We found ${alisRequestingReboot.size()} appLayerItems with the REBOOT attr, or doReboot is set to true.")
                    alisRequestingReboot.each {ali ->
                        m_aasdk.Log.Trace("Found a REBOOT attr for ${ali.artifactId}")
                    }

                    // If the AppLayerItem says we need to reboot, then we'll reboot and wait.
                    m_aasdk.Log.Info("One of the appLayerItems calls for a reboot.")
                    boolean deployStatus = it.rebootAndWaitForNra(1800)
                    if(!deployStatus) {
                        m_aasdk.Log.Error("Unable to rebootAndWaitForNra() for ${it.getName()}")
                        return deployStatus
                    }
                    deployStatus &= it.waitForNra()
                    if(!deployStatus) {
                        m_aasdk.Log.Error("Unable to waitForNra() for ${it.getName()}")
                        return deployStatus
                    }
                } else {
                    m_aasdk.Log.Debug("No REBOOT attr found in ${aliToDeployForMachine.size()} items that were checked.")
                }
            }
        }

        String theClasspath = m_aasdk.Config.joinPaths(remoteAasdkBasePath, "libs", m_aasdk.BouncyCastleJar)
        theClasspath += ";" + m_aasdk.Config.joinPaths(remoteAasdkBasePath, "AASDK-all.jar")
        controllerMachines.each {
            // start aasdk service
            m_aasdk.Log.Info("Installing AASDK Service: java -cp ${theClasspath} com.mcafee.mis.aasdk.PodCreation --task installAASDKService --propsFile ${m_aasdk.Config.getPropertiesFile()}")
            int retries = 3
            int attempts = 1
            boolean success = false
            while(attempts <= retries && !success){
                m_aasdk.Log.Info("AASDK Service install attempt: ${attempts}")
                AResult res = it.execute("cd ${remoteAasdkBasePath} & java -cp ${theClasspath} com.mcafee.mis.aasdk.PodCreation --task installAASDKService --propsFile ${m_aasdk.Config.getPropertiesFile()}", 180, true, 1)
                m_aasdk.Log.Info(res.message)
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0){
                    m_aasdk.Log.Debug("service install reported failure so we will sleep for 30 seconds and confirm the service did not get installed.  If it did not, then we will attempt again")
                    Thread.sleep(Constants.secondsToMilliseonds(30))
                    AResult queryRes = it.execute("sc query AASDKService", 120, true)
                    Constants.SERVICE_STATUS currentStatus = Constants.SERVICE_STATUS.getTypeEnum(queryRes.result.toString(), Constants.OSTYPE.WINDOWS)
                    if(currentStatus != Constants.SERVICE_STATUS.UNKOWN ){
                        success = true
                    }
                } else {
                    success = true
                }
                attempts++
            }
            toReturn &= success
        }

        m_aasdk.Log.Info("Letting Controller settle for 5 seconds...")
        Thread.sleep(Constants.secondsToMilliseonds(5))

        this.appLayerHelper.setControllerOnly(false)

        return toReturn
    }

    static boolean preReqForAWS(Machine controller, String jmaPath){

        GIT git = new GIT(m_aasdk)

        String localGitAWSDir = m_aasdk.Config.joinPaths(jmaPath, "AWS")
        m_aasdk.Log.Info("localGitAWSDir inside JMA is ${localGitAWSDir}")
        if(new File(localGitAWSDir).exists()) {
            new File(localGitAWSDir).deleteDir()
        }

        String remoteGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")

        // Lay down the files we are going to consume from ePO Team that builds MVision ePO pod in AWS
        boolean aws_use_mvepoawsctl = m_aasdk.Config.useAwsMvEpoawsctl()
        if (aws_use_mvepoawsctl) {
            String aws_cli_version = m_aasdk.Config.getUserParamItem("aws_cli_version") ?: "latest"
            if (!downloadCliTool(controller, aws_cli_version)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, "mvepoawsctl ${aws_cli_version}", localGitAWSDir)
            }
        } else {
            m_aasdk.Log.Info("Inside preReqForAWS() for running SetupMvisionOpscon.ps1")

            Thread.sleep(100)
            String version = m_aasdk.Config.getUserParamItem("aws_script_version")
            m_aasdk.Log.Debug("version for mvision_epo_aws directory is ${version}")

            String mvisionEpoAwsGit = m_aasdk.Config.getUserParamItem("aws_script_git") // Old = "https://github.trellix.com/trellix-products/mvision-epo-aws.git"
            if(!mvisionEpoAwsGit) {
                mvisionEpoAwsGit = "https://github.trellix.com/trellix-products/trellix-saas-infra"
            }

            if(version && version.toLowerCase().contains("master")) {
                m_aasdk.Log.Info("we are checking out the master version of mvision_epo_aws directory")
                git.cloneGitRepository(m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICETRELLIXGIT), mvisionEpoAwsGit, localGitAWSDir)
            }
            else if(version) { //Here we will checkout the release or branch
                if(version.contains('.')) {
                    m_aasdk.Log.Info("we are checking out the release ${version} of mvision_epo_aws directory")
                    git.cloneGitTagRepository(m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICETRELLIXGIT), mvisionEpoAwsGit, localGitAWSDir, version)
                } else {
                    m_aasdk.Log.Info("we are checking out from branch ${version} of mvision_epo_aws directory")
                    git.cloneGitTagRepository(m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICETRELLIXGIT), mvisionEpoAwsGit, localGitAWSDir, version, false)
                }
            } else { //For what ever reason we end up with null we will checkout master
                m_aasdk.Log.Info("we are checking out the master version of mvision_epo_aws directory")
                git.cloneGitRepository(m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICETRELLIXGIT), mvisionEpoAwsGit, localGitAWSDir)
            }

            // Setup the CDA Extension installer script
            String extensionScriptPath = m_aasdk.Config.joinPaths(jmaPath, "scripts", "mvisionEpo", "CDAExtensions.ps1") //m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "mvisionEpo", "CDAExtensions.ps1")
            String extensionScriptDestination = localGitAWSDir+"\\scripts\\CDAExtensions.ps1"
            controller.uploadFile(extensionScriptPath, extensionScriptDestination)

            // Move AWS Directory to Controller machine
            if(!controller.uploadDirectory(localGitAWSDir, remoteGitAWSDir)) {
                m_aasdk.Log.Warn("First time we tried to upload failed , let's try second time ")
                if(!controller.uploadDirectory(localGitAWSDir, localGitAWSDir)) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, localGitAWSDir, localGitAWSDir)
                }
            }
        }

        Credential cdaCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICE)

        String command = "powershell -File ${remoteGitAWSDir}\\Scripts\\SetupMvisionOpscon.ps1 -downloadFromArtifactory -Autoconfirm -username ${cdaCreds.username} -password \"${cdaCreds.password}\""

        AResult res = controller.execute(command, 5400, true)
        m_aasdk.Log.Info("Result from the command is ${res}")

        if((res) && (res.ResultType != Constants.RESULT_TYPE.SUCCESS)){
            m_aasdk.Log.Info("Let's try calling the setup script one more time")
            res = controller.execute(command, 5400, true)
            m_aasdk.Log.Info("Result from the command is ${res}")

            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS){
                return false
                //m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "Failed to run the SetupMvisionOpscon.ps1", controller.name)
            }
        }

        // Add Environment Variable, this is needed to check in extensions
        String accessKey = m_aasdk.Config.getUserParamItem("aws_access_key")
        String secretAccessKey = m_aasdk.Config.getUserParamItem("aws_secret_access_key")
        String awsEnvironmentCommand = "cmd /C setx AWS_SECRET_ACCESS_KEY \""+secretAccessKey+"\" /M && setx AWS_ACCESS_KEY_ID \""+accessKey+"\" /M"
        AResult res1 = controller.execute(awsEnvironmentCommand, 60, true)
        m_aasdk.Log.Info("${awsEnvironmentCommand} - AResult from awsEnvironmentCommand is ${res1.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
        if(res1.ResultType  != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Warn("Failed to set AWS_SECRET_ACCESS_KEY and AWS_ACCESS_KEY_ID to the environment. This might hinder extension check-ins. ")
        }

        return true
    }

    static boolean downloadCliTool(Machine controller, String version) {
        GIT git = new GIT(m_aasdk)

        String jmaPath = "C:\\Automation"
        String localGitAWSDir = m_aasdk.Config.joinPaths(jmaPath, "AWS")
        m_aasdk.Log.Info("downloadCliTool() | localGitAWSDir inside JMA is ${localGitAWSDir}")
        if(new File(localGitAWSDir).exists()) {
            new File(localGitAWSDir).deleteDir()
        }

        String remoteGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")

        Map assetDetails = [:]
        assetDetails.put("apiUrl", "https://github-lvs.${m_aasdk.Config.getCorpzoneDomain()}/api/v3")
        assetDetails.put("repoName", "newco/epo-cloudsaas-cli")
        assetDetails.put("tagName", version)
        String cliAssetFilePath = git.downloadReleaseAsset(m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICEGIT), assetDetails, localGitAWSDir)
        if (cliAssetFilePath && new File(cliAssetFilePath).exists()) {
            int maxUploadAttempts = 2
            int attempts = 0
            while(attempts++ < maxUploadAttempts) {
                m_aasdk.Log.Info("downloadCliTool | Attempt #${attempts}/${maxUploadAttempts} of uploading ${cliAssetFilePath} to ${controller.name}...")
                if (controller.uploadFile(cliAssetFilePath, cliAssetFilePath)) {
                    m_aasdk.Log.Debug("downloadCliTool | Attempt #${attempts}/${maxUploadAttempts}, successfully uploaded ${cliAssetFilePath} to ${controller.name}")
                    if (controller.unzip(cliAssetFilePath, remoteGitAWSDir, true)) {
                        return true
                    } else {
                        m_aasdk.Log.Debug("downloadCliTool | Failed to unzip ${cliAssetFilePath} on ${controller.name}")
                    }
                } else {
                    m_aasdk.Log.Warn("downloadCliTool | Attempt #${attempts} uploading ${cliAssetFilePath} to ${controller.name}")
                }
            }
        } else {
            m_aasdk.Log.Error("downloadCliTool | Failed to get GitHub asset ${assetDetails.toMapString()}")
        }
        return false
    }

    static boolean restartAHService(ArrayList<Machine> Machines) {

        boolean overallSuccess = true
        String ApacheSvcName = "MCAFEEAPACHESRV"
        String eventParserSvcName = "MCAFEEEVENTPARSERSRV"
        Machines.each {oneMachine ->
            m_aasdk.Log.Info("Waiting for McAfee ePolicy Orchestrator* agent handler services to be started")
            AResult startedServices = null
            startedServices = oneMachine.execute("net stop ${ApacheSvcName}", 130, true)
            if(startedServices.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                overallSuccess = false
            }

            startedServices = oneMachine.execute("net stop ${eventParserSvcName}", 130, true)
            if(startedServices.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                overallSuccess = false
            }

            startedServices = oneMachine.execute("net start ${ApacheSvcName}", 130, true)
            if(startedServices.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                overallSuccess = false
            } else {
                m_aasdk.Log.Info("agent handler service restarted, ${startedServices.result}")
            }

            startedServices = oneMachine.execute("net start ${eventParserSvcName}", 130, true)
            if(startedServices.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                overallSuccess = false
            } else {
                m_aasdk.Log.Info("agent handler service restarted, ${startedServices.result}")
            }

            startedServices = oneMachine.execute("net start", 5, true)
            long maxTimeoutMS = Constants.secondsToMilliseonds(600)
            long elapsedTimeoutMS = 0
            while(!startedServices.getStdOut().contains("McAfee ePolicy Orchestrator") && !startedServices.getStdOut().contains("Event Parser") && !startedServices.getStdOut().contains("Server") && elapsedTimeoutMS < maxTimeoutMS) {
                m_aasdk.Log.Debug("Sleeping 15 more seconds waiting for ePO Application Server to start...")
                elapsedTimeoutMS += Constants.secondsToMilliseonds(15)
                Thread.sleep(Constants.secondsToMilliseonds(15))
            }

        }

        return overallSuccess
    }

    boolean deployMAOnCloud(AppLayerItem appLayerItem, ArrayList<Machine> clientMachines = null){
        boolean overAllResult = true

        ArrayList<Tuple> asyncMachineResult = new ArrayList<Tuple>()
        if(clientMachines == null) {
            clientMachines = appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        }

        clientMachines.each {oneClient ->
            EPORemoteCommands remoteCommands
            Integer tenantId = m_aasdk.getConfig().getTenantIdByMachine(oneClient.name)
            String groupName = oneClient.name

            remoteCommands = new EPORemoteCommands(m_aasdk, false, m_aasdk.getConfig().getMVisionTenantUserName(tenantId), m_aasdk.getConfig().getMVisionTenantPassword(tenantId))
            //remoteCommands = new EPORemoteCommands(m_aasdk, null, null)

            if(!remoteCommands.createGroupInCloud("WINDOWS")) {
                m_aasdk.Log.Error("creating groups failed")
            }

            if(!remoteCommands.createGroupInCloud("MAC")) {
                m_aasdk.Log.Error("creating groups failed")
            }

            if(!remoteCommands.createGroupInCloud("LINUX")) {
                m_aasdk.Log.Error("creating groups failed")
            }
            if(!remoteCommands.createGroupInCloud(oneClient.name, oneClient.OSType.toString())) {
                m_aasdk.Log.Error("creating groups failed")
            }

            //String MAInstallerDownload = m_aasdk.Config.getAutomationDir() + "\\" + tenantName.split("@")[1] + "\\" + oneClient.name
            String MAInstallerDownload = m_aasdk.Config.getAutomationDir() + "\\${groupName}" + "\\" + oneClient.name
            m_aasdk.Log.Info("Creating MA installer directory: ${MAInstallerDownload}")
            boolean dirExist = new File(MAInstallerDownload).mkdir()
            int retryValue = 1
            while(!dirExist && retryValue <= 5) {
                m_aasdk.Log.Warn("Retry ${retryValue.toString()} - Creating MA installer directory: ${MAInstallerDownload} failed")
                dirExist = new File(MAInstallerDownload).mkdir()
                retryValue = retryValue + 1
            }

            String versionAndBuildNumber = appLayerItem.artifactVersion + "." + appLayerItem.artifactBuildNumber
            m_aasdk.Log.Info("versionAndBuildNumber :${versionAndBuildNumber}")
            //Deploy windows installer here, let's see if this will work for MAC or linux
            AResult theAsyncReturn = deployMcafeeAgentCloud(oneClient, MAInstallerDownload, groupName, appLayerItem.artifactId, versionAndBuildNumber, appLayerItem.artifactVersion, remoteCommands, this)
            if(theAsyncReturn == null) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MADEPLOY, appLayerItem, oneClient.getName())
            } else {
                asyncMachineResult.add(new Tuple(oneClient, theAsyncReturn))
            }
        }


        ArrayList<AppLayerItem> appLayerItemMA = new ArrayList<AppLayerItem> ()
        appLayerItemMA.add(appLayerItem)
        //Waits for MA installer to finish and validates systems shows up in respective BPS tenant logins
        asyncMachineResult.each {
            Machine theMachine = (Machine) it.get(0)
            AResult initialResult = (AResult) it.get(1)

            m_aasdk.Log.Info("Waiting for machine ${theMachine.getName()} to finish PID ${initialResult.getPID()}")
            AResult installOutcome = theMachine.waitForExecuteAsync(initialResult.getPID(), initialResult.getStartTime(), 1400)
            m_aasdk.Log.Debug(installOutcome)
            m_aasdk.Log.Info("Finished executing MA installer on ${theMachine.getName()}")
            overAllResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        }
        return overAllResult
    }

    private boolean deployToEndPointsOnCloud(AppLayerItem appLayerItem, ArrayList<Machine> clientMachines, String taskName, Boolean deployAWS = false) {

        boolean overAllResult = true
        m_aasdk.Log.Debug("applayeritem name inside deployToEndPointsOnCloud() is  ${appLayerItem.artifactId}")
        //TODO here we need to handle MAC /Linux deployments
        if(appLayerItem.name == "MA" || appLayerItem.name == "MA_orbit") {
            m_aasdk.Log.Info("starting MA deployment")
            if(!deployMAOnCloud(appLayerItem, clientMachines)){
                return false
            } else {
                clientMachines.each {
                        it.cmdAgentCollectProperties()
                        it.cmdAgentCheckPolicies()
                        it.cmdAgentEnforcePolicies()
                }
            }
        } else {
            m_aasdk.Log.Debug("starting  deployment ${appLayerItem} from deployToEndPointsOnCloud()")

            if(clientMachines == null || clientMachines.size() == 0) {
                clientMachines = appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
            }

            // Create a map of tenant id -> tenantName and list of machines
            Map machinesByTenant = [:]
            clientMachines.each { oneClient ->
                Integer tenantId = Config.getTenantIdByMachine(oneClient.name.toString())

                // Init the tenant key
                if(!machinesByTenant[tenantId]) {
                    String tenantName = Config.getMVisionTenantUserName(tenantId)
                    if(tenantId == null || tenantId < 1) {
                        m_aasdk.Log.Error("tenant is null or not greater than 0")
                        return false
                    } else {
                        m_aasdk.Log.Debug("tenant id  returned is ${tenantId.toString()}")
                    }

                    m_aasdk.Log.Debug("tenant name returned is ${tenantName.toString()}")
                    machinesByTenant[tenantId] = ["tenantName" : tenantName.toString()]
                }

                // Fill in clientMachines into the tenant key
                if(!machinesByTenant[tenantId]["clientMachines"]) {
                    machinesByTenant[tenantId]["clientMachines"] = [oneClient]
                } else {
                    machinesByTenant[tenantId]["clientMachines"].add(oneClient)
                }
            }

            // Create deploy task per tenant
            // TODO: If/when we add support to delete pre-existing task with same name, allow use of passed in taskName
            machinesByTenant.each { tenantId, tenantDetails ->
                String tenantName = tenantDetails["tenantName"]
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, false, tenantName, Config.getMVisionTenantPassword(tenantId), OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)

                if(appLayerItem.deploymentType == Constants.DEPLOYMENT_TYPE.PACKAGE && !appLayerItem.name.contains("MA")) {
                    // example caller - DeployPackageToEndPoints(). Create single deployment task per product per tenant (tenant can have multiple systems)
                    ArrayList<AppLayerItem> appLayerItemsToDeploy = new ArrayList<AppLayerItem>([appLayerItem])
                    // TODO: If/when we add support to delete pre-existing task with same name, allow use of passed in taskName
                    taskName = "AASDKDeploy-${appLayerItem.name}-${appLayerItem.artifactId}-${appLayerItem.version}"
                    if(!appLayerItemsToDeploy.isEmpty()) {
                        String systemNames = tenantDetails["clientMachines"].collect { oneClient -> oneClient.name }.join(",")
                        if(!createDeploymentTaskCloud(appLayerItemsToDeploy, systemNames, taskName, tenantName, tenantId, true, deployAWS)) {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, "createDeploymentTaskCloud")
                            overAllResult = false
                        } else {
                            // Verify package shows up in ePO prod props, one client at a time
                            ArrayList<Thread> myThreads = new ArrayList<Thread>()
                            final Object syncLock = new Object()
                            m_aasdk.Log.Info("Starting waitForApplayerItemsOnEndpoint threads (${tenantDetails["clientMachines"].size()})")

                            tenantDetails["clientMachines"].each { oneClient ->
                                Thread oneThread = Thread.start( oneClient.name, {
                                    oneClient.cmdAgentCollectProperties()
                                    ArrayList<AppLayerItem> failedAppLayerItems = waitForAppLayerItemsOnEndpoint(remoteCommands, oneClient, appLayerItemsToDeploy.clone(), 2400000)
                                    if(failedAppLayerItems.isEmpty()) {
                                        m_aasdk.Log.Info("Deployed all applayeritems to ${oneClient.name} succesfully")
                                        synchronized(syncLock) {
                                            overAllResult &= true
                                            m_aasdk.Log.syncLog()
                                        }

                                    } else {
                                        synchronized(syncLock) {
                                            overAllResult &= false
                                        }
                                        failedAppLayerItems.each {oneAppLayerItem ->
                                            m_aasdk.Log.Warn("${oneClient.name} couldn't deploy ${oneAppLayerItem}")
                                        }
                                        m_aasdk.Log.syncLog()
                                    }
                                })
                                myThreads.add(oneThread)
                            }

                            myThreads.each {
                                it.join()
                            }
                        }
                    }
                } else {
                    m_aasdk.Log.Warn("deployToEndPointsOnCloud | NotSupported | appLayerItem=" + appLayerItem.properties.toMapString())
                }
            }
        }
        return overAllResult
    }

    boolean createDeploymentTaskCloud(ArrayList<AppLayerItem> appLayerItems, String systemName, String taskName, String tenantName, Integer tenantId, boolean deleteIfExists = false, boolean deployAWS = false) {

        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, false, tenantName, Config.getMVisionTenantPassword(tenantId), OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)

        // do not delete deployment task for AWS epo since it relies on epo dB query if no deploymentId is provided.
        // It can be deleted later if dup task exists sicne the Id will be returned.
        if(deleteIfExists && !deployAWS){
            if(!deleteDeploymentTaskById(tenantName,taskName)){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, "deleteDeploymentTaskById", "Unknown EPO")
            } else {
                m_aasdk.Log.Info("deleting deployment task ${taskName} worked")
            }
        }
        Integer index = 0
        ArrayList<Map<String, String>> packageMap = [[:]]
        ArrayList<Map<String, String>> packageMapNew = [[:]]


        appLayerItems.each {appLayerItem ->
            Map<String,String> args = [:]
            Map<String,String> argsNew = [:]

            String productName
            String combinedProductName = ""
            String combinedProductNameNew = ""
            boolean noDeploy = false

            // Deploy this package only if it is a higher version of what is already out there in production
            String repoVersion = remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(appLayerItem.artifactId,"Current")
            m_aasdk.Log.Debug("Version from mvision repo is ${repoVersion}")
            String appLayerItemFullVersion = "${appLayerItem.artifactVersion}.${appLayerItem.artifactBuildNumber}"
            /* Returns true if appLayerItemFullVersion < repoVersion, false otherwise. */
            if(repoVersion != null && m_aasdk.Helper.compareVersions(appLayerItemFullVersion,repoVersion )){
                m_aasdk.Log.Debug("The Master repository already has the package ${appLayerItem.artifactId} checked in with version ${repoVersion} so we will skip it")
                noDeploy = true
            }
            if((appLayerItem.outerVersion != "Production") && (!noDeploy)){
                productName = remoteCommands.getProductNameFromMasterRepoByProductCodeAndVersion(appLayerItem.artifactId, appLayerItem.artifactVersion)
                combinedProductName =  productName + " " + appLayerItem.artifactVersion
                //If the package branch changes from Current then the name being provided in the JSON would need to be updated with "|<BranchName>" in the combinedProductNameNew
                combinedProductNameNew = productName + " " + appLayerItem.artifactVersion + "." + appLayerItem.artifactBuildNumber.tokenize('.')[0] + "|Current"
            } else{
                String productVersion = remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(appLayerItem.artifactId,"Current")
                if(productVersion != null || productVersion.isEmpty()) {
                    List<String> tokenVer = productVersion.tokenize('.')
                    m_aasdk.Log.Debug("tokenVer got here is ${tokenVer}")
                    String productVersionTemp = productVersion
                    tokenVer.removeLast()
                    productVersion = tokenVer.join('.')
                    productName = remoteCommands.getProductNameFromMasterRepoByProductCodeAndVersion(appLayerItem.artifactId, productVersion)
                    //If the package branch changes from Current then the name being provided in the JSON would need to be updated with "|<BranchName>" in the combinedProductNameNew
                    combinedProductNameNew = productName + " " + productVersionTemp + "|Current"
                    combinedProductName =  productName + " " + productVersion

                }
            }
            m_aasdk.Log.Info("product name from master repo is " + combinedProductName )

            if(productName) {
                packageMap[index] = args
                packageMap[index].put("name", combinedProductName.trim())
                packageMap[index].put("commandLine", "")

                packageMapNew[index] = argsNew
                packageMapNew[index].put("name", combinedProductNameNew.trim())
                packageMapNew[index].put("commandLine", "")
                index = index + 1
            }
        }

        String deploymentTasks = JsonOutput.toJson(["packages": packageMap, "systemNames": systemName, "groupNames": "", "tagNames": "", "deploymentType": "fixed", "taskName": taskName])
        m_aasdk.Log.Debug(JsonOutput.prettyPrint(JsonOutput.toJson(["packages": packageMap, "systemNames": systemName, "groupNames": "", "tagNames": "", "deploymentType": "fixed", "taskName": taskName])))

        //if this is a deployment task called by the API, then we will delete the task if it already exists
        boolean taskCreationFailed = false
        Boolean tryAgain = true

        while(tryAgain) {
            AResult result = remoteCommands.Run(RemoteCommand: "mis.createDeploymentTask", params: deploymentTasks)
            if(result.ResultType == Constants.RESULT_TYPE.SUCCESS && result.stdOut.contains("existing client task")) {
                m_aasdk.Log.Warn("product deployment already exists ${result} and ${result.result} and ${result.stdOut}")
                ArrayList<String> tempArry = result.stdOut.split('=')
                if(deleteIfExists && tempArry.size() == 2) {
                    if(!deleteDeploymentTaskById(tenantName, tenantId, taskName, tempArry[1], deployAWS)) {
                        m_aasdk.Log.Error("failed to delete existing deployment task")
                        return false
                    } else {
                        m_aasdk.Log.Info("deleting deployment task ${taskName} worked")
                    }
                } else {
                    tryAgain = false
                }
            } else if(result.ResultType != Constants.RESULT_TYPE.SUCCESS || result.stdOut.contains("Error")) {
                m_aasdk.Log.Error("running mis.createDeploymentTask failed with error ${result}")
                m_aasdk.Log.Info("We aren't going to error out yet. Will try with modified Product Name..")
                taskCreationFailed = true
                tryAgain = false
            } else {
                m_aasdk.Log.Info("creating product deployment task passed ${result}")
                tryAgain = false
            }
        }
        if(!taskCreationFailed){
            return true
        }

        //Try for the new MVision ePO as it could have errored out due to the PackageMap Name being expected different
        m_aasdk.Log.Info("We are going to try with a modified Product Name as newer MV EPO expects different naming.")

        deploymentTasks = JsonOutput.toJson(["packages": packageMapNew, "systemNames": systemName, "groupNames": "", "tagNames": "", "deploymentType": "fixed", "taskName": taskName])
        m_aasdk.Log.Debug(JsonOutput.prettyPrint(JsonOutput.toJson(["packages": packageMapNew, "systemNames": systemName, "groupNames": "", "tagNames": "", "deploymentType": "fixed", "taskName": taskName])))
        tryAgain = true
        while(tryAgain) {
            AResult result = remoteCommands.Run(RemoteCommand: "mis.createDeploymentTask", params: deploymentTasks)
            if(result.ResultType == Constants.RESULT_TYPE.SUCCESS && result.stdOut.contains("existing client task")) {
                m_aasdk.Log.Warn("product deployment already exists ${result} and ${result.result} and ${result.stdOut}")
                ArrayList<String> tempArry = result.stdOut.split('=')
                if(deleteIfExists && tempArry.size() == 2) {
                    if(!deleteDeploymentTaskById(tenantName, tenantId, taskName, tempArry[1], deployAWS)) {
                        m_aasdk.Log.Error("failed to delete existing deployment task")
                        return false
                    } else {
                        m_aasdk.Log.Info("deleting deployment task ${taskName} worked")
                    }
                } else {
                    tryAgain = false
                }
            } else if(result.ResultType != Constants.RESULT_TYPE.SUCCESS || result.stdOut.contains("Error")) {
                m_aasdk.Log.Error("running mis.createDeploymentTask with modified product name failed with error ${result}")
                return false
            } else {
                m_aasdk.Log.Info("creating product deployment task passed ${result}")
                tryAgain = false
            }
        }
        return true
    }

    private static String getAgentDeploymentURL(String groupName, String productCode,String versionAndBuildNumber, String version, EPORemoteCommands remoteCommands) {

        Integer groupId = remoteCommands.getGroupId(groupName)
        if(groupId < 0){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, "getGroupId", remoteCommands.hostname)
        }
        // Generate the path for MA deployment
        String agentPackagePath = "${m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(productCode, versionAndBuildNumber)}/${productCode}/Install/0409"
        m_aasdk.Log.Debug("getAgentDeploymentURL() | Agent path: " + agentPackagePath)

        Map args = [:]

        args.put("RemoteCommand", "ComputerMgmt.createAgentDeploymentUrlCmd")
        args.put("deployPath", agentPackagePath)
        args.put("groupId", groupId)
        args.put("urlName", productCode + version + groupName)
        args.put("agentVersionNumber", "")
        args.put("agentHotFix", "")

        // get the raw agent deployment URL for the group we found above.
        // [AUTOMATIOO-8305] For whatever reason, ePO can return Error on first attempt so lets re-try...
        int maxAttempts = 5
        int attempts = 0
        AResult result
        while (++attempts <= maxAttempts) {
            result = remoteCommands.Run(args)
            if (result.ResultType != Constants.RESULT_TYPE.SUCCESS || result.stdOut.contains("Error")) {
                m_aasdk.Log.Warn("getAgentDeploymentURL() | Error on attempt #${attempts}/${maxAttempts} to create agent deployment URL, retrying in 1 min...")
                Thread.sleep(Constants.minutesToMilliseconds(1))
            } else {
                break
            }
        }
        if (result.ResultType != Constants.RESULT_TYPE.SUCCESS || result.stdOut.contains("Error")) {
            m_aasdk.Log.Error("getAgentDeploymentURL() | Error attempting to create agent deployment URL; remote command returned: " + result.properties.toMapString())
            return null
        }

        String resultText = result.result
        if(resultText.startsWith("OK:")) {
            resultText = resultText.replaceFirst("OK:", "").trim()
        }

        return resultText
    }

    private static AResult deployMcafeeAgentCloud(Machine client, String MAInstallerPath, String groupName, String productCode,String versionAndBuildNumber, String version, EPORemoteCommands remoteCommands, AppLayer appLayer) {

        String agentDeploymentUrl = getAgentDeploymentURL(groupName, productCode, versionAndBuildNumber, version, remoteCommands)
        AResult theAsyncReturn = null
        if (!agentDeploymentUrl) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, "getAgentDeploymentURL", remoteCommands.hostname ?: "MVISION_EPO")
        }

        String exeName =null
        String destDir = client.getUserDirForClients()

        // MA Smart Installer for MAC machines starts shipping with a shell script from version 5.7.4 onwards
        String versionForMacShellScript = "5.7.4"
        if(client.OSType == Constants.OSTYPE.MAC){
            if(!m_aasdk.Helper.compareVersions(version, versionForMacShellScript)) {
                exeName = "McAfeeSmartInstall.sh"
            } else {
                exeName = "McAfeeSmartInstall.app.zip"
            }
            m_aasdk.Log.Info("user directory returned for mac is ${destDir}")
        } else if(client.OSType == Constants.OSTYPE.LINUX){
            exeName = "McAfeeSmartInstall.sh"
            m_aasdk.Log.Info("user directory returned for linux is ${destDir}")
        }
        else {
            exeName = "McAfeeSmartInstall.exe"
        }
        String urlString = agentDeploymentUrl.replace("agentPackage.get", "agentPackageDownload/McAfeeSmartInstall.download")
        m_aasdk.Log.Debug("deployMcafeeAgentCloud() | Agent deployment URL for client ${groupName} is ${urlString}")

        File MAInstaller = new File(MAInstallerPath + "\\" + exeName)
        URL url = new URL(urlString)
        int retries = 20
        boolean success = false

        AppLayerHelper appLayerHelper = new AppLayerHelper(m_aasdk, appLayer.getOSLayer(), false, false)
        try {
            while (!success && retries > 0) {
                HttpsURLConnection httpConnection = appLayerHelper.proxiedHttpsConnection(url)
                if(httpConnection.getContentType().startsWith("application")) {
                    success= true
                    m_aasdk.Log.Info("deployMcafeeAgentCloud() | Attempting to download ${exeName} with content type: ${httpConnection.getContentType()}.")
                } else {
                    m_aasdk.Log.Info("deployMcafeeAgentCloud() | Warn | Downloaded ${exeName} with content type: ${httpConnection.getContentType()}. Retry ${retries} more times.")
                    Thread.sleep(10000)
                }
                InputStream inputStream = httpConnection.getInputStream()
                FileUtils.copyInputStreamToFile(inputStream, MAInstaller)
                retries--
            }
        } catch (IOException e) {
            e.printStackTrace()
        }
        if(!success) {
            m_aasdk.Log.Error("deployMcafeeAgentCloud() | Failure | Unable to download ${exeName} before MA deployment. ")
            return null
        }

        client.overwriteExisting = true
        if(!client.uploadDirectory(MAInstallerPath, destDir)) {
            m_aasdk.Log.Error("uploading MA installer failed")
            return null
        }

        /*
            Create a shell script to install MA on MAC machines for versions below MA 5.7.4
            For MA versions between 5.6.6 and 5.7.4, an xml parameter called coninfo.xml is required for install
         */
        if(client.OSType == Constants.OSTYPE.MAC && m_aasdk.Helper.compareVersions(version, versionForMacShellScript)){
            m_aasdk.Log.Info("starting ma mac deployment for client ${client.name}")
            AResult res = client.execute("unzip -o ${destDir}/${exeName} -d ${destDir}", 600, false)
            if(res.ResultType !=  Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("unzipping the directory didn't work")
            }

            String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).password

            String errorCheck = "\nret=\$?\n" +
                    " if [ \$ret -ne 0 ]; then\n" +
                    "    echo \"Command \$1 failed with \$ret\"\n" +
                    "    exit -1\n" +
                    " fi"
            // if MA version > 5.6.5, run McAfeeSmartInstall command with parameter coninfo.xml
            String maVersionCheck = "5.6.6.0.0"
            String macInstallerCommand = "sudo echo ${password} | sudo ${destDir}/McAfeeSmartInstall.app/Contents/MacOS/McAfeeSmartInstall"
            if(m_aasdk.Helper.compareVersion(version, maVersionCheck) >= 1){
                macInstallerCommand += " -c ${destDir}/coninfo.xml"
            }
            String macFile = m_aasdk.Config.getAutomationDir() + "/macMAInstaller.sh"
            File macInstaller =  new File(macFile)
            if(macInstaller.exists()){
                macInstaller.delete()
            }
            macInstaller.write("\nsudo chmod +x ${destDir}/McAfeeSmartInstall.app/Contents/MacOS/McAfeeSmartInstall")
            macInstaller.append(errorCheck)
            macInstaller.append("\n${macInstallerCommand}")
            macInstaller.append(errorCheck)

            client.overwriteExisting = true
            if(!client.uploadFile(m_aasdk.Config.getAutomationDir(),destDir,"macMAInstaller.sh" )) {
                m_aasdk.Log.Error("uploading MA installer script file failed")
                return null
            }
            exeName =  "macMAInstaller.sh"

        }
        if((client.OSType == Constants.OSTYPE.LINUX) || (client.OSType == Constants.OSTYPE.MAC)){
            AResult res = client.execute("chmod +x ${destDir}/${exeName}", 600, false)
            if(res.ResultType !=  Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("changing the permission didn't work")
            }

            theAsyncReturn = client.executeAsync("/bin/bash -c \"${destDir}/${exeName}\"", 1200, true)
            return theAsyncReturn

        }
        else {
            String clientMAInstallerPath = destDir + "\\" + exeName

            //If MA Version >= 5.7.5 , we need to provde a -s param for silent install for Mvision Smart Installer
            if(!m_aasdk.Helper.compareVersions(version, "5.7.5")){
                m_aasdk.Log.Info("Detected the MA version to be 5.7.5 or higher. Adding the -s param for silent installation")
                clientMAInstallerPath = clientMAInstallerPath + " -s"
            }
            m_aasdk.Log.Info("executing MA installer in ${client} asynchronously")
            theAsyncReturn = client.executeAsync(clientMAInstallerPath, 1200, true)
            return theAsyncReturn
        }

    }

    private String getDeploymentTaskId(String tenantName, String taskName ){
        String podNumber =  this.config.getPodNumber()
        String dbTenantName =  tenantName.tokenize(".")[0].split("@")[1]
        if(dbTenantName == null){
            m_aasdk.Log.Error("tenant name for db is ${dbTenantName}")
            return null
        }

        m_aasdk.Log.Debug("tenant name for db is ${dbTenantName}")
        String sqlQuery = "SELECT TOP 1000 [EPODeploymentMT].Name\n" +
                "      ,[EPODeploymentMT].DeploymentID\n" +
                "    ,OrionTenant.Name\n" +
                "      ,[EPODeploymentMT].tenantId\n" +
                "  FROM [${podNumber}EPO].[dbo].[EPODeploymentMT] inner join [${podNumber}EPO].[dbo].OrionTenant on\n" +
                "   [${podNumber}EPO].[dbo].[EPODeploymentMT].tenantId =  [${podNumber}EPO].[dbo].[OrionTenant].TenantId where [EPODeploymentMT].Name = \'${taskName}\'\n" +
                "  AND OrionTenant.Name like \'${dbTenantName}\'"
        m_aasdk.Log.Info("Query is ${sqlQuery}")
        HashMap result = queryEPODatabase(sqlQuery, "DeploymentID")
        String deploymentId = null
        if(result.keySet().size() == 1){
            deploymentId = result.keySet()[0]
        }
        m_aasdk.Log.Info("deployment id for ${taskName} is ${deploymentId}")
        return deploymentId

    }

    boolean deleteDeploymentTaskById(String tenantName, Integer tenantId = null, String taskName, String deploymentId = null, Boolean isAWS = false){
        EPORemoteCommands remoteCommands

        if(deploymentId == null && !isAWS) {
            deploymentId = getDeploymentTaskId(tenantName, taskName)
            m_aasdk.Log.Info("deploymentTaskId returned is null")
            return true
        }
        if(null == deploymentId){
            m_aasdk.Log.Info("deploymentTaskId returned is null")
            return true
        } else {
            if(!isAWS) {
                remoteCommands = new EPORemoteCommands(m_aasdk, null, tenantName)
            } else {
                remoteCommands = new EPORemoteCommands(m_aasdk, false, tenantName, Config.getMVisionTenantPassword(tenantId), OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)
            }
            m_aasdk.Log.Info("deploymentTaskId returned is ${deploymentId}")
            AResult result = remoteCommands.Run(RemoteCommand: "mis.deleteDeploymentTask", deploymentId: deploymentId)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS || result.stdOut.contains("Error")) {
                m_aasdk.Log.Error("running mis.deleteDeploymentTask failed with error ${result}")
                return false
            } else {
                m_aasdk.Log.Info("deleting product deployment task passed ${result}")
            }
        }
        return true

    }

    boolean restartEPOApplicationServer(Machine ePOMachine, boolean stopServiceFirst = true){
        /*
        * Restart the Tomcat (ePO Application Server) service for changes to take effect immediately.
        * However, note that changes take effect within five minutes by default, even without restarting this service.
        * Stopping the "McAfee ePolicy Orchestrator 5.9.1 Application Server" service will also stop "McAfee ePolicy Orchestrator 5.9.1 Server" service.
        */

        boolean overallResult = true

        String epoApplicationName = EPO.getTomcatServiceName(ePOMachine)
        if (epoApplicationName == null || epoApplicationName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo application service (Tomcat)")
            return false
        } else {
            m_aasdk.Log.Debug("epo application name is ${epoApplicationName} here")
        }

        String epoServiceName = EPO.getApacheServiceName(ePOMachine)
        if (epoServiceName == null || epoServiceName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo Apache service")
            return false
        } else {
            m_aasdk.Log.Debug("epo service name is ${epoServiceName} here")
        }

        String epoEventParserServiceName = EPO.getParserServiceName(ePOMachine)
        if (epoEventParserServiceName == null || epoEventParserServiceName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo event parser service")
            //return false is not used here because we skip the event parser if it doesn't exist.
        } else {
            m_aasdk.Log.Debug("epo event parser service name is ${epoEventParserServiceName} here")
        }

        ArrayList<String> restartEPOServices = new ArrayList<String>()
        if(stopServiceFirst) {
            restartEPOServices.add("net stop \"${epoServiceName}\" /Y")
            restartEPOServices.add("net stop \"${epoApplicationName}\" /Y")

            if (epoEventParserServiceName!=null && !epoEventParserServiceName.isEmpty()) {
                restartEPOServices.add("net stop \"${epoEventParserServiceName}\" /Y")
            }
        }

        // net start command has a built-in 30 seconds timeout, epo services may take up to 5 min to start
        int maxRetries = 20
        int retries = 0
        restartEPOServices.add("net start \"${epoApplicationName}\"")
        restartEPOServices.add("net start \"${epoServiceName}\"")

        if (epoEventParserServiceName!=null && !epoEventParserServiceName.isEmpty()) {
            restartEPOServices.add("net start \"${epoEventParserServiceName}\" /Y")
        }
        m_aasdk.Log.Trace("commands are  ${restartEPOServices}")

        restartEPOServices.each {cmd ->
            boolean success = false
            while(!success && retries < maxRetries) {
                AResult result = ePOMachine.execute(cmd, 180, true)
                m_aasdk.Log.Debug("Executing cmd ${cmd} returned: ${result.properties.toMapString()}")
                if((result.ResultType != Constants.RESULT_TYPE.SUCCESS || !result.finished)) {
                    m_aasdk.Log.Warn("Failed to successfully execute on ePO Service cmd: ${cmd}, exitCode: ${result.exitCode}, Finished: ${result.finished}")
                    success = false
                } else {
                    if ( cmd.contains("net stop")) {
                        //exitcode 0: successful action
                        //exitcode 2: action generated error, but a code message content may still indicate a successful action
                        //   (this could happen on retries where command has not finished on 1st attempt but finished before subsequent attempts with error.
                        //For "net start", if output message contains "2182", this means the service has already been started
                        //For "net stop", if output message contains "3521", this means the service is not started

                        if (result.exitCode == 0 || (result.exitCode == 2 && result.toString().contains("3521"))) {
                            m_aasdk.Log.Trace("Successfully executed cmd on ePO Service, cmd: ${cmd}, exitCode: ${result.exitCode}")
                            success = true
                        } else {
                            m_aasdk.Log.Trace("Waiting on completion of cmd on ePO service, cmd: ${cmd}, exitCode: ${result.exitCode}")
                        }
                    } else {
                        // if success or (error and service has already been started msg)
                        if (result.exitCode == 0 || (result.exitCode == 2 && result.toString().contains("2182"))) {
                            m_aasdk.Log.Trace("Successfully executed cmd on ePO Service, cmd: ${cmd}, exitCode: ${result.exitCode}")
                            success = true
                        } else {
                            m_aasdk.Log.Trace("Waiting on completion of cmd on ePO service, cmd: ${cmd}, exitCode: ${result.exitCode}")
                        }
                    }
                }
                retries++

                if(!success) {
                    Thread.sleep(Constants.secondsToMilliseonds(15))
                }
            }
            if(!success) {
                overallResult &= false
            }
            retries = 0
        }

        if(!overallResult) {
            // epo currently has 3 services and that may change, the below logic doesn't check which or how many services
            // have been started, but increased max tries above improves success rate
            m_aasdk.Log.Info("Let's do one last check to see if McAfee ePolicy Orchestrator services are running")
            AResult startedServices = ePOMachine.execute("net start", 5, true)
            long maxTimeoutMS = Constants.secondsToMilliseonds(600)
            long elapsedTimeoutMS = 0
            // Wait for 'ePO' and 'Application Server'
            while(!startedServices.getStdOut().contains("ePolicy Orchestrator") && elapsedTimeoutMS < maxTimeoutMS) {
                m_aasdk.Log.Debug("Sleeping 15 more seconds waiting for ePO Application Server to start...")
                elapsedTimeoutMS += Constants.secondsToMilliseonds(15)
                Thread.sleep(Constants.secondsToMilliseonds(15))
                startedServices = ePOMachine.execute("net start", 5, true)
            }

            if(!startedServices.getStdOut().contains("ePolicy Orchestrator")) {
                m_aasdk.Log.Error("ePO service did not start as expected ${startedServices.getStdOut()}")
                overallResult &= false
            } else {
                m_aasdk.Log.Info("We saw epo name in the service list, that should be good enough ${startedServices.getStdOut()}")
                overallResult = true
            }
        }

        return overallResult
    }


    private HashMap queryEPODatabase(String sqlQuery, String searchText){

        ArrayList<Machine> epoDBServers = this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DATABASE)
        Machine dbMachine = null
        epoDBServers.each{
            dbMachine = it
        }
        Credential dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
        MicrosoftSQL sqlTunnel = new MicrosoftSQL(m_aasdk.Log, dbMachine.getIPAddress(), "master", dbCreds.getUsername(), dbCreds.getPassword())
        HashMap resultSet = sqlTunnel.executeQuery(sqlQuery,searchText)

        return resultSet
    }

    String getProductVersionInstalledByProductCodeAndNodeNameFromDatabase(String productCode,String nodeName) {

        String podNumber = this.config.getPodNumber()
        String epoDBName = "EPO_" + podNumber + "EPO"

        String sqlQuery =  "SELECT TOP 1000 \n" +
                "      [ProductCode],[ProductVersion], EPOLeafNodeMT.NodeName   \n" +
                "      FROM [${epoDBName}].[dbo].EPOProductPropertiesMT inner join [${epoDBName}].[dbo].[EPOLeafNodeMT] \n" +
                "      on [${epoDBName}].[dbo].EPOProductPropertiesMT.parentId= [${epoDBName}].[dbo].EPOLeafNodeMT.autoid \n" +
                "      where  productCode=\'${productCode}\' and [${epoDBName}].[dbo].EPOLeafNodeMT.NodeName = \'${nodeName}\'"

        m_aasdk.Log.Debug("sql query is ${sqlQuery}")

        String version = null
        HashMap resultSet = queryEPODatabase(sqlQuery, 'NodeName')
        m_aasdk.Log.Trace("resultSet = ${resultSet}")
        if(null != resultSet && resultSet.size() == 1) {
            // We found our single NodeName
            HashMap valueSet = (HashMap)resultSet[nodeName]
            if(valueSet == null) {
                valueSet = (HashMap)resultSet[nodeName.toLowerCase()]
            }
            if(valueSet != null && valueSet.containsKey("ProductCode") && valueSet.containsKey("ProductVersion")&& valueSet["ProductCode"] == productCode){
                version =  valueSet["ProductVersion"]
            }
        }
        return version
    }

    boolean validateAppServerVersion(ArrayList<Machine> appServerList, AppLayerItem appLayerItem, String productCode){

        m_aasdk.Log.Info("broker applayer item is ${appLayerItem}")

        boolean overallSuccess = true
        String versionInstalled = null
        HashMap brokerPassed = new HashMap<>()
        appServerList.each {oneBroker ->
            brokerPassed.put(oneBroker.name, false)
        }
        int retries = 1

        appServerList.each {oneAppServer ->
            while(retries < 6) {
                m_aasdk.Log.Info("Waking up ${oneAppServer.name} ${retries} time")
                AResult res = oneAppServer.cmdAgentCheckPolicies()
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Error("Collecting policies failed")
                }

                res = oneAppServer.cmdAgentCollectProperties()
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Error("Collecting properties failed")
                }
                res = oneAppServer.cmdAgentEnforcePolicies()
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Error("Enforcing policies failed")
                }
                Thread.sleep(Constants.secondsToMilliseonds(75))
                versionInstalled = getProductVersionInstalledByProductCodeAndNodeNameFromDatabase(productCode, oneAppServer.name)
                m_aasdk.Log.Debug("Version installed is ${versionInstalled} and applayer version is ${appLayerItem.version}")
                if(config.getPackageVersionFromArtifactVersion(appLayerItem.version) == versionInstalled) {
                    brokerPassed[oneAppServer.name] = true //setting to true if Appserver right version is installed
                    m_aasdk.Log.Info("PASSED: we found the right appserver version ${versionInstalled} for broker ${oneAppServer.name}")
                    return
                }
                ++retries
            }
        }

        if(brokerPassed.values().contains(false)) {
            String msg = "Failed: Appserver version installed is ${versionInstalled}"
            m_aasdk.Log.Error("${msg}")
            //String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
            overallSuccess = false
        } else {
            m_aasdk.Log.Info("Appserver version check passed for all appservers")
        }
        return overallSuccess
    }

    private void postResults() {
        m_aasdk.Log.Info("--------------- Deploy Times ---------------")
        m_aasdk.Log.Info("Deployment Item Download: ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.ITEM_DOWNLOAD))}")
        m_aasdk.Log.Info("Application Install:      ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPLICATION_INSTALL))}")
        m_aasdk.Log.Info("Application Configure:    ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPLICATION_CONFIGURE))}")
        m_aasdk.Log.Info("ePO Extension Check in:   ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.EXTENSION_CHECKIN))}")
        m_aasdk.Log.Info("ePO Extension Configure:  ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.EXTENSION_CONFIGURE))}")
        m_aasdk.Log.Info("ePO Package Check in:     ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.PACKAGE_CHECKIN))}")
        m_aasdk.Log.Info("ePO Package Configure:    ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.PACKAGE_CONFIGURE))}")
        m_aasdk.Log.Info("ePO Package Deployment:   ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.PACKAGE_DEPLOYMENT))}")
        m_aasdk.Log.Info("AppServer Provision:      ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPSERVER_INSTALL))}")
        m_aasdk.Log.Info("AppServer Configure:      ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPSERVER_CONFIGURE))}")
        m_aasdk.Log.Info("Service Install:          ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.SERVICE_INSTALL))}")
        m_aasdk.Log.Info("Service Configure:        ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.SERVICE_CONFIGURE))}")
        m_aasdk.Log.Info("Total Deployment Time:    ${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTiming())}")
        xUnitLogger.writeResults()
        if (m_postResults) {
            xUnitLogger.postResults(m_aasdk, "AppLayerProvision")
        }
    }

    // TODO: Install timings/results
    boolean deployAppStackByItemGroups(ArrayList<AppLayerItem> appLayerItems) {

        // download all of the app layer items
        m_aasdk.Log.Info("Downloading all AppLayer items.")
        appLayerItems.each {
            // Download everything up front!
            deploymentTimings.startTiming(Constants.TIMING_TYPE.ITEM_DOWNLOAD, it)
            downloadAppLayerItem(it)
            deploymentTimings.stopTiming(Constants.TIMING_TYPE.ITEM_DOWNLOAD, it)
        }

        // 3rd Party (all non-BackEndService "application" items and their config steps)
        m_aasdk.Log.Info("Deploying all Application items.")
        deployerLoader.GetApplicationDeployers(appLayerItems).each {applicationDeployer ->
            if (!applicationDeployer.Install()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, applicationDeployer.appLayerItem.artifactIdAndVbp, applicationDeployer.machineList)
            }
            if (!applicationDeployer.Configure()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, applicationDeployer.appLayerItem.artifactIdAndVbp, applicationDeployer.machineList)
            }
        }

        // BackEndServices and AppServers (all BackEndService items)
        m_aasdk.Log.Info("Downloading all BackEnd Service items.")
        getBackEndServiceAndAppServerDeployers(appLayerItems).each { backEndServiceDeployer ->
            if (!backEndServiceDeployer.Install()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, backEndServiceDeployer.appLayerItem.artifactIdAndVbp, backEndServiceDeployer.machineList)
            }
            if (!backEndServiceDeployer.Configure()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, backEndServiceDeployer.appLayerItem.artifactIdAndVbp, backEndServiceDeployer.machineList)
            }
        }

        // Client end point deployments (create a deployment task per client with all items called for by the client)
        m_aasdk.Log.Info("Downloading all End Point Package items.")
        if (!groupDeployToEndpointsOnPrem(appLayerItems)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, "Failed to deploy all requested packages to end points")
        }

        if (!validateAppStack()) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_VALIDATE)
        }

        postResults()
        m_aasdk.Log.Info("Completed all deployment tasks successfully")
        return true
    }

    boolean deployAppStackByItems(ArrayList<AppLayerItem> appLayerItems, boolean doIndividualReboots = true) {
        ArrayList<Tuple> failedAppLayerItems = new ArrayList<Tuple>()
        boolean result = true

        // this is to enable unit tests for the AppLayer
        if (m_downloadItems) {
/*            appLayerItems.each {
                // Download everything up front!
                deploymentTimings.startTiming(Constants.TIMING_TYPE.ITEM_DOWNLOAD, it)
                downloadAppLayerItem(it)
                deploymentTimings.stopTiming(Constants.TIMING_TYPE.ITEM_DOWNLOAD, it)
            }*/

            deploymentTimings.startTiming(Constants.TIMING_TYPE.ITEM_DOWNLOAD, "AllApplayerItemDownloads")
            if(!downloadAppLayerItemsThreaded(appLayerItems)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, "All AppLayerItems")
            }
            deploymentTimings.stopTiming(Constants.TIMING_TYPE.ITEM_DOWNLOAD, "AllApplayerItemDownloads")
        }

        try {
            appLayerItems.each {
                switch (it.deploymentType) {
                    case Constants.DEPLOYMENT_TYPE.EXTENSION:
                        // Extensions are now checked in during ePO install so that we can only do the called for extensions
                        // and maintain their order that is listed on the ePO machine
                        break
                    case Constants.DEPLOYMENT_TYPE.APPSERVER:
                        boolean wasInstalled = true
                        ArrayList<? extends AppServer> appServers = getAppServersFromAppLayerItem(it)
                        appServers.each {oneAppServer ->
                            m_aasdk.Log.Info("Initial provision ${oneAppServer.getClass().toString()}")
                            if(!oneAppServer.Install()) {
                                wasInstalled = false
                                String msg = "Failed to Initial Provision AppServer: ${oneAppServer.getClass().toString()}"
                                m_aasdk.Log.Error(msg)
                                failedAppLayerItems.add(new Tuple(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, oneAppServer.appLayerItem.artifactIdAndVbp, oneAppServer.failedMachines))
                            }
                            m_aasdk.Log.Info("Updating properties file after AppServer provision")
                            getOSLayer().updatePropertiesFile(oneAppServer.machineList)
                        }

                        if(wasInstalled) {
                            // TODO: figure out how to just get the failed machines.
                            // AppServer Configuration step
                            appServers.each {appServerItem ->
                                m_aasdk.Log.Info("Configure ${appServerItem.getClass().toString()}")
                                if(!appServerItem.Configure()) {
                                    String msg = "Failed to Configure AppServer: ${appServerItem.getClass().toString()}"
                                    m_aasdk.Log.Error(msg)
                                    failedAppLayerItems.add(new Tuple(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, appServerItem.appLayerItem.artifactIdAndVbp, appServerItem.failedMachines))
                                } else {
                                    if(!appServerItem.Validate()){
                                        String msg = "Failed to Validate AppServer: ${appServerItem.getClass().toString()}"
                                        m_aasdk.Log.Error(msg)
                                        failedAppLayerItems.add(new Tuple(Constants.FATAL_MESSAGE.APPLAYER_VALIDATE, appServerItem.appLayerItem.artifactIdAndVbp, appServerItem.failedMachines))
                                    }
                                }
                            }
                        } else {
                            m_aasdk.Log.Info("Skipping AppServer.Configure() because the Install() part failed.")
                        }
                        break
                    case Constants.DEPLOYMENT_TYPE.PACKAGE:
                        // Create Product Deployment task in ePO
                        ArrayList<Machine> ePOmachines = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
                        ArrayList<Machine> targetMachines = appLayerHelper.getMachinesForAppLayerItem(it)
                        def packageDeployer = deployerLoader.GetPackageDeployerForAppLayerItem(it, ePOmachines)
                        //#TODO: Once we have this Jira AUTOMATIOO-2926 complete this code will go to that separate class
                        if(it.toString() == "EPOAGENT3000") {
                            ArrayList<Machine> failedMADeployMachines =  new ArrayList<Machine>()
                            if(!packageDeployer.Deploy(targetMachines, it.generateDeployTaskName())) {
                                String msg = "Failed to deploy Endpoint item: ${it.name} ${it.version} ${it.path} to ${packageDeployer.failedMachines}"
                                m_aasdk.Log.Error(msg)
                                packageDeployer.failedMachines.each {
                                    failedMADeployMachines.addAll(OSLayer.getMachinesByHostName(it))
                                }
                                failedMADeployMachines.each { oneMachine->
                                    if(oneMachine.checkIfServiceExists(oneMachine, "McAfee Agent Service")) {
                                        failedAppLayerItems.add(new Tuple(Constants.FATAL_MESSAGE.MADEPLOY, it.artifactIdAndVbp, packageDeployer.failedMachines))
                                    } else {
                                        failedAppLayerItems.add(new Tuple(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, it.artifactIdAndVbp, packageDeployer.failedMachines))
                                    }
                                }
                            }
                        } else {
                            if(!packageDeployer.Deploy(targetMachines, it.generateDeployTaskName()) ) {
                                if(this.config.getPerfectPodRequested()){
                                    Constants.FATAL_MESSAGE toUse = Constants.FATAL_MESSAGE.APPLAYERDEPLOY
                                    if(packageDeployer.suggestedFatal != null) {
                                        toUse = packageDeployer.suggestedFatal
                                    }
                                    failedAppLayerItems.add(new Tuple(toUse, packageDeployer.failureMessage + " - " + it.artifactIdAndVbp, packageDeployer.failedMachines, packageDeployer.failureData))
                                }else {
                                    String msg = "Failed to deploy Endpoint item: ${it.name} ${it.version} ${it.path} to ${packageDeployer.failedMachines}"
                                    m_aasdk.Log.Warn("Would've failed with ${msg}")
                                }
                            }
                        }
                        break
                    case Constants.DEPLOYMENT_TYPE.APPLICATION:
                        boolean overallResult = true
                        if(it.name.toUpperCase() == "EPOCUTOOL" || it.name.toUpperCase() == "EPOCUTOOLINSTALLBAT") {
                            m_aasdk.Log.Info("Skipping EPOCUTool install as an APPLICATION...")
                            break
                        }
                        Application application = deployerLoader.GetApplicationForAppLayerItem(it)
                        overallResult &= application.Install()
                        if(overallResult) {
                            m_aasdk.Log.Info("SkipConfigure is set to: ${it.attrs.contains("SKIPCONFIGURE")}")
                            if(!(it.attrs.contains("SKIPCONFIGURE"))) {
                                if(!application.Configure()) {
                                    m_aasdk.Log.Error("Failed to Configure Application: ${it.getClass().toString()} on ${application.failedMachines}")
                                    // TODO: Gather some data with Splunk, and figure out how badly this would break things.
                                    //overallResult &= false
                                }
                            }

                            if(doIndividualReboots) {
                                application.RebootIfNeeded()
                            } else {
                                m_aasdk.Log.Info("Skipping individual reboot...")
                            }

                            if(!application.Validate()) {
                                String msg = "Failed to Validate Application: ${it.getClass().toString()} on ${application.failedMachines}"
                                m_aasdk.Log.Error(msg)
                                failedAppLayerItems.add(new Tuple(Constants.FATAL_MESSAGE.APPLAYER_VALIDATE, it.artifactIdAndVbp, application.failedMachines))
                            }
                        }
                        if(!overallResult) {
                            String msg = "Failed to deploy Application: ${it.name} ${it.version} ${it.path} to ${application.failedMachines}"
                            m_aasdk.Log.Error(msg)
                            failedAppLayerItems.add(new Tuple(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, it.artifactIdAndVbp, application.failedMachines))
                        }
                        break
                }

                if(m_nraCheckAfterAppItemDeploy) {
                    //Check for unavailable clients only if we deployed an applayeritem to a client machine
                    ArrayList<Machine> targetMachines = appLayerHelper.getMachinesForAppLayerItem(it)
                    boolean targetIsAClient = false
                    targetMachines.find {
                        if(it.machineInfo.role == Constants.ROLE_TYPE.CLIENT) {
                            targetIsAClient = true
                        }
                    }
                    if(targetIsAClient) {
                        ArrayList<Machine> badClients = m_osLayer.getUnavailableClients(it)
                        if(null != badClients && !badClients.isEmpty()) {
                            String badClientsCsv = badClients.collect {oneClient -> oneClient.getName()}.join(",")
                            m_aasdk.Log.Warn("Unable to access NRA on ${badClientsCsv} after deploying ${it.artifactId} for ${it.name} v${it.version}." )

                            //Last ditch effort to reboot unresponsive machines so we can ensure we're working with the corect IP addresses.
                            //This used to throw a Fatal immediately, but it was discovered that some machines were failing here due to an IP address change.
                            //Note the resetIfUnableToReboot parameter to the rebootAndWaitForNra call will cause us to use VSphere for the reboot if
                            //IP change affects our ability to soft reboot via NRA.  This fix should address IP change driven failures associated with app layer item installations.
                            m_aasdk.Log.Info("Rebooting ${badClientsCsv} with hard reset option to see if IP address(es) changed")
                            badClients.each { Machine badClientMachine -> badClientMachine.rebootAndWaitForNra(300, true) }
                            badClients = m_osLayer.getUnavailableClients(it)
                            if(null != badClients && !badClients.isEmpty()) {
                                badClientsCsv = badClients.collect {oneClient -> oneClient.getName()}.join(",")
                                m_aasdk.Log.Error("Unable to access NRA on ${badClientsCsv} after deploying ${it.artifactId} for ${it.name} v${it.version}. Failing right away!")
                                failedAppLayerItems.add(new Tuple(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, it.artifactIdAndVbp, badClients))
                                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, "${it.name} ${it.version}", badClientsCsv)
                            }
                        }
                    }
                }

                if(this.m_failEarly && failedAppLayerItems.size() > 0) {
                    failedAppLayerItems.each {
                        m_aasdk.Log.Error("Enum: ${it.get(0)} Item: ${it.get(1)} Target: ${it.get(2)}")
                    }
                    xUnitLogger.writeResults()
                    m_aasdk.Log.Fatal(failedAppLayerItems.last())
                }

                try {
                    if(it.artifactId.equalsIgnoreCase("DXLBROKR1000")
                            || it.artifactId.equalsIgnoreCase("DXLBrokerIso")
                            || it.artifactId.equalsIgnoreCase("TIEServerIso")) {
                        m_aasdk.Log.Info("We deployed ${it.artifactId}. Let's run 'Manage DXL Brokers' now")
                        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, m_osLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)
                        if(remoteCommands.runServerTaskByName("dxl.serverTask.evaluateTag")) {
                            m_aasdk.Log.Info("Server task executed successfully.")
                        } else {
                            m_aasdk.Log.Warn("Unable to run 'Manage DXL Brokers'.  Bummer.")
                        }
                    }
                } catch (Exception ex) {
                    m_aasdk.Log.Trace("Something happened running 'Manage DXL Brokers'", ex)
                }
            }

            if (!m_failEarly && failedAppLayerItems.size() > 0) {
                failedAppLayerItems.each {
                    if(it.get(2) instanceof ArrayList<String>) {
                        m_aasdk.Log.Error("Enum: ${it.get(0)} Item: ${it.get(1)} Target: ${it.get(2).collect{ it.toString() }}")
                    } else if(it.get(2) instanceof ArrayList<Machine> || it.get(2) instanceof ArrayList) {
                        m_aasdk.Log.Error("Enum: ${it.get(0)} Item: ${it.get(1)} Target: ${it.get(2).collect{ it.getName() }}")
                    } else {
                        m_aasdk.Log.Error("Enum: ${it.get(0)} Item: ${it.get(1)} Target: ${it.get(2)}")
                    }
                }
                m_aasdk.Log.Fatal(failedAppLayerItems.last())
            }
        } catch(Exception e) {
            if(m_aasdk.Log.lastFatal != null) {
                return false
            } else {
                //find last aasdk class/method on the stack
                StackTraceElement stElement = e.getStackTrace()[e.getStackTrace().findIndexOf { it.declaringClass.contains("com.mcafee.mis.aasdk")}]
                String msg
                if(stElement != null){
                    msg = "Uncaught exception, type:  ${e.getClass().getName().toString()}, Location: ${stElement.className}.${stElement.methodName}() - Line: ${stElement.lineNumber}"
                } else {
                    msg = "Uncaught exception, msg: ${e.message.take(150)}"
                }
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYEREXCEPTION,msg,"", e)
            }
        }

        postResults()

        m_aasdk.Log.Info("Completed all deployment tasks successfully")
        return result
    }

    private boolean validateAppStack(){

        //#TODO: This should handle MAC and Linux clients at some point
        ArrayList<Machine> clientMachines = this.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        m_aasdk.Log.Info("starting validating appstack items")
        boolean overAllSuccess =  true

        ArrayList<ArrayList<String>> finalFailedAppLayerItems = new ArrayList<ArrayList<String>>()
        clientMachines.each {oneClient ->
            ArrayList<AppLayerItem> appLayerItems = getAppLayerItemsForMachine(oneClient).findAll{it.deploymentType == Constants.DEPLOYMENT_TYPE.PACKAGE}
            ArrayList<AppLayerItem> appLayerItemsToValidate = appLayerItems.collect{it}.findAll{it.skipVerification == false}
            if(appLayerItemsToValidate.size() < appLayerItems.size()) {
                m_aasdk.Log.Info("Skipping validation on machine ${oneClient} for appLayerItems: ${appLayerItems.collect{it}.findAll{it.skipVerification == true}}")
            }
            m_aasdk.Log.Info("applayeritems for machine ${oneClient} is ${appLayerItemsToValidate}")

            ArrayList<String> failedAppLayerItems = validateAppStackItems(appLayerItemsToValidate, oneClient)

            if(failedAppLayerItems.isEmpty()) {
                m_aasdk.Log.Info("Validating deployment items has passed for ${oneClient.name}")
            } else {
                m_aasdk.Log.Error("Validating deployment items failed for ${oneClient.name}::: ${failedAppLayerItems}")
                finalFailedAppLayerItems.add(failedAppLayerItems)
                overAllSuccess = false
            }
        }
        int count = finalFailedAppLayerItems.size()
        if(overAllSuccess) {
            return overAllSuccess
        } else {
            if(count == 1){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERITEMS_VALIDATE, "${finalFailedAppLayerItems[0][0]}")
                return false
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERITEMS_VALIDATE, "${finalFailedAppLayerItems[0][0]}", "${--count} others")
                return false
            }
        }
    }

    private ArrayList<String> validateAppStackItems(ArrayList<AppLayerItem> appLayerItems, Machine machine) {
        boolean overAllResult = true
        ArrayList<String> finalFailedAppLayerItems = new ArrayList<String>()

        if(getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).isEmpty()){
            return finalFailedAppLayerItems
        }
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, m_osLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)

        ArrayList<AppLayerItem> failedAppLayerItems = waitForAppLayerItemsOnEndpoint(remoteCommands, machine, appLayerItems)
        if(failedAppLayerItems.isEmpty()){
            m_aasdk.Log.Info("Deployed all applayeritems to ${machine.name} succesfully")
            overAllResult =  true
        } else {
            int index = 0
            failedAppLayerItems.each { oneAppLayerItem->
                // TODO: Start reading the manifest file from ESP... and validate against those expected verisons.
                if(!espIsHere()) {
                    m_aasdk.Log.Error("Couldn't deploy ${oneAppLayerItem} on ${machine.name} ")
                    finalFailedAppLayerItems.add("${oneAppLayerItem.artifactIdAndVbp} on ${machine.name}")
                    m_aasdk.Log.Debug(finalFailedAppLayerItems)
                    overAllResult = false
                    index++
                } else {
                    m_aasdk.Log.Warn("${machine.name} couldn't deploy ${oneAppLayerItem}, this might be expected since ESP is installed, MA version will not match")
                }
            }
        }

        return finalFailedAppLayerItems

    }

    boolean espIsHere() {
        boolean esp = false
        this.getConfig().getAppLayerItems().find() {
            if (it.name.toUpperCase().contains("ESP_INSTALLER".toUpperCase())) {
                esp = true
            }
        }
        return esp
    }

    ArrayList<? extends AppServer> getAppServersFromAppLayerItem(AppLayerItem ali) {
        ArrayList<Object> toReturn = new ArrayList<? extends AppServer>()

        Constants.ROLE_TYPE targetRole = Constants.ROLE_TYPE.getRoleTypeEnumFromProductName(ali.name.toString())
        if (null == targetRole) {
            targetRole = ali.roleType
        }

        m_aasdk.Log.Debug("getAppServersFromAppLayerItem.ROLETYPE: ${targetRole.toString()}")

        ArrayList<Machine> appServerMachines = this.appLayerHelper.getMachinesForAppLayerItem(ali, targetRole)
        if (appServerMachines.size() > 0) {
            //This is not ideal, but HXServer has several variants that need to be mapped a bit differently
            AppServer theInstance
            if (FEServerBase.isFEServerRole(targetRole))
                theInstance = new Helper(m_aasdk.Log).getClassForAppServer(ali.name).newInstance(m_aasdk, this, appServerMachines, ali, m_bps) as AppServer
            else
                theInstance = new Helper(m_aasdk.Log).getClassForAppServer(targetRole.appServer).newInstance(m_aasdk, this, appServerMachines, ali, m_bps) as AppServer

            if (theInstance) {
                toReturn.add(theInstance)
            }
        }
        return toReturn
    }

    ArrayList<? extends AppServer> getAppServersFromRole(Constants.ROLE_TYPE theRole) {
        Helper myHelper = new Helper(m_aasdk.Log)
        ArrayList<Object> toReturn = new ArrayList<? extends AppServer>()

        ArrayList<Machine> servers = this.getOSLayer().getMachinesByRole(theRole)
        Object theInstance = myHelper.getClassForAppServer(theRole.appServer).newInstance(m_aasdk, this, servers, null, m_bps)
        toReturn.add(theInstance)

        // FIXME: This is a hack.  We need a better way to figure this out...
        if (theRole == Constants.ROLE_TYPE.DXLBROKER) {
            servers = this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.TIESERVER)
            if(servers.size() > 0) {
                theInstance = myHelper.getClassForAppServer(theRole.appServer).newInstance(m_aasdk, this, servers, null, m_bps)
                toReturn.add(theInstance)
            }
            servers = this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.MARSERVER)
            if(servers.size() > 0) {
                theInstance = myHelper.getClassForAppServer(theRole.appServer).newInstance(m_aasdk, this, servers, null, m_bps)
                toReturn.add(theInstance)
            }
        }
        return toReturn
    }

    Config getConfig() {
        return this.m_osLayer.getConfig()
    }

    ArrayList<Extension> getExtensionDeployersForMachine(Machine oneMachine, includeAll=false) {
        ArrayList<Extension> extensions = new ArrayList<Extension>()
        ArrayList<Machine> machines = new ArrayList<Machine>()
        machines.add(oneMachine)
        getExtensionsForMachine(oneMachine).each {
            m_aasdk.Log.Info(it.name)
            m_aasdk.Log.Info(oneMachine.name)
            if(m_aasdk.getConfig().getPodType() == Constants.POD_TYPE.MVISION_EPO_AWS) {
                m_aasdk.Log.Trace("applayeritem version is ${it.version}")
                if(it.outerVersion.contains("Production") && !includeAll) {
                    m_aasdk.Log.Info("we are not adding ${it} extension for checking in to mvision epo since customer choose production ")
                } else {
                    m_aasdk.Log.Info("we are adding ${it}  extension for checking in to epo ")
                    extensions.add(getExtensionDeployerForAppLayerItem(it, machines))
                }
            } else {
                extensions.add(getExtensionDeployerForAppLayerItem(it, machines))
            }
        }
        return extensions
    }

    Extension getExtensionDeployerForAppLayerItem(AppLayerItem appLayerItem, ArrayList<Machine> machines) {
        try {
            // strip out the chars that aren't supported in class names '-', add more as needed
            Object theInstance = new Helper(m_aasdk.Log).getClassForExtension(appLayerItem.artifactId.replace("-", "")).newInstance(m_aasdk, this, appLayerItem, machines, m_bps)
            m_aasdk.Log.Info("Overriding Extension Deployer: ${appLayerItem.artifactId}")
            return theInstance as Extension
        } catch(Exception ex) {
            m_aasdk.Log.Trace(ex.message)
            return new Extension(m_aasdk, this, appLayerItem, machines, m_bps)
        }
    }

    static ArrayList<AppLayerItem> getExtensionsForMachine(Machine oneMachine) {
        ArrayList<AppLayerItem> extensions = new ArrayList<AppLayerItem>()

        oneMachine.getDeploymentItems().each {oneDeploymentItem ->
            ArrayList<AppLayerItem> items = m_aasdk.Config.getAppLayerItemsByDeploymentItem(oneDeploymentItem)
            items.each { oneItem ->
                if(oneItem.deploymentType == Constants.DEPLOYMENT_TYPE.EXTENSION) {
                    ArrayList<AppLayerItem> sameExtension = extensions.findAll { it -> it.artifactId == oneItem.artifactId }
                    if(sameExtension.size() == 0) {
                        m_aasdk.Log.Debug("Adding Extension to checkin list: ${oneItem.artifactId}")
                        extensions.add(oneItem)
                    } else {
                        AppLayerItem existingItem = sameExtension.pop()
                        m_aasdk.Log.Trace("Existing Item:  ${existingItem.artifactId} ${existingItem.artifactVersion}")
                        m_aasdk.Log.Trace("Potential Item: ${oneItem.artifactId} ${oneItem.artifactVersion}")
                        if(m_aasdk.Helper.compareVersions(existingItem.artifactVersion, oneItem.artifactVersion)) {
                            m_aasdk.Log.Debug("Removing item: ${existingItem}")
                            extensions.remove(existingItem)
                            m_aasdk.Log.Debug("Adding item: ${oneItem}")
                            extensions.add(oneItem)
                        }
                    }
                }
            }
        }

        return extensions
    }

    static ArrayList<AppLayerItem> getAppLayerItemsForMachine(Machine oneMachine) {
        ArrayList<AppLayerItem> itemsToReturn = new ArrayList<AppLayerItem>()

        m_aasdk.Log.Trace("Finding appLayerItems for machine: ${oneMachine.getName()}")
        ArrayList<DeploymentItem> machineDeploymentItems = oneMachine.getDeploymentItems()

        // Loop through the deployment items for the requested machine
        machineDeploymentItems.each { oneDeploymentItem ->
            ArrayList<AppLayerItem> myAppLayerItems = m_aasdk.Config.getAppLayerItemsByDeploymentItem(oneDeploymentItem)
            m_aasdk.Log.Info("Inside getAppLayerItemsForMachine()" + myAppLayerItems)

            // loop through all AppLayerItems with the given deployment id, matching on OSType and OSVersion
            myAppLayerItems.each {ali ->
                ArrayList<String> attribsWeRequested = new ArrayList<String>(oneDeploymentItem.attrs)
                ArrayList<String> attribsWeRequestedSecondCopy = new ArrayList<String>(oneDeploymentItem.attrs)

                // insert bitness into deployment item if it is not an artifact and it doesn't have bitness
                if (ali.attrs.contains("32") || ali.attrs.contains("64")) {
                    if(!(oneDeploymentItem.attrs.contains("32") || oneDeploymentItem.attrs.contains("64")) && oneDeploymentItem.ArtifactId == null) {
                        if(oneMachine.getOSBitness() == Constants.BITNESS.X32) {
                            attribsWeRequested.add("32")
                            attribsWeRequestedSecondCopy.add("32")
                        } else {
                            attribsWeRequested.add("64")
                            attribsWeRequestedSecondCopy.add("64")
                        }
                    }
                }

                m_aasdk.Log.Trace("ali: ${ali}")
                boolean allMatch = true

                // OSVersion Match
                // (WIN81, CENTOS6X, MAC109, etc) to the attributes we're trying to match...
                m_aasdk.Log.Trace("Adding ${oneMachine.getOSVersion().getId()} to attribsWeRequested")
                attribsWeRequested.add(oneMachine.getOSVersion().getId())
                // Ensure we match *all* attributes requested in the Machine item
                attribsWeRequested.each {oneAttrib ->
                    if(!ali.attrs.contains(oneAttrib)) {
                        allMatch = false
                    }
                }

                // OSType match
                if(!allMatch) {
                    allMatch = true
                    // Add OSType (WINDOWS, LINUX, MAC) to the attributes we're trying to match...
                    m_aasdk.Log.Trace("Adding ${oneMachine.getOSType().getId()} to attribsWeRequestedSecondCopy")
                    attribsWeRequestedSecondCopy.add(oneMachine.getOSType().getId())
                    // Ensure we match *all* attributes requested in the Machine item
                    attribsWeRequestedSecondCopy.each {oneAttribAgain ->
                        if(!ali.attrs.contains(oneAttribAgain)) {
                            allMatch = false
                        }
                    }
                }

                if(allMatch) {
                    m_aasdk.Log.Trace("Found an AppLayerItem match: ${ali}")
                    itemsToReturn.add(ali)
                }

                attribsWeRequested.removeAll()
                attribsWeRequestedSecondCopy.removeAll()
            }
        }

        m_aasdk.Log.Info("appLayerItems for ${oneMachine.getName()}:")
        itemsToReturn.each {
            m_aasdk.Log.Info(" Item: ${it.getName()} PackageName: ${it.artifactId} version: ${it.version} Type: ${it.deploymentType}")
        }

        return itemsToReturn
    }

    static ArrayList<String> GetExtensionNameFromZip(String extPath) {
        ArrayList<String> extNames = new ArrayList<String>()
        File folder = new File(extPath)
        if (!folder.exists()) {
            m_aasdk.Log.Error("Failed: Path given to get extension name is not correct")
        }

        String fileLoc = folder.getParent()
        String tempLoc = fileLoc + "/temp"

        ArrayList<File> properties = new ArrayList<File>()
        Helper.extractZip(fileLoc, tempLoc)

        new File(tempLoc).traverse(type: FileType.FILES) { x ->
            if (x.name.endsWith('extension.properties')) {
                properties.add(x)
            }
        }
        properties.each { prop ->
            if (prop.exists()) {
                ArrayList<String> lines = prop.readLines()
                lines.each { oneLine ->
                    if (oneLine.contains("extension.name")) {
                        ArrayList<String> extName = oneLine.tokenize("=")
                        extNames.add(extName[1].toString().trim())
                    }
                }
            }

        }
        return extNames
    }

    static ArrayList<String> GetExtensionVersionFromZip(String extPath) {
        ArrayList<String> extNames = new ArrayList<String>()
        File folder = new File(extPath)
        if (!folder.exists()) {
            m_aasdk.Log.Error("Failed: Path given to get extension name is not correct")
        }

        String fileLoc = folder.getParent()
        String tempLoc = fileLoc + "/temp"

        ArrayList<File> properties = new ArrayList<File>()

        Helper.extractZip(fileLoc, tempLoc)

        new File(tempLoc).traverse(type: FileType.FILES) { x ->
            if (x.name.endsWith('extension.properties')) {
                properties.add(x)
            }
        }
        properties.each { prop ->
            if (prop.exists()) {
                ArrayList<String> lines = prop.readLines()
                lines.each { oneLine ->
                    if (oneLine.contains("extension.version")) {
                        ArrayList<String> extVer = oneLine.tokenize("=")
                        extNames.add(extVer[1].toString().trim())
                    }
                }
            }

        }
        return extNames
    }

    private static ArrayList<AppLayerItem> waitForAppLayerItemsOnEndpoint(EPORemoteCommands remoteCommands, Machine systemToWaitFor, ArrayList<AppLayerItem> ali, long timeout = 1200000) {
        long elapsedTimeout = 0
        long startTime = System.currentTimeMillis()

        while(System.currentTimeMillis() < startTime + timeout && ali.size() > 0) {
            ArrayList<AppLayerItem> appLayerItemsFound = new ArrayList<AppLayerItem>()
            ali.each { oneAli ->
                Map argsToMatch = [:]
                argsToMatch.put("productID", oneAli.artifactId)
                argsToMatch.put("productDetectionProductVersion", oneAli.artifactVersion)
                String desiredBranch = remoteCommands.getMasterRepoKeyFromProductCodeAndParameters(oneAli.artifactId, argsToMatch, "packageBranch")
                m_aasdk.Log.Info("branch for ${oneAli.artifactId} and ${oneAli.artifactVersion} is ${desiredBranch}")
                // String desiredBranch = m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(oneAli.artifactId, oneAli.version)
                String productVersionExpectedOnEndpoint = remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(oneAli.artifactId, desiredBranch)
                m_aasdk.Log.Info("getProductVersionFromMasterRepoByProductCodeAndBranch for ${ali.artifactId} on branch ${desiredBranch} returned version ${productVersionExpectedOnEndpoint}")
                String machineName = systemToWaitFor.getName()
                String currentVersionOnEndpoint
                if((oneAli.name == "MA" || oneAli.name == "MA_orbit"|| (oneAli.name == "CWP_Agent" && oneAli.artifactId != "EPOAGENT9000")) && (oneAli.attrs.contains("LINUX") || oneAli.attrs.contains("MLOS") || oneAli.attrs.contains("MAC") || oneAli.attrs.contains("SLOS"))) {
                    currentVersionOnEndpoint = remoteCommands.GetProductVersionByCode(machineName, "EPOAGENT3000")
                } else{
                    currentVersionOnEndpoint = remoteCommands.GetProductVersionByCode(machineName, oneAli.artifactId)
                }
                // TODO: stop using contains as we can end up with false positives
                if(null != currentVersionOnEndpoint) {
                    if(oneAli.skipVersionCheck) {
                        m_aasdk.Log.Warn("appLayerItem.skipVersionCheck was true. Found version ${currentVersionOnEndpoint} on the Endpoint.")
                        appLayerItemsFound.add(oneAli)
                    } else if(currentVersionOnEndpoint.contains(oneAli.version)) {
                        m_aasdk.Log.Trace("Matched on appLayerItem.version: ${ali.version}")
                        appLayerItemsFound.add(oneAli)
                    } else if(null != productVersionExpectedOnEndpoint && currentVersionOnEndpoint.contains(productVersionExpectedOnEndpoint)) {
                        m_aasdk.Log.Trace("Matched on productVersionExpectedOnEndpoint: ${productVersionExpectedOnEndpoint}")
                        appLayerItemsFound.add(oneAli)
                    } else if(currentVersionOnEndpoint.contains(oneAli.artifactVersion)) {
                        m_aasdk.Log.Trace("Matched on appLayerItem.artifactVersion: ${ali.artifactVersion}")
                        appLayerItemsFound.add(oneAli)
                    }
                }
            }
            ali.removeAll(appLayerItemsFound)

            if(ali.size() > 0) {
                ali.each {oneAli ->
                    m_aasdk.Log.Info("Still waiting for ${oneAli.name} ${oneAli.path} on systems: ${systemToWaitFor.name}")
                    Thread.sleep(10000)
                    elapsedTimeout += 10000
                    // Wake remaining machines (every 2.5 minutes) using ePO
                    if((elapsedTimeout % 150000L) == 0L) {
                        // Wake all remaining systems via ePO.
                        remoteCommands.WakeUpAgent(systemToWaitFor.name, 3)
                    } else if((elapsedTimeout % 120000L) == 0L) {
                        m_aasdk.Log.Debug("Asking for prop collection machine: ${systemToWaitFor.getName()}")
                        systemToWaitFor.cmdAgentCollectProperties()
                    } else if((elapsedTimeout % 60000L) == 0L) {
                        m_aasdk.Log.Debug("Waking machine: ${systemToWaitFor.getName()}")
                        systemToWaitFor.cmdAgentCheckPolicies()
                        Thread.sleep(100)
                        systemToWaitFor.cmdAgentEnforcePolicies()
                    }
                }
            } else {
                m_aasdk.Log.Info("Everything should be deployed for ${systemToWaitFor.name}")
                m_aasdk.Log.Info("  ${appLayerItemsFound.collect {it.getName()}}")
            }
        }

        return ali
    }

    boolean productInstallOrUpgrade(String productCode, String branch, String clientNames, String taskName = null, boolean install = true, Map<String, String> deployPackageActions = null) {
        Map <String,Map> productCodesAndActions = [:]
        productCodesAndActions.put(productCode, ["branch": branch, "install": install])
        if(deployPackageActions != null) {
            productCodesAndActions.get(productCode).putAll(deployPackageActions)
        }
        return productInstallOrUpgrade(productCodesAndActions, clientNames, taskName)
    }

    boolean productInstallOrUpgrade(Map <String,Map> productCodesAndActions,  String clientNames, String taskName = null) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)
        Map<String,Map> productCodeVersions = [:]
        int retries = 3

        productCodesAndActions.each {oneProductCode, actions ->
            Map<String, String> argsToMatch = [:]
            String branch = actions.get("branch")
            if(actions.containsKey("retries")) {
                retries = Integer.valueOf(actions.get("retries"))
            }

            argsToMatch.put("productID", oneProductCode)
            argsToMatch.put("packageBranch", branch)

            String productVersion = remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(oneProductCode, branch, true)
            String productID = remoteCommands.getMasterRepoKeyFromProductCodeAndParameters(oneProductCode, argsToMatch, "productID")

            if((productVersion == null) || (productID == null) || (productVersion == "") || (productID == "")) {
                m_aasdk.Log.Error("Failed to get product version for given ${oneProductCode} and ${branch}")
                return false
            }

            String productCodeAndVersion = productID + ":" + productVersion
            productCodeVersions.put(productCodeAndVersion, actions)

            m_aasdk.Log.Debug("product code version for ${oneProductCode} is ${productCodeAndVersion}")
        }

        if(taskName == null) {
            m_aasdk.Log.Info("client task name is ${taskName}")
            taskName = clientNames + productCodeVersions.keySet().collect().join(",")
        }

        //check if  task already exists and if it does, then delete it
        String taskId = remoteCommands.getClientTaskId(taskName)
        if(taskId != null) {
            m_aasdk.Log.Info("${taskName} with id ${taskId} already exists so it will be deleted before attempting to create the new deployment task")
            if(!remoteCommands.deleteClientTask(taskId)){
                m_aasdk.Log.Error("failed to delete deployment task ${taskName}, task ID:  ${taskId}")
                return false
            }
        }


        boolean status = remoteCommands.createClientTask("EPOAGENTMETA", "Product Deployment", taskName, productCodeVersions)

        if(!status) {
            m_aasdk.Log.Error("creation of client task failed")
            return false
        } else {
            status = remoteCommands.runClientTask(taskName, clientNames, "EPOAGENT3000", retries)
            if(!status){
                m_aasdk.Log.Error("FAILED: Installation or upgrade of product ${productCodeVersions.collect().join(",")} on ${clientNames} didn't succeed")
                return false
            }
        }


        return true

    }

    boolean productUpdate(String productCodetoUpdate, String clientNames, String taskName = null) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, this.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)
        if (productCodetoUpdate.contains(".PATCH") || productCodetoUpdate.contains("_PATCH")) {
            productCodetoUpdate = productCodetoUpdate.replace("PATCH", "")[0..-2]
        }

        String productVersion = remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(productCodetoUpdate, null, true)

        if(productVersion == null) {
            m_aasdk.Log.Info("Product version ${productCodetoUpdate} need to be installed in ePO before product update")
            return false
        }

        if(taskName == null){
            taskName = productCodetoUpdate + ":" + productVersion
        }
        boolean status = remoteCommands.createProductUpdateTask("EPOAGENTMETA", "Product Update", productCodetoUpdate, taskName)

        if(!status) {
            m_aasdk.Log.Error("creation of client task failed")
            return false
        } else {
            status = remoteCommands.runClientTask(taskName, clientNames )
        }

        if(!status) {
            m_aasdk.Log.Info("FAILED: Update of product ${productCodetoUpdate} on ${clientNames} didn't succeed")
            return false
        }
        return true

    }

    static writePodBuildResultsFile(HashMap results,String fileName = "podBuildResults.json", boolean delete = false) {

        File resultsPath = new File(Config.getAutomationDir() + "\\${fileName}")
        if(delete && resultsPath.exists()){
            resultsPath.delete()
        }

        //println "debug:::::" + JsonOutput.prettyPrint(JsonOutput.toJson(list).toString())
        results.each {k, v ->
            if(resultsPath.exists()) {
                resultsPath.append("\n${k}:${v}\n")
            } else {
                resultsPath.write("${k}:${v}\n")
            }
        }
    }

    ArrayList<Constants.ROLE_TYPE> getEpoListRoleType(boolean all = true) {
        ArrayList<Constants.ROLE_TYPE> roles = new ArrayList<Constants.ROLE_TYPE>()
        roles.add(Constants.ROLE_TYPE.EPO)
        return roles
    }

    boolean packageListCompare(ArrayList<String> jsonPkgList, ArrayList<String> ePOpkgList) {

        boolean pkgMissing = false
        for(int i = 0; i < jsonPkgList.size(); i++) {
            if(!ePOpkgList.contains(jsonPkgList.get(i))) {
                pkgMissing = true
                m_aasdk.Log.Error("Product version missing(Json version) : ePOVersion: ${ePOpkgList} does not contain JsonVersion: ${jsonPkgList.get(i)}")
                // m_errorMessages.add("Product version missing(Json version) : ePOVersion: ${ePOpkgList} does not contain JsonVersion: ${jsonPkgList.get(i)}")
            }
        }
        for(int i = 0; i < ePOpkgList.size(); i++) {
            if(!jsonPkgList.contains(ePOpkgList.get(i))) {
                m_aasdk.Log.Warn("Product version missing(Json version) : jsonVersion: ${jsonPkgList} does not contain ePOVersion: ${ePOpkgList.get(i)}")
            }
        }

        if(pkgMissing) {
            return false
        }
        return true
    }

    static boolean updateAASDKServiceIPs(String ctrlFqdn = "localhost") {
        boolean toRet = false
        try {
            def http = new AASDKHTTPBuilder("http://${ctrlFqdn}:7071/")
            http.post(path: '/v1/Job/UpdateIpAddresses')
                {resp ->
                    toRet = resp.entity.content.text.toString().asBoolean()
                }
            m_aasdk.Log.Trace("Response from updateAASDKServiceIPs is ${toRet}")
        }
        catch(Exception ex) {
            if (ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Warn("ConnectTimeoutException PodCreation.updateAASDKServiceIPs() ${m_aasdk.Config.getJobGuid()}")
            }
            m_aasdk.Log.Error("Error calling UpdateIpAddresses on service. ${ex.toString()}")
        }
        return toRet
    }
}



