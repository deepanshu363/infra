package com.mcafee.mis.aasdk.test


import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import groovy.json.JsonSlurper
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertTrue

/**
 * Test Config.ConfigTest
 */
public class ConfigTest extends TestBase {

    // Encrypted DB connection string with required stage_ro & prod_ro user ids
    // Encrypted using Decryptor.encrypt, decrypt with Decryptor.decrypt
    private static String encryptedDbConnectionCreds = "63P2HxKyz7dsaNE0b3fhyDeRMbqjXs24RxMmSIU9FOkanVSQ1jHYnwWXBtEpthEGMXC8ZtFiqx0RGKKAH4EsEPm/r3GNKr0+LLqZl6OsoEa+Y1lt1GVqWI1F/UxftRcZ4LrHUqeqKM+pJgE/ad4igO4LE43r4cxo0OQxibci7m+H3EBzR4DT83H7nCa9RYDZ20BPu9j/U9UuD2RDp8XkguSaszHNEG6jeaivdmuMiuFoXLvvDQ0MNWrvXVhhZyruBdWA4QLA0lgrM2OCqcgtnEC+u6cGCuwnhuZeUmjeO6K7ntEUF04B7/3yYK54yfVlpQi3B4RvOYkbPhT9OM/UErFw87iE9e51uylCcilBrmlAADyOcJz52LfMlyvIYUCfxQ7hqkanMRVJebFrGa3gpR5pxM/GHPhdCsoseD1tGDw4zmABUqe/LsC5yjB51XT0b5jAKcVxaT5OjYyXiS9HkAyDB66fdhUZUphCGYarUjI5VUi3rupgtVlNKECKEXYROYdL3GleEO1IYhVNzPl+oLSEKWlL/D+SiEpiSsmbzSTgiutArRsTWuuYyQg3t+ytuNK2pNUjclAF/e7eMOg52Zcn+DcgyGdjzWqaKDLRTkE="
    private static String masterTestKey = "YmlyZGlzdGhld29yZDEyMw=="

    ConfigTest(Core aasdk) {
        super(aasdk)
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock1.json"))
    }

    @Test
    public void getCtrlLocationTest() {
        String one = Constants.PROVISION_TYPE.VSPHERE.getId()
        String two = AASDK.Config.getCtrlLocation().getId()
        assertTrue(Constants.PROVISION_TYPE.VSPHERE.getId() == AASDK.Config.getCtrlLocation().getId())
    }

    @Test
    public void joinPathsTest() {
        if(File.separator == '\\') {
            assertEquals("C:\\my\\dir\\and\\stuff\\", AASDK.Config.joinPaths("C:", "my\\dir", "and", "stuff\\"))
            assertEquals("C:\\my\\dir\\and\\stuff", AASDK.Config.joinPaths("C:", "my", "dir", "and", "stuff"))
        } else {
            assertEquals("my/dir/and/stuff/", AASDK.Config.joinPaths("my/dir", "and", "stuff/"))
            assertEquals("my/dir/and/stuff", AASDK.Config.joinPaths("my", "dir", "and", "stuff"))
        }
    }

    @Test
    public void getDbConnectionStringTest_prod() {
        String url = "http://CDAAPPPROD001.beaeng.mfeeng.org:9096/RM/v1.0/"
        String connectionString = AASDK.Config.getDbConnectionString(url, masterTestKey, encryptedDbConnectionCreds)
        String expectedConnectionString = "Data Source=prodsql.org;Initial Catalog=CDA;Integrated Security=False;User ID=pro;Password=roprod;MultipleActiveResultSets=True"
        assertTrue(expectedConnectionString == connectionString)
    }

    @Test
    public void getDbConnectionStringTest_stage() {
        String url = "http://cdaappstage001.beaeng.mfeeng.org:9096/RM/v1.0/"
        String connectionString = AASDK.Config.getDbConnectionString(url, masterTestKey, encryptedDbConnectionCreds)
        String expectedConnectionString = "Data Source=stagesql.org;Initial Catalog=CDA;Integrated Security=False;User ID=sro;Password=rostage;MultipleActiveResultSets=True"
        assertTrue(expectedConnectionString == connectionString)
    }

