package com.mcafee.mis.aasdk.app.deployer

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.applications.Application
import com.mcafee.mis.aasdk.app.packages.Package
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine

/**
 * Class that contains the loader methods for all of the Deployer Types
 */
class DeployerLoader {

    private static Core m_aasdk = null
    private AppLayer m_appLayer = null // TODO: Refactor AppLayer so that we don't have this circular AppLayer -> AppLayerItem -> AppLayer stuff
    private boolean m_bps = false
    private String m_classRoot = ""
    private ArrayList<Machine> m_machines = null

    DeployerLoader(Core aasdk, AppLayer appLayer, boolean bps, String classRoot = Helper.m_classRoot, ArrayList<Machine> machines = null) {
        m_aasdk = aasdk
        m_appLayer = appLayer
        m_bps = bps
        m_classRoot = classRoot
        m_machines = machines
    }

    // Applications
    ArrayList<Application> GetApplicationDeployers(ArrayList<AppLayerItem> appLayerItems) {
        ArrayList<Application> appDeployers = new ArrayList<Application>()

        appLayerItems.each { appLayerItem ->
            if (appLayerItem.deploymentType == Constants.DEPLOYMENT_TYPE.APPLICATION) {
                appDeployers.add(GetApplicationForAppLayerItem(appLayerItem))
            }
        }

        return appDeployers
    }

    Application GetApplicationForAppLayerItem(AppLayerItem appLayerItem, ArrayList<Machine> machines = new ArrayList<Machine>()) {
        ArrayList<Machine> machinesToUse
        if (machines.isEmpty()) {
            machinesToUse = m_machines
        } else {
            machinesToUse = machines
        }

        try {
            // Try the artifactId first to check for an override
            try {
                Object theInstance = new Helper(m_aasdk.Log, m_classRoot).getClassForApplication(appLayerItem.artifactId).newInstance(m_aasdk, m_appLayer, appLayerItem, machinesToUse, m_bps)
                m_aasdk.Log.Info("Overriding Application Installer: ${appLayerItem.artifactId}")
                return theInstance as Application
            } catch(Exception ignored) {
                // Try the name next to check for an override
                Object theInstance = new Helper(m_aasdk.Log, m_classRoot).getClassForApplication(appLayerItem.name).newInstance(m_aasdk, m_appLayer, appLayerItem, machinesToUse, m_bps)
                m_aasdk.Log.Info("Overriding Application Installer: ${appLayerItem.name}")
                return theInstance as Application
            }
        } catch(Exception ignored) {
            // use the defult Application class since there were no overrides
            return new Application(m_aasdk, m_appLayer, appLayerItem, machinesToUse, m_bps)
        }
    }

    // Packages
    Package GetPackageDeployerForAppLayerItem(AppLayerItem appLayerItem, ArrayList<Machine> machines) {
        try {
            Object theInstance = new Helper(m_aasdk.Log, m_classRoot).getClassForPackage(appLayerItem.artifactId).newInstance(m_aasdk, m_appLayer, appLayerItem, machines, m_bps)
            m_aasdk.Log.Info("Overriding Package Deployer: ${appLayerItem.artifactId}")
            return theInstance as Package
        } catch(Exception ex) {
            m_aasdk.Log.Trace(ex.message)
            return new Package(m_aasdk, m_appLayer, appLayerItem, machines, m_bps)
        }
    }
}
