package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.applications.MvisionEPO_Tenant
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AASDKRESTClient
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import groovyx.net.http.ContentType
import groovyx.net.http.HttpResponseDecorator

import javax.net.ssl.HttpsURLConnection
import groovy.json.JsonSlurper


/**
 * Solid core task creation
 */
class Solidcore extends Extension {
    Solidcore(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        boolean toReturn = true
        if (m_aasdk.Config.isOnPrem()){
            ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
            ePOMachines.each {singleEPO ->
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
                m_aasdk.Log.Info("Setting Solidcore values on ePO ${singleEPO.name}")
                String extensions = remoteCommands.ExtensionList().result.toString()
                if(extensions.contains("Solidcore") && singleEPO.getRole() == Constants.ROLE_TYPE.EPO) {

                    if(!remoteCommands.setSolidcoreLicense()) {
                        m_aasdk.Log.Warn("Solidcore license set failed.")
                        toReturn = false
                        return false
                    }

                    if(!remoteCommands.createSolidificationTask()) {
                        m_aasdk.Log.Warn("Solidification Task creation failed.")
                        toReturn = false
                        return false
                    }

                    if(!remoteCommands.createSCBUMTask()) {
                        m_aasdk.Log.Warn("SC: Begin Update Mode task creation failed.")
                        toReturn = false
                        return false
                    }

                    if(!remoteCommands.createSCEUMTask()) {
                        m_aasdk.Log.Warn("SC: End Update Mode task creation failed.")
                        toReturn = false
                        return false
                    }

                    m_aasdk.Log.Trace("Sleeping 60 seconds to allow SQL activity to complete, since we have seen deadlocks due to this")
                    Thread.sleep(Constants.secondsToMilliseonds(60))
                }
                }
        }
        else{
            m_aasdk.Log.Warn("Skipping solidcore Configure(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        return toReturn
    }

    boolean doMVisionConfigure() {
        boolean toReturn = true
        ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.MVISION_EPO)
        ePOMachines.each {singleEPO ->
            for(int i=0; i < m_aasdk.Config.getNumberOfTenants() && toReturn; i++) {
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, false, m_aasdk.Config.getMVisionTenantUserName(i+1), m_aasdk.Config.getMVisionTenantPassword(i+1), appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)
                m_aasdk.Log.Info("Configuring Solidcore for Mvsiion ePO ${singleEPO.name}")

                /*Integer tenant = 1
                String type = 'id'
                String linkResult= remoteCommands.linkCloudbridgeTenant(type, tenant)
                if(!linkResult.toString().toLowerCase().contains("linked")) {
                    m_aasdk.Log.Warn("linkCloudbridgeTenant: linkCloudbridgeTenant failed for entries: type: ${type}, tenant: ${tenant}.")
                    toReturn = false
                    return false
                }*/

                String entries = "tacc.service.url,https://api-tacc.preprod.manage.trellix.com/tacc-service/graphql&obfuscate=OBFUSCATED"
                if(!remoteCommands.runPopulateServerPropertiesCmd(entries)) {
                    m_aasdk.Log.Warn("PopulateServerPropertiesCmd: PopulateServerPropertiesCmd failed for entries: ${entries}.")
                    toReturn = false
                    return false
                }

                entries = "tacc.reputation.service.url,https://api-tacc.preprod.manage.trellix.com/tacc-reputation/graphql&obfuscate=OBFUSCATED"
                if(!remoteCommands.runPopulateServerPropertiesCmd(entries)) {
                    m_aasdk.Log.Warn("PopulateServerPropertiesCmd: PopulateServerPropertiesCmd failed for entries: ${entries}.")
                    toReturn = false
                    return false
                }

                entries = "entries=tacc.graphql.connection.timeout,5&obfuscate=OBFUSCATED"
                if(!remoteCommands.runPopulateServerPropertiesCmd(entries)) {
                    m_aasdk.Log.Warn("PopulateServerPropertiesCmd: PopulateServerPropertiesCmd failed for entries: ${entries}.")
                    toReturn = false
                    return false
                }

                m_aasdk.Log.Info("TACC Trial License")
                String tenantName = m_aasdk.Config.getMVisionTenantUserName(i+1)
                boolean trialStatus = activateSolidcoreTrial(tenantName)
                if(trialStatus){
                    m_aasdk.Log.Info("Activated TACC Trial License")
                } else {
                    m_aasdk.Log.Warn("Failed to activate TACC Trial License")
                }

                m_aasdk.Log.Trace("Sleeping 60 seconds to allow SQL activity to complete, since we have seen deadlocks due to this")
                Thread.sleep(Constants.secondsToMilliseonds(60))

            }
        }
    }

