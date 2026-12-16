package com.mcafee.mis.aasdk.test

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertTrue
import static org.junit.jupiter.api.Assertions.assertNull

class HelperTest extends TestBase {
    OSLayer osLayer = null
    HelperTest(Core aasdk) {
        super(aasdk)
        this.osLayer = new OSLayer(aasdk)
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock1.json"))
    }

    @Test
    public void testCompareVersions() {
        /* AUTOMATIOO-7985
        ArrayList<AppLayerItem> extensions = new ArrayList<AppLayerItem>()
        extensions.add(AASDK.Config.getExtensionsByName("EPOAGENTMETA")[0]) //version=5.0.3.141
        extensions.add(AASDK.Config.getExtensionsByName("EPOAGENTMETA")[1]) //version=5.0.5.848
        extensions.add(AASDK.Config.getExtensionsByName("EPOAGENTMETA")[2]) //version=5.0.5.131
        boolean result
        result = AASDK.Helper.compareVersions(extensions[0].version, extensions[2].version)
        AASDK.Log.Info("Comparing versions: ${extensions[0].version} and ${extensions[2].version} returned ${result}")
        assertTrue(result)
        result = AASDK.Helper.compareVersions(extensions[2].version, extensions[0].version)
        AASDK.Log.Info("Comparing versions: ${extensions[2].version} and ${extensions[0].version} returned ${result}")
        assertFalse(result)
        result = AASDK.Helper.compareVersions(extensions[1].version, extensions[1].version)
        AASDK.Log.Info("Comparing versions: ${extensions[1].version} and ${extensions[1].version} returned ${result}")
        assertFalse(result)
        result = AASDK.Helper.compareVersions(extensions[2].version, extensions[1].version)
        AASDK.Log.Info("Comparing versions: ${extensions[2].version} and ${extensions[1].version} returned ${result}")
        assertTrue(result)
        */
        boolean result = AASDK.Helper.compareVersions("5.0.5", "5.0.5.1")
        AASDK.Log.Info("Comparing versions: 5.0.5 and 5.0.5.1 returned ${result}")
        assertTrue(result)
        result = AASDK.Helper.compareVersions("5.0.5.1.2", "5.0.5.1")
        AASDK.Log.Info("Comparing versions: 5.0.5.1.2 and 5.0.5.1 returned ${result}")
        assertFalse(result)
        result = AASDK.Helper.compareVersions("5.0.ver.1.2", "5.0.5")
        AASDK.Log.Info("Comparing versions: 5.0.ver.1.2 and 5.0.5 returned ${result}")
        assertFalse(result)
    }

    @Test
    public void testSortedVersions() {
        List<String> result
        result = AASDK.Helper.sortedVersions(["2.0.0.0", "2.0.0.1", "2.0.0.2"])
        assert result == ["2.0.0.0", "2.0.0.1", "2.0.0.2"]
        result = AASDK.Helper.sortedVersions(["2.0.0.blah", "2.0.0.174", "2.0.0"])
        assert result == ["2.0.0", "2.0.0.174", "2.0.0.blah"]
    }
    
    @Test
    public void testMostrecentVersion() {
        String result
        result = AASDK.Helper.mostrecentVersion(AASDK.Helper.sortedVersions(["2.0.0.177", "2.0.0.174", "2.0.0"]), "2.0.0.176")
        assert result == "2.0.0.174.json"
        result = AASDK.Helper.mostrecentVersion(AASDK.Helper.sortedVersions(["2.0.0.177", "2.0.0.174", "2.0.0"]), "2.0.0.177")
        assert result == "2.0.0.177.json"
        result = AASDK.Helper.mostrecentVersion(AASDK.Helper.sortedVersions(["2.0.0.174", "2.0.0"]), "2.0.0.173")
        assert result == "2.0.0.json"
        result = AASDK.Helper.mostrecentVersion(AASDK.Helper.sortedVersions(["2.0.0.blah", "2.0.0.174"]), "2.0.0.173")
        assertNull result
        result = AASDK.Helper.mostrecentVersion(AASDK.Helper.sortedVersions(["2.0.0.174"]), "2.0.0.175")
        assert result == "2.0.0.174.json"
        result = AASDK.Helper.mostrecentVersion(AASDK.Helper.sortedVersions(["2.0.0.174", "2.0.0"]), "2.0.0.177")
        assert result == "2.0.0.174.json"
        result = AASDK.Helper.mostrecentVersion(AASDK.Helper.sortedVersions(["2.0.0.blah", "2.0.0.174", "2.0.0"]), "2.0.0.177")
        assert result == "2.0.0.174.json"
        result = AASDK.Helper.mostrecentVersion(AASDK.Helper.sortedVersions(["2.0.0.blah"]), "2.0.0.177")
        assertNull result
    }
    
