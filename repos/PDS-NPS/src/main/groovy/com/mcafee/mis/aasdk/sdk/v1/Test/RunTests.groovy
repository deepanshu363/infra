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
 * Run all of the tests in a given class
 */
class RunTests extends AASDKHttpServlet {
    /**
     * POST /Test/RunTest
     *
     * @param testClass - The name of the class that contains the test to run
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        Map<String, TestResult> result
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String testClass = AASDKService.getStringParam(params, "testClass", null)
        if(null != testClass) {
            result = RunTestsForClass(AASDKService.AASDK, testClass)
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
     *
     * @return com.mcafee.mis.aasdk.test.TestResult
     */
    public Map<String, TestResult> RunTestsForClass(Core aasdk, String testClass) {

        if (!testClass.contains("com.mcafee.mis.aasdk.test.")) {
            testClass = "com.mcafee.mis.aasdk.test.${testClass}"
        }

        def testClassInstance = this.class.classLoader.loadClass(testClass)?.newInstance(aasdk)
        return testClassInstance.RunTests()
    }
}
