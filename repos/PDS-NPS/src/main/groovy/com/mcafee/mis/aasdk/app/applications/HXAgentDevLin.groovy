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
class HXAgentDevLin extends HXAgentDev {
    HXAgentDevLin(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    protected static String HXAGENTDEVLIN_BASE_NAME = "HXAgentDevLin"
    protected String getAgentBaseName() {return HXAGENTDEVLIN_BASE_NAME}

    protected static String HXAGENTDEVLIN_FE_OS_NAME = "linux"
    protected String getFEOSName() {return HXAGENTDEVLIN_FE_OS_NAME}

}