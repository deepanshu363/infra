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
 * NodeJS configuration
 */
class NodeJS extends Application {
    NodeJS(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installNodeJsResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = deployNodeJs(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Info("Caught exception installing NodeJS", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installNodeJsResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installNodeJsResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installNodeJsResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installNodeJsResult.toString()}")
        return installNodeJsResult.success
    }

    boolean deployNodeJs(Machine theMachine = null) {
        boolean overallResult = true
        boolean prependWithCmd = false
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String theExecutable = destinationFullFilePath

        String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)
        m_aasdk.Log.Info("deployNodeJs Install: ${this.appLayerItem}")


        if(theMachine.getOSType() == Constants.OSTYPE.WINDOWS && appLayerItem.path.toString().toLowerCase().endsWith(".msi")) {
            prependWithCmd = true
            theExecutable = theExecutable.replace("//", "/")
            theExecutable = theExecutable.replace("/", "\\\\")
            theExecutable = "msiexec /i \"${theExecutable}\" /L*V ${m_aasdk.Config.getAutomationDir()}/${appLayerItem.getName()}_MSI.log"
        }

        if(theMachine.getOSType() == Constants.OSTYPE.LINUX && appLayerItem.path.toString().toLowerCase().endsWith("tar.xz")) {
            destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())
            theExecutable = destinationFullFilePath
            theExecutable = theExecutable.replace("\\", "")
            String fileName = appLayerItem.path.toString().substring(0, appLayerItem.path.toString().length() - 7)
            fileName = "/Users/Interop/"+fileName

            m_aasdk.Log.Info("The executable ${theExecutable} ")
            m_aasdk.Log.Info("The filename ${fileName} ")

            // Setup Linux prerequisites
            if(!setupTarLinux(theMachine)) {
                m_aasdk.Log.Warn("Unable to setup prerequisites...")
            }

            // Upload TAR file
            if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
                overallResult = false
            }

            // Extract TAR file
            theExecutable = "sudo tar xf \"${theExecutable}\" -C \"/Users/Interop\""
            AResult installOutcome = theMachine.execute(theExecutable, 2400, prependWithCmd)
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
            overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS

            // Setup Linux prerequisites
            if(!installNodeLinux(theMachine, fileName)) {
                m_aasdk.Log.Warn("Unable install NodeJS...")
                overallResult = false
            }

            return overallResult
        }

        if(theMachine.getOSType() == Constants.OSTYPE.MAC && appLayerItem.path.toString().toLowerCase().endsWith(".pkg")) {
            destinationFullFilePath = theMachine.getUserDirForClients() + "/" + appLayerItem.path.toString()
            theExecutable = destinationFullFilePath
            theExecutable = theExecutable.replace("\\", "/")
            String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).password
            theExecutable = "bash --login -c \"echo ${password} | sudo -S installer -pkg ${theExecutable} -target /\""
        }

        appLayerItem.options.each {
            theExecutable += " " + it.toString()
        }
        m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")

        // Upload to each system and run exe with options
        if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
        }

        // Install NodeJS
        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")

        // Timeouts allocated based on python install
        // Update this once we get actual install data from production
        AResult installOutcome = theMachine.execute(theExecutable, 2400, prependWithCmd)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
        overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        return overallResult

    }

    boolean setupTarLinux(Machine theMachine) {
        boolean overallResult = true
        String localTarFile =  m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "Linux", "install_tar_xz.sh")
        String destinationFileName = "/Users/Interop/install_tar_xz.sh"
        m_aasdk.Log.Info("Moving install_tar_xz from "+localTarFile+" to "+destinationFileName)
        theMachine.uploadFile(localTarFile, destinationFileName)
        String theExecutable = "sudo bash \"${destinationFileName}\""
        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
        AResult executeOutcome = theMachine.execute(theExecutable, 2400, false)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${executeOutcome}")
        overallResult &= executeOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        return overallResult
    }

    boolean installNodeLinux(Machine theMachine, String extractedDestinationFolder) {
        boolean overallResult = true
        String localShFilePath =  m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "Linux", "install_nodejs.sh")
        // Update extracted destination directory in shell file
        File localShFile = new File(localShFilePath)
        if(!localShFile.exists()){
            m_aasdk.Log.Error("localShFile file does not exist at ${localShFilePath}...")
            return false
        }
        localShFile.text = localShFile.text.replace("#nodedir#", extractedDestinationFolder)
        m_aasdk.Log.Info("localShFile content: \n"+localShFile.text.toString())
        // Upload file to Linux machine
        String destinationFileName = "/Users/Interop/install_nodejs.sh"
        m_aasdk.Log.Info("Moving install_nodejs from "+localShFilePath+" to "+destinationFileName)
        theMachine.uploadFile(localShFilePath, destinationFileName)
        String theExecutable = "sudo bash \"${destinationFileName}\""
        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
        AResult executeOutcome = theMachine.execute(theExecutable, 2400, false)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}.")
        overallResult &= executeOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        return overallResult
    }
}
