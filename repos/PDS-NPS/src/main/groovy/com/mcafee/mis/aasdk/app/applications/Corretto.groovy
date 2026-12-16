package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * Corretto configuration
 */
class Corretto extends Application {
    Corretto(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("Corretto.doInstall()")
        boolean toRet = true
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        theMachines.each {mach ->
            if(mach.isAptBased()) {
                AResult installResult = mach.execute("apt-get install java-common -y", 180)
                if(0 != installResult.exitCode) {
                    m_aasdk.Log.Error("Unable to install java-common on ${mach.getName()}")
                    toRet &= false
                }
            }
        }
        if(!toRet) {
            m_aasdk.Log.Error("Unable to install java-common")
            return toRet
        }
        m_aasdk.Log.Info("Calling super.doInstall()")
        return super.doInstall()
    }
}
