package com.mcafee.mis.aasdk.test

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertTrue

/**
 * OSLayer module tests
 */
public class OSLayerTest extends TestBase {
    OSLayer osLayer = null

    OSLayerTest(Core aasdk) {
        super(aasdk)
        this.osLayer = new OSLayer(aasdk)
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock1.json"))
    }

    @Test
    public void getConfig() {
        assertTrue(osLayer.getConfig() instanceof Config, "getConfig() didn't return a Config class")
    }

    /*
    TODO: Determine if we really want unit-level tests running out to actual resources. I suspect not, but we should make sure.
    @Test
    public void checkCacheForFile() {
        boolean itemExists = osLayer.checkCacheForFile("C:\\Automation\\Artifacts\\NativeRestAgent-2.0.0.103.1", "NRA-2.0.0.103.1.zip")
        assertTrue("Item does not exist in cache.", itemExists)
    }
    */

    @Test
    public void getMachinesByRoleandOSType() {
        ArrayList<Constants.ROLE_TYPE> clients = new ArrayList<Constants.ROLE_TYPE>()
        clients.add(Constants.ROLE_TYPE.CLIENT)
        ArrayList<Machine> windowsClients = osLayer.getMachinesByRoleandOSType(Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE.WINDOWS)
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            assertTrue("Windows Clients wasn't correct", windowsClients.size() == 3)
        } else {
            assertTrue(windowsClients.size() == 13, "Windows Clients wasn't correct")
        }
        ArrayList<Machine> windowsClientsThirtyTwoBit = osLayer.getMachinesByRoleandOSType(Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE.WINDOWS, Constants.BITNESS.X32)
        assertTrue(windowsClientsThirtyTwoBit.size() == 5, "Windows 32-bit Clients wasn't correct")
    }

    @Test
    public void getMachinesByRole() {
        ArrayList<Machine> allClients = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            assertTrue("All Clients wasn't correct", allClients.size() == 3)
        } else {
            assertTrue(allClients.size() == 13, "All Clients wasn't correct")
        }

        ArrayList<Machine> allControllers = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        assertTrue(allControllers.size() == 1, "All Controllers wasn't correct")
    }

    @Test
    public void getMachinesByOSType() {
        ArrayList<Machine> allWindows = osLayer.getMachinesByOSType(Constants.OSTYPE.WINDOWS)
        getAASDK().Log.Info("OSes by type: " + allWindows.size())
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            assertTrue("All Windows wasn't correct", allWindows.size() == 15)
        } else {
            assertTrue(allWindows.size() == 16, "All Windows wasn't correct")
        }
    }

    @Test
    public void getMachinesByBootOrder() {
        ArrayList<Machine> allMachinesInOrder = osLayer.getMachinesByBootOrder()
        assertTrue(allMachinesInOrder[0].getName() == "MOC-APPCREATE", "First machine wasn't as expected")
        assertTrue(allMachinesInOrder[-1].getName() == "MOCTIE", "Last machine wasn't as expected")
    }

    @Test
    public void getMachinesByGivenBootOrder() {
        ArrayList<Machine> bootOrderNumberOne = osLayer.getMachinesByGivenBootOrder(1)
        assertTrue(bootOrderNumberOne.size() == 2, "bootOrder Number One wasn't correct")
        ArrayList<Machine> bootOrderNumberNine = osLayer.getMachinesByGivenBootOrder(9)
        assertTrue(bootOrderNumberNine.size() == 3, "bootOrder Number 9 wasn't correct")
    }

    @Test
    public void getMachinesByHostName() {
        ArrayList<Machine> theTwoKayTwelveArrTwo = osLayer.getMachinesByHostName("MOC2K12R2")
        assertTrue(theTwoKayTwelveArrTwo.size() == 1, "All 2K12R2 Seven wasn't correct")
    }

    @Test
    public void getActiveDirectoryDomainName() {
        // TODO: Move this to Config test
        assertEquals("MOCint.MOC.local", AASDK.Config.getActiveDirectoryDomainName())
        //assertEquals(null, osLayer.getActiveDirectoryDomainName("MOC2K8R2"))
    }

    @Test
    public void getMachinesByOSVersion() {
		ArrayList<Machine> winSeven = osLayer.getMachinesByOSVersion(Constants.OSVERSION.WIN7)
		ArrayList<Machine> winEightOne = osLayer.getMachinesByOSVersion(Constants.OSVERSION.WIN81)
		ArrayList<Machine> winTen = osLayer.getMachinesByOSVersion(Constants.OSVERSION.WIN10)
		ArrayList<Machine> winTenOne = osLayer.getMachinesByOSVersion(Constants.OSVERSION.WIN101)
		ArrayList<Machine> winTenRS1 = osLayer.getMachinesByOSVersion(Constants.OSVERSION.WIN10RS)
		ArrayList<Machine> winTenRS2 = osLayer.getMachinesByOSVersion(Constants.OSVERSION.WIN10RS2)
		ArrayList<Machine> winTenRS3 = osLayer.getMachinesByOSVersion(Constants.OSVERSION.WIN10RS3)
        ArrayList<Machine> winTwoK16 = osLayer.getMachinesByOSVersion(Constants.OSVERSION.WIN2K16)
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            assertTrue("Windows 7 wasn't correct", winSeven.size() == 1)
            assertTrue("Windows 8.1 wasn't correct", winEightOne.size() == 0)
            assertTrue("Windows 10.0 wasn't correct", winTen.size() == 0)
            assertTrue("Windows 10.1 wasn't correct", winTenOne.size() == 0)
            assertTrue("Windows 10 RS1 wasn't correct", winTenRS1.size() == 0)
            assertTrue("Windows 10 RS2 wasn't correct", winTenRS2.size() == 1)
            assertTrue("Windows 10 RS3 wasn't correct", winTenRS3.size() == 0)
        } else {
            assertTrue(winSeven.size() == 2, "Windows 7 wasn't correct")
            assertTrue(winEightOne.size() == 2, "Windows 8.1 wasn't correct")
            assertTrue(winTen.size() == 2, "Windows 10.0 wasn't correct")
            assertTrue(winTenOne.size() == 0, "Windows 10.1 wasn't correct")
            assertTrue(winTenRS1.size() == 2, "Windows 10 RS1 wasn't correct")
            assertTrue(winTenRS2.size() == 2, "Windows 10 RS2 wasn't correct")
            assertTrue(winTenRS3.size() == 0, "Windows 10 RS3 wasn't correct")
        }
    }
}