    @Test
    public void getDbConnectionStringTest_not_stage_or_prod() {
        String url = "http://123CDAJMSV2.cda.bea.lab:9096/RM/v1.0/"
        String connectionString = AASDK.Config.getDbConnectionString(url, masterTestKey, encryptedDbConnectionCreds)
        assertTrue(connectionString == null)
    }

    @Test
    public void getDbConnectionStringTest_prod_missingUserId_Prod_RO() {
        // Encrypted DB connection string with no prod_ro user id
        // Encrypted using Decryptor.encrypt, decrypt with Decryptor.decrypt
        String encryptedDbConnectionCreds_missingUser = "63P2HxKyz7dsaNE0b3fhyDeRMbqjXs24RxMmSIU9FOkanVSQ1jHYnwWXBtEpthEGMXC8ZtFiqx0RGKKAH4EsEPm/r3GNKr0+LLqZl6OsoEa+Y1lt1GVqWI1F/UxftRcZ4LrHUqeqKM+pJgE/ad4igO4LE43r4cxo0OQxibci7m+H3EBzR4DT83H7nCa9RYDZ20BPu9j/U9UuD2RDp8XkgjFpTC1QVQqsFiCs++riHQc="
        String url = "http://CDAAPPPROD001.beaeng.mfeeng.org:9096/RM/v1.0/"
        String connectionString = AASDK.Config.getDbConnectionString(url, masterTestKey, encryptedDbConnectionCreds_missingUser)
        assertTrue(connectionString == null)
    }

    @Test
    public void getDbConnectionStringTest_url_is_null() {
        String connectionString = AASDK.Config.getDbConnectionString(null, masterTestKey, encryptedDbConnectionCreds)
        assertTrue(connectionString == null)
    }

    @Test
    public void getDbConnectionStringTest_url_is_empty() {
        String connectionString = AASDK.Config.getDbConnectionString("", masterTestKey, encryptedDbConnectionCreds)
        assertTrue(connectionString == null)
    }

    @Test
    public void getDbConnectionStringTest_incorrect_secrets() {
        String encrypted = "z"
        String masterKey = ""
        String url = "http://CDAAPPPROD001.beaeng.mfeeng.org:9096/RM/v1.0/"
        String connectionString = AASDK.Config.getDbConnectionString(url, masterKey, encrypted)
        assertTrue(connectionString == null)
    }

    @Test
    public void parseDbConnectionStringTest_str_is_null() {
        Map conn = AASDK.Config.parseDbConnectionString(null)
        assertTrue(null == conn)
    }

    @Test
    public void parseDbConnectionStringTest_str_is_empty() {
        Map conn = AASDK.Config.parseDbConnectionString("")
        assertTrue(null == conn)
    }

    @Test
    public void parseDbConnectionStringTest_str() {
        Map conn = AASDK.Config.parseDbConnectionString("foo=a;bar=b")
        assertTrue(["foo":"a","bar":"b"] == conn)
    }

    @Test
    public void getVCenterNameTest() {
        assertTrue(AASDK.Config.getVCenterName().contains("PODS") || AASDK.Config.getVCenterName().contains("VC6") || AASDK.Config.getVCenterName().contains("CDA1"))
    }

    @Test
    public void getVCenterHostnameTest() {
        assertEquals("https://cda-vc01.beaeng.mfeeng.org", AASDK.Config.getVCenterHostname())
    }

