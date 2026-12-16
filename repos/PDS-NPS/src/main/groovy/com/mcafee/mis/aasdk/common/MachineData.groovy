package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE
import com.mcafee.mis.aasdk.os.Machine
import org.apache.commons.lang.StringUtils

/**
 * Class to send data about test machines back from AASDK REST API
 */
public class MachineData {
    String hostName
    String ipAddress
    String domain
    String password
    String username
    String rootPassword
    String rootUsername
    String fqdn
    String osType
    boolean poweredOn
    Constants.OSLANGUAGE machineLanguage
    Integer bootOrder
    ROLE_TYPE role
    String moID
    LinkedHashMap machineCapabilities
    String masterVM
    String langCode
    String sourceVmName
    ArrayList<NetworkAdapter> networkAdapters
    Constants.IPSTACK ipStack

    public MachineData(Machine mach, boolean queryProvisioning = false, MachineCapabilities capabilities = null) {
        hostName = mach.name
        ipAddress = mach.getIPAddressEx(queryProvisioning)
        domain = mach.domain
        password = mach.credentials.password
        username = mach.credentials.username
        if (mach.getOSType().id.toUpperCase() == "LINUX") {
            rootPassword = mach.credentials.rootPassword
            rootUsername = mach.credentials.rootUsername
        }
        if (!StringUtils.isEmpty(domain) && domain.toLowerCase() != "null") {
            fqdn = "${hostName}.${domain}"
        } else {
            fqdn = hostName
        }
        machineLanguage = mach.getOSLanguage()
        osType = mach.getOSType()
        poweredOn = mach.isMachineRunning()
        bootOrder = mach.getBootOrder()
        role = mach.getRole()
        moID = mach.getVmMorId(queryProvisioning)
        if (null != capabilities) {
            machineCapabilities = capabilities.getMachineCapabilities()
        }
        masterVM = mach.getMachineInfo().masterVM
        langCode = machineLanguage.lang
        if(Constants.OSTYPE.WINDOWS == mach.getOSType()) {
            sourceVmName = "${masterVM}-${mach.getMachineInfo().osEdition.shortName.toString()}-${langCode.toString()}"
        } else {
            sourceVmName = "${masterVM}-${langCode.toString()}"
        }
        ipStack = mach.getMachineInfo().getIpStack()
        networkAdapters = mach.getMachineInfo().networkAdapters
    }

    public MachineData(String host, String ip, String machineDomain, Credential credentials, String os, boolean isRunning, int bootorder, ROLE_TYPE roleType, String vm_moid, Constants.OSLANGUAGE lang, Constants.IPSTACK ipStack, MachineCapabilities capabilities=null) {
        hostName = host
        ipAddress = ip
        domain = machineDomain
        password = credentials.password
        username = credentials.username
        if (os.toUpperCase() == "LINUX") {
            rootPassword = credentials.rootPassword
            rootUsername = credentials.rootUsername
        }
        if (null != machineDomain && machineDomain.toLowerCase() != "null" && machineDomain != "") {
            fqdn = "${host}.${machineDomain}"
        } else {
            fqdn = host
        }
        machineLanguage = lang
        osType = os
        poweredOn = isRunning
        bootOrder = bootorder
        role = roleType
        moID = vm_moid
        if (null != capabilities) {
            machineCapabilities = capabilities.getMachineCapabilities()
        }
        this.ipStack = ipStack
    }
}
