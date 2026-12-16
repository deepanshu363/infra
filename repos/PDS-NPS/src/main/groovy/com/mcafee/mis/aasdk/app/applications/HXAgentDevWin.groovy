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
class HXAgentDevWin extends HXAgentDev {
    HXAgentDevWin(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    protected static String HXAGENTDEVWIN_BASE_NAME = "HXAgentDevWin"
    protected String getAgentBaseName() {return HXAGENTDEVWIN_BASE_NAME}

    protected static String HXAGENTDEVWIN_FE_OS_NAME = "win"
    protected String getFEOSName() {return HXAGENTDEVWIN_FE_OS_NAME}

}
