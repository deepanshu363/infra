//file:noinspection HttpUrlsUsage
package com.mcafee.mis.aasdk.os.remoting

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Constants.OSTYPE
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.provision.Provision
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.mcafee.mis.aasdk.os.provision.vsphere.VCenterBase
import com.mcafee.mis.aasdk.os.provision.vsphere.CDAVirtualMachine
import com.mcafee.mis.aasdk.os.provision.NoOperation
import org.apache.commons.lang.StringUtils
import org.apache.commons.lang3.SystemUtils
import org.apache.http.client.HttpResponseException
import org.apache.http.client.config.RequestConfig
import org.apache.http.client.methods.CloseableHttpResponse
import org.apache.http.client.methods.HttpGet
import org.apache.http.client.methods.HttpPost
import org.apache.http.entity.ContentType
import org.apache.http.entity.InputStreamEntity
import org.apache.http.entity.StringEntity
import org.apache.http.impl.client.CloseableHttpClient
import org.apache.http.impl.client.HttpClients
import org.apache.http.message.BasicHeader
import org.apache.http.util.EntityUtils
import com.mcafee.mis.aasdk.app.appservers.FEServerBase

import java.text.DecimalFormat
import java.util.regex.Pattern

/**
 * Class for deploying and interacting with the MativeRestAgent
 */
class NRAgent {
    public static final String SLASH = "\\"
    public static final String EMPTY = ""

    private static int FILE_UPLOAD_RETIRES = 5
    private static int FILE_UPLOAD_SLEEP_SECONDS = 15

    private static int FILE_DOWNLOAD_MAX_TIMEOUT = 5 * 60 * 1000

    public static int VALID_IP_MAX_RETRIES = 5
    private static int VALID_IP_SLEEP_SECONDS = 5
    private static int EXECUTE_MAX_RETRIES = 5

    // 1 MegaBytes per Second = 1,000,000 Bytes per Second
    private static int MINIMUM_FILE_TRANSFER_SPEED_BYTES_PER_SEC = 1000000

    String m_port = null

    private MachineInfo m_machineInfo
    private static Core m_aasdk
    private Provision m_prov = null
    private static String m_windowsNRARoot = null
    private static String m_linuxNRARoot = null
    private static String m_macNRARoot = null

    private String targetVersion = ""

    private boolean suppressFailures = false

    private static int NRA_MINIMUM_SOCKET_TIMEOUT_SEC = 3
    private static int NRA_CONNECTION_TIMEOUT_MS = Constants.secondsToMilliseonds(5)

    private static final synchronized searchReplaceLock = new Object()

    NRAgent(Core aasdk, MachineInfo machineInfo, Provision provision) {
        m_machineInfo = machineInfo
        m_aasdk = aasdk
        m_prov = provision
        m_port = m_aasdk.Config.getNRAPort()
        m_windowsNRARoot = Constants.automationFolderByOSType[Constants.OSTYPE.WINDOWS]+"\\NRA"
        m_linuxNRARoot = Constants.automationFolderByOSType[Constants.OSTYPE.LINUX]
        m_macNRARoot = Constants.automationFolderByOSType[Constants.OSTYPE.MAC]+"/NRA"

        if (FEServerBase.isFEServerRole(m_machineInfo.getRole())) {
            m_linuxNRARoot = "/var/home/root/NRA"
        }
    }

    private String getUrl() {
        if (m_aasdk.Config.isStageOrProdUpgrade() && m_machineInfo.role != Constants.ROLE_TYPE.CONTROLLER ) { // need to use FQDN for infrastructure so we don't get proxied
           if(m_machineInfo.role != Constants.ROLE_TYPE.INTEROPCAAS) {
               return "http://${getMachineFqdn()}:${this.m_port}"
           } else {
               if(m_machineInfo.role == Constants.ROLE_TYPE.INTEROPCAAS)
                   return "http://${m_aasdk.Config.getCaasFQDN(m_aasdk.Config.getJmsHost())}:${this.m_port}"
           }
        } else {
            String machineIp = getMachineIp()
            if(Config.isValidIpv6Address(machineIp)) {
                machineIp = "[${machineIp}]"
            }
            return "http://${machineIp}:${this.m_port}"
        }
    }

    private String getMachineFqdn() {
        if(StringUtils.isEmpty(m_machineInfo.getDomain())) {
            return "${m_machineInfo.name}.${m_aasdk.Config.getDomain()}"
        }
        return "${m_machineInfo.name}.${m_machineInfo.domain}"
    }

    private String getMachineIp(String currentIP = this.m_machineInfo.getIpAddress()) {
        if(!m_machineInfo.isIpAddressValid(currentIP) && m_prov != null) {
            if(FEServerBase.isFEServerRole(m_machineInfo.role) || m_machineInfo.role == Constants.ROLE_TYPE.SIEM || m_machineInfo.role == Constants.ROLE_TYPE.SWG || m_machineInfo.role == Constants.ROLE_TYPE.SOSERVER || m_machineInfo.role == Constants.ROLE_TYPE.EDRSERVER) {
                return getMachineIpDirect()
            }

            if(m_machineInfo.role == Constants.ROLE_TYPE.TIESERVER) {
                if(null != Config.nullOrValue(Config.getUserParamItem("ConfigureTIE"))) {
                    if(Config.getUserParamItem("ConfigureTIE").toString().toLowerCase() == "false") {
                        m_aasdk.Log.Info("getMachineIp(): ConfigureTIE is set to false...")
                        return getMachineIpDirect()
                    }
                }
            }

            m_machineInfo.setNetworkAdapters(m_prov.getNetworkAdapters())
            currentIP = this.m_machineInfo.getIpAddress()

            if(!m_machineInfo.isIpAddressValid(currentIP)) {
                m_aasdk.Log.Error("NRAgent.getMachineIp() returning ${currentIP} for ${m_machineInfo.getName()}")

                //check if there is a useable network on machine
                if (m_machineInfo.networkAdapters != null && m_machineInfo.networkAdapters.size() > 0) {
                    boolean useableNetwork = false
                    for(int i = 0; i < m_machineInfo.networkAdapters.size(); i++) {
                        if(m_machineInfo.networkAdapters[i].automation) {
                            if(m_machineInfo.ipStack == Constants.IPSTACK.IPv4 && (m_machineInfo.networkAdapters[i].network.Type == Constants.NETWORK_TYPE.CDA_DUAL || m_machineInfo.networkAdapters[i].network.Type == Constants.NETWORK_TYPE.CDA_IPv4)) {
                                useableNetwork = true
                                break
                            }
                            else if(m_machineInfo.ipStack == Constants.IPSTACK.IPv6 && (m_machineInfo.networkAdapters[i].network.Type == Constants.NETWORK_TYPE.CDA_DUAL || m_machineInfo.networkAdapters[i].network.Type == Constants.NETWORK_TYPE.CDA_IPv6)) {
                                useableNetwork = true
                                break
                            }
                        }
                    }
                    if(!useableNetwork){
                        throw new Exception("No useable network found for machine ${m_machineInfo.getName()}")
                    }
                } else {
                    if(this.m_prov.isPoweredOn()) {
                        m_aasdk.Log.Error("NRAgent.getMachineIp() trying the old way in a last ditch effort")
                        currentIP = m_prov.getIpAddress(5)
                        m_machineInfo.setIpAddress(currentIP)
                    }
                    else if(this.m_prov.powerOn(true, true)) {
                        Thread.sleep(Constants.secondsToMilliseonds(VALID_IP_SLEEP_SECONDS))
                        m_machineInfo.setNetworkAdapters(m_prov.getNetworkAdapters())
                        currentIP = this.m_machineInfo.getIpAddress()
                        m_aasdk.Log.Trace(" NRAgent.getMachineIpDirect():Powered ${m_machineInfo.getName()} on and tried getting IP one last time. NRAgent.getMachineIp() returned ${currentIP}.")
                    }
                }
            } else {
                m_machineInfo.setIpAddress(currentIP)
            }
        }

        return currentIP
    }

    private String getMachineIpDirect(String currentIP = this.m_machineInfo.getIpAddress()) {
        m_aasdk.Log.Trace("NRAgent.getMachineIpDirect(): getting ip directly instead of through network adapters for ${m_machineInfo.getName()}")
        if(!m_machineInfo.isIpAddressValid(currentIP)) {
            currentIP = this.m_prov.getIpAddress(VALID_IP_SLEEP_SECONDS)
            int attempts = 1
            while(!m_machineInfo.isIpAddressValid(currentIP) && attempts <= VALID_IP_MAX_RETRIES) {
                m_aasdk.Log.Trace("NRAgent.getMachineIpDirect(): Current IP is invalid: ${currentIP}.  Sleeping ${VALID_IP_SLEEP_SECONDS} seconds and trying again. Attempt ${attempts} of ${VALID_IP_MAX_RETRIES}")
                Thread.sleep(Constants.secondsToMilliseonds(VALID_IP_SLEEP_SECONDS))
                currentIP = this.m_prov.getIpAddress(VALID_IP_SLEEP_SECONDS)
                attempts++
            }
            if(!m_machineInfo.isIpAddressValid(currentIP) || attempts > VALID_IP_MAX_RETRIES) {
                m_aasdk.Log.Error("NRAgent.getMachineIpDirect(): NRAgent.getMachineIp() returning ${currentIP} for ${m_machineInfo.getName()}")
                //Check if the machine is running, try powering it on if it's down.
                if(!this.m_prov.isPoweredOn()){
                    m_aasdk.Log.Trace("NRAgent.getMachineIpDirect(): ${m_machineInfo.getName()} is not powered on. Try starting it up.")
                    if(this.m_prov.powerOn(true, true)) {
                        Thread.sleep(Constants.secondsToMilliseonds(VALID_IP_SLEEP_SECONDS))
                        currentIP = this.m_prov.getIpAddress(VALID_IP_SLEEP_SECONDS)
                        m_aasdk.Log.Trace(" NRAgent.getMachineIpDirect():Powered ${m_machineInfo.getName()} on and tried getting IP one last time. NRAgent.getMachineIp() returned ${currentIP}.")
                    }
                }
            } else {
                m_machineInfo.setIpAddress(currentIP)
            }
        }

        return currentIP
    }

