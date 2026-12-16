package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.Machine

/**
 * Created by psankara on 9/27/2017.
 */
class EPOAGENTMETA extends Extension {
    EPOAGENTMETA(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    @Override
    boolean doConfigure() {
        m_aasdk.Log.Info("MA Configure function()")
        boolean toReturn = true
        if (m_aasdk.Config.isOnPrem()){
            m_aasdk.Log.Info("POD Type is OnPrem.")
            ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
            m_aasdk.Log.Info(ePOMachines.toString())
            ePOMachines.each {singleEPO ->

                m_aasdk.Log.Info("EPO: "+singleEPO.name)
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
                String newPolicyName = "CDADefault"

                String policyextName = Constants.OSLANGUAGE_EXTENSIONINFO.getValueFromOSExtInfo(singleEPO.OSLanguage, "POLICYEXTENSIONNAME")
                String policyTypeName = Constants.OSLANGUAGE_EXTENSIONINFO.getValueFromOSExtInfo(singleEPO.OSLanguage, "POLICYTYPE")
                String policyTypeStr = remoteCommands.getExtensionInfo(singleEPO.getOSLanguage(), policyTypeName, policyextName)
                //String policyTypeStr = Constants.OSLANGUAGE_KEYWORDS.getOSLanguageKeyWords(singleEPO.getOSLanguage(),"POLICYTYPE")

                if(!policyTypeStr) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, "No policy returned in ePo for ${policyTypeName}: ${policyTypeStr}")
                }
                m_aasdk.Log.Debug("OS Language inside MA is ${singleEPO.getOSLanguage()}")
                m_aasdk.Log.Trace("policyTypeStr is ${policyTypeStr}")
                ArrayList<Map> policies = remoteCommands.policyFind(featureName: "McAfee Agent", typeName: policyTypeStr, objectName: "My Default", "EPOAGENTMETA")

                m_aasdk.Log.Info("My Default: Found policies ${policies.size()}")
                policies.each {onePolicy ->
                    if(!remoteCommands.duplicatePolicy(onePolicy, newPolicyName)) {
                        m_aasdk.Log.Error("Unable to duplicate McAfeeAgent Policy.")
                        toReturn = false
                    }
                }

                if(toReturn) {
                    m_aasdk.Log.Info("Modifying ${newPolicyName} policy to allowing auto-reboot for products that require it during deployment.")
                    if(remoteCommands.updateMAPoliciesToSetRebootDuringProductDeployment(newPolicyName, true, policyTypeStr)) {
                        m_aasdk.Log.Info("Successfully modified McAfee Agent policy to allow auto-reboot.")
                    } else {
                        m_aasdk.Log.Error("Failed to modify McAfee Agent policy to allow auto-reboot.")
                        toReturn = false
                    }

                    m_aasdk.Log.Info("Modifying ${newPolicyName} policy to enable MA detailed-logging.")
                    if(remoteCommands.enableMADetailedLogging(newPolicyName, policyTypeStr)) {
                        m_aasdk.Log.Info("Successfully modified McAfee Agent policy to enable detailed-logging.")
                    } else {
                        m_aasdk.Log.Error("Failed to modify McAfee Agent policy to enable detailed-logging.")
                        toReturn = false
                    }

                    //# Disabling this code since now we use framepkg to deploy MA
                    m_aasdk.Log.Info("Modifying ${newPolicyName} to disable P2P (peer to peer) service by default.")
                    if(remoteCommands.enableOrDisablePeerToPeerCommunication(newPolicyName, policyTypeStr,true)) {
                        m_aasdk.Log.Info("Successfully disabled P2P (peer to peer) service in McAfee Agent policy.")
                    } else {
                        m_aasdk.Log.Error("Failed to modify McAfee Agent policy to disable P2P (peer to peer) service.")
                        toReturn =  false
                    }


                    String epoGroupName = Constants.OSLANGUAGE_EXTENSIONINFO.getValueFromOSExtInfo(singleEPO.OSLanguage, "GROUPNAME")
                    String groupExtName = Constants.OSLANGUAGE_EXTENSIONINFO.getValueFromOSExtInfo(singleEPO.OSLanguage, "GROUPEXTENSIONNAME")
                    String groupName = remoteCommands.getExtensionInfo(singleEPO.getOSLanguage(), epoGroupName, groupExtName)
                    //String groupName = Constants.OSLANGUAGE_KEYWORDS.getOSLanguageKeyWords(singleEPO.getOSLanguage(),"GROUPNAME")
                    if(!groupName) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, "No groups in ePo ${groupName}")
                    }

                    m_aasdk.Log.Debug("groupName inside EPOAGENTMETA is ${groupName}")
                    m_aasdk.Log.Info("Assigning McAfee Agent 'General' policy to the 'My Organization' group.")
                    if(remoteCommands.assignPolicyToGroup(newPolicyName, "McAfee Agent", "EPOAGENTMETA", policyTypeStr, groupName)) {
                        m_aasdk.Log.Info("Successfully assigned policy ${newPolicyName} to group My Organization")
                    } else {
                        m_aasdk.Log.Error("Failed to assign policy ${newPolicyName} to group My Organization")
                        toReturn = false
                    }

                }
            }

        } else {
            // TODO: Maybe we should do this for cloud PODs too?
            m_aasdk.Log.Warn("Skipping MA Configure(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        return toReturn

    }
}