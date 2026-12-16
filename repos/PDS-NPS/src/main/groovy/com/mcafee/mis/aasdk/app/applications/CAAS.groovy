package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.environment.CDA_ON_CDA
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.os.Machine
import org.apache.commons.io.IOUtils

import static com.mcafee.mis.aasdk.common.http.ContentType.TEXT

class CAAS extends CDABase {
    CAAS(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installationDir = "/opt/Interop"
        serviceName = "caas"
        executablePath = "${installationDir}/caas.jar"
    }

    boolean doInstall() {
        // If we are not upgrading a pre-existing enviornment, then return true since we do not have caas in a COC env
        if (!m_aasdk.Config.isStageOrProdUpgrade()) {
            return true
        } else {
            if(machineList.size() > 0) {
                return doUpgrade(machineList.get(0))
            }
        }
    }

    boolean doUpgrade(Machine theMachine){

        if(null != theMachine) {
            m_aasdk.Log.Info("applayer item name inside CAAS ${appLayerItem.name} for machine ${theMachine}")
            ArrayList<AppLayerItem> appItems = appLayer.getAppLayerItemsForMachine(theMachine).findAll {
                it.name.contains(appLayerItem.name)
            }
            if(appItems.isEmpty()) {
                m_aasdk.Log.Error("no appLayerItems for found for machine ${theMachine}")
                return false
            } else {
                if(!super.backupAppFolder(theMachine, installationDir)) {
                    m_aasdk.Log.Error("failed to backup ${appLayerItem.name}, upgrade will not continue")
                    return false
                }

                if(!super.updateService(theMachine)) {
                    m_aasdk.Log.Info("failed to upgrade CAAS")
                    return false
                }
            }
        } else {
            m_aasdk.Log.Error("no machines found for ${appLayerItem}")
            return false
        }
        return true
    }

    String getDeployedVersion() {
        Integer maxAttempts = 3
        Integer attempts = 0
        String version = getDeployedVersionImpl()

        while((version == null || version.isEmpty()) && attempts < maxAttempts){
            m_aasdk.Log.Trace("attempting to get the CAAS deployed version: attempt ${attempts+1} of ${maxAttempts}")
            version = getDeployedVersionImpl()
            attempts++
            Thread.sleep(10000)
        }
        return version
    }


    private static String getDeployedVersionImpl() {
        String version = ""
        try {
            //http://<caas fqdn>:9098/caas/v1/GetVersion
            RestClient client = new RestClient("http://${m_aasdk.Config.getCaasFQDN(m_aasdk.Config.getJmsHost())}:${caasPort}/caas/v1/GetVersion")
            String result

            client.get(contentType: TEXT) {resp, reader ->
                result = IOUtils.toString(reader)
                if(resp.statusLine.statusCode != 200 ) {
                    m_aasdk.Log.Warn(resp.statusLine.toString())
                    m_aasdk.Log.Warn("CAAS->getDeployedVersion(): ${result}")
                } else{
                    version = result.trim().replace("\"", "")
                    m_aasdk.Log.Info("CAAS->getDeployedVersion(): ${result}")
                }
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("Failed to get the version from the CAAS")
            m_aasdk.Log.Error(ex.message)
        }
        return version
    }

    boolean doValidate(){
        m_aasdk.Log.Info("Validating if CAAS is healthy")
        if(m_aasdk.Config.isStageOrProdUpgrade()) {
            CDA_ON_CDA cda_on_cda = new CDA_ON_CDA(m_aasdk, appLayer)
            // if upgrade ready status is false, then we are good
            return !cda_on_cda.getCAASUpgradeReadyStatus()
        } else {
            m_aasdk.Log.Info("This is not Stage or Prod environment, so skip validating if CAAS is healthy")
        }
        return true
    }

    boolean enterMaintenanceMode() {
        if(m_aasdk.Config.isStageOrProdUpgrade()) {
            CDA cda = new CDA(m_aasdk)
            if(!cda.SetCAASWork(m_aasdk.Config.getCaasFQDN(m_aasdk.Config.getJmsHost()), true)) {
                m_aasdk.Log.Warn("Failed to pause work on CAAS server")
                return false
            }
            m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Paused work on CAAS server")
        }
        return true
    }

    boolean exitMaintenanceMode() {
        if(m_aasdk.Config.isStageOrProdUpgrade()) {
            CDA cda = new CDA(m_aasdk)
            if(!cda.SetCAASWork(m_aasdk.Config.getCaasFQDN(m_aasdk.Config.getJmsHost()), false)) {
                m_aasdk.Log.Warn("Failed to resume work on CAAS server")
                return false
            }
            m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Resumed work on CAAS server")
        }
        return true
    }

}

