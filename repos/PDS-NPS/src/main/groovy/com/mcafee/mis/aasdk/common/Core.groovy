package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.ProvJob
import org.apache.commons.lang3.StringUtils
import org.apache.commons.lang3.SystemUtils

import java.util.jar.Attributes
import java.util.jar.JarFile
import java.util.jar.Manifest

class Core {
    public static Config Config = null
    public static Logger Log = null
    //public static Constants Constants = null
    public static Helper Helper = null
    public static SplunkConnector Splunk = null
    static String BouncyCastleJar = "bcprov-jdk15on-1.65.jar"

    public static int jobQueueStepId = -1

    Core(boolean isDev, String aasdkInstallerDirectory, Constants.LOG_FILENAMES logNameType) {
        createLogger(logNameType, getLogDirectory(isDev))
        Config = new Config(Log, null, false, null, aasdkInstallerDirectory, isDev, true, Constants.LOG_FILENAMES.DEFAULT, false, false)
        //Constants = new Constants()
        Helper = new Helper(Log)
        Log.Info("NPS version: ${getRunningNodeProvVersion()}")
    }

    Core(boolean skipJsonValidation = false, boolean isDev = false, String propsFile = null, boolean loadPropsFile = true, String jqmFqdn = null, String aasdkInstallerDirectory = null, Constants.LOG_FILENAMES logNameType = null, boolean requestCredentials = true) {
        createLogger(logNameType, getLogDirectory(isDev))
        Config = new Config(Log, propsFile, loadPropsFile, jqmFqdn, aasdkInstallerDirectory, isDev, skipJsonValidation, logNameType, false, requestCredentials)
        //Constants = new Constants()
        Helper = new Helper(Log)
        Splunk = new SplunkConnector(Log, Config)
        Log.Info("NPS version: ${getRunningNodeProvVersion()}")
    }

    Core(boolean justEnoughToReap, boolean isDev = false, Constants.LOG_FILENAMES logNameType = null, String propsFile, String jqmFqdn) {
        createLogger(logNameType, getLogDirectory(false))
        Config = new Config(Log, propsFile, true, jqmFqdn, null, isDev, false, logNameType, justEnoughToReap)
        //Constants = new Constants()
        Helper = new Helper(log)
        Splunk = new SplunkConnector(Log, Config)
        Log.Info("NPS version: ${getRunningNodeProvVersion()}")
    }

    private static void createLogger(Constants.LOG_FILENAMES logNameType, String logDirectory){
        if(Log != null) {
            // don't create a new logger if the last one is still valid
            if(!Log.getLogFileName().contains(logNameType.id)) {
                File oldLogger = Log.getLogFile()

                Log = new Logger(logNameType, logDirectory)

                oldLogger.append(System.lineSeparator() + System.lineSeparator())
                oldLogger.append("Logging will continue here:${System.lineSeparator()}")
                oldLogger.append(Log.getLogFile().getAbsolutePath())
                oldLogger.append(System.lineSeparator())
                oldLogger.finalize()
            }
        } else {
            Log = new Logger(logNameType, logDirectory)
        }
    }

    static String getLogDirectory(boolean isDev) {
        //Need to use file File.separator here, as Helper class most likely has not been created by the time we need to be in this function
        if(isDev || ProvJob.getJobGuid() == null) {
            return System.getProperty('user.dir') + File.separator + "logs"
        }

        return (SystemUtils.IS_OS_LINUX ? "" : "C:") + File.separator +  "npsjobs" + File.separator + ProvJob.getJobGuid()
    }

    static Config getConfig() {
        return Config
    }

    static Logger getLog() {
        return Log
    }

    //static Constants getConstants() {
    //    return Constants
    //}

    static Helper getHelper() {
        return Helper
    }

    static SplunkConnector getSplunk() {
        return Splunk
    }

    static String getRunningNodeProvVersion() {
        String toRet = null
        Enumeration resEnum
        try {
            resEnum = Thread.currentThread().getContextClassLoader().getResources(JarFile.MANIFEST_NAME)

            while(resEnum.hasMoreElements() && toRet == null) {
                try {
                    URL url = (URL) resEnum.nextElement()
                    InputStream is = url.openStream()

                    if(is != null) {
                        Manifest manifest = new Manifest(is)

                        Attributes mainAttribs = manifest.getMainAttributes()
                        String mainClass = mainAttribs.getValue("Main-Class")
                        if(!StringUtils.isEmpty(mainClass) && mainClass.contains("mcafee")) {
                            String implVersion = mainAttribs.getValue("Implementation-Version")
                            String specVersion = mainAttribs.getValue("Specification-Version")
                            if(null != specVersion) {
                                toRet = specVersion
                            }
                            if(null != implVersion) {
                                toRet += "." + implVersion
                            }
                        }
                    }
                } catch(Exception ignore) {

                }
            }
        } catch(Exception ignore) {

        }

        return toRet ?: "Unknown"
    }

    void finalize() throws Throwable {
        Helper.finalize()
        Splunk.finalize()
        Config.finalize()
        Log.finalize()
        //Constants.finalize()
    }
}