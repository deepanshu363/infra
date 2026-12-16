package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.environment.CDA_ON_CDA
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils

class AASDKbld extends CDABase {
    String aasdkBootstrapDir = null
    AASDKbld(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        aasdkBootstrapDir = aasdk.Helper.joinPaths(aasdk.Config.getAutomationDir(), "AASDK")
        sleepBeforeUpload = 5000 //5 secs
        retries = 3
    }

    boolean doInstall() {
        boolean overallResult = true
        m_aasdk.Log.Info("doInstall() ${appLayerItem.name}")
        machineList.each {machine ->
            if(!deployAasdkToWorkers(machine)) {
                m_aasdk.Log.Error("Failed to deploy AASDK to machine ${machine.name}.")
                overallResult &= false
            }
        }
        return overallResult
    }

    boolean doUpgrade(Machine machine) {
        m_aasdk.Log.Info("doUpgrade() ${appLayerItem.name}")
        if(!deployAasdkToWorkers(machine)) {
            m_aasdk.Log.Error("Failed to deploy AASDK to machine ${machine.name}.")
            return false
        }
        return true
    }

    boolean deployAasdkToWorkers(Machine theMachine) {
        CDA_ON_CDA cda_on_cda = new CDA_ON_CDA(m_aasdk, appLayer)
        boolean upgradeResult = true
        // get the AASDK zip
        AppLayerItem aasdkItem = appLayer.config.getAppLayerItemsByName("AASDKbld").get(0)
        String aasdkZip = appLayer.downloadAppLayerItem(aasdkItem)
        Helper.extractZip(aasdkZip, aasdkZip.replace(".zip", ""))
        String aasdkDestZip = "${m_aasdk.Config.getAutomationDir()}\\${aasdkItem.path}"
        //TODO AUTOMATIOO-7358: Uncomment below line
        // String aasdkBuildDir = aasdkDestZip.replace(".zip", "")

        // Copy to C:\Automation\AASDK on both JMA and RPR machines and TODO AUTOMATIOO-7358: C:\Automation\AASDK-<VERSION>-<BLD> (for AUTOMATIOO-7358) folder on the JMA machines
        m_aasdk.Log.Debug("Deleting directory ${aasdkBootstrapDir} on ${theMachine.name}")
        // Delete the root 'c:\Automation\AASDK' directory
        if(!theMachine.deleteDirectory(aasdkBootstrapDir)) {
            m_aasdk.Log.Warn("AASDKbld: Unable to delete ${aasdkBootstrapDir} on ${theMachine.getName()}")
        }
        m_aasdk.Log.Debug("Copying AASDK build ${aasdkZip} to ${aasdkDestZip} on ${theMachine.name}")
        // Create the root 'c:\Automation\AASDK' directory
        if(!theMachine.uploadFile(aasdkZip, aasdkDestZip)) {
            m_aasdk.Log.Error("AASDKbld: Unable to upload ${aasdkZip} to ${aasdkDestZip} on ${theMachine.getName()}")
            return false
        }
        upgradeResult &= theMachine.unzip(aasdkDestZip, aasdkBootstrapDir)
        //TODO AUTOMATIOO-7358: set delete=false above and upgradeResult &= theMachine.unzip(aasdkDestZip, aasdkBuildDir)
        if(!upgradeResult) {
            m_aasdk.Log.Error("Failed to unzip ${aasdkDestZip} to ${aasdkBootstrapDir} on ${theMachine.name}")
            return false
        }
        m_aasdk.Log.Info("Copied the AASDK build contents to ${aasdkBootstrapDir} on ${theMachine.name}")

        if(theMachine.role == Constants.ROLE_TYPE.INTEROPREAPER) {
            String aasdkDir = aasdkItem.path.replace(".zip", "")
            String relativePathToNjtBat = "\\scripts\\wrappers\\njt.bat"
            String sourceNjtBat = aasdkZip.replace(".zip", "") + relativePathToNjtBat

            // Copy to C:\jobs\AASDK-<VERSION>-<BLD> and TODO AUTOMATIOO-7358: C:\Automation\AASDK-<VERSION>-<BLD> folder on the RPR machine (uncomment lines 314-317 once done)
            String rprDest1Zip = "C:\\jobs\\${aasdkItem.path}"
            //String rprDest2Zip = "${m_aasdk.Config.getAutomationDir()}\\${aasdkItem.path}"
            m_aasdk.Log.Debug("Copying AASDK build ${aasdkZip} to ${rprDest1Zip} on ${theMachine.name}")
            // Create the root 'C:\\jobs\\AASDK-<Version>' directory
            if(!theMachine.uploadFile(aasdkZip, rprDest1Zip)) {
                m_aasdk.Log.Error("AASDKbld: Unable to upload ${aasdkZip} to ${rprDest1Zip} on ${theMachine.getName()}")
                return false
            }
            upgradeResult &= theMachine.unzip(rprDest1Zip, rprDest1Zip.replace(".zip", ""))

            String rprDest3Zip = "${m_aasdk.Config.getAutomationDir()}\\AASDK-Latest\\AASDK.zip"
            m_aasdk.Log.Debug("Deleting file ${rprDest3Zip} on ${theMachine.name}")
            // Delete the 'c:\Automation\AASDK-Latest\AASDK.zip' file if it exists
            if(!theMachine.deleteFile(rprDest3Zip)) {
                m_aasdk.Log.Warn("AASDKbld: Unable to delete ${rprDest3Zip} on ${theMachine.getName()}")
            }
            // Create the root 'C:\\Automation\\AASDK-Latest' directory
            m_aasdk.Log.Debug("Copying AASDK build ${aasdkZip} to ${rprDest3Zip} on ${theMachine.name}")
            if(!theMachine.uploadFile(aasdkZip, rprDest3Zip)) {
                m_aasdk.Log.Error("AASDKbld: Unable to upload ${aasdkZip} to ${rprDest3Zip} on ${theMachine.getName()}")
            }

            // theMachine.uploadFile(aasdkZip, rprDest2Zip)
            // upgradeResult &= theMachine.unzip(rprDest2Zip, rprDest2Zip.replace(".zip", ""))
            // Update line 15 in njt.bat to use the jars inside AASDK-<VERSION>-<BLD>
            // cda_on_cda.updateNjtBatFileOnRpr(rpr, sourceNjtBat, rprDest2Zip.replace(".zip", "") + relativePathToNjtBat, aasdkDir)
            upgradeResult &= cda_on_cda.updateNjtBatFileOnRpr(theMachine, sourceNjtBat, "${m_aasdk.Config.getAutomationDir()}\\AASDK${relativePathToNjtBat}", aasdkDir)
            if(!upgradeResult) {
                m_aasdk.Log.Error("Failed to copy the AASDK build contents to ${rprDest1Zip.replace(".zip", "")} on ${theMachine.name} or update njt.bat")
                return false
            }
            m_aasdk.Log.Info("Copied the AASDK build contents to ${rprDest1Zip.replace(".zip", "")} on ${theMachine.name}")
        }

        return upgradeResult
    }

