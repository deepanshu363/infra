package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.DeploymentItem
import groovy.json.JsonSlurper
import groovy.transform.AutoClone
import groovy.transform.Sortable
import groovy.transform.ToString
import org.apache.commons.lang.StringUtils
import software.amazon.awssdk.services.ec2.model.InstanceType

/**
 * Created by jnorman on 6/21/2016.
 */
@AutoClone
@Sortable(includes = ['m_name', 'bootOrder', 'managed'])
@ToString(includeNames = true, includePackage = false)
class MachineInfo {
    Boolean inspectVm = false
    String m_name = null
    String originalName = null
    String domain = null

    Constants.ROLE_TYPE role = Constants.ROLE_TYPE.UNKNOWN
    Constants.OSTYPE os_type = Constants.OSTYPE.UNKNOWN
    Constants.OSVERSION os_version = Constants.OSVERSION.UNKNOWN
    Constants.IPSTACK ipStack = Constants.IPSTACK.IPv4
    Integer cpus = 2
    Integer memory = 4096
    Constants.BITNESS bitness = Constants.BITNESS.X64
    Integer bootOrder = 0
    Constants.PROVISION_TYPE provisioning = null
    Boolean managed = Boolean.FALSE
    Boolean delayProvision = Boolean.FALSE
    ArrayList<String> dependencies = new ArrayList<String>()
    ArrayList<DeploymentItem> deploymentItems = new ArrayList<DeploymentItem>()
    String imageFolder = null
    String imageName = null

    String ipAddress = null
    ArrayList<Integer> networks = new ArrayList<Integer>()
    ArrayList<NetworkAdapter> networkAdapters = new ArrayList<NetworkAdapter>()

    Integer tenantId = 1
    ArrayList<String> requiredArtifacts = new ArrayList<String>()
    Integer diskSizeGB = 0
    Integer usbDiskSizeGB = 0
    Boolean nestedVM = Boolean.FALSE
    Boolean uefi = false
    Boolean secureBoot = false
    Boolean tpm = false
    Boolean enableHardwareVirtualization = false
    String licenseKey = null
    Constants.OSEDITION osEdition = Constants.OSEDITION.UNKNOWN
    Constants.OSLANGUAGE osLanguage = Constants.OSLANGUAGE.UNKNOWN
    String masterVM = null
    String morId = null
    String imageVersion = null
    String ami = null
    InstanceType instanceType = null
    Integer VMCount = 1
    Integer VMWeight = 1
    boolean enableVBS = false

    long cpuAllocationLimit = -1 //in MB, unlimited
    long memAllocationLimit = -1 //in MB, unlimited

    Constants.SERIAL_PORT_TYPE serialPortDevice = Constants.SERIAL_PORT_TYPE.UNKNOWN

    int vCenterId = -1
    int datastoreId = -1
    int clusterId = -1

    String cloudBootDisk = ""
    String cloudMachineType = ""

    String groupID = ""

    String gcpMachineType = ""
    String gcpDiskType = ""
    String gcpZone = ""
    String gcpCpuArchitecture = ""
    ArrayList<String> machineTags = new ArrayList<String>()
    ArrayList<String> finalnodeAffinities = new ArrayList<String>()


    MachineInfo() {}

    MachineInfo(String name, String masterVM, Constants.ROLE_TYPE roleType = Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE osType = Constants.OSTYPE.WINDOWS, Constants.BITNESS bitness = Constants.BITNESS.X64, Constants.OSLANGUAGE osLanguage = Constants.OSLANGUAGE.ENGLISH) {
        this.name = name
        this.masterVM = masterVM
        this.role = roleType
        this.os_type = osType
        this.bitness = bitness
        this.osLanguage = osLanguage
    }

