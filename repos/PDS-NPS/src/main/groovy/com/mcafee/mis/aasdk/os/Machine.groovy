package com.mcafee.mis.aasdk.os

import com.mcafee.mis.aasdk.app.DeploymentItem
import com.mcafee.mis.aasdk.app.appservers.FEServerBase
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Constants.SERVICE_STATUS
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.MachineCapabilities
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.NetworkAdapter
import com.mcafee.mis.aasdk.os.provision.*
import com.mcafee.mis.aasdk.os.provision.gcp.GCPBase
import com.mcafee.mis.aasdk.os.provision.vsphere.CDAVirtualMachine
import com.mcafee.mis.aasdk.os.provision.vsphere.VSphereMachine
import com.mcafee.mis.aasdk.os.provision.vsphere.VSphereBase
import com.mcafee.mis.aasdk.os.remoting.Files
import com.mcafee.mis.aasdk.os.remoting.NRAFiles
import com.mcafee.mis.aasdk.os.remoting.NRAgent
import com.mcafee.mis.aasdk.os.remoting.SmbFilesTwo
import com.mcafee.mis.aasdk.os.remoting.SshJ
import com.vmware.vim25.VirtualMachineSnapshotTree
import com.vmware.vim25.mo.Folder
import org.apache.commons.lang.StringUtils
import org.apache.commons.lang3.SystemUtils

import java.text.SimpleDateFormat


/**
 * class that contains all of the Machine info and operations
 */
class Machine {
    private static Core m_aasdk = null
    private Provision m_prov = null
    private NRAgent m_nra = null
    private MachineInfo m_machineInfo = null
    private MachineCapabilities m_machineCapabilities = null
    private Files m_files = null
    private Credential m_credentials = null
    private long m_nraStartupTime = 0
    private String m_agentInstallPath = null
    //public boolean skipNraCheck = false

    Machine(Core aasdk, MachineInfo machineInfo) {
        m_aasdk = aasdk
        m_machineInfo = machineInfo
        m_machineCapabilities = new MachineCapabilities(m_machineInfo)
    }

    CDAVirtualMachine getVmObject() {
        if(provision instanceof VSphere) {
            return m_prov.getVmObject()
        }
        return null
    }

