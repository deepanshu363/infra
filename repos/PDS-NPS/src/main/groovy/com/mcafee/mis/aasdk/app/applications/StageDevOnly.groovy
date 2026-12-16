//file:noinspection GrMethodMayBeStatic
//file:noinspection unused
package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

//The DevOnly application class is provided to allow early onboarding work (prior to full B* onboarding of SW)
//DevOnly SW should NEVER be introduced into prod CDA to avoid customer confusion about its purpose.
class StageDevOnly extends Application {
//To debug a new application class, replace "Application" with your class name in the extends clause above.  Use this during your debug session only (don't check in or merge the change)
    //Create a stage config with StageDevOnly software assigned to at least one machine and lease it
    //Next, after the pod builds, copy the pbj json to your local debug environment and start the debugger
    //Add a breakpoint to your new classes constructor and/or doInstall()
    //Use Insomnia or a browser to GET http://localhost:7071/v1/PodDeployment/DeployAppLayerItem?appLayerItem=StageDevOnly
    StageDevOnly(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }
}
