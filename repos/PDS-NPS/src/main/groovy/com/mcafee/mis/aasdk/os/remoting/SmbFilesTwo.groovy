package com.mcafee.mis.aasdk.os.remoting

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation
import com.hierynomus.mssmb2.SMB2CreateOptions
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.protocol.transport.TransportException
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.share.Share
import com.mcafee.mis.aasdk.common.Constants
import groovy.io.FileType

import java.util.concurrent.TimeUnit

import static com.hierynomus.protocol.commons.EnumWithValue.EnumUtils.isSet
import com.mcafee.mis.aasdk.common.Core

import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.mortbay.io.RuntimeIOException

import java.security.Security

/**
 * SMB implementation of Files interface
 */
class SmbFilesTwo implements Files {
    public static final String SLASH = "\\"
    public static final String EMPTY = ""

    private String m_host = ""
    private AuthenticationContext m_auth = null
    private Core m_aasdk = null
    private Connection m_connection = null
    private Session m_session = null

    private String hostPath = null

    SmbFilesTwo(String fqdnOrIpAddress, String domain, String username, String password, Core aasdk) {
        if (!Security.getProvider(BouncyCastleProvider.PROVIDER_NAME)) {
            Security.addProvider(new BouncyCastleProvider())
        }

        m_aasdk = aasdk

        if(fqdnOrIpAddress.startsWith("smb://"))
            fqdnOrIpAddress = fqdnOrIpAddress.substring(6, fqdnOrIpAddress.length())
        if(fqdnOrIpAddress.startsWith("file://"))
            fqdnOrIpAddress = fqdnOrIpAddress.substring(7, fqdnOrIpAddress.length())
        while(fqdnOrIpAddress.startsWith("/"))
            fqdnOrIpAddress = fqdnOrIpAddress.substring(1, fqdnOrIpAddress.length())
        while(fqdnOrIpAddress.startsWith(SLASH))
            fqdnOrIpAddress = fqdnOrIpAddress.substring(1, fqdnOrIpAddress.length())
        while(fqdnOrIpAddress.endsWith(SLASH))
            fqdnOrIpAddress = fqdnOrIpAddress.substring(0, fqdnOrIpAddress.length()-1)

        m_host = fqdnOrIpAddress
        if(null != username && null != password) {
            m_auth = new AuthenticationContext(username, password.toCharArray(), domain)
        } else if(null != username && 'guest' == username.toLowerCase() && null == password) {
            m_aasdk.Log.Debug("Using guest authentication for ${m_host}")
            m_auth = AuthenticationContext.guest()
        } else {
            m_aasdk.Log.Debug("Using anonymous authentication for ${m_host}")
            m_auth = AuthenticationContext.anonymous()
        }
    }

    private void establishConnection() {
        m_connection = null
        m_session = null
        m_aasdk.Log.Debug("SmbFilesTwo connecting to host: ${m_host}")
        SmbConfig.Builder smbConf = SmbConfig.builder()
        smbConf.withSoTimeout(120, TimeUnit.SECONDS) // Default is 0 (infinite)
        smbConf.withTimeout(90, TimeUnit.SECONDS)   // Increased from 60 to handle very high load situations better.  If we don't get a SMB packet within 90 seconds, we'll throw a 'Timeout expired'
        SMBClient theClient = new SMBClient(smbConf.build())
        //SMBClient theClient = new SMBClient()
        try {
            m_connection = theClient.connect(m_host)
            m_session = m_connection.authenticate(m_auth)
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Exception in establishConnection(): ${ex}")
        }
    }

