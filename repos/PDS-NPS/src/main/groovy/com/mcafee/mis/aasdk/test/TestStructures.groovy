package com.mcafee.mis.aasdk.test

import com.mcafee.mis.aasdk.common.Constants

/**
 * Class that holds populated mocks for the unit tests
 */
class TestStructures {
    static def appLayerItemMock = [
        BlsBuildId:70081566,
        BlsProjectId:70070015,
        BuildSearchInfo:[
            BLSFilter:[],
            ProductName:"AASDKbld",
            ProductVersion:"1.7.0",
            cdaProductID:1026
        ],
        Folder: "\\\\buildmaster.corpzone.internalzone.com\\AASDK\\1.7.0.ver\\Common\\118.bld\\Object",
        Name: "AASDKbld",
        Version: "1.7.0.1000"
    ]
    static def singleElementMock = [
        ApplicationName:"AASDKZip",
        attrs:[],
        options:[],
        path:"Release\\AASDK-1.7.0-118.zip"
    ]
    static def appLayerItemMock2 = [
            BlsBuildId:70081566,
            BlsProjectId:70070015,
            BuildSearchInfo:[
                    BLSFilter:[],
                    ProductName:"AASDKbld2",
                    ProductVersion:"1.7.0",
                    cdaProductID:1026
            ],
            Folder: "\\\\buildmaster.corpzone.internalzone.com\\AASDK\\1.7.0.ver\\Common\\118.bld\\Object",
            Name: "AASDKbld2",
            Version: "1.7.0.1000"
    ]
    static def singleElementMock2 = [
            ApplicationName:"AASDKZip2",
            attrs:[],
            options:[],
            path:"Release\\AASDK-1.7.0-118.zip"
    ]

    static def getMockMachineJson() {
        Map appCreatorMap = new HashMap()
        appCreatorMap.put("name", "MyAppCreator")
        appCreatorMap.put("baseMachine", "APPCREATOR")
        appCreatorMap.put("bootOrder", 0)
        appCreatorMap.put("provisioning", Constants.PROVISION_TYPE.VSPHERE)
        appCreatorMap.put("managed", false)
        appCreatorMap.put("bitness", "64")
        appCreatorMap.put("delayProvision", false)
        appCreatorMap.put("os_type", "linux")
        appCreatorMap.put("role", "appcreator")
        appCreatorMap.put("os_version", "CENTOS8X")
        appCreatorMap.put("memory", "2048")
        appCreatorMap.put("masterVM", "COS82")
        appCreatorMap.put("ip", "ip")
        appCreatorMap.put("ipAddress", null)
        appCreatorMap.put("diskSizeGB", 10)
        return appCreatorMap
    }


    // Application Mock data for AppLayer tests
    static def appLayerItemMockApplicationReturnTrue = [
            BlsBuildId:70081566,
            BlsProjectId:70070015,
            BuildSearchInfo:[
                    BLSFilter:[],
                    ProductName:"ReturnTrue",
                    ProductVersion:"1.1.1",
                    cdaProductID:1026
            ],
            Folder: "\\\\buildmaster.corpzone.internalzone.com\\ReturnTrue\\1.7.0.ver\\Common\\118.bld\\Object",
            Name: "ReturnTruebld",
            Version: "1.1.1"
    ]
    static def singleElementMockApplicationReturnTrue = [
            ApplicationName:"ReturnTrue",
            attrs:[],
            options:[],
            path:"Release\\ReturnTrue.zip"
    ]
    static def appLayerItemMockApplicationInstallReturnFalse = [
            BlsBuildId:70081566,
            BlsProjectId:70070015,
            BuildSearchInfo:[
                    BLSFilter:[],
                    ProductName:"InstallReturnFalse",
                    ProductVersion:"1.1.1",
                    cdaProductID:1026
            ],
            Folder: "\\\\buildmaster.corpzone.internalzone.com\\InstallReturnFalse\\1.7.0.ver\\Common\\118.bld\\Object",
            Name: "InstallReturnFalsebld",
            Version: "1.1.1"
    ]
    static def singleElementMockApplicationInstallReturnFalse = [
            ApplicationName:"InstallReturnFalse",
            attrs:[],
            options:[],
            path:"Release\\InstallReturnFalse.zip"
    ]
    static def appLayerItemMockApplicationConfigureReturnFalse = [
            BlsBuildId:70081566,
            BlsProjectId:70070015,
            BuildSearchInfo:[
                    BLSFilter:[],
                    ProductName:"ConfigureReturnFalse",
                    ProductVersion:"1.1.1",
                    cdaProductID:1026
            ],
            Folder: "\\\\buildmaster.corpzone.internalzone.com\\ConfigureReturnFalse\\1.7.0.ver\\Common\\118.bld\\Object",
            Name: "ConfigureReturnFalsebld",
            Version: "1.1.1"
    ]
    static def singleElementMockApplicationConfigureReturnFalse = [
            ApplicationName:"ConfigureReturnFalse",
            attrs:[],
            options:[],
            path:"Release\\ConfigureReturnFalse.zip"
    ]
    static def appLayerItemMockApplicationValidateReturnFalse = [
            BlsBuildId:70081566,
            BlsProjectId:70070015,
            BuildSearchInfo:[
                    BLSFilter:[],
                    ProductName:"ValidateReturnFalse",
                    ProductVersion:"1.1.1",
                    cdaProductID:1026
            ],
            Folder: "\\\\buildmaster.corpzone.internalzone.com\\ValidateReturnFalse\\1.7.0.ver\\Common\\118.bld\\Object",
            Name: "ValidateReturnFalsebld",
            Version: "1.1.1"
    ]
    static def singleElementMockApplicationValidateReturnFalse = [
            ApplicationName:"ValidateReturnFalse",
            attrs:[],
            options:[],
            path:"Release\\ValidateReturnFalse.zip"
    ]

    // Package mock data for AppLayer tests
    static def appLayerItemMockPackageDeployReturnFalse = [
            BlsBuildId:70081566,
            BlsProjectId:70070015,
            BuildSearchInfo:[
                    BLSFilter:[],
                    ProductName:"DeployReturnFalse",
                    ProductVersion:"1.1.1",
                    cdaProductID:1026
            ],
            Folder: "\\\\buildmaster.corpzone.internalzone.com\\DeployReturnFalse\\1.7.0.ver\\Common\\118.bld\\Object",
            Name: "DeployReturnFalse",
            Version: "1.1.1"
    ]
    static def singleElementMockPackageDeployReturnFalse = [
            PackageName:"DeployReturnFalse",
            attrs:[],
            options:[],
            path:"Release\\DeployReturnFalse.zip"
    ]
    static def appLayerItemMockPackageDeployReturnTrue = [
            BlsBuildId:70081566,
            BlsProjectId:70070015,
            BuildSearchInfo:[
                    BLSFilter:[],
                    ProductName:"ReturnTrue",
                    ProductVersion:"1.1.1",
                    cdaProductID:1026
            ],
            Folder: "\\\\buildmaster.corpzone.internalzone.com\\ReturnTrue\\1.7.0.ver\\Common\\118.bld\\Object",
            Name: "ReturnTrue",
            Version: "1.1.1"
    ]
    static def singleElementMockPackageDeployReturnTrue = [
            PackageName:"ReturnTrue",
            attrs:[],
            options:[],
            path:"Release\\ReturnTrue.zip"
    ]
}
