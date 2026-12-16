package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * VSPHEREDCEXTN configuration
 */
class VSPHEREDCEXTN extends Extension {
    VSPHEREDCEXTN(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        boolean toReturn = true
        if (m_aasdk.Config.isOnPrem()) {
            ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)

            String domain =  m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.VSPHERE_READONLY).domain
            String accountName   = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.VSPHERE_READONLY).username
            String serverAddress = m_aasdk.Config.getVCenterfqdn()
            String username = "$accountName@$domain"
            String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.VSPHERE_READONLY).password

            ePOMachines.each {
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.getName())

                m_aasdk.Log.Info("VSPHEREDCEXTN Configure()")
                // Registering cloud (vSphere) readonly account

                String response
                Map params = [:]
                def epoConnector = remoteCommands.getConnectorService()
                try{
                    //vCenter Add Edit Server Config
                    params.clear()
                    params.put("dataSourceAttr", "mdccRegCloudAccountDataSource")
                    params.put("tableId", "regCloudAccountTableId")
                    params.put("columnWidths", "127,127,127,127,115,115,115,115,115,191")
                    params.put("tableWidth", "1278")
                    params.put("sortColumn", "name")
                    params.put("sortOrder", "0")
                    params.put("showFilters", "true")
                    params.put("currentIndex", "0")
                    params.put("context", "/MDCC_META")
                    epoConnector.executeRequest("/VMWAREDCEXTN/vCenterAddEditServerConfig.do", "GET", params)

                    //vCenter Server Config Validate
                    params.clear()
                    params.put("changePassword", "false")
                    params.put("accountName", accountName)
                    params.put("serverAddress", serverAddress)
                    params.put("username", username)
                    params.put("password", password)

                    params.put("port", "443")
                    params.put("syncIntervalMins", "5")
                    params.put("tag", "CDA vCenter read only account")
                    params.put("addOrUpdate", "Add")
                    params.put("protocol", "https")
                    epoConnector.executeRequest("/VMWAREDCEXTN/vCenterServerConfigValidate.do", "POST", params)

                    //add Edit Summary
                    params.clear()
                    params.put("msg", "vcenter.error.60008")
                    params.put("certStatus", "CERT_STATUS_VERIFIED_ADDED")
                    params.put("accountName",accountName)
                    params.put("serverAddress", serverAddress)
                    params.put("syncIntervalMins", "5")
                    params.put("errorCode", "vcenter.error.60008")
                    params.put("password", password)
                    params.put("protocol", "https")
                    params.put("port", "443")
                    params.put("tag", "CDA vCenter read only account")
                    params.put("username", username)
                    epoConnector.executeRequest("/VMWAREDCEXTN/addEditSummary.do", "POST", params)

                    //vCenter Server Config Save
                    params.clear()
                    params.put("certStatus", "CERT_STATUS_VERIFIED_ADDED")
                    params.put("accountName", accountName)
                    params.put("serverAddress", serverAddress)
                    params.put("username", username)
                    params.put("password", password)
                    params.put("protocol", "https")
                    params.put("port", "443")
                    params.put("tag", "CDA vCenter read only account")
                    params.put("syncIntervalMins", "5")
                    epoConnector.executeRequest("/VMWAREDCEXTN/vCenterServerConfigSave.do", "POST", params)

                } catch (AssertionError e) {
                    m_aasdk.Log.Debug("output from exception is " + e.getMessage())
                }
            }

        } else {
            m_aasdk.Log.Warn("Skipping VSPHEREDCEXTN Configure(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        return toReturn
    }
}


