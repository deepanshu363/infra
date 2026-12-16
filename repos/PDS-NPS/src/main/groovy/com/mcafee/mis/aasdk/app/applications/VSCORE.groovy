package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine

import static com.mcafee.mis.aasdk.os.Machine.installPowerCliOnCtrl

class VSCORE extends Application {
    VSCORE(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Debug("Installing artifact ${appLayerItem.artifactId} for ${appLayerItem.name}")
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"
        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installResult

        String destDir = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem)
        String pathToArtifactWithinZip =  appLayerItem.path.substring(appLayerItem.path.indexOf("SDK\\"))
        String pathToArtifactOnDest = destDir + "\\" + pathToArtifactWithinZip
        m_aasdk.Log.Trace("Path to the artifact on the endpoints is: ${pathToArtifactOnDest}")
        String artifactPath = appLayer.downloadAppLayerItem(appLayerItem)
        String pathToVSCoreZip = artifactPath.substring(0, artifactPath.indexOf("\\SDK"))
        m_aasdk.Log.Trace("Path to VSCore zip is: ${pathToVSCoreZip}")
        machineList.each {
            if(!it.dirExists(destDir)) {
                if(!it.uploadDirectory(pathToVSCoreZip, destDir)) {
                    m_aasdk.Log.Error("Failed to upload ${pathToVSCoreZip} to ${it.getName()}")
                    return false
                }
            }
        }