    private Session getSession() {
        int attempts = 0
        String fullSharePath = sanitizeSharePath(hostPath)
        String fullSharePathLocalStyle = fullSharePath.replace("\$", ":")
        String shareName = getShareNameFromFullPath(fullSharePath)

        try {
            while(null == m_session && attempts <= 3) {
                m_aasdk.Log.Debug("SmbFilesTwo m_session is null. Connecting...")
                establishConnection()
                attempts++
                if(null == m_session) {
                    Thread.sleep(2000)
                }
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("Exception while getSession(): ${ex}")
        }

        try {
            //m_aasdk.Log.Trace("hostPath = ${hostPath}")
            //m_aasdk.Log.Trace("shareName = ${shareName}")
            DiskShare share = (DiskShare)m_session.connectShare(shareName)
            share.list(hostPath)
        } catch (Exception ex) {
            if(ex.message.contains("TransportException") || ex.message.contains("Timeout expired")) {
                m_aasdk.Log.Warn("Session appears to be invalid. Reconnecting...")
                //m_aasdk.Log.Trace("Exception in getSession(): ${ex}")
                establishConnection()
            } else if(ex.message.contains("STATUS_OBJECT_NAME_INVALID") || ex.message.contains("STATUS_OBJECT_PATH_NOT_FOUND") || ex.message.contains("STATUS_USER_SESSION_DELETED") || ex.message.contains("STATUS_OBJECT_NAME_NOT_FOUND")) {
                if(!ex.message.endsWith(fullSharePathLocalStyle)) {
                    m_aasdk.Log.Trace("Exception in getSession(): ${ex}")
                }
            } else {
                m_aasdk.Log.Warn("Exception in getSession(): ${ex}")
                m_aasdk.Log.Trace("Full stack: ${ex.getStackTrace()}")
            }
        }
        if(null == m_session) {
            // TODO: Do we need a better FATAL_MESSAGE ENUM for this?
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, "Could not get Session", shareName)
        }

        return m_session
    }

    boolean fileExistsOnPath(String remoteDir, String fileName) {
        boolean toRet = false
        hostPath = escapeForwardSlashes(remoteDir)
        DiskShare theShare = null
        try {
            String fileOnShare = getPathOnShare() + "\\" + fileName
            if(fileOnShare.startsWith("\\${fileName}"))
                fileOnShare = fileName

            theShare = getShare()
            if(!theShare.fileExists(fileOnShare)) {
                m_aasdk.Log.Debug("fileOnShare = ${fileOnShare} does not exist!")
            } else {
                toRet = true
            }
        } catch(Exception ex) {
            m_aasdk.Log.Warn("fileExistsOnPath Exception: ${ex.getMessage()}")
            toRet = false
        } finally {
            //closing the share here causes an exception when trying to close
            //the destStream from uploadFile
/*            if(null != theShare) {
                theShare.close()
                theShare.finalize()
            }*/
        }
        return toRet
    }

    long getFileSize(String sourceDir, String fileName){
        this.hostPath = escapeForwardSlashes(sourceDir)
        ArrayList<FileIdBothDirectoryInformation> f = new ArrayList<FileIdBothDirectoryInformation>()
        f = getShare().list(getPathOnShare(),fileName)
        if(f.size() == 1) {
            return f[0].allocationSize
        }
        return -1
    }

    boolean downloadFile(String sourceDir, String destinationDir, String fileName, int retries=3) {
        return downloadFile(sourceDir, destinationDir, fileName, fileName, retries)
    }

