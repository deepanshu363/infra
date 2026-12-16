package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.GIT
import com.mcafee.mis.aasdk.os.Machine

/**
 * Created by psankara on 10/18/2017.
 */
class BASR extends CDABase {
    String basrContentDir = null

    BASR(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installationDir = "C:\\BASR"
        if (m_aasdk.Config.isStageOrProdUpgrade()) {
            serviceName = "BASR"
        } else {
            serviceName = "BASRService"
        }
        executablePath = "${installationDir}\\BASR.exe"
        basrContentDir =   installationDir +"\\content"
    }



    boolean doInstall() {
        boolean overallResult = true

        if(appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem).size() > 0) {
            machineList.each {theMachine ->
                if(theMachine.role == Constants.ROLE_TYPE.INTEROPJMS) {
                    m_aasdk.Log.Info("applayer item name inside BASR class ${appLayerItem.name}")
                    if(!super.doInstall()) {
                        m_aasdk.Log.Error("Installation of BASR application on ${theMachine} failed")
                        overallResult &= false
                        return
                    }
                    
                    if(!deployBasrWebsite()) {
                        m_aasdk.Log.Error("Failed to deploy BASR Website")
                        overallResult &= false
                        return
                    }
                }
            }
        }
        
        return overallResult
    }

    boolean doUpgrade(){
        // TODO: Is this really required now that prod checks-out from Source control (SVN)
        if(!super.backupAppFolder(machineList[0], "C:\\BASR")){
            m_aasdk.Log.Error("failed to backup ${appLayerItem.name}, upgrade will not continue")
            return false
        }
        if(!super.updateService(machineList[0])) {
            m_aasdk.Log.Info("failed to upgrade ${appLayerItem.name} service")
            return false
        }
        if(!deployBasrWebsite()) {
            m_aasdk.Log.Error("Failed to deploy BASR Website")
            return false
        }
        return true
    }

    static boolean deployBasrWebsite() {
        AppLayer appLayer = new AppLayer(m_aasdk, false, false)
        Machine targetMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.INTEROPJMS)[0]
        String cloneToDirPath = m_aasdk.Config.getAutomationDir() + "\\BStar"
        String srcDir = cloneToDirPath + "\\BASR\\Website"
        String destDir = "C:\\BASRWebsite"

        //Remove website and delete BASRWebsite dir
        if(stopBasrWebsite(targetMachine)) {
            boolean res = removeBasrWebsite(targetMachine)
            if(!res) {
                m_aasdk.Log.Error("Unable to remove BASR Website on ${targetMachine.name}")
            }
        }
        if(targetMachine.dirExists(destDir)) {
            boolean bResult = targetMachine.deleteDirectory(destDir)
            if(!bResult) {
                m_aasdk.Log.Error("Unable to remove the BASR Website folder ${destDir} on ${targetMachine.name}")
            } else {
                m_aasdk.Log.Info("Successfully removed the BASR Website folder ${destDir} on ${targetMachine.name}")
            }
        }

        // Check out source to controller
        String gitPath = "https://github-lvs.${m_aasdk.Config.getCorpzoneDomain()}/newco/BStar.git"

        GIT git  = new GIT(m_aasdk)
        if(!git.cloneGitRepository(m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICEGIT), gitPath, cloneToDirPath)) {
            m_aasdk.Log.Error("deployBasrWebsite() Failed to checkout BASR Website Source from ${gitPath} to ${destDir}")
            return false
        }
        
        // Copy source to jms machine
        if(!targetMachine.uploadDirectory(srcDir, destDir)) {
            m_aasdk.Log.Error("Failed to copy BASR Website Source to ${targetMachine.name}")
            return false
        } else {
            File cloneToDir = new File(cloneToDirPath)
            if(!cloneToDir.deleteDir()) {
                m_aasdk.Log.Warn("Failed to delete BStar source repo in ${cloneToDirPath}")
            }
        }
        if(!createBasrWebsite(targetMachine)) {
            m_aasdk.Log.Error("Failed to create BASR Website on ${targetMachine.name}.")
            return false
        }
        return true
    }

    static boolean createBasrWebsite(Machine jmsMachine){
        String newSiteCmd = "powershell New-Website -Name 'BASR Website' -Port 81 -PhysicalPath 'C:\\BASRWebsite' -Force"
        AResult newSiteResult = jmsMachine.execute(newSiteCmd, 300, true)
        // Confirm site started
        if(newSiteResult.ResultType == Constants.RESULT_TYPE.SUCCESS && newSiteResult.stdOut.contains("Started")){
            m_aasdk.Log.Info("BASR Website Started Successfully on ${jmsMachine.name}")
            return true
        } else if(newSiteResult.ResultType == Constants.RESULT_TYPE.SUCCESS && newSiteResult.stdOut.contains("Stopped")) {
            if(!startBasrWebsite(jmsMachine)) {
                m_aasdk.Log.Warn("Failed to start BASR Website on ${jmsMachine.name}")
            }
        } else {
            m_aasdk.Log.Warn("Failed to create BASR Website on ${jmsMachine.name}. Stdout: ${newSiteResult.getStdOut()}.")
        }
        return false
    }

    static boolean startBasrWebsite(Machine jmsMachine){
        // Start the website through IIS
        String newSiteCmd = "powershell Start-Website -Name 'BASR Website'"
        AResult startBasrWebsiteResult = jmsMachine.execute(newSiteCmd, 300, true)
        // Confirm site started
        if(startBasrWebsiteResult.ResultType == Constants.RESULT_TYPE.SUCCESS && getBasrWebsiteStatus(jmsMachine) == 1){
            m_aasdk.Log.Info("BASR Website started successfully on ${jmsMachine.name}")
            return true
        }
        return false
    }

    static int getBasrWebsiteStatus(Machine jmsMachine){
        String getStatusOfSiteCmd = "powershell Get-Website -Name 'BASR Website'"
        AResult getSiteResult = jmsMachine.execute(getStatusOfSiteCmd, 300, true)
        // Get status of BASR website
        if(getSiteResult.ResultType == Constants.RESULT_TYPE.SUCCESS && getSiteResult.stdOut.contains("Started")){
            m_aasdk.Log.Debug("BASR Website is running on ${jmsMachine.name}. Stdout: ${getSiteResult.getStdOut()}")
            return 1
        } else if (getSiteResult.ResultType == Constants.RESULT_TYPE.SUCCESS && getSiteResult.stdOut.contains("Stopped")){
            m_aasdk.Log.Debug("Stopped running BASR Website on ${jmsMachine.name}. Stdout: ${getSiteResult.getStdOut()}")
            return 0
        } else {
            m_aasdk.Log.Warn("Failed to get status of BasrWebsite. Stdout: ${getSiteResult.getStdOut()}")
            return -1
        }
    }

    static boolean stopBasrWebsite(Machine jmsMachine){
        // Stop the website through IIS
        String stopSiteCmd = "powershell Stop-Website -Name 'BASR Website'"
        AResult stopBasrWebsiteResult = jmsMachine.execute(stopSiteCmd, 300, true)
        // Confirm site stopped
        if(stopBasrWebsiteResult.ResultType == Constants.RESULT_TYPE.SUCCESS && getBasrWebsiteStatus(jmsMachine) == 0){
            m_aasdk.Log.Info("BASR Website stopped Successfully on ${jmsMachine.name}")
            return true
        }
        return false
    }

    static boolean removeBasrWebsite(Machine jmsMachine){
        // Remove the website through IIS
        String removeSiteCmd = "powershell Remove-Website -Name 'BASR Website'"
        AResult removeBasrWebsiteResult = jmsMachine.execute(removeSiteCmd, 300, true)
        return removeBasrWebsiteResult.ResultType == Constants.RESULT_TYPE.SUCCESS
    }
}

