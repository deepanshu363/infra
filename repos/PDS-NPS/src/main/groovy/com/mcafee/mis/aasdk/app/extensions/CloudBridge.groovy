package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

import java.text.SimpleDateFormat

/**
 * Cloud Bridge configuration
 */
class CloudBridge extends Extension {
    CloudBridge(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        boolean toReturn = true
        if(Constants.POD_TYPE.DYNAMIC_ENDPOINT == m_aasdk.Config.getPodType()) {
            m_aasdk.Log.Info("CloudBridgeConfig.Configure()")
            ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
            ePOMachines.each {singleEPO ->
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
                m_aasdk.Log.Info("Setting CloudBridge values in ePO ${singleEPO.name}")
                String cloudBridgeVersion = remoteCommands.GetExtVersion("CloudBridge")
                AResult aResult = remoteCommands.setCloudBridgeValues(cloudBridgeVersion)
                if(Constants.RESULT_TYPE.SUCCESS != aResult.getResultType()) {
                    // m_aasdk.Log.Error("Setting CloudBridge values failed with message ${aResult.message}")
                    // toReturn = false
                    //We are going to treat this as a warning so that pod builds will not fail as per discussion with Scott
                    m_aasdk.Log.Warn("Setting CloudBridge values failed with message ${aResult.message}")
                    String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                    Map<String, String> messagesToReturn = new HashMap<>()
                    messagesToReturn.put(timeStamp,"Linking CloudBridge failed, Please configure manually")
                    this.appLayer.writePodBuildResultsFile(messagesToReturn)
                }
            }
        } else {
            m_aasdk.Log.Warn("Skipping CloudBridge Configure(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        return toReturn
    }
}