    boolean downloadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=3) {
        hostPath = escapeForwardSlashes(sourceDir)

        int attempts = 0
        String fullSourceFilePath = sanitizeSharePath(sanitizeLocalPath(sourceDir + "/" + sourceFileName))
        String finalDestinationFilePath = sanitizeLocalPath(destinationDir + "/" + destinationFileName)
        while(finalDestinationFilePath.contains("\\")) {
            finalDestinationFilePath = finalDestinationFilePath.replace("\\", "/")
        }
        m_aasdk.Log.Info("fullSourceFilePath:${fullSourceFilePath}")
        m_aasdk.Log.Info("finalDestinationFilePath: ${finalDestinationFilePath}")

        String fileOnShare = getPathOnShare() + "\\" + sourceFileName
        m_aasdk.Log.Info("fileOnshare:  ${fileOnShare} and ${sourceFileName}")
        java.io.File finalDestinationFile = new java.io.File(finalDestinationFilePath)
        if(finalDestinationFile.exists() && !overwriteExisting) {
            m_aasdk.Log.Debug("Skipping download because '${finalDestinationFile}' already exists")
            return true
        }

        if(!fileExistsOnPath(hostPath, sourceFileName)) {
            m_aasdk.Log.Debug("Unable to download because '${fileOnShare}' does not exist")
            return false
        }

        SMB2CreateDisposition downloadDisposition = SMB2CreateDisposition.FILE_OPEN
        //if (!overwriteExisting) createDisposition = SMB2CreateDisposition.FILE_CREATE

        FileOutputStream fileOutputStream=null
        InputStream wrapped=null
        File theSourceFile=null
        DiskShare theShare=null

        while (attempts < retries) {
            byte[] buf
            int len
            m_aasdk.Log.Info("Downloading '${fullSourceFilePath}' to '${finalDestinationFilePath}'. Attempt ${attempts+1} of ${retries} tries.")
            try {
                theShare = getShare()
                theSourceFile = theShare.openFile(fileOnShare, EnumSet.of(AccessMask.GENERIC_READ), null, EnumSet.of(SMB2ShareAccess.FILE_SHARE_READ), downloadDisposition, EnumSet.of(SMB2CreateOptions.FILE_NON_DIRECTORY_FILE))

                // parse the dir from the final file path in case the file has part of the path in it(things come from bls this way sometimes)
                String parsedDestinationDir = finalDestinationFile.getParentFile().absolutePath
                new java.io.File(parsedDestinationDir).mkdirs()

                fileOutputStream = new FileOutputStream(finalDestinationFilePath)
                wrapped = theSourceFile.getInputStream()
                //m_aasdk.Log.Debug("Downloading file: ${fileOnShare}")
                buf = new byte[m_connection.getNegotiatedProtocol().getMaxReadSize()]
                while ((len = wrapped.read(buf)) > 0) {
                    fileOutputStream.write(buf, 0, len)
                }
                boolean fileExists = new java.io.File(finalDestinationFilePath).exists()
                m_aasdk.Log.Trace("fileExists = ${fileExists} '${finalDestinationFilePath}'")
                if (fileOutputStream != null) {
                    try {fileOutputStream.close()} catch (Exception ex) {}
                }
                if (wrapped != null) {
                    try {wrapped.close()} catch (Exception ex) {}
                }
                if (theSourceFile != null) {
                    try {theSourceFile.close()} catch (Exception ex) {}
                }
                if(null != theShare) {
                    try {theShare.close()} catch(Exception ex) {}
                    try {theShare.finalize()} catch(Exception ex) {}
                }

                return fileExists

            } catch (Exception exShare) {
                m_aasdk.Log.Warn("Unable to download file: ${exShare.message} ")
                m_aasdk.Log.Warn("Unable to download file: ${exShare.stackTrace} ")

                //This is a big mess, especially for a connection or session timeout causing a read exception.
                //Not only do file and stream resources have to be rebuilt, but so does the underlying session and connection
                if (null != fileOutputStream) {
                    try {fileOutputStream.close()} catch (Exception ex) {}
                    fileOutputStream=null
                }
                if (null != wrapped) {
                    try {wrapped.close()} catch (Exception ex) {}
                    wrapped=null
                }
                if (null != theSourceFile) {
                    try {theSourceFile.close()} catch (Exception ex) {}
                    theSourceFile=null
                }
                if(null != theShare) {
                    try {theShare.close()} catch(Exception ex) {}
                    try {theShare.finalize()} catch(Exception ex) {}
                    theShare = null
                }
                //////////Because the session and connection may be damaged by some exceptions, we need to start over//////////////
                finalize()
                establishConnection()
                //////////End of session and connection reset///////////////////////////////

                sleep(1000)
                attempts++
            }
        }
        // remove file in the event that we open the stream, but fail to read anything in
        try {
            new java.io.File(finalDestinationFilePath).delete()
        } catch (Exception e) {
            m_aasdk.Log.Error(e.toString())
            // Empty handler
        }
        return false
    }

    boolean uploadFile(String sourceDir, String destinationDir, String fileName, int retries=3) {
        return uploadFile(sourceDir, destinationDir, fileName, fileName, retries)
    }

    boolean deleteFile(String remoteDir, String remoteFilename) {
        hostPath = escapeForwardSlashes(remoteDir)

        String fullRemotePath = getPathOnShare() + "\\" + remoteFilename
        // May not be needed since fileExistsOnPath() already does this check?
        if(fullRemotePath.startsWith("\\${remoteFilename}"))
            fullRemotePath = remoteFilename

        try {
            if (this.fileExistsOnPath(hostPath, remoteFilename)) {
                getShare().rm(fullRemotePath)
            }
        } catch (Exception ex) {
            if(ex.message.contains("STATUS_OBJECT_NAME_NOT_FOUND") || ex.message.contains("STATUS_OBJECT_PATH_NOT_FOUND")) {
                m_aasdk.Log.Trace("The file does not exist '${remoteDir}\\${remoteFilename}', so it was not deleted.")
                return true
            }
            if(ex.message.contains("STATUS_USER_SESSION_DELETED") && ex.message.contains("Create failed for ${fullRemotePath}")) {
                m_aasdk.Log.Warn("The file does not exist '${fullRemotePath}', so it was not deleted.")
                return true
            }
            m_aasdk.Log.Warn("Exception in deleteFile(): ${ex.message}")
            return false
        }
        m_aasdk.Log.Trace("Successfully deleted '${fullRemotePath}'")
        return true
    }

    boolean uploadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=3) {
        hostPath = escapeForwardSlashes(destinationDir)
        // destinationDir has served it's purpose
        destinationDir = null

        String finalSourceFilePath = sanitizeLocalPath(sourceDir + "/" + sourceFileName)
        String destinationFileOnShare = getPathOnShare() + "\\" + destinationFileName
        if(destinationFileOnShare.startsWith("\\${destinationFileName}"))
            destinationFileOnShare = destinationFileName

        m_aasdk.Log.Debug("Uploading local file '${finalSourceFilePath}' to '${destinationFileOnShare}'")

        if(this.fileExistsOnPath(hostPath, destinationFileName) && !overwriteExisting) {
            m_aasdk.Log.Debug("Destination file already exists: ${destinationFileOnShare}")
            return true
        }

        java.io.File sourceFile = new java.io.File(finalSourceFilePath)
        if(!sourceFile.exists()) {
            m_aasdk.Log.Debug("Source file does not exist: ${finalSourceFilePath}")
            return false
        }

        Set<SMB2ShareAccess> shareAccess = EnumSet.of(SMB2ShareAccess.FILE_SHARE_READ, SMB2ShareAccess.FILE_SHARE_WRITE, SMB2ShareAccess.FILE_SHARE_DELETE)
        SMB2CreateDisposition createDisposition = SMB2CreateDisposition.FILE_CREATE
        if (overwriteExisting) {
            //m_aasdk.Log.Trace("We should overwrite '${prettyPrintDestination}' if it exists")
            createDisposition = SMB2CreateDisposition.FILE_OVERWRITE_IF
        }

        try {
            this.mkdirs()
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Unable to call this.mkdirs()")
            m_aasdk.Log.Warn("Except: ${ex.message}")
            return false
        }

        boolean fileExists = false
        int attempts = 0

        while (attempts < retries && !fileExists) {
            FileInputStream fileInputStream
            OutputStream destStream
            byte[] buf
            int len
            File theDestinationFile

            try {
                try {
                    m_aasdk.Log.Trace("Opening destination file: '${destinationFileOnShare}' (it may already exist)")
                    theDestinationFile = getShare().openFile(destinationFileOnShare, EnumSet.of(AccessMask.GENERIC_WRITE), null, shareAccess, createDisposition, EnumSet.of(SMB2CreateOptions.FILE_NON_DIRECTORY_FILE))
                } catch (Exception ex) {
                    if(ex.message.contains("STATUS_OBJECT_NAME_COLLISION") && !overwriteExisting) {
                        m_aasdk.Log.Trace("Skipping upload because '${destinationFileOnShare}' already exists")
                        return true
                    }
                }

                fileInputStream = new FileInputStream(sourceFile)
                destStream = theDestinationFile.getOutputStream()
                m_aasdk.Log.Debug("Uploading file: ${sourceFileName}")
                buf = new byte[m_connection.getNegotiatedProtocol().getMaxWriteSize()]
                if(null != destStream && null != fileInputStream) {
                    while((len = fileInputStream.read(buf)) > 0) {
                        destStream.write(buf, 0, len)
                    }
                } else {
                    m_aasdk.Log.Error("destStream was null")
                    continue
                }

                fileExists = this.fileExistsOnPath(hostPath, destinationFileName)
                m_aasdk.Log.Trace("fileExists = ${fileExists} '${destinationFileOnShare}'")
            } catch(Exception ex) {
                if(ex.message.contains("STATUS_OBJECT_NAME_COLLISION") && !overwriteExisting) {
                    m_aasdk.Log.Trace("Skipping upload because '${destinationFileOnShare}' already exists")
                    fileExists = true
                }
                if(ex.message.contains("STATUS_DISK_FULL")) {
                    m_aasdk.Log.Error("Unable to upload file. Destionation disk is full!")
                    m_aasdk.Log.Trace("Calling deleteFile() to remove file")
                    deleteFile(hostPath, destinationFileName)
                    fileExists = false
                    attempts = retries + 1
                }
                m_aasdk.Log.Error("Unable to upload file: ${ex.message}")
                sleep(1000)
            } finally {
                attempts++
                if(!fileExists) {
                    sleep(1000)
                }
                if(null != destStream) {
                    m_aasdk.Log.Trace("closing destStream")
                    destStream.close()
                }
                if(null != fileInputStream) {
                    m_aasdk.Log.Trace("closing fileInputStream")
                    fileInputStream.close()
                }
                if(null != theDestinationFile) {
                    m_aasdk.Log.Trace("closing theDestinationFile")
                    theDestinationFile.close()
                }
            }
        }
        m_aasdk.Log.Trace("SmbFilesTwo.uploadFile().fileExists: ${fileExists}")
        return fileExists
    }

    boolean downloadDirectory(String sourceDir, String destinationDir) {
        hostPath = escapeForwardSlashes(sourceDir)

        boolean theResult = true
        String sanitizedDestinationDir = sanitizeLocalPath(destinationDir)

        if(!checkIfRemotePathExists()) {
            m_aasdk.Log.Warn("Remote path does not exist: ${hostPath}")
            return false
        }

        ArrayList<FileIdBothDirectoryInformation> theList = new ArrayList<FileIdBothDirectoryInformation>()
        String sharePath = getPathOnShare()
        try {
            theList = getShare().list(sharePath)
        } catch (Exception ex) {
            m_aasdk.Log.Warn("downloadDirectory() Caught Exception: ${ex.message}")
            if(ex.message.contains("STATUS_OBJECT_NAME_NOT_FOUND")) {
                return false
            }
        }

        theList.forEach {
            if (it.fileName == "." || it.fileName == "..") {
                m_aasdk.Log.Trace("Eating current dir or parent dir ${it.fileName}")
            } else if(isDirectory(it)) {
                String nextSrcPath = sourceDir + "\\" + it.getFileName()
                String finalDestinationDir = sanitizedDestinationDir + "/" + it.getFileName()
                m_aasdk.Log.Trace("nextSrcPath: ${nextSrcPath} finalDestinaionDir ${finalDestinationDir}")
                theResult &= downloadDirectory(nextSrcPath, finalDestinationDir)
            } else {
                theResult &= downloadFile(sourceDir, sanitizedDestinationDir, it.getFileName())
            }
        }

        return theResult
    }

    private ArrayList<String> remoteListing(String sourceDir, SmbFilesTwo smb, boolean listFiles = true) {
        hostPath = escapeForwardSlashes(sourceDir)
        ArrayList<String> fileNames = new ArrayList<String>()

        if(!checkIfRemotePathExists()) {
            m_aasdk.Log.Warn("Remote path does not exist: ${hostPath}")
            return null
        }

        ArrayList<FileIdBothDirectoryInformation> theList = new ArrayList<FileIdBothDirectoryInformation>()
        String sharePath = getPathOnShare()
        try {
            theList = getShare().list(sharePath)
        } catch(Exception ex) {
            m_aasdk.Log.Warn("downloadDirectory() Caught Exception: ${ex.message}")
            if(ex.message.contains("STATUS_OBJECT_NAME_NOT_FOUND")) {
                return null
            }
        }

        theList.forEach {
            if(listFiles) {
                if(it.fileName == "." || it.fileName == "..") {
                    m_aasdk.Log.Trace("Eating current dir or parent dir ${it.fileName}")
                } else if(isDirectory(it)) {
                    if(listFiles) {
                        m_aasdk.Log.Info("Current dir name is ${it.getFileName()}")
                    }
                } else {
                    fileNames.add(it.getFileName())
                }
            } else {
                if(it.fileName == "." || it.fileName == "..") {
                    m_aasdk.Log.Trace("Eating current dir or parent dir ${it.fileName}")
                } else if(isDirectory(it)) {
                    m_aasdk.Log.Info("Current dir name is ${it.fileName}")
                    fileNames.add(it.fileName)
                }
            }
        }

        return fileNames
    }

    public ArrayList<String> remoteDirectoryList(String sourceDir, SmbFilesTwo smb) {
       return remoteListing(sourceDir, smb, false)
    }

    public ArrayList<String> remoteFileList(String sourceDir, SmbFilesTwo smb) {
        return remoteListing(sourceDir, smb, true)
    }


    boolean uploadDirectory(String sourceDir, String destinationDir) {
        hostPath = escapeForwardSlashes(sourceDir)

        boolean theResult = true

        ArrayList<java.io.File> theArrayList = new java.io.File(sourceDir).listFiles()
        if(null != theArrayList) {
            theArrayList.forEach {
                if(it.isDirectory()) {
                    String finalDestinationDir = escapeForwardSlashes(destinationDir + "/" + it.name.toString())
                    theResult &= uploadDirectory(it.toString(), finalDestinationDir)
                } else {
                    theResult &= uploadFile(sourceDir, destinationDir, it.name)
                }
            }
        } else {
            m_aasdk.Log.Warn("Source Directory does not exist: ${sourceDir}")
            theResult = false
        }

        return theResult
    }

    private static String sanitizeLocalPath(String localPath) {
        localPath = escapeForwardSlashes(localPath)
        //m_aasdk.Log.Trace("LOCBefore: " + localPath)

        while(localPath.endsWith("/")) {
            localPath = localPath.substring(0, localPath.length()-1)
        }

        localPath = escapeForwardSlashes(localPath)

        // Trim trailing slashes in finalPath... again
        while(localPath.endsWith("/")) {
            localPath = localPath.substring(0, localPath.length()-1)
        }
        localPath = escapeForwardSlashes(localPath)

        //m_aasdk.Log.Trace("LOCAfter:  " + localPath)
        return localPath
    }

    private static String sanitizeSharePath(String hostPath) {
        String p = sanitizeLocalPath(hostPath)
        if(hostPath.length() > 2 && hostPath.substring(1, 2) == ":") {
            p = hostPath.substring(0, 1) + "\$" + hostPath.substring(2)
        }
        int first = p.indexOf(SLASH)
        int last = p.lastIndexOf(SLASH)
        if (first == last && p.endsWith(String.valueOf(SLASH)))
            p = p.substring(0, p.length() - 1)
        return p
    }

    private static String escapeForwardSlashes(String thePath) {
        while(thePath.contains('/')) {
            thePath = thePath.replace('/', SLASH)
        }
        while(thePath.contains(SLASH + SLASH)) {
            thePath = thePath.replace(SLASH + SLASH, SLASH)
        }

        return thePath
    }

    private String getPathOnShare() {
        String sharePath = sanitizeSharePath(hostPath)
        if (sharePath.endsWith(String.valueOf(SLASH)))
            sharePath = sharePath.substring(0, sharePath.length() - 1)
        int i = sharePath.indexOf(SLASH)
        if (i != -1)
            sharePath = sharePath.substring(i + 1, sharePath.length())
        else
            sharePath = EMPTY

        return sharePath
    }

    private boolean checkIfRemotePathExists() {
        try {
            String shareName = getShareNameFromFullPath(sanitizeSharePath(hostPath))
            getSession().connectShare(shareName)
        } catch (Exception ex) {
            m_aasdk.Log.Warn("checkIfRemotePathExists() Exception: ${ex.getMessage()}")
            if(ex.message.contains("STATUS_OBJECT_NAME_NOT_FOUND")) {
                return false
            }
        }
        return true
    }

    private static String getShareNameFromFullPath(String sharePath) {
        int i = sharePath.indexOf(SLASH)
        if (i != -1)
            return sharePath.substring(0, i)
        return sharePath
    }

    private DiskShare getShare() {
        Share my_share = null
        String shareName = getShareNameFromFullPath(sanitizeSharePath(hostPath))
        //m_aasdk.Log.Trace("Connecting to share: ${shareName}")

        try {
            my_share = getSession().connectShare(shareName)
        } catch (Exception ex) {
            m_aasdk.Log.Error("getShare() Exception(${shareName}): ${ex.getMessage()}")
        }
        if (null == my_share || !(my_share instanceof DiskShare)) {
            //m_session.close()
            throw new RuntimeIOException("The share " + shareName + " is not a disk share")
        }
        return (DiskShare) my_share
    }

    private static boolean isDirectory(FileIdBothDirectoryInformation theInfo) {
        FileAttributes mask = FileAttributes.FILE_ATTRIBUTE_DIRECTORY
        return isSet(theInfo.getFileAttributes(), mask)
    }

    //@Override
    private boolean mkdirs() {
        boolean toRet = true
        ArrayList<String> paths = getPathListFromOuterToInner(getPathOnShare())
        m_aasdk.Log.Trace("SmbFilesTwo.mkdirs() ${paths}")
        paths.each { p ->
            try {
                if(!getShare().folderExists(p)) {
                    m_aasdk.Log.Trace("Folder does not exist: *${p}*")
                    getShare().mkdir(p)
                }
            } catch(Exception e) {
                m_aasdk.Log.Warn("Exception: mkdirs() cannot create dir: ${p}")
                m_aasdk.Log.Trace("Exception: ${e.getMessage()}")
                toRet &= false
            }
        }
        return toRet
    }

    private static ArrayList<String> getPathListFromOuterToInner(String sharePath) {
        ArrayList<String> toRet = new ArrayList<String>()
        String path = EMPTY
        ArrayList<String> split = sharePath.split("\\\\")
        split.each { s ->
            path = path + (path.isEmpty() ? EMPTY : SLASH) + s
            if(!path.isEmpty()) {
                toRet.add(path)
            }
        }
        return toRet
    }

    void finalize() {
        try {
            if(null != m_session) {
                m_session.close()
            }
        } catch (NullPointerException ignore) {
        } catch (Exception ex) {
            if(!ex.getMessage().startsWith("Cannot write SMB2_LOGOFF")) {
                m_aasdk.Log.Trace("Exception calling m_session.close(): ${ex}")
            }
        }
        m_session=null

        try {
            if(null != m_connection) {
                m_connection.close()
            }
        } catch (Exception ex) {
            m_aasdk.Log.Trace("Exception calling m_connection.close(): ${ex}")
        }
        m_connection=null
    }

    public boolean uploadFileSFTP(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries){
        return false
    }
}
