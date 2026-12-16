package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine

class WindowsInsiderPreview extends Application{
    WindowsInsiderPreview(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        m_aasdk.Log.Info("WindowsInsiderPreview : doConfigure: We will restart all the necessary machines now")
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)

        String taskName = "ApplicationConfigure-WindowsInsiderPreview"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, theMachines, mapOfArgs)
        ThreadsResult rebootResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
            boolean result = false
            String timingName = "Configure ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                m_aasdk.Log.Debug("Rebooting ${theMachine.getName()}")
                theMachine.reboot()
                if(!theMachine.waitForNra(120)) {
                    m_aasdk.Log.Error("Machine did not come back up after 120 seconds : ${theMachine.getName()}")
                } else {
                    String REG_QUERY = "HKLM\\SOFTWARE\\Microsoft\\WindowsSelfHost\\UI\\Strings"
                    //Verify if the batch script worked
                    String cmd = "reg query \"${REG_QUERY}\""
                    m_aasdk.Log.Info("Executing ${cmd} in ${theMachine.getName()}")
                    AResult regQueryResult = theMachine.execute(cmd, 60, true)
                    if(regQueryResult.ResultType == Constants.RESULT_TYPE.SUCCESS && regQueryResult.getStdOut().contains("OfflineInsiderEnroll")) {
                        m_aasdk.Log.Debug("Successfully found the 'OfflineInsiderEnroll' string in registry on ${theMachine.getName()}")
                        result = true
                    } else {
                        m_aasdk.Log.Error("Could not find the string 'OfflineInsiderEnroll' in registry to verify if WIP was registered on ${theMachine.getName()}")
                    }

                }
            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception configuring WindowsInsiderPreview", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Configure", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        rebootResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        rebootResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        rebootResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Error("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${rebootResult.toString()}")
        return rebootResult.isSuccess()
    }
}