    static String randomSeparators() {
        String toRet = ""
        // Between 1 and 10
        int maxRand = Math.abs(new Random().nextInt() % 10) + 1
        for(int x = 1; x <= maxRand; x++) {
            if(Math.abs(new Random().nextInt() % 11) % 2) {
                toRet += "\\"
            } else {
                toRet += "/"
            }
        }
        return toRet
    }

    @Test
    public void sanitizeRemotePathTest() {
        String alphabet = "abcdefghijklmnopqrstuvwxyz"

        String prefix = (Math.abs(new Random().nextInt() % 11) % 2) ? "http:" : "https:"
        String input = prefix
        String expected = prefix + "//a/b/c/d/e/f/g/h/i/j/k/l/m/n/o/p/q/r/s/t/u/v/w/x/y/z"
        for(int x = 0; x < alphabet.size(); x++) {
            input += randomSeparators()
            input += alphabet.charAt(x)
        }
        AASDK.Log.Info("Input to sanitizeRemotePath: ${input}")
        String sanitized = AASDK.Helper.sanitizeRemotePath(input)
        //println sanitized
        assertEquals(expected, sanitized)


        prefix = randomSeparators() + "a.b.com"
        int random = Math.abs(new Random().nextInt() % 13)
        if(random % 3 == 1) {
            prefix = "file:" + prefix
        } else if(random % 3 == 2) {
            prefix = "smb:" + prefix
        }

        input = prefix
        expected = "\\\\a.b.com\\d\\e\\f\\g\\h\\i\\j\\k\\l\\m\\n\\o\\p\\q\\r\\s\\t\\"
        expected += "u\\v\\w\\x\\y\\z"
        for(int x = 3; x < alphabet.size(); x++) {
            input += randomSeparators()
            input += alphabet.charAt(x)
        }
        AASDK.Log.Info("Input to sanitizeRemotePath: ${input}")
        sanitized = AASDK.Helper.sanitizeRemotePath(input)
        //println sanitized
        assertEquals(expected, sanitized)
    }

    @Test
    public void isValueWithinRangeTest() {
        assertTrue(AASDK.Helper.isValueWithinRange(100, 100, 0))
        assertFalse(AASDK.Helper.isValueWithinRange(100, 100, -1))

        assertTrue(AASDK.Helper.isValueWithinRange(95, 100, 5))
        assertTrue(AASDK.Helper.isValueWithinRange(105, 100, 5))

        assertFalse(AASDK.Helper.isValueWithinRange(94, 100, 5))
        assertFalse(AASDK.Helper.isValueWithinRange(106, 100, 5))
    }

    @Test
    public void testGetDefaultEpoInstallParams() {
        Credential mfsCreds = new Credential("", "", "admin", "1234", "", "", "")
        Credential databaseCreds = new Credential("", "", "sa", "4321", "", "", "")
        ArrayList<Machine> ePOMachines = osLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
        ArrayList<Machine> dbMachines = osLayer.getMachinesByRole(Constants.ROLE_TYPE.DATABASE)
        AASDK.Config.credentialObjects = null
        AASDK.Config.credentialsMasterKey = null

        String expectedEpoInstallParams = "/qb MFSADMINUSERNAME_UE=admin MFSADMINPASSWORD_UE=1234 MFSADMINVERIFYPASSWORD_UE=1234 MFSDATABASESERVERNAME=MOCSQL.cda.bea.lab MFSDATABASEPORT=1433 MFSDATABASENAME=EPO_MOCEPO MFSDATABASEAUTHENTICATION=2 MFSDATABASEUSERNAME_UE=sa MFSDATABASEPASSWORD_UE=4321 SQLUDPPORTISENABLED=0 AGENTPORT=80 PREVIOUSTOMCATSERVICENAME=MCAFEETOMCATSRV200 IGNOREPROPINI=1 LICENSEKEY=X2UPX-RGW7T-XFWJS-6SUE5-EP6RM SKIPAUTOPRODINST=1 "
        String epoInstallParams = AASDK.Helper.getDefaultEpoInstallParams(AASDK.Config, mfsCreds, dbMachines.get(0), ePOMachines.get(0), AASDK.Config.getePOLicense(), databaseCreds)
        AASDK.Log.Trace("epoInstallParams returned: \"${epoInstallParams}\"")
        assertEquals(expectedEpoInstallParams, epoInstallParams)
    }

