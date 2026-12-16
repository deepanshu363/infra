package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * SOPS configuration
 */
class SOPS extends Application {
    SOPS(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem}")

        boolean toReturn = true
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        String exePath = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + "\\" + appLayerItem.pathInCache
        m_aasdk.Log.Info("Source exe location: "+exePath)
        String destPath = "C:\\Interop\\SOPS\\sops.exe"

        theMachines.each {
            String timingName = "Copy ${appLayerItem.name} ${it.machineInfo.masterVM} ${it.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                m_aasdk.Log.Info("Uploading SOPS for ${it.getName()}")
                if(it.uploadFile(exePath, destPath)) {
                    m_aasdk.Log.Info("SOPS location in ${it.getName()} is ${destPath} ")
                } else {
                    m_aasdk.Log.Error("Unable to upload SOPS")
                    toReturn &= false
                }
                // Set destPath to environment variable path for all users so that it can be accessed via command line
                if(it.setEnvironmentVariable("Path", "\"%Path%;C:\\Interop\\SOPS\"")) {
                    m_aasdk.Log.Info("Successfully added SOPS to PATH environment variable in ${it.getName()}")
                } else {
                    m_aasdk.Log.Error("Unable to add SOPS to PATH environment variable in ${it.getName()}")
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
