package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer

import java.text.SimpleDateFormat

public class AMCORDAT2000 extends Package {
    AMCORDAT2000(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 60000, Map<String, String> deployPackageActions = null) {
        boolean result = false
        OSLayer m_osLayer = new OSLayer(m_aasdk)
        EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, m_osLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)[0].name)

        m_aasdk.Log.Debug("${appLayerItem.artifactId} doDeploy()")
        if (m_aasdk.Config.isOnPrem()) {
            result = super.deployToEndpointsOnPrem(appLayerItem, machinesToDeploy, taskName, timeout, deployPackageActions)
        }

        m_aasdk.Log.Info("Sleeping 10 seconds before waking machines...")
        Thread.sleep(Constants.secondsToMilliseonds(10))
        // Wake all systems... at once.
        remoteCommands.WakeUpAgent(machinesToDeploy.collect{ it.getName() }.join(","), 3)

        m_aasdk.Log.Info("Validating AMCORDAT2000 deployment by comparing DAT version deployed with ${appLayerItem.artifactVersion}")
        ArrayList<Machine> systemsToWaitFor = new ArrayList<Machine>()
        machinesToDeploy.each { systemsToWaitFor.add(it) }
        long elapsedTimeout = 0
        long startTime = System.currentTimeMillis()
        while(System.currentTimeMillis() < startTime + timeout && systemsToWaitFor.size() > 0) {
            ArrayList<Machine> systemsFound = new ArrayList<Machine>()
            systemsToWaitFor.each {endpoint ->
                String datVersion = null
                String productCode = null
                try {
                    def parsedJson = remoteCommands.GetProductProperties(endpoint.name)
                    if(null == parsedJson) {
                        throw new Exception("GetProductProperties returned null")
                    }

                    parsedJson.each {
                        if(it.value.get("ProductProperties").get("ProductCode").get("PValue").toString().contains('ENDP_AM_')) {
                            datVersion = it.value.get("ProductProperties").get("General.szDATVersion").get("PValue").toString()
                            productCode = it.value.get("ProductProperties").get("ProductCode").get("PValue").toString()
                            m_aasdk.Log.Debug("DAT version for ${productCode} on ${endpoint.name}: ${datVersion}")
                            if(datVersion == null || !appLayerItem.artifactVersion.contains(datVersion)) {
                                m_aasdk.Log.Warn("AMCORDAT2000 ${appLayerItem.artifactVersion} deployment on ${endpoint.name} retrieved DAT version ${datVersion}")
                            } else {
                                systemsFound.add(endpoint)
                            }
                        }
                    }
                } catch(Exception e) {
                    m_aasdk.Log.Warn("Unable to determine DAT version on ${endpoint.name}: ${e.toString()}")
                }
            }
            systemsToWaitFor.removeAll(systemsFound)
            if(systemsToWaitFor.size() > 0) {
                m_aasdk.Log.Info("Still waiting for ${appLayerItem.name} ${appLayerItem.path} on systems: ${systemsToWaitFor.collect{it.name}}")
                Thread.sleep(10000)
                elapsedTimeout += 10000

                // Wake remaining machines (every 2.5 minutes) using ePO
                if((elapsedTimeout % 150000L) == 0L) {
                    // Wake all remaining systems via ePO.
                    remoteCommands.WakeUpAgent(systemsToWaitFor.collect{ it.getName() }.join(","), 3)
                } else if((elapsedTimeout % 120000L) == 0L) {
                    systemsToWaitFor.each {
                        m_aasdk.Log.Debug("Asking for prop collection machine: ${it.getName()}")
                        it.cmdAgentCollectProperties()
                    }
                } else if((elapsedTimeout % 60000L) == 0L) {
                    systemsToWaitFor.each {
                        m_aasdk.Log.Debug("Waking machine: ${it.getName()}")
                        it.cmdAgentCheckPolicies()
                        Thread.sleep(100)
                        it.cmdAgentEnforcePolicies()
                    }
                }
            } else {
                m_aasdk.Log.Info("Everything should be deployed for ${appLayerItem.name} on ${systemsFound.collect{ it.getName() }}")
            }
        }
        failedMachines.addAll(systemsToWaitFor)

        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Warn("AMCORDAT2000 ${appLayerItem.artifactVersion} was deployed but did not match the retrieved DAT versions on endpoints - ${failedMachines}.")
            String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
            Map<String, String> messagesToReturn = new HashMap<>()
            messagesToReturn.put(timeStamp,"AMCORDAT2000 ${appLayerItem.artifactVersion} was deployed but did not match the retrieved DAT versions on endpoints - ${failedMachines}.")
            this.appLayer.writePodBuildResultsFile(messagesToReturn)
        }
        return result
    }
}
