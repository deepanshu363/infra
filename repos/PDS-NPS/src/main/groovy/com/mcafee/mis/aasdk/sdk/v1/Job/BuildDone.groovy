package com.mcafee.mis.aasdk.sdk.v1.Job

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.http.ContentType
import com.mcafee.mis.aasdk.common.http.HttpBuilder
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import com.mcafee.mis.aasdk.common.http.Method
import org.apache.commons.io.IOUtils
import org.apache.commons.lang3.tuple.MutablePair
import org.apache.http.conn.ConnectTimeoutException
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Call Resource Managers builddone API to free pod build resources, this does not free the VM/hardware resources
 * just the number of concurrent builds on the vcenter/host
 * @version 1
 */
class BuildDone extends AASDKHttpServlet {
    /**
     * GET /Job/BuildDone
     *
     * @return { result: Boolean }
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        boolean result = false

        AASDKService.AASDK.Log.Debug("/Job/BuildDone: Attempting to release the pod builder resource.")
        try {
            result = callBuildDone(AASDKService.AASDK)
        } catch(Exception ex) {
            AASDKService.AASDK.Log.Error(ex)
        }

        if (!result) {
            AASDKService.AASDK.Log.Debug("/Job/BuildDone: Failed to release the pod builder resource.")
        }

        Map results = [:]
        results['result'] = result

        JsonBuilder json = new JsonBuilder(results)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    public static boolean callBuildDone(Core aasdk) {
        boolean result = false
        String resourceManagerUrl = aasdk.Config.getResourceManagerUrl()
        while(resourceManagerUrl.endsWith('/')) {
            resourceManagerUrl = resourceManagerUrl.substring(0, resourceManagerUrl.length() - 1)
        }
        try {
            String jobGuid = aasdk.Config.getJobGuid()
            aasdk.Log.Debug("Calling RM API to release pod build mutex ${resourceManagerUrl}/builddone for jobGuid ${jobGuid}")
            MutablePair<Integer, String> resFromRm = callResourceManager(aasdk, "builddone", Method.POST)
            if(resFromRm.getLeft() == 200) {
                aasdk.Log.Debug("/Job/BuildDone: Successfully released the pod builder resource.")
                result = true
            }
        } catch (Exception ex) {
            if (ex instanceof ConnectTimeoutException) {
                aasdk.Log.Warn("ConnectTimeoutException BuildDone.callBuildDone()")
            }
            aasdk.Log.Error(ex)
        }
        return result
    }

    public static int finishCallsToRm(Core aasdk, boolean intentToStore) {
        int exitCode = 128

        int acceptableHttpStatus = 200
        if (intentToStore) {
            acceptableHttpStatus = 500
        }

        MutablePair<Integer, String> resFromRm = callResourceManager(aasdk, "getpodnumber", Method.GET)
        if(resFromRm.getLeft() == 200) {
            String podNumber = resFromRm.getRight()
            if(podNumber == "---") {
                aasdk.Log.Warn("finishCallsToRm(): Could not find a valid POD number for guid: ${aasdk.Config.getJobGuid()}, RM response: ${podNumber}")
                return exitCode
            } else {
                aasdk.Log.Info("finishCallsToRm(): Found a valid pod build resource in RM: ${podNumber}")
            }
        } else if(resFromRm.getLeft() == 404) {
            //Assume releasehost was called as part of manual cleanups, hence the missing entry for pod in RM
            exitCode = 0
            aasdk.Log.Warn("finishCallsToRm(): RM could not find a POD number for guid: ${aasdk.Config.getJobGuid()}. Try calling /releasehost anyway.")
        }

        resFromRm = callResourceManager(aasdk, "releasehost", Method.POST)
        if (acceptableHttpStatus != resFromRm.getLeft()) {
            aasdk.Log.Error("finishCallsToRm(): Received unexpected response: ${resFromRm.getLeft()}")
        } else {
            aasdk.Log.Info("finishCallsToRm(): Response was expected: ${resFromRm.getLeft()}")
            exitCode = 0
        }

        aasdk.Log.Info("finishCallsToRm(): returning ${exitCode}")
        return exitCode
    }

    static MutablePair<Integer, String> callResourceManager(Core aasdk, String rmApiPath, Method requestVerb, int acceptableStatus = 200) {
        Object contentType = ContentType.TEXT
        MutablePair<Integer, String> toRet = new MutablePair<Integer, String>()
        int httpStatusCode = -1
        URI url = new URI(aasdk.Config.getResourceManagerUrl())
        int MAX_ATTEMPTS = 5
        int attemptNumber = 1
        String result

        while(httpStatusCode < 200 && attemptNumber <= MAX_ATTEMPTS) {
            attemptNumber++
            try {
                String fullPath = "${url.getScheme()}://${url.getAuthority()}${url.getPath()}${rmApiPath}"
                String reqVerbStr = requestVerb.toString().toUpperCase()
                String jobGuid = aasdk.Config.getJobGuid()
                aasdk.Log.Info("callResourceManager(): ${reqVerbStr} to ${fullPath} for job guid ${jobGuid}")

                HttpBuilder http = new HttpBuilder("${fullPath}", true)
                http.request(requestVerb, contentType) {
                    delegate.headers."JobGUID" = jobGuid
                    delegate.response.success = {resp, out ->
                        result = IOUtils.toString(out)
                        httpStatusCode = Integer.parseInt(resp.statusLine.statusCode.toString())
                        toRet.setLeft(httpStatusCode)
                        toRet.setRight(result)
                        if(resp.statusLine && resp.statusLine.statusCode == acceptableStatus) {
                            aasdk.Log.Error("callResourceManager() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}, output: ${result}")
                        } else {
                            aasdk.Log.Error("callResourceManager() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}, output: ${result}")
                        }
                    }
                    delegate.response.failure = {resp, out ->
                        result = IOUtils.toString(out)
                        httpStatusCode = Integer.parseInt(resp.statusLine.statusCode.toString())
                        toRet.setLeft(httpStatusCode)
                        toRet.setRight(result)
                        aasdk.Log.Error("callResourceManager() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}, output: ${result}")
                    }
                }
            } catch(HttpResponseException ex) {
                aasdk.Log.Error("callResourceManager() - Unexpected response error: ${ex.statusCode} ${ex}", ex)
            } catch(ConnectTimeoutException ex) {
                aasdk.Log.Warn("callResourceManager() - ConnectTimeoutException", ex)
            } catch(Exception ex) {
                aasdk.Log.Warn("callResourceManager() - Unexpected exception", ex)
            }
            aasdk.Log.Info("callResourceManager(): Received ${toRet.getLeft()}, content:${toRet.getRight()}")

            if(httpStatusCode < 0) {
                Thread.sleep(Constants.secondsToMilliseonds(3))
            }
        }
        return toRet
    }


    public static String callGetSnapshotPermission(Core aasdk) {
        MutablePair<Integer, String> resFromRm = callResourceManager(aasdk, "snapshotpermission", Method.GET)
        String rmResponse = resFromRm.getRight()
        // RM returns a http 200 OK (with content="---") when resource not found
        if(resFromRm.getLeft() == 200) {
            aasdk.Log.Info("callGetSnapshotPermission(): Received permission to take another snapshot from RM: ${rmResponse}")
        } else {
            aasdk.Log.Warn("callGetSnapshotPermission(): Was denied permission to take another snapshot from RM, RM response: ${rmResponse}")
        }
        return rmResponse
    }
}