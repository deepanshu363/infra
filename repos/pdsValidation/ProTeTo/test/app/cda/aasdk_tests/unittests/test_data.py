__copyright__ = "Copyright 2022, Trellix"
__author__ = "shravan.bommu@Trellix.com"

test_data_get_pod_config = ["InitialCreateDate", "masterTemplatePrefix", "proxyPort", "automationName",
                            "createSnapshots",
                            "neededVIPs",
                            "RMOriginalConfigId", "validationStatus", "resourceManager", "jobGuid", "enableApiAuth",
                            "allowPerMachineOverride",
                            "preBuilt", "automationType", "proxyHost", "GEO", "InfrastructureVCenter", "clientTaskList",
                            "ExecuteCommand",
                            "appLayer", "bps_required", "testSuiteURL", "numberOfTenants", "VIPs", "userParameters",
                            "proxyNoProxy", "podHost",
                            "ePortalConfigID", "appLayerCacheLocation", "networks", "podPrefix",
                            "ignoreDeploymentItems", "wrapperURL",
                            "podNumber", "podType", "allowPreBuilt", "AASDK_Input", "clusters", "aasdkPort",
                            "softwareOrderingStatus",
                            "resultsUrl", "schemaVersion", "automationDir", "masterTemplateFolder", "datastores",
                            "installTestCerts",
                            "baseSnapshotName", "provByNps", "podReuseEnabled", "nimbusToApply",
                            "createSnapshotNamePrefix", "BAXPath",
                            "VCenterInfo", "machines", "ePOLicense", "triggeredBLSIDs"]
test_data_get_pod_credentials = {"Windows / Domain": {
    "rootUsername": None,
    "password": "cdaauto",
    "domain": "cda.bea.lab",
    "description": "Windows / Domain",
    "username": "cdaauto",
    "includeRoot": False,
    "url": None,
    "hostname": None,
    "rootPassword": None
},
    "Linux":
        {
            "rootUsername": "root",
            "password": "welcome",
            "domain": None,
            "description": "Linux",
            "username": "appsadm",
            "includeRoot": False,
            "url": None,
            "hostname": None,
            "rootPassword": "Welcome2mcafee"
        },
    "Mac":
        {
            "rootUsername": None,
            "password": "Welcome2mcafee",
            "domain": None,
            "description": "Mac",
            "username": "interop",
            "includeRoot": False,
            "url": None,
            "hostname": None,
            "rootPassword": None
        },
    "ePO":
        {
            "rootUsername": None,
            "password": "mcst",
            "domain": None,
            "description": "ePO",
            "username": "admin",
            "includeRoot": False,
            "url": "https://{}EPO.cda.bea.lab:8443",
            "hostname": None,
            "rootPassword": None
        },
    "SQL Server":
        {
            "rootUsername": None,
            "password": "!Password",
            "domain": None,
            "description": "SQL Server",
            "username": "sa",
            "includeRoot": False,
            "url": None,
            "hostname": None,
            "rootPassword": None
        }
}
