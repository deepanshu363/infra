package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.applications.EPO
import com.mcafee.mis.aasdk.common.Constants.OSTYPE
import com.mcafee.mis.aasdk.common.database.MicrosoftSQL
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import groovy.json.JsonBuilder
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import com.mcafee.mis.aasdk.common.http.HttpBuilder
import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.http.HttpResponse
import org.apache.http.client.ClientProtocolException
import org.apache.http.client.HttpClient
import org.apache.http.client.methods.HttpPost
import org.apache.http.conn.ConnectTimeoutException
import org.apache.http.entity.StringEntity
import org.apache.http.impl.client.HttpClientBuilder

import java.nio.file.Files
import java.util.regex.Matcher
import java.util.regex.Pattern

import static com.mcafee.mis.aasdk.common.http.ContentType.JSON
import static com.mcafee.mis.aasdk.common.http.Method.POST
import org.apache.commons.lang.StringUtils

import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

class Helper {
    /**
     * The constant BUFFER_SIZE.
     */
    private static final int BUFFER_SIZE = 4096
    public static final String SLASH = "\\"
    public static final String REGEX_SLASH = "\\\\"

    private static Logger m_log = null
    static String m_classRoot = null

    Helper(Logger log, String classRoot = Constants.DefaultAppClassRoot)
    {
        m_log = log
        m_classRoot = classRoot
    }

    /* Returns true if versionCurrent < versionTarget, false otherwise. */
    static boolean compareVersions(String versionCurrent, String versionTarget){
        if (null != versionCurrent && null != versionTarget && versionCurrent.matches("^\\d+\\.\\d+\\.\\d+(\\.\\d+)?(\\.\\d+)?") && versionTarget.matches("^\\d+\\.\\d+\\.\\d+(\\.\\d+)?(\\.\\d+)?")) {
            ArrayList<String> smallPartsCurrent = versionCurrent.tokenize(".")
            m_log.Debug("versionCurrent: ${versionCurrent}, smallParts: ${smallPartsCurrent}, size: ${smallPartsCurrent.size()}")
            ArrayList<String> smallPartsTarget = versionTarget.tokenize(".")
            m_log.Debug("versionTarget: ${versionTarget}, smallParts: ${smallPartsTarget}, size: ${smallPartsTarget.size()}")
            int length = Math.min(smallPartsCurrent.size(), smallPartsTarget.size())
            for(int i=0; i<length; i++) {
                if(Integer.parseInt(smallPartsCurrent[i]) == Integer.parseInt(smallPartsTarget[i])) {
                    continue
                } else if (Integer.parseInt(smallPartsCurrent[i]) < Integer.parseInt(smallPartsTarget[i])) {
                    return true
                } else {
                    return false
                }
            }
            return (smallPartsCurrent.size() < smallPartsTarget.size()) ? true : false
        } else {
            m_log.Warn("Invalid version format provided for versionCurrent: ${versionCurrent} or versionTarget: ${versionTarget}\n")
            return false
        }
    }
    /*
        returns -1 if verA < VerB
        returns 0 if verA = VerB
        returns 1 if verA > VerB
        returns -127 if invalid data
    */
    Integer compareVersion(String verA, String verB) {
        List partsA = verA.tokenize('.')
        List partsB = verB.tokenize('.')
        Integer commonIndices = Math.min(partsA.size(), partsB.size())
        for(int i = 0; i < commonIndices; ++i) {
            Integer numA, numB
            try {
                numA = partsA[i].toInteger()
                numB = partsB[i].toInteger()
            } catch(NumberFormatException ex) {
                m_log.Warn("invalid format " + ex.getMessage())
                return -127
            } catch(Exception ex) {
                m_log.Warn("Exception: " + ex.getMessage())
                return -127
            }
            if(numA != numB)
                return numA.compareTo(numB)
        }
        if (commonIndices < partsA.size())
            return 1
        else if (commonIndices < partsB.size())
            return -1
        else
            return 0
    }

    /* Returns sorted list */
    List sortedVersions(List versions) {
        return versions.sort(false) {verA, verB -> compareVersion(verA, verB)}
    }

    /*Returns most recent version  https://jira-lvs.prod.mcafee.com:8443/browse/AUTOMATIOO-3192 */
    String mostrecentVersion( List sortedfileList, String appLayerItemversion ){
        String file = null
        try {
            for(int i = 0; i < sortedfileList.size(); i++) {
                int result = compareVersion(sortedfileList[i], appLayerItemversion)
                if(result == 0) {
                    m_log.Info("Closest version for ${appLayerItemversion} is ${sortedfileList[i]} in ${sortedfileList}")
                    file = sortedfileList[i] + ".json"
                    break
                } else if(result == 1) {
                    if(i == 0) {
                        m_log.Info("Could not find version lower than or equal to ${appLayerItemversion} in ${sortedfileList}")
                    } else {
                        m_log.Info("Closest version for ${appLayerItemversion} is ${sortedfileList[i - 1]} in ${sortedfileList}")
                        file = sortedfileList[i - 1] + ".json"
                    }
                    break
                } else if(result == -1) {
                    if(i == (sortedfileList.size() - 1)) {
                        m_log.Info("Closest version for ${appLayerItemversion} is ${sortedfileList[i]} in ${sortedfileList}")
                        file = sortedfileList[i] + ".json"
                    } else {
                        continue
                    }
                } else if(result == -127) {
                    // Invalid version, use previous value from the list
                    if (i != 0) {
                        m_log.Info("Closest version for ${appLayerItemversion} is ${sortedfileList[i-1]} in ${sortedfileList}")
                        file = sortedfileList[i - 1] + ".json"
                    }
                }
            }
        } catch(NullPointerException ignore) {
        } catch(Exception ex) {
            m_log.Error("Invalid version format provided")
            m_log.Log.Error("Exception: ${ex} ")
        }
        return file
    }


    /* Returns true if file was last modified nDays before current datetime*/
    static boolean isFileOlderThanNDays(File file, int nDays) {
        long timeDifference = new Date().getTime() - file.lastModified()
        if (timeDifference > nDays * 24 * 60 * 60 * 1000) {
            return true
        }
        return false
    }

    static Map<String, String> convertContentInFileToMap(String filePath) {
        Map<String, String> map = new HashMap<>()
        if(new File(filePath).exists()) {
            String line
            try {
                BufferedReader reader = new BufferedReader(new FileReader(filePath))
                while ((line = reader.readLine()) != null) {
                    String[] keyValuePair = line.split(":", 2)
                    if (keyValuePair.length > 1) {
                        String key = keyValuePair[0]
                        String value = keyValuePair[1]
                        map.put(key, value)
                    } else {
                        m_log.Trace("No Key:Value found, ignoring line: " + line)
                    }
                }
            } catch (IOException e) {
                m_log.Error("Caught exception in convertContentInFileToMap()", e)
            }
        }
        return map
    }

