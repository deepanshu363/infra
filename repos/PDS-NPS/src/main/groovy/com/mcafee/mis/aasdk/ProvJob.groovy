package com.mcafee.mis.aasdk

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.DeploymentItem
import com.mcafee.mis.aasdk.app.environment.CDA_ON_CDA
import com.mcafee.mis.aasdk.app.environment.Environment
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.common.http.HttpBuilder
import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.provision.Provision
import com.mcafee.mis.aasdk.os.provision.VSphere
import com.mcafee.mis.aasdk.os.provision.GCP
import com.mcafee.mis.aasdk.os.provision.vsphere.VCenterBase
import com.mcafee.mis.aasdk.os.remoting.SshJ
import com.mcafee.mis.aasdk.sdk.v1.Job.BuildDone
import com.mcafee.mis.aasdk.test.*
import groovy.json.JsonBuilder
import groovy.json.JsonOutput
import groovy.json.JsonParserType
import groovy.json.JsonSlurper
import groovy.xml.MarkupBuilder
import com.mcafee.mis.aasdk.common.http.Method
import org.apache.commons.cli.*
import org.apache.commons.lang.StringUtils
import org.apache.commons.lang3.SystemUtils
import org.apache.commons.lang3.tuple.MutablePair
import org.apache.http.conn.ConnectTimeoutException

import java.text.SimpleDateFormat
import java.util.concurrent.ConcurrentHashMap
import java.util.jar.Attributes
import java.util.jar.JarFile
import java.util.jar.Manifest

import static com.mcafee.mis.aasdk.common.http.ContentType.JSON
import static com.mcafee.mis.aasdk.common.http.ContentType.TEXT
import static com.mcafee.mis.aasdk.common.http.Method.GET
import static com.mcafee.mis.aasdk.common.http.Method.POST
import static com.mcafee.mis.aasdk.sdk.v1.Job.BuildDone.callResourceManager
import static groovyx.net.http.ContentType.TEXT

class ProvJob {
    private static Core m_aasdk

    private static Map theWork

    private static String m_jobGuid = null
    private static String m_stepName = null

    private static boolean m_podWasIntendedForStorage = false
    private static boolean m_podWasSuccessfullyStored = false

    private static boolean m_validateHostnameWithIp = false

    private static boolean callFreeLeaseInEportal = false

    static getJobGuid() {
        return m_jobGuid
    }

    static void main(String[] args) {
        long startTime = System.currentTimeMillis()
        int exitCode = -1
        try {
            exitCode = bigTryCatch(args)
        } catch (Exception ex) {
            StringWriter sw = new StringWriter()
            ex.printStackTrace(new PrintWriter(sw))
            if(null != m_aasdk && null != m_aasdk.Log) {
                m_aasdk.Log.Error("Exception from bigTryCatch")
                m_aasdk.Log.Error(sw)
                if(m_aasdk.Log.lastFatal == null) {
                    m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.EXCEPTION, ex.message, m_jobGuid)
                }
            } else {
                System.println("Exception from bigTryCatch")
                System.println(sw)
            }
        } finally {
            // There can be cases where the stack blows up validating a config when machine names are longer than 15 chars for ex, and we need to load the jsonProps again before calling buildDone to release the mutex
            if(m_aasdk.Config.jsonProps == null || m_aasdk.Config.jsonProps.isEmpty()) {
                m_aasdk.Log.Debug("jsonProps is null or empty, load it again and skip validation checks this time.")
                m_aasdk.Config.m_retryWithMinimumProps = true
                m_aasdk.Config.loadJSONProps()
            }

            m_aasdk.Log.Info("NPS: Execution of ${m_stepName} has ended. Report back to JQM with exitCode ${exitCode}")
            if(!m_aasdk.Config.isDev()) {
                m_aasdk.Log.Info("NPS: Reporting exitCode ${exitCode} back to JQM for step ${m_stepName}")
                Map payload = [:]
                payload.put("masterGuid", theWork.masterGuid)
                payload.put("jobQueueId", theWork.id)
                payload.put("stepId", m_aasdk.jobQueueStepId)
                if(m_aasdk.Log.getLogFile().exists()) {
                    payload.put("stdOut", m_aasdk.Log.getLogFile().getText())
                } else {
                    // Send error to both fields, so user will see it either ways
                    payload.put("stdErr", "httpStatusCode=${exitCode}, message=${m_aasdk.Log.getLogFileName()} does not exist")
                    payload.put("stdOut", payload.get("stdErr"))
                }
                m_aasdk.Helper.addJobQueueData(m_aasdk.Config.getJqmFqdn(), payload)
            }

            if(!m_aasdk.Config.isDev()) {
                m_aasdk.Log.Info("Calling BuildDone.callBuildDone() to release RM pod build mutex")
                if(!BuildDone.callBuildDone(m_aasdk)) {
                    m_aasdk.Log.Error("Failed to call BuildDone.callBuildDone()")
                }
            }

            int durationSecs = Constants.millisecondsToSeconds(System.currentTimeMillis() - startTime)
            int expectedDuration = getJobStepTimeout(m_stepName)

            Constants.JOB_STATUS jobStatus = Constants.JOB_STATUS.FAILED
            if(exitCode == 0) {
                jobStatus = Constants.JOB_STATUS.COMPLETED
                if(m_aasdk.Log.lastFatal == null) {
                    m_aasdk.Log.Success("${m_stepName} completed successfully")
                    if(m_stepName == "NPS_DESTROY" && m_podWasIntendedForStorage && m_podWasSuccessfullyStored) {
                        m_aasdk.Log.Success("POD was stored successfully")
                    }
                }
            }
            if(durationSecs > expectedDuration) {
                jobStatus = Constants.JOB_STATUS.TIMEDOUT
                if(m_aasdk.Log.lastFatal == null) {
                    m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.PROCESSEXECUTION, m_stepName, m_jobGuid)
                }
            }

            m_aasdk.Log.Info("bigTryCatch: finishStep for ${m_stepName} on ${m_jobGuid} with exitCode ${exitCode}")
            if(m_aasdk.Config.isDev()) {
                m_aasdk.Log.Info("main() ${m_stepName} ${durationSecs}")
            } else {
                // Notify ePortal over ReportIn api
                m_aasdk.Helper.doEportalReportIn(m_aasdk, [
                        "masterGuid"  : theWork.masterGuid.toString(),
                        "jobState"    : jobStatus,
                        "stepName"    : m_stepName,
                        "stepFinished": true,
                        "jobGuid"     : m_jobGuid // TODO: Deprecate this after AUTOMATIOO- i.e once destroy is no longer a seperate job
                ]
                )
                m_aasdk.Helper.finishStep(m_aasdk.Config.getJqmFqdn(), m_jobGuid, m_stepName, true, null, exitCode, durationSecs)
            }

