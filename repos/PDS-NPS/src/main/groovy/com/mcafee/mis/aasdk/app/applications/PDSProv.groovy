package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper
import java.util.concurrent.ConcurrentHashMap

/**
 * PDS-Worker artifact configuration
 */
class PDSProv extends CDABase {
    String installationDirWindows
    PDSProv(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installationDir = "/opt/Interop/PDS-Worker"
        installationDirWindows = aasdk.Helper.joinPaths(aasdk.Config.getAutomationDir(), "PDS-Worker")
        serviceName = "PDS-Worker"
        skipServiceStartup = true
        roleType = Constants.ROLE_TYPE.INTEROPJMA
    }

    boolean doInstall() {
        m_aasdk.Log.Info("PDS-Prov: Installing : ${this.appLayerItem}")

        boolean overallResult = true
        ConcurrentHashMap<String, Boolean> machineStatus = [:]
        ArrayList<Thread> machineThreads = new ArrayList<Thread>()

        machineList.each {theMachine ->
            if(theMachine.getOSType() == Constants.OSTYPE.LINUX){
                m_aasdk.Log.Info("Found that PDS-Prov is be to installed on linux machine: ${theMachine.getName()}")
                Thread eachMachine = Thread.start {
                    try{
                        if(!installApplication(theMachine)){
                            overallResult &= false
                        }
                    }
                    finally {
                        machineStatus.put(theMachine.getName(), overallResult)
                        m_aasdk.Log.syncLog()
                    }
                }
                machineThreads.add(eachMachine)
            } else {
                m_aasdk.Log.Warn("PDS-Prov attempted to install linux artifact on a windows machine. skipping machine:${theMachine.getName()}.")
            }
        }
        m_aasdk.Log.Info("PDS-ProvLinuxInstall | Waiting for threads to complete..")
        machineThreads.each {
            it.join()
        }
        if(machineStatus.values().contains(false)) {
            String failedMachines = (machineStatus.collect {
                if(!it.value) it.key
            } - null).toString()
            m_aasdk.Log.Warn("PDS-ProvLinuxInstall | Installation failed for machines: " + failedMachines)
            return false
        }
        else {
            m_aasdk.Log.Info("PDS-ProvLinuxInstall | Installation Complete")
            return true
        }
    }
    boolean doUpgrade(Machine theMachine){
        //backup
        boolean backUpRes = false
        m_aasdk.Log.Info("PDS-Prov: Backing up current PDS-Prov...")
        if(theMachine.OSType == Constants.OSTYPE.WINDOWS) {
            backUpRes = backupAppFolder(theMachine, installationDirWindows)
        }else if(theMachine.OSType == Constants.OSTYPE.LINUX){
            backUpRes = backupAppFolder(theMachine, installationDir)
        }
        if(!backUpRes) {
            m_aasdk.Log.Error("failed to backup ${appLayerItem.name}, upgrade will not continue")
            return false
        }

        //install the latest bits
        if(!installApplication(theMachine)) {
            m_aasdk.Log.Info("failed to upgrade PDS-Prov for machine :  " + theMachine.getName())
            return false
        }

        //put the old config back into the main script folder
        if(theMachine.OSType == Constants.OSTYPE.WINDOWS) {
            String copyConfigCommand = "copy C:\\cda_upgrade_backup\\PDS-Prov_upgrade_backup\\config.ini ${installationDirWindows}"

            m_aasdk.Log.Info("PDS-Prov: Backing up current PDS-Prov scripts with command: '${copyConfigCommand}' in ${theMachine.name}")
            AResult copyConfigResult =  theMachine.execute(copyConfigCommand,60, true )
            if(copyConfigResult.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("failed to copy old config.ini to the new install location ${appLayerItem.name}")
                return false
            }
        }else if(theMachine.OSType == Constants.OSTYPE.LINUX){
            String copyConfigCommand = "cp /tmp/cda_upgrade_backup/PDS-Prov_upgrade_backup/PDS-Worker/config.ini ${installationDir}"

            m_aasdk.Log.Info("PDS-Prov: Backing up current PDS-Prov scripts with command: '${copyConfigCommand}' in ${theMachine.name}")
            AResult copyConfigResult =  theMachine.execute(copyConfigCommand,60, false )
            if(copyConfigResult.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("failed to copy old config.ini to the new install location ${appLayerItem.name}")
                return false
            }
        }

        return true
    }
    boolean installApplication(Machine theMachine){
        String destinationFullFilePath, cmdExtract, JqmFqdn, cmdInstall
        String appLayerItemDir = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem)
        String sourcePath = m_aasdk.Config.joinPaths(appLayerItemDir, appLayerItem.path.toString())

        if (m_aasdk.getConfig().isStageOrProdUpgrade()) {
            JqmFqdn = m_aasdk.getConfig().getJmsHost();
        }else {
            JqmFqdn = m_aasdk.getConfig().getPodNumber() + "CDAJMSV2." + Constants.CDAonCDADomain;
        }

