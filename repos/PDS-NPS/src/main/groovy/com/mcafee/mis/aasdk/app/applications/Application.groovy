package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.applayeritems.ApplicationItem
import com.mcafee.mis.aasdk.app.deployer.Deployer
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine
import java.time.Duration
import java.time.Instant

/**
 * Base class for application deployments
 */
class Application extends Deployer {
    int installTimeout = 1800

    Application(Core aasdk, AppLayer appLayer, AppLayerItem ali,ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    Map<String, Object> mapOfArgs = new HashMap<>()

    boolean doInstall(boolean upgrade = false) {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"
        mapOfArgs.put("upgrade", upgrade)

        // splunk data
        Map applicationData = [:]
        applicationData.put("applicationName",appLayerItem.name)
        applicationData.put("applicationVersion",appLayerItem.artifactVersion)
        ArrayList<Map> applicationResults = new ArrayList<Map>()
        //------------------------------

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installApplicationResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            Boolean result = false
            try {

                //capture data for splunk
                Map appMachineResults = [:]
                appMachineResults.put("machineName",theMachine.name)
                appMachineResults.put("machineOS",theMachine.machineInfo.os_version)
                appMachineResults.put("bitness",theMachine.machineInfo.bitness)
                appMachineResults.put("machineLanguage",theMachine.machineInfo.osLanguage)
                appMachineResults.put("masterVM",theMachine.machineInfo.masterVM)

                Instant appInstallTime = Instant.now()
                m_aasdk.Log.StartTiming(timingName)
                result = installApplication(theMachine)
                m_aasdk.Log.StopTiming(timingName)
                appMachineResults.put("appInstallTime", Duration.between(appInstallTime,Instant.now()).getSeconds())
                if(result) {
                    appMachineResults.put("result", "success")
                } else{
                    appMachineResults.put("result","fail")
                }
                applicationResults.add(appMachineResults)
            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception during installApplication on ${theMachine.getName}", ex)
            } finally {
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }

            return result
        }
        installApplicationResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installApplicationResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installApplicationResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }

        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installApplicationResult.toString()}")
        applicationData.put("applicationMachines",applicationResults)
        m_aasdk.Splunk.sendApplicationData(applicationData)
        return installApplicationResult.success
    }

    boolean installApplication(Machine theMachine){
        boolean overallResult = true
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String theExecutable
        String targetDir
        UUID uid
        boolean windowsService = false

        if(theMachine.getOSType() != Constants.OSTYPE.WINDOWS) {
            targetDir = "/tmp/Interop/"
            destinationFullFilePath = targetDir + appLayerItem.path
        }

        boolean prependWithCmd = false
        theExecutable = destinationFullFilePath

        if(appLayerItem.path.toString().toLowerCase().endsWith(".exe") || appLayerItem.path.toString().toLowerCase().endsWith(".bat")) {
            prependWithCmd = true
            theExecutable = "\"${theExecutable}\""
        } else if(appLayerItem.path.toString().toLowerCase().endsWith(".msi")) {
            prependWithCmd = true
            theExecutable = theExecutable.replace("//", "/")
            theExecutable = theExecutable.replace("/", "\\\\")
            theExecutable = "msiexec /i \"${theExecutable}\" /L*V ${m_aasdk.Config.getAutomationDir()}/${appLayerItem.getName()}_MSI.log"
        } else if(appLayerItem.path.toString().toLowerCase().endsWith(".msu") && theMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
            windowsService = true
            AResult result = theMachine.execute("sc config wuauserv start= demand", 20, true)
            if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                m_aasdk.Log.Error("sc config wuauserv start= auto failed with error ${result}")
            }
            result = theMachine.execute("net start wuauserv", 20, true)
            if(Constants.RESULT_TYPE.SUCCESS == result.ResultType || result.Result.contains("already been started")) {
                m_aasdk.Log.Info("net start wuauserv result: ${result}")
            } else {
                m_aasdk.Log.Error("net start wuauserv failed with error ${result}")
            }
            prependWithCmd = true
            theExecutable = theExecutable.replace("//", "/")
            theExecutable = theExecutable.replace("/", "\\\\")
            theExecutable = "wusa \"${theExecutable}\""
        } else if(appLayerItem.path.toString().toLowerCase().endsWith(".rpm")) {
            theExecutable = "\"${theExecutable.replace('\\', '/')}\""
            if((Boolean)mapOfArgs.get("upgrade")) {
                theExecutable = "rpm -Uvh ${theExecutable}"
            } else {
                theExecutable = "rpm -ivh ${theExecutable}"
            }
        } else if(appLayerItem.path.toString().toLowerCase().endsWith("rpm.bim")) {
            theExecutable = "\"${theExecutable.replace('\\', '/')}\""
            AResult ret = theMachine.execute("chmod +x ${theExecutable}", 3)
            if(Constants.RESULT_TYPE.SUCCESS != ret.ResultType) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "chmod", theMachine.getName())
            }

            theExecutable = "bash ${theExecutable} -s"

        } else if(appLayerItem.path.toString().toLowerCase().endsWith(".tar.gz")) {
            Constants.OSVERSION machineVer = theMachine.getOSVersion()
            uid = UUID.randomUUID()
            if(machineVer == Constants.OSVERSION.CENTOS || machineVer == Constants.OSVERSION.CENTOS6X || machineVer == Constants.OSVERSION.CENTOS7X || machineVer == Constants.OSVERSION.CENTOS8X
                || machineVer == Constants.OSVERSION.REDHAT || machineVer == Constants.OSVERSION.MLOS || machineVer == Constants.OSVERSION.MLOS32 || machineVer == Constants.OSVERSION.MLOS3X
                || machineVer == Constants.OSVERSION.MLOS2X || machineVer == Constants.OSVERSION.ORL7UEK5 || machineVer == Constants.OSVERSION.ORL7X || machineVer == Constants.OSVERSION.ORL8X || machineVer == Constants.OSVERSION.ORL9X || machineVer == Constants.OSVERSION.ORL6X
                || machineVer == Constants.OSVERSION.FEDS3X || machineVer == Constants.OSVERSION.FEDW3X || machineVer == Constants.OSVERSION.SLOS || machineVer == Constants.OSVERSION.ORL10X ) {
                theExecutable = "bash -c \"yum -y -q --nogpgcheck localinstall ${targetDir}${uid.toString()}/*.rpm\""
            } else if(machineVer == Constants.OSVERSION.DEBIAN || machineVer == Constants.OSVERSION.UBUNTU) {
                //the below will most likely not work with package dependencies
                theExecutable = "dpkg -i ${theExecutable}"
            }
        } else if(appLayerItem.path.toString().toLowerCase().endsWith(".deb")) {
            theExecutable = "dpkg -i ${theExecutable}"
        } else if(appLayerItem.path.toString().toLowerCase().endsWith(".dmg")) {
            theExecutable = "${targetDir}dmginstall.sh ${theExecutable}"
        } else if(appLayerItem.path.toString().toLowerCase().endsWith(".ps1")) {
            prependWithCmd = true
            theExecutable = "powershell -File ${destinationFullFilePath} "
        } else if(appLayerItem.path.toString().toLowerCase().endsWith(".hexlic")){
            m_aasdk.Log.Info("just want to copy it.")
        } else {
            m_aasdk.Log.Warn("We got an applayer item here that we might not want to install as an application or not supported ${appLayerItem}")
            return true
        }
        appLayerItem.options.each {
            theExecutable += " " + it.toString()
        }

        if(mapOfArgs.containsKey(theMachine.getName().toLowerCase())) {
            String requiredParameters = (String) mapOfArgs.get(theMachine.getName().toLowerCase())
            m_aasdk.Log.Debug("Required parameters are " + requiredParameters)
            theExecutable += ' ' + requiredParameters
        }

        m_aasdk.Log.Info("attrs are ${appLayerItem.attrs}")
        boolean uploadParent = false
        appLayerItem.attrs.each {
            if(it.toLowerCase().contains("include_all_files")) {
                uploadParent = true
            }
        }

        //#TODO: Match the applayer item artifact id with deployment item artifact id for the machine

        m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")
        m_aasdk.Log.Debug(appLayerItem.toString())

        // Upload dmginstall.sh if we're installing MAC stuff.
        if (appLayerItem.path.toString().toLowerCase().endsWith(".dmg")) {
            String src = m_aasdk.Config.getProjectRoot() + "/appLayer"
            if(!theMachine.uploadFile(src, targetDir, "dmginstall.sh")) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "dmginstall.sh", theMachine.getName())
            }
            AResult ret = theMachine.execute("chmod +x ${targetDir}dmginstall.sh", 3)
            if(Constants.RESULT_TYPE.SUCCESS != ret.ResultType) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "chmod", theMachine.getName())
            }
        }

        // upload to each system and run exe with options
        String itemPath = appLayer.downloadAppLayerItem(appLayerItem)
        if(null == itemPath) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERLOCATE, appLayerItem.artifactIdAndVbp)
        }
        if(uploadParent) {
            String destPathToParent = new File(destinationFullFilePath).getParent().replace("_zip", ".zip")
            String itemPathParent = new File(itemPath).getParent().replace("_zip", ".zip")
            m_aasdk.Log.Debug("Uploading ${itemPathParent} to ${destPathToParent}")
            if(!theMachine.uploadFile(itemPathParent, destPathToParent)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPathParent).getName(), theMachine.getName())
            }
            if (!theMachine.unzip(destPathToParent, destPathToParent.replace(".zip", "_zip"))) {
                m_aasdk.Log.Error("Failed to unzip the zipped directory ${destPathToParent}")
                return false
            }
            m_aasdk.Log.Debug("Unzipped ${destPathToParent} and deleted zip on ${theMachine.getName()}")
        } else {
            if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
            }
        }

        // unpack tar.gz
        if (appLayerItem.path.toString().toLowerCase().endsWith(".tar.gz")){
            theMachine.execute("mkdir -p ${targetDir}${uid.toString()}/", 30,false)
            AResult ret = theMachine.execute("tar -zxvf ${destinationFullFilePath} -C ${targetDir}${uid.toString()}/",60,false)
            if(ret.ResultType != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("failed to unpack tar file from ${destinationFullFilePath} to ${targetDir}${uid.toString()}")
                overallResult = false
            }
        }
        if(appLayerItem.path.toString().toLowerCase().endsWith(".hexlic")) {
            theMachine.uploadFile(itemPath,"C:\\Program Files\\IDA Free 9.0\\")
            return true
        }
        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
        AResult installOutcome = theMachine.execute(theExecutable, installTimeout, prependWithCmd)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
        overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS

        if(windowsService) {
            Thread.sleep(30000) //In case of powershell wait for it to be done really
            AResult result = theMachine.execute("net stop wuauserv", 20, true)
            if (Constants.RESULT_TYPE.SUCCESS == result.ResultType || result.result.toString().contains("Update service is not started")) {
                m_aasdk.Log.Info("net stop wuauserv result: ${result}")
            } else {
                overallResult = false
                m_aasdk.Log.Error("net stop wuauserv failed with error ${result}")
            }
        }
        return overallResult
    }

    public boolean  doDebug(){
        return true
    }

    public void RebootIfNeeded() {
        if(this.appLayerItem.attrs.contains("REBOOT")) {
            boolean statusOfLastAttempt = true
            int maxRetries = 3
            while(maxRetries > 0) {
                // If the AppLayerItem says we need to reboot, then we'll reboot and wait.
                statusOfLastAttempt = this.appLayer.getOSLayer().rebootMachines(this.machineList)
                if(!statusOfLastAttempt) {
                    // Power on the VMs async if the reboot didn't appear to work.
                    // This also effectively waits for NRA... which is what we ultimately want.
                    statusOfLastAttempt = this.appLayer.getOSLayer().powerOnMachinesAsync(this.machineList)
                } else {
                    this.machineList.each { oneMach ->
                        statusOfLastAttempt &= oneMach.waitForNra(1200)
                    }
                }
                if(statusOfLastAttempt) {
                    break
                } else {
                    maxRetries--
                    m_aasdk.Log.Info("NRA is not back up and running on some clients after reboot, retrying ${maxRetries} more time(s)")
                }
            }
            if(!statusOfLastAttempt) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.INFRASTRUCTURE_GENERIC, "RebootIfNeeded", this.machineList)
            }
            m_aasdk.Log.Debug("Machines successfully rebooted")
        }
    }

    boolean doValidate(){
        return true
    }
}
