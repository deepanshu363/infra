package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

import java.text.SimpleDateFormat

/**
 * mar workspace extension configure, Sets the databus for cloud bridge and the trace data
 */
class marworkspace extends Extension {
    marworkspace(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }
    
    boolean doConfigure() {
        boolean toReturn = true
        HashMap<String,String> errorMessagesToReturn =  new HashMap<String,String>()
        // Other options for GEO code are - "us-east-1", "eu-central-1". Do we want to get this from pod JSON??
        String geoCode = "us-west-1"
        
        ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
        ePOMachines.each { singleEPO ->
            EPORemoteCommands remoteCommands = new EPORemoteCommands( m_aasdk, singleEPO.name)
            m_aasdk.Log.Info("Setting TMP Geo information in ePO ${singleEPO.name} to ${geoCode}")
            String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())

            boolean geoSetStatus = setTmpGeo(geoCode, remoteCommands)
            if(geoSetStatus) {
                m_aasdk.Log.Info("Successfully set TMP Geo information")
            } else {
                // We're a Lease, so don't treat this as a failure
                if(m_aasdk.Config.getTestWrapper().size()  == 0) {
                    errorMessagesToReturn.put(timeStamp, "Setting TMP geo information has failed, Please check the pod to fix the TMP Geo information")
                    appLayer.writePodBuildResultsFile(errorMessagesToReturn)
                    return true
                }
                // Else, we'll set 'toReturn' falsey below... and the CBJOB will subsequently fail as expected/desired.
            }
            toReturn &= geoSetStatus
        }
        return toReturn
    }
    
    boolean setTmpGeo(String geoCode, EPORemoteCommands remoteCommands) {
        String response = null
        String actionUrl = "/rest/edr/v1/config/geo"
        String payload = "{\"code\": \"${geoCode}\"}"
        String requestType = "PUT"
        Integer responseCode = 201

        // Check MAR workspace version if it is <= 2.2, if yes skip this and return
        String workspaceExtVersion = this.appLayerItem.artifactVersion
        m_aasdk.Log.Info("mar extension version installed is ${workspaceExtVersion}")
        String targetExtVersion = "2.2.0.0"
        if(m_aasdk.Helper.compareVersions(workspaceExtVersion, targetExtVersion)) {
            m_aasdk.Log.Info("Skipping set TMP Geo information since old MAR Workspace extension ${workspaceExtVersion} was found...")
            return true
        }


        targetExtVersion = "2.4.0.0"
        if(!m_aasdk.Helper.compareVersions(workspaceExtVersion, targetExtVersion)) {
            //we have a mar workspace extension > 2.4.0.0
            actionUrl = "/rest/edr/v1/config"
            payload = "{\"geo\":{\"code\": \"${geoCode}\"},\"enableTracesToCloud\": true}"
            responseCode = 202
            requestType = "POST"
        }

        def epoConnector = remoteCommands.getConnectorService()
        epoConnector.setExpectedHTTPResponseCode(responseCode)
        m_aasdk.Log.Debug("Initiate Http ${requestType} on ${actionUrl} with payload=${payload}")

        Boolean result = false
        for(int i=0; i<3 && !result; i++) {
            try {
                response = epoConnector.executeRequest(actionUrl, requestType, [:], payload, "application/json;charset=UTF-8")
                result = true
            } catch(AssertionError e) {
                // We got unexpected respose code, i.e != 202
                m_aasdk.Log.Error("setTmpGeo() - Assertion exception:  ${e.message}")
            } catch(Exception e) {
                // Catch any exception
                m_aasdk.Log.Error("setTmpGeo() - exception:  ${e.message}",e)
            } finally {
                // Close the connection and open a new one so the next ePO Connector call works
                epoConnector.close()
                epoConnector.connectToePO()
                // sleep if we were not successful
                if(!result) {
                    Thread.sleep(Constants.secondsToMilliseonds(30))
                }
            }
        }

        epoConnector.setExpectedHTTPResponseCode(200)
        if(response != null) {
            m_aasdk.Log.Trace("Http ${requestType} to ${actionUrl} got response (empty means Success!!): ${response}")
        }

        if (!result){
            m_aasdk.Log.Error("Http ${requestType} to ${actionUrl} failed with errors")
            return false
        } else {
            m_aasdk.Log.Info("Successfully set TMP Geo information")
            return true
        }
    }
}