        try {
            if(theMachine.OSType == Constants.OSTYPE.LINUX){
                destinationFullFilePath = "/tmp/Interop/" + appLayerItem.path.toString()
                cmdExtract = "unzip -o -d ${installationDir} ${destinationFullFilePath}"
                cmdInstall = "/usr/bin/bash --login -c \"python3 ${installationDir}/install.py --JqmFqdn ${JqmFqdn}\""

                //Upload the Zip
                m_aasdk.Log.Info("PDS-Prov: Uploading file from '${sourcePath}' to '${destinationFullFilePath}' on machine : ${theMachine.getName()}")
                if (!theMachine.uploadFile(sourcePath , destinationFullFilePath)) {
                    m_aasdk.Log.Error("Failed to upload file ${sourcePath} to machine ${theMachine.getName()}")
                    addFailedMachine(theMachine)
                    return false
                }
                //extract the zip to opt folder
                m_aasdk.Log.Info("PDS-Prov: Executing '${cmdExtract}' in ${theMachine.name} to extract")
                AResult extractionResult =  theMachine.execute(cmdExtract,60, false )
                if(extractionResult.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                    m_aasdk.Log.Error("Failed to extract zip on machine ${theMachine.getName()}")
                    addFailedMachine(theMachine)
                    return false
                }
                //run the python installer
                m_aasdk.Log.Info("PDS-Prov: Executing '${cmdInstall}' in ${theMachine.name} to extract")
                AResult installResult =  theMachine.execute(cmdInstall,180, false )
                if(installResult.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                    m_aasdk.Log.Error("Failed to run install.py for PDS-Prov on machine ${theMachine.getName()}")
                    addFailedMachine(theMachine)
                    return false;
                }
                return true

            } else if(theMachine.OSType == Constants.OSTYPE.WINDOWS) {
                destinationFullFilePath = m_aasdk.Helper.joinPaths(installationDirWindows, appLayerItem.path.toString())
                cmdInstall = "py ${installationDirWindows}\\install.py --JqmFqdn ${JqmFqdn}\""

                //Upload the Zip
                m_aasdk.Log.Info("PDS-Prov: Uploading file from '${sourcePath}' to '${destinationFullFilePath}' on machine : ${theMachine.getName()}")
                if (!theMachine.uploadFile(sourcePath , destinationFullFilePath)) {
                    m_aasdk.Log.Error("Failed to upload file ${sourcePath} to machine ${theMachine.getName()}")
                    addFailedMachine(theMachine)
                    return false
                }
                //Unzip the zip
                m_aasdk.Log.Debug("PDS-Prov: unzipping file: ${destinationFullFilePath} on ${theMachine.getName()}")
                if(!theMachine.unzip(destinationFullFilePath, installationDirWindows, false)) {
                    m_aasdk.Log.Error("NodeProv: Unable to unzip ${destinationFullFilePath} in ${theMachine.getName()}")
                    addFailedMachine(theMachine)
                    return false
                }
                //run the python installer
                m_aasdk.Log.Info("PDS-Prov: Executing '${cmdInstall}' in ${theMachine.name} to extract")
                AResult installResult =  theMachine.execute(cmdInstall,180, true )
                if(installResult.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                    m_aasdk.Log.Error("Failed to run install.py for PDS-Prov on machine ${theMachine.getName()}")
                    addFailedMachine(theMachine)
                    return false;
                }
                return true

            } else {
                m_aasdk.Log.Error("Failure to install PDSProv to machine ${theMachine.getName()}, Machine os was not windows or linux")
                return false
            }
        }
        catch(Exception ex){
            m_aasdk.Log.Error("PDS-ProvLinuxInstall | Exception ${ex.message}")
            m_aasdk.Log.Warn("PDS-ProvLinuxInstall | Installation failed for machine :  " + theMachine.getName())
            return false;
        }
    }
    String getDeployedVersion() {
        List<String> deployedVersions = new ArrayList<>()
        String pdsProvVersion = ""
        m_aasdk.Log.Debug("${appLayerItem.name}: getDeployedVersion()")
        if(machineList == null || machineList.size() == 0){
            return null
        }

        machineList.each { machine ->
            pdsProvVersion = getVersion(machine)
            m_aasdk.Log.Info("${appLayerItem.name}: getVersion() on machine ${machine.getName()} returned ${pdsProvVersion}")
            deployedVersions.add(pdsProvVersion)
        }
        deployedVersions.removeAll { it == "" }
        String lowestVersion = deployedVersions.get(0)
        if(deployedVersions.size() > 1){
            for(i in 1 .. deployedVersions.size()-1) {
                String currentVersion = deployedVersions.get(i)
                if(Helper.compareVersions(currentVersion, lowestVersion)) {
                    lowestVersion = currentVersion
                }
            }
        }

        return lowestVersion
    }
    //read version.json file
    String getVersion(Machine machine) {
        String pdsProvVersion = ""
        AResult getVersionResult
        try{
            if(machine.OSType == Constants.OSTYPE.WINDOWS){
                getVersionResult = machine.execute("type ${installationDirWindows}\\version.json", 60, true)
            } else if(machine.OSType == Constants.OSTYPE.LINUX){
                getVersionResult = machine.execute("cat ${installationDir}/version.json", 60, false)
            } else {
                m_aasdk.Log.Warn("${appLayerItem.name} getVersion(): unable to check version of PDS-Worker on machine: ${machine.getName()} because it is of OSTYPE: ${machine.OSType.toString()}")
                return pdsProvVersion
            }

            if(getVersionResult.ResultType != null && getVersionResult.ResultType == Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Trace("Result from result.json execution: ${getVersionResult.result.toString()}")
                def jsonObject = new JsonSlurper().parseText(getVersionResult.result.toString())
                pdsProvVersion = jsonObject["version"]
                m_aasdk.Log.Debug("${appLayerItem.name}: getVersion() on machine ${machine} returned ${pdsProvVersion}")
                return pdsProvVersion
            } else {
                m_aasdk.Log.Error("Unable to find version of PDS-Prov in machine: ${machine.getName()}")
                return pdsProvVersion
            }
        } catch(Exception e) {
            m_aasdk.Log.Warn("${appLayerItem.name} getVersion(): Unable to parse the PDS-Worker Version, caught exception:  ${e.getMessage()}")
        }
        return pdsProvVersion
    }
}