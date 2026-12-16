package com.mcafee.mis.aasdk.os.remoting

import com.mcafee.mis.aasdk.common.Core

class NRAFiles implements Files {
    //boolean overwriteExisting = false
    private NRAgent m_nraAgent = null
    private Core m_aasdk


    NRAFiles(Core aasdk, NRAgent nraAgent) {
        m_aasdk = aasdk
        m_nraAgent = nraAgent
    }

    public boolean downloadFile(String sourceDir, String destinationDir, String fileName, int retries) {
        boolean success = false
        if (m_nraAgent!=null) {
            while(retries >= 0 && !success) {
                m_aasdk.Log.Info("NRAFiles::downloadFile with ${retries} retries remaining")
                if(m_nraAgent.downloadFile(sourceDir + "/" + fileName, destinationDir + "/" + fileName).getSuccess()) {
                    m_aasdk.Log.Error("NRAFiles::downloadFile retry ${retries}")
                    success = true
                }
                retries--
            }
            if (!success) {
                m_aasdk.Log.Error("NRAFiles::downloadFile failed with retries exhausted!")
            }
        } else {
            m_aasdk.Log.Error("NRAFiles::downloadFile nraAgent is null!")
        }
        return success
    }

    public boolean downloadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries){
        boolean success = false
        if (m_nraAgent!=null) {
            while (retries>=0 && !success) {
                m_aasdk.Log.Trace("NRAFiles::downloadFile (long form) with ${retries} retries remaining")
                if (m_nraAgent.downloadFile(sourceDir+"/"+sourceFileName, destinationDir+"/"+destinationFileName).getSuccess()) {
                    success=true
                }
                retries--
            }
            if (!success) {
                m_aasdk.Log.Error("NRAFiles::downloadFile (long form) failed with retries exhausted!")
            }
        } else {
            m_aasdk.Log.Error("NRAFiles::downloadFile (long form) nraAgent is null!")
        }
        return success
    }

    public boolean uploadFile(String sourceDir, String destinationDir, String fileName, int retries){
        boolean success = false
        if (m_nraAgent!=null) {
            while (retries>=0 && !success) {
                m_aasdk.Log.Info("NRAFiles::uploadFile with ${retries} retries remaining")
                if (m_nraAgent.uploadFile(sourceDir+"/"+fileName, destinationDir+"/"+fileName).getSuccess()) {
                    success=true
                }
                retries--
            }
            if (!success) {
                m_aasdk.Log.Error("NRAFiles::uploadFile failed with retries exhausted!")
            }
        } else {
            m_aasdk.Log.Error("NRAFiles::uploadFile nraAgent is null!")
        }
        return success
    }

    public boolean uploadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries){
        boolean success = false
        if (m_nraAgent!=null) {
            while (retries>=0 && !success) {
                m_aasdk.Log.Info("NRAFiles::uploadFile (long form) with ${retries} retries remaining")
                if (m_nraAgent.downloadFile(sourceDir+"/"+sourceFileName, destinationDir+"/"+destinationFileName).getSuccess()) {
                    success=true
                }
                retries--
            }
            if (!success) {
                m_aasdk.Log.Error("NRAFiles::uploadFile (long form) failed with retries exhausted!")
            }
        } else {
            m_aasdk.Log.Error("NRAFiles::uploadFile (long form) nraAgent is null!")
        }
        return success
    }

    public boolean uploadFileSFTP(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries) {
        m_aasdk.Log.Error("NRAFiles::uploadFileSFTP automatically failed due to lack of SFTP support on server!")
        return false
    }

    public boolean downloadDirectory(String sourceDir, String destinationDir){
        m_aasdk.Log.Info("NRAFiles::downloadDirectory")
        return m_nraAgent.downloadDirectory(sourceDir, destinationDir)
    }

    public boolean uploadDirectory(String sourceDir, String destinationDir){
        m_aasdk.Log.Info("NRAFiles::uploadDirectory")
        return m_nraAgent.uploadDirectory(sourceDir, destinationDir)
    }
}
