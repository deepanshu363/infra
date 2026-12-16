package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine
import org.apache.commons.lang.StringUtils
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.charset.StandardCharsets

import groovy.json.JsonSlurper

import javax.print.DocFlavor
import java.sql.Time

/**
 * TeamCityAgent configuration
 */
class SHNCC extends Application {
    SHNCC(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)


    }

    boolean doInstall(boolean upgrade = false) {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installSHNCCResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = installSHNCC(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Info("Caught exception installing SHNCC", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installSHNCCResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installSHNCCResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installSHNCCResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installSHNCCResult.toString()}")
        return installSHNCCResult.success
    }

    boolean installSHNCC(Machine theMachine){
        boolean overallResult = true
        boolean prependWithCmd = false
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String theExecutable = destinationFullFilePath

        String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)
        m_aasdk.Log.Info("SHNCCInstall: ${this.appLayerItem}")
        boolean toReturn = true
        Machine ctrl = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0)
        String zipPath = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + "\\" + appLayerItem.pathInCache
        m_aasdk.Log.Info("Source zip location: "+zipPath)

        String destFolder = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip", "_zip"))
        if(ctrl.unzip(zipPath, destFolder)) {
            m_aasdk.Log.Info("SHNCC folder location in ${ctrl.getName()} is ${destFolder} ")
        } else {
            m_aasdk.Log.Warn("Unable to unzip SHNCC")
        }


        if(theMachine.getRole() == Constants.ROLE_TYPE.CLIENT ) {
            String timingName = "Copy ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)
                String skippInstallParam = m_aasdk.Config.getUserParamItem("SKIP_INSTALL")
                m_aasdk.Log.Debug(skippInstallParam)
                String installer_path
                String install_command
                if(theMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
                    installer_path = "C:\\SHNCC"
                    install_command = "${installer_path}\\SHNCC_windows.exe -q -varfile ${installer_path}\\windows_response.varfile -VskipRequirementsCheck=true"

                } else {
                    installer_path = "/Users/Interop"
                    install_command = "sudo bash ${installer_path}/SHNCC_linux.sh -q -varfile ${installer_path}/linux_response.varfile -VskipRequirementsCheck=true"

                }

                if(theMachine.uploadDirectory(destFolder, installer_path, false )) {
                    m_aasdk.Log.Info("SHNCC folder location in ${theMachine.getName()} is ${installer_path} ")
                } else {
                    m_aasdk.Log.Warn("Unable to upload SHNCC")
                }

                if(!(skippInstallParam.toString().toLowerCase() == "true")) {


                    String varFilePath
                    String varFileName
                    if(theMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
                        varFileName = 'windows_response.varfile'

                        varFilePath = theMachine.localizedPath(installer_path, 'windows_response.varfile')
                    } else {
                        varFileName = 'linux_response.varfile'

                        varFilePath = theMachine.localizedPath(installer_path, 'linux_response.varfile')
                    }

                    m_aasdk.Log.Debug("the file path: ${varFilePath}.")

                    if(!theMachine.fileExists(varFilePath)) {
                        m_aasdk.Log.Debug("Unable to locate response var file path ${fVarFile} for ${theMachine.getName()}")
                        toReturn = false
                    }
                    else {
                        // set the ip n varsfile
                        File fVarFile = new File(ctrl.localizedPath(destFolder, varFileName))
                        String varFile = fVarFile.text
                        m_aasdk.Log.Debug("file contents: ${varFile}")
                        varFile = varFile.replace("remote_ip=<vm_ip_here>", "remote_ip=${theMachine.getIPAddress()}")
                        varFile = varFile.replaceAll("deobf.IP=<vm_ip_here>", "deobf.IP=${theMachine.getIPAddress()}")
                        varFile = varFile.replaceAll("deobf.localInterfaceIPs=<vm_ip_here>", "deobf.localInterfaceIPs=${theMachine.getIPAddress()}")
                        varFile = varFile.replaceAll("/(?<=symbolic.name.host.id:).*.*?(?=, cda-:)/", "${new Date().getTime()}")
                        File responseFile = new File(ctrl.localizedPath(destFolder,  "${theMachine.getName().toString().toLowerCase()}.varfile"))
                        responseFile.write(varFile)

                        // check if any user parameter has prefix shn.cc
                        def userParams = m_aasdk.Config.getAllUserParamItem()
                        if(userParams.contains("shn.cc")){
                            String updatedVarFile = updateVarFile(userParams, ctrl.localizedPath(destFolder,  "${theMachine.getName().toString().toLowerCase()}.varfile"))
                            if(updatedVarFile){
                                m_aasdk.Log.Info("Updated the varsfile with User parameters")

                            } else{
                                m_aasdk.Log.Warn("Could Not update varsfile with User parameters")
                            }
                        }
                        theMachine.uploadFile(ctrl.localizedPath(destFolder, "${theMachine.getName().toString().toLowerCase()}.varfile"), varFilePath)

                        AResult initialResult = theMachine.executeAsync(install_command, 300, false, 2)
                        m_aasdk.Log.Info("Waiting for machine ${theMachine.getName()} to finish PID ${initialResult.getPID()}")
                        AResult result = theMachine.waitForExecuteAsync(initialResult.getPID(), initialResult.getStartTime(), 600)
                        m_aasdk.Log.Debug("wait for execute async result:  ${result}")
                        m_aasdk.Log.Info("Finished executing SHNCC installer on ${theMachine.getName()}")
                        // start the shncc service
                        AResult serviceState, startResult, sresult
                        String shnccStartCmd, shnccStatusCmd, srvcCmdName
                        if(theMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
                            srvcCmdName = 'Skyhigh Cloud Connector'
                            shnccStartCmd = "c:\\windows\\system32\\cmd.exe /c powershell.exe Start-Service -Name ${srvcCmdName}"
                            shnccStatusCmd = "c:\\windows\\system32\\cmd.exe /c sc query \"${srvcCmdName}\""

                        } else {
                            srvcCmdName = "shnlps"
                            if(!theMachine.machineInfo.os_version.toString().startsWith("UBU")) {
                                String installPath = "/shn/qaar/cc"
                                shnccStartCmd = "sudo ${installPath}/${srvcCmdName} start"
                                shnccStatusCmd = "sudo ${installPath}/${srvcCmdName} status"
                            } else {
                                shnccStartCmd = "sudo systemctl start ${srvcCmdName}"
                                shnccStatusCmd = "sudo systemctl status ${srvcCmdName}"
                            }

                        }
                        int retries = 1
                        while(retries <= 3){
                            m_aasdk.Log.Info("Starting SHNCC service on  machine ${theMachine.getName()} for ${retries} time")
                            startResult = theMachine.executeAsync(shnccStartCmd, 300)
                            m_aasdk.Log.Info("Waiting for machine ${theMachine.getName()} to finish PID ${startResult.getPID()}")

                            sresult = theMachine.waitForExecuteAsync(startResult.getPID(), startResult.getStartTime(), 600)
                            m_aasdk.Log.Debug("wait for execute async result:  ${sresult}")
                            Thread.sleep(60000*retries)

                            serviceState = theMachine.execute(shnccStatusCmd, 600)
                            m_aasdk.Log.Info("serviceState: ${serviceState.result.toString()} for machine ${theMachine.getName()} }")

                            if(!serviceState.result.toString().toLowerCase().contains('running')) {
                                m_aasdk.Log.Warn("Skyhigh Cloud Connector service status failed to start, ${serviceState.result}")
                                if(serviceState.result.toString().contains("The specified service does not exist as an installed service") ||
                                        (serviceState.result.toString().contains("Unit shnlps.service could not be found") ||
                                        serviceState.result.toString().contains("/shn/qaar/cc/shnlps: command not found"))){
                                    m_aasdk.Log.Error("Skyhigh Cloud Connector service does not exist, ${serviceState.result}")
                                    retries = 5
                                    toReturn = false
                                } else if(!serviceState.result.toString().toLowerCase().contains('running')){
                                    m_aasdk.Log.Warn("Skyhigh Cloud Connector service exists, will retry to restart the Service, ${serviceState.result}")
                                    retries += 1
                                    toReturn = true
                                }
                            }
                            else {
                                m_aasdk.Log.Info("Skyhigh Cloud Connector service status, ${serviceState.result.toString()}")
                                toReturn = true
                                retries = 5
                            }
                        }


                        if(!toReturn) {
                            m_aasdk.Log.Error("Failed to execute SHNCC installer ${theMachine.getName()}")
                            toReturn = false
                            return false
                        } else {
                            m_aasdk.Log.Info("SHNCC successfully installed.")
                        }
                    }
                }

            } catch(Exception ex){
                m_aasdk.Log.Error("Caught exception: ", ex)
                toReturn &= false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, toReturn, theMachine.machineInfo, appLayerItem)
            }
        }


        return toReturn
    }

    boolean updateVarFile(def userParams, String varFilePath){
        // 1. Load existing properties (if file exists)
        File fVarFile = new File(varFilePath)
        Properties prop = new Properties()
        def dataInputStream = fVarFile.newDataInputStream()
        prop.load(dataInputStream)



        userParams = userParams.replaceAll('=', ':')
        m_aasdk.Log.Debug("After replace = : $userParams")
        def quotedKeysString =userParams.replaceAll(/(^|\{|,)\s*([a-zA-Z0-9_\.$]+)\s*:/) { m ->
            "${m[1]}\"${m[2]}\":"
        }
        m_aasdk.Log.Debug("After quoting keys: $quotedKeysString")
        def correcteduserParams = quotedKeysString.replaceAll(/:\s*([^,\n\r}]+)([,}])/) { m ->
            def value = m[1].trim()
            m_aasdk.Log.Debug("value: $value")

            if(value ==~ /^\d+(\.\d+)?$/ || value == 'true' || value == 'false' || value == 'null') {
                ":${value}${m[2]}"
            } else {
                ":\"${value}\"${m[2]}"
            }
        }
        m_aasdk.Log.Debug("correcteduserParams: ${correcteduserParams}")
        def slurper = new JsonSlurper()
        def myMap = slurper.parseText(correcteduserParams)
        m_aasdk.Log.Debug("userParams: ${myMap}, type: ${myMap.getClass()}")

        myMap.each {key, value ->
            m_aasdk.Log.Debug("Key: $key, Value: $value")
        }
        String pattern = "shn.cc"
        Boolean updateUserParameters = false
        if(myMap != null) {
            myMap.each {key, value ->
                if(key.startsWith(pattern)) {
                    updateUserParameters = false
                    prop.setProperty(key.replace('shn.cc.', ''), value.toString())
                    m_aasdk.Log.Debug("Appended: ${key} and ${value}")
                }
            }
        }

        def lines = fVarFile.readLines()
        def updatedLines = [] as ArrayList
        def existingKeys = [] as ArrayList

        lines.each {line ->
            def trimmedLine = line.trim()
            if(trimmedLine.startsWith('#') || trimmedLine.startsWith('!') || trimmedLine.isEmpty()) {
                updatedLines.add(line)
            }
            else {
                def parts = trimmedLine.split('=', 2)
                if(parts.size() == 2) {
                    def key = parts[0].trim()
                    def value = parts[1].trim()

                    if(prop.containsKey(key)) {
                        updatedLines.add("${key}=${prop.get(key)}")
                        existingKeys.add(key)
                    } else {

                        updatedLines.add(line)
                        existingKeys.add(key)
                    }
                } else {
                    // Malformed line, keep as is
                    updatedLines.add(line)
                }
            }
        }

        // 2. Add new keys from prop that were not in the original file
        prop.each {key, value ->
            if(!existingKeys.contains(key)) {
                updatedLines.add("${key}=${value}")
            }
        }
        dataInputStream.close()

        def tempFilePath = varFilePath.replace(".varfile", ".tmp")
        File tempFile = new File(tempFilePath)


        try {
            Files.write(
                    Paths.get(tempFilePath),
                    updatedLines.join(System.lineSeparator()).getBytes(StandardCharsets.UTF_8)
            )

            // Replace the original file with the temporary one
            Files.move(
                    Paths.get(tempFilePath),
                    Paths.get(varFilePath),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
            m_aasdk.Log.Debug("File updated successfully!")

        } catch(IOException e) {
            m_aasdk.Log.Warn("\nERROR: Failed to write to file: ${e.message}")
            return false
        } finally {
            // Clean up temporary file if it still exists (e.g., due to an error before move)
            if(tempFile.exists()) {
                tempFile.delete()
            }
        }

        m_aasdk.Log.Debug("\n--- Updated File Content ---")
        m_aasdk.Log.Debug(fVarFile.text)
        return true

    }

}
