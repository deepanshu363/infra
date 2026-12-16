package com.mcafee.mis.aasdk.app.applications


import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult

class Postgresql extends Application {

    Postgresql(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall(boolean upgrade = false) {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installPostgresqlResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = installPostgresql(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Info("Caught exception installing Postgresql", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installPostgresqlResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installPostgresqlResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installPostgresqlResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Warn("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installPostgresqlResult.toString()}")
        return installPostgresqlResult.success
    }
    boolean installPostgresql(Machine theMachine){
        boolean overallResult = false
        boolean prependWithCmd = false
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String theExecutable = destinationFullFilePath

        String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)
        
        if (theMachine.getOSType() == Constants.OSTYPE.LINUX && appLayerItem.path.toString().toLowerCase().endsWith(".sh")) {
            destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())
            theExecutable = destinationFullFilePath.replace("\\", "")
            theExecutable = "sudo bash \"${theExecutable}\""
            
            appLayerItem.options.each {
                theExecutable += " " + it.toString()
            }
            
            m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")
            
            // Upload to each system and run the script with options
            if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
            }

            // Install Postgresql
            m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
            
            AResult installOutcome = theMachine.execute(theExecutable, 2400, false)
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
            
            return installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        } else {
            m_aasdk.Log.Info("PostgresqlInstall: ${this.appLayerItem}. Skipping installation as the OS is not Linux or the file is not a shell script.")
            return overallResult
        }
        return overallResult
    }     
}


