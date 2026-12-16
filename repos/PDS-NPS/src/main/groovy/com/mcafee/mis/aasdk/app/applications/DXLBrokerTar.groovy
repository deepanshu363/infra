package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.os.Machine
import org.apache.commons.io.FileUtils

class DXLBrokerTar extends Application {
    DXLBrokerTar(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        return true
    }

    boolean doConfigure() {
        return true
    }

    //If DXLBrokerTar appLayerItem is present in the config and product version != "Production", copy artifacts to s3-files for DXL Broker deployment
    boolean preInstallConfiguration(Machine controller, String targetPath) {
        try {
            AppLayerItem dxlBrokerAli = m_aasdk.Config.getAppLayerItemsByArtifactId("DXLBrokerTar").get(0)
            String dxlBrokerSrc = m_aasdk.Config.getAppLayerItemDownloadDirectory(dxlBrokerAli) + '\\' + dxlBrokerAli.relativeArtifactPath()
            File targetDir = new File(targetPath)
            targetDir.mkdirs()

            File dxlBrokerSrcFile = new File(dxlBrokerSrc)
            File dxlTarFile = new File("${targetDir}\\dxl.tar.gz")
            FileUtils.copyFile(dxlBrokerSrcFile, dxlTarFile)
            if(!dxlTarFile.exists() || dxlBrokerSrcFile.length() != dxlTarFile.length()) {
                m_aasdk.Log.Error("Unable to copy ${dxlTarFile.name} from ${dxlBrokerSrc} to ${targetDir}")
                return false
            }
            m_aasdk.Log.Info("Copied ${dxlTarFile.name} file from ${dxlBrokerSrc} to ${targetDir}")

            //Get MFEma.x86_64.rpm and MFErt.i686.rpm files for the MA version chosen in the config
            ArrayList<AppLayerItem> maAli = m_aasdk.Config.getAppLayerItemsByArtifactId("EPOAGENT3700LYNX")
            AppLayerItem maLinuxAli
            if(maAli.isEmpty()) {
                m_aasdk.Log.Warn("EPOAGENT3700LYNX artifact was not found, a different version of MA will be deployed to the DXL broker.")
            } else {
                maLinuxAli = maAli.get(0)
                String maLnxSrc = m_aasdk.Config.getAppLayerItemDownloadDirectory(maLinuxAli) + '\\' + maLinuxAli.relativeArtifactPath()
                String maLnxSrcUnzipped = maLnxSrc.replace(".zip", "_zip")
                controller.unzip(maLnxSrc, maLnxSrcUnzipped)
                File mFEmaRpm = new File("${maLnxSrcUnzipped}\\MFEma.x86_64.rpm")
                File mFErtRpm = new File("${maLnxSrcUnzipped}\\MFErt.i686.rpm")
                File targetMFEmaRpm = new File("${targetDir}\\${mFEmaRpm.name}")
                File targetMFErtRpm = new File("${targetDir}\\${mFErtRpm.name}")
                FileUtils.copyFile(mFEmaRpm, targetMFEmaRpm)
                FileUtils.copyFile(mFErtRpm, targetMFErtRpm)
                if(!targetMFEmaRpm.exists() || mFEmaRpm.length() != targetMFEmaRpm.length()) {
                    m_aasdk.Log.Error("Unable to copy ${mFEmaRpm.absolutePath} to ${targetDir}")
                    return false
                }
                if(!targetMFErtRpm.exists() || mFErtRpm.length() != targetMFErtRpm.length()) {
                    m_aasdk.Log.Error("Unable to copy ${mFErtRpm.absolutePath} to ${targetDir}")
                    return false
                }
                m_aasdk.Log.Info("Copied MFEma.x86_64.rpm and MFErt.i686.rpm files from ${maLnxSrcUnzipped} to to ${targetDir}")

                //Writing versions of DXLBroker and MFE rpms from MA's EPOAGENT3700LYNX artifact to version.txt
                File versionFile = new File("${targetDir}\\version.txt")
                versionFile.write("${dxlTarFile.name} = ${dxlBrokerAli.version}\n" +
                        "${targetMFEmaRpm.name} = ${maLinuxAli.version}\n" +
                        "${targetMFErtRpm.name} = ${maLinuxAli.version}")
            }
            return true
        } catch(Exception e) {
            m_aasdk.Log.Error("Caught an ${e.getClass().getCanonicalName()}. Message: ${e.getMessage()}")
            m_aasdk.Log.Trace(e.printStackTrace())
        }
        return false
    }

}
