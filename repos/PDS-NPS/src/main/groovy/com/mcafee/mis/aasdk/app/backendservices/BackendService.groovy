package com.mcafee.mis.aasdk.app.backendservices

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.applications.Application
import com.mcafee.mis.aasdk.app.deployer.Deployer
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * Created by psankara on 7/24/2017.
 */
class BackendService extends Deployer {
    BackendService(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installType = Constants.TIMING_TYPE.SERVICE_INSTALL
        configureType = Constants.TIMING_TYPE.SERVICE_CONFIGURE
        validateType = Constants.TIMING_TYPE.SERVICE_VALIDATE
    }

    // TODO: change to Install()
   boolean InitialProvision() {
       // This needs to be implemented on a per-service basis
       return null
   }
}
