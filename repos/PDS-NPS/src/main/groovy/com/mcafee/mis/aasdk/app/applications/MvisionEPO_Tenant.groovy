package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerHelper
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AASDKRESTClient
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper
import groovyx.net.http.ContentType
import groovyx.net.http.HttpResponseDecorator

import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import com.google.gson.JsonObject
import java.security.SecureRandom


class MvisionEPO_Tenant extends Application {

    String localGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")
   // String tenantName = "${m_aasdk.Config.getMvisionPodName().toLowerCase()}@npe-test.com"

    //String tenantName = "${m_aasdk.Config.getMvisionTenantUserName()}"

    MvisionEPO_Tenant(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        m_aasdk.Log.Debug("Inside the Mvision tenant class")

    }
    AppLayerHelper appLayerHelper = new AppLayerHelper(m_aasdk, appLayer.getOSLayer(), false, false)

    boolean createTenantInGivenPod(String tenantName, String productSkus = "MSP-MVTRIAL-AA") {
        boolean success = false

        String body = "\t{\n" +
                "\t  \"FirstName\": \"${m_aasdk.Config.getMvisionPodName().toLowerCase()}\",\n" +
                "\t  \"LastName\": \"${m_aasdk.Config.getMvisionPodName().toLowerCase()}\",\n" +
                "\t  \"CompanyName\":\"${m_aasdk.Config.getMvisionPodName().toLowerCase()}Company\",\n" +
                "\t  \"Email\":\"${tenantName}\",\n" +
                "\t  \"CountryCode\":\"US\",\n" +
                "\t  \"PartitionId\":\"${m_aasdk.Config.getMvisionPodName().toLowerCase()}${m_aasdk.Config.getMvisionPodPartition()}\",\n" +
                "\t  \"ProductSkus\":[ ${productSkus} ],\n" +
                "\t  \"CultureCode\":\"en-US\",\n" +
                "\t  \"OrderSource\":\"TrialSignup\"\n" +
                "\t}\n" +
                "\t"

        BufferedReader br
        HttpsURLConnection httpConnection
        try {
            m_aasdk.Log.Info("tenant name is ${tenantName}")
            URL url = new URL("https://bpsapis.preprod.manage.trellix.com/Trial/CreateTrial");

            m_aasdk.Log.Debug("Attempting to get token required for CreateTrial endpoint API")
            String tokenUrl = "https://preprod.iam.cloud.trellix.com/iam/v1.0/token?grant_type=client_credentials&scope=bps.tnt.c"
            String clientId = "" //clientId_REMOVED
            String clientSecret = "" //clientSecret_REMOVED
            String token = getToken(tokenUrl,clientId,clientSecret)
            int maxAttempts = 3
            int attempts = 1
            while(token == null && attempts < maxAttempts ){
                m_aasdk.Log.Debug("Attempting to get token required for CreateTrial endpoint API failed, retrying attempt ${attempts} of ${maxAttempts}")
                token = getToken(tokenUrl,clientId,clientSecret)
                maxAttempts++
            }

            if(token == null){
                m_aasdk.Log.Error("failed to get token requried for CreateTrail endpoint API")
                return false
            }

            //TODO Refactor the below http request to a cleaner method
            httpConnection = appLayerHelper.proxiedHttpsConnection(url)
            httpConnection.setReadTimeout(20 * 10000)
            httpConnection.setRequestMethod("POST");
            httpConnection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            httpConnection.setRequestProperty("Content-Type", "application/json")
            httpConnection.setRequestProperty("Authorization", "Bearer " + token)
            httpConnection.setDoOutput(true)

            OutputStream os = httpConnection.getOutputStream()
            os.write(body.getBytes("UTF-8"))
            os.close()

            m_aasdk.Log.Info("output" + httpConnection.getResponseCode())
            m_aasdk.Log.Info("output" + httpConnection.getResponseMessage())

            br = new BufferedReader(new InputStreamReader(
                    (httpConnection.getInputStream())))

            String output;
            System.out.println("Output from Server .... \n")
            while((output = br.readLine()) != null) {
                m_aasdk.Log.Info("output from tenant creation is " + output)
                if(output.contains("Success")){
                    success = true
                    m_aasdk.Log.Info("We could successfully create the tenant ${tenantName}")
                } else {
                    m_aasdk.Log.Error("We couldn't create the tenant")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.TENANTCREATION,tenantName)
                }
            }
        } catch(Exception ex) {
            sleep(1000) //10 second sleep , we can see if this is needed
            m_aasdk.Log.Error("Failed to create a tenant user: ${ex.message}")
            success = false
        }finally {
            if(br){
                br.close()
            }
            if(httpConnection){
                httpConnection.disconnect()
            }
        }
        m_aasdk.Log.Debug("Inside createTenantInGivenPod() is ${success}")
        return success
    }

    static String getToken(String uri, String clientId, String clientSecret) {
        String bearerToken = null

        AASDKRESTClient restClient = new AASDKRESTClient(uri,m_aasdk.Config.getInternalProxy(),m_aasdk.Config.getInternalProxyPort(),"http",true, ContentType.URLENC )
        String encodedStr = Base64.getEncoder().encodeToString(("${clientId}:${clientSecret}").getBytes("UTF-8"))
        restClient.headers['Authorization'] = "Basic ${encodedStr}"
        HttpResponseDecorator resp = (HttpResponseDecorator) restClient.post([:])
        if(resp.isSuccess()){
            if(resp.getData().size() > 0 && resp.getData().keySet().size() > 0) {
                def slurper = new JsonSlurper().parseText(resp.getData().keySet()[0].toString())
                bearerToken = slurper.getAt("access_token").toString()
                if(bearerToken != null && bearerToken.size() > 0){
                    m_aasdk.Log.Trace("token received from ${uri}")
                }
            }
        }
        if(bearerToken == null){
            m_aasdk.Log.Error("failed to get to get token from ${uri}")
        }
        return bearerToken
    }


    boolean activateTenantUser(ArrayList<String> tenantName, ArrayList<String> tenantPassword) {

        String bearerToken = null
        HttpsURLConnection conn

        m_aasdk.Log.Debug("Attempting to get token required for tenant activation endpoint API")
        String tokenUrl = "https://preprod.iam.cloud.trellix.com/iam/v1.0/token?grant_type=client_credentials&scope=automation:user:activate"
        String clientId = "z99XOxFRb82whUoWH9Ohh6N56"
        String clientSecret = "9jQ8A5zc31YnX2iXgtu4mUqNv"
        bearerToken = getToken(tokenUrl,clientId,clientSecret)
        int maxAttempts = 3
        int attempts = 1
        while(bearerToken == null && attempts < maxAttempts ){
            m_aasdk.Log.Debug("Attempting to get token required for tenant activation endpoint API failed, retrying attempt ${attempts} of ${maxAttempts}")
            bearerToken = getToken(tokenUrl,clientId,clientSecret)
            maxAttempts++
        }

        if(bearerToken == null){
            m_aasdk.Log.Error("failed to get token requried for CreateTrail endpoint API")
            return false
        }

        m_aasdk.Log.Info("calling activate ")
        if(activate(bearerToken,tenantName, tenantPassword)) {
            m_aasdk.Log.Info("Successfully activated the tenant created")
            return true
        } else {
            m_aasdk.Log.Info("We need to regenerate token and try again")
            return false
        }

    }

    boolean activate(String token, ArrayList<String> tenantNames, ArrayList<String> tenantPassword) {

        ArrayList<Thread> myThreads =  new ArrayList<Thread>()
        //ArrayList<String> myResult = new ArrayList<String>()
        List myResult =  Collections.synchronizedList(new ArrayList())

        [tenantNames, tenantPassword].transpose().each {tenantName, tenantPass ->
            Thread oneThread = Thread.start({
                try {
                    def nullTrustManager = [
                            checkClientTrusted: {chain, authType ->},
                            checkServerTrusted: {chain, authType ->},
                            getAcceptedIssuers: {null}
                    ]

                    SSLContext sc = SSLContext.getInstance("SSL")
                    sc.init(null, [nullTrustManager as X509TrustManager] as TrustManager[], new SecureRandom())
                    HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory())

                    m_aasdk.Log.Debug("tenant name here is ${tenantName}")
                    URL url = new URL(
                            "https://preprod.uam.api.trellix.com/preprod/api/v1/users/${tenantName}/activate")

                    HttpsURLConnection conn = appLayerHelper.proxiedHttpsConnection(url)
                    conn.setRequestMethod("POST")
                    conn.setRequestProperty("Authorization",
                            "Bearer " + token)
                    conn.setRequestProperty("Content-Type",
                            "application/json charset=UTF-8")
                    conn.setRequestProperty("Accept",
                            "application/json")
                    conn.setDoOutput(true)
                    conn.setDoInput(true)
                    OutputStream os = conn.getOutputStream()
                    OutputStreamWriter osw = new OutputStreamWriter(os,
                            "UTF-8")

                    // Get json
                    JsonObject body = new JsonObject()
                    JsonObject jsonBody = new JsonObject()
                    jsonBody.addProperty("value", tenantPass)
                    body.add("password", jsonBody)

                    osw.write(body.toString())
                    osw.flush()
                    osw.close()
                    os.close()

                    BufferedReader reader = null

                    if(200 <= conn.getResponseCode()
                            && conn.getResponseCode() <= 299) {
                        reader = new BufferedReader(
                                new InputStreamReader(
                                        conn.getInputStream()))
                    } else {
                        reader = new BufferedReader(
                                new InputStreamReader(
                                        conn.getErrorStream()))
                    }

                    StringBuilder response = new StringBuilder()
                    String line
                    while((line = reader.readLine()) != null) {
                        response.append(line)
                    }
                    m_aasdk.Log.Info("output from the activate call is " + response.toString())
                    if(response && response.toString().contains("User does not Exist")) {
                        m_aasdk.Log.Info("We need to retry activating")
                    } else if(response && response.toString().contains("User password set")) {
                        m_aasdk.Log.Info("Activating tenant worked!")
                        myResult.add("${tenantName}: User password set")
                    }
                } catch(Exception ex) {
                    sleep(10000) //10 second sleep , we can see if this is needed
                    m_aasdk.Log.Error("Failed to activate a tenant user: ${ex.message}::::" + ex)
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.TENANTACTIVATION, tenantName)

                } finally {
                    m_aasdk.Log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }
        myThreads.each{
            it.join()
        }
        m_aasdk.Log.Info("myResult is " + myResult)
        if(myResult.size() == m_aasdk.getConfig().getNumberOfTenants()) {
            return true
        } else {
            return false
        }
    }
}