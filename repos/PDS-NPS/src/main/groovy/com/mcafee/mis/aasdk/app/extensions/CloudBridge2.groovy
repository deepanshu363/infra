package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommand
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.os.Machine

import java.text.SimpleDateFormat

/**
 * CloudBridge2 configuration
 */
class CloudBridge2 extends Extension {
    CloudBridge2(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        boolean toReturn = true
        String response

        m_aasdk.Log.Info("CloudBridge2.doConfigure(): Running jsonConfig() first")
        toReturn = jsonConfig()

        Map params = [:]
        HashMap<String,String> messagesToReturn =  new HashMap<String,String>()
        ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
        ePOMachines.each {singleEPO ->
            m_aasdk.Log.Debug("CloudBridge2.doConfigure(): Setup CloudBridge2 tenant on ePO ${singleEPO.name}")
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
            EPORemoteCommand remoteCommand = new EPORemoteCommand(m_aasdk, singleEPO.name)
            def epoConnector = remoteCommands.getConnectorService()
            toReturn = true

            // Add retry logic around Tenant Linking
            boolean isLinked = false
            int attempt = 1

            while(!isLinked && attempt <= 3) {
                if(remoteCommand.updateIAMConfig()) {
                    m_aasdk.Log.Info("CloudBridgeIAMConfig: updateIAMConfig() true")
                } else {
                    m_aasdk.Log.Warn("CloudBridgeIAMConfig: updateIAMConfig() failed")
                    String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                    messagesToReturn.put(timeStamp," CloudBridge: updateIAMConfig() failed, Please configure manually")
                    appLayer.writePodBuildResultsFile(messagesToReturn)
                }
                // Giving some time after URLs get set so that log-in is more stable
                sleep(5000)
                if(m_aasdk.Config.EnableCloudbridgeTenantLinking()){
                    AResult aResult = linkCloudBridgeAccount(remoteCommands)
                    if(aResult.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Info("LinkCloudBridgeAccount: saveCloudbridgeSettings() true")
                    } else {
                        m_aasdk.Log.Warn("LinkCloudBridgeAccount: saveCloudbridgeSettings() failed with message ${aResult.message}")
                        String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                        messagesToReturn.put(timeStamp," CloudBridge: Linking Cloudbridge account failed, Please configure manually")
                        appLayer.writePodBuildResultsFile(messagesToReturn)
                    }
                }
                sleep(5000)
                if(m_aasdk.Config.EnableCloudbridgeTenantLinking()) {
                    m_aasdk.Log.Info("Confirm is cloud bridge is actually linked...")
                    if(isCloudBridgeLinked(remoteCommands)){
                        m_aasdk.Log.Info("Link confirmed...")
                        isLinked = true
                    } else {
                        attempt = attempt + 1
                        m_aasdk.Log.Info("Retry cloudbridge link... Attempt: "+attempt.toString())
                    }
                } else {
                    isLinked = true
                }
            }
        }
        return toReturn
    }

    boolean isCloudBridgeLinked(EPORemoteCommands remoteCommands) {
        def epoConnector = remoteCommands.getConnectorService()
        String response = null
        boolean toReturn = true
        HashMap params = [:]

        try {
            m_aasdk.Log.Debug("GET /CloudBridge2/refreshRegistrationStatus.do")
            epoConnector.setExpectedHTTPResponseCode(200)
            response = epoConnector.executeRequest("/CloudBridge2/refreshRegistrationStatus.do", params)

            if(response) {
                m_aasdk.Log.Trace(response.toString())
                if(!response.toString().contains("This server is linked")) {
                    m_aasdk.Log.Trace("Cloudbridge link status: Unlinked...")
                    toReturn = false
                } else {
                    m_aasdk.Log.Trace("Cloudbridge link status: Linked...")
                }
            } else {
                m_aasdk.Log.Trace("Failed to get response while checking cloudbridge link status.")
                toReturn = false
            }
        } catch(Throwable e) {
            m_aasdk.Log.Warn("Error occured while checking cloudbridge link status.")
            m_aasdk.Log.Warn("Output from Throwable error: " + e.getMessage())
            toReturn = false
        }

        return toReturn
    }

    AResult linkCloudBridgeAccount(EPORemoteCommands remoteCommands) {
        String response = null
        HashMap params = [:]

        def epoConnector = remoteCommands.getConnectorService()

        String Username
        String Password

        Username =  m_aasdk.Config.getWrapperParameters().get('EDR_CloudBridge_Username',
                m_aasdk.Config.getEDRCloudBridgeUsername())
        Password =  m_aasdk.Config.getWrapperParameters().get('EDR_CloudBridge_Password',
                m_aasdk.Config.getEDRCloudBridgePassword())

        params.clear()
        params.put("username", Username)
        params.put("password", Password)
        params.put("confirmPassword", Password)

        // Linking account under Epo/Server settings/MVision Cloud Bridge
        try {
            m_aasdk.Log.Debug("Posting to /CloudBridge2/saveCloudbridgeSettings.do")
            params.each {k, v -> m_aasdk.Log.Debug(" map values are ${k}:${v}")}
            try {
                epoConnector.setExpectedHTTPResponseCode(302)
                response = epoConnector.executePostRequest("/CloudBridge2/saveCloudbridgeSettings.do", params)
            } catch(AssertionError ex) {
                // if the required settings already exists in the epo then the expected response code is 200
                // hence handling the error here
                m_aasdk.Log.Info("Error setExpectedHTTPResponseCode(302) required cloud bridge settings exists")
            }
            m_aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                return new AResult(Constants.RESULT_TYPE.ERROR, "Posting to /CloudBridge2/saveCloudbridgeSettings.do failed with errors $response", null)
            }
        } catch(Exception e) {
            m_aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                m_aasdk.Log.Error(e.message)
                return new AResult(Constants.RESULT_TYPE.ERROR, e.message, null)
            }
        } finally {
            epoConnector.setExpectedHTTPResponseCode(200)
        }

        return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully Updated Cloudbridge settings", response)
    }
}
