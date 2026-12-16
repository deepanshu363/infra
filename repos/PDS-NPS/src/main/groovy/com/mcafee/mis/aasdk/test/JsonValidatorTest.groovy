package com.mcafee.mis.aasdk.test

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.JsonValidator
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
//import org.junit.Test
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertTrue

/**
 * Created by psankara on 4/5/2018.
 */
class JsonValidatorTest extends TestBase {
    JsonValidatorTest(Core aasdk) {
        super(aasdk)
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock2.json"))
    }

    @Test
    public void checkIfV4SchemaReturnsExpectedValues() {
        String propsPath = Config.joinPaths("configs", "mocks", "unitmock2.json")
        File inFile = new File(propsPath)
        def InputJSON = new JsonSlurper().parseText(inFile.text)
        HashMap podSchemaMap = [
                "clusters"  : [
                        [
                                "Id"  : 1,
                                "Name": "CDA-Cluster02",
                                "Type": "Normal"
                        ],
                        [
                                "Id"  : 2,
                                "Name": "TEST",
                                "Type": "RedHat"
                        ]
                ],
                "datastores": [
                        [
                                "Id"  : 2,
                                "Name": "LVSTintri14",
                                "Type": "Tintri"
                        ],
                        [
                                "Id"  : 3,
                                "Name": "TEST",
                                "Type": "Tintri"
                        ]
                ],
                "networks"  : [
                        [
                                "Id"            : 1,
                                "Name"          : "TEST",
                                "SubnetMask"    : "255.255.128.0",
                                "DefaultGateway": "10.26.127.252"
                        ],
                        [
                                "Id"            : 3,
                                "Name"          : "VLAN3600",
                                "SubnetMask"    : "255.255.128.0",
                                "DefaultGateway": "10.26.127.252"
                        ]
                ]
        ]
        HashMap perMachineIdSet = [
                "clusterId"  : 1,
                "datastoreId": 2,
                "networks"  : [3],
        ]
        HashMap uniqueMachineIdSet = [
                "clusterId"  : 2,
                "datastoreId": 3,
                "networks"  : [1],
        ]
        HashMap invalidMachineIdSet = [
                "clusterId"  : 3,
                "datastoreId": 1,
                "networks"  : [2],
        ]

        //Update JSON contents to schema version 4
        //InputJSON.schemaVersion = 4
        InputJSON.putAll(podSchemaMap)
        InputJSON.machines.each {
            it.putAll(perMachineIdSet)
        }
        InputJSON.machines.last().putAll(uniqueMachineIdSet)

        //Write modified v4 JSON to file
        String propsV4Path = Config.joinPaths("configs", "mocks", "unitmock2v4.json")
        File outFile = new File(propsV4Path)
        outFile.write(JsonOutput.prettyPrint(JsonOutput.toJson(InputJSON)))

        //Load v4 props file & prepare for tests
        Config.loadPropsFile(propsV4Path)
        Config.loadMachinesBlob()
        AppLayer appLayer = new AppLayer(AASDK)
        ArrayList<Machine> mechs = appLayer.getOSLayer().getMachines(false)

        //Run Tests against machines and JSON
        assertEquals(4, Config.jsonProps.schemaVersion)
        assertEquals(true, mechs.every {mech ->
            Config.jsonProps.datastores.find {              //Find the datastores Id from jsonProps
                it.Id == mech.getMachineInfo().datastoreId  //Compare to the machineInfo datastoreId
            }.Name == mech.getDatastoreName()               //Ensure the function returns the same as the lookup value
        })
        assertEquals(true, mechs.every {mech ->
            Config.jsonProps.clusters.find {
                it.Id == mech.getMachineInfo().clusterId
            }.Name == mech.getClusterName()
        })

        //Test for if every network in each machine corresponds to a network in the PBJ Networks definition array
        assertEquals(true, mechs.every {mech ->
            mech.machineInfo.networks.every { networkId ->
                Config.jsonProps.networks.find {
                    it.Id == networkId
                }
            }
        })

        //Negative testing prep
        InputJSON.machines.last().putAll(invalidMachineIdSet)
        outFile.write(JsonOutput.prettyPrint(JsonOutput.toJson(InputJSON)))
        Config.loadPropsFile(propsV4Path)
        Config.loadMachinesBlob()
        appLayer = new AppLayer(AASDK)
        mechs = appLayer.getOSLayer().getMachines(false)

        //Negative testing using invalidMachineIdSet for last machine
        assertEquals(false, mechs.every {it.getMachineInfo().clusterId in Config.jsonProps.clusters.Id})
        assertEquals(false, mechs.every {it.getMachineInfo().datastoreId in Config.jsonProps.datastores.Id})
        assertEquals(false, mechs.every {it.getMachineInfo().networks in Config.jsonProps.networks.Id})

        //Reset to v3 & verify
        Config.loadPropsFile(propsPath)
        Config.loadMachinesBlob()
        //assertEquals(3, Config.jsonProps.schemaVersion)
    }

    @Test
    public void checkIfExtensionExistsonEndpointsTest() {
        JsonValidator jsonValidator = new JsonValidator(AASDK)
        ArrayList<String> errorMessages = jsonValidator.checkIfExtensionExistsonEndpoints()
        AASDK.Log.Info(errorMessages)

        assertEquals(1, errorMessages.size())
    }

    @Test
    public void checkOnlySingleIsoInMachinesTest() {
        JsonValidator jsonValidator = new JsonValidator(AASDK)
        ArrayList<String> errorMessages = jsonValidator.checkOnlySingleIsoInMachines()
        AASDK.Log.Info(errorMessages)

        assertEquals(2, errorMessages.size())
    }

    @Test
    public void checkOnlyISOInServerMachinesTest() {
        JsonValidator jsonValidator = new JsonValidator(AASDK)
        ArrayList<String> errorMessages = jsonValidator.checkOnlyISOInServerMachines()
        AASDK.Log.Info(errorMessages)

        assertEquals(1, errorMessages.size())
    }

    @Test
    public void findPatchesInProductAssignments() {
        JsonValidator jsonValidator = new JsonValidator(AASDK)
        ArrayList<String> errorMessages = jsonValidator.findPatchesInProductAssignments()
        AASDK.Log.Info(errorMessages)

        assertEquals(1, errorMessages.size())
    }

    @Test
    public void findDuplicatesInProductAssignmentsTest() {
        JsonValidator jsonValidator = new JsonValidator(AASDK)
        ArrayList<String> errorMessages = jsonValidator.findDuplicatesInProductAssignments()
        AASDK.Log.Info(errorMessages)

        assertEquals(3, errorMessages.size())
    }

    /* AUTOMATIOO-7985
    @Test
    public void findBitnessOfProductsAndAssignmentsTest() {
        JsonValidator jsonValidator = new JsonValidator(AASDK)
        ArrayList<String> errorMessages = jsonValidator.findBitnessOfProductsAndAssignments()
        AASDK.Log.Info(errorMessages)

        assertEquals(2, errorMessages.size())
    }
     */
}
