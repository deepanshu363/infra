package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

class SWGServer extends AppServer {
    SWGServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
        role = Constants.ROLE_TYPE.SWG
    }

    boolean Install() {
        boolean overallSuccess = true
        String swgType = "SWG"
        m_aasdk.Log.Info("SWG: this is the point from where installation need to begin:")
        if(m_aasdk.Config.isOnPrem()) {
            String originalIsoPath = appLayerItem.path
            if(appLayerItem.name.toUpperCase() == "SWG") {
                m_aasdk.Log.Info("Running SWG Appliance Install() in ${m_aasdk.Config.getPodType()}")

                // Machines to Deploy SWG server on
                this.machineList.each {
                    m_aasdk.Log.Info("SWG: Machine name: ${it.name}")
                }

                // Deploy the SWG Server
                this.machineList.each {oneMachine ->

                    m_aasdk.Log.Info("SWG: Beginning installation on ${oneMachine.name}")
                        m_aasdk.Log.Info("SWG: Beginning to modify ISO for ${oneMachine.name} of type ${swgType}")
                        if(!modifySWGIso(oneMachine)){
                            return false
                        }
                        oneMachine.machineInfo.cpuAllocationLimit = 6000
                        oneMachine.machineInfo.memAllocationLimit = 16000

                        m_aasdk.Log.Info("SWG: Beginning to install from ISO")
                        //overallSuccess &= doCommonOnPremAppServerProvision(2)

                        overallSuccess &= doCommonOnPremAppServerProvision(oneMachine)
                }
            }

            if(!overallSuccess) {
                m_aasdk.Log.Error("SWG: failed to install server")
                addMachineListToFailedMachines()
            }
        } else {
            m_aasdk.Log.Warn("SWG: Skipping Server Install, not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        m_aasdk.Log.Info("SWG Install: ${overallSuccess}")
        return overallSuccess
    }

    private boolean modifySWGIso(Machine targetMachine){

        boolean overallSuccess = false
        AResult res  = null
        Machine appCreateMach = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.APPCREATOR).get(0)
        String remoteBaseDir = "/tmp/swg"
        String remoteWorkDir = "${remoteBaseDir}/swg_new_iso"

        try {
            m_aasdk.Log.Info("SWG : modifying ISO")

            ArrayList<AppLayerItem> swgAppItems = m_aasdk.Config.getAppLayerItemsByName(appLayerItem.name)
            AppLayerItem swgIsoItem
            if(swgAppItems.size() > 0){
                swgIsoItem = swgAppItems.find { it.artifactId.toUpperCase().contains("ISO") && it.artifactVersion == this.appLayerItem.artifactVersion}
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"SWG: modifySWGIso() did not find ISO artifact.")
            }

            String isoPath
            if(swgIsoItem != null){
                isoPath = appLayer.downloadAppLayerItem(swgIsoItem)
                if(isoPath != null)
                    isoPath = isoPath.replace('/','\\')
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"SWG: modifySWGIso() did not find ISO artifact path.")
                return false
            }

            //upload iso to appcreate machine to unpack, set default device and DHCP, and create new iso
            m_aasdk.Log.Info("SWG: modifySWGIso() Uploading ISO to appcreate server to be modified")

            res = appCreateMach.execute("mkdir -p ${remoteWorkDir}",60)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("SWG: modifySWGIso() unable to create ISO working folder")
                return false
            }

            String isoName= appLayerItem.path

            if(!appCreateMach.uploadFile(isoPath,"${remoteBaseDir}/${isoName}")){
                m_aasdk.Log.Error("SWG: modifySWGIso() unable to upload ISO to appcreate machine")
                return false
            } else {
                m_aasdk.Log.Info("SWG: modifySWGIso() Uploaded ISO to appcreate server to be modified")

                m_aasdk.Log.Info("SWG: modifySWGso() unpack ISO and start making changes")

                ArrayList<String> cmds = new ArrayList<String>()
                cmds.add("mkdir -p /mnt/iso")
                cmds.add("mount -o loop ${remoteBaseDir}/${isoName} /mnt/iso")
                cmds.add("cp -rp /mnt/iso/. ${remoteWorkDir}")

                cmds.add("mkdir -p /mnt/initrd")
                cmds.add("mount -o loop ${remoteWorkDir}/boot/isolinux/nsinitrd /mnt/initrd")

                cmds.add("/bin/bash -c \"sed -i 's#^.*Unmount the drives#echo -e ${targetMachine.name} > \\/sysroot\\/mnt\\/new\\/etc\\/NitroGuard\\/ipsname\\n&#I' /mnt/initrd/linuxrc\"")
               

                boolean success = true
                cmds.each {cmd ->
                    m_aasdk.Log.Info("cmd: ${cmd}")
                    res = appCreateMach.execute(cmd, 300)
                    m_aasdk.Log.Info("SWG: modifySWGIso() result: ${res.resultType}, exitcode: ${res.exitCode} for cmd: ${cmd}")
                    if(res.ResultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode){
                        m_aasdk.Log.Error("SWG: modifySWGIso() unable to execute command:  ${cmd}")
                        success &= false
                    }
                }

                if(success) {
                    m_aasdk.Log.Info("SWG: modifySWGIso() Finished updating files, wait a few seconds before creating new ISO")
                    Thread.sleep(30 * 1000)

                    m_aasdk.Log.Info("SWG: modifySWGIso() create modified ISO")

                    String newIsoName = "modified-" + isoName

                    String createIsoCmd = "mkisofs -R -J -hide-rr-moved -quiet -V \"AllInOne\" -b boot/isolinux/isolinux.bin -c boot/isolinux.cat  -no-emul-boot -boot-load-size 4 -boot-info-table -o ${remoteBaseDir}/${newIsoName} ${remoteWorkDir}"

                    res = appCreateMach.execute(createIsoCmd, 600)
                    if(res.ResultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode) {
                        m_aasdk.Log.Error("SWG: modifySWGIso() unable to execute command:  ${createIsoCmd}")
                    } else {

                        m_aasdk.Log.Info("SWG: modifySWGIso() downloading updated ISO to controller")

                        String newIsoPath = isoPath.substring(0, isoPath.lastIndexOf('\\')) + "\\" + newIsoName
                        if(!appCreateMach.downloadFile("${remoteBaseDir}/${newIsoName}", newIsoPath)) {
                            m_aasdk.Log.Error("SWG: modifySDWGIso() unable to download new ISO /tmp/${isoName} from appcreate machine")
                        } else {
                            m_aasdk.Log.Info("SWG: modifySWGIso() finished downloading ISO to controller")

                            this.appLayerItem.path = newIsoName

                            overallSuccess = true
                        }
                    }
                }
            }
        } catch(Exception ex){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL,"modifySWGIso() exception occurred:  ${ex.message}")
        } finally {
            m_aasdk.Log.Info("SWG: modifySWGIso() removing working files from appcreate machine")
            ArrayList<String> cmds = new ArrayList<String>()
            cmds.add("umount /mnt/initrd")
            cmds.add("umount /mnt/iso")
            cmds.add("rm -rf ${remoteBaseDir}")

            cmds.each {cmd ->
                m_aasdk.Log.Info("cmd: ${cmd}")
                res = appCreateMach.execute(cmd, 300)
                m_aasdk.Log.Info("SWG: modifySWGIso() result: ${res.resultType}, exitcode: ${res.exitCode} for cmd: ${cmd}")
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode){
                    m_aasdk.Log.Error("SWG: modifySWGIso() unable to execute command:  ${cmd}")
                }
            }
        }

        m_aasdk.Log.Info("SWG: modifySWGIso() Finished!")
        return overallSuccess
    }

    boolean Validate() {

        m_aasdk.Log.Info("SWG: Starting server validations")


        return true
    }

}