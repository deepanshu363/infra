package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.os.provision.TrustAllTrustManager
import groovyx.net.http.ContentType
import groovyx.net.http.RESTClient
import org.apache.http.HttpHost
import org.apache.http.client.config.RequestConfig
import org.apache.http.config.SocketConfig
import org.apache.http.impl.client.HttpClientBuilder
import org.apache.http.impl.client.HttpClients
import groovyx.net.http.EncoderRegistry
import groovyx.net.http.ParserRegistry
import org.codehaus.groovy.runtime.MethodClosure

import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession

/**
 * Class to wrap RESTClient and add timeouts
 */

@Deprecated
class AASDKRESTClient extends RESTClient {

    private static String jsonPatchContent = "application/json-patch+json"

    AASDKRESTClient(Object defaultURI, boolean ignoreSsl = false, Object defaultContentType = ContentType.ANY, int timeout = 600000) {
        super(defaultURI, defaultContentType)
        HttpClientBuilder httpClient = HttpClients.custom()
        SocketConfig sc = SocketConfig.custom().setSoTimeout(timeout).build()
        RequestConfig rc = RequestConfig.custom().setConnectTimeout(timeout).setSocketTimeout(timeout).build()
        httpClient = httpClient.setDefaultSocketConfig(sc).setDefaultRequestConfig(rc)
        if(ignoreSsl) {
            // Create all-trusting host name verifier
            HostnameVerifier allHostsValid = new HostnameVerifier() {
                public boolean verify(String hostname, SSLSession session) { return true; }
            };

            SSLContext sslCon = TrustAllTrustManager.trustAllHttpsCertificates(false)
            httpClient.setSSLContext(sslCon)
            httpClient.setSSLHostnameVerifier(allHostsValid)
        }
        
        EncoderRegistry encoderRegistry = getEncoder()
        encoderRegistry.putAt(jsonPatchContent, new MethodClosure(encoderRegistry, 'encodeJSON'))
        ParserRegistry parserRegistry = getParser()
        parserRegistry.putAt(jsonPatchContent, new MethodClosure(parserRegistry, 'parseJSON'))

        setClient(httpClient.build())
    }

    // TODO: Merge these two overloads since the only difference is proxy setting line
    AASDKRESTClient(Object defaultURI, String proxy, int proxyPort, String proxyProtocol, boolean ignoreSsl = false, Object defaultContentType = ContentType.ANY, int timeout = 600000) {
        super(defaultURI, defaultContentType)
        HttpClientBuilder httpClient = HttpClients.custom()
        SocketConfig sc = SocketConfig.custom().setSoTimeout(timeout).build()
        RequestConfig rc = RequestConfig.custom().setConnectTimeout(timeout).setSocketTimeout(timeout).setProxy(new HttpHost(proxy, proxyPort, proxyProtocol)).build()
        httpClient = httpClient.setDefaultSocketConfig(sc).setDefaultRequestConfig(rc)
        if(ignoreSsl) {
            // Create all-trusting host name verifier
            HostnameVerifier allHostsValid = new HostnameVerifier() {
                public boolean verify(String hostname, SSLSession session) { return true; }
            };
            SSLContext sslCon = TrustAllTrustManager.trustAllHttpsCertificates(false)
            httpClient.setSSLContext(sslCon)
            httpClient.setSSLHostnameVerifier(allHostsValid)
        }

        EncoderRegistry encoderRegistry = getEncoder()
        encoderRegistry.putAt(jsonPatchContent, new MethodClosure(encoderRegistry, 'encodeJSON'))
        ParserRegistry parserRegistry = getParser()
        parserRegistry.putAt(jsonPatchContent, new MethodClosure(parserRegistry, 'parseJSON'))

        setClient(httpClient.build())
    }
}