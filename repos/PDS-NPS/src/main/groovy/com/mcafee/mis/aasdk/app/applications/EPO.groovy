package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.app.extensions.Extension
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.http.HttpBuilder
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.time.TimeCategory
import org.apache.commons.io.FileUtils
import org.apache.commons.io.FilenameUtils
import org.apache.commons.lang.StringUtils
import org.apache.commons.lang3.SystemUtils
import org.apache.http.conn.ConnectTimeoutException


import static com.mcafee.mis.aasdk.common.http.ContentType.TEXT
import static com.mcafee.mis.aasdk.common.http.Method.POST


/**
 * Deploy the EPO server
 */
class EPO extends Application {
    boolean GoldOnly = false
    protected String blsProxy
    protected int blsBuildId
    protected String epoVersion
    protected String drSnapshotLocation

    EPO(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        blsProxy = aasdk.Config.getBStarFQDN() + ":9099/BASR/v2.0/BLSProxy"
        blsBuildId = ali.blsBuildId
        if(ali.extraBuildAttributes != null && ali.extraBuildAttributes.containsKey("EPOVersion")){
            epoVersion = ali.extraBuildAttributes["EPOVersion"]
        }
        drSnapshotLocation = aasdk.Config.getUserParamItem("epoSettingsSnapshotLocation")
    }
    protected boolean deployEPOOnPrem(AppLayer appLayer, ArrayList<Machine> allMachines) {
        m_aasdk.Log.Info("Installing ePO OnPrem mode")
        Date overallStartTime = new Date()

        Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0]
        Machine dbMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DATABASE)[0]
        Credential mfsCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS)

        String epoInstallArgs = m_aasdk.Helper.getDefaultEpoInstallParams(m_aasdk.Config, mfsCreds, dbMachine, ePOMachine, m_aasdk.Config.getePOLicense())
        String ePODestinationDir = "${m_aasdk.Config.getAutomationDir()}\\Builds\\ePO\\"
        String installCommand = ePODestinationDir + "Setup.exe " + epoInstallArgs

        String fullSetupExePath = appLayer.downloadAppLayerItem(appLayerItem)
        String controllerUzippedDir = new File(fullSetupExePath).getParent()
        allMachines.each {
            Date startTime = new Date()
            // copy the installer
            if(!it.uploadDirectory(controllerUzippedDir, ePODestinationDir)) {
                m_aasdk.Log.Error("Unable to copy ePO installer on ${it.name}")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, controllerUzippedDir, it.getName())
            }

            // The ePO Silent Installer won't install necessary prereqs... so we have to do it ourselves.
            if(appLayerItem.version.startsWith("5")) {
                if(!installVCRedist(it,controllerUzippedDir,ePODestinationDir)){
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "VCREDIST", it.getName())
                }
            }

            String msOleDbFilePath = "\\Setup\\MSOLEDB\\msoledbsql_x64.msi"
            String msOleDbFile = ePODestinationDir + msOleDbFilePath

            if (it.fileExists(msOleDbFile)) {
                String oleDbInstallCmd = "msiexec /qn /i \"${msOleDbFile}\" IACCEPTMSOLEDBSQLLICENSETERMS=YES"
                AResult installResult = it.execute(oleDbInstallCmd, 3600, true)
                m_aasdk.Log.Info("MSOLEDB InstallCommand finished: Result: ${installResult}, exitCode: ${installResult.exitCode}")
                if(Constants.RESULT_TYPE.SUCCESS != installResult.ResultType || installResult.exitCode != 0) {
                    m_aasdk.Log.Error("Result: ${installResult}, exit code: ${installResult.exitCode}")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY, appLayerItem, it.getName())
                }
            }

            if(drSnapshotLocation != null) {
                if(!InstallDisasterRecoverySnapshot(ePOMachine, dbMachine)) {
                    m_aasdk.Log.Error("Unable to restore EPO Disater Recovery Snapshot from given file: " + drSnapshotLocation)
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY, appLayerItem, it.getName())
                }
            }

            // run installer
            m_aasdk.Log.Info("Running ePO installer on: ${it.name}")
            m_aasdk.Log.Trace("InstallCommand: ${installCommand}")
            AResult result = it.execute(installCommand, 3600, true)

            m_aasdk.Log.Info("InstallCommand finished: Result: ${result}, exitCode: ${result.exitCode}")
            if(Constants.RESULT_TYPE.SUCCESS != result.ResultType || result.exitCode != 0) {
                m_aasdk.Log.Error("Result: ${result}, exit code: ${result.exitCode}")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY, appLayerItem, it.getName())
            }

            Date stopTime = new Date()
            m_aasdk.Log.Info("Completed installing EPO on: ${it.name} in: ${TimeCategory.minus(stopTime, startTime)}")

            //verify ePO is fully up before attempting remote commands against it
            if(!verifyEPOIsFullyUp(it)){
                if(!restartEPOApplicationServer(it)){
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY,"ePO is not fully online, so we are unable to continue.",it.name)
                }
            }

            if(drSnapshotLocation != null) {
                removeAllSystemsFromSystemTree(it)
            }

            // AUTOMATIOO-11089: Set ServerName to 'epo.trellix.com'
            String targetPath = m_aasdk.Config.getAutomationDir() + "\\epoSoftwareServer.txt"
            File sqlFile = new File(targetPath)
            String sqlQuery = "Update EPOSoftwareCatalogServer SET ServerName=\'epo.trellix.com\', Port=443, debugFlags = 0, useSSL = 1"
            m_aasdk.Log.Debug("sqlquery to be run on ${dbMachine.name} is \n" + sqlQuery)
            sqlFile.write(sqlQuery)
            Credential dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)

            if(!dbMachine.uploadFile(sqlFile.getParent(), m_aasdk.Config.getAutomationDir(), sqlFile.name)) {
                m_aasdk.Log.Error("Unable to upload backup file from ${sqlFile} to ${sqlFile.name} on ${dbMachine.name}")
                return false
            }
            if(!Helper.executeSQLQuery(dbMachine, dbCreds, targetPath, getEpoDatabaseName((ePOMachine)))) {
                m_aasdk.Log.Error("Running sql command on ${dbMachine.name} to set EPOSoftwareCatalogServer name failed")
                return false
            }


            RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.name)
            AResult retVal = remoteCommands.UpdateServerTask("epo.default.pull.task", false)
            if(Constants.RESULT_TYPE.SUCCESS != retVal.ResultType) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, "UpdateServerTask", remoteCommands.hostname)
            }

            m_aasdk.Log.Info("Disaster Recovery Snapshot Server - Randomize Task Schedule")
            if(!remoteCommands.editEpoDisasterRecoverySnapshotTask()) {
                m_aasdk.Log.Warn("Failed to reschedulte task - Default - 1:59 AM daily.")
            }

            m_aasdk.Log.Info("Modify the Orion.properties file")
            if(!modifyOrionProperties(it)) {
                m_aasdk.Log.Error("modifyOrionProperties() is returning false")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY, appLayerItem, it.getName())
            }
        }

        Date overallStopTime = new Date()
        m_aasdk.Log.Info("Completed configuring EPO in: ${TimeCategory.minus(overallStopTime, overallStartTime)}")
        return true
    }
    protected boolean InstallDisasterRecoverySnapshot(Machine epoMachine, Machine sqlMachine) {
        if(drSnapshotLocation != null ) {
            try {
                m_aasdk.Log.Info("User parameter epoSettingsSnapshotLocation detected, attempting to install epo from disaster recovery snapshot from the file: ${drSnapshotLocation}")

                //We only support network share locations at this time
                if(!drSnapshotLocation.startsWith("\\\\")) {
                    m_aasdk.Log.Error("epoSettingsSnapshotLocation was in a unsupported format. Expected a fileshare url in format: \"\\\\0.0.0.0\\c\$\\\". epoSettingsSnapshotLocation: ${drSnapshotLocation}")
                    return false
                }

                //check if file exists, For now, it has to be within cleanlab and accessible from the c$ fileshare (not in an AD pod)
                File checkFile = new File(drSnapshotLocation)
                if(!checkFile.exists() ) {
                    m_aasdk.Log.Error("Could not find EPO DR Snapshot file at location: ${drSnapshotLocation}")
                    return false
                }

                String destinationFolder = "c:\\Program Files\\Microsoft SQL Server\\MSSQL15.MSSQLSERVER\\MSSQL\\Backup\\"
                String destinationZipFile = destinationFolder + checkFile.getName()

                Credential domainCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)
                String backupMachineDrive = drSnapshotLocation.split("\\\$")[0] + "\$"

                //Copy file to sql machine by adding fileshare to pc, and copying directly.
                String removeDrive = "(if exist p:\\ c:\\Windows\\system32\\net.exe use p: /delete)"
                String addDrive = "c:\\Windows\\system32\\net.exe use p: ${backupMachineDrive} /persistent:no /user:${this.appLayer.config.getDomain()}\\${domainCreds.username} ${domainCreds.password}"
                String copySnapshot = "copy \"p:${drSnapshotLocation.split("\\\$")[1]}\" \"${destinationZipFile}\" /Y"
                AResult res = sqlMachine.execute("${removeDrive} && ${addDrive} && ${copySnapshot}", 1000, true, 3, false)
                if(res.httpStatusCode != 200){
                    m_aasdk.Log.Error("Unable to copy epo backup file from drSnapshotLocation, Error: ${res.result}")
                    return false
                }

                if(sqlMachine.unzip(destinationZipFile, destinationFolder)) {
                    m_aasdk.Log.Info("epo backups location in ${sqlMachine.getName()} is ${destinationFolder} ")
                } else {
                    m_aasdk.Log.Error("Unable to unzip epo backup file")
                    return false
                }
                //restore backup files to db
                Credential dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)

                sqlMachine.listFiles("\"${destinationFolder}\"").each {
                    if(it.contains(".bak")) {
                        String databaseName = FilenameUtils.removeExtension(FilenameUtils.getName(it))

                        String sqlCmd = "sqlcmd -S localhost -U ${dbCreds.getUsername()} -P ${dbCreds.getPassword()} -Q \"RESTORE DATABASE ${databaseName} FROM DISK = N'${it}' WITH FILE = 1\""
                        AResult sqlCmdResult = sqlMachine.execute(sqlCmd, 300, true, 3, false)
                        if(sqlCmdResult.getExitCode() != 0) {
                            m_aasdk.Log.Error("Unable to restore EPO Database - cmdline_query=${sqlCmd} failed, stdOut=${sqlCmdResult.stdOut}")
                            return false
                        }

                        //rename db to match pod
                        String oldPodNumber = databaseName.split('_')[1].split('EPO')[0]
                        sqlCmd = "sqlcmd -S localhost -U ${dbCreds.getUsername()} -P ${dbCreds.getPassword()} -Q \"ALTER DATABASE ${databaseName} MODIFY NAME = ${databaseName.replace(oldPodNumber, this.appLayer.config.getPodNumber())}\""
                        sqlCmdResult = sqlMachine.execute(sqlCmd, 300, true, 3, false)
                        if(sqlCmdResult.getExitCode() != 0) {
                            m_aasdk.Log.Error("Unable to rename EPO Database - cmdline_query=${sqlCmd} failed, stdOut=${sqlCmdResult.stdOut}")
                            return false
                        }
                    }
                }
                //Fix database synonyms
                //synonyms that need to be fixed: "EPOEventsMT", "EPOEvents_CreateNewPartitionRange"
                String sqlCmd = "sqlcmd -S localhost -U ${dbCreds.getUsername()} -P ${dbCreds.getPassword()} -Q \"USE [${getEpoDatabaseName(epoMachine)}]; DROP SYNONYM [dbo].[EPOEventsMT]; CREATE SYNONYM [dbo].[EPOEventsMT] FOR [${getEpoDatabaseName(epoMachine)}_Events].[dbo].[EPOEvents];\""
                AResult sqlCmdResult = sqlMachine.execute(sqlCmd, 300, true, 3, false)
                if(sqlCmdResult.getExitCode() != 0) {
                    m_aasdk.Log.Error("Unable to fix synonym [dbo].[EPOEventsMT] - cmdline_query=${sqlCmd} failed, stdOut=${sqlCmdResult.stdOut}")
                }
                sqlCmd = "sqlcmd -S localhost -U ${dbCreds.getUsername()} -P ${dbCreds.getPassword()} -Q \"USE [${getEpoDatabaseName(epoMachine)}]; DROP SYNONYM [dbo].[EPOEvents_CreateNewPartitionRange]; CREATE SYNONYM [dbo].[EPOEvents_CreateNewPartitionRange] FOR [${getEpoDatabaseName(epoMachine)}_Events].[dbo].[EPOEvents_CreateNewPartitionRange];\""
                sqlCmdResult = sqlMachine.execute(sqlCmd, 300, true, 3, false)
                if(sqlCmdResult.getExitCode() != 0) {
                    m_aasdk.Log.Error("Unable to fix synonym [dbo].[EPOEvents_CreateNewPartitionRange] - cmdline_query=${sqlCmd} failed, stdOut=${sqlCmdResult.stdOut}")
                }
                return true
            } catch (IOException ex) {
                m_aasdk.Log.Error("Caught exception while trying to upload EPO disaster recovery snapshot: ", ex)
            }
            catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception while trying to restore EPO disaster recovery snapshot: ", ex)
            }
        }
        return false
    }
    private void removeAllSystemsFromSystemTree(Machine epoMachine) {
        String ePOUserName= Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS).username
        String ePOUserPassword = Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS).password //todo:: does this static reference work?

        Map usr = [:]
        usr.put("ePOUserName",ePOUserName)
        usr.put("ePOUserPassword",ePOUserPassword)
        usr.put("ePOPort", 8443)
        usr.put("ePOURL", epoMachine.fqdn)
        usr.put("isCloud", false)

        JsonSlurper cmdjson = new JsonSlurper()
        String jsonCommandPath = m_aasdk.getConfig().joinPaths(m_aasdk.getConfig().joinPaths(m_aasdk.getConfig().getProjectRoot(), "scripts", "EPO"), "delete-machines-all.json")
        File requestFile = new File(jsonCommandPath)

        def json = JsonOutput.prettyPrint(JsonOutput.toJson(usr+cmdjson.parse(requestFile)))
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, epoMachine.getName())

        try {
            remoteCommands.getConnectorService().handleJsonRequest(json)
            m_aasdk.Log.Info("removeAllSystemsFromSystemTree: Success")
        } catch (AssertionError e) {
            m_aasdk.Log.Info("removeAllSystemsFromSystemTree: Failed")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, appLayerItem, "AssertionError: " + e.getMessage())
            remoteCommands.getConnectorService().close()
            remoteCommands.getConnectorService().connectToePO()
        }
    }
    protected boolean modifyOrionProperties(Machine ePOMachine, String callerNameForLog = "EPO"){
        String resultText
        String orionFilePath
        int maxUploadSize = 1073741824

        m_aasdk.Log.Info("${callerNameForLog}: Setting new orion.upload.max.size value in orion.properties")
        orionFilePath = "c:\\Program Files (x86)\\McAfee\\ePolicy Orchestrator\\server\\conf\\orion"
        if(!ePOMachine.dirExists(orionFilePath)){
            orionFilePath = "c:\\Program Files (x86)\\Trellix\\ePolicy Orchestrator\\server\\conf\\orion"
        }


        m_aasdk.Log.Info("${callerNameForLog}: Downloading the orion.properties file")
        if(!ePOMachine.downloadFile(orionFilePath, m_aasdk.Config.getAutomationDir(),"orion.properties")){
            m_aasdk.Log.Error("${callerNameForLog}: Failed to download the orion.properties file")
            return false
        }

        resultText = new File(m_aasdk.Config.getAutomationDir() + "\\orion.properties").getText()
        int orionMaxSizeInt = 0
        String orionMaxSizeStr = ""

        try{
            // Just want to get the upload max size value
            orionMaxSizeStr = resultText.split("orion.upload.max.size=")[1]
            orionMaxSizeStr = orionMaxSizeStr.split("\\r?\\n")[0]

            orionMaxSizeInt = Integer.parseInt(orionMaxSizeStr)
        } catch (Exception e){
            m_aasdk.Log.Error("${callerNameForLog}: Unable to parse the orion.upload.max.size:", e)
        }

        if (orionMaxSizeInt < maxUploadSize){
            m_aasdk.Log.Trace("${callerNameForLog}: Current orion.upload.max.size = ${orionMaxSizeStr}. Will increase the size to ${maxUploadSize}")
            resultText = resultText.replace("orion.upload.max.size=${orionMaxSizeStr}", "orion.upload.max.size=${maxUploadSize}")
        } else{
            m_aasdk.Log.Info("${callerNameForLog}: Current orion.upload.max.size = ${orionMaxSizeStr}. No need to increase the file upload size")
            return true
        }

        if(!resultText.contains(maxUploadSize.toString())){
            m_aasdk.Log.Error("${callerNameForLog}: Failed to modify the orion.upload.max.size value")
            return false
        }

        File orionFile = new File("${m_aasdk.Config.getAutomationDir()}\\orion.properties")
        orionFile.write("")
        orionFile.setText(resultText)

        m_aasdk.Log.Info("${callerNameForLog}: Stopping EPO services to modify the orion.properties file")
        boolean stopEPOApplicationResult = stopEPOApplicationServer(ePOMachine)

        // We will need to stop all ePO services first before downloading the file and modify it
        if (!stopEPOApplicationResult){
            m_aasdk.Log.Error("${callerNameForLog}: Failed to stop EPO services")
            return false
        }

        m_aasdk.Log.Info("${callerNameForLog}: Uploading the orion.properties file")
        if(!ePOMachine.uploadFile(m_aasdk.Config.getAutomationDir(),orionFilePath, "orion.properties")){
            m_aasdk.Log.Error("${callerNameForLog}: Failed to upload the orion.properties file")
            return false
        }

        m_aasdk.Log.Info("${callerNameForLog}: Start EPO services after modifying the orion.properties file")
        boolean startEPOServerResult = startEPOApplicationServer(ePOMachine)
        if(!startEPOServerResult){
            m_aasdk.Log.Error("${callerNameForLog}: Could not start ePO services")
            return false
        }

        return true
    }

    boolean isEpoCuToolAssigned(AppLayer appLayer, ArrayList<Machine> allMachines) {
        m_aasdk.Log.Info("Running isEpoCuToolAssigned()...")
        boolean value =  false
        allMachines.each { theMachine ->
            theMachine.getDeploymentItems().each {oneDeploymentItem ->
                def items = m_aasdk.Config.getAppLayerItemsByDeploymentItem(oneDeploymentItem).find {oneItem -> oneItem.name.toUpperCase() == "EPOCUTOOLINSTALLBAT" || oneItem.name.toUpperCase() == "EPOCUTOOL"}
                if(items != null) {
                    value = true
                }
            }
        }
        return value
    }

    private static checkInMainExtensionsFirst(AppLayer appLayer, ArrayList<Machine> allMachines, List<String> installOrder) {
        m_aasdk.Log.Info("Running checkInMainExtensionsFirst()...")

        allMachines.each {theMachine ->
            ArrayList<Extension> extensions = appLayer.getExtensionDeployersForMachine(theMachine)
            ArrayList<Extension> extensionsToInstall = extensions.findAll{singleExtension -> installOrder.contains(singleExtension.appLayerItem.artifactId.toString())}
            extensionsToInstall.sort { singleExtension -> installOrder.indexOf(singleExtension.appLayerItem.artifactId.toString()) }
            extensionsToInstall.each { singleExtension ->
                m_aasdk.Log.Info("Extension to install: "+singleExtension.appLayerItem.name)
                m_aasdk.Log.Info("artifactId: "+singleExtension.appLayerItem.artifactId)
                boolean result = singleExtension.CheckIn()
                if(!result) {
                    Constants.FATAL_MESSAGE toUse = Constants.FATAL_MESSAGE.EPOEXTENSIONCHECKIN
                    if(null != singleExtension.suggestedFatal) {
                        m_aasdk.Log.Trace("Using suggestedFatal from CheckIn: ${firstInstall.suggestedFatal.id.toString()}")
                        toUse = singleExtension.suggestedFatal
                    }
                    String target = theMachine.name
                    if(!StringUtils.isEmpty(singleExtension.getFailureMessage())) {
                        target += " - " + singleExtension.getFailureMessage()
                    }
                    m_aasdk.Log.Fatal(toUse, singleExtension.appLayerItem.artifactId, target)
                }
            }
        }
    }

    private static deployEPOCUTool(AppLayer appLayer, ArrayList<Machine> allMachines) {
        // Find and install ePOCUTool if assigned to the ePO
        m_aasdk.Log.Info("Running deployEPOCUTool()...")
        allMachines.each { theMachine ->
            theMachine.getDeploymentItems().each {oneDeploymentItem ->
                ArrayList<AppLayerItem> items = m_aasdk.Config.getAppLayerItemsByDeploymentItem(oneDeploymentItem)
                items.each { oneItem ->
                    if(oneItem.deploymentType == Constants.DEPLOYMENT_TYPE.APPLICATION && (oneItem.name.toUpperCase() == "EPOCUTOOLINSTALLBAT" || oneItem.name.toUpperCase() == "EPOCUTOOL")) {
                        //it.name.toUpperCase() == "EPOCUTOOL" || it.name.toUpperCase() == "EPOCUTOOLINSTALLBAT"
                        EPO application = appLayer.getDeployerLoader().GetApplicationForAppLayerItem(oneItem) as EPO
                        m_aasdk.Log.Info("Start EPO CU Tool install...")
                        if(!application.Install()) {
                            m_aasdk.Log.Error("EPO CU Tool install failed...")
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, "Failed to install EPOCUTOOL.")
                        } else {
                            //report epo version after CU update to bls
                            application.recordEPOVersion()
                        }
                    }
                }
            }
        }
    }

    private static checkInExtentions(AppLayer appLayer, ArrayList<Machine> allMachines, List<String> mainExtensions) {
        allMachines.each { theMachine ->
            ArrayList<Extension> extensions = appLayer.getExtensionDeployersForMachine(theMachine)
            extensions.removeIf{ singleExtension -> mainExtensions.contains(singleExtension.appLayerItem.artifactId.toString()) }
            extensions.each {
                String timingName = "CheckinExtension ${it.appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${it.appLayerItem.artifactId} ${it.appLayerItem.artifactVBP}"
                boolean result = false
                try {
                    m_aasdk.Log.StartTiming(timingName)
                    result = it.CheckIn()
                    if(!result) {
                        Constants.FATAL_MESSAGE toUse = Constants.FATAL_MESSAGE.EPOEXTENSIONCHECKIN
                        if(null != it.suggestedFatal) {
                            m_aasdk.Log.Trace("Using suggestedFatal from CheckIn: ${it.suggestedFatal.id.toString()}")
                            toUse = it.suggestedFatal
                        }
                        String target = theMachine.name
                        if(!StringUtils.isEmpty(it.getFailureMessage())) {
                            target += " - " + it.getFailureMessage()
                        }
                        m_aasdk.Log.Fatal(toUse, it.appLayerItem.artifactId, target)
                    }
                } catch(Exception ex){
                    m_aasdk.Log.Error("Caught exception checking in extension ", ex)
                } finally {
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("CheckinExtension", timingName, result, theMachine.machineInfo, it.appLayerItem)
                }
                timingName = "ConfigureExtension ${it.appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${it.appLayerItem.artifactId} ${it.appLayerItem.artifactVBP}"
                try {
                    m_aasdk.Log.StartTiming(timingName)
                    result = it.Configure()
                    if(!result) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, it.appLayerItem.artifactId, theMachine.name)
                    }
                } catch(Exception ex){
                    m_aasdk.Log.Error("Caught exception configuring extension", ex)
                } finally {
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("Configure", timingName, result, theMachine.machineInfo, it.appLayerItem)
                }
            }
        }
    }

    private checkInPackages(AppLayer appLayer, ArrayList<Machine> allMachines) {
        ArrayList<AppLayerItem> allPackages = m_aasdk.Config.getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE.PACKAGE)
        ArrayList<AppLayerItem> forSkipping = new ArrayList<AppLayerItem>()
        ArrayList<Package> toBeCheckedIn = new ArrayList<Package>()

        m_aasdk.Log.Info("PACKAGES - ALL: ${allPackages.collect{it.artifactIdAndVbp}}")
        allPackages.each { onePack ->
            if(appLayer.appLayerHelper.getMachinesForAppLayerItem(onePack).size() == 0) {
                forSkipping.add(onePack)
            } else {
                toBeCheckedIn.add(appLayer.deployerLoader.GetPackageDeployerForAppLayerItem(onePack, allMachines))
            }
        }
        m_aasdk.Log.Info("PACKAGES - SKIPPED: ${forSkipping.collect{it.artifactIdAndVbp}}")

        m_aasdk.Log.Info("PACKAGES - CHECKED: ${toBeCheckedIn.collect{it.appLayerItem.artifactIdAndVbp}}")
        toBeCheckedIn.each { onePackage ->
            allMachines.each { ePOMachine ->
                String timingName = "CheckinPackage ${onePackage.appLayerItem.name} ${ePOMachine.machineInfo.masterVM} ${ePOMachine.machineInfo.osLanguage.getId()} ${onePackage.appLayerItem.artifactId} ${onePackage.appLayerItem.artifactVBP}"
                boolean result = false
                try {
                    m_aasdk.Log.StartTiming(timingName)
                    result = onePackage.CheckIn()
                    if(!result) {
                        onePackage.addFailedMachine(ePOMachine)
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOPACKAGECHECKIN, onePackage.appLayerItem.artifactIdAndVbp, onePackage.failedMachines)
                    }
                } catch (Exception ex) {
                    m_aasdk.Log.Error("Caught exception checking in package", ex)
                } finally {
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("CheckinPackage", timingName, result,ePOMachine.machineInfo, onePackage.appLayerItem)
                }
            }
        }
    }

    boolean doInstall() {
        boolean result = true
        if (m_aasdk.Config.isOnPrem()) {
            if(machineList.size() == 0) {
                m_aasdk.Log.Warn("No ePO machines were provided to deployEPOOnPrem(). Skipping ePO install.")
                return true
            }

            if (deployEPOOnPrem(appLayer, machineList)) {
                m_aasdk.Log.Info("EPO Deployed successfully")
                recordEPOVersion()
            } else {
                m_aasdk.Log.Error("EPO failed to deploy")
                return false
            }

            machineList.each {
                EPORemoteCommands remoteCommand = new EPORemoteCommands(m_aasdk, it.name)
                if(!remoteCommand.updateProxySettings()) {
                    m_aasdk.Log.Error("We couldn't update proxy settings for what ever reason, VSE pull dats can fail!!")
                }
            }
            if(!remoteCommand.updateProxySettings()){
                m_aasdk.Log.Error("We couldn't update proxy settings for what ever reason, VSE pull dats can fail!!")
            }

            // Force some extensions to get installed first
            // Extension list - TEF, MISDevTools, MA Extensions and EUA Extension
            // This is because some builds of ePOCUTool do not work with the extensions present on the base ePO
            List<String> mainExtensionsList = new ArrayList<>()
            if(drSnapshotLocation == null) {
                mainExtensionsList.add("Test")
            }
            mainExtensionsList.add("misdevtools")
            mainExtensionsList.add("EPOAGENTMETA")
            mainExtensionsList.add("EndpointUpgradeAssistant")
            checkInMainExtensionsFirst(appLayer, machineList, mainExtensionsList)


            //Uninstall contentFeed extension before ePOCUTool install (JIRA-11553)
            machineList.each {
                EPORemoteCommands remoteCommand = new EPORemoteCommands(m_aasdk, it.name)
                if(!remoteCommand.UninstallExtension("contentfeed")) {
                    m_aasdk.Log.Error("We couldn't uninstall content feed extension.")
                }
            }

            // Check if ePOCUTool needs to be installed
            if(isEpoCuToolAssigned(appLayer, machineList)) {
                deployEPOCUTool(appLayer, machineList)
            }

            machineList.each {
                //verify ePO is fully up before attempting remote commands against it.  Reboot if necessary
                if(!verifyEPOIsFullyUp(it)){
                    m_aasdk.Log.Warn("ePO is not fully up! Try to recover through an epo reboot")
                    if(!it.rebootAndWaitForNra()) { //restartEPOApplicationServer(it)){
                        m_aasdk.Log.Error("ePO is not functional! Unable to continue.")
                        return false
                    }
                    if (!verifyEPOIsFullyUp(it)) {
                        m_aasdk.Log.Error("ePO is not fully up! Unable to continue.")
                        return false
                    }
                }

                // Get the Software Product List, including PCL (Product Compatibility List) from external Trellix server
                // AUTOMATIOO-11141  update the software product list (including PCL) AFTER epocutool installation
                //  It appears epocutool can damage ePO PCL files or ingested PCL information.
                //  If this runs before epocutool is installed, we see ePO reject new extensions that are perfectly allowable according to the PCL.
                EPORemoteCommands remoteCommand = new EPORemoteCommands(m_aasdk, it.name)
                if(!remoteCommand.downloadSoftwareProductList()) {
                    m_aasdk.Log.Warn("downloadSoftwareProductList failed on ${it.name}, catalog and PCL maybe out-of-date!")
                }
            }

            // Check if ePOCUTool needs to be installed
            if(isEpoCuToolAssigned(appLayer, machineList)) {
                // Uninstall and reinstall TEF to fix ePOCUTool 18 problems
                // This is a work-around for AUTOMATIOO-11607
                machineList.each {
                    m_aasdk.Log.Info("Uninstall TEF extension after ePOCUTool install.")
                    EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.name)
                    String resp = remoteCommands.RunRemoteCommandWithoutConnector("ext.uninstall?UID=Test")
                    if(!StringUtils.contains(resp, "OK:")) {
                        m_aasdk.Log.Error("We couldn't uninstall TEF extension. Empty response.")
                    } else {
                        m_aasdk.Log.Info(resp.toString())
                        //Reinstall TEF
                        List<String> reinstallExtensionsList = new ArrayList<>()
                        reinstallExtensionsList.add("Test")
                        checkInMainExtensionsFirst(appLayer, machineList, reinstallExtensionsList)
                    }
                }
            }

            // Per meeting on February 6th, we're not gonna create snapshots after EPO installation anymore
            //appLayer.getOSLayer().createSnapshot(appLayer.getConfig().getVersionBuildPackage("EPO"))
            // Check in extensions
            checkInExtentions(appLayer, machineList, mainExtensionsList)

            //applayer.validate extensions
            machineList.each {
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.name)
                Extension extension
                String fullExtensionListFromEpo = remoteCommands.ExtensionList().result
                appLayer.config.getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE.EXTENSION).each { appLayerItem ->
                    extension = appLayer.getExtensionDeployerForAppLayerItem(appLayerItem,null)
                    if(!extension.Validate(fullExtensionListFromEpo)) {
                        extension.m_errorMessages.each { msg->
                            m_aasdk.Log.Info("${msg}")
                        }
                    }
                }
                remoteCommands.deleteRepository("McAfeeFtp")
            }

            checkInPackages(appLayer, machineList)
            // set MA plicy to call home every 5 minutes
            //Validate package dpeloyment
            machineList.each {
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.name)
                Package packageClass
                appLayer.config.getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE.PACKAGE).each {appLayerItem ->
                    packageClass = appLayer.deployerLoader.GetPackageDeployerForAppLayerItem(appLayerItem, null)
                    if(!packageClass.Validate()) {
                        packageClass.m_errorMessages.each {msg ->
                            m_aasdk.Log.Info("${msg}")
                        }
                    }
                }
                remoteCommands.setMAAsciInterval(5)

                //Enable update master repository server task and run it
                AResult retVal = remoteCommands.UpdateServerTask("epo.default.pull.task", true)
                if(Constants.RESULT_TYPE.SUCCESS != retVal.ResultType) {
                    m_aasdk.Log.Error("Enabling server task Update Master Repository failed")
                }
                if(!remoteCommands.runServerTaskByName("epo.default.pull.task")) {
                    m_aasdk.Log.Error(" EPOClass: running server task Update Master Repository failed")
                } else {
                    m_aasdk.Log.Info("EPOClass: running server task Update Master Repository worked fine ")
                }
            }
        }
        m_aasdk.Log.Info("doInstall() ${result}")
        return result
    }

    public boolean setLogLevel(Machine ePOMachine, String logLevel) {
        boolean overallResult = false
        Map<String, Integer> logLevels = new HashMap<>()
        logLevels.put("debug", 8)
        logLevels.put("info", 7)
        logLevels.put("warn", 6)
        logLevels.put("error", 5)
        logLevel = logLevel.toLowerCase()

        if(logLevels.containsKey(logLevel)) {
            overallResult = true
            overallResult &= setLogLevelInConfig(ePOMachine, logLevel)
            overallResult &= setLogLevelInRegistry(ePOMachine, logLevels.get(logLevel))
            overallResult &= setLogSizeInRegistry(ePOMachine, 64)
            return overallResult
        }
        return overallResult
    }

    private boolean setLogLevelInRegistry(Machine ePOMachine, int logLevel) {
        boolean overallResult = true
        ArrayList<String> logLevelCmds = new ArrayList<String>()
        logLevelCmds.add("REG ADD \"HKLM\\SOFTWARE\\WOW6432Node\\Network Associates\\ePolicy Orchestrator\" /v LogLevel /t REG_DWORD /d ${logLevel} /f")
        logLevelCmds.add("REG ADD \"HKLM\\SOFTWARE\\WOW6432Node\\McAfee\\ePolicy Orchestrator\" /v LogLevel /t REG_DWORD /d ${logLevel} /f")
        logLevelCmds.each { cmd ->
            AResult result = ePOMachine.execute(cmd, 5, true)
            m_aasdk.Log.Debug("Executing cmd ${cmd} returned: ${result}")
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Warn("Failed to execute cmd: ${cmd} successfully. Result: ${result}")
                overallResult &= false
            }
        }
        return overallResult
    }

    private boolean setLogSizeInRegistry(Machine ePOMachine, int logSizeInMB) {
        boolean overallResult = true
        ArrayList<String> logSizeCmds = new ArrayList<String>()
        logSizeCmds.add("REG ADD \"HKLM\\SOFTWARE\\WOW6432Node\\Network Associates\\ePolicy Orchestrator\" /v LogSize /t REG_DWORD /d ${logSizeInMB} /f")
        logSizeCmds.add("REG ADD \"HKLM\\SOFTWARE\\WOW6432Node\\McAfee\\ePolicy Orchestrator\" /v LogSize /t REG_DWORD /d ${logSizeInMB} /f")
        logSizeCmds.each { cmd ->
            AResult result = ePOMachine.execute(cmd, 5, true)
            m_aasdk.Log.Debug("Executing cmd ${cmd} returned: ${result}")
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Warn("Failed to execute cmd: ${cmd} successfully. Result: ${result}")
                overallResult &= false
            }
        }
        return overallResult
    }

    private boolean setLogLevelInConfig(Machine ePOMachine, String logLevel) {
        boolean overallResult = true
        m_aasdk.Log.Info("Uploading SetEPOLogLevel.ps1 to ${ePOMachine.getName()}")
        ePOMachine.uploadFile(m_aasdk.getConfig().projectRoot + "/appLayer", "C:/Automation", "SetEPOLogLevel.ps1")
        m_aasdk.Log.Info("Executing SetEPOLogLevel.ps1 to set log level to ${logLevel}")
        AResult result = ePOMachine.execute("powershell -ExecutionPolicy Unrestricted -File C:\\Automation\\SetEPOLogLevel.ps1 ${logLevel}", 10, true)
        m_aasdk.Log.Debug("Executing SetEPOLogLevel.ps1 returned: ${result}")
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            overallResult = false
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "SetEPOLogLevel.ps1", ePOMachine.getName())
        }
        return overallResult
    }

    // This is to just solely starting the EPO service with the assumption that the service has been stopped
    public boolean startEPOApplicationServer(Machine ePOMachine) {
        return restartEPOApplicationServer(ePOMachine, false)
    }

    public boolean restartEPOApplicationServer(Machine ePOMachine, boolean stopServicesFirst = true) {
        /*
         * Restart the Tomcat (ePO Application Server) service for changes to take effect immediately.
         * However, note that changes take effect within five minutes by default, even without restarting this service.
         * Stopping the "McAfee ePolicy Orchestrator 5.9.1 Application Server" service will also stop "McAfee ePolicy Orchestrator 5.9.1 Server" service.
         */
        String verb = stopServicesFirst ? "restart" : "start"
        boolean result =  appLayer.restartEPOApplicationServer(ePOMachine, stopServicesFirst)

        if(result){
            if(!verifyEPOIsFullyUp(ePOMachine)){
                m_aasdk.Log.Warn("Unable to verify if ePO is fully up")
                return false
            }
        } else {
            m_aasdk.Log.Warn("Unable to ${verb} ePO services")
            return false
        }
        return true
    }

    protected boolean verifyEPOIsFullyUp(Machine ePOMachine){

        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.name)
        long maxTimeoutMS = Constants.secondsToMilliseonds(300)
        long elapsedTimeoutMS = 0
        m_aasdk.Log.Info("verifying that epo services are up")
        boolean epoServicesAreUp = false
        while (!epoServicesAreUp && elapsedTimeoutMS < maxTimeoutMS) {
            epoServicesAreUp = verifyEPOServicesAreUp(ePOMachine)
            if (!epoServicesAreUp) {
                elapsedTimeoutMS += Constants.secondsToMilliseonds(15)
                if (elapsedTimeoutMS < maxTimeoutMS) {
                    Thread.sleep(Constants.secondsToMilliseonds(15))
                } else {
                    m_aasdk.Log.Error("EPO Services are not up.  This may be fatal, but will defer to the caller")
                    return false
                }
            }
        }

        maxTimeoutMS = Constants.secondsToMilliseonds(300)
        elapsedTimeoutMS = 0

        m_aasdk.Log.Info("checking epo core.get-status to ensure we have dB connectivity and plugins are initialized")
        String resp = remoteCommands.RunRemoteCommandWithoutConnector("core.get-status")
        while((resp.isEmpty() || !(resp.toLowerCase().contains("init:true ok,") ^ resp.toLowerCase().contains("\"init-status\":\"ok\"") ))&& elapsedTimeoutMS < maxTimeoutMS) {
            m_aasdk.Log.Debug("ePO get-status is not returning init:true ok OR init-statu:ok, sleeping 15 seconds")
            Thread.sleep(Constants.secondsToMilliseonds(15))
            resp = remoteCommands.RunRemoteCommandWithoutConnector("core.get-status")
            elapsedTimeoutMS += Constants.secondsToMilliseonds(15)
        }
        if(!resp.toLowerCase().contains("init:true ok,") ^ resp.toLowerCase().contains("\"init-status\":\"ok\"")){
            m_aasdk.Log.Warn("core.get-status is not returning true after ${maxTimeoutMS} millisenconds.")
            return false
        }


        //if we are doing a disaster recovery install, we don't really care if all the plugins come back up correctly.
        if(drSnapshotLocation == null) {
            m_aasdk.Log.Info("Waiting for all ePO plugins to be started") //this could be a problem for disaster recovery pods that have a lot of plugins. Some plugins may come back as 'imcompatable'
            maxTimeoutMS = Constants.secondsToMilliseonds(300)
            elapsedTimeoutMS = 0
            resp = remoteCommands.RunRemoteCommandWithoutConnector("core.list-plugins")
            while((resp.isEmpty() || resp.toLowerCase().contains("stopped")) && elapsedTimeoutMS < maxTimeoutMS) {
                m_aasdk.Log.Debug("Not all ePO plugins have been started, sleeping 15 seconds")
                Thread.sleep(Constants.secondsToMilliseonds(15))
                resp = remoteCommands.RunRemoteCommandWithoutConnector("core.list-plugins")
                elapsedTimeoutMS += Constants.secondsToMilliseonds(15)
            }
            if(resp.toLowerCase().contains("stopped")){
                m_aasdk.Log.Warn("core.list-plugins are not all started after ${maxTimeoutMS} millisenconds.")
                return false
            }
        }

        // Commenting out the below code as part of AUTOMATIOO-10936,
        // seems checking core.list-plugins would be enough to check if epo is fully up
        /* m_aasdk.Log.Info("Waiting for scheduler engine to be running")
        maxTimeoutMS = Constants.secondsToMilliseonds(300)
        elapsedTimeoutMS = 0
        resp = remoteCommands.RunRemoteCommandWithoutConnector("scheduler.getEngineStatus")
        while((resp.isEmpty() || !resp.toLowerCase().contains("is running:       true")) && elapsedTimeoutMS < maxTimeoutMS) {
            m_aasdk.Log.Debug("ePO scheduler engine has not started, sleeping 15 seconds")
            Thread.sleep(Constants.secondsToMilliseonds(15))
            resp = remoteCommands.RunRemoteCommandWithoutConnector("scheduler.getEngineStatus")
            elapsedTimeoutMS += Constants.secondsToMilliseonds(15)
        }
        if(!resp.toLowerCase().contains("is running:       true")){
            m_aasdk.Log.Warn("scheduler engine has not started after ${maxTimeoutMS} millisenconds.")
            return false
        } */

        return true
    }

    public boolean installVCRedist(Machine machine, String sourceDir, String destDir) {

        // The ePO Silent Installer won't install necessary prereqs... so we have to do it ourselves.
        ArrayList<String> vcRedist = new ArrayList<String>()
        String unzippedSetupDir = sourceDir + "\\Setup"
        m_aasdk.Log.Info("debug ${unzippedSetupDir}")

        if(!machine.isMachineNewerThan(Constants.OSVERSION.WIN2K16)) {
            if(new File(unzippedSetupDir + "\\VCRedist\\vcredist_x86.exe").exists()) {
                m_aasdk.Log.Debug("Installing vc unknown version in ${machine.name}")
                vcRedist.add("\"${destDir}\\Setup\\VCRedist\\vcredist_x86.exe\" /Q")
            }
            if(!machine.isGivenVcRedistInstalled(2008, Constants.BITNESS.X32)) {
                if(new File(unzippedSetupDir + "\\VC08Redist\\vcredist_x86.exe").exists()) {
                    m_aasdk.Log.Debug("Installing vc 2008 x64 in ${machine.name}")
                    vcRedist.add("\"${destDir}\\Setup\\VC08Redist\\vcredist_x86.exe\" /qb")
                }
            }
            if(!machine.isGivenVcRedistInstalled(2008, Constants.BITNESS.X64)) {
                if(new File(unzippedSetupDir + "\\VC08Redist\\vcredist_x64.exe").exists()) {
                    m_aasdk.Log.Debug("Installing vc 2008 x64 in ${machine.name}")
                    vcRedist.add("\"${destDir}\\Setup\\VC08Redist\\vcredist_x64.exe\" /qb")
                }
            }
        }
        if(!machine.isGivenVcRedistInstalled(2010, Constants.BITNESS.X32)) {
            if(new File(unzippedSetupDir + "\\VC10Redist\\vcredist_x86.exe").exists()) {
                m_aasdk.Log.Debug("Installing vc 2010 x86 in ${machine.name}")
                vcRedist.add("\"${destDir}\\Setup\\VC10Redist\\vcredist_x86.exe\" /passive /norestart")
            }
        }
        if(!machine.isGivenVcRedistInstalled(2010, Constants.BITNESS.X64)) {
            if(new File(unzippedSetupDir + "\\VC10Redist\\vcredist_x64.exe").exists()) {
                m_aasdk.Log.Debug("Installing vc 2010 x64 in ${machine.name}")
                vcRedist.add("\"${destDir}\\Setup\\VC10Redist\\vcredist_x64.exe\" /passive /norestart")
            }
        }
        if(!(machine.isGivenVcRedistInstalled(2015, Constants.BITNESS.X32, true))) {
            if(new File(unzippedSetupDir + "\\VC15Redist\\VC_redist.x86.exe").exists()) {
                m_aasdk.Log.Debug("Installing vc 2015 x86 in ${machine.name}")
                vcRedist.add("\"${destDir}\\Setup\\VC15Redist\\VC_redist.x86.exe\" /install /passive /norestart")
            }
        }
        if(!(machine.isGivenVcRedistInstalled(2015, Constants.BITNESS.X64, true))) {
            if(new File(unzippedSetupDir + "\\VC15Redist\\VC_redist.x64.exe").exists()) {
                m_aasdk.Log.Debug("Installing vc 2015 x64 in ${machine.name}")
                vcRedist.add("\"${destDir}\\Setup\\VC15Redist\\VC_redist.x64.exe\" /install /passive /norestart")
                vcRedist.add("\"${destDir}\\Setup\\VC15Redist\\VC_redist.x64.exe\" /repair /passive /norestart")
            }
        }
        if(!(machine.isGivenVcRedistInstalled(2013, Constants.BITNESS.X32, true))) {
            if(new File(unzippedSetupDir + "\\VC13Redist\\vcredist_x86.exe").exists()) {
                m_aasdk.Log.Debug("Installing vc 2013 x86 in ${machine.name}")
                vcRedist.add("\"${destDir}\\Setup\\VC13Redist\\vcredist_x86.exe\" /install /passive /norestart")
            }
        }
        if(!(machine.isGivenVcRedistInstalled(2013, Constants.BITNESS.X64, true))) {
            if(new File(unzippedSetupDir + "\\VC13Redist\\vcredist_x64.exe").exists()) {
                m_aasdk.Log.Debug("Installing vc 2013 x64 in ${machine.name}")
                vcRedist.add("\"${destDir}\\Setup\\VC13Redist\\vcredist_x64.exe\" /install /passive /norestart")
                vcRedist.add("\"${destDir}\\Setup\\VC13Redist\\vcredist_x64.exe\" /repair /passive /norestart")
            }
        }
        if(new File(unzippedSetupDir + "\\SQLNativeClient\\sqlncli_x64.msi").exists()) {
            vcRedist.add("msiexec /i \"${destDir}\\Setup\\SQLNativeClient\\sqlncli_x64.msi\" /qn IACCEPTSQLNCLILICENSETERMS=YES")
        }

        boolean overAllResult = true
        m_aasdk.Log.Info("debug:: ${vcRedist}")
        vcRedist.each {cmd ->
            m_aasdk.Log.Trace("VCRedist: ${cmd}")
            AResult result = machine.execute(cmd, 90, true)
            if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                m_aasdk.Log.Error("Result: ${result}")
                overAllResult = false
            }
        }
        return overAllResult
    }

    //Based on the epo version, there are two different possible service names for each service.
    //In Q4'2022, ePO was rebranded to Trellix and service names were changed.  For each service,
    //see if the old named service exists and use that name if it does.  If it doesn't exist, try
    //the new Trellix name.  This behavior is the same for each of the three services
    // (Tomcat, Apache, event parser)
    static String getTomcatServiceName(Machine ePOMachine) {
        String epoApplicationName = ePOMachine.getServiceName("MCAFEETOMCAT")
        if (epoApplicationName == null || epoApplicationName.isEmpty()) {
            epoApplicationName = ePOMachine.getServiceName("EPOTOMCAT")
        }
        return epoApplicationName
    }

    static String getApacheServiceName(Machine ePOMachine) {
        String epoServiceName = ePOMachine.getServiceName("MCAFEEAPACHE")
        if (epoServiceName == null || epoServiceName.isEmpty()) {
            epoServiceName = ePOMachine.getServiceName("EPOAHAPACHE")
        }
        return epoServiceName
    }

    static String getParserServiceName(Machine ePOMachine) {
        String epoEventParserServiceName = ePOMachine.getServiceName("MCAFEEEVENTPARSER")
        if (epoEventParserServiceName == null || epoEventParserServiceName.isEmpty()) {
            epoEventParserServiceName = ePOMachine.getServiceName("EPOEVENTPARSER")
        }
        return epoEventParserServiceName
    }

    static boolean getMobileServiceName(Machine ePOMachine) {
        return ePOMachine.getServiceName("MobilePluginService")
    }

    static String getEpoDatabaseName(Machine ePOMachine){
        return "EPO_${ePOMachine.name}"
    }
    protected boolean verifyEPOServicesAreUp(Machine ePOMachine) {
        boolean servicesUp=false

        String epoApplicationName = getTomcatServiceName(ePOMachine)
        if (epoApplicationName == null || epoApplicationName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo Tomcat service")
            return false
        } else {
            m_aasdk.Log.Info("epo Tomcat service name is ${epoApplicationName} here")
        }

        String epoServiceName = getApacheServiceName(ePOMachine)
        if (epoServiceName == null || epoServiceName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo Apache service")
            return false
        } else {
            m_aasdk.Log.Info("epo Apache service name is ${epoServiceName} here")
        }

        String epoEventParserServiceName = getParserServiceName(ePOMachine)
        if (epoEventParserServiceName == null || epoEventParserServiceName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo event parser service")
            //Event parser may not be present and, if it's not there, we can't verify it's running.  Other (older) code paths accept absence of event parser.
            //Do not fail this path.
        } else {
            m_aasdk.Log.Info("epo event parser service name is ${epoEventParserServiceName} here")
        }

        ArrayList<String> checkEPOServices = new ArrayList<String>()

        checkEPOServices.add("sc query \"${epoServiceName}\"")
        checkEPOServices.add("sc query \"${epoApplicationName}\"")

        if (epoEventParserServiceName != null && !epoEventParserServiceName.isEmpty()) {
            checkEPOServices.add("sc query \"${epoEventParserServiceName}\"")
        }

        int retries=0
        int maxRetries=2
        while(!servicesUp && retries < maxRetries) {
            servicesUp = true
            checkEPOServices.each {cmd ->
                AResult result = ePOMachine.execute(cmd, 180, true)
                m_aasdk.Log.Debug("Executing cmd ${cmd} returned: ${result.properties.toMapString()}")
                if((result.ResultType != Constants.RESULT_TYPE.SUCCESS || !result.finished)) {
                    m_aasdk.Log.Warn("Failed to successfully execute on ePO Service, cmd: '${cmd}', exitCode: ${result.exitCode}, Finished: ${result.finished}")
                    servicesUp = false
                } else if (result.exitCode == 0 && result.toString().contains("RUNNING")){
                    m_aasdk.Log.Info("ePO service cmd: '${cmd}' found service is RUNNING")
                } else {
                    servicesUp = false
                    m_aasdk.Log.Warn("ePO service cmd: '${cmd}' resulted in ${result.toString()}")
                }
            }
            if (!servicesUp) {
                Thread.sleep(Constants.secondsToMilliseonds(15))
                retries++
            }
        }

        if (!servicesUp) {
            m_aasdk.Log.Error("EPO Services are not all running.  EPO is not ready.")
        }
        return servicesUp
    }

    protected boolean stopEPOApplicationServer(Machine ePOMachine) {
        /*
        * Restart the Tomcat (ePO Application Server) service for changes to take effect immediately.
        * However, note that changes take effect within five minutes by default, even without restarting this service.
        * Stopping the "McAfee ePolicy Orchestrator 5.9.1 Application Server" service will also stop "McAfee ePolicy Orchestrator 5.9.1 Server" service.
        */

        boolean overallResult = false
        int failureCount = 0

        m_aasdk.Log.Info("Stopping epo services.")

        String epoApplicationName = getTomcatServiceName(ePOMachine)
        if (epoApplicationName == null || epoApplicationName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo application service (Tomcat)")
            return false
        } else {
            m_aasdk.Log.Debug("epo application name is ${epoApplicationName} here")
        }

        String epoServiceName = getApacheServiceName(ePOMachine)
        if (epoServiceName == null || epoServiceName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo Apache service")
            return false
        } else {
            m_aasdk.Log.Debug("epo service name is ${epoServiceName} here")
        }

        String epoEventParserServiceName = getParserServiceName(ePOMachine)
        if (epoEventParserServiceName == null || epoEventParserServiceName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo event parser service")
            //return false is not used here because we skip the event parser if it doesn't exist.
        } else {
            m_aasdk.Log.Debug("epo event parser service name is ${epoEventParserServiceName} here")
        }

        String epoMobilePluginServiceName = getMobileServiceName(ePOMachine)
        if (epoMobilePluginServiceName == null || epoMobilePluginServiceName.isEmpty()) {
            m_aasdk.Log.Warn("Could not locate epo mobile plugin service")
        } else {
            m_aasdk.Log.Debug("ePO Application name for McafeeMobilePluginService is : ${epoMobilePluginServiceName}")
        }

        ArrayList<String> restartEPOServices = new ArrayList<String>()

        restartEPOServices.add("net stop \"${epoServiceName}\" /Y")
        restartEPOServices.add("net stop \"${epoApplicationName}\" /Y")

        if (epoEventParserServiceName != null && !epoEventParserServiceName.isEmpty()) {
            restartEPOServices.add("net stop \"${epoEventParserServiceName}\" /Y")
        }

        //In some scenarios we are getting back a null or a random 4 digit num or random gibberish in case of localisation VMs. This will ensure the net stop cmd is not run in those scenarios
        if (StringUtils.isNotEmpty(epoMobilePluginServiceName) && epoMobilePluginServiceName.toLowerCase().contains("mobilepluginservice")){
            restartEPOServices.add("net stop \"${epoMobilePluginServiceName}\" /Y")
        }

        int maxRetries = 20
        int retries = 0

        m_aasdk.Log.Trace("commands are  ${restartEPOServices}")

        restartEPOServices.each {cmd ->
            boolean success = false
            while(!success && retries < maxRetries) {
                AResult result = ePOMachine.execute(cmd, 180, true)
                m_aasdk.Log.Debug("Executing cmd ${cmd} returned: ${result.properties.toMapString()}")
                if((result.ResultType != Constants.RESULT_TYPE.SUCCESS || !result.finished)) {
                    m_aasdk.Log.Warn("Failed to successfully execute on ePO Service, cmd: ${cmd}, exitCode: ${result.exitCode}, Finished: ${result.finished}")
                    success = false
                } else {
                    //exitcode 0: successful action
                    //exitcode 2: action generated error, but a code message content may still indicate a successful action
                    //   (this could happen on retries where command has not finished on 1st attempt but finished before subsequent attempts with error.
                    //For "net start", if output message contains "2182", this means the service has already been started
                    //For "net stop", if output message contains "3521", this means the service is not started

                    if (result.exitCode == 0 || (result.exitCode == 2 && result.toString().contains("3521"))) {
                        m_aasdk.Log.Trace("Successfully executed cmd on ePO Service, cmd: ${cmd}, exitCode: ${result.exitCode}")
                        success = true
                    } else {
                        m_aasdk.Log.Trace("Waiting on completion of cmd on ePO service, cmd: ${cmd}, exitCode: ${result.exitCode}")
                    }
                }
                retries++

                if(!success) {
                    Thread.sleep(Constants.secondsToMilliseonds(15))
                }
            }
            if(!success) {
                failureCount++
            }
            retries = 0
        }

        if(failureCount == 0) {
            overallResult = true
        }

        return overallResult
    }

    protected void recordEPOVersion(){
        //if epo version doesn't exist in pbj, then we need to report what version the build installs to BLS
        if(epoVersion == null){
            //get version from db
            def res = Helper.epoDatabaseTableQueryWithResults(m_aasdk, "dbo.EPOInstalledUpdates", "UpdateID", null)
            if(res == null){
                m_aasdk.Log.Warn("Unable to send epo version to bls")
                return
            }
            epoVersion = res.keySet().toArray()[0].toString()

            //post to bls
            m_aasdk.Log.Info("post to bls")

            try {
                String url = "https://${blsProxy}/Builds/${blsBuildId}/Attributes/EPOVersion"
                HttpBuilder http = new HttpBuilder("${url}",true)
                http.request(POST, TEXT) {
                    delegate.body = epoVersion
                    delegate.response.success = {resp ->
                        if(resp.statusLine && resp.statusLine.statusCode != 200) {
                            m_aasdk.Log.Error("${blsProxy}/Builds/${blsBuildId}/Attributes/epoVersion was not successful: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}")
                        }
                    }
                }
            } catch(HttpResponseException ex) {
                m_aasdk.Log.Error("${blsProxy}/Builds/${blsBuildId}/Attributes/epoVersion - Unexpected response error: ${ex.statusCode}", ex)
            } catch (ConnectTimeoutException ex) {
                m_aasdk.Log.Error("${blsProxy}/Builds/${blsBuildId}/Attributes/epoVersion -ConnectTimeoutException", ex)
            } catch (Exception ex) {
                m_aasdk.Log.Error("${blsProxy}/Builds/${blsBuildId}/Attributes/epoVersion -Unexpected exception", ex)
            }
            m_aasdk.Log.Info("Successfully posted epo version to bls for buildId: ${blsBuildId}")
        }
    }
    public static void runDisaterRecoveryTask(Core aasdk, Machine epoMachine) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk, epoMachine.name)
        setDisasterRecoveryPassphrase(aasdk, epoMachine)
        if(!remoteCommands.runServerTaskByName("dr.snapshot.server.task") ) {
            throw new Exception("Error encountered while trying to run the disaster recovery snapshot task")
        }
        if(!remoteCommands.waitForAllServerTasks()){
            throw new Exception("Error: Disaster Recovery snapshot task did not complete in the timeout window")
        }
    }
    public static void setDisasterRecoveryPassphrase(Core aasdk, Machine epoMachine) {
        String ePOUserName= Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS).username
        String ePOUserPassword = Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS).password

        Map usr = [:]
        usr.put("ePOUserName",ePOUserName)
        usr.put("ePOUserPassword",ePOUserPassword)
        usr.put("ePOPort", 8443)
        usr.put("ePOURL", epoMachine.fqdn)
        usr.put("isCloud", false)

        String jsonCommandPath = Helper.joinPaths(SystemUtils.IS_OS_LINUX, Config.getProjectRoot(), "scripts", "EPO", "set-dr-passphrase.json")
        File requestFile = new File(jsonCommandPath)

        HashMap pathPhraseJson = m_aasdk.Config.parseJsonFromFile(new File(requestFile))
        String disasterPass = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPO_DISASTER_RECOVERY).password
        pathPhraseJson.replace("drKeystorePassword", disasterPass)
        pathPhraseJson.replace("confirmPassword", disasterPass)

        def json = JsonOutput.prettyPrint(JsonOutput.toJson(usr+pathPhraseJson))
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk, epoMachine.getName())

        try {
            remoteCommands.getConnectorService().handleJsonRequest(json)
            //m_aasdk.Log.Info("setDisasterRecoveryPassphrase: Success") //TODO::Don't leave this here when you commit
        } catch (AssertionError e) {
            remoteCommands.getConnectorService().close()
            throw new Exception("Error encountered while trying to set the disaster recovery passphrase: " + e.getMessage())
        }
    }
}
