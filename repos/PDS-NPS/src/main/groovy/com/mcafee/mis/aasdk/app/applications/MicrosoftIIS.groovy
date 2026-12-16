package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.remoting.SmbFilesTwo
import java.io.IOException
import java.io.InputStream
import org.apache.http.HttpEntity
import org.apache.http.HttpResponse
import org.apache.http.client.ClientProtocolException
import org.apache.http.client.methods.HttpGet
import org.apache.http.impl.client.CloseableHttpClient
import org.apache.http.impl.client.HttpClientBuilder
import java.security.MessageDigest


/**
 * Created by psankara on 1/30/2018.
 */
class MicrosoftIIS extends Application {
    MicrosoftIIS(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installTimeout = 3600
    }

    String m_port = 7123

    boolean doConfigure() {
        boolean overAllStatus = true
        String shareName = "websiteShare"
        m_aasdk.Log.Info("Configuration steps for Microsoft IIS Server")
        machineList.each {
            boolean status = true
            String timingName = "Configure ${appLayerItem.name} ${it.machineInfo.masterVM} ${it.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            m_aasdk.Log.StartTiming(timingName)
            String ipAddress  = it.getIPAddress()

            m_aasdk.Log.Info("ipaddress of the machine is ${ipAddress}")
            String site = "website"
            String port = m_port
            String directoryName = "C:\\website"

            //# Create a new directory
            String command = "mkdir ${directoryName}"
            AResult result = it.execute(command, 600, true)
            if((result.ResultType == Constants.RESULT_TYPE.SUCCESS)) {
                m_aasdk.Log.Info("Creating directory ${directoryName} worked ")
            } else {
                m_aasdk.Log.Info("Failed: Creating directory ${directoryName} failed with ${directoryName} ")
                status = false
                overAllStatus &= false
            }

            //# Create a new site
            command = "c:\\windows\\system32\\inetsrv\\appcmd.exe add site /name:${site} /bindings:\"http/*:${port}:\" /physicalPath:\"${directoryName}\""
            result = it.execute(command, 600, true)
            if((result.ResultType == Constants.RESULT_TYPE.SUCCESS)) {
                m_aasdk.Log.Info("Creating site ${site} worked with ${result}")
            } else {
                m_aasdk.Log.Info("Failed: Creating site ${site} failed with ${site} ")
                status = false
                overAllStatus &= false
            }


            command = "C:\\Windows\\System32\\inetsrv\\appcmd.exe set config /section:directoryBrowse /enabled:true"
            result = it.execute(command, 600, true)
            if((result.ResultType == Constants.RESULT_TYPE.SUCCESS)) {
                m_aasdk.Log.Info("Enable directory browse ${directoryName} worked with ${result}")
            } else {
                m_aasdk.Log.Error("Failed: Enable directory browse ${directoryName} failed with ${result} ")
                status = false
                overAllStatus &= false
            }

            command = "C:\\Windows\\System32\\inetsrv\\appcmd.exe stop site \"Default Web site\""
            result = it.execute(command, 600, true)
            if((result.ResultType == Constants.RESULT_TYPE.SUCCESS)) {
                m_aasdk.Log.Info("Stopping site ${site} worked ")
            } else {
                m_aasdk.Log.Error("Failed: Stopping site ${site} failed with ${result} ")
                status = false
                overAllStatus &= false
            }

            command = "C:\\Windows\\System32\\inetsrv\\appcmd.exe start site ${site} "
            result = it.execute(command, 600, true)
            if((result.ResultType == Constants.RESULT_TYPE.SUCCESS)) {
                m_aasdk.Log.Info("Starting site ${site} worked ")
            } else {
                m_aasdk.Log.Error("Failed: Starting site ${site} failed with ${result} ")
                status = false
                overAllStatus &= false
            }

            //# Give full permission to the folder created under the new site
            command = "NET SHARE ${shareName}=${directoryName} \"/GRANT:Everyone,FULL\" "
            result = it.execute(command, 600, true)
            if((result.ResultType == Constants.RESULT_TYPE.SUCCESS)) {
                m_aasdk.Log.Info("Sharing folder ${directoryName} worked with ${result}")
            } else {
                m_aasdk.Log.Error("Failed: Sharing folder ${directoryName} failed with ${result}")
                status = false
                overAllStatus &= false
            }

            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("Configure", timingName, status, it.machineInfo, appLayerItem)
        }
        return overAllStatus
    }

