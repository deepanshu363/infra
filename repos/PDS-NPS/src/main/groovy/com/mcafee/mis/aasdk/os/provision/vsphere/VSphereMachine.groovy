package com.mcafee.mis.aasdk.os.provision.vsphere

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.provision.vsphere.CDAVirtualMachine
import com.vmware.vim25.ManagedObjectReference
import com.vmware.vim25.VirtualMachineSnapshotInfo
import com.vmware.vim25.VirtualMachineSnapshotTree
import com.vmware.vim25.mo.Task
import com.vmware.vim25.mo.VirtualMachineSnapshot

import java.text.SimpleDateFormat

class VSphereMachine extends CDAVirtualMachine {
    private Core m_aasdk = null
    private MachineInfo m_machineInfo = null

    VSphereMachine(Core aasdk, MachineInfo machineInfo, CDAVirtualMachine vm )
    {
        super(vm.getServerConnection(), vm.getMOR())
        m_aasdk = aasdk
        m_machineInfo = machineInfo
    }

    // Verified
    boolean createSnapshot(String snapshotName, boolean memory = false)
    {
        boolean toReturn = false
        m_aasdk.Log.Info("Attempting to create snapshot '${snapshotName}' of VM '${this.name}'...")

        VirtualMachineSnapshot snap = getSnapshot(snapshotName)
        if (snap != null) {
            m_aasdk.Log.Warn("${this.name} already has snapshot '${snapshotName}'")
            return false
        }

        String timeStamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date())
        int attempts = 0
        Task task = null
        while(null == task && attempts <= 3) {
            try {
                m_aasdk.Log.Info("Creating snapshot ${snapshotName}...")
                task = this.createSnapshot_Task(snapshotName, timeStamp, memory, true)
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Exception in createSnapshot(): ${ex.getMessage()}")
                m_aasdk.Log.Trace("Sleeping 5 seconds and trying again...")
                Thread.sleep(Constants.secondsToMilliseonds(5))
            } finally {
                attempts++
            }
        }
        if(null != task) {
            m_aasdk.Log.Info("Waiting for snapshot task...")
            String result = task.waitForTask()
            if(result != Task.SUCCESS) {
                m_aasdk.Log.Error("Could not create snapshot '${snapshotName}' on VM '${this.name}' - result is: ${result}")
            } else {
                m_aasdk.Log.Info("Successfully created snapshot ${snapshotName} on VM ${this.name}")
                toReturn = true
            }
        }

