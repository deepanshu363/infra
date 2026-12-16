package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * MDE configuration
 */
class EEPC extends Extension {

    EEPC(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        boolean toReturn = true
        if (m_aasdk.Config.isOnPrem()) {
            ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem, Constants.ROLE_TYPE.EPO)
            ePOMachines.each {singleEPO ->
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
                m_aasdk.Log.Info("Setting MDE values on ePO ${singleEPO.name}")

                /*
                // Encryption exposed as a REST API
                if(!remoteCommands.updateMDEDriveEncryptionPolicies()) {
                    m_aasdk.Log.Error("Enabling all disk drive encryption failed")
                    toReturn = false
                } else {
                    m_aasdk.Log.Info("MDEConfig: updateMDEDriveEncryptionPolicies() true")
                }
                */

                if(!remoteCommands.addRegisteredLDAPServer(singleEPO)) {
                    m_aasdk.Log.Error(" addRegisteredServer() failed")
                } else {
                    m_aasdk.Log.Info("MDEConfig: addRegisteredServer() true")
                }

                if(!remoteCommands.runServerTaskByName("LdapSync.servertasks.ldapsync")) {
                    m_aasdk.Log.Error(" MDEConfig: runServerTask(taskUID) failed")
                    toReturn = false
                } else {
                    m_aasdk.Log.Info("MDEConfig: runServerTask(taskUID) true")
                }

                if(!remoteCommands.addMDEUser()) {
                    m_aasdk.Log.Error(" MDEConfig: addMDEUser failed")
                    toReturn = false
                } else {
                    m_aasdk.Log.Info("MDEConfig: addMDEUser true")
                }

                if(!remoteCommands.disableMDEPrebootScreen()) {
                    m_aasdk.Log.Error(" MDEConfig: disableMDEPrebootScreen failed")
                    toReturn = false
                } else {
                    m_aasdk.Log.Info("MDEConfig: disableMDEPrebootScreen true")
                }

                if(!remoteCommands.mdeUseOnlyUsedSectorsForEncryption()) {
                    m_aasdk.Log.Error(" MDEConfig: mdeUseOnlyUsedSectorsForEncryption failed")
                    toReturn = false
                } else {
                    m_aasdk.Log.Info("MDEConfig: mdeUseOnlyUsedSectorsForEncryption true")
                }

                /*
                    We are not encrypting the machines during deployment.

                ArrayList<Constants.ROLE_TYPE> client = new ArrayList<Constants.ROLE_TYPE>()
                client.add(Constants.ROLE_TYPE.CLIENT)
                String hostnamesCSV = appLayer.getOSLayer().getMachinesByRoleandOSType(client, Constants.OSTYPE.WINDOWS).name.join(",")
                if(!remoteCommands.applyTagToClients(hostnamesCSV, "EE:ALDU")) {
                    m_aasdk.Log.Error("applying tag to client ${hostnamesCSV} has failed")
                    toReturn = false
                } else {
                    m_aasdk.Log.Info("MDEConfig:applyTagToClient() true")
                }

                AResult remoteCommandOut = remoteCommands.WakeUpAgent(hostnamesCSV, 5)
                m_aasdk.Log.Debug(remoteCommandOut)

                //FYI This verification can take upto 60 minutes, for the disk to be encrypted
                appLayer.getOSLayer().getMachinesByRoleandOSType(client, Constants.OSTYPE.WINDOWS).each {winClient ->
                    remoteCommandOut = remoteCommands.WakeUpAgent(winClient.name, 5)
                    m_aasdk.Log.Debug(remoteCommandOut)
                    if(!remoteCommands.getProductPropertyContinuously(winClient.name, "Drive Encryption Agent", 60, 1800, "ESSystem.AOACState")) {
                        m_aasdk.Log.Error("Verifying disk encryption status has failed")
                        toReturn = false
                    } else {
                        m_aasdk.Log.Info("Verifying disk encryption status has passed")
                    }
                }
                */
            }
        } else {
            m_aasdk.Log.Warn("Skipping MDE Configure, not needed in this environment ${aasdk.Config.getPodType()}")
        }
        return toReturn
    }
}
