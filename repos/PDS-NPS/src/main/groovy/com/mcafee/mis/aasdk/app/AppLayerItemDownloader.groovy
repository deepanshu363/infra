package com.mcafee.mis.aasdk.app

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.remoting.HttpsFiles
import com.mcafee.mis.aasdk.os.remoting.SmbFilesTwo
import org.apache.commons.lang.StringUtils
import org.apache.commons.lang3.SystemUtils

import java.util.concurrent.TimeUnit

class AppLayerItemDownloader {

    private static Core m_aasdk = null
    private AppLayerItem m_appLayerItem = null
    //private static Credential corpzoneCreds = null
    //private static boolean popualateCacheBeforeWeLeave = false
    private boolean m_useOriginalSource = false
    private boolean m_useCache = true
    private boolean m_noDownload = false
    private static String m_ziplock = "Zip Lock"

    public static final String SLASH = "\\\\"

    AppLayerItemDownloader(Core aasdk, AppLayerItem appLayerItem) {
        m_aasdk = aasdk
        m_appLayerItem = appLayerItem
        m_useOriginalSource = (null != m_aasdk.Config.getUserParamItem("USE_ORIGINAL_ARTIFACT_SOURCE"))
        m_useCache = null !=  m_aasdk.Config.getAppLayerCacheLocation()
        m_noDownload = false
        //m_useCache = false
        appLayerItem.attrs.each {
            if(it.toString().toLowerCase().contains("skipdownload")) {
                m_aasdk.Log.Trace("I am here for ${appLayerItem}")
                m_noDownload = true
            }
        }
    }
    /*
    static Credential getCorpzoneCreds() {
        if (null == corpzoneCreds) {
            corpzoneCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CDASERVICE)
        }
        return corpzoneCreds
    }

    static String fullCacheFolder(AppLayerItem itemData) {
        return m_aasdk.getConfig().getAppLayerCacheLocation() + '/' + itemData.relativeCacheFolder()
    }
     */

    String fullCachePath(boolean getHttpPath = false) {
        Config config = m_aasdk.getConfig()
        String cacheLoc = config.getCaasFQDNEx(config.getJmsHost())
        if(getHttpPath) {
            cacheLoc = cacheLoc.replace("CDA-Artifacts", "")
            cacheLoc = cacheLoc.replace(Constants.StageCacheFQDN, Constants.StageCacheHostname + "." + Constants.InfrastructureDomain)
            cacheLoc = cacheLoc.replace(Constants.ProdCacheFQDN, Constants.ProdCacheHostname + "." + Constants.InfrastructureDomain)
            URL theUrl = new URL("http:" + cacheLoc + '/' + m_appLayerItem.relativeCachePath())
            return theUrl.toExternalForm()
        }
        return cacheLoc + '/' + m_appLayerItem.relativeCachePath()
    }

