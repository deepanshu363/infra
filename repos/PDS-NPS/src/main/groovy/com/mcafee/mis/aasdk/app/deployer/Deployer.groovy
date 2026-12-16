package com.mcafee.mis.aasdk.app.deployer

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Constants.DEPLOYMENT_TYPE
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.XUnitResult
import com.mcafee.mis.aasdk.os.Machine

/**
 * Base class for all custom deployment items
 */
class Deployer {
    protected static Core m_aasdk
    AppLayer appLayer
    AppLayerItem appLayerItem
    ArrayList<Machine> machineList
    boolean bps
    Constants.TIMING_TYPE installType
    Constants.TIMING_TYPE configureType
    Constants.TIMING_TYPE validateType
    String failureMessage = ""
    ArrayList<String> successfulMachines
    ArrayList<String> failedMachines
    boolean appDebug = false
    Map failureData = [:]
    private final static Object lock = new Object();
    Constants.FATAL_MESSAGE suggestedFatal = null

    Deployer(Core aasdk, AppLayer appLayer, AppLayerItem ali,ArrayList<Machine> machines, boolean bps = false) {
        m_aasdk = aasdk
        this.appLayer = appLayer
        this.appLayerItem = ali
        this.bps = false
        this.machineList = machines
        if(machines == null) {
            this.machineList = this.appLayer.appLayerHelper.getMachinesForAppLayerItem(this.appLayerItem)
        }
        installType = Constants.TIMING_TYPE.APPLICATION_INSTALL
        configureType = Constants.TIMING_TYPE.APPLICATION_CONFIGURE
        successfulMachines = new ArrayList<String>()
        failedMachines = new ArrayList<String>()
    }

    boolean Install() {
        if (machineList.size() > 0) {
            String taskName = "Install ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, taskName)

            appLayer.deploymentTimings.startTiming(installType, appLayerItem)
            boolean result = doDebug()
            if(result) {
                result = doInstall()
            }
            long durationMillis = appLayer.deploymentTimings.stopTiming(installType, appLayerItem)
            appLayer.xUnitLogger.addResult("AASDK.AppLayer.Provision", getXResult(result, installType.xunitName, durationMillis))

            if(activityId > 0) {
                m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, durationMillis, result)
            }

            return result
        }
        return true
    }

    protected ArrayList<String> getMachinesWithStatus(Boolean status){
        if(status){
            return successfulMachines
        }
        return failedMachines
    }

    protected addMachineStatus(Machine machine, Boolean status){
        synchronized(lock) {
            if(status) {
                addSuccessfulMachine(machine)
                return
            }
            addFailedMachine(machine)
        }
    }

    protected addSuccessfulMachine(Machine machine) {
        synchronized(lock) {
            successfulMachines.add(machine.getName())
        }
    }

    protected addFailedMachine(Machine machine) {
        synchronized(lock) {
            failedMachines.add(machine.getName())
        }
    }

    Map getFailureData() {
        return failureData
    }

    void setFailureData(Map failureData) {
        this.failureData = failureData
    }

    protected XUnitResult getXResult(boolean status, String xunitName, Long timing) {
        XUnitResult.XRESULT_TYPE xresultType = XUnitResult.XRESULT_TYPE.FAILED
        if (status) {
            xresultType = XUnitResult.XRESULT_TYPE.PASSED
        }

        XUnitResult result = new XUnitResult("${appLayerItem.name}.${appLayerItem.artifactId}.${xunitName}", xresultType, failureMessage, timing, appLayerItem, successfulMachines, failedMachines)

        return result
    }

    protected boolean doInstall() {
        return false
    }

    protected boolean configured
    boolean Configure() {
        if(machineList.size() > 0) {
            String taskName = "Configure ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, taskName)

            appLayer.deploymentTimings.startTiming(configureType, appLayerItem)
            configured = true
            boolean result = doConfigure()
            long durationMillis = appLayer.deploymentTimings.stopTiming(configureType, appLayerItem)
            if(configured) {
                appLayer.xUnitLogger.addResult("AASDK.AppLayer.Provision", getXResult(result, configureType.xunitName, durationMillis))
            }

            if(activityId > 0) {
                m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, durationMillis, result)
            }

            return result
        }
        return true
    }

    protected boolean doConfigure() {
        configured = false
        return true
    }

    protected boolean doDebug() {
        return true
    }

    String getDeployedVersion() {
        return ""
    }

    boolean UnInstall() {
        return false
    }

    boolean Validate() {
        if(machineList.size() > 0) {
            String taskName = "Validate ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, taskName)

            appLayer.deploymentTimings.startTiming(configureType, appLayerItem)
            boolean result = doValidate()
            long durationMillis = appLayer.deploymentTimings.stopTiming(configureType, appLayerItem)

            if(activityId > 0) {
                m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, durationMillis, result)
            }

            return result
        }
        return true
    }

    protected boolean doValidate() {
        return true
    }

    protected boolean doUpgrade(){
        return false
    }

    boolean Upgrade() {
        if (machineList.size() > 0) {
            String taskName = "Upgrade ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, taskName)

            appLayer.deploymentTimings.startTiming(installType, appLayerItem)
            boolean result = doUpgrade()
            long durationMillis = appLayer.deploymentTimings.stopTiming(installType, appLayerItem)
            appLayer.xUnitLogger.addResult("AASDK.AppLayer.Provision", getXResult(result, installType.xunitName, durationMillis))

            if(activityId > 0) {
                m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, durationMillis, result)
            }

            return result
        }
        return true
    }

    protected addMachineListToFailedMachines() {
        this.machineList.each {oneMachine ->
            addFailedMachine(oneMachine)
        }
    }

    protected boolean preInstallConfiguration(Machine controller, String targetPath) {
        return true
    }

}
