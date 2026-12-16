package com.mcafee.mis.aasdk.sdk.v1


import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.SchedulableEndPointIFace
import com.mcafee.mis.aasdk.common.SchedulableEndPointModel
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.sdk.v1.Build.SetPromotionState
import com.mcafee.mis.aasdk.sdk.v1.Export.*
import com.mcafee.mis.aasdk.sdk.v1.Job.*
import com.mcafee.mis.aasdk.sdk.v1.Monitoring.LogLevel
import com.mcafee.mis.aasdk.sdk.v1.PodDeployment.*
import com.mcafee.mis.aasdk.sdk.v1.PodInfo.*
import com.mcafee.mis.aasdk.sdk.v1.PodMgmt.*
import com.mcafee.mis.aasdk.sdk.v1.PodMgmt.AddNicToMachine
import com.mcafee.mis.aasdk.sdk.v1.PodMgmt.Ede.AddDeploymentKey
import com.mcafee.mis.aasdk.sdk.v1.Products.CloudBridge.LinkCloudBridgeAccount
import com.mcafee.mis.aasdk.sdk.v1.Products.FedRamp.AuditClients
import com.mcafee.mis.aasdk.sdk.v1.Products.FedRamp.HardenClients
import com.mcafee.mis.aasdk.sdk.v1.Products.MA.SetAutoRebootDuringProductDeployment
import com.mcafee.mis.aasdk.sdk.v1.Products.MA.EnableDetailedLogging
import com.mcafee.mis.aasdk.sdk.v1.Products.MCP.Configure
import com.mcafee.mis.aasdk.sdk.v1.Products.MDE.DecryptClient
import com.mcafee.mis.aasdk.sdk.v1.Products.MDE.DisableMDE
import com.mcafee.mis.aasdk.sdk.v1.Products.MDE.EncryptClient
import com.mcafee.mis.aasdk.sdk.v1.Products.MDE.SetupLDAP
import com.mcafee.mis.aasdk.sdk.v1.Products.MDE.AllowOnlyUsedSectorsForEncryption
import com.mcafee.mis.aasdk.sdk.v1.Products.MNE.BitlockerCanEncryptUsedSpaceOnly
import com.mcafee.mis.aasdk.sdk.v1.Products.MVISION_EDR.ConfigureMVisionEDR
import com.mcafee.mis.aasdk.sdk.v1.Products.MVISION_EPO.DownloadEpoLogs
import com.mcafee.mis.aasdk.sdk.v1.Products.SUVP.GetSuvpResults
import com.mcafee.mis.aasdk.sdk.v1.Products.SUVP.SetCommercialId
import com.mcafee.mis.aasdk.sdk.v1.Products.Solidcore.RemoveSolidcoreUpdateMode
import com.mcafee.mis.aasdk.sdk.v1.Products.Solidcore.SetSolidcoreUpdateMode
import com.mcafee.mis.aasdk.sdk.v1.Products.Solidcore.SolidifyClient
import com.mcafee.mis.aasdk.sdk.v1.Products.ePOMER.CollectLogs
import com.mcafee.mis.aasdk.sdk.v1.Remoting.*
import com.mcafee.mis.aasdk.sdk.v1.Test.RunTest
import com.mcafee.mis.aasdk.sdk.v1.Test.RunTests
import org.mortbay.jetty.Server
import org.mortbay.jetty.servlet.Context
import org.mortbay.jetty.servlet.ServletHolder

/**
 * AASDK REST API v1
 */
