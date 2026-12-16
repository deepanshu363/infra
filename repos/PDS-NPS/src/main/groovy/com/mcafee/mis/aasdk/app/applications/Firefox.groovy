package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

import java.util.concurrent.ConcurrentHashMap

/**
 * Firefox configuration
 */
class Firefox extends Application {
    Firefox(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("Installing : ${this.appLayerItem}")
        if (appLayerItem.attrs.contains("LINUX")){
            m_aasdk.Log.Info("Found that Firefox is be to installed on a linux machine. Entering the specific section for Linux Firefox..")
            boolean overallResult = true
            String destinationFullFilePath = "/tmp/Interop/" + appLayerItem.path.toString()
            String appLayerItemDir = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem)
            String sourcePath = m_aasdk.Config.joinPaths(appLayerItemDir, appLayerItem.path.toString())
            String cmdExtract = "tar -xvf ${destinationFullFilePath} -C /opt"
            String backupFirefox = "mv /usr/bin/firefox /usr/bin/firefox-old"
            String createSymbolicLink = "ln -sf /opt/firefox/firefox /usr/bin/firefox"

            ArrayList<Thread> machineThreads = new ArrayList<Thread>()

            machineList.each {theMachine ->
                Thread eachMachine = Thread.start {
                    String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                    try {
                        m_aasdk.Log.StartTiming(timingName)
                        //Upload the tar.bz2
                        m_aasdk.Log.Info("Uploading file from '${sourcePath}' to '${destinationFullFilePath}' on machine : ${theMachine.getName()}")
                        if (!theMachine.uploadFile(sourcePath , destinationFullFilePath)) {
                            m_aasdk.Log.Error("Failed to upload file ${sourcePath} to machine ${theMachine.getName()}")
                            overallResult &= false
                            return false
                        }
                        //extract the tar.bz2 to opt folder
                        m_aasdk.Log.Info("Executing '${cmdExtract}' in ${theMachine.name} to extract")
                        AResult extractionResult =  theMachine.execute(cmdExtract,60, false )
                        if(extractionResult.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                            m_aasdk.Log.Error("Failed to extract tar.bz2 on machine ${theMachine.getName()}")
                            overallResult &= false
                        }

                        String osVersion = theMachine.getOSVersion()
                        if(osVersion.contains("DEBIAN")){
                            String desktopAppLoc = "/usr/share/applications/"
                            String fileName = "firefox.desktop"
                            m_aasdk.Log.Info("The machine ${theMachine.getName()} is a Debian machine. Entering the Debian part of the code")

                            //write to local file
                            List<String> fileContent = Arrays.asList("[Desktop Entry]",
                                    "Type=Application",
                                    "Encoding=UTF-8",
                                    "Name=Firefox",
                                    "Comment=Browse the World Wide Web",
                                    "Icon=/opt/firefox/browser/chrome/icons/default/default128.png",
                                    "Exec=/opt/firefox/firefox",
                                    "Terminal=false",
                                    "Categories=Network;WebBrowser")
                            new File("$appLayerItemDir/$fileName").withWriter { out ->
                                fileContent.each {
                                    out.println it
                                }
                            }

                            //upload the file
                            m_aasdk.Log.Info("Uploading file from '${appLayerItemDir}/${fileName}' to '${desktopAppLoc}/${fileName}' on machine : ${theMachine.getName()}")
                            if (!theMachine.uploadFile("$appLayerItemDir/$fileName" , "$desktopAppLoc/$fileName" )) {
                                m_aasdk.Log.Error("Failed to upload file ${fileName} to machine ${theMachine.getName()}")
                                overallResult &= false
                                return false
                            }
                        }
                        else{
                            //backup the old firefox
                            m_aasdk.Log.Info("Backing up the old firefox on machine ${theMachine.getName()}")
                            AResult backupRresult =  theMachine.execute(backupFirefox,30, false )
                            if(backupRresult.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                                m_aasdk.Log.Error("Failed to backup old firefox on machine ${theMachine.getName()}")
                                overallResult &= false
                            }

                            //Set up symbolic links
                            m_aasdk.Log.Info("Setting up Symbolic Links on machine ${theMachine.getName()}")
                            AResult symResult =  theMachine.execute(createSymbolicLink,30, false )
                            if(symResult.ResultType  != Constants.RESULT_TYPE.SUCCESS){
                                m_aasdk.Log.Error("Failed to setup symbolic link on machine ${theMachine.getName()}")
                                overallResult &= false
                            }
                        }

                        //Cleanup of the original tar.bz2
                        if(!theMachine.deleteFile(destinationFullFilePath)){
                            m_aasdk.Log.Error("Failed to cleanup the installer on the machine ${theMachine.getName()}")
                            overallResult &= false
                        }
                    } catch(Exception ex){
                        m_aasdk.Log.Error("FirefoxLinuxInstall | Exception ${ex.message}", ex)
                        overallResult &= false
                        m_aasdk.Log.Warn("FirefoxLinuxInstall | Installation failed for one machine :  " + theMachine.getName())
                    } finally {
                        super.addMachineStatus(theMachine,overallResult)
                        m_aasdk.Log.StopTiming(timingName)
                        m_aasdk.Config.addMachineActivity("Install", timingName, overallResult, theMachine.machineInfo, appLayerItem)
                        m_aasdk.Log.syncLog()
                    }
                }
                machineThreads.add(eachMachine)
            }
            m_aasdk.Log.Info("FirefoxLinuxInstall | Waiting for threads to complete..")
            machineThreads.each {
                it.join()
            }

            ArrayList<String> failedMachines = super.getMachinesWithStatus(false)
            if(failedMachines.size() > 0){
                m_aasdk.Log.Warn("FirefoxLinuxInstall | Installation failed for machines: " + failedMachines.join(','))
                return false
            }
            else {
                m_aasdk.Log.Info("FirefoxLinuxInstall | Installation Complete")
                return true
            }

        }
        else{
            m_aasdk.Log.Info("Firefox is not to be installed on a Linux machine. Going ahead with regular deployment..")
            super.doInstall()
        }

    }

    boolean doConfigure() {
        m_aasdk.Log.Info("FirefoxConfig: ${this.appLayerItem}")
        if (appLayerItem.attrs.contains("WINDOWS")){
            ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
            theMachines.each {
                String timingName = "Configure ${appLayerItem.name} ${it.machineInfo.masterVM} ${it.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                String command = "\"C:\\Program Files (x86)\\Mozilla Firefox\\uninstall\\helper.exe\" /SetAsDefaultAppGlobal"
                if (appLayerItem.attrs.contains("64"))
                    command = "\"C:\\Program Files\\Mozilla Firefox\\uninstall\\helper.exe\" /SetAsDefaultAppGlobal"
                m_aasdk.Log.StartTiming(timingName)
                AResult result = it.execute(command, 60, true)
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Configure", timingName, result.success, it.machineInfo, appLayerItem)
                if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()) {
                    m_aasdk.Log.Error("Setting Firefox as default failed with ${result}")
                    m_aasdk.Log.Error("Setting Firefox as default might not have worked if Chrome is also installed")
                }
            }
        }
        else{
            m_aasdk.Log.Info("The Artifact is not for windows machine so skipping configuration.")
        }

        return true
    }
}
