package com.mcafee.mis.aasdk.sdk.v1.Test

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.test.TestResult
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Run a single groovy test for AASDK
 */
public class RunTest extends AASDKHttpServlet {
    /**
     * POST /Test/RunTest
     *
     * @param testClass - The name of the class that contains the test to run
     * @param testName - The name of the test to run
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        TestResult result
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String testClass = AASDKService.getStringParam(params, "testClass", null)
        String testName = AASDKService.getStringParam(params, "testName", null)

        if(null != testClass && null != testName) {
            result = RunNamedTest(AASDKService.AASDK, testClass, testName)
        } else {
            resp.setStatus(HttpStatus.ORDINAL_400_Bad_Request)
            result = null
        }

        JsonBuilder json = new JsonBuilder(result)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Test.RunNamedTest
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param testClass - The name of the class containing the test
     * @param testName -  The name of the test to run
     *
     * @return com.mcafee.mis.aasdk.test.TestResult
     */
    public TestResult RunNamedTest(Core aasdk, String testClass, String testName) {

        if (!testClass.contains("com.mcafee.mis.aasdk.test.")) {
            testClass = "com.mcafee.mis.aasdk.test.${testClass}"
        }

        def testClassInstance = this.class.classLoader.loadClass(testClass)?.newInstance(aasdk)
        return testClassInstance.RunTest(testName)
    }
}