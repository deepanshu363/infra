package com.mcafee.mis.aasdk.os.provision.vsphere

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.provision.TrustAllTrustManager
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.vmware.vim25.mo.Folder
import groovy.json.JsonParserType
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils
import org.apache.http.Header
import org.apache.http.HeaderElement
import org.apache.http.HttpEntity
import org.apache.http.HttpHeaders
import org.apache.http.client.entity.GzipDecompressingEntity
import org.apache.http.client.methods.CloseableHttpResponse
import org.apache.http.client.methods.HttpGet
import org.apache.http.client.methods.HttpPost
import org.apache.http.client.protocol.HttpClientContext
import org.apache.http.conn.ssl.NoopHostnameVerifier
import org.apache.http.conn.ssl.SSLConnectionSocketFactory
import org.apache.http.cookie.Cookie
import org.apache.http.entity.StringEntity
import org.apache.http.impl.client.BasicCookieStore
import org.apache.http.impl.client.CloseableHttpClient
import org.apache.http.impl.client.HttpClients
import org.apache.http.message.BasicHeader
import org.apache.http.util.EntityUtils

import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import java.nio.charset.Charset
import java.security.KeyManagementException
import java.security.NoSuchAlgorithmException

class Tintri {
    static Core m_aasdk = null
    VCenterBase m_vCenter = null

    static Credential m_tintriCreds = null
    //https://LVSTintri08.beaeng.mfeeng.org/api/v310/vm?name=CDA-2K12R2-Updated&hypervisorPath=cda-vc01.beaeng.mfeeng.org > CDA > zCDAImages/CDA-UpdatedImages-LVSTintri08-Staging

    //private String sessionId = null
    //private HashMap<String, String> sessionIDs = new HashMap<String, String>()

    Tintri(Core aasdk) {
        m_aasdk = aasdk
        VSphere m_vSphere = new VSphere(m_aasdk, new MachineInfo())
        m_vCenter = m_vSphere.getVCenterInstance()
        m_tintriCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.TINTRI)

