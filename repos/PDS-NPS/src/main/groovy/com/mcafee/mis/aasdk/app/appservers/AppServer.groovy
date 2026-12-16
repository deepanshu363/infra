package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.deployer.Deployer
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.app.epo.RemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Network
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.provision.VSphere
import org.apache.commons.lang.StringUtils

import java.time.Duration
import java.time.Instant

/**
 * AppServer base class for provisioning and configuring AppServers
 */
class AppServer extends Deployer {
    ROLE_TYPE role

    AppServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> machines, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        installType = Constants.TIMING_TYPE.APPSERVER_INSTALL
        configureType = Constants.TIMING_TYPE.APPSERVER_CONFIGURE
        validateType = Constants.TIMING_TYPE.APPSERVER_VALIDATE
    }

    protected boolean InitialProvision(Machine machine) {
        if(null == appLayer) {
            m_aasdk.Log.Error("Invalid argument, applayer = null")
            return false
        }

        String machineName = machine.getName()
        m_aasdk.Log.Info("InitialProvision of ${machineName}")

        String originalIsoPath = m_aasdk.Config.joinPaths(m_aasdk.Config.getAppLayerItemDownloadDirectory(this.appLayerItem), this.appLayerItem.getPath().replace(".zip", "_zip"))
        //String originalIsoPath = m_aasdk.Config.joinPaths(m_aasdk.Config.getArtifactDirectory(), "${this.appLayerItem.name.toString()}-${this.appLayerItem.outerVersion.toString()}", this.appLayerItem.getPath().replace(".zip", "_zip"))
        //String originalIsoPath = appLayer.getOSLayer().downloadAppLayerItem(this.appLayerItem)
        m_aasdk.Log.Info("prov machine with iso")
        boolean wasProvisioned = machine.provisionMachineWithIso(originalIsoPath)
        m_aasdk.Log.Info("InitialProvision of ${machineName}: ${wasProvisioned}")
        return wasProvisioned

    }

    protected boolean doCommonOnPremAppServerProvision(int attempts ) {

        boolean overallResult = false
        // splunk data
        Map appserverData = [:]
        appserverData.put("appserverName",appLayerItem.name)
        appserverData.put("appserverVersion",appLayerItem.artifactVersion)
        ArrayList<Map> appserverResults = new ArrayList<Map>()
        //------------------------------

        machineList.each { oneMachine ->
            String timingName = "ProvisionAppServer ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
            try {
                int count = 0
                //capture data for splunk
                Map provisionResults = [:]
                provisionResults.put("serverName", oneMachine.name)
                provisionResults.put("machineOS", oneMachine.machineInfo.os_version)
                provisionResults.put("bitness", oneMachine.machineInfo.bitness)
                provisionResults.put("machineLanguage", oneMachine.machineInfo.osLanguage)
                provisionResults.put("masterVM", oneMachine.machineInfo.masterVM)
                Instant provisionTime = Instant.now()
                m_aasdk.Log.StartTiming(timingName)

                while(count < attempts) {
                    count++
                    m_aasdk.Log.Info("doCommonOnPremAppServerProvision Attempt ${count}")
                    if(!doCommonOnPremAppServerProvision(oneMachine)) {
                        m_aasdk.Log.Error("provisioning of app server failed.  It will be removed and re-provisioned")
                        //if this is the last attempt then do not delete the vm since it may be useful for debugging
                        if(count != attempts) {
                            oneMachine.delete()
                        } else {
                            provisionResults.put("result", "fail")
                            provisionResults.put("provisionTime", Duration.between(provisionTime, Instant.now()).getSeconds())
                            appserverResults.add(provisionResults)
                        }
                    } else {
                        overallResult = true
                        provisionResults.put("result", "success")
                        provisionResults.put("provisionTime", Duration.between(provisionTime, Instant.now()).getSeconds())
                        appserverResults.add(provisionResults)
                        return
                    }
                }
            } catch (Exception ex){
                m_aasdk.Log.Error("Caught exception provisioning appserver ${oneMachine}", ex)
            } finally {
                m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Config.addMachineActivity("ProvisionAppServer", timingName, overallResult, oneMachine.machineInfo, appLayerItem)
            }
        }
        appserverData.put("appserverMachines",appserverResults)
        m_aasdk.Splunk.sendAppServerData(appserverData)
        m_aasdk.Log.Info("doCommonOnPremAppServerProvision: ${overallResult}")
        return overallResult
    }

    //  OnPrem: FEServerBase derived, SO, TIE, MAR, DXL, and ATD all do the same thing... so this is common for all of them
    protected boolean doCommonOnPremAppServerProvision(Machine oneMachine) {
        boolean overallResult = true

        m_aasdk.Log.Info("${this.getClass().getSimpleName()} Install()")
        if(!retryInitialProvision(oneMachine)) {
            m_aasdk.Log.Error("Failed to provision ${oneMachine.name}")
            overallResult = false
        }

        // skipping post provisions things if machine is SWG
        if(oneMachine.role.toString().equalsIgnoreCase("SWG")){
            return overallResult
        }

        // skipping post provisions things for TIE if ConfigureTIE userparameter is false
        if(oneMachine.role.toString().equalsIgnoreCase("TIESERVER")){
            if(null != Config.nullOrValue(Config.getUserParamItem("ConfigureTIE"))) {
                if(Config.getUserParamItem("ConfigureTIE").toString().toLowerCase() == "false") {
                    m_aasdk.Log.Info("doCommonOnPremAppServerProvision(): Skipping post provisions as ConfigureTIE is set to false...")
                    return overallResult
                }
            }
        }

        if(overallResult && !PostProvision(oneMachine)) {
            m_aasdk.Log.Error("Failed to post provision ${oneMachine.name}")
            overallResult = false
        }

        if (overallResult) {
            m_aasdk.Log.Info("AppServer Post Provision Completed")

            if(!oneMachine.getProvision().waitForGuestOperationsReady(300)) {
                if(!oneMachine.resetHard()) {
                    overallResult = false
                } else {
                    overallResult = oneMachine.getProvision().waitForGuestOperationsReady(300)
                }
            }
        }

        return overallResult
    }


    protected boolean ManageVMToolsD( Machine machine ) {
        return true //by default appservers have vmtoolsd running on them.  Maybe not so for FEServerBase derived appservers...
    }

    protected boolean CleanUpMachine(Machine machine) {
        return true
    }

    boolean PostProvision(Machine machine) {

        m_aasdk.Log.Info("AppServer PostProvision")
        long elapsedWait = 0
        long maxTime = 900000

        if(machine.getRole() != ROLE_TYPE.ATDSERVER && machine.getRole() != ROLE_TYPE.SIEM && machine.getRole() != ROLE_TYPE.SWG && machine.getRole() != ROLE_TYPE.SOSERVER && machine.getRole() != ROLE_TYPE.EDRSERVER) {
            while(machine.isMachineRunning() && elapsedWait <= maxTime) {
                m_aasdk.Log.Info("Waiting 10 more seconds for VM to power down...")
                Thread.sleep(10000)
                elapsedWait += 10000
            }
        } else {
            if(machine.machineInfo.getProvisioning() == Constants.PROVISION_TYPE.VSPHERE){
                ManageVMToolsD( machine )
                VSphere vProv = machine.getProvision() as VSphere
                vProv.waitForGuestOperationsReady(900)
                Thread.sleep(Constants.minutesToMilliseconds(1))
            }
        }

        if(machine.getRole() != ROLE_TYPE.SOSERVER && machine.getRole() != ROLE_TYPE.EDRSERVER) {
            if(!machine.removeIsoFromVm()) {
                m_aasdk.Log.Error("Was unable to remove the ISO from the VM")
                return false
            }

            VSphere vProv = machine.getProvision() as VSphere
            if(!vProv.getVCenterInstance().removeDirectoryFromDatastore("${machine.getName()}-iso", machine.getDatastoreName())) {
                m_aasdk.Log.Error(("Was unable to remove the ISO container directory"))
                //return false    //might not be a catastrophic error - we're just going to accumulate ISOs
            }
        }


        if(machine.getRole() != ROLE_TYPE.ATDSERVER && machine.getRole() != ROLE_TYPE.SIEM && machine.getRole() != ROLE_TYPE.SWG && machine.getRole() != ROLE_TYPE.SOSERVER && machine.getRole() != ROLE_TYPE.EDRSERVER) {
            Machine appCreator = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.APPCREATOR).get(0)
            //AUTOMATIOO-10495: Set IP address of the appcreator machine to null so we always re-query for the IP address in case it changed
            appCreator.setIPAddress(null)

            String diskFileNameJustAttached = machine.attachDiskToAnotherVM(appCreator)
            if(null == diskFileNameJustAttached) {
                m_aasdk.Log.Error("Was unable to attach the disk to machine ${appCreator.getName()}")
                return false
            } else {
                m_aasdk.Log.Debug("Disk with Filename ${diskFileNameJustAttached} was attached to ${appCreator.getName()}")
                if(Constants.OSVERSION.UBUNTU2004DSK == appCreator.getOSVersion()) {
                    m_aasdk.Log.Info("Forcing SCSI host scan on AppCreate machine ${appCreator.getName()}")
                    AResult diskList = appCreator.execute("/bin/bash -c \"ls -l /dev/sd*\"", 10, true)
                    m_aasdk.Log.Trace("Disk Listing before: ${diskList}")
                    String hostScanCmd = "/bin/bash -c \"echo '- - -' | tee /sys/class/scsi_host/host*/scan\""
                    AResult scanResult = appCreator.execute(hostScanCmd, 30, true)
                    m_aasdk.Log.Debug("scanResult = ${scanResult}")
                    diskList = appCreator.execute("/bin/bash -c \"ls -l /dev/sd*\"", 10, true)
                    m_aasdk.Log.Trace("Disk Listing after: ${diskList}")
                }
            }

            String mountPoint = "/mnt/${machine.getName()}"
            m_aasdk.Log.Info("Creating mountpoint for remote drive (${mountPoint})")
            AResult someResult = appCreator.execute("mkdir -p ${mountPoint}", 10, true)
            m_aasdk.Log.Trace(someResult)

            Integer attempts = 1
            Boolean status = false
            m_aasdk.Log.Info("Mounting new drive to ${mountPoint}")
            String mountCommandLine = "mount -o rw /dev/sdb3 ${mountPoint}"
            someResult = appCreator.execute(mountCommandLine, 30, true)
            while(someResult.getResultType() != Constants.RESULT_TYPE.SUCCESS && attempts <= 5) {
                /*
                 *  If we ran into a "mount failure" case which happens when NRAAgent.execute() re-runs the command, then check for extra conditions
                 *  Ex: When the earlier try succeeded but took longer than our timeout - NRA would re-try and return the failure
                 */
                if(null != someResult.exitCode && someResult.exitCode == 32) {
                    m_aasdk.Log.Trace("Attempt #${attempts} - ${mountCommandLine} returned StdOut/StdErr: " + someResult.getStdErr())

                    if(someResult.getStdErr().contains("/dev/sdb3 already mounted on ${mountPoint}")) {
                        // Guess we actually did mount the drive, so get out of the loop and continue
                        m_aasdk.Log.Info("Looks like one of the call from NRAAgent.execute() did actually mount the drive to ${mountPoint}, so proceeding...")
                        status = true
                        continue
                    } else if(someResult.getStdErr().contains("mount: /dev/sdb3 already mounted or ${mountPoint} busy")) {
                        // The mountPoint is just busy (perhaps from previous mount attempt), lets give it some more time
                        Thread.sleep(Constants.secondsToMilliseonds(10))
                    } else {
                        // For any other type of error, default to 5 second sleep
                        Thread.sleep(Constants.secondsToMilliseonds(5))
                    }
                }

                someResult = appCreator.execute(mountCommandLine, 30, true)
                attempts++

                if(someResult.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                    // The command was successful on a retry, so get out of the loop and continue execution
                    status = true
                    continue
                }
            }
            m_aasdk.Log.Info("Mounting drive in AppCreator Machine completed.")

            // If we did NOT succeed in the first attempt (attempts==1) OR in subsequent ones (status=true) then Fail by returning false
            if(attempts > 1 && !status) {
                m_aasdk.Log.Error("Unable to mount newly attached disk after ${attempts} attempts: ${someResult.getStdErr()}")
                return false
            }

            someResult = appCreator.execute("bash -c \"sed -i 's/PermitRootLogin no/PermitRootLogin yes/g' ${mountPoint}/etc/ssh/sshd_config\"", 5, true)
            if(someResult.getResultType() != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("Unable to update sshd_config file")
                m_aasdk.Log.Warn(someResult)
                return false
            }

            //Commenting this so writeMlos3 can be used again when we call to writeAutoInstConf() below if their team reverts back to MLOS3 template at some point as in JIRA 10494
            /*boolean writeMlos3 = false
            someResult = appCreator.execute("bash -c \"ls -la ${mountPoint}/etc/yum.repos.d/\"", 10, true)
            if(Constants.RESULT_TYPE.SUCCESS == someResult.getResultType() && null != someResult.result) {
                if(someResult.result.toString().contains("mlos3")) {
                    writeMlos3 = true
                }
            }*/

            Machine ePOMachine
            try {
                ePOMachine = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.EPO).get(0)
            } catch(IndexOutOfBoundsException e) {
                m_aasdk.Log.Error("Was unable to determine the EPO machine ${e.message}")
                return false
            }

            // Write autoinst.conf, it is now the same for MLOS2 and MLOS3 (JIRA 10579)
            String autoinstFilename = this.writeAutoInstConf(machine, ePOMachine)
            m_aasdk.Log.Info("autoinstFilename: ${autoinstFilename}")

            // Upload autoinst.conf
            String remoteAutoinstConf = "${mountPoint}/etc/autoinst.conf"
            m_aasdk.Log.Info("Uploading ${autoinstFilename} to ${remoteAutoinstConf}")
            if(!appCreator.uploadFile(autoinstFilename, remoteAutoinstConf)) {
                m_aasdk.Log.Error("Unable to upload ${autoinstFilename} to ${remoteAutoinstConf}")
                return false
            }

            int tries = 0
            m_aasdk.Log.Info("Unmounting disk at ${mountPoint}")
            someResult = appCreator.execute("umount ${mountPoint}", 5, true)
            m_aasdk.Log.Trace(someResult)
            while(0 != someResult.exitCode && tries < 3) {
                tries += 1
                m_aasdk.Log.Trace("Unable to unmount disk on the ${tries} attempt...")
                Thread.sleep(1500*tries)
                someResult = appCreator.execute("umount ${mountPoint}", 10, true)
                m_aasdk.Log.Trace(someResult)
            }
            if(0 != someResult.exitCode) {
                m_aasdk.Log.Error("Unable to unmount disk. Bailing out.")
                return false
            }
            Thread.sleep(1500)

            tries = 0
            m_aasdk.Log.Info("Getting diskLabel from filename: ${diskFileNameJustAttached}")
            String diskLabel = appCreator.getDiskLabelByFileName(diskFileNameJustAttached)
            while(StringUtils.isEmpty(diskLabel) && tries < 3) {
                tries += 1
                m_aasdk.Log.Trace("Unable to find disk label on the ${tries} attempt...")
                Thread.sleep(1500*tries)
                diskLabel = appCreator.getDiskLabelByFileName(diskFileNameJustAttached)
            }
            if(StringUtils.isEmpty(diskLabel)) {
                m_aasdk.Log.Error("Unable to get disk label so we are not able remove disk. Bailing out.")
                return false
            }

            tries = 0
            m_aasdk.Log.Info("diskLabel to remove: ${diskLabel}")
            boolean wasRemoved = appCreator.removeDiskFromVM(diskLabel)
            while(!wasRemoved && tries < 3) {
                tries += 1
                m_aasdk.Log.Trace("Was unable to remove ${diskLabel} from ${appCreator.getName()} machine on the ${tries} attempt")
                Thread.sleep(1500*tries)
                wasRemoved = appCreator.removeDiskFromVM(diskLabel)
            }
            if(!wasRemoved) {
                m_aasdk.Log.Error("Was unable to remove ${diskLabel} from ${appCreator.getName()} machine. Bailing out.")
                return false
            }

            if(Constants.OSVERSION.UBUNTU2004DSK == appCreator.getOSVersion()) {
                m_aasdk.Log.Info("Rebooting AppCreate machine so it is clean for next time")
                appCreator.reboot()
            }

            //power on machine
            machine.powerOnAsync()
        }
        return true
    }

    boolean PostProvision() {
        return false
    }

    protected boolean retryInitialProvision(Machine machine) {
        // retry up to 3 times if this fails
        Integer retry = 0
        boolean result = false
        while( retry < 3 && !result) {
            result = this.InitialProvision(machine)
            if (!result) {
                m_aasdk.Log.Warn("Failed to provision ${machine.name} deleting and retrying. Attempt: ${retry}")
                retry++
                machine.delete()
            }
        }

        if (result) {
            addSuccessfulMachine(machine)
        } else {
            addFailedMachine(machine)
        }

        return result
    }

    protected boolean powerOnAppServer(Machine machine) {
        if (!machine.powerOn()) {
            return this.rebootAndWait(machine) // sometimes we are powered on, but VMTools is not up so give the machine a kick
        }
        return true
    }

    protected boolean rebootAndWait(Machine machine) {
        // retry up to 3 times if this fails
        Integer rebootRetry = 0
        boolean rebootResult = false
        while( rebootRetry < 3 && !rebootResult) {
            rebootResult = machine.rebootAndWaitForNra(180)
            if(!rebootResult) {
                m_aasdk.Log.Warn("Unable to rebootAndWaitForNra() for ${machine.getName()} Attempt: ${rebootRetry}")
                rebootRetry++
            }
        }
        if (!rebootResult) {
            m_aasdk.Log.Error("Unable to rebootAndWaitForNra() for ${machine.getName()}")
            return false
        }

        if (!machine.waitForNra()) {
            m_aasdk.Log.Error("Unable to waitForNra() for ${machine.getName()}")
            return false
        }
        return true
    }

    @SuppressWarnings("GroovyUnusedDeclaration")
    protected boolean isAgentAlreadyConfigured(Machine ePOMachine, Machine machine) {
        String ePOShortName = ePOMachine.getName().toLowerCase()
        AResult agentResult = machine.cmdAgentInformation()
        if(null != agentResult && agentResult.getStdOut().toLowerCase().contains(ePOShortName)) {
            return true
        }
        return false
    }

    protected String writeAutoInstConf(Machine targetMachine, Machine epoMachine, boolean writeMlos3 = false) {
        if(writeMlos3) {
            m_aasdk.Log.Info("MLOS3 autoinst.conf values will be written")
        }

        String autoinstConf = ""

        autoinstConf += "AI_ONERR=C\n"
        //autoinstConf += "AI_PART=A\n"
        autoinstConf += "AI_REBOOT=Y\n"

        Credential machineCreds = m_aasdk.getConfig().getCredentials(Constants.CREDENTIAL_TYPE.LINUX)

        autoinstConf += "AI_LICENSE=Y\n"
        autoinstConf += "AI_ROOTPW=${machineCreds.getRootPassword()}\n"
        if(writeMlos3) {
            autoinstConf += "DefPW=${machineCreds.getRootPassword()}\n"
            autoinstConf += "AI_GRUBPW=${machineCreds.getRootPassword()}\n"
        }


        autoinstConf += "AI_OPUSER=Y\n"
        autoinstConf += "AI_OP_USERNAME=${machineCreds.getUsername()}\n"
        if(targetMachine.getRole() == ROLE_TYPE.TIESERVER) {
            autoinstConf += "AI_PW=${machineCreds.getPassword()}\n"
        } else {
            autoinstConf += "AI_OP_PASSWORD=${machineCreds.getPassword()}\n"
        }
        autoinstConf += "AI_OP_REALNAME=${machineCreds.getUsername()}\n"

        if(writeMlos3) {
            autoinstConf += "AI_USR=${machineCreds.getUsername()}\n"
            autoinstConf += "AI_PW=${machineCreds.getPassword()}\n"
            autoinstConf += "AI_NAM=${machineCreds.getUsername()}\n"
        }

        autoinstConf += "AI_NET=Y\n"
        if(targetMachine.hasStaticIpAddress()) {
            //TODO::this will need some fine tunine. Definately won't work this way
            Network networkInfo = m_aasdk.Config.getNetwork(targetMachine.getMachineInfo().networks[0])
            String mask = networkInfo.SubnetMask
            String gateway = networkInfo.DefaultGateway
            autoinstConf += "IPv4=M\n"
            autoinstConf += "IPv4_ADDR=${targetMachine.getIPAddress()}\n"
            autoinstConf += "IPv4_MASK=${mask}\n"
            autoinstConf += "IPv4_GATE=${gateway}\n"
        } else {
            //if(targetMachine.machineInfo.ipStack != Constants.IPSTACK.IPv6 && targetMachine.machineInfo.role != ROLE_TYPE.DXLBROKER)
            autoinstConf += "IPv4=D\n"
        }
        autoinstConf += "SKIP_CARRIER=N\n"

        ArrayList<String> dnsList = m_aasdk.Config.getDNSList(targetMachine.machineInfo.ipStack)
        for(int i = 0; i < dnsList.size(); i++) {
            autoinstConf += "IPv4_DNS${i+1}=${dnsList[i]}\n"
        }

        autoinstConf += "AI_HOST=Y\n"
        if(writeMlos3) {
            autoinstConf += "AI_HOSTNAME=${targetMachine.getFqdn()}\n"
        } else {
            autoinstConf += "AI_HOSTNAME=${targetMachine.getName()}\n"
            autoinstConf += "AI_DOMAINNAME=${targetMachine.getDomain()}\n"
        }

        if(this.role == ROLE_TYPE.MARSERVER) {
            autoinstConf += "AI_IPV6_DISABLE=Y\n"
        }

        if(targetMachine.machineInfo.ipStack != Constants.IPSTACK.IPv4) {
            // Set to 0 to enable IPv6 for Dual Stack or IPv6 machines
            autoinstConf += "AI_ENABLE_IPV6=0\n"
        }
        m_aasdk.Log.Info("new wizard, new rules")
        boolean dxlWithIPv6
        if (this.role == ROLE_TYPE.DXLBROKER) {
            // Common configurations for DXLBROKER role
            autoinstConf += "IPassignment=D\n";
            if(targetMachine.machineInfo.ipStack!=Constants.IPSTACK.IPv4) {
                autoinstConf += "AI_EPO_ADDR=${epoMachine.getIPAddress()}\n";
            }

            // Determine IPversion based on ipStack
            if (targetMachine.machineInfo.ipStack == Constants.IPSTACK.IPv6) {
                autoinstConf += "IPversion=2\n";
                dxlWithIPv6 = true
            } else if (targetMachine.machineInfo.ipStack == Constants.IPSTACK.DUAL_STACK) {
                autoinstConf += "IPversion=3\n";
                dxlWithIPv6 = true
            } else if (targetMachine.machineInfo.ipStack == Constants.IPSTACK.IPv4) {
                autoinstConf += "IPversion=1\n";
            } else {
                m_aasdk.Log.Error("Unknown IP stack type: " + targetMachine.machineInfo.ipStack);
            }
        }

        autoinstConf += "AI_NTP_1=${m_aasdk.Config.getTimeServer()}\n"
        autoinstConf += "AI_NTP_2=${m_aasdk.Config.getIPv6TimeServer()}\n"
        //autoinstConf += "AI_NTP_1=0.pool.ntp.org\n"
        //autoinstConf += "AI_NTP_2=1.pool.ntp.org\n"
        //autoinstConf += "AI_NTP_3=2.pool.ntp.org\n"

        Credential epoCreds = m_aasdk.getConfig().getCredentials(Constants.CREDENTIAL_TYPE.MFS)
        // TIE or TDM or (DXL && ePO domain mismatch)
        // The Domain mismatch is when the ePO machine is on a different domain than regular cda.bea.lab
        if(this.role == ROLE_TYPE.TIESERVER || this.role == ROLE_TYPE.TDMSERVER || (this.role == ROLE_TYPE.DXLBROKER && epoMachine.getDomain().toLowerCase() != m_aasdk.Config.getDomain().toLowerCase())) {
            autoinstConf += "AI_EPO_ADDR=${epoMachine.getIPAddress()}\n"
        } else {
            if(!dxlWithIPv6) {
                autoinstConf += "AI_EPO_ADDR=${epoMachine.getFqdn()}\n"
            }
        }

        autoinstConf += "AI_EPO_PORT=8443\n" // FIXME
        autoinstConf += "AI_EPO_USERNAME=${epoCreds.getUsername()}\n"
        autoinstConf += "AI_EPO_PASSWORD=${epoCreds.getPassword()}\n"

        autoinstConf += "AI_EPO_WAKEUP_PORT=8081\n"

        autoinstConf += "AI_SELECT_SERVICES=Y\n"
        if(this.role == ROLE_TYPE.DXLBROKER || this.role == ROLE_TYPE.TDMSERVER) {
            autoinstConf += "AI_DXL=Y\n"
            autoinstConf += "AI_DXL_PORT=8883\n" // FIXME
        } else {
            autoinstConf += "AI_DXL=N\n"
        }

        Credential defaultCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
        if(this.role == ROLE_TYPE.TIESERVER || this.role == ROLE_TYPE.TDMSERVER) {
            autoinstConf += "AI_TIE=Y\n"
            autoinstConf += "AI_MASTER_MODE=@@AI_MASTER_MODE@@\n" // FIXME
            autoinstConf += "AI_MASTER_HOSTNAME=@@AI_MASTER_HOSTNAME@@\n" // FIXME
            autoinstConf += "AI_MASTER_USERNAME=admin\n" // FIXME
            autoinstConf += "AI_MASTER_PASSWORD=${defaultCreds.rootPassword}\n" // FIXME

            autoinstConf += "AI_PG_USERNAME=readonly\n" // FIXME
            autoinstConf += "AI_PG_PASSWORD=${defaultCreds.rootPassword}\n" // FIXME
        } else {
            autoinstConf += "AI_TIE=N\n"
        }

        if(this.role == ROLE_TYPE.MARSERVER || this.role == ROLE_TYPE.TDMSERVER ) {
            autoinstConf += "AI_AR=Y\n"
            autoinstConf += "AI_MAR=Y\n"
            autoinstConf += "AI_MASTER_MODE=M\n"
        } else {
            autoinstConf += "AI_AR=N\n"
        }

        if(this.role == ROLE_TYPE.ATDSERVER) {
            autoinstConf = ""
            String rootPw = ""
            AResult cmdResult
            Machine appCreateMach = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.APPCREATOR).get(0)
            if(appCreateMach != null) {
                if(Constants.OSVERSION.CENTOS8X == appCreateMach.getOSVersion()) {
                    cmdResult = appCreateMach.execute("/bin/bash -c \"sed -i 's#mirror\\.centos#vault\\.centos#g' /etc/yum.repos.d/*.repo\"", 15, true)
                    if(cmdResult.ResultType != Constants.RESULT_TYPE.SUCCESS){
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL,"writeAutoInstConf(), failed to fix yum repositories on AppCreate machine")
                        return null
                    }
                    cmdResult = appCreateMach.execute("yum -y install python2", 180, true)
                    if(cmdResult.ResultType != Constants.RESULT_TYPE.SUCCESS){
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL,"writeAutoInstConf(), failed to install python2 on AppCreate machine")
                        return null
                    }
                    cmdResult = appCreateMach.execute("python2 -c \"import crypt; print crypt.crypt('${machineCreds.getRootPassword()}')\"", 120, true)
                } else {
                    cmdResult = appCreateMach.execute("python3 -c \"import crypt; print(crypt.crypt('${machineCreds.getRootPassword()}'))\"", 120, true)
                }
                if(cmdResult.ResultType != Constants.RESULT_TYPE.SUCCESS){
                    m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL,"writeAutoInstConf(), failed to get encrypted root password")
                    return null
                }
            }
            autoinstConf += "ATD_ENABLE_ROOT=\"yes\"\n"
            autoinstConf += "ATD_ROOTPWH='${cmdResult.result}'\n"
            autoinstConf += "ATD_DHCP=\"yes\"\n"
            autoinstConf += "ATD_HOSTNAME=\"${targetMachine.getName()}\""
        }

        String filename = m_aasdk.Config.getProjectRoot() + File.separator + targetMachine.getName() + "-" + epoMachine.getName() + "-autoinst.conf"
        if (new File(filename).exists()) {
            new File(filename).delete()
        }

        PrintWriter out = new PrintWriter( filename )
        out.println( autoinstConf )
        out.close()

        return filename
    }

    protected boolean deployNRA(Machine machine) {
        return appLayer.getOSLayer().deployNRA(machine)
    }

    protected boolean onPremAppServerConfigure(String parentClass, Machine machine) {
        if(m_aasdk.Config.isOnPrem()) {
            m_aasdk.Log.Info("${parentClass} onPremAppServerConfigure()")
            m_aasdk.Log.Info("Powering on ${machine.getName()} again... which should also wait for Guest Operations...")
            String IPStack = machine.getMachineInfo().getIpStack()
            boolean powerStatus = this.powerOnAppServer(machine)
            if(powerStatus) {
                Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.EPO).get(0)
                RemoteCommands remoteCommands = null
                if (ePOMachine!=null) {
                    remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())
                }
                boolean deployStatus = deployNRA(machine)
                if(deployStatus) {
                    //this remote command has been required to complete the tie / dxl hand shake since the /var/McAfee/tieserver/policy/dxl.policy did not contain brokers
                    //It doesn't hurt to run it regardless, since we ignore the result but it may be critical to ePO responding to TIE/DXL agent registration
                    try {
                        if (remoteCommands != null) {
                            if(machine.getName().toString().contains("TIE")) {
                                if(appLayerItem.artifactVersion.toString().startsWith("4.7.0.")) {
                                    def lastNumber = appLayerItem.artifactVersion.toString().split("\\.")[3] as int
                                    if (lastNumber >= 400) {
                                        remoteCommands.GetIPV6Enabled(IPStack)
                                    }
                                }
                            }
                            if(!remoteCommands.dxlClientUpdatePolicy()) {
                                m_aasdk.Log.Info("Error running remote command to dxl.client.updatePolicy, possibly because this is not a DXL enabled pod (yet)")
                            }
                            if(!remoteCommands.runServerTaskByName("dxl.serverTask.evaluateTag")) {
                                m_aasdk.Log.Info("Error running remote command 'Manage DXL Brokers', possibly because this is not a DXL enabled pod (yet)")
                            }
                            if(!remoteCommands.runServerTaskByName("tie.serverTask.evaluateTag")) {
                                m_aasdk.Log.Info("Error running remote command 'Apply TIESERVER Tags to TIE Servers', possibly because this is not a TIE enabled pod (yet)")
                            }
                        } else {
                            m_aasdk.Log.Error("Could not send epo remote commands because either epo or remotecommands are null")
                        }
                    } catch (Exception epoCommandExceptionIgnored) {}

                    //When MLOS boots fresh, it runs firstboot.  Firstboot creates a signal file "Started" when it begins and "Done" when complete.
                    //These variables control searching for the MLOS firstboot 'done' indicator
                    long maxTimeout = Constants.secondsToMilliseonds(60*60) //one hour in msec.  Required due to common firstboot behavior for most MLOS machines (firstboot says it can take up to 20 minutes + boot overhead)
                    long doneCheckInterval = Constants.secondsToMilliseonds(2*60) //two minutes.  This is how long between checks for firstboot done files

                    String firstbootFolderBase="/etc/firstboot/"
                    ArrayList<String> doneFolders = ["firstboot06","firstboot96"]
                    ArrayList<String> donePaths = []
                    doneFolders.each({ String doneFolder ->
                        if (machine.dirExists(firstbootFolderBase.concat(doneFolder))) {
                            String donePath = firstbootFolderBase.concat(doneFolder+"/")
                            m_aasdk.Log.Info("Firstboot 'done' file path added: ${donePath}")
                            donePaths.add(donePath)
                        }})

                    m_aasdk.Log.Info("Waiting up to ${Constants.millisecondsToSeconds(maxTimeout)} seconds for firstboot completion indicator in all 'done' paths")
                    boolean doneFound = false
                    long elapsedTime = 0
                    ArrayList<String> doneFilenames = [ "Done", "DONE", "done" ] //MLOS firstboot 'done' filename variants
                    while(!doneFound && elapsedTime < maxTimeout) {
                        //Go through all known variants of the 'done' signal file on known firstboot paths to see if we're finished.
                        //If no done files are found on any of the paths, then we need to keep waiting.
                        doneFound = !donePaths.any({ String donePath ->
                            !doneFilenames.any({String doneFilename ->
                                machine.fileExists(donePath.concat(doneFilename))
                            })
                        })
                        if (!doneFound) {
                            Thread.sleep(doneCheckInterval)
                            elapsedTime += doneCheckInterval
                            m_aasdk.Log.Trace("Waited ${Constants.millisecondsToSeconds(elapsedTime)} of ${Constants.millisecondsToSeconds(maxTimeout)} seconds for firstboot 'done' file")
                        }
                    }

                    try {
                        if (remoteCommands!=null) {
                            if(!remoteCommands.runServerTaskByName("dxl.serverTask.evaluateTag")) {
                                m_aasdk.Log.Info("Error running remote command 'Manage DXL Brokers', possibly because this is not a DXL enabled pod (yet)")
                            }
                            if(!remoteCommands.runServerTaskByName("tie.serverTask.evaluateTag")) {
                                m_aasdk.Log.Info("Error running remote command 'Apply TIESERVER Tags to TIE Servers', possibly because this is not a TIE enabled pod (yet)")
                            }
                        } else {
                            m_aasdk.Log.Error("Could not send epo remote commands because either epo or remotecommands are null")
                        }
                    } catch (Exception epoCommandExceptionIgnored) {}


                    if (!doneFound) {
                        m_aasdk.Log.Error("Could not locate ${machine.getName()} firstboot 'done' file(s) after ${maxTimeout} msec")
                        //We continue, yet there's an excellent chance we are going to mess up the machine by rebooting while firstboot is still executing
                    }

                    if(!appLayer.getOSLayer().postProvision(machine, false)) {
                        m_aasdk.Log.Info("Unable to PostProvision ${machine.getName()}")
                        return false
                    }

                    if (!rebootAndWait(machine)) {
                        return false
                    }
                } else {
                    m_aasdk.Log.Error("Unable to deploy NativeRestAgent to ${machine.getName()}")
                    return false
                }
            } else {
                m_aasdk.Log.Error("Unable to powerOn machine: ${machine.getName()}")
                return false
            }

            m_aasdk.Log.Info("Powering on ${machine.getName()} again... which should also wait for Guest Operations...")
            powerStatus = this.powerOnAppServer(machine)
            if (!powerStatus) {
                m_aasdk.Log.Error("Unable to powerOn machine post provision: ${machine.getName()}")
                return false
            }
           if(!machine.waitForNra()){
               m_aasdk.Log.Error("Unable to getNRA up and running in ${machine.getName()} after reboot")
               return false
           }
        } else {
            m_aasdk.Log.Warn("Skipping ${parentClass} Configure(), not needed in this environment ${m_aasdk.Config.getPodType()}")
        }

        m_aasdk.Log.Info("${parentClass} onPremAppServerConfigure(): true")
        return true
    }

    boolean isDxlBrokerConnected(){
        Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.EPO).get(0)
        EPORemoteCommands remoteCommand = new EPORemoteCommands(m_aasdk,ePOMachine.getName())
        boolean toRet = remoteCommand.dxlBrokerConnected()
        if(!toRet) {
            m_aasdk.Log.Warn("No DXL Brokers were connected. Let's poke EPO")
            if(remoteCommand.runServerTaskByName("dxl.serverTask.evaluateTag")) {
                m_aasdk.Log.Trace("Server task was executed. Sleep for five seconds and check connection status again")
                Thread.sleep(5000)
                toRet = remoteCommand.dxlBrokerConnected()
            } else {
                m_aasdk.Log.Warn("Unable to execute server task 'Manage DXL Brokers'.  Bummer.")
            }
        }
        return toRet
    }

    String getDxlBrokerVersion(Machine oneMachine, int sleepIntervalSeconds, int totalSleepSeconds, boolean fatalOnFailure = true) {
        Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.EPO).get(0)
        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())
        String dxlVersion = null
        String[] namesToCheck = ["McAfee DXL Broker", "Trellix DXL Broker", "DXLBROKR1000"]

        m_aasdk.Log.Info("Querying ${oneMachine.getName()} for its DXL Broker Version using productNames: '${namesToCheck.toString()}'")
        dxlVersion = remoteCommands.getMultiProductVersionContinuously(oneMachine.getName(), namesToCheck, sleepIntervalSeconds, totalSleepSeconds)
        if(null == dxlVersion) {
            m_aasdk.Log.Warn("Unable to determine DXL Broker Version on ${oneMachine.getName()} with productNames: '${namesToCheck.toString()}', retrying after a restart of broker service")
            AResult res = oneMachine.execute("service dxlbroker restart", 300, false)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                m_aasdk.Log.Error("Failed to restart broker}")
            } else {
                m_aasdk.Log.Info("Getting McAfee DXL Broker product version on ${oneMachine.getName()}")
                dxlVersion = remoteCommands.getMultiProductVersionContinuously(oneMachine.getName(), namesToCheck, sleepIntervalSeconds, totalSleepSeconds)
            }
        } else {
            m_aasdk.Log.Info("Successfully got DXL Broker version one ${oneMachine.getName()} using productName '${namesToCheck.toString()}'")
        }

        if(fatalOnFailure && null == dxlVersion) {
            m_aasdk.Log.Error("Unable to determine DXL Broker Version on ${oneMachine.getName()}, exhausted retries")
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, appLayerItem.artifactId, oneMachine.name)
        }

        return dxlVersion
    }

    boolean waitForAndApplyDXLBROKERTag(Machine oneMachine) {
        String tagName = "DXLBROKER"
        m_aasdk.Log.Info("Waiting for and applying ${tagName} tag on ${oneMachine.name}")
        Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(ROLE_TYPE.EPO).get(0)
        RemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, ePOMachine.getName())

        boolean retVal = remoteCommands.waitForTagOnSystem(oneMachine, tagName, 10)
        if(!retVal) {
            retVal = remoteCommands.applyTagToClients(oneMachine.name, tagName)
            if(retVal) {
                m_aasdk.Log.Info("Applied tag ${tagName} on ${oneMachine.name} succeeded")
                if(remoteCommands.runServerTaskByName("dxl.serverTask.evaluateTag")) {
                    m_aasdk.Log.Info("Successfully executed 'Manage DXL Brokers' server task")
                } else {
                    m_aasdk.Log.Warn("Could not execute 'Manage DXL Brokers' server task")
                }
            } else {
                m_aasdk.Log.Error("${this.getClass().getSimpleName()} ${oneMachine.name} is NOT tagged with ${tagName}")
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG, appLayerItem.artifactId, oneMachine.name)
            }
        }
        return retVal
    }

    protected boolean doDebug() {
        return true
    }
}