        return toReturn
    }

    // Verified
    boolean revertToSnapshot(String snapName, boolean powerOnVmAfterRevert = true)
    {
        VirtualMachineSnapshot snap = getSnapshot(snapName)
        if (snap == null) {
            m_aasdk.Log.Error("${this.name} does not have snapshot '${snapName}'")
            return false
        }
        boolean toReturn = false
        int attempts = 0
        Task task = null
        while(null == task && attempts <= 3) {
            try {
                m_aasdk.Log.Info("Reverting to snapshot ${snapName}")
                task = snap.revertToSnapshot_Task(null)
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Exception in revertToSnapshot(): ${ex.getMessage()}")
                m_aasdk.Log.Trace("Sleeping 5 seconds and trying again...")
                Thread.sleep(Constants.secondsToMilliseonds(5))
            } finally {
                attempts++
            }
        }
        if(Task.SUCCESS != task.waitForTask()) {
            m_aasdk.Log.Error("Could not revert ${this.name} to snapshot '${snapName}'")
        } else {
            m_aasdk.Log.Info("${this.name} successfully reverted to snapshot '${snapName}'")
            toReturn = true
        }

        return toReturn
    }

    // Verfied
    boolean deleteSnapshot(String snapshotName, boolean deleteAllChildren = false) {
        VirtualMachineSnapshot snap = getSnapshot(snapshotName)
        return deleteSnapshot(snap, snapshotName, deleteAllChildren)
    }

    boolean deleteSnapshot(VirtualMachineSnapshot snap, String snapshotName, boolean deleteAllChildren = false) {
        if (snap == null) {
            m_aasdk.Log.Error("deleteSnapshot(): the snapshot provided was null. Skipping")
            return true
        }

        boolean toReturn = false
        int attempts = 0
        Task task = null
        while(null == task && attempts <= 3) {
            try {
                if(deleteAllChildren) {
                    m_aasdk.Log.Info("Deleting snapshot ${snapshotName} and all children")
                } else {
                    m_aasdk.Log.Info("Deleting snapshot ${snapshotName}")
                }
                task = snap.removeSnapshot_Task(deleteAllChildren)
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Exception in deleteSnapshot(): ${ex.getMessage()}")
                m_aasdk.Log.Trace("Sleeping 5 seconds and trying again...")
                Thread.sleep(Constants.secondsToMilliseonds(5))
            } finally {
                attempts++
            }
        }
        if(Task.SUCCESS != task.waitForTask()) {
            m_aasdk.Log.Error("Could not delete snapshot '${snapshotName}'")
        } else {
            m_aasdk.Log.Info("Successfully deleted snapshot '${snapshotName}'")
            toReturn = true
        }

        return toReturn
    }


    //removeAllSnapshots
    boolean deleteAllSnapshots()
    {
        listSnapshots()
        m_aasdk.Log.Info("Removing all snapshots from VM '${this.name}'...")

        Task task = this.removeAllSnapshots_Task()
        String result = task.waitForTask()
        if (result != Task.SUCCESS) {
            m_aasdk.Log.Error("Could not remove all snapshots on VM '${this.name}' - result is: " + result)
            return false
        }

        return true
    }


    boolean deleteSnapshotChildren(String snapshotName) {
        boolean overallStatus = true
        ArrayList<VirtualMachineSnapshotTree> snaps = getAllSnapshotChildren(snapshotName)
        if (null == snaps || (snaps instanceof ArrayList<VirtualMachineSnapshotTree> && snaps.size() == 0)) {
            m_aasdk.Log.Info("There are no child snapshots to remove for '${snapshotName}' on VM '${this.name}'...")
        } else {
            m_aasdk.Log.Info("Snapshot '${snapshotName} on VM '${this.name}' has the following children...")
            snaps.each{
                if (null != it) {
                    m_aasdk.Log.Info("Removing child snapshot(s) of '${this.name}' named '${it.getName()}'...")
                    VirtualMachineSnapshot actualSnap = (VirtualMachineSnapshot) new VirtualMachineSnapshot(this.getServerConnection(), it.getSnapshot())
                    if(null != actualSnap) {
                        boolean oneStatus = deleteSnapshot(actualSnap, it.getName())
                        if(!oneStatus) {
                            m_aasdk.Log.Error("Error removing child snapshot '${this.name}' named '${it.getName()}'...")
                            overallStatus &= false
                        }
                    }
                }
            }
        }
        return overallStatus
    }


    VirtualMachineSnapshot getCurrentSnapshot()
    {
        m_aasdk.Log.Info("Attempting getCurrentSnapshot...")
        VirtualMachineSnapshot toReturn = this.getCurrentSnapShot()
        if ( toReturn == null ){
            m_aasdk.Log.Error("Could not get current snapshot on VM '${this.name}'")
        } else {
            m_aasdk.Log.Debug("Successfully retreived the current snapshot on VM '${this.name}")
        }
        return toReturn
    }


    String getCurrentSnapshotName()
    {
        String toReturn = null
        VirtualMachineSnapshot curSnap = this.getCurrentSnapshot()
        if (curSnap != null) {
            Object obRef = curSnap.getMOR()
            if (obRef != null) {
                ArrayList<VirtualMachineSnapshotTree> snapTree = OSLayer.getMachine(m_machineInfo.name).getRawSnapshots()
                snapTree.each {snap ->
                    if(snap.snapshot.val == obRef.val) {
                        toReturn = snap.getName()
                    }
                }
            }else {
                m_aasdk.Log.Warn("getCurrentSnapshotName(): Object Reference to Current Snapshot is null")
            }
        } else {
            m_aasdk.Log.Warn("getCurrentSnapshotName(): Current Snapshot is null")
        }
        return toReturn
    }


    private VirtualMachineSnapshot getSnapshot(String snapName)
    {
        VirtualMachineSnapshotInfo info = this.getSnapshot()
        if(info == null) {
            m_aasdk.Log.Warn("${this.name} does not have any snapshot INFO")
        } else {
            VirtualMachineSnapshotTree[] snapTree = info.getRootSnapshotList()
            if(snapTree == null) {
                m_aasdk.Log.Warn("${this.name} does not have a snapshot TREE")
            } else {
                ManagedObjectReference mor = getSnapshotInTree(snapTree, snapName)
                if(mor == null) {
                    m_aasdk.Log.Warn("${this.name} does not have snapshot '${snapName}'")
                } else {
                    return new VirtualMachineSnapshot(this.getServerConnection(), mor)
                }
            }
        }
        return null
    }


    //findOneSnapshotInTree
    private ManagedObjectReference getSnapshotInTree(VirtualMachineSnapshotTree[] snapTree, String snapName)
    {
        for (VirtualMachineSnapshotTree node : snapTree) {
            if (node.getName() == snapName) {
                return node.getSnapshot()
            }

            VirtualMachineSnapshotTree[] childTree = node.getChildSnapshotList()
            if (childTree != null) {
                ManagedObjectReference mor = getSnapshotInTree(childTree, snapName)
                if (mor != null) {
                    return mor
                }
            }
        }
        return null
    }


    private VirtualMachineSnapshotTree[] getAllSnapshotsInTree(VirtualMachineSnapshotTree[] snapTree)
    {
        ArrayList<VirtualMachineSnapshotTree> toReturn = new ArrayList<VirtualMachineSnapshotTree>()
        for (VirtualMachineSnapshotTree node : snapTree) {
            toReturn.add(node)

            ArrayList<VirtualMachineSnapshotTree> child_snaps = getAllSnapshotsInTree(node.getChildSnapshotList())
            child_snaps.each{
                toReturn.add(it)
            }
        }
        return toReturn
    }


    //findSnapshotChildrenInTree2
    private VirtualMachineSnapshotTree[] getSnapshotChildrenInTree(VirtualMachineSnapshotTree[] snapTree, String snapName)
    {
        for (VirtualMachineSnapshotTree node : snapTree) {
            if (node.getName() == snapName) {
                return node.getChildSnapshotList()
            }

            VirtualMachineSnapshotTree[] child_snaps = getSnapshotChildrenInTree(node.getChildSnapshotList(), snapName)
            if (child_snaps != null) {
                return child_snaps
            }
        }
        return null
    }


    private VirtualMachineSnapshotTree[] getAllSnapshotChildren(String snapName)
    {
        ArrayList<VirtualMachineSnapshotTree> childSnaps = new ArrayList<VirtualMachineSnapshotTree>()

        VirtualMachineSnapshotInfo info = this.getSnapshot()
        if (info == null) {
            m_aasdk.Log.Error("No snapshot INFO for VM '${this.name}'")
        } else {
            ArrayList<VirtualMachineSnapshotTree> startingSnapshots = new ArrayList<VirtualMachineSnapshotTree>()
            info.getRootSnapshotList().each {
                if (it.getName() == snapName) {
                    m_aasdk.Log.Info("One of the root snapshots matches. We will skip the root but include the children...")
                    m_aasdk.Log.Info("Adding startingSnapshots from root: ${it.getName()}")
                    startingSnapshots.add(it)
                } else {
                    ArrayList<VirtualMachineSnapshotTree> find_starting = getSnapshotChildrenInTree(it.getChildSnapshotList(), snapName)
                    if(null != find_starting) {
                        find_starting.each {fs ->
                            m_aasdk.Log.Info("Adding startingSnapshots child: ${fs.getName()}")
                            startingSnapshots.add(fs)
                        }
                    }
                }
            }
            startingSnapshots.each{
                // Do *not* add the parent.  We are only looking for the children.
                if(it.getName() != snapName) {
                    childSnaps.add(it)
                }
                VirtualMachineSnapshotTree[] snapChildren = getAllSnapshotsInTree(it.getChildSnapshotList())
                snapChildren.each{ fs ->
                    m_aasdk.Log.Info("Adding snapChildren child: ${fs.getName()}")
                    childSnaps.add(fs)
                }
            }

            m_aasdk.Log.Trace("getAllSnapshotChildren: ${childSnaps.collect { oneSnap -> oneSnap.getName() }.join(",")}")
            return childSnaps
        }

        return null
    }


    Date getSnapshotCreateDate(String snapName)
    {
        VirtualMachineSnapshotInfo info = this.getSnapshot()
        if (info == null) {
            m_aasdk.Log.Warn("${this.name} does not have any snapshot INFO")
        } else {
            VirtualMachineSnapshotTree[] snapTree = info.getRootSnapshotList()
            if (snapTree == null) {
                m_aasdk.Log.Warn("${this.name} does not have a snapshot TREE")
            } else {
                Calendar cal = getSnapshotCreateDateInTree(snapTree, snapName)
                if (cal == null) {
                    m_aasdk.Log.Warn("${this.name} does not have snapshot '${snapName}'")
                } else {
                    return cal.getTime()
                }
            }
        }

        return null
    }


    Calendar getSnapshotCreateDateInTree(VirtualMachineSnapshotTree[] snapTree, String snapName)
    {
        for (VirtualMachineSnapshotTree node : snapTree) {
            if (node.getName() == snapName) {
                return node.getCreateTime()
            }

            VirtualMachineSnapshotTree[] childTree = node.getChildSnapshotList()
            if (childTree != null) {
                Calendar gc = getSnapshotCreateDateInTree(childTree, snapName)
                if (gc != null) {
                    return gc
                }
            }
        }
        return null
    }


    void listSnapshots()
    {
        VirtualMachineSnapshotInfo snapInfo = this.getSnapshot()

        //if snapInfo is null, then there are no snapshots
        if(snapInfo != null) {
            VirtualMachineSnapshotTree[] snapTree = snapInfo.getRootSnapshotList()
            printSnapshots(snapTree)
        }
    }


    void printSnapshots(VirtualMachineSnapshotTree[] snapTree, String indent = "")
    {
        for (int i = 0; snapTree!=null && i < snapTree.length; i++)
        {
            VirtualMachineSnapshotTree node = snapTree[i]
            m_aasdk.Log.Info(indent + "Snapshot: " + node.getName())
            VirtualMachineSnapshotTree[] childTree = node.getChildSnapshotList()
            if(childTree != null) {
                printSnapshots(childTree, indent + "  ")
            }
        }
    }


    ArrayList<String> getPodSnapshots()
    {
        ArrayList<String> snaps = new ArrayList<String>()

        VirtualMachineSnapshotInfo info = this.getSnapshot()
        if (info == null) {
            m_aasdk.Log.Warn("${this.name} does not have any snapshot INFO")
        } else {
            VirtualMachineSnapshotTree[] snapTree = info.getRootSnapshotList()
            if (snapTree == null) {
                m_aasdk.Log.Warn("${this.name} does not have a snapshot TREE")
            } else {
                snaps = getAllSnapshots(snapTree)
                if (snaps == null) {
                    m_aasdk.Log.Warn("${this.name} does not have any snapshot ")
                } else {
                    return snaps
                }
            }
        }

        return snaps
    }


    ArrayList<VirtualMachineSnapshotTree> getRawSnapshots()
    {
        ArrayList<VirtualMachineSnapshotTree> snaps = new ArrayList<VirtualMachineSnapshotTree>()

        VirtualMachineSnapshotInfo info = this.getSnapshot()
        if (info == null) {
            m_aasdk.Log.Warn("${this.name} does not have any snapshot INFO")
        } else {
            VirtualMachineSnapshotTree[] snapTree = info.getRootSnapshotList()
            if (snapTree == null || snapTree.length == 0) {
                m_aasdk.Log.Warn("${this.name} does not have a snapshot TREE")
            } else {
                snaps = getAllSnapshotsInTree(snapTree)
                if (snaps == null || snaps.isEmpty()) {
                    m_aasdk.Log.Warn("${this.name} does not have any snapshot ")
                } else {
                    return snaps
                }
            }
        }

        return snaps
    }

    //findAllSnapshots
    private ArrayList<String> getAllSnapshots(snapTree)
    {
        ArrayList<String> snapshots = new ArrayList<String>()
        for (VirtualMachineSnapshotTree node : snapTree) {
            snapshots.add(node.getName())

            ArrayList<VirtualMachineSnapshotTree> child_snaps = getAllSnapshotsInTree(node.getChildSnapshotList())
            child_snaps.each{
                snapshots.add(it.getName())
            }
        }
        return snapshots
    }

    boolean checkIfSnapshotExists(String snapshotName) {

        boolean toReturn = false
        try {
            VirtualMachineSnapshot snap = getSnapshot(snapshotName)
            if(snap != null) {
                m_aasdk.Log.Info("Snapshot of '${this.m_machineInfo.name}' named '${snapshotName}'...")
                toReturn = true
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error(ex.message)
            m_aasdk.Log.Error(ex)

        }
        return toReturn
    }

    /* MOVING ELSEWHERE
    private boolean powerOff( boolean async = false)
    {
        int maxTimeout = Constants.secondsToMilliseonds(60)
        int sleepIntervalMS = Constants.secondsToMilliseonds(2)
        int elapsedMS = 0

        m_aasdk.Log.Info("Power off '${this.name}'...")
        if (isPoweredOn()) {
            try {
                this.shutdownGuest()
                if(!async) {
                    VirtualMachineRuntimeInfo vmri = (VirtualMachineRuntimeInfo) this.getRuntime()
                    while(vmri.getPowerState() != VirtualMachinePowerState.poweredOff && elapsedMS <= maxTimeout) {
                        Thread.sleep(sleepIntervalMS)
                        elapsedMS += sleepIntervalMS
                        vmri = (VirtualMachineRuntimeInfo) this.getRuntime()
                    }

                    if(elapsedMS > maxTimeout) {
                        m_aasdk.Log.Error("VM '${this.name}' did not indicate powered off in ${maxTimeout} ms")
                        return false
                    }
                } else {
                    m_aasdk.Log.Info("PowerOff Async. Returning...")
                    return true
                }
            } catch (Exception e) {
                m_aasdk.Log.Error("VM '${this.name}' exception: " + e.getMessage())
                return false
            }
        } else {
            m_aasdk.Log.Warn("VM '${this.name}' is already powered off...")
            return true
        }

        return true
    }


    private boolean powerOn( boolean waitForTools = true)
    {
        if (isPoweredOn()) {
            m_aasdk.Log.Info("VM ${this.name} is already powered on.")
            return true
        }

        boolean toReturn = false
        int attempts = 0
        Task task = null
        while(null == task && attempts <= 3) {
            try {
                m_aasdk.Log.Info("Powering on VM ${this.name}...")
                task = this.powerOnVM_Task()
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Exception in powerOn(): ${ex.getMessage()}")
                m_aasdk.Log.Trace("Sleeping 5 seconds and trying again...")
                Thread.sleep(Constants.secondsToMilliseonds(5))
            } finally {
                attempts++
            }
        }
        if(null != task) {
            String res = task.waitForTask()
            if(res != Task.SUCCESS) {
                m_aasdk.Log.Error("Could not power on VM ${this.name} - result is: ${res}")
            } else {
                toReturn = true
            }
        }
        if ( waitForTools ) {
            waitForGuest()
        }
        return toReturn
    }


    private boolean waitForGuest()
    {
        long timeoutMS = Constants.secondsToMilliseonds(600)
        long sleepLengthMS = Constants.secondsToMilliseonds(15)
        long elapsedMS = 0

        m_aasdk.Log.Info("Waiting for VM '${this.name}' Guest Operations... (${600} seconds)")
        boolean guestOpsReady = this.getGuest().getGuestOperationsReady()
        while(!guestOpsReady && elapsedMS < timeoutMS) {
            m_aasdk.Log.Info("VM '${this.name}' Guest Operations are not ready. Waiting ${Constants.millisecondsToSeconds(sleepLengthMS)} seconds... (${Constants.millisecondsToSeconds(elapsedMS)})")
            Thread.sleep(sleepLengthMS)
            elapsedMS += sleepLengthMS
            guestOpsReady = this.getGuest().getGuestOperationsReady()
        }
        if(!guestOpsReady) {
            m_aasdk.Log.Warn("Exceeded timeout waiting for VMTools Operations Ready")
            return guestOpsReady
        }
        m_aasdk.Log.Info("VM '${this.name}' Guest Operations should be ready now...")
        return true
    }


    private boolean isPoweredOn()
    {
        VirtualMachineRuntimeInfo vmri = null
        int attempts = 0
        while(null == vmri && attempts <= 3) {
            try {
                vmri = (VirtualMachineRuntimeInfo)this.getRuntime()
            } catch(Exception ex) {
                if(null == vmri) {
                    m_aasdk.Log.Warn("VMRI is null. Sleep 5 seconds and try again for the ${attempts} time")
                }
                m_aasdk.Log.Warn("Exception in isPoweredOn(): ${ex}")
                Thread.sleep(Constants.secondsToMilliseonds(5))
            } finally {
                attempts++
            }
        }
        if(null != vmri) {
            return vmri.getPowerState() == VirtualMachinePowerState.poweredOn
        } else {
            m_aasdk.Log.Warn("isPoweredOn(): VirtualMachineRuntimeInfo is null")
        }
        return false
    }
     */

}
