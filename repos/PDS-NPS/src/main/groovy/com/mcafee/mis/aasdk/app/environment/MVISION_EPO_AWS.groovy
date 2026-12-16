package com.mcafee.mis.aasdk.app.environment
import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.common.AResult

class MVISION_EPO_AWS extends Environment {

    MVISION_EPO_AWS(Core aasdk, AppLayer appLayer) {
        super(aasdk, appLayer)
        podType = Constants.POD_TYPE.MVISION_EPO_AWS

    }

    boolean Cleanup() {

        String localGitAWSDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AWS")

        ArrayList<Machine> controllers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        Machine mvisionePOMachine = null
        if(!controllers.isEmpty()) {
            mvisionePOMachine = controllers[0]
        } else {
            m_aasdk.Log.Trace("Nothing to reap if controller does not exist isempty? ${controllers.isEmpty}")
            return true
        }

        if(null == mvisionePOMachine){
            m_aasdk.Log.Trace("Nothing to reap if controller does not exist, mvisionePOMachine = ${mvisionePOMachine} is it null?")
            return true
        }

        //query jqm here to check for a provisioning failure so we don't fail below due to no AWS folder existing.
        String jqmFqdn = m_aasdk.getConfig().getJmsHost()
        String jobGuid = m_aasdk.getConfig().getJobGuid()
        if(m_aasdk.Helper.checkIfProvFailure(jqmFqdn,jobGuid)){
            m_aasdk.Log.Trace("MVISION_EPO_AWS Cleanup() found there was a provisioning failure so no AWS resources were created")
            return true
        }


        try {
            int vmExists = mvisionePOMachine.checkIfVMExistsEx()
            if(vmExists == 0) {
                m_aasdk.Log.Trace("Nothing to reap if controller does not exist")
                return true
            }
        } catch(Exception ex) {
            m_aasdk.Log.Info("We seemed to have caught an exception here, let's see what that is ")
            ex.printStackTrace()
            return false
        }

        if(!mvisionePOMachine.dirExists(localGitAWSDir)) {
            if(!mvisionePOMachine.rebootAndWaitForNra()) {
                m_aasdk.Log.Error("We couldn't reboot the machine and bring up NRA, let's fail the reaper")
                return false
            }
            if(!mvisionePOMachine.dirExists(localGitAWSDir)) {
                //m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, "podname<podname here> didn;t get deleted ", "Mvision cloud pod did not get deleted")
                m_aasdk.Log.Warn("AWS folder ${localGitAWSDir} doesnot exist here, We might need to check if a controller provisioning failure, Let's be safe than sorry!")
                return false
            }
        }

        boolean aws_use_mvepoawsctl = m_aasdk.Config.useAwsMvEpoawsctl()
        AResult destroyOutcome
        String destroyCommand
        if (aws_use_mvepoawsctl) {
            String podName = "${m_aasdk.Config.getMvisionPodName().toLowerCase()}"
            destroyCommand = "${localGitAWSDir}\\mvepoawsctl.exe --disable-update delete pod --force -p ${podName}"
            int timeoutSecs = 1 * 60 * 60
            m_aasdk.Log.Info("Running destroyCommand=${destroyCommand} with timeoutSecs=${timeoutSecs}...")
            destroyOutcome = mvisionePOMachine.execute(destroyCommand, timeoutSecs, false)
        } else {
            // Check if destroy.bat is already running
            String preCheckCmd = "wmic process where \"name='cmd.exe' and CommandLine LIKE '%C:\\\\Automation\\\\AWS\\\\destroy.bat%'\" get Caption, CommandLine, ParentProcessId, ProcessId /format:list"
            AResult preCheckOutcome = mvisionePOMachine.execute(preCheckCmd, 60, true)
            m_aasdk.Log.Debug("Cleanup() AResult from destroy.bat instance check call is ${preCheckOutcome.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
            m_aasdk.Log.Info("Cleanup() Output from destroy.bat instance check call is ${preCheckOutcome.result?.toString().trim()}")
            if (preCheckOutcome && preCheckOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS && preCheckOutcome.exitCode == 0 &&
                    !preCheckOutcome.getStdOut().contains("No Instance(s) Available.")) {
                // destroy is already running, so don't waste time running into terraform state lock
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, "Found instances of destroy.bat already running", ", NOT proceeding further")
            }
            m_aasdk.Log.Info("Could not find instances of destroy.bat running, so proceeding...")

            // This path is when the pod was NOT built using the new CLI tool from ePO teams
            boolean fileExists = mvisionePOMachine.fileExists("${localGitAWSDir}\\destroy.bat")
            if(!fileExists) {
                m_aasdk.Log.Info("Looks like this pod never existed in AWS or didn't get created properly, we are going to return true from env cleanup() of AWS")
                return true
            }

            String localAwsDestroy = m_aasdk.Config.joinPaths(m_aasdk.getConfig().getProjectRoot(),"destroy.bat")
            String remoteFile = m_aasdk.Config.joinPaths(localGitAWSDir,"destroy.bat")
            mvisionePOMachine.overwriteExisting = true
            //Download the file locally and then search and replace
            if(!mvisionePOMachine.downloadFile( remoteFile,localAwsDestroy)){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, remoteFile,localAwsDestroy )
            }else{
                m_aasdk.Log.Info("successfully downloaded the file ${localAwsDestroy}")
            }
            //At this point we have destroy.bat exists locally, so check the proxy one more time!
            File awsDestroy = new File(localAwsDestroy)
            String destroyContents = awsDestroy.getText()
            String proxy = m_aasdk.Config.getInternalProxy()
            int port = m_aasdk.Config.getInternalProxyPort()
            destroyContents =  destroyContents.replaceAll(/set HTTPS_PROXY.*/, "set HTTPS_PROXY=http://${proxy}:${port}")
            destroyContents =  destroyContents.replaceAll(/set HTTP_PROXY.*/, "set HTTP_PROXY=http://${proxy}:${port}")
            destroyContents += "\n\nexit %ERROR%"
            awsDestroy.setText(destroyContents)
            m_aasdk.Log.Debug("awsDestroy file name is ${awsDestroy.name}")

            if(!mvisionePOMachine.uploadFile( localAwsDestroy,remoteFile)){
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, localAwsDestroy,remoteFile )
            }else{
                m_aasdk.Log.Info("Successfully uploaded the file ${remoteFile}")
            }

