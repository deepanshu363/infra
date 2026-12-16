package com.mcafee.mis.aasdk.common

//import com.intel.utils.epo.connector.Base64
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.DeploymentItem
import com.mcafee.mis.aasdk.app.applayeritems.ApplicationItem
import com.mcafee.mis.aasdk.app.applayeritems.ExtensionItem
import com.mcafee.mis.aasdk.app.applayeritems.PackageItem
import com.mcafee.mis.aasdk.common.Constants.CREDENTIAL_TYPE
import com.mcafee.mis.aasdk.common.Constants.IOPS_SET_POINT
import com.mcafee.mis.aasdk.common.Constants.IPSTACK
import com.mcafee.mis.aasdk.common.Constants.PROVISION_TYPE
import com.mcafee.mis.aasdk.common.database.MicrosoftSQL
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonOutput
import groovy.json.JsonParserType
import groovy.json.JsonSlurper
import groovy.transform.Synchronized
import groovy.transform.WithReadLock
import groovy.transform.WithWriteLock
import org.apache.commons.collections.map.LazyMap
import org.apache.commons.lang.StringUtils
import org.apache.commons.lang3.SystemUtils
import org.apache.http.conn.util.InetAddressUtils
import org.everit.json.schema.Schema
import org.everit.json.schema.ValidationException
import org.everit.json.schema.loader.SchemaLoader
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.file.Files
import org.json.JSONObject
import org.json.JSONTokener
import com.mcafee.mis.aasdk.os.Machine

import java.text.SimpleDateFormat
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.Lock
import java.util.concurrent.locks.ReentrantLock

@SuppressWarnings("GroovyAssignabilityCheck")
class Config {
    private static String thePropertiesFile = 'properties.json'
    private static String m_jqmFqdn
    private static String projectRoot = null
    private static env = null
    static Constants.LOG_FILENAMES m_logFileNameType = null
    private static boolean m_requestCredentials = false

    private static synchronized HashMap jsonProps = null

    private static synchronized ConcurrentHashMap<Integer, Object> m_VCentersEx = new ConcurrentHashMap<Integer, Object>()
    private static synchronized ConcurrentHashMap<Integer, Object> m_ClustersEx = new ConcurrentHashMap<Integer, Object>()
    private static synchronized ConcurrentHashMap<Integer, Object> m_DatastoresEx = new ConcurrentHashMap<Integer, Object>()
    private static synchronized ConcurrentHashMap<Integer, Network> m_NetworksEx = new ConcurrentHashMap<Integer, Network>()

    private static synchronized ArrayList<String> m_DnsList = null
    private static synchronized String m_DomainName = null
    private static synchronized Constants.POD_LOCATION m_PodGeo = null
    private static synchronized Constants.POD_TYPE m_PodType = null


    private static Integer schemaVersion = 1
    private static Logger m_log = null
    private static boolean m_isDev = false

    private static String propertiesSchemaFile = null

    private static String automationDirectory = "C:\\Automation"
    private static String automationDirectoryLinux = "/opt/Interop"
    private static String aasdkInstallerDirectory = null
    private static String artifactDirectory = null
    private static String schemaRoot = null

    public static String sourceVmFolder = null
    // This value is PBJ-wide and comes from the JSON.  It is *only* meant for the zCDAImages piece.
    public static String m_baseImageFolderOverride = null

    private static boolean m_perfectPodRequested
    private static boolean m_skipJsonValidation
    private static boolean m_retryWithMinimumProps
    public static boolean loadedWithMinimumProps = false
    private static Long m_clientIOPs = null
    private static Long m_serverIOPs = null
    private static Long m_maxIOPs = null
    private static IOPS_SET_POINT m_iopsSetPoint = IOPS_SET_POINT.UNKNOWN

    public static ArrayList<MachineInfo> machineInfos = new ArrayList<MachineInfo>()

    public static HashMap<String, String> tintriSessionIDs = new HashMap<String, String>()

    private static ArrayList<AppLayerItem> m_appLayerItems = new ArrayList<AppLayerItem>()

    private static synchronized String credentialObjects = null
    private static String credentialsMasterKey = null
    private static String jobSecretToken = null
    private static Map<String, String> userParams = [:]
    private static Map<String, String> m_mvisionPodInfo = [:]
    private static LinkedHashMap<String, String> m_mvisionTenantInfo = [:]

    private static String m_secretDomain = new String(Base64.getDecoder().decode("Y2Rh"))
    private static String m_secretUser = new String(Base64.getDecoder().decode("am1zYWRtaW4="))
    //private static String m_secretDomain = "beaqa.lab"
    //private static String m_secretUser = "misauto"

    private static String linuxArtifactFolder = System.getProperty('user.dir') + "/artifacts"

    private static Lock concurrencyLock = new ReentrantLock()

    public static boolean localIsCtrl = false
    public static synchronized HashMap<String, ArrayList<MachineActivity>> podActivity = new HashMap<>()

    public static volatile String m_gcpProject
    public static volatile String m_gcpRegion
    public static volatile String m_gcpZone
    public static volatile String m_gcpSoleTenantZone

    Config(Logger log, String propsFile, boolean loadPropsFile, String jqmFqdn, String aasdkInstallerDir, boolean isDev, boolean skipValidation = false, Constants.LOG_FILENAMES logFileNameType = Constants.LOG_FILENAMES.DEFAULT, boolean retryWithMinimumProps = false, boolean requestCredentials = true) {
        projectRoot = System.getProperty('user.dir')
        aasdkInstallerDirectory = aasdkInstallerDir
        m_log = log
        m_jqmFqdn = jqmFqdn
        m_isDev = isDev
        m_skipJsonValidation = skipValidation
        m_logFileNameType = logFileNameType
        m_retryWithMinimumProps = retryWithMinimumProps
        m_requestCredentials = requestCredentials

        schemaRoot = Helper.joinPaths(SystemUtils.IS_OS_LINUX, projectRoot, 'configs', 'schemas')
        propertiesSchemaFile = "properties.json.schema"

        if(propsFile != null && propsFile != "") {
            m_log.Info("Setting thePropertiesFile to : ${propsFile}")
            thePropertiesFile = propsFile
        }
        if(!new File(projectRoot + File.separator + "temp").exists()) {
            new File(projectRoot + File.separator + "temp").mkdirs()
        }

        if(loadPropsFile) {
            loadJSONProps()
            if (!loadedWithMinimumProps) {
                loadAppLayerItems()
                artifactDirectory = joinPaths(getAutomationDir(), "Artifacts")
                if(SystemUtils.IS_OS_LINUX) {
                    artifactDirectory = linuxArtifactFolder
                }
                if(!m_skipJsonValidation)
                    assignAllVips()
            }
            String localHostname = InetAddress.getLocalHost().getHostName()
            if(!StringUtils.isEmpty(localHostname) && localHostname.toUpperCase().startsWith(getPodNumber())) {
                localIsCtrl = true
            }
        }
    }

    static void addToNetworks(Network network) {
        def originalNetworks = jsonProps.networks
        try {
            if(!m_NetworksEx.containsKey(network.Id)) {
                m_NetworksEx.put(network.Id, network)
                jsonProps.networks.add(network.GetLazyMap())
                rewriteJsonToDisk()
            }
        } catch(Exception ex) {
            m_log.Error("Failed to add new network.", ex)
            jsonProps.networks = originalNetworks
            throw new Exception("Failed to add new network.")
        }
    }

    static void addToVCenters(Object vcenterInfo) {
        try {
            if(!m_VCentersEx.containsKey(vcenterInfo.Id)) {
                m_VCentersEx.put(vcenterInfo.Id, vcenterInfo)
            }
        } catch(Exception ex) {
            m_log.Error("Failed to add new vCenter.", ex)
            throw new Exception("Failed to add new vCenter.")
        }
    }

