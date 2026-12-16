
package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.ExecutorServiceHelper
import com.mcafee.mis.aasdk.common.result.ThreadsResult
import com.mcafee.mis.aasdk.os.Machine
import org.apache.commons.lang.StringUtils

/**
 * Python Installation and configuration
 */
class Python extends Application {
    Python(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }


    boolean doInstall(boolean upgrade = false) {
        String taskName = "ApplicationInstall-${appLayerItem.artifactId}-${appLayerItem.artifactVBP}"

        ExecutorServiceHelper executorServiceHelper = new ExecutorServiceHelper(m_aasdk, machineList, mapOfArgs)
        ThreadsResult installPythonResult = executorServiceHelper.execute(taskName) { theMachine, theMap ->
            String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            boolean result
            try {
                m_aasdk.Log.StartTiming(timingName)
                result = installPython(theMachine)
            } catch (Exception ex) {
                m_aasdk.Log.Info("Caught exception installing Python", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Install", timingName, result, theMachine.machineInfo, appLayerItem)
            }
            return result
        }
        installPythonResult.getThreadResults().each { theMachine, taskResult ->
            m_aasdk.Log.Info("\nTask ${taskName} on ${theMachine.toString()} returned ${taskResult}")
        }
        installPythonResult.getSuccessfulThreads().each {theMachine ->
            addSuccessfulMachine((Machine)theMachine)
        }
        installPythonResult.getFailedThreads().each {theMachine ->
            addFailedMachine((Machine)theMachine)
        }
        if(!successfulMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} succeeded on machines: " + successfulMachines)
        }
        if(!failedMachines.isEmpty()) {
            m_aasdk.Log.Info("${taskName} failed on machines: " + failedMachines)
        }
        m_aasdk.Log.Info("Overall result for task ${taskName} is: ${installPythonResult.toString()}")
        return installPythonResult.success
    }
    
    boolean installPython(Machine theMachine){
        boolean overallResult = true
        boolean prependWithCmd = false
        String destinationFullFilePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.path.toString().replace(".zip\\", "_zip\\"))
        String theExecutable = destinationFullFilePath

        String itemPath = appLayer.downloadAppLayerItem(this.appLayerItem)
        m_aasdk.Log.Info("PythonInstall: ${this.appLayerItem}")

        if(theMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
            if(theMachine.role == Constants.ROLE_TYPE.DATABASE){
                //Disable SQLWriter on SQL machine : https://jira-lvs.prod.mcafee.com:8443/browse/AUTOMATIOO-3775
                m_aasdk.Log.Info("Disabling \"SQL Server VSS Writer\" service on: ${theMachine.name}")
                overallResult = theMachine.disableService("SQLWriter", 60)
            }

            if(this.appLayerItem.version.startsWith("2.")) {
                // Install PIP Prerequisite VCRedist 2008 : https://jira-lvs.prod.mcafee.com:8443/browse/AUTOMATIOO-3773
                // Query VCRedist 2008
                //String software = "\"Name LIKE '%Visual C++ 2008 Redistributable - x86%'\\\""
                String fileName = "vcredist_x86.exe"
                Constants.BITNESS bitness = theMachine.getOSBitness()
                if(bitness == Constants.BITNESS.X64) {
                    // software = "\\\"Name LIKE '%Visual C++ 2008 Redistributable - x64%'\\\""
                    fileName = "vcredist_x64.exe"
                }
                // Install VCRedist if not present.
                if(!theMachine.isGivenVcRedistInstalled(2008, bitness)) {
                    m_aasdk.Log.Info("Uploading ${fileName} to ${theMachine.name}")
                    String src = m_aasdk.Config.getArtifactDirectory() + "\\VCRedist-2008.9.0.30729\\"
                    String dest = m_aasdk.Config.getAutomationDir() + "\\Artifacts\\"
                    // This file is never explicitly downloaded the CTRL... so if we see errors here on Cloud CTRLs that why.
                    // We should be very (forcefully) vectoring folks toward Python 3.8 and Cloud
                    if(!theMachine.uploadFile(src, dest, fileName)) {
                        m_aasdk.Log.Warn("Failed to upload VCRedist 2008 onto ${theMachine.name}")
                    }
                    String theExe = m_aasdk.Config.getAutomationDir() + "\\Artifacts\\" + fileName
                    String cmd = "\"${theExe}\" /q /norestart"
                    m_aasdk.Log.Info("Installing Application Microsoft Visual C++ 2008 Redistributable in ${theMachine.name}")
                    AResult result = theMachine.execute(cmd, 90, true)
                    if(Constants.RESULT_TYPE.SUCCESS != result.ResultType) {
                        m_aasdk.Log.Error("Result: ${result}")
                    }
                }
            }
        }