class AASDKv1 {
    public static GetContext(Server server) {
        //Context contextv1 = new Context(server, "/v1", Context.SESSIONS)
        Context contextv1 = new Context(Context.SESSIONS)
        contextv1.setContextPath("/v1")

        // General
        // - help
        contextv1.addServlet(GetStatus, "/GetStatus")
        contextv1.addServlet(GetVersion, "/GetVersion")
        contextv1.addServlet(GetAllAPIs, "/GetAllAPIs")
        contextv1.addServlet(ResetService, "/ResetService")

        // Test
        contextv1.addServlet(RunTest, "/Test/RunTest")
        contextv1.addServlet(RunTests, "/Test/RunTests")

        //Export
        contextv1.addServlet(ExportServerSnapshot, "/Export/ExportServerSnapshot")

        // Job
        contextv1.addServlet(GetJobId, "/Job/GetJobId")
        contextv1.addServlet(GetResultsUrl, "/Job/GetResultsUrl")
        contextv1.addServlet(GetTestWrapper, "/Job/GetTestWrapper")
        contextv1.addServlet(GetLogPath, "/Job/GetLogPath")
        contextv1.addServlet(BuildDone, "/Job/BuildDone")
        contextv1.addServlet(LogStatus, "/Job/LogStatus")
        contextv1.addServlet(PostResults, "/Job/PostResults")
        contextv1.addServlet(LeasePod, "/Job/LeasePod")
        contextv1.addServlet(GetWrapperParameters, "/Job/GetWrapperParameters")
        contextv1.addServlet(UpdateIpAddresses, "/Job/UpdateIpAddresses")
        contextv1.addServlet(GetTriggeredBLSID, "/Job/GetTriggeredBLSID")

        // Monitoring
        contextv1.addServlet(LogLevel, "/Monitoring/LogLevel")

        // PodDeployment
        contextv1.addServlet(GetNRABootstrap, "/PodDeployment/GetNRABootstrap")
        contextv1.addServlet(ProvisionPod, "/PodDeployment/ProvisionPod")
        contextv1.addServlet(GetPodBuildWarnings, "/PodDeployment/GetPodBuildWarnings")
        contextv1.addServlet(ValidatePod, "/PodDeployment/ValidatePod")
        contextv1.addServlet(DeployAppLayerItem, "/PodDeployment/DeployAppLayerItem")
        contextv1.addServlet(DeployAppLayer, "/PodDeployment/DeployAppLayer")
        contextv1.addServlet(CreateSnapShot, "/PodDeployment/CreateSnapShot")
        contextv1.addServlet(RevertToSnapShot, "/PodDeployment/RevertToSnapShot")
        contextv1.addServlet(CleanupEnvironment, "/PodDeployment/CleanupEnvironment")
        contextv1.addServlet(ConfigureEnvironment, "/PodDeployment/ConfigureEnvironment")

        // PodInfo
        contextv1.addServlet(GetMachines, "/PodInfo/GetMachines")
        contextv1.addServlet(GetClients, "/PodInfo/GetClients")
        contextv1.addServlet(GetCloneTicket, "/PodInfo/GetCloneTicket")
        contextv1.addServlet(GetCredentials, "/PodInfo/GetCredentials")
        // - contextv1.addServlet(GetInstalledProducts, "/PodInfo/GetInstalledProducts")
        contextv1.addServlet(GetReportedProducts, "/PodInfo/GetReportedProducts")
        contextv1.addServlet(GetCheckedInPackage, "/PodInfo/GetCheckedInPackage")
        contextv1.addServlet(GetAllCheckedInPackages, "/PodInfo/GetAllCheckedInPackages")
        contextv1.addServlet(GetAllInstalledExtensions, "/PodInfo/GetAllInstalledExtensions")
        contextv1.addServlet(FindMachine, "/PodInfo/FindMachine")
        contextv1.addServlet(GetPodConfig, "/PodInfo/GetPodConfig")
        contextv1.addServlet(GetServers, "/PodInfo/GetServers")
        contextv1.addServlet(GetEpoUrls, "/PodInfo/GetEpoUrls")
        contextv1.addServlet(GetEpoConnectorUrl, "/PodInfo/GetEpoConnectorUrl")
        contextv1.addServlet(GetEpoConnectorProxyUrl, "/PodInfo/GetEpoConnectorProxyUrl")
        contextv1.addServlet(GetEnvironment, "/PodInfo/GetEnvironment")
        contextv1.addServlet(GetPodCredentials, "/PodInfo/GetPodCredentials")
        contextv1.addServlet(GetEpoDetails, "/PodInfo/GetEpoDetails")
        contextv1.addServlet(GetMvisionEpoDetails, "/PodInfo/GetMvisionEpoDetails")
        contextv1.addServlet(GetPackageRadarId, "/PodInfo/GetPackageRadarId")
        contextv1.addServlet(GetPodNumber, "/PodInfo/GetPodNumber")
        contextv1.addServlet(GetPodFolder, "/PodInfo/GetPodFolder")
        contextv1.addServlet(GetDatastore, "/PodInfo/GetDatastore")
        contextv1.addServlet(GetAppleDatastore, "/PodInfo/GetAppleDatastore")
        contextv1.addServlet(GetActiveDirectoryDomainName, "/PodInfo/GetActiveDirectoryDomainName")
        contextv1.addServlet(GetDxlBrokerPort, "/PodInfo/GetDxlBrokerPort")
        contextv1.addServlet(GetPodPrefix, "/PodInfo/GetPodPrefix")
        contextv1.addServlet(GetVcenterCreds, "/PodInfo/GetVcenterCreds")
        contextv1.addServlet(GetKernelDebuggingTargets, "/PodInfo/GetKernelDebuggingTargets")

        // PodMgmt
        contextv1.addServlet(PodStop, "/PodMgmt/PodStop")
        contextv1.addServlet(PodStart, "/PodMgmt/PodStart")
        contextv1.addServlet(PodSnapshotCreate, "/PodMgmt/PodSnapshotCreate")
        contextv1.addServlet(PodSnapshotRevert, "/PodMgmt/PodSnapshotRevert")
        contextv1.addServlet(PodSnapshotDelete, "/PodMgmt/PodSnapshotDelete")
        contextv1.addServlet(GetPodSnapshots, "/PodMgmt/GetPodSnapshots")
        contextv1.addServlet(GetExtensions, "/PodMgmt/GetExtensions")
        contextv1.addServlet(CheckInExtension, "/PodMgmt/CheckInExtension")
        contextv1.addServlet(UpgradeExtension, "/PodMgmt/UpgradeExtension")
        contextv1.addServlet(GetPackages, "/PodMgmt/GetPackages")
        contextv1.addServlet(CheckInPackage, "/PodMgmt/CheckInPackage")
        contextv1.addServlet(DeployPackageToEndPoints, "/PodMgmt/DeployPackageToEndPoints")
        contextv1.addServlet(DeployUpdateToEndPoints, "/PodMgmt/DeployUpdateToEndPoints")
        contextv1.addServlet(DeployUpgradeToAppServer, "/PodMgmt/DeployUpgradeToAppServer")
        contextv1.addServlet(OpenPortOnWindowsClients, "/PodMgmt/OpenPortOnWindowsClients")
        contextv1.addServlet(DeploySQLServerMgmtStudio, "/PodMgmt/DeploySQLServerMgmtStudio")
        contextv1.addServlet(GetVMSnapshots, "/PodMgmt/GetVMSnapshots")
        contextv1.addServlet(GetCurrentSnapshot, "/PodMgmt/GetCurrentSnapshot")
        contextv1.addServlet(UninstallProductsFromEndPoints, "/PodMgmt/UninstallProductsFromEndPoints")
        contextv1.addServlet(SetEFIBoot, "/PodMgmt/SetEFIBoot")
        contextv1.addServlet(AddMachines, "/PodMgmt/AddMachines")
        contextv1.addServlet(AddDeploymentKey, "/PodMgmt/Ede/AddDeploymentKey")
        contextv1.addServlet(InstallForeignAgents, "/PodMgmt/InstallForeignAgents")
        contextv1.addServlet(UpdatePodMachineOu, "/PodMgmt/UpdatePodMachineOu")
        contextv1.addServlet(AddNicToMachine, "/PodMgmt/AddNicToMachine")
        contextv1.addServlet(ReconfigurePodForDirtyLab, "/PodMgmt/ReconfigurePodForDirtyLab")
        contextv1.addServlet(DigestDirtyLabPBJ, "/PodMgmt/DigestDirtyLabPBJ")

        // Remoting
        contextv1.addServlet(GetPort, "/Remoting/GetPort")
        contextv1.addServlet(Execute, "/Remoting/Execute")
        contextv1.addServlet(ExecuteAsync, "/Remoting/ExecuteAsync")
        contextv1.addServlet(GetExecuteStatus, "/Remoting/GetExecuteStatus")
        contextv1.addServlet(WaitForExecuteStatus, "/Remoting/WaitForExecuteStatus")
        contextv1.addServlet(UploadDirectory, "/Remoting/UploadDirectory")
        contextv1.addServlet(DownloadDirectory, "/Remoting/DownloadDirectory")
        contextv1.addServlet(UploadFile, "/Remoting/UploadFile")
        contextv1.addServlet(DownloadFile, "/Remoting/DownloadFile")
        contextv1.addServlet(Shutdown, "/Remoting/Shutdown")
        contextv1.addServlet(PowerOn, "/Remoting/PowerOn")
        contextv1.addServlet(Reboot, "/Remoting/Reboot")
        contextv1.addServlet(RunTestWrapper, "/Remoting/RunTestWrapper")
        contextv1.addServlet(GetWrapperLog, "/Remoting/GetWrapperLog")
        contextv1.addServlet(AWSResourceStateManager, "/Remoting/AWSResourceStateManager")
        contextv1.addServlet(GCPResourceStateManager, "/Remoting/GCPResourceStateManager")

        // Products - CloudBridge
        contextv1.addServlet(LinkCloudBridgeAccount, "/Products/CloudBridge/LinkCloudBridgeAccount")

        // Products - Solidcore
        contextv1.addServlet(SolidifyClient, "/Products/Solidcore/SolidifyClient")
        contextv1.addServlet(SetSolidcoreUpdateMode, "/Products/Solidcore/SetSolidcoreUpdateMode")
        contextv1.addServlet(RemoveSolidcoreUpdateMode, "/Products/Solidcore/RemoveSolidcoreUpdateMode")

        // Products - MDE
        contextv1.addServlet(EncryptClient, "/Products/MDE/EncryptClient")
        contextv1.addServlet(DecryptClient, "/Products/MDE/DecryptClient")
        contextv1.addServlet(DisableMDE, "/Products/MDE/DisableMDE")
        contextv1.addServlet(SetupLDAP, "/Products/MDE/SetupLDAP")
        contextv1.addServlet(AllowOnlyUsedSectorsForEncryption, "/Products/MDE/AllowOnlyUsedSectorsForEncryption")

        // Products - MNE
        contextv1.addServlet(BitlockerCanEncryptUsedSpaceOnly, "/Products/MNE/BitlockerCanEncryptUsedSpaceOnly")

        // Products - DLP
        contextv1.addServlet(Configure, "/Products/DLP/Configure")

        // Products - MCP
        contextv1.addServlet(Configure, "/Products/MCP/Configure")

        // Products - ePOMER
        contextv1.addServlet(CollectLogs, "/Products/ePOMER/CollectLogs")

        // Products - MA
        contextv1.addServlet(SetAutoRebootDuringProductDeployment, "/Products/MA/SetAutoRebootDuringProductDeployment")
        contextv1.addServlet(EnableDetailedLogging, "/Products/MA/EnableDetailedLogging")

        // Products - MVISION_EPO
        contextv1.addServlet(DownloadEpoLogs, "/Products/MVISION_EPO/DownloadEpoLogs")

        // Products - MVISION_EDR
        contextv1.addServlet(ConfigureMVisionEDR, "/Products/MVISION_EDR/ConfigureMVisionEDR")

        // Products - SUVP
        contextv1.addServlet(GetSuvpResults, "/Products/SUVP/GetSuvpResults")
        contextv1.addServlet(SetCommercialId, "/Products/SUVP/SetCommercialId")

        // Products - FedRamp
        contextv1.addServlet(HardenClients, "/Products/FedRamp/HardenClients")
        contextv1.addServlet(AuditClients, "/Products/FedRamp/AuditClients")

        // Build
        contextv1.addServlet(SetPromotionState, "/Build/SetPromotionState")

        // Foreign Agent Installation
        contextv1.addServlet(InstallForeignEPOAgents, "/Agent/InstallForeignEPOAgents")
        contextv1.addServlet(InstallForeignHXAgents, "/Agent/InstallForeignHXAgents")

        return contextv1
    }

