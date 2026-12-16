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
class HXAgentProdMac extends HXAgentProd {
    HXAgentProdMac(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    protected static String HXAGENTPRODMAC_BASE_NAME = "HXAgentProdMac"
    protected String getAgentBaseName() {return HXAGENTPRODMAC_BASE_NAME}

    protected static String HXAGENTPRODMAC_FE_OS_NAME = "osx"  //null=unknown.  Derived classes should define win|linux|osx
    protected String getFEOSName() {return HXAGENTPRODMAC_FE_OS_NAME}
}