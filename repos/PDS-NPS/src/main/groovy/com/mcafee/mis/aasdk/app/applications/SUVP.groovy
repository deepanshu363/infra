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



class SUVP extends Application {
    SUVP(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }
    Map<String,Map<String,Map<String,String>>> suvpResults = new HashMap<String, HashMap<String, HashMap<String,String>>>()

    //======================================================================
    //=== OVERRIDDEN METHODS
    //======================================================================
    boolean doInstall() {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installSUVPResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result = false
            try {
                m_aasdk.Log.StartTiming(timingName)
                //Install ESU license for W2K8R2 abd W7 before installing SUVP.

                //Install ESU licenses refer https://confluence-lvs.prod.mcafee.com/display/PDSI/WIN7+and+W2K8R2+ESU
                //Add ESU license for W2K8R2
                if(theMachine.m_machineInfo.os_version == Constants.OSVERSION.WIN2K8R2) {
                    m_aasdk.Log.Info("Adding W2K8R2 ESU License")
                    //Year 1
                    // theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk 32TRD-3DRD4-7VC86-897YY-D99WW\"",10,true)
                    // theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 553673ed-6ddf-419c-a153-b760283472fd\"",30,true)
                    //Year 2
//                theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk JYY88-JHHPH-PVV8C-RG3GV-H2CCW\"",10,true)
//                theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 04fa0286-fa74-401e-bbe9-fbfbb158010d\"",30,true)
                    //Year 3
                    theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk PYBW2-TXR69-VGD3P-D3HXF-GC4RX\"", 10, true)
                    theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 16c08c85-0c8b-4009-9b2b-f1f7319e45f9\"", 30, true)
                }