    String getDeployedVersion() {
        List<String> deployedVersions = new ArrayList<>()
        String aasdkVersion = ""
        machineList.each { machine ->
            aasdkVersion = getVersion(machine)
            m_aasdk.Log.Info("${appLayerItem.name}: getDeployedVersion() on machine ${machine} returned ${aasdkVersion}")
            deployedVersions.add(aasdkVersion)
        }
        String lowestVersion = deployedVersions.get(0)
        for(i in 1 .. deployedVersions.size()-1) {
            String currentVersion = deployedVersions.get(i)
            if(Helper.compareVersions(currentVersion, lowestVersion)) {
                lowestVersion = currentVersion
            }
        }
        return lowestVersion
    }

    static String getVersionFallBackToJavaCmd(Machine machine) {
        String aasdkVersion = ""
        try {
            AResult result = machine.execute("java -cp C:\\AUTOMATION\\AASDK\\AASDK-all.jar com.mcafee.mis.aasdk.PodCreation --task getVersion", 300, true)
            aasdkVersion = result.result.toString().tokenize("<")[1].tokenize(">")[0]
            m_aasdk.Log.Debug("AASDKbld.getVersionFallBackToJavaCmd() on machine ${machine} returned ${aasdkVersion}")
        } catch(Exception e) {
            m_aasdk.Log.Warn("AASDKbld.getVersionFallBackToJavaCmd(): Unable to parse the AASDK Version, caught exception:  ${e.getMessage()}")
        }
        return aasdkVersion
    }

