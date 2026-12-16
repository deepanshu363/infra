package com.mcafee.mis.aasdk.app.environment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

import java.text.SimpleDateFormat

/**
 * Created by psankara on 11/28/2017.
 */
class DYNAMIC_ENDPOINT extends Environment {

    DYNAMIC_ENDPOINT(Core aasdk, AppLayer appLayer) {
        super(aasdk, appLayer)
        podType = Constants.POD_TYPE.DYNAMIC_ENDPOINT
    }

    boolean Validate() {

        m_aasdk.Log.Debug("Inside DYNAMIC_ENDPOINT()")
        HashMap<String,String> errorMessagesToReturn =  new HashMap<>()

        if (Constants.POD_TYPE.DYNAMIC_ENDPOINT == m_aasdk.Config.getPodType()) {
            AppLayer appLayer = new AppLayer(m_aasdk)
            HashMap<String,String> errorMessages =  new HashMap<>()
            String timeStamp

            ArrayList<AppLayerItem> appLayerItems = m_aasdk.Config.getAppLayerItemsByDeploymentType(Constants.DEPLOYMENT_TYPE.EXTENSION).findAll{it.artifactId.contains("mar-workspace")}
            appLayerItems.each{
                m_aasdk.Log.Debug("applayer item name inside DYNAMIC_ENDPOINT.groovy() is ${it}")
            }

            ArrayList<Machine> ePOMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItems[0], Constants.ROLE_TYPE.EPO)
            ePOMachines.each {singleEPO ->
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, singleEPO.name)
                m_aasdk.Log.Info("Validating MARWorkspace on ePO ${singleEPO.name}")
                String errMessageDeploy = "Deployment health status check failed"
                String errMessageServer = "Server health status check failed"

                String workspaceExtVersion = appLayerItems[0].artifactVersion.toString()
                m_aasdk.Log.Info("mar extension version installed is ${workspaceExtVersion}")
                String targetExtVersion = "2.2.0.0"

                if(null == workspaceExtVersion) {
                    workspaceExtVersion = remoteCommands.GetExtVersion('mar-workspace')
                }
                if(workspaceExtVersion.startsWith("1") || workspaceExtVersion.startsWith("2.0")) {
                    //Verify health status for MARSERVER
                    ArrayList<Machine> marMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.MARSERVER)
                    if(marMachines.isEmpty()) {
                        //TODO: fail fatal here
                        timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                        errorMessages.put(timeStamp, "MAR machines list is empty")
                        return false
                    } else {
                        m_aasdk.Log.Info("Getting server health status for MARSERVER")
                        if(!remoteCommands.getServerHealth("MAR", marMachines[0].getIPAddress())) {
                            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                            errorMessages.put(timeStamp,"MAR ${errMessageServer}")
                        }
                        //Verify deployment status
                        m_aasdk.Log.Info("Getting MAR deployment health status")
                        if(!remoteCommands.getMARDeploymentStatus("MAR_INSTALL_FAILED")) {
                            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                            errorMessages.put(timeStamp,"MAR ${errMessageDeploy}")
                        }
                    }

                    //Verify health status for DXLBroker
                    ArrayList<Machine> DXLMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DXLBROKER)
                    if(DXLMachines.isEmpty()) {
                        timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                        errorMessages.put(timeStamp,"DXL machines list is empty")
                        return false
                    } else {
                        String brokerAgentGuid = remoteCommands.GetAgentGuid(DXLMachines[0].name)
                        m_aasdk.Log.Info("Getting server health status for DXLBROKER")
                        if(!remoteCommands.getServerHealth("DXL", brokerAgentGuid)) {
                            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                            errorMessages.put(timeStamp,"DXL ${errMessageServer}")
                        }
                        //Verify deployment status
                        m_aasdk.Log.Info("Getting DXL deployment health status")
                        if(!remoteCommands.getMARDeploymentStatus("DXL_INSTALL_FAILED")) {
                            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                            errorMessages.put(timeStamp,"DXL ${errMessageDeploy}")
                        }
                    }

