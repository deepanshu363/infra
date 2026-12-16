package com.mcafee.mis.aasdk.sdk.v1.Job

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import groovyx.net.http.HTTPBuilder
import org.apache.http.entity.mime.MultipartEntity
import org.apache.http.entity.mime.content.FileBody
import org.mortbay.jetty.HttpStatus
import org.apache.http.entity.mime.HttpMultipartMode
import org.apache.http.entity.mime.content.StringBody

import static groovyx.net.http.Method.POST

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Post Results to the ePortal database
 * @version 1
 */
class PostResults extends AASDKHttpServlet {
    /**
     * POST /Job/PostResults
     *
     * @example http://localhost:7071/v1/Job/PostResults
     * POST data = {"resultsFiles": ["C:\\file1.mxl", "C:\\file2.xml"]}
     *
     * @params data {
     * "resultsFiles":{ "C:\results\myresult1.xml", "C:\resutls\myresults2.xml" }, -- full path to all resutls files
     * "params":[
     * "testSuiteType":"MyTestSuite", -- Defaults to ExecuteCommand from .json minus the .py
     * "testResultXMLType":"XUNIT", -- Defaults to XUNIT
     * "testResultPath":"C:\tmp\tests.xml", -- Optional
     * "testSuiteLog":"C:\tmp\log.txt", -- Optional
     * "additionalTestExecutionData":{Object}, -- Optional
     * "additionalTestData":{Object} -- Optional ]
     * }
     *
     * @return boolean
     * @return 200 400(Bad Parameters) 404(Unable to locate results DB) 500(Invalid Results)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status
        int parentStatus = 200

        ArrayList<String> resultsFiles
        Map params = [:]

        boolean result = false

        JsonSlurper jsonSlurper = new JsonSlurper()
        String requestBody = AASDKService.getRequestBody(req.getInputStream())
        AASDKService.getAASDK().Log.Info("requestBody: ${requestBody}")
        def data = jsonSlurper.parseText(requestBody)

        if (null == data.resultsFiles) {
            AASDKService.getAASDK().Log.Info("data.resultsFile is null")
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            resultsFiles = (ArrayList<String>)data.resultsFiles
            if (null != data.params) {
                params = data.params
            }
            Core aasdk = AASDKService.getAASDK()
            String resultsURL = "${aasdk.Config.getResultsURL()}/Services/Metrics/Results/CDA/Run/AddXMLResults"
            status = PostTestResults(AASDKService.getAASDK(), resultsFiles, params, resultsURL)
            if (resultsURL.contains("CDAJMS")) {
                /*************************************************************
                 * This section allows for the uploading of results from a
                 * child pod to theparent CDA on CDA environment that created
                 * the pod.
                 *
                 * parentPodNum is calculated to be used to call AASDK APIs on
                 * the CDA on CDA controller.
                 */
                String parentPodNum = resultsURL.replace("http://", "")
                parentPodNum = parentPodNum.split("\\\\")[0].split('\\.')[0].substring(0, 3)

                // Call XXXCTRL.GetJobId for GUID
                String parentGuid = ""
                def get = new URL("http://${parentPodNum}CTRL:7071/v1/Job/GetJobId").openConnection()
                def getRC = get.getResponseCode()
                if(getRC.equals(200)) {
                    parentGuid = get.getInputStream().getText()
                } else {
                    parentGuid = null
                }

                // Call XXXCTRL.GetResultsUrl + /Services/Metrics/Results/CDA/Run/AddXMLResults
                get = new URL("http://${parentPodNum}CTRL:7071/v1/Job/GetResultsUrl").openConnection()
                getRC = get.getResponseCode()
                if(getRC.equals(200)) {
                    resultsURL = get.getInputStream().getText() + "/Services/Metrics/Results/CDA/Run/AddXMLResults"
                } else {
                    resultsURL = null
                }

