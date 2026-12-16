package com.mcafee.mis.aasdk.app.applications

import com.amazonaws.util.StringUtils
import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerHelper
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.DeploymentItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.app.extensions.Extension
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Credentials
import com.mcafee.mis.aasdk.common.Logger
import com.mcafee.mis.aasdk.common.MvisionData
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.service.aws.AWSService
import org.apache.commons.io.FileUtils

import javax.net.ssl.HttpsURLConnection

/*
* Deploy the EPO server
*/

class MVisionEPOSetupExe extends Application {

    String localGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")
    ArrayList<Credential> toReturn = new ArrayList<Credential>()
    ArrayList<String> tenantNames =  new ArrayList<String>()
    ArrayList<String> tenantPassword =  new ArrayList<String>()

    MvisionData mvisionData

    MVisionEPOSetupExe(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        m_aasdk.Log.Debug("Out the Mvision EPO class")
        mvisionData =  new MvisionData(m_aasdk, appLayer)
    }


    boolean addCertForMvision(Machine epoMachine) {

        m_aasdk.Log.Info("Inside addCertForMvision()")
        try{
        String certUtilCommand = "CertUtil -addstore \"Root\" \"${localGitAWSDir}\\dev-cacerts\\mpedevops_chain.p7b\""
        AResult res = epoMachine.execute(certUtilCommand, 1600, true)
        m_aasdk.Log.Debug("Result from the command is ${res}")
        if(res.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Info("Succesfully added certs to the cert store")
            return true
        }
    } catch(Exception ex) {
            m_aasdk.Log.Error("Failed to create: ${ex.message}")
        }

        return false

    }

    boolean doInstall() {

        boolean overAllStatus = true

        m_aasdk.Log.Debug("Inside the Mvision EPO class")

        ArrayList<Machine> controllers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        Machine mvisionePOMachine = null
        if(!controllers.isEmpty()) {
            mvisionePOMachine = controllers[0]
        }
        ArrayList<Machine> virtualMvisionEpos = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.MVISION_EPO)
        Machine virtualMvisionePOMachine = null
        if(!virtualMvisionEpos.isEmpty()) {
            virtualMvisionePOMachine = virtualMvisionEpos[0]
        }

        // TODO: Once we FULLY support loading mvepoawsctl.groovy, remove this...
        boolean aws_use_mvepoawsctl = m_aasdk.Config.useAwsMvEpoawsctl()
        if (aws_use_mvepoawsctl) {
            m_aasdk.Log.Info("aws_use_mvepoawsctl is set via Config/User Params, so redirecting to MvEpoAwsCtl.doInstall()...")
            Application mvepoawsctl = new MvEpoAwsCtl(getM_aasdk(), appLayer, appLayerItem, virtualMvisionEpos, false)
            return mvepoawsctl.doInstall()
        }

        String podName = "${m_aasdk.Config.getMvisionPodName().toLowerCase()}"
        String aws_script_version = m_aasdk.Config.getUserParamItem("aws_script_version")
        String accountId = m_aasdk.Config.getUserParamItem("aws_account_id")
        String accessKey = m_aasdk.Config.getUserParamItem("aws_access_key")
        String secretAccessKey = m_aasdk.Config.getUserParamItem("aws_secret_access_key")
        String region = m_aasdk.Config.getUserParamItem("aws_default_region")
        String backupegion = m_aasdk.Config.getUserParamItem("aws_backup_region")
        String owner = m_aasdk.Config.getUserParamItem("aws_user_email")
        String partition = "${podName}0"

        String targetDir = "${localGitAWSDir}\\s3-files\\${partition}"
        String createPodCommand
        String podSize = m_aasdk.Config.getMVisionPodSize()

        // For all releases starting with 1.0.*, we do not have to pass the partitions param
        createPodCommand = "cd ${localGitAWSDir} && ${localGitAWSDir}\\create-pod.bat -pod_name ${podName} -aws_account_id ${accountId} -aws_access_key_id ${accessKey} -aws_secret_access_key ${secretAccessKey} -aws_default_region ${region} -aws_backup_region ${backupegion} -pod_size ${podSize} -owner ${owner} -noapply -silent -no-color"

