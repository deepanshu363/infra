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
class HXAgentProdLin extends HXAgentProd {
    HXAgentProdLin(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    protected static String HXAGENTPRODLIN_BASE_NAME = "HXAgentProdLin"
    protected String getAgentBaseName() {return HXAGENTPRODLIN_BASE_NAME}

    protected static String HXAGENTPRODLIN_FE_OS_NAME = "linux"  //null=unknown.  Derived classes should define win|linux|osx
    protected String getFEOSName() {return HXAGENTPRODLIN_FE_OS_NAME}
}