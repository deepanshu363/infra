package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine

/**
 * Created by psankara on 9/28/2017.
 */
class EPOAGENT3700LYNX extends EPOAGENT3000 {

    EPOAGENT3700LYNX(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        if (m_aasdk.Config.isOnPrem()) {
            return McAfeeAgentInstallOrUpgradeOnPrem(this.appLayerItem,machinesToDeploy)
        } else if(m_aasdk.Config.isMvisionEPO_AWS()) {
            if(!appLayer.deployToEndPointsOnCloud(appLayerItem, machinesToDeploy, taskName, true)) {
                m_aasdk.Log.Error("deploying ${appLayerItem} to AWS failed")
                return false
            }
            return true
        }
        return false
    }

}
