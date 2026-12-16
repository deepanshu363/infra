//file:noinspection GrUnnecessaryPublicModifier
//file:noinspection unused
package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class CMSServerDev extends CMSServerBase {
    CMSServerDev(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    public static String getServerDescription() {
        return "Dev CMS Server"
    }

    protected Map<String, String> getDevLicenseParams(String customerId) {
        //config url example:
        // http://fe-lic-gen.eng.fireeye.com/cgi-bin/license_gen.py?Appliance_Type=Virtual_Appliances&VA_Product_Type=VA_CMS&Create_New_VA=y&VA_CMS_Customer_ID=185038683000&VA_CMS_Helix_Tier=0&VA_CMS_Content_Mode=3&VA_CMS_Appliance_ID=86EB27B86F2A&VA_CMS_Dynamic_Analysis_Hancom=n&VA_CMS_Model=FireEyeCM1500V&DEBUG=0
        //
        return [
                "Appliance_Type":"Virtual_Appliances",
                "VA_Product_Type":"VA_CMS",
                "VA_CMS_Model":"FireEyeCM4500V",
                "Create_New_VA":"y",
                "VA_CMS_Customer_ID":FESERVER_DEV_LICENSE_CUSTOMER_ID,
                "VA_CMS_Content_Mode":"3",
                //"VA_CMS_Appliance_ID":"86EB27B86F2A",  //will be replaced with a new appliance code, but this field MAY be requrired.
                "VA_CMS_Dynamic_Analysis_Hancom":"n",
                "VA_CMS_Helix_Tier":"0",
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
        //TODO:  Get best CMS dev server fenet DTI address.  cloud-qa2 does not deliver content properly for CMS Server, nor does it offer CMS server upgrades.
        return getCDADefault("xserver_fenet_dti_dev", false,"cloud-qa2.fenet.fireeye.com")
    }

    protected String getDefaultMILServer() {
        //TODO:  Get best CMS dev server fenet DTI address.  cloud-qa2 does not deliver content properly for CMS Server, nor does it offer CMS server upgrades.
        return getCDADefault("xserver_fenet_mil_dev", false,"cloud-qa2.fenet.fireeye.com")
    }

}

//This is for our initial onboarding via artifactory interop-filemaster.
//When we onboard dev builds via radar, then we can start using CMSServerDev
class CMSServer extends CMSServerDev {
    CMSServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }
}