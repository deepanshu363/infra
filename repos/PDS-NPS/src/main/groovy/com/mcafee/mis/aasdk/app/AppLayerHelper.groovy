package com.mcafee.mis.aasdk.app

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.service.aws.AWSService
import com.mcafee.mis.aasdk.service.aws.AWSServiceConfig

import javax.net.ssl.HttpsURLConnection

/**
 * Class for all of the AppLayer helper methods.
 */
class AppLayerHelper {
    private OSLayer m_osLayer = null
    private static Core m_aasdk = null
    private boolean m_limitToControllerOnly = false
    private boolean m_bps

    AppLayerHelper(Core aasdk, OSLayer osLayer, boolean controllerOnly, boolean bps) {
        m_aasdk = aasdk
        m_osLayer = osLayer
        m_limitToControllerOnly = controllerOnly
        m_bps = bps
    }

    boolean getControllerOnly() { return m_limitToControllerOnly }
    void setControllerOnly(boolean value) { m_limitToControllerOnly = value }


    public void finalize() throws Throwable {
        if (this.m_osLayer != null) {
            this.m_osLayer.finalize()
        }
    }

    public OSLayer getOSLayer() {
        return this.m_osLayer
    }

    ArrayList<Machine> getMachinesForAppLayerItem(AppLayerItem oneAppLayerItem, Constants.ROLE_TYPE matchingRole = null) {
        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()
        if(null == oneAppLayerItem) {
            return machinesToReturn
        }

        ArrayList<Machine> allMachines
        if (this.m_limitToControllerOnly) {
            allMachines = this.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        } else {
            allMachines = this.getOSLayer().getMachines(false)
        }

        m_aasdk.Log.Trace("Finding machines for appLayerItem: ${oneAppLayerItem} Matching on ROLE: ${matchingRole}")

        allMachines.each { theMachine ->
            ArrayList<DeploymentItem> itemsFromTheMachine = theMachine.getDeploymentItems().findAll {
                if(null != it.ArtifactId && it.ArtifactId == oneAppLayerItem.artifactId && it.CDAProductId == oneAppLayerItem.cDAProductId) {
                    return true
                } else if (null == it.ArtifactId && it.CDAProductId == oneAppLayerItem.cDAProductId) {
                    return true
                }
            }
            if (itemsFromTheMachine.size() > 0) {
                m_aasdk.Log.Trace("Machine theItemFromTheMachine: ${itemsFromTheMachine}")
            }

            itemsFromTheMachine.each {oneItemFromMachine ->

                if(m_aasdk.Config.getSchemaVersion() >= 3) {
                    if(null != oneItemFromMachine.ArtifactId && oneItemFromMachine.ArtifactId == oneAppLayerItem.artifactId && oneItemFromMachine.CDAProductId == oneAppLayerItem.cDAProductId && oneItemFromMachine.artifactType == oneAppLayerItem.deploymentType.id) {
                        m_aasdk.Log.Info("Adding this machine ${theMachine.getName()} for deploying ${oneItemFromMachine}")
                        machinesToReturn.add(theMachine)
                    } else {
                        if(Constants.DEPLOYMENT_TYPE.APPSERVER == oneAppLayerItem.deploymentType && "Application" == oneItemFromMachine.artifactType && null != oneItemFromMachine.ArtifactId && oneItemFromMachine.ArtifactId == oneAppLayerItem.artifactId && oneItemFromMachine.CDAProductId == oneAppLayerItem.cDAProductId) {
                            m_aasdk.Log.Info("Adding this machine ${theMachine.getName()} for deploying ${oneItemFromMachine}. It's an AppServer.")
                            machinesToReturn.add(theMachine)
                        }
                    }
                } else {
                     ArrayList<String> attrsFromMachineItem = new ArrayList<String>(oneItemFromMachine.attrs)
                ArrayList<String> attrsFromMachineItemCopyTwo = new ArrayList<String>(oneItemFromMachine.attrs)
                // Add APPSERVER or ENDPOINT depending on client-ness
                if (oneAppLayerItem.attrs.contains("ENDPOINT") || oneAppLayerItem.attrs.contains("APPSERVER")) {
                    if (theMachine.getRole() == Constants.ROLE_TYPE.CLIENT) {
                        attrsFromMachineItem.add("ENDPOINT")
                        attrsFromMachineItemCopyTwo.add("ENDPOINT")
                    } else {
                        attrsFromMachineItem.add("APPSERVER")
                        attrsFromMachineItemCopyTwo.add("APPSERVER")
                    }
                }

                if (oneAppLayerItem.attrs.contains("32") || oneAppLayerItem.attrs.contains("64")) {
                    if(!(oneItemFromMachine.attrs.contains("32") || oneItemFromMachine.attrs.contains("64")) && oneItemFromMachine.ArtifactId == null) {
                        if(theMachine.getOSBitness() == Constants.BITNESS.X32) {
                            attrsFromMachineItem.add("32")
                            attrsFromMachineItemCopyTwo.add("32")
                        } else {
                            attrsFromMachineItem.add("64")
                            attrsFromMachineItemCopyTwo.add("64")
                        }
                    }
                }

                boolean allMatch = true

                // If the AppLayerItem *has* Attrs, then ensure we match them all
                if(oneAppLayerItem.attrs.size() > 0) {
                    m_aasdk.Log.Debug("Match on ${theMachine.getOSVersion().getId()} first...")
                    // Add OSVersion (WIN81, CENTOS6X, MAC109, etc) to the attributes we're trying to match...
                    attrsFromMachineItem.add(theMachine.getOSVersion().getId())

                    // Ensure we match *all* attributes requested in the Machine item
                    attrsFromMachineItem.each {oneAttrFromMachine ->
                        if(allMatch && !oneAppLayerItem.attrs.contains(oneAttrFromMachine)) {
                            m_aasdk.Log.Trace("${oneAppLayerItem.attrs} does not contain ${oneAttrFromMachine}")
                            allMatch = false
                        }
                    }

                    // We didn't match with OSVersion, so try to match with OSType instead...
                    if(!allMatch) {
                        allMatch = true

                        m_aasdk.Log.Debug("Match on ${theMachine.getOSType().getId()} second...")
                        // Add OSType (WINDOWS, LINUX, MAC) to the attributes we're trying to match...
                        attrsFromMachineItemCopyTwo.add(theMachine.getOSType().getId())

                        // Ensure we match *all* attributes requested in the Machine item
                        attrsFromMachineItemCopyTwo.each {oneAttrFromMachineTwo ->
                            if(allMatch && !oneAppLayerItem.attrs.contains(oneAttrFromMachineTwo)) {
                                m_aasdk.Log.Trace("${oneAppLayerItem.attrs} does not contain ${oneAttrFromMachineTwo}")
                                allMatch = false
                            }
                        }
                    }
                } else {
                    m_aasdk.Log.Debug("AppLayerItem ${oneAppLayerItem.name} does not contain any Attrs: ${oneAppLayerItem.attrs}")
                }

                if (allMatch) {
                    if(null != matchingRole) {
                        if(theMachine.getRole() == matchingRole) {
                            machinesToReturn.add(theMachine)
                        }
                    } else {
                        machinesToReturn.add(theMachine)
                    }
                }

                attrsFromMachineItem.removeAll()
                attrsFromMachineItemCopyTwo.removeAll()
                }
            }
        }

        if (machinesToReturn.size() > 0) {
            m_aasdk.Log.Trace("Machines for appLayerItem: ${oneAppLayerItem}:")
            machinesToReturn.each {
                m_aasdk.Log.Trace(" Host: ${it.getName()}")
            }
        } else {
            m_aasdk.Log.Trace("No machine requested appLayerItem: ${oneAppLayerItem}")
        }
        return machinesToReturn
    }

