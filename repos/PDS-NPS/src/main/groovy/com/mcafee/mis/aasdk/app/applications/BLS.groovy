package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Credentials
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.common.AResult

/**
 * Created by psankara on 10/18/2017.
 */
class BLS extends CDABase {
    BLS(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installationDir = "C:\\BLS"
        if (m_aasdk.Config.isStageOrProdUpgrade()) {
            serviceName = "Bls"
        } else {
            serviceName = "BLSService"
        }
        executablePath = "${installationDir}\\Bls.exe"
    }
    
    String sqlUser = "BlsService"
    String sqlUserPassword = "Bls"
    
    boolean doInstall() {
        boolean overallResult = true

        if(appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem).size() > 0) {
            machineList.each {theMachine ->
                if(theMachine.role == Constants.ROLE_TYPE.INTEROPJMS) {
                    if(!dbRestore()) {
                        m_aasdk.Log.Error("Backup and restore of BLS database did not work as expected")
                        overallResult = false
                    } else {
                        if (!writeConfig()) {
                            overallResult = false
                        }

                        // AUTOMATIOO-4392 - Create the BlsService SQL user before deploying BLS bits on JMS
                        if(!createSqlUser(theMachine, getDbMachine())) {
                            m_aasdk.Log.Error("SQL User create failed for user '${sqlUser}'")
                            overallResult = false
                        }
                        
                        if(!super.doInstall()) {
                            m_aasdk.Log.Error("Installation of application on ${theMachine} failed")
                            overallResult = false
                        }
                    }
                }
            }
        }
        return overallResult
    }

    protected boolean writeConfig() {
        try {
            String blsPath = appLayer.downloadAppLayerItem(appLayerItem)
            String blsPathDir = new File(blsPath).getParent()
            
            Properties props = new Properties()
            String blsIniFullPath = blsPathDir + "\\bls.ini"
            File propsFile = new File(blsIniFullPath)
            
            props.load(propsFile.newDataInputStream())
            props.setProperty("dbgLog", "false")
            props.setProperty("dbServerFqdn", getDbMachine().name)
            props.setProperty("dbName", "Bls")
            String jmsHost = m_aasdk.Config.getJmsHost()
            props.setProperty("EPortalLocation", jmsHost ? jmsHost : "eportal.${m_aasdk.Config.getCorpzoneDomain()}")
            props.setProperty("port", "8080")
            props.setProperty("info1", Credentials.recryptThings("${Credentials.decodeStuff(m_aasdk.Config.getThings())}@${m_aasdk.Config.getThatDomain()}"))
            props.setProperty("info2", m_aasdk.Config.getStuff())
            
            //props.store(propsFile.newWriter(), null)
            propsFile.withWriter { writer->
                props.each { key, value ->
                    writer.writeLine "${key}=${value}"
                }
            }
            return true
        } catch(Exception exception) {
            m_aasdk.Log.Error("Failed to write the bls.ini file: ${exception.message}")
            return false
        }
    }

    boolean stageDBRestore(){
        String script = "RestoreCDAProductionDatabase.ps1"
        String sqlPropertiesFile = "RestoreBLSDatabase.properties"
        String scriptLocation = "c:\\DBA\\BLS"

        if(!dbMachine.dirExists(scriptLocation)){
            AResult result = dbMachine.execute("mkdir ${scriptLocation}", 600, true)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("failed to create script folder: ${scriptLocation}.")
                return false
            }
        }

        m_aasdk.Log.Info("Uploading the dbScripts from: ${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts")
        dbMachine.uploadFile("${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts",scriptLocation,script)
        dbMachine.uploadFile("${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts",scriptLocation,sqlPropertiesFile)
        Credential creds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CORPZONE)

        String restoreCmd = "cd ${scriptLocation} && powershell -ExecutionPolicy Bypass -File ${script} -ConfigProps ${sqlPropertiesFile} -fileshareDomain ${creds.domain} -fileshareUser ${creds.username} -filesharePassword ${creds.password} > ${appLayerItem.name}.log"
        AResult result = dbMachine.execute(restoreCmd, 3000, true)
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Error("failed to restore ${appLayerItem.name} database using command: ${restoreCmd}")
            return false
        }

        return true
    }

    boolean dbRestore() {
        if (m_aasdk.Config.isStageOrProdUpgrade()) {
            return stageDBRestore()
        } else {
            return cdaOnCdaDBRestore()
        }
    }

    boolean cdaOnCdaDBRestore() {

        String backupLocation = getBackUpFileName("zCDA\$\\Bls", "CDASQLPROD")
        if(backupLocation == null) {
            m_aasdk.Log.Error("Backup file name is null")
            return false
        }

        boolean overAllStatus = true
        String targetPath = m_aasdk.Config.getAutomationDir() + "\\sqlFile.txt"
        File sqlFile =  new File(targetPath)
        File backupFile = new File(backupLocation)
        String targetBackupFile = m_aasdk.Config.getAutomationDir() + "\\${backupFile.name}"
        m_aasdk.Log.Debug("Backup file location is ${backupLocation}")
        String sqlQuery = "USE [master]\n" +
                "IF EXISTS (SELECT 1 FROM sys.databases WHERE Name = 'BLS')\n" +
                "BEGIN\n" +
                "\tDROP DATABASE [BLS]\n" +
                "END\n" +
                "RESTORE DATABASE [BLS] FROM DISK = \'${targetBackupFile}\' \n" +
                "WITH \n" +
                "\tREPLACE\n"
                if (!m_aasdk.Config.isStageOrProdUpgrade()) {
                    sqlQuery = sqlQuery + ",\tMOVE N'Bls' TO N'C:\\Program Files\\Microsoft SQL Server\\MSSQL14.MSSQLSERVER\\MSSQL\\DATA\\Bls.mdf'\n" +
                            ",\tMOVE N'Bls_log' TO N'C:\\Program Files\\Microsoft SQL Server\\MSSQL14.MSSQLSERVER\\MSSQL\\DATA\\Bls_log.ldf'\n"
                }
                sqlQuery = sqlQuery + ",\tSTATS = 5\n" +
                "GO"
        m_aasdk.Log.Debug("sqlquery is \n" + sqlQuery)
        sqlFile.write(sqlQuery)
        ArrayList<Machine> jmsMachines = [getDbMachine()]
        jmsMachines.each {oneMachine ->
            oneMachine.overwriteExisting = true
            if(!oneMachine.uploadFile(backupFile.getParent(), m_aasdk.Config.getAutomationDir(), backupFile.name)) {
                m_aasdk.Log.Error("Unable to upload backup file from ${backupLocation} to ${backupFile.name}")
                overAllStatus = false
            }

            if(!oneMachine.uploadFile(sqlFile.parent, m_aasdk.Config.getAutomationDir(), sqlFile.name)) {
                m_aasdk.Log.Error("Unable to upload sql file ${targetPath} to db server")
                overAllStatus = false
            }
        }
        if(!executeSQLQuery(targetPath, "master", m_aasdk.Config.isStageOrProdUpgrade())) {
            m_aasdk.Log.Error("restoring database failed")
            return false
        }
        return overAllStatus

    }

    private boolean createSqlUser(Machine serviceMachine, Machine dbMachine){
        String blsPath = appLayer.downloadAppLayerItem(appLayerItem)
        String blsPathDir = new File(blsPath).getParent()
        String blsSql = blsPathDir + "\\bls.sql"
        File blsSqlFile = new File(blsSql)
        blsSqlFile.write("USE [master]\n" +
                "\n" +
                "-- create the logins to match what is used in staging/production\n" +
                "IF NOT EXISTS (SELECT 1 FROM sys.syslogins WHERE Name = '${sqlUser}')\n" +
                "BEGIN\n" +
                "\tCREATE LOGIN [${sqlUser}] \n" +
                "\tWITH \n" +
                "\t\tPASSWORD=N'${sqlUserPassword}'\n" +
                "\t,\tDEFAULT_DATABASE=[master]\n" +
                "\t,\tDEFAULT_LANGUAGE=[us_english]\n" +
                "\t,\tCHECK_EXPIRATION=OFF\n" +
                "\t,\tCHECK_POLICY=OFF\n" +
                "END\n" +
                "\n" +
                "-- add the logins to the sysadmin role to match what is used in staging/production\n" +
                "IF NOT EXISTS \n" +
                "(\n" +
                "\tSELECT \n" +
                "\t\t1\n" +
                "\tFROM \n" +
                "\t\tsys.server_role_members roleMember \n" +
                "\tJOIN \n" +
                "\t\tsys.server_principals role  \n" +
                "\t\t\tON roleMember.role_principal_id = role.principal_id  \n" +
                "\tJOIN \n" +
                "\t\tsys.server_principals member  \n" +
                "\t\t\tON roleMember.member_principal_id = member.principal_id\n" +
                "\tWHERE\n" +
                "\t\trole.Name = 'sysadmin'\n" +
                "\tAND member.Name = '${sqlUser}'\n" +
                ")\n" +
                "BEGIN\n" +
                "\tALTER SERVER ROLE [sysadmin] ADD MEMBER [${sqlUser}]\n" +
                "END\n" +
                "\n" +
                "-- change to the BLS database so we can assign the owner\n" +
                "USE [BLS]\n" +
                "IF NOT EXISTS(SELECT principal_id FROM sys.database_principals WHERE name = '${sqlUser}') BEGIN\n" +
                "CREATE USER [${sqlUser}] FROM LOGIN [${sqlUser}]\n" +
                "EXEC sp_addrolemember 'db_owner', '${sqlUser}'\n" +
                "END\n" +
                "UPDATE [Bls].[dbo].[BlsProjects] SET [BlsProjectName] = 'EPO_Full' WHERE [BlsProjectName] = 'EPO' \n" )

        try {
            if(!dbMachine.uploadFile(blsSqlFile.parent, m_aasdk.Config.getAutomationDir(), blsSqlFile.name)) {
                m_aasdk.Log.Error("Unable to upload BLS sql file ${blsSqlFile.name} to db server")
                return false
            }
            if(!executeSQLQuery(m_aasdk.Config.getAutomationDir() + "\\" + blsSqlFile.name, "master", m_aasdk.Config.isStageOrProdUpgrade())) {
                m_aasdk.Log.Error("Creation of ${sqlUser} user failed")
                return false
            }
        } catch(Exception ee) {
            m_aasdk.Log.Error("Error occurred when trying to create ${sqlUser} user : ${ee.message}")
            return false
        }
        return true
    }

    boolean updateContent(Machine serviceMachine, Machine dbMachine) {
        // push the file to the db machine
        String blsPath = appLayer.downloadAppLayerItem(appLayerItem)
        String blsPathDir = new File(blsPath).getParent() + "\\DbAdmin"
        if(!dbMachine.uploadDirectory(blsPathDir, m_aasdk.Config.getAutomationDir() + "\\DbAdmin")) {
            m_aasdk.Log.Error("Unable to upload BLS content update sql file directory ${blsPathDir} to db server")
            return false
        }

        String updateCommandLine = "powershell -ExecutionPolicy UnRestricted -File ${m_aasdk.Config.getAutomationDir()}\\DbAdmin\\BLS_Content_Update.ps1 -bls_server ${serviceMachine.fqdn} -bls_dbuser ${sqlUser} -bls_dbuserpass ${sqlUserPassword}"
        AResult result = dbMachine.execute(updateCommandLine, 450, true)
        m_aasdk.Log.Info("BLS updateContent() commandLine=${updateCommandLine}, result is ${result}")
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            return false
        }
        return true
    }
    
    boolean doUpgrade(){
        if(!super.backupAppFolder(machineList[0], "C:\\BLS")){
            m_aasdk.Log.Error("failed to backup ${appLayerItem.name}, upgrade will not continue")
            return false
        }

        if (!writeConfig()) {
            return false
        }

        if(!super.updateService(machineList[0])) {
            m_aasdk.Log.Info("failed to upgrade BLS")
            return false
        }
        
        if(!updateContent(machineList[0], dbMachine)) {
            m_aasdk.Log.Error("BLS updateContent() failed")
            return false
        }
        return true
    }


}