        if(m_aasdk.Config.tintriSessionIDs['GC'] == null) {
            authenticate()
        }
    }

    static {
        // avoid error javax.net.ssl.SSLProtocolException: handshake alert:  unrecognized_name
        System.setProperty("jsse.enableSNIExtension", "false")
    }

    private static class SSLUtil {
        protected static SSLConnectionSocketFactory getInsecureSSLConnectionSocketFactory() throws KeyManagementException, NoSuchAlgorithmException {
            TrustManager[] trustAllCerts = new TrustManager[1]
            TrustManager tm = new TrustAllTrustManager()
            trustAllCerts[0] = tm

            final SSLContext sslcontext = SSLContext.getInstance("SSL")
            sslcontext.init(null, trustAllCerts, null)

            final SSLConnectionSocketFactory sslsf = new SSLConnectionSocketFactory(sslcontext, NoopHostnameVerifier.INSTANCE)

            return sslsf
        }
    }

    static boolean authenticate(String urlToAuth = m_tintriCreds.getHostname(), String sessionTokenToUse = "GC") {
        boolean toRet = false
        String authPayload = m_aasdk.Helper.getTintriAuthenticationPayload(m_tintriCreds.getUsername(), m_tintriCreds.getPassword())

        CloseableHttpResponse theResp = performPost(urlToAuth + "/session/login", authPayload, sessionTokenToUse)
        if(null != theResp && 200 == theResp.getStatusLine().getStatusCode()) {
            /*
            if(null == m_aasdk.Config.tintriSessionIDs[sessionTokenToUse]) {
                BasicCookieStore cookStore = (BasicCookieStore) context.getCookieStore()
                List<Cookie> cookies = cookStore.getCookies()
                cookies.each {oneCookie ->
                    if(oneCookie.name == "JSESSIONID") {
                        m_aasdk.Config.tintriSessionIDs[sessionTokenToUse] = oneCookie.value.toString()
                    }
                    println oneCookie
                }
            }
            */
            m_aasdk.Log.Info("Yay, we auth'd okay for ${sessionTokenToUse}!")
            toRet = true
        } else {
            m_aasdk.Log.Error("Boo. Auth sucks.")
            m_aasdk.Log.Error("theResp: ${theResp}")
        }
        return toRet
    }

    static CloseableHttpClient getCloseableClient() {
        return HttpClients.custom().setSSLSocketFactory(SSLUtil.getInsecureSSLConnectionSocketFactory()).build()
    }

    static CloseableHttpResponse performGet(String fullUrl, String sessionTokenToUse = "GC") {
        HttpGet httpGet = new HttpGet(fullUrl)
        CloseableHttpResponse httpResponse = null
        CloseableHttpClient theClient = getCloseableClient()

        httpGet.addHeader(new BasicHeader("cookie", "JSESSIONID=${m_aasdk.Config.tintriSessionIDs[sessionTokenToUse]}"))

        try {
            m_aasdk.Log.Debug(httpGet.toString() + " " + httpGet.getAllHeaders().collect {it.toString()})
            httpResponse = theClient.execute(httpGet)
            int httpCode = httpResponse.getStatusLine().getStatusCode()
            if(200 != httpCode) {
                m_aasdk.Log.Warn("HTTP status code: ${httpCode}")
                m_aasdk.Log.Trace("Full GET Response: ${httpResponse.toString()}")
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("performGet: ${fullUrl} - ${ex}")
        } finally {

        }
        return httpResponse
    }

    static CloseableHttpResponse performPost(String fullUrl, String payload, String sessionTokenToUse = "GC") {
        HttpPost httpPost = new HttpPost(fullUrl)
        CloseableHttpResponse httpResponse = null
        CloseableHttpClient theClient = getCloseableClient()

        StringEntity strInput = new StringEntity(payload)
        strInput.setContentType("application/json")
        //strInput.setContentEncoding("UTF-8")
        httpPost.setEntity(strInput)

        if(null != sessionTokenToUse && m_aasdk.Config.tintriSessionIDs[sessionTokenToUse] != null) {
            //httpPost.addHeader(new BasicHeader("cookie", "JSESSIONID=${m_aasdk.Config.tintriSessionIDs['GC']}"))
            httpPost.addHeader(new BasicHeader("cookie", "JSESSIONID=${m_aasdk.Config.tintriSessionIDs[sessionTokenToUse]}"))
        } else {
            m_aasdk.Log.Warn("sessionTokenToUse was not found: ${sessionTokenToUse}")
            //httpPost.addHeader(new BasicHeader("cookie", "JSESSIONID=${m_aasdk.Config.tintriSessionIDs['GC']}"))
        }
        httpPost.addHeader(new BasicHeader("Content-Type", "application/json"))
        httpPost.addHeader(HttpHeaders.ACCEPT_ENCODING, 'application/json')

        //BasicCookieStore cookStore = new BasicCookieStore()
        HttpClientContext context = HttpClientContext.create()

        //context.setCookieStore(cookStore)
        try {
            m_aasdk.Log.Info(httpPost.toString() + " " + httpPost.getAllHeaders().collect {it.toString()})
            httpResponse = theClient.execute(httpPost, context)
            int httpCode = httpResponse.getStatusLine().getStatusCode()
            if(200 != httpCode) {
                m_aasdk.Log.Warn("HTTP status code: ${httpCode}")
                m_aasdk.Log.Warn("Full POST Response: ${httpResponse.toString()}")

                HttpEntity entity = httpResponse.getEntity()
                Header contentEncodingHeader = entity.getContentEncoding()

                if (contentEncodingHeader != null) {
                    HeaderElement[] encodings =contentEncodingHeader.getElements()
                    for (int i = 0; i < encodings.length; i++) {
                        if (encodings[i].getName().equalsIgnoreCase("gzip")) {
                            entity = new GzipDecompressingEntity(entity)
                            break
                        }
                    }
                }
                String output = EntityUtils.toString(entity, Charset.forName("UTF-8").name())
                m_aasdk.Log.Trace(output)
            } else {
                if(StringUtils.isEmpty(m_aasdk.Config.tintriSessionIDs[sessionTokenToUse])) {
                    BasicCookieStore cookStore = (BasicCookieStore) context.getCookieStore()
                    List<Cookie> cookies = cookStore.getCookies()
                    cookies.each {oneCookie ->
                        if(oneCookie.name == "JSESSIONID") {
                            m_aasdk.Config.tintriSessionIDs[sessionTokenToUse] = oneCookie.value.toString()
                        }
                        println oneCookie
                    }
                }
                //String output = EntityUtils.toString(httpResponse.getEntity(), Charset.forName("UTF-8").name());
                //m_aasdk.Log.Trace("performPost: ${output}")
            }
        } catch(Exception ignore) {
        } finally {
        }
        return httpResponse
    }

    String getVmGuid(String vmName, String vmFolder, String datastoreName = null) {
        String vmGuid = null
        String vmMOR = m_vCenter.getVmManagedObjectReference(vmFolder, vmName, true)
        if(null == vmMOR) {
            m_aasdk.Log.Error("Unable to find VM ${vmName} in folder ${vmFolder}")
            return vmGuid
        }
        return getVmGuidFromMor(vmName, vmMOR, vmFolder, datastoreName)
    }

    static String getVmGuidFromMachine(Machine theMach) {
        String vmGuid = null
        String vmMOR = theMach.getVmMorId()
        if(null == vmMOR) {
            m_aasdk.Log.Error("Unable to find VM ${theMach.getName()}")
            return vmGuid
        }
        m_aasdk.Log.Debug("MOR requested: ${vmMOR}")
        return getVmGuidFromMor(theMach.getName(), vmMOR, null, null)
    }

    private static String getVmGuidFromMor(String vmName, String vmMOR, String vmFolder, String datastoreName = null) {
        String discoveredVmName = null
        String vmGuid = null
        m_aasdk.Log.Debug("MOR requested: ${vmMOR}")

        //String textResponse = null
        //https://ede-tintrigc1.beaeng.mfeeng.org/api/v310/vm?name=CDA-2K12R2-Updated&storageContainer=LVSTintri08
        String getGuidUrl = m_tintriCreds.getHostname() + "/vm?name=${vmName}"
        if(!StringUtils.isEmpty(datastoreName)) {
            getGuidUrl += "&storageContainer=${datastoreName}"
        }
        m_aasdk.Log.Debug("getGuidUrl = ${getGuidUrl}")
        CloseableHttpResponse response = performGet(getGuidUrl)
        if(200 == response.getStatusLine().getStatusCode()) {
            String textResponse = EntityUtils.toString(response.getEntity(), Charset.forName("UTF-8"))
            if(null != textResponse) {
                def jsonObj
                JsonSlurper json = new JsonSlurper(type: JsonParserType.LAX)
                try {
                    jsonObj = json.parseText(textResponse)
                    if(null != jsonObj && 'items' in jsonObj) {
                        jsonObj.items.each {oneItem ->
                            if('vmware' in oneItem && 'folderPath' in oneItem['vmware']) {
                                String toCheck = oneItem['vmware']['mor'].toString()
                                String folderPath = oneItem['vmware']['folderPath'].toString()
                                m_aasdk.Log.Trace("mor = ${toCheck} uuid: ${oneItem['uuid']['uuid']} name: ${oneItem['vmware']['name']} folder: ${oneItem['vmware']['folderPath']}")
                                if(null != toCheck && toCheck == vmMOR) {
                                    // MORs match.  Should we also match on folders?
                                    if(null == vmFolder) {
                                        // No
                                        vmGuid = oneItem['uuid']['uuid']
                                        discoveredVmName = oneItem['vmware']['name']
                                    } else {
                                        // Yes
                                        if(null != folderPath && folderPath.endsWith(vmFolder)) {
                                            vmGuid = oneItem['uuid']['uuid']
                                            discoveredVmName = oneItem['vmware']['name']
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch(e) {
                    throw new Exception("Exception parsing ${textResponse} as Json: ${e}")
                }
            }
        }
        m_aasdk.Log.Debug("discoveredVmName = ${discoveredVmName}")
        return vmGuid
    }

    static boolean taskIsDone(String tintriTaskId) {
        boolean toRet = false
        String taskStatusUrl = m_tintriCreds.getHostname() + "/task?vmstoreTaskId=${tintriTaskId}"
        CloseableHttpResponse theResp = performGet(taskStatusUrl)
        m_aasdk.Log.Trace("taskIsDone: ${theResp.toString()}")
        //HttpEntity theEnt = theResp.getEntity()
        //m_aasdk.Log.Trace("Resp: ${theEnt.toString()}")
        if(null != theResp && 200 == theResp.getStatusLine().getStatusCode()) {
            HttpEntity entity = theResp.getEntity()
            Header contentEncodingHeader = entity.getContentEncoding()

            if (contentEncodingHeader != null) {
                HeaderElement[] encodings =contentEncodingHeader.getElements()
                for (int i = 0; i < encodings.length; i++) {
                    if (encodings[i].getName().equalsIgnoreCase("gzip")) {
                        entity = new GzipDecompressingEntity(entity)
                        break
                    }
                }
            }
            String textResponse = EntityUtils.toString(entity, Charset.forName("UTF-8").name())
            if(null != textResponse) {
                m_aasdk.Log.Trace("textResponse = ${textResponse}")
                def jsonObj
                JsonSlurper json = new JsonSlurper(type: JsonParserType.LAX)
                try {
                    jsonObj = json.parseText(textResponse)
                    if(null != jsonObj && 'items' in jsonObj) {
                        jsonObj.items.each {oneItem ->
                            if('jobDone' in oneItem) {
                                String jobDone = oneItem['jobDone']
                                m_aasdk.Log.Trace("jobDone = ${jobDone}")
                                toRet = Boolean.parseBoolean(jobDone)
                            }
                            if('state' in oneItem) {
                                String jobState = oneItem['state']
                                m_aasdk.Log.Trace("jobState = ${jobState}")
                            }
                            /*
                            if('vmware' in oneItem && 'folderPath' in oneItem['vmware']) {
                                String toCheck = oneItem['vmware']['mor'].toString()
                                String folderPath = oneItem['vmware']['folderPath'].toString()
                                m_aasdk.Log.Trace("mor = ${toCheck} uuid: ${oneItem['uuid']['uuid']} name: ${oneItem['vmware']['name']} folder: ${oneItem['vmware']['folderPath']}")
                                if(null != toCheck && folderPath != null && toCheck == vmMOR && folderPath.endsWith(vmFolder)) {
                                    vmGuid = oneItem['uuid']['uuid']
                                    discoveredVmName = oneItem['vmware']['name']
                                }
                            }
                            */
                        }
                    }
                } catch(e) {
                    throw new Exception("Exception parsing ${textResponse} as Json: ${e}")
                }
            }
        }
        return toRet
    }

    boolean cloneVmFromTintriSnapshotId(String snapshotId, String datastoreFqdn, String destVmPrefix, String destVCenterFqdn, String destClusterName, String destFolderStructure) {
        String destFolderName = destFolderStructure
        if(destFolderStructure.contains('/')) {
            destFolderName = destFolderStructure.tokenize('/')[-1]
        }
        String clusterMoRef = null
        if(!StringUtils.isEmpty(destClusterName)) {
            def asdf = m_vCenter.getComputeResource(destClusterName)
            clusterMoRef = asdf.getMOR().val.toString()
            m_aasdk.Log.Info("clusterMoRef = ${clusterMoRef}")
        }
        String folderRef = m_vCenter.getFolderManagedObjectReference(destFolderName)
        if(StringUtils.isEmpty(folderRef)) {
            Folder destFolderObj = m_vCenter.createFolderStructure(destFolderStructure)
            folderRef = VSphereBase.getManagedObjectReferenceFromFolder(destFolderObj)
            //folderRef = m_vCenter.getFolderManagedObjectReference(destFolderName)
        }
        String actualClonePayload = m_aasdk.Helper.getTintriClonePayload(false, snapshotId, datastoreFqdn, destVmPrefix, destVCenterFqdn, clusterMoRef, folderRef)
        m_aasdk.Log.Info("Tintri Clone payload: ${actualClonePayload}")
        return doVmClone(actualClonePayload, datastoreFqdn)
    }

    // TODO: Support destCluster and destFolderName
    boolean cloneVmFromVSphereFolderAndName(String sourceVmName, String sourceVmFolder, String datastoreFqdn, String destVmPrefix, String destVCenterFqdn, String destClusterName, String destFolderName) {
        String vmGuid = getVmGuid(sourceVmName, sourceVmFolder)
        m_aasdk.Log.Trace("vmGuid = ${vmGuid}")

        String clusterMoRef = null
        if(!StringUtils.isEmpty(destClusterName)) {
            def asdf = m_vCenter.getComputeResource(destClusterName)
            clusterMoRef = asdf.getMOR().val.toString()
            m_aasdk.Log.Info("clusterMoRef = ${clusterMoRef}")
        }
        String folderRef = m_vCenter.getFolderManagedObjectReference(destFolderName)
        if(StringUtils.isEmpty(folderRef)) {
            Folder destFolderObj = m_vCenter.createFolderStructure("zCDAImages" + "/" + destFolderName)
            folderRef = VSphereBase.getManagedObjectReferenceFromFolder(destFolderObj)
            //folderRef = m_vCenter.getFolderManagedObjectReference(destFolderName)
        }

        String actualClonePayload = m_aasdk.Helper.getTintriClonePayload(true, vmGuid, datastoreFqdn, destVmPrefix, destVCenterFqdn, clusterMoRef, folderRef)
        return doVmClone(actualClonePayload, datastoreFqdn)
    }

    static boolean doAuthForDatastore(String datastoreFqdn) {
        String sessionTokenKey = datastoreFqdn.tokenize(".")[0]
        sessionTokenKey = sessionTokenKey.toLowerCase()
        String datastoreUrl = "https://${datastoreFqdn.toLowerCase()}/api/v310"
        if(!StringUtils.isEmpty(sessionTokenKey) && StringUtils.isEmpty(m_aasdk.Config.tintriSessionIDs[sessionTokenKey])) {
            return authenticate(datastoreUrl, sessionTokenKey)
        }
        return true
    }

    static private boolean doVmClone(String payload, String datastoreFqdn) {
        String sessionTokenKey = datastoreFqdn.tokenize(".")[0]
        sessionTokenKey = sessionTokenKey.toLowerCase()
        //authenticate(sessionTokenKey)

        String datastoreUrl = "https://${datastoreFqdn.toLowerCase()}/api/v310"
        if(!StringUtils.isEmpty(sessionTokenKey) && StringUtils.isEmpty(m_aasdk.Config.tintriSessionIDs[sessionTokenKey])) {
            authenticate(datastoreUrl, sessionTokenKey)
        }

        String cloneUrl = "${datastoreUrl}/vm"
        m_aasdk.Log.Debug("Clone url = ${cloneUrl}")
        m_aasdk.Log.Trace("payload = ${payload}")

        m_aasdk.Config.tintriSessionIDs.keySet().each {oneKey ->
            m_aasdk.Log.Trace("tintriSessionIDs.${oneKey} = ${m_aasdk.Config.tintriSessionIDs[oneKey]}")
        }
        //println "SessionID = ${m_aasdk.Config.tintriSessionIDs[sessionTokenKey]}"
        CloseableHttpResponse theResp = performPost(cloneUrl, payload, sessionTokenKey)

        //CloseableHttpResponse theResp = performPost(m_aasdk.Config.tintriTgcUrl + "/session/login", payload, sessionTokenToUse)
        //m_aasdk.Log.Info("FullResponse: ${theResp.toString()}")
        //HttpEntity theEnt = theResp.getEntity()
        //m_aasdk.Log.Trace("Resp: ${theEnt.toString()}")
        int totalSleep = 0
        if(null != theResp && 200 == theResp.getStatusLine().getStatusCode()) {
            String taskId = null
            String textResponse = EntityUtils.toString(theResp.getEntity(), Charset.forName("UTF-8"))
            m_aasdk.Log.Trace("textResponse = ${textResponse}")
            if(null != textResponse) {
                def jsonObj
                JsonSlurper json = new JsonSlurper(type: JsonParserType.LAX)
                try {
                    jsonObj = json.parseText(textResponse)
                    taskId = jsonObj['uuid']['uuid']
                } catch (Exception ignore) {
                } finally {}
            }
            //return true
            while(taskId != null && !taskIsDone(taskId) && totalSleep <= 60000) {
                totalSleep += 2500
                Thread.sleep(2500)
            }
            return true
        }

        return false
    }

    static boolean createTintriSnapshotFromVmGuidList(String datastoreName, ArrayList<String> vmstoreTintriUuids, String snapshotName, boolean crashConsistent = true) {
        String actualSnapshotPayload = m_aasdk.Helper.getTintriSnapshotCreationPayload(vmstoreTintriUuids, snapshotName, crashConsistent)
        return createTintriSnapshot(datastoreName, actualSnapshotPayload)
    }

    static boolean createTintriSnapshotFromVmGuid(String datastoreName, String vmstoreTintriUuid, String snapshotName, boolean crashConsistent = true) {
        ArrayList<String> uuids = new ArrayList<String>()
        uuids.add(vmstoreTintriUuid)
        String actualSnapshotPayload = m_aasdk.Helper.getTintriSnapshotCreationPayload(uuids, snapshotName, crashConsistent)

        return createTintriSnapshot(datastoreName, actualSnapshotPayload)
    }

    private static boolean createTintriSnapshot(String datastoreName, String actualSnapshotPayload) {
        String datastoreFqdn = datastoreName + ".beaeng.mfeeng.org"
        String sessionTokenKey = datastoreName.toLowerCase()
        //sessionTokenKey = sessionTokenKey.toLowerCase()
        //authenticate(sessionTokenKey)

        String datastoreUrl = "https://${datastoreFqdn.toLowerCase()}/api/v310"
        if(!StringUtils.isEmpty(sessionTokenKey) && StringUtils.isEmpty(m_aasdk.Config.tintriSessionIDs[sessionTokenKey])) {
            authenticate(datastoreUrl, sessionTokenKey)
        }

        String createSnapshotUrl = "https://${datastoreFqdn.toLowerCase()}/api/v310/snapshot"
        m_aasdk.Log.Debug("Snapshot url = ${createSnapshotUrl}")
        m_aasdk.Log.Trace("payload = ${actualSnapshotPayload}")

        m_aasdk.Config.tintriSessionIDs.keySet().each {oneKey ->
            m_aasdk.Log.Trace("tintriSessionIDs.${oneKey} = ${m_aasdk.Config.tintriSessionIDs[oneKey]}")
        }
        //println "SessionID = ${m_aasdk.Config.tintriSessionIDs[sessionTokenKey]}"
        CloseableHttpResponse theResp = performPost(createSnapshotUrl, actualSnapshotPayload, sessionTokenKey)

        //CloseableHttpResponse theResp = performPost(m_aasdk.Config.tintriTgcUrl + "/session/login", payload, sessionTokenToUse)
        //m_aasdk.Log.Info("FullResponse: ${theResp.toString()}")
        //HttpEntity theEnt = theResp.getEntity()
        //m_aasdk.Log.Trace("Resp: ${theEnt.toString()}")
        String textResponse = EntityUtils.toString(theResp.getEntity(), Charset.forName("UTF-8"))
        m_aasdk.Log.Trace("textResponse = ${textResponse}")

        int totalSleep = 0
        if(null != theResp && 200 == theResp.getStatusLine().getStatusCode()) {
            String taskId = null
            if(null != textResponse) {
                def jsonObj
                JsonSlurper slurper = new JsonSlurper(type: JsonParserType.LAX)
                try {
                    jsonObj = slurper.parseText(textResponse)
                    taskId = jsonObj['uuid']['uuid']
                } catch (Exception ignore) {
                } finally {}
            }
            //return true
            while(taskId != null && !taskIsDone(taskId) && totalSleep <= 60000) {
                totalSleep += 2500
                Thread.sleep(2500)
            }
            return true
        }

        return false
    }

    static String getSnapshotGuid(String vmGuid, String snapshotName, String datastoreFqdn) {
        String locationLower = datastoreFqdn.toLowerCase()
        String snapshotUuid = null
        String getGuidUrl = m_tintriCreds.getHostname() + "/snapshot?vmUuid=${vmGuid}"
        if(!StringUtils.isEmpty(snapshotName)) {
            getGuidUrl += "&name=${snapshotName}"
        }
        m_aasdk.Log.Info("getGuidUrl = ${getGuidUrl}")
        CloseableHttpResponse response = performGet(getGuidUrl)
        if(200 == response.getStatusLine().getStatusCode()) {
            String textResponse = EntityUtils.toString(response.getEntity(), Charset.forName("UTF-8"))
            m_aasdk.Log.Trace("textResponse = ${textResponse}")
            if(null != textResponse) {
                def jsonObj
                JsonSlurper json = new JsonSlurper(type: JsonParserType.LAX)
                try {
                    jsonObj = json.parseText(textResponse)
                    if(null != jsonObj && 'items' in jsonObj) {
                        jsonObj.items.each {oneItem ->
                            if('description' in oneItem && snapshotName == oneItem['description'] && 'location' in oneItem && locationLower == oneItem['location'].toString().toLowerCase()) {
                                snapshotUuid = oneItem['uuid']['uuid']
                            }
                            /*
                            if('vmware' in oneItem && 'folderPath' in oneItem['vmware']) {
                                String toCheck = oneItem['vmware']['mor'].toString()
                                String folderPath = oneItem['vmware']['folderPath'].toString()
                                m_aasdk.Log.Trace("mor = ${toCheck} uuid: ${oneItem['uuid']['uuid']} name: ${oneItem['vmware']['name']} folder: ${oneItem['vmware']['folderPath']}")
                                if(null != toCheck && folderPath != null && toCheck == vmMOR && folderPath.endsWith(vmFolder)) {
                                    vmGuid = oneItem['uuid']['uuid']
                                    discoveredVmName = oneItem['vmware']['name']
                                }
                            }
                            */
                        }
                    }
                } catch(e) {
                    throw new Exception("Exception parsing ${textResponse} as Json: ${e}")
                }
            }
        }
        m_aasdk.Log.Debug("snapshotUuid = ${snapshotUuid}")
        return snapshotUuid
    }
    //https://ede-tintrigc1.beaeng.mfeeng.org/api/v310/snapshot?vmUuid=2C3E8AFB-C887-C3E5-17E7-8C1D7DF1E40A-VIM-00000000000872EE&name=jdaiker-test-20180822

}
