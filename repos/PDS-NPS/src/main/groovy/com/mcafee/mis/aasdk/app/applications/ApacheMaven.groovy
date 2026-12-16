package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * Apache Maven configuration
 */
class ApacheMaven extends Application {
    ApacheMaven(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("doInstall(): ${this.appLayerItem}")

        boolean toReturn = true
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        String zipPath = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + "\\" + appLayerItem.pathInCache
        m_aasdk.Log.Info("Source zip location: "+zipPath)
        String destFolder = "C:\\Program Files\\"
        String mavenPath = appLayerItem.path.toString()
        theMachines.each {
            String timingName = "Copy ${appLayerItem.name} ${it.machineInfo.masterVM} ${it.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                toReturn = it.uploadFile(m_aasdk.getConfig().projectRoot + "/appLayer", "C:/Automation", "append-to-path.ps1")
                if(!toReturn) {
                    m_aasdk.Log.Error("Unale to upload append-to-file.ps1")
                }
                m_aasdk.Log.Info("Uploading and unzipping ApacheMaven for ${it.getName()}")
                if(it.uploadFile(zipPath, zipPath) && it.unzip(zipPath, destFolder)) {
                    m_aasdk.Log.Info("ApacheMaven folder location in ${it.getName()} is ${destFolder} ")
                    // setting up the Environment Variable
                    mavenPath = destFolder + mavenPath.replace(".zip", "")
                    m_aasdk.Log.Info("Appending Maven path on ${it.name}")
                    AResult result = it.execute("powershell.exe -ExecutionPolicy Unrestricted -File c:\\Automation\\append-to-path.ps1 -pathToAppend \"${mavenPath}\\bin\"", 30, true)
                    m_aasdk.Log.Trace("Result: ${result}")
                    if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()) {
                        m_aasdk.Log.Error("ERROR: The system was unable to find the append the maven path: ${result}")
                        toReturn &= false
                    }
                } else {
                    m_aasdk.Log.Error("Unable to upload or unzip Apache Maven")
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
