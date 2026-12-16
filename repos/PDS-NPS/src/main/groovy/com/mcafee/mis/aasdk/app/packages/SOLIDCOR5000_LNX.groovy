package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class SOLIDCOR5000_LNX extends Package {

    SOLIDCOR5000_LNX(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        m_aasdk.Log.Debug("${this.appLayerItem.artifactId} doDeploy()")

        // Check if every machine has a kernel assigned from LinuxKernels
        boolean isKernelAssigned = true
        ArrayList<String> kernelUnassignedMachines = new ArrayList<>()
        machinesToDeploy.each {
            m_aasdk.Log.Info("Machine name: ${it.name}")
            if(!checkKernelAssignment(it.name)) {
                m_aasdk.Log.Warn("${it.name} does not have LinuxKernels project assignment.")
                kernelUnassignedMachines.add(it.name)
                isKernelAssigned = false
            }
            if(it.getOSVersion().getDesc().toLowerCase().contains("oracle linux 8")) {
                if(setSeLinuxToPermissive(it)) {
                    m_aasdk.Log.Info("SELinux mode change to 'Permissive' succeeded on "+it.name)
                } else {
                    m_aasdk.Log.Warn("SELinux mode change to 'Permissive' failed on "+it.name)
                }
            }
        }

        // Throw a warning instrad of auto-assigning a kernel
        // This is to ensure that if teams want to use default Kernels for deployment, they can do so
        if(!isKernelAssigned){
            m_aasdk.Log.Warn("These machines do not have Kernel assigned: "+kernelUnassignedMachines.toString())
        }

        return super.deployToEndpointsOnPrem(appLayerItem, machinesToDeploy, taskName, timeout, deployPackageActions)
    }

    protected boolean checkKernelAssignment(String machine) {
        m_aasdk.Log.Debug("checkKernelAssignment()")
        boolean result = false
        ArrayList<AppLayerItem> lkal = m_aasdk.Config.getAppLayerItemsByName("LinuxKernels")
        if(lkal == null || lkal.isEmpty()) {
            m_aasdk.Log.Warn("LinuxKernels is not present in the configuration")
            return result
        }

        // Check if this machine is assigned to any of the LinuxKernels artifacts
        ArrayList<String> allAssignedMachines = []
        lkal.each { lkart ->
            ArrayList<Machine> targetMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(lkart)
            if(targetMachines) {
                targetMachines.each {
                    if(machine == it.name)
                        return true
                }
            }
        }
        return result
    }

    protected boolean setSeLinuxToPermissive(Machine machine) {
        boolean result = true
        m_aasdk.Log.Info("Changing SELinux mode to 'Permissive' on: ${machine.name}")
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).password
        String installCommand = "bash --login -c \"echo ${password} | sudo setenforce Permissive\""
        AResult installResult = machine.execute(installCommand, 180)
        if(Constants.RESULT_TYPE.SUCCESS != installResult.ResultType) {
            m_aasdk.Log.Error("Failed to execute: ${installCommand} on machine ${machine.name}")
            result = false
        }
        return result
    }

}