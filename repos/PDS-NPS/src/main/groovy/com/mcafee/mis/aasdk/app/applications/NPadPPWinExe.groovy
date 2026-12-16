package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine

/**
 * Java configuration
 */
class NPadPPWinExe extends Application {
    NPadPPWinExe(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        boolean toReturn = true

        String theFilename = "config.model.xml"
        String localConfigModel = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "appLayer", "Notepad++")

        machineList.each { oneMach ->
            String timingName = "Configure ${appLayerItem.name} ${oneMach.machineInfo.masterVM} ${oneMach.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                m_aasdk.Log.Info("Fixing Notepad++ autoupdate for ${oneMach.getName()}")
                ["c:\\Program Files (x86)\\Notepad++", "c:\\Program Files\\Notepad++"].each {onePath ->
                    if(oneMach.dirExists(onePath)) {
                        if(oneMach.uploadFile(localConfigModel, onePath, theFilename)) {
                            m_aasdk.Log.Info("Successfully uploaded ${theFilename} for Notepad++")
                        } else {
                            m_aasdk.Log.Warn("Unable to upload ${theFilename} for Notepad++")
                            toReturn &= false
                        }
                    }
                }
            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception configuring NPP", ex)
                toReturn = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Configure", timingName, toReturn, oneMach.machineInfo, appLayerItem)
            }
        }

        return toReturn
    }
}
