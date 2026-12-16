//file:noinspection GrUnnecessaryPublicModifier
//The above line eliminates warnings about unnecessary public modifiers on methods that are implicitly public
package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * HXAgent retrieval and configuration
 */
class HXAgentDevMac extends HXAgentDev {
    HXAgentDevMac(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    protected static String HXAGENTDEVMAC_BASE_NAME = "HXAgentDevMac"
    protected String getAgentBaseName() {return HXAGENTDEVMAC_BASE_NAME}

    protected static String HXAGENTDEVMAC_FE_OS_NAME = "osx"
    protected String getFEOSName() {return HXAGENTDEVMAC_FE_OS_NAME}

}