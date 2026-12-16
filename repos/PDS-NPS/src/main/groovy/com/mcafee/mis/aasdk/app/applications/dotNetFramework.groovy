package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine

class dotNetFramework extends Application {
    String artifactPath

    dotNetFramework(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        String DotNetVersion =  appLayerItem.version

        if(DotNetVersion == "3.5.0.0") {
            String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

            ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
            ThreadsResult installdotNet = executorServiceHelper.execute(taskName) {machine, theMap ->
                String timingName = "Install ${appLayerItem.name} ${machine.machineInfo.masterVM} ${machine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                boolean overallStatus = false
                String theExecutable
                String dotNetZipFolder
                try {
                    m_aasdk.Log.StartTiming(timingName)

                    if(machine.getOSVersion().getId().startsWith("WIN8") || machine.getOSVersion().getId().contains("2K16") || machine.getOSVersion().getId().startsWith("WIN2K19")) {
                        String destinationFullFilePath
                        artifactPath = artifactPath ?: m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem)
                        m_aasdk.Log.StartTiming(timingName)

                        m_aasdk.Log.Info("DotNetInstall: ${this.appLayerItem}")
                        destinationFullFilePath = machine.getUserDirForClients() + "\\"

                        theExecutable = destinationFullFilePath + appLayerItem.path.toString()

                        m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${machine.getName()}")

                        String cacheLocation = m_aasdk.Config.getCaasFQDNEx(m_aasdk.Config.getJqmFqdn(), machine.machineInfo.ipStack)
                        m_aasdk.Log.Debug("Executable file name is ${theExecutable}")
                        String zipFileName = new File("DotNetWindows.zip")
                        String dotNetDirInCache = "${cacheLocation}\\${appLayerItem.relativeCacheFolder()}"

                        if(!machine.connectToShare(cacheLocation, Constants.CREDENTIAL_TYPE.CACHE)) {
                            m_aasdk.Log.Warn("Connecting to share ${cacheLocation} failed on ${machine.getName()}")
                            return false
                        }

                        String dotNetZipInCache = m_aasdk.Helper.sanitizeRemotePath(dotNetDirInCache + "\\${zipFileName}")
                        m_aasdk.Log.Info("Download dotNet file from cache: ${dotNetZipInCache}")

                        String copyCommand = "echo d | XCOPY /E /I /Y ${dotNetZipInCache} ${destinationFullFilePath}"
                        AResult result = machine.execute(copyCommand, 800, true)
                        m_aasdk.Log.Debug("Checking if file exists: ${theExecutable} on ${machine.getName()}")
                        if(result.ResultType == Constants.RESULT_TYPE.SUCCESS && machine.fileExists("${theExecutable}")) {
                            if(!machine.disconnectShare(cacheLocation)) {
                                m_aasdk.Log.Warn("Deleting the connection to ${cacheLocation} failed on ${machine.getName()}")
                            }
                            m_aasdk.Log.Info("Copying from ${dotNetDirInCache} to ${destinationFullFilePath} succeeded on ${machine.getName()}. Result: ${result}")
                            m_aasdk.Log.Info("Unzipping file: ${theExecutable} on ${machine.getName()}")
                            if(!machine.unzip(theExecutable, theExecutable.replace(".zip", "_zip"))) {
                                m_aasdk.Log.Error("Extracting ${theExecutable}  was unsuccessful on ${machine.getName()}")
                                overallStatus = false
                            } else {
                                m_aasdk.Log.Info("Unzipping ${theExecutable} to ${theExecutable.replace(".zip", "_zip")} succeeded on ${machine.getName()}")
                                //delete the zip file post unzipping
                                machine.execute("del ${theExecutable} ",2400, true)
                                String isoFileName
                                if(machine.getOSVersion().getId().startsWith("WIN8")){
                                    isoFileName = "Windows_8.iso"
                                } else if(machine.getOSVersion().getId().startsWith("WIN2K16")){
                                    isoFileName = "Windows_2016.iso"
                                } else if(machine.getOSVersion().getId().startsWith("WIN2K19")){
                                    isoFileName = "Windows_2019.iso"
                                }
                                theExecutable = theExecutable.replace(".zip", "_zip") + "\\" + isoFileName
                                dotNetZipFolder = theExecutable

                                // Mount ISO
                                String cmd_mount_iso = "powershell -command \"Mount-DiskImage -ImagePath '${theExecutable}'\""
                                m_aasdk.Log.Info("Mount ISO, Executing '${cmd_mount_iso}' on ${machine.name}")
                                AResult mount_iso =  machine.execute(cmd_mount_iso,600, true)
                                m_aasdk.Log.Info("Mount ISO result: ${mount_iso}")
                                if(mount_iso.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                                    m_aasdk.Log.Error("Failed to Mount ISO machine on ${machine.getName()}, ${mount_iso}")
                                    return false
                                }


                                // command to enable dot net 3.5
                                theExecutable = "cd E:\\ && powershell -command \"dism /online /enable-feature /featurename:NetFX3 /all /Source:E:\\sources\\sxs /LimitAccess\""

                            }
                        } else {
                            m_aasdk.Log.Error("Copying from ${dotNetDirInCache} to ${destinationFullFilePath.replace(".zip", "_zip")} failed on ${machine.getName()}. Result: ${result}")
                            overallStatus = false
                        }

                    }
                    else {
                        theExecutable = "powershell -command \"dism /online /enable-feature /featurename:NetFX3 /all\""
                    }

                    AResult installOutcome = machine.execute(theExecutable, 2400, true)
                    m_aasdk.Log.Info("Finished executing ${theExecutable} on ${machine.getName()}. Result: ${installOutcome}")

                    return installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS

                } catch(Exception ex) {
                    m_aasdk.Log.Info("Caught exception installing DotNet", ex)
                } finally {
                    if(theExecutable.contains('Source')){
                        //remove the folder with iso
                        String unmountDrive = "powershell -command \"Dismount-DiskImage -ImagePath '${dotNetZipFolder}'\" "

                        m_aasdk.Log.Info("Executing ${unmountDrive} on ${machine.getName()}.")
                        AResult dismountISO = machine.execute(unmountDrive, 2400, true)
                        m_aasdk.Log.Info("DisMount ISO result: ${dismountISO}")
                        //deleteing the zip folder
                        machine.execute("del ${new File(dotNetZipFolder).getParent()}\\*.* /s /q", 2400, true)

                    }
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("Install", timingName, overallStatus, machine.machineInfo, appLayerItem)
                }
                return overallStatus
            }
            installdotNet.getThreadResults().each {machine, taskResult ->
                m_aasdk.Log.Info("\nTask ${taskName} on ${machine.toString()} returned ${taskResult}")
            }
            installdotNet.getSuccessfulThreads().each {machine ->
                addSuccessfulMachine((Machine) machine)
            }
            installdotNet.getFailedThreads().each {machine ->
                addFailedMachine((Machine) machine)
            }
            if(!successfulMachines.isEmpty()) {
                m_aasdk.Log.Info("${taskName} succeeded on  `1qmachines: " + successfulMachines)
            }
            if(!failedMachines.isEmpty()) {
                m_aasdk.Log.Warn("${taskName} failed on machines: " + failedMachines)
            }
            m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installdotNet.toString()}")
            return installdotNet.success
        }
         else {
            return super.doInstall()
        }

    }

}