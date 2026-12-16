package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import org.apache.commons.lang.StringUtils

/**
 * Created by psankara on 1/19/2018.
 */
class ActiveDirectory extends Application {
    String inetSettingsLocal = "C:/Automation/temp/InternetSettings-fromCTRL.reg"
    String inetSettingsRemote = "C:/Automation/InternetSettings.reg"

    String exportInetSettingsCmd = "reg export \"HKCU\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\" ${inetSettingsRemote} /y"
    String importInetSettingsCmd = "reg import ${inetSettingsRemote}"

    ActiveDirectory(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doInstall() {
        //TODO:  Track activities per machine skipped for AD (AUTOMATIOO-10447)
        // Dump proxy settings from CTRL
        ArrayList<Machine> ctrlMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        ctrlMachines.each { oneCtrl ->
            AResult exportRes = oneCtrl.execute(exportInetSettingsCmd, 30, true)
            if(Constants.RESULT_TYPE.SUCCESS == exportRes.ResultType) {
                boolean downloadRes = oneCtrl.downloadFile(inetSettingsRemote, inetSettingsLocal)
                if(downloadRes) {
                    m_aasdk.Log.Info("Yay!")
                } else {
                    m_aasdk.Log.Error("Unable to download REG keys")
                }
            } else {
                m_aasdk.Log.Error("Unable to export REG keys")
            }
        }

        boolean overallStatus =  true
        machineList.each { theMachine ->
            if(theMachine.getRole() == Constants.ROLE_TYPE.ACTIVEDIRECTORY){
                theMachine.sysprep()
                if(!theMachine.waitForNra(600)) {
                    m_aasdk.Log.Error("We never recovered from being sysprepped.")
                    overallStatus = false
                    return
                }
            } else {
                m_aasdk.Log.Info("Legacy AD: We are not executing against the ActiveDirectory Machine type, skipping sysprep.")
            }

            m_aasdk.Log.Info("Machine for applayer Item ${appLayerItem.name} is ${theMachine.getName()}")
            String domainName = m_aasdk.Config.getActiveDirectoryDomainName()
            m_aasdk.Log.Debug("New domain name for this machine will be ${domainName}")

            Credential defaultCreds = Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
            String requiredParameters = "${domainName} ${defaultCreds.getUsername()} ${defaultCreds.getPassword()}"
            m_aasdk.Log.Info("Required parameters are " + requiredParameters)
            mapOfArgs.put(theMachine.getName().toLowerCase(), requiredParameters)

            //TODO:  Update the ActiveDirectory script to take an additional parameter to override the netbios name
            //If the domain has been forced, write the netbios name in the artifact to be the machine name.  This avoids netbios namespace collision when multiple pods spin up from the same config
            if (m_aasdk.Config.getUserParamItem("activeDirectoryDomain")) {
                String fileSpec = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.pathInCache)
                File file = new File(fileSpec)
                if (file.exists()) {
                    //Until ActiveDirectory gets a revision to fix the netbios name issue (when overriding the domain), we change it using brutal tactics.
                    String newScript = file.text.replace("\$netBiosName = \$domainName.Split(\"{.}\")[0]", "\$netBiosName = \"${m_aasdk.Config.getActiveDirectoryNetbiosName()}\"")
                    if (file.text!=newScript) {
                        m_aasdk.Log.Info("Updating ${fileSpec} to use netBiosName = ${m_aasdk.Config.getActiveDirectoryNetbiosName()} due to activeDirectoryDomain user parameter")
                        file.text=newScript
                    }
                }
            }

            // For IPv6 only machines remove the line that disables IPv6
            // Disable IPv4 for this machine
            // Set-DnsClientGlobalSetting -SuffixSearchList @("<local-domain>")
            // Set-DnsClient -InterfaceAlias "*" -ConnectionSpecificSuffix "<local-domain>"
            if(theMachine.getMachineInfo().getIpStack() == Constants.IPSTACK.IPv6) {
                String fileSpec = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.pathInCache)
                File file = new File(fileSpec)
                if (file.exists()) {
                    String newScript = file.text.replace("Disable-NetAdapterBinding -Name \"*\" -ComponentID ms_tcpip6", "")
                    newScript = newScript + "\n" +
                            "Disable-NetAdapterBinding -Name \"*\" -ComponentID ms_tcpip" + "\n" +
                            "Set-DnsClientGlobalSetting -SuffixSearchList @(\"\$domainName\")" + "\n" +
                            "Set-DnsClient -InterfaceAlias \"*\" -ConnectionSpecificSuffix \"\$domainName\"" + "\n" +
                            "ipconfig /flushdns"
                    m_aasdk.Log.Info("Updating ${fileSpec} to make changes for IPv6 to installing Active Directory.")
                    file.text = newScript
                }
            }

            // For DUAL STACK machines remove the line that disables IPv6
            // Do NOT disable IPv4 for this machine
            // OPTIONAL: Prefer IPv4 over IPv6 without disabling IPv6
            // This sets the "DisabledComponents" registry key to 0x20 which keeps IPv6 active but tells Windows to prefer IPv4.
            if(theMachine.getMachineInfo().getIpStack() == Constants.IPSTACK.DUAL_STACK) {
                String fileSpec = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, m_aasdk.Config.getAppLayerItemDownloadDirectory(appLayerItem), appLayerItem.pathInCache)
                String preferenceIPv4Script = "\n" +
                        "\$registryPath = \"HKLM:\\SYSTEM\\CurrentControlSet\\Services\\Tcpip6\\Parameters\"\n" +
                        "if (-not (Test-Path \$registryPath)) {\n" +
                        "    New-Item \$registryPath -Force\n" +
                        "}\n" +
                        "Set-ItemProperty -Path \$registryPath -Name \"DisabledComponents\" -Value 32 -Type DWord"
                File file = new File(fileSpec)
                if (file.exists()) {
                    String newScript = file.text.replace("Disable-NetAdapterBinding -Name \"*\" -ComponentID ms_tcpip6", preferenceIPv4Script)
                    newScript = newScript + "\n" +
                            "ipconfig /flushdns"
                    m_aasdk.Log.Info("Updating ${fileSpec} to make changes for IPv6 to installing Active Directory.")
                    file.text = newScript
                }
            }

