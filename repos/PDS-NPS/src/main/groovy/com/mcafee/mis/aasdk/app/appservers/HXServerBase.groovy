//file:noinspection GrMethodMayBeStatic
package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.apache.commons.io.FileUtils

import static com.mcafee.mis.aasdk.common.http.ContentType.*

//HXServer is going to be legacy once we have Prod, Dev, and Beta variants available.
//HXServerBase is now the underlying class of all HXServer variants.  For for HXServer Production code, see HXServerProd
class HXServerBase extends FEServerBase {
    HXServerBase(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
    }

    //Identify server description and port
    @SuppressWarnings(['GrUnnecessaryPublicModifier', 'unused'])
    public static String getServerDescription() {
        return "HX Server Base"
    }

    @SuppressWarnings(['GrUnnecessaryPublicModifier', 'unused'])
    public static int getServerPort() {
        return 3000
    }

    //IDentify that we are an HXServer.
    protected Constants.ROLE_TYPE getServerRole() { return Constants.ROLE_TYPE.HXSERVER }

    //FutureBill:  Remove this override after changing the name "HXLicense" in compound licenses to "ActivationCode"
    protected String getActivationCode(Map<String, Object> compoundKey) {
        if (compoundKey && compoundKey.containsKey("keys")) {
            for (String keyname in (compoundKey["keys"] as Map).keySet()) {
                Map<String, Object> keyvalue = compoundKey["keys"][keyname] as Map<String, Object>
                if ("key" in keyvalue.keySet()) {
                    if(keyname.toUpperCase() == "HXLICENSE" || keyname.toUpperCase() == "ACTIVATIONCODE") {
                        return keyvalue["key"].toString()
                    }
                }
            }
        } else {
            m_aasdk.Log.Error("Invalid compound key found for FE Server.")
        }
        return null
    }

    //FutureBill:  Remove this entire override when HX Prod compound keys use "ActivationCode" instead of "HXLicense"
    protected boolean verifyCompoundKey(Map compoundKey) {
        if(compoundKey != null) {
            if (compoundKey.containsKey("ID") && compoundKey.containsKey("keys") &&
                    compoundKey["keys"] instanceof Map &&
                    ((compoundKey["keys"] as Map).containsKey("HXLicense") || (compoundKey["keys"] as Map).containsKey("ActivationCode")) &&
                    (compoundKey["keys"] as Map).containsKey("LK2-RESTRICTED_CMDS")) {
                m_aasdk.Log.Info("verifyCompoundKey: HXServer Compound Key Verified")
                return true
            } else {
                m_aasdk.Log.Error("verifyCompoundKey: HXServer Compound key missing critical fields!")
            }
        } else {
            m_aasdk.Log.Error("verifyCompoundKey: HXServer Compound key is null!")
        }
        return false
    }

    //You may need to override to control agent acquisition.  In practice, everybody can ask for agents...
    @SuppressWarnings('GrMethodMayBeStatic')
    protected ArrayList<String> getFenetAgentCommands( boolean getLatestAgents = true, boolean autoUpdateAgents=true) {
        ArrayList<String> fenetCommands = new ArrayList<>()
        //fenetCommands.add("fenet metadata refresh") //Moved to FEServerBase to generally update metadata across xServers

        if (getLatestAgents) {
            fenetCommands.add("fenet hx-agent image check")
            fenetCommands.add("fenet hx-agent image fetch latest")
            fenetCommands.add("fenet hx-agent image apply latest")
        }

        if (autoUpdateAgents)
            fenetCommands.add("fenet hx-agent autoupdate enable")

        return fenetCommands
    }

    protected boolean setUpFENet(Machine machine, String dtiServer=null, String dtiMilServer=null) {
        boolean ret = super.setUpFENet(machine, dtiServer, dtiMilServer)
        if (ret) {
            ArrayList<String> fenetCommands = getFenetAgentCommands(true, true)
            if(fenetCommands) {
                //Everything we want to send is cli
                if(fenetCommands.size() > 0) {
                    fenetCommands.add("write memory")
                    ret = (ExecuteCLIAsync(machine, fenetCommands) != null)
                } else {
                    m_aasdk.Log.Info("HXServer variant does not request agents from DTI")
                }
            } else {
                m_aasdk.Log.Error("Could not retrieve fenet commands to update agents!  HXAgents will not be available from DTI.")
            }
        }
        return ret
    }

    @SuppressWarnings('unused')
    protected void waitForPostConfigReady(Machine oneMachine) {
        // For HX Server 5.3.2 and higher, the system will spend a solid 15 minutes
        // organizing itself before we can do anything useful.
        int HX_POSTCONFIG_WAIT_MINUTES = 15
        m_aasdk.Log.Info("Waiting for ${HX_POSTCONFIG_WAIT_MINUTES} minutes for HXServer to stabilize")
        Thread.sleep(Constants.minutesToMilliseconds(HX_POSTCONFIG_WAIT_MINUTES))
    }

    @SuppressWarnings('unused')
    protected void waitForPolicyReady(Machine oneMachine) {
        // wait for fenet activities to complete, like metadata and agent updates.
        int HX_PREPOLICY_WAIT_MINUTES = 15
        m_aasdk.Log.Info("Waiting for ${HX_PREPOLICY_WAIT_MINUTES} minutes for HXServer to manage fenet content and agents")
        Thread.sleep(Constants.minutesToMilliseconds(HX_PREPOLICY_WAIT_MINUTES))
    }

