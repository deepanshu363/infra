package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.json.JSONObject
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

public class UpdatePodMachineOu extends AASDKHttpServlet {
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Map params = AASDKService.getParamsAndRequestBody(req)
        String newOU = AASDKService.getStringParam(params, "newOU", null)
        String message
        String result
        int status = HttpStatus.ORDINAL_200_OK
        Boolean success = true

        if(null == newOU) {
            success = false
            message = "Required parameter passed to AASDK API 'newOU' is null"
            result = "Pod cannot be converted"
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            AResult res = _UpdateMachineOUsInPod(newOU, AASDKService.AASDK)
            if (res.resultType == Constants.RESULT_TYPE.ERROR || res.resultType == Constants.RESULT_TYPE.FAILURE) {
                success = false
                status = HttpStatus.ORDINAL_500_Internal_Server_Error
            }
            message = res.message
            result = res.result
            status = status
        }

        JsonBuilder json = new JsonBuilder()
        json success: success, message: message, result: result, status: status

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toString())
    }

    public static void _UpdateADPodsWithLongLivedPolicies(Core aasdk){
        AppLayer appLayer = new AppLayer(aasdk, false)
        OSLayer osLayer = appLayer.getOSLayer()

        //download group policy onto controller
        Machine ctlr = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0]
        Machine adMac = osLayer.getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)[0]
        String backupDir = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "GroupPolicyObjects")

        ctlr.createDirectory(backupDir)

        AResult res =  ctlr.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Install-WindowsFeature GPMC\"", 60, true)
        aasdk.Log.Trace("Install-WindowsFeature GPMC result: ${res.result}")
        if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            throw new Exception("Unable to install GPMC, cannot backup 'Weekly Patch Check' onto controller without it.")
        }

        String backUpId
        try{
            res =  ctlr.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"backup-gpo -Path '${backupDir}' -Comment 'LLP' -Name 'Weekly Patch Check' | ConvertTo-Json \"", 120, true)
            aasdk.Log.Trace("Backup-GPO result: ${res.result}")
            if(!res.ResultType || res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                throw new Exception("Unable to backup group policy object 'Weekly Patch Check' onto controller.")
            }
            JSONObject obj = new JSONObject(res.result);
            backUpId = obj["Id"]
        }catch(Exception ex){
            throw new Exception("Exception encountered while backing up group policy object 'Weekly Patch Check' onto controller. Error: ${ex.message}")
        }

        //upload backup to AD
        if(!adMac.uploadDirectory(backupDir, backupDir, false)){
            throw new Exception("Unable to upload group policy object 'Weekly Patch Check' to domain controller.")
        }

        //update each windows computer with credentials for windows update files
        ArrayList<Machine> winMachs = osLayer.getMachinesByOSType(Constants.OSTYPE.WINDOWS, false)
        Credential domainCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN) //these creds need to be cda.bea.lab creds, not local pods AD
        String batchPath =  Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "CDA-AddSystemCreds.bat")
        String batchResPath =  Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "CDA-AddSystemCreds.results")
        String batchCmd = "cmdkey /add:lvsedelib1.beaeng.mfeeng.org /user:${domainCreds.domain}\\${domainCreds.username} /pass:${domainCreds.password}"
        String batchCmd2 = "cmdkey /list:lvsedelib1.beaeng.mfeeng.org ^> ${batchResPath}" //this will make a file with the result of the first batchCMD
        winMachs.each {
            //the credentials need to be added to the NT AUTHORITY\SYSTEM account, because that is the account that will be pulling the windows update files
            //this is a bit of a hack, but we will create a schedualed task that is run by SYSTEM and will run the cmdkey /add command to add those creds to the credential manager for SYSTEM
            AResult cmdRes = it.execute("echo ${batchCmd} > ${batchPath} && echo ${batchCmd2} >> ${batchPath}" , 5, true)
            if(cmdRes.ResultType != Constants.RESULT_TYPE.SUCCESS || cmdRes.exitCode != 0) {
                it.execute("del ${batchPath} && schtasks /delete /tn AddSystemCreds" , 5, true)
                throw new Exception("Unable to create ${batchPath} on machine:${it.name}. Result: ${cmdRes.result}. Bailing from LLP conversion.")
            }

            cmdRes = it.execute("schtasks /create /tn AddSystemCreds /tr ${batchPath} /sc once /st 00:00 /ru System /f" , 10, true)
            if(cmdRes.ResultType != Constants.RESULT_TYPE.SUCCESS || cmdRes.exitCode != 0) {
                it.execute("del ${batchPath} && schtasks /delete /tn AddSystemCreds" , 5, true)
                throw new Exception("Unable to create schedualed task AddSystemCreds on machine:${it.name}. Result: ${cmdRes.result}. Bailing from LLP conversion.")
            }

            cmdRes = it.execute("schtasks /run /tn AddSystemCreds" , 5, true)
            if(cmdRes.ResultType != Constants.RESULT_TYPE.SUCCESS || cmdRes.exitCode != 0) {
                it.execute("del ${batchPath} && schtasks /delete /tn AddSystemCreds" , 5, true)
                throw new Exception("Unable to run schedualed task AddSystemCreds on machine:${it.name}. Result: ${cmdRes.result}. Bailing from LLP conversion.")
            }

            cmdRes = it.execute("more /E ${batchResPath}" , 5, true)
            if(cmdRes.ResultType != Constants.RESULT_TYPE.SUCCESS || cmdRes.result == null || cmdRes.exitCode != 0 || !cmdRes.result.toString().contains(domainCreds.username)) { //verify that the schedualed task was run, then check the result of the task
                it.execute("del ${batchPath} && schtasks /delete /tn AddSystemCreds" , 5, true)
                throw new Exception("Unable to add credentials to lvsedelib1.beaeng.mfeeng.org on machine:${it.name}. Result: ${cmdRes.result}. Bailing from LLP conversion.")
            }

            cmdRes = it.execute("del ${batchPath} && schtasks /delete /tn AddSystemCreds /f" , 5, true) //delete batch file because it has creds in it
            if(cmdRes.ResultType != Constants.RESULT_TYPE.SUCCESS || cmdRes.exitCode != 0) {
                aasdk.Log.Error("error encountered trying to delete ${batchPath} on machine:${it.name}.")
            }
            aasdk.Log.Info("Succsesfully added credentials to lvsedelib1.beaeng.mfeeng.org on machine:${it.name}")
        }

        //add group policy object to AD
        String distinguishedDomainName
        try{
            res =  adMac.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"get-addomain | ConvertTo-Json\"", 10, true)
            aasdk.Log.Trace("Get-AdDomain result: ${res.result}")
            JSONObject obj = new JSONObject(res.result)
            distinguishedDomainName = obj["DistinguishedName"]
        }catch(Exception ex){
            throw new Exception("Unable to determin Distinguished Domain Name from pod domain controller. Error: ${ex.message}")
        }

        res =  adMac.execute("powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"import-gpo -BackupId ${backUpId} -TargetName 'Weekly Patch Check' -path '${backupDir}' -CreateIfNeeded | New-GPLink -Target '${distinguishedDomainName}' -LinkEnabled Yes\"", 30, true)
        aasdk.Log.Trace("Import-GPO result: ${res.result}")
        if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            throw new Exception("Unable to import group policy object 'Weekly Patch Check' to domain controller.")
        }
        //profit
        winMachs.each {
            res = it.execute("gpupdate /force" , 30, true)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode != 0) {
                aasdk.Log.Error("error encountered trying to run gpupdate on machine:${it.name}. res:${res.result}")
            }
        }
        aasdk.Log.Info("Successfully converted AD pod to Long Lived")
    }

    //newOU examples = "OU=LongLived,OU=Clones,DC=cda,DC=bea,DC=lab" or "OU=Clones,DC=cda,DC=bea,DC=lab"
    public static AResult _UpdateMachineOUsInPod(String newOU, Core aasdk) {
        List<String> successMachs = []
        List<String> failedMachs = []

        try {
            OSLayer osLayer = AASDKService.getOSLayer()
            Credential cred = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN, aasdk.Config.getDomain())
            // Only Windows machines are in Active Directory which manages Organisational Units
            ArrayList<Machine> winMachs = osLayer.getMachinesByOSType(Constants.OSTYPE.WINDOWS, true)
            if (winMachs.size() == 0) {
                String msg = "No Windows machines to update in pod ${aasdk.Config.getPodNumber()}"
                aasdk.Log.Info(msg)
                return new AResult(Constants.RESULT_TYPE.FAILURE, msg, "Pod cannot be converted")
            }

            ArrayList<Machine> allMachines = osLayer.getMachines(true)
            if(allMachines.findAll{it.getRole() == Constants.ROLE_TYPE.ACTIVEDIRECTORY}.size() > 0 ){
                aasdk.Log.Info("We have an ActiveDirectory machine, not able to move all machines to requested OU")
                //allow controller to be moved
                winMachs =  osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)

                if(newOU.contains('LongLived')) {
                    try{
                        aasdk.Log.Info("Long Lived OU detected, attempting to update AD with long lived policies")
                        _UpdateADPodsWithLongLivedPolicies(aasdk)
                    } catch(Exception ex){
                        return new AResult(Constants.RESULT_TYPE.FAILURE, "Exception encountered while trying to convert AD Pod to be long lived. Ex: ${ex.message}", false)
                    }
                }
            }

            String winMachsList = winMachs.collect { "'${it}'" }.join(", ")
            String plural = winMachs.size() == 1 ? "" : "s"

            aasdk.log.Info("Updating OU to ${newOU} for ${winMachs.size()} machine${plural} in pod " +
                    "${aasdk.Config.getPodNumber()}")

            String cmd = "C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe -ExecutionPolicy " +
                    "Unrestricted -File ${aasdk.Config.getAutomationDirNps(Constants.OSTYPE.WINDOWS)}\\CDA-MoveComputerOU.ps1 " +
                    "-computerNames \"${winMachs.collect { "'${it}'" }}\" -newOU ${newOU} -domain ${cred.domain} " +
                    "-user ${cred.rootUsername} -pass ${cred.rootPassword}"

            Machine ctrlMach = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0]
            AResult cmdRes = ctrlMach.execute(cmd, 30, false)
            aasdk.Log.Info("CDA-MoveComputerOU.ps1 returned message: ${cmdRes.message}, " +
                    "result: ${cmdRes.result}, exitCode: ${cmdRes.exitCode}")

            if (cmdRes.exitCode == 0) {
                return new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully updated OU for machine${plural} " +
                        "${winMachsList}", "Pod converted")
            } else {
                String msg = "IMPORTANT: OU for Windows machine${plural} for this pod '${winMachsList}' will need to " +
                        "be manually reviewed and corrected if necessary. See Long-Lived Pods documentation " +
                        "for resolution steps."
                return new AResult(Constants.RESULT_TYPE.FAILURE, "Failed to update OU for machine${plural} in pod " +
                        "${aasdk.Config.getPodNumber()} ${newOU}. See details in AASDK log file: " +
                        "${aasdk.Log.getLogFileName()} on the pod controller. ", msg )
            }
        } catch (Exception ex) {
            String msg = "Failed to update OU for machines in pod ${aasdk.Config.getPodNumber()}. " +
                    "Exception: ${ex.message}"
            aasdk.Log.Error(msg)
            return new AResult(Constants.RESULT_TYPE.FAILURE, msg, "IMPORTANT: Machine OUs will need to be manually " +
                    "reviewed and corrected if necessary in pod ${aasdk.Config.getPodNumber()}. " +
                    "See Long-Lived Pods documentation for resolution steps.")
        }
    }
}
