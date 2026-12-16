package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class NXServerDev extends NXServerBase {
    NXServerDev(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    public static String getServerDescription() {
        return "Dev NX Server"
    }

    protected Map<String, String> getDevLicenseParams(String customerId) {
        //config url example:
        // http://fe-lic-Gen.eng.fireeye.com/cgi-bin/license_gen.py?Appliance_Type=Virtual_Appliances&VA_Product_Type=VA_NX&Create_New_VA=y&VA_NX_Content_Mode=3&VA_NX_Enable_Sophos=n&VA_NX_Enable_IPS=n&VA_NX_Enable_WSAPI=y&VA_NX_Appliance_ID=866F87B16F06&VA_NX_Enable_Managed_Defense=n&VA_NX_MVX_Cloud_Service=n&VA_NX_Sensor_Only=y&VA_NX_Customer_ID=185038683000&VA_NX_Helix_Tier=0&DEBUG=0
        //
        return [
                "Appliance_Type":"Virtual_Appliances",
                "VA_Product_Type":"VA_NX",
                "VA_NX_Model":"FireEyeNX2550V",
                "VA_NX_Product_Edition":"S",  //This might need to be "C"?
                "Create_New_VA":"y",
                "VA_NX_Customer_ID":FESERVER_DEV_LICENSE_CUSTOMER_ID,
                "VA_NX_Helix_Tier":"0",
                "VA_NX_Content_Mode":"3",
                "VA_NX_Enable_Sophos":"n",
                "VA_NX_Enable_IPS":"n",
                "VA_NX_Enable_WSAPI":"y",
                "VA_NX_Enable_Managed_Defense":"n",
                "VA_NX_MVX_Cloud_Service":"n",
                "VA_NX_Sensor_Only":"y",
                "VA_NX_Service_Level":"None",
                "MPS_Sensor_Only": "n",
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
        return getCDADefault("xserver_fenet_mil_dev", false,"mil-fenet1.fireeye.com")
    }

}

//NXServer is an alias for some variant of NXServer.  Eventually, this will belong to NXServerProd rather than Dev...
class NXServer extends NXServerDev {
    NXServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }
}