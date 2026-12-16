package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine
import groovy.time.TimeCategory
import org.apache.commons.lang.StringUtils

/**
 * Created by kpanahi on 5/22/2020.
 */
class ePOCUTool extends EPO {

    ePOCUTool(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    private static String getLocalLogPath(Machine theMach) {
        return m_aasdk.Helper.joinPaths(m_aasdk.Config.getLogDirectory(), theMach.getName(), "ePOCUToolInstallLogs")
    }

    private static String getRemoteLogPath(Machine theMach) {
        return m_aasdk.Helper.joinPaths(theMach.getUserDirForClients(), "AppData", "Local", "Temp", "1", "McAfeeLogs")
    }

    boolean doInstall() {
        boolean result = false
        if (m_aasdk.Config.isOnPrem()) {
            if(machineList.size() == 0) {
                m_aasdk.Log.Warn("No ePO machines were provided to installEpoCUToolOnPrem(). Skipping ePOCUTool install.")
                result = true
            } else {
                if(installEpoCUToolOnPrem(appLayer, machineList)) {
                    result = true
                }
            }
        } else {
            m_aasdk.Log.Warn("Only OnPrem installation is supported. Skipping ePOCUTool install.")
            result = true
        }

        m_aasdk.Log.Info("doInstall() ${result}")
        return result
    }

    protected boolean installEpoCUToolOnPrem(AppLayer appLayer, ArrayList<Machine> allMachines) {
        m_aasdk.Log.Info("ePOCUTool: Installing OnPrem mode")
        Date overallStartTime = new Date()

        ArrayList<Machine> dbMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DATABASE)
        Machine dbMachine = null
        if(dbMachines != null && dbMachines.size() > 0){
            dbMachine = dbMachines.get(0)
        } else{
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.INVALID_CONFIG,"No SQL Server found")
        }