                //Add ESU license for WIN7
                if(theMachine.m_machineInfo.os_version == Constants.OSVERSION.WIN7) {
                    m_aasdk.Log.Info("Adding WIN7 ESU License")
                    //Install ESU for Windows 7 Ext Security Year 1 MAK
                    // theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk TKVFT-QM9BT-3RCJB-WKJMJ-W7R2J\"",10,true)
                    // theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B ato 77db037b-95c3-48d7-a3ab-a9c6d41093e0\"",30,true)
                    //Install ESU for Windows 7 Ext Security Year 2 MAK
//                theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk P7C32-4GMXD-3CKXM-Y7YKM-K98KQ\"",10,true)
//                theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 0e00c25d-8795-4fb7-9572-3803d91b6880\"",30,true)
                    //Year 3
                    theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk RBR49-2CV2D-KD9FV-9QYQ4-X7TD8\"", 10, true)
                    theMachine.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 4220f546-f522-46df-8202-4d07afd26454\"", 30, true)
                }
                result = installSUVP(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception installing SUVP", ex)
                result = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }




            return result
        }
        installSUVPResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installSUVPResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installSUVPResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installSUVPResult.toString()}")
        return installSUVPResult.success
    }
    
    boolean installSUVP(Machine machine){
        boolean overallResult = true
        String installFile = "installsuvp.bat"
        AResult result
        try {
            m_aasdk.Log.Info("-----------------------------------------------------------------")
            m_aasdk.Log.Info("Processing SUVP on ${machine.name}")
            m_aasdk.Log.Info("-----------------------------------------------------------------")

            //JIRA 11614 and 11950 - SUVP is able to be installed more reliablily in RS5 machines and 2K19 if we reboot the machine before running the install
            if(machine.OSVersion == Constants.OSVERSION.WIN10RS5 || machine.OSVersion == Constants.OSVERSION.WIN2K19){
                m_aasdk.Log.Info("${machine.getOSVersion().id} windows machine detected, we will reboot the VM and then wait for idle.")
                machine.rebootAndWaitForNra()
            }

            // Copy the files local
            String fixPath = getSUVPFolder( machine)
            m_aasdk.Log.Info( "Source Files: " + fixPath)
            ArrayList kbFiles = getKBs(  fixPath, m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE), true)
            if( kbFiles ) {
                String remoteServer = "\\\\" + getServer( fixPath)
                // Connect to cache
                if(!machine.connectToShare(remoteServer, Constants.CREDENTIAL_TYPE.CACHE)) {
                    m_aasdk.Log.Warn("Connecting to share ${remoteServer} failed")
                    overallResult = false
                } else {
                    String localSUVPDir = "${m_aasdk.Config.getAutomationDir()}\\SUVP"
                    // Copy the files
                    Boolean success = false
                    int attempts=1
                    int maxAttempts=3
                    while(!success && attempts <= maxAttempts ) {
                        m_aasdk.Log.Info("Copying from  ${fixPath}  to ${localSUVPDir}")
                        String copyCommand = "echo d | XCOPY /E /I /Y ${fixPath} ${localSUVPDir}"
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
                        String[] commands = ["echo sc config wuauserv start= demand > ${localSUVPDir}\\\\${installFile}",
                                             "echo net start wuauserv >> ${localSUVPDir}\\\\${installFile}",
                                             "echo for /f \"delims=\" %%f in ('dir /b ${localSUVPDir}\\*.msu') do wusa /quiet /norestart /log:\"c:\\automation\\suvp\\%%f.evtx\" \"${localSUVPDir}\\%%f\" >> ${localSUVPDir}\\\\${installFile}",
                                             "echo net stop wuauserv >> ${localSUVPDir}\\\\${installFile}",
                                             "echo sc config BITS start= disabled >> ${localSUVPDir}\\\\${installFile}",
                                             "echo net stop BITS >> ${localSUVPDir}\\\\${installFile}"]
                        result = machine.execute(commands.join(" & "), 600, true)
                        if(result.exitCode != 0) {
                            m_aasdk.Log.Error("Error creating ${installFile}: ${result}")
                            overallResult = false
                        } else {
                            // Start running updates, and wait for upto 2.5 hours
                            m_aasdk.Log.Info("Executing ${localSUVPDir}\\${installFile} on ${machine.getName()}")
                            AResult installOutcome = machine.execute("${localSUVPDir}\\\\${installFile}", 9000, true)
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
                                m_aasdk.Log.Error("Error installing SUVP on ${machine.name}")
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
                m_aasdk.Log.Info("No SUVP Updates found for ${machine.name} at ${fixPath}")
            }
        } catch(Exception e) {
            m_aasdk.Log.Info("Exception SUVP doInstall():" + e.message)
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.SUVPDEPLOY, "Exception during install", machine.name)
        }
        return overallResult
    }

    boolean doValidate() {
        Boolean overallResult = true

        m_aasdk.Log.Info("made it to doValidate()")

        machineList.each {machine ->
            m_aasdk.Log.Info("-----------------------------------------------------------------")
            m_aasdk.Log.Info("Validating SUVP on ${machine.name}")
            m_aasdk.Log.Info("-----------------------------------------------------------------")
            String fixPath = getSUVPFolder( machine)
            String bitness = "X${machine.getOSBitness().id == "32" ? "86" : machine.getOSBitness().id}"
            String osVer = "${machine.getOSVersion().id}"
            ArrayList kbFiles = getKBs(  fixPath, m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE), false)
            kbFiles.each { kb ->
                String command = "systeminfo.exe | findstr /I ${kb}"
                AResult result = machine.execute( command, 600, true)
                if(result.ResultType == Constants.RESULT_TYPE.SUCCESS && result.result.contains(kb.toUpperCase())) {
                    addSuccessfulMachine(machine)
                    AddKbResult(osVer,bitness,kb,"installed")
                    m_aasdk.Log.Info("Verified: ${kb} is installed.")
                } else {
                    addFailedMachine(machine)
                    AddKbResult(osVer,bitness,kb,"failed")
                    m_aasdk.Log.Error("Error: ${kb} was not installed.")
                    overallResult = false
                }
            }
        }

        if( overallResult ) {
            m_aasdk.Log.Info( "SUVP Validation passed")
        } else {
            m_aasdk.Log.Error("SUVP Validation failed")
        }

        if(!WriteOsKbResults()){
            m_aasdk.Log.Error("Failed to write SUVP results to the controller")
        }
        return overallResult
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

    private String getSUVPFolder(Machine machine) {
        String bitness = machine.getOSBitness().id == "32" ? "86" : machine.getOSBitness().id

        m_aasdk.Log.Trace("AppLayerItem.relativeCachePath()" + appLayerItem.relativeCachePath())
        String relativeCachePath = appLayerItem.relativeCachePath()
        String parentFolder = new File(relativeCachePath).getParent()

        return m_aasdk.Config.joinPaths(m_aasdk.Config.getCaasFQDNEx(m_aasdk.Config.getJqmFqdn(), machine.machineInfo.ipStack), parentFolder, machine.getOSVersion().id, "X${bitness}")
    }

    private void AddKbResult(String osVer,String bitness, String kb, String kbStatus){
        Boolean osExists = suvpResults.containsKey(osVer)
        if(!osExists){
            suvpResults.put(osVer,new HashMap<String, HashMap>(){{put(bitness,new HashMap<String,String>(){{put(kb,kbStatus)}})}})
        } else{
            Boolean osBitnessExists = suvpResults.get(osVer).containsKey(bitness)
            if(!osBitnessExists){
                Map<String,HashMap<String,String>> tmpBitness = new HashMap<String,HashMap<String,String>>(){{put(bitness,new HashMap<String,String>(){{put(kb,kbStatus)}})}}
                suvpResults.get(osVer).putAll(tmpBitness)
            } else{
                suvpResults.get(osVer).get(bitness).put(kb,kbStatus)
            }
        }
    }

    private Boolean WriteOsKbResults(){
        try {
            def json = new JsonBuilder()
            json SUVP_RESULTS: suvpResults
            m_aasdk.Log.Info("SUVP Results:  ${json.toString()}")
            ArrayList<Machine> ctrlMach = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
            String cmd = "echo ${json.toString()} > ${m_aasdk.Config.getAutomationDir()}\\SUVP_Results.json"
            AResult res = ctrlMach[0]?.executeAsync(cmd,60,true)
            if(res.resultType != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("failed to write SUVP Results file to the controller")
                return false
            }
        } catch(Exception e){
            m_aasdk.Log.Error("an exception occured in WriteOsKbResults(), exception:  ${e.message}")
            return false
        }
        return true
    }


}


