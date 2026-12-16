package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.DeploymentTimings
import com.mcafee.mis.aasdk.common.database.MicrosoftSQL
import com.mcafee.mis.aasdk.os.Machine
import org.apache.commons.lang.StringUtils

class SQLServerExe extends Application {
    SQLServerExe(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }


    DeploymentTimings deploymentTimings = new DeploymentTimings()

    boolean doInstall() {
        machineList.each {oneMachine ->
            String timingName = "Install ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result = true
            try {
                // start timing
                m_aasdk.Log.StartTiming(timingName)
                deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, "group")

                m_aasdk.Log.Info("MASTERVM version is ${oneMachine.machineInfo.masterVM}")
                if(oneMachine.machineInfo.masterVM.toString().toUpperCase() == "DB12VS"){
                    m_aasdk.Log.Info("We already have SQLServer installed in this base VM ${oneMachine.machineInfo.masterVM}")
                    return true
                }

                if(!InstallSQLServer(oneMachine, appLayerItem)) {
                    result = false
                    m_aasdk.Log.Error("Installation of SQL server failed")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.SQLDEPLOY, appLayerItem, oneMachine.getName())
                }

                deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, "group")
                m_aasdk.Log.Info("Application Install:${m_aasdk.Log.formatMilliseconds(deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPLICATION_INSTALL))}")
            } catch(Exception e) {
                result = false
                m_aasdk.Log.Info("Exception inside Database():" + e.message)
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.SQLDEPLOY, "Exception during install", oneMachine.name)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, oneMachine.machineInfo, appLayerItem)
            }
        }

        return true
    }

    boolean doConfigure() {
        return true
    }

    protected boolean InstallSQLServer(Machine sqlMachine, AppLayerItem appLayerItem) {

        boolean AcceptSQLterms = true //Using this to figure out if we need special paramters for installing service pack

        //Hope is this fixes the occasional error during sql installation: Computer must be trusted for
        // delegation and the current user account must be configured to allow delegation will be fixed
        String gpUpdate = "gpupdate /force"
        m_aasdk.Log.Info("Executing ${gpUpdate} on ${sqlMachine.getName()}")
        AResult theAsyncReturn = sqlMachine.executeAsync(gpUpdate, 3000, true)

        AResult initialResult = theAsyncReturn
        m_aasdk.Log.Info("Waiting for machine ${sqlMachine.getName()} to finish PID ${initialResult.getPID()}")
        AResult installOutcome = sqlMachine.waitForExecuteAsync(initialResult.getPID(), initialResult.getStartTime(), 3000)
        m_aasdk.Log.Debug(installOutcome)
        m_aasdk.Log.Info("Finished executing ${gpUpdate} on ${sqlMachine.getName()}")
        if(installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Info("Running ${gpUpdate} succeeded")
        } else {
            m_aasdk.Log.Error("Running ${gpUpdate} failed")
            return false
        }


        //Take care of the prereqs
        m_aasdk.Log.Info("debug:: ${appLayerItem.name} and ${appLayerItem.version}")
        if(appLayerItem.name.toUpperCase().contains("SQLEXPRESS") && appLayerItem.version.startsWith("2012") && sqlMachine.OSVersion == Constants.OSVERSION.WIN2K8R2){
            if(!installDotNetFrameworkOn2k8r2(sqlMachine)){
                m_aasdk.Log.Error("Installing dotnetframework failed for ${appLayerItem}")
                return false
            }
        }

        m_aasdk.Log.Debug("InstallSQLServer()" + appLayerItem.name + ":::" + appLayerItem.version)
        if((appLayerItem.name.toUpperCase().contains("SQLSERVER") && appLayerItem.version.startsWith("2008")) ||
                (appLayerItem.name.toUpperCase().contains("SQLEXPRESS") && appLayerItem.version.startsWith("2008R2"))){
            if(!installDotNetFrameworkOn2k8r2(sqlMachine)){
                m_aasdk.Log.Error("Installing dotnetframework failed for ${appLayerItem}")
                return false
            }
            AcceptSQLterms = false
        }

        if((appLayerItem.name.toUpperCase().contains("SQLSERVER") && appLayerItem.version.startsWith("20082"))){
            AcceptSQLterms = true
        }

        m_aasdk.Log.Info("Installing sql server ${appLayerItem} on ${sqlMachine}")
        String cacheLocation = m_aasdk.Config.getCaasFQDNEx(m_aasdk.Config.getJqmFqdn(), sqlMachine.machineInfo.ipStack)
        String SQLConfigDir = "${m_aasdk.Config.getAutomationDir()}\\SQL"

        String executableName = appLayerItem.path.toString()
        String cacheZipName = new File(executableName).getParent()
        m_aasdk.Log.Info("Executable fileName is ${executableName}")

        String cacheSQLFileLocation = m_aasdk.Helper.sanitizeRemotePath("${cacheLocation}\\${appLayerItem.relativeCacheFolder()}")
        String pathToSQL = cacheSQLFileLocation + "\\${cacheZipName}"

        //Connect to the netshare
        if(!sqlMachine.connectToShare(cacheLocation, Constants.CREDENTIAL_TYPE.CACHE)) {
            m_aasdk.Log.Warn("Connecting to share ${cacheLocation} failed")
            return false
        }

        m_aasdk.Log.Info("Download SQL file from cache: ${pathToSQL}")
        String copyCommand = "XCOPY /E /I /Y ${pathToSQL} ${SQLConfigDir}\\"
        AResult result = sqlMachine.execute(copyCommand, 3000, true)
        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS && sqlMachine.fileExists("${SQLConfigDir}\\${cacheZipName}")) {
            m_aasdk.Log.Info("Copying ${cacheZipName} from ${cacheSQLFileLocation} to ${SQLConfigDir} succeeded. Result: ${result}")
        } else {
            m_aasdk.Log.Error("Copying ${cacheZipName} from ${cacheSQLFileLocation} to ${SQLConfigDir} failed. Result: ${result}")
            return false
        }

        if(!sqlMachine.disconnectShare(cacheLocation)) {
            m_aasdk.Log.Warn("Deleting the connection to ${cacheLocation} failed")
        }

        //Copy the zip file and extract
        m_aasdk.Log.Trace("Unzipping  ${SQLConfigDir}\\${cacheZipName}")
        if(!sqlMachine.unzip("${SQLConfigDir}\\${cacheZipName}", SQLConfigDir)) {
            m_aasdk.Log.Error("Extracting zip from  ${cacheZipName}  to ${SQLConfigDir}")
            return false
        } else {
            m_aasdk.Log.Info("Unzipping ${cacheZipName} to ${SQLConfigDir} succeeded")
        }

        String srcConfig = getConfigReady(SQLConfigDir, sqlMachine)
        m_aasdk.Log.Info("config file path is ${srcConfig}")

        String tgtConfig = SQLConfigDir + "\\${new File(srcConfig).name}"
        // Upload the config file
        if(!sqlMachine.uploadFile(srcConfig, tgtConfig)) {
            m_aasdk.Log.Error("Unable to copy SQL config ${srcConfig} file to ${sqlMachine.name}")
            return false
        }

        //Install prereqs for SQL 2012 and SQL 2014 on a 2k12 Server
        //We bundle the product zip with dotnet exe
        if(((appLayerItem.name.toUpperCase().contains("SQLSERVER")) && appLayerItem.version.startsWith("2014")) ||
                ((appLayerItem.name.toUpperCase().contains("SQLSERVER")) && appLayerItem.version.startsWith("2012"))) {
            if(!installDotNetFrameworkOn2k12(sqlMachine,"${SQLConfigDir}\\dotnetfx35setup.exe")){
                m_aasdk.Log.Error("Installing dotframework for SQL server 14 failed")
                return false
            } else {
                m_aasdk.Log.Info("Installing dotframework for SQL server 14 passed")
            }

            //AcceptSQLterms = true
        }

        String installCommand
        m_aasdk.Log.Info("attrs are ${appLayerItem.attrs}")
        boolean ret = false
        appLayerItem.attrs.each {
            if(it.toUpperCase().contains("IACCEPTSQLSERVERLICENSETERMS")) {
                ret = true
            }
        }
        if(ret) {
            installCommand = "${SQLConfigDir}\\${new File(executableName).name}  /Q /IACCEPTSQLSERVERLICENSETERMS /ConfigurationFile=${SQLConfigDir}\\ConfigurationFile.ini "
        } else {
            installCommand = "${SQLConfigDir}\\${new File(executableName).name}  /Q  /ConfigurationFile=${SQLConfigDir}\\ConfigurationFile.ini "
        }

        //run SQL installer
        m_aasdk.Log.Debug("SQLConfigDir is ${SQLConfigDir} and filename is ${executableName}")
        m_aasdk.Log.Info("Running SQLInstallCommand: ${installCommand}")
        result = sqlMachine.execute(installCommand, 21000, true)
        if(result.exitCode == 3010 || result.exitCode == 0) {
            m_aasdk.Log.Info("SQL server installation succeeded with exit code: ${result.exitCode}")
            if(!StringUtils.isEmpty(result.OutputFile)) {
                String logfileName = new File(result.OutputFile).name
                String fullPath = m_aasdk.Helper.joinPaths(m_aasdk.Config.getLogDirectory(), sqlMachine.getName(), logfileName)
                m_aasdk.Log.Trace("Full Result file is here: ${fullPath}")
            } else {
                m_aasdk.Log.Trace("Full Result: ${result}")
            }
        } else {
            m_aasdk.Log.Error("SQL server installation failed with exit code: ${result.exitCode}")
            m_aasdk.Log.Trace("Full Result: ${result}")
            return false
        }

        // Add domain user to sysadmin role is necessary
        boolean postSuccess = m_aasdk.Config.postProvisionDatabaseMachine(sqlMachine, true)
        if(!postSuccess) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, "Unable to add domain user as sysadmin")
        }

        //Install service pack if it exists
        m_aasdk.Log.Info("installer file path is " + SQLConfigDir +"\\ServicePack")

        String servicePackPath = SQLConfigDir +"\\ServicePack"
        if(sqlMachine.dirExists(servicePackPath)){
           if(!installServicePack(sqlMachine,servicePackPath, AcceptSQLterms)){
                m_aasdk.Log.Error("Installing service pack failed")
                return false
            }
        }

        // If the current OS is not in English, then we shall localize the SQL Server
        if (sqlMachine.getOSLanguage() != Constants.OSLANGUAGE.ENGLISH){
            Constants.Localization localizedSql = Constants.Localization.getLocalizationEnum(sqlMachine.getOSLanguage().toString())


            // SQL commands are being executed through the sql tunnel, then reboot the sql server machine to apply the changes
            Credential dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)

            String langSqlCommand = "USE [master]" + System.lineSeparator()
            langSqlCommand += "EXEC sp_configure 'default language', ${localizedSql.getLangId()}" + System.lineSeparator()
            langSqlCommand += "RECONFIGURE" + System.lineSeparator()

            // Enabling 'advanced options' to modify default full-text language
            String enableAdvOption = "USE [master]" + System.lineSeparator()
            enableAdvOption += "EXEC sp_configure 'show advanced options', 1 " + System.lineSeparator()
            enableAdvOption += "RECONFIGURE" + System.lineSeparator()

            String fullTextSqlCommand = "EXEC sp_configure 'default full-text language', ${localizedSql.getLcid()}" + System.lineSeparator()
            fullTextSqlCommand += "RECONFIGURE" + System.lineSeparator()

            String fullTextValidate = "EXEC sp_configure 'default full-text language'" + System.lineSeparator()

            // Disabling 'advanced options' to prevent users from doing any modification
            String disableAdvOption = "USE [master]" + System.lineSeparator()
            disableAdvOption += "EXEC sp_configure 'show advanced options', 0" + System.lineSeparator()
            disableAdvOption += "RECONFIGURE" + System.lineSeparator()

            MicrosoftSQL sqlTunnel = new MicrosoftSQL(m_aasdk.Log, sqlMachine.getIPAddress(), "master", dbCreds.getUsername(), dbCreds.getPassword())

            int rowsUpdated
            HashMap configList

            // Localizing 'default language' and performing verification
            rowsUpdated = sqlTunnel.executeUpdate(langSqlCommand)
            configList = sqlTunnel.executeQuery("EXEC sp_configure 'default language'")
            if(null != configList){
                if (configList["1"]["config_value"] != localizedSql.getLangId()){
                    m_aasdk.Log.Error("'default language' doesn't match")
                    m_aasdk.Log.Error("Localized LangID: ${localizedSql.getLangId()}, actual LangID: ${configList["1"]["config_value"]}")
                    return false
                }
            }

            // Localizing 'default full-text language' and performing verification
            rowsUpdated = sqlTunnel.executeUpdate(enableAdvOption)
            rowsUpdated = sqlTunnel.executeUpdate(fullTextSqlCommand)
            configList = sqlTunnel.executeQuery(fullTextValidate)
            if(null != configList){
                if (configList["1"]["config_value"] != localizedSql.getLcid()){
                    m_aasdk.Log.Error("'default full-text language' doesn't match")
                    m_aasdk.Log.Error("Localized LCID: ${localizedSql.getLcid()}, actual LCID: ${configList["1"]["config_value"]}")
                    return false
                }
            }
            rowsUpdated = sqlTunnel.executeUpdate(disableAdvOption)

            // Localizing the current user's 'default language' and perform verification
            String alterSaUserCommand = "ALTER LOGIN ${dbCreds.getUsername()} WITH DEFAULT_LANGUAGE = \"${localizedSql.getSqlLanguageName()}\""

            String alterSaUserValidate = "SELECT default_language_name" + System.lineSeparator()
            alterSaUserValidate += "FROM sys.sql_logins" + System.lineSeparator()
            alterSaUserValidate += "WHERE name = '${dbCreds.getUsername()}'" + System.lineSeparator()

            rowsUpdated = sqlTunnel.executeUpdate(alterSaUserCommand)
            configList = sqlTunnel.executeQuery(alterSaUserValidate)
            if(null != configList){
                if (configList["1"]["default_language_name"] != localizedSql.getSqlLanguageName()){
                    m_aasdk.Log.Error("'default language' for current user doesn't match")
                    m_aasdk.Log.Error("Localized language: ${localizedSql.getSqlLanguageName()}, actual language: ${configList["1"]["default_language_name"]}")
                    return false
                }
            }

            if (!sqlMachine.restartServiceAndWait("MSSQLSERVER")){
                m_aasdk.Log.Error("sqlMachine.restartServiceAndWait() failed for SQL localization")
                return false
            }
        }

        return true
    }

    String getConfigReady(String sourceSQLConfig, Machine machine) {

        Credential domainCreds = machine.getCredentials()
        String userName = domainCreds.username
        String domain = domainCreds.domain
        String destinationConfig = "${m_aasdk.Config.getAutomationDir()}\\SQL"
        String resultText

        Constants.Localization localizedSql = Constants.Localization.getLocalizationEnum(machine.getOSLanguage().toString())

        if(!machine.downloadFile(sourceSQLConfig + "\\ConfigurationTemplate.ini" ,destinationConfig + "\\ConfigurationTemplate.ini")){
            m_aasdk.Log.Error("Downloading SQL Config file template to customize failed")
            return null
        }

        //#TODO: Make template generic for later customization by adding the flexibility to add features as well via search and replace
        resultText = new File(destinationConfig + "\\ConfigurationTemplate.ini").getText()

        resultText = resultText.replaceAll("!!domain!!", "${domain}\\\\${userName}")
        resultText = resultText.replace("SQLCOLLATION=\"SQL_Latin1_General_CP1_CI_AS\"", "SQLCOLLATION=\"${localizedSql.getSqlCollation()}\"")
        resultText = resultText.replace("ENU=\"True\"", "ENU=\"False\"")
        File configFile = new File("${destinationConfig}\\ConfigurationFile.ini")
        configFile.write("")
        configFile.setText(resultText)
        return configFile.toString()
    }

    boolean installServicePack(Machine machine, String executablePath, boolean AcceptSQLTerms = true){

        String command = "cd ${executablePath} && dir /b | find \"exe\""
        AResult result = machine.execute(command, 300, true)
        m_aasdk.Log.Info("result is ${result} and ${result.result}")
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Couldn't get a file name for the service pack executable")
            return false
        }

        String servicePackExecutable = result.result
        String installCommand
        if(AcceptSQLTerms){
            installCommand = "${executablePath}\\${servicePackExecutable}  /ACTION=PATCH /ALLINSTANCES=true /QUIET=true /IAcceptSQLServerLicenseTerms "
        }else{
            installCommand = "${executablePath}\\${servicePackExecutable}   /ACTION=PATCH /ALLINSTANCES=true /QUIET=true "
        }

        m_aasdk.Log.Info("Running SQLInstallCommand: ${installCommand}")
        result = machine.execute(installCommand, 18000, true)
        if(result.exitCode == 3010 || result.exitCode == 0) {
            m_aasdk.Log.Info("SQL service pack installation succeeded: ${result} and ${result.exitCode}")
        } else {
             m_aasdk.Log.Error("SQL service pack installation failed: ${result} and ${result.exitCode}")
            return false
        }
        return true
    }

    boolean installDotNetFrameworkOn2k8r2(Machine sqlMachine){
        String nl = System.getProperty("line.separator")
        String powershellScriptName =  m_aasdk.Config.getAutomationDir() + "\\SQLExpress_${appLayerItem.version}.ps1"
        File powershellFile = new File(powershellScriptName)
        powershellFile.delete()
        if(!powershellFile.createNewFile()) {
            m_aasdk.Log.Error("error creating new file ${powershellFile}")
            return false
        }

        powershellFile.append(nl + "Import-Module ServerManager")
        powershellFile.append(nl + "Add-WindowsFeature as-net-framework")
        if(!sqlMachine.uploadFile(powershellScriptName,m_aasdk.Config.getAutomationDir() + "\\${powershellFile.name}" )){
            m_aasdk.Log.Error("uploading powershell script ${powershellScriptName}  failed ")
            return false
        }

        AResult res =  sqlMachine.execute("Powershell -File ${powershellScriptName}", 18000, true)
        m_aasdk.Log.Info("Result from running powershell script is ${res}")
        if(res.ResultType != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Running prerequisites failed for ${appLayerItem}")
            return false
        }
        return true
    }

    boolean installDotNetFrameworkOn2k12(Machine sqlMachine, String installerPath){


        AResult result = sqlMachine.execute("sc config  wuauserv start= auto", 100, true)
        if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
            m_aasdk.Log.Error("sc config wuauserv start= auto failed with error ${result}")
            return false
        }

        if(!sqlMachine.startService("wuauserv")) {
            m_aasdk.Log.Error("net start wuauserv failed with error ${result}")
            return false
        }

        //Install 3.5 on a 2k12 machine
        String command = "Powershell Install-WindowsFeature Net-Framework-Core -source ${installerPath}"
        result = sqlMachine.execute(command, 18000, true)
        if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
            m_aasdk.Log.Error("sc config wuauserv start= auto failed with error ${result}")
            return false
        }

        if(!sqlMachine.stopService("wuauserv")) {
            m_aasdk.Log.Error("net start wuauserv failed with error ${result}")
            return false
        }

        result = sqlMachine.execute("sc config  wuauserv start= disabled", 200, true)
        if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
            m_aasdk.Log.Error("sc config wuauserv start= auto failed with error ${result}")
            return false
        }
        return true
    }


    boolean doValidate() {

        //We are doing inside validate since this needs to happen after reboot
        machineList.each { oneMachine ->
            //We could install sql server , now check if services need to be started

            m_aasdk.Log.Info("Inside sqlserver doValidate()")
            String svcName = "MSSQLSERVER"
            m_aasdk.Log.Info("Change service startup mode back to Automatic")
            if (!oneMachine.changeServiceStartup(svcName, "auto")) {
                m_aasdk.Log.Error("Failed to change startup mode to Automatic for service ${svcName}")
            }
            if (!oneMachine.checkIfServiceExists(oneMachine, "SQL Server (MSSQLSERVER)")) {
                m_aasdk.Log.Info("Looks like we need to start the service ")

                if (oneMachine.startService(svcName)) {
                    m_aasdk.Log.Info("Starting MSSQLSERVER service worked as expected")
                } else {
                    m_aasdk.Log.Info("Starting MSSQLSERVER service failed")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.SQLDEPLOY, "Exception during starting of SQL service", oneMachine.name)
                }
            } else {
                m_aasdk.Log.Info("SQL Service is already running")
            }
        }
        return true
    }


}


