package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

//The DevOnly appserver class is provided to allow early onboarding work (prior to full B* onboarding of appliances)
//DevOnly SW should NEVER be introduced into prod CDA to avoid customer confusion about its purpose.

@SuppressWarnings('unused')
class StageDevOnly extends AppServer {  //CHANGE THE EXTENDS to target a different appserver for development and debug
    StageDevOnly(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }
}
