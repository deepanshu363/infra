package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine

/**
 * NETCAT/NCAT/NC configuration
 */
class NETCAT extends Application {
    NETCAT(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installNetcatResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = deployNetcat(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Info("Caught exception installing Python", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installNetcatResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installNetcatResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installNetcatResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installNetcatResult.toString()}")
        return installNetcatResult.success
    }

    boolean deployNetcat(Machine theMachine = null) {
        boolean overallResult = true
        boolean prependWithCmd = false
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String theExecutable = destinationFullFilePath

        String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)
        m_aasdk.Log.Info("NETCAT Install: ${this.appLayerItem}")

        if(theMachine.getOSType() == Constants.OSTYPE.LINUX) {
            if(appLayerItem.path.toString().toLowerCase().endsWith(".sh")) {
                destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())
                theExecutable = destinationFullFilePath
                theExecutable = theExecutable.replace("\\", "")

                theExecutable = "sudo bash \"${theExecutable}\""
            }
            appLayerItem.options.each {
                theExecutable += " " + it.toString()
            }
            m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")

            // Upload to each system and run exe with options
            if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
            }

            // Install NETCAT
            m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")

            // Timeouts allocated based on python install
            // Update this once we get actual install data from production
            AResult installOutcome = theMachine.execute(theExecutable, 2400, prependWithCmd)
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
            overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
            return overallResult
        }

    }
}
