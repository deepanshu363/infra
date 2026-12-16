package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.AppLayerItemDownloader
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.app.extensions.Extension
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Logger
import com.mcafee.mis.aasdk.common.MvisionData
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.service.aws.AWSService
import org.apache.commons.lang.StringUtils

/*
* Deploy the EPO server stack using mvepoawsctl
*/

class MvEpoAwsCtl extends Application {
    String localGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")
    String mvepoawsctlCmdPrefix = "cd ${localGitAWSDir} && mvepoawsctl.exe --disable-update"
    ArrayList<String> tenantNames =  new ArrayList<String>()
    ArrayList<String> tenantPassword =  new ArrayList<String>()
    MvisionData mvisionData

    MvEpoAwsCtl(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        mvisionData =  new MvisionData(m_aasdk, appLayer)
    }

    boolean doInstall() {
        boolean overAllStatus = true
        String podName = "${m_aasdk.Config.getMvisionPodName().toLowerCase()}"
        String podSize = m_aasdk.Config.getMVisionPodSize()
        String region = m_aasdk.Config.getUserParamItem("aws_default_region")
        String owner = m_aasdk.Config.getUserParamItem("aws_user_email")

        ArrayList<Machine> controllers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        Machine mvisionePOMachine
        if (!controllers.isEmpty()) {
            mvisionePOMachine = controllers[0]
        }
        ArrayList<Machine> virtualMvisionEpos = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.MVISION_EPO)
        Machine virtualMvisionePOMachine = null
        if (!virtualMvisionEpos.isEmpty()) {
            virtualMvisionePOMachine = virtualMvisionEpos[0]
        }

        // TODO: Handle cost control, disable appdynamics reporting