    public Provision getProvision() {
        if(null == m_prov) {
            if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.VSPHERE) {
                m_prov = new VSphere(m_aasdk, m_machineInfo)
            } else if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.WADK) {
                m_prov = new WADK()
            } else if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.AWS) {
                m_prov = new AWS(m_aasdk, m_machineInfo)
            } else if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.GCP) {
                m_prov = new GCP(m_aasdk, m_machineInfo)
            } else if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.PARALLELS) {
                m_prov = new Parallels(m_aasdk, m_machineInfo)
            } else if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.NO_OP) {
                m_prov = new NoOperation(m_machineInfo)
            }
        }
        return m_prov
    }

    public Constants.PROVISION_TYPE getProvisionType() {
        return m_machineInfo.provisioning
    }

    public VSphereMachine getVSphereMachine() {
        if (m_machineInfo.provisioning == Constants.PROVISION_TYPE.VSPHERE) {
            CDAVirtualMachine targetVm = getVmObject()
            if (null == targetVm) {
                m_aasdk.Log.Warn("getVSphereMachine(): VM object for ${this.m_machineInfo.name} is null.")
            }
            return new VSphereMachine(m_aasdk, machineInfo, targetVm)
        }
        return null
    }

    @SuppressWarnings("GroovyUnusedDeclaration")
    void setNra(NRAgent agentObject) {
        this.m_nra = agentObject
    }

    // TODO: Make this private?
    public NRAgent getNra() {
        if(null == m_nra) {
            m_nra = new NRAgent(m_aasdk, m_machineInfo, provision)
        }
        return m_nra
    }

    public void finalize() throws Throwable {
        if(m_nra != null) {
            m_nra.finalize()
        }
        if(m_files != null) {
            m_files.finalize()
        }
        if(provision != null) {
            provision.finalize()
        }
    }

    // Machine info
    public Constants.ROLE_TYPE getRole() {
        return m_machineInfo.getRole()
    }

    public Constants.OSTYPE getOSType() {
        return m_machineInfo.getOs_type()
    }

    public Constants.OSVERSION getOSVersion() {
        return m_machineInfo.getOs_version()
    }

    public Constants.OSEDITION getOSEdition() {
        return m_machineInfo.getOsEdition()
    }

    public Constants.OSLANGUAGE getOSLanguage() {
        return m_machineInfo.getOsLanguage()
    }

    boolean isAptBased() {
        return m_machineInfo.isAptBased()
    }
    boolean isYumBased() {
        return m_machineInfo.isYumBased()
    }

    String getOriginalName() {
        return m_machineInfo.getOriginalName()
    }

    String getName() {
        return m_machineInfo.getName()
    }

    String getDomain() {
        return m_machineInfo.getDomainName(m_aasdk.Config.getDomain())
    }

    String getFqdn() {
        return this.getName() + "." + this.getDomain()
    }

    public Constants.BITNESS getOSBitness() {
        return m_machineInfo.bitness
    }

    public Integer getBootOrder() {
        return m_machineInfo.bootOrder
    }

    public MachineInfo getMachineInfo(){
        return m_machineInfo
    }

    public MachineCapabilities getMachineCapabilities(){
        if (null == m_machineCapabilities) {
            m_machineCapabilities = new MachineCapabilities(m_machineInfo)
        }
        return m_machineCapabilities
    }
    
    public String getVCenterName() {
        m_aasdk.getConfig().getVCenterName(m_machineInfo.vCenterId)
    }

    public String getDatastoreName() {
        m_aasdk.getConfig().getDatastoreName(m_machineInfo.datastoreId)
    }

    public String getClusterName() {
        m_aasdk.getConfig().getClusterName(m_machineInfo.clusterId)
    }

    public String getClusterType() {
        m_aasdk.getConfig().getClustersEx().get(m_machineInfo.clusterId)?.Type
    }

    public String getNetworkName(int index = 0) {
        m_aasdk.getConfig().getNetworkName(m_machineInfo.networks[index])
    }

    public boolean setOverwriteExisting(boolean overwrite) {
        if (getFilesInterface() != null) {
            m_files.overwriteExisting = overwrite
            return true
        } else {
            m_aasdk.Log.Error("Cannot getFilesInterface() for ${this.getName()}")
            return false
        }
    }

    public ArrayList<DeploymentItem> getDeploymentItems() {
        return new ArrayList<DeploymentItem>(m_machineInfo.deploymentItems)
    }

    boolean hasStaticIpAddress() {
        return this.m_machineInfo.hasStaticIpAddress()
    }

    public ArrayList<NetworkAdapter> getNetworkAdapters(boolean queryProvisioning = false) {
        if(m_machineInfo.getNetworkAdapters() == null || queryProvisioning) {
            m_machineInfo.networkAdapters = provision.getNetworkAdapters()
        }
        return m_machineInfo.getNetworkAdapters()
    }

    String getIPAddress(boolean queryProvisioning = false) {
        return getIPAddressEx(queryProvisioning, true, 30)
    }

    String getIPAddressEx(boolean queryProvisioning = false, boolean queryIfInvalid = false, int queryTimeout = 5) {
        m_aasdk.Log.Info(">>> Entering ${Thread.currentThread().stackTrace[2].className}.${Thread.currentThread().stackTrace[2].methodName}()")
        boolean doQuery = queryProvisioning
        if(queryIfInvalid && !this.m_machineInfo.isIpAddressValid(this.m_machineInfo.getIpAddress())) {
            doQuery = true
        }
        if(this.m_machineInfo.provisioning == Constants.PROVISION_TYPE.PARALLELS || doQuery) {
            //Arch: If we need to query for the IP, this jus getsNetworkAdapters, where is the IP being set?  Bills answer:  From vmtoolsd if installed.  That way VSphere (provision obj) knows the IP.
            if(FEServerBase.isFEServerRole(m_machineInfo.role)) {
                String addr=provision.getIpAddress(queryTimeout)
                if (this.m_machineInfo.isIpAddressValid(addr)) {
                    this.m_machineInfo.ipAddress = addr
                    m_aasdk.Log.Trace("Machine.getIPAddressEx:  FEServer derived system with vmtoolsd derived address")
                } else {
                    m_aasdk.Log.Trace("Machine.getIPAddressEx:  FEServer derived system with no vmtoolsd available - using default IP addr")
                }
            } else if (m_machineInfo.role == Constants.ROLE_TYPE.SIEM) {
                m_aasdk.Log.Trace("Machine.getIPAddressEx: Skip call to getNetworkAdapters(), turns up empty for SIEM")
                this.m_machineInfo.ipAddress = provision.getIpAddress(queryTimeout)
            } else if (m_machineInfo.role == Constants.ROLE_TYPE.SWG) {
                m_aasdk.Log.Trace("Machine.getIPAddressEx: Skip call to getNetworkAdapters(), turns up empty for SWG")
                this.m_machineInfo.ipAddress = provision.getIpAddress(queryTimeout)
            } else if (m_machineInfo.role == Constants.ROLE_TYPE.SOSERVER) {
                m_aasdk.Log.Trace("Machine.getIPAddressEx: Skip call to getNetworkAdapters(), turns up empty for SOSERVER")
                this.m_machineInfo.ipAddress = provision.getIpAddress(queryTimeout)
            }
            else if (m_machineInfo.role == Constants.ROLE_TYPE.EDRSERVER) {
                m_aasdk.Log.Trace("Machine.getIPAddressEx: Skip call to getNetworkAdapters(), turns up empty for EDRServer")
                this.m_machineInfo.ipAddress = provision.getIpAddress(queryTimeout)
            }
            else if (m_machineInfo.role == Constants.ROLE_TYPE.EDRSERVER) {
                m_aasdk.Log.Trace("Machine.getIPAddressEx: Skip call to getNetworkAdapters(), turns up empty for EDRServer...")
                this.m_machineInfo.ipAddress = provision.getIpAddress(queryTimeout)
            } else if(m_machineInfo.role == Constants.ROLE_TYPE.TIESERVER
                    && null != Config.nullOrValue(Config.getUserParamItem("ConfigureTIE"))
                    && Config.getUserParamItem("ConfigureTIE").toString().toLowerCase() == "false") {
                m_aasdk.Log.Info("Machine.getIPAddressEx: Skip call to getNetworkAdapters(), turns up empty as ConfigureTIE is set to false...")
                this.m_machineInfo.ipAddress = provision.getIpAddress(queryTimeout)
            }
            else {
                if(getNetworkAdapters(true) == null) {
                    m_aasdk.Log.Error("Machine.updateNetworkAdapters unable to set networkAdapters, trying to get ipAddress the old way")
                    this.m_machineInfo.ipAddress = provision.getIpAddress(queryTimeout)
                }
            }
        }
        return this.m_machineInfo.getIpAddress()
    }

    public ArrayList<String> getIpAddresses(){
        return provision.getIpAddresses()
    }

    boolean setIPAddress(String ip) {
        this.m_nra = null
        this.m_prov = null
        this.m_machineInfo.setIpAddress(ip)
        this.resetFilesInterface()
        return true
    }

    ArrayList<String> getRequiredArtifacts() {
        return this.m_machineInfo.requiredArtifacts
    }

    String getCustomAttribute(String key) {
        if(provision instanceof VSphere) {
            return provision.getCustomAttribute(key)
        }
        else if(provision instanceof GCP) {
            return provision.getCustomAttribute(key)
        }
        return null
    }

    void setCustomAttribute(String key, String value) {
        if(provision instanceof VSphere) {
            provision.setCustomAttribute(key, value)
        }
    }

    // power states
    public boolean powerOn(boolean resetIP=true) {
        // AUTOMATIOO-8418: Force the VM to get a new IP address after any power or network event
        if(resetIP) {
            setIPAddress(null)
        }
        return provision.powerOn(true, false)
    }

    public boolean powerOnWithReset() {
        // AUTOMATIOO-8418: Force the VM to get a new IP address after any power or network event
        setIPAddress(null)
        return provision.powerOn(true, true)
    }

    public boolean powerOnAsync() {
        // AUTOMATIOO-8418: Force the VM to get a new IP address after any power or network event
        setIPAddress(null)
        return provision.powerOnAsync(true)
    }

    public boolean restartNIC() {
        // AUTOMATIOO-8418: Force the VM to get a new IP address after any power or network event
        setIPAddress(null)
        if(VSphere.class == getProvision().getClass()) {
            VSphere vsphereProv = getProvision() as VSphere
            return vsphereProv.restartNIC()
        }
        return true
    }

    public boolean powerOff() {
        return provision.powerOff()
    }

    public boolean updateGPOandReboot() {
        boolean toRet = false
        if(Constants.OSTYPE.WINDOWS == getOSType()) {
            AResult theRes = executeAsync('gpupdate /force', 300, true)
            if(Constants.RESULT_TYPE.SUCCESS == theRes.ResultType) {
                toRet = rebootAndWaitForNra(300, true)
                if(!toRet){
                    m_aasdk.Log.Error("Failed to reboot ${this.getName()}")
                }
            } else {
                m_aasdk.Log.Error("Failed to perform GPO update on ${this.getName()}")
            }
        }
        return toRet
    }

    public boolean shutdown(boolean forcePoweroff = false) {
        int maxWaitTime = Constants.secondsToMilliseonds(120)
        int sleepTimeSec = 4
        int execTimeout = 5
        boolean needShutdowmFromVmTools = true
        if(machineInfo.getIpAddress() != null && getNra().isRunning(5, 0)) {
            m_aasdk.Log.Trace("shutdown(): NRA is up... shutdown with it")
            AResult theRes
            if(Constants.OSTYPE.WINDOWS == getOSType()) {
                theRes = executeAsync("c:\\windows\\system32\\shutdown.exe /s /f /t 3 /c \"Shutdown via NPS\"", execTimeout, false, 3)
            }
            else if(m_machineInfo.os_version.id.contains("BSD")) {
                theRes = getNra().executeAsync("shutdown -p now \"Shutdown via NPS\"", execTimeout, false, 5, true)
            }
            else {
                theRes = getNra().executeAsync("shutdown -h now \"Shutdown via NPS\"", execTimeout, false, 5, true)
            }
            m_aasdk.Log.Trace("shutdown(): theRes = ${theRes}")
            needShutdowmFromVmTools = Constants.RESULT_TYPE.SUCCESS != theRes.ResultType
        }

        if(needShutdowmFromVmTools) {
            m_aasdk.Log.Trace("shutdown(): NRA is not running or we were unable to shutdown with it. Shutdown with vSphere")
            if (FEServerBase.isFEServerRole(machineInfo.getRole())
                && FEServerBase.isRoleFullConfigurationDisabled(machineInfo.getRole(), m_aasdk)) {
                //FEServerBase derivatives may be provion-only via userparams.  If this is the case, vmtoolsd is not present and we can't do a tidy shutdown.
                //This allows us to snapshot the provision-only state of a FEServerBase derivative after provision-only treatment.
                m_aasdk.Log.Trace("shutdown(): ${machineInfo.getRole().getId()} ${machineInfo.getName()} has not VMToolsD.  Will power off hard if required")
                forcePoweroff=true //ensure we hard power when we discover, below, that the machine is still running
            } else {
                provision.shutdownAsync()
            }

        }

        m_aasdk.Log.Trace("shutdown(): Sleeping ${sleepTimeSec} seconds before returning.")
        Thread.sleep(Constants.secondsToMilliseonds(sleepTimeSec))

        boolean isRunning = this.isMachineRunning()
        m_aasdk.Log.Trace("shutdown(): isRunning = ${isRunning}")
        long elapsedTimeMs = 0
        while(isRunning && elapsedTimeMs < maxWaitTime) {
            m_aasdk.Log.Trace("shutdown(): Waiting for machine to shutdown ${elapsedTimeMs}")
            Thread.sleep(2500)
            elapsedTimeMs += 2500
            isRunning = this.isMachineRunning()
        }

        if(!isRunning){
            m_aasdk.Log.Trace("shutdown(): Successfully shutdown ${this.m_machineInfo.name}.")
            return true
        }else{
            m_aasdk.Log.Trace("shutdown(): Failed to shutdown ${this.m_machineInfo.name}. Running provision.shutdown() explicitly.")
            boolean wasShutdown = provision.shutdown()
            if(!wasShutdown) {
                m_aasdk.Log.Warn("shutdown(): Shutdown failed on VM ${this.m_machineInfo.name}")
                if(forcePoweroff) {
                    m_aasdk.Log.Warn("shutdown(): Forcing provision.powerOff of VM ${this.m_machineInfo.name}")
                    return provision.powerOff()
                }
            }
            return wasShutdown
        }
    }

    public boolean shutdownAsync() {
        return provision.shutdownAsync()
    }

    public boolean resetHard() {
        // AUTOMATIOO-8418: Force the VM to get a new IP address after any power or network event
        setIPAddress(null)
        return provision.resetHard()
    }

    public boolean shutdownNRA() {
        return Constants.RESULT_TYPE.SUCCESS == getNra().shutdownNRA().ResultType
    }

    public boolean isMachineRunning() {
        if(provision == null) {
            //don't call NRA.isRunning if we don't have an ip address
            if(getIPAddressEx(false, false, 0) != null) {
                return getNra().isRunning(5, 0)
            } else {
                throw new Exception("Machine.isMachineRunning: Unable to check if machine is running, no ip address and this.provision is null!")
            }
        } else {
            return provision.isPoweredOn()
        }
    }

    public boolean reboot(int timeToLive = 5){
        boolean toRet = false
        if(getNra().isRunning(5, 2)) {
            m_nraStartupTime = getNra().getStartupTime()
            m_aasdk.Log.Trace("reboot(): NRA is up... reboot with it: ${m_nraStartupTime}")
            String timingName = "Reboot ViaNra ${this.m_machineInfo.masterVM} ${this.m_machineInfo.osLanguage.getId()}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                AResult theRes = getNra().reboot(timeToLive)
                toRet = Constants.RESULT_TYPE.SUCCESS == theRes.ResultType
            } catch (Exception e) {
                m_aasdk.Log.Error("Exception rebooting via NRA: ", e)
                toRet = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Reboot ViaNra", timingName, toRet, this.m_machineInfo,null,this.m_machineInfo.name)
            }
        } else {
            m_aasdk.Log.Trace("reboot(): NRA is not running. Reboot with Provision")
            toRet = provision.reboot()
        }
        m_aasdk.Log.Trace("reboot(): ${toRet}")
        if(toRet) {
            // AUTOMATIOO-8418: Force the VM to get a new IP address after any power or network event
            if (!Config.isRunningInDirtyLab()) {  //Never reset IP in dirty lab!
                setIPAddress(null)
            }
        }
        return toRet
    }

    // provisioning
    public boolean canProvision()
    {
        if(null == provision){
            m_aasdk.Log.Error("Null provisioning. Unable to clone VM.")
            return false
        }

        if(GCP.class == provision.getClass() || Parallels.class == provision.getClass()) {
            m_aasdk.Log.Trace("canProvision(): provisioning is GCP or Parallels so assuming VM can be provisioned")
            return true
        }

        if(null != provision && AWS.class == provision.getClass()) {
            m_aasdk.Log.Trace("canProvision(): provisioning is AWS so assuming VM can be provisioned")
            return true
        }

        if(VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            return vProv.isCloneable()
        }

        m_aasdk.Log.Error("Provisioning type unsupported. Unable to clone VM.")
        return false
    }

    public boolean provisionMachine() {
        if(null != provision && AWS.class == provision.getClass()) {
            m_aasdk.Log.Trace("provisionMachine(): provisioning with AWS: ${this.m_machineInfo.getName()}")
            return provision.provision()
        }

        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            if(vProv.isCloneable()) {
                return provision.provision()
            } else {
                m_aasdk.Log.Warn("VM is not cloneable: ${this.m_machineInfo.getName()}")
                return false
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere. Unable to clone VM.")
            return false
        }
    }

    public boolean provisionMachineWithOva(String localOvfPath, Map<String, String> guestPropMap=null, maxUploadSec=1200) {
        boolean provisionStatus = false
        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            Integer retry = 0
            while( retry < 3 && !provisionStatus) {
                provisionStatus = vProv.deployOva(localOvfPath, guestPropMap, getMachineInfo().getClusterId(), maxUploadSec)
                if(provisionStatus)
                    provisionStatus &= provision.powerOnAsync(false)
                if (!provisionStatus) {
                    m_aasdk.Log.Warn("Failed to Provision OVA ${localOvfPath} Attempt: ${retry}")
                    retry++
                    delete()
                }
            }
        } else {
            provisionStatus = false
        }
        return provisionStatus
    }

    public boolean provisionMachineWithIso(String localIsoPath) {
        boolean provisionStatus = false
        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            Integer retry = 0
            while( retry < 3 && !provisionStatus) {
                provisionStatus = vProv.uploadIso(localIsoPath, m_machineInfo)
                if(provisionStatus)
                    m_aasdk.Log.Info("create VM from scratch begins")
                    provisionStatus &= vProv.createVmFromScratch(localIsoPath)
                if(provisionStatus)
                    m_aasdk.Log.Info("power on vm")
                    provisionStatus &= provision.powerOnAsync(false)

                if (!provisionStatus) {
                    m_aasdk.Log.Warn("Failed to Provision ISO ${localIsoPath} Attempt: ${retry}")
                    retry++
                    delete()
                }
            }
        } else {
            provisionStatus = false
        }
        return provisionStatus
    }

    public boolean removeIsoFromVm() {
        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            return vProv.removeIsoFromVm()
        }
        return false
    }

    public boolean provisionMachineAsync() {
        if(null == provision){
            m_aasdk.Log.Error("Null provisioning. Unable to clone.")
            return false
        }

        if(GCP.class == provision.getClass()) {
            return provision.provision()
        }

        if(Parallels.class == provision.getClass()) {
            m_aasdk.Log.Trace("provisionMachineAsync(): provisioning with Parallels: ${this.m_machineInfo.getName()}")
            return provision.provision()
        }

        if(null != provision && AWS.class == provision.getClass()) {
            m_aasdk.Log.Trace("provisionMachineAsync(): provisioning with AWS: ${this.m_machineInfo.getName()}")
            return provision.provision()
        }

        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            if(vProv.isCloneable()) {
                if(this.delayProvision()) {
                    m_aasdk.Log.Warn("VM should not be cloned now.")
                    return true
                } else {
                    return provision.provision()
                }
            } else {
                m_aasdk.Log.Warn("VM is not cloneable: ${this.m_machineInfo.getName()}")
                return false
            }
        }

        m_aasdk.Log.Error("Provisioning is not a supported type. Unable to clone VM async.")
        return false
    }

    public boolean renameVirtualMachine(String newName) {
        if(StringUtils.isEmpty(this.m_machineInfo.morId)) {
            m_aasdk.Log.Error("VM cannot be renamed since we don't have a morId for it: ${this.m_machineInfo.getName()}")
            return false
        }

        if(null != provision && VSphere.class == provision.getClass()) {
            m_aasdk.Log.Trace("VM with morId ${this.m_machineInfo.morId} will be renamed to ${newName}")
            if(provision.renameVirtualMachine(newName)) {
                m_aasdk.Log.Trace("Rename was successful!")
                this.m_machineInfo.name = newName
                return true
            } else {
                m_aasdk.Log.Warn("VM was not renamed: ${this.m_machineInfo.getName()}")
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere. Unable to rename VM.")
        }
        return false
    }

    private boolean uploadFileImpl(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=3, int timeout=10) {
        if (Constants.OSTYPE.WINDOWS == m_machineInfo.os_type || Constants.OSTYPE.MAC == m_machineInfo.os_type) {
            AResult theRes = getNra().uploadFile(sourceDir + "/" + sourceFileName, destinationDir + "/" + destinationFileName, retries, timeout)
            return Constants.RESULT_TYPE.SUCCESS == theRes.ResultType
        } else if (getFilesInterface() != null) {
            return m_files.uploadFile(sourceDir, destinationDir, sourceFileName, destinationFileName, retries)
        } else {
            m_aasdk.Log.Error("Unsupported OS for uploadFile: ${m_machineInfo.os_type}")
            return false
        }
    }

    private boolean uploadDirectoryImpl(String sourceDir, String destinationDir) {
        if (Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
            return getNra().uploadDirectory(sourceDir, destinationDir)
        } else if (getFilesInterface() != null) {
            return m_files.uploadDirectory(sourceDir, destinationDir)
        } else {
            m_aasdk.Log.Error("Unsupported OS for uploadDirectory: ${m_machineInfo.os_type}")
            return false
        }
    }

    private boolean downloadFileImpl(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=3) {
        if (Constants.OSTYPE.WINDOWS == m_machineInfo.os_type || Constants.OSTYPE.MAC == m_machineInfo.os_type || m_machineInfo.os_version.id.contains("BSD")) {
            AResult theRes = getNra().downloadFile(sourceDir + "/" + sourceFileName, destinationDir + "/" + destinationFileName)
            return Constants.RESULT_TYPE.SUCCESS == theRes.ResultType
        } else if (getFilesInterface() != null) {
            return m_files.downloadFile(sourceDir, destinationDir, sourceFileName, destinationFileName, retries)
        } else {
            m_aasdk.Log.Error("Unsupported OS for downloadFile: ${m_machineInfo.os_type}")
            return false
        }
    }

    // For Windows case-sensitivity check
    private boolean checkFileCountInDirectoriesImpl(String sourceDir, String destinationDir) {
        if (Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
            return getNra().matchFileCountInDirectories(sourceDir,destinationDir)
        } else {
            return true
        }
    }

    private boolean downloadDirectoryImpl(String sourceDir, String destinationDir) {
        if (Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
            return getNra().downloadDirectory(sourceDir, destinationDir)
        } else if (getFilesInterface() != null) {
            return m_files.downloadDirectory(sourceDir, destinationDir)
        } else {
            m_aasdk.Log.Error("Unsupported OS for downloadDirectory: ${m_machineInfo.os_type}")
            return false
        }
    }

    boolean delayProvision() {
        return this.m_machineInfo.delayProvision
    }

    boolean isNraRunning() {
        return getNra().isRunning(3, 2)
    }

    boolean waitForNra(long maxSecondsToWait = 600, long resetIntervalSec = 60) {
        if(Constants.ROLE_TYPE.SIEM == m_machineInfo.role) {
            m_aasdk.Log.Warn("waitForNra(): The machine is SIEM, so skip NRA availablity check")
            return true
        }
        if(Constants.ROLE_TYPE.SWG == m_machineInfo.role) {
            m_aasdk.Log.Warn("waitForNra(): The machine is SWG, so skip NRA availablity check")
            return true
        }
        if(Constants.ROLE_TYPE.SOSERVER == m_machineInfo.role) {
            m_aasdk.Log.Warn("waitForNra(): The machine is SOServer, so skip NRA availablity check")
            return true
        }
        if(m_machineInfo.role == Constants.ROLE_TYPE.TIESERVER
                && null != Config.nullOrValue(Config.getUserParamItem("ConfigureTIE"))
                && Config.getUserParamItem("ConfigureTIE").toString().toLowerCase() == "false") {
            m_aasdk.Log.Info("waitForNra(): Skip NRA availablity check as ConfigureTIE is set to false...")
            return true
        }
        if(Constants.ROLE_TYPE.EDRSERVER == m_machineInfo.role) {
            m_aasdk.Log.Warn("waitForNra(): The machine is EDR appliance, so skip NRA availablity check")
            return true
        }
        
        return getNra().waitForNraToBeUp(maxSecondsToWait, resetIntervalSec)
    }

    private static boolean isReachable(String addr, int openPort, int timeOutMillis) {
        // Any Open port on other machine
        // openPort =  22 - ssh, 80 or 443 - webserver, 25 - mailserver etc.
        boolean toRet = false
        Socket soc = new Socket()
        try {
            soc.connect(new InetSocketAddress(addr, openPort), timeOutMillis)
            toRet = true
        } catch (IOException ignore) {
            toRet = false
        } finally {
            if(null != soc) {
                soc.close()
            }
        }
        return toRet
    }

    public boolean rebootAndWaitForNra(long maxSecondsToWait = 600, boolean resetIfUnableToReboot = false, long ipResetIntervalSec = 10) {
        return rebootAndWaitForNraEx(maxSecondsToWait, resetIfUnableToReboot, ipResetIntervalSec)
    }

    private boolean rebootAndWaitForNraEx(long maxSecondsToWait = 600, boolean resetIfUnableToReboot = false, long ipResetIntervalSec = 10) {
        boolean toRet = false

        m_aasdk.Log.Info("rebootAndWaitForNraEx")
        // Use NRA startup time
        int elapsedWaitMS = 0
        if(!getNra().resetStartTime()) {
            m_aasdk.Log.Error("Unable to reset NRA's start time")
        }

        // Handle timing issues when rebooting an Apple ARM machine
        if (this.getClusterType() != null && this.getClusterType().toUpperCase().startsWith("MACARM")) {
            SimpleDateFormat dateFormatter = new SimpleDateFormat(Constants.LogFileNameDateFormat)
            String datetime = dateFormatter.format(new Date())
            String cmd = "sudo mv /var/db/timed/com.apple.timed.plist /var/db/timed/com.apple.timed.plist.prereboot${datetime}"
            AResult theRes = this.execute(cmd, 10, false)
            if (null != theRes && theRes.getExitCode() == 0) {
                m_aasdk.Log.Info("Renamed com.apple.timed.plist file pre-reboot")
            } else {
                m_aasdk.Log.Error("Renaming com.apple.timed.plist file pre-reboot failed or returned a null result. " +
                        "Will proceed with reboot. Command result: ${theRes}")
            }
        }

        if(!this.reboot()) {
            m_aasdk.Log.Error("reboot(): Could not ever reboot")
            if(resetIfUnableToReboot) {
                m_aasdk.Log.Warn("We'll attempt to hardReset the machine instead.")
                if(!this.resetHard()) {
                    m_aasdk.Log.Error("We were unable to hardReset the machine.")
                    return false
                }
                m_aasdk.Log.Debug("The hardReset appears to have been successful.")
            } else {
                return false
            }
        }
        return waitForRebootToOccur(maxSecondsToWait, ipResetIntervalSec)
        /*
        long endWaitTime = System.currentTimeMillis() + Constants.secondsToMilliseonds(maxSecondsToWait)
        long currentStartupTime = getNra().getStartupTime()
        while(currentStartupTime <= m_nraStartupTime && System.currentTimeMillis() < endWaitTime) {
            Thread.sleep(2500)
            elapsedWaitMS += 2500
            currentStartupTime = getNra().getStartupTime(elapsedWaitMS % 7500 == 0)
            if(elapsedWaitMS % 7500 == 0) {
                m_aasdk.Log.Trace("currentStartupTime: ${currentStartupTime} m_nraStartupTime = ${m_nraStartupTime}")
            }
        }
        if(currentStartupTime > m_nraStartupTime) {
            m_aasdk.Log.Trace("Reboot detected! currentStartupTime = ${currentStartupTime} previousTime = ${m_nraStartupTime}")
            toRet = true
            m_nraStartupTime = currentStartupTime
        } else {
            m_aasdk.Log.Error("Reboot was not detected!")
        }
        return toRet
        */
    }

    boolean waitForRebootToOccur(long maxSecondsToWait = 600, long previousStartupTime = 0) {
        boolean toRet = false
        if(previousStartupTime == 0L) {
            m_nraStartupTime = getNra().getStartupTime()
        } else {
            m_nraStartupTime = previousStartupTime
        }
        if(getNra().waitForNraToBeUp(maxSecondsToWait)) {
            try {
                long currentStartupTime = getNra().getStartupTime()
                m_aasdk.Log.Trace("waitForRebootToOccur(): Reboot detected! currentStartupTime = ${currentStartupTime} previousTime = ${m_nraStartupTime}")
                toRet = true
                List<Constants.ROLE_TYPE> appliance_roles = [Constants.ROLE_TYPE.DXLBROKER, Constants.ROLE_TYPE.TIESERVER,
                                                             Constants.ROLE_TYPE.MARSERVER, Constants.ROLE_TYPE.TDMSERVER,
                                                             Constants.ROLE_TYPE.ATDSERVER, Constants.ROLE_TYPE.SIEM,
                                                             Constants.ROLE_TYPE.SOSERVER]
                appliance_roles.addAll(FEServerBase.getFEServerRoles())
                if (Config.isRunningInDirtyLab()) {  //Recognize if we are running in dirtylab.  If so, we need the SQL Server to be in the ePO hosts file
                    appliance_roles.add(Constants.ROLE_TYPE.DATABASE)  //Necessary for reconnection to work properly in dirtylab
                }

                //If this was a reboot of an appliance machine, write its IP into C:\windows\system32\drivers\etc\hosts file on the ePO machine
                if(appliance_roles.contains(this.getRole())) {
                    //Get the IP address of the machine, it might have changed after the reboot.
                    m_aasdk.Log.Info("Detected reboot of the ${this.name} appliance machine. IP address after reboot: ${this.getIPAddress()}")
                    OSLayer osLayer = new OSLayer(m_aasdk)
                    ArrayList<Machine> epoMachines = osLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
                    ArrayList<Machine> machinesToUpdate = new ArrayList<>()
                    machinesToUpdate.add(this)
                    epoMachines.each {epoMachine ->
                        if(osLayer.writeToHostsFile(epoMachine, machinesToUpdate)) {
                            m_aasdk.Log.Info("writeToHostsFile() succeeded.")
                        } else {
                            m_aasdk.Log.Error("writeToHostsFile() failed.")
                        }
                    }
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("Caught exception in waitForRebootToOccur on ${this.m_machineInfo.name}", ex)
                toRet = false
            }
        } else {
            m_aasdk.Log.Error("Reboot has not occurred!")
        }
        return toRet
    }

    boolean connectToShare(String shareName, Constants.CREDENTIAL_TYPE credType ){
        Credential domainCreds = m_aasdk.Config.getCredentials(credType)
        String domain = domainCreds.getDomain()
        String password = domainCreds.getPassword()
        String userName = domainCreds.getUsername()
        String netShare = "net use \"${shareName}\" ${password} /user:${domain}\\${userName} /persistent:no"
        // AUTOMATIOO-5938 The Cache in CleanLab doesn't support having the domain specified.
        if(Constants.CREDENTIAL_TYPE.CACHE == credType) {
            netShare = "net use \"${shareName}\" ${password} /user:${userName} /persistent:no"
        }
        AResult result = this.execute(netShare, 600, true)
        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Info("Connecting to ${shareName} succeeded: ${result} and ${result.exitCode}")
            return true
        } else {
            m_aasdk.Log.Error("Connecting to ${shareName} failed: Result: ${result} and ${result.exitCode}")
            return false
        }
    }

    boolean disconnectShare(String shareName){
        String disconnect = "net use /delete \"${shareName}\""
        AResult result = this.execute(disconnect, 600, true)
        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Info("Disconnecting share ${shareName} succeeded: ${result} and ${result.exitCode}")
            return true
        } else {
            m_aasdk.Log.Error("Disconnecting share ${shareName} failed: ${result} and ${result.exitCode}")
            return false
        }
    }

    boolean disableIPv6Windows(){
        String disable = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Disable-NetAdapterBinding -Name '*' -ComponentID ms_tcpip6\""
        AResult result = this.execute(disable, 600, true)
        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Info("Disable-NetAdapterBinding succeeded: ${result} and ${result.exitCode}")
            return true
        } else {
            m_aasdk.Log.Error("Disable-NetAdapterBinding failed: ${result} and ${result.exitCode}")
            return false
        }
    }

    boolean enableIPv6Windows(){
        String enable = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Enable-NetAdapterBinding -Name '*' -ComponentID ms_tcpip6\""
        AResult result = this.execute(enable, 600, true)
        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Info("Enable-NetAdapterBinding succeeded: ${result} and ${result.exitCode}")
            return true
        } else {
            m_aasdk.Log.Error("Enable-NetAdapterBinding failed: ${result} and ${result.exitCode}")
            return false
        }
    }

    String getGlobalIPv6Address(){
        String globalIPv6 = ""
        ArrayList<String> allIps = this.getIpAddresses()

        // Use find to get the first one that matches our 'real host' criteria
        globalIPv6 = allIps.find { oneIp ->
            if(Config.isValidIpv6Address(oneIp)) {
                String lowerIp = oneIp.toLowerCase()
                // 1. Must be a Global Unicast Address (usually starts with 2 or 3) or Unique Local Address (fd00::/8)
                boolean isGlobal = lowerIp.startsWith("2") || lowerIp.startsWith("3") || lowerIp.startsWith("fd")
                // 2. Exclude potential Anycast/Service addresses (containing ffff:ffff)
                boolean isAnycast = lowerIp.contains("ffff:ffff")
                // 3. Exclude Loopback
                boolean isLoopback = (lowerIp == "::1")
                if (isGlobal && !isAnycast && !isLoopback) {
                    m_aasdk.Log.Info("Found Valid Host IPv6: ${oneIp}")
                    return true // This stops the 'find' loop and returns this IP
                }
            }
            return false
        } ?: "" // Fallback to empty string if none found

        m_aasdk.Log.Info("Final Selected IP: ${globalIPv6}")
        return globalIPv6
    }

    boolean setIPv6DNS(String serverAddress) {
        boolean toRet = false
        AResult dnsChange = null
        if(Constants.OSTYPE.WINDOWS == this.getOSType()) {
            String cmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-DnsClientServerAddress -InterfaceAlias '*' -ServerAddresses ('${serverAddress}')\""
            dnsChange = this.execute(cmd, 60, true)
            if(dnsChange && Constants.RESULT_TYPE.SUCCESS == dnsChange.ResultType) {
                m_aasdk.Log.Info("Successfully executed \"${cmd}\" on ${this.getName()}")
                toRet = true
            } else {
                m_aasdk.Log.Warn("Unable to execute \"${cmd}\" on ${this.getName()}")
            }
        } else if(Constants.OSTYPE.MAC == this.getOSType()) {
            String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).password
            String cmd = "sudo echo ${password} | sudo networksetup -setv6dns \"Ethernet\" ${serverAddress}"
            dnsChange = this.execute(cmd, 60, true)
            if(dnsChange && Constants.RESULT_TYPE.SUCCESS == dnsChange.ResultType) {
                m_aasdk.Log.Info("Successfully executed \"${cmd}\" on ${this.getName()}")
                toRet = true
            } else {
                m_aasdk.Log.Warn("Unable to execute \"${cmd}\" on ${this.getName()}")
            }
        } else if(Constants.OSTYPE.LINUX == this.getOSType()){
            String linuxPassword = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).password
            String resolvConfPath = "/etc/resolv.conf"
            String lineToAdd = "nameserver ${serverAddress}"
            //String cmd = "sudo echo ${linuxPassword} | sudo nmcli connection modify \"*\" ipv6.dns \"${serverAddress}\""
            String cmd = "sudo echo ${linuxPassword} | sudo sed -i '/nameserver 2607:8d40:42:3684::40/d' ${resolvConfPath} && echo \"${lineToAdd}\" | sudo tee -a ${resolvConfPath}"
            dnsChange = this.execute(cmd, 60, true)
            if(dnsChange && Constants.RESULT_TYPE.SUCCESS == dnsChange.ResultType) {
                m_aasdk.Log.Info("Successfully executed \"${cmd}\" on ${this.getName()}")
                toRet = true
            } else {
                m_aasdk.Log.Warn("Unable to execute \"${cmd}\" on ${this.getName()}")
            }
        }
        return toRet
    }

    public boolean waitForProvision() {
        if(this.delayProvision()) {
            m_aasdk.Log.Debug("waitForProvision(): Provisioning is delayed, so bailing out early here.")
            return true
        }
        if(null == provision) {
            m_aasdk.Log.Trace("provision == null")
            return false
        }

        if(null != provision && GCP.class == provision.getClass()) {
            //m_aasdk.Log.Info("waitForProvision(): provisioning is GCP so assuming VM is already provisioned")
            return true
        }

        if(null != provision && AWS.class == provision.getClass()) {
            m_aasdk.Log.Trace("waitForProvision(): provisioning is AWS so assuming VM is already provisioned")
            return true
        }

        if(GCP.class == provision.getClass() || Parallels.class == provision.getClass()) {
            m_aasdk.Log.Trace("waitForProvision(): provisioning is GCP or Parallels so assuming VM is already provisioned")
            return true
        }

        boolean provisionStatus = true
        if(VSphere.class == provision.getClass()) {
            if(VSphereBase.canCustomizeOS(this.machineInfo)) {
                provisionStatus &= provision.waitForCustomizationToFinish()
                if(this.getOSVersion().id.contains("UBU") && !provisionStatus) {
                    m_aasdk.Log.Warn("Ubuntu Guest Customizations failed. Reboot and try again.")
                    provisionStatus = provision.reboot()
                    provisionStatus &= provision.waitForCustomizationToFinish()
                }
                if(!provisionStatus) {
                    m_aasdk.Log.Error("Failed waiting for Guest Customizations.")
                    return provisionStatus
                }
            }
            provisionStatus &= provision.waitForGuestOperationsReady()
            // Run this for Ubuntu 1804 and above, issue description and resolution links: https://kb.vmware.com/s/article/82229, https://bugs.launchpad.net/netplan/+bug/1759532/comments/3
            if(provisionStatus
                    && (this.getOSVersion().id.startsWith("UBU") || this.getOSVersion().id.startsWith("MINT"))
                    && this.isMachineNewerThan(Constants.OSVERSION.UBUNTU1804DSK)) {
                m_aasdk.Log.Info("Working around Ubuntu/Mint duplicate IP address issue.")
                Credential sshCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX)
                long pid = -1
                int retries = 3
                while (pid == -1L && retries > 0) {
                    pid = provision.startProgramInGuest(username: sshCreds.getRootUsername(), password: sshCreds.getRootPassword(), programPath: "/bin/rm", arguments: "/etc/machine-id")
                    if(pid != -1L) {
                        pid = provision.startProgramInGuest(username: sshCreds.getRootUsername(), password: sshCreds.getRootPassword(), programPath: "/usr/bin/touch", arguments: "/etc/machine-id")
                    } else {
                        m_aasdk.Log.Warn("Failed to delete and create /etc/machine-id file on ${this.getName()}. Reboot and try again.")
                    }
                    // We cannot reboot here since we're not guaranteed the machine has gone down (and back up)
                    // before we hit waitForGuestOperationsReady().  That is a shortcoming of provision.reboot()
                    m_aasdk.Log.Info("Calling shutdown() and then powerOnAsync()")
                    provisionStatus = provision.shutdown()
                    provisionStatus &= provision.powerOnAsync(false)
                    provisionStatus &= provision.waitForGuestOperationsReady()
                    retries--
                }
            }
            return provisionStatus
        } else {
            m_aasdk.Log.Error("waitForProvision(): Provisioning is not vSphere. Cannot wait for provisioning.")
        }
        m_aasdk.Log.Trace("waitForProvision(): ${provisionStatus}")
        return provisionStatus
    }

    public boolean createSnapshot(String snapshotName, boolean memory = false) {
        boolean result = false
        if(null != provision && (VSphere.class == provision.getClass() || AWS.class == provision.getClass() || GCP.class == provision.getClass())) {
            String timingName = "CreateSnapshot ${this.machineInfo.masterVM} ${this.machineInfo.osLanguage.getId()}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                if(VSphere.class == provision.getClass()) {
                    result = getVSphereMachine().createSnapshot(snapshotName, memory)
                }
                else if(AWS.class == provision.getClass()) {
                    AWS provisonAWS = provision as AWS
                    result = provisonAWS.createSnapshot(snapshotName)
                }
                else if(GCP.class == provision.getClass()) {
                    GCP provisionGCP = provision as GCP
                    result = provisionGCP.createSnapshot(snapshotName.toLowerCase())
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to create snapshot for ${this.m_machineInfo.name} - ${ex.message}")
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("CreateSnapshot", timingName, result, this.m_machineInfo)
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere or AWS or GCP. Unable to create snapshot.")
        }
        return result
    }

    public boolean deleteSnapshot(String snapshotName, boolean deleteAllChildren = false) {
        boolean result = false
        if(null != provision && (VSphere.class == provision.getClass() || AWS.class == provision.getClass() || GCP.class == provision.getClass())) {
            String timingName = "DeleteSnapshot ${this.machineInfo.masterVM} ${this.machineInfo.osLanguage.getId()}"
            try {
                if(VSphere.class == provision.getClass()) {
                    result = getVSphereMachine().deleteSnapshot(snapshotName, deleteAllChildren)
                }
                else if(AWS.class == provision.getClass()) {
                    AWS provisonAWS = provision as AWS
                    result = provisonAWS.deleteSnapshot(snapshotName)
                }
                else if(GCP.class == provision.getClass()) {
                    GCP provisonGCP = provision as GCP
                    result = provisonGCP.deleteSnapshot(snapshotName.toLowerCase())
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to remove snapshot ${this.m_machineInfo.name} - ${ex.message}")
            }  finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("DeleteSnapshot", timingName, result, this.m_machineInfo)
            }
        }  else {
            m_aasdk.Log.Error("Provisioning is not vSphere or AWS or GCP. Unable to remove snapshot.")
        }
        return result
    }

    public boolean checkIfSnapshotExists(String snapshotName) {
        if(null != provision && (VSphere.class == provision.getClass() || AWS.class == provision.getClass() || GCP.class == provision.getClass())) {
            try {
                if(VSphere.class == provision.getClass()) {
                    return getVSphereMachine().checkIfSnapshotExists(snapshotName)
                }
                else if(AWS.class == provision.getClass()) {
                    AWS provisonAWS = provision as AWS
                    return provisonAWS.checkIfSnapshotExists(snapshotName)
                }
                else if(GCP.class == provision.getClass()) {
                    GCP provisonGCP = provision as GCP
                    return provisonGCP.checkIfSnapshotExists(snapshotName)
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to check if snapshot exists for ${this.m_machineInfo.name} - ${ex.message}")
                return false
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere or AWS. Unable to check if snapshot exists.")
            return false
        }
    }

    /**
     * Check if a VM exists
     * @return -1 if we were unable ask provision client<br>
     *          0 if the VM does not exist<br>
     *          1 if the VM exists<br>
     */
    public int checkIfVMExistsEx() {
        return provision.checkIfVMExists()
    }

    public Date getSnapshotCreateDate(String snapshotName) {
        if(null != provision && (VSphere.class == provision.getClass() || AWS.class == provision.getClass())) {
            try {
                return getVSphereMachine().getSnapshotCreateDate(snapshotName)
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to get snapshot create date for ${this.m_machineInfo.name} - ${ex.message}")
                return null
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere or AWS. Unable to find snapshot.")
            return null
        }
    }

    public boolean removeSnapshotChildren(String snapshotName) {
        if(null != provision && VSphere.class == provision.getClass()) {
            try {
                return getVSphereMachine().deleteSnapshotChildren(snapshotName)
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to remove snapshot children for ${this.m_machineInfo.name} - ${ex.message}")
                return false
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere. Unable to remove snapshot children.")
            return false
        }
    }

    public boolean removeAllSnapshots() {
        if(null != provision && (VSphere.class == provision.getClass() || AWS.class == provision.getClass() || GCP.class == provision.getClass())) {
            try {
                if(VSphere.class == provision.getClass()) {
                    return getVSphereMachine().deleteAllSnapshots()
                }
                else if(AWS.class == provision.getClass()) {
                    AWS provisonAWS = provision as AWS
                    return provisonAWS.deleteAllSnapshots()
                }
                else if(GCP.class == provision.getClass()) {
                    GCP provisonGCP = provision as GCP
                    return provisonGCP.deleteAllSnapshots()
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to remove all snapshots for ${this.m_machineInfo.name} - ${ex.message}")
                return false
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere or AWS. Unable to remove all snapshots.")
            return false
        }
    }

    public boolean revertToSnapshot(String snapshotName) {
        String timingName = "RevertSnapshot ${this.machineInfo.masterVM} ${this.machineInfo.osLanguage.getId()}"
        boolean toRet = false
        if(null != provision && (VSphere.class == provision.getClass() || AWS.class == provision.getClass() || GCP.class == provision.getClass())) {
            try {
                m_aasdk.Log.StartTiming(timingName)
                if(VSphere.class == provision.getClass()) {
                    toRet = getVSphereMachine().revertToSnapshot(snapshotName)
                }
                else if(AWS.class == provision.getClass()) {
                    AWS provisonAWS = provision as AWS
                    toRet = provisonAWS.revertToSnapshot(snapshotName)
                }
                else if(GCP.class == provision.getClass())
                {
                    GCP provisionGCP = provision as GCP
                    toRet = provisionGCP.revertToSnapshot(snapshotName)
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to revert to snapshot ${snapshotName} for ${this.m_machineInfo.name} - ${ex.message}")
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("RevertSnapshot", timingName, toRet, this.m_machineInfo)
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere or AWS. Unable to revert to snapshot.")
        }
        return toRet
    }

    public boolean delete() {
        m_aasdk.Helper.fatalOnDenyName(this.m_machineInfo.name)

        String timingName = "DeleteVM ${this.machineInfo.masterVM} ${this.machineInfo.osLanguage.getId()}"
        boolean toRet = false
        try {
            m_aasdk.Log.StartTiming(timingName)
            toRet = provision.delete()
        } catch(Exception ex){
            m_aasdk.Log.Error("Caught exception deleting machine ${this.name}", ex)
        } finally {
            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("DeleteVM", timingName, toRet, m_machineInfo)
        }
        m_prov = null
        return toRet
    }

    public boolean deletePodFolder() {
        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            return vProv.deletePodFolder()
        } else {
            return true
        }
    }

    String attachDiskToAnotherVM(Machine targetVmMachine, String sourceDiskName = "Hard disk 1") {
        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            return vProv.attachDiskToAnotherVM(targetVmMachine.getName(), sourceDiskName)
        } else {
            return null
        }
    }

    String getDiskLabelByFileName(String diskFileName) {
        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            return vProv.getDiskLabelByFileName(diskFileName)
        } else {
            return null
        }
    }

    boolean removeDiskFromVM(String diskName = "Hard disk 1") {
        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            return vProv.removeDiskFromVM(diskName)
        } else {
            return false
        }
    }


    private boolean isIdle(boolean useNra = false) {
        if(useNra && Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
            return getNra().isIdle()
        } else if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            return vProv.isIdle()
        } else {
            return true
        }
    }

    boolean waitForIdle(int pollIntervalSec, int maxWaitSec, boolean useNra = false) {
        int elapsedTimeSec = 0

        boolean firstMeasure = isIdle(useNra)
        Thread.sleep(Constants.secondsToMilliseonds(pollIntervalSec))
        elapsedTimeSec += pollIntervalSec
        boolean secondMeasure = isIdle(useNra)

        while((!firstMeasure || !secondMeasure) && elapsedTimeSec < maxWaitSec) {
            firstMeasure = secondMeasure
            Thread.sleep(Constants.secondsToMilliseonds(pollIntervalSec))
            secondMeasure = isIdle(useNra)
            m_aasdk.Log.Trace("waitForIdle: ${firstMeasure} ${secondMeasure} ${elapsedTimeSec}")
            //myRet = firstMeasure && secondMeasure
            elapsedTimeSec += pollIntervalSec
        }
        if(elapsedTimeSec >= maxWaitSec || !firstMeasure || !secondMeasure) {
            return false
        }

        return true
    }

    // remoting/remote execution
    public boolean deployNRA() {
        boolean toReturn = false

        if(Constants.POD_TYPE.ORBIT_NODE == m_aasdk.Config.getPodType() &&
                (Constants.OSTYPE.MAC == this.m_machineInfo.os_type ||
                Constants.OSTYPE.LINUX == this.m_machineInfo.os_type)
        ) {
            m_aasdk.Log.Info("This is a MAC or Linux Orbit node. Skipping deployment of NRA")
            return true
        }

        // attempt to deploy NRA 3 times
        if(this.isMachineRunning()) {
            m_aasdk.Log.Info("Deploying NRA to: ${m_machineInfo.name}")
            int retries = 3
            int attempts = 0
            while (attempts < retries) {
                if(getNra().deploy()) {
                    m_aasdk.Log.Info("NRA was successfully deployed to: ${m_machineInfo.name}")
                    attempts = retries
                    toReturn = true
                } else {
                    attempts++
                    m_aasdk.Log.Warn("Failed to deploy NRA to machine: ${m_machineInfo.name} Will retry for the ${attempts} time.")
                    if (attempts < retries) {
                        Thread.sleep(10000)
                    }
                }
            }
        } else {
            m_aasdk.Log.Error("Failed to deploy NRA to ${m_machineInfo.name}. Machine is not running or does not exist.")
        }

        return toReturn
    }

    public AResult execute(String command, int timeoutSeconds, boolean prependCmd = false, int retries = 6, boolean async = true ) {
        if(this.OSVersion == Constants.OSVERSION.WINXP
                || this.OSVersion == Constants.OSVERSION.WIN2K3) {
            // TODO: Is this true?  If not, remove this if/then statement. If so, then use SRA.
            return new AResult(Constants.RESULT_TYPE.ERROR, "NativeRestAgent is not supported on WinXP and Win2k3", null)
        }

        if(async) {
            AResult result = getNra().executeAsync(command, timeoutSeconds, prependCmd, retries)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS){
                return result
            }
            else if(command.toUpperCase().contains("DRIVEENCRYPTION")) {
                return result
            }
            Thread.sleep(1500)
            return this.waitForExecuteAsync(result.PID, result.StartTime, timeoutSeconds, true)
        }
        return getNra().execute(command, timeoutSeconds, prependCmd, retries)
    }

    // TODO: Add methods for 'deleteFile', 'copyFile' method.
    public boolean createDirectory(String thePath) {
        return getNra().createDirectory(thePath)
    }

    public boolean deleteDirectory(String thePath) {
        return getNra().deleteDirectory(thePath)
    }

    public ArrayList<String> listDirectories(String thePath) {
        return getNra().remoteDirectoryList(thePath)
    }

    public ArrayList<String> listFiles(String thePath) {
        return getNra().remoteFileList(thePath)
    }

    public boolean dirExists(String thePath) {
        return getNra().directoryExists(thePath)
    }

    public boolean fileExists(String thePath) {
        return getNra().fileExists(thePath)
    }

    boolean renameDir(String sourceDir, String renamedDir) {
        return getNra().renameDir(sourceDir, renamedDir)
    }

    public AResult executeAsync(String command, int timeoutSeconds, boolean prependCmd = false, int retries = 5) {
        if(this.OSVersion == Constants.OSVERSION.WINXP
                || this.OSVersion == Constants.OSVERSION.WIN2K3) {
            // TODO: Is this true?  If not, remove this if/then statement. If so, then use SRA.
            return new AResult(Constants.RESULT_TYPE.ERROR, "NativeRestAgent is not supported on WinXP and Win2k3", null)
        } else {
            return getNra().executeAsync(command, timeoutSeconds, prependCmd, retries)
        }
    }

    private String readAsyncLogFile(String logPath) {
        String logResults = ""
        String downloadedLogPath = m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX, m_aasdk.Config.getLogDirectory(), name, new File(logPath).name)
        try {
            if(!downloadFile(logPath, downloadedLogPath)) {
                m_aasdk.Log.Warn("Unable to download the NRA log to get the results.")
                logResults = ""
            } else {
                logResults = new File(downloadedLogPath).readLines().join("\n")
            }
        } catch(Exception ex) {
            m_aasdk.Log.Warn("Failed to download async tasks log: ${ex.message}")
        }
        return logResults
    }

    public AResult getExecuteAsync(int id, int starttime) {
        if(this.OSVersion == Constants.OSVERSION.WINXP
                || this.OSVersion == Constants.OSVERSION.WIN2K3) {
            // TODO: Is this true?  If not, remove this if/then statement. If so, then use SRA.
            return new AResult(Constants.RESULT_TYPE.ERROR, "NativeRestAgent is not supported on WinXP and Win2k3", null)
        } else {
            AResult result = getNra().getExecuteAsync(id, starttime)
            result.result = readAsyncLogFile(result.OutputFile)
            return result
        }
    }

    public AResult waitForExecuteAsync(AResult initialResult, int timeout, boolean getResults = false) {
        if(null != initialResult) {
            return this.waitForExecuteAsync(initialResult.getPID(), initialResult.getStartTime(), timeout, getResults)
        }
        return new AResult(Constants.RESULT_TYPE.ERROR, "Cannot get Async result from NULL", null)
    }

    public AResult waitForExecuteAsync(int id, int starttime, int timeout, boolean getResults = false) {
        if(this.OSVersion == Constants.OSVERSION.WINXP
                || this.OSVersion == Constants.OSVERSION.WIN2K3) {
            // TODO: Is this true?  If not, remove this if/then statement. If so, then use SRA.
            return new AResult(Constants.RESULT_TYPE.ERROR, "NativeRestAgent is not supported on WinXP and Win2k3", null)
        } else {
            AResult result = getNra().waitForExecuteAsync(id, starttime, timeout)
            if (result.Finished && getResults) {
                result.result = readAsyncLogFile(result.OutputFile)
            }
            return result
        }
    }

    public boolean uploadFile(String sourceFile, String destinationFile) {
        String sourceDir = new File(sourceFile).getParent()
        if(this.getOSType() != Constants.OSTYPE.WINDOWS) {
            sourceDir = sourceDir.replace("\\", "/")
        }

        String destinationDir = new File(destinationFile).getParent()
        if(destinationFile.startsWith('/')) {
            destinationDir = destinationDir.replace('\\', '/')
        }

        String sourceFileName = new File(sourceFile).name
        String destinationFileName = new File(destinationFile).name
        if(sourceFileName.contains("idafree")) {
            destinationDir = "C:\\Program Files\\IDA Free 9.0\\"
        }
        return uploadFileImpl(sourceDir, destinationDir, sourceFileName, destinationFileName)
    }

    public boolean uploadFile(String sourceDir, String destinationDir, String fileName, int retries=3, int timeout = 10) {
        return uploadFileImpl(sourceDir, destinationDir, fileName, fileName, retries, timeout)
    }

    public boolean downloadFile(String sourceFile, String destinationFile) {
        String sourceDir = new File(sourceFile).getParent()
        String destinationDir = new File(destinationFile).getParent()
        if(sourceFile.startsWith('/')) {
            sourceDir = sourceDir.replace('\\', '/')
        }

        String sourceFileName = new File(sourceFile).name
        String destinationFileName = new File(destinationFile).name

        return downloadFileImpl(sourceDir, destinationDir, sourceFileName, destinationFileName)
    }

    public boolean downloadFile(String sourceDir, String destinationDir, String fileName, int retries=3) {
        return downloadFileImpl(sourceDir, destinationDir, fileName, fileName, retries)
    }

    // TODO: implement in NRA and just call the rest call
    public boolean deleteFile(String fileName) {
        String rmFileCommand
        fileName = Helper.sanitizePathForRemoteMachine(fileName, m_machineInfo.os_type)
        if (getOSType() == Constants.OSTYPE.WINDOWS) {
            rmFileCommand = "del /f /q \"${fileName}\""
        } else {
            rmFileCommand = "rm -rf \"${fileName}\""
        }
        AResult result = execute(rmFileCommand, 10, true)
        if (result.exitCode != 0) {
            return false
        }
        return true
    }

    public String localizedPath(String... pathList) {
        return m_aasdk.Helper.joinPathsEx(OSType, pathList)
    }

    public String getNpsAutoDir() {
        return m_aasdk.Config.getAutomationDirNps(OSType)
    }

    public boolean unzip(String zipFile, String destinationDir, boolean delete = true) {
        boolean toRet = false
        if (OSType == Constants.OSTYPE.WINDOWS) {
            // unzip, overwrite existing files without prompt
            if (!(execute("${m_aasdk.Config.getAutomationDir()}/7-Zip/7z.exe e \"${zipFile}\" -o\"${destinationDir}\" -aoa -spf", 3000, true).exitCode == 0)) {
                m_aasdk.Log.Error("Unable to unzip ${zipFile} on target machine ${name}")
                return false
            }
            toRet = true
        } else if (OSType == Constants.OSTYPE.LINUX) {
            // TODO: Replace with 'isAptBased' at some point.
            if(OSVersion.id.startsWith("UBU")) {
                if (!(execute("/usr/bin/unzip -o ${zipFile} -d ${destinationDir}", 3000, true).exitCode == 0)) {
                    m_aasdk.Log.Error("Unable to unzip ${zipFile} on target machine ${name}")
                    return false
                }
                toRet = true
            } else {
                m_aasdk.Log.Error("unzip is not implemented for this OSVersion: ${OSVersion.id}")
                return false
            }
        } else if (OSType == Constants.OSTYPE.MAC) {
            m_aasdk.Log.Error("unzip is not implemented for this OSVersion: ${OSVersion.id}")
            return false
        } else {
            return false
        }
            if (delete) {
                if (!deleteFile(zipFile)) {
                    m_aasdk.Log.Error("Unable to delete ${zipFile} on target machine ${name}")
                }
            }
        return toRet
        }

    public boolean uploadDirectory(String sourceDir, String destinationDir, boolean zip = true) {
        if (getFilesInterface() != null) {
            if (zip && OSType == Constants.OSTYPE.WINDOWS) {
                // zip up directory if it hasn't been already
                m_aasdk.Log.Info("Uploading directory ${sourceDir} to ${destinationDir} for ${this.name}")
                String pathTo7ZipExe = m_aasdk.getConfig().projectRoot + "/appLayer/7-Zip/7z.exe"
                while(sourceDir.endsWith("\\") || sourceDir.endsWith("/")){
                    sourceDir = sourceDir.substring(0, sourceDir.length()-1)
                }
                String srcDirName = sourceDir.substring(sourceDir.lastIndexOf("\\")+1);
                String outputZip = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), srcDirName + ".zip")
                if(new File(outputZip).exists()) {
                    m_aasdk.Log.Debug("Zip file ${outputZip} exists, deleting it before creating the zip file")
                    new File(outputZip).delete()
                }
                Process zipThisDirectory = "${pathTo7ZipExe} a \"${outputZip}\" \"${sourceDir}\\*\"".execute()
                zipThisDirectory.waitFor()
                if(!(zipThisDirectory.exitValue() == 0)) {
                    m_aasdk.Log.Error("Failed to zip the directory ${sourceDir}, error thrown was ${zipThisDirectory.getErrorStream()}")
                    return false
                }
                // copy .zip to destination
                String zipName = new File(outputZip).name
                String zipDestinationDir
                m_aasdk.Log.Trace("destinationDir = ${destinationDir}")
                try {
                    zipDestinationDir = new File(destinationDir).parentFile.absolutePath
                    m_aasdk.Log.Trace("try zipDestinationDir = ${zipDestinationDir}")
                } catch (all){
                    // Root directory, no parent file
                    zipDestinationDir = new File(destinationDir).getAbsolutePath()
                    m_aasdk.Log.Trace("catch zipDestinationDir = ${zipDestinationDir}")
                }
                if (!uploadFile(new File(outputZip).parentFile.absolutePath, zipDestinationDir, zipName)) {
                    m_aasdk.Log.Error("Failed to upload the zipped directory ${outputZip}")
                    return false
                }
                String sourceFile = m_aasdk.Config.joinPaths(zipDestinationDir, zipName)
                m_aasdk.Log.Trace("sourceFile = ${sourceFile}")
                if (!unzip(sourceFile, destinationDir.replace("/", "\\"))) {
                    m_aasdk.Log.Error("Failed to unzip the zipped directory ${outputZip}")
                    return false
                }
                Process deleteZipFile = "cmd /C del /f \"${outputZip}\"".execute()
                deleteZipFile.waitFor()
                if(!(deleteZipFile.exitValue() == 0)) {
                    m_aasdk.Log.Error("Failed to delete zipped file ${outputZip}, error thrown was ${deleteZipFile.getErrorStream()}")
                }
                return true
            } else {
                m_aasdk.Log.Info("Uploading directory ${sourceDir} to ${destinationDir} for ${this.name}")
                return uploadDirectoryImpl(sourceDir, destinationDir)
            }
        } else {
            m_aasdk.Log.Error("Unsupported OS for uploadDirectory: ${m_machineInfo.os_type}")
            return false
        }
    }

    public boolean downloadDirectory(String sourceDir, String destinationDir) {
        return downloadDirectoryImpl(sourceDir, destinationDir)
    }

    public boolean checkFileCountInDirectories(String sourceDir, String destinationDir) {
        return checkFileCountInDirectoriesImpl(sourceDir, destinationDir)
    }

    Credential getCredentials() {
        if (m_machineInfo.os_type == Constants.OSTYPE.WINDOWS) {
            m_credentials = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN, this.getDomain())
        } else if (m_machineInfo.os_type == Constants.OSTYPE.LINUX) {
            m_credentials = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX)
        } else if (m_machineInfo.os_type == Constants.OSTYPE.MAC) {
            m_credentials = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC)
        } else {
            m_credentials = null
        }
        if(m_machineInfo.role == Constants.ROLE_TYPE.ACTIVEDIRECTORY) {
            Credential defaultCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
            m_credentials.username = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(this.m_machineInfo.osLanguage, defaultCreds.getUsername())
            m_credentials.password = defaultCreds.getPassword()
        }

        return m_credentials
    }

    public resetFilesInterface() {
        if(m_files != null) {
            m_files.finalize()
        }
        m_files = null
    }

    private getFilesInterface() {
        if(m_files == null) {
            if (m_machineInfo.os_type == Constants.OSTYPE.WINDOWS) {
                m_files = new SmbFilesTwo(getIPAddress().toString(),
                        m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN).getDomain(),
                        m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN).getUsername(),
                        m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN).getPassword(),
                        m_aasdk)
            } else if (m_machineInfo.os_type == Constants.OSTYPE.LINUX) {
                if(m_machineInfo.getRole() == Constants.ROLE_TYPE.ATDSERVER){
                    m_files = new SshJ(getIPAddress(),
                            "root",
                            m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootPassword(),
                            m_aasdk, 2222)
                } else if(m_machineInfo.getRole() == Constants.ROLE_TYPE.INTEROPCAAS){
                    m_files = new SshJ(getIPAddress(),"root",
                            m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE).getPassword(), m_aasdk, 22)
                } else if(FEServerBase.isFEServerRole(m_machineInfo.getRole())){
                    NRAgent nra = getNra()
                    if (nra && nra.isRunning()) {
                        m_aasdk.Log.Info("Machine::getFilesInterface for ${m_machineInfo.getRole().getId()} using NRAFiles" )
                        //If NRA is installed and running, use it so we don't have to worry about restricted keys
                        m_files = new NRAFiles(m_aasdk, nra)
                    } else {
                        m_aasdk.Log.Info("Machine::getFilesInterface for ${m_machineInfo.getRole().getId()} using SFTP" )
                        //NRA is not running on the machine, so we have to use SSHJ.  We may be, for example, installing NRA.
                        // Note that shell access via SSHJ may require restricted keys that are not available after initial app layer provisioning is complete.
                        Credential feCreds = m_aasdk.Config.getCredentials(FEServerBase.getCredentialsType())
                        m_files = new SshJ(getIPAddress(), feCreds.getUsername(), feCreds.getPassword(), m_aasdk, 22)
                        //prolog is required since the upload method uses shell to ensure folders exist before upload.
                        m_files.setPrologHandler(FEServerBase.getShellPrologForRole(m_machineInfo.getRole()))
                        //SFTP is required for FEServers due to issues with SCP that make it much more difficult to use.
                        m_files.setSFTPDefault(true)
                    }
                } else {
                    m_files = new SshJ(getIPAddress().toString(),
                            "root",
                            m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootPassword(),
                            m_aasdk)
                }
            } else if (m_machineInfo.os_type == Constants.OSTYPE.MAC) {
                m_files = new SshJ(getIPAddress().toString(),
                        m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).getUsername(),
                        m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).getPassword(),
                        m_aasdk)
            }
        }
        return m_files
    }

    // cmdagent actions
    private String getAgentInstallPath(boolean forceQuery = false) {
        if(!forceQuery && !StringUtils.isEmpty(this.m_agentInstallPath)) {
            m_aasdk.Log.Trace("MA Install path: ${this.m_agentInstallPath}")
            return this.m_agentInstallPath
        }
        // Return something like C:\\Program Files\\McAfee\\Agent\\cmdagent.exe
        String registryQueryCommand
        if (getOSBitness() == Constants.BITNESS.X64) {
            registryQueryCommand = "reg query \"HKLM\\SOFTWARE\\Wow6432Node\\Network Associates\\ePolicy Orchestrator\\Agent\" /v \"Installed Path\""
        } else {
            registryQueryCommand = "reg query \"HKLM\\SOFTWARE\\Network Associates\\ePolicy Orchestrator\\Agent\" /v \"Installed Path\""
        }
        m_aasdk.Log.Debug("Executing ${registryQueryCommand} on ${getName()}")
        AResult result = execute(registryQueryCommand, 10, true)
        
        if (result.message == "Operation was successful" && result.result) {
            try {
                def matchingGroup = (result.result =~ /(?m).*    Installed Path    REG_SZ    (.+?)$/)
                if(matchingGroup && matchingGroup[0].size() == 2) {
                    String installPath = matchingGroup[0][1]
                    if(installPath.endsWith("\\x86")) {
                        installPath = installPath.replace("\\x86", "")
                    }
                    this.m_agentInstallPath = installPath
                    m_aasdk.Log.Debug("MA Install path: ${this.m_agentInstallPath}")
                    return this.m_agentInstallPath
                } else {
                    m_aasdk.Log.Error("Could not determine MA Install path, now guessing which may not work all the time...")
                }
            } catch (Exception ex) {
                m_aasdk.Log.Trace("getAgentInstallPath Exception", ex)
            }
        } else {
            m_aasdk.Log.Error("Could not run registry query correctly to determine MA Install path, now guessing which may not work all the time...")
        }
        
        /*
         * TODO: Guess path based on MA version in the config, instead of ePO Cloud/OnPrem because that gets us into big problems
         * MA 4.8 -> \Common framework, 5.x or newer -> \Agent
         * Maybe handle rare case of an upgrade of MA 4.8 -> 5.x (or newer), in this case it will be 4.8 path  
         */
        return "C:\\Program Files\\McAfee\\Agent"
    }
    
    public String getCmdAgent(boolean forceQuery = false) {
        if (this.getOSType() == Constants.OSTYPE.WINDOWS) {
            return "\"\"${getAgentInstallPath(forceQuery)}\\cmdagent.exe\"\""
        }
        else if (this.getOSType() == Constants.OSTYPE.LINUX)
            return "/opt/McAfee/agent/bin/cmdagent"
        else if (this.getOSType() == Constants.OSTYPE.MAC)
            return "/Library/McAfee/agent/bin/cmdagent"
        else
            return null
    }

    static boolean checkIfServiceExists(Machine machine, String svcName) {

        if (machine.getOSType() == Constants.OSTYPE.WINDOWS) {
            AResult startedServices = machine.execute("net start", 5, true)
            if(!startedServices.getStdOut().contains(svcName)) {
                m_aasdk.Log.Warn("ServiceName ${svcName} doesn't exist in machine ${machine.name}...${startedServices}")
                return false
            }else{
                m_aasdk.Log.Warn("ServiceName ${svcName} does exist in machine ${machine.name}...${startedServices}")
            }
        }
        //#TODO: We need to add support for the services checked for MAC and Linux too.

        return true
    }

    public String getUserDirForClients() {
        String userName = getCredentials().getUsername()
        if (this.getOSType() == Constants.OSTYPE.WINDOWS) {
            return "C:\\Users\\${userName}"
        }
        else if (this.getOSType() == Constants.OSTYPE.LINUX) {
            return "/home/${userName}"
        }
        else if (this.getOSType() == Constants.OSTYPE.MAC) {
            return "/Users/${userName}"
        }
        else
            return null
    }

    public String getUserDirForClients(String userName) {
        if (this.getOSType() == Constants.OSTYPE.WINDOWS) {
            return "C:\\Users\\${userName}"
        }
        else if (this.getOSType() == Constants.OSTYPE.LINUX) {
            return "/home/${userName}"
        }
        else if (this.getOSType() == Constants.OSTYPE.MAC) {
            return "/Users/${userName}"
        }
        else
            return null
    }

    public AResult cmdAgentSendEvents(boolean async = false) {
        String cmdAgentCommand = getCmdAgent()
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            cmdAgentCommand += " /f"
        } else {
            cmdAgentCommand += " -f"
        }
        m_aasdk.Log.Debug("Executing ${cmdAgentCommand} on ${getName()}")
        AResult result
        if(async) {
            result = executeAsync(cmdAgentCommand, 10, true)
        } else {
            result = execute(cmdAgentCommand, 10, true)
        }
        m_aasdk.Log.Trace("cmdAgentSendEvents | Got " + result.properties.toMapString())
        return result
    }

    public AResult cmdAgentInformation(boolean async = false) {
        String cmdAgentCommand = getCmdAgent()
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            cmdAgentCommand += " /i"
        } else {
            cmdAgentCommand += " -i"
        }
        m_aasdk.Log.Debug("Executing ${cmdAgentCommand} on ${getName()}")
        AResult result
        if(async) {
            result = executeAsync(cmdAgentCommand, 10, true)
        } else {
            result = execute(cmdAgentCommand, 10, true)
        }
        m_aasdk.Log.Trace("cmdAgentInformation | Got " + result.properties.toMapString())
        return result
    }

    public AResult cmdAgentCollectProperties(boolean async = false) {
        String cmdAgentCommand = getCmdAgent()
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            cmdAgentCommand += " /p"
        } else {
            cmdAgentCommand += " -p"
        }
        m_aasdk.Log.Debug("Executing ${cmdAgentCommand} on ${getName()}")
        AResult result
        if(async) {
            result = executeAsync(cmdAgentCommand, 10, true)
        } else {
            result = execute(cmdAgentCommand, 10, true)
        }
        m_aasdk.Log.Trace("cmdAgentCollectProperties | Got " + result.properties.toMapString())
        return result
    }

    public AResult cmdAgentEnforcePolicies(boolean async = false) {
        String cmdAgentCommand = getCmdAgent()
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            cmdAgentCommand += " /e"
        } else {
            cmdAgentCommand += " -e"
        }
        m_aasdk.Log.Debug("Executing ${cmdAgentCommand} on ${getName()}")
        AResult result
        if(async) {
            result = executeAsync(cmdAgentCommand, 10, true)
        } else {
            result = execute(cmdAgentCommand, 10, true)
        }
        m_aasdk.Log.Trace("cmdAgentEnforcePolicies | Got " + result.properties.toMapString())
        return result
    }

    public AResult cmdAgentCheckPolicies(boolean async = false) {
        String cmdAgentCommand = getCmdAgent()
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            cmdAgentCommand += " /c"
        } else {
            cmdAgentCommand += " -c"
        }
        m_aasdk.Log.Debug("Executing ${cmdAgentCommand} on ${getName()}")
        AResult result
        if(async) {
            result = executeAsync(cmdAgentCommand, 10, true)
        } else {
            result = execute(cmdAgentCommand, 10, true)
        }
        m_aasdk.Log.Trace("cmdAgentCheckPolicies | Got " + result.properties.toMapString())
        return result
    }

    String toString() {
        return m_machineInfo.getName()
    }

    //It deletes all files that matches given type in that directory
    //Example call deleteFileTypes("json","c:\\automation\\jma")
    public boolean deleteFileTypes(String remoteFolderPath, String typeName, int timeoutSeconds = 90) {

        String cmd = ""
        m_aasdk.Log.Info("Deleting all ${typeName} files in ${remoteFolderPath}")
        if (this.getOSType() == Constants.OSTYPE.WINDOWS) {
            cmd = "del ${remoteFolderPath}\\\\*.${typeName}"
        } else if (Constants.OSTYPE.LINUX == this.m_machineInfo.os_type) {
            cmd = "/bin/rm -rf ${remoteFolderPath}/*.${typeName}"
        } else if (Constants.OSTYPE.LINUX == this.m_machineInfo.os_type) {
            cmd = "rm -rf ${remoteFolderPath}/*.${typeName}"
        }
        if (dirExists(remoteFolderPath)) {
            AResult res = this.execute(cmd, timeoutSeconds, true)
            if (res.result && res.result.contains("Could Not Find")) {
                m_aasdk.Log.Warn("Files doesnot exist: result from deletion of service ${res.result}")
                return true
            } else if (res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Warn("We couldnot delete the file ${res.result}")
                return false
            }
        } else {
            m_aasdk.Log.Warn("Folder does not exist ${remoteFolderPath}")
            return false
        }
        return true
    }

    public boolean restartServiceAndWait(String serviceName, int timeoutSeconds = 200) {
        m_aasdk.Log.Info("Restarting service: ${serviceName}")
        if (!stopService(serviceName)){
            m_aasdk.Log.Warn("Failed to stop the service")
            return false
        }
        m_aasdk.Log.Trace("Stopped service. Attempting to start now.")
        return startService(serviceName, timeoutSeconds)
    }

    public boolean startService(String serviceName, int timeoutSeconds = 200, String appendStr = "") {
        m_aasdk.Log.Trace("startService() ${serviceName} ${timeoutSeconds}")
        if(Constants.OSTYPE.WINDOWS == this.getOSType()) {
            String startServiceCmd = "net start ${serviceName}"
            if(!StringUtils.isEmpty(appendStr)) {
                startServiceCmd = "${startServiceCmd} ${appendStr}"
            }
            AResult res = this.execute(startServiceCmd, timeoutSeconds, true)
            if(Constants.RESULT_TYPE.SUCCESS == res.ResultType) {
                m_aasdk.Log.Trace("Command to start service executed successfully")
            } else {
                m_aasdk.Log.Warn("Command to start service encountered some issue")
            }

            final int maxRetries = 6
            int retriesAttempted = 0
            String queryCommand = "sc query \"${serviceName}\" | findstr \"RUNNING\""
            AResult statusResult = this.execute(queryCommand,90, true)
            while((Constants.RESULT_TYPE.SUCCESS != statusResult?.ResultType ||
                    (statusResult.result != null && !statusResult.result.toLowerCase().contains("running")))
                    && retriesAttempted <= maxRetries
            ) {
                m_aasdk.Log.Trace("Could not get ${serviceName} status: ${statusResult}")
                Thread.sleep(5000)
                statusResult = this.execute(queryCommand,90, true)
                m_aasdk.Log.Trace("Could not get ${serviceName} status: ${statusResult}")
                retriesAttempted += 1
            }
            if((Constants.RESULT_TYPE.SUCCESS != statusResult.ResultType) || (!statusResult.result.toLowerCase().contains("running"))){
                m_aasdk.Log.Error("service is not started, result from starting service ${statusResult.result}")
                return false
            }
        } else if(Constants.OSTYPE.LINUX == this.getOSType()) {
            AResult res = this.execute("systemctl start ${serviceName}", timeoutSeconds, true,6,false)
            if(Constants.RESULT_TYPE.SUCCESS == res.ResultType) {
                m_aasdk.Log.Trace("Command to start service ${serviceName} executed successfully")
            } else {
                m_aasdk.Log.Warn("Command to start service ${serviceName} encountered some issue")
            }
        } else if(Constants.OSTYPE.MAC == this.getOSType()) {
            //Need to be implemented
        }
        return true
    }

    public boolean startServiceOrRebootAndRetry(String serviceName, int timeoutSeconds = 200) {
        m_aasdk.Log.Trace("startServiceOrRebootAndRetry() ${serviceName} ${timeoutSeconds}")
        if(!startService(serviceName, timeoutSeconds)) {
            m_aasdk.Log.Error("startServiceOrRebootAndRetry(): Failed to start service ${serviceName}. Reboot the machine and retry one last time.")
            if(rebootAndWaitForNra()) {
                return startService(serviceName, timeoutSeconds)
            }
            return false
        }
        return true
    }

    public boolean disableService(String serviceName, int timeoutSeconds = 200) {

        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            final int maxRetries = 6
            int retriesAttempted = 0
            String command = "sc config \"${serviceName}\" start= disabled | findstr \"SUCCESS\""
            AResult statusResult = this.execute(command,90, true)
            while(Constants.RESULT_TYPE.SUCCESS != statusResult.ResultType || !statusResult.result.toLowerCase().contains("success") && retriesAttempted <= maxRetries) {
                m_aasdk.Log.Trace("Could not get ${serviceName} status: ${statusResult}")
                Thread.sleep(5000)
                statusResult = this.execute(command,90, true)
                m_aasdk.Log.Trace("Could not get ${serviceName} status: ${statusResult}")
                retriesAttempted += 1
            }
            if((statusResult.ResultType !=  Constants.RESULT_TYPE.SUCCESS) ||(!statusResult.result.toLowerCase().contains("success"))){
                m_aasdk.Log.Error("service is not (Constants.RESULT_TYPE.SUCCESS started, result from starting service ${statusResult.result}")
                 return false
            }

        } else if(this.getOSType() == Constants.OSTYPE.LINUX) {
            //Need to be implemented
            return false
        } else if(this.getOSType() == Constants.OSTYPE.MAC) {
            //Need to be implemented
            return false
        }
        return true
    }

    public String getServiceName(String searchText, int timeoutSeconds = 90) {

        String svcScript = m_aasdk.Config.getAutomationDir() + "\\svcScript.ps1"
        String psCode = "Get-Service | Where-Object {\$_.Name.StartsWith(\"${searchText.toUpperCase()}\")} | Format-Wide"
        File epoRestartService = new File(svcScript).write(psCode)
        this.uploadFile(m_aasdk.Config.getAutomationDir(), m_aasdk.Config.getAutomationDir(), "svcScript.ps1")
        String getServiceNameCmd = "powershell -File ${svcScript} "

        String svcName = null
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            m_aasdk.Log.Trace("Running command to getservicename('${searchText}'): '${psCode}'")
            AResult res = this.execute(getServiceNameCmd, 100, true)
            //m_aasdk.Log.Debug("Result from running ${getServiceNameCmd}  is  ${res}")
            if((res.ResultType == Constants.RESULT_TYPE.SUCCESS) && res.result != null &&
                    res.result.toString().toUpperCase().contains(searchText.toUpperCase())) {
                svcName = res.result.toString().trim()
            } else if (res.result==null){
                m_aasdk.Log.Trace("We couldn't find any service name that contains ${searchText}, result is null")
            } else {
                m_aasdk.Log.Trace("We couldn't find any service name that contains ${searchText}, result is  ${res.result}")
            }
        } else if(this.getOSType() == Constants.OSTYPE.LINUX) {
            //Need to be implemented
        } else if(this.getOSType() == Constants.OSTYPE.MAC) {
            //Need to be implemented
        }
        return svcName
    }

    public boolean waitForServiceStatus(String serviceName, SERVICE_STATUS status, int timeoutSeconds = 90) {
        AResult res
        boolean statusMatch = false
        long startTime = System.currentTimeMillis()
        SERVICE_STATUS currentStatus = SERVICE_STATUS.UNKOWN
        while (!statusMatch && System.currentTimeMillis() - startTime < Constants.secondsToMilliseonds(timeoutSeconds)) {
            if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
                res = this.execute("sc query ${serviceName}", timeoutSeconds, true)
                currentStatus = SERVICE_STATUS.getTypeEnum(res.result.toString(), Constants.OSTYPE.WINDOWS)
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Warn("Unable to find service:  ${res.result}")
                } else {
                    if (currentStatus == status) {
                        m_aasdk.Log.Trace("Requested Service Status reached: ${status}")
                        statusMatch = true
                    }
                }
            } else if(this.getOSType() == Constants.OSTYPE.LINUX) {
                //Need to be implemented
            } else if(this.getOSType() == Constants.OSTYPE.MAC) {
                //Need to be implemented
            }
            if (!statusMatch) {
                m_aasdk.Log.Trace("Still waiting for Service Status to be reached: ${status} currently: ${currentStatus}")
                Thread.sleep(5000)
            }
        }
        if (!statusMatch) {
            m_aasdk.Log.Trace("Requested Service Status never reached: ${status} current status ${currentStatus}")
        }
        return statusMatch
    }

    public boolean checkIfServiceExists(String serviceName) {
        AResult res
        SERVICE_STATUS currentStatus = SERVICE_STATUS.UNKOWN
        boolean serviceExists = false
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            res = this.execute("sc query ${serviceName}", 10, true)
            currentStatus = SERVICE_STATUS.getTypeEnum(res.result.toString(), Constants.OSTYPE.WINDOWS)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("Error executing cmd to find service ${serviceName}, result: ${res}")
            } else {
                if(res.result && res.result.toString().contains("The specified service does not exist as an installed service")){
                    m_aasdk.Log.Warn("Unable to find service ${serviceName}:  ${res.result}")
                } else {
                    m_aasdk.Log.Trace("Requested service's current status: ${currentStatus}")
                    serviceExists = true
                }
            }
        } else if(this.getOSType() == Constants.OSTYPE.LINUX) {
            //TODO: Needs to be implemented
        } else if(this.getOSType() == Constants.OSTYPE.MAC) {
            //TODO: Needs to be implemented
        }
        return serviceExists
    }

    public boolean stopService(String serviceName, int timeoutSeconds = 90, String appendStr = "") {

        AResult res
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            String stopServiceCmd = "net stop ${serviceName}"
            if(!StringUtils.isEmpty(appendStr)) {
                stopServiceCmd = "${stopServiceCmd} ${appendStr}"
            }
            res = this.execute(stopServiceCmd, timeoutSeconds, true)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                if(res.result && res.result.toString().contains("service is not started")){
                    m_aasdk.Log.Warn("service was already stopped:  ${res.result}")
                }else {
                    m_aasdk.Log.Error("result from stop service ${res.result}")
                    return false
                }
            }
            // Move this down to the bottom once both OS implementations are in place below
            return waitForServiceStatus(serviceName, SERVICE_STATUS.STOPPED, timeoutSeconds)
        } else if(this.getOSType() == Constants.OSTYPE.LINUX) {
            res = this.execute("systemctl stop ${serviceName}", timeoutSeconds, true,6,false)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("result from stop service ${res.result}")
                return false
            } else {
                m_aasdk.Log.Info("successfully stopped the service ${serviceName}")
                return true
            }
        } else if(this.getOSType() == Constants.OSTYPE.MAC) {
            //Need to be implemented
        }
        return false
    }

    public boolean deleteService(String serviceName, int timeoutSeconds = 90) {

        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            AResult res = this.execute("sc delete ${serviceName}", timeoutSeconds, true)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("result from deletion of service ${res.result}")
                return false
            }
            if(checkIfServiceExists(serviceName)){
                m_aasdk.Log.Error("Service was marked for deletion, rebooting machine. Result from sc delete: ${res.result}")
                if(rebootAndWaitForNra()) {
                    return !checkIfServiceExists(serviceName)
                } else {
                    m_aasdk.Log.Error("Failed to reboot machine after deleting service: ${serviceName}")
                    return false
                }
            }
        } else if(this.getOSType() == Constants.OSTYPE.LINUX) {
            //Need to be implemented
        } else if(this.getOSType() == Constants.OSTYPE.MAC) {
            //Need to be implemented
        }
        return true
    }

    public boolean createService(String serviceName, String path, String displayName, String startupType, boolean updateRecoveryOptions = false, int timeoutSeconds = 200) {
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            String installCommand = "sc create ${serviceName} binPath= ${path} DisplayName= ${displayName} start= ${startupType}"
            AResult result = this.execute(installCommand, timeoutSeconds, true)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS){
                    m_aasdk.Log.Error("result from creating service ${result.result}")
                    return false
            }
            if(updateRecoveryOptions) {
                //Update Recovery options for the service, restart the service after 30 secs on first failure and 60 secs on second failure, no action on subsequent failures. Also reset the failure count to 0 after 1 day.
                m_aasdk.Log.Info("Change recovery options for ${serviceName}")
                String updateRecoveryCommand = "sc failure ${serviceName} reset= 86400 actions= restart/30000/restart/60000//"
                result = this.execute(updateRecoveryCommand, timeoutSeconds, true)
                if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Error("result from creating service ${result.result}")
                    return false
                }
                m_aasdk.Log.Info("${serviceName} recovery options should be updated now.")
            }
        } else if(this.getOSType() == Constants.OSTYPE.LINUX) {
            //Need to be implemented
        } else if(this.getOSType() == Constants.OSTYPE.MAC) {
            //Need to be implemented
        }
        return true
    }

    public boolean changeServiceStartup(String serviceName,  String startupType, int timeoutSeconds = 200) {
/*     windows startup types
        auto--a service automatically started at boot time, even if no user logs on
        boot--a device driver loaded by the boot loader
        demand--a service that must be manually started (the default)
        disabled--a service that can't be started
        system--a service started during kernel initialization*/
        if(this.getOSType() == Constants.OSTYPE.WINDOWS) {
            String changeCommand = "sc config ${serviceName} start= ${startupType}"
            AResult result = this.execute(changeCommand, timeoutSeconds, true)
            if(result.ResultType != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("result from updating service ${result.result}")
                return false
            }
        } else if(this.getOSType() == Constants.OSTYPE.LINUX) {
            //Need to be implemented
        } else if(this.getOSType() == Constants.OSTYPE.MAC) {
            //Need to be implemented
        }
        return true
    }


    String getVmMorId(boolean queryProvisioning = true) {
        String toRet = m_machineInfo.morId
        if(null != provision && VSphere.class == provision.getClass() && (queryProvisioning || StringUtils.isEmpty(toRet))) {
            toRet = ((VSphere)provision).getVmMorId()
        }
        else if (null != provision && GCPBase.class.isAssignableFrom(provision.getClass()) && (queryProvisioning || StringUtils.isEmpty(toRet))) {
        Long gcpId = ((GCPBase) provision).getInstanceId()
        if (gcpId != null) {
            toRet = gcpId.toString()
                }
            }
        if(!StringUtils.isEmpty(toRet)) {
            m_machineInfo.morId = toRet
        }
        return toRet
    }

    boolean setDiskIOPs(Long maximumIOPs) {
        if (null != provision && VSphere.class == provision.getClass()) {
            return provision.setDiskIOPs(maximumIOPs)
        }
        m_aasdk.Log.Warn("Tried to set IOPs on a non-VSphere resource.")
        return true
    }

    public boolean setKernelDebugParameters(int portNumber) {
        m_aasdk.Log.Info("Kernel Debugging: "+this.name)
        m_aasdk.Log.Info("Port Number: "+portNumber.toString())
        String podNumber = this.name.substring(0,3)
        String runCommand = "powershell.exe -ExecutionPolicy Unrestricted -File ${this.localizedPath(this.getNpsAutoDir(), "KDTargetSetup.ps1")} -podNumber ${podNumber} -portNumber ${portNumber.toString()}"
        m_aasdk.Log.Info("runCommand: "+runCommand)
        AResult res = this.execute(runCommand, 120, true)
        if(res.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Info("Successfully set debug parameters...")
        } else {
            m_aasdk.Log.Warn("Issue while setting up debug parameters...")
        }
        return true
    }

    public Boolean setEfiBootOption(Boolean enableSecureBoot = false,Boolean addTpmDevice = false){
        //if the partition is already GPT, then will not attempt to convert it again
        AResult res = this.execute("powershell -ExecutionPolicy Unrestricted -Command \"Get-Disk | select PartitionStyle\"", 300, true)
        Boolean currentSecureBootState = true
        if(res.result && res.result.toString().contains("GPT")) {
            m_aasdk.Log.Debug("${this.name} partition is aleady GPT, so don't attempt to convert again")
        } else {
            //since this process can leave the machine unbootable if something goes wrong, lets take a snapshot so we can revert if needed
            this.deleteSnapshot("Pre-SetEFIBoot")
            if(!this.createSnapshot("Pre-SetEFIBoot", true)) {
                m_aasdk.Log.Debug("Failed to create vm snapshot for ${this.name}")
                return false
            }

            String gptCmd = "mbr2gpt /convert /disk:0 /allowFullOS"
            m_aasdk.Log.Debug("executing command to convert mbr to gpt: ${gptCmd} ")
            res = this.execute(gptCmd, 300, true)
            if(res.stdOut.toString().contains("not recognized as an internal or external command")) {
                gptCmd = "C:\\Windows\\Sysnative\\mbr2gpt.exe /convert /disk:0 /allowFullOS"
                res = this.execute(gptCmd, 300, true)
            }
            if(res.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Debug("Successfully converted machine ${this.name} disk to GPT")
                this.shutdown()
                Thread.sleep(5000)
            } else {
                m_aasdk.Log.Debug("Failed to convert machine ${this.name} disk to GPT")
                this.revertToSnapshot("Pre-SetEFIBoot")
                return false
            }
            //set boot option firmware to efi
            m_aasdk.Log.Info("setting UEFI boot option on ${this.name}")
            if(!provision.setEfiBoot()) {
                this.revertToSnapshot("Pre-SetEFIBoot")
                return false
            }
            //if we got here, then secure boot was not set
            currentSecureBootState = false
            //cleanup
            this.deleteSnapshot("Pre-SetEFIBoot")
        }
        // For GCP, updateShieldedConfig in setEfiBoot() already applied secure boot + TPM
        if(machineInfo.provisioning == Constants.PROVISION_TYPE.GCP) {
            return true
        }
        return setSecureBootOption(enableSecureBoot, currentSecureBootState, addTpmDevice)
    }

    public Boolean setSecureBootOption(Boolean enableSecureBoot = false, Boolean currentSecureBootState = true, Boolean addTpmDevice = false){
        AResult res
        //check secure boot state on the machine if we did not convert the disk with setEfiBootOption()
        if(currentSecureBootState && this.getOSType() == Constants.OSTYPE.WINDOWS) {
            res = this.execute("powershell -ExecutionPolicy Unrestricted -Command \"Confirm-SecureBootUEFI\"", 300, true)
            currentSecureBootState = res.result.toString().contains("True")
        } else if(this.getOSType() == Constants.OSTYPE.LINUX){
            res = this.execute("mokutil --sb-state", 300)
            currentSecureBootState = res.result.toString().contains("enabled")
            m_aasdk.Log.Info("enableSecureBoot is set to: ${enableSecureBoot}; currentSecureBootState status: ${currentSecureBootState}")
        }

        Boolean success = true
        //allows for enable/disable of secure boot if they don't currently match.  If they do, then skip
        if(currentSecureBootState != enableSecureBoot) {
            //we may have not performed the GPT conversion so we may be still powered on
            if(this.isMachineRunning()) {
                this.shutdown()
                Thread.sleep(5000)
            }

            OSLayer osLayer = new OSLayer(m_aasdk)
            ArrayList<Machine> ctrlMachines = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
            ctrlMachines.each { ctrlMachine ->
                String vc = m_aasdk.Config.getVCenterHostname()
                vc = vc.substring(vc.lastIndexOf('/') + 1, vc.length())
                Credential vsphereCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.VSPHERE)
                //PowerCli module is required on the controller in order to enable secure boot
                m_aasdk.Log.Info("setting secure boot on ${this.name}")
                String secureBootParams = "Set-PowerCLIConfiguration -Scope User -ParticipateInCEIP \$false -Confirm:\$false; Set-PowerCLIConfiguration -InvalidCertificateAction Ignore -Confirm:\$false;Connect-VIServer -Server '${vc}' -Protocol 'https' -User '${vsphereCreds.domain}\\${vsphereCreds.username}' -Password '${vsphereCreds.password}';" +
                        " \$VM = Get-VM ${this.name};\$Spec = New-Object VMware.Vim.VirtualMachineConfigSpec;\$Bootoptions = New-Object VMware.Vim.VirtualMachineBootOptions;" +
                        "\$Bootoptions.EfiSecureBootEnabled = \$${enableSecureBoot.toString()};\$Spec.Bootoptions = \$Bootoptions;\$VM.ExtensionData.ReconfigVM(\$Spec);"
                String secureBootCmd = "powershell -NoProfile -NonInteractive -Command \" ${secureBootParams}\""
                res = ctrlMachine.execute(secureBootCmd, 300, true)
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    success = false
                } else{
                    //check if TPM is wanted (uefi and secureboot are required for TPM which is why this checked/added here
                    m_aasdk.Log.Info("addTpmDevice is set for: ${addTpmDevice.toString()}")
                    if(addTpmDevice) {
                        m_aasdk.Log.Info("adding TMP Device to ${this.name}")
                        String setTpmCmd = "powershell -Command \"& {Connect-VIServer -server ${vc} -Protocol \"https\" -User ${vsphereCreds.domain}\\${vsphereCreds.username} -Password ${vsphereCreds.password};" +
                                "\$spec = New-Object VMware.Vim.VirtualMachineConfigSpec;\$spec.DeviceChange = New-Object VMware.Vim.VirtualDeviceConfigSpec[] (1);" +
                                "\$spec.DeviceChange[0] = New-Object VMware.Vim.VirtualDeviceConfigSpec;\$spec.DeviceChange[0].Device = New-Object VMware.Vim.VirtualTPM;" +
                                "\$spec.DeviceChange[0].Device.DeviceInfo = New-Object VMware.Vim.Description;\$spec.DeviceChange[0].Device.DeviceInfo.Summary = 'Trusted Platform Module';" +
                                "\$spec.DeviceChange[0].Device.DeviceInfo.Label = 'Trusted Platform Module';\$spec.DeviceChange[0].Device.Key = -1;\$spec.DeviceChange[0].Operation = 'add';" +
                                "\$_this = Get-VM ${this.name} | Get-View;\$_this.ReconfigVM_Task(\$spec);}\""

                        res = ctrlMachine.execute(setTpmCmd, 300, true)
                        if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                            success = false
                        }
                    }
                }
            }
        }

        if(this.powerOnAsync()) {
            this.waitForNra()
        } else {
            return false
        }
        return success
    }

    public String getCloneTicket(){
        return provision.getCloneTicket()
    }

    public isMachineNewerThan(Constants.OSVERSION osVersion){
        return this.getOSVersion().order >= osVersion.order
    }

    public isMachineNewerThan(Constants.OSVERSION osVersion, Constants.OSTYPE osType){
        return (this.getOSVersion().order >= osVersion.order && this.getOSType() == osType )
    }

    public ArrayList<String> getAllSnapshots(){
        if(null != provision && (VSphere.class == provision.getClass() || AWS.class == provision.getClass())) {
            try {
                if(VSphere.class == provision.getClass()) {
                    return getVSphereMachine().getPodSnapshots()
                }
                else if(AWS.class == provision.getClass()) {
                    AWS provisonAWS = provision as AWS
                    return provisonAWS.getAllSnapshots()
                }
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to list snapshots for ${this.m_machineInfo.name} - ${ex.message}")
                return new ArrayList<String>()
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere or AWS. Unable to get list of snapshots.")
            return new ArrayList<String>()
        }
    }

    public boolean ensureMinimumCpus() {
        if(null != provision && VSphere.class == provision.getClass()) {
            VSphere vProv = provision as VSphere
            return vProv.ensureMinimumCpus()
        }
        return true
    }

    public ArrayList<VirtualMachineSnapshotTree> getRawSnapshots(){
        if(null != provision && VSphere.class == provision.getClass()) {
            try {
                return getVSphereMachine().getRawSnapshots()
            } catch(Exception ex) {
                m_aasdk.Log.Error("Unable to list raw snapshots for ${this.m_machineInfo.name} - ${ex.message}")
                return new ArrayList<VirtualMachineSnapshotTree>()
            }
        } else {
            m_aasdk.Log.Error("Provisioning is not vSphere. Unable to get list of snapshots with the complete data.")
            return new ArrayList<VirtualMachineSnapshotTree>()
        }
    }

    boolean startWindowsUpdateWithNra(int loopNumber, String windowsUpdateFolder, boolean doWindowsUpdates) {
        m_aasdk.Log.Info("VM Hostname is ${this.getName()} starting Updates for Windows OSes")
        // Powershell is stupid and needs this to be CamelCased.  Ugh.
        String windowsUpdates = "False"
        if(doWindowsUpdates)
            windowsUpdates = "True"

        String renameCompFilename = "CDA-AutoLogon-${this.m_machineInfo.getName()}.ini"
        if(this.m_machineInfo.osLanguage != Constants.OSLANGUAGE.ENGLISH) {
            String renamecompinifile = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), renameCompFilename)
            File file = new File(renamecompinifile)
            if(file.exists()) {
                file.delete()
            }
            file.write(Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(m_machineInfo.osLanguage, "ADMINISTRATOR"), 'UTF-16')
            this.uploadFile(renamecompinifile, m_aasdk.Config.joinPaths(windowsUpdateFolder, renameCompFilename))
        }

        String autoLogonCmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command ${windowsUpdateFolder}\\AutoLogon.ps1 -computerName ${this.m_machineInfo.getName()}"
        this.execute(autoLogonCmd, 10, true)

        // Resync time before windows update AUTOMATIOO-7278
        this.execute("sc start W32Time", 25, true)
        Thread.sleep(5000)
        this.execute("w32tm /config /manualpeerlist:\"${m_aasdk.Config.getTimeServer()}\" /syncfromflags:manual /reliable:yes /update", 25, true)
        Thread.sleep(2500)
        this.execute("w32tm /config /update", 25, true)
        Thread.sleep(2500)
        this.execute("w32tm /resync /rediscover", 25, true)
        Thread.sleep(Constants.secondsToMilliseonds(35))

        // Install ESU licenses refer https://confluence-lvs.prod.mcafee.com/display/PDSI/WIN7+and+W2K8R2+ESU
        //Add ESU license for W2K8R2
        if(this.m_machineInfo.os_version == Constants.OSVERSION.WIN2K8R2){
            m_aasdk.Log.Info("Adding W2K8R2 ESU License")
            //Year 1
//            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk 32TRD-3DRD4-7VC86-897YY-D99WW\"",10,true)
//            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 553673ed-6ddf-419c-a153-b760283472fd\"",30,true)
            //Year 2
//            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk JYY88-JHHPH-PVV8C-RG3GV-H2CCW\"",10,true)
//            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 04fa0286-fa74-401e-bbe9-fbfbb158010d\"",30,true)
            //Year 3
            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk PYBW2-TXR69-VGD3P-D3HXF-GC4RX\"",10,true)
            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 16c08c85-0c8b-4009-9b2b-f1f7319e45f9\"",30,true)
        }

        //Add ESU license for WIN7
        if(this.m_machineInfo.os_version == Constants.OSVERSION.WIN7){
            m_aasdk.Log.Info("Adding WIN7 ESU License")
            //Install ESU for Windows 7 Ext Security Year 1 MAK
//            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk TKVFT-QM9BT-3RCJB-WKJMJ-W7R2J\"",10,true)
//            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B ato 77db037b-95c3-48d7-a3ab-a9c6d41093e0\"",30,true)
            //Install ESU for Windows 7 Ext Security Year 2 MAK
//            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk P7C32-4GMXD-3CKXM-Y7YKM-K98KQ\"",10,true)
//            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 0e00c25d-8795-4fb7-9572-3803d91b6880\"",30,true)
            //Year 3
            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ipk RBR49-2CV2D-KD9FV-9QYQ4-X7TD8\"",10,true)
            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B /ato 4220f546-f522-46df-8202-4d07afd26454\"",30,true)
        }

        //Set proxy before windows update
        m_aasdk.Log.Info("Proxy : ${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}")
        this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-ItemProperty -path \'HKCU:Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\' -Name ProxyEnable -Value 1",60,true)
        this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-ItemProperty -Path \'HKCU:Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\' -Name ProxyServer -Value \'${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}\'\"",60,true)
        this.execute("netsh winhttp set proxy proxy-server=${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}",60,true)

        String adminUsername = Constants.OSLANGUAGE_KEYWORDS.getOSLanguageKeyWords(this.getOSLanguage(), 'ADMINISTRATOR')
        String updateCmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command ${windowsUpdateFolder}\\UpdateVM.ps1 -winFolder ${windowsUpdateFolder} -winUpdates \$${windowsUpdates} -logFile ${windowsUpdateFolder}\\log-${loopNumber}.txt -adminUser ${adminUsername}"

        AResult updateStarted = this.executeAsync(updateCmd, 30, true, 0)
        int pid = updateStarted.getPID()

        m_aasdk.Log.Info("VM ${this.getName()} is running updates on PID ${pid}")
        if(pid == -1) {
            return false
        }

        boolean doneWithUpdate = false
        int elapsedTimeSec = 0

        m_aasdk.Log.Info("Timeout in 90 minutes")
        AResult updateRes = this.waitForExecuteAsync(updateStarted, Constants.minutesToSeconds(90), true)
        String wuLog = "${windowsUpdateFolder}\\wu-log.txt"
        this.downloadFile(wuLog, "${m_aasdk.Config.getLogDirectory()}\\${name}\\wu-log.txt")

        /* Commenting out this section: AUTOMATIOO-9656
        //Reset W2K8R2 KMS Licensing
        if(this.m_machineInfo.os_version == Constants.OSVERSION.WIN2K8R2) {
            m_aasdk.Log.Info("Adding KMS License for W2K8R2 ")
            this.execute("slmgr /ipk 489J6-VHDMP-X63PK-3K798-CPX3Y", 5, true)
            this.execute("slmgr /skms dnvappkms2.${m_aasdk.Config.getCorpzoneDomain()}", 5, true)
            this.execute("slmgr /ato", 5, true)
        }

        //Reset WIN7 KMS Licensing
        if(this.m_machineInfo.os_version == Constants.OSVERSION.WIN7) {
            m_aasdk.Log.Info("Adding KMS License for WIN7 ")
            this.execute("slmgr /ipk 33PXH-7Y6KF-2VJC9-XBBR8-HVTHH", 5, true)
            this.execute("slmgr /skms dnvappkms2.${m_aasdk.Config.getCorpzoneDomain()}", 5, true)
            this.execute("slmgr /ato", 5, true)
        }
        if(this.m_machineInfo.os_version == Constants.OSVERSION.WIN7) {
            m_aasdk.Log.Info("Uninstalling ESU Licenses for WIN7 ")
            //Uninstall ESU for Windows 7 Ext Security Year 1 MAK
            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B -upk 0e00c25d-8795-4fb7-9572-3803d91b6880\"",5,true)
            //Uninstall ESU for Windows 7 Ext Security Year 2 MAK
            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B -upk 77db037b-95c3-48d7-a3ab-a9c6d41093e0\"",5,true)
        }
        if(this.m_machineInfo.os_version == Constants.OSVERSION.WIN2K8R2) {
            m_aasdk.Log.Info("Uninstalling ESU Licenses for W2K8R2 ")
            //Uninstall ESU for W2K8R2
            this.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"slmgr //B -upk 553673ed-6ddf-419c-a153-b760283472fd\"", 5, true)
        }
        */

        if(updateRes.getExitCode() == 0) {
            m_aasdk.Log.Info("STATUS: VM ${this.getName()} should be done with Windows Updates")
            doneWithUpdate = true
        } else if(updateRes.getExitCode() == 99) {
            m_aasdk.Log.Info("STATUS: VM ${this.getName()} had updates but they could not be downloaded")
        } else if(updateRes.getExitCode() == 100) {
            m_aasdk.Log.Info("STATUS: VM ${this.getName()} had updates and downloads were already in progress")
        } else if(updateRes.getExitCode() == 101) {
            m_aasdk.Log.Info("STATUS: VM ${this.getName()} had troubles searching for updates")
        } else if(updateRes.getExitCode() >= 1) {
            m_aasdk.Log.Info("STATUS: VM ${this.getName()} has installed updates and will now reboot")
            rebootAndWaitForNra(Constants.minutesToSeconds(15), true)
        }

        // We hit an Exception so reboot and try again
        if(updateRes.getExitCode() <= -1) {
            m_aasdk.Log.Info("STATUS: VM ${this.getName()} has encountered some kind of exception. Will now reboot")
            rebootAndWaitForNra(Constants.minutesToSeconds(15), true)
        }

        if(doneWithUpdate) {
            m_aasdk.Log.Info("We're all done, but let's sleep for 35 seconds anyway.")
        } else {
            m_aasdk.Log.Info("Sleep 35 seconds and check the VM again (${elapsedTimeSec})")
        }

        Thread.sleep(Constants.secondsToMilliseonds(35))

        return doneWithUpdate
    }

    boolean setupProxies() {
        return getNra().setupLinuxAndMacProxies()
    }

    boolean lockPackageManager() {
        String scriptsPath = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "scripts", "WinUpdates")
        this.uploadFile(scriptsPath, '/opt/Interop', 'lockUpdates.sh')
        m_aasdk.Log.Info("Executing lockUpdates.sh (to prevent versioning) on ${this.getName()}")
        String permitExecute = "chmod +x /opt/Interop/lockUpdates.sh"
        AResult theRes = this.execute(permitExecute, 300)
        ArrayList<String> interopContents = this.listFiles("/opt/Interop")
        m_aasdk.Log.Info("interopContents: ${interopContents}")
        interopContents.each {
            m_aasdk.Log.Trace(it)
        }
        String runScript //= "bash -c \"/opt/Interop/lockUpdates.sh\""