    @Test
    public void testGetDefaultEpoInstallParamsUseNtAuth() {
        Credential mfsCreds = new Credential("", "", "admin", "1234", "", "", "")
        Credential databaseCreds = new Credential("somedomain", "", "sa", "4321", "", "", "")
        ArrayList<Machine> ePOMachines = osLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
        ArrayList<Machine> dbMachines = osLayer.getMachinesByRole(Constants.ROLE_TYPE.DATABASE)
        AASDK.Config.credentialObjects = null
        AASDK.Config.credentialsMasterKey = null

        String expectedEpoInstallParams = "/qb MFSADMINUSERNAME_UE=admin MFSADMINPASSWORD_UE=1234 MFSADMINVERIFYPASSWORD_UE=1234 MFSDATABASESERVERNAME=MOCSQL.cda.bea.lab MFSDATABASEPORT=1433 MFSDATABASENAME=EPO_MOCEPO MFSDATABASEAUTHENTICATION=1 MFSDATABASEDOMAIN=somedomain MFSDATABASEUSERNAME_UE=sa MFSDATABASEPASSWORD_UE=4321 SQLUDPPORTISENABLED=0 AGENTPORT=80 PREVIOUSTOMCATSERVICENAME=MCAFEETOMCATSRV200 IGNOREPROPINI=1 LICENSEKEY=X2UPX-RGW7T-XFWJS-6SUE5-EP6RM SKIPAUTOPRODINST=1 "
        String epoInstallParams = AASDK.Helper.getDefaultEpoInstallParams(AASDK.Config, mfsCreds, dbMachines.get(0), ePOMachines.get(0), AASDK.Config.getePOLicense(), databaseCreds, true)
        AASDK.Log.Trace("epoInstallParams returned: \"${epoInstallParams}\"")
        assertEquals(expectedEpoInstallParams, epoInstallParams)
    }

    @Test
    public void testGetDefaultEpoInstallParamsNullMachines() {
        Credential mfsCreds = new Credential("", "", "admin", "1234", "", "", "")
        ArrayList<Machine> ePOMachines = new ArrayList<Machine>()
        ArrayList<Machine> dbMachines = new ArrayList<Machine>()

        String expectedEpoInstallParams = ""
        String epoInstallParams = AASDK.Helper.getDefaultEpoInstallParams(AASDK.Config, mfsCreds, dbMachines[0], ePOMachines[0], AASDK.Config.getePOLicense())
        AASDK.Log.Trace("epoInstallParams returned: \"${epoInstallParams}\"")
        assertEquals(expectedEpoInstallParams, epoInstallParams)

        epoInstallParams = ""
        if(!ePOMachines.isEmpty() && !dbMachines.isEmpty()) {
            epoInstallParams = AASDK.Helper.getDefaultEpoInstallParams(AASDK.Config, mfsCreds, dbMachines.get(0), ePOMachines.get(0), AASDK.Config.getePOLicense())
        }
        AASDK.Log.Trace("epoInstallParams returned: \"${epoInstallParams}\"")
        assertEquals(expectedEpoInstallParams, epoInstallParams)
    }

    @Test
    public void getTintriAuthenticationPayloadTest() {
        String actualPayload = AASDK.Helper.getTintriAuthenticationPayload("asdf", "qwerty")
        String expectePayload = '''{
    "newPassword": null,
    "password": "qwerty",
    "roles": null,
    "typeId": "com.tintri.api.rest.vcommon.dto.rbac.RestApiCredentials",
    "username": "asdf"
}'''
        assertEquals(expectePayload, actualPayload, "Tintri Auth Payload was wrong")
    }

