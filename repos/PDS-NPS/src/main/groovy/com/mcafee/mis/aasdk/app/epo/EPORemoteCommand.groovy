package com.mcafee.mis.aasdk.app.epo

//import com.intel.utils.epo.connector.model.HostInfo
//import com.intel.utils.epo.connector.service.EPOConnectorService
//import com.intel.utils.epo.connector.util.ConfigUtil
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.OSLayer
import groovy.json.JsonSlurper
import com.mcafee.mis.aasdk.common.AASDKHTTPBuilder
import groovy.time.TimeCategory
import groovy.xml.DOMBuilder
import net.sf.json.JSONObject
import org.apache.commons.lang.StringUtils
import org.apache.http.conn.ConnectTimeoutException
import org.w3c.dom.*
import org.xml.sax.InputSource

import javax.xml.parsers.*
import java.text.SimpleDateFormat

import static groovyx.net.http.ContentType.HTML
import static groovyx.net.http.Method.GET

class EPORemoteCommand implements RemoteCommands {
    protected Core aasdk
    def connectorService
    def connectorServiceOps
    private def m_hostInfo
    private def m_hostInfoOps
    public String hostname
    private String m_cloudTenant
    protected String m_epoHostName

    private boolean m_isOpsUser = true // This reduces some coding
    private String m_ePOUserName
    private String m_ePOPassword

    EPORemoteCommand(Core theCore, String epoHostName = null, String cloudTenant = null) {
        this.aasdk = theCore
        m_cloudTenant = cloudTenant
        m_epoHostName = epoHostName

        m_hostInfo = null
    }

    // I hope one day we will pass in all the information here and make this class self sustaining
    EPORemoteCommand(Core theCore, boolean isOpsUser, String ePOUserName, String ePOPassword, String epoHostName = null) {
        this.aasdk = theCore
        m_isOpsUser = isOpsUser
        m_epoHostName = epoHostName
        m_ePOUserName = ePOUserName
        m_ePOPassword = ePOPassword
        m_hostInfo = null
    }

    def getHostInfo() {
        if(Constants.POD_TYPE.MVISION_EPO_AWS == this.aasdk.getConfig().getPodType())
            return getHostInfoMVision()
        else
            return getHostInfoOnPrem()
    }

    def getHostInfoMVision() {
        if(m_isOpsUser) {
            if(null == m_hostInfoOps)
                m_hostInfoOps = createHostInfoForMVision()
            return m_hostInfoOps
        } else {
            if(null == m_hostInfo)
                m_hostInfo = createHostInfoForMVision()
            return m_hostInfo
        }
    }

    def createHostInfoForMVision(){
        Credential credObject = this.aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MVISION_OPS_ADMIN)
        String m_auth_hostname = credObject.getHostname()
        String m_auth_path = credObject.getUrl()
        String m_auth_clientId = credObject.getRootUsername() //TODO This should eventually be coming from Tenant API
        String m_mvision_epo_url = this.aasdk.Config.createMvisionEPOUrl().replace("https://","") //getMvisionPodInfo("Sign-In URL")
        def temp = []
        temp.setHost(m_mvision_epo_url)
        temp.setePOLoginAs(m_isOpsUser ? HostInfo.EPO_LOGIN_AS.MVISION_OPS : HostInfo.EPO_LOGIN_AS.MVISION_TENANT)
        temp.setAuthHost(m_auth_hostname)
        temp.setAuthPath(m_auth_path)
        temp.setAuthClientId(m_auth_clientId)
        temp.setProxyHost(this.aasdk.Config.getInternalProxy()) // Using default setProxyPort=9090 and ProxySchema=http

