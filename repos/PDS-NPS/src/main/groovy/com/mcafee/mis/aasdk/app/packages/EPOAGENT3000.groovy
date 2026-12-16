package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.deployer.Deployer
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import groovyx.net.http.HTTPBuilder
import org.apache.commons.io.FileUtils
import org.apache.http.client.utils.URIBuilder

import java.time.Duration
import java.time.Instant

import static groovyx.net.http.ContentType.BINARY
import java.util.concurrent.ConcurrentHashMap


/**
 * Created by psankara on 9/28/2017.
 */
class EPOAGENT3000 extends Package {
    static final Object epoDownloaderLock = new Object()

    EPOAGENT3000(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        if (m_aasdk.Config.isOnPrem()) {
            return McAfeeAgentInstallOrUpgradeOnPrem(this.appLayerItem, machinesToDeploy, taskName, timeout, deployPackageActions)
        } else if(m_aasdk.Config.isMvisionEPO_AWS()){
            return appLayer.deployToEndpoints(appLayerItem, machinesToDeploy, taskName)
        }
        return false
    }

    protected boolean McAfeeAgentInstallOrUpgradeOnPrem(AppLayerItem appLayerItem, ArrayList<Machine> machines = null, String taskName = null, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        m_aasdk.Log.Debug("class inside EPOAGENT3000.groovy")
        ArrayList<Machine> machinesToDeploy = machines
        if (null == machinesToDeploy) {
            machinesToDeploy = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        }

        if(machinesToDeploy.size() == 0) {
            m_aasdk.Log.Info("No machines requested ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.path}")
            return true
        }
        // TODO: PERDP
        String groupName = null
        if(m_aasdk.getConfig().getPodType() != Constants.POD_TYPE.MVISION_EPO_AWS) {
            ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
            if(ePOMachines.size() == 0) {
                machinesToDeploy.each {
                    addFailedMachine(it)
                }
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.INVALID_CONFIG, "${appLayerItem}, No ePO Machines found for deployment", failedMachines)
            }


            ePOMachines.each {

                String epoGroupName = Constants.OSLANGUAGE_EXTENSIONINFO.getValueFromOSExtInfo(it.OSLanguage, "GROUPNAME")
                String groupExtName = Constants.OSLANGUAGE_EXTENSIONINFO.getValueFromOSExtInfo(it.OSLanguage, "GROUPEXTENSIONNAME")
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.name)
                groupName = remoteCommands.getExtensionInfo(it.getOSLanguage(), epoGroupName, groupExtName)
                m_aasdk.Log.Trace("remote commands output is " + groupName)

                if(!groupName) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, "No groups in ePo ${groupName}")
                }
                m_aasdk.Log.Info("GroupName inside McAfeeAgentInstallOrUpgradeOnPrem() is ${groupName}")
            }
        }

        ArrayList<Machine> firstTimeDeployments = new ArrayList<Machine>()
        ArrayList<Machine> normalMachinesToDeploy = new ArrayList<Machine>()
        EPORemoteCommands remoteCommands


        boolean deploymentSucceeded = true
        def list_MA_names = ["MA", "MSA" , "CWP_Agent" , "MA_orbit"]

        if(list_MA_names.contains(appLayerItem.name)) {
            m_aasdk.Log.Info("Entering special ${appLayerItem.name} block for Agent deployment...")
            machinesToDeploy.each {oneMachine ->
                if(m_aasdk.getConfig().getPodType() == Constants.POD_TYPE.MVISION_EPO_AWS) {
                    //remoteCommands = new EPORemoteCommands(m_aasdk, appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)
                    Integer tenantId = m_aasdk.getConfig().getTenantIdByMachine(oneMachine.getName())
                    remoteCommands = new EPORemoteCommands(m_aasdk, false, m_aasdk.getConfig().getMVisionTenantUserName(tenantId), m_aasdk.getConfig().getMVisionTenantPassword(tenantId), appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)
                } else {
                    remoteCommands = new EPORemoteCommands(m_aasdk, appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)
                }
                m_aasdk.Log.Debug("Checking machine ${oneMachine.getName()}")
                m_aasdk.Log.Info("artifact id here is ${appLayerItem.artifactId}")
                String epoMAVersion
                if((appLayerItem.attrs.contains("MAC")) || (appLayerItem.attrs.contains("LINUX")) || (appLayerItem.attrs.contains("MLOS") || appLayerItem.attrs.contains("SLOS"))) {
                    epoMAVersion = remoteCommands.GetProductVersionByCode(oneMachine.getName(), "EPOAGENT3000")
                } else {
                    epoMAVersion = remoteCommands.GetProductVersionByCode(oneMachine.getName(), appLayerItem.artifactId)
                }
                if(epoMAVersion) {
                    m_aasdk.Log.Debug("${epoMAVersion} ${appLayerItem.name} already exists in the endpoint ${oneMachine.name}, installing the normal way")
                    normalMachinesToDeploy.add(oneMachine)
                } else {
                    m_aasdk.Log.Debug("Will deploy ${appLayerItem.name} version ${appLayerItem.version} to ${oneMachine.getName()}")
                    // populate the lists with the different machine types
                    // hostname list to check the system tree but us IP's to add the machines
                    firstTimeDeployments.add(oneMachine)
                }
            }
        } else {
            m_aasdk.Log.Info("Nothing to see here... it's a normal deployment.")
            normalMachinesToDeploy = machinesToDeploy
        }

        if(list_MA_names.contains(appLayerItem.name)) {
            m_aasdk.Log.Info("Actually Deploy ${appLayerItem.name} now.  We'll deploy to ${firstTimeDeployments.collect{ it.getName() }}")
            deploymentSucceeded &= deployMcAfeeAgentToEndpointsOnPrem(remoteCommands, firstTimeDeployments, appLayerItem, groupName, appLayer)
            if(!deploymentSucceeded) {
                m_aasdk.Log.Error("We could not deploy ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.path} to all machines that requested it. Boo!")
                return false
            }
        }

        // get the machines to deploy to, we need the ePO system id to create the product deployment
        if(normalMachinesToDeploy.size() == 0) {
            m_aasdk.Log.Info("Every machine that asked for ${appLayerItem.name} ${appLayerItem.version} ${appLayerItem.path} should have it.  Yay!")
            return true
        }
        normalMachinesToDeploy.each {
            if(m_aasdk.getConfig().getPodType() == Constants.POD_TYPE.MVISION_EPO_AWS) {
                //We need to create the remote command instance based on the tenant, hence this
                Integer tenantId = m_aasdk.getConfig().getTenantIdByMachine(it.getName())
                remoteCommands = new EPORemoteCommands(m_aasdk, false, m_aasdk.getConfig().getMVisionTenantUserName(tenantId), m_aasdk.getConfig().getMVisionTenantPassword(tenantId), appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)
            }
            if(!remoteCommands.waitForSystemInSystemTree(it)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, appLayerItem, normalMachinesToDeploy)
            }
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
        // UnInstall any existing product deployment
        //#TODO: We might want to delete client tasks here and uninstall products

        ArrayList<String> productCodes = new ArrayList<String>()
        productCodes.add(appLayerItem.artifactId)

        ArrayList<String> branches = new ArrayList<String>()
        branches.add(m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(appLayerItem.artifactId, appLayerItem.artifactVersion + "." + appLayerItem.artifactBuildNumber))
       // String branch =  m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(appLayerItem.artifactId, appLayerItem.artifactVersion)
        Map argsToMatch = [:]
        argsToMatch.put("productID", appLayerItem.artifactId)
        argsToMatch.put("productDetectionProductVersion", appLayerItem.artifactVersion)
        String branch = remoteCommands.getMasterRepoKeyFromProductCodeAndParameters(appLayerItem.artifactId, argsToMatch, "packageBranch")
        if(branch == null) {
            m_aasdk.Log.Error("getting branch for ${appLayerItem.artifactId} is ${branch}")
            return false
        }
        String machineNames = normalMachinesToDeploy.collect(){it.name}.join(",")
        m_aasdk.log.Debug("machine names to deploy is ${machineNames}")

        if(!appLayer.productInstallOrUpgrade(appLayerItem.artifactId, branch, machineNames, deploymentTaskName, true, deployPackageActions)){
            m_aasdk.Log.Error("deploying products ${appLayerItem.artifactId} to ${machineNames} failed")
            return false //#TODO : Handle deletion of client tasks instead of returning failure
        }else{
            m_aasdk.Log.Info("deploying products ${appLayerItem.artifactId} to ${machineNames} passed")
        }

        m_aasdk.Log.Info("Sleeping 10 seconds before waking machines...")
        Thread.sleep(Constants.secondsToMilliseonds(10))

        // Wake all systems... at once.
        remoteCommands.WakeUpAgent(normalMachinesToDeploy.collect{ it.getName() }.join(","), 3)

        if (appLayerItem.skipVerification) {
            // One last wakeup... then we're out.
            m_aasdk.Log.Info("We were asked to skip package verification, so we will.")
            return true
        }

        ArrayList<Machine> failedDeployments = waitForAppLayerItemOnEndpoints(remoteCommands, normalMachinesToDeploy, appLayerItem, timeout)

        if(failedDeployments.size() > 0) {
            m_aasdk.Log.Error("Unable to deploy ${appLayerItem.name} to all requested systems")
            failedDeployments.each {
                failedMachines.add(it.getName())
                m_aasdk.Log.Error(it.getName())
            }
            return false
        }

        m_aasdk.Log.Info("Deployed ${appLayerItem.name} to all requested systems")
        return deploymentSucceeded
    }

    private boolean deployMcAfeeAgentToEndpointsOnPrem(EPORemoteCommands remoteCommands, ArrayList<Machine> targetMachines, AppLayerItem appLayerItem, String groupName, AppLayer appLayer) {

        //Find 64bit Linux Machines
        ArrayList<Machine> linux64Bit = targetMachines.findAll{ it.getOSBitness() == Constants.BITNESS.X64 && it.getOSType() == Constants.OSTYPE.LINUX}
        m_aasdk.Log.Info("Found the following 64-bit linux machines: ${linux64Bit.collect {it.getName()}}")
        boolean prepareLinuxForMA = installGlibC(linux64Bit)
        if(!prepareLinuxForMA) {
            m_aasdk.Log.Error("There was an error installing glibc to one of the Linux machines.")
        }
        if(!fwConfigure(targetMachines)){
            m_aasdk.Log.Error("There was an error configuring ${appLayerItem.name} firewall rules.")
        }

        // add machines
        m_aasdk.Log.Info("Adding machines ${targetMachines.collect {it.getName()}}")
        m_aasdk.Log.Info("starting regular ${appLayerItem.name} install on ${targetMachines.name.join(",")}")

        if(!deployMcAfeeAgent(targetMachines, remoteCommands, appLayerItem, this, groupName,appLayer)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MADEPLOY, appLayerItem, failedMachines)
        }

        // wait for all machines to arrive in system tree and MA to report as installed so that
        // we don't continue until MA has sent properties back
        ArrayList<Machine> failedDeployments = waitForAppLayerItemOnEndpoints(remoteCommands, targetMachines, appLayerItem)
        if(failedDeployments.size() > 0) {
            m_aasdk.Log.Error("Unable to add all of the systems")
            failedDeployments.each {
                addFailedMachine(it)
                m_aasdk.Log.Error(it.getName())
            }
            return false
        } else {
            m_aasdk.Log.Info("Added all systems to ePO")
            // make sure that we get the policy
            targetMachines.each {
                it.cmdAgentCheckPolicies()
                it.cmdAgentEnforcePolicies()
            }
        }

        return true
    }

    public static boolean deployMcAfeeAgent(ArrayList<Machine>smartInstallerClients, EPORemoteCommands remoteCommands, AppLayerItem appLayerItem, Deployer deployer, String groupName, AppLayer appLayer){
        boolean overAllResult = true
        Object myLock = new Object()
        ArrayList<Thread> machineThreads = new ArrayList<Thread>()
        String timingName

        if(m_aasdk.getConfig().getPodType() == Constants.POD_TYPE.MVISION_EPO_AWS){
            if(appLayerItem.name == "MA"  || appLayerItem.name == "MA_orbit"|| appLayerItem.name == "CWP_Agent") {
                m_aasdk.Log.Info("starting ${appLayerItem.name} deployment")
                return appLayer.deployMAOnCloud(appLayerItem)
            }
        }
        else {
            String productName = "MA"
            String productVersion = "unknown"
            String packageName = "EPOAGENT3000"
            String packageVersion = "unknown"
            try {
                productName = appLayerItem.name
                productVersion = appLayerItem.version
                packageName = appLayerItem.artifactId
                packageVersion = appLayerItem.artifactVersion
            } catch(Exception ex) {
                m_aasdk.Log.Warn("EPOAGENT3000 | deployMcAfeeAgentToEndpointsOnPrem : Exception occured while pulling data from AppLayerItem object.")
                m_aasdk.Log.Warn(ex.toString())
            }
            Map dataToSend = [:]
            dataToSend.put("productName", productName)
            dataToSend.put("productVersion", productVersion)
            dataToSend.put("packageName", packageName)
            dataToSend.put("packageVersion", packageVersion)

            Object arrayLocker = new Object()

            ArrayList<Tuple> asyncMachineResult = new ArrayList<Tuple>()
            ConcurrentHashMap<String, Instant> deployPushTimes = new ConcurrentHashMap<String, Instant>()
            smartInstallerClients.each {oneClient ->
                Thread eachMachine = Thread.start(oneClient.name, {
                    try {
                        m_aasdk.Log.Info("starting ${appLayerItem.name} install using FramePkg in ${oneClient.name}")
                        timingName = "MA Install ${appLayerItem.name} ${oneClient.machineInfo.masterVM} ${oneClient.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                        deployPushTimes.putIfAbsent(oneClient.name, Instant.now())
                        String MAInstallerDownload = m_aasdk.Config.getAutomationDir() + "\\" + oneClient.name
                        m_aasdk.Log.Info("Creating MA installer directory: ${MAInstallerDownload}")
                        boolean dirExist = new File(MAInstallerDownload).mkdir()
                        int retryValue = 1
                        while(!dirExist && retryValue <= 5) {
                            m_aasdk.Log.Warn("Retry ${retryValue.toString()} - Creating MA installer directory: ${MAInstallerDownload} failed")
                            dirExist = new File(MAInstallerDownload).mkdir()
                            retryValue = retryValue + 1
                        }
                        m_aasdk.Log.StartTiming(timingName)
                        AResult theAsyncReturn = deployMcafeeAgentCloud(oneClient, MAInstallerDownload, groupName, appLayerItem.artifactId.toString(), appLayerItem.version.toString(), remoteCommands, appLayer)
                        m_aasdk.Log.StopTiming(timingName)
                        if(theAsyncReturn == null) {
                            m_aasdk.Log.Debug("deployMcafeeAgentCloud returned ${theAsyncReturn}")
                            m_aasdk.Splunk.sendMADataSingleMachine(dataToSend, oneClient, "fail", "deployMcafeeAgentCloud returned null", Duration.between(deployPushTimes.get(oneClient.name), Instant.now()).getSeconds().toInteger())
                            deployer.addFailedMachine(oneClient)
                            m_aasdk.getConfig().addMachineActivity("MA Deploy",timingName, false, oneClient.machineInfo, appLayerItem)
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.MADEPLOY, appLayerItem, oneClient.name)
                        } else {
                            synchronized(arrayLocker) {
                                asyncMachineResult.add(new Tuple(oneClient, theAsyncReturn))
                            }
                        }
                    }
                    catch(Exception ex) {
                        m_aasdk.Log.Error("deployMcAfeeAgent(): Exception ${ex.message}")
                        synchronized(myLock) {
                            overAllResult = false
                        }
                        m_aasdk.Log.Warn("deployMcAfeeAgent | Failed for machine: ${oneClient.name}")
                    }
                    finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                machineThreads.add(eachMachine)
            }
            m_aasdk.Log.Info("deployMcAfeeAgent | Waiting for threads.")
            machineThreads.each {
                it.join()
            }

            //Waits for MA installer to finish and validates systems shows up in respective BPS tenant logins
            asyncMachineResult.each {
                Machine theMachine = (Machine) it.get(0)
                AResult initialResult = (AResult) it.get(1)

                m_aasdk.Log.Info("Waiting for machine ${theMachine.getName()} to finish PID ${initialResult.getPID()}")
                AResult installOutcome = theMachine.waitForExecuteAsync(initialResult.getPID(), initialResult.getStartTime(), 600)
                m_aasdk.Log.Debug(installOutcome)
                m_aasdk.Log.Info("Finished executing ${appLayerItem.name} installer on ${theMachine.getName()}")
                m_aasdk.Log.Info("resetting hostname")
                AResult res = theMachine.execute("sudo hostnamectl set-hostname ${theMachine.getName()}", 20)
                m_aasdk.Log.Info("EC:${res.getExitCode()}")
                int durationSec = -1
                if(null != deployPushTimes.get(theMachine.name)) {
                    durationSec = Duration.between(deployPushTimes.get(theMachine.name), Instant.now()).getSeconds().toInteger()
                }
                if(installOutcome.ResultType != Constants.RESULT_TYPE.SUCCESS || installOutcome.exitCode != 0) {
                    m_aasdk.Log.Error("Result: ${installOutcome}, exit code: ${installOutcome.exitCode}")
                    overAllResult &= false
                    deployer.failedMachines.add(theMachine.getName())
                    m_aasdk.Splunk.sendMADataSingleMachine(dataToSend, theMachine, "fail", "MA Smart Installer failed.", durationSec)
                    m_aasdk.getConfig().addMachineActivity("MA Deploy",timingName, false, theMachine.machineInfo, appLayerItem)
                } else {
                    overAllResult &= true
                    m_aasdk.Splunk.sendMADataSingleMachine(dataToSend, theMachine, "success", "MA Smart Installer succeeded.", durationSec)
                    m_aasdk.getConfig().addMachineActivity("MA Deploy",timingName, true, theMachine.machineInfo, appLayerItem)
                }
            }
        }
        return overAllResult
    }

    private static String getAgentDeploymentURL(String groupName, String productCode,String version, EPORemoteCommands remoteCommands) {

        Integer groupId
        Integer getGroupIdRetries = 3
        while(getGroupIdRetries > 0){
            try{
                groupId = remoteCommands.getGroupId(groupName)
                if(groupId >= 0){
                    break
                }

            } catch(Exception e) {
                m_aasdk.Log.Debug("Retry the getGroupId for ${groupName} ")
                if(getGroupIdRetries == 1) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, "getGroupId", remoteCommands.hostname)
                }
            }
            getGroupIdRetries = getGroupIdRetries - 1
        }

        // Generate the path for MA deployment
        String agentPackagePath = "${m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(productCode, version)}/${productCode}/Install/0409"
        m_aasdk.Log.Debug("agent path" + agentPackagePath)

        Map args = [:]

        args.put("RemoteCommand", "ComputerMgmt.createAgentDeploymentUrlCmd")
        args.put("deployPath", agentPackagePath)
        args.put("groupId", groupId)
        args.put("urlName", productCode + version + groupName)
        args.put("agentVersionNumber", "")
        args.put("agentHotFix", "")

        // get the raw agent deployment URL for the group we found above.
        AResult result = remoteCommands.Run(args)
        if (result.ResultType != Constants.RESULT_TYPE.SUCCESS || result.stdOut.contains("Error")) {
            m_aasdk.Log.Error("Error attempting to create agent deployment URL; remote command returned: " + result)
            return null
        }
        String resultText = result.result
        if(resultText.startsWith("OK:")) {
            resultText = resultText.replaceFirst("OK:", "").trim()
        }

        return resultText
    }

    private static AResult deployMcafeeAgentCloud(Machine client, String MAInstallerPath, String groupName, String productCode,String version, EPORemoteCommands remoteCommands, AppLayer appLayer) {

        String agentDeploymentUrl = null
        AResult theAsyncReturn = null
        String exeName =null
        String destDir = client.getUserDirForClients()

        // MA Smart Installer for MAC machines starts shipping with a shell script from version 5.7.4 onwards
        String versionForMacShellScript = "5.7.4.0.0"
        if(client.OSType == Constants.OSTYPE.MAC){
            if(m_aasdk.Helper.compareVersion(version, versionForMacShellScript) >= 1) {
                exeName = "McAfeeSmartInstall.sh"
            } else {
                exeName = "McAfeeSmartInstall.app.zip"
            }
            m_aasdk.Log.Info("user directory returned for mac is ${destDir}")
        } else if(client.OSType == Constants.OSTYPE.LINUX){
            exeName = "McAfeeSmartInstall.sh"
            m_aasdk.Log.Info("user directory returned for linux is ${destDir}")
        } else {
            exeName = "FramePkg.exe"
            m_aasdk.Log.Info("user directory returned for windows is ${destDir}")
        }
        if(client.OSType != Constants.OSTYPE.WINDOWS){
            agentDeploymentUrl = getAgentDeploymentURL(groupName, productCode, version, remoteCommands)
            if(!agentDeploymentUrl) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.EPO_REMOTE_COMMAND, "getAgentDeploymentURL", remoteCommands.hostname)
            } else {
                m_aasdk.Log.Debug("agent deployment URL for client ${groupName}  is ${agentDeploymentUrl}")
            }

            String domainOfTargetMachine = client.getDomain().toLowerCase()
            if(agentDeploymentUrl.toLowerCase().contains(domainOfTargetMachine)) {
                m_aasdk.Log.Trace("We are downloading from something the CTRL won't be able to talk to. Changing URL")
                agentDeploymentUrl = new URIBuilder(agentDeploymentUrl).setHost(remoteCommands.hostInfo.host).build().toString()
                m_aasdk.Log.Debug("agent deployment URL changed to ${agentDeploymentUrl}")
            }
        }
        else {
            String branch = m_aasdk.Config.findPackageBranchByProductCodeAndVersionBuild(productCode, version)
            if(branch == null){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, "Coud not get branch for ${productCode}")
            }
            //Copy the FramePkg from epo to clients
            ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
            if(ePOMachines.size() == 0) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.INVALID_CONFIG, "No ePO Machines for deployment.")
            }
            client.overwriteExisting = true
            File MAInstaller = new File(MAInstallerPath + "\\" + exeName)
            m_aasdk.Log.Trace("Waiting for epoDownloaderLock")
            Boolean fileDownloaded = false
            Integer framePkgDownldRetry = 3
            Integer framePkgFindFile = 12
            String framePkgPath = "unknown"

            // Figure out where the FramePkg.exe file is
            while(framePkgDownldRetry > 0) {
                framePkgPath = m_aasdk.Config.getFramePackageLocation(branch)
                if(ePOMachines[0].fileExists("${framePkgPath}\\FramePkg.exe")) {
                    m_aasdk.Log.Debug("${framePkgPath}\\FramePkg.exe file exists (Trellix)")
                    break
                } else {
                    //Try now with the McAfee path to FramePkg.exe
                    framePkgPath = m_aasdk.Config.getFramePackageLocationMcAfee(branch)
                    if(ePOMachines[0].fileExists("${framePkgPath}\\FramePkg.exe")) {
                        m_aasdk.Log.Debug("${framePkgPath}\\FramePkg.exe file exists (McAfee)")
                        break
                    }
                    m_aasdk.Log.Debug("${framePkgPath}\\FramePkg.exe file does not exist. Let's sleep for 10 seconds and check again")
                    framePkgFindFile--
                    Thread.sleep(Constants.secondsToMilliseonds(10))
                }
            }

            while(framePkgDownldRetry > 0) {
                try {
                    synchronized(epoDownloaderLock) {
                        m_aasdk.Log.Trace("epoDownloaderLock was had")
                        fileDownloaded = ePOMachines[0].downloadFile("${framePkgPath}\\FramePkg.exe", MAInstallerPath + "\\" + exeName)
                        if(!fileDownloaded) {
                            m_aasdk.Log.Warn("FramePkgdownload failed with path ${framePkgPath}! Retry ${framePkgDownldRetry - 1} more times.")
                        }
                    }
                }
                catch(Exception ex) {
                    fileDownloaded = false
                    m_aasdk.Log.Error("FramePkgdownload failed with error ${ex.message}")
                    if(framePkgDownldRetry == 1) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, exeName, destDir)
                    }
                }
                finally {
                    if(fileDownloaded) {
                        framePkgDownldRetry = 0
                    } else {
                        framePkgDownldRetry = framePkgDownldRetry - 1
                    }
                }
            }
            m_aasdk.Log.Info("framePkgPath here is ${framePkgPath}")
            if(!client.uploadDirectory(MAInstallerPath, destDir, false)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, exeName,destDir )
            }
            String clientMAInstallerPath = destDir + "\\" + exeName + " /INSTALL=AGENT /SILENT "
            m_aasdk.Log.Info("executing MA installer ${clientMAInstallerPath} in ${client} asynchronously")
            synchronized(epoDownloaderLock) {
                theAsyncReturn = client.executeAsync(clientMAInstallerPath, 600, true)
                client.waitForExecuteAsync(theAsyncReturn, 600, false)  //This forces clients to install at different times.
                // theAsyncReturn is intended to stay with the original executeAsync result so the wait, later, will pass too.
            }
            return theAsyncReturn
        }

        if((client.OSType == Constants.OSTYPE.MAC) ||   (client.OSType == Constants.OSTYPE.LINUX)) {
            String url = agentDeploymentUrl.replace("agentPackage.get", "agentPackageDownload/McAfeeSmartInstall.download")
            File MAInstaller = new File(MAInstallerPath + "\\" + exeName)
            Boolean retry = true
            Integer attempts = 0
            Integer maxAttempts = 3
            while(retry && attempts < maxAttempts ) {
                synchronized(epoDownloaderLock) {
                    //make sure mac/linux epo downloads don't collide with themselves or any others

                    try {
                        HTTPBuilder http = new HTTPBuilder(url)
                        http.ignoreSSLIssues()

                        http.get(uri: url, contentType: BINARY) {
                            resp, inputStream ->
                                FileUtils.copyInputStreamToFile(inputStream, MAInstaller)
                        }
                        retry = false
                    }
                    catch(Exception e) {
                        m_aasdk.Log.Debug("deployMcafeeAgentCloud() Exception calling http.get")
                        StringWriter sw = new StringWriter()
                        e.printStackTrace(new PrintWriter(sw))
                        m_aasdk.Log.Debug(sw)
                        e.printStackTrace()
                        if(attempts == maxAttempts) {
                            retry = false
                            m_aasdk.Log.FATAL(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, MAInstaller, "deployMcafeeAgentCloud() Exception calling http.get, Maximum retries Failed")
                        } else {
                            m_aasdk.Log.Info("deployMcafeeAgentCloud() Retrying http.get")
                            attempts++
                        }
                    }

                }
            }
            client.overwriteExisting = true
            if(!client.uploadDirectory(MAInstallerPath, destDir)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, exeName, destDir)
            }
        }

        /*
            Create a shell script to install MA on MAC machines for versions below MA 5.7.4
            For MA versions between 5.6.6 and 5.7.4, an xml parameter called coninfo.xml is required for install
         */
        if(client.OSType == Constants.OSTYPE.MAC && m_aasdk.Helper.compareVersion(version, versionForMacShellScript) < 1){
            m_aasdk.Log.Info("starting ma mac deployment for client ${client.name}")
            AResult res = client.execute("unzip -o ${destDir}/${exeName} -d ${destDir}", 600, false)
            if(res.ResultType !=  Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("unzipping the directory didn't work")
            }

            String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).password

            String errorCheck = "\nret=\$?\n" +
                    " if [ \$ret -ne 0 ]; then\n" +
                    "    echo \"Command \$1 failed with \$ret\"\n" +
                    "    exit -1\n" +
                    " fi"
            // if MA version > 5.6.5, run McAfeeSmartInstall command with parameter coninfo.xml
            String maVersionCheck = "5.6.6.0.0"
            String macInstallerCommand = "sudo echo ${password} | sudo ${destDir}/McAfeeSmartInstall.app/Contents/MacOS/McAfeeSmartInstall"
            if(m_aasdk.Helper.compareVersion(version, maVersionCheck) >= 1){
                macInstallerCommand += " -c ${destDir}/coninfo.xml"
            }
            String macFile = m_aasdk.Config.getAutomationDir() + "/macMAInstaller.sh"
            File macInstaller =  new File(macFile)
            if(macInstaller.exists()){
                macInstaller.delete()
            }
            macInstaller.write("\nsudo chmod +x ${destDir}/McAfeeSmartInstall.app/Contents/MacOS/McAfeeSmartInstall")
            macInstaller.append(errorCheck)
            macInstaller.append("\n${macInstallerCommand}")
            macInstaller.append(errorCheck)

            client.overwriteExisting = true
            if(!client.uploadFile(m_aasdk.Config.getAutomationDir(),destDir,"macMAInstaller.sh", 3, 10)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "macMAInstaller.sh" , destDir)
            }
            exeName =  "macMAInstaller.sh"
        }

        if((client.OSType == Constants.OSTYPE.LINUX) || (client.OSType == Constants.OSTYPE.MAC)){
            AResult res = client.execute("chmod +x ${destDir}/${exeName}", 600, false)
            if(res.ResultType !=  Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("changing the permission didn't work")
            }

            synchronized(epoDownloaderLock) {
                theAsyncReturn = client.executeAsync("bash -c \"${destDir}/${exeName}", 600, true)
                client.waitForExecuteAsync(theAsyncReturn, 600, false)  //This forces clients to install at different times.
                // theAsyncReturn is intended to stay with the original executeAsync result so the wait, later, will pass too.
            }
            return theAsyncReturn

        }
        return null

    }

    private static boolean installGlibC(ArrayList<Machine> linux64Bit){
        ArrayList<Machine> targetMachines = linux64Bit
        boolean result = true
        targetMachines.each{ oneMachine ->
            m_aasdk.Log.Info("Installing glibc to a 64 bit Linux machine: ${oneMachine.getName()}")

            ArrayList<String> installCommands = new ArrayList<String>()
            boolean proxyWasSetup = oneMachine.setupProxies()
            m_aasdk.Log.Debug("proxyWasSetup = ${proxyWasSetup}")

            switch(oneMachine.getOSVersion()) {
                case Constants.OSVERSION.CENTOS6X:
                case Constants.OSVERSION.ORL7UEK5:
                case Constants.OSVERSION.ORL7X:
                case Constants.OSVERSION.ORL8X:
                case Constants.OSVERSION.ORL9X:
                case Constants.OSVERSION.CENTOS7X:
                case Constants.OSVERSION.MLOS2X:
                case Constants.OSVERSION.MLOS32:
                case Constants.OSVERSION.MLOS3X:
                case Constants.OSVERSION.CENTOS8X:
                case Constants.OSVERSION.FEDW3X:
                case Constants.OSVERSION.FEDS3X:
                case Constants.OSVERSION.AMZ2017:
                case Constants.OSVERSION.AMZ2018:
                case Constants.OSVERSION.ORL6X:
                case Constants.OSVERSION.AMZ202X:
                case Constants.OSVERSION.ORL10X:
                    //installCommands.add("yum update")
                    installCommands.add("yum install glibc")
                    break
                case Constants.OSVERSION.UBUNTU1404:
                case Constants.OSVERSION.UBUNTU1604:
                case Constants.OSVERSION.UBUNTU1704:
                case Constants.OSVERSION.UBUNTU1610:
                case Constants.OSVERSION.UBUNTU1804DSK:
                case Constants.OSVERSION.UBUNTU1910DSK:
                case Constants.OSVERSION.UBUNTU2004DSK:
                case Constants.OSVERSION.UBUNTU2010DSK:
                case Constants.OSVERSION.UBUNTU2104:
                case Constants.OSVERSION.UBUNTU2110:
                case Constants.OSVERSION.MINT18X:
                case Constants.OSVERSION.MINT20X:
                case Constants.OSVERSION.DEBIAN9X:
                case Constants.OSVERSION.DEBIAN10X:
                case Constants.OSVERSION.UBUNTU2204DSK:
                case Constants.OSVERSION.DEBIAN11X:
                case Constants.OSVERSION.KALIX:
                case Constants.OSVERSION.FBSD13X:
                case Constants.OSVERSION.MINT21X:
                case Constants.OSVERSION.DEBIAN12X:
                case Constants.OSVERSION.UBUNTU2304DSK:
                case Constants.OSVERSION.UBUNTU2310DSK:
                case Constants.OSVERSION.UBUNTU2304:
                case Constants.OSVERSION.UBUNTU2310:
                case Constants.OSVERSION.UBUNTU2404DSK:
                case Constants.OSVERSION.UBUNTU2504DSK:
                case Constants.OSVERSION.UBUNTU2510DSK:
                case Constants.OSVERSION.DEBIAN13X:
                case Constants.OSVERSION.UBUNTU2604:
                case Constants.OSVERSION.FBSD10X:
                case Constants.OSVERSION.FBSD11X:
                case Constants.OSVERSION.FBSD12X:
                case Constants.OSVERSION.FBSD14X:

                    installCommands.add("apt-get install libc6")
                    break
                case Constants.OSVERSION.SUSE11SP4:
                case Constants.OSVERSION.SUSE12SP3:
                case Constants.OSVERSION.SUSE12SPX:
                case Constants.OSVERSION.SUSE15SPX:
                case Constants.OSVERSION.SUSE16SPX:
                case Constants.OSVERSION.OPSUSE15X:
                case Constants.OSVERSION.OPSUSE16X:
                    installCommands.add("pkill packagekit")
                    installCommands.add("zypper -n install glibc")
                    break
                default:
                    m_aasdk.Log.Info("No glibc installation performed for ${oneMachine.getName()}")
                    break
            }
            installCommands.each {
                AResult installResult = oneMachine.execute(it.toString(),100)
                if(Constants.RESULT_TYPE.SUCCESS != installResult.ResultType) {
                    m_aasdk.Log.Error("Unable to: ${it.toString()}")
                    result = false
                }
            }

        }
        return result
    }

    boolean fwConfigure(ArrayList<Machine> targetMachines){
        m_aasdk.Log.Debug("${this.getClass().getSimpleName()} doConfigure()")

        boolean overallSuccess = true
        ArrayList<Thread> machineThreads = new ArrayList<Thread>()
        Object myLock = new Object()

        targetMachines = targetMachines.findAll {it -> Constants.OSTYPE.LINUX == it.getOSType() }
        targetMachines.each {oneMachine ->
            Thread eachMachine = Thread.start {
                try {
                    // Executing the script setup-cda-firewall.sh to setup firewall rules
                    String fullSourcePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "scripts", "DomainJoin")
                    String userDirPath = oneMachine.getUserDirForClients()
                    if(oneMachine.uploadFile(fullSourcePath, userDirPath, "setup-cda-firewall.sh", 3, 10)) {
                        String filePath = "${userDirPath}" + "/setup-cda-firewall.sh"
                        AResult oneRes = oneMachine.execute("chmod +x ${filePath}", 100)
                        m_aasdk.Log.Trace("Changing File permission for setup-cda-firewall.sh: ${oneRes}")

                        AResult twoRes = oneMachine.execute("sudo bash ${filePath}", 600)
                        m_aasdk.Log.Trace("setup-cda-firewall.sh Script O/p: ${twoRes}")
                    } else {
                        m_aasdk.Log.Debug("Unable to upload file setup-cda-firewall.sh to ${oneMachine.getName()}")
                    }

                    //open port 8081 for CentOS6 machines
                    ArrayList<String> commands = new ArrayList<String>()
                    if(oneMachine.getOSVersion().toString().toUpperCase().startsWith("SUSE")) {
                        commands += "bash -c \"iptables --list\""
                    } else if(oneMachine.getOSVersion().toString().toUpperCase().startsWith("UBU")) {
                        commands += "bash -c \"ufw status verbose\""
                    } else if(oneMachine.getOSVersion() in [Constants.OSVERSION.CENTOS7X,
                                                            Constants.OSVERSION.CENTOS8X,
                                                            Constants.OSVERSION.MLOS32,
                                                            Constants.OSVERSION.MLOS3X,
                                                            Constants.OSVERSION.ORL7UEK5,
                                                            Constants.OSVERSION.ORL7X,
                                                            Constants.OSVERSION.ORL8X,
                                                            Constants.OSVERSION.ORL9X,
                                                            Constants.OSVERSION.REDHAT7X,
                                                            Constants.OSVERSION.REDHAT8X,
                                                            Constants.OSVERSION.REDHAT9X,
                                                            Constants.OSVERSION.ROCKY8X,
                                                            Constants.OSVERSION.ROCKY9X,
                                                            Constants.OSVERSION.ALMA8X,
                                                            Constants.OSVERSION.ALMA9X,
                                                            Constants.OSVERSION.FEDS3X,
                                                            Constants.OSVERSION.FEDW3X,
                                                            Constants.OSVERSION.AMZ2017,
                                                            Constants.OSVERSION.AMZ2018,
                                                            Constants.OSVERSION.AMZ202X,
                                                            Constants.OSVERSION.REDHAT10X,
                                                            Constants.OSVERSION.ALMA10X,
                                                            Constants.OSVERSION.ROCKY10X,
                                                            Constants.OSVERSION.ORL10X]) {
                        commands += "bash -c \"firewall-cmd --list-all\""
                    } else if(Constants.OSVERSION.CENTOS6X == oneMachine.getOSVersion() || Constants.OSVERSION.MLOS2X == oneMachine.getOSVersion() || Constants.OSVERSION.ORL6X == oneMachine.getOSVersion()) {
                        commands += "bash -c \"iptables --list\""
                    }

                    commands.each {cmd ->
                        m_aasdk.Log.Trace("Executing: ${cmd}")
                        AResult res = oneMachine.execute(cmd, 5)
                        m_aasdk.Log.Trace("res:${res}")
                    }
                }
                catch(Exception ex) {
                    m_aasdk.Log.Error("fwConfigure(): Exception ${ex.message}")
                    synchronized(myLock) {
                        overallSuccess = false
                    }
                    m_aasdk.Log.Warn("fwConfigure | Firewall Rules setup failed for machine: " + oneMachine.getName())
                }
                finally {
                    synchronized(myLock) {
                        addMachineStatus(oneMachine,overallSuccess)
                    }
                    m_aasdk.Log.syncLog()
                }
            }
            machineThreads.add(eachMachine)
        }
        m_aasdk.Log.Info("fwConfigure | Waiting for threads.")
        machineThreads.each {
            it.join()
        }


        ArrayList<String> failedMachines = super.getMachinesWithStatus(false)
        if(failedMachines.size() > 0){
            m_aasdk.Log.Warn("fwConfigure | Firewall Rules setup failed for machines: " + failedMachines.join(','))
            return false
        }
        else {
            m_aasdk.Log.Info("fwConfigure | Firewall Rules setup Complete")
            return true
        }
    }

}