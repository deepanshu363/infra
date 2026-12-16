package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.ProvJob
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonBuilder
import groovy.transform.WithWriteLock
import org.apache.commons.lang3.StringUtils
import org.apache.commons.lang3.SystemUtils

import java.text.SimpleDateFormat
import java.util.concurrent.TimeUnit

/**
 * Logger class for AASDK
 */
class Logger {
    private static String m_logDirectory = null
    private static String logFileName = null
    static String lastFatal = null
    static Constants.FATAL_MESSAGE lastFatalInfo = null
    static Constants.LOG_LEVEL consoleLogLevel = Constants.LOG_LEVEL.INFO
    static Constants.LOG_LEVEL logLevel = Constants.LOG_LEVEL.ALL
    private static ArrayList<Object> fatalTargets = null
    private static AppLayerItem fatalItem = null
    private static Map fatalData = [:]
    private static File m_logFile = null
    private static synchronized Map<String, Long> m_timingInfo = new HashMap<String, Long>()
    private static synchronized Map<String, Long> m_timingInfoElapsed = new HashMap<String, Long>()
    private static synchronized Map<String, File> m_logFileThreads = new HashMap<String, File>()
    private static SimpleDateFormat m_messageDateFormatter = null

    Logger(def logNameType, String logDirectory) {
        m_messageDateFormatter = new SimpleDateFormat(Constants.LogDateFormat)
        SimpleDateFormat fileDateFormatter = new SimpleDateFormat(Constants.LogFileNameDateFormat)

        if(!new File(logDirectory).exists()) {
            new File(logDirectory).mkdirs()
        }
        m_logDirectory = logDirectory

        if (logNameType && logNameType instanceof Constants.LOG_FILENAMES) {
            logFileName = "${m_logDirectory}${File.separator}${logNameType.id}-${fileDateFormatter.format(new Date())}.log"
        } else if (logNameType && logNameType instanceof String) {
            logFileName = "${m_logDirectory}${File.separator}${logNameType.toString()}-${new SimpleDateFormat(Constants.LogFileNameTimeFormatShort).format(new Date())}.log"
        } else {
            logFileName = "${m_logDirectory}${File.separator}${Constants.LOG_FILENAMES.DEFAULT.id}-${fileDateFormatter.format(new Date())}.log"
        }

        m_logFile = new File(logFileName)
    }

    static Map<String, Object> generateJobOutputJson(int exitCode, String jobGuid = null) {
        Map<String, Object> output = [:]

        output.put('exit_code', exitCode.toString())
        String failClass = lastFatal ?: ""
        if(!StringUtils.isEmpty(jobGuid)) {
            failClass += " ${jobGuid}"
        }
        output.put('FailureClassification', failClass)
        output.put('Success', (exitCode == 0).toString())
        if(lastFatalInfo != null) {
            output.put('EnumName', lastFatalInfo.id)
            output.put('FailureCategory', lastFatalInfo.fatalCategory.id)
        } else {
            output.put('EnumName', Constants.FATAL_MESSAGE.UNKNOWN.id)
            output.put('FailureCategory', Constants.FATAL_MESSAGE.UNKNOWN.fatalCategory.id)
        }

        if(fatalData != null && !fatalData.isEmpty()) {
            output.put('FailureData', fatalData.toMapString())
        }

        if (null != fatalTargets && fatalTargets.size() > 0) {
            ArrayList<String> affectedSystems = new ArrayList<String>()
            fatalTargets.each {
                if (it instanceof Machine) {
                    affectedSystems.add(it.name)
                }else {
                    affectedSystems.add(it.toString())
                }
            }

            output.put('Affected_Systems', affectedSystems)
        }

        if (null != fatalItem) {
            output.put('Product_Name', fatalItem.name)
            output.put('Artifact_ID', fatalItem.artifactId)
            output.put('Product_Version', fatalItem.artifactVBP)
        }

        return output
    }

    // write the JSON output file that the JMA passes back to the UI
    static void writeJobOutputFile(String outputFile, int exitCode, String jobGuid = null) {
        if(null != outputFile) {
            if (!(new File(outputFile).parentFile).exists()) {
                new File(outputFile).parentFile.mkdirs()
            }
            new File(outputFile).write(new JsonBuilder(generateJobOutputJson(exitCode, jobGuid)).toPrettyString())
        }
    }

