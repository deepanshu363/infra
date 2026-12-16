package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer

class SOLIDCOR5000_WIN extends Package {

    SOLIDCOR5000_WIN(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        m_aasdk.Log.Debug("${this.appLayerItem.artifactId} doDeploy()")

        boolean result
        if(m_aasdk.Config.isOnPrem()){
            result = super.deployToEndpointsOnPrem(appLayerItem, machinesToDeploy, taskName, timeout, deployPackageActions)
        } else {
            result = appLayer.deployToEndpoints(appLayerItem, machinesToDeploy, taskName)
        }

        boolean enableObserveMode = false
        if(m_aasdk.Config.getUserParamItem("Enable_Observe_Mode")) {
            enableObserveMode = Boolean.parseBoolean(m_aasdk.Config.getUserParamItem("Enable_Observe_Mode"))
        }

        boolean setEnableMode = false
        if(m_aasdk.Config.getUserParamItem("Set_Enable_Mode")) {
            setEnableMode = Boolean.parseBoolean(m_aasdk.Config.getUserParamItem("Set_Enable_Mode"))
        }

        boolean enableInventoryMode = false
        if(m_aasdk.Config.getUserParamItem("Enable_Inventory_Mode")) {
            enableInventoryMode = Boolean.parseBoolean(m_aasdk.Config.getUserParamItem("Enable_Inventory_Mode"))
        }

        int taskTimeoutMinutes = 5
        if(m_aasdk.Config.getUserParamItem("Solidcore_Task_Timeout_Minutes")) {
            taskTimeoutMinutes = Integer.parseInt(m_aasdk.Config.getUserParamItem("Solidcore_Task_Timeout_Minutes"))
        }

        if(enableObserveMode || setEnableMode  || enableInventoryMode) {
            m_aasdk.log.Debug("machine names to run enable solidification is ${machinesToDeploy}")

            String machinestoEnable = machinesToDeploy.collect(){it.name}.join(",")
            m_aasdk.log.Debug("machine names to run enable solidification is ${machinestoEnable}")

            OSLayer m_osLayer = new OSLayer(m_aasdk)
            EPORemoteCommands remoteCommands
            if(m_aasdk.Config.isOnPrem()){
                remoteCommands = new EPORemoteCommands(m_aasdk, m_osLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)
            } else {
                remoteCommands = new EPORemoteCommands(m_aasdk, false, m_aasdk.Config.getMVisionTenantUserName(i), m_aasdk.Config.getMVisionTenantPassword(i), appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)
            }
            String solidifyTaskName = "Solidify client"
            boolean taskResult = remoteCommands.runSolidcoreClientTask(solidifyTaskName, machinestoEnable, taskTimeoutMinutes)
            m_aasdk.log.Debug("Status of solidification task: ${taskResult}")

            String taskDetails = remoteCommands.getServerTaskInfo(remoteCommands.getServerTaskUIDFromTaskLog(solidifyTaskName))
            m_aasdk.log.Debug("Solidification task Info: ${taskDetails}")
            if(taskDetails.toLowerCase().contains("completed")) {
                m_aasdk.log.Info("Solidification task, Enabled  Observed mode in Windows Machines: ${taskDetails}")
                // if Solidification task has been run, will sleep for 30 minutes for solidification task to complete
                Integer totalSleep = Constants.secondsToMilliseonds(4500)
                sleep(totalSleep)
            } else {
                m_aasdk.log.Warn("Solidification task, Failed to Enable Observed mode in Windows Machines: ${taskDetails}")
                // resetting the result to false since solidification failed
                result = false
            }
        }
        return result
    }

}