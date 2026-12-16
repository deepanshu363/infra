package com.mcafee.mis.aasdk.common

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.mcafee.mis.aasdk.app.applications.CDABase
import com.mcafee.mis.aasdk.common.http.InfraRestClient
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.provision.VSphere
import groovy.io.FileType
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import groovy.xml.XmlUtil
import org.apache.commons.io.FileUtils
import org.apache.commons.io.IOUtils
import org.apache.http.conn.ConnectTimeoutException
import com.mcafee.mis.aasdk.common.http.HttpBuilder
import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator

import java.nio.file.Files

import static com.mcafee.mis.aasdk.common.http.ContentType.*
import static com.mcafee.mis.aasdk.common.http.Method.*

/**
 * CDA on CDA and CDA upgrade helper functions
 */
class CDA {

    static Core m_aasdk

    CDA(Core aasdk) {
        m_aasdk = aasdk
    }

    String gitAASDKScriptsAndConfigs() {
        String localAASDKDir = "C:\\tmp\\AASDKINSTALL"
        File localAASDK = new File(localAASDKDir)
        if(localAASDK.exists()) {
            try {
                FileUtils.deleteDirectory(localAASDK)
            } catch (Exception ex) {
                m_aasdk.Log.Warn("Unable to delete the ${localAASDKDir}")
                m_aasdk.Log.Trace(ex.message)
            }
        }
        String localGitAASDKDir = Config.joinPaths(localAASDKDir, "AASDK")
        GIT git  = new GIT(m_aasdk)
        git.cloneGitRepository(m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICEGIT),"https://github-lvs.${m_aasdk.Config.getCorpzoneDomain()}/newco/AASDK.git", localGitAASDKDir)