        if(appLayerItem.path.toString().toLowerCase().endsWith(".msi")) {
            prependWithCmd = true
            theExecutable = theExecutable.replace("//", "/")
            theExecutable = theExecutable.replace("/", "\\\\")
            theExecutable = "msiexec /i \"${theExecutable}\" /L*V ${m_aasdk.Config.getAutomationDir()}/${appLayerItem.getName()}_MSI.log"
        }
        else if(appLayerItem.path.toString().toLowerCase().endsWith(".sh")) {
            destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())
            theExecutable = destinationFullFilePath
            theExecutable = theExecutable.replace("\\", "")

            theExecutable = "sudo bash \"${theExecutable}\""
        }
        else if(theMachine.getOSType() == Constants.OSTYPE.LINUX && appLayerItem.path.toString().toLowerCase().endsWith("tar.xz")) {
            destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())
            theExecutable = destinationFullFilePath
            theExecutable = theExecutable.replace("\\", "")
            String fileName = appLayerItem.path.toString().substring(0, appLayerItem.path.toString().length() - 7)
            fileName = "/Users/Interop/" + fileName

            m_aasdk.Log.Info("The executable ${theExecutable} ")
            m_aasdk.Log.Info("The filename ${fileName} ")

            // Setup Linux prerequisites
            if(!setupTarLinux(theMachine)) {
                m_aasdk.Log.Warn("Unable to setup prerequisites...")
            }

            // Upload TAR file
            if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
                overallResult = false
            }

            // Extract TAR file
            theExecutable = "sudo tar xf \"${theExecutable}\" -C \"/Users/Interop\""
            AResult installOutcome = theMachine.execute(theExecutable, 2400, prependWithCmd)
            m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
            overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS

            // Setup Linux prerequisites
            if(!installPythonLinux(theMachine, fileName)) {
                m_aasdk.Log.Warn("Unable install Python...")
                overallResult = false
            }

            return overallResult
        }
        else if(theMachine.getOSType() == Constants.OSTYPE.LINUX && appLayerItem.path.toString().toLowerCase().endsWith("zip")) {
            destinationFullFilePath = m_aasdk.Config.joinPaths("/Users/Interop/", appLayerItem.path.toString())

            theExecutable = destinationFullFilePath
            theExecutable = theExecutable.replace("\\", "")


            String exeDestpath = m_aasdk.Config.joinPaths(new File(theExecutable).getName().toString().replace(".zip", ""), "/install_python.sh")
            theExecutable =  m_aasdk.Config.joinPaths("/Users/Interop/", exeDestpath)
            theExecutable = theExecutable.replace("\\", "")
            theExecutable = "sudo bash \"${theExecutable}\""
        }
        else if(theMachine.getOSType() == Constants.OSTYPE.MAC) {
            destinationFullFilePath = theMachine.getUserDirForClients() + "/" + appLayerItem.path.toString()

            theExecutable = destinationFullFilePath
            theExecutable = theExecutable.replace("\\", "/")
            String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MAC).password
            theExecutable = "bash --login -c \"echo ${password} | sudo -S installer -pkg ${theExecutable} -target /\""
        }
        appLayerItem.options.each {
            theExecutable += " " + it.toString()
        }
        m_aasdk.Log.Info("Installing Application ${appLayerItem.getName()} to ${theMachine.getName()}")
        // upload to each system and run exe with options
        if(!theMachine.uploadFile(itemPath, destinationFullFilePath)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), theMachine.getName())
        }
        if(theMachine.getOSType() == Constants.OSTYPE.LINUX && appLayerItem.path.toString().toLowerCase().endsWith("zip")){
            String zipFilepath = destinationFullFilePath.replace("\\", "")
            String unzipcommand = "sudo unzip \"${zipFilepath}\" -d /Users/Interop/"
            AResult result = theMachine.execute(unzipcommand, 600, true)
            if(result.ResultType == Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Info("Unzipping the file ${theExecutable} on ${theMachine.getName()}")
            } else {
                m_aasdk.Log.Error("Unzipping the file ${theExecutable} failed on ${theMachine.getName()}" )
            }
        }

        // Install Python
        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
        // 2400 seconds (40 minutes) is a ridiculously long time for Python to install.
        // Alas, we've seen the install take as long as 32 minutes in a CDA-on-CDA POD before.
        // Moving everything to Python 3.x will be amazing!
        AResult installOutcome = theMachine.execute(theExecutable, 2400, prependWithCmd)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${installOutcome}")
        overallResult &= installOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        return overallResult
    }

    boolean setupTarLinux(Machine theMachine) {
        boolean overallResult = true
        String localTarFile =  m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "Linux", "install_developmentTools.sh")
        String destinationFileName = "/Users/Interop/install_developmentTools.sh"
        m_aasdk.Log.Info("Moving install_developmentTools from "+localTarFile+" to "+destinationFileName)
        theMachine.uploadFile(localTarFile, destinationFileName)
        String theExecutable = "sudo bash \"${destinationFileName}\""
        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
        AResult executeOutcome = theMachine.execute(theExecutable, 2400, false)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${executeOutcome}")
        overallResult &= executeOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        return overallResult
    }

    boolean installPythonLinux(Machine theMachine, String extractedDestinationFolder) {
        boolean overallResult = true
        String localShFilePath =  m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK", "scripts", "Linux", "install_python.sh")
        // Update extracted destination directory in shell file
        File localShFile = new File(localShFilePath)
        if(!localShFile.exists()){
            m_aasdk.Log.Error("localShFile file does not exist at ${localShFilePath}...")
            return false
        }
        localShFile.text = localShFile.text.replace("#pythondir#", extractedDestinationFolder)
        m_aasdk.Log.Info("localShFile content: \n"+localShFile.text.toString())
        // Upload file to Linux machine
        String destinationFileName = "/Users/Interop/install_python.sh"
        m_aasdk.Log.Info("Moving install_python from "+localShFilePath+" to "+destinationFileName)
        theMachine.uploadFile(localShFilePath, destinationFileName)
        String theExecutable = "sudo bash \"${destinationFileName}\""
        if(this.appLayerItem.version.startsWith("3.13")) {
            theExecutable +=" 3.13"
        }
        m_aasdk.Log.Info("Executing ${theExecutable} on ${theMachine.getName()}")
        AResult executeOutcome = theMachine.execute(theExecutable, 2400, false)
        m_aasdk.Log.Info("Finished executing ${theExecutable} on ${theMachine.getName()}. Result: ${executeOutcome}")
        overallResult &= executeOutcome.ResultType == Constants.RESULT_TYPE.SUCCESS
        return overallResult
    }

    boolean doConfigure() {
        boolean toReturn = true
        m_aasdk.Log.Info("PythonConfig: ${this.appLayerItem}")

        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        theMachines.each { mach ->
            String timingName = "Configure ${appLayerItem.name} ${mach.machineInfo.masterVM} ${mach.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                m_aasdk.Log.StartTiming(timingName)

                if(Constants.OSTYPE.WINDOWS == mach.getOSType()) {
                    String pythonInstallPath = null
                    String wheelFilename
                    if(this.appLayerItem.version.startsWith("2.")) {

                        AResult possiblePythonLocation = mach.execute("powershell -Command \"(Get-ItemProperty \"HKLM:\\SOFTWARE\\Python\\PythonCore\\2.7\\InstallPath\").\'(default)\'\"", 10, true)
                        if(null != possiblePythonLocation && !possiblePythonLocation.result.toString().contains("Cannot find")) {
                            pythonInstallPath = possiblePythonLocation.result.toString()
                        } else {
                            possiblePythonLocation = mach.execute("powershell -Command \"(Get-ItemProperty \"HKLM:\\SOFTWARE\\WOW6432Node\\Python\\PythonCore\\2.7\\InstallPath\").\'(default)\'\"", 10, true)
                            if(null != possiblePythonLocation && !possiblePythonLocation.result.toString().contains("Cannot find"))
                                pythonInstallPath = possiblePythonLocation.result.toString()
                        }
                        if(StringUtils.isEmpty(pythonInstallPath)) {
                            m_aasdk.Log.Error("Unable to determine Python install path.")
                            toReturn = false
                            addFailedMachine(mach)
                            return
                        }

                        m_aasdk.Log.Info("Upgrading pip on ${mach.getName()}")
                        AResult upgraderesult = mach.execute(pythonInstallPath + "python.exe -m pip install --upgrade pip", 60, true)
                        m_aasdk.Log.Trace("Python.doConfigure(): ${upgraderesult}")
                        if(Constants.RESULT_TYPE.SUCCESS != upgraderesult.getResultType() || (upgraderesult.getExitCode() != 0)) {
                            m_aasdk.Log.Error("Unable to upgrade PIP: ${upgraderesult}")
                            toReturn = false
                        }

                        // Add python to PATH for all users, after install
                        m_aasdk.Log.Info("Adding Python to PATH.")
                        toReturn = mach.uploadFile(m_aasdk.getConfig().projectRoot + "/appLayer", "C:/Automation", "append-to-path.ps1")
                        if(!toReturn) {
                            m_aasdk.Log.Error("Unable to upload append-to-path.ps1")
                        }
                        String addToPathCommand = "powershell.exe -ExecutionPolicy Unrestricted -File c:\\Automation\\append-to-path.ps1 -pathToAppend \"${pythonInstallPath};${pythonInstallPath}Scripts\""
                        m_aasdk.Log.Info("addToPathCommand: " + addToPathCommand)
                        AResult res = mach.execute(addToPathCommand, 60, true)
                        m_aasdk.Log.Info(res)
                        if(Constants.RESULT_TYPE.SUCCESS != res.getResultType()) {
                            m_aasdk.Log.Error("Unable to add python to path: ${res}")
                            addFailedMachine(mach)
                            toReturn &= false
                        }

                        wheelFilename = "pypiwin32-219-cp27-none-win_amd64.whl"
                        if(appLayerItem.attrs.contains("32")) {
                            wheelFilename = "pypiwin32-219-cp27-none-win32.whl"
                        }

                        // FIXME: Remove this once IT/InfoSec stops IPS scanning our HTTP traffic between VLANs.
                        // TODO: jdaiker 2019-11-07
                        String zipFileName = new File(appLayerItem.path).getParent()
                        String msoDirInCache = "${m_aasdk.Config.getCaasFQDNEx(m_aasdk.Config.getJqmFqdn(), mach.machineInfo.ipStack)}\\${appLayerItem.relativeCacheFolder()}".replaceAll("/", "\\\\")
                        String fullZipSourcePath = msoDirInCache + "\\" + zipFileName
                        String destPath = "C:\\Automation\\Python-AUTOMATIOO-6279"
                        String fullZipDestPath = "${destPath}\\${zipFileName}"
                        AResult uploadRes = mach.getNra().copyFileFromShare(fullZipSourcePath, fullZipDestPath, 1200)
                        if(Constants.RESULT_TYPE.SUCCESS == uploadRes.resultType) {
                            m_aasdk.Log.Info("Successfully copied ZIP to machine")
                            if(mach.unzip(fullZipDestPath, destPath, false)) {
                                m_aasdk.Log.Info("Successfully unzipped to ${destPath}")

                                String fullDestPathToWhl = destPath + "\\" + wheelFilename
                                if(mach.fileExists(fullDestPathToWhl)) {
                                    AResult result = mach.execute("\"${pythonInstallPath}\\Scripts\\pip.exe\" install ${fullDestPathToWhl}", 60, true)
                                    m_aasdk.Log.Info(result)
                                    if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()) {
                                        m_aasdk.Log.Error("Unable to install pypiwin32 from ${fullDestPathToWhl}: ${result}")
                                        addFailedMachine(mach)
                                        toReturn &= false
                                    }
                                } else {
                                    m_aasdk.Log.Error("Unzip failed for 6279")
                                }
                            } else {
                                m_aasdk.Log.Error("Workaround for 6279 failed")
                            }
                        } else {
                            m_aasdk.Log.Error("Workaround for 6279 failed")
                        }

                    } else if(this.appLayerItem.version.startsWith("3.")) {
                        String pythonExePath = ""
                        String fullPathValue = ""
                        String pathKey = "HKEY_LOCAL_MACHINE\\SYSTEM\\CurrentControlSet\\Control\\Session Manager\\Environment"
                        AResult theRes = mach.execute("REG QUERY \"${pathKey}\" /v Path", 5, true)
                        m_aasdk.Log.Debug("REG QUERY : ${theRes.getStdOut()}")
                        if(theRes.getStdOut().contains("system was unable to find the specified registry key or value")) {
                            m_aasdk.Log.Debug("Could not find PATH for machine ${mach.getName()} via registry")
                        } else {
                            String fullStdOut = theRes.getStdOut()
                            // PATH on a Win10+ machine and 2K19+ is stored as a REG_EXPAND_SZ
                            // but on older VMs it is stored as a REG_SZ
                            fullPathValue = fullStdOut.substring(fullStdOut.lastIndexOf("_SZ") + "_SZ".length() + 1).trim()
                        }

                        ArrayList<String> splitPath = fullPathValue.split(";")
                        splitPath.findAll {it -> it.toLowerCase().contains("python")}.each {
                            String testPath = m_aasdk.Helper.joinPaths(it, "python.exe")
                            if(mach.fileExists(testPath)) {
                                pythonExePath = testPath
                            }
                        }

                        m_aasdk.Log.Info("Python install location: " + pythonExePath)
                        if(!pythonExePath.contains("python.exe")) {
                            m_aasdk.Log.Warn("Did not find python install path, unable to install pypiwin32 module")
                            toReturn &= false
                            addFailedMachine(mach)
                            return
                        }

                        m_aasdk.Log.Info("Upgrading pip on ${mach.getName()}")
                        AResult upgraderesult = mach.execute("\"" + pythonExePath + "\"" + " -m pip install --upgrade pip", 60, true)
                        m_aasdk.Log.Trace("Python.doConfigure(): ${upgraderesult}")
                        if(Constants.RESULT_TYPE.SUCCESS != upgraderesult.getResultType() || (upgraderesult.getExitCode() != 0)) {
                            m_aasdk.Log.Error("Unable to upgrade PIP: ${upgraderesult}")
                            toReturn &= false
                        }

                        if(!this.appLayerItem.version.startsWith("3.8.5")) {
                            pythonInstallPath = pythonExePath.replace("\\python.exe", "")
                            wheelFilename = "pypiwin32-223-py3-none-any.whl"

                            //Download pypiwin32*.whl and install the module
                            String extractedZipLocation = new File(appLayer.downloadAppLayerItem(appLayerItem)).getParentFile().getAbsolutePath()
                            String fullSourcePath = m_aasdk.Config.joinPaths(extractedZipLocation, wheelFilename)
                            //String fullDestPath = m_aasdk.Config.joinPaths(aasdk.Config.getAppLayerItemDownloadDirectory(this.appLayerItem), wheelFilename)
                            // This is effectively a no-op... but may fix an odd issue where a whl file seems to disappear.
                            String fullDestPathToWhl = fullSourcePath

                            m_aasdk.Log.Info("Uploading ${fullSourcePath} to ${fullDestPathToWhl}")
                            if(mach.uploadFile(fullSourcePath, fullDestPathToWhl)) {
                                m_aasdk.Log.Info("Successfully uploaded to ${fullDestPathToWhl}")
                                AResult result = mach.execute("\"${pythonInstallPath}\\Scripts\\pip.exe\" install ${fullDestPathToWhl}", 60, true)
                                m_aasdk.Log.Info(result)
                                // TODO: AUTOMATIOO-9685 - Check exitCode here, not the resultType.
                                if(Constants.RESULT_TYPE.SUCCESS != result.getResultType()) {
                                    m_aasdk.Log.Error("Unable to install pypiwin32 from ${fullDestPathToWhl}: ${result}")
                                    addFailedMachine(mach)
                                    toReturn &= false
                                }
                            } else {
                                m_aasdk.Log.Error("Unable to upload ${fullSourcePath} to ${fullDestPathToWhl}")
                                addFailedMachine(mach)
                                toReturn &= false
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                m_aasdk.Log.Error("Caught exception configuring Python", ex)
                toReturn = false
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("Configure", timingName, toReturn, mach.machineInfo, appLayerItem)
            }
        }

        m_aasdk.Log.Info("PythonConfig: Configure() ${toReturn}")
        return toReturn
    }
}