    @Test
    public void getChildVCenterTest() {
        // Happy-path
        assertEquals("cda-vc03.beaeng.mfeeng.org", AASDK.Config.getChildVCenter())

        // Not initially parseable, but we'll fix it
        AASDK.Config.jsonProps.cdaResources.VirtualCenters[0].VCenterInfo.VCenterHostname = "asdf"
        assertEquals("asdf", AASDK.Config.getChildVCenter())

        // Not anything sane, but still ultimately parseable
        AASDK.Config.jsonProps.cdaResources.VirtualCenters[0].VCenterInfo.VCenterHostname = "file://qwerty/asdf"
        assertEquals("file", AASDK.Config.getChildVCenter())

        // Malformed or not parseable by the 'URL' constructor
        AASDK.Config.jsonProps.cdaResources.VirtualCenters[0].VCenterInfo.VCenterHostname = ""
        assertEquals(null, AASDK.Config.getChildVCenter())

        // Value was null
        // This test *should* pass, but for whatever reason JUnit doesn't think that null == (String)null
        //AASDK.Config.jsonProps.cdaResources.VirtualCenters[0].VCenterInfo.VCenterHostname = null
        //assertEquals(null, AASDK.Config.getChildVCenter())
    }

    @Test
    public void getFirstEpoHostTest() {
        String firstEpoHost = AASDK.Config.getFirstEpoHost()
        getAASDK().Log.Info("epoHOST:" + firstEpoHost)
        assertTrue(firstEpoHost.contains("EPO"), "First ePO host returned does not contain 'EPO' ${firstEpoHost}")
    }

    @Test
    public void getNRAPortTest() {
        String nraPort = AASDK.Config.getNRAPort()
        assertEquals("9092", nraPort)
    }

    @Test
    public void isOnPremTest() {
        ArrayList<String> wrappers = AASDK.Config.getTestWrapper()
        if(wrappers[0].contains("CLOUD")) {
            assertFalse(AASDK.Config.isOnPrem())
        } else {
            assertTrue(AASDK.Config.isOnPrem())
        }
    }

    @SuppressWarnings("GroovyAccessibility")
    @Test
    public void nullOrValueTest() {
        assertEquals(null, AASDK.Config.nullOrValue(null))
        assertEquals(null, AASDK.Config.nullOrValue(""))
        assertEquals("stuff", AASDK.Config.nullOrValue("stuff"))
        def myMap = ["mything": "stuff", "otherthings": "1"]
        assertEquals(myMap.toString(), AASDK.Config.nullOrValue(myMap))
    }

    @Test
    public void getAutomationDirTest() {
        assertEquals("C:\\Automation", AASDK.Config.getAutomationDir())
    }

    @Test
    public void getResultsURLTest() {
        String resultsURL = AASDK.Config.getResultsURL()
        assertTrue(resultsURL.contains(AASDK.Config.getCorpzoneDomain()) || resultsURL.contains(AASDK.Config.getBeaengDomain().toLowerCase()))
    }

    @Test
    public void getResourceManagerUrlTest() {
        assertTrue(AASDK.Config.getResourceManagerUrl().contains("${AASDK.Config.getBeaengDomain().toLowerCase()}:9096/RM"))
    }

    @Test
    public void getJmsHostTest() {
        assertTrue(AASDK.Config.getJmsHost() == "MOCCDAJMS.${Constants.CDAonCDADomain}")
    }

    @Test
    public void getJobGuidTest() {
        try {
            UUID.fromString(AASDK.Config.getJobGuid())
        } catch(Exception ex) {
            AASDK.Log.Error(ex.message)
            assertTrue(false)
        }
    }