    // Schema v3
    MachineInfo(Object pbj, String orbitSuffix = null) {
        //println parsedJson.getClass()
        if (pbj instanceof String) {
            JsonSlurper jsonSlurper = new JsonSlurper()
            pbj = jsonSlurper.parseText(pbj)
        }
        if (null == pbj || !pbj instanceof HashMap) {
            throw new Exception("Unable to create MachineInfo class")
        }

        masterVM = pbj.masterVM
        if(masterVM == null) {
            throw new Exception("Unable to determine masterVM: ${pbj.masterVM}")
        }

        name = pbj.name
        if(name == null) {
            throw new Exception("Unable to determine Name: ${pbj.name}")
        }
        name = name.toUpperCase()
        originalName = name
        if(pbj.gcp_machine_type instanceof String) {
            gcpMachineType = pbj.gcp_machine_type
        }
        if(pbj.gcp_disk_type instanceof String) {
            gcpDiskType = pbj.gcp_disk_type
        }
        if(pbj.gcp_zone instanceof String) {
            gcpZone = pbj.gcp_zone
        }
        if(pbj.machineTags instanceof List)
        {
            machineTags = pbj.machineTags
        }

        // Accepted values: ANY, AMD, INTEL
        if(pbj.gcp_cpu_arc instanceof String)
        {
            gcpCpuArchitecture = pbj.gcp_cpu_arc
        }
        else
        {
            gcpCpuArchitecture = "ANY"
        }

        // Handle both fields and ensure the result is a List
        List gcpNodeAffinities = normalizeToList(pbj.gcp_node_affinities)
        List nodeAffinities = normalizeToList(pbj.node_affinities)

        finalnodeAffinities = gcpNodeAffinities ?: nodeAffinities

        if(Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            name = Config.getOrbitNodeName(masterVM)
        }

        domain = pbj.domain

        morId = pbj.morId

        imageVersion = pbj.imageVersion

        if(Config.isMvisionEPO_AWS()){
            tenantId = pbj.tenantId
        }


        if(null == pbj.role) {
            role = Constants.ROLE_TYPE.CLIENT
        } else {
            role = Constants.ROLE_TYPE.getRoleTypeEnum(pbj.role.toString())
            if(role == null) {
                role = Constants.ROLE_TYPE.UNKNOWN
                println "${name}: Unable to determine role: ${pbj.role}"
            }
        }

        delayProvision = pbj.delayProvision
        if(delayProvision == null) {
            throw new Exception("${name}: Unable to determine delayProvision: ${pbj.delayProvision}")
        }

        os_type = Constants.OSTYPE.getOSTypeEnum(pbj.os_type.toString())
        if(os_type == null) {
            throw new Exception("${name}: Unable to determine os_type: ${pbj.os_type}")
        }

        os_version = Constants.OSVERSION.getOSVersionEnum(pbj.os_version.toString())
        if(os_version == null) {
            throw new Exception("${name}: Unable to determine os_version: ${pbj.os_version}")
        }

        try {
            bitness = Constants.BITNESS.getBitnessEnum(pbj.bitness.toString().replaceFirst("X", ""))
        } catch(e) {
            println "${name}: Unable to determine bitness: ${pbj.bitness}"
            throw e
        }

        if(bitness == null) {
            throw new Exception("${name}: Unable to determine bitness: ${pbj.bitness}")
        }

        if(pbj.cpus instanceof Integer) {
            cpus = pbj.cpus
        }
        if(cpus <= 0) {
            cpus = 2
        }

        if(pbj.memory instanceof Integer) {
            memory = pbj.memory
        }
        if(memory < 0) {
            memory = 4096
        }
        // AUTOMATIOO-10093 - memory must be divisible by 4
        if(memory % 4 > 0) {
            memory += (4-(memory % 4))
        }

        if(pbj.diskSizeGB instanceof Integer) {
            diskSizeGB = pbj.diskSizeGB
        }
        if(diskSizeGB < 0) {
            diskSizeGB = 50
        }

        if(pbj.usbDiskSizeGB instanceof Integer) {
            usbDiskSizeGB = Math.min((int)pbj.usbDiskSizeGB, 64)
        }

        if(pbj.nestedVM instanceof Boolean) {
            nestedVM = pbj.nestedVM
        }

        if(pbj.UEFI instanceof Boolean) {
            uefi = pbj.UEFI
        }

        if(pbj.SecureBoot instanceof Boolean) {
            secureBoot = pbj.SecureBoot
        }

        if(pbj.TPM instanceof Boolean) {
            tpm = pbj.TPM
        }

        if(pbj.EnableHardwareVirtualization instanceof Boolean) {
            enableHardwareVirtualization = pbj.EnableHardwareVirtualization
        }

        if(StringUtils.isEmpty(pbj.ipStack)) {
            ipStack = Constants.IPSTACK.IPv4
        } else {
            ipStack = Constants.IPSTACK.getOSTypeEnum(pbj.ipStack.toString().toLowerCase())
        }

        licenseKey = pbj.licenseKey

        requiredArtifacts = pbj.requiredArtifacts
        if(null == requiredArtifacts || requiredArtifacts.size() == 0) {
            requiredArtifacts = new ArrayList<String>()
        }
        requiredArtifacts.removeAll(Collections.singleton(null))
        requiredArtifacts.removeAll(Collections.singleton(""))

        /* From the properties.json machine[] objects */
        if(StringUtils.isEmpty(pbj.osLanguage)) {
            osLanguage = Constants.OSLANGUAGE.ENGLISH
        } else {
            String osLang = pbj.osLanguage.toString()
            if(osLang.contains("-")) {
                osLanguage = Constants.OSLANGUAGE.getOSLanguageFromLangId(osLang)
            } else {
                // FIXME: When the new image/folder format is in use, drop this 'else' statement.
                osLanguage = Constants.OSLANGUAGE.getOSLanguageEnum(osLang)
            }
        }
        if(null == osLanguage || Constants.OSLANGUAGE.UNKNOWN == osLanguage) {
            throw new Exception("${name}: Unable to determine OS language: ${pbj.osLanguage}")
        }

        osEdition = Constants.OSEDITION.UNKNOWN
        if(!StringUtils.isEmpty(pbj.OSEdition)) {
            osEdition = Constants.OSEDITION.getOSEditionFromShortName(pbj.OSEdition.toString())
        }
        // An 'UNKNOWN' edition is okay, but a 'null' edition is not.
        if(null == osEdition) {
            throw new Exception("${name}: Unable to determine OS edition: ${pbj.OSEdition}")
        }

        if(pbj.bootOrder instanceof Integer) {
            bootOrder = pbj.bootOrder
        } else {
            try {
                bootOrder = Integer.parseInt(pbj.bootOrder.toString())
            } catch (Exception e) {
                println "${name}: Unable to determine Boot Order: ${pbj.bootOrder}: ${e.toString()}"
            }
        }
        if(bootOrder < 0) {
            bootOrder = 0
        }

        provisioning = Constants.PROVISION_TYPE.getProvisionTypeEnum(pbj.provisioning.toString())
        if(provisioning == null) {
            throw new Exception("${name}: Unable to determine Provisioning: ${pbj.provisioning}")
        }

        //managed = Boolean.parseBoolean(parsedJson.managed)
        managed = pbj.managed
        if(managed == null) {
            throw new Exception("${name}: Unable to determine Managed: ${pbj.managed}")
        }

        dependencies = pbj.dependencies
        if(dependencies == null || dependencies.size() == 0) {
            dependencies = new ArrayList<String>()
        }
        dependencies.removeAll(Collections.singleton(null))
        dependencies.removeAll(Collections.singleton(""))

        if(pbj.deploymentItems != null) {
            pbj.deploymentItems.each {
                deploymentItems.add(new DeploymentItem(it))
            }
        }

        imageFolder = pbj.imageFolder
        imageName = pbj.imageName

        ipAddress = pbj.ip
        if(pbj.networks != null) {
            pbj.networks.each {
                networks.add(it)
            }
        }

        if(pbj.networkAdapters != null) {
            pbj.networkAdapters.each {
                networkAdapters.add(new NetworkAdapter(it))
            }

        }

        if(null != pbj.VMCount && pbj.VMCount instanceof Integer) {
            if(pbj.VMCount > 1) {
                VMCount = pbj.VMCount
            }
        }
        if(null != pbj.VMWeight && pbj.VMWeight instanceof Integer) {
            VMWeight = pbj.VMWeight
        }
        if(pbj.containsKey('vCenterId') && null != pbj.vCenterId && pbj.vCenterId instanceof Integer) {
            vCenterId = pbj.vCenterId
        }
        if(pbj.containsKey('vCenterId') && null != pbj.vCenterId && pbj.vCenterId instanceof Integer) {
            vCenterId = pbj.vCenterId
        }
        if(pbj.containsKey('datastoreId') && null != pbj.datastoreId && pbj.datastoreId instanceof Integer) {
            datastoreId = pbj.datastoreId
        }
        if(pbj.containsKey('clusterId') && null != pbj.clusterId && pbj.clusterId instanceof Integer) {
            clusterId = pbj.clusterId
        }

        if(pbj.containsKey('cloudBootDisk') && null != pbj.cloudBootDisk) {
            cloudBootDisk = pbj.cloudBootDisk
        }
        if(pbj.containsKey('cloudMachineType') && null != pbj.cloudMachineType) {
            cloudMachineType = pbj.cloudMachineType
        }
        if(pbj.containsKey('ami') && null != pbj.ami) {
            ami = (pbj.ami as String).toLowerCase()
        }
        if(pbj.containsKey('instanceType') && null != pbj.instanceType) {
            instanceType = InstanceType.fromValue((pbj.instanceType as String).toLowerCase())
        }

        if(pbj.containsKey('groupID') && null != pbj.groupID) {
            groupID = pbj.groupID
        }

        if(pbj.containsKey('enableVBS') && pbj.enableVBS instanceof Boolean) {
            enableVBS = pbj.enableVBS
        }
    }

