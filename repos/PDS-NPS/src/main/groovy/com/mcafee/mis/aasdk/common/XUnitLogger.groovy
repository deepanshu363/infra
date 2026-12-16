package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.XUnitResult.XRESULT_TYPE
import com.mcafee.mis.aasdk.sdk.v1.Job.PostResults
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import groovy.xml.MarkupBuilder
import org.apache.commons.lang.StringUtils

import java.util.concurrent.ConcurrentHashMap

/**
 * Class for logging AASDK actions in an xunit xml file
 */
class XUnitLogger {

    private static String outputFilePath
    private static final synchronized ConcurrentHashMap<String, ArrayList<XUnitResult>> results = new ConcurrentHashMap<String, ArrayList<XUnitResult>>()
    private static String singleTestSuite

    XUnitLogger(String outputDir, String testSuite = null) {
        outputFilePath = outputDir
        if(testSuite != null) {
            singleTestSuite = testSuite
            if(null == results[singleTestSuite]) {
                results[singleTestSuite] = new ArrayList<XUnitResult>()
            }
        }
    }

    static void addTest(String testName) {
        addOrGetResult(testName)
    }

    static void startTest(String testName) {
        XUnitResult xRes = addOrGetResult(testName)
        xRes.startTime = System.currentTimeMillis()
    }

    static void ignoreTest(String testName, String message = "", AppLayerItem ali = null) {
        stopTest(testName, XRESULT_TYPE.NONE, message, ali)
    }

    static void passTest(String testName, String message = "", AppLayerItem ali = null) {
        stopTest(testName, XRESULT_TYPE.PASSED, message, ali)
    }

    static void failTest(String testName, String message = "", AppLayerItem ali = null) {
        stopTest(testName, XRESULT_TYPE.FAILED, message, ali)
    }

    static void skipTest(String testName, String message = "", AppLayerItem ali = null) {
        stopTest(testName, XRESULT_TYPE.SKIPPED, message, ali)
    }

    static void errorTest(String testName, String message = "") {
        stopTest(testName, XRESULT_TYPE.ERRORED, message)
    }

    static void stopTest(String testName, boolean passed) {
        XUnitResult xRes = addOrGetResult(testName)
        xRes.endTime = System.currentTimeMillis()
        xRes.testTime = (xRes.endTime - xRes.startTime) / 1000.0
        if(passed) {
            xRes.resultType = XRESULT_TYPE.PASSED
        } else {
            xRes.resultType = XRESULT_TYPE.FAILED
        }
    }

    static void stopTest(String testName, XRESULT_TYPE resType, String message = "", AppLayerItem appLayerItem = null, ArrayList<String> successfulMachines = null, ArrayList<String> failedMachines = null) {
        XUnitResult xRes = addOrGetResult(testName)

        xRes.endTime = System.currentTimeMillis()
        xRes.testTime = (xRes.endTime - xRes.startTime) / 1000.0
        xRes.resultType = resType
        xRes.testMessage = message

        if(null != appLayerItem) {
            xRes.productAttributes = appLayerItem.attrs
            xRes.deploymentType = appLayerItem.deploymentType
            xRes.artifactName = appLayerItem.artifactId
            xRes.artifactVersion = appLayerItem.artifactVersion
            xRes.productName = appLayerItem.name
            xRes.productVersion = appLayerItem.getProductVersion()
            xRes.productBuild = appLayerItem.getProductBuild()
        }

        if(null != successfulMachines) {
            xRes.successfulTargets = successfulMachines
        }
        if(null != failedMachines) {
            xRes.failedTargets = failedMachines
        }
    }

    private static XUnitResult addOrGetResult(String testName) {
        XUnitResult xRes
        synchronized(results) {
            xRes = results[singleTestSuite].find {it.testName == testName}
            if(null == xRes) {
                xRes = new XUnitResult(testName)
                results[singleTestSuite].add(xRes)
            }
        }
        return xRes

    }

    /* Returns null if the test was not found */
    static XUnitResult getResult(String testName) {
        XUnitResult xRes
        synchronized(results) {
            xRes = results[singleTestSuite].find {it.testName == testName}
        }
        return xRes
    }

    static void addResult(String testsuite, XUnitResult result) {
        synchronized(results) {
            if(null != results[testsuite]) {
                results[testsuite].add(result)
            } else {
                results[testsuite] = new ArrayList<XUnitResult>()
                results[testsuite].add(result)
            }
        }
    }

    private static int getCounts(String suite, XRESULT_TYPE type) {
        int count = 0
        results[suite].each {
            if (it.resultType == type || type == XRESULT_TYPE.RAN) {
                count++
            }
        }
        return count
    }