    static def registerSchedulableTasks(Context context) {
        try {
            List<String> commands = new ArrayList<>()
            for(ServletHolder holder : context.getServletHandler().getServlets())
            {
                // look for only aasdk apis
                if(holder.className.startsWith("com.mcafee.mis.aasdk.sdk.v1.Remoting"))
                {
                    Class clazz = Class.forName(holder.className)
                    // check if it is schedulable
                    if(SchedulableEndPointIFace.class.isAssignableFrom(clazz)){
                        SchedulableEndPointIFace inst = clazz.newInstance()
                        List<SchedulableEndPointModel> tasks = (List<SchedulableEndPointModel>)inst.getExecutables()
                        AASDKService.AASDK.Log.Info("registerSchedulableTasks() | Class: ${holder.className}, Tasks: ${tasks}")
                        createScheduledTaskScriptsAndCommands(tasks, commands)
                    }
                }
            }
            // Createing a bat file and call NRA
            createScheduledTasksThruNRA(commands)
        }catch(Exception e){
            e.printStackTrace()
            AASDKService.AASDK.Log.Error("Failed to add schedulable apis. Reason: ${e.message}")
        }
    }

    static def createScheduledTasksThruNRA(ArrayList<String> commands) {
        // base case s1
        if(null == commands || commands.size() == 0)
            return

        AASDKService.AASDK.Log.Info("createScheduledTasksThruNRA() | Commands to execute : ${commands}")

        File cmdForNra = new File("temp_schedule_tasks_cmd.bat")
        cmdForNra.createNewFile() // not deleting this file, might be useful when debugging issue
        StringBuilder bldr = new StringBuilder()
        commands.each { it ->
            bldr.append(it).append(System.getProperty("line.separator"))
        }
        cmdForNra.setText(bldr.toString())

        ArrayList<Machine> controllers = AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        if(controllers.isEmpty()) {
            AASDKService.AASDK.Log.Error("createScheduledTasksThruNRA() | ola! couldnot find Ctrl machine")
            return
        }

        Machine ctrlMachine = controllers[0]

        AASDKService.AASDK.Log.Info("createScheduledTasksThruNRA() | Executing file ${cmdForNra.getAbsolutePath()}")
        // The commands are local and predictly fast. Hence not use executeAsync and a while loop
        AResult applyResult = ctrlMachine.execute(cmdForNra.getAbsolutePath(), 60, true)
        AASDKService.AASDK.Log.Info("createScheduledTasksThruNRA() | Result from the command is ${applyResult}")
        if(applyResult.ResultType != Constants.RESULT_TYPE.SUCCESS || applyResult.exitCode > 0) {
            AASDKService.AASDK.Log.Error("createScheduledTasksThruNRA() | NRA Output: ${applyResult.message}")
            return
        }
    }

