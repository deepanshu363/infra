package com.mcafee.mis.aasdk.app.deployer

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * Base class for extensions and packages
 */
class EpoDeployer extends Deployer {
    Constants.TIMING_TYPE checkinType
    Constants.TIMING_TYPE configureType
    Constants.TIMING_TYPE validateType

    EpoDeployer(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        checkinType = Constants.TIMING_TYPE.EXTENSION_CHECKIN
        configureType = Constants.TIMING_TYPE.EXTENSION_CONFIGURE
        validateType = Constants.TIMING_TYPE.EXTENSION_VALIDATE
    }

    boolean CheckIn(String branch = null) {
        String taskName = "CheckIn ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
        int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, taskName)

        appLayer.deploymentTimings.startTiming(checkinType, appLayerItem)
        boolean result
        if(appLayer.getConfig().getPodType() != Constants.POD_TYPE.MVISION_EPO_AWS) {
            result = doCheckIn(branch)
        } else {
            result = doCheckInForMvisionEpo(branch)
        }
        long durationMillis = appLayer.deploymentTimings.stopTiming(checkinType, appLayerItem)
        appLayer.xUnitLogger.addResult("AASDK.AppLayer.Provision", getXResult(result, checkinType.xunitName, durationMillis))

        if(activityId > 0) {
            m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, durationMillis, result)
        }

        return result
    }

    protected boolean doCheckIn(String branch = null) {
        return true
    }

    protected boolean doCheckInForMvisionEpo(String branch = null) {
        return true
    }

    boolean Upgrade(String branch = null) {
        String taskName = "Upgrade ${appLayerItem.name} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
        int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, taskName)

        appLayer.deploymentTimings.startTiming(checkinType, appLayerItem)
        boolean result = doUpgrade(branch)
        long durationMillis = appLayer.deploymentTimings.stopTiming(checkinType, appLayerItem)
        appLayer.xUnitLogger.addResult("AASDK.AppLayer.Provision", getXResult(result, checkinType.xunitName, durationMillis))

        if(activityId > 0) {
            m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, durationMillis, result)
        }

        return result
    }

    protected boolean doUpgrade(String branch = null) {
        return true
    }

    boolean doConfigure() {
        configured = false
        return true
    }

    boolean Validate(String fullExtensionList) {
        if(machineList.size() > 0) {
            appLayer.deploymentTimings.startTiming(configureType, appLayerItem)
            boolean result = doValidate(fullExtensionList)
            appLayer.deploymentTimings.stopTiming(configureType, appLayerItem)
            return result
        }
        return true
    }

    boolean doValidate(String fullExtensionList) {
        return true
    }

    // don't use these
    @Deprecated
    boolean Install() {
        return false
    }

    @Deprecated
    boolean UnInstall() {
        return false
    }
}
