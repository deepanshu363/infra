package com.mcafee.mis.aasdk.app.environment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.DeploymentItem
import com.mcafee.mis.aasdk.app.applications.BStar
import com.mcafee.mis.aasdk.app.applications.CDABase
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.Network
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.mcafee.mis.aasdk.os.remoting.NRAgent
import groovy.json.JsonBuilder
import com.mcafee.mis.aasdk.common.AASDKHTTPBuilder
import groovyx.net.http.HTTPBuilder
import groovyx.net.http.HttpResponseException
import groovyx.net.http.Method
import net.sf.json.JSONObject
import org.apache.http.conn.ConnectTimeoutException

import static groovyx.net.http.ContentType.TEXT
import static groovyx.net.http.ContentType.JSON

/**
 * Class to configure and cleanup the CDA environment
 */
class CDA_ON_CDA extends Environment {
    boolean checksFailed

    CDA_ON_CDA(Core aasdk, AppLayer appLayer) {
        super(aasdk, appLayer)
        podType = Constants.POD_TYPE.CDA_ON_CDA
    }

    AppLayerItem getCDAPortalItem() {

        if (m_aasdk.Config.isStageUpgrade()) {
            return m_aasdk.Config.getAppLayerItemsByName("CDA_Portal").find { return it.artifactId.contains("ePortalZipStage") }
        } else if (m_aasdk.Config.isProdUpgrade()) {
            return m_aasdk.Config.getAppLayerItemsByName("CDA_Portal").find { return it.artifactId.contains("ePortalZipProd") }
        } else {
            return m_aasdk.Config.getAppLayerItemsByName("CDA_Portal").find{ return it.artifactId.contains("ePortalZipNightly") }
        }
    }

    ArrayList<AppLayerItem> getAppLayerItemsForUpgrade() {
        ArrayList<AppLayerItem> appItems = new ArrayList<AppLayerItem>()
        appItems.add(getCDAPortalItem())
        // Include JobQueueManager if it was asked for.
        if(m_aasdk.Config.getAppLayerItemsByArtifactId("JobQueueManager").size() > 0) {
            appItems.add(m_aasdk.Config.getAppLayerItemsByArtifactId("JobQueueManager").get(0))
        }
        if(!m_aasdk.Config.getAppLayerItemsByName("ResourceManager").isEmpty()) {
            appItems.add(m_aasdk.Config.getAppLayerItemsByName("ResourceManager").get(0))
        }
        if(!m_aasdk.Config.getAppLayerItemsByName("BStar").isEmpty()) {
            appItems.add(m_aasdk.Config.getAppLayerItemsByArtifactId("BASR").get(0))
            appItems.add(m_aasdk.Config.getAppLayerItemsByArtifactId("BAX").get(0))
            appItems.add(m_aasdk.Config.getAppLayerItemsByArtifactId("BLS").get(0))
        }
        if(!m_aasdk.Config.getAppLayerItemsByName("BASRContent").isEmpty()) {
            appItems.add(m_aasdk.Config.getAppLayerItemsByName("BASRContent").get(0))
        }
        if(!m_aasdk.Config.getAppLayerItemsByName("AASDKbld").isEmpty()) {
            appItems.add(m_aasdk.Config.getAppLayerItemsByName("AASDKbld").get(0))
        }
        if(!m_aasdk.Config.getAppLayerItemsByArtifactId("NodeProv").isEmpty()) {
            appItems.add(m_aasdk.Config.getAppLayerItemsByArtifactId("NodeProv").get(0))
        }

        if(!m_aasdk.Config.getAppLayerItemsByArtifactId("CAAS").isEmpty()) {
            appItems.add(m_aasdk.Config.getAppLayerItemsByArtifactId("CAAS").get(0))
        }

        if(!m_aasdk.Config.getAppLayerItemsByArtifactId("PDSProv").isEmpty()) {
            appItems.add(m_aasdk.Config.getAppLayerItemsByArtifactId("PDSProv").get(0))
        }
        return appItems
    }

    protected ArrayList<DeploymentItem> getJMSDeploymentItems() {
        ArrayList<DeploymentItem> deploymentItems = new ArrayList<DeploymentItem>()

        ArrayList<AppLayerItem> appItems = getAppLayerItemsForUpgrade()

        appItems.each { appItem ->
            deploymentItems.add(new DeploymentItem(appItem.artifactId, appItem.cDAProductId, "Application", appItem.attrs))
        }

        return deploymentItems
    }

    protected ArrayList<DeploymentItem> getCAASDeploymentItems() {
        ArrayList<DeploymentItem> deploymentItems = new ArrayList<DeploymentItem>()
        AppLayerItem appLayerItem = m_aasdk.Config.getAppLayerItemsByArtifactId("CAAS").get(0)
        deploymentItems.add(new DeploymentItem(appLayerItem.artifactId, appLayerItem.cDAProductId, "Application", appLayerItem.attrs))
        return deploymentItems
    }

    ArrayList<Machine> getDBsForEnvironment() {
        ArrayList<Machine> dbs = new ArrayList<Machine>()

        String hostName =  m_aasdk.Config.getJmsHost().tokenize(".")[0]
        if (Config.isStageOrProdUpgrade()) {
            hostName = hostName.toUpperCase().replace("APP", "SQL")
        } else {
            hostName = hostName.toUpperCase().replace("JMS", "SQL")
        }
        MachineInfo machineInfo = new MachineInfo(hostName, "2K16", ROLE_TYPE.DATABASE)
        machineInfo.provisioning = Constants.PROVISION_TYPE.VSPHERE
        machineInfo.ipStack = Constants.IPSTACK.DUAL_STACK
        machineInfo.setDeploymentItems(getJMSDeploymentItems())

        String vcFqdn = m_aasdk.Config.getVCenterHostname()
        Machine machine = new Machine(m_aasdk, machineInfo)
        m_aasdk.Log.Info("Adding DB host ${machine.name}")
        dbs.add(machine)

        if (dbs.size() < 1) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to find any DB machines in the environment.")
        }

