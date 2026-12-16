package com.mcafee.mis.aasdk.os.provision.vsphere

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Credentials
import com.mcafee.mis.aasdk.os.remoting.SshJ
import com.vmware.vim25.DistributedVirtualSwitchPortConnection
import com.vmware.vim25.DuplicateName
import com.vmware.vim25.HostRuntimeInfo
import com.vmware.vim25.HostSystemConnectionState
import com.vmware.vim25.HostSystemPowerState
import com.vmware.vim25.ManagedObjectReference
import com.vmware.vim25.ServiceContent
import com.vmware.vim25.ServiceLocator
import com.vmware.vim25.ServiceLocatorNamePassword
import com.vmware.vim25.VirtualDeviceBackingInfo
import com.vmware.vim25.VirtualEthernetCardDistributedVirtualPortBackingInfo
import com.vmware.vim25.VirtualEthernetCardNetworkBackingInfo
import com.vmware.vim25.mo.ComputeResource
import com.vmware.vim25.mo.Datacenter
import com.vmware.vim25.mo.Datastore
import com.vmware.vim25.mo.DistributedVirtualPortgroup
import com.vmware.vim25.mo.DistributedVirtualSwitch
import com.vmware.vim25.mo.FileManager
import com.vmware.vim25.mo.Folder
import com.vmware.vim25.mo.HostSystem
import com.vmware.vim25.mo.InventoryNavigator
import com.vmware.vim25.mo.ManagedEntity
import com.vmware.vim25.mo.Network
import com.vmware.vim25.mo.ResourcePool
import com.vmware.vim25.mo.ServiceInstance
import com.vmware.vim25.mo.Task
import com.vmware.vim25.mo.VirtualMachine
import com.vmware.vim25.mo.util.MorUtil
import groovy.transform.WithReadLock
import org.apache.commons.lang.StringUtils

import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.rmi.RemoteException
import java.security.MessageDigest
import java.security.cert.Certificate
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap

class VCenterBase {
    protected synchronized URL m_vcUrl = null
    private String m_vcUsername = null
    private String m_vcPassword = null
    private String m_dcName = null //Can't store the full working dataCenter object because it will go stale after certain periods of time. So just track it's name
    protected synchronized ServiceInstance m_serviceInstance = null
    protected synchronized ServiceLocator m_serviceLocator = null
    private synchronized Date m_lastConnectTime = null
    protected static Core m_aasdk = null

    protected synchronized ConcurrentHashMap m_cdaVirtualMachineMap = new ConcurrentHashMap<String, CDAVirtualMachine>()
    protected synchronized ConcurrentHashMap m_computeResourceMap = new ConcurrentHashMap<String, ComputeResource>()
    protected synchronized ConcurrentHashMap m_datacenterMap = new ConcurrentHashMap<String, Datacenter>()
    protected synchronized ConcurrentHashMap m_datastoreMap = new ConcurrentHashMap<String, Datastore>()
    protected synchronized ConcurrentHashMap m_folderMap = new ConcurrentHashMap<String, Folder>()
    protected synchronized ConcurrentHashMap m_hostSystemMap = new ConcurrentHashMap<String, HostSystem>()
    protected synchronized ConcurrentHashMap m_networkMap = new ConcurrentHashMap<String, Network>()
    protected synchronized ConcurrentHashMap m_resourcePoolMap = new ConcurrentHashMap<String, ResourcePool>()

    public synchronized ConcurrentHashMap cacheHits = new ConcurrentHashMap<String, Integer>()

    private static synchronized String m_RootFolderName = "--ROOT-FOLDER--"

    VCenterBase(Core aasdk, String vCenterHost, String workingDataCenter, String vcUsername, String vcPassword) {
        if (vCenterHost == null)       throw new IllegalArgumentException("vCenterHost must not be null");
        if (workingDataCenter == null) throw new IllegalArgumentException("workingDataCenter must not be null");

        long startTime = System.currentTimeMillis()
        m_aasdk = aasdk
        m_dcName = workingDataCenter
        m_vcUsername = vcUsername
        m_vcPassword = vcPassword

        if(null != vCenterHost) {
            if(vCenterHost.toLowerCase().startsWith("https")) {
                m_vcUrl = new URL("${vCenterHost}/sdk")
            } else {
                m_vcUrl = new URL("https://${vCenterHost}/sdk")
            }
        }
        if(null == m_vcUsername)
            m_vcUsername = m_aasdk.Config.getVSphereUsername()
        if(null == m_vcPassword)
            m_vcPassword = m_aasdk.Config.getVSpherePassword()
        long elapsedTime = System.currentTimeMillis() - startTime

        if(workingDataCenter != null){
            setWorkingDatacenter(workingDataCenter)
        }
        m_aasdk.Log.Trace("Elapsed Time (VM): " + (elapsedTime / 1000) + " secs")
    }

    public void setWorkingDatacenter(String dataCenterName) {
        m_dcName = dataCenterName
    }

    public String getWorkingDatacenter() {
        return m_dcName
    }

    public String getVCenterHostname(){
        return m_vcUrl.getProtocol() + "://" + m_vcUrl.getAuthority();
    }

    static String getPathByManagedEntity(ManagedEntity obj) {
        ManagedEntity current = obj
        String path = obj.getName()
        //This assumes the Datacenter will be the top level object that we care about for pathing.
        while(current.getParent() != null && current.getClass().getSimpleName() != 'Datacenter') {
            path = current.getParent().getName() + '/' + path
            current = current.getParent()
        }
        return path
    }

