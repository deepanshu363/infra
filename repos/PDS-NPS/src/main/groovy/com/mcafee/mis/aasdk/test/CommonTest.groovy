package com.mcafee.mis.aasdk.test

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.applayeritems.ApplicationItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Credentials
import com.mcafee.mis.aasdk.common.Decryptor
import com.mcafee.mis.aasdk.common.DeploymentTimings
import com.mcafee.mis.aasdk.common.EpoData
import com.mcafee.mis.aasdk.common.MachineCapabilities
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.Retry
import com.mcafee.mis.aasdk.common.XUnitResult
import com.mcafee.mis.aasdk.common.result.RResult
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertTrue
import static org.junit.jupiter.api.Assertions.assertNull
import static org.junit.jupiter.api.Assertions.assertNotNull
import static org.junit.jupiter.api.Assertions.assertThrows


/**
 * Unit tests for things in common
 */
class CommonTest extends TestBase {
    AppLayer appLayer = null

    long acceptablePercentWindage = 10

    CommonTest(Core aasdk) {
        super(aasdk)
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock1.json"))
        appLayer = new AppLayer(aasdk)
    }

    // DeploymentTimings.groovy
    @Test
    void DeploymentTimingsAppInstallAndConfig() {
        AppLayerItem ali = new ApplicationItem(TestStructures.appLayerItemMock, TestStructures.singleElementMock)
        DeploymentTimings deploymentTimings = new DeploymentTimings()

        AASDK.Log.Info("Start Application Install Timing")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        Thread.sleep(1500)

        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        AASDK.Log.Info("Start Application Configure Timing")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)

