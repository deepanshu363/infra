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
class Chrome extends Application {
    Chrome(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        m_aasdk.Log.Info("ChromeConfig: ${this.appLayerItem}")
        boolean toReturn

        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        theMachines.each {
            toReturn = true
            String timingName = "Configure ${appLayerItem.name} ${it.machineInfo.masterVM} ${it.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)

                AResult result = it.execute("\"C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe\" --make-default-browser", 60, true)
                if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()) {
                    m_aasdk.Log.Error("Setting Chrome as default failed with ${result}")
                }

                if(it.machineInfo.osLanguage.getId() != Constants.OSLANGUAGE.ENGLISH && it.machineInfo.role == Constants.ROLE_TYPE.CLIENT){
                    ArrayList<String> setChromeLocalLang = new ArrayList<String>()
                    setChromeLocalLang.add("REG ADD \"HKLM\\SOFTWARE\\Wow6432Node\\Policies\\Google\\Chrome\" /v ApplicationLocaleValue /t REG_SZ /d ${it.machineInfo.osLanguage.getLang()} /f")
                    setChromeLocalLang.add("REG ADD \"HKLM\\SOFTWARE\\Wow6432Node\\Policies\\Google\\Chrome\\ForcedLanguages\" /v 1 /t REG_SZ /d ${it.machineInfo.osLanguage.getLang()} /f")
                    setChromeLocalLang.each {oneCmd ->
                        AResult oneRes = it.execute(oneCmd, 30, true)
                        if(Constants.RESULT_TYPE.SUCCESS != oneRes.ResultType || oneRes.exitCode != 0) {
                            m_aasdk.Log.Error("Issue executing on ${it.getName()}: ${oneCmd}")
                            toReturn = false
                        }
                    }
                    m_aasdk.Log.Info("ChromeConfig: Set the chrome to Local Language on Windows machine: ${it.getName()}")
                }

                boolean disableChromeAutoUpdate = Boolean.parseBoolean(m_aasdk.Config.getUserParamItem("DISABLE_CHROME_AUTO_UPDATE"))
                if(disableChromeAutoUpdate) {
                    ArrayList<String> disableChromeUpdateCommands = new ArrayList<String>()
                    // Commands to disable the Chrome auto update feature
                    disableChromeUpdateCommands.add("REG ADD \"HKLM\\SOFTWARE\\Policies\\Google\\Update\"")
                    disableChromeUpdateCommands.add("REG ADD \"HKLM\\SOFTWARE\\Policies\\Google\\Update\" /v UpdateDefault /t REG_DWORD /d 0 /f")
                    disableChromeUpdateCommands.add("REG ADD \"HKLM\\SOFTWARE\\Policies\\Google\\Update\" /v DisableAutoUpdateChecksCheckboxValue /t REG_DWORD /d 1 /f")
                    disableChromeUpdateCommands.add("REG ADD \"HKLM\\SOFTWARE\\Policies\\Google\\Update\" /v AutoUpdateCheckPeriodMinutes /t REG_DWORD /d 0 /f")
                    disableChromeUpdateCommands.add("REG ADD \"HKLM\\SOFTWARE\\Wow6432Node\\Policies\\Google\\Update\"")
                    disableChromeUpdateCommands.add("REG ADD \"HKLM\\SOFTWARE\\Wow6432Node\\Policies\\Google\\Update\" /v UpdateDefault /t REG_DWORD /d 0 /f")
                    disableChromeUpdateCommands.add("REG ADD \"HKLM\\SOFTWARE\\Wow6432Node\\Policies\\Google\\Update\" /v DisableAutoUpdateChecksCheckboxValue /t REG_DWORD /d 1 /f")
                    disableChromeUpdateCommands.add("REG ADD \"HKLM\\SOFTWARE\\Wow6432Node\\Policies\\Google\\Update\" /v AutoUpdateCheckPeriodMinutes /t REG_DWORD /d 0 /f")

                    disableChromeUpdateCommands.each {oneCmd ->
                        AResult oneRes = it.execute(oneCmd, 30, true)
                        if(Constants.RESULT_TYPE.SUCCESS != oneRes.ResultType || oneRes.exitCode != 0) {
                            m_aasdk.Log.Error("Issue executing on ${it.getName()}: ${oneCmd}")
                            toReturn = false
                        }
                    }
                    m_aasdk.Log.Info("ChromeConfig: Disabled the Chrome Auto Update Feature on Windows machines: ${it.getName()}")
                }
            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception configuring Chrome", ex)
                toReturn = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Configure", timingName, toReturn, it.machineInfo, appLayerItem)
            }
        }

        m_aasdk.Log.Info("ChromeConfig: Configure() ${toReturn}")
        return toReturn
    }
}
