package com.mcafee.mis.aasdk.common

import groovyx.net.http.HttpResponseDecorator
import groovyx.net.http.HttpResponseException
import groovyx.net.http.RESTClient
import static groovyx.net.http.ContentType.JSON
import org.apache.http.conn.HttpHostConnectException


/*
*  Google Cloud Rest Client Helper
*/
@Deprecated
class GcpRestHelper extends RESTClient {

    private Core m_aasdk = null
    private static def m_gcpRestApis = null
    private static String m_baseUrl = null
    private static String m_token = null

    GcpRestHelper(Core aasdk) {
        m_aasdk = aasdk
        if(m_gcpRestApis == null ) {
            m_gcpRestApis = getGcpRestApis()
        }
        if(m_gcpRestApis != null && m_baseUrl == null) {
            m_baseUrl = m_gcpRestApis["baseUrl"]
        }
    }

    /*
    *  Params:
    *   resource:  the gcp resource for the API  defined here:  https://cloud.google.com/compute/docs/reference/rest/v1
    *   method:  the resource method of the API also defined in the above link
    *   parameters:  this map contains the parameters to replace for the given resource/method API call.
    *       e.g. project, zone, instance
    */

    Object executeRest(String resource, String method, Map parameters) {

        Boolean result = false
        int maxAttempts = 3
        int attempts = 0
        def retObj = null
        String reqType = null

        while(!result && attempts < maxAttempts) {
            try {

                Map reqInfo = formUri(resource, method, parameters)
                if(reqInfo != null) {
                    reqType = reqInfo["method"]
                    uri = reqInfo["uri"]
                } else {
                    attempts++
                    return
                }

                if(m_token == null) {
                    m_token = getAccessToken()
                    if(m_token == null) {
                        m_aasdk.Log.Error("restExecute() - unable to get access token")
                        attempts++
                        return
                    }
                }

                HttpResponseDecorator resp = null
                AASDKRESTClient restClient = new AASDKRESTClient(uri, m_aasdk.Config.getInternalProxy(), m_aasdk.Config.getInternalProxyPort(), "http", true, JSON)
                restClient.headers['Authorization'] = "Bearer ${m_token}"
                if(reqType == "GET") {
                    resp = (HttpResponseDecorator) restClient.get([:])
                } else if(reqType == "POST") {
                    resp = (HttpResponseDecorator) restClient.post([:])
                }
                if(resp != null && resp.isSuccess()) {
                    result = true
                    retObj = resp.getData()
                } else {
                    m_aasdk.Log.Error("failed to execute Rest API for Url ${uri}.  Status code: ${if(resp != null) resp.statusCode}")
                }
            } catch(HttpResponseException ex) {
                // if we got a 401, then our token probably expired, so we'll get another one and try again
                if(ex.statusCode == 401) {
                    m_token = getAccessToken()
                } else {
                    m_aasdk.Log.Error("restExecute() - unexpected response recieved, status code:  ${ex.statusCode}, Exception ${ex.message}")
                }
            } catch(HttpHostConnectException ex) {
                m_aasdk.Log.Error("restExecute() - ConnectTimeoutException occurred, Exception: ${ex.message}")
            } catch(Exception ex) {
                m_aasdk.Log.Error("restExecute() - exception occurred, Exception: ${ex.message}")
            } finally {
                // don't sleep if we are good
                if(!result) {
                    m_aasdk.Log.Trace("restExecute() - API call failed, so we will sleep and try again; attempt: ${attempts} of ${maxAttempts}")
                    Thread.sleep(Constants.secondsToMilliseonds(15))
                }
                attempts++
            }
        }
        return retObj
    }

    private Map formUri(String resource, String method, Map parameters) {
        try {

            Map ret = null
            Map targetMethod = m_gcpRestApis.getAt("resources").getAt(resource).getAt("methods").getAt(method)

            if(targetMethod == null || targetMethod.size() == 0) {
                m_aasdk.Log.Error("Failed to form the GCP URI due to resource ${resource} and method ${method} not found")
            }

            String uri = "${m_baseUrl}${targetMethod.getAt("path")}"
            def reqParams = targetMethod["parameterOrder"]
            if(reqParams == null) {
                return ret
            }

            reqParams.each {k ->
                String val = parameters.getAt(k)
                if(val != null && !val.isEmpty()){
                    uri = uri.replace("{${k}}", val.toLowerCase())
                } else {
                    m_aasdk.Log.Error("formUri() - Failed to form the GCP URI due to required parameter ${k} not found")
                    return ret
                }
            }

            // any remaining parameters are uri parameters
            Integer cnt = 1
            parameters.each {k, v ->
                // these params are only for url place holder replacement and not true url parameters
                if(k != "instance" && k != "project" && k != "zone") {
                    if(cnt == 1) {
                        uri += "?${k}=${v}"
                    } else {
                        uri += "&${k}=${v}"
                    }
                    cnt++
                }
            }

            ret = [uri: uri, method: targetMethod["httpMethod"].toString().toUpperCase()]
            return ret
        } catch(Exception e) {
            m_aasdk.Log.Error("formUri() - Failed to form the GCP URI for resource ${resource} and method ${method}, Exception ${e.message}")
            return ret
        }
    }

    private Object getGcpRestApis() {
        String uri = "https://www.googleapis.com/discovery/v1/apis/compute/v1/rest"
        def retObj = null
        try {
            HttpResponseDecorator resp = null
            AASDKRESTClient restClient = new AASDKRESTClient(uri, m_aasdk.Config.getInternalProxy(), m_aasdk.Config.getInternalProxyPort(), "http", true, JSON)
            resp = (HttpResponseDecorator) restClient.get([:])
            if(resp != null && resp.isSuccess()) {
                retObj = resp.getData()
            } else {
                m_aasdk.Log.Error("getGcpRestApis() - failed to execute Rest API for Url ${uri}.  Status code: ${if(resp != null) resp.statusCode}")
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("getGcpRestApis() - exception occurred, Exception: ${ex.message}")
        }
        return retObj
    }

    private String getAccessToken() {
        String output
        //TODO change command to not be windows dependent since workers may run on linux in the future
        ProcessBuilder pb = new ProcessBuilder("cmd.exe", "/c", "gcloud", "auth", "application-default", "print-access-token")
        Process proc = pb.start()
        int errCode = proc.waitFor();
        output = m_aasdk.getConfig().readProcessOutput(proc)
        if(errCode != 0) {
            m_aasdk.Log.Error("getAccessToken() - Unable to get GCP access token.")
            return null
        } else {
            m_aasdk.Log.Trace("getAccessToken() -Successfully retrieved access token.")
            return output
        }
    }

}

