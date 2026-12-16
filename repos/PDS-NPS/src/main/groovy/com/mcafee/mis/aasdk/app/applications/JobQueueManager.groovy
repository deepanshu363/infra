package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator
import org.apache.commons.lang.StringUtils

import java.nio.file.Files

/**
 * Install JQM for a CDA environment
 */
class JobQueueManager extends CDABase {
    boolean doQViewStartupAfterUpgrade = false
    String serviceNameQView = "QView"
    private String executablePathQView = null

    JobQueueManager(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installationDir = "C:\\JQM"
        serviceName = "JobQueueManager"
        executablePath = "${installationDir}\\JobQueueManager.exe"
        sleepBeforeUpload = 30000
        executablePathQView = m_aasdk.Helper.joinPaths(installationDir, "QView.exe")
        //For Bits only upgrade only, skip service startup as part of startQViewService call, cuz service is started in ENV_UPGRADE with doQViewStartupAfterUpgrade set to true.
        if(m_aasdk.Config.isEnvUpgrade() && !m_aasdk.Config.isEnvRestore()) {
            skipServiceStartup = true
        }
    }

    boolean doInstall() {
        String jmsFqdn = null
        m_aasdk.Log.Info("doInstall() ${serviceName}")
        boolean overallResult = true

        if(machineList.size() > 0) {
            // do the JMS first
            machineList.each {theMachine ->
                m_aasdk.Log.Debug("Deploying ${appLayerItem} to machine ${theMachine}")
                if(null != theMachine && theMachine.role == Constants.ROLE_TYPE.INTEROPJMS) {
                    jmsFqdn = theMachine.getFqdn()
                    m_aasdk.Log.Debug("applayer item name inside JobQueueManager ${appLayerItem.name}")
                    String jqmPath = appLayer.downloadAppLayerItem(appLayerItem)
                    m_aasdk.Log.Trace("jqmPath = ${jqmPath}")
                    String localConfigPath = createJQMConfig(jqmPath)
                    if (StringUtils.isEmpty(localConfigPath)) {
                        m_aasdk.Log.Error("Failed to create JQM config in doInstall")
                        overallResult = false
                        return
                    }

                    m_aasdk.Log.Info("doInstall() Stopping ${serviceNameQView} if it exists")
                    if(!stopQViewService(theMachine)) {
                        m_aasdk.Log.Error("Unable to stop ${serviceNameQView} service")
                        overallResult = false
                        return
                    }

                    if(!super.doInstall()) {
                        m_aasdk.Log.Error("Installation of ${serviceName} on ${theMachine} failed")
                        overallResult = false
                        return
                    } else {
                        m_aasdk.Log.Info("Successfully installed ${serviceName} on ${theMachine}")
                    }

                    m_aasdk.Log.Info("doInstall() Starting ${serviceNameQView} if it exists")
                    if(!startQViewService(theMachine)) {
                        m_aasdk.Log.Error("Unable to start ${serviceNameQView} service")
                        overallResult = false
                        return
                    }
                }
            }
        } else {
            m_aasdk.Log.Warn("No machines found for ${appLayerItem}")
        }

        if(overallResult && null != jmsFqdn) {
            boolean registerStatus = true
            ArrayList<Machine> jmaMachines = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.INTEROPJMA)
            jmaMachines.addAll(appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.INTEROPREAPER))
            jmaMachines.each { oneJmaMachine ->
                ArrayList<String> stepNames = new ArrayList<String>()
                ArrayList<AppLayerItem> machineALIs = appLayer.getAppLayerItemsForMachine(oneJmaMachine)
                if(m_aasdk.Config.appLayerListContainsPartial(machineALIs, "PDS-NPS") || m_aasdk.Config.isEnvRestore()) {
                    if(Constants.ROLE_TYPE.INTEROPREAPER == oneJmaMachine.getRole()) {
                        stepNames.addAll(['CLEAN_ENV', 'NPS_DESTROY'])
                    } else {
                        stepNames.addAll(['NPS', 'NPS_PROV', 'BUILD_CTRL', 'ORBIT'])
                    }
                }
                if(stepNames.isEmpty()) {
                    m_aasdk.Log.Error("stepNames array is empty. Worker registration may fail!")
                }
                m_aasdk.Log.Info("Registering machine ${oneJmaMachine.getName()} as JQM worker: ${oneJmaMachine.getRole().id}")
                registerStatus &= registerWorkerWithJqm(jmsFqdn, oneJmaMachine, stepNames.join(","), 5)
                m_aasdk.Log.Info("Register status = ${registerStatus}")
            }
        }

        return overallResult
    }


    protected String createJQMConfig(String jqmPath) {
        String sourceDir = new File(jqmPath).getParent()

        if(!new File(sourceDir).exists()) {
            m_aasdk.Log.Error("Source directory ${sourceDir} does not exist")
            return false
        }

        File jqmConfigSource = new File(sourceDir + "\\appsettings.json.orig")
        File jqmConfigDest = new File(sourceDir + "\\appsettings.json")

        m_aasdk.Log.Trace("jqmConfigSource = ${jqmConfigSource.getPath()}")
        m_aasdk.Log.Trace("jqmConfigDest = ${jqmConfigDest.getPath()}")
        // Backup the original config file if we need it
        if(!jqmConfigSource.exists()) {
            m_aasdk.Log.Trace("Copying jqmConfigDest to jqmConfigSource")
            Files.copy(jqmConfigDest.toPath(), jqmConfigSource.toPath())
        }

        // Delete the destination file if it exists.
        if(jqmConfigDest.exists()) {
            jqmConfigDest.delete()
        }

        CDA cda = new CDA(m_aasdk)
        String jmsHost = m_aasdk.Config.getJmsHost()
        if(!cda.writeJQMConfig(jqmConfigSource, jqmConfigDest, jmsHost, getDbMachine().fqdn)) {
            m_aasdk.Log.Error("Unable to create JQM Config file")
            return null
        }
        m_aasdk.Log.Info("Successfully created JQM config file")

        return jqmConfigDest.getPath()
    }

    boolean doUpgrade(Machine theMachine) {
        m_aasdk.Log.Info("doUpgrade() ${serviceName}")

        if(!super.backupAppFolder(theMachine, installationDir)){
            m_aasdk.Log.Error("Failed to backup ${appLayerItem.name}, upgrade will not continue")
            return false
        }

        String jqmPath = appLayer.downloadAppLayerItem(appLayerItem)
        String localConfigPath = createJQMConfig(jqmPath)
        if (StringUtils.isEmpty(localConfigPath)) {
            m_aasdk.Log.Error("Failed to create JQM config in doUpgrade")
            return false
        }

        m_aasdk.Log.Info("doUpgrade() Stopping ${serviceNameQView} if it exists")
        if(!stopQViewService(theMachine)) {
            m_aasdk.Log.Error("Unable to stop ${serviceNameQView} service")
            return false
        }

        if(!super.updateService(theMachine)) {
            m_aasdk.Log.Error("Failed to upgrade ${serviceName} service")
            return false
        }

        m_aasdk.Log.Info("doUpgrade() Starting ${serviceNameQView} if it exists")
        if(!startQViewService(theMachine)) {
            m_aasdk.Log.Error("Unable to start ${serviceNameQView} service")
            return false
        }

        m_aasdk.Log.Info("Successfully upgraded ${serviceName}")

        return true
    }

    // JQM/Version
    String getDeployedVersion() {
        String version = ""
        String jmsHost = m_aasdk.Config.getJmsHost()
        HttpResponseDecorator response = m_aasdk.Helper.getRestResponse("http://${jmsHost}:${externalJmsPort}", "/JQM/Version", [:], null, "get")
        if (null != response) {
            if (200 == response.status) {
                version = response.getData().get("version").toString()
                m_aasdk.Log.Info("${appLayerItem.name}: getDeployedVersion() on machine ${jmsHost} returned ${version}")
            } else {
                // Unexpected response
                m_aasdk.Log.Warn("Unexpected response when getting version from the JobQueueManager")
            }
        } else {
            // JQM down?
            m_aasdk.Log.Error("Failed to get the version from JobQueueManager")
        }
        return version
    }

    static boolean registerWorkerWithJqm(String jmsFQDN, Machine theMachine, String stepNames, int maxWorkCount) {
        m_aasdk.Log.Info("Registering worker ${theMachine.getName()} with ${jmsFQDN}")

        String hostnameToRegister = "http://" + theMachine.getFqdn() + ":" + m_aasdk.Config.getNRAPort()
        if(theMachine.OSType != Constants.OSTYPE.WINDOWS && m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA) {
            hostnameToRegister = "http://" + theMachine.getIPAddress() + ":" + m_aasdk.Config.getNRAPort()
        }
        Map payload = [url: hostnameToRegister, types: stepNames, maxWorkCount: maxWorkCount, active: true, MachineType: theMachine.OSType.id]

        int result = m_aasdk.Helper.addJobQueueResourceItem(jmsFQDN, "Worker", payload)
        return result > 0
    }

    boolean doValidate(){
        m_aasdk.Log.Info("validating if JQM is healthy")
        //if we are not in mm, then we are good
        return !checkMaintenanceMode()
    }

    boolean checkMaintenanceMode(){

        boolean isMaintMode = true
        String jmsHost = m_aasdk.Config.getJmsHost()
        HttpResponseDecorator response = m_aasdk.Helper.getRestResponse("http://${jmsHost}:${externalJmsPort}", "/api/v1/JobQueue/info/isMaintenanceMode", [:], null, "get")

        if (null != response) {
            if (200 == response.status) {
                isMaintMode = response.getData().get("isMaintenanceMode").toBoolean()
                m_aasdk.Log.Info("${appLayerItem.name}: doValidate() on machine ${jmsHost} returned isMaintenanceMode:  ${isMaintMode}")
            } else {
                // Unexpected response
                m_aasdk.Log.Warn("Unexpected response when getting isMaintenanceMode from the JobQueueManager")
            }
        } else {
            m_aasdk.Log.Error("Failed to validate if JobQueueManager is not in Maintenance Mode")
        }
        return isMaintMode
    }

    boolean enterMaintenanceMode() {
        CDA cda = new CDA(m_aasdk)
        if(!cda.enterJqmMaintenanceMode()) {
            m_aasdk.Log.Warn("Failed to put JQM in maintenance mode")
            return false
        }
        m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "JQM is in maintenance mode.")
        return true
    }

    boolean exitMaintenanceMode() {
        CDA cda = new CDA(m_aasdk)
        if(!cda.exitJqmMaintenanceMode()) {
            m_aasdk.Log.Warn("Failed to take JQM out of maintenance mode")
            return false
        }
        m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "JQM is out of maintenance mode.")
        return true
    }

    boolean startQViewService(Machine theMachine) {
        boolean toRet = false
        m_aasdk.Log.Trace("startQViewService() ${serviceNameQView}: checking for QView file")
        if(theMachine.fileExists(executablePathQView)) {
            doQViewStartupAfterUpgrade = true
            String dispName = "CDA-${serviceNameQView}"
            m_aasdk.Log.Trace("startQViewService() ${serviceNameQView}: checking for ${dispName} service")
            if(!theMachine.checkIfServiceExists(theMachine, serviceNameQView)) {
                m_aasdk.Log.Info("startQViewService() ${serviceNameQView}: Creating service ${dispName}")
                theMachine.createService(serviceNameQView, executablePathQView, dispName, "delayed-auto", true)
            }
            if(!skipServiceStartup) {
                m_aasdk.Log.Info("startQViewService() ${serviceNameQView}: starting service for ${dispName}")
                toRet = theMachine.startService(serviceNameQView)
            } else {
                m_aasdk.Log.Info("startQViewService() ${serviceNameQView} startup is skipped ${dispName}")
                toRet = true
            }
        } else {
            m_aasdk.Log.Warn("QView executable does not exist: ${executablePathQView}")
            toRet = true
        }
        return toRet
    }

    boolean stopQViewService(Machine theMachine) {
        boolean toRet = false
        m_aasdk.Log.Trace("stopQViewService() Checking for QView file: ${executablePathQView} or service: ${serviceNameQView}")
        if(theMachine.fileExists(executablePathQView) || theMachine.checkIfServiceExists(theMachine, serviceNameQView)) {
            m_aasdk.Log.Info("stopQViewService() Stopping service")
            toRet = theMachine.stopService(serviceNameQView)
        } else {
            m_aasdk.Log.Warn("stopQViewService() QView file or service was not found")
            toRet = true
        }
        return toRet
    }
}


