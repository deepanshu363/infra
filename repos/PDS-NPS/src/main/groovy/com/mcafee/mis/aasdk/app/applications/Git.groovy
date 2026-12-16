package com.mcafee.mis.aasdk.app.applications


import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult

class Git extends Application {

    Git(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall(boolean upgrade = false) {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installGitResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = installGit(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Info("Caught exception installing Git", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installGitResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installGitResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installGitResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Warn("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installGitResult.toString()}")
        return installGitResult.success
    }

    boolean installGit(Machine theMachine){
        boolean overallResult = false
        if(theMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
            m_aasdk.Log.Info("GitInstall: ${this.appLayerItem}. Overriding to base class's implementation of installApplication")
            boolean installOutcome = super.installApplication(theMachine)
            if (installOutcome) {
                m_aasdk.Log.Info("Git installed successfully. Adding usr\\bin to the System PATH...")
                if(theMachine.setEnvironmentVariable("Path", "\"%Path%;C:\\Program Files\\Git\\usr\\bin\"")) {
                    m_aasdk.Log.Info("Successfully added GIT to PATH environment variable in ${theMachine.getName()}")
                    installOutcome = true
                } else {
                    m_aasdk.Log.Warn("Unable to add GIT to PATH environment variable in ${theMachine.getName()}")
                    installOutcome = false
                }
            }
            return installOutcome
        } else {
            m_aasdk.Log.Info("GitInstall: ${this.appLayerItem}. else block")
            boolean prependWithCmd = false
            String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
            String theExecutable = destinationFullFilePath

            String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)
            m_aasdk.Log.Info("GitInstall: ${this.appLayerItem}")
            if(theMachine.getOSType() == Constants.OSTYPE.MAC) {
                m_aasdk.Log.Info("GitInstall: ${this.appLayerItem}. On a mac")
                destinationFullFilePath = theMachine.getUserDirForClients() + "/" + appLayerItem.path.toString()

                theExecutable = destinationFullFilePath
                theExecutable = theExecutable.replace("\\", "/")
                String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).password
                theExecutable = "bash --login -c \"echo ${password} | sudo -S installer -pkg ${theExecutable} -target /\""
            }
            else if(theMachine.getOSType() == Constants.OSTYPE.LINUX && appLayerItem.path.toString().toLowerCase().endsWith(".sh")) {
                destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())
                theExecutable = destinationFullFilePath
                theExecutable = theExecutable.replace("\\", "")

                theExecutable = "sudo bash \"${theExecutable}\""
            }
            appLayerItem.options.each {
                theExecutable += " " + it.toString()
            }
            m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")
            // upload to each system and run exe with options
            if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
            }

            // Install Git
            m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")

            AResult installOutcome = theMachine.execute(theExecutable, 2400, prependWithCmd)
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
            return installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        }
        return overallResult
    }

}
