package com.mcafee.mis.aasdk.test

/**
 * Object to store test result and message for AASDK groovy tests
 */
public class TestResult {
    boolean Result
    String Message

    TestResult(String message, boolean result) {
        Message = message
        Result = result
    }
}
