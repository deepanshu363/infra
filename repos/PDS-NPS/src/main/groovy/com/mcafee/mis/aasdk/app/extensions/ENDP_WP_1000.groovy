package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer

class ENDP_WP_1000 extends Extension {
    ENDP_WP_1000(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure(){
        /*
        Added the functionality to enable Web Protection Extension on Google Chrome by adding a chrome policy registry entry.
        Since we need to add this before Web Protection installation, we have added it here post extension check-in.
        JIRA : https://jira-lvs.prod.mcafee.com/browse/AUTOMATIOO-9880
         */
        m_aasdk.Log.Info("ENSWPConfigure | Configure the registry on all client machines to enable Web Control on Chrome by default")
        boolean overallResult = true
        ArrayList<Machine> machines = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        String command = "reg add HKEY_LOCAL_MACHINE\\SOFTWARE\\Policies\\Google\\Chrome\\ExtensionInstallForcelist /v 1 /t REG_SZ /d jjkchpdmjjdmalgembblgafllbpcjlei /f"

        ArrayList<Thread> machineThreads = new ArrayList<Thread>()

        machines.each {theMachine ->
            if(theMachine.getOSType() == Constants.OSTYPE.WINDOWS){
                Thread eachMachine = Thread.start {
                    try {
                        m_aasdk.Log.Info("Running the cmd '${command}' on machine ${theMachine.getName()}")
                        AResult Result =  theMachine.execute(command,60, true )
                        if(Result.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                            m_aasdk.Log.Error("Failed to setup registry for chrome on machine ${theMachine.getName()}")
                            overallResult &= false
                        }
                    }
                    catch(Exception ex) {
                        m_aasdk.Log.Error("ENSWPConfigure | Exception ${ex.message}")
                        overallResult &= false
                        m_aasdk.Log.Warn("ENSWPConfigure | Failed to set Chrome registry for machine :  " + theMachine.getName())
                    }
                    finally {
                        addMachineStatus(theMachine,overallResult)
                        m_aasdk.Log.syncLog()
                    }
                }
                machineThreads.add(eachMachine)
            }
            else{
                m_aasdk.Log.Info("Machine ${theMachine.getName()} is not a windows machine. Skipping setting up chrome registry entry for this machine.")
            }
        }
        m_aasdk.Log.Info("ENSWPConfigure | Waiting for threads to complete..")
        machineThreads.each {
            it.join()
        }

        ArrayList<String> failedMachines = super.getMachinesWithStatus(false)
        if(failedMachines.size() > 0){
            m_aasdk.Log.Warn("ENSWPConfigure | Chrome Registry setup failed for machines: " + failedMachines.join(','))
            return false
        }
        else {
            m_aasdk.Log.Info("ENSWPConfigure | Chrome Registry Setup Complete. ENS WP Enabled on chrome by default.")
            return true
        }
    }
}