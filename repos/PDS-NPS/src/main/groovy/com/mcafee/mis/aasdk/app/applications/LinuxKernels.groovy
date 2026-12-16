package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine

/**
 * LinuxKernels configuration
 */
class LinuxKernels extends Application {
    LinuxKernels(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("LinuxKernels: ${this.appLayerItem}")
        boolean toReturn = true
        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
        theMachines.each {
            m_aasdk.Log.Info("Update Kernel oh ${it.name}")
            toReturn = deployKernelUpdate(it)
        }
        return toReturn
    }

    boolean deployKernelUpdate(Machine oneMachine = null) {
        String itemPath = appLayer.downloadAppLayerItem(appLayerItem)
        m_aasdk.Log.Info("Moving kernel file: ${itemPath}")
        String destinationFullFilePath = "/tmp/Interop/"+appLayerItem.path.toString().replace("\\","/")
        if(!oneMachine.uploadFile(itemPath, destinationFullFilePath)) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.FILE_UPLOAD, new File(itemPath).getName(), oneMachine.getName())
            return false
        }
        m_aasdk.Log.Info("Destination path on Linux machines: ${destinationFullFilePath}")
        ArrayList<String> commands = new ArrayList<String>()
        String password = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX).password
        if(appLayerItem.path.toString().toLowerCase().endsWith("deb")) {
            String kernel_version = appLayerItem.path.toString().tokenize('\\')[-1].split('.deb')[0]
            m_aasdk.Log.Trace("Kernel Version: ${kernel_version} .")
            commands.add("bash -c \"echo ${password} | sudo dpkg -i ${destinationFullFilePath}\"")
            AResult fs_uuid = oneMachine.execute('grub-probe -t fs_uuid /boot/grub', 600)
            commands.add("bash -c \"echo ${password} | sudo sed -i '/GRUB_DEFAULT=0/d' /etc/default/grub\" ")
            if(oneMachine.getOSVersion().toString().toLowerCase().contains("debian")) {
                // command to set default kernel in Debian machines
                commands.add("bash -c \"echo ${password} | sudo cat << 'EOT' >>  /etc/default/grub\n" +
                        "GRUB_DEFAULT='1>Debian GNU/Linux, with Linux ${kernel_version}-amd64'\"")
            }
            else{
                try {
                    UUID uuid = UUID.fromString(fs_uuid.result.toString());
                } catch(IllegalArgumentException exception) {
                    fs_uuid = oneMachine.execute('findmnt / -o UUID -n', 600)
                }

                if(fs_uuid.result != null) {
                    commands.add("bash -c \"echo ${password} | sudo apt --fix-broken install -y\"")
                    commands.add("bash -c \"echo ${password} | sudo cat << 'EOT' >>  /etc/default/grub\n" +
                            "GRUB_DEFAULT='gnulinux-advanced-${fs_uuid.result.toString()}>gnulinux-${kernel_version}-generic-advanced-${fs_uuid.result.toString()}'\" ")
                    commands.add("bash -c \"echo ${password} | sudo cat << 'EOT' >>  /etc/default/grub GRUB_SAVEDEFAULT=True\"")
                } else {
                    m_aasdk.Log.Warn("Unable to properly get fs_uuid. Result is null.")
                }
            }
            commands.add("bash -c \"echo ${password} | sudo update-grub\"")

        }
        else if(appLayerItem.path.toString().toLowerCase().endsWith("rpm") || appLayerItem.path.toString().toLowerCase().endsWith("zip")) {
            String kernel_version
            if(appLayerItem.path.toString().toLowerCase().endsWith("rpm")){
                kernel_version =  destinationFullFilePath.split('kernel-')[-1].split('.rpm')[0]
            } else {
                kernel_version =  destinationFullFilePath.split('kernel-')[-1].split('.zip')[0]
            }
            m_aasdk.Log.Trace("Kernel Version: ${kernel_version} .")
            if(oneMachine.getOSVersion().getDesc().toLowerCase().contains("suse")) {
                AResult fsuuid_String = oneMachine.execute("findmnt / -o UUID -n", 600)
                m_aasdk.Log.Trace("fsuuid_String: ${fsuuid_String.result}")
                if(destinationFullFilePath.toLowerCase().endsWith("zip")){
                    AResult unzipDirPath = oneMachine.execute("dirname ${destinationFullFilePath}", 600)
                    AResult unzipResult = oneMachine.execute("/usr/bin/unzip -o ${destinationFullFilePath} -d ${unzipDirPath.result}", 600)
                    if(unzipResult.ResultType == Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Info("kernel zip File location in ${oneMachine.getName()} is ${destinationFullFilePath} ")
                    } else {
                        m_aasdk.Log.Error("Unable to unzip kernel file")
                    }
                    destinationFullFilePath = destinationFullFilePath.replace("zip", "rpm")
                    commands.add("bash --login -c \"echo ${password} | sudo zypper install -y ${unzipDirPath.result}/suse-module-tools.rpm \"")
                }
                commands.add("bash --login -c \"echo ${password} | sudo zypper install --oldpackage -y ${destinationFullFilePath}\"")
                commands.add("bash -c \"echo ${password} | sudo sed -i '/GRUB_DEFAULT=saved/d' /etc/default/grub\" ")
                commands.add("bash -c \"echo ${password} | sudo cat << 'EOT' >>  /etc/default/grub\n" +
                        "GRUB_DEFAULT='gnulinux-advanced-${fsuuid_String.result}>gnulinux-" +
                        "${kernel_version}-default-advanced-${fsuuid_String.result}'\" ")
                commands.add("bash --login -c \"echo ${password} | sudo grub2-mkconfig -o /boot/grub2/grub.cfg \"")
            } else {
                commands.add("env | grep -i proxy")
                if(oneMachine.getOSVersion() == Constants.OSVERSION.ORL8X){
                    commands.add("bash --login -c \"echo ${password} | yum config-manager --set-enabled ol8_baseos_latest\"")
                    commands.add("bash --login -c \"echo ${password} | yum config-manager --set-enabled ol8_UEKR7\"")
                }
                commands.add("bash --login -c \"echo ${password} | sudo yum install ${destinationFullFilePath} -y\"")
                commands.add("bash --login -c \"echo ${password} | sudo grubby --set-default /boot/vmlinuz-${kernel_version} \"")
                if(oneMachine.getOSVersion() == Constants.OSVERSION.ORL8X){
                    commands.add("bash --login -c \"echo ${password} | yum config-manager --set-disabled ol8_baseos_latest\"")
                    commands.add("bash --login -c \"echo ${password} | yum config-manager --set-disabled ol8_UEKR7\"")
                }
            }
        }

        boolean result = true
        commands.each {
            m_aasdk.Log.Trace("executing command ${it} ON ${oneMachine.getName()}")
            AResult cmdRes = oneMachine.execute(it, 600)
            if(cmdRes.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "failed to execute command ${it}", oneMachine.name)
                result = false
            }
        }
        if(result) {
            m_aasdk.Log.Debug("Rebooting ${oneMachine.name}")
            oneMachine.reboot()
            // Wait for machine to be back after reboot
            if(!oneMachine.waitForNra(600)) {
                result = false
            }
        }
        return result
    }
}
