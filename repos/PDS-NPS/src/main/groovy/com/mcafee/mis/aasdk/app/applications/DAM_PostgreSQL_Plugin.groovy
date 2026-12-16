package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine

class DAM_PostgreSQL_Plugin extends Application {

    DAM_PostgreSQL_Plugin(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall(boolean upgrade = false) {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installDAMPSqlPluginResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = installDAMPSqlPlugin(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Info("Caught exception installing DAM", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installDAMPSqlPluginResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installDAMPSqlPluginResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installDAMPSqlPluginResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Warn("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installDAMPSqlPluginResult.toString()}")
        return installDAMPSqlPluginResult.success
    }

    boolean installDAMPSqlPlugin(Machine machine){
        boolean overallResult = true
        if(!installPostgreSql(machine)) {
            m_aasdk.Log.Warn("Unable install PostgreSQL...")
            overallResult = false
            return overallResult
        }
        String destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())
        String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)
        // upload to each system and run exe with options
        if(!machine.uploadFile(itemPath, destinationFullFilePath)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
        }

        m_aasdk.Log.Info("installDAMPSqlPlugin: ${this.appLayerItem}")
        String zipFilepath = destinationFullFilePath.replace("\\", "")
        String unzipcommand = "sudo unzip \"${zipFilepath}\" -d /Users/Interop/"
        AResult result = machine.execute(unzipcommand, 600, true)
        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Info("Unzipping the file ${zipFilepath} on ${machine.getName()}")

        } else {
            overallResult = false
            m_aasdk.Log.Error("Unzipping the file ${zipFilepath} failed on ${zipFilepath.getName()}" )
            return overallResult
        }

        ArrayList<String> commands = new ArrayList<String>()
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).password
        // commands to install postgres plugin
        commands.add("bash -c \"echo ${password} | sudo systemctl stop postgresql-14\" ")
        commands.add("bash -c \"echo ${password} | sudo cp  /Users/Interop/audit.so  /usr/pgsql-14/lib/ \" ")
        commands.add("bash -c \"echo ${password} | sudo cp  /Users/Interop/audit.control  /usr/pgsql-14/share/extension/ \" ")
        commands.add("bash -c \"echo ${password} | sudo cp  /Users/Interop/audit--1.0.sql  /usr/pgsql-14/share/extension/ \" ")
        commands.add("bash -c \"echo ${password} | ssudo sed -i '/#shared_preload_libraries/d' /var/lib/pgsql/14/data/postgresql.conf\" ")
        commands.add("bash -c \"echo ${password} | sudo cat << 'EOT' >>   /var/lib/pgsql/14/data/postgresql.conf\n" +
                "shared_preload_libraries = 'audit'\"")
        commands.add("bash -c \"echo ${password} | sudo systemctl start postgresql-14\" ")
        commands.each {
            m_aasdk.Log.Trace("executing command ${it} ON ${machine.getName()}")
            AResult cmdResult = machine.execute(it, 600)
            if(Constants.RESULT_TYPE.SUCCESS != cmdResult.ResultType) {
                m_aasdk.Log.Error("Unable to: ${it.toString()}")
                overallResult = false
                return  overallResult
            }
        }
        return overallResult
    }

    boolean installPostgreSql(Machine theMachine) {
        boolean overallResult = true
        String localShFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "Linux", "install_postgres.sh")
        // Update extracted destination directory in shell file
        File localShFile = new File(localShFilePath)
        if(!localShFile.exists()) {
            m_aasdk.Log.Error("localShFile file does not exist at ${localShFilePath}...")
            return false
        }
        m_aasdk.Log.Info("localShFile content: \n" + localShFile.text.toString())
        // Upload file to Linux machine
        String destinationFileName = "/Users/Interop/install_postgres.sh"
        m_aasdk.Log.Info("Moving install_postgres from " + localShFilePath + " to " + destinationFileName)
        theMachine.uploadFile(localShFilePath, destinationFileName)
        String theExecutable = "sudo bash \"${destinationFileName}\""
        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
        AResult executeOutcome = theMachine.execute(theExecutable, 2400, false)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${executeOutcome}")
        overallResult &= executeOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        return overallResult
    }

}
