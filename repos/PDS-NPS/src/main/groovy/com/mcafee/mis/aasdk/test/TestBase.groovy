package com.mcafee.mis.aasdk.test

import com.mcafee.mis.aasdk.common.Core
import java.lang.annotation.Annotation

/**
 * Base class for groovy AASDK tests
 */
@SuppressWarnings("GroovyUnusedDeclaration")
public class TestBase {

    boolean reloadProps = true
    Core AASDK
    Map<String, TestResult> resultMap = [:]
    int failures
    String originalProps

    TestBase(Core aasdk) {
        AASDK = aasdk
        failures = 0
        originalProps = AASDK.Config.getPropertiesFile()
    }

    protected loadPropsFile(String propsFile) {
        AASDK.Config.loadPropsFile(propsFile)
    }

    public void printResults() {
        AASDK.Log.Info("-----------------------------------------------------------------")
        AASDK.Log.Info("${this.class.simpleName} Test Results:")
        resultMap.each {
            AASDK.Log.Info("${it.key}: ${it.value.Result}")
        }
        AASDK.Log.Info("-----------------------------------------------------------------")
    }

    public void summarizeResults() {
        Map<String, Long> appLayerNumbers = [:]
        appLayerNumbers["pass"] = 0
        appLayerNumbers["fail"] = 0
        resultMap.each {
            if (it.value.Result) {
                appLayerNumbers["pass"]++
            } else {
                appLayerNumbers["fail"]++
                failures++
            }
        }
        AASDK.Log.Info("${this.class.simpleName} Pass: ${appLayerNumbers["pass"]} Fail: ${appLayerNumbers["fail"]}")
    }

    public Map<String, TestResult> RunTests() {
        resultMap = [:]

        this.getClass().getDeclaredMethods().each {
            Annotation[] annotations = it.getAnnotations()
            boolean isTest = false

            annotations.each { if ("org.junit.jupiter.api.Test" == it.annotationType().name) { isTest = true } }

            if(isTest) {
                resultMap[it.name] = RunTest(it.name)
            }
        }

        if (reloadProps) {
            loadPropsFile(originalProps)
        }
        return resultMap
    }

    public TestResult RunTest(String testName) {
        AASDK.Log.Info("Running Test: ${testName}")
        try {
            this."$testName"()
            AASDK.Log.Info("Passed: ${testName}")
            return new TestResult("$testName: Passed", true)
        } catch(AssertionError ex) {
            AASDK.Log.Error("Failed: ${testName} ${ex.getMessage()}")
            AASDK.Log.Info("RunTest(): " + ex.toString())
            return new TestResult("$testName: " + ex.getMessage(), false)
        }
    }
}