    private String pullDirectlyFromCache(int retries = 3) {
        String downloadedFile = null
        String forStarters = m_aasdk.Helper.sanitizeRemotePath(fullCachePath())
        m_aasdk.Log.Trace("pullDirectlyFromCache(): forStarters = ${forStarters}")
        while(forStarters.contains("\\")) {
            forStarters = forStarters.replace("\\", '/')
        }
        m_aasdk.Log.Trace("pullDirectlyFromCache(): forStarters = ${forStarters}")
        URL theUrl = new URL("file:" + forStarters)
        m_aasdk.Log.Trace("pullDirectlyFromCache(): theUrl = ${theUrl}")

        Credential creds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.CACHE)
        SmbFilesTwo files = null
        try {
            files = new SmbFilesTwo(theUrl.getHost(), null, creds.getUsername(), creds.getPassword(), m_aasdk)
            files.overwriteExisting = true
            ArrayList<String> pathFinder = theUrl.getPath().tokenize("/")
            pathFinder.removeAt(pathFinder.size() - 1)
            String serverPath = pathFinder.join('/')
            serverPath = serverPath.replace('/', "\\")
            File fullLocalPath = new File(localPathToDownloadArtifact(SystemUtils.IS_OS_LINUX))
            String fileName = fullLocalPath.getName()
            String destinationPath = fullLocalPath.getParentFile().getPath()

            m_aasdk.Log.Info("SourceDir to download fromm ${theUrl.getHost()}: ${serverPath}")
            int maxRetries = retries // Use the 'retries' value passed to the method
            long waitTimeMillis = 5 * 60 * 1000L // 5 minutes in milliseconds
            for(int attempt = 1; attempt <= maxRetries; attempt++) {
                try {
                    m_aasdk.Log.Info("Download attempt ${attempt} of ${maxRetries} for: ${fileName}")

                    if(files.downloadFile(serverPath, destinationPath, fileName, 1)) {

                        // SUCCESS!
                        downloadedFile = m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX, destinationPath, fileName)
                        m_aasdk.Log.Info("Successfully downloaded ${downloadedFile} on attempt ${attempt}")
                        return downloadedFile // Return the path and exit the method

                    } else {
                        // Download failed gracefully (returned false)
                        m_aasdk.Log.Warn("Download attempt ${attempt} failed (returned false).")
                    }
                } catch(Exception ex) {
                    // Download failed with an exception
                    m_aasdk.Log.Warn("Download attempt ${attempt} failed with exception: ${ex.message}", ex)
                }

                // If we are here, the download failed. Wait before retrying.
                if(attempt < maxRetries) {
                    m_aasdk.Log.Info("Waiting 5 minutes before next retry...")
                    try {
                        Thread.sleep(waitTimeMillis)
                    } catch(InterruptedException ie) {
                        m_aasdk.Log.Warn("Download retry wait was interrupted. Aborting retries.")
                        Thread.currentThread().interrupt() // Restore the interrupted status
                        return null // Abort and exit
                    }
                }
            }
            m_aasdk.Log.Error("Unable to download from original location after ${maxRetries} attempts: ${serverPath}")
            return null

        } catch(Exception setupEx) {
            // This catches fatal errors during setup (e.g., new SmbFilesTwo, path logic)
            m_aasdk.Log.Error("Fatal error during download setup: ${setupEx.message}", setupEx)
            return null
        } finally {
            if(null != files) {
                files.finalize()
            }
        }
    }


    public String downloadFromCache(int retries = 3) {
        String downloadedFile = localPathToDownloadArtifact(SystemUtils.IS_OS_LINUX)
        m_aasdk.Log.Debug("downloadedFile is ${downloadedFile}")
        File leftMost = new File(downloadedFile)
        if(!leftMost.exists()) {
            m_aasdk.Log.Debug("downloadedFile does not exist!")
            downloadedFile = pullDirectlyFromCache(retries)
            if(StringUtils.isEmpty(downloadedFile)) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERLOCATE, m_appLayerItem.artifactIdAndVbp)
            }
        } else {
            m_aasdk.Log.Debug("downloadedFile does exist.")
        }

        String expectedLocalExtractedPath = localPathToActualArtifact(SystemUtils.IS_OS_LINUX)
        // Short circuit early if we already have what we need...
        if(new File(expectedLocalExtractedPath).exists()) {
            m_aasdk.Log.Trace("expectedLocalExtractedPath file exists! ${expectedLocalExtractedPath}")
            return expectedLocalExtractedPath
        } else {
            m_aasdk.Log.Trace("expectedLocalExtractedPath does not exist. ${expectedLocalExtractedPath}")
        }

        String artifactPath = unzipToGetArtifacts()
        m_aasdk.Log.Trace("artifactPath: ${artifactPath}")
        return artifactPath
    }

    public String localPathToDownloadArtifact(boolean isLinux = SystemUtils.IS_OS_LINUX) {
        //return m_aasdk.Config.getAppLayerItemDownloadDirectory(m_appLayerItem) + '\\' + m_appLayerItem.relativeArtifactPath()
        String asdf = m_aasdk.Helper.joinPaths(isLinux, m_aasdk.Config.getAppLayerItemDownloadDirectory(m_appLayerItem, isLinux), m_appLayerItem.relativeArtifactPath())
        return asdf
    }

    public String localPathToActualArtifact(boolean isLinux = SystemUtils.IS_OS_LINUX) {
        //return m_aasdk.Config.getAppLayerItemDownloadDirectory(m_appLayerItem) + '\\' + m_appLayerItem.relativeLocalPathToActualArtifact()
        String asdf = m_aasdk.Helper.joinPaths(isLinux, m_aasdk.Config.getAppLayerItemDownloadDirectory(m_appLayerItem, isLinux), m_appLayerItem.relativeLocalPathToActualArtifact())
        return asdf
    }


    private unzipToGetArtifacts() {
        String expectedLocalExtractedPath = localPathToActualArtifact(SystemUtils.IS_OS_LINUX)
        m_aasdk.Log.Debug("expectedLocalExtractedPath: ${expectedLocalExtractedPath}")

        String destinationDir = m_aasdk.Config.getAppLayerItemDownloadDirectory(m_appLayerItem, SystemUtils.IS_OS_LINUX)
        ArrayList<String> curPathSplit = m_appLayerItem.path.split(SLASH)
        String extractedArtifactPath = null

        while(null == extractedArtifactPath && curPathSplit.size() > 0 && m_appLayerItem.countZips(curPathSplit.join(File.separator)) > 0 && expectedLocalExtractedPath != extractedArtifactPath) {
            if(new File(expectedLocalExtractedPath).exists()) {
                m_aasdk.Log.Debug("expectedLocalExtractedPath file exists (while loop)!")
                //extractedArtifactPath = expectedLocalExtractedPath
                return expectedLocalExtractedPath
            }

            String zipToDirectoryConversion = curPathSplit.getAt(0)
            if(m_appLayerItem.countZips(curPathSplit.getAt(0)) > 0 && curPathSplit.getAt(0).length() > 4) {
                zipToDirectoryConversion = curPathSplit.getAt(0).substring(0, curPathSplit.getAt(0).length() - 4) + "_zip"
            }

            String unzipDir = m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX, destinationDir, zipToDirectoryConversion)
            String unzipFile = m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX, destinationDir, curPathSplit.getAt(0))

            m_aasdk.Log.Debug("unzipDir: ${unzipDir}")
            if(!new File(unzipDir).exists()) {
                m_aasdk.Log.Debug("unzipDir does not exist: ${unzipDir}")
                if(!unzipHelper(unzipFile, unzipDir, SystemUtils.IS_OS_LINUX)) {
                    m_aasdk.Log.Info("First unzip failed. Cleaning directory and trying one last time...")
                    new File(unzipDir).deleteDir()
                    if (!unzipHelper(unzipFile, unzipDir)) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, "Permanent unzip failure for ${unzipFile}")
                    }
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, "Unable to unzip ${curPathSplit.getAt(0)} to ${destinationDir}")
                }
            }

            // push onto the destinationDir stack
            m_aasdk.Log.Trace("destDir: ${destinationDir}")
            // If the destinationDir already ends with our <file>_zip directory name, do not add it again.
            if(!destinationDir.endsWith(zipToDirectoryConversion)) {
                destinationDir = m_aasdk.Helper.joinPaths(SystemUtils.IS_OS_LINUX, destinationDir, zipToDirectoryConversion)
            }
            m_aasdk.Log.Trace("destDir Now: ${destinationDir}")

            m_aasdk.Log.Debug("curPathSplit before: ${curPathSplit.join("zzz")}")
            curPathSplit.removeAt(0)
            m_aasdk.Log.Debug("curPathSplit after: ${curPathSplit.join("zzz")}")

            m_aasdk.Log.Debug("expectedLocalExtractedPath: ${expectedLocalExtractedPath}")
            if(new File(expectedLocalExtractedPath).exists()) {
                m_aasdk.Log.Debug("potentialFinalPath does exist! ${expectedLocalExtractedPath}")
                extractedArtifactPath = expectedLocalExtractedPath
            } else {
                m_aasdk.Log.Debug("potentialFinalPath does not exist!")
            }
        }
        return extractedArtifactPath
    }


    private boolean unzipHelper(String sourceZipFile, String unzipDir, boolean isLinux = SystemUtils.IS_OS_LINUX) {
        m_aasdk.Log.Debug("unzipDir: ${unzipDir} does not exist... so unzip ${sourceZipFile} to it.")
        try {
            String pathTo7ZipExe = m_aasdk.Config.joinPaths(m_aasdk.getConfig().projectRoot, "appLayer", "7-Zip", "7z.exe")
            /*
                The below command is to work-around stupid groovy behavior.
                String.execute() command internally tokanizes wrongly, so if you have two spaces in your input path, it becomes a single space and will cause your command to fail
                To work around this, we should use an array for execute.
             */
            String[] unzipCommand = [ "${pathTo7ZipExe}", "e", "${sourceZipFile}", "-o${unzipDir}", "-aoa", "-spf" ]
            if(isLinux) {
                unzipCommand = ["/usr/bin/unzip", "-o", "${sourceZipFile}", "-d ${unzipDir}"]
            }
            boolean unzipOutcome = false
            synchronized(m_ziplock) {
                Process installProc = unzipCommand.execute()
                unzipOutcome = installProc.waitFor(600, TimeUnit.SECONDS)
                if(!unzipOutcome) {
                    m_aasdk.Log.Info("Unzip command: " + unzipCommand.toString())
                    String zipExitOutcome = "CAUSE UNKNOWN"
                    try {zipExitOutcome=installProc.exitValue().toString()} catch(Exception ignored) {zipExitOutcome="STILL RUNNING"}
                    m_aasdk.Log.Error("Timed out waiting for unzip: "+zipExitOutcome)
                }
            }
            if (!unzipOutcome) {
                return false
            }
            if(!isLinux) {
                Thread.sleep(5000)
            }
        } catch(Exception e) {
            m_aasdk.Log.Trace("Caught exception in unzipHelper(): ${e}")
            if(null == m_aasdk.Log.lastFatal) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_DOWNLOAD, "Caught exception in downloadAppLayerItem(): ${e}")
            }
        }
        return true
    }
}
