package com.mcafee.mis.aasdk.common.result

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants

/**
 * Result class for ExecutorServiceHelper.groovy to keep track of results of each thread's execution
 */
class ThreadsResult extends ResultBase {
    Map<Object, AResult> resultForAllThreads
    List<Object> successfulThreads
    List<Object> failedThreads

    ThreadsResult(){
        resultForAllThreads = new HashMap<>()
        successfulThreads = new ArrayList<>()
        failedThreads = new ArrayList<>()
        this.success = true
    }

    Map<Object, AResult> getThreadResults() {
        return resultForAllThreads
    }

    AResult getThreadResultForObject(Object key) {
        if(resultForAllThreads.containsKey(key)) {
            return resultForAllThreads.get(key)
        } else {
            return new AResult(Constants.RESULT_TYPE.ERROR, "Object ${key.toString()} not found!", null)
        }
    }

    void addThreadResult(Object key, Constants.RESULT_TYPE resultType, String message, Object result) {
        AResult thisResult = new AResult(resultType, message, result)
        resultForAllThreads.put(key, thisResult)
        updateOverallResult(key, thisResult)
    }

    void addThreadResult(Object key, AResult result) {
        resultForAllThreads.put(key, result)
        updateOverallResult(key, result)
    }

    void updateOverallResult(Object key, AResult result) {
        if(result.success) {
            this.success &= true
            successfulThreads.add(key)
        } else {
            this.success &= false
            failedThreads.add(key)
        }
    }

    List<Object> getSuccessfulThreads(){
        return successfulThreads
    }

    List<Object> getFailedThreads() {
        return failedThreads
    }

    String toString() {
        return this.success.toString()
    }

}