    ManagedEntity getManagedEntityByPath(String path) {
        return getServiceInstance().getSearchIndex().findByInventoryPath(path)
    }
    /**
     * This function will return true if the supplied Machine passes every test, defaults replaced by the constraints HashMap.
     * @param CDAVirtualMachine mech
     * @param HashMap constraints (optional) - keys are tools, ip, hostname, & pod; values are booleans (currently)
     * @return boolean success
     */
    static boolean vSphereMachineReady(CDAVirtualMachine mech, HashMap constraints = [
            ip      : true,
            hostname: true,
            tools   : true,
            pod     : true
    ]) {
        String pod = m_aasdk.Config.getPodNumber()
        if(mech == null || !(mech instanceof CDAVirtualMachine)){
            m_aasdk.Log.Error("vSphereMachineReady: target not found")
            return false
        }
        if(constraints.containsKey('tools') && constraints.tools ){
            if(mech.getGuest().toolsRunningStatus != 'guestToolsRunning'){
                m_aasdk.Log.Error("vSphereMachineReady: guest tools are not ready on ${mech.name}")
                return false
            }
        }
        if(constraints.containsKey('ip') && constraints.ip ){
            //Could be problematic for SIEM
            if(mech.getGuest().ipAddress == null ){
                m_aasdk.Log.Error("vSphereMachineReady: IP is not ready on ${mech.name}")
                return false
            }
        }
        if(constraints.containsKey('hostname') && constraints.hostname ){
            if(mech.getGuest().hostName == null){
                m_aasdk.Log.Error("vSphereMachineReady: Hostname is not ready on ${mech.name}")
                return false
            }
        }
        if(constraints.containsKey('pod') && constraints.pod ){
            //Problematic for orbit
            if(!mech.getGuest().hostName.startsWith(pod)){
                m_aasdk.Log.Error("vSphereMachineReady: Hostname does not start with ${pod}, thus is not ready on ${mech.name}")
                return false
            }
        }
        m_aasdk.Log.Info("vSphereMachineReady: Validated ${constraints.entrySet().join(', ')}, ${mech.name} is ready")
        return true
    }

    public void resetServiceInstance() {
        m_aasdk.Log.Warn("Resetting vSphere ServiceInstance")
        isServiceTimedout(true)
        getServiceInstance()
    }

    public synchronized void resetVSphereCaches() {
        m_cdaVirtualMachineMap = new ConcurrentHashMap<String, CDAVirtualMachine>()
        m_computeResourceMap = new ConcurrentHashMap<String, ComputeResource>()
        m_datacenterMap = new ConcurrentHashMap<String, Datacenter>()
        m_datastoreMap = new ConcurrentHashMap<String, Datastore>()
        m_folderMap = new ConcurrentHashMap<String, Folder>()
        m_hostSystemMap = new ConcurrentHashMap<String, HostSystem>()
        m_networkMap = new ConcurrentHashMap<String, Network>()
        m_resourcePoolMap = new ConcurrentHashMap<String, ResourcePool>()
        cacheHits.each {
            m_aasdk.Log.Trace("VCenterBase: Hit vSphereCache for '${it.getKey()}' ${it.getValue()} times.")
        }
        cacheHits = new ConcurrentHashMap<String, Integer>()
        m_aasdk.Log.Trace("Cache is being reset")
    }

    public synchronized boolean isServiceInstanceAlive() {
        if(m_serviceInstance == null || isServiceTimedout()) {
            //this.vmObject = null
            m_aasdk.Log.Trace("ServiceInstance is null or timed out")
            return false
        } else {
            try {
                // If the vSphere session is closed, currentTime method will hit an exception
                // This is an indirect way of determining if the session has timed-out!
                m_serviceInstance.currentTime()
                return true
            } catch(Exception e) {
                m_aasdk.Log.Trace(e.toString())
                //this.vmObject = null
                return false
            }
        }
    }

    private boolean isServiceTimedout(boolean forceReset = false) {
        long siTimeout = 780000  //Increased to 13 minutes from 10 min (600000) to handle extremly long HX setup time
        boolean toReturn = false
        long dateNow = new Date().time
        if (forceReset || null == m_lastConnectTime || (dateNow - m_lastConnectTime.time).longValue() > siTimeout) {
            String msg = "--------VSphere service instance timed out."
            if(null == m_lastConnectTime) {
                msg += " lastConnectTime was null--------"
            } else {
                msg += " ${dateNow - m_lastConnectTime.time} milliseconds--------"
            }
            m_aasdk.Log.Trace(msg)
            if(null != m_serviceInstance) {
                m_serviceInstance.finalize()
            }
            m_serviceInstance = null
            m_lastConnectTime = null
            resetVSphereCaches()
            toReturn = true
        }
        return toReturn
    }

