//file:noinspection GrUnnecessaryPublicModifier
//The above line eliminates warnings about unnecessary public modifiers on methods that are implicitly public
package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.appservers.HXServerBase
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.provision.NoOperation
import com.mcafee.mis.aasdk.os.remoting.NRAgent
import com.mcafee.mis.aasdk.sdk.AASDKService

//TODO:  Everywhere:  Update \\ separators to use normal path / filespec code
/**
 * Common HXAgent retrieval and configuration
 */
class HXAgentBase extends Application {
    HXAgentBase(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }
    //HXAgentBase class for all HXAgent installations.  It should not be directly instantiated. Derived classes are as follows:
    //HXAgent:  legacy agent installer.  Intended to use cms files on the HXServer already.
    //              May include one or more CMS files that will be uploaded to the HXServer,
    //              with all CMS files being in the unzipped artifact <win/linux/osx> subfolders:
    //              ex: <artifacts folder>/HXAgent-<ver>>/HXAgent_zip/win/<xAgent Windows CMS file>
    //HXAgentDev:  Base class for dev agents (uninstantiated)
    //HXAgentDev<Win | Linux | OSX>:  OS specific (new) DEV xagent installer.  Actual artifact is the CMS.  OS is encoded in the 'app' name.
    //HXAgentProd:  Base class for prod agents (uninstantiated)
    //HXAgentProd<Win | Linux | OSX>:  OS specific (new) PROD xagent installer.  Actual artifact is the CMS.  OS is encoded in the 'app' name.
    //
    //HXAgent, HXAgentDev<os>, and HXAgentProd<os> are intended to be installable/instantiated on CDA


    //Fields and methods that must be overridden to differentiate agent installers
    protected static String HXAGENT_BASE_NAME = null  //put base name here in derived class
    protected String getAgentBaseName() {return HXAGENT_BASE_NAME}

    protected static String FE_OS_NAME = null  //null=unknown.  else win|linux|osx if OS is known
    protected String getFEOSName() {return FE_OS_NAME}

    ////////////////////////////////////////////
    //HXAgentBase differentiation methods, which *may* require override:
    /////////////////////////////////////////////

    //Install prerequisites for a machine before main installation.
    //Return true if all is well.  Return false to error the remainder of app layer item installation
    //This is presently overridden by HXAgentDevWin to ensure we can install DEV xagent on some win systems
    protected boolean doPreinstallForMachine(Machine theMachine) { return true }


    ////////////////////////////////////////////
    //HXAgentBase utility methods, none of which should require override:
    /////////////////////////////////////////////

    //Fields and methods to understand artifact file structure and query the OSTYPE for a given agent class
    protected static Map<String, Constants.OSTYPE> FE_OS_Map =
            ["WIN": Constants.OSTYPE.WINDOWS,
             "LINUX": Constants.OSTYPE.LINUX,
             "OSX": Constants.OSTYPE.MAC]

    //convert a FireEye Agent OS string to a CDA compatible OSTYPE
    //  For example, 'win' will return Constants.OSTYPE.WINDOWS
    protected static Constants.OSTYPE getAgentOSTYPEForFEOS(String feOS) {
        if (feOS) {
            feOS = feOS.toUpperCase()
            if(feOS in FE_OS_Map.keySet())
                return FE_OS_Map[feOS]
        }
        return null
    }

    protected Constants.OSTYPE getAgentOSTYPE() {
        return getAgentOSTYPEForFEOS(getFEOSName())
    }

    //The following field and method allow us to identify the 'latest version available from DTI'
    //If any of these versions are present, we will just install the agent we get from DTI and no CMS is required
    protected static ArrayList<String> latestVersionPrefix = ["2.3.", "99.99."]  //These indicate we use DTI to get the agent
    protected static boolean isLatestVersion(String agentVer) {
        boolean isLatest = latestVersionPrefix.any({String latestVer-> agentVer.startsWith(latestVer)})
        return isLatest
    }

