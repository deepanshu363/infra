package com.mcafee.mis.aasdk.os.provision

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Network
import com.mcafee.mis.aasdk.common.NetworkAdapter
import com.mcafee.mis.aasdk.common.result.ResultBase
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.remoting.SshJ

/**
 * Parallels implementation of the Provision interface
 */
class Parallels implements Provision {

    private MachineInfo m_machineInfo = null
    private String m_vmName = null
    private static Core m_aasdk = null
    private String m_clusterName

    private static final String PRLCTL_PATH = "/usr/local/bin/prlctl"
    private static final String SHARED_FOLDER = "\\\\${Constants.ProdCacheFQDN}\\Mac_IP_Files"
    private static final String VLAN_ORBIT = "VLAN3700"
    private static final String VLAN_IPV6  = "VLAN3606"
    private static final String VLAN_IPV4  = "VLAN3600"
    private static final String VLAN_DUAL  = "VLAN3600"

    private static final int DEFAULT_MAX_RETRIES = 12
    private static final int DEFAULT_RETRY_DELAY_SECONDS = 5
    private static final int TOOLS_CHECK_MAX_RETRIES = 6
    private static final int TOOLS_CHECK_RETRY_DELAY_SECONDS = 5
    private static final int IP_FILE_MAX_RETRIES = 2
    private static final int IP_FILE_RETRY_DELAY_SECONDS = 5
    private static final int SSH_RETRY_COUNT = 1 // Keep low to avoid long delays, min:1 (SshJ has its own retry mechanism)
    private static final int SSH_RETRY_DELAY_SECONDS = 5
    private static final int SSH_COMMAND_TIMEOUT_SECONDS = 30
    private static final int NETWORK_ADAPTER_IP_MAX_RETRIES = 1
    private static final int NETWORK_ADAPTER_IP_RETRY_DELAY_SECONDS = 2
    private static final int GRACEFUL_POWEROFF_MAX_RETRIES = 2

    private static final int POWER_ON_SLEEP_MS = 10000

    private static final int LOCAL_COMMAND_TIMEOUT_MS = 10000
    private static final int PING_COMMAND_TIMEOUT_MS = 5000
    private static final int SHARE_CONNECT_TIMEOUT_MS = 300000 // Legacy share mount can be slow

    private static final String IPV4_ASH_PREFIX      = "10.35."
    private static final int    IPV4_CDA_OCTET_MIN   = 192   // 10.35.192.0/19 (10.35.192.0 to 10.35.223.255)
    private static final int    IPV4_CDA_OCTET_MAX   = 223
    private static final int    IPV4_ORBIT_OCTET_MIN = 224   // 10.35.224.0/20 (10.35.224.0 to 10.35.239.255)
    private static final int    IPV4_ORBIT_OCTET_MAX = 239
    private static final String IPV4_LOCALHOST = "127.0.0.1"
    private static final String IPV4_LINK_LOCAL_PREFIX = "169."
    private static final String IPV4_PRIVATE_PREFIX = "192."
    private static final String IPV6_LINK_LOCAL_PREFIX = "fe80"
    private static final String IPV6_LOCALHOST = "::1"
    private static final String IPV6_PREFERRED_DNS = "ffff:ffff"
    private static final String IPV6_CDA_PREFIX = "2607:8d40"

    private static final String IPV4_PATTERN = /\d+\.\d+\.\d+\.\d+/
    private static final String IPV6_PATTERN = /[0-9a-fA-F:]{2,39}/

    Parallels(Core aasdk, MachineInfo machineInfo) {
        m_aasdk = aasdk
        m_machineInfo = machineInfo
        m_vmName = m_machineInfo.getName()
        m_clusterName = m_aasdk.getConfig().getClusterName(m_machineInfo.clusterId)
    }

    @Override
    boolean provision() {
        String host = getEsxHostName()

        // Clone the VM
        AResult cloneRes = RunSSHCommand("${PRLCTL_PATH} clone ${m_machineInfo.masterVM} --name ${m_vmName}")
        if(!cloneRes.success) {
            m_aasdk.Log.Error("Failed to clone VM ${m_vmName} from ${m_machineInfo.masterVM} on ${host}. Error: ${cloneRes.message} ${cloneRes.result}")
            return false
        }
        m_aasdk.Log.Info("Successfully cloned ${m_vmName} from ${m_machineInfo.masterVM} on ${host}")

        // Handle CDA IPv6 network change if needed
        if (m_machineInfo.getIpStack() == Constants.IPSTACK.IPv6 && m_aasdk.Config.getPodType() != Constants.POD_TYPE.ORBIT_NODE) {
            m_aasdk.Log.Info("Machine IP Stack is IPv6, set network to ${VLAN_IPV6}")
            String cmd = "${PRLCTL_PATH} set ${m_vmName} --device-set \"net0\" --type \"bridged\" --iface \"${VLAN_IPV6}\""
            if(!RunSSHCommand(cmd).success) {
                m_aasdk.Log.Error("Failed to set the VLAN for ${m_vmName} to ${VLAN_IPV6}")
                return false
            }
        }

        if (!powerOn()) {
            m_aasdk.Log.Error("Failed to start VM ${m_vmName} on ${host}.")
            return false
        }

        // Verify IP was found
        String ip = getCurrentMachineIp()
        if (!ip) {
            m_aasdk.Log.Error("Provisioning completed but no IP address found for ${m_vmName}")
            return false
        }

        m_aasdk.Log.Info("Successfully provisioned ${m_vmName} with IP ${ip}")
        return true
    }

