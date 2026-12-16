

package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.remoting.SmbFilesTwo
import groovy.json.JsonBuilder



class MSCI_Patches extends Application {
    MSCI_Patches(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }
    Map<String,Map<String,Map<String,String>>> msciResults = new HashMap<String, HashMap<String, HashMap<String,String>>>()

    //======================================================================
    //=== OVERRIDDEN METHODS
    //======================================================================
    boolean doInstall() {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installMSCIResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result = false
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = installMSCI(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception installing MSCI", ex)
                result = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }

            return result
        }
        installMSCIResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installMSCIResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installMSCIResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installMSCIResult.toString()}")
        return installMSCIResult.success
    }

    boolean installMSCI(Machine machine){
        boolean overallResult = true
        String installFile = "installmsci.bat"
        AResult result
        try {
            m_aasdk.Log.Info("-----------------------------------------------------------------")
            m_aasdk.Log.Info("Processing MSCI on ${machine.name}")
            m_aasdk.Log.Info("-----------------------------------------------------------------")

            // Copy the files local
            String fixPath = getMSCIFolder( machine)
            m_aasdk.Log.Info( "Source Files: " + fixPath)
            ArrayList kbFiles = getKBs(  fixPath, m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE), true)
            if( kbFiles ) {
                String remoteServer = "\\\\" + getServer( fixPath)
                // Connect to cache
                if(!machine.connectToShare(remoteServer, Constants.CREDENTIAL_TYPE.CACHE)) {
                    m_aasdk.Log.Warn("Connecting to share ${remoteServer} failed")
                    overallResult = false
                } else {
                    String localMSCIDir = "${m_aasdk.Config.getAutomationDir()}\\MSCI"
                    // Copy the files
                    Boolean success = false
                    int attempts=1
                    int maxAttempts=3
                    while(!success && attempts <= maxAttempts ) {
                        m_aasdk.Log.Info("Copying from  ${fixPath}  to ${localMSCIDir}")
                        String copyCommand = "echo d | XCOPY /E /I /Y ${fixPath} ${localMSCIDir}"
                        result = machine.execute(copyCommand, 3600, true)

                        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS && result.exitCode == 0) {
                            m_aasdk.Log.Info("Copy succeeded: ${result} and ${result.exitCode}")
                            success = true
                        } else {
                            m_aasdk.Log.Error("Copy failed: Result: ${result} and ${result.exitCode}")
                            attempts++
                        }
                    }
                    if(attempts > maxAttempts){
                        m_aasdk.Log.Error("Copy failed - Max retries reached: Result: ${result} and ${result.exitCode}")
                        overallResult = false
                    } else {
                        // Create the file to run the updates
                        String[] commands = ["echo sc config wuauserv start= demand > ${localMSCIDir}\\\\${installFile}",
                                             "echo net start wuauserv >> ${localMSCIDir}\\\\${installFile}",
                                             "echo for /f \"delims=\" %%f in ('dir /b ${localMSCIDir}\\*.msu') do wusa /quiet /norestart /log:\"c:\\automation\\msci\\%%f.evtx\" \"${localMSCIDir}\\%%f\" >> ${localMSCIDir}\\\\${installFile}",
                                             "echo net stop wuauserv >> ${localMSCIDir}\\\\${installFile}",
                                             "echo sc config BITS start= disabled >> ${localMSCIDir}\\\\${installFile}",
                                             "echo net stop BITS >> ${localMSCIDir}\\\\${installFile}"]
                        result = machine.execute(commands.join(" & "), 600, true)
                        if(result.exitCode != 0) {
                            m_aasdk.Log.Error("Error creating ${installFile}: ${result}")
                            overallResult = false
                        } else {
                            // Start running updates, and wait for upto 2.5 hours
                            m_aasdk.Log.Info("Executing ${localMSCIDir}\\${installFile} on ${machine.getName()}")
                            AResult installOutcome = machine.execute("${localMSCIDir}\\\\${installFile}", 9000, true)
                            m_aasdk.Log.Info("Finished executing ${installFile} on ${machine.getName()}. Result: ${installOutcome}")
                            overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
                            if(overallResult) {
                                m_aasdk.Log.Debug("Rebooting ${machine.name}")
                                machine.reboot()
                                // Wait for machine to be back after reboot
                                if(!machine.waitForNra(7200)) {
                                    overallResult = false
                                }
                            } else {
                                m_aasdk.Log.Error("Error installing MSCI on ${machine.name}")
                                overallResult = false
                            }
                        }
                    }
                    // Disconnect cache
                    if(!machine.disconnectShare(remoteServer)) {
                        m_aasdk.Log.Warn("Disonnecting share ${remoteServer} failed")
                        overallResult = false
                    }
                }
            } else {
                m_aasdk.Log.Info("No MSCI Updates found for ${machine.name} at ${fixPath}")
            }
        } catch(Exception e) {
            m_aasdk.Log.Info("Exception MSCI doInstall():" + e.message)
        }
        return overallResult
    }

    boolean doValidate() {
        return true
    }

    boolean doConfigure() {
        return true
    }

    //======================================================================
    //=== HELPER FUNCTIONS
    //======================================================================
    private String getServer( String path) {
        int idx = path[0] == '\\' ? 2 : 0
        String[] parts = path.split( "\\\\")
        String retVal = parts[idx]
        m_aasdk.Log.Debug( "getServer: ${retVal}")
        return retVal
    }

    private String getFolder( String path) {
        int idx = path[0] == '\\' ? 3 : 1
        String[] parts = path.split( "\\\\")
        String retVal = null
        if( idx < parts.size()) {
            retVal = parts[idx..-1].join(Helper.SLASH)
            m_aasdk.Log.Debug( "getFolder: ${retVal}")
        }
        return retVal
    }

    private ArrayList<String> getKBs( String path, Credential creds, Boolean fullName) {
        SmbFilesTwo files = new SmbFilesTwo( getServer(path), creds.domain, creds.username, creds.password, m_aasdk)
        ArrayList kbFiles = files.remoteFileList( getFolder(path), files)
        if( !fullName) {
            kbFiles.eachWithIndex { file, i -> kbFiles[i] = file.find("[Kk][Bb][0-9]*")}
        }

        m_aasdk.Log.Debug( "getKBs: ${kbFiles}")

        return kbFiles
    }

    private String getMSCIFolder(Machine machine) {
        String bitness = machine.getOSBitness().id == "32" ? "86" : machine.getOSBitness().id

        m_aasdk.Log.Trace("AppLayerItem.relativeCachePath()" + appLayerItem.relativeCachePath())
        String relativeCachePath = appLayerItem.relativeCachePath()
        String parentFolder = new File(relativeCachePath).getParent()

        return m_aasdk.Config.joinPaths(m_aasdk.Config.getCaasFQDNEx(m_aasdk.Config.getJqmFqdn(), machine.machineInfo.ipStack), parentFolder)
    }

    private void AddKbResult(String osVer,String bitness, String kb, String kbStatus){
        Boolean osExists = msciResults.containsKey(osVer)
        if(!osExists){
            msciResults.put(osVer,new HashMap<String, HashMap>(){{put(bitness,new HashMap<String,String>(){{put(kb,kbStatus)}})}})
        } else{
            Boolean osBitnessExists = msciResults.get(osVer).containsKey(bitness)
            if(!osBitnessExists){
                Map<String,HashMap<String,String>> tmpBitness = new HashMap<String,HashMap<String,String>>(){{put(bitness,new HashMap<String,String>(){{put(kb,kbStatus)}})}}
                msciResults.get(osVer).putAll(tmpBitness)
            } else{
                msciResults.get(osVer).get(bitness).put(kb,kbStatus)
            }
        }
    }

    private Boolean WriteOsKbResults(){
        try {
            def json = new JsonBuilder()
            json MSCI_RESULTS: msciResults
            m_aasdk.Log.Info("MSCI Results:  ${json.toString()}")
            ArrayList<Machine> ctrlMach = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
            String cmd = "echo ${json.toString()} > ${m_aasdk.Config.getAutomationDir()}\\MSCI_Results.json"
            AResult res = ctrlMach[0]?.executeAsync(cmd,60,true)
            if(res.resultType != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("failed to write MSCI Results file to the controller")
                return false
            }
        } catch(Exception e){
            m_aasdk.Log.Error("an exception occured in WriteOsKbResults(), exception:  ${e.message}")
            return false
        }
        return true
    }

}
