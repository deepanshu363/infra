package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.DeploymentItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Credentials
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.remoting.SshJ
import com.mcafee.mis.aasdk.os.remoting.SshJProlog
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonParserType
import groovy.json.JsonSlurper
import groovy.util.slurpersupport.Node
import groovy.util.slurpersupport.NodeChild
import org.apache.http.Header

import static com.mcafee.mis.aasdk.common.http.ContentType.HTML
import static com.mcafee.mis.aasdk.common.http.ContentType.JSON
import static com.mcafee.mis.aasdk.common.http.ContentType.TEXT
import static com.mcafee.mis.aasdk.common.http.ContentType.URLENC

class FEServerBase extends AppServer {
    FEServerBase(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
        role = getServerRole()
    }

    //Static methods used by external entities to test "FE Server-ness" from contexts where we can't access non-static methods
    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static List<Constants.ROLE_TYPE> getFEServerRoles() {
        //If you add a derived class with a new role, you must add the role to this list!

        //I really don't like this solution, but the base needs to know roles for FEServerBase derived classes to answer this method call
        //I'd have addded a registration in the constructor, but derived class instances are not created in GetPodCredentials but we need roles for all the derived classes there
        //I'd have used reflection, but we don't include it in AASDK and crawling class hierarchies is a huge hack (worse than this)
        return [
                Constants.ROLE_TYPE.HXSERVER,
                Constants.ROLE_TYPE.NXSERVER,
                Constants.ROLE_TYPE.VXSERVER,
                Constants.ROLE_TYPE.CMSSERVER,
                Constants.ROLE_TYPE.EXSERVER
                //,Constants.ROLE_TYPE.STAGEDEVONLY   //For dev work, we need to report the STAGEDEVONLY role is FEServerBase derived.
        ]
    }

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static boolean isFEServerRole(Constants.ROLE_TYPE role) {
        return (role in getFEServerRoles())
    }


    //These getServer methods find the appserver class associated with the role and query the port/description from it
    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static String getServerDescriptionForRole(Constants.ROLE_TYPE role, Core aasdk) {
        String desc = getServerDescription() //just in case we don't find the role in the following code
        OSLayer.getMachinesByRole(role).each { Machine mach ->
            mach.getDeploymentItems().each {DeploymentItem di ->
                aasdk.Config.getAppLayerItemsByDeploymentItem(di).each { AppLayerItem ali ->
                    if (ali.roleType == role) {
                        String aliName = ali.getName()
                        Class c = (new Helper(aasdk.Log)).getClassForAppServer(aliName)
                        desc = c.getMethod("getServerDescription").invoke(null) as String
                    }
                }
            }
        }
        return desc
    }

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static int getServerPortForRole(Constants.ROLE_TYPE role, Core aasdk) {
        int port = getServerPort() //just in case we don't find the port in the following code
        OSLayer.getMachinesByRole(role).each { Machine mach ->
            mach.getDeploymentItems().each {DeploymentItem di ->
                aasdk.Config.getAppLayerItemsByDeploymentItem(di).each { AppLayerItem ali ->
                    if (ali.roleType == role) {
                        String aliName = ali.getName()
                        Class c = (new Helper(aasdk.Log)).getClassForAppServer(aliName)
                        port = c.getMethod("getServerPort").invoke(null) as int
                    }
                }
            }
        }
        return port
    }

    //The following AccessKey methods allow us to track each server role's (up to one each) restricted keys.
    //This allows entities like Machine and NRAgent to use FEServer methods that require those keys.
    private static Map<Constants.ROLE_TYPE, String> m_roleToAccessKeyMap = new HashMap<Constants.ROLE_TYPE, String>()
    protected static void setServerRoleAccessKey(Constants.ROLE_TYPE role, String accessKey) {
        m_roleToAccessKeyMap.put(role, accessKey)
    }
    protected static String getAccessKeyForRole(Constants.ROLE_TYPE role) {
        if (role in m_roleToAccessKeyMap.keySet())
            return m_roleToAccessKeyMap[role]

        return null
    }

    //The following method lets us query if there's an FEServer of a specific type in the pod and, if so,
    // determine if it's DEV licensed
    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static boolean isServerRoleDevLicensed(Constants.ROLE_TYPE role, Core aasdk=null) {
        if (!aasdk) { //get a core instance to use if this call is from the SDK versus the doInstall method
            aasdk = AASDKService.getAASDK()
        }
        Machine hxServerMachine = getServerMachine(role, aasdk)
        if (hxServerMachine!=null) {
            String[] cmds = ["show licenses"]
            String licenses=ExecuteCLICommandsByNRA(cmds, Constants.ROLE_TYPE.HXSERVER, hxServerMachine.getIPAddress(false), aasdk)
            return licenses.contains("Debugging features")  //We only have debug licenses for dev servers.  A hack, but there doesn't appear to be a better cli method for this.
        }
        return false
    }

    //FutureBill:  Update our creds in Constants and in CDAStuff! so we are using 'feserver' credentials that match for all FE Server types
    //For now, we are using HXServer's creds across all FEServer types.
    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static Constants.CREDENTIAL_TYPE getCredentialsType() { Constants.CREDENTIAL_TYPE.FESERVER }

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static SshJProlog getShellPrologForRole( Constants.ROLE_TYPE role ) {
        return getSshJShellProlog(getAccessKeyForRole(role))
    }
    /////////////////////
    //These methods MUST always be overridden in a derived class.
    /////////////////////

    protected Constants.ROLE_TYPE getServerRole() {return null}

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static String getServerDescription() { return "FireEye Server Base" }

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static int getServerPort() { return 0 }


    // This class returns a problem indicator (null) from these so they will trigger fail1ure if not overridden
    protected Map getCompoundKey() { return null } // override to call getGlobalResourceCompoundKey() or getDevLicenseCompoundKey()

    //Define our DTI environment.  You MUST override as appropriate for the FEServerBase derived class
    protected String getDefaultDTIServer() { return null }
    protected String getDefaultMILServer() { return null }

    /////////////////////
    //High probability of needing to be overridden in a FE Server derived class:
    /////////////////////

    //(HXServerBase needs to wait for many minutes at certain points, so it overrides these to sleep and log behavior)
    protected void waitForPostInstallReady(Machine oneMachine) {}  // called at the start of PostProvision
    protected void waitForPostConfigReady(Machine oneMachine) {}  //called after all config is complete

    /////////////////////
    //Medium probability of needing to be overridden in a FE Server derived class
    /////////////////////

    //(HXServerDev uses an override, for example, to set up dev license parameters)
    //No need to override for prod based FE Server derivatives
    protected Map<String, String> getDevLicenseParams(String customerId) { return null }

    protected String getInitialCLICommand(String machineName, String initialMachineDomain) {
        //Default initial CLI is:  "enable\nconfigure terminal\nhostname ${machineName}\nip dhcp send-hostname\nip dhcp hostname ${machineName+"."+initialMachineDomain}\nip domain-list ${initialMachineDomain}\nno interface ether1 zeroconf\ninterface ether1 dhcp\nssh server services file-transfer sftp enable\n"
        //allow per-server modification via userparams that start with the role name and a dot (i.e. HXSERVER.InitCLIDHCPOverride = "foobar ${machineName}.${machineDomain}")
        String initCLI="enable\nconfigure terminal\nhostname ${machineName}\n"  //These MUST always be the first initCLI commands!

        //Now look at the overrides available for various initCLI portions (with token substitution as appropriate)
        Map<String,String> subs = getServerSpecificOverrides(
                ["InitCLIDHCPOverride": "ip dhcp send-hostname\nip dhcp hostname ${machineName + "." + initialMachineDomain}\n",
                 "InitCLIDomainOverride": "ip domain-list ${initialMachineDomain}\n",
                 "initCLIInterfaceOverride": "no interface ether1 zeroconf\ninterface ether1 dhcp\n",
                 "initCLIExtra": ""] as Map<String,String>,
                ["MachineName": machineName,
                 "MachineDomain": initialMachineDomain] as Map<String,String>)

        initCLI += subs["InitCLIDHCPOverride"]
        initCLI += subs["InitCLIDomainOverride"]
        initCLI += subs["initCLIInterfaceOverride"]
        initCLI+="ssh server services file-transfer sftp enable\n"
        initCLI += subs["initCLIExtra"]

        m_aasdk.Log.Info("FEServerBase base InitialCLI is \"${initCLI}\"")
        return initCLI
    }