        m_aasdk.Log.Trace("Checking for Test Certificates...")
        if(appLayerItem.artifactId.contains("MFEInstallCertsBat")){
            if(!installPowerCliOnCtrl()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "failed to install PowerCLI on the controller")
            }
            m_aasdk.Log.Trace("Installing Test Certificates... ${pathToArtifactOnDest}")
            installResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
                boolean result = installTestCerts(theMachine, pathToArtifactOnDest)
                return result
            }
        }

        m_aasdk.Log.Trace("Checkig for VSCoreMfeHidin...")
        if(appLayerItem.artifactId.contains("VSCoreMfeHidin")) {
            installResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
                boolean result = installVSCore(theMachine, pathToArtifactOnDest)
                return result
            }
        }

        installResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installResult.toString()}")
        return installResult.success
    }

    boolean installVSCore(Machine theMachine, String pathToExe) {
        theMachine.setSecureBootOption(false)
        String cmd = "${pathToExe} -makecab:all.cab -x all.xml"
        m_aasdk.Log.Info("Executing ${cmd} on ${theMachine.name}")
        AResult result = theMachine.execute(cmd, 300, true)
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Error("Failed to execute ${cmd} on machine ${theMachine.getName()}")
            return false
        }
        cmd = "${pathToExe} -installcab:all.cab -guid:{EA334ECD-7513-486B-A265-0C698FACBB06} -log:\"GwyrVscoreinst.log\" -etl:\"GwyrVscoreinst.etl\""
        m_aasdk.Log.Info("Executing ${cmd} on ${theMachine.name}")
        result = theMachine.execute(cmd, 300, true)
        if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Error("Failed to execute ${cmd} on machine ${theMachine.getName()}")
            return false
        }
        return true
    }

    boolean installTestCerts(Machine theMachine, String pathToArtifact) {
        boolean disableSecureBoot
        boolean secureBootFlag
        boolean toReturn

        if(theMachine.isMachineNewerThan(Constants.OSVERSION.WIN10RS2, Constants.OSTYPE.WINDOWS)) {
            if(theMachine.machineInfo.uefi && theMachine.machineInfo.secureBoot) {
                m_aasdk.Log.Info("installTestCerts(): Disabling SecureBoot on this machine ${theMachine.name} before installing TestCerts")
                if(theMachine.setSecureBootOption(false)) {
                    m_aasdk.Log.Info("installTestCerts(): SecureBoot should now be disabled: ${theMachine.name}")
                    toReturn = actuallyInstallsTestCerts(theMachine, pathToArtifact)
                    if(!toReturn) {
                        return false
                    }
                    if(m_aasdk.Config.getUserParamItem("DisableSecureBoot") != null) {
                        disableSecureBoot = m_aasdk.Config.getUserParamItem("DisableSecureBoot").toBoolean()
                        secureBootFlag = true
                    }
                    if(appLayerItem.promotionState != Constants.PROMOTION_STATE.RTW) {
                        m_aasdk.Log.Info("installTestCerts(): VSCore build ${appLayerItem.version} is not an RTW build, SecureBoot should remain disabled for test signed McAfeeTestCerts on ${theMachine.name}")
                    } else if(secureBootFlag && disableSecureBoot) {
                        m_aasdk.Log.Info("installTestCerts(): User parameter \"DisableSecureBoot\" was set to ${disableSecureBoot}, SecureBoot should remain disabled on ${theMachine.name}")
                    } else {
                        if(theMachine.setSecureBootOption(theMachine.machineInfo.secureBoot)) {
                            m_aasdk.Log.Info("installTestCerts(): SecureBoot should now be set properly on ${theMachine.name}. Requested SecureBoot: ${theMachine.machineInfo.secureBoot}")
                        } else {
                            m_aasdk.Log.Error("installTestCerts(): Unable to return ${theMachine.name} to it's desired SecureBoot status: ${theMachine.machineInfo.secureBoot}")
                            return false
                        }
                    }
                } else {
                    m_aasdk.Log.Error("installTestCerts(): Error in disabling SecureBoot on ${theMachine.name}. Test Certs will not be installed.")
                    return false
                }
            } else {
                m_aasdk.Log.Info("UEFI is set to ${theMachine.machineInfo.uefi} and SecureBoot is set to ${theMachine.machineInfo.secureBoot}. Skip disabling SecureBoot for the machine ${theMachine.name}, proceed with installing test certs.")
                toReturn = actuallyInstallsTestCerts(theMachine, pathToArtifact)
            }
        } else {
            //Converting the disk to GPT and changing boot option to UEFI on W10RS machines and lower, or W10RS5x86 fails to boot after converting the disk to GPT and changing the boot option to UEFI.
            m_aasdk.Log.Info("installTestCerts(): Machine ${theMachine.name} is older than W10RS2, do not try to convert disk to GPT and disable SecureBoot.")
            toReturn = actuallyInstallsTestCerts(theMachine, pathToArtifact)
        }
        return toReturn
    }

    boolean actuallyInstallsTestCerts(Machine theMachine, String pathToArtifact) {
        m_aasdk.Log.Info("actuallyInstallsTestCerts(): Executing ${pathToArtifact} in ${theMachine.name}")
        String pwd = new File(pathToArtifact).getParent()
        AResult result = theMachine.execute("cd ${pwd} && ${pathToArtifact}", 60, true)
        if(result.result.contains("The operation completed successfully")) {
            m_aasdk.Log.Info("actuallyInstallsTestCerts(): Test Certs were installed.")
            return true
        }
       else if(result.ResultType != Constants.RESULT_TYPE.SUCCESS || null == result.result || result.result.contains("error has occurred")) {
            m_aasdk.Log.Error("actuallyInstallsTestCerts(): Failed to install test certs with cmd ${pathToArtifact} on machine ${theMachine.getName()}")
            return false
        }
        m_aasdk.Log.Info("actuallyInstallsTestCerts(): Test Certs were installed.")
        return true
    }

    boolean doValidate() {
        boolean overallResult = true

        String VSCORE_REG_64 = "HKLM\\SOFTWARE\\Wow6432Node\\McAfee\\SystemCore"
        String VSCORE_REG_32 = "HKLM\\SOFTWARE\\McAfee\\SystemCore"
        if(appLayerItem.artifactId.contains("VSCoreMfeHidin")) {
            m_aasdk.Log.Info("validate(): ${appLayerItem.artifactId}")
            machineList.each {theMachine ->
                m_aasdk.Log.Debug("Validating VSCORE install on ${theMachine.name}")
                String cmd = "reg query \"${VSCORE_REG_64}\""
                if(theMachine.getOSBitness() == Constants.BITNESS.X32)
                    cmd = "reg query \"${VSCORE_REG_32}\""
                m_aasdk.Log.Info("Executing ${cmd} in ${theMachine.name}")
                AResult result = theMachine.execute(cmd, 600, true)
                String stdOut = result.stdOut
                String searchString = "system_core_version    REG_SZ    ${appLayerItem.version}"
                if(result.ResultType == Constants.RESULT_TYPE.SUCCESS && stdOut.contains(searchString)){
                    addSuccessfulMachine(theMachine)
                    m_aasdk.Log.Info("Verified: ${appLayerItem.artifactId} is installed on machine ${theMachine.getName()} and installed version is ${appLayerItem.version}.")
                } else {
                    addFailedMachine(theMachine)
                    m_aasdk.Log.Error("Failed to install ${appLayerItem.artifactId} on machine ${theMachine.getName()}.")
                    overallResult = false
                }
            }
        }
        return overallResult
    }

}
