package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class MARServer extends AppServer {
    MARServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
        role = Constants.ROLE_TYPE.MARSERVER
    }

    boolean doInstall() {
        boolean overallSuccess = false
        m_aasdk.Log.Info("MAR Server Install")
        if(m_aasdk.Config.isOnPrem()) {
            if(!isDxlBrokerConnected()){
                Machine dxlMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DXLBROKER).get(0)
                addFailedMachine(dxlMachine)
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY,  "${appLayerItem}, DXL broker was not found so we are unable to continue this provisioning", this.failedMachines)
                return overallSuccess
            }
            overallSuccess = doCommonOnPremAppServerProvision(2)
            if(!overallSuccess) {
                addMachineListToFailedMachines()
            }
            m_aasdk.Log.Info("MAR Server Install: ${overallSuccess}")
            return overallSuccess
        }else{
            m_aasdk.Log.Warn("Skipping marserver Install(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        return true
    }

    boolean doConfigure() {
        m_aasdk.Log.Info("MAR Server Configure")
        boolean overallSuccess = true
        machineList.each {oneMachine ->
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

                Integer totalSleepSeconds = 360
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

/*            //remarking out this restart logic since it's not known why it's here  since we just rebooted the server prior to the PostProvision
            //and it seems to be causing NRA to crash
            m_aasdk.Log.Info("Restarting MAR service on ${oneMachine.getName()}")
            String restartMarCmd = "/etc/init.d/marserver restart"
            AResult restartResult = oneMachine.execute(restartMarCmd, 60)
            m_aasdk.Log.Debug(restartResult)
            if(restartResult.getExitCode() != 0) {
                m_aasdk.Log.Error("Unable to run 'marserver restart' on ${oneMachine.getName()}")
                overallSuccess =  false
                return
            }*/

                //wait for tomcat after reboot otherwise mar restart  crashes and hangs NRA
                Thread.sleep(Constants.minutesToMilliseconds(2))
                String marVersion = remoteCommands.getProductVersionContinuously(oneMachine.getName(), "McAfee Active Response Server", sleepIntervalSeconds, totalSleepSeconds)
                if(marVersion == null) {
                    m_aasdk.Log.Warn("Still unable to find MAR Server version on ${oneMachine.getName()}")

                    m_aasdk.Log.Info("Stopping MAR service on ${oneMachine.getName()}")
                    AResult stopResult = oneMachine.execute("/etc/init.d/marserver stop", 60)
                    m_aasdk.Log.Debug(stopResult)

                    m_aasdk.Log.Info("Restarting MA, waiting 2 minutes, then forcing property collection")
                    AResult executeResult = oneMachine.execute("/etc/init.d/ma restart", 25)
                    m_aasdk.Log.Debug(executeResult)

                    Thread.sleep(Constants.minutesToMilliseconds(2))

                    m_aasdk.Log.Info("Starting MAR service on ${oneMachine.getName()}")
                    AResult restartResult = oneMachine.execute("/etc/init.d/marserver start", 60)
                    m_aasdk.Log.Debug(restartResult)
                    if(restartResult.getExitCode() != 0) {
                        m_aasdk.Log.Error("Unable to run 'marserver start' on ${oneMachine.getName()}")
                        addFailedMachine(oneMachine)
                        overallSuccess = false
                        return
                    }
                    m_aasdk.Log.Info("Sleeping 30 seconds before collecting properties")
                    Thread.sleep(Constants.secondsToMilliseonds(30))

                    executeResult = oneMachine.cmdAgentCollectProperties()
                    m_aasdk.Log.Debug(executeResult)
                }

                marVersion = remoteCommands.getProductVersionContinuously(oneMachine.getName(), "McAfee Active Response Server", sleepIntervalSeconds, totalSleepSeconds)
                if(marVersion == null) {
                    m_aasdk.Log.Error("Unable to determine MAR Server version on ${oneMachine.getName()}")
                    addFailedMachine(oneMachine)
                    overallSuccess = false
                    return
                }

                m_aasdk.Log.Info("Querying ${oneMachine.getName()} for its DXL Client version")
                String dxlVersion = remoteCommands.getProductVersionContinuously(oneMachine.getName(), "McAfee DXL Client", sleepIntervalSeconds, totalSleepSeconds)
                if(null == dxlVersion) {
                    m_aasdk.Log.Error("Unable to determine DXL Client version on ${oneMachine.getName()}")
                    addFailedMachine(oneMachine)
                    overallSuccess = false
                    return
                }

                retVal = remoteCommands.waitForTagOnSystem(oneMachine, "MARSERVER")
                if(retVal) {
                    AResult regServerList = remoteCommands.listRegisteredServers()
                    if(!regServerList.getStdOut().contains("Active Response Server")) {
                        m_aasdk.Log.Debug("The MAR Server has not registered yet.")
                        boolean wasSet = remoteCommands.setMARRegisteredServer(oneMachine.getFqdn(), "ActiveResponse-" + oneMachine.getName())
                        if(!wasSet) {
                            m_aasdk.Log.Error("Unable to set ${oneMachine.getName()} as Registered Server in ePO")
                            addFailedMachine(oneMachine)
                            overallSuccess = false
                            return
                        }
                    } else {
                        m_aasdk.Log.Info("The MAR Server has already registered itself")
                    }
                }

                if(Constants.POD_TYPE.DYNAMIC_ENDPOINT == m_aasdk.Config.getPodType()) {
                    overallSuccess = setupMarWorkspace()
                } else {
                    m_aasdk.Log.Warn("Skipping marworkspace Configure(), not needed in this environment ${m_aasdk.Config.getPodType()}")
                }

                if(!overallSuccess) {
                    addFailedMachine(oneMachine)
                }
                m_aasdk.Log.Info("${this.getClass().getSimpleName()} Configure(): ${overallSuccess}")
                // return retVal
            }  catch(Exception e){
                m_aasdk.Log.Error("Exception occured in MARServer configuration. Message: ${e.message}", e)
                overallSuccess = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("ConfigureAppServer", timingName, overallSuccess, oneMachine.machineInfo, appLayerItem)
            }
        }
        m_aasdk.Log.Info("MAR Server Configure: ${overallSuccess}")
        return overallSuccess
    }

    private boolean setupMarWorkspace() {
        boolean toReturn = true

        m_aasdk.Log.Info("marworkspace Configure()")
        ArrayList<Machine> ePOMachines = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
        ePOMachines.each {singleEPO ->
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)

            m_aasdk.Log.Info("Setting Cloud Databus URL in ePO ${singleEPO.name}")
            AResult aResult = remoteCommands.setDXLCloudDataBusUrl()
            if(Constants.RESULT_TYPE.SUCCESS != aResult.getResultType()) {
                m_aasdk.Log.Error("Setting Cloud Databus URL in ePO has failed")
                toReturn = false
            }
            
            String agentGuid = remoteCommands.GetAgentGuid(appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DXLBROKER)[0].name)
            m_aasdk.Log.Info("Setting Trace Data MAR workspace on in ePO server setting for agentGuid ${agentGuid}")
            aResult = remoteCommands.setTraceDataMarWorkspace(agentGuid)
            if(Constants.RESULT_TYPE.SUCCESS != aResult.getResultType()) {
                m_aasdk.Log.Error("Setting Trace data for MAR workspace failed")
                toReturn = false
            }
            
            
        }
        m_aasdk.Log.Info("MAR Workspace ${toReturn}")
        return toReturn
    }

    public boolean Validate() {
        if(!appLayer.validateAppServerVersion(machineList, appLayerItem, "MARSERV1000")) {
            m_aasdk.Log.Error("Validating marserver is deployed failed")
            addMachineListToFailedMachines()
            return false
        }
        m_aasdk.Log.Info("Succesfully validatied mar server deployment")

        return true
    }

}