    protected boolean onPostConfigReady(Machine oneMachine) {
        m_aasdk.Log.Info("FE Server - Apply fenet setup for ${oneMachine.getName()}")
        boolean bSuccess = setUpFENet( oneMachine,
                m_aasdk.Config.getUserParamItem("xServerFENetServer"),  //FENet address used may be imposed by pbj (not presently implemented in eportal)
                m_aasdk.Config.getUserParamItem("xServerFENetMilServer")) //FENet MIL address used may be imposed by pbj (not presently implemented in eportal)
        if(!bSuccess) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "failed to set up fenet on FE Server machine ${oneMachine.getName()}")
        }
        return bSuccess
    }

    //You may need to override based on server variant (unlikely)
    @SuppressWarnings('GrMethodMayBeStatic')
    protected ArrayList<String> getFenetLicenseUpdateCommands() {
        return ["fenet license update", "fenet license update enable"]
    }

    //You may need to override based on server variant's content and metadata update requirements (unlikely)
    @SuppressWarnings('GrMethodMayBeStatic')
    protected ArrayList<String> getFenetContentUpdateCommands() {
        return ["fenet metadata refresh", "fenet security-content apply-update force"]
    }


    //You may need to override this to change how DTI is connected.  In practice, this is good for all FEServerBase variants
    @SuppressWarnings('GrMethodMayBeStatic')
    protected ArrayList<String> getFenetDtiCommands(String dtiServer, String dtiMilServer) {
        ArrayList<String> fenetCommands = new ArrayList<>()
        fenetCommands.add("fenet dti source type DTI address ${dtiServer} port 443")
        fenetCommands.add("fenet dti source type CDN address ${dtiServer} port 443")
        fenetCommands.add("fenet dti source default DTI")
        fenetCommands.add("fenet dti upload destination type DTI address ${dtiServer} port 443")
        fenetCommands.add("fenet dti upload destination default DTI")
        if (dtiMilServer) {
            fenetCommands.add("fenet dti mil service type DTI address ${dtiMilServer} port 443")
            fenetCommands.add("fenet dti mil service default DTI")
        }
        fenetCommands.add("fenet dti enrollment service type DTI address ${dtiServer} port 443")
        fenetCommands.add("fenet dti enrollment service default DTI")
        fenetCommands.add("fenet dti virtual service type DTI address ${dtiServer} port 443")
        fenetCommands.add("fenet dti virtual service default DTI")
        return fenetCommands
    }

    //You may need to override this to change how fenet is enabled.  In practice, this is good for all HXServer variants
    protected ArrayList<String> getFenetEnableCommands() {
        ArrayList<String> fenetCommands = new ArrayList<>()

        fenetCommands.add("no fenet lockdown enable")
        fenetCommands.add("fenet lockdown reset")
        fenetCommands.add("fenet proxy host ${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort().toString()}")
        fenetCommands.add("fenet proxy enable")
        fenetCommands.add("fenet enable")
        fenetCommands.add("fenet time sync")

        return fenetCommands
    }


    protected boolean setUpFENet(Machine machine, String dtiServer=null, String dtiMilServer=null) {
        boolean ret = false

        //The following block sets up DTI/fenet for the appliance.  DTI/fenet is used to get product updates, agents
        // modules, and to report status.
        m_aasdk.Log.Info("FEServer - Check if DTI should be configured")
        if(getDTISetupDisabled()) {
            m_aasdk.Log.Info("FEServer - DTI should NOT be configured")
            dtiServer = null
        } else if (dtiServer==null) {
            dtiServer = getDefaultDTIServer()
        }

        if (dtiMilServer==null) {
            dtiMilServer = getDefaultMILServer()
        }

        if (dtiServer) {  //mil server is optional, but we only work with fenet if there's a DTI server specified
            m_aasdk.Log.Info("FEServer - DTI should be configured")
            ArrayList<String> fenetCommands = getFenetDtiCommands(dtiServer, dtiMilServer)
            if(fenetCommands) {
                if(fenetCommands.size() > 0) {
                    fenetCommands.add("write memory")  //ensure our fenet settings stick through a reboot!
                    //Everything we want to send is cli
                    ret = (ExecuteCLIAsync(machine, fenetCommands) != null)
                } else {
                    m_aasdk.Log.Info("FEServer variant does not use DTI")
                }
            } else {
                m_aasdk.Log.Error("Could not retrieve fenet commands to connect FEServer to DTI!  DTI is not set up.")
            }

            if(ret) {
                fenetCommands = getFenetEnableCommands()
                if(fenetCommands) {
                    if(fenetCommands.size() > 0) {
                        fenetCommands.add("write memory")  //ensure our fenet settings stick through a reboot!
                        //Everything we want to send is cli
                        ret = (ExecuteCLIAsync(machine, fenetCommands) != null)
                    } else {
                        m_aasdk.Log.Info("FEServer variant does enable Fenet")
                    }
                } else {
                    m_aasdk.Log.Error("Could not retrieve fenet commands to enable fenet!  Fenet is not enabled.")
                }
            }

            if(ret) {
                fenetCommands = getFenetLicenseUpdateCommands()
                if(fenetCommands) {
                    if(fenetCommands.size() > 0) {
                        fenetCommands.add("write memory")  //ensure our fenet settings stick through a reboot!

                        //Everything we want to send is cli
                        ret = (ExecuteCLIAsync(machine, fenetCommands) != null)
                    } else {
                        m_aasdk.Log.Info("FEServer variant does not sync licenses with DTI.  Skipped license update")
                    }
                } else {
                    m_aasdk.Log.Warn("Could not retrieve fenet commands to update HXServer licenses!  Licenses won't be avaialble on this server.")
                }
            }

            if(ret) {
                fenetCommands = getFenetContentUpdateCommands()
                if(fenetCommands) {
                    if(fenetCommands.size() > 0) {
                        fenetCommands.add("write memory")  //ensure our fenet settings stick through a reboot!

                        //Everything we want to send is cli
                        ret = (ExecuteCLIAsync(machine, fenetCommands) != null)

                    } else {
                        m_aasdk.Log.Info("FEServer variant does not update DTI content.  Skipped metadata and content update")
                    }
                } else {
                    m_aasdk.Log.Warn("Could not retrieve fenet commands to update FEServer metadata and content!")
                }
            }
        } else {
            m_aasdk.Log.Info("FEServer variant does not use fenet or DTI.  Functionality may be limited!")
            ret=true
        }

        return ret
    }

    /////////////////////
    //Low probability of needing to be overridden in a FE Server derived class:
    /////////////////////

    //Used for fixup of initial CLI commands by userparams.  Use a default set and override as instructed by userparams.
    //  Substitue each override's ${} wrapped variables with tokens defined in the token map
    //Look at userparams for "${role.getId()}." prefixed userparams as specified in defaults map keyset.
    // If present, do variable token substitution on those userparam values and place in returned map.
    protected Map<String, String> getServerSpecificOverrides(Map<String,String> defaults, Map<String,String> tokens) {
        Map<String, String> mRet = new HashMap<String, String>()
        defaults.keySet().each { String key ->
            String roleKey = role.getId()+"."+key
            String override=m_aasdk.Config.getUserParamItem(roleKey)
            if (override!=null) {
                if (override.isAllWhitespace()) {
                    override = ""
                } else {
                    //Do token substitutions
                    for(String token in tokens.keySet()) {
                        //Unescape the string to undo escaping by ePortal.  overrides are escaped as userparams, so we unescape
                        //Then put the tokens[token] value in place of the ${token} literal if present
                        //noinspection RegExpRedundantEscape
                        override=override.replaceAll("\\\\n", "\n").replaceAll("\\\$\\{" + token + "\\}", tokens[token])
                    }
                    if (override.isAllWhitespace()){
                        override=""  //we never want a stand-alone \n or we can end up with an invalid \n\n in our initCLI
                    }
                    m_aasdk.Log.Info("FEServerBase.getServerSpecificOverrides ${roleKey} is ${override.replaceAll("\\n","\\\\n")}")
                }
                mRet.put(key, override)
            } else {
                mRet.put(key, defaults[key])  //if there's no corresponding userparam for this key, use the default value for the key
            }
        }
        return mRet
    }

    //See if we should stop building after simple provisioning
    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static boolean isRoleFullConfigurationDisabled(Constants.ROLE_TYPE role, Core aasdk) {
        //check userparams for server specific flag to indicate we should stop after initial provisioning (NO vmtoolsd or NRA!)
        String override=aasdk.Config.getUserParamItem(role.getId()+".FullConfigDisabled")
        return (override!=null && override.toLowerCase().contains('true'))
    }

    //See if should skip DTI setup/configuration while building the required server
    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static boolean isDTISetupDisabled(Constants.ROLE_TYPE role, Core aasdk) {
        //check userparams for server specific flag to indicate if we should stop setting up DTI
        String override=aasdk.Config.getUserParamItem(role.getId()+".disableDTISetup")
        if(override) {
            aasdk.Log.Info("isDTISetupDisabled: "+override.toString())
        }
        return (override!=null && override.toLowerCase().contains('true'))
    }

    protected boolean getFullConfigurationDisabled() {
        return isRoleFullConfigurationDisabled(role, m_aasdk)
    }

    protected boolean getDTISetupDisabled() {
        return isDTISetupDisabled(role, m_aasdk)
    }

    protected boolean verifyCompoundKey(Map compoundKey) {

        if(compoundKey != null) {
            if (compoundKey.containsKey("ID") && compoundKey.containsKey("keys") &&
                    compoundKey["keys"] instanceof Map &&
                    (compoundKey["keys"] as Map).containsKey("ActivationCode") &&
                    (compoundKey["keys"] as Map).containsKey("LK2-RESTRICTED_CMDS")) {
                m_aasdk.Log.Info("verifyCompoundKey: FE Compound Key Verified")
                return true
            } else {
                m_aasdk.Log.Error("verifyCompoundKey: FE Server Compound key missing critical fields!")
            }
        } else {
            m_aasdk.Log.Error("verifyCompoundKey: FE Server Compound key is null!")
        }
        return false
    }

    //  (HXServerDev uses an override to ensure the restricted commands license gets installed, for example)
    protected String completeInitialCLICommand(Map<String, Object> compoundKey, String cliCommands, boolean installRestrictedLicense) {
        if (compoundKey && compoundKey.containsKey("keys")) {
            for (String keyname in (compoundKey["keys"] as Map).keySet()) {
                Map<String, Object> keyvalue = compoundKey["keys"][keyname] as Map<String, Object>
                if ("key" in keyvalue.keySet()) {
                    String license = keyvalue["key"].toString()
                    if (keyname.toUpperCase()=="LK2-RESTRICTED_CMDS" && !installRestrictedLicense) {
                        //Ignore the restricted commands license here .
                    } else if (keyname.toUpperCase()=="HXLICENSE" || keyname.toUpperCase()=="ACTIVATIONCODE") {
                        //Ignore the activation code here.
                    } else {
                        m_aasdk.Log.Info("Installing FE Server key ${keyname} from compound key")
                        cliCommands += "license install ${license}\n"
                    }
                } else {
                    m_aasdk.Log.Error("Malformed FE Server key ${keyname}: ${keyvalue.toString()}")
                    return null
                }
            }
        } else {
            m_aasdk.Log.Error("Invalid compound key found for FE Server.")
            cliCommands=null
        }
        return cliCommands
    }

    /////////////////////
    //Very unlikely to need overriding due to generic behavior.
    /////////////////////

    boolean doInstall() {
        boolean overallSuccess=true
        m_aasdk.Log.Info("FE Server Install")

        //Before we do anything, make sure we're doing a full build of this server.
        //If we're doing an 'abbreviated' build, there's no NRA so we bypass all the steps except initial provisioning.
        if (getFullConfigurationDisabled()) {
            m_aasdk.Log.Info("FE Server doInstall() is being bypassed due to userparam ${role.getId()}.FullConfigDisabled being true")
            machineList.each { Machine oneMachine -> overallSuccess &= retryInitialProvision(oneMachine) }
            return overallSuccess
        }

        if(m_aasdk.Config.isOnPrem()) {
            overallSuccess = doCommonOnPremAppServerProvision(2)
            if(!overallSuccess) {
                addMachineListToFailedMachines()
            }
            m_aasdk.Log.Info("FE Server Install: ${overallSuccess}")
        } else {
            m_aasdk.Log.Warn("Skipping FE Server install, not available in this environment ${m_aasdk.Config.getPodType()}")
            overallSuccess = true
        }

        return overallSuccess
    }

    boolean doConfigure() {
        //Before we do anything, make sure we're doing a full build of this server.  Userparam "${role.getID()}.FullConfigDisabled"=="true" indicates an 'unconfigured' server.
        if (getFullConfigurationDisabled()) {
            m_aasdk.Log.Info("FE Server doConfigure() is being bypassed due to userparam ${role.getId()}.FullConfigDisabled being true")
            return true
        }

        m_aasdk.Log.Info("FE Server doConfigure()")
        boolean overallResult = true
        this.machineList.each {oneMachine->
            boolean bSuccess=false
            String timingName = "ConfigureAppServer ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                m_aasdk.Log.Info("FE Server - Set up NRA firewall rule...")

                AResult fwSetupResult = sendFEShellCommandsBySSH(oneMachine,
                        ["iptables -I INPUT 1 -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport ${Config.getNRAPort()} -j ACCEPT",
                         "iptables-save"])
                //FutureBill:  Why does fwSetupResult come back with exit code -1 when it works fine on the server??
                m_aasdk.Log.Trace("FE Server NRA firewall result:  ${fwSetupResult.ResultType.getId()}, exit code: ${fwSetupResult.exitCode}")
                bSuccess = (Constants.RESULT_TYPE.SUCCESS == fwSetupResult.ResultType)

                if (!bSuccess) {
                    m_aasdk.Log.Error("FE Server could not set up firewall rule for NRA!")
                } else {
                    m_aasdk.Log.Info("FE Server - Deploy NRA...")
                    bSuccess = deployNRA(oneMachine)
                    if(!bSuccess) {
                        m_aasdk.Log.Error("failed to deploy NRA. Returning early.")
                    } else {
                        //since we now have NRA running, we want the machine obj to stop using SFTP and start using NRAFiles for uploads/downloads
                        //  This allows us to avoid using restricted keys (or having to remember them) after NRA is up.
                        m_aasdk.Log.Info("FE Server - Releasing files interface so we can start using NRAFiles.")
                        oneMachine.resetFilesInterface()

                        m_aasdk.Log.Info("FE Server - Clean Up Machine...")
                        bSuccess = CleanUpMachine(oneMachine)
                        if (!bSuccess) {
                            m_aasdk.Log.Error("FE Server - failed to clean up the machine after NRA installation.")
                        } else {
                            waitForPostConfigReady(oneMachine)
                            bSuccess = onPostConfigReady(oneMachine)
                        }
                    }
                }
            } catch(Exception e){
                m_aasdk.Log.Error("Exception occured in FE Server doConfig(). Message: ${e.message}", e)
                bSuccess = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                if(!bSuccess) {
                    overallResult = false
                    addFailedMachine(oneMachine)
                }
                m_aasdk.Config.addMachineActivity("ConfigureAppServer", timingName, overallResult, oneMachine.getMachineInfo())
            }
        }
        return overallResult
    }

    protected boolean InitialProvision(Machine machine) {
        boolean wasProvisioned = false
        if(null == appLayer) {
            m_aasdk.Log.Error("Invalid argument, applayer = null")
            return false
        }

        String timingName = "ProvisionAppServer ${appLayerItem.name} ${machine.machineInfo.masterVM} ${machine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
        try {
            m_aasdk.Log.StartTiming(timingName)

            Machine ctrl = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0)

            String machineName = machine.getName()
            String machineFqdn = machine.getFqdn()
            String initialMachineDomain = ctrl.getDomain()
            String initialMachineFqdn = machineName+"."+initialMachineDomain
            m_aasdk.Log.Info("InitialProvision of ${machineName}")
            m_aasdk.Log.Info("Initial fqdn:  ${initialMachineFqdn}")
            if (machineFqdn.compareToIgnoreCase(initialMachineFqdn)!=0) {
                m_aasdk.Log.Info("Will change fqdn to ${machineFqdn} after configuration")
            }

            Map<String, Object> compoundKey = getCompoundKey()
            if (!verifyCompoundKey(compoundKey)) {
                m_aasdk.Log.Error("Invalid Compound Key for FE Server provisioning!")
                return false
            }

            String activationCode = getActivationCode(compoundKey)
            if (!activationCode) {
                m_aasdk.Log.Error("FE Server activation code is null or empty!")
                return false
            }

            String restrictedCmdLic = getRestrictedCommandsKey(compoundKey)
            if (!restrictedCmdLic) {
                m_aasdk.Log.Warn("FE Server restricted commands license not found!")
                //return false
                //It's OK if we don't have a restricted license.  We may see SSH _shell failures later, though...
            }
            setServerRoleAccessKey(role, restrictedCmdLic)

            String cliCommands=getInitialCLICommand(machineName, initialMachineDomain)
            if (cliCommands==null) {
                return false
            }
            m_aasdk.Log.Debug("FEServerBase starting InitialCLI is \"${cliCommands}\"")

            cliCommands = completeInitialCLICommand(compoundKey, cliCommands, false)  //assume we don't install restricted key and let derived class insist otherwise
            if (cliCommands==null) {
                return false
            }

            //commented out so we don't reveal the secret license keys in the logs
            //m_aasdk.Log.Debug("FEServerBase final InitialCLI is:\n ${cliCommands}")

            Credential feServerCreds = m_aasdk.Config.getCredentials(getCredentialsType())

            Map<String, String> ovaPropertiesMap = new HashMap<String, String>()
            ovaPropertiesMap.put("reset_admin_password", feServerCreds.password)
            ovaPropertiesMap.put("cli_cmds_init", Base64.getEncoder().encodeToString((cliCommands).getBytes("UTF-8")))
            ovaPropertiesMap.put("activation_code", activationCode)

            String ovfFile = null
            String ovfPath = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(this.appLayerItem), "${this.appLayerItem.getPath()}_ova")
            File ovaFolder = new File(ovfPath)
            if( !ovaFolder.exists() ) {
                m_aasdk.Log.Info("ovf path ${ovfPath} doesn't exist.  Creating it.")
                ovaFolder.mkdirs()
            }
            else {
                File[] ovfFiles = ovaFolder.listFiles(new FilenameFilter()
                {
                    @SuppressWarnings('GrUnnecessaryPublicModifier')
                    public boolean accept(File dir, String name)
                    {
                        return name.endsWith(".ovf")
                    }
                })
                if (ovfFiles.length > 0)
                    ovfFile = ovfFiles[0].getAbsolutePath()
            }

            if(ovfFile != null) {
                m_aasdk.Log.Info("ovf file found.  Skipping unzip.")
            } else {
                String ovaPath = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(this.appLayerItem), this.appLayerItem.getPath())
                m_aasdk.Log.Info("unzipping ${ovaPath} to ${ovfPath}")
                if(!ctrl.unzip(ovaPath,ovfPath,false)){
                    m_aasdk.Log.Error("failed to unzip FE Server ova.")
                    Helper.safeDeleteDir(ovaFolder)
                    return false
                }

                File[] ovfFiles = ovaFolder.listFiles(new FilenameFilter()
                {
                    @SuppressWarnings('GrUnnecessaryPublicModifier')
                    public boolean accept(File dir, String name)
                    {
                        return name.endsWith(".ovf")
                    }
                })
                if (ovfFiles.length > 0) {
                    ovfFile = ovfFiles[0].getAbsolutePath()
                } else {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Unable to find FE Server OVF files in ${ovfPath}")
                    return false
                }
            }

            m_aasdk.Log.Info("found ovf file ${ovfFile} in folder ${ovfPath}")


            //Provision the machine using the ovf and properties
            wasProvisioned = machine.provisionMachineWithOva(ovfFile, ovaPropertiesMap, Constants.minutesToSeconds(60))
            if (wasProvisioned) {
                //Only delete the unzipped ova files if provisioning succeeded.
                // This will speed things up for failure cases by skipping the unzip on a retry
                Helper.safeDeleteDir(ovaFolder)
            }
        } catch(Exception e){
            m_aasdk.Log.Error("Exception occured in FE Server doConfig(). Message: ${e.message}", e)
            wasProvisioned = false
        } finally {
            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("ProvisionAppServer", timingName, wasProvisioned, machine.getMachineInfo())
        }

        m_aasdk.Log.Info("InitialProvision of ${machine}: ${wasProvisioned}")
        return wasProvisioned
    }

    protected boolean deployNRA(Machine machine) {
        return appLayer.getOSLayer().deployNRA(machine)
    }

    protected boolean ManageVMToolsD( Machine machine ) {
        String vmToolsDSource = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "FEServer")
        String vmToolsDDest = "/"+Helper.joinPathsEx(Constants.OSTYPE.LINUX, "var", "home", "root", "cda")

        if (!machine.uploadFile(vmToolsDSource, vmToolsDDest, "VMTOOLSD")) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "FEServerBase::ManageVMToolsD could not copy VMTOOLSD script to FEServer", machine.getName())
            return false
        }

        ArrayList<String> sshCommands = new ArrayList<>()
        sshCommands.add("chmod +x ${vmToolsDDest}/VMTOOLSD && chown root:root ${vmToolsDDest}/VMTOOLSD")
        //FXServers have a read-only filesystem that can be circumvented via a remount as rw.  There's a service that will try to stop us, remount each time the filesystem is changed.
        //Note that /var/home/root is not read-only, so the chmod and chown, above, are not at risk.
        sshCommands.add("(mount -o remount,rw /) &&(cp -f ${vmToolsDDest}/VMTOOLSD /etc/init.d/VMTOOLSD)")  //parens required because mount does some horrible things if commands are not scoped explicitly (FE Server bug)
        sshCommands.add("(mount -o remount,rw /) &&(chkconfig --add VMTOOLSD)")  //The remount, above, could have theoretically been repaired by the FE Server before the chkconfig call!
        sshCommands.add("service VMTOOLSD start")
        AResult shc = sendFEShellCommandsBySSH(machine, sshCommands)
        if (shc==null || !shc.getSuccess()) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, "FEServerBase::ManageVMToolsD could not start VMToolsD on FEServer", machine.getName())
            return false
        }
        return true
    }

    boolean PostProvision(Machine machine) {
        boolean success = false

        m_aasdk.Log.Info("FE Server PostProvision")
        waitForPostInstallReady(machine)

        //Figure out what the temporary fqdn is, since we set up FE Server with the controllers domain to help locate it
        String fqdn = machine.getName()+"."+appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0).getDomain()

        // get IP address of the FEServer via DNS
        int feipRetries = 10
        int feipRetryDelaySec = 60
        while ( feipRetries >= 0 && !success) {

            try {
                m_aasdk.Log.Info("FE Server fqdn is presently ${fqdn}")
                //TODO:  Clear the DNS cache on the local machine so getByName won't return a cached entry.
                // This only comes up during debug, but it happens a lot - an old server's DNS resolution is polluting this query
                InetAddress address = InetAddress.getByName(fqdn)
                String feServerIp = address.getHostAddress()
                m_aasdk.Log.Debug("Got FE IP address via DNS:  ${fqdn} -> ${feServerIp}. Check if its a valid IPv4 addr.")
                if(m_aasdk.Config.isValidIpv4Address(feServerIp)) {
                    m_aasdk.Log.Info("Got FE IP address via DNS:  ${fqdn} -> ${feServerIp}")
                    success = machine.setIPAddress(feServerIp)
                    if (!success) {
                        m_aasdk.Log.Warn("Could not set FE Server machine IP address:  ${fqdn} -> ${feServerIp}")
                    } else {
                        success = ManageVMToolsD(machine)
                        if (!success) {
                            m_aasdk.Log.Warn("Could not provision vmtoolsd on FE Server at ${fqdn}")
                        } else {
                            success = machine.getProvision().waitForGuestOperationsReady(300)
                            if (!success) {
                                m_aasdk.Log.Warn("Could not find vmtoolsd running on FE Server:  ${fqdn} -> ${feServerIp}")
                            }
                        }
                    }
                } else {
                    m_aasdk.Log.Warn("Failed to find FE Server IP address via DNS for ${fqdn}")
                }
            }
            catch(Exception ignore) {
                m_aasdk.Log.Warn("Exception resolving FE Server IP via DNS (${fqdn}) or provisioning VMToolsD")
                m_aasdk.Log.Trace("Exception resolving FE Server IP via DNS (${fqdn}) or provisioning VMToolsD", ignore)
                success=false  //There was a possibility that we got success true from a call above, but then catch an exception
            }

            if (!success) {
                feipRetries -= 1
                if(feipRetries >= 0) {
                    m_aasdk.Log.Info("Retrying FE Server IP resolution and vmtoolsd provisioning after ${feipRetryDelaySec} second")
                    Thread.sleep(Constants.secondsToMilliseonds(feipRetryDelaySec))
                } else {
                    m_aasdk.Log.Error("FE Server IP resolution via DNS and/or vmtoolsd provisioning failed!")
                }
            }
        }

        return success
    }

    protected boolean setServerHostnameAndDomain(Machine machine) {
        m_aasdk.Log.Info("FE Server setting hostname=${machine.getFqdn()} and domain ${machine.getDomain()}")
        //Everything we want to send is cli
        AResult shc = sendFECLICommandsBySSH(machine,
                    ["ip dhcp hostname ${machine.getFqdn()}",
                    "ip domain-list ${machine.getDomain()}",
                    "write memory"])  // commit all our hard work...
        return (shc!=null && shc.getSuccess())
    }

    protected boolean setApiAdminUser(Machine machine) {
        m_aasdk.Log.Info("FE Server setting up API Admin user")
        Credential serverCreds = m_aasdk.Config.getCredentials(getCredentialsType())
        AResult shc = sendFECLICommandsBySSH(machine,
                        ["username api_admin password ${serverCreds.getPassword()}",
                         "write memory"])
        return (shc!=null && shc.getSuccess())
    }

    protected boolean CleanUpMachine(Machine machine) {

        ArrayList<Machine> adServers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)

        // For AD pods, set the hostname all over again, since we use the base domain to initialize the machine in provisioning
        // For non-AD pods, everything is already correct.
        if (adServers != null && adServers.size() > 0) {
            if(setServerHostnameAndDomain(machine)) {
                //Add our DNS info to the AD server
                String adRegisterCmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -command \"Add-DnsServerResourceRecordA -Name '${machine.getName()}' -ZoneName '${machine.getDomain()}' -IPv4Address '${machine.getIPAddress()}'\""
                m_aasdk.Log.Info("Executing \"${adRegisterCmd}\" to register FEServer (${machine.getRole().getId()}) on ActiveDirectory DNS")
                AResult adRegResult = adServers[0].execute(adRegisterCmd, 30, true)
                if(Constants.RESULT_TYPE.SUCCESS != adRegResult.ResultType || adRegResult.exitCode != 0) {
                    m_aasdk.Log.Error("FEServer registration with AD server failed")
                    return false
                }
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, "FEServer in AD Pod failed to set up hostname and domain")
                return false
            }
        }

        //There needs to be an api_admin user with known password when we work with the API, later.
        if (!setApiAdminUser(machine)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"FEServer api_admin account setup failed")
            return false
        }

        return true
    }

    protected String getActivationCode(Map<String, Object> compoundKey) {
        if (compoundKey && compoundKey.containsKey("keys")) {
            for (String keyname in (compoundKey["keys"] as Map).keySet()) {
                Map<String, Object> keyvalue = compoundKey["keys"][keyname] as Map<String, Object>
                if ("key" in keyvalue.keySet()) {
                    if(keyname.toUpperCase() == "ACTIVATIONCODE") {
                        return keyvalue["key"].toString()
                    }
                }
            }
        } else {
            m_aasdk.Log.Error("Invalid compound key found for FE Server.")
        }
        return null
    }

    @SuppressWarnings('GrMethodMayBeStatic')
    private String getRestrictedCommandsKey(Map<String, Object> compoundKey) {
        if (compoundKey && compoundKey.containsKey("keys")) {
            for (String keyname in (compoundKey["keys"] as Map).keySet()) {
                Map<String, Object> keyvalue = compoundKey["keys"][keyname] as Map<String, Object>
                if ("key" in keyvalue.keySet()) {
                    if(keyname.toUpperCase() == "LK2-RESTRICTED_CMDS") {
                        m_aasdk.Log.Info("FE restricted license identified and extracted from compoundKey")
                        return keyvalue["key"].toString()
                    }
                }
            }
        } else {
            m_aasdk.Log.Error("Invalid compound key found for FE Server.")
        }
        return null
    }

    @SuppressWarnings('GrMethodMayBeStatic')
    protected String getCDADefault(String cdaDefaultName, boolean cdaDefaultEncrypted=false, defValue=null) {
        String cdaDefault = null
        CDA cda = new CDA (m_aasdk)

        if (cda.cdaDefaultKeyExists(cdaDefaultName))
            cdaDefault = cda.downloadCDADefault(cdaDefaultName, cdaDefaultEncrypted)

        if(cdaDefault == null || cdaDefault.isEmpty())
            cdaDefault = defValue

        return cdaDefault
    }

    ///////////////////////////
    // Utility methods for use whenever we need to use SSH to communicate with the server
    //////////////////////////

    @SuppressWarnings('GrMethodMayBeStatic')
    protected AResult sendFECommandsBySSH(String ipAddr, ArrayList<String> sshCommands, SshJProlog prologHandler) {
        AResult toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "sendFECommandsBySSH response error", "sendFECommandsBySSH has response error.")

        Credential sshCreds = m_aasdk.Config.getCredentials(getCredentialsType())
        SshJ ssh = new SshJ(ipAddr, sshCreds.getUsername(), sshCreds.getPassword(), m_aasdk)
        ssh.setPrologHandler(prologHandler)  //This ensures we are running on the bare metal cli or _shell, dependig on the prolog

        Enumeration cmdEnum = Collections.enumeration(sshCommands)
        while(cmdEnum.hasMoreElements()) {
            String sshCommand = cmdEnum.nextElement()
            toReturn = ssh.execute(sshCommand)
            if (!toReturn.getSuccess()) {
                //if(theRes.resultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, "failed to execute ${sshCommand}")
                break
            } else {
                //m_aasdk.Log.Info("STDOUT: ${theRes.result}")
            }
            //Thread.sleep(Constants.secondsToMilliseonds(5))
        }
        return toReturn
    }

    protected AResult sendFEShellCommandsBySSH(Machine oneMachine, ArrayList<String> sshShellCommands) {
        return sendFECommandsBySSH(oneMachine.getIPAddress(false), sshShellCommands, getShellPrologForRole(oneMachine.getRole()))
    }
    protected AResult sendFECLICommandsBySSH(Machine oneMachine, ArrayList<String> sshCLICommands) {
        return sendFECommandsBySSH(oneMachine.getIPAddress(false), sshCLICommands, getSshJConfigProlog())
    }

    static SshJProlog getSshJShellProlog(Object context=null) {
        return (new SshJProlog(context) {
            AResult prologHandler(Core core, BufferedWriter stdout, BufferedReader stdin) {
                AResult toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "FEServer Shell PrologHandler has response error", "FEServer Shell PrologHandler has response error.")

                Thread.sleep(1000)
                String line = stdin.readLine()
                while(line != null && !line.contains("Last login") && !line.contains("End User License Agreement") && !line.contains("FireEye representative.") && !line.contains("Trellix representative.")) {
                    //output+=line+"\r\n"
                    core.Log.Debug(line)
                    line = stdin.readLine()
                }
                Thread.sleep(1000)
                if(line != null) {
                    //output += line+"\r\n"
                    core.Log.Info(line)
                    Thread.sleep(50000)
                    line = stdin.readLine()
                    core.Log.Info(line)
                    
                    if(!line.contains("Last login") && !line.contains("Trellix Command Line Interface")) {  //If not "Last login", then this is a first-time setup and we have extra work.
                        Thread.sleep(1000)
                        stdout.write("yes\r\n") //.getBytes())
                        stdout.flush()
                        line = stdin.readLine()
                        core.Log.Debug(line)
                        while(line != null && !line.contains('for initial configuration?') && !line.contains("Trellix Command Line Interface")) {
                            core.Log.Debug(line)
                            line = stdin.readLine()
                        }
                        if(line != null) {
                            core.Log.Debug(line)
                        }
                        //Thread.sleep(1000)
                        stdout.write("no\r\n") //.getBytes())
                        stdout.flush()
                        //Thread.sleep(1000)
                        line = stdin.readLine()
                        while(line != null && !line.contains('Launching CLI...')  && !line.contains("Unrecognized command")) {
                            //output += line+"\r\n"
                            core.Log.Debug(line)
                            line = stdin.readLine()
                        }
                        if(line != null) {
                            //output += line+"\r\n"
                            core.Log.Debug(line)

                        }
                    }
                }
                if(line != null) {
                    stdout.write("en\n")
                    stdout.flush()
                    stdout.write("_shell\n")
                    stdout.flush()
                    line = stdin.readLine()
                    while(line != null && !line.contains("# _shell")) {
                        core.Log.Debug(line)
                        line = stdin.readLine()
                    }
                    if(line != null) {
                        if(context) {  //Only submit the restricted license if we have it
                            core.Log.Debug(line)
                            stdout.write("${context.toString()}\r\n")  // pass in the restricted license key
                            stdout.flush()
                            line = stdin.readLine()
                            while(line != null && !line.contains("License key:")) {
                                //core.Log.Debug(line)  //Never show our restricted commands key interactions
                                line = stdin.readLine()
                            }
                        }

                        if(line != null) {
                            //core.Log.Debug(line) //Never show our restricted commands key interactions
                            stdout.write("\r\n")
                            // Make sure we see a real command prompt from the shell when we readln
                            stdout.flush()
                            line = stdin.readLine()
                        }
                        while(line != null && !line.contains("[admin@") && !line.contains("Permission denied.")) {
                            //core.Log.Debug(line) //Never show our restricted commands key interactions
                            line = stdin.readLine()
                        }
                    }
                }


                if(line != null) {
                    core.Log.Debug(line)
                    if(!line.contains("[admin@")) {
                        core.Log.Error("FEServer RESTRICTED_CMDS License Key error:  ${line}")
                        toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "FEServer shell PrologHandler permission denied", line)
                    } else {
                        toReturn = new AResult(Constants.RESULT_TYPE.SUCCESS, "FEServer shell PrologHandler success", "FEServer shell PrologHandler success")
                    }
                }

                return toReturn
            }
        })
    }

    static SshJProlog getSshJConfigProlog(Object context=null ){
        return (new SshJProlog(context) {
            AResult prologHandler(Core core, BufferedWriter stdout, BufferedReader stdin) {
                AResult toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "FEServer Config PrologHandler has response error", "FEServer Config PrologHandler has response error.")

                Thread.sleep(1000)
                String line = stdin.readLine()
                while(line != null && !line.contains("Last login")) {
                    //output+=line+"\r\n"
                    core.Log.Debug(line)
                    line = stdin.readLine()
                }
                if(line != null) {
                    //output += line+"\r\n"
                    core.Log.Debug(line)
                    stdout.write("en\n")
                    stdout.flush()
                    stdout.write("co t\n")
                    stdout.flush()
                    stdout.write("\r\n")  // make sure we see a full config command line for our readline
                    stdout.flush()
                    line = stdin.readLine()
                    while(line != null && !line.contains("(config) #") && !line.contains("Unrecognized")) {
                        core.Log.Debug(line)
                        line = stdin.readLine()
                    }
                }
                if (line != null) {
                    core.Log.Debug(line)
                    toReturn = new AResult(Constants.RESULT_TYPE.SUCCESS, "FEServer Config PrologHandler success", "FEServer Config PrologHandler success")
                }

                return toReturn
            }
        })
    }

    //The following are utility methods for derived classes to get various compound key types
    protected Map getGlobalResourceCompoundKey(String globalResourceName) {
        List<Map<String,String>> globalResources = this.appLayerItem.getGlobalResources()
        if (globalResources) {
            Map<String, String> feServerCompoundLicense = globalResources.find {it["ResourceName"] == globalResourceName}
            if(feServerCompoundLicense != null) {
                String resourceName = feServerCompoundLicense["ResourceName"]
                String resourceVal = feServerCompoundLicense["Value"]
                m_aasdk.Log.Debug("Global Resource encrypted value for ${resourceName}=${resourceVal}")
                if(resourceName == globalResourceName) {
                    m_aasdk.Log.Info("Parsing ${globalResourceName} GlobalResource compound key")
                    JsonSlurper jslurp = new JsonSlurper().setType(JsonParserType.LAX)
                    if(jslurp != null) {
                        String decryptedVal = Credentials.decodeStuff(resourceVal)
                        def compoundKey = jslurp.parseText(decryptedVal)
                        if(compoundKey instanceof Map) {
                            Map ckMap = compoundKey as Map
                            if (ckMap.containsKey("ID") && ckMap.containsKey("keys") &&
                                    ckMap["keys"] instanceof Map) {
                                Map ckMapInnerKeys = ckMap["keys"] as Map
                                //Ensure the minimum set of inner keys are present!
                                //FutureBill:  Remove allowance for HXLicense when we fix our globalResources keys to use ActivationCode
                                if ((ckMapInnerKeys.containsKey("HXLicense") || ckMapInnerKeys.containsKey("ActivationCode")) &&
                                        ckMapInnerKeys.containsKey("LK2-RESTRICTED_CMDS")) {
                                    //Remove renewable keys so we only have appliance ID, activation code, and (if present) restricted commads
                                    //Since we are prod HX, our keys are managed by fenet/DTI using our appliance ID and activation code.
                                    //During the fenet section of setup, we'll ask for the remaining keys to be applied
                                    ArrayList<String> keysToRemove = new ArrayList<String>()
                                    for (String innerKeyName in ckMapInnerKeys.keySet())
                                        if (!(innerKeyName in ["HXLicense", "ActivationCode", "LK2-RESTRICTED_CMDS"]))
                                            keysToRemove.add(innerKeyName)
                                    for (String innerKeyName in keysToRemove)
                                        ckMapInnerKeys.remove(innerKeyName)

                                    //Removed for security reasons....we can't reveal our keys in the log!
                                    //m_aasdk.Log.Info("Trimmed compound keys: ${ckMap.toString()}")

                                    //Return the slimmed down keyset
                                    return (ckMap)
                                } else {
                                    m_aasdk.Log.Error("getCompoundKey: Decrypted compound key 'keys' map does not contain all necessary keys")
                                }
                            } else {
                                m_aasdk.Log.Error("getCompoundKey: Decrypted compound key root does not contain all necessary fields")
                            }
                        } else {
                            m_aasdk.Log.Error("getCompoundKey: Error using JsonSlurper to parse compound key to a map")
                        }
                    } else {
                        m_aasdk.Log.Error("getCompoundKey: Error creating JsonSlurper with LAX  type in FEServerBase::getCompoundKey")
                    }
                } else {
                    m_aasdk.Log.Error("getCompoundKey: Missing AppLayerItem GlobalResources item named ${globalResourceName}")
                }
            } else {
                //This may be a dev or beta server.  We are in the wrong code for this server!
                m_aasdk.Log.Error("failed to find FE license keys in globalResources.  FEServerBase type may be wrong!")
            }
        } else {
            //Very very bad.  No globalresources in AppLayerItem
            m_aasdk.Log.Error("getCompoundKey: globalResources not found on AppLayerItem!")
        }
        return null

    }

    protected static final String DEV_LICENSE_SERVER_URL = "https://fe-lic-gen.eng.fireeye.com/cgi-bin/license_gen.py"
    protected static final String FESERVER_DEV_LICENSE_CUSTOMER_ID = "185038683000"  //Customer ID in fe-lic-gen.eng.fireeye.com for CDA service acct.
    protected Map getDevLicenseCompoundKey() {
        m_aasdk.Log.Info("getDevLicenseCompoundKey:  contacting fe dev license server to acquire licenses.")
        //Return value.  null if error.  Map of keys if successful
        Map<String, Object> compoundKey = null
        try {
            //Create a RestClient that uses the proxy so we can traverse it to fe-lic-gen.eng.fireeye.com
            //Note that we need to ignore ssl cert in this case, since internal routing within CDA causes a mismatch.
            //Use secure credentials store to get fireeye service account creds.
            String proxyHost = m_aasdk.Config.getInternalProxy()
            int proxyPort = m_aasdk.Config.getInternalProxyPort()
            RestClient client = new RestClient(DEV_LICENSE_SERVER_URL, proxyHost, proxyPort, "http", true)

            Credential feCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.FIREEYE)
            client.auth.basic(feCreds.getUsername(), feCreds.getPassword())

            //Add body parameter to post, containing the map of parameter names:values presently in the URL
            // This is a utility method, so we need to get the params from our derived class
            Map bodyUrlEncParams = getDevLicenseParams(FESERVER_DEV_LICENSE_CUSTOMER_ID)

            //Do the rest call to get licenses based on params in header
            client.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("postToDevLicenseServer:  POST response error = ${resp.statusLine.statusCode}")
            }
            client.post(requestContentType:URLENC, body:bodyUrlEncParams, contentType: HTML) {getresp, NodeChild html ->
                m_aasdk.Log.Trace("postToDevLicenseServer:  POST response = ${getresp.statusLine.statusCode}")
                m_aasdk.Log.Trace(html.toString())
                if(getresp.statusLine.statusCode == 200) {
                    try {
                        //See comments at end of this file to see an example response and the object we build from it.
                        Node htmlBody = html.childNodes().find({it.name.toUpperCase()=="BODY"}) as Node
                        if (htmlBody && htmlBody.children().size() > 5) {
                            m_aasdk.Log.Info("postToDevLicenseServer:  Fe dev license server responded with keys")
                            compoundKey = new HashMap<String, Object>()
                            List<String> bodyText = htmlBody.localText()
                            if (bodyText && bodyText.size()>=3) {
                                compoundKey.put("ID", bodyText[1].split(":")[1].trim())
                                compoundKey.put("keys", new HashMap<String, Object>())
                                (compoundKey["keys"] as Map<String, Object>).put("ActivationCode",["key":bodyText[0].split(":")[1].trim()])
                            }
                            Node htmlTable = htmlBody.children()[5]  //BAD to use a number, here, but it's not clear how to nav the HTML otherwise.
                            if (htmlTable) {
                                htmlTable = htmlTable.childNodes().find({it.name.toUpperCase()=="CENTER"}) as Node
                                if (htmlTable) {
                                    htmlTable = htmlTable.childNodes().find({it.name.toUpperCase()=="TABLE"}) as Node
                                    if (htmlTable) {
                                        htmlTable = htmlTable.childNodes().find({it.name.toUpperCase()=="TBODY"}) as Node
                                        if (htmlTable) {
                                            htmlTable = htmlTable.childNodes().find({it.name.toUpperCase()=="TR"}) as Node
                                            if (htmlTable) {
                                                htmlTable = htmlTable.childNodes().find({it.name.toUpperCase()=="TD"}) as Node
                                                if (htmlTable) {
                                                    m_aasdk.Log.Info("postToDevLicenseServer:  Fe dev license keys extracted")

                                                    htmlTable.childNodes().findAll({it.name=="P"}).each{htmlLicense->
                                                        String thisKey = (htmlLicense as Node).children()[0].toString()
                                                        thisKey = thisKey.substring("license install ".length()).trim()  //get past the leading text
                                                        //key name name is first part of key split on a dash, followed by a 4 digit alphanumeric, followed by a dash.
                                                        String keyName = thisKey.split("-[a-zA-Z0-9]{4}-")[0]
                                                        (compoundKey["keys"] as Map<String, Object>).put(keyName, new HashMap<String, Object>())
                                                        ((compoundKey["keys"] as Map<String, Object>)[keyName] as Map<String, Object>).put("key",thisKey)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } catch (Exception ex) {
                        m_aasdk.Log.Error("postToDevLicenseServer:  Exception parsing response", ex)

                    } catch (Throwable th) {
                        m_aasdk.Log.Error("postToDevLicenseServer:  Throwable caught while parsing response: ${th.getMessage()}")
                    }
                } else {
                    m_aasdk.Log.Error("postToDevLicenseServer:  Unexpected response to dev license server POST to ${DEV_LICENSE_SERVER_URL}")
                }
            }
        } catch (t) {
            m_aasdk.Log.Error("postToDevLicenseServer:  Exception on POST to ${DEV_LICENSE_SERVER_URL}", t)
        }

        return compoundKey
    }

    ///////////////////////////
    // Execution of CLI commands by via NRA and the FEServer's CLI command line app.
    // Bypasses SSH, so they're faster, but can only be used after initial config
    //////////////////////////

    @SuppressWarnings('GrMethodMayBeStatic')
    protected String ExecuteCLIAsync(Machine machine, String[] cmds) {
        boolean hadError=false
        String ret = ""
        for (String cmd in cmds) {
            m_aasdk.Log.Info("FEServerBase.ExecuteCLIAsync executing ${cmd}")
            AResult ares = machine.execute("/opt/tms/bin/cli -m config -t \"" + cmd + "\"", 300, false, 2, true)
            if (ares!=null) {
                if (ares.ResultType==Constants.RESULT_TYPE.SUCCESS) {
                    String out = ares.getStdOut()
                    if (out) {
                        m_aasdk.Log.Info("FEServerBase.ExecuteCLIAsync got response: ${out}")
                        ret = "${ret}${cmd}\r\n${out}\r\n"
                    } else if (out.isEmpty() || out.isAllWhitespace()) {
                        m_aasdk.Log.Trace("FEServerBase.ExecuteCLIAsync got empty response")
                        ret = "${ret}${cmd}\r\n\r\n"
                    } else {
                        m_aasdk.Log.Info("FEServerBase.ExecuteCLIAsync got no response for executeAsync")
                        ret = "${ret}${cmd}\r\n<STDOUT WAS NULL>\r\n"
                        hadError=false
                    }
                } else {
                    m_aasdk.Log.Error("FEServerBase.ExecuteCLIAsync got !SUCCESS for executeAsync")
                    ret = "${ret}${cmd}\r\n<NRA EXECUTEASYNC FAILURE ${ares.ResultType.getId()}>\r\n"
                    hadError=true
                }
            } else {
                m_aasdk.Log.Error("FEServerBase.ExecuteCLIAsync got null ARESULT for executeAsync")
                ret = "${ret}${cmd}\r\n<NRA EXECUTEASYNC NULL RESPONSE>\r\n"
                hadError=true
            }
        }

        if (ret) {
            m_aasdk.Log.Trace("FEServerBase.ExecuteCLIAsync session info: ${ret}")
        }
        return hadError? null:ret
    }

    protected String ExecuteCLIAsync(Machine machine, List<String> cmds) {
        return ExecuteCLIAsync(machine, cmds.toArray() as String[])
    }


    ///////////////////////////
    // Static utility methods for use in situations where we don't have a full app layer available or are operating on a foreign server (not in the local pod)
    //////////////////////////

    //Note that an IP is expected, here.  If null, we will look up the ip
    protected static String ExecuteCLICommandsByNRA(String[] cmds, Constants.ROLE_TYPE targetRole=null,  String targetIp=null, Core aasdk=null) {
        if (!aasdk)
            aasdk = AASDKService.getAASDK()

        if (targetRole!=null && !targetIp)
            targetIp=getServerIPAddress(targetRole, aasdk)

        String ret=""
        boolean failed=false
        try {
            //TODO: Will have to change this to getServerFQDN instead of using the IP addr if they get to testing this product on an IPv6 only machine
            RestClient client = new RestClient("http://${targetIp}:9092/v1.0/execute")
            for(String cmd in cmds) {
                if(!failed) {
                    String clicmd = "/opt/tms/bin/cli -m config -t \"" + cmd + "\""
                    aasdk.Log.Info("Executing ${targetIp} cli command via NRA: ${clicmd}")

                    client.post(contentType: TEXT, body: clicmd) {resp, reader ->
                        if(resp.statusLine.statusCode == 200) {
                            aasdk.Log.Trace("cli NRA command ${cmd} was successful")

                            List<String> outlines = reader.readLines()
                            String out = outlines.join("\r\n")
                            aasdk.Log.Debug(out)
                            ret = "${ret}${cmd}\r\n${out}\r\n"
                        } else {
                            aasdk.Log.Error("cli NRA command response code ${resp.statusLine.statusCode} ${resp.statusLine.toString()}")
                            aasdk.Log.Error(reader)
                            failed=true
                        }
                    }
                }
            }
        } catch(Throwable t) {
            aasdk.Log.Error("Unexpected error: ${t.getMessage()}")
            failed=true
        }

        if (failed) {
            aasdk.Log.Error("Failed CLI command sequence:\r\n${ret}")
            ret = null
        }

        return ret
    }

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static Machine getServerMachine(Constants.ROLE_TYPE roleToGet, Core aasdk=null) {
        if (!aasdk)
            aasdk = AASDKService.getAASDK()

        Machine server = null
        aasdk.Log.Trace("getServerMachine called for FEServerBase role ${roleToGet.id}")

        ArrayList<Machine> machines = OSLayer.getMachinesByRole(roleToGet)  //AASDKService.getOSLayer() will return null if we are within app layer installer context...
        if(machines && machines.size() > 0) {
            server = machines[0]
            aasdk.Log.Trace("getServerMachine: Machine for role ${roleToGet.id} found at ${server.getFqdn()}")
        } else {
            aasdk.Log.Warn("getServerMachine: Machine for role ${roleToGet.id} not found")
        }

        return server
    }

    @SuppressWarnings('GrUnnecessaryPublicModifier')
    public static String getServerIPAddress(Constants.ROLE_TYPE roleToGet, Core aasdk=null) {
        if (!aasdk)
            aasdk = AASDKService.getAASDK()

        String serverIPAddress = null
        Machine server = getServerMachine(roleToGet, aasdk)
        if(server != null) {
            serverIPAddress = server.getIPAddress()
            if (Config.isValidIpv4Address(serverIPAddress))
                aasdk.Log.Trace("getServerIPAddress: ${server.getRole().id} IP address found: ${serverIPAddress}")
            else {
                aasdk.Log.Error("getServerIPAddress: ${server.getRole().id} IP address not valid: ${serverIPAddress}")
                serverIPAddress = null
            }
        } else {
            aasdk.Log.Error("getServerIPAddress: FE server machine with role ${roleToGet.id} not found")
        }

        return serverIPAddress
    }

    protected static String getWebUIAuthenticityToken(Constants.ROLE_TYPE serverRole, Core aasdk=null) {
        if (!aasdk)
            aasdk = AASDKService.getAASDK()

        String tok = null
        aasdk.Log.Trace("FEServerBase.getWebUIAuthenticityToken() called for server role ${serverRole.name()}")

        String serverIPAddress = getServerIPAddress(serverRole, aasdk)
        if (Config.isValidIpv4Address(serverIPAddress)) {
            String tokenUrl = "https://" + serverIPAddress + ":${getServerPortForRole(serverRole, aasdk)}//login/login"
            String tokenName = "csrf-token"
            aasdk.Log.Trace("getWebUIAuthenticityToken:  GET url ${tokenUrl} to get authenticity_token named ${tokenName}")

            try {
                RestClient client = new RestClient(tokenUrl, true)
                client.handler.failure = {resp, reader ->
                    aasdk.Log.Error("getWebUIAuthenticityToken:  GET response error ${tokenUrl} = ${resp.statusLine.statusCode}")
                }
                client.get(contentType: HTML) {getresp, NodeChild html ->
                    aasdk.Log.Trace("getWebUIAuthenticityToken:  GET response to ${tokenUrl} = ${getresp.statusLine.statusCode}")
                    if(getresp.statusLine.statusCode == 200) {
                        try {
                            Node htmlHead = html.childNodes().find({
                                it.name=="HEAD"
                            }) as Node
                            List<Node> metas = htmlHead.childNodes().findAll({
                                it.name=="META"
                            })
                            Node csrf = metas.find({
                                it.attributes()["name"] =="csrf-token"
                            })
                            tok = csrf.attributes()["content"]

                            if(tok)
                                aasdk.Log.Trace("getWebUIAuthenticityToken: Found authenticity token ${tokenName} = ${tok}")
                            else
                                aasdk.Log.Error("getWebUIAuthenticityToken: Could not find token named ${tokenName}")
                        } catch(Exception ex) {
                            aasdk.Log.Error("getWebUIAuthenticityToken:  Exception parsing ${tokenUrl} response", ex)

                        } catch(Throwable th) {
                            aasdk.Log.Error("getWebUIAuthenticityToken:  Exception parsing ${tokenUrl} response: ${th.getMessage()}")
                        }
                    } else {
                        aasdk.Log.Error("getWebUIAuthenticityToken:  Unexpected response to GET ${tokenUrl}")
                    }
                }
            } catch(Throwable th) {
                aasdk.Log.Error("getWebUIAuthenticityToken:  Exception on GET to ${tokenUrl}: ${th.getMessage()}")
            }
        } else {
            aasdk.Log.Error("getWebUIAuthenticityToken:  HXServer IP Address could not be found")
        }

        return tok
    }

    protected static ArrayList<String> getWebUILoginCookies(Constants.ROLE_TYPE serverRole, String csrfToken, Core aasdk=null) {
        if (!aasdk)
            aasdk = AASDKService.getAASDK()
        ArrayList<String> loginCookies = null //return value.  null if error

        aasdk.Log.Trace("FEServerBase.getWebUILoginCookies called for FEServer role ${serverRole.name()}")
        try {
            //FutureBill:  Isolate this URL as it will be different for other FE servers
            String url = "https://${getServerIPAddress(serverRole, aasdk)}:${getServerPortForRole(serverRole, aasdk)}/login/login"
            RestClient client = new RestClient(url, true)

            Credential serverCreds = aasdk.Config.getCredentials(getCredentialsType())
            String auth = "{\"auth_method\": \"password\", \"data\": {\"username\": \"${serverCreds.getUsername()}\", \"password\": \"${serverCreds.getPassword()}\"}}"

            client.headers = ["X-CSRF-Param": "authenticity_token", "X-CSRF-Token": csrfToken]
            //"Content-Type": JSON.toString()
            client.handler.failure = {resp, reader ->
                aasdk.Log.Error("FEServerBase.getWebUILoginCookies:  login POST response error ${url} = ${resp.statusLine.statusCode}")
            }
            client.post(contentType: JSON, body: auth) {getresp, respData ->
                aasdk.Log.Trace("FEServerBase.getWebUILoginCookies: login POST response to ${url} = ${getresp.statusLine.statusCode}")
                if(getresp.statusLine.statusCode == 200 || getresp.statusLine.statusCode == 203) {
                    try {
                        Header[] respHeaders = getresp.getAllHeaders()
                        if(respHeaders && respHeaders.size() > 0) {
                            loginCookies = new ArrayList<String>()
                            for(Header hdr in respHeaders) {
                                if(hdr.getName().toLowerCase() == "Set-Cookie".toLowerCase()) {
                                    String fullCookie = hdr.getValue()
                                    aasdk.Log.Trace("FEServerBase.getWebUILoginCookies: login POST found Set-Cookie header: ${fullCookie}")

                                    String[] splitCookie = fullCookie.split(";")
                                    if(splitCookie && splitCookie.size() > 0) {
                                        loginCookies.add(splitCookie[0])
                                        aasdk.Log.Trace("FEServerBase.getWebUILoginCookies: login POST cookie found ${splitCookie[0]}")
                                    }
                                }
                            }
                        }
                    } catch(Throwable th) {
                        aasdk.Log.Error("FEServerBase.getWebUILoginCookies:  Exception parsing FEServer login GET results. ${th.getMessage()}")
                    }
                } else {
                    aasdk.Log.Error("FEServerBase.getWebUILoginCookies:  Unexpected response to agent download GET")
                }
            }
        } catch(Throwable th) {
            aasdk.Log.Warn("FEServerBase.getWebUILoginCookies:  Exception on GET to download agent. ${th.getMessage()}")
        }

        return loginCookies
    }

}

/////////////////////////
//The following comments show an example of what we return from the getDevLicenseCompoundKey method
//and an example of what the dev license server returns from a dev key request(POST)
/////////////////////////

/*
Example compound key return value (shown as JSON.  Compound key returned in equivalent Map representation):

    {
    "ID":"99999999999",
    "keys":{
        "ActivationCode":{
            "key":"AC2-redacted"
            },
        "LK2-FIREEYE_APPLIANCE":{
            "key":"LK2-FIREEYE_APPLIANCE-redacted"
            },
        "LK2-FIREEYE_SUPPORT":{
            "key":"LK2-FIREEYE_SUPPORT-redacted"
            },
        "LK2-HX_ADVANCED":{
            "key":"LK2-HX_ADVANCED-redacted"
            },
        "LK2-CONTENT_UPDATES":{
            "key":"LK2-CONTENT_UPDATES-redacted"
            },
        "LK2-RESTRICTED_CMDS":{
            "key":"LK2-RESTRICTED_CMDS-redacted"
            }
        }
    }

Example response from FireEye dev license server:  HTML needs to be parsed to extract licenses:

    <HTML>
    <HEAD>
    </HEAD>
    <BODY>
    Activation Code:  AC2-{REDACTED}
    <br>Appliance ID:  8636226DBD21
    <br>Customer ID:  901499800
    <pre>
    Download URL: <a href=https://fenet1.fireeye.com/fenet/fetch/devel/ova/OVA_HX_FireEyeHX2502V target="_blank">https://fenet1.fireeye.com/fenet/fetch/devel/ova/OVA_HX_FireEyeHX2502V</a>
    Config URL: <a href=http://fe-lic-Gen.eng.fireeye.com/cgi-bin/license_gen.py?Appliance_Type=Virtual_Appliances&VA_Product_Type=VA_HX&Create_New_VA=y&VA_HX_Max_EndPoints=1000&VA_HX_Appliance_Role=master&VA_HX_Customer_ID=901499800&VA_HX_Helix_Tier=0&VA_HX_Content_Mode=3&VA_HX_Appliance_ID=8636226DBD21&VA_HX_Advanced_Mode=y&DEBUG=0 target="_blank">http://fe-lic-Gen.eng.fireeye.com/cgi-bin/license_gen.py?Appliance_Type=Virtual_Appliances&VA_Product_Type=VA_HX&Create_New_VA=y&VA_HX_Max_EndPoints=1000&VA_HX_Appliance_Role=master&VA_HX_Customer_ID=901499800&VA_HX_Helix_Tier=0&VA_HX_Content_Mode=3&VA_HX_Appliance_ID=8636226DBD21&VA_HX_Advanced_Mode=y&DEBUG=0</a>
    # Adding licenses to LDAP on vps2 for license activation use
    <center> <table width=70% border=1 cellpadding=10><caption> Licenses  </caption> <tr><td>
    <p> license install LK2-HX_ADVANCED-{REDACTED}

    <p> license install LK2-FIREEYE_APPLIANCE-{REDACTED}

    <p> license install LK2-MD_ACCESS-{REDACTED}

    <p> license install LK2-CONTENT_UPDATES-{REDACTED}

    <p> license install LK2-FIREEYE_SUPPORT-{REDACTED}

    <p> license install LK2-RESTRICTED_CMDS-{REDACTED}

    <p> license install LK2-DEBUG-{REDACTED}

    </td></tr></table><br><br>
    <center> <table width=70% border=1 cellpadding=10><caption> Commands used </caption> <tr><td>
    <p>/opt/fireeye-6.3/bin/fe-genlicense -F .LK_FIREEYE_SECRET_MAGIC_INT_UNLIM -f 16 -P HX  -m 8636226DBD21 -M FireEyeHX2502V
    <p>/opt/fireeye-6.3/bin/fe-genlicense  -F .LK_FIREEYE_SECRET_MAGIC_INT_UNLIM -f 4 --cust-name 'svc-cda-fireeye@fireeye.com' -a 20 -m 8636226DBD21 --max-endpoints 1000 --appliance-role master --cust-id 901499800 -M FireEyeHX2502V
    <p>/opt/fireeye-6.3/bin/fe-genlicense -F .LK_FIREEYE_SECRET_MAGIC_INT_UNLIM -f 13 -m 8636226DBD21 -M FireEyeHX2502V
    <p>/opt/fireeye-6.3/bin/fe-genlicense -F .LK_FIREEYE_SECRET_MAGIC_INT_UNLIM -f 6  -S all -m 8636226DBD21 -M FireEyeHX2502V
    <p>/opt/fireeye-6.3/bin/fe-genlicense  -F .LK_FIREEYE_SECRET_MAGIC_INT_UNLIM -f 7 -m 8636226DBD21 -M FireEyeHX2502V
    <p>/opt/fireeye-6.3/bin/fe-genlicense  -F .LK_FIREEYE_SECRET_MAGIC_INT_UNLIM -f 1 -m 8636226DBD21 -M FireEyeHX2502V
    <p>/opt/fireeye-6.3/bin/fe-genlicense  -F .LK_FIREEYE_SECRET_MAGIC_INT_UNLIM -f 11 -m 8636226DBD21 -M FireEyeHX2502V
    </td></tr></table><br><br>
    </BODY>
    </HTML>
 */
