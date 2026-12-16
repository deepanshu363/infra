package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.Files

class WinDebugger extends Application {
    WinDebugger(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem}")

        boolean toReturn = true
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        String zipPath = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + "\\" + appLayerItem.pathInCache
        m_aasdk.Log.Info("Source zip location: "+zipPath)

        if(zipPath != null) {
            Path path = Paths.get(zipPath)
            String fileNameWithExtension = path.getFileName().toString()
            int dotIndex = fileNameWithExtension.lastIndexOf('.')
            String fileName = fileNameWithExtension.substring(0, dotIndex)

            String destFolder = "C:\\WinDebugger"

            theMachines.each {mach ->
                String timingName = "Copy ${appLayerItem.name} ${mach.machineInfo.masterVM} ${mach.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                try {
                    m_aasdk.Log.StartTiming(timingName)
                    m_aasdk.Log.Info("Uploading and unzipping windebugger for ${mach.getName()}")

                     if(mach.uploadFile(zipPath, zipPath) && mach.unzip(zipPath, destFolder)) {
                        m_aasdk.Log.Info("WinDebugger folder location in ${mach.getName()} is ${destFolder} ")

                        toReturn &= true

                    }else if(zipPath.endsWith("ps1")) {
                        if(mach.uploadFile(zipPath,zipPath)) {
                            m_aasdk.Log.Info("uploaded ps file to client")
                            AResult res =  mach.execute("Powershell -File "+zipPath, 18000, true)
                            m_aasdk.Log.Info("Result from running powershell script is ${res}")
                            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS){
                                m_aasdk.Log.Error("Running shortcut ps failed for ${appLayerItem}")
                                return false
                            }
                        }
                        else {
                            m_aasdk.Log.Info("upload failure")
                        }
                    }
                     else {
                        m_aasdk.Log.Error("Unable to upload windebugger")
                        toReturn &= false
                    }
                } catch(Exception ex) {
                    m_aasdk.Log.Error("Caught exception: ", ex)
                    toReturn &= false
                } finally {
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("Install", timingName, toReturn, mach.machineInfo, appLayerItem)
                }
            }
        }
        else {
            m_aasdk.Log.Error("Unable to upload or unzip WinDebugger or did not find a zip file in path")
            toReturn &= false
        }
        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem} ${toReturn}")
        return toReturn
    }
}

