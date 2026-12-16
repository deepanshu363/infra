package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.os.Machine

/**
 * Class for storing xunit type results
 */
class XUnitResult {
    XRESULT_TYPE resultType
    String testName
    String testMessage
    double startTime
    double endTime
    double testTime
    String productName
    String artifactName
    String productVersion
    String productBuild
    String artifactVersion
    ArrayList<String> productAttributes
    ArrayList<String> successfulTargets
    ArrayList<String> failedTargets
    Constants.DEPLOYMENT_TYPE deploymentType
    ArrayList<String> internalNotes = new ArrayList<String>()

    XUnitResult(String test) {
        testName = test
        resultType = XRESULT_TYPE.NONE
    }

    @Deprecated
    XUnitResult(String test, XRESULT_TYPE result, String message, String version, long time) {
        testName = test
        resultType = result
        testMessage = message
        productVersion = version
        testTime = time / 1000.0
    }

    XUnitResult(String test, XRESULT_TYPE result, String message, long time, AppLayerItem appLayerItem, ArrayList<String> successfulMachines, ArrayList<String> failedMachines) {
        testName = test
        resultType = result
        testMessage = message
        testTime = time / 1000.0
        productAttributes = appLayerItem.attrs
        deploymentType = appLayerItem.deploymentType
        successfulTargets = successfulMachines
        failedTargets = failedMachines
        artifactName = appLayerItem.artifactId
        artifactVersion = appLayerItem.artifactVersion
        productName = appLayerItem.name
        productVersion = appLayerItem.getProductVersion()
        productBuild = appLayerItem.getProductBuild()
    }

    static enum XRESULT_TYPE {
        PASSED('PASSED', 'passed'),
        FAILED('FAILED', 'failed'),
        SKIPPED('SKIPPED', 'skipped'),
        ERRORED('ERRORED', 'errored'),
        NONE('NONE', 'none'),
        RAN('RAN', 'ran')

        final String id
        final String desc
        static final Map map

        static {
            map = [:] as TreeMap
            values().each{ provisionType ->
                map.put(provisionType.id, provisionType)
            }
        }

        private XRESULT_TYPE(String id, String desc) {
            this.id = id
            this.desc = desc
        }
    }
}


