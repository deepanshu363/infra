package com.mcafee.mis.aasdk.sdk

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import net.rubygrapefruit.platform.Native
import net.rubygrapefruit.platform.WindowsRegistry
import org.apache.commons.lang.StringUtils
import org.apache.http.client.methods.CloseableHttpResponse
import org.apache.http.client.methods.HttpGet
import org.apache.http.impl.client.CloseableHttpClient
import org.apache.http.impl.client.HttpClients

import java.util.concurrent.TimeUnit

/**
 * Created by jnorman on 11/11/2016.
 */
class AASDKInstaller {
    private static Core m_aasdk

    // TODO: get the Path stuffs from config/core instead of hard coding
    public static final String m_serviceName = "AASDKService"
    //private static final String m_resolveOrderOption = "-Djcifs.resolveOrder=DNS"
    //private static final String m_smbClientDfsDisablesOoption = "-Djcifs.smb.client.dfs.disabled=true"

    private static String m_interopRoot
    private static String m_procrunPath
    private static String m_logPath
    private static String m_aasdkJarPath

    private static String m_javaHome
    private static String m_jvmDllPath
    private static String m_propsFile

    AASDKInstaller(Core aasdk) {
        m_aasdk = aasdk

        // get JAVA_HOME
        WindowsRegistry windowsRegistry = Native.get(WindowsRegistry)

        try {
            // Try to JRE first.
            String currentVersion = windowsRegistry.getStringValue(WindowsRegistry.Key.HKEY_LOCAL_MACHINE, /SOFTWARE\JavaSoft\Java Runtime Environment/, "CurrentVersion")
            m_javaHome = windowsRegistry.getStringValue(WindowsRegistry.Key.HKEY_LOCAL_MACHINE, /SOFTWARE\JavaSoft\Java Runtime Environment\${currentVersion}/, "JavaHome")
        } catch (Exception ex) {
            // If the JRE is not around, maybe the JDK is?
            String currentVersion = windowsRegistry.getStringValue(WindowsRegistry.Key.HKEY_LOCAL_MACHINE, /SOFTWARE\JavaSoft\Java Development Kit/, "CurrentVersion")
            m_javaHome = windowsRegistry.getStringValue(WindowsRegistry.Key.HKEY_LOCAL_MACHINE, /SOFTWARE\JavaSoft\Java Development Kit\${currentVersion}/, "JavaHome")
        }

        if (StringUtils.isEmpty(m_javaHome)) {
            m_aasdk.Log.Error("JAVA_HOME was not set")
            throw new Exception("JAVA_HOME was not set")
        }
        m_aasdk.Log.Info("JAVA_HOME: ${m_javaHome}")

        // get propsFile
        m_propsFile = m_aasdk.Config.propertiesFile
        m_aasdk.Log.Info("propsFile: ${m_propsFile}")

        // get jvm dll path
        if (new File("${m_javaHome}\\bin\\server\\jvm.dll").exists()) {
            m_jvmDllPath = "${m_javaHome}\\bin\\server\\jvm.dll"
        } else if (new File("${m_javaHome}\\bin\\client\\jvm.dll").exists()) {
            m_jvmDllPath = "${m_javaHome}\\bin\\client\\jvm.dll"
        } else if (new File("${m_javaHome}\\jre\\bin\\server\\jvm.dll").exists()) {
            m_jvmDllPath = "${m_javaHome}\\jre\\bin\\server\\jvm.dll"
        } else if (new File("${m_javaHome}\\jre\\bin\\client\\jvm.dll").exists()) {
            m_jvmDllPath = "${m_javaHome}\\jre\\bin\\client\\jvm.dll"
        } else {
            m_aasdk.Log.Error("Unable to find valid jvm dll path")
            throw new Exception("Unable to find valid jvm dll path")
        }
        m_aasdk.Log.Info("jvm dll path: ${m_jvmDllPath}")

        m_interopRoot = m_aasdk.Config.getAASDKInstallerDir()
        m_procrunPath = "${m_interopRoot}\\AASDK\\AASDKService.exe"
        m_logPath = "${m_interopRoot}\\AASDK\\"
        m_aasdkJarPath = "${m_interopRoot}\\AASDK\\libs\\${m_aasdk.BouncyCastleJar}"
        m_aasdkJarPath += ";" + "${m_interopRoot}\\AASDK\\AASDK-all.jar"
    }

