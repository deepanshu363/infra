package com.mcafee.mis.aasdk.os.provision

import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSessionContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.security.KeyManagementException
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate

/**
 * Created by jdaiker on 6/7/2016.
 */
/*
 * Authentication is handled by using a TrustManager and supplying a host name verifier method.
 * (The host name verifier is declared in the main function.)
 *
 * Do not use this in production code! It is only for samples.
 */
class TrustAllTrustManager implements TrustManager,
            X509TrustManager {

    public X509Certificate[] getAcceptedIssuers() {
        return null;
    }

    @SuppressWarnings("unused")
    public boolean isServerTrusted(X509Certificate[] certs) {
        return true;
    }

    @SuppressWarnings("unused")
    public boolean isClientTrusted(X509Certificate[] certs) {
        return true;
    }

    public void checkServerTrusted(X509Certificate[] certs, String authType)
            throws CertificateException {
        return;
    }

    public void checkClientTrusted(X509Certificate[] certs, String authType)
            throws CertificateException {
        return;
    }


    public static SSLContext trustAllHttpsCertificates(boolean secureRandom = true) {
        // Create a trust manager that does not validate certificate chains:
        TrustManager[] trustAllCerts = new TrustManager[1];
        TrustManager tm = new TrustAllTrustManager();
        trustAllCerts[0] = tm;

        SSLContext sc = null;
        try {
            sc = SSLContext.getInstance("SSL");
        } catch (NoSuchAlgorithmException e) {
            Formatter.printErrorLine("Error instantiating a SSL context, this should not happen.");
            Formatter.printStackTrace(e);
            System.exit(-1);
        }
        SSLSessionContext sslsc = sc.getServerSessionContext();
        sslsc.setSessionTimeout(0);

        try {
            SecureRandom secRand = new SecureRandom()
            byte[] values = new byte[20]
            if(!secureRandom) {
                secRand.setSeed(values)
            }
            secRand.nextBytes(values)
            sc.init(null, trustAllCerts, secRand)
        } catch (KeyManagementException e) {
            Formatter.printErrorLine("Failed to initialize SSL Security Context, this should not happen.");
            Formatter.printStackTrace(e);
            System.exit(-1);
        }
        HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
        return sc
    }
}