    void setIpAddress(String ip) {
        this.ipAddress = ip
        if(this.ipAddress == null) {
            this.networkAdapters = null
        }
    }

    //networkAdapter allows for setting the ip address from a specific nic
    //if requireAutomation is true, then the function will check for an ip from an Automation = true nic before using an IP from any other nic
    String getIpAddress(int networkAdapter = 0, boolean requireAutomation = true) {
        if(ipAddress == null){
            if(networkAdapters != null) {
                if(networkAdapter > networkAdapters.size()) {
                    networkAdapter = 0
                }

                for(int i = networkAdapter; i < networkAdapters.size(); i++) {
                    if(networkAdapters[i].automation || !requireAutomation) {
                        if(ipStack == Constants.IPSTACK.DUAL_STACK || ipStack == Constants.IPSTACK.IPv4) {
                            Optional<String> optionalIpAddress = networkAdapters[i].ipv4Addresses.stream().filter ({ it -> Config.isValidIpv4Address(it) }).findFirst()
                            if(optionalIpAddress.isPresent()){
                                ipAddress = optionalIpAddress.get()
                                return ipAddress
                            }
                        }
                        if(ipStack == Constants.IPSTACK.DUAL_STACK || ipStack == Constants.IPSTACK.IPv6) {
                            //try to get a ip that is from DHCP first, then settle for a temporary address
                            Optional<String> optionalIpAddress = networkAdapters[i].ipv6Addresses.stream().filter ({ it -> it.contains("ffff:ffff") && Config.isValidIpv6Address(it) }).findFirst()
                            if(optionalIpAddress.isPresent()){
                                ipAddress = optionalIpAddress.get()
                                return ipAddress
                            }
                            optionalIpAddress = networkAdapters[i].ipv6Addresses.stream().filter ({ it -> Config.isValidIpv6Address(it)}).findFirst()
                            if(optionalIpAddress.isPresent()){
                                ipAddress = optionalIpAddress.get()
                                return ipAddress
                            }
                        }
                    }
                }

                //if no ip could be found on a nic where Automation = true, then go through the nics again without that requirement
                if(ipAddress == null && requireAutomation){
                    return getIpAddress(networkAdapter, false)
                }
            }
        }
        return ipAddress
    }

