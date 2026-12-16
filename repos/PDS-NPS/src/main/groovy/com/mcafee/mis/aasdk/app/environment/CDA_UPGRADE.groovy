package com.mcafee.mis.aasdk.app.environment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.applications.CDABase
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class CDA_UPGRADE extends ENV_UPGRADE {
    CDA_UPGRADE(Core aasdk, AppLayer appLayer) {
        super(aasdk, appLayer)
        podType = Constants.POD_TYPE.CDA_UPGRADE
    }

    boolean Validate(ArrayList<CDABase> validateList) {
        m_aasdk.Log.Debug("Inside CDA_UPGRADE.Validate()")
        return super.Validate(validateList)
    }

    boolean Upgrade(ArrayList<CDABase> upgradeList, ArrayList<Machine> allInfrastructureMachines) {
        m_aasdk.Log.Debug("Inside CDA_UPGRADE.Upgrade()")
        return super.Upgrade(upgradeList, allInfrastructureMachines)
    }
}
