package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.os.Machine

class MvisionData {
    static Core m_aasdk
    static AppLayer m_appLayer

    MvisionData(Core aasdk, AppLayer appLayer) {
        m_aasdk = aasdk
        m_appLayer = appLayer
    }


    Map<String, String> parseMvisionPodOutput() {

        ArrayList<Machine> controllerMachines = m_appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        Machine mvisionEPOMachine
        if(!controllerMachines.isEmpty()) {
            mvisionEPOMachine = controllerMachines[0]
        }

        String localGitAWSDir = m_aasdk.getConfig().joinPaths(m_aasdk.getConfig().getAutomationDir(), "AWS")
        String fullPathToMvisionPodOutput = m_aasdk.getConfig().joinPaths(localGitAWSDir,"saas-${m_aasdk.getConfig().getMvisionPodName().toLowerCase()}-output.txt")

        Map<String, String> fileContents = new HashMap<String, String>()

        //Download the file and then parse
        if(mvisionEPOMachine && !mvisionEPOMachine.downloadFile(fullPathToMvisionPodOutput, fullPathToMvisionPodOutput)) {
            m_aasdk.Log.Error("We couldn't download the file")
            return fileContents
        }

        ArrayList<String> list = new ArrayList<>()
        new File(fullPathToMvisionPodOutput).readLines().each {
            list = it.tokenize("=")
            if(list.size() >= 1) {
                fileContents.put(list[0], list[1])
            } else {
                m_aasdk.Log.Debug("list inside parseMvisionPodOutput() ${list}")
            }
        }

        fileContents.each {k, v -> m_aasdk.Log.Debug("${k}:${v}")}
        m_aasdk.Log.Debug("We set the podinfo in config via setMvisionPodInfo()")
        m_aasdk.getConfig().setMvisionPodInfo(fileContents)

        return fileContents

    }

    String getMvisionPodInfo(String searchText) {

        Map<String, String> podInfo = m_aasdk.getConfig().getMvisionPodInfo()
        if(podInfo.isEmpty()){
            m_aasdk.Log.Warn("MvisionPodInfo Map is empty, let's try fetching it from controller")
            podInfo = parseMvisionPodOutput()
        }
        String toReturn = null
        if(!podInfo.isEmpty()) {
            podInfo.keySet().each {key ->
                if(key.toLowerCase().contains(searchText.toLowerCase())) {
                    toReturn = podInfo[key]
                }
            }
        }
        m_aasdk.Log.Info("User asked for ${searchText}, value to return is ${toReturn}")
        return toReturn
    }

    LinkedHashMap<String, String> parseMvisionTenantOutput() {

        ArrayList<Machine> controllerMachines = m_appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        Machine mvisionEPOMachine
        if(!controllerMachines.isEmpty()) {
            mvisionEPOMachine = controllerMachines[0]
        }

        String fullPathToMvisionPodOutput = m_aasdk.getConfig().joinPaths(m_aasdk.getConfig().getAutomationDir(), "tenantOutput.json")

        LinkedHashMap<String, String> fileContents = new HashMap<String, String>()

        //Download the file and then parse
        if(mvisionEPOMachine && !mvisionEPOMachine.downloadFile(fullPathToMvisionPodOutput, fullPathToMvisionPodOutput)) {
            m_aasdk.Log.Error("We couldn't download the file")
            return fileContents
        }

        ArrayList<String> list = new ArrayList<>()
        new File(fullPathToMvisionPodOutput).readLines().each {
            list = it.tokenize(":")
            if(list.size() >= 1) {
                fileContents.put(list[0], list[1])
            } else {
                m_aasdk.Log.Debug("list inside parseMvisionPodOutput() ${list}")
            }
        }

        fileContents.each {k, v -> m_aasdk.Log.Debug("${k}:${v}")}
        m_aasdk.Log.Debug("We set the podinfo in config via parseMvisionTenantOutput() and ${fileContents}")
        m_aasdk.getConfig().setMvisionTenantInfo(fileContents)

        return fileContents

    }

}
