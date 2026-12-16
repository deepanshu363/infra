package com.mcafee.mis.aasdk.app.environment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.XUnitLogger

/**
 * Base class for environment related tasks
 */
class Environment {

    Constants.POD_TYPE podType
    String env
    String upgradeType
    Core m_aasdk
    AppLayer appLayer
    XUnitLogger xul

    Environment(Core aasdk, AppLayer appLayer) {
        m_aasdk = aasdk
        this.appLayer = appLayer
    }

    // this is intedned to sanitize a POD before it is torn down and does not do the actual teardown
    // this should release any external resources that a POD has requested (WebSAAS, Load Balancer, DNS, etc.)
    boolean Cleanup() {
        return true
    }

    boolean Configure() {
        return true
    }

    boolean Validate() {
        return true
    }

    boolean Upgrade() {
        return true
    }
}