            destroyCommand = "cd ${localGitAWSDir} && ${remoteFile} -auto-approve -no-color"
            m_aasdk.Log.Info("Running destroyCommand=${destroyCommand} with timeoutSecs=7000...")
            destroyOutcome = mvisionePOMachine.execute(destroyCommand, 7000, true)
        }

        m_aasdk.Log.Info("Cleanup() AResult from destroy call is ${destroyOutcome.properties.findAll{ entry -> !["stdOut", "stdErr"].contains(entry.key)}.toMapString()}")
        if (destroyOutcome && destroyOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS && destroyOutcome.getFinished() && destroyOutcome.getExitCode() == 0) {
            m_aasdk.Log.Info("We probably destroyed the pod successfully")
        } else {
            if (destroyOutcome.getFinished()) {
                m_aasdk.Log.Error("Detected error when calling pod destroy command")
            } else {
                m_aasdk.Log.Error("Timeout waiting for pod destroy command to finish, will let it continue running...")
            }
            if (!aws_use_mvepoawsctl) {
                // By AUTOMATIOO-8177, read the jira for background
                return false
            }
        }

        // Double check using the powershell script
        if (!mvisionePOMachine.checkMVisionAWSPodExists()){
            m_aasdk.Log.Info("Looks like all VPCs has been deleted for podname ${m_aasdk.getConfig().getMvisionPodName().toLowerCase()}")
            m_aasdk.Log.Info("Looks like deletion was successful")
            return true
        }

        // If we got till here, then better be safe than sorry - call it a failure so we don't leave Orphans
        return false
    }

    boolean Configure() {
        return true
    }

    boolean Validate() {
        return true
    }
}