    boolean doValidate() {

        boolean overAllStatus = true
        String shareName = "websiteShare"
        String sharedDir = "website"

        machineList.each {

            String ipAddress  = it.getIPAddress()

            String pathTo7ZipExe = m_aasdk.getConfig().projectRoot + "/appLayer/7-Zip/7z.exe"
            String srcDirName = m_aasdk.Config.getProjectRoot() + "\\docs"

            String outputZip = m_aasdk.Config.getAutomationDir() + "\\test\\DownloadData\\bin.zip"
            m_aasdk.Log.Info("sourceDir name is ${srcDirName} and outputFile name is ${outputZip}")
            Process zipThisDirectory = "${pathTo7ZipExe} a \"${outputZip}\" \"${srcDirName}\\*\"".execute()
            zipThisDirectory.waitFor()
            if(!(zipThisDirectory.exitValue() == 0)) {
                m_aasdk.Log.Error("Failed to zip the directory ${srcDirName}, error thrown was ${zipThisDirectory.getErrorStream()}")
                return false
            }
            Credential domainCreds = it.getCredentials()
            //m_aasdk.Log.Trace("Using CORPZONE credentials ${domainCreds.username} and ${domainCreds.password} and ${domainCreds.domain}")
            SmbFilesTwo files = new SmbFilesTwo(it.fqdn, domainCreds.domain, domainCreds.username, domainCreds.password, m_aasdk)

            String nextDir = new File(outputZip).getParent()
            m_aasdk.Log.Info("next dir  name is ${nextDir}")
            String sourceDirectory =  new File(nextDir).getParent()
            m_aasdk.Log.Info("App item name is ${sourceDirectory}")
            if(!files.uploadDirectory(sourceDirectory, shareName)) {
                m_aasdk.Log.Error("Uploading IIS test directory failed")
                overAllStatus = false
            }

            m_aasdk.Log.Info("App item name is ${new File(sourceDirectory).name}")

            String url = "http://${ipAddress}:${m_port}/${new File(nextDir).name}/${new File(outputZip).name}"
            m_aasdk.Log.Info("url name is ${url}")

            String IISZipFile = m_aasdk.Config.getAutomationDir() + "\\" + new File(outputZip).name
            m_aasdk.Log.Info("url name is ${IISZipFile}")
            try {
                CloseableHttpClient client = HttpClientBuilder.create().build()
                HttpGet request = new HttpGet(url)

                HttpResponse response = client.execute(request)
                HttpEntity entity = response.getEntity()

                int responseCode = response.getStatusLine().getStatusCode()
                m_aasdk.Log.Info("Response Code: " + responseCode)

                InputStream inputStream = entity.getContent()
                FileOutputStream fileOutputStream = new FileOutputStream(new File(IISZipFile))
                int inByte
                while((inByte = inputStream.read()) != -1) {
                    fileOutputStream.write(inByte)
                }
                fileOutputStream.flush()
                inputStream.close()
                fileOutputStream.close()

                client.close()
                m_aasdk.Log.Info("File Download Completed")
            } catch(ClientProtocolException e) {
                e.printStackTrace()
            } catch(UnsupportedOperationException e) {
                e.printStackTrace()
            } catch(IOException e) {
                e.printStackTrace()
            }

            File targetFile = new File(IISZipFile)
            File sourceFile = new File(outputZip)
            if(targetFile.bytes.size() != sourceFile.bytes.size()) {
                m_aasdk.Log.Error("size of the files with names ${targetFile.name} : ${targetFile.bytes.size()} and  ${sourceFile.name} : ${sourceFile.bytes.size()} doesn't match after download ")
            } else {
                m_aasdk.Log.Info("size of the files with names ${targetFile.name} : ${targetFile.bytes.size()} and  ${sourceFile.name} : ${sourceFile.bytes.size()} matched after download ")
            }
            String targetFileHash = MessageDigest.getInstance("MD5").digest(new File(IISZipFile).bytes).encodeHex().toString()
            String sourceFileHash = MessageDigest.getInstance("MD5").digest(new File(outputZip).bytes).encodeHex().toString()
            if(targetFileHash != sourceFileHash) {
                m_aasdk.Log.Error("File hash with names ${targetFile.name} : ${targetFileHash} and  ${sourceFile.name} : ${sourceFileHash} doesn't match after download ")
            } else {
                m_aasdk.Log.Info("File hash with names ${targetFile.name} : ${targetFileHash} and  ${sourceFile.name} : ${sourceFileHash} matched after download ")
            }
        }
    }
}
