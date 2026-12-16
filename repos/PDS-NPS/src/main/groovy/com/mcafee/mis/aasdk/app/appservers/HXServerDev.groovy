//file:noinspection GrUnnecessaryPublicModifier
package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

//Kudos to Jack Young for the most excellent devLicense tutorial!
// https://confluence.trellix.com/display/~john.young@trellix.com/HX+to+CDA%3A+FE+Dev+Licensing

class HXServerDev extends HXServerBase {
    HXServerDev(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    public static String getServerDescription() {
        return "Dev HX Server"
    }

    protected Map getCompoundKey() {
        //Do not call super.getCompoundKey, since there is no global resource from which to extract the keys.
        //For dev servers, we need to get dev keys
        return getDevLicenseCompoundKey()
    }

    protected boolean isDMZServer = false

    protected Map<String, String> getDevLicenseParams(String customerId) {
        Map<String,String> ret = [
                "Appliance_Type":"Virtual_Appliances",
                "VA_HX_Model":"FireEyeHX2502V",
                "VA_Product_Type":"VA_HX",
                "Create_New_VA":"y",
                "VA_HX_Max_EndPoints":"1000",
                "VA_HX_Appliance_Role":"master",
                "VA_HX_Customer_ID":FESERVER_DEV_LICENSE_CUSTOMER_ID,
                "VA_HX_Helix_Tier":"0",
                "VA_HX_Content_Mode":"3",
                "VA_HX_Appliance_ID":"8639839C7919",  //This default is a placeholder.  We will get a new one
                "VA_HX_Advanced_Mode":"y",
                "DEBUG":"0"
        ] as Map<String,String>

        String dmzUserParam = m_aasdk.Config.getUserParamItem("HXServerIsDMZ")
        isDMZServer=(dmzUserParam!=null && m_aasdk.Config.getUserParamItem("HXServerIsDMZ").toLowerCase().startsWith("true"))
        if (isDMZServer) {
            m_aasdk.Log.Info("UserParam HXServerIsDMZ is true.  Dev licensed HXServer types will be DMZ")
            ret["VA_HX_Appliance_Role"]="dmz"
        }
        return ret
    }

    protected boolean ApplyHXPolicies(Machine oneMachine) {
        //DMZ does not expose lighthouse API or policy web UI, so no HXPolicies for these.
        if (isDMZServer) {
            m_aasdk.Log.Info("HXServer is DMZ licensed, so skipping default agent policy setup")
            return true
        }
        return super.ApplyHXPolicies(oneMachine)
    }

    protected String completeInitialCLICommand(Map<String, Object> compoundKey, String cliCommands, boolean installRestrictedLicense) {
        setServerRoleAccessKey(role, null) // mark the restricted key as used so we don't introduce it during SSH _shell sessions

        //force restricted key installation from compound keys since this is a dev or beta server
        return super.completeInitialCLICommand(compoundKey, cliCommands, true)
    }

    protected String getDefaultDTIServer() {
        return getCDADefault("xserver_fenet_dti_dev", false, "cloud-qa2.fenet.fireeye.com")
    }

    protected String getDefaultMILServer() {
        return getCDADefault("xserver_fenet_mil_dev", false,"mil-fenet1.fireeye.com")
    }

    protected ArrayList<String> getFenetEnableCommands() {
        ArrayList<String> feCommands = super.getFenetEnableCommands()
        if(feCommands) {
            feCommands.add(0, "_debug no fenet check-certificate")
        }
        return feCommands
    }
}