//        String runScript = "bash -c \"echo ${m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getPassword()} | sudo /opt/Interop/lockUpdates.sh\""


        // if we're running a CentOS 7 machine, we need to pass along the desired version to lock to
        if(getName().contains("COS") || getName().contains("CENT")) {
            //prepare the first part of the command, will be appended with runScript_version depending on the version
            String runScript_start = "bash -c \"/opt/Interop/lockUpdates.sh"
            String runScript_version

            //the machine name should contain the 7.Y number as 7Y
            if(getName().contains("70")) {
                m_aasdk.Log.Info("this is CentOS 7.0 machine, sending version number 7.0.1406")
                runScript_version = " 7.0.1406\""
            }else if(getName().contains("71")) {
                m_aasdk.Log.Info("this is CentOS 7.1 machine, sending version number 7.1.1503")
                runScript_version = " 7.1.1503\""
            }else if(getName().contains("72")){
                m_aasdk.Log.Info("this is CentOS 7.2 machine, sending version number 7.2.1511")
                runScript_version = " 7.2.1511\""
            }else if(getName().contains("73")) {
                m_aasdk.Log.Info("this is CentOS 7.3 machine, sending version number 7.3.1611")
                runScript_version = " 7.3.1611\""
            }else if(getName().contains("74")) {
                m_aasdk.Log.Info("this is CentOS 7.4 machine, sending version number 7.4.1708")
                runScript_version = " 7.4.1708\""
            }else if(getName().contains("75")) {
                m_aasdk.Log.Info("this is CentOS 7.5 machine, sending version number 7.5.1804")
                runScript_version = " 7.5.1804\""
            }else if(getName().contains("76")) {
                m_aasdk.Log.Info("this is CentOS 7.6 machine, sending version number 7.6.1810")
                runScript_version = " 7.6.1810\""
            }else if(getName().contains("77")) {
                m_aasdk.Log.Info("this is CentOS 7.7 machine, sending version number 7.7.1908")
                runScript_version = " 7.7.1908\""
            }else if(getName().contains("78")) {
                m_aasdk.Log.Info("this is CentOS 7.8 machine, sending version number 7.8.2003")
                runScript_version = " 7.8.2003\""
            }else{
                m_aasdk.Log.Info("this is a non 7 CentOS machine, run the normal version")
                runScript_version = "\""
            }

            runScript = runScript_start + runScript_version
        }else
        {
            //otherwise just run the default
            runScript = "bash -c \"/opt/Interop/lockUpdates.sh\""
        }



        theRes = this.execute(runScript, 300)
        m_aasdk.Log.Info("lockUpdates.sh result: ${theRes.getStdOut()}")
        if(theRes.getStdOut() && theRes.getStdOut().contains("SUCCESS")) {
            m_aasdk.Log.Info("Successfully locked the package manager on ${this.getName()}")
            return true
        } else {
            m_aasdk.Log.Trace("Failed to lock, theRes: ${theRes}")
            m_aasdk.Log.Warn("Failed to lock the package manager on ${this.getName()}")
            return false
        }
    }

    List<String> getPostProvCommandsForLinuxMachine() {
        List<String> postProvCmds
        if (getOSVersion() in [Constants.OSVERSION.CENTOS6X,
                               Constants.OSVERSION.MLOS,
                               Constants.OSVERSION.MLOS2X]){
            postProvCmds = getCommandsForSubsets([0,2,3,8] as int[])
        } else if (getOSVersion() in [Constants.OSVERSION.UBUNTU1404,
                                      Constants.OSVERSION.UBUNTU1604,
                                      Constants.OSVERSION.UBUNTU1804DSK]){
            postProvCmds = getCommandsForSubsets([2,4,8] as int[])
        } else if (getOSVersion() in [Constants.OSVERSION.CENTOS7X,
                                      Constants.OSVERSION.ORL7UEK5,
                                      Constants.OSVERSION.ORL7X,
                                      Constants.OSVERSION.ORL8X,
                                      Constants.OSVERSION.ORL9X]){
            postProvCmds = getCommandsForSubsets([1,2,3,5,8] as int[])
        } else if (getOSVersion() in [Constants.OSVERSION.MLOS32,
                                      Constants.OSVERSION.MLOS3X]){
            postProvCmds = getCommandsForSubsets([1,2,4,5,8] as int[])
        } else if (getOSVersion() in [Constants.OSVERSION.CENTOS8X]){
            postProvCmds = getCommandsForSubsets([1,2,3,4,5,8] as int[])
        } else if (getOSVersion() in [Constants.OSVERSION.REDHAT,
                                      Constants.OSVERSION.REDHAT7X,
                                      Constants.OSVERSION.REDHAT8X,
                                      Constants.OSVERSION.REDHAT9X,] && m_machineInfo.provisioning != Constants.PROVISION_TYPE.AWS){
            // The order of these is important.  6 sets up the subscription and 5 downloads from yum.
            postProvCmds = getCommandsForSubsets([1,2,3,4,6,5,8] as int[])
        } else if (getOSVersion() in [Constants.OSVERSION.REDHAT,
                                      Constants.OSVERSION.REDHAT7X,
                                      Constants.OSVERSION.REDHAT8X,
                                      Constants.OSVERSION.REDHAT9X,] && m_machineInfo.provisioning == Constants.PROVISION_TYPE.AWS){
            // RH license subscription registration not applicable on AWS
            postProvCmds = getCommandsForSubsets([1,2,3,4,5,8] as int[])
        } else if (getOSVersion() == Constants.OSVERSION.REDHAT6X){
            postProvCmds = getCommandsForSubsets([0,1,2,3,4,5,8] as int[])
        } else if (getOSVersion() in [Constants.OSVERSION.SUSE12SP3,
                                      Constants.OSVERSION.SUSE12SPX,
                                      Constants.OSVERSION.SUSE15SPX]){
            postProvCmds = getCommandsForSubsets([2,7,8] as int[])
        } else {
            postProvCmds = getCommandsForSubsets([2,8] as int[])
        }
        if(isAptBased()) {
            postProvCmds.addAll(getCommandsForSubsets([9] as int[]))
        }
        if(Constants.ROLE_TYPE.APPCREATOR == getRole() && getOSVersion().id.startsWith("UBU")) {
            postProvCmds.add("systemctl set-default multi-user.target")
        }
        if((Constants.ROLE_TYPE.INTEROPJMA == getRole() || Constants.ROLE_TYPE.INTEROPREAPER) && getOSVersion().id.startsWith("UBU")) {
            postProvCmds.add("systemctl set-default multi-user.target")
            postProvCmds.add("apt remove -y unattended-upgrades")
        }
        return postProvCmds
    }

    List<String> getCommandsForSubsets(int[] subsets) {
        String desiredHostname = getName().toUpperCase()
        String fqdn = getFqdn().toUpperCase()

        return m_aasdk.Config.getCommandsForSubsets(desiredHostname, fqdn, subsets)
    }


    boolean startLinuxUpdatesWithNra(int loopNum) {
        m_aasdk.Log.Info("VM Hostname is ${this.getName()} starting Updates for Linux OSes")
        String osVer = m_machineInfo.os_version.toString().toLowerCase()
        boolean isUbuntu = false
        boolean lockYumVersion = (['red','or','cent'].any{osVer.startsWith(it)} && !osVer.startsWith("redhat6"))
        boolean isSuse = false
        String updateCmd = null
        AResult theRes

        if(isYumBased() && !m_machineInfo.os_version.toString().startsWith("REDHAT6")) { //excluding redhat 6 from locking due to issues
            m_aasdk.Log.Info("VM version is ${osVer} for ${this.getName()}")
            if(loopNum == 1) {
                theRes = this.execute("yum clean all", 10)
            }
            if(lockYumVersion && !lockPackageManager()){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Unable to prevent rolling releases for ${this.getName()}!")
            }
            //String setProxyCmd = "/bin/bash -c \"sed -i '/^proxy=/{h;s/=.*/=http:\\/\\/${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}/};\${x;/^\$/{s//proxy=http:\\/\\/${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}/;H};x}' /etc/yum.conf\""
            //m_aasdk.Log.Debug("Executing the following: ${setProxyCmd} on ${this.getName()}")
            //theRes = this.execute(setProxyCmd, 300)
            //m_aasdk.Log.Debug("TheRes: ${theRes}")
            // FIXME: This is all horribly broken when an OS is not *specifically* pinned to a given version.
            // We need to 'pin' the OSes before we can safely run yum on them.
            updateCmd = "bash -login -c \"yum update --exclude=kernel* -y\""
        } else if(m_machineInfo.os_version.toString().toLowerCase().contains("ubuntu")) {
            ////using ssh since i was unable to successfully escape the quotes needed properly for the below commands
            //SshJ ssh = new SshJ(this.getIPAddress(), 'root', m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).getRootPassword(), m_aasdk)
            //ArrayList<String> proxyCmds = new ArrayList<String>()
            //proxyCmds += "touch /etc/apt/apt.conf.d/proxy.conf"
            ////if http proxy values does not exist, then add it
            //proxyCmds += "/bin/bash -c \"grep -q '^Acquire::http::Proxy ' /etc/apt/apt.conf.d/proxy.conf || echo 'Acquire::http::Proxy http://${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()};' >> /etc/apt/apt.conf.d/proxy.conf\""
            ////if http proxy value did not exist and we added it above, then update it with the quotes around the url, since I cound not do it with echo.  also if we change the proxy server
            ////then, it will be changed with this command
            //proxyCmds += "/bin/bash -c \"sed -i '/^Acquire::http::Proxy /{h;s/ .*/ \\\"http:\\/\\/${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}\\\";/}' /etc/apt/apt.conf.d/proxy.conf\""
            //proxyCmds.each {
            //    m_aasdk.Log.Debug("Executing the following: ${it} on ${this.getName()}")
            //    theRes = ssh.execute(it,false, 300)
            //    m_aasdk.Log.Debug("TheRes: ${theRes}")
            //}

            updateCmd = 'apt-get update -y'
            m_aasdk.Log.Debug("Executing the following: ${updateCmd} (to prime the pump) on ${this.getName()}")
            theRes = this.execute(updateCmd, 600)
            m_aasdk.Log.Debug("TheRes: ${theRes}")

            updateCmd = 'bash -c "export DEBIAN_FRONTEND=noninteractive & apt-get -y -o DPkg::options::=\'--force-confdef\' -o DPkg::options::=\'--force-confnew\' upgrade"'
            isUbuntu = true
        } else if(m_machineInfo.os_version.toString().toLowerCase().contains("suse")) {
            //boolean proxyWasSetup = setupSysconfigProxy()
            //m_aasdk.Log.Debug("proxyWasSetup = ${proxyWasSetup}")
            String suseConnectCmd = "bash --login -c \"SUSEConnect -r ${Constants.SuseActivationCode} -e ${Constants.SuseRegisteredMail}\""
            m_aasdk.Log.Debug("Executing the following: ${suseConnectCmd} on ${this.getName()}")
            theRes = this.execute(suseConnectCmd, 600)
            m_aasdk.Log.Debug("TheRes: ${theRes}")
            //if the suse has an issue connecting, we need to call cleanup
            if(theRes.result && theRes.result.toLowerCase().contains("invalid system credentials") && theRes.result.toLowerCase().contains("suseconnect --cleanup"))
            {
                m_aasdk.log.Debug("Suse had an issue connecting, need to call cleanup and reconnect")
                String cleanupCmd = "bash --login -c \"SUSEConnect --cleanup\""
                m_aasdk.Log.Debug("Executing the following: ${cleanupCmd} on ${this.getName()}")
                theRes = this.execute(cleanupCmd, 600)
                m_aasdk.Log.Debug("TheRes: ${theRes}")

                //rerun the connect
                m_aasdk.Log.Debug("Executing the following: ${suseConnectCmd} on ${this.getName()}")
                theRes = this.execute(suseConnectCmd, 600)
                m_aasdk.Log.Debug("TheRes: ${theRes}")
            }
            updateCmd = "zypper --non-interactive --no-gpg-checks up -y"
            isSuse = true
        }

        m_aasdk.Log.Debug("Executing the following: ${updateCmd} on ${this.getName()}")
        theRes = this.execute(updateCmd, 600)
        m_aasdk.Log.Debug("TheRes: ${theRes}")

        if(!theRes.result) {
            m_aasdk.Log.Warn("We didn't get a result. Bail out.")
            return false
        }
        if(isYumBased()) {
            if(theRes.result.toLowerCase().contains('nothing to do.')) {
                m_aasdk.Log.Warn("Machine is finished with updates ${this.getName()}")
                return true
            }
            if(theRes.result.toLowerCase().contains('no packages marked for update')) {
                m_aasdk.Log.Warn("Machine says nothing left to update ${this.getName()}")
                return true
            }
            m_aasdk.Log.Warn("Not done with updates on ${this.getName()}")
            return false
        }
        if(isUbuntu) {
            //Sometimes, if dpkg/ apt-get is interrupted, it'll cause an issue and require help
            if(theRes.result.toLowerCase().contains("dpkg was interrupted, you must manually run 'dpkg --configure -a' to correct the problem")) {
                m_aasdk.Log.Warn("dpkg needs to be reconfigured on ${this.getName()}")
                String reconfig_command = "export DEBIAN_FRONTEND=noninteractive DEBCONF_NONINTERACTIVE_SEEN=true & dpkg --configure -a --force-confnew --force-confold"
                m_aasdk.Log.Debug("Executing the following: ${reconfig_command} on ${this.getName()}")
                String reconfig_res = this.execute(reconfig_command, 600)
                m_aasdk.Log.Debug("reconfig_res: ${reconfig_res}")

                //now rerunning the original command
                m_aasdk.Log.Debug("retrying following: ${updateCmd} on ${this.getName()}")
                theRes = this.execute(updateCmd, 600)
                m_aasdk.Log.Debug("theRes: ${theRes}")

                //check to see if it failed again, if it did, then bail out
                if(!theRes.result) {
                    m_aasdk.Log.Warn("We didn't get a result again. Bail out.")
                    return false
                }
            }

            fixOpenVmTools()
            if(!theRes.result.toLowerCase().contains('0 upgraded, 0 newly installed, 0 to remove')) {
                m_aasdk.Log.Warn("Not done with updates on ${this.getName()}")
                return false
            }
            if(theRes.result.toLowerCase().contains('the following packages were automatically installed and are no longer required')) {
                String autoRemoveCmd = 'apt-get autoremove -y'
                AResult autoRem = this.execute(autoRemoveCmd, 300)
                m_aasdk.Log.Debug("autoRem: ${autoRem}")
            }

            String distUpgradeCmd = 'apt-get install -y'
            AResult distUpgradeRes = this.execute(distUpgradeCmd, 300)
            m_aasdk.Log.Debug("autoRem: ${distUpgradeRes}")
            if(!distUpgradeRes.result.toLowerCase().contains('0 upgraded, 0 newly installed, 0 to remove')) {
                m_aasdk.Log.Warn("Not done with updates on ${this.getName()}")
                return false
            }
            return true
        }

        if(isSuse) {
            if(!theRes.result.toLowerCase().contains('nothing to do.')) {
                m_aasdk.Log.Warn("Not done with updates on ${this.getName()}")
                return false
            }
            updateCmd = "zypper --non-interactive --no-gpg-checks up -y"
            m_aasdk.Log.Debug("Executing the following: ${updateCmd} on ${this.getName()}")
            theRes = this.execute(updateCmd, 600)
            if(!theRes.result.toLowerCase().contains('nothing to do.')) {
                m_aasdk.Log.Warn("Not done with updates on ${this.getName()}")
                return false
            }
        }

        m_aasdk.Log.Info("This VM should be done updating: ${this.getName()}")
        return true
    }

    void fixOpenVmTools() {
        // https://kb.vmware.com/s/article/59754
        // AUTOMATIOO-4777
        if(this.m_machineInfo.os_version.toString().startsWith("UBU") && this.isMachineNewerThan(Constants.OSVERSION.UBUNTU1804DSK)) {
            m_aasdk.Log.Info("Working around an open-vm-tools issue...")
            File tmpFile = File.createTempFile("CDA-", "-UBU")
            m_aasdk.Log.Info("tmpFile = ${tmpFile.getAbsolutePath()}")

            String openVmToolsSvcFile = "/lib/systemd/system/open-vm-tools.service"
            this.downloadFile(openVmToolsSvcFile, tmpFile.getAbsolutePath())
            String fileContents = tmpFile.getText()
            ArrayList<String> contentByLine = fileContents.split("\n")
            int insertionLine = 0
            boolean doInsertion = true
            for(int x = 0; x < contentByLine.size(); x++) {
                if(contentByLine[x].toLowerCase().startsWith("before")) {
                    if(contentByLine[x+1].toLowerCase().trim() == "") {
                        insertionLine = x + 1
                    }
                }
                if(contentByLine[x].toLowerCase().startsWith("after")) {
                    doInsertion = false
                    x = contentByLine.size() + 1
                }
            }
            if(doInsertion) {
                m_aasdk.Log.Trace("Altering ${openVmToolsSvcFile}")
                contentByLine.add(insertionLine, "After=dbus.service")
                contentByLine.add("")

                String fullContent = String.join("\n", contentByLine)
                tmpFile.setText(fullContent)
                this.uploadFile(tmpFile.getAbsolutePath(), openVmToolsSvcFile)
            } else {
                m_aasdk.Log.Trace("Skipping ${openVmToolsSvcFile}")
            }

            tmpFile = File.createTempFile("CDA-", "-UBU")
            m_aasdk.Log.Info("tmpFile = ${tmpFile.getAbsolutePath()}")

            String tmpConf = "/usr/lib/tmpfiles.d/tmp.conf"
            this.downloadFile(tmpConf, tmpFile.getAbsolutePath())
            fileContents = tmpFile.getText()
            contentByLine = fileContents.split("\n")
            boolean doReplace = false
            contentByLine.each {
                if(it.startsWith("D /tmp 1777 root root -")) {
                    doReplace = true
                }
            }
            if(doReplace) {
                m_aasdk.Log.Trace("Altering ${tmpConf}")
                m_aasdk.Config.searchAndReplaceSafe(tmpFile.getPath(), "D /tmp 1777 root root -", "#D /tmp 1777 root root -")
                this.uploadFile(tmpFile.getAbsolutePath(), tmpConf)
            } else {
                m_aasdk.Log.Trace("Skipping ${tmpConf}")
            }

        }
    }

    boolean startMacUpdatesWithNra() {
        boolean areWeDone = false
        m_aasdk.Log.Info("VM Hostname is ${this.getName()} starting Updates for MAC OSes")

        try {
            String proxySetupCmd = 'networksetup -setproxyautodiscovery "Ethernet" on'
            m_aasdk.Log.Debug("Executing the following: ${proxySetupCmd} on ${this.getName()}")
            AResult proxyCmdResult = this.execute(proxySetupCmd, 300)
            m_aasdk.Log.Debug("listCmdResult: ${proxyCmdResult}")

            //SshJ m_ssh = new SshJ(ipAddressForVm, username, password, m_aasdk, 22)
            String listUpdatesCmd = 'softwareupdate -l'
            m_aasdk.Log.Debug("Executing the following: ${listUpdatesCmd} on ${this.getName()}")
            AResult listCmdResult = this.execute(listUpdatesCmd, 300)
            m_aasdk.Log.Debug("listCmdResult: ${listCmdResult}")

            String updateCmd = 'softwareupdate -ir'
            m_aasdk.Log.Debug("Executing the following: ${updateCmd} on ${this.getName()}")
            AResult theRes = this.execute(updateCmd, 3600)
            m_aasdk.Log.Debug("TheRes: ${theRes}")
            if(!theRes.result && theRes.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                String strippedResResult = theRes.result.toLowerCase().replaceAll("\r", "").replaceAll("\n", "")
                if(strippedResResult.contains('done.')) {
                    m_aasdk.Log.Info("This VM should be done updating: ${this.getName()}")
                    areWeDone = true
                } else if(strippedResResult.endsWith("finding available software")) {
                    m_aasdk.Log.Warn("It appears we did not find any updates. We're done with ${this.getName()}")
                    areWeDone = true
                } else if(strippedResResult.endsWith("downloaded")) {
                    m_aasdk.Log.Warn("It appears we downloaded updates but did not install anything. I guess we are done with ${this.getName()}")
                    areWeDone = true
                }
            }
            else{
                //if we didn't get SUCCESS, the theRes.result will likely be null
                m_aasdk.Log.Warn("theRes was not successful, download isn't finished")
            }
        } catch(Exception e){
            m_aasdk.Log.Error("Exception in startMacUpdatesWithNra(); exception ${e.message}")
            return false
        }
        m_aasdk.Log.Info("Is this VM done with updates? ${this.getName()} : ${areWeDone}")
        return areWeDone
    }

    boolean isGivenVcRedistInstalled(int version, Constants.BITNESS bitness, boolean orGreater = false ) {
        ArrayList<String> bitnessStringArray = new ArrayList<String>()
        if(!version instanceof Integer){
            m_aasdk.Log.Error("isGivenVcRedistInstalled: version must be an Integer, returning false")
            return false
        }
        if(!bitness instanceof Constants.BITNESS){
            m_aasdk.Log.Error("isGivenVcRedistInstalled: bitness must be an Constants.BITNESS, returning false")
            return false
        }
        if(bitness == Constants.BITNESS.BOTH){
            //Gathering the X32 and X64 String values
            bitness.map.values().findAll{it != Constants.BITNESS.BOTH}.each{
                bitnessStringArray.add(it.toString())
            }
        } else {
            bitnessStringArray.add(bitness.toString())
        }
        //Using the format that Windows uses:
        Collections.replaceAll(bitnessStringArray, 'X32', 'X86')
        String searchTerm = "Visual C++"
        String command = "powershell.exe -ExecutionPolicy Unrestricted -Command \"Get-WmiObject Win32_Product -Filter \\\"Name LIKE '%${searchTerm}%'\\\" | foreach { \$_.Name + ',' }\""
        AResult res = this.execute(command, 60, true, 6,false)
        m_aasdk.Log.Debug("isGivenVcRedistInstalled: Result from running the powershell is ${res.result}")
        if(res.ResultType == Constants.RESULT_TYPE.SUCCESS) {
            if(res.result == null || res.result.trim() == "" || !res.result.contains(searchTerm)) {
                m_aasdk.Log.Warn("isGivenVcRedistInstalled: powershell command ${command} returned an invalid response: ${res}, returning false")
                return false
            }
        } else {
            m_aasdk.Log.Warn("isGivenVcRedistInstalled: powershell command ${command} failed with ${res}, returning false")
            return false
        }
        ArrayList versions = new ArrayList()
        ArrayList entries = res.result.toUpperCase().tokenize(',')
        //Gather version per entry, example entry: Microsoft Visual C++ 2019 X64 Minimum Runtime - 14.20.27508
        entries.each { String entry ->
            //Handling Constants.BITNESS.BOTH as well as X32 and X64
            bitnessStringArray.each{ bit ->
                //Ensure the entry contains the bitness and search term
                if(entry.contains(bit) && entry.contains(searchTerm.toUpperCase())){
                    //Extract the version from between the search term and bitness, dropping "Redistributable - " as it is inconsistently ordered
                    String match = StringUtils.substringBetween(entry.minus('REDISTRIBUTABLE -'), searchTerm.toUpperCase(), bit)?.toString()?.trim()
                    //Ensure the result is able to be compared to the version integer
                    if(match != null && !match.isEmpty() && match.isInteger()){
                        //Check for exact match or greater versions
                        if(orGreater){
                            if(match.toInteger() >= version){
                                versions.add(entry)
                            }
                        } else {
                            if(match.toInteger() == version){
                                versions.add(entry)
                            }
                        }
                    }
                }
            }
        }
        m_aasdk.Log.Debug("isGivenVcRedistInstalled: Searching for: ${searchTerm} ${version} ${bitness}, orGreater: ${orGreater}, has the versions: ${versions.join(', ')}")
        return !versions.isEmpty()
    }

    boolean startDiskCleanup(boolean doRebootFirst = true) {
        AResult result
        try {
            String winUpdateFolder = "c:\\WindowsUpdate"
            String diskCleanupPowershell = m_aasdk.Config.joinPaths(winUpdateFolder, "DiskCleanup.ps1")
            String diskCleanupReg = "DiskCleanup.reg"
            String destFile = "${winUpdateFolder}\\${diskCleanupReg}"

            if(this.getOSVersion() == Constants.OSVERSION.WIN2K12R2) {
                m_aasdk.Log.Info("Adding Desktop Experience feature")
                String command = "Powershell Install-WindowsFeature  Desktop-Experience"
                result = this.execute(command, 600, true)
                if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Error("Adding Desktop-Experience feature failed: Result: ${result}")
                    return false
                }
            }

            String cleanMgrPath = "C:\\Windows\\System32\\cleanmgr.exe"
            if(this.fileExists(cleanMgrPath)) {
                if(this.isMachineNewerThan(Constants.OSVERSION.WIN10) || this.isMachineNewerThan(Constants.OSVERSION.WIN2K16)) {
                    if(doRebootFirst && !this.rebootAndWaitForNra()) {
                        m_aasdk.Log.Error("failed to reboot machine so we will not attempt the Disk Cleanup.")
                        return false
                    }
                    m_aasdk.Log.Info("Running Disk Cleanup via powershell..This can take some time to complete")
                    String test = "powershell -File ${diskCleanupPowershell} -Verbose"
                    result = this.execute(test, 3600, true)
                    if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Error("failed to execute the Disk Cleanup via powershell, error message: ${result.message}")
                        return false
                    }
                } else {
                    m_aasdk.Log.Info("Importing registry values from ${destFile}")
                result = this.execute("regedit.exe /S ${destFile}", 600, true)
                    if(result.exitCode != 0) {
                    m_aasdk.Log.Error("failed to import registry file ${destFile}, error message: ${result.message}")
                    return false
                }

                if(doRebootFirst && !this.rebootAndWaitForNra()) {
                    m_aasdk.Log.Error("failed to reboot machine so we will not attempt the Disk Cleanup.")
                    return false
                }
                m_aasdk.Log.Info("Running Disk Cleanup..This can take some time to complete")
                    String test = "START /WAIT cleanmgr.exe /SAGERUN:10"
                    if(this.getOSVersion().id.contains("WIN2K")) {
                        test += " /verylowdisk"
                    }
                    result = this.execute(test, 3600, true)
                if(result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    m_aasdk.Log.Error("failed to execute the Disk Cleanup, error message: ${result.message}")
                    return false
                }
                }
            } else {
                m_aasdk.Log.Info("Not running Disk Cleanup since this ${cleanMgrPath} does not exist on this system.")
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("Exception occurred in ${new Object(){}.getClass().getEnclosingMethod().getName()}. Exception: ${ex.message}")
            return false
        }
        return true
    }

    boolean checkMVisionAWSPodExists(String podName = m_aasdk.getConfig().getMvisionPodName()) {

        String powershellScriptFileOnRemote = m_aasdk.getConfig().joinPaths(m_aasdk.getConfig().getAutomationDir(), "AASDK", "scripts", "PowershellUtils", "MVisionPodStatus.ps1")

        String localJMAScriptPath = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "scripts", "PowershellUtils", "MVisionPodStatus.ps1")
        m_aasdk.Log.Info("Powershell local jma script path is ${localJMAScriptPath}")
        String accessKey = m_aasdk.Config.getUserParamItem("aws_access_key")
        String secretAccessKey = m_aasdk.Config.getUserParamItem("aws_secret_access_key")
        if(!this.fileExists(powershellScriptFileOnRemote)) {
            //Let's upload the file from reaper JMA to the controller
            if(!this.uploadFile(localJMAScriptPath, powershellScriptFileOnRemote)) {
                m_aasdk.Log.Error("File does not exist ${powershellScriptFileOnRemote}")
                return true
            }
        }

        String command =  "Powershell -File ${powershellScriptFileOnRemote} -accessKey ${accessKey} -secretKey ${secretAccessKey}"

        AResult res = this.execute(command, 600, true)
        m_aasdk.Log.Info("Output from calling ${powershellScriptFileOnRemote} is ${res.result}")
        if(res && res.result && res.result.contains(podName.toLowerCase())) {
            m_aasdk.Log.Info("VPC still exists, return true}")
            return true
        }
        return false
    }

    //this can be depreicated once we have a VSphere library that supports VSphere 6.5
    public static boolean installPowerCliOnCtrl() {
        m_aasdk.Log.Debug("installPowerCliOnCtrl() starting")
        OSLayer osLayer = new OSLayer(m_aasdk)
        ArrayList<Machine> ctrlMachines = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        if(ctrlMachines != null && ctrlMachines.size() > 0) {
            installPowerCliOnCtrl(ctrlMachines[0])
        }

        return false
    }

    public static boolean installPowerCliOnCtrl(Machine ctrlMachine) {
        m_aasdk.Log.Debug("installPowerCliOnCtrl() starting on ctrl")
        Boolean overallResult = true
        String cacheLocation = m_aasdk.Config.getCaasFQDNEx(m_aasdk.Config.getJqmFqdn())
        String zipFileName = "VMware-PowerCLI.zip"
        String locInCache = "${cacheLocation}\\PowerCli\\${zipFileName}"
        String destDir = "${m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(),"Artifacts")}\\PowerCLI"
        Credential cacheCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE)
        Boolean isInstalled = false

        //check if installed first
        m_aasdk.Log.Debug("checking if VMware.PowerCLI module is already installed on the controller")
        //String checkModule = "powershell -Command \"Get-InstalledModule VMware.PowerCLI\""
        String checkModule = "powershell -ExecutionPolicy Unrestricted -Command \"Set-PowerCLIConfiguration -ParticipateInCeip \$false -Confirm:\$false;Get-PowerCLIVersion\""
        AResult res = ctrlMachine.execute(checkModule, 300, true)
        if(res.result.toString().contains("UserFriendlyVersion")) {
            m_aasdk.Log.Debug("VMware.PowerCLI is already installed on ${ctrlMachine}")
            isInstalled = true
        }

        if(isInstalled) {
            return true
        }

        m_aasdk.Log.Debug("VMware.PowerCLI module was not found, so we will install it now")
        m_aasdk.Log.Info("Beginning download of PowerCLI of ${zipFileName}")
        if(!ctrlMachine.connectToShare(cacheLocation, Constants.CREDENTIAL_TYPE.CACHE)) {
            m_aasdk.Log.Warn("Connecting to share ${cacheLocation} failed")
            overallResult = false
        }

        String copyCommand = "echo d | XCOPY /E /I /Y ${locInCache} ${destDir}"
        res = ctrlMachine.execute(copyCommand, 600, true)
        //disconnect cache share since we are done with it now
        if(!ctrlMachine.disconnectShare(cacheLocation)) {
            m_aasdk.Log.Warn("Deleting the connection to ${cacheLocation} failed on ${ctrlMachine.getName()}")
        }
        if(res.ResultType == Constants.RESULT_TYPE.SUCCESS && ctrlMachine.fileExists("${destDir}\\${zipFileName}")) {
            m_aasdk.Log.Info("Copying from ${locInCache} to ${destDir} succeeded on ${ctrlMachine.getName()}. Result: ${res}")
            // find powershell module folder to unzip to
            String cmd = "powershell -ExecutionPolicy Unrestricted -Command \"\$env:PSModulePath\""
            res = ctrlMachine.execute(cmd,300,true)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("failed to execute command ${cmd}")
                overallResult = false
            } else {
                ArrayList<String> modulesPath = res.result.toString().split(';')
                if(modulesPath.size() == 0){
                    m_aasdk.Log.Error("did not find a PowerShell modules folder")
                    overallResult = false
                }

                String modPath = modulesPath[0]
                m_aasdk.Log.Trace("Unzipping file: ${destDir}\\${zipFileName} to PowerShell Modules folder ${modPath} on ${ctrlMachine.getName()}")
                if(!ctrlMachine.unzip("${destDir}\\${zipFileName}", modPath)) {
                    m_aasdk.Log.Error("Extracting ${zipFileName} to ${modPath} was unsuccessful on ${ctrlMachine.getName()}")
                    overallResult = false
                } else {
                    m_aasdk.Log.Info("Unzipping ${zipFileName} to ${modPath} succeeded on ${ctrlMachine.getName()}")
                }
            }
        } else {
            m_aasdk.Log.Error("Copying from ${locInCache} to ${destDir} failed on ${ctrlMachine.getName()}. Result: ${res}")
            overallResult = false
        }

        if(overallResult) {
            String powerCliCmd = "powershell -ExecutionPolicy Unrestricted -Command \"Import-Module VMware.PowerCLI; Set-PowerCLIConfiguration -InvalidCertificateAction ignore -confirm:\$false\""
            res = ctrlMachine.execute(powerCliCmd, 600, true)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("Failed to import VMware.PowerCLI using command ${powerCliCmd}")
                overallResult = false
            }
        }

        return overallResult
    }

    public String getEsxHostName(){
        return provision.getEsxHostName()
    }

    public void sysprep() {
        String name = this.getName()
        if(!name.toUpperCase().startsWith(m_aasdk.Config.getPodNumber().toUpperCase())){
            m_aasdk.Log.Warn("${name} does not start with pod number ${m_aasdk.Config.getPodNumber()}")
        }
        String src = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "scripts", "DomainJoin", "AnswerFiles")
        String answerFile = m_aasdk.Config.joinPaths(src, "${this.getOSVersion()}.xml")
        String answerFileRemote = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "${this.getOSVersion()}.xml")
        def file = new File(answerFile)
        def originalContents = file.text
        def newContents = file.text.replace('%MACHINENAME%', "${name}")
        file.text = newContents
        if(file.exists()){
            this.uploadFile(answerFile, answerFileRemote)
            file.text = originalContents

            AResult initResult = this.execute("start \"Running Sysprep\" \"%windir%\\system32\\sysprep\\sysprep.exe\" /oobe /generalize /reboot /unattend:${answerFileRemote}", 10, true)
            if(initResult.getExitCode() == 0) {
                m_aasdk.Log.Info("${name} initiated sysprep.")
            } else {
                m_aasdk.Log.Error("${name} was unable to respond to sysprep in a timely mannor.")
            }
            getNra().shutdownNRA()
            if(this.waitForNra(1200)){
                m_aasdk.Log.Info("${name} has completed sysprep.")
                AResult regRes = this.execute("reg add \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v AutoLogonCount /t REG_DWORD /d 987 /f", 10, true)
                if(regRes.getExitCode() == 0) {
                    m_aasdk.Log.Info("${name} allows multiple autologins.")
                } else {
                    m_aasdk.Log.Error("${name} was unable permit multiple autologins")
                }

                //FIXME: This hack is to allow the sysprep to reuse the same hostname for 2019. There is a w10 bug that apparently applies to w19 as well.
                //FIXME: https://social.technet.microsoft.com/Forums/azure/en-US/4b5bbb14-755d-4555-80b5-13b34990094c/script-to-inject-computername-variable-in-to-sysprep-process-for-windows-10?forum=win10itprosetup
                //FIXME: Error from sysprep log: Failed to read the Key UserData\FullName\Value from Blackboard defaulting to WIN
                if(this.getOSVersion() == Constants.OSVERSION.WIN2K19){
                    AResult tempNameResult = this.execute("wmic ComputerSystem where caption=\"%COMPUTERNAME%\" rename \"${name}\"", 10, true)
                    if(tempNameResult.getExitCode() == 0) {
                        m_aasdk.Log.Info("${name} renamed for sysprep.")
                        this.rebootAndWaitForNra()
                    } else {
                        m_aasdk.Log.Error("${name} was unable to rename in a timely mannor.")
                    }
                }

            } else {
                m_aasdk.Log.Error("${name} was unable to respond after sysprep")
            }
        } else {
            m_aasdk.Log.Error("This OS is not currently supported for sysprep; missing answer file.")
        }
    }

    boolean setEnvironmentVariable(String key, String value) {
        String cmd = "setx ${key} ${value}"
        AResult res = this.execute(cmd, 5, true)
        //m_aasdk.Log.Debug("Result from running the setx is ${res.result}")
        try {
            if(res.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                // if res.result is null this throws an Exception caught below
                if(!res.result.toString().toLowerCase().contains("specified value was saved")) {
                    return false
                }
            } else {
                m_aasdk.Log.Warn("setEnvironmentVariable() command ${cmd} failed with ${res}")
                return false
            }
        } catch (Exception ex) {
            m_aasdk.Log.Warn("setEnvironmentVariable() threw an Exception: ${ex.message}")
            return false
        }
        return true
    }

    public boolean doesHostnameMatchIpAddress(boolean deadNRAisOk = true) {
        String expected = m_machineInfo.getName()
        boolean toRet = false
        // If NRA isn't running we don't care if hostnames match.
        if(deadNRAisOk && !this.isNraRunning()) {
            return true
        }
        AResult theRes = this.execute("hostname", 60, true)
        if(null != theRes.result && theRes.exitCode == 0) {
            String actual = theRes.result.toString()
            if(actual.toUpperCase().contains(expected.toUpperCase())) {
                toRet = true
            } else {
                m_aasdk.Log.Trace("validateHostnameWithNra: Hostname does not match ${expected} != ${actual}")
            }
        } else {
            m_aasdk.Log.Trace("validateHostnameWithNra: Could not execute hostname command: ${theRes}")
        }
        return toRet
    }

    public boolean uploadSDeleteBinary() {
        if(OSType.WINDOWS == getOSType()) {
            powerOn(false)
            String sDeleteBinary = "sdelete.exe"
            if(machineInfo.bitness == Constants.BITNESS.X64){
                sDeleteBinary = "sdelete64.exe"
            }
            String sdFileLocalPath = Helper.joinPathsEx(OSType.WINDOWS, m_aasdk.Config.getAutomationDir(), "SDelete", sDeleteBinary)
            String sdFilePath = Helper.joinPathsEx(OSType.WINDOWS, "C:", "SDelete", sDeleteBinary)
            if(new File(sdFileLocalPath).exists()) {
                AResult res = getNra().uploadFile(sdFileLocalPath, sdFilePath)
                if(Constants.RESULT_TYPE.SUCCESS != res.ResultType) {
                    m_aasdk.Log.Error("zeroFreeSpace: failed to upload ${sDeleteBinary}")
                    return false
                }
            } else {
                throw new Exception("Could not find sdelete.exe on NPS Worker")
            }
        } else if (OSType.MAC == getOSType()) {
            powerOn(false)
            String gshredLocalPath = Helper.joinPathsEx(OSType.WINDOWS, m_aasdk.Config.getAutomationDir(), "gshred", "gshred")
            String gshredPath = Helper.joinPathsEx(OSType.MAC,"/opt","gshred","gshred")
            if(new File(gshredLocalPath).exists()) {
                AResult res = getNra().uploadFile(gshredLocalPath, gshredPath)
                if(Constants.RESULT_TYPE.SUCCESS != res.ResultType) {
                    m_aasdk.Log.Error("zeroFreeSpace: failed to upload gshred")
                    return false
                }
                res = getNra().execute("chmod +x ${gshredPath}", 30, false, 0)
                if(Constants.RESULT_TYPE.SUCCESS != res.ResultType) {
                    m_aasdk.Log.Error("zeroFreeSpace: failed set permissions on gshred")
                    return false
                }
            } else {
                throw new Exception("Could not find gshred binary on NPS Worker")
            }
        }
        return true
    }

    public boolean zeroFreeSpace(boolean useNRA, int timeoutMinutes = 20) {
        String automationDir = Constants.automationFolderByOSType[getOSType()]
        String nraLogDir = Constants.nraLogFolderByOSType[getOSType()]

        if(OSType.WINDOWS == getOSType() || OSType.LINUX == getOSType() || OSType.MAC == getOSType())
        {
            String sdFilePath = ""
            String arguments = ""
            if(OSType.WINDOWS == getOSType()) {
                String sDeleteBinary = "sdelete.exe"
                if(machineInfo.bitness == Constants.BITNESS.X64){
                    sDeleteBinary = "sdelete64.exe"
                }
                sdFilePath = Helper.joinPathsEx(OSType.WINDOWS, "C:", "SDelete", sDeleteBinary)
                arguments = "-accepteula -nobanner -p 3 -s -r  ${automationDir} ${nraLogDir}"
            }
            else if (OSType.LINUX == getOSType()) {
                sdFilePath = "/bin/bash"
                arguments = "-c 'find ${automationDir} ${nraLogDir} -type f -exec shred -n 1 -v -u {} \\; ; rm -rf ${automationDir};' > /tmp/sdelete.log 2>&1" //This doesn't work with NRA. NRA doesn't work right when single quotes are involed. Use VMTools instead.
            } else if (OSType.MAC == getOSType()) {
                automationDir = automationDir + "/NRA"
                sdFilePath = "/bin/bash"
                arguments = "-c 'find ${automationDir} ${nraLogDir} -type f -exec /opt/gshred/gshred -u -v -f {} \\; ; rm -rf ${automationDir}' > /tmp/sdelete.log 2>&1" //This doesn't work with NRA. NRA doesn't work right when single quotes are involed. Use VMTools instead.
            }

            m_aasdk.Log.Info("Zeroing free space on machine: ${machineInfo.name}")
            String timingName = "ZeroFreeSpace: ${m_machineInfo.name}"
            if(useNRA){
                if(OSType.LINUX == getOSType() || OSType.MAC == getOSType()) {
                    throw new Exception("zeroFreeSpace not supported with NRA on Linux or Mac")
                }

                m_aasdk.Log.StartTiming(timingName)
                AResult res = getNra().executeAsync("${sdFilePath} ${arguments}", 30, false, 0)
                res = getNra().waitForExecuteAsync(res.getPID(), res.getStartTime(), Constants.minutesToSeconds(timeoutMinutes))
                long taskDur = m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Log.Info("ZeroFreeSpace on machine: ${machineInfo.name} completed in Time = ${Constants.millisecondsToMinutes(taskDur)} minutes")
                if(0 != res.exitCode){
                    m_aasdk.Log.Error("ZeroFreeSpace failed. Result: ${res.result}")
                    return false
                }
            }
            else {
                //We need this branch for when a machine is running in Red Lab
                Provision prov = getProvision()
                if(prov instanceof VSphere) {
                    String adminUser = credentials.rootUsername
                    String adminPass = credentials.rootPassword
                    if(getOSType() == Constants.OSTYPE.WINDOWS) {
                        Credential defaultCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
                        adminUser = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(getOSLanguage(), "ADMINISTRATOR")
                        adminPass = defaultCreds.rootPassword
                    }
                    long pid = prov.startProgramInGuest(username: adminUser, password: adminPass, programPath: sdFilePath, arguments: arguments, 10, 30000)
                    if(pid != -1) {
                        m_aasdk.Log.StartTiming(timingName)
                        int exitCode = prov.getExitCode(pid, adminUser, adminPass)
                        if(exitCode != -1)
                            m_aasdk.Log.Warn("This shouldn't be done yet... freeZeroSpace finished with exitCode:${exitCode}")

                        long startTime = System.currentTimeMillis()
                        long currentTime = startTime
                        int timeoutMilliseconds = timeoutMinutes * 60 * 1000
                        while(exitCode < 0 && currentTime - startTime < timeoutMilliseconds) {
                            try {
                                exitCode = prov.getExitCodeEx(pid, adminUser, adminPass)
                                if(exitCode == -1) {
                                    currentTime = System.currentTimeMillis()
                                    m_aasdk.Log.Trace("ZeroFreeSpace on machine: ${machineInfo.name} is still running, process id: ${pid}, ${Constants.millisecondsToMinutes(currentTime - startTime)} minutes")
                                    Thread.sleep(Constants.secondsToMilliseonds(30))
                                }
                                else if(exitCode == -2) {
                                    currentTime = System.currentTimeMillis()
                                    m_aasdk.Log.Trace("ZeroFreeSpace could not find process info on machine: ${machineInfo.name}, Been running for ${Constants.millisecondsToMinutes(currentTime - startTime)} minutes")
                                    boolean doesAutomationStillExist = prov.findFileInGuest(adminUser, adminPass, automationDir)
                                    if(doesAutomationStillExist) {
                                        m_aasdk.Log.Warn("ZeroFreeSpace on machine: Automation directory still present. trying to zero free space again...")
                                        Thread.sleep(Constants.secondsToMilliseonds(2))
                                        pid = prov.startProgramInGuest(username: adminUser, password: adminPass, programPath: sdFilePath, arguments: arguments, 10, 30000)
                                    } else {
                                        m_aasdk.Log.Info("ZeroFreeSpace on machine: Automation directory not found, assuming zeroFreeSpace finished before we could get the exit code.")
                                        exitCode = 0
                                    }
                                }
                            } catch(Exception E) {
                                m_aasdk.Log.Error("ZeroFreeSpace encountered an exception on machine: ${E.message}.", E)
                                Thread.sleep(Constants.secondsToMilliseonds(2))
                            }
                        }
                        long taskDur = m_aasdk.Log.StopTiming(timingName)
                        if(exitCode >= 0) {
                            m_aasdk.Log.Info("ZeroFreeSpace on machine: ${machineInfo.name} completed in Time = ${Constants.millisecondsToMinutes(taskDur)} minutes")
                        } else {
                            m_aasdk.Log.Warn("ZeroFreeSpace on machine: ${machineInfo.name} Did not complete in time. Timed out after ${Constants.millisecondsToMinutes(taskDur)} minutes. ")
                        }
                        boolean doesAutomationStillExist = prov.findFileInGuest(adminUser, adminPass, automationDir)
                        if(doesAutomationStillExist) {
                            m_aasdk.Log.Error("ZeroFreeSpace on machine: Automation directory still present.")
                        }
                        return !doesAutomationStillExist
                    }
                    else {
                        throw new Exception("Unable to start sDelete with VMTools")
                    }
                }
                else {
                    throw new Exception("Why did you come here dude? Just Why?")
                }
            }
        }

        return true
    }

    public boolean registerRedHat() {
        if(this.OSVersion.desc.toLowerCase().contains("redhat")) {
            String cmd1 = "curl -L -x \"http://proxy.ess.gslb.entsec.com:9090\" \"http://dnventrhsat1.corp.entsec.com/pub/katello-ca-consumer-latest.noarch.rpm\" --output /tmp/katello-ca-consumer-latest.noarch.rpm "
            AResult theRes = execute(cmd1, 300, false, 3)
            if(theRes.exitCode != 0) {
                m_aasdk.Log.Error("registerRedHat: machine ${this.getName()} encountered an error executing cmd1. Result: ${theRes.result}")
                return false
            }

            String cmd2 = "yum localinstall /tmp/katello-ca-consumer-latest.noarch.rpm -y"
            theRes = execute(cmd2, 300, false, 3)
            if(theRes.exitCode != 0) {
                m_aasdk.Log.Error("registerRedHat: machine ${this.getName()} encountered an error executing cmd2. Result: ${theRes.result}")
                return false
            }

            String cmd3 = "subscription-manager register --org Eng_Shared_Services --activationkey RHEL_Eng_Shrd_ACT_Key"
            theRes = execute(cmd3, 300, false, 3)
            if(theRes.exitCode != 0 && theRes.exitCode != 64) { //exit code 64 is "System already registered"
                m_aasdk.Log.Error("registerRedHat: machine ${this.getName()} encountered an error executing cmd3. Result: ${theRes.result}")
                return false
            }

            String cmd4 = "subscription-manager identity"
            theRes = execute(cmd4, 600, false, 3)
            if(theRes.exitCode != 0) {
                m_aasdk.Log.Error("registerRedHat: machine ${this.getName()} is not registered after running commands. Result: ${theRes.result}")
                return false
            }
            m_aasdk.Log.Info("registerRedHat: machine ${this.getName()} has been successfully registered.")
        }
        return true
    }
    public boolean registerRedHatLocalRepos() {
        if(this.OSVersion.desc.toLowerCase().contains("redhat")) {
            //scripts/Linux/RedHat_Local_repo.sh


            String scriptLocalPath = Helper.joinPaths(SystemUtils.IS_OS_LINUX, Config.getProjectRoot(), "scripts", "linux", "RedHat_Local_repo.sh" )
            String destinationDir = Helper.joinPaths(true, Config.getAutomationDirNps(Constants.OSTYPE.LINUX), "scripts", "linux")
            String destinationPath = Helper.joinPaths(true, destinationDir, "RedHat_Local_repo.sh" )

            String cmd0 = "mkdir -p ${destinationDir}"
            AResult theRes = execute(cmd0,10, false, 3)
            if(theRes.exitCode != 0) {
                m_aasdk.Log.Error("registerRedHatLocalRepos: machine ${this.getName()} encountered an error executing cmd0. Result: ${theRes.result}")
                return false
            }

            theRes = getNra().uploadFile(scriptLocalPath, destinationPath)
            if(theRes.exitCode != 0) {
                m_aasdk.Log.Error("registerRedHatLocalRepos: machine ${this.getName()} encountered an error uploading RedHat_Local_repo. Result: ${theRes.result}")
                return false
            }

            String cmd1 = "chmod 777 ${destinationPath}"
            theRes = execute(cmd1,10, false, 3)
            if(theRes.exitCode != 0) {
                m_aasdk.Log.Error("registerRedHatLocalRepos: machine ${this.getName()} encountered an error executing cmd1. Result: ${theRes.result}")
                return false
            }

            String cmd2 = "${destinationPath}"
            theRes = execute(cmd2,300, false, 3)
            if(theRes.exitCode != 0) {
                m_aasdk.Log.Error("registerRedHatLocalRepos: machine ${this.getName()} encountered an error executing cmd2. Result: ${theRes.result}")
                return false
            }
        }
        return true
    }

    public boolean disableSeLinuxMode(){
        m_aasdk.Log.Info("disableSeLinuxMode(): For machine ${this.getName()}")
        String seCmd = "sudo grubby --update-kernel ALL --args selinux=0"

        AResult seResult = execute(seCmd, 120, true)
        m_aasdk.Log.Info("disableSeLinuxMode(): Rebooting machine ${this.getName()}")
        this.rebootAndWaitForNra(5)

        AResult seStatus
        m_aasdk.Log.Info("setSeLinuxMode() Result: ${seResult.stdOut}")
        if(seResult.exitCode == 0 && seResult.resultType == Constants.RESULT_TYPE.SUCCESS) {
            seStatus = execute("sudo sestatus", 120, true)
            if(seStatus.stdOut.contains("enabled")){
                m_aasdk.Log.Warn("setSeLinuxMode(): Failed to set the SeLinux mode on ${this.getName()}. ")
            }
            else{
                m_aasdk.Log.Info("setSeLinuxMode(): set the SeLinux mode on  ${this.getName()}. ")
            }
        }

        return true
    }
}