        if(m_isOpsUser) {
            // create
            // Get mVisionePOUrl, mVisionOpsCreds from creds, create hostInfo
            temp.setUserName(null == m_ePOUserName? credObject.getUsername() : m_ePOUserName)
            temp.setPassword(null == m_ePOPassword?  credObject.getPassword() : m_ePOPassword)
        } else {

            if(null == m_ePOUserName)
                throw new IllegalStateException("m_ePOUserName can't be NULL here")

            temp.setUserName(m_ePOUserName)
            temp.setPassword(m_ePOPassword)
        }
        aasdk.Log.Debug("inside createMvision() ${temp}")
        return temp
    }

    def getHostInfoOnPrem() {
        if(null == m_hostInfo) {
            // Assume OnPrem, since that makes the code a lot easier to read.
            boolean isBps = false
            hostname = this.aasdk.Config.getFirstEpoHost()
            String ipAddressForConnection = this.aasdk.Config.machineInfoByName(hostname, false).getIpAddress()
            Integer port = 8443

            // TODO: EPOCLOUD Determine if this is necessary... or if we should use MFS creds *all* the time for OnPrem and cloud Ops Admin.
            Credential credObject = this.aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS)
            String m_username = credObject.getUsername()
            String m_password = credObject.getPassword()

            // Use the epoHostName if it was passed in.
            //if(!StringUtils.isEmpty(m_epoHostName)) {
            //    hostname = m_epoHostName
            //    ipAddressForConnection = this.aasdk.Config.machineInfoByName(hostname, false).getIpAddress()
            //}

            this.aasdk.Log.Debug("EPORemoteCommand host: ${hostname} IP: ${ipAddressForConnection}")

            m_hostInfo = [] //(ipAddressForConnection, port, m_username, m_password)
            m_hostInfo.setCloudEPO(isBps)
        }
        return m_hostInfo
    }

    def getConnectorService() {
        String epoLanguage = ""
        boolean success = false
        for(int i=0; i<10 && !success; i++) {
            try {
                // Only if it is of MVision type
                if(m_isOpsUser && Constants.POD_TYPE.MVISION_EPO_AWS == this.aasdk.getConfig().getPodType()) {
                    if(null == connectorServiceOps) {
                        connectorServiceOps = createEPOConnectorService(epoLanguage)
                    }
                    // no exception thrown during the create epo connector service so we should be good
                    success = true
                } else {
                    if(null == connectorService) {
                        connectorService = createEPOConnectorService(epoLanguage)
                    } else if(epoLanguage != null && epoLanguage != connectorService.getHostInfo().getEPOLanguage()) {
                        connectorService = createEPOConnectorService(epoLanguage)
                    }
                    success = true
                }
            } catch(Exception ex) {
                aasdk.Log.Error("getConnectorService() caught Exception", ex)
            } catch(Throwable ex) {
                // Any Exception is caught above.  Throwables *may* be different... and they are handled here
                aasdk.Log.Error("Caught Throwable in getConnectorService(): ${ex}")
                aasdk.Log.Error("getConnectorService(): :: StackTrace :: " + ex.stackTrace)
            } finally{
                if(!success) {
                    aasdk.Log.Debug("Failed to getConnectorService and logon to ePO, we'll wait and try it again")
                    Thread.sleep(60000)
                }
            }
        }
        if(m_isOpsUser && Constants.POD_TYPE.MVISION_EPO_AWS == this.aasdk.getConfig().getPodType()){
            return connectorServiceOps
        }
        return connectorService
    }

    def createEPOConnectorService() {
        def connectorService = []
        connectorService.setExpectedHTTPResponseCode(200)
        connectorService.connectToePO()
        //#Since userSession setting in epo is set by default to 30 minutes, there is a chance for epo remote commands
        //to time out and this flag forces epoConnectorApi to reset the connection and refresh each time
        connectorService.validateSession = true
        return connectorService
    }

    AResult Run(Map args) {
        try {
            String command = ""
            if('RemoteCommand' in args) {
                command = args['RemoteCommand']
            }
            aasdk.Log.Info("RemoteCommand: /remote/${command} ${args}")

            String actionUrl = "/Test/execute.do"
            if(Constants.POD_TYPE.MVISION_EPO_AWS == this.aasdk.getConfig().getPodType() && m_isOpsUser) {
                actionUrl = "/remote/" + command
                args.remove("RemoteCommand")
            }

            String resp = getConnectorService().executePostRequest(actionUrl, args)
            aasdk.Log.Trace(resp)

            return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully ran remote command: ${args}", resp)
        } catch(AssertionError ex) {
            aasdk.Log.Error("AssertionError: " + ex.message)
            return new AResult(Constants.RESULT_TYPE.ERROR, ex.message, null)
        } catch(Exception ex) {
            aasdk.Log.Error("Exception: " + ex.message)
            return new AResult(Constants.RESULT_TYPE.ERROR, ex.message, null)
        }
    }

    AResult InstallTEF(String tefPath) {
        String response = null
        try {
            Map params = [:]

            params.put("extension", ConfigUtil.getFileParameter("file:///${tefPath.replace("\\", "/")}"))
            params.put("extensionName", "C:\\fakepath\\Test.zip")
            params.put("extensionUpgrade", "true")
            response = getConnectorService().executePostRequest("/console/extensionVerify.do", params)

            params.clear()

            getConnectorService().setExpectedHTTPResponseCode(302)
            response = getConnectorService().executePostRequest("/console/extensionInstall.do", params)
        } catch(AssertionError e) {
            // ePO redirects to a new URL (/console/extensionHome.do) which epo connector avoids handling - to avoid CircularRedirectException()
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        } finally {
            getConnectorService().setExpectedHTTPResponseCode(200)
        }

        return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully Installed TEF", response)
    }

    //Due to localization in ePO, server task names may not be listed in english.
    //Server tasks are listed in the [dbo].[OrionSchedulerTaskMT] table, by UID, and include
    //both a localized name and a UniqueKey (that will never change or be different based on localization)
    //As a result, all server task names that flow through this method should be UniqueKey values rather than
    //server task names as displayed in the ePO portal UI
    String getServerTaskUID(String UniqueKey) {
        String UID = null
        Map queryResult = Helper.epoDatabaseTableQueryWithResults(aasdk, "[dbo].[OrionSchedulerTaskMT]", "Id",
                "[UniqueKey]='${UniqueKey}'")  //This helper does not throw exceptions, so no try/catch required
        if(queryResult != null) {
            if (queryResult.keySet().size() == 1) {
                String idResult = queryResult[queryResult.keySet()[0]].toString()
                if (idResult!=null) {
                    if (idResult.startsWith("[Id:")) {
                        UID = idResult.substring("[Id:".length(), idResult.length()-1)
                        aasdk.Log.Info("Mapped ePO server task '${UniqueKey}' to UID '${UID}'")
                    } else {
                        aasdk.Log.Error("UID queryResult['${queryResult.keySet()[0]}'] for '${UniqueKey}' is malformed: '${idResult}'")
                    }
                } else {
                    aasdk.Log.Error("UID queryResult['${queryResult.keySet()[0]}'] for '${UniqueKey}' is null")
                }
            } else {
                aasdk.Log.Error("UID not found for '${UniqueKey}'")
            }
        } else {
            aasdk.Log.Error("Error getting UID for ePO server task '${UniqueKey}'")
        }
        return UID
    }

    /*
        This function, unlike the previous, looks at the Task Log page to fetch task details.
        This is useful to fetch the task details of triggered client tasks, which do not show up in the previous function.
        This function only looks at the last 10 tasks that were triggered to fetch its data.

        Return: (String) Task UID
    */

    String getServerTaskUIDFromTaskLog(String serverTaskName) {
        String response
        Map params = [:]

        params.put("sectionId", "orion.automation")
        params.put("tabId", "orion.tasklog")
        //To refresh ePo and we don't care the result
        try {
            response = getConnectorService().executeRequest("/core/orionTab.do", params)
        } catch (Throwable ignore) {}

        params.clear()
        params.put("datasourceAttr", "scheduler.tasklog.datasource.attr")
        params.put("filter", "scheduler.tasklog.filter.day")
        params.put("secondaryFilter", "")
        params.put("tableCellRendererAttr", "taskLogCellRenderer")
        params.put("count", "10") //Checks top 10 rows from the server task log.
        params.put("sortProperty", "OrionTaskLogTask.StartDate")
        params.put("sortOrder", "1")
        params.put("id", "taskLogTable")

        String UID = null
        try {
            params.each {k, v -> aasdk.Log.Debug(" executig .do command, /core/loadTableData.do: map values are ${k}:${v}")}
            response = getConnectorService().executeRequest("/core/loadTableData.do", params)

            JsonSlurper jsonSlurper = new JsonSlurper()
            def Json = jsonSlurper.parseText(response)
            if (Json != null) {
                for(taskItem in Json.get("tableContent")) {
                    String thisTaskName = (taskItem.get("cells")[0]).toString()
                    if(thisTaskName.toLowerCase().contains(serverTaskName.toLowerCase())) {
                        UID = taskItem.get("uid").toString()
                        aasdk.Log.Info("getServerTaskUIDFromTaskLog('${serverTaskName}') found UID '${UID}'")
                        return UID
                    }
                }
            }
        } catch(Throwable e) {
            // ePO redirects to a new URL (/console/extensionHome.do) which epo connector avoids handling - to avoid CircularRedirectException()
            aasdk.Log.Warn("getServerTaskUIDFromTaskLog('${serverTaskName}') caught throwable error:  " + e.getMessage())
        }
        aasdk.Log.Warn("getServerTaskUIDFromTaskLog('${serverTaskName}') could not find the task UID")
        return null
    }

    /*
        This function is used to fetch task information.
        Return: JSON String.
        Return Structure: {"Status":"Completed/Failed/In Progress","Start Date":<date>,"User Name":<user>,"Duration":<time string>,"Source":<source>,"Name":<task name>}
    */

    String getServerTaskInfo(String uid) {
        String taskDetails = null

        Map params = [:]
        params.put("registeredTypeID", "schedulertasklog")
        params.put("uid", uid)
        params.put("datasourceID", "scheduler.tasklog.datasource.attr")
        params.put("ajaxMode", "standard")

        try {

            String htmlSection = getConnectorService().executeRequest("/core/showRegisteredTypeDetails.do", params).toString()

            Map<String, String> retObj = new HashMap<String, String>()

            String taskTable = "<table>" + htmlSection.split("(<table class=\"orionPListColumnTable\" cellspacing=\"0\" cellpadding=\"0\">)")[1].split("</table>")[0] + "</table>"

            DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance()

            DocumentBuilder dBuilder = dbFactory.newDocumentBuilder()

            InputSource is = new InputSource(new StringReader(taskTable))

            Document doc = dBuilder.parse(is)

            NodeList nList = doc.getElementsByTagName("tr")
            for(int temp = 0; temp < nList.getLength(); temp++) {
                Node nNode = nList.item(temp)
                if(nNode.getNodeType() == Node.ELEMENT_NODE) {

                    Element eElement = (Element) nNode
                    String prop = eElement.getElementsByTagName("th").item(0).getTextContent()
                    prop = prop.substring(0, prop.length() - 1)
                    String value = eElement.getElementsByTagName("td").item(0).getTextContent()

                    retObj.put(prop, value)
                }
            }

            def retJson = new JSONObject(retObj)
            taskDetails = retJson.toString()

            aasdk.Log.Info("Task Details: " + taskDetails)


        } catch(AssertionError ex) {
            aasdk.Log.Error(uid + " - Error fetching server task details: ${ex.message}")
            return taskDetails
        }

        return taskDetails

    }

    /*
        This function is used to get the ID for a client task type that is listed under the Client Task Catalog ePO page.
        Return: String
    */

    String getClientTaskTypeId(String taskTypeName) {
        String requiredKey = null

        Map params = [:]
        params.put("sectionId", "PolicyMgmt")
        params.put("tabId", "TaskCatalog")

        try {
            def clientTaskPage = getConnectorService().executeRequest("/core/orionTab.do", params).toString().split("\\r?\\n")

            String clientTaskKeys = ""
            clientTaskPage.each {
                if(it.contains("OrionTree.privateLoad( \"TaskCatalogTree\"")) {
                    clientTaskKeys = it.toString().split(",")[1]
                }
            }

            // TODO: better way to replace unicode characters.
            clientTaskKeys = clientTaskKeys.replace("\\u0022", "\"")
            clientTaskKeys = clientTaskKeys.replace("\\u003c", "<")
            clientTaskKeys = clientTaskKeys.replace("\\u003e", ">")
            clientTaskKeys = clientTaskKeys.replace("\\u002f", "/")
            aasdk.Log.Info("clientTaskKeys: " + clientTaskKeys)

            requiredKey = clientTaskKeys.split("(node label=\"" + taskTypeName + "\" key=\")")[1].split("(\")")[0].substring(1)
            aasdk.Log.Info("Task Type ID obtained after parsing: " + requiredKey)

            if(StringUtils.isNumeric(requiredKey)) {
                return requiredKey
            } else {
                requiredKey = null
                return requiredKey
            }

        } catch(AssertionError ex) {
            aasdk.Log.Error("Unable to fetch task type ID: ${ex.message}")
            return requiredKey
        }

    }

    /*
        This function is used to get the ID for a user-created client task that is listed under the Client Task Catalog ePO page.
        Return: String
    */

    String getClientTaskId(String clientTaskName) {
        String taskObjectId = null
        aasdk.Log.Info("Checking to see if " + clientTaskName + " task is present.")

        try {

            AResult findClientTask = this.Run(RemoteCommand: "clienttask.find", searchText: clientTaskName)

            if(findClientTask.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                String resultText = findClientTask.result
                if(resultText.startsWith("OK:")) {
                    resultText = resultText.replaceFirst("OK:", "")
                }

                resultText.split("\\r?\\n").each {
                    if(it.contains("objectId:")) {
                        taskObjectId = it.split(":")[1].trim()
                    }
                }
                if(taskObjectId) {
                    aasdk.Log.Info(clientTaskName + " - Object ID: " + taskObjectId)
                    return taskObjectId
                } else
                    aasdk.Log.Info("Did not find objectid, probably task=" + clientTaskName + " does not exist")
            } else {
                aasdk.Log.Error("Unable to find task=" + clientTaskName + ", AResult=" + findClientTask.properties.toMapString())
            }

        } catch(AssertionError ex) {
            aasdk.Log.Error(clientTaskName + " task search. Exception : ${ex.message}")
        }

        return taskObjectId
    }

    /*
		This function is used to get the task object(map) for a user-created client task that is listed under the Client Task Catalog ePO page.
		Return: Map
	*/

    Map getClientTask(String clientTaskName) {
        // TODO: Do I search for exact match as specifying a search text can match multiple tasks
        aasdk.Log.Info("Checking if \"${clientTaskName}\" task is present.")
        Map taskObject = [:]
        try {

            AResult findClientTask = this.Run(RemoteCommand: "clienttask.find", searchText: clientTaskName, ":output": "json")

            if(findClientTask.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                JsonSlurper jsonSlurper = new JsonSlurper()
                String resultText = findClientTask.result
                if(resultText.startsWith("OK:")) {
                    resultText = resultText.replaceFirst("OK:", "")
                }
                def Json = jsonSlurper.parseText(resultText)

                if(!(Json.isEmpty())) {
                    aasdk.Log.Info(clientTaskName + " - Object map: ${Json}")
                    // TODO: Do I search for exact match as specifying a search text can match multiple tasks
                    taskObject = Json[0]
                } else
                    aasdk.Log.Error("Could not find the task \"${taskName}\". Probably the task was not created correctly.")
            } else {
                aasdk.Log.Error("Error finding client task ${clientTaskName}")
            }

        } catch(AssertionError ex) {
            aasdk.Log.Error("AssertionError when finding \"${clientTaskName}\" task search. Exception : ${ex.message}")
        } catch(Exception ex) {
            aasdk.Log.Error("Generic exception when finding \"${clientTaskName}\" task search. Exception : ${ex.message}")
        }

        return taskObject
    }


    AResult UpdateServerTask(String serverTaskName, boolean enabled) {
        aasdk.Log.Info("UpdateServerTask( '${serverTaskName}', ${enabled.toString()})")
        String UID = getServerTaskUID(serverTaskName)
        if (UID==null) {
            aasdk.Log.Error("UpdateServerTask failed to find task '${serverTaskName}'")
            return new AResult(Constants.RESULT_TYPE.ERROR, "UpdateServerTask failed to find task '${serverTaskName}'", null)
        }

        String response = null
        Map params = [:]

        params.put("actionId", "scheduler.disable.tasks")
        params.put("registeredTypeUID", "scheduler")
        params.put("datasourceAttr", "orion.scheduler.datasource.attr")
        params.put("selectionType", "SINGLE")
        params.put("UIDs", UID)

        try {
            if(enabled) {
                response = getConnectorService().executePostRequest("/scheduler/enableTasks.do", params)
            } else {
                response = getConnectorService().executePostRequest("/scheduler/disableTasks.do", params)
            }
        } catch(AssertionError e) {
            // ePO redirects to a new URL (/console/extensionHome.do) which epo connector avoids handling - to avoid CircularRedirectException()
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        if(response && (response.toLowerCase().contains("update_occurred"))) {
            aasdk.Log.Info("Successfully updated server task")
            return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully updated server task", response)
        } else {
            return new AResult(Constants.RESULT_TYPE.ERROR, "Error detected when updating server task", response)
        }
    }

    boolean editEpoDisasterRecoverySnapshotTask() {
        String UID = getServerTaskUID("dr.snapshot.server.task")
        if (UID==null) {
            aasdk.Log.Warn("editEpoDisasterRecoverySnapshotTask could not find SnapshotTask")
            return false
        } else {
            aasdk.Log.Info("editEpoDisasterRecoverySnapshotTask UID: "+UID)
        }

        try {
            String response = null
            Date now = new Date()
            use(TimeCategory) {
                // Ensure that multiple PODs triggered via. scripts do not start disaster recovery at the same time
                int randomHour = new Random().nextInt(60)
                now += 12.hours + randomHour.minutes
            }
            String year = now.format("yyyy")
            String month = now.format("MM")
            String day = now.format("dd")
            String hour24 = now.format("HH")
            String hour12 = now.format("hh")
            String minute = now.format("mm")
            String ampm = now.format("aa")

            String scheduleSettings = "<settings><start_date>" +
                    "<y>${year}</y>" +
                    "<m>${month}</m>" +
                    "<d>${day}</d>" +
                    "</start_date><type>DAILY</type><periods><period><type>AT</type>" +
                    "<time>${hour24}:${minute}</time>" +
                    "</period></periods></settings>"


            Map params = [:]
            params.put("UIDs", UID)
            getConnectorService().setExpectedHTTPResponseCode(302)
            response = getConnectorService().executePostRequest("/scheduler/schedulerEditTask.do", params)

            params = [:]
            params.put("wizardCurrentPage", "schedule")
            params.put("periodType", "DAILY")
            params.put("endDateRadio", "none")
            params.put("atbetween_0", "AT")
            params.put("at_0_hour", hour12)
            params.put("at_0_minute", minute)
            params.put("at_0_ampm", ampm)
            params.put("scheduleSettings", scheduleSettings)
            params.put("orion.wizard.step", "next")
            getConnectorService().setExpectedHTTPResponseCode(302)
            response = getConnectorService().executePostRequest("/scheduler/updateSchedule.do", params)

            params = [:]
            getConnectorService().setExpectedHTTPResponseCode(200)
            response = getConnectorService().executeRequest("/scheduler/schedulerSaveTask.do", params)

            aasdk.Log.Info("Rescheduled EpoDisasterRecoverySnapshotTask - ${hour12}:${minute} ${ampm}")
            return true
        } catch(AssertionError e) {
            aasdk.Log.Debug("Exception when updating server task - " + e.getMessage())
            aasdk.Log.Warn(e.message)
            return false
        }
    }

    Boolean deleteClientTask(String taskId) {
        String response
        Map params = [:]
        try {
            params.put("toID", taskId)
            params.each {k, v -> aasdk.Log.Debug(" executig .do command, /PolicyMgmt/DeleteTask.do: map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/PolicyMgmt/DeleteTask.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("error")) {
                aasdk.Log.Error("post to /PolicyMgmt/DeleteTask.do failed with errors ${response}")
            }
        } catch(AssertionError e) {
            aasdk.Log.Error("output from /PolicyMgmt/DeleteTask.do exception is ${e.getMessage()}")
            return false
        }
        return true
    }

    /*
        This function duplicates an existing policy
        Inputs:
            Map (Example => featureName: "Drive Encryption", typeName: "Product Settings", objectName: "My Default", "EEADMIN_1000")
            String (Name for the duplicate policy)
     */

    boolean duplicatePolicy(Map oldPolicy, String newPolicyName) {
        String response

        try {
            Map params = [:]
            params.put("poName", newPolicyName)
            params.put("poID", oldPolicy.get("objectId").toString())
            params.put("typeID", oldPolicy.get("typeId").toString())
            params.put("prodID", oldPolicy.get("productId").toString())
            params.put("polNotes", "Created by AASDK.")

            response = getConnectorService().executeRequest("/PolicyMgmt/DuplicatePolicyOnCatalog.do", params)

            aasdk.Log.Info("duplicatePolicy() Response: ${response.toString()}")
        } catch(AssertionError ex) {
            aasdk.Log.Error("Unable to duplicate policy: ${ex.message}")
            return false
        }

        return true
    }



    /*
        This function is used to check for new product events
        Inputs:
            String productCode, ArrayList<Machine> machineObjects, long startTime
        Outpus:
            String percentComplete
     */
    boolean checkProductInstallEvents(ArrayList<String> hostsWithNoNewEvents, String productCode, long startTime) {
        /*
         ePO does not update percentage until it finds related EPOProductEvents.
         Help find machines that did not send NEW EPOProductEvents for the productCode
         */
        long timeElapsedMs = (System.currentTimeSeconds() - startTime) * 1000
        String squidWhere = "(and(eq EPOProductEvents.ProductCode \"${productCode}\")(eq EPOProductEvents.Type \"Install\")(newerThan EPOProductEvents.DetectedUTC ${timeElapsedMs}))"
        AResult theResult = this.Run(RemoteCommand: "core.executeQuery", target: "EPOProductEvents", where: squidWhere, ":output": "json")
        if (theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            Map[] productEventsJson
            try {
                productEventsJson = new JsonSlurper().parseText(theResult.getResult().toString().replaceFirst("OK:", ""))
            } catch(Exception ex) {
                aasdk.Log.Warn("checkProductInstallEvents | Exception parsing ePO events for productCode=" + productCode + ", ex: " + ex.getMessage())
            }

            if (null == productEventsJson || productEventsJson.size() == 0) {
                aasdk.Log.Trace("checkProductInstallEvents | Failed to find any event for productCode=" + productCode)
            } else {
                hostsWithNoNewEvents.retainAll{ hostName ->
                    !productEventsJson.any { it.get("EPOProductEvents.HostName", "empty").equalsIgnoreCase(hostName) }
                }
                return true
            }
        }
        return false
    }

    boolean setSolidcoreLicense() {
        aasdk.Log.Info("Setting Solidcore License")
        String response

        try {
            Map params = [:]
            params.put("changeControlLicenseKey", "XL17-ZCWK-K7E2-9PZY-OT6V")
            params.put("applicationControlLicenseKey", "ZM7H-FX52-3SFL-TR5Z-MAG3")
            params.put("integrityControlLicenseKey", "K5DA-AG51-5AR3-OB99-WTDG")
            params.put("reconciliationLicenseKey", "R47G-KK2S-MD9B-AG30-1SA6")
            response = getConnectorService().executeRequest("/SOLIDCORE_META/saveSettings.do", params)
        } catch(AssertionError ex) {
            aasdk.Log.Error("Unable to set Solid Core license: ${ex.message}")
            return false
        }
        // On running the above you should expect the below response:
        // {"returnCode":{"code":0},"result":[]}
        if(response.contains("\"code\":0")) {
            return true
        }
        return false
    }

    /*
        Creates a client task to solidify client machines.
     */

    boolean createSolidificationTask() {
        String response

        try {
            // Create client task to solidify client.

            String solidificationTaskName = "Solidify client"

            String requiredKey = getClientTaskTypeId("SC: Enable")

            if(!requiredKey) {
                aasdk.Log.Error("Unable to fetch Task Type ID for SC: Enable.")
                return false
            }

            aasdk.Log.Info("SC: Enabled Key: " + requiredKey)

            Map params = [:]
            params.clear()
            params.put("treeIndex", "0SOLIDCORE_META")
            params.put("ajaxMode", "standard")
            response = getConnectorService().executeRequest("/PolicyMgmt/setSelectedNode.do", params)

            params.clear()
            params.put("typeSelected", requiredKey)
            params.put("taskType", requiredKey)
            params.put("returnTo", "/PolicyMgmt/TaskCatalog.do")
            params.put("nodeID", "")
            response = getConnectorService().executeRequest("/PolicyMgmt/newTask.do", params)
            boolean enableObserveMode = Boolean.parseBoolean(aasdk.Config.getUserParamItem("Enable_Observe_Mode"))
            boolean setEnableMode = Boolean.parseBoolean(aasdk.Config.getUserParamItem("Set_Enable_Mode"))
            boolean disableMP = Boolean.parseBoolean(aasdk.Config.getUserParamItem("Disable_MP"))
            boolean disableSAU = Boolean.parseBoolean(aasdk.Config.getUserParamItem("Disable_SAU"))
            boolean enableInventoryMode = Boolean.parseBoolean(aasdk.Config.getUserParamItem("Enable_Inventory_Mode"))

            params.clear()
            params.put("taskname", solidificationTaskName)
            params.put("taskdesc", "Client task for solidifying client")
            params.put("scorPlatforms", "WIN")
            params.put("scorWinSubPlatforms", "OTHERS")
            params.put("scorUnixSubPlatforms", "LIN_SOL_WR")
            params.put("enableFim", "on")
            params.put("enableAwl", "on")
            params.put("reboot_if_required", "on")
            params.put("activation", "fullActivation")
            params.put("workflow_id", "")
            params.put("comment", "")
            params.put("ajaxMode", "standard")

            if(enableObserveMode) {
                aasdk.Log.Info("Solidification task Enabling the Observe mode." )
                params.put("observationMode", "on")
                params.put("solidificationPriorityId", "2")
                params.put("inventoryFetchRequired", "on")
            } else if(setEnableMode) {
                aasdk.Log.Info("Solidification task Running with Enable mode." )
                params.put("solidificationPriorityId", "2")
                params.put("inventoryFetchRequired", "on")
            } else if(enableInventoryMode) {
                aasdk.Log.Info("Solidification task Enabling the Inventory mode." )
                params.put("enableinventoryMode", "on")
                params.put("solidificationPriorityId", "2")
                params.put("inventoryFetchRequired", "on")
            } else {
                params.put("inventoryFetchRequired", "")
                params.put("solidificationPriorityId", "0")
            }
            if(disableMP){
                params.put("mpDisabled", "on")
            }
            if(disableSAU){
                params.put("sauDisabled", "on")
            }
            response = getConnectorService().executeRequest("/PolicyMgmt/saveTask.do", params)
            aasdk.Log.Info("Solidification task should be created." + response)

            // Check to see if task got created properly.

            aasdk.Log.Debug("Checking to see if Solidification task got created properly.")

            String taskObject = this.getClientTaskId(solidificationTaskName)

            if(taskObject)
                return true
            else
                return false

        } catch(AssertionError ex) {
            aasdk.Log.Error("Unable to create solidification task: ${ex.message}")
            return false
        }

    }

    /*
        Creates a client task to put Solidcore on client machines to Update mode.
     */

    boolean createSCBUMTask() {
        String response

        try {
            // Create client task.

            String taskName = "Set Update Mode"

            String requiredKey = getClientTaskTypeId("SC: Begin Update Mode")

            if(!requiredKey) {
                aasdk.Log.Error("Unable to fetch Task Type ID for SC: Begin Update Mode.")
                return false
            }

            aasdk.Log.Info("SC: Begin Update Mode Key: " + requiredKey)

            Map params = [:]
            params.put("treeIndex", "0SOLIDCORE_META")
            params.put("ajaxMode", "standard")
            response = getConnectorService().executeRequest("/PolicyMgmt/setSelectedNode.do", params)

            params.clear()
            params.put("typeSelected", requiredKey)
            params.put("taskType", requiredKey)
            params.put("returnTo", "/PolicyMgmt/TaskCatalog.do")
            params.put("nodeID", "")
            response = getConnectorService().executeRequest("/PolicyMgmt/newTask.do", params)

            params.clear()
            params.put("taskname", taskName)
            params.put("taskdesc", "Client task for setting solidcore to enabled mode.")
            params.put("workflow_id", "")
            params.put("comment", "")
            params.put("ajaxMode", "standard")
            response = getConnectorService().executeRequest("/PolicyMgmt/saveTask.do", params)
            aasdk.Log.Info("SC: Begin Update Mode task should be created." + response)

            // Check to see if task got created properly.
            aasdk.Log.Debug("Checking to see if SC: Begin Update Mode task got created properly.")

            String taskObject = this.getClientTaskId(taskName)

            if(taskObject)
                return true
            else
                return false

        } catch(AssertionError ex) {
            aasdk.Log.Error("Unable to create SC: Begin Update Mode task: ${ex.message}")
            return false
        }

    }

    /*
       Creates a task to end 'Update' mode of Solidcore on client machines.
    */

    boolean createSCEUMTask() {
        String response

        try {
            // Create client task.

            String taskName = "Stop Update Mode"

            String requiredKey = getClientTaskTypeId("SC: End Update Mode")

            if(!requiredKey) {
                aasdk.Log.Error("Unable to fetch Task Type ID for SC: End Update Mode.")
                return false
            }

            aasdk.Log.Info("SC: End Update Mode Key: " + requiredKey)

            Map params = [:]
            params.put("treeIndex", "0SOLIDCORE_META")
            params.put("ajaxMode", "standard")
            response = getConnectorService().executeRequest("/PolicyMgmt/setSelectedNode.do", params)

            params.clear()
            params.put("typeSelected", requiredKey)
            params.put("taskType", requiredKey)
            params.put("returnTo", "/PolicyMgmt/TaskCatalog.do")
            params.put("nodeID", "")
            response = getConnectorService().executeRequest("/PolicyMgmt/newTask.do", params)

            params.clear()
            params.put("taskname", taskName)
            params.put("taskdesc", "Client task for ending solidcore enabled mode.")
            params.put("comment", "")
            params.put("ajaxMode", "standard")
            response = getConnectorService().executeRequest("/PolicyMgmt/saveTask.do", params)
            aasdk.Log.Info("SC: End Update Mode task should be created." + response)

            // Check to see if task got created properly.

            aasdk.Log.Debug("Checking to see if SC: End Update Mode task got created properly.")

            String taskObject = this.getClientTaskId(taskName)

            if(taskObject)
                return true
            else
                return false

        } catch(AssertionError ex) {
            aasdk.Log.Error("Unable to create SC: End Update Mode task: ${ex.message}")
            return false
        }

    }

    /*
        Run the specified task relating to Solidcore.
    */

    boolean runSolidcoreClientTask(String taskName, String clientName, int taskTimeoutMinutes = 5) {
        try {
            aasdk.Log.Info("Checking to see if " + taskName + " task is present.")

            String taskId
            taskId = this.getClientTaskId(taskName)

            if(!taskId) {
                aasdk.Log.Info(taskName + " was not present. Trying to create it.")

                boolean taskCreationResult = false

                if(taskName == "Solidify client")
                    taskCreationResult = this.createSolidificationTask()
                else if(taskName == "Set Update Mode")
                    taskCreationResult = this.createSCBUMTask()
                else if(taskName == "Stop Update Mode")
                    taskCreationResult = this.createSCEUMTask()

                if(taskCreationResult)
                    taskId = this.getClientTaskId(taskName)
                else {
                    aasdk.Log.Error("Problem creating task.")
                    return false
                }
            }

            // Run the required task.

            aasdk.Log.Info("Run task: " + taskName)

            AResult theResult = this.Run(RemoteCommand: "clienttask.run", names: clientName, productId: "SOLIDCORE_META", taskId: taskId)
            if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                aasdk.Log.Info(taskName + " started. Giving the task ${taskTimeoutMinutes.toString()} minutes to complete.")

                String serverTaskId = this.getServerTaskUIDFromTaskLog(taskName)
                if (serverTaskId==null) {
                    aasdk.Log.Error("Server task '${taskName}' not found")
                    return false
                }
                aasdk.Log.Info("Server task UID: " + serverTaskId)

                long startTime = System.currentTimeMillis()
                long waitTime = Constants.minutesToMilliseconds(taskTimeoutMinutes).toLong() // 5 minutes or 300 seconds by default.
                long endTime = startTime + waitTime

                while(System.currentTimeMillis() < endTime) {
                    def taskInfo = this.getServerTaskInfo(serverTaskId)

                    JsonSlurper jsonSlurper = new JsonSlurper()
                    def Json = jsonSlurper.parseText(taskInfo)
                    if(Json.Status == "Completed") {
                        aasdk.Log.Info("Task completed successfully.")
                        return true
                    } else if(Json.Status == "Failed") {
                        aasdk.Log.Info("Task failed to complete successfully.")
                        return false
                    }

                    //Sleep 30 seconds
                    sleep(30000)
                }

                // Checking one last time, because I'm a nice guy...
                def taskInfo = this.getServerTaskInfo(serverTaskId)

                JsonSlurper jsonSlurper = new JsonSlurper()
                def Json = jsonSlurper.parseText(taskInfo)
                if(Json.Status == "Completed") {
                    aasdk.Log.Info("Task completed successfully.")
                    return true
                } else if(Json.Status == "Failed") {
                    aasdk.Log.Error("Task failed to complete successfully.")
                    return false
                } else {
                    aasdk.Log.Error("The task is taking longer than expected to complete. It is still ongoing. Status can be checked on the ePO.")
                    return false
                }

            } else {
                aasdk.Log.Error(taskName + " could not be started.")
            }


        } catch(AssertionError ex) {
            aasdk.Log.Error(taskName + " task failed: ${ex.message}")
            return false
        }

        return false

    }

    boolean runPopulateServerPropertiesCmd(String entries){
        AResult theResult = this.Run(RemoteCommand: "PopulateServerPropertiesCmd", entries: entries)
        if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            try {
                return theResult.result.replaceFirst("OK:", "").trim()
            } catch(Exception ex) {
                return "Exception running Remote Command6 PopulateServerPropertiesCmd: ${entries}, error: ${ex.message}"
            }
        } else {
            return "Failed to run Remote Command PopulateServerPropertiesCmd: ${entries}, error: ${theResult.result}"
        }

    }

    String linkCloudbridgeTenant(String type, Integer tenant){
        AResult theResult = this.Run(RemoteCommand: "cloudbridge.linkTenant", type: type, tenant: tenant)
        if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            try {
                return theResult.result
            } catch(Exception ex) {
                return "Exception running Remote Command6 cloudbridge.linkTenant: type: ${type} tenant: ${tenant}, error: ${ex.message}"
            }
        } else {
            return "Failed to run Remote Command cloudbridge.linkTenant: type: ${type} tenant: ${tenant}, error: ${theResult.result}"
        }
    }

    boolean runClientTask(String taskName, String clientNames, String productId = "EPOAGENT3000", int retries = 3, long waitTime = Constants.minutesToMilliseconds(60)) {

        boolean status = false
        int max_retries = retries + 1
        int attempts = 0

        try {
            def taskObject = this.getClientTask(taskName)
            int objectId = taskObject.get("objectId")
            aasdk.Log.Info("Clienttask objectId is ${objectId}")

            if(!objectId) {
                aasdk.Log.Error(taskName + " was not found. Look for hints above...")
                return false
            }

            // Run the required task.
            aasdk.Log.Info("Run task: " + taskName)

            long startTime = System.currentTimeMillis()
            long endTime = startTime + waitTime
            Boolean isProductDeployment = false
            Boolean isProductUninstall = false
            int serverTaskIdInt
            JsonSlurper jsonSlurper = new JsonSlurper()

            // Check if a product "installed successfully" ONLY on product deployment task and not on Update task (ex: PATCH)
            if(taskObject.get("typeName")) {
                if(taskObject.get("typeName") == "McAfee Agent: Product Deployment") {
                    isProductDeployment = true
                }
            } else if(taskName.contains("Deploy") && !taskName.toUpperCase().contains("PATCH-")) {
                isProductDeployment = true
            }

            // Check if a deployment task is an install/uninstall task based on naming convention
            if(taskName.toLowerCase().contains("uninstall")) {
                isProductUninstall = true
            }

            while(!status && attempts < max_retries) {
                attempts++
                AResult theResult = this.Run(RemoteCommand: "clienttask.run", names: clientNames, productId: productId, taskId: objectId, useAllAgentHandlers: true)
                if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                    aasdk.Log.Info(taskName + " started. Giving the task ${Constants.millisecondsToSeconds(waitTime)} seconds to complete.")

                    String serverTaskId = this.getServerTaskUIDFromTaskLog(taskName)
                    if (serverTaskId==null) {
                        aasdk.Log.Error("Server task '${taskName}' not found")
                        return false
                    }
                    aasdk.Log.Info("Server task UID: " + serverTaskId)

                    // Wait for the task to finish i.e get out of "In Progress" state
                    def Json
                    while(System.currentTimeMillis() < endTime) {
                        def taskInfo = this.getServerTaskInfo(serverTaskId)
                        Json = jsonSlurper.parseText(taskInfo)

                        if(Json.Status != "In Progress") {
                            break
                        }

                        // Sleep 30 seconds
                        Thread.sleep(Constants.secondsToMilliseonds(30))
                    }

                    // Check the state of the task (and its subtasks)
                    serverTaskIdInt = serverTaskId.toInteger()
                    if(Json.Status == "Completed" || Json.Status == "Failed") {
                        ArrayList failedClientList = []
                        if(isProductDeployment) {
                            getSubTasks(serverTaskIdInt).each {
                                if(it.get("status") == "Completed") {
                                    // Subtask completed, check if we got product install/uninstall message
                                    String message = getSubTaskLogMessage(it.get("id"))
                                    if(isProductUninstall) {
                                        aasdk.Log.Info(message)
                                        if(!(message =~ /.+Product .+ uninstallation succeeded.+/ || message =~ /(?i).+ uninstall.+succeeded.+/)) {
                                            aasdk.Log.Warn("Unable to get the product uninstallation successful message.")
                                            failedClientList.add(it.get("clientName"))
                                        } else {
                                            aasdk.Log.Info("Found product uninstall success message for " + it.get("clientName"))
                                        }
                                    } else {
                                        // The second condition is for MA 4.8, can be removed once we stop supporting it
                                        if(!(message =~ /.+Product .+ installation succeeded.+/ || message.contains("${taskName} successful") || message =~ /(?i).+ install.+succeeded.+/)) {
                                            aasdk.Log.Warn("Did not see product install success message for " + it.get("clientName"))

                                            // Check EPOProductEvents for a new event
                                            long sinceMilliSeconds = System.currentTimeMillis() - startTime
                                            String squidSelect = "(select EPOProductEvents.Type EPOProductEvents.InitiatorID EPOProductEvents.DetectedUTC EPOProductEvents.ProductCode)"
                                            String squidWhere = "(and(eq EPOProductEvents.HostName \"${it.get("clientName")}\")(eq EPOProductEvents.Type \"Install\")(newerThan EPOProductEvents.DetectedUTC ${sinceMilliSeconds})(eq EPOProductEvents.InitiatorID \"EPOSERVER_RUNNOW\"))"
                                            theResult = this.Run(RemoteCommand: "core.executeQuery", target: "EPOProductEvents", select: squidSelect, where: squidWhere, ":output": "json")
                                            if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                                                def eventJson
                                                try {
                                                    eventJson = jsonSlurper.parseText(theResult.result.replaceFirst("OK:", ""))
                                                } catch(Exception ex) {
                                                    aasdk.Log.Error("Exception parsing product install events for ${it.get("clientName")}, ex: ${ex.message}")
                                                    // Succeed Safely - Don't fail if the remote command could not fetch the right data
                                                    return
                                                }
                                                if(!eventJson.isEmpty() && eventJson[0].get("EPOProductEvents.ProductCode") && taskName.toUpperCase().contains(eventJson[0].get("EPOProductEvents.ProductCode"))) {
                                                    aasdk.Log.Trace("Found product install event for " + eventJson[0].get("EPOProductEvents.ProductCode") + " on ${it.get("clientName")}")
                                                } else {
                                                    aasdk.Log.Error("Did not see product install event for " + it.get("clientName"))
                                                    failedClientList.add(it.get("clientName"))
                                                }
                                            } else {
                                                // Succeed Safely - Don't fail if the remote command could not fetch the right data
                                                aasdk.Log.Error("Error getting product install events for " + it.get("clientName"))
                                            }

                                        } else {
                                            aasdk.Log.Trace("Found product install success message for " + it.get("clientName"))
                                        }
                                    }
                                } else {
                                    // Subtask did NOT complete, i.e failed
                                    String message = getSubTaskLogMessage(it.get("id"))
                                    aasdk.Log.Warn("Log message for failed subtask: " + message)
                                    failedClientList.add(it.get("clientName"))
                                }
                            }
                        } else {
                            getSubTasks(serverTaskIdInt).each {
                                if(it.get("status") != "Completed") {
                                    String message = getSubTaskLogMessage(it.get("id"))
                                    aasdk.Log.Warn("Log message for failed subtask: " + message)
                                    failedClientList.add(it.get("clientName"))
                                }
                            }
                        }

                        if(!failedClientList.isEmpty()) {
                            clientNames = failedClientList.join(",")
                            if(isProductDeployment) {
                                aasdk.Log.Debug("Task completed successfully but either subtask failed OR we did not see product install success message on: ${clientNames} ")
                            } else {
                                aasdk.Log.Debug("Clienttask subtask failed on ${clientNames}")
                            }
                            continue
                        }

                        if(Json.Status == "Completed") {
                            aasdk.Log.Info("Task completed successfully.")
                            status = true
                            return true
                        }

                    } else if(Json.Status == "In Progress") {
                        // Note: Don't retry if on some clients the MA messaging expired. Because on a retry
                        aasdk.Log.Error("The client task ${taskName} is taking longer than expected to complete. It is still ongoing after ${Constants.millisecondsToSeconds(waitTime)} seconds of waiting. Status can be checked on the ePO.")
                        aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_TIMEOUT, "Client task ${taskName}", clientNames)
                        break
                    } else {
                        // Unhandled Status
                        aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, "Client task ${taskName} has a status that is UNKNOWN to us ${Json.Status}", clientNames)
                        break
                    }

                    if(!status) {
                        aasdk.Log.Warn("Installation or upgrade of product ${productId} on ${clientNames} didn't succeed, try again with ${Constants.millisecondsToSeconds(endTime - System.currentTimeMillis())} seconds")
                        aasdk.Log.Warn("Retrying ${max_retries - attempts} more time(s) to run client task ${taskName} before giving up")
                        // TODO: Log subtask messages
                    }
                } else {
                    aasdk.Log.Error("Clienttask \"${taskName}\" could not be started.")
                }
            }
            if(!status) {
                aasdk.Log.Error("FAILED: Installation or upgrade of product ${productId} on ${clientNames} didn't succeed")
                // Log subtask messages for clientNames where task failed (or product was not installed)
                getSubTasks(serverTaskIdInt).each {
                    if(clientNames.contains(it.get("clientName"))) {
                        String message = getSubTaskLogMessage(it.get("id"))
                        aasdk.Log.Info("Log message for failed subtask: " + message)
                    }
                }
                return false
            }

        } catch(AssertionError ex) {
            aasdk.Log.Error(taskName + " task failed: ${ex.message}")
        }

        return false
    }


    Object getSubTasks(Integer serverTaskIdInt) {
        JsonSlurper jsonSlurper = new JsonSlurper()
        AResult theResult = this.Run(RemoteCommand: "tasklog.listSubtasks", taskLogId: serverTaskIdInt, ":output": "json")
        def Json = jsonSlurper.parseText("[]")
        if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            String resultText = theResult.result
            if(resultText.startsWith("OK:")) {
                resultText = resultText.replaceFirst("OK:", "")
                //aasdk.Log.Trace("resultText:" + resultText)
                try {
                    Json = jsonSlurper.parseText(resultText)
                } catch(Exception e) {
                    aasdk.Log.Warn("Failed to parse clienttask subtask Json for serverTaskId: ${serverTaskIdInt}")
                    return Json
                }
            } else {
                // Why is this at error level?
                aasdk.Log.Error("Error getting clienttask subtasks for serverTaskId: ${serverTaskIdInt} got ")
            }
        } else {
            aasdk.Log.Warn("Failed to get clienttask subtasks for serverTaskId: ${serverTaskIdInt}")
            return Json
        }

        // Fill in the subtask id and the client_name (like the underscore variable naming convention?)
        Json.eachWithIndex {
            subtask, index ->
                subtask["id"] = serverTaskIdInt + 1 + index
                if(subtask.get("name")) {
                    subtask["clientName"] = subtask.get("name").replace("Computer Name: ", "")
                } else {
                    subtask["clientName"] = ""
                }
        }
        return Json
    }


    String getSubTaskLogMessage(Integer taskLogId) {
        // To avoid JMx stripping off multi-line INFO log messages, get the JSON output so we can log all this in one line
        AResult theResult = this.Run(RemoteCommand: "tasklog.listMessages", taskLogId: taskLogId, ":output": "json")
        if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            try {
                return theResult.result.replaceFirst("OK:", "").trim()
            } catch(Exception ex) {
                return "Exception processing log message for clienttask subtask Id: ${taskLogId}, error: ${ex.message}"
            }
        } else {
            return "Failed to get log messages for clienttask subtask Id: ${taskLogId}, error: ${theResult.result}"
        }
    }

    //change name
    String getClientTaskIdByParenttType(String parentType, String taskType) {
        String response
        String taskId = null
        try {
            Map params = [:]
            params.put("prodID", parentType)


            response = getConnectorService().executeRequest("/PolicyMgmt/GetTaskTypes.do", params)

            aasdk.Log.Info("getClientTaskIdByParentType() Response: ${response.toString()}")
            JsonSlurper jsonSlurper = new JsonSlurper()
            def jsonData = jsonSlurper.parseText(response)
            aasdk.Log.Info("jsondata is " + jsonData)
            String actualValue = null
            String name = null
            if(jsonData instanceof ArrayList) {
                jsonData.each {it ->
                    name = it['name'].toString()
                    actualValue = it['id'].toString()
                    if(it['name'].toString().contains(taskType)) {
                        aasdk.Log.Info("taskId here is " + actualValue)
                        taskId = actualValue
                    }
                }
            }

        } catch(AssertionError ex) {
            aasdk.Log.Error("Unable to get client task Id: ${ex.message}")
            return taskId
        }

        return taskId
    }


    boolean createClientTask(String parentType, String taskType, String taskName, Map<String, Map> productCodesAndActions) {
        aasdk.Log.Info("starting creation of product install or remove task with name ${taskName}")
        String taskExists = getClientTaskId(taskName)

        if(taskExists) {
            aasdk.Log.Error("createClientTask(): task with this name ${taskName} already exists in ePO")
            return false
        }

        String taskID = getClientTaskIdByParenttType(parentType, taskType)
        if(taskID == null) {
            aasdk.Log.Error("createClientTask(): taskId for ${parentType} and ${taskType} was null ")
            return false
        }
        Integer taskId = Integer.parseInt(taskID.trim())
        aasdk.log.Info("createClientTask(): client task type id is ${taskId}")
        Map params = [:]
        String response

        params.put("sectionId", "PolicyMgmt")
        params.put("tabId", "TaskCatalog")
        aasdk.Log.Debug("createClientTask(): Posting to /core/orionTab.do, params: ${params}")
        try {
            response = getConnectorService().executeRequest("/core/orionTab.do", params)
        } catch(AssertionError ex) {
            aasdk.Log.Error("createClientTask(): Unable to get client task Id: ${ex.message}")
            aasdk.Log.Trace("createClientTask(): /core/orionTab.do got response: ${response}")
        }

        params.clear()
        params.put("typeSelected", taskId)
        params.put("taskType", taskId)
        params.put("returnTo", "/PolicyMgmt/TaskCatalog.do")
        params.put("feedbackUploadName", "")
        params.put("nodeID", "")
        aasdk.Log.Debug("createClientTask(): Posting to /PolicyMgmt/newTask.do, params: ${params}")
        try {
            response = getConnectorService().executePostRequest("/PolicyMgmt/newTask.do", params)
            // TODO: Empty response means failure!!
            if(null == response || response.trim().isEmpty()) {
                aasdk.Log.Error("createClientTask(): Posting to /PolicyMgmt/newTask.do failed, got empty response")
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("createClientTask(): output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
            }
        }

        params.clear()
        params = helperCreateClientTask(productCodesAndActions, taskName, false)
        aasdk.Log.Debug("createClientTask(): Posting to /PolicyMgmt/saveTask.do, params: ${params}")
        try {
            response = getConnectorService().executePostRequest("/PolicyMgmt/saveTask.do", params)
            // TODO: Empty (one new line) response means success!!
            if(null == response || !response.trim().isEmpty()) {
                aasdk.Log.Error("createClientTask(): Posting to /PolicyMgmt/saveTask.do failed with errors, got response: ${response}")
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("createClientTask(): output from exception is " + e.getMessage())
            aasdk.Log.Trace("createClientTask(): /PolicyMgmt/saveTask.do got response: ${response}")
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Warn(e.message)
            } else {
                aasdk.Log.Error(e.message)
                return false
            }
        }

        return true
    }

    private HashMap helperCreateClientTask(Map<String, Map> productCodesAndActions, String taskName, boolean taskCatalag) {

        HashMap params = [:]
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk, OSLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)

        ArrayList<Integer> ints = new ArrayList<Integer>()
        if(productCodesAndActions.size() == 1) {
            ints.add(1)
        } else {
            ints = 1..productCodesAndActions.size()
        }


        aasdk.Log.Info("range values are ${ints}")
        params.put("taskname", taskName)
        params.put("taskdesc", "")
        params.put("hiddenID_LocationItemIDList", ints.join(","))
        params.put("hiddenID_SelectedPlatforms", "")


        int index = 0
        productCodesAndActions.each {productCode, actions ->
            String productId = productCode.tokenize(":")[0]
            aasdk.Log.Info("ProductCode got inside helperCreateClientTask() is ${productId}")
            aasdk.Log.Info("ProductCode got inside helperCreateClientTask() is ${productCode.tokenize(":")}")
            Map argsToMatch = [:]

            argsToMatch.put("productID", productId)
            argsToMatch.put("packageBranch", actions.get("branch"))
            String packageLanguageId = remoteCommands.getMasterRepoKeyFromProductCodeAndParameters(productId, argsToMatch, "packageLangID")
            aasdk.Log.Info("packageLanguageId got here is ${packageLanguageId}")
            index++
            if(productCode.contains("EPOAGENT3700MACX")) {
                params.put("Checkbox_MAC", "on")
                params.put("select_platform_" + index, "MAC")
                params.put("hiddenID_SelectedPlatforms", "MAC")

            } else if(productCode.contains("EPOAGENT3700LYNX") || productCode.contains("EPOAGENT9000LYNX") || productCode.contains("EPOAGENT9000")) {
                params.put("Checkbox_Linux", "on")
                params.put("select_platform_" + index, "LINUX")
                params.put("hiddenID_SelectedPlatforms", "LINUX")

            } else if(productCode.contains("TIEPLAT_1000") || productCode.contains("TIESVR__1000") || productCode.contains("DXLPLAT_1000") || productCode.contains("DXLBROKR1000")
                    || productCode.contains("MAR_PLAT1000") || productCode.contains("MARSERV1000") || productCode.contains("EPOAGENT4600MLOS")) {
                params.put("Checkbox_MLOS", "on")
                params.put("select_platform_" + index, "LINUX|MLOS")
                params.put("hiddenID_SelectedPlatforms", "MLOS")
            } else {
                params.put("Checkbox_Windows", "on")
            }
            params.put("select_location_" + index, productCode)
            // This is a new param with MA 5.6.0+ (maybe bld 553+) with a new style version string
            String productCodeNew = remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(productId, actions.get("branch"), false)
            if(null != productCodeNew) {
                params.put("select_buildversion_value_1", productCodeNew)
            }

            if(actions.get("install")) {
                params.put("select_action_" + index, "Install")
            } else {
                params.put("select_action_" + index, "Remove")
            }
            //if upgrading MA, we need to handle differently
            //# Assumption is that MA is never coupled with other products , install or upgrade is always done separately
            params.put("select_language_" + index, packageLanguageId)
            params.put("select_branch_" + index, actions.get("branch"))
            params.put("select_hidden_value_" + index, "")
            params.put("cmd_line_" + index, actions.getOrDefault("cmdLineArgs", ""))
        }
        if(!taskCatalag) {
            params.put("maxNumberPostpone", 1)
            params.put("postpneTimeoutInterval", 20)
            params.put("postponeText", "")
        }
        params.put("cmd_line_@ID", "")
        return params

    }

    boolean createProductUpdateTask(String parentType, String taskType, String productCode, String taskName) {
        aasdk.Log.Info("starting creation of product update task with name ${taskName}")

        String taskExists = getClientTaskId(taskName)

        if(taskExists) {
            aasdk.Log.Warn("task with this name ${taskName} already exists in ePO. Will Attempt to reuse")
            return true
        }

        String taskID = getClientTaskIdByParenttType(parentType, taskType)
        if(taskID == null) {
            aasdk.Log.Error("taskId for ${parentType} and ${taskType} was null ")
            return false
        }
        Integer taskId = Integer.parseInt(taskID.trim())
        aasdk.log.Info("client task type id is ${taskId}")
        Map params = [:]
        String response
        try {
            params.put("sectionId", "PolicyMgmt")
            params.put("tabId", "TaskCatalog")

            response = getConnectorService().executeRequest("/core/orionTab.do", params)
            aasdk.Log.Debug("/core/orionTab.do Response: ${response.toString()}")

        } catch(AssertionError ex) {
            aasdk.Log.Error("Unable to get client task Id: ${ex.message}")
        }

        params.clear()

        try {
            aasdk.Log.Debug("Get to /core/loadTableData.do")
            params.put("datasourceAttr", "catalogDataSource")
            params.put("secondaryFilter", "")
            params.put("tableCellRendererAttr", "taskCellRenderer")
            //  params.put("count", "49")
            params.put("sortProperty", "taskname")
            params.put("id", "TaskCatalogTable")
            response = getConnectorService().executeRequest("/core/serverSettingsEdit.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("error")) {
                aasdk.Log.Error("Posting to /core/serverSettingsEdit.do failed with errors")
                aasdk.Log.Trace(response)
            }

        } catch(AssertionError e) {
            aasdk.Log.Error("output from exception is " + e.getMessage())
            return false
        }

        params.clear()

        try {
            aasdk.Log.Debug("Get to /core/loadTableData.do")
            params.put("datasourceAttr", "catalogDataSource")
            params.put("filter", "0" + parentType)
            params.put("secondaryFilter", "")
            params.put("tableCellRendererAttr", "taskCellRenderer")
            params.put("sortProperty", "taskname")
            params.put("id", "TaskCatalogTable")
            response = getConnectorService().executeRequest("/core/loadTableData.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("error")) {
                aasdk.Log.Error("get  to /core/loadTableData.do failed with errors $response")
            }

        } catch(AssertionError e) {
            aasdk.Log.Error("output from exception is " + e.getMessage())
            return false
        }

        params.clear()

        try {
            aasdk.Log.Debug("Get to /PolicyMgmt/setSelectedNode.do")
            params.put("treeIndex", "0" + parentType)

            response = getConnectorService().executeRequest("/PolicyMgmt/setSelectedNode.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("error")) {
                aasdk.Log.Error("get  to /PolicyMgmt/setSelectedNode.do failed with errors $response")
            }
            //println response
        } catch(AssertionError e) {
            aasdk.Log.Error("output from exception is " + e.getMessage())
            return false
        }

        params.clear()

        try {
            aasdk.Log.Debug("Get to /PolicyMgmt/prepareNewTask.do")
            params.put("treeIndex", "0" + parentType)

            response = getConnectorService().executeRequest("/PolicyMgmt/prepareNewTask.do", null)
            aasdk.Log.Trace(response)
            if(response && response.contains("error")) {
                aasdk.Log.Error("get  to /PolicyMgmt/prepareNewTask.do failed with errors $response")
            }
        } catch(AssertionError e) {
            aasdk.Log.Error("output from exception is " + e.getMessage())
            return false
        }
        params.clear()
        params.put("typeSelected", taskId)
        params.put("taskType", taskId)
        params.put("returnTo", "/PolicyMgmt/TaskCatalog.do")
        params.put("nodeID", "")

        try {
            aasdk.Log.Debug("Posting to /PolicyMgmt/newTask.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/PolicyMgmt/newTask.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("error")) {
                aasdk.Log.Error("Posting to /PolicyMgmt/newTask.do failed with errors")
                aasdk.Log.Trace(response)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
            }
        }

        params.clear()
        params.put("taskname", taskName)
        params.put("taskdesc", "")
        params.put("maxNumberPostpone", 1)
        params.put("postpneTimeoutInterval", 20)
        params.put("postponeText", "")
        params.put("includeAllSoftware", "false")
        params.put("exclusionList", productCode)

        try {
            aasdk.Log.Debug("Posting to /PolicyMgmt/saveTask.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/PolicyMgmt/saveTask.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("error")) {
                aasdk.Log.Error("Posting to /PolicyMgmt/saveTask.do failed with errors $response")
            }
            //println response
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Warn(e.message)
            } else {
                aasdk.Log.Error(e.message)
                return false
            }
        }

        params.clear()
        params.put("taskname", taskName)
        params.put("taskdesc", "")
        params.put("includeAllSoftware", "false")
        params.put("exclusionList:", productCode)

        try {
            aasdk.Log.Debug("Posting to /PolicyMgmt/TaskCatalog.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/PolicyMgmt/TaskCatalog.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("error")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /PolicyMgmt/TaskCatalog.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Warn(e.message)
            } else {
                aasdk.Log.Error(e.message)
                return false
            }
        }

        return true
    }

    boolean setMARRegisteredServer(String marFqdn, String registeredServerName) {
        AResult remoteCommandOut = this.Run(RemoteCommand: "rs.add-server", name: registeredServerName, type: "MAR Server", URI: "rs:params?location=https://${marFqdn}/mar/api".toString())
        return remoteCommandOut.ResultType == Constants.RESULT_TYPE.SUCCESS
    }

    AResult listRegisteredServers() {
        AResult remoteCommandOut = this.Run(RemoteCommand: "rs.list-server")
        return remoteCommandOut
    }

    AResult SetTIEServerOperationMode(String nodeID, String operationMode) {
        String response = null
        HashMap nullParams = [:]
        HashMap params = [:]

        params.put("sid", "tie.server.topology.config.setting")
        try {
            aasdk.Log.Debug("Getting from /core/serverSettingsEdit.do")
            response = getConnectorService().executeRequest("/core/serverSettingsEdit.do", params)
            //aasdk.Log.Info(response)
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        params.clear()
        params.put("selectedNodeId", "${nodeID}".toString())
        try {
            aasdk.Log.Debug("Posting to /TIEServerMgmt/handleSelectedTieServerInfoDisplay.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/TIEServerMgmt/handleSelectedTieServerInfoDisplay.do", params, nullParams)
            aasdk.Log.Info(response)
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        //#Operation modes are Master - 0, Write-Only Master 1, Slave 2, Reporting Slave 3, subject to change
        params.clear()
        params.put("newOperationMode", operationMode)
        try {
            aasdk.Log.Debug("Posting to /TIEServerMgmt/updateSelectedTieServerOperationMode.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/TIEServerMgmt/updateSelectedTieServerOperationMode.do", params, nullParams)
            aasdk.Log.Info(response)
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        params.clear()
        try {
            aasdk.Log.Debug("Posting to /TIEServerMgmt/saveTieTopologyServerSettings.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            getConnectorService().setExpectedHTTPResponseCode(302)
            response = getConnectorService().executePostRequest("/TIEServerMgmt/saveTieTopologyServerSettings.do", params)
            aasdk.Log.Trace(response)
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        } finally {
            getConnectorService().setExpectedHTTPResponseCode(200)
        }

        return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully set TIE Server as Master", response)
    }


    AResult setCloudBridgeValues(String cloudBridgeVersion) {
        String cloudEpoUrl = "https://ui1.manage.mcafee.com"
        AResult cloudBridgeResult = this.Run(RemoteCommand: "epo.cloudbridge.setCloudEpoPodURLCommand", url: cloudEpoUrl)
        if(Constants.RESULT_TYPE.SUCCESS != cloudBridgeResult.ResultType) {
            String errMsg = "Unable to set CloudBridge EPO POD URL."
            aasdk.Log.Debug(errMsg)
            return new AResult(Constants.RESULT_TYPE.ERROR, errMsg, cloudBridgeResult)
        }

        /*
        String provisioningUrl = "https://beta.provision.manage.mcafee.com/provision/v2"
        cloudBridgeResult = this.Run(RemoteCommand: "epo.cloudbridge.setProvisioningServiceURLCommand", url: provisioningUrl)
        if(Constants.RESULT_TYPE.SUCCESS != cloudBridgeResult.ResultType) {
            String errMsg = "Unable to set CloudBridge provisioining URL."
            aasdk.Log.Debug(errMsg)
            return new AResult(Constants.RESULT_TYPE.ERROR, errMsg, cloudBridgeResult)
        }
        */

        HashMap params = getCloudBridgeParams(cloudBridgeVersion)
        AResult res = postCloudBridgeData(params)
        if(Constants.RESULT_TYPE.SUCCESS != res.getResultType()) {
            aasdk.Log.Warn("There was an error saving the CloudBridge settings.")
            aasdk.Log.Warn("We'll clear the data and try again in 5 seconds...")
            res = this.clearCloudBridgeData()
            Thread.sleep(5000)
            res = postCloudBridgeData(params)
        }
        if(Constants.RESULT_TYPE.SUCCESS != res.getResultType()) {
            return res
        }

        String response
        String getURL = "/CloudLink/viewCloudlinkSettings.do"
        params = [:]
        params.put('uid', 'epo.cloudbridge.server.settings')

        try {
            aasdk.Log.Debug("GETting from ${getURL}")
            response = getConnectorService().executeRequest(getURL, params)
            aasdk.Log.Trace(response)
            if(response) {
                if(response.contains('Not Linked')) {
                    return new AResult(Constants.RESULT_TYPE.ERROR, 'CloudBridge is *not* linked', null)
                }
            } else {
                return new AResult(Constants.RESULT_TYPE.ERROR, 'CloudBridge is *not* linked', null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Error(e.getMessage())
            return new AResult(Constants.RESULT_TYPE.ERROR, e.getMessage(), null)
        }

        return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully set values and verified link status for CloudBridge", response)
    }

    private HashMap<String, String> getCloudBridgeParams(String cloudBridgeVersion) {
        HashMap params = [:]
        if(cloudBridgeVersion.startsWith("1.0")) {
            params.clear()
            //#TODO: do we need epo behind bps tenant?
            params.put("companyName", "Intel Corp")
            params.put("customerType", "Corporation")
            params.put("numEmployees", "7000")
            params.put("language", "en-US")
            params.put("address1", "1")
            params.put("address2", "2")
            params.put("country", "US")
            params.put("city", "Hillsboro")
            params.put("stateProv", "OR")
            params.put("zipPostal", "97124")
            params.put("firstName", "Parvathy")
            params.put("lastName", "S")
            params.put("phoneNumber", "9711234567")
            params.put("emailAddress", "parvathy.s@intel.com")
            params.put("confirmEmailAddress", "parvathy.s@intel.com")
            params.put("licenseAgreement1", "on")
        } else {
            Credential cloudBridgeCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CLOUDBRIDGE)
            params.clear()
            //#TODO: do we need epo behind bps tenant?
            params.put("username", cloudBridgeCreds.username)
            params.put("password", cloudBridgeCreds.password)
            params.put("confirmPassword", cloudBridgeCreds.password)
            params.put("licenseAgreement1", "on")
        }

        return params
    }

    private AResult postCloudBridgeData(Map params) {
        AResult toReturn = new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully saved CloudBridge settings.", null)
        String postURL = "/CloudLink/saveCloudlinkSettings.do"
        aasdk.Log.Debug("POSTing to ${postURL}")

        try {
            //#This is a bug in proxy, we need to call post when have a newer proxy
            getConnectorService().setExpectedHTTPResponseCode(302)
            String response = getConnectorService().executePostRequest(postURL, params)
            aasdk.Log.Trace(response)
            if(response && (response.contains('A problem occurred') || response.contains("See 'orion.log' for details.") || response.contains("errorMessage_container"))) {
                toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "There was an error saving CloudBridge settings.", null)
            }
        } catch(AssertionError e) {
            String assertMessage = e.getMessage()
            aasdk.Log.Debug("Exception POSTing to ${postURL}: ${assertMessage}")
            if(!assertMessage.equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(assertMessage)
                toReturn = new AResult(Constants.RESULT_TYPE.ERROR, assertMessage, null)
            } else {
                aasdk.Log.Debug("The above Exception isn't ideal, but it's not Fatal.")
            }
        } finally {
            getConnectorService().setExpectedHTTPResponseCode(200)
        }

        return toReturn
    }

    private AResult clearCloudBridgeData() {
        // https://jira-lvs.prod.mcafee.com/browse/AUTOMATIOO-2231
        this.connectorService = null
        return this.Run(RemoteCommand: "epo.cloudbridge.removeCloudBridgeServerData")
    }

    AResult setTraceDataMarWorkspace(String nodeId) {
        String response = null
        HashMap params = [:]

        params.clear()
        params.put("sid", "dxl.server.setting.config.fabric")

        try {
            aasdk.Log.Debug("Posting to /core/serverSettingsEdit.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/core/serverSettingsEdit.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /core/serverSettingsEdit.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        params.clear()
        params.put("nodeID", nodeId)

        try {
            aasdk.Log.Debug("Posting to /DXLBrokerMgmt/handleNodeSelect.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/DXLBrokerMgmt/handleNodeSelect.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /DXLBrokerMgmt/handleNodeSelect.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        //#TODO Pull these values from response if and when we can get JSON values from response
        params.clear()
        params.put("dxlServiceZone", "true")
        params.put("dxlPublishedHostName", "")
        params.put("dxlPublishedIpAddress", "")
        params.put("Provides trace data to the cloud for MAR Workspace", "on")
        params.put("selectedSrcGuid", nodeId)
        params.put("ipeGroupSelectionInfo0", "true")

        try {
            aasdk.Log.Debug("Posting to /DXLBrokerMgmt/handleBrokerApplyBtn.do with paramters ")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/DXLBrokerMgmt/handleBrokerApplyBtn.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /DXLBrokerMgmt/handleBrokerApplyBtn.do failed with errors $response", null)
            }
            //println response
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        params.clear()
        params.put("dxlPublishedHostName1", "")
        params.put("dxlPublishedIpAddress1", "")
        params.put("Provides trace data to the cloud for MAR Workspace", "on")
        params.put("selectedSrcGuid", nodeId)

        try {
            getConnectorService().setExpectedHTTPResponseCode(302)
            aasdk.Log.Debug("Posting to /DXLBrokerMgmt/saveDxlFabricServerSettings.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest("/DXLBrokerMgmt/saveDxlFabricServerSettings.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /DXLBrokerMgmt/saveDxlFabricServerSettings.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        } finally {
            getConnectorService().setExpectedHTTPResponseCode(200)
        }

        return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully set values for CloudBridge", response)
    }

    AResult setDXLCloudDataBusUrl(boolean setTMP = true,
                                  boolean setDatabusCloudProxy = false) {
        String response = null
        HashMap params = [:]

        params.clear()
        // Setting up monitoring under EDR requires databusCloudURL to be
        // https://api-ext-mar.soc.mcafee.com/cloudproxy/databus/produce
        if (setDatabusCloudProxy) {
            String DxlDatabusCloudURL
            String DxlDatabusProxyFQDN

            // will use the user(test) parameters if given,
            // else will default to values from constants
            DxlDatabusProxyFQDN = aasdk.Config.getInternalProxy()
            DxlDatabusCloudURL = aasdk.Config.getWrapperParameters().get(
                    "DXL_Databus_Cloud_Url", aasdk.Config.getDxlDatabusCloudUrl())

            // Enabling proxy and updating proxy parameters under Epo/Server settings/DXL Cloud Databus
            params.clear()
            params.put("databusCloudURL", DxlDatabusCloudURL)
            params.put("proxyHostname", DxlDatabusProxyFQDN)
            params.put("databusCloudEnableProxy", true)
            params.put("proxyPort", aasdk.Config.getInternalProxyPort())
            params.put("proxyUserName", "")
            params.put("proxyPassword1", "")
            params.put("proxyPassword2", "")
            params.put("databusCloudURL", DxlDatabusCloudURL)
        } else {
            // TODO: We should grab this from UI and edit to what we need
            //params.put("databusCloudURL", "https://api-ext-mar.soc.mcafee.com/cloudproxy/databus/produce")
            params.put("databusCloudURL", "https://api-pre-mar.soc.mcafee.com/cloudproxy/databus/produce")
        }

        try {
            aasdk.Log.Debug("Posting to /DXLBrokerMgmt/saveDxlIpeFabricDatabusCloud.do")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            getConnectorService().setExpectedHTTPResponseCode(302)
            response = getConnectorService().executePostRequest("/DXLBrokerMgmt/saveDxlIpeFabricDatabusCloud.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR,
                        "Posting to /DXLBrokerMgmt/saveDxlIpeFabricDatabusCloud.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        } finally {
            getConnectorService().setExpectedHTTPResponseCode(200)
            //    closeConnectorService()
        }

        if (setTMP) {
            // [KBhat] TODO: Read this value from JSON

            String tracesURI = "https://api-pre-mar.soc.mcafee.com/ltc/api/v1/ltc"
            String ftURI = "https://api-pre-mar.soc.mcafee.com/ft/api/v1/ft"
            String settingsURI = "https://api-pre-mar.soc.mcafee.com/ss/api/v1/ss"

            aasdk.Log.Debug("Setting TMP property URIs for Traces, Factual Tables and Settings")
            AResult setDatabusURIs = this.Run(RemoteCommand: "propertiesUpdaterCommand", tracesURI: tracesURI, ftURI: ftURI, settingsURI: settingsURI)
            if(Constants.RESULT_TYPE.SUCCESS != setDatabusURIs.ResultType) {
                String errMsg = "Unable to set TMP property URIs"
                aasdk.Log.Debug(errMsg)
                return new AResult(Constants.RESULT_TYPE.ERROR, errMsg, setDatabusURIs)
            } else {
                aasdk.Log.Debug("Successfully set TMP property URIs for Traces, Factual Tables and Settings")
            }
        }

        return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully set values for TMP property URIs", response)
    }

    boolean updateIAMConfig() {

        String CloudbridgenewIAMCID
        String CloudbridgenewIAMURL
        String CloudbridgenewIRSURL
        String CloudbridgenewUAMURL
        String CloudbridgenewMVISIONSSOIssuer
        String CloudbridgenewMVISIONSSOSignInURL
        String CloudbridgenewTPSURL

        CloudbridgenewIAMCID = aasdk.Config.getWrapperParameters().get("cloudbridge_new_IAM_CID", aasdk.Config.getCloudbridgeNewIAMCID() )
        CloudbridgenewIAMURL = aasdk.Config.getWrapperParameters().get("cloudbridge_new_IAM_URL", aasdk.Config.getCloudbridgeNewIAMUrl())
        CloudbridgenewIRSURL = aasdk.Config.getWrapperParameters().get("cloudbridge_new_IRS_URL", aasdk.Config.getCloudbridgeNewIRSUrl())
        CloudbridgenewUAMURL = aasdk.Config.getWrapperParameters().get("cloudbridge_new_UAM_URL", aasdk.Config.getCloudbridgeNewUAMUrl())
        CloudbridgenewMVISIONSSOIssuer = aasdk.Config.getWrapperParameters().get("cloudbridge_new_MVISION_SSO_Issuer", aasdk.Config.getCloudbridgenewMVISIONSSOIssuer() )
        CloudbridgenewMVISIONSSOSignInURL = aasdk.Config.getWrapperParameters().get("cloudbridge_new_MVISION_SSO_SignIn_URL", aasdk.Config.getCloudbridgenewMVISIONSSOSignInURL() )
        CloudbridgenewTPSURL = aasdk.Config.getWrapperParameters().get("cloudbridge_new_TPS_URL", aasdk.Config.getCloudbridgenewTPSURL() )

        AResult theResult = this.Run( RemoteCommand: "cloudbridge.updateIAMConfig",
                newIAMCID: CloudbridgenewIAMCID,
                newIAMURL: CloudbridgenewIAMURL,
                newIRSURL: CloudbridgenewIRSURL,
                newUAMURL: CloudbridgenewUAMURL,
                newMVISIONSSOIssuer: CloudbridgenewMVISIONSSOIssuer,
                newMVISIONSSOSignInURL: CloudbridgenewMVISIONSSOSignInURL,
                newTPSURL: CloudbridgenewTPSURL
        )

        if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            try {
                return theResult.result.replaceFirst("OK:", "").trim()
            }
            catch(Exception ex) {
                return false
            }
        } else {
            return true
        }
    }

    String getSecurityKeys() {
        String response = null
        HashMap params = [:]

        String keystoreSettings
        keystoreSettings = "epo.core.keyStore.settings"

        params.clear()
        params.put("uid", keystoreSettings)

        // Retrieving the security keys added under Server Settings/Security Keys/
        try {
            aasdk.Log.Info("Security keys added under Server settings")
            getConnectorService().setExpectedHTTPResponseCode(200)
            response = getConnectorService().executeRequest("/EPOCore/showKeyStore.do", params)
            aasdk.Log.Trace(response)
            }
        catch(AssertionError ex) {
                aasdk.Log.Error("Posting to /EPOCore/showKeyStore.do failed with errors:  ${ex.message}")
                return response
            }
        catch(Exception e) {
            aasdk.Log.Error("Exception occurred in getSourceSiteSettings(): " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return response
            }
        } finally {
            getConnectorService().setExpectedHTTPResponseCode(200)
        }
        return response
    }

    String getSourceSiteSettings() {
        String response = null
        HashMap params = [:]

        String sourceSiteSettings
        sourceSiteSettings = "repository.sourcesite.settings"

        params.clear()
        params.put("uid", sourceSiteSettings)

        // Retrieving the Source site setting added under Server Settings/Source site/
        try {
            aasdk.Log.Info("Source sites added under Server settings ")
            getConnectorService().setExpectedHTTPResponseCode(200)
            response = getConnectorService().executeRequest("/RepositoryMgmt/displaySourceSiteSettings.do", params)
            aasdk.Log.Trace(response)
        }
        catch(AssertionError ex) {
            aasdk.Log.Error("Posting to /RepositoryMgmt/displaySourceSiteSettings.do failed with errors: ${ex.message}")
            return response
        }
        catch(Exception e) {
            aasdk.Log.Error("Exception occurred in getSourceSiteSettings(): " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return response
            }
        } finally {
            getConnectorService().setExpectedHTTPResponseCode(200)
        }
        return response
    }

    boolean setDatabusCloudTokenType() {

        AResult theResult = this.Run(RemoteCommand: "DxlBrokerMgmt.setDatabusCloudTokenType", tokenType: 'iam')
        if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            try {
                return theResult.result.replaceFirst("OK:", "").trim()
            } catch(Exception ex) {
                return false
            }
        } else {
            return true
        }
    }

    AResult getEDRConnectionStatus() {
        String response = null
        HashMap params = [:]

        String connector
        connector = "copperfield"

        params.clear()
        params.put("connector", connector)
        params.put("action", "show")

        // Checking if the EDR connection status is successful
        try {
            // sleep for 120 seconds, for the EDR config changes to reflect before getting the status
            aasdk.Log.Debug("Posting to /Copperfield/serverHealth.do")
            getConnectorService().setExpectedHTTPResponseCode(200)
            response = getConnectorService().executePostRequest("/Copperfield/serverHealth.do", params)
            aasdk.Log.Trace(response)

            long elapsedTimeMS = 0
            long sleepTimeMS = Constants.secondsToMilliseonds(20)
            boolean EDRConnectionStatus
            EDRConnectionStatus = false

            // Check if EDR changes exists, else sleep for 20 seconds and
            // check for the EDR changes within the timeout period(120 seconds)
            while(!EDRConnectionStatus && elapsedTimeMS <= Constants.secondsToMilliseonds(120)) {
                response = getConnectorService().executePostRequest("/Copperfield/serverHealth.do", params)
                def resp_json = new JsonSlurper().parseText(response)
                def message = (resp_json.message)
                aasdk.Log.Debug("EDR connection status " + message)

                // checking if the message(EDR monitoring status) from
                // returned response json has connection successful
                if((message[0].toString()).equals("Connection Successful")) {
                    EDRConnectionStatus = true
                    return new AResult(Constants.RESULT_TYPE.SUCCESS, "EDR connection Successful ", response)
                }
                aasdk.Log.Info("Edr changes not reflected, Sleep 20 seconds and check again " +
                        "(${Constants.millisecondsToSeconds(elapsedTimeMS)})")
                sleep(sleepTimeMS)
                elapsedTimeMS += sleepTimeMS
            }

            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR,
                        "Posting to /Copperfield/serverHealth.do failed with errors $response", null)
            } else {
                return new AResult(Constants.RESULT_TYPE.ERROR,
                        "EDR connection status is not successful with response $response", null)
            }
        } catch(Throwable e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        } finally {
            getConnectorService().setExpectedHTTPResponseCode(200)
        }
    }

    boolean dxlBrokerConnected() {
        Boolean overallResult = false
        JsonSlurper jsonSlurper = new JsonSlurper()
        int retries = 3
        int count = 0
        aasdk.Log.Info("verifying that a DXL Broker is connected")
        try {
            while(count < retries && !overallResult) {
                count++
                String dxlHealth = getDxlFabricConnectionStatus()
                def jsonData = jsonSlurper.parseText(dxlHealth)
                if(jsonData["data"] instanceof ArrayList) {
                    jsonData["data"].each {
                        if(it["status"].toString().toLowerCase() == "connected") {
                            overallResult = true
                            aasdk.Log.Info("DXL broker found")
                        }
                    }
                }
                if(!overallResult) {
                    Thread.sleep(20000)
                }
            }
        } catch(Exception ex) {
            aasdk.Log.Error("dxlBrokerConnected() caught Exception", ex)
        } catch(AssertionError e) {
            aasdk.Log.Error("AssertionError occurred in isDXLBrokerConnected(); exception:  ${e.getMessage()}")
        }
        return overallResult
    }

    String getDxlFabricConnectionStatus() {
        String response
        Map params = [:]

        try {
            params.put("sectionId", "ComputerMgmt")
            params.put("tabId", "dxl.tab.fabric.health")
            response = getConnectorService().executeRequest("/core/orionTab.do", params)
        } catch(Exception ex) {
            aasdk.Log.Error("getDxlFabricConnectionStatus() caught Exception", ex)
        } catch(AssertionError e) {
            aasdk.Log.Error("output from /core/orion.do exception is ${e.getMessage()}")
            return null
        }

        params.clear()
        String command = "/DXLBrokerMgmt/getFabricConnectionStatus.do"
        try {
            aasdk.Log.Info("executing ${command}")
            response = getConnectorService().executeRequest(command, params)
            if(response != null) {
                aasdk.Log.Trace(response)
                return response
            } else {
                aasdk.Log.Error("post to ${command} failed with errors ${response}")
            }
        } catch(Exception ex) {
            aasdk.Log.Error("getDxlFabricConnectionStatus() caught Exception", ex)
        } catch(AssertionError e) {
            aasdk.Log.Error("output from ${command} exception is ${e.getMessage()}")
            return null
        }
        return null
    }

    boolean updateProxySettings(requestUrl="/EPOCore/updateProxySettings.do",
                                boolean useProxy=true) {
        boolean toRet = false
        HashMap params = new HashMap()
        params.clear()
        if (useProxy) {
            params.put("useType", "PROXY_TYPE_MANUAL")
            params.put("useSingleServer", "true")
            params.put("httpProxyServerAddrType", "DNS")
            params.put("httpProxyServer", aasdk.Config.getInternalProxy())
            params.put("httpProxyPort", aasdk.Config.getInternalProxyPort())
            //params.put("bypassLocals", "true")
            //params.put("exclusions", "beaqaftp.beaqa.lab")
        } else {
            params.put("useType", "PROXY_TYPE_NONE")
        }

        String response = ""
        try {
            aasdk.Log.Debug("Posting to ${requestUrl}")
            params.each {k, v -> aasdk.Log.Debug(" map values are ${k}:${v}")}
            response = getConnectorService().executePostRequest(requestUrl, params)
            aasdk.Log.Trace(response)
            toRet=true
        } catch(Exception ex) {
            aasdk.Log.Error("updateProxySettings() caught Exception", ex)
        } catch(AssertionError e) {
            aasdk.Log.Debug("updateProxySettings using ${requestUrl} threw exception: " + e.getMessage())
            if(requestUrl != "/core/updateProxySettings.do" && e.getMessage().contains("errorMessage_container")) {
                aasdk.Log.Warn("Retrying the updateproxysettings remote command with /core/updateProxySettings.do")
                toRet=updateProxySettings("/core/updateProxySettings.do", useProxy)
                if(!toRet) {
                    aasdk.Log.Error("Posting to /core/updateProxySettings.do failed with errors: $response")
                }
            } else if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error("Posting to ${requestUrl} failed with exception ${e.message}")
            }
        }

        return toRet
    }

    boolean downloadSoftwareProductList(int retries = 3) {
        String remoteCommandResponse
        while(retries > 0) {
            try {
                String taskUID = getServerTaskUID("epo.SoftManDownloadSoftCatalog")
                if (taskUID!=null) {
                    remoteCommandResponse = RunRemoteCommandWithoutConnector("scheduler.runServerTask?taskId=${taskUID}")
                    aasdk.Log.Debug("downloadSoftwareProductList(): runServerTask got response=${remoteCommandResponse}")
                    if(StringUtils.contains(remoteCommandResponse, "OK:")) {
                        aasdk.Log.Info("download SPL: running server task Download Software Product List worked fine ")
                        return true
                    } else if(StringUtils.isNotEmpty(remoteCommandResponse)){
                        aasdk.Log.Warn("download SPL: running server task Download Software Product List failed: ${remoteCommandResponse}")
                    } else {
                        aasdk.Log.Warn("download SPL: running server task Download Software Product List failed quietly")
                    }
                } else {
                    aasdk.Log.Warn("ePO Server Task 'Download Software Product List' not found")
                }
            } catch(Exception ex) {
                aasdk.Log.Warn("Exception caught in downloadSoftwareProductList: ${ex}")
            } finally {
                Thread.sleep(Constants.secondsToMilliseonds(30))
                retries--
            }
        }
        aasdk.Log.Error("Failed all attempts in downloadSoftwareProductList")
        return false
    }

    boolean getServerHealth(String type, String id) {
        aasdk.Log.Trace("getServerHealth(${type}, ${id})")
        String response
        HashMap params = [:]

        params.put('type', type)
        params.put('id', id)

        try {
            aasdk.Log.Debug("GET request mar-workspace/getServerHealth.do")
            response = getConnectorService().executeRequest("/mar-workspace/getServerHealth.do", params)
            aasdk.Log.Trace(response)
            if(response && response.toString().toLowerCase().contains("error")) {
                aasdk.Log.Error("GET request mar-workspace/getServerHealth.do failed with errors $response")
                return false
            }
            if(!(response.contains("\"ok\" : true"))) {
                aasdk.Log.Error("${type} health status check failed ${response}")
                return false
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return false
            }
        }
        return true
    }

    boolean getMARDeploymentStatus(String categoryType) {
        aasdk.Log.Info("Getting MAR Deployment Status")
        String response
        HashMap params = [:]

        params.put('healthCheckCategory', categoryType)

        try {
            aasdk.Log.Debug("GET request mar-workspace/getEndpointsInfo.do")
            response = getConnectorService().executeRequest("/mar-workspace/getEndpointsInfo.do", params)
            aasdk.Log.Trace(response)
            if(response && response.toString().toLowerCase().contains("Error")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "GET request mar-workspace/getEndpointsInfo.do failed with errors $response", null)
            }
            if((response != "0")) {
                aasdk.Log.Error("${categoryType} deployment status check failed ${response}")
                return false
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return false
            }
        }
        return true
    }

    Integer getGroupId(String searchText = "My Organization") {
        aasdk.Log.Info("getting group id for ${searchText}")

        AResult remoteCommandOut = this.Run(RemoteCommand: "system.findGroups", "searchText": searchText)
        String output = remoteCommandOut.stdOut
        aasdk.Log.Debug("output inside getGroupId is +${output}")
        String groupIdString = null
        output.eachLine {oneLine ->
            if(oneLine.contains("groupId")) {
                groupIdString = oneLine.split(":")[1]
                return true
            }
        }

        Integer groupID = -1
        try {
            aasdk.Log.Info("group id inside getGroupId is ${groupIdString}")
            groupID = Integer.parseInt(groupIdString.trim())
        } catch(Exception ex) {
            aasdk.Log.Error("Exception caught in getGroupId(): ${ex}")
            groupID = -1
        }

        return groupID
    }

    boolean createGroupInCloud(String groupName, String parentGroupName = null) {
        Integer parentGroupId = -1
        if(!parentGroupName) {
            parentGroupId = getGroupId()
            aasdk.Log.Info("group id for My Organization group is ${parentGroupId}")
        } else {
            parentGroupId = getGroupId(parentGroupName)
            aasdk.Log.Info("group id for ${parentGroupName} is ${parentGroupId}")
        }
        if(parentGroupId < 0) {
            aasdk.Log.Error("groupId returned -1")
            return false
        }

        String response
        HashMap params = [:]

        params.put('groupid', parentGroupId)
        params.put('name', groupName)

        try {
            aasdk.Log.Debug("POST request /ComputerMgmt/NewGroup.do")
            aasdk.Log.Debug("creating groups ${groupName} in bps login")
            response = getConnectorService().executePostRequest("/ComputerMgmt/NewGroup.do", params)
            aasdk.Log.Trace(response)
            if(response && response.toString().toLowerCase().contains("Error")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "POST request ComputerMgmt/NewGroup.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return false
            }
        }
        return true
    }

    boolean deleteDefaultCloudAgentHandlerAssignment() {
        aasdk.Log.Info("group id for My Organization group is ${groupId}")

        String response
        HashMap params = [:]

        params.put('iID', 1)

        try {
            aasdk.Log.Debug("POST request /AgentMgmt/DeleteAssignment.do")
            aasdk.Log.Debug("deleting agent handler assignment")
            response = getConnectorService().executePostRequest("/AgentMgmt/DeleteAssignment.do", params)
            aasdk.Log.Trace(response)
            if(response && response.toString().toLowerCase().contains("Error")) {
                return false
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return false
            }
        }
        return true
    }

    HashMap<String, String> callMarHealthCheck(String urlSuffix, String keyToCheck, String expectedValue) {
        JsonSlurper jsonSlurper = new JsonSlurper()

        HashMap<String, String> messagesToReturn = new HashMap<>()
        String timeStamp

        String url = "/rest/edr/v1/healthcheck/${urlSuffix}"
        aasdk.Log.Debug("Getting ${urlSuffix} Health Status for MAR Workspace using URL ${url}")
        try {
            String res = getConnectorService().executeRequest(url, null)
            def jsonData = jsonSlurper.parseText(res)
            if(null != jsonData) {
                String actualValue = null
                String healthCat = null
                if(jsonData instanceof ArrayList) {
                    jsonData.each {it ->
                        healthCat = it['healthCategory'].toString()
                        actualValue = it[keyToCheck].toString()
                        if(expectedValue != actualValue) {
                            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                            messagesToReturn.put(timeStamp, "${healthCat} failed validation. '${keyToCheck}' was actually '${actualValue}' when '${expectedValue}' was expected.")
                        } else {
                            aasdk.Log.Trace("${healthCat} was ${expectedValue} as expected.")
                        }
                    }
                } else if(jsonData instanceof Map) {
                    healthCat = jsonData['healthCategory'].toString()
                    actualValue = jsonData.get(keyToCheck).toString()

                    if(expectedValue != actualValue) {
                        timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                        messagesToReturn.put(timeStamp, "${healthCat} failed validation.'${keyToCheck}' was actually '${actualValue}' when '${expectedValue}' was expected.")
                    } else {
                        aasdk.Log.Trace("${healthCat} was '${expectedValue}' as expected.")
                    }
                } else {
                    String msg = "Could not Validate jsonData. It's an instanceof ${jsonData.getClass().toString()}"
                    aasdk.Log.Info(msg)
                    timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                    messagesToReturn.put(timeStamp, msg)
                }
            } else {
                timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                messagesToReturn.put(timeStamp, "No valid return from URL: ${url}")
            }
        } catch(AssertionError ex) {
            aasdk.Log.Error("Caught Assertion in createConnectorService(): ${ex}")
            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
            messagesToReturn.put(timeStamp, "The MAR health check failed due to a connection error with ePO. The specific error can be viewed in the AASDK log file under C:\\Automation\\AASDK\\logs on the controller machine")
        }

        return messagesToReturn
    }

    boolean configureMCPforCloud(String url) {
        Map params = [:]
        params.put("feedbackUploadName", "")
        params.put("web_saas_url", url)
        String response

        try {
            response = getConnectorService().executePostRequest("/MCPAGENTMETA/SaveWebSaasURI.do", params)
            aasdk.Log.Info("MCP WebSaasURL successfully set to ${url}")
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error("Error setting MCP WebSaasURL: " + e.message)
                return false
            } else {
                return true
            }
        }

        return true
    }

    AResult setIDSCredsforEpoAndAH(String clientId, String clientSecret, String ahClientId, String ahClientSecret) {
        String response = null
        HashMap params = [:]

        params.clear()
        params.put("sid", "EPOCore.IDS.ServerSettings")
        try {
            aasdk.Log.Debug("Posting to /core/serverSettingsEdit.do")
            response = getConnectorService().executePostRequest("/core/serverSettingsEdit.do", params)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /core/serverSettingsEdit.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        params.clear()
        params.put("clientId", clientId)
        params.put("clientSecret", clientSecret)
        params.put("confirmSecret", clientSecret)
        params.put("ahClientId", ahClientId)
        params.put("ahClientSecret", ahClientSecret)
        params.put("ahConfirmSecret", ahClientSecret)
        try {
            aasdk.Log.Debug("Posting to /EPOCore/saveSettings.do")
            response = getConnectorService().executePostRequest(" /EPOCore/saveSettings.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /EPOCore/saveSettings.do failed with errors $response", null)
            }
            //println response
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        }

        return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully set values for IDS Credentials for ePO and AH", response)
    }


    AResult SetATDServerInTIEPolicy(String atdServer, String atdUser, String atdPass) {
        //the reason for all of the .do commands  and not just a modify policy command is because
        //by defualt there are no ATD servrers configrued and therefore no ATDServerList setting to modify
        //which  means all of these .do's.  Fun stuff!!!
        String response = null
        HashMap params = [:]
        aasdk.Log.Debug("Setting ePOConnectorService Expected Response code to 302")
        def epoConnectorService = getConnectorService()

        def mapSetting = ["sectionName": "ATDOptions", "settingName": "bATDCreateNewFileRecords", "settingValue": "1"]
        EPORemoteCommands epoRemoteCommand = new EPORemoteCommands(aasdk)
        ArrayList<Map> policies

        try {
            policies = epoRemoteCommand.policyFind(featureName: "McAfee Threat Intelligence Exchange Server", typeName: "TIE Server Settings", objectName: "My Default", "TIEMGMT_META")
            if(policies == null || policies.size() == 0) {
                aasdk.Log.Info("Retry with the name 'Trellix Threat Intelligence Exchange'. ")
                policies = epoRemoteCommand.policyFind(featureName: "Trellix Threat Intelligence Exchange", typeName: "TIE Server Settings", objectName: "My Default", "TIEMGMT_META")
                if(policies == null || policies.size() == 0) {
                    aasdk.Log.Debug("Unable to find the TIEMGMT_META policy.")
                    return new AResult(Constants.RESULT_TYPE.ERROR, "Unable to find TIEMGMT_META policy.  TIEServerMgmt Extension is not installed.", null)
                }
            }
        } catch(Exception ignore) {
            aasdk.Log.Debug("Unable to find the TIEMGMT_META policy.")
            return new AResult(Constants.RESULT_TYPE.ERROR, "Unable to find TIEMGMT_META policy.  TIEServerMgmt Extension may not be installed.", null)
        }

        params.clear()
        params.put("sectionId", "PolicyMgmt")
        params.put("tabId", "PolicyCatalog")
        try {
            aasdk.Log.Debug("Posting to /core/orionTab.do")
            response = epoConnectorService.executePostRequest("/core/orionTab.do", params)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /core/orionTab.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
        }

        params.clear()
        params.put("langID", "0409")
        params.put("poID", policies[0]["objectId"].toString())
        params.put("typeID", policies[0]["typeId"].toString())
        params.put("prodID", "TIEMGMT_META")
        try {
            aasdk.Log.Debug("Posting to /PolicyMgmt/PolicySettings.do")
            response = epoConnectorService.executeRequest("/PolicyMgmt/PolicySettings.do", params)
            aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /PolicyMgmt/PolicySettings.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
        }

        params.clear()
        params.put("datasourceAttr", "policymgmt.policycatalog.datasource")
        params.put("secondaryFilter", "")
        params.put("tableCellRendererAttr", "catalogCellRenderer")
        params.put("count", "39")
        params.put("sortProperty", "category,name")
        params.put("id", "otID_PolicyObjects")
        try {
            aasdk.Log.Debug("Posting to /core/loadTableData.do")
            response = epoConnectorService.executeRequest("/core/loadTableData.do", params)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /core/loadTableData.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
        }

        params.clear()
        params.put("ATDServerList", "https://${atdServer}")
        params.put("AtdFileTypeListDest", "1,2,1024,512,16,16777232,0,144,128,34,272,18")
        params.put("CTDEnabledFileTypes", "1,2,1024,512,16,16777232,0,144,128,34,272,18")
        params.put("Gti/GtiEnabled", "on")
        params.put("Gti/GtiUrl", "tie.gti.mcafee.com")
        params.put("GtiProxy/GtiProxyHostname", "")
        params.put("GtiProxy/GtiProxyPort", "")
        params.put("GtiProxy/GtiProxyUsername", "")
        params.put("GtiProxy_GtiProxyPassword", "")
        params.put("GtiProxy_GtiProxyPasswordConfirm", "")
        params.put("TelemetryGTIData", "on")
        params.put("bATDEnabled", "on")
        params.put("atdUsername", atdUser)
        params.put("ATDPassword", atdPass)
        params.put("ATDPasswordConfirm", atdPass)
        params.put("atdServersList", "https://${atdServer}")
        params.put("atdConnectionTimeout", "5")
        params.put("atdScanTimeout", "120")
        params.put("atdPollInterval", "3")
        params.put("atdMaxQueued", "1000")
        params.put("CTDClientKey", "yd9WgKHlwIG9l682GEhhz6IJfI0y/TcMywEaiEXRD4Q=")
        params.put("CTDActivationKey", "")
        params.put("CTDConnectionTimeout", "5")
        params.put("CTDScanTimeout", "120")
        params.put("CTDPollInterval", "10")
        params.put("CTDMaxQueued", "1000")
        params.put("logLevelList", "WARN")
        params.put("metricsEnabled", "on")
        params.put("metricsPeriodicity", "30")
        try {
            aasdk.Log.Debug("Posting to /TIEServerMgmt/saveTieServerPolicySettings.do")
            epoConnectorService.setExpectedHTTPResponseCode(302)
            response = epoConnectorService.executePostRequest("/TIEServerMgmt/saveTieServerPolicySettings.do", params)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /TIEServerMgmt/saveTieServerPolicySettings.do failed with errors $response", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
        }

        policies.each {onePolicy ->
            if(!epoRemoteCommand.modifyPolicy(onePolicy, mapSetting["sectionName"], mapSetting["settingName"], mapSetting["settingValue"], "OK")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /TIEServerMgmt/saveTieServerPolicySettings.do failed with errors $response", null)
            }
        }
        return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully set values for ATD for TIE", response)
    }

    AResult addPortAllowRuleToENSFWPolicy(String ruleName, String ports, String user = null, String pass = null, String machineName = null, Boolean isCloud = false) {
        /* Pass in a rule name and a single port or comma separated string of ports. The added rule will allow connections in either direction.
         * Network protocol set to IPv4 only, and transport protocol to TCP.
         * Using all the below .do commands and not just using the modify policy remote command is cuz we need to create a new rule and add it to the fw rules policy.
         */
        HashMap params = [:]
        String response
        String ruleList
        //For AUTOMATIOO-3985
        boolean isLegacyEns = true
        EPORemoteCommand epoRemoteCommands

        if(!isCloud) {
            epoRemoteCommands = new EPORemoteCommands(aasdk)
        } else {
            if(user != null && pass != null && machineName != null) {
                epoRemoteCommands = new EPORemoteCommands(aasdk, false, user, pass, machineName)
            } else {
                return new AResult(Constants.RESULT_TYPE.ERROR, "null value found for user, pass, or machineName", null)
            }
        }


        try {
            Map matchingPolicy = epoRemoteCommands.policyFind(featureName: "Firewall", typeName: "Rules", objectName: "My Default", "Endpoint Security Firewall ")[0]
            if(matchingPolicy == null || matchingPolicy.isEmpty()) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Did not find a matching \"My Default\" Rules policy for Endpoint Security Firewall", null)
            }
            aasdk.Log.Info("Found matching My Default Endpoint Security Firewall Rules policy: ${matchingPolicy}")

            aasdk.Log.Debug("Getting from /PolicyMgmt/PolicySettings.do")
            params.put("poID", String.valueOf(matchingPolicy.get("objectId")))
            params.put("prodID", matchingPolicy.get("productId"))
            params.put("typeID", String.valueOf(matchingPolicy.get("typeId")))
            response = getConnectorService().executeRequest("/PolicyMgmt/PolicySettings.do", params)
            if(response.contains("function getRuleList")) {
                ruleList = response.split("function getRuleList")[1].split(";")[0].split("return ")[1]
            } else {
                aasdk.Log.Error("Response from /PolicyMgmt/PolicySettings.do is missing the rule list: ${response}")
                return new AResult(Constants.RESULT_TYPE.ERROR, "Response from /PolicyMgmt/PolicySettings.do is missing the rule list entries", null)
            }

            aasdk.Log.Debug("Posting to /ENDP_FW_META/AddSingleFireCoreFWRule.do")
            params.clear()
            params.put("jsonData", ruleList)
            params.put("fwSelectPath", 1)
            getConnectorService().setExpectedHTTPResponseCode(302)
            try {
                getConnectorService().executePostRequest("/ENDP_FW_META/AddSingleFireCoreFWRule.do", params)
            } catch(AssertionError e) {
                if(e.getMessage().contains("Unexpected HTTP Response status:200")) {
                    aasdk.Log.Info("Expecting HTTP response status code of 200 while adding a FW rule for ENS 10.7 versions, moving on")
                    isLegacyEns = false
                } else {
                    aasdk.Log.Error("output from exception is " + e.getMessage())
                    return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
                }
            }

            if(isLegacyEns) {
                aasdk.Log.Debug("Getting from /ENDP_FW_META/showRuleEditorPage.do")
                params.clear()
                getConnectorService().setExpectedHTTPResponseCode(200)
                getConnectorService().executeRequest("/ENDP_FW_META/showRuleEditorPage.do", params)
            }

            aasdk.Log.Debug("Posting to /ENDP_FW_META/saveRule.do")
            params.clear()
            params.put("ruleName", ruleName)
            params.put("ruleEnabledCheckbox", "on")
            params.put("ruleAction", "ALLOW")
            params.put("directionSelect", "EITHER")
            params.put("ruleNote", "")
            params.put("protocolOption", "useIp")
            params.put("ipv4", "on")
            params.put("customOption", "specify")
            params.put("networkProtocol", "")
            params.put("useWired", "on")
            params.put("transProtocol", 6)
            params.put("localTcpSelectList", -1)
            params.put("remoteTcpSelectList", -1)
            params.put("localUdpSelectList", -1)
            params.put("remoteUdpSelectList", -1)
            params.put("icmpV4service", 255)
            params.put("icmpV6service", 255)
            params.put("scheduleStartTimeHourSelect", 0)
            params.put("scheduleStartTimeMinuteSelect", 0)
            params.put("scheduleEndTimeHourSelect", 23)
            params.put("scheduleEndTimeMinuteSelect", 59)
            params.put("localServiceList", ports)
            params.put("remoteServiceList", "")
            if(isLegacyEns) {
                getConnectorService().setExpectedHTTPResponseCode(302)
            } else {
                getConnectorService().setExpectedHTTPResponseCode(200)
            }
            response = getConnectorService().executePostRequest("/ENDP_FW_META/saveRule.do", params)

            if(isLegacyEns) {
                aasdk.Log.Debug("Getting from /PolicyMgmt/PolicySettings.do - Passing param: reediting")
                params.clear()
                params.put("poID", String.valueOf(matchingPolicy.get("objectId")))
                params.put("prodID", matchingPolicy.get("productId"))
                params.put("typeID", String.valueOf(matchingPolicy.get("typeId")))
                params.put("reediting", "true")
                getConnectorService().setExpectedHTTPResponseCode(200)
                response = getConnectorService().executeRequest("/PolicyMgmt/PolicySettings.do", params)
            }

            if(response.contains("function getRuleList") && response.contains(ruleName)) {
                ruleList = response.split("function getRuleList")[1].split(";")[0].split("return ")[1]
            } else {
                aasdk.Log.Error("Response from /PolicyMgmt/PolicySettings.do or /ENDP_FW_META/saveRule.do is missing the rule list: ${response}")
                return new AResult(Constants.RESULT_TYPE.ERROR, "Response from /PolicyMgmt/PolicySettings.do is missing the rule list entries", null)
            }

            // Only ePO 5.9+ versions need us to call /PolicyMgmt/SavePolicyHistory.do so we can revert our edit later using ePO UI
            String epoVersion
            if(!isCloud) {
                epoVersion = epoRemoteCommands.GetEpoVersion()
            }

            if(null != epoVersion && aasdk.Helper.compareVersions("5.9.0", epoVersion)) {
                aasdk.Log.Debug("Found ePO version ${epoVersion} (i.e 5.9+), so posting to /PolicyMgmt/SavePolicyHistory.do")
                params.clear()
                params.put("poID", String.valueOf(matchingPolicy.get("objectId")))
                params.put("annotation", "CDA: Saving MyDefault Firewall policy")
                getConnectorService().setExpectedHTTPResponseCode(200)
                try {
                    response = getConnectorService().executePostRequest("/PolicyMgmt/SavePolicyHistory.do", params)
                } catch(AssertionError e) {
                    aasdk.Log.Info("${e.getMessage()} on /PolicyMgmt/SavePolicyHistory.do, moving on...")
                }
            }

            aasdk.Log.Debug("Posting to /ENDP_FW_META/SaveFireCoreFWRules.do")
            params.clear()
            params.put("jsonData", ruleList)
            getConnectorService().executePostRequest("/ENDP_FW_META/SaveFireCoreFWRules.do", params)

            /* Verify that the new rule was saved */
            aasdk.Log.Debug("Getting from /PolicyMgmt/PolicySettings.do - Final verification")
            params.clear()
            params.put("poID", String.valueOf(matchingPolicy.get("objectId")))
            params.put("prodID", matchingPolicy.get("productId"))
            params.put("typeID", String.valueOf(matchingPolicy.get("typeId")))
            response = getConnectorService().executeRequest("/PolicyMgmt/PolicySettings.do", params)
            if(response.contains("function getRuleList")) {
                ruleList = response.split("function getRuleList")[1].split(";")[0].split("return ")[1]
                if(ruleList.contains(ruleName) && ruleList.contains(ports)) {
                    return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully created rule \"${ruleName}\" to enable port(s) ${ports}", null)
                } else {
                    aasdk.Log.Error("Rule \"${ruleName}\" was not saved, response returned rule list: ${ruleList}")
                    return new AResult(Constants.RESULT_TYPE.ERROR, "Failed to save rule \"${ruleName}\"", null)
                }
            } else {
                aasdk.Log.Error("Response from /PolicyMgmt/PolicySettings.do is missing the rule list: ${response}")
                return new AResult(Constants.RESULT_TYPE.ERROR, "Response from /PolicyMgmt/PolicySettings.do is missing the rule list entries", null)
            }
        } catch(AssertionError e) {
            aasdk.Log.Error("output from exception is " + e.getMessage())
            return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
        } catch(Exception e) {
            aasdk.Log.Error("addPortAllowRuleToENSFWPolicy():  output from exception is " + e.getMessage())
            return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
        }
    }

    String RunRemoteCommandWithoutConnector(String remoteCmd) {

        String host = this.getHostInfo().host
        if(Config.isValidIpv6Address(host)){
            host = "[${host}]"
        }

        String url = "https://${host}:${this.getHostInfo().port}/remote/${remoteCmd}"
        String auth = "Basic " + "${this.getHostInfo().userName}:${this.getHostInfo().password}".bytes.encodeBase64().toString()
        String retVal = ""
        String x
        try {
            AASDKHTTPBuilder http = new AASDKHTTPBuilder(url, true)

            http.request(GET, HTML) {
                headers."Authorization" = auth
                headers.Accept = "text/html"
                response.success = {resp, reader ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200) {
                        aasdk.Log.Info("http remote command ${url} results ${resp.statusLine.statusCode}")
                        retVal = (String) reader
                        x = retVal
                    } else {
                        aasdk.Log.Debug("http remote command ${url} failed: ${resp.statusLine.statusCode}")
                    }
                }
            }
        } catch(Exception ex) {
            if(ex instanceof ConnectTimeoutException) {
                aasdk.Log.Warn("ConnectTimeoutException EPORemoteCommand.RunRemoteCommandWithoutConnector()")
            }
            aasdk.Log.Warn("Exception attempting to run remote command ${url}:  ${ex.message}")
        }

        if(retVal == null) {
            retVal = ""
        }
        return retVal
    }
}
