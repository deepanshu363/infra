package com.mcafee.mis.aasdk.os.provision

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.NetworkAdapter
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.provision.vsphere.CDAVirtualMachine
import com.mcafee.mis.aasdk.os.provision.vsphere.VCenterBase
import com.mcafee.mis.aasdk.os.provision.vsphere.VSphereBase
import com.mcafee.mis.aasdk.os.remoting.SshJ

import com.vmware.vim25.*
import com.vmware.vim25.mo.*
import com.vmware.vim25.mox.VirtualMachineDeviceManager
import org.apache.commons.lang3.StringUtils

import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.nio.file.Path
import java.nio.file.Paths
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.DocumentBuilder;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.w3c.dom.Node;
import org.w3c.dom.Element;

/**
 * Provision implementation for VCenter
 */
class VSphere extends VSphereBase implements Provision {
    VSphere(Core aasdk, MachineInfo machineInfo) {
        super(aasdk, machineInfo)
    }

    VSphere(Core aasdk, MachineInfo machineInfo, String vcenterHost) {
        super(aasdk, machineInfo, vcenterHost)
    }

    VSphere(Core aasdk, MachineInfo machineInfo, String vcenterHost, String datacenterName,  String vcUsername, String vcPassword) {
        super(aasdk, machineInfo, vcenterHost, datacenterName, vcUsername, vcPassword)
    }

    boolean primeThePump(ArrayList<Machine> theMachines) {
        boolean toRet = true
        VCenterBase vc = getVCenterInstance()

        possibleTargetFolders.each { oneFolder ->
            Folder newlyCreated = vc.createFolderStructure(oneFolder)
            if(null == newlyCreated) {
                m_aasdk.Log.Error("Failed to create or find VSphere folder: ${oneFolder}")
                toRet = false
            } else {
                m_aasdk.Log.Trace("Successfully found folder: ${oneFolder}")
            }
        }
        theMachines.each { oneMach ->
            ArrayList<String> allFoldersToSearch = getBaseImageFolderPaths(oneMach.machineInfo)
            allFoldersToSearch.each {oneFolder ->
                Folder sourceFolder = vc.getFolderFromStringCheckingCache(oneFolder)
                if(null == sourceFolder) {
                    m_aasdk.Log.Error("Unable to find folder: ${oneFolder}")
                    toRet = false
                }
            }
        }
        return toRet
    }

    void createFolderStructureInVSphere() {
        getVCenterInstance().createFolderStructure(this.getFullTargetFolderPath())
    }

    boolean deletePodFolder() {
        boolean toReturn = true

        if(null != this.parentFolderForCreateDelete) {
            VCenterBase vc = getVCenterInstance()
            try {
                Folder toDelete = vc.getFolderFromStringCheckingCache(this.parentFolderForCreateDelete)
                if(null == toDelete) {
                    m_aasdk.Log.Error("Cannot find Folder: ${this.parentFolderForCreateDelete}")
                } else {
                    m_aasdk.Helper.fatalOnDenyName(toDelete.getName(), "folder")
                    ArrayList<CDAVirtualMachine> vmsToDelete = findAllVms(toDelete)
                    vmsToDelete.each {
                        m_aasdk.Helper.fatalOnDenyName(it.getName())
                        m_aasdk.Log.Info("This leftover VM will be deleted: ${it.getName()}")
                        toReturn &= vc.deleteSingleVM(it)
                    }

                    m_aasdk.Log.Info("Sleeping 5 seconds before deleting the POD folder...")
                    Thread.sleep(Constants.secondsToMilliseonds(5))

                    Task removalTask = toDelete.destroy_Task()
                    toReturn &= Task.SUCCESS == removalTask.waitForTask()
                }
            } catch(Exception e) {
                m_aasdk.Log.Trace("deletePodFolder(): Caught exception", e)
                toReturn = false
            } finally {
                vc.resetVSphereCaches()
            }
        }

        return toReturn
    }

