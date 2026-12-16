package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine

/**
 * Exchange Mail server 2019 Configuration
 */

class ExchangeServer2019 extends Application {
    ExchangeServer2019(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        m_aasdk.Log.Info("Installing : ${this.appLayerItem}")

        boolean overallResult = true
//        String destinationFullFilePath = "C:\\Automation\\ExchangeServer2019\\" + appLayerItem.path.toString()
        String appLayerItemDir = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem)
        String sourcePath = m_aasdk.Config.joinPaths(appLayerItemDir, appLayerItem.path.toString())


        ArrayList<Thread> machineThreads = new ArrayList<Thread>()

        machineList.each {theMachine ->
            Thread eachMachine = Thread.start {
                String timingName = "Install ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                try {
                    m_aasdk.Log.StartTiming(timingName)

                    boolean install_result = installExchangeServer2019(theMachine, appLayerItemDir, sourcePath)

                    if(!install_result) {
                        return false
                    }

                } catch(Exception ex) {
                    m_aasdk.Log.Error("Exception while uploading ExchangeServer2019: ${ex.message}", ex)
                    overallResult &= false
                    m_aasdk.Log.Warn("ExchangeServer2019 Installation failed for one machine :  " + theMachine.getName())
                } finally {
                    super.addMachineStatus(theMachine, overallResult)
                    m_aasdk.Log.StopTiming(timingName)
                    m_aasdk.Config.addMachineActivity("Install", timingName, overallResult, theMachine.machineInfo, appLayerItem)
                    m_aasdk.Log.syncLog()
                }
            }