    private static String doMessageFormat(Constants.LOG_LEVEL messageLogLevel, String threadName, String message) {
        String msgLevel = String.format("%-5s", messageLogLevel.toString())

        if("main" == threadName || threadName.contains("@")) {
            return "${m_messageDateFormatter.format(new Date())} ${msgLevel} ${message}"
        } else {
            String threadNamePretty = "[${threadName}]"
            return "${m_messageDateFormatter.format(new Date())} ${msgLevel} ${threadNamePretty} ${message}"
        }
    }

    private static String prettifyMessage(String msg) {
        return msg.replace('<', '').replace('>', '')
    }

    @WithWriteLock
    private static void logMessage(Constants.LOG_LEVEL messageLogLevel, String message) {
        String threadName = Thread.currentThread().getName()
        String formatted_message = doMessageFormat(messageLogLevel, threadName, message)
        if (messageLogLevel.level <= consoleLogLevel.level) {
            println formatted_message
        }
        if (messageLogLevel.level <= logLevel.level) {
            if("main" == threadName || threadName.contains("@") || "Finalizer" == threadName) {
                m_logFile << "${prettifyMessage(formatted_message)}${System.getProperty("line.separator")}"
            } else {
                if(null == m_logFileThreads.get(threadName) || !(m_logFileThreads.get(threadName) instanceof File)) {
                    SimpleDateFormat fileDateFormatter = new SimpleDateFormat(Constants.LogFileNameDateFormat)
                    m_logFileThreads[threadName] = new File("${Logger.logDirectory}${File.separator}${threadName}-${fileDateFormatter.format(new Date())}.log")
                }
                m_logFileThreads[threadName] << "${prettifyMessage(formatted_message)}${System.getProperty("line.separator")}"
            }
        }
    }

    // If we had a Tuple like this; Tuple(FATAL_MESSAGE, item, target)... then we'd use this.
    static void Fatal(Tuple myTup) {
        Constants.FATAL_MESSAGE myEnum = (Constants.FATAL_MESSAGE)myTup.get(0)
        Object item = myTup.get(1)

        String target = ""
        if(myTup.size() >= 3)
            target = myTup.get(2) as String

        Map currentfatalData = [:]
        if(myTup.size() >= 4)
            currentfatalData = myTup.get(3) as Map

        Fatal(myEnum, item, target, null, currentfatalData)
    }

    static void Fatal(Constants.FATAL_MESSAGE enumValue, Object item, ArrayList<Object> target) {
        String tgtString = ""
        if(target.size() > 0) {
            fatalTargets = target
            tgtString += target[0].toString()
            if(target.size() > 1) {
                tgtString += " and ${target.size()-1} others"
            }
        }
        Fatal(enumValue, item, tgtString)
    }

    // AUTOMATIOO-8018 This is used so we have something we can write into the workOutput.json and report back to JQM
    static String setFatalForWorkOutput(Constants.FATAL_MESSAGE enumValue, Object item = "", String target = "", Map currentFatalData=[:]) {
        String itemString = item.toString()
        if (item instanceof AppLayerItem) {
            fatalItem = item
            itemString = item.artifactIdAndVbp
        }

        String message = enumValue.desc.replace("%%ITEM%%", itemString).replace("%%TARGET%%", target).replace("- -", "-")
        lastFatalInfo = enumValue
        lastFatal = message.toString()
        fatalData.putAll(currentFatalData)
        return message
    }

    static void Fatal(Constants.FATAL_MESSAGE enumValue, Object item = "", String target = "", Exception e = null, Map currentFatalData=[:]) {
        if(e != null){
            StringWriter sw = new StringWriter()
            e.printStackTrace(new PrintWriter(sw))
            logMessage(Constants.LOG_LEVEL.INFO, sw.toString())
        }

        String message = setFatalForWorkOutput(enumValue, item, target, currentFatalData)

        if(Constants.FATAL_MESSAGE.SUCCESS != lastFatalInfo) {
            logMessage(Constants.LOG_LEVEL.FATAL, message.toString())
            throw new Exception(message.toString())
        } else {
            logMessage(Constants.LOG_LEVEL.INFO, message.toString())
        }
    }

    private static void logHelperEx(Constants.LOG_LEVEL messageLogLevel, Object message, Exception ex = null) {
        if(message instanceof Exception) {
            StringWriter sw = new StringWriter()
            message.printStackTrace(new PrintWriter(sw))
            logMessage(messageLogLevel, sw.toString())
        } else if((message instanceof String || message instanceof GString) && null != ex) {
            StringWriter sw = new StringWriter()
            ex.printStackTrace(new PrintWriter(sw))
            logMessage(messageLogLevel, message.toString() + System.lineSeparator() + sw.toString())
        } else {
            logMessage(messageLogLevel, message.toString())
        }
    }

