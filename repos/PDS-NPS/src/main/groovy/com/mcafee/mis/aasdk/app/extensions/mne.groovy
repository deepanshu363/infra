package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer

import java.util.concurrent.ConcurrentHashMap

/**
 * MNE configuration
 */
class mne extends Extension {

    mne(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        boolean toReturn = true
        if (m_aasdk.Config.isOnPrem()) {
            ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)

            // MNE - Encrypt only used space
            ePOMachines.each {singleEPO ->
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
                m_aasdk.Log.Info("Extension | MNE | doConfigure : Making MNE policy changes on ePO ${singleEPO.name}")
                if(!remoteCommands.setMNEEncryptUsedSpaceOnly()) {
                    m_aasdk.Log.Error("Extension | MNE | doConfigure : Set MNE~Bitlocker to encrypt used space only - failed.")
                    toReturn = false
                } else {
                    m_aasdk.Log.Info("Extension | MNE | doConfigure : Set MNE~Bitlocker to encrypt used space only - succeeded.")
                }
            }

            // Find all windows machines in this POD and enable Bitlocker as a usable feature on them
            ArrayList<Machine> machinesToDeploy = OSLayer.getMachinesByRoleandOSType(Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE.WINDOWS)
            if(!enableBitlocker(machinesToDeploy)){
                m_aasdk.Log.Error("Failed to enable Bitlocker on all machines.")
                toReturn = false
            }
        } else {
            m_aasdk.Log.Warn("Extension | MNE | doConfigure : Skipping MNE configuration in this environment - ${aasdk.Config.getPodType()}")
        }
        return toReturn
    }

    boolean doMVisionConfigure() {
        boolean toReturn = true
        m_aasdk.Log.Info("MVision MNE Extension Configure: ${this.appLayerItem}")
        for(int i=0; i < m_aasdk.Config.getNumberOfTenants() && toReturn; i++) {
            // Find all windows machines in this POD and enable Bitlocker as a usable feature on them
            ArrayList<Machine> machinesToDeploy = OSLayer.getMachinesByRoleandOSType(Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE.WINDOWS)
            if(!enableBitlocker(machinesToDeploy)){
                m_aasdk.Log.Error("Failed to enable Bitlocker on all machines.")
                toReturn = false
            }
        }
        return toReturn
    }

    boolean enableBitlocker(ArrayList<Machine> machines = null) {
        m_aasdk.Log.Info("Extension | MNE | enableBitlocker")

        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        machines.each {oneMachine ->
            Thread myThing = Thread.start {
                boolean result = true
                try {
                    m_aasdk.Log.Info("Extension | MNE | enableBitlocker | Machine: ${oneMachine.getName()}")
                    String whatDo = "Nothing"
                    String versionString = oneMachine.getOSVersion().expectedStrs.isEmpty() ? "Unknown" : oneMachine.getOSVersion().expectedStrs.get(0)
                    if(versionString) {
                        m_aasdk.Log.Debug("Extension | MNE | enableBitlocker | Windows Version: ${versionString}")
                        if(versionString.startsWith("10.")) {
                            whatDo = "JustEnable"
                        }
                        if(versionString.contains("server")) {
                            whatDo = "InstallFeature"
                        }
                    }
                    switch(whatDo) {
                        case "Nothing":
                            m_aasdk.Log.Info("Extension | MNE | enableBitlocker | No additional steps performed after MNE deployment for  ${oneMachine.getName()}")
                            break;
                        case "InstallFeature":
                            m_aasdk.Log.Info("Extension | MNE | enableBitlocker | Install-WindowsFeature BitLocker - MNE deployment for  ${oneMachine.getName()}")
                            result = result && executeCommand(oneMachine, "C:\\Windows\\System32\\cmd.exe /c powershell -Command \"Install-WindowsFeature BitLocker\"", true)
                            // No 'break' statement here. The feature should also be enabled after install.
                        case "JustEnable":
                            // CDA Requires a partition to be created
                            m_aasdk.Log.Info("Extension | MNE | enableBitlocker | Bdehdcfg.exe -target default -quiet - MNE deployment for  ${oneMachine.getName()}")
                            result = result && executeCommand(oneMachine, "C:\\Windows\\System32\\cmd.exe /c Bdehdcfg.exe -target default -quiet", true)
                            break;
                        default:
                            m_aasdk.Log.Info("Extension | MNE | enableBitlocker | No additional steps performed after MNE deployment for  ${oneMachine.getName()}")
                            break;
                    }
                } catch(Throwable ex) {
                    m_aasdk.Log.Error("Extension | MNE | enableBitlocker | Failed with: ${ex.message}")
                    result = false
                } finally {
                    addMachineStatus(oneMachine,result)
                    m_aasdk.Log.syncLog()
                }
            }
            myThreads.add(myThing)
        }
        m_aasdk.Log.Info("Extension | MNE | enableBitlocker | Waiting for threads.")
        myThreads.each {
            it.join()
        }

        ArrayList<String> failedMachines = super.getMachinesWithStatus(false)
        if(failedMachines.size() > 0){
            m_aasdk.Log.Warn("Extension | MNE | enableBitlocker | MNE machine setup failed for machines: "+ failedMachines.join(','))
            return false
        } else {
            m_aasdk.Log.Info("Extension | MNE | enableBitlocker | MNE machine setup complete.")
            return true
        }
    }

    boolean executeCommand(Machine oneMachine, String command, boolean toReboot = false) {
        boolean toReturn = true
        AResult installResult = oneMachine.execute(command, 300)
        if(Constants.RESULT_TYPE.SUCCESS != installResult.ResultType) {
            m_aasdk.Log.Error("Failed to execute: ${command} on machine ${oneMachine}")
            toReturn = false
        }
        if(toReturn && toReboot) {
            toReturn = toReturn && oneMachine.rebootAndWaitForNra()
        }
        return toReturn
    }
}
