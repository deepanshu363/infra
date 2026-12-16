package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine

class DAM_Linux_Server extends Application {

    DAM_Linux_Server(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall(boolean upgrade = false) {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installDAMResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = installDAM(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Info("Caught exception installing DAM", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installDAMResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installDAMResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installDAMResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Warn("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installDAMResult.toString()}")
        return installDAMResult.success
    }

    boolean installDAM(Machine machine){
        boolean overallResult = false
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String theExecutable = destinationFullFilePath
        String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)

        destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())
        theExecutable = destinationFullFilePath
        theExecutable = theExecutable.replace("\\", "/")

        m_aasdk.Log.Info("DAMInstall: ${this.appLayerItem}")

        if(appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem).size() > 0) {

            theExecutable = "sudo bash \"${theExecutable}\" -s "

            // upload to each system and run exe with options
            if(!machine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), machine.getName())
            }

            //Change the Installer permissions
            m_aasdk.Log.Info("Executing chmod +x on ${theExecutable} on ${machine.getName()}")
            machine.execute("chmod +x ${theExecutable}", 600, false)

            // Install DAM
            m_aasdk.Log.Info("Executing ${theExecutable} on ${machine.getName()}")
            AResult installOutcome = machine.execute(theExecutable, 2400)
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${machine.getName()}. Result: ${installOutcome}")
            if(installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS){

                //startthe mfe-dbs-server
                AResult startService = machine.execute("sudo /sbin/service mfe-dbs-server start", 2400)
                if(startService.ResultType == Constants.RESULT_TYPE.SUCCESS){
                    if(machine.getOSVersion().toString().toLowerCase().contains('suse')){
                        //enable the sensor service and reboot the machine before checking
                        m_aasdk.Log.Info("Enabling the MFE DBS Server on ${machine.getName()}")
                        machine.execute("sudo systemctl enable /etc/systemd/system/mfe-dbs-server.service", 2400)
                        machine.execute("sudo /etc/init.d/mfe-dbs-server restart", 2400)
                        boolean toRet = machine.rebootAndWaitForNra(900, true)
                        if(!toRet){
                            m_aasdk.Log.Warn("Failed to reboot ${this.getName()}")
                        }
                    }
                    //check the status of the service
                    AResult  serviceStatus
                    if(machine.getOSVersion().toString().toLowerCase().contains('suse')){
                        serviceStatus = machine.execute("sudo /etc/init.d/mfe-dbs-server status", 2400)
                    } else{
                        serviceStatus = machine.execute("sudo /sbin/service mfe-dbs-server status", 2400)
                    }
                    if(serviceStatus.result.toString().toLowerCase().contains('running')){
                        m_aasdk.Log.Info("DBS server is Running on ${machine.getName()}")

                    } else {
                        m_aasdk.Log.Error("Failed to Start DBS server on ${machine.getName()}")
                        overallResult = false
                    }
                } else {
                    m_aasdk.Log.Error("Failed to Start DBS server on ${machine.getName()}")
                    overallResult = false
                }
                m_aasdk.Log.Info("Finished executing ${theExecutable} on ${machine.getName()}. Result: ${installOutcome}")

            }
            return installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        }


        return overallResult
    }

}