            machineThreads.add(eachMachine)
        }

        m_aasdk.Log.Info("ExchangeServer2019 Waiting for threads to complete..")
        machineThreads.each {
            it.join()
        }

        ArrayList<String> failedMachines = super.getMachinesWithStatus(false)
        if(failedMachines.size() > 0){
            m_aasdk.Log.Warn("ExchangeServer2019 Installation failed for machines: " + failedMachines.join(','))
            return false
        }
        else {
            m_aasdk.Log.Info("ExchangeServer2019 Installation Complete")
            return true
        }
    }


    // having this function allows it to jump straight to cleanup if it encounters an issue without needing a large if tree
    boolean installExchangeServer2019(Machine theMachine, String appLayerItemDir, String sourcePath)
    {
        Credential domainCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN, theMachine.getDomain())
        String pod_username = domainCreds.getUsername()
        String podnumber = m_aasdk.config.getPodNumber()



        // Get the Active Directory, but it's returned as a list. Check to see if there are no AD
        List<Machine> active_directory_list = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)
        if(active_directory_list.size() == 0)
        {
            m_aasdk.Log.Error("Couldn't get Active Directory")
            return false
        }

        Machine active_directory = active_directory_list[0]


        // get the files from the CTRL
        String zipPath = m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem) + "\\" + appLayerItem.pathInCache
        theMachine.uploadFile(zipPath, zipPath)


        m_aasdk.Log.Info("Unziping '${sourcePath}' to '${appLayerItemDir}' on ${theMachine.name}")
        boolean unzip_result = theMachine.unzip(sourcePath, appLayerItemDir)
        m_aasdk.Log.Info("Unzip result: ${unzip_result}")
        if(!unzip_result) {
            m_aasdk.Log.Error("Unable to upload or unzip OpenSSH")
            return false
        }


        // install .Net Framework 4.8
        // because the command will normally return right away, even though it's still installing, this prevents that
        String cmd_intstall_net = "\"Start /wait ${appLayerItemDir}\\ndp48-x86-x64-allos-enu.exe /norestart /q\""
        m_aasdk.Log.Info("Installing .Net 4.8 Framework, Executing '${cmd_intstall_net}' on ${theMachine.name}")
        AResult install_net_result =  theMachine.execute(cmd_intstall_net,600, true)
        m_aasdk.Log.Info(".Net 4.8 Framework result: ${install_net_result}")
        if(install_net_result.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install .Net Framework 4.8 on machine ${theMachine.getName()}, ${install_net_result}")
            return false
        }

        boolean reboot_result = theMachine.rebootAndWaitForNra()

        if(!reboot_result)
        {
            m_aasdk.Log.Error("reboot before installing IIS URL Rewrite Module failed on ${theMachine.getName()}")
            return false
        }

        // install Microsoft visual C++ 2012
        String cmd_intstall_visualC2012 = "powershell -command \"${appLayerItemDir}\\vcredist_x64.exe /quiet\""
        m_aasdk.Log.Info("Installing Microsoft visual C++ 2012, Executing '${cmd_intstall_visualC2012}' on ${theMachine.name}")
        AResult install_visualC2012 =  theMachine.execute(cmd_intstall_visualC2012,60, true)
        m_aasdk.Log.Info("Microsoft visual C++ 2012 result: ${install_visualC2012}")
        if(install_visualC2012.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install Microsoft visual C++ 2012 on machine ${theMachine.getName()}, ${install_visualC2012}")
            return false
        }

        // install Microsoft visual C++ 2013
        String cmd_intstall_visualC2013 = "powershell -command \"${appLayerItemDir}\\vcredist_x64_2013.exe /quiet\""
        m_aasdk.Log.Info("Installing Microsoft visual C++ 2013, Executing '${cmd_intstall_visualC2013}' on ${theMachine.name}")
        AResult install_visualC2013 =  theMachine.execute(cmd_intstall_visualC2013,60, true)
        m_aasdk.Log.Info("Microsoft visual C++ 2013 result: ${install_visualC2013}")
        if(install_visualC2013.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install Microsoft visual C++ 2013 on machine ${theMachine.getName()}, ${install_visualC2013}")
            return false
        }

        // install Remote Tools Administration Pack
        String cmd_intstall_remote_admin = "powershell -command \"Install-WindowsFeature RSAT-ADDS\""
        m_aasdk.Log.Info("Installing Remote Tools Administration Pack, Executing '${cmd_intstall_remote_admin}' on ${theMachine.name}")
        AResult install_remote_admin =  theMachine.execute(cmd_intstall_remote_admin,600, true)
        m_aasdk.Log.Info("Remote Tools Administration Pack result: ${install_remote_admin}")
        if(install_remote_admin.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install Remote Tools Administration Pack on machine ${theMachine.getName()}, ${install_remote_admin}")
            return false
        }

        // install Server-Media-Foundation
        String cmd_intstall_server_media = "powershell -command \"Install-WindowsFeature Server-Media-Foundation\""
        m_aasdk.Log.Info("Installing Server-Media-Foundation, Executing '${cmd_intstall_server_media}' on ${theMachine.name}")
        AResult install_server_media =  theMachine.execute(cmd_intstall_server_media,600, true)
        m_aasdk.Log.Info("Server-Media-Foundation result: ${install_server_media}")
        if(install_server_media.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install Server-Media-Foundation on machine ${theMachine.getName()}")
            return false
        }

        // install Windows Components
        String cmd_intstall_windows_components = "powershell -command \"Install-WindowsFeature Server-Media-Foundation, NET-Framework-45-Features, RPC-over-HTTP-proxy, RSAT-Clustering, RSAT-Clustering-CmdInterface, RSAT-Clustering-Mgmt, RSAT-Clustering-PowerShell, WAS-Process-Model, Web-Asp-Net45, Web-Basic-Auth, Web-Client-Auth, Web-Digest-Auth, Web-Dir-Browsing, Web-Dyn-Compression, Web-Http-Errors, Web-Http-Logging, Web-Http-Redirect, Web-Http-Tracing, Web-ISAPI-Ext, Web-ISAPI-Filter, Web-Lgcy-Mgmt-Console, Web-Metabase, Web-Mgmt-Console, Web-Mgmt-Service, Web-Net-Ext45, Web-Request-Monitor, Web-Server, Web-Stat-Compression, Web-Static-Content, Web-Windows-Auth, Web-WMI, Windows-Identity-Foundation, RSAT-ADDS\""
        m_aasdk.Log.Info("Installing Windows Components, Executing '${cmd_intstall_windows_components}' on ${theMachine.name}")
        AResult install_windows_components =  theMachine.execute(cmd_intstall_windows_components,600, true)
        m_aasdk.Log.Info("Windows Components result: ${install_windows_components}")
        if(install_windows_components.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install Windows Components on machine ${theMachine.getName()}, ${install_windows_components}")
            return false
        }

        // install Unified Communications Managed API 4.0
        String cmd_install_unified = "powershell -command \"${appLayerItemDir}\\UcmaRuntimeSetup.exe /q\""
        m_aasdk.Log.Info("Installing Unified Communications Managed API 4.0, Executing '${cmd_install_unified}' on ${theMachine.name}")
        AResult install_unified =  theMachine.execute(cmd_install_unified,600, true)
        m_aasdk.Log.Info("Unified Communications Managed API 4.0 result: ${install_unified}")
        if(install_unified.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install Unified Communications Managed API 4.0 on machine ${theMachine.getName()}, ${install_unified}")
            return false
        }