    @Override
    boolean powerOn(boolean checkPowerstateFirst = true, boolean resetIfNotReady = false) {
        if (checkPowerstateFirst && isPoweredOn()) {
            m_aasdk.Log.Info("${m_vmName} already running, skipping power on")
            String ip = waitForIpAddress()
            if (ip) {
                setMachineIpIfPresent(ip)
            } else {
                m_aasdk.Log.Warn("IP address not found for already running VM ${m_vmName}")
            }
            return true
        }
        String cmd = "${PRLCTL_PATH} start ${m_vmName} &!" // &! makes start non-blocking - we poll to check state
        AResult startRes = RunSSHCommand(cmd)
        if (!startRes.success) {
            m_aasdk.Log.Error("Failed to start ${m_vmName}. Command: ${cmd}, Error: ${startRes.message} ${startRes.result}")
            return false
        }
        m_aasdk.Log.Info("Started power on of ${m_vmName}. Waiting for VM to be running...")
        boolean running = poll(DEFAULT_MAX_RETRIES, DEFAULT_RETRY_DELAY_SECONDS,
                { -> isPoweredOn() },
                { val -> val == true },
                "VM running check")

        if (!running) {
            m_aasdk.Log.Warn("VM ${m_vmName} did not reach running state within ${DEFAULT_MAX_RETRIES * DEFAULT_RETRY_DELAY_SECONDS}s")
            return false
        }
        m_aasdk.Log.Info("VM ${m_vmName} is running. Sleeping ${POWER_ON_SLEEP_MS / 1000}s before checking for IP address...")
        Thread.sleep(POWER_ON_SLEEP_MS) // Sleep to allow SSH & Tools to become available
        String ip = waitForIpAddress()
        if (ip) {
            setMachineIpIfPresent(ip)
        } else {
            m_aasdk.Log.Warn("IP address not found after power on for ${m_vmName}")
        }
        return true
    }

    @Override
    boolean powerOnAsync(boolean checkPowerstateFirst = true) {
        return powerOn(checkPowerstateFirst)
    }

    @Override
    boolean powerOff() {
        Credential vmCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MACARMVMADMIN)
        String vmPassword = vmCreds.getPassword()
        String shutdownCmd = "\"echo ${vmPassword} | sudo -S shutdown -h now\""
        AResult gracefulRes = RunSSHCommand("${PRLCTL_PATH} exec ${m_vmName} ${shutdownCmd}")

        if (!gracefulRes.success) {
            m_aasdk.Log.Warn("Graceful shutdown command failure for ${m_vmName}: ${gracefulRes.message} ${gracefulRes.result}")
        } else {
            m_aasdk.Log.Info("Graceful shutdown command issued for ${m_vmName}, checking power state...")
        }

        boolean poweredOff = poll(GRACEFUL_POWEROFF_MAX_RETRIES, DEFAULT_RETRY_DELAY_SECONDS,
                { -> !isPoweredOn() },
                { val -> val == true },
                "Graceful power off check for ${m_vmName}")

        if (poweredOff) {
            m_aasdk.Log.Info("Successfully stopped ${m_vmName} (graceful)")
            return true
        }

