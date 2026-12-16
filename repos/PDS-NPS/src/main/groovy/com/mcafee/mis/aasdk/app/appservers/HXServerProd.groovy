package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class HXServerProd extends HXServerBase{
    HXServerProd(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    public static String getServerDescription() {
        return "Prod HX Server"
    }

    protected Map getCompoundKey() {
        return getGlobalResourceCompoundKey("HXServer")
    }

    protected String getDefaultDTIServer() {
        return getCDADefault("xserver_fenet_dti_prod", false, "cloud.fireeye.com")
    }

    protected String getDefaultMILServer() {
        return getCDADefault("xserver_fenet_mil_prod", false,"mil.fireeye.com")
    }

}

//HXServer is going to be legacy once we have Prod, Dev, and Beta variants available.
//HXServer app layer item is now handled by HXServerProd, per this HXServerProd extension:

class HXServer extends HXServerProd {
    HXServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }
}


//Commented this out as an example of how to test new FEServerBase classes using HXServer as a placeholder.
//When onboarding a new FEServerBase derived class, uncomment this and change NXServerDev with your new component.
//      Then comment out the above 'HXServer extends HXServerProd' class def
//Rebuild AASDK.  When using a config containing HXServer, it will pause before installing, thus allowing the artifact to be substituted.
//The extends clause allows us to run the app layer code for that class rather than HXServerProd using the substituted artifact.
/*
class HXServer extends NXServerDev {
    HXServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    protected boolean InitialProvision(Machine machine) {
        m_aasdk.Log.Info("TEMPORARY wait for 10 minutes to allow manual ova file update on controller")
        sleep(Constants.minutesToMilliseconds(10))
        m_aasdk.Log.Info("ENDED TEMPORARY wait for 10 minutes to allow manual ova file update on controller")
        return super.InitialProvision(machine)
    }
}
*/