    boolean activateSolidcoreTrial(String tenantName) {


        boolean success = true
        // Create Trial
        String body = "\t{\n" +
                "\t  \"FirstName\": \"${m_aasdk.Config.getMvisionPodName().toLowerCase()}\",\n" +
                "\t  \"LastName\": \"pod\",\n" +
                "\t  \"CompanyName\":\"Trellix\",\n" +
                "\t  \"Email\":\"${tenantName}\",\n" +
                "\t  \"CountryCode\":\"US\",\n" +
                "\t  \"PartitionId\":\"${m_aasdk.Config.getMvisionPodName().toLowerCase()}${m_aasdk.Config.getMvisionPodPartition()}\",\n" +
                "\t  \"ProductSkus\":[ \"MSP-TACTRIAL-AA\" ],\n" +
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
            String token = "QVJESTExdGVKbzFpZlVxV2JPajFJVWExcDp5UmFGMW53Ukl2WFNXcnRUaUt6bHRTV3F0"

            String bearerToken = null

            AASDKRESTClient restClient = new AASDKRESTClient(tokenUrl,m_aasdk.Config.getInternalProxy(),m_aasdk.Config.getInternalProxyPort(),"http",true, ContentType.URLENC )
            restClient.headers['Authorization'] = "Basic ${token}"
            HttpResponseDecorator resp = (HttpResponseDecorator) restClient.post([:])
            if(resp.isSuccess()){
                if(resp.getData().size() > 0 && resp.getData().keySet().size() > 0) {
                    def slurper = new JsonSlurper().parseText(resp.getData().keySet()[0].toString())
                    bearerToken = slurper.getAt("access_token").toString()
                    if(bearerToken != null && bearerToken.size() > 0){
                        m_aasdk.Log.Trace("token received from ${tokenUrl}")
                    }
                }
            }
            if(bearerToken == null){
                m_aasdk.Log.Error("failed to get to get token from ${tokenUrl}")
            }

            //TODO Refactor the below http request to a cleaner method
            httpConnection = appLayer.appLayerHelper.proxiedHttpsConnection(url)
            httpConnection.setReadTimeout(20 * 10000)
            httpConnection.setRequestMethod("POST");
            httpConnection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            httpConnection.setRequestProperty("Content-Type", "application/json")
            httpConnection.setRequestProperty("Authorization", "Bearer " + bearerToken)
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
                m_aasdk.Log.Info("output from tenant TACC License creation is " + output)
                if(output.contains("Success")){
                    success = true
                    m_aasdk.Log.Info("We could successfully create the TACC tenant License${tenantName}")
                } else {
                    m_aasdk.Log.Error("We couldn't create the TACC tenant License")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.TENANTCREATION,tenantName)
                }
            }
        }
        catch(Exception ex) {
            sleep(1000) //10 second sleep , we can see if this is needed
            m_aasdk.Log.Error("Failed to create TACC License: ${ex.message}")
            success = false
        }
        finally {
            if(br){
                br.close()
            }
            if(httpConnection){
                httpConnection.disconnect()
            }
        }

        return success

    }
}