    @Test
    public void getTintriClonePayloadFromSnapshotTest() {
        String actualCloneFromSnapshotPayload = AASDK.Helper.getTintriClonePayload(false, "my_snap_id", "datastore.fq.dn.com", "somePrefix", "data.ceneter.fq.dn", "cluster-ref", "folder-ref")
        String expecteCloneFromSnapshotPayload = '''{
    "consistency": "CRASH_CONSISTENT",
    "count": 1,
    "snapshotId": "my_snap_id",
    "typeId": "com.tintri.api.rest.v310.dto.domain.beans.vm.VirtualMachineCloneSpec",
    "vmware": {
        "cloneVmName": "somePrefix",
        "datastoreName": "datastore",
        "folderMoref": "folder-ref",
        "hostClusterMoref": "cluster-ref",
        "typeId": "com.tintri.api.rest.v310.dto.domain.beans.vm.VirtualMachineCloneSpec$VMwareCloneInfo",
        "vCenterName": "data.ceneter.fq.dn"
    }
}'''
        assertEquals(expecteCloneFromSnapshotPayload, actualCloneFromSnapshotPayload, "Tintri Clone From Snapshot Payload was wrong")
    }

    @Test
    public void getTintriClonePayloadFromVmTest() {
        String actualCloneFromVmPayload = AASDK.Helper.getTintriClonePayload(true, "my_vm_id", "datastore.fq.dn.com", "somePrefix", "data.ceneter.fq.dn", "cluster-ref", "folder-ref")
        String expecteCloneFromVmPayload = '''{
    "consistency": "CRASH_CONSISTENT",
    "count": 1,
    "typeId": "com.tintri.api.rest.v310.dto.domain.beans.vm.VirtualMachineCloneSpec",
    "vmId": "my_vm_id",
    "vmware": {
        "cloneVmName": "somePrefix",
        "datastoreName": "datastore",
        "folderMoref": "folder-ref",
        "hostClusterMoref": "cluster-ref",
        "typeId": "com.tintri.api.rest.v310.dto.domain.beans.vm.VirtualMachineCloneSpec$VMwareCloneInfo",
        "vCenterName": "data.ceneter.fq.dn"
    }
}'''
        assertEquals(expecteCloneFromVmPayload, actualCloneFromVmPayload, "Tintri Clone From VM Payload was wrong")
    }

    @Test
    public void getTintriSnapshotCreationPayloadTest() {
        ArrayList<String> guids = new ArrayList<String>()
        guids.add("asdf")
        guids.add("qwerty")
        guids.add("dvorak")
        String actualPayload = AASDK.Helper.getTintriSnapshotCreationPayload(guids, "snapshot_name")
        String expectePayload = '''[
    {
        "consistency": "CRASH_CONSISTENT",
        "snapshotName": "snapshot_name",
        "sourceVmTintriUUID": "asdf",
        "typeId": "com.tintri.api.rest.v310.dto.domain.beans.snapshot.SnapshotSpec"
    },
    {
        "consistency": "CRASH_CONSISTENT",
        "snapshotName": "snapshot_name",
        "sourceVmTintriUUID": "qwerty",
        "typeId": "com.tintri.api.rest.v310.dto.domain.beans.snapshot.SnapshotSpec"
    },
    {
        "consistency": "CRASH_CONSISTENT",
        "snapshotName": "snapshot_name",
        "sourceVmTintriUUID": "dvorak",
        "typeId": "com.tintri.api.rest.v310.dto.domain.beans.snapshot.SnapshotSpec"
    }
]'''
        AASDK.Log.Trace("Actual: ${actualPayload}")
        AASDK.Log.Trace("Expected: ${expectePayload}")
        assertEquals(expectePayload, actualPayload, "Tintri Snapshot Creation Payload was wrong")
    }

    @Test
    public void sanitizePathForRemoteMachineTest() {
            String input = "c:\\cda_upgrade_backup\\ResourceManager_upgrade_backup\\"
            String expected = "c:\\cda_upgrade_backup\\ResourceManager_upgrade_backup"
            AASDK.Log.Info("Input to sanitizePathForRemoteMachine: ${input}")
            String sanitized = AASDK.Helper.sanitizePathForRemoteMachine(input, Constants.OSTYPE.WINDOWS)
            //println sanitized
            assertEquals(expected, sanitized)
    }


