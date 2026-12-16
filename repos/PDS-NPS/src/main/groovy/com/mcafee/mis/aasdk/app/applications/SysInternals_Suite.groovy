package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class SysInternals_Suite extends Application {

    SysInternals_Suite(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean Install() {
        boolean overallResult = true
        String destDir = "${m_aasdk.Config.getAutomationDir()}\\${appLayerItem.name}"
        m_aasdk.Log.Info("SysInternals_Suite destDir is ${destDir}")
        String fullSetupExePath =  appLayerItem.path.substring(appLayerItem.path.lastIndexOf('\\') + 1)
        String unzippedDir = new File(appLayer.downloadAppLayerItem(appLayerItem)).getParent()
        m_aasdk.Log.Info("Directory of SysInternals_Suites is ${unzippedDir}")

        machineList.each { theMachine ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                if(!theMachine.uploadDirectory(unzippedDir, destDir)) {
                    m_aasdk.Log.Error("Failed to upload directory ${unzippedDir} to machine ${theMachine.getName()}")
                    addFailedMachine(theMachine)
                    overallResult &= false
                    return
                }

            } catch(Exception ex) {
                m_aasdk.Log.Error("Caught exception installing SysInternals_Suite", ex)
                overallResult &= false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, overallResult, theMachine.machineInfo, appLayerItem)
            }
        }
        return overallResult
    }
}