    public String getRunningNraVersion() {
        String toRet = "0.0.0"
        try {
            AResult theVersion = this.executeGet("/v1.0/version", 5, null, 2)
            if(null != theVersion.result) {
                toRet = theVersion.result.toString()
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("Exception in getRunningNraVersion(): ${ex}")
        }
        m_aasdk.Log.Trace("Running NRA version is ${toRet}")
        return toRet
    }

    public String getNRARoot(OSTYPE osType = null) {
        if(osType == null || OSTYPE.WINDOWS == osType)
            return m_windowsNRARoot

        if(OSTYPE.MAC == osType)
            return m_macNRARoot

        return m_linuxNRARoot
    }

    private static String getNraArtifactVersion() {
        ArrayList<AppLayerItem> theNraItems = m_aasdk.Config.getAppLayerItemsByName("NativeRestAgent")
        if(!theNraItems.isEmpty()) {
            return theNraItems.get(0).getArtifactVBP()
        }
        return null
    }

    private String getNraArtifactPath() {
        String bitness = m_machineInfo.bitness.id
        ArrayList<AppLayerItem> theNraItems = new ArrayList<AppLayerItem>()
        if(m_machineInfo.os_type == Constants.OSTYPE.WINDOWS) {
            String clusterType = m_aasdk.getConfig().getClustersEx().get(m_machineInfo.clusterId)?.Type
            if (clusterType != null && clusterType.toUpperCase() == Constants.PROVISION_TYPE.VSPHERE_WINARM.id) {
                theNraItems =  m_aasdk.Config.getAppLayerItemsByArtifactId("NRAWinARM64RelExe")
            } else {
                theNraItems = m_aasdk.Config.getAppLayerItemsByArtifactId("NRAWin${bitness}RelExe")
            }
        } else if(m_machineInfo.os_type == Constants.OSTYPE.LINUX) {
            if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.AWS) {
                theNraItems =  m_aasdk.Config.getAppLayerItemsByArtifactId("NRALinuxARM64Exe")
            } else {
                theNraItems =  m_aasdk.Config.getAppLayerItemsByArtifactId("NRALinux${bitness}Exe")
            }
        } else if (m_machineInfo.os_type == Constants.OSTYPE.MAC) {
            if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.PARALLELS) {
                theNraItems =  m_aasdk.Config.getAppLayerItemsByArtifactId("NRAMacARMExe")
            } else {
                theNraItems = m_aasdk.Config.getAppLayerItemsByArtifactId("NRAMac64Exe")
            }
        }
        if(!theNraItems.isEmpty()) {
            AppLayerItem theItem = theNraItems.get(0)
            return m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX, m_aasdk.Config.getAppLayerItemDownloadDirectory(theItem, SystemUtils.IS_OS_LINUX), theItem.relativeLocalPathToActualArtifact())
        }
        return null
    }

    private boolean deployNraWithNra() {
        m_aasdk.Log.Info("Attempting to deploy NRA using NRA for ${this.m_machineInfo.getName()}")
        boolean toRet = true
        if(!this.waitForNraToBeUp(300)) {
            m_aasdk.Log.Trace("Query the VM for the IP address again. The VM may have switched IP addresses after booting")
            // Force an IP address update with vSphere by passing in null here... just in case the VM switched IPs after booting
            String ipAddressToSend = null
            if(!m_aasdk.Config.localIsCtrl) {
                // We won't be able to get a new IP Address... so send what we already have
                ipAddressToSend = this.m_machineInfo.ipAddress
            }
            String ipAddress = getMachineIp(ipAddressToSend)
            if(m_machineInfo.isIpAddressValid(ipAddress)) {
                m_aasdk.Log.Trace("We will wait for another 180 seconds since we have a confirmed valid IP address: ${ipAddress}")
                if(!this.waitForNraToBeUp(180)) {
                    m_aasdk.Log.Warn("NRA was not running after waiting for another 180 seconds.")
                    return false
                }
            } else {
                m_aasdk.Log.Warn("Our IP address does not seem to be valid: ${ipAddress}")
                return false
            }
        }
        m_aasdk.Log.Info("NRA is up and running for ${this.m_machineInfo.getName()} with IP address ${this.getMachineIp()}")

        String currentlyRunningVersion = getRunningNraVersion()
        if(StringUtils.isEmpty(targetVersion)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.NRADEPLOY, "targetVersion was null or blank")
        }

        m_aasdk.Log.Info("Resetting NRA logs")
        if(!resetLog()) {
            m_aasdk.Log.Debug("Unable to reset log")
        }
        if(currentlyRunningVersion.toString().contains(targetVersion)) {
            m_aasdk.Log.Info("NRA is already running the correct version, so skip deployment.")
            return true
        }
        if(m_aasdk.Helper.compareVersion(currentlyRunningVersion, targetVersion) >= 0 && !targetVersion.startsWith("0")) {
            m_aasdk.Log.Info("NRA is already running a newer version, so skip deployment.")
            return true
        }

        if(Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
            m_aasdk.Log.Info("NRA is already running version: ${currentlyRunningVersion}. We'll deploy version: ${targetVersion}")

            boolean overcomeNraLockIssue = false
            // NRA versions before 2.2.0.115 have a bug where child processes will lock the
            // NRA.log file.  As such, any version *before and including* 2.2.0.115 need an additional execute/shutdown
            // cycle to 'unlock' the file.
            // Once 2.2.0.116+ is embedded inside the images, this code can effectively go away.
            // AUTOMATIOO-4693 (NRA)
            // AUTOMATIOO-4699 (AASDK)
            if(m_aasdk.Helper.compareVersions(currentlyRunningVersion, "2.2.0.115")) {
                overcomeNraLockIssue = true
            }

            String origFile = "${m_windowsNRARoot}\\NativeRestAgent.exe"
            String renamedFile = "${m_windowsNRARoot}\\NativeRestAgent-${currentlyRunningVersion}.exe"
            // Move the current binary to a new name
            m_aasdk.Log.Debug("Moving original binary: ${origFile} to its new location: ${renamedFile}")
            AResult moveRes = this.execute("move /Y ${origFile} ${renamedFile}", 5, true)
            m_aasdk.Log.Trace("moveRes = ${moveRes}")
            boolean moveSuccess = Constants.RESULT_TYPE.SUCCESS == moveRes.ResultType
            if(!moveSuccess) {
                // AUTOMATIOO-8421
                m_aasdk.Log.Trace("Move result initially failed. Let's check for file existence to see what actually happened!")
                boolean oldFileExists = this.fileExists(origFile)
                m_aasdk.Log.Trace("oldFileExists = ${oldFileExists}")
                boolean newFileExist = this.fileExists(renamedFile)
                m_aasdk.Log.Trace("newFileExist = ${newFileExist}")

                moveSuccess = !oldFileExists && newFileExist
                m_aasdk.Log.Trace("moveSuccess = ${moveSuccess}")
            }
            if(moveSuccess) {
                // Upload the *new* binary from the artifact directory to the target VM
                String fileToUpload = getNraArtifactPath()
                m_aasdk.Log.Debug("Uploading new binary: ${fileToUpload} to the target VM: ${origFile}")
                if(this.uploadFile(fileToUpload, origFile)) {
                    String nraLogDir = "${m_windowsNRARoot}\\Logs"
                    String nraLogDirTemp = "${nraLogDir}TwoOneZero"
                    String nraStartupCmd = "${origFile}"
                    String nraStartupArgs = "${m_port} ${nraLogDir}"

                    m_aasdk.Log.Debug("Starting NRA seed method and shutting down original instance...")
                    int timeToSleepSec = 5
                    if(overcomeNraLockIssue) {
                        AResult twoOneZeroUpgrade = this.executeAsync("ping -n ${timeToSleepSec} 127.0.0.1 & start ${nraStartupCmd} ${m_port} ${nraLogDirTemp} & exit", 10, true, 2)
                        m_aasdk.Log.Trace("twoOneZeroUpgrade = ${twoOneZeroUpgrade}")
                        Thread.sleep(500)
                        this.shutdownNRA()
                        //Thread.sleep(Constants.secondsToMilliseonds(timeToSleepSec))
                    }

                    //AResult asyncRes = this.executeAsync("ping -n ${timeToSleepSec} 127.0.0.1 & start ${nraStartupCmd} ${nraLogDir} & exit", 10, true, 2, true)
                    AResult asyncRes = this.executeAsync("powershell -command \"Invoke-WebRequest -Method POST -Uri 'http://localhost:9092/v1.0/exit' -UseBasicParsing -TimeoutSec 2; ping -n ${timeToSleepSec} 127.0.0.1; Start-Process -FilePath '${nraStartupCmd}' -ArgumentList '${nraStartupArgs}'; exit\"", 10, true, 2, true)
                    m_aasdk.Log.Trace("asyncRes = ${asyncRes}")
                    //Thread.sleep(500)
                    //this.shutdownNRA()
                    //Thread.sleep(Constants.secondsToMilliseonds(timeToSleepSec * 2))

                    boolean nraIsUp = this.waitForNraToBeUpAndAtVersion(targetVersion, 120,10)
                    if(!nraIsUp) {
                        m_aasdk.Log.Error("NRA never came back, trying a reboot with provision")
                        m_prov.reboot()
                        nraIsUp = this.waitForNraToBeUp(60 * 3,10)
                    }

                    if(nraIsUp) {
                        currentlyRunningVersion = getRunningNraVersion()
                        if(currentlyRunningVersion == targetVersion) {
                            m_aasdk.Log.Info("NRA came back and is the correct version. Yay!")
                            m_aasdk.Log.Debug("Deleting old NRA executables.")
                            AResult deleteOldExe = this.execute("del /f /q ${m_windowsNRARoot}\\NativeRestAgent-*.exe*", 10, true, 2)
                            m_aasdk.Log.Trace("deleteOldExe = ${deleteOldExe}")

                            m_aasdk.Log.Debug("Deleting old NRA logs.")
                            AResult deleteOldLogs = this.execute("del /f /q ${nraLogDir}\\*.log", 10, true, 2)
                            m_aasdk.Log.Trace("deleteOldLogs = ${deleteOldLogs}")

                            if(this.directoryExists(nraLogDirTemp)) {
                                m_aasdk.Log.Debug("Deleting old temp NRA logs.")
                                boolean deleteTempLogs = this.deleteDirectory(nraLogDirTemp)
                                m_aasdk.Log.Trace("deleteTempLogs = ${deleteTempLogs}")
                            }
                            toRet = true
                        } else {
                            m_aasdk.Log.Error("NRA came back, but it's not the correct version. Expected: ${targetVersion} Actual: ${currentlyRunningVersion}")
                            toRet &= false
                        }
                    } else {
                        m_aasdk.Log.Error("NRA never came back")
                        toRet &= false
                    }
                } else {
                    m_aasdk.Log.Error("Unable to upload new binary")
                    toRet &= false
                }
            } else {
                m_aasdk.Log.Error("Unable to move old binary")
                toRet &= false
            }
        } else {
            m_aasdk.Log.Info("Cannot short-circuit NRA deployment for non-Windows machines.")
            toRet &= false
        }

        return toRet
    }

    boolean uploadProvisioningScripts() {
        m_aasdk.Log.Info("Uploading provisioning scripts to ${this.m_machineInfo.getName()}")
        boolean toRet = true
        int attempts = 0
        int retries = 3
        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            m_aasdk.Log.Info("Skipping this step as ${this.m_machineInfo.getName()} is an Orbit node, just copy over CDA-SetIpStack.ps1 for Windows machines")
            if(Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
                String srcFile = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getProjectRoot(), "scripts", "DomainJoin", "CDA-SetIpStack.ps1")
                String scriptDestFile = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAutomationDir(), "scripts", "CDA-SetIpStack.ps1")
                while(!this.uploadFile(srcFile, scriptDestFile, 1) && attempts < retries) {
                    m_aasdk.Log.Error("Unable to upload ${srcFile} to ${scriptDestFile}... sleeping ${FILE_UPLOAD_SLEEP_SECONDS} seconds and trying again (${attempts})")
                    Thread.sleep(Constants.secondsToMilliseonds(FILE_UPLOAD_SLEEP_SECONDS))
                    attempts++
                }
                if(attempts >= retries) {
                    toRet = false
                }
            }
            return toRet
        }
        if(Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
            String renameCompFilename = "CDA-RenameComp-${this.m_machineInfo.getName()}.ini"
            String srcDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "scripts", "DomainJoin")
            String scriptDestDir = m_aasdk.Config.getAutomationDirNps(m_machineInfo.os_type)

            m_aasdk.Log.Debug("Deleting old PS1 files in ${scriptDestDir}")
            AResult deleteOldPowershells = this.execute("del /f /q ${scriptDestDir}\\*.ps1", 10, true, 2)
            m_aasdk.Log.Trace("deleteOldPowershells = ${deleteOldPowershells}")

            if(this.m_machineInfo.osLanguage == Constants.OSLANGUAGE.RUSSIAN){
                String renamecompinifile = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectWorkspace(SystemUtils.IS_OS_LINUX), renameCompFilename)
                File file = new File(renamecompinifile)
                if(file.exists()) {
                    file.delete()
                }
                file.write(Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(m_machineInfo.osLanguage, "ADMINISTRATOR"), 'UTF-16')
                this.uploadFile(renamecompinifile, m_aasdk.Config.joinPaths(scriptDestDir, renameCompFilename), 1, 30)
            }
            while(!this.uploadDirectory(srcDir, scriptDestDir, 1, 30) && attempts < retries) {
                m_aasdk.Log.Error("Unable to upload ${srcDir} to ${scriptDestDir}... sleeping ${FILE_UPLOAD_SLEEP_SECONDS} seconds and trying again (${attempts})")
                Thread.sleep(Constants.secondsToMilliseonds(FILE_UPLOAD_SLEEP_SECONDS))
                attempts++
            }
            if(attempts >= retries) {
                toRet = false
            }
        }

        return toRet
    }

    boolean setNRAStartupOnLogin() {
        m_aasdk.Log.Info("Setting NRA to run on startup on ${this.m_machineInfo.getName()}")
        boolean toRet = true
        int attempts = 0

        if(Constants.OSTYPE.WINDOWS == m_machineInfo.os_type && !m_aasdk.Config.isStageOrProdUpgrade()) {
            String setNraStartupCmd = "reg add HKEY_LOCAL_MACHINE\\Software\\Microsoft\\Windows\\CurrentVersion\\Run /v NativeRestAgent /d \"${m_windowsNRARoot}\\NativeRestAgent.exe ${m_port} ${m_windowsNRARoot}\\Logs\" /f"
            m_aasdk.Log.Info("Adding NativeRestAgent.exe to registry: ${setNraStartupCmd}")
            AResult setupAutoRun = this.execute(setNraStartupCmd, 10, true)
            while(Constants.RESULT_TYPE.SUCCESS != setupAutoRun.ResultType && attempts < EXECUTE_MAX_RETRIES) {
                m_aasdk.Log.Warn("Unable to set NRA to autostart. Sleeping 5 seconds and try again for the ${attempts} time")
                Thread.sleep(Constants.secondsToMilliseonds(5))
                setupAutoRun = this.execute(setNraStartupCmd, 5, true)
                attempts++
            }
            if(Constants.RESULT_TYPE.SUCCESS != setupAutoRun.ResultType || attempts >= FILE_UPLOAD_RETIRES) {
                toRet = false
            }
        }

        return toRet
    }

    boolean deploy() {
        targetVersion = getNraArtifactVersion()
        m_aasdk.Log.Trace("Target NRA Version: ${targetVersion}")
        boolean isAppliance = false
        ['ATD', 'DXL', 'MAR', 'TDM', 'TIE', 'SIEM', 'SWG'].each {
            isAppliance |= m_machineInfo.role.toString().toUpperCase().startsWith(it)
        }
        isAppliance |= FEServerBase.isFEServerRole(m_machineInfo.getRole())

        boolean isWindows = m_machineInfo.os_type == Constants.OSTYPE.WINDOWS
        // Allow Windows or non-Appliance to use NRA to deploy itself
        if((isWindows || !isAppliance) && deployNraWithNra()) {
            m_aasdk.Log.Info("Successfully deployed NRA with NRA")
            if(!uploadProvisioningScripts()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "Provisioning Scripts", this.m_machineInfo.getName())
            }
            if(!setNRAStartupOnLogin()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "Could not set NativeRestAgent.exe to autostart", this.m_machineInfo.getName())
            }
            if(!setNraFirewallPolicy()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "Could not set NativeRestAgent.exe firewall policy", this.m_machineInfo.getName())
            }

            //#TODO Assuming need this here since in case of epo saw 7zip files are not uploaded
            if(m_machineInfo.os_type == Constants.OSTYPE.WINDOWS) {
                if(!upload7ZipToWindows()) {
                    m_aasdk.Log.Error("Unable to upload 7z files to ${m_machineInfo.name}")
                    return false
                }
                String nraLogDirOld = "${m_windowsNRARoot}\\LogsTwoOneZero"
                if(this.directoryExists(nraLogDirOld)) {
                    m_aasdk.Log.Debug("Deleting temp NRA logs.")
                    if(!this.deleteDirectory(nraLogDirOld)) {
                        m_aasdk.Log.Trace("Failed to delete ${nraLogDirOld} on ${this.m_machineInfo.getName()}")
                    }
                }
            }
            return true
        } else {
            AResult shutdownRes = this.shutdownNRA() //Why??
            m_aasdk.Log.Trace("${m_machineInfo.name} is either an appliance or deploy NRA failed. Shutdown NRA result: ${shutdownRes}")
        }

        //m_aasdk.Log.Info("NRA is not running. Proceed with deployment")
        if(!m_prov.isValid()) {
            m_aasdk.Log.Error("Unable to find the object for this Machine ${m_machineInfo.name}")
            return false
        } else if(m_machineInfo.os_type == Constants.OSTYPE.LINUX) {
            if(!setupLinuxAndMacProxies()) {
                m_aasdk.Log.Warn("Could not set machine proxies on ${this.m_machineInfo.getName()}")
            }
            if(!setNraFirewallPolicy()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "Could not set NativeRestAgent.exe firewall policy", this.m_machineInfo.getName())
            }
            deployLinux()
        } else if(m_machineInfo.os_type == Constants.OSTYPE.MAC) {
            if(!setupLinuxAndMacProxies()) {
                m_aasdk.Log.Warn("Could not set machine proxies on ${this.m_machineInfo.getName()}")
            }
            stopLaunchdServiceOnMac("com.mcafee.mis.nra.plist")
            this.shutdownNRA()
            deployMac()
        } else if(m_machineInfo.os_type == Constants.OSTYPE.WINDOWS && (m_machineInfo.getProvisioning() == Constants.PROVISION_TYPE.VSPHERE || m_machineInfo.getProvisioning() == Constants.PROVISION_TYPE.VSPHERE_WINARM)) {
            deployWindowsVmware()
        } else {
            m_aasdk.Log.Warn("Deploying NRA to ${m_machineInfo.os_type} for Machine ${m_machineInfo.name} is not supported without NRA")
            return false
        }

        if(this.waitForNraToBeUp(40)) {
            m_aasdk.Log.Info("Successfully deployed NRA to ${m_machineInfo.name}")
        } else {
            m_aasdk.Log.Error("Unable to deploy NRA to ${m_machineInfo.name}")
        }
        String currentlyRunningVersion = getRunningNraVersion()
        if(StringUtils.isEmpty(targetVersion)) {
            m_aasdk.Log.Warn("targetVersion was null or blank")
        }
        m_aasdk.Log.Trace("NRA is running version ${currentlyRunningVersion}, and target version is ${targetVersion}")
        if(currentlyRunningVersion.toString().contains(targetVersion)) {
            m_aasdk.Log.Info("NRA is already running the correct version.")
        }

        if(m_machineInfo.os_type == Constants.OSTYPE.WINDOWS) {
            if(!upload7ZipToWindows()) {
                m_aasdk.Log.Error("Unable to upload 7z files to ${m_machineInfo.name}")
                return false
            }
        }
        return this.isRunning()
    }

    private boolean setNraFirewallPolicy() {
        m_aasdk.Log.Trace("starting setNraFirewallPolicy()")

        if(Constants.OSTYPE.WINDOWS == m_machineInfo.getOs_type()
            || Constants.OSTYPE.MAC == m_machineInfo.getOs_type()) {
            m_aasdk.Log.Info("No need to setup firewalls for Windows or Mac.")
            return true
        }

        if (FEServerBase.isFEServerRole(m_machineInfo.getRole())) {
            m_aasdk.Log.Info("No need to setup firewalls for FEServer variants.")
            return true
        }

        if (m_machineInfo.os_version.id.contains("BSD")) {
            m_aasdk.Log.Info("Skipping firewall setup for FreeBSD images.")
            return true
        }

        if (m_machineInfo.os_version.id.contains("BSD")) {
            m_aasdk.Log.Info("Skipping firewall setup for FreeBSD images.")
            return true
        }

        String username = "root"
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootPassword()
        if(m_machineInfo.getRole() == Constants.ROLE_TYPE.MWG) {
            password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MWG).getPassword()
        } else if(m_machineInfo.getRole() == Constants.ROLE_TYPE.INTEROPCAAS) {
            password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE).getPassword()
        }

        int port = 22
        if(m_machineInfo.getRole() == Constants.ROLE_TYPE.ATDSERVER) {
            port = 2222
        }

        String ipAddress = getMachineIp()
        if(!m_machineInfo.isIpAddressValid(ipAddress)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Due to invalid IP Address", m_machineInfo.getName())
        }

        SshJ ssh = new SshJ(ipAddress, username, password, m_aasdk, port, 60000)
        ssh.overwriteExisting = true

        if (m_machineInfo.getRole() == Constants.ROLE_TYPE.HXSERVER) {  //HX is a "special" linux variant...
            ssh.setPrologHandler(HXServerBase.getSshJShellProlog(accessKey))

            String fullSourcePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "scripts", "DomainJoin")
            fullSourcePath = "/var/home/root/cda/ControllerMap${fullSourcePath.substring(2).replace('\\', '/')}"

            ArrayList<String> sshCommands = new ArrayList<>()
            sshCommands.add("mkdir -p ${m_linuxNRARoot}")
            sshCommands.add("cp -f ${fullSourcePath}/setup-cda-firewall.sh ${m_linuxNRARoot}")
            sshCommands.add("chmod +x ${m_linuxNRARoot}/setup-cda-firewall.sh")
            sshCommands.add("${m_linuxNRARoot}/setup-cda-firewall.sh > ${m_linuxNRARoot}/cdafirewall.log")

            Enumeration cmdEnum = Collections.enumeration(sshCommands)
            while (cmdEnum.hasMoreElements()) {
                String sshCommand = cmdEnum.nextElement()
                AResult theRes = ssh.execute(sshCommand)
                if(theRes.resultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, "failed to execute ${sshCommand}")
                }
            }
        }
        else {
            //need to open 9092 for NRA for centos 6 appliances
            if(m_machineInfo.getOs_version() in [
                    Constants.OSVERSION.CENTOS6X,
                    Constants.OSVERSION.ORL6X,
                    Constants.OSVERSION.MLOS2X,
                    Constants.OSVERSION.MLOS3X
            ] && Constants.ROLE_TYPE.CLIENT != m_machineInfo.getRole()) {
                m_aasdk.Log.Debug("adding ACCEPT port ${m_port} to iptables for Centos6")
                //TODO - THE BELOW CHECK FOR MLOS3 SHOULD BE REFACTORED HERE AND ANY OTHER LOCATION WE ARE CHECKING FOR MLOS3.  THE machineInfo.OS_VERSION should be set to MLOS3x
                boolean mlos3 = false
                AResult someResult = ssh.execute("uname -a | grep -i \"mlos3\" ", false)
                if(Constants.RESULT_TYPE.SUCCESS == someResult.getResultType() && null != someResult.result) {
                    if(someResult.result.toString().contains("mlos3")) {
                        m_aasdk.Log.Debug("adding ACCEPT port ${m_port} to iptables for MLOS3")
                        mlos3 = true
                    }
                }


                boolean setupIpTables = true
                if(!mlos3) {
                    ArrayList<String> fileList = ssh.listItemsInDirectory("/etc/init.d")
                    if(!fileList.contains('/etc/init.d/iptables')) {
                        setupIpTables = false
                    }
                } else {
                    ArrayList<String> fileList = ssh.listItemsInDirectory("/etc/sysconfig")
                    if(!fileList.contains('/etc/sysconfig/iptables')) {
                        setupIpTables = false
                    }
                }

                ArrayList<String> firewallCommands = new ArrayList<String>()
                if(setupIpTables) {
                    m_aasdk.Log.Debug("IPtables setup will proceed")
                    firewallCommands.add("iptables -A INPUT -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport ${m_port} -j ACCEPT")
                    if(!mlos3) {
                        firewallCommands.add("/etc/init.d/iptables save")
                        firewallCommands.add("/etc/init.d/iptables restart")
                    } else {
                        firewallCommands.add("iptables-save > /etc/sysconfig/iptables")
                        //TODO MAY NEED A RESTART of iptables HERE
                    }
                }

                firewallCommands.each {
                    AResult firewallResult = ssh.execute(it.toString())
                    if(Constants.RESULT_TYPE.SUCCESS != firewallResult.ResultType) {
                        m_aasdk.Log.Warn("Execution failed the first time: ${it.toString()}  Response: ${firewallResult}")
                        Thread.sleep(1000)
                        firewallResult = ssh.execute(it.toString())
                        if(Constants.RESULT_TYPE.SUCCESS != firewallResult.ResultType) {
                            if(it.contains("restart")) {
                                m_aasdk.Log.Warn("Was unable to restart iptables. Try to stop them for now.")
                                firewallResult = ssh.execute("/etc/init.d/iptables stop")
                                m_aasdk.Log.Warn("Execution failed, but we can still continue. Response: ${firewallResult}")
                            } else {
                                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${it.toString()} using SSHJ", m_machineInfo.getName())
                            }
                        }
                    }
                }
            }
        }

        if(Constants.ROLE_TYPE.CLIENT != m_machineInfo.getRole()) {
            m_aasdk.Log.Info("Skipping firewall setup on non-Client VMs. Should save Appliances.")
            return true
        }

        String fullSourcePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "scripts", "DomainJoin")
        if(ssh.uploadFile(fullSourcePath, "/opt/Interop", "setup-cda-firewall.sh")) {
            m_aasdk.Log.Info("Uploaded file setup-cda-firewall.sh to ${m_machineInfo.getName()}")
            AResult oneRes = ssh.execute("chmod +x /opt/Interop/setup-cda-firewall.sh")
            m_aasdk.Log.Trace("oneRes = ${oneRes}")

            AResult twoRes = ssh.execute("/opt/Interop/setup-cda-firewall.sh > ${m_linuxNRARoot}/cdafirewall.log")
            m_aasdk.Log.Trace("twoRes = ${twoRes}")

            if(m_machineInfo.os_version.toString().toLowerCase().contains("ubuntu")) {
                String packageList = "iptables-persistent"
                if(Constants.OSVERSION.UBUNTU1404 != m_machineInfo.os_version) {
                    packageList += " netfilter-persistent"
                }

                //String setDebConf = 'echo iptables-persistent iptables-persistent/autosave_v4 boolean true | debconf-set-selections'
                //setDebConf += 'echo iptables-persistent iptables-persistent/autosave_v6 boolean true | debconf-set-selections'
                // install persistent netfilter stuffs...
                ArrayList<String> updateCmd = new ArrayList<String>()
                updateCmd.add('echo iptables-persistent iptables-persistent/autosave_v4 boolean true | debconf-set-selections')
                updateCmd.add('echo iptables-persistent iptables-persistent/autosave_v6 boolean true | debconf-set-selections')
                updateCmd.add('apt-get update -y')
                updateCmd.add('export DEBIAN_FRONTEND=noninteractive & apt-get -y -o DPkg::options::="--force-confdef" -o DPkg::options::="--force-confnew" install ' + packageList + ' -y')
                updateCmd.each { oneCmd ->
                    AResult threeRes = ssh.execute(oneCmd, false, 180)
                    m_aasdk.Log.Trace("threeRes = ${threeRes}")
                }
            }
            //m_aasdk.Log.Info("Double-tapping setup-cda-firewall.sh so Ubuntu machines work?")
            //AResult threeRes = ssh.execute("/opt/Interop/setup-cda-firewall.sh")
            //m_aasdk.Log.Trace("threeRes = ${threeRes}")
        } else {
            m_aasdk.Log.Debug("Unable to upload file setup-cda-firewall.sh to ${m_machineInfo.getName()}")
            return false
        }

        return true
    }

    public boolean upload7ZipToWindows() {
        String srcFile
        String destFile
        [".exe", ".dll"].each {
            if(m_machineInfo.bitness == Constants.BITNESS.X32)
                srcFile = m_aasdk.getConfig().projectRoot + "/appLayer/7-Zip/7z_x86" + it.toString()
            else
                srcFile = m_aasdk.getConfig().projectRoot + "/appLayer/7-Zip/7z" + it.toString()
            destFile = m_aasdk.Config.getAutomationDir() + "/7-Zip/7z" + it.toString()
            m_aasdk.Log.Trace("Uploading ${srcFile} to ${destFile} inside of upload7ZipToWindows()")
            AResult uploadResult = uploadFile(srcFile, destFile)
            if(Constants.RESULT_TYPE.SUCCESS != uploadResult.ResultType) {
                m_aasdk.Log.Error("Unable to upload 7z${it.toString()} to ${m_machineInfo.name}, error message: ${uploadResult.message}")
                return false
            }
        }
        m_aasdk.Log.Info("Successfully uploaded 7z files to ${m_machineInfo.name}")
        return true
    }

    private deployLinux() {
        m_aasdk.Log.Info("Deploying the NRA to a Linux machine ${m_machineInfo.name}")

        boolean execAsSudo = false
        String username = "root"
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootPassword()
        if(this.m_machineInfo.role == Constants.ROLE_TYPE.INTEROPCAAS) {
            password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE).getPassword()
        } else if(FEServerBase.isFEServerRole(this.m_machineInfo.role)) {
            Credential feCreds = m_aasdk.Config.getCredentials(FEServerBase.getCredentialsType())
            username = feCreds.getUsername()
            password = feCreds.getPassword()
        } else if(m_machineInfo.getRole() == Constants.ROLE_TYPE.MWG) {
            password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MWG).getPassword()
        }

        SshJ ssh
        int port = 22
        if(m_machineInfo.getRole() == Constants.ROLE_TYPE.ATDSERVER) {
            port = 2222
        }

        String ipAddress = getMachineIp()
        if(!m_machineInfo.isIpAddressValid(ipAddress)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Due to invalid IP Address", m_machineInfo.getName())
        }

        ssh = new SshJ(ipAddress, username, password, m_aasdk, port, 60000)
        if (FEServerBase.isFEServerRole(m_machineInfo.getRole())) {
            ssh.setPrologHandler(FEServerBase.getShellPrologForRole(m_machineInfo.getRole()))
            ssh.setSFTPDefault(true)
        }
        ssh.overwriteExisting = true

        File theArtifact = new File(getNraArtifactPath())
        String sourceDirectory = theArtifact.getParent()
        String linuxBinaryName = theArtifact.getName()

        try {
            ArrayList<String> folderCommands = new ArrayList<String>()
            folderCommands.add("rm -f ${m_linuxNRARoot}/*.exe & true")
            folderCommands.add("mkdir ${m_linuxNRARoot}")
            folderCommands.add("chmod 775 ${m_linuxNRARoot}")
            folderCommands.add("chgrp ${username} ${m_linuxNRARoot}")
            folderCommands.each {
                AResult folderResult = ssh.execute(it.toString(), execAsSudo)
                if(Constants.RESULT_TYPE.SUCCESS != folderResult.ResultType) {
                    m_aasdk.Log.Error("Unable to: ${it.toString()}")
                }
            }

            // copy files to Machine
            if(ssh.uploadFile(sourceDirectory, m_linuxNRARoot, linuxBinaryName)) {
                String srcDir = null
                String destDir = null
                String fileName = null
                //FIXME refactor along with OSlayer getOSVersion refactors (block 0-4).
                if(FEServerBase.isFEServerRole(m_machineInfo.getRole())) {
                    srcDir = Helper.joinPathsEx(OSTYPE.WINDOWS, m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "FEServer")
                    destDir = m_linuxNRARoot
                    fileName = "NRA"
                } else if(m_machineInfo.provisioning == Constants.PROVISION_TYPE.AWS) {
                    srcDir = sourceDirectory + "/aws/linux"
                    destDir = "/etc/systemd/system"
                    fileName = "NRA.service"
                } else if(Constants.OSVERSION.REDHAT6X == m_machineInfo.getOs_version() || Constants.OSVERSION.CENTOS6X == m_machineInfo.getOs_version() || Constants.OSVERSION.UBUNTU1404 == m_machineInfo.getOs_version() || Constants.OSVERSION.SUSE11SP4 == m_machineInfo.getOs_version() || Constants.OSVERSION.MLOS2X == m_machineInfo.getOs_version() || Constants.OSVERSION.ORL6X == m_machineInfo.getOs_version()) {
                    srcDir = sourceDirectory + "/centos6"
                    destDir = m_linuxNRARoot
                    fileName = "NRA.sh"
                } else if(m_machineInfo.getOs_version() in [ //FIXME refactor along with OSlayer getOSVersion refactors (block 0-4).
                        Constants.OSVERSION.CENTOS7X,
                        Constants.OSVERSION.CENTOS8X,
                        Constants.OSVERSION.MLOS32,
                        Constants.OSVERSION.MLOS3X,
                        Constants.OSVERSION.SLOS1X,
                        Constants.OSVERSION.ORL7UEK5,
                        Constants.OSVERSION.ORL7X,
                        Constants.OSVERSION.ORL8X,
                        Constants.OSVERSION.ORL9X,
                        Constants.OSVERSION.REDHAT,
                        Constants.OSVERSION.REDHAT7X,
                        Constants.OSVERSION.REDHAT8X,
                        Constants.OSVERSION.REDHAT9X,
                        Constants.OSVERSION.ROCKY8X,
                        Constants.OSVERSION.ROCKY9X,
                        Constants.OSVERSION.ALMA8X,
                        Constants.OSVERSION.ALMA9X,
                        Constants.OSVERSION.SUSE12SP3,
                        Constants.OSVERSION.SUSE12SPX,
                        Constants.OSVERSION.SUSE15SPX,
                        Constants.OSVERSION.UBUNTU1610,
                        Constants.OSVERSION.UBUNTU1704,
                        Constants.OSVERSION.UBUNTU1604,
                        Constants.OSVERSION.UBUNTU1404,
                        Constants.OSVERSION.UBUNTU1804DSK,
                        Constants.OSVERSION.UBUNTU1804SRV,
                        Constants.OSVERSION.UBUNTU1910DSK,
                        Constants.OSVERSION.UBUNTU2004DSK,
                        Constants.OSVERSION.UBUNTU2010DSK,
                        Constants.OSVERSION.UBUNTU2104,
                        Constants.OSVERSION.UBUNTU2110,
                        Constants.OSVERSION.MINT18X,
                        Constants.OSVERSION.MINT20X,
                        Constants.OSVERSION.DEBIAN9X,
                        Constants.OSVERSION.DEBIAN10X,
                        Constants.OSVERSION.FEDW3X,
                        Constants.OSVERSION.FEDS3X,
                        Constants.OSVERSION.AMZ2017,
                        Constants.OSVERSION.AMZ2018,
                        Constants.OSVERSION.UBUNTU2204DSK,
                        Constants.OSVERSION.DEBIAN11X,
                        Constants.OSVERSION.OPSUSE15X,
                        Constants.OSVERSION.OPSUSE16X,
                        Constants.OSVERSION.KALIX,
                        Constants.OSVERSION.FBSD13X,
                        Constants.OSVERSION.MINT21X,
                        Constants.OSVERSION.DEBIAN12X,
                        Constants.OSVERSION.UBUNTU2304DSK,
                        Constants.OSVERSION.UBUNTU2310DSK,
                        Constants.OSVERSION.UBUNTU2304,
                        Constants.OSVERSION.UBUNTU2310,
                        Constants.OSVERSION.AMZ202X,
                        Constants.OSVERSION.UBUNTU2404DSK,
                        Constants.OSVERSION.UBUNTU2504DSK,
                        Constants.OSVERSION.UBUNTU2510DSK,
                        Constants.OSVERSION.REDHAT10X,
                        Constants.OSVERSION.ALMA10X,
                        Constants.OSVERSION.ROCKY10X,
                        Constants.OSVERSION.DEBIAN13X,
                        Constants.OSVERSION.ORL10X,
                        Constants.OSVERSION.SUSE16SPX,
                         Constants.OSVERSION.UBUNTU2604,
                         Constants.OSVERSION.FBSD10X,
                         Constants.OSVERSION.FBSD11X,
                         Constants.OSVERSION.FBSD12X,
                         Constants.OSVERSION.FBSD14X
                ]) {
                    srcDir = sourceDirectory + "/centos7"
                    destDir = "/etc/systemd/system"
                    fileName = "NRA.service"
                }

               if(null != srcDir && null != destDir && null != fileName && !ssh.uploadFile(srcDir, destDir, fileName)) {
                   m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "${fileName} using SSHJ", m_machineInfo.getName())
               }
               if (FEServerBase.isFEServerRole(m_machineInfo.getRole())) {
                   m_aasdk.Log.Info("SSH Upload of NRA_CheckService is required")
                   srcDir = Helper.joinPathsEx(OSTYPE.WINDOWS, m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "FEServer")
                   destDir = m_linuxNRARoot
                   fileName = "NRA_CheckService.sh"
                   if(null != srcDir && null != destDir && null != fileName && !ssh.uploadFile(srcDir, destDir, fileName)) {
                       m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "${fileName} using SSHJ", m_machineInfo.getName())
                   }
               } else {
                   m_aasdk.Log.Info("SSH Upload of NRA_CheckService not required")
               }

            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "${linuxBinaryName} using SSHJ", m_machineInfo.getName())
            }

            ArrayList<String> chmodCommands = new ArrayList<String>()
            chmodCommands.add("chmod +x ${m_linuxNRARoot}/${linuxBinaryName}")
            chmodCommands.add("chown root:root ${m_linuxNRARoot}/${linuxBinaryName}")
            chmodCommands.each {
                AResult initDResult = ssh.execute(it.toString(), execAsSudo)
                if (Constants.RESULT_TYPE.SUCCESS != initDResult.ResultType) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${it.toString()} using SSHJ", m_machineInfo.getName())
                }
            }

            //FIXME refactor along with OSlayer getOSVersion refactors (block 0-4).
            if (FEServerBase.isFEServerRole(m_machineInfo.getRole())) {
                [
                    "chmod +x ${m_linuxNRARoot}/NRA",
                    "chown root:root ${m_linuxNRARoot}/NRA",
                    "chmod +x ${m_linuxNRARoot}/NRA_CheckService.sh",
                    "chown root:root ${m_linuxNRARoot}/NRA_CheckService.sh",
                    "mkdir -p ${m_linuxNRARoot}/Backup",
                    "(mount -o remount,rw /) ;(cp -f ${m_linuxNRARoot}/NRA ${m_linuxNRARoot}/Backup/NRA)",  // Making a copy of NRA.sh and dropping in the /var/home/root/NRA/Backup directory
                    "(mount -o remount,rw /) ;(mv ${m_linuxNRARoot}/NRA /etc/init.d/NRA)" //FEServers have read-only filesystems that require we remount before doing any changes outside of /var/home/root
                ].each {
                    AResult initDResult = ssh.execute(it.toString(), execAsSudo)
                    if(Constants.RESULT_TYPE.SUCCESS != initDResult.ResultType) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${it.toString()} using SSHJ", m_machineInfo.getName())
                    }
                }
            } else if (Constants.OSVERSION.CENTOS6X == m_machineInfo.getOs_version() || Constants.OSVERSION.UBUNTU1404 == m_machineInfo.getOs_version() || Constants.OSVERSION.SUSE11SP4 == m_machineInfo.getOs_version() || Constants.OSVERSION.MLOS2X == m_machineInfo.getOs_version() || Constants.OSVERSION.ORL6X == m_machineInfo.getOs_version()) {
                // Move NRA.sh to /etc/init.d
                [
                    "mkdir -p ${m_linuxNRARoot}/Backup",
                    "cp ${m_linuxNRARoot}/NRA.sh ${m_linuxNRARoot}/Backup/NRA",
                    "mv ${m_linuxNRARoot}/NRA.sh /etc/init.d/NRA",
                    "chmod +x /etc/init.d/NRA",
                    "chown root:root /etc/init.d/NRA"
                ].each {
                    AResult initDResult = ssh.execute(it.toString(), execAsSudo)
                    if(Constants.RESULT_TYPE.SUCCESS != initDResult.ResultType) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${it.toString()} using SSHJ", m_machineInfo.getName())
                    }
                }
            }

            // Add NRA as a system service, and start it
            //FIXME refactor along with OSlayer getOSVersion refactors (block 0-4).
            if (FEServerBase.isFEServerRole(m_machineInfo.getRole()) || Constants.OSVERSION.REDHAT6X == m_machineInfo.getOs_version() || Constants.OSVERSION.CENTOS6X == m_machineInfo.getOs_version() || Constants.OSVERSION.SUSE11SP4 == m_machineInfo.getOs_version() || Constants.OSVERSION.MLOS2X == m_machineInfo.getOs_version() || Constants.OSVERSION.ORL6X == m_machineInfo.getOs_version()) {
                ArrayList<String> serviceCommands = new ArrayList<String>()
                if (FEServerBase.isFEServerRole(m_machineInfo.getRole())) { //for FEServer, we have to give rights to modify the underlying image.
                    serviceCommands.add("echo \"0 */24 * * * root /var/home/root/NRA/NRA_CheckService.sh\" > /etc/cron.d/cda_NRA-Service")
                    serviceCommands.add("(mount -o remount,rw /) &&(chkconfig --add NRA)")  //Without this, it mostly works due to remount in the above block, but it can fail occasionally.

                    // Adding a weekly auto-restart cronjob to the mgmtd process to fix DHCP failures on FE Server
                    serviceCommands.add("echo \"30 2 * * 6 root /opt/tms/bin/mdreq action /pm/actions/restart_process process_name string mgmtd\" > /etc/cron.d/cda_sustaining_ENDPT-227970-mgmtd-restart-workaround")
                    // Restart the crond service to apply the new configuration
                    serviceCommands.add("/opt/tms/bin/mdreq action /pm/actions/restart_process process_name string crond")

                } else {
                    serviceCommands.add("chkconfig --add NRA")
                }
                serviceCommands.add("service NRA start")

                serviceCommands.each {
                    AResult serviceResult = ssh.execute(it.toString(), execAsSudo, 60)
                    if(Constants.RESULT_TYPE.SUCCESS != serviceResult.ResultType) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${it.toString()} using SSHJ", m_machineInfo.getName())
                    }
                }

                AResult statusResult = ssh.execute("service NRA status", execAsSudo)
                m_aasdk.Log.Trace("service NRA status: ${statusResult}")
            } else if(m_machineInfo.getOs_version() in [ //FIXME refactor along with OSlayer getOSVersion refactors (block 0-4).
                    Constants.OSVERSION.CENTOS7X,
                    Constants.OSVERSION.CENTOS8X,
                    Constants.OSVERSION.MLOS32,
                    Constants.OSVERSION.MLOS3X,
                    Constants.OSVERSION.SLOS1X,
                    Constants.OSVERSION.ORL7UEK5,
                    Constants.OSVERSION.ORL7X,
                    Constants.OSVERSION.ORL8X,
                    Constants.OSVERSION.ORL9X,
                    Constants.OSVERSION.REDHAT,
                    Constants.OSVERSION.REDHAT6X,
                    Constants.OSVERSION.REDHAT7X,
                    Constants.OSVERSION.REDHAT8X,
                    Constants.OSVERSION.REDHAT9X,
                    Constants.OSVERSION.ROCKY8X,
                    Constants.OSVERSION.ROCKY9X,
                    Constants.OSVERSION.ALMA8X,
                    Constants.OSVERSION.ALMA9X,
                    Constants.OSVERSION.SUSE12SP3,
                    Constants.OSVERSION.SUSE12SPX,
                    Constants.OSVERSION.SUSE15SPX,
                    Constants.OSVERSION.UBUNTU1610,
                    Constants.OSVERSION.UBUNTU1704,
                    Constants.OSVERSION.UBUNTU1604,
                    Constants.OSVERSION.UBUNTU1804DSK,
                    Constants.OSVERSION.UBUNTU1804SRV,
                    Constants.OSVERSION.UBUNTU1910DSK,
                    Constants.OSVERSION.UBUNTU2004DSK,
                    Constants.OSVERSION.UBUNTU2010DSK,
                    Constants.OSVERSION.UBUNTU2104,
                    Constants.OSVERSION.UBUNTU2110,
                    Constants.OSVERSION.MINT18X,
                    Constants.OSVERSION.MINT20X,
                    Constants.OSVERSION.DEBIAN9X,
                    Constants.OSVERSION.DEBIAN10X,
                    Constants.OSVERSION.FEDS3X,
                    Constants.OSVERSION.FEDW3X,
                    Constants.OSVERSION.AMZ2017,
                    Constants.OSVERSION.AMZ2018,
                    Constants.OSVERSION.UBUNTU2204DSK,
                    Constants.OSVERSION.DEBIAN11X,
                    Constants.OSVERSION.OPSUSE15X,
                    Constants.OSVERSION.OPSUSE16X,
                    Constants.OSVERSION.KALIX,
                    Constants.OSVERSION.MINT21X,
                    Constants.OSVERSION.DEBIAN12X,
                    Constants.OSVERSION.UBUNTU2304DSK,
                    Constants.OSVERSION.UBUNTU2310DSK,
                    Constants.OSVERSION.UBUNTU2304,
                    Constants.OSVERSION.UBUNTU2310,
                    Constants.OSVERSION.AMZ202X,
                    Constants.OSVERSION.UBUNTU2404DSK,
                    Constants.OSVERSION.UBUNTU2504DSK,
                    Constants.OSVERSION.UBUNTU2510DSK,
                    Constants.OSVERSION.REDHAT10X,
                    Constants.OSVERSION.ALMA10X,
                    Constants.OSVERSION.ROCKY10X,
                    Constants.OSVERSION.DEBIAN13X,
                    Constants.OSVERSION.ORL10X,
                    Constants.OSVERSION.SUSE16SPX,
                    Constants.OSVERSION.UBUNTU2604
            ]) {
                ArrayList<String> systemdCommands = new ArrayList<String>()
                //systemdCommands.add("yum install -y glibc.i686 libstdc++.i686")
                systemdCommands.add("systemctl daemon-reload")
                systemdCommands.add("systemctl enable NRA")
                if(Constants.OSVERSION.SUSE12SP3 == m_machineInfo.getOs_version() ||
                   Constants.OSVERSION.SUSE12SPX == m_machineInfo.getOs_version() ||
                   Constants.OSVERSION.SUSE15SPX == m_machineInfo.getOs_version() ||
                   Constants.OSVERSION.OPSUSE15X == m_machineInfo.getOs_version() ||
                   Constants.OSVERSION.OPSUSE16X == m_machineInfo.getOs_version() ||
                   Constants.OSVERSION.SUSE16SPX == m_machineInfo.getOs_version()) {
                    systemdCommands.add("systemctl restart NRA")
                } else {
                    systemdCommands.add("systemctl stop NRA")
                    systemdCommands.add("systemctl start NRA")
                }
                systemdCommands.each {
                    AResult systemdResult = ssh.execute(it.toString(), execAsSudo)
                    if(Constants.RESULT_TYPE.SUCCESS != systemdResult.ResultType) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${it.toString()} using SSHJ", m_machineInfo.getName())
                    }
                }

                AResult journalctlResult = ssh.execute("journalctl -u NRA", execAsSudo)
                m_aasdk.Log.Trace("journalctl -u NRA: ${journalctlResult}")
            } else if (Constants.OSVERSION.UBUNTU1404 == m_machineInfo.getOs_version() ) {
                ArrayList<String> serviceCommands = new ArrayList<String>()

                serviceCommands.add("update-rc.d NRA defaults")
                serviceCommands.add("service NRA start")
                serviceCommands.each {
                    AResult serviceResult = ssh.execute(it.toString(), execAsSudo, 60)
                    if(Constants.RESULT_TYPE.SUCCESS != serviceResult.ResultType) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${it.toString()} using SSHJ", m_machineInfo.getName())
                    }
                }

                AResult statusResult = ssh.execute("service NRA status", execAsSudo)
                m_aasdk.Log.Trace("service NRA status: ${statusResult}")
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error(ex.message)
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.NRADEPLOY, "", m_machineInfo.name)
        } finally {
            if(null != ssh) {
                ssh.finalize()
            }
        }
    }

    private deployMac() {
        m_aasdk.Log.Info("Deploying NRA to an OSX machine ${m_machineInfo.name}")
        String username = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).getUsername()
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).getPassword()

        String ipAddress = getMachineIp()
        if(!m_machineInfo.isIpAddressValid(ipAddress)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Due to invalid IP Address", m_machineInfo.getName())
        }

        SshJ ssh = new SshJ(ipAddress, username, password, m_aasdk)
        ssh.overwriteExisting = true
        try {
            AResult result = ssh.execute("rm -r ${m_macNRARoot}" ,true)
            if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "rm using SSHJ", this.m_machineInfo.getName())
            }

            File theArtifact = new File(getNraArtifactPath())
            String sourceDirectory = theArtifact.getParent()
            String binaryName = theArtifact.getName()
            // copy files to Machine
            if(!ssh.uploadFile(sourceDirectory, m_macNRARoot, binaryName)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "${binaryName} using SSHJ", this.m_machineInfo.getName())
            }
            result = ssh.execute("chmod +x ${m_macNRARoot}/${binaryName}")
            m_aasdk.Log.Info(result.message.toString())
            if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "chmod using SSHJ", this.m_machineInfo.getName())
            }

            String scriptName = "com.mcafee.mis.nra.plist"
            String folderName = "/macos"

            if(m_machineInfo.provisioning != Constants.PROVISION_TYPE.PARALLELS) {
                if(!ssh.uploadFile(sourceDirectory + folderName, m_macNRARoot, scriptName)) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "${scriptName} using SSHJ", this.m_machineInfo.getName())
                }
                result = ssh.execute("mv ${m_macNRARoot}/${scriptName} /Library/LaunchDaemons/", true)
                m_aasdk.Log.Info(result.message.toString())
                if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "mv using SSHJ", this.m_machineInfo.getName())
                }

                result = ssh.execute("chown root:wheel /Library/LaunchDaemons/${scriptName}", true)
                m_aasdk.Log.Info(result.message.toString())
                if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "chown using SSHJ", this.m_machineInfo.getName())
                }
            }
            result = ssh.execute("mkdir -p /var/log/NRA", true)
            if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "mkdir /var/log/NRA using SSHJ", this.m_machineInfo.getName())
            }

            result = ssh.execute("chmod 777 /var/log/NRA", true)
            m_aasdk.Log.Info(result.message.toString())
            if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "chmod /var/log/NRA using SSHJ", this.m_machineInfo.getName())
            }

            result = ssh.execute("launchctl load -wF /Library/LaunchDaemons/${scriptName}", true)
            m_aasdk.Log.Info("Result from executing launchctl load -wF... : ${result}")
            if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                m_aasdk.Log.Error("launchctl load -wF using SSHJ failed on ${this.m_machineInfo.getName()}")
            }

            result = ssh.execute("bash -c \"ps aux | grep NRA\"")
            m_aasdk.Log.Info("result: ${result}")
        } catch(Exception ex) {
            m_aasdk.Log.Error(ex.message)
            m_aasdk.Log.Trace("deployMac() caught Exception", ex)
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.NRADEPLOY, "", m_machineInfo.name)
        } finally {
            if(null != ssh) {
                ssh.finalize()
            }
        }
    }

    private boolean createWindowsNraDirectories(String adminUser, String adminPass) {
        try{
            m_aasdk.Log.Info("Creating NRA directory on ${m_machineInfo.name}")
            String mkdir = "C:\\windows\\system32\\cmd.exe"
            String mkdirNraArgs = "/E:ON /c if not exist \"${m_windowsNRARoot}\" mkdir ${m_windowsNRARoot}"

            if(m_machineInfo.provisioning == Constants.PROVISION_TYPE.VSPHERE) {
                // mkdir C:\Automation\NRA
                int attempts = 0
                //adminUser = Constants.OSLANGUAGE_KEYWORDS.getOSLanguageKeyWords(m_prov.OSLanguage,"ADMINISTRATOR")
                //m_aasdk.Log.Info("Username and password used here is ${m_machineInfo.getOsLanguage()} and ${adminUser} and ${adminPass}")
                long pidTwo = m_prov.startProgramInGuest(username: adminUser, password: adminPass, programPath: mkdir, arguments: mkdirNraArgs)
                while(-1L == pidTwo && attempts < FILE_UPLOAD_RETIRES) {
                    m_aasdk.Log.Error("Unable to execute mkdir using startProgramInGuest. Sleep 15 seconds and try again.")
                    Thread.sleep(Constants.secondsToMilliseonds(15))
                    attempts++
                    pidTwo = m_prov.startProgramInGuest(username: adminUser, password: adminPass, programPath: mkdir, arguments: mkdirNraArgs)
                }
                if(-1L == pidTwo) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "mkdir using startProgramInGuest", this.m_machineInfo.getName())
                    return false
                }

                attempts = 1
                m_aasdk.Log.Trace("Waiting for PID: ${pidTwo}")
                Thread.sleep(Constants.secondsToMilliseonds(2))
                int exitCode = m_prov.getExitCode(pidTwo, adminUser, adminPass)
                m_aasdk.Log.Trace("exitCode: ${exitCode} attempt: ${attempts}")
                while(-1 == exitCode && attempts < FILE_UPLOAD_RETIRES) {
                    m_aasdk.Log.Error("Unable to find pid ${pidTwo} in VM. Sleep 5 seconds and try again.")
                    Thread.sleep(Constants.secondsToMilliseonds(5))
                    attempts++
                    exitCode = m_prov.getExitCode(pidTwo, adminUser, adminPass)
                    m_aasdk.Log.Trace("exitCode: ${exitCode} attempt: ${attempts}")
                }
                if(-1 == exitCode) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "mkdir getExitCode", this.m_machineInfo.getName())
                    return false
                }
                return 0 == exitCode
            } else {
                m_aasdk.Log.Error("Function createWindowsNraDirectories is not implemented for machines that were provisioned outside of vsphere")
                return false
            }
        } catch(Exception ex) {
            StringWriter sw = new StringWriter()
            ex.printStackTrace(new PrintWriter(sw))
            m_aasdk.Log.Warn('Please upload logs to AUTOMATIOO-7124, createWindowsNraDirectories threw an Exception:')
            m_aasdk.Log.Error(sw.toString())
            m_aasdk.Log.Error(ex.message)
            throw ex
        }
    }

    private deployWindowsVmware() {
        if(m_machineInfo.provisioning == Constants.PROVISION_TYPE.VSPHERE) {
            VSphere vsphereProv = m_prov as VSphere
            boolean successfulDeployment = false
            m_aasdk.Log.Info("Deploying the NRA to a Windows Machine ${m_machineInfo.name}")
            //String adminUser = "Administrator"
            Credential defaultCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
            String adminUser = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(m_machineInfo.getOsLanguage(), "ADMINISTRATOR")
            String adminPass = defaultCreds.rootPassword
            if (m_aasdk.Config.isStageOrProdUpgrade()) {
                Credential creds =  m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
                adminPass = creds.password
                adminUser = "${creds.domain}\\${creds.username}"
            } else if (m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
                Credential creds =  m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ORBITNODE)
                adminPass = creds.password
                adminUser = creds.username
            }
            m_aasdk.Log.Info("username used here is deployWindows(): ${adminUser}")
            if (!createWindowsNraDirectories(adminUser, adminPass)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, m_windowsNRARoot, m_machineInfo.getName())
            }

            m_aasdk.Log.Info("Copying NativeRestAgent to ${m_windowsNRARoot} on ${m_machineInfo.name}")
            //fileShare.overwriteExisting = true
            int attempts = 0
            String src = getNraArtifactPath()
            String dest = m_aasdk.Config.joinPaths(m_windowsNRARoot, "NativeRestAgent.exe")

            //Ensuring NRA isn't running before attempting to change it
            vsphereProv.startProgramInGuest(username: adminUser, password: adminPass, programPath: "taskkill.exe", arguments: " /F /IM NativeRestAgent.exe")
            Thread.sleep(500)

            //Ensuring vmware-tools are running before attempting to use them to upload
            VCenterBase vc = vsphereProv.getVCenterInstance()
            CDAVirtualMachine current = vsphereProv.getVmObject()
            HashMap constraints = [tools: true]
            if(!vc.vSphereMachineReady(current, constraints)) {
                m_aasdk.Log.Warn("Rebooting ${current.getName()} to fix VM details in vSphere")
                vsphereProv.waitForGuestOperationsReady(600)
            }
            if(!vc.vSphereMachineReady(current, constraints)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "Rebooting ${current.getName()} did not fix VM details in vSphere, aborting before upload.")
            }

            //Continue on to upload NRA via vmware-tools
            while(!vsphereProv.uploadLocalFiles(src, dest, adminUser, adminPass) && attempts <= FILE_UPLOAD_RETIRES) {
                m_aasdk.Log.Error("Unable to upload NativeRestAgent.exe to ${m_windowsNRARoot}... sleeping ${FILE_UPLOAD_SLEEP_SECONDS} seconds and trying again (${attempts})")
                Thread.sleep(Constants.secondsToMilliseonds(FILE_UPLOAD_SLEEP_SECONDS))
                attempts++
            }
            if(attempts >= FILE_UPLOAD_RETIRES) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "NativeRestAgent.exe", this.m_machineInfo.getName())
            }
            Thread.sleep(500)

            // start NativeRestAgent.exe and wait for it to start
            m_aasdk.Log.Info("Starting NativeRestAgent.exe on ${m_machineInfo.name}")
            long pid = -1
            int overallAttempts = 0
            while(!successfulDeployment && overallAttempts < FILE_UPLOAD_RETIRES) {
                boolean doReboot = false
                int innerAttempts = 0
                if(!doReboot) {
                    pid = m_prov.startProgramInGuest(username: adminUser, password: adminPass, programPath: "${m_windowsNRARoot}\\NativeRestAgent.exe", arguments: "${m_port} ${m_windowsNRARoot}\\Logs")
                    while(-1L == pid && innerAttempts < 3) {
                        m_aasdk.Log.Error("Unable to start NativeRestAgent.exe using startProgramInGuest. Sleep 25 seconds and try again.")
                        Thread.sleep(25000)
                        innerAttempts++
                        pid = m_prov.startProgramInGuest(username: adminUser, password: adminPass, programPath: "${m_windowsNRARoot}\\NativeRestAgent.exe", arguments: "${m_port} ${m_windowsNRARoot}\\Logs")
                    }
                }

                // We failed to start, or we weren't running
                if(!doReboot && -1L == pid) {
                    m_aasdk.Log.Warn("We could not start NRA (pid = ${pid})")
                    doReboot = true
                } else {
                    if(waitForNraToBeUp(30)) {
                        m_aasdk.Log.Info("Successfully deployed NRA to ${this.m_machineInfo.getName()}")
                        AResult ignoreFailures = execute("bcdedit /set {current} bootstatuspolicy ignoreshutdownfailures", 5, true)
                        m_aasdk.Log.Debug("bcdedit.ignoreFailures: ${ignoreFailures}")
                        successfulDeployment = true
                    } else {
                        m_aasdk.Log.Warn("NRA was not running after waiting 30 seconds")
                        doReboot = true
                    }
                }
                if(doReboot) {
                    m_aasdk.Log.Warn("Rebooting, sleeping for 60 seconds and trying NRA deployment again for the ${overallAttempts} time")
                    if(!m_prov.reboot()) {
                        m_aasdk.Log.Warn("We were unable to reboot, so we'll hard PowerOff the VM")
                        if(!m_prov.powerOff()) {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Could not reboot or PowerOff the VM", this.m_machineInfo.getName())
                        } else {
                            m_aasdk.Log.Debug("Successfully called PowerOff for VM. Now call PowerOn")
                            if(!m_prov.powerOn(false, true)) {
                                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Could not Power On the VM", this.m_machineInfo.getName())
                            } else {
                                m_aasdk.Log.Debug("Successfully called PowerOn for VM.")
                            }
                        }
                    }
                    Thread.sleep(Constants.secondsToMilliseonds(60))
                }
                overallAttempts += 1
            }
            if(!successfulDeployment) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "NativeRestAgent.exe failed to start", this.m_machineInfo.getName())
            }

            m_aasdk.Log.Debug("Result of waiting for NRA: ${waitForNraToBeUp(45)}")

            //m_aasdk.Log.Info("Calling uploadProvisioningScripts() for the second time?")
            //if(!uploadProvisioningScripts()) {
            //    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, "Provisioning Scripts", this.m_machineInfo.getName())
            //}

            if(!setNRAStartupOnLogin()) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "Could not set NativeRestAgent.exe to autostart", this.m_machineInfo.getName())
            }
        } else {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "Cannot deploy NRA on Windows withoutNRA for machines that are not provisioned with VSphere. Code not implemented yet.", this.m_machineInfo.getName())
        }
    }

    boolean deleteDirectory(String path) {
        path = Helper.sanitizePathForRemoteMachine(path, m_machineInfo.os_type)

        ArrayList<String> allCommands = new ArrayList<String>()
        String movedPath = "${path}_to_be_deleted"
        if(Constants.OSTYPE.WINDOWS == this.m_machineInfo.os_type) {
            allCommands.add("move /Y ${path} ${movedPath} & rmdir /s /q ${movedPath}")
        } else if(Constants.OSTYPE.LINUX == this.m_machineInfo.os_type) {
            allCommands.add("/bin/rm -rf ${path}")
        } else if(Constants.OSTYPE.MAC == this.m_machineInfo.os_type) {
            allCommands.add("rm -rf ${path}")
        }
        allCommands.each {
            // We don't care whether these succeed or fail...
            AResult theRes = execute(it, 60, true)
            m_aasdk.Log.Trace("deleteDirectory: ${theRes}")
        }

        // We only care if the directory currently exists
        boolean dirExists = directoryExists(path)
        if(dirExists) {
            m_aasdk.Log.Warn("We could not delete the directory: ${path}")
            return false
        } else {
            m_aasdk.Log.Trace("Directory successfully removed: ${path}")
            return true
        }
    }

    boolean createDirectory(String path) {
        path = Helper.sanitizePathForRemoteMachine(path, m_machineInfo.os_type)

        String cmd = ""
        if(Constants.OSTYPE.WINDOWS == this.m_machineInfo.os_type) {
            cmd = "mkdir ${path}"
        } else if (Constants.OSTYPE.LINUX == this.m_machineInfo.os_type) {
            cmd = "/bin/mkdir -p ${path}"
        } else if (Constants.OSTYPE.MAC == this.m_machineInfo.os_type) {
            cmd = "mkdir -p ${path}"
        }
        AResult theRes = execute(cmd, 90, true)
        m_aasdk.Log.Trace("createDirectory: ${theRes}")
        if(null == theRes)
            return false

        boolean createSuccess = theRes.ResultType == Constants.RESULT_TYPE.SUCCESS
        boolean dirPreexisting = null != theRes.result && theRes.result.toString().toLowerCase().contains("already exists")

        return createSuccess || dirPreexisting
    }

    boolean resetLog() {
        boolean toRet = false
        AResult someResult
        try {
            m_aasdk.Log.Info("Attempting resetLog() call to /v1.0/resetlog")
            someResult = this.executePost("/v1.0/resetlog", 5, null, [:], 0)
            // --- Added Debug Logging for Intermittent 500 Errors ---
            if (someResult != null && someResult.httpStatusCode == 500) {
                m_aasdk.Log.Info("DETECTED 500 ERROR in resetLog on ${this.m_machineInfo.getName()}. " +
                        "Details: Type=${someResult.ResultType}, " +
                        "Message=${someResult.getMessage()}, " +
                        "OutputFile=${someResult.OutputFile}, " +
                        "PID=${someResult.PID}")
            }
            // ------------------------------------------------------
            m_aasdk.Log.Trace("Result from resetLog() on ${this.m_machineInfo.getName()}: ${someResult}")
        } catch(HttpResponseException ex) {
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "HttpResponseException caught in resetLog(): (${ex.getStatusCode()})", null)
            m_aasdk.Log.Error("Result from resetLog() on ${this.m_machineInfo.getName()}: ${someResult}")
        } catch(Exception e) {
            m_aasdk.Log.Warn("Exception caught in resetLog() on ${this.m_machineInfo.getName()}: ${e.message}")
            //throw e
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Error while executing with NRA: ${e.message}", null)
        } finally {
            if(someResult != null && someResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                toRet = true
            }
        }
        return toRet
    }

    boolean resetStartTime() {
        boolean toRet = false
        AResult someResult
        try {
            someResult = this.executePost("/v1.0/resetstarttime", 5)
            m_aasdk.Log.Trace("Result from resetStartTime() on ${this.m_machineInfo.getName()}: ${someResult}")
        } catch(HttpResponseException ex) {
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "HttpResponseException caught in resetStartTime(): (${ex.getStatusCode()})", null)
        } catch(Exception e) {
            m_aasdk.Log.Warn("Exception caught in resetStartTime() on ${this.m_machineInfo.getName()}: ${e.message}")
            //throw e
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Error while executing with NRA: ${e.message}", null)
        } finally {
            if(someResult != null && someResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                toRet = true
            }
        }
        return toRet
    }

    //AKA copyFilePost
    AResult uploadFile(String localFile, String fullDestinationPath, int retries=3, int timeout = 10) {
        AResult someResult = null

        File fileToUpload = new File(localFile)
        if(fileToUpload == null) {
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Local file (${localFile}) is invalid", null)
        } else if(!fileToUpload.exists()) {
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Local file (${localFile}) does not exist. Cannot upload.", null)
        } else {
            /*
            String justFolders = new File(fullDestinationPath).getParent()
            justFolders = Helper.sanitizePathForRemoteMachine(justFolders, m_machineInfo.os_type)
            m_aasdk.Log.Trace("justFolders = ${justFolders}, filename: ${fullDestinationPath}")
            if(null != justFolders) {
                if(!directoryExists(justFolders)) {
                    if(!createDirectory(justFolders)) {
                        //Check if dir exists one last time before bailing
                        if(!directoryExists(justFolders)) {
                            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Unable to create destination directory: ${justFolders} Cannot upload.", null)
                        }
                    }
                }
            }
             */
        }

        // We've haven't encountered an error yet...
        if(null == someResult) {
            Map theHeaders = [:]
            theHeaders.put("filename", fullDestinationPath.toString())
            while(retries > 0){
                try {
                    someResult = this.executePost("/v1.0/copyfile", timeout, fileToUpload, theHeaders)
                    if (someResult.getResultType() == Constants.RESULT_TYPE.SUCCESS)
                        retries = 0  //so we don't keep retrying
                }
                catch(HttpResponseException ex) {
                    String msg = "HttpResponseException caught in copyFileTo() on ${this.m_machineInfo.getName()}: ${ex.message}"
                    m_aasdk.Log.Warn(msg)
                    someResult = new AResult(Constants.RESULT_TYPE.ERROR, msg, null)
                }
                catch(Exception e) {
                    m_aasdk.Log.Warn("Exception caught in copyFileTo() on ${this.m_machineInfo.getName()}: ${e.message}")
                    //throw e
                    someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Error while executing with NRA: ${e.message}", null)
                }
                retries = retries - 1
                if (retries > 0) {
                    m_aasdk.Log.Debug("Sleep for 30 seconds and retry")
                    sleep(Constants.secondsToMilliseonds(30))
                }
            }
        }
        
        if (fileToUpload!=null)
            fileToUpload.finalize()

        return someResult
    }

    AResult downloadFile(String fullSourcePath, String localFilePath, int timeout = FILE_DOWNLOAD_MAX_TIMEOUT) {
        AResult someResult

        try {
            byte[] fileBits = this.copyFileGet(fullSourcePath, timeout)
            if(null != fileBits) {
                m_aasdk.Log.Trace("localFilePath = ${localFilePath}")
                File localFile = new File(localFilePath)
                if(localFile.exists()) {
                    localFile.delete()
                } else {
                    File parentFile = new File(localFile.getParent())
                    if(null != parentFile && !parentFile.exists()) {
                        // Create the destination dir if it doesn't exist
                        m_aasdk.Log.Trace("Creating directory: ${parentFile.getPath()}")
                        parentFile.mkdir()
                    }
                }
                localFile.setBytes(fileBits)
                localFile.finalize()
                someResult = new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully downloaded ${fullSourcePath} to ${localFilePath}", localFilePath)
            } else {
                someResult = new AResult(Constants.RESULT_TYPE.ERROR, "No content downloaded from ${fullSourcePath}", null)
            }
        } catch(HttpResponseException ex) {
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "HttpResponseException caught in downloadFile: (${ex.getStatusCode()})", null)
        } catch(Exception e) {
            m_aasdk.Log.Error("Exception caught in downloadFile() on ${this.m_machineInfo.getName()}: ${e.message}")
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Error while executing with NRA: ${e.message}", null)
        }

        return someResult
    }

    AResult execute(String command, int timeoutSeconds, boolean prependCmd = false, int retries = 6) {
        AResult someResult
        if(prependCmd && Constants.OSTYPE.WINDOWS == this.m_machineInfo.os_type) {
            command = "c:\\windows\\system32\\cmd.exe /c ${command}"
        }

        try {
            someResult = this.executePost('/v1.0/execute', timeoutSeconds, command, [:], retries)
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Warn("Exception caught in execute() on ${this.m_machineInfo.getName()}: ${ex.message}")
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "HttpResponseException caught in execute: ${command}  (${ex.getStatusCode()})", null)
        } catch(Exception e) {
            m_aasdk.Log.Warn("Exception caught in execute() on ${this.m_machineInfo.getName()}: ${e.message}")
            m_aasdk.Log.Trace(e)
            //throw e
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Error while executing with NRA: ${e.message}", null)
        }

        return someResult
    }

    AResult executeAsync(String command, int timeoutSeconds, boolean prependCmd = false, int retries = EXECUTE_MAX_RETRIES, boolean noio = false) {
        AResult someResult
        if(prependCmd && Constants.OSTYPE.WINDOWS == this.m_machineInfo.os_type) {
            command = "c:\\windows\\system32\\cmd.exe /c ${command}"
        }

        try {
            if(noio) {
                m_aasdk.Log.Trace("executeAsync() noio = true")
                someResult = this.executePost('/v1.0/execute/asynch/noio', timeoutSeconds, command, [:], retries)
            } else {
                someResult = this.executePost('/v1.0/execute/asynch', timeoutSeconds, command, [:], retries)
            }
        } catch(HttpResponseException ex) {
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "HttpResponseException caught in execute: ${command}  (${ex.getStatusCode()})", null)
        } catch(Exception e) {
            m_aasdk.Log.Error("Exception caught in execute() on ${this.m_machineInfo.getName()}: ${e.message}")
            StringWriter sw = new StringWriter()
            e.printStackTrace(new PrintWriter(sw))
            m_aasdk.Log.Trace(sw)
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Error while executing with NRA: ${e.message}", null)
        }

        return someResult
    }

    AResult getExecuteAsync(int id, int starttime) {
        List<BasicHeader> headers = new ArrayList<BasicHeader>()
        headers.add(new BasicHeader("Content-Type", "text/plain"))
        headers.add(new BasicHeader("Accept", 'text/plain'))
        headers.add(new BasicHeader("pid", id.toString()))
        headers.add(new BasicHeader("starttime", starttime.toString()))
        return this.executeGet("/v1.0/queryproc", 5, headers)
    }

    AResult waitForExecuteAsync(int id, int starttime, int timeoutSeconds) {
        long minSleepMs = 2500
        long maxSleepMs = 10000
        long currentTime = System.currentTimeMillis()
        long endTime = currentTime + Constants.secondsToMilliseonds(timeoutSeconds)

        AResult someResult = getExecuteAsync(id, starttime)
        if(!someResult.Finished) {
            m_aasdk.Log.Trace("NRAgent.waitForExecuteAsync() | Sleep interval range is ${Math.rint(minSleepMs / 1000)} to ${Math.rint(maxSleepMs / 1000)} seconds")
        }
        while(!someResult.Finished && currentTime < endTime) {
            m_aasdk.Log.Trace(someResult)
            if (!someResult.Finished) {
                long sleepIntervalMs = m_aasdk.Helper.getSleepIntervalEx(endTime, minSleepMs, maxSleepMs)
                Thread.sleep(sleepIntervalMs)
                currentTime = System.currentTimeMillis()
                someResult = getExecuteAsync(id, starttime)
            }
        }
        if(currentTime >= endTime && !someResult.Finished) {
            m_aasdk.Log.Trace(someResult)
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Execution via NRA timed out. We waited ${timeoutSeconds} seconds.", null)
        }
        if(someResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Trace(someResult)
        }
        return someResult
    }

    boolean fileExists(String thePath) {
        boolean toRet = this.pathExists(thePath, true)
        m_aasdk.Log.Trace("fileExist: ${toRet} ${thePath}")
        return toRet
    }

    boolean directoryExists(String thePath) {
        boolean toRet = this.pathExists(thePath, false)
        m_aasdk.Log.Trace("directoryExists: ${toRet} ${thePath}")
        return toRet
    }

    AResult shutdownNRA() {
        AResult someResult

        try {
            someResult = executePost("/v1.0/exit", 5, null, [:], 0)
        } catch(HttpResponseException ex) {
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "HttpResponseException caught in shutdownNRA:  (${ex.getStatusCode()})", null)
        } catch(Exception e) {
            m_aasdk.Log.Error("Exception caught in shutdownNRA() on ${this.m_machineInfo.getName()}: ${e.message}")
            //throw e
            someResult = new AResult(Constants.RESULT_TYPE.ERROR, "Error in shutdownNRA(): ${e.message}", null)
        }

        return someResult
    }

    boolean waitForNraToBeUp(long maxSecondsToWait = 600, long resetIntervalSec = 60) {
        boolean isNraActuallyRunning = this.isRunning(5,0)
        m_aasdk.Log.Info("Waiting up to ${maxSecondsToWait} seconds for NRA tool to be up: ${this.m_machineInfo.name}")
        long currentTime = System.currentTimeMillis()
        long startTime = currentTime
        long timeToLive = currentTime + Constants.secondsToMilliseonds(maxSecondsToWait)
        long nextResetTime = currentTime + Constants.secondsToMilliseonds(resetIntervalSec)
        String timingName = "WaitForNraToBeUp ${this.m_machineInfo.masterVM} ${this.m_machineInfo.osLanguage.getId()}"
        m_aasdk.Log.StartTiming(timingName)
        try {
            while(!isNraActuallyRunning && currentTime < timeToLive) {
                Thread.sleep(1000)
                currentTime = System.currentTimeMillis()
                if(resetIntervalSec > 0 && currentTime > nextResetTime) {
                    nextResetTime = currentTime + Constants.secondsToMilliseonds(resetIntervalSec)
                    if(!(this.m_prov instanceof NoOperation)) {  //NO_OP provisioning can't recover the IP
                        if (Config.isRunningInDirtyLab()) {
                            m_aasdk.Log.Info("Reset interval hit.  Retrying without IP reset in dirty lab")
                        } else {
                            m_aasdk.Log.Info("Reset interval hit. Reset IP address and check again.")
                            this.m_machineInfo.setIpAddress(null)
                        }
                    }
                }
                isNraActuallyRunning = this.isRunning(5,0)
            }

            if(isNraActuallyRunning) {
                long duration = currentTime - startTime
                m_aasdk.Log.Info("NRA tool is up and running on ${this.m_machineInfo.name} after ${Constants.millisecondsToSeconds(duration)} seconds")
            } else {
                if(currentTime >= timeToLive) {
                    m_aasdk.Log.Warn("NRA is not running on ${this.m_machineInfo.name} after exceeding our ${maxSecondsToWait} second timeout")
                } else {
                    m_aasdk.Log.Warn("NRA is not running on ${this.m_machineInfo.name}")
                }
                this.m_machineInfo.setIpAddress(null)
                m_aasdk.Log.Trace("Last attempt to check if NRA is running. Reset IP address and check again.")
                isNraActuallyRunning = this.isRunning(5,0)
                m_aasdk.Log.Trace("Is NRA running: ${isNraActuallyRunning}")
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("Caught exception waiting for NRA to be up on ${this.m_machineInfo.name}", ex)
        } finally {
            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("WaitForNraToBeUp", timingName, isNraActuallyRunning, this.m_machineInfo)
        }

        return isNraActuallyRunning
    }

    //Wait for NRA to be up, and running at a specific version. If NRA is up but at the wrong version, keep waiting until the maxSecoundsToWait
    boolean waitForNraToBeUpAndAtVersion(String version, long maxSecondsToWait = 600, long resetIntervalSec = 10) {
        m_aasdk.Log.Info("Waiting up to ${maxSecondsToWait} seconds for NRA tool to be up and at version ${version}: ${this.m_machineInfo.name}")
        String currentlyRunningVersion = ""
        boolean isNraAtTargetVersion = false
        boolean isNraActuallyRunning = false
        long currentTime = System.currentTimeMillis()
        long startTime = currentTime
        long timeToLive = currentTime + Constants.secondsToMilliseonds(maxSecondsToWait)
        long nextResetTime = currentTime + Constants.secondsToMilliseonds(resetIntervalSec)
        String timingName = "WaitForNraToBeUp ${this.m_machineInfo.masterVM} ${this.m_machineInfo.osLanguage.getId()}"
        m_aasdk.Log.StartTiming(timingName)
        try {
            while((!isNraAtTargetVersion || !isNraActuallyRunning) && currentTime < timeToLive) {
                isNraActuallyRunning = this.isRunning(5,0)
                if(isNraActuallyRunning) {
                    currentlyRunningVersion = getRunningNraVersion()
                    if(currentlyRunningVersion == version) {
                        m_aasdk.Log.Info("waitForNraToBeUpAndAtVersion: NRA is up and at the correct version")
                        isNraAtTargetVersion = true
                    } else {
                        m_aasdk.Log.Trace("waitForNraToBeUpAndAtVersion: NRA is up and at the wrong version still. currentlyRunningVersion=${currentlyRunningVersion}")
                    }
                }
                Thread.sleep(1000)
                currentTime = System.currentTimeMillis()
                if(resetIntervalSec > 0 && currentTime > nextResetTime) {
                    nextResetTime = currentTime + Constants.secondsToMilliseonds(resetIntervalSec)
                    if(!(this.m_prov instanceof NoOperation)) {  //NO_OP provisioning can't recover the IP
                        if (Config.isRunningInDirtyLab()) {
                            m_aasdk.Log.Info("Reset interval hit.  Retrying without IP reset in dirty lab")
                        } else {
                            m_aasdk.Log.Info("Reset interval hit. Reset IP address and check again.")
                            this.m_machineInfo.setIpAddress(null)
                        }
                    }
                }
            }

            long duration = currentTime - startTime
            if(isNraActuallyRunning && isNraAtTargetVersion) {
                m_aasdk.Log.Info("NRA tool is up and running at the correct version on ${this.m_machineInfo.name} after ${Constants.millisecondsToSeconds(duration)} seconds")
            } else {
                m_aasdk.Log.Warn("NRA tool is either not up or not running at the correct version on ${this.m_machineInfo.name} after ${Constants.millisecondsToSeconds(duration)} seconds")
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("Caught exception waiting for NRA to be up on ${this.m_machineInfo.name}", ex)
        } finally {
            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("WaitForNraToBeUp", timingName, isNraActuallyRunning, this.m_machineInfo)
        }

        return (isNraActuallyRunning && isNraAtTargetVersion)
    }

    boolean isRunning(int timeoutSeconds = NRA_MINIMUM_SOCKET_TIMEOUT_SEC, int retries = 2) {
        this.suppressFailures = true
        AResult fromGet = this.executeGet("/v1.0/status", timeoutSeconds, null, retries)
        this.suppressFailures = false
        boolean toReturn = (200 == fromGet.httpStatusCode)
        if(toReturn && !fromGet.DumpFile.isEmpty()){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.WINDOWS_CRASH_FAILURE, fromGet.DumpFile,machineFqdn)
        }
        //m_aasdk.Log.Trace("isRunning: ${toReturn}")
        return toReturn
    }

    private boolean pathExists(String thePath, boolean isFile = true) {
        boolean toRet = false
        AResult someResult
        Map theHeaders = [:]

        String postUrl = "/v1.0/exists/"
        if(isFile)
            postUrl += "file"
        else
            postUrl += "directory"

        theHeaders.put("path", thePath.toString())
        try {
            m_aasdk.Log.Trace("Exists: ${postUrl} ${thePath}")
            someResult = this.executePost(postUrl, NRA_MINIMUM_SOCKET_TIMEOUT_SEC, null, theHeaders)
            toRet = Boolean.parseBoolean(someResult.result.toString())
        } catch(Exception ex) {
            m_aasdk.Log.Error("Unable to POST to ${postUrl} with NRA: ${ex.message}")
        }

        if(!toRet) {
            m_aasdk.Log.Trace("Dir doesn't exist: ${thePath}")
        }
        return toRet
    }

    private byte[] copyFileGet(String fullSourcePath, int timeout) {
        List<BasicHeader> headers = new ArrayList<BasicHeader>()
        headers.add(new BasicHeader("Content-Type", "text/plain"))
        headers.add(new BasicHeader("Accept", 'application/data'))
        headers.add(new BasicHeader("filename", fullSourcePath))

        String errMsg = ""
        byte[] toReturn = null
        CloseableHttpResponse httpResponse
        CloseableHttpClient httpClient

        try {
            HttpGet httpGet = new HttpGet(this.getUrl() + "/v1.0/copyfile")

            headers.each { h ->
                httpGet.addHeader(h.getName(), h.getValue())
            }

            // set the connection timeout
            RequestConfig config = RequestConfig.custom().setConnectTimeout(timeout).build();
            httpClient = HttpClients.custom().setDefaultRequestConfig(config).build();

            httpResponse = httpClient.execute(httpGet)

            if(httpResponse.getStatusLine().getStatusCode() != 200) {
                m_aasdk.Log.Warn("Failed : HTTP status code : " + httpResponse.getStatusLine().getStatusCode())
                m_aasdk.Log.Warn(new String(EntityUtils.toByteArray(httpResponse.getEntity()), "UTF-8"))
            } else {
                toReturn = EntityUtils.toByteArray(httpResponse.getEntity())
            }
            if(null != toReturn && toReturn.length > 0)
                m_aasdk.Log.Trace("Downloaded ${toReturn.length} bytes")
            return toReturn
        } catch(MalformedURLException e) {
            errMsg = "Exception during copyFileGet(${url}) on ${this.m_machineInfo.getName()}: (MalformedURLException): ${e.message}"
        } catch(IOException e) {
            errMsg = "Exception during copyFileGet(${url}) on ${this.m_machineInfo.getName()}: (IOException): ${e.message}"
        } finally {
            if(null != httpResponse) {
                httpResponse.close()
            }
            if (null != httpClient) {
                httpClient.close()
            }
            if(null == toReturn && errMsg.length() > 0) {
                m_aasdk.Log.Warn(errMsg)
            }
        }
        return toReturn
    }

    private AResult executeGet(String url, int timeoutSeconds = 5, List<BasicHeader> headers = null, int retries = EXECUTE_MAX_RETRIES, boolean logRequest = true) {
        String errMsg = ""
        AResult toReturn = null
        HttpGet httpGet = new HttpGet(this.getUrl() + url)

        if (null == headers) {
            headers = new ArrayList<BasicHeader>()
            headers.add(new BasicHeader("Content-Type", "text/plain"))
            headers.add(new BasicHeader("Accept", 'text/plain'))
            headers.add(new BasicHeader("Content-Length", "0"))
        }

        headers.each { h ->
            httpGet.addHeader(h.getName(), h.getValue())
        }

        boolean ioException = true
        int attempts = 0
        while (ioException && attempts <= retries) {
            RequestConfig.Builder rcb = RequestConfig.custom()
            if(null != rcb) {
                if(timeoutSeconds != 0) {
                    rcb.setSocketTimeout(Constants.secondsToMilliseonds(Math.max(NRA_MINIMUM_SOCKET_TIMEOUT_SEC, timeoutSeconds)))
                }
                rcb.setConnectTimeout(NRA_CONNECTION_TIMEOUT_MS)
                rcb.setConnectionRequestTimeout(NRA_CONNECTION_TIMEOUT_MS)
                RequestConfig rc = rcb.build()
                if(null != rc) {
                    httpGet.setConfig(rc)
                } else {
                    m_aasdk.Log.Trace("rc is null")
                }
            } else {
                m_aasdk.Log.Trace("rcb is null")
            }

            CloseableHttpResponse httpResponse
            CloseableHttpClient theClient = HttpClients.createDefault()

            try {
                if(logRequest) {
                    m_aasdk.Log.Trace(httpGet.toString() + " " + httpGet.getAllHeaders().collect {it.toString()})
                }
                httpResponse = theClient.execute(httpGet)
                toReturn = new AResult(httpResponse)
                int httpCode = httpResponse.getStatusLine().getStatusCode()
                if(!suppressFailures && 200 != httpCode) {
                    m_aasdk.Log.Warn("HTTP status code: ${httpCode}")
                    m_aasdk.Log.Trace("Full GET Response: ${toReturn.toString()}")
                } else {
                    ioException = false
                }
            } catch(MalformedURLException e) {
                errMsg = "MalformedURLException during executeGet(${url}) on ${this.m_machineInfo.getName()}: ${e.message}"
                ioException = false
            } catch(IOException e) {
                if(null != e.message && e.message.toLowerCase().contains("Connection refused"))
                    errMsg = "IOException connecting to ${this.m_machineInfo.getName()}. Connection refused"
                else
                    errMsg = "IOException during executeGet(${url}) on ${this.m_machineInfo.getName()}: ${e.message} retry: ${attempts}"
                if(attempts < retries) {
                    m_aasdk.Log.Trace("Sleeping 10 seconds")
                    Thread.sleep(Constants.secondsToMilliseonds(10))
                }
            } finally {
                try {
                    if(attempts == 2) {
                        if (Config.isRunningInDirtyLab()) {
                            m_aasdk.Log.Info("Reset interval hit.  Retrying without IP reset in dirty lab")
                        } else if(FEServerBase.isFEServerRole(m_machineInfo.role) || m_machineInfo.role == Constants.ROLE_TYPE.SIEM ||
                            m_machineInfo.role == Constants.ROLE_TYPE.SOSERVER || (m_prov instanceof NoOperation)) {
                            m_aasdk.Log.Trace("Don't reset IP address cuz these machines don't return nicInfo")
                        } else  {
                            m_aasdk.Log.Trace("Query the VM for the IP address again. The VM may have switched IP addresses after booting")
                            // Force an IP address update with vSphere by passing in null here... just in case the VM switched IPs after booting
                            String ipAddress = getMachineIp(null)
                            m_aasdk.Log.Trace("Resetting IP address returned IP=${ipAddress} for ${this.m_machineInfo.getName()}")
                            httpGet.setURI(URI.create(this.getUrl() + url))
                        }
                    }
                    if(null != httpResponse) {
                        httpResponse.close()
                    }
                    if(null != theClient) {
                        theClient.close()
                    }
                } catch(Exception ex) {
                    m_aasdk.Log.Trace("Exception in executeGet Finally: ${ex.message}", ex)
                } finally {
                    attempts++
                }
            }
        }
        if(null == toReturn) {
            if(!suppressFailures)
                m_aasdk.Log.Warn(errMsg)
            toReturn = new AResult(Constants.RESULT_TYPE.ERROR, errMsg, null)
        }

        return toReturn
    }

    private static int calcFileTransferTimeout(long fileSizeInBytes) {
        if(fileSizeInBytes <= MINIMUM_FILE_TRANSFER_SPEED_BYTES_PER_SEC) {
            return NRA_MINIMUM_SOCKET_TIMEOUT_SEC
        } else {
            return new DecimalFormat("#").parse((fileSizeInBytes / MINIMUM_FILE_TRANSFER_SPEED_BYTES_PER_SEC).toString()).intValue()
        }
    }

    public AResult copyFileFromShare(String sourceFile, String destFile, int timeout) {
        Map theHeaders = [:]
        theHeaders["source"] = sourceFile
        theHeaders["destination"] = destFile
        theHeaders["username"] = "cdareadonly"
        theHeaders["password"] = "readonly"
        return executePost("/v1.0/downloadfile", timeout, null, theHeaders)
    }

   private AResult executePost(String url, int timeoutSeconds, Object theBody = null, Map moreHeaders = [:], int retries = EXECUTE_MAX_RETRIES) {
        String errMsg = ""
        AResult toReturn = null

        // 1. Setup Timeouts (Increased for RHEL stability)
        // RHEL connections in labs often need more than the default 5s to handshake
        int connectionTimeout = Math.max(NRA_CONNECTION_TIMEOUT_MS, 15000)
        int socketTimeout = Constants.secondsToMilliseonds(Math.max(timeoutSeconds, NRA_MINIMUM_SOCKET_TIMEOUT_SEC))

        // 2. Initialize the Request Object
        HttpPost httpPost = new HttpPost(this.getUrl() + url)

        // 3. Handle Headers (Replacing the nvps list)
        httpPost.addHeader("Content-Type", "text/plain")
        httpPost.addHeader("Accept", "text/plain")
        moreHeaders.each { k, v ->
            httpPost.addHeader(k.toString(), v.toString())
        }

            if(null != theBody) {
                if(theBody instanceof String) {
                    //m_aasdk.Log.Trace("String body")
                    StringEntity strInput = new StringEntity(theBody)
                    strInput.setContentType("text/plain")
                    strInput.setContentEncoding("UTF-8")
                    httpPost.setEntity(strInput)
                } else if(theBody instanceof File) {
                    File localFile = (File) theBody
                    m_aasdk.Log.Trace("File body with size: ${localFile.size()}")
                    FileInputStream is = new FileInputStream(localFile)
                    httpPost.setEntity(new InputStreamEntity(is, localFile.size(), ContentType.APPLICATION_OCTET_STREAM))
                    // Adjust timeout for large file transfers
                    socketTimeout = Math.max(socketTimeout, Constants.secondsToMilliseonds(calcFileTransferTimeout(localFile.size())))
                }
            }

        // 5. Retry Loop with Shared Client (Resource Efficient)
        CloseableHttpClient theClient = HttpClients.createDefault()
        int attempts = 0
        boolean ioException = true

        try {
            while (ioException && attempts <= retries) {
                try {
                    // Set Config for this specific attempt
                    RequestConfig rc = RequestConfig.custom()
                            .setConnectTimeout(connectionTimeout)
                            .setConnectionRequestTimeout(connectionTimeout)
                            .setSocketTimeout(socketTimeout)
                            .build()
                    httpPost.setConfig(rc)

                    m_aasdk.Log.Trace("Attempt ${attempts + 1} of ${retries + 1} to ${httpPost.getURI()}")

                    theClient.execute(httpPost).withCloseable { httpResponse ->
                        toReturn = new AResult(httpResponse)
                        int httpCode = httpResponse.getStatusLine().getStatusCode()

                        if (!suppressFailures && (httpCode < 200 || httpCode >= 300)) {
                            m_aasdk.Log.Warn("HTTP status code: ${httpCode}")
                        } else {
                            ioException = false // Success or suppressed failure
                        }
                    }
                } catch (IOException e) {
                    errMsg = "Exception during executePost(${url}) on ${this.m_machineInfo.getName()}: (IOException): ${e.message} retry: ${attempts}"
                    m_aasdk.Log.Trace(errMsg)

                    if (attempts < retries) {
                        // Logic for IP Reset on the 3rd attempt (attempts == 2)
                        if (attempts == 2) {
                            handleIpReset(url, httpPost)
                        }
                        m_aasdk.Log.Trace("Sleeping 10 seconds before retry...")
                        Thread.sleep(10000)
                    }
                } catch (Exception e) {
                    errMsg = "Non-IO Exception: ${e.message}"
                    m_aasdk.Log.Trace(errMsg, e)
                    break // Don't retry on logic/coding errors
                } finally {
                    attempts++
                }
            }
        } finally {
            theClient.close() // Close client once after all retries
        }

        if (null == toReturn) {
            toReturn = new AResult(Constants.RESULT_TYPE.ERROR, errMsg, null)
        }

        return toReturn
    }

    // Helper for the IP Reset logic to keep the main method clean
    private void handleIpReset(String url, HttpPost httpPost) {
        if (Config.isRunningInDirtyLab()) {
            m_aasdk.Log.Info("In dirty lab, skipping IP reset.")
        } else if (FEServerBase.isFEServerRole(m_machineInfo.role) ||
                   m_machineInfo.role == Constants.ROLE_TYPE.SIEM) {
            m_aasdk.Log.Trace("Skipping IP reset for this role type.")
        } else {
            m_aasdk.Log.Trace("Refreshing VM IP address...")
            String ipAddress = getMachineIp(null)
            httpPost.setURI(URI.create(this.getUrl() + url))
            m_aasdk.Log.Trace("URI reset to: ${httpPost.getURI()}")
        }
    }

    long getStartupTime(boolean logRequest = true) {
        long toRet = -1

        this.suppressFailures = true
        AResult fromGet = this.executeGet("/v1.0/starttimestatus", NRA_MINIMUM_SOCKET_TIMEOUT_SEC, null, 2, logRequest)
        this.suppressFailures = false
        if(Constants.RESULT_TYPE.SUCCESS == fromGet.ResultType || 400 == fromGet.httpStatusCode) {
            try {
                if(!fromGet.DumpFile.isEmpty()){
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.WINDOWS_CRASH_FAILURE,fromGet.DumpFile,machineFqdn)
                }

                if(fromGet.result != null){
                    toRet = Long.parseLong(fromGet.result.toString())
                } else {
                    toRet = fromGet.getStartTime().toLong()
                }
            } catch (Exception ignore) {
                // NoOp
            }
        }
        return toRet
    }

    boolean uploadDirectory(String sourceDir, String destinationDir, int retries = 3, int timeout = 10) {
        boolean theResult = true

        ArrayList<File> theArrayList = new File(sourceDir).listFiles()
        if(null != theArrayList) {
            boolean latestRes = true
            theArrayList.forEach {
                if(it.isDirectory()) {
                    //String finalDestinationDir = escapeForwardSlashes(destinationDir + "/" + it.name.toString())
                    String finalDestinationDir = destinationDir + "/" + it.name.toString()
                    latestRes = uploadDirectory(it.toString(), finalDestinationDir, retries, timeout)
                    if(!latestRes) {
                        m_aasdk.Log.Trace("Failed to upload directory ${it.toString()} to ${finalDestinationDir}")
                    }
                } else {
                    latestRes = uploadFile("${sourceDir}/${it.name}", "${destinationDir}/${it.name}", retries, timeout).ResultType == Constants.RESULT_TYPE.SUCCESS
                    if(!latestRes) {
                        m_aasdk.Log.Trace("Failed to upload file ${sourceDir}/${it.name} to ${destinationDir}/${it.name}")
                    }
                }
                theResult &= latestRes
            }
        } else {
            m_aasdk.Log.Warn("Source Directory does not exist: ${sourceDir}")
            theResult = false
        }

        return theResult
    }

    /* Renames the sourceDir to the string passed as renamedDir.
     * sourceDir: Full path to the directory to be renamed.
     * renamedDir: Name of the dir we would rename sourceDir to.
     */
    boolean renameDir(String sourceDir, String renamedDir) {
        sourceDir = Helper.sanitizePathForRemoteMachine(sourceDir, m_machineInfo.os_type)
        if(Constants.OSTYPE.WINDOWS == this.m_machineInfo.os_type) {
            // Assume Windows, add code later for Linux/Mac OS
            String parentDir = new File(sourceDir).getParent()
            String cmd = "ren ${sourceDir} ${renamedDir}"

            AResult theRes = this.execute(cmd, 60, true)
            String localPath = "${parentDir}\\${renamedDir}"
            if(Constants.RESULT_TYPE.SUCCESS == theRes.ResultType) {
                if(this.pathExists(localPath, false)) {
                    m_aasdk.Log.Trace("Renamed Directory Exists: ${localPath}")
                    return true
                }
            }
        } else {
            m_aasdk.Log.Error("renameDir() is not implemented for other OS types.")
        }
        return false
    }

    ArrayList<String> remoteFileList(String remoteDir) {
        return remoteListing(remoteDir, true)
    }

    ArrayList<String> remoteDirectoryList(String remoteDir) {
        return remoteListing(remoteDir, false)
    }

    private ArrayList<String> remoteListing(String remoteDir, boolean getFiles = true) {
        remoteDir = Helper.sanitizePathForRemoteMachine(remoteDir, m_machineInfo.os_type)

        // Assume Windows
        String remoteResultFile
        String cmd
        if(getFiles) {
            remoteResultFile = "C:\\Automation\\fileList.txt"
            cmd = "dir /s /b /a:-d ${remoteDir} > ${remoteResultFile}"
        } else {
            remoteResultFile = "C:\\Automation\\dirList.txt"
            cmd = "dir /s /b /a:d ${remoteDir} > ${remoteResultFile}"
        }

        if(Constants.OSTYPE.LINUX == this.m_machineInfo.os_type) {
            if(getFiles) {
                remoteResultFile = "/tmp/fileList"
                cmd = "find ${remoteDir} -type f > ${remoteResultFile}"
            } else {
                remoteResultFile = "/tmp/dirList"
                cmd = "find ${remoteDir} -type d > ${remoteResultFile}"
            }
            cmd = "bash -c \"${cmd}\""
        } else if (Constants.OSTYPE.MAC == this.m_machineInfo.os_type) {
            if(getFiles) {
                remoteResultFile = "/tmp/fileList"
                cmd = "find ${remoteDir} -type f > ${remoteResultFile}"
            } else {
                remoteResultFile = "/tmp/dirList"
                cmd = "find ${remoteDir} -type d > ${remoteResultFile}"
            }
            cmd = "bash -c \"${cmd}\""
        }

        AResult theRes = this.execute(cmd, 60, true)
        if(Constants.RESULT_TYPE.SUCCESS == theRes.ResultType) {
            String localPath = "C:\\tmp\\listing-${this.m_machineInfo.name}.txt"
            if(new File(localPath).exists()) {
                new File(localPath).delete()
            }
            if(downloadFile(remoteResultFile, localPath)) {
                return new File(localPath).readLines()
            }
        }
        return new ArrayList<String>()
    }

    private static String escapeForwardSlashes(String thePath) {
        while(thePath.contains('/')) {
            thePath = thePath.replace('/', SLASH)
        }
        while(thePath.contains(SLASH + SLASH)) {
            thePath = thePath.replace(SLASH + SLASH, SLASH)
        }

        return thePath
    }

    int fileCountInLocalDirectory(String directory) {
        int count = 0
        File f = new File(directory)
        File[] files = f.listFiles()
        files.each { file ->
            if (file.isDirectory()) {
                count =  count + fileCountInLocalDirectory(file.getAbsolutePath())
            } else {
                count++
            }
        }
        return count
    }

    int fileCountInRemoteDirectory(String directory) {
        int count = 0
        ArrayList<String> allPaths = this.remoteFileList(directory)
        allPaths.each {
            String fullRemotePath = it.trim()
            if (it == "." || it == "..") {
                m_aasdk.Log.Trace("Root")
            } else if(this.directoryExists(fullRemotePath)) {
                count = count + fileCountInDirectory(fullRemotePath)
            } else {
               count++
            }
        }
        return count
    }

    boolean matchFileCountInDirectories(String source, String destination) {
        source = Helper.sanitizePathForRemoteMachine(source, m_machineInfo.os_type)
        destination = escapeForwardSlashes(destination)

        int sourceCount = fileCountInRemoteDirectory(source)
        m_aasdk.Log.Trace("Source directory: "+source)
        m_aasdk.Log.Trace("Source count: "+sourceCount.toString())

        int destinationCount = fileCountInLocalDirectory(destination)
        m_aasdk.Log.Trace("Destination directory: "+destination)
        m_aasdk.Log.Trace("Destination count: "+destinationCount.toString())

        if(sourceCount == destinationCount)
            return true
        else
            return false
    }

    boolean downloadDirectory(String sourceDir, String destinationDir) {
        sourceDir = Helper.sanitizePathForRemoteMachine(sourceDir, m_machineInfo.os_type)
        destinationDir = escapeForwardSlashes(destinationDir)

        m_aasdk.Log.Trace("sourceDir = ${sourceDir}")

        boolean theResult = true
        if(!this.directoryExists(sourceDir)) {
            m_aasdk.Log.Warn("Remote path does not exist: ${sourceDir}")
            return false
        }

        ArrayList<String> allRemoteFilePathes = this.remoteFileList(sourceDir)

        allRemoteFilePathes.each {
            //m_aasdk.Log.Trace("it = ${it}")
            String fullRemotePath = it.trim()
            String nextDest = Config.joinPaths(destinationDir, fullRemotePath.replaceAll("(?i)" + Pattern.quote(sourceDir), EMPTY))
            //m_aasdk.Log.Trace("nextSrc = ${nextSrc}")
            //m_aasdk.Log.Trace("nextDest = ${nextDest}")
            if (it == "." || it == "..") {
                m_aasdk.Log.Trace("Eating current dir or parent dir ${it}")
            } else if(this.directoryExists(fullRemotePath)) {
                m_aasdk.Log.Debug("fullRemotePath: ${fullRemotePath} nextDest ${nextDest}")
                theResult &= downloadDirectory(fullRemotePath, nextDest)
            } else {
                AResult downloadRes = downloadFile(fullRemotePath, nextDest)
                if(null != downloadRes)
                    theResult &= Constants.RESULT_TYPE.SUCCESS == downloadRes.ResultType
                else
                    theResult &= false
            }
        }

        return theResult
    }

    boolean isIdle(int threshold = 10) {
        boolean toRet = false
        if(Constants.OSTYPE.WINDOWS == this.m_machineInfo.os_type) {
            String isIdleCmd = "powershell -command \"Get-CimInstance -Namespace root/cimv2 -ClassName Win32_Processor | Select-Object LoadPercentage\""
            if(m_machineInfo.os_version.order < Constants.OSVERSION.WIN8.order) {
                isIdleCmd = "wmic cpu get loadpercentage"
            }

            AResult theRes = execute(isIdleCmd, 5, true)
            //m_aasdk.Log.Info("theRes: ${theRes}")
            if(null != theRes.result && theRes.result.toString().toLowerCase().contains("loadpercentage")) {
                String asStr = theRes.result.toString().toLowerCase().replace("loadpercentage", "").trim()
                asStr = asStr.replace("--------------", "").trim()

                //m_aasdk.Log.Info("asStr: *${asStr}*")
                try {
                    int usage = Integer.parseInt(asStr)
                    if(usage <= threshold) {
                        toRet = true
                    }
                } catch(Exception ignore) {
                    // https://docs.microsoft.com/en-us/troubleshoot/windows-server/performance/rebuild-performance-counter-library-values#re-add-the-extensible-counters
                    execute("lodctr.exe /R", 5, true)
                }
            }
        }
        return toRet
    }

    /* Stop daemons on a mac os machine */
    boolean stopLaunchdServiceOnMac(String label) {
        m_aasdk.Log.Info("Stop launchd service for ${label} on ${m_machineInfo.name}")

        Credential sshCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC)
        SshJ ssh = new SshJ(this.getMachineIp(), sshCreds.getUsername(), sshCreds.getPassword(), m_aasdk)
        ssh.overwriteExisting = true
        try {
            AResult result = ssh.execute("launchctl unload /Library/LaunchDaemons/${label}", true)
            m_aasdk.Log.Info("Result executing cmd: ${result}")
            if (Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                m_aasdk.Log.Error(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "load nra plist using SSHJ", this.m_machineInfo.getName())
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error(ex.message)
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.NRADEPLOY, "", m_machineInfo.name)
        } finally {
            if(null != ssh) {
                ssh.finalize()
            }
        }
    }

    boolean setupLinuxAndMacProxies() {
        boolean proxyWasSetup = true

        //We have other ways to deal with FE Servers and their proxy setup
        if(FEServerBase.isFEServerRole(m_machineInfo.role)) {
            return true
        }

        //Machine theMach = new Machine(m_aasdk, m_machineInfo)
        AResult theRes
        SshJ ssh
        Credential sshCreds
        if(Constants.OSTYPE.LINUX == m_machineInfo.os_type) {
            sshCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX)
            if(m_machineInfo.role == Constants.ROLE_TYPE.ATD || m_machineInfo.role == Constants.ROLE_TYPE.ATDINSTALL || m_machineInfo.role == Constants.ROLE_TYPE.ATDSERVER){
                ssh = new SshJ(this.getMachineIp(), sshCreds.getRootUsername(), sshCreds.getRootPassword(), m_aasdk,2222)
            } else if(m_machineInfo.role == Constants.ROLE_TYPE.INTEROPCAAS){
                sshCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE)
                ssh = new SshJ(this.getMachineIp(),"root", sshCreds.getPassword(), m_aasdk)
            } else {
                ssh = new SshJ(this.getMachineIp(), sshCreds.getRootUsername(), sshCreds.getRootPassword(), m_aasdk)
            }
        } else {
            sshCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC)
            ssh = new SshJ(this.getMachineIp(), sshCreds.getUsername(), sshCreds.getPassword(), m_aasdk)
        }

        Credential domainCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN, m_machineInfo.getDomain())

        ArrayList<String> proxyCmds = new ArrayList<String>()
        if(Constants.OSTYPE.LINUX == m_machineInfo.os_type) {
            // Adding proxy to cda_proxy.sh
            proxyCmds = m_aasdk.Config.getCommandsForSubsets(m_machineInfo.getName(), m_machineInfo.getFqdn(m_aasdk.Config.getDomain()), [8] as int[])
        }

        //If any of these strings are contained in the os_version, setup the proxy //FIXME refactor along with OSlayer getOSVersion refactors (block 0-4).
        if(['cent', 'redhat', 'orl', 'mlos', 'fed','amz','rocky', 'slos'].any{ m_machineInfo.os_version.toString().toLowerCase().contains(it) }) {
            String detectProxy = "bash -c \"grep 'proxy' /etc/yum.conf | wc -l\'"
            AResult proxyDetectRes = ssh.execute(detectProxy, false, 30)
            if(proxyDetectRes.result == null || proxyDetectRes.result.contains("0")) {
                proxyCmds += "echo 'proxy=http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}' >> /etc/yum.conf"
            } else {
                proxyCmds += "sed -i 's#^proxy=.*#proxy=http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}#g' /etc/yum.conf"
            }

            if(m_machineInfo.os_version.toString().toLowerCase().contains("redhat")) {
                proxyCmds.add("sed -i \"s/^proxy_hostname.*/proxy_hostname=${m_aasdk.Config.getInternalProxy()}/g\" /etc/rhsm/rhsm.conf")
                proxyCmds.add("sed -i \"s/^proxy_port.*/proxy_port=${m_aasdk.Config.getInternalProxyPort()}/g\" /etc/rhsm/rhsm.conf")
            }

            proxyCmds.each {
                m_aasdk.Log.Debug("Executing the following: ${it} on ${m_machineInfo.getName()}")
                theRes = ssh.execute(it, false, 30)
                m_aasdk.Log.Debug("TheRes: ${theRes}")
                proxyWasSetup &= Constants.RESULT_TYPE.SUCCESS == theRes.ResultType
            }
        } else if (m_machineInfo.isAptBased()) {
            proxyCmds += "touch /etc/apt/apt.conf.d/proxy.conf"
            proxyCmds.addAll(m_aasdk.Config.getCommandsForSubsets(m_machineInfo.getName(), m_machineInfo.getFqdn(m_aasdk.Config.getDomain()), [9] as int[]))

            proxyCmds.each {
                m_aasdk.Log.Debug("Executing the following: ${it} on ${m_machineInfo.getName()}")
                theRes = ssh.execute(it,false, 30)
                m_aasdk.Log.Debug("TheRes: ${theRes}")
                proxyWasSetup &= Constants.RESULT_TYPE.SUCCESS == theRes.ResultType
            }
            //updateCmd = 'bash -c "export DEBIAN_FRONTEND=noninteractive & apt-get -o Dpkg::Options::=\'--force-confnew\' upgrade -y"'
        } else if(m_machineInfo.os_version.toString().toLowerCase().contains("suse")) {
            proxyCmds += "sed -i 's#^PROXY_ENABLED=.*#PROXY_ENABLED=yes#g' /etc/sysconfig/proxy"
            proxyCmds += "sed -i 's#^HTTP_PROXY=.*#HTTP_PROXY=http:\\/\\/${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}\\/#g' /etc/sysconfig/proxy"
            proxyCmds += "sed -i 's#^HTTPS_PROXY=.*#HTTPS_PROXY=http:\\/\\/${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}\\/#g' /etc/sysconfig/proxy"

            proxyCmds.each {
                m_aasdk.Log.Debug("Executing the following: ${it} on ${m_machineInfo.getName()}")
                theRes = ssh.execute(it, false, 30)
                m_aasdk.Log.Debug("TheRes: ${theRes}")
                proxyWasSetup &= (Constants.RESULT_TYPE.SUCCESS == theRes.ResultType)
            }
            theRes = ssh.execute("pkill packagekit", false, 30)
        } else if(m_machineInfo.os_type == Constants.OSTYPE.MAC) {
            // FIXME: FedRAMP: When we have the ACLs setup for the DC correctly we can re-add this.
            proxyCmds += "bash -c \"echo 'export HTTP_PROXY=http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}' > /var/root/.profile\""
            proxyCmds += "bash -c \"echo 'export HTTPS_PROXY=http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}' >> /var/root/.profile\""
            proxyCmds += "bash -c \"echo 'export NO_PROXY=${m_aasdk.Config.getNoProxyList()}' >> /var/root/.profile\""
            proxyCmds += "bash -c \"echo 'export http_proxy=http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}' >> /var/root/.profile\""
            proxyCmds += "bash -c \"echo 'export https_proxy=http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}' >> /var/root/.profile\""
            proxyCmds += "bash -c \"echo 'export no_proxy=${m_aasdk.Config.getNoProxyList()}' >> /var/root/.profile\""
            proxyCmds += "cp /var/root/.profile /var/root/.zprofile"
            proxyCmds += "cp /var/root/.profile /Users/${domainCreds.getUsername()}/.profile"
            proxyCmds += "cp /var/root/.zprofile /Users/${domainCreds.getUsername()}/.zprofile"
            proxyCmds += "cp /var/root/.profile /Users/${sshCreds.getUsername()}/.profile"
            proxyCmds += "cp /var/root/.zprofile /Users/${sshCreds.getUsername()}/.zprofile"
            proxyCmds += "networksetup -setwebproxy \"Ethernet\" ${m_aasdk.Config.getInternalProxy()} ${m_aasdk.Config.getInternalProxyPort()}"
            proxyCmds += "networksetup -setsecurewebproxy \"Ethernet\" ${m_aasdk.Config.getInternalProxy()} ${m_aasdk.Config.getInternalProxyPort()}"
            proxyCmds += "networksetup -setproxybypassdomains \"Ethernet\" localhost 127.0.0.0/8 \"*.local\" \"*.${m_aasdk.Config.getDomain()}\" "
            proxyCmds += "networksetup -setautoproxystate \"Ethernet\" off "
            proxyCmds += "networksetup -setproxyautodiscovery \"Ethernet\" off "
            if(m_machineInfo.os_version.order >= Constants.OSVERSION.MAC1100.order) {
                proxyCmds += "sh -c \"echo 'proxy = http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}' > /var/db/appstore/.curlrc\""
                proxyCmds += "sh -c \"echo 'noproxy = ${m_aasdk.Config.getNoProxyList()}' >> /var/db/appstore/.curlrc\""
            } else if (m_machineInfo.os_version.order >= Constants.OSVERSION.MAC1014.order) {
                proxyCmds += "sh -c \"echo 'proxy = http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}' > /var/root/.curlrc\""
                proxyCmds += "sh -c \"echo 'noproxy = ${m_aasdk.Config.getNoProxyList()}' >> /var/root/.curlrc\""
            } else {
                // 10.13 and below.  NoOp
            }
            // DNS List will automatically get set up (10.25.84.13,10.25.84.14 for IPv4 machines and CDA-DNS64 i.e. 2607:8d40:42:3684::40 for IPv6 machines)
            ArrayList<String> dnsList = m_aasdk.Config.getDNSList(m_machineInfo.ipStack)
            proxyCmds += "networksetup -setdnsservers \"Ethernet\" ${dnsList.join(" ")}"

            proxyCmds.each {
                m_aasdk.Log.Debug("Executing the following: ${it} on ${m_machineInfo.getName()}")
                theRes = ssh.execute(it, true, 30)
                m_aasdk.Log.Debug("TheRes: ${theRes}")
                proxyWasSetup &= (Constants.RESULT_TYPE.SUCCESS == theRes.ResultType)
            }
        }
        if(null != ssh) {
            ssh.finalize()
        }
        m_aasdk.Log.Debug("proxyWasSetup = ${proxyWasSetup}")
        return proxyWasSetup
    }

    public AResult reboot(int timeToLive = 5) {
        AResult theRes
        int sleepTime = timeToLive + 5
        if(Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
            theRes = executeAsync("shutdown /r /f /t ${timeToLive} /c \"Reboot via AASDK\"", sleepTime, true)
            shutdownNRA()
        } else {
            theRes = executeAsync("shutdown -r now \"Reboot via AASDK\"", sleepTime)
            m_aasdk.Log.Trace("reboot(): Sleeping ${sleepTime} seconds before returning.")
            Thread.sleep(Constants.secondsToMilliseonds(sleepTime))
        }
        return theRes
    }

}
