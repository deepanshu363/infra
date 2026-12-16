package com.mcafee.mis.aasdk.os.provision

import com.google.api.gax.rpc.NotFoundException
import com.google.cloud.compute.v1.Instance
import com.google.cloud.compute.v1.InstancesClient
import com.google.cloud.compute.v1.NetworkInterface

import com.google.cloud.compute.v1.Snapshot
import com.google.cloud.compute.v1.SnapshotsClient;
import com.google.cloud.compute.v1.ListSnapshotsRequest;
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.GcpRestHelper
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.NetworkAdapter
import com.mcafee.mis.aasdk.os.provision.gcp.GCPBase


/**
 * Provision implementation for Google Cloud Platform
 */
class GCP extends GCPBase implements Provision {

    private String m_vmName = null
    private static GcpRestHelper m_gcpRest = null
    private Map m_parameters = [:]

    GCP(Core aasdk, MachineInfo machineInfo) {
        super(aasdk, machineInfo)
    }

    static enum VMPowerState {
        STAGING("STAGING", "VM is starting up"),
        RUNNING("RUNNING", "VM is running"),
        STOPPING("STOPPING", "VM is shutting down"),
        TERMINATED("TERMINATED", "VM is powered off"),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ vmPowerState ->
                map.put(vmPowerState.id, vmPowerState)
            }
        }

        private VMPowerState(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }
    }

    int checkIfVMExists() {
        int success = 1
        try {
            // Use the shared method to get the InstancesClient
            InstancesClient client = getInstancesClient()

            // Use the synchronous get() method to look up the instance
            // This requires project, zone, and the specific instance name
            Instance instance = client.get(projectId, zone, instanceName)

            if(instance != null) {
                m_aasdk.Log.Warn("checkIfVMExists(): Target VM exists - Name: ${instanceName}")
            }
        } catch(NotFoundException e) {
            // This is the expected exception if the VM does not exist
            m_aasdk.Log.Info("checkIfVMExists(): VM '${instanceName}' not found.")
            success = 0
        } catch(Exception e) {
            m_aasdk.Log.Error("checkIfVMExists(): An error occurred during VM lookup: ${e.message}")
            success = 0
        }
        return success
    }

    boolean isGuestAgentRunning(){
        m_aasdk.Log.Trace("isGuestAgentRunning() - checking if guest agent is running")
        if(isPoweredOn()) {
            def ret = m_gcpRest.executeRest("instances","getSerialPortOutput",m_parameters)
            if(ret != null) {
                String contents = ret["contents"]
                if(contents != null && contents.size() > 0) {
                    if(contents.contains("GCEGuestAgent: GCE Agent Started")) {
                        return true
                    }
                }
            }
        }
        return false
    }
    //Finished running startup scripts

    @Override
    boolean reboot() {
        m_aasdk.Log.Trace("--- GCP->reboot()---")
        return rebootInstance()
    }

    @Override
    boolean resetHard() {
        // gcp vm's do not like being reset and do not come back up.  to get it back online it appears to need a stop / start command followed by the reset.
        int attempts = 0
        int retries = 3

        boolean wasSuccessful = false
        m_aasdk.Log.Info("We are going to reset VM: ${m_vmName}")
        while(!wasSuccessful && attempts < retries) {
            try {
                def ret = m_gcpRest.executeRest("instances","reset",m_parameters)
                if (ret == null) {
                    m_aasdk.Log.Error("Could not reset VM '${m_vmName}'")
                }
                // may need a shutdown followed by a power on here
                wasSuccessful = true
            } catch(Exception e) {
                m_aasdk.Log.Warn("Exception resetting guest (${e}). Sleeping 10 seconds then trying again for the ${attempts} time...")
                Thread.sleep(Constants.secondsToMilliseonds(10))
            } finally {
                attempts ++
            }
        }

        if(!wasSuccessful) {
            m_aasdk.Log.Error("We were never able to reset the vm...")
        }
        return wasSuccessful
    }

    @Override
    boolean shutdown() {
        return _shutdown(true)
    }

    @Override
    boolean shutdownAsync() {
        return _shutdown(false)
    }

    boolean _shutdown(boolean waitForShutdown = true) {
        int maxTimeout = Constants.secondsToMilliseonds(120)
        int sleepIntervalMS = Constants.secondsToMilliseonds(5)
        int elapsedMS = 0

        m_aasdk.Log.Info("Shutdown '${m_vmName}'...")
        if (isPoweredOn()) {
            try {
                def ret = m_gcpRest.executeRest("instances","stop",m_parameters)
                if(waitForShutdown) {
                    ret = getInstance()
                    while(ret != null && ret["status"] != VMPowerState.TERMINATED.getId() && elapsedMS <= maxTimeout) {
                        Thread.sleep(sleepIntervalMS)
                        elapsedMS += sleepIntervalMS
                        ret = getInstance()
                    }

                    if(elapsedMS > maxTimeout) {
                        m_aasdk.Log.Error("VM '${m_vmName}' did not indicate powered off in ${maxTimeout} ms")
                        return false
                    }
                } else {
                    m_aasdk.Log.Info("Shutdown Async. Returning...")
                    return true
                }
            } catch (Exception e) {
                m_aasdk.Log.Error("VM '${m_vmName}' exception: " + e.getMessage())
                return false
            }
        } else {
            m_aasdk.Log.Warn("VM '${m_vmName}' is already powered off...")
            return true
        }
        return true
    }


    @Override
    boolean powerOn(boolean checkPowerstateFirst = true, boolean resetIfNotReady = true) {
        return startVm()
    }

    @Override
    boolean powerOnAsync(boolean checkPowerstateFirst = true, boolean waitforRunning = false) {
        return _powerOnSingleVm(checkPowerstateFirst, waitforRunning)
    }

    boolean _powerOnSingleVm(boolean checkPowerstateFirst = true, boolean waitForRunning = true) {

        try {
            if(checkPowerstateFirst) {
                if(isPoweredOn()) {
                    m_aasdk.Log.Info("VM '${m_vmName}' already powered on.")
                    return true
                } else {
                    m_aasdk.Log.Info("VM '${m_vmName}' is not powered on.")
                }
            } else {
                m_aasdk.Log.Trace("We skipped checking the powerstate")
            }

            def ret = m_gcpRest.executeRest("instances","start",m_parameters)

            if(waitForRunning) {
                int maxTimeout = Constants.secondsToMilliseonds(180)
                int sleepIntervalMS = Constants.secondsToMilliseonds(5)
                int elapsedMS = 0
                ret = getInstance()
                while(ret != null && !isGuestAgentRunning() && elapsedMS <= maxTimeout) {
                    m_aasdk.Log.Trace("${m_vmName} is still not powered on so we will sleep and check again")
                    Thread.sleep(sleepIntervalMS)
                    elapsedMS += sleepIntervalMS
                    ret = getInstance()

                }
                if(elapsedMS >= maxTimeout) {
                    m_aasdk.Log.Error("Could not power on VM '${m_vmName}'")
                    return false
                }
            } else{
                m_aasdk.Log.Info("executed start command, but we are not waiting for it to be running")
            }
        } catch (Exception e) {
            m_aasdk.Log.Error("VM '${m_vmName}' Exception: " + e.getMessage())
            return false
        }

        m_aasdk.Log.Info("VM '${m_vmName}' is ready")
        return true
    }


    @Override
    boolean powerOff() {
        return stopVm()
    }

    @Override
    boolean provision() {
        Instance instance = lookupInstanceAllZones()
        if(instance != null) {
            String status = instance.getStatus()
            m_aasdk.Log.Error("Instance already exists: ${instanceName}. Current Status: ${status}. Bailing out of CreateInstance.")
            return false
        }
        return createInstance()
    }
    @Override
    boolean delete() {
        return deleteVm()
    }

    @Override
    boolean isValid() {
        return lookupInstance()
    }

