package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.common.result.ThreadsResult

import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class ExecutorServiceHelper {
    // Creates a thread to perform the task passed in the closure for every object in iterateThisList
    ArrayList<Object> iterateThisList
    // mapOfArgs is a map that can contain any value you wish to pass for use in the code within the closure
    Map<String, Object> mapOfArgs
    ExecutorService threadPool
    static Core m_aasdk

    ExecutorServiceHelper(Core aasdk, List<Object> list, Map<String, Object> aMap) {
        m_aasdk = aasdk
        iterateThisList = list
        mapOfArgs = aMap
        threadPool = Executors.newFixedThreadPool(list.size())
    }

    ThreadsResult execute(String taskName, Closure task) {
        ThreadsResult overallResult = new ThreadsResult()
        Set<Callable<AResult>> tasks = new HashSet<>()
        m_aasdk.Log.Info("Starting threads for each object passed in ${iterateThisList} to perform ${taskName}")
        iterateThisList.each {theObject ->
            tasks.add(new Callable<AResult>() {
                @Override
                AResult call() throws Exception {
                    AResult thisThreadsResult
                    boolean taskResult
                    String logName = taskName + "-" + theObject.toString().replaceFirst(m_aasdk.Config.getPodNumber(), "")
                    m_aasdk.Log.StartTiming(logName)
                    try{
                        taskResult = task.call(theObject, mapOfArgs)
                        if(taskResult) {
                            thisThreadsResult = new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully installed on ${theObject.toString()}", theObject)
                        } else {
                            thisThreadsResult = new AResult(Constants.RESULT_TYPE.ERROR, "Failed to install on ${theObject.toString()}", theObject)
                        }
                    } catch (Exception e) {
                        thisThreadsResult = new AResult(Constants.RESULT_TYPE.FAILURE, "Thread running on ${theObject.toString()} threw exception: ${e.getMessage()}", theObject)
                    } finally {
                        m_aasdk.Log.StopTiming(logName)
                        m_aasdk.Log.syncLog()
                    }
                    return thisThreadsResult
                }
            })
        }
        try{
            List<Future<AResult>> resultsOfAllTasks = threadPool.invokeAll(tasks)
            for(Future<AResult> taskResult : resultsOfAllTasks) {
                AResult threadResult = taskResult.get(10, TimeUnit.SECONDS)
                Object obj = threadResult.result
                threadResult.result = null
                overallResult.addThreadResult(obj, threadResult)
            }
        } catch(InterruptedException e) {
            m_aasdk.Log.Info("InterruptedException: ${e}")
        } catch(ExecutionException e) {
            m_aasdk.Log.Info("ExecutionException: ${e}")
        } catch(TimeoutException e) {
            m_aasdk.Log.Info("TimeoutException: ${e}")
        } finally {
            threadPool.shutdown()
        }

        return overallResult
    }

}