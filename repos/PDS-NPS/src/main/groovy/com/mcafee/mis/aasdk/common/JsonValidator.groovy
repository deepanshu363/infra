package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayerItem

/**
 * Created by psankara on 4/3/2018.
 */
class JsonValidator {

    static Core m_aasdk

    JsonValidator(Core aasdk) {
        m_aasdk = aasdk
    }

    ArrayList<String> m_errorMessages = new ArrayList<String>()

    public ArrayList<String> checkIfExtensionExistsonEndpoints() {

        String errorMsg = "Dragged an extension to the endpoint"
        ArrayList<MachineInfo> machineInfos = m_aasdk.Config.machineInfos
        ArrayList<MachineInfo> ePOmachineInfos = m_aasdk.Config.getMachineInfosByRole(Constants.ROLE_TYPE.EPO)
        if(!ePOmachineInfos.isEmpty()) {
            machineInfos.remove(ePOmachineInfos[0])
        }

        machineInfos.each {oneMachineInfo ->
            oneMachineInfo.deploymentItems.each {
                String deploymentType = it.ArtifactType
                if(deploymentType.toString().toLowerCase().contains("extension")) {
                    m_aasdk.Log.Error(errorMsg + " ${oneMachineInfo.name}")
                    m_errorMessages.add(errorMsg + ": ${oneMachineInfo.name}")
                }
            }

        }
        return m_errorMessages
    }

    public ArrayList<String> checkOnlySingleIsoInMachines() {

        String errorMsg = "Dragged multiple ISOs at the endpoint"
        String otherErrorMsg = "Dragged wrong ISO to the server"
        ArrayList<MachineInfo> dxlMachineInfos = m_aasdk.Config.getMachineInfosByRole(Constants.ROLE_TYPE.DXLBROKER)
        ArrayList<MachineInfo> tieMachineInfos = m_aasdk.Config.getMachineInfosByRole(Constants.ROLE_TYPE.TIESERVER)
        ArrayList<MachineInfo> marMachineInfos = m_aasdk.Config.getMachineInfosByRole(Constants.ROLE_TYPE.MARSERVER)

        int count = getCountOfISOS(dxlMachineInfos, "dxlbrokeriso")
        if(count > 1) {
            m_aasdk.Log.Error(errorMsg)
            m_errorMessages.add(errorMsg + ":dxlbrokeriso")
        } else {
            int tieCount = getCountOfISOS(dxlMachineInfos, "TIEServerIso")
            int marCount = getCountOfISOS(dxlMachineInfos, "MARIso")
            if(tieCount + marCount > 0){
                m_aasdk.Log.Error(otherErrorMsg)
                m_errorMessages.add(otherErrorMsg)
            }
        }

        count = getCountOfISOS(tieMachineInfos, "TIEServerIso")
        if(count > 1) {
            m_aasdk.Log.Error(errorMsg)
            m_errorMessages.add(errorMsg + ":TIEServerIso")
        } else {
            int tieCount = getCountOfISOS(tieMachineInfos, "dxlbrokeriso")
            int marCount = getCountOfISOS(tieMachineInfos, "MARIso")
            if(tieCount + marCount > 0){
                m_aasdk.Log.Error(otherErrorMsg)
                m_errorMessages.add(otherErrorMsg)
            }
        }

        count = getCountOfISOS(marMachineInfos, "MARIso")
        if(count > 1) {
            m_aasdk.Log.Error(errorMsg)
            m_errorMessages.add(errorMsg + ":MARIso")
        }else {
            int tieCount = getCountOfISOS(marMachineInfos, "dxlbrokeriso")
            int marCount = getCountOfISOS(marMachineInfos, "TIEServerIso")
            if(tieCount + marCount > 0){
                m_aasdk.Log.Error(otherErrorMsg)
                m_errorMessages.add(otherErrorMsg)
            }
        }
        return m_errorMessages
    }

    private int getCountOfISOS(ArrayList<MachineInfo> machineInfos, String isoName) {

        int count = 0
        machineInfos.each {oneMachineInfo ->
            oneMachineInfo.deploymentItems.each {oneDeploymentItem ->
                if(oneDeploymentItem.ArtifactId.toString().toLowerCase().contains(isoName.toLowerCase())) {
                    count++
                }
            }
        }
        return count
    }