    public synchronized ServiceInstance getServiceInstance() {
        if(!isServiceInstanceAlive()) {
            m_aasdk.Log.Debug("isServiceInstanceAlive returned false")
            m_lastConnectTime = new Date()
            m_serviceInstance = null
            resetVSphereCaches()
            int retries = 0

            while(null == m_serviceInstance && retries < 15) {
                try {
                    if(retries > 0) {
                        m_aasdk.Log.Debug("Sleeping 6 seconds before next retry")
                        Thread.sleep(6000)
                    }
                    m_aasdk.Log.Debug("Creating new ServiceInstance, vcUrl:  ${m_vcUrl}")
                    m_serviceInstance = new ServiceInstance(m_vcUrl, m_vcUsername, m_vcPassword, true, 3600000, 3600000)
                    retries++
                } catch(ConnectException ex) {
                    m_aasdk.Log.Warn("ConnectException in getServiceInstance(): ${ex}")
                    m_aasdk.Log.Warn("Retry: ${retries}")
                    retries++
                } catch(RemoteException ex) {
                    m_aasdk.Log.Warn("RemoteException in getServiceInstance(): ${ex}")
                    m_aasdk.Log.Warn("Retry: ${retries}")
                    retries++
                } catch(NullPointerException ex) {
                    m_aasdk.Log.Warn("NullPointerException in getServiceInstance(): ${ex}")
                    m_aasdk.Log.Warn("Retry: ${retries}")
                    retries++
                } catch(Exception ex) {
                    m_aasdk.Log.Warn("Exception in getServiceInstance(): ${ex}")
                    m_aasdk.Log.Warn("Retry: ${retries}")
                    retries++
                }
            }

            if(null != m_serviceInstance) {
                m_aasdk.Log.Debug("m_serviceInstance is not null")
                ServiceContent serviceContent = m_serviceInstance.getServiceContent()

                // print out the product name, server type, and product version
                m_aasdk.Log.Debug(serviceContent.getAbout().getFullName())
                m_aasdk.Log.Debug("Server type is " + serviceContent.getAbout().getApiType())
                m_aasdk.Log.Debug("API version is " + serviceContent.getAbout().getVersion())
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "VCenterBase: Could not connect to VSphere")
            }
        }
        return m_serviceInstance
    }

    protected removeCdaVirtualMachineFromCache(String vmName) {
        m_cdaVirtualMachineMap.keySet().removeIf { key ->
            if (key.contains(vmName)) {
                m_aasdk.Log.Trace("Removing ${vmName} from m_cdaVirtualMachineMap for key: ${key}")
                true
            } else {
                false
            }
        }
    }

    /**
     * Get a {@link CDAVirtualMachine} by it's moRefId
     * @param  moRefId The {@link com.vmware.vim25.ManagedObjectReference} to search for
     * @return object if the VM was found<br>
     *         <code>null</code> if the VM was not found<br>
     */
    protected CDAVirtualMachine getCDAVirtualMachineByMoRefId(String moRefId) {
        if(StringUtils.isEmpty(moRefId)) {
            return null
        }
        ManagedObjectReference theMor = new ManagedObjectReference()
        theMor.setType("VirtualMachine")
        theMor.setVal(moRefId)

        VirtualMachine tmp = (VirtualMachine) MorUtil.createExactManagedEntity(getServiceInstance().getServerConnection(), theMor)
        CDAVirtualMachine actualObject
        try {
            tmp.getName()
            actualObject = new CDAVirtualMachine(tmp.getServerConnection(), tmp.getMOR())
            m_aasdk.Log.Trace("getCDAVirtualMachineByMoRefId(${moRefId}) was found! ${actualObject.getName()}")
        } catch (Exception ignored) {
            m_aasdk.Log.Trace("getCDAVirtualMachineByMoRefId(${moRefId}) not found. VCenter=${m_vcUrl}")
            actualObject = null
        }

        return actualObject
    }

    @WithReadLock
    protected CDAVirtualMachine getCDAVirtualMachine(Folder theFolder, String vmName) {
        String cachedName = theFolder.getName() + "-" + vmName

        CDAVirtualMachine actualObject = m_cdaVirtualMachineMap.computeIfAbsent(cachedName, { key ->
            VirtualMachine tmp = (VirtualMachine) new InventoryNavigator(theFolder).searchManagedEntity("VirtualMachine", vmName)
            if (tmp != null) {
                def newVm = new CDAVirtualMachine(tmp.getServerConnection(), tmp.getMOR())
                m_aasdk.Log.Trace("Populating m_cdaVirtualMachineMap for: ${cachedName}")
                return newVm
            }
            // Return null if no VM is found.
            // Null cannot be inserted in concurrent hashmaps, so don't have to worry about that
            return null
        })
        // Atomically increment the cache hit counter.
        if (actualObject != null) {
            cacheHits.merge('CDAVirtualMachine', 1, { oldVal, one -> oldVal + one })
        }
        return actualObject
    }

    String getVmManagedObjectReference(String folderName, String vmName, boolean limitToRequestedFolder = true) {
        String toRet = null
        CDAVirtualMachine theMach = findVm(folderName, vmName, limitToRequestedFolder)
        if(null != theMach) {
            toRet = theMach.getMOR().val.toString()
        }
        return toRet
    }

    String getFolderManagedObjectReference(String folderName) {
        Folder theFold = getFolderFromStringCheckingCache(folderName)
        return VSphereBase.getManagedObjectReferenceFromFolder(theFold)
    }

    @WithReadLock
    public ComputeResource getComputeResource(String crName) {
        m_aasdk.Log.Debug("starting getComputeResource()")
        final int maxAttempts = 3
        final int sleepMillis = Constants.secondsToMilliseonds(30)
        int attempt = 0

        while (attempt < maxAttempts) {
            // Try to get a cached ComputeResource
            ComputeResource cr = m_computeResourceMap.get(crName)
            if (cr != null && isServiceInstanceAlive()) {
                m_aasdk.Log.Debug("${crName} key was found in the m_computeResourceMap and service instance was alive.")
                // Update cache hit counter atomically.
                cacheHits.merge("ComputeResource", 1, { oldVal, one -> oldVal + one })
                return cr
            }

            m_aasdk.Log.Debug("${crName} was not found in the m_computeResourceMap or service instance was not alive.  Either way, we'll try to fix it.")
            Folder siRf = getSiRootFolder()
            if (siRf != null) {
                ComputeResource actualObject = (ComputeResource) new InventoryNavigator(siRf).searchManagedEntity("ComputeResource", crName)
                if (actualObject != null) {
                    m_aasdk.Log.Trace("Populating m_computeResourceMap for: ${crName}.")
                    m_computeResourceMap.put(crName, actualObject)
                    cacheHits.merge("ComputeResource", 1, { oldVal, one -> oldVal + one })
                    return actualObject
                } else {
                    m_aasdk.Log.Trace("Unable to get ComputeResource for ${crName}. Sleeping ${sleepMillis} ms before trying again. Attempt: ${attempt + 1}")
                    Thread.sleep(sleepMillis)
                }
            } else {
                m_aasdk.Log.Debug("getSiRootFolder() returned null")
            }
            attempt++
        }

        // Final update to cache hit counter (even if the resource is still not found)
        cacheHits.merge("ComputeResource", 1, { oldVal, one -> oldVal + one })
        return m_computeResourceMap.get(crName)
    }

    @WithReadLock
    public Datacenter getDatacenter(String dcName) {
        try {
            Datacenter actualObject = m_datacenterMap.computeIfAbsent(dcName, { key ->
                Datacenter found = (Datacenter) new InventoryNavigator(getSiRootFolder()).searchManagedEntity("Datacenter", key)
                if (found != null) {
                    m_aasdk.Log.Trace("Populating m_datacenterMap for: ${dcName}")
                }
                return found
            })

            cacheHits.merge("Datacenter", 1, { oldVal, one -> oldVal + one })
            return actualObject
        } catch (Exception ex) {
            m_aasdk.Log.Trace("getDatacenter(${dcName}) threw Exception", ex)
            return null
        }
    }

    @WithReadLock
    public Datastore getDatastore(String dsName, String datacenterName = null) {
        try {
            if(datacenterName == null) {
                datacenterName = m_dcName
            }
            String cachedName = "${datacenterName}-${dsName}"
            Datastore actualObject = m_datastoreMap.computeIfAbsent(cachedName, {key ->
                Datacenter theDC = getDatacenter(datacenterName)
                if(theDC != null) {
                    Datastore found = (Datastore) new InventoryNavigator(theDC).searchManagedEntity("Datastore", dsName)
                    if(found != null) {
                        m_aasdk.Log.Trace("Populating m_datastoreMap for: ${cachedName}")
                        return found
                    }
                } else {
                    m_aasdk.Log.Trace("getDatastore(${dsName}) could not retrieve valid Datacenter: ${datacenterName}")
                }
                // If not found, return null. Note: computeIfAbsent will not record null.
                return null
            })

            cacheHits.merge("Datastore", 1, { oldVal, one -> oldVal + one })
            return actualObject
        } catch(Exception ex) {
            m_aasdk.Log.Trace("getDatastore(${dsName}) threw Exception", ex)
        }
        return null
    }

    protected synchronized void dumpFolderCache() {
        m_aasdk.Log.Info("Dumping m_folderMap")
        if(null != m_folderMap) {
            m_folderMap.keySet().each { oneKey ->
                m_aasdk.Log.Trace("m_folderMap[${oneKey}]: ${m_folderMap[oneKey]}")
            }
        }
    }

    /**
     * Find a VM in a specific ESX folder
     * @param rootFolder Folder to search
     * @param vm_name Name of the VM to search for
     * @return
     */
    public CDAVirtualMachine findVm(String rootFolder, String vm_name, boolean limitToRequestedFolder = false) {
        CDAVirtualMachine ret = null
        Folder rootFolderFold = null
        if(rootFolder != null) {
            m_aasdk.Log.Trace("VCenterBase.findVm(rootFolder=${rootFolder}, vm_name=${vm_name}, limitToRequestedFolder=${limitToRequestedFolder})")
            rootFolderFold = getFolderFromStringCheckingCache(rootFolder)
        }
        // If we couldn't find the folder, or we're *not* limited to a given folder, then find the 'root' folder of the Datacenter
        if(null == rootFolderFold && !limitToRequestedFolder) {
            Datacenter absoluteDC = getDatacenter(m_dcName)
            if(absoluteDC == null) {
                throw new Exception("findVm: No working Datacenter has been set! Need to call VCenterBase.setWorkingDatacenter before using this function")
            }
            rootFolderFold = absoluteDC.getVmFolder()
        }
        if(rootFolderFold != null) {
            int attempts = 1
            boolean weShouldRetry = true
            while(weShouldRetry && attempts <= 3) {
                try {
                    ret = getCDAVirtualMachine(rootFolderFold, vm_name)
                    /*
                    VirtualMachine tmp = (VirtualMachine) new InventoryNavigator(rootFolderFold).searchManagedEntity("VirtualMachine", vm_name)
                    if(null != tmp) {
                        ret = new CDAVirtualMachine(tmp.getServerConnection(), tmp.getMOR())
                    }
                    */
                    // It is perfectly valid for this to return 'null' if a VM does not exist.
                    weShouldRetry = false
                } catch(RemoteException ex) {
                    m_aasdk.Log.Warn("RemoteException caught in findVm(): ${ex}")
                    Thread.sleep(3000)
                } catch(ConnectException ex) {
                    m_aasdk.Log.Warn("ConnectException caught in findVm(): ${ex}")
                    Thread.sleep(3000)
                } catch(Exception ex) {
                    m_aasdk.Log.Warn("Exception caught in findVm(): ${ex}")
                    Thread.sleep(3000)
                } finally {
                    attempts += 1
                }
            }
        } else {
            m_aasdk.Log.Warn("rootFolderFold is Null. Unable to find VM")
        }
        return ret
    }

    /**
     * Find a VM in a specific ESX folder
     * @param rootFolder Folder to search
     * @param vm_name Name of the VM to search for
     * @return
     */
    protected CDAVirtualMachine findVmFromFolder(Folder theFolder, String vm_name) {
        CDAVirtualMachine ret = null
        if(theFolder != null) {
            m_aasdk.Log.Trace("VCenterBase.findVmFromFolder(rootFolder=${theFolder.name}, vm_name=${vm_name})")
            //Folder rootFolderFold = getFolderFromStringCheckingCache(rootFolder)

            int attempts = 1
            boolean weShouldRetry = true
            while(weShouldRetry && attempts <= 3) {
                try {
                    ret = getCDAVirtualMachine(theFolder, vm_name)

                    //VirtualMachine tmp = (VirtualMachine) new InventoryNavigator(rootFolderFold).searchManagedEntity("VirtualMachine", vm_name)
                    //if(null != tmp) {
                    //    ret = new CDAVirtualMachine(tmp.getServerConnection(), tmp.getMOR())
                    //}

                    // It is perfectly valid for this to return 'null' if a VM does not exist.
                    weShouldRetry = false
                } catch(RemoteException ex) {
                    m_aasdk.Log.Warn("RemoteException caught in findVm(): ${ex}")
                    Thread.sleep(3000)
                } catch(ConnectException ex) {
                    m_aasdk.Log.Warn("ConnectException caught in findVm(): ${ex}")
                    Thread.sleep(3000)
                } finally {
                    attempts += 1
                }
            }
        } else {
            m_aasdk.Log.Error("theFolder is Null. Unable to find VM")
        }
        return ret
    }

    private Folder findFolderRecurse(Folder theEnt, String folderToFind) {
        Folder toRet = null
        ManagedEntity result = getManagedEntityByPath(getPathByManagedEntity(theEnt) + '/' + folderToFind)
        if(result == null || !(result instanceof Folder)){
            m_aasdk.Log.Trace("The ManagedEntity ${theEnt.name} was unable to provide a child Folder named ${folderToFind}.")
        } else {
            toRet = getFolderFromStringCheckingCache(theEnt.name + "/" + folderToFind, (Folder)result)
        }
        return toRet
    }

    protected Folder getSiRootFolder() {
        m_aasdk.Log.Debug("getSiRootFolder() - m_RootFolderName:  ${m_RootFolderName}")
        return getFolderFromStringCheckingCache(m_RootFolderName)
    }

    public Folder getFolderFromStringCheckingCache(String folderName, Folder weAlreadyHaveIt = null) {
        m_aasdk.Log.Debug("starting getFolderFromStringCheckingCache()")

        // If service instance is not available, return what's in the cache.
        if (getServiceInstance() == null) {
            m_aasdk.Log.Trace("getServiceInstance() returned null")
            return m_folderMap.get(folderName)
        }

        Folder folder = m_folderMap.get(folderName)
        if (folder == null) {
            // Compute the folder without holding any internal map lock.
            Folder computedFolder = null
            if (weAlreadyHaveIt != null) {
                m_aasdk.Log.Trace("Populating m_folderMap with a pre-discovered folder: ${folderName}")
                computedFolder = weAlreadyHaveIt
            } else {
                m_aasdk.Log.Debug("key: ${folderName} not found in m_folderMap")
                if (m_RootFolderName == folderName) {
                    m_aasdk.Log.Debug("m_RootFolderName is equal to folderName")
                    computedFolder = getServiceInstance().getRootFolder()
                } else {
                    m_aasdk.Log.Debug("m_RootFolderName not equal to folderName so calling getFolderByPath(${folderName})")
                    computedFolder = getFolderByPath(folderName)
                }
                if (computedFolder != null) {
                    m_aasdk.Log.Trace("Populating m_folderMap for: ${folderName}, actualFolder name: ${computedFolder.name}")
                } else {
                    m_aasdk.Log.Trace("actualFolder is null")
                }
            }
            // Attempt to put the computed folder in the map if it's non-null.
            if (computedFolder != null) {
                Folder previous = m_folderMap.putIfAbsent(folderName, computedFolder)
                folder = previous != null ? previous : computedFolder
            }
        }

        // Update cache hit counter.
        cacheHits.merge("Folder", 1, { oldVal, one -> oldVal + one })
        return folder
    }

    /**
     * Get a VMWare Folder object based on the folderName specified
     * @param folderName
     * @return
     */
    Folder getFolderByPath(String folderPath) {
        if(StringUtils.isEmpty(folderPath)) {
            m_aasdk.Log.Warn("Cannot search for folder: NULL or blank string")
            return null
        }
        ArrayList<String> tokenizedFolder = folderPath.tokenize('/')
        String folderName = tokenizedFolder[0]
        if(StringUtils.isEmpty(folderName)) {
            m_aasdk.Log.Warn("Cannot search for folder: NULL or blank string")
            return null
        }
        Folder theFolder = null
        //ArrayList<Folder> theFolders
        if(null != getServiceInstance()) {
            try {
                m_aasdk.Log.Debug("getServiceInstance() is not null, get folder ${folderName}")
                theFolder = (Folder) new InventoryNavigator(getSiRootFolder()).searchManagedEntity("Folder", folderName)
            } catch (ex) {
                m_aasdk.Log.Warn("getFolderByPath(): Exception was thrown. ${ex.getMessage()}")
                m_aasdk.Log.Warn(ex.printStackTrace())
                dumpFolderCache()
            } finally {
                if(null == theFolder) {
                    m_aasdk.Log.Trace("getFolderByPath(): theFolder was still null, so sleep a bit and try again.")
                    Thread.sleep(new Random().nextInt(1500))
                    theFolder = (Folder) new InventoryNavigator(getSiRootFolder()).searchManagedEntity("Folder", folderName)
                }
            }
        } else {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "getServiceInstance() returned null.")
            return null
        }
        if(null == theFolder) {
            m_aasdk.Log.Debug("Unable to find target folder: ${folderName}")
        }
        int currentDepth = 1
        while(currentDepth < tokenizedFolder.size() && null != theFolder) {
            theFolder = findFolderRecurse(theFolder, tokenizedFolder[currentDepth])
            if(null != theFolder) {
                m_aasdk.Log.Info("Found Folder = ${theFolder.name}")
            }
            currentDepth += 1
        }
        return theFolder
    }

    public Folder createFolderStructure(String fullPath) {
        m_aasdk.Log.Debug("Creating folder structure: ${fullPath}")
        Datacenter absoluteDC = getDatacenter(m_dcName)
        if(absoluteDC == null) {
            if(m_dcName == null) {
                throw new Exception("createFolderStructure: No working Datacenter has been set! Need to call VCenterBase.setWorkingDatacenter before using this function")
            }
            throw new Exception("createFolderStructure: Could not find DataCenter with name: ${m_dcName}")
        }
        String nextChildString = absoluteDC.getVmFolder().getName()

        ArrayList<String> fullSplit = fullPath.tokenize("/")
        while(fullSplit.size() > 0) {
            Folder currentParentFolder = getFolderFromStringCheckingCache(nextChildString)
            nextChildString = fullSplit.remove(0)

            if(getFolderFromStringCheckingCache(nextChildString) == null) {
                m_aasdk.Log.Debug("Creating ${nextChildString} as child of ${currentParentFolder.getName()}")
                Folder newFolder = createChildFolder(currentParentFolder, nextChildString)
                if(null != newFolder) {
                    getFolderFromStringCheckingCache(currentParentFolder.getName() + "/" + nextChildString, newFolder)
                }
            } else {
                m_aasdk.Log.Debug("${currentParentFolder.getName()} already has child ${nextChildString}")
            }
        }
        // This ensures the newly created fullPath is in the cache.
        return getFolderFromStringCheckingCache(fullPath)
    }

    private Folder createChildFolder(Folder parent, String childName) {
        Folder created = null
        if(parent != null) {
            try {
                created = parent.createFolder(childName)
            } catch (DuplicateName ex) {
                m_aasdk.Log.Trace("createChildFolder.DuplicateName: ${ex}")
            } catch (Exception e) {
                m_aasdk.Log.Trace(e.toString())
            }
        }
        return created
    }

    @WithReadLock
    public HostSystem getHostSystem(String hostName) {
        HostSystem host = m_hostSystemMap.computeIfAbsent(hostName, { key ->
            HostSystem found = (HostSystem) new InventoryNavigator(getSiRootFolder()).searchManagedEntity("HostSystem", hostName)
            if (found != null) {
                m_aasdk.Log.Trace("Populating m_hostSystemMap for: ${hostName}")
            }
            return found
        })

        cacheHits.merge("HostSystem", 1, { oldVal, one -> oldVal + one })
        return host
    }

    @WithReadLock
    protected Network getNetwork(String netName) {
        Network network = m_networkMap.computeIfAbsent(netName, { key ->
            Network found = (Network) new InventoryNavigator(getSiRootFolder()).searchManagedEntity("Network", netName)
            if (found != null) {
                m_aasdk.Log.Trace("Populating m_networkMap for: ${netName}")
            }
            return found
        })

        cacheHits.merge("Network", 1, { oldVal, one -> oldVal + one })
        return network
    }

    @WithReadLock
    public ResourcePool getResourcePool(String crName) {
        ResourcePool pool = m_resourcePoolMap.computeIfAbsent(crName, { key ->
            ComputeResource cr = getComputeResource(crName)
            ResourcePool actualObject = cr != null ? cr.getResourcePool() : null
            if (actualObject != null) {
                m_aasdk.Log.Trace("Populating m_resourcePoolMap for: ${crName}")
            }
            return actualObject
        })

        cacheHits.merge("ResourcePool", 1, { oldVal, one -> oldVal + one })
        return pool
    }

    private static boolean isHostViable(HostSystem oneHost) {
        boolean toRet = false
        if(null != oneHost) {
            m_aasdk.Log.Trace("Checking viability of ${oneHost.getName()}")
            HostRuntimeInfo hri = oneHost.getRuntime()
            if(null != hri) {
                HostSystemConnectionState connState = hri.getConnectionState()
                HostSystemPowerState powerState = hri.getPowerState()
                if(null != connState && null != powerState) {
                    toRet = HostSystemConnectionState.connected == connState
                    toRet &= HostSystemPowerState.poweredOn == powerState
                    if(toRet) {
                        m_aasdk.Log.Trace("Host is viable: ${oneHost.getName()}")
                    }
                } else {
                    m_aasdk.Log.Trace("HostSystemConnectionState or HostSystemPowerState was null")
                }
            } else {
                m_aasdk.Log.Trace("HostRuntimeInfo was null")
            }
        } else {
            m_aasdk.Log.Trace("HostSystem was null")
        }

        return toRet
    }

    /*
    //@WithWriteLock
    protected static synchronized addToCache(String objectType, String name, Object actualObject) {
        m_aasdk.Log.Trace("Populating ${objectType} cache with ${name}")
        if(objectType == "ComputeResource") {
            m_computeResourceMap[name] = (ComputeResource)actualObject
        } else if(objectType == "Datacenter") {
            m_datacenterMap[name] = (Datacenter)actualObject
        } else if(objectType == "Datastore") {
            m_datastoreMap[name] = (Datastore)actualObject
        } else if(objectType == "Folder") {
            m_folderMap[name] = (Folder)actualObject
        } else if(objectType == "HostSystem") {
            m_hostSystemMap[name] = (HostSystem)actualObject
        } else if(objectType == "Network") {
            m_networkMap[name] = (Network)actualObject
        } else if(objectType == "ResourcePool") {
            m_resourcePoolMap[name] = (ResourcePool)actualObject
        } else if(objectType == "CDAVirtualMachine") {
            m_cdaVirtualMachineMap[name] = (CDAVirtualMachine)actualObject
        }
    }
    */
    public ArrayList<String> getViableEsxHosts(int hostsToCheck, int clusterId=0) {
        ArrayList<String> viableHosts = new ArrayList<String>()
        String esxHostOrCluster = m_aasdk.Config.getClusterName(clusterId)
        m_aasdk.Log.Debug("Host was: ${esxHostOrCluster}")
        //if(m_aasdk.Config.useCluster()) {
        m_aasdk.Log.Debug("It's a cluster, so ask the Cluter for its hosts")
        ComputeResource theCr = getComputeResource(esxHostOrCluster)
        if(null != theCr) {
            ArrayList<HostSystem> theHosts = theCr.getHosts()
            if(null != theHosts && theHosts.size() > 0) {
                // We don't need everything, just three hosts will work fine.
                for(int i = 0; i < theHosts.size() && i < hostsToCheck; i++) {
                    if(isHostViable(theHosts[i])) {
                        m_aasdk.Log.Trace("viable host ${i}:  ${theHosts[i].getName()}")
                        viableHosts.add(theHosts[i].getName())
                    }
                }
            } else {
                m_aasdk.Log.Debug("no hosts were returned from getHosts() for ${esxHostOrCluster}")
            }
        } else {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "Cannot find ESX host in Cluster", esxHostOrCluster)
        }
        //} else {
        //    if(isHostViable(getHostSystem(esxHostOrCluster))) {
        //        viableHosts.add(esxHostOrCluster)
        //    }
        //}

        return viableHosts
    }

    SshJ getSshJToEsxHost(int hostsToCheck = 3) {
        m_aasdk.Log.Trace("starting getSshJToEsxHost()")
        ArrayList<String> viableHosts = getViableEsxHosts(hostsToCheck)
        // TODO: Maybe? get the user/pass from the JSON.
        Credential sshCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ESXHOST)
        String username = sshCreds.username
        String password = sshCreds.password
        SshJ mySsh = null
        boolean canConnect = false
        for(int i = 0; i < viableHosts.size() && !canConnect; i++) {
            m_aasdk.Log.Trace("Creating new SshJ with host: ${viableHosts[i]}")
            mySsh = new SshJ(viableHosts[i], username, password, m_aasdk)
            if(null != mySsh) {
                canConnect = mySsh.tryConnect()
                mySsh.overwriteExisting = true
            }
        }
        return mySsh
    }

    public boolean deleteSingleVM(CDAVirtualMachine theVM) {
        boolean toReturn = false
        if(null == theVM) {
            m_aasdk.Log.Error("deleteSingleVM() object is null")
            return false
        }

        if(!(theVM instanceof CDAVirtualMachine)){
            m_aasdk.Log.Error("deleteSingleVM() object is not a CDAirtualMachine")
            return false
        }
        m_aasdk.Helper.fatalOnDenyName(theVM.getName())
        if(VSphereBase.isSingleVmPoweredOn(theVM) && !VSphereBase.powerOffSingleVmEx(theVM)) {
            m_aasdk.Log.Warn("deleteSingleVM() could not power off VM ${theVM.name}")
        }
        m_aasdk.Helper.fatalOnDenyName(theVM.getName())
        try {
            if(!VSphereBase.vmCanBeManaged(theVM)) {
                String name = theVM.name
                List datastores = theVM.datastores.collect {it.name}
                m_aasdk.Log.Warn("deleteSingleVM() could not manage VM ${name}. Unregistering then will clean orphans.")
                theVM.unregisterVM()
                m_aasdk.Log.Warn("deleteSingleVM() could not manage VM ${name}. Unregistered.")
                datastores.each {ds ->
                    removeDirectoryFromDatastore(name, ds)
                }
                m_aasdk.Log.Info("deleteSingleVM() could not manage VM ${name}. Unregistered orphans cleaned.")
                toReturn = true
            } else {
                m_aasdk.Log.Info("deleteSingleVM() Deleting VM ${theVM.name}")
                Task task = theVM.destroy_Task()
                if(Task.SUCCESS == task.waitForTask()) {
                    toReturn = true
                } else {
                    m_aasdk.Log.Error("deleteSingleVM() could not delete VM ${theVM.name}")
                }
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("Exception from deleteSingleVM()", ex)
        } finally {
            removeCdaVirtualMachineFromCache(theVM.name)
        }

        return toReturn
    }

    boolean removeDirectoryFromDatastore(String directoryPath, String providedDatastoreName) {
        boolean toReturn = true
        m_aasdk.Log.Debug("removeDirectoryFromDatastore(): ${directoryPath}")
        if(null == directoryPath || "" == directoryPath) {
            m_aasdk.Log.Warn("Directory path to remove was null or blank. Bailing out before we do something stupid.")
            return false
        }

        try {
            String datastoreName = providedDatastoreName ?: m_aasdk.Config.getDatastoreName()
            if(m_vcUrl.toString().contains("beacdavc")) {
                m_aasdk.Log.Debug("removeDirectoryFromDatastore() using SshJ directly")
                SshJ mySsh = getSshJToEsxHost()
                if(null == mySsh) {
                    mySsh = getSshJToEsxHost(8)
                }
                if(null == mySsh) {
                    m_aasdk.Log.Error("removeDirectoryFromDatastore: Could not get valid SSH connection to an ESX host")
                    return false
                }
                String remoteDestinationDir = "/vmfs/volumes/${datastoreName}/${directoryPath}"

                m_aasdk.Log.Info("Attempting to remove directory: ${remoteDestinationDir}")
                if(Constants.RESULT_TYPE.SUCCESS == mySsh.execute("rm -rf ${remoteDestinationDir}").ResultType) {
                    m_aasdk.Log.Debug("Successfully removed directory: ${remoteDestinationDir}")
                } else {
                    m_aasdk.Log.Warn("Unable to remove directory: ${remoteDestinationDir}")
                    toReturn = false
                }
                if(null != mySsh) {
                    mySsh.finalize()
                }
            } else {
                m_aasdk.Log.Debug("removeDirectoryFromDatastore() using vSphere API")
                String remoteFilePath = "[${datastoreName}] ${directoryPath}"
                FileManager fm = getServiceInstance().getFileManager()
                if(null == fm) {
                    m_aasdk.Log.Error("removeDirectoryFromDatastore(): fm is null")
                    return false
                }
                Datacenter dc = getDatacenter(m_dcName)
                if(dc == null) {
                    if(m_dcName == null) {
                        m_aasdk.Log.Error("removeDirectoryFromDatastore(): No working Datacenter has been set! Need to call VCenterBase.setWorkingDatacenter before using this function")
                    } else{
                        m_aasdk.Log.Error("removeDirectoryFromDatastore: Could not find DataCenter with name: ${m_dcName}")
                    }
                    return false
                }
                Task deletionTask = fm.deleteDatastoreFile_Task(remoteFilePath, dc)
                if(null == deletionTask) {
                    m_aasdk.Log.Error("removeDirectoryFromDatastore(): deletionTask is null")
                    return false
                }
                toReturn &= deletionTask.waitForTask() == Task.SUCCESS
            }
            return toReturn
        } catch(Exception ex) {
            m_aasdk.Log.Error("removeDirectoryFromDatastore(): Caught exception ${ex.message}")
            m_aasdk.Log.Error(ex)
            return false
        }
    }

    public String getUrl(){
        return m_vcUrl
    }

    public String getInstanceUuid() {
        return getServiceInstance().getAboutInfo().getInstanceUuid()
    }

    public String getSslThumbprint() throws Exception {
        // Extract hostname and port from the vCenter URL
        String host = new URL(getUrl()).getHost()
        int port = 443 // Default HTTPS port for vCenter

        // Disable SSL certificate validation
        TrustManager[] trustAllCerts = [
                new X509TrustManager() {
                    @Override
                    X509Certificate[] getAcceptedIssuers() {
                        return null
                    }

                    @Override
                    void checkClientTrusted(X509Certificate[] certs, String authType) {}

                    @Override
                    void checkServerTrusted(X509Certificate[] certs, String authType) {}
                }
        ] as TrustManager[] // Cast to TrustManager[]

        SSLContext sc = SSLContext.getInstance("TLS")
        sc.init(null, trustAllCerts, new java.security.SecureRandom())
        SSLSocketFactory sslSocketFactory = sc.getSocketFactory()

        // Create SSL connection to the vCenter
        SSLSocket sslSocket = (SSLSocket) sslSocketFactory.createSocket(host, port)
        sslSocket.startHandshake()

        // Get the server certificates
        Certificate[] certs = sslSocket.getSession().getPeerCertificates()
        if (certs == null || certs.length == 0) {
            throw new Exception("No certificates found from the vCenter server.")
        }

        // Compute the thumbprint of the first certificate
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1")
        byte[] certEncoded = certs[0].getEncoded()
        byte[] thumbprint = sha1.digest(certEncoded)

        // Convert the thumbprint to a hex string
        StringBuilder hexThumbprint = new StringBuilder()
        for (byte b : thumbprint) {
            hexThumbprint.append(String.format("%02X:", b))
        }

        // Remove trailing colon and return the result
        return hexThumbprint.toString().replaceAll(":\$", "")
    }

    public synchronized ServiceLocator GetServiceLocator() {
        if(m_serviceLocator != null) {
            return m_serviceLocator
        }
        ServiceLocator serviceLocator = new ServiceLocator()
        serviceLocator.setUrl(getUrl())
        ServiceLocatorNamePassword credentials = new ServiceLocatorNamePassword()
        credentials.setUsername(m_vcUsername)
        credentials.setPassword(m_vcPassword)
        serviceLocator.setCredential(credentials)
        serviceLocator.setInstanceUuid(getInstanceUuid())

        String sslThumbprint = getSslThumbprint()
        serviceLocator.setSslThumbprint(sslThumbprint)

        return serviceLocator
    }

    VirtualDeviceBackingInfo getNetworkBackingInfo(String vlanNetworkName) {
        Network vlanNetwork = getNetwork(vlanNetworkName)

        if(vlanNetwork == null) {
            throw new Exception("Could not find a network with the name \"${vlanNetworkName}\"")
        }

        if(vlanNetwork instanceof DistributedVirtualPortgroup) {
            //logic for distributed port groups is different from normal network port groups
            DistributedVirtualSwitchPortConnection dvPortConnection = new DistributedVirtualSwitchPortConnection()

            Folder rootFolder = getServiceInstance().getRootFolder()
            DistributedVirtualPortgroup dvPortgroup = (DistributedVirtualPortgroup) new InventoryNavigator(rootFolder)
                    .searchManagedEntity("DistributedVirtualPortgroup", vlanNetworkName)

            if (dvPortgroup != null) {
                // Get the UUID of the Distributed Virtual Switch (VDS) associated with this portgroup
                ManagedObjectReference dvsMor = dvPortgroup.getConfig().getDistributedVirtualSwitch()
                DistributedVirtualSwitch dvs = (DistributedVirtualSwitch) MorUtil.createExactManagedEntity(getServiceInstance().getServerConnection(), dvsMor)

                String switchUuid = dvs.getUuid()
                String portgroupKey = dvPortgroup.getKey()

                // Now configure the DistributedVirtualSwitchPortConnection
                dvPortConnection.setSwitchUuid(switchUuid)
                dvPortConnection.setPortgroupKey(portgroupKey)
            }

            VirtualEthernetCardDistributedVirtualPortBackingInfo backingDevice = new VirtualEthernetCardDistributedVirtualPortBackingInfo()
            backingDevice.setPort(dvPortConnection)
            return backingDevice
        } else {
            VirtualEthernetCardNetworkBackingInfo backingDevice = new VirtualEthernetCardNetworkBackingInfo()
            backingDevice.network = vlanNetwork.getMOR()
            backingDevice.deviceName = vlanNetworkName
            return backingDevice
        }
    }

    public int getNumberOfMachinesOnNetwork(String vlanName) throws Exception {
        ServiceInstance si = getServiceInstance()
        Folder root = si.getRootFolder()
        InventoryNavigator nav = new InventoryNavigator(root)

        ManagedEntity[] nets  = nav.searchManagedEntities("Network")
        if (nets == null || nets.size() == 0) {
            m_aasdk.Log.Error("getNumberOfMachinesOnNetwork: No Networks found?")
        }

        for (ManagedEntity managedEntity : nets) {
            if (managedEntity == null) continue

            String name = managedEntity.getName()
            if (name == null || !name.matches(vlanName)) continue

            if (managedEntity instanceof com.vmware.vim25.mo.Network) {
                com.vmware.vim25.mo.Network network = (com.vmware.vim25.mo.Network) managedEntity
                VirtualMachine[] vms = network.getVms()
                int count = vms.size()
                m_aasdk.Log.Trace("Found ${count} machines on network: ${vlanName}")
                return count
            }
        }
        return 0
    }
}
