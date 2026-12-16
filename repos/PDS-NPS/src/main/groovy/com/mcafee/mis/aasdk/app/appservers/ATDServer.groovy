package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommand
import com.mcafee.mis.aasdk.common.AASDKHTTPBuilder
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.remoting.SshJ
import groovyx.net.http.HTTPBuilder
import groovyx.net.http.HttpResponseException
import net.schmizz.sshj.connection.channel.direct.Session
import org.apache.http.HttpEntity
import org.apache.http.HttpResponse
import org.apache.http.client.methods.HttpPost
import org.apache.http.conn.ConnectTimeoutException
import org.apache.http.entity.mime.content.FileBody
import org.apache.http.impl.client.HttpClients
import org.apache.http.ssl.SSLContextBuilder
import org.apache.http.entity.mime.content.StringBody
import org.apache.http.entity.mime.MultipartEntityBuilder
import org.apache.http.impl.client.CloseableHttpClient
import org.apache.http.conn.ssl.*

import static groovyx.net.http.ContentType.JSON
import static groovyx.net.http.Method.DELETE
import static groovyx.net.http.Method.GET
import static groovyx.net.http.Method.POST

import javax.net.ssl.*

class ATDServer extends AppServer {

    private Machine m_ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
    private String m_auth = "admin:admin".bytes.encodeBase64().toString()
    private String m_sessionUserAuth = ""
    private String m_baseLicenseUrl = "https://tislicense02.${m_aasdk.Config.getEntsecDomain()}/download/"
    private Proxy m_proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(appLayer.getConfig().getInternalProxy(), appLayer.getConfig().getInternalProxyPort()))

    private static final String ATD_VM_IMAGE_CACHE_PATH = "/Artifacts/ATD_VM_Image/1/0/0"

    private static final String ATD_DBCERT_IMAGENAME = "atdpatch_dbCerts.msu"
    private static final String ATD_ADMIN_INSTALLER_FOLDER = "/vedata/temp/atdadmin"

    private static final String ATD_VM_IMAGE_TEMP_FOLDER = "/tmp/ATD"
    private static final String ATD_VM_IMAGE_DEST_FOLDER = "/vedata/images/customer-original"
    private static final String ATD_VM_IMAGE_NAME = "win7sp1x64.zip"

    ATDServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
        role = Constants.ROLE_TYPE.ATDSERVER
    }

    boolean Install() {
        boolean overallSuccess = true
        if(m_aasdk.Config.isOnPrem()) {
            m_aasdk.Log.Info("ATD Install")
            if(appLayerItem.name.toLowerCase() == "atdserver" || appLayerItem.name.toLowerCase() == "atd_install" ) {
                this.machineList.each {oneMachine ->
                    this.writeAutoInstConf(oneMachine, m_ePOMachine)
                    if(!modifyATDIso(oneMachine)){
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY,"Unable to modify ATD ISO")
                        overallSuccess &= false
                        return
                    }
                }
                overallSuccess = doCommonOnPremAppServerProvision(2)
                int elapsedTime = 0
                int maxTime = 600
                int sleepTime = 15
                this.machineList.each {oneMachine ->
                    while(!oneMachine.isIdle() && elapsedTime < maxTime) {
                        m_aasdk.Log.Debug("sleeping ${sleepTime} waiting for system to be idle after System MSU installation: (${elapsedTime})")
                        elapsedTime += sleepTime
                        Thread.sleep(15000)
                    }
                    if(!(elapsedTime < maxTime)) {
                        overallSuccess &= false
                        return
                    }
                    oneMachine.getProvision().waitForGuestOperationsReady(300)
                }
            } else {
                overallSuccess &= doCommonOnPremAppServerProvision(2)
            }

            if(!overallSuccess) {
               addMachineListToFailedMachines()
            }
            return overallSuccess
        } else{
            m_aasdk.Log.Warn("Skipping ATD Server Install(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        m_aasdk.Log.Info("ATD Install: ${overallSuccess}")
        return overallSuccess
    }

    boolean doConfigure() {
        boolean overallSuccess

        //we have two different "Configure" methods since there are two different ATD BLS projects;  The legacy project pulls from the fileshare and the newest
        //pulls from Artifactory.    Each of these require different methods of configuration since the ISO's from artifactory allow for a method of dropping
        //and answer file in the ISO and the ATD System MSU.   This automation is not allowed in older versions so we will need to support both ATD projects
        //until the older versions are EOL'ed.
        if(appLayerItem.name.toLowerCase() == "atdserver" || appLayerItem.name.toLowerCase() == "atd_install") {
            overallSuccess = configureATDServer()
        } else {
            overallSuccess = configureATD()
        }

        if(!overallSuccess) {
            addMachineListToFailedMachines()
        }
        return overallSuccess
    }

    private static SshJ getSshJWitRetries(Machine target, int retries=14, int retryDelaySec=120) {
        m_aasdk.Log.Trace("starting SshJ connection to: IP:  ${target.getIPAddress()} ")
        SshJ ssh = null
        int sshRetryDelayMSec = Constants.secondsToMilliseonds(retryDelaySec)
        while (ssh==null && retries>=0) {
            try {
                ssh = new SshJ(target.getIPAddress(), 'root', m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootPassword(), m_aasdk, 2222)
                //it's possible the ATD intall is not complete and the root password has not been changed yet, this occurs after a final reboot
                if(!ssh || !ssh.tryConnect()) {
                    m_aasdk.Log.Trace("SSHJ tryConnect failure.  Retrying if reries remain")
                    ssh = null
                    retries--
                }
            } catch (e) {
                m_aasdk.Log.Error("Exception setting up SSH connection to ATD", e)
            }

            if (retries >= 0) {
                m_aasdk.Log.Info ("Retrying SSH connection to ATD in ${sshRetryDelayMSec} msec (retries remaining=${retries})")
                Thread.sleep(sshRetryDelayMSec)
            }
        }

        return ssh
    }

    boolean configureATDServer(){
        boolean overallSuccess = true
        AResult result

        m_aasdk.Log.Info("configureATDServer()")
        machineList.each {oneMachine ->
            String timingName = "ConfigureAppServer ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                WaitForIpAddresses(oneMachine)

                SshJ ssh = getSshJWitRetries(oneMachine)
                if (ssh == null) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "Failed to establish SSH connection to ${oneMachine.getName()}", oneMachine.getName())
                }

                String firewallCommand = "sed -i \'/--dport 2222 -j ACCEPT/a iptables -A INPUT -m state --state NEW -i eth+ -m tcp -p tcp --dport ${m_aasdk.Config.getNRAPort()} -j ACCEPT\' /opt/amas/scripts/ipfw.sh"
                AResult firewallResult = ssh.execute(firewallCommand, false)
                if (Constants.RESULT_TYPE.SUCCESS != firewallResult.ResultType) {
                    m_aasdk.Log.Error("Failure setting ATD firewall rules to allow NRA: ${firewallResult}")
                    m_aasdk.Log.Info("Retrying set of ATD firewall rules to allow NRA: ${firewallResult}")
                    Thread.sleep(1000)
                    firewallResult = ssh.execute(firewallCommand, false)
                }
                if (Constants.RESULT_TYPE.SUCCESS != firewallResult.ResultType) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${firewallCommand} using SSHJ", oneMachine.getName())
                } else {
                    m_aasdk.Log.Trace("Firewall rule to allow NRA inserted into /opt/amas/scripts/ipfw.sh")
                }

                Boolean firewallDisabled = false
                firewallCommand = "/bin/systemctl restart ipfw"
                firewallResult = ssh.execute(firewallCommand, false)
                if (Constants.RESULT_TYPE.SUCCESS != firewallResult.ResultType) {
                    m_aasdk.Log.Warn("Restarting firewall failed the first time: ${firewallCommand}  Response: ${firewallResult}")

                    //Do not FATAL here, since we have a workaround by turning off the firewall, applying a patch, and turning firewall back on after configuration
                    //m_aasdk.Log.Error("Second try failure executing ${firewallCommand} using SSHJ, Response: ${firewallResult}")
                    m_aasdk.Log.Info("Disabling firewall until after onPremAppServerConfigure and dbCerts patch installation")
                    Thread.sleep(1000)
                    firewallResult = ssh.execute("/bin/systemctl stop ipfw", false)
                    firewallDisabled = (Constants.RESULT_TYPE.SUCCESS == firewallResult.ResultType)
                    if (firewallDisabled) {
                        m_aasdk.Log.Info("ATD firewall disabled, Response: ${firewallResult}")
                    } else {
                        m_aasdk.Log.Error("Failure to disable ATD firewall using SSHJ, Response: ${firewallResult}")
                    }
                }

                Boolean retVal = onPremAppServerConfigure(this.getClass().getSimpleName(), oneMachine)
                if(!retVal) {
                    m_aasdk.Log.Error("Error in onPremAppServerConfigure(). Returning early.")
                    overallSuccess = false
                    return false
                }

                //We need to ensure a pw change isn't pending before installing the patch (if any).
                // We're going to install the patch if the firewall was left disabled
                ArrayList<String> commands = new ArrayList<String>()
                commands.add("rm /vedata/amas/settings/admin-password-not-reset")
                commands.add("rm /vedata/amas/settings/cliadmin-password-not-reset")
                if(!m_aasdk.Helper.compareVersions(appLayerItem.version, "5.2.0")) {
                    commands.add("touch /vedata/amas/settings/eula-setting-not-reset")
                }
                commands.each {
                    result = oneMachine.execute(it.toString(),120)
                    if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                        m_aasdk.Log.Error("Unable to: ${it.toString()}")
                        overallSuccess = false
                        return false
                    }
                }

                if (firewallDisabled) {
                    // Since the firewall was turned off, it must not have been startable.
                    // This implies we need to install the dbCerts patch stored on the cache.
                    // Note that we needed to wait for NRA to be installed and running before we can install the patch.
                    m_aasdk.Log.Info("ATD Firewall was disabled due to cert bug.  Installing ATD dbCerts patch")
                    if (ApplyPatchAndRestart(oneMachine, ATD_VM_IMAGE_CACHE_PATH, ATD_DBCERT_IMAGENAME, ATD_ADMIN_INSTALLER_FOLDER)) {
                        m_aasdk.Log.Info("Starting ATD firewall after patch application")

                        ssh = getSshJWitRetries(oneMachine)  //Reestablish ssh after possible reboot
                        firewallCommand = "/bin/systemctl start ipfw"
                        firewallResult = ssh.execute(firewallCommand, false)
                        firewallDisabled = (Constants.RESULT_TYPE.SUCCESS != firewallResult.ResultType)
                        if(!firewallDisabled) {
                            m_aasdk.Log.Info("ATD firewall successfully started after applying dbCerts patch")
                            m_aasdk.Log.Debug("Firewall successful '${firewallCommand}' results:  ${firewallResult}")
                        } else {
                            m_aasdk.Log.Warn("Failure restarting firewall failed after applying dbCerts patch+reboot: ${firewallCommand}  Response: ${firewallResult}")
                        }
                    } else {
                        m_aasdk.Log.Error("ATDServer is running without an active firewall and with expired certificates!")
                    }
                }

                //All done with patches and firewalls and all that....Move on to configuring ATD's behavior.
                if (!RemoteGetFileFromCache(oneMachine, ATD_VM_IMAGE_CACHE_PATH, ATD_VM_IMAGE_NAME,
                                            ATD_VM_IMAGE_TEMP_FOLDER, ATD_VM_IMAGE_DEST_FOLDER)) {
                    m_aasdk.Log.Error("Download and unzip of VM Image from cache failed")
                    overallSuccess = false
                    return false
                }

                //Configure ePO settings , vm creation, and analyzer create
                String atdBaseUrl = "https://${oneMachine.getIPAddress()}/php"
                if(LogInWebSession(atdBaseUrl)) {
                    m_aasdk.Log.Info("Setting ePO configuration for ATD")
                    if(!SetEpoConfiguration(atdBaseUrl)) {
                        m_aasdk.Log.Error("Failed to set ePO configuration for ATD")
                        overallSuccess = false
                        return false
                    }
                    m_aasdk.Log.Info("Creating new ATD VM's")
                    if(!CreateNewVm(atdBaseUrl)) {
                        m_aasdk.Log.Error("Failed to create new ATD VM's")
                        overallSuccess = false
                        return false
                    }
                    m_aasdk.Log.Info("Create new ATD analyzer profile")
                    if(!CreateNewAnalyzerProfile(atdBaseUrl)) {
                        m_aasdk.Log.Error("Failed to create new ATD analyzer profile")
                        overallSuccess = false
                        return false
                    }
                    m_aasdk.Log.Info("Update ATD admin user profile")
                    if(!UpdateAdminProfile(atdBaseUrl)) {
                        m_aasdk.Log.Error("Failed to update ATD admin user profile")
                        overallSuccess = false
                        return false
                    }
                    LogOutWebSession(atdBaseUrl)
                } else {
                    m_aasdk.Log.Error("Unable to login to ATD via rest call")
                    overallSuccess = false
                    return false
                }
                m_aasdk.Log.Info("ATD Server VM Creation and Configuration Completed")

                //set TIE Policy in ePO
                Credential atdWebCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATDWeb)
                EPORemoteCommand epoRemoteCommand = new EPORemoteCommand(m_aasdk)
                AResult remoteResult = epoRemoteCommand.SetATDServerInTIEPolicy(oneMachine.getIPAddress(), atdWebCreds.getUsername(), atdWebCreds.getPassword())
                if(remoteResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Debug("Unable to set ePO Policy for TIE, but we will continue on")
                }

                String atdVersion = this.appLayerItem.productVersion
                overallSuccess = applyLicense(oneMachine, atdVersion)
            } catch(Exception e){
                m_aasdk.Log.Error("Exception occured in ATDServer configuration. Message: ${e.message}", e)
                overallSuccess = false
                return false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("ProvisionAppServer", timingName, overallSuccess, oneMachine.machineInfo, appLayerItem)
            }
        }
        m_aasdk.Log.Info("configureATDServer: ${overallSuccess}")
        return overallSuccess
    }

    private static boolean ApplyPatchAndRestart(Machine theMachine, String patchCachePath, String patchFileName, String patchInstallerFolder) {
        boolean overallSuccess = false

        if (RemoteGetFileFromCache(theMachine, patchCachePath, patchFileName, patchInstallerFolder, null)) {
            m_aasdk.Log.Info("${patchFileName} patch for ATD downloaded from cache.  Applying it now (this could take 10 minutes)")
            SshJ ssh
            try {
                ssh = getSshJWitRetries(theMachine)
                if (ssh) {
                    try {
                        m_aasdk.Log.Trace("ssh abstraction acquired for patch application")
                        if (ssh.getSshClient()) {
                            m_aasdk.Log.Trace("SshClient object reacquired for patch application")

                            ssh.setConnectTimeout(Constants.secondsToMilliseonds(300))

                            Session sshSession = ssh.startSession()
                            sshSession.allocateDefaultPTY()
                            Session.Shell shellSession = sshSession.startShell()

                            OutputStream outstream = shellSession.getOutputStream()
                            BufferedWriter stdout = new BufferedWriter(new OutputStreamWriter(outstream))
                            InputStream instream = shellSession.getInputStream()
                            BufferedReader stdin = new BufferedReader(new InputStreamReader(instream))

                            stdout.write("matdcli\n")  // start the ATD CLI app and feed it the patch install command
                            stdout.flush()

                            //cli won't respond if we send data right away.  Give it a chance to start.
                            Thread.sleep(Constants.secondsToMilliseonds(10))
                            stdout.write("install msu ${patchFileName}\n")  // Start the patch
                            stdout.flush()

                            // Get as much output as we can for logging.
                            String line = stdin.readLine()
                            //Sometimes, we get a null back here because ATD becomes unresponsive before we read
                            while(line) {
                                m_aasdk.Log.Info("Patch Output:  ${line}")
                                line = stdin.readLine()
                                //loop and print all output.  Warning:  This will hang and timeout after maxConnectionSec seconds.
                            }
                            //Wait to allow the patch to complete before reboot!
                            Thread.sleep(Constants.secondsToMilliseonds(Constants.minutesToSeconds(3)))
                            m_aasdk.Log.Info("ATD patch using matdcli to apply ${patchFileName} completed successfully")

                            //I'm not sure how to verify the patch at this point.
                            // For dbCerts patch, we know it works if the firewall can be turned back on later.
                            overallSuccess=true
                        } else {
                            m_aasdk.Log.Error("SSH Client was not available.  Patch can not be applied!")
                        }
                    } catch (Exception e) {
                        m_aasdk.Log.Info("Exception applying ATD patch via ssh. This may be due to timeout or patch app reboot:  ${e.toString()}")
                    }
                }

                if (overallSuccess) {
                    m_aasdk.Log.Info("ATD patch applied.  Waiting for NRA to ensure we're live")

                    overallSuccess = theMachine.waitForNra()
                    if(overallSuccess) {
                        m_aasdk.Log.Info("NRA running after ATD applied")
                    } else {
                        m_aasdk.Log.Warn("NRA not available after patch application")
                    }
                    m_aasdk.Log.Info("Rebooting after patch application")
                    overallSuccess = theMachine.rebootAndWaitForNra()
                    if(overallSuccess) {
                        m_aasdk.Log.Info("NRA has been verified active after post-patch reboot")
                    } else {
                        m_aasdk.Log.Error("ATD non-responsive after post-patch reboot!")
                        //ATD is dead.  No response after reboot!
                    }
                }
            } catch(e) {
                m_aasdk.Log.Error("Caught exception in ATD patch process: ${e.toString()}")
            }
        } else {
            m_aasdk.Log.Error("Download of patch file ${patchFileName} from cache path ${patchCachePath} failed")
        }

        return overallSuccess
    }


    private static boolean RemoteGetFileFromCache(Machine oneMachine, String cachePath, String imageName,
                                                  String targetDest, String unzipFolder=null, int maxAttempts = 5){
        m_aasdk.Log.Info("RemoteGetFileFromCache():  Image copy/unzip of ${imageName} from cache at ${cachePath} to ${targetDest}")

        String appCachePath = m_aasdk.Config.getCaasFQDNEx(m_aasdk.Config.getJqmFqdn(), oneMachine.machineInfo.ipStack).replace('\\','/') // this will be /10.17.178.32/CDA-Artifacts"
        ArrayList<String> cachePathSplit = appCachePath?.split('/')
        Credential cacheCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE)
        String fullCachePath = "${cachePathSplit[2]}:${cachePath}/${imageName}"

        int attempts = 1
        boolean uploadSuccess = false
        while(attempts < maxAttempts && !uploadSuccess) {
            ArrayList<String> cmds = new ArrayList<String>()
            cmds.add("rm -rf ${targetDest}")
            cmds.add("mkdir ${targetDest}")
            cmds.each {
                m_aasdk.Log.Trace("executing command ${it}")
                AResult cmdRes = oneMachine.execute(it,600)
                if(cmdRes.ResultType != Constants.RESULT_TYPE.SUCCESS){
                    m_aasdk.Log.Warn("failed to execute command ${it} on ${oneMachine.name}")
                    //Let this go.  It's not critical.  ATD appears to puke on an rm -rf command when the target doesn't exist.
                }
            }

            m_aasdk.Log.Info("Starting image copy from ${fullCachePath} to ${targetDest}.")
            String cmd = "sshpass -p ${cacheCreds.password} rsync -avzhe \"ssh -o StrictHostKeyChecking=no\" ${cacheCreds.username}@${fullCachePath} ${targetDest}"
            AResult cmdRes = oneMachine.execute(cmd,1800)
            if(cmdRes.ResultType == Constants.RESULT_TYPE.SUCCESS && cmdRes.result.toString().contains('total size is') ){
                m_aasdk.Log.Info("Image at ${fullCachePath} successfully copied to ${targetDest}.")
                if (unzipFolder) {
                    cmdRes = oneMachine.execute("unzip ${targetDest}/${imageName} -d ${unzipFolder}/", 1800, false)
                    if(cmdRes.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Warn("unzip of ${imageName} to ${unzipFolder} failed.  attempt ${attempts} of ${maxAttempts}")
                        attempts++
                        Thread.sleep(Constants.minutesToMilliseconds(1))
                    } else {
                        m_aasdk.Log.Info("Unzip of ${targetDest}/${imageName} to ${unzipFolder} succeeded.")
                        uploadSuccess = true
                    }
                } else
                    uploadSuccess=true
            } else {
                m_aasdk.Log.Warn("RemoteGetFileFromCache failed to copy ${fullCachePath} to ${targetDest}. attempt ${attempts} of ${maxAttempts}")
                attempts++
                Thread.sleep(Constants.minutesToMilliseconds(1))
            }
        }

        m_aasdk.Log.Info("RemoteGetFileFromCache(): ${uploadSuccess}")
        return uploadSuccess
    }
    /*
    private static createPathFile(){
        String contents = "autoatd.conf /opt/amas/config/autoatd.conf 644"
        String filename = "${m_aasdk.Config.getAutomationDir()}\\PATH.txt"
        if (new File(filename).exists()) {
            new File(filename).delete()
        }
        PrintWriter out = new PrintWriter(filename)
        out.println(contents)
        out.close()

    }
     */


    private boolean modifyATDIso(Machine targetMachine){

        try {
            m_aasdk.Log.Info("modifyATDIso() modifying ATD ISO to include autoATD.conf and System MSU")
            //unpack the OVA
            ArrayList<AppLayerItem> atdAppItems = m_aasdk.Config.getAppLayerItemsByName(appLayerItem.name)
            AppLayerItem atdOvaItem = null
            if(atdAppItems.size() > 0){
                atdOvaItem = atdAppItems.find { it.artifactId == "ATDServerOva" && it.artifactVersion == this.appLayerItem.artifactVersion}
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"modifyATDIso() did not find ATDServerOva artifact.",targetMachine.name )
            }

            String ovaPath
            if(atdOvaItem != null){
                ovaPath = appLayer.downloadAppLayerItem(atdOvaItem)
                if(ovaPath != null)
                    ovaPath = ovaPath.replace('/','\\')
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"modifyATDIso() did not find ATDServerOva artifact path.")
                return false
            }
            if(!unpack(ovaPath, "${m_aasdk.Config.getAutomationDir()}\\atdExtracted_Ova")){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"modifyATDIso() failed to extract ATD OVA compressed file", targetMachine.name)
            }

            //unpack the disk
            File extractedOvaPath = new File("${m_aasdk.Config.getAutomationDir()}\\atdExtracted_Ova")
            String diskName = extractedOvaPath.list().find {it.endsWith("vmdk")}
            if(diskName){
                if(!unpack("${extractedOvaPath.getPath()}\\${diskName}" , "${m_aasdk.Config.getAutomationDir()}\\atdExtracted_Vmdk")){
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"modifyATDIso() failed to extract ATD VMDK disk compressed file", targetMachine.name)
                }
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"modifyATDIso() could not find the OVA VMDK disk file, unable to continue", targetMachine.name)
            }

            //upload iso to appcreate machine to unpack and add autoatd.conf and system msu files create new iso
            //createPathFile()
            m_aasdk.Log.Info("modifyATDIso() Uploading ATD ISO to appcreate server to be modified")
            File extractedDiskPath = new File("${m_aasdk.Config.getAutomationDir()}\\atdExtracted_Vmdk")
            String isoName = extractedDiskPath.list().find {it.endsWith("iso")}
            String isoPath = extractedDiskPath.getPath() + "\\" + isoName
            Machine appCreateMach = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.APPCREATOR).get(0)
            ArrayList<String> cmds = new ArrayList<String>()
            AResult res = appCreateMach.execute("mkdir -p /tmp/working/new_iso",60)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("modifyATDIso() unable to create ATD ISO working folder")
                return false
            }

            if(!appCreateMach.uploadFile(isoPath,"/tmp/working/${isoName}")){
                m_aasdk.Log.Error("modifyATDIso() unable to upload ISO to appcreate machine")
                return false
            }

            if(Constants.OSVERSION.CENTOS8X == appCreateMach.getOSVersion()) {                cmds.add("/bin/bash -c \"sed -i 's#mirror\\.centos#vault\\.centos#g' /etc/yum.repos.d/*.repo\"")
                cmds.add("/bin/bash -c \"sed -i 's#^proxy=.*#proxy=http:\\/\\/${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}\\/#g' /etc/yum.conf\"")
                cmds.add("yum install mkisofs -y -q")
            }
            cmds.add("mkdir -p /mnt/iso")
            cmds.add("mount -o loop /tmp/working/${isoName} /mnt/iso")
            cmds.add("cp -r /mnt/iso/. /tmp/working/new_iso")
            cmds.add("mkdir -p /tmp/working/new_iso/atd_modules/extra")
            boolean success = true
            cmds.each {cmd ->
                res = appCreateMach.execute(cmd, 300)
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS){
                    m_aasdk.Log.Error("modifyATDIso() unable to execute command:  ${cmd}")
                    success &= false
                }
            }
            if(!success) {
                return false
            }

            String systemMSUName = "${m_aasdk.Config.getAutomationDir()}\\atdExtracted_Vmdk\\${extractedDiskPath.list().find {it.endsWith("msu")}}"
            if(!appCreateMach.uploadFile(systemMSUName,"/tmp/working/new_iso/atd_modules")){
                m_aasdk.Log.Error("modifyATDIso() unable to upload ATD System MSU ${systemMSUName} to appcreate machine")
                return false
            }
            String autoInstPath = m_aasdk.Config.getProjectRoot() + File.separator + targetMachine.getName() + "-" + m_ePOMachine + "-autoinst.conf"
            if(!appCreateMach.uploadFile(autoInstPath,"/tmp/working/new_iso/atd_modules/extra/autoatd.conf")){
                m_aasdk.Log.Error("modifyATDIso() unable to upload autoatd.conf to appcreate machine")
                return false
            }

            String appLayerPath = m_aasdk.Helper.joinPaths(m_aasdk.Config.getProjectRoot(), "appLayer", "ATDServer")
            if(!appCreateMach.uploadDirectory(appLayerPath, "/tmp/working/new_iso/atd_modules/extra/")) {
                m_aasdk.Log.Error("modifyATDIso() unable to upload appLayer path to appcreate machine")
                return false
            }
            if(Constants.RESULT_TYPE.SUCCESS != appCreateMach.execute("touch /tmp/working/new_iso/atd_modules/extra/allowroot", 15).ResultType) {
                m_aasdk.Log.Error("modifyATDIso() unable to touch allowroot")
                return false
            }
            if(Constants.RESULT_TYPE.SUCCESS != appCreateMach.execute("touch /tmp/working/new_iso/atd_modules/extra/full_install", 15).ResultType) {
                m_aasdk.Log.Error("modifyATDIso() unable to touch full_install")
                return false
            }

            AResult listRes = appCreateMach.execute("ls -ltR /tmp/working/new_iso/atd_modules", 15)
            m_aasdk.Log.Trace(listRes.result)
            if(Constants.RESULT_TYPE.SUCCESS != listRes.ResultType) {
                m_aasdk.Log.Warn("modifyATDIso() Unable to list atd_modules directory")
            }
            listRes = appCreateMach.execute("cat /tmp/working/new_iso/atd_modules/extra/autoatd.conf", 15)
            m_aasdk.Log.Trace(listRes.result)

            listRes = appCreateMach.execute("cat /tmp/working/new_iso/atd_modules/extra/PATH.txt", 15)
            m_aasdk.Log.Trace(listRes.result)

            String createIsoCmd = "mkisofs -R -J -quiet -V \"McAfeeLinux\"  -b isolinux/isolinux.bin -c isolinux/boot.cat  -no-emul-boot -boot-load-size 4 -boot-info-table -o /tmp/${isoName} /tmp/working/new_iso"
            res = appCreateMach.execute(createIsoCmd,300)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("modifyATDIso() unable to execute command:  ${createIsoCmd}")
                return false
            }
            m_aasdk.Log.Info("modifyATDIso() downloading updated ATD Iso to controller")
            String newIsoPath = ovaPath.substring(0,ovaPath.lastIndexOf('\\')) + "\\" + isoName
            if(!appCreateMach.downloadFile("/tmp/${isoName}",newIsoPath)){
                m_aasdk.Log.Error("modifyATDIso() unable to download new ISO /tmp/${isoName} from appcreate machine")
                return false
            }

            //cleanup the extracted data
            if(extractedOvaPath.exists())
                extractedOvaPath.deleteDir()
            if(extractedDiskPath.exists())
                extractedDiskPath.deleteDir()

            //set ova applayeritem to the ISO so we can use current AppServer provisioning code as it is.
            //this will not be written to disk so this will not persist
            this.appLayerItem.path = isoName

        } catch(Exception ex){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL,"modifyATDIso() exception occurred:  ${ex.message}")
            return false
        }
        m_aasdk.Log.Info("Modifying ATD ISO Completed")
        return true
    }

    private static boolean unpack(String compressedFile, String filePath){
        try {
            File tempPath = new File(filePath)
            if(tempPath.exists()) {
                tempPath.deleteDir()
            }
            tempPath.mkdir()
            m_aasdk.Log.Info("Extracting ${compressedFile} to ${tempPath.getPath()}")
            String extractOvaCmd = "${m_aasdk.Config.getAutomationDir()}\\7-Zip\\7z.exe x -o\"${tempPath.getPath()}\" \"${compressedFile}\""
            m_aasdk.Log.Debug("Running command ${extractOvaCmd}")
            Process extractProcess = extractOvaCmd.execute()
            extractProcess.waitFor()
            if(!(extractProcess.exitValue() == 0)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "Unable to extract compressed file to ${tempPath.getPath()}: ${compressedFile}")
            } else {
                m_aasdk.Log.Info("Successfully extracted ISO: ${filePath}")
            }
        } catch(Exception e){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYEREXCEPTION,"Exception occurred in ATDServer - unpack()","",e)
        }

        return true
    }

    boolean configureATD() {
        m_aasdk.Log.Info("configureATD")
        boolean overallSuccess = true
        String atdVersion
        String targetDir = ATD_ADMIN_INSTALLER_FOLDER
        String username = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATD).getUsername()
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATD).getPassword()
        Credential atdWebCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATDWeb)

        machineList.each {oneMachine ->
            String timingName = "ConfigureAppServer ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                WaitForIpAddresses(oneMachine)
                //by default and after every reboot the root account is set to nologon, so need to change it
                SshJ ssh = new SshJ(oneMachine.getIPAddress(), username, password, m_aasdk, 2222)
                ArrayList<String> commands = new ArrayList<String>()
                commands.add("echo ${password} | su  -s /bin/bash -c \"sed -i \'s#\\/root.*#\\/root:\\/bin\\/bash#\' /etc/passwd\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"sed -i 's/#PermitRootLogin yes/PermitRootLogin yes/g' /etc/ssh/sshd_config\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"sed -i 's/PermitRootLogin no/PermitRootLogin yes/g' /etc/ssh/sshd_config\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"systemctl restart sshd\"")
                commands.each {
                    AResult cmdResult = ssh.execute(it.toString(), false)
                    if(Constants.RESULT_TYPE.SUCCESS != cmdResult.ResultType) {
                        m_aasdk.Log.Error("Unable to: ${it.toString()}")
                    }
                }

                Boolean retVal = onPremAppServerConfigure(this.getClass().getSimpleName(), oneMachine)
                if(!retVal) {
                    m_aasdk.Log.Error("Error in onPremAppServerConfigure(). Returning early.")
                    overallSuccess = false
                    return false
                }

               ssh = new SshJ(oneMachine.getIPAddress(), username, password, m_aasdk, 2222)
                //reset root  logon
                commands.each {
                    AResult cmdResult = ssh.execute(it.toString(), false)
                    if(Constants.RESULT_TYPE.SUCCESS != cmdResult.ResultType) {
                        m_aasdk.Log.Error("Unable to: ${it.toString()}")
                    }
                }
                //prevent install reboot so we can update the ssh config.  Otherwise we are locked out after installation
                AResult cmdResult = ssh.execute("echo ${password} | su  -s /bin/bash -c \"mv /usr/sbin/reboot /usr/sbin/reboot.bak\"")
                cmdResult = ssh.execute("echo ${password} | su  -s /bin/bash -c \"mv /etc/ssh/sshd_config /etc/ssh/sshd_config.bak\"")

                m_aasdk.Log.Info("Beginning ATD App installation...")
                ArrayList<AppLayerItem> atdAppItems = m_aasdk.Config.getAppLayerItemsByName("ATD")
                AppLayerItem atdAppItem = null
                if(atdAppItems.size() > 0){
                    atdAppItem = atdAppItems.find { it.artifactId == "ATDApp" && it.artifactVersion == this.appLayerItem.artifactVersion}
                }
                if(atdAppItem != null) {
                    String sourceFile = appLayer.downloadAppLayerItem(atdAppItem)
                    atdVersion = atdAppItem.productVersion
                    String msuName = sourceFile.substring(sourceFile.lastIndexOf('\\') + 1)
                    m_aasdk.Log.Info("Copying ATD installation file: ${msuName}")
                    if(oneMachine.uploadFile(sourceFile, "${targetDir}/${msuName}")) {
                        m_aasdk.Log.Info("ATD App successfully copied to ${targetDir}/${msuName}.")
                    } else {
                        m_aasdk.Log.Error("ATD App failed to copy to ${targetDir}/${msuName}.")
                        overallSuccess = false
                        return false
                    }

                    m_aasdk.Log.Info("Executing ATD installation.")
                    String command = "bash -c \"/opt/amas/scripts/newupdate.sh ${msuName}  ${targetDir}\""
                    AResult initialResult = oneMachine.executeAsync(command, 300, false, 2)
                    m_aasdk.Log.Info("Waiting for machine ${oneMachine.getName()} to finish PID ${initialResult.getPID()}")
                    AResult result = oneMachine.waitForExecuteAsync(initialResult.getPID(), initialResult.getStartTime(), 600)
                    m_aasdk.Log.Debug("wait for execute async result:  ${result}")
                    m_aasdk.Log.Info("Finished executing ATD msu installer on ${oneMachine.getName()}")

                    if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Error("Failed to execute MSU install ${msuName}")
                        overallSuccess = false
                        return false
                    } else {
                            m_aasdk.Log.Info("ATD App successfully installed.")
                    }
                } else {
                    m_aasdk.Log.Error("ATD AppLayer Item was not found, but is mandatory.")
                    overallSuccess = false
                    return false
                }
                cmdResult = ssh.execute("echo ${password} | su  -s /bin/bash -c \"mv /usr/sbin/reboot.bak /usr/sbin/reboot\"")
                cmdResult = ssh.execute("echo ${password} | su  -s /bin/bash -c \"cp /etc/ssh/sshd_config.bak /etc/ssh/sshd_config\"")
                oneMachine.rebootAndWaitForNra()
                WaitForIpAddresses(oneMachine)

                //reset root changes , remove password reset files, and update the firewall to allow nra 9092
                ssh = new SshJ(oneMachine.getIPAddress(), username, password, m_aasdk, 2222)
                commands.add("echo ${password} | su  -s /bin/bash -c \"sed -i \'/--dport 2222 -j ACCEPT/a iptables -A INPUT -m state --state NEW -i eth+ -m tcp -p tcp --dport ${m_aasdk.Config.getNRAPort()} -j ACCEPT\' /opt/amas/scripts/ipfw.sh\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"/bin/systemctl restart ipfw\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"rm /vedata/amas/settings/admin-password-not-reset\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"rm /vedata/amas/settings/cliadmin-password-not-reset\"")
                if(!m_aasdk.Helper.compareVersions(appLayerItem.version, "5.2.0")) {
                    commands.add("echo ${password} | su  -s /bin/bash -c \"touch /vedata/amas/settings/eula-setting-not-reset\"")
                }
                commands.each {
                    cmdResult = ssh.execute(it.toString(), false)
                    if(Constants.RESULT_TYPE.SUCCESS != cmdResult.ResultType) {
                        m_aasdk.Log.Error("Unable to: ${it.toString()}")
                        overallSuccess = false
                        return false
                    }
                }

                m_aasdk.Log.Trace("Resetting hostname since the app install resets it back to original name")
                cmdResult = oneMachine.execute("hostnamectl set-hostname ${oneMachine.name}", 300, false)
                if(Constants.RESULT_TYPE.SUCCESS != cmdResult.ResultType) {
                    m_aasdk.Log.Error("Unable to reset hostname with cmd: hostnamectl set-hostname ${oneMachine.name}.  We will continue on with build")
                }

                //copy email connector if  exists, otherwise skip
                atdAppItem = atdAppItems.find { it.artifactId == "ATDEmailConnect" && it.artifactVersion == this.appLayerItem.artifactVersion}
                if(atdAppItem != null) {
                    String sourceFile = appLayer.downloadAppLayerItem(atdAppItem)
                    String msuName = sourceFile.substring(sourceFile.lastIndexOf('\\') + 1)
                    m_aasdk.Log.Info("Beginning ATD email connector copy of ${msuName}")
                    if(oneMachine.uploadFile(sourceFile, "${targetDir}/${msuName}")) {
                        m_aasdk.Log.Info("ATD email connector successfully copied to ${targetDir}/${msuName}.")
                    } else {
                        m_aasdk.Log.Error("ATD email connector faled to copy to ${targetDir}/${msuName}.")
                        overallSuccess = false
                        return false
                    }
                    //install email connector
                    m_aasdk.Log.Info("Beginning email connector installation.")
                    String command = "bash -c \"/opt/amas/scripts/newupdate.sh ${msuName} ${ATD_ADMIN_INSTALLER_FOLDER} | tee /vedata/logs/install/install.log\""
                    AResult result = oneMachine.execute(command, 300, false)
                    if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Error("Failed to install ${msuName} ATD email connector")
                        overallSuccess=false
                        return false
                    } else {
                            m_aasdk.Log.Info("ATD email connector successfully installed.")
                        }
                } else {
                    m_aasdk.Log.Info("ATD email connector AppLayer item was not found, so it will not be installed..")
                }

                if (!RemoteGetFileFromCache(oneMachine, ATD_VM_IMAGE_CACHE_PATH, ATD_VM_IMAGE_NAME,
                                            ATD_VM_IMAGE_TEMP_FOLDER, ATD_VM_IMAGE_DEST_FOLDER)) {
                    m_aasdk.Log.Error("Download and unzip of VM Image from cache failed")
                    overallSuccess=false
                    return false
                }

                //Configure ePO settings , vm creation, and analyzer create
                String atdBaseUrl = "https://${oneMachine.getIPAddress()}/php"
                if(LogInWebSession(atdBaseUrl)) {
                    m_aasdk.Log.Info("Setting ePO configuration for ATD")
                    if(!SetEpoConfiguration(atdBaseUrl)) {
                        m_aasdk.Log.Error("Failed to set ePO configuration for ATD")
                        overallSuccess=false
                        return false
                    }
                    m_aasdk.Log.Info("Creating new ATD VM's")
                    if(!CreateNewVm(atdBaseUrl)) {
                        m_aasdk.Log.Error("Failed to create new ATD VM's")
                        overallSuccess=false
                        return false
                    }
                    m_aasdk.Log.Info("Create new ATD analyzer profile")
                    if(!CreateNewAnalyzerProfile(atdBaseUrl)) {
                        m_aasdk.Log.Error("Failed to create new ATD analyzer profile")
                        overallSuccess=false
                        return false
                    }
                    m_aasdk.Log.Info("Update ATD admin user profile")
                    if(!UpdateAdminProfile(atdBaseUrl)) {
                        m_aasdk.Log.Error("Failed to update ATD admin user profile")
                        overallSuccess=false
                        return false
                    }
                    LogOutWebSession(atdBaseUrl)
                } else {
                    m_aasdk.Log.Error("Unable to login to ATD via rest call")
                    overallSuccess=false
                    return false
                }
                m_aasdk.Log.Info("ATD Server VM Creation and Configuration Completed")

                //set TIE Policy in ePO
                EPORemoteCommand epoRemoteCommand = new EPORemoteCommand(m_aasdk)
                AResult remoteResult = epoRemoteCommand.SetATDServerInTIEPolicy(oneMachine.getIPAddress(), atdWebCreds.getUsername(), atdWebCreds.getPassword())
                if(remoteResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Debug("Unable to set ePO Policy for TIE, but we will continue on")
                }

                overallSuccess = applyLicense(oneMachine, atdVersion)

                //We may need to loop here waiting for the vm's to be created, but this could take 5 minutes.  Automation tests could also check for it.
                //https://<IP>/php/checkStatus.php   key: command   value: vmCreator      if still running return val:  "progress"
            } catch(Exception e){
                m_aasdk.Log.Error("Exception occured in ATD configuration. Message: ${e.message}", e)
                overallSuccess=false
                return false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("ConfigureAppServer", timingName, overallSuccess, oneMachine.machineInfo, appLayerItem)
            }
        }
        m_aasdk.Log.Info("configureATD(): ${overallSuccess}")
        return overallSuccess
    }

    private boolean applyLicense(Machine atdMachine, String atdVersion) {

        //downlolad the license file from ATD web site  and apply it to this instance
        m_aasdk.Log.Info("Beginning ATD Licensing")
        Boolean licenseFileDownloaded = downloadLicenseFile(atdVersion)
        if(!licenseFileDownloaded){
            m_aasdk.Log.Error("Unable to dowload license file for version ${atdVersion}")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.DEPENDENT_INFRASTRUCTURE, "ATD License Server")
            return false
        }
        String licenseFileDest = "${ATD_ADMIN_INSTALLER_FOLDER}/atd-license.txt"

        if(!atdMachine.uploadFile("${m_aasdk.Config.getProjectRoot()}/AppLayer/atd-license.txt", licenseFileDest)) {
            m_aasdk.Log.Error("failed to upload ATD license file to ${licenseFileDest} on server ${atdMachine.getFqdn()}")
        } else {
            AResult result = atdMachine.execute("bash -c \"/opt/amas/scripts/atdlicense.sh activate 1221\"", 300, false)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("failed to apply ATD license file ${licenseFileDest} on server ${atdMachine.getFqdn()}")
                return false
            }
        }
        m_aasdk.Log.Info("ATD License Applied")
        return true
    }


    private boolean LogInWebSession(String atdBaseUrl) {
        //get session id
        m_aasdk.Log.Info("ATD Session Login")
        try {
            AASDKHTTPBuilder http = new AASDKHTTPBuilder("${atdBaseUrl}/session.php",true)
            http.request(GET, JSON) {
                headers."Accept" = "application/vnd.ve.v1.0+json"
                headers."Content-Type" = "application/json"
                headers."VE-SDK-API" = m_auth
                response.success = {resp, json ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200 && json["success"]) {
                        m_sessionUserAuth = "${json["results"]["session"]}:${json["results"]["userId"]}".bytes.encodeBase64().toString()
                        m_aasdk.Log.Info("ATD get session response status: ${resp.statusLine}")
                        m_aasdk.Log.Info("ATD get session response status: ${resp.statusLine.statusCode}")
                        return true
                    } else {
                        m_aasdk.Log.Error("ATD get session response status: ${resp.statusLine}")
                        m_aasdk.Log.Error("ATD get session response status: ${resp.statusLine.statusCode}")
                        return false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
            return false
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException ATDServer.LogInWebSession()")
            m_aasdk.Log.Debug(ex)
            return false
        }
    }


    private boolean LogOutWebSession(String atdBaseUrl) {
        m_aasdk.Log.Info("ATD Session Logout")
        try {
            AASDKHTTPBuilder http = new AASDKHTTPBuilder("${atdBaseUrl}/session.php",true)
            http.request(DELETE) {
                headers."Accept" = "application/vnd.ve.v1.0+json"
                headers."Content-Type" = JSON
                headers."VE-SDK-API" = m_sessionUserAuth
                response.success = {resp ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200) {
                        m_aasdk.Log.Info("ATD  remove session response status: ${resp.statusLine}")
                        m_aasdk.Log.Info("ATD remove session response status: ${resp.statusLine.statusCode}")
                        return true
                    } else {
                        m_aasdk.Log.Error("ATD remove session response status: ${resp.statusLine}")
                        m_aasdk.Log.Error("ATD remove session response status: ${resp.statusLine.statusCode}")
                        return false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
            return false
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException ATDServer.LogOutWebSession()")
            m_aasdk.Log.Debug(ex)
            return false
        }
    }

    private boolean SetEpoConfiguration(String atdBaseUrl) {
        m_aasdk.Log.Info("ATD Setup EPO Configuration")
        Credential epoCreds = m_aasdk.getConfig().getCredentials(Constants.CREDENTIAL_TYPE.MFS)
         try {
             AASDKHTTPBuilder http = new AASDKHTTPBuilder("${atdBaseUrl}/configloader/configCreator.php?command=addEPOLoginSetting",true)
             http.request(POST, JSON) {
                headers."Accept" = "application/vnd.ve.v1.0+json"
                headers."Content-Type" = JSON
                headers."VE-SDK-API" = m_sessionUserAuth
                body = [
                        "idx"               : 0,
                        "loginId"           : epoCreds.getUsername(),
                        "userIP"            : m_ePOMachine.getIPAddress(),
                        "password"          : epoCreds.getPassword(),
                        "port"              : 8443,
                        "passChanged"       : true,
                        "enableEPO"         : 1,
                        "tieEnable"         : 1,
                        "tieSeverity"       : 1,
                        "tepSeverity"       : 1,
                        "threatEventsEnable": 0]
                response.success = {resp, json ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200 && json["success"]) {
                        m_aasdk.Log.Info("Set ePO configuration response status: ${resp.statusLine}")
                        m_aasdk.Log.Info("Set ePO configuration response status code : ${resp.statusLine.statusCode}")
                        return true
                    } else {
                        m_aasdk.Log.Error("Set ePO configuration response status: ${resp.statusLine}")
                        m_aasdk.Log.Error("Set ePO configuration response status code: ${resp.statusLine.statusCode}")
                        return false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
            return false
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException ATDServer.SetEpoConfiguration()")
            m_aasdk.Log.Debug(ex)
            return false
        }
    }


    private boolean CreateNewVm(String atdBaseUrl) {
        try {
            AASDKHTTPBuilder http = new AASDKHTTPBuilder("${atdBaseUrl}/osimagecud.php?command=newimage",true)
            http.request(POST, JSON) {
                headers."Accept" = "application/vnd.ve.v1.0+json"
                headers."Content-Type" = JSON
                headers."VE-SDK-API" = m_sessionUserAuth
                body = ["status":0,"execPath":"","imageid":0,"name":"win7sp1x64","vmLogin":"","numLicense":1,"fileSize":0,
                              "userid":0,"osTypeid":0,"ftpFilePath":"win7sp1x64.img","filePath":"","state":"","md5sum":"","imagedesc":"","lastChange":null,
                               "IEid":"","officeid":"","FFid":"","pdfid":"","addApp":"","majorOSVer":"","minorOSVer":"","defaultVM":1]
                response.success = {resp, json ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200 && json["success"]) {
                        m_aasdk.Log.Info("Create new vm response status: ${resp.statusLine}")
                        m_aasdk.Log.Info("Create new vm response status code: ${resp.statusLine.statusCode}")
                        return true
                    } else {
                        m_aasdk.Log.Info("Create new vm response status: ${resp.statusLine}.  returned json: ${json} ")
                        m_aasdk.Log.Info("Create new vm response status code: ${resp.statusLine.statusCode}")
                        return false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
            return false
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException ATDServer.ConnectNewVm()")
            m_aasdk.Log.Debug(ex)
            return false
        }
    }

    private boolean UpdateAdminProfile(String atdBaseUrl) {
        try {
            Credential atdWebCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATDWeb)
            AASDKHTTPBuilder http = new AASDKHTTPBuilder("${atdBaseUrl}/configloader/configCreator.php?command=updateUser",true)
            http.request(POST, JSON) {
                headers."Accept" = "application/vnd.ve.v1.0+json"
                headers."Content-Type" = JSON
                headers."VE-SDK-API" = m_sessionUserAuth
                body = ["fullName":"admin admin","idx":1,"defaultAPId":11,"default32bitVMPId":2,"default64bitVMPId":3,"loginId": atdWebCreds.username,
                        "userType":"STAND_ALONE","userIP":"NULL",
                        "password": atdWebCreds.password,
                        "password2":atdWebCreds.password,
                        "admin":1,"email":"","company":"","phone":"",
                        "address":"","state":"","country":"","authenType":1,"remIP":"","remUser":"","remPassword":"","remDir":"","remProtocol":"ftp",
                        "webAccess":1,"ftpAccess":1,"sampleDownloadAccess":1,
                        "restfulAccess":1,"streamAccess":0,"logActivities":0,"priority":4,"port":0,"multiLogins":1,"roleId":1]
                response.success = {resp, json ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200 && json["success"]) {
                        m_aasdk.Log.Info("Update admin profile response status: ${resp.statusLine}")
                        m_aasdk.Log.Info("Update admin profile response status code: ${resp.statusLine.statusCode}")
                        return true
                    } else {
                        m_aasdk.Log.Info("Update admin profile response status: ${resp.statusLine}")
                        m_aasdk.Log.Info("Update admin profile response status code: ${resp.statusLine.statusCode}")
                        return false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
            return false
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException ATDServer.UpdateAdminProfile()")
            m_aasdk.Log.Debug(ex)
            return false
        }
    }

    private boolean CreateNewAnalyzerProfile(String atdBaseUrl) {
        try {
            AASDKHTTPBuilder http = new AASDKHTTPBuilder("${atdBaseUrl}/configloader/configCreator.php?command=newvm",true)
            http.request(POST, JSON) {
                headers."Accept" = "application/vnd.ve.v1.0+json"
                headers."Content-Type" = JSON
                headers."VE-SDK-API" = m_sessionUserAuth
                 body = ["overrideOS":1,"imageid":10,"vmProfileid":11,"flp":0,"name":"Win7_Analyzer","vmDesc":"","maxExecTime":180,"minExecTime":5,"summary":1,
                               "recusiveAnalysis":1,"defaultVM":0,"pe32":0,"dropZip":0,"gml":1,"userLog":1,"dnnEnable":0,"asm":1,"family":1,"netLog":1,"netdriveZip":0,
                                "consoleZip":0,"ssAPIid":0,"ssKeyid":0,"logZip":0,"dumpZip":0,"consoleLog":0,"ssLevelid":0,"ntvLog":0,"xMode":0,"locBlackList":0,"mfeAV":1,
                                "sophosAV":0,"aviraAV":0,"gtiTS":1,"gtiURLRep":1,"noPDF":0,"artimas":0,"gam":1,"sandbox":1,"yaraScan":0,"yararules":0,"customrules":0,"internet":0,
                                "filePassword":"","filePassword1":"","userid":1,"selectedOSName":"win7sp1x64","reAnalysis":1,"default32OSName":"win7sp1x64","default64OSName":"win7sp1x64"]
                response.success = {resp, json ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200 && json["success"]) {
                        m_aasdk.Log.Info("Create new analyzer profile status: ${resp.statusLine}")
                        m_aasdk.Log.Info("Create new analyzer profile status code: ${resp.statusLine.statusCode}")
                        return true
                    } else {
                        m_aasdk.Log.Info("Create new analyzer profile status: ${resp.statusLine}")
                        m_aasdk.Log.Info("Create new analyzer profile status code: ${resp.statusLine.statusCode}")
                        return false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
            return false
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException ATDServer.atdBaseUrl()")
            m_aasdk.Log.Debug(ex)
            return false
        }
    }


    private String  getCurrentLicenseFile(String version){
        // parse html response to know which file download.  assumption the latest file will be listed last
        XmlSlurper parser = new XmlSlurper()
        Credential atdLicenseCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATDLICENSE)
        URL url = new URL("${m_baseLicenseUrl}${version}")

        try  {
            HttpURLConnection con = (HttpURLConnection) url.openConnection(m_proxy)
            String auth = "Basic " + new String(Base64.getEncoder().encode("${atdLicenseCreds.username}:${atdLicenseCreds.password}".getBytes()))
            con.setRequestProperty ("Authorization", auth)
            InputStream inputStream = con.getInputStream()
            InputStreamReader streamReader = new InputStreamReader(inputStream)
            StringBuilder html = new StringBuilder()
            String line
            while((line = streamReader.readLine()) != null ) {
                html.append(line)
            }
            line = html.toString()
            line = line.replace("<hr>","")

            def col = parser.parseText(line)
            def anchor = col.depthFirst().collect{ it }.findAll {it.name() == "a"}
            ArrayList<String> fileList = new ArrayList<String>()
                    anchor.each {
                if(it.@href.text() != "../"){
                    fileList.add(it.@href.text())
                }
            }
            m_aasdk.Log.Info("ATD Current License File Obtained")
           return fileList[fileList.size()-1]
        } catch (Exception e) {
            m_aasdk.Log.Error("Failed to retrieve ATD License file name from ${url.path}  exception:  ${e.message}")
            return null
        }
    }


    private boolean downloadLicenseFile(String version){
        version = "vATD_" + version.replace(".","_")
        String fileName = getCurrentLicenseFile(version)
        if(fileName == null){
            return false
        }

        FileOutputStream outputStream
        Credential atdLicenseCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATDLICENSE)
        URL urlFile = new URL("${m_baseLicenseUrl}${version}/${fileName}")

        try  {
            HttpURLConnection con = (HttpURLConnection) urlFile.openConnection(m_proxy)
            String auth = "Basic " + new String(Base64.getEncoder().encode("${atdLicenseCreds.username}:${atdLicenseCreds.password}".getBytes()))
            con.setRequestProperty ("Authorization", auth)
            InputStream inputStream = con.getInputStream()
            outputStream = new FileOutputStream("${m_aasdk.Config.getProjectRoot()}/AppLayer/atd-license.txt")
            outputStream << inputStream
            m_aasdk.Log.Info("ATD License File downloaded.")
            return true
        } catch (Exception e) {
            m_aasdk.Log.Error("Failed to retrieve ATD License file from: ${urlFile.path}  exception:  ${e.message}")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.DEPENDENT_INFRASTRUCTURE, "ATD License Server")
            return false
        } finally {
            if(outputStream != null) {
                outputStream.close()
            }
        }
    }

    private static String WaitForIpAddresses(Machine theMachine, long maxTime = 120000, long sleepInterval = 5000 ){
        long elapsedWait = 0
        String ipAddress = theMachine.getIPAddress()
        while(ipAddress == null && elapsedWait <= maxTime) {
            m_aasdk.Log.Info("Waiting ${sleepInterval / 1000} more seconds for valid IP address:  ${elapsedWait / 1000}")
            Thread.sleep(sleepInterval)
            elapsedWait += sleepInterval
            ipAddress = theMachine.getIPAddress()
        }
        if(ipAddress == null){
            m_aasdk.Log.Error("Unable to get valid ATD server IP addresss")
        }
        return ipAddress
    }


    boolean doUpgrade(AppLayerItem atdAppItem) {
        m_aasdk.Log.Info("Starting ATD doUpgrade()")
        boolean overallResult = true
        String targetDir = ATD_ADMIN_INSTALLER_FOLDER
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATD).getRootPassword()

        machineList.each { oneMachine ->
            if(atdAppItem != null) {
                String sourceFile = appLayer.downloadAppLayerItem(atdAppItem)
                String msuName = sourceFile.substring(sourceFile.lastIndexOf('\\') + 1)
                m_aasdk.Log.Info("Beginning ATD migration copy of ${msuName}")
                if(oneMachine.uploadFile(sourceFile, "${targetDir}/${msuName}")) {
                    m_aasdk.Log.Info("ATD migration successfully copied to ${targetDir}/${msuName}.")
                } else {
                    m_aasdk.Log.Error("ATD migration faled to copy to ${targetDir}/${msuName}.")
                    overallResult = false
                    return
                }

                m_aasdk.Log.Trace("allowing root access after reboot")
                oneMachine.execute("touch /opt/amas/config/.allowroot", 300, false)
                if(!m_aasdk.Helper.compareVersions(atdAppItem.version, "5.2.0")) {
                    m_aasdk.Log.Info("EULA was introduced in ATD 5.2.0 versions and above. Bypass EULA by touching the file eula-setting-not-reset")
                    oneMachine.execute("mkdir -p /vedata/amas/settings", 300, false)
                    oneMachine.execute("touch /vedata/amas/settings/eula-setting-not-reset", 300, false)
                }
                oneMachine.execute("cp /etc/ssh/sshd_config /etc/ssh/sshd_config.bak",300,false)

                //run upgrade
                m_aasdk.Log.Info("Beginning ATD migration installation.")
                String command = "bash -c \"/opt/amas/scripts/newupdate.sh ${msuName} ${ATD_ADMIN_INSTALLER_FOLDER} | tee /vedata/logs/install/install.log\""
                AResult initialResult = oneMachine.executeAsync(command, 300, false, 2)
                m_aasdk.Log.Info("Waiting for machine ${oneMachine.getName()} to finish PID ${initialResult.getPID()}")
                //upgrade will reboot , so we know the NRA will timeout and return Error
                oneMachine.waitForExecuteAsync(initialResult.getPID(), initialResult.getStartTime(), 600)
                oneMachine.getProvision().waitForGuestOperationsReady()
                m_aasdk.Log.Trace("Sleeping 2 minutes for database restore to complete after upgrade")
                Thread.sleep(Constants.minutesToMilliseconds(2))

                String ip = WaitForIpAddresses(oneMachine, Constants.minutesToMilliseconds(10), Constants.minutesToMilliseconds(1))
                if(ip == null) {
                    m_aasdk.Log.Error("Upgrade has taken too long, so we are bailing out")
                    overallResult = false
                    return
                } else {
                    m_aasdk.Log.Trace("Sleeping one more minute to let things settle and web server to start")
                    Thread.sleep(Constants.minutesToMilliseconds(1))
                }
                SshJ ssh = new SshJ(oneMachine.getIPAddress(), "root", password, m_aasdk, 2222)
                ArrayList<String> commands = new ArrayList<String>()
                AResult cmdResult
                commands.add("echo ${password} | su  -s /bin/bash -c \"cp /etc/ssh/sshd_config.bak /etc/ssh/sshd_config\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"/bin/systemctl restart sshd\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"sed -i \'/--dport 2222 -j ACCEPT/a iptables -A INPUT -m state --state NEW -i eth+ -m tcp -p tcp --dport ${m_aasdk.Config.getNRAPort()} -j ACCEPT\' /opt/amas/scripts/ipfw.sh\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"/bin/systemctl restart ipfw\"")
                commands.add("echo ${password} | su  -s /bin/bash -c \"rm /vedata/amas/settings/cliadmin-password-not-reset\"")
                commands.each {
                    cmdResult = ssh.execute(it.toString(), false)
                    if(Constants.RESULT_TYPE.SUCCESS != cmdResult.ResultType) {
                        m_aasdk.Log.Error("Unable to: ${it.toString()}")
                    }
                }

                m_aasdk.Log.Trace("Resetting hostname since the app install resets it back to original name")
                cmdResult = oneMachine.execute("hostnamectl set-hostname ${oneMachine.name}", 300, false)
                if(Constants.RESULT_TYPE.SUCCESS != cmdResult.ResultType) {
                    m_aasdk.Log.Error("Unable to reset hostname with cmd: hostnamectl set-hostname ${oneMachine.name}.  We will continue on with build")
                }

                //get sessionId and new version of ATD
                String baseUrl = "https://${oneMachine.getIPAddress()}/php"
                String ret = getATDVersionandSessionId(baseUrl)
                String appItemVersion = atdAppItem.artifactVersion
                if(!ret.isEmpty()) {
                    String newVersion = ret.split(":")[0]
                    String sessionId = ret.split(":")[1]

                    if(atdAppItem.name.toLowerCase() == "atdserver" || atdAppItem.name.toLowerCase() == "atd_upgrade" || atdAppItem.name.toLowerCase() == "atd_install"){
                        appItemVersion = appItemVersion.substring(0,appItemVersion.lastIndexOf('.'))
                    }

                    if(newVersion != appItemVersion) {
                        m_aasdk.Log.Error("ATD upgraded version ${newVersion} does not match the expected artifact version ${atdAppItem.artifactVersion} or upgrade failed.  ")
                        overallResult = false
                        return
                    }
                    m_sessionUserAuth = sessionId
                    if(downloadLicenseFile(newVersion)) {
                        if(!ApplyLicenseUsingWebPost(baseUrl)) {
                            m_aasdk.Log.Error("failed to apply new license version")
                            overallResult = false
                            return
                        }
                    } else {
                        m_aasdk.Log.Error("failed to apply new license version")
                        overallResult = false
                        return
                    }
                    LogOutWebSession(baseUrl)
                } else {
                    m_aasdk.Log.Error("Unable to logon to ATD to get new version")
                    overallResult = false
                    return
                }
            } else {
                m_aasdk.Log.Info("ATD migration msu AppLayer item was not found, so it will not be installed..")
                overallResult = false
                return
            }
        }
        m_aasdk.Log.Info("ATD doUpgrade(): ${overallResult}")
        return overallResult
    }

        private String getATDVersionandSessionId(String atdBaseUrl) {
            String retStr = ""
            try {
                Credential atdWebCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATDWeb)
                HTTPBuilder http = new HTTPBuilder("${atdBaseUrl}/session.php")
                http.ignoreSSLIssues()

                http.request(GET, JSON) {
                    headers."Accept" = "application/vnd.ve.v1.0+json"
                    headers."Content-Type" = "application/json"
                    headers."VE-SDK-API" =  "${atdWebCreds.username}:${atdWebCreds.password}".bytes.encodeBase64().toString()
                    response.success = {resp, json ->
                        if(resp["responseBase"]["h"]["original"]["statusLine"] && resp["responseBase"]["h"]["original"]["code"] == 200 && resp["responseBase"]["h"]["original"]["reasonPhrase"] == "OK") {
                            retStr = json["results"]["matdVersion"]
                            retStr = retStr.substring(0, retStr.lastIndexOf('.')  )
                            retStr = retStr + ":" + "${json["results"]["session"]}:${json["results"]["userId"]}".bytes.encodeBase64().toString()
                            m_aasdk.Log.Info("ATD get version: ${resp["responseBase"]["h"]["original"]["statusLine"] }")
                            m_aasdk.Log.Info("ATD get version status code: ${resp["responseBase"]["h"]["original"]["code"] }")
                        } else {
                            m_aasdk.Log.Error("ATD get version: ${resp["responseBase"]["h"]["original"]["statusLine"] }")
                            m_aasdk.Log.Error("ATD get version status code: ${resp["responseBase"]["h"]["original"]["code"] }")
                        }
                    }
                }
            } catch(HttpResponseException ex) {
                m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
                retStr = ""
            }
            m_aasdk.Log.Info("ATD Version & Session: ${retStr}")
            return retStr
        }

    private boolean ApplyLicenseUsingWebPost(String atdBaseUrl){

        try {
            HttpPost post = new HttpPost("${atdBaseUrl}/licenseUpload.php")
            SSLContext sslContext = SSLContextBuilder.create().loadTrustMaterial(new TrustSelfSignedStrategy()).build()
            HostnameVerifier allowAllHosts = new NoopHostnameVerifier()
            SSLConnectionSocketFactory connectionFactory = new SSLConnectionSocketFactory(sslContext, allowAllHosts)
            CloseableHttpClient httpclient = HttpClients.custom().setSSLSocketFactory(connectionFactory).build()
            post.addHeader("Accept",  "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,image/apng,*/*;q=0.8")
            post.addHeader("VE-SDK-API", m_sessionUserAuth)

            File licenseFile = new File("${m_aasdk.Config.getProjectRoot()}/AppLayer/atd-license.txt")

            MultipartEntityBuilder builder = MultipartEntityBuilder.create()
            builder.addPart("licenseFile", new FileBody( (File) licenseFile))
            builder.addPart("command", new StringBody("upload"))
            builder.addPart("postHeader", new StringBody( m_sessionUserAuth))
            builder.addPart("GrantID", new StringBody("1221"))
            HttpEntity entity = builder.build()
            post.setEntity(entity)
            HttpResponse response = httpclient.execute(post)
            if(response.getStatusLine().statusCode == 200) {
                m_aasdk.Log.Info("ATD license applied to upgraded server")
                return true
            } else {
                m_aasdk.Log.Info("ATD license failed to be applied to upgraded server")
                return false
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
            return false
        }
    }

/*    private boolean UpdateAdminPassword(String atdBaseUrl, String sessionID) {
        try {
            Credential atdWebCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ATDWeb)
            AASDKHTTPBuilder http = new AASDKHTTPBuilder("${atdBaseUrl}/updateAdminPassword.php",true)
            http.request(POST, URLENC) {
                headers."Accept" = "application/vnd.ve.v1.0+json"
                headers."Content-Type" = URLENC
                headers."VE-SDK-API" = sessionID
                body = ["cmd":"updatePassword","nPasswordId":atdWebCreds.password,"nPassword2Id":atdWebCreds.password]
                response.success = {resp,  map ->
                    if(resp["responseBase"]["h"]["original"]["statusLine"] && resp["responseBase"]["h"]["original"]["code"] == 200 && resp["responseBase"]["h"]["original"]["reasonPhrase"] == "OK") {
                        if(map.keySet()[0].toString().contains("changed successfully")){
                            m_aasdk.Log.Info("admin password changed successfully")
                            return true
                        } else {
                            m_aasdk.Log.Error("failed to change admin password")
                            return false
                        }
                    } else {
                        m_aasdk.Log.Error("ATD update admin password: ${resp["responseBase"]["h"]["original"]["statusLine"] }")
                        m_aasdk.Log.Error("ATD update admin password status code: ${resp["responseBase"]["h"]["original"]["code"] }")
                        return false
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode} ${ex}")
            return false
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException ATDServer.UpdateAdminPassword()")
            m_aasdk.Log.Debug(ex)
            return false
        }
    }
*/
/*    static boolean verifyUpload(String sourcePath, String targetDest, Machine remoteMachine){
        try {
            //get cache size
            AResult result = remoteMachine.execute("stat -c \"%s %n\" ${sourcePath}", 900)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS ){
                m_aasdk.Log.Error("ATDServer.verifyUpload() unable to get file size for ${sourcePath}")
                return false
            }
            String sourceSize = result.result.split(" ")[0]

            //get size copied to ATD
            result = remoteMachine.execute("stat -c \"%s %n\" ${targetDest}", 900)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS ){
                m_aasdk.Log.Error("ATDServer.verifyUpload() unable to get file size for ${targetDest}")
                return false
            }
            String localSize = result.result.split(" ")[0]

            if(sourceSize.toLong() != localSize.toLong()){
                m_aasdk.Log.Error("ATDServer.verifyUpload(); source file ${sourcePath} size does not match size in ${targetDest}")
                return false
            }

        } catch(Exception e){
            m_aasdk.Log.Error("ATDServer.verifyUpload(); Exception:  ${e.message}")
            return false
        }
        return true
    }*/
}