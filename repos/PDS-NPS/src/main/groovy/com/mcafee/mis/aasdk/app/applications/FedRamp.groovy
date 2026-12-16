package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import java.util.concurrent.ConcurrentHashMap

/**
 * Created by slwillia on 4/24/20.
 */
class FedRamp extends Application {
    String artifactPath

    FedRamp(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        boolean overallStatus = false
        artifactPath = artifactPath ?: m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem)
        LinkedHashMap<String, Boolean> perMachineResults = machineList.collectEntries() {machine ->
            [machine.name, overallStatus] //Assume failure per machine
        }
        machineList.each {machine ->
            String timingName = "Install ${appLayerItem.name} ${machine.machineInfo.masterVM} ${machine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                //"${m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem)}\\FedRamp_zip\\Windows-Secure-Host-Baseline-master.zip"
                mapOfArgs.put(machine.getName().toLowerCase(), " -DC")
                if(super.doInstall()) {
                    //FIXME: Temporary pending AUTOMATIOO-7184, until then we are checking for the existance of a success file.
                    //Possible fix: Application.installApplication line 191:
                    //overallResult &= (installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS && installOutcome.exitCode == 0)
                    if(machine.fileExists("${artifactPath}\\FedRamp_zip\\DONE.txt")) {
                        m_aasdk.Log.Info("Success deploying Fedramp on ${machine.name}")
                        perMachineResults[machine.name] = true
                    }
                }
            } catch(Exception ex){
                m_aasdk.Log.Error("Caught exception installing Fedramp", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, perMachineResults[machine.name], machine.machineInfo, appLayerItem)
            }
        }
        //Allowing expansion of target machine install validation
        overallStatus = perMachineResults.every {it.value == true}
        if(overallStatus) {
            m_aasdk.Log.Info("Success deploying Fedramp")
        } else {
            m_aasdk.Log.Error("Failure deploying Fedramp on: ${perMachineResults.findAll {it.value == false}.keySet().join(', ').toString()}")
        }
        return overallStatus
    }

    boolean doConfigure() {
        Closure reportAction = {boolean result, String action, boolean exitOnFail ->
            if(result){
                m_aasdk.Log.Info("Successfully performed ${action}")
            } else {
                m_aasdk.Log.Error("Failed to perform ${action}")
                if(exitOnFail){
                    return false
                }
            }
        }
        artifactPath = artifactPath ?: m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem)
        String domain = m_aasdk.Config.getActiveDirectoryDomainName()
        String targetGPO = 'OU=Clones,DC=' + domain.tokenize('.').join(',DC=')
        String command = "powershell.exe -ExecutionPolicy Unrestricted -Command \"Get-GPO -All | New-GPLink -Target '${targetGPO}' -LinkEnabled Yes -Enforced Yes\""
        AResult importRes = machineList.first().execute(command, 300, true)
        reportAction(Constants.RESULT_TYPE.SUCCESS == importRes.ResultType, "GPO import on DC", true)

        //Gather machines and ensure they are not null or empty
        ArrayList<Machine> verifiedMachines = new ArrayList<Machine>()
        int tries = 3
        while(verifiedMachines.isEmpty() && tries){
            verifiedMachines += appLayer.getOSLayer().getMachinesJoinedToDC()
            if(verifiedMachines.isEmpty()){
                tries--
                Thread.sleep(10000)
            }
        }
        if(verifiedMachines.isEmpty()){
            m_aasdk.Log.Error("Unable to gather machines from the domain within timeout")
            return false
        }

        //Drop incompatible machines
        verifiedMachines -= appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)
        verifiedMachines -= appLayer.getOSLayer().getMachinesByOSType(Constants.OSTYPE.LINUX)
        verifiedMachines -= appLayer.getOSLayer().getMachinesByOSType(Constants.OSTYPE.MAC)

        if(verifiedMachines.any{it.getDomain() != domain}){
            m_aasdk.Log.Error("Not all machines are returning the expected getDomain of ${domain}")
            String details = verifiedMachines.collect{"Name: ${it.name}, ${it.getDomain()}"}.join('\r\n')
            m_aasdk.Log.Error("Machine details: ${details}")
            return false
        }

        ConcurrentHashMap overallResultSet = new ConcurrentHashMap<String, Boolean>()
        overallResultSet = verifiedMachines.collectEntries() {machine ->
            [machine.name, false] //Assume failure per machine
        }
        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        verifiedMachines.each {verifiedMachine ->
            Thread myThing = Thread.start{
                String timingName = "Configure ${appLayerItem.name} ${verifiedMachine.machineInfo.masterVM} ${verifiedMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                m_aasdk.Log.StartTiming(timingName)
                try{
                    //Removing OneDrive to avoid FileSyncConfig.exe failure after GPO
                    if(verifiedMachine.getOSVersion().getId().startsWith("WIN10")) {
                        AResult removeOneDriveResult = verifiedMachine.execute("powershell.exe -ExecutionPolicy Unrestricted -Command Remove-ItemProperty -Path \"HKCU:\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Run\" -Name \"OneDrive\"", 300, true)
                        reportAction(Constants.RESULT_TYPE.SUCCESS == removeOneDriveResult.ResultType, 'OneDrive removal', true)
                    }

                    //Upload artifact package
                    boolean uploadRes = verifiedMachine.uploadFile('C:\\Automation\\Artifacts\\FedRamp-0.0.0\\', "${artifactPath}", "FedRamp.zip")
                    reportAction(uploadRes, "FedRamp.zip upload on ${verifiedMachine.name}", true)

                    //Extract NSA artifact and script
                    boolean unzipRes = verifiedMachine.unzip("${artifactPath}\\FedRamp.zip", "${artifactPath}\\FedRamp_zip\\", false)
                    reportAction(unzipRes, "FedRamp.zip unzip on ${verifiedMachine.name}", true)

                    //Unblock all child scripts
                    AResult unblockRes = verifiedMachine.execute("powershell.exe -ExecutionPolicy Unrestricted -Command \"&Unblock-File -Path ${artifactPath}\\FedRamp_zip\\Windows-Secure-Host-Baseline-master.zip\"", 300, true)
                    reportAction(Constants.RESULT_TYPE.SUCCESS == unblockRes.ResultType, "FedRamp.zip unblock on ${ verifiedMachine.name}", true)

                    //Extract subfolder
                    boolean unzipSubRes = verifiedMachine.unzip("${artifactPath}\\FedRamp_zip\\Windows-Secure-Host-Baseline-master.zip", "${artifactPath}\\FedRamp_zip\\")
                    reportAction(unzipSubRes, "Windows-Secure-Host-Baseline-master.zip unzip on ${verifiedMachine.name}", true)

                    overallResultSet[verifiedMachine.name] = true

                } catch(Throwable ex){
                    m_aasdk.Log.Error("Fedramp doConfigure() failed with: ${ex.message}", ex)
                    overallResultSet[verifiedMachine.name] &= false
                } finally {
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("Configure", timingName, overallResultSet[verifiedMachine.name], verifiedMachine.machineInfo, appLayerItem)
                    m_aasdk.Log.syncLog()
                }
            }
            myThreads.add(myThing)
        }
        myThreads.each{
            it.join()
        }

        return overallResultSet.every {it.value == true}
    }
}