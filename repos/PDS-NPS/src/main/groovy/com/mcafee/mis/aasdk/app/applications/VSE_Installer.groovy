package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine

class VSE_Installer extends Application {

    VSE_Installer(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String itemPath = appLayer.downloadAppLayerItem(appLayerItem)
        if(null == itemPath) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERLOCATE, appLayerItem.artifactIdAndVbp)
        }

        machineList.each { theMachine ->
            // upload entire zip file
            if(!theMachine.uploadDirectory(new File(itemPath).getParent(), new File(destinationFullFilePath).getParent())) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getParent(), theMachine.getName())
            }
        }

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installApplicationResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            return installVSE(theMachine)
        }
        installApplicationResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installApplicationResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installApplicationResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installApplicationResult.toString()}")
        return installApplicationResult.success

    }

    boolean installVSE(Machine theMachine){
        boolean overallResult = true
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        boolean prependWithCmd = true
        String theExecutable = "\"${destinationFullFilePath}\""

        appLayerItem.options.each {
            theExecutable += " " + it.toString()
        }

        m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")
        m_aasdk.Log.Debug(appLayerItem.toString())

        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
        AResult installOutcome = theMachine.execute(theExecutable, 1800, prependWithCmd)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
        overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS

        return overallResult
    }
}