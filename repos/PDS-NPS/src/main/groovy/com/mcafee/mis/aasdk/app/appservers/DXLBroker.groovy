package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine

@SuppressWarnings("GroovyUnusedDeclaration")
class DXLBroker extends AppServer {
    DXLBroker(Core aasdk, AppLayer appLayer, ArrayList<Machine> machines, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, machines, ali, bps)
        role = Constants.ROLE_TYPE.DXLBROKER
    }

    boolean doInstall() {
        boolean overallSuccess
        m_aasdk.Log.Info("DXL Install")
        if(m_aasdk.Config.isOnPrem()) {
            overallSuccess = doCommonOnPremAppServerProvision(2)
            if(!overallSuccess) {
                addMachineListToFailedMachines()
            }
            m_aasdk.Log.Info("DXL Install: ${overallSuccess}")
            return overallSuccess
        } else {// TODO: Move this to an Application
            m_aasdk.Log.Info("${this.getClass().getSimpleName()} Install()")
            m_aasdk.Log.Info("Skipping dxlbroker Install(), not needed in this environment ${m_aasdk.Config.getPodType()}")
            return true
        }
    }

    boolean doConfigure() {
        if(m_aasdk.Config.isOnPrem()) {
            m_aasdk.Log.Info("DXL Broker OnPrem Configure")
            boolean overallResult = true
            this.machineList.each {oneMachine ->
                String timingName = "ConfigureAppServer ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                try {
                    m_aasdk.Log.StartTiming(timingName)
                    boolean retVal = onPremAppServerConfigure(this.getClass().getSimpleName(), oneMachine)
                    if(!retVal) {
                        m_aasdk.Log.Error("Error in onPremAppServerConfigure(). Returning early.")
                        addFailedMachine(oneMachine)
                        overallResult = false
                        return
                    }

                    Integer totalSleepSeconds = 300
                    Integer sleepIntervalSeconds = 30
                    Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
                    RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

                    retVal = remoteCommands.waitForSystemInSystemTree(oneMachine)
                    if(retVal) {
                        String dxlVersion = getDxlBrokerVersion(oneMachine, sleepIntervalSeconds, totalSleepSeconds, true)
                        waitForAndApplyDXLBROKERTag(oneMachine)
                        if(!remoteCommands.waitForDxlBrokerConnected()) {
                            m_aasdk.Log.Error("ePO was unable to connect to the DXL broker")
                            overallResult = false
                        }
                    } else {
                        addFailedMachine(oneMachine)
                        m_aasdk.Log.Error("Unable to find DXL broker ${oneMachine.name} in ePO system tree.")
                        overallResult = false
                    }
                } catch(Exception e){
                    m_aasdk.Log.Error("Exception occured in DXLBroker configuration. Message: ${e.message}", e)
                    overallResult = false
                } finally {
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("ConfigureAppServer", timingName, overallResult, oneMachine.machineInfo, appLayerItem)
                }
            }

            m_aasdk.Log.Info("${this.getClass().getSimpleName()} configure(): ${overallResult}")
            return overallResult
        }
    }

    boolean Validate() {

        AppLayerItem brokerAppItem = null
        this.machineList.each {
            appLayer.getAppLayerItemsForMachine(it).each {
                if(it.artifactId == "DXLBrokerIso") {
                    brokerAppItem = it
                }
            }
        }
        if(!appLayer.validateAppServerVersion(machineList, brokerAppItem, "DXLBROKR1000")) {
            m_aasdk.Log.Error("Validating dxl broker is deployed failed")
            addMachineListToFailedMachines()
            return false
        }
        m_aasdk.Log.Info("Succesfully validatied dxl broker deployment")

        return true
    }
}