    static void Success(Object item = "") {
        String message = setFatalForWorkOutput(Constants.FATAL_MESSAGE.SUCCESS, item)

        logMessage(Constants.LOG_LEVEL.INFO, message.toString())
    }

    static void Error(Object message, Exception ex = null) {
        logHelperEx(Constants.LOG_LEVEL.ERROR, message, ex)
    }

    static void Warn(Object message, Exception ex = null) {
        logHelperEx(Constants.LOG_LEVEL.WARN, message, ex)
    }

    static void Info(Object message, Exception ex = null) {
        logHelperEx(Constants.LOG_LEVEL.INFO, message, ex)
    }

    static void Debug(Object message, Exception ex = null) {
        logHelperEx(Constants.LOG_LEVEL.DEBUG, message, ex)
    }

    static void Trace(Object message, Exception ex = null) {
        logHelperEx(Constants.LOG_LEVEL.TRACE, message, ex)
    }

    static void Test(Object message, Exception ex = null) {
        logHelperEx(Constants.LOG_LEVEL.TEST, message, ex)
    }

    static synchronized void StartTiming(String callingMethod) {
        m_timingInfo[callingMethod] = System.currentTimeMillis()
        // The initial elapsedTime should start at 0...
        if(null == m_timingInfoElapsed.get(callingMethod)) {
            m_timingInfoElapsed[callingMethod] = 0L
        }
        Trace("TimingStart[${callingMethod}] ${m_timingInfo.get(callingMethod)}")
    }

    static synchronized long GetStartTiming(String callingMethod) {
        if(null != m_timingInfo.get(callingMethod)) {
            return m_timingInfo[callingMethod]
        } else {
            Trace("GetStartTiming[${callingMethod}] TimingStart was not found. Sad.")
        }
        return 0L
    }

    static synchronized long StopTiming(String callingMethod) {
        if(null != m_timingInfo.get(callingMethod)) {
            long stopTime = System.currentTimeMillis()
            long elapsed = stopTime - m_timingInfo.get(callingMethod)
            m_timingInfoElapsed[callingMethod] = m_timingInfoElapsed[callingMethod] + elapsed
            Trace("TimingStop[${callingMethod}] ${stopTime}")
            return m_timingInfoElapsed[callingMethod]
        } else {
            Trace("TimingStop[${callingMethod}] TimingStart was not found. Sad.")
        }
        return 0L
    }

    static synchronized long GetElapsedTiming(String callingMethod) {
        if(null != m_timingInfoElapsed.get(callingMethod)) {
            return m_timingInfoElapsed[callingMethod]
        } else {
            Trace("GetElapsedTiming[${callingMethod}] Elapsed item was not found. Sad.")
        }
        return 0L
    }

    @WithWriteLock
    static synchronized void syncLog(boolean deleteFile=true) {
        try {
            String threadName = Thread.currentThread().getName()
            ArrayList<String> allLines = new ArrayList<String>()
            if(null != m_logFileThreads[threadName]) allLines = m_logFileThreads[threadName].readLines()
                m_logFile << "### Syncing log for ${threadName} ###" + System.getProperty("line.separator")
            allLines.each {
                m_logFile << prettifyMessage(it) + System.getProperty("line.separator")
            }
            m_logFile << "### Done syncing for ${threadName} ###" + System.getProperty("line.separator")
            if(deleteFile && null != m_logFileThreads[threadName]) {
                m_logFileThreads[threadName].delete()
            }
        } catch(Exception e){
            m_logFile << "an exception occurred in syncLog();  exeception:  ${e.message}" + System.getProperty("line.separator")
        }
    }

    static String formatMilliseconds(long milliseconds) {
        return String.format("%02d:%02d:%02d",
                TimeUnit.MILLISECONDS.toHours(milliseconds),
                TimeUnit.MILLISECONDS.toMinutes(milliseconds) % TimeUnit.HOURS.toMinutes(1),
                TimeUnit.MILLISECONDS.toSeconds(milliseconds) % TimeUnit.MINUTES.toSeconds(1))
    }

    static String getLogFileName() {
        return logFileName
    }

    static String getLogDirectory() {
        return m_logDirectory
    }

    static File getLogFile() {
        return m_logFile
    }

    void finalize() {
        m_timingInfoElapsed.keySet().sort().each { oneKey ->
            Info("Timing[${oneKey}] ${formatMilliseconds(m_timingInfoElapsed.get(oneKey))}")
        }
    }
}
