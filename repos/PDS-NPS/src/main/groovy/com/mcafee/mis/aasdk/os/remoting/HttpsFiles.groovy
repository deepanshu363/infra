package com.mcafee.mis.aasdk.os.remoting

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import org.apache.commons.lang.StringUtils

import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Http implementation of Files interface
 */
class HttpsFiles implements Files {
    private Core m_aasdk
    private String m_host
    private String m_username
    private String m_password
    private String m_protocol = "https"

    HttpsFiles(String fqdnOrIpAddress, String username, String password, Core aasdk, boolean doHttpInstead = false) {
        m_aasdk = aasdk
        m_host = fqdnOrIpAddress
        m_username = username
        m_password = password
        if(doHttpInstead) {
            m_protocol = "http"
        }

        // trust all certs
        SSLContext sc = SSLContext.getInstance("SSL");
        sc.init(null, [nullTrustManager as X509TrustManager] as TrustManager[], null)
        HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory())
        HttpsURLConnection.setDefaultHostnameVerifier(nullHostnameVerifier as HostnameVerifier)

        // authentication TODO: is this needed with the auth being set below?
        Authenticator.setDefault (new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication (username, password.toCharArray())
            }
        })
    }

    def nullTrustManager = [
            checkClientTrusted: { chain, authType ->  },
            checkServerTrusted: { chain, authType ->  },
            getAcceptedIssuers: { null }
    ]

    def nullHostnameVerifier = [
            verify: { hostname, session -> true }
    ]

    boolean downloadFile(String sourceDir, String destinationDir, String fileName, int retries=3) {
        return downloadFile(sourceDir, destinationDir, fileName, fileName, retries)
    }

    boolean downloadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries) {
        File finalDestinationFile = new File(destinationDir, destinationFileName)
        if(finalDestinationFile.exists() && !overwriteExisting) {
            m_aasdk.Log.Debug("Skipping download because '${finalDestinationFile}' already exists")
            return true
        }

        int retryCount = 1
        m_aasdk.Log.Debug("Inside https downloadFile()")
        while(retryCount <= retries && !finalDestinationFile.exists()) {
            FileOutputStream outputStream
            HttpURLConnection uc = null
            try {

                m_aasdk.Log.Debug("Retry count: ${retryCount}, destination filename : ${finalDestinationFile}")
                retryCount++
                // create the destination directory
                new File(destinationDir).mkdirs()

                // setup the URL and connection
                sourceFileName = sourceFileName.replaceAll("\\\\", "")
                String encodedUrl = URLEncoder.encode("${sourceDir}/${sourceFileName}", "UTF-8")
                m_aasdk.Log.Trace("encodedUrl: ${encodedUrl}")
                encodedUrl = encodedUrl.replaceAll("%2F", "/")
                encodedUrl = encodedUrl.replaceAll('\\+', " ")
                m_aasdk.Log.Trace("encodedUrl-Fixed: ${encodedUrl}")

                URL url = new URL("${m_protocol}://${m_host}/${encodedUrl}")
                m_aasdk.Log.Trace(url)
                if(m_protocol == "https") {
                    uc = (HttpsURLConnection) url.openConnection()
                } else {
                    uc = (HttpURLConnection) url.openConnection()
                }
                uc.setReadTimeout(20 * 1000)
                if(!StringUtils.isEmpty(m_username) && !StringUtils.isEmpty(m_password)) {
                    String auth = "Basic " + new String(Base64.getEncoder().encode("${m_username}:${m_password}".getBytes()))
                    uc.addRequestProperty("Authentication", auth)
                }

                // download the file
                InputStream inputStream = uc.getInputStream();
                outputStream = new FileOutputStream(destinationDir + "/" + destinationFileName)
                outputStream << inputStream

            } catch(Exception ex) {
                sleep(10000) //10 second sleep , we can see if this is needed
                m_aasdk.Log.Error("Failed to download file: ${ex.message}")
                //delete the file if we caught an exception
                if(new File(destinationDir + "/" + destinationFileName).exists()) {
                    if(outputStream != null) {
                        outputStream.close() //Without this we cannot delete the halfbaked file
                    }
                    m_aasdk.Log.Warn("We ran in to an exception during artifactory download, deleting the file and retrying for ${retryCount}")
                    boolean ret = new File(destinationDir + "/" + destinationFileName).delete()
                    m_aasdk.Log.Debug("Return value from deletion is ${ret}")
                }
            }
            finally {
                if(outputStream != null) {
                    outputStream.close()
                }
                if(uc != null) {
                    uc.disconnect()
                }
            }
        }
        if(finalDestinationFile.exists()) {
            return true
        } else {
            m_aasdk.Log.Error("Caught error in downloadFile(): ${sourceFileName}")
            return false
        }
    }

    boolean uploadFile(String sourceDir, String destinationDir, String fileName, int retries) {
        return false
    }

    boolean uploadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries) {
        return false
    }

    boolean downloadDirectory(String sourceDir, String destinationDir) {
        return false
    }

    boolean uploadDirectory(String sourceDir, String destinationDir) {
        return false
    }

    public boolean uploadFileSFTP(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries){
        return false
    }
}
