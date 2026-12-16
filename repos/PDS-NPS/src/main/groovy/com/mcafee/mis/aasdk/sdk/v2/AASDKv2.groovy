package com.mcafee.mis.aasdk.sdk.v2


import com.mcafee.mis.aasdk.sdk.v2.PodInfo.GetClients
import com.mcafee.mis.aasdk.sdk.v2.PodInfo.GetMachines
import com.mcafee.mis.aasdk.sdk.v2.PodInfo.GetServers
import com.mcafee.mis.aasdk.sdk.v2.PodInfo.LeaseDetails

import com.mcafee.mis.aasdk.sdk.v2.PodMgmt.PodStart
import com.mcafee.mis.aasdk.sdk.v2.PodMgmt.PodStop
import com.mcafee.mis.aasdk.sdk.v2.PodMgmt.TaskStatus
import com.mcafee.mis.aasdk.sdk.v2.Remoting.Reboot
import com.mcafee.mis.aasdk.sdk.v2.Remoting.RunTestWrapper
import com.mcafee.mis.aasdk.sdk.v2.Snapshot.Create
import com.mcafee.mis.aasdk.sdk.v2.Snapshot.Revert
import com.mcafee.mis.aasdk.sdk.v2.Snapshot.Delete
import com.mcafee.mis.aasdk.sdk.v2.Snapshot.GetCurrent
import com.mcafee.mis.aasdk.sdk.v2.GetStatus
import org.mortbay.jetty.Server
import org.mortbay.jetty.servlet.Context

/**
 * AASDK REST API v2
 */
class AASDKv2 {
    public static GetContext(Server server) {
        Context contextv2 = new Context(Context.SESSIONS)
        contextv2.setContextPath("/v2")

        contextv2.addServlet(GetStatus, "/GetStatus")

        // PodInfo
        contextv2.addServlet(GetClients, "/PodInfo/GetClients")
        contextv2.addServlet(GetMachines, "/PodInfo/GetMachines")
        contextv2.addServlet(GetServers, "/PodInfo/GetServers")
        contextv2.addServlet(LeaseDetails, "/PodInfo/LeaseDetails")

        // PodMgmt
        contextv2.addServlet(PodStart, "/PodMgmt/PodStart")
        contextv2.addServlet(PodStop, "/PodMgmt/PodStop")
        contextv2.addServlet(TaskStatus, "/PodMgmt/TaskStatus")

        // Remoting
        contextv2.addServlet(RunTestWrapper, "/Remoting/RunTestWrapper")
        contextv2.addServlet(Reboot, "/Remoting/Reboot")

        // Snapshot
        contextv2.addServlet(Create, "/Snapshot/Create")
        contextv2.addServlet(Revert, "/Snapshot/Revert")
        contextv2.addServlet(Delete, "/Snapshot/Delete")
        contextv2.addServlet(GetCurrent, "/Snapshot/GetCurrent")

        return contextv2
    }
}
