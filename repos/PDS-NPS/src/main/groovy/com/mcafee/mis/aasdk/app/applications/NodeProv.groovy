package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils

class NodeProv extends CDABase {
    NodeProv(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        sleepBeforeUpload = 5000 // 5 secs
        retries = 5
    }

    private static getNpsBaseDir(Machine oneMach) {
        return oneMach.localizedPath(m_aasdk.Config.getAutomationDirEx(oneMach.OSType), "NodeProv")
    }

    boolean doInstall() {
        boolean overallResult = true
        machineList.each {oneMach ->
            if(!installOrUpgradeNps(oneMach)) {
                m_aasdk.Log.Error("Installing NPS failed.")
                overallResult &= false
            }
        }
        return overallResult
    }

    boolean doUpgrade(Machine machineToUpgrade) {
        if(!installOrUpgradeNps(machineToUpgrade)) {
                m_aasdk.Log.Error("Upgrading NPS failed.")
                return false
        }
        return true
    }

    boolean installOrUpgradeNps(Machine oneMach) {
        String destDirForMach = getNpsBaseDir(oneMach)
        boolean overallResult = true

        try {
            m_aasdk.Log.Info("Installing ${appLayerItem.artifactId} on ${oneMach.getName()}")

            String srcFile = appLayer.downloadAppLayerItem(appLayerItem)
            if(StringUtils.isEmpty(srcFile)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERLOCATE, appLayerItem.artifactIdAndVbp)
            }
            String destFile = oneMach.localizedPath(destDirForMach, "NodeProv.zip")

            m_aasdk.Log.Debug("NodeProv: Deleting ${destFile} on ${oneMach.getName()}")
            // Delete NodeProv.zip so the ensuing upload is cleaner.
            if(oneMach.fileExists(destFile) && !oneMach.deleteFile(destFile)) {
                m_aasdk.Log.Warn("NodeProv: Unable to delete ${destFile} on ${oneMach.getName()}")
            }

            m_aasdk.Log.Debug("Uploading ${srcFile} to ${destFile}")
            if(!oneMach.uploadFile(srcFile, destFile)) {
                m_aasdk.Log.Error("NodeProv: Unable to upload ${srcFile} to ${oneMach.getName()}")
                overallResult &= false
            }

            m_aasdk.Log.Debug("Unzipping file: ${destFile} on ${oneMach.getName()}")
            if(!oneMach.unzip(destFile, destDirForMach, false)) {
                m_aasdk.Log.Error("NodeProv: Unable to unzip ${destFile} in ${oneMach.getName()}")
                overallResult &= false
            }

            if(oneMach.OSType == Constants.OSTYPE.LINUX) {
                AResult chmodRes = oneMach.execute("/bin/bash -c \"cd ${destDirForMach} && chmod +x *.sh\"", 30, true)
                m_aasdk.Log.Trace("Result from chmod execution: ${chmodRes.result?.toString()}")
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("Caught Exception in NodeProv.doInstall(): ${ex.getMessage()}")
            overallResult &= false
        }

        m_aasdk.Log.Info("Installing ${appLayerItem.artifactId} result: ${overallResult}")
        return overallResult
    }

