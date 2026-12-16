package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine
import groovy.time.TimeCategory
import org.apache.commons.lang.StringUtils

/**
 * Installer class for the ePO Agent Handler when deployed separate from ePO
 */
class AgentHandler extends EPO {
    AgentHandler(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("Installing AH OnPrem mode")

        Machine epoMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0]
        String databaseName = "EPO_" + appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].getName()
        Machine dbMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DATABASE)[0]

        Credential databaseCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
        Credential mfsCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS)
        StringBuilder ahInstallArgs = new StringBuilder()
        ahInstallArgs.append("/qb EPO_SERVER=${epoMachine.getFqdn()} EPO_PORT=8443 MFSADMINUSERNAME_UE=${mfsCreds.getUsername()} MFSADMINPASSWORD_UE=${mfsCreds.getPassword()}  ")
        if(!appLayerItem.version.startsWith("5.1.3")) {
            ahInstallArgs.append("SQL_SERVER=${dbMachine.getFqdn()}  ")
            ahInstallArgs.append("SQL_DATABASE=${databaseName} SQL_USER=${databaseCreds.getUsername()} SQL_PASSWORD=${databaseCreds.getPassword()} ")
        }

        String userParams = m_aasdk.Config.getUserParamItem("AGENTHANDLER_INSTALL_PARAMS")
        if (!StringUtils.isEmpty(userParams)) {
            // AUTOMATIOO-10188 - Fix inconsistent userParams when requesting FIPS
            userParams = userParams.replace("ENABLEFIPSMODE", "FIPSMODE")
            ahInstallArgs.append(userParams + " ")
        }

        String AHDestinationDir = "${m_aasdk.Config.getAutomationDir()}\\Builds\\AH"
        String installCommand = AHDestinationDir + "\\AgentHandler\\Setup.exe " + ahInstallArgs

        String fullSetupExePath = appLayer.downloadAppLayerItem(appLayerItem)
        String ahDir = new File(fullSetupExePath).getParent()
        String controllerUzippedDir = new File(ahDir).getParent()
        m_aasdk.Log.Debug("controllerUzippedDir is ${controllerUzippedDir}")

        machineList.each {

            Date startTime = new Date()
            // copy the installer
            if(!it.uploadDirectory(controllerUzippedDir, AHDestinationDir)) {
                m_aasdk.Log.Error("Unable to copy AH installer on ${it.name}")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, controllerUzippedDir, it.getName())
            }

            // The ePO Silent Installer won't install necessary prereqs... so we have to do it ourselves.
            if(!super.installVCRedist(it,controllerUzippedDir,AHDestinationDir)){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "VCREDIST", it.getName())
            }

            // run installer
            m_aasdk.Log.Info("Running AH installer on: ${it.name}")
            m_aasdk.Log.Info("InstallCommand: ${installCommand}")
            AResult result = it.execute(installCommand, 600, true)
            if(0 != result.exitCode) {
                m_aasdk.Log.Error("Result: ${result}")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY, appLayerItem, it.getName())
            }

            Date stopTime = new Date()
            m_aasdk.Log.Info("Completed installing AH on: ${it.name} in: ${TimeCategory.minus(stopTime, startTime)}")
        }

        return true
    }

    boolean doConfigure() {

        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)
        AResult result = remoteCommands.Run(RemoteCommand: "AgentMgmt.enableAgentHandler", handlerName: machineList[0].name, status: 1)
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS || result.stdOut.contains("Error")) {
            m_aasdk.Log.Error("running mis.enableAgentHandler failed with error ${result}")
            return false
        } else {
            m_aasdk.Log.Info("running mis.enableAgentHandler passed ${result}")
        }
        return true
    }
}
