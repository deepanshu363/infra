package com.mcafee.mis.aasdk.os.provision

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.NetworkAdapter

/**
 * Interface for classes that provision machines(VSphere, AWS, WADK, GCP)
 */
public interface Provision {
    public boolean reboot()
    public boolean resetHard()
    public boolean shutdown()
    public boolean shutdownAsync()
    public boolean powerOn(boolean checkPowerstateFirst, boolean resetIfNotReady)
    public boolean powerOnAsync(boolean checkPowerstateFirst)
    public boolean powerOff()
    public boolean provision()
    public boolean delete()
    public boolean isValid()
    public boolean isPoweredOn()
    public Boolean setEfiBoot()
    public Boolean setDiskIOPs(Long iopsLimit)
    public String getEsxHostName()
    public String getIpAddress(long timeout)
    public ArrayList<String> getIpAddresses()
    public ArrayList<NetworkAdapter> getNetworkAdapters()
    public String getName()
    public long startProgramInGuest(Map mapProgramSpec)
    public int getExitCode(long process, String userName, String password)
    public String getCloneTicket()

    /**
     * @return -1 if we were unable ask provision client<br>
     *          0 if the VM does not exist<br>
     *          1 if the VM exists<br>
     */
    public int checkIfVMExists()
}
