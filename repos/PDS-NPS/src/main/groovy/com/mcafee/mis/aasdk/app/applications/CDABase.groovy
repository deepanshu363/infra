package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.remoting.SmbFilesTwo

/**
 * Created by psankara on 10/12/2017.
 */
class CDABase extends Application {
    CDABase(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)

    }

    protected long sleepBeforeUpload = 5000
    protected int retries = 1
    protected boolean skipServiceStartup = false
    protected String serviceName = null
    protected String installationDir = null
    protected String executablePath = null
    protected ROLE_TYPE roleType = ROLE_TYPE.INTEROPJMS

    protected int externalJmsPort = 9090
    protected static int caasPort = 9098

    boolean doInstall() {
        boolean overallResult = true
        if(machineList.size() > 0) {
            machineList.each {theMachine ->
                if (null != theMachine && theMachine.role == roleType) {
                    if(!installApplication(theMachine)) {
                        m_aasdk.Log.Error("Installation of application on ${theMachine} failed")
                        overallResult = false
                    } else {
                        m_aasdk.Log.Info("doInstall() of ${appLayerItem.artifactIdAndVbp} was successful")
                    }
                }
            }
        }
        return overallResult
    }

    boolean doUpgrade(Machine machine) {
        return false
    }

    String getApplicationSourceDir() {
        String applicationPath = appLayer.downloadAppLayerItem(appLayerItem)
        return new File(applicationPath).getParent()
    }


    boolean installApplication(Machine machine) {
        m_aasdk.Log.Info("installApplication() ${appLayerItem.artifactIdAndVbp}")

        m_aasdk.Log.Trace("applayer item name is ${appLayerItem.name}")
        m_aasdk.Log.Trace("applayer item ArtifactId is ${appLayerItem.artifactId}")

        String sourceDir = getApplicationSourceDir()

        String serviceExists = "sc query state= all | findstr /C:\"SERVICE_NAME: ${serviceName}\""

        m_aasdk.Log.Debug("executing command ${serviceExists}")
        AResult res = machine.execute(serviceExists, 450, true)
        m_aasdk.Log.Trace("result is ${res} and ${res.result}")
        //Interop tool gets in to a weird state , to overcome that we need to stop service
        // delete it and then create service again
        if((res.ResultType == Constants.RESULT_TYPE.SUCCESS) && (res.result.toString().contains(serviceName))) {
            m_aasdk.Log.Debug("result is ${res.result}")
            if(!machine.stopService(serviceName)) {
                m_aasdk.Log.Warn("Failed in stopping service ${serviceName}, doing a reboot")
                machine.rebootAndWaitForNra()
                if(!machine.stopService(serviceName, 180)) {
                    m_aasdk.Log.Error("Failed to stop service after rebooting")
                    return false
                } else {
                    if (m_aasdk.Config.getPodType() != Constants.POD_TYPE.CDA_UPGRADE) {
                        if(!machine.deleteService(serviceName)) {
                            m_aasdk.Log.Error("Failed deleting service after rebooting")
                            return false
                        }
                    }
                }
            } else {
                if (m_aasdk.Config.getPodType() != Constants.POD_TYPE.CDA_UPGRADE) {
                    m_aasdk.Log.Info("Succeeded in stopping service ${serviceName} ")
                    if(!machine.deleteService(serviceName)) {
                        m_aasdk.Log.Error("failed deleting service")
                        return false
                    }
                }
            }

        }

        if(sleepBeforeUpload > 0) {
            m_aasdk.Log.Trace("Sleeping for ${sleepBeforeUpload} before proceeding with application install")
            Thread.sleep(sleepBeforeUpload)
        }

        m_aasdk.Log.Trace("ApplayerItem path is ${getApplicationSourceDir()}")
        machine.overwriteExisting = true
        m_aasdk.Log.Info("Uploading ${sourceDir} to ${installationDir}")
        if(!machine.uploadDirectory(sourceDir, installationDir)) {
            m_aasdk.Log.Error("Uploading directory ${sourceDir} to ${installationDir} failed")
        } else {
            if (m_aasdk.Config.getPodType() != Constants.POD_TYPE.CDA_UPGRADE) {
                if(!machine.createService(serviceName, executablePath, "CDA-${serviceName}", "delayed-auto", true)) {
                    m_aasdk.Log.Error("Failed in creating service ")
                    return false
                }
            }

            /*if (serviceName.toUpperCase().contains("BLS")) {
                // work around for BLS not sharing ports like a good windows service exclude all IPv4 from http.sys
                if(!machine.execute("netsh http add iplisten ipaddress=::", 300, true)) {
                    m_aasdk.Log.Error("Failed to clear the ports for BLS ${serviceName}")
                    return false
                }
                // start the service
                if(!machine.startService(serviceName)) {
                    m_aasdk.Log.Error("Failed starting service ${serviceName}")
                    return false
                }
                // add IPv4 back in(otherwise ePortal won't listen on IPv4)
                if(!machine.execute("netsh http delete iplisten ipaddress=::", 300, true)) {
                    m_aasdk.Log.Error("Failed to clear the ports for BLS ${serviceName}")
                    return false
                }
            } else {*/

            int maxAttempts = 3
            int attempt = 1

            while (attempt <= maxAttempts) {
                if (machine.startService(serviceName)) {
                    m_aasdk.Log.Info("Successfully started service ${serviceName}")
                    return true
                }
                m_aasdk.Log.Error("Failed starting service ${serviceName} on attempt ${attempt}")
                attempt++

                if (attempt <= maxAttempts) {
                    Thread.sleep(60000) // wait 1min
                }
            }
            return false
        }
        return true
    }

    protected Machine getDbMachine() {
        ArrayList<Machine> jmsMachines = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.INTEROPJMS)
        ArrayList<Machine> dbMachines = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.DATABASE)
        Machine dbMachine
        if (!dbMachines.isEmpty()) {
            dbMachine = dbMachines.first()
        } else {
            dbMachine = jmsMachines.first()
        }
        return dbMachine
    }

    boolean executeSQLQuery(String sqlPath, String dbName = "master", boolean ePortalUser = false, int timeOut = 600){
        Machine dbMachine = getDbMachine()
        Credential dbCreds
        if(ePortalUser){
            dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALDATABASE)
        } else {
            dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
        }

        return Helper.executeSQLQuery(dbMachine, dbCreds, sqlPath, dbName, timeOut)
    }

    protected String getBackUpFileName(String dirName, String searchText) {

        String backUpFileName = null
        String fqdn = "beamislib01.${m_aasdk.Config.getCorpzoneDomain()}"
        Credential corpzoneCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICE)
        m_aasdk.Log.Trace("Using CORPZONE credentials ${corpzoneCreds.username} and ${corpzoneCreds.password}")
        SmbFilesTwo files = new SmbFilesTwo(fqdn, corpzoneCreds.domain, corpzoneCreds.username, corpzoneCreds.password, m_aasdk)
        String backupDirectory = m_aasdk.Config.getAutomationDir()
        ArrayList backupFileNames = files.remoteFileList(dirName, files)
        m_aasdk.Log.Info("backup filenames are ${backupFileNames}")

        //Example name  - CDAPRODBEA_Bls_FULL_20171027_000015.bak, split this name, take 3rd and 4th element and combine
        //20171027_000015 and sort on this names to get the latest backup file
        Map<String, String> fileNames = [:]
        backupFileNames.each {file ->
            m_aasdk.Log.Info("Filenames are ${file}")
            if(file.toString().contains(searchText)) {
                def list = file.toString().split("_")
                fileNames.put(list[3] + list[4].replace(".bak", ""), file.toString())
            }
        }
        fileNames.each {k, v -> println "${k}:${v}"}
        String keyName = fileNames.keySet().sort().last()//take the greatest
        if(fileNames[keyName] != null) {
            backUpFileName = backupDirectory + "\\${fileNames[keyName]}"
        }

        if(!files.downloadFile(dirName, m_aasdk.Config.getAutomationDir(), new File(backUpFileName).name)) {
            m_aasdk.Log.Error("Downloading backup directory failed")
            return null
        }

        return backUpFileName
    }

    boolean updateService(Machine machine, singleExecutable = true){
        String applicationPath = appLayer.downloadAppLayerItem(appLayerItem)
        String sourceDir = new File(applicationPath).getParent()

        m_aasdk.Log.Info("Stopping the service before updating the bits")
        if(!machine.stopService(serviceName)){
            //Restart the machine and try stopping the services one last time
            machine.rebootAndWaitForNra(1200)
            if (!machine.stopService(serviceName)) {
                m_aasdk.Log.Error("Failed to stop service ${serviceName}")
                return false
            }
        }

        if(sleepBeforeUpload > 0) {
            // lets wait a few seconds and then try to delete the .exe file to make sure we have permissions
            m_aasdk.Log.Trace("Sleeping for ${sleepBeforeUpload} milliseconds before proceeding.")
            Thread.sleep(sleepBeforeUpload)
        }
        while(machine.fileExists(executablePath) && singleExecutable && retries > 0) {
            if(!machine.deleteFile(executablePath)) {
                m_aasdk.Log.Error("Failed to delete the .exe for the service ${serviceName}")
                m_aasdk.Log.Error("Unable to upgrade the service because the .exe is still in use or we don't have permissions")
            }
            if(machine.fileExists(executablePath)) {
                m_aasdk.Log.Error("Sleep for ${sleepBeforeUpload} ms and retry")
                Thread.sleep(sleepBeforeUpload)
                retries--
            }
        }

        // copy configs and bits
        if(machine.OSType == Constants.OSTYPE.WINDOWS) {
            if(!machine.uploadDirectory(sourceDir, installationDir)) {
                m_aasdk.Log.Error("Failed to upgrade the binaries for the service ${serviceName}")
                m_aasdk.Log.Error("uploading directory ${sourceDir} to ${installationDir} failed")
                return false
            }
        } else if (machine.OSType == Constants.OSTYPE.LINUX){
            if(singleExecutable) {
                if(!machine.getNra().uploadFile(applicationPath, executablePath)) {
                    m_aasdk.Log.Error("Failed to upgrade the binary for the service ${serviceName}")
                    m_aasdk.Log.Error("uploading file ${applicationPath} to ${executablePath} failed")
                    return false
                }
            } else{
                String zipFile = applicationPath.substring(applicationPath.lastIndexOf('\\')+1)
                if(!machine.getNra().uploadFile(applicationPath, "${executablePath}/${zipFile}")) {
                    m_aasdk.Log.Error("Failed to upload appLayerItem ${appLayerItem} to /tmp folder on ${machine}")
                    return false
                }

                String cmd = "unzip -o ${executablePath}/${zipFile} -d ${installationDir}  -x config/index.js"
                AResult result = machine.executeAsync(cmd,120)
                if(result.ResultType != Constants.RESULT_TYPE.SUCCESS){
                    m_aasdk.Log.Error("Failed to unzip ${executablePath}/${zipFile} to ${installationDir}")
                    return false
                }
            }
        }

        // restart service
        if(!skipServiceStartup) {
            m_aasdk.Log.Info("Starting the service after updating the bits")
            if(!machine.startService(serviceName)){
                m_aasdk.Log.Error("Failed to restart service ${serviceName}")
                return false
            }
        }
        return true
    }

    boolean backupDatabase(Machine machine, String database){

        String backupLocation = "c:\\cda_upgrade_backup\\SQL_backups\\"
        if(!machine.dirExists(backupLocation)) {
            AResult result = machine.execute("mkdir ${backupLocation}", 600, true)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("failed to create SQL backup folder: ${backupLocation}.")
                return false
            }
        }

        String targetPath = m_aasdk.Config.getAutomationDir() + "\\sqlBackup_${database}.txt"
        File sqlFile = new File(targetPath)
        String sqlQuery = "USE master;\n" +
                "GO\n" +
                "BACKUP DATABASE ${database}\n" +
                "TO DISK = '${backupLocation}${database}_full.bak'\n" +
                "WITH FORMAT,\n" +
                "MEDIANAME = 'Z_SQLServerBackups',\n" +
                "NAME = 'Full Backup of ${database}'," +
                "COMPRESSION;\n" +
                "GO"

        m_aasdk.Log.Debug("sqlquery is \n" + sqlQuery)
        sqlFile.write(sqlQuery)
        if(!machine.uploadFile(sqlFile.parent, m_aasdk.Config.getAutomationDir(), sqlFile.name))
        {
            m_aasdk.Log.Error("Unable to upload sql file ${targetPath} to db server")
            return false
        }
        boolean ePortalUser = false
        if(database == "MISPortal" || m_aasdk.Config.isStageOrProdUpgrade()){
            ePortalUser = true
        }

        if(!executeSQLQuery(targetPath,"master", ePortalUser, 1500 )) {
            m_aasdk.Log.Error("database backup failed")
            return false
        }
        return true
    }

    boolean backupAppFolder(Machine theMachine, sourcePath){
        //if backup folder exists and it was not created today, then remove it before backup copy
        if(theMachine.OSType == Constants.OSTYPE.WINDOWS) {
            AResult ret = theMachine.execute("forfiles /D -1 /P c:\\cda_upgrade_backup /C \"cmd /c echo @fname\"", 600, true)
            String backupFolder = "c:\\cda_upgrade_backup\\${appLayerItem.name}_upgrade_backup\\"
            m_aasdk.Log.Info("performing app backup to ${backupFolder}")
            if(theMachine.dirExists(backupFolder)) {
                if(ret.result.toString().contains("${appLayerItem.name}_upgrade_backup")) {
                    boolean bResult = theMachine.deleteDirectory(backupFolder)
                    if(!bResult) {
                        m_aasdk.Log.Error("failed to remove old ${appLayerItem.name} backup folder ${backupFolder}.")
                        return false
                    }
                } else {
                    return true
                }
            }
            AResult result = theMachine.execute("xcopy ${sourcePath} ${backupFolder} /S /V /E", 1800, true)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("failed to backup ${appLayerItem.name} folder ${backupFolder}.")
                return false
            }
        } else if(theMachine.OSType == Constants.OSTYPE.LINUX){
            String backupFolder = "/tmp/cda_upgrade_backup/${appLayerItem.name}_upgrade_backup"
            //find /tmp/cda_upgrade_backup/* -mtime +0 -type d
            //rm -rf /tmp/cda_upgrade_backup/CAAS_upgrade_backup/
            AResult ret = theMachine.execute("bash -c \"find /tmp/cda_upgrade_backup/* -mtime +0 -type d\"", 600, false,3,false)
            m_aasdk.Log.Info("performing app backup to ${backupFolder}")
            if(ret.result.toString().contains("${appLayerItem.name}_upgrade_backup")) {
                boolean bResult = theMachine.deleteDirectory(backupFolder)
                if(!bResult) {
                    m_aasdk.Log.Error("failed to remove old ${appLayerItem.name} backup folder ${backupFolder}.")
                    return false
                }
            }
            //mkdir -p /tmp/cda_upgrade_backup/CAAS_upgrade_backup && cp /opt/Interop/*.* /tmp/cda_upgrade_backup/CAAS_upgrade_backup/
            AResult result = theMachine.execute("bash -c \"mkdir -p ${backupFolder} && cp -R ${sourcePath} ${backupFolder}\"", 600, false,3,false)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("failed to backup ${appLayerItem.name} folder ${backupFolder}.")
                return false
            }
        }
        return true
    }

    String getDeployedVersion() {
        String deployVersion = ""
        if (null != executablePath) {
            machineList.each { machine ->
                // need \\ for the path so just do a replace
                String getVersionCommand = "wmic datafile where name=\"${executablePath.replace("\\", "\\\\")}\" get Version /value"
                AResult result = machine.execute(getVersionCommand, 300, true)
                deployVersion = result.result.toString().trim().tokenize("=").getAt(1)
                m_aasdk.Log.Info("${appLayerItem.name}: getDeployedVersion() on machine ${machine} returned ${deployVersion}")
            }
        }
        return deployVersion
    }

    String getServiceName() {
        return serviceName
    }

    boolean getStatus() {
        return true
    }

    boolean doValidate(){
        return true
    }

    boolean enterMaintenanceMode() {
        return true
    }

    boolean exitMaintenanceMode() {
        return true
    }

}