//        boolean reboot_result = reboot(theMachine)
        reboot_result = theMachine.rebootAndWaitForNra()


        if(!reboot_result)
        {
            m_aasdk.Log.Error("reboot before installing IIS URL Rewrite Module failed on ${theMachine.getName()}")
            return false
        }

        //Fails if not rebooted prior to installing
        // install IIS URL Rewrite Module
        String cmd_intstall_rewrite = "powershell -command \"${appLayerItemDir}\\rewrite_amd64_en-US.msi /quiet\""
        m_aasdk.Log.Info("Installing IIS URL Rewrite Module, Executing '${cmd_intstall_rewrite}' on ${theMachine.name}")
        AResult install_rewrite =  theMachine.execute(cmd_intstall_rewrite,600, true)
        m_aasdk.Log.Info("IIS URL Rewrite Module result: ${install_rewrite}")
        if(install_rewrite.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install IIS URL Rewrite Module on machine ${theMachine.getName()}, ${install_rewrite}")
            return false
        }

        // To perform the neccessary operations for the Exchange Server, the user has to be part of Schema Admins and Enterprise Admins, which the XYZintauto isn't part of by default.
        // NRA does run the Administrator account for the active directory server, so we just run the command to become members there
        // Add user to Schema Admins
        String cmd_schema_admin = "powershell -command \"Add-ADGroupMember -Identity 'Schema Admins' -Members ${pod_username}\""
        m_aasdk.Log.Info("Adding ${podnumber}intauto to Schema Admins group, Executing '${cmd_schema_admin}' on ${theMachine.name}")
        AResult schema_admin =  active_directory.execute(cmd_schema_admin,600, true)
        m_aasdk.Log.Info("Adding to Schema Admins group result: ${schema_admin}")
        if(schema_admin.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to add to Schema Admins on  ${theMachine.getName()}, ${schema_admin}")
            return false
        }

        // Add user to Enterprise Admins
        String cmd_enterprise_admin = "powershell -command \"Add-ADGroupMember -Identity 'Enterprise Admins' -Members ${pod_username}\""
        m_aasdk.Log.Info("Adding ${podnumber}intauto to Enterprise Admins group, Executing '${cmd_enterprise_admin}' on ${theMachine.name}")
        AResult enterprise_admin =  active_directory.execute(cmd_enterprise_admin,600, true)
        m_aasdk.Log.Info("Adding to Enterprise Admins group result: ${enterprise_admin}")
        if(enterprise_admin.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to add to Schema Admins on  ${theMachine.getName()}, ${enterprise_admin}")
            return false
        }

