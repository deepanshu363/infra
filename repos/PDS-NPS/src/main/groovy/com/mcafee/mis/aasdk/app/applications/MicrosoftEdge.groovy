package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * MicrosoftEdge configuration
 */
class MicrosoftEdge extends Application {
    MicrosoftEdge(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        m_aasdk.Log.Info("MicrosoftEdgeConfigure: ${this.appLayerItem}")
        boolean toReturn

        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        theMachines.each {
            toReturn = true
            String timingName = "Configure ${appLayerItem.name} ${it.machineInfo.masterVM} ${it.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                AResult oneRes
                oneRes = it.execute("REG DELETE \"HKLM\\SOFTWARE\\Policies\\Microsoft\\EdgeUpdate\" /v InstallDefault /f", 30, true)
                if(Constants.RESULT_TYPE.SUCCESS != oneRes.ResultType || oneRes.exitCode != 0) {
                    m_aasdk.Log.Error("Issue executing reg delete on ${it.getName()}")
                    toReturn = false
                }
                if(it.machineInfo.osLanguage.getId() != Constants.OSLANGUAGE.ENGLISH && it.machineInfo.role == Constants.ROLE_TYPE.CLIENT){
                    ArrayList<String> setChromeLocalLang = new ArrayList<String>()
                    setChromeLocalLang.add("REG ADD \"HKLM\\SOFTWARE\\Wow6432Node\\Policies\\Microsoft\\Edge\" /v ApplicationLocaleValue /t REG_SZ /d ${it.machineInfo.osLanguage.getLang()} /f")
                    setChromeLocalLang.add("REG ADD \"HKLM\\SOFTWARE\\Wow6432Node\\Policies\\Microsoft\\Edge\\ForcedLanguages\" /v 1 /t REG_SZ /d ${it.machineInfo.osLanguage.getLang()} /f")
                    setChromeLocalLang.each {oneCmd ->
                        oneRes = it.execute(oneCmd, 30, true)
                        if(Constants.RESULT_TYPE.SUCCESS != oneRes.ResultType || oneRes.exitCode != 0) {
                            m_aasdk.Log.Error("Issue executing on ${it.getName()}: ${oneCmd}")
                            toReturn = false
                        }
                    }
                    m_aasdk.Log.Info("MicrosoftEdgeConfigure: Set the Microsoft Edge to Local Language on Windows machine: ${it.getName()}")
                }

            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception configuring Microsoft Edge", ex)
                toReturn = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Configure", timingName, toReturn, it.machineInfo, appLayerItem)
            }
        }

        m_aasdk.Log.Info("MicrosoftEdgeConfigure: Configure() ${toReturn}")
        return toReturn
    }
}