    private static double getTime(String suite) {
        double time = 0
        boolean skipAddingToNotes = false
        results[suite].each {
            skipAddingToNotes = it.resultType == XRESULT_TYPE.NONE || it.resultType == XRESULT_TYPE.SKIPPED
            if(0.0d == it.startTime) {
                it.startTime = System.currentTimeMillis()
                if(!skipAddingToNotes) {
                    it.internalNotes.add("StartTimeWasNotSet")
                }
            }
            if(0.0d == it.endTime) {
                it.endTime = System.currentTimeMillis()
                if(!skipAddingToNotes) {
                    it.internalNotes.add("EndTimeWasNotSet")
                }
            }
            if(0.0d == it.testTime || it.internalNotes.size() > 0) {
                it.testTime = (it.endTime - it.startTime) / 1000.0
                if(!skipAddingToNotes){
                    it.internalNotes.add("TestTimeWasNotSet")
                }
            }
            if(it.testTime < 0) {
                it.testTime == 0.0d
                if(!skipAddingToNotes) {
                    it.internalNotes.add("TestTimeWasNegative")
                }
            }
            time = time + it.testTime
        }
        return time
    }

    static void postResults(Core aasdk, String suiteType = null) {
        ArrayList<String> files = new ArrayList<String>()
        Map params = [:]
        if(StringUtils.isEmpty(suiteType) && !StringUtils.isEmpty(singleTestSuite)) {
            suiteType = singleTestSuite
        }
        params['testSuiteType'] = suiteType

        results.each { suite ->
            if (new File(Config.joinPaths(outputFilePath, "${suite.key}.xml")).exists()) {
                files.add(Config.joinPaths(outputFilePath, "${suite.key}.xml"))
            }
            if (new File(Config.joinPaths(outputFilePath, "${suite.key}.json")).exists()) {
                if (null == params["additionalTestData"])
                    params["additionalTestData"] = [:]

                def additionalData = new JsonSlurper().parseText(new File(Config.joinPaths(outputFilePath, "${suite.key}.json")).text)
                additionalData['params']['additionalTestData'].each {
                    params["additionalTestData"][it.key.toString()] = it.value
                }
            }
        }

        PostResults.PostTestResults(aasdk, files, params)
    }

    static void writeResults() {
        if(!new File(outputFilePath).exists()) {
            new File(outputFilePath).mkdirs()
        }

        results.each { suite ->
            if (new File(Config.joinPaths(outputFilePath, "${suite.key}.xml")).exists()) {
                new File(Config.joinPaths(outputFilePath, "${suite.key}.xml")).delete()
            }
            if (new File(Config.joinPaths(outputFilePath, "${suite.key}.json")).exists()) {
                new File(Config.joinPaths(outputFilePath, "${suite.key}.json")).delete()
            }
            StringWriter outputString = new StringWriter()
            MarkupBuilder resultsBuilder = new MarkupBuilder(outputString)
            File outputFile = new File(Config.joinPaths(outputFilePath, "${suite.key}.xml"))
            File additionalDataFile = new File(Config.joinPaths(outputFilePath, "${suite.key}.json"))
            Map additionalData = [:]

            resultsBuilder.testsuite('errors': "${getCounts(suite.key, XRESULT_TYPE.ERRORED)}", 'failures': "${getCounts(suite.key, XRESULT_TYPE.FAILED)}", 'name': suite.key, 'skipped': "${getCounts(suite.key, XRESULT_TYPE.SKIPPED)}", 'tests': "${getCounts(suite.key, XRESULT_TYPE.RAN)}", 'time': "${getTime(suite.key)}") {
                suite.value.each { test ->
                    if ("" != test.productVersion && null != test.productVersion) {
                        additionalData["${test.testName}"] = ['productName': test.productName, 'productVersion': test.productVersion, 'productBuild': test.productBuild, 'artifactName': test.artifactName, 'artifactVersion': test.artifactVersion, 'attributes': test.productAttributes, 'successfulTargets': test.successfulTargets, 'failedTargets': test.failedTargets, 'deploymentType': test.deploymentType]
                    }

                    testcase('classname': suite.key, 'name': "${test.testName}", 'status': test.resultType.toString(), 'time': test.testTime, 'internalnotes': test.internalNotes.join(","), 'message': test.testMessage) {
                        if (test.resultType == XRESULT_TYPE.SKIPPED) {
                            skipped()
                        } else if (test.resultType == XRESULT_TYPE.FAILED) {
                            //ePortal seems to need the type sent in
                            failure('message': test.testMessage, 'type': "")
                        }
                    }
                }
            }
            outputFile << outputString.toString()
            if (additionalData.size() > 0) {
                JsonBuilder json = new JsonBuilder(["params": ["additionalTestData": additionalData]])
                additionalDataFile << json.toPrettyString()
            }
        }
    }
}