    static void addMachineActivity(String activity, String timingName, boolean status, MachineInfo mi, AppLayerItem ali = null, String machineName = null) {
        long startTime = m_log.GetStartTiming(timingName)
        String startTimeReadable = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date(startTime))
        String formattedDuration = m_log.formatMilliseconds(m_log.GetElapsedTiming(timingName))
        MachineActivity machActivity = new MachineActivity(activity, status, startTimeReadable, formattedDuration, mi, ali)
        String machName
        if(mi == null && machineName == null){
            m_log.Error("unable to add machine activity for activity: ${activity} since both the MachineInfo and machineName params were null")
            return
        } else if(mi != null){
            machName = mi.name
        } else {
            machName = machineName
        }
        synchronized(podActivity) {
            if(!podActivity.containsKey(machName)) {
                podActivity.put(machName, new ArrayList<MachineActivity>())
            }
            podActivity[machName].add(machActivity)
        }
    }

    // reload the specified propsFile, or just reload the current one
    static loadPropsFile(String propsFile = null) {
        if (null != propsFile)
            thePropertiesFile = propsFile

        m_log.Info(propsFile)
        m_log.Info(thePropertiesFile)

        loadJSONProps()
        loadAppLayerItems()
        artifactDirectory = joinPaths(getAutomationDir(), "Artifacts")
    }

    static boolean skipWaitForIdle() {
        return true
    }

    static boolean newDomainJoin() {
        // TODO: Make this a user param or potentially a CDA default?
        return true
    }

    static boolean addMachines(ArrayList<Machine> machines) {
        def originalMachines = jsonProps.machines
        try {
            machines.each { machine ->
                    if(null == machineInfos.find { it.name.equalsIgnoreCase(machine.name) }) {
                    jsonProps.machines.add(machine.machineInfo)
                }
            }
        } catch(Exception ex) {
            m_log.Warn("-------------------------->")
            m_log.Error(ex)
            jsonProps.machines = originalMachines
            m_log.Warn("Failed to add machines.")
            return false
        }

        writeJSONWithIPs(null)
        return true
    }

    static boolean addEdeDeploymentKey(String deploymentKey) {
        // An Ede POD in Production should have only one deployment key per POD, but in cases of testing or development
        // we can run the EDE wrapper more than once in a POD resulting in multiple deployment keys per pod.
        // Hence its good to keep jsonProps.deploymentKeys as a List of values.
        if(deploymentKey != null) {
            deploymentKey = deploymentKey.toUpperCase()
        }
        if(!jsonProps.deploymentKeys) {
            jsonProps.deploymentKeys = []
        }
        if(jsonProps.deploymentKeys.find{it.toUpperCase() == deploymentKey}) {
            m_log.Warn("Deployment key ${deploymentKey} already present.")
            return true
        }
        jsonProps.deploymentKeys.add(deploymentKey)
        try {
            rewriteJsonToDisk()
            AASDKService.resetService()
        } catch (Exception ex) {
            m_log.Error("Failed to reset AASDK Service.")
            return false
        }
        return true
    }

    static ArrayList<String> getDeploymentKeys() {
        if(!jsonProps.deploymentKeys) {
            jsonProps.deploymentKeys = []
            rewriteJsonToDisk()
        }
        return jsonProps.deploymentKeys
    }

    static enrichMachinesFromTerraform(ArrayList<Machine> machines) {
        machines.each { tfMachine ->
            jsonProps.machines.each { jsonMachine ->
                if(tfMachine.name.equalsIgnoreCase(jsonMachine.name.toString())
                        && !StringUtils.isEmpty(jsonMachine.provisioning)
                        && jsonMachine.provisioning.toString().equalsIgnoreCase("gcp")) {
                    // TODO: What else do we need?
                    if(jsonMachine instanceof Machine) {
                        jsonMachine.setIPAddress(tfMachine.machineInfo.ipAddress)
                    } else if (jsonMachine instanceof MachineInfo) {
                        jsonMachine.ipAddress = tfMachine.machineInfo.ipAddress
                    } else {
                        jsonMachine.ip = tfMachine.machineInfo.ipAddress
                    }
                    jsonMachine.cloudBootDisk = tfMachine.machineInfo.cloudBootDisk
                    jsonMachine.cloudMachineType = tfMachine.machineInfo.cloudMachineType
                }
            }
        }

        writeJSONWithIPs(null)
    }

    static String getStuff() {
        if (jsonProps && jsonProps.AASDK_Input && jsonProps.AASDK_Input.aasdk_stuff) {
            return jsonProps.AASDK_Input.aasdk_stuff
        } else {
            return Constants.Stuff
        }
    }

    static String getThings() {
        if (jsonProps && jsonProps.AASDK_Input && jsonProps.AASDK_Input.aasdk_things) {
            return jsonProps.AASDK_Input.aasdk_things
        } else {
            return Constants.Things
        }
    }

    static String getThatDomain() {
        if (jsonProps && jsonProps.AASDK_Input && jsonProps.AASDK_Input.aasdk_domain) {
            return Credentials.decodeStuff(jsonProps.AASDK_Input.aasdk_domain)
        } else {
            return Credentials.decodeStuff(Constants.ThatDomain)
        }
    }

    static String getBeaengDomain() {
        return Constants.InfrastructureDomain
    }

    static String getCorpzoneDomain() {
        return Constants.corpzoneDomain
    }

    static String getEntsecDomain() {
        return Constants.entsecDomain
    }

    static String getCorpNaiDomain() {
        return Constants.corpNaiDomain
    }

    static String getTimeServer() {
        return "time.${getEntsecDomain()}"
    }

    static String getIPv6TimeServer() {
        // This is the only one we have that works
        return "2.us.pool.ntp.org"
    }

    static Long getMaximumIOPs(Constants.ROLE_TYPE roleType) {
        if (roleType == Constants.ROLE_TYPE.CLIENT) {
            return getDefaultClientIOPs()
        } else {
            return getDefaultServerIOPs()
        }
    }

    static Long getDefaultClientIOPs() {
        if (null == m_clientIOPs) {
            Long clientIOPs = Constants.DefaultClientIOPs
            // userparam > AASDK_input > Constant
            try {
                if(null != nullOrValue(getUserParamItem("ClientIOPs"))) {
                    clientIOPs = getUserParamItem("ClientIOPs").toLong()
                } else if(null != nullOrValue(getAASDKInput('ClientIOPs'))) {
                    clientIOPs = Credentials.decodeStuff(getAASDKInput('ClientIOPs')).toLong()
                }
            } catch(Exception ignore) {
                m_log.Warn("Failed to decode or cast the ClientIOPs so using default value")
                clientIOPs = Constants.DefaultClientIOPs
            }

            // don't let users go over the maximum allowed IOPs
            if(clientIOPs <= getMaximumAllowedIOPs()) {
                m_clientIOPs = clientIOPs
            } else {
                m_clientIOPs = getMaximumAllowedIOPs()
            }
        }
        return m_clientIOPs
    }

    static Long getDefaultServerIOPs() {
        if (null == m_serverIOPs) {
            Long serverIOPs = Constants.DefaultServerIOPs
            // userparam > AASDK_input > Constant
            try {
                if(null != nullOrValue(getUserParamItem("ServerIOPs"))) {
                    serverIOPs = getUserParamItem("ServerIOPs").toLong()
                } else if(null != nullOrValue(getAASDKInput('ServerIOPs'))) {
                    serverIOPs = Credentials.decodeStuff(getAASDKInput('ServerIOPs')).toLong()
                }
            } catch(Exception ignore) {
                m_log.Warn("Failed to decode or cast the ServerIOPs so using default value")
                serverIOPs = Constants.DefaultServerIOPs
            }

            // don't let users go over the maximum allowed IOPs
            if(serverIOPs <= getMaximumAllowedIOPs()) {
                m_serverIOPs = serverIOPs
            } else {
                m_serverIOPs = getMaximumAllowedIOPs()
            }
        }
        return m_serverIOPs
    }

    static Long getMaximumAllowedIOPs() {
        if (null == m_maxIOPs) {
            try {
                if(null != nullOrValue(getAASDKInput('MaximumAllowedIOPs'))) {
                    m_maxIOPs = Credentials.decodeStuff(getAASDKInput('MaximumAllowedIOPs')).toLong()
                } else {
                    m_maxIOPs = Constants.MaximumAllowedIOPs
                }
            } catch(Exception ignore) {
                m_log.Warn("Failed to decode or cast the MaximumAllowedIOPs so using default value")
                m_maxIOPs = Constants.MaximumAllowedIOPs
            }
        }
        return m_maxIOPs
    }

    static IOPS_SET_POINT getIOPsSetPoint() {
        if (m_iopsSetPoint == IOPS_SET_POINT.UNKNOWN) {
            try {
                if(null != nullOrValue(getUserParamItem("IOPsSetPoint"))) {
                    m_iopsSetPoint = IOPS_SET_POINT.getIOPsSetPointEnum(getUserParamItem('IOPsSetPoint'))
                } else if(null != nullOrValue(getAASDKInput('IOPsSetPoint'))) {
                    m_iopsSetPoint = IOPS_SET_POINT.getIOPsSetPointEnum(Credentials.decodeStuff(getAASDKInput('IOPsSetPoint')))
                } else {
                    m_iopsSetPoint = Constants.DefaultIOPsPoint
                }
            } catch(Exception ignore) {
                m_log.Warn("Failed to decode or cast the IOPsSetPoint so using default value")
                m_iopsSetPoint = Constants.DefaultIOPsPoint
            }
        }

        return m_iopsSetPoint
    }

    static boolean isDev() {
        return m_isDev
    }

    static getRawConfig() {
        return jsonProps
    }

    static boolean isProvByNps() {
        try {
            if('provByNps' in jsonProps) {
                return jsonProps.provByNps
            }
        } catch(Exception ex) {
            m_log.Error("Caught exception ${ex}, message: ${ex.message}")
        }
        return false
    }

    // Not thread safe.
    static getRawConfigFromPropsFile() {
        return new File(joinPaths(projectRoot, getPropertiesFile())).getText()
    }

    static String getPropertiesFile() {
        return thePropertiesFile
    }

    static String getProjectRoot() {
        return projectRoot.toString()
    }

    static Integer getSchemaVersion() {
        return schemaVersion
    }

    static getMVisionTenantUserName(int index) {
        if(null == m_mvisionTenantInfo || m_mvisionTenantInfo.isEmpty()) {
            populateMVisionTenantInfo()
        }
        //m_log.Debug("keySet" + m_mvisionTenantInfo.keySet())
        //return m_mvisionTenantInfo.keySet()[index - 1]
        return (new ArrayList<String>(m_mvisionTenantInfo.keySet())).get(index - 1)

    }

    static getMVisionTenantPassword(int index) {
        if(null == m_mvisionTenantInfo || m_mvisionTenantInfo.isEmpty()) {
            populateMVisionTenantInfo()
        }
        m_log.Debug("valueSet" + m_mvisionTenantInfo.values())
        //return m_mvisionTenantInfo.values()[index - 1 ]
        return (new ArrayList<String>(m_mvisionTenantInfo.values())).get(index - 1)
    }

    static boolean populateMVisionTenantInfo(){
        File file = new File(getAutomationDir() + "/tenantOutput.json")
        if(file.exists()){
            file.readLines().each { line ->
                if(!line.isEmpty())
                {
                    String[] tokens = line.split(":")
                    m_log.Debug("tokens are ${tokens}")
                    m_mvisionTenantInfo.put(tokens[0],tokens[1])
                }
            }
            m_log.Debug("m_mvisionTenantInfo" + m_mvisionTenantInfo)
            return true
        }else {
            m_log.Error("Failed to find file: " + file.absolutePath)
            return false
        }
    }

    static String getMVisionPodSize() {
        try {
            if('aws_pod_size' in jsonProps) {
                m_log.Debug("aws pod size from the pbj picked from CDADefaults: ${jsonProps.aws_pod_size}")
                return jsonProps.aws_pod_size
            }
        } catch(Exception ex) {
            m_log.Error("Caught exception ${ex}, message: ${ex.message}")
        }
        return "dev"
    }

    @Deprecated //Use Helper.joinPathsEx instead
    static String joinPaths(String... pathList) {
        ArrayList<String> toReturn = new ArrayList<String>()
        pathList.each {
            toReturn.add(it)
        }
        return toReturn.join(File.separator)
    }

    static loadJSONProps() {
        if (m_retryWithMinimumProps) {
            try {
                loadJSONProps(false)
            } catch (Exception ignore) {
                m_log.Warn("Unable to load the full props file. Attempting to load just enough to teardown the POD.")
                m_skipJsonValidation = true
                propertiesSchemaFile = null
                loadJSONProps(true)
                loadedWithMinimumProps = true
            }
        } else {
            loadJSONProps(false)
        }
    }

    public static reloadJSONProps() {
        loadJSONProps(false)
    }

    static loadJSONProps(boolean retryForMinimumTeardown) {
        String propFilePath = joinPaths(projectRoot, getPropertiesFile())
        jsonProps = Collections.synchronizedMap(loadJSONfile(propFilePath, propertiesSchemaFile))
        // NPS: This is the magic sauce that tells AASDK to skip provisioning.
        jsonProps.provByNps = true

        m_baseImageFolderOverride = jsonProps.baseImageFolderOverride

        m_DnsList = new ArrayList<String>()

        if(jsonProps.containsKey('schemaVersion')){
            if(null != nullOrValue(jsonProps.schemaVersion)) {
                schemaVersion = jsonProps.schemaVersion
            }
        }

        if(getSchemaVersion() >= 4) {
            if(jsonProps.containsKey('VCenterInfo') && jsonProps.VCenterInfo != null){
                m_VCentersEx.put(jsonProps.VCenterInfo.Id, jsonProps.VCenterInfo)
            }
            if(jsonProps.containsKey('Redzone') && jsonProps.Redzone != null && jsonProps.Redzone.containsKey('VCenterInfo')) {
                m_VCentersEx.put(jsonProps.Redzone.VCenterInfo.Id, jsonProps.Redzone.VCenterInfo)
            }
            if(jsonProps.containsKey('clusters')){
                jsonProps.clusters.each{m_ClustersEx.put(it.Id, it)}
            }
            if(jsonProps.containsKey('datastores')){
                jsonProps.datastores.each{m_DatastoresEx.put(it.Id, it)}
            }
            if(jsonProps.containsKey('networks')){
                jsonProps.networks.each{m_NetworksEx.put(it.Id, new Network(it))}
            }
            if(jsonProps.containsKey('Redzone') && jsonProps.Redzone != null && jsonProps.Redzone.containsKey('networks')) {
                jsonProps.Redzone.networks.each{m_NetworksEx.put(it.Id, new Network(it))}
            }

            if(jsonProps.containsKey('gcp_info') && jsonProps.gcp_info != null) {
                if(jsonProps.gcp_info.containsKey('gcp_project_id')){
                    m_gcpProject = jsonProps.gcp_info.gcp_project_id
                }
                if(jsonProps.gcp_info.containsKey('gcp_region')){
                    m_gcpRegion = jsonProps.gcp_info.gcp_region
                }
                if(jsonProps.gcp_info.containsKey('gcp_zone')){
                    m_gcpZone = jsonProps.gcp_info.gcp_zone
                }
                if(jsonProps.gcp_info.containsKey('gcp_soletenant_zone')){
                    m_gcpSoleTenantZone = jsonProps.gcp_info.gcp_soletenant_zone
                }
            }
        } else {
            if(!StringUtils.isEmpty(jsonProps.podHost)) {
                m_ClustersEx.put(1, ["Id": 1, "Name": jsonProps.podHost, "Type": "Normal"])
            }
            if(!StringUtils.isEmpty(jsonProps.appleHost)) {
                m_ClustersEx.put(2, ["Id": 2, "Name": jsonProps.appleHost, "Type": "Apple"])
            }
            if(null != jsonProps.WinDataStores) {
                m_DatastoresEx.put(1, ["Id": 1, "Name": jsonProps.WinDataStores[0], "Type": "Tintri"])
            }
            if(null != jsonProps.AppleDataStores) {
                m_DatastoresEx.put(2, ["Id": 2, "Name": jsonProps.AppleDataStores[0], "Type": "Tintri"])
            }
            if(null != jsonProps.WinNetworks) {
                m_NetworksEx.put(1, new Network(["Id": 1, "Name": jsonProps.WinNetworks[0].VLANName, "DefaultGateway": jsonProps.WinNetworks[0].DefaultGateway, "SubnetMask": jsonProps.WinNetworks[0].SubnetMask]))
            }
            if(null != jsonProps.AppleNetworks) {
                m_NetworksEx.put(1, new Network(["Id": 2, "Name": jsonProps.AppleNetworks[0].VLANName, "DefaultGateway": jsonProps.AppleNetworks[0].DefaultGateway, "SubnetMask": jsonProps.AppleNetworks[0].SubnetMask]))
            }
        }
        if(jsonProps.perfectPodRequested == null){
            m_log.Info("perfectPod was not set. Setting it to true")
            m_perfectPodRequested = true
        }else{
            m_perfectPodRequested = jsonProps.perfectPodRequested
        }

        if(!retryForMinimumTeardown) {
            // Adding masterKey to and sending user parameters in string in value and to RM.
            // Refer : https://jira-lvs.prod.mcafee.com/browse/AUTOMATIOO-4936 and https://confluence-lvs.prod.mcafee.com/pages/viewpage.action?pageId=63196664
            if(jsonProps.userParameters.find {it.key == "tempkey"}?.value) {
                def parser = new JsonSlurper()
                parser.parseText(jsonProps.userParameters.find {it.key == "tempkey"}?.value).each {
                    //Removing tabs and trimming spaces
                    jsonProps.userParameters.put(it.key.replace("\t", "").trim(), it.value.replace("\t", "").trim())
                }
            }

            jsonProps.userParameters.each {
                if(it.key.toString().startsWith("cdaencrypt_") && m_requestCredentials) {
                    if(null == jobSecretToken)
                        populateJobSecretToken()
                    userParams.put(it.key.toString().replace("cdaencrypt_", ""), Decryptor.decrypt(jobSecretToken, it.value.toString()))
                    // Filtering "tempkey" and populating userParams
                } else if(it.key != "tempkey") {
                    userParams.put(it.key.toString(), it.value.toString())
                }
            }

            if(jsonProps.VCenterInfo != null) {
                jsonProps.VCenterInfo.DNS.each {
                    if(null != it && !StringUtils.isEmpty(it)) {
                        m_DnsList.add(it.toString())
                    }
                }
            }

            if(getPodType() == Constants.POD_TYPE.CDA_ON_CDA || isEnvUpgrade()) {
                if(isStageOrProdUpgrade() && m_logFileNameType == Constants.LOG_FILENAMES.PROVISIONPOD) {
                    m_log.Info("Overriding to the Constants.InfrastructureDomain")
                    m_DomainName = Constants.InfrastructureDomain
                } else {
                    m_log.Info("Overriding to the Constants.CDAonCDADomain")
                    m_DomainName = Constants.CDAonCDADomain
                }
            } else {
                m_DomainName = nullOrValue(jsonProps.VCenterInfo?.DomainName)
            }
            if(StringUtils.isEmpty(m_DomainName)) {
                m_DomainName = Constants.FallbackDomain
            }

            /*
            if(jsonProps.GEO.toLowerCase().contains("bea")) {
                m_PodGeo = Constants.POD_LOCATION.BEA
            } else if(jsonProps.GEO.toLowerCase().contains("mic")) {
                m_PodGeo = Constants.POD_LOCATION.MIC
            } else {
                m_PodGeo = null
            }
            */
        }

        try {
            m_PodType = Constants.POD_TYPE.getPodTypeEnum(nullOrValue(jsonProps.podType))
            loadMachinesBlob()
        } catch (Exception e) {
            m_PodType = Constants.POD_TYPE.UNKNOWN
        }

        if (m_requestCredentials) {
            int retry = 1
            while((null == credentialsMasterKey || null == credentialObjects) && retry <= 3) {
                try {
                    if(null == credentialsMasterKey) {
                        credentialsMasterKey = Credentials.getMasterKey(getThings(), getThatDomain(), "https://${getEportalUrl()}", getStuff())
                    }
                    if(null == credentialObjects) {
                        credentialObjects = Credentials.getCredentialBlob(getThings(), getThatDomain(), "https://${getEportalUrl()}", getStuff())
                    }
                } catch(Exception e) {
                    m_log.Warn("Falling back to HTTP for getting the blob")
                    m_log.Trace(e.message)
                    try {
                        if(null == credentialsMasterKey) {
                            credentialsMasterKey = Credentials.getMasterKey(getThings(), getThatDomain(), "http://${getEportalUrl()}", getStuff())
                        }
                        if(null == credentialObjects) {
                            credentialObjects = Credentials.getCredentialBlob(getThings(), getThatDomain(), "http://${getEportalUrl()}", getStuff())
                        }
                    } catch(Exception ex) {
                        m_log.Warn("Failed to get the blob attempt: ${retry}")
                        m_log.Trace(ex.message)
                        retry++
                        Thread.sleep(Constants.secondsToMilliseonds(30))
                    }
                }
            }
            if (null == credentialsMasterKey || null == credentialObjects) {
                m_log.Fatal(Constants.FATAL_MESSAGE.CREDENTIALS_FAILURE)
            }
        }
    }
    static String getOrbitMasterVm() {
        return machineInfos ? machineInfos.first().masterVM : null
    }
    static String getOrbitProductName(boolean isHotSpare = isHotSpareCreate()) {
        String orbitProductName = getUserParamItem(Constants.USERPARAM_KEYS.OrbitProduct)
        if(StringUtils.isEmpty(orbitProductName)) {
            if(isHotSpare) {
                orbitProductName = "HotSpare"
            } else {
                orbitProductName = "NoName"
            }
        }
        return orbitProductName
    }

    static String getOrbitNodeSuffix(boolean isHotSpare = isHotSpareCreate()) {
        SimpleDateFormat orbitNodeFormater = new SimpleDateFormat(Constants.OrbitNodeDateFormat)
        String productName = getOrbitProductName(isHotSpare)
        String suffix = null
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
            Date creation_date = sdf.parse(jsonProps.InitialCreateDate) // we should use the InitialCreateDate if it exists, so the name isn't dependant on the current date
            suffix = "${productName}-${orbitNodeFormater.format(creation_date)}"
        }
        catch (Exception ex) {
            m_log.Error("Unable to parse InitialCreateDate from pbj, orbit machine name being generated with todays date instead. InitialCreateDate: ${jsonProps.InitialCreateDate}")
            suffix = "${productName}-${orbitNodeFormater.format(new Date())}"
        }

        return suffix
    }

    static String getOrbitNodeName(String masterVm) {
        if (jsonProps.machines && jsonProps.machines.first().provisioning?.toString()?.equalsIgnoreCase("gcp")) {
            // GCP VM names are limited to 63 chars; masterVM and productName are stored as labels instead
            SimpleDateFormat orbitNodeFormater = new SimpleDateFormat(Constants.OrbitNodeDateFormat)
            String dateSuffix
            try {
                Date creation_date = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").parse(jsonProps.InitialCreateDate)
                dateSuffix = orbitNodeFormater.format(creation_date)
            } catch (Exception ex) {
                m_log.Error("Unable to parse InitialCreateDate from pbj, orbit GCP machine name being generated with todays date instead. InitialCreateDate: ${jsonProps.InitialCreateDate}")
                dateSuffix = orbitNodeFormater.format(new Date())
            }
            return "${getPodNumber()}-${getOrbitEnv()}-${dateSuffix}"
        }
        String orbitSuffix = getOrbitNodeSuffix(isHotSpareCreate())
        return "${getPodNumber()}-${getOrbitEnv()}-${masterVm}-${orbitSuffix}"
    }

    static void loadMachinesBlob() {
        boolean doEntireJsonRewrite = false
        // Ensure the machineInfos structure is empty
        machineInfos = new ArrayList<MachineInfo>()

        jsonProps.machines.each {
            MachineInfo one_machine = new MachineInfo((Object) it)
            if(one_machine instanceof MachineInfo && one_machine != null) {
                if(1 == one_machine.VMCount) {
                    machineInfos.add(one_machine)
                } else {
                    int countToAdd = one_machine.VMCount
                    one_machine.VMCount = 1
                    for(int x = 1; x <= countToAdd; x++) {
                        String formattedCount = Integer.toString(x, 36).padLeft(2, '0')
                        MachineInfo newMachine = one_machine.clone()
                        newMachine.name += formattedCount
                        machineInfos.add(newMachine)
                    }
                    doEntireJsonRewrite = true
                }
            } else {
                m_log.Error("Unable to add machineInfos: ${it.toString()}")
            }
        }

        if(doEntireJsonRewrite) {
            m_log.Info("Rewriting JSON since we've mucked with the machines list.")
            jsonProps.machines.clear()
            jsonProps.machines.addAll(machineInfos)

            writeJSONWithIPs(null)
        } else {
            m_log.Debug("No need to rewrite the JSON due to VMCount sizing, so do not.")
        }
    }

    private static void populateJobSecretToken(){
        try {
            jobSecretToken = Credentials.getJobSecretToken(getThings(), getThatDomain(), "https://${getEportalUrl()}", jobGuid, getStuff())
        } catch (Exception ignore) {
            m_log.Warn("Falling back to HTTP for getting the job secret token")
            jobSecretToken = Credentials.getJobSecretToken(getThings(), getThatDomain(), "http://${getEportalUrl()}", jobGuid, getStuff())
        }
    }
    static HashMap loadJSONfile(String filePath, String schemaFile = null) {
        File propFile = new File(filePath)
        if(!propFile.exists()) {
            throw new Exception("Properties file missing: ${propFile.getPath()}")
        }
        m_log.Info("Loading JSON file: ${propFile}")
        HashMap inboundProps = parseJsonFromFile(propFile)
        if(inboundProps == null) {
            throw new Exception("Unable to load ${propFile.absolutePath}.  This is likely due to a syntax error in json property file.")
        }
        if(!StringUtils.isEmpty(schemaFile)) {
            if(!m_skipJsonValidation && !validatePropsFile(filePath, schemaFile)) {
                throw new Exception("JSON file ${filePath} is not valid according to schema ${schemaFile}")
            }
        }

        return inboundProps
    }

    private static boolean validatePropsFile(String propsFilePath, String schemaFile) {
        boolean isValid = true
        String schemaFilePath

        try {
            def theJson = new JsonSlurper().parse(new File(propsFilePath))
            JsonBuilder jsonB = new JsonBuilder(theJson)

            if(null != nullOrValue(theJson.schemaVersion)) {
                schemaFilePath = joinPaths(schemaRoot, "v${theJson.schemaVersion}", schemaFile)
            } else {
                schemaFilePath = joinPaths(schemaRoot, "v1", schemaFile)
            }
            m_log.Info("Validating ${propsFilePath} against the schema ${schemaFilePath}")

            InputStream inputStream = new File(schemaFilePath).newInputStream()
            JSONObject rawSchema = new JSONObject(new JSONTokener(inputStream))
            Schema schema = SchemaLoader.load(rawSchema)

            //schema.Validate(new JSONObject("{\"hello\" : \"world\"}")); // throws a ValidationException if this object is invalid
            schema.validate(new JSONObject(jsonB.toPrettyString())) // throws a ValidationException if this object is invalid
        } catch(ValidationException e) {
            isValid = false
            ArrayList<ValidationException> exc = e.getCausingExceptions()
            if(exc.size() == 0) {
                m_log.Error(e.getMessage())
            } else {
                exc.each {
                    m_log.Error(it.getMessage())
                }
            }
            m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, "validatePropsFile")
        }

        return isValid
    }

    static String getAASDKInput(String itemKey) {
        if (null != jsonProps.AASDK_Input && itemKey in jsonProps.AASDK_Input) {
            return jsonProps.AASDK_Input[itemKey]
        } else {
            return null
        }
    }

    static String getUserParamItem(Constants.USERPARAM_KEYS itemKey){
        if(null != itemKey) {
            return getUserParamItem(itemKey.id)
        }
        return null
    }

    static String getUserParamItem(String itemKey){
        if(itemKey in userParams){
            return userParams.getAt(itemKey)
        } else {
            return null
        }
    }

    static String getAllUserParamItem(){
        return userParams
    }

    @Synchronized
    static updateJsonWithRealHostnames(ArrayList<Machine> machinesToUpdate) {
        m_log.Info("updateJsonWithRealHostnames()")
        HashMap<String, Tuple> incomingHashmap = new HashMap<String, Tuple>()
        machinesToUpdate.each {
            incomingHashmap[it.name.toLowerCase()] = it.name.toLowerCase()
            //m_log.Info("VM ${it.getName()} came back, or NRA is running... either way we don't care.")
            AResult checkHostname = it.execute("hostname", 60, true)
            m_log.Trace("checkHostname: ${checkHostname}")
            if(0 == checkHostname.exitCode) {
                incomingHashmap[it.name.toLowerCase()] = checkHostname.result.toString().trim()
            }
            it.resetFilesInterface()
        }

        m_log.Trace("incomingHashmap: ${incomingHashmap}")

        if(null != incomingHashmap) {
            m_log.Trace("IPs we will attempt to write to JSON: ${incomingHashmap}")
            jsonProps.machines.each {one_machine ->
                String oneNewName = incomingHashmap.get(one_machine.name.toLowerCase())
                if(!StringUtils.isEmpty(oneNewName)) {
                    one_machine.name = oneNewName
                }
            }
        }

        rewriteJsonToDisk()
    }

    @Synchronized
    static writeJSONWithIPs(HashMap<String, Tuple> incomingHashmap, boolean writeInvalidIp = false) {
        if(null != incomingHashmap) {
            m_log.Trace("IPs we will attempt to write to JSON: ${incomingHashmap}")
            jsonProps.machines.each {one_machine ->
                Tuple oneTuple = incomingHashmap.get(one_machine.name.toLowerCase())

                if(null != oneTuple) {
                    String ip = oneTuple.get(0)
                    String domainStr = getDomain()
                    String morId = null
                    int vcenterId = -1
                    String gcpZone = null
                    String name = null
                    String imageVersion = null
                    ArrayList<NetworkAdapter> networkAdapters = null
                    ArrayList<Integer> networks = null

                    if (oneTuple.size() >= 2) { domainStr = oneTuple.get(1) }
                    if (oneTuple.size() >= 3) { morId = oneTuple.get(2) }

                    // Logical handling for GCP vs vSphere names
                    if (oneTuple.size() >= 4) {
                        name = oneTuple.get(3)
                    }

                    if (oneTuple.size() >= 5) { imageVersion = oneTuple.get(4) }
                    if (oneTuple.size() >= 6) { networkAdapters = oneTuple.get(5) }
                    if (oneTuple.size() >= 7) { networks = oneTuple.get(6) }
                    if (oneTuple.size() >= 8) { vcenterId = oneTuple.get(7) }
                    if (oneTuple.size() >= 9) { gcpZone = oneTuple.get(8) }

                    // If we didn't get a valid IP (null), then don't set the JSON property.
                    // This prevents any ip: null entries in the resulting JSON file.
                    if (writeInvalidIp || !StringUtils.isEmpty(ip)) {
                        if (one_machine instanceof MachineInfo) {
                            one_machine.ipAddress = ip
                        } else {
                            one_machine.ip = ip
                        }
                    }

                    // Apply platform-specific names
                    if (!StringUtils.isEmpty(name)) {
                        one_machine.name = name.toLowerCase()
                    }
                    if (!StringUtils.isEmpty(name)) {
                        one_machine.vsphereName = name.toLowerCase() //TODO::Remove this after Orbit is done using it.
                    }

                    // Apply other attributes
                    if (!StringUtils.isEmpty(domainStr)) { one_machine.domain = domainStr }
                    if (!StringUtils.isEmpty(morId)) { one_machine.morId = morId }
                    if (vcenterId != -1) { one_machine.vCenterId = vcenterId }
                    if (!StringUtils.isEmpty(gcpZone)) { one_machine.gcp_zone = gcpZone }
                    if (!StringUtils.isEmpty(imageVersion)) { one_machine.imageVersion = imageVersion }

                    // Handling Network Adapters
                    if (!(networkAdapters == null)) {
                        one_machine.networkAdapters = new ArrayList<Object>()
                        networkAdapters.each {
                            Map<String, Object> netAdapter = new HashMap<String, Object>()
                            netAdapter.put("networkId", Integer.valueOf(it.getNetworkId()))
                            netAdapter.put("macAddress", it.getMacAddress())
                            netAdapter.put("ipv4Addresses", it.getIpv4Addresses())
                            netAdapter.put("ipv6Addresses", it.getIpv6Addresses())
                            netAdapter.put("staticIpv4Addresses", it.getStaticIpv4Addresses())
                            netAdapter.put("staticIpv6Addresses", it.getStaticIpv6Addresses())
                            one_machine.networkAdapters.add(netAdapter)
                        }
                    }
                    if (networks != null) { one_machine.networks = networks }
                }
            }
        }
        rewriteJsonToDisk()
    }

    static deleteMachineFromPBJ(Machine mach) {
        m_log.Info("Removing ${mach.getName()} from the PBJ")
        def machines = jsonProps.machines
        Iterator<HashMap<String, String>> iterator = machines.iterator()
        while (iterator.hasNext()) {
            HashMap<String, String> machineInfo = iterator.next()
            if(machineInfo.get("name").toUpperCase() == mach.getName().toUpperCase()) {
                iterator.remove()  // Remove safely using Iterator
            }
        }
    }

    private static void rewriteJsonToDisk() {
        SimpleDateFormat dateFormatter = new SimpleDateFormat(Constants.LogFileNameDateFormat)
        String suffix = dateFormatter.format(new Date())
        String targetFullFilename = joinPaths(projectRoot, getPropertiesFile() + "." + suffix)
        File targetFile = new File(targetFullFilename)
        if(targetFile.exists()) {
            targetFile.delete()
        }

        String originalFullFilename = joinPaths(projectRoot, getPropertiesFile())
        File sourceFile = new File(originalFullFilename)
        if(sourceFile.renameTo(targetFullFilename)) {
            JsonBuilder jsonB = new JsonBuilder(jsonProps)

            File outputFile = new File(originalFullFilename)
            if(outputFile.exists()) {
                outputFile.delete()
            }
            outputFile.withWriter('UTF-8') {writer ->
                writer.write(jsonB.toPrettyString())
            }

            loadJSONProps()
        } else {
            throw new Exception("Unable to rename ${originalFullFilename} to ${targetFullFilename}")
        }
    }

    private static void assignAllVips() {
        ArrayList assignedMasterVips = jsonProps.AssignedVIPs
        if(null == assignedMasterVips) {
            assignedMasterVips = new ArrayList<>()
        }

        m_log.Info("Skip VIP Assignments... since we're not a Cloud POD")
    }

    static ArrayList<MachineInfo> getMachineInfosByRole(Constants.ROLE_TYPE role) {
        ArrayList<MachineInfo> machineInfosToReturn =  new ArrayList<MachineInfo>()
        machineInfos.each {
            if(it.role == role) {
                machineInfosToReturn.add(it)
            }
        }
        return machineInfosToReturn
    }

    static MachineInfo getController() {
        return machineInfos.find {
            if(it.role == Constants.ROLE_TYPE.CONTROLLER) {
                return true
            }
        }
    }

    static String getFirstEpoHost() {
        String hostName = ""
        machineInfos.find {
            if(it.role == Constants.ROLE_TYPE.EPO) {
                hostName = it.name
                return true
            }
        }
        return hostName
    }

    static String getEpoVersion(String hostname = null) {
        String version = ""
        if( null == hostname ) {
            m_appLayerItems.find {
                if(it.name == "EPO") {
                    version = it.version
                    return true
                }
            }
        }
        else {
            String product_id = ""
            machineInfos.find {
                if (it.name == hostname) {
                    it.deploymentItems.find {
                        if(it.ArtifactId.contains("EPO")){
                            product_id = it.CDAProductId
                            return true
                        }

                    }
                    return true
                }
            }
            m_appLayerItems.find {
                if(it.cDAProductId.toString() == product_id) {
                    version = it.version
                    return true
                }
            }
        }

        return version
    }

    static String setArtifactDirectory(String value) {
        artifactDirectory = value
    }

    static boolean setMvisionPodInfo(Map mvisionPodInfo){
           m_mvisionPodInfo = mvisionPodInfo
    }

    static Map getMvisionPodInfo(){
        return m_mvisionPodInfo
    }

    static boolean setMvisionTenantInfo(Map mvisionTenantInfo){
        m_mvisionTenantInfo = mvisionTenantInfo
    }

    static LinkedHashMap<String, String> getMvisionTenantInfo(){
        return m_mvisionTenantInfo
    }

    static String getArtifactDirectory(boolean isLinux = false) {
        if(isLinux)
            return linuxArtifactFolder
        return artifactDirectory
    }

    static String getcdaIPAllocations(){
        return JsonOutput.toJson(jsonProps.cdaIPAllocations)
    }

    static String getMasterKey() {
        return "77777777-7777-7777-7777-777777777777"
    }

    static String getInfraVlanName() {
        // Find Red Infrastructure VLAN name
        String infraVlanName = null
        m_NetworksEx.values().each {
            if(it.Type == Constants.NETWORK_TYPE.RED_INFRA) {
                infraVlanName = it.Name
            }
        }
        return infraVlanName
    }

    static String getChildVCenter() {
        String childVCenter = null
        try {
            def virtualCenter = jsonProps.cdaResources.VirtualCenters.get(0)
            if(null != virtualCenter) {
                String infoFromJson = virtualCenter.VCenterInfo.VCenterHostname.toString()
                //m_log.Info("infoFromJson = ${infoFromJson}")
                if(StringUtils.isEmpty(infoFromJson)) {
                    return childVCenter
                }
                if(!infoFromJson.startsWith("http")) {
                    infoFromJson = "https://" + infoFromJson
                    //childVCenter = virtualCenter.VCenterInfo.VCenterHostname.toString().replace("http://", "")
                }
                childVCenter = new URL(infoFromJson).getHost()
            }
        } catch(Exception ex) {
            m_log.Warn("Failed to parse the child vcenter")
            m_log.Trace(ex.message)
        }
        return childVCenter
    }

    static ArrayList<String> getcdaPodNumbersList() {
        def cdaPodnums = jsonProps.cdaPodNumbers
        ArrayList<String> podNumbers = new ArrayList<String>()

        int min = ConvertStringToPodNum(cdaPodnums[0].MinPodNumber.toString())
        int max = ConvertStringToPodNum(cdaPodnums[0].MaxPodNumber.toString())

        for(int i = min; i <= max; i = IncrementPodNum(i, min, max)) {
            podNumbers.add(ConvertPodNumToString(i))
        }
        m_log.Info("POD list for clean up  ${podNumbers}")
        return podNumbers
    }

    private static int ConvertStringToPodNum(String PodNum)
    {
        int IntNum = (PodNum.getChars()[0] - '0'.getChars()[0]) << 12
        IntNum += (PodNum.getChars()[1] - '0'.getChars()[0]) << 6
        IntNum += (PodNum.getChars()[2] - '0'.getChars()[0])
        return IntNum

    }

    private static String ConvertPodNumToString(int IntNum)
    {
        char[] PodNum = new char[3]
        PodNum[0] = (char)(((IntNum & (63 << 12))>>12) + '0'.getChars()[0])
        PodNum[1] = (char)(((IntNum & (63 << 6))>>6) + '0'.getChars()[0])
        PodNum[2] = (char)((IntNum & 63) + '0'.getChars()[0])
        return new String(PodNum)
    }

    private static int IncrementPodNum(int IntNum, int MinNum, int MaxNum, boolean isGCP = false) {
        int FirstDigit = ((IntNum & (63 << 12))>>12) + '0'.getChars()[0]
        int SecondDigit = ((IntNum & (63 << 6))>>6) + '0'.getChars()[0]
        int ThirdDigit = (IntNum & 63) + '0'.getChars()[0]

        Tuple ret = IncrementDigit(ThirdDigit)
        ThirdDigit = (int)ret.get(1)
        if (ret.get(0))
        {
            ret = IncrementDigit(SecondDigit, !isGCP)
            SecondDigit = (int)ret.get(1)
            if (ret.get(0))
            {
                ret = IncrementDigit(FirstDigit, isGCP)
                FirstDigit = (int)ret.get(1)
            }
        }

        int NumAsInt = ((FirstDigit - '0'.getChars()[0]) << 12) + ((SecondDigit - '0'.getChars()[0]) << 6) + (ThirdDigit - '0'.getChars()[0])
        //if (NumAsInt > MaxNum)
        //    NumAsInt = MinNum
        return NumAsInt
    }

    static private Tuple IncrementDigit(int Value, boolean bAllowChars = true)
    {
        Value++
        if ('L' == Value || 'I' == Value || 'O' == Value)  //Some people can't tell the difference between 1:I:L and 0:O.
            Value++

        if (Value > '9' && Value < 'A')
        {
            if (bAllowChars)
            {
                Value = 'A'
                return new Tuple(false, Value)
            }
            else
            {
                Value = '0'
                return new Tuple(true, Value)
            }
        }
        if (Value > 'Z')
        {
            Value = '0'
            return new Tuple(true, Value)
        }
        return new Tuple(false, Value)
    }

    static String getcdaPodNumbers(){
        return JsonOutput.toJson(jsonProps.cdaPodNumbers)
    }

    static String getcdaGCPPodNumbers(){
        return JsonOutput.toJson(jsonProps.cdaGCPPodNumbers)
    }

    static String getCdaResourcesDomain() {
        if (jsonProps.cdaResources.VirtualCenters) {
            return jsonProps.cdaResources.VirtualCenters[0].VCenterInfo.DomainName
        }
        return null
    }

    static boolean isDirtyLabPod() {
        try {
            if(jsonProps.Redzone != null) {
                return true
            }
        } catch(Exception ex) {
            m_log.Error("Caught exception ${ex}, message: ${ex.message}")
        }
        return false
    }

    static boolean isRunningInDirtyLab() {
        try {
            if('inDirtyLab' in jsonProps) {
                return jsonProps.inDirtyLab as boolean
            }
        } catch(Exception ex) {
            m_log.Error("Caught exception ${ex}, message: ${ex.message}")
        }
        return false
    }


    static String cdaResources() {
        String jmsFqdn = ""
        ArrayList<MachineInfo> jms = getMachineInfosByRole(Constants.ROLE_TYPE.INTEROPJMS)
        if(jms.size() > 0) {
            jmsFqdn = jms.get(0).getName() + ".${getDomain()}"
        }
        def jsonResources = jsonProps.cdaResources
        jsonResources.ResultsURL = "http://${jmsFqdn}"
        jsonResources.InfrastructureVCenter = getVCenterHostname()
        jsonResources.CacheLocation = getCaasFQDNEx(jmsFqdn)

        // Update the DataStore MaxVMCount to reflect the value used in stage/prod (AUTOMATIOO-11680)
        if (jsonResources != null && jsonResources["VirtualCenters"] != null) {
            String rmUrl = jsonProps["resourceManager"]
            if (rmUrl == null || rmUrl.isEmpty()) {
                m_log.Fatal(Constants.FATAL_MESSAGE.APPLAYEREXCEPTION, "cdaResources", "resourceManager URL value is null or empty")
                return null
            }
            String dbConnStr = getDbConnectionString(rmUrl, credentialsMasterKey, credentialObjects)
            if (dbConnStr == null || dbConnStr.isEmpty()) {
                m_log.Fatal(Constants.FATAL_MESSAGE.APPLAYEREXCEPTION, "cdaResources", "DB connection string is null or empty. RM URL:${rmUrl}")
                return null
            }
            Map dbConn = parseDbConnectionString(dbConnStr)
            if (dbConn == null) {
                m_log.Fatal(Constants.FATAL_MESSAGE.APPLAYEREXCEPTION, "cdaResources", "Cannot parse DB connection string: '${dbConnStr}'")
                return null
            }

            List requiredDbConnVals = ["DataSource", "InitialCatalog", "UserID", "Password"]
            requiredDbConnVals.each {
                if (!dbConn.containsKey(it) || dbConn[it] == null || dbConn[it].toString().isEmpty()) {
                    m_log.Fatal(Constants.FATAL_MESSAGE.APPLAYEREXCEPTION, "cdaResources", "Required DB connection key '${it}' is null or empty. Connection string:'${dbConnStr}'")
                    return null
                }
            }

            jsonResources["VirtualCenters"].each { vc ->
                if (vc["TheDataStores"] != null) {
                    vc["TheDataStores"].each { ds ->
                        String dataStoreName = ds["DataStoreName"]
                        if (dataStoreName == null || dataStoreName.isEmpty()) {
                            m_log.Warn("cdaResources: DataStoreName is null or empty in Virtual Center, cannot update MaxVMCount value")
                            return
                        }
                        String sqlQuery = "SELECT MaxVMCount FROM [CDA].[RM].[DataStores] WHERE DataStoreName = '${dataStoreName}'"

                        Map res = Helper.dbQueryWithResults(m_log, sqlQuery, dbConn["DataSource"], dbConn["InitialCatalog"], dbConn["UserID"], dbConn["Password"], null)
                        if (res == null || res.isEmpty()) {
                            String msg = "cdaResources: MaxVMCount is null or empty when querying ${dbConn["DataSource"]} using db ${dbConn["InitialCatalog"]} " +
                                    "with user ${dbConn["UserID"]}, cannot update MaxVmCount value for DataStore ${dataStoreName}. SQL query:${sqlQuery}"
                            m_log.Fatal(Constants.FATAL_MESSAGE.APPLAYEREXCEPTION, "cdaResources", msg)
                        } else {
                            m_log.Info("cdaResources: SQL query result: ${res}")
                        }

                        String maxVMCount = res["1"]["MaxVMCount"] // SQL result is returned in a map of maps
                        if (maxVMCount?.isInteger()) {
                            ds["MaxVMCount"] = maxVMCount as Integer
                            m_log.Info("cdaResources: MaxVMCount set to ${maxVMCount} for DataStore ${dataStoreName}")
                        } else {
                            String msg = "cdaResources: MaxVMCount is not an integer when querying ${dbConn["DataSource"]} using db ${dbConn["InitialCatalog"]} " +
                                    "with user ${dbConn["UserID"]}, cannot update MaxVmCount value for DataStore ${dataStoreName}. SQL query:${sqlQuery} res:${res}"
                            m_log.Fatal(Constants.FATAL_MESSAGE.APPLAYEREXCEPTION, "cdaResources", msg)
                        }
                    }
                } else {
                    m_log.Warn("cdaResources: No DataStores found in cdaResources VirtualCenter so no MaxVmCounts to update")
                }
            }
        } else {
            m_log.Warn("cdaResources: No VirtualCenters found in cdaResources so no MaxVmCounts to update")
        }

        return JsonOutput.toJson(jsonResources)
    }

    static String getDbConnectionString(String url, String masterKey, String encrypted) {
        if(url?.toUpperCase()?.contains("CDAAPPSTAGE")) {
            return Credentials.getConnectionString("ro_stage", masterKey, encrypted)
        } else if(url?.toUpperCase()?.contains("CDAAPPPROD")) {
            return Credentials.getConnectionString("ro_prod", masterKey, encrypted)
        } else {
            return null
        }
    }

    static Map parseDbConnectionString(String str) {
        if (str == null || str.isEmpty()) {
            m_log.Warn("DB connection string is null or empty, cannot be parsed")
            return null
        }

        List<String> connStrList = str.tokenize(";")
        Map connMap = [:]
        connStrList.each {
            def item = it.tokenize("=")
            def key = item[0].replace(" ", "")
            connMap << [(key):item[1]]
        }
        return connMap
    }

    static int getVCenterId(String vcenterHostname) {
        def match = m_VCentersEx.find { id, obj ->
            // assume obj is a Map or a class with a VCenterHostname property
            def host = (obj instanceof Map)
                    ? obj.VCenterHostname
                    : obj.getVCenterHostname()
            host?.equalsIgnoreCase(vcenterHostname)
        }
        if (!match) {
            throw new IllegalArgumentException("No vCenter found for hostname: $vcenterHostname")
        }
        return match.key
    }

    static String getVCenterName(int id = -1) {
        if(id != -1) {
            if(m_VCentersEx.containsKey(id)){
                return m_VCentersEx.get(id).VCenterName.toString()
            } else {
                m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, id, "vCenterId not in m_VCentersEx")
            }
        }
        else if(schemaVersion > 1) {
            if(isRunningInDirtyLab()) {
                return jsonProps.Redzone.VCenterInfo.VCenterName.toString()
            }
            return jsonProps.VCenterInfo.VCenterName.toString()
        } else {
            return env.datacenterName.toString()
        }
        return null
    }

    static String getVCenterfqdn(int id = -1) {
        if(id != -1) {
            if(m_VCentersEx.containsKey(id)){
                return new URI(m_VCentersEx.get(id).VCenterHostname.toString()).getHost()
            } else {
                m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, id, "vCenterId not in m_VCentersEx")
            }
        }
        if(isRunningInDirtyLab()) {
            return new URI(jsonProps.Redzone.VCenterInfo.VCenterHostname.toString()).getHost()
        }
        return new URI(jsonProps.VCenterInfo.VCenterHostname.toString()).getHost()
    }

    static String getVCenterHostname(MachineInfo machineInfo = null) {
        // TODO: fix this when we add support for MIC self upgrade
        if(isCDAUpgrade() && m_logFileNameType == Constants.LOG_FILENAMES.PROVISIONPOD && null != getUserParamItem("VCenterFQDN")) {
            return getUserParamItem("VCenterFQDN").toString()
        }
        if (isStageOrProdUpgrade() && m_logFileNameType == Constants.LOG_FILENAMES.PROVISIONPOD) {
            if(machineInfo != null && machineInfo.role == Constants.ROLE_TYPE.CONTROLLER) {
                return jsonProps.VCenterInfo.VCenterHostname.toString()
            }
            return jsonProps.InfrastructureVCenter
        } else {
            if(machineInfo != null && machineInfo.vCenterId != -1) {
                if(m_VCentersEx.containsKey(machineInfo.vCenterId)){
                    return m_VCentersEx.get(machineInfo.vCenterId).VCenterHostname.toString()
                } else {
                    m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, machineInfo.vCenterId, "vCenterId not in m_VCentersEx")
                }
            }
            if(isRunningInDirtyLab()) {
                return jsonProps.Redzone.VCenterInfo.VCenterHostname.toString()
            }
            if(jsonProps.VCenterInfo != null) {
                return jsonProps.VCenterInfo.VCenterHostname.toString()
            }
            return null
        }
    }

    static Constants.POD_LOCATION getPodLocation() {
        return m_PodGeo
    }

    static String getClusterName(int id = 0) {
        if(id > 0) {
            if(id in m_ClustersEx.keySet()){
                return m_ClustersEx.get(id)?.Name
            } else {
                m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, id, "clusterId not in m_ClustersEx")
            }
        } else {
            int minId = Integer.MAX_VALUE
            m_ClustersEx.keys().each { key ->
                minId = Math.min(minId, key)
            }
            return getClusterName(minId)
        }
        m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, "getClusterName", "response not in m_ClustersEx")
        return null
    }

    static String getDatastoreName(int id = 0) {
        if(id > 0) {
            if(id in m_DatastoresEx.keySet()){
                return m_DatastoresEx.get(id)?.Name
            } else {
                m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, id, "datastoreId not in m_DatastoresEx")
            }
        } else {
            int minId = Integer.MAX_VALUE
            m_DatastoresEx.keys().each { key ->
                minId = Math.min(minId, key)
            }
            return getDatastoreName(minId)
        }
        m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, "getDatastoreName", "response not in m_DatastoresEx")
        return null
    }

    static String getNetworkName(int id = 0) {
        return getNetwork(id).Name
    }

    static Network getNetwork(String networkName) {
        Optional<Network> ret = m_NetworksEx.values().stream().filter({net ->
            net.Name.equalsIgnoreCase(networkName)
        }).findFirst()

        if(ret.isPresent()){
            return ret.get()
        }
        return null
    }

    static Network getNetworkByType(String networkName, Constants.NETWORK_TYPE networkType) {
        Optional<Network> ret = m_NetworksEx.values().stream().filter({net ->
            net.Name.equalsIgnoreCase(networkName) && net.Type == networkType
        }).findFirst()

        if(ret.isPresent()){
            return ret.get()
        }
        return null
    }

    static Network getNetwork(int id = 0) {
        if(id > 0) {
            if(id in m_NetworksEx.keySet()) {
                return m_NetworksEx.get(id)
            } else {
                m_log.Warn("networkId \"${id}\" not in m_NetworksEx")
            }
        } else {
            int minId = Integer.MAX_VALUE
            m_NetworksEx.keys().each { key ->
                minId = Math.min(minId, key)
            }
            return getNetwork(minId)
        }
        return [:]
    }

    static Network getFirstAutomationNetwork() {
        Optional<Network> ret = m_NetworksEx.values().stream().filter({net ->
            net.Automation
        }).findFirst()

        if(ret.isPresent()){
            return ret.get()
        }
        return null
    }

    static HashMap getClustersEx() {
        return m_ClustersEx
    }

    static HashMap getDatastoresEx() {
        return m_DatastoresEx
    }

    static HashMap getNetworksEx() {
        return m_NetworksEx
    }

    static ArrayList getAssignedVIPs() {
        if(null != jsonProps.AssignedVIPs)
            return jsonProps.AssignedVIPs
        return new ArrayList<>()
    }

    static Map<String, String> getDNSVipPair(Constants.DNS_NAME theDnsWeWant) {
        Map<String, String> dnsVipPair = [:]
        getAssignedVIPs().each {
            if(theDnsWeWant.toString() == it['DNS_ID'].toString()) {
                String ipToUse = it['IP'].toString()
                if('IP_FOR_LB' in it) {
                    ipToUse = it['IP_FOR_LB']
                }
                dnsVipPair.put(ipToUse, it['DNS'].toString() + "." + getDomain())
            }
        }
        return dnsVipPair
    }

    static ArrayList<String> getDNSList(Constants.IPSTACK ipStack = Constants.IPSTACK.UNKNOWN) {
        ArrayList<String> dnsList = new ArrayList<>(m_DnsList)
        ArrayList<MachineInfo> adMachines = getMachineInfosByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)
        if(adMachines.size() > 0) {
            adMachines.each { theMach ->
                if(!StringUtils.isEmpty(theMach.ipAddress) && !m_DnsList.contains(theMach.ipAddress)) {
                    m_DnsList.add(0, theMach.ipAddress)
                }
            }
            return m_DnsList
        }
        if(ipStack == Constants.IPSTACK.UNKNOWN || ipStack == Constants.IPSTACK.DUAL_STACK) {
            return dnsList
        } else if (ipStack == Constants.IPSTACK.IPv4) {
            for (String dnsIPAddr : m_DnsList) {
                if(!InetAddressUtils.isIPv4Address(dnsIPAddr)) {
                    dnsList.remove(dnsIPAddr)
                }
            }
            return  dnsList
        } else if (ipStack == Constants.IPSTACK.IPv6) {
            for (String dnsIPAddr : m_DnsList) {
                if(!InetAddressUtils.isIPv6Address(dnsIPAddr)) {
                    dnsList.remove(dnsIPAddr)
                }
            }
            return  dnsList
        }
        return m_DnsList
    }

    static ArrayList<String> getGlobalDirectorInfo() {
        ArrayList<String> GDInfo = new ArrayList<String>()
        if(schemaVersion > 1) {
            GDInfo.add(jsonProps.VCenterInfo.GlobalDirector.toString())
        } else {
            jsonProps.VCenterInfo.GlobalDirector.each {
                GDInfo.add(it.toString())
            }
        }
        return GDInfo
    }

    static String getNRAPort() {
        return "9092"
    }

    static boolean isMvisionEPO_AWS() {
        return getPodType().isMvision_epo()
    }

    static boolean isOnPrem() {
        return !isMvisionEPO_AWS()
    }

    static boolean getAllowPerMachineOverride() {
        return Boolean.parseBoolean(jsonProps.allowPerMachineOverride.toString())
    }

    private static String nullOrValue(Object theVal) {
        if(null == theVal) {
            return null
        }
        if("" == theVal.toString()) {
            return null
        }
        if(theVal instanceof Map) {
            return theVal.isEmpty() ? null : theVal.toString()
        }
        return theVal.toString()
    }

    static String getAASDKInstallerDir() {
        if(schemaVersion < 2) {
            return "C:\\Interop"
        } else {
            if (null == aasdkInstallerDirectory) {
                return getAutomationDir()
            } else {
                return aasdkInstallerDirectory
            }
        }
    }

    static String getLeasePodFilePath() {
        return getAutomationDir() + "/LEASEPOD"
    }

    static String getAutomationDir() {
        return getAutomationDirEx(null)
    }

    static String getAutomationDirNps(Constants.OSTYPE osType= null) {
        if(osType == null) {
            if(SystemUtils.IS_OS_LINUX) {
                osType = Constants.OSTYPE.LINUX
            } else {
                osType = Constants.OSTYPE.WINDOWS
            }
        }
        return Helper.joinPathsEx(osType, getAutomationDirEx(osType), "NodeProv")
    }

    static String getAutomationDirEx(Constants.OSTYPE osType = null) {
        if(osType == null) {
            if(SystemUtils.IS_OS_LINUX) {
                osType = Constants.OSTYPE.LINUX
            }
        }
        
        if(osType == null || Constants.OSTYPE.WINDOWS == osType)
            return automationDirectory
        return automationDirectoryLinux
    }

    static String getProjectWorkspace(boolean isLinux) {
        Constants.OSTYPE osType = Constants.OSTYPE.WINDOWS
        if(isLinux)
            osType = Constants.OSTYPE.LINUX
        return Helper.joinPathsEx(osType, getAutomationDirNps(osType), "workspace")
    }

    static String getLogDirectory() {
        return m_log.getLogDirectory()
    }

    static int getAasdkPort() {
        return Integer.parseInt(nullOrValue(jsonProps.aasdkPort))
    }

    static String getResultsURL() {
        return nullOrValue(jsonProps.resultsUrl)
    }

    static String getPackageVersionFromArtifactVersion(String artifactVersion){
        if(artifactVersion.count(".")>=4){
            def list =  artifactVersion.tokenize(".")
            m_log.Info("New artifact version ${artifactVersion} and list is ${list}")
            return list[0]+ "." +  list[1]+ "." + list[2] + "." + list[3]
        } else {
            m_log.Warn("Given artifact version ${artifactVersion} does not have 4 parts")
            return artifactVersion
        }
    }

    static String getBStarFQDN() {
        String bStarFQDN
        // UserParam > Constants.StageBStarFQDN (for Stage and CDA on CDA Upgrade, CDA on CDA pods) > PBJ (appLayerCacheLocation) > Constants.ProdBStarFQDN
        if(getUserParamItem("BStarFQDN") != null) {
            bStarFQDN = getUserParamItem("BStarFQDN").toString()
        } else if(isStageUpgrade() || isCDAUpgrade() || getPodType() == Constants.POD_TYPE.CDA_ON_CDA) {
            return Constants.StageBStarFQDN
        } else if(isProdUpgrade() && getJmsHost().toUpperCase().contains("CDAAPPPROD001")) {
            return Constants.ProdBStarFQDN
        } else if (null != nullOrValue(jsonProps.BAXPath)) {
            bStarFQDN = new URI(nullOrValue(jsonProps.BAXPath)).getHost()
        } else {
            bStarFQDN = Constants.ProdBStarFQDN
        }

        return bStarFQDN
    }

    static String getBStarHostname() {
        String bStarFQDN = getBStarFQDN()
        return bStarFQDN.split("\\.")[0]
    }

    static String getOrbitEnv() {
        String toRet = "DEV"
        if(getUserParamItem("ORBIT_ENV") != null) {
            toRet = getUserParamItem("ORBIT_ENV").toString()
            if(toRet != "TEST" && toRet != "DEV" && toRet != "STAGE" && toRet != "PROD") {
                toRet = "DEV"
            }
        } else {
            String rmUrl = getResourceManagerUrl()
            if(!StringUtils.isEmpty(rmUrl)) {
                rmUrl = rmUrl.toLowerCase()
            }
            if(rmUrl.contains("stage")) {
                toRet = "STAGE"
            } else if(rmUrl.contains("prod")) {
                toRet = "PROD"
            }
        }
        return toRet
    }

    static String getJqmFqdn() {
        if(!StringUtils.isEmpty(m_jqmFqdn)) {
            return m_jqmFqdn
        } else {
            throw new Exception("JQM FQDN is null/has not been set")
        }
    }

    static String getResourceManagerUrl() {
        return "http://" + getJqmFqdn() + ":9096/RM/v1.0/"
    }

    static String getEportalUrl() {
        URI uri = new URI(getResourceManagerUrl())
        return uri.getHost()
    }

    // FIXME: PAD: Get rid of this?
    static String calculateJmsHostForInfrastructure() {
        String jmsHost
        if (null != getEnvFQDN()) {
            jmsHost = getEnvFQDN()
            m_log.Debug("calculateJmsHostForInfrastructure: EnvFQDN exists, returning jmsHost ${jmsHost}")
            return jmsHost
        }
        URI uri = new URI(getResourceManagerUrl())
        jmsHost = uri.getHost()
        m_log.Debug("calculateJmsHostForInfrastructure: Returning jmsHost ${jmsHost}")
        return jmsHost
    }

    // FIXME: PAD: Get rid of this (or, at the very least, return different values based on isCDAUpgrade(), isStageUpgrade(), isProdUpgrade().
    static String getJmsHost() {
        String jmsHost
        if (isStageOrProdUpgrade()) {
            jmsHost = getJmsHostForUpgrade()
            m_log.Debug("getJmsHostForUpgrade(): Returning jmsHost ${jmsHost}")
            return jmsHost
        }
        // TODO: FIXME: PAD: Any way we could tweak this, to make it common for CDA_UPGRADE and CDA on CDA?
        MachineInfo info = machineInfos.find {it.role == Constants.ROLE_TYPE.INTEROPJMS}
        if(null == info) {
            jmsHost = calculateJmsHostForInfrastructure()
        } else {
            if (info.name.toLowerCase().contains("prod") || info.name.toLowerCase().contains("stage")) {
                jmsHost = calculateJmsHostForInfrastructure()
            } else {
                jmsHost = "${info.name}.${Constants.CDAonCDADomain}"
            }
        }
        m_log.Debug("getJmsHost(): Returning jmsHost ${jmsHost}")
        return jmsHost
    }

    static String getJmsHostForUpgrade() {
        if (isProdUpgrade()) {
            return "${Constants.PRODJMSHostName}.${Constants.InfrastructureDomain}"
        } else if (isStageUpgrade()) {
            return "${Constants.STAGEJMSHostName}.${Constants.InfrastructureDomain}"
        }
    }

    static String getReaperHostName(Integer reaperInstance, String jmsHost, String podNumber = null) {
        if (jmsHost.toUpperCase().contains("PROD001")) {
            return "${Constants.PRODREAPERHostName}${"${reaperInstance}".padLeft(3, "0")}"
        } else if (jmsHost.toUpperCase().contains("STAGE")) {
            return "${Constants.STAGEREAPERHostName}${"${reaperInstance}".padLeft(3, "0")}"
        } else {
            if (reaperInstance > 1) {
                return "${podNumber}${Constants.CDAREAPERHostName}${"${reaperInstance}".padLeft(3, "0")}"
            } else {
                return "${podNumber}${Constants.CDAREAPERHostName}"
            }
        }
    }

    static String getJmaHostName(Integer jmaInstance, String jmsHost, String podNumber = null) {
        if (jmsHost.toUpperCase().contains("PROD001")) {
            return "${Constants.PRODJMAHostName}${"${jmaInstance}".padLeft(3, "0")}"
        } else if (jmsHost.toUpperCase().contains("STAGE")) {
            return "${Constants.STAGEJMAHostName}${"${jmaInstance}".padLeft(3, "0")}"
        } else {
            if (jmaInstance > 1) {
                return "${podNumber}${Constants.CDAJMAHostName}${"${jmaInstance}".padLeft(3, "0")}"
            } else {
                return "${podNumber}${Constants.CDAJMAHostName}"
            }
        }
    }

    static String getCaasFQDN(String jmsHost) {
        if (jmsHost.toUpperCase().contains("STAGE") || jmsHost.toUpperCase().contains("cdajms")) {
            return Constants.StageCacheFQDN
        }
        return Constants.ProdCacheFQDN
    }

    static String getCaasFQDNEx(String jmsHost, IPSTACK ipProtocal = IPSTACK.IPv4) {
        String hostUpper = jmsHost.toUpperCase()
        String ipAddress = ""
        // 1. Identify the Environment Group
        if (hostUpper.contains("CDAAPPSTAGE3")) {
            // Handles cdajmastage31 through cdajmastage35
            ipAddress = (ipProtocal == IPSTACK.IPv6) ? Constants.Stage3CacheFQDNIPv6 : Constants.Stage3CacheFQDN
        }
        else if (jmsHost.toUpperCase().contains("STAGE") || jmsHost.toUpperCase().contains("CDAJMS")) {
            ipAddress = (ipProtocal == IPSTACK.IPv6) ? Constants.StageCacheFQDNIPv6 : Constants.StageCacheFQDN
        }
        else {
            // Default to Production
            ipAddress = (ipProtocal == IPSTACK.IPv6) ? Constants.ProdCacheFQDNIPv6 : Constants.ProdCacheFQDN
        }

        return "\\\\" + ipAddress + "\\CDA-Artifacts"
    }

    static String getCaasHostname(String jmsHost) {
        if (jmsHost.toUpperCase().contains("PROD001")) {
            return Constants.ProdCacheHostname
        } else if (jmsHost.toUpperCase().contains("STAGE")) {
            return Constants.StageCacheHostname
        }
    }

    static Integer numberOfReapersForInfrastructure() {
        if (StringUtils.isNotEmpty(getUserParamItem("ReapersForEnvironment")) && getUserParamItem("ReapersForEnvironment").isNumber()) {
            return getUserParamItem("ReapersForEnvironment").toInteger()
        } else if (isStageOrProdUpgrade()) {
            return Constants.REAPERsPerEnvironment
        } else {
            return Constants.REAPERsPerCDAonCDAEnvironment
        }
    }

    static Integer numberOfJmasForInfrastructure() {
        if (StringUtils.isNotEmpty(getUserParamItem("JMAsForEnvironment")) && getUserParamItem("JMAsForEnvironment").isNumber()) {
            return getUserParamItem("JMAsForEnvironment").toInteger()
        } else if (isStageOrProdUpgrade()) {
            return Constants.JMAsPerEnvironment
        } else {
            return Constants.JMAsPerCDAonCDAEnvironment
        }
    }

    static String getFramePackageLocation(String branch){
        return "C:\\Program Files (x86)\\Trellix\\ePolicy Orchestrator\\DB\\Software\\${branch}\\EPOAGENT3000\\Install\\0409"
    }

    static String getFramePackageLocationMcAfee(String branch){
        return "C:\\Program Files (x86)\\McAfee\\ePolicy Orchestrator\\DB\\Software\\${branch}\\EPOAGENT3000\\Install\\0409"
    }

    static String getJobGuid() {
        return nullOrValue(jsonProps.jobGuid)
    }

    static ArrayList<String> getTestWrapper() {
        String wrapperStr = jsonProps.ExecuteCommand
        List<String> wrappers = new ArrayList<>()
        if(wrapperStr != null && wrapperStr.length() > 0) {
            wrappers = wrapperStr.replaceAll("\\s+", "").split(',')
        }
        return wrappers
    }

    static getWrapperParameters() {
        return userParams
    }

    static String getWrapperBranch() {
        return nullOrValue(getUserParamItem("TestWrapperBranch"))
    }

    static String getWrapperURL() {
        return nullOrValue(jsonProps.wrapperURL)
    }

    static String getWrapperLogDirectory() {
        return "C:/Automation/Logs/Wrappers"
    }

    static String getTriggeredBLSIDs() {
        return nullOrValue(jsonProps.triggeredBLSIDs)
    }

    static String getAutomationType() {
        return nullOrValue(jsonProps.automationType)
    }

    static Boolean getEnableApiAuth(){
        if(jsonProps.enableApiAuth == null){
            return false
        }
        return jsonProps.enableApiAuth.toBoolean()
    }

    static String getDomain() {
        return m_DomainName
    }

    // TODO: FedRamp: Find usages of this too.
    static String getDomainShortname(String dom = getDomain()) {
        if(null != dom) {
            return dom.tokenize(".")[0]
        }
        return null
    }

    static String getMasterTemplateFolder() {
        return nullOrValue(jsonProps.masterTemplateFolder)
    }

    static String getMasterTemplatePrefix() {
        return nullOrValue(jsonProps.masterTemplatePrefix)
    }

    static String getConfigNumber() {
        return nullOrValue(jsonProps.ePortalConfigID)
    }

    static String getPodNumber(boolean allowCDAOverride = true) {
        String val
        if (isEnvUpgrade() && allowCDAOverride) {
            if (getJmsHost().toUpperCase().contains("CDAAPPSTAGE")) {
                val = "Stage"
            } else if(getJmsHost().toUpperCase().contains("CDAAPPPROD001")) {
                val = "Prod"
            } else {
                //CDA on CDA
                val = getJmsHost().substring(0,3)
            }
        } else {
            val = nullOrValue(jsonProps.podNumber)
            if(null != val)
                val = val.toUpperCase()
        }
        return val
    }

    static String getPortalUserEmail() {
        String email = "Undefined"
        if (null != jsonProps.portalUser && "email" in jsonProps.portalUser) {
            email = jsonProps.portalUser["email"]
        }
        return email
    }

    static int getPortalUserCostCenter() {
        int costCenter = 0
        if (null != jsonProps.portalUser && "Cost_Center" in jsonProps.portalUser) {
            costCenter = jsonProps.portalUser["Cost_Center"]
        }
        return costCenter
    }

    static int getPortalUserWwid() {
        int wwid = 0
        if (null != jsonProps.portalUser && "wwid" in jsonProps.portalUser) {
            wwid = jsonProps.portalUser["wwid"]
        }
        return wwid
    }

    static String getPortalUserBusinessGroup() {
        String businessGroup = "Undefined"
        if (null != jsonProps.portalUser && "Business_Group" in jsonProps.portalUser) {
            businessGroup = jsonProps.portalUser["Business_Group"]
        }
        return businessGroup
    }

    static String getPortalUserBusinessUnit() {
        String businessUnit = "Undefined"
        if (null != jsonProps.portalUser && "Business_Unit" in jsonProps.portalUser) {
            businessUnit = jsonProps.portalUser["Business_Unit"]
        }
        return businessUnit
    }

    static PROVISION_TYPE getCtrlLocation() {
        MachineInfo ctrlMachInfo = getController()
        if(null == ctrlMachInfo) {
            return PROVISION_TYPE.GCP
        }
        return ctrlMachInfo.getProvisioning()
    }

    static boolean getPodRebuilt() {
        if(jsonProps.preBuilt == null)
            return false
        return jsonProps.preBuilt
    }

    static String getPodReuseSnapShotName() {
        if(jsonProps.snapshotName == null)
            return null
        return jsonProps.snapshotName
    }

    static String getRevertToSnapshotName() {
        if(jsonProps.revertToSnapshot == null)
            return null
        return jsonProps.revertToSnapshot
    }

    static boolean getStorePod() {
        if(jsonProps.storePod == null)
            return false
        return jsonProps.storePod
    }

    static boolean getPodReuseEnabled() {
        if(jsonProps.podReuseEnabled == null)
            return false
        return jsonProps.podReuseEnabled
    }

    static boolean getPerfectPodRequested() {
        if(m_perfectPodRequested == null)
            return true
        return m_perfectPodRequested
    }

    static String getPodParentFolder() {
        String folderPrefix = "OPP"
        return "${folderPrefix}-${getPodNumber()}"
    }

    static String getDxlBrokerPort() {
        return "8883"
    }

    static int getNumberOfTenants() {
        if(jsonProps.numberOfTenants) {
            return Integer.parseInt(jsonProps.numberOfTenants.toString())
        }
        return 1

    }

  /*  static String getWebSaasUrl() {
        String val = nullOrValue(jsonProps.websaasUrl)
        return val
    }*/

    static String getRuleName() {
        return "mcst" + getPodNumber()
    }

    static String getePOLicense() {
        return nullOrValue(jsonProps.ePOLicense)
    }

    static String getNoProxyList() {
        String toRet
        if(!StringUtils.isEmpty(nullOrValue(getAASDKInput('MWG_NoProxy')))) {
            toRet = Credentials.decodeStuff(nullOrValue(getAASDKInput('MWG_NoProxy'))).toString()
        } else if(!StringUtils.isEmpty(jsonProps.proxyNoProxy)) {
            toRet = jsonProps.proxyNoProxy.toString()
        } else {
            toRet = Constants.FallbackNoProxy
        }

        // Append domain at the end if it's not included already.
        if(!StringUtils.isEmpty(toRet) && !toRet.toLowerCase().contains(getDomain().toLowerCase())) {
            if(!toRet.endsWith(",")) {
                toRet += ","
            }
            toRet += "." + getDomain()
        }
        return toRet
    }

    static String getInternalProxy() {
        if(!StringUtils.isEmpty(nullOrValue(getAASDKInput('MWG_Proxy'))))
            Credentials.decodeStuff(nullOrValue(getAASDKInput('MWG_Proxy'))).toString()
        else if(!StringUtils.isEmpty(jsonProps.proxyHost))
            return jsonProps.proxyHost.toString()
        else
            return "us-lvs-essmwg1.${getCorpzoneDomain()}"
    }

    static int getInternalProxyPort() {
        if(!StringUtils.isEmpty(nullOrValue(getAASDKInput('MWG_Port'))))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('MWG_Port'))).toInteger()
        else if(!StringUtils.isEmpty(jsonProps.proxyPort)) {
            try {
                return jsonProps.proxyPort.toString().toInteger()
            } catch (Exception ignore) {
                return 9090
            }
        }
        else
            return 9090
    }

    static String getEDRCloudBridgeUsername() {
        if (null != nullOrValue(getAASDKInput('EDR_CloudBridge_Username')))
            return Credentials.decodeStuff(getAASDKInput('EDR_CloudBridge_Username')).toString()
        else
            return null
    }

    static String getEDRCloudBridgePassword() {
        if (null != nullOrValue(getAASDKInput('EDR_CloudBridge_Password')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('EDR_CloudBridge_Password'))).toString()
        else
            return null
    }

    static String getDxlDatabusCloudUrl() {
        if (null != nullOrValue(getAASDKInput('DXL_Databus_Cloud_Url')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('DXL_Databus_Cloud_Url'))).toString()
        else
            return null
    }

    static String getCloudbridgeNewIAMUrl() {
        if (null != nullOrValue(getAASDKInput('CloudbridgeNewIAMUrl')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('CloudbridgeNewIAMUrl'))).toString()
        else
            return null
    }

    static String getCloudbridgeNewIRSUrl() {
        if (null != nullOrValue(getAASDKInput('CloudbridgeNewIRSUrl')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('CloudbridgeNewIRSUrl'))).toString()
        else
            return null
    }

    static String getCloudbridgeNewUAMUrl() {
        if (null != nullOrValue(getAASDKInput('CloudbridgeNewUAMUrl')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('CloudbridgeNewUAMUrl'))).toString()
        else
            return null
    }

    static String getCloudbridgeNewIAMCID() {
        if (null != nullOrValue(getAASDKInput('CloudbridgeNewIAMCID')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('CloudbridgeNewIAMCID'))).toString()
        else
            return null
    }

    static String getCloudbridgenewMVISIONSSOIssuer() {
        if (null != nullOrValue(getAASDKInput('CloudbridgenewMVISIONSSOIssuer')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('CloudbridgenewMVISIONSSOIssuer'))).toString()
        else
            return null
    }

    static String getCloudbridgenewMVISIONSSOSignInURL() {
        if (null != nullOrValue(getAASDKInput('CloudbridgenewMVISIONSSOSignInURL')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('CloudbridgenewMVISIONSSOSignInURL'))).toString()
        else
            return null
    }

    static String getCloudbridgenewTPSURL() {
        if (null != nullOrValue(getAASDKInput('CloudbridgenewTPSURL')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('CloudbridgenewTPSURL'))).toString()
        else
            return null
    }

    static boolean getNRACheckAfterProductDeploy() {
        if(null != nullOrValue(getAASDKInput('NRACheckAfterProductDeploy')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('NRACheckAfterProductDeploy'))).toBoolean()
        else
            return false
    }

    static int getNRACheckTimeoutInMins() {
        if(null != nullOrValue(getAASDKInput('NRACheckTimeoutInMins')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('NRACheckTimeoutInMins'))).toInteger()
        else
            return 60 //defaults to 1 hour if this CDA Default key does not exist
    }

    static boolean postNRACheckFailuresToTeams() {
        if(null != nullOrValue(getAASDKInput('PostNRACheckFailuresToTeams')))
            return Credentials.decodeStuff(nullOrValue(getAASDKInput('PostNRACheckFailuresToTeams'))).toBoolean()
        else
            return false
    }

    static Boolean EnableCloudbridgeTenantLinking() {
        return getUserParamItem("EDR_ENABLE")?.equalsIgnoreCase("true") ?: false
    }

    static String getMvisionPodName() {
        return "aa"+ getPodNumber().toLowerCase()
    }

    static boolean useAwsMvEpoawsctl() {
        return getUserParamItem("aws_use_mvepoawsctl")?.equalsIgnoreCase("true") ?: false
    }

    static int getMvisionPodPartition() {
        if (useAwsMvEpoawsctl()) {
            return 1
        } else {
            //#TODO: Zero at the end is paritition name, when partition names are configurable, this should use that info
            return 0
        }
    }

    static String createMvisionTenantUserName(){

        String randomString = UUID.randomUUID().toString()
        randomString = randomString.substring(0, Math.min(randomString.length(), 5))
        m_log.Debug("randomString length is " + randomString.length())
        String tenantName = getMvisionPodName().toLowerCase() + randomString
        return "${tenantName}@npe-test.com"
    }

    static String createMvisionEPOUrl() {
        //https://ui-aa0eh0.dev.mvision.mcafee.com
        //#TODO: Zero at the end is paritition name, when partition names are configurable, this should use that info
        return "https://ui-${getMvisionPodName()}${getMvisionPodPartition()}.dev.manage.trellix.com"
    }

    static String createMvisiontenantUserPassword() {
        String randomString =  UUID.randomUUID().toString()
        randomString = randomString.substring(0,Math.min(randomString.length(),5))
        String tenantPassword = "12ASbv@" + randomString
        m_log.Info("tenantPassword: ${tenantPassword}")
        return tenantPassword
    }

    static String getPodPrefix() {
        return getPodNumber()
    }

    static Constants.POD_TYPE getPodType() {
        return m_PodType
    }

    static String getBaseImageFolderOverride() {
        return m_baseImageFolderOverride
    }

    // TODO: FedRamp: Find usages of this... and make sure we return the *new* domain creds.
    private static Credential getCredentialObject(String credential, String domainToUse) {
        // If domainToUse is null we assume the global domain
        domainToUse = domainToUse ?: getDomain()
        Credential toReturn
        // We can't ask for 'domain' directly... we really want the 'domain' described in the properties.json file.
        if(credential.toLowerCase() == "domain") {
            if(domainToUse.toLowerCase() == Constants.EdeDomain.toLowerCase()) {
                toReturn = Credentials.getDecryptedDomainCredential(Constants.EdeDomain.toLowerCase(), credentialsMasterKey, credentialObjects)
            } else if(getDomain().toLowerCase() == Constants.InfrastructureDomain.toLowerCase()) {
                toReturn = Credentials.getDecryptedDomainCredential(Constants.CDAonCDADomain.toLowerCase(), credentialsMasterKey, credentialObjects)
            } else if(getDomain().toLowerCase() == domainToUse.toLowerCase()) {
                toReturn = Credentials.getDecryptedDomainCredential(getDomain().toLowerCase(), credentialsMasterKey, credentialObjects)
            } else {
                m_log.Trace("We asked for creds ${domainToUse} so return AD creds instead")
                toReturn = getCredentialsForActiveDirectory()
            }
        } else if (credential.toLowerCase() == "activedirectory") {
            toReturn = getCredentialsForActiveDirectory()
        } else {
            toReturn = Credentials.getDecryptedCredential(credential, credentialsMasterKey, credentialObjects)
        }
        if(null == toReturn) {
            m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, "Unable to locate credentials for ${credential} in the properties file.")
        }
        return toReturn
    }

    static ArrayList<Credential> getCredentialsFamily(CREDENTIAL_TYPE credential_type) {

        String FAMILY_SUFFIX = "_FAMILY"
        HashMap famObj = Credentials.getDecryptedItem(credential_type.id + FAMILY_SUFFIX, credentialsMasterKey, credentialObjects)
        if (null != famObj) {
            ArrayList<Credential> toReturn = new ArrayList<Credential>()

            for(Map.Entry<String, HashMap> entry : famObj.entrySet()) { //stack overflow claims this'll be a foreach of the KVPs in famObj.
                HashMap famCred = entry.getValue()
                Credential cred = new Credential(famCred)
                if (null != famCred.description) {
                    cred.description = famCred.description
                }
                toReturn.add(cred)
            }
            return toReturn
        }
        return null
    }

    static ArrayList<AppLayerItem> getAppLayerItems() {
        if(m_appLayerItems.isEmpty()) {
            loadAppLayerItems()
        }
        return new ArrayList<AppLayerItem>(m_appLayerItems)
    }

    private static ArrayList<AppLayerItem> translateApplayerItem(def appLayerItem) {
        ArrayList<AppLayerItem> appLayerItems = new ArrayList<AppLayerItem>()
        if(appLayerItem.ResolvedBAS.BAS.Applications != null) {
            // Add based on install order
            appLayerItem.ResolvedBAS.BAS.Applications.sort { a, b ->
                // Compare by InternalOrder
                a.InternalOrder <=> b.InternalOrder
            }
            appLayerItem.ResolvedBAS.BAS.Applications.each {
                m_log.Info("Adding Application to the list of items to deploy: ${it}")
                appLayerItems.add(new ApplicationItem(appLayerItem, it))
            }
        }
        appLayerItems.addAll(detectAppServerItems(appLayerItems))
        if(appLayerItem.ResolvedBAS.BAS.Extensions != null) {
            // Add based on install order
            appLayerItem.ResolvedBAS.BAS.Extensions.sort { a, b ->
                // Compare by InternalOrder
                a.InternalOrder <=> b.InternalOrder
            }
            appLayerItem.ResolvedBAS.BAS.Extensions.each {
                m_log.Info("Adding ePO extension to the list of items to deploy: ${it}")
                appLayerItems.add(new ExtensionItem(appLayerItem, it))
            }
        }
        if(appLayerItem.ResolvedBAS.BAS.Packages != null) {
            // Add based on install order
            appLayerItem.ResolvedBAS.BAS.Packages.sort { a, b ->
                // Compare by InternalOrder
                a.InternalOrder <=> b.InternalOrder
            }
            appLayerItem.ResolvedBAS.BAS.Packages.each {
                m_log.Info("Adding ePO package to the list of items to deploy: ${it}")
                appLayerItems.add(new PackageItem(appLayerItem, it))
            }
        }
        return appLayerItems
    }

    static ArrayList<AppLayerItem> detectAppServerItems(ArrayList<AppLayerItem> appLayerItems) {
        ArrayList<AppLayerItem> appServerProvisions = new ArrayList<AppLayerItem>()
        appLayerItems.each {al ->
            // Loop through Applications... this time adding APPSERVER Provisioning items
            if(Constants.DEPLOYMENT_TYPE.APPLICATION == al.deploymentType) {
                // product name
                String productName = al.name
                Constants.ROLE_TYPE roleType = Constants.ROLE_TYPE.getRoleTypeEnumFromProductName(productName)
                // if product name doesn't work, try getting the role type from the item path
                if(null == roleType) {
                    //m_log.Debug("Unable to determine role type from product: ${productName}, will attempt to get it from iso name.")
                    if(null != Constants.ROLE_TYPE.getRoleTypeEnumFromIsoName(al.path)) {
                        roleType = Constants.ROLE_TYPE.getRoleTypeEnumFromIsoName(al.path)
                        m_log.Debug("Overriding Product Name because we are probably a bundle: ${productName}")
                    }
                }
                AppLayerItem appServerProvisionItem = new AppLayerItem(al, Constants.DEPLOYMENT_TYPE.APPSERVER, roleType)
                if(null != roleType && null != appServerProvisionItem.attrs && appServerProvisionItem.attrs.contains("APPSERVER")) {
                    m_log.Info("Adding AppServer Provision to the list of items to deploy: ${appServerProvisionItem}")
                    m_log.Trace(appServerProvisionItem)
                    appServerProvisions.add(appServerProvisionItem)
                } else {
                    //Product is not an AppServer
                    //m_log.Debug("Not adding AppServer Provision to the list... APPSERVER not present in attrs.")
                }
            }
        }

        return appServerProvisions
    }

    static ArrayList<AppLayerItem> detectEndPointDeploymentItems(ArrayList<AppLayerItem> appLayerItems) {
        ArrayList<AppLayerItem> endPointDeployItems = new ArrayList<AppLayerItem>()
        // Loop through packages again... adding ENDPOINT deployments
        // FIXME: John  Treat APPSERVER Packages as first-class citizens... and deploy them like everything else.
        appLayerItems.each {al ->
         /*   if(al.deploymentType == Constants.DEPLOYMENT_TYPE.PACKAGE) {
                if(al.attrs.size() > 0 && (al.attrs.contains("ENDPOINT") || al.attrs.contains("APPSERVER"))) {
                    m_log.Info("Adding Endpoint Deployment to the list of items to deploy: ${al}")
                    endPointDeployItems.add(new AppLayerItem(al, Constants.DEPLOYMENT_TYPE.PACKAGE, al.roleType))
                }
            } */
            if(al.deploymentType == Constants.DEPLOYMENT_TYPE.EXTENSION) {
                if(al.attrs.size() > 0 && (al.attrs.contains("ENDPOINT") || al.attrs.contains("APPSERVER"))) {
                    m_log.Info("Adding Endpoint Deployment (Extension) to the list of items to deploy: ${al}")
                    endPointDeployItems.add(new AppLayerItem(al, Constants.DEPLOYMENT_TYPE.PACKAGE, al.roleType))
                }
            }
        }
        return endPointDeployItems
    }

    static void loadAppLayerItems(boolean nraOnly = true) {
        // populate an array list with all of the deployment items and sort by deployment index
        ArrayList<AppLayerItem> appLayerItems = new ArrayList<AppLayerItem>()

        // populate the Applications, Extensions and Packages
        jsonProps.appLayer.each {al ->
            if(nraOnly) {
                // AUTOMATIOO-7985: For most job steps, only NRA is needed. Don't load all software artifacts if we don't need to.
                if(al.Name == "NativeRestAgent") {
                    appLayerItems.addAll(translateApplayerItem(al))
                }
            } else {
                appLayerItems.addAll(translateApplayerItem(al))
                // detect additional PACKAGE deployment items (extension bundle's)
                appLayerItems.addAll(detectEndPointDeploymentItems(translateApplayerItem(al)))
            }
        }
        m_appLayerItems = appLayerItems
    }

    static String getAppLayerCacheLocation() {
        return nullOrValue(jsonProps.appLayerCacheLocation)
    }

    static String getCacheFQDN() {
        // UserParam > Constants.StageCacheFQDN (for Stage Upgrade only) > Constants.ProdCacheFQDN (for Prod Upgrade only) > PBJ (appLayerCacheLocation) > Constants.ProdCacheFQDN
        if(getUserParamItem("CacheFQDN") != null) {
            return getUserParamItem("CacheFQDN").toString()
        } else if(isStageUpgrade() || getPodType() == Constants.POD_TYPE.CDA_ON_CDA) {
            return Constants.StageCacheFQDN
        } else if(isProdUpgrade() && getJmsHost().toUpperCase().contains("CDAAPPPROD001")) {
            return Constants.ProdCacheFQDN
        } else if (null != getCaasFQDN(getJmsHost())) {
            m_log.Info("Cache Location: ${getCaasFQDN(getJmsHost())}")
            return getCaasFQDN(getJmsHost())
        }
        return Constants.ProdCacheFQDN
    }

    static ArrayList<AppLayerItem> getAppLayerItemsByDeploymentItem(DeploymentItem deploymentItem) {
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        if(null != deploymentItem) {

            ArrayList<AppLayerItem> ali = getAppLayerItems()
            ali.each {
                if(it.cDAProductId == deploymentItem.CDAProductId) {
                    if(null != deploymentItem.ArtifactId && "" != deploymentItem.ArtifactId) {
                        if(it.artifactId == deploymentItem.ArtifactId) {
                            toReturn.add(it)
                        }
                    } else {
                        toReturn.add(it)
                    }
                }
            }
        }
        return toReturn
    }

    static ArrayList<AppLayerItem> getAppLayerItemsByArtifactId(String artifactId) {
        m_log.Trace("Finding appLayerItems by artifactId: ${artifactId.toString()}")
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if(it.artifactId.toString().toLowerCase() == artifactId.toLowerCase()) {
                toReturn.add(it)
            }
        }

        return toReturn
    }

    static ArrayList<AppLayerItem> getAppLayerItemsByName(String appLayerName) {
        m_log.Trace("Finding appLayerItems by appLayerName: ${appLayerName.toString()}")
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if(it.name.toString().toLowerCase() == appLayerName.toLowerCase()) {
                toReturn.add(it)
            }
        }

        return toReturn
    }

    static Map getAppLayerParentByNameAndVersion(String appLayerParent, String version) {
        m_log.Trace("Finding App Layer Parent  by appLayerParent Name: ${appLayerParent.toString()}")
        Map ret = null
        jsonProps.appLayer.each {al ->
            if( al.Name.toString().toLowerCase() == appLayerParent.toString().toLowerCase() && al.Version.toString() == version ) {
                ret = al
            }
        }
        return ret
    }

    static boolean appLayerListContainsPartial(ArrayList<AppLayerItem> alis, String appLayerName) {
        boolean toRet = false
        m_log.Trace("Finding appLayerItems by partially matching appLayerName: ${appLayerName.toString()}")
        alis.each {
            if(it.name.toString().toLowerCase().contains(appLayerName.toLowerCase()) || it.artifactId.toString().toLowerCase().contains( appLayerName.toLowerCase())) {
                toRet = true
                return
            }
        }

        return toRet
    }

    static ArrayList<AppLayerItem> getAppLayerItemsByPartialName(String appLayerName) {
        m_log.Trace("Finding appLayerItems by partially matching appLayerName: ${appLayerName.toString()}")
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if( it.name.toString().toLowerCase().contains(appLayerName.toLowerCase()) || it.artifactId.toString().toLowerCase().contains(appLayerName.toLowerCase()) ) {
                toReturn.add(it)
            }
        }

        return toReturn
    }

    static ArrayList<AppLayerItem> getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE deploymentType) {
        m_log.Trace("Finding appLayerItems by deploymentType: ${deploymentType.toString()}")
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if(it.deploymentType.toString().toLowerCase() == deploymentType.toString().toLowerCase()) {
                toReturn.add(it)
            }
        }

        return toReturn
    }

    static ArrayList<AppLayerItem> getMvisionEPOPackagesByDeploymentType(Constants.DEPLOYMENT_TYPE deploymentType) {
        m_log.Trace("Finding package appLayerItems by deploymentType: ${deploymentType.toString()}")
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        ArrayList<AppLayerItem> toReturnExtra = new ArrayList<AppLayerItem>()
        ArrayList<String> namesToCheck = new ArrayList<String>()

        getAppLayerItems().each {
            if((!it.outerVersion.contains("Production")) && (it.deploymentType.toString().toLowerCase() == deploymentType.toString().toLowerCase())) {
                m_log.Info("we are adding this product for checking in to mvision epo ${it} and ${it.folder}")
                toReturn.add(it)
            } else {
                m_log.Info("we are not adding this product for checking in to mvision epo ${it} and ${it.folder}")
            }
        }
        m_log.Debug("return " + toReturn)

        return toReturn
    }

    static ArrayList<AppLayerItem> getAppLayerItemsByDeploymentTypeAndExtensionName(Constants.DEPLOYMENT_TYPE deploymentType, String appLayerName) {
        m_log.Trace("Finding appLayerItems by extensionName and Deployment type: ${appLayerName.toString()} and ${deploymentType.toString()}")
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if((it.artifactId.toString().toLowerCase() == appLayerName.toLowerCase()) && (it.deploymentType.toString().toLowerCase() == deploymentType.toString().toLowerCase())) {
                toReturn.add(it)
            }
        }

        return toReturn
    }

    static ArrayList<AppLayerItem> getAppLayerItemsByDeploymentTypeAndName(Constants.DEPLOYMENT_TYPE deploymentType, String appLayerName) {
        m_log.Trace("Finding appLayerItems by appLayerName and deployment type: ${appLayerName.toString()} and ${deploymentType.toString()}")
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if((it.name.toString().toLowerCase() == appLayerName.toLowerCase()) && (it.deploymentType.toString().toLowerCase() == deploymentType.toString().toLowerCase())) {
                toReturn.add(it)
            }
        }

        return toReturn
    }

    static ArrayList<AppLayerItem> getExtensionsByProductNameAndVersion(String productName, String productVersion = null, String extensionName = null, String extensionVersion = null) {
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if(it.deploymentType == Constants.DEPLOYMENT_TYPE.EXTENSION) {
                if(it.name.toString().toLowerCase() == productName.toLowerCase()) {
                    if(null == productVersion || it.version.contains(productVersion)) {
                        if(null != productVersion && it.version.tokenize(".").size() == productVersion.tokenize(".").size() && it.version != productVersion) {
                            return false
                        }
                        if(null == extensionName || it.artifactId == extensionName) {
                            if(null == extensionVersion || it.artifactVersion.contains(extensionVersion)) {
                                if(null != extensionVersion && it.artifactVersion.tokenize(".").size() == extensionVersion.tokenize(".").size() && it.artifactVersion != extensionVersion) {
                                    return false
                                }
                                toReturn.add(it)
                            }
                        }
                    }
                }
            }
        }

        return toReturn
    }

    static ArrayList<AppLayerItem> getPackagesByProductNameAndVersion(String productName, String productVersion = null, String packageName = null, String packageVersion = null) {
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if(it.deploymentType == Constants.DEPLOYMENT_TYPE.PACKAGE) {
                if(it.name.toString().toLowerCase() == productName.toLowerCase() || it.buildSearchInfoProductName.toString().toLowerCase() == productName.toLowerCase()) {
                    if(null == productVersion || it.version.contains(productVersion)) {
                        if(null != productVersion && it.version.tokenize(".").size() == productVersion.tokenize(".").size() && it.version != productVersion) {
                            return false
                        }
                        if(null == packageName || it.artifactId == packageName) {
                            if(null == packageVersion || it.artifactVersion.contains(packageVersion)) {
                                if(null != packageVersion && it.version.tokenize(".").size() == packageVersion.tokenize(".").size() && it.version != packageVersion) {
                                    return false
                                }
                                toReturn.add(it)
                            }
                        }
                    }
                }
            }
        }

        return toReturn
    }

    static ArrayList<AppLayerItem> getExtensionsByName(String extensionName) {
        m_log.Info("Finding extensions by extensionName: ${extensionName.toString()}")
        ArrayList<AppLayerItem> toReturn = new ArrayList<AppLayerItem>()
        getAppLayerItems().each {
            if((it.artifactId.toString().toLowerCase() == extensionName.toLowerCase()) && (it.deploymentType == Constants.DEPLOYMENT_TYPE.EXTENSION)) {
                toReturn.add(it)
            }
        }

        return toReturn
    }

    private static String translatePackageBranch(Integer itemIndex) {
        switch(itemIndex) {
            case 0:
                return "Current"
                break
            case 1:
                return "Previous"
                break
            case 2:
                return "Evaluation"
                break
            default:
                return null
        }
    }

    static String findPackageBranchByProductCodeAndVersionBuild(String productCode, String version) {
        Integer itemIndex
        String branch

        if(null == productCode) {
            return null
        }

        ArrayList<AppLayerItem> items = getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE.PACKAGE).findAll {
            it.artifactId == productCode
        }

        m_log.Trace(items)
        m_log.Trace(version)

        if(items != null) {
            itemIndex = items.findIndexOf {
                // FIXME: Does the below usage of artifactVBP work here?
                //String versionToCheck = it.artifactVBP
                String versionToCheck = it.artifactVersion + "." + it.artifactBuildNumber
                m_log.Debug("versionToCheck =  ${versionToCheck}")

                if (versionToCheck.count(".") < version.count(".")) {
                    versionToCheck = "${versionToCheck}.${it.artifactBuildNumber}"
                    // FIXME: Does the below usage of artifactVBP work here?
                    //versionToCheck = it.artifactVBP
                }
                m_log.Trace(versionToCheck)
                versionToCheck == version
            }

            m_log.Debug("Item index from inside findPackageBranchByProductCodeAndVersionBuild() is ${itemIndex}")

            branch = translatePackageBranch(itemIndex)
            m_log.Debug("Branch got back from translatePackageBranch() is ${branch}")
        }
        if(null == branch) {
            m_log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, "More than three ${productCode} in JSON")
        }

        return branch
    }

    static String getAppLayerItemDownloadDirectory(AppLayerItem ali, boolean isLinux = false) {
        return joinPaths(getArtifactDirectory(isLinux), "${ali.getName().toString()}-${ali.outerVersion.toString()}")
    }

    //For unit testing
    static String getAppLayerItemDownloadDirectoryForUnitTests(AppLayerItem ali) {
        return joinPaths("C:\\Automation\\Artifacts_original", "${ali.getName().toString()}-${ali.outerVersion.toString()}")
        //return joinPaths(getArtifactDirectory(), "${ali.name.toString()}-${ali.outerVersion.toString()}")
    }

    static String getVersionBuildPackage(String appLayerName) {
        String toReturn = ""

        getAppLayerItems().each {
            if(it.name.toString().toLowerCase() == appLayerName.toLowerCase()) {
                toReturn = it.version.toString()
            }
        }

        return toReturn
    }

    static String getVSphereUsername() {
        Credential vsphere = getCredentials(CREDENTIAL_TYPE.VSPHERE)
        if(isStageOrProdUpgrade() && m_logFileNameType == Constants.LOG_FILENAMES.PROVISIONPOD) {
            return vsphere.getDomain() + "\\" + vsphere.getRootUsername()
        }
        return vsphere.getDomain() + "\\" + vsphere.getUsername()
    }

    static String getVSpherePassword() {
        Credential vsphere = getCredentials(CREDENTIAL_TYPE.VSPHERE)
        if(isStageOrProdUpgrade() && m_logFileNameType == Constants.LOG_FILENAMES.PROVISIONPOD) {
            return vsphere.getRootPassword()
        }
        return vsphere.getPassword()
    }

    static boolean isCDAUpgrade() {
        return getPodType() == Constants.POD_TYPE.CDA_UPGRADE
    }

    static boolean isStageUpgrade() {
        return getPodType() == Constants.POD_TYPE.STAGE_UPGRADE
    }

    static boolean isProdUpgrade() {
        return getPodType() == Constants.POD_TYPE.PROD_UPGRADE
    }

    static boolean isStageOrProdUpgrade(){
        if( isStageUpgrade() || isProdUpgrade() ) {
            return true
        }
        return false
    }

    static Constants.CDA_ENVIRONMENT getEnvironment(){
        if(getJmsHost().toLowerCase().contains("prod")) {
            return Constants.CDA_ENVIRONMENT.PRODUCTION
        }
        else if(getJmsHost().toLowerCase().contains("stage")) {
            return Constants.CDA_ENVIRONMENT.STAGING
        } else {
            return Constants.CDA_ENVIRONMENT.DEV
        }
    }

    static boolean isEnvUpgrade() {
        return isCDAUpgrade() || isStageUpgrade() || isProdUpgrade()
    }

    static String getEnvFQDN() {
        if (null != getUserParamItem("envFQDN")) {
            return getUserParamItem("envFQDN").toString()
        } else {
            return null
        }
    }

    static boolean isEnvRestore() {
        if (null != getUserParamItem("fullRestore") && getUserParamItem("fullRestore").toBoolean()) {
            // we need this to prevent a full restore (DB's) to prod from ever occuring
            if (getJmsHost().toUpperCase().contains("CDAAPPPROD001")) {
                m_log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "We should never enter here. This means that someone requested a full restore on prod.")
                return false
            }
            return true
        }
        return false
    }

    static boolean isEdePod() {
        try {
            if(m_PodType == Constants.POD_TYPE.EDE_POD) {
                return true
            }
            if('releaseEDEOnTeardown' in jsonProps) {
                return jsonProps.releaseEDEOnTeardown == true
            }
        } catch (Exception ex) {
            m_log.Error("Caught exception ${ex}, message: ${ex.message}")
        }
        return false
    }

    static String getEdeEnvironmentUrl() {
        if (null != getUserParamItem("EDE_ASAP")) {
            try {
                JsonSlurper jsonSlurper = new JsonSlurper()
                def edeUserParams = jsonSlurper.parseText(getUserParamItem("EDE_ASAP"))
                if(edeUserParams.staging) {
                    return "http://ede-webadmin03.ede.bea.lab"
                }
            } catch (Exception ex) {
                m_log.Error("Caught exception ${ex}, message: ${ex.message}")
            }
        }
        //Return EDE Prod URL
        return "http://ede-webadmin02.ede.bea.lab"
    }

    static Credential getCredentialsForActiveDirectory() {
        // Note: You may be tempted to change the line below to something like this: Credential toRet = getCredentials(CREDENTIAL_TYPE.DOMAIN, getActiveDirectoryDomainName())
        // Note: DO NOT DO THAT!  It'll create an endless loop and throw a StackOverflowError. You've been warned!
        Credential toRet = getCredentials(CREDENTIAL_TYPE.DOMAIN)
        toRet.domain = getActiveDirectoryDomainName()
        toRet.username = getDomainShortname(toRet.domain) + "auto"
        toRet.password = toRet.username

        Credential defaultCreds = getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
        toRet.rootUsername = defaultCreds.getUsername()
        toRet.rootPassword = defaultCreds.getPassword()
        toRet.includeRoot = true

        return toRet
    }

    static String m_activeDirectoryDomainName = null
    static void setActiveDirectoryDomainName(String domainName) {
        m_activeDirectoryDomainName = domainName
    }
    static String getActiveDirectoryDomainName() {
        if (m_activeDirectoryDomainName)
            return m_activeDirectoryDomainName

        // XYZint.XYZ.local
        return getPodNumber(false) + "int." + getPodNumber(false) + ".local"
    }

    static String getActiveDirectoryNetbiosName() {
        return getPodNumber(false) + "int"
    }

    // FIXME: FedRamp: Anytime the CREDENTIAL_TYPE.DOMAIN is used, we should ask ourselves if we want AD creds instead.
    static Credential getCredentials(CREDENTIAL_TYPE credentialType, String domainToUse = getDomain()) {
        if (null == credentialsMasterKey || null == credentialObjects || null == credentialType) {
            return null
        }

        return getCredentialObject(credentialType.id, domainToUse)
    }

    static HashMap convertLazyMapToLinkedHashMap(def value) {
        if (value instanceof LazyMap) {
            HashMap copy = [:]
            for (pair in (value as LazyMap)) {
                copy[pair.key] = convertLazyMapToLinkedHashMap(pair.value)
            }
            copy
        } else {
            value
        }
    }

    static HashMap parseJsonFromFile(File jsonFile, boolean parse_lax = false) {
        JsonParserType parserType = JsonParserType.CHAR_BUFFER

        if(parse_lax) {
            parserType = JsonParserType.LAX
        }
        JsonSlurper json = new JsonSlurper(type: parserType)
        try {
            return convertLazyMapToLinkedHashMap(json.parse(jsonFile))
        } catch(e) {
            m_log.Error("Exception reading ${jsonFile.absoluteFile} -> class=${getClass().name}, msg=${e.getMessage()}")
            return null
        }
    }

    static MachineInfo machineInfoByName(String name, boolean caseSensitive = true) {
        MachineInfo info = null
        machineInfos.find {
            if(caseSensitive) {
                if(it.name == name) {
                    info = it
                }
            } else {
                if(it.name.toLowerCase() == name.toLowerCase()) {
                    info = it
                }
            }
        }
        return info
    }

    static String getTenantNameById(int tenantId) {
        return "admin@" + getRuleName() + String.format('%02d', tenantId) + ".lab"
    }

    static Credential getMvisionOpsUserCredentials() {
        //#TODO: Once we have an ops user share that here
        //Credential opsCreds = getCredentials(CREDENTIAL_TYPE.MVISIONOPSADMIN)
        Credential opsCreds = getCredentials(CREDENTIAL_TYPE.MFS)

        return opsCreds
    }

    static ArrayList<Credential> getTenantCredentials() {
        Credential bpsCreds = getCredentials(CREDENTIAL_TYPE.BPS)
        ArrayList<Credential> toReturn = new ArrayList<Credential>()
            int intTenants = getNumberOfTenants()
            for(int x = 1; x <= intTenants; x++) {
                toReturn.add(new Credential("", "", getTenantNameById(x), bpsCreds.password, "", ""))
        }
        return toReturn
    }

    static String getTenantNameByMachine(String machineName) {
        String cloudTenantName = null
        if(machineInfoByName(machineName)) {
            Integer tenantId = machineInfoByName(machineName).tenantId
            if(tenantId == null) {
                m_log.Warn("tenant id  is not specified for this machine ${machineName}, hence by default using tenantId 1")
                tenantId = 1
            }
            cloudTenantName = getTenantNameById(tenantId)
        }
        return cloudTenantName
    }

    static Integer getTenantIdByMachine(String machineName) {
        Integer tenantId = 1
        if(machineInfoByName(machineName)) {
            tenantId = machineInfoByName(machineName).tenantId
            if(tenantId == null ) {
                m_log.Debug("tenant id  is not specified for this machine ${machineName}, hence by default using tenantId 1")
                tenantId = 1
            }
        }
        return tenantId
    }

    static machinesByName(boolean case_sensitive = true) {
        if(case_sensitive) {
            return machineInfos.sort(false, MachineInfo.comparatorByName())
        } else {
            return machineInfos.sort {it.name?.toLowerCase()}
        }
    }

    static machinesByBootorder() {
        return machineInfos.sort(false, MachineInfo.comparatorByBootorder())
    }

    static void registerAllDnsEntries() {
        getAssignedVIPs().each {
            deleteSingleDnsEntry(it['DNS'].toString())
            addSingleDnsEntry(it['DNS'].toString(), it['IP'].toString())
        }
        machineInfos.each {
            if(it.hasStaticIpAddress()) {
                deleteSingleDnsEntry(it.getName())
                addSingleDnsEntry(it.getName(), it.getIpAddress())
            }
        }
    }

    static void removeAllDnsEntries() {
        getAssignedVIPs().each {
            deleteSingleDnsEntry(it['DNS'].toString())
        }
        machineInfos.each {
            if(it.hasStaticIpAddress()) {
                deleteSingleDnsEntry(it.getName())
            }
        }
    }

    // TODO: Make this more generic... and maybe get the creds from the JSON?
    static boolean addSingleDnsEntry(String dnsName, String ipAddress) {
        Credential defaultCreds = getCredentials(CREDENTIAL_TYPE.DEFAULTCREDS)
        m_log.Info("Add DNS entry for ${dnsName}")
        // winrs -r:cdadc01.cda.bea.lab -u:${defaultCreds.rootUsername} -p:${defaultCreds.rootPassword} dnscmd.exe cdadc01.cda.bea.lab /RecordAdd cda.bea.lab 961CTRL A 10.112.254.1'
        String addDnsCmd = "winrs -r:cdadc01.cda.bea.lab -u:${defaultCreds.rootUsername} -p:${defaultCreds.rootPassword} dnscmd.exe cdadc01.cda.bea.lab /RecordAdd cda.bea.lab"
        addDnsCmd += " " + dnsName
        if(InetAddressUtils.isIPv4Address(ipAddress)) {
            addDnsCmd += " A"
        } else {
            addDnsCmd += " CNAME"
        }
        addDnsCmd += " " + ipAddress
        m_log.Debug(addDnsCmd)
        Process process = "${addDnsCmd}".execute()
        process.waitFor()
        String output = readProcessOutput(process)
        m_log.Debug(output)
        if(!(process.exitValue() == 0)) {
            m_log.Error("Unable to add DNS entry for ${dnsName}")
            return false
        } else {
            m_log.Info("Successfully added DNS entry for ${dnsName}")
        }
        return true
    }

    static boolean deleteSingleDnsEntry(String dnsName) {
        Credential defaultCreds = getCredentials(CREDENTIAL_TYPE.DEFAULTCREDS)
        boolean retVal = true
        m_log.Info("Delete DNS entries for ${dnsName}")
        // winrs -r:cdadc01.cda.bea.lab -u:${defaultCreds.rootUsername} -p:${defaultCreds.rootPassword} dnscmd.exe cdadc01.cda.bea.lab /RecordAdd cda.bea.lab 961CTRL A 10.112.254.1'
        String deleteDnsCmdBase = "winrs -r:cdadc01.cda.bea.lab -u:${defaultCreds.rootUsername} -p:${defaultCreds.rootPassword} dnscmd.exe cdadc01.cda.bea.lab /RecordDelete cda.bea.lab ${dnsName}"

        for(String recordType in ['A', 'CNAME']) {
            String finalDeleteCmd = "${deleteDnsCmdBase} ${recordType} /f"
            m_log.Debug(finalDeleteCmd)
            Process process = "${finalDeleteCmd}".execute()
            process.waitFor()
            String output = readProcessOutput(process)
            m_log.Debug(output)
            if(!(process.exitValue() == 0)) {
                m_log.Warn("Unable to remove DNS ${recordType} entry for ${dnsName}")
                retVal = false
            } else {
                m_log.Info("Successfully removed DNS ${recordType} entry for ${dnsName}")
            }
        }
        return retVal
    }

    // It's possible we have multiple threads operating on the same file... so let's make sure that can't happen here.
    @WithReadLock
    @WithWriteLock
    @Deprecated
    static boolean searchAndReplace(File fileName, String searchText, String value) {
        if(fileName.exists()) {
                String properties = fileName.getText()
                properties = properties.replaceAll(searchText, value)
                m_log.Trace("Contents after searchAndReplace(): ${properties}")
                fileName.setText(properties)
        } else {
            m_log.Error("filename ${fileName.name} does not exist")
            return false
        }
        return true
    }

    // It's possible we have multiple threads operating on the same file... so let's make sure that can't happen here.
    @Deprecated
    static boolean searchAndReplace(String filePath, String searchText, String value) {
        File theFile = new File(filePath)
        if(theFile.exists()) {
            FileLock lock = null
            FileChannel channel = null
            try {
                int mSecs = 0
                // Try to acquire the lock for 10 seconds
                while(null == lock && mSecs < 10000 ) {
                    m_log.Trace("Trying to acquire lock ${filePath}")
                    try {
                        channel = new RandomAccessFile(theFile, "rw").getChannel()
                        if(null != channel) {
                            lock = channel.tryLock()
                        }
                    } catch (Exception ex) {
                        m_log.Trace("Exception trying to acquire lock ${ex.message}")
                    }
                    Thread.sleep(250)
                    mSecs += 250
                }
                if(lock != null) {
                    m_log.Trace("Lock acquired after ${mSecs}ms")
                    String properties = theFile.getText()
                    properties = properties.replaceAll(searchText, value)
                    m_log.Trace("Contents after searchAndReplace(): ${properties}")
                    theFile.setText(properties)
                } else {
                    m_log.Error("We were unable to acquire a lock for ${filePath}")
                    return false
                }
            } catch (IOException ex) {
                m_log.Error("IOException in searchAndReplace: ${ex.message}")
                m_log.Trace(ex.printStackTrace())
            } finally {
                if(null != lock) {
                    lock.release()
                }
                if(null != channel) {
                    channel.close()
                }
            }
        } else {
            m_log.Error("filename ${theFile.name} does not exist")
            return false
        }
        if(null != theFile) {
            theFile.finalize()
        }
        return true
    }

    // It's possible we have multiple threads operating on the same file... so let's make sure that can't happen here.
    static synchronized boolean searchAndReplaceSafe(String filePath, String searchText, String value) {
        boolean toRet = false
        m_log.Trace("concurrencyLock toString: ${concurrencyLock.toString()}")
        if(concurrencyLock.tryLock(60, TimeUnit.SECONDS)) {
            File theFile = new File(filePath)
            if(theFile.exists()) {
                try {
                    m_log.Trace("Reading all the bytes from ${theFile.getPath()}")
                    byte[] allTheBytes = Files.readAllBytes(theFile.toPath())
                    String properties = new String(allTheBytes)
                    properties = properties.replaceAll(searchText, value)
                    m_log.Trace("Contents after searchAndReplaceSafe(): ${properties}")
                    theFile.setText(properties)
                    toRet = true
                } catch(IOException ex) {
                    m_log.Error("IOException in searchAndReplaceSafe: ${ex.message}")
                    m_log.Trace(ex.printStackTrace())
                    toRet = false
                }
            } else {
                m_log.Error("filename ${theFile.name} does not exist")
                toRet = false
            }
            if(null != theFile) {
                theFile.finalize()
            }
            theFile = null
            Thread.sleep(2500)
            concurrencyLock.unlock()
        } else {
            m_log.Error("Unable to acquire concurrencyLock inside searchAndReplaceSafe")
        }
        return toRet
    }

    static String readProcessOutput(Process theProc) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(theProc.getInputStream()))
        StringBuilder builder = new StringBuilder()
        String line = null
        while((line = reader.readLine()) != null) {
            builder.append(line)
            builder.append(System.getProperty("line.separator"))
        }
        reader.close()

        return builder.toString()
    }

    static String readProcessError(Process theProc) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(theProc.getErrorStream()))
        StringBuilder builder = new StringBuilder()
        String line = null
        while((line = reader.readLine()) != null) {
            builder.append(line)
            builder.append(System.getProperty("line.separator"))
        }
        reader.close()

        return builder.toString()
    }

    static boolean isValidIpv4Address(String input) {
        if(null == input || "" == input || input.startsWith("169") || input.startsWith("192.168") || !InetAddressUtils.isIPv4Address(input))
            return false
        return true
    }

    static boolean isValidIpv6Address(String input) {
        if(null == input || "" == input || input.startsWith("fe:") || !InetAddressUtils.isIPv6Address(input) || !input.startsWith("2607:8d40"))
            return false
        return true
    }

    //#TODO: Needs to be updated to use production config Ids, currently uses staging Ids
    static ArrayList<String> getConfigIds() {

        ArrayList<String> configIds =  new ArrayList<String>()
        configIds.add("1781")
        configIds.add("1782")
        configIds.add("2197")
        return configIds

    }

    static String getBLSProxyUrl(String useMeInstead = null) {
        if(useMeInstead) {
            return "https://${useMeInstead}:9099"
        }
        return "https://${getBStarFQDN()}:9099"
    }

    @Synchronized
    static writeJSONJobInfo(String workType, int jobTimeoutHours) {
        if (StringUtils.isNotBlank(workType)) {
            m_log.Trace("writeJSONWorkType(): Attempt to write to JSON: workType=${workType} jobTimeoutHours=${jobTimeoutHours}")
            jsonProps.AASDK_Input."cda.job.workType" = workType
            jsonProps.AASDK_Input."cda.job.timeout.hours" = jobTimeoutHours
            rewriteJsonToDisk()
        }
    }

    static int getJobTimeoutHours(){
        if (null == nullOrValue(getAASDKInput("cda.job.timeout.hours")))
            return 72 // Default ePortal inital Lease time
        else
            return getAASDKInput("cda.job.timeout.hours").toInteger()
    }

    static boolean isHotSpareCreate() {
        List<String> testWrappers = getTestWrapper()
        return (testWrappers.size() > 0 && !StringUtils.isEmpty(testWrappers.get(0)) && testWrappers.get(0).toUpperCase().startsWith("EMPTY_TEST"))
    }

    static boolean postProvisionDatabaseMachine(Machine theMach, boolean failOnError = true) {
        if(Constants.ROLE_TYPE.DATABASE != theMach.getRole()) {
            return true
        }

        boolean wasSuccessful = false
        m_log.Info("postProvisionDatabaseMachine: ${theMach.getName()}")
        Credential windowsCreds = theMach.getCredentials()

        String domainShort = getDomainShortname(windowsCreds.getDomain())
        String domainUser = windowsCreds.getUsername()
        String domainUserFull = "${domainShort}\\${domainUser}"
        if(domainUser.equalsIgnoreCase("administrator")) {
            m_log.Info("Will check add user ${domainUser} instead of ${domainUserFull}")
            domainUserFull = domainUser
        }

        boolean needToAdd = true
        Credential dbCreds = getCredentials(CREDENTIAL_TYPE.DATABASE)
        MicrosoftSQL sqlTunnel = new MicrosoftSQL(m_log, theMach.getIPAddress(), "master", dbCreds.getUsername(), dbCreds.getPassword())
        if(sqlTunnel.connect()) {
            m_log.Info("Checking for ${domainUserFull} in sysadmin role on ${theMach.getName()}")
            HashMap sysAdmins = sqlTunnel.executeQuery("exec sp_helpsrvrolemember 'sysadmin'")
            if(null != sysAdmins) {
                sysAdmins.keySet().each {oneKey ->
                    String currentUser = sysAdmins[oneKey]['MemberName']
                    if(null != currentUser && currentUser.toString().toLowerCase().contains(domainUserFull.toLowerCase())) {
                        m_log.Info("The user ${domainUserFull} is a sysadmin on ${theMach.getName()}")
                        needToAdd = false
                        wasSuccessful = true
                    }
                }
            }
        } else {
            if(failOnError) {
                m_log.Error("postProvisionDatabaseMachine: Unable to connect to SQL on ${theMach.getName()}.  This is a problem")
                wasSuccessful = false
            } else {
                m_log.Warn("postProvisionDatabaseMachine: Unable to connect to SQL on ${theMach.getName()}.  This may be an issue for non-ActiveDirectory PODs")
            }
        }

        if(needToAdd) {
            m_log.Info("Adding domain user ${domainUserFull} as sysadmin on ${theMach.getName()}")

            String sqlCmd = "IF NOT EXISTS (SELECT 1 FROM sys.server_principals WHERE Name = '${domainUserFull}')" + System.lineSeparator()
            sqlCmd += "BEGIN" + System.lineSeparator()
            sqlCmd += "CREATE LOGIN [${domainUserFull}] FROM WINDOWS WITH DEFAULT_DATABASE=[master]" + System.lineSeparator()
            sqlCmd += "END" + System.lineSeparator()
            sqlCmd += "ALTER SERVER ROLE [sysadmin] ADD MEMBER [${domainUserFull}]" + System.lineSeparator()

            //Credential dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
            //MicrosoftSQL sqlTunnel = new MicrosoftSQL(m_aasdk, theMach.getIPAddress(), "master", dbCreds.getUsername(), dbCreds.getPassword())
            int rowsUpdated = sqlTunnel.executeUpdate(sqlCmd)

            m_log.Info("Checking for ${domainUserFull} in sysadmin role on ${theMach.getName()}")
            HashMap sysAdmins = sqlTunnel.executeQuery("exec sp_helpsrvrolemember 'sysadmin'")
            if(null != sysAdmins) {
                sysAdmins.keySet().each {oneKey ->
                    String currentUser = sysAdmins[oneKey]['MemberName']
                    if(null != currentUser && currentUser.toString().toLowerCase().contains(domainUserFull.toLowerCase())) {
                        wasSuccessful = true
                    }
                }
            }
        }

        if(wasSuccessful) {
            m_log.Info("postProvisionDatabaseMachine: Successfully added ${domainUserFull} to sysadmin role")
        } else {
            m_log.Warn("postProvisionDatabaseMachine: Could not add ${domainUserFull} to sysadmin role")
        }

        return wasSuccessful
    }

    static ArrayList<String> getCommandsForSubsets(String desiredHostname, String fqdn, int[] subsets) {
        ArrayList<String> linuxCommands = new ArrayList<String>()
        String domain = getDomain().toUpperCase()
        desiredHostname = desiredHostname.toUpperCase()
        fqdn = fqdn.toUpperCase()

        String proxyHostname = getInternalProxy()
        String proxyPort = getInternalProxyPort()
        String proxyNoProxyList = getNoProxyList()

        subsets.each {block ->
            switch(block) {
                case 0:
                    m_log.Debug("0: Setting proper hosts file and hostname for ${desiredHostname}")
                    linuxCommands.add("bash -c \"echo DHCP_HOSTNAME=${desiredHostname} >> /etc/sysconfig/network-scripts/ifcfg-eth0\"")
                    linuxCommands.add("sed -i \"s/^DOMAIN.*/DOMAIN=${domain}/g\" /etc/sysconfig/network")
                    break
                case 1:
                    m_log.Debug("1: Setting proper hostname for ${desiredHostname}")
                    linuxCommands.add("bash -c \"echo DHCP_HOSTNAME=${desiredHostname} >> /etc/sysconfig/network-scripts/ifcfg-e*\"")
                    linuxCommands.add("bash -c \"echo DOMAIN=${domain} >> /etc/sysconfig/network\"")
                    break
                case 2:
                    m_log.Debug("2: Updating /etc/hosts for ${desiredHostname}")
                    linuxCommands.add("sed -i \"s/^127.0.0.1.*/127.0.0.1\t${fqdn} ${desiredHostname} localhost/g\" /etc/hosts")
                    linuxCommands.add("sed -i \"s/^127.0.1.1.*/127.0.1.1\t${fqdn} ${desiredHostname} localhost/g\" /etc/hosts")
                    linuxCommands.add("sed -i \"s/^255.255.255.255.*/255.255.255.255\t${fqdn} ${desiredHostname}  localhost/g\" /etc/hosts")
                    linuxCommands.add("sed -i \"s/^::1.*/::1\t\t${fqdn} ${desiredHostname} localhost/g\" /etc/hosts")
                    linuxCommands.add("sed -i \"s/^fe80::1%lo0.*/fe80::1%lo0\t${fqdn} ${desiredHostname} localhost/g\" /etc/hosts")
                    linuxCommands.add("sed -i \"s/^#.*//g\" /etc/hosts")
                    break
                case 3:
                    m_log.Debug("3: Updating /etc/sysconfig/network for ${desiredHostname}")
                    linuxCommands.add("sed -i \"s/^HOSTNAME.*/HOSTNAME=${desiredHostname}/g\" /etc/sysconfig/network")
                    break
                case 4:
                    m_log.Debug("4: Set hostname with hostnamectl for ${desiredHostname}")
                    linuxCommands.add("hostnamectl set-hostname ${desiredHostname}")
                    break
                case 5:
                    m_log.Debug("5: Setting up proxy and install/update packages with the yum tool for ${desiredHostname}")
                    linuxCommands.add("/bin/bash -c \"sed -i 's#^proxy=.*#proxy=http:\\/\\/${proxyHostname}:${proxyPort}\\/#g' /etc/yum.conf\"")
                    linuxCommands.add("yum check-update")
                    linuxCommands.add("yum -y upgrade open-vm-tools")
                    linuxCommands.add("yum -y install ntp")
                    linuxCommands.add("timedatectl set-ntp true")
                    break
                case 6:
                    m_log.Debug("6: Calling subscription-manager for ${desiredHostname}")
                    linuxCommands.add("subscription-manager clean")

                    linuxCommands.add("sed -i \"s/^proxy_hostname.*/proxy_hostname=${proxyHostname}/g\" /etc/rhsm/rhsm.conf")
                    linuxCommands.add("sed -i \"s/^proxy_port.*/proxy_port=${proxyPort}/g\" /etc/rhsm/rhsm.conf")

                    linuxCommands.add("subscription-manager status")
                    linuxCommands.add("subscription-manager register --org=15224364 --activationkey=RHEL_Eng_Shrd_ACT_Key --force")

                    // Works for RHEL 7.x
                    linuxCommands.add("/bin/bash -c \"export ASDF=\$(awk '{print \$7}' /etc/system-release) && subscription-manager release --set \$ASDF\"")
                    // Works for RHEL 8.x
                    linuxCommands.add("/bin/bash -c \"export ASDF=\$(awk '{print \$6}' /etc/system-release) && subscription-manager release --set \$ASDF\"")

                    linuxCommands.add("subscription-manager attach --auto")
                    linuxCommands.add("subscription-manager release --show")
                    linuxCommands.add("rm -rf /root/.bash_history")
                    break
                case 7:
                    m_log.Debug("7: Subscription Activation for ${desiredHostname}")
                    linuxCommands.add("bash --login -c \"SUSEConnect -r ${Constants.SuseActivationCode} -e ${Constants.SuseRegisteredMail}\"")
                    linuxCommands.add("bash --login -c \"zypper install -y vim\"")
                    m_log.Debug("AUTOMATIOO-9883: Prevent IP address change on reboot: ${desiredHostname}")
                    linuxCommands.add("bash --login -c \"echo '<config><addrconf><dhcp4><create-cid>rfc2132</create-cid></dhcp4></addrconf></config>' > /etc/wicked/local.xml\"")

                    linuxCommands.add("sed -i 's#^PROXY_ENABLED=.*#PROXY_ENABLED=yes#g' /etc/sysconfig/proxy")
                    linuxCommands.add("sed -i 's#^HTTP_PROXY=.*#HTTP_PROXY=http:\\/\\/${proxyHostname}:${proxyPort}\\/#g' /etc/sysconfig/proxy")
                    linuxCommands.add("sed -i 's#^HTTPS_PROXY=.*#HTTPS_PROXY=http:\\/\\/${proxyHostname}:${proxyPort}\\/#g' /etc/sysconfig/proxy")
                    break
                case 8:
                    m_log.Debug("8: Writing /etc/profile.d/cda_proxy.sh for ${desiredHostname}")
                    linuxCommands.add("echo 'export http_proxy=\"http://${proxyHostname}:${proxyPort}/\";' > /etc/profile.d/cda_proxy.sh")
                    linuxCommands.add("echo 'export https_proxy=\"http://${proxyHostname}:${proxyPort}/\";' >> /etc/profile.d/cda_proxy.sh")
                    linuxCommands.add("echo 'export no_proxy=\"${proxyNoProxyList}\";' >> /etc/profile.d/cda_proxy.sh")
                    linuxCommands.add("echo 'export HTTP_PROXY=\"http://${proxyHostname}:${proxyPort}/\";' >> /etc/profile.d/cda_proxy.sh")
                    linuxCommands.add("echo 'export HTTPS_PROXY=\"http://${proxyHostname}:${proxyPort}/\";' >> /etc/profile.d/cda_proxy.sh")
                    linuxCommands.add("echo 'export NO_PROXY=\"${proxyNoProxyList}\";' >> /etc/profile.d/cda_proxy.sh")
                    break
                case 9:
                    m_log.Debug("9: Setup apt proxy.conf for ${desiredHostname}")
                    linuxCommands.add("echo 'Acquire::http::Proxy \"http://${proxyHostname}:${proxyPort}/\";' > /etc/apt/apt.conf.d/proxy.conf")
                    linuxCommands.add("echo 'Acquire::https::Proxy \"http://${proxyHostname}:${proxyPort}/\";' >> /etc/apt/apt.conf.d/proxy.conf")
                    break
            }
        }
        return linuxCommands
    }

    static HashMap getRedZoneInfo() {
        HashMap redZoneHashmap = null
        try {
            redZoneHashmap = jsonProps.Redzone
        } catch(Exception ex) {
            m_log.Warn("Failed to parse the pbj for redzone vcenter")
            m_log.Trace(ex.message)
        }
        return redZoneHashmap
    }

    static void AddPropertyToPBJ(String propertyName, def propertyValue){
        jsonProps[propertyName] = propertyValue
    }

    static String getGcpProject() {
        return m_gcpProject
    }

    static String getGcpRegion() {
        return m_gcpRegion
    }

    static String getGcpZone() {
        return m_gcpZone
    }

    static String getGcpSoleTenantZone() {
        return m_gcpSoleTenantZone
    }

    /**
     * Retrieves the GCP Subnetwork name associated with a specific network ID.
     * * @param id The network ID to look up (e.g., 100)
     * @return The SubnetName string if found and type is GCP, otherwise null.
     */
    static String getGcpSubnetworkNameById(int id) {
        m_log.Trace("Entering getGcpSubnetworkNameById(id: ${id})")

        if (id > 0) {
            if (id in m_NetworksEx.keySet()) {
                Network net = m_NetworksEx.get(id)

                // Verify this is a GCP network type before returning the subnet name
                if(net.Type == Constants.NETWORK_TYPE.CDA_GCP_IPv4 || net.Type == Constants.NETWORK_TYPE.CDA_GCP_DUAL
                        || net.Type == Constants.NETWORK_TYPE.ORBIT_GCP
                        || net.Type == Constants.NETWORK_TYPE.CDA_GCP_IPv6 || net.Type.toString().contains("GCP")) {
                    String subnet = net.SubnetName
                    m_log.Debug("Found GCP Subnetwork for ID ${id}: ${subnet}")
                    return subnet
                } else {
                    m_log.Warn("Network ID ${id} found, but it is not a GCP network (Type: ${net.Type})")
                }
            } else {
                m_log.Warn("Network ID ${id} not found in configuration.")
            }
        }
        return null
    }
}
