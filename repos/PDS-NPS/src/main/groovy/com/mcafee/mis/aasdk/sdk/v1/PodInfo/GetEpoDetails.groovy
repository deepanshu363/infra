package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.EpoData
import com.mcafee.mis.aasdk.common.MvisionData
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Provide the list of ePO Urls and Login creds for the auto generated email in ePortal
 * @version 1
 */
class GetEpoDetails extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetEpoDetails
     *
     *
     * @return List of Urls and creds in json form { url: "", username: "", password: "", isCloud: boolean }
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        ArrayList<EpoData> epos

        epos = GetEpoLoginDetails(AASDKService.getAASDK())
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
    public static ArrayList<EpoData> GetEpoLoginDetails(Core aasdk) {
        // FIXME: Grab the port numbers from aasdk.Config somewhere...
        ArrayList<EpoData> epoDatas = new ArrayList<EpoData>()
        OSLayer os = AASDKService.getOSLayer()
        AppLayer appLayer = new AppLayer(aasdk)
        Credential mfsCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS)
        ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
        ArrayList<Machine> dbMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DATABASE)
        String version = ""
        String ePOInstallParams = aasdk.Helper.getDefaultEpoInstallParams(aasdk.Config, mfsCreds, dbMachines.get(0), ePOMachines.get(0), aasdk.Config.getePOLicense())

        os.getMachineDatasByRole(Constants.ROLE_TYPE.EPO).each {
            String loginUrl = "https://${it.fqdn}:8443"
            version = aasdk.Config.getEpoVersion(it.hostName)
            epoDatas.add(new EpoData(loginUrl, mfsCreds.username, mfsCreds.password, false, it.role, version, ePOInstallParams))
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