        String dbPassword = ""
        if(dbMachine.machineInfo.masterVM.toString().toUpperCase() != "DB12VS") {
            ArrayList<Machine> adMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)
            if(adMachines != null && adMachines.size() > 0){
                m_aasdk.Log.Info("Switching DB creds for EPO installation. Will use AD Auth now.")
                Credential databaseCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ACTIVEDIRECTORY)
                dbPassword = databaseCreds.getPassword()
            } else {
                m_aasdk.Log.Info("Switching DB creds for EPO installation. Will use NT Auth now.")
                Credential databaseCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)
                dbPassword = databaseCreds.getPassword()
            }
        } else {
            m_aasdk.Log.Info("Using SQL Server authentication")
            Credential databaseCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
            dbPassword = databaseCreds.getPassword()
        }

        String ePODestinationDir = "${m_aasdk.Config.getAutomationDir()}\\Builds\\ePOCUTool\\"
        String installCommand = "install.bat " + dbPassword

        String fullSetupExePath = appLayer.downloadAppLayerItem(appLayerItem)
        fullSetupExePath = fullSetupExePath.toLowerCase().split("resources")[0]
        String controllerUzippedDir = new File(fullSetupExePath)

        allMachines.each {
            Date startTime = new Date()

            m_aasdk.Log.Info("ePOCUTool: Check if ePO is installed before deploying on: ${it.name}")

            if(!verifyEPOIsFullyUp(it)) {
                if(!restartEPOApplicationServer(it)) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY, "ePOCUTool: ePO is not fully online, so we are unable to continue on.", it.name)
                    return false
                }
            }

            m_aasdk.Log.Info("ePOCUTool: confirmed ePO is installed, upload installer to: ${it.name}")

            // copy the installer
            if(!it.uploadDirectory(controllerUzippedDir, ePODestinationDir)) {
                m_aasdk.Log.Error("ePOCUTool: Unable to upload installer to ${it.name}")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, controllerUzippedDir, it.getName())
                return false
            }

            // Check for CDA Default parameter: epocu_uc_file_replace
            // If true, replace upgrade-compatibility.js file to fix AUTOMATIOO-12319
            CDA cda = new CDA (m_aasdk)
            boolean replaceUCFile = false
            m_aasdk.Log.Info("ePOCUTool: Check if we should replace upgrade-compatibility.js file...")
            if(cda.downloadCDADefault("epocu_uc_file_replace", false)) {
                replaceUCFile = cda.downloadCDADefault("epocu_uc_file_replace", false).toBoolean()
                m_aasdk.Log.Info("ePOCUTool: epocu_uc_file_replace = ${replaceUCFile.toString()}...")
            }
            if(replaceUCFile) {
                m_aasdk.Log.Info("ePOCUTool: Start replacing upgrade-compatibility.js file...")
                String originalFileDirectory = "${ePODestinationDir}resources\\app\\js"
                String newFileDirectory = "\\\\cdafilesrv001.beaeng.mfeeng.org\\SharedData\\EPOUpgrade\\upgrade-compatibility"
                String fileName = "upgrade-compatibility.js"

                m_aasdk.Log.Info("ePOCUTool: Delete original upgrade-compatibility.js file...")
                if(!it.deleteFile(originalFileDirectory+"\\"+fileName)) {
                    m_aasdk.Log.Error("ePOCUTool: Unable to delete upgrade-compatibility.js file...")
                    return false
                }

                m_aasdk.Log.Info("ePOCUTool: Copy new upgrade-compatibility.js file...")
                if(!it.uploadFile(newFileDirectory+"\\"+fileName, originalFileDirectory+"\\"+fileName)) {
                    m_aasdk.Log.Error("ePOCUTool: Unable to upload new upgrade-compatibility.js file...")
                    return false
                }
            }

            m_aasdk.Log.Info("ePOCUTool: stop epo serives before running installer: ${it.name}")
            if(!stopEPOApplicationServer(it)) {
                m_aasdk.Log.Warn("ePOCUTool: Unable to stop epo services on ${it.name}}")
            }

            String[] commands = ["cd ${ePODestinationDir}resources\\app", "${installCommand}"]

            Date installStartTime
            Date installStopTime

            // epo silent updater never terminates (even if it succeeds), thus timesout and execute returns with error. We'll ignore this for now
            // but will run the updater again which should return with "update already installed". We'll set the overall status based on the status
            // of multiple attempts.

            int maxRetries = 5
            int retries = 0
            boolean success = false

            while(!success && retries <= maxRetries) {
                installStartTime = new Date()

                retries++

                m_aasdk.Log.Info("ePOCUTool: Attempt ${retries}, Running installer on: ${it.name}")
                m_aasdk.Log.Trace("ePOCUTool: InstallCommand: " + commands.join(" && "))

                AResult result = it.execute(commands.join(" && "), 360, true)

                m_aasdk.Log.Info("ePOCUTool: InstallCommand returned: ${result.properties.toMapString()}")
                if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                    m_aasdk.Log.Error("ePOCUTool: InstallCommand execution failed")
                    success = false
                } else {
                    if (result.stdOut.toLowerCase().contains("update is already installed")) {
                        m_aasdk.Log.Trace("ePOCUTool: Verified update is installed.")
                        success = true
                    } else {
                        m_aasdk.Log.Warn("ePOCUTool: Failed to install update or verfiy that it's installed")
                        success = false
                    }
                }
                // If this was a PCL issue then bail out early: no amount of retries will help us here.
                if(!success) {
                    ArrayList<String> prodCompatStrs = failureWasProductCompat(it, retries <= 1)
                    if(!prodCompatStrs.isEmpty()) {
                        m_aasdk.Log.Error("ePOCUTool: Product Compatibility Issue: ${prodCompatStrs.join(",")}")
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PRODUCT_COMPATIBILITY, prodCompatStrs.join(","), it.getName())
                    }
                }

                installStopTime = new Date()
                m_aasdk.Log.Info("ePOCUTool: Attempt ${retries} to install update on: ${it.name} took: ${TimeCategory.minus(installStopTime, installStartTime)}")
            }

            if(!success) {
                ArrayList<String> prodCompatStrs = failureWasProductCompat(it)
                if(!prodCompatStrs.isEmpty()) {
                    m_aasdk.Log.Error("ePOCUTool: Product Compatibility Issue: ${prodCompatStrs.join(",")}")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PRODUCT_COMPATIBILITY, prodCompatStrs.join(","), it.getName())
                }
                /* Not sure if we actually want to do this. A failure to download the PCL *might* not cause any issues down the road. It also might!?
                if(failureWasFromPCLDownload(it, false)) {
                    m_aasdk.Log.Error("ePOCUTool: Could not download PCL")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.DEPENDENT_INFRASTRUCTURE, "PCL Could not be downloaded", it.getName())
                }
                */
                m_aasdk.Log.Error("ePOCUTool: Failed to deploy")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY, appLayerItem, it.getName())
            }

            Date stopTime = new Date()
            m_aasdk.Log.Info("ePOCUTool: Completed installation on: ${it.name} in: ${TimeCategory.minus(stopTime, startTime)}")

            if(!verifyEPOIsFullyUp(it)) {
                m_aasdk.Log.Warn("ePOCUTool: ePO is not fully online after installation, but will try to continue, ${it.name}")
            }

            m_aasdk.Log.Info("ePOCUTool: Modify the Orion.properties file")
            if(!modifyOrionProperties(it,"ePOCUTool")){
                m_aasdk.Log.Error("ePOCUTool: modifyOrionProperties() is returning false")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPODEPLOY, appLayerItem, it.getName())
            }

            m_aasdk.Log.Info("ePOCUTool: Completed deployment on: ${it.name}")
        }

        Date overallStopTime = new Date()
        m_aasdk.Log.Info("ePOCUTool: Completed installing OnPrem mode in: ${TimeCategory.minus(overallStopTime, overallStartTime)}")
        return true
    }

    private static boolean harvestLogfiles(Machine theMach) {
        boolean toRet = true
        String localFolder = getLocalLogPath(theMach)
        String installLogFolder = getRemoteLogPath(theMach)
        ArrayList<String> remoteFileList = theMach.listFiles(installLogFolder).reverse()
        remoteFileList.each { oneWholeFile ->
            String justFilename = new File(oneWholeFile).getName()
            String localFile = m_aasdk.Helper.joinPaths(localFolder, justFilename)
            if(!new File(localFile).exists()) {
                if(!theMach.downloadFile(oneWholeFile, localFile)) {
                    m_aasdk.Log.Warn("Unable to download file: ${oneWholeFile}")
                    toRet &= false
                }
            }
        }
        return toRet
    }

    private static boolean failureWasFromPCLDownload(Machine theMach, boolean doHarvest = true) {
        boolean toRet = false
        if(doHarvest) {
            harvestLogfiles(theMach)
        }
        String localFolder = getLocalLogPath(theMach)
        new File(localFolder).listFiles().each {oneFile ->
            m_aasdk.Log.Trace("Processing: ${oneFile.getAbsolutePath()}")
            String content = oneFile.getText()
            if(!StringUtils.isEmpty(content)) {
                if(content.toLowerCase().contains("failed to get pcl file from download site")) {
                    toRet = true
                }
            }
        }
        return toRet
    }

    private static ArrayList<String> failureWasProductCompat(Machine theMach, boolean doHarvest = true) {
        ArrayList<String> toRet = new ArrayList<String>()
        if(doHarvest) {
            harvestLogfiles(theMach)
        }
        String localFolder = getLocalLogPath(theMach)
        new File(localFolder).listFiles().each { oneFile ->
            if(!toRet.isEmpty()) {
                m_aasdk.Log.Trace("Skipping: ${oneFile.getAbsolutePath()}")
                return
            }
            m_aasdk.Log.Trace("Processing: ${oneFile.getAbsolutePath()}")
            ArrayList<String> allLines = oneFile.readLines()
            if(null != allLines) {
                boolean pclIssueDetected = false
                allLines.each { oneLine ->
                    if(pclIssueDetected) {
                        // We know something is wrong. Let's capture the issue!
                        // 2022-04-08T19:45:24.615Z - info: Endpoint Upgrade Assistant 2.1.0.39 (EndpointUpgradeAssistant) -requires Endpoint Upgrade Assistant 2.9.0.17
                        if(oneLine.contains("requires")) {
                            try {
                                // Try sanitizing before inserting... otherwise just take what we found verbatim
                                def matchingGroup = (oneLine =~ /.*info: (.+?)$/)
                                if(matchingGroup && matchingGroup[0].size() == 2) {
                                    toRet.add(matchingGroup[0][1])
                                } else {
                                    toRet.add(oneLine)
                                }
                            } catch (Exception ignore) {
                                toRet.add(oneLine)
                            }
                        }
                    }
                    if(oneLine.toLowerCase().contains("upgrade or remove these product extensions to proceed")) {
                        pclIssueDetected = true
                    }
                }
            }
        }
        // We may capture a bunch of duplicates... so just grab the unique entries
        toRet = toRet.unique()
        return toRet
    }


}
