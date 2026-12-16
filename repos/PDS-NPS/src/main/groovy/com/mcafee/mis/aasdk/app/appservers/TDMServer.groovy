package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class TDMServer extends AppServer {
    TDMServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
        role = Constants.ROLE_TYPE.TDMSERVER
    }

    boolean doInstall() {
        m_aasdk.Log.Info("TDM Server Install")
        boolean overallSuccess = false

        if(m_aasdk.Config.isOnPrem()) {
            overallSuccess = doCommonOnPremAppServerProvision(2)
            if(!overallSuccess) {
                addMachineListToFailedMachines()
            }
            m_aasdk.Log.Info("TDM Server Install: ${overallSuccess}")
            return overallSuccess
        } else {
            m_aasdk.Log.Warn("Skipping tieserver Install, not needed in this environment ${m_aasdk.Config.getPodType()}")
            return true
        }
    }

    boolean doConfigure() {
        m_aasdk.Log.Info("TDM Server Configure")
        boolean overallResult = true
        this.machineList.each {oneMachine->
            String timingName = "ConfigureAppServer ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            Boolean retVal = false
            try {
                m_aasdk.Log.StartTiming(timingName)
                Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
                RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

                retVal = onPremAppServerConfigure(this.getClass().getSimpleName(), oneMachine)
                if(!retVal) {
                    m_aasdk.Log.Error("Error in onPremAppServerConfigure(). Returning early.")
                    return false
                }

                retVal = remoteCommands.waitForSystemInSystemTree(oneMachine)
                if(!retVal) {
                    m_aasdk.Log.Error("Unable to find ${oneMachine.getName()} in the ePO System Tree. ${this.getClass().getSimpleName()}.Configure(): false")
                    addFailedMachine(oneMachine)
                    return false
                }

                m_aasdk.Log.Info("Beginning configureDXL() for ${oneMachine.name}")
                if(!configureDXL(oneMachine)) {
                    retVal = false
                    addFailedMachine(oneMachine)
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, appLayerItem.artifactId, oneMachine.name)
                }
                m_aasdk.Log.Info("configureDXL() for ${oneMachine.name} completed successfully")


                m_aasdk.Log.Info("Beginning configureTIE() for ${oneMachine.name}")
                if(!configureTIE(oneMachine)) {
                    retVal = false
                    addFailedMachine(oneMachine)
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, appLayerItem.artifactId, oneMachine.name)
                }
                m_aasdk.Log.Info("configureTIE() for ${oneMachine.name} completed successfully")

                m_aasdk.Log.Info("Beginning configureMAR() for ${oneMachine.name}")
                if(!configureMAR(oneMachine)) {
                    retVal = false
                    addFailedMachine(oneMachine)
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, appLayerItem.artifactId, oneMachine.name)
                }
                m_aasdk.Log.Info("configureMAR() for ${oneMachine.name} completed successfully")

                m_aasdk.Log.Info("${this.getClass().getSimpleName()} Configure(): completed sucessfully")
            } catch(Exception e){
                m_aasdk.Log.Error("Exception occured in TDM configuration. Message: ${e.message}", e)
                retVal = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("ConfigureAppServer", timingName, retVal, oneMachine.machineInfo, appLayerItem)
                if(!retVal) {
                    overallResult &= false
                }
            }
        }
        return overallResult
    }


    private boolean configureDXL(Machine oneMachine){
        Integer totalSleepSeconds = 180
        Integer sleepIntervalSeconds = 30
        Boolean retVal = false
        Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

        String dxlVersion = getDxlBrokerVersion(oneMachine, sleepIntervalSeconds,  totalSleepSeconds, true)
        waitForAndApplyDXLBROKERTag(oneMachine)

        if (!remoteCommands.waitForDxlBrokerConnected()) {
            m_aasdk.Log.Error("ePO was unable to connect to the DXL broker")
            addFailedMachine(oneMachine)
            return false
        }
        m_aasdk.Log.Info("TDM Server ${oneMachine.getName()} DXL Configuration Completed.")
        return true
    }

    protected boolean configureTIE(Machine oneMachine){
        Integer totalSleepSeconds = 180
        Integer sleepIntervalSeconds = 30
        Boolean retVal = false
        Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

        m_aasdk.Log.Info("Querying ${oneMachine.getName()} for its McAfee Agent version")
        String maVersion = remoteCommands.getProductVersionContinuously(oneMachine.getName(), "Agent", sleepIntervalSeconds, totalSleepSeconds)
        if(null == maVersion) {
            m_aasdk.Log.Error("Unable to determine McAfee Agent version on ${oneMachine.getName()}")
            addFailedMachine(oneMachine)
            return false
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

            tieVersion = remoteCommands.getMultiProductVersionContinuously(oneMachine.getName(), namesToCheck, sleepIntervalSeconds, totalSleepSeconds)
            if(tieVersion == null) {
                m_aasdk.Log.Error("Unable to determine TIE Server version on ${oneMachine.getName()}")
                addFailedMachine(oneMachine)
                return false
            }
        }

        if(remoteCommands.waitForTagOnSystem(oneMachine, "TIESERVER")) {
            // Skip if we're not 1.x AND only set Master on the *first* TIE Server
            Machine firstTieServer = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.TDMSERVER).get(0)
            if(!tieVersion.startsWith("1.")) {
                boolean ret
                if(oneMachine.name.toUpperCase() == firstTieServer.name.toUpperCase()) {
                    ret = this.setTIEServerAsMasterOrSlave(ePOMachine, oneMachine, "0")
                } else {
                    ret = this.setTIEServerAsMasterOrSlave(ePOMachine, oneMachine, "2")
                }
                if(!ret){
                    m_aasdk.Log.Error("Failed to set TIE server as Master or Slave")
                    addFailedMachine(oneMachine)
                    return false
                }
            }
        }

        if(!tieVersion.startsWith("1.")) {
            if(!remoteCommands.waitForTieServerHealth()) {
                oneMachine.execute("/etc/init.d/tieserver restart", 25)
                Thread.sleep(Constants.secondsToMilliseonds(600))
                if(!remoteCommands.waitForTieServerHealth()) {
                    m_aasdk.Log.Error("TIE Server did not report a health status of OK")
                    addFailedMachine(oneMachine)
                    return false
                }
            }
        }
        m_aasdk.Log.Info("TDM Server ${oneMachine.getName()} TIE Configuration Compelted.")
        return true
    }

    protected boolean configureMAR(Machine oneMachine){
        Integer totalSleepSeconds = 180
        Integer sleepIntervalSeconds = 30
        Boolean retVal = false
        Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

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
                return false
            }
            m_aasdk.Log.Info("Sleeping 30 seconds before collecting properties")
            Thread.sleep(Constants.secondsToMilliseonds(30))

            executeResult = oneMachine.cmdAgentCollectProperties()
            m_aasdk.Log.Debug(executeResult)

            marVersion = remoteCommands.getProductVersionContinuously(oneMachine.getName(), "McAfee Active Response Server", sleepIntervalSeconds, totalSleepSeconds)
            if(marVersion == null) {
                m_aasdk.Log.Error("Unable to determine MAR Server version on ${oneMachine.getName()}")
                addFailedMachine(oneMachine)
                return false
            }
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
                    return false
                }
            } else {
                m_aasdk.Log.Info("The MAR Server has already registered itself")
            }
        }

        if (Constants.POD_TYPE.DYNAMIC_ENDPOINT == m_aasdk.Config.getPodType()) {
            if(!setupMarWorkspace()){
                addFailedMachine(oneMachine)
                return false
            }
        } else{
            m_aasdk.Log.Warn("Skipping marworkspace Configure(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        m_aasdk.Log.Info("TDM Server ${oneMachine.getName()} MAR Configuration Completed.")
        return true
    }

    private boolean setTIEServerAsMasterOrSlave(Machine ePOMachine, Machine machine, String operationMode) {
        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

        String agentGuid = remoteCommands.GetAgentGuid(machine.getName())
        if(agentGuid == null) {
            m_aasdk.Log.Error("Agent GUID is null")
            return false
        }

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
        m_aasdk.Log.Info("TDM Server setTIEServerAsMasterOrSlave: true")
        return true
    }

    public boolean Validate() {
        m_aasdk.Log.Debug("Validating TIE server deployment")
        if(!appLayer.validateAppServerVersion(machineList, appLayerItem, "TIESVR__1000")) {
            m_aasdk.Log.Error("Validating TIE server is deployed failed")
            addMachineListToFailedMachines()
            return false
        }
        m_aasdk.Log.Info("Succesfully validatied Tie server deployment")

        machineList.each {oneAppServer ->
            m_aasdk.Log.Debug("Validating MAR server deployment")
            if(appLayer.getProductVersionInstalledByProductCodeAndNodeNameFromDatabase("MARSERV1000", oneAppServer.name) == null) {
                m_aasdk.Log.Error("Validating MAR server is deployed failed on ${oneAppServer.name}")
                addMachineListToFailedMachines()
                return false
            }
            m_aasdk.Log.Info("Succesfully validatied MAR server deployment")

            m_aasdk.Log.Debug("Validating DXL server deployment")
            if(appLayer.getProductVersionInstalledByProductCodeAndNodeNameFromDatabase("DXLBROKR1000", oneAppServer.name) == null) {
                m_aasdk.Log.Error("Validating DXL broker is deployed failed")
                addMachineListToFailedMachines()
                return false
            }
            m_aasdk.Log.Info("Succesfully validatied DXL server deployment on ${oneAppServer.name}")
        }

        return true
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

            String agentGuid = remoteCommands.GetAgentGuid(appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.TDMSERVER)[0].name)
            m_aasdk.Log.Info("Setting Trace Data MAR workspace on in ePO server setting for agentGuid ${agentGuid}")
            aResult = remoteCommands.setTraceDataMarWorkspace(agentGuid)
            if(Constants.RESULT_TYPE.SUCCESS != aResult.getResultType()) {
                m_aasdk.Log.Error("Setting Trace data for MAR workspace failed")
                toReturn = false
            }
        }
        m_aasdk.Log.Info("TDM Server setupMarWorkspace: ${toReturn}")
        return toReturn
    }

}