    public ArrayList<String> checkOnlyISOInServerMachines() {

        String errorMsg = "Dragged ISOs to the wrong server machine"
        ArrayList<MachineInfo> allMachineInfos = m_aasdk.Config.machineInfos
        allMachineInfos.each {oneMachineInfo ->
            // println "debug::Name:" + oneMachineInfo.name + "deploymentItem::" + oneMachineInfo.deploymentItems + ":::" +  oneMachineInfo.deploymentItems[0].artifactId
            oneMachineInfo.deploymentItems.each {oneDeploymentItem ->
                if((oneDeploymentItem.ArtifactId) && (oneDeploymentItem.ArtifactId.toString().toLowerCase().contains("dxlbrokeriso")) && !(oneMachineInfo.role.toString().toLowerCase().contains(Constants.ROLE_TYPE.DXLBROKER.id.toLowerCase()))) {
                    m_aasdk.Log.Error(errorMsg + " ${oneMachineInfo.name}")
                    m_errorMessages.add(errorMsg + ": ${oneMachineInfo.name}")
                }
            }

            oneMachineInfo.deploymentItems.each {oneDeploymentItem ->
                if((oneDeploymentItem.ArtifactId) && (oneDeploymentItem.ArtifactId.toString().toLowerCase().contains("mariso")) && !(oneMachineInfo.role.toString().toLowerCase().contains(Constants.ROLE_TYPE.MARSERVER.id.toLowerCase()))) {
                    m_aasdk.Log.Error(errorMsg + " ${oneMachineInfo.name}")
                    m_errorMessages.add(errorMsg + ": ${oneMachineInfo.name}")
                }
            }

            oneMachineInfo.deploymentItems.each {oneDeploymentItem ->
                if((oneDeploymentItem.ArtifactId) && (oneDeploymentItem.ArtifactId.toString().toLowerCase().contains("tieserveriso")) && !(oneMachineInfo.role.toString().toLowerCase().contains(Constants.ROLE_TYPE.TIESERVER.id.toLowerCase()))) {
                    m_aasdk.Log.Error(errorMsg + " ${oneMachineInfo.name}")
                    m_errorMessages.add(errorMsg + ": ${oneMachineInfo.name}")
                }
            }

        }
        return m_errorMessages
    }

    public ArrayList<String> findDuplicatesInProductAssignments() {

        String errMsg = "Found duplicate products in the assignments"

        m_aasdk.Config.machineInfos.each {oneMachineInfo ->
            // println "debug::Name:" + oneMachineInfo.name + "deploymentItem::" + oneMachineInfo.deploymentItems + ":::" + oneMachineInfo.deploymentItems[0].artifactId
            ArrayList<String> artifactIds = new ArrayList<String>()
            oneMachineInfo.deploymentItems.each {
                if(it.ArtifactId) {
                    artifactIds.add(it.ArtifactId)
                }
            }
            ArrayList<String> duplicates = findDuplicates(artifactIds)
            if(!duplicates.isEmpty()) {
                m_aasdk.Log.Error("${errMsg}:: Machines:${oneMachineInfo.name} list of Products that are duplicates ${duplicates}")
                m_errorMessages.add("${errMsg}:: Machines:${oneMachineInfo.name} list of Products that are duplicates ${duplicates}")
            }
        }
        return m_errorMessages
    }


    public ArrayList<String> findPatchesInProductAssignments() {

        String errMsg = "Found patches in the assignments"

        m_aasdk.Config.machineInfos.each { oneMachineInfo ->
            // println "debug::Name:" + oneMachineInfo.name + "deploymentItem::" + oneMachineInfo.deploymentItems + ":::" + oneMachineInfo.deploymentItems[0].artifactId
            oneMachineInfo.deploymentItems.each {
                if(it.ArtifactType.toLowerCase().contains("package") && it.ArtifactId.contains("_PATCH")) {
                    m_aasdk.Log.Error(errMsg + " for this ${oneMachineInfo.name}")
                    m_errorMessages.add(errMsg + "for this ${oneMachineInfo.name}")
                }
            }
        }
        return m_errorMessages
    }

    public ArrayList<String> checkIfSQLexists() {

        String errMsg = "Found ePO but no SQL"
        boolean foundEPO = false
        boolean foundSQL = false

        m_aasdk.Config.machineInfos.each { oneMachineInfo ->
            if(Constants.ROLE_TYPE.EPO == oneMachineInfo.getRole()) {
                foundEPO = true
            }
            if(Constants.ROLE_TYPE.DATABASE == oneMachineInfo.getRole()) {
                foundSQL = true
            }
        }
        if(foundEPO && !foundSQL) {
            String msg = "#=> We found an ePO machine, but no SQL machine."
            m_aasdk.Log.Error("${errMsg} ")
            m_errorMessages.add("${errMsg} ")
        }
        return m_errorMessages
    }

    public ArrayList<String> findBitnessOfProductsAndAssignments() {

        String errMsg = "Found 64 bit product assigned to a 32 bit"
        ArrayList<MachineInfo> machineInfos32Bit = m_aasdk.Config.machineInfos.findAll {
            it.bitness == Constants.BITNESS.X32
        }

        machineInfos32Bit.each {oneMachineInfo ->
            oneMachineInfo.deploymentItems.each {
                ArrayList<AppLayerItem> appItems = m_aasdk.Config.getAppLayerItemsByDeploymentItem(it)
                m_aasdk.Log.Info("size of ApplayerItems here is ${appItems.size()}")
                if(!appItems.isEmpty()) {
                    ArrayList<String> attrs = appItems[0].attrs
                    if(!attrs.isEmpty()) {
                        if(attrs.contains("64")) {
                            m_aasdk.Log.Info(appItems[0])
                            m_aasdk.Log.Error("${errMsg} Machine ${oneMachineInfo.name} and productName ${it.ArtifactId}")
                            m_errorMessages.add("${errMsg} Machine ${oneMachineInfo.name} and productName ${it.ArtifactId}")
                        }
                    }
                }
            }
        }
        return m_errorMessages
    }

    public ArrayList<String> findDuplicates(ArrayList<String> originalList) {

        ArrayList<String> nonUniqueElements = new ArrayList<String>()
        nonUniqueElements = originalList.findAll {a -> originalList.findAll {b -> b == a}.size() > 1}.unique()
        return nonUniqueElements
    }

}
