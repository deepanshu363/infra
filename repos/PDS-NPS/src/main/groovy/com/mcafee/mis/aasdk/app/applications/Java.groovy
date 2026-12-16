package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult

/**
 * Java configuration
 */
class Java extends Application {
    Java(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall(boolean upgrade = false) {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installJavaResult = executorServiceHelper.execute(taskName) {theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = installJava(theMachine)
            } catch(Exception ex) {
                m_aasdk.Log.Info("Caught exception installing Java", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installJavaResult.getThreadResults().each {theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installJavaResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine) theMachine)
        }
        installJavaResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine) theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Warn("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installJavaResult.toString()}")
        return installJavaResult.success
    }

    boolean installJava(Machine theMachine) {
        boolean overallResult = false
        if(theMachine.getOSType() == Constants.OSTYPE.MAC && !appLayerItem.path.toString().toLowerCase().endsWith(".dmg")) {
            boolean prependWithCmd = false
            String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
            String theExecutable = destinationFullFilePath

            String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)
            m_aasdk.Log.Info("JavaInstall: ${this.appLayerItem}")
            destinationFullFilePath = theMachine.getUserDirForClients() + "/" + appLayerItem.path.toString()

            theExecutable = destinationFullFilePath
            theExecutable = theExecutable.replace("\\", "/")
            String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).password
            theExecutable = "bash --login -c \"echo ${password} | sudo -S installer -pkg ${theExecutable} -target /\""

