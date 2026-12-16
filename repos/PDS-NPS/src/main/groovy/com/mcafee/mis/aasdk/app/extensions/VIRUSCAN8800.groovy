package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * VSE configuration
 */
class VIRUSCAN8800 extends Extension {
    VIRUSCAN8800(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    @Override
    boolean doConfigure() {
        boolean updateDats = false
        int attempts = 0
        def sourceRepos = ["cdaepo-http-repo", "McAfeeHttp"]
        int max_retries = sourceRepos.size()

        if (m_aasdk.Config.isOnPrem()) {
            //ArrayList<Machine> ePOMachines = appLayer.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
            ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
            ePOMachines.each {singleEPO ->

                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)

                // Check if the source site http://cdaepo001.beaeng.mfeeng.org/http-repo and public key are set for CDAEPO001
                String sourceSiteInfo= remoteCommands.getSourceSiteSettings()
                String securityKeysInfo = remoteCommands.getSecurityKeys()
                m_aasdk.Log.Debug("source site info: $sourceSiteInfo")
                m_aasdk.Log.Debug("Security keys info: $securityKeysInfo")

                // Import repository public key CDAEPO001, and add http source site http://cdaepo001.beaeng.mfeeng.org/http-repo if not set
                if (sourceSiteInfo.contains('cdaepo-http-repo') && securityKeysInfo.contains('CDAEPO001')){
                    m_aasdk.Log.Info("Source site cdaepo-http-repo added and cdaepo001 Security Keys are added under server settings")
                } else if(!super.jsonConfig()) {
                    m_aasdk.Log.Warn("Failed to import key and source site 'cdaepo-http-repo', pulling from other repos")
                    attempts++
                }
                m_aasdk.Log.Info("VIRUSCAN8800 Configure: ${this.appLayerItem}")

                String updateDatsString
                while(!updateDats && attempts < max_retries) {
                    updateDatsString = remoteCommands.UpdateVseDats(sourceRepos.get(attempts), false, true).result.toString()
                    if(updateDatsString.contains("Failed to verify the file")) {
                        m_aasdk.Log.Warn("Failed to update VIRSUSCAN8800. Delete package and try again.")
                        updateDatsString = remoteCommands.UpdateVseDats(sourceRepos.get(attempts), true).result.toString()
                    }
                    if(updateDatsString.contains("success")) {
                        updateDats = true
                    }
                    m_aasdk.Log.Info("UpdateVseDats() from source repo ${sourceRepos.get(attempts)} returned ${updateDats}")
                    attempts++
                }
            }
        } else {
            m_aasdk.Log.Warn("Skipping VSE Configure(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        return updateDats
    }
}