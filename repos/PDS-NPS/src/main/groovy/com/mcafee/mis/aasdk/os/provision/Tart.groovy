package com.mcafee.mis.aasdk.os.provision

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.GcpRestHelper
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.NetworkAdapter
import com.mcafee.mis.aasdk.os.remoting.SshJ

/**
 * Tart implementation of the Provision interface
 */
class Tart implements Provision {

    private MachineInfo m_machineInfo = null
    private String m_vmName = null
    private static Core m_aasdk = null
    private String m_clusterName
    private Map m_parameters = [:]

    Tart(Core aasdk, MachineInfo machineInfo) {
        m_aasdk = aasdk
        m_machineInfo = machineInfo
        m_vmName = m_machineInfo.getName()
        //for now we only have 10.72.132.191
        m_clusterName = m_aasdk.getConfig().getClusterName(m_machineInfo.clusterId)
//        m_parameters["project"] = "svc-pds-dev-01"  //this should be in the pbj
//        m_parameters["zone"] = "us-west1-b"    //this should be in the pbj
//        m_parameters["instance"] = m_vmName
    }

    @Override
    boolean reboot(){
        return false
    }

    @Override
    boolean resetHard() {
        return false
    }

    @Override
    boolean shutdown() {
        return false
    }

    @Override
    boolean shutdownAsync() {
        return false
    }

    @Override
    boolean powerOn(boolean checkPowerstateFirst = true, boolean resetIfNotReady = false) {

        RunTartCommand("mkdir /Public/${m_vmName}")

        //this command is special becuase we need it to detach it from the ssh session
        return RunTartCommand("tart run --dir=nrashare:/Public/${m_vmName} --net-bridged=en0 ${m_vmName} &!").success
    }

    @Override
    boolean powerOnAsync(boolean checkPowerstateFirst = true) {
        return false
    }

    @Override
    boolean powerOff() {
        return RunTartCommand("tart stop ${m_vmName}").success
    }

    @Override
    boolean provision() {
        return RunTartCommand("tart clone ${m_machineInfo.originalName} ${m_vmName}").success
    }

    @Override
    boolean delete() {

        RunTartCommand("rm -r /Public/${m_vmName}")

        return RunTartCommand("tart delete ${m_vmName}").success
    }

    @Override
    boolean isValid() {
        return false
    }

    @Override
    boolean isPoweredOn() {
        AResult res = RunTartCommand("tart get ${m_vmName}")
        //Command example:
        //admin@admins-Mac-mini ~ % tart get MR-Ventura
        //CPU Memory Disk Display  Running
        //4   4096   28   1024x768 true
        if(true == res.success)
            return res.getStdOut().endsWith("true")

        return false
    }

    @Override
    String getIpAddress(long timeout) {
        //Command example:
        //admin@admins-Mac-mini ~ % tart ip MR-Ventura
        //192.168.64.2
//Note - the tart ip command doesn't currently work corectly
/*        AResult res = RunTartCommand("tart ip ${m_vmName}")
        if(true == res.success)
            return res.getStdOut()
*/
        boolean bSuccess = false
        int count=0
        while(!bSuccess && count<10) {   //try for up to 30 seconds
            count++
            AResult res = RunTartCommand("tail /Public/${m_vmName}/ip.txt")
            if(res.success && !res.getStdOut().contains("No such file or directory"))
                bSuccess = true
            else
                Thread.sleep(3000)

        }

        if(res.success) {
            String[] splinfo = res.getStdOut().split("\\s+")
            if(2 < splinfo.length)
                return splinfo[1]
        }

        return null
    }

    @Override
    ArrayList<String> getIpAddresses() {
         return null
    }

    @Override
    ArrayList<NetworkAdapter> getNetworkAdapters() {
        return null
    }

    @Override
    String getName() {
        return null
    }

    @Override
    long startProgramInGuest(Map mapProgramSpec) {
        return 0
    }

    @Override
    int getExitCode(long process, String userName, String password) {
        return 0
    }
    
    String getVmMorId(){
        return null
    }

    @Override
    String getCloneTicket(){
        return null
    }

    @Override
    int checkIfVMExists() {
        return 0
    }

    @Override
    public Boolean setEfiBoot(){
        return null
    }

    @Override
    Boolean setDiskIOPs(Long iopsLimit) {
        return null
    }

    @Override
    public String getEsxHostName(){
        return null
    }

    public AResult RunTartCommand(String cmd) {
        Credential sshCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.TART)
        String username = sshCreds.username
        String password = sshCreds.password
        AResult res = null;
        SshJ ssh = new SshJ(m_clusterName, username, password, m_aasdk)
        if(null != ssh){
            try {
                if(ssh.tryConnect()) {
                    res = ssh.execute(cmd)
                    if(Constants.RESULT_TYPE.SUCCESS == res.ResultType) {
                        m_aasdk.Log.Debug("Success: ${cmd}")
                    } else {
                        m_aasdk.Log.Error("Failure: ${cmd}")
                    }
                }
            }catch(Exception ex) {
                m_aasdk.Log.Error("${cmd}: Caught exception ${ex.message}")
                m_aasdk.Log.Error(ex)
                return false
            } finally {
                if(null != ssh) {
                    ssh.finalize()
                }
                return res
            }
        }
    }
}