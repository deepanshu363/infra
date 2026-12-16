package com.mcafee.mis.aasdk.common

/**
 * Class to send data about snapshots back from AASDK REST API
 */
public class SnapshotData {
    String snapshotName
    String createTime
    ArrayList<String> machineslist

    SnapshotData(String snap, String time, ArrayList<String> machines){
        snapshotName = snap
        createTime = time
        machineslist = machines
    }
}
