//file:noinspection GrUnnecessaryPublicModifier
//The above line eliminates warnings about unnecessary public modifiers on methods that are implicitly public
package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.appservers.HXServerBase
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.os.Machine

/**
 * HXAgent retrieval and configuration
 */
class HXAgent extends HXAgentBase {
    HXAgent(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    protected static String HXAGENT_BASE_NAME = "HXAgent"
    protected String getAgentBaseName() {return HXAGENT_BASE_NAME}

    protected static String HXAGENT_FE_OS_NAME = null //legacy hxagent only supported windows endpoints, but we support win/lin/osx now!
    protected String getFEOSName() {return HXAGENT_FE_OS_NAME}

    protected boolean doPreinstallForMachine(Machine theMachine) {
        //For dev agents on windows, we need to allow untrusted drivers to be installed to accommodate its FeKern.sys that is self-signed
        //secureboot needs to be off to enter test mode in modern Windows variants.  Test mode is managed in the HXAgentBase.manageMachineTestMode method
        //But we want to have our secureboot setup correct before we do any agent work.
        //Since HXAgent can be applied with 'prod' and 'dev' variants, we need to check every time here
        if (theMachine.getOSType()==Constants.OSTYPE.WINDOWS &&
                theMachine.isMachineNewerThan(Constants.OSVERSION.WIN10RS2, Constants.OSTYPE.WINDOWS) &&
                !HXServerBase.serverUsesProdAgents(m_aasdk) &&
                theMachine.getMachineInfo().getSecureBoot()) {

            m_aasdk.Log.Info("HXAgent.doPreinstall Machine ${theMachine.getName()} requires secureboot off to allow turning on Windows test mode.  Disabling secureboot now")
            if (!theMachine.setSecureBootOption(false)) {
                m_aasdk.log.Error("HXAgent.doPreinstall could not turn off secureboot for ${theMachine.getName()}.  Exiting due to machine malfunction.")
                return false
            }
            theMachine.getMachineInfo().setSecureBoot(false)
        }

        return super.doPreinstallForMachine(theMachine)
    }

}
