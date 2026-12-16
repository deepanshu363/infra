package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class TIEServer extends AppServer {
    TIEServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
        role = Constants.ROLE_TYPE.TIESERVER
    }

    boolean doInstall() {
        m_aasdk.Log.Info("TIE Server Install")
        boolean overallSuccess = false
        if(m_aasdk.Config.isOnPrem()) {
            if(!isDxlBrokerConnected()){
                Machine dxlMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DXLBROKER).get(0)
                addFailedMachine(dxlMachine)
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY,  "${appLayerItem}, DXL broker was not found so we are unable to continue this provisioning", this.failedMachines)
                return overallSuccess
            }

            if(null != Config.nullOrValue(Config.getUserParamItem("ConfigureTIE"))) {
                if(Config.getUserParamItem("ConfigureTIE").toString().toLowerCase() == "false") {
                    appLayerItem.skipConfigure = true
                    appLayerItem.skipValidate = true
                    appLayerItem.skipVerification = true
                    m_aasdk.Log.Info("ConfigureTIE is set to false...")
                }
            }

            overallSuccess = doCommonOnPremAppServerProvision(2)
            if(!overallSuccess) {
                addMachineListToFailedMachines()
            }
            m_aasdk.Log.Info("TIE Server Install: ${overallSuccess}")
            return overallSuccess
        } else {
            m_aasdk.Log.Warn("Skipping tieserver Install, not needed in this environment ${m_aasdk.Config.getPodType()}")
            return true
        }
    }

    boolean doConfigure() {
        m_aasdk.Log.Info("TIE Server Configure")
        boolean overallSuccess = false
        if (appLayerItem.skipConfigure) {
            //Adding new attr for TIE IPv6 development and testing purposes, to skip configure and verification and continue with the pod build while the team works through supporting IPv6 for TIE (JIRA 12936)
            m_aasdk.Log.Info("Skipping TIE configure steps until the TIE team fixes issues seen during firstboot, this is a workaround so the CDA pod build does not fail and proceeds on with the app step")
            return true
        }
        this.machineList.each {oneMachine ->
            String timingName = "ConfigureAppServer ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                boolean retVal = onPremAppServerConfigure(this.getClass().getSimpleName(), oneMachine)
                if(!retVal) {
                    m_aasdk.Log.Error("Error in onPremAppServerConfigure(). Returning early.")
                    addFailedMachine(oneMachine)
                    overallSuccess = false
                    return
                }

                Integer totalSleepSeconds = 180
                Integer sleepIntervalSeconds = 30

                Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
                RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

                retVal = remoteCommands.waitForSystemInSystemTree(oneMachine)
                if(!retVal) {
                    m_aasdk.Log.Error("Unable to find ${oneMachine.getName()} in the ePO System Tree. ${this.getClass().getSimpleName()}.Configure(): false")
                    addFailedMachine(oneMachine)
                    overallSuccess = false
                    return
                }

                m_aasdk.Log.Info("Querying ${oneMachine.getName()} for its McAfee Agent version")
                String maVersion = remoteCommands.getProductVersionContinuously(oneMachine.getName(), "Agent", sleepIntervalSeconds, totalSleepSeconds)
                if(null == maVersion) {
                    m_aasdk.Log.Error("Unable to determine McAfee Agent version on ${oneMachine.getName()}")
                    addFailedMachine(oneMachine)
                    overallSuccess = false
                    return
                }

                if(!oneMachine.waitForNra()) {
                    m_aasdk.Log.Error("Unable to getNRA up and running in ${oneMachine.getName()}")
                    addFailedMachine(oneMachine)
                    overallSuccess = false
                    return
                }

                String[] namesToCheck = ["McAfee Threat Intelligence Exchange Server", "Trellix Threat Intelligence Exchange"]
                m_aasdk.Log.Info("Finding TIE Server version on ${oneMachine.getName()}")
                String tieVersion = remoteCommands.getMultiProductVersionContinuously(oneMachine.getName(), namesToCheck, sleepIntervalSeconds, totalSleepSeconds)
                if(tieVersion == null) {
                    m_aasdk.Log.Warn("Still unable to find TIE Server version on ${oneMachine.getName()}")
                    m_aasdk.Log.Info("Restarting TIE Server, waiting 2 minutes, then forcing property collection")
                    AResult executeResult = oneMachine.execute("/etc/init.d/tieserver restart", 25)
                    m_aasdk.Log.Debug(executeResult)

                    Thread.sleep(Constants.minutesToMilliseconds(2))
                    executeResult = oneMachine.execute("/opt/McAfee/agent/bin/cmdagent -p", 10)
                    m_aasdk.Log.Debug(executeResult)
                }

                tieVersion = remoteCommands.getMultiProductVersionContinuously(oneMachine.getName(), namesToCheck, sleepIntervalSeconds, totalSleepSeconds)
                if(tieVersion == null) {
                    m_aasdk.Log.Error("Unable to determine TIE Server version on ${oneMachine.getName()}")
                    addFailedMachine(oneMachine)
                    overallSuccess = false
                    return
                }

                overallSuccess = remoteCommands.waitForTagOnSystem(oneMachine, "TIESERVER")
                if(overallSuccess) {
                    // Skip if we're not 1.x AND only set Master on the *first* TIE Server
                    Machine firstTieServer = null
                    ArrayList<Machine> tieServers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.TIESERVER)
                    if(tieServers.size() > 0) {
                        firstTieServer = tieServers[0]
                    } else {
                        //we may have TIE being installed on an TDM server
                        tieServers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.TDMSERVER)
                        if(tieServers.size() > 0) {
                            firstTieServer = tieServers[0]
                        } else {
                            m_aasdk.Log.Error("Unable to find the TIE Server.")
                            addFailedMachine(oneMachine)
                            overallSuccess = false
                            return
                        }
                    }


                    if(!tieVersion.startsWith("1.")) {
                        if(oneMachine.name.toUpperCase() == firstTieServer.name.toUpperCase()) {
                            overallSuccess = this.setTIEServerAsMasterOrSlave(ePOMachine, oneMachine, "0")
                        } else {
                            overallSuccess = this.setTIEServerAsMasterOrSlave(ePOMachine, oneMachine, "2")
                        }
                    }
                }

                if(!tieVersion.startsWith("1.")) {
                    if(!remoteCommands.waitForTieServerHealth()) {
                        // restart and try one more time
                        oneMachine.execute("/etc/init.d/tieserver restart", 25)
                        Thread.sleep(Constants.secondsToMilliseonds(600))

                        if(!remoteCommands.waitForTieServerHealth()) {
                            m_aasdk.Log.Error("TIE Server did not report a health status of OK")
                            overallSuccess = false
                        }
                    }
                }
                if(!overallSuccess) {
                    addFailedMachine(oneMachine)
                }
                m_aasdk.Log.Info("${this.getClass().getSimpleName()} configure(): ${overallSuccess}")
                //return retVal
            } catch(Exception e){
                m_aasdk.Log.Error("Exception occured in TIEServer configuration. Message: ${e.message}", e)
                overallSuccess = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("ConfigureAppServer", timingName, overallSuccess, oneMachine.machineInfo, appLayerItem)
            }
        }
        return overallSuccess
    }


    private boolean setTIEServerAsMasterOrSlave(Machine ePOMachine, Machine machine, String operationMode) {
        String machineName = machine.getName()
        m_aasdk.Log.Info("TIE Server ${machineName} setTIEServerAsMasterOrSlave")
        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

        String agentGuid = remoteCommands.GetAgentGuid(machine.getName())
        if(agentGuid == null) {
            m_aasdk.Log.Error("Agent GUID is null")
            return false
        }
        //String nodeId = "{63bc3ca2-8b24-11e6-33fd-0050568c205a}"

        AResult someRes = remoteCommands.SetTIEServerOperationMode(agentGuid,operationMode)
        if(Constants.RESULT_TYPE.SUCCESS != someRes.getResultType()) {
            return false
        }

        m_aasdk.Log.Info("Sleeping for 5 seconds, then waking TIE Server...")
        Thread.sleep(5000)
        remoteCommands.WakeUpAgent(machine.getName())

        m_aasdk.Log.Info("Sleep for 60 seconds in the hopes that TIE Server becomes Master")
        Thread.sleep(60000)

        m_aasdk.Log.Info("Sleeping for 5 seconds, then waking TIE Server... again...")
        Thread.sleep(5000)
        remoteCommands.WakeUpAgent(machine.getName())

        // TODO: Execute the .DO to *display* the current TIE Operation Mode.  Or use their remote command, if it exists.
        m_aasdk.Log.Info("TIE Server ${machineName} setTIEServerAsMasterOrSlave: true")
        return true
    }

    public boolean Validate() {
        if (appLayerItem.skipValidate) {
            //Adding new attr for TIE IPv6 development and testing purposes, to skip configure and verification and continue with the pod build while the team works through supporting IPv6 for TIE (JIRA 12936)
            m_aasdk.Log.Info("Skipping TIE validation steps until the TIE team fixes issues seen during firstboot, this is a workaround so the CDA pod build does not fail and proceeds on with the app step")
            //This is set here so that nra check for TIE is skipped in PodValidator.validate() which gets run at the end of the pod build.
            /*this.machineList.each {oneMachine ->
                oneMachine.skipNraCheck = true
            }*/
            return true
        }
        if(!appLayer.validateAppServerVersion(machineList, appLayerItem, "TIESVR__1000")) {
            m_aasdk.Log.Error("Validating TIE server is deployed failed")
            addMachineListToFailedMachines()
            return false
        }
        m_aasdk.Log.Info("Succesfully validatied Tie server deployment")

        return true
    }
}
