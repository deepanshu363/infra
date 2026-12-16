package com.mcafee.mis.aasdk.common.result

/**
 * Result class for the Retry.groovy helper
 */
class RResult extends ResultBase {

    ArrayList<Exception> Exceptions

    RResult(boolean succeeded, String message, Object result) {
        super(succeeded, message, result)
        Exceptions = new ArrayList<Exception>()
    }

    RResult() {
        super()
        Exceptions = new ArrayList<Exception>()
    }
}
