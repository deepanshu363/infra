package com.mcafee.mis.aasdk.os

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.AppLayerItemDownloader
import com.mcafee.mis.aasdk.app.appservers.FEServerBase
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.NetworkAdapter
import com.mcafee.mis.aasdk.common.SnapshotData
import com.mcafee.mis.aasdk.os.provision.AWS
import com.mcafee.mis.aasdk.os.provision.GCP
import com.mcafee.mis.aasdk.os.provision.Provision
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.mcafee.mis.aasdk.os.provision.gcp.GCPBase
import com.mcafee.mis.aasdk.os.provision.vsphere.CDAVirtualMachine
import com.mcafee.mis.aasdk.os.provision.vsphere.VCenterBase
import com.mcafee.mis.aasdk.os.provision.*
import com.mcafee.mis.aasdk.os.provision.vsphere.VSphereBase
import com.mcafee.mis.aasdk.os.remoting.NRAgent
import com.mcafee.mis.aasdk.os.remoting.SshJ
import com.vmware.vim25.VirtualMachineSnapshotTree
import com.vmware.vim25.mo.Task
import com.vmware.vim25.*
import com.vmware.vim25.mo.*
import com.vmware.vim25.mo.util.MorUtil
import org.apache.commons.lang.StringUtils
import org.apache.commons.lang3.SystemUtils
import software.amazon.awssdk.services.ec2.model.Snapshot

import java.text.SimpleDateFormat

/**
 * OS level POD functionality
 */
class OSLayer {
    private static Core m_aasdk
    private static synchronized ArrayList<Machine> m_machines = new ArrayList<Machine>()

    private static synchronized final Object primeObjectLock = new Object()
    private static synchronized boolean m_ActivePriming = false
    private static String m_ProvisionPrimerThreadName = "ProvisionPrimer"

    private static int m_firstRebootTimeout = 900  // Allow upto 15 minutes for first reboot

    OSLayer(Core aasdk, boolean validateHostnamesAndIP = false) {
        m_aasdk = aasdk
        m_machines = new ArrayList<Machine>()

        m_aasdk.Config.machineInfos.each {
            m_aasdk.Log.Trace("Loading ${it.name}")
            m_machines.add(new Machine(m_aasdk, it))
        }
        if(validateHostnamesAndIP) {
            m_aasdk.Log.Info("OSLayer: Validating Hostnames and IPs")
            validateMachineHostnameAndIp()
            // No need to reloadMachine() here: validateMachineHostnameAndIp() -> updatePropertiesFile() -> reloadMachines()
        }
    }

    private static reloadMachines() {
        if(!m_machines.isEmpty()) {
            m_machines.each {
                it.finalize()
            }
        }
        m_machines = new ArrayList<Machine>()
        m_aasdk.Config.loadMachinesBlob()
        m_aasdk.Config.machineInfos.each {
            m_aasdk.Log.Trace("Reloading ${it.name}")
            m_machines.add(new Machine(m_aasdk, it))
        }
    }

    static String copydownloadAppLayerItem(AppLayerItem itemData, int retries = 3) {
        AppLayerItemDownloader appLayerItemDownloader = new AppLayerItemDownloader(m_aasdk, itemData)
        return appLayerItemDownloader.downloadFromCache(retries)
    }

    void finalize() throws Throwable {
        if(!m_machines.isEmpty()) {
            m_machines.each {
                it.finalize()
            }
        }
    }

    static getConfig() {
        return m_aasdk.Config
    }

    static Machine getMachine(String hostname) {
        Machine machineToFind = null
        getMachines(true).each {
            m_aasdk.Log.Debug("${it.name.toUpperCase()} == ${hostname.toUpperCase()}")
            if (it.name.toUpperCase() == hostname.toUpperCase()) {
                machineToFind = it
                return true
            }
        }
        return machineToFind
    }

