package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommand
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * ENS Anti-Malware override for configuration
 */
class ENDP_AM_1000 extends Extension {
    ENDP_AM_1000(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    @Override
    boolean doConfigure() {
        boolean updateDats = false
        int attempts = 0
        def sourceRepos = ["cdaepo-http-repo", "TrellixHttp"]
        int max_retries = sourceRepos.size()
        // Import repository public key CDAEPO001, and add http source site http://cdaepo001.beaeng.mfeeng.org/http-repo
        if(!super.jsonConfig()) {
            m_aasdk.Log.Warn("Failed to import key and add source site 'cdaepo-http-repo', pulling from other repos")
            attempts++
        }
        m_aasdk.Log.Info("ENDP_AM_1000 Configure: ${this.appLayerItem}")
        ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
        ePOMachines.each {singleEPO ->
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
            String updateDatsString
            while(!updateDats && attempts < max_retries) {
                updateDatsString = remoteCommands.UpdateAMCoreDats(sourceRepos.get(attempts), false, true).result.toString()
                if(updateDatsString.contains("Failed to verify the file")) {
                    m_aasdk.Log.Warn("Failed to update AMCORDAT2000. Delete package and try again.")
                    updateDatsString = remoteCommands.UpdateAMCoreDats(sourceRepos.get(attempts), true).result.toString()
                }
                if(updateDatsString.contains("success")) {
                    updateDats = true
                }
                m_aasdk.Log.Info("UpdateAMCoreDats() from source repo ${sourceRepos.get(attempts)} returned ${updateDats}")
                attempts++
            }
        }
        m_aasdk.Log.Info("ENDP_AM_1000 Configure: ${updateDats}")
        return updateDats
    }
}
