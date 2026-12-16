package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide credentials for the current POD environment
 * @version 1
 */
public class GetCredentials extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetCredentials
     *
     * @param credentialType - BPS,CLOUDBRIDGE,CORPZONE,DATABASE,DOMAIN,DXL,EMAIL,GLOBALDIRECTOR,INTEL,LINUX,MAC,MAR,MFS,MWG,NAI,TIE,ACTIVEDIRECTORY
     *
     * @return Credential object in json form { domain: "", hostname: "", username: "", password: "", rootUsername: "", rootPassword: "" }
     * @return 200 400(Bad Parameters)
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Credential creds = null

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String credentialType = AASDKService.getStringParam(params, "credentialType", null)
        if (null != credentialType) {
            try {
                Constants.CREDENTIAL_TYPE theCredType = Constants.CREDENTIAL_TYPE.valueOf(credentialType.toUpperCase())
                if(theCredType.hide && AASDKService.getAASDK().Config.getPodType() != Constants.POD_TYPE.CDA_ON_CDA)  {
                    // Asking for VSphere creds is a bad request
                    status = HttpStatus.ORDINAL_400_Bad_Request
                } else {
                    // Otherwise return what was requested
                    creds = GetCredentialsByType(AASDKService.getAASDK(), theCredType)

                    boolean activeDirIsPresent = AASDKService.AASDK.Config.getMachineInfosByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY).size() > 0
                    if(activeDirIsPresent) {
                        // What do we do differently here?
                        AASDKService.AASDK.Log.Info("ACTIVEDIRECTORY is present.  What do we do?")
                    } else {
                        if (theCredType == Constants.CREDENTIAL_TYPE.ACTIVEDIRECTORY ) {
                            AASDKService.AASDK.Log.Info("ACTIVEDIRECTORY creds were requested but no AD machines are in the POD. Returning DOMAIN creds instead.")
                            theCredType = Constants.CREDENTIAL_TYPE.DOMAIN
                            creds = GetCredentialsByType(AASDKService.AASDK, theCredType)
                        }
                    }
                    // don't return the root user and pass for domain creds
                    if (theCredType == Constants.CREDENTIAL_TYPE.DOMAIN) {
                        creds.rootPassword = null
                        creds.rootUsername = null
                    }

                }
            } catch (Exception ignore) {
                AASDKService.getAASDK().Log.Error("Unable to find CREDENTIAL_TYPE constant for '${credentialType}'")
                status = HttpStatus.ORDINAL_404_Not_Found
            }
        } else {
            status = HttpStatus.ORDINAL_400_Bad_Request
        }

        JsonBuilder json = new JsonBuilder(creds)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetCredentialsByType
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param credentialType - com.mcafee.mis.aasdk.common.Constants.CREDENTIAL_TYPE
     *
     * @return com.mcafee.mis.aasdk.common.Credential
     */
    public static Credential GetCredentialsByType(Core aasdk, Constants.CREDENTIAL_TYPE credentialType) {
        return aasdk.Config.getCredentials(credentialType)
    }
}
