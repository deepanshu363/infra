package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * NSSM configuration
 */
class NSSM extends Application {
    NSSM(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem}")

        boolean toReturn = true
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        String zipPath = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + "\\" + appLayerItem.pathInCache
        m_aasdk.Log.Info("Source zip location: "+zipPath)
        String destFolder = "C:\\Interop\\NSSM"

        theMachines.each {
            String timingName = "Copy ${appLayerItem.name} ${it.machineInfo.masterVM} ${it.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                m_aasdk.Log.Info("Uploading and unzipping NSSM for ${it.getName()}")
                if(it.uploadFile(zipPath, zipPath) && it.unzip(zipPath, destFolder)) {
                    m_aasdk.Log.Info("NSSM folder location in ${it.getName()} is ${destFolder} ")
                } else {
                    m_aasdk.Log.Error("Unable to upload or unzip NSSM")
                    toReturn &= false
                }
            } catch(Exception ex){
                m_aasdk.Log.Error("Caught exception: ", ex)
                toReturn &= false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, toReturn, it.machineInfo, appLayerItem)
            }
        }

        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem} ${toReturn}")
        return toReturn
    }
}
