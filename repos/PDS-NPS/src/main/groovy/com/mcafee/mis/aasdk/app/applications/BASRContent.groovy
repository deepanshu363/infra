package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class BASRContent extends CDABase {
    String basrContentDir = null

    BASRContent(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        basrContentDir = "C:\\BASR\\content"
        if (m_aasdk.Config.isStageOrProdUpgrade()) {
            serviceName = "BASR"
        } else {
            serviceName = "BASRService"
        }
    }

    boolean doInstall() {
        if(!basrContentConfigure()) {
            m_aasdk.Log.Error("Copying BASR Content to JMS machine failed")
            return false
        }
        return true
    }

    boolean doUpgrade(){
        if(!basrContentConfigure()) {
            m_aasdk.Log.Error("Copying BASR Content to JMS machine failed")
            return false
        }
        return true
    }

    boolean basrContentConfigure() {
        boolean overallResult = true
        m_aasdk.Log.Info("Configuring applayer item ${appLayerItem.name}")

        String srcFile = appLayer.downloadAppLayerItem(appLayerItem)
        if(null == srcFile) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERLOCATE, appLayerItem.artifactIdAndVbp)
        }

        String destFile = basrContentDir + "\\" + new File(srcFile).getName()
        if(appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem).size() > 0) {
            machineList.each { theMachine ->
                if (theMachine.role == Constants.ROLE_TYPE.INTEROPJMS) {
                    if (theMachine.checkIfServiceExists(theMachine, serviceName)) {
                        if (!theMachine.stopService(serviceName)) {
                            m_aasdk.Log.Warn("Unable to stop ${serviceName}")
                        }
                    }
                    if (!theMachine.listDirectories(basrContentDir).isEmpty()) {
                        boolean result = theMachine.deleteDirectory(basrContentDir)
                        if (result) {
                            m_aasdk.Log.Info("Successfully removed dir ${basrContentDir}")
                        } else {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to delete ${basrContentDir} directory.")
                        }
                    }
                    m_aasdk.Log.Info("Uploading contents from ${appLayerItem.path} to ${basrContentDir}")
                    if (!theMachine.uploadFile(srcFile, destFile)) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to upload ${srcFile} to ${theMachine.getName()}.")
                    }
                    m_aasdk.Log.Debug("Unzipping file: ${destFile} on ${theMachine.getName()}")
                    if (!theMachine.unzip(destFile, basrContentDir)) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to unzip ${destFile} in ${theMachine.getName()}.")
                    }
                    if (!theMachine.startService(serviceName)) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.CDA_UPGRADE_FAILURE, "Unable to start service ${serviceName} in ${theMachine.getName()}.")
                    }
                }
            }
        }
        return overallResult
    }

}
