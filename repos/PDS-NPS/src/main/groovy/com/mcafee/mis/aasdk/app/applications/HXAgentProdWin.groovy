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
class HXAgentProdWin extends HXAgentProd {
    HXAgentProdWin(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    protected static String HXAGENTPRODWIN_BASE_NAME = "HXAgentProdWin"
    protected String getAgentBaseName() {return HXAGENTPRODWIN_BASE_NAME}

    protected static String HXAGENTPRODWIN_FE_OS_NAME = "win"  //null=unknown.  Derived classes should define win|linux|osx
    protected String getFEOSName() {return HXAGENTPRODWIN_FE_OS_NAME}
}