    //Allow external entities to understand which HXAgent versions will be installed in this pod
    //if HXAgent, or HXAgentBase version is called, you'll get all agent vers (dev and prod) being installed
    //Since only one agent dev/prod variant is allowed and must match server, calling HXAgentBase version should
    // be generally acceptable.
    public static List<String> getAgentVersionsToBeInstalled(Core aasdk=null) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method, above}
            aasdk = AASDKService.getAASDK()
        }
        aasdk.Log.Info("Running HXServerBase.getAgentVersionsToBeInstalled")

        ArrayList<String> verRet=new ArrayList<String>()  //Our return value
        ArrayList<AppLayerItem> agents = aasdk.Config.getAppLayerItemsByPartialName("HXAgent")

        if(agents != null) {
            agents.each({ AppLayerItem ali->
                String ver=ali.getVersion()
                if (!verRet.contains(ver)) {
                    verRet.add(ver)
                    aasdk.Log.Info("HXServerBase.getAgentVersionsToBeInstalled:  Identified installation of HXAgent version ${ver}")
                }
            })
        }

        //Return list of agent versions collected
        return verRet
    }

    ////////////////////////////////////////////
    //HXAgentBase internal methods, none of which should require override:
    /////////////////////////////////////////////

    //Figure out what CMS files exist in the local folderPath
    @SuppressWarnings('DuplicatedCode')
    protected static List<String> getCMSFileList( String folderPath ) {
        List<String> cmsFileList = null  //return value.  Null if folder doesn't exist, empty if no files with extension cms
        File folder = new File(folderPath)
        if (folder.exists()) {
            cmsFileList = new ArrayList<String>()
            folder.listFiles(new FilenameFilter()
            {
                @SuppressWarnings('GrUnnecessaryPublicModifier')
                public boolean accept(File dir, String name) {
                    if (name.toLowerCase().endsWith(".cms")) {
                        cmsFileList.add(Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, folderPath, name))
                    }
                    return false //we don't care what's in the listFiles result, so don't fill out the list even for CMS files
                }
            })
        }
        return cmsFileList
    }

    boolean doInstall(boolean upgrade = false) {
        m_aasdk.Log.Info("HXAgentBase doInstall: ${appLayerItem}")

        //Make sure we have an HXServer machine to work with at all.  If not, we can't process the CMS files in the agent product
        //Futurebill:  Can we verify the server is prod/dev to match the agent type?
        List<Machine> hxMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.HXSERVER)
        if(!hxMachine) {
            m_aasdk.log.Error("HXAgentBase.doInstall: HXSERVER role not found.  HXAgent can only be installed if there is an HXServer machine!")
            return false
        }

        try {
            //Get the machines to install the agent on and run the preinstall method for them.
            // Filter in only those machines where the OSTYPE matches the the FE agent type (win/linux/osx)
            ArrayList<Machine> machines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
            Constants.OSTYPE agentOS = getAgentOSTYPE()  //if null, this is a non-descript installation so accept all.
            ArrayList<MachineInfo> machineInfos = new ArrayList<MachineInfo>()
            for(Machine oneMachine in machines) {
                if(machineInfos != null) {
                    if(agentOS == null || oneMachine.getOSType() == agentOS) {
                        if(!doPreinstallForMachine(oneMachine)) {
                            m_aasdk.log.Error("HXAgentBase.doinstall failed prerequisite handling for ${oneMachine.getName()}")
                            return false
                        } else {
                            m_aasdk.log.Info("HXAgentBase.doInstall adding machine ${oneMachine.getName()} for agent installation")
                            machineInfos.add(oneMachine.getMachineInfo())
                        }
                    } else {
                        m_aasdk.log.Warn("HXAgentBase.doInstall skipping invalid machine ${oneMachine.getName()} for ${this.getClass().getSimpleName()} installation")
                    }
                }
            }

            //Get the agent version, os, and determine if it's the 'most recent from DTI'
            String agentVersion = appLayerItem.getProductVersion()
            boolean isLatestVersion = isLatestVersion(agentVersion)
            String osName = getFEOSName()

            //for latest version, we don't want the version since it's fixed and won't match the agent version.
            //Latest version applies to all OS's so we don't have any osName either
            if(isLatestVersion) {
                agentVersion = null
                osName = null
            }

            //Look at the artifact folder for CMS files.  If none are found, look in os specific folders for CMS files.
            //Upload found CMS files
            boolean cmsUploaded = false
            String artifact = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.relativeLocalPathToActualArtifact())
            String cmsPath = (new File(artifact)).getParent()
            List<String> cmsFileList = getCMSFileList(cmsPath)
            if(cmsFileList != null && !cmsFileList.isEmpty()) {
                for(String cmsFile in cmsFileList) {
                    m_aasdk.Log.Info("HXAgentBase.doInstall:  Uploading HXAgent CMS file ${cmsFile}")
                    cmsUploaded = HXServerBase.UploadAgentCms(cmsFile, osName, agentVersion, m_aasdk)
                    if(!cmsUploaded) {
                        m_aasdk.Log.Error("HXAgentBase.doInstall:  HXAgent CMS file failed to upload: ${cmsFile}")
                        return false
                    }
                }
            } else {
                //check if there are OS folders we can get the cms files from
                for(String os in FE_OS_Map.keySet()) {
                    String osPath = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, cmsPath, os)
                    m_aasdk.Log.Trace("HXAgentBase.doInstall:  Checking for ${os} specific CMS files in ${osPath}")
                    cmsFileList = getCMSFileList(osPath)
                    if(cmsFileList != null && !cmsFileList.isEmpty()) {
                        for(String cmsFile : cmsFileList) {
                            if(agentVersion)
                                m_aasdk.Log.Info("HXAgentBase.doInstall:  Uploading HXAgent CMS file for ${os} ver ${agentVersion}: ${cmsFile}")
                            else
                                m_aasdk.Log.Info("HXAgentBase.doInstall:  Uploading HXAgent CMS file for ${os}: ${cmsFile}")
                            //passing in os and agentVersion allows us to avoid re-uploading when it already exists
                            cmsUploaded = HXServerBase.UploadAgentCms(cmsFile, os, agentVersion, m_aasdk)
                            if(!cmsUploaded) {
                                m_aasdk.Log.Error("HXAgentBase.doInstall:  HXAgent CMS file failed to upload for ${os}: ${cmsFile}")
                                return false
                            }
                        }
                    }
                }
            }

            if(!isLatestVersion && !cmsUploaded) {
                m_aasdk.Log.Error("HXAgentBase.doInstall:  No CMS files were found and this is not a 'latest version from DTI' agent")
                return false
            }

            Map hxAgentInstallResult = InstallHXAgentOnClients(machineInfos, agentVersion, m_aasdk)

            //FutureBill:  Verify agent registered with HXServer (may take some time, so probably not here...)
            return (hxAgentInstallResult && (!hxAgentInstallResult.containsKey("failed") || hxAgentInstallResult["failed"].isEmpty()))

        } catch (Exception ex) {
            m_aasdk.Log.Error("HXAgentBase.doInstall:  Exception in doInstall", ex)
        }

        return false
    }

    //This is the real installer guts.  It assumes the agent is available on the HXServer machine.
    //Install the agent on each machine described in machineInfos.  The method uses machineInfos and is static to allow
    // foreign agent installations via the API.
    // (foreign agent installation puts agents from HXServer in one pod onto endpoints in another pod)
    @SuppressWarnings('DuplicatedCode')
    public static Map<String, ArrayList<String>> InstallHXAgentOnClients(ArrayList<MachineInfo> machineInfos, String agentVersion=null, Core aasdk=null) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method, above}
            aasdk = AASDKService.getAASDK()
        }
        aasdk.Log.Info("HXAgent InstallHXAgentOnClients started on ${machineInfos.size()} machines")

        ArrayList<String> agentsRequested  = new ArrayList<String>()  //machines in the machineInfos set that we want to install on
        ArrayList<String> agentsEligible  = new ArrayList<String>()  //machines from the agentsRequested list that we can install xAgent on accordding to FE spec
        ArrayList<String> agentsInstalled  = new ArrayList<String>()  //machines from the agentsRequested list where xAgent installed successfully
        ArrayList<String> agentsFailed  = new ArrayList<String>()   //machines from the agentsRequested list where there was an xAgent installation error

        Map<String, String> srcFile = new HashMap<String, String>()
        if (machineInfos && machineInfos.size()>0) {

            String agentLocalFolder = Config.getAutomationDir()+"\\Artifacts\\HXAgent"
            (new File(agentLocalFolder)).mkdirs()

            machineInfos.each {
                agentsRequested.add(it.getIpAddress())
                switch (it.getOs_type()) {
                    case Constants.OSTYPE.WINDOWS:
                        srcFile["win"]="HXAgent_Win.zip"
                        break
                    case Constants.OSTYPE.MAC:
                        srcFile["osx"]="HXAgent_OSX.dmg"
                        break
                    case Constants.OSTYPE.LINUX:
                        srcFile["linux"]="HXAgent_Linux.tgz"
                        break
                }
            }

            Map<String, String> downloadsSuccessful = new HashMap<String, String>()
            for (String os in srcFile.keySet()) {
                int downloadTries=4
                long waitSec=Constants.minutesToSeconds(2)
                String verDownloaded = null
                while (downloadTries>0 && !verDownloaded) {
                    downloadTries-=1
                    verDownloaded = HXServerBase.downloadAgentInstaller(agentLocalFolder+"\\"+srcFile[os], os, agentVersion, aasdk)
                    if (downloadTries>0 && !verDownloaded) {
                        //Wait for waitSec and try again...
                        aasdk.Log.Error("HXAgent for ${os} could not be located on server.  Waiting ${waitSec} sec and trying again...")
                        Thread.sleep(Constants.secondsToMilliseonds(waitSec))
                    }
                }
                if (verDownloaded) {
                    downloadsSuccessful[os] = verDownloaded
                } else {
                    aasdk.Log.Error("HXAgent installer download for ${os} failed after multiple retries!")
                }
            }

            if (downloadsSuccessful.size() == srcFile.size()) {
                machineInfos.each { MachineInfo thisMI ->
                    //This *could* be threaded, but there's also a good chance HX can't handle parallel agent registration

                    String agentDestFolder = null
                    String agentDestFilespec = null
                    String agentSrcFilespec = null
                    String script = null
                    String cmd = null
                    aasdk.Log.Info("HXAgent prepare for installation on ${thisMI.getName()}")

                    switch(thisMI.getOs_type()) {

                        case Constants.OSTYPE.WINDOWS:
                            agentDestFolder = Constants.automationFolderByOSType[Constants.OSTYPE.WINDOWS] + "\\Artifacts\\HXAgentInstaller"
                            agentDestFilespec = agentDestFolder + "\\" + srcFile["win"]
                            agentSrcFilespec = agentLocalFolder + "\\" + srcFile["win"]
                            //FutureBill:  Move Windows compound installer command into bat, set script to call it, push bat to endpoint, and execute (like Linux/Mac, below)
                            cmd = "(${Config.getAutomationDir()}\\7-Zip\\7z.exe e ${agentDestFilespec} -o${agentDestFolder} -aoa -spf" +
                                    " && cd ${agentDestFolder}" +
                                    " && FOR %m in (\"*.msi\") DO start /wait msiexec /i \"%m\" INSTALLSERVICE=1 /l*v .\\xagtinstall.log /passive)"
                            cmd = "c:\\windows\\system32\\cmd.exe /c \"${cmd}\""
                            agentsEligible.add(thisMI.getIpAddress())
                            break

                        case Constants.OSTYPE.MAC:
                            agentDestFolder = Constants.automationFolderByOSType[Constants.OSTYPE.MAC] + "/HXAgentInstaller"
                            agentDestFilespec = agentDestFolder + "/" + srcFile["osx"]
                            agentSrcFilespec = agentLocalFolder + "\\" + srcFile["osx"]
                            String sudoPW = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).getPassword()
                            cmd = "/bin/sh ${agentDestFolder}/agentInstaller.sh ${agentDestFolder} ${srcFile["osx"]} *.pkg ${sudoPW}"
                            script = "macAgent.sh"
                            agentsEligible.add(thisMI.getIpAddress())
                            break

                        case Constants.OSTYPE.LINUX:
                            agentDestFolder = Constants.automationFolderByOSType[Constants.OSTYPE.LINUX] + "/HXAgentInstaller"
                            agentDestFilespec = agentDestFolder + "/" + srcFile["linux"]
                            agentSrcFilespec = agentLocalFolder + "\\" + srcFile["linux"]
                            String sudoPW = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getPassword()

                            //Use the OS specifics to define the Linux xAgent installation command.
                            //see:  https://docs.trellix.com/bundle/agent_35_dg/page/UUID-cf2a1e62-9275-f487-d2c2-7e3ab202e556_2.html#UUID-cf2a1e62-9275-f487-d2c2-7e3ab202e556_id_linuxinstallpkg

                            //I really dislike this method to discover how to install the xAgent!  It's a total hack and won't maintain well.
                            //  If someone sees this and has a better way, please tell Bill.  It works, but it's quite a mess.
                            String osVer = thisMI.getMasterVM().toString().toUpperCase()
                            osVer = osVer.split("-")[0]

                            //noinspection GroovyFallthrough
                            switch (osVer) {

                                case "AMZ2018": //Constants.OSVERSION.AMZ2018
                                case "AMZ202X": // Constants.OSVERSION.AMZ202X
                                case "ORL610": //Constants.OSVERSION.ORL6X
                                case "ORL7UEK5": //Constants.OSVERSION.ORL7UEK5
                                case "ORL7X": //Constants.OSVERSION.ORL7X
                                case "ORL79":
                                case "ORL78":
                                case "ORL77":
                                case "ORL76":
                                case "ORL87": //Constants.OSVERSION.ORL8X
                                case "ORL86":
                                case "ORL85":
                                case "ORL84":
                                case "ORL83":
                                case "ORL82":
                                case "ORL81":
                                case "ORL80":
                                case "ORL92": //Constants.OSVERSION.ORL9X
                                case "ORL91":
                                case "ORL90":
                                case "RHEL70": //Constants.OSVERSION.REDHAT7X
                                case "RHEL71":
                                case "RHEL72":
                                case "RHEL73":
                                case "RHEL74":
                                case "RHEL75":
                                case "RHEL76":
                                case "RHEL77":
                                case "RHEL78":
                                case "RHEL79":
                                case "RHELS71":
                                case "RHELS72":
                                case "RHELS73":
                                case "RHELS74":
                                case "RHELS75":
                                case "RHELS76":
                                case "RHELS77":
                                case "RHELS78":
                                case "RHELS79":
                                case "RHEL80": //Constants.OSVERSION.REDHAT8X
                                case "RHEL81":
                                case "RHEL82":
                                case "RHEL86":
                                case "RHEL87":
                                case "RHEL88":
                                case "RHELS83":
                                case "RHELS84":
                                case "RHELS85":
                                case "RHEL90": //Constants.OSVERSION.REDHAT9X
                                case "RHEL91":
                                case "RHEL92":
                                case "COS73":
                                case "COS78":
                                case "COS79":
                                case "COS81":
                                case "COS82":
                                case "COS83":
                                    //RHEL 7.1+, CentOS 6.10+, Amazon Linux 2 and AMI/AMI2 2018.3, Oracle 6.10+
                                    cmd = "/bin/sh ${agentDestFolder}/agentInstaller.sh ${agentDestFolder} ${srcFile["linux"]} *-1.el7.x86_64.rpm ${sudoPW}"
                                    script="rpmAgent.sh"
                                    break

                                case "OPSUSE1503": //Constants.OSVERSION.OPSUSE15X.id
                                case "OPSUSE1502":
                                case "OPSUSE1501":
                                case "SUSE12SP4": //Constants.OSVERSION.SUSE12SPX.id
                                case "SUSE12SP5":
                                case "SUSE15SP5": //Constants.OSVERSION.SUSE15SPX.id
                                case "SUSE15SP4":
                                case "SUSE15SP3":
                                    //SUSE Enterprise Server 12.4, 12.5, 15.  OpenSUSE Leap 15.1, 15.2, 15.3
                                    cmd = "/bin/sh ${agentDestFolder}/agentInstaller.sh ${agentDestFolder} ${srcFile["linux"]} *-1.sle12.x86_64.rpm ${sudoPW}"
                                    script="rpmAgent.sh"
                                    agentsEligible.add(thisMI.getIpAddress())
                                    break

                                case "UBU1404": //Constants.OSVERSION.UBUNTU1404.id:
                                    //Ubuntu 14.04
                                    cmd = "/bin/sh ${agentDestFolder}/agentInstaller.sh ${agentDestFolder} ${srcFile["linux"]} *.ubuntu12_amd64.deb ${sudoPW}"
                                    script="debAgent.sh"
                                    agentsEligible.add(thisMI.getIpAddress())
                                    break

                                case "UBU1604": //Constants.OSVERSION.UBUNTU1604.id:
                                case "UBU1910":
                                case "UBU2010":
                                case "UBU2204":
                                case "UBU2204DSK":
                                case "UBU2304DSK":
                                case "UBU2310":
                                case "UBU2310DSK":
                                case "UBU2404DSK":
                                    //All other Ubuntu 16.04+
                                    cmd = "/bin/sh ${agentDestFolder}/agentInstaller.sh ${agentDestFolder} ${srcFile["linux"]} *.ubuntu16_amd64.deb ${sudoPW}"
                                    script="debAgent.sh"
                                    agentsEligible.add(thisMI.getIpAddress())
                                    break

                                default:
                                    //Other CDA variants not supported for HXAgent (not specifically called out in xAgent support docs)
                                    //SUSE12SP3, AMZ2017, other (unlisted) REDHAT, UBU2104, UBU2110
                                    aasdk.Log.Warn("Unsupported OS Version (${osVer}) for HXAgent istallation on ${thisMI.getName()}")
                            }
                            break

                        default:
                            aasdk.Log.Warn("Bad OS type (${thisMI.getOs_type().getId()}) for HXAgent istallation on ${thisMI.getName()}")
                    }

                    if(cmd && agentDestFolder) {  // agentDestFilespec, agentSrcFilespec not null is implied by cmd not being null
                        NRAgent nraAgent = new NRAgent(aasdk, thisMI, new NoOperation(thisMI))
                        //IMPORTANT:  nraAgent is only partially complete because there is no provisioning.  Works great for upload, execute, and reboot, though

                        if (manageMachineTestMode(thisMI, nraAgent, aasdk)) {
                            AResult agentAResult = nraAgent.uploadFile(agentSrcFilespec, agentDestFilespec)
                            if(agentAResult && agentAResult.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                                aasdk.Log.Info("HXAgent installer uploaded to ${thisMI.getName()} successfully")

                                if(script) {
                                    //This means the command isn't enough - we need the script file on the target to execute the installer
                                    script = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "AASDK", "scripts", "HX", "Agent", script)
                                    String fullScriptDest = "${agentDestFolder}/agentInstaller.sh"
                                    agentAResult = nraAgent.uploadFile(script, fullScriptDest)
                                    if(agentAResult && agentAResult.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                                        aasdk.Log.Info("HXAgent installer script ${script} uploaded to ${fullScriptDest} successfully")
                                    } else {
                                        aasdk.Log.Error("Failed to upload HXAgent installer script ${script} to ${fullScriptDest}")
                                    }
                                }
                            } else {
                                aasdk.Log.Error("HXAgent could not upload ${agentSrcFilespec} to ${agentDestFilespec} on ${thisMI.getName()}")
                                if(agentAResult != null)
                                    aasdk.Log.Trace("HXAgent upload result on ${thisMI.getName()}: ${agentAResult.toString()}")
                                else
                                    aasdk.Log.Trace("HXAgent upload on ${thisMI.getName()} returned null")
                            }

                            if(agentAResult && agentAResult.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                                aasdk.Log.Info("HXAgent installation starting on ${thisMI.getName()}")

                                aasdk.Log.Debug("HXAgent installer for ${thisMI.getName()} command:  " + cmd)
                                agentAResult = nraAgent.executeAsync(cmd, 600)
                                if(agentAResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                                    Thread.sleep(Constants.secondsToMilliseonds(10))
                                    agentAResult = nraAgent.waitForExecuteAsync(agentAResult.getPID(), agentAResult.getStartTime(), 900)
                                    //agent can take a long time to install!
                                    if(agentAResult.getResultType() != Constants.RESULT_TYPE.SUCCESS) {
                                        aasdk.Log.Error("HXAgent installer failed waiting for async execution to complete: ${agentAResult}")
                                    } else if(agentAResult.getFinished()) {
                                        String downloadedLogPath = "${agentLocalFolder}\\${thisMI.getName()}.log"
                                        if(!nraAgent.downloadFile(agentAResult.getOutputFile(), downloadedLogPath)) {
                                            aasdk.Log.Warn("HXAgent installer was unable to download ${agentAResult.OutputFile} to get the results.")
                                            agentAResult = null
                                        } else {
                                            agentAResult.result = new File(downloadedLogPath).readLines().join("\n")
                                            aasdk.Log.Debug("HXAgent installer result for ${thisMI.getName()}:  ${agentAResult.getResult()}")
                                        }
                                    } else {
                                        aasdk.Log.Error("HXAgent installer failed to finish during async execution: ${agentAResult}")
                                    }
                                } else {
                                    aasdk.Log.Error("HXAgent installer failed starting async execution: ${agentAResult}")
                                }

                                if(agentAResult && agentAResult.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                                    agentsInstalled.add(thisMI.getIpAddress())

                                    String execResult = agentAResult.getResult()
                                    if(execResult == null)
                                        execResult = "<null>"
                                    String domain = thisMI.getDomain()
                                    String fqdn = thisMI.getName()
                                    if(domain)
                                        fqdn += ("." + domain)
                                    aasdk.Log.Info("HXAgent installer successful on ${fqdn}")
                                    aasdk.Log.Trace("HXAgent installer trace for ${fqdn}: ${execResult}")

                                    nraAgent.reboot()
                                    //reboot required for agent to start properly and report in to the server - but it won't fall back to provisioning if soft boot fails!
                                    Thread.sleep(Constants.secondsToMilliseonds(10))
                                    if(!nraAgent.waitForNraToBeUp(300)) {  //Wait for the reboot to complete
                                        agentsFailed.add(thisMI.getIpAddress())
                                        aasdk.Log.Error("HXAgent installer error getting NRA after reboot of ${thisMI.getName()}")
                                    }
                                    //FutureBill:  Check that the agent was actually in stalled by querying the HX server for connected agents?
                                    //Agent activation on endpoints can take a long time, so it's not clear if we should wait now.
                                } else {
                                    agentsFailed.add(thisMI.getIpAddress())
                                    aasdk.Log.Error("HXAgent installer error executing installer commands on ${thisMI.getName()}")
                                    if(agentAResult != null)
                                        aasdk.Log.Trace("HXAgent installer error on ${thisMI.getName()}: ${agentAResult.toString()}")
                                    else
                                        aasdk.Log.Trace("HXAgent installer execution returned null")
                                }
                            } else {
                                agentsFailed.add(thisMI.getIpAddress())
                            }
                        } else {
                            agentsFailed.add(thisMI.getIpAddress())
                        }
                    } else {
                        aasdk.Log.Warn("HXAgent not allowed on ${thisMI.getName()}")
                    }
                }
            } else {
                aasdk.Log.Error("Could not download all HXAgents.  DownloadResults: ${downloadsSuccessful.toString()}")
                agentsFailed=agentsRequested  //Nothing installed because we couldn't download ALL of the agent installer pkgs.
            }
        }

        Map<String, ArrayList<String>> returnResult = [:]
        returnResult.put("requested", agentsRequested)
        returnResult.put("eligible", agentsEligible)
        returnResult.put("installed", agentsInstalled)
        returnResult.put("failed", agentsFailed)
        return returnResult
    }

    public static boolean manageMachineTestMode(MachineInfo theMI, NRAgent nraAgent=null, aasdk=null) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method for agents}
            aasdk = AASDKService.getAASDK()
        }

        //For dev agents on windows, we need to allow untrusted drivers to be installed to accommodate its FeKern.sys that is self-signed
        if (theMI.getOs_type()==Constants.OSTYPE.WINDOWS &&
                !HXServerBase.serverUsesProdAgents(aasdk)) {
            try {
                //FutureBill:  secureboot needs to be off to enter test mode in modern Windows variants.
                // (theMI.getOs_version().getOrder() > Constants.OSVERSION.WIN10RS2.getOrder())
                // Verify secureboot is off - remember that secureboot may have been changed, so you can't trust the MachineInfo getSecureBoot()
                //      live secureboot check (result contains True):  powershell -ExecutionPolicy Unrestricted -Command "Confirm-SecureBootUEFI"

                if (nraAgent==null)
                    nraAgent = new NRAgent(aasdk, theMI, new NoOperation(theMI))  //Builds a limited functionality NRAgent to allow exec and reboot

                aasdk.Log.Info("HXAgentBase.manageMachineTestMode Setting test mode on machine ${theMI.getName()}")
                AResult bcdResult = nraAgent.executeAsync("bcdedit.exe -set TESTSIGNING ON", 600)
                if (bcdResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                    Thread.sleep(Constants.secondsToMilliseonds(10))
                    bcdResult = nraAgent.waitForExecuteAsync(bcdResult.getPID(), bcdResult.getStartTime(), 900)  //agent can take a long time to install!
                    if (bcdResult.getResultType() != Constants.RESULT_TYPE.SUCCESS) {
                        aasdk.Log.Error("HXAgentBase.manageMachineTestMode failed waiting for async execution to complete: ${bcdResult}")
                    } else if (bcdResult.getFinished()) {
                        nraAgent.reboot() //reboot required for agent to start properly and report in to the server - but it won't fall back to provisioning if soft boot fails!
                        Thread.sleep(Constants.secondsToMilliseonds(10))
                        if (!nraAgent.waitForNraToBeUp(300)) {  //Wait for the reboot to complete
                            aasdk.Log.Error("HXAgentBase.manageMachineTestMode error getting NRA after reboot of ${theMI.getName()}")
                            return false
                        }
                    } else {
                        aasdk.Log.Error("HXAgentBase.manageMachineTestMode failed to finish during async execution of bcdedit: ${bcdResult}")
                        return false
                    }
                } else {
                    aasdk.Log.Error("HXAgentBase.manageMachineTestMode failed starting async execution of bcdedit: ${bcdResult}")
                    return false
                }
            } catch (Exception ex) {
                m_aasdk.log.Error("HXAgentDev.doPreinstallForMachine threw an exception for ${theMI.getName()}", ex)
                return false
            }
        }

        return true
    }

}