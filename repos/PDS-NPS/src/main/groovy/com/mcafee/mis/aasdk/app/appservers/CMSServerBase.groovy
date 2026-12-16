//file:noinspection GrUnnecessaryPublicModifier
package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class CMSServerBase extends FEServerBase {
    CMSServerBase(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    //Identify server description and port
    @SuppressWarnings('unused')
    public static String getServerDescription() {
        return "CMS Server Base"
    }

    @SuppressWarnings('unused')
    public static int getServerPort() {
        return 443
    }

    //IDentify that we are an NX Server.  Each derivative class must define its own server description.
    protected Constants.ROLE_TYPE getServerRole() {return Constants.ROLE_TYPE.CMSSERVER}

    @SuppressWarnings('GrMethodMayBeStatic')
    protected ArrayList<String> getFenetContentUpdateCommands() {
        //CMS has no content updates
        return []
    }

    protected void waitForPostInstallReady(Machine oneMachine) {
        int CMS_REBOOT_WAIT_MINUTES = 5
        m_aasdk.Log.Info("Sleeping ${CMS_REBOOT_WAIT_MINUTES} minutes to wait for the install to complete so we can start vmtoolsd on the CMS Server")
        Thread.sleep(Constants.minutesToMilliseconds(CMS_REBOOT_WAIT_MINUTES))
    }

    @SuppressWarnings('DuplicatedCode')
    protected void waitForPostConfigReady(Machine oneMachine) {
        int CMS_POSTCONFIG_WAIT_MINUTES = 15
        m_aasdk.Log.Info("Rebooting CMSServer to allow datapath update")
        int thisTry=1
        boolean rebooted=false
        while (!rebooted && thisTry<=3) {  //could have called rebootAndWait but it times out in 3 minutes, which is a bit short for NXServer at this point.
            rebooted=oneMachine.rebootAndWaitForNra(600, true)
            if (!rebooted){
                thisTry+=1
                if (thisTry<=3)
                    sleep(Constants.secondsToMilliseonds(30))
            }
        }
        m_aasdk.Log.Info("Waiting for ${CMS_POSTCONFIG_WAIT_MINUTES} minutes for CMSServer to stabilize")
        Thread.sleep(Constants.minutesToMilliseconds(CMS_POSTCONFIG_WAIT_MINUTES))
    }
}
