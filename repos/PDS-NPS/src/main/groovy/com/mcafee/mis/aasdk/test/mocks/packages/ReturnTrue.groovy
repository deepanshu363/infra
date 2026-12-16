package com.mcafee.mis.aasdk.test.mocks.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class ReturnTrue extends Package {
    ReturnTrue(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    @Override
    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        m_aasdk.Log.Info("ReturnTrue: Return true from doDeploy()")
        return true
    }

    @Override
    boolean doValidate() {
        return true
    }
}
