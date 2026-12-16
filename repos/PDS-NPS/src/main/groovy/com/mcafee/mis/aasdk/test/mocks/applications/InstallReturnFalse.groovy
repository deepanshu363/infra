package com.mcafee.mis.aasdk.test.mocks.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.applications.Application
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class InstallReturnFalse extends Application {
    InstallReturnFalse(Core aasdk, AppLayer appLayer, AppLayerItem ali,ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    @Override
    boolean doInstall() {
        m_aasdk.Log.Info("InstallReturnFalse: Return false from doInstall()")
        return false
    }
}
