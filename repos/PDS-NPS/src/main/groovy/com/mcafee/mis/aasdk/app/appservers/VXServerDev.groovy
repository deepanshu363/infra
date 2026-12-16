//file:noinspection GrUnnecessaryPublicModifier
//file:noinspection unused
package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class VXServerDev extends VXServerBase {
    VXServerDev(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    public static String getServerDescription() {
        return "Dev VX Server"
    }

    protected Map<String, String> getDevLicenseParams(String customerId) {
        //config url example:
        //TODO:  Attempts to use these params manually failed, so VA_VX is not supported.  This is a blocker!
        return [
                "Appliance_Type":"Virtual_Appliances",
                "Create_New_VA":"y",
                "VA_Product_Type":"VA_VX",
                "VA_VX_Product_Edition": "C",
                "VA_VX_Model":"FireEyeVXV",
                "VA_VX_Customer_ID":FESERVER_DEV_LICENSE_CUSTOMER_ID,
                "VA_VX_Content_Mode":"3",
                "VA_VX_Enable_Managed_Defense":"n",
                "VA_VX_Dynamic_Analysis_Hancom":"n",
                "VA_VX_Enable_Sophos":"n",
                "VA_VX_Detection_To_User":"n",
                "DEBUG":"0"
        ]
    }

    protected Map getCompoundKey() {
        //Do not call super.getCompoundKey, since there is no global resource from which to extract the keys.
        //For dev servers, we need to get dev keys
        return getDevLicenseCompoundKey()
    }

    protected String completeInitialCLICommand(Map<String, Object> compoundKey, String cliCommands, boolean installRestrictedLicense) {
        setServerRoleAccessKey(role, null) // mark the restricted key as used so we don't introduce it during SSH _shell sessions

        //force restricted key installation from compound keys since this is a dev or beta server
        return super.completeInitialCLICommand(compoundKey, cliCommands, true)
    }


    protected String getDefaultDTIServer() {
        return getCDADefault("xserver_fenet_dti_dev", false,"cloud-qa2.fenet.fireeye.com")
    }

    protected String getDefaultMILServer() {
        return getCDADefault("xserver_fenet_mil_dev", false,"cloud-qa2.fireeye.com")
    }

}

//This is for our initial onboarding via artifactory interop-filemaster.
//When we onboard dev builds via radar, then we can start using VXServerDev for those artifacts since they are sourced differently.
class VXServer extends VXServerDev {
    VXServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }
}