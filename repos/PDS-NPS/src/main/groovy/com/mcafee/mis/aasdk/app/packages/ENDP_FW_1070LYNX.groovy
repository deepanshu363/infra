package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class ENDP_FW_1070LYNX extends Package {
    ENDP_FW_1070LYNX(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        m_aasdk.Log.Debug("${this.appLayerItem.artifactId} doDeploy()")
        if (deployPackageActions == null){
            deployPackageActions = ["cmdLineArgs" : "fwoff"]
        }
        else{
            deployPackageActions.putIfAbsent("cmdLineArgs","fwoff")
        }
        if (m_aasdk.Config.isOnPrem()) {
            boolean output = false
            output = super.deployToEndpointsOnPrem(appLayerItem, machinesToDeploy, taskName, timeout, deployPackageActions)
            return output
        }
        return false
    }
    }