    boolean DeletePodByNumber(String podNumber) {
        boolean toReturn = true

        if(null != podNumber) {
            VCenterBase vc = getVCenterInstance()
            try {
                String qualifiedPodFolder = "OPP-${podNumber}"
                Folder toDelete = vc.getFolderFromStringCheckingCache(qualifiedPodFolder)
                if(null == toDelete) {
                    m_aasdk.Log.Warn("Cannot find OnPrem Folder: ${qualifiedPodFolder}")
                    qualifiedPodFolder = "CTE-${podNumber}"
                    toDelete = vc.getFolderFromStringCheckingCache(qualifiedPodFolder)
                }
                if(null == toDelete) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Unable to find Cloud Folder: ${qualifiedPodFolder}")
                } else {
                    m_aasdk.Helper.fatalOnDenyName(toDelete.getName(), "folder")
                    ArrayList<Thread> myThreads = new ArrayList<Thread>()

                    ArrayList<String> myErrors = new ArrayList<String>()
                    final Object messageLock = new Object()

                    ArrayList<CDAVirtualMachine> vmsToDelete = findAllVms(toDelete)

                    vmsToDelete.each {mach ->
                        Thread oneThread = Thread.start(mach.getName(), {
                            try {
                                m_aasdk.Log.Info("This VM will be deleted: ${mach.getName()}")
                                m_aasdk.Helper.fatalOnDenyName(mach.getName())
                                if(!vc.deleteSingleVM(mach)) {
                                    synchronized(messageLock) {
                                        String errMsg = "${mach.getName()} failed to get deleted..."
                                        myErrors.add(errMsg)
                                    }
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

                    if(myErrors.size() > 0) {
                        toReturn = false
                        myErrors.each {
                            m_aasdk.Log.Error(it)
                        }
                    } else {
                        //m_aasdk.Log.Info("Sleeping 1 seconds before deleting the POD folder...")
                        //Thread.sleep(Constants.secondsToMilliseonds(3))

                        m_aasdk.Log.Info("Deleting POD folder")
                        Task removalTask = toDelete.destroy_Task()
                        toReturn &= Task.SUCCESS == removalTask.waitForTask()
                    }
                }
            } catch(Exception e) {
                m_aasdk.Log.Error(e.toString())
            } finally {
                vc.resetVSphereCaches()
            }
        }

        return toReturn
    }

    static ArrayList<String> findAllVmNamesInFolder(Folder folder) {
        ArrayList<CDAVirtualMachine> toRet = findAllVms(folder)
        return toRet.collect{it.getName()}
    }

    void setVSphereUrl(URL newUrl) {
        m_vcUrl = newUrl
        //resetVSphereCaches()
        //m_serviceInstance = null
    }

    boolean isValid() {
        return (getVmObject() != null)
    }

/**
 * Restart the m_machineInfo
 * @return
 */
    @Override
    boolean reboot() {
        return rebootSingleVm(getVmObject())
    }

    static boolean rebootSingleVm(CDAVirtualMachine theVM) {
        int attempts = 0
        int retries = 3

        boolean wasSuccessful = false

        if(theVM instanceof CDAVirtualMachine) {
            while(!wasSuccessful && attempts < retries) {
                String timingName = "Reboot ViaVsphere ${theVM.name} Attempt${attempts+1}"
                m_aasdk.Log.StartTiming(timingName)
                try {
                    theVM.rebootGuest()
                    Thread.sleep(Constants.secondsToMilliseonds(10))
                    wasSuccessful = waitForGuestOperationsReady(theVM, 600)
                } catch(Exception e) {
                    attempts++
                    m_aasdk.Log.Warn("Exception rebooting guest (${e}). Sleeping 10 seconds then trying again for the ${attempts} time...")
                    Thread.sleep(Constants.secondsToMilliseonds(10))
                } finally {
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("Reboot ViaVsphere", timingName, wasSuccessful, null, null, theVM.name)
                }
            }
        }
        if(!wasSuccessful) {
            m_aasdk.Log.Error("We were never able to reboot the guest...")
        }
        return wasSuccessful
    }

    @Override
    boolean resetHard() {
        resetSingleVm(getVmObject())
    }

    static boolean resetSingleVm(CDAVirtualMachine theVM) {
        int attempts = 0
        int retries = 3

        boolean wasSuccessful = false

        if(theVM.name.toUpperCase().contains("SWG")){
            m_aasdk.Log.Info("We dont want to reset this SWG VM")
            return true
        }

        if(theVM instanceof CDAVirtualMachine) {
            m_aasdk.Log.Info("theVM: ${theVM}")

            m_aasdk.Log.Info("We are going to reset VM: ${theVM.name}")
            while(!wasSuccessful && attempts < retries) {
                String timingName = "ResetHard ${theVM.name} Attempt${attempts+1}"
                m_aasdk.Log.StartTiming(timingName)
                try {
                    Task task = theVM.resetVM_Task()
                    String result = task.waitForTask()
                    m_aasdk.Log.Trace("Result of resetVM_Task == ${result}")
                    if (Task.SUCCESS != result) {
                        m_aasdk.Log.Error("Could not reset VM '${theVM.name}' task result = ${result}")
                    }
                    wasSuccessful = (Task.SUCCESS == result)
                } catch(Exception e) {
                    m_aasdk.Log.Warn("Exception resetting guest (${e}). Sleeping 10 seconds then trying again for the ${attempts} time...")
                    Thread.sleep(Constants.secondsToMilliseonds(10))
                } finally {
                    attempts ++
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("ResetHard", timingName, wasSuccessful, null, null, theVM.name)
                }
            }
        }
        if(!wasSuccessful) {
            m_aasdk.Log.Error("We were never able to reset the guest...")
        }
        return wasSuccessful
    }

    @Override
    boolean shutdown() {
        return shutdownEx(true)
    }

    @Override
    boolean shutdownAsync() {
        return shutdownEx(false)
    }

    private boolean shutdownEx(boolean waitForShutdown = true) {
        return _shutdownEx(getVmObject(), waitForShutdown)
    }

    private static boolean _shutdownEx(CDAVirtualMachine theVM, boolean waitForShutdown = true) {
        int attempts = 1
        boolean toRet = false
        int maxTimeout = Constants.secondsToMilliseonds(180)
        int sleepIntervalMS = Constants.secondsToMilliseonds(10)

        if(theVM.name.toUpperCase().contains("SWG")){
            m_aasdk.Log.Info("We dont want to shutdown this SWG VM")
            return true
        }

        if (theVM instanceof CDAVirtualMachine) {
            m_aasdk.Log.Info("shutdownEx(): ${theVM.name}")
            while (isSingleVmPoweredOn(theVM) && attempts < 5) {
                int elapsedMS = 0
                m_aasdk.Log.Debug("shutdownEx(): VM is still powered on ${theVM.name}. Shutdown attempt ${attempts}")
                try {
                    theVM.shutdownGuest()
                    if(waitForShutdown) {
                        while(isSingleVmPoweredOn(theVM) && elapsedMS <= maxTimeout) {
                            Thread.sleep(sleepIntervalMS)
                            elapsedMS += sleepIntervalMS
                        }
                        if(elapsedMS > maxTimeout && isSingleVmPoweredOn(theVM)) {
                            m_aasdk.Log.Error("shutdownEx(): VM ${theVM.name} did not indicate powered off in ${maxTimeout} ms")
                        }
                    } else {
                        m_aasdk.Log.Info("shutdownEx(): Shutdown Async. Returning...")
                        toRet = true
                    }
                } catch (Exception e) {
                    VirtualMachineRuntimeInfo vmri = (VirtualMachineRuntimeInfo) theVM.getRuntime()
                    if(vmri.getPowerState() == VirtualMachinePowerState.poweredOff) {
                        m_aasdk.Log.Warn("shutdownEx(): Exception was thrown for ${theVM.name} But the machine is already PoweredOff.  It's all good.")
                        toRet = true
                    } else {
                        m_aasdk.Log.Error("shutdownEx(): Exception was thrown for ${theVM.name}: " + e.getMessage())
                        if(e.getMessage().toLowerCase().contains("vmware tools is not running")) {
                            m_aasdk.Log.Trace("shutdownEx(): VMTools are not running. Asking for power state again.")
                            toRet = !isSingleVmPoweredOn(theVM)
                        }
                    }
                }
                if(!toRet) {
                    m_aasdk.Log.Debug("shutdownEx(): Sleeping for 15 seconds before trying again")
                    Thread.sleep(15000)
                }
                attempts++
            }
            // Check the powerState one last time before admitting defeat
            if(!toRet) {
                m_aasdk.Log.Debug("shutdownEx(): Checking powerState one last time...")
                VirtualMachineRuntimeInfo vmri = (VirtualMachineRuntimeInfo) theVM.getRuntime()
                if(vmri.getPowerState() == VirtualMachinePowerState.poweredOff) {
                    m_aasdk.Log.Trace("shutdownEx(): The last ditch powerState check paid off! The machine is poweredOff! ${theVM.name}")
                    toRet = true
                }
            }
        } else {
            m_aasdk.Log.Error("shutdownEx(): VM object is null")
        }

        return toRet
    }

/**
 * Power on the VM if not already powered on.
 * @return
 */
    @Override
    boolean powerOn(boolean checkPowerstateFirst, boolean resetIfNotReady) {
        return powerOnSingleVm(getVmObject(), true, checkPowerstateFirst, resetIfNotReady)
    }

    @Override
    boolean powerOnAsync(boolean checkPowerstateFirst) {
        return powerOnSingleVm(getVmObject(), false, checkPowerstateFirst)
    }

    boolean restartNIC(){
        boolean result = disconnectNetworkCard()
        if(result){
            result = connectNetworkCard()
        }
        return result
    }

/**
 * Power off the VM.  This is *not* graceful... and equivalent to 'pulling the plug'
 * @return
 */
    @Override
    /* This powers the VM off immediately.  This is *not* graceful. */
    boolean powerOff() {
        return powerOffSingleVmEx(getVmObject())
    }

/**
 * Determines if the VM is powered on or not.
 * @return boolean
 */
    @Override
    boolean isPoweredOn() {
        return isSingleVmPoweredOn(getVmObject())
    }

    boolean isIdle() {
        if(isValid()) {
            try {
                int cpuUsage = getVmObject().getSummary().getQuickStats().overallCpuUsage
                m_aasdk.Log.Trace("cpuUsage: ${cpuUsage}")
                if(cpuUsage >= 0 && cpuUsage <= 500) {
                    m_aasdk.Log.Trace("isIdle: true")
                    return true
                }
            } catch (Exception ex) {
                m_aasdk.Log.Trace("Exception in isIdle(): ${ex}")
            }
        }
        m_aasdk.Log.Trace("isIdle: false")
        return false
    }

/**
 * Synchronously clone a VM
 * @return
 */
    @Override
    boolean provision() {
        boolean overallStatus = false
        int retries = 3
        int attempts = 0
        boolean loopSuccess = false
        while (attempts < retries && !loopSuccess) {
            loopSuccess = _cloneVm(getFullTargetFolderPath())
            loopSuccess &= this.wasCloneSuccessful()
            m_aasdk.Log.Trace("wasCloneSuccessful() loopSuccess: ${loopSuccess}")
            if(Constants.OSTYPE.LINUX == m_machineInfo.os_type) {
                this.vmObject = null
                loopSuccess &= this.connectNetworkCard()
                m_aasdk.Log.Trace("connectNetworkCard() loopSuccess: ${loopSuccess}")
            }
            if(Constants.POD_TYPE.ORBIT_NODE == m_aasdk.Config.getPodType()) {
                setCustomAttribute("jobGuid", m_aasdk.Config.getJobGuid())
                setCustomAttribute("productName", m_aasdk.Config.getOrbitProductName())
            }
            setCustomAttribute("imageVersion", m_machineInfo.imageVersion)
            //Add USB drive here so we don't have to power off and power on the VM
            if(m_machineInfo.usbDiskSizeGB > 0 && Constants.ROLE_TYPE.CLIENT == m_machineInfo.getRole() && m_machineInfo.getOs_type()!= Constants.OSTYPE.LINUX) {
                if(!addUsbDrive()) {
                    m_aasdk.Log.Error("Failed to add USB drive to ${m_machineInfo.name}")
                    overallStatus = false
                }
            }
            loopSuccess &= this.powerOnAsync(false)
            m_aasdk.Log.Trace("powerOnAsync() loopSuccess: ${loopSuccess}")
            if (loopSuccess) {
                overallStatus = true
            } else {
                m_aasdk.Log.Warn("Failed to clone VM retry: ${attempts}")
                try {
                    this.delete()
                    //loopStatus = true
                } catch(Exception ex) {
                    m_aasdk.Log.Trace(ex.message)
                }
                attempts++
            }
        }
        m_aasdk.Log.Trace("overallStatus: ${overallStatus}")
        return overallStatus
    }

    String attachDiskToAnotherVM(String targetMachineName, String sourceDiskName) {
        if(null == sourceDiskName) {
            m_aasdk.Log.Error("Invalid argument: sourceDiskName=null")
            return null
        }
        if(null == targetMachineName) {
            m_aasdk.Log.Error("Invalid argument: targetMachineName=null")
            return null
        }

        m_aasdk.Log.Trace("Calling findVm() from attachDiskToAnotherVM()")
        CDAVirtualMachine targetVmObject = getVCenterInstance().findVm(getFullTargetFolderPath(), targetMachineName)
        if(null == targetVmObject) {
            m_aasdk.Log.Error("Unable to find Target VM ${targetMachineName}")
            return null
        }
        if(this.isPoweredOn()) {
            m_aasdk.Log.Warn("Source VM was running... did not attach disk to target: ${targetMachineName}")
            return null
        }

        VirtualDisk theDisk = getDiskByName(sourceDiskName)
        if (theDisk == null) {
            m_aasdk.Log.Error("VM ${this.m_machineInfo.name} does not have disk: ${sourceDiskName}")
            return null
        }
        VirtualDeviceConfigSpec vdcs = new VirtualDeviceConfigSpec()
        theDisk.setKey(-1)
        theDisk.setUnitNumber(-1)
        vdcs.setDevice(theDisk)
        vdcs.setOperation(VirtualDeviceConfigSpecOperation.add)
        VirtualMachineConfigSpec vmcs = new VirtualMachineConfigSpec()
        vmcs.setDeviceChange(vdcs)
        //Task task = vm.reconfigVM_Task(vmcs)

        m_aasdk.Log.Info("Reconfiguring ${targetMachineName} with disk ${theDisk.getDiskObjectId()} from ${this.m_machineInfo.name}")
        m_aasdk.Log.Info("Disk Label: ${theDisk.getDeviceInfo().getLabel()}  Disk Summary: ${theDisk.getDeviceInfo().getSummary()}")

        //CDAVirtualMachine targetVmObject = findVm(this.target_folder, targetMachineName)
        Task addingDiskTask = targetVmObject.reconfigVM_Task(vmcs)
        String ret = addingDiskTask.waitForTask()
        m_aasdk.Log.Trace("Reconfig task status: ${ret}")

        if(ret.toString().toLowerCase() == "success") {
            VirtualDeviceBackingInfo vdbi = theDisk.getBacking()
            return ((VirtualDeviceFileBackingInfo) vdbi).getFileName()
            //return theDisk.getDiskObjectId()
        }
        return null
    }

    String getDiskLabelByFileName(String fileName) {
        String diskName = null

        m_aasdk.Log.Trace("Calling findVm() from getDiskLabelByFileName()")
        CDAVirtualMachine targetVmObject = getVCenterInstance().findVm(getFullTargetFolderPath(), this.m_machineInfo.getName())
        if(null == targetVmObject) {
            m_aasdk.Log.Warn("Unable to find VM ${this.m_machineInfo.getName()}")
            return null
        }

        VirtualDevice[] devices = getDevices(targetVmObject)

        for (int i = 0; devices != null && i < devices.length; i++) {
            VirtualDeviceBackingInfo vdbi = devices[i].getBacking()
            if (devices[i] instanceof VirtualDisk && vdbi instanceof VirtualDeviceFileBackingInfo) {
                VirtualDisk theDisk = (VirtualDisk) devices[i]
                //println fileName + "* *" + ((VirtualDeviceFileBackingInfo) vdbi).getFileName()
                if(((VirtualDeviceFileBackingInfo) vdbi).getFileName().contains(fileName)) {
                    diskName = theDisk.getDeviceInfo().getLabel()
                }
            }
        }
        return diskName
    }

    private VirtualDisk getDiskByName(String diskName) {
        VirtualDisk theDisk = null
        try {
            ArrayList<VirtualDevice> theDevices = getDevices(this.getVmObject())
            for(int i = 0; theDevices != null && i < theDevices.size(); i++) {
                if(theDevices[i].getDeviceInfo().getLabel() == diskName) {
                    theDisk = (VirtualDisk) theDevices[i]
                }
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("getDiskByName() throw Exception: ${ex.message}")
        }
        return theDisk
    }

    boolean removeDiskFromVM(String diskName) {
        m_aasdk.Log.Info("Reconfiguring ${this.getVmObject().name} to remove disk: ${diskName}")
        VirtualDisk theDiskToRemove = getDiskByName(diskName)

        if(theDiskToRemove == null) {
            m_aasdk.Log.Info("VM ${this.m_machineInfo.name} does not have disk to remove: ${diskName}")
            return true
        }
        //theDisk.setCapacityInKB(Long.parseLong(diskSize)*1024*1024);
        VirtualDeviceConfigSpec vdcsRemove = new VirtualDeviceConfigSpec()
        //theDiskToRemove.setKey(-1)
        //theDiskToRemove.setUnitNumber(-1)
        vdcsRemove.setDevice(theDiskToRemove)
        vdcsRemove.setOperation(VirtualDeviceConfigSpecOperation.remove)

        VirtualMachineConfigSpec vmcsToRemove = new VirtualMachineConfigSpec()
        //vmcs.setDeviceChange(new VirtualDeviceConfigSpec[]{vdcs})
        vmcsToRemove.setDeviceChange(vdcsRemove)
        Task removingDiskTask = this.getVmObject().reconfigVM_Task(vmcsToRemove)
        String res = removingDiskTask.waitForTask()
        if(Task.SUCCESS != res) {
            m_aasdk.Log.Error("Failed to remove disk the first time. Sleep 5 seconds and try again.")
            Thread.sleep(5000)
            removingDiskTask = this.getVmObject().reconfigVM_Task(vmcsToRemove)
            res = removingDiskTask.waitForTask()
            if(Task.SUCCESS != res) {
                m_aasdk.Log.Error("Failed to remove disk the second time.  Giving up.")
                return false
            }
        }

        return true
    }

    public int checkIfVMExists() {
        return checkIfVMExistsEx()
    }

    /**
     * Check if a VM exists in VSphere
     * @return -1 if we were unable ask vSphere<br>
     *          0 if the VM does not exist<br>
     *          1 if the VM exists<br>
     */
    private int checkIfVMExistsEx() {
        if(null == getServiceInstance()) {
            return -1
        }
        //Let's check if vm exists
        CDAVirtualMachine alreadyExisting = this.getVmObject()
        if(alreadyExisting != null && alreadyExisting instanceof CDAVirtualMachine) {
            m_aasdk.Log.Warn("checkIfVMExistsEx(): VM exists ${this.m_machineInfo.getName()}")
            return 1
        }
        return 0
    }

/**
 * Remove a VM from ESX
 * @return
 */
    boolean delete() {
        return deleteEx(getVmObject())
    }

    private boolean deleteEx(CDAVirtualMachine theVm) {
        boolean toRet = getVCenterInstance().deleteSingleVM(theVm)
        if(!toRet) {
            if(null != getServiceInstance() && null == theVm) {
                m_aasdk.Log.Trace("ServiceInstance is alive but VM does not exist. Assuming VM has been deleted.")
                toRet = true
            }
        }
        return toRet
    }

    // This method is useful after cloning a VM that included customization of the OS.  The
    // method will not return until either a customization succeeded/failed event occurs or
    // we timeout.
    //
/**
 * When cloning a VM, wait for the OS Customization to finish. This will only let us know about
 * completion, not success or failure.
 * @param timeout
 * @return
 */
    boolean waitForCustomizationToFinish(long timeoutSeconds = 1000)
    {
        if(this.m_machineInfo.os_version == Constants.OSVERSION.WINXP
            || this.m_machineInfo.os_version == Constants.OSVERSION.WIN2K3) {
            timeoutSeconds = 1200
        }
        long timeout = timeoutSeconds * 1000
        long sleep_length = 15000

        CDAVirtualMachine theVM = getVmObject()
        if(theVM instanceof CDAVirtualMachine) {
            m_aasdk.Log.Info("Waiting for VM '${theVM.name}' Guest Customization... (${timeoutSeconds} seconds)")
            // MLOS, Amazon linux, OPSUSE, KALI and Fedora OS customization is not supported.
            if(Constants.OSTYPE.MAC == this.m_machineInfo.os_type ||
                    this.m_machineInfo.os_version.id.contains("MLOS")||
                    this.m_machineInfo.os_version.id.contains("FED") ||
                    this.m_machineInfo.os_version.id.contains("OPSUSE") ||
                    this.m_machineInfo.os_version.id.contains("AMZ") ||
                    this.m_machineInfo.os_version.id.contains("KALI") ||
                    this.m_machineInfo.os_version.id.contains("MINT21X") ||
                    this.m_machineInfo.os_version.id.contains("FBSD13X") ||
                    this.m_machineInfo.os_version.id.contains("SLOS") ||
                    this.m_machineInfo.os_version.id.contains("FBSD10X") ||
                    this.m_machineInfo.os_version.id.contains("FBSD11X") ||
                    this.m_machineInfo.os_version.id.contains("FBSD12X") ||
                    this.m_machineInfo.os_version.id.contains("FBSD14X") ||
                    (this.m_machineInfo.os_type == Constants.OSTYPE.LINUX && m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE))
            {
                m_aasdk.Log.Info("We're waiting for a MAC\\MLOS\\Fedora\\OPSUSE\\Amazonlinux... so sleep a bit and come back")
                Thread.sleep(5000)
                return true
            }

            EventManager evm = getServiceInstance().getEventManager()
            EventFilterSpec f = new EventFilterSpec()
            EventFilterSpecByEntity efs = new EventFilterSpecByEntity()
            efs.setEntity(theVM.getMOR())
            efs.setRecursion(EventFilterSpecRecursionOption.self)
            f.setEntity(efs)

            boolean succeeded = false
            boolean failed = false
            while (!succeeded && !failed && timeout > 0) {
                try {
                    Event[] events = evm.queryEvents(f)
                    for(Event event in events) {
                        if(event instanceof CustomizationSucceeded) {
                            m_aasdk.Log.Trace("CustomizationSucceeded")
                            succeeded = true
                        } else if(event instanceof CustomizationFailed) {
                            m_aasdk.Log.Trace("CustomizationFailed")
                            failed = true
                        } else if(event instanceof CustomizationUnknownFailure) {
                            m_aasdk.Log.Trace("CustomizationUnknownFailure")
                            failed = true
                        }
                    }
                } catch (Exception ex) {
                    m_aasdk.Log.Trace("Exception during waitForCustomizationToFinish()", ex)
                }
                if (!succeeded && !failed) {
                    //if(timeout <= 3*60*1000) {
                    m_aasdk.Log.Info("VM '${theVM.name}' customization not finished. Waiting ${sleep_length/1000} seconds... (${timeout/1000})")
                    //}
                    Thread.sleep(sleep_length)
                    timeout -= sleep_length
                }
            }

            if (failed) {
                m_aasdk.Log.Error("Guest VM '${theVM.name}' customization failed")
                return false
            } else if (timeout <= 0) {
                m_aasdk.Log.Error("Guest VM '${theVM.name}' timeout waiting for customization completion")
                return false
            }

            m_aasdk.Log.Info("VM '${theVM.name}' customization should be finished now...")
            return true
        } else {
            m_aasdk.Log.Error("waitForCustomizationToFinish(): VM object is null")
            return false
        }
    }


    private boolean checkNetworkCard() {
        m_aasdk.Log.Info("Checking that the network card is connected...")
        return setNetworkCardStatus(getVmObject(), true, true, true)
    }

    boolean disconnectNetworkCard() {
        m_aasdk.Log.Info("Disconnecting the network card...")
        return setNetworkCardStatus(getVmObject(), false, false, true)
    }

    String getCustomAttribute(String key) {
        String toRet = null
        try {
            CDAVirtualMachine theVM = getVmObject()
            if(null != theVM) {
                toRet = theVM.getCustomAttribute(key)
            }
        } catch (Exception ex) {
            m_aasdk.Log.Trace("Exception during getCustomAttribute():", ex)
        }
        return toRet
    }

    void setCustomAttribute(String key, String value) {
        try {
            CDAVirtualMachine theVM = getVmObject()
            if(null != theVM && !StringUtils.isEmpty(key) && null != value) {
                theVM.setCustomValue(key, value)
            }
        } catch (Exception ex) {
            m_aasdk.Log.Trace("Exception during setCustomAttribute():", ex)
        }
    }

    boolean connectNetworkCard() {
        m_aasdk.Log.Info("Connecting the network card...")
        return setNetworkCardStatus(getVmObject(), true, true, true)
    }

    boolean setNetworkCardStatus(CDAVirtualMachine theVM, boolean connected, boolean startConnected, boolean guestControllable) {
        m_aasdk.Log.Info("Setting network card: connected=${connected} startConnected=${startConnected} guestControllable=${guestControllable}")
        VirtualEthernetCard theAttachedCard

        if(null != theVM) {
            getDevices(theVM).each {
                if(it instanceof VirtualEthernetCard) {
                    theAttachedCard = (VirtualEthernetCard) it
                }
            }
        }
        if(null == theAttachedCard) {
            m_aasdk.Log.Warn("Unable to find attached Network Card")
            return false
        }

        m_aasdk.Log.Debug("Current network card settings:")
        m_aasdk.Log.Trace("start: ${theAttachedCard.connectable.startConnected}")
        m_aasdk.Log.Trace("conn:  ${theAttachedCard.connectable.connected}")
        m_aasdk.Log.Trace("guest: ${theAttachedCard.connectable.allowGuestControl}")

        if(theAttachedCard.connectable.startConnected != startConnected ||
                theAttachedCard.connectable.connected != connected ||
        theAttachedCard.connectable.allowGuestControl != guestControllable) {
            m_aasdk.Log.Debug("Network card is not attached correctly... fix it.")

            VirtualMachineConfigSpec configSpec = new VirtualMachineConfigSpec()
            VirtualDeviceConfigSpec deviceSpec = new VirtualDeviceConfigSpec()

            deviceSpec.operation = VirtualDeviceConfigSpecOperation.edit
            theAttachedCard.wakeOnLanEnabled = true
            theAttachedCard.connectable.startConnected = startConnected
            theAttachedCard.connectable.connected = connected
            theAttachedCard.connectable.allowGuestControl = guestControllable
            deviceSpec.device = theAttachedCard

            configSpec.deviceChange = deviceSpec

            Task reconfigTask = theVM.reconfigVM_Task(configSpec)
            String res = waitForTaskAndCatch(reconfigTask)
            m_aasdk.Log.Trace("setNetworkCardStatus(): ${res}")
            return 'success' == res
        }
        return true
    }

    //
    // This method is useful after cloning a VM that included customization of the OS.  Simply
    // look for the customization succeeded/failed event occurs and return the result.
    //


/**
 * Determine if we can successfully clone the VM requested. This required the source VM to exist,
 * and the target VM to *not* exist.
 * @return
 */
    boolean isCloneable() {
        m_aasdk.Log.Trace("isCloneable(): Begin")
        CDAVirtualMachine alreadyExisting = getVmObject(false)
        if(alreadyExisting instanceof CDAVirtualMachine && alreadyExisting != null) {
            m_aasdk.Log.Warn("isCloneable(): False. Target VM already exists")
            return false
        } else {
            if(null != m_machineInfo.masterVM && m_machineInfo.masterVM == "iso") {
                m_aasdk.Log.Debug("isCloneable(): True. Machine is provisioned with an ISO")
                return true
            }

            m_aasdk.Log.Trace("Calling getCloneSourceVmObjectSchemaV3() from isCloneable()")
            CDAVirtualMachine ret = getCloneSourceVmObjectSchemaV3()
            if(ret instanceof CDAVirtualMachine && ret != null) {
                if(isSingleVmPoweredOn(ret)) {
                    m_aasdk.Log.Error("isCloneable(): False. Source VM exists but is currently powered on!")
                    return false
                }
                m_aasdk.Log.Debug("isCloneable(): True")
                return true
            } else {
                m_aasdk.Log.Error("isCloneable(): False. Source VM does not exist.")
                return false
            }
        }
    }

/**
 *
 * @return
 */

    boolean renameVirtualMachine(String newName) {
        CDAVirtualMachine alreadyExisting = getVmObject()
        return _renameVm(alreadyExisting, newName)
    }

    boolean waitForGuestOperationsReady(long timeoutSeconds = 600) {
        return waitForGuestOperationsReady(getVmObject(), timeoutSeconds)
    }

    static boolean waitForGuestOperationsReady(CDAVirtualMachine theVM, long timeoutSeconds = 600) {
        long timeoutMS = Constants.secondsToMilliseonds(timeoutSeconds)
        long sleepLengthMS = Constants.secondsToMilliseonds(15)
        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            sleepLengthMS = Constants.secondsToMilliseonds(5)
        }
        long elapsedMS = 0

        //not waiting for guest operations to return as true if VM is an swg appliance
        if(theVM instanceof CDAVirtualMachine && !theVM.name.toUpperCase().contains("SWG")) {
            m_aasdk.Log.Info("Waiting for VM '${theVM.name}' Guest Operations... (${timeoutSeconds} seconds)")
            boolean guestOpsReady = getGuestInfo(theVM).getGuestOperationsReady()
            boolean toolsRunning = guestToolsAreRunning(theVM)
            while((!guestOpsReady || !toolsRunning) && elapsedMS < timeoutMS) {
                m_aasdk.Log.Info("VM '${theVM.name}' Guest Operations are not ready. Waiting ${Constants.millisecondsToSeconds(sleepLengthMS)} seconds... (${Constants.millisecondsToSeconds(elapsedMS)})")
                Thread.sleep(sleepLengthMS)
                elapsedMS += sleepLengthMS
                guestOpsReady = getGuestInfo(theVM).getGuestOperationsReady()
                toolsRunning = guestToolsAreRunning(theVM)
            }

            if(!guestOpsReady) {
                m_aasdk.Log.Warn("Exceeded timeout waiting for VMTools Operations Ready")
                return guestOpsReady
            }
            m_aasdk.Log.Info("VM '${theVM.name}' Guest Operations should be ready now...")
            return true
        }
        m_aasdk.Log.Warn("waitForGuestOperationsReady(): VM object is null")
        return false
    }

/**
 * Get the IPv4 Address of the VM
 * With all the private network changes, not sure how useful this function will be anymore. Just because we get an ip from vsphere doesn't mean we can reach it.
 * @param timeout The maximum amount of time to wait (in seconds) for the IP Address
 * @return
 */
    @Override
    String getIpAddress(long timeout) {
        if(getVmObject() != null && isSingleVmPoweredOn(getVmObject())) {
            if(m_machineInfo.getIpStack() == Constants.IPSTACK.IPv6){
                return getSingleVmIpv6Address(getVmObject(), timeout)
            } else {
                return getSingleVmIpv4Address(getVmObject(), timeout)
            }
        } else {
            return null
        }
    }

    @Override
    ArrayList<String> getIpAddresses() {
        return getAllVmIpAddresses(getVmObject())
    }

    @Override
    ArrayList<NetworkAdapter> getNetworkAdapters() {
        if(getVmObject() != null) {
            return getAllNetworkAdapters(getVmObject())
        } else {
            return null
        }
    }

    @Override
    String getName() {
        return this.m_machineInfo.name.toString()
    }

    Integer getCPUs() {
        return this.m_machineInfo.cpus
    }

    Integer getMemory() {
        return this.m_machineInfo.memory
    }

    Integer getDiskSizeGB() {
        return this.m_machineInfo.diskSizeGB
    }

    long startProgramInGuest(Map mapProgramSpec, int retries = 5, int sleepMilliseconds = 5000) {
        return startProgramInGuest(getVmObject(), mapProgramSpec, retries, sleepMilliseconds)
    }

    public void deleteDirectoryInGuest(String userName, String password, String directoryPath, boolean recursive) {
        NamePasswordAuthentication namePassAuth = setNamePasswordAuthentication(userName, password)
        GuestOperationsManager guestOpManger = getServiceInstance().getGuestOperationsManager()
        GuestFileManager fileManagerRef = guestOpManger.getFileManager(getVmObject())
        fileManagerRef.deleteDirectoryInGuest(namePassAuth, directoryPath, recursive)
    }

    public boolean findFileInGuest(String userName, String password, String fileOrDirectoryPath) {
        String dirPath, fileName
        if(m_machineInfo.getOs_type() == Constants.OSTYPE.WINDOWS) {
            int lastIndex = fileOrDirectoryPath.lastIndexOf('\\')
            if (lastIndex >= 0) {
                dirPath = fileOrDirectoryPath.substring(0, lastIndex)
                fileName = fileOrDirectoryPath.substring(lastIndex + 1)
            } else {
                throw new Exception("findFileInGuest: No path provided")
            }
        } else {
            // Assume Linux/Unix style (forward slashes)
            int lastIndex = fileOrDirectoryPath.lastIndexOf('/')
            if (lastIndex >= 0) {
                dirPath = fileOrDirectoryPath.substring(0, lastIndex)
                fileName = fileOrDirectoryPath.substring(lastIndex + 1)
            } else {
                throw new Exception("findFileInGuest: No path provided")
            }
        }
        return findFileInGuest(userName,password,dirPath, fileName)
    }

    public boolean findFileInGuest(String userName, String password, String directoryPath, String fileOrDirectoryName) {
        NamePasswordAuthentication namePassAuth = setNamePasswordAuthentication(userName, password)
        GuestOperationsManager guestOpManger = getServiceInstance().getGuestOperationsManager()
        GuestFileManager fileManagerRef = guestOpManger.getFileManager(getVmObject())
        GuestListFileInfo filesInDir = fileManagerRef.listFilesInGuest(namePassAuth, directoryPath, 0, 50, ".*")
        boolean found = false
        filesInDir.files.each {
            if(it.path == fileOrDirectoryName) {
                found = true
            }
        }
        return found
    }

    int getExitCode(long process, String userName, String password) {
        return getExitCode(getVmObject(), process, userName, password)
    }

    int getExitCodeEx(long process, String userName, String password) {
        return getExitCodeEx(getVmObject(), process, userName, password)
    }

    boolean createVmFromScratch(String localIsoPath) {
        String vmName = this.m_machineInfo.getName()
        Constants.OSTYPE osType = this.m_machineInfo.os_type
        long memorySizeMB = this.m_machineInfo.getMemory()
        int cpuCount = this.m_machineInfo.getCpus()
        long diskSizeGb = this.m_machineInfo.getDiskSizeGB()
        Boolean nestedVM = this.m_machineInfo.getNestedVM()
        if (diskSizeGb == 0) {
            diskSizeGb = 20 + Math.round(memorySizeMB / 1024)
        }
        String guestOsId = "other26xLinux64Guest"
        return createVmFromScratch(vmName, osType, memorySizeMB, cpuCount, diskSizeGb, guestOsId, localIsoPath, nestedVM)
    }

    boolean createVmFromScratch(String vmName, Constants.OSTYPE osType, long memorySizeMB, int cpuCount, long diskSizeGb, String guestOsId, String localIsoPath, Boolean nestedVM) {
        long diskSizeKB = diskSizeGb * 1024 * 1024

        VCenterBase vc = getVCenterInstance()
        String diskMode = "persistent"
        String datastoreName = m_aasdk.getConfig().getDatastoreName(m_machineInfo.datastoreId)
        String clusterName = m_aasdk.getConfig().getClusterName(m_machineInfo.clusterId)
        ComputeResource cr = vc.getComputeResource(clusterName)

        Datastore theDatastore
        if(null != datastoreName){
            theDatastore = vc.getDatastore(datastoreName)
        } else {
            m_aasdk.Log.Error("createVmFromScratch() - datastoreName is null")
            return false
        }

        // create vm config spec
        VirtualMachineConfigSpec vmSpec = new VirtualMachineConfigSpec()
        vmSpec.setName(vmName)
        vmSpec.setAnnotation("VirtualMachine Annotation")
        vmSpec.setMemoryMB(memorySizeMB)
        vmSpec.setNumCPUs(cpuCount)
        vmSpec.setNumCoresPerSocket(cpuCount)
        vmSpec.setGuestId(guestOsId)
        vmSpec.setNestedHVEnabled(nestedVM)

        String isoFilename = new File(localIsoPath).toPath().getFileName().toString()
        String datastoreIsoPath = "[${datastoreName}] ${vmName}-iso/${isoFilename}"
        m_aasdk.Log.Trace("datastoreIsoPath: ${datastoreIsoPath}")

        // create virtual devices
        int cKey = 1000
        VirtualDeviceConfigSpec scsiSpec = createScsiSpec(cKey)
        if(guestOsId.toLowerCase().contains("windows")) {
            scsiSpec = createScsiSasSpec(cKey)
        }
        VirtualDeviceConfigSpec diskSpec = createDiskSpec(datastoreName, cKey, diskSizeKB, diskMode, 0 , 0, m_machineInfo.role)
        VirtualDeviceConfigSpec cdSpec = createIsoSpec(cr, theDatastore, datastoreIsoPath)

        if (vmName.toUpperCase().contains("SIEM")) {
            vmSpec.setNumCPUs(cpuCount)
            if ( cpuCount >= 2) {
                vmSpec.setNumCoresPerSocket((int) (cpuCount / 2))
            }
        }

        if (vmName.toUpperCase().contains("SWG")) {
            vmSpec.setNumCPUs(cpuCount)
            if ( cpuCount >= 2) {
                vmSpec.setNumCoresPerSocket((int) (cpuCount / 2))
            }
        }
        VirtualDeviceConfigSpec[] configs = [scsiSpec, diskSpec, cdSpec]

        // Check if Kernel Debugging is enabled to to add an extra NIC
        VirtualDeviceConfigSpec kernalDebug = tryGetKernalDebugNicSpec(m_machineInfo)
        if(kernalDebug != null) {
            configs += kernalDebug
        }

        ArrayList<VirtualDeviceConfigSpec> nicSpecs = getAllNicSpecsForMachine(null, m_machineInfo, true)
        configs += nicSpecs

        if (m_machineInfo.cpuAllocationLimit != -1) {
            ResourceAllocationInfo cpuResourceAllocInfo = new ResourceAllocationInfo()
            cpuResourceAllocInfo.limit = m_machineInfo.cpuAllocationLimit
            vmSpec.setCpuAllocation(cpuResourceAllocInfo)
        }
        if (m_machineInfo.memAllocationLimit != -1) {
            ResourceAllocationInfo memResourceAllocInfo = new ResourceAllocationInfo()
            memResourceAllocInfo.limit = m_machineInfo.memAllocationLimit
            vmSpec.setMemoryAllocation(memResourceAllocInfo)
        }

        if (Constants.SERIAL_PORT_TYPE.UNKNOWN != m_machineInfo.getSerialPortDevice()) {
            VirtualDeviceConfigSpec serialPortSpec = createSerialSpec(cr, m_machineInfo, cKey)
            m_aasdk.Log.Info("Add serialPortSpec...")
            configs += serialPortSpec
        } else {
            m_aasdk.Log.Info("No serialPortSpec...")
        }

        vmSpec.setDeviceChange(configs)

        // create vm file info for the vmx file
        VirtualMachineFileInfo vmfi = new VirtualMachineFileInfo()
        vmfi.setVmPathName("[${datastoreName}]")
        vmSpec.setFiles(vmfi)

        if(null == vmSpec.tools) {
            vmSpec.tools = new ToolsConfigInfo()
        }
        vmSpec.tools.syncTimeWithHost = true

        boolean toReturn = true
        // call the createVM_Task method on the vm folder
        Folder destFolder = vc.getFolderFromStringCheckingCache(getFullTargetFolderPath())
        if(null == destFolder || Constants.POD_TYPE.UPDATE_BASE_IMAGES == m_aasdk.getConfig().getPodType()) {
            target_folder = "zCDAImages" + "/" + m_aasdk.Config.newImageFolderName()
            m_aasdk.Log.Info("Checking if destination folder ${target_folder} exists, if it does not, then it will be created.")
            destFolder = vc.createFolderStructure(target_folder)
            Thread.sleep(Constants.secondsToMilliseonds(3))
            //destFolder = getFolderFromStringCheckingCache(target_folder)
        }

        if(destFolder != null && destFolder instanceof Folder) {
            String result = ""
            if(osType != Constants.OSTYPE.MAC) {
                Task task = destFolder.createVM_Task(vmSpec, cr.getResourcePool(), null)
                result = task.waitForTask()
                TaskInfo taskInfo = task.getTaskInfo(); // Retrieve task information
                if (taskInfo.getState() == TaskInfoState.error) { // Check if task failed
                    LocalizedMethodFault fault = taskInfo.getError(); // Get error details
                    if (fault != null) {
                        m_aasdk.Log.Error("Task failed: " + fault.getLocalizedMessage());
                        m_aasdk.Log.Error("Fault reason: " + fault.getFault());
                    } else {
                        m_aasdk.Log.Error("Task failed but no error details available.");
                    }
                } 
            } else {
                String netName = ""
                if(nicSpecs.size() > 0){
                    netName = nicSpecs[0].device.deviceInfo.summary //TODO:: this code is a temporary measure, I don't expect this to work
                }
                Packer packer = new Packer(m_aasdk, m_vcUrl.host, target_folder, "[${datastoreName}] ${vmName}-iso", clusterName, netName, datastoreName, vmName, guestOsId)
                if(packer.CreateVM(osType, this.m_machineInfo.os_version)) {
                    result = "success"
                }
            }

            if(result == Task.SUCCESS) {
                m_aasdk.Log.Info("VM Created Successfully: ${vmName}")
                this.vmObject = getVmObject()
            } else {
                m_aasdk.Log.Error("VM could not be created: ${vmName}")
                toReturn = false
            }
        } else {
            m_aasdk.Log.Error("Destination folder was not found: ${getFullTargetFolderPath()}")
            toReturn = false
        }
        return toReturn
    }

    boolean uploadIso(String fullIsoPath, MachineInfo machineInfo, String vmName = this.m_machineInfo.getName()) {
        boolean toReturn = true
        m_aasdk.Log.Debug("fullIsoPath: ${fullIsoPath}")
        String isoFilename = new File(fullIsoPath).name
        String localIsoDir = new File(fullIsoPath).getParent()
        String datastoreName = m_aasdk.Config.getDatastoreName(machineInfo.datastoreId)

        String remoteDestinationDir = "/vmfs/volumes/${datastoreName}/${vmName}-iso"

        VCenterBase vc = getVCenterInstance()
        SshJ mySsh = vc.getSshJToEsxHost()
        if(null == mySsh) {
            m_aasdk.Log.Warn("uploadIso: Retrying for SSH connection after resetting ServiceInstance")
            vc.resetServiceInstance()
            mySsh = vc.getSshJToEsxHost(8)
        }
        if(null == mySsh) {
            m_aasdk.Log.Error("uploadIso: Could not get valid SSH connection to an ESX host")
            return false
        }
        m_aasdk.Log.Info("Uploading ${isoFilename} to ${remoteDestinationDir}")
        if(mySsh.uploadFile(localIsoDir, remoteDestinationDir, isoFilename, 3)) {
            m_aasdk.Log.Info("Successfully uploaded ${localIsoDir}/${isoFilename} to ${remoteDestinationDir}")
        } else {
            m_aasdk.Log.Warn("Unable to upload ISO.")
            toReturn = false
        }
        if(null != mySsh) {
            mySsh.finalize()
        }

        m_aasdk.Log.Debug("uploadIso: ${toReturn}")
        return toReturn
    }

    boolean removeIsoFromVm() {
        VirtualCdrom cd = null
        // Check for existing
        VirtualMachineDeviceManager dm = new VirtualMachineDeviceManager(this.getVmObject())
        if(dm == null){
            m_aasdk.Log.Error("removeIsoFromVm() - dm is null")
            return false
        }
        VirtualDevice[] devices = dm.getAllVirtualDevices()
        if(devices == null){
            m_aasdk.Log.Error("removeIsoFromVm() - devices is null")
            return false
        }

        for (int i = 0; i < devices.length; i++) {
            if (devices[i].getBacking() instanceof VirtualCdromIsoBackingInfo) {
                cd = (VirtualCdrom) devices[i]
                break
            }
        }

        if(null == cd) {
            m_aasdk.Log.Error("Could not find a cd drive")
            return false
        }

        VirtualDeviceConfigSpec[] deviceChange = new VirtualDeviceConfigSpec[1]
        VirtualDeviceConfigSpec cdSpec = new VirtualDeviceConfigSpec()
        cdSpec.setOperation(VirtualDeviceConfigSpecOperation.edit)
        VirtualCdromRemotePassthroughBackingInfo remotePassthroughBackingInfo = new VirtualCdromRemotePassthroughBackingInfo()
        remotePassthroughBackingInfo.deviceName = "CD/DVD drive 1"
        cd.setBacking(remotePassthroughBackingInfo)
        cdSpec.setDevice(cd)
        deviceChange[0] = cdSpec
        m_aasdk.Log.Info("Editing existing " + cd.deviceInfo.label)

        VirtualMachineConfigSpec configSpec = new VirtualMachineConfigSpec()
        if(null == configSpec) {
            m_aasdk.Log.Error("removeIsoFromVm(): configSpec was null")
            return false
        }
        configSpec.setDeviceChange(deviceChange)
        if(null == this.getVmObject()) {
            m_aasdk.Log.Error("removeIsoFromVm(): getVmObject was null")
            return false
        }
        Task removalTask = this.getVmObject().reconfigVM_Task(configSpec)
        if(null == this.getVmObject()) {
            m_aasdk.Log.Error("removeIsoFromVm(): removalTask was null")
            return false
        }
        removalTask.waitForTask()

        return true
    }

    boolean uploadLocalFiles(String localPath, String guestPath, String adminUser = null, String adminPass = null) throws Exception {
        return uploadLocalFilesToSingleVM(getVmObject(), localPath, guestPath, adminUser, adminPass)
    }

    boolean renameVirtualMachine(String folderName, String oldName, String newName) {
        CDAVirtualMachine theVM = getVCenterInstance().findVm(folderName, oldName) //TODO
        return _renameVm(theVM, newName)
    }

    private static boolean _renameVm(CDAVirtualMachine theVM, String newName) {
        if(null != theVM) {
            m_aasdk.Log.Info("Renaming VM to ${newName}")
            Task renameTask = theVM.rename_Task(newName)
            if(Task.SUCCESS == waitForTaskAndCatch(renameTask)) {
                return true
            }
        }
        return false
    }

    /*
    boolean cloneAllVMsToFolder(String sourceFolder, String destinationFolder, boolean asyncCloning = false) {
        Folder src = getFolderFromStringCheckingCache(sourceFolder)
        if(null == src) {
            m_aasdk.Log.Error("Source folder could not be found: ${sourceFolder}")
            return false
        }
        Folder destFolder = getFolderFromStringCheckingCache(destinationFolder)
        if(null == destFolder) {
            String folderToCreate = "zCDAImages" + "/" + destinationFolder
            m_aasdk.Log.Warn("Destination folder was not found. Attemping to create it: ${folderToCreate}")
            createFolderStructure(folderToCreate)
            destFolder = getFolderFromStringCheckingCache(destinationFolder)
            if(null == destFolder) {
                m_aasdk.Log.Error("Destination folder could not be found: ${destinationFolder}")
                return false
            }
        }

        Object myLock = new Object()
        boolean overallStatus = true
        ArrayList<Thread> taskCheckerThreads = new ArrayList<Thread>()
        ArrayList<CDAVirtualMachine> sourceVms = findAllVms(src)
        sourceVms.each {
            String newVmName = it.getName()
            String geoSuffix = "-" + m_aasdk.getConfig().getPodLocation().id
            if(newVmName.endsWith(geoSuffix)) {
                newVmName = newVmName.replace(geoSuffix, "-Updated")
            }

            // Only clone the VM if it doesn't already exit.
            m_aasdk.Log.Trace("Calling findVm() from cloneAllVMsToFolder()")
            if(findVm(destFolder.name.toString(), newVmName, true) == null) {
                m_aasdk.Log.Info("Cloning VM ${it.getName()} to ${destFolder.getName()}/${newVmName}")
                Task singleTask = _ActuallyCloneVm(it, destFolder, newVmName, true, true)
                if(asyncCloning) {
                    // Wait for the task in it's own thread... so we don't lose status if our clones take more than 5 minutes.
                    Thread oneThread = Thread.start(newVmName + "-ThreadWaiter", {
                        if(Task.SUCCESS != waitForTaskAndCatch(singleTask)) {
                            m_aasdk.Log.Error("Unable to clone VM: ${newVmName}")
                            synchronized(myLock) {
                                overallStatus &= false
                            }
                        } else {
                            m_aasdk.Log.Info("VM ${newVmName} cloned successfully")
                        }
                        m_aasdk.Log.syncLog()
                    })

                    taskCheckerThreads.add(oneThread)
                } else {
                    if(Task.SUCCESS != waitForTaskAndCatch(singleTask)) {
                        m_aasdk.Log.Error("Unable to clone VM: ${newVmName}")
                        overallStatus &= false
                    } else {
                        m_aasdk.Log.Info("VM ${newVmName} cloned successfully")
                    }
                }
            }
        }

        if(taskCheckerThreads.size() > 0) {
            m_aasdk.Log.Info("Waiting for clone tasks to complete")
            taskCheckerThreads.each {
                it.join()
            }
        } else {
            m_aasdk.Log.Info("Done with cloning. overallStatus = ${overallStatus}")
        }

        return overallStatus
    }
    */

    static boolean powerOnAllVmsInFolder(Folder srcFolder) {
        boolean overallStatus = true
        m_aasdk.Log.Info("Powering on VMs in folder: ${srcFolder.getName()}")
        ArrayList<CDAVirtualMachine> newVMs = findAllVms(srcFolder)
        newVMs.each {
            if(!powerOnSingleVm(it, false)) {
                overallStatus = false
            }
        }
        return overallStatus
    }

    boolean powerOnAllVmsInFolder(String srcFolderName) {
        Folder srcFolder = getVCenterInstance().getFolderFromStringCheckingCache(srcFolderName)
        return powerOnAllVmsInFolder(srcFolder)
    }

    static String getGuestOsId(String vmName, boolean isSixtyFour = true) {
        if(vmName.contains("2K16") || vmName.contains("2K19")|| vmName.contains("WSRV")) {
            return 'windows9Server64Guest'
        } else if (vmName.contains("2K12")) {
            return 'windows8Server64Guest'
        } else if (vmName.contains("2K8R2")) {
            return 'windows7Server64Guest'
        } else if (vmName.contains("W10") || vmName.contains("WIN10") || vmName.contains("WINVD10")|| vmName.contains("WVD") || vmName.contains("WIN10LTSB")){
            if(isSixtyFour)
                return "windows9_64Guest"
            else
                return "windows9Guest"
        } else if ((vmName.contains("W8")) ||(vmName.contains("WIN8"))) {
            if(isSixtyFour)
                return "windows8_64Guest"
            else
                return "windows8Guest"
        } else if (vmName.contains("W7")) {
            if(isSixtyFour)
                return "windows7_64Guest"
            else
                return "windows7Guest"
        } else if(vmName.contains("UBU") ||vmName.contains("DEB9") || vmName.contains("DEB10")){
            return "ubuntu64Guest"
        } else if(vmName.contains("SUSE11")){
              return "sles11_64Guest"
        } else if(vmName.contains("SUSE12")|| vmName.contains("SUSE12SPX")){
            return "sles12_64Guest"
        } else if(vmName.contains("SUSE15")){
            return "sles15_64Guest"
        } else if(vmName.contains("MAC1013")){
            return "darwin17_64Guest"
        } else if(vmName.contains("MAC1014")){
            return "darwin18_64Guest"
        } else if(vmName.contains("MAC1015") || vmName.contains("MAC11")){
            return "darwin18_64Guest"
        } else if(vmName.contains("MAC12X") || vmName.contains("MAC13X") || vmName.contains("MAC14X") || vmName.contains("MAC15X") || vmName.contains("MAC26X") || vmName.contains("MAC27X")){
            return "darwin18_64Guest"
        } else if(vmName.contains("FED")){
            return "fedora64Guest"
        } else if (vmName.contains("WIN11") || vmName.contains("WINVD11") || vmName.contains("WIN1122H2") || vmName.contains("WIN11IP") || vmName.contains("WIN1123H2") || vmName.contains("WIN11IOT2X") || vmName.contains("WIN1124H2") || vmName.contains("WIN11LTSC2X") || vmName.contains("WIN1125H2") || vmName.contains("WIN1126H1") || vmName.contains("WIN1126H2")) {
            if(isSixtyFour)
                return "windows9_64Guest"
            else
                return "windows9Guest"
        }else if (vmName.contains("WINSRVNEXT")) {
            if(isSixtyFour)
                return "windows9_64Guest"
            else
                return "windows9Guest"
        }
        return null
    }

    @Override
    String getCloneTicket(){
        return getServiceInstance().getSessionManager().acquireCloneTicket()
    }

    String getVmMorId() {
        if(null != getVmObject()){
            return getVmObject().getMOR().val.toString()
        }
        return null
    }

    static ArrayList<Machine> getMachinesFromVmFolder(Folder theFolder) {
        ArrayList<String> unknownVMs = new ArrayList<String>()
        ArrayList<Machine> toRet = new ArrayList<Machine>()

        ArrayList<String> vmNames = findAllVmNamesInFolder(theFolder)
        m_aasdk.Log.Info("VM Names: ${vmNames.collect{it}}")
        //ArrayList<Machine> allMachinesToUpdate = new ArrayList<Machine>()
        vmNames.each {vmName ->
            MachineInfo asdf = new MachineInfo()
            asdf.inspectVm = true
            asdf.name = vmName
            asdf.provisioning = Constants.PROVISION_TYPE.VSPHERE
            // This is crucial
            asdf.masterVM = vmName

            ArrayList<String> tokenizedName = vmName.tokenize("-")
            int tokSize = tokenizedName.size()
            m_aasdk.Log.Info("Name of the VM after tokenizing is ${tokenizedName}")

            String langID = vmName.tokenize("-")[-2] + "-" + vmName.tokenize("-")[-1]
            asdf.osLanguage = Constants.OSLANGUAGE.getOSLanguageFromLangId(langID)
            if(tokSize > 5 ){
                langID = vmName.tokenize("-")[-3] + "-" + vmName.tokenize("-")[-2]+ "-" + vmName.tokenize("-")[-1]
                asdf.osLanguage = Constants.OSLANGUAGE.getOSLanguageFromLangId(langID)
            }

            // Parse the language if it wasn't supplied
            if(Constants.OSLANGUAGE.UNKNOWN == asdf.osLanguage) {
                Constants.OSLANGUAGE.values().each {oneLang ->
                    String lastLanguageToken = "${tokenizedName[tokSize-2]}-${tokenizedName[tokSize-1]}"
                    //m_aasdk.Log.Debug("lastLanguageToken = ${lastLanguageToken}")
                    // TODO: Remove me when new image support is out in Prod.
                    if(lastLanguageToken.contains("Updated-")) {
                        // we have something non-english
                        lastLanguageToken = lastLanguageToken.replace("Updated-", "")
                        if(oneLang.id.substring(0, 3).toLowerCase().toString() == lastLanguageToken.substring(0, 3).toLowerCase()) {
                            //Here assumption is language part is in the end
                            //asdf.osLanguage = Constants.OSLANGUAGE.getOSLanguageEnum(oneLang.key)
                            asdf.osLanguage = oneLang
                            m_aasdk.Log.Info("Oslanguage set for this VM inside getMachinesFromVmFolder():${asdf.osLanguage}")
                        }
                    } else {
                        // This is for the new image support.
                        if(oneLang.lang.toString() == lastLanguageToken) {
                            //Here assumption is language part is in the end
                            //asdf.osLanguage = Constants.OSLANGUAGE.getOSLanguageEnum(oneLang.key)
                            asdf.osLanguage = oneLang
                            m_aasdk.Log.Info("Oslanguage set for this VM inside getMachinesFromVmFolder():${asdf.osLanguage}")
                        }
                    }
                }
            }
            // TODO: Remove me when new image support is out in Prod.
            if(Constants.OSLANGUAGE.UNKNOWN == asdf.osLanguage) {
                m_aasdk.Log.Warn("Unable to determine OS Language for image: ${vmName}. Setting to English for now.")
                asdf.osLanguage = Constants.OSLANGUAGE.ENGLISH
            }

            // Hacky way to get OSType
            String osTypeStarter = tokenizedName[1..tokSize-4].join("-")
            if(tokSize > 5 ){
                osTypeStarter = tokenizedName[1..tokSize-5].join("-")
            }

            if(osTypeStarter.contains("x86")) {
                asdf.bitness = Constants.BITNESS.X32
            } else {
                asdf.bitness = Constants.BITNESS.X64
            }
            osTypeStarter = osTypeStarter.replace("x86", "").replace("x64", "")
            if(osTypeStarter[0] == "W" && osTypeStarter[1] != "I") {
                osTypeStarter = osTypeStarter.replaceFirst("W", "")
                osTypeStarter = "WIN" + osTypeStarter
            }
            if(osTypeStarter.startsWith("2")) {
                osTypeStarter = "WIN" + osTypeStarter
            }
            if(osTypeStarter.startsWith("UBU") || osTypeStarter.startsWith("Ubu")) {
                osTypeStarter = osTypeStarter.replaceFirst("UBU", "")
                osTypeStarter = osTypeStarter.replaceFirst("Ubu", "")
                osTypeStarter = "UBUNTU" + osTypeStarter
            }

            // We use negative indexing above, so we'll sometimes get a name that *ends* with -CDA
            // This is a hack to fix that case.
            // TODO: Remove me when the new image format starts being used.
            osTypeStarter = osTypeStarter.replace("-Updated", "")
            if(osTypeStarter.endsWith("-CDA")) {
                osTypeStarter = osTypeStarter.replace("-CDA", "")
            }

            m_aasdk.Log.Info("osTypeStarter = ${osTypeStarter} for ${vmName}")
            if(osTypeStarter.startsWith("DB12")) {
                osTypeStarter = "WIN2K12R2"
            } else if(osTypeStarter.startsWith("CTRL") || osTypeStarter.startsWith("WIN2K8R2")) {
                osTypeStarter = "WIN2K8R2"
            } else if("Cent69" == osTypeStarter || "CentOS68" == osTypeStarter) {
                osTypeStarter = "CENTOS6X"
            } else if("CentOS7" == osTypeStarter || "COS-73" == osTypeStarter || "COS" == osTypeStarter || osTypeStarter.startsWith("COS7")) {
                osTypeStarter = "CENTOS7X"
            } else if(osTypeStarter.startsWith("COS8")) {
                osTypeStarter = "CENTOS8X"
            } else if("MLOS210" == osTypeStarter) {
                osTypeStarter = "MLOS2X"
            } else if("MLOS32" == osTypeStarter) {
                osTypeStarter = "MLOS32"
            } else if("MLOS38" == osTypeStarter) {
                osTypeStarter = "MLOS3X"
            } else if(osTypeStarter.startsWith("COS8")) {
                osTypeStarter = "CENTOS8X"
            } else if(osTypeStarter.startsWith("RHELS6")|| osTypeStarter.startsWith("RHEL6")){
                osTypeStarter = "REDHAT6X"
            } else if(osTypeStarter.startsWith("RHELS8")|| osTypeStarter.startsWith("RHEL8")){
                osTypeStarter = "REDHAT8X"
            } else if(osTypeStarter.startsWith("RHELS7")|| osTypeStarter.startsWith("RHEL7")){
                osTypeStarter = "REDHAT7X"
            } else if(osTypeStarter.startsWith("ORL7U")){
                osTypeStarter = "ORL7UEK5"
            } else if(osTypeStarter.startsWith("ORL7")){
                osTypeStarter = "ORL7X"
            } else if(osTypeStarter.startsWith("ORL8")){
                osTypeStarter = "ORL8X"
            } else if(osTypeStarter.startsWith("ORL9")){
                osTypeStarter = "ORL9X"
            } else if(osTypeStarter.startsWith("ORL10")){
                osTypeStarter = "ORL10X"
            } else if(osTypeStarter.startsWith("SUSE12SP")){
                osTypeStarter = "SUSE12SPX"
            } else if(osTypeStarter.startsWith("SUSE15SP")){
                osTypeStarter = "SUSE15SPX"
            } else if(osTypeStarter.startsWith("UBUNTU1910")){
                osTypeStarter = "UBUNTU1910DSK"
            } else if(osTypeStarter.startsWith("UBUNTU2004")){
                osTypeStarter = "UBUNTU2004DSK"
            } else if(osTypeStarter.startsWith("UBUNTU2010")){
                osTypeStarter = "UBUNTU2010DSK"
            } else if(osTypeStarter.startsWith("DEB9")){
                osTypeStarter = "DEBIAN9X"
            } else if(osTypeStarter.startsWith("DEB10")){
                osTypeStarter = "DEBIAN10X"
            } else if(osTypeStarter.startsWith("FEDS3")){
                osTypeStarter = "FEDS3X"
            } else if(osTypeStarter.startsWith("FEDW3")){
                osTypeStarter = "FEDW3X"
            } else if(osTypeStarter.startsWith("AMZ2017")){
                osTypeStarter = "AMZ2017"
            } else if(osTypeStarter.startsWith("AMZ2018")){
                osTypeStarter = "AMZ2018"
            } else if(osTypeStarter.startsWith("MAC12")){
                osTypeStarter = "MAC12X"
            } else if(osTypeStarter.contains("MAC1140") || osTypeStarter.contains("MAC115") || osTypeStarter.contains("MAC11") || (osTypeStarter.contains("MAC1160")) ){
                osTypeStarter = "MAC11X"
            } else if(osTypeStarter.contains("UBUNTU2104")) {
                osTypeStarter = "UBUNTU2104"
            } else if(osTypeStarter.contains("UBUNTU2110")) {
                osTypeStarter = "UBUNTU2110"
            } else if(osTypeStarter.contains("LM18")) {
                osTypeStarter = "MINT18X"
            } else if(osTypeStarter.contains("LM20")) {
                osTypeStarter = "MINT20X"
            } else if("JmaBase" == osTypeStarter || "JmsBase" == osTypeStarter) {
                osTypeStarter = "WIN2K16"
            } else if(osTypeStarter.contains("UBUNTU2204")) {
                osTypeStarter = "UBUNTU2204DSK"
            } else if(osTypeStarter.startsWith("DEB11")){
                osTypeStarter = "DEBIAN11X"
            } else if(osTypeStarter.startsWith("RHEL9")){
                osTypeStarter = "REDHAT9X"
            } else if(osTypeStarter.startsWith("MAC13")) {
                osTypeStarter = "MAC13X"
            } else if(osTypeStarter.contains("WIN10LTSB")) {
                osTypeStarter = "WIN10LTSBX"
            } else if(osTypeStarter.contains("WIN10LTSC")) {
                osTypeStarter = "WIN10LTSCX"
            } else if(osTypeStarter.startsWith("ROCKY8")){
                osTypeStarter = "ROCKY8X"
            } else if(osTypeStarter.startsWith("ROCKY9")){
                osTypeStarter = "ROCKY9X"
            } else if(osTypeStarter.startsWith("OPSUSE15")){
                osTypeStarter = "OPSUSE15X"
            }  else if(osTypeStarter.startsWith("OPSUSE16")){
                osTypeStarter = "OPSUSE16X"
            } else if(osTypeStarter.startsWith("KALI")){
                osTypeStarter = "KALIX"
            } else if(osTypeStarter.startsWith("ALMA8")){
                osTypeStarter = "ALMA8X"
            } else if(osTypeStarter.startsWith("ALMA9")){
                osTypeStarter = "ALMA9X"
            } else if(osTypeStarter.contains("LM21")) {
                osTypeStarter = "MINT21X"
            }  else if(osTypeStarter.startsWith("MAC14")) {
                osTypeStarter = "MAC14X"
            }  else if(osTypeStarter.startsWith("ORL6")){
                osTypeStarter = "ORL6X"
            } else if(osTypeStarter.startsWith("WIN11IOT")) {
                osTypeStarter = "WIN11IOT2X"
            } else if(osTypeStarter.startsWith("FBSD13")){
                osTypeStarter = "FBSD13X"
            } else if(osTypeStarter.startsWith("DEB12")){
                osTypeStarter = "DEBIAN12X"
            } else if(osTypeStarter.contains("AMZ202")){
                osTypeStarter = "AMZ202X"
            }  else if(osTypeStarter.startsWith("MAC15")) {
                osTypeStarter = "MAC15X"
            } else if(osTypeStarter.startsWith("SLOS1")) {
                osTypeStarter = "SLOS1X"
            } else if(osTypeStarter.startsWith("WIN11LTSC")) {
                osTypeStarter = "WIN11LTSC2X"
            } else if(osTypeStarter.startsWith("RHEL10")){
                osTypeStarter = "REDHAT10X"
            }  else if(osTypeStarter.startsWith("MAC26")) {
                osTypeStarter = "MAC26X"
            } else if(osTypeStarter.startsWith("ALMA10")){
                osTypeStarter = "ALMA10X"
            } else if(osTypeStarter.startsWith("ROCKY10")){
                osTypeStarter = "ROCKY10X"
            } else if(osTypeStarter.startsWith("DEB13")){
                osTypeStarter = "DEBIAN13X"
            } else if(osTypeStarter.startsWith("SUSE16SP")){
                osTypeStarter = "SUSE16SPX"
            } else if(osTypeStarter.contains("UBUNTU2604")) {
                osTypeStarter = "UBUNTU2604"
            }  else if(osTypeStarter.startsWith("MAC27")) {
                osTypeStarter = "MAC27X"
            }  else if(osTypeStarter.startsWith("FBSD10")){
                osTypeStarter = "FBSD10X"
            } else if(osTypeStarter.startsWith("FBSD11")){
                osTypeStarter = "FBSD11X"
            } else if(osTypeStarter.startsWith("FBSD12")){
                osTypeStarter = "FBSD12X"
            } else if(osTypeStarter.startsWith("FBSD14")) {
                osTypeStarter = "FBSD14X"
            }

            try {
                asdf.os_version = Constants.OSVERSION.getOSVersionEnum(osTypeStarter)
                asdf.os_type = asdf.os_version.getOstype()
                asdf.inspectVm = false
            } catch (Exception ignore) {

            }

            // We only care about "OSEdition" for Windows machines...
            if(Constants.OSTYPE.WINDOWS == asdf.os_type) {
                // Parse the language if it wasn't supplied
                if(Constants.OSEDITION.UNKNOWN == asdf.osEdition) {
                    Constants.OSEDITION.values().each {oneEd ->
                        String theEditionOfImage = "${tokenizedName[tokenizedName.size()-3]}"
                        if(tokSize >5){
                            theEditionOfImage = "${tokenizedName[tokenizedName.size()-4]}"
                        }
                        asdf.osEdition = Constants.OSEDITION.getOSEditionFromShortName(theEditionOfImage)
                    }
                }
                if(Constants.OSEDITION.UNKNOWN == asdf.osEdition) {
                    m_aasdk.Log.Trace("Unable to determine OS Edition for image: ${vmName}.")
                    System.exit(1)
                }
            }

            if(asdf.inspectVm) {
                m_aasdk.Log.Error("Need to fix this: ${vmName}")
                unknownVMs.add(vmName)
            } else {
                if(asdf.getRole() == Constants.ROLE_TYPE.UNKNOWN) {
                    asdf.role = Constants.ROLE_TYPE.CLIENT
                }

                Machine myMach = new Machine(m_aasdk, asdf)
                //Machine myMach = new Machine(m_aasdk, asdf, m_aasdk.Config.sourceVmFolder)
                toRet.add(myMach)
            }
        }
        if(unknownVMs.size() > 0) {
            unknownVMs.each {
                m_aasdk.Log.Error("Unable to parse OSVersion info for ${it}")
            }
            System.exit(1)
        }

        return toRet
    }

    @Override
    Boolean setDiskIOPs(Long iopsLimit){
        try {
            // this 'should' set the IOPs limit for a VM's primary disk while it is running
            VirtualDisk theDisk = (VirtualDisk)getDevices(this.getVmObject()).find{ it -> it instanceof VirtualDisk }
            VirtualDeviceConfigSpec deviceSpec = new VirtualDeviceConfigSpec()
            deviceSpec.operation = VirtualDeviceConfigSpecOperation.edit

            StorageIOAllocationInfo sioAlloc = new StorageIOAllocationInfo()
            m_aasdk.Log.Trace("setDiskIOPs: setting disk IOP limit to ${iopsLimit}")
            sioAlloc.limit = iopsLimit
            theDisk.storageIOAllocation = sioAlloc

            deviceSpec.device = theDisk
            m_aasdk.Log.Debug("setIOPs task starting")
            VirtualMachineConfigSpec vmcs = new VirtualMachineConfigSpec()
            vmcs.setDeviceChange(deviceSpec)
            Task changeFirmwareTask = this.getVmObject().reconfigVM_Task(vmcs)
            String ret = changeFirmwareTask.waitForTask()
            m_aasdk.Log.Trace("Reconfig task status: ${ret}")
            return (ret.equalsIgnoreCase("success"))
        } catch(Exception e){
            m_aasdk.Log.Error("Exception occurred setting VM disk IOPs to ${iopsLimit}:  ${e.message}")
            return false
        }
    }

    @Override
    Boolean setEfiBoot(){
        try {
            m_aasdk.Log.Debug("setEfiBoot() starting")
            VirtualMachineConfigSpec vmcs = new VirtualMachineConfigSpec()
            vmcs.firmware = "efi"
            // EfiSecureBootEnabled not avialable until VSphere 6.5.  YaviJava provides support up to VSPhere 6.0
            // https://pubs.vmware.com/vsphere-6-5/index.jsp?topic=%2Fcom.vmware.vspsdk.apiref.doc%2Fvim.vm.BootOptions.html
            // VirtualMachineBootOptions vmbo = new VirtualMachineBootOptions()
            // vmbo.EfiSecureBootEnabled = true
            Task changeFirmwareTask = this.getVmObject().reconfigVM_Task(vmcs)
            String ret = changeFirmwareTask.waitForTask()
            m_aasdk.Log.Trace("Reconfig task status: ${ret}")
            return (ret.equalsIgnoreCase("success"))
        } catch(Exception e){
            m_aasdk.Log.Error("Exception occurred setting VM firmware to 'efi':  ${e.message}")
            return false
        }
    }

    @Override
    String getEsxHostName() {
        VirtualMachineRuntimeInfo vmri
        String toRet = null
        CDAVirtualMachine theVM = getVmObject()
        if(null != theVM) {
            try {
                vmri = (VirtualMachineRuntimeInfo)theVM.getRuntime()
                HostSystem hs = new HostSystem(theVM.getServerConnection(), vmri.getHost())
                if(hs != null) {
                    m_aasdk.Log.Debug("ESX host for vm ${theVM.name} is ${hs.name}")
                    toRet = hs.name
                } else {
                    m_aasdk.Log.Debug("Unable to get HostSystem for vm ${theVM.name}")
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("getEsxHostName() Exception thrown. ${ex.getMessage()} is null.")
            }
        } else {
            m_aasdk.Log.Debug("VMObject is null. Unable to get HostSystem")
        }
        return toRet
    }

    boolean ensureMinimumCpus() {
        boolean toRet = true
        VirtualHardware vmHardware = this.getVmObject()?.getConfig()?.getHardware()
        if(null != vmHardware) {
            if(vmHardware.getNumCPU() == 1 || vmHardware.getNumCoresPerSocket() == 1) {
                m_aasdk.Log.Debug("Reconfiguring to have one CPU and two cores")
                VirtualMachineConfigSpec vmSpec = new VirtualMachineConfigSpec()
                vmSpec.setNumCPUs(2)
                vmSpec.setNumCoresPerSocket(2)
                Task reconfigCPUs = this.getVmObject().reconfigVM_Task(vmSpec)
                toRet &= Task.SUCCESS == reconfigCPUs.waitForTask()
            }
        }
        return toRet
    }

    boolean deployOva(String ovfFilePath, Map<String, String> guestPropsMap = null, int clusterId=0, int maxUploadSec=1200) {
        m_aasdk.Log.Info("starting deployOva()")
        m_aasdk.Log.Info("deployOva():  ovfFilePath=${ovfFilePath}")

        try {
            VCenterBase vc = getVCenterInstance()

            //render the ovf file to a string
            StringBuffer buffer = new StringBuffer()
            BufferedReader br = new BufferedReader(new FileReader(ovfFilePath))
            String line = br.readLine()
            while(line != null) {
                buffer.append(line + "\n")
                line = br.readLine()
            }
            br.close()
            String ovfDescriptor = buffer.toString()
            m_aasdk.Log.Debug("ovfDescriptor:  ${ovfDescriptor}")

            //ovf is xml, and we need the network name for mapping later.  Envelope/NetworkSection/Network, attribute ovf:name
            String ovfNetworkName = null
            Document ovfxmldoc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(ovfFilePath))  //or string way: .parse(new InputSource(new StringReader(ovfDescriptor)))
            if (ovfxmldoc!=null) {
                Element envelope = ovfxmldoc.getDocumentElement()  //Get the 'Envelope' portion of the xml
                if(envelope != null) {
                    envelope.normalize()
                    NodeList netsections = envelope.getElementsByTagName("NetworkSection")
                    if(netsections != null && netsections.getLength() > 0) {
                        Node netsection = netsections.item(0)
                        NodeList networks = netsection.getElementsByTagName("Network")
                        if(networks != null && networks.getLength() > 0) {
                            Node network = networks.item(0)
                            if(network.getNodeType() == Node.ELEMENT_NODE) {
                                Element netelement = (Element) network
                                ovfNetworkName = netelement.getAttribute("ovf:name")
                                if(ovfNetworkName == null || ovfNetworkName.isAllWhitespace()) {
                                    ovfNetworkName = null
                                    m_aasdk.Log.Warn("OVF attribute /Envelope/NetworkSection/Network/@ovf:name not found")
                                } else {
                                    m_aasdk.Log.Info("OVF network name found: " + ovfNetworkName)
                                }
                            }
                        } else {
                            m_aasdk.Log.Warn("OVF xml node /Envelope/NetworkSection/Network not found")
                        }
                    } else {
                        m_aasdk.Log.Warn("OVF xml node /Envelope/NetworkSection not found")
                    }
                } else {
                    m_aasdk.Log.Warn("OVF xml root node (/Envelope) not found")
                }
            } else {
                m_aasdk.Log.Warn("OVF xml (${ovfFilePath}) does not exist or could not be parsed")
            }

            //Convert the guest properties into a key/value array suitable for completing the ovf template
            ArrayList<KeyValue> guestPropsList = new ArrayList<KeyValue>()
            if (guestPropsMap != null) {
                guestPropsMap.forEach({ String key, String value ->
                    KeyValue kv = new KeyValue()
                    kv.key = key
                    kv.value = value
                    guestPropsList.add(kv)
                    //Removed to protect license keys from log
                    //m_aasdk.Log.Info("deployOva guestPropsMap ${key}=${value}")
                })
            }
            KeyValue[] guestProps = guestPropsList.toArray() as KeyValue[]

            //Find a host esxi
            String esxHostName = null
            ArrayList<String> esxHostNames = vc.getViableEsxHosts(3, clusterId)
            if(esxHostNames != null && esxHostNames.size() > 0) {
                //Pick a random host from the list to ensure retries don't always use the same host
                int randoHostIndex = new Random().nextInt(esxHostNames.size())
                esxHostName = esxHostNames[randoHostIndex]
                m_aasdk.Log.Info("deployOva():  random (${randoHostIndex}) selected host is ${esxHostName}")
                //TODO:  Verify this machine is constrained by machine requirements
            } else  {
                m_aasdk.Log.Error("deployOva() failed to find suitable EsxHost")
                return false
            }

            //Define the rest of the ova upload parameters and merge the ovf
            String datastoreName = m_aasdk.getConfig().getDatastoreName(m_machineInfo.datastoreId)
            m_aasdk.Log.Info("deployOva():  datastoreName=${datastoreName}")
            String clusterName = m_aasdk.getConfig().getClusterName(m_machineInfo.clusterId)
            m_aasdk.Log.Info("deployOva():  clusterName=${clusterName}")

            ServiceInstance si = getServiceInstance()
            Datastore datastore = vc.getDatastore(datastoreName)
            ResourcePool resourcePool = vc.getResourcePool(clusterName)
            HostSystem hs = vc.getHostSystem(esxHostName)
            Folder destFolder = vc.getFolderFromStringCheckingCache(getFullTargetFolderPath())
            m_aasdk.Log.Info("deployOva():  fulltargetfolderpath=${getFullTargetFolderPath()}")

            int networkId = m_machineInfo.getNetworks(0)
            String networkName =  m_aasdk.Config.getNetworkName(networkId)
            m_aasdk.Log.Info("deployOva():  Config networkName=${networkName}")

            if(datastoreName == null || clusterName == null || networkName == null
                ||datastore == null || resourcePool == null || hs == null
                    || destFolder == null){
                m_aasdk.Log.Error("deployOva() failed to initialize all required variables")
                return false
            }

            OvfCreateImportSpecParams ovfCreateImpSpecParms = new OvfCreateImportSpecParams()
            ovfCreateImpSpecParms.setDiskProvisioning(OvfCreateImportSpecParamsDiskProvisioningType.thin.toString())
            ovfCreateImpSpecParms.setEntityName(m_machineInfo.getName())
            ovfCreateImpSpecParms.setLocale("")
            ovfCreateImpSpecParms.setDeploymentOption("")
            ovfCreateImpSpecParms.setHostSystem(hs.getMOR())
            if(guestProps != null) {
                ovfCreateImpSpecParms.setPropertyMapping(guestProps)
                //generally, no guestProps is OK since other ova deployers may not need guestProps...
            }

            Network network = null
            if (ovfNetworkName==null) {
                m_aasdk.Log.Warn("Could not locate a logical network specified in the ovf.  Using default NW mapping")
            } else {
                Network[] hostNetworks = hs.getNetworks()
                if(hostNetworks == null) {
                    m_aasdk.Log.Warn("No networks were found for the selected host.  Using default network for the host")
                } else {
                    for(Network hostNetwork in hostNetworks) {
                        m_aasdk.Log.Info("hostNetwork: ${hostNetwork.getName()}")
                        if(hostNetwork.getName() == networkName) {
                            network = hostNetwork
                            m_aasdk.Log.Info("hostNetwork: Found correct network named ${hostNetwork.getName()}")
                            break //we're good to go with the first one we find.
                        }
                    }
                    if(network == null) {
                        m_aasdk.Log.Warn("deployOva() can not locate a network named ${networkName}.  Using default cluster network")
                    }
                }
            }

            if (network!=null) {
                //A logical NW was found in in the ovf, and the CDA network was found, so make a mapping between them
                OvfNetworkMapping[] onms = new OvfNetworkMapping[1]
                onms[0] = new OvfNetworkMapping()
                onms[0].setName(ovfNetworkName)   // Pulled from ovf xml.  It's usually "VM Network"
                onms[0].setNetwork(network.getMOR())
                ovfCreateImpSpecParms.setNetworkMapping(onms) //This is the magic that connects the logical network to the VLAN
            }  //Otherwise, we use the default mapping VSphere gives us for this machine

            OvfManager ovfManager = si.getOvfManager()
            OvfCreateImportSpecResult ovfCreateImpSpecResult = ovfManager.createImportSpec(ovfDescriptor, resourcePool, datastore, ovfCreateImpSpecParms)
            if (ovfCreateImpSpecResult == null) {
                m_aasdk.Log.Error("createImpSpec returned null!")
                return false
            }

            LocalizedMethodFault[] lmfs = ovfCreateImpSpecResult.getError()
            if(lmfs != null && lmfs.size() > 0) {
                for(LocalizedMethodFault lmf : lmfs) {
                    m_aasdk.Log.Warn("deployOva() createImportSpec Error:  ${lmf.getLocalizedMessage()}")
                }
            }
            lmfs = ovfCreateImpSpecResult.getWarning()
            if(lmfs != null && lmfs.size() > 0) {
                for(LocalizedMethodFault lmf : lmfs) {
                    m_aasdk.Log.Warn("deployOva() createImportSpec Warning:  ${lmf.getLocalizedMessage()}")
                }
            }

            ImportSpec ovfImportSpec = ovfCreateImpSpecResult.getImportSpec()
            if (ovfImportSpec==null) {
                m_aasdk.Log.Error("deployOva() getImportSpec returned null!")
                return false
            }

            HttpNfcLease httpNfcLease = resourcePool.importVApp(ovfImportSpec, destFolder, hs)
            Path path = Paths.get(ovfFilePath)
            ovfFilePath = path.getParent().toString().replace("\\", "/") + "/"
            m_aasdk.Log.Debug(("ovfFilePath Parent::" + ovfFilePath))
            if(!uploadVmdk(httpNfcLease, ovfCreateImpSpecResult, esxHostName, ovfFilePath, maxUploadSec)){
                m_aasdk.Log.Error("failed to upload the VMDK")
                httpNfcLease.httpNfcLeaseComplete() //Ensure the lease is released on failure so a retry can get a new lease
                return false
            }
            httpNfcLease.httpNfcLeaseComplete()
            m_aasdk.Log.Info("Successfully deployed vm ${m_machineInfo.getName()}")
        } catch(Exception e) {
            // not throwing fatal since we will retry
            m_aasdk.Log.Error("exection occurred in deployOva(): ", e)
            return false
        }
        return true
    }

    private static boolean uploadVmdk(HttpNfcLease httpNfcLease, OvfCreateImportSpecResult importSpecResult, String hostName, String ovfFilePath, Integer maxUploadSec=1200) {
        m_aasdk.Log.Info("Starting uploadVmdk()")
        try {
            HttpNfcLeaseState state = httpNfcLease.getState()
            Integer count = 0
            while((state != HttpNfcLeaseState.ready && state != HttpNfcLeaseState.error) && count < 30) {
                Thread.sleep(5000)
                state = httpNfcLease.getState()
                count++
            }
            if(state == HttpNfcLeaseState.ready) {
                HttpNfcLeaseInfo httpNfcLeaseInfo = httpNfcLease.getInfo()
                HttpNfcLeaseDeviceUrl[] nfcDeviceUrls = httpNfcLeaseInfo.getDeviceUrl()
                for(HttpNfcLeaseDeviceUrl nfsDeviceUrl : nfcDeviceUrls) {
                    String deviceKey = nfsDeviceUrl.getImportKey()
                    for(OvfFileItem ovfFileItem : importSpecResult.getFileItem()) {
                        if(deviceKey.equals(ovfFileItem.getDeviceId())) {
                            String vmdkFile = ovfFilePath + ovfFileItem.getPath()
                            if(!uploadVMDKFile(vmdkFile, nfsDeviceUrl.getUrl().replace("*", hostName), httpNfcLease, maxUploadSec)){
                                m_aasdk.Log.Debug("failed to upload VMDK file")
                                return false
                            }
                            m_aasdk.Log.Info("Successfully completed uploading the VMDK ${vmdkFile}")
                        }
                    }
                }
            } else {
                m_aasdk.Log.Error("VMDK Upload lease state did not go ready in time")
                return false
            }
        } catch(Exception e) {
            m_aasdk.Log.Error("Exception occurred in uploadVmdk(); exception: ${e}")
            return false
        }
        return true
    }

    private static Boolean uploadVMDKFile(String vmdkFile, String url, HttpNfcLease httpNfcLease, Integer maxUploadSec = 1200) throws IOException {

        BufferedInputStream diskis = null
        BufferedOutputStream bos = null
        HttpsURLConnection httpConn = null

        try{
            long vmdkSize = -1
            File vmdkFileObj = new File(vmdkFile)
            if (vmdkFileObj!=null)
                vmdkSize = vmdkFileObj.length()
            if (vmdkSize<=0) {
                m_aasdk.Log.Error("VMDK file is missing or invalid length (${vmdkSize}).  Aborting upload.")
                return false
            }

            m_aasdk.Log.Info("uploadVMDKFile ${vmdkFile}, size: ${vmdkSize}, url: ${url}")

            HttpsURLConnection.setDefaultHostnameVerifier(new HostnameVerifier() {
                boolean verify(String urlHostName, SSLSession session) {
                    return true
                }
            })

            def nullTrustManager = [checkClientTrusted: {chain, authType ->},
                                    checkServerTrusted: {chain, authType ->},
                                    getAcceptedIssuers: {null}]

            SSLContext sc = SSLContext.getInstance("SSL")
            sc.init(null, [nullTrustManager as X509TrustManager] as TrustManager[], new SecureRandom())
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory())

            int VMDK_BUFFER_LEN = 32*1024*1024
            HttpsURLConnection httpConnStart = (HttpsURLConnection) new URL(url).openConnection(Proxy.NO_PROXY)
            httpConnStart.setDoOutput(true)
            httpConnStart.setUseCaches(false)
            httpConnStart.setChunkedStreamingMode(VMDK_BUFFER_LEN)
            httpConnStart.setRequestMethod("POST")
            httpConnStart.setRequestProperty("Connection", "Keep-Alive")
            httpConnStart.setRequestProperty("Expect", "100-continue")
            httpConnStart.setRequestProperty("Overwrite", "t")
            httpConnStart.setRequestProperty("Content-Type", "application/x-vnd.vmware-streamVmdk")
            httpConnStart.setRequestProperty("Content-Length", Long.toString(new File(vmdkFile).length()))
            httpConnStart.connect()
            m_aasdk.Log.Trace("Connection completed to ${url}")
            httpConn = httpConnStart
            bos = new BufferedOutputStream(httpConn.getOutputStream())
            diskis = new BufferedInputStream(new FileInputStream(vmdkFile))
            int bytesAvailable = diskis.available()
            int bufferSize = Math.min(bytesAvailable, VMDK_BUFFER_LEN)
            byte[] buffer = new byte[bufferSize]
            long totalBytesUploaded = 0
            int pctDoneLast = 0
            int pctMsgDoneLast = 0

            // allow for 20 minutes for upload, in normal conditions this should be ~5 min
            Long totalTime = 0
            Instant startTime = Instant.now()
            while(totalTime <= maxUploadSec) {
                int bytesRead = diskis.read(buffer, 0, bufferSize)
                if(bytesRead == -1) {
                    m_aasdk.Log.Trace("Total Bytes Uploaded for the vmdk file: ${totalBytesUploaded}")
                    break
                }
                totalBytesUploaded += bytesRead
                bos.write(buffer, 0, bytesRead)
                bos.flush()
                m_aasdk.Log.Trace("VMDK upload cycle completed with ${bytesRead} bytes")

                int pctDone = ((100*totalBytesUploaded)/vmdkSize).toInteger()
                if (pctDone-pctDoneLast>=1) {
                    httpNfcLease.httpNfcLeaseProgress(pctDone)
                    pctDoneLast=pctDone
                    m_aasdk.Log.Trace("VMDK lease renewed at ${totalBytesUploaded} bytes (${pctDone}%)")
                }

                if (pctDone-pctMsgDoneLast>=5) {
                    m_aasdk.Log.Info("VMDK uploaded: ${totalBytesUploaded} bytes (${pctDone}%)")
                    pctMsgDoneLast=pctDone
                }

                totalTime = Duration.between(startTime,Instant.now()).getSeconds()
            }
            if(totalTime > maxUploadSec){
                m_aasdk.Log.Error("Upload of the vmdk file surpassed the maximum time of ${maxUploadSec} seconds")
                return false
            }
            bos.flush()
            m_aasdk.Log.Info("VMDK upload completed")
        } catch(Exception e){
            m_aasdk.Log.Error("Exception occurred in uploadVMDKFile(). exception: ${e}")
            return false
        } finally {

            HttpNfcLeaseState hnls = httpNfcLease.getState()
            if (hnls) {
                if (hnls == HttpNfcLeaseState.error) {
                    m_aasdk.Log.Error("HttpNfcLease state is error")
                    LocalizedMethodFault lmf = httpNfcLease.getError()
                    if (lmf) {
                        m_aasdk.Log.Error("HttpNfcLease fault info: ${httpNfcLease.getError().getLocalizedMessage()}")
                    }
                } else {
                    m_aasdk.Log.Info("HttpNfcLease state is ${hnls.toString()}")
                }
            }

            if (diskis != null) {
                diskis.close()
            }
            if (bos != null) {
                bos.close()
            }
            if (httpConn != null) {
                httpConn.disconnect()
            }
        }

        return true
    }

    /**
     * Power on the VM if not already powered on... waiting for VMWare Tools or not.
     * @param wait_for_tools To wait for VMWare Tools, or not... that is the question.
     * @return
     */
    protected static boolean powerOnSingleVm(CDAVirtualMachine theVM, boolean wait_for_tools, boolean checkPowerstateFirst = true, boolean resetIfNotReady = false) {
        int attempts = 1
        boolean success = true
        if(theVM instanceof CDAVirtualMachine) {
            m_aasdk.Log.Info("power ON '${theVM.name}'...")
        } else {
            m_aasdk.Log.Warn("_powerOnSingleVm(): VM object is null")
            return false
        }

        String timingName = "PowerOn ViaVSphere ${theVM.name}"
        m_aasdk.Log.StartTiming(timingName)
        try {
            if(checkPowerstateFirst) {
                if(isSingleVmPoweredOn(theVM)) {
                    m_aasdk.Log.Info("VM '${theVM.name}' already powered on.")
                    if(wait_for_tools) {
                        boolean opsAreReady = waitForGuestOperationsReady(theVM)
                        if(opsAreReady) {
                            m_aasdk.Log.Trace("_powerOnSingleVm(): VM is ready for Guest Operations")
                            return true
                        } else {
                            m_aasdk.Log.Debug("_powerOnSingleVm(): VM never became ready for Guest Operations")
                            if(resetIfNotReady) {
                                m_aasdk.Log.Debug("_powerOnSingleVm(): VM will be reset")
                                if(resetSingleVm(theVM)) {
                                    m_aasdk.Log.Debug("_powerOnSingleVm(): VM reset was successful. Waiting for Guest Operations again")
                                    success = waitForGuestOperationsReady(theVM)
                                    return success
                                }
                            }
                        }
                    } else {
                        return true
                    }
                } else {
                    m_aasdk.Log.Info("VM '${theVM.name}' is not powered on.")
                }
            } else {
                m_aasdk.Log.Trace("We skipped checking the powerstate")
            }

            Task task = theVM.powerOnVM_Task(null)
            String result = task.waitForTask()
            while(Task.SUCCESS != result && attempts < 4) {
                m_aasdk.Log.Trace("Sleeping 5 seconds before attempting powerOnVM_Task() again")
                Thread.sleep(5000)
                task = theVM.powerOnVM_Task(null)
                result = task.waitForTask()
                attempts++
            }
            if (Task.SUCCESS != result) {
                m_aasdk.Log.Error("Could not power on VM '${theVM.name}' task result = ${result}")
                success = false
                return success
            }

            if (wait_for_tools) {
                boolean opsAreReady = waitForGuestOperationsReady(theVM)
                if(opsAreReady) {
                    m_aasdk.Log.Trace("_powerOnSingleVm(): VM is ready for Guest Operations")
                } else {
                    m_aasdk.Log.Debug("_powerOnSingleVm(): VM never became ready for Guest Operations")
                    if(resetIfNotReady) {
                        m_aasdk.Log.Debug("_powerOnSingleVm(): VM will be reset")
                        if(resetSingleVm(theVM)) {
                            m_aasdk.Log.Debug("_powerOnSingleVm(): VM reset was successful. Waiting for Guest Operations again")
                            success = waitForGuestOperationsReady(theVM)
                        } else {
                            m_aasdk.Log.Warn("_powerOnSingleVm(): VM reset failed. Guest Operations are not available!")
                            success = false
                        }
                    } else {
                        success = false
                    }
                    return success
                }
            }
        } catch (Exception e) {
            m_aasdk.Log.Error("VM '${theVM.name}' Exception: " + e.getMessage())
            success = false
        } finally {
            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("PowerOn ViaVSphere", timingName, success, null, null, theVM.name)
        }

        m_aasdk.Log.Info("VM '${theVM.name}' is ready")

        return success
    }

    public void enableVirtualizationBasedSecurity() {
        CDAVirtualMachine vm = getVmObject()

        // Power off the VM if it is currently powered on
        if (vm.runtime.powerState == VirtualMachinePowerState.poweredOn) {
            powerOffSingleVmEx(vm)
        }

        VirtualMachineConfigSpec configSpec = new VirtualMachineConfigSpec()
        configSpec.setDeviceChange(new VirtualDeviceConfigSpec[0])
        configSpec.setNestedHVEnabled(true)
        configSpec.setCpuFeatureMask(new VirtualMachineCpuIdInfoSpec[0])

        VirtualMachineFlagInfo flags = new VirtualMachineFlagInfo()
        flags.vbsEnabled = true
        //flags.vvtdEnabled = true
        configSpec.setFlags(flags)

        // Step 3: Reconfigure the VM with the new spec
        Task reconfigTask = vm.reconfigVM_Task(configSpec)
        String taskStatus = reconfigTask.waitForTask()
        if(!taskStatus.equals(Task.SUCCESS)) {
            throw new RuntimeException("Failed to enable Virtualization Based Security on VM: " + vm.getName())
        }

        // Now power it back on
        powerOnSingleVm(vm, true, false)
        m_aasdk.Log.Info("Virtualization Based Security enabled on VM: " + vm.getName())
    }

    static boolean deleteAutomationDirectory(Machine machine, int retries = 0) {
        if(machine.getProvisionType() != Constants.PROVISION_TYPE.VSPHERE) {
            throw new Exception("deleteAutomationDirectory only supported for VSphere machines at this time")
        }
        VSphere prov = machine.getProvision() as VSphere
        String dirToDelete = m_aasdk.Config.getAutomationDirEx(machine.getOSType())
        int attempt = 0
        boolean finalRes = false
        while (attempt <= retries) {
            try {
                String adminUser = machine.credentials.rootUsername
                String adminPass = machine.credentials.rootPassword
                if(machine.getOSType() == Constants.OSTYPE.WINDOWS) {
                    Credential defaultCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
                    adminUser = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(machine.getOSLanguage(), "ADMINISTRATOR")
                    adminPass = defaultCreds.rootPassword
                }
                prov.deleteDirectoryInGuest(adminUser, adminPass, dirToDelete, true)
                finalRes = true
                break
            } catch(FileNotFound e) {
                m_aasdk.Log.Warn("deleteAutomationDirectory: FileNotFound thrown for file: ${e.message}")
                //this is probably fine, if it can't be found it must already be gone
                finalRes = true
                break
            } catch(CannotAccessFile e) {
                m_aasdk.Log.Error("deleteAutomationDirectory: Could not delete file: ${dirToDelete}. Files could not be accessed, they are probably still in use")
            } catch(Exception e) {
                m_aasdk.Log.Error("deleteAutomationDirectory: Exception encountered when trying to delete Automation dir: ${e.message}")
            } finally {
                attempt++
                if(attempt < retries && !finalRes){
                    m_aasdk.Log.Info("deleteAutomationDirectory: Retrying... Attempt ${attempt + 1} of ${retries}")
                    Thread.sleep(30000) // Sleep for 30 seconds before retrying
                }
            }
        }
        return finalRes
    }
}