    static void writeMachineLevelActivitiesToDisk(Core aasdk, String outputFileName) {
        String outputFile = "${m_log.getLogDirectory()}\\MachineLevelActivity\\${outputFileName}"
        m_log.Info("Writing machine level activities to ${outputFile}")
        if(null != outputFile) {
            if (!(new File(outputFile).parentFile).exists()) {
                new File(outputFile).parentFile.mkdirs()
            }
            new File(outputFile).write(new JsonBuilder(aasdk.Config.podActivity).toPrettyString())
            if(outputFile.contains("jobs") && !outputFileName.contains("DestroyPod")) {
                //Transfer from the JMA jobs folder to the AASDK logs folder on the CTRL
                AppLayer appLayer = new AppLayer(aasdk)
                Machine ctrlMachine = appLayer.OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0]
		if(null != ctrlMachine) {
		    String destFile = "${aasdk.Config.getAutomationDir()}\\AASDK\\logs\\MachineLevelActivity\\${outputFileName}"
		    if(ctrlMachine.uploadFile(outputFile, destFile)) {
		        m_log.Info("Successfully copied machine level activities to destination file ${outputFile} on ${ctrlMachine.name}")
		    } else {
		        m_log.Error("Failed to copy machine level activities to destination file ${outputFile} on ${ctrlMachine.name}")
		    }
		}
            }
        }
    }

    static String sanitizeRemotePath(String original) {
        m_log.Trace("Input: ${original}")
        //static final SLASH = "\\"
        boolean secure = false
        String toRet = original
        if(toRet.toLowerCase().startsWith("http")) {
            if(toRet.toLowerCase().startsWith("http")) {
                toRet = toRet.replaceFirst("http:", "")
            }
            if(toRet.toLowerCase().startsWith("https")) {
                toRet = toRet.replaceFirst("https:", "")
                secure = true
            }
            while(toRet.contains(SLASH)) {
                toRet = toRet.replace(SLASH, '/')
            }
            while(toRet.contains('//')) {
                toRet = toRet.replace('//', '/')
            }
            while(toRet.startsWith('/')) {
                toRet = toRet.replaceFirst('/', '')
            }
            // Replace the http bits!
            if(secure) {
                toRet = "https://" + toRet
            } else {
                toRet = "http://" + toRet
            }
        } else {
            if(toRet.startsWith("smb:"))
                toRet = toRet.substring(4, toRet.length())
            if(toRet.startsWith("file:"))
                toRet = toRet.substring(5, toRet.length())
            while(toRet.contains(SLASH)) {
                toRet = toRet.replace(SLASH, '/')
            }
            while(toRet.contains('//')) {
                toRet = toRet.replace('//', '/')
            }
            while(toRet.startsWith('/')) {
                toRet = toRet.replaceFirst('/', '')
            }
            while(toRet.contains('/')) {
                toRet = toRet.replace('/', SLASH)
            }
            // Replace the 2nd leading backslash that we stripped
            toRet = SLASH + SLASH + toRet
        }
        m_log.Trace("Sanitized: ${toRet}")
        return toRet
    }


    static ArrayList<Machine> getMachinesGreaterThanGivenOrderAndByOSType(ArrayList<Machine> machines, Constants.OSVERSION version) {

        ArrayList<Machine> machinesToReturn = new ArrayList<Machine>()
        machines.each {oneMachine ->
            m_log.Info("sending ${oneMachine.OSVersion.id}")
            if(isMachineGreaterThanGivenVersion(oneMachine, version)) {
                machinesToReturn.add(oneMachine)
            }
        }
        m_log.Info("Machines sending back is  ${machinesToReturn}")
        return machinesToReturn
    }

    static boolean isMachineGreaterThanGivenVersion(Machine oneMachine, Constants.OSVERSION version) {

        m_log.Info("Machine type got back is ${oneMachine.name}")
        m_log.Info("internalOrder type got back is ${oneMachine.name}:${version.order}")
        if(oneMachine.getOSVersion().order >= version.order ) {
            return true
        }
        return false
    }

    // Remove MVision ePO machines from a list of machines
    static ArrayList<MachineData> removeMvEpoMachine(ArrayList<MachineData> machines) {
        ArrayList<MachineData> machinesToReturn = new ArrayList<MachineData>()
        machines.each {  machine ->
            if (machine.role != Constants.ROLE_TYPE.MVISION_EPO) {
                machinesToReturn.add(machine)
            }
        }
        return machinesToReturn
    }

    static String getDefaultEpoInstallParams(Config config, Credential mfsCreds, Machine dbMachine, Machine ePOMachine, String ePOLicense, Credential databaseCredsOverride = null, boolean useNtAuthOverride = false) {
        Credential databaseCreds = config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
        boolean useNtAuth = false
        if(null == dbMachine || dbMachine.getDeploymentItems() == null) {
            m_log.Info("dbMachine is null or does not contain any valid deployment items")
            return ""
        }
        dbMachine.getDeploymentItems().each {it ->
            if(!StringUtils.isEmpty(it.ArtifactId) && it.ArtifactId.toLowerCase().contains("sqlserver")) {
                if(dbMachine.machineInfo.masterVM.toString().toUpperCase() != "DB12VS") {
                    m_log.Info("Switching DB creds for EPO installation. Will use NT Auth now.")
                    useNtAuth = true
                    databaseCreds = dbMachine.getCredentials()
                }
            }
        }
        if(databaseCredsOverride != null) {
            databaseCreds = databaseCredsOverride
        }
        if(useNtAuthOverride) {
            useNtAuth = useNtAuthOverride
        }

        StringBuilder epoInstallArgs = new StringBuilder()
        if(mfsCreds != null && databaseCreds != null && dbMachine!= null && ePOMachine != null) {
            epoInstallArgs.append("/qb MFSADMINUSERNAME_UE=${mfsCreds.getUsername()} MFSADMINPASSWORD_UE=${mfsCreds.getPassword()} MFSADMINVERIFYPASSWORD_UE=${mfsCreds.getPassword()} ")
            epoInstallArgs.append("MFSDATABASESERVERNAME=${dbMachine.getFqdn()} MFSDATABASEPORT=1433 ")
            epoInstallArgs.append("MFSDATABASENAME=${EPO.getEpoDatabaseName(ePOMachine)} ")
            if(useNtAuth) {
                epoInstallArgs.append("MFSDATABASEAUTHENTICATION=1 MFSDATABASEDOMAIN=${databaseCreds.getDomain()} MFSDATABASEUSERNAME_UE=${databaseCreds.getUsername()} MFSDATABASEPASSWORD_UE=${databaseCreds.getPassword()} ")
            } else {
                epoInstallArgs.append("MFSDATABASEAUTHENTICATION=2 MFSDATABASEUSERNAME_UE=${databaseCreds.getUsername()} MFSDATABASEPASSWORD_UE=${databaseCreds.getPassword()} ")
            }
            epoInstallArgs.append("SQLUDPPORTISENABLED=0 ")
            epoInstallArgs.append("AGENTPORT=80 PREVIOUSTOMCATSERVICENAME=MCAFEETOMCATSRV200 IGNOREPROPINI=1 ")
            epoInstallArgs.append("LICENSEKEY=" + ePOLicense + " SKIPAUTOPRODINST=1 ")

            if (!StringUtils.isEmpty(config.getUserParamItem("EPO_INSTALL_PARAMS"))) {
                epoInstallArgs.append(config.getUserParamItem("EPO_INSTALL_PARAMS") + " ")
            }
            if(Config.getUserParamItem("epoSettingsSnapshotLocation") != null) {
                Credential defaultCreds = config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
                epoInstallArgs.append("RECOVERYMODE=1 MFSKEYSTOREPASSWORD_UE=${defaultCreds.password} ")
            }

        } else {
            m_log.Trace("mfsCreds = ${mfsCreds} databaseCreds = ${databaseCreds} dbMachine = ${dbMachine} ePOMachine = ${ePOMachine}")
        }
        return epoInstallArgs.toString()
    }

    // Java/Groovy isn't 100% accurate when keeping time. We'd ask for a 1500ms sleep, but the 'elapsed' time of that
    // sleep would be calculated at 1499ms.  This method helps deal with that inaccuracy.
    static boolean isValueWithinRange(long actualValue, long expectedValue, long windage) {
        long lowerBound = expectedValue - windage
        long upperBound = expectedValue + windage
        return (actualValue <= upperBound) && (actualValue >= lowerBound)
    }

    // See above, but with percentages instead of static values
    static boolean isValueWithinRangePercent(long actualValue, long expectedValue, long percent) {
        long windage = (expectedValue * percent) / 100
        return isValueWithinRange(actualValue, expectedValue, windage)
    }

    static String getTintriAuthenticationPayload(String username, String password) {
        TreeMap<String, Object> payloadDict = new TreeMap<String, Object>()
        payloadDict['newPassword'] = null
        payloadDict['username'] = username
        payloadDict['roles'] = null
        payloadDict['password'] = password
        payloadDict['typeId'] = "com.tintri.api.rest.vcommon.dto.rbac.RestApiCredentials"

        return JsonOutput.prettyPrint(JsonOutput.toJson(payloadDict))
    }

    static String getTintriClonePayload(boolean fromVm, String replacementId, String datastoreFqdn, String destVmPrefix, String destVCenterFqdn, String clusterRef, String destFolderRef) {
        TreeMap<String, Object> payloadDict = new TreeMap<String, Object>()
        payloadDict['count'] = 1
        payloadDict['consistency'] = "CRASH_CONSISTENT"
        payloadDict['typeId'] = "com.tintri.api.rest.v310.dto.domain.beans.vm.VirtualMachineCloneSpec"
        if(fromVm) {
            payloadDict['vmId'] = replacementId
        } else {
            payloadDict['snapshotId'] = replacementId
        }
        payloadDict['vmware'] = new TreeMap<String, Object>()
        payloadDict['vmware']['typeId'] = 'com.tintri.api.rest.v310.dto.domain.beans.vm.VirtualMachineCloneSpec$VMwareCloneInfo'
        payloadDict['vmware']['cloneVmName'] = destVmPrefix
        payloadDict['vmware']['vCenterName'] = destVCenterFqdn
        payloadDict['vmware']['datastoreName'] = datastoreFqdn.tokenize(".")[0]
        payloadDict['vmware']['hostClusterMoref'] = clusterRef
        payloadDict['vmware']['folderMoref'] = destFolderRef

        return JsonOutput.prettyPrint(JsonOutput.toJson(payloadDict))
    }

    static String getTintriSnapshotCreationPayload(ArrayList<String> vmstoreTintriUuidsList, String snapshotName, boolean crashConsistent = true) {
        List<Object> fullPayload = new ArrayList<Object>()
        for(int x = 0; x < vmstoreTintriUuidsList.size(); x++) {
            String oneGuid = vmstoreTintriUuidsList[x]
            TreeMap<String, String> perItem = new TreeMap<String, String>()
            perItem['typeId'] = "com.tintri.api.rest.v310.dto.domain.beans.snapshot.SnapshotSpec"
            perItem['sourceVmTintriUUID'] = oneGuid
            if(crashConsistent) {
                perItem['consistency'] = "CRASH_CONSISTENT"
            } else {
                perItem['consistency'] = "VM_CONSISTENT"
            }
            perItem['snapshotName'] = snapshotName
            fullPayload.add(perItem)
        }

        return JsonOutput.prettyPrint(JsonOutput.toJson(fullPayload))
    }

    static String sanitizePathForRemoteMachine(String remotePath, OSTYPE ostype) {
        while(remotePath.contains(SLASH + SLASH)) {
            remotePath = remotePath.replace(SLASH + SLASH, SLASH)
        }
        if(remotePath.endsWith(SLASH)) {
            remotePath = remotePath.reverse().replaceFirst(REGEX_SLASH, "").reverse()
        }

        if(OSTYPE.WINDOWS != ostype) {
            // Ensure the slashes are the right way...
            while(remotePath.contains(SLASH)) {
                remotePath = remotePath.replace(SLASH, "/")
            }
        }
        return remotePath
    }

    static String joinPaths(String... pathList) {
        ArrayList<String> toReturn = new ArrayList<String>()
        pathList.each {
            toReturn.add(it)
        }
        return toReturn.join(File.separator)
    }

    static String joinPaths(boolean isLinux, String... pathList) {
        OSTYPE osType = OSTYPE.WINDOWS
        if(isLinux)
            osType = OSTYPE.LINUX
        return joinPathsEx(osType, pathList)
    }

    static String joinPathsEx(OSTYPE osType, String... pathList) {

        String theChar = "\\"
        if(OSTYPE.LINUX == osType || OSTYPE.MAC == osType) {
            theChar = '/'
        }

        ArrayList<String> toReturn = new ArrayList<String>()
        pathList.each {
            toReturn.add(it)
        }
        return toReturn.join(theChar)
    }

    static boolean extractZip(String inputFile, String targetDirectory) {
        return extractZip(new File(inputFile), new File(targetDirectory))
    }

    /**
     * Extract zip.
     *
     * @param zipfile
     *            the zipfile
     * @param outdir
     *            the outdir
     */
    static boolean extractZip(File zipfile, File outdir) {
        if(!zipfile.exists()) {
            m_log.Trace("zipfile does not exist ${zipfile.getPath()}")
            return false
        }
        if(!outdir.exists()) {
            m_log.Trace("outdir does not exist. Creating ${outdir.getPath()}")
            mkDirs(outdir, "")
        }
        m_log.Trace("Unzipping file ${zipfile.getPath()} to directory ${outdir.getPath()}")
        boolean toRet = true
        try {
            ZipInputStream is = new ZipInputStream(
                    new BufferedInputStream(new FileInputStream(zipfile)))
            ZipEntry entry
            while ((entry = is.getNextEntry()) != null) {
                String name = entry.getName()
                if (entry.isDirectory()) {
                    mkDirs(outdir, name)
                } else {
                    String dir = directoryPart(name)
                    if (dir != null) {
                        mkDirs(outdir, dir)
                    }
                    extractFile(is, outdir, name)
                }
            }
            is.close()
        } catch (IOException e) {
            toRet = false
            m_log.Error("Exception in extractZip")
            m_log.Trace(e.toString())
            m_log.Trace(e.printStackTrace())
        }
        return toRet
    }

    /**
     * Extract g zip.
     *
     * @param tgzFile
     *            the tgz file
     * @param outDir
     *            the out dir
     */
    static boolean extractGZip(File tgzFile, File outDir) {
        boolean toRet = true
        try {
            TarArchiveInputStream tarIs = new TarArchiveInputStream(new GzipCompressorInputStream(
                    new BufferedInputStream(new FileInputStream(tgzFile))))
            TarArchiveEntry entry
            while ((entry = (TarArchiveEntry) tarIs.getNextEntry()) != null) {
                String name = entry.getName()
                if (entry.isDirectory()) {
                    mkDirs(outDir, name)
                } else {
                    String dir = directoryPart(name)
                    if (dir != null) {
                        mkDirs(outDir, dir)
                    }
                    extractFile(tarIs, outDir, name)
                }
            }
            tarIs.close()
        } catch (IOException e) {
            toRet = false
            m_log.Error("Exception in extractGZip")
            m_log.Trace(e.printStackTrace())
        }
        return toRet
    }

    /**
     * Extract file.
     *
     * @param inputStream
     *            the input stream
     * @param outDir
     *            the out dir
     * @param name
     *            the name
     * @throws IOException
     *             the io exception
     */
    private static void extractFile(InputStream inputStream, File outDir,
                                    String name) throws IOException {
        int count = -1
        byte[] buffer = new byte[BUFFER_SIZE]
        BufferedOutputStream out = new BufferedOutputStream(
                new FileOutputStream(new File(outDir, name)), BUFFER_SIZE)
        while ((count = inputStream.read(buffer, 0, BUFFER_SIZE)) != -1) {
            out.write(buffer, 0, count)
        }
        out.close()
    }

    /**
     * Mk dirs.
     *
     * @param outdir
     *            the outdir
     * @param path
     *            the path
     */
    private static void mkDirs(File outdir, String path) {
        File d = new File(outdir, path)
        if (!d.exists()) {
            d.mkdirs()
        }
    }

    /**
     * Directory part string.
     *
     * @param name
     *            the name
     * @return the string
     */
    private static String directoryPart(String name) {
        int s = name.lastIndexOf(File.separatorChar.toString())
        return s == -1 ? null : name.substring(0, s)
    }

    /**
     * Get the frequency of a word in a string.
     * @param aString
     * @param word
     * @return frequency
     */
    static int getFrequencyOfAWordInString(String aString, String word) {
        //Split the string by spaces
        String[] words = aString.split(" ")
        int count = 0
        for (int i = 0; i < words.length; i++) {
            if (words[i].contains(word)) {
                count++
            }
        }
        return count
    }

    static Object getJobQueueStepsById(String jqmFqdn, int jobQueueId) {
        return getJqmData(jqmFqdn, "JobQueueStep", "find", ["jobQueueId": jobQueueId])
    }

    static int getTestStep(Core aasdk){
        String jqmFqdn = aasdk.getConfig().calculateJmsHostForInfrastructure()
        String jobGuid = aasdk.getConfig().getJobGuid()
        def steps = getJqmData(jqmFqdn, "JobQueueStep", "findByJobGuid", ["jobGuid": jobGuid])
        def testSteps = steps.findAll {it.name == "TEST"}
        return testSteps.size()
    }

    static Object getJqmData(String jqmFqdn, String resourceName, Object action, Map query) {
        if(StringUtils.isEmpty(jqmFqdn)) {
            m_log.Error("getJqmData(): jqmFqdn is empty")
            return null
        }
        if (StringUtils.isEmpty(resourceName)) {
            m_log.Error("getJqmData(): JQM ${resourceName} at Id=${action}, ignoring invalid resourceName")
            return null
        }
        String path = "/api/v1/${resourceName}"
        if(StringUtils.isBlank(action.toString())) {
            //Do nothing, action is empty so don't update the path
        }
        else if (StringUtils.isNotBlank(action.toString()) || action instanceof Integer) {
            path += "/${action}"
        } else {
            return null
        }

        HttpResponseDecorator httpResponse = getRestResponse("http://${jqmFqdn}:9090", path, query, null, "get")
        if(null == httpResponse) {
            m_log.Error("getJqmData(): Exception on resourceName=${resourceName} action=${action} query=${query}")
            return httpResponse
        } else if(!httpResponse.isSuccess()) {
            m_log.Error("getJqmData(): Failed on resourceName=${resourceName} action=${action} query=${query}")
            return httpResponse
        } else {
            m_log.Info("getJqmData(): Successful http resourceName=${resourceName} action=${action} query=${query}")
            return httpResponse.getData()
        }
    }

    static boolean finishStep(String jqmFqdn, String jobGuid, String stepName, boolean finished, File workOutputFile, int exitCode, int duractionSec) {
        boolean toRet = false
        Map payload = [:]
        payload.put("finished", finished)
        if (finished) {
            payload.put("progress", 100)

            payload.put("durationSecs", duractionSec)
            payload.put("exitCode", exitCode)

            if(0 == exitCode) {
                payload.put("worker", null)
                payload.put("jobState", Constants.JOB_STATUS.WAITING)
            } else {
                payload.put("jobState", Constants.JOB_STATUS.FAILED)
            }
            // AUTOMATIOO-8018: Always write the workOutput file inside of finishStep.
            if(null == workOutputFile) {
                workOutputFile = new File(joinPaths(System.getProperty("user.dir"), "workoutput-${stepName}.json"))
            }
            if(workOutputFile.exists()) {
                workOutputFile.delete()
            }

            m_log.Debug("finishStep() Writing outputFile: ${workOutputFile.getPath()}")
            String guidForWorkOutput = null
            if(stepName == "NPS_DESTROY") {
                guidForWorkOutput = jobGuid
            }
            m_log.writeJobOutputFile(workOutputFile.getPath(), exitCode, guidForWorkOutput)

            payload.put("outcome", workOutputFile.exists() ? workOutputFile.getText() : "{}")
        }
        List patchPayload = generateHttpPatchPaylod(payload)
        m_log.Trace("finishStep = ${patchPayload}")

        // TODO: Centralize JqmUrl generation so it is one place to change in future
        if (doRestCall("http://${jqmFqdn}:9090", "/api/v1/JobQueue/${jobGuid}/FinishStep/${stepName}", [:], patchPayload, "patch", "application/json-patch+json")) {
            m_log.Info("Successfully finished job queue step ${stepName} for GUID ${jobGuid}")
            toRet = true
        } else {
            m_log.Error("Unable to finish job queue step ${stepName} for GUID ${jobGuid}")
        }
        return toRet
    }

    static boolean updateJobQueue(String jqmFqdn, String jobGuid, Map query, List payload) {
        boolean toRet = false
        if (StringUtils.isEmpty(jobGuid) || payload.isEmpty()) {
            m_log.Error("addJobQueueData(): Invalid payload")
            return toRet
        }

        // TODO: Centralize JqmUrl generation so it is one place to change in future
        if (doRestCall("http://${jqmFqdn}:9090", "/api/v1/JobQueue/${jobGuid}", query, payload, "patch", "application/json-patch+json")) {
            m_log.Info("Successfully updated job queue for GUID ${jobGuid}")
            toRet = true
        } else {
            m_log.Error("Unable to update job queue for GUID ${jobGuid}")
        }
        return toRet
    }

    static boolean postUpdatedPbjToJqm(Core aasdk) {
        boolean toRet = true
        Map payload = [:]
        Map pbj = aasdk.Config.getRawConfig()
        // AASDK: We need to POST the JSON back to JQM to have updated machines.
        String pbjAsString = new JsonBuilder(pbj).toPrettyString()
        payload.put("resolvedPodBuildJSON", pbjAsString)

        // Update the jobQueue. Update JobEnded if we have nothing left to do
        List patchPayload = generateHttpPatchPaylod(payload)

        String payloadFilePath = joinPaths(aasdk.Config.getProjectRoot(), "updatePBJ.patch")
        m_log.Trace("patchPayloadForPBJUpdate will be written to= ${payloadFilePath}")
        File payloadFile = new File(payloadFilePath)
        if(payloadFile.exists()) {
            payloadFile.delete()
        }
        payloadFile.setText(patchPayload.toString())

        if(!aasdk.Config.isDev()) {
            m_log.Info("Trying to update JQM at ${aasdk.Config.getJqmFqdn()}")
            toRet &= updateJobQueue(aasdk.Config.getJqmFqdn(), aasdk.Config.getJobGuid(), ["jobEnded": payload.get("progress", 0) >= 100], patchPayload)
        } else {
            m_log.Warn("Dev instance. Not posting to JQM.")
        }
        return toRet
    }

    static boolean updateJobQueueStep(String jqmFqdn, String jobGuid, int jobStepId, List payload) {
        boolean toRet = false
        if (StringUtils.isEmpty(jobGuid) || payload.isEmpty()) {
            m_log.Error("updateJobQueueStep(): Invalid payload")
            return toRet
        }

        // TODO: Centralize JqmUrl generation so it is one place to change in future
        if (doRestCall("http://${jqmFqdn}:9090", "/api/v1/JobQueueStep/${jobStepId}", ["jobGuid": jobGuid], payload, "patch", "application/json-patch+json")) {
            m_log.Info("Successfully updated job queue step for GUID ${jobGuid} and Id ${jobStepId}")
            toRet = true
        } else {
            m_log.Error("Unable to update job queue step for GUID ${jobGuid} and Id ${jobStepId}")
        }
        return toRet
    }

    static boolean updateJqmResource(String jqmFqdn, String resourceName, int resourceId, List payload) {
        boolean toRet = false
        if (StringUtils.isEmpty(jqmFqdn)) {
            m_log.Error("updateJqmResource(): jqmFqdn is empty")
            return toRet
        }
        if (StringUtils.isEmpty(resourceName)) {
            m_log.Error("updateJqmResource(): JQM ${resourceName} at Id=${resourceId}, ignoring invalid resourceName")
            return toRet
        }
        if (!(resourceId instanceof Integer)) {
            m_log.Error("updateJqmResource(): JQM ${resourceName} at Id=${resourceId}, ignoring invalid Id")
            return toRet
        }
        if (payload.isEmpty()) {
            m_log.Error("updateJqmResource(): JQM ${resourceName} at Id=${resourceId}, ignoring Empty payload")
            return toRet
        }

        // TODO: Centralize JqmUrl generation so it is one place to change in future
        if (doRestCall("http://${jqmFqdn}:9090", "/api/v1/${resourceName}/${resourceId}", [:], payload, "patch", "application/json-patch+json")) {
            m_log.Info("Successfully updated JQM ${resourceName} at Id=${resourceId}")
            toRet = true
        } else {
            m_log.Error("Unable to update JQM ${resourceName} at Id=${resourceId} with payload=${JsonOutput.toJson(payload)}")
        }
        return toRet
    }

    static boolean addJobQueueData(String jqmFqdn, Map payload) {
        boolean toRet = false
        if (payload.isEmpty() || !(payload.get("masterGuid") instanceof UUID)) {
            m_log.Error("addJobQueueData(): Empty payload or missing key: masterGuid")
            return toRet
        }

        // TODO: Centralize JqmUrl generation so it is one place to change in future
        if (doRestCall("http://${jqmFqdn}:9090", "/api/v1/JobQueueData", [:], JsonOutput.toJson(payload))) {
            m_log.Info("Successfully added job queue data for GUID ${payload.get("masterGuid")}")
            toRet = true
        } else {
            m_log.Error("Unable to add job queue data for GUID ${payload.get("masterGuid")}")
        }
        return toRet
    }

    static int addJobQueueStep(String jqmFqdn, Map payload) {
        if (payload.isEmpty() || !(payload.get("jobQueueId") instanceof Integer)) {
            m_log.Error("addJobQueueStep(): Empty payload or invalid jobQueueId")
            return -1
        }
        return addJobQueueResourceItem(jqmFqdn, "JobQueueStep", payload)
    }

    static int addJobQueueActivityEasy(Core aasdk, String taskName) {
        if(StringUtils.isEmpty(aasdk.Config.getJqmFqdn())) {
            m_log.Error("addJobQueueActivityEasy(): jqmFqdn is empty")
            return -1
        }
        Map payload = ["jobQueueStepId": aasdk.jobQueueStepId, "name": taskName, "progress": 0, "durationSecs": 0, "isVisible": true ]
        return addJobQueueActivity(aasdk.Config.getJqmFqdn(), payload)
    }

    static boolean updateJobQueueActivityEasy(Core aasdk, int activityId, long durationMillis, boolean result, int progress = 100) {
        int durationSec = Constants.millisecondsToSeconds(durationMillis)
        Map payload = ["progress": progress, "durationSecs": durationSec, "isSuccess": result ]

        List patchPayload = generateHttpPatchPaylod(payload)
        return updateJqmResource(aasdk.Config.getJqmFqdn(), "JobQueueActivity", activityId, patchPayload)
    }

    static int addJobQueueActivity(String jqmFqdn, Map payload) {
        if(StringUtils.isEmpty(jqmFqdn)) {
            m_log.Error("addJobQueueActivity(): jqmFqdn is empty")
            return -1
        }
        if(payload.isEmpty() || !(payload.get("jobQueueStepId") instanceof Integer)) {
            m_log.Error("addJobQueueActivity(): Empty payload or missing key: jobQueueStepId")
            return -2
        }
        if(payload.get("jobQueueStepId") <= 0) {
            m_log.Error("addJobQueueActivity(): Payload contains invalid jobQueueStepId: ${payload.get("jobQueueStepId")}")
            return -3
        }
        return addJobQueueResourceItem(jqmFqdn, "JobQueueActivity", payload)
    }

    static int addJobQueueResourceItem(String jqmFqdn, String resourceName, Map payload, String verb = "post") {
        if(StringUtils.isEmpty(jqmFqdn)) {
            m_log.Error("addJobQueueResourceItem(): jqmFqdn is empty")
            return -1
        }
        // TODO: Centralize JqmUrl generation so it is one place to change in future
        HttpResponseDecorator httpResponse = getRestResponse("http://${jqmFqdn}:9090", "/api/v1/${resourceName}", [:], JsonOutput.toJson(payload), verb)
        if(null == httpResponse) {
            m_log.Error("addJobQueueResourceItem(): Exception on resourceName=${resourceName}")
            return -1
        } else if(!httpResponse.isSuccess()) {
            m_log.Error("addJobQueueResourceItem(): Failed on resourceName=${resourceName}")
            return -1
        }

        try
        {
            m_log.Info("addJobQueueResourceItem(): Success adding a resource Name=${resourceName} at id=${httpResponse.getData().get("id")}")
            return httpResponse.getData().get("id")
        } catch (ex){
            m_log.Error("Unexpected response from jqm on resourceName=${resourceName}, data:${httpResponse.getData()} type:${httpResponse.getData().getClass()} ex:${ex.getMessage()}")
            return -1
        }
    }

    static boolean callSetTimedHostedService(String jqmFqdn) {
        boolean toRet = false

        // TODO: Centralize JqmUrl generation so it is one place to change in future
        if (doRestCall("http://${jqmFqdn}:9090", "/api/v1/JobQueue/operations/setTimedHostedService", [:], [:])) {
            m_log.Info("Successfully called JQM setTimedHostedService")
            toRet = true
        } else {
            m_log.Error("Unable to call JQM setTimedHostedService")
        }
        return toRet
    }

    private static boolean doRestCall(String uri, String path, Map query, Object body, String verb = "post", String contentType = JSON) {
        if(StringUtils.isEmpty(uri)) {
            m_log.Error("doRestCall(): Cannot make http request to empty uri")
            return false
        }
        HttpResponseDecorator httpResponse = getRestResponse(uri, path, query, body, verb, contentType)
        if(null == httpResponse) {
            m_log.Error("doRestCall(): Exception making http ${verb} ${contentType} to ${uri} at ${path}")
            return false
        } else if(!httpResponse.isSuccess()) {
            m_log.Error("doRestCall(): Failed http ${verb} ${contentType} to ${uri} at ${path}, got status=${httpResponse.getStatus()}, statusLine=${httpResponse.getStatusLine()}, data=${httpResponse.getData()}")
            return false
        } else {
            m_log.Info("doRestCall(): Successful http ${verb} ${contentType} to ${uri} at ${path}, statusLine=${httpResponse.getStatusLine()}, response= ${httpResponse.getData()}")
            return true
        }
    }

    static HttpResponseDecorator getRestResponse(String uri, String path, Map query, Object body, String verb, String contentType = JSON, boolean printExceptionResponseData = false, Map headers = [:], int acceptableStatus = 200) {
        HttpResponseDecorator httpResponse
        if (StringUtils.isEmpty(uri) || StringUtils.isEmpty(path) || StringUtils.isEmpty(verb)) {
            m_log.Error("Helper.getRestResponse(): Invalid rest request uri=${uri}, path=${path}, verb=${verb}")
            return httpResponse
        }

        int attemptsCount = 0
        boolean skipRetry = false
        int timeoutInMinutes = 60
        m_log.Trace("Helper.getRestResponse() | timeoutInMinutes: ${timeoutInMinutes}")
        long endTime = System.currentTimeMillis() + Constants.minutesToMilliseconds(timeoutInMinutes)
        verb = verb.toLowerCase()
        RestClient theClient = new RestClient(uri, true)

        // TODO: Once we start push messages to Kafka, we should remove these api retires
        while (!skipRetry && System.currentTimeMillis() < endTime) {
            attemptsCount++
            try {
                if(query.isEmpty()) {
                    httpResponse = (HttpResponseDecorator) theClient."${verb}"(contentType: contentType, path: path, body: body, headers: headers)
                } else {
                    httpResponse = (HttpResponseDecorator) theClient."${verb}"(contentType: contentType, path: path, body: body, headers: headers, query: query)
                }
                skipRetry = true
            } catch (HttpResponseException ex) {
                m_log.Warn("Helper.getRestResponse() | #${attemptsCount} Http ${verb} ${contentType} at ${uri}${path} got status:${ex.getStatusCode()}, msg:${ex.getMessage()}")
                if ((ex.getStatusCode() >= 400 && ex.getStatusCode() < 500) || ex.getStatusCode() == acceptableStatus) {
                    // Client error so don't bother re-trying
                    httpResponse = ex.response
                    skipRetry = true
                }
                if(printExceptionResponseData) {
                    m_log.Warn("Helper.getRestResponse() | response: ${ex.response.responseData}")
                }
            } catch (ConnectTimeoutException ex) {
                m_log.Error("Helper.getRestResponse() | #${attemptsCount} ConnectTimeoutException on uri=${uri}, retrying...")
            } catch (URISyntaxException ex) {
                m_log.Error("Helper.getRestResponse() | #${attemptsCount} Bad URI=${uri}, not re-trying request...")
                skipRetry = true
            } catch (ClientProtocolException ex) {
                m_log.Error("Helper.getRestResponse() | #${attemptsCount} ClientProtocolException, not re-trying request...")
                skipRetry = true
            } catch (Exception ex) {
                m_log.Error("Helper.getRestResponse() | #${attemptsCount} Unexpected exception, retrying... | msg=" + ex.getMessage())
            } catch (Throwable t) {
                m_log.Error("Helper.getRestResponse() | #${attemptsCount} Unexpected throwable, retrying... | msg=" + t.getMessage())
            } finally {
                if (!skipRetry) {
                    long sleepTime = getSleepInterval(endTime)
                    m_log.Info("Helper.getRestResponse() | Sleeping for ${Math.rint(sleepTime/1000)} seconds")
                    Thread.sleep(sleepTime)
                }
            }
        }
        return httpResponse
    }

    static generateHttpPatchPaylod(Map replaceData) {
        List patchPayload = []
        replaceData.each { key, value ->
            patchPayload.add(["op": "replace", "path": key, "value": value])
        }
        return patchPayload
    }

    static boolean doEportalReportIn(Core aasdk, Map payload, String explicitEPortalUrl = null) {
        String urlToUse = explicitEPortalUrl
        // We allow for an override here because Config.getEportalUrl() won't return the correct URL when we're bootstrapping.
        if(!StringUtils.isEmpty(explicitEPortalUrl)) {
            try {
                m_log.Info("urlToUse: ${explicitEPortalUrl}")
                if(!explicitEPortalUrl.startsWith("http")) {
                    explicitEPortalUrl = "http://${explicitEPortalUrl}"
                }
                urlToUse = "https://${new URI(explicitEPortalUrl).getHost()}"
                m_log.Info("urlToUse: ${urlToUse}")
            } catch (Exception ignore) {

            }
        } else {
            urlToUse = "https://${aasdk.Config.getEportalUrl()}"
        }
        return doRestCall(urlToUse, "/Services/Provisioning/CDA/ReportIn", ["systemName": "nps"], payload)
    }

    static boolean doEportalFreeLease(Core aasdk, String jobGuid, String explicitEPortalUrl = null) {
        try {
            HttpResponseDecorator response = doEportalCall(aasdk, "/Services/Provisioning/CDAAPI/freeLease/${jobGuid}", [:], null, true)
            if(null != response) {
                m_log.Trace("doEportalFreeLease() for ${jobGuid}: Received httpStatus=${response.statusLine}, content=${response.getData()}")
                if(response.status == 200) {
                    m_log.Info("doEportalFreeLease() for ${jobGuid}: Success! Got httpStatus=${response.statusLine}, content=${response.getData()}")
                    return true
                }
            }
            return false
        } catch (Exception ex) {
            m_log.Error("doEportalFreeLease(): Exception: ${ex.getMessage()}")
            return false
        }
    }

    static HttpResponseDecorator doEportalCall(Core aasdk, String path, Map query, Object payload, boolean doGet = false, String ePortalHostOverride = null) {
        HttpResponseDecorator response
        try {
            Credential eportalCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
            String ePortalHost = ePortalHostOverride ?: aasdk.Config.getJmsHost()
            aasdk.Log.Trace("Eportal url is ${ePortalHost}")

            RestClient restClient = new RestClient('https://' + ePortalHost, true)
            restClient.auth.ntlm eportalCreds.username, eportalCreds.password, ePortalHost, eportalCreds.domain
            restClient.handler.failure = {resp, reader ->
                aasdk.Log.Error("doEportalCall(): Got http status=${resp.statusLine}, content=${reader.text}")
            }
            if(doGet) {
                response = restClient.get(contentType: JSON, path: path, query: query)
            } else {
                response = restClient.post(contentType: JSON, path: path, query: query, body: payload)
            }

            if(response != null) {
                if(response.isSuccess()){
                    aasdk.Log.Trace("doEportalCall(): Success!, got httpStatus=${response.statusLine}, content=${response.getData()}")
                } else {
                    aasdk.Log.Trace("doEportalCall(): Fail!, got httpStatus=${response.statusLine}, content=${response.getData()}")
                    return null //because this was the old behavior of restClient
                }
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                aasdk.Log.Error("Helper.doRestCall(): ConnectTimeoutException")
            }
            aasdk.Log.Error("getRestResponse(): Exception making ePortal https at path=${path}", ex)
        }
        return response
    }

    static long getSleepIntervalEx(long endTime, long leastValue=10000, long maxValue=30000, int numIntervals=15) {
        long diffMilliSecs = ((endTime - System.currentTimeMillis()) / numIntervals).toInteger()
        return (diffMilliSecs < leastValue ? leastValue : ((diffMilliSecs > maxValue) ? maxValue : diffMilliSecs))
    }

    static long getSleepInterval(long endTime, int leastValue=30000, int numIntervals=15) {
        long diffMilliSecs = ((endTime - System.currentTimeMillis()) / numIntervals).toInteger()
        return (diffMilliSecs > leastValue ? diffMilliSecs : leastValue)
    }

   public static Map getJobDetails(String jqmFqdn, String jobGuid) {
        System.console().println "Requesting job payload for jobGuid:${jobGuid} from Jqm:${jqmFqdn}"
        Map theWork = getJqmData(jqmFqdn, "JobQueue", "findByJobID", ["jobID": jobGuid])
        if (null == theWork || theWork.isEmpty()) {
            return null
        }
        System.console().println "Job Payload received"
        System.console().println "Geo = ${theWork.podGeo}"
        System.console().println "WorkType = ${theWork.workType}"
        System.console().println "List of all steps (i.e JobQueue.command) = ${theWork.command}"
        System.console().println "AASDK Worker executable = ${theWork.executable}"
        System.console().println "Last run step index = ${theWork.state}"

        // If this is REAPER/DESTROY then get the inputJson using the masterGuid which is == "childJobID".
        //  Note: In future once JMS is not needed and we can modify JMS DB schema, we should switch to a "masterGuid" to avoid confusion
        Map theMasterWork
        if(theWork.workType == "DESTROY") {
            UUID masterGuid = UUID.fromString(theWork.childJobID)
            theMasterWork = getJqmData(jqmFqdn, "JobQueue", "findByJobID", ["jobID": theWork.childJobID])
            if(null == theMasterWork) {
                System.console().println "Unable to request masterGuid payload ${jqmFqdn} ${theWork.childJobID}"
                System.exit(1)
            } else {
                System.console().println "Received masterGuid payload for ${theWork.workType} job"
                theWork.masterId = theMasterWork.id // Set the id of master so "DESTROY" step is tied to master
                theWork.masterGuid = masterGuid
                theWork.podNumber = theMasterWork.podNumber // Not used but lets fill it anyways
                // TODO: AUTOMATIOO-6539 - Cleanup this after all old jobs are reaped forever
                if (theMasterWork.get("workType", "blank").equalsIgnoreCase("CB") || theMasterWork.get("workType", "blank").equalsIgnoreCase("CBJOB")) {
                    theWork.resolvedPodBuildJSON = theMasterWork.workInput
                    theWork.fromOldJobType = true
                } else {
                    theWork.resolvedPodBuildJSON = theMasterWork.resolvedPodBuildJSON
                    theWork.fromOldJobType = false
                }
            }
        } else {
            theWork.masterId = theWork.id
            theWork.masterGuid = UUID.fromString(jobGuid)
        }

        /* TODO: Assert theWork (or theMasterWork) has required fields:
         - workType
         - podNumber
         - state
         - command
         - resolvedPodBuildJSON
         - ... also future additions
          */
        assert StringUtils.isNotBlank(theWork.get("workType", "").toString())
        assert StringUtils.isNotBlank(theWork.get("podNumber", "").toString())
        assert theWork.containsKey("state")
        assert theWork.containsKey("command")
        assert StringUtils.isNotBlank(theWork.get("resolvedPodBuildJSON", "").toString())
        return theWork
    }

    // TODO: NPS: Null-check everything that calls this
    public static ArrayList<HashMap> getJobStepsNps(Map theWork) {
        ArrayList<HashMap> toRet = new ArrayList<Tuple>()
        //Tuple<String, String, String> toRet = new Tuple<String, String, String>();
        /* Figure out the jobSteps by parsing value of JobQueue's command DB column */
        try {
            JsonSlurper slurp = new JsonSlurper()
            return (ArrayList<HashMap>)slurp.parseText(theWork.command.toString())
        } catch (Exception ex) {
            // I don't recognize the format of command's value. Go by workType only - ex: DESTROY job
            System.console().println "Failed to parse command=${theWork.command}, fyi State=${theWork.state}, defaulting to single step=${theWork.workType}"
            return null
        }
    }
    //Its actually posting updates to Chat instead, less rework instead of changing this method name in a 100 places
    static boolean postUpdateStatusToTeams(Core aasdk, String message, boolean appendEnvInfo = true, ArrayList<Constants.CHAT_SPACE> chatSpaces = null) {
        boolean toRet = true
        if(null == chatSpaces) {
            chatSpaces = getSpacesForEnv(aasdk)
        }
        String title = getTitleForChatSpaces(aasdk)
        chatSpaces.each {
            toRet &= postMessagesToChat(aasdk, it, title, message)
        }
        return toRet
    }

    static String getEnvUpgradeType(Core aasdk) {
        return aasdk.Config.isEnvRestore() ? "FullRestore" : "BitsOnly"
    }

    static String getEnvironmentString(Core aasdk) {
        if(aasdk.Config.isCDAUpgrade()) {
            return "CDA_ON_CDA"
        } else if(aasdk.Config.isStageUpgrade()) {
            return "Staging"
        } else if(aasdk.Config.isProdUpgrade()) {
            return "Production"
        }
        return ""
    }

    private static boolean postMessageToTeams(Core aasdk, Constants.TEAMS_CHANNEL teamsChannel, String title, String text) {
        boolean toRet = false
        // try {
        //     String targetUrl = teamsChannel.url
        //     HttpBuilder http = new HttpBuilder(targetUrl)
        //     http.request(POST, JSON) {
        //         body = [title: title, text: text]
        //         response.success = {resp, reader ->
        //             toRet = true
        //             aasdk.Log.Trace("postMessageToTeams Status: ${resp.statusLine}")
        //             //aasdk.Log.Trace("postMessageToTeams Text: ${reader.text}") //TODO:: I think teams changed what response they return, not seeing any text in the reader response. This is throwing an error that gets caught by HttpBuilder.
        //         }
        //         response.failure = {resp, reader ->
        //             aasdk.Log.Error("postMessageToTeams Status: ${resp.statusLine}")
        //             //aasdk.Log.Error("postMessageToTeams Text: ${reader.text}")
        //         }
        //     }
        // } catch (Exception ex) {
        //     aasdk.Log.Trace("postUpdateToTeams Exception: ${ex.getMessage()}")
        //     StringWriter sw = new StringWriter()
        //     ex.printStackTrace(new PrintWriter(sw))
        //     aasdk.Log.Trace(sw.toString())
        // }
        return toRet
    }

    private static String getJson(Core aasdk, String title, String text) {
        //save your card format in the string like shown below.
        //you can customise your JSON using the fields provided by google's card V2
        //appending env info here with pod and guid values
        String cardFormat = "{\n" +
                "  \"cards\": [\n" +
                "    {\n" +
                "      \"header\": {\n" +
                "        \"title\": \"${title}\",\n" +
                "        \"subtitle\": \"\"\n" +
                "      },\n" +
                "      \"sections\": [{\n" +
                "          \"widgets\": [\n" +
                "            {\n" +
                "              \"textParagraph\": {\n" +
                "                \"text\": \"${text}\"\n" +
                "              }\n" +
                "            },\n" +
                "            {\n" +
                "              \"textParagraph\": {\n" +
                "                \"text\": \"Pod: ${aasdk.Config.getPodNumber()}\"\n" +
                "              }\n" +
                "            },\n" +
                "            {\n" +
                "              \"textParagraph\": {\n" +
                "                \"text\": \"GUID: ${aasdk.Config.getJobGuid()}\"\n" +
                "              }\n" +
                "            }]}]\n" +
                "    }\n" +
                "  ]\n" +
                "}"
        return cardFormat
    }

    private static boolean postMessagesToChat(Core aasdk, Constants.CHAT_SPACE chatSpace, String title, String text) {
        boolean toRet = false
        String targetUrl = chatSpace.url
        HttpClient httpClient = HttpClientBuilder.create().build()
        try {
            HttpPost request = new HttpPost(targetUrl)
            StringEntity params = new StringEntity(getJson(aasdk, title, text))
            request.setEntity(params)
            HttpResponse resp = httpClient.execute(request)
            aasdk.Log.Info("postMessagesToChat Status: ${resp.statusLine}")
        } catch(Exception ex) {
            aasdk.Log.Trace("postMessagesToChat Exception: ${ex.getMessage()}")
            StringWriter sw = new StringWriter()
            ex.printStackTrace(new PrintWriter(sw))
            aasdk.Log.Trace(sw.toString())
        }
        return toRet
    }

    private static ArrayList<Constants.TEAMS_CHANNEL> getChannelsForEnv(Core aasdk, boolean important = false) {
        ArrayList<Constants.TEAMS_CHANNEL> theChannels = new ArrayList<Constants.TEAMS_CHANNEL>()
        if(aasdk.Config.isCDAUpgrade()) {
            theChannels.add(Constants.TEAMS_CHANNEL.CONTINUOUS_DELIVERY)
        } else if(aasdk.Config.isStageUpgrade()) {
            if(important) {
                theChannels.add(Constants.TEAMS_CHANNEL.STAGING)
            } else {
                theChannels.add(Constants.TEAMS_CHANNEL.STAGE_UPGRADE)
            }
        } else if(aasdk.Config.isProdUpgrade()) {
            theChannels.add(Constants.TEAMS_CHANNEL.PRODUCTION)
        } else {
            theChannels.add(Constants.TEAMS_CHANNEL.NRA_REACHABILITY_TEST)
        }
        return theChannels
    }

    private static ArrayList<Constants.CHAT_SPACE> getSpacesForEnv(Core aasdk, boolean important = false) {
        ArrayList<Constants.CHAT_SPACE> chatSpaces = new ArrayList<Constants.TEAMS_CHANNEL>()
        if(aasdk.Config.isCDAUpgrade()) {
            chatSpaces.add(Constants.CHAT_SPACE.CONTINUOUS_DELIVERY)
        } else if(aasdk.Config.isStageUpgrade()) {
            chatSpaces.add(Constants.CHAT_SPACE.STAGING)
        } else if(aasdk.Config.isProdUpgrade()) {
            chatSpaces.add(Constants.CHAT_SPACE.PRODUCTION)
        } else {
            chatSpaces.add(Constants.CHAT_SPACE.NRA_REACHABILITY_TEST)
        }
        return chatSpaces
    }

    private static String getEnvInfoForChatSpace(Core aasdk) {
        return "\n\nPOD: ${aasdk.Config.getPodNumber()}\nGUID: ${aasdk.Config.getJobGuid()}"
    }

    private static String getTitleForChatSpaces(Core aasdk) {
        String env = getEnvironmentString(aasdk)
        String upgradeType = getEnvUpgradeType(aasdk)
        if(aasdk.Config.isEnvUpgrade()) {
            return "${env} Upgrade: ${upgradeType}"
        } else {
            return "MAYDAY, MAYDAY, MAYDAY!"
        }
    }

    private static Class getClassObjectForNames(String classRoot, String classType, ArrayList<String> classNamesList) {
        Class toRet = null
        try {
            classNamesList.each { oneClassName ->
                try {
                    String fullClassName = "${classRoot}.${classType}.${oneClassName}"
                    m_log.Trace("Checking for class: ${fullClassName}")
                    toRet = Class.forName(fullClassName)
                    if(null != toRet) {
                        return
                    }
                } catch(Exception ex) {
                    m_log.Trace(ex.message)
                }
            }
            return toRet
        } catch(Exception ex) {
            m_log.Trace(ex.message)
        }
        return null
    }

    private static Class getClassObjForName(String classRoot, String classType, String className, boolean stripOrbit = false) {
        Class toRet = null
        try {
            ArrayList<String> classNamesList = new ArrayList<>()
            // Add the original
            // For classes that already end with _orbit it ensures we get the orbit-specific class first
            classNamesList.add(className)

            // We add a sanitized version here
            // This ensures we find a generic class where an orbit-specific instance does not exist *but* the classname provided ends with _orbit
            if(stripOrbit) {
                Pattern p = Pattern.compile('_orbit$', Pattern.CASE_INSENSITIVE)
                Matcher m = p.matcher(className)
                // The provided classname ends with _orbit, so add the generic classname to the search list
                if(m.matches()) {
                    String alteredClassName = m.replaceAll("")
                    m_log.Trace("We will also check for classname: ${alteredClassName}")
                    classNamesList.add(alteredClassName)
                }
            }

            toRet = getClassObjectForNames(classRoot, classType, classNamesList)
        } catch(Exception ex) {
            m_log.Trace(ex.message)
        }
        return toRet
    }

    static boolean checkIfProvFailure(String jqmFqdn, String jobGuid){
        Boolean result = false
        m_log.Trace("Requesting job payload for jobGuid:${jobGuid} from Jqm:${jqmFqdn}")
        def steps = getJqmData(jqmFqdn, "JobQueueStep", "findByJobGuid", ["jobGuid": jobGuid])
        if(steps != null){
            steps.each { step ->
                if(step.getAt("name") == "BUILD_CTRL" || step.getAt("name") == "NPS_PROV"){
                    if(step.getAt("exitCode") > 0 ){
                        m_log.Trace("checkIfProvFailure() - found there was a provisioning failure so no AWS resources were created")
                        result = true
                        return
                    } else{
                        m_log.Trace("checkIfProvFailure() - found there were no provisioning failures")
                    }
                }
            }
        }
        return result
    }

    static Class getClassForAppServer(String appServerName, boolean stripOrbit = true, String classRoot = m_classRoot) {
        return getClassObjForName(classRoot, "appservers", appServerName, stripOrbit)
    }

    static Class getClassForApplication(String applicationName, boolean stripOrbit = true, String classRoot = m_classRoot) {
        return getClassObjForName(classRoot, "applications", applicationName, stripOrbit)
    }

    static Class getClassForBackendService(String backendServiceName, boolean stripOrbit = true, String classRoot = m_classRoot) {
        return getClassObjForName(classRoot, "backendservices", backendServiceName, stripOrbit)
    }

    static Class getClassForEnvironment(String envName, boolean stripOrbit = false, String classRoot = m_classRoot) {
        return getClassObjForName(classRoot, "environment", envName, stripOrbit)
    }

    static Class getClassForEnvironment(Constants.POD_TYPE podType, boolean stripOrbit = false, String classRoot = m_classRoot) {
        return getClassForEnvironment(podType.id, stripOrbit, classRoot)
    }

    static Class getClassForExtension(String extensionName, boolean stripOrbit = true, String classRoot = m_classRoot) {
        return getClassObjForName(classRoot, "extensions", extensionName, stripOrbit)
    }

    static Class getClassForPackage(String packageName, boolean stripOrbit = true, String classRoot = m_classRoot) {
        return getClassObjForName(classRoot, "packages", packageName, stripOrbit)
    }

    static fatalOnDenyName(String checkMe, String nameType = "machine") {
        if(!StringUtils.isEmpty(checkMe)) {
            if(Constants.podPrefixDenyList.any {checkMe.toUpperCase().startsWith(it)}) {
                String errMsg = "Cannot delete ${checkMe} ${nameType} because it starts with ${Constants.podPrefixDenyList}"
                m_log.Error(errMsg)
                m_log.Fatal(Constants.FATAL_MESSAGE.POD_TEARDOWN, errMsg)
            }
        }
    }

    static void cmdAgentSendEventsThreaded(ArrayList<Machine> theMachs, boolean async = true) {
        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        // Nudge MA to send events on machines with no new events
        m_log.Trace("cmdAgentSendEventsThreaded " + theMachs.collect{it.getName()}.toListString())
        theMachs.each { machine ->
            Thread oneThread = Thread.start(machine.getName(), {
                try {
                    machine.cmdAgentSendEvents(async)
                } catch(Exception ex) {
                    m_log.Error("Exception from cmdAgentSendEvents()", ex)
                } finally {
                    m_log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }

        myThreads.each {
            it.join()
        }
    }

    static void cmdAgentCollectPropertiesThreaded(ArrayList<Machine> theMachs, boolean async = true) {
        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        m_log.Trace("cmdAgentCollectPropertiesThreaded " + theMachs.collect{it.getName()}.toListString())
        theMachs.each { machine ->
            Thread oneThread = Thread.start(machine.getName(), {
                try {
                    machine.cmdAgentCollectProperties(async)
                } catch(Exception ex) {
                    m_log.Error("Exception from cmdAgentCollectProperties()", ex)
                } finally {
                    m_log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }

        myThreads.each {
            it.join()
        }
    }

    static boolean safeDeleteDir(File file) {
        File[] contents = file.listFiles()
        if (contents != null) {
            for (File f : contents) {
                if (!Files.isSymbolicLink(f.toPath())) {
                    safeDeleteDir(f)
                }
            }
        }
        return file.delete()
    }

    static boolean safeDeleteDir(String dirName) {
        return safeDeleteDir(new File(dirName))
    }

    //Retrieve the local machine's arp results in a form that lets us translate from mac address to ip address
    static HashMap<String, String> getArpMap() {
        HashMap<String, String> mac2ip = new HashMap<String, String>()
        String mac
        String ip
        String line
        try {
            Process p = Runtime.getRuntime().exec("arp -a")
            p.waitFor()
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()))
            int linesProcessed = 0
            while((line = reader.readLine()) != null) {
                if(linesProcessed++ > 2) {
                    String[] arpLine = line.split("\\s+")
                    if(arpLine.length >= 3) {
                        mac = arpLine[2]
                        mac = mac.toUpperCase()
                        mac = mac.replace('-', ':')
                        ip = arpLine[1]
                        mac2ip.put(mac, ip)
                    }
                }
            }
            reader.close()
        } catch (Exception e) {
            e.printStackTrace()
            m_log.Log.Error("Error parsing ARP results")
            mac2ip=null
        }
        return mac2ip
    }

    static boolean executeSQLQuery(Machine dbMachine, Credential dbCreds, String sqlPath, String dbName = "master", int timeOut = 600){
        String command = "sqlcmd -S  ${dbMachine.name} -U ${dbCreds.getUsername()} -d ${dbName} -P ${dbCreds.getPassword()} -i \"${sqlPath}\""
        m_log.Info("running sqlscript  ${command}")
        AResult res = dbMachine.execute(command, timeOut, true)
        if((res.getExitCode() != 0) || (res.result.toString().contains("terminating abnormally"))) {
            m_log.Error("Running sqlscript ${sqlPath} has failed with ${res.stdOut} and ${res.stdErr}")
            return false
        } else {
            m_log.Info("Running sqlscript ${sqlPath} has succeeded with ${res.stdOut} and ${res.stdErr}")
        }
        return true
    }

    static Map epoDatabaseTableQueryWithResults(Core aasdk, String epoTable, String column, String whereClause) {
        try {
            Credential dbCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
            Machine dbMachine = null
            Machine epoMachine = null

            ArrayList<Machine> dbMachines = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.DATABASE)
            ArrayList<Machine> epoMachines = OSLayer.getMachinesByRole(Constants.ROLE_TYPE.EPO)
            if (dbMachines!=null && dbMachines.size()==1 && epoMachines!=null && epoMachines.size()==1) {
                dbMachine = dbMachines[0]
                epoMachine = epoMachines[0]
            }

            if (dbMachine!=null && epoMachine!=null && dbCreds!=null) {
                MicrosoftSQL sqlTunnel = new MicrosoftSQL(aasdk.Log, dbMachine.getIPAddress(), "master", dbCreds.getUsername(), dbCreds.getPassword())
                if (sqlTunnel!=null) {
                    String sqlQuery = "SELECT [${column}] FROM [${EPO.getEpoDatabaseName(epoMachine)}].${epoTable}"
                    if(whereClause != null){
                        sqlQuery += " WHERE ${whereClause}"
                    }
                    return sqlTunnel.executeQuery(sqlQuery,column)
                }
            }
        } catch (Exception e) {
            aasdk.Log.Error("Exception querying ePO database table '${epoTable}' for column '${column}' using where clause '${whereClause}'", e)
        }

        return null
    }

    static Map dbQueryWithResults(Logger log, String query, String dbMachine, String db, String username, String password, String column = null) {
        m_log.Info("dbQueryWithResults: SQL query: ${query} - on ${dbMachine} using db ${db} with user ${username}. Column = ${column}")
        try {
            if (query != null && dbMachine != null && username != null && password != null) {
                MicrosoftSQL sqlTunnel = new MicrosoftSQL(log, dbMachine, db, username, password)
                if (sqlTunnel != null) {
                    return sqlTunnel.executeQuery(query, column)
                }
            }
        } catch (Exception e) {
            log.Error("Exception querying database '${db}' on '${dbMachine}' using query '${query}'", e)
        }

        return null
    }


}
