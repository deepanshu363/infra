package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetPodNumber

import java.text.SimpleDateFormat

class MicrosoftOffice extends Application {
    MicrosoftOffice(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    String msoDestDir = "${m_aasdk.Config.getAutomationDir()}\\MicrosoftOffice"
    String pathToInstaller = appLayerItem.path.toString()
    ArrayList<String> options = appLayerItem.options

    boolean doInstall() {

        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installMSOResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            boolean result
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                if(theMachine.getOSType() == Constants.OSTYPE.MAC) {
                    String pkgFilepath = appLayer.downloadAppLayerItem(appLayerItem)
                    String destinationFullFilePath = theMachine.getUserDirForClients() + "/MicrosoftOffice/" + new File(pathToInstaller).getName()
                    m_aasdk.Log.Info("Upload File from pkgFilepath: ${pkgFilepath} to destinationFullFilePath: ${destinationFullFilePath}")
                    if(!theMachine.uploadFile(pkgFilepath, destinationFullFilePath)) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(pkgFilepath).getName(), theMachine.getName())
                        result = false
                    } else {
                        m_aasdk.Log.Info("MSO pkg file Upload Successful for machine: ${theMachine.getName()}")
                        result = true
                    }
                } else {
                    result = copyMSOFromCache(theMachine, 1)
                }
                if(result) {
                    result = installMSO(theMachine, 20, 1)
                }
            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception installing MicrosoftOffice", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installMSOResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installMSOResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installMSOResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installMSOResult.toString()}")
        return installMSOResult.success
    }


    boolean copyMSOFromCache(Machine oneMachine, int retries){
        boolean overallResult = true
        m_aasdk.Log.Info("copyMSOFromCache(): Copying ${appLayerItem} to machine ${oneMachine}")

        String cacheLocation = m_aasdk.Config.getCaasFQDNEx(m_aasdk.Config.getJqmFqdn(), oneMachine.machineInfo.ipStack)
        m_aasdk.Log.Debug("Executable file name is ${pathToInstaller}")
        String zipFileName = new File(pathToInstaller).getParent()
        String msoDirInCache = "${cacheLocation}\\${appLayerItem.relativeCacheFolder()}"

        if(!oneMachine.connectToShare(cacheLocation, Constants.CREDENTIAL_TYPE.CACHE)) {
            m_aasdk.Log.Warn("Connecting to share ${cacheLocation} failed on ${oneMachine.getName()}")
            return false
        }

        String msoZipInCache = m_aasdk.Helper.sanitizeRemotePath(msoDirInCache + "\\${zipFileName}")
        m_aasdk.Log.Info("Download MSO file from cache: ${msoZipInCache}")

        String copyCommand = "echo d | XCOPY /E /I /Y ${msoZipInCache} ${msoDestDir}"
        if(oneMachine.getOSLanguage() == Constants.OSLANGUAGE.FRENCH){
            copyCommand = "echo d | XCOPY /E /I /Y ${msoZipInCache} ${msoDestDir}\\"
            m_aasdk.Log.Info("Setting the destination path for ${appLayerItem} on ${oneMachine.getName()}: ${copyCommand}")
        }

        AResult result = oneMachine.execute(copyCommand, 800, true)

        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS && oneMachine.fileExists("${msoDestDir}\\${zipFileName}")) {
            m_aasdk.Log.Info("Copying from ${msoDirInCache} to ${msoDestDir} succeeded on ${oneMachine.getName()}. Result: ${result}")
            m_aasdk.Log.Trace("Unzipping file: ${msoDestDir}\\${zipFileName} on ${oneMachine.getName()}")
            if(!oneMachine.unzip("${msoDestDir}\\${zipFileName}", msoDestDir)) {
                m_aasdk.Log.Error("Extracting ${zipFileName} to ${msoDestDir} was unsuccessful on ${oneMachine.getName()}")
                overallResult = false
            } else {
                m_aasdk.Log.Info("Unzipping ${zipFileName} to ${msoDestDir} succeeded on ${oneMachine.getName()}")
            }
        } else {
            m_aasdk.Log.Error("Copying from ${msoDirInCache} to ${msoDestDir} failed on ${oneMachine.getName()}. Result: ${result}")
            if(retries!=0){
                if(!oneMachine.disconnectShare(cacheLocation)) {
                    m_aasdk.Log.Warn("Deleting the connection to ${cacheLocation} failed on ${oneMachine.getName()}")
                }
                overallResult = retryMsoStep(oneMachine, "COPY")
            } else {
                m_aasdk.Log.Error("Copying from ${msoDirInCache} to ${msoDestDir} failed on ${oneMachine.getName()}. Result: ${result}")
                overallResult = false
            }
        }

        if(!oneMachine.disconnectShare(cacheLocation)) {
            m_aasdk.Log.Warn("Deleting the connection to ${cacheLocation} failed on ${oneMachine.getName()}")
        }
        return overallResult
    }

    boolean retryMsoStep(Machine oneMachine, String stepName) {
        m_aasdk.Log.Trace("Retrying the ${stepName} of Office zip file on ${oneMachine}")
        if(oneMachine.rebootAndWaitForNra(300)) {
            if(stepName.contains("COPY")){
                return copyMSOFromCache(oneMachine, 0)
            } else {
                return installMSO(oneMachine, 20, 0)
            }
        } else {
            m_aasdk.Log.Error("Machine ${oneMachine.getName()} did not come back after reboot..")
            return false
        }
    }

    boolean installMSO(Machine oneMachine, int waitTimeInMins, int retries) {
        boolean overallResult = true
        String installCommand
        m_aasdk.Log.Info("Install MSO")
        if(oneMachine.getOSType() == Constants.OSTYPE.MAC){
            String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).password
            msoDestDir = oneMachine.getUserDirForClients() + "/MicrosoftOffice"
            installCommand = "bash --login -c \"echo ${password} | sudo -S installer -pkg ${msoDestDir}/${new File(pathToInstaller).getName()} -target /\""
        } else {
            installCommand = "start /wait ${msoDestDir}\\${new File(pathToInstaller).getName()}"
        }
        //Check if options is not empty
        if (!options.isEmpty()){
            for (item in options){
                installCommand = "${installCommand} ${item.toString()}"
            }
        }
        m_aasdk.Log.Info("installMSO(): Executing MSO Install cmd ${installCommand} on ${oneMachine}")
        AResult installOutcome = oneMachine.execute(installCommand, waitTimeInMins * 60,true)
        if(installOutcome.getResultType() == Constants.RESULT_TYPE.ERROR) {
            m_aasdk.Log.Error("${appLayerItem.artifactId} installation failed on ${oneMachine.getName()}. Result: ${installOutcome}")
            if(retries!=0){
                overallResult = retryMsoStep(oneMachine, "INSTALL")
            } else {
                m_aasdk.Log.Error("${appLayerItem.artifactId} installation failed on ${oneMachine.getName()}. Result: ${installOutcome}")
                overallResult = false
            }
        } else {
            m_aasdk.Log.Info("${appLayerItem.artifactId} installation succeeded on ${oneMachine.getName()}. Result: ${installOutcome}")
        }
        ArrayList appItems = m_aasdk.Config.getAppLayerItemsByName("ExchangeServer2019")

        if(!appItems.isEmpty()) {
            m_aasdk.Log.Info("Exchange Server is in the config, so importing ssl cert")
            importCert(oneMachine)
        }
        return overallResult
    }

    boolean importCert(Machine oneMachine) {
        m_aasdk.Log.Info("we here in install:")
        m_aasdk.Log.Info("so the machine is"+oneMachine.toString())

        String podPath = oneMachine.toString().substring(0, 3)+"EXCHSRV."+oneMachine.toString().substring(0, 3)+"int."+oneMachine.toString().substring(0, 3)+".local"
        m_aasdk.Log.Info("so the pod path is "+podPath)
        String importSSLCmd = "powershell -command \"Import-Certificate -FilePath \"\\\\${podPath}\\c\$\\exchange.cer\" -CertStoreLocation Cert:\\LocalMachine\\root\""
        m_aasdk.Log.Info("verifying Server, Executing '${importSSLCmd}' on ${oneMachine}")

        AResult verify_cert_import =  oneMachine.execute(importSSLCmd,60, true)
        m_aasdk.Log.Info("cert import result: ${verify_cert_import}")
        if(verify_cert_import.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to import cert on machine ${oneMachine}, ${verify_cert_import}")
            return false
        }
    }

    boolean doValidate() {
        m_aasdk.Log.Debug("validate(): ${appLayerItem}")
        long timeout = 10 * 60 * 1000 //10 minutes
        long startTime = System.currentTimeMillis()
        String installationFolder, msoFolderName
        ArrayList<Machine> machinesToValidate = machineList.clone()
        String msoVersion =  appLayerItem.version
        String matches = ((msoVersion =~ /20\d{2}/)[0]).toString()
        msoFolderName = "Office" + matches[-2..-1]
        if(appLayerItem.version.startsWith("2021")){
            msoFolderName = "Office16"
        }
        while(!machinesToValidate.isEmpty() && System.currentTimeMillis() < startTime + timeout) {
            m_aasdk.Log.Debug("Validating on ${machinesToValidate} for ${appLayerItem.name} activation")
            Iterator mIterator = machinesToValidate.iterator()
            mIterator.each { oneMachine ->
                if(appLayerItem.attrs.contains("32") && oneMachine.getOSBitness() == Constants.BITNESS.X64) {
                    installationFolder = "C:\\Program Files (x86)\\Microsoft Office\\${msoFolderName}"
                } else {
                    installationFolder = "C:\\Program Files\\Microsoft Office\\${msoFolderName}"
                }
                m_aasdk.Log.Debug("Executing \"cscript.exe ${installationFolder}\\OSPP.VBS /dstatus\" on ${oneMachine.getName()}")
                AResult result = oneMachine.execute("cscript.exe \"${installationFolder}\\OSPP.VBS\" /dstatus", 60, true)
                if(Constants.RESULT_TYPE.SUCCESS == result.getResultType() && result.getStdOut().contains("LICENSE STATUS:  ---LICENSED---")) {
                    m_aasdk.Log.Info("${appLayerItem.name} activation successful on ${oneMachine.getName()}")
                    mIterator.remove()
                } else {
                    m_aasdk.Log.Debug("${appLayerItem.name} is not activated yet on ${oneMachine.getName()}, result: ${result}. Retrying...")
                }
            }
            Thread.sleep(30000)
        }
        if(!machinesToValidate.isEmpty()) {
            m_aasdk.Log.Warn("${appLayerItem.name} license has not been activated yet on ${machinesToValidate}. Timing out after 10 mins, check Office activation status and the remaining grace period before use.")
            String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
            Map<String, String> messagesToReturn = new HashMap<>()
            messagesToReturn.put(timeStamp,"${appLayerItem.name} license has not been activated yet on ${machinesToValidate}. Timing out after 10 mins, check Office activation status and the remaining grace period before use.")
            appLayer.writePodBuildResultsFile(messagesToReturn)
        }
        m_aasdk.Log.Info("${appLayerItem.name} has been activated on all requested systems")
        return true
    }

    boolean doConfigure(){
        m_aasdk.Log.Info("Configuring MS Office on the machines..")
        String taskName = "ApplicationConfigure-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"
        boolean  toReturn = true;

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult ConfigurationResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            return configureOfficeOnOneVM(theMachine)
        }
        ConfigurationResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        ConfigurationResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        ConfigurationResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${ConfigurationResult.toString()}")
        toReturn = ConfigurationResult.success



        return toReturn
    }

    boolean configureOfficeOnOneVM(Machine oneMachine){
        boolean overallResult = true
        AResult result
        if(appLayerItem.version.startsWith("202")){
            String PSTLoc = "C:\\Users\\cdaauto\\Documents\\Outlook Files"
            //These steps should be common for Office 2021 and above
            m_aasdk.Log.Info("Setting up PST for Outlook to work..")
            result = oneMachine.execute("mkdir \"${PSTLoc}\"", 60, true)
            if(Constants.RESULT_TYPE.SUCCESS != result.getResultType() || 0 != result.getExitCode()){
                overallResult = false
                m_aasdk.Log.Error("Failed to create the dir ${PSTLoc} on ${oneMachine.getName()}")
            }
            result = oneMachine.execute("xcopy \"${msoDestDir}\\Outlook.pst\" \"${PSTLoc}\\Outlook.pst*\" /s /Y", 60, true)
            if(Constants.RESULT_TYPE.SUCCESS != result.getResultType() || 0 != result.getExitCode()){
                overallResult = false
                m_aasdk.Log.Error("Failed to copy the PST from '${msoDestDir}\\outlook.pst' to '${PSTLoc}' on ${oneMachine.getName()}")
            }

            String installationFolder, msoFolderName
            msoFolderName = "Office16" //Currently Office 2021 and 2022 gets installed as Office 2016. Might have to change this later.
            installationFolder = "C:\\Program Files\\Microsoft Office\\${msoFolderName}"
            if(appLayerItem.attrs.contains("32") && oneMachine.getOSBitness() == Constants.BITNESS.X64) {
                installationFolder = "C:\\Program Files (x86)\\Microsoft Office\\${msoFolderName}"
            }
            String officeKeyFromUI = m_aasdk.Config.getUserParamItem("office_activation_key")
            if(!officeKeyFromUI.isEmpty()) {
                m_aasdk.Log.Info("Activate it with what user has provided")
                result = oneMachine.execute("cscript.exe \"${installationFolder}\\OSPP.VBS\" /inpkey:${officeKeyFromUI}", 60, true)
                if(Constants.RESULT_TYPE.SUCCESS != result.getResultType() || 0 != result.getExitCode() || result.toString().contains("ERROR CODE")){
                    //to not make lease fail because activation failed
                    overallResult = true
                    m_aasdk.Log.Error("Failed to run the cmd : 'OSPP.VBS /inpkey:' and office activation failed on ${oneMachine.getName()}")
                }
            }
            else {
                m_aasdk.Log.Info("Activate it with trial version")
                result = oneMachine.execute("cscript.exe \"${installationFolder}\\OSPP.VBS\" /inpkey:FXYTK-NJJ8C-GB6DW-3DYQT-6F7TH", 60, true)
                if(Constants.RESULT_TYPE.SUCCESS != result.getResultType() || 0 != result.getExitCode()) {
                    overallResult = false
                    m_aasdk.Log.Error("Failed to run the cmd : 'OSPP.VBS /inpkey:NMMKJ-6RK4F-KMJVX-8D9MJ-6MWKP' on ${oneMachine.getName()}")
                }
            }
            result = oneMachine.execute("cscript.exe \"${installationFolder}\\OSPP.VBS\" /act", 60, true)
            if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()  || 0 != result.getExitCode()){
                overallResult = false
                m_aasdk.Log.Error("Failed to run the cmd : 'OSPP.VBS /act' on ${oneMachine.getName()}")
            }

            m_aasdk.Log.Info("Adding the registry entries..")
            result = oneMachine.execute("regedit /s ${msoDestDir}\\LM.reg", 60, true)
            if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()  || 0 != result.getExitCode()){
                overallResult = false
                m_aasdk.Log.Error("Failed to run LM.reg on ${oneMachine.getName()}")
            }

            result = oneMachine.execute("regedit /s ${msoDestDir}\\LU.reg", 60, true)
            if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()  || 0 != result.getExitCode()){
                overallResult = false
                m_aasdk.Log.Error("Failed to run LU.reg on ${oneMachine.getName()}")
            }
        }

        result = oneMachine.execute("reg add HKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Office\\ClickToRun\\Configuration /v UpdatesDisabledReason /t REG_SZ /d oem /f", 60 , true)
        if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()  || 0 != result.getExitCode()){
            overallResult = false
            m_aasdk.Log.Error("Failed to add key to disable Office Updates on ${oneMachine.getName()}")
        }

        m_aasdk.Log.Debug("Deleting ${appLayerItem.name} directory ${msoDestDir} on ${oneMachine.getName()}")
        if(!oneMachine.deleteDirectory(msoDestDir)) {
            m_aasdk.Log.Warn("${appLayerItem.name} directory ${msoDestDir} could not be deleted on ${oneMachine.getName()}")
        }

        return overallResult
    }

}