    protected boolean onPostConfigReady(Machine oneMachine) {
        boolean bSuccess

        String settingsSnapshotLocation = m_aasdk.Config.getUserParamItem("hxServerSettingsSnapshotLocation")
        if (settingsSnapshotLocation) {
            m_aasdk.Log.Info("HX Server - Starting restore from hxServerSettingsSnapshotLocation ${settingsSnapshotLocation}...")

            //Decode the name of the progenitor machine from the backup, if we can.
            // The progenitor is the source of the settings snapshot and may be affected by a restore to another machine while it's still around.
            // We want the progenitor name so we can try to find it in CDA and ensure it reclaims its hostname after a settings restore.
            String progenitorFqdn = null
            File srcFile = new File(settingsSnapshotLocation)
            String ssFileName = srcFile.getName()
            m_aasdk.Log.Info("HXServerBase.doConfigure setting snapshot source file name ${ssFileName}")
            // settings snapshot files are of the form:  (Optional Prefix)-HX-(Full or Config)-(v.v.v)-XYZHXSERVER-(yyyymmdd)-(hhmmss).febkp
            String childName = oneMachine.getName().toLowerCase()
            if (ssFileName.endsWith(".febkp") && childName.length()>3) {
                String[] fnParts = ssFileName.toLowerCase().split("-")
                if(fnParts.length >= 3) {
                    for(int i = 1; i <= fnParts.length; i++) {
                        String progenitorInfo = fnParts[fnParts.length - i]
                        if (progenitorInfo.length()==childName.length() && progenitorInfo.endsWith(childName.substring(3))) {
                            if (!progenitorInfo.contains(childName)) { //Make sure progenitor doesn't match this machine's name (pod number reuse is possible)
                                progenitorFqdn = progenitorInfo
                            }
                            break
                        }
                    }
                }
            }

            //Get the IP of the progenitor machine, if it exists in new HX Server machine's domain, via DNS query
            //This MUST happen before restoring a backup image, since the progenitor may lose its DNS resolution to the new system
            String progenitorIP = null
            if (progenitorFqdn) {
                progenitorFqdn = progenitorFqdn+"."+oneMachine.getDomain()  //If we have name contention, it will be over this fqdn
                m_aasdk.Log.Info("HX Server server settings progenitor may be at ${progenitorFqdn}")
                try {
                    InetAddress addr = InetAddress.getByName(progenitorFqdn)
                    String ip = addr.getHostAddress()
                    if(m_aasdk.Config.isValidIpv4Address(ip)) {
                        progenitorIP = ip
                        m_aasdk.Log.Info("Found server settings progenitor:  ${progenitorFqdn} -> ${progenitorIP}")
                    } else {
                        m_aasdk.Log.Info("Server settings progenitor does not exist at ${progenitorFqdn}")
                    }
                }
                catch(Exception ignore) {
                    m_aasdk.Log.Info("Server settings progenitor not found at ${progenitorFqdn}")
                }
            }

            //The backup (aka settings snapshot) is assumed to be in CleanLab in a CDA machine with default creds.  If not, restore will fail.
            //Example settingsSnapshotLocation:  \\<IP ADDR>\c$\ServerSettings\CDA123456-HX-Full-5.3.3-XYZHXSERVER-20230627-175702.febkp
            Credential sourceCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
            bSuccess = restoreBackup(m_aasdk, oneMachine, settingsSnapshotLocation, sourceCreds )
            if (bSuccess) {
                m_aasdk.Log.Info("HX Server - successful restore of HXServer settings")
                m_aasdk.Log.Info("Waiting for 30 minutes for system to reboot, backup application, and stabilization")
                Thread.sleep(Constants.minutesToMilliseconds(30))

                //Set the DHCP hostname and system domain to ensure we are registered with DNS correctly
                bSuccess = setServerHostnameAndDomain(oneMachine)
                if(!bSuccess) {
                    m_aasdk.Log.Error("failed to reset hostname and domain after restoring backup")
                }

                //  This nex step is required because running a restore job does persists the hostname
                //  of progenitor on the new (child) machine.  This HX Bug causes the new machine to get its own
                //  DNS name, *as well as the DNS name of its progenitor*.  In this case, the progenitor can lose
                //  its fqdn in DNS, leaving it damaged.  Restore is done without network settings, but HX picks up the hostname none the less.
                //  Note that the progenitor may have already been disposed or may be turned off.  Failure here is not fatal
                if (progenitorFqdn && progenitorIP) {
                    m_aasdk.Log.Info("Settings restore may create a name collision between backup source and this machine.  Forcing DHCP renewal of ${progenitorFqdn}")
                    String[] cmds = ["ip dhcp send-hostname"]
                    String dhcpfixed = null
                    int dhcpfixedretries = 1
                    while (dhcpfixed==null && dhcpfixedretries >= 0) {
                        dhcpfixed=ExecuteCLICommandsByNRA( cmds, null, progenitorIP, m_aasdk)
                        dhcpfixedretries-=1
                        if (dhcpfixed==null && dhcpfixedretries >= 0) {
                            Thread.sleep(Constants.minutesToMilliseconds(1))
                        }
                    }
                    if (dhcpfixed==null) {
                        m_aasdk.Log.Info("Could not reset progenitor hostname and domain after restoring to this machine.  It may be gone, off, or not an HX Server")
                    }
                }
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Unable to restore HXServer ${oneMachine.getName()} from ${settingsSnapshotLocation}")
            }
        } else {
            bSuccess = true
            m_aasdk.Log.Info("HX Server settings snapshot not specified.  Building a raw HX Server")
        }

        if (bSuccess) {
            //make sure the base class does its post config activity steps like setting up fenet or restoring a backup
            bSuccess = super.onPostConfigReady(oneMachine)
            //No need to log errors here, since FEServerBase outputs them for us
        }

        if (bSuccess) {
            waitForPolicyReady(oneMachine)  //we need to wait for fenet activity to complete, here, since HX gets a lot from DTI
            m_aasdk.Log.Info("HX Server - Apply HX Policies...")
            bSuccess = ApplyHXPolicies(oneMachine)
            if(!bSuccess) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "HX Server failed to set up policies.")
            }
        }

        return bSuccess
    }

    protected void waitForPostInstallReady(Machine oneMachine) {
        int HX_REBOOT_WAIT_MINUTES = 6
        m_aasdk.Log.Info("Sleeping ${HX_REBOOT_WAIT_MINUTES} minutes to wait for the install to complete so we can start vmtoolsd on the HX Server")
        Thread.sleep(Constants.minutesToMilliseconds(HX_REBOOT_WAIT_MINUTES))
    }

    //Determine if the server uses prod agents.  This is important when installing agents, since agents need to be
    // matched with their build type.
    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static boolean serverUsesProdAgents(Core aasdk=null) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method
            aasdk = AASDKService.getAASDK()
        }
        Machine hxServerMachine = getServerMachine(Constants.ROLE_TYPE.HXSERVER, aasdk)
        if (hxServerMachine!=null) {
            String[] cmds = ["show images"]
            String imageInfo=ExecuteCLICommandsByNRA(cmds, Constants.ROLE_TYPE.HXSERVER, hxServerMachine.getIPAddress(false), aasdk)
            if ( imageInfo.contains("prod-agent") || !imageInfo.contains("(eng")) {
                // Must be a prod build or a beta(dev-licensed,prod-agent) build:
                // 'prod-agent' in image implies it's a beta build with prod-agents
                // !'(eng' implies a prod build and those always take prod-agents
                aasdk.Log.Info("HXServerBase.serverUsesProdAgents indicates this is a prod-agent build")
                return true
            } else {
                aasdk.Log.Info("HXServerBase.serverUsesProdAgents indicates this is a dev-agent build")
            }
        }
        return false
    }

    //This method is here to help with debugging situations where we run something on the controller but the controller is a different machine
    private static AResult RunLocal(Core aasdk, String cmd, int timeout=120, boolean prependCmd=true) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method
            aasdk = AASDKService.getAASDK()
        }
        AResult ret = new AResult(Constants.RESULT_TYPE.ERROR, "failure running locally: ${cmd}", "failure running locally: ${cmd}") //assume failure

        if (aasdk.Config.isDev()) {
            if (prependCmd) {
                cmd = "c:\\windows\\system32\\cmd.exe /c ${cmd}"
            }
            Process proc = cmd.execute()
            StringBuffer stdOut = new StringBuffer()
            StringBuffer stdErr = new StringBuffer()
            proc.waitForProcessOutput(stdOut, stdErr)
            if (proc.exitValue()!=0) {
                ret.setExitCode(proc.exitValue())
                ret.setMessage(stdOut.toString())
                ret.setResult(stdErr.toString())
            } else {
                ret=new AResult(Constants.RESULT_TYPE.SUCCESS, stdOut.toString(), stdErr.toString())
                ret.setExitCode(0)
            }
        } else {
            Machine ctrl = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0)
            ret = ctrl.execute(cmd, timeout, prependCmd)
        }

        return ret
    }

    protected static boolean RunPythonHelper(String scriptPath, LinkedHashMap<String, String> scriptParameters=null, String requirementsPath=null,
                                             int numberOfTries=3, int runtimeTimeout=300, int retryWaitSec=30, Core aasdk=null) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method
            aasdk = AASDKService.getAASDK()
        }
        boolean returnValue = false

        int currentTry = 1
        while(!returnValue && currentTry <= numberOfTries) {

            // Installing python module requirements
            boolean requirementsFailed=false
            if(requirementsPath) {
                String requirementsCmd = "pip install -r \"${requirementsPath}\""
                aasdk.Log.Info("RunPythonHelper: Attempt ${currentTry.toString()}: Executing \"${requirementsCmd}\" on CTRL")
                AResult result = RunLocal(aasdk, requirementsCmd, runtimeTimeout,true)
                if(Constants.RESULT_TYPE.SUCCESS != result.ResultType || result.exitCode != 0) {
                    aasdk.Log.Error("RunPythonHelper: Python module requirements install failed with output:  ${result}")
                    requirementsFailed=true
                } else {
                    aasdk.Log.Trace("RunPythonHelper: Python module requirements install succeeded with output:  ${result}")
                }
            }

            if (!requirementsFailed) {
                // Setting up the main script launch
                String pythonCmd = "python \"${scriptPath}\""
                if(scriptParameters) {
                    for(param in scriptParameters) {
                        pythonCmd += " ${param.getKey()}"
                        String val = param.getValue()
                        if (val!=null && !val.isEmpty()) {
                            pythonCmd += " ${val}"
                        }
                    }
                }

                // Launch time!
                aasdk.Log.Info("RunPythonHelper: Attempt ${currentTry.toString()}: Executing \"${pythonCmd}\" on CTRL")
                AResult result2 = RunLocal(aasdk, pythonCmd, runtimeTimeout, true)
                if(Constants.RESULT_TYPE.SUCCESS == result2.ResultType && result2.exitCode == 0) {
                    aasdk.Log.Trace("RunPythonHelper: Execution succeeded with output:  ${result2}")
                    returnValue = true
                } else {
                    aasdk.Log.Error("RunPythonHelper: Execution failed with output:  ${result2}")
                }
            }

            currentTry = currentTry + 1
            if (!returnValue && currentTry <= numberOfTries) {
                aasdk.Log.Trace("RunPythonHelper: Waiting ${retryWaitSec} seconds before try ${currentTry} ")
                Thread.sleep(Constants.secondsToMilliseonds(retryWaitSec))
            }
        }
        return returnValue
    }

    @SuppressWarnings('GrMethodMayBeStatic')
    protected boolean ApplyHXPolicies(Machine oneMachine) {
        m_aasdk.Log.Info("ApplyHXPolicies: Using python script on CTRL to set up policies on the HXSerer machine")
        String policyScriptPath =  Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "HX", "PolicyUpdate", "HXServerDefaultAgentPolicyUpdate.py" )
        String policyRequirementsPath =  Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "HX", "PolicyUpdate", "requirements.txt")
        Map<String, String> scriptParameters = ["--fqdn": oneMachine.getFqdn(), "--ip": oneMachine.getIPAddress()]
        //FutureBill:  We should add an optional proxy parameter here and update the script to set the proxy with local-no-proxy checked

        int numberOfTries = 60 //2.5 mins of sleep time between each retry.  According to FireEye docs, it can take "up to several hours"!!!!
        boolean pySuccess = RunPythonHelper(policyScriptPath, scriptParameters, policyRequirementsPath, numberOfTries, 300, 150, m_aasdk)
        if (!pySuccess) {
            m_aasdk.Log.Error("ApplyHXPolicies: Using python script on CTRL to set up policies FAILED")
            sleep(150000)
        }
        return pySuccess
    }

    @SuppressWarnings(['GrUnnecessaryPublicModifier', 'DuplicatedCode'])
    public static boolean UploadAgentCms(String cmsPath, String osType=null, String ver=null, Core aasdk=null) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method
            aasdk = AASDKService.getAASDK()
        }

        aasdk.Log.Trace("HXServerBase.UploadAgentCms: Using pushAgent.py script and pushAgentRequirements.txt requirements on CTRL to push agent CMS file ${cmsPath}")
        if (osType)
            aasdk.Log.Info("HXServerBase.UploadAgentCms: HXAgent CMS file is for OS ${osType}")
        if (ver)
            aasdk.Log.Info("HXServerBase.UploadAgentCms: HXAgent CMS file is for version ${ver}")
        else
            aasdk.Log.Info("HXServerBase.UploadAgentCms: HXAgent CMS file is for 'latest version from DTI'")

        String scriptPath =  Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "AASDK", "scripts", "HX", "ServerCmsUpload", "pushAgent.py" )
        String requirementsPath =  Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "AASDK", "scripts", "HX", "ServerCmsUpload", "pushAgentRequirements.txt")
        String hxIP = getServerIPAddress(Constants.ROLE_TYPE.HXSERVER, aasdk)
        int hxPort = getServerPortForRole(Constants.ROLE_TYPE.HXSERVER, aasdk)
        Credential hxCreds =  aasdk.Config.getCredentials(getCredentialsType())

        //set up parameters.  Example: -s 10.26.23.106:3000 -u admin -p !Trellix -o linux -v 36.28.0 -f c:/Automation/Artifacts/HXAgent/IMAGE_HX_AGENT_LINUX_dev-36.28.0.cms
        // note that os and version are optional.  If omitted, we'll always upload even if the server already has the CMS
        Map<String, String> scriptParameters = ["-s": "${hxIP}:${hxPort}", "-u": hxCreds.getUsername(), "-p": hxCreds.getPassword(), "-f": cmsPath]
        if (osType)
            scriptParameters.put("-o", osType)
        if (ver)
            scriptParameters.put("-v", ver)
        boolean pySuccess = RunPythonHelper(scriptPath, scriptParameters, requirementsPath, 3, 300, 30, aasdk)
        if (!pySuccess) {
            aasdk.Log.Error("HXServerBase.UploadAgentCms: Failure using python script on CTRL to upload HXAgent to server")
        }
        return pySuccess
    }

    @SuppressWarnings(['GrUnnecessaryPublicModifier', 'DuplicatedCode'])
    public static boolean UploadModuleCms(String cmsPath, boolean activate=true, Core aasdk=null) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method
            aasdk = AASDKService.getAASDK()
        }
        aasdk.Log.Trace("HXServerBase.UploadModuleCms: Using pushModule.py script and pushModuleRequirements.txt requirements on CTRL to push module CMS file ${cmsPath}")

        String scriptPath =  Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "AASDK", "scripts", "HX", "ServerCmsUpload", "pushModule.py" )
        String requirementsPath =  Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "AASDK", "scripts", "HX", "ServerCmsUpload", "pushModuleRequirements.txt")
        String hxIP = getServerIPAddress(Constants.ROLE_TYPE.HXSERVER, aasdk)
        int hxPort = getServerPortForRole(Constants.ROLE_TYPE.HXSERVER, aasdk)
        Credential hxCreds =  aasdk.Config.getCredentials(getCredentialsType())

        //set up parameters.  Example: -s 10.26.23.106:3000 -u admin -p !Trellix -o linux -v 36.28.0 -f c:/Automation/Artifacts/HXAgent/IMAGE_HX_AGENT_LINUX_dev-36.28.0.cms
        // note that os and version are optional.  If omitted, we'll always upload even if the server already has the CMS
        Map<String, String> scriptParameters = ["-s": "${hxIP}:${hxPort}", "-u": hxCreds.getUsername(), "-p": hxCreds.getPassword(), "-f": cmsPath]
        if (activate)
            scriptParameters.put("-o", null)
        boolean pySuccess = RunPythonHelper(scriptPath, scriptParameters, requirementsPath, 3, 300, 30, aasdk)
        if (!pySuccess) {
            aasdk.Log.Error("HXServerBase.UploadModuleCms: Failure using python script on CTRL to upload HX module to server")
        }
        return pySuccess
    }


    private static final String HX_BACKUP_DIR = "/data/fe-backups"
    private static final String HX_NEWLINE_REGEX = "\\r?\\n|\\r"

    //This method allows us to initiate a full server backup and return the path of the backup file when completed
    //Returns full path of the backup file when successful, null otherwise
    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static String runBackupTask(Core aasdk, Machine hxServerMachine) {
        aasdk.Log.Info("HXServerBase.runBackupTask attempting to back up the HXServer machine ${hxServerMachine.getName()}")

        String backupFullPath = null

        Date date = new Date()
        String backupPrefix = "CDA"+date.format("HHmmss")
        if (backupPrefix) {
            boolean successfulBackup = false
            try {
                //Backup name:  CDA<nnnnnn>-HX-Full-<ver i.e: 5.3.3>-<mach name i.e: 56PHXSERVER>-<date YYYYMMdd i.e: 20230627>-<time HHmmss i.e: 175702>.febkp
                String backupCommand = "/opt/tms/bin/cli -m config -t \"backup profile full to local auto-delete-old prefix ${backupPrefix} progress track\""
                AResult backupResult = hxServerMachine.execute(backupCommand, Constants.minutesToSeconds(30), false, 3, false)
                if (backupResult != null && backupResult.getSuccess()) {
                    aasdk.Log.Trace("HXServerBase.runBackupTask backup request reply:  ${backupResult.getStdOut()}")

                    String backupStatusCmd = "/opt/tms/bin/cli -m config -t \"show backup status\""

                    //  For successful finish, look for "Backup status:" line containing "not-running" and "Last Backup result:" line containing "success"
                    boolean finishedBackup = false
                    int finishBackupTries = 10
                    int finishBackupRetryWaitSec = Constants.minutesToSeconds(1)
                    while (!finishedBackup && !successfulBackup && finishBackupTries > 0){
                        //Wait for the status has changed to not-running
                        AResult statusResult = hxServerMachine.execute(backupStatusCmd, Constants.minutesToSeconds(1), false, 3, false)
                        if (statusResult != null && statusResult.getSuccess() && statusResult.getStdOut()) {
                            aasdk.Log.Info("HXServerBase.runBackupTask completing backup status reply:  ${statusResult.getStdOut()}")
                            for (String statusText in statusResult.getStdOut().toLowerCase().split(HX_NEWLINE_REGEX)) {
                                //For some reason, NRA is bonking newlines!  We have to parse without them, apparently.
                                finishedBackup = finishedBackup || (statusText.contains("backup status:") && statusText.contains("not-running"))
                                if (finishedBackup) {
                                    successfulBackup = successfulBackup || (statusText.contains("last backup result:") && statusText.contains("success"))
                                    if (!successfulBackup && (statusText.contains("last backup result:") && statusText.contains("fail")))
                                        finishBackupTries=0 //we're all done, since success was explicitly denied by fail indicator
                                }
                            }
                        }
                        finishBackupTries-=1
                        if (!finishedBackup && !successfulBackup && finishBackupTries>0) {
                            Thread.sleep(Constants.secondsToMilliseonds(finishBackupRetryWaitSec))
                        }
                    }

                    if (successfulBackup) {
                        aasdk.Log.Info("HXServerBase.runBackupTask completed backup successfully")
                    } else if (finishedBackup) {
                        aasdk.Log.Error("HXServerBase.runBackupTask found backup completed unsuccessfully")
                    }
                }
            } catch(Exception e) {
                aasdk.Log.Error("HXServerBase.runBackupTask exception starting and completing backup:", e)
                //successfulBackup = false
                throw e
            }

            if (successfulBackup) {
                //Find the full name of the backup and prepend the known path
                String backupAvailableCmd = "/opt/tms/bin/cli -m config -t \"show backup available local\""
                try {
                    AResult listResult = hxServerMachine.execute(backupAvailableCmd, 300, false, 3, false)
                    if(listResult != null && listResult.getSuccess() && listResult.getStdOut()) {
                        aasdk.Log.Info("HXServerBase.runBackupTask available local backups reply:  ${listResult.getStdOut()}")
                        for(String listText in listResult.getStdOut().split(HX_NEWLINE_REGEX)) {
                            if(!backupFullPath && listText.contains("# Backup") && listText.contains(backupPrefix)) {
                                //For some reason, NRA is bonking newlines!  We have to parse without them, apparently.
                                listText = listText.substring(listText.indexOf(backupPrefix))
                                aasdk.Log.Trace("Isolated start of backupPrefix ${backupPrefix}:  ${listText}")
                                if (listText.contains("Profile")) {
                                    listText = listText.substring(0, listText.indexOf("Profile"))
                                    aasdk.Log.Trace("Isolated backup file to end of backup filename:  ${listText}")
                                }
                                backupFullPath = HX_BACKUP_DIR + "/" + listText
                                backupFullPath = backupFullPath.replaceAll("\\s", "")
                            }
                        }
                    }
                } catch (Exception e) {
                    aasdk.Log.Error("HXServerBase.runBackupTask exception finding backup file starting with ${backupPrefix}", e)
                    //backupFullPath=null
                    throw new Exception("Exception finding HXServer available local backups ${e.getMessage()}")
                }

                if (backupFullPath) {
                    aasdk.Log.Info("HXServerBase.runBackupTask found backup file at ${backupFullPath}")
                } else {
                    aasdk.Log.Error("HXServerBase.runBackupTask failed to find backup file starting with ${backupPrefix}")
                    throw new Exception("Failed to find backup file starting with ${backupPrefix}")
                }
            }
        }

        //Return the name of the backup if successful, otherwise return NULL
        return backupFullPath
    }

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static boolean restoreBackup(Core aasdk, Machine hxServerMachine, String srcFullPath, Credential srcCreds=null) {
        aasdk.Log.Info("HXServerBase.restoreBackup attempting to restore ${srcFullPath} to HXServer machine ${hxServerMachine.getName()}")

        String srcFileName
        String srcFilePath
        try {
            File srcFile = new File(srcFullPath)
            srcFileName = srcFile.getName()
            aasdk.Log.Trace("HXServerBase.restoreBackup srcFileName=${srcFileName}")
            srcFilePath = srcFullPath.substring(0, srcFullPath.length() - srcFileName.length())
            aasdk.Log.Trace("HXServerBase.restoreBackup srcFilePath=${srcFilePath}")
        } catch (Exception e) {
            aasdk.Log.Error("HXServerBase.restoreBackup got an exception parsing the srcFullPath", e)
            return false
        }

        //Get the server version number via cli show version command and some parsing
        //We need to ensure the version of the hx machine matches the version of the restore file
        try {
            AResult verResult = hxServerMachine.execute("/opt/tms/bin/cli -m config -t \"show version\"", 60, false, 3, false)
            if(verResult != null && verResult.getSuccess() && verResult.getStdOut()) {
                aasdk.Log.Trace("show version response:  ${verResult.getStdOut()}")
                for(String verLine in verResult.getStdOut().toLowerCase().split(HX_NEWLINE_REGEX)) {
                    if(verLine.contains("version summary:")) {
                        verLine = verLine.substring(verLine.indexOf("version summary:"))
                        verLine = verLine.substring(verLine.indexOf("(hx)")+"(hx)".length())
                        verLine = verLine.substring(0, verLine.indexOf("#"))
                        verLine = verLine.replaceAll("\\s", "")
                        aasdk.Log.Trace("isolated HX version plus build number:  ${verLine}")
                        String hxVer = verLine.substring(0, verLine.lastIndexOf("."))
                        aasdk.Log.Info("HXServerBase.restoreBackup found HX Server version = ${hxVer}")
                        if(!srcFileName.contains(hxVer)) {
                            aasdk.Log.Error("HXServerBase.restoreBackup HXServer ${hxVer} has different version than backup file ${srcFileName}")
                            return false
                        }
                    }
                }
            } else {
                if(verResult != null)
                    aasdk.Log.Error("HXServerBase.restoreBackup could not get version via CLI:\n${verResult.toString()}")
                else
                    aasdk.Log.Error("HXServerBase.restoreBackup got null for CLI show version result")
                return false
            }
        } catch(Exception e) {
            aasdk.Log.Error("HXServerBase.restoreBackup exception getting server version:", e)
            return false
        }

        if (srcFullPath.startsWith("\\\\")) {
            //This is a network share with our src file on it.  Use NRA to map that share on the HX and use it to copy the src file
            final String mapDir = "/var/home/root/cda/BackupMap"
            srcFullPath.replace(File.separator, "/")  //change path to be linux style

            String cmd = "mkdir -p ${mapDir}"
            aasdk.Log.Info("HXServerBase.restoreBackup executing on HX Server:  ${cmd}")
            AResult cmdResult = hxServerMachine.execute(cmd, Constants.minutesToMilliseconds(5), false, 0, false)
            if (cmdResult!=null && cmdResult.getSuccess()) {
                aasdk.Log.Info("HXServerBase.restoreBackup mkdir results:")
                if(cmdResult.getStdOut())
                    aasdk.Log.Info(cmdResult.getStdOut())

                //on HX, /var/home/root is safe to write to or change
                cmd = "mount -t cifs ${srcFilePath} ${mapDir}"
                if(srcCreds != null) {
                    cmd = "mount -t cifs -osec=ntlmv2,domain=${srcCreds.getDomain()},username=${srcCreds.getUsername()},password=${srcCreds.getPassword()},noserverino ${srcFilePath} ${mapDir}"
                }
                aasdk.Log.Info("HXServerBase.restoreBackup executing on HX Server:  ${cmd}")
                cmdResult = hxServerMachine.execute(cmd, Constants.minutesToMilliseconds(5), false, 0, false)
                if(cmdResult != null && cmdResult.getSuccess()) {
                    aasdk.Log.Info("HXServerBase.restoreBackup mount results:")
                    if(cmdResult.getStdOut())
                        aasdk.Log.Info(cmdResult.getStdOut())

                    cmd = "cp ${mapDir}/${srcFileName} ${HX_BACKUP_DIR}"
                    aasdk.Log.Info("HXServerBase.restoreBackup executing on HX Server:  ${cmd}")
                    cmdResult = hxServerMachine.execute(cmd, Constants.minutesToMilliseconds(20), false, 0, false)
                    if(cmdResult != null && cmdResult.getSuccess()) {
                        aasdk.Log.Info("HXServerBase.restoreBackup copy results:")
                        if(cmdResult.getStdOut())
                            aasdk.Log.Info(cmdResult.getStdOut())

                        cmd = "umount ${mapDir}"
                        aasdk.Log.Info("HXServerBase.restoreBackup executing on HX Server:  ${cmd}")
                        cmdResult = hxServerMachine.execute(cmd, Constants.minutesToMilliseconds(20), false, 0, false)
                        if(cmdResult != null && cmdResult.getSuccess()) {
                            aasdk.Log.Info("HXServerBase.restoreBackup unmount results:")
                            if(cmdResult.getStdOut())
                                aasdk.Log.Info(cmdResult.getStdOut())

                            //Not sure if neccessary: Ensure the restore file is available via cli command "show backup available local" for the backup filename.
                            //  If it is not available, loop a few times with delay to give it a chance to get ingested.
                            //  If it is still not available, fail the restore.

                            //Finally, do the restore via CLI:
                            cmd = "/opt/tms/bin/cli -m config -t \"restore profile full from local backup ${srcFileName} progress no-track\""
                            cmdResult = hxServerMachine.execute(cmd, Constants.minutesToMilliseconds(30), false, 0, true)
                            if (cmdResult && cmdResult.getSuccess()) {
                                if (cmdResult.getStdOut())
                                    aasdk.Log.Info("HXServerBase.restoreBackup restore result:\r\n${cmdResult.getStdOut()}")
                                else
                                    aasdk.Log.Info("HXServerBase.restoreBackup restore returned nothing")
                                //SUCCESS!!!
                            } else {
                                //If the command fails, this may just be due to the system rebooting?
                                //Assuming an error for now, until I see evidence otherwise.
                                aasdk.Log.Error("HXServerBase.restoreBackup restore failed")
                                return false
                            }

                        } else {
                            aasdk.Log.Error("HXServerBase.restoreBackup failed umount execution:  ${cmd}")
                            return false
                        }
                    } else {
                        aasdk.Log.Error("HXServerBase.restoreBackup failed copy execution:  ${cmd}")
                        //Don't forget to at least try to unmount or we could have issues with the mounted system later...
                        hxServerMachine.execute("umount ${mapDir}", Constants.minutesToMilliseconds(20), false, 0, false)
                        return false
                    }
                } else {
                    aasdk.Log.Error("HXServerBase.restoreBackup failed mount execution:  ${cmd}")
                    return false
                }
            } else {
                aasdk.Log.Error("HXServerBase.restoreBackup failed mkdir execution:  ${cmd}")
                return false
            }
        } else {
            //This section covers the case where the src file is not remote.  I am not aware of any such case now,
            //but if we were to package settings snapshots as artifacts, it would be.  I didn't want to throw out
            //good code.

            //Sanity test that the src file exists.
            try {
                File testFile = new File(srcFullPath)
                if(!testFile.exists()) {
                    aasdk.Log.Error("HXServerBase.restoreBackup failed due to file not found!")
                    return false
                } else {
                    aasdk.Log.Info("HXServerBase.restoreBackup verified settings file exists")
                }
            } catch(Exception e) {
                aasdk.Log.Error("HXServerBase.restoreBackup exception validating settings file: ", e)
                return false
            }

            try {
                aasdk.Log.Info("HXServerBase.restoreBackup found the HX Server versions matches the backup")
                //Push the restore via NRA to the known backup folder on the server
                if (hxServerMachine.uploadFile(srcFullPath, HX_BACKUP_DIR+"/"+srcFileName)) {
                    //Future consideration:  Do we need to wait for the upload to be ingested by the HX so it can be restored?
                    //    Testing indicates that ingestion happens almost instantly.  No test pods have failed due to timing of copy->restore
                    String restoreCommand = "/opt/tms/bin/cli -m config -t \"restore profile full from local backup ${srcFileName} progress no-track\""
                    AResult restoreResult = hxServerMachine.execute(restoreCommand, Constants.minutesToMilliseconds(30), false, 0, true)
                    if (restoreResult && restoreResult.getSuccess() && restoreResult.getStdOut()) {
                        aasdk.Log.Info("HXServerBase.restoreBackup restore result:\r\n${restoreResult.getStdOut()}")
                        //SUCCESS!!!
                    } else {
                        //If the command fails, this may just be due to the system rebooting?
                        //Assuming an error for now, until I see evidence otherwise.
                        aasdk.Log.Error("HXServerBase.restoreBackup restore failed")
                        return false
                    }
                } else {
                    aasdk.Log.Error("HXServerBase.restoreBackup could not upload ${srcFullPath} to ${HX_BACKUP_DIR}")
                    return false
                }

            } catch(Exception e) {
                aasdk.Log.Error("HXServerBase.restoreBackup exception uploading and restoring settings file:", e)
                return false
            }
        }

        aasdk.Log.Info("HXServerBase.restoreBackup succeeded")
        return true
    }

    @SuppressWarnings(['GrUnnecessaryPublicModifier', 'RegExpSimplifiable'])
    public static String getLatestAgentVersion(String os, Core aasdk=null) {
        //os is "win" for Windows, "osx" for osx, and "linux" for linux
        if (!aasdk)
            aasdk = AASDKService.getAASDK()

        String bestVersion = null
        aasdk.Log.Trace("getLatestAgentVersion called for ${os}")

        String agentInfo = null
        Machine server = getServerMachine(Constants.ROLE_TYPE.HXSERVER, aasdk)
        if (server!=null) {
            aasdk.Log.Trace("getLatestAgentVersion found server.  Getting ${os} agent candidates now.")

            String cmd = "/opt/tms/bin/cli -m config -t \"show fenet hx-agent image available\""
            AResult execResult = server.execute(cmd, 60, false)
            if(execResult.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                agentInfo = execResult.result
            } else {
                aasdk.Log.Error("getLatestAgentVersion: ${os} agent finding execution failed with result ${execResult.toString()}")
            }
        }
        /*
        should return something like this for /opt/tms/bin/cli -m config -t "show fenet hx-agent image available"

        Installed HX Image      : 5.3.0.976321
        Auto Download Enabled   : Yes

        HX Agent Available on DTI:
        OS_TYPE              VERSION              CONTENT_ID
        win                  34.28.31             IMAGE_HX_AGENT_WIN_34.28.31
        win                  35.31.12             IMAGE_HX_AGENT_WIN_35.31.12
        win                  35.31.22             IMAGE_HX_AGENT_WIN_35.31.22
        win                  35.31.25             IMAGE_HX_AGENT_WIN_35.31.25
        osx                  34.28.31             IMAGE_HX_AGENT_OSX_34.28.31
        osx                  35.31.12             IMAGE_HX_AGENT_OSX_35.31.12
        osx                  35.31.22             IMAGE_HX_AGENT_OSX_35.31.22
        osx                  35.31.25             IMAGE_HX_AGENT_OSX_35.31.25
        linux                34.28.31             IMAGE_HX_AGENT_LINUX_34.28.31
        linux                35.31.12             IMAGE_HX_AGENT_LINUX_35.31.12
        linux                35.31.22             IMAGE_HX_AGENT_LINUX_35.31.22
        linux                35.31.25             IMAGE_HX_AGENT_LINUX_35.31.25

        HX Agent Fetched from DTI:
        OS_TYPE              VERSION              CONTENT_ID

        HX Agent Hosted Locally:
        OS_TYPE              VERSION              CONTENT_ID
        win                  35.31.22             IMAGE_HX_AGENT_WIN_35.31.22
        win                  35.31.25             IMAGE_HX_AGENT_WIN_35.31.25
        osx                  35.31.22             IMAGE_HX_AGENT_OSX_35.31.22
        osx                  35.31.25             IMAGE_HX_AGENT_OSX_35.31.25
        linux                35.31.22             IMAGE_HX_AGENT_LINUX_35.31.22
        linux                35.31.25             IMAGE_HX_AGENT_LINUX_35.31.25

        */
        if (agentInfo) {
            aasdk.Log.Debug("getLatestAgentVersion: received the following ${os} agent info\r\n${agentInfo}")
            List<String> lines = agentInfo.split("Hosted Locally:").toList()
            if (lines && lines.size() > 1) {
                aasdk.Log.Debug("getLatestAgentVersion: received the following local ${os} agent info\r\n${lines.last()}")
                lines = lines.last().split("\\r?\\n|\\r").toList()
                if (lines && lines.size() > 1) {
                    for (String line in lines) {
                        line=line.trim()
                        aasdk.Log.Debug("getLatestAgentVersion: examining this ${os} agent info\r\n${line}")
                        if (line.toLowerCase().startsWith(os.toLowerCase())) {
                            aasdk.Log.Trace("getLatestAgentVersion:  Found candidate ${os} agent info (${line})")
                            List<String>maybeColumns = line.split("[\\s]+").toList()
                            if (maybeColumns && maybeColumns.size() > 2) {
                                String candidateVersion = maybeColumns[1].trim()
                                if (candidateVersion) {
                                    if (bestVersion==null) {
                                        bestVersion = candidateVersion
                                        aasdk.Log.Trace("getLatestAgentVersion:  Found default best ${os} agent info ${maybeColumns[1]}")
                                    } else if (Helper.compareVersions(bestVersion, candidateVersion)) {
                                        bestVersion=candidateVersion
                                        aasdk.Log.Trace("getLatestAgentVersion:  Found new best ${os} agent info ${candidateVersion}")
                                    }
                                } else {
                                    aasdk.Log.Error("getLatestAgentVersion: Invalid ${os} agent bestVersion element count:  ${maybeColumns[1]}")
                                }
                            } else {
                                aasdk.Log.Error("getLatestAgentVersion: Invalid number of ${os} agent bestVersion info columns:  ${line}")
                            }
                        }
                    }
                } else {
                    aasdk.Log.Error("getLatestAgentVersion: fenet hx-agent Hosted Locally section is bad:  ${agentInfo}")
                }
            } else {
                aasdk.Log.Error("getLatestAgentVersion: fenet hx-agent response was bad:  ${agentInfo}")
            }
        } else {
            aasdk.Log.Error("getLatestAgentVersion: cli command error")
        }

        if (bestVersion) {
            aasdk.Log.Trace("getLatestAgentVersion:  Returning best ${os} agent bestVersion ${bestVersion}")
        } else {
            aasdk.Log.Error("getLatestAgentVersion:  Best ${os} agent bestVersion not found")
        }
        return bestVersion
    }

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static String downloadAgentInstaller(String localFilespec, String agentOS, String agentVer=null, Core aasdk=null) {
        //localFilespec is the fully qualified file name (including path) for the agent
        //agentOS is "win" for Windows, "osx" for osx, and "linux" for linux
        //agentVer is the string version requested.  If omittied or null, the latest available version is retrieved
        //Returns version of agent downloaded iff the download is successful
        if (!aasdk)
            aasdk = AASDKService.getAASDK()

        if (agentVer)
            aasdk.Log.Info("HXServer downloadAgentInstaller: starting to get agent ${agentVer} for ${agentOS}")
        else
            aasdk.Log.Info("HXServer downloadAgentInstaller: starting to get latest agent for ${agentOS}")

        String ret = null  //This will get our agent version if and only if download is successful.
        if (!agentVer)
            agentVer = getLatestAgentVersion(agentOS, aasdk)

        if (agentVer) {
            Constants.ROLE_TYPE serverRole = Constants.ROLE_TYPE.HXSERVER
            aasdk.Log.Info("HXServer downloadAgentInstaller: Working HXServer web UI to get ${agentOS} agent ver ${agentVer}")
            String atoken = getWebUIAuthenticityToken(serverRole, aasdk)
            if (atoken) {
                aasdk.Log.Trace("HXServer downloadAgentInstaller: Found authenticity token.  Now getting login cookies")
                ArrayList<String> cookies = getWebUILoginCookies(serverRole, atoken, aasdk)
                if (cookies && cookies.size()>1) {
                    try {
                        //FutureBill:  Isolate this URL as it will be different for other FE servers
                        String url = "https://${getServerIPAddress(serverRole, aasdk)}:${getServerPortForRole(serverRole, aasdk)}/hx/ui/v1/downloads/upgrade_versions/${agentVer}/platform/${agentOS}/installer"
                        RestClient client = new RestClient(url, true)
                        client.headers = ["X-CSRF-Param":"authenticity_token", "X-CSRF-Token":atoken, "Cookie":cookies.toArray().join("; ")]
                        client.handler.failure = {resp, reader ->
                            aasdk.Log.Error("HXServer downloadAgentInstaller:  GET response error ${url} = ${resp.statusLine.statusCode}")
                        }
                        client.get(contentType: BINARY) {getresp, inStream ->
                            aasdk.Log.Trace("HXServer downloadAgentInstaller:  GET response to ${url} = ${getresp.statusLine.statusCode}")
                            if(getresp.statusLine.statusCode == 200) {
                                try {
                                    FileUtils.copyInputStreamToFile((InputStream)inStream, new File(localFilespec))
                                    ret=agentVer
                                } catch (Throwable th) {
                                    aasdk.Log.Error("HXServer downloadAgentInstaller:  Exception parsing agent download GET results. ${th.getMessage()}")
                                }
                            } else {
                                aasdk.Log.Error("HXServer downloadAgentInstaller:  Unexpected response to agent download GET")
                            }
                        }
                    } catch(Throwable th) {
                        aasdk.Log.Warn("HXServer downloadAgentInstaller:  Exception on GET to download agent. ${th.getMessage()}")
                    }
                } else {
                    aasdk.Log.Error("HXServer downloadAgentInstaller:  cookies not found after login")
                }
            } else {
                aasdk.Log.Error("HXServer downloadAgentInstaller:  Could not retrieve HX Server web ui auth token")
            }
        } else {
            aasdk.Log.Error("HXServer downloadAgentInstaller:  Could not locate best HX Agent version")
        }

        return ret
    }

}

