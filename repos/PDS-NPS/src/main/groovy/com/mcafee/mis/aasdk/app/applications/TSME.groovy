package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine


class TSME extends Application {
    TSME(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall(boolean upgrade = false) {
        m_aasdk.Log.Info("TSME: ${this.appLayerItem}")
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"
        Map<String, Object> mapOfArgs = new HashMap<>()
        mapOfArgs.put("upgrade", upgrade)
        Boolean result = false
        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installApplicationResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            result = installApplication(theMachine)
        }
        return result
    }

    boolean installApplication(Machine theMachine){
        boolean overallResult = true
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String theExecutable
        String targetDir

        boolean prependWithCmd = false
        theExecutable = destinationFullFilePath
        m_aasdk.Log.Info("app layer item : ${appLayerItem.path.toString().toLowerCase()}")
        if(appLayerItem.path.toString().toLowerCase().endsWith(".bat")) {
            m_aasdk.Log.Info("here : ${appLayerItem.getName()} to ${theMachine.getName()}")
            prependWithCmd = true
            theExecutable = "\"${theExecutable}\""
            m_aasdk.Log.Info("executable : ${theExecutable}")
        }
        appLayerItem.options.each {
            theExecutable += " " + it.toString()
        }
        m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")
        m_aasdk.Log.Debug(appLayerItem.toString())

        boolean uploadParent = false
        appLayerItem.attrs.each {
            if(it.toLowerCase().contains("include_all_files")) {
                uploadParent = true
            }
        }

        String itemPath = appLayer.downloadAppLayerItem(appLayerItem)
        if(null == itemPath) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERLOCATE, appLayerItem.artifactIdAndVbp)
        }
        if(uploadParent) {
            String destPathToParent = new File(destinationFullFilePath).getParent().replace("_zip", ".zip")
            String itemPathParent = new File(itemPath).getParent().replace("_zip", ".zip")
            m_aasdk.Log.Debug("Uploading ${itemPathParent} to ${destPathToParent}")
            if(!theMachine.uploadFile(itemPathParent, destPathToParent)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPathParent).getName(), theMachine.getName())
            }
            if (!theMachine.unzip(destPathToParent, destPathToParent.replace(".zip", "_zip"))) {
                m_aasdk.Log.Error("Failed to unzip the zipped directory ${destPathToParent}")
                return false
            }
            m_aasdk.Log.Debug("Unzipped ${destPathToParent} and deleted zip on ${theMachine.getName()}")
        } else {
            if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
            }
        }
        m_aasdk.Log.Info("executable again : ${theExecutable}")
        if(appLayerItem.path.toString().toLowerCase().endsWith(".exe")) {
            m_aasdk.Log.Info("now is the time:`")
            String localBatFile =  m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "TSME", "Silent.bat")
            String destination = new File(destinationFullFilePath).getParent()
            String destinationFileName = destination + "\\Silent.bat"
            m_aasdk.Log.Info("Moving silent bat from "+localBatFile+" to "+destinationFileName)
            theMachine.uploadFile(localBatFile, destinationFileName)
            m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
            m_aasdk.Log.Info("prepend cmd : ${prependWithCmd}")
            theExecutable = destinationFileName
            AResult installOutcome = theMachine.execute(theExecutable, installTimeout, prependWithCmd)
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
            overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS

            return overallResult;
        }
        return true
    }
}