    static ArrayList<Machine> getMachinesJoinedToDC(Machine dc = getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)[0]){
        String command = 'powershell.exe -ExecutionPolicy Unrestricted -Command \"&Import-Module ActiveDirectory; Get-ADComputer -Filter * | Foreach-Object { $_.Name }\"'
        AResult response
        ArrayList<Machine> returned = new ArrayList<Machine>()
        if(!dc){
            m_aasdk.Log.Error("getMachinesJoinedToDC was not supplied a valid domain controller")
            return returned //I miss assert...
        }
        try{
            response = dc.execute(command, 300, true)
            returned += getMachines().findAll{response.stdOut.toUpperCase().readLines().contains(it.getName().toUpperCase())}
        } catch(Exception ex){
            m_aasdk.Log.Error("getMachinesJoinedToDC failed: ${ex.message}")
            m_aasdk.Log.Warn("getMachinesJoinedToDC command failed: ${command}")
            m_aasdk.Log.Debug("getMachinesJoinedToDC response.stdOut: ${response.stdOut}")
            m_aasdk.Log.Error("getMachinesJoinedToDC response.stdErr: ${response.stdErr}")
        } finally {
            return returned
        }
    }

    static ArrayList<Machine> getMachines(boolean includeController = false) {
        if(includeController) {
            return m_machines
        }
        if(m_machines.isEmpty()) {
            reloadMachines()
        }

        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()

        m_machines.each {
            if(it.getRole() != Constants.ROLE_TYPE.CONTROLLER){
                machinesToReturn.add(it)
            }

        }
        return machinesToReturn
    }

    static ArrayList<Machine> getMachinesByRoleandOSType(Constants.ROLE_TYPE roletype, Constants.OSTYPE ostype, Constants.BITNESS bitness=Constants.BITNESS.BOTH) {
        return getMachinesByRoleandOSType(new ArrayList<Constants.ROLE_TYPE>(Arrays.asList(roletype)), ostype, bitness)
    }

    static ArrayList<Machine> getMachinesByRoleandOSType(ArrayList<Constants.ROLE_TYPE> roletype, Constants.OSTYPE ostype, Constants.BITNESS bitness=Constants.BITNESS.BOTH) {
        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()
        m_aasdk.Log.Debug("Searching for Machines with OSTYPE: ${ostype} ROLE: ${roletype} BITNESS: ${bitness}")
        getMachines(true).each {
            m_aasdk.Log.Debug("Machine: ${it.name} OSTYPE: ${it.getOSType()} ROLE: ${it.getRole()} BITNESS: ${it.getOSBitness()}")

            if(roletype.contains(it.getRole()) && it.getOSType() == ostype) {
                if (bitness != Constants.BITNESS.BOTH) {
                    if (it.getOSBitness() == bitness) {
                        machinesToReturn.add(it)
                    }
                } else {
                    machinesToReturn.add(it)
                    m_aasdk.Log.Trace("Found Machine: ${it.name}")
                }
            }
        }
        return machinesToReturn
    }

    static ArrayList<MachineData> getMachineDatas(boolean ingoreInfrastructure = true) {
        ArrayList<Machine> theMachines = getMachines(true)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        theMachines.each {
            if (ingoreInfrastructure && it.role.isInfrastructure) {
                m_aasdk.Log.Debug("Skip Infrastructure Machine ${it.name}.")
            } else {
                machineDatas.add(new MachineData(it,true))
            }
        }

        return machineDatas
    }

    static ArrayList<MachineData> getServerMachineDatas(boolean includeController = false) {

        ArrayList<Machine> theMachines = getMachines(includeController)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        theMachines.each {
            if (it.role != Constants.ROLE_TYPE.CLIENT && it.role != Constants.ROLE_TYPE.APPCREATOR) {
                machineDatas.add(new MachineData(it,true))
            }
        }

        return machineDatas
    }

    static ArrayList<MachineData> getMachineDatasByRole(Constants.ROLE_TYPE desiredRole) {
        ArrayList<Machine> machines = getMachinesByRole(desiredRole)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        machines.each {
            machineDatas.add(new MachineData(it,true))
        }

        return machineDatas
    }

    static ArrayList<MachineData> getMachineDatasByOsType(Constants.OSTYPE desiredOS) {
        ArrayList<Machine> machines = getMachinesByOSType(desiredOS)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        machines.each {
            machineDatas.add(new MachineData(it,true))
        }

        return machineDatas
    }

    static ArrayList<MachineData> getMachineDatasByRoleTypeAndOsType(Constants.ROLE_TYPE desiredRole, Constants.OSTYPE desiredOS) {
        ArrayList<Machine> machines = getMachinesByRole(desiredRole)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        machines.each {
            if(it.getOSType() == desiredOS) {
                machineDatas.add(new MachineData(it,true))
            }
        }

        return machineDatas
    }


    static ArrayList<MachineData> getMachineDatasEx(boolean ingoreInfrastructure = true, boolean queryProvisioning = false, boolean returnCapabilities = false) {
        ArrayList<Machine> theMachines = getMachines(true)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        theMachines.each {
            if (ingoreInfrastructure && it.role.isInfrastructure) {
                m_aasdk.Log.Debug("Skip Infrastructure Machine ${it.name}.")
            } else {
                def capabilities = null
                if (returnCapabilities) {
                    capabilities = it.getMachineCapabilities()
                }
                machineDatas.add(new MachineData(it, queryProvisioning, capabilities))

            }
        }

        return machineDatas
    }

    static ArrayList<MachineData> getMachineDatasForServersEx(boolean includeController = false, boolean queryProvisioning = false, boolean returnCapabilities = false) {
        ArrayList<Machine> theMachines = getMachines(includeController)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        theMachines.each {
            if (it.role != Constants.ROLE_TYPE.CLIENT && it.role != Constants.ROLE_TYPE.APPCREATOR) {
                def capabilities = null
                if (returnCapabilities) {
                    capabilities = it.getMachineCapabilities()
                }
                machineDatas.add(new MachineData(it, queryProvisioning, capabilities))
            }
        }

        return machineDatas
    }

    static ArrayList<MachineData> getMachineDatasByRoleTypeEx(Constants.ROLE_TYPE desiredRole, boolean queryProvisioning = false, boolean returnCapabilities = false) {
        ArrayList<Machine> machines = getMachinesByRole(desiredRole)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        machines.each {
            def capabilities = null
            if (returnCapabilities) {
                capabilities = it.getMachineCapabilities()
            }
            machineDatas.add(new MachineData(it, queryProvisioning, capabilities))
        }

        return machineDatas
    }

    static ArrayList<MachineData> getMachineDatasByOsTypeEx(Constants.OSTYPE desiredOS, boolean queryProvisioning = false, boolean returnCapabilities = false) {
        ArrayList<Machine> machines = getMachinesByOSType(desiredOS)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        machines.each {
            def capabilities = null
            if (returnCapabilities) {
                capabilities = it.getMachineCapabilities()
            }
            machineDatas.add(new MachineData(it, queryProvisioning, capabilities))
        }

        return machineDatas
    }

    static ArrayList<MachineData> getMachineDatasByRoleTypeAndOsTypeEx(Constants.ROLE_TYPE desiredRole, Constants.OSTYPE desiredOS, boolean queryProvisioning = false, boolean returnCapabilities = false) {
        ArrayList<Machine> machines = getMachinesByRole(desiredRole)
        ArrayList<MachineData> machineDatas = new ArrayList<MachineData>()

        machines.each {
            if(it.getOSType() == desiredOS) {
                def capabilities = null
                if (returnCapabilities) {
                    capabilities = it.getMachineCapabilities()
                }
                machineDatas.add(new MachineData(it, queryProvisioning, capabilities))
            }
        }

        return machineDatas
    }

    static ArrayList<Machine> getMachinesByRole(Constants.ROLE_TYPE desiredRole) {
        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()
        boolean includeController = desiredRole == Constants.ROLE_TYPE.CONTROLLER

        getMachines(includeController).each {
            if(it.getRole() == desiredRole) {
                machinesToReturn.add(it)
            }
        }
        return machinesToReturn
    }

    static ArrayList<Machine> getMachinesByBootOrder(boolean includeController = false) {
        return getMachines(includeController).sort { it.bootOrder }
    }

    static ArrayList<Machine> getMachinesByGivenBootOrder(Integer bootOrder, boolean includeController = false) {
        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()

        getMachines(includeController).findAll() { it.bootOrder == bootOrder }.each {
            if( it.role != Constants.ROLE_TYPE.CONTROLLER) {
                machinesToReturn.add( getMachine( it.name))
            }
        }
        return machinesToReturn
    }

    static ArrayList<Machine> getMachinesByOSType(Constants.OSTYPE desiredType, boolean includeController = false) {
        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()
        getMachines(includeController).each {
            if(it.getOSType() == desiredType) {
                machinesToReturn.add(it)
            }
        }
        return machinesToReturn
    }

    static ArrayList<Machine> getMachinesByHostName(String name, boolean includeController = false) {
        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()
        getMachines(includeController).each {
            if(it.getName().toLowerCase() == name.toLowerCase()) {
                machinesToReturn.add(it)
            }
        }
        return machinesToReturn
    }

    static ArrayList<Machine> getMachinesByOSVersion(Constants.OSVERSION desiredVersion, boolean includeController = false) {
        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()
        getMachines(includeController).each {
            if(it.getOSVersion() == desiredVersion) {
                machinesToReturn.add(it)
            }
        }
        return machinesToReturn
    }

    //Returns a list of VSphere machines with one machine in the list that is tied to each vcenter
    static ArrayList<Machine> getMachinesWithUniqueVCenterIds() {
        Map<Integer, Machine> machinesToReturn = new LinkedHashMap<>()
        getMachines(true).each { m ->
            int id = m?.machineInfo?.vCenterId
            if (id > 0 && !machinesToReturn.containsKey(id)) {
                machinesToReturn[id] = m
            }
        }
        return new ArrayList<>(machinesToReturn.values())
    }

    static boolean deleteAppServers() {

        boolean success = true
        ArrayList<Machine> dxlMachines = getMachinesByRole(Constants.ROLE_TYPE.DXLBROKER)
        ArrayList<Machine> tieMachines = getMachinesByRole(Constants.ROLE_TYPE.TIESERVER)
        ArrayList<Machine> marMachines = getMachinesByRole(Constants.ROLE_TYPE.MARSERVER)
        ArrayList<Machine> tdmServerMachines = getMachinesByRole(Constants.ROLE_TYPE.TDMSERVER)
        ArrayList<Machine> atdMachines = getMachinesByRole(Constants.ROLE_TYPE.ATDSERVER)
        ArrayList<Machine> allAppservers = dxlMachines + tieMachines + marMachines + tdmServerMachines + atdMachines

        allAppservers.each {
            m_aasdk.Log.Trace("Powering off  appserver machine: ${it}")
            it.powerOff()
            m_aasdk.Log.Trace("Deleting appserver machine: ${it}")
            if(!it.delete()) {
                m_aasdk.Log.Warn("We couldn't delete the appserver machine ${it} and let's check if vms exist")
                //Let's try waiting and check if vm exists
                int vmExists = it.checkIfVMExistsEx()
                if(vmExists != 0) {
                    m_aasdk.Log.Info("VM ${it.name} still exists or we were unable to talk to vSphere")
                    success = false
                }
            }
        }
        return success
    }

    static boolean deleteMachines(ArrayList<Machine> deleteTheseMachines) {
        boolean success = true

        deleteTheseMachines.each { mach ->
            m_aasdk.Log.Info("Powering down VM with prejudice: ${mach.name}")
            if(!mach.powerOff()) {
                m_aasdk.Log.Warn("We failed to power down the VM but we will try again: ${mach.name}")
                if(!mach.powerOff()) {
                    m_aasdk.Log.Warn("We failed to power down the VM: ${mach.name}")
                }
            }
            m_aasdk.Log.Info("Sleeping 5 seconds before deleting VM")
            Thread.sleep(Constants.secondsToMilliseonds(5))
            if(mach.delete()) {
                m_aasdk.Log.Trace("VM successfully deleted: ${mach.getName()}")
                // Remove the appcreate machine from the PBJ
                m_machines.remove(mach)
                Config.deleteMachineFromPBJ(mach)
                updatePropertiesFile()
            } else {
                m_aasdk.Log.Warn("Unable to delete VM: ${mach.getName()}")
                m_aasdk.Log.Warn("We couldn't delete the machine ${mach} and let's check if vms exist")
                //Let's try waiting and check if vm exists
                int vmExists = mach.checkIfVMExistsEx()
                if(vmExists != 0) {
                    m_aasdk.Log.Info("VM ${mach.name} still exists or we were unable to talk to vSphere")
                    success = false
                }
            }
        }
        return success
    }

    // Provision everything *including* the Controller
    static boolean provisionEntirePod() {
        ArrayList<Machine> machinesToProvision = getMachines(true).findAll{!it.getMachineInfo().delayProvision && it.getMachineInfo().VMWeight != 0}
        return provisionMachinesThreaded(machinesToProvision)
    }

    // Provision everything *except* the Controller
    static boolean provisionMachines() {
        ArrayList<Machine> machinesToProvision = getMachines(false).findAll{!it.getMachineInfo().delayProvision && it.getMachineInfo().VMWeight != 0}
        return provisionMachinesThreaded(machinesToProvision)
    }

    // Provisiong the Controller *only*
    static boolean provisionController() {
        ArrayList<Machine> controllerMachine = getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        return provisionMachinesThreaded(controllerMachine)
    }

    static void startProvisioningPrimingIfNecessary(ArrayList<Machine> targetMachines) {
        m_aasdk.Log.Trace("startProvisioningPrimingIfNecessary: enter")
        if(targetMachines.size() > 1) {
            synchronized(primeObjectLock) {
                while(m_ActivePriming) {
                    m_aasdk.Log.Debug("We're actively priming so wait on the lock...")
                    primeObjectLock.wait()
                }
                m_ActivePriming = true
                m_aasdk.Log.Debug("Starting Thread: ${m_ProvisionPrimerThreadName}")
                Thread oneThread = Thread.start(m_ProvisionPrimerThreadName, {
                    try {
                        primeThePump(targetMachines)
                    } catch(Exception ex) {
                        throw ex
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                m_aasdk.Log.Debug("Joining on thread: ${m_ProvisionPrimerThreadName}")
                oneThread.join()
                m_ActivePriming = false
                m_aasdk.Log.Debug("Thread is done, so notify the lock...")
                primeObjectLock.notify()
            }
        }
        m_aasdk.Log.Trace("startProvisioningPrimingIfNecessary: exit")
    }

    private static void primeThePump(ArrayList<Machine> targetMachines) {
        m_aasdk.Log.Trace("primeThePump: ${targetMachines.size()}")
        if(!downloadNRA()) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERLOCATE, "NRA")
        }

        // If we're reusing a JSON, we likely have stale IP address.  Set them to 'null' in memory, so we'll be forced to query vSphere for new versions.
        m_aasdk.Log.Info("Resetting IP addresses for ${targetMachines.size()} machines.")
        resetIpAddressesInJson(targetMachines)

        // We've nuked IP addresses above, but *force* the CTRL IP to be written to the JSON.
        // This is needed when the provisioning threads start... so we can populate the guestinfo.cda.controller.ip
        // with something that is non-null
        ArrayList<Machine> ctrls = getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        m_aasdk.Log.Info("Resetting IP addresses for ${ctrls.size()} controller(s).")
        resetIpAddressesInJson(ctrls)

        if(m_aasdk.Config.getVCenterHostname() != null) {
            VSphere globalSphere = new VSphere(m_aasdk, new MachineInfo())
            if(globalSphere.primeThePump(targetMachines)) {
                m_aasdk.Log.Info("Successfully primed the pump for VSphere")
            } else {
                m_aasdk.Log.Error("We were unable to prime the pump for VSphere")
            }
        }

        m_aasdk.Log.Trace("primeThePump: Done!")
    }

    static boolean provisionMachinesThreaded(ArrayList<Machine> targetMachines) {
        m_aasdk.Log.Trace("provisionMachinesThreaded: ${targetMachines.size()}")
        startProvisioningPrimingIfNecessary(targetMachines)

        ArrayList<Thread> myThreads = new ArrayList<Thread>()

        final Object messageLock = new Object()
        ArrayList<String> myErrors = Collections.synchronizedList(new ArrayList<String>())

        // This will force other Threads to bail early on a single Thread failure.
        m_aasdk.Log.Info("Starting all provisioning threads (${targetMachines.size()})")
        Random myRandGenerator = new Random()
        targetMachines.each {mach ->
            boolean shouldJoinDomain = getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY).size() == 0 || Constants.ROLE_TYPE.CONTROLLER == mach.getRole()
            boolean isOrbitNode = m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE
            shouldJoinDomain &= !isOrbitNode
            boolean skipDomainJoinMAC = Boolean.parseBoolean(m_aasdk.Config.getUserParamItem("SkipDomainJoin_MAC"))
            if(skipDomainJoinMAC && Constants.OSTYPE.MAC == mach.getOSType()){
                m_aasdk.Log.Info("SkipDomainJoin_MAC is set to ${skipDomainJoinMAC}")
                shouldJoinDomain = false
            }
            m_aasdk.Log.Info("Starting provisioning thread for ${mach.getName()}")
            Thread oneThread = Thread.start(mach.getName(), {
                boolean individualStatus = true
                String machShortname = mach.getName().replaceFirst(m_aasdk.Config.getPodNumber(), "")
                String machMasterVm = mach.machineInfo.masterVM
                if(!StringUtils.isEmpty(mach.getOSEdition().shortName)) {
                    machMasterVm += "-${mach.getOSEdition().shortName}"
                }
                if(!StringUtils.isEmpty(mach.getOSLanguage().lang)) {
                    machMasterVm += "-${mach.getOSLanguage().lang}"
                }
                String logName = "Provision-" + machShortname
                int randSleepMS = myRandGenerator.nextInt(1000)
                m_aasdk.Log.Trace("Randomly sleeping ${randSleepMS}ms before starting thread...")
                Thread.sleep(randSleepMS)
                m_aasdk.Log.StartTiming(logName)
                boolean useTwoPartDomainScripts = mach.OSType == Constants.OSTYPE.WINDOWS // !m_aasdk.Config.newDomainJoin() || mach.OSVersion == Constants.OSVERSION.WIN2K8R2 || mach.OSVersion == Constants.OSVERSION.WIN7 || mach.OSVersion == Constants.OSVERSION.WIN2K8R2CORE
                //boolean useTwoPartDomainScripts = !m_aasdk.Config.newDomainJoin()
                try {
                    if(mach.canProvision()) {
                        if(mach.provisionMachineAsync()) {
                            m_aasdk.Log.Info("Sleeping for 5 seconds before proceeding...")
                            Thread.sleep(Constants.secondsToMilliseonds(5))
                        } else {
                            if(mach.getProvisionType() == Constants.PROVISION_TYPE.VSPHERE) {
                                m_aasdk.Log.Error("Unable to provision machine '${mach.getName()}' hosted on ${mach.getEsxHostName()}")
                            } else {
                                m_aasdk.Log.Error("Unable to provision machine '${mach.getName()}'")
                            }
                            synchronized(messageLock) {
                                individualStatus = false
                                myErrors.add("provisionMachineAsync() failed on ${mach.getName()}...")
                            }
                        }
                    } else {
                        m_aasdk.Log.Error("Unable to provision machine '${mach.getName()}'. Either target VM already exists or source VM was not found or powered-on.")
                        synchronized(messageLock) {
                            individualStatus = false
                            myErrors.add("canProvision() failed on ${mach.getName()}...")
                        }
                    }

                    if(myErrors.size() == 0) {
                        m_aasdk.Log.Info("Calling ${mach.getName()}.waitForProvision()")
                        boolean oneStatus = mach.waitForProvision()
                        m_aasdk.Log.Trace("waitForProvision(): ${oneStatus}")
                        if(!oneStatus) {
                            // Try to reset the machine, then wait for provisioning again...
                            if(mach.resetHard()) {
                                oneStatus = mach.waitForProvision()
                            }
                            if(!oneStatus) {
                                m_aasdk.Log.Error("Failed waitForProvision for '${mach.getName()}' hosted on ${mach.getEsxHostName()}")
                                synchronized(messageLock) {
                                    individualStatus = false
                                    myErrors.add("waitForProvision() failed on ${mach.getName()}...")
                                }
                            }
                        }
                    }

                    if(myErrors.size() == 0 && isOrbitNode && AWS.class == mach.getProvision().getClass()) {
                        //nothing more to mess with for AWS machines at this time
                        return
                    }

                    if(myErrors.size() == 0 && mach.machineInfo.enableVBS && Constants.PROVISION_TYPE.VSPHERE == mach.getProvisionType()) {
                        VSphere prov = mach.getProvision() as VSphere
                        prov.enableVirtualizationBasedSecurity()
                    }

                    if(myErrors.size() == 0 ) {
                        //make sure we have an ip address before continueing
                        int attempts = 0
                        int retries = NRAgent.VALID_IP_MAX_RETRIES * 3
                        String currentIP = mach.getIPAddressEx(true,true,5)
                        while(!mach.machineInfo.isIpAddressValid(currentIP) && attempts <= retries) {
                            m_aasdk.Log.Info("Current IP is invalid: ${currentIP}. Attempt ${attempts} of ${retries}")
                            if(mach.machineInfo.networkAdapters != null && mach.machineInfo.networkAdapters.size() > 0) {
                                m_aasdk.Log.Trace("Network adapters is not null, but only has local ip. Sleeping 10 seconds...")
                                Thread.sleep(Constants.secondsToMilliseonds(10))
                            }
                            currentIP = mach.getIPAddressEx(true,true,5)
                            attempts++
                        }
                        if(!mach.machineInfo.isIpAddressValid(currentIP)) {
                            synchronized(messageLock) {
                                individualStatus = false
                                myErrors.add("Unable to get an ip on machine: ${mach.getName()} after initial provisioning...")
                            }
                        }
                    }

                    if(myErrors.size() == 0) {
                        // Normally we'd call updatePropertiesFile() here, but we've instead decided to do it all at once.
                        if(!mach.getNra().resetLog()) {
                            m_aasdk.Log.Warn("Unable to reset NRA logs")
                        }

                        m_aasdk.Log.Info("Calling ${mach.getName()}.deployNRA()")
                        boolean oneStatus = deployNRA(mach)
                        m_aasdk.Log.Trace("deployNRA(): ${oneStatus}")
                        if(!oneStatus) {
                            synchronized(messageLock) {
                                individualStatus = false
                                myErrors.add("deployNRA() failed on ${mach.getName()}...")
                            }
                        }
                    }

                    if(myErrors.size() == 0) {
                        m_aasdk.Log.Info("Sleeping up to 180 seconds waiting for 30 seconds of idle...")
                        if(m_aasdk.Config.skipWaitForIdle() || mach.waitForIdle(30, 180, true)) {
                            m_aasdk.Log.Info("Machine is now idle.")
                        } else {
                            m_aasdk.Log.Debug("waitForIdle() returned false, but we won't fail the build because of it.")
                            /*
                            provisionStatus = false
                            synchronized (messageLock) {
                                myErrors.add("${mach.getName()} failed to waitForIdle()...")
                            }
                            */
                        }
                    }

                    if(myErrors.size() == 0) {
                        //USB drive was added to Windows clients that have usbDiskSizeGb > 0 in the PBJ during provisioning, upload scripts and format the usb drive now.
                        if(mach.getMachineInfo().usbDiskSizeGB > 0 && Constants.ROLE_TYPE.CLIENT == mach.getRole()) {
                            Provision prov = mach.provision
                            if(null != prov && VSphere.class == prov.getClass()) {
                                if(mach.getOSType() == Constants.OSTYPE.LINUX) {
                                    boolean mountUsbLinux = prov.addUsbLinux(mach)
                                    if(mountUsbLinux) {
                                        m_aasdk.Log.Info("Mounted the USB drive on ${mach.name}")
                                    } else {
                                        m_aasdk.Log.Error("Failed to mount USB drive on ${mach.name}")
                                        synchronized(messageLock) {
                                            individualStatus = false
                                            myErrors.add("addUsbLinux() failed on ${mach.getName()}...")
                                        }
                                    }
                                } else {
                                    boolean uploadResult
                                    uploadResult = prov.uploadUsbScriptsToMachine(mach)
                                    if(uploadResult) {
                                        prov.formatUsbDrive(mach)
                                    } else {
                                        m_aasdk.Log.Error("Failed to upload scripts to format USB drive")
                                        synchronized(messageLock) {
                                            individualStatus = false
                                            myErrors.add("uploadUsbScriptsToMachine() failed on ${mach.getName()}...")
                                        }
                                    }
                                }
                            } else {
                                m_aasdk.Log.Trace("Skip adding a ${mach.m_machineInfo.usbDiskSizeGB} GB USB drive for ${mach.name}. This feature is not supported on GCP")
                            }
                        } else {
                            m_aasdk.Log.Trace("Skip adding a USB drive for ${mach.name}, machine has usbDiskSize set to ${mach.m_machineInfo.usbDiskSizeGB} GB")
                        }

                        // set the selinux mode to Enforcing on centos and redhat machines

                        if(mach.getOSVersion() in [
                                Constants.OSVERSION.CENTOS7X,
                                Constants.OSVERSION.CENTOS8X,
                                Constants.OSVERSION.REDHAT8X,
                                Constants.OSVERSION.REDHAT7X,
                                Constants.OSVERSION.REDHAT9X
                        ]){
                            Provision prov = mach.provision
                            if(null != prov && VSphere.class == prov.getClass()) {
                                boolean setSeLinuxMode = prov.setSeLinuxMode(mach)
                                if(setSeLinuxMode) {
                                    m_aasdk.Log.Info("Set SeLinux mode to Enforcing on  ${mach.name}")
                                } else {
                                    m_aasdk.Log.Error("Failed to Set SeLinux mode to Enforcing on  ${mach.name}")
                                    synchronized(messageLock) {
                                        individualStatus = false
                                        myErrors.add("setSeLinuxMode() failed on ${mach.getName()}...")
                                    }
                                }
                            }
                        }

                        String disableSeLinux = m_aasdk.Config.getUserParamItem('DisableSeLinux')
                        if(disableSeLinux != null && disableSeLinux.toLowerCase() == "true")
                            {
                                boolean disableSeLinuxMode = mach.disableSeLinuxMode()
                                if(disableSeLinuxMode) {
                                    m_aasdk.Log.Info("Set SeLinux mode to Disabled on  ${mach.name}")
                                } else {
                                    m_aasdk.Log.Error("Failed to Set SeLinux mode to Disabled on  ${mach.name}")
                                    synchronized(messageLock) {
                                        individualStatus = false
                                        myErrors.add("DisableSeLinuxMode() failed on ${mach.getName()}...")
                                    }
                                }
                            }


                        // add ifcfg files for extra NIC's by hand in MLOS machines
                        if(mach.getOSVersion() in [
                                Constants.OSVERSION.MLOS,
                                Constants.OSVERSION.MLOS2X,
                                Constants.OSVERSION.MLOS3X,
                                Constants.OSVERSION.MLOS32
                        ]){
                            // Do nothing for MLOS
//                            Provision prov = mach.provision
//                            if(null != prov && VSphere.class == prov.getClass()) {
                                //TODO:: add network card configs manually
//                                ArrayList<VirtualEthernetCard> nics = new ArrayList<VirtualEthernetCard>()
//                                ArrayList<VirtualDevice> devices = prov.getDevices(source_vm)
//                                devices.each{
//                                    if(it instanceof VirtualEthernetCard){
//                                        nics += it
//                                    }
//                                }
//
//                                for(int i = 1; i < nics.size(); i++) {
//                                    String addNicCmd = "bash -c 'cat > /etc/sysconfig/network-scripts/ifcfg-eth${i} << EOF \nDEVICE=eth${i} \nBOOTPROTO=dhcp \nONBOOT=yes \nEOF"
//                                    AResult res = mach.execute(addNicCmd, 10)
//                                    m_aasdk.Log.Trace("Adding nic config for MLOS Machine: ${mach.name} Res: ${res}")
//                                    if(res.resultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0) {
//                                        int derp = 0
//                                    }
//                                    res = mach.execute("systemctl restart network", 30)
//                                    if(res.resultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0) {
//                                        int derp = 0
//                                    }
//                                }
//                            }
                        }
                    }

                    if(myErrors.size() == 0) {
                        if(!mach.getNra().uploadProvisioningScripts()) {
                            synchronized(messageLock) {
                                individualStatus = false
                                myErrors.add("Failed to upload new provisioning scripts to ${mach.getName()}...")
                            }
                        }
                    }


                    if(myErrors.size() == 0) {
                        if(useTwoPartDomainScripts) {
                            String timingName = "oldDomainJoin-" + mach.machineInfo.masterVM + "-" + mach.getName()
                            m_aasdk.Log.StartTiming(timingName)

                            if(disableWinUpdates(mach)) {
                                m_aasdk.Log.Info("Successfully disableWinUpdates before joining domain on ${mach.getName()}!")
                            } else {
                                m_aasdk.Log.Warn("Failed to disableWinUpdates before joining domain on ${mach.getName()}")
                            }

                            if(!isOrbitNode && myErrors.size() == 0 && !skipDomainJoinMAC) {
                                m_aasdk.Log.Info("Calling ${mach.getName()}.callCDARenameComp()")
                                boolean oneStatus = callCDARenameComp(mach)
                                m_aasdk.Log.Trace("callCDARenameComp(): ${oneStatus}")
                                if(!oneStatus) {
                                    synchronized(messageLock) {
                                        individualStatus = false
                                        myErrors.add("callCDARenameComp() failed on ${mach.getName()}...")
                                    }
                                }
                            }
                            if(myErrors.size() == 0) {
                                //set the machine ip stack before joining the domain
                                if(setMachineIpStack(mach)) {
                                    m_aasdk.Log.Info("Successfully set ip stack on ${mach.getName()}...")
                                } else {
                                    synchronized(messageLock) {
                                        individualStatus = false
                                        myErrors.add("setMachineIpStack() failed on ${mach.getName()}...")
                                    }
                                }

                                boolean wasSuccess = joinDomainAndVerifyUser(mach, shouldJoinDomain)
                                if(wasSuccess) {
                                    m_aasdk.Log.Info("Successfully joined domain!")
                                } else {
                                    synchronized(messageLock) {
                                        individualStatus = false
                                        myErrors.add("joinDomainAndVerifyUser() failed on ${mach.getName()}...")
                                    }
                                }
                            }
                            long duration = m_aasdk.Log.StopTiming(timingName)
                            m_aasdk.Log.Info("${mach.machineInfo.masterVM} OldWay ${Constants.millisecondsToSeconds(duration)}")
                        } else {
                            String timingName = "newDomainJoin-" + mach.machineInfo.masterVM + "-" + mach.getName()
                            m_aasdk.Log.StartTiming(timingName)
                            m_aasdk.Log.Info("Calling ${mach.getName()}.callJoinAndRename()")
                            boolean oneStatus = callJoinAndRename(mach, shouldJoinDomain)
                            m_aasdk.Log.Trace("callJoinAndRename(): ${oneStatus}")
                            if(!oneStatus) {
                                synchronized(messageLock) {
                                    individualStatus = false
                                    myErrors.add("callJoinAndRename() failed on ${mach.getName()}...")
                                }
                            }

                            long duration = m_aasdk.Log.StopTiming(timingName)
                            m_aasdk.Log.Info("${mach.machineInfo.masterVM} NewWay ${Constants.millisecondsToSeconds(duration)}")
                        }
                    }

                    if(myErrors.size() == 0 && mach.getOSType() == Constants.OSTYPE.LINUX) {
                        if(!mach.registerRedHatLocalRepos()) {
                            m_aasdk.Log.Warn("Failed to register red hat local repos on ${mach.name}")
                        }
                        //if(!mach.registerRedHat()) {
//                            m_aasdk.Log.Warn("Failed to register red hat on ${mach.name}")
////                            synchronized(messageLock) {
////                                individualStatus = false
////                                myErrors.add("registerRedHat() failed on ${mach.getName()}...")
////                            }
//                        }
                    }

//                    This can only work if SIP is turned off. Mac images in CDA should have SIP turned off by default, and unless specified in the user params, we will always turn it back on after this
//                    Note SIP is turned on in Mac ARM images so skip this if we are on a Mac ARM cluster
                    if(myErrors.size() == 0 && mach.getOSType() == Constants.OSTYPE.MAC && m_aasdk.Config.getPodType() != Constants.POD_TYPE.ORBIT_NODE &&
                            mach.getClusterType() != null && !mach.getClusterType().toUpperCase().startsWith("MACARM")) {
                        boolean needsReboot = false
                        String disableAMFI = m_aasdk.Config.getUserParamItem("disableAMFI")
                        if(disableAMFI != null && disableAMFI.toLowerCase() == "true") {
                            m_aasdk.Log.Info("Turning off AMFI for mac machine: ${mach.getName()}...")
                            try{
                                AResult res =  mach.execute("nvram boot-args=\"amfi_get_out_of_my_way=1\"", 30, false)
                                if(res.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                                    needsReboot = true
                                    m_aasdk.Log.Info("Turned AMFI off for: ${mach.getName()}")
                                }
                                else {
                                    m_aasdk.Log.Error("Unable to turn AMFI off for: ${mach.getName()}")
                                }
                            } catch (Exception ex){
                                m_aasdk.Log.Error("Unable to turn AMFI off for: ${mach.getName()}", ex)
                            }
                        }

                        String sipUserParam = m_aasdk.Config.getUserParamItem("disableSIP")
                        boolean enableSIP = (sipUserParam == null || sipUserParam.toLowerCase() != "true")
                        if(enableSIP) {
                            m_aasdk.Log.Info("Turning on SIP for mac machine: ${mach.getName()}...")
                            needsReboot = true
                            try{
                                AResult res =  mach.execute("csrutil clear", 30, false)
                                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                                    m_aasdk.Log.Error("Unable to turn SIP on for: ${mach.getName()}")
                                }
                            } catch (Exception ex){
                                m_aasdk.Log.Error("Unable to turn SIP on for: ${mach.getName()}", ex)
                            }
                        }
                        if(needsReboot && mach.rebootAndWaitForNra()) {
                            if(enableSIP) {
                                AResult res =  mach.execute("csrutil status", 30, false)
                                if(res.result != null && res.result.toString().toLowerCase().contains("enabled")) {
                                    m_aasdk.Log.Info("Turned SIP on for: ${mach.getName()}")
                                }
                            }
                        }
                    }
                }
                catch(Exception ex) {
                    m_aasdk.Log.Trace("provisionMachinesThreaded(): Caught exception and throwing it up", ex)
                    synchronized(messageLock) {
                        individualStatus = false
                        myErrors.add("Caught Exception ${ex.message} on ${mach.getName()}...")
                    }
                    throw ex
                } finally {
                    long duration = m_aasdk.Log.StopTiming(logName)
                    String verb = useTwoPartDomainScripts ? "OldWay" : "NewWay"
                    m_aasdk.Log.Info("MasterVM ${machMasterVm} provisioned ${verb} in " + Constants.millisecondsToSeconds(duration) + " seconds")
                    m_aasdk.Log.Info("MasterVM ${machMasterVm} provisioned in " + Constants.millisecondsToSeconds(m_aasdk.Log.GetElapsedTiming(logName)) + " seconds")

                    String taskName = "Provision ${machMasterVm}"
                    int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, taskName)
                    if(activityId > 0) {
                        m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, duration, individualStatus)
                    }

                    m_aasdk.Log.syncLog()
                }
            })

            myThreads.add(oneThread)
        }

        try{
            myThreads.each {
                it.join()
            }
        } catch(InterruptedException ie){
            /*
                Catching a thread.interrupt() call from jobBuildController(String outputFile), and throws an exception so we can break out
                from whatever the thread is doing. Thus, the thread will not have to obligate on finishing up whatever it's doing
                and significantly reduce the time, in this case, to stop a thread
             */
            m_aasdk.Log.Error("InterruptedException: ${ie}")

            m_aasdk.Log.Trace("Adding stuff to myErrors list")
            synchronized(messageLock){
                myErrors.add("Add interrupted exception to error list: ${ie.getMessage()}")
            }

            /*  Interrupt and join all the child threads before blowing up the stack from the parent.
                Or else, they'll become zombie (and that's scary D: )
             */
            m_aasdk.Log.Trace("Interrupting all the child threads")
            myThreads.each {
                if(it.isAlive()){
                    m_aasdk.Log.Trace("Will call interrupt on thread: ${it.getName()}")
                    it.interrupt()
                }
            }

            m_aasdk.Log.Trace("Waiting for all child threads to join")
            myThreads.each {
                it.join()
                m_aasdk.Log.Trace("Thread: ${it.getName()} has joined")
            }

            throw new Exception(ie)
        }

        m_aasdk.Log.Info("Done with all provisioning threads (${myThreads.size()})")
        if(myErrors.size() > 0) {
            m_aasdk.Log.Info("Encountered ${myErrors.size()} errors during provisioning")
            myErrors.each {
                m_aasdk.Log.Error(it)
            }
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, myErrors.last(), myErrors.size()-1 + " others")
        }

        m_aasdk.Log.Info("Checking and enabling Kernel Debugging (if required)...")
        boolean setupKD = false
        if(null != Config.nullOrValue(Config.getUserParamItem("EnableKernelDebugging"))) {
            if(Config.getUserParamItem("EnableKernelDebugging").toString().toLowerCase() == "true") {
                setupKD = true
                m_aasdk.Log.Info("EnableKernelDebugging is true...")
            }
        }
        if(myErrors.size() == 0 && setupKD == true) {
            m_aasdk.Log.Info("Calling enableKernelDebuggingOnClients()")
            boolean oneStatus = enableKernelDebuggingOnClients(targetMachines)
            m_aasdk.Log.Trace("enableKernelDebuggingOnClients(): ${oneStatus}")
            if(!oneStatus) {
                m_aasdk.Log.Error("enableKernelDebuggingOnClients() failed on one or more machines.")
            }
        }

        if(myErrors.size() == 0) {
            m_aasdk.Log.Info("Calling postApplyMachineAttributes()")
            boolean oneStatus = postApplyMachineAttributes(targetMachines)
            m_aasdk.Log.Trace("postApplyMachineAttributes(): ${oneStatus}")
            if(!oneStatus) {
                m_aasdk.Log.Error("postApplyMachineAttributes() failed on one or more machines.")
            }
        }
        updatePropertiesFile(targetMachines)
        m_aasdk.Log.Info("Provisioning with threads was successful...")
        return true
    }

    static boolean joinDomainAndVerifyUser(Machine oneMach, boolean shouldJoinDomain = true, Credential domainCredsToUse = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN), String dcIpAddress = null) {
        boolean isOrbitNode = m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE
        if(!isOrbitNode && !oneMach.getName().toUpperCase().startsWith(m_aasdk.Config.getPodNumber().toUpperCase())) {
            m_aasdk.Log.Warn("${oneMach.getName()} does not start with pod number ${m_aasdk.Config.getPodNumber()}")
        }
        final Object messageLock = new Object()
        ArrayList<String> myErrors = Collections.synchronizedList(new ArrayList<String>())

        //If Orbit nodes become domain joined, this may be a problem for them (drop the pod constraint).
        if(oneMach?.getProvisionType() == Constants.PROVISION_TYPE.VSPHERE && !oneMach?.isNraRunning()){
            VSphere vsphereProv = oneMach.getProvision() as VSphere
            VCenterBase vc = vsphereProv.getVCenterInstance()
            CDAVirtualMachine current = oneMach.getVmObject()
            if(!vc.vSphereMachineReady(current)){
                m_aasdk.Log.Warn("Rebooting ${oneMach.getName()} to fix VM details in vSphere")
                if(!oneMach.rebootAndWaitForNra(m_firstRebootTimeout, true, 45)){
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "Rebooting did not resolve NRA accessability on ${oneMach.getName()}...")
                }
            }
        }

        if(shouldJoinDomain) {
            if(oneMach.getNra().uploadProvisioningScripts()) {
                m_aasdk.Log.Info("Successfully uploaded scripts to ${oneMach.getName()}...")
            } else {
                synchronized(messageLock) {
                    myErrors.add("uploadProvisioningScripts() failed on ${oneMach.getName()}...")
                }
            }

            m_aasdk.Log.Info("We were requested to join these machines to a domain.")
            if(myErrors.size() == 0) {
                m_aasdk.Log.Info("Calling ${oneMach.getName()}.callCDADomainJoin()")

                boolean isDualStackLocalDomain = false
                if(Constants.OSTYPE.WINDOWS == oneMach.getOSType() && oneMach.getMachineInfo().getIpStack() == Constants.IPSTACK.DUAL_STACK && domainCredsToUse.getDomain().contains("local")) {
                    isDualStackLocalDomain = true
                }

                // If NIC is dual stack and you are attempting to join a local domain - Disbale IPv6
                m_aasdk.Log.Info("isDualStackLocalDomain: ${isDualStackLocalDomain.toString()}")
                if(isDualStackLocalDomain) {
                    m_aasdk.Log.Trace("Disable IPv6 on ${oneMach.getName()}")
                    if(!oneMach.disableIPv6Windows()) {
                        m_aasdk.Log.Warn("Failed to disable IPv6 on ${oneMach.getName()}")
                    }
                }

                // Add machine to domain
                boolean oneStatus = callCDADomainJoin(oneMach, domainCredsToUse, dcIpAddress)
                m_aasdk.Log.Info("callCDADomainJoin(): ${oneStatus}")

                // If NIC is dual stack and you are attempting to join a local domain - Re-enable IPv6
                if(isDualStackLocalDomain) {
                    // Re-enabe IPv6
                    m_aasdk.Log.Trace("Enable IPv6 on ${oneMach.getName()}")
                    if(!oneMach.enableIPv6Windows()) {
                        m_aasdk.Log.Warn("Failed to enable IPv6 on ${oneMach.getName()}")
                    }
                }

                // If the machine needs a pure IPv6 environment then change the DNS server to '2607:8d40:42:3684::41'
                boolean buildPureIPv6 = false
                if(null != Config.nullOrValue(Config.getUserParamItem("buildPureIPv6-PreDeploy"))) {
                    if(Config.getUserParamItem("buildPureIPv6-PreDeploy").toString().toLowerCase() == "true" && oneMach.getMachineInfo().getIpStack() == Constants.IPSTACK.IPv6) {
                        buildPureIPv6 = true
                        m_aasdk.Log.Info("buildPureIPv6-PreDeploy is true...")
                    }
                }
                if(buildPureIPv6) {
                    m_aasdk.Log.Trace("Change DNS to enure pure IPv6 environment on ${oneMach.getName()}")
                    if(!oneMach.setIPv6DNS("2607:8d40:42:3684::41")) {
                        m_aasdk.Log.Warn("Failed to change DNS to enure pure IPv6 environment on ${oneMach.getName()}")
                    }
                }

                if(!oneStatus) {
                    synchronized(messageLock) {
                        myErrors.add("callCDADomainJoin() failed on ${oneMach.getName()}...")
                    }
                }
            } else {
                m_aasdk.Log.Error("We have encountered an error somewhere. We have never called callCDADomainJoin()")
            }
        } else {
            m_aasdk.Log.Info("We were requested to not join these machines to a domain. Skipping callCDADomainJoin()")

            domainCredsToUse = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
            domainCredsToUse.domain = "localhost"
            if(isOrbitNode) {
                m_aasdk.Log.Info("Using OrbitNode creds instead")
                domainCredsToUse = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ORBITNODE)
            } else {
                // FedRAMP
                m_aasdk.Log.Info("Changing from ${domainCredsToUse.domain}\\${domainCredsToUse.username} to localhost\\Administrator")
            }

            m_aasdk.Log.Info("expectedLoggedInUser == ${domainCredsToUse.getUsername()}")
        }

        if(myErrors.size() == 0) {
            if(!verifyUserIsLoggedOn(oneMach, domainCredsToUse)) {
                synchronized(messageLock) {
                    myErrors.add("Not logged in as correct user on ${oneMach.getName()}...")
                }
            }
        }

        if(!isOrbitNode && myErrors.size() == 0) {
            m_aasdk.Log.Info("Calling ${oneMach.getName()}.postProvision()")
            if(!shouldJoinDomain) {
                m_aasdk.Log.Info("Changing from ${domainCredsToUse.domain}\\${domainCredsToUse.username} to localhost\\Administrator")
                domainCredsToUse = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
                domainCredsToUse.domain = "localhost"
            }
            boolean oneStatus = postProvision(oneMach, true, domainCredsToUse)
            m_aasdk.Log.Trace("postProvision(): ${oneStatus}")
            if(!oneStatus) {
                synchronized(messageLock) {
                    myErrors.add("PostProvision() failed on ${oneMach.getName()}...")
                }
            }
        }

        return myErrors.size() == 0
    }

    private static boolean verifyUserIsLoggedOn(Machine oneMach, Credential domainCredsToUse) {
        boolean goodToGo = false

        String domainShort = getConfig().getDomainShortname(domainCredsToUse.getDomain())
        String domainUser = domainCredsToUse.getUsername()
        String expectedUser = "${domainShort}\\${domainUser}"
        if(domainShort.equalsIgnoreCase("localhost")) {
            m_aasdk.Log.Info("Will check for user ${domainUser} instead of ${expectedUser}")
            expectedUser = domainUser
        }
        if(Constants.OSTYPE.MAC == oneMach.getOSType()) {
            String newUser = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).getRootUsername() ?: "root"
            m_aasdk.Log.Trace("Will check for user ${newUser} instead of ${expectedUser} because we are MAC")
            expectedUser = newUser
        } else if (Constants.OSTYPE.LINUX == oneMach.getOSType()) {
            String newUser = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootUsername() ?: "root"
            m_aasdk.Log.Trace("Will check for user ${newUser} instead of ${expectedUser} because we are LINUX")
            expectedUser = newUser
        }
        m_aasdk.Log.Info("expectedUser = ${expectedUser}")

        if(Constants.OSTYPE.WINDOWS == oneMach.getOSType() || Constants.OSTYPE.MAC == oneMach.getOSType()) {
            if(!oneMach.waitForNra(149)) {
                m_aasdk.Log.Info("NRA isn't running... so we need to reboot")
                if(!oneMach.rebootAndWaitForNra(148, false, 30)) {
                    m_aasdk.Log.Error("Unable to reboot after ")
                }
            }

            if(!oneMach.waitForNra(150)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.INFRASTRUCTURE_GENERIC, "WaitForNRA", oneMach.getName())
            }

            int attempts = 1
            goodToGo = isUserLoggedOn(oneMach, expectedUser)
            while(!goodToGo && attempts <= 3) {
                m_aasdk.Log.Info("Current user is not '${expectedUser.toLowerCase()}' as expected.  Reboot and check again for the ${attempts} time.")
                oneMach.rebootAndWaitForNra(120, false, 30)

                m_aasdk.Log.Info("Sleeping up to 300 seconds (for the ${attempts} time) waiting for 20 seconds of idle...")
                if(m_aasdk.Config.skipWaitForIdle() || oneMach.waitForIdle(20, 300, true)) {
                    m_aasdk.Log.Info("Machine is now idle.")
                }

                goodToGo = isUserLoggedOn(oneMach, expectedUser)
                attempts++
            }
        }

        if(goodToGo) {
            m_aasdk.Log.Info("We are logged in as expected!")
        } else {
            m_aasdk.Log.Error("Not logged in as ${expectedUser} on ${oneMach.getName()}...")
        }
        return goodToGo
    }

    // TODO: Performance: Make this threaded
    static void postDeploy(ArrayList<Machine> theMachines = null, boolean doReboot = false) {
        m_aasdk.Log.Info("Post Deployment configuration")
        if(theMachines == null) {
            theMachines = getMachinesByRoleandOSType(Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE.WINDOWS)
        }

        theMachines.each {
            m_aasdk.Log.Info("Configuration for Host: ${it.name}")
            if (it.getOSType() == Constants.OSTYPE.WINDOWS) {
                if(Constants.ROLE_TYPE.CLIENT == it.getRole()) {
                    ArrayList<String> regCommands = new ArrayList<String>()
                    // work around a windows idle issue where installers can stall out indefinitly
                    regCommands.add("REG DELETE \"HKLM\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion\\Schedule\\Maintenance\" /v MaintenanceDisabled /f")
                    // resetting the edge autoupdate
                    regCommands.add("REG DELETE \"HKLM\\SOFTWARE\\Policies\\Microsoft\\EdgeUpdate\" /v InstallDefault /f")
                    regCommands.each {oneCmd ->
                        m_aasdk.Log.Info("Executing: ${oneCmd}")
                        AResult oneRes = it.execute(oneCmd, 30, true)
                        m_aasdk.Log.Trace("EC:${oneRes.getExitCode()}: ${oneCmd}")
                    }

                    AResult displayAllFailures = it.execute("bcdedit /set {current} bootstatuspolicy displayallfailures", 5, true)
                    m_aasdk.Log.Debug("bcdedit.displayAllFailures: ${displayAllFailures}")
                }
            }

            if (doReboot) {
                it.reboot()
            }
        }

        m_aasdk.Log.Info("Sleeping 10 seconds so we can grab machine state")
        Thread.sleep(10000)

        if(doReboot) {
            m_aasdk.Log.Info("Waiting for machines to be ready after reboot")
            theMachines.each {
                if (!it.waitForNra()) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "waitForNra", it.getName())
                }
            }
        }
    }

    static private boolean postProvision(Machine theMach, boolean doReboot = true, Credential domainCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)) {
        boolean toRet = true
        boolean proxyWasSetup = true

        // TODO: Determine which of these are necessary for GCP machines

        ArrayList<String> windowsCommands = new ArrayList<String>()

        windowsCommands.add('fsutil 8dot3name set 0')
        windowsCommands.add('powershell Set-ExecutionPolicy Unrestricted')

        windowsCommands.add('powershell $PSVersionTable.PSVersion')

        String domain = m_aasdk.Config.getDomain().toUpperCase()
        String username = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN).getUsername()
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN).getPassword()

        // This code is not used during a regular POD build, so we should be okay using the values above in an ActiveDirectory/FedRAMP scenario
        if (m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA || m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_UPGRADE) {
            windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v AutoAdminLogon /t REG_SZ /d 1 /f")
            windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultDomainName /t REG_SZ /d ${domain} /f")
            windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultUserName /t REG_SZ /d ${username} /f")
            windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultPassword /t REG_SZ /d ${password} /f")
        } else {
            windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v AutoAdminLogon /t REG_SZ /d 1 /f")
            windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v AutoLogonCount /t REG_DWORD /d 987 /f")
            if(m_aasdk.Config.getPodType() != Constants.POD_TYPE.ORBIT_NODE) {
                // Make sure we autologon with our domainCreds... eventhough GPO should handle it.
                windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultDomainName /t REG_SZ /d ${domainCreds.getDomain()} /f")
                windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultUserName /t REG_SZ /d ${domainCreds.getUsername()} /f")
                windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultPassword /t REG_SZ /d ${domainCreds.getPassword()} /f")
            }

        }
        windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v GpNetworkStartTimeoutPolicyValue /t REG_DWORD /d 120 /f")

        // Enable full memory dumps
        windowsCommands.add("REG ADD \"HKLM\\System\\CurrentControlSet\\Control\\CrashControl\" /v CrashDumpEnabled /t REG_DWORD /d 1 /f")

        // Ctrl + Scroll + Scroll dumps
        windowsCommands.add("REG ADD \"HKLM\\System\\CurrentControlSet\\services\\i8042prt\\Parameters\" /v CrashOnCtrlScroll /t REG_DWORD /d 1 /f")
        windowsCommands.add("REG ADD \"HKLM\\System\\CurrentControlSet\\services\\kbdhid\\Parameters\" /v CrashOnCtrlScroll /t REG_DWORD /d 1 /f")

        // Enable NMI dumps
        windowsCommands.add("REG ADD \"HKLM\\System\\CurrentControlSet\\Control\\CrashControl\" /v NMICrashDump /t REG_DWORD /d 1 /f")

        // Enable WER crash dumps
        String crashDumpFolder = "${m_aasdk.Config.getAutomationDir()}\\crashDumps"
        windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows\\Windows Error Reporting\\LocalDumps\" /f")
        windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows\\Windows Error Reporting\\LocalDumps\" /v DumpType /t REG_DWORD /d 2 /f")
        windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows\\Windows Error Reporting\\LocalDumps\" /v DumpFolder /t REG_SZ /d ${crashDumpFolder} /f")
        windowsCommands.add("REG DELETE \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\AeDebug\" /f")
        windowsCommands.add("mkdir ${crashDumpFolder}")

        //windowsCommands.add("REG DELETE \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v AutoLogonCount /f")

        //Enable thrid-party Browser Extensions
        windowsCommands.add("REG ADD \"HKCU\\Software\\Microsoft\\Internet Explorer\\Main\" /v \"Enable Browser Extensions\" /t REG_SZ /d yes /f")

        // Disable Windows Update... hard!
        windowsCommands.add("REG ADD \"HKLM\\Software\\Policies\\Microsoft\\Windows\\WindowsUpdate\\AU\" /v NoAutoUpdate /t REG_DWORD /d 1 /f")
        windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows\\CurrentVersion\\WindowsUpdate\\Auto Update\" /v AUOptions /t REG_DWORD /d 1 /f")

        // Disable Automation AppStore updates
        windowsCommands.add("REG ADD \"HKLM\\SOFTWARE\\Policies\\Microsoft\\WindowsStore\" /v AutoDownload /t REG_DWORD /d 2 /f")
        windowsCommands.add("REG ADD \"HKLM\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\WindowsStore\\WindowsUpdate\" /v AutoDownload /t REG_DWORD /d 2 /f")

        // Enable remote desktop
        windowsCommands.add("REG ADD \"HKLM\\SYSTEM\\CurrentControlSet\\Control\\Terminal Server\" /v fDenyTSConnections /t REG_DWORD /d 0 /f")
        // Disable NLA for RDP
        windowsCommands.add("REG ADD \"HKLM\\SYSTEM\\CurrentControlSet\\Control\\Terminal Server\\WinStations\\RDP-Tcp\" /v SecurityLayer /t REG_DWORD /d 0 /f")

        // Disable the lockscreen
        windowsCommands.add("REG ADD \"HKLM\\SOFTWARE\\Policies\\Microsoft\\Windows\\Personalization\" /v NoLockScreen /t REG_DWORD /d 1 /f")

        // Disable Edge automatic updates via HKEY_LOCAL_MACHINE\SOFTWARE\Policies\Microsoft\EdgeUpdate, InstallDefault=(DWORD)0
        windowsCommands.add("REG ADD \"HKLM\\SOFTWARE\\Policies\\Microsoft\\EdgeUpdate\" /v InstallDefault /t REG_DWORD /d 0 /f")

        // Set Commercial ID
        windowsCommands.add("REG ADD \"HKLM\\SOFTWARE\\MICROSOFT\\Windows\\CurrentVersion\\Policies\\DataCollection\" /v CommercialId /t REG_SZ /d 901D1505-BEE9-4720-92F2-6D962A56E163 /f")


        // Enable long path for windows machines where version greater than 1607(which is rs1)
        if(theMach.isMachineNewerThan(Constants.OSVERSION.WIN10RS, Constants.OSTYPE.WINDOWS)){
            windowsCommands.add("REG ADD \"HKLM\\SYSTEM\\CurrentControlSet\\Control\\FileSystem\" /v LongPathsEnabled /t REG_DWORD /d 1 /f")

        }

        // Enable case sensitivity on >= RS4
        if(Boolean.parseBoolean(m_aasdk.Config.getUserParamItem("enable_dir_case_sensitivity"))
                && theMach.isMachineNewerThan(Constants.OSVERSION.WIN10RS4, Constants.OSTYPE.WINDOWS))  {
            windowsCommands.add("REG ADD \"HKLM\\SYSTEM\\CurrentControlSet\\Control\\FileSystem\" /v NtfsEnableDirCaseSensitivity /t REG_DWORD /d 3 /f")
        }

        // Prevent OSes from sleeping on battery
        windowsCommands.add("powercfg.exe -change -monitor-timeout-dc 0")
        windowsCommands.add("powercfg.exe -change -standby-timeout-dc 0")
        windowsCommands.add("powercfg.exe -change -hibernate-timeout-dc 0")
        windowsCommands.add("powercfg.exe -change -disk-timeout-dc 0")

        // Prevent OSes from sleeping on AC power
        windowsCommands.add("powercfg.exe -change -monitor-timeout-ac 0")
        windowsCommands.add("powercfg.exe -change -standby-timeout-ac 0")
        windowsCommands.add("powercfg.exe -change -hibernate-timeout-ac 0")
        windowsCommands.add("powercfg.exe -change -disk-timeout-ac 0")

        windowsCommands.add("ipconfig /registerdns")

        String localExpandDiskScript = m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX,m_aasdk.getConfig().getProjectRoot(), "scripts", "DomainJoin", "expand-c-volume.txt")
        String remoteExpandDiskScript = theMach.localizedPath(theMach.getNpsAutoDir(), "expand-c-volume.txt")
        String osVersion = theMach.getOSVersion().toString();
        boolean isWin2k25

        if(theMach.machineInfo.getUefi() == true && osVersion.equalsIgnoreCase("WIN2K25")) {
            isWin2k25 = true
        }
        if(!isWin2k25 && (osVersion.contains("WIN1124H2") || osVersion.contains("2K25") || osVersion.contains("WIN11SA") ||
                osVersion.contains("WIN11IOT") || osVersion.contains("WIN1125H2")  || osVersion.contains("WIN1126H1") || osVersion.contains("WIN2K25HP"))) {
            m_aasdk.Log.Info("remove recovery partition")
            String cmd =  "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.localizedPath(theMach.getNpsAutoDir(), "DeleteRecovery.ps1")} -computerName ${theMach.getName()}"
            AResult waitResult = theMach.execute(cmd, 90, true)
            m_aasdk.Log.Info(waitResult.stdOut.toString())
        }
        windowsCommands.add("diskpart /s ${remoteExpandDiskScript}")

        //# Does *not* stick after sysprep. :(
        windowsCommands.add('winrm quickconfig -q')

        windowsCommands.add('winrm set winrm/Config/client/auth "@{CredSSP=\"true\"}"')
        windowsCommands.add('winrm set winrm/Config/service/auth "@{CredSSP=\"true\"}"')

        //# Does *not* stick after sysprep. :(
        windowsCommands.add('winrm set winrm/Config/winrs "@{MaxMemoryPerShellMB =\"1024\"}"')
        windowsCommands.add('winrm set winrm/Config/winrs "@{IdleTimeout =\"7200000\"}"')

        if(theMach.isMachineRunning()) {
            if (theMach.getOSType() == Constants.OSTYPE.WINDOWS) {
                m_aasdk.Log.Info("--------------------")
                m_aasdk.Log.Info(theMach.getName())

                String bulkCommandsPathLocal = m_aasdk.getConfig().joinPaths(m_aasdk.getConfig().getProjectWorkspace(SystemUtils.IS_OS_LINUX), theMach.getName() + ".bat")
                String bulkCommandsPathRemote = theMach.localizedPath(theMach.getNpsAutoDir(), "postProv.bat")
                File bulkCommands = new File(bulkCommandsPathLocal)
                bulkCommands.withWriter{ out ->
                    out.println "@ECHO OFF"
                    windowsCommands.each {cmd ->
                        out.println cmd
                        out.println "echo %ERRORLEVEL%"
                    }
                }

                theMach.overwriteExisting = true

                theMach.uploadFile(localExpandDiskScript, remoteExpandDiskScript)
                theMach.uploadFile(bulkCommandsPathLocal, bulkCommandsPathRemote)

                m_aasdk.Log.Info("Executing: ${bulkCommandsPathRemote}")
                AResult resOne = theMach.execute(bulkCommandsPathRemote, 300, true)
                m_aasdk.Log.Info("EC:${resOne.getExitCode()}: ${bulkCommandsPathRemote}")

                String cmd = "c:\\windows\\system32\\gpupdate.exe /force"
                m_aasdk.Log.Info("Executing: ${cmd}")
                AResult resTwo = theMach.execute(cmd, 600, true)
                m_aasdk.Log.Trace("EC:${resTwo.getExitCode()}: ${cmd}")

                if (Constants.ROLE_TYPE.CLIENT == theMach.getRole()) {
                    // work around a windows idle issue where installers can stall out indefinitly
                    String idleCommand = "REG ADD \"HKLM\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion\\Schedule\\Maintenance\" /v MaintenanceDisabled /t REG_DWORD /d 1 /f"
                    m_aasdk.Log.Info("Executing: ${idleCommand}")
                    AResult res = theMach.execute(idleCommand, 10, true)
                    m_aasdk.Log.Trace("EC:${res.getExitCode()}: ${idleCommand}")
                }

                if (Constants.ROLE_TYPE.CONTROLLER == theMach.getRole() && !theMach.getMachineInfo().masterVM.toString().toUpperCase().contains("CTRLVS")) {

                    boolean isGCP = (theMach.getMachineInfo().provisioning == Constants.PROVISION_TYPE.GCP)
                    String eDriveCmd

                    if (isGCP) {
                        m_aasdk.Log.Info("GCP environment detected: Attaching and formatting physical disk.")

                        // 1. Attach the hardware
                        new GCPBase(m_aasdk, theMach.getMachineInfo()).attachEDrive(50, theMach.getMachineInfo().gcpDiskType)
                        Thread.sleep(30000) // Wait for Windows PnP to detect disk

                        // 2. Prepare PowerShell command
                        String script = theMach.localizedPath(theMach.getNpsAutoDir(), "format-and-mount-e-drive-gcp.ps1")
                        eDriveCmd = "powershell -ExecutionPolicy Bypass -NoProfile -NonInteractive -File ${script}"
                    } else {
                        m_aasdk.Log.Info("Standard environment detected: Partitioning Disk 1 via Diskpart.")

                        // Prepare Diskpart command
                        String script = theMach.localizedPath(theMach.getNpsAutoDir(), "format-and-mount-e-drive.txt")
                        eDriveCmd = "diskpart /s ${script}"
                    }

                    // Common Execution Logic
                    AResult res = theMach.execute(eDriveCmd, 30, true)
                    m_aasdk.Log.Info("E: Drive setup completed. Exit Code: ${res?.getExitCode()}")
                }

                // FIXME: This needs to be moved somewhere else in an ActiveDirectory/FedRAMP POD.
                if(Constants.ROLE_TYPE.DATABASE == theMach.getRole()) {
                    // NPS: AASDK needs to handle this now as part of it's DB setup.  It's not our responsibility anymore
                    /*
                    String domainShort = getConfig().getDomainShortname(domainCreds.getDomain())
                    String domainUser = domainCreds.getUsername()
                    String domainUserFull = "${domainShort}\\${domainUser}"
                    if(domainUser.equalsIgnoreCase("administrator")) {
                        m_aasdk.Log.Info("Will check add user ${domainUser} instead of ${domainUserFull}")
                        domainUserFull = domainUser
                    }

                    m_aasdk.Log.Info("Adding domain user ${domainUserFull} as sysadmin on ${theMach.getName()}")

                    String sqlCmd = "IF NOT EXISTS (SELECT 1 FROM sys.server_principals WHERE Name = '${domainUserFull}')" + System.lineSeparator()
                    sqlCmd += "BEGIN" + System.lineSeparator()
                    sqlCmd += "CREATE LOGIN [${domainUserFull}] FROM WINDOWS WITH DEFAULT_DATABASE=[master]" + System.lineSeparator()
                    sqlCmd += "END" + System.lineSeparator()
                    sqlCmd += "ALTER SERVER ROLE [sysadmin] ADD MEMBER [${domainUserFull}]" + System.lineSeparator()

                    Credential dbCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
                    MicrosoftSQL sqlTunnel = new MicrosoftSQL(m_aasdk, theMach.getIPAddress(), "master", dbCreds.getUsername(), dbCreds.getPassword())
                    int rowsUpdated = sqlTunnel.executeUpdate(sqlCmd)

                    m_aasdk.Log.Info("Checking for ${domainUserFull} in sysadmin role on ${theMach.getName()}")
                    HashMap sysAdmins = sqlTunnel.executeQuery("exec sp_helpsrvrolemember 'sysadmin'")
                    boolean wasSuccessful = false
                    if(null != sysAdmins) {
                        sysAdmins.keySet().each { oneKey ->
                            String currentUser = sysAdmins[oneKey]['MemberName']
                            if(null != currentUser && currentUser.toString().toLowerCase().contains(domainUserFull.toLowerCase())) {
                                wasSuccessful = true
                            }
                        }
                    }
                    if(wasSuccessful) {
                        m_aasdk.Log.Info("Successfully added ${domainUserFull} to sysadmin role")
                    } else {
                        m_aasdk.Log.Error("Could not add ${domainUserFull} to sysadmin role")
                    }
                     */
                }
            } else if (theMach.getOSType() == Constants.OSTYPE.LINUX) {
                // TODO: A lot of what setupProxies() does it duplicated in getPostProvCommandsForLinuxMachine()
                // A speed/maintainability improvement would be to consolidate that functionality into one method,
                // and allow that method to use an SSH connection *or* an NRA connection to do the work
                proxyWasSetup = theMach.setupProxies()

                String desiredHostname = theMach.getName().toUpperCase()

                String fqdn = theMach.getFqdn().toUpperCase()
                ArrayList<String> linuxCommands = new ArrayList<String>()

                //if (firstRes.getStdOut() != null && firstRes.getStdOut().toUpperCase().trim() != desiredHostname.toUpperCase().trim()) {
                if(theMach.getOSVersion() in [          //block 0 //FIXME: refactor block 0-4
                        Constants.OSVERSION.CENTOS6X,
                        Constants.OSVERSION.MLOS,
                        Constants.OSVERSION.MLOS2X,
                        Constants.OSVERSION.REDHAT6X,
                        Constants.OSVERSION.ORL6X,
                        Constants.OSVERSION.SLOS1X
                ]) {
                    m_aasdk.Log.Info("Setting proper hosts file and hostname for ${theMach.getName()}")
                    linuxCommands += "bash -c \"echo DHCP_HOSTNAME=${desiredHostname} >> /etc/sysconfig/network-scripts/ifcfg-eth0\""
                    linuxCommands += "sed -i \"s/^DOMAIN.*/DOMAIN=${domain}/g\" /etc/sysconfig/network"
                } else if(theMach.getOSVersion() in [   //block 1 //FIXME: refactor block 0-4
                        Constants.OSVERSION.CENTOS7X,
                        Constants.OSVERSION.CENTOS8X,
                        Constants.OSVERSION.MLOS32,
                        Constants.OSVERSION.MLOS3X,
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
                        Constants.OSVERSION.FEDW3X,
                        Constants.OSVERSION.FEDS3X,
                        Constants.OSVERSION.AMZ2017,
                        Constants.OSVERSION.AMZ2018,
                        Constants.OSVERSION.AMZ202X,
                        Constants.OSVERSION.SLOS1X,
                        Constants.OSVERSION.REDHAT10X,
                        Constants.OSVERSION.ALMA10X,
                        Constants.OSVERSION.ROCKY10X,
                        Constants.OSVERSION.ORL10X
                ]) {
                    m_aasdk.Log.Info("Setting proper hostname for ${theMach.getName()}")
                    linuxCommands += "bash -c \"echo DHCP_HOSTNAME=${desiredHostname} >> /etc/sysconfig/network-scripts/ifcfg-e*\""
                    linuxCommands += "bash -c \"echo DOMAIN=${domain} >> /etc/sysconfig/network\""
                }

                linuxCommands += "sed -i \"s/^127.0.0.1.*/127.0.0.1\t${fqdn} ${desiredHostname} localhost/g\" /etc/hosts"
                linuxCommands += "sed -i \"s/^127.0.1.1.*/127.0.1.1\t${fqdn} ${desiredHostname} localhost/g\" /etc/hosts"
                linuxCommands += "sed -i \"s/^255.255.255.255.*/255.255.255.255\t${fqdn} ${desiredHostname}  localhost/g\" /etc/hosts"
                linuxCommands += "sed -i \"s/^::1.*/::1\t\t${fqdn} ${desiredHostname} localhost/g\" /etc/hosts"
                linuxCommands += "sed -i \"s/^fe80::1%lo0.*/fe80::1%lo0\t${fqdn} ${desiredHostname} localhost/g\" /etc/hosts"

                linuxCommands += "sed -i \"s/^#.*//g\" /etc/hosts"

                if(theMach.getOSVersion() in [          //block 2 //FIXME: refactor block 0-4
                        Constants.OSVERSION.CENTOS6X,
                        Constants.OSVERSION.CENTOS7X,
                        Constants.OSVERSION.CENTOS8X,
                        Constants.OSVERSION.MLOS,
                        Constants.OSVERSION.MLOS2X,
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
                        Constants.OSVERSION.FEDS3X,
                        Constants.OSVERSION.FEDW3X,
                        Constants.OSVERSION.AMZ2017,
                        Constants.OSVERSION.AMZ2018,
                        Constants.OSVERSION.ORL6X,
                        Constants.OSVERSION.AMZ202X,
                        Constants.OSVERSION.REDHAT10X,
                        Constants.OSVERSION.ALMA10X,
                        Constants.OSVERSION.ROCKY10X,
                        Constants.OSVERSION.ORL10X
                ]) {
                    linuxCommands += "sed -i \"s/^HOSTNAME.*/HOSTNAME=${desiredHostname}/g\" /etc/sysconfig/network"
                }

                if(theMach.getOSVersion() in [          //block 3 //FIXME: refactor block 0-4
                        Constants.OSVERSION.CENTOS7X,
                        Constants.OSVERSION.ORL7UEK5,
                        Constants.OSVERSION.ORL7X,
                        Constants.OSVERSION.ORL8X,
                        Constants.OSVERSION.ORL9X,
                        Constants.OSVERSION.ORL10X,
                ]) {
                    //FIXME? Would we prefer the FQDN and STATIC?
                    //linuxCommands += "hostnamectl set-hostname ${fqdn} --static"
                } else if(theMach.getOSVersion() in [          //block 3 //FIXME: refactor block 0-4
                       Constants.OSVERSION.CENTOS8X,
                       Constants.OSVERSION.MLOS32,
                       Constants.OSVERSION.MLOS3X,
                       Constants.OSVERSION.REDHAT,
                       Constants.OSVERSION.REDHAT6X,
                       Constants.OSVERSION.REDHAT7X,
                       Constants.OSVERSION.REDHAT8X,
                       Constants.OSVERSION.REDHAT9X,
                       Constants.OSVERSION.ROCKY8X,
                       Constants.OSVERSION.ROCKY9X,
                       Constants.OSVERSION.ALMA8X,
                       Constants.OSVERSION.ALMA9X,
                       Constants.OSVERSION.UBUNTU1404,
                       Constants.OSVERSION.UBUNTU1604,
                       Constants.OSVERSION.UBUNTU1804DSK,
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
                       Constants.OSVERSION.AMZ202X,
                       Constants.OSVERSION.UBUNTU2204DSK,
                       Constants.OSVERSION.DEBIAN11X,
                       Constants.OSVERSION.OPSUSE15X,
                       Constants.OSVERSION.MINT21X,
                       Constants.OSVERSION.DEBIAN12X,
                       Constants.OSVERSION.UBUNTU2304DSK,
                       Constants.OSVERSION.UBUNTU2310DSK,
                       Constants.OSVERSION.UBUNTU2304,
                       Constants.OSVERSION.UBUNTU2310,
                       Constants.OSVERSION.AMZ202X,
                       Constants.OSVERSION.SLOS1X,
                       Constants.OSVERSION.SUSE15SPX,
                       Constants.OSVERSION.SUSE12SPX,
                       Constants.OSVERSION.SUSE12SP3,
                       Constants.OSVERSION.UBUNTU2404DSK,
                       Constants.OSVERSION.UBUNTU2504DSK,
                       Constants.OSVERSION.UBUNTU2510DSK,
                       Constants.OSVERSION.REDHAT10X,
                       Constants.OSVERSION.ALMA10X,
                       Constants.OSVERSION.ROCKY10X,
                       Constants.OSVERSION.DEBIAN13X,
                       Constants.OSVERSION.UBUNTU2604
                ]) {
                    linuxCommands += "hostnamectl set-hostname ${desiredHostname}"
                }

                // I think this has to be executed last, but I'm not 100% sure.
                if(theMach.getOSVersion() in [          //block 4 //FIXME: refactor block 0-4
                        Constants.OSVERSION.CENTOS7X,
                        Constants.OSVERSION.CENTOS8X,
                        Constants.OSVERSION.MLOS32,
                        Constants.OSVERSION.MLOS3X,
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
                        Constants.OSVERSION.FEDS3X,
                        Constants.OSVERSION.FEDW3X,
                        Constants.OSVERSION.AMZ2017,
                        Constants.OSVERSION.AMZ2018,
                        Constants.OSVERSION.AMZ202X,
                        Constants.OSVERSION.REDHAT10X,
                        Constants.OSVERSION.ALMA9X,
                        Constants.OSVERSION.ROCKY10X,
                        Constants.OSVERSION.ORL10X
                ]) {
                    //#TODO: Remove the yum calls once added to base image
                    linuxCommands += "/bin/bash -c \"sed -i 's#^proxy=.*#proxy=http:\\/\\/${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}\\/#g' /etc/yum.conf\""
                    linuxCommands += "yum -y update open-vm-tools"
                    linuxCommands += "yum -y install ntp"
                    linuxCommands += "timedatectl set-ntp true"
                }

                linuxCommands.each { cmd ->
                    m_aasdk.Log.Info("Executing: ${cmd}")
                    int timeOut = 15
                    if(cmd.contains("subscription-manager") || cmd.contains("yum") || cmd.contains("SUSEConnect") || cmd.contains("zypper")) {
                        timeOut = 90
                    }
                    AResult res = theMach.execute(cmd, timeOut)
                    m_aasdk.Log.Trace("Exit Code: ${res.getExitCode()} for cmd: ${cmd}")
                }
            } else if (Constants.OSTYPE.MAC == theMach.getOSType()) {
                proxyWasSetup = theMach.setupProxies()

                //Credential domainCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)
                Credential macCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC)

                ArrayList<String> macCommands = new ArrayList<String>()

                // A lot of what used to be here is now in callCDADomainJoin()
                macCommands.add("whoami")

                // FIXME: FedRAMP: When we have the ACLs setup for the DC correctly we can re-add this.
                // FIXME: We also need to setup the DNS list on the mac, too...
                macCommands.add("dseditgroup -o edit -n /Local/Default -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a ${domainCreds.getUsername()}@${domainCreds.getDomain()} -t user admin")

                // Disable the screensaver
                macCommands.add("defaults -currentHost write com.apple.screensaver idleTime 0")

                // Disable the screensaver on the Login Window
                macCommands.add("defaults -currentHost write com.apple.screensaver loginWindowIdleTime 0")

                // Allow network logins
                //macCommands.add("dscl . create /Groups/com.apple.loginwindow.netaccounts")
                //macCommands.add("dscl . create /Groups/com.apple.access_loginwindow")
                //macCommands.add("dseditgroup -o edit -n /Local/Default -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a ${domainCreds.getUsername()} -t user com.apple.loginwindow.netaccounts")
                //macCommands.add("dseditgroup -o edit -n /Local/Default -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a com.apple.loginwindow.netaccounts -t group com.apple.access_loginwindow")

                // Prevent background downloads from the Apple Store
                macCommands.add("defaults write /Library/Preferences/com.apple.SoftwareUpdate AutomaticDownload -boolean FALSE")

                // https://derflounder.wordpress.com/2018/04/04/suppressing-the-data-privacy-pop-up-window-on-macos-high-sierra/
                // https://github.com/rtrouton/rtrouton_scripts/blob/master/rtrouton_scripts/disable_apple_icloud_data_privacy_diagnostic_touch_id_siri_activation_lock_and_screentime_pop_ups/disable_apple_icloud_data_privacy_diagnostic_touch_id_siri_activation_lock_and_screentime_pop_ups.sh
                macCommands.each { cmd ->
                    m_aasdk.Log.Info("Executing: ${cmd}")
                    AResult res = theMach.execute(cmd, 60, false, 3)
                    m_aasdk.Log.Trace("Res: ${res}")
                }

                String resizeCmd = ""
                if (theMach.isMachineNewerThan(Constants.OSVERSION.MAC1100)) {
                    m_aasdk.Log.Debug("Skip resizing the APFS container")
                } else if (theMach.isMachineNewerThan(Constants.OSVERSION.MAC1013)) {
                    resizeCmd = "diskutil apfs resizeContainer disk0s2 0"
                } else if (theMach.machineInfo.os_version == Constants.OSVERSION.MAC1010) {
                    resizeCmd = "diskutil resizeVolume /dev/disk0s2 0%"
                } else {
                    resizeCmd = "diskutil resizeVolume /dev/disk0s2 0"
                }

                //AUTOMATIOO-9700: Increase timeout to 7 mins, this cmd could take upto 5 mins to run
                if(StringUtils.isNotBlank(resizeCmd)) {
                    m_aasdk.Log.Info("Executing: ${resizeCmd}")
                    AResult res = theMach.execute(resizeCmd, 420, false, 3)
                    m_aasdk.Log.Trace("Res: ${res}")
                }
            }


            if (Constants.OSTYPE.LINUX == theMach.getOSType() && theMach.getMachineInfo().getDiskSizeGB() > 50) {
                m_aasdk.Log.Info("Linux candidate for resizing the partition on machine ${theMach.getName()} with os version ${theMach.getOSVersion()}")

                // Ubuntu resizing support for Ubuntu >= 22.04
                if (theMach.isMachineNewerThan(Constants.OSVERSION.UBUNTU2204DSK) || theMach.isMachineNewerThan(Constants.OSVERSION.REDHAT7X)) {

                    ArrayList<String> linuxResizeCmds = new ArrayList<String>()

                    if (theMach.machineInfo.os_version == Constants.OSVERSION.UBUNTU2304DSK || theMach.machineInfo.os_version == Constants.OSVERSION.UBUNTU2404DSK) {
                        // Ubuntu 23 & 24 Desktop don't leverage a LVM FS, so the resizing steps are different than 22.04

                        // Resize partition 2 on /dev/sda to use & fill all available unallocated space of the disk
                        // - the echo yes is a work around for the Warning message confirmation from the parted cmd
                        linuxResizeCmds.add("bash -c \"echo -e 'yes\nyes' | parted ---pretend-input-tty /dev/sda resizepart 2 100%\"")

                        // Extend the root filesystem
                        linuxResizeCmds.add("resize2fs /dev/sda2")

                    } else if (theMach.isMachineNewerThan(Constants.OSVERSION.REDHAT7X) || theMach.machineInfo.os_version == Constants.OSVERSION.UBUNTU2204DSK || theMach.machineInfo.os_version == Constants.OSVERSION.UBUNTU2304) {

                        // exs. RHEL /dev/mapper/rhel-root (default), UBUNTU /dev/mapper/ubuntu--vg-ubuntu--lv
                        String rootPartitionDevice = "/dev/mapper/rhel-root"

                        // exs. RHEL /dev/rhel/root (default), UBUNTU /dev/ubuntu-vg/ubuntu-lv
                        String logicalVolumePath = "/dev/rhel/root"

                        // exs. RHEL /dev/sda2 or /dev/sda3 (default), UBUNTU /dev/sda3
                        String device = "/dev/sda3"

                        try {

                            // ### Step 1 ####
                            // # Get the device name that corresponds to the root file system
                            String rootPartitionDeviceCMD = "findmnt --noheadings --output SOURCE -T /"
                            m_aasdk.Log.Info("Executing: ${rootPartitionDeviceCMD}")
                            AResult res1 = theMach.execute(rootPartitionDeviceCMD, 60, true, 3)
                            m_aasdk.Log.Trace("Res: ${res1}")
                            if (res1.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                                m_aasdk.Log.Error("failed to execute command ${rootPartitionDeviceCMD}")
                            }
                            def rootPartitionDeviceOutput = res1.result.toString().trim()
                            if (rootPartitionDeviceOutput) {
                                rootPartitionDevice = rootPartitionDeviceOutput
                            }
                            m_aasdk.Log.Info("The partition device for '/' is: ${rootPartitionDevice}")

                            // ### Step 2 ####
                            // # Get the Logical Volume path
                            String logicalVolumePathCMD = "env LVM_SUPPRESS_FD_WARNINGS=1 lvs --noheadings -o lv_path"
                            m_aasdk.Log.Info("Executing: ${logicalVolumePathCMD}")
                            AResult res2 = theMach.execute(logicalVolumePathCMD, 60, true, 3, true)
                            m_aasdk.Log.Trace("Res: ${res2}")
                            if (res2.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                                m_aasdk.Log.Error("failed to execute command ${logicalVolumePathCMD}")
                            }
                            def logicalVolumePathOutput = res2.result.trim().split('\n')
                            if (logicalVolumePathOutput.size() >= 1) {
                                logicalVolumePathOutput.each { line ->
                                    if (!line.contains("/swap")) {
                                        logicalVolumePath = line.trim()
                                    }
                                }
                            }
                            m_aasdk.Log.Info("The logical volume path = ${logicalVolumePath}")

                            // ### Step 3 ####
                            // # Get the Physical Volume name (i.e., /dev/sda2 or sda1 or sda3)
                            String pvNameCMD = "env LVM_SUPPRESS_FD_WARNINGS=1 pvs --noheadings -o pv_name"
                            m_aasdk.Log.Info("Executing: ${pvNameCMD}")
                            AResult res3 = theMach.execute(pvNameCMD, 60, true, 3, true)
                            m_aasdk.Log.Info("Res: ${res3}")
                            if (res3.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                                m_aasdk.Log.Error("failed to execute command ${pvNameCMD}")
                            }
                            def physicalVolumePathOutput = res3.result.toString().trim()
                            if (physicalVolumePathOutput && physicalVolumePathOutput.startsWith('/dev/')) {
                                // setting device to the physical volume path
                                device = physicalVolumePathOutput
                            }
                            m_aasdk.Log.Info("The physical volume path is: ${device}")
                        } catch(Exception ex) {
                            m_aasdk.Log.Error(ex.message)
                        }

                        // Normalize the device name (e.g., from /dev/sda1 to /dev/sda)
                        def baseDevice = device.replaceAll(/\d+$/, '')
                        // Extract the partition number
                        def partitionNumber = device.substring(baseDevice.length())


                        // Resize identified partition on /dev/sda to use & fill all available unallocated space of the disk
                        linuxResizeCmds.add("parted /dev/sda resizepart ${partitionNumber} 100%")

                        // Resize the physical volume
                        linuxResizeCmds.add("pvresize ${device}")

                        // Logical volume extend
                        linuxResizeCmds.add("lvextend -l +100%FREE ${logicalVolumePath}")

                        // Extend the root filesystem
                        if (theMach.getOSVersion() in [
                                Constants.OSVERSION.UBUNTU2204DSK,
                                Constants.OSVERSION.UBUNTU2304
                        ]) {
                            // File System Type: Used for ext2, ext3, and ext4 file systems
                            linuxResizeCmds.add("resize2fs ${rootPartitionDevice}")
                        } else if (theMach.isMachineNewerThan(Constants.OSVERSION.REDHAT7X)) {
                            // File System Type: Used exclusively for XFS file systems.
                            linuxResizeCmds.add("xfs_growfs ${rootPartitionDevice}")
                        } else {
                            m_aasdk.Log.Info("Skip growing file system - Non-match on OS Version")
                        }

                    } else {
                        m_aasdk.Log.Info("Skip resizing - Non-match on OS Version")
                    }

                    if (!linuxResizeCmds.isEmpty()) {
                        linuxResizeCmds.each { cmd ->
                            m_aasdk.Log.Info("Executing: ${cmd}")
                            AResult res = theMach.execute(cmd, 60, true, 3)
                            m_aasdk.Log.Trace("Res: ${res}")
                        }
                    }
                }

            } else {
                m_aasdk.Log.Info("Resizing not required on machine ${theMach.getName()} with os version ${theMach.getOSVersion()}")
            }


            if(!proxyWasSetup) {
                m_aasdk.Log.Warn("Set proxy in MAC and Linux returned ${proxyWasSetup}")
            }
            if(!theMach.getNra().setNRAStartupOnLogin()) {
                m_aasdk.Log.Warn("Unable to set NRA for startup on machine ${theMach.getName()} from post provisioning. Bummer.")
            }
            if(doReboot) {
                m_aasdk.Log.Info("Done with ${theMach.getName()} post provisioning. Rebooting...")
                toRet = theMach.reboot()
            } else {
                m_aasdk.Log.Info("Done with ${theMach.getName()} post provisioning. Skipping reboot...")
            }
        } else {
            m_aasdk.Log.Warn("Post Provision was skipped for ${theMach.getName()}: the machine was not running...")
            toRet = false
        }

        m_aasdk.Log.Info("Sleeping 10 seconds so we can grab machine state")
        Thread.sleep(10000)

        if(doReboot && toRet) {
            m_aasdk.Log.Info("Waiting for machines to be ready")
            toRet &= theMach.waitForNra(600, 20)
            // TODO: Consider this code chunk here and removing the standalone reboot() call ~10 lines above
            // toRet &= theMach.rebootAndWaitForNra(240)
            if(!toRet) {
                m_aasdk.Log.Warn("We did not see NRA after waiting. Attempt to reset the machine and try again")
                if(theMach.isMachineRunning()) {
                    m_aasdk.Log.Info("The machine is running but apparently NRA is not.")
                    m_aasdk.Log.Info("We will attempt to reboot the machine and check for NRA again.")
                    if(theMach.reboot() && theMach.waitForNra()) {
                        m_aasdk.Log.Info("We rebooted again and NRA was back. Yay!")
                        toRet = true
                    } else {
                        m_aasdk.Log.Error("We tried to reboot and/or NRA was not avaiable. Yikes.")
                    }
                } else {
                    m_aasdk.Log.Error("The machine is not running. We are admitting failure here.")
                }
            }
            String fqdn = theMach.getFqdn().toUpperCase()
            String cmd = ""
            if(theMach.getOSVersion() in [
                    Constants.OSVERSION.CENTOS7X,
                    Constants.OSVERSION.ORL7UEK5,
                    Constants.OSVERSION.ORL7X,
                    Constants.OSVERSION.ORL8X,
                    Constants.OSVERSION.ORL9X,
                    Constants.OSVERSION.REDHAT7X,
                    Constants.OSVERSION.ORL10X
            ]) {
                // Added for Jira AUTOMATIOO-7765
                cmd = "hostnamectl --static set-hostname ${fqdn}"

                /*cmd = "dhclient -F ${fqdn}"
                m_aasdk.Log.Info("Executing: ${cmd}")
                res = theMach.execute(cmd, 10)
                m_aasdk.Log.Trace("EC:${res.getExitCode()}: ${cmd}")*/
            } else if(theMach.getOSVersion() in [
                    Constants.OSVERSION.CENTOS8X,
                    Constants.OSVERSION.MLOS32,
                    Constants.OSVERSION.MLOS3X,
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
                    Constants.OSVERSION.ALMA9X,
                    Constants.OSVERSION.ROCKY10X
            ]) {
                cmd = "hostnamectl set-hostname ${fqdn}"
            }

            if (StringUtils.isNotBlank(cmd)) {
                m_aasdk.Log.Info("Executing: ${cmd}")
                AResult res = theMach.execute(cmd, 5)
                m_aasdk.Log.Trace("EC:${res.getExitCode()}: ${cmd}")
            }
        }

        m_aasdk.Log.Info("Done with post-provisioning: ${toRet}")

        return toRet
    }

    /*
    @Deprecated
    static boolean tearDownPodThreaded(boolean includeController = true) {
        m_aasdk.Log.StartTiming("tearDownPodThreaded")
        ArrayList<Machine> targetMachines = getMachines(includeController)

        ArrayList<Thread> myThreads = new ArrayList<Thread>()

        m_aasdk.Log.Info("Starting all teardown threads (${targetMachines.size()})")
        targetMachines.each {mach ->
            m_aasdk.Log.Info("Starting teardown thread for ${mach.getName()}")
            Thread oneThread = Thread.start(mach.getName(), {
                try {
                    m_aasdk.Log.Info("Shutting down VM: ${mach.name}")
                    m_aasdk.Helper.fatalOnDenyName(mach.name)
                    if(mach.OSType == Constants.OSTYPE.WINDOWS && mach.isNraRunning()) {
                        mach.getNra().uploadProvisioningScripts()
                        // If this take a bunch of time, or retries a lot, we'll want to expore 'retries', and set to 0.
                        mach.NRA_IP_RETRIES = 0
                        String removeFromDomainCmd = "powershell.exe -ExecutionPolicy Unrestricted -File ${m_aasdk.Config.getAutomationDir()}\\CDA-RemoveComputer.ps1 -domainName ${mach.getDomain()}"
                        AResult res = mach.execute(removeFromDomainCmd, 20, true)
                        m_aasdk.Log.Info("RemoveComputer = ${res}")
                        Thread.sleep(5000)
                        mach.executeAsync("ipconfig /release", 3, true, 0)
                    }

                    //un-register the VM from RedHat before we delete it
                    if(mach.OSVersion.id in["REDHAT", "REDHAT6X", "REDHAT7X", "REDHAT8X", "REDHAT9X", "ROCKY8X", "ROCKY9X", "REDHAT10X"] &&
                            mach.machineInfo.provisioning != Constants.PROVISION_TYPE.AWS && mach.isNraRunning()){
                        String username = "root"
                        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootPassword()
                        String ipAddress = mach.getIPAddress()
                        int port = 22
                        SshJ ssh = new SshJ(ipAddress, username, password, m_aasdk, port)
                        ssh.overwriteExisting = true
                        String removesubscriptionCmd = "subscription-manager remove --all"
                        AResult systemdResult = ssh.execute(removesubscriptionCmd.toString(), execAsSudo)
                        if(Constants.RESULT_TYPE.SUCCESS != systemdResult.ResultType) {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "${removesubscriptionCmd.toString()} using SSHJ", mach.getName())
                        }
                    }

                    mach.powerOff()

                    // per Jira https://jira-lvs.prod.mcafee.com/browse/AUTOMATIOO-5593 we are going to revert to the
                    // POSTDEPLOY snapshot to speed up deleting VM's so that all of the snapshots don't get consolidated
                    if (mach.checkIfSnapshotExists(Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id)) {
                        m_aasdk.Log.Info("Attempting to revert to the POSTDEPLOY")
                        if (!mach.revertToSnapshot(Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id)) {
                            m_aasdk.Log.Warn("Failed to revert to the POSTDEPLOY snapshot")
                        }
                    }

                    m_aasdk.Log.Info("Sleeping 5 seconds before deleting VM")
                    Thread.sleep(Constants.secondsToMilliseonds(5))

                    if(!mach.delete()) {
                        m_aasdk.Log.Error("Unable to delete VM: ${mach.getName()}")
                    }
                } catch(Exception ex) {
                    throw ex
                } finally {
                    m_aasdk.Log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }

        myThreads.each {
            it.join()
        }

        m_aasdk.Log.StopTiming("tearDownPodThreaded")
        return targetMachines.first().deletePodFolder()
    }
     */

    static void destroyMachines(ArrayList<Machine> targetMachines) {
        targetMachines.each {
            m_aasdk.Log.Info("Shutting down VM: ${it.name}")
            m_aasdk.Helper.fatalOnDenyName(it.name)
            if(it.OSType == Constants.OSTYPE.WINDOWS) {
                // If this take a bunch of time, or retries a lot, we'll want to expore 'retries', and set to 0.
                it.executeAsync("ipconfig /release", 3, true, 0)
            }
            it.powerOff()
        }

        m_aasdk.Log.Info("Sleeping 5 seconds before deleting all VMs")
        Thread.sleep(Constants.secondsToMilliseonds(5))

        // Delete all machines
        targetMachines.each {
            m_aasdk.Log.Info("Deleting VM: ${it.name}")
            it.delete()
        }
    }

    /*
    @Deprecated
    static boolean tearDownPod(boolean includeController = true) {
        m_aasdk.Log.StartTiming("tearDownPod")
        if (Constants.POD_TYPE.STAGE_UPGRADE  != getConfig().getPodType() && Constants.POD_TYPE.PROD_UPGRADE  != getConfig().getPodType()) {
            ArrayList<Machine> targetMachines = getMachines(includeController)
            // Shutdown all machines (nice)
            targetMachines.each {
                m_aasdk.Log.Info("Shutting down VM: ${it.name}")
                m_aasdk.Helper.fatalOnDenyName(it.name)
                if(it.OSType == Constants.OSTYPE.WINDOWS) {
                    // If this take a bunch of time, or retries a lot, we'll want to expore 'retries', and set to 0.
                    it.executeAsync("ipconfig /release", 3, true, 0)
                }
                it.powerOff()
            }

            // TODO: Figure out how to unprovision WebSaas machines before we're totally done.

            m_aasdk.Log.Info("Sleeping 5 seconds before deleting all VMs")
            Thread.sleep(Constants.secondsToMilliseonds(5))

            // Delete all machines
            targetMachines.each {
                m_aasdk.Log.Info("Deleting VM: ${it.name}")
                it.delete()
            }
            // TODO: Figure out how the Controller can destroy itself...
            m_aasdk.Log.StopTiming("tearDownPod")
            return targetMachines.first().deletePodFolder()
        }
        return true
    }
     */

    static int tearDownPodThreadedEx() {
        Object myLock = new Object()
        int exitCode = 0
        m_aasdk.Log.StartTiming("tearDownPodThreadedEx")
        ArrayList<Machine> targetMachines = getMachines(true)

        // AUTOMATIOO-10290
        m_aasdk.Log.Info("Ensuring NO_OP machines are not considered for teardown")
        targetMachines = targetMachines.findAll { Constants.PROVISION_TYPE.NO_OP != it.getProvisionType() }

        ArrayList<Thread> myThreads = new ArrayList<Thread>()

        m_aasdk.Log.Info("Starting all teardown threads (${targetMachines.size()})")

        if(targetMachines.size() > 0) {
            targetMachines.each {mach ->
                m_aasdk.Log.Info("Starting teardown thread for ${mach.getName()}")
                Thread oneThread = Thread.start(mach.getName(), {
                    try {
                        m_aasdk.Helper.fatalOnDenyName(mach.name)
                        //un-register the VM from RedHat before we delete it
                        if(mach.OSVersion.id in ["REDHAT", "REDHAT6X", "REDHAT7X", "REDHAT8X", "REDHAT9X"] && mach.provisionType != Constants.PROVISION_TYPE.AWS) {
                            m_aasdk.Log.Info("Removing RedHat subscriptions from the machine ${mach.name}")
                            try {
                                if (mach.isMachineRunning() && mach.isNraRunning()) {
                                    m_aasdk.Log.Info("${mach.name} is running and NRA is reachable")
                                    ArrayList<String> removeSubscriptionCmds = new ArrayList<String>()
                                    removeSubscriptionCmds.add("subscription-manager remove --all")
                                    removeSubscriptionCmds.add("subscription-manager unregister")
                                    removeSubscriptionCmds.add("subscription-manager clean")
                                    removeSubscriptionCmds.each {oneCmd ->
                                        AResult removeRes = mach.execute(oneCmd, 120)
                                        m_aasdk.Log.Info("removeRes = ${removeRes}")
                                        if(Constants.RESULT_TYPE.SUCCESS != removeRes.ResultType || removeRes.exitCode != 0) {
                                            m_aasdk.Log.Warn("We failed to execute ${oneCmd} on RedHat: ${mach.name}")
                                        }
                                    }
                                } else {
                                    m_aasdk.Log.Error("${mach.name} is not running and/or NRA is not reachable.  Subscription removal is skipped.")
                                }
                            } catch (Exception ex) {
                                m_aasdk.Log.Error("Exception trying to remove RedHat subscription", ex)
                            }
                        }

                        //release ip reservation in DHCP
                        if(mach.OSType == Constants.OSTYPE.WINDOWS) {
                            // If this take a bunch of time, or retries a lot, we'll want to expore 'retries', and set to 0.
                            mach.executeAsync("ipconfig /release", 3, true, 0)
                        }

                        m_aasdk.Log.Info("Powering down VM with prejudice: ${mach.name}")
                        if(!mach.powerOff()) {
                            m_aasdk.Log.Warn("We failed to power down the VM but we will try again: ${mach.name}")
                            if(!mach.powerOff()) {
                                m_aasdk.Log.Warn("We failed to power down the VM: ${mach.name}")
                            }
                            //synchronized(myLock) {
                            //    exitCode = 4
                            //}
                        }

                        m_aasdk.Log.Info("Sleeping 5 seconds before deleting VM")
                        Thread.sleep(Constants.secondsToMilliseonds(5))

                        if(mach.getProvisionType() == Constants.PROVISION_TYPE.VSPHERE && mach.machineInfo.usbDiskSizeGB > 0) {
                            m_aasdk.Log.Info("We need to delete USB VMDK files on the ESX host before deleting the VM")
                            Provision prov = mach.provision
                            if(!prov.deleteVMDKEntries()) {
                                m_aasdk.Log.Error("Unable to delete USB VMDK files on machine '${mach.getName()}'")
                                m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.POD_TEARDOWN, "Don't delete VM ${mach.getName()}, go in and manually delete USB VMDK's from the ESX host first.")
                            }
                        }

                        if(mach.delete()) {
                            m_aasdk.Log.Trace("VM successfully deleted: ${mach.getName()}")
                            //ISO cleanup after VM deletion
                            if(mach.role.toString().equalsIgnoreCase("SWG") || mach.role.toString().equalsIgnoreCase("SIEM")) {
                                m_aasdk.Log.Info("Deleting ISO from datastore at NPS_DESTROY step")
                                VSphere vProv = mach.getProvision() as VSphere
                                if(!vProv.getVCenterInstance().removeDirectoryFromDatastore("${mach.getName()}-iso", mach.getDatastoreName())) {
                                    m_aasdk.Log.Error("Unable to remove the ISO container directory during NPS_DESTROY")
                                }
                            }
                        } else {
                            m_aasdk.Log.Warn("Unable to delete VM: ${mach.getName()}")
                            int vmExists = mach.checkIfVMExistsEx()
                            synchronized(myLock) {
                                switch(vmExists) {
                                    case -1:
                                        m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.POD_TEARDOWN, "${mach.getProvisionType().desc} connection cannot be made. Unable to delete VM ${mach.getName()}")
                                        exitCode |= 16
                                        break
                                    case 0:
                                        m_aasdk.Log.Info("After checking again the VM ${mach.getName()} does not exist. This is what we wanted.")
                                        break
                                    case 1:
                                        m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.POD_TEARDOWN, "Unable to delete VM ${mach.getName()}")
                                        exitCode |= 8
                                        break
                                }
                            }
                        }
                    } catch(Exception ex) {
                        m_aasdk.Log.Error("Exception from tearDownPodThreadedEx()", ex)
                        synchronized(myLock) {
                            exitCode |= 4
                        }
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                myThreads.add(oneThread)
            }

            myThreads.each {
                it.join()
            }

            if(0 == exitCode) {
                if(m_aasdk.Config.getPodType() != Constants.POD_TYPE.ORBIT_NODE) {
                    ArrayList<Machine> vcentersToCheck = getMachinesWithUniqueVCenterIds()
                    vcentersToCheck.each {
                        if(!it.deletePodFolder()){
                            m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.POD_TEARDOWN, "Unable to deletePodFolder in VCenterId:${it.machineInfo.vCenterId}")
                            exitCode |= 16
                        }
                    }
                }
            }
        }
        m_aasdk.Log.StopTiming("tearDownPodThreadedEx")
        m_aasdk.Log.Trace("tearDownPodThreadedEx() ${exitCode}")
        return exitCode
    }

    // Reworked

    static ArrayList<String> createSnapshotEx(String snapshotName, ArrayList<Machine> machines, boolean memory = false) {
        ArrayList<Thread> allThreads = new ArrayList<Thread>()
        ArrayList<String> errors = new ArrayList<String>()
        final Object messageLock = new Object()

        if(null == machines || machines.isEmpty()) {
            errors.add("Invalid request with zero machines selected")
            return errors
        }

        if(snapshotName != null && snapshotName != "") {
            machines.each {mach ->
                Thread thread = Thread.start(mach.name, {
                    try {
                        m_aasdk.Log.Info("Starting createSnapshot thread on ${mach.name}")
                        if(mach.machineInfo.provisioning == Constants.PROVISION_TYPE.PARALLELS) {
                            m_aasdk.Log.Info("Skipping ${mach.name} because it is running in Parallels")
                        } else if(!mach.createSnapshot(snapshotName, memory)) {
                            synchronized(messageLock) {
                                String errMsg = "Failed to create snapshot ${snapshotName} on ${mach.name}..."
                                errors.add(errMsg)
                            }
                        }
                    } catch(Exception ex) {
                        synchronized(messageLock) {
                            String errMsg = "Exception trying to create snapshot ${snapshotName} on ${mach.name}: ${ex.message}"
                            errors.add(errMsg)
                        }
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                allThreads.add(thread)
            }
            allThreads.each {
                it.join()
            }
        }

        if(errors.size() > 0) {
            errors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        return errors
    }

    static boolean createSnapshot(String snapshotName, ArrayList<Machine> machines, boolean powerOnAfterCreate = true, boolean memory = false) {

        if(null == machines || machines.isEmpty()) {
            m_aasdk.Log.Error("Invalid request with zero machines selected")
            return false
        }

        if(!memory) {
            if(!powerOffVMs(machines)) {
                m_aasdk.Log.Error("Failed to power off one or more required VMs")
                m_aasdk.Log.Debug("Try again so we can be sure...")
                if(!powerOffVMs(machines)) {
                    m_aasdk.Log.Error("We still were not able to power off one or more VMs. Returning false for real.")
                    return false
                }
            }
        }

        ArrayList<String> errors = createSnapshotEx(snapshotName, machines, memory)
        if(errors.size() > 0) {
            errors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        if(!memory || powerOnAfterCreate) {
            Thread.sleep(1000)
            if(!powerOnVMs(machines)) {
                m_aasdk.Log.Error("Failed to power on one or more required VMs")
                return false
            }
        }

        return errors.size() == 0
    }

    static VirtualDeviceConfigSpec createNicSpec(String netName, String nicName, boolean createVmxNetThree = false) throws Exception {
        VirtualDeviceConfigSpec nicSpec = new VirtualDeviceConfigSpec()
        nicSpec.setOperation(VirtualDeviceConfigSpecOperation.add)

        VirtualEthernetCard nic
        if(createVmxNetThree) {
            nic = new VirtualVmxnet3()
        } else {
            nic = new VirtualE1000()
        }
        VirtualEthernetCardNetworkBackingInfo nicBacking = new VirtualEthernetCardNetworkBackingInfo()
        nicBacking.setDeviceName(netName)

        Description info = new Description()
        info.setLabel(nicName)
        info.setSummary(netName)
        nic.setDeviceInfo(info)

        // type: "generated", "manual", "assigned" by VC
        nic.setAddressType("generated")
        nic.setBacking(nicBacking)
        nic.setKey(0)

        nicSpec.setDevice(nic)
        return nicSpec
    }

    static VirtualMachineConfigSpec getCommonConfigSpec(CDAVirtualMachine source_vm, MachineInfo machineInfo) {
        VirtualMachineConfigSpec configSpec = new VirtualMachineConfigSpec()
        configSpec.numCPUs = machineInfo.cpus
        configSpec.numCoresPerSocket = machineInfo.cpus
        configSpec.memoryMB = machineInfo.memory
        String hwVersion = source_vm.getConfig().version
        if(null != hwVersion) {
            int hwVer = Integer.parseInt(hwVersion.replace("vmx-", ""))
        }

        if(null == configSpec.tools) {
            configSpec.tools = new ToolsConfigInfo()
        }
        configSpec.tools.syncTimeWithHost = true

        return configSpec
    }

    static boolean addNicToMachine(Machine machineName, String nicType) {
        m_aasdk.Log.Info("OSLayer.addNicToMachine(): power off machine")
        if(!machineName.shutdown(true)) {
            m_aasdk.Log.Error("Failed to power off machine ${machineName.name}...")
            return false
        }
        sleep(5000)


        boolean isVMXNet = true
        if(!nicType.toLowerCase().contains("vmxnet")) {
            isVMXNet = false
        }

        // Add new NIC to the specified machine
        CDAVirtualMachine source_vm = machineName.getVmObject()
        MachineInfo source_mi = machineName.getMachineInfo()
        //VirtualMachine mObj = machineName.getVmObject()

        // Add new NIC
        m_aasdk.Log.Info("OSLayer.addNicToMachine(): Adding new NIC...")
        VirtualMachineConfigSpec configSpec = getCommonConfigSpec(source_vm, source_mi)
        VirtualMachineConfigSpec vmSpec = new VirtualMachineConfigSpec()
        VirtualDeviceConfigSpec nicSpec = createNicSpec(m_aasdk.getConfig().getNetworkName(source_mi.networks[0]).toString(), "New NIC", isVMXNet)
        VirtualDeviceConfigSpec[] configs = [nicSpec]
        vmSpec.setDeviceChange(configs)

        m_aasdk.Log.Info("OSLayer.addNicToMachine(): Running reconfigVM_Task...")
        Task task = source_vm.reconfigVM_Task(vmSpec)
        def result = task.waitForTask()

        m_aasdk.Log.Info(result.toString())

        // Power On machine
        if(!machineName.powerOn()) {
            m_aasdk.Log.Error("Failed to power on machine ${machineName.name}...")
            return false
        }

        if(machineName.getIPAddress(true) == null){
            m_aasdk.Log.Error("Failed to get ip address on machine ${machineName.name} after adding new nic...")
            return false
        }

        return true
    }

    static boolean revertToSnapshot(String snapshotName, ArrayList<Machine> machines = null, boolean powerOnAfterRevert = true, boolean updatePropsFile = false, boolean resetNetwork = false) {
        ArrayList<Thread> allThreads = new ArrayList<Thread>()
        ArrayList<String> errors = new ArrayList<String>()
        final Object messageLock = new Object()
        boolean ignoreBootOrder = true

        if(null == machines) {
            m_aasdk.Log.Error("Invalid request with zero machines selected")
            return false
        }
        if(snapshotName.toLowerCase().contains("postdeploy")) {
            ignoreBootOrder = false
        }

        m_aasdk.Log.StartTiming("revertToSnapshot")

        if(!StringUtils.isEmpty(snapshotName)) {
            machines.each {mach ->
                m_aasdk.Log.Info("Starting revertToSnapshot thread on ${mach.name}")
                Thread thread = Thread.start(mach.name, {
                    try {
                        if(!mach.revertToSnapshot(snapshotName)) {
                            synchronized(messageLock) {
                                String errMsg = "Failed to revert to snapshot ${snapshotName} on ${mach.name}..."
                                errors.add(errMsg)
                            }
                        }
                    } catch(Exception ex) {
                        synchronized(messageLock) {
                            String errMsg = "Exception trying to revert to snapshot ${snapshotName} on ${mach.name}: ${ex.message}"
                            errors.add(errMsg)
                        }
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                allThreads.add(thread)
            }
        }

        allThreads.each {
            it.join()
        }

        if(powerOnAfterRevert) {
            if(errors.size() == 0) {
                m_aasdk.Log.Info("Powering on VMs after revert")
                if(!powerOnVMs(machines, ignoreBootOrder, resetNetwork)) {
                    errors.add("Failed to powerOnVMs")
                }
            } else {
                // AUTOMATIOO-9526 - Skip PowerOn if a single VM cannot be reverted
                m_aasdk.Log.Error("Some machine could not be reverted. PowerOn will be skipped.")
            }
        }

        if(errors.size() > 0) {
            errors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        if(updatePropsFile && errors.size() == 0) {
            // Ensure we have the correct IP address
            updatePropertiesFile()
        }
        m_aasdk.Log.StopTiming("revertToSnapshot")

        return errors.size() == 0
    }

    static boolean deleteSnapshot(String snapshotName, ArrayList<Machine> machines, boolean deleteChildren = false) {
        ArrayList<Thread> allThreads = new ArrayList<Thread>()
        ArrayList<String> errors = new ArrayList<String>()
        final Object messageLock = new Object()

        if(null == machines) {
            m_aasdk.Log.Error("Invalid request with zero machines selected")
            return false
        }

        if(snapshotName != null && snapshotName != "") {
            machines.each {mach ->
                m_aasdk.Log.Info("Starting deleteSnapshot thread on ${mach.name}")
                Thread thread = Thread.start(mach.name, {
                    try {
                        if(!mach.deleteSnapshot(snapshotName, deleteChildren)) {
                            synchronized(messageLock) {
                                String errMsg = "Failed to delete snapshot ${snapshotName} on ${mach.name}..."
                                errors.add(errMsg)
                            }
                        }
                    } catch(Exception ex) {
                        synchronized(messageLock) {
                            String errMsg = "Exception trying to delete snapshot ${snapshotName} on ${mach.name}: ${ex.message}"
                            errors.add(errMsg)
                        }
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                allThreads.add(thread)
            }
            allThreads.each {
                it.join()
            }
        }

        if(errors.size() > 0) {
            errors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        return errors.size() == 0
    }

    static boolean deleteSnapshotChildren(String snapshotName, ArrayList<Machine> machines) {
        ArrayList<Thread> allThreads = new ArrayList<Thread>()
        ArrayList<String> errors = new ArrayList<String>()
        final Object messageLock = new Object()

        if(null == machines) {
            m_aasdk.Log.Error("Invalid request with zero machines selected")
            return false
        }

        if(!StringUtils.isEmpty(snapshotName)) {
            machines.each {mach ->
                m_aasdk.Log.Info("Starting deleteSnapshot thread on ${mach.name}")
                Thread thread = Thread.start(mach.name, {
                    try {
                        if(!mach.removeSnapshotChildren(snapshotName)) {
                            synchronized(messageLock) {
                                String errMsg = "Failed to delete children of snapshot ${snapshotName} on ${mach.name}..."
                                errors.add(errMsg)
                            }
                        }
                    } catch(Exception ex) {
                        synchronized(messageLock) {
                            String errMsg = "Exception trying to delete children of snapshot ${snapshotName} on ${mach.name}: ${ex.message}"
                            errors.add(errMsg)
                        }
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                allThreads.add(thread)
            }
            m_aasdk.Log.Info("Waiting on deleteSnapshot threads")
            allThreads.each {
                it.join()
            }
        }

        if(errors.size() > 0) {
            errors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        return errors.size() == 0
    }

    static ArrayList<Machine> getUnavailableClients(AppLayerItem appLayerItem) {
        int retries = 0
        ArrayList<Machine> allClients = getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        ArrayList<Machine> unavailableClients = allClients
        boolean exitLoop = false
        long startTime = System.currentTimeMillis()
        long currentTime = startTime
        // Wait time of 3 hours just for ENS FW, we've seen the FW policy get enforced after a couple hours. It is on the higher side but can be decreased through CDA default record with key "NRACheckTimeoutInMins".
        int nraCheckTimeoutInMins = m_aasdk.Config.getNRACheckTimeoutInMins()
        if(!appLayerItem.artifactId.contains("ENDP_FW")) {
            m_aasdk.Log.Debug("getUnavailableClients(): getNRACheckTimeoutInMins() returned ${nraCheckTimeoutInMins} mins, we are resetting it to 60 mins though for ${appLayerItem.artifactId}")
            if(nraCheckTimeoutInMins > 60) {
                nraCheckTimeoutInMins = 60 // Wait 1 hr for all other applayeritems if NRACheckTimeoutInMins was >60
            }
        }
        long waitTime = nraCheckTimeoutInMins * 60 * 1000
        m_aasdk.Log.Info("getUnavailableClients(): Checking to see if NRA is reachable on clients ${allClients} after deploying ${appLayerItem.artifactId} for ${appLayerItem.name} ${appLayerItem.version}, timeout set to ${nraCheckTimeoutInMins} mins.")

        while(currentTime - startTime < waitTime && !exitLoop) {
            unavailableClients = getUnavailableClients(unavailableClients)
            if(unavailableClients.size() == 0) {
                exitLoop = true
            } else {
                m_aasdk.Log.Debug("getUnavailableClients(): NRA is not reachable on ${unavailableClients.size()} clients - ${unavailableClients}. Sleeping 30 seconds before retry attempt ${retries+1}")
                Thread.sleep(30000)
            }
            // Post an update to Teams to the "NRA check on Clients" channel. This will eventually go away once this issue gets resolved by the PP teams.
            if(retries == 10 && unavailableClients.size() > 0 && m_aasdk.Config.postNRACheckFailuresToTeams()) {
                m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Can't reach NRA on ${unavailableClients} after deploying ${appLayerItem.artifactId} for ${appLayerItem.name} ${appLayerItem.version}. We're going to retry every 30 secs, and  timeout is set to ${nraCheckTimeoutInMins} mins.")
            }
            retries++
            currentTime = System.currentTimeMillis()
        }
        if(unavailableClients.size() > 0) {
            String message = "getUnavailableClients(): NRA is not reachable on clients ${unavailableClients} after deploying ${appLayerItem.artifactId} for ${appLayerItem.name} ${appLayerItem.version}. We retried ${retries} times and waited upto ${nraCheckTimeoutInMins} minutes!"
            m_aasdk.Log.Error(message)
            if(m_aasdk.Config.postNRACheckFailuresToTeams()) {
                m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, message)
            }
        } else {
            m_aasdk.Log.Info("getUnavailableClients(): NRA was reachable on all clients ${allClients} after deploying ${appLayerItem.artifactId} for ${appLayerItem.name} ${appLayerItem.version}.")
            if(retries > 10 && m_aasdk.Config.postNRACheckFailuresToTeams()) {
                m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "We recovered! NRA is finally reachable on all clients ${allClients} after deploying ${appLayerItem.artifactId} for ${appLayerItem.name} ${appLayerItem.version}. We waited 30 secs between retries and retried ${retries} times.")
            }
        }
        return unavailableClients
    }

    static ArrayList<Machine> getUnavailableClients(ArrayList<Machine> machines) {
        ArrayList<Thread> allThreads = new ArrayList<Thread>()
        ArrayList<Machine> unavailableClients = new ArrayList<Machine>()
        final Object messageLock = new Object()
        machines.each {mach ->
            m_aasdk.Log.Trace("getUnavailableClients: Starting thread for ${mach.name}")
            Thread thread = Thread.start(mach.name, {
                try {
                    if(!mach.isNraRunning()) {
                        synchronized(messageLock) {
                            m_aasdk.Log.Error("getUnavailableClients: Could not contact ${mach.name} via NRA")
                            unavailableClients.add(mach)
                        }
                    }
                } catch(Exception ex) {
                    synchronized(messageLock) {
                        m_aasdk.Log.Error("getUnavailableClients: Caught exception, could not contact ${mach.name} via NRA", ex)
                        unavailableClients.add(mach)
                    }
                } finally {
                    m_aasdk.Log.syncLog()
                }
            })
            allThreads.add(thread)
        }
        m_aasdk.Log.Debug("getUnavailableClients: Waiting on threads")
        allThreads.each {
            it.join()
        }
        return unavailableClients
    }


    static boolean powerOnVMs(ArrayList<Machine> machines, boolean ignoreBootOrder = false, boolean resetNetwork = false, boolean waitForNRA = true) {
        ArrayList<Thread> allThreads = new ArrayList<Thread>()
        ArrayList<String> errors = new ArrayList<String>()
        final Object messageLock = new Object()

        if(null == machines) {
            m_aasdk.Log.Error("Invalid request with zero machines selected")
            return false
        }

        machines.sort {it.bootOrder}

        HashMap<Integer, ArrayList<Machine>> groupedMachines = (HashMap)machines.groupBy {it.bootOrder}
        if(ignoreBootOrder) {
            m_aasdk.Log.Warn("powerOnVMs: bootOrder is being ignored!")
            groupedMachines = new HashMap<Integer, ArrayList<Machine>>()
            groupedMachines[1] = machines
        }
        groupedMachines.each { oneKey, machineGroup ->
            m_aasdk.Log.Info("Processing ${machineGroup.size()} machines in bootOrder group ${oneKey}")
            ((ArrayList<Machine>)machineGroup).each { mach ->
                m_aasdk.Log.Info("Starting powerOn thread for machine ${mach.name}")
                Thread thread = Thread.start(mach.name, {
                    boolean oneSuccess = false
                    int attempts = 1
                    try {
                        while(!oneSuccess && attempts <= 3) {
                            if (FEServerBase.isFEServerRole(mach.getRole())
                                    && FEServerBase.isRoleFullConfigurationDisabled(mach.getRole(), m_aasdk)) {
                                //FEServerBase derivatives may be provion-only via userparams.  If this is the case, vmtoolsd is not present and we can't do a tidy power up.
                                //This allows us to snapshot the provision-only state of a FEServerBase derivative after app layer is done.
                                m_aasdk.Log.Trace("powerOnVMs(): ${mach.getRole().getId()} ${mach.getName()} has no VMToolsD or NRA.  Will power on with different params")
                                oneSuccess = mach.powerOnAsync()
                            } else {
                                m_aasdk.Log.Info("powerOnVMs(): Powering on machine ${mach.name}")
                                if(mach.powerOnWithReset() && !mach.role.toString().equalsIgnoreCase("SWG")) {
                                    m_aasdk.Log.Info("powerOnVMs(): Machine successfully powered on")
                                    if(resetNetwork) {
                                        mach.restartNIC()
                                    }
                                    if(waitForNRA){
                                        if(mach.waitForNra()){
                                            m_aasdk.Log.Warn("powerOnVMs(): NRA is available after power on")
                                            oneSuccess = true
                                        } else {
                                            m_aasdk.Log.Warn("powerOnVMs(): NRA was not available")
                                        }
                                    } else {
                                        oneSuccess = true
                                    }
                                } else {
                                    m_aasdk.Log.Warn("powerOnVMs(): Machine was not powered on")
                                    if(mach.role.toString().equalsIgnoreCase("SWG")) {
                                        m_aasdk.Log.Info("get rid of swg iso from datastore as well right here")
                                        VSphere vProv = mach.getProvision() as VSphere
                                        if(!vProv.getVCenterInstance().removeDirectoryFromDatastore("${mach.getName()}-iso", mach.getDatastoreName())) {
                                            m_aasdk.Log.Error(("Was unable to remove the ISO container directory"))
                                            //but dont halt or fail the flow because of this, this is not a disaster
                                        }
                                    }
                                }
                            }
                            attempts++
                        }
                        if(!oneSuccess && !mach.role.toString().equalsIgnoreCase("SWG") && !mach.role.toString().equalsIgnoreCase("EDRSERVER")) {
                            synchronized(messageLock) {
                                String errMsg = "powerOnVMs(): Failed to powerOn machine ${mach.name}..."
                                m_aasdk.Log.Error(errMsg)
                                errors.add(errMsg)
                            }
                        }
                    } catch (Exception ex) {
                        synchronized(messageLock) {
                            String errMsg = "powerOnVMs(): Exception thrown in powerOnVMs() on machine ${mach.name}..."
                            m_aasdk.Log.Error(errMsg)
                            errors.add(ex.message)
                        }
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                allThreads.add(thread)
            }
            allThreads.each {
                it.join()
            }
        }

        if(errors.size() > 0) {
            m_aasdk.Log.Error("Failed to powerOn at least one machine")
            errors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        return errors.size() == 0
    }

    static boolean powerOffVMs(ArrayList<Machine> machines, boolean ignoreBootOrder = false, boolean forcePoweroff = false) {
        ArrayList<Thread> allThreads = new ArrayList<Thread>()
        ArrayList<String> errors = new ArrayList<String>()
        final Object messageLock = new Object()

        if(null == machines) {
            m_aasdk.Log.Error("Invalid request with zero machines selected")
            return false
        }

        machines.sort {it.bootOrder}
        machines = machines.reverse()

        HashMap<Integer, ArrayList<Machine>> groupedMachines = (HashMap)machines.groupBy {it.bootOrder}
        if(ignoreBootOrder) {
            m_aasdk.Log.Warn("powerOffVMs: bootOrder is being ignored!")
            groupedMachines = new HashMap<Integer, ArrayList<Machine>>()
            groupedMachines[1] = machines
        }
        groupedMachines.each { oneKey, machineGroup ->
            m_aasdk.Log.Info("Processing ${machineGroup.size()} machines in bootOrder group ${oneKey}")
            ((ArrayList<Machine>)machineGroup).each { mach ->
                m_aasdk.Log.Info("Starting powerOff thread for machine ${mach.name}")
                Thread thread = Thread.start(mach.name, {
                    try {
                        if(!mach.shutdown(forcePoweroff)) {
                            synchronized(messageLock) {
                                String errMsg = "Failed to powerOff machine ${mach.name}..."
                                errors.add(errMsg)
                            }
                        }
                    } catch(Exception ex) {
                        throw ex
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                allThreads.add(thread)
            }
            allThreads.each {
                it.join()
            }
        }

        if(errors.size() > 0) {
            errors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        return errors.size() == 0
    }

    // /Reworked

    // TO DO

    static ArrayList<String> getUniqueMachineSnapshots(ArrayList<Machine> theMachines) {
        ArrayList<String> snapshots = new ArrayList<>()
        theMachines.each {
            snapshots.addAll(getSnapshots(it))
        }
        snapshots = snapshots.unique()
        return snapshots
    }

    static ArrayList<String> getPodSnapshots() {
        ArrayList<SnapshotData> snapshots = getSnapshotsData()
        ArrayList<String> podSnaps = new ArrayList<>()
        ArrayList<Machine> machines = getMachines()

        snapshots.each {snap ->
            if(snap.machineslist.size() == machines.size()) {
                podSnaps.add(snap.snapshotName)
            }
        }

        return podSnaps
    }

    static ArrayList<SnapshotData> getSnapshotsData() {
        ArrayList<SnapshotData> snapshots = new ArrayList<>()
        ArrayList<Machine> machines = getMachines()
        machines.each { machine ->
            if (VSphere.class == machine.getProvision().getClass()) {
                ArrayList<VirtualMachineSnapshotTree> temp = getSnapshotswithData(machine)
                for(VirtualMachineSnapshotTree snap : temp) {
                    boolean snapexists = false
                    for(SnapshotData snapdata : snapshots) {
                        if(snapdata.snapshotName == snap.name) {
                            snapdata.machineslist.add(machine.name)
                            snapexists = true
                        }
                    }
                    if(!snapexists) {
                        ArrayList<String> tempmachine = new ArrayList<>()
                        tempmachine.add(machine.name)
                        snapshots.add(new SnapshotData(snap.name, snap.createTime.getTime().toString(), tempmachine))
                    }
                }
            } else if(AWS.class == machine.getProvision().getClass()) {
                AWS awsProv = machine.getProvision() as AWS
                ArrayList<Snapshot> snapshotsForMachine = awsProv.getAllSnapshots()
                if(snapshotsForMachine != null){
                    snapshotsForMachine.each { snap ->
                        boolean snapexists = false
                        String snapshotName = snap.tags().find { it.key() == 'PDS_Name' }?.value()
                        for(SnapshotData snapdata : snapshots) {
                            if(snapdata.snapshotName == snapshotName) {
                                snapdata.machineslist.add(machine.name)
                                snapexists = true
                            }
                        }
                        if(!snapexists) {
                            ArrayList<String> tempmachine = new ArrayList<>()
                            tempmachine.add(machine.name)
                            snapshots.add(new SnapshotData(snapshotName, snap.startTime().toString(), tempmachine))
                        }
                    }
                }
            }
        }
        return snapshots
    }

    static ArrayList<SnapshotData> getVMSnapshotsData() {
        ArrayList<SnapshotData> allSnapshots = getSnapshotsData()
        ArrayList<SnapshotData> vmSnapshots = new ArrayList<>()

        allSnapshots.each {snap ->
            if(snap.snapshotName.startsWith("VM_")) {
                vmSnapshots.add(snap)
            }
        }
        return vmSnapshots
    }

    private static getSnapshotswithData(Machine machine) {
        return machine.getRawSnapshots()
    }

    private static getSnapshots(Machine machine) {
        return machine.getAllSnapshots()
    }

    // /TO DO


    static restartNetwork(ArrayList<Machine> theMachines = null, boolean includeController = false) {
        if(null == theMachines) {
            theMachines = getMachines(includeController)
        }

        theMachines.each {
            if(!it.restartNIC()) {
                m_aasdk.Log.Warn("Error while disconnecting NIC for machine: ${it.getName()}")
            }
        }

    }

    // Use powerOnVMs() which enforces boot order
    @Deprecated
    static powerOnVMsAsyncThreaded(ArrayList<Machine> theMachines = null, boolean includeController = false) {
        if (null == theMachines) {
            theMachines = getMachines(includeController)
        }
        m_aasdk.Log.StartTiming("powerOnVMsAsyncThreaded")
        ArrayList<Thread> myThreads = new ArrayList<Thread>()

        ArrayList<String> myErrors = new ArrayList<String>()
        final Object messageLock = new Object()

        m_aasdk.Log.Info("Starting powerOnAsync threads for machines: ${theMachines.collect {it.getName()}}")
        theMachines.each {mach ->
            Thread oneThread = Thread.start(mach.getName(), {
                try {
                    if(!mach.isMachineRunning()) {
                        mach.powerOnAsync()
                        Thread.sleep(100)
                    }
                    if(!mach.waitForNra()) {
                        synchronized(messageLock) {
                            String errMsg = "${mach.getName()} failed to waitForNra()..."
                            //m_aasdk.Log.Trace("Adding error: ${errMsg}")
                            myErrors.add(errMsg)
                        }
                    }
                    Thread.sleep(1000)
                } catch(Exception ex) {
                    throw ex
                } finally {
                    m_aasdk.Log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }

        myThreads.each {
            it.join()
        }

        if(myErrors.size() > 0) {
            myErrors.each {
                m_aasdk.Log.Warn(it)
            }
        }

        m_aasdk.Log.StopTiming("powerOnVMsAsyncThreaded")
        return myErrors.size() == 0
    }

    static boolean rebootMachines(ArrayList<Machine> theMachines, int betweenMachineSleepSec = 2, int finalSleepSec = 15) {
        boolean overallResult = true

        if(theMachines.size() > 0) {
            m_aasdk.Log.Info("Rebooting the following machines (if they're running) ${theMachines.collect {it.getName().toString()}}")
            theMachines.each {
                if(it.isMachineRunning()) {
                    m_aasdk.Log.Info("Rebooting machine '${it.getName()}'")
                    overallResult &= it.reboot()
                    m_aasdk.Log.Info("Sleeping ${betweenMachineSleepSec} seconds...")
                    Thread.sleep(Constants.secondsToMilliseonds(betweenMachineSleepSec))
                }
            }

            m_aasdk.Log.Info("Sleeping ${finalSleepSec} seconds so each machine can finish rebooting...")
            Thread.sleep(Constants.secondsToMilliseonds(finalSleepSec))
        } else {
            m_aasdk.Log.Info("Was supposed to reboot machines, but the list was empty.")
        }

        return overallResult
    }

    static boolean powerOnMachinesAsync(ArrayList<Machine> theMachines, boolean waitForNRA = true) {
        boolean overallResult = true
        theMachines.each {
            if(!it.isMachineRunning()) {
                overallResult &= it.powerOnAsync()
                Thread.sleep(100)
            }
        }
        if(!overallResult) {
            m_aasdk.Log.Error("Some issue with powerOnAsync()")
            return overallResult
        }

        theMachines.each {
            if(waitForNRA) {
                overallResult &= it.waitForNra()
            }
        }
        Thread.sleep(1000)

        return overallResult
    }

    static boolean podStart(ArrayList<Machine> theMachines = getMachines()) {
        Integer nMax = 0
        Integer nMin = 1000
        Boolean bReturn = true

        Map<Integer, ArrayList<Machine>> machineBootMap = [:]
        theMachines.each {
            int grp = it.getBootOrder()
            if(!machineBootMap.containsKey(grp)) {
                machineBootMap[grp] = new ArrayList<Machine>()
            }

            machineBootMap[grp].add(it)
            nMax = Math.max(nMax, grp)
            nMin = Math.min(nMin, grp)
        }

        // Start machines with same boot order asynchronous
        Integer waitMaxCount = 60
        Integer waitTime = 5
        for(int i = nMin; i <= nMax; i++) {
            if(!machineBootMap.containsKey(i)) {
                continue
            }

            machineBootMap[i].each {
                m_aasdk.Log.Info("Starting Host: ${it.name}")
                it.powerOnAsync()
            }

            Integer waitCount = 0
            boolean bRunning = false
            while(!bRunning && waitCount < waitMaxCount) {
                if(0 == waitCount % 12) {
                    m_aasdk.Log.Info("Waiting for hosts to start...")
                }
                waitCount++
                for(Machine m in machineBootMap[i]) {
                    bRunning = m.isMachineRunning()
                    if(!bRunning) {
                        break
                    }
                }

                if(!bRunning) {
                    Thread.sleep(waitTime * 1000)
                }
            }

            bReturn = bReturn ? waitCount < waitMaxCount : false

            machineBootMap[i].each {
                if(!(it.isMachineRunning())) {
                    m_aasdk.Log.Error("${it.name} did not start")
                }

            }
        }

        // Update machine IP addresses after VMs have started up.
        updatePropertiesFile()

        return bReturn
    }

    static boolean podStop(ArrayList<Machine> theMachines = getMachines()) {
        Integer nMax = 0
        Integer nMin = 1000
        Boolean bReturn = true

        Map<Integer, ArrayList<Machine>> machineBootMap = [:]
        theMachines.each {
            int grp = it.getBootOrder()
            if(!machineBootMap.containsKey(grp)) {
                machineBootMap[grp] = new ArrayList<Machine>()
            }

            machineBootMap[grp].add(it)
            nMax = Math.max(nMax, grp)
            nMin = Math.min(nMin, grp)
        }

        // Shut down machines with same boot order asynchronous
        Integer waitMaxCount = 60
        Integer waitTime = 5
        for(int i = nMax; nMin <= i; i--) {
            if(!machineBootMap.containsKey(i)) {
                continue
            }

            machineBootMap[i].each {
                m_aasdk.Log.Info("Shutting down Host: ${it.name}")
                it.shutdownAsync()
            }

            Integer waitCount = 0
            boolean bRunning = true
            while(bRunning && waitCount < waitMaxCount) {
                if(0 == waitCount % 12) {
                    m_aasdk.Log.Info("Waiting for hosts to shut down...")
                }
                waitCount++

                for(Machine m in machineBootMap[i]) {
                    bRunning = m.isMachineRunning()
                    if(bRunning) {
                        break
                    }
                }

                if(bRunning) {
                    Thread.sleep(waitTime * 1000)
                }
            }

            bReturn = bReturn ? waitCount < waitMaxCount : false
            machineBootMap[i].each {
                if(it.isMachineRunning()) {
                    m_aasdk.Log.Error("${it.name} did not shut down")
                }
            }
        }

        return bReturn
    }

    static boolean addMachines(ArrayList<Machine> machines, boolean persistToJqm = false) {
        if(!m_aasdk.Config.addMachines(machines)) {
            return false
        }

        updatePropertiesFile(machines)

        if(persistToJqm) {
            if(!m_aasdk.Helper.postUpdatedPbjToJqm(m_aasdk)) {
                m_aasdk.Log.Error("Machines added but Failed to post updated PBJ to JQM. Machine information will not be consistent accross CDA Services.")
                return false
            } else {
                m_aasdk.Log.Info("Machines Added to PBJ and updated to JQM.")
            }
        }

        return true
    }

    static enrichMachinesFromTerraform(ArrayList<Machine> machines) {
        m_aasdk.Config.enrichMachinesFromTerraform(machines)
        updatePropertiesFile(machines)
    }

    // Should we automatically re-write the EPO xml files?
    static void updatePropertiesFile(ArrayList<Machine> machinesToUpdate = null, String newDomain = null) {
        if(null == machinesToUpdate) {
            machinesToUpdate = getMachines(true)
        }
        m_aasdk.Log.Info("Updating properties file...")
        HashMap<String, Tuple> ip_addresses = new HashMap<String, Tuple>()
        machinesToUpdate.each {
            String morId = it.getVmMorId(true)
            String ipToWrite = it.getIPAddress(true)
            String imageVersion = it.getCustomAttribute("imageVersion")
            if(!StringUtils.isEmpty(ipToWrite) && m_aasdk.Config.isValidIpv4Address(ipToWrite)) {
                it.machineInfo.ipAddress = ipToWrite
            }
            if(!StringUtils.isEmpty(newDomain)) {
                it.machineInfo.domain = newDomain
            }
            if(!StringUtils.isEmpty(morId)) {
                it.machineInfo.morId = morId
            }
            if(!StringUtils.isEmpty(imageVersion)) {
                it.machineInfo.imageVersion = imageVersion
            }
            ip_addresses[it.originalName.toLowerCase()] = new Tuple(ipToWrite, newDomain, morId, it.machineInfo.name, imageVersion, it.machineInfo.networkAdapters, it.machineInfo.networks, it.machineInfo.vCenterId, it.machineInfo.gcpZone)
            it.resetFilesInterface()
        }

        m_aasdk.Config.writeJSONWithIPs(ip_addresses)
        reloadMachines()
    }

    static validateMachineHostnameAndIp() {
        // AUTOMATIOO-7928 Only validate hostnames of machines that actually exist.  With MVISION_EPO_AWS PODs, the EPO machine has VMWeight of 0
        ArrayList<Machine> targetMachines = getMachines(true).findAll {it.getMachineInfo().VMWeight != 0}
        ArrayList<Machine> needsUpdated = new ArrayList<Machine>()
        targetMachines.each {oneMach ->
            if(!oneMach.doesHostnameMatchIpAddress()) {
                m_aasdk.Log.Trace("Hostname for ${oneMach.getName()} did not match. Requery for a new IP")
                needsUpdated.add(oneMach)
            }
        }
        updatePropertiesFile(needsUpdated)
    }

    static boolean writeToHostsFile(Machine epoMachine, ArrayList<Machine> machinesToUpdate) {
        if(epoMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
            final Object myLock = new Object()
            try {
                String orgHostsFile = "C:\\windows\\system32\\drivers\\etc\\hosts.orig"
                String etcHostsFile = "C:\\windows\\system32\\drivers\\etc\\hosts"
                String localHosts = "C:\\Automation\\hosts\\${epoMachine.getName()}"
                String ipEntries = "C:\\Automation\\hosts\\AppServerIPEntries.txt"
                boolean writeToHostsFile = false
                // Backup the original hosts file, we'll use that for subsequent writes to the hosts file
                synchronized(myLock) {
                    if(epoMachine.fileExists(etcHostsFile) && !epoMachine.fileExists(orgHostsFile)) {
                        m_aasdk.Log.Trace("writeToHostsFile(): Copying ${etcHostsFile.toString()} to ${orgHostsFile} on ${epoMachine.getName()}")
                        epoMachine.execute("copy ${etcHostsFile} ${orgHostsFile} /v /y", 600, true)
                    } else {
                        m_aasdk.Log.Trace("writeToHostsFile(): Orig host file ${orgHostsFile} already exists on ${epoMachine.getName()}")
                    }
                    Map<String, String> currentFqdnAndIpEntries = Helper.convertContentInFileToMap(ipEntries)
                    machinesToUpdate.each {machine ->
                        if(currentFqdnAndIpEntries.containsKey(machine.getFqdn()) && currentFqdnAndIpEntries.get(machine.getFqdn()).equals(machine.getIPAddress())) {
                            m_aasdk.Log.Trace("${machine.getFqdn()}'s IP has not changed from ${machine.getIPAddress()}.")
                        } else {
                            m_aasdk.Log.Trace("writeToHostsFile(): Adding/updating key ${machine.getFqdn()} with IP ${machine.getIPAddress()}.")
                            currentFqdnAndIpEntries.put(machine.getFqdn(), machine.getIPAddress())
                            writeToHostsFile = true
                        }

                        if (Config.isRunningInDirtyLab()) {
                            //In dirtylab, we have a domain controller with a local domain.
                            // The original domain is necessary to allow consistent re-connection of appliances with epo
                            String ctrlDomain = getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].getDomain()
                            if (!machine.getDomain().equalsIgnoreCase(ctrlDomain)) {  //This indicates we are on a local domain
                                String fqdn = "${machine.getName()}.${ctrlDomain}"  //make an fqdn for the original (non local) domain and write it to the hosts file cache
                                if(currentFqdnAndIpEntries.containsKey(fqdn) && currentFqdnAndIpEntries.get(fqdn).equals(machine.getIPAddress())) {
                                    m_aasdk.Log.Trace("${fqdn}'s IP has not changed from ${machine.getIPAddress()}.")
                                } else {
                                    m_aasdk.Log.Trace("writeToHostsFile(): Adding/updating key ${fqdn} with IP ${machine.getIPAddress()}.")
                                    currentFqdnAndIpEntries.put(fqdn, machine.getIPAddress())
                                    writeToHostsFile = true
                                }
                            }
                        }

                    }
                    if(writeToHostsFile) {
                        // Read contents of the hosts.orig file, append the ipAddress and fqdn of the machines passed in and write to the hosts file
                        boolean downloadRes = epoMachine.downloadFile(orgHostsFile, localHosts)
                        m_aasdk.Log.Trace("writeToHostsFile(): Writing back to ${etcHostsFile} and ${ipEntries}")
                        if(downloadRes) {
                            File localHostsFile = new File(localHosts)
                            String content = localHostsFile.getText()
                            File localIPEntries = new File(ipEntries)
                            String fqdnAndIp = ""
                            currentFqdnAndIpEntries.each {key, value ->
                                //Append hosts file with "ip fqdn" for all appservers
                                content += "${value} ${key}\n"
                                fqdnAndIp += "${key}:${value}\n"
                            }
                            localHostsFile.setText(content)
                            localIPEntries.setText(fqdnAndIp)
                            boolean uploadRes = epoMachine.uploadFile(localHosts, etcHostsFile)
                            if(uploadRes) {
                                m_aasdk.Log.Trace("writeToHostsFile(): Successfully appended ${etcHostsFile} on ${epoMachine.getName()} with appserver ip's ${currentFqdnAndIpEntries}")
                            } else {
                                m_aasdk.Log.Warn("writeToHostsFile(): Failed to upload file from ${localHosts} to ${etcHostsFile} on the ${epoMachine.getName()}")
                                return false
                            }
                        } else {
                            m_aasdk.Log.Warn("writeToHostsFile(): Failed to download file from ${orgHostsFile} on the ${epoMachine.getName()} to ${localHosts}")
                            return false
                        }
                    }
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("writeToHostsFile(): Caught exception", ex)
                return false
            } finally {
                myLock.finalize()
            }
        } else if(epoMachine.getOSType() == Constants.OSTYPE.LINUX) {
            //Needs to be implemented
            m_aasdk.Log.Trace("writeToHostsFile() needs to be implemented for a Linux based ePO machine")
            return false
        } else if(epoMachine.getOSType() == Constants.OSTYPE.MAC) {
            //Needs to be implemented
            m_aasdk.Log.Trace("writeToHostsFile() needs to be implemented for a Mac based ePO machine")
            return false
        }
        return true
    }

    static resetIpAddressesInJson(ArrayList<Machine> machinesToUpdate) {
        m_aasdk.Log.Info("Resetting IP addresses in properties file...")
        HashMap<String, Tuple> ip_addresses = new HashMap<String, Tuple>()
        machinesToUpdate.each { oneMach ->
            m_machines.find { it.originalName == oneMach.originalName}.each {
                if(oneMach.provision instanceof GCP) {
                    //No-op
                } else {
                    it.setIPAddress(null)
                    ip_addresses[oneMach.originalName.toLowerCase()] = null
                }
            }
            oneMach.resetFilesInterface()
        }

        m_aasdk.Config.writeJSONWithIPs(ip_addresses) //TODO: This doesn't work, network adapters not getting overwritten
        reloadMachines()
    }

    static boolean downloadNRA() {
        boolean allDownloaded = true
        ArrayList<AppLayerItem> nraItem = m_aasdk.Config.getAppLayerItemsByName("NativeRestAgent")

        nraItem.each {ali ->
            AppLayerItemDownloader appLayerItemDownloader = new AppLayerItemDownloader(m_aasdk, ali)
            if(null == appLayerItemDownloader.downloadFromCache(3)) {
                allDownloaded &= false
            }
        }
        return allDownloaded
    }

    static boolean deployNRA(Machine targetMachine) {
        ArrayList<Machine> asdf = new ArrayList<Machine>()
        asdf.add(targetMachine)
        return deployNRA(asdf)
    }

    static boolean deployNRA(ArrayList<Machine> targetMachines) {
        ArrayList<String> failedHostNames = new ArrayList<String>()
        targetMachines.each {
            if(!it.deployNRA()) {
                failedHostNames.add(it.name)
            }
        }

        failedHostNames.each {
            m_aasdk.Log.Error("Failed to deploy NRA to: ${it}")
        }

        return failedHostNames.isEmpty()
    }

    static boolean setupNraFiles() {
        m_aasdk.Log.Info("Setting up files for NRA")

        ArrayList<AppLayerItem> nraItem = m_aasdk.Config.getAppLayerItemsByName("NativeRestAgent")
        if(nraItem.size() == 0) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERLOCATE, "Could not find NativeRestAgent. This is required.")
        }
        AppLayerItemDownloader appLayerItemDownloader = new AppLayerItemDownloader(m_aasdk, nraItem.get(0))
        String sourceDirectory = appLayerItemDownloader.downloadFromCache(3)
        while(!new File(sourceDirectory).getName().endsWith("_zip")) {
            sourceDirectory = new File(sourceDirectory).getParent()
        }

        boolean hasMac = !getMachines(true).findAll {it.OSType == Constants.OSTYPE.MAC}.isEmpty()
        boolean hasLinux = !getMachines(true).findAll {it.OSType == Constants.OSTYPE.LINUX}.isEmpty()

        if(hasMac || hasLinux) {
            String firewallScriptPath = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "scripts", "DomainJoin", "setup-cda-firewall.sh")
            // Ensure the file we upload has proper newline characters in it...
            if(!m_aasdk.Config.searchAndReplaceSafe(firewallScriptPath, "\\r\\n|\\r|\\n", '\n')) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "We were unable to fix newline characters on setup-cda-firewall.sh. This might be bad.")
            }
        }

        if(hasLinux) {
            String fileName = "NRA.sh"
            if(!m_aasdk.Config.searchAndReplaceSafe(m_aasdk.Helper.joinPaths(sourceDirectory, "centos6", fileName), "syslog", "journal+console")) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "searchAndReplace", fileName)
            }
            if(!m_aasdk.Config.searchAndReplaceSafe(m_aasdk.Helper.joinPaths(sourceDirectory, "centos6", fileName), "9092", m_aasdk.Config.getNRAPort())) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "searchAndReplace", fileName)
            }

            fileName = "NRA.service"
            if(!m_aasdk.Config.searchAndReplaceSafe(m_aasdk.Helper.joinPaths(sourceDirectory, "centos7", fileName), "syslog", "journal+console")) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "searchAndReplace", fileName)
            }
            if(!m_aasdk.Config.searchAndReplaceSafe(m_aasdk.Helper.joinPaths(sourceDirectory, "centos7", fileName), "9092", m_aasdk.Config.getNRAPort())) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "searchAndReplace", fileName)
            }
        }

        if(hasMac) {
            String plistFileName = "com.mcafee.mis.nra.plist"
            if(!m_aasdk.Config.searchAndReplaceSafe(m_aasdk.Helper.joinPaths(sourceDirectory, "macos", plistFileName), "9092", m_aasdk.Config.getNRAPort())) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "searchAndReplace", plistFileName)
            }
        }
        return true
    }

    static boolean callCDARenameComp(Machine theMach) {
        boolean isOrbitNode = m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE
        if(!isOrbitNode && !theMach.getName().toUpperCase().startsWith(m_aasdk.Config.getPodNumber().toUpperCase())) {
            m_aasdk.Log.Error("${theMach.getName()} does not start with pod number ${m_aasdk.Config.getPodNumber()}")
        }

        ArrayList<String> failedHostNames = new ArrayList<String>()

        if(Constants.OSTYPE.WINDOWS == theMach.getOSType()) {
            int retries = 0
            int rebootNum = 0
            boolean successfulRename = false

            while(!successfulRename && retries < 3) {
                if(!theMach.doesHostnameMatchIpAddress(false)) {
                    m_aasdk.Log.Info("Oslanguage set for this VM inside callCDARenameComp():${theMach.machineInfo.osLanguage}")
                    String adminUser = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(theMach.machineInfo.osLanguage, "ADMINISTRATOR")
                    m_aasdk.Log.Info("CDA-RenameComp attempt: ${retries}")
                    String renameCompCmd
                    if(theMach.getOSLanguage() == Constants.OSLANGUAGE.RUSSIAN){
                        renameCompCmd = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.localizedPath(theMach.getNpsAutoDir(), "CDA-RenameComp.ps1")} -computerName ${theMach.getName()}"
                    }else{
                        renameCompCmd = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.localizedPath(theMach.getNpsAutoDir(), "CDA-RenameComp.ps1")} -computerName ${theMach.getName()} -userName ${adminUser}"
                    }

                    AResult waitResult = theMach.execute(renameCompCmd, 90, true)

                    m_aasdk.Log.Trace("waitResult: ${waitResult}")
                    if(waitResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Error("VM ${theMach.getName()} never renamed itself")
                        successfulRename &= false
                    } else {
                        m_aasdk.Log.Info("Waiting 60 seconds for VM ${theMach.getName()} to reboot and come back...")
                        rebootNum++
                        m_aasdk.Log.Info("Reboot number: ${rebootNum}")
                        // Wait 10 minutes for NRA to come back after a reboot.
                        if(theMach.rebootAndWaitForNra(600, true, 45)) {
                            m_aasdk.Log.Info("VM ${theMach.getName()} came back, or NRA is running... either way we don't care.")
                            if(!theMach.doesHostnameMatchIpAddress(false)) {
                                m_aasdk.Log.Error("VM ${theMach.getName()} was never renamed")
                                successfulRename &= false
                            } else {
                                m_aasdk.Log.Trace("VM ${theMach.getName()} was renamed")
                                successfulRename = true
                            }
                        } else {
                            m_aasdk.Log.Error("VM ${theMach.getName()} did not come back after reboot...")
                            successfulRename &= false
                        }
                    }
                } else {
                    m_aasdk.Log.Info("VM ${theMach.getName()} is already named correctly. Most excellent!")
                    m_aasdk.Log.Debug("We still need to reboot it, though...")
                    successfulRename = theMach.rebootAndWaitForNra(600, true, 45)
                }
                retries++
            }

            if(!successfulRename) {
                m_aasdk.Log.Error("Failed to execute CDA-RenameComp.ps1 on: ${theMach.getName()}")
                failedHostNames.add(theMach.name)
            }
        } else if (Constants.OSTYPE.MAC == theMach.getOSType()) {
            Credential domainCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN, theMach.getDomain())
            //Credential macCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC)
            String desiredHostname = theMach.getName().toUpperCase()
            //String fqdn = theMach.getFqdn().toUpperCase()

            ArrayList<String> macCommands = new ArrayList<String>()

            // A lot of this needs to be in the provisioning piece, not postProvision
            macCommands.add("whoami")

            // Sync the time so we can join the domain later...
            if(theMach.machineInfo.os_version in [Constants.OSVERSION.MAC,
                                                  Constants.OSVERSION.MAC108,
                                                  Constants.OSVERSION.MAC109,
                                                  Constants.OSVERSION.MAC1010,
                                                  Constants.OSVERSION.MAC1011,
                                                  Constants.OSVERSION.MAC1012,
                                                  Constants.OSVERSION.MAC1013]) {
                macCommands.add("ntpdate -u ${m_aasdk.Config.getTimeServer()}")
            } else {
                macCommands.add("sntp -sS ${m_aasdk.Config.getTimeServer()}")
            }

            // Set the hostname(s)
            macCommands.add("scutil --set LocalHostName ${desiredHostname}")
            macCommands.add("scutil --set ComputerName ${desiredHostname}")
            macCommands.add("scutil --set HostName ${desiredHostname}")

            // Set the NetBIOS name
            macCommands.add("defaults write /Library/Preferences/SystemConfiguration/com.apple.smb.server NetBIOSName ${desiredHostname}")

            // Remove the machine from any pre-existing domain
            macCommands.add("dsconfigad -u ${domainCreds.getRootUsername()} -p ${domainCreds.getRootPassword()} -remove -force")

            macCommands.add("dsconfigad -leave -force")

            // Disable the screensaver
            macCommands.add("defaults -currentHost write com.apple.screensaver idleTime 0")

            // Disable the screensaver on the Login Window
            macCommands.add("defaults -currentHost write com.apple.screensaver loginWindowIdleTime 0")

            // Allow network logins
            /*
            macCommands.add("dscl . create /Groups/com.apple.loginwindow.netaccounts")
            macCommands.add("dscl . create /Groups/com.apple.access_loginwindow")
            macCommands.add("dseditgroup -o edit -n /Local/Default -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a ${domainCreds.getUsername()} -t user com.apple.loginwindow.netaccounts")
            macCommands.add("dseditgroup -o edit -n /Local/Default -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a com.apple.loginwindow.netaccounts -t group com.apple.access_loginwindow")

            // Allow domain user to administer the Mac
            macCommands.add("dsconfigad -groups \"${domainCreds.getDomain()}\\${domainCreds.getUsername()}\" -u ${domainCreds.getRootUsername()} -p ${domainCreds.getRootPassword()}")
             */

            // Prevent background downloads from the Apple Store
            macCommands.add("defaults write /Library/Preferences/com.apple.SoftwareUpdate AutomaticDownload -boolean FALSE")

            // https://derflounder.wordpress.com/2018/04/04/suppressing-the-data-privacy-pop-up-window-on-macos-high-sierra/
            // https://github.com/rtrouton/rtrouton_scripts/blob/master/rtrouton_scripts/disable_apple_icloud_data_privacy_diagnostic_touch_id_siri_activation_lock_and_screentime_pop_ups/disable_apple_icloud_data_privacy_diagnostic_touch_id_siri_activation_lock_and_screentime_pop_ups.sh

            macCommands.each { cmd ->
                m_aasdk.Log.Info("Executing: ${cmd}")
                AResult res = theMach.execute(cmd, 30, false, 3)
                m_aasdk.Log.Trace("Res: ${res}")
            }
        }

        failedHostNames.each {
            m_aasdk.Log.Error("Failed to execute CDA-RenameComp.ps1 on: ${theMach}")
        }

        return failedHostNames.isEmpty()
    }

    private static ArrayList<String> getMacProvisionCommands(Machine theMach, Credential domainCreds) {
        String desiredHostname = theMach.getName().toUpperCase()

        m_aasdk.Log.Info("We will join VM ${theMach.getName()} to the ${domainCreds.getDomain()} domain and enable domain logins!")

        ArrayList<String> macCommands = new ArrayList<String>()

        // A lot of this needs to be in the provisioning piece, not postProvision
        macCommands.add("whoami")

        // Set the hostname(s)
        macCommands.add("scutil --set LocalHostName ${desiredHostname}")
        macCommands.add("scutil --set ComputerName ${desiredHostname}")
        macCommands.add("scutil --set HostName ${desiredHostname}")

        // Sync the time so we can join the domain later...
        if(theMach.machineInfo.os_version in [Constants.OSVERSION.MAC,
                                              Constants.OSVERSION.MAC108,
                                              Constants.OSVERSION.MAC109,
                                              Constants.OSVERSION.MAC1010,
                                              Constants.OSVERSION.MAC1011,
                                              Constants.OSVERSION.MAC1012,
                                              Constants.OSVERSION.MAC1013]) {
            macCommands.add("ntpdate -u ${m_aasdk.Config.getTimeServer()}")
        } else {
            macCommands.add("sntp -sS ${m_aasdk.Config.getTimeServer()}")
        }

        // Remove the machine from any pre-existing domain
        macCommands.add("dsconfigad -u ${domainCreds.getRootUsername()} -p ${domainCreds.getRootPassword()} -remove -force")

        macCommands.add("dsconfigad -leave -force")

        String ouPath = 'OU=Clones,DC=' + domainCreds.getDomain().tokenize('.').join(',DC=')
        macCommands.add("dsconfigad -a ${desiredHostname} -d ${domainCreds.getDomain()} -u ${domainCreds.getRootUsername()}@${domainCreds.getDomain()} -p ${domainCreds.getRootPassword()} -localhome enable -force -ou ${ouPath}")
        // Add machine to domain
        //macCommands.add("dsconfigad -a ${desiredHostname} -d ${domainCreds.getDomain()} -u ${domainCreds.getRootUsername()}@${domainCreds.getDomain()} -p ${domainCreds.getRootPassword()} -localhome enable -force")

        // Enable network logins
        macCommands.add("dsconfigad -mobile enable")

        // Disable some confirmation dialog
        macCommands.add("dsconfigad -mobileconfirm disable")

        // Do *not* connect to a user share. 'Mount home as sharepoint' unchecked
        macCommands.add("dsconfigad -sharepoint disable")

        // Do *not* connect to a user share. 'Use UNC path from Active Directory' unchecked
        macCommands.add("dsconfigad -useuncpath disable")

        macCommands.add("dsconfigad --show")

        return macCommands
    }

    private static ArrayList<String> getMacProvisionCommandsRoundTwo(Machine theMach, Credential domainCreds) {
        Credential macCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC)

        ArrayList<String> macCommands = new ArrayList<String>()
        macCommands.add("dsconfigad --show")

        // This looks weird, but the account name is *only* the username.  Similar to Windows, I guess?
        macCommands.add("/bin/bash -cl \"/System/Library/CoreServices/ManagedClient.app/Contents/Resources/createmobileaccount -n ${domainCreds.getUsername().toLowerCase()} -a ${macCreds.getUsername()} -U ${macCreds.getPassword()}\"")
        macCommands.each { cmd ->
            m_aasdk.Log.Debug("Executing: ${cmd}")
            AResult res = theMach.execute(cmd, 60, false, 3)
            m_aasdk.Log.Trace("Res: ${res}")
            if(res.resultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0) {
                m_aasdk.Log.Warn("Some issue running: ${cmd}")

                // jdaiker: For whatever reason we have to keep smashing on this command for it to work.  I suspect some latency/retries in talking to DC?
                String cmdToSmash = "/bin/bash -cl \"/System/Library/CoreServices/ManagedClient.app/Contents/Resources/createmobileaccount -v -n ${domainCreds.getUsername().toLowerCase()} -a ${macCreds.getUsername()} -U ${macCreds.getPassword()}\""
                AResult asdf = theMach.execute(cmdToSmash, 60, false, 3, false)
                m_aasdk.Log.Debug(asdf)
                int attempts = 1
                while((asdf.resultType != Constants.RESULT_TYPE.SUCCESS || asdf.exitCode != 0) && attempts < 5) {
                    attempts += 1
                    m_aasdk.Log.Debug("We failed to createmobileaccount for user ${domainCreds.getUsername().toLowerCase()}. Sleep 30 seconds and try again for the ${attempts} time")
                    Thread.sleep(30000)
                    asdf = theMach.execute(cmdToSmash, 60, false, 3, false)
                    m_aasdk.Log.Trace(asdf)
                }
                if(asdf.resultType == Constants.RESULT_TYPE.SUCCESS && asdf.exitCode == 0) {
                    m_aasdk.Log.Info("Looks like we successfully joined ${theMach.getName()} to the domain after ${attempts} attempts.")
                } else {
                    m_aasdk.Log.Error("We were unable to createmobileaccount for user ${domainCreds.getUsername().toLowerCase()} on machine ${theMach.getName()}")
                }
                m_aasdk.Log.Debug(theMach.execute("ls -la /Users/", 5, false, 3))
            }
        }

        macCommands.clear()
        // Add domain user (cda.bea.lab\\cdaauto or podNum\\podNumintauto) to admin group
        macCommands.add("dseditgroup -o edit -v -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a ${domainCreds.getUsername().toLowerCase()} -t user admin")

        macCommands.add("dseditgroup -o edit -n /Local/Default -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a ${domainCreds.getUsername().toLowerCase()} -t user admin")

        macCommands.add("sysadminctl -secureTokenStatus ${domainCreds.getUsername().toLowerCase()}")

        // Allow network logins
        macCommands.add("dscl . create /Groups/com.apple.loginwindow.netaccounts")
        macCommands.add("dscl . create /Groups/com.apple.access_loginwindow")
        macCommands.add("dseditgroup -o edit -n /Local/Default -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a ${domainCreds.getUsername()} -t user com.apple.loginwindow.netaccounts")
        macCommands.add("dseditgroup -o edit -n /Local/Default -u ${macCreds.getUsername()} -P ${macCreds.getPassword()} -a com.apple.loginwindow.netaccounts -t group com.apple.access_loginwindow")

        // Allow domain user to administer the Mac
        macCommands.add("dsconfigad -groups \"${domainCreds.getDomain()}\\${domainCreds.getUsername()}\" -u ${domainCreds.getRootUsername()} -p ${domainCreds.getRootPassword()}")

        // https://derflounder.wordpress.com/2018/04/04/suppressing-the-data-privacy-pop-up-window-on-macos-high-sierra/
        // https://github.com/rtrouton/rtrouton_scripts/blob/master/rtrouton_scripts/disable_apple_icloud_data_privacy_diagnostic_touch_id_siri_activation_lock_and_screentime_pop_ups/disable_apple_icloud_data_privacy_diagnostic_touch_id_siri_activation_lock_and_screentime_pop_ups.sh
        macCommands.add("chmod +x /tmp/setup-domain-user-on-mac.sh")
        macCommands.add("/tmp/setup-domain-user-on-mac.sh")

        return macCommands
    }

    private static boolean isOnDomain(Machine theMach, String expectedDomain) {
        String getDomainCmd
        if(theMach.isMachineNewerThan(Constants.OSVERSION.WIN2K25)) {
            getDomainCmd = "powershell -command \"(Get-CimInstance -ClassName Win32_ComputerSystem).Domain\""
        } else {
            getDomainCmd = "wmic computersystem get domain"
        }

        AResult checkDomain = theMach.execute(getDomainCmd, 15, true)
        boolean toRet = checkDomain.result.toString().toUpperCase().contains(expectedDomain.toUpperCase())
        m_aasdk.Log.Trace("isOnDomain: ${toRet}")
        return toRet
    }

    static boolean disableWinUpdates(Machine theMach) {
        if(theMach.getOSType() == Constants.OSTYPE.WINDOWS) {
            ArrayList<String> windowsCommands = new ArrayList<String>()

            // Disable Windows Update... hard!
            windowsCommands.add("REG ADD \"HKLM\\Software\\Policies\\Microsoft\\Windows\\WindowsUpdate\\AU\" /v NoAutoUpdate /t REG_DWORD /d 1 /f")
            windowsCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows\\CurrentVersion\\WindowsUpdate\\Auto Update\" /v AUOptions /t REG_DWORD /d 1 /f")

            // Disable Automation AppStore updates
            windowsCommands.add("REG ADD \"HKLM\\SOFTWARE\\Policies\\Microsoft\\WindowsStore\" /v AutoDownload /t REG_DWORD /d 2 /f")
            windowsCommands.add("REG ADD \"HKLM\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\WindowsStore\\WindowsUpdate\" /v AutoDownload /t REG_DWORD /d 2 /f")

            m_aasdk.Log.Info("----------disableWinUpdates----------")
            m_aasdk.Log.Info(theMach.getName())

            String bulkCommandsPathLocal = m_aasdk.getConfig().joinPaths(m_aasdk.getConfig().getProjectWorkspace(SystemUtils.IS_OS_LINUX), theMach.getName() + ".bat")
            String bulkCommandsPathRemote = theMach.localizedPath(theMach.getNpsAutoDir(), "postProv.bat")
            File bulkCommands = new File(bulkCommandsPathLocal)
            bulkCommands.withWriter{ out ->
                out.println "@ECHO OFF"
                windowsCommands.each {cmd ->
                    out.println cmd
                    out.println "echo %ERRORLEVEL%"
                }
            }

            theMach.overwriteExisting = true
            theMach.uploadFile(bulkCommandsPathLocal, bulkCommandsPathRemote)

            m_aasdk.Log.Info("Executing: ${bulkCommandsPathRemote}")
            AResult resOne = theMach.execute(bulkCommandsPathRemote, 300, true)
            m_aasdk.Log.Info("EC:${resOne.getExitCode()}: ${bulkCommandsPathRemote}")

            boolean res = resOne.exitCode == 0
            if(theMach.changeServiceStartup("wuauserv", "disabled")) {
                m_aasdk.Log.Info("Windows Update was successfully disabled")
            }

            return res
        }
        return true
    }

    static boolean setMachineIpStack(Machine theMach) {
        boolean isOrbitNode = m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE
        String pathAfterAutomationDirToScript = isOrbitNode ? "scripts" : "NodeProv"
        List<String> ipStackCommands = new ArrayList<>()
        if(theMach.getRole() == Constants.ROLE_TYPE.CONTROLLER) {
            AResult setControllerToDualStack = theMach.execute("REG ADD HKLM\\SYSTEM\\CurrentControlSet\\Services\\Tcpip6\\Parameters /v DisabledComponents /t REG_DWORD /d 32 /f", 30, true)
            if(setControllerToDualStack.ResultType != Constants.RESULT_TYPE.SUCCESS || setControllerToDualStack.exitCode != 0) {
                m_aasdk.Log.Error("Failed to set the controller registery to dual stack")
            }
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.DIRTY_LAB || m_aasdk.Config.getPodType() == Constants.POD_TYPE.DIRTY_LAB_AVENGINE) {
                m_aasdk.Log.Info("This is a dirty lab pod, skip updating the network adapters for the CTRL to disable IPv4 or IPv6")
            }
            else {
                ArrayList<NetworkAdapter> nics = theMach.getNetworkAdapters(false)

                if( Constants.PROVISION_TYPE.GCP == theMach.getProvisionType()) {
                    // Tested only with single NIC
                    ipStackCommands.add("powershell.exe -ExecutionPolicy Unrestricted -File ${Config.getAutomationDirEx(Constants.OSTYPE.WINDOWS)}\\${pathAfterAutomationDirToScript}\\CDA-SetIpStackController.ps1")
                }
                else{
//                disable ipv6 on first nic on controller
                    if(nics[0] == null || nics[0].network.Type == Constants.NETWORK_TYPE.CDA_IPv6) {
                        throw new Exception("Controller is misconfigured, first nic is not IPV4 Capable")
                    }
                    String scriptParameters = "-Protocol \"ipv6\" -NicMacAddress \"${nics[0].macAddress.replace(':', '-')}\""
                    ipStackCommands.add("powershell.exe -ExecutionPolicy Unrestricted -File ${Config.getAutomationDirEx(Constants.OSTYPE.WINDOWS)}\\${pathAfterAutomationDirToScript}\\CDA-DisableIpProtocolForNic.ps1 ${scriptParameters}")

                    //disable ipv4 on second nic on controller
                    if(nics[1] == null || nics[1].network.Type == Constants.NETWORK_TYPE.CDA_IPv4) {
                        throw new Exception("Controller is misconfigured, second nic is not IPV6 Capable")
                    }
                    scriptParameters = "-Protocol \"ipv4\" -NicMacAddress \"${nics[1].macAddress.replace(':', '-')}\""
                    ipStackCommands.add("powershell.exe -ExecutionPolicy Unrestricted -File ${Config.getAutomationDirEx(Constants.OSTYPE.WINDOWS)}\\${pathAfterAutomationDirToScript}\\CDA-DisableIpProtocolForNic.ps1 ${scriptParameters}")
                }
            }
        }
        else if (theMach.getOSType() == Constants.OSTYPE.WINDOWS) {
            if(theMach.getProvisionType() == Constants.PROVISION_TYPE.GCP && theMach.getMachineInfo().getIpStack() == Constants.IPSTACK.IPv6) {
                ipStackCommands.add("powershell.exe Set-DnsClientServerAddress -InterfaceAlias \"Ethernet\" -ServerAddresses ('2607:8d40:ff0:104:0:0','2607:8d40:ff0:104:0:1:0:0')")
            }
            //disable Ipv4 or ipv6 before joining machine to domain
            ipStackCommands.add("powershell.exe -ExecutionPolicy Unrestricted -File ${Config.getAutomationDirEx(Constants.OSTYPE.WINDOWS)}\\${pathAfterAutomationDirToScript}\\CDA-SetIpStack.ps1 ${theMach.machineInfo.ipStack}")
        }
        else if (theMach.getOSType() == Constants.OSTYPE.MAC) {
            //Also disable IPv4 or IPv6 based on the IPStack of the VM
            if(theMach.machineInfo.ipStack == Constants.IPSTACK.IPv4) {
                ipStackCommands.add("networksetup -setv6off Ethernet")
            } else if (theMach.machineInfo.ipStack == Constants.IPSTACK.IPv6) {
                ipStackCommands.add("networksetup -setv4off Ethernet")
            }
        }
        else if(theMach.getOSType() == Constants.OSTYPE.LINUX) {
            // We don't control how the network stack is setup on orbit machines. No way to know if our code would even work on these machines.
            if(isOrbitNode) {
                return true
            }
            def ipStack = theMach.machineInfo.ipStack
            if(theMach.getOSVersion() in [Constants.OSVERSION.MLOS2X, Constants.OSVERSION.MLOS32,
                                          Constants.OSVERSION.MLOS3X, Constants.OSVERSION.ORL6X, Constants.OSVERSION.REDHAT6X]) {
                if(ipStack == Constants.IPSTACK.IPv6) {
                    ipStackCommands.add("bash -c \"sed -i '/^BOOTPROTO=/d' /etc/sysconfig/network-scripts/ifcfg-eth0\"")
                    ipStackCommands.add("bash -c \"echo 'BOOTPROTO=none' | sudo tee -a /etc/sysconfig/network-scripts/ifcfg-eth0\"")

                    ipStackCommands.add("bash -c \"sed -i '/^IPV6INIT=/d' /etc/sysconfig/network-scripts/ifcfg-eth0\"")
                    ipStackCommands.add("bash -c \"echo 'IPV6INIT=yes' | sudo tee -a /etc/sysconfig/network-scripts/ifcfg-eth0\"")

                    ipStackCommands.add("bash -c \"sed -i '/^IPV6_AUTOCONF=/d' /etc/sysconfig/network-scripts/ifcfg-eth0\"")
                    ipStackCommands.add("bash -c \"echo 'IPV6_AUTOCONF=yes' | sudo tee -a /etc/sysconfig/network-scripts/ifcfg-eth0\"")

                    ipStackCommands.add("bash -c \"sed -i '/^DHCPV6C=/d' /etc/sysconfig/network-scripts/ifcfg-eth0\"")
                    ipStackCommands.add("bash -c \"echo 'DHCPV6C=yes' | sudo tee -a /etc/sysconfig/network-scripts/ifcfg-eth0\"")

                    ipStackCommands.add("bash -c \"sed -i '/^ONBOOT=/d' /etc/sysconfig/network-scripts/ifcfg-eth0\"")
                    ipStackCommands.add("bash -c \"echo 'ONBOOT=yes' | sudo tee -a /etc/sysconfig/network-scripts/ifcfg-eth0\"")

                    // Restart network service
                    ipStackCommands.add("bash -c \"sudo service network restart\"")
                } else if(ipStack == Constants.IPSTACK.IPv4) {
                    ipStackCommands.add("bash -c \"sed -i '/^IPV6INIT=/d' /etc/sysconfig/network-scripts/ifcfg-eth0\"")
                    ipStackCommands.add("bash -c \"echo 'IPV6INIT=no' | sudo tee -a /etc/sysconfig/network-scripts/ifcfg-eth0\"")
                    // To fully disable IPv6 across the system.
                    ipStackCommands.add("bash -c \"echo 'net.ipv6.conf.all.disable_ipv6 = 1' | sudo tee -a /etc/sysctl.conf\"")
                    ipStackCommands.add("bash -c \"echo 'net.ipv6.conf.default.disable_ipv6 = 1' | sudo tee -a /etc/sysctl.conf\"")
                    ipStackCommands.add("bash -c \"echo 'net.ipv6.conf.lo.disable_ipv6 = 1' | sudo tee -a /etc/sysctl.conf\"")
                    ipStackCommands.add("bash -c \"sudo sysctl -p\"")
                    ipStackCommands.add("bash -c \"sudo service network restart\"") // Restart network service
                }
            } else {
                String getNicsCmd = "nmcli -t -f NAME,TYPE connection show"
                AResult getNicsRes = theMach.execute(getNicsCmd, 15, true)
                if(getNicsRes.ResultType == Constants.RESULT_TYPE.FAILURE || getNicsRes.result == null || getNicsRes.result == "") {
                    m_aasdk.Log.Error("Failed to get nic info on ${theMach.getName()}")
                    return false
                }
                String[] connections = getNicsRes.result.split("\\n")

                for(String connection : connections) {
                    if(connection.contains("ethernet")) {
                        m_aasdk.Log.Info("${theMach.getName()}: Setting ipstack to ${theMach.machineInfo.ipStack.toString()} on connection ${connection}")
                        String connectionName = connection.split(':')[0]
                        if(ipStack == Constants.IPSTACK.IPv6) {
                            if(theMach.getOSVersion() in [Constants.OSVERSION.UBUNTU1604, Constants.OSVERSION.DEBIAN10X, Constants.OSVERSION.MINT20X]) {
                                ipStackCommands.add("bash -c \"nmcli connection modify \"${connectionName}\" ipv6.method dhcp\"")
                                ipStackCommands.add("bash -c \"nmcli connection modify \"${connectionName}\" ipv4.method disabled\"")
                                ipStackCommands.add("bash -c \"sudo ufw allow proto udp to any port 546\"")
                                ipStackCommands.add("bash -c \"sudo ufw reload\"")
                                ipStackCommands.add("bash -c \"nmcli connection down \"${connectionName}\"\"")
                                ipStackCommands.add("bash -c \"nmcli connection up \"${connectionName}\"\"")
                            } else {
                                ipStackCommands.add("nmcli -p connection modify \"${connectionName}\" ipv4.method disabled")
                            }
                        } else if(ipStack == Constants.IPSTACK.IPv4) {
                            ipStackCommands.add("nmcli -p connection modify \"${connectionName}\"  ipv6.method disabled")
                        }
                        ipStackCommands.add("sudo truncate -s0 /etc/machine-id") // existing logic
                    }
                }
            }
        }

        AResult toggleIpStackResult
        ipStackCommands.each { cmd ->
            m_aasdk.Log.Debug("SetMachineIpStack::${theMach.getName()}: Executing ${cmd} on ${theMach.getName()}:")
            toggleIpStackResult = theMach.execute(cmd, 60, true)
            m_aasdk.Log.Info("SetMachineIpStack::${theMach.getName()}  Cmd: ${cmd}")
            m_aasdk.Log.Info("SetMachineIpStack::${theMach.getName()}  Result: ${toggleIpStackResult.result}")
            if(toggleIpStackResult.ResultType != Constants.RESULT_TYPE.SUCCESS || toggleIpStackResult.exitCode != 0) {
                m_aasdk.Log.Error("SetMachineIpStack::${theMach.getName()}: failed to set the IP Stack. Result: ${toggleIpStackResult.result}")
                return false
            }
        }
        if(theMach.OSVersion == Constants.OSVERSION.WIN7) {
            if(!theMach.rebootAndWaitForNra(600, false, 45)) {
                m_aasdk.Log.Info("We rebooted but NRA never came back after setting the ipstack")
                return false
            }
        }

        if(theMach.getOSType() == Constants.OSTYPE.LINUX) {
            theMach.rebootAndWaitForNra()
        }
        return true
    }

    static boolean callJoinAndRename(Machine theMach, boolean shouldJoinDomain = true, Credential domainCredsToUse = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN), String dcIpAddress = null) {
        ArrayList<String> failedHostNames = new ArrayList<String>()
        String expectedLoggedInUser = m_aasdk.Config.getDomainShortname(domainCredsToUse.getDomain()) + "\\${domainCredsToUse.getUsername()}"

        boolean isOrbitNode = m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE
        if(isOrbitNode) {
            m_aasdk.Log.Info("Using OrbitNode creds instead")
            domainCredsToUse = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ORBITNODE)
        }

        if(domainCredsToUse.getDomain().equalsIgnoreCase("localhost")) {
            expectedLoggedInUser == domainCredsToUse.getUsername()
            m_aasdk.Log.Info("expectedLoggedInUser == ${expectedLoggedInUser}")
        }
        boolean successfulJoin = false

        //set the machine ip stack before joining the domain
        if(setMachineIpStack(theMach)) {
            m_aasdk.Log.Info("Successfully set ip stack on ${theMach.getName()}...")
        } else {
            m_aasdk.Log.Error("setMachineIpStack() failed on ${theMach.getName()}...")
        }

        if(Constants.OSTYPE.WINDOWS == theMach.getOSType()) {
            int retries = 0
            int totalSleptThisRound = 0

            //m_aasdk.Log.Info("Removing VM from domain before attempting to join it the first time")
            //String removeFromDomainCmdOne = "powershell.exe -ExecutionPolicy Unrestricted -File ${m_aasdk.Config.getAutomationDir()}\\CDA-RemoveComputer.ps1 -domainName ${theMach.getDomain()} -computerName ${theMach.getName()}"
            //AResult resOne = theMach.execute(removeFromDomainCmdOne, 20, true)
            //m_aasdk.Log.Trace("RemoveComputer = ${resOne}")

            // Use actual rety logic for the DomainJoin stuff. There seem to be occasional issues that require a
            // retry due to renaming.
            while (!successfulJoin && retries < 3) {
                if(shouldJoinDomain) {
                    m_aasdk.Log.Info("joinAndRename attempt: ${retries}")

                    if(isOnDomain(theMach, domainCredsToUse.getDomain())) {
                        m_aasdk.Log.Info("We are on the domain")
                        if(isUserLoggedOn(theMach, expectedLoggedInUser)) {
                            m_aasdk.Log.Info("VM ${theMach.getName()} is logged in. Awesome!")
                            successfulJoin = true
                            break
                        } else {
                            m_aasdk.Log.Info("VM ${theMach.getName()} is not logged in. We can fix this!")
                            String autologonCmd = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.getNpsAutoDir()}\\NPS-Set-Autologon-domain.ps1 -domain ${domainCredsToUse.getDomain()} -user ${domainCredsToUse.getUsername()} -pass ${domainCredsToUse.getPassword()}"
                            AResult logonResp = theMach.execute(autologonCmd, 30, true)
                            m_aasdk.Log.Trace("logonResp = ${logonResp}")
                            if(logonResp.exitCode == 0) {
                                m_aasdk.Log.Info("We will reboot and re-enter our detection loop")
                                if(theMach.rebootAndWaitForNra(m_firstRebootTimeout, false, 45)) {
                                    m_aasdk.Log.Info("We rebooted successfully. Continue the detection again")
                                    continue
                                } else {
                                    m_aasdk.Log.Warn("We did not reboot. What happens next is unknown")
                                }
                            } else {
                                m_aasdk.Log.Trace("Non-zero code for NPS-Set-Autologon-domain.ps1")
                            }
                        }
                    } else {
                        m_aasdk.Log.Warn("We are not on the domain!")
                    }

                    String joinDomainCmd = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.localizedPath(theMach.getNpsAutoDir(), "joinAndRename.ps1")} -computerName ${theMach.getName()} -domainName ${domainCredsToUse.getDomain()} -domainUsername ${domainCredsToUse.getUsername()} -domainPassword ${domainCredsToUse.getPassword()}"
                    // Append OU Path specifically for GCP
                    if (theMach.provisionType == Constants.PROVISION_TYPE.GCP) {
                        joinDomainCmd += ' -ouPath "OU=ClonesGCP,DC=cda,DC=bea,DC=lab"'
                    }
                    int joinDomainTimeoutMins = 12
                    if(!StringUtils.isEmpty(dcIpAddress)) {
                        joinDomainCmd += " -dnsIP ${dcIpAddress}"
                    }
                    if(!StringUtils.isEmpty(theMach.machineInfo.licenseKey)) {
                        joinDomainCmd += " -licenseKey ${theMach.machineInfo.licenseKey}"
                    }
                    if(theMach.machineInfo.getName().endsWith("DC")) {
                        joinDomainCmd += " -isDataCenter true"
                        joinDomainTimeoutMins = 30
                    }

                    //AResult joinComp = theMach.executeAsync(joinDomainCmd, 15, true)
                    AResult joinComp = theMach.execute(joinDomainCmd, Constants.minutesToSeconds(joinDomainTimeoutMins), true)
                    m_aasdk.Log.Trace("joinAndRename = ${joinComp}")
                    boolean cooldownRequired = true
                    if(joinComp.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Error("Failure calling ${joinDomainCmd} with AResult ${joinComp}")
                        if(!theMach.rebootAndWaitForNra()) {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Failed to reboot after error in calling joinAndRename.ps1 on ${theMach.getName()}")
                        }
                    }
                    if(joinComp.exitCode == 99) {
                        m_aasdk.Log.Error("We will reboot and then run the second half again")
                        if(theMach.rebootAndWaitForNra(m_firstRebootTimeout, false, 45)) {
                            String joinDomainCmdTwo = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.localizedPath(theMach.getNpsAutoDir(), "joinAndRenameTwo.ps1")} -computerName ${theMach.getName()} -domainName ${domainCredsToUse.getDomain()} -domainUsername ${domainCredsToUse.getUsername()} -domainPassword ${domainCredsToUse.getPassword()}"
                            if (theMach.provisionType == Constants.PROVISION_TYPE.GCP) {
                                joinDomainCmdTwo += " -ouPath 'OU=ClonesGCP,DC=cda,DC=bea,DC=lab'"
                            }
                            if(!StringUtils.isEmpty(dcIpAddress)) {
                                joinDomainCmdTwo += " -dnsIP ${dcIpAddress}"
                            }

                            //AResult joinComp = theMach.executeAsync(joinDomainCmd, 15, true)
                            joinComp = theMach.execute(joinDomainCmdTwo, 75, true)
                            m_aasdk.Log.Trace("joinComp = ${joinComp}")
                        } else {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, theMach.getName(), domainCredsToUse.getDomain())
                        }
                    }
                    if(joinComp.exitCode != 0 || joinComp.stdOut.contains("ScriptHalted")) {
                        m_aasdk.Log.Warn("Failed to Join domain and/or rename afterward on attempt ${retries}")
                        m_aasdk.Log.Info("joinComp.exitCode == ${joinComp.exitCode}")
                        m_aasdk.Log.Info("joinComp.stdOut.contains(\"ScriptHalted\") == ${joinComp.stdOut.contains("ScriptHalted")}")

                        /*
                        m_aasdk.Log.Info("Removing VM from domain before attempting to join it again")
                        String removeFromDomainCmd = "powershell.exe -ExecutionPolicy Unrestricted -File ${m_aasdk.Config.getAutomationDir()}\\CDA-RemoveComputer.ps1 -domainName ${theMach.getDomain()} -computerName ${theMach.getName()}"
                        AResult res = theMach.execute(removeFromDomainCmd, 20, true)
                        m_aasdk.Log.Trace("RemoveComputer = ${res}")
                        if(res.ResultType == Constants.RESULT_TYPE.SUCCESS || res.exitCode == 0) {
                            cooldownRequired = false
                        }
                         */

                        int remainderToSleep = Constants.secondsToMilliseonds(60) - totalSleptThisRound
                        if(cooldownRequired && remainderToSleep > 0) {
                            m_aasdk.Log.Debug("We'll sleep another ${Constants.millisecondsToSeconds(remainderToSleep)} seconds before trying again")
                            Thread.sleep(remainderToSleep)
                            totalSleptThisRound += Constants.millisecondsToSeconds(remainderToSleep)
                        }
                        successfulJoin = false
                    } else {
                        m_aasdk.Log.Trace("We allegedly joined. Now we reboot and wait for NRA")
                        if(!theMach.rebootAndWaitForNra(m_firstRebootTimeout, false, 45)) {
                            m_aasdk.Log.Error("VM ${theMach.getName()} never reappeared after rebooting")
                            if(theMach.OSVersion == Constants.OSVERSION.WIN10) {
                                m_aasdk.Log.Error("VM ${theMach.getName()} is Win10. Reboot through VMTools and try again.")
                                theMach.rebootAndWaitForNra(m_firstRebootTimeout, false, 45)
                            }
                            successfulJoin = false
                        } else {
                            m_aasdk.Log.Info("We are back after reboot. Who is logged in?")
                            successfulJoin = isUserLoggedOn(theMach, expectedLoggedInUser)
                        }
                    }

                    if(successfulJoin && isOnDomain(theMach, domainCredsToUse.getDomain()) && isUserLoggedOn(theMach, expectedLoggedInUser)) {
                        m_aasdk.Log.Info("VM ${theMach.getName()} is on the domain and we are logged in. Awesome!")
                        successfulJoin = true
                        break
                    }
                } else {
                    m_aasdk.Log.Info("Skipping domain join because we were told to")
                    if(isOrbitNode) {
                        m_aasdk.Log.Info("Skipping rename because we are ${m_aasdk.Config.getPodType().id}")
                        successfulJoin = true
                    } else {
                        m_aasdk.Log.Info("Renaming VM to ${theMach}")
                        boolean oneStatus = callCDARenameComp(theMach)
                        m_aasdk.Log.Trace("callCDARenameComp(): ${oneStatus}")
                        if(!oneStatus) {
                            m_aasdk.Log.Error("callCDARenameComp() failed on ${theMach.getName()}...")
                        }
                        successfulJoin = oneStatus
                    }
                }

                if (!successfulJoin) {
                    m_aasdk.Log.Warn("Failed to Join domain and/or auto-logon on attempt ${retries}")
                    int remainderToSleep = Constants.secondsToMilliseonds(60) - totalSleptThisRound
                    if(remainderToSleep > 0) {
                        m_aasdk.Log.Debug("We'll sleep another ${Constants.millisecondsToSeconds(remainderToSleep)} seconds before trying again")
                        Thread.sleep(remainderToSleep)
                    }
                    retries++
                }
            }

            if (successfulJoin) {
                m_aasdk.Log.Info("We successfully joined the domain. Yay!")

                if(!isOrbitNode) {
                    AResult result = theMach.execute("ipconfig /registerdns", 300, true)
                    if(result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Info("DNS registration for ${theMach.getName()} succeed")
                    } else {
                        m_aasdk.Log.Warn("DNS registration for ${theMach.getName()} failed")
                    }
                }
                if(shouldJoinDomain && theMach.getOSVersion() == Constants.OSVERSION.WIN10) {
                    String fixWin10VMs = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.localizedPath(theMach.getNpsAutoDir(), "CDA-AddUserToAdminGroup.ps1")} -domainName ${domainCredsToUse.getDomain()} -domainUsername ${domainCredsToUse.getUsername()}"
                    AResult addResult = theMach.execute(fixWin10VMs, 30, true)

                    m_aasdk.Log.Debug("addResult: ${addResult}")
                    if(addResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Error("VM ${theMach.getName()} never renamed itself")
                        //successfulRename &= false
                    } else {
                        m_aasdk.Log.Info("We successfully added the domain user to the local Administrators group.  Reboot so it sticks!")
                        if(!theMach.rebootAndWaitForNra(m_firstRebootTimeout, false, 45)) {
                            m_aasdk.Log.Error("VM ${theMach.getName()} never reappeared after rebooting")
                        }
                    }
                }
            }

            if(!shouldJoinDomain && !isOrbitNode) {
                m_aasdk.Log.Info("Changing from ${domainCredsToUse.domain}\\${domainCredsToUse.username} to localhost\\Administrator")
                domainCredsToUse = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
                domainCredsToUse.domain = "localhost"
            }

            if(successfulJoin) {
                m_aasdk.Log.Trace("Verifying logged-on user one last time!")
                if(!verifyUserIsLoggedOn(theMach, domainCredsToUse)) {
                    successfulJoin = false
                }
            }

            if(theMach.waitForNra(900)) {
                m_aasdk.Log.Info("Waiting 600 seconds for VM ${theMach.getName()} to be idle...")
                if(m_aasdk.Config.skipWaitForIdle() || theMach.waitForIdle(20, 600, true)) {
                    m_aasdk.Log.Info("Machine is now idle.")
                } else {
                    m_aasdk.Log.Error("VM never went idle. This isn't good, but it's not bad either.")
                    //successfulJoin &= false
                }
            } else {
                m_aasdk.Log.Error("Could not join ${theMach.getName()} to the domain")
                successfulJoin &= false
            }

            if(!successfulJoin) {
                failedHostNames.add(theMach.name)
            }
        }
        else if (Constants.OSTYPE.MAC == theMach.getOSType() && !isOrbitNode && shouldJoinDomain) {
            boolean proxyWasSetup = theMach.setupProxies()
            ArrayList<String> macCommands = getMacProvisionCommands(theMach, domainCredsToUse)

            macCommands.each { cmd ->
                m_aasdk.Log.Debug("Executing: ${cmd}")
                AResult res = theMach.execute(cmd, 90, false, 3)
                m_aasdk.Log.Trace("Res: ${res}")
                if(res.resultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0) {
                    m_aasdk.Log.Warn("Something may have gone wrong: ${cmd}")
                }
            }

            if(!theMach.rebootAndWaitForNra(600, false, 45)) {
                m_aasdk.Log.Info("We rebooted but NRA never came back")
                return false
            }

            ArrayList<String> macCommandsTwo = getMacProvisionCommandsRoundTwo(theMach, domainCredsToUse)

            if(!theMach.uploadFile(m_aasdk.Config.getProjectRoot() + "/scripts/DomainJoin", "/tmp", "setup-domain-user-on-mac.sh")) {
                m_aasdk.Log.Error("Unable to upload user setup script")
            }

            macCommandsTwo.each { cmd ->
                m_aasdk.Log.Debug("Executing: ${cmd}")
                AResult res = theMach.execute(cmd, 60, false, 3)
                m_aasdk.Log.Trace("Res: ${res}")
                if(res.resultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0) {
                    m_aasdk.Log.Warn("Some issue running: ${cmd}")
                }
            }
        }

        if(failedHostNames.size() == 0) {
            if(isOrbitNode) {
                m_aasdk.Log.Info("We are an ORBIT_NODE, so skip call to postProvision")
            }
            else if(!shouldJoinDomain && Constants.OSTYPE.MAC == theMach.getOSType()){
                m_aasdk.Log.Info("Domain Join is set to False for mac machines, so skip call to postProvision")
                String desiredHostname = theMach.getName().toUpperCase()
                m_aasdk.Log.Info("Setting the MAC mahine name to ${desiredHostname}")

                ArrayList<String> mac_NameCommands = new ArrayList<String>()
                mac_NameCommands.add("scutil --set LocalHostName ${desiredHostname}")
                mac_NameCommands.add("scutil --set ComputerName ${desiredHostname}")
                mac_NameCommands.add("scutil --set HostName ${desiredHostname}")
                mac_NameCommands.each { cmd ->
                    m_aasdk.Log.Info("Executing: ${cmd}")
                    AResult res = theMach.execute(cmd, 30, false, 3)
                    m_aasdk.Log.Trace("Res: ${res}")
                }
            } else {
                m_aasdk.Log.Info("Calling ${theMach.getName()}.postProvision()")
                if(!shouldJoinDomain) {
                    m_aasdk.Log.Info("Changing from ${domainCredsToUse.domain}\\${domainCredsToUse.username} to localhost\\Administrator")
                    domainCredsToUse = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
                    domainCredsToUse.domain = "localhost"
                }
                boolean oneStatus = postProvision(theMach, true, domainCredsToUse)
                m_aasdk.Log.Trace("postProvision(): ${oneStatus}")
                if(!oneStatus) {
                    failedHostNames.add(theMach.getName())
                }
            }
        } else {
            m_aasdk.Log.Error("Skipping calls to postProvision() because we failed to provision at least one VM")
        }

        failedHostNames.each {
            m_aasdk.Log.Error("Failed to execute CDA-joinAndRename.ps1 on: ${theMach}")
        }

        return failedHostNames.isEmpty()
    }

    static boolean callCDADomainJoin(Machine theMach, Credential domainCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN), String dcIpAddress = null) {
        ArrayList<String> failedHostNames = new ArrayList<String>()
        // TODO: Use getDomainShortname() below instead of tokenize
        //Do not change the line below doing an AASDK -> NPS merge
        String expectedLoggedInUser = "${domainCreds.getDomain().tokenize(".")[0]}\\${domainCreds.getUsername()}"
        if(domainCreds.getUsername().equalsIgnoreCase("administrator")) {
            expectedLoggedInUser == domainCreds.getUsername()
            m_aasdk.Log.Info("expectedLoggedInUser == ${expectedLoggedInUser}")
        }

        if(Constants.OSTYPE.WINDOWS == theMach.getOSType()) {
            int rebootNum = 0
            boolean successfulJoin = false
            int retries = 0
            int totalSleptThisRound = 0
            int joinDomainTimeout = 60 * 5 //seconds

            if(theMach.getOSLanguage() != Constants.OSLANGUAGE.ENGLISH) {
                joinDomainTimeout = 100 //domain join script will hang, so only give 100 seconds for script to get close enough to the end so that we can proceed with the reboot
            }
            // Use actual rety logic for the DomainJoin stuff. There seem to be occasional issues that require a
            // retry due to renaming.
            while (!successfulJoin && retries < 3) {
                m_aasdk.Log.Info("CDA-DomainJoin attempt: ${retries}")
                String joinDomainCmd = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.getNpsAutoDir()}\\CDA-DomainJoin.ps1 -computerName ${theMach.getName()} -domainName ${domainCreds.getDomain()} -domainUsername ${domainCreds.getRootUsername()} -domainPassword ${domainCreds.getRootPassword()} -skipReboot 1"
                if(theMach.getMachineInfo().getIpStack() == Constants.IPSTACK.IPv6) {
                    joinDomainCmd = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.getNpsAutoDir()}\\CDA-DomainJoin-IPv6.ps1 -computerName ${theMach.getName()} -domainName ${domainCreds.getDomain()} -domainUsername ${domainCreds.getRootUsername()} -domainPassword ${domainCreds.getRootPassword()} -skipReboot 1"
                }
                if(theMach.provisionType == Constants.PROVISION_TYPE.GCP) {
                    joinDomainCmd += ' -ouPath "OU=ClonesGCP,DC=cda,DC=bea,DC=lab"'
                }
                if(!StringUtils.isEmpty(dcIpAddress)) {
                    joinDomainCmd += " -dnsIP ${dcIpAddress}"
                }
                if(!StringUtils.isEmpty(theMach.machineInfo.licenseKey)) {
                    joinDomainCmd += " -licenseKey ${theMach.machineInfo.licenseKey}"
                }
                if(theMach.machineInfo.getName().endsWith("DC")) {
                    joinDomainCmd += " -isDataCenter true"
                }

                successfulJoin = isOnDomain(theMach, domainCreds.getDomain())
                if(successfulJoin) {
                    m_aasdk.Log.Info("VM ${theMach.getName()} is on the domain. Awesome!")
                } else
                {
                    AResult joinComp = theMach.execute(joinDomainCmd, joinDomainTimeout, true,1,false)
                    m_aasdk.Log.Trace("CDA-DomainJoin = ${joinComp}")

                    boolean successfulReboot = false
                    int attempts = 0
                    while(!successfulReboot && attempts < 3) {
                        if(theMach.waitForNra(15)) {
                            m_aasdk.Log.Info("Rebooting ${theMach.getName()} via NRA to finalize domain join")
                            successfulReboot = theMach.rebootAndWaitForNra(300, true)
                        } else {
                            m_aasdk.Log.Warn("NRA not reachable on ${theMach.getName()}. Rebooting machine via getProvision().reboot() to finalize domain join")
                            successfulReboot = theMach.getProvision().reboot()
                        }
                        attempts += 1
                    }

                    m_aasdk.Log.Trace("successfulReboot = ${successfulReboot} on ${theMach.getName()}. If true, then we should be on the domain now")
                    successfulJoin = isOnDomain(theMach, domainCreds.getDomain())
                    if(successfulJoin) {
                        m_aasdk.Log.Info("We are on the domain, but did we actually auto-logon?")
                        successfulJoin = isUserLoggedOn(theMach, expectedLoggedInUser)
                    } else {
                        m_aasdk.Log.Warn("We are not on the domain.")
                    }
                }

                if (!successfulJoin) {
                    m_aasdk.Log.Warn("Failed to Join domain and/or auto-logon on attempt ${retries}")
                    int remainderToSleep = Constants.secondsToMilliseonds(60) - totalSleptThisRound
                    if(remainderToSleep > 0) {
                        m_aasdk.Log.Debug("We'll sleep another ${Constants.millisecondsToSeconds(remainderToSleep)} seconds before trying again")
                        Thread.sleep(remainderToSleep)
                    }
                    retries++
                }
            }

            if (successfulJoin) {
                m_aasdk.Log.Info("We successfully joined the domain. Yay!")

                AResult result = theMach.execute("ipconfig /registerdns", 300, true)
                if(result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Info("DNS registration for ${theMach.getName()} succeed")
                } else {
                    m_aasdk.Log.Warn("DNS registration for ${theMach.getName()} failed")
                }
                if(m_aasdk.Helper.isMachineGreaterThanGivenVersion(theMach, Constants.OSVERSION.WIN10)) {
                    String fixWin10VMs = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.getNpsAutoDir()}\\CDA-AddUserToAdminGroup.ps1 -domainName ${domainCreds.getDomain()} -domainUsername ${domainCreds.getUsername()}"
                    AResult addResult = theMach.execute(fixWin10VMs, 30, true)

                    m_aasdk.Log.Debug("addResult: ${addResult}")
                    if(addResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Error("VM ${theMach.getName()} never renamed itself")
                        //successfulRename &= false
                    } else {
                        m_aasdk.Log.Debug("We successfully added the domain user to the local Administrators group.")

                        String extraUsersParam = m_aasdk.Config.getUserParamItem("activeDirectoryExtraUsers")
                        if (extraUsersParam) {
                            m_aasdk.Log.Debug("Adding extra AD users to local Administrators group based on activeDirectoryExtraUsers param \"${extraUsersParam}\"")
                            String[] extraUsers = extraUsersParam.split(",")
                            if (extraUsers.size() > 0) {
                                extraUsers.each {
                                    String[] userCred = it.split("\\\\")
                                    if(userCred.size() == 2) {
                                        m_aasdk.Log.Info("Adding extra domain user \"${userCred[0]}\" as local Administrators group")
                                        fixWin10VMs = "powershell.exe -ExecutionPolicy Unrestricted -File ${theMach.getNpsAutoDir()}\\CDA-AddUserToAdminGroup.ps1 -domainName ${domainCreds.getDomain()} -domainUsername ${userCred[0]}"
                                        addResult = theMach.execute(fixWin10VMs, 30, true)
                                        if(addResult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                                            m_aasdk.Log.Warn("VM ${theMach.getName()} could not add domain ${domainCreds.getDomain()} extra user ${userCred[0]} to local Administrators group.")
                                        }
                                    }
                                }
                            }
                        }

                        m_aasdk.Log.Debug("Reboot so domain user changes stick!")
                        if(!theMach.rebootAndWaitForNra(300)) {
                            m_aasdk.Log.Error("VM ${theMach.getName()} never reappeared after rebooting")
                        }
                    }
                }
            }

            if(!theMach.waitForNra(180)) {
                m_aasdk.Log.Info("NRA wasn't up after 180 seconds, so reboot and wait again...")
                theMach.reboot()
                rebootNum++
                m_aasdk.Log.Info("Reboot number: ${rebootNum}")
            }

            if(theMach.waitForNra(300)) {
                m_aasdk.Log.Info("Waiting 600 seconds for VM ${theMach.getName()} to be idle...")
                if(m_aasdk.Config.skipWaitForIdle() || theMach.waitForIdle(20, 600, true)) {
                    m_aasdk.Log.Info("Machine is now idle.")
                } else {
                    m_aasdk.Log.Error("VM never went idle. This isn't good, but it's not bad either.")
                    //successfulJoin &= false
                }
            } else {
                m_aasdk.Log.Error("Could not join ${theMach.getName()} to the domain")
                successfulJoin &= false
            }

            if(!successfulJoin) {
                failedHostNames.add(theMach.name)
            }
        } else if (Constants.OSTYPE.MAC == theMach.getOSType()) {
            boolean proxyWasSetup = theMach.setupProxies()

            ArrayList<String> macCommands = getMacProvisionCommands(theMach, domainCreds)

            macCommands.each { cmd ->
                m_aasdk.Log.Debug("Executing: ${cmd}")
                AResult res = theMach.execute(cmd, 90, false, 3)
                m_aasdk.Log.Trace("Res: ${res}")
                if(res.resultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0) {
                    m_aasdk.Log.Warn("Something may have gone wrong: ${cmd}")
                }
            }

            if(!theMach.rebootAndWaitForNra(600, false, 45)) {
                m_aasdk.Log.Info("We rebooted but NRA never came back")
                return false
            }

            ArrayList<String> macCommandsTwo = getMacProvisionCommandsRoundTwo(theMach, domainCreds)

            if(!theMach.uploadFile(m_aasdk.Config.getProjectRoot() + "/scripts/DomainJoin", "/tmp", "setup-domain-user-on-mac.sh")) {
                m_aasdk.Log.Error("Unable to upload user setup script")
            }

            macCommandsTwo.each { cmd ->
                m_aasdk.Log.Debug("Executing: ${cmd}")
                AResult res = theMach.execute(cmd, 60, false, 3)
                m_aasdk.Log.Trace("Res: ${res}")
                if(res.resultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0) {
                    m_aasdk.Log.Warn("Some issue running: ${cmd}")
                }
            }
        }

        failedHostNames.each {
            m_aasdk.Log.Error("Failed to execute CDA-DomainJoin.ps1 on: ${theMach}")
        }

        return failedHostNames.isEmpty()
    }

    static boolean isUserLoggedOn(Machine theMach, String expectedUser = null) {
        boolean toRet = false
        if(StringUtils.isEmpty(expectedUser)) {
            m_aasdk.Log.Trace("expectedUser is null or empty")
            String domainShort = getConfig().getDomainShortname(theMach.domain)
            String domainUser = getConfig().getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN).getUsername()
            expectedUser = "${domainShort}\\${domainUser}"

            if(Constants.OSTYPE.MAC == theMach.getOSType()) {
                String newUser = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).getRootUsername() ?: "root"
                m_aasdk.Log.Trace("Will check for user ${newUser} instead of ${expectedUser} because we are MAC")
                expectedUser = newUser
            } else if(Constants.OSTYPE.LINUX == theMach.getOSType()) {
                String newUser = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootUsername() ?: "root"
                m_aasdk.Log.Trace("Will check for user ${newUser} instead of ${expectedUser} because we are LINUX")
                expectedUser = newUser
            }
        }

        if(Constants.OSTYPE.WINDOWS == theMach.OSType || Constants.OSTYPE.MAC == theMach.OSType) {
            int attempts = 1

            boolean executeAsync = m_aasdk.Config.getPodType() != Constants.POD_TYPE.ORBIT_NODE
            AResult whoAmI = theMach.execute("whoami", 5, true, 6, executeAsync)
            while((null == whoAmI.result || !whoAmI.result.toString().toLowerCase().trim().contains(expectedUser.toLowerCase().trim())) && attempts <= 3) {
                m_aasdk.Log.Info("Current user is ${whoAmI.result} and not '${expectedUser.toLowerCase()}' as expected.")
                if(null == whoAmI.result) {
                    // A null result means we never properly executed the command... so we need to retry.
                    m_aasdk.Log.Trace("Check again in 5 seconds for the ${attempts} time.")
                    Thread.sleep(5000)
                    attempts += 1
                } else {
                    // Short circuit here, because things won't change if we've already logged on.
                    attempts += 5
                }
            }
            if(null != whoAmI.result && whoAmI.result.toString().toLowerCase().trim().contains(expectedUser.toLowerCase().trim())) {
                m_aasdk.Log.Info("Current user is ${whoAmI.result} and we expected ${expectedUser.toLowerCase()}  Yay!")
                toRet = true
            }
        }
        return toRet
    }

    static String getCloneTicket(Constants.ROLE_TYPE desiredRole) {
        ArrayList<Machine> controllerdata = getMachinesByRole(desiredRole)
        return controllerdata[0].getCloneTicket()
    }

    static boolean setVMIOPs() {
        ArrayList<Machine> podVMs = getMachines(true)
        ArrayList<Machine> failedVMs = new ArrayList<Machine>()
        podVMs.each { machine ->
            // only the VSPhere machines so that we are future proof
            if (machine.machineInfo.provisioning == Constants.PROVISION_TYPE.VSPHERE) {
                if(machine.role == Constants.ROLE_TYPE.CLIENT) {
                    if (!machine.setDiskIOPs(m_aasdk.Config.getDefaultClientIOPs())) {
                        failedVMs.add(machine)
                    }
                } else {
                    if (!machine.setDiskIOPs(m_aasdk.Config.getDefaultServerIOPs())) {
                        failedVMs.add(machine)
                    }
                }
            }
        }
    }

    static boolean enableKernelDebuggingOnClients(ArrayList<Machine> machines) {
        m_aasdk.Log.Info("Starting enableKernelDebuggingOnClients()")
        ArrayList<Machine> machinesToUse = new ArrayList<Machine>()
        ArrayList<Machine> failedMachines = new ArrayList<Machine>()
        int portNumberBase = 50000
        def portNumberMap = [:]

        machines.each {
            if(it.getMachineInfo().getRole() == Constants.ROLE_TYPE.CLIENT && it.getMachineInfo().getOs_type() == Constants.OSTYPE.WINDOWS) {
                if(null != Config.nullOrValue(Config.getUserParamItem("KernelDebuggingClients"))) {
                    m_aasdk.Log.Info("Check if KernelDebuggingClients is set in User Parameters...")
                    String kdClients = Config.getUserParamItem("KernelDebuggingClients").toString().toUpperCase()
                    m_aasdk.Log.Info("KernelDebuggingClients: "+kdClients)
                    m_aasdk.Log.Info("OSVersion check: "+it.getOSVersion().toString().toUpperCase())
                    if(kdClients.split(",").contains(it.getOSVersion().toString().toUpperCase())) {
                        portNumberBase += 1
                        portNumberMap[it.getName()] = portNumberBase
                        machinesToUse.add(it)
                    }
                }
                else {
                    portNumberBase += 1
                    portNumberMap[it.getName()] = portNumberBase
                    machinesToUse.add(it)
                }
            }
        }

        m_aasdk.Log.Info("enableKernelDebuggingOnClients machines: "+machinesToUse.toString())

        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        machinesToUse.each {mach ->
            Thread oneThread = Thread.start(mach.name, {
                try {
                    m_aasdk.Log.Debug("Enabling Kernel Debugging for ${mach.name}")
                    if(!mach.setKernelDebugParameters(portNumberMap[mach.name])) {
                        m_aasdk.Log.Debug("Failed to set boot option to EFI for ${mach.name}")
                        failedMachines.add(mach)
                    } else {
                        m_aasdk.Log.Debug("Successfully enabled Kernel Debugging for ${mach.name}")
                    }
                } catch(Exception ex) {
                    m_aasdk.Log.Error("Exception in enableKernelDebuggingOnClients()", ex)
                    failedMachines.add(mach)
                } finally {
                    m_aasdk.Log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }
        myThreads.each {
            it.join()
        }
        if(failedMachines.size() > 0){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Failed to enable Kernel Debugging on ${failedMachines.size()} machine(s).")
        }

        // If we haven't gone Fatal yet, it means we succeeded *or* we had zero machines needing Kernel Debugging
        return true
    }

    static boolean postApplyMachineAttributes(ArrayList<Machine> machines) {

        if (Config.getPodType() == Constants.POD_TYPE.TEST_NODE || Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            m_aasdk.Log.Info("Skipping postApplyMachineAttributes() for ${Config.getPodType().id}")
            return true
        }

        m_aasdk.Log.Info("starting postApplyMachineAttributes()")
        ArrayList<Machine> uefiTargetMachines = new ArrayList<Machine>()
        Machine ctrl = null
        machines.each { machine ->
            boolean isWin10BetweenRS2AndWin11 = machine.machineInfo.getOs_version().order > Constants.OSVERSION.WIN10RS2.order &&
                    machine.machineInfo.getOs_version().order < Constants.OSVERSION.WIN11.order
            boolean isGcpOrWin10Bridge = machine.machineInfo.provisioning != Constants.PROVISION_TYPE.GCP || isWin10BetweenRS2AndWin11
            if (isGcpOrWin10Bridge && machine.machineInfo.uefi) {
                uefiTargetMachines.add(machine)
            }
            if (machine.getRole() == Constants.ROLE_TYPE.CONTROLLER) {
                ctrl = machine
            }
        }

        ArrayList<Machine> secureBootMachines = new ArrayList<Machine>()
        machines.each {
            MachineInfo info = it.machineInfo
            String osStr = it.getOSVersion().toString().toLowerCase()
            String osDesc = it.getOSVersion().getDesc().toLowerCase()
            boolean isLinuxTarget = !info.secureBoot && (osDesc.contains("debian") || osStr.contains("redhat9x") || osStr.contains("redhat10x"))
            boolean isWin10RS2ToWin11 = info.getOs_version().order > Constants.OSVERSION.WIN10RS2.order && info.getOs_version().order < Constants.OSVERSION.WIN11.order
            boolean isWindowsTarget = info.secureBoot && info.getOs_type() == Constants.OSTYPE.WINDOWS && (info.provisioning != Constants.PROVISION_TYPE.GCP || isWin10RS2ToWin11)
            if (isLinuxTarget || isWindowsTarget) {
                secureBootMachines.add(it)
            }
        }

        //apply uefi and secure boot attributes
        if(uefiTargetMachines.size() > 0 || secureBootMachines.size() > 0) {
            ArrayList<Machine> failedMachines = new ArrayList<Machine>()

            if(ctrl.machineInfo.provisioning  != Constants.PROVISION_TYPE.GCP && !Machine.installPowerCliOnCtrl(ctrl)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "failed to install PowerCLI on the controller")
            }

            secureBootMachines.each { mach ->
                if (mach.machineInfo.provisioning  != Constants.PROVISION_TYPE.GCP) {
                    if(!mach.setSecureBootOption(mach.machineInfo.secureBoot)) {
                        m_aasdk.Log.Debug("Failed to set boot option to secureBoot for ${mach.name}")
                        failedMachines.add(mach)
                    } else {
                        m_aasdk.Log.Debug("Successfully set secureBoot boot option for ${mach.name}")
                    }
                }
            }

            ArrayList<Thread> myThreads = new ArrayList<Thread>()
            uefiTargetMachines.each {mach ->
                Thread oneThread = Thread.start(mach.name, {
                    try {
                        String localExpandDiskScript = m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX,m_aasdk.getConfig().getProjectRoot(), "scripts", "DomainJoin", "expand-c-volume.txt")
                        String remoteExpandDiskScript = mach.localizedPath(mach.getNpsAutoDir(), "expand-c-volume.txt")
                        String windowsCommands = "diskpart /s ${remoteExpandDiskScript}"
                        String osVersion = mach.getOSVersion().toString();
                        boolean isWin2k25

                        if(mach.machineInfo.getUefi() == true && osVersion.equalsIgnoreCase("WIN2K25")) {
                            isWin2k25 = true
                        }
                        if(!isWin2k25 && (osVersion.contains("WIN1124H2") || osVersion.contains("2K25") || osVersion.contains("WIN11SA") || osVersion.contains("WIN11IOT") || osVersion.contains("WIN1125H2") || osVersion.contains("WIN2K25HP")) && mach.machineInfo.getUefi() == true) {
                            m_aasdk.Log.Info("remove recovery partition and expand c drive for efi enabled machines")
                            String cmd =  "powershell.exe -ExecutionPolicy Unrestricted -File ${mach.localizedPath(mach.getNpsAutoDir(), "DeleteRecovery.ps1")} -computerName ${mach.getName()}"
                            AResult waitResult = mach.execute(cmd, 90, true)
                            m_aasdk.Log.Info(waitResult.stdOut.toString())
                        }

                        m_aasdk.Log.Debug("expanding the cd drive before enbaling efi")
                        AResult resOne = mach.execute(windowsCommands, 300, true)
                        m_aasdk.Log.Info("EC:${resOne.getExitCode()}: ${windowsCommands}")
                        m_aasdk.Log.Debug("working on boot option change for ${mach.name}")
                        if(mach.isMachineNewerThan(Constants.OSVERSION.WIN10RS2, Constants.OSTYPE.WINDOWS)) {
                            if(!mach.setEfiBootOption(mach.machineInfo.secureBoot, mach.machineInfo.tpm)) {
                                m_aasdk.Log.Debug("Failed to set boot option to EFI for ${mach.name}")
                                failedMachines.add(mach)
                            } else {
                                m_aasdk.Log.Debug("Successfully set EFI boot option for ${mach.name}")
                            }
                        }
                    } catch(Exception ex) {
                        m_aasdk.Log.Error("Exception in postApplyMachineAttributes()", ex)
                        failedMachines.add(mach)
                    } finally {
                        m_aasdk.Log.syncLog()
                    }
                })
                myThreads.add(oneThread)
            }
            myThreads.each {
                it.join()
            }
            if(failedMachines.size() > 0){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "failed to set boot option on ${failedMachines.size()} machine(s).")
            }
        }
        // If we haven't gone Fatal yet, it means we succeeded *or* we had zero machines needing UEFI
        return true
    }

    //We check whether snapshot exists and all the other criteria passes before we decode whether we can store the pod or reap it.
    static boolean isPodEligibleForStorage() {
        boolean toRet = true
        if (m_aasdk.Config.loadedWithMinimumProps) {
            m_aasdk.Log.Info("Incomplete JSON properties file, not storing the pod")
            toRet &= false
        }

        ArrayList<Machine> allMachines = getMachines(true)

        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA || m_aasdk.Config.getPodType() == Constants.POD_TYPE.MVISION_EPO_AWS) {
            m_aasdk.Log.Debug("We do not want to store ${m_aasdk.Config.getPodType().id} PODs")
            toRet &= false
        }

        m_aasdk.Log.Info("count of all VMS is ${allMachines.size()}")
        if(allMachines.size() > 30) {
            m_aasdk.Log.Debug("Number of machines is more than 30 ${allMachines.size()}, we don't want to store the pod")
            toRet &= false
        }

        if(allMachines.findAll{it.getOSType() == Constants.OSTYPE.MAC}.size() > 0 ){
            m_aasdk.Log.Info("We have MAC clients, not storing the pod")
            toRet &= false
        }

        if(allMachines.any{ it.getClusterType() == null || (it.getClusterType().toUpperCase() != 'NORMAL' && it.getClusterType().toUpperCase() != 'WINARM') }){
            m_aasdk.Log.Info("We have clients on a non-standard cluster, not storing the pod")
            toRet &= false
        }

        if(allMachines.findAll{it.getRole() == Constants.ROLE_TYPE.ACTIVEDIRECTORY}.size() > 0 ){
            m_aasdk.Log.Info("We have an ActiveDirectory machine, not storing the pod")
            toRet &= false
        }

        return toRet
    }

    // This will check to see if the machines have a POSTDEPLOY snapshot.
    static boolean doRequiredSnapshotsExist(boolean isOrbitNode = false) {
        boolean toRet = true

        ArrayList<Machine> allMachines = getMachines(true)

        //#TODO:This can go away once https://jira-lvs.prod.mcafee.com:8443/browse/AUTOMATIOO-4940?filter=-2 is fixed
        allMachines.findAll { it.OSType == Constants.OSTYPE.WINDOWS }.each { oneMach ->
            if(isOrbitNode) {
                if(!oneMach.checkIfSnapshotExists(Constants.PODREUSE_SNAPSHOTNAMES.HOTSPARE.id)){
                    m_aasdk.Log.Info("There is no snapshot hotspare for VM ${oneMach.getName()}")
                    toRet &= false
                    return
                }
            } else {
                // These snapshots are created by NPS.
                if(!oneMach.checkIfSnapshotExists(Constants.PODREUSE_SNAPSHOTNAMES.POSTPROVISION.id)) {
                    m_aasdk.Log.Info("There is no snapshot postprovision for VM ${oneMach.getName()}")
                    toRet &= false
                    return
                }

                // These snapshots are created by AASDK.
                if(!oneMach.checkIfSnapshotExists(Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id)) {
                    m_aasdk.Log.Info("There is no snapshot postdeploy for VM ${oneMach.getName()}")
                    toRet &= false
                    return
                }
            }
        }
        m_aasdk.Log.Info("doPodStorageSnapshotsExist() - Windows: ${toRet}")
        if (!toRet) {
            return toRet
        }

        List<Constants.ROLE_TYPE> appliance_roles = [Constants.ROLE_TYPE.DXLBROKER, Constants.ROLE_TYPE.TIESERVER,
                                                     Constants.ROLE_TYPE.MARSERVER, Constants.ROLE_TYPE.TDMSERVER,
                                                     Constants.ROLE_TYPE.ATDSERVER, Constants.ROLE_TYPE.SIEM,
                                                     Constants.ROLE_TYPE.SWG, Constants.ROLE_TYPE.SOSERVER,Constants.ROLE_TYPE.EDRSERVER]
        allMachines.findAll { it.OSType != Constants.OSTYPE.WINDOWS }.each { oneMach ->
            if(isOrbitNode) {
                if(!oneMach.checkIfSnapshotExists(Constants.PODREUSE_SNAPSHOTNAMES.HOTSPARE.id)){
                    m_aasdk.Log.Info("There is no snapshot hotspare for VM ${oneMach.getName()}")
                    toRet &= false
                    return
                }
            } else {
                // These snapshots are created by NPS.
                if(appliance_roles.contains(oneMach.getRole())) {
                    m_aasdk.Log.Info("${oneMach.getName()} is an appliance so POSTPROVISION Snapshot may not be " +
                            "present. Skipping the check.")
                } else if(!oneMach.checkIfSnapshotExists(Constants.PODREUSE_SNAPSHOTNAMES.POSTPROVISION.id)) {
                    m_aasdk.Log.Info("There is no snapshot postprovision for VM ${oneMach.getName()}")
                    toRet &= false
                    return
                }

                // These snapshots are created by AASDK.
                if(!oneMach.checkIfSnapshotExists(Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id)) {
                    m_aasdk.Log.Info("There is no snapshot postdeploy for VM ${oneMach.getName()}")
                    toRet &= false
                    return
                }
            }
        }
        m_aasdk.Log.Info("doPodStorageSnapshotsExist(): ${toRet}")
        return toRet
    }
}
