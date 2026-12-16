package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * DLP configuration
 */
class UDLPSRVR2013 extends Extension {
    UDLPSRVR2013(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        if (m_aasdk.Config.isOnPrem()) {
            m_aasdk.Log.Info("DLP Configure()")
            return super.jsonConfig();
        } else {
            m_aasdk.Log.Info("DLP Configure(), in environment ${m_aasdk.Config.getPodType()}")
            return super.doConfigure()
        }
    }
}