//    Object getInstance(){
//        return m_gcpRest.executeRest("instances","get",m_parameters)
//    }

    Object getInstance(String vmName){
        m_parameters["filter"] = "name=${vmName.toLowerCase()}"
        def ret = m_gcpRest.executeRest("instances","list",m_parameters)
        // TODO - Look at refactoring so param removal is not necessary
        m_parameters.remove("filter")
        if(ret != null) {
            ret = ret["items"]
            if(ret != null && ret.size() == 1){
                ret = ret[0]
            } else{
                m_aasdk.Log.Error("getInstance() - we did not find a single instance of vm ${vmName}")
                ret = null
            }
        }
        return ret
    }

    @Override
    Boolean setEfiBoot() {
        m_aasdk.Log.Info("GCP->setEfiBoot(): applying shielded instance config on existing instance")
        return updateShieldedConfig()
    }

    @Override
    Boolean setDiskIOPs(Long iopsLimit) {
        m_aasdk.Log.Trace("method not implemented - GCP->setDiskIOPs()")
        return false
    }

    @Override
    String getEsxHostName() {
        return null
    }

    @Override
    String getIpAddress(long timeout) {
        String ip = null
        Instance instance = getInstance()

        if (instance != null &&
                instance.getNetworkInterfacesCount() > 0) {

            NetworkInterface nic =
                    instance.getNetworkInterfaces(0)

            ip = nic.getNetworkIP()
        }
        m_aasdk.Log.Info("ip: ${ip}")
        return ip
    }

    String getExternalIpAddress(long timeout) {

        String ip = null
        Instance instance = getInstance()

        if (instance != null &&
                instance.getNetworkInterfacesCount() > 0 &&
                instance.getNetworkInterfaces(0).getAccessConfigsCount() > 0) {

            ip = instance
                    .getNetworkInterfaces(0)
                    .getAccessConfigs(0)
                    .getNatIP()
        }

        return ip
    }

    @Override
    ArrayList<String> getIpAddresses() {
        ArrayList<String> ips = new ArrayList<String>()
        def ret = getInstance()
        if(ret != null) {
            def nics = ret["networkInterfaces"]
            if(nics != null){
                nics.each { nic ->
                    ips.add( nic["networkIP"].toString())
                }
            }
        }
        return ips
    }

    @Override
    ArrayList<NetworkAdapter>  getNetworkAdapters() {
        ArrayList<NetworkAdapter> networkAdapters = new ArrayList<>()
        Instance instance = lookupInstance()
        if(instance != null){
            List<NetworkInterface> nics = instance.getNetworkInterfacesList()
            for(int i = 0; i < nics.size(); i++){
                networkAdapters.add(new NetworkAdapter(nics[i], m_machineInfo.networks[0]))
            }
        }
        return networkAdapters
    }

    @Override
    String getName() {
        String name = null
        def ret = getInstance()
        if(ret != null) {
            name = ret["hostname"]
        }
        return name
    }

    @Override
    long startProgramInGuest(Map mapProgramSpec) {
        m_aasdk.Log.Trace("method not implemented - GCP->startProgramInGuest()")
        return 0
    }

    @Override
    int getExitCode(long process, String userName, String password) {
        m_aasdk.Log.Trace("method not implemented - GCP->getExitCode()")
        return 0
    }

    @Override
    String getCloneTicket() {
        m_aasdk.Log.Trace("method not implemented - GCP->getCloneTicket()")
        return null
    }

    boolean createSnapshot(String snapshotName)
    {
        m_aasdk.Log.Info("Attempting to create snapshot '${snapshotName}' of VM '${m_machineInfo.getName()}'...")
        return createSnapshotForInstance(snapshotName)
    }

    boolean deleteSnapshot(String snapshotName) {
        return deleteSnapshotForInstance(snapshotName)
    }

    boolean revertToSnapshot(String snapName)
    {
        return revertSnapshotForInstanceEx(snapName)
    }


    public boolean checkIfSnapshotExists(String snapshotName) {
        return doesSnapshotExist(snapshotName)
    }

    public boolean deleteAllSnapshots() {
        try {
            m_aasdk.Log.Info("Attempting to delete all snapshots for instance: ${instanceName}")

            // 1. Get the list of snapshots associated with this instance (via labels)
            List<Snapshot> snapshots = getSnapshotsForInstance()

            if (snapshots == null || snapshots.isEmpty()) {
                m_aasdk.Log.Info("No snapshots found to delete.")
                return true
            }

            boolean allDeleted = true

            // 2. Iterate and call your existing string-based deletion logic
            snapshots.each { Snapshot snap ->
                m_aasdk.Log.Info("Processing deletion for: ${snap.getName()}")

                // Calling your existing method that takes a String
                if (!deleteSnapshotForInstance(snap.getName())) {
                    m_aasdk.Log.Error("Failed to delete individual snapshot: ${snap.getName()}")
                    allDeleted = false
                }
            }

            return allDeleted

        } catch (Exception e) {
            m_aasdk.Log.Error("Failed to delete all snapshots: ${e.getMessage()}")
            return false
        }
    }



}