        if(needsPreConfiguration("MVisionEPOSetupExe") && !preInstallConfiguration(mvisionePOMachine, "${targetDir}\\epo")) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name, mvisionePOMachine.name)
        }

        // Create artifactId:folderName key value pairs to copy artifacts under C:\Automation\AWS\s3-files\partition\
        def artifactIds = ["DXLBrokerTar": "dxl"]
        artifactIds.each {artifactId, dirName ->
            boolean usedInMachine = false
            //check to see if the DxLBrokerTar is on the MVision Epo Servers, if it's not, then don't check for needsPreConfiguration/ don't do any pre configuration
            virtualMvisionePOMachine.deploymentItems.find{
                DeploymentItem dep -> usedInMachine = dep.ArtifactId.equals(artifactId)
            }
            if(usedInMachine && needsPreConfiguration(artifactId)) {
                AppLayerItem ali = m_aasdk.Config.getAppLayerItemsByArtifactId(artifactId).get(0)
                if(ali.deploymentType == Constants.DEPLOYMENT_TYPE.APPLICATION) {
                    Application application = appLayer.deployerLoader.GetApplicationForAppLayerItem(ali)
                    if(!application.preInstallConfiguration(mvisionePOMachine, "${targetDir}\\${dirName}")) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, ali.name, mvisionePOMachine.name)
                    }
                }
            }
        }

        // Handle cost control, disable appdynamics reporting
        handlePreDeployActions()

        // Enable ePO Remote commands on AWS ePO - Please update to use Terraform parsing in the future
        // Read from AWS_SCRIPT_VERSION
        String awsEpoRcExceptionIp = "161.69.0.0/16,38.109.0.0/16" // Public IP range in our controllers...
        if(null != m_aasdk.Config.nullOrValue(m_aasdk.Config.getAASDKInput('AWS_EPO_RC_EXCEPTION_IP'))) {
            awsEpoRcExceptionIp = Credentials.decodeStuff(m_aasdk.Config.getAASDKInput('AWS_EPO_RC_EXCEPTION_IP')).toString()
        }

        String pathToConfigFile = localGitAWSDir + "\\conf\\default-params.tf"
        String configurationName = "waf_remote_commands_allowed_ips"
        String existingExceptions = ""

        File awsConfigFile = new File(pathToConfigFile)
        if(awsConfigFile.exists()){
            m_aasdk.Log.Info("Enabling ePO Remote Commands for this ePO...")

            String content = awsConfigFile.text
            awsConfigFile.eachLine { line ->
                if(line.contains(configurationName)) {
                    existingExceptions = line
                }
            }
            m_aasdk.Log.Info("Existing IP exceptions: "+existingExceptions)

            String replaceString = null
            if(existingExceptions.contains("\"\"")) {
                replaceString = existingExceptions.substring(0, existingExceptions.length() - 1)+awsEpoRcExceptionIp+"\""
            } else {
                replaceString = existingExceptions.substring(0, existingExceptions.length() - 1)+","+awsEpoRcExceptionIp+"\""
            }
            m_aasdk.Log.Info("Final IP exceptions: "+replaceString)

            String newContent =  content.replace(existingExceptions, replaceString)
            awsConfigFile.write(newContent)
        } else {
            m_aasdk.Log.Info("AWS configuration update failed. ePORemoteCommands may fail in the future... ")
        }

        AResult res = mvisionePOMachine.execute(createPodCommand, 6200, true)
        m_aasdk.Log.Info("AResult from createPodCommand is ${res.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")


        if(res.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Info("Installing mvision epo failed")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name, mvisionePOMachine.name)
        }

        File awsApply = new File(localGitAWSDir + "//apply.bat")
        if(!awsApply.exists()){
            m_aasdk.Log.Error("Installing mvision epo failed, ${awsApply} file does not exist ")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name, mvisionePOMachine.name)
        }

        // Preload local aws partition folder with assigned ePO extensions and packages files. apply.bat get this to ePO GI via doci s3
        if(!preloadS3Files(mvisionePOMachine, virtualMvisionePOMachine, partition)) {
            m_aasdk.Log.Warn("preloadS3Files() returned false, pod build might take longer...")
        }

        String applyCommand = "cd ${localGitAWSDir} && set RETRY=3 && ${localGitAWSDir}\\apply.bat -no-color -auto-approve"
        AResult applyResult = mvisionePOMachine.execute(applyCommand, 6200, true)
        m_aasdk.Log.Info("AResult from apply.bat is ${applyResult.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
        if(applyResult.ResultType != Constants.RESULT_TYPE.SUCCESS || !applyResult.getFinished() || applyResult.getExitCode() != 0 ){
            m_aasdk.Log.Info("Installing mvision epo failed")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name + " apply.bat " + aws_script_version, mvisionePOMachine.name)
        }

        String s3Bucket = mvisionData.getMvisionPodInfo("S3_Bucket ")
        m_aasdk.Log.Info("doci s3 bucket=${s3Bucket}")

        // insert list of assigned extensions to doci s3 extIndexing.json so epo chef scripts install these during pod build itself
        String extensionList = appLayer.getExtensionDeployersForMachine(virtualMvisionePOMachine).collect { it.appLayerItem.artifactId }?.join(",")
        String scriptPath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "mvisionEpo", "updateExtIndexing.bat")
        String updateExtIndexCmd = "${scriptPath} -ext_list \"${extensionList}\" -s3_bucket ${s3Bucket} -part_name ${partition}"
        AResult aResult = mvisionePOMachine.execute(updateExtIndexCmd, 60, true)
        m_aasdk.Log.Info("AResult from updateExtIndexing.bat is ${aResult.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")

        //At this point we should have a succesful pod created!!
        File awsDestroy = new File(localGitAWSDir + "//destroy.bat")
        if(!awsDestroy.exists()){
            m_aasdk.Log.Error("Installing mvision epo failed, ${awsDestroy} file does not exist ")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name, mvisionePOMachine.name)
        }

        m_aasdk.Log.Trace("MVisionEPOSetupExe::doInstall()")
        if(!appLayer.appLayerHelper.waitForEPOCoreReadyStatus(240)) {
            overAllStatus = false
            m_aasdk.Log.Error("MVisionEPOSetupExe::doInstall() Unexpected EPOCore ready-status")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.GATEWAYTIMEOUT, appLayerItem.name, mvisionePOMachine.name)
        }

        if(!appLayer.appLayerHelper.waitForAllEC2InstancesToBeRunning(appLayer.appLayerHelper.createAWSService(), podName, 120)) {
            overAllStatus = false
            m_aasdk.Log.Error("MVisionEPOSetupExe::doInstall(): EC2 Instances for pod ${podName} are not running.")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name, mvisionePOMachine.name)
        }

        if(!checkinExtensions(mvisionePOMachine, virtualMvisionePOMachine)){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOEXTENSIONCHECKIN,"failed to install all extensions")
        }

        if(!checkinPackages(mvisionePOMachine)){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPOPACKAGECHECKIN,"failed to check-in all packages")
        }

        // After the last ext/pkg was checked in, check ePO ready-status to ensure ePO plugins are initialized, then proceed...
        if(!appLayer.appLayerHelper.waitForEPOCoreReadyStatus(30)) {
            m_aasdk.Log.Warn("MVisionEPOSetupExe.doInstall() | Found ePO plugins are still not initialized")
        }


        String skuList = "\"MSP-MVTRIAL-AA\""
        if(m_aasdk.Config.getAppLayerItemsByArtifactId("mvision-edr-agent").size() > 0) {
            skuList += ",\"MSP-MEDR-AA\""
        }

        //#TODO we should see if we can add a validation here to see if tenant is created
        int intTenants = m_aasdk.getConfig().getNumberOfTenants()
        int retryTenantCreation =  1
        boolean tenantStatus = false
        while (!tenantStatus && retryTenantCreation <= 5) {
            for (int x = 1;x <= intTenants; x++) {
                tenantNames.add("${m_aasdk.Config.createMvisionTenantUserName()}")
                tenantPassword.add(m_aasdk.getConfig().createMvisiontenantUserPassword())
            }
            tenantStatus = createTenant(skuList)
            m_aasdk.Log.Info("Return value from the tenant creation API is ${tenantStatus}")

            if(tenantStatus) {
                tenantStatus = activateTenant()
                m_aasdk.Log.Debug("Return value from the tenant activation API is ${tenantStatus}")
                if(!tenantStatus) {
                    m_aasdk.Log.Error("Tried to create tenant and failed in activation ${tenantStatus}")
                }
            }
            retryTenantCreation++
            m_aasdk.Log.Trace("Sleeping 1 minute between retries to create a tenant")
            Thread.sleep(60000) //Sleep 1 minute between retries, I hate this!
            if(!tenantStatus) {
                tenantNames = new ArrayList<String>() //reinitialize tenant names here so that we can retry again
                tenantPassword = new ArrayList<String>() //reinitialize the tenant passwords as well here
            }
        }

        if(!tenantStatus) {
             m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.TENANTACTIVATION, tenantNames)
        }

        LinkedHashMap<String, String> messagesToReturn = new LinkedHashMap<>()
        LinkedHashMap<String, String> tenantInfo = new LinkedHashMap<>()
        if(tenantStatus) {
            [tenantNames, tenantPassword].transpose().each {tenantName,tenantPass->
                tenantInfo.put(tenantName, tenantPass)
                m_aasdk.Log.Debug("Setting  the tenant user name and password ${tenantPass}:" + tenantName)
                messagesToReturn.put(tenantName, tenantPass)
            }
            m_aasdk.getConfig().setMvisionTenantInfo(tenantInfo)
            appLayer.writePodBuildResultsFile(messagesToReturn, "tenantOutput.json")
        }

        // Check ePO ready-status to ensure plugins are initialized before configuring extensions
        if(!appLayer.appLayerHelper.waitForEPOCoreReadyStatus(30)) {
            m_aasdk.Log.Warn("MVisionEPOSetupExe.doInstall() | Found ePO plugins are still not initialized")
        }

        if(!verifyDxlConnectionStatus()){
            m_aasdk.Log.Warn("ERROR:  DXL Broker status is NOT connected this may cause a failure with TIE if it does not connect, but we will not fail here")
        }

        if(!configureExtensions(mvisionePOMachine, virtualMvisionePOMachine)){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"failed to configure one or more extensions")
        }

        // if TIE extension exists, then provision TIE server
        ArrayList<AppLayerItem> alItems = m_aasdk.Config.getAppLayerItemsByArtifactId("TIEServerMgmt")
        if(alItems.size() > 0){
            if(!preTieInstallConfiguration(localGitAWSDir, alItems.get(0).version)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, alItems.get(0).name, mvisionePOMachine.name)
            } else{
                applyCommand = "cd ${localGitAWSDir} && set RETRY=3 && ${localGitAWSDir}\\apply.bat -no-color -auto-approve"
                m_aasdk.Log.Info("Executing ${applyCommand} for TIE Server provisioning")
                applyResult = mvisionePOMachine.execute(applyCommand, 6200, true)
                m_aasdk.Log.Info("AResult from apply.bat is ${applyResult.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
                if(applyResult.ResultType != Constants.RESULT_TYPE.SUCCESS || !applyResult.getFinished() || applyResult.getExitCode() != 0 ){
                    m_aasdk.Log.Info("Provisioning TIE server failed")
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MVISIONEPODEPLOY, appLayerItem.name + " apply.bat " + aws_script_version, mvisionePOMachine.name)
                }

                if(!postConfigureTieServer()) {
                    m_aasdk.Log.Error("TIE Server did not report a health status of OK")
                    overAllStatus &= false
                }
            }
        }

        runServerTasksForMVisionEPO()

        // overAllStatus doesn't need to &= as it never relying on outcome here
        createRDGFile(mvisionePOMachine, localGitAWSDir, podName, m_aasdk.Log)

        if(overAllStatus){
            handlePostDeployAWSCostControlActions()
        }
        return overAllStatus
    }

    //TODO I don't find a right place to make it re-usable and I don't want to create a CommonUtils class for just this. Suggest if any
    static boolean createRDGFile(Machine mvisionePOMachine, String localGitAWSDir, String podName, Logger logger) {
        // Create the rdg file
        logger.Info("createRDGFile() | mvisionePOMachine: ${mvisionePOMachine.name}, localGitAWSDir:${localGitAWSDir},  podName:${podName}")

        //TODO low risk creds, but someday move creds to AASDKDefaults
        String rdpCommand =  "cd ${localGitAWSDir} && powershell -File ${localGitAWSDir}${File.separator}RdpHelper-${podName}.ps1"
        AResult rdpResult = mvisionePOMachine.execute(rdpCommand, 300, true)
        logger.Info("createRDGFile() | Result executing ${rdpCommand} is ${rdpResult}")

        File createdRdgFile = new File("${localGitAWSDir}${File.separator}mvision-${podName}.rdg")
        if(rdpResult.exitCode == 0 && rdpResult.ResultType == Constants.RESULT_TYPE.SUCCESS && createdRdgFile.exists()) {
            logger.Info("createRDGFile() | Created rdg file ${createdRdgFile.getAbsolutePath()} successfully")
            return true
        } else {
            logger.Warn(" createRDGFile() |Failed to create ${createdRdgFile.getAbsolutePath()}")
            return false
        }
    }