        return dbs
    }

    void addNetworksForEnvironment() {
        if(Config.getPodType() == Constants.POD_TYPE.STAGE_UPGRADE || Config.getPodType() == Constants.POD_TYPE.PROD_UPGRADE) {
            def vLANsToAdd = ["VLAN409", "VLAN3667", "VLAN3684"]
            int networkId = 14
            vLANsToAdd.each {networkName ->
                Network network = new Network()
                network.Name = networkName
                if(networkName.equalsIgnoreCase("vlan409")) {
                    network.Type = Constants.NETWORK_TYPE.CDA_IPv4
                } else {
                    network.Type = Constants.NETWORK_TYPE.CDA_DUAL
                }
                network.Automation = true
                network.Id = networkId
                m_aasdk.Config.addToNetworks(network)
                networkId++
            }
        }
    }

    ArrayList<Machine> getJMSsForEnvironment() {
        ArrayList<Machine> jmss = new ArrayList<Machine>()

        String hostName =  m_aasdk.Config.getJmsHost().tokenize(".")[0]
        MachineInfo machineInfo = new MachineInfo(hostName, "2K16", ROLE_TYPE.INTEROPJMS)
        machineInfo.provisioning = Constants.PROVISION_TYPE.VSPHERE
        machineInfo.ipStack = Constants.IPSTACK.DUAL_STACK
        machineInfo.setDeploymentItems(getJMSDeploymentItems())

        String vcFqdn = m_aasdk.Config.getVCenterHostname()
        Machine machine = new Machine(m_aasdk, machineInfo)
        m_aasdk.Log.Info("Adding JMS host ${machine.name}")
        jmss.add(machine)

        if (jmss.size() < 1) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to find any JMS machines in the environment.")
        }

        return jmss
    }

    MachineInfo populateJMAMachineInfo(String name, ROLE_TYPE roleType) {
        MachineInfo machineInfo = new MachineInfo(name, "2K16", roleType)
        machineInfo.provisioning = Constants.PROVISION_TYPE.VSPHERE
        machineInfo.ipStack = Constants.IPSTACK.DUAL_STACK
        //machineInfo.setDeploymentItems(getJMADeploymentItems())
        return machineInfo
    }

    MachineInfo populateCAASMachineInfo(String name, ROLE_TYPE roleType) {
        MachineInfo machineInfo = new MachineInfo(name, "RHEL82", roleType,Constants.OSTYPE.LINUX )
        machineInfo.provisioning = Constants.PROVISION_TYPE.VSPHERE
        machineInfo.os_version = Constants.OSVERSION.REDHAT8X
        machineInfo.ipStack = Constants.IPSTACK.DUAL_STACK
        machineInfo.setIpAddress(m_aasdk.Config.getCaasFQDN(m_aasdk.Config.getJmsHost()))
        machineInfo.setDeploymentItems(getCAASDeploymentItems())
        return machineInfo
    }

    MachineInfo populateBStarMachineInfo(String name, ROLE_TYPE roleType) {
        MachineInfo machineInfo = new MachineInfo(name, "2K16", roleType)
        machineInfo.provisioning = Constants.PROVISION_TYPE.VSPHERE
        machineInfo.ipStack = Constants.IPSTACK.DUAL_STACK
        return machineInfo
    }

    ArrayList<Machine> getJMAsForEnvironment() {
        ArrayList<Machine> jmas = new ArrayList<Machine>()
        String podNumber = null
        if (!m_aasdk.Config.isStageOrProdUpgrade()) {
            podNumber = m_aasdk.Config.getPodNumber(true)
        }

        m_aasdk.Log.Info("JMAS to add: ${m_aasdk.Config.numberOfJmasForInfrastructure()}")
        for (Integer i = 1; i <= m_aasdk.Config.numberOfJmasForInfrastructure(); i++) {
            String name = m_aasdk.Config.getJmaHostName(i, m_aasdk.Config.getJmsHost(), podNumber)
            m_aasdk.Log.Info("Adding JMA host ${name}")
            String vcFqdn = m_aasdk.Config.getVCenterHostname()
            Machine machine = new Machine(m_aasdk, populateJMAMachineInfo(name, ROLE_TYPE.INTEROPJMA))
            jmas.add(machine)
        }

        if (jmas.size() < 1) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to find any JMA machines in the environment.")
        }

        return jmas
    }

    ArrayList<Machine> getREAPERsForEnvironment() {
        ArrayList<Machine> rprs = new ArrayList<Machine>()
        String podNumber = null
        if (!m_aasdk.Config.isStageOrProdUpgrade()) {
            podNumber = m_aasdk.Config.getPodNumber(true)
        }

        m_aasdk.Log.Info("REAPERS to add: ${m_aasdk.Config.numberOfReapersForInfrastructure()}")
        for (Integer i = 1; i <= m_aasdk.Config.numberOfReapersForInfrastructure(); i++) {
            String name = m_aasdk.Config.getReaperHostName(i, m_aasdk.Config.getJmsHost(), podNumber)
            m_aasdk.Log.Info("Adding REAPER host ${name}")
            String vcFqdn = m_aasdk.Config.getVCenterHostname()
            Machine machine = new Machine(m_aasdk, populateJMAMachineInfo(name, ROLE_TYPE.INTEROPREAPER))
            rprs.add(machine)
        }

        if (rprs.size() < 1) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to find any REAPER machines in the environment.")
        }

        return rprs
    }

    ArrayList<Machine> getCAASForEnvironment() {
        ArrayList<Machine> caasServers = new ArrayList<Machine>()

        if (!m_aasdk.Config.isStageOrProdUpgrade()) {
            m_aasdk.Log.Debug("this is not a Stage/Prod upgrade, so there are no CAAS servers to upgrade")
            return caasServers
        }

        //we need the hostname for the NRA deployment
        String name = m_aasdk.Config.getCaasHostname(m_aasdk.Config.getJmsHost())
        m_aasdk.Log.Info("Adding  CAAS host ${name}")
        Machine machine = new Machine(m_aasdk, populateCAASMachineInfo(name, ROLE_TYPE.INTEROPCAAS))
        caasServers.add(machine)

        if (caasServers.size() < 1) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to find any CAAS machines in the environment.")
        }
        return caasServers
    }

    ArrayList<Machine> getBStarForEnvironment() {
        ArrayList<Machine> bStarServers = new ArrayList<Machine>()

        if (!m_aasdk.Config.isStageOrProdUpgrade()) {
            m_aasdk.Log.Debug("this is not a Stage/Prod upgrade, so there are no BStar servers to upgrade")
            return bStarServers
        }

        //we need the hostname for the NRA deployment and clearing the BASR cache
        String name = m_aasdk.Config.getBStarHostname()
        m_aasdk.Log.Info("Adding BStar host ${name}")
        Machine machine = new Machine(m_aasdk, populateBStarMachineInfo(name, ROLE_TYPE.INTEROPBSTAR))
        bStarServers.add(machine)

        if (bStarServers.size() < 1) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to find any BStar machines in the environment.")
        }
        return bStarServers
    }

    Map<String, String> getCurrentVersions(ArrayList<Machine> jmss, ArrayList<Machine> jmas, ArrayList<Machine> rprs, ArrayList<Machine> caasServers) {
        Map<String, String> currentVersions = [:]

        // get versions for RM, BASR, BAX, BLS, ePortal, CAAS
        // Include JobQueueManager if it was asked for.
        if(m_aasdk.Config.getAppLayerItemsByArtifactId("JobQueueManager").size() > 0) {
            currentVersions["JobQueueManager"] = appLayer.deployerLoader.GetApplicationForAppLayerItem((m_aasdk.Config.getAppLayerItemsByArtifactId("JobQueueManager").getAt(0)), jmss).getDeployedVersion()
        }
        currentVersions["ResourceManager"] = appLayer.deployerLoader.GetApplicationForAppLayerItem((m_aasdk.Config.getAppLayerItemsByName("ResourceManager").getAt(0)), jmss).getDeployedVersion()
        if(!m_aasdk.Config.getAppLayerItemsByName("BStar").isEmpty()) {
            HashMap<String,String> BStarAppVersions = new BStar(m_aasdk, appLayer, null, null, false).getBStarVersions()

            currentVersions["BASR"] = BStarAppVersions["BASR"]
            currentVersions["BAX"] = BStarAppVersions["BAX"]
            currentVersions["BLS"] = BStarAppVersions["BLS"]
            currentVersions["BASRContentZip"] = BStarAppVersions["BASRContent"]
        }

        currentVersions["CDA_Portal"] = appLayer.deployerLoader.GetApplicationForAppLayerItem((m_aasdk.Config.getAppLayerItemsByName("CDA_Portal").getAt(0)), jmss).getDeployedVersion()

        // determine if the AASDK version is the requested version
        currentVersions["AASDKbld"] = appLayer.deployerLoader.GetApplicationForAppLayerItem((m_aasdk.Config.getAppLayerItemsByName("AASDKbld").getAt(0)), (jmas + rprs) as ArrayList<Machine>).getDeployedVersion()

        // determine if the NPS version is the requested version
        currentVersions["PDS-NPS"] = appLayer.deployerLoader.GetApplicationForAppLayerItem((m_aasdk.Config.getAppLayerItemsByArtifactId("NodeProv").getAt(0)), (jmas + rprs) as ArrayList<Machine>).getDeployedVersion()
        currentVersions["PDSProv"]  = appLayer.deployerLoader.GetApplicationForAppLayerItem((m_aasdk.Config.getAppLayerItemsByArtifactId("PDSProv").getAt(0)),jmas).getDeployedVersion()

        if(caasServers.size() > 0) {
            currentVersions["CAAS"]  = appLayer.deployerLoader.GetApplicationForAppLayerItem((m_aasdk.Config.getAppLayerItemsByArtifactId("CAAS").getAt(0)),caasServers).getDeployedVersion()
        }

        return currentVersions
    }

    boolean stopServices(ArrayList<Machine> machs, ArrayList<CDABase> upgraders) {
        boolean overallResult = true

        machs.each {mach ->
            if(mach.role != Constants.ROLE_TYPE.INTEROPCAAS ) {
                upgraders.each {upgrader ->
                    if(upgrader.appLayerItem.artifactId != "CAAS" && null != upgrader.getServiceName()) {
                        if(!mach.stopService(upgrader.getServiceName(), 600)) {
                            overallResult = false
                            m_aasdk.Log.Error("Failed to stop the service: ${upgrader.getServiceName()}")
                        }
                    }
                }
            } else {
                ArrayList<CDABase> toUpdate
                if(mach.role == Constants.ROLE_TYPE.INTEROPCAAS) {
                    toUpdate = upgraders.findAll {it.appLayerItem.artifactId == "CAAS"}
                }
                if(toUpdate != null) {
                    toUpdate.each {upgrader ->
                        if(upgrader != null && null != upgrader.getServiceName()) {
                            if(!mach.stopService(upgrader.getServiceName(), 600)) {
                                overallResult = false
                                m_aasdk.Log.Error("Failed to stop the service: ${upgrader.getServiceName()}")
                            }
                        }
                    }
                }
            }
        }

        return overallResult
    }

    boolean updateAASDKDefaultWorkerExecutable(String pathToNjtBat) {
        CDA cda = new CDA(m_aasdk)
        if (!cda.updateCDADefaultsRecord("AASDK_Default_Worker_Executable", pathToNjtBat, "NA")) {
            m_aasdk.Log.Warn("Failed to update AASDKDefaultWorkerExecutable")
            return false
        }
        return true
    }

    boolean updateNjtBatFileOnRpr(Machine rpr, String sourceNjt, String destNjt, String aasdkDir) {
        File njtBat = new File(sourceNjt)
        String replaceStr = "java.exe -cp ..\\\\${aasdkDir}\\\\libs\\\\bcprov-jdk15on-157.jar;..\\\\${aasdkDir}\\\\AASDK-all.jar com.mcafee.mis.aasdk.PodCreation --propsFile %1.json --jqmFqdn %2 --task %3 --jobQueueStepId %4 --outputFile workOutput.json"

        String contents = njtBat.getText()
        contents = contents.replaceAll(/java.exe -cp.*PodCreation.*/, replaceStr)
        njtBat.setText(contents)
        m_aasdk.Log.Info("Updated ${sourceNjt} file to use latest jars from ${aasdkDir} on ${rpr.name}")
        if(!rpr.uploadFile(sourceNjt, destNjt)) {
            m_aasdk.Log.Error("Failed to upload njt.bat to ${destNjt} on ${rpr.name}")
            return false
        }
        m_aasdk.Log.Info("Uploaded njt.bat to ${destNjt} on ${rpr.name}")
        return true
    }

    boolean enterMaintenanceMode() {
        try {
            m_aasdk.Log.Info("Entering Maintenance Mode")
            CDA cda = new CDA(m_aasdk)
            if (!cda.enableEportalMaintenanceMode()) {
                m_aasdk.Log.Warn("Failed to put ePortal in maintenance mode")
                return false
            }
            m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "ePortal is in maintenance mode.")
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Failed to put the environment in maintenance mode")
            m_aasdk.Log.Warn(ex.message)
            m_aasdk.Log.Trace(ex.printStackTrace())
            return false
        }
        m_aasdk.Log.Info("ePortal is now in maintenance mode")
        return true
    }

    /* This method is now being called only by the Full Restore code path */
    boolean pauseWork() {
        try {
            CDA cda = new CDA(m_aasdk)
            // always pause resource manager
            if(!cda.pauseRMAllocations(m_aasdk.Config.getJmsHost())) {
                return false
            }

            // For Full Restore, disable workers.
            if(!cda.disableWorkers(m_aasdk.Config.getJmsHost())) {
                m_aasdk.Log.Warn("Failed to disable workers")
                return false
            }


            if(m_aasdk.Config.isStageOrProdUpgrade()) {
                if(!cda.SetCAASWork(m_aasdk.Config.getCaasFQDN(m_aasdk.Config.getJmsHost()), true)) {
                    m_aasdk.Log.Warn("Failed to pause work on CAAS server")
                    return false
                }
            }
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Failed to pause work")
            m_aasdk.Log.Warn(ex.message)
            m_aasdk.Log.Trace(ex.printStackTrace())
            return false
        }
        m_aasdk.Log.Info("Successfully paused work for applicable components")
        return true
    }

    boolean getCAASUpgradeReadyStatus() {
        boolean ret = false

        //http://<caas fqdn>:9098/caas/v1/WorkStatus
        HTTPBuilder client = new HTTPBuilder("http://${m_aasdk.Config.getCaasFQDN(m_aasdk.Config.getJmsHost())}:${CDABase.caasPort}/caas/v1/WorkStatus")
        JSONObject result = null
        try {
            client.get(contentType: JSON) {resp, reader ->
                result = reader //IOUtils.toString(reader)
                if(resp.statusLine.statusCode != 200) {
                    m_aasdk.Log.Warn(resp.statusLine.toString())
                    m_aasdk.Log.Warn("getCAASUpgradeReadyStatus() Response: ${result}")
                } else {
                    m_aasdk.Log.Debug("getCAASUpgradeReadyStatus() Received http code ${resp.statusLine.statusCode}")
                    m_aasdk.Log.Debug("getCAASUpgradeReadyStatus() Response: ${result}")
                    ret = result["Upgrade_Ready"]
                }
            }
        } catch (ConnectException ex) {
            m_aasdk.Log.Warn("getCAASUpgradeReadyStatus() ConnectException caught")
            m_aasdk.Log.Warn(ex.getMessage())
        } catch (ex) {
            m_aasdk.Log.Warn("getCAASUpgradeReadyStatus() Exception caught")
            m_aasdk.Log.Warn(ex.getMessage())
        }
        return ret
    }

    Map<String, Integer> getRunningWorkCount() {
        Map runningJobs = new HashMap<String, Integer>()

        // Call <jms machine>:9090/api/v1/Worker and parse out currentWorkCount to get running JMA's and REAPER's
        List theWorkers = m_aasdk.Helper.getJqmData(m_aasdk.Config.getJmsHost(), "Worker", "", [:])
        theWorkers.each {worker ->
            if(worker.get("currentWorkCount") > 0) {
                m_aasdk.Log.Trace("Worker id: ${worker.get("id")}, url: ${worker.get("url")} of type ${worker.get("types")} has current work count: ${worker.get("currentWorkCount")}.")
                runningJobs.put(worker.get("url"), worker.get("currentWorkCount"))
            }
        }

        return runningJobs
    }

    boolean waitForIdleWorkers() {
        // Wait upto 60 mins for the Prov and Destroy jobs to be done
        long startTime = System.currentTimeMillis()
        long currentTime = startTime
        long waitTime = Constants.minutesToMilliseconds(60)
        Map<String, Integer> runningWorkCount = getRunningWorkCount()
        while (runningWorkCount.size() > 0 && currentTime - startTime < waitTime) {
            runningWorkCount.each { key, val ->
                m_aasdk.Log.Debug("Waiting for worker ${key} to finish ${val} jobs.")
            }
            Thread.sleep(60000)
            runningWorkCount = getRunningWorkCount()
            if(runningWorkCount.size() > 0) {
                currentTime = System.currentTimeMillis()
            }
        }

        if (currentTime - startTime < waitTime) {
            m_aasdk.Log.Info("JQM workers have processed all jobs, activeWorkCount for every active worker is now set to zero.")
            return true
        }
        m_aasdk.Log.Error("Waited 60 minutes for PROV and DESTROY jobs to complete. Exiting.")
        return false
    }

    boolean waitForCAASUpgradeReady() {
        // Wait upto 60 mins for the CAAS to be upgrade ready
        long startTime = System.currentTimeMillis()
        long currentTime = startTime
        long waitTime = Constants.minutesToMilliseconds(60)
        boolean readyStatus = getCAASUpgradeReadyStatus()
        while (!readyStatus && currentTime - startTime < waitTime) {
            m_aasdk.Log.Debug("Waiting for CAAS to be ready for update")
            Thread.sleep(60000)
            readyStatus = getCAASUpgradeReadyStatus()
            if(!readyStatus) {
                currentTime = System.currentTimeMillis()
            }
        }

        if (currentTime - startTime < waitTime) {
            m_aasdk.Log.Info("CAAS is now ready for update")
            return true
        }
        m_aasdk.Log.Error("Waited 60 minutes for CAAS to be ready for update.")
        return false
    }



    // TODO: PAD: P2: Remove this. These DB's no longer exist and CDA DB is backed up when ePortal is deployed.
    boolean backupDBs(ArrayList<Machine> dbs) {
        boolean backupResult = true
        dbs.each { db ->
            backupResult &= backupDatabase(db, "BLS")
            backupResult &= backupDatabase(db, "MISPortal")
        }
        return backupResult
    }

    boolean exitMaintenanceMode() {
        try {
            m_aasdk.Log.Info("Exiting Maintenance Mode")
            CDA cda = new CDA(m_aasdk)

            if(m_aasdk.Config.isProdUpgrade()) {
                m_aasdk.Log.Info("This is a Prod Upgrade and with validation pending, we're not taking ePortal out of maintenance mode.")
                m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Skip taking ePortal out of maintenance mode. This is a Prod upgrade pending validation.")
            } else {
                m_aasdk.Log.Info("Taking ePortal out of maintenance mode")
                if (!cda.disableEportalMaintenanceMode()) {
                    m_aasdk.Log.Warn("Failed to take ePortal out of maintenance mode")
                    return false
                }
                m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "ePortal is out of maintenance mode.")
                m_aasdk.Log.Info("ePortal is out of maintenance mode")
            }
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Failed to exit maintenance mode")
            m_aasdk.Log.Warn(ex.message)
            return false
        }
        return true
    }

    boolean resumeWork() {
        try {
            CDA cda = new CDA(m_aasdk)
            // resume resource reservations
            m_aasdk.Log.Info("Resuming RM Allocations")
            if (!cda.resumeRMAllocations(m_aasdk.Config.getJmsHost())) {
                return false
            }

            m_aasdk.Log.Info("Taking JQM out of maintenance mode")
            // For Bits only upgrade, exit JQM MM. For Full Restore, enable workers instead.
            if (m_aasdk.Config.isEnvRestore()) {
                if(!cda.enableWorkers(m_aasdk.Config.getJmsHost())) {
                    m_aasdk.Log.Warn("Failed to enable workers")
                    return false
                }
            } else {
                if(!cda.exitJqmMaintenanceMode()) {
                    m_aasdk.Log.Warn("Failed to take JQM out of maintenance mode")
                    return false
                }
            }

            if(m_aasdk.Config.isStageOrProdUpgrade()) {
                if(!cda.SetCAASWork(m_aasdk.Config.getCaasFQDN(m_aasdk.Config.getJmsHost()), false)) {
                    m_aasdk.Log.Warn("Failed to resume work on CAAS server")
                    return false
                }
            }
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Failed to resume work")
            m_aasdk.Log.Warn(ex.message)
            return false
        }
        m_aasdk.Log.Info("Successfully resumed work for RM, JQM and CAAS")
        return true
    }

    boolean startRPRs(ArrayList<Machine> rprs) {
        rprs.each { jma ->
            jma.listDirectories(m_aasdk.Config.getAutomationDir()).each { subDir ->
                if (subDir.matches(/.*JMA[0-9][0-9]/)) {
                    String startCmd = "cd ${subDir} & start StartWorker.bat"
                    AResult result = jma.executeAsync(startCmd, 450, true)
                    result = jma.waitForExecuteAsync(result.PID, result.StartTime, 450)

                    if (!(result.exitCode == 0)) {
                        m_aasdk.Log.Error("Unable to restart the JMA on: ${jma.name} in ${subDir}")
                    }
                }
            }
        }
        return true
    }

    boolean prepareForDatabaseRestore(){
        try {
            CDA cda = new CDA(m_aasdk)
            if (cda.prepareRMUpgrade(m_aasdk.Config.getJmsHost())) {
                return true
            }
            m_aasdk.Log.Warn("Failed to prepare RM for database restore")
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Failed to prepare RM for database restore")
            m_aasdk.Log.Warn(ex.message)
            m_aasdk.Log.Trace(ex.printStackTrace())
        }
        return false
    }

    boolean backupDatabase(Machine machine, String database){
        String backupLocation = "c:\\cda_upgrade_backup\\SQL_backups\\"
        if(!machine.dirExists(backupLocation)) {
            AResult result = machine.execute("mkdir ${backupLocation}", 600, true)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("failed to create SQL backup folder: ${backupLocation}.")
                return false
            }
        }

        String targetPath = m_aasdk.Config.getAutomationDir() + "\\sqlBackup_${database}.txt"
        File sqlFile = new File(targetPath)
        String sqlQuery = "USE master;\n" +
                "GO\n" +
                "BACKUP DATABASE ${database}\n" +
                "TO DISK = '${backupLocation}${database}_full.bak'\n" +
                "WITH FORMAT,\n" +
                "MEDIANAME = 'Z_SQLServerBackups',\n" +
                "NAME = 'Full Backup of ${database}'," +
                "COMPRESSION;\n" +
                "GO"

        m_aasdk.Log.Debug("sqlquery is \n" + sqlQuery)
        sqlFile.write(sqlQuery)
        if(!machine.uploadFile(sqlFile.parent, m_aasdk.Config.getAutomationDir(), sqlFile.name)) {
            m_aasdk.Log.Error("Unable to upload sql file ${targetPath} to db server")
            return false
        }
        boolean ePortalUser = false
        if(database == "MISPortal"){
            ePortalUser = true
        }

        if(!executeSQLQuery(machine, targetPath, "master", ePortalUser, 1500)) {
            m_aasdk.Log.Error("database backup failed")
            return false
        }
        return true
    }

    boolean executeSQLQuery(Machine dbMachine, String sqlPath, String dbName = "master", boolean ePortalUser = false, int timeOut = 600){
        Credential dbCreds
        if(ePortalUser){
            dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALDATABASE)
        } else {
            dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
        }
        return Helper.executeSQLQuery(dbMachine, dbCreds, sqlPath, dbName, timeOut)
    }

    /**
     * Run NRA commands and get output using copyfile NRA api i.e no SMB dependency via readAsyncLogFile()
     * @param nraAgent
     * @param cmd
     * @param timeOut
     * @return AResult
     */
    AResult executeAsync(NRAgent nraAgent, String cmd, int timeOut=60) {
        AResult procResult = nraAgent.executeAsync(cmd, timeOut, true)
        if(procResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            Thread.sleep(Constants.secondsToMilliseonds(10))
            procResult = nraAgent.waitForExecuteAsync(procResult.PID, procResult.StartTime, timeOut)
            procResult.result = new String(nraAgent.copyFileGet(procResult.OutputFile, 30), "UTF-8")
        }
        m_aasdk.Log.Trace("executeAsync(): host=${nraAgent.getMachineIp()}, cmd=${cmd}, output=${procResult.getStdOut()}")
        return procResult
    }

    /**
     * Check if any MVision (apply.bat instances) are running on POD Controller using wmic command
     */
    boolean isMvisionDeploying(NRAgent nraAgent) {
        // Let's capture the caption and CommandLine for triage
        String wmicCmd = "wmic PROCESS WHERE NAME='terraform.exe' GET ProcessId,Caption,Commandline /FORMAT:CSV"
        AResult procResult = executeAsync(nraAgent, wmicCmd)
        if(procResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            return !procResult.getStdOut().contains("No Instance(s) Available.")
        } else {
            m_aasdk.Log.Error("isMvisionDeploying(): Failed to determine if MVision is deploying on host=${nraAgent.getMachineIp()}, assuming it is running")
            return true
        }
    }

    /**
     * Get the in progress AASDK instances that are running on JMA/POD Controller using wmic command with a filter on processName and jobGuid
     */
    List<Integer> getAasdkJavaInstances(NRAgent nraAgent, String jobGuid) {
        List<Integer> pids
        String wmicCmd = "wmic PROCESS WHERE \"NAME='java.exe' AND CommandLine LIKE '%AASDK%' AND CommandLine LIKE '%${jobGuid}%'\" GET ProcessId,Caption,Commandline /FORMAT:CSV"
        // Let's capture the caption and CommandLine for triage
        AResult procResult = executeAsync(nraAgent, wmicCmd)
        if(procResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            pids = procResult.getStdOut().readLines().findAll{it.contains(",") && it =~ /.+,\d+$/}.collect{it.tokenize(",").last().trim() as Integer}
        } else {
            m_aasdk.Log.Error("getAasdkJavaInstances(): Failed to determine running AASDK java processes on host=${nraAgent.getMachineIp()}")
        }
        return pids
    }

    /**
     * Kill the in progress AASDK instances so we don't wait on PODs that we really don't need.
     * The intent is to start the SOAK sooner, than later
     */
    boolean killPidWindows(NRAgent nraAgent, int pid, int timeOut = 300) {
        //String taskKillCmd = "TASKKILL /F /T /PID " + pids.join(" /PID ")
        String taskKillCmd = "TASKKILL /F /T /PID ${pid}"
        AResult procResult = executeAsync(nraAgent, taskKillCmd, timeOut)
        if(procResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            return procResult.getStdOut().contains("SUCCESS")
        } else {
            m_aasdk.Log.Warn("killPidsWindows(): host=${nraAgent.getMachineIp()}, taskkill cmd failed to run/complete")
            return false
        }
    }

    /**
     * Run the SQL cmd on remote node with options to capture exitcode and return only row data
     * @param dbMachine
     * @param cmdline_query - Value to pass to -Q parameter
     * @param dbName - The SQL DB name
     * @param ePortalUser - To choose the ePortal cred or not
     * @param timeOut - Defaults to 300
     * @param readOnly - Sets the sqlcmd option "-K ReadOnly" so we default to reads
     * @return csv output of the db query result without the column name header
     */
    String runSqlCmd(Machine dbMachine, String cmdline_query, String dbName = "master", boolean ePortalUser = false, int timeOut = 300, boolean readOnly = true){
        Credential dbCreds
        if(ePortalUser){
            dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALDATABASE)
        } else {
            dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
        }

        String command = "sqlcmd -S ${dbMachine.name} -d ${dbName} -b -h -1 -s \",\" -Q \"${cmdline_query}\""
        if(readOnly) {
            command += " -K ReadOnly"
        }
        m_aasdk.Log.Info("runSqlCmd() - command=${command}")
        command += " -U ${dbCreds.getUsername()} -P ${dbCreds.getPassword()}"
        AResult sqlCmdResult = dbMachine.execute(command, timeOut, true)
        if(sqlCmdResult.getExitCode() == 0) {
            // Log at Info level so we capture extra info that we can see right inside ePortal to help with quick triage?
            // Note I don't log stdErr since internally it is == stdOut, probably because NRA currently supports only one stream
            m_aasdk.Log.Info("runSqlCmd() - cmdline_query=${cmdline_query} succeeded, stdOut=${sqlCmdResult.stdOut}")
            return sqlCmdResult.getStdOut()
        } else {
            m_aasdk.Log.Error("runSqlCmd() - cmdline_query=${cmdline_query} failed, stdOut=${sqlCmdResult.stdOut}")
            return
        }
    }

    /**
     Note I'm using SQL DB queries to get reaper/destroy job count since a DB checkpoint value
     Earlier waitForReapers() used the JMS api that did not use a checkpoint value. Also it was a heavy lifting to determine simply a count of jobs
     */
    boolean waitForReaperSuccess(Machine dbMachine, long lastUpdatedCheckpoint, int waitTimeInMinutes = 60) {
        m_aasdk.Log.Info("waitForReaperSuccess(): Waiting up to 60 minutes for CB's and Reaper's to complete")

        // First wait for reapers to complete
        long startTime = System.currentTimeMillis()
        long waitTime = Constants.minutesToMilliseconds(waitTimeInMinutes)
        // TODO: Once NewJobTypes is merged to master, use JobState enum
        String cmdline_query = "set nocount ON;select count(Id) from CDA.JMS.JobQueueSmall where LastUpdated>${lastUpdatedCheckpoint} AND WorkType IN ('REAPER', 'DESTROY') AND JobEnded IS NULL"
        int numofJobs
        String sqlCmdOutput
        while (System.currentTimeMillis() - startTime < waitTime) {
            sqlCmdOutput = runSqlCmd(dbMachine, cmdline_query, "CDA", true)
            if (null != sqlCmdOutput && sqlCmdOutput.trim().isInteger()) {
                numofJobs = sqlCmdOutput.trim() as int
            } else {
                break
            }
            if (numofJobs == 0) {
                m_aasdk.Log.Info("waitForReaperSuccess(): No more reaper/destroy jobs to complete, proceeding to check ExitCode for the recent ones")
                break
            } else {
                m_aasdk.Log.Info("waitForReaperSuccess(): Waiting for ${numofJobs} reaper/destroy jobs to complete...")
                Thread.sleep(Constants.minutesToMilliseconds(2))
            }
        }

        if (null == numofJobs) {
            m_aasdk.Log.Error("Error getting count of reaper/destroy jobs")
            return false
        } else if (numofJobs == 0) {
            // Check if REAPER/DESTROY jobs completed successfully i.e ExitCode=0
            // TODO: Once NewJobTypes is merged to master, use JobState enum
            cmdline_query = "set nocount ON;select count(Id) from CDA.JMS.JobQueueSmall where LastUpdated>${lastUpdatedCheckpoint} AND WorkType IN ('REAPER', 'DESTROY') AND ExitCode!=0"
            sqlCmdOutput = runSqlCmd(dbMachine, cmdline_query, "CDA", true)
            if (null != sqlCmdOutput && sqlCmdOutput.trim().isInteger()) {
                numofJobs = sqlCmdOutput.trim() as int
                m_aasdk.Log.Info("waitForReaperSuccess(): Found ${numofJobs} reaper/destroy jobs with ExitCode not equal to 0")
                return numofJobs == 0
            } else {
                m_aasdk.Log.Error("waitForReaperSuccess(): Error getting count of reaper/destroy jobs with ExitCode not equal to 0")
                return false
            }
        } else {
            m_aasdk.Log.Error("waitForReaperSuccess(): Timeout waiting for ${numofJobs} reaper/destroy jobs to complete")
            return false
        }
    }

    List<Map> getJobsInProgress(Machine dbMachine) {
        List<Map> jobsInProgress = []
        List<String> columnNames = ["JobID", "ChildJobID", "PodNumber", "WorkType", "Worker", "State"]
        List<String> dbRow
        String queryParentJobs = "set nocount ON;select ${columnNames.join(",")} from CDA.JMS.JobQueueSmall where WorkType NOT IN ('REAPER', 'DESTROY') AND upper(JobState)='INPROGRESS'"
        m_aasdk.Log.Trace("getJobsInProgress(): sqlCmd output=${queryParentJobs}")
        String sqlCmdOutput = runSqlCmd(dbMachine, queryParentJobs, "CDA", true)

        if(null != sqlCmdOutput) {
            sqlCmdOutput.eachLine {
                // Trim values and also make SQL "NULL" values into groovy null
                dbRow = it.tokenize(",")*.trim().collect {it != "NULL" ? it : null}
                if(dbRow.size() < columnNames.size()) {
                    m_aasdk.Log.Warn("getJobsInProgress(): Skipping invalid SQL jobqueue row=${it}")
                    return
                }

                // Transform SQL DB row into a Map
                Map<String, String> job = columnNames.withIndex().collectEntries {value, index ->
                    [(value): dbRow.get(index)]
                }

                // If not CB, CBJOB AND past Worker JMA, then consider pod controller
                if(null == job.get("WorkType")) {
                    m_aasdk.Log.Warn("getJobsInProgress(): Skipping SQL jobqueue row=${it} due to invalid worker value")
                    return
                } else if(["CB", "CBJOB", "CDAPOD"].contains(job.get("WorkType"))) {
                    job["Worker"] = new URI(job.get("Worker")).host
                } else {
                    m_aasdk.Log.Warn("getJobsInProgress(): Skipping SQL jobqueue row=${it} due to invalid WorkType value")
                    return
                }

                if(null != job.get("Worker")) {
                    jobsInProgress.add(job)
                } else {
                    m_aasdk.Log.Warn("getJobsInProgress(): Skipping SQL jobqueue row=${it} due to empty Worker value")
                }
            }
            sqlCmdOutput = null
        } else {
            checksFailed = true
        }
        return jobsInProgress
    }

    long getDbCheckpoint(Machine dbMachine) {
        String dbValue = runSqlCmd(dbMachine, "set nocount ON;select TOP 1 LastUpdated from CDA.JMS.JobQueueSmall Order By LastUpdated Desc", "CDA", true)
        if(null != dbValue) {
            dbValue = dbValue.trim()
            return dbValue.isLong() ? dbValue as long : -1
        } else {
            return -1
        }
    }

    boolean isRMResourcesEmpty(String rmFqdn) {
        boolean result = false
        try {
            AASDKHTTPBuilder client = new AASDKHTTPBuilder("http://${rmFqdn}:9096")
            client.handler.failure = {resp, reader ->
                m_aasdk.Log.Warn("isRMResourcesEmpty(): Got http ${resp.statusLine.statusCode}, content: ${reader.text}")
            }
            client.get(path: "/RM/v1.0/querypodnums", contentType: JSON) { resp, json ->
                m_aasdk.Log.Info("isRMResourcesEmpty(): Found ${json.PodNumbers.size()} pod resources allocated in RM=${rmFqdn}")
                result = json.PodNumbers.isEmpty()
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("isRMResourcesEmpty(): Unhandled exception with http://${rmFqdn}:9096, ex=" + ex.message)
        }
        return result
    }

    boolean cleanUpThePods(Machine serviceMachine, Machine dbMachine) {
        m_aasdk.Log.Info("Attempting to clean up the PODs in stage, stage host: ${serviceMachine.name} db host ${dbMachine.name}")
        CDA cda = new CDA(m_aasdk)

        // Wait for all Jobs that are In Progress to finish. Ex: Mvision pods, lease/tests/workers that were busy or ones that ignore our terminate command
        long startTime = System.currentTimeMillis()
        long waitTime = Constants.minutesToMilliseconds(300)
        List<Map> jobsInProgress
        NRAgent nraAgent
        MachineInfo machineInfo
        while (System.currentTimeMillis() - startTime < waitTime) {
            // Get the list of JobID,PodNumber,ChildJobID,Worker
            jobsInProgress = getJobsInProgress(dbMachine)
            if (checksFailed) {
                break
            } else if(jobsInProgress.isEmpty()) {
                break
            } else {
                // Kill related aasdk java instances per job
                m_aasdk.Log.Info("cleanUpThePods(): Found ${jobsInProgress.size()} pod build jobs that are in Progress")
                jobsInProgress.each { job ->
                    /*
                     Reuse code to allow remoting into JMA/POD controllers next
                     Note I need to set IP address otherwise the existing code tries to lookup IP from VSphere
                       which will fail as I don't have provisioning instances for all CDA VC's
                     */
                    boolean isPodController = false
                    if (!job.get("Worker").toLowerCase().contains(m_aasdk.Config.getDomain().toLowerCase())) {
                        // This is pod controller
                        isPodController = true
                        machineInfo = new MachineInfo(job.get("Worker").tokenize(".").get(0), "CTRL", Constants.ROLE_TYPE.CONTROLLER)
                    } else {
                        // This is a JMA on Infrastructure domain
                        machineInfo = new MachineInfo(job.get("Worker").tokenize(".").get(0), "CTRL", Constants.ROLE_TYPE.INTEROPJMA)
                    }
                    machineInfo.setIpAddress(java.net.InetAddress.getByName(job.get("Worker")).getHostAddress())

                    // Use NRAgent without provisioning object
                    nraAgent = new NRAgent(m_aasdk, machineInfo, null)

                    // We don't want to mess with MVision pods - because the pod state on disk is required to DESTROY this type of pod
                    if (isPodController && isMvisionDeploying(nraAgent)) {
                        m_aasdk.Log.Warn("cleanUpThePods(): Looks like MVision pod process is running on remoteFqdn=${job.get("Worker")}, skipping jobGuid=${job.get("JobID")}")
                        return
                    }

                    // Find and kill java instances on JMA/POD Controller
                    List<Integer> pids = getAasdkJavaInstances(nraAgent, job.get("JobID"))
                    if (null == pids) {
                        m_aasdk.Log.Warn("cleanUpThePods(): Failed to determine running AASDK java processes on remoteFqdn=${job.get("Worker")}")
                        return
                    } else if (pids.isEmpty()) {
                        m_aasdk.Log.Warn("cleanUpThePods(): Did not detect any AASDK java processes related to jobGuid=${job.get("JobID")} on remoteFqdn=${job.get("Worker")}")
                        return
                    } else {
                        pids.each { pid ->
                            if (!killPidWindows(nraAgent, pid)) {
                                m_aasdk.Log.Warn("cleanUpThePods(): Could not terminate AASDK java pid=${pid}, jobGuid=${job.get("JobID")} on remoteFqdn=${job.get("Worker")}")
                            } else {
                                m_aasdk.Log.Info("cleanUpThePods(): Terminated AASDK java pid=${pid}, jobGuid=${job.get("JobID")} on remoteFqdn=${job.get("Worker")}")
                                // Abandon Job the job that we just terminated
                                List patchPayload = m_aasdk.Helper.generateHttpPatchPaylod(["jobState": "ABANDONED"])
                                if (m_aasdk.Helper.updateJobQueue(m_aasdk.Config.getJmsHost(), job.get("JobID").toString(), ["jobEnded": true], patchPayload)) {
                                    m_aasdk.Log.Info("cleanUpThePods(): Successfully abandoned jobGuid=${job.get("JobID")}")
                                } else {
                                    m_aasdk.Log.Error("cleanUpThePods(): Failed to abandon jobGuid=${job.get("JobID")}")
                                    checksFailed = true
                                }
                            }
                        }
                    }
                }
                /*
                Sleep a bit to wait for jobs to report into JMS.
                JMS Only - "Test" CBJOB should be converted into Lease by JMS, so they will now be freed next
                */
                m_aasdk.Log.Trace("cleanUpThePods(): Wait 5 mins before re-checking pod build jobs that are in Progress")
                Thread.sleep(Constants.minutesToMilliseconds(5))
            }
        }

        if (checksFailed) {
            m_aasdk.Log.Error("cleanUpThePods(): POD build Jobs may still be In Progress... aborting cleanup")
            return !checksFailed
        } else if (!jobsInProgress.isEmpty()) {
            m_aasdk.Log.Error("cleanUpThePods(): Found ${jobsInProgress.size()} pod build jobs In Progress... aborting cleanup")
            return false
        } else {
            m_aasdk.Log.Info("cleanUpThePods(): Found ${jobsInProgress.size()} pod build jobs In Progress... continuing with cleanup")
        }

        // Set active=true for all DESTROY type workers
        m_aasdk.Log.Info("Set active=true for all Destroy type workers")
        if(!cda.enableDestroyWorkers(m_aasdk.Config.getJmsHost())) {
            m_aasdk.Log.Warn("Failed to enable workers of type=DESTROY")
            return false
        }
        // expire all POD leases
        // Per @epowell the below is sufficient to ensure Leases are completed correctly.
        // call this SQL: Set [End] date to now, and [lastWarned] to 1 minute after midnight of the previous day.
        m_aasdk.Log.Info("cleanUpThePods(): Executing query to set all leases end times to now")
        String targetPath = m_aasdk.Config.getAutomationDir() + "\\freepods.txt"
        File sqlFile = new File(targetPath)
        String sqlQuery = "UPDATE dbo.CDALeases set [END] = getdate(), [lastWarned] = DATEADD(s, 60, DATEADD(DAY, DATEDIFF(DAY, 0, GETDATE()) - 1, 0)) where Completed = 0"
        sqlFile.write(sqlQuery)
        if(!dbMachine.uploadFile(sqlFile.parent, m_aasdk.Config.getAutomationDir(), sqlFile.name)) {
            m_aasdk.Log.Error("cleanUpThePods(): Unable to upload sql file ${targetPath} to db server")
            return false
        }
        if(!executeSQLQuery(dbMachine, targetPath, "CDA", true, 1500)) {
            m_aasdk.Log.Error("cleanUpThePods(): freeing the POD leases failed")
            return false
        }

        // Record the ticks of the most recent JobQueue row
        long lastUpdatedCheckpoint = getDbCheckpoint(dbMachine)
        if (lastUpdatedCheckpoint <= 0) {
            m_aasdk.Log.Info("cleanUpThePods(): No rows in JQM.JobQueue table, skipping pod cleanup")

        } else {
            m_aasdk.Log.Info("cleanUpThePods(): Checkpoint on most recent CDA.JMS.JobQueueSmall.LastUpdated=${lastUpdatedCheckpoint}")

            m_aasdk.Log.Info("cleanUpThePods(): Calling ePortal to free all expired leases")
            if (!cda.freeEportalLeases(serviceMachine.fqdn)) {
                m_aasdk.Log.Error("cleanUpThePods(): Failed to tell ePortal to free expired leases")
                return false
            }

            // sleep a bit just to wait for the reapers to start
            Thread.sleep(30000)

            // wait for the reapers to complete, increasing upto 2.5 hours to reap AWS resources
            m_aasdk.Log.Info("cleanUpThePods(): Waiting for the reapers/DESTROY jobs to complete and also succeed")
            if (!waitForReaperSuccess(dbMachine, lastUpdatedCheckpoint, 150)) {
                m_aasdk.Log.Error("cleanUpThePods(): Failed to see all the new reapers/DESTROY jobs completed without errors... aborting cleanup")
                return false
            }

            // Record the ticks of the most recent JobQueue row
            lastUpdatedCheckpoint = getDbCheckpoint(dbMachine)
            if (lastUpdatedCheckpoint <= 0) {
                m_aasdk.Log.Error("cleanUpThePods(): Failed to get getDbCheckpoint value")
                return false
            } else {
                m_aasdk.Log.Info("cleanUpThePods(): Checkpoint on most recent CDA.JMS.JobQueueSmall.LastUpdated=${lastUpdatedCheckpoint}")
            }

            // Call RM to free stored PODs
            m_aasdk.Log.Info("cleanUpThePods(): Cleaning up the stored PODs")
            if (!cda.cleanupStoredPods(serviceMachine.fqdn)) {
                m_aasdk.Log.Error("cleanUpThePods(): Failed to clean up the stored PODs")
                return false
            }

            // sleep a bit just to make sure the reapers are running
            Thread.sleep(30000)

            // Wait for reaper/DESTROY to complete+Succeed
            m_aasdk.Log.Info("cleanUpThePods(): Waiting for the reapers/DESTROY jobs to complete and also succeed")
            if (!waitForReaperSuccess(dbMachine, lastUpdatedCheckpoint)) {
                m_aasdk.Log.Error("cleanUpThePods(): Failed to let all of the reapers run after clearing stored PODs")
                return false
            }

        }

        /*
         Call RM querypodnums api to double-check if all resources are freed.
         Leaving resources beyond this point can lead to orphaned pods
         */
        if (!isRMResourcesEmpty(serviceMachine.getFqdn())) {
            m_aasdk.Log.Error("cleanUpThePods(): Failed to free all pod resources in RM... aborting cleanup")
            return false
        }

        /* TODO: This should probably grab the range of POD numbers, delete all of them from the STAGE vcenter
           TODO: Then clean up the RM files(if possible, maybe get some RM API's that make that part easier)
        // get the RM.json file
        String rmSourceFile = "C:\\ResourceManager\\podnumbers.json"
        String rmTempFile = "C:\\tmp\\pods.json"
        String rmUrl = "http://${serviceMachine.fqdn}:9096/RM/v1.0/"
        if (!new File(rmTempFile).parentFile.exists()) {
            new File(rmTempFile).parentFile.mkdir()
        } else {
            if(new File(rmTempFile).exists()) {
                new File(rmTempFile).delete()
            }
        }
        if (!serviceMachine.downloadFile(rmSourceFile, rmTempFile)) {
            m_aasdk.Log.Error("Failed to get the podnumbers.json file from the service machine")
        }

        // blow up any leftover or orphaned PODs that could be lingering
        m_aasdk.Log.Info("Waiting for the reapers to complete")
        cda.TearDownPodsForRange(rmTempFile, rmUrl)
        */

        return true
    }

    boolean Configure() {
        boolean overallResult = true
        if(m_aasdk.Config.getAppLayerItemsByName("BStar").isEmpty()) {
            m_aasdk.Log.Debug("BStar is not on the list of appLayer items, return without triggering BAX jobs.")
        } else {
            String jmsFQDN = appLayer.OSLayer.getMachinesByRole(ROLE_TYPE.INTEROPJMS).get(0).fqdn

            ArrayList<AppLayerItem> appItems = new ArrayList<AppLayerItem>()
            appItems.add(m_aasdk.Config.getAppLayerItemsByName("NativeRestAgent").get(0))
            appItems.add(m_aasdk.Config.getAppLayerItemsByName("AASDKbld").get(0))

            HashMap<String, Boolean> baxJobsCompleted = new HashMap<String, Boolean>()
            appItems.each {
                baxJobsCompleted[it.name] = false
                overallResult &= triggerBAX(jmsFQDN, it.name, it.outerVersion)
                if(!overallResult) {
                    m_aasdk.Log.Warn("We failed to submit a BAX job for ${it.name} ${it.outerVersion}")
                }
            }

            int totalElapsed = 0
            appItems.each { it ->
                while(!baxJobsCompleted[it.name] && totalElapsed <= Constants.minutesToMilliseconds(10)) {
                    baxJobsCompleted[it.name]= hasBAXRanFlag(jmsFQDN, it.name, it.outerVersion)
                    if(!baxJobsCompleted[it.name]) {
                        m_aasdk.Log.Debug("Waiting 30 more seconds for BAX jobs to finish")
                        Thread.sleep(Constants.secondsToMilliseonds(30))
                        totalElapsed += Constants.secondsToMilliseonds(30)
                    }
                }
            }
            baxJobsCompleted.each {
                overallResult &= it.value
            }
            if(!overallResult) {
                m_aasdk.Log.Error("Not all requested BAX jobs are finished.  Danger, Will Robinson!")
            }
        }

        return overallResult
    }

    boolean triggerBAX(String jmsFQDN, String projectName, String projectVersion) {
        int tries = 0
        boolean success = false
        while (!success && tries < 3) {
            try {
                AASDKHTTPBuilder client = new AASDKHTTPBuilder("http://${jmsFQDN}:9097/BAX/v1.0/RunBAX")

                Map data = [ISecgLayer: [], OSLayer: {
                }, Custom             : [CommandOptions: 'runwithattr', ProjectName: projectName, Attribute: "Version=${projectVersion}"]]
                m_aasdk.Log.Info(data)
                m_aasdk.Log.Info(new JsonBuilder(data).toPrettyString())

                client.request(Method.PUT, TEXT) {req ->
                    body = new JsonBuilder(data).toPrettyString()

                    response.failure = { resp ->
                        m_aasdk.Log.Warn("Failed to start the BAX task ${resp.status}")
                        success = false
                    }
                    if(response.success) {
                        m_aasdk.Log.Info("Successfully started the BAX task for ")
                        success = true
                    }
                }
            } catch(HttpResponseException ex) {
                m_aasdk.Log.Error("Unexpected response error: ${ex}")
                m_aasdk.Log.Warn("Failed to run BAX tasks on ${jmsFQDN}")
                m_aasdk.Log.Warn(ex)
                success = false
            } catch (ConnectTimeoutException ex) {
                m_aasdk.Log.Warn("ConnectTimeoutException CDA_ON_CDA.triggerBAX()")
                m_aasdk.Log.Debug(ex)
                success = false
            }
            tries++
        }

        return success
    }

    boolean hasBAXRanFlag(String jmsFQDN, String projectName, String projectVersion) {
        JSONObject result = null
        boolean hasFlag = false
        String blsProxyUrl = m_aasdk.Config.getBLSProxyUrl(jmsFQDN)
        blsProxyUrl += "/BASR/v2.0/BLSProxy/Projects/${projectName}/Builds"
        blsProxyUrl += "?Attr.Version=${projectVersion}"
        try {
            AASDKHTTPBuilder client = new AASDKHTTPBuilder(blsProxyUrl)
            client.get(contentType: JSON) {resp, reader ->
                //result = reader
                if(resp.statusLine.statusCode == 200) {
                    if(reader instanceof ArrayList && reader.size() > 0) {
                        JSONObject buildInfo = (JSONObject)reader.get(0)
                        hasFlag = buildInfo.has('BAXRan')
                    } else {
                        m_aasdk.Log.Warn("BLS Response was not an ArrayList")
                    }
                } else {
                    m_aasdk.Log.Warn("Failed to query BLS Proxy ${resp.status}")
                    m_aasdk.Log.Warn(resp.statusLine.toString())
                    m_aasdk.Log.Warn(result)
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex}")
            m_aasdk.Log.Warn("Failed to query BLSProxy on ${blsProxyUrl}")
            m_aasdk.Log.Warn(ex)
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException CDA_ON_CDA.hasBAXRanFlag()")
            m_aasdk.Log.Debug(ex)
        }

        return hasFlag
    }

    boolean Cleanup() {
        m_aasdk.Log.Info("Cleaning up CDA environment.")
        Boolean overallResult = true
        try {
            // Call the Cleanup for and Delete all POD's in the range leased to this CDA environment
            // but check to ensure the there is no AWS folder on any of the controllers.  If there is then do not reap that pod

            Machine controller = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0]
            if(controller != null) {
                if(controller.getProvisionType() == Constants.PROVISION_TYPE.VSPHERE) {
                    VSphere sphere = controller.getProvision() as VSphere
                    m_aasdk.Config.getcdaPodNumbersList().each {
                        if(!CheckIfMVisionAWSFolderExists(it)) {
                            m_aasdk.Log.Info("POD Number to delete: ${it}")
                            if(!sphere.DeletePodByNumber(it)) {
                                m_aasdk.Log.Warn("Unable to delete the POD ${it}")
                                overallResult = false
                            }
                        } else{
                            m_aasdk.Log.Error("not deleting pod with number ${it} since controller still exists with AWS folder")
                            overallResult = false
                        }
                    }
                } else {
                    m_aasdk.Log.Error("CDA_ON_CDA::Cleanup(): Is this CDA_ON_CDA not built in VSPhere? Thats crazy. Anyways, someone needs to update this function now.")
                    overallResult = false
                }
            } else {
                m_aasdk.Log.Error("CDA_ON_CDA::Cleanup(): Could not find controller")
                overallResult = false
            }


        } catch(Exception e) {
            m_aasdk.Log.Warn("Failed to clean up CDA POD's Children")
            m_aasdk.Log.Warn(e.toString())
            overallResult = false
        }

        m_aasdk.Log.Trace("cda_on_cda environment cleanUp() completed with return result of:  ${overallResult}")
        return overallResult
    }

    private boolean CheckIfMVisionAWSFolderExists(String podNum){
        try {
            MachineInfo machineInfo = new MachineInfo("${podNum}ctrl", "CTRL", ROLE_TYPE.CONTROLLER)
            machineInfo.setIpAddress(InetAddress.getByName("${machineInfo.name}.${m_aasdk.Config.getDomain()}").getHostAddress())
            NRAgent nraAgent = new NRAgent(m_aasdk, machineInfo, null)
            String localGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")
            return nraAgent.directoryExists(localGitAWSDir)
        } catch(Exception e){
            return false
        }
    }
}