//        reboot_result = reboot(theMachine)
        reboot_result = theMachine.rebootAndWaitForNra()

        if(!reboot_result)
        {
            m_aasdk.Log.Error("reboot after adding Admins failed on ${theMachine.getName()}")
            return false
        }


        // install Mount ISO
        String cmd_mount_iso = "powershell -command \"Mount-DiskImage -ImagePath '${appLayerItemDir}\\ExchangeServer2019-x64-CU13.ISO'\""
        m_aasdk.Log.Info("Mount ISO, Executing '${cmd_mount_iso}' on ${theMachine.name}")
        AResult mount_iso =  theMachine.execute(cmd_mount_iso,600, true)
        m_aasdk.Log.Info("Mount ISO result: ${mount_iso}")
        if(mount_iso.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to Mount ISO machine on ${theMachine.getName()}, ${mount_iso}")
            return false
        }

        // install Prepare active directory and schema
        String cmd_prepare1 = "E:\\Setup.exe /IAcceptExchangeServerLicenseTerms_DiagnosticDataON /PrepareSchema"
        m_aasdk.Log.Info("Runing prepare1, Executing '${cmd_prepare1}' on ${theMachine.name}")
        AResult prepare1 =  theMachine.execute(cmd_prepare1,600, true)
        m_aasdk.Log.Info("prepare1 result: ${prepare1}")
        if(prepare1.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to prepare1 on machine ${theMachine.getName()}, ${prepare1}")
            return false
        }

        String cmd_prepare2 = "E:\\Setup.exe /IAcceptExchangeServerLicenseTerms_DiagnosticDataON /PrepareAD /OrganizationName:\"First Organization\""
        m_aasdk.Log.Info("Running prepare2, Executing '${cmd_prepare2}' on ${theMachine.name}")
        AResult prepare2 =  theMachine.execute(cmd_prepare2,600, true)
        m_aasdk.Log.Info("prepare2 result: ${prepare2}")
        if(prepare2.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to prepare2 on machine ${theMachine.getName()}, ${prepare2}")
            return false
        }

        String cmd_prepare3 = "E:\\Setup.exe /IAcceptExchangeServerLicenseTerms_DiagnosticDataON /PrepareAllDomains"
        m_aasdk.Log.Info("Running prepare3, Executing '${cmd_prepare3}' on ${theMachine.name}")
        AResult prepare3 =  theMachine.execute(cmd_prepare3,600, true)
        m_aasdk.Log.Info("prepare3 result: ${prepare3}")
        if(prepare3.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to prepare3 on machine ${theMachine.getName()}, ${prepare3}")
            return false
        }



        // Install server
        String cmd_install_server = "E:\\setup.exe /Mode:install /IAcceptExchangeServerLicenseTerms_DiagnosticDataOFF /Role:Mailbox"
        m_aasdk.Log.Info("Installing server, Executing '${cmd_install_server}' on ${theMachine.name}")
        AResult install_server =  theMachine.execute(cmd_install_server,(60 * 60 * 4), true)
        m_aasdk.Log.Info("Installing server result: ${install_server}")
        if(install_server.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to install server on machine ${theMachine.getName()}, ${install_server}")
            return false
        }

//        reboot_result = reboot(theMachine)
        reboot_result = theMachine.rebootAndWaitForNra()

        if(!reboot_result)
        {
            m_aasdk.Log.Error("reboot after adding Admins failed on ${theMachine.getName()}")
            return false
        }


        // verify exchange server
        //the Get-ExchangeServer command returns information about the server, but in order for powershell to know about it, we must first have it added. It also must be done after being restarted
        String cmd_verify_server = "powershell -command \"Add-PSSnapin Microsoft.Exchange.Management.PowerShell.E2010; Get-ExchangeServer\""
        m_aasdk.Log.Info("verifying Server, Executing '${cmd_verify_server}' on ${theMachine.name}")
        AResult verify_server =  theMachine.execute(cmd_verify_server,60, true)
        m_aasdk.Log.Info("Installing server result: ${verify_server}")
        if(verify_server.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to verify server ${theMachine.getName()}")
            return false
        }
        boolean configure_success = configure_exchange_server(theMachine, active_directory)
        if(!configure_success)
        {
            m_aasdk.Log.Error("configure_exchange_server failed on machine ${theMachine.getName()}")
            return false
        }

        boolean isExportCertSuccessful = exportSSLcert(theMachine)

        return true
    }

