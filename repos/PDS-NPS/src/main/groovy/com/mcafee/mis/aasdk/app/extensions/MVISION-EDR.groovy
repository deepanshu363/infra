package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommand
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine

import java.text.SimpleDateFormat

/**
 * MVISIONEDR configuration
 */
class MVISIONEDR extends Extension {
    MVISIONEDR(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        boolean toReturn = true
        AResult theResult
        String response
        HashMap<String,String> messagesToReturn =  new HashMap<String,String>()
        m_aasdk.Log.Info("Configuring MVISION-EDR ePO Extension version " + appLayerItem.getVersion())

        ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
        ePOMachines.each { singleEPO ->
            m_aasdk.Log.Info("Enable EDR monitoring on ePO ${singleEPO.name}, use EDR \"Demo\" backend environment")
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
            EPORemoteCommand remoteCommand = new EPORemoteCommand(m_aasdk, singleEPO.name)

            // Changes as part of AUTOMATIOO-6394
            AResult aResult = remoteCommand.setDXLCloudDataBusUrl(false, true)
            if(aResult.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Info("EDRConfig: setDXLCloudDataBusUrl() true")
            } else {
                m_aasdk.Log.Warn("EDRConfig: setDXLCloudDataBusUrl() failed with message ${aResult.message}")
                String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                messagesToReturn.put(timeStamp," EDR Config: setDXLCloudDataBusUrl() failed, Please configure manually")
                appLayer.writePodBuildResultsFile(messagesToReturn)
            }

            if(remoteCommand.updateProxySettings()) {
                m_aasdk.Log.Info("EDRConfig: updateProxySettings successful")
                toReturn = true
            } else {
                m_aasdk.Log.Warn("EDRConfig: updateProxySettings failed")
                String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                messagesToReturn.put(timeStamp," EDR Config: updateProxySettings failed, Please configure manually")
                appLayer.writePodBuildResultsFile(messagesToReturn)
            }

            if(remoteCommand.setDatabusCloudTokenType()) {
                m_aasdk.Log.Info("EDRConfig: setDatabusCloudTokenType() true")
                toReturn = true
            } else {
                m_aasdk.Log.Warn("EDRConfig: setDatabusCloudTokenType() failed ")
                String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                messagesToReturn.put(timeStamp," EDR Config: setDatabusCloudTokenType failed, Please configure manually")
                appLayer.writePodBuildResultsFile(messagesToReturn)
            }

            AResult aResult2 = remoteCommand.getEDRConnectionStatus()
            if(aResult2.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Info("EDRConfig: getEDRConnectionStatus() successful")
            } else {
                String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                messagesToReturn.put(timeStamp," EDR Config: EDR Connection status is False")
                m_aasdk.Log.Warn("EDRConfig: getEDRConnectionStatus() failed")
                String timeStamp2 = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date())
                messagesToReturn.put(timeStamp2," EDR Config: Setting Up EDR Configuration failed, Configure Manually")
                appLayer.writePodBuildResultsFile(messagesToReturn)
            }
        }
        return toReturn
    }
}
