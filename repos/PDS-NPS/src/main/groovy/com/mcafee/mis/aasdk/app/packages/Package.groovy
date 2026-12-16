package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.deployer.EpoDeployer
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Credentials
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.MvisionData
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils

import java.text.SimpleDateFormat

/**
 * Package base class
 */
class Package extends EpoDeployer {
    Constants.TIMING_TYPE deployType
    HashMap<String,String> m_errorMessages = new HashMap<String,String>()
    boolean forceCheckin = false

    Package(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        deployType = Constants.TIMING_TYPE.PACKAGE_DEPLOYMENT
        checkinType = Constants.TIMING_TYPE.PACKAGE_CHECKIN
        configureType = Constants.TIMING_TYPE.PACKAGE_CONFIGURE
        validateType = Constants.TIMING_TYPE.PACKAGE_VALIDATE
    }

    boolean doCheckIn(String branch = null) {
        return checkInEPOPackage(branch)
    }

    protected boolean checkInEPOPackage(String branch = null) {
        if(appLayerItem.skipPackageCheckIn && !forceCheckin){
            m_aasdk.Log.Info("This package has been marked not to checkin by skipPackageCheckIn:${appLayerItem.skipPackageCheckIn}")
            m_aasdk.Log.Info("Package Info: ${appLayerItem.toString()}")
            return true
        }

        String packageBranch
        if (null == branch) {
            packageBranch = m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(appLayerItem.artifactId, appLayerItem.artifactVersion + "." + appLayerItem.artifactBuildNumber)
        } else {
            packageBranch = branch
        }

        m_aasdk.Log.Info("Branch for this applayer item is ${packageBranch}")

        // download package
        String packagePath = getAppLayer().downloadAppLayerItem(appLayerItem)
        if (packagePath == null) {
            m_aasdk.Log.Error("packagePath is ${packagePath} here, failed")
            return false
        }

        machineList.each {epoMachine ->
            m_aasdk.Log.Info("Checking in Package: ${packagePath}")

            // check the extension into ePO
            EPORemoteCommands remoteCommands
            remoteCommands = new EPORemoteCommands(m_aasdk, epoMachine.name)

            AResult remoteCommandOut
            int retries = 0

            String previousError
            while(retries < 12) {
                try {
                    // First check-in goes to Current, second goes to Previous and third goes to Eval
                    // CheckInPackage always returns success... which means we'll need to check for errors in other ways...
                    // ... like when we see the same message multiple times.  See 20 lines below.
                    remoteCommandOut = remoteCommands.CheckInPackage(packagePath, packageBranch)

                    if(remoteCommandOut.result.toString().contains("Job paused")) {
                        m_aasdk.Log.Info("We tried to check-in a package, but the Master Repo is busy. Sleep 30 seconds and try again...")
                        Thread.sleep(Constants.secondsToMilliseonds(30))
                    } else if(remoteCommandOut.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Info("Checked in Package: ${packagePath}")
                        if(appLayerItem.artifactId == "EPOAGENT3000" || appLayerItem.artifactId.startsWith("EPOAGENT3700")  || appLayerItem.artifactId.startsWith("EPOAGENT4600")) {
                            m_aasdk.Log.Info("We just checked in the Windows (or Mac or Linux) Agent. Sleep 30 seconds so ePO can generate FramePkg.exe files.")
                            Thread.sleep(Constants.secondsToMilliseonds(30))
                        }
                        return true
                    }
                    // if we get the same message and it is not Job paused, bail
                    // --- This actually needs to stay this way, sometimes packages like MA take a while to check in but the API returns
                    // --- before it is ready to check another item in --- JAKE
                    if(previousError != null) {
                        if(!remoteCommandOut.result.toString().contains("Job paused") && previousError == remoteCommandOut.result.toString()) {
                            m_aasdk.Log.Error("Received same error message multiple times: ${remoteCommandOut.result.toString()}")
                            return false
                        }
                    }
                    previousError = remoteCommandOut.result.toString()
                } catch(IOException io) {
                    m_aasdk.Log.Trace(io.toString())
                    if(previousError != null)
                        if(previousError == io.toString())
                            return false
                    previousError = io.toString()
                }
                retries++
                Thread.sleep(Constants.secondsToMilliseonds(10))
            }
            m_aasdk.Log.Error("Failed to check in Package: ${packagePath}")
            return false
        }
    }

