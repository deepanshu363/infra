package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * RustDesk configuration
 */
class RustDesk extends Application {
    RustDesk(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean Install() {
        m_aasdk.Log.Info("Rustdesk has already been installed on the MAC ARM Images, and on the CTRL by NPS during BUILD_CTRL; skipping install on ${machineList}.")

        m_aasdk.Log.Info("Configure ${this.appLayerItem} on controller machine")
        boolean toReturn = true
        Machine ctrl = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0)

        String destFolder = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip", "_zip"))
        m_aasdk.Log.Trace("Dest zip location: " + destFolder)

        String filePath =  new File(destFolder).getParent()
        String theExecutable = ctrl.localizedPath(filePath, "rustdeskSettings.bat")
        AResult result = ctrl.execute("cd ${filePath} && ${theExecutable}", 300, true, 2)
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Error("Failed to configure RustDesk on machine ${ctrl.getName()}")
            toReturn &= false
        }

        return toReturn
    }
}