    public HttpsURLConnection proxiedHttpsConnection(URL url) {
        //URL url = new URL("https://scsp.preprod.mvision.mcafee.com/Mcafee.Saas.SupportPortal/InternalApi/CreateOrder")

        Proxy proxy = new Proxy(Proxy.Type.HTTP,
                new InetSocketAddress(
                        m_aasdk.Config.getInternalProxy(),
                        m_aasdk.Config.getInternalProxyPort()))
        HttpsURLConnection httpConnection = (HttpsURLConnection) url.openConnection(proxy)
        return httpConnection
    }

    boolean waitForEPOCoreReadyStatus(int timeoutInMinutes) {
        m_aasdk.Log.Trace("AppLayerHelper -> waitForEPOCoreReadyStatus() | timeoutInMinutes: ${timeoutInMinutes}")
        String epoUiUrl = m_aasdk.Config.createMvisionEPOUrl()
        long endTime = System.currentTimeMillis() + Constants.minutesToMilliseconds(timeoutInMinutes)
        while(System.currentTimeMillis() < endTime) {
            if (isEpocoreStatusReady(epoUiUrl)) {
                return true
            } else {
                long sleepTime = getSleepInterval(endTime)
                m_aasdk.Log.Info("AppLayerHelper -> waitForEPOCoreReadyStatus() | Sleeping for ${Math.rint(sleepTime/1000)} seconds")
                Thread.sleep(sleepTime)
            }
        }
        return false
    }

