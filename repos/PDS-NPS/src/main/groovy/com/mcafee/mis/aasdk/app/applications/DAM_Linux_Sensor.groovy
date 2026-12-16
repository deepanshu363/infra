package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine

class DAM_Linux_Sensor extends Application {

    DAM_Linux_Sensor(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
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
        String serverIp = null

        m_aasdk.Log.Info("DAMInstall: ${this.appLayerItem}")

        if(appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem).size() > 0) {
            m_aasdk.Log.Info(" get the server information ")

            ArrayList<AppLayerItem> matchingAppLayerItems_linux = m_aasdk.Config.getAppLayerItemsByName("DAM_Linux_Server")
            ArrayList<AppLayerItem> matchingAppLayerItems_windows = m_aasdk.Config.getAppLayerItemsByName("DAM_Windows_Server")
            m_aasdk.Log.Info(" get the Number of MFE-DBS-server information ")
            if((appLayer.appLayerHelper.getMachinesForAppLayerItem(matchingAppLayerItems_windows[0]).size() == 1 | appLayer.appLayerHelper.getMachinesForAppLayerItem(matchingAppLayerItems_linux[0]).size() ==1) &&
                    !(appLayer.appLayerHelper.getMachinesForAppLayerItem(matchingAppLayerItems_windows[0]).size() == 1 && appLayer.appLayerHelper.getMachinesForAppLayerItem(matchingAppLayerItems_linux[0]).size() ==1)){
                ArrayList<Machine> theMachines

                if(appLayer.appLayerHelper.getMachinesForAppLayerItem(matchingAppLayerItems_linux[0]).size() ==1){
                    m_aasdk.Log.Info("appLayerItemName : ${matchingAppLayerItems_linux[0]}")
                    theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(matchingAppLayerItems_linux[0])
                } else {
                    m_aasdk.Log.Info("appLayerItemName : ${matchingAppLayerItems_windows[0]}")
                    theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(matchingAppLayerItems_windows[0])
                }
                Machine serverMachine = theMachines[0]
                serverIp = serverMachine.getIPAddress()
                m_aasdk.Log.Info("DAM Server IP : ${serverIp}")
            }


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


            //startthe mfe-dbs-sensor
            AResult startService = machine.execute("sudo /sbin/service mfe-dbs-sensor start", 2400)
            if(startService.ResultType == Constants.RESULT_TYPE.SUCCESS){
                if(machine.getOSVersion().toString().toLowerCase().contains('suse')){
                    //enable the sensor service and reboot the machine before checking
                    m_aasdk.Log.Info("Enabling the MFE DBS Sensor on ${machine.getName()}")
                    machine.execute("sudo systemctl enable /etc/systemd/system/mfe-dbs-sensor.service", 2400)
                    machine.execute("sudo /sbin/service mfe-dbs-sensor restart", 2400)
                    boolean toRet = machine.rebootAndWaitForNra(1800, true)
                    if(!toRet){
                        m_aasdk.Log.Warn("Failed to reboot ${this.getName()}")
                    }
                }
                //check the status of the service
                AResult  serviceStatus
                if(machine.getOSVersion().toString().toLowerCase().contains('suse')){
                    serviceStatus = machine.execute("sudo /etc/init.d/mfe-dbs-sensor status", 2400)
                } else{
                    serviceStatus = machine.execute("sudo /sbin/service mfe-dbs-sensor status", 2400)
                }
                if(serviceStatus.result.toString().toLowerCase().contains('running')){
                    m_aasdk.Log.Info("DBS Sensor is Running on ${machine.getName()}")
                    if(serverIp){
                        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).password
                        //set server ip on sensor config file
                        m_aasdk.Log.Info("Setting the Server ip: ${serverIp} on ${machine.getName()}")
                        AResult updateServerIp = machine.execute("bash -c \"echo ${password} | sudo  sed -i -e 's/MCAFEE_SERVER_HOST=localhost/MCAFEE_SERVER_HOST=${serverIp}/g'  /etc/sysconfig/mfe-dbs-sensor\"", 2400)
                        if(updateServerIp.ResultType != Constants.RESULT_TYPE.SUCCESS)
                        {
                            m_aasdk.Log.Error("Failed to update Server settings on  on ${machine.getName()}")
                        }
                    }
                } else {

                    m_aasdk.Log.Error("Failed to Start DBS Sensor on ${machine.getName()}")
                }
            } else {
                m_aasdk.Log.Error("Failed to Start DBS Sensor on ${machine.getName()}")
            }
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${machine.getName()}. Result: ${installOutcome}")


            return installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS


        }
        return overallResult
    }

}
