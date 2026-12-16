//file:noinspection GrUnnecessaryPublicModifier
//file:noinspection unused
package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class EXServerDev extends EXServerBase {
    EXServerDev(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    public static String getServerDescription() {
        return "Dev EX Server"
    }

    protected Map<String, String> getDevLicenseParams(String customerId) {
        //config url example:
        //TODO:  Attempts to use these params manually failed, so VA_EX is not supported.  This is a blocker!
        return [
                "Appliance_Type":"Virtual_Appliances",
                "Create_New_VA":"y",
                "VA_Product_Type":"VA_EX",
                "VA_EX_Product_Edition": "C",
                "VA_EX_Model":"FireEyeEX1500V",
                "VA_EX_Customer_ID":FESERVER_DEV_LICENSE_CUSTOMER_ID,
                "VA_EX_Content_Mode":"3",
                //VA_EX_Model_Name: ????
                //VA_EX_Max_Unique_Hosts: ????
                //VA_EX_Max_Unique_Hosts_Major: ????
                //VA_EX_EndDate: ????
                //"VA_EX_Appliance_ID":"86EB27B86F2A",  //will be replaced with a new appliance code, but this field MAY be requrired.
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
        //TODO:  Verify this is the proper fenet DTI address for EXServer Dev.
        return getCDADefault("xserver_fenet_dti_dev", false,"cloud-qa2.fenet.fireeye.com")
    }

    protected String getDefaultMILServer() {
        //TODO:  Verify this is the proper fenet MIL address for EXServer Dev.
        return getCDADefault("xserver_fenet_mil_dev", false,"cloud-qa2.fireeye.com")
    }

}

//This is for our initial onboarding via artifactory interop-filemaster.
//When we onboard dev builds via radar, then we can start using VXServerDev for those artifacts since they are sourced differently.
class EXServer extends EXServerDev {
    EXServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }
}