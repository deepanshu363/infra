//file:noinspection GrUnnecessaryPublicModifier
//The above line eliminates warnings about unnecessary public modifiers on methods that are implicitly public
package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * HXAgent retrieval and configuration
 */
class HXAgentDev extends HXAgentBase {
    HXAgentDev(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    protected static String HXAGENTDEV_BASE_NAME = "HXAgentDev"
    protected String getAgentBaseName() {return HXAGENTDEV_BASE_NAME}

    protected static String HXAGENTDEV_FE_OS_NAME = null  //null=unknown.  else win|linux|osx if OS is known
    protected String getFEOSName() {return HXAGENTDEV_FE_OS_NAME}

    protected boolean doPreinstallForMachine(Machine theMachine) {
        //For dev agents on windows, we need to allow untrusted drivers to be installed to accommodate its FeKern.sys that is self-signed
        //secureboot needs to be off to enter test mode in modern Windows variants.  Test mode is managed in the HXAgentBase.manageMachineTestMode method
        //But we want to have our secureboot setup correct before we do any agent work.
        //We know we are dev in this context (HXAgentDev or subclass)
        if (theMachine.getOSType()==Constants.OSTYPE.WINDOWS &&
                theMachine.isMachineNewerThan(Constants.OSVERSION.WIN10RS2, Constants.OSTYPE.WINDOWS) &&
                theMachine.getMachineInfo().getSecureBoot()) {

            m_aasdk.Log.Info("HXAgentDev.doPreinstall Machine ${theMachine.getName()} requires secureboot off to allow turning on Windows test mode.  Disabling secureboot now")
            if (!theMachine.setSecureBootOption(false)) {
                m_aasdk.log.Error("HXAgentDev.doPreinstall could not turn off secureboot for ${theMachine.getName()}.  Exiting due to machine malfunction.")
                return false
            }
        }

        return super.doPreinstallForMachine(theMachine)
    }

}