package com.mcafee.mis.aasdk.os.remoting

/**
 * Interface for implementing remote file operations
 */
public trait Files {
    boolean overwriteExisting = false
    abstract public boolean downloadFile(String sourceDir, String destinationDir, String fileName, int retries)
    abstract public boolean downloadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries)
    abstract public boolean uploadFile(String sourceDir, String destinationDir, String fileName, int retries)
    abstract public boolean uploadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries)
    abstract public boolean uploadFileSFTP(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries)
    abstract public boolean downloadDirectory(String sourceDir, String destinationDir)
    abstract public boolean uploadDirectory(String sourceDir, String destinationDir)
}
