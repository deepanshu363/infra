package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine

class SOServer extends AppServer{
    SOServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps){
        super(aasdk, appLayer, theMachine, ali, bps)
        role = Constants.ROLE_TYPE.SOSERVER
    }

    boolean Install() {
        /*
        // Fetch machine with role SOSERVER
        boolean wasProvisioned = false

        String ovaPath = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(this.appLayerItem), this.appLayerItem.getPath())
        m_aasdk.Log.Info("SOServer: ovaPath = "+ovaPath)

        // Provision the machine using the ovf and properties
        wasProvisioned = machine.provisionMachineWithOva(ovaPath, null, Constants.minutesToSeconds(60))
        if (wasProvisioned) {
            m_aasdk.Log.Info("SOServer: Provisioning SUCCESS.")
        }
        */
        m_aasdk.Log.Info("SO Server Install")
        boolean overallSuccess = false
        if(m_aasdk.Config.isOnPrem()) {
            overallSuccess = doCommonOnPremAppServerProvision(2)
            if(!overallSuccess) {
                addMachineListToFailedMachines()
            }
            m_aasdk.Log.Info("SO Server Install: ${overallSuccess}")
        } else {
            m_aasdk.Log.Warn("Skipping SO Server install, not available in this environment ${m_aasdk.Config.getPodType()}")
            overallSuccess = true
        }

        m_aasdk.Log.Info("SOServer: Status - ${overallSuccess}...")
        return overallSuccess
    }

    protected boolean InitialProvision(Machine machine) {
        boolean wasProvisioned = false
        if(null == appLayer) {
            m_aasdk.Log.Error("Invalid argument, applayer = null")
            return false
        }

        String timingName = "ProvisionAppServer ${appLayerItem.name} ${machine.machineInfo.masterVM} ${machine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
        try {
            m_aasdk.Log.StartTiming(timingName)

            Machine ctrl = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0)

            String machineName = machine.getName()
            String machineFqdn = machine.getFqdn()
            String initialMachineDomain = ctrl.getDomain()
            String initialMachineFqdn = machineName+"."+initialMachineDomain
            m_aasdk.Log.Info("InitialProvision of ${machineName}")
            m_aasdk.Log.Info("Initial fqdn:  ${initialMachineFqdn}")
            if (machineFqdn.compareToIgnoreCase(initialMachineFqdn)!=0) {
                m_aasdk.Log.Info("Will change fqdn to ${machineFqdn} after configuration")
            }

            String ovfFile = null
            String ovfPath = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(this.appLayerItem), "${this.appLayerItem.getPath()}_ova")
            File ovaFolder = new File(ovfPath)
            if( !ovaFolder.exists() ) {
                m_aasdk.Log.Info("ovf path ${ovfPath} doesn't exist.  Creating it.")
                ovaFolder.mkdirs()
            }
            else {
                File[] ovfFiles = ovaFolder.listFiles(new FilenameFilter()
                {
                    @SuppressWarnings('GrUnnecessaryPublicModifier')
                    public boolean accept(File dir, String name)
                    {
                        return name.endsWith(".ovf")
                    }
                })
                if (ovfFiles.length > 0)
                    ovfFile = ovfFiles[0].getAbsolutePath()
            }

            if(ovfFile != null) {
                m_aasdk.Log.Info("ovf file found.  Skipping unzip.")
            } else {
                String ovaPath = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(this.appLayerItem), this.appLayerItem.getPath())
                m_aasdk.Log.Info("unzipping ${ovaPath} to ${ovfPath}")
                if(!ctrl.unzip(ovaPath,ovfPath,false)){
                    m_aasdk.Log.Error("failed to unzip SO Server ova.")
                    Helper.safeDeleteDir(ovaFolder)
                    return false
                }

                File[] ovfFiles = ovaFolder.listFiles(new FilenameFilter()
                {
                    @SuppressWarnings('GrUnnecessaryPublicModifier')
                    public boolean accept(File dir, String name)
                    {
                        return name.endsWith(".ovf")
                    }
                })
                if (ovfFiles.length > 0) {
                    ovfFile = ovfFiles[0].getAbsolutePath()
                } else {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Unable to find SO Server OVF files in ${ovfPath}")
                    return false
                }
            }

            m_aasdk.Log.Info("found ovf file ${ovfFile} in folder ${ovfPath}")

            //Provision the machine using the ovf and properties
            wasProvisioned = machine.provisionMachineWithOva(ovfFile, null, Constants.minutesToSeconds(60))
            if (wasProvisioned) {
                //Only delete the unzipped ova files if provisioning succeeded.
                // This will speed things up for failure cases by skipping the unzip on a retry
                Helper.safeDeleteDir(ovaFolder)
            }

        } catch(Exception e){
            m_aasdk.Log.Error("Exception occured in SO Server InitialProvision(). Message: ${e.message}", e)
            wasProvisioned = false
        } finally {
            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("ProvisionAppServer", timingName, wasProvisioned, machine.getMachineInfo())
        }

        m_aasdk.Log.Info("InitialProvision of ${machine}: ${wasProvisioned}")
        return wasProvisioned
    }
}
