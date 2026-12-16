package com.mcafee.mis.aasdk.common.result

import groovy.transform.ToString

/**
 * Result base class for passing around more detailed results
 */
@ToString
class ResultBase {
    String message
    boolean success
    Object result

    ResultBase(boolean succeeded, String message, Object result) {
        this.success = succeeded
        this.message = message
        this.result = result
    }

    ResultBase() {
        message = null
        success = false
        result = null
    }
}