        m_aasdk.Log.Warn("VM ${m_vmName} still running after graceful attempt. Will try a hard stop...")
        AResult hardRes = RunSSHCommand("${PRLCTL_PATH} stop ${m_vmName} --kill")
        if (!hardRes.success) {
            m_aasdk.Log.Error("Hard stop failed for ${m_vmName}: ${hardRes.message} ${gracefulRes.result}")
        } else {
            m_aasdk.Log.Info("Successfully stopped ${m_vmName} (hard)")
        }
        return hardRes.success
    }

    @Override
    boolean reboot(){
        m_aasdk.Log.Info("Rebooting ${m_vmName} with a power cycle (Parallels does not support direct reboot)")
        return resetHard()
    }

    @Override
    boolean resetHard() {
        boolean success = powerOff()
        success &= powerOn()
        return success
    }

    @Override
    boolean shutdown() {
        // provision.shutdown is called when NRA is not available on the VM or NRA OS shutdown command fails
        // so a VM stop is required from Parallels
        m_aasdk.Log.Info("Shutting down ${m_vmName} by powering off")
        return powerOff()
    }

    @Override
    boolean shutdownAsync() {
        // provision.shutdownAsync is called when NRA is not available on the VM or NRA OS shutdown command fails
        // so a VM stop is required from Parallels
        m_aasdk.Log.Info("Shutting down ${m_vmName} async by powering off")
        powerOff()
        return true
    }

    @Override
    boolean delete() {
        // Check if IP file for legacy VMs exists before attempting to delete it
        String IP_FILE = SHARED_FOLDER + "\\${m_vmName}.ip"
        ResultBase checkIpFileRes = runLocalCmd("powershell -command Test-Path '${IP_FILE}'")
        if (checkIpFileRes.success && checkIpFileRes.message.contains("True")) {
            ResultBase delIpFileRes = runLocalCmd("powershell -command Remove-Item -Path '${IP_FILE}'")
            if (delIpFileRes.success) {
                m_aasdk.Log.Info("Successfully deleted legacy IP file for ${m_vmName}")
            } else {
                m_aasdk.Log.Error("Failed to delete legacy IP file for ${m_vmName}: ${delIpFileRes.message} ${delIpFileRes.result}")
            }
        }

        boolean exists = checkIfVMExistsEx()
        if (!exists) {
            m_aasdk.Log.Info("VM ${m_vmName} does not exist, skipping deletion")
            return true
        }

        AResult deleteRes = RunSSHCommand("${PRLCTL_PATH} delete ${m_vmName}")
        if (!deleteRes.success) {
            m_aasdk.Log.Error("Failed to delete VM ${m_vmName}. Error: ${deleteRes.message} ${deleteRes.result}")
        } else {
            m_aasdk.Log.Info("Successfully deleted VM ${m_vmName}")
        }
        return deleteRes.success
    }

    @Override
    boolean isPoweredOn() {
        String status = getVmInfo("status")
        return status == "running"
    }

    String waitForIpAddress(int maxRetries = DEFAULT_MAX_RETRIES, int retryDelaySeconds = DEFAULT_RETRY_DELAY_SECONDS) {
        // Order of IP retrieval: Parallels Tools, DNS, shared file
        String ip

        if (isPoweredOn()) {
            boolean toolsInstalled = areParallelsToolsInstalled()
            if (toolsInstalled) {
                m_aasdk.Log.Info("Waiting up to ${maxRetries * retryDelaySeconds}s for ${m_vmName} to find IP address with Parallels Tools...")
                ip = poll(maxRetries, retryDelaySeconds,
                        { -> getIpAddressFromTools() },
                        { val -> val != null && isUsableIp(val as String) },
                        "IP retrieval")
                if (ip) {
                    m_aasdk.Log.Info("${m_vmName} found IP address using Parallels Tools: ${ip}")
                    return ip
                }
                m_aasdk.Log.Warn("Failed to retrieve IP using Parallels Tools for ${m_vmName}")
            } else {
                m_aasdk.Log.Info("Parallels Tools not installed on ${m_vmName} or not powered on")
            }
        }

        // Fallback for VMs without Parallels Tools or when Tools query fails
        m_aasdk.Log.Info("Attempting to retrieve IP for ${m_vmName} using DNS lookup...")
        boolean isIpv6 = (m_machineInfo.getIpStack() == Constants.IPSTACK.IPv6)
        ip = getIpAddressFromDns(isIpv6)
        if (isUsableIp(ip)) {
            m_aasdk.Log.Info("${m_vmName} found IP address using DNS lookup: ${ip}")
            return ip
        }

        // Legacy method: VMs wrote their IPs to the shared cache folder at boot time using NRA
        // Method is deprecated but retained for cases where Tools/DNS fail
        m_aasdk.Log.Info("Attempting to retrieve IP for ${m_vmName} using legacy shared folder")
        ip = getIpAddressFromShare()
        if (ip) {
            m_aasdk.Log.Info("${m_vmName} found IP address using shared folder: ${ip}")
            return ip
        } else {
            m_aasdk.Log.Error("Failed to retrieve IP address for ${m_vmName} using all available methods")
        }

        return null
    }

    @Override
    String getIpAddress(long timeout) {
        int maxRetries = Math.max(1, (int)(timeout / DEFAULT_RETRY_DELAY_SECONDS))
        return waitForIpAddress(maxRetries, DEFAULT_RETRY_DELAY_SECONDS)
    }

    @Override
    ArrayList<String> getIpAddresses() {
        return [this.getIpAddress(30)]
    }

    private void setMachineIpIfPresent(String ip) {
        if (!ip) {
            m_aasdk.Log.Warn("No IP to set in machineInfo for ${m_vmName}")
            return
        }
        try {
            OSLayer osLayer = new OSLayer(m_aasdk)
            ArrayList<Machine> theMach = osLayer.getMachinesByHostName(m_vmName, false)
            if (theMach && !theMach.isEmpty() && theMach[0]?.machineInfo) {
                theMach[0].machineInfo.setIpAddress(ip)
                m_aasdk.Log.Debug("Setting IP ${ip} in machineInfo for ${m_vmName}")
            } else {
                m_aasdk.Log.Warn("theMach is empty when trying to set IP for ${m_vmName}")
            }
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Failed setting IP in machineInfo for ${m_vmName}: ${ex.message}")
        }
    }

    private String getCurrentMachineIp() {
        try {
            OSLayer osLayer = new OSLayer(m_aasdk)
            ArrayList<Machine> theMach = osLayer.getMachinesByHostName(m_vmName, false)
            if (theMach && !theMach.isEmpty() && theMach[0]?.machineInfo) {
                String ip = theMach[0].machineInfo.getIpAddress()
                if (ip) {
                    m_aasdk.Log.Debug("Retrieved machineInfo IP ${ip} for ${m_vmName}")
                    return ip
                }
            }
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Failed to get machineInfo IP for ${m_vmName}: ${ex.message}")
        }
        return null
    }

    @Override
    String getEsxHostName() {
        AResult res = RunSSHCommand("hostname")

        if (res.success) {
            String hostname = res.result.toString()
            m_aasdk.Log.Info("Retrieved Apple host for VM ${m_vmName} on cluster ${m_clusterName}: ${hostname}")
            return hostname
        } else {
            m_aasdk.Log.Error("Failed to retrieve Apple hostname for VM ${m_vmName} on cluster ${m_clusterName}: ${res.message} ${res.result}")
            return null
        }
    }

    @Override
    String getName() {
        return m_vmName
    }

    @Override
    boolean isValid() {
        return true
    }

    String getIpAddressFromTools() {
        boolean ipv6Mode = (m_machineInfo.getIpStack() == Constants.IPSTACK.IPv6)

        // prlctl exec is preferred: it displays both IPv4 and IPv6 - prlctl list only displays IPv4
        // en0 is the main interface in Mac ARM guest VMs
        AResult res = RunSSHCommand("${PRLCTL_PATH} exec ${m_vmName} ifconfig en0")
        String ip = null
        if (res.success) {
            Map parsed = parseIfconfigOutput(res.getStdOut())
            ip = ipv6Mode ? chooseBestIpv6(parsed.ipv6) : chooseBestIpv4(parsed.ipv4, m_aasdk.Config.getPodType())
            m_aasdk.Log.Debug("Parallels Tools ifconfig IP for ${m_vmName}: ${ip}")
            if (isUsableIp(ip)) {
                return ip
            }
            m_aasdk.Log.Warn("No usable IP found in ifconfig with prlctl for ${m_vmName}: ${res.getStdOut()}")
        } else {
            m_aasdk.Log.Warn("Failed to execute ifconfig with prlctl for ${m_vmName}: ${res.message} ${res.result}")
        }

        // prlctl list ip field only shows IPv4, so skip for IPv6 mode
        if (!ipv6Mode) {
            ip = getVmInfo("ip")
            if (isUsableIp(ip)) {
                m_aasdk.Log.Debug("Parallels Tools list IP for ${m_vmName}: ${ip}")
                return ip
            }
            m_aasdk.Log.Warn("No usable IP found in prlctl list for ${m_vmName}: ${ip}")
        }

        return null
    }

    private String getIpAddressFromDns(boolean isIpv6) {
        try {
            String recordType = isIpv6 ? "AAAA" : "A"
            String resolveCmd = "powershell -command \"try { Resolve-DnsName -Name '${m_vmName}' -Type ${recordType} -ErrorAction Stop | Select -ExpandProperty IPAddress } catch { '' }\""
            ResultBase res = runLocalCmd(resolveCmd)
            if (!res?.success || !res.message) {
                m_aasdk.Log.Debug("No ${recordType} DNS records for ${m_vmName}")
                return null
            }

            List<String> ips = res.message.readLines().collect { it.trim() }.findAll { it }
            if (!ips) {
                m_aasdk.Log.Debug("Empty ${recordType} DNS output for ${m_vmName}")
                return null
            }

            String chosen = isIpv6 ? chooseBestIpv6(ips) : chooseBestIpv4(ips, m_aasdk.Config.getPodType())
            if (!isUsableIp(chosen)) {
                m_aasdk.Log.Warn("No usable ${recordType} IP among ${ips} for ${m_vmName}")
                return null
            }

            // We need to check the IP e.g. DNS record may be stale immediately after VM reboot
            m_aasdk.Log.Info("DNS IP for ${m_vmName}: ${chosen}. Verifying by ping...")
            if (pingIp(chosen, isIpv6)) {
                m_aasdk.Log.Info("Ping verified ${chosen} for ${m_vmName}")
                return chosen
            }

            m_aasdk.Log.Warn("Ping verification failed for ${chosen} (${m_vmName})")
        } catch (Exception ex) {
            m_aasdk.Log.Debug("getIpAddressFromDns exception for ${m_vmName}: ${ex.message}")
        }
        return null
    }

    private boolean pingIp(String ip, boolean isIpv6) {
        if (!ip) return false
        String flag = isIpv6 ? "-6" : "-4"
        ResultBase res = runLocalCmd("ping ${flag} -n 1 ${ip}", false, PING_COMMAND_TIMEOUT_MS)
        if (!res.success || !res.message) return false
        String out = res.message.toLowerCase()
        return out.contains("reply from") && out.contains(ip.toLowerCase())
    }

    String getIpAddressFromShare(int maxRetries = IP_FILE_MAX_RETRIES, int retryDelaySeconds = IP_FILE_RETRY_DELAY_SECONDS) {
        if (!connectToShare(SHARED_FOLDER)) {
            m_aasdk.Log.Error("Unable to connect to shared folder ${SHARED_FOLDER} for ${m_vmName}")
            return null
        }

        int attempts = 0
        while (attempts < maxRetries) {
            ResultBase readRes = runLocalCmd("powershell -command Get-Content '${SHARED_FOLDER}\\${m_vmName}.ip'")
            if (readRes.success && readRes.message) {
                String raw = readRes.message
                m_aasdk.Log.Info("Read legacy IP file for ${m_vmName}: ${raw}")
                String ipCandidate = getIpAddressFromNRAOutput(raw, m_machineInfo.getIpStack())

                if (isUsableIp(ipCandidate)) {
                    boolean isIpv6 = (m_machineInfo.getIpStack() == Constants.IPSTACK.IPv6)
                    m_aasdk.Log.Info("Legacy share address for ${m_vmName}: ${ipCandidate}. Verifying by ping...")
                    if (pingIp(ipCandidate, isIpv6)) {
                        m_aasdk.Log.Info("Ping verified legacy share IP ${ipCandidate} for ${m_vmName}")
                        return ipCandidate
                    } else {
                        m_aasdk.Log.Warn("Ping verification failed for legacy share IP ${ipCandidate} on ${m_vmName}")
                    }
                } else {
                    m_aasdk.Log.Debug("No usable IP from legacy share output for ${m_vmName}")
                }
            } else {
                m_aasdk.Log.Debug("Legacy IP file not available or unreadable for ${m_vmName} (attempt ${attempts + 1}/${maxRetries})")
            }

            attempts++
            if (attempts < maxRetries) {
                Thread.sleep(retryDelaySeconds * 1000L)
            }
        }

        m_aasdk.Log.Warn("Failed to get a ping verified IP from legacy share for ${m_vmName} after ${maxRetries} attempts")
        return null
    }

    static String getIpAddressFromNRAOutput(String NRAoutput, Constants.IPSTACK ipStack = null) {
        if (!NRAoutput) {
            m_aasdk.Log.Info("NRAOutput is null or empty in getIpAddressFromNRAOutput")
            return null
        }

        Map parsed = parseIfconfigOutput(NRAoutput)
        List<String> ipv4Addresses = parsed.ipv4 ?: []
        List<String> ipv6Addresses = parsed.ipv6 ?: []
        String ipAddress = null

        switch (ipStack) {
            case Constants.IPSTACK.DUAL_STACK:
            case Constants.IPSTACK.IPv4:
                ipAddress = chooseBestIpv4(ipv4Addresses, m_aasdk.Config.getPodType())
                if (!ipAddress) m_aasdk.Log.Error("No usable IPv4 addresses found. Available: ${ipv4Addresses}")
                break
            case Constants.IPSTACK.IPv6:
                ipAddress = chooseBestIpv6(ipv6Addresses)
                if (!ipAddress) m_aasdk.Log.Error("No usable IPv6 addresses found. Available: ${ipv6Addresses}")
                break
        }

        m_aasdk.Log.Info(
            "Parsed IP from NRA output: IP=${ipAddress}, Stack=${ipStack}, IPv4=${ipv4Addresses}, IPv6=${ipv6Addresses}"
        )
        return ipAddress
    }

    static String chooseBestIpv4(List<String> ipv4List, Constants.POD_TYPE podType) {
        if (!ipv4List) return null

        def validAddresses = ipv4List.findAll { isUsableIpv4(it) }

        if (!validAddresses) {
            m_aasdk.Log.Warn("No valid IPv4 addresses found. Available: ${ipv4List}")
            return null
        }

        if (podType == Constants.POD_TYPE.ORBIT_NODE) {
            return validAddresses.find { isOrbitAshIp(it) } ?: validAddresses.first()
        }

        return validAddresses.find { isCdaAshIp(it) } ?: validAddresses.first()
    }

    static String chooseBestIpv6(List<String> ipv6List) {
        // Order: "ffff:ffff" then "2607:8d40" then first valid SLAAC address
        if (!ipv6List) return null
        def usable = ipv6List.findAll { isUsableIpv6(it) }
        if (!usable) return null
        return usable.find { it.contains(IPV6_PREFERRED_DNS) } ?:
               usable.find { it.startsWith(IPV6_CDA_PREFIX) } ?:
               usable.first()
    }

    static boolean isUsableIp(String ip) {
        if (!ip || ip == "-") return false
        // Detect IP version by colons (IPv6) vs dots (IPv4)
        if (ip.contains(":")) {
            return isUsableIpv6(ip)
        }
        return isUsableIpv4(ip)
    }

    static boolean isUsableIpv4(String ip) {
        if (!ip || ip == "-") return false
        return isCdaAshIp(ip) || isOrbitAshIp(ip)
    }

    private static boolean isCdaAshIp(String ip) {
        return isInAshRange(ip, IPV4_CDA_OCTET_MIN, IPV4_CDA_OCTET_MAX)
    }

    private static boolean isOrbitAshIp(String ip) {
        return isInAshRange(ip, IPV4_ORBIT_OCTET_MIN, IPV4_ORBIT_OCTET_MAX)
    }

    private static boolean isInAshRange(String ip, int minThirdOctet, int maxThirdOctet) {
        if (!ip?.startsWith(IPV4_ASH_PREFIX)) return false
        def octets = ip.tokenize('.')
        if (octets.size() != 4) return false
        int third = octets[2] as int
        return third >= minThirdOctet && third <= maxThirdOctet
    }

    static boolean isUsableIpv6(String ip) {
        if (!ip || ip == "-") return false
        return !ip.startsWith(IPV6_LINK_LOCAL_PREFIX) && ip != IPV6_LOCALHOST
    }

    @Override
    ArrayList<NetworkAdapter> getNetworkAdapters() {
        ArrayList<NetworkAdapter> adapters = new ArrayList<NetworkAdapter>()

        // Use Parallels Tools first
        m_aasdk.Log.Info("Attempting to retrieve network adapter with Parallels Tools for ${m_vmName}")
        String ifconfigOutput = getIfconfigOutputViaPrlctl()
        if (ifconfigOutput) {
            NetworkAdapter adapter = createNetworkAdapter(ifconfigOutput)
            if (adapter) {
                m_aasdk.Log.Info("Successfully retrieved network adapter with Parallels Tools for ${m_vmName}")
                adapters.add(adapter)
                return adapters
            }
        }

        m_aasdk.Log.Info("Parallels Tools network adapter retrieval failed for ${m_vmName}. Checking VM power state...")
        if (!isPoweredOn()) {
            String msg = "Unable to retrieve network adapters for ${m_vmName}: VM is not powered on"
            m_aasdk.Log.Error(msg)
            return adapters
        }

        // Fallback: SSH into guest if Tools unavailable
        m_aasdk.Log.Info("Attempting to retrieve network adapter with guest SSH for ${m_vmName}")
        String ip = waitForIpAddress(NETWORK_ADAPTER_IP_MAX_RETRIES, NETWORK_ADAPTER_IP_RETRY_DELAY_SECONDS)
        if (!ip) {
            String msg = "Unable to retrieve network adapters for ${m_vmName}: No IP address available"
            m_aasdk.Log.Error(msg)
            return adapters
        }

        m_aasdk.Log.Info("Using IP ${ip} to SSH into guest for network adapter retrieval for ${m_vmName}")
        ifconfigOutput = getIfconfigOutputViaGuestSsh(ip)
        if (!ifconfigOutput) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "getNetworkAdapters", m_vmName)
            return adapters
        }

        NetworkAdapter adapter = createNetworkAdapter(ifconfigOutput)
        if (adapter) {
            m_aasdk.Log.Info("Successfully retrieved network adapter with guest SSH for ${m_vmName}")
            adapters.add(adapter)
        } else {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "getNetworkAdapters", m_vmName)
        }

        return adapters
    }

    private String getIfconfigOutputViaPrlctl() {
        AResult res = RunSSHCommand("${PRLCTL_PATH} exec ${m_vmName} ifconfig en0")
        if (!res.success) {
            m_aasdk.Log.Warn("Failed to execute ifconfig with prlctl for ${m_vmName}: ${res.message} ${res.result}")
            return null
        }

        return res.getStdOut()
    }

    private String getIfconfigOutputViaGuestSsh(String ip) {
        Credential creds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MACARMVMADMIN)

        AResult ipRes = RunSSHCommand("ifconfig en0", ip, creds)

        if (ipRes.success && ipRes.result) {
            return ipRes.getStdOut()
        }

        m_aasdk.Log.Error("Failed to execute ifconfig command with guest SSH on ${m_vmName} at ${ip}")
        return null
    }

    private NetworkAdapter createNetworkAdapter(String ifconfigOutput) {
        if (!ifconfigOutput) {
            return null
        }

        Map parsed = parseIfconfigOutput(ifconfigOutput)
        if (!parsed.ipv4 && !parsed.ipv6) {
            m_aasdk.Log.Warn("No IP addresses found in ifconfig output for ${m_vmName} when getting network adapter")
            return null
        }

        Network network = resolveNetwork()
        int networkId = network ? network.Id : -1

        Map networkObj = [
            networkId: networkId,
            ipv4Addresses: parsed.ipv4,
            ipv6Addresses: parsed.ipv6,
            staticIpv4Addresses: null,
            staticIpv6Addresses: null
        ]

        return new NetworkAdapter(networkObj)
    }

    static Map parseIfconfigOutput(String text) {
        List<String> ipv4 = new ArrayList<String>()
        List<String> ipv6 = new ArrayList<String>()
        if (!text) return [ipv4: ipv4, ipv6: ipv6]

        text.eachLine { line ->
            def l = line.trim()
            def ip4s = l =~ /inet (${IPV4_PATTERN})/
            if (ip4s) {
                ip4s.each { match ->
                    String addr4 = (match[1] as String)
                    // Filter out localhost, link-local addresses
                    if (addr4 != IPV4_LOCALHOST &&
                        !addr4.startsWith(IPV4_LINK_LOCAL_PREFIX) &&
                        !addr4.startsWith(IPV4_PRIVATE_PREFIX)) {
                        ipv4.add(addr4)
                    }
                }
            }
            def ip6s = l =~ /inet6 (${IPV6_PATTERN})/
            if (ip6s) {
                ip6s.each { match ->
                    String addr6 = (match[1] as String)
                    // Filter out link-local (fe80) and localhost (::1)
                    if (!addr6.startsWith(IPV6_LINK_LOCAL_PREFIX) && addr6 != IPV6_LOCALHOST) {
                        ipv6.add(addr6)
                    }
                }
            }
            return null
        }
        return [ipv4: ipv4.unique(), ipv6: ipv6.unique()]
    }

    private Network resolveNetwork() {
        try {
            if (m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
                return m_aasdk.Config.getNetwork(VLAN_ORBIT)
            }
            switch (m_machineInfo.getIpStack()) {
                case Constants.IPSTACK.IPv6:
                    return m_aasdk.Config.getNetworkByType(VLAN_IPV6, Constants.NETWORK_TYPE.CDA_IPv6)
                case Constants.IPSTACK.DUAL_STACK:
                    return m_aasdk.Config.getNetworkByType(VLAN_DUAL, Constants.NETWORK_TYPE.CDA_DUAL)
                case Constants.IPSTACK.IPv4:
                    return m_aasdk.Config.getNetworkByType(VLAN_IPV4, Constants.NETWORK_TYPE.CDA_IPv4)
            }
            return m_aasdk.Config.getNetworkByType(VLAN_IPV4, Constants.NETWORK_TYPE.CDA_IPv4)
        } catch (Exception ex) {
            m_aasdk.Log.Warn("resolveNetwork exception: ${ex.message}")
            return null
        }
    }

    boolean areParallelsToolsInstalled(int maxRetries = TOOLS_CHECK_MAX_RETRIES, int retryDelaySeconds = TOOLS_CHECK_RETRY_DELAY_SECONDS) {
        m_aasdk.Log.Info("Checking for Parallels Tools on ${m_vmName} (timeout: ${maxRetries * retryDelaySeconds}s)...")

        String info = poll(maxRetries, retryDelaySeconds,
                {
                    try {
                        String cmd = "${PRLCTL_PATH} list ${m_vmName} --info | grep GuestTools:"
                        def res = RunSSHCommand(cmd)
                        if (!res.success) {
                            return null
                        }
                        boolean toolsInstalled = res.getStdOut()?.contains("state=installed")
                        if (!toolsInstalled) {
                            return null
                        }
                        return res.getStdOut()
                    } catch (Exception ex) {
                        m_aasdk.Log.Debug("areParallelsToolsInstalled exception for ${m_vmName}: ${ex.message}")
                        return null
                    }
                },
                { val -> return val != null },
                "Parallels Tools check")

        if (info) {
            m_aasdk.Log.Info("Parallels Tools found on ${m_vmName}")
            return true
        }

        m_aasdk.Log.Info("Parallels Tools not found on ${m_vmName} after ${maxRetries * retryDelaySeconds}s")
        return false
    }

    @Override
    int checkIfVMExists() {
        return checkIfVMExistsEx()
    }

    Integer checkIfVMExistsEx() {
        AResult res = RunSSHCommand("${PRLCTL_PATH} list -a")

        if(res.success) {
            m_aasdk.Log.Debug("VM list retrieved for existence check of ${m_vmName}")
            if( res.getStdOut().contains("${m_vmName}") )
                return 1
            else
                return 0
        }

        m_aasdk.Log.Error("Failed to retrieve VM list for existence check of ${m_vmName}: ${res.message} ${res.result}")
        return -1
    }

    String getVmInfo(String field) {
        try {
            String cmd = "${PRLCTL_PATH} list ${m_vmName} -f --no-header -o ${field}"
            AResult sshResult = RunSSHCommand(cmd)
            if (!sshResult.success) {
                m_aasdk.Log.Error("Failed to retrieve ${field} for ${m_vmName}: ${sshResult.message} ${sshResult.result}")
                return null
            }
            String result = sshResult.getStdOut()?.trim()
            if (!result) {
                m_aasdk.Log.Error("Empty ${field} result returned for ${m_vmName}")
                return null
            }
            return result
        } catch (Exception ex) {
            m_aasdk.Log.Error("Exception while retrieving ${field} for ${m_vmName}: ${ex.message}")
            return null
        }
    }

    @Override
    long startProgramInGuest(Map mapProgramSpec) {
        return 0
    }

    @Override
    int getExitCode(long process, String userName, String password) {
        return 0
    }

    String getVmMorId(){
        return null
    }

    @Override
    String getCloneTicket(){
        return null
    }

    @Override
    Boolean setEfiBoot(){
        return null
    }

    @Override
    Boolean setDiskIOPs(Long iopsLimit) {
        return null
    }

    AResult RunSSHCommand(String cmd, String host = null, Credential credentials = null) {
        // Use provided host or default to the Mac ARM host machine i.e. cluster name
        String targetHost = host ?: m_clusterName
        Credential creds = credentials ?: m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MACARMHOSTADMIN)
        String username = creds.getUsername()
        String password = creds.getPassword()

        AResult res = new AResult(Constants.RESULT_TYPE.ERROR, null, null)
        SshJ ssh = new SshJ(targetHost, username, password, m_aasdk)
        if(null != ssh){
            int numRetries = SSH_RETRY_COUNT
            int retryDelayMs = Constants.secondsToMilliseonds(SSH_RETRY_DELAY_SECONDS)
            try {
                for (int attempt = 1; attempt <= numRetries; attempt++) {
                    if (ssh.tryConnect()) {
                        // execute creates the connection, executes command & closes connection
                        // This is very inefficient creating a new connection for each command
                        // Future improvement: reuse connection for commands run on host
                        res = ssh.execute(cmd, false, SSH_COMMAND_TIMEOUT_SECONDS, true)

                        if (Constants.RESULT_TYPE.SUCCESS == res.ResultType) {
                            m_aasdk.Log.Info("SSH command succeeded on ${targetHost}: ${cmd}")
                        } else {
                            m_aasdk.Log.Error("SSH command failed on ${targetHost}: ${cmd}, Error: ${res.message} ${res.result}")
                        }

                        break

                    } else {
                        // Connection failed - retry if attempts remain
                        m_aasdk.Log.Error("SSH connection failed to ${targetHost} (attempt ${attempt}/${numRetries}) for command: ${cmd}")

                        if (attempt < numRetries) {
                            m_aasdk.Log.Info("Retrying SSH connection in ${SSH_RETRY_DELAY_SECONDS}s...")
                            Thread.sleep(retryDelayMs)
                        } else {
                            m_aasdk.Log.Error("SSH connection failed after ${numRetries} attempts to ${targetHost}")
                            res = new AResult(Constants.RESULT_TYPE.ERROR, "SSH connection failed after ${numRetries} attempts", null)
                        }
                    }
                }
            } catch (Exception ex) {
                String msg = "Exception during SSH command execution on ${targetHost}: ${cmd}, Error: ${ex.message}"
                m_aasdk.Log.Error(msg)
                m_aasdk.Log.Error(ex)
                res = new AResult(Constants.RESULT_TYPE.ERROR, msg, null)
            } finally {
                if (null != ssh) {
                    ssh.finalize()
                }
            }
            return res
        }
        return new AResult(Constants.RESULT_TYPE.ERROR, "SSH is null for ${targetHost}", null)
    }

    // Retry logic for code that may intermittently fail
    // Returns the successful value from attemptClosure, or null if all retries fail
    static def poll(int maxRetries,          // Max number of attempts
                    int delaySeconds,        // Delay between attempts
                    Closure attemptClosure,  // Code to execute on each attempt
                    Closure successClosure,  // Code to validate success
                    String description) {    // Description for logging
        Exception lastEx = null
        for (int i = 1; i <= maxRetries; i++) {
            m_aasdk.Log.Debug("${description}: attempt ${i}/${maxRetries}")
            def value = null
            try {
                value = attemptClosure.call()
            } catch (Exception ex) {
                lastEx = ex
                m_aasdk.Log.Error("${description} failed on attempt ${i}: ${ex.message}")
                m_aasdk.Log.Debug(ex)
            }
            try {
                if (successClosure.call(value)) {
                    m_aasdk.Log.Info("${description} succeeded on attempt ${i}/${maxRetries}")
                    return value
                }
            } catch (Exception ex) {
                lastEx = ex
                m_aasdk.Log.Error("${description} success check failed on attempt ${i}: ${ex.message}")
                m_aasdk.Log.Debug(ex)
            }
            if (i < maxRetries) {
                Thread.sleep(delaySeconds * 1000L)
            }
        }
        if (lastEx != null) {
            m_aasdk.Log.Error("${description} failed after ${maxRetries} attempts. Last exception: '${lastEx.message}'")
        } else {
            m_aasdk.Log.Error("${description} failed after ${maxRetries} attempts.")
        }

        return null
    }

    static ResultBase runLocalCmd(String cmd, Boolean printLog = true, Integer timeout = LOCAL_COMMAND_TIMEOUT_MS) {
        ResultBase res = new ResultBase()
        try {
            def proc = cmd.execute()
            def out = new StringBuffer()
            def err = new StringBuffer()
            proc.consumeProcessOutput(out, err)
            proc.waitForOrKill(timeout) // Kill long running process, exit value will be set to 1

            res.result = proc.exitValue()
            if(proc.exitValue() || err.length() > 0) {
                res.message = err.toString()
                if (printLog) {
                    m_aasdk.Log.Error("Local command failed: ${cmd}, Error: ${res.message}")
                }
            } else {
                res.success = true
                res.message = out.toString()
                if (printLog) {
                    m_aasdk.Log.Debug("Local command succeeded: ${cmd}")
                }
            }
            return res
        } catch (Exception ex) {
            res.result = -1
            res.message = "Exception: ${ex.toString()}"
            m_aasdk.Log.Error("Exception executing local command: ${cmd}, Error: ${res.message}")
            return res
        }
    }

    static boolean connectToShare(shareName){
        ResultBase checkShareRes = runLocalCmd("powershell -command Test-Path \$('${shareName}')", true, SHARE_CONNECT_TIMEOUT_MS)
        if (checkShareRes.message.contains("True")) {
            return true // Share already connected
        }

        Credential cacheCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MACCACHESHARE)
        String password = cacheCreds.getPassword()
        String username = cacheCreds.getUsername()

        ResultBase connectShareRes = runLocalCmd("net use \"${shareName}\" ${password} /user:${username} /persistent:no", false, SHARE_CONNECT_TIMEOUT_MS)
        if(connectShareRes.success) {
            m_aasdk.Log.Info("Successfully connected to share: ${shareName}")
            return true
        } else {
            m_aasdk.Log.Error("Failed to connect to share ${shareName}: ${connectShareRes.message}")
            return false
        }
    }
}