        return localGitAASDKDir
    }

    String getCDADBBackupLocation(){
        String cdaDBBackupLocation = "\\\\${Constants.ProdCacheFQDN}\\ProdBackups\\CDA_Sanitized_Shrunk"
        if(m_aasdk.Config.getUserParamItem("CDA_DB_BACKUP_LOCATION") != null) {
            cdaDBBackupLocation = m_aasdk.Config.getUserParamItem("CDA_DB_BACKUP_LOCATION").toString()
        }
        return cdaDBBackupLocation
    }

    boolean freeEportalLeases(String host) {
        Credential eportalCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
        String response = ""
        String ePortalHost = host.tokenize(".").getAt(0)
        m_aasdk.Log.Debug("Eportal url is ${host}")

        RestClient client2 = new RestClient('http://' + host + '/Services/Provisioning/CDA/checkForExpiringLeases')
        client2.auth.ntlm eportalCreds.username, eportalCreds.password, ePortalHost, eportalCreds.domain
        client2.setHeaders(Accept: 'application/json')

        client2.get(contentType: TEXT) {resp, reader ->
            // m_aasdk.Log.Info("exported config inside latest is " + reader.text)
            response = reader.text

            m_aasdk.Log.Info("Status code from checkForExpiringLeases: ${resp.statusLine}")
            if(resp.statusLine.statusCode != 200) {
                m_aasdk.Log.Error("Checking for expired leases has failed with return code ${resp.statusLine}")
                return false
            }
        }

        return true
    }

    boolean deleteCDADefaultsRecord(String key) {
        HttpResponseDecorator response
        String path = "/Services/Provisioning/CDAAPI/deleteCDADefaults"
        m_aasdk.Log.Trace("deleteCDADefaultsRecord(): Request to ${path} with query itemKey=${key}")
        try {
            Credential eportalCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
            m_aasdk.Log.Trace("Eportal url is ${m_aasdk.Config.getJmsHost()}")
            String ePortalHost = m_aasdk.Config.getJmsHost()

            RestClient restClient = new RestClient('https://' + ePortalHost, true)
            restClient.auth.ntlm eportalCreds.username, eportalCreds.password, ePortalHost, eportalCreds.domain
            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("deleteCDADefaultsRecord(): Got http status=${resp.statusLine}, content=${reader.text}")
            }
            response = restClient.delete(contentType: JSON, path: path, query: ["itemKey": key])
            if(response != null) {
                m_aasdk.Log.Trace("deleteCDADefaultsRecord(): Success! Got httpStatus=${response.statusLine}, content=${response.getData()}")
                if (response.status == 200) {
                    m_aasdk.Log.Info("deleteCDADefaultsRecord(): Success! Deleted key ${key} from CDADefaults")
                    return true
                } else {
                    m_aasdk.Log.Error("deleteCDADefaultsRecord() Unexpected response deleting ${key}.")
                }
                m_aasdk.Log.Error("Unable to delete key ${key} in CDADefaults.")
                return false
            } else {
                m_aasdk.Log.Info("deleteCDADefaultsRecord() for ${key}: Success! Key ${key} not found in CDADefaults")
                return true
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("deleteCDADefaultsRecord(): ConnectTimeoutException")
            }
            m_aasdk.Log.Error("deleteCDADefaultsRecord(): Exception making ePortal https at path=${path}", ex)
        }
    }

    @SuppressWarnings("GroovyAccessibility")
    String downloadCDADefault(String key, boolean encrypted, String ePortalHostOverride = null) {
        m_aasdk.Log.Trace("downloadCDADefault(): Request to /getCDADefaults for key ${key}")
        Map query = ["itemKey": key ]
        if(encrypted){
            query.put("itemType", "Encrypted")
        }
        HttpResponseDecorator response = Helper.doEportalCall(m_aasdk, "/Services/Provisioning/CDAAPI/getCDADefaults", query, [:], false, ePortalHostOverride)
        if (null != response && response.status == 200) {
            m_aasdk.Log.Trace("downloadCDADefault(): Got httpStatus=${response.statusLine}, content=${response.getData()}")
            if(response.getData().containsKey("Content")) {
                ArrayList<HashMap> result = (response.getData().get("Content") as ArrayList<HashMap>)
                if(result.size() > 0 && result[0].itemKey == key){
                    m_aasdk.Log.Info("downloadCDADefault(): Found key ${key} in CDADefaults")
                    String resultToStringSmart = result.itemValue.toString().substring(1, result.itemValue.toString().length() - 1)//necessary because toString method will add brackets [ ] to the resutl
                    if(encrypted){
                        resultToStringSmart = Decryptor.decrypt(Credentials.decodeStuff(m_aasdk.Config.credentialsMasterKey), resultToStringSmart)
                    }
                    return resultToStringSmart
                }
            }
        } else {
            m_aasdk.Log.Error("downloadCDADefault() for ${key}: CDADefault not found!")
        }
        return null
    }

    boolean cdaDefaultKeyExists(String key) {
        m_aasdk.Log.Trace("cdaDefaultKeyExists(): Request to /getCDADefaults for key ${key}")
        HttpResponseDecorator response = Helper.doEportalCall(m_aasdk, "/Services/Provisioning/CDAAPI/getCDADefaults", ["itemKey": key], [:])
        if (null != response && response.status == 200) {
            m_aasdk.Log.Trace("cdaDefaultKeyExists(): Got httpStatus=${response.statusLine}, content=${response.getData()}")
            if(response.getData().containsKey("Content")) {
                if((response.getData().get("Content") as ArrayList<HashMap>)[0].itemKey == key) {
                    m_aasdk.Log.Info("cdaDefaultKeyExists(): Found key ${key} in CDADefaults")
                    return true
                }
            }
        } else {
            m_aasdk.Log.Info("cdaDefaultKeyExists() for ${key}: CDADefault not found!")
        }
        return false
    }
    static boolean freeEportalLease(Core aasdk, String host, String guid) {
        Credential eportalCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
        String response = ""
        String ePortalHost = host.tokenize(".").getAt(0)
        aasdk.Log.Debug("Eportal url is ${host}")

        String api = "http://${host}/Services/Provisioning/CDAAPI/freeLease/${guid}"
        RestClient client2 = new RestClient(api)
        client2.auth.ntlm eportalCreds.username, eportalCreds.password, ePortalHost, eportalCreds.domain
        client2.setHeaders(Accept: 'application/json')
        client2.get(contentType: TEXT) {resp, reader ->
            response = reader.text
            aasdk.Log.Info("Status code from freeLease: ${resp.statusLine}")
            if(resp.statusLine.statusCode != 200) {
                aasdk.Log.Error("freeLease has failed with return code ${resp.statusLine}")
                return false
            }
        }
        return true
    }

    private boolean updateCDADefaultsRecord(String key, String value, String type, boolean enabled = true) {
        JsonElement fields = new JsonObject()
        fields.addProperty("itemKey", key)
        fields.addProperty("itemValue", value)
        fields.addProperty("itemType", type)
        fields.addProperty("isActive", Boolean.toString(enabled))
        JsonElement fieldsArray = new JsonArray()
        fieldsArray.add(fields)
        JsonElement payload =  new JsonObject()
        payload.add("Fields", fieldsArray)
        m_aasdk.Log.Trace("Request to /AddOrUpdateCDADefaults with payload: " + payload.toString())

        HttpResponseDecorator response = Helper.doEportalCall(m_aasdk, "/Services/Provisioning/CDAAPI/AddOrUpdateCDADefaults", [:], payload.toString())
        if (null != response && response.status == 200) {
            m_aasdk.Log.Info("updateCDADefaultsRecord() for ${key}: Success! Got httpStatus=${response.statusLine}, content=${response.getData()}")
            return true
        }
        m_aasdk.Log.Error("Unable to update ePortal CDADefault \"${key}\".")
        return false
    }

    private boolean setPADConfigId(String configId) {
        return updateCDADefaultsRecord("PAD_CONFIG_ID", configId, "NA", true)
    }

    private boolean toggleEportalMaintenanceMode(boolean enabled) {
        // Commented line below that updates CDA Default record for 'cdamaintenance' directly
        // return updateCDADefaultsRecord("cdamaintenance", Boolean.toString(enabled), "ePortal_Mode", enabled)
        HttpResponseDecorator response = Helper.doEportalCall(m_aasdk, "/Services/Provisioning/CDA/setMaintenance", [:], ["enable": enabled])
        if (null != response && response.status == 200) {
            Map result = (Map) response.getData()
            m_aasdk.Log.Debug("toggleEportalMaintenanceMode() setMaintenance API: Got httpStatus=${response.statusLine}, response=${result}")
            if(result.get("Success")) {
                m_aasdk.Log.Info("toggleEportalMaintenanceMode() setMaintenance API: Successfully set maintenance mode to ${enabled}")
                return true
            }
        }
        m_aasdk.Log.Error("toggleEportalMaintenanceMode() setMaintenance API: Failed to set maintenance mode to ${enabled}.")
        return false
    }

    boolean enableEportalMaintenanceMode() {
        return toggleEportalMaintenanceMode(true)
    }

    boolean disableEportalMaintenanceMode() {
        return toggleEportalMaintenanceMode(false)
    }

    private boolean toggleJqmMaintenanceMode(boolean enabled) {
        String apiPath = "/api/v1/JobQueue/operations/exitMaintenanceMode"
        if(enabled) {
            apiPath = "/api/v1/JobQueue/operations/enterMaintenanceMode"
        }
        String jqmFqdn = m_aasdk.Config.getJmsHost()
        return m_aasdk.Helper.doRestCall("http://${jqmFqdn}:9090", apiPath, [:], null, "post", "TEXT")
    }

    boolean enterJqmMaintenanceMode() {
        return toggleJqmMaintenanceMode(true)
    }

    boolean exitJqmMaintenanceMode() {
        return toggleJqmMaintenanceMode(false)
    }

    boolean cleanupStoredPods(String host) {
        String deleteToken = ""
        try {
            m_aasdk.Log.Info("Get deletetoken from RM. Request URL: http://${host}:9096/RM/v1.0/podreuse/deletetoken")
            HttpBuilder client = new HttpBuilder("http://${host}:9096/RM/v1.0/podreuse/deletetoken")
            client.request(GET, ANY) {
                response.success = {resp, reader ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200) {
                        deleteToken = reader.text
                        m_aasdk.Log.Info("RM returned deletetoken: ${deleteToken}")
                    } else {
                        m_aasdk.Log.Error("Unexpected response: ${reader.text} getting the deletetoken. Status: ${resp.statusLine}")
                        return false
                    }
                }
                response.failure = { resp, reader ->
                    m_aasdk.Log.Info("Failed to get deletetoken. Status: ${resp.statusLine} and response: ${reader.text}")
                    return false
                }
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("Getting the deletetoken threw an exception, message: ${ex.message}")
            m_aasdk.Log.Trace(ex.printStackTrace())
            return false
        }

        try {
            m_aasdk.Log.Info("Queue stored pods for reaping. Request URL: http://${host}:9096/RM/v1.0/podreuse/deleteall/${deleteToken}")
            HttpBuilder client = new HttpBuilder("http://${host}:9096/RM/v1.0/podreuse/deleteall/${deleteToken}")
            client.request(DELETE, ANY) {
                response.success = {resp, reader ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200) {
                        m_aasdk.Log.Info("Successfully queued all stored pods for reaping, status: ${resp.statusLine} and response: ${reader.text}")
                        return true
                    } else {
                        m_aasdk.Log.Info("Unexpected response: ${reader.text} when queuing all stored pods for reaping. Status: ${resp.statusLine}")
                        return false
                    }
                }
                response.failure = {resp, reader ->
                    m_aasdk.Log.Info("Failed to queue all stored pods for reaping. Status: ${resp.statusLine} and response: ${reader.text} ")
                    return false
                }
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("Queuing up stored pods for reaping threw an exception, message: ${ex.message}")
            m_aasdk.Log.Trace(ex.printStackTrace())
            return false
        }
    }

    boolean prepareRMUpgrade(String host){
        boolean toRet = false
        RestClient client = new RestClient( "http://${host}:9096/RM/v1.0/preparedbrestore")

        String result = null
        try {
            client.post(contentType: TEXT) {resp, reader ->
                result = reader
                if(resp.statusLine.statusCode == 200) {
                    m_aasdk.Log.Debug("prepareRMUpgrade() was successful")
                    m_aasdk.Log.Debug(result)
                    toRet = true
                } else {
                    m_aasdk.Log.Warn(resp.statusLine.toString())
                    m_aasdk.Log.Warn(result)
                }
            }
        } catch (ConnectException ex) {
            m_aasdk.Log.Warn("prepareRMUpgrade() ConnectException caught")
            m_aasdk.Log.Warn(ex.getMessage())
        } catch (ex) {
            m_aasdk.Log.Warn("prepareRMUpgrade() Exception caught")
            m_aasdk.Log.Warn(ex.getMessage())

            if(ex.getMessage().contains("status code: 501")) {
                m_aasdk.Log.Debug("prepareRMUpgrade() is not implemented on existing RM service. Step is unneeded, so skipping.")
                toRet = true
            }
        }
        return toRet
    }

    private boolean toggleRMAllocations(String host, boolean paused) {
        boolean toRet = false
        String action = "pause"
        if (!paused) {
            action = "resume"
        }

        // POST http://${fqdn}:9096/RM/v1.0/(pause/resume)allocations
        RestClient client = new RestClient("http://${host}:9096/RM/v1.0/${action}allocations")
        String result = null
        try {
            client.post(contentType: TEXT) {resp, reader ->
                result = IOUtils.toString(reader)
                if(resp.statusLine.statusCode != 200) {
                    m_aasdk.Log.Warn(resp.statusLine.toString())
                    m_aasdk.Log.Warn("toggleRMAllocations() Response: ${result}")
                    toRet = false
                } else {
                    m_aasdk.Log.Debug("toggleRMAllocations() Received http code ${resp.statusLine.statusCode}")
                    m_aasdk.Log.Info("toggleRMAllocations() Response: ${result}")
                    toRet = true
                }
            }
        } catch (ConnectException ex) {
            m_aasdk.Log.Warn("toggleRMAllocations() ConnectException caught")
            m_aasdk.Log.Warn(ex.getMessage())
            if("pause" == action && ex.getMessage().contains("Connection refused")) {
                m_aasdk.Log.Debug("We tried to pause allocations, but the connection to RM was refused. We'll assume that's okay")
                toRet = true
            }
        } catch (ex) {
            m_aasdk.Log.Warn("toggleRMAllocations() Exception caught")
            m_aasdk.Log.Warn(ex.getMessage())
            toRet = false
        }
        return toRet
    }

    static boolean SetCAASWork(String host, boolean paused) {
        boolean toRet = false
        String action = "Pause"
        if (!paused) {
            action = "Resume"
        }

        http://<fqdn>:9098/caas/v1/(Pause|Resume)Work
        String uri = "http://${host}:${CDABase.caasPort}/caas/v1/${action}Work"
        RestClient client = new RestClient(uri)
        String result = null
        try {
            client.post(contentType: TEXT) {resp, reader ->
                result = IOUtils.toString(reader)
                if(resp.statusLine.statusCode != 200) {
                    m_aasdk.Log.Warn(resp.statusLine.toString())
                    m_aasdk.Log.Warn("SetCAASWork() Response: ${result}")
                    toRet = false
                } else {
                    m_aasdk.Log.Info("SetCAASWork() Received http code ${resp.statusLine.statusCode}")
                    m_aasdk.Log.Info("SetCAASWork() Response: ${result}")
                    toRet = true
                }
            }
        } catch (ConnectException ex) {
            m_aasdk.Log.Warn("SetCAASWork() ConnectException caught")
            m_aasdk.Log.Warn(ex.getMessage())
            if("Pause" == action && ex.getMessage().contains("Connection refused")) {
                m_aasdk.Log.Debug("We tried to pause work, but the connection to CAAS was refused. We'll assume that's okay")
                toRet = true
            }
        } catch (ex) {
            m_aasdk.Log.Warn("SetCAASWork() Exception caught")
            m_aasdk.Log.Warn(ex.getMessage())
            toRet = false
        }
        return toRet
    }

    boolean pauseRMAllocations(String host) {
        return toggleRMAllocations(host, true)
    }

    boolean resumeRMAllocations(String host) {
        return toggleRMAllocations(host, false)
    }

    private boolean toggleWorkersActiveStatus(String jqmFqdn, boolean active, List<String> workerTypes) {
        List theWorkers = m_aasdk.Helper.getJqmData(jqmFqdn, "Worker", "", [:])
        boolean updateActiveStatus
        theWorkers.each { worker ->
            updateActiveStatus = false
            m_aasdk.Log.Trace("Worker id: ${worker.get("id")}, url: ${worker.get("url")} of type ${worker.get("types")} has active set to: ${worker.get("active")}.")
            if(!Objects.equals(worker.get("active"), active)) {
                workerTypes.each {type ->
                    if(worker.get("types").contains(type)) {
                        updateActiveStatus = true
                    }
                }
            }
            if(updateActiveStatus) {
                Map payload = ["active": active]
                List patchPayload = m_aasdk.Helper.generateHttpPatchPaylod(payload)
                if(!m_aasdk.Helper.updateJqmResource(jqmFqdn, "Worker", worker.get("id"), patchPayload)) {
                    m_aasdk.Log.Warn("Failed to toggle active status for worker with id: ${worker.get("id")}, url: ${worker.get("url")}")
                    return false
                }
            } else {
                m_aasdk.Log.Trace("No update needed for worker id: ${worker.get("id")}")
            }
        }
        return true
    }

    boolean disableWorkers(String host) {
        List<String> workerTypes = new ArrayList<>()
        workerTypes.add("NPS_PROV")
        workerTypes.add("NPS_DESTROY")
        return toggleWorkersActiveStatus(host, false, workerTypes)
    }

    // Get a JQM worker for the worker url.
    Object getWorker(String workerMachine) {
        List theWorkers = m_aasdk.Helper.getJqmData(m_aasdk.Config.getJmsHost(), "Worker", "", [:])
        Object worker = theWorkers.find {
            it.get("url").contains(workerMachine)
        }
        if(worker != null) {
            m_aasdk.Log.Trace("Worker id: ${worker.get("id")}, url: ${worker.get("url")} of type ${worker.get("types")} has active set to: ${worker.get("active")}.")
        }
        return worker
    }

    // Sets a JQM worker's active field for the worker url.
    boolean toggleWorkerActiveStatus(String workerMachine, boolean active) {
        boolean updateActiveStatus
        Object worker = getWorker(workerMachine)
        if(worker == null) {
            return false
        }
        if(!Objects.equals(worker.get("active"), active)) {
            updateActiveStatus = true
        }
        if(updateActiveStatus) {
            Map payload = ["active": active]
            List patchPayload = m_aasdk.Helper.generateHttpPatchPaylod(payload)
            if(!m_aasdk.Helper.updateJqmResource(m_aasdk.Config.getJmsHost(), "Worker", worker.get("id"), patchPayload)) {
                m_aasdk.Log.Warn("Failed to toggle active status for worker with id: ${worker.get("id")}, url: ${worker.get("url")}")
                return false
            }
        } else {
            m_aasdk.Log.Trace("No update needed for worker id: ${worker.get("id")}")
        }
        return true
    }

    boolean enableWorkers(String host) {
        List<String> workerTypes = new ArrayList<>()
        workerTypes.add("NPS_PROV")
        workerTypes.add("NPS_DESTROY")
        return toggleWorkersActiveStatus(host, true, workerTypes)
    }

    boolean enableDestroyWorkers(String host) {
        List<String> workerTypes = new ArrayList<>()
        workerTypes.add("NPS_DESTROY")
        return toggleWorkersActiveStatus(host, true, workerTypes)
    }

    boolean TearDownPodsForRange(String fileName, String resourceManagerUrl) {
        VSphere sphere = new VSphere(m_aasdk, new MachineInfo())
        try {

            def inputFile = new File(fileName)

            def inputJson = new JsonSlurper().parseText(inputFile.text)

            inputJson.PodNumbers.each {currentPod ->
                m_aasdk.Log.Info("Will tear down POD number: ${currentPod.Key}")
                sphere.DeletePodByNumber(currentPod.Key.toString())
                // Release resource from RM
                ReleaseResourceFromRM(currentPod.Value.toString(), resourceManagerUrl)
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("Exception in TearDownPodsForRange: ${ex.message}")
            return false
        } finally {
            sphere.finalize()
        }
        return true
    }

    void ReleaseResourceFromRM(String jobGuid, String resourceManagerUrl) {
        m_aasdk.Log.Trace("Releasing resources for jobGuid: " + jobGuid)
        String targetUrl = resourceManagerUrl + "releaseHost"
        HttpBuilder http = new HttpBuilder(targetUrl)
        http.request(POST, ANY) {
            headers.'JobGUID' = jobGuid
            response.success = {resp, reader ->
                m_aasdk.Log.Info("Response Status: " + resp.statusLine)
                m_aasdk.Log.Info("Response Text: " + reader.text)
            }
            response.failure = {resp, reader ->
                m_aasdk.Log.Error("Response Status: " + resp.statusLine)
                m_aasdk.Log.Error("Response Text: " + reader.text)
            }
        }
    }

    boolean ReleasePurpleResourceFromRM(String jobGuid, String resourceManagerUrl) {
        boolean status = true
        m_aasdk.Log.Trace("Releasing moved resources for jobGuid in Purple: " + jobGuid)
        String targetUrl = resourceManagerUrl + "releasemovedresources"
        HttpBuilder http = new HttpBuilder(targetUrl)
        http.request(POST, ANY) {
            headers.'JobGUID' = jobGuid
            response.success = {resp, reader ->
                m_aasdk.Log.Info("Response Status: " + resp.statusLine)
                m_aasdk.Log.Info("Response Text: " + reader.text)
            }
            response.failure = {resp, reader ->
                m_aasdk.Log.Error("Response Status: " + resp.statusLine)
                m_aasdk.Log.Error("Response Text: " + reader.text)
                status = false
            }
        }
        return status
    }

    boolean validateExportedConfigs(String exportConfigs) {
        JsonSlurper slurper = new JsonSlurper()
        def configs
        try {
            configs = slurper.parseText(exportConfigs)
        } catch (Exception ex) {
            m_aasdk.Log.Error("Unable to parse the Configs that were exported.")
            m_aasdk.Log.Error(ex.message)
            return false
        }

        // get count of configs. if it is less that 1
        m_aasdk.Log.Info(configs)

        if(configs.size() < 1) {
            m_aasdk.Log.Error("No Configs were exported.")
            return false
        }
        boolean configsValid = true
        configs.each {
            if (!(it.getAt("ID") instanceof Integer)) {
                configsValid &= false
            }
            m_aasdk.Log.Info("Exported Config: ${it.getAt("Name")}")
        }
        if (!configsValid) {
            m_aasdk.Log.Error("Some Configs were not valid.")
            return false
        }

        return true
    }

    // This is for getting the SetParameters.XML values for ePortal
    @SuppressWarnings("GroovyAccessibility")
    static HashMap getSetParametersItems() {
        return getSetParameters("cdaPortal_appSettings", m_aasdk.Config.credentialsMasterKey, m_aasdk.Config.credentialObjects)
    }

    static HashMap getSetParameters(String paramsKey, String master, String encrypted) {
        Credentials.getDecryptedItem(paramsKey, master, encrypted)
    }

    @SuppressWarnings("GroovyAccessibility")
    static String getEPortalConnectionString() {
        String connectionStringKey
        if (m_aasdk.Config.getPodNumber().toLowerCase().equals("prod")) {
            connectionStringKey = "cdaportal_prod"
        } else if (m_aasdk.Config.getPodNumber().toLowerCase().equals("stage")){
            connectionStringKey = "cdaportal_stage"
        } else {
            connectionStringKey = "cdaportal_cdaoncda"
        }

        return getConnectionString(connectionStringKey, m_aasdk.Config.credentialsMasterKey, m_aasdk.Config.credentialObjects)
    }

    @SuppressWarnings("GroovyAccessibility")
    static String getReadOnlyEPortalConnectionString() {
        String connectionStringKey
        if (m_aasdk.Config.getPodNumber().toLowerCase().equals("prod")) {
            connectionStringKey = "ro_prod"
        } else if (m_aasdk.Config.getPodNumber().toLowerCase().equals("stage")){
            connectionStringKey = "ro_stage"
        } else {
            connectionStringKey = "ro_cdaoncda"
        }

        return getConnectionString(connectionStringKey, m_aasdk.Config.credentialsMasterKey, m_aasdk.Config.credentialObjects)
    }

    @SuppressWarnings("GroovyAccessibility")
    static String getEPortalRootLink(boolean setupHTTPS) {
        String rootLinkKey
        if (m_aasdk.Config.getPodNumber().toLowerCase().equals("prod")) {
            rootLinkKey = "rootlink_prod"
        } else if (m_aasdk.Config.getPodNumber().toLowerCase().equals("stage")){
            rootLinkKey = "rootlink_stage"
        } else {
            rootLinkKey = "rootlink_cdaoncda"
        }

        String fqdn = getConnectionString(rootLinkKey, m_aasdk.Config.credentialsMasterKey, m_aasdk.Config.credentialObjects)
        String proto = setupHTTPS ? "https://" : "http://"
        return proto + fqdn
    }

    static String getConnectionString(String connectionStringKey, String masterKey, String encrypted) {
        Credentials.getConnectionString(connectionStringKey, masterKey, encrypted).replace("POD_NUM", m_aasdk.Config.getPodNumber()).replace("beaqa.lab", Constants.CDAonCDADomain)
    }

    @SuppressWarnings("GroovyAccessibility")
    // PAD: FIXME: Not used?
    static String getJqmConnectionString() {
        String connectionStringKey
        if (m_aasdk.Config.getPodNumber().toLowerCase().equals("prod")) {
            connectionStringKey = "jqm_prod"
        } else if (m_aasdk.Config.getPodNumber().toLowerCase().equals("stage")){
            connectionStringKey = "jqm_stage"
        } else {
            connectionStringKey = "jqm_cdaoncda"
        }

        return getConnectionStringForJqm(connectionStringKey, m_aasdk.Config.credentialsMasterKey, m_aasdk.Config.credentialObjects)
    }

    static String getConnectionStringForJqm(String connectionStringKey, String masterKey, String encrypted) {
        Credentials.getConnectionStringForJqm(connectionStringKey, masterKey, encrypted).replace("POD_NUM", m_aasdk.Config.getPodNumber()).replace("beaqa.lab", Constants.CDAonCDADomain)
    }

    @SuppressWarnings("GroovyAccessibility")
    static String getElmahConnectionString() {
        String connectionStringKey
        if (m_aasdk.Config.getPodNumber().toLowerCase().equals("prod")) {
            connectionStringKey = "elmah_prod"
        } else if (m_aasdk.Config.getPodNumber().toLowerCase().equals("stage")){
            connectionStringKey = "elmah_stage"
        } else {
            connectionStringKey = "elmah_cdaoncda"
        }

        return getConnectionString(connectionStringKey, m_aasdk.Config.credentialsMasterKey, m_aasdk.Config.credentialObjects)
    }

    @SuppressWarnings("GrMethodMayBeStatic")
    boolean writeRMConfig(String sourceDir, String targetDir = null) {
        FileWriter writer = null

        File configFile = null
        new File(sourceDir).eachFileRecurse(FileType.FILES) {file ->
            if(file.name == "ResourceManager.exe.config") {
                configFile = file
            }
        }
        m_aasdk.Log.Info("Found original file ${configFile.path}")
        String targetConfigFile = configFile.path
        if (null != targetDir) {
            targetConfigFile = Config.joinPaths(targetDir, configFile.name)
        }

        try {
            // parse the xml and inject the stuff
            def xml = new XmlSlurper().parse(configFile.path)

            xml.userSettings."ResourceManager.Properties.Settings".setting.each {
                if (it.@name == "ScraperLocation") {
                    m_aasdk.Log.Trace("Updating the value for ${it.@name} value: http://${m_aasdk.Config.getCacheFQDN()}:9098/caas/v1/")
                    it.value = "http://${m_aasdk.Config.getCacheFQDN()}:9098/caas/v1/"
                }
            }

            // write the changes back to the file
            m_aasdk.Log.Trace("Writing to target file ${targetConfigFile}")
            writer = new FileWriter(targetConfigFile)
            m_aasdk.Log.Trace("Wrote target file ${targetConfigFile}")
            XmlUtil.serialize(xml, writer)
        } catch (Exception ex) {
            m_aasdk.Log.Error(ex.message)
            return false
        } finally {
            if (null != writer) {
                writer.close()
            }
        }
        return true
    }

    @SuppressWarnings("GrMethodMayBeStatic")
    boolean writeBAXconfig(String sourceDir, String targetDir = null) {
        FileWriter writer = null

        File configFile = null
        new File(sourceDir).eachFileRecurse(FileType.FILES) {file ->
            if(file.name == "BAX.exe.config") {
                configFile = file
            }
        }
        String targetConfigFile = configFile.path
        if (null != targetDir) {
            targetConfigFile = Config.joinPaths(targetDir, configFile.name)
        }

        try {
            // parse the xml and inject the stuff
            def xml = new XmlSlurper().parse(configFile.path)

            xml.applicationSettings."BAX.Properties.Settings".setting.each {
                if (it.@name == "info1") {
                    m_aasdk.Log.Info("Updating the value for ${it.@name}")
                    it.value = Credentials.recryptThings("${Credentials.decodeStuff(m_aasdk.Config.getThings())}@${m_aasdk.Config.getThatDomain()}")
                }
                if (it.@name == "info2") {
                    m_aasdk.Log.Info("Updating the value for ${it.@name}")
                    it.value = m_aasdk.Config.getStuff()
                }
            }

            // write the changes back to the file
            writer = new FileWriter(targetConfigFile)
            XmlUtil.serialize(xml, writer)
        } catch (Exception ignore) {
            return false
        } finally {
            if (null != writer) {
                writer.close()
            }
        }
        return true
    }

    static boolean writeJQMConfig(File configFrom, File configTo, String jmsHost, String dbMachineFqdn,
                                  Credential ePortalNtlmCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM),
                                  Credential ePortalTokens = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALTOKEN))
    {
        m_aasdk.Log.Trace("writeJQMConfig() configFrom: ${configFrom.getPath()} configTo: ${configTo.getPath()}")
        // NTLM creds
        String callHomeDomain = ePortalNtlmCreds.domain.bytes.encodeBase64().toString()
        String callHomeUser = ePortalNtlmCreds.username.bytes.encodeBase64().toString()
        String callHomePass = ePortalNtlmCreds.password.bytes.encodeBase64().toString()
        // Token creds
        String tokenDomain = ePortalTokens.domain.bytes.encodeBase64().toString()
        String tokenUser = ePortalTokens.username.bytes.encodeBase64().toString()
        String token = ePortalTokens.password.bytes.encodeBase64().toString()

        FileWriter writer = null
        //Files.copy(configFrom.toPath(), configTo.toPath(), StandardCopyOption.REPLACE_EXISTING)
        try {
            JsonSlurper slurper = new JsonSlurper()
            Object jsonObject = slurper.parse(configFrom)
            jsonObject["InteropToolUrl"] = "http://${m_aasdk.Config.getJmsHost()}:9089"
            jsonObject["ResourceManagerURL"] = "http://${jmsHost}:9096/RM/v1.0"

            if(null == jsonObject["EportalInfo"]) {
                jsonObject["EportalInfo"] = new HashMap<String, Object>()
            }

            jsonObject["EportalInfo"]["Location"] = m_aasdk.Config.getJmsHost()
            jsonObject["EportalInfo"]["Info1"] = callHomeUser
            jsonObject["EportalInfo"]["Info2"] = callHomePass
            jsonObject["EportalInfo"]["Info3"] = callHomeDomain
            jsonObject["EportalInfo"]["Info4"] = tokenDomain
            jsonObject["EportalInfo"]["Info5"] = tokenUser
            jsonObject["EportalInfo"]["Info6"] = token

            if(null == jsonObject["DBInfo"]) {
                jsonObject["DBInfo"] = new HashMap<String, Object>()
            }

            jsonObject["DBInfo"]["Server"] = dbMachineFqdn
            jsonObject["DBInfo"]["Database"] = "CDA"
            jsonObject["DBInfo"]["InfoKeyName"] = "jms_configs".bytes.encodeBase64().toString()

            // write the changes back to the file
            writer = new FileWriter(configTo)
            writer.write(new JsonBuilder(jsonObject).toPrettyString())
            writer.flush()
        } catch (Exception ignore) {
            m_aasdk.Log.Info(ignore.toString())
            ignore.printStackTrace()
            return false
        } finally {
            if (null != writer) {
                writer.close()
            }
        }

        return true
    }

    static boolean callDigestDirtyLabPBJ(Machine redCtrl) {
        try {
            String ctrlAASDK = "http://${redCtrl.getIPAddress(false)}:7071"
            InfraRestClient restClient = new InfraRestClient(ctrlAASDK, true)
            restClient.setHeaders(Accept: 'application/json')
            //restClient.getClient().getParams().setParameter('http.connection.timeout', 20000) // 5 seconds connection timeout
            //restClient.getClient().getParams().setParameter('http.socket.timeout', 20000) // 5 seconds read timeout


            String pbjFilePath = m_aasdk.Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getProjectRoot(), Config.getPropertiesFile())
            File propFile = new File(pbjFilePath)
            if(!propFile.exists()) {
                throw new Exception("callDigestDirtyLabPBJ: PBJ file missing: ${propFile.getPath()}")
            }
            String pbjContent = new String(Files.readAllBytes(propFile.toPath()))

            HttpResponseDecorator res = null
            boolean success = false
            int retries = 10
            while(retries >= 0 && !success) {
                m_aasdk.Log.Info("CDA::callDigestDirtyLabPBJ with ${retries} retries remaining")
                res = restClient.post(contentType: JSON, body: pbjContent, path: "/v1/PodMgmt/DigestDirtyLabPBJ")
                if(res == null){
                    m_aasdk.Log.Error("callDigestDirtyLabPBJ failed, unable to reach controller: ${ctrlAASDK}")
                    Thread.sleep(Constants.secondsToMilliseonds(30))
                }
                else {
                    success = true
                }
                retries--
            }
            if(res.responseData != null && res.responseData.result == true) {
                m_aasdk.Log.Info("Result from DigestDirtyLabPBJ: ${res.responseData.result}, Message: ${res.responseData.info}")
                return true
            } else {
                m_aasdk.Log.Error("Unexpected result from DigestDirtyLabPBJ: ${res.responseData}")
                return false
            }
        }
        catch (Exception ex)
        {
            m_aasdk.Log.Error("callDigestDirtyLabPBJ: Encountered Exception: ${ex.message}")
            return false
        }
    }

    static boolean callReconfigurePodForDirtyLab(Machine redCtrl, int timeoutMinutes = 30) {
        String ctrlAASDK = "http://${redCtrl.getIPAddress(false)}:7071"
        InfraRestClient restClient = new InfraRestClient(ctrlAASDK, true)
        restClient.setHeaders(Accept: 'application/json')
        try {
            HttpResponseDecorator res = restClient.post(contentType: JSON, path: "/v1/PodMgmt/ReconfigurePodForDirtyLab")
            if(res == null){
                m_aasdk.Log.Error("ReconfigurePodForDirtyLab kick off failed, unable to reach controller: ${ctrlAASDK}")
                return false
            }
            else if(res.responseData != null && res.responseData.result == true) {
                m_aasdk.Log.Info("Result from ReconfigurePodForDirtyLab kick off: ${res.responseData.result}, Message: ${res.responseData.message}")
            } else {
                m_aasdk.Log.Error("Unexpected result from ReconfigurePodForDirtyLab kick off: ${res.responseData}")
                return false
            }
        }
        catch (Exception ex)
        {
            m_aasdk.Log.Error("callReconfigurePodForDirtyLab: Unable to kick off reconfigure, encountered Exception when making first call: ${ex.message}")
            return false
        }

        long currentTime = System.currentTimeMillis()
        long endTime = currentTime + Constants.minutesToMilliseconds(timeoutMinutes)
        boolean isDone = false
        boolean reconfigureResult = false
        int sleepTimeMili = 10000 //30 seconds
        while(!isDone &&  currentTime < endTime)
        {
            try {
                HttpResponseDecorator res = restClient.post(contentType: JSON, path: "/v1/PodMgmt/ReconfigurePodForDirtyLab")
                if(res == null){
                    m_aasdk.Log.Error("ReconfigurePodForDirtyLab: unable to reach controller: ${ctrlAASDK}")
                }
                else if(res.responseData != null) {
                    if(res.responseData.result == false){
                        isDone = true
                        m_aasdk.Log.Error("ReconfigurePodForDirtyLab Failed: ${res.responseData}")
                    } else {
                        m_aasdk.Log.Info("ReconfigurePodForDirtyLab Result: ${res.responseData.result}, Message: ${res.responseData.message}")
                        m_aasdk.Log.Trace("ReconfigurePodForDirtyLab Full Result: ${res.responseData}")
                        if(res.responseData.done == true) {
                            isDone = true
                            reconfigureResult = true
                            continue
                        }
                    }
                }
                else
                {
                    m_aasdk.Log.Warn("ReconfigurePodForDirtyLab: Unexpected response: ${res}")
                    //return false
                }
            }
            catch (Exception ex){
                m_aasdk.Log.Error("callReconfigurePodForDirtyLab: Encountered Exception: ${ex.message}")
            }
            sleep(sleepTimeMili)
            currentTime = System.currentTimeMillis()
        }
        return reconfigureResult
    }
}
