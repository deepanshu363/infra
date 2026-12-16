package com.mcafee.mis.aasdk.os.provision

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential


class Packer {

    private static String _vsphereServer = null
    private static String _vmFolder = null
    private static String _vsphereUser = null
    private static String _vspherePass = null
    private static Core m_aasdk

    private String _isoDataStorePath = null
    private String _cluster = null
    private String _network = null
    private String _datastore = null
    private String _vmName = null
    private String _guestOSid = null
    private String _adminUser = null
    private String _adminPass = null

    Packer(Core aasdk, String vsphereServer, String vmFolder, String isoDSPath, String cluster, String network, String dataStore, String name, String guestOsId){
        m_aasdk = aasdk
        _vsphereServer = vsphereServer
        _vmFolder = vmFolder
        _isoDataStorePath = isoDSPath
        _cluster = cluster
        _network = network
        _datastore = dataStore
        _vmName = name
        _guestOSid = guestOsId

        Credential vcCred = m_aasdk.getConfig().getCredentials(Constants.CREDENTIAL_TYPE.VSPHERE)
        _vsphereUser = "${vcCred.domain}\\\\${vcCred.username}"
        _vspherePass = vcCred.password

        Credential localLoginCred = m_aasdk.getConfig().getCredentials(Constants.CREDENTIAL_TYPE.MAC)
        _adminUser = localLoginCred.username
        _adminPass = localLoginCred.password
    }

    private String SetVarValues(Constants.OSTYPE osType, Constants.OSVERSION osVersion){

        File varsTemplateFile = new File("${m_aasdk.getConfig().getProjectRoot()}/Scripts/NewImageCreation/${osType.id}/${osVersion.id}/vars_TEMPLATE.json")

        m_aasdk.Log.Info("Using var template file: ${varsTemplateFile}")
        String templateText = varsTemplateFile.text
        templateText = templateText.replace("!!vcenter_server!!", _vsphereServer)
        templateText = templateText.replace("!!vsphere_username!!", _vsphereUser)
        templateText = templateText.replace("!!vsphere_password!!",_vspherePass)
        templateText = templateText.replace("!!vm_folder!!", _vmFolder)
        templateText = templateText.replace("!!iso datastore_path!!", _isoDataStorePath)
        templateText = templateText.replace("!!iso_name!!", "CDA-${osVersion}-x64.iso")
        templateText = templateText.replace("!!cluster!!", _cluster)
        templateText = templateText.replace("!!network!!", _network) //TODO:: Need to take a closer look at what needs to happen here
        templateText = templateText.replace("!!datastore!!", _datastore)
        templateText = templateText.replace("!!admin_username!!", _adminUser)
        templateText = templateText.replace("!!admin_password!!", _adminPass)
        templateText = templateText.replace("!!vm_name!!", _vmName)   //TODO SAR - GIVE THE VM A RANDOM TEMP NAME SINCE PACKER expects a unique name within the VCenter
        templateText = templateText.replace("!!guest_os_type!!", _guestOSid)

        File varsFile = new File("${varsTemplateFile.getParent()}/vars.json")
        m_aasdk.Log.Info("writing packer vars file ${varsFile.name}")
        if(varsFile.exists()){
            varsFile.delete()
        }
        varsFile.write(templateText)
        m_aasdk.Log.Info("created packer vars-file ${varsFile}")
        return varsFile.absolutePath
    }

    public boolean CreateVM(Constants.OSTYPE osType, Constants.OSVERSION osVersion){
        m_aasdk.Log.Info("running Packer-->CreateVM();  creating ${_vmName} in folder ${_vmFolder}")

        try {
            String varFile = SetVarValues(osType, osVersion)
            if(varFile == null) {
                m_aasdk.Log.Error("failed to create the var file to be used for the Packer command, unable to continue")
                return false
            }

            File buildFile = new File("${m_aasdk.getConfig().getProjectRoot()}/Scripts/NewImageCreation/${osType.id}/${osType.id}.json")
            if(buildFile == null) {
                m_aasdk.Log.Error("unable to find build file to be used for the Packer command, unable to continue")
                return false
            }

            //run packer
            String packerExe = "${m_aasdk.getConfig().joinPaths(m_aasdk.getConfig().getProjectRoot(), "scripts", "NewImageCreation", "packer")}\\packer.exe"
            String packerCmd = "${packerExe} build -var-file=${varFile} ${buildFile}"
            m_aasdk.Log.Debug("executing command ${packerCmd}")
            Process createImage = packerCmd.execute()
            createImage.waitFor()
            if(createImage.exitValue() != 0) {
                String procOut = m_aasdk.Config.readProcessOutput(createImage)
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "Unable to create new image. ${procOut}")
                //TODO FOR MAC 10.13 vm tools is not starting unless after the install a manual restart is performed
            }
        } catch(Exception e){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, "caught exception in Packer-->CreateVM().  Message: ${e.message}")
        }

        //TODO:  RENAME THE VM BACK TO WHAT IT ORIGINALLY WAS NAMED.
        m_aasdk.Log.Info("successfully created new vm ${_vmName}")
        return true
    }

}
