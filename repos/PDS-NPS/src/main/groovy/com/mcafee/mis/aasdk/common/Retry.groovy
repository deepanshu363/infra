package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.common.result.RResult

/**
 * Helper for wrapper retries up in a closure
 */
class Retry {
    public static RResult retry(int attempts = 3, boolean failNull = false, boolean failFalse = false, Closure body) {
        int tries = 0
        RResult result = new RResult()
        while(tries++ < attempts) {
            try {
                result.result = body.call()
                if (failNull && null == result.result) {
                    throw new Exception("Result was 'null' trying again")
                }
                if (failFalse && !result.result) {
                    throw new Exception("Result was 'false' trying again")
                }
                result.success = true
                result.message = "Succeeded after ${tries - 1} tries"
                return result
            } catch(e) {
                result.Exceptions.add(e)
            }
        }
        result.success = false
        result.message = "Failed after ${tries - 1} tries"
        result.result = null
        return result
    }
}