/**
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

    boolean handlePreDeployActions() {
        boolean overallResult = true
        overallResult&= handlePreDeployAWSCostControlActions()
        overallResult&= handleS3BucketACLAndPolicyUpdate()

        String backendEndpoint = m_aasdk.Config.getUserParamItem("databus_service_endpoint")
        if(!StringUtils.isNullOrEmpty(backendEndpoint)) {
            setBackendService(backendEndpoint)
        }

        return overallResult
    }

    boolean setBackendService(String backEndService){
        m_aasdk.Log.Trace("setBackendService()")

        String env = m_aasdk.Config.getUserParamItem("aws_pod_environment")
        if(StringUtils.isNullOrEmpty(env))
            env = "preprod"

        String extsvcFileName = "conf\\${env}-extsvc_params.tf"
        File extsvcFile = new File("${localGitAWSDir}\\${extsvcFileName}")
        if(!extsvcFile.exists()) {
            m_aasdk.Log.Warn("Unable to set backend service-> ${extsvcFile.absolutePath} file does not exist ")
            return false
        }

        String extsvcContent = extsvcFile.getText()
        String targetStr = "databus_service_endpoint            = \"api-mvepopreprod.preprod.mvision.mcafee.com\""
        extsvcContent = extsvcContent.replace(targetStr,"databus_service_endpoint\t\t\t= \"${backEndService}\"")
        extsvcFile.setText(extsvcContent)
        m_aasdk.Log.Info("Updated backend service to  -> ${backEndService}")
        return true
    }

    boolean handleS3BucketACLAndPolicyUpdate() {
        m_aasdk.Log.Trace("handleS3BucketACLAndPolicyUpdate() -> Welcome!")

        // Update ACL to private
        String epo_cdn_file_name = "modules\\epo-part-template\\epo-cdn.tf"
        File epo_cdn_file = new File("${localGitAWSDir}\\${epo_cdn_file_name}")
        if(!epo_cdn_file.exists()) {
            m_aasdk.Log.Warn("Unable to update ACL to private -> ${epo_cdn_file} file does not exist ")
            return false
        }

        // It is not specific to any config or podType, but at McAfee level, hence AASDKInput
        String McAfee_CIDRs = m_aasdk.Config.getAASDKInput("McAfee_CIDRs")
        if(StringUtils.isNullOrEmpty(McAfee_CIDRs))
            McAfee_CIDRs = "161.69.0.0/16,103.245.47.20/32" // US and BAN we got from IT

        String epo_cdn_file_content = epo_cdn_file.getText()
        // ref https://www.terraform.io/docs/providers/aws/r/s3_bucket.html
        epo_cdn_file_content = epo_cdn_file_content.replaceAll("public-read", "private")
        epo_cdn_file_content = epo_cdn_file_content.replace("local.doci_params[\"customer_access_ips\"]", "\"${McAfee_CIDRs}\"")
        epo_cdn_file.setText(epo_cdn_file_content)
        m_aasdk.Log.Info("Updated ACL to private and included McAfee CIDR blocks for access restriction in -> ${epo_cdn_file}")

        return true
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
    boolean handlePreDeployAWSCostControlActions(){
        String aws_enable_appd_reporting = m_aasdk.Config.getUserParamItem("aws_enable_appd_reporting")
        m_aasdk.Log.Trace("handlePreDeployAWSCostControlActions() -> aws_enable_appd_reporting: ${aws_enable_appd_reporting}")

        if(null != aws_enable_appd_reporting && "False".equalsIgnoreCase(aws_enable_appd_reporting)){
            // This isn't coming from UI, but is something AASDK will handle if any in future
            String env = m_aasdk.Config.getUserParamItem("aws_pod_environment")
            if(StringUtils.isNullOrEmpty(env))
                env = "preprod"
            // mvision-epo-aws/conf/preprod-extsvc_params.tf
            String extsvc_params_file_name = "conf\\${env}-extsvc_params.tf"
            File extsvc_params_file = new File("${localGitAWSDir}\\${extsvc_params_file_name}")
            if(!extsvc_params_file.exists()) {
                m_aasdk.Log.Warn("Not turning off AppDynamics reporting -> ${extsvc_params_file} file does not exist ")
                return false
            }

            String paramFileContent = extsvc_params_file.getText()
            paramFileContent = paramFileContent.replaceAll(/appd_controller_accesskey.*/, "appd_controller_accesskey                 = \"\"")
            paramFileContent = paramFileContent.replaceAll(/appd_controller_host.*/, "appd_controller_host                 = \"\"")
            paramFileContent = paramFileContent.replaceAll(/appd_controller_account.*/, "appd_controller_account                 = \"\"")
            paramFileContent = paramFileContent.replaceAll(/appd_app_name.*/, "appd_app_name                 = \"\"")
            extsvc_params_file.setText(paramFileContent)

            m_aasdk.Log.Info("AppDynamics reporting disabled in -> ${extsvc_params_file}")
        }
        return true
    }

    boolean preloadS3Files(Machine epoMachine, Machine virtualMvisionEPO, String partition) {
        /*
        Copy the assigned ePO extensions and packages to \Automation\AWS\s3-files\ folder so apply.bat can then copy this over to doci s3
        This way these extensions are installed when mvision epo chef scripts are setting up the pod while aasdk is waiting for epocore ready-status
        When aasdk later tries to isntall same extensions and packages it should be like no-operation and save time
         */
        boolean overallStatus = true
        String s3FilesPath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS", "s3-files", "sw-repo", partition)
        String destExtensionFolder = m_aasdk.Config.joinPaths(s3FilesPath, "extensions")
        String destPackageFolder = m_aasdk.Config.joinPaths(s3FilesPath, "packages")
        ArrayList<Extension> extensions = appLayer.getExtensionDeployersForMachine(virtualMvisionEPO)

        extensions.each {
            m_aasdk.Log.Info("preloadS3Files | Copying ePO extension ${it.appLayerItem}")
            String extensionPath = getAppLayer().downloadAppLayerItem(it.appLayerItem)
            try {
                FileUtils.copyFileToDirectory(new File(extensionPath), new File(destExtensionFolder))
            } catch (Exception ex) {
                m_aasdk.Log.Warn("preloadS3Files | exception copying ${extensionPath} to ${destExtensionFolder}, ex:${ex.message}")
                overallStatus &= false
            }
        }

        ArrayList<AppLayerItem> allPackages = m_aasdk.Config.getMvisionEPOPackagesByDeploymentType(Constants.DEPLOYMENT_TYPE.PACKAGE)
        ArrayList<AppLayerItem> forSkipping = new ArrayList<AppLayerItem>()
        ArrayList<Package> toBeCheckedIn = new ArrayList<Package>()

        m_aasdk.Log.Info("preloadS3Files | all epo packages : ${allPackages.collect {it.artifactIdAndVbp}}")
        ArrayList<Machine> machinesToCheckin =  new ArrayList<Machine>()

        machinesToCheckin.add(epoMachine)
        allPackages.each {onePack ->
            if(appLayer.appLayerHelper.getMachinesForAppLayerItem(onePack).size() == 0 && !('MVISION_FORCE_CHECKIN' in onePack.attrs)) {
                forSkipping.add(onePack)
            } else {
                machinesToCheckin = this.appLayer.appLayerHelper.getMachinesForAppLayerItem(this.appLayerItem)
                toBeCheckedIn.add(appLayer.deployerLoader.GetPackageDeployerForAppLayerItem(onePack, machinesToCheckin))
            }
        }
        m_aasdk.Log.Info("preloadS3Files | all skipped packages: ${forSkipping.collect {it.artifactIdAndVbp}}")
        m_aasdk.Log.Info("preloadS3Files | all assigned packages: ${toBeCheckedIn.collect {it.appLayerItem.artifactIdAndVbp}}")
        toBeCheckedIn.each {
            m_aasdk.Log.Info("preloadS3Files | Copying ePO package ${it.appLayerItem}")
            String packagePath = getAppLayer().downloadAppLayerItem(it.appLayerItem)
            try {
                File srcFile = new File(packagePath)
                // prefix "zz_CDA__" to filename so they are checked-in last into ePO via natural sort order
                String newFileName = "zz_cda"
                if (srcFile.name.length() < 16) {
                    // make short flenames (typically ENS packages) more identifiable
                    newFileName = "${newFileName}_${it.appLayerItem.artifactId}_${it.appLayerItem.artifactVersion}_${it.appLayerItem.productBuild}_${srcFile.name}"
                } else {
                    newFileName = "${newFileName}_${srcFile.name}"
                }
                FileUtils.copyFile(srcFile, new File(m_aasdk.Config.joinPaths(destPackageFolder, newFileName)))
            } catch (Exception ex) {
                m_aasdk.Log.Warn("preloadS3Files | exception copying ${packagePath} to ${destPackageFolder}, ex:${ex.message}")
                overallStatus &= false
            }
        }

        return overallStatus
    }

    boolean checkinExtensions(Machine epoMachine, Machine virtualMvisionEPO) {

        boolean overallStatus = true

        ArrayList<Extension> extensions = appLayer.getExtensionDeployersForMachine(virtualMvisionEPO)
        m_aasdk.Log.Info("Extensions are ${extensions}")

        extensions.each {
            m_aasdk.Log.Info("Extension: " + it.appLayerItem)
        }

        extensions.each {
            if(!appLayer.appLayerHelper.waitForEPOCoreReadyStatus(60)) {
                m_aasdk.Log.Warn("ePO is not ready to check in extension ${it.appLayerItem}")
            }
            if(!it.CheckIn()){
                m_aasdk.Log.Error("Failed to install extension ${it.appLayerItem.name}")
                overallStatus &= false
            }
        }
        return overallStatus
    }

    boolean configureExtensions(Machine epoMachine, Machine virtualMvisionEPO) {
        boolean overallStatus = true
        ArrayList<Extension> extensions = appLayer.getExtensionDeployersForMachine(virtualMvisionEPO, true)
        m_aasdk.Log.Info("configureExtensions() beginning")

        extensions.each {
            if(it.appLayerItem.attrs.contains("MVISION_CONFIGURE")) {
                m_aasdk.Log.Info("configure extension ${it.appLayerItem}")
                if(!it.doMVisionConfigure()) {
                    m_aasdk.Log.Error("Failed to configure extension ${it.appLayerItem.name}")
                    overallStatus &= false
                }
            }
        }
        return overallStatus
    }

    boolean checkinPackages(Machine epoMachine) {

        boolean overallStatus = true

        ArrayList<AppLayerItem> allPackages = m_aasdk.Config.getMvisionEPOPackagesByDeploymentType(Constants.DEPLOYMENT_TYPE.PACKAGE)
        ArrayList<AppLayerItem> forSkipping = new ArrayList<AppLayerItem>()
        ArrayList<Package> toBeCheckedIn = new ArrayList<Package>()

        m_aasdk.Log.Info("PACKAGES - ALL: ${allPackages.collect {it.artifactIdAndVbp}}")

        ArrayList<Machine> machinesToCheckin =  new ArrayList<Machine>()

        machinesToCheckin.add(epoMachine)
        allPackages.each {onePack ->
            if(appLayer.appLayerHelper.getMachinesForAppLayerItem(onePack).size() == 0 && !('MVISION_FORCE_CHECKIN' in onePack.attrs)) {
                forSkipping.add(onePack)
            } else {
                machinesToCheckin = this.appLayer.appLayerHelper.getMachinesForAppLayerItem(this.appLayerItem)
                toBeCheckedIn.add(appLayer.deployerLoader.GetPackageDeployerForAppLayerItem(onePack, machinesToCheckin))
            }
        }
        m_aasdk.Log.Info("PACKAGES - SKIPPED: ${forSkipping.collect {it.artifactIdAndVbp}}")

        m_aasdk.Log.Info("PACKAGES - CHECKED: ${toBeCheckedIn.collect {it.appLayerItem.artifactIdAndVbp}}")
        //String packagePath = null
        toBeCheckedIn.each {
            if(!appLayer.appLayerHelper.waitForEPOCoreReadyStatus(60)) {
                m_aasdk.Log.Warn("ePO is not ready to check in the package ${it.appLayerItem}")
            }
            it.setForceCheckin(true)
            if (!it.CheckIn()) {
                m_aasdk.Log.Error("Failed to check in the package ${it.appLayerItem.name}")
                overallStatus &= false
            }
        }
        return overallStatus
    }


    boolean createTenant(String productSkus) {
        MvisionEPO_Tenant tenant = new MvisionEPO_Tenant(m_aasdk, appLayer, appLayerItem, machineList, false)
        int retries = 0
        boolean success = false
        boolean overallResult =  true

        tenantNames.each {tenantName ->
            success=false // This is needed so that all tenants will get created! not just the first one
            retries=0     // reset retries for each tenant and sku attempt
            while(!success && retries < 4) {
                try {
                    m_aasdk.Log.Debug("We are retrying the creation of tenant ${tenantName} ${retries}th time for SKUs ${productSkus}")
                    success = tenant.createTenantInGivenPod(tenantName, productSkus)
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
            while(!success && retries < 10) {
                Thread.sleep(60000)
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

    static boolean preTieInstallConfiguration(String targetDir, String version){
        m_aasdk.Log.Info("pre-configuring MVision TIE for AMI version ${version}")
        try {
            // enable TIE
            String strMatch = "tie_enabled                                                = "
            String fContent = new File("${targetDir}\\pod-params.tf").getText()
            fContent = fContent.replaceAll("${strMatch}false","${strMatch}true")
            new File("${targetDir}\\pod-params.tf").setText(fContent)

            // set ami file name if not "Production"
            if(version != "Production") {
                String tieAmiName = "tie-tc-mv-${version}.Main"
                String tfInstanceFile = "${targetDir}\\pod-instance_conf.tf"
                fContent = new File(tfInstanceFile).getText()
                fContent = fContent.replaceAll("tie-tc-mv-[0-9]*\\.[0-9]*\\.[0-9]*\\.[0-9]*\\.[0-9]*\\.Main", tieAmiName)
                new File(tfInstanceFile).setText(fContent)
            }
            return true
        } catch(Exception e) {
            m_aasdk.Log.Error("failed to pre-configure TIE, exception:  ${e.message}")
            return false
        }
    }

    boolean postConfigureTieServer(){
        m_aasdk.Log.Info("starting postConfigureTieServer()...")
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, true, null, null)
        if(!remoteCommands.waitForTieServerHealth(60)) {
            m_aasdk.Log.Error("TIE Server did not report a health status of OK")
            return false
        }
        return true
    }

    boolean preInstallConfiguration(Machine controller, String targetPath) {
        //Download the ePO build and place it in the s3-files folder before running apply.bat
        try {
            String ePOAli = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + '\\' + appLayerItem.relativeArtifactPath()
            File targetDir = new File(targetPath)
            targetDir.mkdirs()

            String ePOZipFileName = appLayerItem.relativeArtifactPath() + "\n"
            File versionFile = new File("${targetDir}\\version.txt")
            versionFile.write(ePOZipFileName)
            File ePOSrcFile = new File(ePOAli)
            File ePOZipFile = new File("${targetDir}\\epo.zip")

            FileUtils.copyFile(ePOSrcFile, ePOZipFile)
            if(!ePOZipFile.exists() || ePOSrcFile.length() != ePOZipFile.length()) {
                m_aasdk.Log.Error("Unable to copy epo build ${ePOAli} to ${targetDir}")
            } else {
                m_aasdk.Log.Info("Copied epo build ${ePOAli} to ${targetDir}")
                return true
            }
        } catch(Exception e) {
            m_aasdk.Log.Error("Caught an ${e.getClass().getCanonicalName()}. Message: ${e.getMessage()}")
            m_aasdk.Log.Trace(e.printStackTrace())
        }
        return false
    }

    boolean needsPreConfiguration(String artifactId) {
        ArrayList<AppLayerItem> artifactList = m_aasdk.Config.getAppLayerItemsByArtifactId(artifactId)
        if(artifactList.isEmpty() || artifactList.get(0).version.toLowerCase().equals("production")) {
            return false
        }
        m_aasdk.Log.Info("${artifactId} version is NOT Production, ${artifactList.get(0).name} version ${artifactList.get(0).version} will be deployed.")
        return true
    }

    static boolean verifyDxlConnectionStatus(){

        try {
            RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, null)

            if(remoteCommands.runServerTaskByTaskName("dxl.serverTask.evaluateTag")) {
                m_aasdk.Log.Info("Successfully executed 'Manage DXL Brokers' server task")
            } else {
                m_aasdk.Log.Warn("Could not execute 'Manage DXL Brokers' server task")
            }

            if(remoteCommands.getDxlBrokerStatus()) {
                m_aasdk.Log.Info("Successfully executed getDxlBrokerStatus()")
            } else {
                m_aasdk.Log.Warn("dxl broker status is not connected this may cause a failure with TIE if it does not connect")
            }

            if(remoteCommands.waitForDxlBrokerConnected()) {
                m_aasdk.Log.Info("Successfully executed waitForDxlBrokerConnected()")
            } else {
                m_aasdk.Log.Warn("ePO was unable to connect to the DXL broker, this may cause a failure with TIE if does not connect")
                return false
            }
            return true

        } catch(Exception e){
            m_aasdk.Log.Error("an exception occured in verifyDxlConnectionStatus().  Exception: ${e}")
            return false
        }
    }

}