            appLayerItem.options.each {
                theExecutable += " " + it.toString()
            }
            m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")
            // upload to each system and run exe with options
            if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
            }

            // Install Java
            m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")

            AResult installOutcome = theMachine.execute(theExecutable, 2400, prependWithCmd)
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
            return installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS

        }
        else {
            m_aasdk.Log.Info("JavaInstall: ${this.appLayerItem}. Overriding to base class's implementation of installApplication")
            return super.installApplication(theMachine)
        }
        return overallResult
    }


    boolean doConfigure() {
        boolean toReturn = true
        String taskName = "ApplicationConfigure-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"
        ArrayList<Machine> theMachinesList = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, theMachinesList, mapOfArgs)
        ThreadsResult configureJavaResult = executorServiceHelper.execute(taskName) {machine, theMap ->
            String timingNameJava = "Configure ${appLayerItem.name} ${machine.machineInfo.masterVM} ${machine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingNameJava)
                if(Constants.OSTYPE.WINDOWS == machine.getOSType()) {
                    m_aasdk.Log.Info("JavaConfig: ${this.appLayerItem}")
                    int majorVer = Integer.parseInt(this.appLayerItem.version.tokenize(".")[0])
                    int minorVer = Integer.parseInt(this.appLayerItem.version.tokenize(".")[1])
                    int subMinorVer = Integer.parseInt(this.appLayerItem.version.tokenize(".")[2])

                    String mmVer = "${majorVer}.${minorVer}"
                    m_aasdk.Log.Debug("mmVer: ${mmVer}")

                    String mmsVer = "${majorVer}.${minorVer}.${subMinorVer}"
                    m_aasdk.Log.Debug("mmsVer: ${mmsVer}")

                    ArrayList<String> regKeysToQuery = new ArrayList<String>()
                    if(majorVer < 10) {
                        regKeysToQuery.add("HKEY_LOCAL_MACHINE\\SOFTWARE\\JavaSoft\\Java Runtime Environment\\${mmVer}")
                        regKeysToQuery.add("HKEY_LOCAL_MACHINE\\SOFTWARE\\Wow6432Node\\JavaSoft\\Java Runtime Environment\\${mmVer}")
                        regKeysToQuery.add("HKEY_LOCAL_MACHINE\\SOFTWARE\\JavaSoft\\Java Development Kit\\${mmVer}")
                        regKeysToQuery.add("HKEY_LOCAL_MACHINE\\SOFTWARE\\Wow6432Node\\JavaSoft\\Java Development Kit\\${mmVer}")
                    } else {
                        // Java 10+ is 64-bit only.  Good for them.
                        regKeysToQuery.add("HKEY_LOCAL_MACHINE\\SOFTWARE\\JavaSoft\\JRE\\${mmsVer}")
                        // Java 11+ is only delivered as a JDK.  Weird.
                        regKeysToQuery.add("HKEY_LOCAL_MACHINE\\SOFTWARE\\JavaSoft\\JDK\\${mmsVer}")
                    }
                    ArrayList<String> javaCommands = new ArrayList<String>()
                    javaCommands.add("reg DELETE \"HKLM\\SOFTWARE\\JavaSoft\\Java Update\" /f")
                    javaCommands.add("reg DELETE \"HKLM\\SOFTWARE\\Wow6432Node\\JavaSoft\\Java Update\" /f")

                    String timingName = "Configure ${appLayerItem.name} ${machine.machineInfo.masterVM} ${machine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                    try {
                        m_aasdk.Log.StartTiming(timingName)
                        String javaHome = null
                        regKeysToQuery.each {oneKey ->
                            if(null == javaHome) {
                                AResult theRes = machine.execute("REG QUERY \"${oneKey}\" /v JavaHome", 5, true)
                                m_aasdk.Log.Debug("REG QUERY : ${theRes.getStdOut()}")
                                if(theRes.getStdOut().contains("system was unable to find the specified registry key or value")) {
                                    m_aasdk.Log.Debug("Could not find JAVA_HOME for machine ${machine.getName()} via registry")
                                } else {
                                    String fullStdOut = theRes.getStdOut()
                                    javaHome = fullStdOut.substring(fullStdOut.lastIndexOf("REG_SZ") + "REG_SZ".length() + 1).trim()
                                }
                            }
                        }

                        if(javaHome) {
                            toReturn = machine.uploadFile(m_aasdk.getConfig().projectRoot + "/appLayer", "C:/Automation", "append-to-path.ps1")
                            if(!toReturn) {
                                m_aasdk.Log.Error("Unale to upload append-to-file.ps1")
                            }
                        }

                        if(javaHome && toReturn) {
                            m_aasdk.Log.Debug("javaHome: ${javaHome}")
                            javaCommands.add("powershell.exe -ExecutionPolicy Unrestricted -File c:\\Automation\\append-to-path.ps1 -pathToAppend \"${javaHome}\\bin\"")

                            if(majorVer < 10) {
                                m_aasdk.Log.Trace("Uploading JCE for Java ${mmVer}")
                                String srcDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), "appLayer", this.appLayerItem.name, mmVer)
                                String destDir = m_aasdk.Config.joinPaths(javaHome, "lib", "security")
                                m_aasdk.Log.Trace("srcDir : ${srcDir}")
                                m_aasdk.Log.Trace("destDir: ${destDir}")

                                machine.setOverwriteExisting(true)
                                if(!machine.uploadDirectory(srcDir, destDir)) {
                                    m_aasdk.Log.Error("Unable to upload directory: ${srcDir} to ${destDir}")
                                    toReturn = false
                                }
                            } else {
                                m_aasdk.Log.Trace("Skipping JCE for Java ${mmsVer}. It's already bundled in.")
                            }

                            if(toReturn) {
                                javaCommands.each {cmd ->
                                    m_aasdk.Log.Info("Executing on ${machine.name}: ${cmd}")
                                    AResult result = machine.execute(cmd, 30, true)
                                    m_aasdk.Log.Trace("Result: ${result}")
                                    if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()) {
                                        if(result.getStdOut().contains("ERROR: The system was unable to find the specified registry key or value")) {
                                            toReturn &= true
                                        } else {
                                            toReturn &= false
                                            m_aasdk.Log.Error("Unable to disable Java auto-update: ${result}")
                                        }
                                    }
                                }
                            }
                        } else {
                            m_aasdk.Log.Debug("Unable to find JavaHome in the registry")
                            toReturn = false
                        }
                    }
                    catch(Exception ex) {
                        m_aasdk.Log.Error("Caught exception configuring Java", ex)
                        toReturn = false
                    }
                    finally {
                        m_aasdk.Log.StopTiming(timingName)
                        m_aasdk.Config.addMachineActivity("Configure", timingName, toReturn, machine.machineInfo, appLayerItem)
                    }
                    }

                m_aasdk.Log.Info("JavaConfig: Configure() ${toReturn}")
                }
            catch(Exception ex) {
                m_aasdk.Log.Error("Caught exception configuring Java", ex)
                toReturn = false
            }
            finally {
                m_aasdk.Log.StopTiming(timingNameJava)
                m_aasdk.Config.addMachineActivity("Configure", timingNameJava, toReturn, machine.machineInfo, appLayerItem)
            }
            return toReturn
        }
        configureJavaResult.getThreadResults().each {theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        configureJavaResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine) theMachine)
        }
        configureJavaResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine) theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Warn("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${configureJavaResult.toString()}")
        return configureJavaResult.success
    }
}