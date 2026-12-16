package com.mcafee.mis.aasdk.sdk.v2.PodInfo

import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletContext
import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse
import javax.servlet.http.HttpServletResponseWrapper


/**
 * Provide lease details single json from multiple API's
 * @version 2
 */
public class LeaseDetails extends AASDKHttpServlet {
    /**
     * GET /PodInfo/LeaseDetails
     * @param (Optional)mvepo - True(Default), False
     *
     * @return combined json output from the following API's
     *             /v2/PodInfo/GetMachines
     *             /v2/GetStatus
     *             /v1/PodInfo/GetPodCredentials
     *             /v1/PodInfo/GetEpoUrls
     *             /v1/PodInfo/GetCredentials?credentialType=linux
     *             /v1/PodInfo/GetCredentials?credentialType=mac
     *             /v1/PodInfo/GetCredentials?credentialType=domain
     *
     * @return 200
     */

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        String retOut = getRequestsJson(req, resp)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(retOut)
    }

    String getRequestsJson(HttpServletRequest req, HttpServletResponse resp){
        Map mapOutput = [:]

        String respOut = executeRequest(req, resp, "/PodInfo/GetMachines")
        if(respOut != null){
            def mOut = new JsonSlurper().parseText(respOut)
            mapOutput.put("machines", mOut)
        } else{
            mapOutput.put("machines",null)
        }

        respOut = executeRequest(req, resp, "/GetStatus" )
        if(respOut != null){
            def mOut = new JsonSlurper().parseText(respOut)
            mapOutput.put("status", mOut)
        } else{
            mapOutput.put("status",null)
        }

        respOut = executeRequest(req, resp, "/PodInfo/GetPodCredentials","/v1" )
        if(respOut != null){
            def mOut = new JsonSlurper().parseText(respOut)
            mapOutput.put("pod_credentials", mOut)
        } else{
            mapOutput.put("pod_credentials",null)
        }

        respOut = executeRequest(req, resp, "/PodInfo/GetEpoUrls", "/v1")
        if(respOut != null){
            def mOut = new JsonSlurper().parseText(respOut)
            mapOutput.put("epo_urls", mOut)
        } else{
            mapOutput.put("epo_urls",null)
        }

        Map credentials = [:]


        respOut = executeRequest(req, resp, "/PodInfo/GetCredentials?credentialType=domain", "/v1")
        if(respOut != null){
            def mOut = new JsonSlurper().parseText(respOut)
            credentials.put("domain", mOut)
        } else{
            credentials.put("domain",null)
        }
        mapOutput.put("credentials", credentials)

        return JsonOutput.toJson(mapOutput)
    }

    String executeRequest(HttpServletRequest req, HttpServletResponse resp, String path, String context=null){

        final StringWriter buffer = new StringWriter()

        // we'll use v2 context
        if(context == null) {
            req.getRequestDispatcher(path).include(req, new HttpServletResponseWrapper(resp) {
                private PrintWriter writer = new PrintWriter(buffer)
                @Override
                public PrintWriter getWriter() throws IOException {
                    return writer
                }
            })
        } else{
            ServletContext servletContext =  req.getServletContext().getContext(context)
            servletContext.getRequestDispatcher(path).include(req, new HttpServletResponseWrapper(resp) {
                private PrintWriter writer = new PrintWriter(buffer)
                @Override
                public PrintWriter getWriter() throws IOException {
                    return writer
                }
            })
        }
        return buffer.toString()
    }
}