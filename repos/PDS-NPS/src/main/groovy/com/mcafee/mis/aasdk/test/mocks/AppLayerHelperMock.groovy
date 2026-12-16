package com.mcafee.mis.aasdk.test.mocks

import com.mcafee.mis.aasdk.app.AppLayerHelper
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer

/**
 * Mock to
 */
class AppLayerHelperMock extends AppLayerHelper {

    AppLayerHelperMock(Core aasdk, OSLayer osLayer, boolean controllerOnly, boolean bps) {
        super(aasdk, osLayer, controllerOnly, bps)
    }

    // just send back all the clients, this is to trick package.Deploy
    ArrayList<Machine> getMachinesForAppLayerItem(AppLayerItem oneAppLayerItem, Constants.ROLE_TYPE matchingRole = null) {
        return getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
    }
}
