//file:noinspection GrUnnecessaryPublicModifier
package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class HXServerBeta extends HXServerDev{
    HXServerBeta(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    public static String getServerDescription() {
        return "Beta HX Server"
    }

    protected String getDefaultDTIServer() {
        return getCDADefault("xserver_fenet_dti_beta", false, "cloud-qa1.fenet.fireeye.com")
    }

    protected String getDefaultMILServer() {
        return getCDADefault("xserver_fenet_mil_beta", false,"cloud-qa1.fenet.fireeye.com")
    }
}
