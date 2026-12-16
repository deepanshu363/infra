//file:noinspection GrUnnecessaryPublicModifier
//The above line eliminates warnings about unnecessary public modifiers on methods that are implicitly public
package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.appservers.HXServerBase
import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.os.Machine

/**
 * Common HXModule installation and configuration
 */
class HXModuleBase extends Application {
    HXModuleBase(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }
    //HXAgentBase class for all HXModule installations.  It should not be directly instantiated. Derived classes are as follows:
    //HXModuleApiDocs:  Api module product for HX

    //Figure out what CMS files exist in the local folderPath
    @SuppressWarnings('DuplicatedCode')
    protected static List<String> getCMSFileList( String folderPath ) {
        List<String> cmsFileList = null  //return value.  Null if folder doesn't exist, empty if no files with extension cms
        File folder = new File(folderPath)
        if (folder.exists()) {
            cmsFileList = new ArrayList<String>()
            folder.listFiles(new FilenameFilter()
            {
                @SuppressWarnings('GrUnnecessaryPublicModifier')
                public boolean accept(File dir, String name) {
                    if (name.toLowerCase().endsWith(".cms")) {
                        cmsFileList.add(Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, folderPath, name))
                    }
                    return false //we don't care what's in the listFiles result, so don't fill out the list even for CMS files
                }
            })
        }
        return cmsFileList
    }

    boolean doInstall(boolean upgrade = false) {
        m_aasdk.Log.Info("HXModuleBase doInstall: ${appLayerItem}")

        //Make sure we have an HXServer machine to work with at all.  If not, we can't process the CMS files in the HX Module product
        List<Machine> hxMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.HXSERVER)
        if(!hxMachine) {
            m_aasdk.log.Error("HXModuleBase.doInstall: HXSERVER role not found.  HX modules can only be installed if there is an HXServer machine!")
            return false
        }

        try {

            //Look at the artifact folder for CMS files.  If none are found, look in os specific folders for CMS files.
            //Upload found CMS files
            String artifact = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.relativeLocalPathToActualArtifact())
            String cmsPath = (new File(artifact)).getParent()
            List<String> cmsFileList = getCMSFileList(cmsPath)
            if(cmsFileList != null && !cmsFileList.isEmpty()) {
                for(String cmsFile in cmsFileList) {
                    m_aasdk.Log.Info("HXModuleBase.doInstall:  Uploading HX module CMS file ${cmsFile}")
                    if(!HXServerBase.UploadModuleCms(cmsFile, true, m_aasdk)) {
                        m_aasdk.Log.Error("HXModuleBase.doInstall:  HX module CMS file failed to upload: ${cmsFile}")
                        return false
                    }
                }
            } else {
                m_aasdk.Log.Error("HXModuleBase.doInstall: CMS file could not be located in ${cmsPath}")
                return false
            }
        } catch (Exception ex) {
            m_aasdk.Log.Error("HXModuleBase.doInstall:  Exception in doInstall", ex)
            return false
        }

        return true
    }
}