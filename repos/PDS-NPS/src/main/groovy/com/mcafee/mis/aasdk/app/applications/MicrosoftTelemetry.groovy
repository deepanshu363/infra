package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * MicrosoftTelemetry
 */
class MicrosoftTelemetry extends Application {
    MicrosoftTelemetry(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("Run MicrosoftTelemetry Command")
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        theMachines.each {mach ->
            String telemtryCmd = "%systemroot%\\\\system32\\\\compattelrunner.exe -m:appraiser.dll -f:DoScheduledTelemetryRun"
            AResult runTelemetryCmd = mach.execute(telemtryCmd, 300, true)
            if(0 != runTelemetryCmd.exitCode) {
                m_aasdk.Log.Warn("Unable to run Telemetry data on ${mach.getName()}")
            }
            m_aasdk.Log.Info("The  MicrosoftTelemetry Command was run on ${mach.getName()}")
        }
        return true
    }
}
