package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper
import com.mcafee.mis.aasdk.common.http.ContentType
import com.mcafee.mis.aasdk.common.http.HttpBuilder
import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException
import org.apache.commons.io.FileUtils
import org.apache.http.client.utils.URIBuilder

class CDA_Portal extends CDABase {
    protected String unzipDir = ""

    CDA_Portal(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("doInstall() -> ${appLayerItem.name}")
        boolean ret_val = true
        ArrayList<Machine> jmsMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.INTEROPJMS)

        Boolean doSSL = true
        //If doPortalSSL userparam is present, then explicitly use that to decide.
        if (m_aasdk.Config.getUserParamItem("doPortalSSL") != null) {
            doSSL = (m_aasdk.Config.getUserParamItem("doPortalSSL").toString().toLowerCase() == "true")
        }

        jmsMachines.each {mac ->
            Machine dbMachine = getDbMachine()
            if(ret_val && !preDeployment()) {
                m_aasdk.Log.Error("preDeployment steps for eportal database didn't succeed")
                ret_val = false
            }

            if(ret_val && !deployEPortal(mac, doSSL)) {
                m_aasdk.Log.Error("Failed to deploy ePortal on ${mac}. Fail fast!")
                ret_val = false
            }

            if(ret_val && !postDeployment(dbMachine)) {
                m_aasdk.Log.Error("PostDeployment steps for eportal database didn't succeed")
                ret_val = false
            }
        }
        return ret_val
    }

    boolean preDeployment(){
        String script = "RestoreCDAProductionDatabase.ps1"
        String sqlPropertiesFile = "RestoreCDADatabaseCDAonCDA.properties"
        String sqlScript = "RestoreCDAonCDA.sql"
        if (m_aasdk.Config.isStageOrProdUpgrade()) {
            sqlPropertiesFile = "RestoreCDADatabase.properties"
            sqlScript = "RestoreStage.sql"
        }
        String scriptLocation = m_aasdk.Config.getAutomationDir() + "\\DBA"

        if(!dbMachine.dirExists(scriptLocation)){
            AResult result = dbMachine.execute("mkdir ${scriptLocation}", 600, true)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("failed to create script folder: ${scriptLocation}.")
                return false
            }
        }

        if (!m_aasdk.Config.isEnvRestore()) {
            // if CDA db restore for CDA on CDA, we need to have the ePortal user added before restore and sanitize is executed
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA && sqlPropertiesFile.contains("RestoreCDA")) {
                String userSetupScript = "ePortalUser-setup.sql"
                dbMachine.uploadFile("${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts", scriptLocation, userSetupScript)
                if(!executeSQLQuery("${scriptLocation}/${userSetupScript}", "master", false)) {
                    m_aasdk.Log.Error("failed to add user for ePortal using sql: ${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts/ePortalUser-setup.sql")
                    return false
                }
            }
        }

        m_aasdk.Log.Info("Uploading the dbScripts from: ${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts")
        dbMachine.uploadFile("${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts",scriptLocation,script)
        dbMachine.uploadFile("${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts",scriptLocation,sqlPropertiesFile)
        dbMachine.uploadFile("${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts",scriptLocation,sqlScript)
        Credential creds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CORPZONE)
        String cdaDBBackupLocation = new CDA(m_aasdk).getCDADBBackupLocation()
        // TODO: If the user param provides a different location, we'd need to modify the creds passed to the Restore PS script to establish a connection with the provided file share.
        if(cdaDBBackupLocation.toLowerCase().contains("cdacachelv.beaqa.lab") || cdaDBBackupLocation.contains("10.25.")) {
            creds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE)
        }

        String restoreCmd = "cd ${scriptLocation} && powershell -ExecutionPolicy Bypass -File ${script} -ConfigProps ${sqlPropertiesFile} -fileshareDomain ${creds.domain} -fileshareUser ${creds.username} -filesharePassword ${creds.password} -remoteFileShare ${cdaDBBackupLocation} > ${appLayerItem.name}.log"
        AResult result = dbMachine.execute(restoreCmd, 6000, true)
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Error("failed to restore ${appLayerItem.name} database using command: ${restoreCmd}")
            return false
        }

        if (!m_aasdk.Config.isEnvRestore()) {
            // if CDA on CDA and CDA db restore, make sure we have the cdaadmin user added
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA && sqlPropertiesFile.contains("RestoreCDA")) {
                String userSetupScript = "CDAUser-setup.sql"
                dbMachine.uploadFile("${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts", scriptLocation, userSetupScript)
                if(!executeSQLQuery("${scriptLocation}/${userSetupScript}", "master", false)) {
                    m_aasdk.Log.Error("failed to add user for ePortal using sql: ${m_aasdk.getConfig().projectRoot}/appLayer/CDA/dbScripts/CDAUser-setup.sql")
                    return false
                }
            }
        }
        return true
    }

    protected boolean postDeployment(Machine machine) {

        String targetPath = m_aasdk.Config.getAutomationDir() + "\\Elmah.txt"
        File sqlFile = new File(targetPath)
        String sqlQuery = "USE [master]\n" +
                "IF EXISTS (SELECT 1 FROM sys.databases WHERE Name = 'elmah')\n" +
                "BEGIN\n" +
                "\tUSE [master]\n" +
                "\tDROP DATABASE [elmah]\n" +
                "END\n" +
                "USE [master]\n" +
                " create database elmah\n" +
                " GO "
        m_aasdk.Log.Debug("sqlquery is \n" + sqlQuery)
        sqlFile.write(sqlQuery)
        if(!machine.uploadFile(sqlFile.getParent(), m_aasdk.Config.getAutomationDir(), sqlFile.name)) {
            m_aasdk.Log.Error("Unable to upload backup file from ${sqlFile} to ${sqlFile.name}")
            return false
        }
        if(!executeSQLQuery(m_aasdk.Config.getAutomationDir() + "\\" + sqlFile.name, "master", true)) {
            m_aasdk.Log.Error("Running creation of elmah db failed")
            return false
        }

        // Run DDLs against elmah db
        String elmahSql = unzipDir + "\\SQL_Schema_For_Elmah.sql"
        m_aasdk.Log.Info("elmah path is ${elmahSql}")
        File elmahSQLFile = new File(elmahSql)
        m_aasdk.Log.Info("uploading file ${elmahSQLFile.parent}\\${elmahSQLFile.name}")
        if(!machine.uploadFile(elmahSQLFile.parent, m_aasdk.Config.getAutomationDir(), elmahSQLFile.name)) {
            m_aasdk.Log.Error("Unable to upload sql file ${elmahSQLFile.name} to db server")
            return false
        }
        if(!executeSQLQuery(m_aasdk.Config.getAutomationDir() + "\\" + elmahSQLFile.name, "elmah", true)) {
            m_aasdk.Log.Error("Running elmah DB ddls failed")
            return false
        }

        //  if (!m_aasdk.Config.isStageOrProdUpgrade()) {
        //      return updateDSA()
        //  }

        return true
    }

    protected boolean performExtraSeedCall() {
        Credential ePortalCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
        Boolean toReturn = true
        String jmsUrl = m_aasdk.Config.getJmsHost()
        String jmsHost = jmsUrl.tokenize(".").getAt(0)
        String ePortalSeedUrl = "/Services/Provisioning/CDA/performExternalServiceReliantSeed"
        m_aasdk.Log.Debug("performExtraSeedCall() JMSHost url is ${jmsHost}")

        try {
            //Perform a basic GET on root ePortal to make sure we're not waiting on any EF Migrations or anything similar.
            //using AASDKBuilder to a.) ignore SSL errors, and b.) give a big fat timeout to account for EF migrations.
            //specifying timeout because we may modify this later. Right now, 10 minutes should be more than sufficient for any EF migrations.

            URIBuilder UriBuilder = new URIBuilder("http://${jmsHost}")
            UriBuilder.setParameter("http.connection.timeout", "600000")
            UriBuilder.setParameter("http.socket.timeout", "600000")
            String jmsUri = UriBuilder.build().toString()

            RestClient client = new RestClient(jmsUri)
            client.auth.ntlm ePortalCreds.username, ePortalCreds.password, jmsHost, ePortalCreds.domain

            m_aasdk.Log.Debug("pre-basic EF kickoff HTTP GET to root.")
            client.get(contentType: ContentType.HTML) {resp, json ->
                if (resp.statusLine.statusCode != 200) {
                    m_aasdk.Log.Error("performExtraSeedCall() Attempting basic call to kick off Entity Framework Migration :: Returned Unexpected HTTP response")
                    toReturn &= false
                }
            }

            if (toReturn) { //only kick off attempt to seed external sourced data if things are good up until now.
                m_aasdk.Log.Debug("First HTTP GET was successful. Building HTTPClient to GET ${ePortalSeedUrl}")
                RestClient client2 = new RestClient(jmsUri)
                client2.auth.ntlm ePortalCreds.username, ePortalCreds.password, jmsHost, ePortalCreds.domain

                m_aasdk.Log.Debug("Pre External Seed GET.")
                client2.get(path: ePortalSeedUrl, contentType: ContentType.JSON) { resp2, json2 ->
                    if (resp2.statusLine.statusCode == 200) {
                        if (json2.get("Success", false).equals(false)) {//what is .get? is second parameter default value if null?
                            String errDeets = json2.get("StatusMessage", "")
                            m_aasdk.Log.Error("performExtraSeedCall() Attempting external service seed call :: Got 200, but Status indicated failure :: " + errDeets)
                            toReturn &= false
                        }
                    } else {
                        m_aasdk.Log.Error("performExtraSeedCall() Attempting external service seed call :: Returned Unexpected HTTP response")
                        toReturn &= false
                    }
                }
            }
        } catch (Exception ee) {
            m_aasdk.Log.Error("performExtraSeedCall() Unexpected exception error: ${ee}")
            m_aasdk.Log.Error("performExtraSeedCall() :: StackTrace :: " + ee.stackTrace)
            toReturn &= false
        }
        return toReturn
    }

    boolean updateDSA() {
        Credential eportalCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
        Boolean toReturn = true
        String jmsUrl = m_aasdk.Config.getJmsHost()
        String jmsHost = jmsUrl.tokenize(".").getAt(0)
        m_aasdk.Log.Debug("updateDSA() JMSHost url is ${jmsUrl}")
        // The below check is a safety net, but can be removed as this method should not be called on stage/prod upgrade
        if(jmsUrl.toUpperCase().startsWith("CDAAPP"))
            return toReturn

        Map payload = ["Product_Changes": []]
        ["AASDKbld", "NativeRestAgent"].each {
            String itemVersion = m_aasdk.Config.getAppLayerItemsByName(it).get(0).getVersion()
            payload["Product_Changes"].add(["Action": "Update", "canOverride": "Admin", "Product_To_Version": itemVersion, "Product_Name": it, "canView": "Anyone"])
        }

        try {
            RestClient client = new RestClient("http://" + jmsUrl)
            client.auth.ntlm eportalCreds.username, eportalCreds.password, jmsHost, eportalCreds.domain
            // Workaround AUTOMATIOO-4922 by calling the CDAAPI once per product. Once that is fixed, can do one - specify "body: payload"
            payload["Product_Changes"].each {
                String productDetail = it.get("Product_Name", "NA") + " " + it.get("Product_To_Version", "NA")
                client.post( path: "/Services/Provisioning/CDAAPI/modifyDefaultSoftwares", body: ["Product_Changes": [it]], requestContentType: ContentType.JSON ) { resp, json ->
                    m_aasdk.Log.Info("updateDSA() Updating DSA with ${productDetail} - CDAAPI returned ${json}")
                    // Example json returned - [Status:Ok, Message:Done dsaId:5]
                    if (resp.statusLine.statusCode == 200) {
                        if (!json.get("Status", "NotOk").equalsIgnoreCase("Ok")) {
                            m_aasdk.Log.Error("updateDSA() Updating DSA with ${productDetail} - CDAAPI returned Unexpected \"Status\" result")
                            toReturn &= false
                        }
                    } else {
                        m_aasdk.Log.Error("updateDSA() Updating DSA with ${productDetail} - CDAAPI returned Unexpected HTTP response")
                        toReturn &= false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Debug("updateDSA() Unexpected response error: ${ex.statusCode}")
            println "updateDSA() " + ex.message
            toReturn &= false
        } catch(Exception ex) {
            m_aasdk.Log.Debug("updateDSA() Unexpected exception error: ${ex}")
            println "updateDSA() " + ex.message
            toReturn &= false
        }
        return toReturn
    }

    boolean doUpgrade(Machine theMachine) {
        m_aasdk.Log.Info("doUpgrade() -> ${appLayerItem.name}")
        if(!deployEPortal(theMachine, true)) {
            m_aasdk.Log.Error("Failed to deploy ePortal on ${theMachine}. Fail fast!")
            return false
        }
        return true
    }

    boolean deployEPortal(Machine theMachine, boolean setupHTTPS = false) {
        String ePortalZip = appLayer.downloadAppLayerItem(appLayerItem)
        String tempUnzipPath = "\\ePortalTemp\\"
        String tempUnzipFullPath = m_aasdk.Config.getAutomationDir() + tempUnzipPath
        // yay! crazy
        unzipDir = tempUnzipFullPath
        String deployFileName = "ePortal.Deploy.cmd"
        String configFileName = "ePortal.SetParameters.xml"
        String ePortalSiteName = "ePortal Site"
        CDA cda = new CDA(m_aasdk)
        String ePortalConnString = cda.getEPortalConnectionString()
        String ReadOnly_ePortalConnString = cda.getReadOnlyEPortalConnectionString()
        String ePortalRootLink = cda.getEPortalRootLink(setupHTTPS)
        String elmahConnString = cda.getElmahConnectionString()

        if(m_aasdk.Config.isEnvUpgrade()) {
            m_aasdk.Log.Info("Backing up SQL dB CDA")
            if(!super.backupDatabase(getDbMachine(), "CDA")) {
                m_aasdk.Log.Error("failed to backup SQL dB CDA.  ${appLayerItem.name} upgrade will not continue")
                return false
            }

            m_aasdk.Log.Info("backing up ePortal application folder")
            if(!super.backupAppFolder(theMachine, "c:\\inetpub\\wwwroot")) {
                m_aasdk.Log.Error("failed to backup ${appLayerItem.name}, upgrade will not continue\"")
                return false
            }
        }

        m_aasdk.Log.Info("Unzipping ePortalZip...${ePortalZip} to ${tempUnzipFullPath}")
        if(new File(ePortalZip).exists()) {
            if(new File(tempUnzipFullPath).isDirectory()) {
                try {
                    FileUtils.deleteDirectory(new File(tempUnzipFullPath))
                } catch (Exception ex) {
                    m_aasdk.Log.Warn("deployEPortal() Unable to delete ${tempUnzipFullPath}")
                    m_aasdk.Log.Trace(ex.message)
                }
            }
            if(!Helper.extractZip(ePortalZip, tempUnzipFullPath)) {
                m_aasdk.Log.Error("Unable to unzip ePortal. Trying again after a small sleep")
                Thread.sleep(2500)
                if(!Helper.extractZip(ePortalZip, tempUnzipFullPath)) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, "Still unable to unzip ePortal")
                }
            }
        } else {
            m_aasdk.Log.Error("${ePortalZip} was not found, unable to continue ePortal upgrade")
            return false
        }
        m_aasdk.Log.Info("Unzipped ${ePortalZip}!")

        // if cda on cda install create the website in IIS
        if (Constants.POD_TYPE.CDA_ON_CDA == m_aasdk.Config.getPodType()) {
            // attempt delete the deafult website if it exists
            String deleteDefaultSiteCmd = "c:\\windows\\system32\\inetsrv\\appcmd.exe delete site \"Default Web Site\""
            theMachine.execute(deleteDefaultSiteCmd, 300, true)

            String createSiteCmd = "c:\\windows\\system32\\inetsrv\\appcmd.exe add site /name:\"${ePortalSiteName}\" /physicalPath:c:\\inetpub\\wwwroot /bindings:http/*:80:"
            AResult cr = theMachine.execute(createSiteCmd, 300, true)
            if(cr.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error while executing ${createSiteCmd} on ${theMachine.getName()}")
                return false
            }
            // enable 32 bit libraries
            // appcmd.exe set apppool /apppool.name:DefaultAppPool /enable32BitAppOnWin64:True
            String enable32BitAppsCmd = "c:\\windows\\system32\\inetsrv\\appcmd.exe set apppool /apppool.name:DefaultAppPool /enable32BitAppOnWin64:True"
            AResult ar = theMachine.execute(enable32BitAppsCmd, 300, true)
            if(ar.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error while executing ${enable32BitAppsCmd} on ${theMachine.getName()}")
                return false
            }
            // enable windows authentication
            // appcmd.exe set config "ePortal Site" /section:windowsAuthentication /enabled:true /commit:apphost
            String enableWindowsAuthCmd = "c:\\windows\\system32\\inetsrv\\appcmd.exe set config \"${ePortalSiteName}\" /section:windowsAuthentication /enabled:true /commit:apphost"
            AResult wr = theMachine.execute(enableWindowsAuthCmd, 300, true)
            if(wr.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error while executing ${enableWindowsAuthCmd} on ${theMachine.getName()}")
                return false
            }

            // AUTOMATIOO-9910 - Create ePortalLogs folder and set ACLs
            String eportalLogsPath = "C:\\inetpub\\ePortalLogs"
            m_aasdk.Log.Info("Creating and setting ACLs on ${eportalLogsPath}")
            if(!theMachine.createDirectory(eportalLogsPath)) {
                m_aasdk.Log.Error("There was an error while creating the folder ${eportalLogsPath} on ${theMachine.getName()}")
                return false
            } else {
                String setAclsCmd = "cacls.exe ${eportalLogsPath} /e /p Everyone:F"
                AResult aclsResult = theMachine.execute(setAclsCmd, 10, true)
                if(aclsResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Error("There was an error while setting ACLs on folder ${eportalLogsPath} on ${theMachine.getName()}")
                    return false
                }
            }

            // restart IIS
            if (!theMachine.restartServiceAndWait("W3SVC")) {
                m_aasdk.Log.Error("There was an error while restarting the W3SVC on ${theMachine.getName()}")
                return false
            }

            // start the site
            String StartSitecommand = "C:\\Windows\\System32\\inetsrv\\appcmd.exe start site \"${ePortalSiteName}\""
            AResult sr = theMachine.execute(StartSitecommand, 600, true)
            if(sr.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error while executing ${StartSitecommand} on ${theMachine.getName()}")
                return false
            }
        }
        m_aasdk.Log.Info("Adding connection strings")
        Map<String, String> configVals = new HashMap<String, String>()
        configVals.put("IIS Web Application Name", ePortalSiteName)
        configVals.put("ePortalContext-Web.config Connection String", ePortalConnString)
        configVals.put("ReadOnlyPortalContext-Web.config Connection String", ReadOnly_ePortalConnString)
        configVals.put("Log_Elmah-Web.config Connection String", elmahConnString)
        configVals.put("ePortalContext_DatabasePublish-Web.config Connection String", ePortalConnString)
        configVals.put("ePortalRootLink", ePortalRootLink)


        String BStarFQDN = m_aasdk.Config.getBStarFQDN()
        configVals.put("BlsFQDN", "https://${BStarFQDN}:9099/BASR/v2.0/BLSProxy/")
        configVals.put("BAXFQDN", "https://${BStarFQDN}:9100/BAX/v1.0/")
        configVals.put("BasrFQDN", "https://${BStarFQDN}:9099/BASR/v2.0/")

        if(m_aasdk.Config.isStageOrProdUpgrade()) {
            String caasHostname = m_aasdk.Config.getCaasHostname(m_aasdk.Config.getJmsHost())
            configVals.put("CaasFQDN", "http://${caasHostname}:${caasPort}/caas/v1/")
        } else {
            configVals.put("CaasFQDN", "http://${Constants.StageCacheHostname}:${caasPort}/caas/v1/")
        }

        // get the list of other items
        HashMap setParamItems = cda.getSetParametersItems()
        setParamItems.keySet().each {
            // Redirect messages to respective topic on kafka
            if(it.toString().equalsIgnoreCase("Kafka_topic_cda_job_status"))
                configVals.put(it.toString(), m_aasdk.Config.getPodNumber() + "_" + setParamItems[it.toString()].toString())
            else
                configVals.put(it.toString(), setParamItems[it.toString()].toString())
        }

        BufferedReader file = new BufferedReader(new FileReader(tempUnzipFullPath + configFileName))
        String line
        StringBuffer inputBuffer = new StringBuffer()

        while((line = file.readLine()) != null) {
            for(String mkey : configVals.keySet()) {
                if(line.contains(mkey)) {
                    line = "<setParameter name=\"" + mkey + "\" value=\"" + configVals.get(mkey) + "\" />"
                }
            }

            inputBuffer.append(line)
            inputBuffer.append('\n')
        }
        String inputStr = inputBuffer.toString()
        file.close()

        FileOutputStream fileOut = new FileOutputStream(tempUnzipFullPath + configFileName)
        fileOut.write(inputStr.getBytes())
        fileOut.close()

        m_aasdk.Log.Info("Wrote the following connection strings: ${configVals}")

        if(theMachine.dirExists(tempUnzipFullPath)) {
            boolean bResult = theMachine.deleteDirectory(tempUnzipFullPath)
            if(!bResult) {
                m_aasdk.Log.Error("failed to remove old ${appLayerItem.name} backup folder ${tempUnzipFullPath}.")
                return false
            }
        }
        boolean br = theMachine.uploadDirectory(tempUnzipFullPath, tempUnzipFullPath)
        if(!br) {
            m_aasdk.Log.Error("There was an error while uploading ePortal installation directory to ${theMachine.getName()}")
            return false
        }

        //AUTOMATIOO-8084: Ensure the app pool is restarted hence cleaning the G2 memory space and releasing locked dlls
        String restartIISCmd = "iisreset /restart"
        AResult restartResult = theMachine.execute(restartIISCmd, 600, true)
        if(restartResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Error("There was an error while executing ${restartIISCmd} on ${theMachine.getName()}")
            return false
        }

        AResult ar = theMachine.execute(tempUnzipFullPath + deployFileName + " " + "/Y", 600, true)
        if(ar.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Error("There was an error while executing ${tempUnzipFullPath + deployFileName} on ${theMachine.getName()}")
            return false
        }

        if(!setIISRegistrySettings()) {
            m_aasdk.Log.Error("Failed to setup registry settings")
            return false
        }

        m_aasdk.Log.Info("Info for SSL: POD_TYPE is ${m_aasdk.Config.getPodType().toString()} and setupHTTPS is ${setupHTTPS.toString()}")
        if (Constants.POD_TYPE.CDA_ON_CDA == m_aasdk.Config.getPodType() && setupHTTPS) {
            m_aasdk.Log.Info("POD Type is CDA-on-CDA and setupHTTPS is true. Beginning HTTPS setup!")
            String pfxPass = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTAL_CDA_ON_CDA_CERT).getPassword()
            String cmdFriendlyPfxPass = pfxPass.replace("^", "^^")

            AResult arr = theMachine.execute("Certutil -dump -p ${cmdFriendlyPfxPass} \"" + "${tempUnzipFullPath}cda-on-cda.pfx" + "\"", 600, true)
            if (arr.resultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error executing Certutil -dump. Dumping arr's stdOut and aborting.")
                m_aasdk.Log.Error(arr.stdOut)
                return false
            }

            String[] workStrings = arr.stdOut.split('Begin Nesting Level')
            List<String> acceptableDomains = [ Constants.CDAonCDADomain ] //this may potentially be expanded with Staging/Prod domain(s) down the road.
            String certHash = ''
            String certGuid = "{" + UUID.randomUUID().toString() + "}"

            for (String tmp in workStrings) {
                List<String> cnLine = tmp.split('\n').findAll { a -> a.contains("CN=") && acceptableDomains.any { a.contains(it) } } /* if i'm understanding this correctly, i'm saying "find any LINES contained in tmp (separated by \n), where they contain any of the strings in acceptableDomains". */
                if (cnLine.any()) { //Then congrats, we found the correct Certificate block.
                    List certHashLine = tmp.split('\n').findAll{ it.startsWith("Cert Hash") }
                    if (certHashLine.any() && certHashLine.first().contains(": ")) {
                        certHash = certHashLine.first().split(": ")[1]
                        certHash = certHash.replaceAll("\r", "").replaceAll("\n", "")
                    }
                    else if (certHashLine.any()) {
                        m_aasdk.Log.Error("We found a valid CertHashLine, but couldn't find a ': ' to split on. Dumping stdOut and aborting.")
                        m_aasdk.Log.Error(arr.stdOut)
                        return false
                    }
                    else {
                        m_aasdk.Log.Error("We found a line with CN= a valid domain, but no line starting with Cert Hash. Wat? Dumping arr's stdOut and aborting.")
                        m_aasdk.Log.Error(arr.stdOut)
                        return false
                    }
                    break //Stop checking for certHash line if we already found it.
                }
            }
            if (certHash == '') {
                m_aasdk.Log.Error("No valid hash detected for cda-on-cda.pfx. Dumping arr's stdOut and aborting.")
                m_aasdk.Log.Error(arr.stdOut)
                return false
            }

            m_aasdk.Log.Debug("Importing CDA-on-CDA PFX into Certmgr")
            AResult pfxRes = theMachine.execute("Certutil -f -p ${cmdFriendlyPfxPass} -importpfx \"${tempUnzipFullPath}cda-on-cda.pfx\"", 600, true)
            if (pfxRes.resultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error executing Certutil -f -p. Dumping pfxRes' stdOut and aborting.")
                m_aasdk.Log.Error(pfxRes.stdOut)
                return false
            }

            m_aasdk.Log.Debug("Configuring Port 443 to use our imported SSL Cert")
            AResult netshRes = theMachine.execute("netsh http add sslcert ipport=0.0.0.0:443 certstorename=MY certhash=${certHash} appid=${certGuid}", 600, true)
            if (netshRes.resultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error executing netsh add sslcert. Dumping netshRes' stdOut and aborting.")
                m_aasdk.Log.Error(netshRes.stdOut)
                return false
            }

            m_aasdk.Log.Debug("Adding binding for Port 443 to ePortal Site in IIS")
            AResult appcmdRes = theMachine.execute("c:\\windows\\system32\\inetsrv\\" + "appcmd" + " set site /site.name:\"ePortal Site\" /+bindings.[protocol='https',bindingInformation='*:443:']", 600, true)
            if (appcmdRes.resultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error executing appcmd set site. Dumping appcmdRes' stdOut and aborting.")
                m_aasdk.Log.Error(appcmdRes.stdOut)
                return false
            }
        }

        boolean updateCDADefaultsForBStarFQDN = true
        updateCDADefaultsForBStarFQDN &= cda.updateCDADefaultsRecord("BlsFQDN", "https://${BStarFQDN}:9099/BASR/v2.0/BLSProxy/", "WEB_CONFIG_APPSETTING", true)
        updateCDADefaultsForBStarFQDN &= cda.updateCDADefaultsRecord("BAXFQDN", "https://${BStarFQDN}:9100/BAX/v1.0/", "WEB_CONFIG_APPSETTING", true)
        updateCDADefaultsForBStarFQDN &= cda.updateCDADefaultsRecord("BasrFQDN", "https://${BStarFQDN}:9099/BASR/v2.0/", "WEB_CONFIG_APPSETTING", true)

        if(updateCDADefaultsForBStarFQDN) {
            m_aasdk.Log.Info("Updated BStar FQDN values to point to ${BStarFQDN} in ePortal's CDADefaults")
        } else {
            m_aasdk.Log.Error("Failed to updateBStar FQDN values to point to ${BStarFQDN} in ePortal's CDADefaults.")
            return false
        }

        boolean updateCDADefaultsForCaasFQDN = cda.updateCDADefaultsRecord("CaasFQDN", configVals.get("CaasFQDN"), "WEB_CONFIG_APPSETTING", true)
        if(updateCDADefaultsForCaasFQDN) {
            m_aasdk.Log.Info("Updated Caas FQDN values to point to ${configVals.get("CaasFQDN")} in ePortal's CDADefaults")
        } else {
            m_aasdk.Log.Error("Failed to update Caas FQDN values to point to ${configVals.get("CaasFQDN")} in ePortal's CDADefaults.")
            return false
        }

        m_aasdk.Log.Info("Successfully deployed ePortal")
        return true
    }

    private boolean setIISRegistrySettings() {
        m_aasdk.Log.Info("Setting up IIS Registry Settings")
        boolean overallResult = true

        machineList.each {theMachine ->
            m_aasdk.Log.Trace("Setting UrlSegmentMaxLength reg key - AUTOMATIOO-3334")
            String urlSegmentMaxLen = "4096"
            String setRegCmd = "REG ADD \"HKLM\\SYSTEM\\CurrentControlSet\\Services\\HTTP\\Parameters\" /v \"UrlSegmentMaxLength\" /t \"REG_DWORD\" /d ${urlSegmentMaxLen} /f"
            AResult setReg = theMachine.execute(setRegCmd, 100, true)
            if(setReg.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("There was an error while executing ${setRegCmd} on ${theMachine.getName()}")
                overallResult &= false
                return
            }

            boolean svcStopAndStart = true
            // Stop IIS Services
            ArrayList<String> IISServiceNames = ["W3SVC"]
            if (theMachine.waitForServiceStatus("iisadmin", Constants.SERVICE_STATUS.RUNNING, 2)) {
                IISServiceNames.add("iisadmin")
            }
            m_aasdk.Log.Info("Stopping IIS Services: ${IISServiceNames.toString()}")
            IISServiceNames.each {oneSvc ->
                svcStopAndStart &= theMachine.stopService(oneSvc)
            }
            if(!svcStopAndStart) {
                m_aasdk.Log.Error("Failed somehow in stopping IIS Services")
                overallResult &= false
                return
            }

            // Start IIS Services
            m_aasdk.Log.Info("Starting IIS Services: ${IISServiceNames.toString()}")
            IISServiceNames.each {oneSvc ->
                svcStopAndStart &= theMachine.startService(oneSvc)
            }
            if(!svcStopAndStart) {
                m_aasdk.Log.Error("Failed somehow in starting IIS Services")
                overallResult &= false
                return
            }
        }

        m_aasdk.Log.Info("Successfully setup IIS Registry Settings")
        return overallResult
    }

    String getDeployedVersion() {
        Credential eportalCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
        String response = ""
        String eportalUrl = m_aasdk.Config.getJmsHost()
        String ePortalHost = eportalUrl.tokenize(".").getAt(0)
        m_aasdk.Log.Debug("Eportal url is ${eportalUrl}")

        try {
            RestClient client = new RestClient('http://' + eportalUrl + '/Services/Provisioning/CDAAPI/getAppVersion')
            client.auth.ntlm eportalCreds.username, eportalCreds.password, ePortalHost, eportalCreds.domain
            client.setHeaders(Accept: 'application/json')

            client.get(contentType: ContentType.TEXT) {resp, reader ->
                // m_aasdk.Log.Info("exported config inside latest is " + reader.text)
                response = reader.text
                if(resp.statusLine.statusCode != 200) {
                    m_aasdk.Log.Error("Getting the ePortal version has failed with return code ${resp.statusLine}")
                }
            }

            def slurper = new JsonSlurper().parseText(response)
            String deployedVersion = slurper.getAt("Content").getAt("Version").toString()
            m_aasdk.Log.Info("${appLayerItem.name}: getDeployedVersion() on machine ${eportalUrl} returned ${deployedVersion}")
            return deployedVersion

        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode}")
            return ""
        } catch(Exception ex) {
            m_aasdk.Log.Error("Unexpected exception error: ${ex}")
            return ""
        }
    }

    boolean doConfigure() {
        m_aasdk.Log.Info("doConfigure -> ePortal")
        boolean overallResult = true
        ArrayList<Machine> jmsMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.INTEROPJMS)
        CDA cda = new CDA(m_aasdk)

        jmsMachines.each {mac ->
            if (!performExtraSeedCall()) {
                m_aasdk.Log.Error("Perform-Extra-Seed steps for ePortal didn't succeed.")
                overallResult = false
                return
            }
            // Set CDA Default value for PAD_CONFIG_ID to 12918 (CDA on CDA Upgrade - Clean Lab - Bits Only) after DB restore and ePortal deployment
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA || (m_aasdk.Config.isCDAUpgrade() && m_aasdk.Config.isEnvRestore())) {
                if(!cda.setPADConfigId("12918")) {
                    m_aasdk.Log.Warn("Failed to set value in CDA Defaults for PAD_CONFIG_ID on the CDA on CDA pod.")
                }
            }
            // Set CDA Default value for PAD_CONFIG_ID to 12927 (Stage Upgrade - Clean Lab - Bits Only) after Stage Full Restore
            if(m_aasdk.Config.isStageUpgrade() && m_aasdk.Config.isEnvRestore()) {
                if(!cda.setPADConfigId("12927")) {
                    m_aasdk.Log.Warn("Failed to set value in CDA Defaults for PAD_CONFIG_ID on the Stage environment.")
                }
            }
        }
        return overallResult
    }

    boolean doValidate(){
        m_aasdk.Log.Info("validating ePortal is healthy")
        if(m_aasdk.Config.isStageUpgrade() || m_aasdk.Config.isCDAUpgrade()) {
            //If ePortal is out of maintenance mode, we're good
            return !checkMaintenanceMode()
        }
        return true
    }

    boolean checkMaintenanceMode(){
        boolean isMaintMode = true
        String jmsHost = m_aasdk.Config.getJmsHost()
        HttpResponseDecorator response = Helper.doEportalCall(m_aasdk, "/Provisioning/Deployment/EportalStatus", [:], [:])
        if (null != response) {
            if(response.status == 200) {
                Map result = (Map) response.getData()
                String status = result.get("Message")
                m_aasdk.Log.Debug("checkMaintenanceMode() API returned response=${result}")
                if(status.contains("Not in maintenance mode")) {
                    isMaintMode = false
                }
                if(status.contains("In maintenance mode")) {
                    isMaintMode = true
                }
            } else {
                // Unexpected response
                m_aasdk.Log.Warn("Unexpected response when getting EportalStatus")
            }
        } else {
            m_aasdk.Log.Error("Failed to validate EportalStatus")
        }
        m_aasdk.Log.Info("${appLayerItem.name}: doValidate() on machine ${jmsHost} returned isMaintenanceMode:  ${isMaintMode}")
        return isMaintMode
    }

}