                if ( parentGuid != null && resultsURL != null ) {
                    // Add Pod Number to the params
                    def dict = ["Pod Number":AASDKService.getAASDK().Config.getPodNumber()]
                    params.put("additionalTestExecutionData",dict)

                    // Call PostTestResults with new Info
                    parentStatus = PostTestResults(AASDKService.getAASDK(), resultsFiles, params, resultsURL, parentGuid)
                }
            }
        }

        AASDKService.getAASDK().Log.Info("status = ${status}")
        if (status == HttpStatus.ORDINAL_200_OK && parentStatus == HttpStatus.ORDINAL_200_OK) {
            result = true
            AASDKService.getAASDK().Log.Info("result: true")
        } else if (status == HttpStatus.ORDINAL_200_OK && parentStatus != HttpStatus.ORDINAL_200_OK) {
            result = false
            AASDKService.getAASDK().Log.Info("result: false, failed to upload to parent")
        } else {
            AASDKService.getAASDK().Log.Info("result: false")
        }

        JsonBuilder json = new JsonBuilder(result)

        resp.setContentType("application/json")
        resp.setStatus(status)
        AASDKService.getAASDK().Log.Info("result = ${result.toString()}")
        resp.getWriter().print(json.toPrettyString())
    }

    @SuppressWarnings("GrDeprecatedAPIUsage")
    protected static int TryPost(Core aasdk, def mapParams, String resultsFile, String resultsURL) {
        int status = 500
        try {
            def http = new HTTPBuilder(resultsURL)
            Credential credential = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.VSPHERE)
            http.auth.ntlm(credential.username, credential.password, "", credential.domain)

            aasdk.Log.Info("Posting Results to: ${resultsURL}")
            aasdk.Log.Debug(new JsonBuilder(mapParams))
            http.request(POST) {req ->
                requestContentType = "multipart/form-data"

                MultipartEntity mpEntity = new MultipartEntity(HttpMultipartMode.BROWSER_COMPATIBLE)
                String paramString = new JsonBuilder(mapParams).toString()
                mpEntity.addPart("params", new StringBody(paramString))
                aasdk.Log.Info("paramString: ${paramString}")

                File currentFile = new File(resultsFile)
                if(currentFile.isFile()) {
                    aasdk.Log.Info("currentFile: ${currentFile.absolutePath}")
                    mpEntity.addPart("${currentFile.name}", new FileBody(currentFile))
                }

                req.setEntity(mpEntity)

                response.failure = {resp, reader ->
                    aasdk.Log.Info(resp.statusLine.toString())
                    status = resp.statusLine.statusCode
                }

                response.success = {resp ->
                    aasdk.Log.Info(resp.statusLine.toString())
                    status = resp.statusLine.statusCode
                }

            }
        } catch(Exception ex) {
            aasdk.Log.Error(ex.message.toString())
            aasdk.Log.Error(ex.stackTrace.toString())
        }
        return status
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Job.PostResults
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @params ArrayList<String> resultsFiles
     * @param resultsURL - URL to the ePortal site
     * @params Map params {
     * "resultsFiles":{ "C:\results\myresult1.xml", "C:\resutls\myresults2.xml" }, -- full path to all resutls files
     * "params":[
     * "testSuiteType":"MyTestSuite", -- Defaults to ExecuteCommand from .json minus the .py
     * "testResultXMLType":"XUNIT", -- Defaults to XUNIT
     * "testResultPath":"C:\tmp\tests.xml", -- Optional
     * "testSuiteLog":"C:\tmp\log.txt", -- Optional
     * "additionalTestExecutionData":{Object}, -- Optional
     * "additionalTestData":{Object} -- Optional }
     * ]
     *
     * @return int http response code
     */
    static int PostTestResults(Core aasdk, ArrayList<String> resultsFiles, Map params, String resultsURL = null, String overrideGuid = null) {
        aasdk.Log.Info("resultsURL: ${resultsURL}")
        int status = 200
        Map mapParams = params

        // make sure we have a jobGuid and testSuiteType
        if (null != overrideGuid) {
            mapParams['jobGuid'] = overrideGuid
        } else if(null == mapParams['jobGuid']) {
            mapParams['jobGuid'] = aasdk.Config.getJobGuid()
        }

        if (null == resultsURL) {
            resultsURL = "${aasdk.Config.getResultsURL()}/Services/Metrics/Results/CDA/Run/AddXMLResults"
        }


        if(null == mapParams['testSuiteType']) {
            if (null == aasdk.Config.getTestWrapper() || aasdk.Config.getTestWrapper().size() == 0) {
                mapParams['testSuiteType'] = "Lease"
            } else {
                mapParams['testSuiteType'] = aasdk.Config.getTestWrapper().join(',').replace(".py","")
                //mapParams['testSuiteType'] = aasdk.Config.getTestWrapper().replace(".py", "")
            }
        }
        aasdk.Log.Info("mapParams: ${mapParams.toString()}")
        resultsFiles.each { resultsFile ->
            int tries = 0
            int currentStatus = 500
            while (tries <= 3 && currentStatus != 200) {
                currentStatus = TryPost(aasdk, mapParams, resultsFile, resultsURL)
                if (currentStatus != 200) {
                    aasdk.Log.Warn("Failed to post results retry: ${tries}")
                    tries++
                    Thread.sleep(Constants.minutesToMilliseconds(1))
                }
            }

            if (currentStatus != 200) {
                status = currentStatus
            }
        }

        aasdk.Log.Info("status: ${status}")
        return status
    }
}