    @Test
    public void testGetSleepIntervalEx() {
        long endTime = System.currentTimeMillis() + Constants.secondsToMilliseonds(60)
        long sleepInt = AASDK.Helper.getSleepIntervalEx(endTime, 1, 5000, 10)
        assertEquals(5000, sleepInt, "getSleepIntervalEx maxValue not working")

        endTime = System.currentTimeMillis() + Constants.secondsToMilliseonds(60)
        sleepInt = AASDK.Helper.getSleepIntervalEx(endTime, 9999, 5000, 10)
        assertEquals(9999, sleepInt, "getSleepIntervalEx minValue not working")

        long expectedMs = 20000
        endTime = System.currentTimeMillis() + Constants.secondsToMilliseonds(300)
        sleepInt = AASDK.Helper.getSleepIntervalEx(endTime)
        assertTrue(AASDK.Helper.isValueWithinRangePercent(sleepInt, expectedMs, 5), "getSleepIntervalEx defaults not working: ${sleepInt}ms but expected ${expectedMs}ms")
    }

    @Test
    public void testFatalOnDenyName() {
        String denyListAsStr = Constants.podPrefixDenyList.toString()
        assertEquals("[CDA, PDS, LVS, EDE]", Constants.podPrefixDenyList.toString())

        // No-op when provided name is null
        AASDK.Helper.fatalOnDenyName(null)

        AASDK.Log.lastFatal = null
        try {
            AASDK.Helper.fatalOnDenyName("CDAAPPSTGE001", "myNameType")
        } catch(Exception ignore) {
            AASDK.Log.Trace(AASDK.Log.lastFatal)
        }
        // The trailing space is important here.
        assertEquals("Failed to delete the POD. Cannot delete CDAAPPSTGE001 myNameType because it starts with [CDA, PDS, LVS, EDE] ", AASDK.Log.lastFatal)

        AASDK.Log.lastFatal = null
        try {
            AASDK.Helper.fatalOnDenyName("LVS-SomeMachine")
        } catch(Exception ignore) {
            AASDK.Log.Trace(AASDK.Log.lastFatal)
        }
        // The trailing space is important here.
        assertEquals("Failed to delete the POD. Cannot delete LVS-SomeMachine machine because it starts with [CDA, PDS, LVS, EDE] ", AASDK.Log.lastFatal)

        AASDK.Log.lastFatal = null
        try {
            AASDK.Helper.fatalOnDenyName("PDS-SomeFolder", "folder")
        } catch(Exception ignore) {
            AASDK.Log.Trace(AASDK.Log.lastFatal)
        }
        // The trailing space is important here.
        assertEquals("Failed to delete the POD. Cannot delete PDS-SomeFolder folder because it starts with [CDA, PDS, LVS, EDE] ", AASDK.Log.lastFatal)

        AASDK.Log.lastFatal = null
        try {
            AASDK.Helper.fatalOnDenyName("PDS-SomeFolder", "folder")
        } catch(Exception ignore) {
            AASDK.Log.Trace(AASDK.Log.lastFatal)
        }
        // The trailing space is important here.
        assertEquals("Failed to delete the POD. Cannot delete PDS-SomeFolder folder because it starts with [CDA, PDS, LVS, EDE] ", AASDK.Log.lastFatal)

        AASDK.Log.lastFatal = null
        try {
            AASDK.Helper.fatalOnDenyName("AAAMyVM")
        } catch(Exception ignore) {
            // We should not be throwing an Exception... so if we do then fail the test.
            assertFalse(true)
        }
        // Clean up before we leave
        AASDK.Log.lastFatal = null
    }

    @Test
    public void removeMvEpoMachine() {
        Credential creds = new Credential("mydomain", "", "user1", "pass1", "root", "rootpass")
        ArrayList<MachineData> machines = new ArrayList<MachineData>()
        machines.add(new MachineData("myhost", "192.0.0.100", null, creds, "Windows", false, 3, Constants.ROLE_TYPE.CLIENT, "12345", Constants.OSLANGUAGE.ENGLISH, Constants.IPSTACK.IPv4))
        machines.add(new MachineData("myhost", "192.0.0.100", null, creds, "Windows", false, 3, Constants.ROLE_TYPE.MVISION_EPO, "12345", Constants.OSLANGUAGE.ENGLISH, Constants.IPSTACK.IPv4))
        machines.add(new MachineData("myhost", "192.0.0.100", null, creds, "Windows", false, 3, Constants.ROLE_TYPE.EPO, "12345", Constants.OSLANGUAGE.ENGLISH, Constants.IPSTACK.IPv4))

        machines = AASDK.Helper.removeMvEpoMachine(machines)
        assertEquals(2, machines.size())
        assertEquals(0, machines.findAll({it.getRole() == Constants.ROLE_TYPE.MVISION_EPO}).size())
    }
}
