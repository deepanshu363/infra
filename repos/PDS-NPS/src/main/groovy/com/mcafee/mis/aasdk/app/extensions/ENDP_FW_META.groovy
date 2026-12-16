package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommand
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer

/**
 * ENS Firewall override for configuration
 */
class ENDP_FW_META extends Extension {
    ENDP_FW_META(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    @Override
    boolean doConfigure() {
        boolean updateFirewall = false
        m_aasdk.Log.Info("ENDP_FW_META Configure: ${this.appLayerItem}")
        ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
        ePOMachines.each { singleEPO ->
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
            EPORemoteCommand remoteCommand = new EPORemoteCommand(m_aasdk)
            /* Adding rule to enable NRA port instead of disabling ENS FW on all endpoints
            m_aasdk.Log.Info("Setting ENS values on ePO ${singleEPO.name}")
            boolean updateFirewall = remoteCommands.updateFirewallAdaptiveMode()
            m_aasdk.Log.Debug("updateFirewallAdaptiveMode() ${singleEPO.name}: ${updateFirewall}")
            */
            String epoVersion = remoteCommands.GetEpoVersion()
            AResult result
            if(epoVersion && epoVersion.startsWith("5.10")) {
                /*
                 * TODO: Remove this WORKAROUND once ePO fixes the issue and no prod configs would re-introduce this issue
                 * Import FW rules policy XML to Allow NRA traffic to avoid pod build failure with ePO 5.10
                 */
                String fileName = "${m_aasdk.Config.projectRoot}\\appLayer\\${this.appLayerItem}\\ePO_5.10_My_Default_Allow_NRA.xml"
                result = remoteCommands.ImportPolicy(fileName)
            } else {
                result = remoteCommand.addPortAllowRuleToENSFWPolicy("Allow NRA", "9092")
            }
            
            m_aasdk.Log.Info("ENS FW Policy result: ${result}")
            if(result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                updateFirewall = true
            } else {
                m_aasdk.Log.Error("ENS FW Policy error message: ${result.message}")
            }
        }

        m_aasdk.Log.Info("ENDP_FW_META Configure: ${updateFirewall}")
        return updateFirewall
    }

    boolean doMVisionConfigure(){
        m_aasdk.Log.Info("MVision ENDP_FW_META Configure: ${this.appLayerItem}")
        Boolean updateFirewall = true
        AResult result
        String newPolicyName = "My Default"
        Integer attempts = 0
        Integer maxAttempts = 3
        ArrayList<Map> policies = new ArrayList<Map>()

        for(int i=1; i <= m_aasdk.Config.getNumberOfTenants() && updateFirewall; i++) {
            EPORemoteCommand remoteCommand = new EPORemoteCommand(m_aasdk, false, m_aasdk.Config.getMVisionTenantUserName(i), Config.getMVisionTenantPassword(i), OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, false, m_aasdk.Config.getMVisionTenantUserName(i), Config.getMVisionTenantPassword(i), OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)

            while(policies.size() == 0 && attempts < maxAttempts ) {
                // duplicate Trellix Default policy to My Default policy before adding NRA rule
                policies = remoteCommands.policyFind(featureName: "Firewall", typeName: "Rules", objectName: "Trellix Default", "ENDP_FW_META")
                attempts++
                m_aasdk.Log.Debug("Searching for Firewall Rules policy 'Trellix Default', attempt ${attempts.toString()} of ${maxAttempts}")
                if(policies.size() == 0) {
                    Thread.sleep(Constants.secondsToMilliseonds(60))
                }
            }

            updateFirewall = (policies.size() > 0)
            m_aasdk.Log.Info("Trellix Default: Found policies ${policies.size()}")
            policies.each {onePolicy ->
                if(!remoteCommands.duplicatePolicy(onePolicy, newPolicyName)) {
                    m_aasdk.Log.Error("Unable to duplicate Firewall 'Trellix Default' Policy.")
                    updateFirewall &= false
                } else {
                    Boolean retry = true
                    attempts = 0
                    maxAttempts = 3
                    while(retry && attempts < maxAttempts ) {
                        if(!remoteCommands.assignPolicyToGroup(newPolicyName, "Firewall", "ENDP_FW_META", "Rules", "My Organization")) {
                            m_aasdk.Log.Error("Unable to assign Firewall 'My Default' Policy.")
                            attempts++
                            Thread.sleep(Constants.secondsToMilliseonds(60))
                        } else{
                            m_aasdk.Log.Info("policy assignment for Firewall 'My Default' Policy was successful.")
                            retry = false
                        }
                    }
                    if(attempts == maxAttempts){
                        updateFirewall &= false
                    }
                }
            }

            if(updateFirewall) {
                result = remoteCommand.addPortAllowRuleToENSFWPolicy("Allow NRA", "9092", m_aasdk.Config.getMVisionTenantUserName(i), Config.getMVisionTenantPassword(i), OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name, true)
                m_aasdk.Log.Info("ENS FW Policy result: ${result} on tenant ${i.toString()}")
                if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    updateFirewall &= false
                    m_aasdk.Log.Error("ENS FW Policy error message: ${result.message}")
                }
            }
        }
        return updateFirewall
    }
}
