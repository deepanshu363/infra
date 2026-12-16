package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.appservers.FEServerBase
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the list of credentials for the current POD environment
 * @version 1
 */
class GetPodCredentials extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetPodCredentials
     *
     * @return List of Credential objects in json form { domain: "", username: "", password: "", description: "" }
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        JsonBuilder json = new JsonBuilder(GetCredentials(AASDKService.getAASDK()))

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetCredentials
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return ArrayList<com.mcafee.mis.aasdk.common.Credential>
     */
    static ArrayList<Credential> GetCredentials(Core aasdk) {
        ArrayList<Credential> credentials = new ArrayList<Credential>()

        Credential currentCreds
        ArrayList<Credential> additionalCreds
        // Windows host
        currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)
        currentCreds.rootUsername = null
        currentCreds.rootPassword = null
        currentCreds.description = "Windows / Domain"
        credentials.add(currentCreds)

        additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.DOMAIN)
        if (null != additionalCreds) {
            additionalCreds.each{
                dc -> credentials.add(dc)
            }
        }

        if(aasdk.getConfig().getPodType() != Constants.POD_TYPE.MVISION_EPO_AWS) {
            // linux host
            currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX)
            currentCreds.description = "Linux"
            credentials.add(currentCreds)

            additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.LINUX)
            if (null != additionalCreds) {
                additionalCreds.each{
                    dc -> credentials.add(dc)
                }
            }
            // Mac host
            currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC)
            currentCreds.description = "Mac Intel"
            credentials.add(currentCreds)

            additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.MAC)
            if (null != additionalCreds) {
                additionalCreds.each{
                    dc -> credentials.add(dc)
                }
            }
            // Mac ARM VM
            currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MACARMVMADMIN)
            currentCreds.description = "Mac ARM"
            credentials.add(currentCreds)

            additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.MACARMVMADMIN)
            if (null != additionalCreds) {
                additionalCreds.each{
                    dc -> credentials.add(dc)
                }
            }
            // Mac ARM RustDesk connection
            currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MACARMRUSTDESK)
            currentCreds.description = "Mac ARM RustDesk"
            credentials.add(currentCreds)

            additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.MACARMRUSTDESK)
            if (null != additionalCreds) {
                additionalCreds.each{
                    dc -> credentials.add(dc)
                }
            }
        }

        // ePO (if the machine exists)
        // No need to query provisioning for a new IP here, so use getMachineDatasByRoleTypeEx()
        ArrayList<MachineData> ePOMachines = AASDKService.getOSLayer().getMachineDatasByRoleTypeEx(Constants.ROLE_TYPE.EPO)
        if(ePOMachines.size() > 0) {
            currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS)
            currentCreds.description = "ePO"
            currentCreds.url = "https://${ePOMachines[0].fqdn}:8443"
            credentials.add(currentCreds)

            additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.MFS)
            if (null != additionalCreds) {
                additionalCreds.each{
                    dc -> credentials.add(dc)
                }
            }
        }
        if(aasdk.getConfig().getPodType() != Constants.POD_TYPE.MVISION_EPO_AWS) {
            // SQL admin
            currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
            currentCreds.description = "SQL Server"
            credentials.add(currentCreds)

            additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.DATABASE)
            if (null != additionalCreds) {
                additionalCreds.each{
                    dc -> credentials.add(dc)
                }
            }
        }

        //ActiveDirectory creds
        ArrayList<AppLayerItem> activeDirectoryAppitems = aasdk.Config.getAppLayerItemsByName("ActiveDirectory")
        if (!activeDirectoryAppitems.isEmpty()) {
            currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ACTIVEDIRECTORY)
            currentCreds.includeRoot = true
            currentCreds.description = "Active Directory credentials"
            credentials.add(currentCreds)

            additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.ACTIVEDIRECTORY)
            if (null != additionalCreds) {
                additionalCreds.each{
                    dc -> credentials.add(dc)
                }
            }
        }

        ArrayList<MachineData> siemMachines = AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.SIEM)
        if(siemMachines.size() > 0) {
            currentCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.SIEM)
            currentCreds.description = "SIEM Server"
            currentCreds.url = "https://${siemMachines[0].ipAddress}"
            credentials.add(currentCreds)

            additionalCreds = aasdk.Config.getCredentialsFamily(Constants.CREDENTIAL_TYPE.SIEM)
            if (null != additionalCreds) {
                additionalCreds.each{
                    dc -> credentials.add(dc)
                }
            }
        }

        FEServerBase.getFEServerRoles().each { Constants.ROLE_TYPE feRole ->
            ArrayList<MachineData> feServerMachines = AASDKService.getOSLayer().getMachineDatasByRole(feRole)
            if(feServerMachines.size() > 0) {
                currentCreds = aasdk.Config.getCredentials(FEServerBase.getCredentialsType())
                currentCreds.description = FEServerBase.getServerDescriptionForRole(feRole, aasdk)
                String url = "https://${feServerMachines[0].ipAddress}"
                int port = FEServerBase.getServerPortForRole(feRole, aasdk)
                if (port!=0)
                    url+=":${port}"
                currentCreds.url = url
                credentials.add(currentCreds)

                additionalCreds = aasdk.Config.getCredentialsFamily(FEServerBase.getCredentialsType())
                if (null != additionalCreds) {
                    additionalCreds.each{
                        dc -> credentials.add(dc)
                    }
                }
            }
        }

        return credentials
    }
}
