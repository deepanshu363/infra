package com.mcafee.mis.aasdk.common

import org.apache.commons.lang.StringUtils
import org.eclipse.jgit.api.CloneCommand;
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.TransportCommand
import org.eclipse.jgit.api.TransportConfigCallback
import org.eclipse.jgit.transport.Transport
import org.eclipse.jgit.transport.TransportHttp
import org.eclipse.jgit.api.errors.GitAPIException
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import org.eclipse.jgit.api.errors.JGitInternalException;

import groovyx.net.http.HttpResponseDecorator
import groovyx.net.http.ContentType
import org.apache.commons.io.FileUtils

class GIT {
    static Core m_aasdk

    GIT(Core aasdk) {
        m_aasdk = aasdk
    }

    static boolean cloneGitRepository(Credential gitCreds, String sourceUrl, String destinationDirectory, String branch = null) throws IOException {
         boolean toRet = false
         String username =  gitCreds.username
         String password = gitCreds.password

         CloneCommand cloneCommand = Git.cloneRepository()
                 .setURI(sourceUrl)
                 .setDirectory(new File(destinationDirectory))
                 .setTimeout(60)
                 .setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, password))
                 .setTransportConfigCallback({Transport transport ->
                     if (transport instanceof TransportHttp) {
                         ((TransportHttp) transport).setPreemptiveBasicAuthentication(username, password)
                     }
                 } as TransportConfigCallback)
         if (!StringUtils.isEmpty(branch)) {
             m_aasdk.Log.Debug("cloneGitRepository: setting branch to ${branch}")
             cloneCommand.setBranch(branch)
         }
         addAuth(cloneCommand, username, password)
         try {
             Git localRepository = cloneCommand.call()
             localRepository.close()
             toRet = true
         } catch(Exception e) {
             m_aasdk.Log.Error("cloneGitRepository failed while cloning repository")
             m_aasdk.Log.Debug("cloneGitRepository internal failure: ${e.getClass().getName()}")
         }

        return toRet
    }

    static boolean cloneGitTagRepository(Credential gitCreds, String sourceUrl, String destinationDirectory, String branch , boolean release = true) throws IOException {

        String username = gitCreds.username
        String password = gitCreds.password
        try {
            CloneCommand command = Git.cloneRepository();
            command.setBranch(branch);
            if(release) {
                command.setBranchesToClone(
                        Collections.singletonList("refs/tags/" + branch));
            } else {
                command.setBranchesToClone(
                        Collections.singletonList("refs/heads/" + branch));
            }
            command.setDirectory(new File(destinationDirectory));
            command.setURI(sourceUrl);
            addAuth(command, username, password)

            Git localRepository = command.call();
            localRepository.close()
        } catch(Exception e) {
            if(e instanceof GitAPIException) {
                m_aasdk.Log.Error("Error cloning to local file system" + e.message)
                m_aasdk.Log.Trace(e)
            }
            if(e instanceof JGitInternalException) {
                m_aasdk.Log.Error("Destination path ${destinationDirectory} already exists : " + e.message)
                m_aasdk.Log.Trace(e)
            }
            return false
        }
        return true

    }

    protected static void addAuth(TransportCommand command, String username, String password) {
        command.setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, password))
    }

    static String downloadReleaseAsset(Credential gitCreds, Map<String, String> assetDetails, String destFolder) {
        // Note - keep libs minimal, hence not using the lib "org.kohsuke.github.GH*"
        String apiUrl = assetDetails.get("apiUrl", "https://github-lvs.${m_aasdk.Config.getCorpzoneDomain()}/api/v3")
        String repoName = assetDetails.get("repoName", "newco/epo-cloudsaas-cli")
        String tagName = assetDetails.get("tagName", "latest")
        String assetName = assetDetails.get("assetName", "mvepoawsctl_windows_amd64.zip")
        String releaseUrlString = "${apiUrl}/repos/${repoName}/releases/tags/${tagName}"
        String destPath
        m_aasdk.Log.Debug("GIT.downloadReleaseAsset(): Enumerating ${releaseUrlString} to locate requested asset=${assetName}")

        // Locate asset URL i.e determine asset id
        // Using AASDKHTTPBuilder instead of RESTClient so I can reuse object later to download asset
        // ContentType: "application/vnd.github.v3.raw"
        // Example asset URL - https://github-lvs.corpzone.internalzone.com/api/v3/repos/newco/epo-cloudsaas-cli/releases/assets/8602
        // TODO: Check if we need a try-catch
        Map requestedAsset
        AASDKHTTPBuilder httpBuilder
        try {
            httpBuilder = new AASDKHTTPBuilder(new URL(releaseUrlString), false, ContentType.ANY, Constants.minutesToMilliseconds(1) )
        } catch (Exception ex) {
            m_aasdk.Log.Error("GIT.downloadReleaseAsset(): Error connecting to releaseUrlString=${releaseUrlString}, ${ex.getMessage()}")
            return false
        }

        // Try to locate the GIT asset. note: Double checking the object just to be safe for now
        if (httpBuilder) {
            httpBuilder.setHeaders(["Authorization": "Bearer ${gitCreds.password}"])
            httpBuilder.get(contentType: ContentType.JSON) {HttpResponseDecorator resp, Map json ->
                if (resp.getStatusLine().getReasonPhrase() == "OK") {
                    requestedAsset = json.get("assets", []).find { asset ->
                        asset.get("name", "").toLowerCase() == assetName
                    }
                } else {
                    m_aasdk.Log.Error("GIT.downloadReleaseAsset(): Unexpected GET response on releaseUrlString=${releaseUrlString}, ${resp.properties.toMapString()}")
                }
            }
        } else {
            m_aasdk.Log.Warn("GIT.downloadReleaseAsset(): Error connecting to releaseUrlString=${releaseUrlString}")
        }

        // Download the asset by its URL. Reuse httpBuilder until we hit issues
        if (requestedAsset && requestedAsset.get("url")) {
            destPath = Helper.joinPaths(destFolder, assetName)
            m_aasdk.Log.Info("GIT.downloadReleaseAsset(): Attempting to GET assetUrlString=${requestedAsset.get("url")} to destPath=${destPath}")
            try {
                FileUtils.forceMkdir(new File(destFolder))
                httpBuilder.setUri(new URL(requestedAsset.get("url")))
                httpBuilder.get(contentType: requestedAsset.get("content-type", ContentType.BINARY)) { HttpResponseDecorator resp, InputStream inStream ->
                    if (resp.getStatusLine().getReasonPhrase() == "OK") {
                        FileUtils.copyInputStreamToFile(inStream, new File(destPath))
                    } else {
                        destPath = null
                        m_aasdk.Log.Error("GIT.downloadReleaseAsset(): Unexpected GET response on assetUrlString=${requestedAsset.get("url")}, ${resp.properties.toMapString()}")
                    }
                }
            } catch (Exception ex) {
                m_aasdk.Log.Error("GIT.downloadReleaseAsset(): Error downloading assetUrlString=${requestedAsset.get("url")} to destPath=${destPath}, ${ex.getMessage()}")
                destPath = null
            }
        } else {
            m_aasdk.Log.Error("GIT.downloadReleaseAsset(): Error getting requested asset ${assetDetails.toMapString()}")
        }

        if (httpBuilder) {
            httpBuilder.shutdown()
        }
        return destPath
    }
}