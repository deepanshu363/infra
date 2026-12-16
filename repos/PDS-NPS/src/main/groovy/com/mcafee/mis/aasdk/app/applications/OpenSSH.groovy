package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * Chrome configuration
 */
class OpenSSH extends Application {
    OpenSSH(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        boolean toReturn = true
        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem}")

        String zipPath = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + "\\" + appLayerItem.pathInCache

        String destFolder = "C:\\Program Files"

        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        theMachines.each {
            String timingName = "Install ${appLayerItem.name} ${it.machineInfo.masterVM} ${it.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                m_aasdk.Log.Info("Uploading and unzipping OpenSSH for ${it.getName()}")
                if(it.uploadFile(zipPath, zipPath) && it.unzip(zipPath, destFolder)) {
                    String baseFolder = "${destFolder}\\${this.appLayerItem.getArtifactId()}"
                    String installCmd = m_aasdk.Config.joinPaths(baseFolder, "install-sshd.ps1")
                    String fullCmd = "powershell -ExecutionPolicy Unrestricted -File \"${installCmd}\""
                    AResult result = it.execute(fullCmd, 60, true)
                    if(0 == result.getExitCode()) {
                        if(it.changeServiceStartup("sshd", "auto")) {
                            String cmd = "powershell -ExecutionPolicy Unrestricted -Command \"New-NetFirewallRule -Name sshd -DisplayName 'OpenSSH SSH Server' -Enabled True -Direction Inbound -Protocol TCP -Action Allow -LocalPort 22 -Program '${baseFolder}\\sshd.exe'\""
                            result = it.execute(cmd, 60, true)
                            if(0 == result.getExitCode()) {
                                it.startService("sshd")
                            } else {
                                m_aasdk.Log.Error("Adding OpenSSH firewall ruled failed with ${result}")
                                toReturn &= false
                            }
                        } else {
                            m_aasdk.Log.Error("Changing OpenSSH to autostart failed")
                            toReturn &= false
                        }
                    } else {
                        m_aasdk.Log.Error("Installing OpenSSH failed with ${result}")
                        toReturn &= false
                    }
                } else {
                    m_aasdk.Log.Error("Unable to upload or unzip OpenSSH")
                    toReturn &= false
                }
            } catch(Exception ex){
                m_aasdk.Log.Error("Caught exception installing OpenSSH", ex)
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
