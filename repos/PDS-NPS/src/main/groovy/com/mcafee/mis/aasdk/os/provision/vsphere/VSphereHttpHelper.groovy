package com.mcafee.mis.aasdk.os.provision.vsphere

import com.mcafee.mis.aasdk.os.provision.TrustAllTrustManager
import javax.xml.bind.DatatypeConverter

/**
 * Helper class for uploading a file to an ESX datastore
 */
class VSphereHttpHelper {
    private URL url = null
    private String username = null
    private String password = null

    public VSphereHttpHelper(URL url, String username, String password) {
        this(url)
        this.username = username
        this.password = password
        TrustAllTrustManager.trustAllHttpsCertificates()
    }

    public VSphereHttpHelper(URL url) {
        this.url = url
    }

    private String getBasicAuthenticationHeader() {
        if(this.username != null && this.password != null) {
            String userpass = String.format("%s:%s", this.username, this.password)
            return "Basic " + new String(DatatypeConverter.printBase64Binary(userpass.getBytes()))
        } else {
            return null
        }
    }

    public int putFile(File file) throws RuntimeException {
        if(!file.isFile()) {
            throw new IllegalArgumentException("Illegal file specified: " + file.getAbsolutePath())
        }
        if(!file.canRead()) {
            throw new IllegalAccessError("Can not read file: " + file.getAbsolutePath())
        }

        int chunkSize = 102400
        String boundary = "*****"

        HttpURLConnection conn = null
        int returnCode = 0
        try {
            conn = (HttpURLConnection) this.url.openConnection()

            if(this.getBasicAuthenticationHeader() != null) {
                conn.setRequestProperty("Authorization", this.getBasicAuthenticationHeader())
            }

            conn.setDoInput(true)
            conn.setDoOutput(true)
            conn.setChunkedStreamingMode(chunkSize)

            conn.setRequestProperty("Content-Type", "multipart/form-data;boundary=" + boundary)
            conn.setRequestMethod("PUT")

            OutputStream out = conn.getOutputStream()
            InputStream fis = new FileInputStream(file)

            byte[] buf = new byte[chunkSize]
            int len = 0
            while((len = fis.read(buf)) > 0) {
                out.write(buf, 0, len)
            }
            fis.close()

            out.flush()
            out.close()

            returnCode = conn.getResponseCode()
            println "1: " + returnCode
            Thread.sleep(2500)
            println "2: " + conn.getResponseCode()
        } catch(Exception e) {
            throw new RuntimeException("File upload failed: ${e}", e)
        } finally {
            if(conn != null) {
                conn.disconnect()
            }
        }

        return returnCode
    }
}