            if(0 == exitCode && callFreeLeaseInEportal && !m_aasdk.Config.isDev()) {
                m_aasdk.Log.Info("We created an Orbit HotSpare. Call freeLease in ePortal to store this.")
                if(!Helper.doEportalFreeLease(m_aasdk, m_aasdk.Config.getJobGuid())) {
                    m_aasdk.Log.Error("Unable to call freeLease in ePortal")
                    m_aasdk.Helper.finishStep(m_aasdk.Config.getJqmFqdn(), m_jobGuid, m_stepName, true, null, 64, durationSecs)
                    exitCode |= 64
                }
            }
        }

        System.exit(exitCode)
    }

    static int bigTryCatch(String[] args) {
        CommandLineParser parser = new DefaultParser()

        // This is our 'default' for isDev. When running in CDA, it'll be false.
        // When executed from the gradle, it *should* be as-specifed on the command line, or 'true' if not specified.
        boolean isDev = false

        String propsFile = null
        String outputFile = null

        String jobGuid = null
        String jqmFqdn = null
        int jobQueueStepId = -1

        Options theOptions = setupOptions()
        CommandLine cmd
        try {
            // parse the command line arguments
            cmd = parser.parse(theOptions, args)
        } catch( ParseException exp ) {
            // oops, something went wrong
            System.err.println("Parsing failed.  Reason: " + exp.getMessage())
            System.exit(1)
            //throw new Exception(exp.getMessage())
        }

        String taskName = cmd.getOptionValue("task")

        if(taskName == "getVersionJson") {
            println getVersionJson()
            System.exit(0)
        }


        cmd.options.each { println(it) }

        String stepName = "bootstrap"
        if(cmd.hasOption("step")) {
            stepName = cmd.getOptionValue("step")
            m_stepName = stepName
        }

        if(cmd.hasOption("propsFile")) {
            propsFile = cmd.getOptionValue("propsFile")
        }
        if(cmd.hasOption("outputFile")) {
            outputFile = cmd.getOptionValue("outputFile")
        }

        if(cmd.hasOption("isDev")) {
            isDev = Boolean.parseBoolean(cmd.getOptionValue("isDev", "false"))
        }
        if(cmd.hasOption("guid")) {
            jobGuid = cmd.getOptionValue("guid")
            m_jobGuid = jobGuid
        }
        if(cmd.hasOption("jqmFqdn")) {
            jqmFqdn = cmd.getOptionValue("jqmFqdn")
        }
        if(cmd.hasOption("jobQueueStepId")) {
            jobQueueStepId = Integer.parseInt(cmd.getOptionValue("jobQueueStepId"))
        }

        if("runUnitTests" == taskName) {
            m_aasdk = new Core(true, isDev, propsFile, false, "cdaappprod001.beaeng.mfeeng.org", null, Constants.LOG_FILENAMES.DEFAULT, false)
            runUnitTests()
        }

        if("getVersion" == taskName) {
            m_aasdk = new Core(true, isDev, propsFile, false, null, null, Constants.LOG_FILENAMES.DEFAULT, false)
            getVersion()
        }

        validateCmdLineArguments(jobGuid, propsFile, isDev, jqmFqdn)

        String jobRootFolder = System.getProperty("user.dir") //user.dir is the directory that the java process was run from. Bootstrapping happens in prov.bat before NPS is run.
        String automationDir = Config.getAutomationDir()
        if(SystemUtils.IS_OS_LINUX) {
            automationDir = Config.getAutomationDirEx(Constants.OSTYPE.LINUX)
        }

        Constants.LOG_FILENAMES logFileType = getLogFileName(stepName)
        m_aasdk = new Core(isDev, automationDir, logFileType)
        String fullPathToPropsFile
        if(m_aasdk.Config.isDev() && !StringUtils.isEmpty(propsFile)) {
            m_aasdk.Log.Info("Loading a custom propsFiles. propsFile = ${propsFile}")
            fullPathToPropsFile = m_aasdk.Helper.joinPaths(jobRootFolder, propsFile)
        } else {
            propsFile = jobGuid + ".json"
            fullPathToPropsFile = m_aasdk.Helper.joinPaths(jobRootFolder, propsFile)
        }
        File filePropsFile = new File(fullPathToPropsFile)

        if(null == outputFile) {
            m_aasdk.Log.Warn("outputFile hasn't been set.")
            outputFile = "workOutput.json"
        }

        m_aasdk.jobQueueStepId = jobQueueStepId
        if(!m_aasdk.Config.isDev()) {
            // Do not mark the job InProgress if we're executing from a jumpbox
            setJobInProgress(jqmFqdn, jobQueueStepId, stepName, jobGuid, args)
        }

        m_aasdk.Log.Trace("propsFile = ${propsFile} & jobQueueStepId = ${jobQueueStepId}")
        //if isDev true, and a propsFile exists locally, don't booststrap. Otherwise always bootstrap.
        if(!m_aasdk.Config.isDev() || !filePropsFile.exists()) {
            if(StringUtils.isEmpty(jobGuid)) {
                throw new Exception("Error: cmd line parameter guid was not set, and a propsFile does not already exist. Cannot proceed.")
            }
            propsFile = bootstrapPBJ(jqmFqdn, jobGuid)
            m_aasdk.Log.Trace("bootstrapPBJ: propsFile = ${propsFile}")
        } else {
            m_aasdk.Log.Info("Skipping bootstrapPBJ because isDev is true and a propsFile is present")
        }

        File oldLogger = m_aasdk.Log.getLogFile()

        if (stepName == "NPS_DESTROY") {
            m_aasdk = new Core(true, isDev, logFileType, propsFile, jqmFqdn)
        } else {
            m_aasdk = new Core(false, isDev, propsFile, true, jqmFqdn, null, logFileType, true)
        }

        oldLogger.append(System.lineSeparator() + System.lineSeparator())
        oldLogger.append("Logging will continue here:${System.lineSeparator()}")
        oldLogger.append(m_aasdk.Log.getLogFile().getAbsolutePath())
        oldLogger.append(System.lineSeparator())
        oldLogger.finalize()

        if(cmd.hasOption("sourceVmFolder")) {
            m_aasdk.Config.sourceVmFolder = cmd.getOptionValue("sourceVmFolder")
            if(null != m_aasdk.Config.sourceVmFolder && m_aasdk.Config.sourceVmFolder.contains('\\')) {
                throw new Exception("sourceVmFolder cannot contain backslashes \\.  Please replace them with forward slashes /")
            }
        }

        if(!new File(m_aasdk.getConfig().getProjectWorkspace(SystemUtils.IS_OS_LINUX)).exists()) {
            new File(m_aasdk.getConfig().getProjectWorkspace(SystemUtils.IS_OS_LINUX)).mkdirs()
        }

        m_aasdk.Log.logLevel = Constants.LOG_LEVEL.ALL
        //m_aasdk.Log.consoleLogLevel = Constants.LOG_LEVEL.ALL

        m_aasdk.Log.Info("Args: ${args}")
        int exitCode = 1

        switch(stepName) {
        // main entry points
            case 'NPS_PROV':
                exitCode = NPS_PROV(outputFile)
                break
            case 'BUILD_CTRL':
                exitCode = jobBuildController(outputFile)
                break
            case 'CLEAN_ENV':
                exitCode = jobReapPod(outputFile)
                break
            case 'NPS_DESTROY':
                m_validateHostnameWithIp = false
                exitCode = NPS_DESTROY(outputFile)
                break
            case 'ORBIT_PROV':
                exitCode = ORBIT_PROV()
                break
            case 'RED_MOVE':
                exitCode = RED_MOVE()
                break
            case 'RED_CONF':
                exitCode = RED_CONF()
                break
            default:
                switch(taskName) {
                    case 'getVersion':
                        getVersion()
                        break
                        // Dev entry points
                    case 'deployNRA':
                        deployNRA()
                        break
                    case 'testNRA':
                        testNRAThreaded()
                        break
                    case 'validateJson':
                        validateJson()
                        break
                    case 'runUnitTests':
                        runUnitTests()
                        break
                    default:
                        if(stepName.startsWith("NPS_SNAPSHOT")) {
                            exitCode = createPodReuseSnapshot(outputFile, stepName)
                        } else {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.INVALIDJSON, "Task not found: ${taskName}. Step name unknown: ${stepName}")
                            break
                        }
                }
        }
        //m_aasdk.Log.Debug("bigTryCatch() Writing outputFile: ${m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile)}")
        //m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)

        //m_aasdk.finalize()
        return exitCode
    }
    
    public static boolean validateCmdLineArguments(String jobGuid, String propsFile, boolean isDev, String jqmFdqn){
        if(StringUtils.isEmpty(jqmFdqn)){
            throw new Exception("Error: cmd line parameter jqmFDQN was not set. Cannot proceed.")
        }
        
        //validate command line arguments
        if(StringUtils.isEmpty(jobGuid) && (!isDev || StringUtils.isEmpty(propsFile))){
            throw new Exception("Error: cmd line parameter guid was not set, and we are not in an isDev = true with a propsFile setup. Cannot proceed.")
        }
    }

    public static Constants.LOG_FILENAMES getLogFileName(String stepName){
        Constants.LOG_FILENAMES logFileType
        switch(stepName) {
            case 'NPS_PROV':
                logFileType = Constants.LOG_FILENAMES.PROVISIONMACHINES
                break
            case 'BUILD_CTRL':
                logFileType = Constants.LOG_FILENAMES.BUILDCONTROLLER
                break
            case 'CLEAN_ENV':
                logFileType = Constants.LOG_FILENAMES.CLEANENV
                break
            case 'NPS_DESTROY':
                logFileType = Constants.LOG_FILENAMES.DESTROY
                break
            case 'RED_MOVE':
                logFileType = Constants.LOG_FILENAMES.REDMOVE
                break
            case 'RED_CONF':
                logFileType = Constants.LOG_FILENAMES.REDCONFIGURE
                break
            default:
                if(stepName.startsWith("NPS_SNAPSHOT")) {
                    logFileType = Constants.LOG_FILENAMES.CREATESNAPSHOT
                } else {
                    logFileType = Constants.LOG_FILENAMES.DEFAULT
                }
                break
        }
        return logFileType
    }

    public static void setJobInProgress(String jqmFqdn, int jobQueueStepId, String stepName, String jobGuid, String[] cmdArgs) {
        //m_aasdk = new Core(true, isDev, null, false, cmd.getOptionValue("automationDir"), logFileType, false)
        //m_aasdk = new Core(isDev, cmd.getOptionValue("automationDir"), jobGuid)
        if(-1 != jobQueueStepId) {
            m_aasdk.jobQueueStepId = jobQueueStepId
        }

        String argsForRexec = cmdArgs.join(" ")
        m_aasdk.Log.Info("argsForRexec = ${argsForRexec}")
        theWork = getWorkObjectFromJqm(jqmFqdn, jobGuid, !m_aasdk.Config.isDev())

        // Update JobQueue with hi-level step related info
        Map patchData = [
                "jobState"        : Constants.JOB_STATUS.INPROGRESS,
                "progress"        : theWork.get("progress", 1) + 1,
                //"created": Instant.now().toString(), // UNUSED by ePortal/Splunk. If need be we can uncomment this
                "stateDescription": stepName + " is running...",
                "parameters"      : argsForRexec
        ]

        InetAddress localAddress = InetAddress.getLocalHost()
        if(theWork.state > 0) {
            patchData["worker"] = "http://" + localAddress.getCanonicalHostName() + ":" + m_aasdk.Config.getNRAPort() + "/"
        }
        List patchPayload = m_aasdk.Helper.generateHttpPatchPaylod(patchData)
        if(!m_aasdk.Helper.updateJobQueue(jqmFqdn, jobGuid, [:], patchPayload)) {
            AResult aResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Failed to update JQM JobQueue", null)
            aResult.httpStatusCode = 500
        }

        // AUTOMATIOO-8031
        // Notify ePortal over ReportIn api
        m_aasdk.Helper.doEportalReportIn(m_aasdk, [
                "masterGuid"  : theWork.masterGuid.toString(),
                "jobState"    : Constants.JOB_STATUS.INPROGRESS,
                "stepName"    : m_stepName,
                "stepFinished": false,
                "jobGuid"     : m_jobGuid // TODO: Deprecate this after AUTOMATIOO- i.e once destroy is no longer a seperate job
        ],
                jqmFqdn // We must set this manually because Config.getEportalUrl() (used by doEportalReportIn) won't return the correct URL yet.
        )

        if(jobQueueStepId == -1) {
            //m_aasdk.Log.Info("We need to call ourselves with a jobQueueStepId: ${argsForRexec}")
            m_aasdk.Log.Info("We need to get a jobQueueStepId for this step: ${stepName}")

            // This copies the executeInfo from the _INIT step the main step.
            // It provides enough info for ePortal to ask the NPS service for the output of the step for UI consumption
            // AUTOMATIOO-7921
            m_aasdk.Log.Info("But first we will harvest the executeInfo from the INIT step: ${stepName}_INIT")
            String execInfoStr = JsonOutput.toJson([:])
            Object initData = m_aasdk.Helper.getJobQueueStepsById(jqmFqdn, (int)theWork.masterId)
            initData.each { oneStep ->
                if(!StringUtils.isEmpty(oneStep.name) && oneStep.name == "${stepName}_INIT") {
                    execInfoStr = oneStep.executeInfo
                    m_aasdk.Log.Info("executeInfo was harvested: ${execInfoStr}")
                    return
                }
            }

            // Notify JQM that the step execution will start soon
            Map payload = ["jobQueueId": theWork.masterId, "name": stepName, "progress": 0, "executeInfo": execInfoStr, "isVisible": true]
            payload.put("remoteHost", localAddress.getCanonicalHostName())
            jobQueueStepId = m_aasdk.Helper.addJobQueueStep(jqmFqdn, payload)
            m_aasdk.jobQueueStepId = jobQueueStepId
        }

        if(-1 == jobQueueStepId && !m_aasdk.Config.isDev()) {
            m_aasdk.Log.Error("NPS: We still do not have a valid jobQueueStepId: ${jobQueueStepId}")
            System.exit(1)
        }
    }

    private static String bootstrapPBJ(String jqmFqdn, String jobGuid) {
        String fullPath = Helper.joinPaths(SystemUtils.IS_OS_LINUX, System.getProperty('user.dir'), jobGuid + ".json")
        File propsFile = new File(fullPath)

        // Write json payload to props file
        if(propsFile.exists()) {
            SimpleDateFormat dateFormatter = new SimpleDateFormat(Constants.LogFileNameDateFormat)
            String suffix = dateFormatter.format(new Date())
            String targetFullFilename = m_aasdk.Helper.joinPaths(fullPath + "." + suffix)
            m_aasdk.Log.Info("Backing up existing PBJ to: ${targetFullFilename}")
            propsFile.renameTo(targetFullFilename)
        }

        if(null != theWork) {
            //Do we care to double check JQM's work?
            theWork = getWorkObjectFromJqm(jqmFqdn, jobGuid,false)
        }
        propsFile.createNewFile()
        propsFile.setText(theWork.resolvedPodBuildJSON.toString())
        m_aasdk.Log.Info("Wrote new PBJ to ${propsFile.getAbsolutePath()}")

        //Files.copy(new File("${jobGuid}.json").toPath(), new File("${jobRoot}/${jobGuid}.json").toPath(), StandardCopyOption.REPLACE_EXISTING)
        //Files.move(new File("${jobGuid}.json").toPath(), new File("${jobRoot}/${jobGuid}.json").toPath(), StandardCopyOption.REPLACE_EXISTING)
        //Files.copy(new File("${m_aasdk.Config.getProjectRoot()}\\scripts\\wrappers\\prov.bat").toPath(), new File("${jobRoot}/scripts/wrappers/prov.bat").toPath(), StandardCopyOption.REPLACE_EXISTING)

        if(StringUtils.isEmpty(propsFile.getName())) {
            throw new Exception("Failed to bootstrap")
        }
        return propsFile.getName()
    }

    private static Map getWorkObjectFromJqm(String jqmFqdn, String jobGuid, boolean doPayloadChecks = true) {
        AResult aResult
        // Ask for the job payload from the jqmFqdn

        Map workObj = [:]
        try {
            workObj = m_aasdk.Helper.getJobDetails(jqmFqdn, jobGuid)
            if (null == workObj) {
                aResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Job not found", null)
                aResult.httpStatusCode = 404
            }
        } catch (AssertionError ex) {
            aResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Did not find a valid job payload", ex)
            aResult.httpStatusCode = 400
        } catch (ex) {
            aResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Unknown error finding valid job payload", ex)
            aResult.httpStatusCode = 500
        }
        // Check if we need to abort
        if (null != aResult) {
            createWinEventAndThrowEx([] as String[], jobGuid, aResult)
        }

        if(doPayloadChecks) {
            m_aasdk.Log.Info("Performing payload checks")
            // Check JobState, Progress and JobEnded to determine if we need to proceed OR abort
            try {
                if(!([Constants.JOB_STATUS.WAITING, Constants.JOB_STATUS.INPROGRESS].contains(Constants.JOB_STATUS."${workObj.get("jobState").toString().toUpperCase()}"))) {
                    aResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Job payload check - Unexpected JobState=${workObj.get("jobState")}", null)
                }
            } catch(ex) {
                m_aasdk.Log.Warn("Unknown JobState=${workObj.get("jobState")}, ex=${ex.message}, continuing with other checks...")
            }
            if(workObj.get("progress", 0) >= 100) {
                aResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Job payload check - Unexpected Progress=${workObj.get("progress")}", null)
            } else if(null != workObj.get("jobEnded")) {
                //aResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Job payload check - Unexpected JobEnded=${workObj.get("jobEnded")}", null)
            }
            // Check if we need to abort
            if(null != aResult) {
                aResult.httpStatusCode = 403
                createWinEventAndThrowEx([] as String[], jobGuid, aResult)
            }

            // Get the next step that needs to be executed
            ArrayList<HashMap> jobSteps = m_aasdk.Helper.getJobStepsNps(workObj)
            if(null == workObj.state || workObj.state >= jobSteps.size()) {
                aResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Job payload check - Step state=${workObj.state}, jobSteps=${jobSteps}", null)
                aResult.httpStatusCode = 403
                createWinEventAndThrowEx([] as String[], jobGuid, aResult)
            }
        } else {
            m_aasdk.Log.Warn("Skipping payload checks...")
        }

        return workObj
    }

    private static Options setupOptions() {
        // create Options object
        Options options = new Options()

        Option optTask = new Option(null, "task", true, "The task to run")
        optTask.setArgName("taskName")
        optTask.setRequired(true)
        options.addOption(optTask)

        Option optStep = new Option(null, "step", true, "The step to run")
        optStep.setArgName("stepName")
        optStep.setRequired(false) // So runUnitTests works
        options.addOption(optStep)

        Option optGuid = new Option(null, "guid", true, "The job GUID to run")
        optGuid.setArgName("guid")
        optGuid.setRequired(false) // So runUnitTests works
        options.addOption(optGuid)

        Option optJqmFqdn = new Option(null, "jqmFqdn", true, "The JQM instance to ask for work")
        optJqmFqdn.setArgName("jqmFqdn")
        optJqmFqdn.setRequired(false) // So runUnitTests works
        options.addOption(optJqmFqdn)

        Option optJobQueueStepId = new Option(null, "jobQueueStepId", true, "The JQM jobQueueStepId used to JobStepActivity updating")
        optJobQueueStepId.setArgName("jobQueueStepId")
        optJobQueueStepId.setRequired(false)
        options.addOption(optJobQueueStepId)



        Option optPropsFile = new Option(null, "propsFile", true, "The properties file to use")
        optPropsFile.setArgName("file")

        Option optOutputFile = new Option(null, "outputFile", true, "The job output file to write to for the JMA")
        optOutputFile.setArgName("output")

        Option optSourceVmFolder = new Option(null, "sourceVmFolder", true, "The VM folder to use for VM cloning.")
        optSourceVmFolder.setArgName("folder")
        options.addOption(optSourceVmFolder)

        Option optSnapshotName = new Option(null, "snapshotName", true, "The snapshot we're acting on")
        optSnapshotName.setArgName("snap")

        Option optAutomationDir = new Option(null, "automationDir", true, "The automation base directory to use")
        optAutomationDir.setArgName("dir")

        options.addOption(optPropsFile)
        options.addOption(optOutputFile)
        options.addOption(optSnapshotName)
        options.addOption(optAutomationDir)
        options.addOption(optSourceVmFolder)

        Option optIsDev = new Option(null, "isDev", true, "Are we executing from a development box?")
        optIsDev.setArgName("true|false")
        optIsDev.setRequired(false)
        optIsDev.setType(boolean)
        options.addOption(optIsDev)

        OptionGroup og = new OptionGroup()
        og.setRequired(false)

        Option optPodType = new Option(null, "podType", true, "The type of POD to generate")
        optPodType.setArgName("OnPrem|Cloud")
        optPodType.setRequired(true)
        og.addOption(optPodType)
        options.addOptionGroup(og)

        return options
    }

    static String getPropertyHelper(String searchText){
        //m_aasdk.Log.Info("cmBuild value" +  System.getProperty('cmBuild'))
        //m_aasdk.Log.Info("cmBuild values" + Project.getProperties())
        Properties prop = new Properties()
        String cmBuildValue = null

        try {
            InputStream input = new FileInputStream("${m_aasdk.Config.getProjectRoot()}\\gradle.properties")

            // load a properties file
            prop.load(input)

            // get the property value and print it out
            m_aasdk.Log.Debug("cmBuild value is " + prop.getProperty("cmBuild"))
            m_aasdk.Log.Debug("cmBuild value is " + (prop.getProperty("aasdkVersion")))
            cmBuildValue = prop.getProperty(searchText)

        } catch (IOException ex) {
            ex.printStackTrace()
        }
        return cmBuildValue
    }

    static runUnitTests() {

        CommonTest commonTest = new CommonTest(m_aasdk)
        ConfigTest configTest = new ConfigTest(m_aasdk)
        HelperTest helperTest = new HelperTest(m_aasdk)
        OSLayerTest osLayerTest = new OSLayerTest(m_aasdk)
        ParallelsTest parallelsTest = new ParallelsTest(m_aasdk)

        commonTest.reloadProps = false
        configTest.reloadProps = false
        helperTest.reloadProps = false
        osLayerTest.reloadProps = false
        parallelsTest.reloadProps = false

        commonTest.RunTests()
        configTest.RunTests()
        helperTest.RunTests()
        osLayerTest.RunTests()
        parallelsTest.RunTests()

        //This order needs to be preserved
        JsonValidatorTest  jsonTest =  new JsonValidatorTest(m_aasdk)
        jsonTest.reloadProps = false
        jsonTest.RunTests()

        commonTest.printResults()
        configTest.printResults()
        helperTest.printResults()
        osLayerTest.printResults()
        parallelsTest.printResults()
        jsonTest.printResults()

        commonTest.summarizeResults()
        configTest.summarizeResults()
        helperTest.summarizeResults()
        osLayerTest.summarizeResults()
        parallelsTest.summarizeResults()
        jsonTest.summarizeResults()

        if(commonTest.failures > 0 || configTest.failures > 0 || helperTest.failures > 0 || osLayerTest.failures > 0 || parallelsTest.failures > 0 || jsonTest.failures > 0) {
            println "Some tests failed!"
            System.exit(1)
        }
        System.exit(0)
    }

    static getVersionJson() {
        String toRet = null
        try {
            Enumeration resEnum = Thread.currentThread().getContextClassLoader().getResources(JarFile.MANIFEST_NAME)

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

        String theVer = toRet ?: "Unknown"
        return "{\"version\": \"${theVer}\"}"
    }

    static getVersion() {
        println "<" + m_aasdk.getRunningNodeProvVersion() + ">"
        System.exit(0)
    }

    static void deployNRA(ArrayList<Machine> machines = new ArrayList<Machine>()) {
        OSLayer os = new OSLayer(m_aasdk, m_validateHostnameWithIp)
        os.downloadNRA()
        if (machines.isEmpty()) {
            machines = os.getMachines(true)
        }
        machines.each {it.setIPAddress(null) }
        if(os.deployNRA(machines)) {
            System.exit(0)
        }
        System.exit(1)
    }

    static void testNRAThreaded() {
        OSLayer osLayer = new OSLayer(m_aasdk, m_validateHostnameWithIp)
        Object myLock = new Object()
        int exitCode = 0
        m_aasdk.Log.StartTiming("tearDownPodThreadedEx")
        ArrayList<Machine> targetMachines = osLayer.getMachines(true)

        ArrayList<Thread> myThreads = new ArrayList<Thread>()

        m_aasdk.Log.Info("Starting all shutdown/poweron threads (${targetMachines.size()})")
        targetMachines.each {mach ->
            m_aasdk.Log.Info("Starting thread for ${mach.getName()}")
            Thread oneThread = Thread.start(mach.getName(), {
                try {
                    boolean toRet = true
                    while(toRet && exitCode == 0) {
                        m_aasdk.Log.Info("Shutting down VM: ${mach.name}")
                        toRet = mach.shutdown(true)
                        if(!toRet) {
                            m_aasdk.Log.Error("${mach.getName()} failed to shutdown()!")
                            throw new Exception("${mach.getName()} failed to shutdown()")
                        }
                        m_aasdk.Log.Info("Sleeping for 30 seconds: ${mach.name}")
                        Thread.sleep(30000)
                        m_aasdk.Log.Info("Powering on VM: ${mach.name}")
                        toRet = mach.powerOn()
                        if(!toRet) {
                            m_aasdk.Log.Error("${mach.getName()} failed to powerOn()!")
                            throw new Exception("${mach.getName()} failed to powerOn()")
                        }
                        m_aasdk.Log.Info("Waiting for NRA for upto 5 minutes: ${mach.name}")
                        mach.waitForNra(300)
                    }
                } catch(Exception ex) {
                    synchronized(myLock) {
                        exitCode = 1
                    }
                    throw ex
                } finally {
                    m_aasdk.Log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }

        myThreads.each {
            it.join()
        }

        System.exit(exitCode)
    }

    static void testNRA() {
        OSLayer osLayer = new OSLayer(m_aasdk, m_validateHostnameWithIp)
        osLayer.getMachinesByOSType(Constants.OSTYPE.WINDOWS).each {
            println it.execute("ipconfig", 5, true)
        }
        osLayer.getMachinesByOSType(Constants.OSTYPE.LINUX).each {
            println it.execute("ifconfig", 5, true)
        }
    }

    static void validateJson() {
        m_aasdk.Log.Info("validateJson")
        OSLayer osLayer = new OSLayer(m_aasdk)

        JsonValidator jsonValidator =  new JsonValidator(m_aasdk)
        if(null == m_aasdk.Config.getResultsURL()) {
            throw new Exception("resultsURL is null")
        } else if(null == m_aasdk.Config.getEsxHost()) {
            throw new Exception("getEsxHost is null")
        } else if(null == m_aasdk.Config.getPodNumber()) {
            throw new Exception("podNumber is null")
        } else if(null == m_aasdk.Config.getVCenterName()) {
            throw new Exception("VCenterName is null")
        } else if(null == m_aasdk.Config.getDatastore()) {
            throw new Exception("getDatastore is null or does not exist")
        } else if(null == m_aasdk.Config.getSubnetMask()) {
            throw new Exception("getSubnetMask is null or does not exist")
        } else if(null == m_aasdk.Config.getDefaultGateway()) {
            throw new Exception("getDefaultGateway is null or does not exist")
        } else if(null == m_aasdk.Config.getNetworkVLAN()) {
            throw new Exception("getNetworkVLAN is null or does not exist")
        } else if(null == m_aasdk.Config.getDNSList() || m_aasdk.Config.getDNSList().isEmpty()) {
            throw new Exception("getDNSList is null or is empty")
        } else if(null == m_aasdk.Config.getDomain()) {
            throw new Exception("getDomain is null or is empty")
        } else if(null == m_aasdk.Config.getResourceManagerUrl()) {
            throw new Exception("getResourceManagerUrl is null or is empty")
        }

        m_aasdk.Log.Info("#=> Checking all Machines for requiredArtifacts")
        ArrayList<String> errorMessage = new ArrayList<String>()
        ArrayList<Machine> theMachines = osLayer.getMachines(true)
        theMachines.each {mach ->
            if(mach.getRequiredArtifacts().size() > 0) {
                boolean machineIsGood = true
                ArrayList<String> allRequired = mach.getRequiredArtifacts()
                ArrayList<DeploymentItem> assignedArtifacts = mach.getDeploymentItems()
                m_aasdk.Log.Info("#==> Checking ${mach.getName()} for artifacts '${allRequired}'")
                allRequired.each { aRequired ->
                    ArrayList<DeploymentItem> artifactsFound = assignedArtifacts.findAll{oneAssigned -> oneAssigned.ArtifactId == aRequired}
                    if(artifactsFound.size() == 0) {
                        String msg = "#===> Machine ${mach.getName()} is missing a required artifact '${aRequired}'"
                        errorMessage.add(msg)
                        m_aasdk.Log.Error(msg)
                        machineIsGood = false
                    } else {
                        m_aasdk.Log.Trace("#===> ${mach.getName()} contains artifact ${aRequired}")
                    }
                }
                if(machineIsGood) {
                    m_aasdk.Log.Info("#==> ${mach.getName()} contains all required artifacts '${allRequired}'")
                }
            } else {
                m_aasdk.Log.Info("#=> Machine ${mach.getName()} does not have any required artifacts")
            }

        }

        errorMessage.addAll(jsonValidator.checkIfExtensionExistsonEndpoints())
        errorMessage.addAll(jsonValidator.checkOnlySingleIsoInMachines())
        errorMessage.addAll(jsonValidator.checkOnlyISOInServerMachines())
        errorMessage.addAll(jsonValidator.findDuplicatesInProductAssignments())
        errorMessage.addAll(jsonValidator.findBitnessOfProductsAndAssignments())
        errorMessage.addAll(jsonValidator.findPatchesInProductAssignments())
        errorMessage.addAll(jsonValidator.checkIfSQLexists())

        if(errorMessage.size() > 0) {
            errorMessage.each {
                m_aasdk.Log.Error(it)
            }
            throw new Exception(errorMessage.collect{it.toString()}.toString())
        }

        m_aasdk.Log.Info("#=> All machines have their required artifacts!")
    }

    //This calls the RM API to see if we can store the pod , We send the original json + Master guid to RM
    static boolean askRmIfStorageIsAllowed(boolean isOrbitNode = false) {
        m_aasdk.Log.Info("askRmIfStorageIsAllowed()")

        String guid = m_aasdk.Config.getJobGuid()
        String jsonFile = m_aasdk.Config.joinPaths(System.getProperty("user.dir"), m_aasdk.Config.getPropertiesFile())
        String targetPropsFile = jsonFile + ".orig"
        HashMap theProps = null

        //#TODO: Until appcreator machine moves to eportal we need to pass the original json to resource manager other wise DE pods with linux machines will not match
        // https://jira-lvs.prod.mcafee.com:8443/browse/AUTOMATIOO-4950
        [targetPropsFile, jsonFile].each {
            m_aasdk.Log.Debug("Checking if JSON exists: ${it}")
            if(new File(it).exists()) {
                m_aasdk.Log.Trace("Loading JSON from file: ${it}")
                theProps = m_aasdk.Config.parseJsonFromFile(new File(it))
                return
            }
        }
        if(theProps == null) {
            m_aasdk.Log.Error("We could not find a json file, not storing pod")
            return false
        }

        theProps["postProvisionSnapshotName"] = Constants.PODREUSE_SNAPSHOTNAMES.POSTPROVISION.id
        theProps["postDeploySnapshotName"] = Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id
        if(isOrbitNode) {
            theProps["postProvisionSnapshotName"] = Constants.PODREUSE_SNAPSHOTNAMES.HOTSPARE.id
            theProps["postDeploySnapshotName"] = Constants.PODREUSE_SNAPSHOTNAMES.HOTSPARE.id
        }

        String jsonText = JsonOutput.prettyPrint(JsonOutput.toJson(theProps))
        if(StringUtils.isEmpty(jsonText)) {
            m_aasdk.Log.Error("We cannot store the pod with a blank json")
            return false
        }
        String pathForRMFile = m_aasdk.Config.joinPaths(System.getProperty("user.dir"), "postedToRM.json")
        m_aasdk.Log.Trace("JSON we are POSTing to RM is here: ${pathForRMFile}")
        File toWrite = new File(pathForRMFile)
        if(toWrite.exists()) {
            toWrite.delete()
        }
        toWrite.setText(jsonText)

        boolean overAllStatus = false
        String resourceManagerURL = m_aasdk.Config.getResourceManagerUrl()
        //String resourceManagerURL = "http://mriley-dev.beaqa.lab:9096/RM/v1.0"
        m_aasdk.Log.Debug("Resource manager URL is ${resourceManagerURL}")
        if(!resourceManagerURL.endsWith("/")) {
            resourceManagerURL += "/"
        }
        String storePodUrl = resourceManagerURL + "storepod"
        m_aasdk.Log.Info("storePodUrl is ${storePodUrl}")

        try {
            m_aasdk.Log.Trace("Calling ${storePodUrl}")
            AASDKHTTPBuilder client = new AASDKHTTPBuilder("${storePodUrl}")
            client.setHeaders(Accept: 'application/json', JobGuid: guid)
            client.post(contentType: TEXT, body: jsonText) {resp, reader ->
                m_aasdk.Log.Debug("askRmIfStorageIsAllowed returned HTTP status code ${resp.statusLine}")
                if(resp.getStatusLine().getStatusCode() == 200) {
                    overAllStatus = true
                }
            }
        } catch(Exception ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Warn("ConnectTimeoutException askRmIfStorageIsAllowed()")
            }
            m_aasdk.Log.Warn("Failed to call askRmIfStorageIsAllowed on ${storePodUrl}")
            m_aasdk.Log.Warn(ex)
            overAllStatus = false
        }

        m_aasdk.Log.Info("askRmIfStorageIsAllowed() ${overAllStatus}")
        return overAllStatus
    }

    //This calls the RM API to see if we can store the pod , We send the original json + Master guid to RM
    static boolean tellRmTheOutcomeOfOurStorageAttempt(boolean wasSuccess) {
        m_aasdk.Log.Info("tellRmTheOutcomeOfOurStorageAttempt()")

        boolean overAllStatus = false
        MutablePair<Integer, String> fromRM = callResourceManager(m_aasdk, "storedpod/${wasSuccess}", Method.PUT)
        m_aasdk.Log.Debug("tellRmTheOutcomeOfOurStorageAttempt returned HTTP status code ${fromRM.getLeft()}")
        if(200 == fromRM.getLeft()) {
            overAllStatus = true
        }

        m_aasdk.Log.Info("tellRmTheOutcomeOfOurStorageAttempt() ${overAllStatus}")
        return overAllStatus
    }

    // first job step in tearing down a pod
    static int jobReapPod(String outputFile) {
        int exitCode = 0
        AppLayer appLayer = new AppLayer(m_aasdk)

        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.MVISION_EPO_AWS) {
            //Clean up the AWS stack before cleaning up cda pods
            try {
                String environmentClass = "com.mcafee.mis.aasdk.app.environment.${m_aasdk.Config.getPodType()}"
                Environment environmentInstance = Class.forName(environmentClass).newInstance(m_aasdk,appLayer) as Environment
                m_aasdk.Log.Info("environment class name" + environmentInstance)
                if(!environmentInstance.Cleanup()) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, m_aasdk.Config.getMvisionPodName(), "Mvisionepo pod")
                }

                //query jqm here to check for a provisioning failure so we don't fail below due to not able to upload pwoershell script.
                String jqmFqdn = m_aasdk.getConfig().getJmsHost()
                String jobGuid = m_aasdk.getConfig().getJobGuid()
                if(!m_aasdk.Helper.checkIfProvFailure(jqmFqdn,jobGuid)){
                    ArrayList<Machine> controllers = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
                    controllers.each {
                        if(it.checkIfVMExistsEx() && it.checkMVisionAWSPodExists()) {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, "VPCs or orphans still exist, we cannot tear down controller!")
                        } else {
                            m_aasdk.Log.Info("all VPCs seems to have been deleted")
                        }
                    }
                } else{
                    m_aasdk.Log.Trace("jobReapPod() found there was a provisioning failure so no AWS resources were created")
                }
            } catch(Exception ex) {
                m_aasdk.Log.Info("Failed to delete Environment ${m_aasdk.Config.getPodType()} and ${ex}")
                m_aasdk.Log.Info(ex.message)
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, m_aasdk.Config.getMvisionPodName(), "Mvisionepo pod")
            }
        }

        if(m_aasdk.Config.isEdePod()) {
            HttpResponseDecorator httpResponse
            String podNum = m_aasdk.Config.getPodNumber()
            // Call free-deployment API with pod_number, get the list of deployment keys to get status of teardown
            Map payload = ["pod_number": podNum]
            String uri = m_aasdk.Config.getEdeEnvironmentUrl()

            try {
                new HttpBuilder(uri + "/api/free-deployment/?confirm=True").request(POST, JSON) {
                    headers."Content-Type" = JSON
                    body = JsonOutput.toJson(payload)
                    response.success = {resp, json ->
                        if(resp.statusLine && resp.statusLine.statusCode == 200) {
                            //Deployment is getting removed, get the deployment keys from the response and poll until status returns "deployment_removed"
                            m_aasdk.Log.Info("free-deployment API: Response status: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}, response: ${json}")
                            List<String> deploymentKeys = json.deployment_keys
                            Map<String, Boolean> deploymentRemovedStatus = new HashMap<>()
                            deploymentKeys.each {key ->
                                deploymentRemovedStatus.put(key, false)
                            }
                            // Wait upto 60 mins for the deployment to be removed
                            long startTime = System.currentTimeMillis()
                            long currentTime = startTime
                            long waitTime = 3600 * 1000//60 mins
                            boolean removedStatus = false
                            m_aasdk.Log.Info("Starting to remove EDE deployments: ${deploymentKeys}")
                            while(currentTime - startTime < waitTime && !removedStatus) {
                                deploymentKeys.each { deploymentKey ->
                                    //Check the deployment status of an EDE Deployment by passing in the deployment keys retrieved from the free-deployment API's response
                                    if(!deploymentRemovedStatus.get(deploymentKey)) {
                                        httpResponse = m_aasdk.Helper.getRestResponse(uri, "/api/get-status/", ["key": deploymentKey], null, "get")
                                        if(null == httpResponse) {
                                            m_aasdk.Log.Error("/api/get-status/ API call: Exception making the request")
                                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, podNum, "EDE pod")
                                        } else if(!httpResponse.isSuccess()) {
                                            m_aasdk.Log.Error("Failed http post to ${uri} at /api/get-status, got status=${httpResponse.getStatus()}, statusLine=${httpResponse.getStatusLine()}, data=${httpResponse.getData()}")
                                        } else {
                                            m_aasdk.Log.Trace("Successful http post to ${uri} at /api/get-status, statusLine=${httpResponse.getStatusLine()}, response= ${httpResponse.getData()}")
                                            if(httpResponse.getData() == "deployment_removed") {
                                                m_aasdk.Log.Info("Successfully removed the EDE deployment ${deploymentKey}")
                                                deploymentRemovedStatus.put(deploymentKey, true)
                                            } else {
                                                m_aasdk.Log.Trace("Sleeping for 30 more secs before checking if deployment ${deploymentKey} was removed.")
                                                Thread.sleep(30000)
                                            }
                                        }
                                    }
                                }
                                //Check if all the deployments were removed to set removedStatus to true
                                removedStatus = !deploymentRemovedStatus.containsValue(false)
                                currentTime = System.currentTimeMillis()
                            }
                            if(removedStatus) {
                                m_aasdk.Log.Info("Successfully removed all the EDE deployments ${deploymentKeys}")
                            } else {
                                m_aasdk.Log.Error("Failed to remove EDE deployments, key: ${deploymentKeys}, Proceeding with POD Teardown.")
                                // m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, m_aasdk.Config.getPodNumber(), "EDE pod")
                            }
                        } else {
                            m_aasdk.Log.Error("Unexpected response, status: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}")
                        }
                    }
                }
            } catch(HttpResponseException ex) {
                m_aasdk.Log.Error("Unexpected response error: ${ex.statusCode}, message: ${ex.message}")
                if(ex.statusCode == 404) {
                    m_aasdk.Log.Info("Deployment not found for pod ${podNum}. Proceed with teardown of resources in CDA.")
                }
            } catch(ConnectTimeoutException ex) {
                m_aasdk.Log.Warn("ConnectTimeoutException when calling free-deployment API")
                m_aasdk.Log.Debug(ex)
            }

            //Validate that the deployment was removed successfully
            httpResponse = m_aasdk.Helper.getRestResponse(uri, "/api/depkey/", ["pod_number": m_aasdk.Config.getPodNumber()], null, "get", "application/json", true)
            if(null == httpResponse) {
                m_aasdk.Log.Info("Expected response, did not find the deployment associated with pod ${m_aasdk.Config.getPodNumber()}")
            } else if(!httpResponse.isSuccess()) {
                m_aasdk.Log.Error("HTTP Post to ${uri} at /api/depkey returned status=${httpResponse.getStatus()}, statusLine=${httpResponse.getStatusLine()}, data=${httpResponse.getData()}")
            } else {
                m_aasdk.Log.Trace("Deployment was not removed. HTTP Post to ${uri} at /api/depkey returned statusLine=${httpResponse.getStatusLine()}, response= ${httpResponse.getData()}.")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, m_aasdk.Config.getPodNumber(), "EDE pod")
            }
        }

        try {
            m_aasdk.Log.Info("We would normally do a bunch of checks for POD storage here. But that's up to NPS_DESTROY now.")
            appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).each {
                m_aasdk.Log.Info("Executing callEnvironmentCleanup() on ${it.getName()}")
                exitCode = callEnvironmentCleanup(appLayer, it)
                m_aasdk.Log.Info("Execution of callEnvironmentCleanup() on ${it.getName()} has finished: ${exitCode}")
            }
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Exception calling callEnvironmentCleanup")
            m_aasdk.Log.Warn(ex.getMessage())
            exitCode = 1
        } finally {
            m_aasdk.Log.Debug("Writing outputFile: ${m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile)}")
            m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
            return exitCode
        }
    }

    private static int callEnvironmentCleanup(AppLayer appLayer, Machine ctrl) {
        int exitCode = 0
        String controllerFqdn = ctrl.getFqdn()
        try {
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA) {
                if(!freeAllMVisionPods()){
                    m_aasdk.Log.Error("we failed to free cda on cda mvision pods.")
                    return 1
                }
            }

            String apiCall = "http://${controllerFqdn}:${m_aasdk.Config.getAasdkPort()}/v1/PodDeployment/CleanupEnvironment"
            m_aasdk.Log.Info("Calling api: ${apiCall}")
            RestClient client = new RestClient(apiCall)

            client.setHeaders(Accept: 'application/json', guid: m_aasdk.Config.getMasterKey())
            client.post(contentType: TEXT) {resp, reader ->
                if(resp.statusLine.statusCode != 200) {
                    m_aasdk.Log.Warn("CleanupEnvironment has failed with return code ${resp.statusLine}")
                    if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.MVISION_EPO_AWS) {
                        exitCode = 1
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, "pod name<podname>", "Mvisionepo pod")
                    } else if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA) {
                        exitCode = 1
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, "failed to cleanup child pods on controller ${controllerFqdn}","CDA on CDA pod") //this fatal is not doing anything? Should we return 1 here?
                    }
                } else {
                    m_aasdk.Log.Info("successfully executed ${apiCall}")
                }
            }
        } catch(Exception ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Warn("ConnectTimeoutException PodCreation.jobReapPod()")
            }
            m_aasdk.Log.Warn("Failed to call CleanupEnvironment on ${controllerFqdn} and ${ex}")
            m_aasdk.Log.Warn(ex)
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA) {
                CDA_ON_CDA cda_on_cda = new CDA_ON_CDA(m_aasdk, appLayer)
                m_aasdk.Log.Warn("CDA_ON_CDA attempt to clean up the environment the hard way...")
                if(!cda_on_cda.Cleanup()) {
                    m_aasdk.Log.Error("CDA_ON_CDA failed to clean up the environment the hard way...")
                    exitCode = 1
                }
                m_aasdk.Log.Info("CDA_ON_CDA cleaning up the environment the hard way appears to have worked... :)")
            }
        }

        m_aasdk.Log.Trace("returning from callEnvironmentCleanup() with exit code ${Integer.toString(exitCode)}")
        return exitCode
    }

    private static boolean freeAllMVisionPods(){

        String jms = null
        int podCount = 0
        Boolean overallResult = true
        Machine dbMachine = null
        ArrayList<String> rows = null

        ArrayList<Machine> jmsMachs = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.INTEROPJMS)
        if(jmsMachs != null && jmsMachs.size() > 0) {
            jms = jmsMachs[0].fqdn
            m_aasdk.Log.Trace("freeAllMVisionPods() - jms fqdn is ${jms}")
        } else {
            m_aasdk.Log.Error("no machine with the role of interopjms was found, so assuming no AWS resources were created")
            return true
        }
        AppLayer appLayer = new AppLayer(m_aasdk, false)
        CDA_ON_CDA coc = new CDA_ON_CDA(m_aasdk, appLayer)
        ArrayList<Machine> dbMachines = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.DATABASE)
        if(dbMachines != null && dbMachines.size() > 0) {
            dbMachine = dbMachines[0]
            m_aasdk.Log.Trace("freeAllMVisionPods() - dbMachine fqdn is ${dbMachine.fqdn}")
        } else {
            m_aasdk.Log.Error("no machine with the role of database was found, so assuming no AWS resources were created")
            return true
        }

        //Exit now if JQM was never installed on a CDA on CDA pod, for ex in case of an ePortal deploy failure
        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA && !jmsMachs[0].checkIfServiceExists("JobQueueManager")) {
            m_aasdk.Log.Error("JQM was never installed on ${jms}, proceed with destroy")
            return true
        }

        //query jqm here to check for a provisioning failure so we don't fail below due to no AWS folder existing.
        String jqmFqdn = m_aasdk.getConfig().getJmsHost()
        String jobGuid = m_aasdk.getConfig().getJobGuid()
        if(m_aasdk.Helper.checkIfProvFailure(jqmFqdn,jobGuid)){
            m_aasdk.Log.Trace("freeAllMVisionPods() found there was a provisioning failure so no AWS resources were created")
            return true
        }

        String sqlQuery = """SET NOCOUNT ON;SELECT JobId, JobState, PodNumber FROM jms.JobQueue WHERE JobID in
                          (SELECT jmsID FROM CDALeases WHERE completed = 0 AND Solution_ID in ( select id from Solutions where podType = 'MVISION_EPO_AWS'))"""


        sqlQuery = sqlQuery.replace('\n', " ")
        String sqlCmdOutput = coc.runSqlCmd(dbMachine, sqlQuery, "CDA", true)
        if(sqlCmdOutput != null) {
            if(!sqlCmdOutput.isEmpty()) {
                rows = sqlCmdOutput.split('\n')
                podCount = rows.size()
            } else{
                m_aasdk.Log.Trace("there are no MVision pods to free")
                return true
            }
        } else{
            m_aasdk.Log.Error("the ${sqlQuery} has returned a null value, previous log comments should indicate what the problem may be with the query.  Assuming no AWS resources have been created")
            return true
        }

        m_aasdk.Log.Trace("freeAllMVisionPods() - Pod count to free is ${podCount}")
        rows.each {row ->
            if(!row.contains("rows affected") && !row.isEmpty()) {
                ArrayList<String> columns = row.split(',')
                if(columns != null && columns.size() == 3) {
                    String jobId = columns[0].toString().trim()
                    String jobState = columns[1].toString().trim()
                    String podNum = columns[2].toString().trim().toUpperCase()

                    if(jobState != "INPROGRESS") {
                        m_aasdk.Log.Trace("freeAllMVisionPods() - freeing pod ${podNum} with jobId ${jobId}")
                        if(!CDA.freeEportalLease(m_aasdk, jms, jobId)){
                            m_aasdk.Log.Error("freeAllMVisionPods() - failed to free lease for ${podNum}")
                            overallResult = false
                        }
                    } else{
                        m_aasdk.Log.Error("an mvision epo pod is still being built, so we do not want to wait for it so we'll fail")
                        overallResult = false
                    }
                }
            }
        }

        //if we have already failed, then no need to wait
        if(overallResult) {
            //wait for reaper to pick up jobs
            Thread.sleep(Constants.secondsToMilliseonds(120))
            //wait for jobs to complete
            if(!coc.waitForIdleWorkers()) {
                m_aasdk.Log.Error("jqm workers did not go idle in the allotted time.  AWS resources may still exist so we we'll fail")
                overallResult = false
            }
        }
        return overallResult
    }

    // entry point for tearing down the POD, this is called on a REAPER VM via prov.bat
    static int NPS_DESTROY(String outputFile) {
        m_aasdk.Log.Info("Entering NPS_DESTROY")
        boolean whatTellRm = false
        boolean tearItDown = true

        OSLayer osLayer = new OSLayer(m_aasdk, m_validateHostnameWithIp)

        int exitCode = 0
        ArrayList<Machine> targetMachines = osLayer.getMachines(true).findAll { it.getMachineInfo().VMWeight != 0 }

        try {
            m_aasdk.Log.Info("NPS_DESTROY: Checking if POD is eligible for storage")
            if(osLayer.isPodEligibleForStorage()) {
                m_aasdk.Log.Info("NPS_DESTROY: POD is eligible for storage")
                m_aasdk.Log.Info("NPS_DESTROY: Checking if all required snapshots exist")
                if(osLayer.doRequiredSnapshotsExist(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE)) {
                    m_aasdk.Log.Info("NPS_DESTROY: All required snapshots exist")
                    // Ask RM if we are allowed to store the POD
                    m_aasdk.Log.Info("NPS_DESTROY: Ask RM if we are allowed to store this")
                    if(askRmIfStorageIsAllowed(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE)) {
                        m_aasdk.Log.Info("NPS_DESTROY: RM said that storage is allowed!")
                        // RM said we're allowed.

                        String targetSnapshot = Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id
                        boolean powerOnAfterRevert = false
                        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
                            targetSnapshot = Constants.PODREUSE_SNAPSHOTNAMES.HOTSPARE.id
                            powerOnAfterRevert = true
                        }
                        m_aasdk.Log.Info("NPS_DESTROY: Reverting everything to snapshot ${targetSnapshot}")
                        boolean revertStatus = osLayer.revertToSnapshot(targetSnapshot, targetMachines, powerOnAfterRevert)
                        if(revertStatus) {
                            m_aasdk.Log.Info("NPS_DESTROY: The POD was successfully reverted to snapshot ${targetSnapshot}. Let us delete some snapshots.")
                            m_aasdk.Log.Info("NPS_DESTROY: Deleting children of snapshot ${targetSnapshot}")
                            boolean deleteStatus = osLayer.deleteSnapshotChildren(targetSnapshot, targetMachines)
                            if(deleteStatus) {
                                m_aasdk.Log.Info("NPS_DESTROY: Successfully deleted snapshot children of ${targetSnapshot}. Tell RM of our success.")
                                if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
                                    targetMachines.each {oneMach ->
                                        String newOrbitNodeName = Config.getOrbitNodeName(oneMach.machineInfo.masterVM)
                                        oneMach.renameVirtualMachine(newOrbitNodeName)
                                    }
                                }
                                whatTellRm = true
                            } else {
                                m_aasdk.Log.Error("NPS_DESTROY: Deleting children of snapshot ${targetSnapshot} failed. Burn it down.")
                            }
                        } else {
                            m_aasdk.Log.Error("NPS_DESTROY: Reverting everything to snapshot ${targetSnapshot} failed. Burn it down.")
                        }
                        boolean isRmHappy = tellRmTheOutcomeOfOurStorageAttempt(whatTellRm)
                        if(isRmHappy && whatTellRm) {
                            tearItDown = false
                        }
                        //tearItDown = (tellRmTheOutcomeOfOurStorageAttempt(whatTellRm) || whatTellRm)
                        if(!tearItDown) {
                            m_aasdk.Log.Info("NPS_DESTROY: We stored with RM and it was happy.")
                        } else {
                            m_aasdk.Log.Warn("NPS_DESTROY: We tried storing by RM freaked out. Burn it down.")
                        }
                    } else {
                        m_aasdk.Log.Warn("NPS_DESTROY: We are not allowed to store this POD because RM said so. Burn it down.")
                    }
                } else {
                    m_aasdk.Log.Warn("NPS_DESTROY: This POD is not eligible for storage since it is missing snapshots. Burn it down.")
                }
            } else {
                m_aasdk.Log.Warn("NPS_DESTROY: This POD is not eligible for storage as determined by NPS. Burn it down.")
            }
        } catch (Exception ex) {
            tearItDown = true
            m_aasdk.Log.Error("NPS_DESTROY: Exception was caught!")
            m_aasdk.Log.Trace(ex)
        }

        if(tearItDown) {
            m_aasdk.Log.Info("NPS_DESTROY: The POD should not be stored, was not allowed to be stored, or we failed to notify RM that it was stored. Burn it down.")
            exitCode = doActualTeardown()
            if(exitCode != 0 && Constants.POD_TYPE.MVISION_EPO_AWS == m_aasdk.Config.getPodType()) {
                m_aasdk.Log.Info("NPS_DESTROY: The POD was not destroyed properly and it is ${m_aasdk.Config.getPodType().id} type. Trying to power-on the CTRL machine.")
                osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).each {
                    it.powerOn()
                }
            }
        }

        if(exitCode == 0 && Config.isDirtyLabPod()) {
            m_aasdk.Log.Info("Checking RED VLANS for machines...")
            VCenterBase vcBase = new VCenterBase(m_aasdk, Config.getVCenterfqdn(), Config.getVCenterName(), Config.getVSphereUsername(), Config.getVSpherePassword())
            ConcurrentHashMap<Integer, Network> allNetworks = Config.getNetworksEx()
            for (Network network : allNetworks.values()) {
                //for all networks that are Zone:RED and Automation:False
                if (network.Zone.toUpperCase() == "RED" && !network.Automation) {
                    if(vcBase.getNumberOfMachinesOnNetwork(network.Name) != 0) {
                        throw new Exception("Red VLAN is not empty after NPS_DESTROY! VLAN:${network.Name}")
                    } else {
                        m_aasdk.Log.Info("Red VLAN is Empty after NPS_DESTROY:${network.Name}")
                    }
                }
            }
        }

        // If no errors so far, notify RM to release host i.e release resource
        if(exitCode == 0 && tearItDown) {
            m_aasdk.Log.Info("NPS_DESTROY: Calling ReleaseHost on RM")
            int rcFromRm = BuildDone.finishCallsToRm(m_aasdk, whatTellRm)
            m_aasdk.Log.Trace("rcFromRm = ${rcFromRm}")
            exitCode |= rcFromRm
        }

        //m_aasdk.Log.Debug("NPS_DESTROY() Writing outputFile: ${m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile)}")
        //m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
        //System.exit(exitCode)
        m_aasdk.Helper.writeMachineLevelActivitiesToDisk(m_aasdk, "DestroyPod.json")
        m_aasdk.Log.Info("Exiting NPS_DESTROY: ${exitCode}")
        return exitCode
    }

    static boolean resurrectPod(OSLayer osLayer, String targetSnapshot) {
        boolean toRet = false
        boolean ignoreBootOrderDuringPowerOn = false

        boolean deleteChildren = true  // When should this ever be false?  I'm thinking never.

        ArrayList<Machine> machinesForPowerOn = osLayer.getMachines(true).findAll { it.getMachineInfo().VMWeight != 0 }

        // If we're POSTPROVISION then we delete the AppServers and remove them from further considerations
        if(targetSnapshot.toLowerCase() == Constants.PODREUSE_SNAPSHOTNAMES.POSTPROVISION.id.toLowerCase()) {
            ignoreBootOrderDuringPowerOn = true
            m_aasdk.Log.Info("resurrectPod: We will delete AppServers now.")
            if(osLayer.deleteAppServers()) {
                m_aasdk.Log.Trace("resurrectPod: Original size of machinesForPowerOn: ${machinesForPowerOn.size()}")
                ArrayList<Machine> appServers = machinesForPowerOn.findAll { it.delayProvision() }
                osLayer.resetIpAddressesInJson(appServers)
                machinesForPowerOn.removeAll(appServers)
                m_aasdk.Log.Trace("resurrectPod: New size of machinesForPowerOn: ${machinesForPowerOn.size()}")
                m_aasdk.Log.Info("resurrectPod: Successfully deleted AppServers.")
            } else {
                m_aasdk.Log.Error("resurrectPod: Unable to delete AppServers. Bail out.")
                return false
            }
        }

        // TODO: NPS: Resurrect this POD
        // If we are POSTDEPLOY (or some other snapshot) then we are operating on all machines (AppServers included)
        m_aasdk.Log.Info("resurrectPod: Reverting to snapshot ${targetSnapshot}")
        if(osLayer.revertToSnapshot(targetSnapshot, machinesForPowerOn)) {
            m_aasdk.Log.Info("resurrectPod: Successfully reverted to snapshot ${targetSnapshot}")
            if(deleteChildren) {
                m_aasdk.Log.Info("resurrectPod: Deleting child snapshots from ${targetSnapshot} downward")
                if(osLayer.deleteSnapshotChildren(targetSnapshot, machinesForPowerOn)) {
                    m_aasdk.Log.Info("resurrectPod: Successfully deleted snapshot children")
                } else {
                    m_aasdk.Log.Info("resurrectPod: Unable to delete child snapshots. Bail out.")
                    return false
                }
            } else {
                m_aasdk.Log.Info("resurrectPod: No snapshots will be removed")
            }
        } else {
            m_aasdk.Log.Error("resurrectPod: We failed to revert")
            return false
        }

        // We will powerOn whatever we need to.
        m_aasdk.Log.Info("resurrectPod: powerOnVMs")
        if(osLayer.powerOnVMs(machinesForPowerOn, ignoreBootOrderDuringPowerOn)) {
            m_aasdk.Log.Info("resurrectPod: Machines successfully powered on.")
            osLayer.updatePropertiesFile(machinesForPowerOn)
            toRet = true
        } else {
            m_aasdk.Log.Error("resurrectPod: Unable to power on VMs. Bail out.")
            return false
        }

        // Update hosts file on the ePO machine for all the app servers
        ArrayList<Machine> appServers = machinesForPowerOn.findAll { it.delayProvision() }
        ArrayList<Machine> epoMachines = osLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
        epoMachines.each {epoMachine ->
            if(osLayer.writeToHostsFile(epoMachine, appServers)) {
                m_aasdk.Log.Info("writeToHostsFile() succeeded.")
            } else {
                m_aasdk.Log.Error("writeToHostsFile() failed.")
            }
        }

        return toRet
    }

    static boolean handlePodReuse(OSLayer osLayer) {
        boolean toRet = false
        m_aasdk.Log.Info("handlePodReuse")

        if(m_aasdk.Config.getPodReuseEnabled()) {
            m_aasdk.Log.Debug("PODReuse is enabled!")
            if(m_aasdk.Config.getPodRebuilt()) {
                m_aasdk.Log.Debug("POD was previously built so we need to resurrect it!")
                String targetSnapshot = m_aasdk.Config.getRevertToSnapshotName()
                if(!StringUtils.isEmpty(targetSnapshot)) {
                    m_aasdk.Log.Info("Resurrecting POD from snapshot ${targetSnapshot}")
                    toRet = resurrectPod(osLayer, targetSnapshot)
                } else {
                    m_aasdk.Log.Error("The PBJ had a null or blank revertToSnapshot field. That's bad!")
                    toRet = false
                }
            } else {
                m_aasdk.Log.Info("POD is brand new!")
                // Update the 'command' field of the work to dynamically add the NPS_SNAPSHOT steps
                try {
                    theWork = getWorkObjectFromJqm(m_aasdk.Config.getJqmFqdn(), m_aasdk.Config.getJobGuid())
                    if(null == theWork || theWork.isEmpty()) {
                        // TODO: NPS: We couldn't get the work. Die?
                        m_aasdk.Log.Error("Unable to ask JQM for work. That's bad.")
                    } else {
                        m_aasdk.Log.Debug("Updating command field in JQM to add work dynamically for NPS")
                        m_aasdk.Log.Trace(theWork.command)
                        ArrayList<HashMap> theSteps = m_aasdk.Helper.getJobStepsNps(theWork)
                        m_aasdk.Log.Trace("Original work steps:")
                        theSteps.each {
                            m_aasdk.Log.Trace(it)
                        }
                        int oldSize = theSteps.size()

                        if(theSteps.findIndexOf { x -> x["name"] == "NPS_SNAPSHOT_POSTPROV" } < 0) {
                            theSteps.add(theSteps.findIndexOf { x -> x["name"] == "BUILD_CTRL"} + 1, ["name": "NPS_SNAPSHOT_POSTPROV"])
                        }
                        if(theSteps.findIndexOf { x -> x["name"] == "NPS_SNAPSHOT_POSTDEPLOY" } < 0) {
                            theSteps.add(theSteps.findIndexOf { x -> x["name"] == "APP"}, ["name": "NPS_SNAPSHOT_POSTDEPLOY"])
                        }

                        if(oldSize < theSteps.size()) {
                            m_aasdk.Log.Trace("Adding steps dynamically to Job ${m_aasdk.Config.getJobGuid()}")
                            theSteps.each {
                                m_aasdk.Log.Trace(it)
                            }
                            String newCmd = new JsonBuilder(theSteps).toString()
                            m_aasdk.Log.Trace(newCmd)
                            // Update JobQueue with hi-level step related info
                            Map patchData = [
                                    "command": newCmd
                            ]
                            List patchPayload = m_aasdk.Helper.generateHttpPatchPaylod(patchData)
                            if (m_aasdk.Helper.updateJobQueue(m_aasdk.Config.getJqmFqdn(), m_aasdk.Config.getJobGuid(), [:], patchPayload)) {
                                m_aasdk.Log.Info("Successfully updated commands field for this job. Amazing!")
                                toRet = true
                            } else {
                                // TODO: NPS: Die?
                                m_aasdk.Log.Error("Unable to update commands field for this job. Aborting.")
                            }
                        } else {
                            m_aasdk.Log.Trace("Both NPS_SNAPSHOT steps already exist. Awesome!")
                            toRet = true
                        }
                    }
                } catch (Exception ex) {
                    m_aasdk.Log.Error("Exception in handlePodReuse ${ex.getMessage()}")
                    ex.printStackTrace()
                    // TODO: NPS: We couldn't get the work. Die?
                }
            }
        } else {
            m_aasdk.Log.Info("PODReuse is not enabled!")
            toRet = true
        }

        return toRet
    }

    // entry point for provisioning the entire set of Machines
    static int ORBIT_PROV() {
        int exitCode = 0
        m_aasdk.Log.Info("Entering ORBIT_PROV")
        m_aasdk.Log.Info("Provision Orbit build node")

        OSLayer osLayer = null

        try {
            m_aasdk.Log.StartTiming("ORBIT_PROV")

            osLayer = new OSLayer(m_aasdk, false)
            // Provision all VMs
            m_aasdk.Config.setArtifactDirectory(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), "Artifacts"))

            m_aasdk.Log.StartTiming("setupNraFiles")
            m_aasdk.Log.Info("ORBIT_PROV: Setting up NRA files...")
            if(!osLayer.setupNraFiles()) {
                m_aasdk.Log.Error("Unable to setupNraFiles()")
            }
            long nraDur = m_aasdk.Log.StopTiming("setupNraFiles")
            m_aasdk.Log.Info("ORBIT_PROV: setupNraFiles = ${Constants.millisecondsToSeconds(nraDur)}")

            boolean createHotSpareSnapshot = false
            boolean needFullProvision = true
            boolean isHotSpareCreate = m_aasdk.Config.isHotSpareCreate()
            boolean isHotSpareConsume = !StringUtils.isEmpty(m_aasdk.Config.getRevertToSnapshotName())
            m_aasdk.Log.Trace("ORBIT_PROV: isHotSpareCreate  = ${isHotSpareCreate}")
            m_aasdk.Log.Trace("ORBIT_PROV: isHotSpareConsume = ${isHotSpareConsume}")
            if(isHotSpareCreate || isHotSpareConsume) {
                osLayer.getMachines(true).each {oneMach ->
                    boolean expectNra = !(Constants.POD_TYPE.ORBIT_NODE == m_aasdk.Config.getPodType() && (Constants.OSTYPE.MAC == oneMach.getOSType() || Constants.OSTYPE.LINUX == oneMach.getOSType()))
                    m_aasdk.Log.Info("expectNra = ${expectNra}")
                    int vmExists = oneMach.checkIfVMExistsEx()
                    switch(vmExists) {
                        case -1:
                            m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.PROVISION, "${oneMach.getProvisionType().desc} connection cannot be made. Unable to determine if VM exists ${oneMach.getVmMorId(false)}", "")
                            exitCode |= 16
                            break
                        case 0:
                            m_aasdk.Log.Warn("ORBIT_PROV: After checking again the VM ${oneMach.getName()} does not exist. Consider this okay")
                            needFullProvision = true
                            createHotSpareSnapshot = true
                            break
                        case 1:
                            m_aasdk.Log.Trace("ORBIT_PROV: The VM with moRefId exists: ${oneMach.getVmMorId(false)}")
                            m_aasdk.Log.Trace("ORBIT_PROV: Attempting to rename it: ${oneMach.getVmMorId(false)}")
                            if(oneMach.renameVirtualMachine(oneMach.getName())) {
                                m_aasdk.Log.Trace("ORBIT_PROV: Rename was successful. We will now wait for NRA")
                                oneMach.setCustomAttribute("jobGuid", m_aasdk.Config.getJobGuid())
                                oneMach.setCustomAttribute("productName", m_aasdk.Config.getOrbitProductName())
                                // TODO: ORBIT: get warmSpare from Config
                                boolean isWarmSpare = false
                                if(isWarmSpare) {
                                    oneMach.powerOn()
                                }
                                oneMach.setIPAddress(null)
                                String ipAddress = oneMach.getIPAddress(true)
                                if(expectNra) {
                                    if(oneMach.waitForNra()) {
                                        m_aasdk.Log.Trace("ORBIT_PROV: NRA has arrived. We are done here!")
                                    } else {
                                        m_aasdk.Log.Error("ORBIT_PROV: NRA never appeared. That is bad.")
                                        exitCode |= 32
                                    }
                                } else {
                                    m_aasdk.Log.Warn("NRA is not expected here. Proceed without waiting for it.")
                                }
                            } else {
                                m_aasdk.Log.Error("ORBIT_PROV: Unable to rename nodes")
                                exitCode |= 16
                            }
                            needFullProvision = false
                            break
                    }
                }
            }

            if(needFullProvision) {
                osLayer.getMachines(true).each {oneMach ->
                    oneMach.setIPAddress(null)
                }
                // This is a real POD.  So clone the VM accordingly.
                if(osLayer.provisionEntirePod()) {
                    m_aasdk.Log.Trace("ORBIT_PROV: provisionEntirePod succeeded.")
                    if(createHotSpareSnapshot) {
                        m_aasdk.Log.Trace("ORBIT_PROV: Creating HotSpare snapshot")
                        boolean powerOffStatus = osLayer.powerOffVMs(osLayer.getMachines(true), true, true)
                        if(powerOffStatus) {
                            ArrayList<String> errors = osLayer.createSnapshotEx(Constants.PODREUSE_SNAPSHOTNAMES.HOTSPARE.id, osLayer.getMachines(true))
                            if(errors.size() == 0) {
                                // PowerOne VMs so we're ready to go
                                m_aasdk.Log.Trace("ORBIT_PROV: HotSpare snapshot creation succeeded. PowerOn Vms")
                                osLayer.getMachines(true).each {oneMach ->
                                    boolean expectNra = !(Constants.POD_TYPE.ORBIT_NODE == m_aasdk.Config.getPodType() && (Constants.OSTYPE.MAC == oneMach.getOSType() || Constants.OSTYPE.LINUX == oneMach.getOSType()))
                                    m_aasdk.Log.Info("expectNra = ${expectNra}")
                                    if(oneMach.powerOn()) {
                                        m_aasdk.Log.Trace("ORBIT_PROV: powerOn succeeded. We will call freeLease now")
                                        if(expectNra) {
                                            if(oneMach.waitForNra()) {
                                                m_aasdk.Log.Trace("ORBIT_PROV: waitForNra succeeded. We will call freeLease now")
                                                callFreeLeaseInEportal = true
                                            } else {
                                                m_aasdk.Log.Error("ORBIT_PROV: Unable to waitForNra after HotSpare snapshot creation")
                                                exitCode |= 16
                                            }
                                        } else {
                                            m_aasdk.Log.Warn("NRA is not expected here. We will call freeLease now")
                                            callFreeLeaseInEportal = true
                                        }
                                    } else {
                                        m_aasdk.Log.Error("ORBIT_PROV: Unable to powerOn or waitForNra after HotSpare snapshot creation")
                                        exitCode |= 8
                                    }
                                }
                            } else {
                                m_aasdk.Log.Error("ORBIT_PROV: Unable to create HotSpare snapshot")
                                errors.each {
                                    m_aasdk.Log.Warn(it)
                                }
                                exitCode |= 4
                            }
                        } else {
                            m_aasdk.Log.Error("ORBIT_PROV: Unable to powerOff VM before HotSpare snapshot")
                            exitCode |= 4
                        }
                    } else {
                        m_aasdk.Log.Trace("ORBIT_PROV: Normal provision. We're done.")
                    }
                } else {
                    m_aasdk.Log.Error("ORBIT_PROV: Failure in provisionEntirePod()")
                    exitCode |= 2
                }
            } else {
                m_aasdk.Log.Info("ORBIT_PROV: We skipped the full provision. Hopefully we resurrected the POD")
            }
            m_aasdk.Log.Success("ORBIT_PROV: Nodes Provisioned Successfully")
            // Add public key to authorized keys if it were passed
            if(null != Config.getUserParamItem("PUBLIC_KEY")) {
                String publicKey = Config.getUserParamItem("PUBLIC_KEY").toString()
                osLayer.getMachines(true).each {oneMach ->
                    if(oneMach.OSType == Constants.OSTYPE.LINUX || oneMach.OSType == Constants.OSTYPE.MAC) {
                        String username = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ORBITNODE).username
                        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ORBITNODE).password
                        String destFile = Helper.joinPathsEx(oneMach.OSType, oneMach.getUserDirForClients(username), ".ssh", "authorized_keys")
                        String cmd = "echo ${publicKey} >> ${destFile}"
                        SshJ ssh = new SshJ(oneMach.getIPAddress(), username, password, m_aasdk, 22, 60000)
                        ssh.overwriteExisting = true
                        m_aasdk.Log.Info("Executing cmd to append public key to authorized keys: ${cmd} on ${oneMach}")
                        AResult cmdOutcome = ssh.execute(cmd)
                        if(cmdOutcome.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                            m_aasdk.Log.Debug("Added public key provided to authorized keys on ${oneMach.getName()}. Result: ${cmdOutcome}")
                        } else {
                            m_aasdk.Log.Error("Failed to add public key provided to authorized keys on ${oneMach.getName()}. Result: ${cmdOutcome}")
                        }
                    }
                }
            }
        } catch(Exception ex) {
            exitCode |= 64
            if (ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Warn("ORBIT_PROV: ConnectTimeoutException ProvJob.ORBIT_NODE()")
            }
            if(null == m_aasdk.Log.lastFatal) {
                m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.PROVISION, "Unknown Failure while provisioning the Orbit node")
            }
            m_aasdk.Log.Error("ORBIT_PROV: Failed to provision the Orbit node")
            StringWriter sw = new StringWriter()
            ex.printStackTrace(new PrintWriter(sw))
            m_aasdk.Log.Error(sw)
        } finally {
            if(null != osLayer) {
                m_aasdk.Log.Info("ORBIT_PROV: Calling updatePropertiesFile()")
                osLayer.updatePropertiesFile()
            }
        }

        if(0 == exitCode) {
            m_aasdk.Log.Info("ORBIT_PROV: Successfully provisioned the Orbit node")
        } else {
            m_aasdk.Log.Error("ORBIT_PROV: We failed to provision the Orbit node: ${exitCode}")
        }

        if(!postUpdatedPbjToJqm()) {
            m_aasdk.Log.Warn("ORBIT_PROV: Unable to post updated PBJ to JQM")
        }

        long duration = m_aasdk.Log.StopTiming("ORBIT_PROV")
        m_aasdk.Log.Info("ORBIT_PROV: ${Constants.millisecondsToSeconds(duration)} seconds with exit code ${exitCode}")

        m_aasdk.Log.Info("ORBIT_PROV: Exiting with return code ${exitCode}")
        return exitCode
    }

    static boolean postUpdatedPbjToJqm() {
        boolean toRet = true
        Map payload = [:]
        Map pbj = m_aasdk.Config.getRawConfig()
        // NPS: We need to POST the JSON back to JQM to have updated IP adddresses.
        String pbjAsString = new JsonBuilder(pbj).toPrettyString()
        payload.put("resolvedPodBuildJSON", pbjAsString)

        // Update the jobQueue. Update JobEnded if we have nothing left to do
        List patchPayload = m_aasdk.Helper.generateHttpPatchPaylod(payload)

        String payloadFilePath = m_aasdk.Helper.joinPaths(m_aasdk.Config.getProjectRoot(), "updatePBJ.patch")
        m_aasdk.Log.Trace("patchPayloadForPBJUpdate will be written to= ${payloadFilePath}")
        File payloadFile = new File(payloadFilePath)
        if(payloadFile.exists()) {
            payloadFile.delete()
        }
        payloadFile.setText(patchPayload.toString())

        if(!m_aasdk.Config.isDev()) {
            toRet &= m_aasdk.Helper.updateJobQueue(m_aasdk.Config.getJqmFqdn(), m_aasdk.Config.getJobGuid(), ["jobEnded": payload.get("progress", 0) >= 100], patchPayload)
        }
        return toRet
    }

    static int RED_MOVE() {
        m_aasdk.Log.Info("Entering RED_MOVE")
        OSLayer osLayer = new OSLayer(m_aasdk, m_validateHostnameWithIp)
        ArrayList<Machine> machinesToMigrate = osLayer.getMachines(true)

        // If this pod includes the APPCREATE machine, delete it and remove the machine from the PBJ
        ArrayList<Machine> theseGotToGo = osLayer.getMachinesByRole(Constants.ROLE_TYPE.APPCREATOR)
        if(theseGotToGo.isEmpty()) {
            m_aasdk.Log.Info("No appcreate machines to delete, continue with migration to Red.")
        }
        else {
            boolean result = osLayer.deleteMachines(theseGotToGo)
            if(result) {
                m_aasdk.Log.Info("${theseGotToGo} machines were deleted successfully.")
            } else {
                m_aasdk.Log.Info("${theseGotToGo} machines could not be deleted. Oh well.")
            }
        }

        HashMap redVcenterInfo = Config.getRedZoneInfo()
        String redVCenterHost = null
        String redVCenterDatacenter = null
        String redPrivateVLAN = null
        HashMap<Integer, String> redClusters = new HashMap<Integer, String>()
        HashMap<Integer, String> redDatastores = new HashMap<Integer, String>()
        HashMap<Integer, Network> redNetworks = new HashMap<Integer, Network>()
        HashMap<String, Object> redMachines = new HashMap<String, Object>()
        if(redVcenterInfo.containsKey("VCenterInfo")) {
            if(redVcenterInfo.VCenterInfo.containsKey("VCenterHostname")){
                redVCenterHost = redVcenterInfo.VCenterInfo.VCenterHostname
            } else {
                throw new Exception("Could not find Red VCenter Host in PBJ")
            }
            if(redVcenterInfo.VCenterInfo.containsKey("VCenterName")){
                redVCenterDatacenter = redVcenterInfo.VCenterInfo.VCenterName
            } else {
                throw new Exception("Could not find Red VCenter Datacenter in PBJ")
            }
        } else {
            throw new Exception("Could not find Red VCenter info in PBJ")
        }
        if(redVcenterInfo.containsKey('clusters')) {
            redVcenterInfo.clusters.each{redClusters.put(it.Id, it.Name)}
        } else {
            throw new Exception("Could not find any red VCenter clusters in PBJ")
        }
        if(redVcenterInfo.containsKey('datastores')) {
            redVcenterInfo.datastores.each{redDatastores.put(it.Id, it.Name)}
        } else {
            throw new Exception("Could not find any red VCenter datastores in PBJ")
        }
        if(redVcenterInfo.containsKey('networks')) {
            redVcenterInfo.networks.each {
                Network redNetwork = new Network(it)
                redNetworks.put(redNetwork.Id, redNetwork)

                if(!redNetwork.Automation){
                    redPrivateVLAN = it.Name
                }
            }
            String infraVlanName = Config.getInfraVlanName()
            if(infraVlanName == null) {
                throw new Exception("Could not find the Red VCenter Infrastructure Network in PBJ")
            }
        } else {
            throw new Exception("Could not find any red VCenter networks in PBJ")
        }
        if(redVcenterInfo.containsKey('machines')) {
            redVcenterInfo.machines.each{
                String nachineName = (String)it.name
                redMachines.put(nachineName.toUpperCase(), it)
            }
        } else {
            throw new Exception("Could not find any red VCenter datastores in PBJ")
        }
        String redUsername = Config.getVSphereUsername()
        String redPassword = Config.getVSpherePassword()
        VCenterBase destVC = new VCenterBase(m_aasdk, redVCenterHost, redVCenterDatacenter, redUsername, redPassword)

        //If this is a re-run RED_MOVE, some machines might be in the destination VLAN already, so skip the check
        boolean skipVLANCheck = machinesToMigrate.stream().anyMatch {m -> m.getMachineInfo().vCenterId == redVcenterInfo.VCenterInfo.Id }
        //Make sure the private VLAN is cleared out before migrating machines there
        if(!skipVLANCheck && destVC.getNumberOfMachinesOnNetwork(redPrivateVLAN) != 0) {
            throw new Exception("Red VLAN is not empty! Not migrating until this is cleaned out! VLAN:${redPrivateVLAN}")
        } else {
            //filter out machines that are already in RED vCenter
            machinesToMigrate.removeIf { m -> m.getMachineInfo().vCenterId == redVcenterInfo.VCenterInfo.Id }
            if(machinesToMigrate.size() < 1) {
                m_aasdk.Log.Info("RED_MOVE: No Machines were found to migrate in PBJ")
                return 0
            }
        }

        //We have verified all the info we need, begin moving machines now
        Config.addToVCenters(redVcenterInfo.VCenterInfo)
        Config.AddPropertyToPBJ("inDirtyLab", true)
        String overallTimingName = "RED_MOVE Total Time"
        m_aasdk.Log.StartTiming(overallTimingName)
        HashMap<Machine, Long> machineMigrationTimes = new HashMap<Machine, Long>()
        ArrayList<Machine> failedMachines = new ArrayList<Machine>()
        int overallResult = 0
        try {
            ArrayList<Thread> myThreads = new ArrayList<Thread>()
            machinesToMigrate.each {mach ->
                Thread oneThread = Thread.start(mach.getName(), {
                    m_aasdk.Log.Info("RED_MOVE: Starting thread for ${mach.getName()}")
                    String timingName = "RED_MOVE: Migrate ${mach.getName()}"
                    m_aasdk.Log.StartTiming(timingName)
                    boolean machineResult = true
                    try {
                        Object machineMap = redMachines[mach.name.toUpperCase()]
                        if(machineMap == null) {
                            throw new Exception("Unable to find migration information for machine: ${mach.getName()}")
                        }
                        String destClusterName = redClusters[machineMap.clusterId]
                        if(destClusterName == null) {
                            throw new Exception("Unable to find a destination cluster for machine: ${mach.getName()}")
                        }
                        String destDatastoreName = redDatastores[machineMap.datastoreId]
                        if(destDatastoreName == null) {
                            throw new Exception("Unable to find a destination datastore for machine: ${mach.getName()}")
                        }

                        if(!mach.removeAllSnapshots()){
                            m_aasdk.Log.Error("Failed delete snapshots on ${mach.getName()}")
                        }

                        if(mach.getRole() == Constants.ROLE_TYPE.CONTROLLER){
                            mach.powerOn(false)
                            CDA cda = new CDA (m_aasdk)
                            String redZoneProxyLoc
                            String cdaDefaultName = "redZoneProxyRedLoc"
                            redZoneProxyLoc = cda.downloadCDADefault(cdaDefaultName, false)
                            if (redZoneProxyLoc == null){
                                throw new Exception("Could not find CDADefaul \"${cdaDefaultName}\"")
                            }
                            URL redZoneProxyUrl = new URL(redZoneProxyLoc)
                            String proxyServer =  redZoneProxyUrl.getHost()
                            int proxyPort = redZoneProxyUrl.getPort()

                            Credential ePortalTokens = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALTOKEN)
                            String proxyUser = "${ePortalTokens.domain}\\\\${ePortalTokens.username}"
                            String portalToken = ePortalTokens.password

                            String proxyFileLoc = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAutomationDir(), "AASDK", "InfraProxySpec.json")
                            String proxyFileContents = "{ \"proxy\": \"${proxyServer}\", \"proxyPort\": ${proxyPort}, \"proxyProtocol\": \"http\", \"portalUser\": \"${proxyUser}\", \"portalToken\": \"${portalToken}\" }"
                            AResult nraRes = mach.getNra().execute("echo ${proxyFileContents} > ${proxyFileLoc}", 10, true)
                            m_aasdk.Log.Debug("Result from writing to the proxyspec file is ${nraRes}")
                            if(nraRes.exitCode != 0) {
                                throw new Exception("Failed to set proxy file on Controller")
                            }

                            if(!mach.removeDiskFromVM("Hard disk 2")){
                                m_aasdk.Log.Error("Failed to remove E drive on ${mach.getName()}")
                            }

                            //remove controller from domain
//                        if(mach.getRole() == Constants.ROLE_TYPE.CONTROLLER){
//                            String machineName = mach.getName()
//                            mach.getNra().execute("powershell -ExecutionPolicy Unrestricted -File C:\\Automation\\CDA-RemoveComputer.ps1 -domainName cda.bea.lab -computerName ${mach.getName()}", 60, true)
//                            mach.reboot()
//                        }
                        } else if(mach.getRole() == Constants.ROLE_TYPE.APPCREATOR){
                            m_aasdk.Log.Warn("RED_MOVE: Found the ${mach.getName()} machine! Skipping it.")
                            return
                        }

                        m_aasdk.Log.Info("RED_MOVE: Migrating machine from { VCenter:${Config.getVCenterName(mach.machineInfo.vCenterId)}  Host:${Config.getClusterName(mach.machineInfo.clusterId)} Datastore:${Config.getDatastoreName(mach.machineInfo.datastoreId)} } -> { VCenter:${redVCenterDatacenter} Host:${destClusterName} Datastore:${destDatastoreName}")

                        Provision prov = mach.getProvision()
                        if(prov instanceof VSphere) {
                            if(!mach.uploadSDeleteBinary()) {
                                throw new Exception("Failed to upload sdelete executable to ${mach.getName()}.")
                            }
                            m_aasdk.Log.Debug("Finished copying over the sdelete binary to ${mach.getName()} before migration. Sleeping 1 minute to let NRA catch up...")
                            Thread.sleep(60000)

                            //Commenting this out until we know it actually speeds up migration times for windows
//                            timingName = "RED_MOVE: freeZeroSpace on ${mach.getName()}"
//                            m_aasdk.Log.StartTiming(timingName)
//                            boolean res = mach.freeZeroSpace()
//                            if(res) {
//                                m_aasdk.Log.Error("Zeroing free space on machine ${mach.getName()} succeeded")
//                            } else {
//                                m_aasdk.Log.Error("Failed to zero free space on ${mach.getName()}")
//                            }
//                            long taskDur = m_aasdk.Log.StopTiming(timingName)
//                            int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, timingName)
//                            if(activityId > 0) {
//                                m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, taskDur, machineResult)
//                            }

                            boolean migrationRes = prov.migrateMachine(destVC, redVCenterDatacenter, destClusterName, destDatastoreName, redPrivateVLAN)
                            prov = mach.getProvision() as VSphere //We need to do this to keep prov and mach.prov synced after long migration times
                            if(migrationRes) {
                                prov.changeVCenter(destVC)
                                int maxRetries = 10 //This needs to be an even number
                                int retries = maxRetries
                                String newIp = null
                                while(retries > 0) {
                                    if(!prov.powerOn(true, true)) {
                                        m_aasdk.Log.Error("Machine didn't come up after migration: ${mach.getName()}... hard restarting...")
                                        machineResult = false
                                        if(!prov.resetHard()) {
                                            m_aasdk.Log.Error("Failed to power on machine after migration: ${mach.getName()}. Machine is in an unreachable state.")
                                        }
                                    } else {
                                        m_aasdk.Log.Debug("VM ${mach.getName()} successfully migrated, powered on and has VMTools running. Query for its new IP. ")
                                        newIp = mach.getIPAddress(true)
                                        if(newIp != null) {
                                            m_aasdk.Log.Info("VM successfully migrated: ${mach.getName()}. New Ip: ${newIp}")
                                            machineResult = true
                                            retries = -1 //Get out of while
                                        } else {
                                            machineResult = false
                                            if(retries == maxRetries/2) {
                                                mach.powerOff() // Sometimes VMTools doesn't pick up that there is a valid ip address. So reboot machine.
                                            }
                                        }
                                    }
                                    if(!machineResult) {
                                        m_aasdk.Log.Debug("Sleeping for 2 mins and retrying ${retries} more times.")
                                        Thread.sleep(120000)
                                    }
                                    retries--
                                }
                                if(newIp == null) {
                                    m_aasdk.Log.Error("VM successfully migrated, but we couldn't get an ip address: ${mach.getName()}.")
                                    machineResult = false
                                }
                            } else {
                                failedMachines.add(mach)
                                machineResult = false
                            }
                        } else {
                            throw new Exception("Cannot migrate non-VSphere machine to Dirty Lab.")
                        }
                    } catch(Exception ex) {
                        m_aasdk.Log.Error("RED_MOVE: Encountered exception when migrating machine: ${mach.getName()}, Exception: ${ex.message}")
                        failedMachines.add(mach)
                        machineResult = false
                    } finally {
                        long taskDur = m_aasdk.Log.StopTiming(timingName)
                        machineMigrationTimes.computeIfAbsent(mach, { return new Long(taskDur)})
                        m_aasdk.Log.Info("RED_MOVE: ${mach.getName()} total thread runtime = ${Constants.millisecondsToMinutes(taskDur)} minutes.")

                        int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, timingName)
                        if(activityId > 0) {
                            m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, taskDur, machineResult)
                        }

                        if(!machineResult) {
                            overallResult = -1
                        }
                        m_aasdk.Log.syncLog()
                    }
                })
                myThreads.add(oneThread)
            }

            myThreads.each {
                it.join()
            }

            machinesToMigrate.each {mach ->
                if(machineMigrationTimes.containsKey(mach)){
                    m_aasdk.Log.Info("RED_MOVE: ${mach.getName()} total thread runtime = ${Constants.millisecondsToMinutes(machineMigrationTimes[mach])} minutes.")
                }
            }
            if(overallResult == 0) {
                m_aasdk.Log.Info("RED_MOVE: was successful")
                //Release resources held in Purple from RM
                CDA cda = new CDA(m_aasdk)
                if(cda.ReleasePurpleResourceFromRM(Config.getJobGuid(), Config.resourceManagerUrl)) {
                    m_aasdk.Log.Debug("Released moved resources for ${Config.getJobGuid()} from purple")
                } else {
                    m_aasdk.Log.Error("Failed to release moved resources for ${Config.getJobGuid()} from purple")
                }
            } else {
                failedMachines.each {mach ->
                    m_aasdk.Log.Error("RED_MOVE: Migration failed for machine: ${mach.getName()}.")
                }
            }
        } catch (Exception ex){
            overallResult = -1
            m_aasdk.Log.Error("RED_MOVE: Encountered Exception: ${ex.message}")
        } finally {
            long totalDur = m_aasdk.Log.StopTiming(overallTimingName)
            m_aasdk.Log.Info("RED_MOVE: total runtime = ${Constants.millisecondsToMinutes(totalDur)} minutes.")
            OSLayer.updatePropertiesFile(machinesToMigrate)
            if(!postUpdatedPbjToJqm()) {
                m_aasdk.Log.Warn("Unable to post updated PBJ to JQM")
            }
        }

        return overallResult
    }

    static int RED_CONF() {
        String overallTimingName = "RED_CONF Total Time"
        m_aasdk.Log.StartTiming(overallTimingName)
        int returnResult = 0
        try {
            m_aasdk.Log.Info("Entering RED_CONF")
            OSLayer osLayer = new OSLayer(m_aasdk, m_validateHostnameWithIp)

            ArrayList<Machine> allControllers = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
            if(allControllers.size() <= 0){
                throw new Exception("Controller not found!")
            }
            Machine redCtrl = allControllers[0]
            CDA cda = new CDA(m_aasdk)
            String reconfigureTimingName = "RED_CONF: Reconfigure Pod"
            m_aasdk.Log.StartTiming(reconfigureTimingName)
            if(!cda.callDigestDirtyLabPBJ(redCtrl)){
                m_aasdk.Log.Error("RED_CONF: call DigestDirtyLabPBJ failed")
                returnResult = -1
            }

            if(!cda.callReconfigurePodForDirtyLab(redCtrl)){
                m_aasdk.Log.Error("RED_CONF: call ReconfigurePodForDirtyLab failed")
                returnResult = -1
            }

            long taskDur = m_aasdk.Log.StopTiming(reconfigureTimingName)
            int activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, reconfigureTimingName)
            if(activityId > 0) {
                m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, taskDur, returnResult == 0)
            }

            //Delete NRA from all machines now
            if(returnResult == 0) {
                ArrayList<Machine> machinesToConfigure = osLayer.getMachines(false)
                ArrayList<Machine> failedMachines = new ArrayList<Machine>()
                ArrayList<Thread> myThreads = new ArrayList<Thread>()
                machinesToConfigure.each {machine ->
                    Thread oneThread = Thread.start(machine.getName(), {
                        String timingName = "RED_CONF: Delete CDA files and zero free space on ${machine.getName()}"
                        boolean machineResult = true
                        try {
                            m_aasdk.Log.StartTiming(timingName)
                            if(machine.zeroFreeSpace(false)) {
                                m_aasdk.Log.Info("RED_CONF: zeroFreeSpace succeeded for machine: ${machine.getName()}")
                            } else {
                                m_aasdk.Log.Error("RED_CONF: zeroFreeSpace failed for machine: ${machine.getName()}")
                                machineResult = false
                            }
                        } catch (Exception ex){
                            m_aasdk.Log.Error("RED_CONF: Encountered Exception when configuring machine: ${machine.getName()}. Ex: ${ex.message}")
                            machineResult = false
                        } finally {
                            taskDur = m_aasdk.Log.StopTiming(timingName)
                            activityId = m_aasdk.Helper.addJobQueueActivityEasy(m_aasdk, "RED_CONF: ${machine.getName()}")
                            if(activityId > 0) {
                                m_aasdk.Helper.updateJobQueueActivityEasy(m_aasdk, activityId, taskDur, machineResult)
                            }

                            if(!machineResult) {
                                returnResult = -1
                            }
                            m_aasdk.Log.syncLog()
                        }
                    })
                    myThreads.add(oneThread)
                }
                myThreads.each {
                    it.join()
                }

                //Delete Controller
                if(returnResult == 0) {
                    boolean result = osLayer.deleteMachines(allControllers)
                    if(result) {
                        m_aasdk.Log.Info("RED_CONF: redCtrl was deleted successfully.")
                    } else {
                        m_aasdk.Log.Error("RED_CONF: redCtrl could not be deleted.")
                        returnResult = -1
                    }
                } else {
                    failedMachines.each {mach ->
                        m_aasdk.Log.Error("RED_CONF: Configuration failed for machine: ${mach.getName()}.")
                    }
                }
            }
        } catch (Exception ex){
            m_aasdk.Log.Error("RED_CONF: Encountered Exception: ${ex.message}")
        } finally {
            long totalDur = m_aasdk.Log.StopTiming(overallTimingName)
            m_aasdk.Log.Info("RED_CONF: total runtime = ${Constants.millisecondsToMinutes(totalDur)} minutes.")
            OSLayer.updatePropertiesFile()
            if(!postUpdatedPbjToJqm()) {
                m_aasdk.Log.Warn("Unable to post updated PBJ to JQM")
            }
        }

        return returnResult
    }

    // entry point for provisioning the entire set of Machines
    static int NPS_PROV(String outputFile) {
        m_aasdk.Log.Info("Entering NPS_PROV")
        m_aasdk.Log.Info("Provision POD Machines")
        int exitCode = 0
        boolean allMachinesStatus = true

        OSLayer osLayer = new OSLayer(m_aasdk, m_validateHostnameWithIp)
        m_validateHostnameWithIp = false

        if(!handlePodReuse(osLayer)) {
            m_aasdk.Log.Error("Something went wrong in handlePodReuse()!")
            m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.PROVISION, "Something went wrong in handlePodReuse()!")
            exitCode = 1
            //m_aasdk.Log.Debug("NPS_PROV() Writing outputFile: ${m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile)}")
            //m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
            return exitCode
        }

        // Provision all VMs
        osLayer.resetIpAddressesInJson(osLayer.getMachines(true))
        m_aasdk.Config.setArtifactDirectory(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), "Artifacts"))
        Thread provisionThread = null

        m_aasdk.Log.StartTiming("AllMachines")

        try {
            m_aasdk.Log.StartTiming("setupNraFiles")
            m_aasdk.Log.Info("Setting up NRA files...")
            if(!osLayer.setupNraFiles()) {
                m_aasdk.Log.Error("Unable to setupNraFiles()")
            }
            long nraDur = m_aasdk.Log.StopTiming("setupNraFiles")
            m_aasdk.Log.Info("setupNraFiles = ${Constants.millisecondsToSeconds(nraDur)}")

            //if pod already exists
            if(m_aasdk.Config.getPodRebuilt()) {
                m_aasdk.Log.Info("POD was rebuilt, but we already handled that.")
                /*
                m_aasdk.Log.Info("Pod is already built, powering on the controller")
                ArrayList<Machine> controllers = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
                osLayer.revertToSnapshot(Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id, controllers)

                controllers.each { oneCtrl ->
                    allMachinesStatus &= oneCtrl.waitForNra()
                    if (!allMachinesStatus) {
                        m_aasdk.Log.Error("NRA not running for ${oneCtrl.getName()}")
                    }
                }
                 */
            } else {
                if(!removeAllVmsFromDc()) {
                    m_aasdk.Log.Warn("Unable to remove all VMs from the DC")
                }
                provisionThread = Thread.start("ProvMach", {
                    try {
                        allMachinesStatus &= osLayer.provisionEntirePod()
                    } catch(Exception ex) {
                        m_aasdk.Log.Error("ProvisionMachines: ${ex}")
                        allMachinesStatus = false
                    } finally {
                        m_aasdk.Log.Info("allMachinesStatus = ${allMachinesStatus}")
                        m_aasdk.Log.syncLog()
                    }
                })
                m_aasdk.Log.Info("Starting ${provisionThread.getName()} thread.")
            }
            if(null != provisionThread && provisionThread.isAlive()) {
                provisionThread.join()
            }

            if(null != provisionThread) {
                m_aasdk.Log.Info("Waiting for ${provisionThread.getName()} thread to finish.")
                provisionThread.join()
                m_aasdk.Log.Info("Thread ${provisionThread.getName()} is done.")
                m_aasdk.Log.Info("allMachinesStatus = ${allMachinesStatus}")
                if(!allMachinesStatus) {
                    exitCode |= 2
                    //m_aasdk.Log.Debug("NPS_PROV() Writing outputFile: ${m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile)}")
                    //m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
                    return exitCode
                }
            }

            if (allMachinesStatus) {
                ArrayList<Machine> controllers = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
                controllers.each { oneCtrl ->
                    String ctrlIpAddress = oneCtrl.getIPAddress()
                    String controllerFqdn = oneCtrl.getFqdn()

                    if(SystemUtils.IS_OS_WINDOWS) {
                        //run tracert for debugging purposes only
                        String traceRtCmd = "tracert -d -h 15 -w 2000 -4 ${ctrlIpAddress}"
                        m_aasdk.Log.Info("running command:  ${traceRtCmd}")
                        Process traceProcess = traceRtCmd.execute()
                        String output = traceProcess.in.text
                        traceProcess.waitFor()
                        if(traceProcess.exitValue() != 0) {
                            m_aasdk.Log.Debug("tracert failed to execute, command:  ${traceRtCmd}")
                        } else {
                            m_aasdk.Log.Debug("${traceRtCmd} output:  ${output}")
                        }
                    }

                    if(m_aasdk.Config.getPodType() != Constants.POD_TYPE.ORBIT_NODE) {
                        //run nslookup to verify we can resolve controller fqdn
                        String nsLookupCmd = "nslookup ${controllerFqdn}. cda.bea.lab."
                        m_aasdk.Log.Info("running command:  ${nsLookupCmd}")
                        Process nsLookupProcess = nsLookupCmd.execute()
                        String output = nsLookupProcess.in.text
                        nsLookupProcess.waitFor()
                        if(nsLookupProcess.exitValue() != 0) {
                            m_aasdk.Log.Debug("nslookup failed to execute, command:  ${nsLookupCmd}")
                        } else {
                            m_aasdk.Log.Debug("${nsLookupCmd} output: ${output}")
                            if(output.contains(ctrlIpAddress)) {
                                m_aasdk.Log.Info("the fqdn ${controllerFqdn} is resolvable with NSLookup")
                            } else {
                                m_aasdk.Log.Error("the fqdn ${controllerFqdn} is not resolvable with NSLookup")
                            }
                        }
                    }

                    m_aasdk.Log.Info("Value of m_aasdk.Config.getPodRebuilt() inside jobProvisionMachines() is " + m_aasdk.Config.getPodRebuilt())

                    //Handle the JMA cleanup here for pod reuse?
                    // Stop the AASDK Service?
                    // TODO: NPS: Why is this check even here?
                    /*
                    if(m_aasdk.Config.getPodRebuilt()) {
                        if(osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).isEmpty()) {
                            m_aasdk.Log.Error("We cannot store the pod with out a controller")
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "No controller machines")
                        }
                    }
                     */

                    // Create POSTDEPLOY snapshot on Controller
                    //if(!osLayer.createSnapshot(Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id, osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER))) {
                    //    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "failed to create POSTDEPLOY snapshot on controller")
                    //}
                }
                //} else {
                //    exitCode |= 4
                //    //m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "failed to provision controller VM")
            }
            m_aasdk.Log.Success("Machines Provisioned Successfully")
        } catch(Exception ex) {
            if (ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Warn("ConnectTimeoutException PodCreation.jobProvisionMachines()")
            }
            if(null == m_aasdk.Log.lastFatal) {
                m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.PROVISION, "Unknown Failure while provisioning")
            }
            m_aasdk.Log.Error("Failed to provision the controller")
            StringWriter sw = new StringWriter()
            ex.printStackTrace(new PrintWriter(sw))
            m_aasdk.Log.Error(sw)
            exitCode |= 4
        }

        // If, somehow, provisionThread is still alive, let's join it here.
        if(null != provisionThread && provisionThread.isAlive()) {
            m_aasdk.Log.Trace("jdaiker: Grep logs to see if this code ever gets hit!")
            m_aasdk.Log.Info("Waiting for ${provisionThread.getName()} thread to finish... since it's still alive?")
            provisionThread.join()
            m_aasdk.Log.Info("Thread ${provisionThread.getName()} is done.")
            m_aasdk.Log.Info("allMachinesStatus = ${allMachinesStatus}")
            if(!allMachinesStatus) {
                exitCode |= 8
                m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.PROVISION, "Unknown Failure while provisioning the controller")
                //m_aasdk.Log.Debug("NPS_PROV() Writing outputFile: ${m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile)}")
                //m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
                return exitCode
            }
        }

        if(0 == exitCode) {
            m_aasdk.Log.Info("Successfully provisioned POD VMs")
            m_aasdk.Log.Info("We would normally create POSTPROVISION snapshots here. But we're going to wait until after PROV is done.")
            /*
            m_aasdk.Log.Trace("value of podReuseEnabled is ${m_aasdk.Config.getPodReuseEnabled()} and podprebuilt is ${m_aasdk.Config.getPodRebuilt()}")
            if((m_aasdk.Config.getPodReuseEnabled()) && (!m_aasdk.Config.getPodRebuilt())) {
                m_aasdk.Log.Trace("Taking snapshot here after provisioning")
                //We have been asked to store this pod with taking snapshots after provisioning
                try {
                    if(!osLayer.createSnapshot(Constants.PODREUSE_SNAPSHOTNAMES.POSTPROVISION.id, osLayer.getMachines())) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Failed to create snapshot ${Constants.PODREUSE_SNAPSHOTNAMES.POSTPROVISION.id}")
                    }
                } catch(Exception ex) {
                    m_aasdk.Log.Warn("We caught an exception here inside provisionPod() ${ex}")
                }
            }
             */
        } else {
            m_aasdk.Log.Error("We failed to provision the POD VMs somewhere. Ouch!")
            //m_aasdk.Log.Debug("NPS_PROV() Writing outputFile: ${m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile)}")
            //m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
            return exitCode
        }

        if(allMachinesStatus) {
            if(m_aasdk.Config.getPodRebuilt()) {
                m_aasdk.Log.Trace("The POD was rebuilt but we already updated the Props file.")
            } else {
                osLayer.updatePropertiesFile()
            }
        }

        if(!postUpdatedPbjToJqm()) {
            m_aasdk.Log.Warn("Unable to post updated PBJ to JQM")
        }

        long duration = m_aasdk.Log.StopTiming("AllMachines")
        m_aasdk.Log.Info("jobProvisionMachines: ${Constants.millisecondsToSeconds(duration)} seconds with exit code ${exitCode}")
        m_aasdk.Helper.writeMachineLevelActivitiesToDisk(m_aasdk, "ProvisionMachines.json")

        // write results
        //m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
        //m_aasdk.finalize()
        //System.exit(exitCode)
        m_aasdk.Log.Info("Exiting NPS_PROV: ${exitCode}")
        return exitCode
    }


    // entry point for provisioning the controller, this is called by the JMA on the JMA VM via jma.bat
    static int jobBuildController(String outputFile) {
        m_aasdk.Log.Info("Create POD Controller")
        int exitCode = 0

        // Provision Controller
        AppLayer appLayer = new AppLayer(m_aasdk)
        m_aasdk.Config.setArtifactDirectory(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), "Artifacts"))
        Thread provisionThread = null
        boolean machinesStatus = true

        try {
            m_aasdk.Log.Info("Loading software artifacts...")
            m_aasdk.Config.loadAppLayerItems(false)

            m_aasdk.Log.Info("Setting up NRA files...")
            if(!appLayer.getOSLayer().setupNraFiles()) {
                m_aasdk.Log.Error("Unable to setupNraFiles()")
            }

            // build the AASDK service package (download AASDK and unzip, copy config files, pod build json)
            String aasdkZipFile = appLayer.downloadAASDKServicePackage()
            m_aasdk.Log.Info("aasdkZipFile got back inside jobBuildController() is ${aasdkZipFile}")
            boolean controllerAppstack = false

            if ("" != aasdkZipFile) {
                // Deploy AppStack for Controller and install AASDK Service
                controllerAppstack = appLayer.deployControllerAppStack(aasdkZipFile)

                if (controllerAppstack) {
                    String controllerFqdn = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].fqdn

                    m_aasdk.Log.Info("Controller FQDN: ${controllerFqdn}")

                    Machine ctrlMachine = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0]
                    String ctrlIpAddress
                    if(ctrlMachine != null) {
                        ctrlIpAddress = ctrlMachine.getIPAddress()
                        if(ctrlIpAddress == null) {
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Unable to get controller IP Address", ctrlMachine.name)
                        }
                    } else {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "Unable to get controller machine object")
                    }

                    //run tracert for debugging purposes only
                    String traceRtCmd = "tracert -h 15 -w 2000 -4 ${ctrlIpAddress}"
                    m_aasdk.Log.Info("running command:  ${traceRtCmd}")
                    Process traceProcess = traceRtCmd.execute()
                    String output = traceProcess.in.text
                    traceProcess.waitFor()
                    if(traceProcess.exitValue() != 0) {
                        m_aasdk.Log.Debug("tracert failed to execute, command:  ${traceRtCmd}")
                    } else {
                        m_aasdk.Log.Debug("${traceRtCmd} output:  ${output}")
                    }

                    //run nslookup to verify we can resolve controller fqdn, retry up to 10 mins (5 retries x 120s) before proceeding
                    String nsLookupCmd = "nslookup ${controllerFqdn}. cda.bea.lab."
                    int nsMaxRetries = 5
                    int nsSleepMs = 120000 //120 secs; 5 retries * 120s = 10 mins total
                    int nsAttempt = 0
                    Boolean nsResolvable = false

                    while (nsAttempt <= nsMaxRetries && !nsResolvable) {
                        nsAttempt++
                        m_aasdk.Log.Info("running nslookup (attempt ${nsAttempt} of ${nsMaxRetries + 1}):  ${nsLookupCmd}")
                        Process nsLookupProcess = nsLookupCmd.execute()
                        output = nsLookupProcess.in.text
                        nsLookupProcess.waitFor()
                        if(nsLookupProcess.exitValue() != 0) {
                            m_aasdk.Log.Debug("nslookup failed to execute, command:  ${nsLookupCmd}")
                        }
                        else {
                        m_aasdk.Log.Debug("${nsLookupCmd} output:  ${output}")
                        if(output.contains(ctrlIpAddress)){
                            m_aasdk.Log.Info("the fqdn ${controllerFqdn} is resolvable with NSLookup")
                            nsResolvable = true
                        } else {
                            m_aasdk.Log.Error("the fqdn ${controllerFqdn} is not resolvable with NSLookup on attempt ${nsAttempt}")
                        }
                    }

                    if (!nsResolvable && nsAttempt <= nsMaxRetries) {
                        m_aasdk.Log.Info("nslookup not yet successful, retrying in ${nsSleepMs}ms...")
                        Thread.sleep(nsSleepMs)
                        }
                    }
                    if (!nsResolvable) {
                        m_aasdk.Log.Error("nslookup failed to resolve ${controllerFqdn} after ${nsAttempt} attempts, proceeding to aasdk status check")
                    }

                    int gsMaxRetries = 15
                    int gsSleepMs = 60000 //60 secs
                    int gsAttempt = 0
                    Boolean gsSuccess = false

                    m_aasdk.Log.Info("Calling GetStatus on ${controllerFqdn}:...")
                    while (gsAttempt <= gsMaxRetries && !gsSuccess) {
                        gsAttempt++
                        // Verify AASDK Service is up on controller /GetStatus
                        try {
                            RestClient client = new RestClient("http://${controllerFqdn}:${m_aasdk.Config.getAasdkPort()}/v1/GetStatus")
                            client.setHeaders(Accept: 'application/json', guid: m_aasdk.Config.getMasterKey())
                            client.get(contentType: TEXT) { resp, reader ->
                                String result = reader.text.toString()
                                if(resp.statusLine.statusCode != 200 || !result.contains("true")) {
                                    m_aasdk.Log.Warn("GetStatus returned status ${resp.statusLine.toString()}, " +
                                            "result ${result} on attempt ${gsAttempt}")
                                } else {
                                    m_aasdk.Log.Info("Response is success on attempt ${gsAttempt}")
                                    gsSuccess = true
                                }
                            }
                        } catch (Exception ex) {
                            m_aasdk.Log.Warn("Exception on attempt ${gsAttempt}: ${ex.getMessage()}", ex)
                        }

                        if (!gsSuccess && gsAttempt <= gsMaxRetries) {
                            m_aasdk.Log.Info("Retrying in ${gsSleepMs}ms...")
                            Thread.sleep(gsSleepMs)
                        }
                    }

                    if (!gsSuccess) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "GetStatus failed")
                    }
                    m_aasdk.Log.Info("GetStatus succeeded")

                    m_aasdk.Log.Info("Value of m_aasdk.Config.getPodRebuilt() inside jobBuildController() is " + m_aasdk.Config.getPodRebuilt())

                    //Handle the JMA cleanup here for pod reuse
                    if (m_aasdk.Config.getPodRebuilt()) {
                        if(appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).isEmpty()){
                            m_aasdk.Log.Error("We cannot store the pod with out a controller")
                            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "No controller machines")
                        }
                        Machine controller = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0]

                        String remoteJmaBasePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "JMA")
                        if (controller.dirExists(remoteJmaBasePath)) {
                            /* boolean ret = controller.deleteFile(remoteJmaBasePath + "\\controller.bat")
                             if(!ret){
                                 m_aasdk.Log.Warn("deleting the controller.bat file from ${remoteJmaBasePath} has failed ")
                             }*/
                            String guid = m_aasdk.Config.getJobGuid()
                            m_aasdk.Log.Info("Guid got back here is ${guid}")
                            String json = new File(m_aasdk.Config.joinPaths(m_aasdk.Config.getProjectRoot(), m_aasdk.Config.getPropertiesFile())).getText()
                            m_aasdk.Log.Trace("output here is ::::::${json}")
                            if (StringUtils.isEmpty(json)) {
                                m_aasdk.Log.Error("We cannot store the pod with a blank json")
                                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "status returned false")
                            }

                            if(!controller.deleteFileTypes(remoteJmaBasePath,"json")){
                                m_aasdk.Log.Warn("We could not delete the json files inside ${remoteJmaBasePath}")
                            }
                            if(!controller.deleteFileTypes(remoteJmaBasePath,"bat")){
                                m_aasdk.Log.Warn("We could not delete the bat files inside ${remoteJmaBasePath}")
                            }

                            String localJsonPath = m_aasdk.Config.getAutomationDir()
                            String newJson = new File(localJsonPath + "\\${guid}.json")
                            new File(newJson).write(json)
                            controller.uploadFile(localJsonPath + "\\${guid}.json", remoteJmaBasePath + "\\${guid}.json")

                        } else {
                            m_aasdk.Log.Error("There is no  file ${remoteJmaBasePath}")
                        }
                    }

                    // Change the DNS server addresses on all machines
                    boolean buildPureIPv6 = false
                    if(null != Config.nullOrValue(Config.getUserParamItem("buildPureIPv6-PostDeploy"))) {
                        if(null != Config.nullOrValue(Config.getUserParamItem("buildPureIPv6-PreDeploy"))) {
                            if(Config.getUserParamItem("buildPureIPv6-PreDeploy").toString().toLowerCase() == "true") {
                                m_aasdk.Log.Info("buildPureIPv6-PreDeploy = true > buildPureIPv6-PostDeploy value...")
                            }
                        }
                        if(Config.getUserParamItem("buildPureIPv6-PostDeploy").toString().toLowerCase() == "true") {
                            buildPureIPv6 = true
                            m_aasdk.Log.Info("buildPureIPv6-PostDeploy is true...")
                        }
                    }
                    if(buildPureIPv6) {
                        ArrayList<Machine> machines = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CLIENT)
                        machines.each {oneMachine ->
                            if(oneMachine.getMachineInfo().getIpStack() == Constants.IPSTACK.IPv6) {
                                m_aasdk.Log.Trace("Change DNS to enure pure IPv6 environment on ${oneMachine.getName()}")
                                if(!oneMachine.setIPv6DNS("2607:8d40:42:3684::41")) {
                                    m_aasdk.Log.Warn("Failed to change DNS to enure pure IPv6 environment on ${oneMachine.getName()}")
                                }
                            }
                        }
                    }

                    Wrappers wrappers = new Wrappers(m_aasdk)
                    if ( !wrappers.isWrapperBuildPresent() ) {
                        // Check out wrappers on the controller /Job/CloneWrapperRepo. We should ideally not get in here since CDAWrappers is a DSA and cannot be deleted easily.
                        RestClient client2 = null
                        if(m_aasdk.Config.getWrapperURL().toLowerCase().contains("github")) {
                            client2 = new RestClient("http://${ctrlIpAddress}:${m_aasdk.Config.getAasdkPort()}/v1/Job/CloneWrapperRepo")
                            client2.setHeaders(Accept: 'application/json', guid: m_aasdk.Config.getMasterKey())
                            client2.request(GET, JSON) {
                                response.success = {resp, json ->
                                    m_aasdk.Log.Info("Successfully cloned wrapper repo: ${json}")
                                }
                                response.failure = {resp, json ->
                                    m_aasdk.Log.Warn("CloneWrapperRepo: ${resp.statusLine.toString()}")
                                    m_aasdk.Log.Warn("Result from CloneWrapperRepo: ${json}")
                                    ArrayList<String> testWrappers = m_aasdk.Config.getTestWrapper()
                                    if(testWrappers.size() > 0){
                                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.TEST_WRAPPER_DEPLOY_FAILURE)
                                    }
                                }
                            }
                        } else {
                            m_aasdk.Log.Warn("CloneWrapperRepo: Failed to fetch the wrapper URL from PBJ.")
                        }

                        m_aasdk.Log.Info("CloneWrapperRepo seems to have succeeded or we are a lease and don't care")
                    } else {
                        m_aasdk.Log.Trace("isWrapperBuildPresent() returned true, so wrapper build will get downloaded and unzipped at the end of jobProvisionPod")
                    }

                    String cbGuid = m_aasdk.getConfig().getPropertiesFile()
                    m_aasdk.Log.Info("properties file is " + cbGuid + "inside JobBuildController")

                    Machine controller = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0]
                    String guid = m_aasdk.Config.getJobGuid()
                    String remoteAASDKBasePath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "AASDK")

                    ArrayList<String> files = controller.listFiles(remoteAASDKBasePath)
                    files.each {
                        if(it.contains("json")) {
                            String fileName = new File(it).name
                            String fullPath = remoteAASDKBasePath + "\\" + fileName
                            if(controller.fileExists(fullPath)) {
                                if((!fullPath.contains(guid)) && (!fullPath.contains(cbGuid)))  {
                                    m_aasdk.Log.Info("Deleting file from controller ${fullPath}")
                                    controller.deleteFile(fullPath)
                                }
                            }
                        }
                    }

                    if(null != provisionThread) {
                        m_aasdk.Log.Info("Waiting for ${provisionThread.getName()} thread to finish.")
                        provisionThread.join()
                        m_aasdk.Log.Info("Thread ${provisionThread.getName()} is done.")
                        m_aasdk.Log.Info("machinesStatus = ${machinesStatus}")
                        if(!machinesStatus) {
                            exitCode = 2
                        }
                    }

                    m_aasdk.Log.StopTiming("ControllerPlusStack")
                } else {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "failed to deploy controller app stack")
                }
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.AASDKDEPLOY, "failed to download AASDK service package")
            }
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.SUCCESS, "Controller Deployed Successfully")
        } catch(Exception ex) {
            m_aasdk.Log.Trace("Exception", ex)
            if (ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Warn("ConnectTimeoutException PodCreation.jobBuildController()")
            }

            if(null == m_aasdk.Log.lastFatal) {
                m_aasdk.Log.lastFatal = "Unknown Failure while provisioning the controller"
            }
            m_aasdk.Log.Error("Failed to provision the controller")
            m_aasdk.Log.Error(ex)
            exitCode = 1
        }

        if(machinesStatus) {
            boolean released = BuildDone.callBuildDone(m_aasdk)
            if(!released) {
                m_aasdk.Log.Warn("Failed to call BuildDone.callBuildDone()")
            }
        } else {
            m_aasdk.Log.Error("failed to provision POD VMs")
        }

        if(exitCode == 0) {
            // NPS: If the jobBuildController step is successful, then we must tell JQM where to execute the APP and TEST steps
            // NPS: Populate 'ErrorMessage' with info about specific steps needing specific workers.
            // NPS: If not populated then JQM will use a generic worker which, for APP and TEST, is very bad.
            ArrayList<Map> errMsgPayload = new ArrayList<Map>()
            String ctrlFqdn = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).first().getFqdn()
            String ctrlName = "http://" + ctrlFqdn + ":" + m_aasdk.Config.getNRAPort()

            Map appWorker = ["name": "APP", "workerURL": ctrlName]
            Map testWorker = ["name": "TEST", "workerURL": ctrlName]

            errMsgPayload.add(appWorker)
            errMsgPayload.add(testWorker)

            JsonBuilder jsonB = new JsonBuilder(errMsgPayload)
            Map payload = ["ErrorMessage": jsonB.toString()]
            List patchPayload = m_aasdk.Helper.generateHttpPatchPaylod(payload)
            if(!m_aasdk.Helper.updateJobQueue(m_aasdk.Config.getJqmFqdn(), m_jobGuid, [:], patchPayload)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.JQM ,"Unable to set ErrorMessage with Controller URL in JQM. APP step will not be able to run.")
            }
        }

        // write results
        m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
        m_aasdk.Helper.writeMachineLevelActivitiesToDisk(m_aasdk, "ProvisionController.json")
        return exitCode
    }

    static boolean removeAllVmsFromDc(String domainName = null, String podNumber = null) {
        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE || (m_aasdk.Config.getPodType().id.startsWith("CDA") && m_aasdk.Config.getPodType() != Constants.POD_TYPE.CDA_ON_CDA)) {
            m_aasdk.Log.Info("Skipping VM removal from Domain Controller because POD type is ${m_aasdk.Config.getPodType()}")
            return true
        }
        if(StringUtils.isEmpty(domainName)) {
            domainName = m_aasdk.Config.getDomain()
        }
        if(StringUtils.isEmpty(podNumber)) {
            podNumber = m_aasdk.Config.getPodNumber()
        }

        // Short-circuit if we are Stage or Prod
        if(podNumber.toLowerCase() == "stage" || podNumber.toLowerCase() == "prod") {
            m_aasdk.Log.Trace("Pod Number is ${podNumber}. We will short-circuit VM removal from the domain.")
            return true
        }
        // Explode if we are one of the disallowed POD numbers
        m_aasdk.Helper.fatalOnDenyName(podNumber)

        m_aasdk.Log.Info("Removing all VMs from Domain Controller")
        String removeScript = "NPS-RemoveAllComputers"
        if(SystemUtils.IS_OS_LINUX) {
            removeScript += ".sh" // TODO: Linux script is in NPS branch "AASDK-PROV"
        } else {
            removeScript += ".ps1"
        }
        String scriptPath = m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX, m_aasdk.Config.getProjectRoot(), "scripts", "DomainJoin", removeScript)

        String removeFromDomainCmd = "${scriptPath} -domainName ${domainName} -podNumber ${podNumber}"
        if(!SystemUtils.IS_OS_LINUX) {
            removeFromDomainCmd = "c:\\windows\\system32\\cmd.exe /c powershell.exe -ExecutionPolicy Unrestricted -File ${scriptPath} -domainName ${domainName} -podNumber ${podNumber}"
        }
        m_aasdk.Log.Trace("removeFromDomainCmd = ${removeFromDomainCmd}")

        Process removeProc = removeFromDomainCmd.execute()
        String output = removeProc.in.text
        removeProc.waitForOrKill(60000)
        m_aasdk.Log.Debug("NPS-RemoveAllComputers output: ${output}")
        if(removeProc.exitValue() != 0) {
            m_aasdk.Log.Error("NPS-RemoveAllComputers failed, command: ${removeProc}")
            return false
        }
        return true
    }


    private static int doActualTeardown() {
        int exitCode = 0
        m_aasdk.Log.Info("doActualTeardown()")

        OSLayer osLayer = new OSLayer(m_aasdk, m_validateHostnameWithIp)

        try {
            // free the host names and IP's
            m_aasdk.getConfig().removeAllDnsEntries()
        } catch(Exception e) {
            m_aasdk.Log.Warn("Exception while releases DNS entries ${e}")
        }

        boolean successfulLeaveDomain = false
        int retries = 0
        while (!successfulLeaveDomain && retries < 3) {
            if(!removeAllVmsFromDc()) {
                retries++
                m_aasdk.Log.Warn("Unable to remove all VMs from the DC. Attempt:${retries}")
            }
            else {
                successfulLeaveDomain = true
            }
        }

        // powerdown and delete listed machines and any machines in the POD folder
        try {
            // This will include the Controller by default... which is *fine* for CDA... but probably *not* okay for Dev.
            exitCode |= osLayer.tearDownPodThreadedEx()
            //exitCode = 3
            //m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, "Failed to delete VM's and folders.")
            //}
        } catch(Exception e) {
            m_aasdk.Log.Error("Exception during tearDownPod() ${e}", e)
            m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.POD_TEARDOWN, "Exception during tearDownPod() ${e}")
            exitCode = 32
        } finally {
            if(osLayer) {
                osLayer.finalize()
            }
        }
        return exitCode
    }

    static int createPodReuseSnapshot(String outputFile, String incomingTaskName) {
        boolean ignoreBootOrder = false
        boolean isDirtyLab = false
        int exitCode = 0
        String snapshotName = null
        if(incomingTaskName.toUpperCase().contains("POSTPROV")) {
            snapshotName = Constants.PODREUSE_SNAPSHOTNAMES.POSTPROVISION.id
            ignoreBootOrder = true
        } else if(incomingTaskName.toUpperCase().contains("POSTDEPLOY")) {
            snapshotName = Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOY.id
            m_validateHostnameWithIp = true
        } else if(incomingTaskName.toUpperCase().contains("RED")) {
            snapshotName = Constants.PODREUSE_SNAPSHOTNAMES.POSTDEPLOYRED.id
            m_validateHostnameWithIp = false
            isDirtyLab = true
        }

        OSLayer osLayer = new OSLayer(m_aasdk, m_validateHostnameWithIp)
        AppLayer appLayer = new AppLayer(m_aasdk)
        ArrayList<Machine> targetMachines

        if(ignoreBootOrder && !isDirtyLab) {
            targetMachines = osLayer.getMachines(false).findAll { it.getMachineInfo().VMWeight != 0 && !it.delayProvision() }
        } else if(isDirtyLab){
            targetMachines = osLayer.getMachines(false).findAll { it.getMachineInfo().VMWeight != 0 }
        } else {
            targetMachines = osLayer.getMachines(false).findAll { it.getMachineInfo().VMWeight != 0 }
        }

        if(StringUtils.isEmpty(snapshotName)) {
            m_aasdk.Log.Error("createPodReuseSnapshot: Unable to determine snapshot name")
            m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.SNAPSHOT, "createPodReuseSnapshot", "Unable to determine snapshot name")
            exitCode |= 1
        }

        boolean snapshotsAlreadyExist = true
        boolean doSnapshotCreation = true
        if(0 == exitCode) {
            targetMachines.each {oneMach ->
                snapshotsAlreadyExist &= oneMach.checkIfSnapshotExists(snapshotName)
            }
        }
        if(0 == exitCode && snapshotsAlreadyExist) {
            m_aasdk.Log.Info("createPodReuseSnapshot: All snapshots already exist. ${snapshotName}")
            if(osLayer.powerOnVMs(targetMachines, ignoreBootOrder)) {
                m_aasdk.Log.Info("createPodReuseSnapshot: Successfully powered on on all VMs")
                doSnapshotCreation = false
            } else {
                m_aasdk.Log.Error("createPodReuseSnapshot: Unable to power on all VMs")
                m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.SNAPSHOT, "createPodReuseSnapshot", "Unable to power on all VMs")
                exitCode |= 8
            }
        }

        if(0 == exitCode && doSnapshotCreation) {
            String timingName = "CreateSnapshot-${snapshotName}-${m_aasdk.Config.getPodNumber()}"
            m_aasdk.Log.StartTiming(timingName)
            if(osLayer.powerOffVMs(targetMachines, ignoreBootOrder, true)) {
                ArrayList<String> errors = osLayer.createSnapshotEx(snapshotName, targetMachines)
                if(errors.size() == 0) {
                    m_aasdk.Log.Info("Successfully created snapshot ${snapshotName} on all VMs")
                    if(osLayer.powerOnVMs(targetMachines, ignoreBootOrder, false, !isDirtyLab)) {
                        m_aasdk.Log.Info("createPodReuseSnapshot: Successfully powered on on all VMs")
                        //Write IP's to the PBJ on the CTRL after rebooting all machines in the POSTDEPLOY snapshot step
                        if(incomingTaskName.toUpperCase().contains("POSTDEPLOY")) {
                            ArrayList<Machine> controllers = osLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
                            controllers.each {oneCtrl ->
                                String controllerFqdn = oneCtrl.getFqdn()
                                osLayer.updatePropertiesFile()
                                if(!appLayer.updateAASDKServiceIPs(controllerFqdn)) {
                                    m_aasdk.Log.Error("updateAASDKServiceIPs() failed for some reason. Check the AASDK Service log for more info.")
                                }
                            }
                        }
                    } else {
                        m_aasdk.Log.Error("createPodReuseSnapshot: Unable to power on all VMs after creating snapshot ${snapshotName}")
                        m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.SNAPSHOT, "createPodReuseSnapshot", "Unable to power on all VMs after creating snapshot ${snapshotName}")
                        exitCode |= 8
                    }
                } else {
                    m_aasdk.Log.Error("createPodReuseSnapshot: Unable to create snapshot ${snapshotName} on all VMs")
                    m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.SNAPSHOT, "createPodReuseSnapshot", "Unable to create snapshot ${snapshotName} on all VMs")
                    errors.each {
                        m_aasdk.Log.Error(it)
                    }
                    exitCode |= 4
                }
            } else {
                m_aasdk.Log.Error("createPodReuseSnapshot: Unable to power off all VMs")
                m_aasdk.Log.setFatalForWorkOutput(Constants.FATAL_MESSAGE.SNAPSHOT, "createPodReuseSnapshot", "Unable to power off all VMs")
                exitCode |= 2
            }
            long duration = m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Log.Trace("${timingName} ${Constants.millisecondsToSeconds(duration)}")
        }
        if(!postUpdatedPbjToJqm()) {
            m_aasdk.Log.Warn("createPodReuseSnapshot for ${incomingTaskName}: Unable to post updated PBJ to JQM")
        }

        m_aasdk.Helper.writeMachineLevelActivitiesToDisk(m_aasdk, "${incomingTaskName}.json")
        //m_aasdk.Log.writeJobOutputFile(m_aasdk.Config.joinPaths(System.getProperty("user.dir"), outputFile), exitCode)
        //System.exit(exitCode)
        return exitCode
    }


    private static void createWinEventAndThrowEx(String[] args, String jobGuid, AResult aResult) {
        // Write to Windows event log using EventCreate.exe. UseCase: On JMA's we can make this event show up in Splunk!
        aResult.httpStatusCode = aResult.httpStatusCode < 100 ? 500 : aResult.httpStatusCode
        try {
            UUID.fromString(jobGuid)
        } catch (ignore) {
            jobGuid = "00000000-0000-0000-0000-000000000000"
        }

        // Create XML event description so this can be parsed on systems like Splunk
        StringWriter eventDesc = new StringWriter()
        MarkupBuilder xml = new MarkupBuilder(eventDesc)
        xml.jobGuid(jobGuid)
        xml.message(aResult.getMessage())
        xml.args(args.join(" "))
        xml.result(aResult.result?.toString() ?: "")
        String cmd = "EventCreate.exe /t error /id ${aResult.httpStatusCode} /l application /so cda_aasdk /d \"${eventDesc.toString()}\""
        m_aasdk.Log.Info("Executing cmd=" + cmd)
        Process eventcreate = cmd.execute()
        eventcreate.waitForOrKill(5000)
        m_aasdk.Log.Info("Created windows event got exitCode=${eventcreate.exitValue()}, output=${eventcreate.text}")
        m_aasdk.finalize()
        throw new Exception("FATAL: args=${args.join(" ")} message=${aResult.message} result=${aResult.getStdErr()}")
    }

    private static int getJobStepTimeout(String stepName) {
        int stepTimeoutSecs
        switch(stepName) {
            case 'NPS_PROV':
                stepTimeoutSecs = Constants.minutesToSeconds(60)
                break
            case 'NPS_DESTROY':
                stepTimeoutSecs = Constants.minutesToSeconds(30)
                break
            case 'ORBIT_PROV':
                stepTimeoutSecs = Constants.minutesToSeconds(15)
                break
            default:
                if(null != stepName && stepName.startsWith("NPS_SNAPSHOT")) {
                    stepTimeoutSecs = Constants.minutesToSeconds(60)
                } else {
                    stepTimeoutSecs = Constants.minutesToSeconds(60 * 3)
                }
                break
        }
        m_aasdk.Log.Info("getJobStepTimeout(): StepName=${stepName}, timeout=${stepTimeoutSecs} sec")
        return stepTimeoutSecs
    }
}