            // Import proxy settings from CTRL into this new AD/DC
            boolean regKeys = uploadAndImportInetSettings(theMachine)
        }
        if(overallStatus && !super.doInstall()){
            m_aasdk.Log.Error("Installing ${appLayerItem.artifactId} failed on ${failedMachines}")
            overallStatus = false
        }
        return overallStatus
    }

    boolean doConfigure() {
        //TODO:  Track activities per machine skipped for AD (AUTOMATIOO-10447)
        boolean overAllStatus = true

        String groupIDisADAliasUserParam = m_aasdk.Config.getUserParamItem("groupIDisADAlias")
        boolean groupIDisADAlias = (groupIDisADAliasUserParam!=null && 0=="true".compareToIgnoreCase(groupIDisADAliasUserParam))


        m_aasdk.Log.Info("Reboot after domain change")
        String newDomainName = m_aasdk.Config.getActiveDirectoryDomainName()
        // The AD machine is in the domain too, ya know!
        appLayer.getOSLayer().updatePropertiesFile(machineList, newDomainName)

        machineList.each { oneDc ->
            String dnsIp = oneDc.getIPAddress()


            appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).each { oneCtrl ->
                String dnsCmd = "powershell.exe -ExecutionPolicy Unrestricted -File \"${m_aasdk.Config.getAutomationDirNps(oneCtrl.machineInfo.os_type)}\\AppendToDns.ps1\" -dnsIP ${dnsIp}"
                AResult dnsRes = oneCtrl.execute(dnsCmd, 15, true)
                if(Constants.RESULT_TYPE.SUCCESS != dnsRes.ResultType || dnsRes.exitCode != 0) {
                    m_aasdk.Log.Error("Hostname resolution for machines joined to ${oneDc.getName()} will be compromised")
                }
            }

            Credential defaultCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
            ArrayList<String> initialSetupCommands = new ArrayList<String>()

            // This ensures that the AD will auto-logon after we reboot it.
            initialSetupCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v AutoAdminLogon /t REG_SZ /d 1 /f")
            initialSetupCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultDomainName /t REG_SZ /d ${m_aasdk.Config.getActiveDirectoryNetbiosName()} /f")
            initialSetupCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultUserName /t REG_SZ /d ${defaultCreds.getUsername()} /f")
            initialSetupCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v DefaultPassword /t REG_SZ /d ${defaultCreds.getPassword()} /f")
            initialSetupCommands.add("REG ADD \"HKLM\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\" /v AutoLogonCount /t REG_DWORD /d 987 /f")

            initialSetupCommands.each { oneCmd ->
                AResult oneRes = oneDc.execute(oneCmd, 30, true)
                if(Constants.RESULT_TYPE.SUCCESS != oneRes.ResultType || oneRes.exitCode != 0) {
                    m_aasdk.Log.Error("Issue executing on ${oneDc.getName()}: ${oneCmd}")
                    return false
                } else {
                    m_aasdk.Log.Info("Still looking good!")
                }
            }
            if(oneDc.changeServiceStartup("wuauserv", "disabled")) {
                m_aasdk.Log.Info("Windows Update was successfully disabled")
            }

            Credential domainCreds = m_aasdk.Config.getCredentialsForActiveDirectory()
            Credential domainRootCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)
            m_aasdk.Log.Info("We will now reboot ${oneDc.getName()} to complete ActiveDirectory installation")
            if(oneDc.rebootAndWaitForNra(600)) {
                if(!oneDc.waitForServiceStatus("ADWS", Constants.SERVICE_STATUS.RUNNING)) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, "Active Directory Web Services", oneDc.getFqdn())
                }
                if(!oneDc.waitForServiceStatus("NTDS", Constants.SERVICE_STATUS.RUNNING)) {
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, "Active Directory Domain Services", oneDc.getFqdn())
                }
                m_aasdk.Log.Info("VM ${oneDc.getName()} came back...")

                m_aasdk.Log.Info("We need to sleep for 90 seconds so ADWS can get it's life together...")
                Thread.sleep(Constants.secondsToMilliseonds(90))

                //TODO: Get rid of the 90 second sleep above and hammer the command below until we do *not* get the following error:
                //  Attempting to perform the InitializeDefaultDrives operation on the 'ActiveDirectory' provider failed.
                String checkAdws = "powershell.exe -ExecutionPolicy Unrestricted -Command \"Get-ADDomainController -Discover\""
                AResult adwsRes = oneDc.execute(checkAdws, 120, true)
                m_aasdk.Log.Trace("EC:${adwsRes.getExitCode()}: ${adwsRes}")
                if(Constants.RESULT_TYPE.SUCCESS != adwsRes.ResultType || adwsRes.exitCode != 0) {
                    m_aasdk.Log.Error("Issue executing on ${oneDc.getName()}: ${adwsRes}")
                }

                String srcFile = m_aasdk.Helper.joinPaths(m_aasdk.Config.getProjectRoot(), "appLayer")
                if(!oneDc.uploadFile(srcFile, m_aasdk.Config.getAutomationDir(), "SetADUserFullControl.ps1")) {
                    m_aasdk.Log.Error("Unable to upload SetADUserFullControl.ps1 file")
                    return false
                }

                // Set default password policy
                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted Set-ADDefaultDomainPasswordPolicy -Identity \"${newDomainName}\" -ComplexityEnabled \$False -MaxPasswordAge 0 -MinPasswordLength 4 -PasswordHistoryCount 0 -Server localhost")

                // Create 'Clones' OU
                String ouName = "Clones"
                String dcPath = 'DC=' + newDomainName.tokenize('.').join(',DC=')
                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted -Command \"New-ADOrganizationalUnit -Name '${ouName}' -Path '${dcPath}' -Server localhost\"")

                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted New-ADUser -Name \"${domainRootCreds.getRootUsername()}\" -AccountPassword (ConvertTo-SecureString -AsPlainText \"${domainRootCreds.getRootPassword()}\" -Force) -Enabled \$True -Server localhost")
                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted New-ADUser -Name \"${domainCreds.getUsername()}\" -AccountPassword (ConvertTo-SecureString -AsPlainText \"${domainCreds.getPassword()}\" -Force) -Enabled \$True -Server localhost")

                String extraUsersParam = m_aasdk.Config.getUserParamItem("activeDirectoryExtraUsers")
                if (extraUsersParam) {
                    m_aasdk.Log.Info("ActiveDirectory adding extra users based on activeDirectoryExtraUsers param \"${extraUsersParam}\"")
                    String[] extraUsers = extraUsersParam.split(",")
                    if (extraUsers.size() > 0) {
                        extraUsers.each {
                            String[] userCred = it.split("\\\\")
                            if(userCred.size() == 2) {
                                m_aasdk.Log.Info("ActiveDirectory adding extra domain user \"${userCred[0]}\" with password \"${userCred[1]}\"")
                                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted New-ADUser -Name \"${userCred[0]}\" -AccountPassword (ConvertTo-SecureString -AsPlainText \"${userCred[1]}\" -Force) -Enabled \$True -Server localhost")
                            }
                        }
                    }
                }

                initialSetupCommands.add('powershell.exe -ExecutionPolicy Unrestricted -Command \"Set-ADDomain (Get-ADDomain -Server localhost).distinguishedname -Replace @{\\"ms-ds-MachineAccountQuota\\"=\\"1000\\"}\" -Server localhost')

                // FIXME: This should work, but AD hates me.
                //initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted -File ${m_aasdk.Config.getAutomationDir()}/SetADUserFullControl.ps1 -domainName ${domainCreds.getDomain()} -userName addme -ouName ${ouName}")
                //initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted -File ${m_aasdk.Config.getAutomationDir()}/SetADUserFullControl.ps1 -domainName ${domainCreds.getDomain()} -userName addme -ouName Computers")

                ArrayList<String> splitDomain = domainCreds.getDomain().tokenize(".")
                String computersCN = "\"\\\\localhost:389\\CN=Computers"
                String clonesOU = "\"\\\\localhost:389\\OU=${ouName}"
                String partTwo = "\"CN=addme,CN=Users"
                splitDomain.each {
                    computersCN += ",DC=${it}"
                    clonesOU += ",DC=${it}"
                    partTwo += ",DC=${it}"
                }
                computersCN += "\""
                clonesOU += "\""
                partTwo += "\":GA"
                // A one-liner to give the 'addme' user FullControl over the 'Computers' group.  This allows MACs to join the domain correctly.
                initialSetupCommands.add("C:\\Windows\\System32\\dsacls.exe ${computersCN} /G ${partTwo}")
                initialSetupCommands.add("C:\\Windows\\System32\\dsacls.exe ${clonesOU} /G ${partTwo}")
                //dsacls "\\localhost:389\CN=Computers,DC=jjjint,DC=jjj,DC=local" /G "CN=addme,CN=Users,DC=jjjint,DC=jjj,DC=local":GA

                // Enable RDP in default GPO
                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted -Command \"Set-GPPrefRegistryValue -Server localhost -Domain '${newDomainName}' -Name 'Default Domain Policy' -Context Computer -Key 'HKLM\\SYSTEM\\CurrentControlSet\\Control\\Terminal Server' -ValueName fDenyTSConnections -Value 0 -Type DWord -Action Update\"")
                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted -Command \"Set-GPPrefRegistryValue -Server localhost -Domain '${newDomainName}' -Name 'Default Domain Controllers Policy' -Context Computer -Key 'HKLM\\SYSTEM\\CurrentControlSet\\Control\\Terminal Server' -ValueName fDenyTSConnections -Value 0 -Type DWord -Action Update\"")

                // Open the Domain firewall for RDP also
                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted -Command \"New-NetFirewallRule -PolicyStore '${newDomainName}\\Default Domain Policy' -DisplayName 'Allow TCP 3389 for RDP' -Direction Inbound -Action Allow -EdgeTraversalPolicy Allow -Protocol TCP -LocalPort 3389\"")
                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted -Command \"New-NetFirewallRule -PolicyStore '${newDomainName}\\Default Domain Controllers Policy' -DisplayName 'Allow TCP 3389 for RDP' -Direction Inbound -Action Allow -EdgeTraversalPolicy Allow -Protocol TCP -LocalPort 3389\"")

                //Ensure NRA access after hardening
                initialSetupCommands.add("powershell.exe -ExecutionPolicy Unrestricted -Command \"New-NetFirewallRule -PolicyStore '${newDomainName}\\Default Domain Policy' -DisplayName 'Allow TCP 9092 for NRA' -Direction Inbound -Action Allow -EdgeTraversalPolicy Allow -Protocol TCP -LocalPort 9092\"")

                initialSetupCommands.each { oneCmd ->
                    AResult oneRes = oneDc.execute(oneCmd, 30, true)
                    if(Constants.RESULT_TYPE.SUCCESS != oneRes.ResultType || oneRes.exitCode != 0) {
                        m_aasdk.Log.Error("Issue executing on ${oneDc.getName()}: ${oneCmd}")
                        return false
                    } else {
                        m_aasdk.Log.Info("Still looking good!")
                    }
                }

                if(newDomainName != null) {
                    String command = "wmic computersystem get domain"
                    AResult result = oneDc.execute(command, 60, true)
                    if((result.ResultType == Constants.RESULT_TYPE.SUCCESS) && !StringUtils.isEmpty(result.stdOut) && (result.stdOut.toUpperCase().contains(newDomainName.toUpperCase()))) {
                        m_aasdk.Log.Info("Verifying domain has changed to ${newDomainName} worked ")
                        if (groupIDisADAlias) {
                            String aliasName = oneDc.getMachineInfo().getGroupID()
                            if(aliasName != null && !aliasName.isEmpty()) {
                                //There's an alias for the domain controller itself.  Use NRA on DC to run the following ps:
                                String aliasCmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -command \"Add-DnsServerResourceRecordCName -Name '${aliasName}' -HostNameAlias '${oneDc.getName() + "." + domainCreds.getDomain()}' -ZoneName '${domainCreds.getDomain()}'\""
                                m_aasdk.Log.Info("Executing \"${aliasCmd}\" to self-alias the ActiveDirectory server")
                                AResult aliasResult = oneDc.execute(aliasCmd, 60, true)
                                if(Constants.RESULT_TYPE.SUCCESS != aliasResult.ResultType || aliasResult.exitCode != 0) {
                                    m_aasdk.Log.Error("Failed to alias the ActiveDirectory server: ${result.stdOut} ")
                                    overAllStatus = false
                                }
                            }
                        }
                    } else {
                        m_aasdk.Log.Error("Failed: Expecting domain name as ${newDomainName} instead found ${result.stdOut} ")
                        overAllStatus = false
                    }
                }
            } else {
                m_aasdk.Log.Error("VM ${oneDc.getName()} did not come back after reboot..")
                overAllStatus = false
            }
            //Deploy NRA again to Administrator account
            boolean deployStatus = appLayer.getOSLayer().deployNRA(machineList)
            if(!deployStatus) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.NRADEPLOY, appLayerItem, oneDc.name)
            } else {
                m_aasdk.Log.Info("NRA successfully deployed to DC")
            }

            // user create was here before.

            boolean missingMachineActiveDirectory = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY).isEmpty()
            if(missingMachineActiveDirectory){
                m_aasdk.Log.Info("Legacy AD: ActiveDirectory Machine type is not detected, skipping per client logic.")
                return overAllStatus
            }

            // FIXME: This is gross.  The vast majority of this code was lifted from OSLayer
            // Maybe we can compartmentalize some of this better so we don't duplicate so much code?
            ArrayList<Machine> allMachines = appLayer.getOSLayer().getMachines(true)
            ArrayList<Machine> machinesForDomain = allMachines.findAll { oneMach ->
                (oneMach.getRole() != Constants.ROLE_TYPE.CONTROLLER
                        && oneMach.getRole() != Constants.ROLE_TYPE.ACTIVEDIRECTORY
                        && !oneMach.getMachineInfo().delayProvision
                        && oneMach.getMachineInfo().VMWeight != 0)
            }

            ArrayList<Thread> myThreads = new ArrayList<Thread>()

            final Object messageLock = new Object()
            ArrayList<String> myErrors = Collections.synchronizedList(new ArrayList<String>())

            // This will force other Threads to bail early on a single Thread failure.
            m_aasdk.Log.Info("Starting DomainJoin threads (${machinesForDomain.size()})")

            String proxyHost = m_aasdk.Config.getInternalProxy()
            int proxyPort = m_aasdk.Config.getInternalProxyPort()
            String proxyUrl = "http://${proxyHost}:${proxyPort}"

            //Random myRandGenerator = new Random()
            machinesForDomain.each {mach ->
                m_aasdk.Log.Info("Starting DomainJoin thread for ${mach.getName()}")
                Thread oneThread = Thread.start(mach.getName(), {
                    String machShortname = mach.getName().replaceFirst(m_aasdk.Config.getPodNumber(), "")
                    String machMasterVm = mach.machineInfo.masterVM
                    String logName = "DomainJoin-" + machShortname

                    if(!mach.getNra().resetLog()) {
                        m_aasdk.Log.Error("Unable to reset log")
                    }
                    m_aasdk.Log.StartTiming(logName)
                    try {
                        boolean httpProx = mach.setEnvironmentVariable("HTTP_PROXY", proxyUrl)
                        boolean httpsProx = mach.setEnvironmentVariable("HTTPS_PROXY", proxyUrl)
                        m_aasdk.Log.Info("httpProx = ${httpProx} httpsProx = ${httpsProx}")

                        boolean wasSuccess = appLayer.getOSLayer().joinDomainAndVerifyUser(mach, true, domainCreds, dnsIp)
                        if(wasSuccess) {
                            m_aasdk.Log.Info("Successfully joined ${domainCreds.getDomain()} domain!")
                            //AUTOMATIOO-10993: Allow machine name aliasing for AD enabled pods
                            if (groupIDisADAlias) {
                                String aliasName = mach.getMachineInfo().getGroupID()
                                if(aliasName != null && !aliasName.isEmpty()) {
                                    //There's an alias for this system.  Use NRA on DC to run the following ps:
                                    String aliasCmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -command \"Add-DnsServerResourceRecordCName -Name '${aliasName}' -HostNameAlias '${mach.getName() + "." + domainCreds.getDomain()}' -ZoneName '${domainCreds.getDomain()}'\""
                                    m_aasdk.Log.Info("Executing \"${aliasCmd}\" on ActiveDirectory server")

                                    AResult aliasResult = oneDc.execute(aliasCmd, 30, true)
                                    if(Constants.RESULT_TYPE.SUCCESS != aliasResult.ResultType || aliasResult.exitCode != 0) {
                                        synchronized(messageLock) {
                                            myErrors.add("Error assigning alias ${aliasName} to machine ${mach.getName()}: ${aliasResult.stdOut}")
                                        }
                                    } else {
                                        m_aasdk.Log.Info("Active Directory DNS alias ${aliasName} successfully applied to ${mach.getName()}")
                                    }
                                }
                            }
                        } else {
                            synchronized(messageLock) {
                                myErrors.add("joinDomainAndVerifyUser() failed on ${mach.getName()}...")
                            }
                        }

                        if(myErrors.size() == 0) {
                            if(uploadAndImportInetSettings(mach)) {
                                m_aasdk.Log.Info("Successfully imported Internet Settings")
                            } else {
                                synchronized(messageLock) {
                                    myErrors.add("uploadAndImportInetSettings() failed on ${mach.getName()}...")
                                }
                            }
                        }
                        // PostProvision is call inside of joinDomainAndVerifyUser()
                    } catch(Exception ex) {
                        synchronized(messageLock) {
                            myErrors.add("Caught Exception ${ex.message} on ${mach.getName()}...")
                        }
                        throw ex
                    } finally {
                        m_aasdk.Log.StopTiming(logName)
                        m_aasdk.Log.Info("MasterVM ${machMasterVm} provisioned in " + Constants.millisecondsToSeconds(m_aasdk.Log.GetElapsedTiming(logName)) + " seconds")
                        m_aasdk.Log.syncLog()
                    }
                })

                myThreads.add(oneThread)
            }

            myThreads.each {
                it.join()
            }

            m_aasdk.Log.Info("Done with all provisioning threads (${myThreads.size()})")
            if(myErrors.size() > 0) {
                m_aasdk.Log.Info("Encountered ${myErrors.size()} errors during provisioning")
                myErrors.each {
                    m_aasdk.Log.Error(it)
                    overAllStatus = false
                }
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROVISION, myErrors.last(), myErrors.size()-1 + " others")
            }


            if(myErrors.size() == 0) {
                m_aasdk.Log.Info("Calling postApplyMachineAttributes()")
                boolean oneStatus = appLayer.getOSLayer().postApplyMachineAttributes(machinesForDomain)
                m_aasdk.Log.Trace("postApplyMachineAttributes(): ${oneStatus}")
                if(!oneStatus) {
                    overAllStatus = false
                    m_aasdk.Log.Error("postApplyMachineAttributes() failed on one or more machines.")
                }
            }

            ArrayList<Machine> allMachinesExceptCtrl = appLayer.getOSLayer().getMachines(false)
            // Normally we would do machinesForDomain here (the clients most likely), but including
            // everything (specifically AppServers) except the controller saves us hassle down the road.
            appLayer.getOSLayer().updatePropertiesFile(allMachinesExceptCtrl, newDomainName)

            // Update IP addresses on the AASDK Service too.
            // We do this here so that a half-baked POD still shows the correct info in the POD Manager page in ePortal
            if(!appLayer.updateAASDKServiceIPs()) {
                m_aasdk.Log.Error("updateAASDKServiceIPs() failed for some reason. Check the AASDK Service log for more info.")
                overAllStatus &= false
            }
        }

        m_aasdk.Log.Info("ActiveDirectory.doConfigure() is complete: ${overAllStatus}")
        return overAllStatus
    }


    private boolean uploadAndImportInetSettings(Machine theMachine) {
        boolean toRet = false
        if(theMachine.getOSType() == Constants.OSTYPE.WINDOWS) {
            // Import proxy settings from CTRL into this new AD/DC
            //theMachine.createDirectory("C:\\Automation\\temp")
            if(theMachine.uploadFile(inetSettingsLocal, inetSettingsRemote)) {
                AResult importRes = theMachine.execute(importInetSettingsCmd, 30, true)
                if(Constants.RESULT_TYPE.SUCCESS == importRes.ResultType) {
                    m_aasdk.Log.Info("Successfully imported REG keys on ${theMachine.getName()}")
                    toRet = true
                } else {
                    m_aasdk.Log.Warn("Unable to import REG keys on ${theMachine.getName()}")
                }
            } else {
                m_aasdk.Log.Warn("Unable to upload REG keys on ${theMachine.getName()}")
            }

            AResult registerDnsRes = theMachine.execute("ipconfig /registerdns", 30, true)
            if(Constants.RESULT_TYPE.SUCCESS == registerDnsRes.ResultType) {
                m_aasdk.Log.Info("Successfully executed 'ipconfig /registerdns' on ${theMachine.getName()}")
                toRet = true
            } else {
                m_aasdk.Log.Warn("Unable to execute 'ipconfig /registerdns' on ${theMachine.getName()}")
            }

            ArrayList<Machine> adMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)
            String dnsIP = ""
            if(!adMachines.isEmpty()) {
                dnsIP = adMachines.get(0).getIPAddress()
            }

            // If the IPStack is dual stack, then make sure DNS for IPv6 is set to ::1 and not cda.bea.lab DNS
            // Also make sure that IPv4 is preferred to IPv6 for resolutions: https://woshub.com/prefer-ipv4-over-ipv6-windows/
            if(Constants.OSTYPE.WINDOWS == theMachine.getOSType() && theMachine.getMachineInfo().getIpStack() == Constants.IPSTACK.DUAL_STACK) {
                String adIPv6 = ""
                if(!adMachines.isEmpty()) {
                    adIPv6 = adMachines.get(0).getGlobalIPv6Address()
                }
                m_aasdk.Log.Info("DNS IPv6: ${adIPv6}")

                if(Constants.ROLE_TYPE.ACTIVEDIRECTORY == theMachine.getRole()) {
                    if(theMachine.setIPv6DNS("::1")) {
                        m_aasdk.Log.Info("Successfully set DNS on ${theMachine.getName()}")
                        toRet = true
                    } else {
                        m_aasdk.Log.Warn("Unable to set DNS on ${theMachine.getName()}")
                    }
                } else if(adIPv6 != ""){
                    if(theMachine.setIPv6DNS(adIPv6)) {
                        m_aasdk.Log.Info("Successfully set DNS on ${theMachine.getName()}")
                        toRet = true
                    } else {
                        m_aasdk.Log.Warn("Unable to set DNS on ${theMachine.getName()}")
                    }
                }

                AResult ipv6Preference = theMachine.execute("netsh interface ipv6 set prefix ::/96 60 3", 30, true)
                if(Constants.RESULT_TYPE.SUCCESS == ipv6Preference.ResultType) {
                    m_aasdk.Log.Info("Successfully executed 'netsh interface ipv6 set prefix ::/96 60 3' on ${theMachine.getName()}")
                    toRet = true
                } else {
                    m_aasdk.Log.Warn("Unable to execute 'netsh interface ipv6 set prefix ::/96 60 3' on ${theMachine.getName()}")
                }

                ipv6Preference = theMachine.execute("netsh interface ipv6 set prefix ::ffff:0:0/96 55 4", 30, true)
                if(Constants.RESULT_TYPE.SUCCESS == ipv6Preference.ResultType) {
                    m_aasdk.Log.Info("Successfully executed 'netsh interface ipv6 set prefix ::ffff:0:0/96 55 4' on ${theMachine.getName()}")
                    toRet = true
                } else {
                    m_aasdk.Log.Warn("Unable to execute 'netsh interface ipv6 set prefix ::ffff:0:0/96 55 4' on ${theMachine.getName()}")
                }

                if(!theMachine.rebootAndWaitForNra(600)) {
                    m_aasdk.Log.Warn("VM ${theMachine.getName()} did not come back after reboot..")
                }
            }

            // Ensure that the local domain controller's DNS Manager has A and AAAA records for this machine.
            // Noticed that this is consistently missed on DUAL STACK machines (AUTOMATIOO-14276). So I am adding this step here.
            if(Constants.OSTYPE.WINDOWS == theMachine.getOSType() && theMachine.getMachineInfo().getIpStack() == Constants.IPSTACK.DUAL_STACK) {
                // Set local domain DNS records for non-DC machines
                if(Constants.ROLE_TYPE.ACTIVEDIRECTORY != theMachine.getRole()) {
                    m_aasdk.Log.Info("Setting A and AAAA records in DNS Manager for ${theMachine.getName()}")
                    // Get DC machine details
                    Machine dcMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY).get(0)
                    String ipv4Address = theMachine.getIPAddress()
                    String ipv6Address = theMachine.getGlobalIPv6Address()
                    String localDomain = m_aasdk.Config.getActiveDirectoryDomainName()
                    m_aasdk.Log.Info("Domain: ${localDomain} IPv4: ${ipv4Address} IPv6: ${ipv6Address}")
                    // Run Command on DC Machine to add A and AAAA records
                    if(ipv4Address && ipv4Address!="") {
                        // Combine the check and the add into a single PowerShell command string
                        String psCommandIPv4 = "powershell.exe -ExecutionPolicy Unrestricted -Command \"" +
                                "\$record = Get-DnsServerResourceRecord -Name '${theMachine.getName()}' -ZoneName '${localDomain}' -RRType A -ErrorAction SilentlyContinue; " +
                                "if (\$record) { " +
                                "  Write-Host 'Record already exists'; " +
                                "} else { " +
                                "  Add-DnsServerResourceRecordA -Name '${theMachine.getName()}' -ZoneName '${localDomain}' -IPv4Address '${ipv4Address}' -AllowUpdateAny; " +
                                "}\""

                        AResult recordIPv4 = dcMachine.execute(psCommandIPv4, 60, true)
                        m_aasdk.Log.Info("DNS Command: ${psCommandIPv4}")
                        if(recordIPv4 && Constants.RESULT_TYPE.SUCCESS == recordIPv4.ResultType && recordIPv4.exitCode == 0) {
                            m_aasdk.Log.Info("DNS check/add completed successfully for ${theMachine.getName()} on ${dcMachine.getName()}")
                        } else {
                            m_aasdk.Log.Error("Unable to execute DNS command on ${dcMachine.getName()}. Error: ${recordIPv4.stdErr}")
                            toRet = false
                        }
                    }
                    if(ipv6Address && ipv6Address!="") {
                        String psCommandIPv6 = "powershell.exe -ExecutionPolicy Unrestricted -Command \"" +
                                "\$record = Get-DnsServerResourceRecord -Name '${theMachine.getName()}' -ZoneName '${localDomain}' -RRType AAAA -ErrorAction SilentlyContinue; " +
                                "if (\$record) { " +
                                "  Write-Host 'AAAA Record already exists'; " +
                                "} else { " +
                                "  Add-DnsServerResourceRecordAAAA -Name '${theMachine.getName()}' -ZoneName '${localDomain}' -IPv6Address '${ipv6Address}' -AllowUpdateAny; " +
                                "}\""

                        AResult recordIPv6 = dcMachine.execute(psCommandIPv6, 60, true)
                        m_aasdk.Log.Info("DNS Command IPv6: ${psCommandIPv6}")
                        if(recordIPv6 && Constants.RESULT_TYPE.SUCCESS == recordIPv6.ResultType && recordIPv6.exitCode == 0) {
                            m_aasdk.Log.Info("DNS IPv6 check/add completed successfully for ${theMachine.getName()} on ${dcMachine.getName()}")
                        } else {
                            m_aasdk.Log.Error("Unable to execute IPv6 DNS command on ${dcMachine.getName()}. Error: ${recordIPv6.stdErr}")
                            toRet = false
                        }
                    }
                    AResult flushdnsR = theMachine.execute("ipconfig /flushdns", 30, true)
                    if(flushdnsR && Constants.RESULT_TYPE.SUCCESS == flushdnsR.ResultType && flushdnsR.exitCode == 0) {
                        m_aasdk.Log.Info("Successfully executed 'ipconfig /flushdns' on ${theMachine.getName()}")
                    } else {
                        m_aasdk.Log.Warn("Unable to execute 'ipconfig /flushdns' on ${theMachine.getName()}")
                    }

                    AResult registerDnsR = theMachine.execute("ipconfig /registerdns", 30, true)
                    if(registerDnsR && Constants.RESULT_TYPE.SUCCESS == registerDnsR.ResultType && registerDnsR.exitCode == 0) {
                        m_aasdk.Log.Info("Successfully executed 'ipconfig /registerdns' on ${theMachine.getName()}")
                    } else {
                        m_aasdk.Log.Warn("Unable to execute 'ipconfig /registerdns' on ${theMachine.getName()}")
                    }
                }
            }

        } else if (theMachine.getOSType() == Constants.OSTYPE.LINUX) {
            m_aasdk.Log.Trace("uploadAndImportInetSettings() will be skipped since ${theMachine.getName()} is LINUX")
            toRet = true
        } else if (theMachine.getOSType() == Constants.OSTYPE.MAC) {
            m_aasdk.Log.Trace("uploadAndImportInetSettings() will be skipped since ${theMachine.getName()} is MAC")
            toRet = true
        }

        return toRet
    }
}