//    boolean doConfigure()
//    {
//        m_aasdk.Log.Info("Configuring Exchange server: ${this.appLayerItem}")
//
//
//        ArrayList<Machine> theMachines = appLayer.appLayerHelper.getMachinesForAppLayerItem(appLayerItem)
//        theMachines.each {theMachine ->
//            String timingName = "Configure ${appLayerItem.name} ${theMachine.machineInfo.masterVM} ${theMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
//            m_aasdk.Log.StartTiming(timingName)
//
//            boolean configure_result = configure_exchange_server(theMachine)
//
////            AResult result = theMachine.execute(command, 60, true)
//            m_aasdk.Log.StopTiming(timingName)
//            m_aasdk.Config.addMachineActivity("Configure", timingName, configure_result, theMachine.machineInfo, appLayerItem)
//            if(!configure_result) {
//                m_aasdk.Log.Error("Configuring Exchange Server failed")
//                return false
//            }
//        }
//        return true
//    }

    boolean exportSSLcert(Machine theMachine) {
        m_aasdk.Log.Info("exporting certs")
        String exportSSLCmd = "powershell -command \"Get-ChildItem -Path Cert:\\\\LocalMachine\\\\My\\\\ | where{\$_.'FriendlyName' -eq 'Microsoft Exchange'} | Export-Certificate -Type cer -FilePath C:\\\\exchange.cer -Force\""
        m_aasdk.Log.Info("verifying Server, Executing '${exportSSLCmd}' on ${theMachine.name}")
        AResult verify_cert_export =  theMachine.execute(exportSSLCmd,60, true)
        m_aasdk.Log.Info("cert export result: ${verify_cert_export}")
        if(verify_cert_export.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to export cert on machine ${theMachine.getName()}, ${verify_cert_export}")
            return false
        }
        return true
    }

    boolean configure_exchange_server(theMachine, Machine active_directory)
    {
        String active_directory_ip = active_directory.getIPAddress()



        //setup Mx Record on Active Directory
        String domain = Config.getActiveDirectoryDomainName()
        String cmd_setup_mxrecord = "powershell -command \"Add-DnsServerResourceRecordMX -Preference 10 -Name '.' -TimeToLive 01:00:00 -ZoneName '${domain}' -MailExchange '${theMachine.name}.${domain}'\""
        m_aasdk.Log.Info("Creating MX record, Executing '${cmd_setup_mxrecord}' on ${active_directory.name}")
        AResult setup_mxrecord =  active_directory.execute(cmd_setup_mxrecord,60, true)
        m_aasdk.Log.Info("Creating MX record result: ${setup_mxrecord}")
        if(setup_mxrecord.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to create MX Record on machine ${active_directory.getName()}")
            return false
        }


        //create the send connector to allow email sending
        String cmd_create_connector = "powershell -command \"Add-PSSnapin Microsoft.Exchange.Management.PowerShell.E2010; New-SendConnector -Name 'send connector' -Usage 'Internal' -SourceTransportServers '${theMachine.name}' -AddressSpaces ('SMTP:*;1') -DNSRoutingEnabled \$true\""
        m_aasdk.Log.Info("Creating send connector, Executing '${cmd_create_connector}' on ${theMachine.name}")
        AResult create_connector =  theMachine.execute(cmd_create_connector,60, true)
        m_aasdk.Log.Info("send connector result: ${create_connector}")
        if(create_connector.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to create send connector on machine ${theMachine.getName()}")
            return false
        }

        // For some reason, emails won't send unless the IP address that aren't the Active Directory (there are 2 others) are removed
        // So we'll just overwrite them all with just the Active Directories
        String cmd_remove_ips = "powershell -command \"set-DnsClientServerAddress -InterfaceAlias 'Ethernet0' -ServerAddresses ('${active_directory_ip}')\""
        m_aasdk.Log.Info("Remove extra IP addresses, Executing '${cmd_remove_ips}' on ${theMachine.name}")
        AResult remove_ips =  theMachine.execute(cmd_remove_ips,60, true)
        m_aasdk.Log.Info("Remove extra IP addresses result: ${remove_ips}")
        if(remove_ips.ResultType  != Constants.RESULT_TYPE.SUCCESS){
            m_aasdk.Log.Error("Failed to remove send connectors on machine ${theMachine.getName()}")
            return false
        }

        return true
    }

    boolean reboot(Machine theMachine){
        // todo: may not need to check if it's done rebooting
        // some of the prereques require a reboot
        boolean rebooted = this.appLayer.getOSLayer().rebootMachines([theMachine])
//        boolean rebooted = true

        if(!rebooted)
        {
            m_aasdk.Log.Error("Reboot failed on ${theMachine.getName()}")
            return false
        }

        // sleep a little more to make sure it is far enough along
        sleep((10 * 1000))

        int max_attepts = 5
        int attempts = 0
        boolean is_ready = false
        while(!is_ready && attempts < max_attepts)
        {
            sleep((10 * 1000))
            String ready_test = "dir"
            m_aasdk.Log.Info("Testing if computer is ready after reboot, Executing '${ready_test}' on ${theMachine.name}")
            m_aasdk.Log.Info("Running ready_test attempt ${attempts}, Executing '${ready_test}' on ${theMachine.name}")

            // Sometimes the computer will take to long restart, and it couldn't connect after 6 retries. Hopefully with 30 it should enough
            AResult ready_test_result =  theMachine.execute(ready_test,60, true, 30 )

            if(ready_test_result.ResultType != Constants.RESULT_TYPE.SUCCESS)
            {
                m_aasdk.Log.info("ready_test attempt: ${attempts} fail")
                attempts += 1
            }
            else
            {
                is_ready = true
            }
        }

        return true
    }

}