                    //Verify health status for TIESERVER
                    ArrayList<Machine> TIEMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.TIESERVER)
                    if(TIEMachines.isEmpty()) {
                        //#TODO fail fatal here
                       // timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                       // errorMessages.put(timeStamp,"TIE machines list is empty")
                        return false
                    } else {
                        String TIEAgentGuid = remoteCommands.GetAgentGuid(TIEMachines[0].name)
                        m_aasdk.Log.Info("Getting server health status for TIESERVER")
                        if(!remoteCommands.getServerHealth("TIE", TIEAgentGuid)) {
                            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                            errorMessages.put(timeStamp,"TIE ${errMessageServer}")
                        }

                        //Verify health status for TMP
                        m_aasdk.Log.Info("Getting server health status for TMP")
                        if(!remoteCommands.getServerHealth("TMP", "All")) {
                            timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                            errorMessages.put(timeStamp,"TMP ${errMessageServer}")
                        }
                    }

                    //Verify deployment status
                    m_aasdk.Log.Info("Getting deployment health status")
                    if(!remoteCommands.getMARDeploymentStatus("DEPLOYMENT_ERROR")) {
                        timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                        errorMessages.put(timeStamp,"${errMessageDeploy}")
                    }

                    //Verify ENS deployment status
                    m_aasdk.Log.Info("Getting ENS deployment health status")
                    if(!remoteCommands.getMARDeploymentStatus("ENS_INSTALL_FAILED")) {
                        timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
                        errorMessages.put(timeStamp,"ENS ${errMessageDeploy}")
                    }

                } else {
                    m_aasdk.Log.Info("Checking MAR Workspace Server status")
                    HashMap<String,String> returnedMessages = remoteCommands.callMarHealthCheck("server", "status", "OK")
                    errorMessagesToReturn << returnedMessages

                    m_aasdk.Log.Info("Checking MAR Workspace Endpoint status")
                    ArrayList<Tuple> urlsAndValues = new ArrayList<Tuple>()
                    // urlsAndValues.add(new Tuple("DEPLOYMENT_PENDING", 0)) //#unnecessary check, as long as others pass we don't care
                    // urlsAndValues.add(new Tuple("INSTALL_PENDING", 0))
                    // urlsAndValues.add(new Tuple("READY_FOR_DEPLOYMENT", 0))
                    urlsAndValues.add(new Tuple("DEPENDENCY_ERRORS", 0))

                    if(!m_aasdk.Helper.compareVersions(workspaceExtVersion, targetExtVersion)) {
                        urlsAndValues.add(new Tuple("AGENT_VERSION_ISSUES_WIN", 0))
                        urlsAndValues.add(new Tuple("ESP_VERSION_ISSUES_WIN", 0))
                        urlsAndValues.add(new Tuple("TP_VERSION_ISSUES_WIN", 0))
                        urlsAndValues.add(new Tuple("HIP_VERSION_ISSUES_WIN", 0))
                    } else {
                        urlsAndValues.add(new Tuple("AGENT_VERSION_ISSUES", 0))
                        urlsAndValues.add(new Tuple("ESP_VERSION_ISSUES", 0))
                        urlsAndValues.add(new Tuple("TP_VERSION_ISSUES", 0))
                        urlsAndValues.add(new Tuple("HIP_VERSION_ISSUES", 0))
                    }

                    urlsAndValues.add(new Tuple("VSE_VERSION_ISSUES", 0))
                    urlsAndValues.add(new Tuple("DEPLOYMENT_ERROR", 0))
                    urlsAndValues.add(new Tuple("DXL_INSTALL_FAILED", 0))
                    urlsAndValues.add(new Tuple("ENS_INSTALL_FAILED", 0))
                    urlsAndValues.add(new Tuple("MAR_INSTALL_FAILED", 0))
                    urlsAndValues.add(new Tuple("TRACE_PLUGIN_DISABLED", 0))

                    urlsAndValues.each {oneTuple ->
                        String urlSuffix = oneTuple.get(0).toString()
                        String expectedStrValue = oneTuple.get(1).toString()

                        m_aasdk.Log.Info("url values is " + urlSuffix)
                        returnedMessages = remoteCommands.callMarHealthCheck("endpoint/${urlSuffix}", "counter", expectedStrValue)
                        errorMessagesToReturn << returnedMessages
                    }


                    m_aasdk.Log.Info("Checking MAR Workspace Extension status")
                    urlsAndValues = new ArrayList<Tuple>()
                    urlsAndValues.add(new Tuple("CloudLink", "OK"))
                    urlsAndValues.each {oneTuple ->
                        String urlSuffix = oneTuple.get(0).toString()
                        String expectedStrValue = oneTuple.get(1).toString()

                        returnedMessages = remoteCommands.callMarHealthCheck("extension/${urlSuffix}", "status", expectedStrValue)
                        errorMessagesToReturn << returnedMessages
                    }
                }
            }
        }

        appLayer.writePodBuildResultsFile(errorMessagesToReturn)

        return errorMessagesToReturn.size() == 0
    }
}