    //Execute version.bat to get AASDK version
    static String getVersion(Machine machine) {
        String aasdkVersion = ""
        String pathToVersionBat = Helper.joinPathsEx(machine.getOSType(),getAASDKBootStrapDir(machine), "version.bat")
        try {
            if(machine.fileExists(pathToVersionBat)) {
                AResult result = machine.execute(pathToVersionBat, 300, true)
                m_aasdk.Log.Trace("Result from version.bat execution: ${result.result.toString()}")
                def jsonObject = new JsonSlurper().parseText(result.result.toString())
                aasdkVersion = jsonObject["version"]
                m_aasdk.Log.Debug("AASDKbld.getVersion() on machine ${machine} returned ${aasdkVersion}")
            } else {
                m_aasdk.Log.Warn("AASDKbld.getVersion(): File ${pathToVersionBat} does not exist!")
            }
        } catch(Exception e) {
            m_aasdk.Log.Warn("AASDKbld.getVersion(): Unable to parse the AASDK Version, caught exception:  ${e.getMessage()}")
        } finally {
            if(StringUtils.isEmpty(aasdkVersion)) {
                aasdkVersion = getVersionFallBackToJavaCmd(machine)
            }
        }
        return aasdkVersion
    }

    // Returns true if we are ready for deployment, i.e. there are no java processes running on the JMAs and RPRs.
    boolean getStatus() {
        // Wait upto 30 mins for the java processes to complete
        long startTime = System.currentTimeMillis()
        long endTime = startTime + Constants.minutesToMilliseconds(30)
        boolean readyForDeployment = false
        while(!readyForDeployment && System.currentTimeMillis() < endTime) {
            if(getCountOfInFlightJobs() == 0) {
                readyForDeployment = true
            } else {
                m_aasdk.Log.Debug("${appLayerItem.name} getStatus(): Waiting for the AASDK java processes to complete, sleep for a minute.")
                Thread.sleep(60000)
            }
        }

        return readyForDeployment
    }

    Integer getCountOfInFlightJobs() {
        Integer jobCountTotal = 0
        Integer jobCount
        machineList.each { machine ->
            jobCount = getJobCountForMachine(machine)
            m_aasdk.Log.Info("AASDKbld.getCountOfInFlightJobs(): Jobs in flight on machine ${machine} is ${jobCount}")
            if(jobCount < 0) {
                m_aasdk.Log.Warn("AASDKbld.getCountOfInFlightJobs(): Failed to get job count on machine ${machine}!")
            } else {
                jobCountTotal += jobCount
            }
        }
        return jobCountTotal
    }

    static String getAASDKBootStrapDir(Machine machine){
        return Helper.joinPathsEx(machine.getOSType(), Config.getAutomationDirEx(machine.getOSType()), "AASDK")
    }

    //Execute status.bat on the machine to get a count of jobs in flight.
    static Integer getJobCountForMachine(Machine machine) {
        Integer jobCount = -1
        String pathToStatusBat =  Helper.joinPathsEx(machine.getOSType(),getAASDKBootStrapDir(machine), "status.bat")
        try {
            if(machine.fileExists(pathToStatusBat)) {
                AResult result = machine.execute(pathToStatusBat, 300, true)
                m_aasdk.Log.Trace("Result from status.bat execution: ${result.result.toString()}")
                def jsonObject = new JsonSlurper().parseText(result.result.toString())
                jobCount = (Integer) jsonObject["JobsInFlight"]
                m_aasdk.Log.Debug("AASDKbld.getJobCountForMachine() ${machine} returned ${jobCount}")
            } else {
                m_aasdk.Log.Warn("AASDKbld.getJobCountForMachine(): File ${pathToStatusBat} does not exist!")
            }
        } catch(Exception e) {
            m_aasdk.Log.Warn("AASDKbld.getJobCountForMachine(): Unable to parse the status, caught exception:  ${e.getMessage()}")
        }
        return jobCount
    }

}