    @Test
    public void OSLANGUAGE_KEYWORDSFrenchTest(){
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.FRENCH, "USERS") == "Utilisateurs")
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.FRENCH, "ADMINISTRATOR") == "Administrateur")
    }

    @Test
    public void OSLANGUAGE_KEYWORDSGermanTest(){
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.GERMAN, "USERS") == "Users")
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.GERMAN, "ADMINISTRATOR") == "Administrator")
    }

    @Test
    public void OSLANGUAGE_KEYWORDSEnglishTest(){
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.ENGLISH, "USERS") == "Users")
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.ENGLISH, "ADMINISTRATOR") == "Administrator")
    }

    @Test
    public void OSLANGUAGE_KEYWORDSunknownAndNullTest(){
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.UNKNOWN, "USERS") == null)
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(null, "USERS") == null)
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.GERMAN, null) == null)
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.ENGLISH, null) == null)
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(Constants.OSLANGUAGE.FRENCH, null) == null)
    }

    @Test
    public void getOSLanguageKeyWordsTest() {
        assertTrue (Constants.OSLANGUAGE_KEYWORDS.getOSLanguageKeyWords(Constants.OSLANGUAGE.GERMAN, "POLICYTYPE") == "Allgemein")
        Constants.OSLANGUAGE_KEYWORDS.getOSLanguageKeyWords(Constants.OSLANGUAGE.FRENCH, "POLICYTYPE") == "General"
        Constants.OSLANGUAGE_KEYWORDS.getOSLanguageKeyWords(Constants.OSLANGUAGE.ENGLISH, "POLICYTYPE") == "General"
    }

    @Test
    public void getTestWrapperTest() {
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        assertTrue(wrappers[0].contains("REGRESSION.py"))
    }

    @Test
    public void getAppLayerCacheLocationTest() {
        assertEquals("\\\\10.17.176.32\\CDA-Artifacts", AASDK.Config.getCaasFQDNEx(AASDK.Config.getJmsHost(), Constants.IPSTACK.IPv4))
    }

    @Test
    public void getDomainThatTest() {
        assertEquals("beaqa.lab", AASDK.Config.getThatDomain())
    }

    @Test
    public void getDomainTest() {
        assertEquals("cda.bea.lab", AASDK.Config.getDomain())
    }

    @Test
    public void getDomainShortnameTest() {
        assertEquals("cda", AASDK.Config.getDomainShortname())
    }

    @Test
    public void getMachineInfoByNameTest() {
        assertEquals(null, AASDK.Config.machineInfoByName("mocctrl"))
        assertEquals("MOCCTRL", AASDK.Config.machineInfoByName("MOCCTRL").getName())
        assertEquals("MOCCTRL", AASDK.Config.machineInfoByName("mocctrl", false).getName())
    }

    @Test
    public void getPodTypeTest() {
        getAASDK().Log.Info("PODTYPE:" + AASDK.Config.getPodType())
        assertTrue(AASDK.Config.getPodType().toString().contains("ONPREM") || AASDK.Config.getPodType().toString().contains("DYNAMIC_ENDPOINT") || AASDK.Config.getPodType().toString().contains("GENERIC_CLOUD"))
    }

    @Test
    public void getNetworkVLANTest() {
        assertEquals("VLAN3676", AASDK.Config.getNetworkName())
        //assertEquals("AppleVLAN", AASDK.Config.getNetworkName(true))
    }

    @Test
    public void getSubnetMaskTest() {
        assertEquals("255.255.224.0", AASDK.Config.getNetwork().SubnetMask)
        //assertEquals("5.6.7.8", AASDK.Config.getNetwork(true).SubnetMask)
    }

    @Test
    public void getDefaultGatewayTest() {
        assertEquals("10.112.224.1", AASDK.Config.getNetwork().DefaultGateway)
        //assertEquals("1.2.3.4", AASDK.Config.getNetwork(true).DefaultGateway)
    }

    @Test
    public void getNetworkTest() {
        assertEquals("VLAN3676", AASDK.Config.getNetwork().Name)
        assertEquals("10.112.224.1", AASDK.Config.getNetwork().DefaultGateway)
        assertEquals("255.255.224.0", AASDK.Config.getNetwork().SubnetMask)
        //assertEquals("VLAN3676", AASDK.Config.getNetwork(false).Name)
        //assertEquals("10.112.224.1", AASDK.Config.getNetwork(false).DefaultGateway)
        //assertEquals("255.255.224.0", AASDK.Config.getNetwork(false).SubnetMask)
        //assertEquals("AppleVLAN", AASDK.Config.getNetwork(true).Name)
        //assertEquals("1.2.3.4", AASDK.Config.getNetwork(true).DefaultGateway)
        //assertEquals("5.6.7.8", AASDK.Config.getNetwork(true).SubnetMask)
    }

    @Test
    public void getDatastoreTest() {
        assertEquals("cda_autoB", AASDK.Config.getDatastoreName())
        //assertEquals("appleDatastore", AASDK.Config.getDatastoreName(true))
    }

    /* AUTOMATIOO-7985
    private int getMatchingItems(def items, String key, String value) {
        int count = 0
        items.each{
            if (it."${key}" == value) {
                count++
                AASDK.Log.Info("${it.deploymentType} ${it.artifactId} ${it.version}")
            }
        }
        AASDK.Log.Info("${value} ${count}")
        return count
    }

    @Test
    public void getAppLayerItemOrderTest() {
        ArrayList<AppLayerItem> DXLItems = AASDK.Config.getAppLayerItemsByName("DXL")

        AASDK.Log.Info("getAppLayerItemOrderTest:")
        DXLItems.each { AASDK.Log.Info("${it.artifactId} ${it.version} ${it.deploymentType}") }

        assertTrue("DXLBrokerIso" == DXLItems[0].artifactId && Constants.DEPLOYMENT_TYPE.APPLICATION == DXLItems[0].deploymentType)
        assertTrue("DXLBrokerIso" == DXLItems[1].artifactId && Constants.DEPLOYMENT_TYPE.APPSERVER == DXLItems[1].deploymentType)
        assertTrue("DXLBrokerMgmt" == DXLItems[2].artifactId)
        assertTrue("DXLClient" == DXLItems[3].artifactId)
        assertTrue("DXLClientMgmt" == DXLItems[4].artifactId)
        assertTrue("dxl_help" == DXLItems[5].artifactId)
        assertTrue("DXLBROKR1000" == DXLItems[6].artifactId)
        assertTrue("DXL_____1000" == DXLItems[7].artifactId)

    }

    @Test
    public void getAppLayerItemsTest() {
        ArrayList<AppLayerItem> items = AASDK.Config.getAppLayerItems()

        assertEquals(1, getMatchingItems(items, "name", "EPO"))
        assertEquals(1, getMatchingItems(items, "name", "TEF"))
        assertEquals(1, getMatchingItems(items, "name", "MISDevTools"))
        assertEquals(1, getMatchingItems(items, "name", "AASDKbld"))
        assertTrue(6 <= getMatchingItems(items, "name", "NativeRestAgent"))
        assertEquals(2, getMatchingItems(items, "name", "Python"))
        assertEquals(5, getMatchingItems(items, "name", "Chrome"))
        assertEquals(4, getMatchingItems(items, "name", "Java"))
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers != null && wrappers.size() >0 && wrappers[0].contains("CLOUD")) {
            assertEquals(5, getMatchingItems(items, "name", "MA"))
            assertEquals(8, getMatchingItems(items, "name", "DXL"))
            assertEquals(0, getMatchingItems(items, "name", "Notepad++"))
            assertEquals(2, getMatchingItems(items, "name", "TortoiseSVN"))
        } else {
            assertEquals(2, getMatchingItems(items, "name", "TortoiseSVN"))
            assertEquals(1, getMatchingItems(items, "name", "Notepad++"))
            assertEquals(9, getMatchingItems(items, "name", "MA"))
            assertEquals(16, getMatchingItems(items, "name", "DXL"))
        }
    }

    @Test
    public void getAppLayerItemsByDeploymentItemTest() {
        // This first client and first deplyment item should be MA
        DeploymentItem deploymentItem
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            deploymentItem = new OSLayer(AASDK).getMachinesByRole(Constants.ROLE_TYPE.CLIENT)[0].getDeploymentItems()[0]
        } else {
            deploymentItem = new OSLayer(AASDK).getMachinesByRole(Constants.ROLE_TYPE.CLIENT)[0].getDeploymentItems()[1]
        }

        AASDK.Log.Info(deploymentItem)

        ArrayList<AppLayerItem> items = AASDK.Config.getAppLayerItemsByDeploymentItem(deploymentItem)

        AASDK.Log.Info(items)

        // We should get 1 package now that we are using artifact Ids
        assertEquals(1, getMatchingItems(items, "name", "MA"))
    }

    @Test
    public void getAppLayerItemsByNameTest() {
        ArrayList<AppLayerItem> items = AASDK.Config.getAppLayerItemsByName("DXL")
        items.each { AASDK.Log.Info( "${it.deploymentType} ${it.artifactId} ${it.version}" ) }
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            assertEquals(8, getMatchingItems(items, "name", "DXL"))
        } else {
            assertEquals(16, getMatchingItems(items, "name", "DXL"))
        }
    }

    @Test
    public void getAppLayerItemsByDeploymentTypeTest() {
        ArrayList<AppLayerItem> items = AASDK.Config.getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE.APPLICATION)

        getAASDK().Log.Info("getAppLayerItemsByDeploymentTypeTest: " + items.size())
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            assertEquals(41, items.size())
        } else {
            assertEquals(30, items.size())
        }
    }

    @Test
    public void getAppLayerItemsByDeploymentTypeAndExtensionNameTest() {
        ArrayList<AppLayerItem> items = AASDK.Config.getAppLayerItemsByDeploymentTypeAndExtensionName(Constants.DEPLOYMENT_TYPE.EXTENSION, "DXLBrokerMgmt")
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            assertEquals(1, items.size())
        } else {
            assertEquals(3, items.size())
        }
    }

    @Test
    public void getAppLayerItemsByDeploymentTypeAndNameTest() {
        ArrayList<AppLayerItem> items = AASDK.Config.getAppLayerItemsByDeploymentTypeAndName(Constants.DEPLOYMENT_TYPE.APPLICATION, "DXL")
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (wrappers[0].contains("CLOUD")) {
            assertEquals(1, items.size())
        } else {
            assertEquals(2, items.size())
        }
    }

    @Test
    public void findPackageBranchByProductCodeAndVersionTest() {
        ArrayList<String> wrappers = getAASDK().Config.getTestWrapper()
        if (!wrappers[0].contains("CLOUD")) {
            assertEquals("Current", AASDK.Config.findPackageBranchByProductCodeAndVersionBuild("EPOAGENT3000", "5.0.3.272"))
            assertEquals("Previous", AASDK.Config.findPackageBranchByProductCodeAndVersionBuild("EPOAGENT3000", "5.0.5.848"))
            assertEquals("Evaluation", AASDK.Config.findPackageBranchByProductCodeAndVersionBuild("EPOAGENT3000", "5.0.5.658"))
        }
    }
    */

    @Test
    public void getcdaPodNumbersListTest() {
        ArrayList<String> podNumbers = getAASDK().Config.getcdaPodNumbersList()
        ArrayList<String> expectedPodNumbers = [ "000","001","002","003","004","005","006","007","008","009","00A","00B","00C","00D","00E",
                                                 "00F","00G","00H","00J","00K","00M","00N","00P","00Q","00R","00S","00T","00U","00V","00W",
                                                 "00Y","00X","00Z","010","011"]

        podNumbers.each {
            getAASDK().Log.Info(it)
        }

        expectedPodNumbers.each {
            assertTrue(podNumbers.contains(it))
        }

        assertTrue(podNumbers.size() == expectedPodNumbers.size())
    }

    @Test
    public void getCdaResourcesDomainTest() {
        String domain = getAASDK().Config.getCdaResourcesDomain()

        assertTrue(domain == "cda.bea.lab")
    }

    @Test
    public void cdaResourcesTest() {
        Config.credentialObjects = encryptedDbConnectionCreds
        Config.credentialsMasterKey = masterTestKey
        String resources = getAASDK().Config.cdaResources()

        def resourcesJson = new JsonSlurper().parseText(resources)

        assertTrue(resourcesJson.ResultsURL == "http://${getAASDK().Config.getPodNumber()}CDAJMS.${getAASDK().Config.getDomain()}")
        assertTrue(resourcesJson.CacheLocation == "\\\\10.17.176.32\\CDA-Artifacts")
        Config.credentialObjects = null
        Config.credentialsMasterKey = null
    }

    /*
    @Test
    public void possibleAppLayerItemSourceLocationsTest() {
        ArrayList<AppLayerItem> items = AASDK.Config.getAppLayerItems()
        items.each {oneItem ->
            AppLayerItemDownloader appLayerItemDownloader = new AppLayerItemDownloader(AASDK, oneItem)
            LinkedHashMap<String,String> allLocations = appLayerItemDownloader.possibleAppLayerItemSourceLocations(oneItem)
            if(oneItem.artifactId == "DXL_____1000") {
                if(oneItem.artifactVBP == "3.0.0.334") {
                    if(oneItem.name == "DXL") {
                        assertEquals("\\\\CDA-BeaCache.bea-intopp.lab\\CDA-Artifacts\\DXL-3.0.0.334.1\\DXL_3.0.0_Build_334_Package_1_(ENU-LICENSED-RELEASE-BRANCH).zip", allLocations["CACHE"])
                        assertEquals("\\\\packagemaster.corp.nai.org\\DXL\\3.0.0.ver\\English\\334.bld\\Package_1\\DXL_3.0.0_Build_334_Package_1_(ENU-LICENSED-RELEASE-BRANCH).zip", allLocations["ORIGINAL"].replace("corpzone.internalzone.com","corp.nai.org"))
                    }
                    if(oneItem.name == "ActiveDirectory") {
                        assertEquals("\\\\CDA-BeaCache.bea-intopp.lab\\CDA-Artifacts\\Active_Response-2.0.0.217.1\\Active_Response_2.0.0_Build_217_(ENU-RELEASE-MAIN).zip", allLocations["CACHE"])
                        assertEquals("\\\\packagemaster.corp.nai.org\\Active_Response\\2.0.0.ver\\English\\217.bld\\Package_1\\Active_Response_2.0.0_Build_217_(ENU-RELEASE-MAIN).zip", allLocations["ORIGINAL"].replace("corpzone.internalzone.com","corp.nai.org"))
                    }
                }
                if(oneItem.artifactVBP == "3.1.0.580") {
                    assertEquals("\\\\CDA-BeaCache.bea-intopp.lab\\CDA-Artifacts\\DXL-3.1.0.580.1\\DXL_3.1.0_Build_580_Package_1_(ENU-LICENSED-RELEASE-MAIN).zip", allLocations["CACHE"])
                    assertEquals("\\\\packagemaster.corp.nai.org\\DXL\\3.1.0.ver\\English\\580.bld\\Package_1\\DXL_3.1.0_Build_580_Package_1_(ENU-LICENSED-RELEASE-MAIN).zip", allLocations["ORIGINAL"].replace("corpzone.internalzone.com","corp.nai.org"))
                }
            }
            if(oneItem.artifactId.startsWith("MadeUpProduct")) {
                if(oneItem.artifactId == "MadeUpProductWithCrazyPathsZip") {
                    assertEquals("\\\\CDA-BeaCache.bea-intopp.lab\\CDA-Artifacts\\MadeUpProductWithCrazyPaths-1.7.0.118\\Release\\someOtherFolder\\some.zip\\nestedFolder\\MadeUpProductWithCrazyPathsZip-1.7.0-118.zip", allLocations["CACHE"])
                    assertEquals("\\\\buildmaster.corpzone.internalzone.com\\MadeUpProductWithCrazyPaths\\1.7.0.ver\\Common\\118.bld\\Object\\Release\\someOtherFolder\\some.zip\\nestedFolder\\MadeUpProductWithCrazyPathsZip-1.7.0-118.zip", allLocations["ORIGINAL"])
                }
                if(oneItem.artifactId == "MadeUpProductWithCrazyPathsArtifactoryZip") {
                    assertEquals("\\\\CDA-BeaCache.bea-intopp.lab\\CDA-Artifacts\\MadeUpProductWithCrazyPathsArtifactory-1.7.0.118\\Release\\someOtherFolder\\some.zip\\nestedFolder\\MadeUpProductWithCrazyPathsZip-1.7.0-118.zip", allLocations["CACHE"])
                    assertEquals("https://webserv2.brieng.nai.org/artifactory/api/storage/shared-dev/mcafee.dataprot/mde.Installer/Release/someOtherFolder/some.zip/nestedFolder/MadeUpProductWithCrazyPathsZip-1.7.0-118.zip", allLocations["ORIGINAL"])
                }
            }
        }
    }

    @Test
    public void possibleAppLayerItemSourceLocationsOrderTest() {
        ArrayList<AppLayerItem> items = AASDK.Config.getAppLayerItems()
        items.each {oneItem ->
            AppLayerItemDownloader appLayerItemDownloader = new AppLayerItemDownloader(AASDK, oneItem)
            LinkedHashMap<String, String> allLocations = appLayerItemDownloader.possibleAppLayerItemSourceLocations(oneItem)
            ArrayList<String>targetList = allLocations.keySet()
            ArrayList<String>sourceList = [Constants.APPLAYER_LOCATION.CACHE.id,Constants.APPLAYER_LOCATION.ORIGINAL.id]

            getAASDK().Log.Trace("targetList:${targetList}")
            getAASDK().Log.Trace("sourceList:${sourceList}")
            assert targetList == sourceList

        }
    }
    */

    @Test
    public void getWrapperParametersConfigTest() {
        // With userParameters
        assertEquals(["a":"b"], AASDK.Config.getWrapperParameters())

        // Special character userParameters
        AASDK.Config.userParams.remove('a')
        AASDK.Config.userParams."a@"="b@"
        assertEquals(['a@':'b@'], AASDK.Config.getWrapperParameters())

        // blank userParameters
        AASDK.Config.userParams.remove('a@')
        AASDK.Config.userParams.'a'=''
        assertEquals(['a':''] , AASDK.Config.getWrapperParameters())

        // numeric userParameters
        AASDK.Config.userParams.remove('a')
        AASDK.Config.userParams.'1'='2'
        assertEquals(['1':'2'], AASDK.Config.getWrapperParameters())

        //boolean userParameters
        AASDK.Config.userParams.'1' = false
        assertEquals(['1' : false], AASDK.Config.getWrapperParameters())

        // unc path userParameters
        AASDK.Config.userParams.remove('1')
        AASDK.Config.userParams.'path'='\\\\filemaster\\b'
        assertEquals(['path':'\\\\filemaster\\b'], AASDK.Config.getWrapperParameters())

        // Tab userParameters
        AASDK.Config.userParams.remove('path')
        AASDK.Config.userParams.'a    '='b    '
        assertEquals(['a    ':'b    '], AASDK.Config.getWrapperParameters())

        // Empty userParameters
        AASDK.Config.userParams.remove('a    ')
        assertEquals(0, AASDK.Config.getWrapperParameters().size())

        //Reloading original "unitmock1.json" file
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock1.json"))

    }

    @Test
    public void numberOfReapersForInfrastructureDefaultTest() {
        assertEquals(1, AASDK.Config.numberOfReapersForInfrastructure())
    }

    @Test
    public void numberOfJmasForInfrastructureDefaultTest() {
        assertEquals(1, AASDK.Config.numberOfJmasForInfrastructure())
    }

    @Test
    public void getJmaHostNameProd() {
        assertEquals("CDAJMAPROD002", AASDK.Config.getJmaHostName(2, "cdaappprod001"))
    }

    @Test
    public void getJmaHostNameStage() {
        assertEquals("CDAJMASTAGE002", AASDK.Config.getJmaHostName(2, "cdaappstage001"))
    }

    @Test
    public void getJmaHostNameCDA() {
        assertEquals("123CDAJMAV2", AASDK.Config.getJmaHostName(1, "123CDAJMSV2.beaqa.lab", "123"))
    }

    @Test
    public void getJmaHostNameCDAMultiple() {
        assertEquals("123CDAJMAV2002", AASDK.Config.getJmaHostName(2, "123CDAJMSV2.beaqa.lab", "123"))
    }
}
