package com.mcafee.mis.aasdk.os.provision

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.NetworkAdapter
import com.mcafee.mis.aasdk.os.provision.aws.AWSBase
import software.amazon.awssdk.services.ec2.model.Instance
import software.amazon.awssdk.services.ec2.model.InstanceNetworkInterface
import software.amazon.awssdk.services.ec2.model.InstanceStateName
import software.amazon.awssdk.services.ec2.model.Snapshot
import software.amazon.awssdk.services.ec2.model.Volume

class AWS extends AWSBase implements Provision {
    AWS(Core aasdk, MachineInfo machineInfo, String region = "") {
        super(aasdk, machineInfo, region)
    }
    @Override
    int checkIfVMExists() {
        try{
            Instance instance = lookupInstance(m_machineInfo.getName(), m_aasdk.Config.getJobGuid())
            if(instance != null){
                return 1
            }
            return 0
        } catch(Exception ex) {
            m_aasdk.Log.Error("AWSBase::checkIfVMExists ${ex.message}")
            return -1
        }
    }

    @Override
    boolean reboot() {
        return rebootInstance()
    }

    @Override
    boolean resetHard() {
        return stopInstance(true)
    }

    @Override
    boolean shutdown() {
        return stopInstance(true)
    }

    @Override
    boolean shutdownAsync() {
        return stopInstanceAsync()
    }

    @Override
    boolean powerOn(boolean checkPowerstateFirst, boolean resetIfNotReady) {
        return startInstance(true)
    }

    @Override
    boolean powerOnAsync(boolean checkPowerstateFirst) {
        return startInstanceAsync()
    }

    @Override
    boolean powerOff() {
        return stopInstance(true)
    }

    @Override
    boolean provision() {
        return createEc2()
    }

    @Override
    boolean delete() {
        //terminate instance
        boolean res = terminateInstance()

        //delete all volumes associated with machine
        if(!deleteAllVolumes()){
            res = false
        }

        //delete all snapshots
        if(!deleteAllSnapshots()){
            res = false
        }

        //double check that we aren't leaving any orphans behind
        ArrayList<Volume> volumes = getVolumesForInstance(false)
        if(volumes != null && volumes.size() > 0){
            return false
        }

        ArrayList<Snapshot> snapshots = getSnapshotsForInstance()
        if(snapshots != null && snapshots.size() > 0){
            return false
        }
        return res
    }

    boolean deleteAllVolumes(){
        ArrayList<Volume> volumes = getVolumesForInstance(false)
        volumes.each{ volume ->
            if(!deleteVolume(volume.volumeId())){
                return false
            }
        }
        return true
    }

    @Override
    boolean isValid() {
        return (lookupInstance(getName(), m_aasdk.Config.getJobGuid()) != null)
    }

    @Override
    boolean isPoweredOn() {
        return checkInstanceState(InstanceStateName.RUNNING)
    }

    @Override
    Boolean setEfiBoot() {
        return null
    }

    @Override
    Boolean setDiskIOPs(Long iopsLimit) {
        return null
    }

    @Override
    String getEsxHostName() {
        return null
    }

    @Override
    String getIpAddress(long timeout) {
        Instance instance = lookupInstance(m_machineInfo.getName(),m_aasdk.Config.getJobGuid())
        if(instance != null){
            return instance.privateIpAddress()
        }
        return null
    }

    @Override
    ArrayList<NetworkAdapter> getNetworkAdapters() {
        ArrayList<NetworkAdapter> networkAdapters = null
        Instance instance = lookupInstance(m_machineInfo.getName(),m_aasdk.Config.getJobGuid())
        if(instance != null){
            List<InstanceNetworkInterface> nics = instance.networkInterfaces()
            networkAdapters = new ArrayList<NetworkAdapter>()
            for(int i = 0; i < nics.size(); i++){
                networkAdapters.add(new NetworkAdapter(nics[i]))
            }
        }
        return networkAdapters
    }

    @Override
    ArrayList<String> getIpAddresses() {
        return null
    }

    @Override
    String getName() {
        return m_machineInfo.getName()
    }

    @Override
    long startProgramInGuest(Map mapProgramSpec) {
        return 0
    }

    @Override
    int getExitCode(long process, String userName, String password) {
        return 0
    }

    String getAMI() {
        return this.m_machineInfo.getMorId() //Will return machine ami-Id
    }

    @Override
    String getCloneTicket() {
        return null
    }

    ///Snapshot function
    boolean createSnapshot(String snapshotName)
    {
        m_aasdk.Log.Info("Attempting to create snapshot '${snapshotName}' of VM '${this.name}'...")
        return createSnapshotForInstance(snapshotName)
    }

    public boolean checkIfSnapshotExists(String snapshotName) {
        ArrayList<Snapshot> snapshots = getSnapshotsForInstance(snapshotName)
        if(snapshots != null && !snapshots.isEmpty()){
            return true
        }
        return false
    }

    boolean revertToSnapshot(String snapName)
    {
        return revertSnapshotForInstance(snapName)
    }

    boolean deleteSnapshot(String snapshotName) {
        return deleteSnapshotForInstance(snapshotName)
    }

    boolean deleteAllSnapshots()
    {
        boolean success = true
        ArrayList<Snapshot> snapshots = getSnapshotsForInstance()
        snapshots.each { snapshot ->
            if(!deleteSnapshot(snapshot)){
                success = false
            }
        }
        return success
    }

    List<String> getAllSnapshotsNames() {
        ArrayList<String> res = new ArrayList<String>()
        ArrayList<Snapshot> snapshots = getSnapshotsForInstance()
        snapshots.each { snapshot ->
            String snapshotName = snapshot.tags().find { it.key() == 'Name' }?.value()
            res.add(snapshotName)
        }
        return res
    }

    List<Snapshot> getAllSnapshots() {
        return getSnapshotsForInstance()
    }
}
