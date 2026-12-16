package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.mcafee.mis.aasdk.os.provision.vsphere.VSphereBase
import com.mcafee.mis.aasdk.os.provision.vsphere.VCenterBase

class Wrappers {
    static Core m_aasdk

    Wrappers(Core aasdk) {
        m_aasdk = aasdk
    }

    static boolean CloneWrapperRepo() {
        Credential cred = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICETRELLIXGIT)
        String wrapperDirectory = "${m_aasdk.Config.getAutomationDir()}\\Automation\\wrappers"
        String wrapperUrl = m_aasdk.Config.getWrapperURL()
        boolean toRet

        m_aasdk.Log.Info("Attempting to delete ${wrapperDirectory} to make sure it's empty")
        File dir = new File(wrapperDirectory)
        boolean res = dir.deleteDir()
        if(!res) {
            m_aasdk.Log.Error("Wrappers directory is not empty and cannot be deleted or cloned to with Git")
            return false
        }
        m_aasdk.Log.Info("Attempting to create ${wrapperDirectory}")
        res = dir.mkdirs()
        if(!res) {
            m_aasdk.Log.Error("Wrappers directory not created successfully and cannot be cloned to with Git")
            return false
        }

        GIT git = new GIT(m_aasdk)
        try {
            toRet = git.cloneGitRepository(cred, wrapperUrl, wrapperDirectory, m_aasdk.Config.getWrapperBranch())
        } catch(Exception ex) {
            m_aasdk.Log.Error("Exception caught while attempting to clone the wrapper repo: ${ex.toString()}")
            return false
        }
        if(toRet) {
            m_aasdk.Log.Info("Successfully checked out from Git: ${wrapperUrl}")
        } else {
            m_aasdk.Log.Error("Unable to check out from Git: ${wrapperUrl}")
        }
        return toRet
    }

    private static boolean extractWrappers() {
        // Unzip and Copy CDA Wrappers to the proper location
        m_aasdk.Log.Info("Unzipping CDAWrappers to the wrapper directory")
        AppLayerItem wrapperali = m_aasdk.Config.getAppLayerItemsByName("CDAWrappers").get(0)
        String wrapperArtifactLocation = m_aasdk.Config.joinPaths(m_aasdk.Config.getArtifactDirectory(), "CDAWrappers-${wrapperali.version}", wrapperali.relativeLocalPathToActualArtifact())
        m_aasdk.Log.Info("Wrapper artifact location: ${wrapperArtifactLocation}")

        ArrayList<Machine> ctrls = new OSLayer(m_aasdk).getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        String wrapperDirectory = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "Automation", "wrappers")

        boolean toRet = true
        ctrls.each {oneMach ->
            if(m_aasdk.Config.isStageOrProdUpgrade()) {
                if(oneMach.getProvisionType() == Constants.PROVISION_TYPE.VSPHERE) {
                    VSphere vsphereProv = oneMach.getProvision() as VSphere
                    vsphereProv.setVSphereUrl(new URL("${m_aasdk.Config.getVCenterHostname(oneMach.machineInfo)}/sdk"))
                }
            }

            boolean res = false
            if(oneMach.dirExists(wrapperDirectory)) {
                res = oneMach.deleteDirectory(wrapperDirectory)
                if(!res) {
                    m_aasdk.Log.Error("Wrappers directory was not deleted")
                }
            }

            if(!oneMach.fileExists(wrapperArtifactLocation)) {
                res = oneMach.uploadFile(wrapperArtifactLocation, wrapperArtifactLocation)
                if(!res) {
                    m_aasdk.Log.Error("Unable to upload artifact to CTRL machine ${oneMach.getName()}")
                    toRet &= false
                }
            }
            res = oneMach.unzip(wrapperArtifactLocation, wrapperDirectory, false)
            if(!res) {
                m_aasdk.Log.Error("Unable to unzip CDAWrappers artifact!")
                toRet &= false
            } else {
                m_aasdk.Log.Info("CDAWrappers were successfully unzipped to ${wrapperDirectory} on ${oneMach.getName()}")
            }
        }
        return toRet
    }

    static boolean isWrapperBuildPresent() {
        ArrayList<AppLayerItem> list = m_aasdk.Config.getAppLayerItemsByName("CDAWrappers")
        return (null != list && list.size() > 0)
    }

    static boolean UnzipOrCloneWrappers() {
        boolean doClone = false
        if(isWrapperBuildPresent()) {
            m_aasdk.Log.Info("CDAWrappers build is present")
            if(extractWrappers()) {
                m_aasdk.Log.Info("CDAWrappers build was extracted")
            } else {
                m_aasdk.Log.Info("CDAWrappers build was not extracted")
                doClone = true
            }
        } else {
            m_aasdk.Log.Info("CDAWrappers build is not present")
            doClone = true
        }
        if(doClone) {
            m_aasdk.Log.Info("CDAWrappers will be cloned from GitHub")
            return CloneWrapperRepo()
        }
        return true
    }
}