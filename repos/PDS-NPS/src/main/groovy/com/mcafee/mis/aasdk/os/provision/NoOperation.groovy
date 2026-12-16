package com.mcafee.mis.aasdk.os.provision

import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.NetworkAdapter

/**
 * A STUB implementation of Provision class for when No Vsphere Operations are to be executed
 */
class NoOperation implements Provision {

    protected MachineInfo m_machineInfo = null

    NoOperation(MachineInfo machineInfo) {
        m_machineInfo = machineInfo
    }

    @Override
    int checkIfVMExists() {
        return 0
    }

    @Override
    boolean reboot() {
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
    boolean powerOn(boolean checkPowerstateFirst = true, boolean resetIfNotReady = true) {
        return false
    }

    @Override
    boolean powerOnAsync(boolean checkPowerstateFirst = true) {
        return false
    }

    @Override
    boolean powerOff() {
        return false
    }

    @Override
    boolean provision() {
        return false
    }

    @Override
    boolean delete() {
        return false
    }

    @Override
    boolean isValid() {
        return false
    }

    @Override
    boolean isPoweredOn() {
        return false
    }

    @Override
    String getIpAddress(long timeout) {
        return m_machineInfo.getIpAddress()
    }

    @Override
    ArrayList<String> getIpAddresses() {
        return [m_machineInfo.getIpAddress()]
    }

    @Override
    ArrayList<NetworkAdapter> getNetworkAdapters() {
        return m_machineInfo.getNetworkAdapters()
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

    @Override
    String getCloneTicket(){
        return null
    }

    @Override
    Boolean setEfiBoot(){
        return null
    }

    @Override
    Boolean setDiskIOPs(Long iopsLimit) {
        return null
    }

    @Override
    String getEsxHostName(){
        return null
    }
}