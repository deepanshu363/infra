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

class Curl extends Application {
    Curl(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem}")

        boolean toReturn = true
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        String zipPath = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + "\\" + appLayerItem.pathInCache
        m_aasdk.Log.Info("Source zip location: "+zipPath)

        if(zipPath != null && zipPath.contains('.')) {
            Path path = Paths.get(zipPath)
            String fileNameWithExtension = path.getFileName().toString()
            int dotIndex = fileNameWithExtension.lastIndexOf('.')
            String fileName = fileNameWithExtension.substring(0, dotIndex)

            String destFolder = "C:\\Curl"

            theMachines.each {mach ->
                String timingName = "Copy ${appLayerItem.name} ${mach.machineInfo.masterVM} ${mach.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                try {
                    m_aasdk.Log.StartTiming(timingName)
                    m_aasdk.Log.Info("Uploading and unzipping Curl for ${mach.getName()}")
                    if(mach.uploadFile(zipPath, zipPath) && mach.unzip(zipPath, destFolder)) {
                        m_aasdk.Log.Info("Curl folder location in ${mach.getName()} is ${destFolder} ")

                        // Add curl to PATH for all users, after install
                        m_aasdk.Log.Info("Adding Curl to PATH.")
                        toReturn = mach.uploadFile(m_aasdk.getConfig().projectRoot + "/appLayer", "C:/Automation", "append-to-path.ps1")
                        if(!toReturn) {
                            m_aasdk.Log.Error("Unable to upload append-to-path.ps1")
                        }
                        String addToPathCommand = "powershell.exe -ExecutionPolicy Unrestricted -File c:\\Automation\\append-to-path.ps1 -pathToAppend \"C:\\Curl\\${fileName}\\bin\""
                        m_aasdk.Log.Info("addToPathCommand: " + addToPathCommand)
                        AResult res = mach.execute(addToPathCommand, 60, true)
                        m_aasdk.Log.Info(res)
                        if(Constants.RESULT_TYPE.SUCCESS != res.getResultType()) {
                            m_aasdk.Log.Error("Unable to add python to path: ${res}")
                            addFailedMachine(mach)
                            toReturn &= false
                        }


                    } else {
                        m_aasdk.Log.Error("Unable to upload or unzip Curl")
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
            m_aasdk.Log.Error("Unable to upload or unzip Curl or did not find a zip file in path")
            toReturn &= false
        }
        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem} ${toReturn}")
        return toReturn
    }
}

