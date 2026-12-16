package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Created by psankara on 1/23/2018.
 */
class GetActiveDirectoryDomainName extends AASDKHttpServlet {
    /**
     * GET /PodDeployment/GetActiveDirectoryDomainName
     * http://localhost:7071/v1/PodInfo/GetActiveDirectoryDomainName?hostName=MYHOST
     *
     * @return Domain name created by Active Directory script in the server
     * @return 200
     */
    /**
     * GET /PodInfo/GetActiveDirectoryDomainName
     *
     * @param NONE -
     *
     * @return Map with ActiveDirectoryDomainNames as key and  host and domain names as key:value pair, for ex: "ActiveDirectoryDomainNames": {
     "9502K12R201": "9502K12R201cda.int",
     "9502K1601": "9502K1601cda.int",
     "9502K1602": "9502K1602cda.int"}
     * @return 200
     */

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        def domainNameHostNamePair = [:]

        domainNameHostNamePair= GetActiveDirectoryDomainNameAndMachinePair(AASDKService.getAASDK())

        JsonBuilder json = new JsonBuilder(domainNameHostNamePair)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())

    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetPodNum
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return String containing the pod number for the CDA pod.
     */
    public Map<String, Map<String, String>>  GetActiveDirectoryDomainNameAndMachinePair(Core aasdk) {
        Map<String, Map<String, String>>  ActiveDirectoryDomainNames = [:]
        Map<String,String> machineDomainNamePair = [:]

        ArrayList<AppLayerItem> appItems = new AppLayer(aasdk).config.getAppLayerItemsByName("ActiveDirectory").findAll{it.name == "ActiveDirectory" && it.deploymentType == Constants.DEPLOYMENT_TYPE.APPLICATION}
        appItems.each {
            aasdk.Log.Info("Active directory appitems are ${it}")
        }
        if(!appItems.isEmpty()) {
            ArrayList<Machine> targetMachines = new AppLayer(aasdk).appLayerHelper.getMachinesForAppLayerItem(appItems[0])
            targetMachines.each {
                String domainName = aasdk.Config.getActiveDirectoryDomainName()
                machineDomainNamePair.put(it.name, domainName)
            }
            ActiveDirectoryDomainNames["ActiveDirectoryDomainNames"] = machineDomainNamePair
        }

        return ActiveDirectoryDomainNames
    }
}

