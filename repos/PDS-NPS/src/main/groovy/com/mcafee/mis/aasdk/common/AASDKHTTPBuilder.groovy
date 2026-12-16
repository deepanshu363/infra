package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.os.provision.TrustAllTrustManager
import groovyx.net.http.ContentType
import groovyx.net.http.HTTPBuilder
import org.apache.http.HttpHost
import org.apache.http.client.config.RequestConfig
import org.apache.http.config.SocketConfig
import org.apache.http.impl.client.HttpClientBuilder
import org.apache.http.impl.client.HttpClients

import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession

/**
 * Class to wrap HTTPBuilder and add timeouts
 */

@Deprecated
class AASDKHTTPBuilder extends HTTPBuilder {

    AASDKHTTPBuilder(Object defaultURI, boolean ignoreSsl = false, Object defaultContentType = ContentType.ANY, int timeout = 600000) {
        super(defaultURI, defaultContentType)
        HttpClientBuilder hc = HttpClients.custom()
        SocketConfig sc = SocketConfig.custom().setSoTimeout(timeout).build()
        RequestConfig rc = RequestConfig.custom().setConnectTimeout(timeout).setSocketTimeout(timeout).build()
        hc = hc.setDefaultSocketConfig(sc).setDefaultRequestConfig(rc)
        if(ignoreSsl) {
            // Create all-trusting host name verifier
            HostnameVerifier allHostsValid = new HostnameVerifier() {
                public boolean verify(String hostname, SSLSession session) { return true; }
            };

            SSLContext sslCon = TrustAllTrustManager.trustAllHttpsCertificates()
            hc.setSSLContext(sslCon)
            hc.setSSLHostnameVerifier(allHostsValid)
        }

        setClient(hc.build())
    }

    AASDKHTTPBuilder(Object defaultURI, String proxy, int proxyPort, String proxyProtocol, boolean ignoreSsl = false, Object defaultContentType = ContentType.ANY, int timeout = 600000) {
        super(defaultURI, defaultContentType)
        HttpClientBuilder hc = HttpClients.custom()
        SocketConfig sc = SocketConfig.custom().setSoTimeout(timeout).build()
        RequestConfig rc = RequestConfig.custom().setConnectTimeout(timeout).setSocketTimeout(timeout).setProxy(new HttpHost(proxy, proxyPort, proxyProtocol)).build()
        hc = hc.setDefaultSocketConfig(sc).setDefaultRequestConfig(rc)
        if(ignoreSsl) {
            // Create all-trusting host name verifier
            HostnameVerifier allHostsValid = new HostnameVerifier() {
                public boolean verify(String hostname, SSLSession session) { return true; }
            };
            SSLContext sslCon = TrustAllTrustManager.trustAllHttpsCertificates()
            hc.setSSLContext(sslCon)
            hc.setSSLHostnameVerifier(allHostsValid)
        }
        setClient(hc.build())
    }
}