    boolean hasStaticIpAddress() {
        return false //not implemented
    }

    boolean isIpAddressValid(String ip) {
        if((ipStack == Constants.IPSTACK.DUAL_STACK || ipStack == Constants.IPSTACK.IPv4 || ipStack == null) && Config.isValidIpv4Address(ip)) {
            return true
        } else if((ipStack == Constants.IPSTACK.DUAL_STACK || ipStack == Constants.IPSTACK.IPv6) && Config.isValidIpv6Address(ip)) {
            return true
        }
        return false
    }

    void setNetworkAdapters(ArrayList<NetworkAdapter> netAdapters) {
        this.networkAdapters = netAdapters
        this.ipAddress = null
        networks.clear()
        networkAdapters.each { it ->
            networks.add(it.getNetworkId())
        }
    }

    void setPrimaryNetworkAdapters(int netAdapterIndex) {
        NetworkAdapter primary = getNetworkAdapter(netAdapterIndex)
        if(primary != null) {
            NetworkAdapter first = networkAdapters[0]
            networkAdapters.set(0, primary)
            networkAdapters.set(netAdapterIndex, first)
        }
        ipAddress = null
    }

    ArrayList<NetworkAdapter> getNetworkAdapters(){
        return networkAdapters
    }

    NetworkAdapter getNetworkAdapter(int networkAdapterIndex){
        if(networkAdapters != null && networkAdapters.size() > networkAdapterIndex){
            return networkAdapters[networkAdapterIndex]
        }
        return null
    }