        // TODO: Lets run AWS configure. IF REALLY NEEDED, move to i.e AppLayer.groovy's preReqForAWS()
        // We need AWS CLI to be configured for destroy call to work later. See https://github-lvs.corpzone.internalzone.com/newco/epo-cloudsaas/issues/534
        // We may also need AWS CLI configured for any operations within the lifetime of the pod, where the CLI tool require aws creds intact.
        if (!configureAwsCli(region)) {
            overAllStatus = false
            m_aasdk.Log.Error("Configure of AWS CLI Failed")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name, mvisionePOMachine.name)
        }

        // Create the pod-spec.yml in same folder as CLI tool
        try {
            new File(localGitAWSDir,"pod-spec.yaml").withWriter('utf-8') { writer ->
                writer.writeLine "region: ${region}"
                writer.writeLine "owner: ${owner}"
                writer.writeLine "environment: ${podSize}"
                writer.writeLine "artifacts_tag: ci/master/edge"
                writer.writeLine "artifacts_hash: \"\""
                writer.writeLine "config_tag: ${podSize}"
            }
        } catch (Exception ex) {
            overAllStatus = false
            m_aasdk.Log.Error("Failed to create ${localGitAWSDir}\\pod-spec.yaml: ${ex.getMessage()}")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name, mvisionePOMachine.name)
        }

        // Actually start creating the pod
        String podSpecFile = "pod-spec.yaml"
        String createPodCommand = "${mvepoawsctlCmdPrefix} create pod -f ${podSpecFile} -p ${podName}"
        int timeoutSecs = 3 * 60 * 60 // Timeout in 3 hours
        m_aasdk.Log.Info("Running createPodCommand=${createPodCommand} with timeoutSecs=${timeoutSecs}...")
        AResult mvepoawsctl_result = mvisionePOMachine.execute(createPodCommand, timeoutSecs, true)
        m_aasdk.Log.Info("AResult from mvepoawsctl.exe is ${mvepoawsctl_result.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
        if (mvepoawsctl_result.ResultType != Constants.RESULT_TYPE.SUCCESS || !mvepoawsctl_result.getFinished() || mvepoawsctl_result.getExitCode() != 0 ){
            overAllStatus = false
            m_aasdk.Log.Error("Running mvepoawsctl did not succeed")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name, mvisionePOMachine.name)
        }

        // Write POD Output
        // TODO: Note the path and format has changed. Does it break any consumer of this output? Also if this failed, should we fail the pod??
        String getOutputCmd = "${mvepoawsctlCmdPrefix} get output --pod-name ${podName}"
        mvepoawsctl_result = mvisionePOMachine.execute(getOutputCmd, timeoutSecs, true)
        m_aasdk.Log.Info("AResult from mvepoawsctl.exe get output is ${mvepoawsctl_result.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")

        // TODO: This may not be needed after all??
        if (!appLayer.appLayerHelper.waitForEPOCoreReadyStatus(30)) {
            overAllStatus = false
            m_aasdk.Log.Error("MVisionEPOSetupExe::doInstall() Unexpected EPOCore ready-status")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.GATEWAYTIMEOUT, appLayerItem.name, mvisionePOMachine.name)
        }

        /*
        // TODO: Maybe we need this later, who knows ;-)
        if (!appLayer.appLayerHelper.waitForAllEC2InstancesToBeRunning(appLayer.appLayerHelper.createAWSService(), podName, 120)) {
            overAllStatus = false
            m_aasdk.Log.Error("MVisionEPOSetupExe::doInstall(): EC2 Instances for pod ${podName} are not running.")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.GATEWAYTIMEOUT, appLayerItem.name, mvisionePOMachine.name)
        }
        */

        if (!checkinExtensions(mvisionePOMachine, virtualMvisionePOMachine, podSpecFile, "${podName}${m_aasdk.getConfig().getMvisionPodPartition()}")){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOEXTENSIONCHECKIN, "(one OR multiple extensions)", mvisionePOMachine.name)
        }

        //TODO Explore adding validation here to check if tenant was created
        int intTenants = m_aasdk.getConfig().getNumberOfTenants()
        int retryTenantCreation =  1
        boolean tenantStatus = false
        while (!tenantStatus && retryTenantCreation<=10) {
            for (int x = 1;x <= intTenants; x++) {
                tenantNames.add("${m_aasdk.Config.createMvisionTenantUserName()}")
                tenantPassword.add(m_aasdk.getConfig().createMvisiontenantUserPassword())
            }
            tenantStatus = createTenant()
            m_aasdk.Log.Info("Return value from the tenant creation API is ${tenantStatus}")

            if (tenantStatus) {
                tenantStatus = activateTenant()
                m_aasdk.Log.Debug("Return value from the tenant activation API is ${tenantStatus}")
                if(!tenantStatus) {
                    m_aasdk.Log.Error("Tried to create tenant and failed in activation ${tenantStatus}")
                }
            }
            retryTenantCreation++
            m_aasdk.Log.Trace("Sleeping 1 minute between retries to create a tenant")
            Thread.sleep(60000) //Sleep 1 minute between retries, I hate this!
            if (!tenantStatus) {
                tenantNames = new ArrayList<String>() //reinitialize tenant names here so that we can retry again
                tenantPassword = new ArrayList<String>() //reinitialize the tenant passwords as well here
            }
        }

        if (!tenantStatus) {
             m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.TENANTACTIVATION, tenantNames)
        }

        LinkedHashMap<String, String> messagesToReturn = new LinkedHashMap<>()
        LinkedHashMap<String, String> tenantInfo = new LinkedHashMap<>()
        if (tenantStatus) {
            [tenantNames, tenantPassword].transpose().each {tenantName,tenantPass->
                tenantInfo.put(tenantName, tenantPass)
                m_aasdk.Log.Debug("Setting the tenant password and user name ${tenantPass}:" + tenantName)
                messagesToReturn.put(tenantName, tenantPass)
            }
            m_aasdk.getConfig().setMvisionTenantInfo(tenantInfo)
            appLayer.writePodBuildResultsFile(messagesToReturn, "tenantOutput.json")
        }


        /*
         TODO: Per Extension, confirm the validation that the CLI tool is already doing is sufficient. Because
          I saw a case where ext.migrate failed and the tool detected that and errored out, which is good for us.
         */
        // Now that Tenants are created, call doConfigure per Extension
        if (overAllStatus) {
            appLayer.getExtensionDeployersForMachine(virtualMvisionePOMachine, true).each { oneExtension ->
                if (oneExtension.appLayerItem.attrs.contains("MVISION_CONFIGURE")) {
                    m_aasdk.Log.Info("Will configure extension ${oneExtension.appLayerItem.name}...")
                    if (!oneExtension.doMVisionConfigure()) {
                        m_aasdk.Log.Error("Failed to configure extension ${oneExtension.appLayerItem.name}")
                        overAllStatus &= false
                    }
                }
            }
        }

        // Now that Tenants are created, checkin packages now
        if (overAllStatus) {
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, false, tenantNames[0], tenantPassword[0], mvisionePOMachine.name)
            if (!checkinPackages(mvisionePOMachine, podSpecFile, "${podName}${m_aasdk.getConfig().getMvisionPodPartition()}", remoteCommands)){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOPACKAGECHECKIN, "(one OR multiple packages)", mvisionePOMachine.name)
            }
        }

        //runServerTasksForMVisionEPO()

        createRDGFile(mvisionePOMachine, localGitAWSDir, podName, m_aasdk.Log)

        if (overAllStatus){
            //handlePostDeployAWSCostControlActions()
        }
        return overAllStatus
    }

    boolean configureAwsCli(String region) {
        // Not using NRA since I need to interact with the process
        String accessKey = m_aasdk.Config.getUserParamItem("aws_access_key")
        String secretAccessKey = m_aasdk.Config.getUserParamItem("aws_secret_access_key")

        Process process = "aws configure".execute()
        OutputStream stdin = process.getOutputStream()
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(stdin))
        StringBuffer output = new StringBuffer()
        process.consumeProcessOutput(output, output) // Capture both out and err streams

        writer.write("${accessKey}\n")
        writer.flush()
        writer.write("${secretAccessKey}\n")
        writer.flush()
        writer.write("${region}\n")
        writer.flush()
        writer.write("\n") // Stick to default Output format
        writer.flush()
        writer.close()
        process.waitForOrKill(5000)
        m_aasdk.Log.Info("Configuration of AWS CLI got output=${output}")
        if (process.exitValue() == 0) {
            return true
        } else {
            return false
        }
    }

    //TODO I don't find a right place to make it re-usable and I don't want to create a CommonUtils class for just this. Suggest if any
    boolean createRDGFile(Machine mvisionePOMachine, String localGitAWSDir, String podName, Logger logger) {
        // Create the rdg file
        logger.Info("createRDGFile() | mvisionePOMachine: ${mvisionePOMachine.name}, localGitAWSDir:${localGitAWSDir},  podName:${podName}")

        //String rdpCommand =  "cd ${localGitAWSDir} && powershell -File ${localGitAWSDir}${File.separator}RdpHelper-${podName}.ps1"
        String rdpCommand = "${mvepoawsctlCmdPrefix} get rdg --pod-name ${podName}" //TODO: Unhardcode binary name/paths
        AResult rdpResult = mvisionePOMachine.execute(rdpCommand, 300, true)
        logger.Info("createRDGFile() | Result executing ${rdpCommand} is ${rdpResult}")

        File createdRdgFile = new File("${localGitAWSDir}${File.separator}output${File.separator}mvision-epo-${podName}.rdg")
        if(rdpResult.exitCode == 0 && rdpResult.ResultType == Constants.RESULT_TYPE.SUCCESS && createdRdgFile.exists()) {
            logger.Info("createRDGFile() | Created rdg file ${createdRdgFile.getAbsolutePath()} successfully")
            return true
        } else {
            logger.Warn("createRDGFile() | Failed to create ${createdRdgFile.getAbsolutePath()}")
            return false
        }
    }

    /*
     * Run the server tasks specified in the config or run the 'Check License Usage' server task by default.
     * Expects param in the config under Additional Settings -> Test Parameters section
     * Key: AWS_EPO_RUN_SERVER_TASKS
     * Value: Server task name or a comma separated string of server task names
    */
    boolean runServerTasksForMVisionEPO() {
        boolean overallResult = true
        String serverTasks = m_aasdk.Config.getUserParamItem("AWS_EPO_RUN_SERVER_TASKS")
        ArrayList<String> serverTaskList = new ArrayList<>()
        if(StringUtils.isNullOrEmpty(serverTasks)) {
            serverTaskList.add("Check License Usage")
        } else {
            for(String task in serverTasks.split(",")) {
                serverTaskList.add(task.trim())
            }
        }

        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk,null)

        for(String taskName in serverTaskList) {
            if(!remoteCommands.runServerTaskByTaskName(taskName)) {
                m_aasdk.Log.Warn("Server task \"${taskName}\" run failed.")
                overallResult &= overallResult
            } else {
                m_aasdk.Log.Info("Server task \"${taskName}\" run succeeded.")
            }
        }
        return overallResult
    }

    boolean handlePostDeployAWSCostControlActions(){
        String aws_enable_ec2_detailed_monitoring = m_aasdk.Config.getUserParamItem("aws_enable_ec2_detailed_monitoring")
        m_aasdk.Log.Trace("handlePostDeployAWSCostControlActions() -> aws_enable_ec2_detailed_monitoring: ${aws_enable_ec2_detailed_monitoring}")

        if(null != aws_enable_ec2_detailed_monitoring && "False".equalsIgnoreCase(aws_enable_ec2_detailed_monitoring)) {
            AWSService awsService = this.appLayer.appLayerHelper.createAWSService()
            awsService.disableCloudWatchDetailedMonitoring(m_aasdk.getConfig().getMvisionPodName())
            m_aasdk.Log.Info("Disabled CloudWatch Detailed Monitoring")
        }
        return true
    }

    boolean checkinExtensions(Machine epoMachine, Machine virtualMvisionEPO, String podSpecFile, String poolName) {
        ArrayList<Extension> extensions = appLayer.getExtensionDeployersForMachine(virtualMvisionEPO)
        m_aasdk.Log.Info("checkinExtensions() | ALI = ${extensions.properties.toMapString()}")
        List<String> filePaths = extensions.collect{new AppLayerItemDownloader(m_aasdk, it.appLayerItem).localPathToActualArtifact()}
        if(!appLayer.appLayerHelper.waitForEPOCoreReadyStatus(60)) {
            m_aasdk.Log.Warn("ePO is not ready to check in extension ${filePaths.toListString()}")
        }

        String checkinCommand = "${mvepoawsctlCmdPrefix} update appserver -f ${podSpecFile} --pool-name ${poolName} --extension \"${filePaths.join(",")}\""
        int timeoutSecs = 60 * 60
        m_aasdk.Log.Info("checkinExtensions() | Running checkinCommand=${checkinCommand} with timeoutSecs=${timeoutSecs}...")
        AResult mvepoawsctl_result = epoMachine.execute(checkinCommand, timeoutSecs, true)
        m_aasdk.Log.Info("checkinExtensions() | ExitCode from mvepoawsctl.exe: ${mvepoawsctl_result.getExitCode()}")
        if (mvepoawsctl_result.ResultType != Constants.RESULT_TYPE.SUCCESS || !mvepoawsctl_result.getFinished() || mvepoawsctl_result.getExitCode() != 0 ){
            m_aasdk.Log.Error("checkinExtensions() | Failed to install extensions, filePaths=${filePaths.toListString()}" +
                    "AResult from mvepoawsctl.exe is ${mvepoawsctl_result.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}"
            )
            return false
        }
        return true
    }

    boolean checkinPackages(Machine epoMachine, String podSpecFile, String poolName, EPORemoteCommands remoteCommands) {
        boolean overallStatus = true
        ArrayList<AppLayerItem> allPackages = m_aasdk.Config.getMvisionEPOPackagesByDeploymentType(Constants.DEPLOYMENT_TYPE.PACKAGE)
        ArrayList<AppLayerItem> forSkipping = new ArrayList<AppLayerItem>()
        ArrayList<Package> toBeCheckedIn = new ArrayList<Package>()

        m_aasdk.Log.Info("checkinPackages() | PACKAGES - ALL: ${allPackages.collect {it.artifactIdAndVbp}}")
        ArrayList<Machine> machinesToCheckin =  new ArrayList<Machine>()
        machinesToCheckin.add(epoMachine)
        allPackages.each {onePack ->
            if(appLayer.appLayerHelper.getMachinesForAppLayerItem(onePack).size() == 0) {
                forSkipping.add(onePack)
            } else {
                machinesToCheckin = this.appLayer.appLayerHelper.getMachinesForAppLayerItem(this.appLayerItem)
                if (isPackageRequired(remoteCommands, onePack)) {
                    m_aasdk.Log.Debug("checkinPackages() | isPackageRequired() returned true for ${onePack.artifactVersion}.${onePack.artifactBuildNumber}")
                    toBeCheckedIn.add(appLayer.deployerLoader.GetPackageDeployerForAppLayerItem(onePack, machinesToCheckin))
                } else {
                    forSkipping.add(onePack)
                }
            }
        }
        m_aasdk.Log.Info("checkinPackages() | PACKAGES - SKIPPED: ${forSkipping.collect {it.artifactIdAndVbp}}")
        m_aasdk.Log.Info("checkinPackages() | PACKAGES - CHECKED: ${toBeCheckedIn.collect {it.appLayerItem.artifactIdAndVbp}}")

        long startTime = System.currentTimeSeconds()
        int timeoutSecs = 60 * 60
        if (toBeCheckedIn) {
            List<String> filePaths = toBeCheckedIn.collect { new AppLayerItemDownloader(m_aasdk, it.appLayerItem).localPathToActualArtifact()}

            if(!appLayer.appLayerHelper.waitForEPOCoreReadyStatus(60)) {
                m_aasdk.Log.Warn("checkinPackages() | ePO is not ready to check in the packages ${filePaths.toListString()}")
            }
            String checkinCommand = "${mvepoawsctlCmdPrefix} update repository -f ${podSpecFile} --pool-name ${poolName} --package \"${filePaths.join(",")}\""
            m_aasdk.Log.Info("checkinPackages() | Running checkinCommand=${checkinCommand} with timeoutSecs=${timeoutSecs}...")
            AResult mvepoawsctl_result = epoMachine.execute(checkinCommand, timeoutSecs, true)
            m_aasdk.Log.Info("checkinPackages() | ExitCode from mvepoawsctl.exe: ${mvepoawsctl_result.getExitCode()}")
            if (mvepoawsctl_result.ResultType != Constants.RESULT_TYPE.SUCCESS || !mvepoawsctl_result.getFinished() || mvepoawsctl_result.getExitCode() != 0 ){
                m_aasdk.Log.Error("checkinPackages() | Package checkin request failed: filePaths=${filePaths.toListString()}, " +
                        "AResult from mvepoawsctl.exe is ${mvepoawsctl_result.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
                overallStatus = false
            }
        }

        // TODO: Call doConfigure per package, ignore errors for now since we don't know if the failure was due to opsConsole access

        // Double check and Wait till packagess actually exists in ePO Master Repo
        if (overallStatus && toBeCheckedIn) {
            long endTime = startTime + timeoutSecs
            while (toBeCheckedIn && System.currentTimeSeconds() < endTime) {
                toBeCheckedIn.retainAll { onePackage -> isPackageRequired(remoteCommands, onePackage.appLayerItem)}
                if (toBeCheckedIn) {
                    Thread.sleep(Constants.minutesToMilliseconds(1))
                }
            }
            if (toBeCheckedIn) {
                m_aasdk.Log.Error("checkinPackages() | Failed to validate package checkin | pkgs=${toBeCheckedIn.toListString()}")
                overallStatus = false
            } else {
                overallStatus = true
            }
        }

        return overallStatus
    }

    boolean isPackageRequired(EPORemoteCommands remoteCommands, AppLayerItem onePackage) {
        String appLayerItemFullVersion = "${onePackage.artifactVersion}.${onePackage.artifactBuildNumber}"
        // We need this package only if it is a higher version than what exists in ePO Master Repo
        String repoVersion = remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(onePackage.artifactId,"Current")
        m_aasdk.Log.Info("isPackageRequired() | artifactId=${onePackage.artifactId} fullVersion=${appLayerItemFullVersion} | Found v${repoVersion} in ePO Master Repo")
        // Returns true if appLayerItemFullVersion < repoVersion, false otherwise
        return StringUtils.isEmpty(repoVersion) || m_aasdk.Helper.compareVersions(repoVersion, appLayerItemFullVersion)
    }

    boolean createTenant() {
        MvisionEPO_Tenant tenant = new MvisionEPO_Tenant(m_aasdk, appLayer, appLayerItem, machineList, false)
        int retries = 0
        boolean success = false
        boolean overallResult =  true
        tenantNames.each {tenantName ->
            success=false //This is needed so that all tenants will get created! not just the first one
            while(!success && retries < 4) {
                try {
                    m_aasdk.Log.Debug("We are retrying creation of tenant ${retries}th time")
                    success = tenant.createTenantInGivenPod(tenantName)
                    m_aasdk.Log.Debug("success here is ${success}")
                    m_aasdk.Log.Trace("We are sleeping here for 10 seconds ")
                    Thread.sleep(10000)
                    retries++
                } catch(Exception ex) {
                    m_aasdk.Log.Error("Failed to create tenant ${tenantName}: ${ex.message}")
                    success = false
                    retries++
                    Thread.sleep(10000)
                }
            }

            m_aasdk.Log.Debug("Inside mvisioneposetupexe is ${tenantName}:  ${success}")
            overallResult &= success
        }

        if(!overallResult){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.TENANTCREATION,tenantNames)
        }

        return success

    }

    boolean activateTenant() {

        MvisionEPO_Tenant tenant = new MvisionEPO_Tenant(m_aasdk, appLayer, appLayerItem, machineList, false)
        int retries = 0
        boolean success
        try {
            success = tenant.activateTenantUser(tenantNames, tenantPassword)
            m_aasdk.Log.Info("success here is ${success} and activating ${tenantNames} and ${tenantPassword}")
            while(!success && retries < 30) {
                Thread.sleep(120000)
                success = tenant.activateTenantUser(tenantNames, tenantPassword)
                retries++
                m_aasdk.Log.Debug("We are retrying activating ${retries}th time")
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("Failed to activate: ${ex.message}")
            success = false
        }
        return success
    }


    boolean validateExtensions() {
        return true
    }

    boolean doConfigure() {
        return true
    }

    boolean doValidate() {
        //Download the log file and verify it succeeded
        return true
    }

}