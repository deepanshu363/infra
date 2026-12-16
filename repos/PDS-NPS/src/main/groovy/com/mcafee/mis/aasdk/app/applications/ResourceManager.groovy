package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AASDKHTTPBuilder
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import org.apache.commons.io.IOUtils
import static groovyx.net.http.ContentType.TEXT

/**
 * Created by psankara on 10/19/2017.
 */
class ResourceManager extends CDABase {
    ResourceManager(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installationDir = "C:\\ResourceManager"
        sleepBeforeUpload = 10000 //10 secs
        retries = 5
        if(m_aasdk.Config.isEnvUpgrade()) {
            skipServiceStartup = true
        }
        if(m_aasdk.Config.isStageOrProdUpgrade()) {
            serviceName = "ResourceManager"
        } else {
            serviceName = "ResourceManagerService"
        }
        executablePath = "${installationDir}\\ResourceManager.exe"
    }

    boolean doInstall() {
        boolean overallResult = true

        if(machineList.size() > 0) {
            machineList.each {theMachine ->
                m_aasdk.Log.Debug("Deploying ${appLayerItem} to machine ${theMachine}")
                if(null != theMachine && theMachine.role == Constants.ROLE_TYPE.INTEROPJMS) {
                    m_aasdk.Log.Info("applayer item name inside ResourceManager ${appLayerItem.name}")
                    ArrayList<AppLayerItem> appItems = appLayer.getAppLayerItemsForMachine(theMachine).findAll {
                        it.name.contains(appLayerItem.name)
                    }
                    if(appItems.isEmpty()) {
                        return false
                    }
                    // If we are not upgrading a pre-existing enviornment, then we write these JSONs to disk on a fresh install
                    if(!m_aasdk.Config.isEnvUpgrade()) {
                        try {
                            String resourceManagerPath = appLayer.downloadAppLayerItem(appLayerItem)
                            String sourceDir = new File(resourceManagerPath).getParent()

                            String cdaIPAllocations = m_aasdk.Config.getcdaIPAllocations()
                            String cdaPodNumbers = m_aasdk.Config.getcdaPodNumbers()
                            String cdaGcpPodNumbers = m_aasdk.Config.getcdaGCPPodNumbers()
                            String cdaResources = m_aasdk.Config.cdaResources()
                            File IPAllocations = new File(sourceDir + "\\ipallocations.json")
                            File podNumbers = new File(sourceDir + "\\podnumbers.json")
                            File podNumbersGcp = new File(sourceDir + "\\gcppodnumbers.json")
                            File resources = new File(sourceDir + "\\resources.json")
                            IPAllocations.write(cdaIPAllocations)
                            podNumbers.write(cdaPodNumbers)
                            podNumbersGcp.write(cdaGcpPodNumbers)
                            resources.write(cdaResources)
                        } catch(Exception ex) {
                            m_aasdk.Log.Trace(ex.message)
                            return false
                        }
                    }
                    // write the CAAS location to the ResourceManager.exe.config file
                    if(!new CDA(m_aasdk).writeRMConfig(getApplicationSourceDir())) {
                        m_aasdk.Log.Error("Configuration of application on ${theMachine} failed")
                        overallResult = false
                    }
                    m_aasdk.Log.Info("applayer item name inside ResourceManager class ${appLayerItem.name}")
                    if(!super.doInstall()) {
                        m_aasdk.Log.Error("Installation of application on ${theMachine} failed")
                        overallResult = false
                    }
                }
            }
        } else {
            m_aasdk.Log.Error("No machines found for ${appLayerItem}")
            return false
        }

        return overallResult
    }

    boolean doUpgrade(Machine theMachine){
        if(!super.backupAppFolder(theMachine, "C:\\ResourceManager")){
            m_aasdk.Log.Error("failed to backup ${appLayerItem.name}, upgrade will not continue")
            return false
        }
        // clean up resource manager configs, this is mostly just for dev purposes as a fresh download won't have the configs in it
        String applicationPath = appLayer.downloadAppLayerItem(appLayerItem)
        String sourceDir = new File(applicationPath).getParent()
        boolean overallDelete = true
        new File(sourceDir).listFiles().each { myFile ->
            if(myFile.name.endsWith(".json") || myFile.name.endsWith(".exe.config")) {
                m_aasdk.Log.Trace("Deleting file ${myFile}")
                if(!myFile.delete()) {
                    m_aasdk.Log.Error("Failed to delete ${myFile} while upgrading Resource Manager")
                    overallDelete = false
                }
            }
        }
        if(!overallDelete) {
            m_aasdk.Log.Error("Unable to cleanup existing configs while preparing the binaries to upgrade Resource Manager")
            return false
        }
        if(!super.updateService(theMachine)) {
            m_aasdk.Log.Info("failed to upgrade ResourceManager")
            return false
        }
        return true
    }

    boolean doValidate(){
        m_aasdk.Log.Info("validating if RM is healthy")
        return checkAllocationStatus()
    }

    // returns true if RM is Allocating resources else false
    boolean checkAllocationStatus(){

        // GET http://${fqdn}:9096/RM/v1.0/AllocationStatus
        AASDKHTTPBuilder client = new AASDKHTTPBuilder("http://${m_aasdk.Config.getJmsHost()}:9096/RM/v1.0/AllocationStatus",true)
        String result = ""

        try {
            client.get(contentType: TEXT) {resp, reader ->
                result = IOUtils.toString(reader)
                if(resp.statusLine.statusCode != 200) {
                    m_aasdk.Log.Warn(resp.statusLine.toString())
                    m_aasdk.Log.Warn("ResourceManager -> checkAllocationStatus() Response: ${result}")
                    return false
                } else {
                    m_aasdk.Log.Debug("ResourceManager -> checkAllocationStatus() Received http code ${resp.statusLine.statusCode}")
                    m_aasdk.Log.Debug("ResourceManager -> checkAllocationStatus() Response: ${result}")
                    return result == "Allocating"
                }
            }
        } catch(Exception ex) {
            m_aasdk.Log.Warn("ResourceManager -> checkAllocationStatus() Exception caught")
            m_aasdk.Log.Warn(ex.getMessage())
            return false
        }
    }

    boolean enterMaintenanceMode() {
        CDA cda = new CDA(m_aasdk)
        // always pause resource manager
        if (!cda.pauseRMAllocations(m_aasdk.Config.getJmsHost())) {
            return false
        }
        m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Paused RM Allocations")
        return true
    }

    boolean exitMaintenanceMode() {
        CDA cda = new CDA(m_aasdk)
        // resume resource reservations
        m_aasdk.Log.Info("Resuming RM Allocations")
        if (!cda.resumeRMAllocations(m_aasdk.Config.getJmsHost())) {
            return false
        }
        m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Resumed RM Allocations")
        return true
    }
}