    /*
    Create powershell scripts to invoke rest endpoints and also create command line to add scheduled task
    FYI: For anyone new to Java, reg 'commands' list reference/address is passed as value
    (https://stackoverflow.com/questions/40480/is-java-pass-by-reference-or-pass-by-value)
     */
    static def createScheduledTaskScriptsAndCommands(List<SchedulableEndPointModel> models, List<String> commands) {
        // base case s1
        if(null == models || models.size() == 0)
            return

        for(SchedulableEndPointModel model: models){
            try{

                // some basic check
                if(!model.isValid()){
                    AASDKService.AASDK.Log.Warn("createScheduledTaskScriptsAndCommands() | SchedulableEndPointModel isn't valid ${model}")
                    continue
                }
                AASDKService.AASDK.Log.Debug("createScheduledTaskScriptsAndCommands() | Working on SchedulableEndPointModel : ${model}")

                String rootDir =  "scripts" + File.separator + "PowershellUtils"
                String powershellScriptFileName = rootDir + File.separator + "scheduledTaskTemplate.ps1"
                File powershellScript = new File(powershellScriptFileName)

                // base case s2
                if(!powershellScript.exists()){
                    AASDKService.AASDK.Log.Warn("createScheduledTaskScriptsAndCommands() |  No scheduler template available at ${powershellScriptFileName}")
                    return
                }

                File outputDir = new File("${AASDKService.AASDK.Log.logDirectory}${File.separator}scheduledTasks")
                outputDir.mkdirs()
                String content = powershellScript.getText()
                content = content.replace("INPUT_URI", model.uri)
                content = content.replace("INPUT_METHOD", model.method)
                content = content.replace("INPUT_BODY", model.body == null? "" : model.body)
                content = content.replace("INPUT_CONTENTTYPE", model.contentType)
                content = content.replace("INPUT_OUTPUT_FILE", "${outputDir.getAbsolutePath()}${File.separator}${model.name}")
                content = content.replace("INPUT_NAME", model.name)

                String scriptsStore = rootDir + File.separator + "scheduledTasks"
                File scriptsRoot = new File(scriptsStore)
                scriptsRoot.mkdir() // s?
                File script = new File(scriptsStore + File.separator + model.name + ".ps1")
                script.delete()
                if(script.createNewFile()){
                    script.setText(content)

                    // FYI: Adding two separate commands as there isn't one to do both.
                    // Ref: https://docs.microsoft.com/en-us/windows-server/administration/windows-commands/schtasks
                    String createTaskCMD = "schtasks /create /tn ${model.name} /F /sc DAILY /ru System /tr \"powershell -F ${script.getAbsolutePath()}\""
                    String disableTaskCMD = "schtasks.exe /change /tn  \"${model.name}\" /disable"

                    // Add commands to file:
                    commands.add(createTaskCMD)
                    commands.add(disableTaskCMD)
                }
            }catch(Exception e){
                e.printStackTrace()
                AASDKService.AASDK.Log.Error("createScheduledTaskScriptsAndCommands() | Failed to create scheduled task ${e.message}")
            }
        }
    }
}
