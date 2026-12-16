package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class ENDP_AM_1070LYNX extends Package {
    ENDP_AM_1070LYNX(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        m_aasdk.Log.Debug("${this.appLayerItem.artifactId} doDeploy()")
        boolean result = false
        machinesToDeploy.each { thisMachine ->
            // Add Development Tools to Amazon Linux machines so that AAC can be installed on these machines
            if(thisMachine.getOSVersion().getDesc().toLowerCase().contains("amazon")) {
                if(amazonLinuxDevelopmentToolsInstall(thisMachine)) {
                    m_aasdk.Log.Info("Development tools installed on "+thisMachine.name)
                } else {
                    m_aasdk.Log.Warn("Development tools install failed on "+thisMachine.name)
                }
            }
            // Install cronie and cronie-anacron on Fedora machines
            if(thisMachine.getOSVersion().getDesc().toLowerCase().contains("fedora")) {
                if(fedoraCronieInstall(thisMachine)) {
                    m_aasdk.Log.Info("Cronie and cronie-anacron installed on "+thisMachine.name)
                } else {
                    m_aasdk.Log.Warn("Cronie and cronie-anacron install failed on "+thisMachine.name)
                }
            }
        }
        if (m_aasdk.Config.isOnPrem()) {
            result = super.deployToEndpointsOnPrem(appLayerItem, machinesToDeploy, taskName, timeout, deployPackageActions)
        }
        return result
    }

    boolean amazonLinuxDevelopmentToolsInstall(Machine machine) {
        boolean result = true
        m_aasdk.Log.Info("Installing development tools on: ${machine.name}")
        String installCommand = "yum group install -y \"Development Tools\""
        AResult installResult = machine.execute(installCommand, 600)
        if(Constants.RESULT_TYPE.SUCCESS != installResult.ResultType) {
            m_aasdk.Log.Error("Failed to execute: ${installCommand} on machine ${machine.name}")
            result = false
        }
        if(result) {
            m_aasdk.Log.Debug("Rebooting ${machine.name}")
            machine.reboot()
            // Wait for machine to be back after reboot
            if(!machine.waitForNra(600)) {
                result = false
            }
        }
        return result
    }

    boolean fedoraCronieInstall(Machine machine) {
        boolean result = true
        m_aasdk.Log.Info("Installing cronie and cronie-anacron on: ${machine.name}")
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).password
        String installCommand = "bash --login -c \"echo ${password} | sudo dnf -y install cronie cronie-anacron\""
        AResult installResult = machine.execute(installCommand, 600)
        if(Constants.RESULT_TYPE.SUCCESS != installResult.ResultType) {
            m_aasdk.Log.Error("Failed to execute: ${installCommand} on machine ${machine.name}")
            result = false
        }
        if(result) {
            if(installResult.getStdOut().contains("Nothing to do")) {
                m_aasdk.Log.Error("Cronie and cronie-anacron - already present.")
                return result
            }
            m_aasdk.Log.Debug("Rebooting ${machine.name}")
            machine.reboot()
            // Wait for machine to be back after reboot
            if(!machine.waitForNra(600)) {
                result = false
            }
        }
        return result
    }

}