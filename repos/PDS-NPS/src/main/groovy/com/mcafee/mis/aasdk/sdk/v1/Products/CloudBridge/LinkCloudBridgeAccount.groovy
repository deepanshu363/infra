package com.mcafee.mis.aasdk.sdk.v1.Products.CloudBridge

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommand
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Link ePO CloudBridge account
 * @version 1
 */
class LinkCloudBridgeAccount extends AASDKHttpServlet {
    /**
     * POST /CloudBridge/LinkCloudBridgeAccount
     * Note: Should work for both On-premises ePO and MVision ePO
     *
     * @param ePOType (Optional)(String) "onprem" or "mvision" (Default = "onprem")
     * @param CloudbridgeUsername
     * @param CloudbridgePassword
     * @param CloudbridgenewIAMCID
     * @param CloudbridgenewIAMURL
     * @param CloudbridgenewIRSURL
     * @param CloudbridgenewUAMURL
     * @param CloudbridgenewMVISIONSSOIssuer (Optional)
     * @param CloudbridgenewMVISIONSSOSignInURL (Optional)
     * @param CloudbridgenewTPSURL (Optional)
     * @return boolean
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        boolean result = false

        Map params = AASDKService.getParamsAndRequestBody(req)
        String ePOType = AASDKService.getStringParam(params, "ePOType", "onprem").toLowerCase()
        String CloudbridgeUsername = AASDKService.getStringParam(params, "CloudbridgeUsername", null)
        String CloudbridgePassword = AASDKService.getStringParam(params, "CloudbridgePassword", null)
        String CloudbridgenewIAMCID = AASDKService.getStringParam(params, "CloudbridgenewIAMCID", null)
        String CloudbridgenewIAMURL = AASDKService.getStringParam(params, "CloudbridgenewIAMURL", null)
        String CloudbridgenewIRSURL = AASDKService.getStringParam(params, "CloudbridgenewIRSURL", null)
        String CloudbridgenewUAMURL = AASDKService.getStringParam(params, "CloudbridgenewUAMURL", null)
        String CloudbridgenewMVISIONSSOIssuer = AASDKService.getStringParam(params, "CloudbridgenewMVISIONSSOIssuer", null)
        String CloudbridgenewMVISIONSSOSignInURL = AASDKService.getStringParam(params, "CloudbridgenewMVISIONSSOSignInURL", null)
        String CloudbridgenewTPSURL = AASDKService.getStringParam(params, "CloudbridgenewTPSURL", null)

        // Validate required parameters
        if(null == ePOType || null == CloudbridgeUsername || null == CloudbridgePassword || null == CloudbridgenewIAMCID || null == CloudbridgenewIAMURL || null == CloudbridgenewIRSURL || null == CloudbridgenewUAMURL) {
            status = HttpStatus.ORDINAL_400_Bad_Request
        }
        def roleType
        if(ePOType == "onprem") {
            roleType = Constants.ROLE_TYPE.EPO
        } else {
            roleType = Constants.ROLE_TYPE.MVISION_EPO
        }
        MachineData epoMachine =  AASDKService.getOSLayer().getMachineDatasByRole(roleType).get(0)
        EPORemoteCommands remoteCommands = new EPORemoteCommands(AASDKService.AASDK, epoMachine.hostName)

        // Update IAM Configuration
        Map inputParams = [:]
        inputParams.put("RemoteCommand", "cloudbridge.updateIAMConfig")
        inputParams.put("newIAMCID", CloudbridgenewIAMCID)
        inputParams.put("newIAMURL", CloudbridgenewIAMURL)
        inputParams.put("newIRSURL", CloudbridgenewIRSURL)
        inputParams.put("newUAMURL", CloudbridgenewUAMURL)
        if(CloudbridgenewMVISIONSSOIssuer != null) { inputParams.put("newMVISIONSSOIssuer", CloudbridgenewMVISIONSSOIssuer) }
        if(CloudbridgenewMVISIONSSOSignInURL != null) { inputParams.put("newMVISIONSSOSignInURL", CloudbridgenewMVISIONSSOSignInURL) }
        if(CloudbridgenewTPSURL != null) { inputParams.put("newTPSURL", CloudbridgenewTPSURL) }
        result = updateIAMConfiguration(AASDKService.AASDK, remoteCommands, inputParams)

        // Link CloudBridge account
        result &= linkCloudBridgeUser(AASDKService.AASDK, remoteCommands, CloudbridgeUsername, CloudbridgePassword)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.CloudBridge.updateIAMConfiguration
     *
     * @param aasdk
     * @param remoteCommands
     * @param inputParams
     *
     * @return boolean
     */
    static boolean updateIAMConfiguration(Core aasdk, EPORemoteCommands remoteCommands, Map<String,String> inputParams) {
        AResult theResult = remoteCommands.Run(inputParams)
        if(theResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            aasdk.Log.Info("updateIAMConfiguration Succeeded: ${theResult.result.toString()}")
            return true
        } else {
            aasdk.Log.Info("updateIAMConfiguration Failed: ${theResult.result.toString()}")
            return false
        }
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.CloudBridge.linkCloudBridgeUser
     *
     * @param aasdk
     * @param remoteCommands
     * @param username
     * @param password
     *
     * @return boolean
     */
    boolean linkCloudBridgeUser(Core aasdk, EPORemoteCommands remoteCommands, String username, String password) {
        String response = null
        def epoConnector = remoteCommands.getConnectorService()
        HashMap params = [:]
        params.clear()
        params.put("username", username)
        params.put("password", password)
        params.put("confirmPassword", password)
        // Linking account under Epo/Server settings/MVision Cloud Bridge
        try {
            aasdk.Log.Info("Posting to /CloudBridge2/saveCloudbridgeSettings.do")
            params.each {k, v -> aasdk.Log.Info(" map values are ${k}:${v}")}
            try {
                epoConnector.setExpectedHTTPResponseCode(302)
                response = epoConnector.executePostRequest("/CloudBridge2/saveCloudbridgeSettings.do", params)
            } catch(AssertionError ex) {
                // if the required settings already exists in the epo then the expected response code is 200
                // hence handling the error here
                aasdk.Log.Info("Error setExpectedHTTPResponseCode(302) required cloud bridge settings exists")
            }
            aasdk.Log.Trace(response)
            if(response && response.contains("errorMessage_container")) {
                aasdk.Log.Error( "Posting to /CloudBridge2/saveCloudbridgeSettings.do failed with errors: ${response.toString()}")
                return false
            }
        } catch(Exception e) {
            aasdk.Log.Debug("output from exception is " + e.getMessage())
            if(!e.getMessage().equalsIgnoreCase("Unexpected HTTP Response status:302")) {
                aasdk.Log.Error(e.message)
                return false
            }
        }
        return isCloudBridgeLinked(aasdk, remoteCommands)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.CloudBridge.isCloudBridgeLinked
     *
     * @param aasdk
     * @param remoteCommands
     *
     * @return boolean
     */
    boolean isCloudBridgeLinked(Core aasdk, EPORemoteCommands remoteCommands) {
        def epoConnector = remoteCommands.getConnectorService()
        String response = null
        boolean toReturn = true
        HashMap params = [:]
        try {
            aasdk.Log.Info("GET /CloudBridge2/refreshRegistrationStatus.do")
            epoConnector.setExpectedHTTPResponseCode(200)
            response = epoConnector.executeRequest("/CloudBridge2/refreshRegistrationStatus.do", params)

            if(response) {
                aasdk.Log.Info(response.toString())
                if(!response.toString().contains("This server is linked")) {
                    aasdk.Log.Trace("Cloudbridge link status: Unlinked...")
                    toReturn = false
                } else {
                    aasdk.Log.Trace("Cloudbridge link status: Linked...")
                }
            } else {
                aasdk.Log.Trace("Failed to get response while checking cloudbridge link status.")
                toReturn = false
            }
        } catch(Throwable e) {
            aasdk.Log.Warn("Error occured while checking cloudbridge link status.")
            aasdk.Log.Warn("Output from Throwable error: " + e.getMessage())
            toReturn = false
        }
        return toReturn
    }
}