    boolean doCheckInForMvisionEpo(String branch = null) {

        if(appLayerItem.skipPackageCheckIn && !forceCheckin){
            m_aasdk.Log.Info("This package has been marked not to checkin by skipPackageCheckIn:${appLayerItem.skipPackageCheckIn}")
            m_aasdk.Log.Info("Package Info: ${appLayerItem.toString()}")
            return true
        }

        ArrayList<Machine> controllers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        Machine ctrlMachine = null
        if(!controllers.isEmpty()) {
            ctrlMachine = controllers.first()
        } else {
            m_aasdk.Log.Info("no controller machine found so we can not continue.")
            return false
        }

        // check-in if this package if it is a higher version of what is already out there in production
        EPORemoteCommands opsremoteCommands = new EPORemoteCommands(m_aasdk, true, null, null, ctrlMachine.name)
        String repoVersion = opsremoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(appLayerItem.artifactId,"Current")
        m_aasdk.Log.Debug("Version from mvision repo is ${repoVersion}")
        String appLayerItemFullVersion = "${appLayerItem.artifactVersion}.${appLayerItem.artifactBuildNumber}"
        if(repoVersion != null && m_aasdk.Helper.compareVersion(repoVersion, appLayerItemFullVersion) >= 0) {
            m_aasdk.Log.Debug("The Master repository already has the package ${appLayerItem.artifactId} checked in with version ${repoVersion} so we will skip it")
            return true
        }

        // download package
        String packagePath = getAppLayer().downloadAppLayerItem(appLayerItem)
        if (packagePath == null) {
            m_aasdk.Log.Error("packagePath is ${packagePath} here, failed")
            return false
        }

        String localGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")
        MvisionData mvisionData =  new MvisionData(m_aasdk,appLayer)
        String s3Bucket = mvisionData.getMvisionPodInfo("S3_Bucket")
        String solutionCode = mvisionData.getMvisionPodInfo("Solution_code")
        String region = mvisionData.getMvisionPodInfo("AWS_Region")
        m_aasdk.Log.Info("Checking in package ${appLayerItem}")

        machineList.each {epoMachine ->
            try {
                m_aasdk.Log.Info("Checking in Package: ${packagePath} to ${epoMachine}")
                Credential epoCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPOUSER)
                String username = epoCreds.username
                String password = epoCreds.password
                String checkInPackageCommand = "cd ${localGitAWSDir} && ${localGitAWSDir}\\scripts\\checkin_package  -pkg_path \"${packagePath}\" -part_name ${m_aasdk.Config.getMvisionPodName().toLowerCase()}0 -epo_user ${username} -epo_password ${password} -aws_access_key_id ${m_aasdk.Config.getUserParamItem("aws_access_key")} -aws_secret_access_key ${m_aasdk.Config.getUserParamItem("aws_secret_access_key")} -aws_region ${region}  -env ${m_aasdk.Config.getMvisionPodName().toLowerCase()} -solution_code ${solutionCode}  -s3_bucket ${s3Bucket}"
                m_aasdk.Log.Info("packageCheckinCommand is ${checkInPackageCommand}")
                AResult res = ctrlMachine.execute(checkInPackageCommand, 2700, true)
                m_aasdk.Log.Info("Result from the command is ${res} and ${res.result}")
                if((res.ResultType == Constants.RESULT_TYPE.SUCCESS) && (res.result.contains("Package checkin completed"))) {
                    m_aasdk.Log.Debug("Succesfully checked in Package ${packagePath} to the MvisionEPO")
                } else {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOPACKAGECHECKIN," Failed to check in package ${appLayerItem.name}",machineList)
                }
            } catch(Exception e) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOPACKAGECHECKIN," Failed to check in package ${appLayerItem.name}",epoMachine.name,e)
            }
        }
        return true
    }


    boolean doConfigure() {
        return true
    }


    boolean Deploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        if(appLayerItem.skipDeploy){
            m_aasdk.Log.Info("This package has been marked not to deploy by skipDeploy:${appLayerItem.skipDeploy}")
            m_aasdk.Log.Info("Package Info: ${appLayerItem.toString()}")
            return true
        }
        if (machinesToDeploy.size() > 0) {
            String taskNameForJobQueue = "Deploy ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, taskNameForJobQueue)

            appLayer.deploymentTimings.startTiming(deployType, appLayerItem)
            boolean  result = doDebug()
            if(result){
                result = doDeploy(machinesToDeploy, taskName, timeout, deployPackageActions)
            }
            long durationMillis = appLayer.deploymentTimings.stopTiming(deployType, appLayerItem)
            appLayer.xUnitLogger.addResult("AASDK.AppLayer.Provision", getXResult(result, deployType.xunitName, durationMillis))

            if(activityId > 0) {
                m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, durationMillis, result)
            }

            return result
        }
        return true
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {

        if (m_aasdk.Config.isOnPrem()) {
            return deployToEndpointsOnPrem(appLayerItem, machinesToDeploy, taskName, timeout, deployPackageActions)
        } else if(m_aasdk.Config.isMvisionEPO_AWS()){
            return appLayer.deployToEndpoints(appLayerItem, machinesToDeploy, taskName)
        }
        return false
    }


    private boolean deployToEndpointsOnPrem(AppLayerItem appLayerItem, ArrayList<Machine> machines = null, String taskName = null, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        m_aasdk.Log.Debug("Inside class Package.groovy and applayer item is ${appLayerItem}")
        ArrayList<Machine> machinesToDeploy = machines
        if (null == machinesToDeploy) {
            machinesToDeploy = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        }

        if(machinesToDeploy.size() == 0) {
            m_aasdk.Log.Info("No machines requested ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.path}")
            return true
        }

        ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
        String ePOLanguage = ePOMachines[0].getOSLanguage()
        if(ePOMachines.size() == 0) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.INVALID_CONFIG, "No ePO Machines for deployment.")
        }

        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)
        boolean deploymentSucceeded = true

        m_aasdk.Log.Info("Nothing to see here... it's a normal deployment.")

        long startTime = System.currentTimeSeconds()
        int timeoutSecs = Constants.minutesToSeconds(6)
        long endTime = (startTime + timeoutSecs) * 1000
        AResult gotResult
        ArrayList<Machine> normalMachinesToDeploy = new ArrayList<Machine>()
        List<Machine> failedDeployments = new ArrayList<>()
        // [NeedForSpeed] Instead of loop per machine inside waitForSystemInSystemTreeLite, polling here will give us parallelism
        Map<String, String> systemIds = [:]
        while((System.currentTimeSeconds() - startTime) < timeoutSecs) {
            machinesToDeploy.each {oneMachine ->
                if (null != systemIds.get(oneMachine.getName())) {
                    // If we already got the systemId then don't recheck
                    return
                }
                gotResult = remoteCommands.isNodeInEpoSystemTree(oneMachine.getName())
                if(gotResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                    // Lets Deploy only to machines that were found in System Tree
                    m_aasdk.Log.Info("deployToEndpointsOnPrem | " + gotResult.ResultType.id + " | Found ${oneMachine.getName()} in EPO System Tree")
                    if (gotResult.result instanceof Map) {
                        int systemId = gotResult.result.get("EPOComputerProperties.ParentID", -1)
                        if (systemId > 0) {
                            systemIds.put(oneMachine.getName(), systemId.toString())
                            normalMachinesToDeploy.add(oneMachine)
                        }
                    }
                } else {
                    m_aasdk.Log.Warn("deployToEndpointsOnPrem | " + gotResult.ResultType.id +  "| " + gotResult.message)
                }
            }
            if (machinesToDeploy.size() == normalMachinesToDeploy.size()) {
                // All done
                break
            } else {
                ArrayList<Machine> toAsk = (machinesToDeploy - normalMachinesToDeploy)
                m_aasdk.Helper.cmdAgentCollectPropertiesThreaded(toAsk)
                Thread.sleep(Helper.getSleepInterval(endTime))
            }
        }

        (machinesToDeploy - normalMachinesToDeploy).each { oneMachine ->
            m_aasdk.Log.Error("deployToEndpointsOnPrem | Warn | Could not find ${oneMachine.getName()} in EPO System Tree, waited 6 mins...")
            addFailedMachine(oneMachine)
            failedDeployments.add(oneMachine)
        }

        // We need to be more granular than just appLayerItem.name here.  In the DXL case, we have an ENDPOINT
        // deployment (the client), and an APPSERVER deployment (the Broker).  Using the appLayerItems.attrs
        // helps us differentiate between the two.
        String deploymentTaskName
        if (null == taskName) {
            deploymentTaskName = appLayerItem.generateDeployTaskName()
        } else {
            deploymentTaskName = taskName
        }

        ArrayList<String> productCodes = new ArrayList<String>()
        productCodes.add(appLayerItem.artifactId)

        Map argsToMatch = [:]
        argsToMatch.put("productID", appLayerItem.artifactId)
        argsToMatch.put("productDetectionProductVersion", appLayerItem.artifactVersion)
        String branch = remoteCommands.getMasterRepoKeyFromProductCodeAndParameters(appLayerItem.artifactId, argsToMatch, "packageBranch")
        //String branch =  m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(appLayerItem.artifactId, appLayerItem.artifactVersion)
        m_aasdk.Log.Info("branch for ${appLayerItem.artifactId} and ${appLayerItem.artifactVersion} is ${branch}")
        String machineNames = normalMachinesToDeploy.collect() {it.name}.join(",")
        m_aasdk.log.Debug("machine names to deploy is ${machineNames}")

        //Use productUpdate code instead of productInstallOrUpgrade code for artifacts containing attr PRODUCTUPDATE
        if (appLayerItem.attrs.contains("PRODUCTUPDATE")) {
            if(!appLayer.productUpdate(appLayerItem.artifactId, machineNames, deploymentTaskName)) {
                m_aasdk.Log.Error("Deploying product ${appLayerItem.artifactId} to ${failedMachines} failed")
                return false
            }
            m_aasdk.Log.Info("Deployed ${appLayerItem.name} to all requested systems")
            return true
        }

        if(branch == null) {
            m_aasdk.Log.Error("getting branch for ${appLayerItem.artifactId} failed")
            normalMachinesToDeploy.each {
                addFailedMachine(it)
            }
            return false
        }

        /*
         Get ePO Package Deployment Options from:
          userParameters or wrapper params value
          OR
          CDADefault value "epo_package_deployment_options"
         */
        String optionsInput
        if(m_aasdk.Config.getWrapperParameters() != null && m_aasdk.Config.getWrapperParameters().containsKey("epo_package_deployment_options")) {
            optionsInput = m_aasdk.Config.getWrapperParameters().get("epo_package_deployment_options").toString()
        } else if(m_aasdk.Config.nullOrValue(m_aasdk.Config.getAASDKInput('epo_package_deployment_options')) != null ) {
            optionsInput = Credentials.decodeStuff(m_aasdk.Config.nullOrValue(m_aasdk.Config.getAASDKInput('epo_package_deployment_options'))).toString()
        }

        // Parse the ePO Package deployment options JSON string
        Map deploymentOptions
        try {
            deploymentOptions = new JsonSlurper().parseText(optionsInput)
        } catch (Exception ex) {
            m_aasdk.Log.Warn("deployToEndpointsOnPrem | Warn | Error parsing epo_package_deployment_options value, ex:" + ex.getMessage())
        }
        // Allow userParams/wrapper to opt in to use PD workflow even if CDADefault/userParams does not
        if(m_aasdk.Config.getWrapperParameters().containsKey("deploy_products")) {
            String wrapperParameterDeployProducts = m_aasdk.Config.getWrapperParameters().get("deploy_products")
            if (StringUtils.isNotEmpty(wrapperParameterDeployProducts)) {
                deploymentOptions["useProductDeployment"] = wrapperParameterDeployProducts.contains(appLayerItem.artifactId.toString())
            }
        } else if(ePOLanguage  != Constants.OSLANGUAGE.ENGLISH){
            deploymentOptions["useProductDeployment"] = true
            deploymentOptions.put("skipPDPercentCheckProducts", appLayerItem.artifactId.toString())
        }

        String[] skipPDList = ["EPOAGENT3000","EPOAGENT3700", "EPOAGENT4600"]
        if (!skipPDList.contains(appLayerItem.artifactId.toString()) && null != deploymentOptions && deploymentOptions.get("useProductDeployment", false)) {
            Map deployParams = ["packageBranch": branch, "deploymentName": deploymentTaskName]
            deployParams.put("skipProductPropsCheck", deploymentOptions.get("skipProductPropsCheck", false))
            deployParams.put("skipPDPercentCheck", deploymentOptions.get("skipPDPercentCheckProducts", []).contains(appLayerItem.artifactId.toString()))
            deployParams.put("nudgeMAFullProps", deploymentOptions.get("nudgeMAFullProps", true))
            deployParams.put("startTime", System.currentTimeSeconds())
            deployParams.put("timeoutSecs", deploymentOptions.get("timeoutSecs", 1200))
            deployParams.put("endTime", deployParams.get("startTime") + deployParams.get("timeoutSecs"))
            deployParams.put("systemIds", systemIds.values().join(","))
            if(deployPackageActions) {
                m_aasdk.Log.Info("deployToEndpointsOnPrem | cmdLineArgs = " + deployPackageActions.getOrDefault("cmdLineArgs",""))
                deployParams.put("cmdLineArgs",deployPackageActions.getOrDefault("cmdLineArgs",""))
            }

            // Support re-try logic for productCode=MVIS_EP
            int maxAttempts = 1
            try {
                maxAttempts = deploymentOptions.get("retryOnFailProducts", [:]).get(appLayerItem.artifactId.toString(), [:]).get("attempts", 1)
            } catch (Exception ex) {
                m_aasdk.Log.Info("deployToEndpointsOnPrem | unable to determine \"retryOnFailProducts\", defaulting to just one attempt")
            }

            def pdReturnStatus
            String deployMessage = ""
            Map deployStatus = [:]
            Map deployData = [:]
            Map deployTimes = [:]
            int attemptCount = 1
            while(attemptCount <= maxAttempts) {
                deployParams.put("lastDeployStatus", deployStatus)
                deployParams.put("lastDeployTimes", deployTimes)
                m_aasdk.Log.Info("deployToEndpointsOnPrem | Using ePO Product Deployment | Attempt #${attemptCount}/${maxAttempts} | productCode=" + appLayerItem.artifactId)
                pdReturnStatus = remoteCommands.installProductUsingProductDeployment(appLayerItem.artifactId, normalMachinesToDeploy, deployParams)
                m_aasdk.Log.Trace("pdReturnStatus: ${pdReturnStatus}")
                deployMessage = pdReturnStatus["statusMessage"].toString()
                deployStatus = pdReturnStatus["deployStatus"]
                deployData = pdReturnStatus["deployData"]
                deployTimes = pdReturnStatus["deployTimes"]
                deployData.put("productName", appLayerItem.name)
                deployData.put("productVersion", appLayerItem.version)
                deployData.put("packageName", appLayerItem.artifactId.toString())
                deployData.put("packageVersion", appLayerItem.getArtifactVBP())
                attemptCount++
                if (!deployStatus.containsValue(false)) {
                    break
                } else {
                    deployStatus.each {
                        if(!it.value && attemptCount < maxAttempts) {
                            if (it instanceof String || it instanceof GString) {
                                deployTimes.replace(it, "0")
                            } else {
                                try {
                                    m_aasdk.Log.Trace("deployToEndpointsOnPrem | Cannot replace on ${it}")
                                } catch (Exception ignore) {

                                }
                            }
                        }
                    }
                }
            }

            // Push deployment data to Splunk
            m_aasdk.Log.Info("Sending deploy data to Splunk.")
            m_aasdk.Log.Debug("Deploy Data: "+deployData.toMapString())
            m_aasdk.Log.Debug("Deploy Times: "+deployTimes.toMapString())
            m_aasdk.Splunk.sendDeployData(deployData, deployTimes, deployMessage, normalMachinesToDeploy)

            if (deployStatus.containsValue(false)) {
                m_aasdk.Log.Error("deployToEndpointsOnPrem | Failure | Install/Upgrade of productCode=${appLayerItem.artifactId} | deployStatus=" + deployStatus.toMapString())
                if(deployMessage.contains("successful")) {
                    // This code should never be hit. This is only possible if there was a successful deployment and our code caught wrong statuses.
                    deployMessage = "Unexpected failure"
                }
                m_aasdk.Log.Error("deployToEndpointsOnPrem | Failure | Failure message=${deployMessage}")
                setFailureMessage(deployMessage)
                if(deployMessage.toLowerCase().contains("is not compatible with this")) {
                    suggestedFatal = Constants.FATAL_MESSAGE.PRODUCT_COMPATIBILITY
                } else if(deployMessage.toLowerCase().contains("timeout waiting") || deployMessage.toLowerCase().contains("timedout") || deployMessage.toLowerCase().contains("task timed out")) {
                    suggestedFatal = Constants.FATAL_MESSAGE.APPLAYER_TIMEOUT
                } else if(deployMessage.toLowerCase().contains("failed to create-start product deployment task")) {
                    suggestedFatal = Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND
                }
                m_aasdk.Log.Error("deployToEndpointsOnPrem | Failure | Failure data="+deployData.toMapString())
                setFailureData(deployData)
                normalMachinesToDeploy.each { machine ->
                    if (!deployStatus.get(machine.getName(), false)) {
                        addFailedMachine(machine)
                    }
                }
                return false
            } else {
                m_aasdk.Log.Info("deployToEndpointsOnPrem | SUCCESS | deployStatus=" + deployStatus.toMapString())
                if (deploymentOptions.get("skipProductPropsCheck", false) == true) {
                    return true
                }
            }
        }
        else {
            if(!appLayer.productInstallOrUpgrade(appLayerItem.artifactId, branch, machineNames, deploymentTaskName, true, deployPackageActions)) {
                m_aasdk.Log.Error("deploying products ${appLayerItem.artifactId} to ${machineNames} failed")
                /* Adding all machines to failedMachines.
                 * TODO: Add only those machines where product deployment failed. (get failed machines when AppLayer.productInstallOrUpgrade() -> EPORemoteCommand.runClientTask() returns false)
                 */
                normalMachinesToDeploy.each {
                    addFailedMachine(it)
                }
                return false
            }
        }


        m_aasdk.Log.Info("Sleeping 10 seconds before waking machines=" + normalMachinesToDeploy.toListString())
        Thread.sleep(Constants.secondsToMilliseonds(10))

        // Wake all systems... at once.
        remoteCommands.WakeUpAgent(machineNames, 3)

        // Check for upgrade status, machines could require a reboot.
        ArrayList<Machine> machinesToReboot = new ArrayList<>()
        normalMachinesToDeploy.each { oneMachine ->
            String upgradeStatus = remoteCommands.GetProductUpgradeStatus(oneMachine.name, appLayerItem.artifactId)
            if(null != upgradeStatus && upgradeStatus.contains("Reboot_Pending")) {
                machinesToReboot.add(oneMachine)
                // Wait for upto 10 mins for NRA to be up and running. VMWareTools says machine is running but update could still be in progress.
                if(!oneMachine.rebootAndWaitForNra()) {
                    m_aasdk.Log.Warn("Waited 10 mins, ${oneMachine.name} is not up and running after reboot")
                }
            }
        }
        // Wake up machines that needed a reboot, so upgraded version info reaches ePO. Verify that upgrade status was successful.
        if(!machinesToReboot.isEmpty()) {
            remoteCommands.WakeUpAgent(machinesToReboot.collect {it.getName()}.join(","), 3)
        }
        machinesToReboot.each {oneMachine ->
            String upgradeStatus = remoteCommands.GetProductUpgradeStatus(oneMachine.name, appLayerItem.artifactId)
            if(null != upgradeStatus && !upgradeStatus.contains("Success")) {
                m_aasdk.Log.Warn("Upgrade of product ${appLayerItem.artifactId} on ${oneMachine.name} was not successful after a reboot, status is ${upgradeStatus}")
            }
        }

        if (appLayerItem.skipVerification) {
            // One last wakeup... then we're out.
            m_aasdk.Log.Info("We were asked to skip package verification, so we will.")
            normalMachinesToDeploy.each { oneMachine -> addSuccessfulMachine(oneMachine)}
            return true
        }

        failedDeployments.addAll(waitForAppLayerItemOnEndpoints(remoteCommands, normalMachinesToDeploy, appLayerItem, timeout))

        normalMachinesToDeploy.each { oneMachine ->
            if (failedDeployments.find { it.name == oneMachine.name }) {
                addFailedMachine(oneMachine)
            } else {
                addSuccessfulMachine(oneMachine)
            }
        }

        if(failedDeployments.size() > 0) {
            m_aasdk.Log.Error("Unable to deploy ${appLayerItem.name} to all requested systems")
            failedDeployments.each {
                m_aasdk.Log.Error(it.getName())
            }
            return false
        }

        m_aasdk.Log.Info("Deployed ${appLayerItem.name} to all requested systems")
        return deploymentSucceeded
    }

    private static ArrayList<Machine> waitForAppLayerItemOnEndpoints(EPORemoteCommands remoteCommands, ArrayList<Machine> systems, AppLayerItem ali, long timeout = 3660000) {

        // don't modify the collections that are passed in...
        ArrayList<Machine> systemsToWaitFor = new ArrayList<Machine>()
        systems.each { systemsToWaitFor.add(it) }
        long elapsedTimeout = 0
        long startTime = System.currentTimeMillis()

        String desiredBranch = m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(ali.artifactId, ali.artifactVersion + "." + ali.artifactBuildNumber)
        String productVersionExpectedOnEndpoint = remoteCommands.getProductVersionFromMasterRepoByProductCodeAndBranch(ali.artifactId, desiredBranch)
        m_aasdk.Log.Info("getProductVersionFromMasterRepoByProductCodeAndBranch for ${ali.artifactId} on branch ${desiredBranch} returned version ${productVersionExpectedOnEndpoint}")

        while(System.currentTimeMillis() < startTime + timeout && systemsToWaitFor.size() > 0) {
            ArrayList<Machine> systemsFound = new ArrayList<Machine>()
            systemsToWaitFor.each { oneMachine ->
                String machineName = oneMachine.getName()
                String currentVersionOnEndpoint
                if((ali.name == "MA" || ali.name == "MA_orbit" || (ali.name == "CWP_Agent" && ali.artifactId != "EPOAGENT9000")) && (ali.attrs.contains("LINUX") || ali.attrs.contains("MLOS") || ali.attrs.contains("MAC") || ali.attrs.contains("SLOS"))) {
                    currentVersionOnEndpoint = remoteCommands.GetProductVersionByCode(machineName, "EPOAGENT3000")
                } else{
                    currentVersionOnEndpoint = remoteCommands.GetProductVersionByCode(machineName, ali.artifactId)
                }
                // TODO: stop using contains as we can end up with false positives
                if(null != currentVersionOnEndpoint) {
                    if(ali.skipVersionCheck) {
                        m_aasdk.Log.Warn("appLayerItem.skipVersionCheck was true. Found version ${currentVersionOnEndpoint} on the Endpoint.")
                        systemsFound.add(oneMachine)
                    } else if(currentVersionOnEndpoint.contains(ali.version)) {
                        m_aasdk.Log.Trace("Matched on appLayerItem.version: ${ali.version}")
                        systemsFound.add(oneMachine)
                    } else if(null != productVersionExpectedOnEndpoint && currentVersionOnEndpoint.contains(productVersionExpectedOnEndpoint)) {
                        m_aasdk.Log.Trace("Matched on productVersionExpectedOnEndpoint: ${productVersionExpectedOnEndpoint}")
                        systemsFound.add(oneMachine)
                    } else if(currentVersionOnEndpoint.contains(ali.artifactVersion)) {
                        m_aasdk.Log.Trace("Matched on appLayerItem.artifactVersion: ${ali.artifactVersion}")
                        systemsFound.add(oneMachine)
                    }
                }
            }
            systemsToWaitFor.removeAll(systemsFound)

            if(systemsToWaitFor.size() > 0) {
                m_aasdk.Log.Info("Still waiting for ${ali.name} ${ali.path} on systems: ${systemsToWaitFor.collect{it.name}}")
                Thread.sleep(10000)
                elapsedTimeout += 10000

                // Wake remaining machines (every 2.5 minutes) using ePO
                if((elapsedTimeout % 150000L) == 0L) {
                    // Wake all remaining systems via ePO.
                    remoteCommands.WakeUpAgent(systemsToWaitFor.collect{ it.getName() }.join(","), 3)
                } else if((elapsedTimeout % 120000L) == 0L) {
                    m_aasdk.Log.Debug("Asking for prop collection machines: ${systemsToWaitFor.collect{it.getName()}}")
                    m_aasdk.Helper.cmdAgentCollectPropertiesThreaded(systemsToWaitFor, false)
                } else if((elapsedTimeout % 60000L) == 0L) {
                    ArrayList<Thread> myThreads = new ArrayList<Thread>()
                    systemsToWaitFor.each { mach ->
                        m_aasdk.Log.Info("Waking machine: ${mach.getName()}")
                        Thread oneThread = Thread.start(mach.getName(), {
                            try {
                                mach.cmdAgentCheckPolicies()
                                Thread.sleep(1000)
                                mach.cmdAgentEnforcePolicies()
                            } catch(Exception ex) {
                                m_aasdk.Log.Error("Exception from Waking machine", ex)
                            } finally {
                                m_aasdk.Log.syncLog()
                            }
                        })
                        myThreads.add(oneThread)
                    }

                    myThreads.each {
                        it.join()
                    }
                }
            } else {
                m_aasdk.Log.Info("Everything should be deployed for ${ali.name} ${ali.path}")
                m_aasdk.Log.Info("  ${systemsFound.collect{ it.getName() }}")
            }
        }

        return systemsToWaitFor
    }

    private boolean downloadAndCheckForTask(AppLayerItem ali, boolean checkForSuccess) {
        ArrayList<Machine> machines = appLayer.appLayerHelper.getMachinesForAppLayerItem(ali)
        String taskName = ali.generateDeployTaskName()
        String needle = "The task ${taskName} is "
        if(checkForSuccess) {
            m_aasdk.Log.Trace("Checking for ${needle} 'successful'")
            needle += "successful"
        } else {
            m_aasdk.Log.Trace("Checking for ${needle} 'freed'")
            needle += "freed"
        }
        String destinationFolder = m_aasdk.Config.getAutomationDir() + "/downloads"
        boolean allSuccessful = true
        machines.each { mach ->
            String foundLine = false
            String fileName = "masvc_${mach.getName().toUpperCase()}.log"

            boolean downResult = mach.downloadFile("/var/McAfee/agent/logs", destinationFolder, fileName)
            if(downResult) {
                File theFile = new File(destinationFolder, fileName)
                BufferedReader br = null

                try {
                    br = new BufferedReader(new InputStreamReader(new FileInputStream(theFile)))
                    String line
                    while((line = br.readLine()) != null) {
                        if(line.contains(needle)) {
                            foundLine = true
                        }
                    }
                } finally {
                    try {
                        if(br != null) {
                            br.close()
                        }
                    } catch(Exception e) {
                        m_aasdk.Log.Error("Exception while closing bufferedreader " + e.toString())
                    }
                }
            }
            allSuccessful &= foundLine
        }

        return allSuccessful
    }

    boolean doValidate(){
        appLayer.getEpoListRoleType().each { role_type ->
            appLayer.getOSLayer().getMachinesByRole(role_type).each {ePO ->
                HashMap<String,String> messagesToReturn = comparePackagesFromJsonWithPackagesFromEpo(ePO)
                if(!messagesToReturn.isEmpty()) {
                    appLayer.writePodBuildResultsFile(messagesToReturn)
                }
            }
            return true
        }
    }

    protected HashMap<String,String> comparePackagesFromJsonWithPackagesFromEpo(Machine ePO) {
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePO.getName())
        String timeStamp
        ArrayList<AppLayerItem> packagesThatShouldBeInePO = new ArrayList<AppLayerItem>()

        ArrayList<AppLayerItem> allPackages = m_aasdk.Config.getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE.PACKAGE)
        allPackages.each {ali ->
            if(appLayer.appLayerHelper.getMachinesForAppLayerItem(ali).size() > 0) {
                packagesThatShouldBeInePO.add(ali)
            }
        }

        if(!packagesThatShouldBeInePO.contains(appLayerItem)) {
            m_aasdk.Log.Warn("Configuration item not deployed: ${appLayerItem.artifactId} ${appLayerItem.artifactVersion} is not part of packages to deploy: ${packagesThatShouldBeInePO.collect{it.artifactIdAndVbp}}")
            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
            m_errorMessages.put(timeStamp,"Configuration item not deployed: ${appLayerItem.artifactId} ${appLayerItem.artifactVersion} is not part of packages to deploy:: ${packagesThatShouldBeInePO.collect{it.artifactIdAndVbp}}")
        } else {
            ArrayList<String> epoPackageList = remoteCommands.getPackageListFromEpo(appLayerItem.artifactId)
            m_aasdk.Log.Debug("comparing packages for ${appLayerItem}")
            m_aasdk.Log.Debug("comparing packages for ${epoPackageList}")
            if(epoPackageList?.isEmpty()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOPACKAGECHECKIN, "${appLayerItem} missing from ePO ", ePO.getName())
            } else {
                if(appLayerItem.skipVersionCheck) {
                    m_aasdk.Log.Warn("Skipping version check for ${appLayerItem.artifactId}")
                } else {
                    ArrayList<String> jsonPackageList = getJsonPackageMap(appLayerItem)
                    if(!(jsonPackageList) && (appLayer.packageListCompare(jsonPackageList, epoPackageList))) {
                        timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                        m_errorMessages.put(timeStamp, "Configuration item ${appLayerItem} has a version mismatch ${jsonPackageList}:${epoPackageList}")
                        m_aasdk.Log.Error("Configuration item has a version mismatch ${jsonPackageList}:${epoPackageList}")
                    } else {
                        m_aasdk.Log.Info("This pkgItem version succefully matched ${jsonPackageList}:${epoPackageList}")
                    }
                }
            }
        }
        return m_errorMessages
    }

    private static ArrayList<String> getJsonPackageMap(AppLayerItem pkgItem) {
        ArrayList<String> jsonPackageList = new ArrayList<String>()
        jsonPackageList.add("buildNumber:" + pkgItem.artifactBuildNumber)
        jsonPackageList.add("productDetectionProductVersion:" + pkgItem.artifactVersion)
        return jsonPackageList
    }

    public boolean  doDebug(){
        return true
    }

}