package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper

/**
 * Java configuration
 */
class BEAENG_ePO_MA_Exe extends Application {
    BEAENG_ePO_MA_Exe(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        // TODO: Remove all of doConfigure() during CleanLab.impl(), probably better to remove the product itself!
        boolean toReturn = true
        AResult result
        
        // Trigger MA collect and send props on ALL machines
        machineList.each { thisMachine ->
            if (!triggerMACmds(thisMachine)) {
                toReturn &= false
            }
        }
                
        long endTime = System.currentTimeMillis() + Constants.minutesToMilliseconds(30)
        
        // On the controller: Check if ENS FW is installed, enabled
        // TODO: Do we need this on other machines ex: CDA_CDA pod??
        boolean ensFirewallEnabled = false
        ArrayList<Machine> controllers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        
        if(controllers.isEmpty()) {
            // Never, but just in case - nothing more to do!
            toReturn &= true
            return toReturn
        }
        
        Machine thisMachine = controllers[0]
        while(System.currentTimeMillis() < endTime) {
            ensFirewallEnabled = isEnsFirewallEnabled(thisMachine)
            if (ensFirewallEnabled) {
                break
            } else {
                // Checking NRA status because ENS FW blocks NRA for a time window 
                if (thisMachine.isNraRunning()) {
                    triggerMACmds(thisMachine)
                }
            }
            Thread.sleep(Constants.secondsToMilliseonds(30))
        }
        m_aasdk.Log.Trace("BEAENG_ePO_MA_Exe(): Detected ENS Firewall Enabled status=${ensFirewallEnabled} on ${thisMachine.name}")
        
        // Check ePortal can callback (i.e call GetVersion on this controller). Note I don't set fail status
        boolean reachableStatus = false
        String ePortalHost = m_aasdk.Config.getEportalUrl()
        if (null != ePortalHost) {
            // Wait for ENS FW to start allowing incoming http on port 7071
            endTime = System.currentTimeMillis() + Constants.minutesToMilliseconds(15)
            while(System.currentTimeMillis() < endTime) {
                reachableStatus = checkEportalCallback(ePortalHost, thisMachine.getFqdn())
                if (reachableStatus) {
                    break
                } else {
                    if (thisMachine.isNraRunning()) {
                        triggerMACmds(thisMachine)
                    }
                }
                Thread.sleep(Constants.secondsToMilliseonds(30))
            }
        }
        
        if (reachableStatus) {
            m_aasdk.Log.Trace("BEAENG_ePO_MA_Exe(): Eportal api callback result=${reachableStatus}")
        } else {
            m_aasdk.Log.Error("BEAENG_ePO_MA_Exe(): Eportal api callback result=${reachableStatus}")
        }

        return toReturn
    }
    
    boolean isEnsFirewallEnabled(Machine thisMachine) {
        // TODO: For controller, try to execute local command using groovy string.execute() to avoid ENS FW blocking NRA call. Though this detection has to be added in Machine.groovy first :-(
        boolean toReturn = false
        AResult result
        if (thisMachine.isNraRunning()) {            
            m_aasdk.Log.Info("BEAENG_ePO_MA_Exe(): Running FwInfo on ${thisMachine.name}")
            result = thisMachine.execute("\"C:\\Program Files\\Common Files\\McAfee\\SystemCore\\fwinfo.exe\" -Summary", 5, true, 0)
            // m_aasdk.Log.Trace("BEAENG_ePO_MA_Exe(): FwInfo.exe returned got result ${result}")  // Too noisy...
            if (result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                return result.result.contains("Firewall Policy")
            }
        }
        return false
    }
    
    boolean triggerMACmds(Machine thisMachine=null) {
        boolean toReturn = true
        AResult result
        
        // Force MA collect and send props
        result = thisMachine.cmdAgentCollectProperties()
        m_aasdk.Log.Trace("BEAENG_ePO_MA_Exe(): Initiating MA collect and send props on ${thisMachine.name} got result ${result.ResultType}")
        if (result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            // Sleeping because the call to MA cmdagent.exe is async
            Thread.sleep(Constants.secondsToMilliseonds(15))
        } else {
            toReturn &= false
        }
        
        // Force MA check new policies
        result = thisMachine.cmdAgentCheckPolicies()
        m_aasdk.Log.Trace("BEAENG_ePO_MA_Exe(): Initiating MA check new policies on ${thisMachine.name} got result ${result.ResultType}")
        if (result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            // Sleeping because the call to MA cmdagent.exe is async
            Thread.sleep(Constants.secondsToMilliseonds(15))
        } else {
            toReturn &= false
        }
        
        // Force MA enforce policies
        result = thisMachine.cmdAgentEnforcePolicies()
        m_aasdk.Log.Trace("BEAENG_ePO_MA_Exe(): Initiating MA enforce policies on ${thisMachine.name} got result ${result.ResultType}")
        if (result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            // Sleeping because the call to MA cmdagent.exe is async
            Thread.sleep(Constants.secondsToMilliseonds(15))
        } else {
            toReturn &= false
        }
        
        return toReturn
    }
    
    boolean checkEportalCallback(String ePortalHost, String controllerHost) {
        String eportalRequestUrl = "http://${ePortalHost}/Services/Provisioning/CDA/canWePingIt?url=http://${controllerHost}:7071/v1/GetVersion"
        int timeout = Constants.secondsToMilliseonds(30)
        try {
            String responseContent = eportalRequestUrl.toURL().getText(connectTimeout:timeout, readTimeout: timeout)
            Map eportalResult = new JsonSlurper().parseText(responseContent)
            if (false == eportalResult.get("Success")) {
                m_aasdk.Log.Trace("BEAENG_ePO_MA_Exe(): Eportal api callback returned undesirable result=${eportalResult}")
            } else {
                return true
            }
        } catch (Exception exception) {
            m_aasdk.Log.Trace("BEAENG_ePO_MA_Exe(): Eportal api call got exception=${exception.message}")
        }
        return false
    }
}