    String getDeployedVersion() {
        List<String> deployedVersions = new ArrayList<>()
        String npsVersion = ""
        m_aasdk.Log.Debug("${appLayerItem.name}: getDeployedVersion()")
        machineList.each { machine ->
            npsVersion = getVersion(machine)
            m_aasdk.Log.Info("${appLayerItem.name}: getDeployedVersion() on machine ${machine} returned ${npsVersion}")
            deployedVersions.add(npsVersion)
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
        String destDirForMach = getNpsBaseDir(machine)
        String npsVersion = ""
        String jarLocation = machine.localizedPath(destDirForMach, "NodeProv.jar")
        String getVersionCommand = "java -cp ${jarLocation} com.mcafee.mis.aasdk.ProvJob --task getVersion"
        try {
            AResult result = machine.execute(getVersionCommand, 300, true)
            npsVersion = result.result.toString().tokenize("<")[1].tokenize(">")[0]
            m_aasdk.Log.Debug("NodeProv.getVersionFallBackToJavaCmd() on machine ${machine} returned ${npsVersion}")
        } catch(Exception e) {
            m_aasdk.Log.Warn("NodeProv.getVersionFallBackToJavaCmd(): Unable to parse the NPS Version, caught exception:  ${e.getMessage()}")
        }
        return npsVersion
    }

    //Execute version.bat to get AASDK version
    static String getVersion(Machine machine) {
        String destDirForMach = getNpsBaseDir(machine)
        String npsVersion = ""
        String versionCmd = machine.OSType == Constants.OSTYPE.WINDOWS ? "version.bat" : "version.sh"
        String pathToVersionCmd = machine.localizedPath(destDirForMach, versionCmd)
        try {
            if(machine.fileExists(pathToVersionCmd)) {
                if(machine.OSType == Constants.OSTYPE.LINUX) {
                    AResult chmodRes = machine.execute("cd ${destDirForMach} && chmod +x *.sh", 30, true)
                    m_aasdk.Log.Trace("Result from chmod execution: ${chmodRes.result?.toString()}")
                }
                AResult result = machine.execute("cd ${destDirForMach} && ${pathToVersionCmd}", 300, true)
                m_aasdk.Log.Trace("Result from ${versionCmd} execution: ${result.result.toString()}")
                def jsonObject = new JsonSlurper().parseText(result.result.toString())
                npsVersion = jsonObject["version"]
                m_aasdk.Log.Debug("NodeProv.getVersion() on machine ${machine} returned ${npsVersion}")
                return npsVersion
            } else {
                m_aasdk.Log.Warn("NodeProv.getVersion(): File ${pathToVersionCmd} does not exist! Fall back to java cmd.")
            }
        } catch(Exception e) {
            m_aasdk.Log.Warn("NodeProv.getVersion(): Unable to parse the NPS Version, caught exception:  ${e.getMessage()}")
        } finally {
            if(StringUtils.isEmpty(npsVersion)) {
                npsVersion = getVersionFallBackToJavaCmd(machine)
            }
        }
        return npsVersion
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
                m_aasdk.Log.Debug("${appLayerItem.name} getStatus(): Waiting for the NPS java processes to complete, sleep for a minute.")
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
            m_aasdk.Log.Info("${appLayerItem.name} getCountOfInFlightJobs(): Jobs in flight on machine ${machine} is ${jobCount}")
            if(jobCount < 0) {
                m_aasdk.Log.Warn("${appLayerItem.name} getCountOfInFlightJobs(): Failed to get job count on machine ${machine}!")
            } else {
                jobCountTotal += jobCount
            }
        }
        return jobCountTotal
    }

    //Execute status.bat on the machine to get a count of jobs in flight.
    static Integer getJobCountForMachine(Machine machine) {
        String destDirForMach = getNpsBaseDir(machine)
        Integer jobCount = -1
        String statusCmd = machine.OSType == Constants.OSTYPE.WINDOWS ? "status.bat" : "status.sh"
        String pathToStatusCmd = machine.localizedPath(destDirForMach, statusCmd)
        try {
            if(machine.fileExists(pathToStatusCmd)) {
                if(machine.OSType == Constants.OSTYPE.LINUX) {
                    AResult chmodRes = machine.execute("cd ${destDirForMach} && chmod +x *.sh", 30, true)
                    m_aasdk.Log.Trace("Result from chmod execution: ${chmodRes.result?.toString()}")
                }
                AResult result = machine.execute("cd ${destDirForMach} && ${pathToStatusCmd}", 300, true)
                m_aasdk.Log.Trace("Result from ${statusCmd} execution: ${result.result.toString()}")
                def jsonObject = new JsonSlurper().parseText(result.result.toString())
                jobCount = (Integer) jsonObject["JobsInFlight"]
                m_aasdk.Log.Debug("NodeProv.getJobCountForMachine() ${machine} returned ${jobCount}")
            } else {
                m_aasdk.Log.Warn("NodeProv.getJobCountForMachine(): File ${pathToStatusCmd} does not exist!")
            }
        } catch(Exception e) {
            m_aasdk.Log.Warn("NodeProv.getJobCountForMachine(): Unable to parse the status, caught exception:  ${e.getMessage()}")
        }
        return jobCount
    }

}
