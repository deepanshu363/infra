package com.mcafee.mis.aasdk.app.environment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.applications.CDABase
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class STAGE_UPGRADE extends ENV_UPGRADE {
    STAGE_UPGRADE(Core aasdk, AppLayer appLayer) {
        super(aasdk, appLayer)
        podType = Constants.POD_TYPE.STAGE_UPGRADE
    }

    boolean Validate(ArrayList<CDABase> validateList) {
        m_aasdk.Log.Debug("Inside STAGE_UPGRADE.Validate()")
        return super.Validate(validateList)
    }

    boolean Upgrade(ArrayList<CDABase> upgradeList, ArrayList<Machine> allInfrastructureMachines) {
        m_aasdk.Log.Debug("Inside STAGE_UPGRADE.Upgrade()")
        return super.Upgrade(upgradeList, allInfrastructureMachines)
    }
}
