package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import groovy.io.FileType
import groovy.xml.XmlUtil
import groovy.util.Node

/**
 * Created by MRiley on 10/4/2017.
 */
public class BAX extends CDABase {
    BAX(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installationDir = "C:\\BAX"
        if (m_aasdk.Config.isStageOrProdUpgrade()) {
            serviceName = "BAX"
        } else {
            serviceName = "BAXService"
        }
        executablePath = "${installationDir}\\BAX.exe"
    }

    boolean doInstall() {
        boolean overallResult = true

        if(appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem).size() > 0) {
            machineList.each {theMachine ->
                if(theMachine.role == Constants.ROLE_TYPE.INTEROPJMS) {
                    m_aasdk.Log.Info("applayer item name inside BAX class ${appLayerItem.name}")
                    if(!new CDA(m_aasdk).writeBAXconfig(getApplicationSourceDir())) {
                        m_aasdk.Log.Error("Configuration of application on ${theMachine} failed")
                        overallResult = false
                    }
                    if(!super.doInstall()) {
                        m_aasdk.Log.Error("Installation of application on ${theMachine} failed")
                        overallResult = false
                    }
                }
            }
        }
        return overallResult
    }

    boolean doUpgrade(){
        String applicationPath = appLayer.downloadAppLayerItem(appLayerItem)
        String fileExt = applicationPath.substring(applicationPath.lastIndexOf('.'),applicationPath.length()).toLowerCase()
        //only backup the folder once for the exe artifact
        if(!fileExt.contains(".pdb") && !fileExt.contains(".config")) {
            if(!super.backupAppFolder(machineList[0], "C:\\BAX")) {
                m_aasdk.Log.Error("failed to backup ${appLayerItem.name}, upgrade will not continue")
                return false
            }
        }
        if(!super.updateService(machineList[0])) {
            m_aasdk.Log.Info("failed to upgrade BAX")
            return  false
        }
        return true
    }

}

