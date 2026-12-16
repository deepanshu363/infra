package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.appservers.FEServerBase
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.EpoData
import com.mcafee.mis.aasdk.common.MvisionData
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the list of ePO Urls and Login creds
 * @version 1
 */
class GetEpoUrls extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetEpoUrls
     *
     *
     * @return List of Urls and creds in json form { url: "", username: "", password: "", externalUrl: "", externalPassword: "", externalUsername: "", tenants: [ { username: "", password: "" } ], isCloud: boolean }
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        ArrayList<EpoData> epos

        epos = GetEpoUrlsAndCreds(AASDKService.getAASDK())
        JsonBuilder json = new JsonBuilder(epos)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())

    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetEpoUrlsAndCreds
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return ArrayList<com.mcafee.mis.aasdk.common.EpoData> containing machines listed in the json
     */
    public static ArrayList<EpoData> GetEpoUrlsAndCreds(Core aasdk) {
        // FIXME: Grab the port numbers from aasdk.Config somewhere...
        ArrayList<EpoData> epoDatas = new ArrayList<EpoData>()
        OSLayer os = AASDKService.getOSLayer()
        AppLayer appLayer = new AppLayer(aasdk)
        Credential mfsCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS)

        os.getMachineDatasByRole(Constants.ROLE_TYPE.EPO).each {
            String loginUrl = "https://${it.fqdn}:8443"
            epoDatas.add(new EpoData(loginUrl, mfsCreds.username, mfsCreds.password, false, it.role))
        }

        os.getMachinesByRole(Constants.ROLE_TYPE.ATDSERVER).each {
            Credential atdCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATDWeb)
            ArrayList<String> ipAddresses = it.getIpAddresses()
            String ipAddress=null
            ipAddresses.each { ip ->
                 if(ip.startsWith("10")){
                     ipAddress = ip
                 }
            }
            if (ipAddress) {
                String loginUrl = "https://${ipAddress}"
                epoDatas.add(new EpoData(loginUrl, atdCreds.username, atdCreds.password, false, it.role))
            }
        }

        FEServerBase.getFEServerRoles().each { Constants.ROLE_TYPE role ->
            os.getMachinesByRole(role).each {
                aasdk.Log.Trace("GetEpoUrls::GetEpoUrlsAndCreds resolving FEServer role ${role.getId()}")
                Credential feCreds = aasdk.Config.getCredentials(FEServerBase.getCredentialsType())
                ArrayList<String> ipAddresses = it.getIpAddresses()
                String ipAddress=null //
                ipAddresses.each { ip ->
                    if (Config.isValidIpv4Address(ip)) {
                        ipAddress = ip
                    }
                }
                if (ipAddress) {
                    int port = FEServerBase.getServerPortForRole(role, aasdk)
                    String loginUrl = "https://${ipAddress}"
                    if (port!=0)
                        loginUrl+=":${port}"

                    aasdk.Log.Trace("GetEpoUrls::GetEpoUrlsAndCreds loginUrl for role ${role.getId()} is ${loginUrl}")
                    epoDatas.add(new EpoData(loginUrl, feCreds.username, feCreds.password, false, role))
                } else {
                    aasdk.Log.Error("Error getting FE Server IP Address for role ${role.getId()}")
                }
            }
        }

        ArrayList<Credential> creds = new ArrayList<>()
        os.getMachinesByRole(Constants.ROLE_TYPE.MVISION_EPO).each {
            MvisionData mvisionData = new MvisionData(aasdk, appLayer)
            String mvisionEPOUrl = aasdk.getConfig().createMvisionEPOUrl()
            LinkedHashMap<String, String> mvisionTenantData = aasdk.getConfig().getMvisionTenantInfo()
            if(mvisionTenantData.isEmpty()) {
                mvisionTenantData = mvisionData.parseMvisionTenantOutput()
            }
            if(mvisionTenantData.isEmpty()) {
                return null
            }

            int index = 1
            mvisionTenantData.keySet().each {

                Credential cred = new Credential()
                cred.username = it
                cred.password = mvisionTenantData[it]
                cred.description = "T" + index.toString()
                creds.add(cred)
                index++
            }
            epoDatas.add(new EpoData(mvisionEPOUrl, null, null, null, creds, true, it.role, null, null))
        }

        return epoDatas
    }

}