        Thread.sleep(150)

        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)

        AASDK.Log.Info("Application Install Timing: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)}")
        AASDK.Log.Info("Application Configure Timing: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)}")

        long elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 1500, acceptablePercentWindage), "Install timing was not correct ${elapsed}ms")

        elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 150, acceptablePercentWindage), "Configure timing was not correct ${elapsed}ms")
    }

    @Test
    void DeploymentTimingsMultipleRunning() {
        AppLayerItem ali = new ApplicationItem(TestStructures.appLayerItemMock, TestStructures.singleElementMock)
        DeploymentTimings deploymentTimings = new DeploymentTimings()

        AASDK.Log.Info("Start Application Install Timing")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        AASDK.Log.Info("Start Application Configure Timing")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)

        Thread.sleep(1500)

        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)
        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        AASDK.Log.Info("Application Install Timing: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)}")
        AASDK.Log.Info("Application Configure Timing: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)}")

        long elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 1500, acceptablePercentWindage), "Install timing was not correct ${elapsed}ms")

        elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 1500, acceptablePercentWindage), "Configure timing was not correct ${elapsed}ms")
    }

    @Test
    void DeploymentTimingsMultipleEntries() {
        AppLayerItem ali = new ApplicationItem(TestStructures.appLayerItemMock, TestStructures.singleElementMock)
        AppLayerItem ali2 = new ApplicationItem(TestStructures.appLayerItemMock2, TestStructures.singleElementMock2)
        DeploymentTimings deploymentTimings = new DeploymentTimings()

        AASDK.Log.Info("Start Application Install Timing")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)
        AASDK.Log.Info("Start Application Install Timing2")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali2)

        AASDK.Log.Info("Start Application Configure Timing")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)
        AASDK.Log.Info("Start Application Configure Timing2")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali2)

        Thread.sleep(500)

        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali2)
        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali2)

        Thread.sleep(1000)

        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)
        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        AASDK.Log.Info("Application Install Timing: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)}")
        AASDK.Log.Info("Application Configure Timing: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)}")

        AASDK.Log.Info("Application Install Timing2: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali2)}")
        AASDK.Log.Info("Application Configure Timing2: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali2)}")

        AASDK.Log.Info("Application Install Timing Total: ${deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPLICATION_INSTALL)}")
        AASDK.Log.Info("Application Configure Timing Total: ${deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPLICATION_CONFIGURE)}")

        AASDK.Log.Info("Application Install Timings: ${deploymentTimings.getTimingsByType(Constants.TIMING_TYPE.APPLICATION_INSTALL)}")
        AASDK.Log.Info("Application Configure Timings: ${deploymentTimings.getTimingsByType(Constants.TIMING_TYPE.APPLICATION_CONFIGURE)}")

        AASDK.Log.Info("Total Timings: ${deploymentTimings.getTotalTiming()}")

        long elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)
        AASDK.Log.Info("Install ALI: ${elapsed}ms")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 1500, acceptablePercentWindage), "ALI deployment timing was wrong ${elapsed}ms")

        elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali2)
        AASDK.Log.Info("Install ALI2: ${elapsed}ms")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 500, acceptablePercentWindage), "ALI2 deployment timing was wrong ${elapsed}ms")

        elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali)
        AASDK.Log.Info("Configure ALI: ${elapsed}ms")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 1500, acceptablePercentWindage), "ALI Configure timing was wrong ${elapsed}ms")

        elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_CONFIGURE, ali2)
        AASDK.Log.Info("Configure ALI2: ${elapsed}ms")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 500, acceptablePercentWindage), "ALI Configure timing was wrong ${elapsed}ms")

        elapsed = deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPLICATION_INSTALL)
        AASDK.Log.Info("Install Total: ${elapsed}ms")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 2000, acceptablePercentWindage), "Install Total timing was wrong ${elapsed}ms")

        elapsed = deploymentTimings.getTotalTimingForType(Constants.TIMING_TYPE.APPLICATION_CONFIGURE)
        AASDK.Log.Info("Configure Total: ${elapsed}ms")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 2000, acceptablePercentWindage), "Configure Total timing was wrong ${elapsed}ms")

        elapsed = deploymentTimings.getTotalTiming()
        AASDK.Log.Info("Total: ${elapsed}ms")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 4000, acceptablePercentWindage), "Total timing was wrong ${elapsed}ms")
    }

    @Test
    void DeploymentTimingsFragmentedTiming() {
        AppLayerItem ali = new ApplicationItem(TestStructures.appLayerItemMock, TestStructures.singleElementMock)
        DeploymentTimings deploymentTimings = new DeploymentTimings()

        AASDK.Log.Info("Start Application Install Timing")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        Thread.sleep(1500)

        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        AASDK.Log.Info("Start Application Install Timing Second Run")
        deploymentTimings.startTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        Thread.sleep(500)

        deploymentTimings.stopTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)

        AASDK.Log.Info("Application Install Timing: ${deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)}")

        long elapsed = deploymentTimings.getTiming(Constants.TIMING_TYPE.APPLICATION_INSTALL, ali)
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 2000, acceptablePercentWindage), "Install timing was not correct ${elapsed}ms")
    }

    // MachineInfo.groovy
    @Test
    void MachineInfoTest() {
        //noinspection GroovyAccessibility
        MachineInfo machineInfo = new MachineInfo(TestStructures.getMockMachineJson())

        AASDK.Log.Info(machineInfo.os_version)
        assertEquals(Constants.OSVERSION.CENTOS8X, machineInfo.os_version)
    }

    @Test
    void MachineInfoTestParsedJSONasString() {
        //noinspection GroovyAccessibility
        MachineInfo machineInfo = new MachineInfo(new JsonBuilder(TestStructures.getMockMachineJson()).toPrettyString())

        AASDK.Log.Info(machineInfo.os_version)
        assertEquals(Constants.OSVERSION.CENTOS8X, machineInfo.os_version)
    }

    // MachineInfo.groovy
    @SuppressWarnings("GroovyUnusedAssignment")
    @Test
    void MachineInfoParsedJsonNullTest() {
        assertThrows(Exception.class,{
            //noinspection GroovyAccessibility
            MachineInfo machineInfo = new MachineInfo(null)
        })
    }

    @SuppressWarnings("GroovyUnusedAssignment")
    @Test
    void MachineInfoNullNameTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.name = null

        assertThrows(Exception.class,{
            //noinspection GroovyAccessibility
            MachineInfo machineInfo = new MachineInfo(mockJson)
        })
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNullRoleTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.role = null

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(Constants.ROLE_TYPE.CLIENT, machineInfo.role)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNullDelayProvisionTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.delayProvision = null

        assertThrows(Exception.class,{
            //noinspection GroovyAccessibility
            MachineInfo machineInfo = new MachineInfo(mockJson)
        })
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNullOsTypeTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.os_type = null

        assertThrows(Exception.class,{
            //noinspection GroovyAccessibility
            MachineInfo machineInfo = new MachineInfo(mockJson)
        })
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNullVersionTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.os_version = null

        assertThrows(Exception.class,{
            //noinspection GroovyAccessibility
            MachineInfo machineInfo = new MachineInfo(mockJson)
        })
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNullBitnessTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.bitness = null

        assertThrows(Exception.class,{
            //noinspection GroovyAccessibility
            MachineInfo machineInfo = new MachineInfo(mockJson)
        })
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoIntegerCpusTest() {
        def mockJson = TestStructures.getMockMachineJson()

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(2, machineInfo.cpus)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNullCpusTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.cpus = null

        //shouldFail(Exception) {
        //noinspection GroovyAccessibility
        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(2, machineInfo.cpus)
        //}
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNegativeCpusTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.cpus = -1

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(2, machineInfo.cpus)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNullDisksizeTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.diskSizeGB = null

        MachineInfo machineInfo = new MachineInfo(mockJson)
        AASDK.Log.Info("DISKSIZE: ${machineInfo.diskSizeGB}")
        assertEquals(0, machineInfo.diskSizeGB)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoIntegerDisksizeTest() {
        def mockJson = TestStructures.getMockMachineJson()

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(10, machineInfo.diskSizeGB)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNegativeDisksizeTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.diskSizeGB = "-10"

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(0, machineInfo.diskSizeGB)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNestedVMTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.nestedVM = true

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertTrue(machineInfo.nestedVM)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNullNestedVMTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.nestedVM = null

        MachineInfo machineInfo = new MachineInfo(mockJson)
        AASDK.Log.Info("NESTED: ${machineInfo.nestedVM}")

        assertFalse(machineInfo.nestedVM)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoIntegerMemoryVMTest() {
        def mockJson = TestStructures.getMockMachineJson()

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(4096, machineInfo.memory)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoNegativeMemoryVMTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.memory = -10

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(4096, machineInfo.memory)
    }

    @SuppressWarnings(["GroovyAccessibility", "GroovyAssignabilityCheck", "GroovyUnusedAssignment"])
    @Test
    void MachineInfoGarbageMemoryVMTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.memory = "RAWR"

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(4096, machineInfo.memory)
    }

    @SuppressWarnings("GroovyUnusedAssignment")
    @Test
    void MachineInfoBootOrderNullTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.bootOrder = null

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(0, machineInfo.bootOrder)
    }

    @SuppressWarnings("GroovyUnusedAssignment")
    @Test
    void MachineInfoBootOrderGarbageTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.bootOrder = "BLARGH"

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(0, machineInfo.bootOrder)
    }

    @SuppressWarnings(["GroovyUnusedAssignment", "GroovyAccessibility"])
    @Test
    void MachineInfoBootOrderIntegerTest() {
        def mockJson = TestStructures.getMockMachineJson()
        mockJson.bootOrder = 12

        MachineInfo machineInfo = new MachineInfo(mockJson)
        assertEquals(12, machineInfo.bootOrder)
    }

    // MachineData.groovy
    @Test
    void MachineDataOsLinux() {
        Credential creds = new Credential("mydomain", "", "user1", "pass1", "root", "rootpass")
        MachineData data = new MachineData("myhost", "192.0.0.100", null, creds, "LInUX", false, 3, Constants.ROLE_TYPE.CLIENT, "12345", Constants.OSLANGUAGE.ENGLISH, Constants.IPSTACK.IPv4)

        assertTrue(data.rootPassword == "rootpass")
        assertTrue(data.rootUsername == "root")
        assertTrue(data.machineLanguage == Constants.OSLANGUAGE.ENGLISH)
        assertTrue(data.fqdn == "myhost")
    }

    @Test
    void MachineDataOsWindows() {
        Credential creds = new Credential("mydomain", "", "user1", "pass1", "root", "rootpass")
        MachineData data = new MachineData("myhost", "192.0.0.100", "mydomain", creds, "Windows", false, 3, Constants.ROLE_TYPE.CLIENT, "12345",  Constants.OSLANGUAGE.ENGLISH, Constants.IPSTACK.IPv4)

        assertTrue(null == data.rootPassword)
        assertTrue(null == data.rootUsername)
        assertTrue(data.machineLanguage == Constants.OSLANGUAGE.ENGLISH)
        assertTrue(data.fqdn == "myhost.mydomain")
    }

    @Test
    void MachineDataDomainNull() {
        Credential creds = new Credential("mydomain", "", "user1", "pass1", "root", "rootpass")
        MachineData data = new MachineData("myhost", "192.0.0.100", null, creds, "Windows", false, 3, Constants.ROLE_TYPE.CLIENT, "12345", Constants.OSLANGUAGE.ENGLISH, Constants.IPSTACK.IPv4, null)

        assertTrue(null == data.rootPassword)
        assertTrue(null == data.rootUsername)

        assertTrue(data.fqdn == "myhost")
    }

    @Test
    void MachineDataDomainEmpty() {
        Credential creds = new Credential("mydomain", "", "user1", "pass1", "root", "rootpass")
        MachineData data = new MachineData("myhost", "192.0.0.100", "", creds, "Windows", false, 3, Constants.ROLE_TYPE.CLIENT, "12345", Constants.OSLANGUAGE.ENGLISH, Constants.IPSTACK.IPv4)

        assertTrue(null == data.rootPassword)
        assertTrue(null == data.rootUsername)

        assertTrue(data.fqdn == "myhost")
    }

    // EpoData.groovy
    @Test
    void ePOData() {
        EpoData data = new EpoData("http://myurl", "user1", "pass1", false, Constants.ROLE_TYPE.EPO)
        assertNotNull(data.url)
        assertNotNull(data.password)
        assertNotNull(data.username)
        assertNotNull(data.isCloud)
        assertNotNull(data.roleType)
        assertTrue(data.roleType == Constants.ROLE_TYPE.EPO)

        assertNull(data.tenants)
        assertNull(data.externalUrl)
    }

    @Test
    void ePODataTenants() {
        ArrayList<Credential> creds = new ArrayList<Credential>()
        creds.add(new Credential("mydomain", "", "user1", "pass1", "root", "rootpass"))
        creds.add(new Credential("mydomain1", "", "user1", "pass1", "root", "rootpass"))
        EpoData data = new EpoData("http://myurl", "user1", "pass1", "http://exturl", creds, false, Constants.ROLE_TYPE.EPO)
        assertNotNull(data.url)
        assertNotNull(data.password)
        assertNotNull(data.username)
        assertNotNull(data.isCloud)
        assertNotNull(data.roleType)
        assertTrue(data.roleType == Constants.ROLE_TYPE.EPO)

        assertNotNull(data.tenants)
        assertNotNull(data.externalUrl)
    }

    // Retry Helper
    @SuppressWarnings("GroovyAccessibility")
    @Test
    void RetryTest() {

        RResult result
        int tries = 0
        result = Retry.retry {
            if (tries == 2) {
                return "Success"
            } else {
                tries = tries + 1
                throw new Exception("Failure")
            }
        }
        result.Exceptions.each { AASDK.Log.Info(it.toString()) }
        AASDK.Log.Info(result.success)
        AASDK.Log.Info(result.message)
        AASDK.Log.Info(result.result)
        assertTrue(result.success)
        assertTrue(result.Exceptions.size() == 2)
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void RetryExceedTest() {

        RResult result
        int tries = 0
        result = Retry.retry(2) {
            if (tries == 2) {
                return "Success"
            } else {
                tries = tries + 1
                throw new Exception("Failure")
            }
        }
        result.Exceptions.each { AASDK.Log.Info(it.toString()) }
        AASDK.Log.Info(result.success)
        AASDK.Log.Info(result.message)
        AASDK.Log.Info(result.result)
        assertFalse(result.success)
        assertTrue(result.Exceptions.size() == 2)
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void RetryNullTest() {

        RResult result
        int tries = 0
        result = Retry.retry(3, true) {
            if (tries == 2) {
                return "Success"
            } else {
                tries = tries + 1
                return null
            }
        }
        result.Exceptions.each { AASDK.Log.Info(it.toString()) }
        AASDK.Log.Info(result.success)
        AASDK.Log.Info(result.message)
        AASDK.Log.Info(result.result)
        assertTrue(result.success)
        assertTrue(result.Exceptions.size() == 2)
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void RetryExceedNullTest() {

        RResult result
        int tries = 0
        result = Retry.retry(2, true) {
            if (tries == 2) {
                return "Success"
            } else {
                tries = tries + 1
                return null
            }
        }
        result.Exceptions.each { AASDK.Log.Info(it.toString()) }
        AASDK.Log.Info(result.success)
        AASDK.Log.Info(result.message)
        AASDK.Log.Info(result.result)
        assertFalse(result.success)
        assertTrue(result.Exceptions.size() == 2)
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void RetryFalseTest() {

        RResult result
        int tries = 0
        result = Retry.retry(3, false, true) {
            if (tries == 2) {
                return true
            } else {
                tries = tries + 1
                return false
            }
        }
        result.Exceptions.each { AASDK.Log.Info(it.toString()) }
        AASDK.Log.Info(result.success)
        AASDK.Log.Info(result.message)
        AASDK.Log.Info(result.result)
        assertTrue(result.success)
        assertTrue(result.Exceptions.size() == 2)
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void RetryExceedFalseTest() {
        RResult result
        int tries = 0
        result = Retry.retry(2, false, true) {
            if (tries == 2) {
                return true
            } else {
                tries = tries + 1
                return false
            }
        }
        result.Exceptions.each { AASDK.Log.Info(it.toString()) }
        AASDK.Log.Info(result.success)
        AASDK.Log.Info(result.message)
        AASDK.Log.Info(result.result)
        assertFalse(result.success)
        assertTrue(result.Exceptions.size() == 2)
    }

    // Result Helpers
    @Test
    void AResultTest() {
        AResult result = new AResult(Constants.RESULT_TYPE.SUCCESS, "message", "stuff")
        assertTrue(result.success)
        assertEquals("message", result.message)
        assertEquals("stuff", result.result)
        assertEquals("stuff", result.getStdOut())
        assertEquals("stuff", result.getStdErr())
        assertEquals(-1, result.getExitCode())
    }

    @Test
    void AResultNotSuccessTest() {
        AResult result = new AResult(Constants.RESULT_TYPE.ERROR, "message", "stuff")
        assertFalse(result.success)
        assertEquals("message", result.message)
        assertEquals("stuff", result.result)
        assertEquals("stuff", result.getStdOut())
        assertEquals("stuff", result.getStdErr())
        assertEquals(-1, result.getExitCode())
    }

    @Test
    void RResultTest() {
        RResult result = new RResult(true, "message", "stuff")
        assertTrue(result.success)
        assertEquals("message", result.message)
        assertEquals("stuff", result.result)
    }

    @Test
    void RResultEmptyTest() {
        RResult result = new RResult()
        AASDK.Log.Info(result.success)
        AASDK.Log.Info(result.message)
        AASDK.Log.Info(result.result)
        assertFalse(result.success)
        assertEquals(null, result.message)
        assertEquals(null, result.result)
    }

    @Test
    void XUnitResultTest() {
        AppLayerItem ali = new ApplicationItem(TestStructures.appLayerItemMock, TestStructures.singleElementMock)
        XUnitResult xresult = new XUnitResult("test1", XUnitResult.XRESULT_TYPE.PASSED, "PASSED", 1000L, ali, new ArrayList<String>(), new ArrayList<String>())

        AASDK.Log.Info(xresult.testName)
        AASDK.Log.Info(xresult.resultType)
        AASDK.Log.Info(xresult.testMessage)
        AASDK.Log.Info(xresult.testTime)

        assertEquals("test1", xresult.testName)
        assertEquals(XUnitResult.XRESULT_TYPE.PASSED, xresult.resultType)
        assertEquals("PASSED", xresult.testMessage)
        assertEquals(1.0, xresult.testTime)
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void LastFatalAppItemMultipleTargetTest() {
        AppLayerItem ali = new ApplicationItem(TestStructures.appLayerItemMock, TestStructures.singleElementMock)
        ArrayList<String> targets = ["123W10X64", "123W10X86", "123W81X64"]

        try {
            AASDK.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, ali, targets)
        } catch(Exception ignore) {

        }

        AASDK.Log.Info(AASDK.Log.lastFatal)
        assertEquals("Failed to Install ${ali.artifactIdAndVbp} on 123W10X64 and 2 others".toString(), AASDK.Log.lastFatal.toString())

        Map<String, Object> output = [:]

        output.put('exit_code', "1")
        output.put('FailureClassification', "Failed to Install ${ali.artifactIdAndVbp} on 123W10X64 and 2 others")
        output.put('Success', "false")
        output.put('EnumName', Constants.FATAL_MESSAGE.APPLAYER_INSTALL.id)
        output.put('FailureCategory', Constants.FATAL_MESSAGE.APPLAYER_INSTALL.fatalCategory.id)
        output.put('Affected_Systems', targets)
        output.put('Product_Name', ali.name)
        output.put('Artifact_ID', ali.artifactId)
        output.put('Product_Version', ali.artifactVBP)

        assertEquals(output.toString(), AASDK.Log.generateJobOutputJson(1).toString())
    }

    @Test
    void LastFatalAppItemMultipleTargetMachineItemTest() {
        AppLayerItem ali = new ApplicationItem(TestStructures.appLayerItemMock, TestStructures.singleElementMock)
        AppLayer appLayer = new AppLayer(AASDK)
        ArrayList<Machine> targets = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
        ArrayList<String> targetNames = new ArrayList<String>()
        targets.each { targetNames.add(it.name) }

        try {
            AASDK.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, ali, targets)
        } catch(Exception ignore) {
            AASDK.Log.Info("Caught the FATAL")
        }

        AASDK.Log.Info(AASDK.Log.lastFatal)
        assertEquals("Failed to Install ${ali.artifactIdAndVbp} on ${targetNames.first()} and ${targetNames.size()-1} others".toString(), AASDK.Log.lastFatal.toString())

        Map<String, Object> output = [:]

        output.put('exit_code', "1")
        output.put('FailureClassification', "Failed to Install ${ali.artifactIdAndVbp} on ${targetNames.first()} and ${targetNames.size()-1} others")
        output.put('Success', "false")
        output.put('EnumName', Constants.FATAL_MESSAGE.APPLAYER_INSTALL.id)
        output.put('FailureCategory', Constants.FATAL_MESSAGE.APPLAYER_INSTALL.fatalCategory.id)
        output.put('Affected_Systems', targetNames)
        output.put('Product_Name', ali.name)
        output.put('Artifact_ID', ali.artifactId)
        output.put('Product_Version', ali.artifactVBP)

        assertEquals(output.toString(), AASDK.Log.generateJobOutputJson(1).toString())
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void LastFatalAppItemSingleTargetTest() {
        AASDK.Log.fatalTargets = null
        AppLayerItem ali = new ApplicationItem(TestStructures.appLayerItemMock, TestStructures.singleElementMock)
        String targets = "123W10X64"

        try {
            AASDK.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, ali, targets)
        } catch(Exception ignore) {

        }

        AASDK.Log.Info(AASDK.Log.lastFatal)
        assertEquals("Failed to Install ${ali.artifactIdAndVbp} on 123W10X64".toString(), AASDK.Log.lastFatal.toString())

        Map<String, Object> output = [:]

        output.put('exit_code', "1")
        output.put('FailureClassification', "Failed to Install ${ali.artifactIdAndVbp} on 123W10X64")
        output.put('Success', "false")
        output.put('EnumName', Constants.FATAL_MESSAGE.APPLAYER_INSTALL.id)
        output.put('FailureCategory', Constants.FATAL_MESSAGE.APPLAYER_INSTALL.fatalCategory.id)
        //output.put('Affected_Systems', targets)
        output.put('Product_Name', ali.name)
        output.put('Artifact_ID', ali.artifactId)
        output.put('Product_Version', ali.artifactVBP)

        AASDK.Log.Info(output)
        AASDK.Log.Info(AASDK.Log.generateJobOutputJson(1))

        assertEquals(output.toString(), AASDK.Log.generateJobOutputJson(1).toString())
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void LastFatalNoAppItemNoTargetTest() {
        AASDK.Log.fatalTargets = null
        AASDK.Log.fatalItem = null

        try {
            AASDK.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL, "Stuff Failed")
        } catch(Exception ignore) {

        }

        AASDK.Log.Info(AASDK.Log.generateJobOutputJson(1))

        AASDK.Log.Info(AASDK.Log.lastFatal)
        assertEquals(AASDK.Log.lastFatal, "Failed to Install Stuff Failed on ")

        Map<String, Object> output = [:]

        output.put('exit_code', "1")
        output.put('FailureClassification', "Failed to Install Stuff Failed on ")
        output.put('Success', "false")
        output.put('EnumName', Constants.FATAL_MESSAGE.APPLAYER_INSTALL.id)
        output.put('FailureCategory', Constants.FATAL_MESSAGE.APPLAYER_INSTALL.fatalCategory.id)

        AASDK.Log.Info(output)
        AASDK.Log.Info(AASDK.Log.generateJobOutputJson(1))

        assertEquals(AASDK.Log.generateJobOutputJson(1), output)
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void LastFatalSuccessTest() {
        AASDK.Log.fatalTargets = null
        AASDK.Log.fatalItem = null

        try {
            AASDK.Log.Fatal(Constants.FATAL_MESSAGE.SUCCESS, "Stuff worked")
        } catch(Exception ignore) {

        }

        AASDK.Log.Info(AASDK.Log.generateJobOutputJson(1))

        AASDK.Log.Info(AASDK.Log.lastFatal)
        assertEquals(AASDK.Log.lastFatal, "Stuff worked")

        Map<String, Object> output = [:]

        output.put('exit_code', "0")
        output.put('FailureClassification', "Stuff worked")
        output.put('Success', "true")
        output.put('EnumName', Constants.FATAL_MESSAGE.SUCCESS.id)
        output.put('FailureCategory', Constants.FATAL_MESSAGE.SUCCESS.fatalCategory.id)

        AASDK.Log.Info(output)
        AASDK.Log.Info(AASDK.Log.generateJobOutputJson(0))

        assertEquals(AASDK.Log.generateJobOutputJson(0), output)
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    void LastFatalSuccessTestTwo() {
        AASDK.Log.fatalTargets = null
        AASDK.Log.fatalItem = null

        try {
            AASDK.Log.Success("Stuff worked with Success method")
        } catch(Exception ignore) {

        }

        AASDK.Log.Info(AASDK.Log.generateJobOutputJson(1))

        AASDK.Log.Info(AASDK.Log.lastFatal)
        assertEquals(AASDK.Log.lastFatal, "Stuff worked with Success method")

        Map<String, Object> output = [:]

        output.put('exit_code', "0")
        output.put('FailureClassification', "Stuff worked with Success method")
        output.put('Success', "true")
        output.put('EnumName', Constants.FATAL_MESSAGE.SUCCESS.id)
        output.put('FailureCategory', Constants.FATAL_MESSAGE.SUCCESS.fatalCategory.id)

        AASDK.Log.Info(output)
        AASDK.Log.Info(AASDK.Log.generateJobOutputJson(0))

        assertEquals(AASDK.Log.generateJobOutputJson(0), output)
    }

    // Logger.groovy
    @Test
    void LoggerTimingTest() {
        AASDK.Log.StartTiming("MyCallingMethod")
        Thread.sleep(1500)
        AASDK.Log.StopTiming("MyCallingMethod")
        long elapsed = AASDK.Log.GetElapsedTiming("MyCallingMethod")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 1500, acceptablePercentWindage), "Elapsed timing was not correct ${elapsed}ms")

        AASDK.Log.StopTiming("StopWithNoStart")
        Thread.sleep(500)
        assertTrue(AASDK.Log.GetElapsedTiming("StopWithNoStart") == 0L, "StopWithNoStart elapsed timing was not correct ${elapsed}ms")

        assertTrue(AASDK.Log.GetElapsedTiming("NoStartOrStop") == 0L, "NoStartOrStop elapsed timing was not correct ${elapsed}ms")
    }
    
    @SuppressWarnings("GroovyMissingReturnStatement")
    @Test
    void ThreadedLoggerTest() {
        ArrayList<Thread> testThreads = new ArrayList<Thread>()
        Thread aThread = Thread.start("INFO", {
            AASDK.Log.StartTiming("InfoThread")
            try {
                Thread.sleep(1500)
                AASDK.Log.Info("INFO Thread Order 1")
            } catch (Exception ignore) {

            } finally {
                AASDK.Log.StopTiming("InfoThread")
                AASDK.Log.syncLog()
            }
        })
        testThreads.add(aThread)

        aThread = Thread.start("DEBUG", {
            AASDK.Log.StartTiming("DebugThread")
            try {
                Thread.sleep(10500)
                AASDK.Log.Debug("DEBUG Thread Order 7")
            } catch (Exception ignore) {

            } finally {
                AASDK.Log.StopTiming("DebugThread")
                AASDK.Log.syncLog()
            }
        })
        testThreads.add(aThread)

        aThread = Thread.start("WARN", {
            AASDK.Log.StartTiming("WarnThread")
            try {
                Thread.sleep(4500)
                AASDK.Log.Warn("WARN Thread Order 3")
            } catch (Exception ignore) {

            } finally {
                AASDK.Log.StopTiming("WarnThread")
                AASDK.Log.syncLog()
            }
        })
        testThreads.add(aThread)

        aThread = Thread.start("ERROR", {
            AASDK.Log.StartTiming("ErrorThread")
            try {
                Thread.sleep(9000)
                AASDK.Log.Error("ERROR Thread Order 6")
            } catch (Exception ignore) {

            } finally {
                AASDK.Log.StopTiming("ErrorThread")
                AASDK.Log.syncLog()
            }
        })
        testThreads.add(aThread)

        aThread = Thread.start("TEST", {
            AASDK.Log.StartTiming("TestThread")
            try {
                Thread.sleep(6000)
                AASDK.Log.Test("TEST Thread Order 4")
            } catch (Exception ignore) {

            } finally {
                AASDK.Log.StopTiming("TestThread")
                AASDK.Log.syncLog()
            }
        })
        testThreads.add(aThread)

        aThread = Thread.start("TRACE", {
            AASDK.Log.StartTiming("TraceThread")
            try {
                Thread.sleep(3000)
                AASDK.Log.Trace("TRACE Thread Order 2")
            } catch (Exception ignore) {

            } finally {
                AASDK.Log.StopTiming("TraceThread")
                AASDK.Log.syncLog()
            }
        })
        testThreads.add(aThread)

        aThread = Thread.start("FATAL", {
            AASDK.Log.StartTiming("FatalThread")
            try {
                Thread.sleep(7500)
                AASDK.Log.Info("FATAL Thread Order 5 All Three Fatal Constructs")
                AASDK.Log.Fatal(new Tuple(Constants.FATAL_MESSAGE.UNKNOWN, "Tuple Function", "Target1"))
                ArrayList<Object> target = ["Target1", "Target2"]
                AASDK.Log.Fatal(Constants.FATAL_MESSAGE.UNKNOWN, "3 Object Param Function", target)
                AASDK.Log.Fatal(Constants.FATAL_MESSAGE.UNKNOWN, "3 String Param Function", "")
            } catch (Exception ignore) {

            } finally {
                AASDK.Log.StopTiming("FatalThread")
                AASDK.Log.syncLog()
            }
        })
        testThreads.add(aThread)

        testThreads.each {
            it.join()
        }

        long elapsed = AASDK.Log.GetElapsedTiming("InfoThread")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 1500, acceptablePercentWindage), "InfoThread timing was not correct: ${elapsed}ms")

        elapsed = AASDK.Log.GetElapsedTiming("DebugThread")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 10500, acceptablePercentWindage), "DebugThread timing was not correct: ${elapsed}ms")

        elapsed = AASDK.Log.GetElapsedTiming("WarnThread")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 4500, acceptablePercentWindage), "WarnThread timing was not correct: ${elapsed}ms")

        elapsed = AASDK.Log.GetElapsedTiming("ErrorThread")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 9000, acceptablePercentWindage), "ErrorThread timing was not correct: ${elapsed}ms")

        elapsed = AASDK.Log.GetElapsedTiming("TestThread")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 6000, acceptablePercentWindage), "TestThread timing was not correct: ${elapsed}ms")

        elapsed = AASDK.Log.GetElapsedTiming("TraceThread")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 3000, acceptablePercentWindage), "TraceThread timing was not correct: ${elapsed}ms")

        elapsed = AASDK.Log.GetElapsedTiming("FatalThread")
        assertTrue(AASDK.Helper.isValueWithinRangePercent(elapsed, 7500, acceptablePercentWindage), "FatalThread timing was not correct: ${elapsed}ms")

        // Open Log File
        File log = new File(AASDK.Log.getLogFileName())
        assertTrue(log.exists(), "Log file does not exist: ${log.name}")

        // Read through line by line
        ArrayList<String> results = new ArrayList<String>()
        log.eachLine { line ->
            // Parse out "XXXX Thread Order X" from log lines
            if ( line.contains("Thread Order")) {
                // Add the parsed values to an array
                results.add(line)
            }
        }

        // Make sure the Order values are in numerical order
        int order = 1
        results.each {
            if (it.contains("Order ${order}")) {
                order += 1
            } else {
                fail("Threaded log messages are in the wrong order")
            }
        }
    }

    @Test
    void validateExportedConfigsTest() {
        String configContents = new File(Config.joinPaths(System.getProperty('user.dir'), "configs", "mocks", "configExportunitmock1.json")).text
        CDA cda = new CDA(AASDK)
        assertTrue(cda.validateExportedConfigs(configContents))
    }

    @Test
    void validateExportedConfigsEmptyListTest() {
        String configContents = "[]"
        CDA cda = new CDA(AASDK)
        assertFalse(cda.validateExportedConfigs(configContents))
    }

    @Test
    void validateExportedConfigsEmptyStringTest() {
        String configContents = ""
        CDA cda = new CDA(AASDK)
        assertFalse(cda.validateExportedConfigs(configContents))
    }

    @Test
    void validateExportedConfigsNullStringTest() {
        String configContents = null
        CDA cda = new CDA(AASDK)
        assertFalse(cda.validateExportedConfigs(configContents))
    }

    @Test
    void validateExportedConfigsEmptyItemsTest() {
        String configContents = "[{},{}]"
        CDA cda = new CDA(AASDK)
        assertFalse(cda.validateExportedConfigs(configContents))
    }

    @Test
    void validateWriteBAXconfigTest() {
        CDA cda = new CDA(AASDK)
        cda.writeBAXconfig(Config.joinPaths("configs", "mocks"), Config.joinPaths("configs"))

        def xml = new XmlSlurper().parse(Config.joinPaths("configs", "BAX.exe.config"))

        xml.applicationSettings."BAX.Properties.Settings".setting.each {
            if (it.@name == "info1") {
                assertTrue(it.value == Credentials.recryptThings("${Credentials.decodeStuff(AASDK.Config.getThings())}@${AASDK.Config.getThatDomain()}"))
            }
            if (it.@name == "info2") {
                assertTrue(it.value == AASDK.Config.getStuff())
            }
        }
        try {
            new File(Config.joinPaths("configs", "BAX.exe.config")).delete()
        } catch(Exception ignore) {}
    }

    @Test
    void validateWriteResourceManagerConfigTest() {
        CDA cda = new CDA(AASDK)
        cda.writeRMConfig(Config.joinPaths("configs", "mocks"), Config.joinPaths("configs"))

        def xml = new XmlSlurper().parse(Config.joinPaths("configs", "ResourceManager.exe.config"))

        xml.userSettings."ResourceManager.Properties.Settings".setting.each {
            if (it.@name == "ScraperLocation") {
                assertTrue(it.value == "http://10.17.178.32:9098/caas/v1/")
            }
        }

        try {
            new File(Config.joinPaths("configs", "ResourceManager.exe.config")).delete()
        } catch(Exception ignore) {}
    }

    @Test
    void validateCreateJQMConfigTest() {
        Credential mockNTLMCred = new Credential("mockDomain", "mockHostname", "mockUsername", "mockPassword", "mockRootUser", "mockRootPass", "mockUrl")
        Credential mockTokenCred = new Credential("tokenDomain", null,"tokenUsername", "token", null, null, null)
        CDA cda = new CDA(AASDK)
        File fileFrom = new File(Config.joinPaths("configs", "mocks", "JQM.appsettings.json"))
        File fileTo = new File(Config.joinPaths("configs", "JQM.appsettings.json"))

        assertTrue(cda.writeJQMConfig(fileFrom, fileTo, "myJmsHost", "myDbMachine", mockNTLMCred, mockTokenCred), "writeJQMConfig")

        def jsonObject = new JsonSlurper().parse(fileTo)

        assertTrue(jsonObject["InteropToolUrl"] == "http://${AASDK.Config.getJmsHost()}:9089", "InteropToolUrl")
        assertTrue(jsonObject["ResourceManagerURL"] == "http://myJmsHost:9096/RM/v1.0", "ResourceManagerURL")

        assertTrue(jsonObject["EportalInfo"]["Location"] == AASDK.Config.getJmsHost(), "Location")
        assertTrue(jsonObject["EportalInfo"]["Info1"] == "mockUsername".bytes.encodeBase64().toString(), "Info1")
        assertTrue(jsonObject["EportalInfo"]["Info2"] == "mockPassword".bytes.encodeBase64().toString(), "Info2")
        assertTrue(jsonObject["EportalInfo"]["Info3"] == "mockDomain".bytes.encodeBase64().toString(), "Info3")
        assertTrue(jsonObject["EportalInfo"]["Info4"] == "tokenDomain".bytes.encodeBase64().toString(), "Info4")
        assertTrue(jsonObject["EportalInfo"]["Info5"] == "tokenUsername".bytes.encodeBase64().toString(), "Info5")
        assertTrue(jsonObject["EportalInfo"]["Info6"] == "token".bytes.encodeBase64().toString(), "Info6")

        assertTrue(jsonObject["DBInfo"]["Server"] == "myDbMachine", "Server")
        assertTrue(jsonObject["DBInfo"]["Database"] == "CDA", "Database")
        assertTrue(jsonObject["DBInfo"]["InfoKeyName"] == "jms_configs".bytes.encodeBase64().toString(), "InfoKeyName")

        try {
            fileTo.delete()
        } catch(Exception ignore) {}
    }

    @Test
    void validateDecryptorTest() {
        String encrytped = "xIS9XpQMm7f0cLoiXdZ+WD1pNbmlhC46RZd8HEBqNSA="
        String masterKey = "sOme*ShaREd*SecreT"
        String expectedValue = "something_I_Want_Encrypted"

        String decrypted = Decryptor.decrypt(masterKey, encrytped)

        assertTrue(decrypted == expectedValue)
    }

    @Test
    void validateGetDecryptedCredentialTest() {
        String encrytped = "FD7js7KyV/2Q4U0MaAMSuzkxv9hTypMsCpzuiPjlu7VbrZFQGXrPJH9l+Id07vvo4k1P6Y3IM8gExhiqpVIrdYiBizy/kwgzTZpzkmPUu/X1vZIxn1xeIJkSRV/Twmun7QKo9+kQEgOvy61YKq0+t4pOB7NJ95jAV2LM/+AlLGt00bVYsZYfzJOzI7fxuC2U"
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        Credential cred = Credentials.getDecryptedCredential("test", masterKey, encrytped)

        assertTrue(cred.username == "tester")
        assertTrue(cred.password == "12345")
        assertTrue(cred.domain == "my.domain")
    }

    @Test
    void validateGetDecryptedCredentialMissingTest() {
        String encrytped = "FD7js7KyV/2Q4U0MaAMSuzkxv9hTypMsCpzuiPjlu7VbrZFQGXrPJH9l+Id07vvo4k1P6Y3IM8gExhiqpVIrdYiBizy/kwgzTZpzkmPUu/X1vZIxn1xeIJkSRV/Twmun7QKo9+kQEgOvy61YKq0+t4pOB7NJ95jAV2LM/+AlLGt00bVYsZYfzJOzI7fxuC2U"
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        Credential cred = Credentials.getDecryptedCredential("nocreds", masterKey, encrytped)

        assertNull(cred)
    }

    @Test
    void validateGetDecryptedCredentialBadDataTest() {
        String encrytped = "FD7js7KyV/2Q4U0MaAMSuzkxv9hTypMsCpzuiPjlu7VbrZFQGXrPJH9l+Iy/kwgzTZpzkmPUu/X1vZIxn1xeIJkSRV/Twmun7QKo9+kQEgOvy61YKq0+t4pOB7NJ95jAV2LM/+AlLGt00bVYsZYfzJOzI7fxuC2U"
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        Credential cred = Credentials.getDecryptedCredential("test", masterKey, encrytped)

        assertNull(cred)
    }

    @Test
    void validateGetDecryptedDomainCredentialTest() {
        String encrytped = "FD7js7KyV/2Q4U0MaAMSuzkxv9hTypMsCpzuiPjlu7Xla/srO4ayEmqpOMh4Ku0vBolX8lgQc2CLqkvaQIGjHNKmyrXX14lEYBlG74s7ory2ykg0H/DvZEEhA0Xi7QF/quHNcqo9zLKUNQR6v7mzo8iDE5f8rIKuIoDXyX+rp/nxdxhRL809Iu7qScA4aUZfFtnmrkfamIfCu/3XOny2zoDYne+hXG0RJ3Wqk5SJ8wrhTfuCXnoSBrthObeXl8bcljWk+E5vstKj/JY089kC+VAnd5BMBTTmPCQaXGXNnNATNbid44TZYxhmiyt1VOuNom8TvnI8wqMxgrAvS5VGq6pnmGudkQpY0m+RWTvZG4ytce8B+dKIfbzsQENxImzmHCYDI6WZUA7vIg7HaONz9uFYNMOpNsb35vUgnQzETi7be8I47h3FfZICSGQKCYiy4uqmUJpBcwizgiZ+nZ9W4Pd1KA+hdd2tMLiFvUeJewaq+rhfZWv3V44/9OXFTQfeNtTZweE9uhQVWr8Eahs65a4UGCArgoyOo/qBLrKoHLJCBeADrWeyoYGzzd6xg5h7X9YkWLXK05+gEA9fdZjzAipUQV6VoEJgk77WA4Bkk1+aCYGDJWI5Gy3+8Z5Iyg4cFyQvEy5JM6Qysd9MpQd7iTWEi+swp8Z+URXCgk1kIaI="
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        Credential cred = Credentials.getDecryptedCredential("test", masterKey, encrytped)

        assertTrue(cred.username == "tester")
        assertTrue(cred.password == "12345")
        assertTrue(cred.domain == "my.domain")

        Credential domainCred = Credentials.getDecryptedDomainCredential("that.domain", masterKey, encrytped)

        assertTrue(domainCred.username == "tester2")
        assertTrue(domainCred.password == "edcba")
        assertTrue(domainCred.domain == "that.domain")

        Credential domainCred2 = Credentials.getDecryptedDomainCredential("this.domain", masterKey, encrytped)

        assertTrue(domainCred2.username == "tester1")
        assertTrue(domainCred2.password == "abcde")
        assertTrue(domainCred2.domain == "this.domain")
    }

    @Test
    void validateGetDecryptedDomainCredentialMissingTest() {
        String encrytped = "FD7js7KyV/2Q4U0MaAMSuzkxv9hTypMsCpzuiPjlu7Xla/srO4ayEmqpOMh4Ku0vBolX8lgQc2CLqkvaQIGjHNKmyrXX14lEYBlG74s7ory2ykg0H/DvZEEhA0Xi7QF/quHNcqo9zLKUNQR6v7mzo8iDE5f8rIKuIoDXyX+rp/nxdxhRL809Iu7qScA4aUZfFtnmrkfamIfCu/3XOny2zoDYne+hXG0RJ3Wqk5SJ8wrhTfuCXnoSBrthObeXl8bcljWk+E5vstKj/JY089kC+VAnd5BMBTTmPCQaXGXNnNATNbid44TZYxhmiyt1VOuNom8TvnI8wqMxgrAvS5VGq6pnmGudkQpY0m+RWTvZG4ytce8B+dKIfbzsQENxImzmHCYDI6WZUA7vIg7HaONz9uFYNMOpNsb35vUgnQzETi7be8I47h3FfZICSGQKCYiy4uqmUJpBcwizgiZ+nZ9W4Pd1KA+hdd2tMLiFvUeJewaq+rhfZWv3V44/9OXFTQfeNtTZweE9uhQVWr8Eahs65a4UGCArgoyOo/qBLrKoHLJCBeADrWeyoYGzzd6xg5h7X9YkWLXK05+gEA9fdZjzAipUQV6VoEJgk77WA4Bkk1+aCYGDJWI5Gy3+8Z5Iyg4cFyQvEy5JM6Qysd9MpQd7iTWEi+swp8Z+URXCgk1kIaI="
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        Credential domainCred2 = Credentials.getDecryptedDomainCredential("some.domain", masterKey, encrytped)

        assertNull(domainCred2)
    }

    @Test
    void validateGetDecryptedDomainCredentialBadDataTest() {
        String encrytped = "FD7js7KyV/2Q4U0MaAMSuzkxv9hTypMsCpzuiPjlu7Xla/srO4alG74s7ory2ykg0H/DvZEEhA0Xi7QF/quHNcqo9zLKUNQR6v7mzo8iDE5f8rIKuIoDXyX+rp/nxdxhRL809Iu7qScA4aUZfFtnmrkfamIfCu/3XOny2zoDYne+hXG0RJ3Wqk5SJ8wrhTfuCXnoSBrthObeXl8bcljWk+E5vstKj/JY089kC+VAnd5BMBTTmPCQaXGXNnNATNbid44TZYxhmiyt1VOuNom8TvnI8wqMxgrAvS5VGq6pnmGudkQpY0m+RWTvZG4ytce8B+dKIfbzsQENxImzmHCYDI6WZUA7vIg7HaONz9uFYNMOpNsb35vUgnQzETi7be8I47h3FfZICSGQKCYiy4uqmUJpBcwizgiZ+nZ9W4Pd1KA+hdd2tMLiFvUeJewaq+rhfZWv3V44/9OXFTQfeNtTZweE9uhQVWr8Eahs65a4UGCArgoyOo/qBLrKoHLJCBeADrWeyoYGzzd6xg5h7X9YkWLXK05+gEA9fdZjzAipUQV6VoEJgk77WA4Bkk1+aCYGDJWI5Gy3+8Z5Iyg4cFyQvEy5JM6Qysd9MpQd7iTWEi+swp8Z+URXCgk1kIaI="
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        Credential domainCred2 = Credentials.getDecryptedDomainCredential("this.domain", masterKey, encrytped)

        assertNull(domainCred2)
    }

    @Test
    void validateGetConnectionString() {
        String encrytped = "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"
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        String ePortalConnectionString = Credentials.getConnectionString("cdaportal_cdaoncda", masterKey, encrytped)
        String expectedePortalConnectionString = "Data Source=POD_NUMcdasqlv2.beaqa.lab;Initial Catalog=CDA;Integrated Security=False;User ID=ePortalUser;Password=a;MultipleActiveResultSets=True"
        assertTrue(ePortalConnectionString == expectedePortalConnectionString)
    }

    @Test
    void validateGetConnectionStringBadData() {
        String encrytped = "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"
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        String ePortalConnectionString = Credentials.getConnectionString("cdaportal_cdaoncda", masterKey, encrytped)

        assertNull(ePortalConnectionString)
    }

    @Test
    void validateGetDecryptedItem() {
        String encrytped = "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"
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        HashMap appSettingsMap = Credentials.getDecryptedItem("cdaPortal_appSettings", masterKey, encrytped)

        assertTrue(appSettingsMap.containsKey("MFELDAPUserName"))
        assertTrue(appSettingsMap.get("MFELDAPUserName") == "ghesvcacct-cda")
    }

    @Test
    void validateCDAGetConnectionString() {
        String encrytped = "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"
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        String ePortalConnectionString = new CDA(AASDK).getConnectionString("cdaportal_cdaoncda", masterKey, encrytped)
        String expectedePortalConnectionString = "Data Source=MOCcdasqlv2.${Constants.CDAonCDADomain};Initial Catalog=CDA;Integrated Security=False;User ID=ePortalUser;Password=a;MultipleActiveResultSets=True"
        assertTrue(ePortalConnectionString == expectedePortalConnectionString)
    }

    @Test
    void validateCDAgetSetParameters() {
        String encrytped = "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"
        String masterKey = "YmlyZGlzdGhld29yZDEyMw=="

        HashMap appSettingsMap = new CDA(AASDK).getSetParameters("cdaPortal_appSettings", masterKey, encrytped)

        assertTrue(appSettingsMap.containsKey("MFELDAPUserName"))
        assertTrue(appSettingsMap.get("MFELDAPUserName") == "ghesvcacct-cda")
    }
}