    boolean isEpocoreStatusReady(String epoUiUrl) {
        HttpsURLConnection httpConnection
        String url = "${epoUiUrl}/EPOCore/ready-status"
        m_aasdk.Log.Trace("AppLayerHelper -> isEpoStatusReady() | Attempting http GET at ${url}...")
        try {
            httpConnection = proxiedHttpsConnection(url.toURL())
            httpConnection.setReadTimeout( Constants.secondsToMilliseonds(20) )

            m_aasdk.Log.Trace("AppLayerHelper -> isEpoStatusReady() | http get to ${url} got responseCode=${httpConnection.getResponseCode()}, responseMessage=${httpConnection.getResponseMessage()}")
            if (200 == httpConnection.getResponseCode()) {
                BufferedReader br = new BufferedReader(new InputStreamReader(httpConnection.getInputStream()))
                String responseContent = br.getText()
                m_aasdk.Log.Trace("AppLayerHelper -> isEpoStatusReady() | http get to ${url} got responseContent=${responseContent}")
                return responseContent.equalsIgnoreCase("PluginsInitialized")
            }

        } catch (Exception exception) {
            m_aasdk.Log.Trace("AppLayerHelper -> isEpoStatusReady(): Got exception ${exception.message}")
        } finally {
            if (null != httpConnection) {
                httpConnection.disconnect()
            }
        }
        return false
    }

    static long getSleepInterval(long endTime) {
        // TODO: Deprecate this and use the one from Helper class instead
        long diff = ((endTime - System.currentTimeMillis()) / 15).toInteger()
        int diff_secs = (diff/1000).toInteger()
        return (diff_secs > 30  ? diff : 30000)
    }

    AWSService createAWSService(){
        String accessKey = m_aasdk.Config.getUserParamItem("aws_access_key")
        String secretAccessKey = m_aasdk.Config.getUserParamItem("aws_secret_access_key")
        String region = m_aasdk.Config.getUserParamItem("aws_default_region")
        String proxy = m_aasdk.Config.getInternalProxy()
        int port = m_aasdk.Config.getInternalProxyPort()
        AWSServiceConfig config = new AWSServiceConfig(accessKey, secretAccessKey, region, proxy, port)
        return new AWSService(m_aasdk, config)
    }

    boolean waitForAllEC2InstancesToBeRunning(AWSService service, String podName, int timeoutInMinutes = 60) {
        m_aasdk.Log.Trace("AppLayerHelper -> waitForAllEC2InstancesToBeRunning()")
        long endTime = System.currentTimeMillis() + Constants.minutesToMilliseconds(timeoutInMinutes)
        while(System.currentTimeMillis() < endTime) {
            if (service.getEC2InstancesForPod(podName, "running", false).isEmpty()) {
                m_aasdk.Log.Info("AppLayerHelper -> waitForAllEC2InstancesToBeRunning(): All the EC2 instances for pod ${podName} are now running.")
                return true
            } else {
                long sleepTime = getSleepInterval(endTime)
                m_aasdk.Log.Info("AppLayerHelper -> waitForAllEC2InstancesToBeRunning(): Sleeping for ${Math.rint(sleepTime/1000)} seconds.")
                Thread.sleep(sleepTime)
            }
        }
        return false
    }
}
