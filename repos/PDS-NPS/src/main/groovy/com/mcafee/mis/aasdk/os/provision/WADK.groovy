package com.mcafee.mis.aasdk.os.provision

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.NetworkAdapter

/**
 * WADK implementation of the Provision interface
 */
class WADK implements Provision {
    @Override
    boolean reboot() {
        return false
    }

    @Override
    int checkIfVMExists() {
        return 0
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

    @Override
    String getCloneTicket(){
        return null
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
}