    NetworkAdapter getNetworkAdapter(String networkName){
        Optional<NetworkAdapter> automationNet = networkAdapters.stream().filter ({ it -> it.networkName.equalsIgnoreCase(networkName) }).findFirst()
        if(automationNet.isPresent()){
            return automationNet.get()
        }
        return null
    }

    NetworkAdapter getAutomationNetworkAdapter(){
        Optional<NetworkAdapter> automationNet = networkAdapters.stream().filter ({ it -> it.isAutomation() }).findFirst()
        if(automationNet.isPresent()){
            return automationNet.get()
        }
        return null
    }

    String getName() {
        return m_name
    }
    void setName(String val) {
        if(null != val) {
            val = val.substring(0, Math.min(80, val.length()))
        }
        m_name = val
    }

    String getFqdn(String fallbackDomain) {
        return this.getName() + "." + getDomainName(fallbackDomain)
    }

    String getDomainName(String fallbackDomain) {
        if(!StringUtils.isEmpty(domain)) {
            return domain
        }
        return fallbackDomain
    }

    boolean isAptBased() {
        return (['DEB', 'MINT', 'UBU'].any{os_version.toString().startsWith(it)})
    }

    boolean isYumBased() {
        return (['AMZ', 'CENT', 'FED', 'MLOS', 'ORL', 'RED', 'SLOS'].any{os_version.toString().startsWith(it)})
    }

    String toString() {
        return getName()
    }

    def normalizeToList = { input ->
        if (input instanceof List) return input
        def slurper = new JsonSlurper()
        // input?.trim() returns null if input is null, which counts as 'false' in Groovy Truth
        if (input instanceof String && input?.trim()) {
            try {
                return slurper.parseText(input.replace("'", "\""))
            } catch (Exception e) {
                println "Failed to parse: ${e.message}"
            }
        }
        return []
    }
}