    public static boolean Install() {
        String installCommand
        String action = "IS"

        // build install command
        installCommand = "${m_procrunPath} //${action}//${m_serviceName}" +
                " --DisplayName=\"AASDK Service\"" +
                " --Install=${m_procrunPath}" +
                " --LogPath=${m_logPath}" +
                " --LogLevel=Debug" +
                " --StdOutput=auto" +
                " --StdError=auto" +
                " --StartMode=jvm" +
                " --StopMode=jvm" +
                " --Startup=auto" +
                " --Jvm=\"${m_jvmDllPath}\"" +
                " --JvmOptions=-DpropsFile=${m_propsFile}" +
           //     " ++JvmOptions=${m_resolveOrderOption}" +
           //     " ++JvmOptions=${m_smbClientDfsDisablesOoption}" +
                " --JvmMx=2000" +
                " --Classpath=\"${m_aasdkJarPath}\"" +
                " --StartClass=com.mcafee.mis.aasdk.sdk.AASDKService" +
                " --StopClass=com.mcafee.mis.aasdk.sdk.AASDKService" +
                " --StopMethod=\"stop\""

        m_aasdk.Log.Info("Install Command: ${installCommand}")

        // run install command
        Process installProc = installCommand.execute()
        if (!installProc.waitFor(180, TimeUnit.SECONDS)) {
            m_aasdk.Log.Error("Timed out waiting for ${m_serviceName} to Install: ${installProc.exitValue()}")
            return false
        }
        if (installProc.exitValue() != 0) {
            m_aasdk.Log.Error("Failed to start the ${m_serviceName}")
            String stdOut = readProcessOutput(installProc)
            m_aasdk.Log.Error("Failed to start the ${m_serviceName}: ${stdOut.toString()}")
            return false
        }

        // wait
        m_aasdk.Log.Info("Sleeping for 2 seconds")
        sleep(2000)

        //Update Recovery options for the AASDK Service, restart the service after 5 secs on first failure and 10 secs on second failure, no action on subsequent failures. Also reset the failure count to 0 after 1 day.
        m_aasdk.Log.Info("Change recovery options for ${m_serviceName}")
        Process scModifyRecoveryOptions = "sc failure AASDKService reset= 86400 actions= restart/5000/restart/10000//".execute()
        if (!scModifyRecoveryOptions.waitFor(60, TimeUnit.SECONDS)) {
            m_aasdk.Log.Error("Timed out waiting for sc failure")
            return false
        }
        if (scModifyRecoveryOptions.exitValue() != 0) {
            m_aasdk.Log.Error("Failed to change recovery options for ${m_serviceName}")
            String stdOut = readProcessOutput(scModifyRecoveryOptions)
            m_aasdk.Log.Error("Failed to change recovery options for ${m_serviceName}: ${stdOut.toString()}")
            return false
        } else {
            m_aasdk.Log.Info("AASDKService recovery options should be updated now")
        }

        // start service
        m_aasdk.Log.Info("Attempting to start ${m_serviceName}")
        Process scStart = "sc start ${m_serviceName}".execute()
        if (!scStart.waitFor(60, TimeUnit.SECONDS)) {
            m_aasdk.Log.Error("Timed out waiting for sc start")
            return false
        }
        if (scStart.exitValue() != 0) {
            m_aasdk.Log.Error("Failed to start the ${m_serviceName}")
            String stdOut = readProcessOutput(scStart)
            m_aasdk.Log.Error("Failed to start the ${m_serviceName}: ${stdOut.toString()}")
            return false
        } else {
            m_aasdk.Log.Info("AASDKService should be started now")
        }

        // wait
        m_aasdk.Log.Info("Sleeping for 7 seconds")
        sleep(7000)
        String statusURL = "http://localhost:7071/v1/GetStatus"
        m_aasdk.Log.Info("GETting from ${statusURL}")

        final int maxRetries = 24
        int retriesAttempted = 0
        AResult statusResult
        boolean done = false
        while (!done && retriesAttempted <= maxRetries) {
            CloseableHttpClient httpClient = HttpClients.createDefault()
            CloseableHttpResponse httpResponse
            HttpGet httpGet = new HttpGet(statusURL)
            try {
                statusResult = new AResult(httpClient.execute(httpGet))
                if (Constants.RESULT_TYPE.SUCCESS == statusResult.getResultType() && statusResult.getStdOut().toLowerCase().contains("true")) {
                    m_aasdk.Log.Trace("AASDK is responding to API calls")
                    done = true
                } else {
                    m_aasdk.Log.Error("Could not get ${m_serviceName} status: ${statusResult}")
                    // Wait for 10 seconds
                    Thread.sleep(10000)
                    statusResult = new AResult(httpClient.execute(httpGet))
                    retriesAttempted += 1
                }
            } catch (Exception e) {
                m_aasdk.Log.Error("Exception getting AASDK status: ${e.message}")
                // Wait for 10 seconds
                Thread.sleep(10000)
                retriesAttempted += 1
            } finally {
                if (null != httpResponse) {
                    httpResponse.close()
                }
                if (null != httpClient) {
                    httpClient.close()
                }
            }
        }
        if(Constants.RESULT_TYPE.SUCCESS == statusResult.getResultType() && statusResult.getStdOut().toLowerCase().contains("true")) {
            m_aasdk.Log.Info("Started the ${m_serviceName} successfully")
            return true
        } else {
            m_aasdk.Log.Error("Failed to start ${m_serviceName}, status: ${statusResult}")
            return false
        }
    }

    // TODO: support upgrade
    public static boolean Upgrade() {
        return false
    }

    // TODO: support uninstall
    public static boolean UnInstall() {
        String action = "DS"
        String deleteCommand = "${m_procrunPath} //${action}//${m_serviceName}"
        // run delete service command
        Process installProc = deleteCommand.execute()
        if (!installProc.waitFor(60, TimeUnit.SECONDS)) {
            m_aasdk.Log.Error("Timed out waiting for ${m_serviceName} to Delete: ${installProc.exitValue()}")
            String stdOut = readProcessOutput(installProc)
            m_aasdk.Log.Error("StdOut: ${stdOut}")
            return false
        }
        m_aasdk.Log.Info("Successfully uninstalled ${m_serviceName}")
        return true
    }

    private static boolean Installed() {
        return false
    }

    private static String readProcessOutput(Process theProc) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(theProc.getInputStream()))
        StringBuilder builder = new StringBuilder()
        String line = null
        while ( (line = reader.readLine()) != null) {
            builder.append(line)
            builder.append(System.getProperty("line.separator"))
        }
        return builder.toString()
    }
}
