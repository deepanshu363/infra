package com.mcafee.mis.aasdk.os.provision.vsphere

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.NetworkAdapter
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.remoting.SshJ
import com.vmware.vim25.*
import com.vmware.vim25.mo.*
import com.vmware.vim25.mo.util.MorUtil
import org.apache.commons.lang.StringUtils
import org.apache.http.conn.ConnectTimeoutException

import javax.net.ssl.*
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.rmi.RemoteException
import java.util.concurrent.ConcurrentHashMap

class VSphereBase {
    private static int m_uploadConnectTimeout = Constants.minutesToMilliseconds(30)
    protected URL m_vcUrl = null
    protected String m_dcName = null //dc = Datacenter
    private String m_vcUsername = null
    private String m_vcPassword = null

    private CDAVirtualMachine m_VmObject = null
    private Task cloneTask = null

    // This is really the serviceInstanceCreationTime
    private static synchronized Date m_lastVMSearchTime = null
    private static synchronized Date m_lastConnectTime = null
    private Date m_vmLastViableTime = null

    protected static synchronized ConcurrentHashMap m_VCenterMap = new ConcurrentHashMap<String, VCenterBase>()

    protected MachineInfo m_machineInfo = null

    protected String parentFolderForCreateDelete = null
    protected String target_folder = null
    protected ArrayList<String> possibleTargetFolders = new ArrayList<String>()
    protected Folder targetFolderObject = null
    protected String fullTargetFolderPath = null

    protected static Core m_aasdk = null

    private static String m_controllerIP = null

    VSphereBase(Core aasdk, MachineInfo machineInfo, String vcenterHost = null, String dataCenterName = null, String vcUsername = null, String vcPassword = null) {
        long startTime = System.currentTimeMillis()

        m_aasdk = aasdk
        m_machineInfo = machineInfo
        m_dcName = dataCenterName
        m_vcUsername = vcUsername
        m_vcPassword = vcPassword

        if(null != vcenterHost) {
            if(vcenterHost.toLowerCase().startsWith("https")) {
                m_vcUrl = new URL("${vcenterHost}/sdk")
            } else {
                m_vcUrl = new URL("https://${vcenterHost}/sdk")
            }
        }
        if(null == m_vcUrl)
            m_vcUrl = new URL("${m_aasdk.Config.getVCenterHostname(machineInfo)}/sdk")
        if(null == m_dcName)
            m_dcName = m_aasdk.Config.getVCenterName(machineInfo.vCenterId)
        if(null == m_vcUsername)
            m_vcUsername = m_aasdk.Config.getVSphereUsername()
        if(null == m_vcPassword)
            m_vcPassword = m_aasdk.Config.getVSpherePassword()

        if(null == m_controllerIP) {
            if(!m_aasdk.Config.isDev()) {
                MachineInfo controllerMachineInfo = m_aasdk.Config.getController()
                if(null != controllerMachineInfo) {
                    m_controllerIP = controllerMachineInfo.getIpAddress().toString()
                }
            } else {
                // https://stackoverflow.com/questions/9481865/getting-the-ip-address-of-the-current-machine-using-java
                m_controllerIP = Inet4Address.getLocalHost().getHostAddress()
            }
        }

        m_aasdk.Log.Debug("m_controllerIP:  ${m_controllerIP}")
        if(m_controllerIP == null){
            m_controllerIP = ""
        }
        m_aasdk.Log.Debug("vSphere constructor: ${m_machineInfo.name}")

        calcFolderPaths()

        if(this.m_machineInfo.inspectVm) {
            doVmInspection()
        }

        long elapsedTime = System.currentTimeMillis() - startTime
        m_aasdk.Log.Trace("Elapsed Time (VM): " + (elapsedTime / 1000) + " secs")
    }

    // TODO: This will eventually go away when ePortal or ResourceManager explicitly tell us which Folder
    // TODO: we should be grabbing images from. For now, though, we have to calculate a lot of it.
    protected calcFolderPaths() {
        String folderPrefix = "OPP"
        String folder
        String rootFolder
        String lowerFolder

        if(null != folder && !(m_aasdk.Config.isEnvUpgrade() && this.m_machineInfo.role == Constants.ROLE_TYPE.CONTROLLER)) {
            this.target_folder = folder
        } else {
            // if CDA on CDA or ( CDA Upgrade and not a controller ) we need to use a different root folder
            if((m_aasdk.Config.isEnvUpgrade() && this.m_machineInfo.role != Constants.ROLE_TYPE.CONTROLLER) || m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA) {
                rootFolder = "CDA-CDA"
                this.parentFolderForCreateDelete = m_aasdk.Config.getPodNumber()
                if(m_aasdk.Config.isStageOrProdUpgrade()) {
                    rootFolder = "CleanLab"
                    this.parentFolderForCreateDelete = "Stage"
                    if(m_aasdk.Config.isProdUpgrade() && m_aasdk.Config.getJmsHost().toUpperCase().contains("CDAAPPPROD001")) {
                        this.parentFolderForCreateDelete = "Prod"
                    }
                }
                if(this.m_machineInfo.role == Constants.ROLE_TYPE.INTEROPJMA || this.m_machineInfo.role == Constants.ROLE_TYPE.INTEROPREAPER || this.m_machineInfo.role == Constants.ROLE_TYPE.INTEROPCAAS) {
                    if( m_aasdk.getConfig().getPodLocation() == Constants.POD_LOCATION.MIC ) {
                        this.target_folder = m_aasdk.Config.getPodNumber()
                    } else {
                        if (!m_aasdk.Config.isStageOrProdUpgrade()) {
                            this.target_folder = "JMA-${m_aasdk.Config.getPodNumber()}"
                        }
                    }
                    if(this.target_folder != null) {
                        this.fullTargetFolderPath = rootFolder + "/" + this.parentFolderForCreateDelete + "/" + this.target_folder
                    } else {
                        this.fullTargetFolderPath = rootFolder + "/" + this.parentFolderForCreateDelete
                    }

                    //targetFolderObject = getFolderFromStringCheckingCache(this.fullTargetFolderPath)
                } else {
                    this.target_folder = this.parentFolderForCreateDelete
                    this.fullTargetFolderPath = rootFolder + "/" + this.target_folder
                    //targetFolderObject = getFolderFromStringCheckingCache(this.fullTargetFolderPath)
                }
            } else {
                this.parentFolderForCreateDelete = "${folderPrefix}-${m_aasdk.Config.getPodNumber(false)}"
                rootFolder = "ICC-${folderPrefix}"
                lowerFolder = "${folderPrefix}-${m_aasdk.Config.getPodNumber(false)}"

                possibleTargetFolders.add(rootFolder + "/" + this.parentFolderForCreateDelete + "/${lowerFolder}-Servers")
                possibleTargetFolders.add(rootFolder + "/" + this.parentFolderForCreateDelete + "/${lowerFolder}-Clients")

                this.target_folder = "${lowerFolder}-Servers"
                if(this.m_machineInfo.role == Constants.ROLE_TYPE.CLIENT) {
                    this.target_folder = "${lowerFolder}-Clients"
                }

                this.fullTargetFolderPath = rootFolder + "/" + this.parentFolderForCreateDelete + "/" + this.target_folder
                //targetFolderObject = getFolderFromStringCheckingCache(this.fullTargetFolderPath)
            }
        }
        // TODO: Orbit: Get the real values from the JSON?
        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            this.parentFolderForCreateDelete = null
            this.target_folder = "${m_aasdk.Config.getOrbitEnv()}"
            possibleTargetFolders.clear()
            this.fullTargetFolderPath = "Live-NPS/${m_aasdk.Config.getOrbitEnv()}"
            possibleTargetFolders.add(this.fullTargetFolderPath)
            possibleTargetFolders.addAll(getBaseImageFolderPaths(this.m_machineInfo))
        }
    }

    private void doVmInspection() {
        m_machineInfo.bitness = Constants.BITNESS.BOTH
        CDAVirtualMachine theVM = getVmObject()

        if(m_machineInfo.os_type == null)
            m_machineInfo.os_type = Constants.OSTYPE.UNKNOWN
        if(m_machineInfo.os_version == null) {
            m_machineInfo.os_version = Constants.OSVERSION.UNKNOWN
            m_machineInfo.os_type = m_machineInfo.os_version.getOstype()
        }

        boolean isCent = false
        boolean isUbuntu = false
        boolean isORL = false
        boolean isMLOS = false
        boolean isDebian =false
        boolean isFedora =false
        boolean isAMZ = false
        if(this.m_machineInfo.os_type == Constants.OSTYPE.UNKNOWN) {
            m_aasdk.Log.Info("Determining OSType in VSphereBase.groovy: ${this.m_machineInfo.getName()}")
            // Determine Windows vs Linux vs Mac

            String guestFullname = theVM.getConfig().getGuestFullName()
            m_aasdk.Log.Info("VM Name: ${theVM.getName()} Guest Fullname: ${guestFullname}")
            String lowercaseGuestName = guestFullname.toLowerCase()
            if(lowercaseGuestName.contains("windows") || lowercaseGuestName.contains("microsoft")) {
                m_machineInfo.os_type = Constants.OSTYPE.WINDOWS

                if(lowercaseGuestName.contains("server 2008 r2")) {
                    m_machineInfo.os_version = Constants.OSVERSION.WIN2K8R2
                    m_machineInfo.bitness = Constants.BITNESS.X64
                } else if(lowercaseGuestName.contains("windows 7")) {
                    m_machineInfo.os_version = Constants.OSVERSION.WIN7
                    m_machineInfo.bitness = Constants.BITNESS.X64
                    if(lowercaseGuestName.contains("32-bit")) {
                        m_machineInfo.bitness = Constants.BITNESS.X32
                    }
                } else if(lowercaseGuestName.contains("windows 8")) {
                    m_machineInfo.os_version = Constants.OSVERSION.WIN8
                } else if(lowercaseGuestName.contains("Windows 10")) {
                    // We can't trust 'Windows 10' here... since the OSes (RS1, RS2, RS3, et al) have differernt build
                    // numbers, but are represented in vSphere with the generic 'Windows 10'
                }
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                }
            }
            if(lowercaseGuestName.contains("red hat") || lowercaseGuestName.contains("centos")) {
                isCent = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                //m_machineInfo.os_version = Constants.OSVERSION.CENTOS6X
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                }
                if(lowercaseGuestName.contains("linux 7")) {
                    m_machineInfo.os_version = Constants.OSVERSION.CENTOS7X
                }else if(lowercaseGuestName.contains("linux 8")) {
                    m_machineInfo.os_version = Constants.OSVERSION.CENTOS8X
                }else if (lowercaseGuestName.contains("linux 6")) {
                    m_machineInfo.os_version = Constants.OSVERSION.CENTOS6X
                }
            }
            if(lowercaseGuestName.contains ("orl")) {
                isORL = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("UEK")) {
                    m_machineInfo.os_version = Constants.OSVERSION.ORL7UEK5
                } else if (lowercaseGuestName.contains("linux 7")) {
                    m_machineInfo.os_version = Constants.OSVERSION.ORL7X
                }else if (lowercaseGuestName.contains("linux 8")) {
                    m_machineInfo.os_version = Constants.OSVERSION.ORL8X
                }else if (lowercaseGuestName.contains("linux 9")) {
                    m_machineInfo.os_version = Constants.OSVERSION.ORL9X
                }else if (lowercaseGuestName.contains("linux 6")) {
                    m_machineInfo.os_version = Constants.OSVERSION.ORL6X
                }else if (lowercaseGuestName.contains("linux 10")) {
                    m_machineInfo.os_version = Constants.OSVERSION.ORL10X
                }
            }
            if(lowercaseGuestName.contains ("mlos")) {
                isMLOS = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("MLOS32")) {
                    m_machineInfo.os_version = Constants.OSVERSION.MLOS32
                }else if(lowercaseGuestName.contains("MLOS210")) {
                    m_machineInfo.os_version = Constants.OSVERSION.MLOS2X
                }else if(lowercaseGuestName.contains("MLOS38")) {
                    m_machineInfo.os_version = Constants.OSVERSION.MLOS3X
                }
            }
            if(lowercaseGuestName.contains("ubuntu")) {
                isUbuntu = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                //m_machineInfo.os_version = Constants.OSVERSION.UBUNTU1404
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                } else if(theVM.name.toLowerCase().contains('1804dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU1804DSK
                } else if(theVM.name.toLowerCase().contains('1804srv')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU1804SRV
                } else if(theVM.name.toLowerCase().contains('1910dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU1910DSK
                } else if(theVM.name.toLowerCase().contains('2004dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2004DSK
                } else if(theVM.name.toLowerCase().contains('2010dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2010DSK
                } else if(theVM.name.toLowerCase().contains('2104')) {
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2104
                } else if(theVM.name.toLowerCase().contains('2110')) {
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2110
                } else if(theVM.name.toLowerCase().contains('mint18')) {
                    m_machineInfo.os_version = Constants.OSVERSION.MINT18X
                } else if(theVM.name.toLowerCase().contains('mint20')) {
                    m_machineInfo.os_version = Constants.OSVERSION.MINT20X
                } else if(theVM.name.toLowerCase().contains('2204dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2204DSK
                } else if(theVM.name.toLowerCase().contains('2304dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2304DSK
                } else if(theVM.name.toLowerCase().contains('2310dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2310DSK
                } else if(theVM.name.toLowerCase().contains('2304')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2304
                } else if(theVM.name.toLowerCase().contains('2310')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2310
                } else if(theVM.name.toLowerCase().contains('2404dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2404DSK
                } else if(theVM.name.toLowerCase().contains('2504dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2504DSK
                } else if(theVM.name.toLowerCase().contains('2510dsk')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2510DSK
                } else if(theVM.name.toLowerCase().contains('2604')){
                    m_machineInfo.os_version = Constants.OSVERSION.UBUNTU2604
                }
            }
            if(lowercaseGuestName.contains("DEBIAN")) {
                isDebian = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                } else if(theVM.name.toLowerCase().contains('9x')){
                    m_machineInfo.os_version = Constants.OSVERSION.DEBIAN9X
                } else if(theVM.name.toLowerCase().contains('10x')){
                    m_machineInfo.os_version = Constants.OSVERSION.DEBIAN10X
                } else if(theVM.name.toLowerCase().contains('11x')){
                    m_machineInfo.os_version = Constants.OSVERSION.DEBIAN11X
                } else if(theVM.name.toLowerCase().contains('12x')){
                    m_machineInfo.os_version = Constants.OSVERSION.DEBIAN12X
                } else if(theVM.name.toLowerCase().contains('13x')){
                    m_machineInfo.os_version = Constants.OSVERSION.DEBIAN13X
                }
            }
            if(lowercaseGuestName.contains("FED")) {
                isFedora = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                } else if(theVM.name.toLowerCase().contains('w3')){
                    m_machineInfo.os_version = Constants.OSVERSION.FEDW3X
                } else if(theVM.name.toLowerCase().contains('s3')){
                    m_machineInfo.os_version = Constants.OSVERSION.FEDS3X
                }
            }
            if(lowercaseGuestName.contains("AMZ")) {
                isAMZ = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                } else if(theVM.name.toLowerCase().contains('AMZ2017')){
                    m_machineInfo.os_version = Constants.OSVERSION.AMZ2017
                } else if(theVM.name.toLowerCase().contains('AMZ2018')){
                    m_machineInfo.os_version = Constants.OSVERSION.AMZ2018
                } else if(theVM.name.toLowerCase().contains('AMZ202')){
                    m_machineInfo.os_version = Constants.OSVERSION.AMZ202X
                }
            }
            if(lowercaseGuestName.contains("sles")) {
                isUbuntu = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                //m_machineInfo.os_version = Constants.OSVERSION.SUSE11SP4
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                }
                if(lowercaseGuestName.contains("sles11")) {
                    m_machineInfo.os_version = Constants.OSVERSION.SUSE11SP4
                } else if (lowercaseGuestName.contains("sles12")) {
                    m_machineInfo.os_version = Constants.OSVERSION.SUSE12SP3
                } else if (lowercaseGuestName.contains("sles12spx")) {
                    m_machineInfo.os_version = Constants.OSVERSION.SUSE12SPX
                } else if (lowercaseGuestName.contains("sles15")) {
                    m_machineInfo.os_version = Constants.OSVERSION.SUSE15SPX
                } else if (lowercaseGuestName.contains("sles16")) {
                    m_machineInfo.os_version = Constants.OSVERSION.SUSE16SPX
                }
            }
            if(lowercaseGuestName.contains("opsuse")) {
                isUbuntu = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                }
                if(lowercaseGuestName.contains("opsuse15")) {
                    m_machineInfo.os_version = Constants.OSVERSION.OPSUSE15X
                }
                if(lowercaseGuestName.contains("opsuse16")) {
                    m_machineInfo.os_version = Constants.OSVERSION.OPSUSE16X
                }
            }
            if(lowercaseGuestName.contains("kali")) {
                isUbuntu = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                }
                if(lowercaseGuestName.contains("kali")) {
                    m_machineInfo.os_version = Constants.OSVERSION.KALIX
                }
            }

            if(lowercaseGuestName.contains("fbsd")) {
                isUbuntu = true
                m_machineInfo.os_type = Constants.OSTYPE.LINUX
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("32-bit")) {
                    m_machineInfo.bitness = Constants.BITNESS.X32
                }
                if(lowercaseGuestName.contains("fbsd")) {
                    m_machineInfo.os_version = Constants.OSVERSION.FBSD13X
                }
            }

            if(lowercaseGuestName.contains("apple")) {
                m_machineInfo.os_type = Constants.OSTYPE.MAC
                // All supported MAC OSes are 64-bit
                m_machineInfo.bitness = Constants.BITNESS.X64
                if(lowercaseGuestName.contains("10.10")) {
                    m_machineInfo.os_version = Constants.OSVERSION.MAC1010
                } else if(lowercaseGuestName.contains("10.11")) {
                    m_machineInfo.os_version = Constants.OSVERSION.MAC1011
                } else if(lowercaseGuestName.contains("10.12")) {
                    m_machineInfo.os_version = Constants.OSVERSION.MAC1012
                } else if(lowercaseGuestName.contains("10.13")) {
                    m_machineInfo.os_version = Constants.OSVERSION.MAC1013
                }
            }
        }

        if(this.m_machineInfo.os_version == Constants.OSVERSION.UNKNOWN) {
            m_aasdk.Log.Info("Determining OSVersion in VSphereBase.groovy for ${this.m_machineInfo.os_type.toString()} CentOS/RedHat? ${isCent} Ubuntu? ${isUbuntu} Oracle Linux? ${isORL} ")
            // Determine the OS 'flavor' using predefined script from the ENUM.
            ArrayList<Constants.OSVERSION> allVersions = Constants.OSVERSION.values().findAll {this.m_machineInfo.os_type == it.ostype}
            allVersions.each {
                if(null != it.detectionCmd && Constants.OSVERSION.UNKNOWN == this.m_machineInfo.os_version) {
                    m_aasdk.Log.Info(it.detectionCmd + " " + it.expectedStrs.collect {it.toString()})

                    Map args = new HashMap()
                    Credential defaultCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
                    String adminUser = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(this.m_machineInfo.osLanguage,"ADMINISTRATOR")
                    String adminPassword = defaultCreds.rootPassword
                    String userDirectory = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(this.m_machineInfo.osLanguage,"USERS")
                    String fileToDownload = "C:\\${userDirectory}\\${adminUser}\\detection-os-version.txt"
                    m_aasdk.Log.Info("Machine OS language doVmInspection(): ${m_machineInfo.osLanguage}")

                    String sanitizedCmd = it.detectionCmd.replaceAll(" ", "-").replaceAll("/", "-")

                    if(Constants.OSTYPE.WINDOWS == m_machineInfo.os_type) {
                        args['username'] = adminUser
                        args['password'] = adminPassword
                        args['programPath'] = "C:\\windows\\system32\\cmd.exe"
                        args['arguments'] = "/c \"${it.detectionCmd} > ${fileToDownload}\""
                    } else if (Constants.OSTYPE.LINUX == m_machineInfo.os_type) {
                        Credential linuxCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.LINUX)
                        adminUser = linuxCreds.rootUsername
                        adminPassword = linuxCreds.rootPassword

                        fileToDownload = "/tmp/detection-os-version.txt"
                        ArrayList<String> cmds = it.detectionCmd.tokenize(" ")
                        String theProgram = "/bin/bash"
                        //String theArgs = cmds.join(" ")
                        String theArgs = "-c \"${cmds.join(" ")} > ${fileToDownload}\""

                        m_aasdk.Log.Info("theProgram: ${theProgram}")
                        m_aasdk.Log.Info("theArgs: ${theArgs}")
                        args['username'] = adminUser
                        args['password'] = adminPassword
                        args['programPath'] = theProgram
                        args['arguments'] = theArgs
                    }

                    // We *have* to use joinPaths here... since the 'downloadFileFromGuest' call is picky about the resulting file destination.
                    String localDestFile = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "${m_machineInfo.getName()}-detection-${sanitizedCmd}.txt")
                    if(!new File(localDestFile).exists()) {
                        m_aasdk.Log.Debug("Executing ${args}")
                        long pidCreated = startProgramInGuest(theVM, args)
                        if(-1L != pidCreated) {
                            if(-1 == getExitCode(theVM, pidCreated, adminUser, adminPassword)) {
                                Thread.sleep(5000)
                            }

                            try {
                                NamePasswordAuthentication theAuth = setNamePasswordAuthentication(adminUser, adminPassword)
                                if(!downloadFileFromGuest(theVM, theAuth, fileToDownload, localDestFile)) {
                                    m_aasdk.Log.Error("Failed to download: ${fileToDownload} to ${localDestFile}")
                                }
                            } catch (Exception ignore) {

                            }
                        } else {
                            m_aasdk.Log.Error("Failed to execute: ${args}")
                        }
                    } else {
                        m_aasdk.Log.Debug("File already exists... so skip execution")
                    }
                    try {
                        ArrayList<String> allLines = new File(localDestFile).readLines()
                        allLines.each {oneLine ->
                            it.expectedStrs.each {oneExpected ->
                                //m_aasdk.Log.Debug("Checking for line: ${oneExpected.toLowerCase()}")
                                if(oneLine.toLowerCase().contains(oneExpected.toLowerCase())) {
                                    m_aasdk.Log.Info("Found version: ${oneLine} = ${it}")
                                    this.m_machineInfo.os_version = it
                                    try {
                                        new File(localDestFile).delete()
                                    } catch (Exception ignore) {

                                    }
                                }
                            }
                        }
                    } catch (Exception ignore) {

                    }
                }
            }
        }

        if(m_machineInfo.os_type == null)
            m_machineInfo.os_type = Constants.OSTYPE.UNKNOWN
        if(m_machineInfo.os_version == null) {
            m_machineInfo.os_version = Constants.OSVERSION.UNKNOWN
            m_machineInfo.os_type = m_machineInfo.os_version.getOstype()
        }

        if(Constants.OSTYPE.UNKNOWN == m_machineInfo.os_type || Constants.OSVERSION.UNKNOWN == m_machineInfo.os_version || Constants.BITNESS.BOTH == m_machineInfo.bitness) {
            m_aasdk.Log.Error("Could not detect all necessary info for ${m_machineInfo.getName()}")
        }
        m_aasdk.Log.Info("Detected ${theVM.getName()} as the following: ${m_machineInfo.os_type} ${m_machineInfo.os_version} ${m_machineInfo.bitness}")
    }

    protected String getFullTargetFolderPath() {
        return fullTargetFolderPath
    }

    public VCenterBase getVCenter(String vcFQDN) {
        String dcName = m_dcName
        String vcUsername = m_vcUsername
        String vcPassword = m_vcPassword
        return m_VCenterMap.computeIfAbsent(vcFQDN, {
            new VCenterBase(m_aasdk, vcFQDN, dcName, vcUsername, vcPassword)
        })
    }

    public VCenterBase getVCenterInstance() {
        String host
        synchronized (this) { // Ensure no other thread modifies m_vcUrl while reading
            if (m_vcUrl == null) {
                throw new Exception("VSphereBase:getVCenterInstance() - Cannot find VCenterInstance, m_vcUrl is null!")
            }
            host = m_vcUrl.getHost()
        }
        return getVCenter(host)
    }

    protected synchronized ServiceInstance getServiceInstance() {
        return getVCenterInstance().getServiceInstance()
    }

    public void changeVCenter(VCenterBase newVcenter) {
        m_vcUrl = newVcenter.m_vcUrl
        m_VCenterMap.putIfAbsent(newVcenter.m_vcUrl, newVcenter)
        m_dcName = newVcenter.getWorkingDatacenter()
        m_VmObject = null
        m_machineInfo.morId = null
        m_machineInfo.vCenterId = Config.getVCenterId(newVcenter.getVCenterHostname())
    }

    void setVmObject(CDAVirtualMachine vmObject) {
        this.m_VmObject = vmObject
        m_lastVMSearchTime = new Date()
        m_vmLastViableTime = new Date()
    }

    protected CDAVirtualMachine getVmObject(boolean vmIsExpected = true) {
        String moRefId = this.m_machineInfo.getMorId()
        if(!StringUtils.isEmpty(moRefId) && m_VmObject != null && m_VmObject.getMOR()?.getVal() == moRefId) {
            if(vmCanBeManaged(m_VmObject)) {
                m_aasdk.Log.Trace("getVmObject() ShortCircuit: ${moRefId} & ${m_VmObject.getName()}")
                return m_VmObject
            } else {
                m_aasdk.Log.Trace("getVmObject() m_VmObject is stale, getting vmObject from vcenter: ${moRefId} & ${m_VmObject.getName()}")
            }
        }
        setVmObject(getVCenterInstance().getCDAVirtualMachineByMoRefId(moRefId))
        if(m_VmObject == null) {
            setVmObject(this.getVmObjectTwo(vmIsExpected))
        }
        if(m_VmObject != null) {
            this.m_machineInfo.morId = m_VmObject.getMOR()?.val?.toString()
        }
        if(m_VmObject != null) {
            this.m_machineInfo.imageVersion = m_VmObject.getCustomAttribute("imageVersion")?.toString()
        }
        return m_VmObject
    }

    private CDAVirtualMachine getVmObjectTwo(boolean vmIsExpected = true) {
        VCenterBase vc = getVCenterInstance()
        boolean svcIsAlive = vc.isServiceInstanceAlive()
        boolean nullObject = null == m_VmObject
        boolean staleSearch = m_lastVMSearchTime == null || m_lastVMSearchTime <= m_lastConnectTime
        boolean staleViable = m_vmLastViableTime == null || m_vmLastViableTime <= m_lastConnectTime
        if(!svcIsAlive || nullObject || staleSearch || staleViable) {
            m_aasdk.Log.Trace("Searching for VM '${this.m_machineInfo.name.toString()}' again: svcIsAlive = ${svcIsAlive} nullObject = ${nullObject} staleSearch = ${staleSearch} staleViable = ${staleViable}")
            if(null != getFullTargetFolderPath()) {
                m_aasdk.Log.Trace("Calling findVm() from getVmObject() Two with folder = ${getFullTargetFolderPath()}")
                this.vmObject = vc.findVm(getFullTargetFolderPath(), this.m_machineInfo.name.toString(), true)
            }
            if (null == m_VmObject) {
                if(null != m_aasdk.Config.sourceVmFolder) {
                    m_aasdk.Log.Trace("Calling findVm() from getVmObject() Two with folder = ${m_aasdk.Config.sourceVmFolder}")
                    this.vmObject = vc.findVm(m_aasdk.Config.sourceVmFolder, this.m_machineInfo.name.toString(), true)
                    if(null == m_VmObject) {
                        m_aasdk.Log.Warn("Unable to find VM ${this.m_machineInfo.name} in folder ${m_aasdk.Config.sourceVmFolder}.")
                    }
                }
            }
            if(null == m_VmObject && m_machineInfo.getRole() == Constants.ROLE_TYPE.INTEROPCAAS) {
                //CAAS is floating in cyberspace without a root folder. So allow this function to search the whole VCenter for it.
                //Restricting this logic to CAAS only right now to prevent machines from being grabbed when they are not appart of the current pod build.
                m_aasdk.Log.Trace("Calling findVm() from getVmObject() Two with no root folder")
                this.vmObject = vc.findVm(null, this.m_machineInfo.name.toString(), false)
            }
            if (null == m_VmObject && vmIsExpected) {
                m_aasdk.Log.Warn("Unable to find VM ${this.m_machineInfo.name}")
            }
        }
        return m_VmObject
    }

    @Deprecated
    protected static boolean powerOffSingleVm(CDAVirtualMachine theVM) {
        boolean toRet = true
        String timingName = "PowerOff ViaVSphere ${theVM.name}"
        m_aasdk.Log.StartTiming(timingName)
        try {
            if (theVM instanceof CDAVirtualMachine) {
                m_aasdk.Log.Info("powerOffSingleVm(${theVM.name})")
                Task task = theVM.powerOffVM_Task()
                String taskRet = task.waitForTask()
                m_aasdk.Log.Debug("powerOffVM_Task(): ${taskRet}")
                toRet &= Task.SUCCESS == taskRet
            } else {
                m_aasdk.Log.Error("powerOffSingleVm(null)")
                toRet &= false
            }
        } catch(Exception ex) {
            m_aasdk.Log.Trace("Failed to power off VM ${theVM.name}", ex)
            toRet = false
        } finally {
            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("PowerOff ViaVSphere", timingName, toRet, null, null, theVM.name)
        }

        return toRet
    }

    protected static boolean powerOffSingleVmEx(CDAVirtualMachine theVM) {
        boolean toRet = false
        if (theVM instanceof CDAVirtualMachine) {
            m_aasdk.Log.Info("powerOffSingleVmEx() ${theVM.name}")
            String timingName = "PowerOff ViaVSphere ${theVM.name}"
            m_aasdk.Log.StartTiming(timingName)
            try {
                Task task = theVM.powerOffVM_Task()
                String taskRet = task.waitForTask()
                toRet = Task.SUCCESS == taskRet
                m_aasdk.Log.Debug("powerOffVM_Task() ${taskRet}")
            } catch (InvalidPowerState ignored) {
                m_aasdk.Log.Trace("powerOffSingleVmEx() InvalidPowerState")
                toRet = true
            } catch (TaskInProgress | InvalidState | NotSupported ex) {
                m_aasdk.Log.Trace("powerOffSingleVmEx() ${ex.dynamicType}", ex)
            } catch (RuntimeFault ex) {
                m_aasdk.Log.Trace("powerOffSingleVmEx() RuntimeFault", ex)
            } catch (RemoteException ex) {
                m_aasdk.Log.Trace("powerOffSingleVmEx() RemoteException", ex)
            } catch (Exception ex) {
                m_aasdk.Log.Trace("powerOffSingleVmEx() Exception", ex)
            }
            // Check the powerState one last time before admitting defeat
            int attempts = 0
            while(!toRet && attempts < 2) {
                m_aasdk.Log.Debug("powerOffSingleVmEx() Checking powerState one last time...")
                try {
                    VirtualMachineRuntimeInfo vmri = theVM.getRuntime()
                    if(vmri.getPowerState() == VirtualMachinePowerState.poweredOff) {
                        m_aasdk.Log.Trace("powerOffSingleVmEx() The last ditch powerState check paid off! The machine is poweredOff! ${theVM.name}")
                        toRet = true
                    }
                } catch(Exception ex) {
                    m_aasdk.Log.Trace("powerOffSingleVmEx() LastDitch Exception", ex)
                    Thread.sleep(1000)
                }
                attempts += 1
            }
            m_aasdk.Log.StopTiming(timingName)
            m_aasdk.Config.addMachineActivity("PowerOff ViaVSphere", timingName, toRet, null, null, theVM.name)
        } else {
            m_aasdk.Log.Error("powerOffSingleVmEx() VM was null")
        }
        return toRet
    }

    protected static boolean isSingleVmPoweredOn(CDAVirtualMachine theVM) {
        if(null == theVM || !(theVM instanceof CDAVirtualMachine)) {
            m_aasdk.Log.Warn("isSingleVmPoweredOn() object is null")
            return false
        }
        VirtualMachineRuntimeInfo vmri = null
        int attempts = 0
        while(null == vmri && attempts <= 6) {
            try {
                vmri = (VirtualMachineRuntimeInfo)theVM.getRuntime()
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Exception in isSingleVmPoweredOn(): ${ex}")
            } finally {
                if(null == vmri) {
                    m_aasdk.Log.Warn("VMRI is null. Sleep 5 seconds and try again for the ${attempts} time")
                    Thread.sleep(Constants.secondsToMilliseonds(5))
                    attempts++
                }
            }
        }
        if(null != vmri) {
            return vmri.getPowerState() == VirtualMachinePowerState.poweredOn
        } else {
            //if we are here and we return false then it's possible that the machine is still running but we returning that is is not
            //this has caused problems with removeIsoFromVm
            m_aasdk.Log.Warn("isSingleVmPoweredOn(): VirtualMachineRuntimeInfo is null")
        }
        return false
    }

    protected boolean addUsbDrive() {
        CDAVirtualMachine thisVM = this.getVmObject()
        m_aasdk.Log.Info("addUsbDrive(): For machine ${thisVM.name}")
        if(!isSingleVmPoweredOn(thisVM)) {
            m_aasdk.Log.Info("addUsbDrive(): Machine is powered off. Proceed with adding the USB drive.")
            ArrayList<VirtualDevice> devices = getDevices(thisVM)
            VirtualUSBController usbController = (VirtualUSBController) devices.find {it -> it instanceof VirtualUSBController}
            if(null == usbController) {
                m_aasdk.Log.Error("addUsbDrive(): Did not find a USB controller for ${thisVM.name}.")
                return false
            } else {
                m_aasdk.Log.Info("addUsbDrive(): Found a USB controller for ${thisVM.name}.")
                SshJ mySsh
                try {
                    String datastoreName = m_aasdk.Config.getDatastoreName(m_machineInfo.datastoreId)
                    if(null == datastoreName || "" == datastoreName) {
                        m_aasdk.Log.Warn("datastoreName was null or blank. Bailing out before we do something stupid.")
                        return false
                    }
                    String remoteDestinationDir = "/vmfs/volumes/${datastoreName}/${m_machineInfo.name}"
                    m_aasdk.Log.Trace("addUsbDrive(): Directory path on the ESX host is: ${remoteDestinationDir}")
                    if(null == remoteDestinationDir || "" == remoteDestinationDir) {
                        m_aasdk.Log.Warn("Directory path to create USB VMDK was null or blank. Bailing out before we do something stupid.")
                        return false
                    }

                    m_aasdk.Log.Debug("addUsbDrive() using SshJ directly")
                    mySsh = getVCenterInstance().getSshJToEsxHost()
                    if(null == mySsh) {
                        m_aasdk.Log.Warn("addUsbDrive(): Failed to getSshJToEsxHost")
                        return false
                    }
                    AResult res = mySsh.execute("cd ${remoteDestinationDir} && vmkfstools -c ${m_machineInfo.usbDiskSizeGB}G usb-vmdk.vmdk")
                    if(Constants.RESULT_TYPE.SUCCESS == res.ResultType) {
                        m_aasdk.Log.Debug("addUsbDrive(): Successfully created a new ${m_machineInfo.usbDiskSizeGB} GB VMDK")
                    } else {
                        m_aasdk.Log.Warn("addUsbDrive(): Unable to create the USB VMDK: ${remoteDestinationDir}")
                        return false
                    }
                    res = mySsh.execute("echo -e 'ehci:0.present = \"TRUE\"\nehci:0.deviceType = \"disk\"\nehci:0.fileName = \"usb-vmdk.vmdk\"\nehci:0.readonly = \"FALSE\"' >> ${remoteDestinationDir}/${m_machineInfo.name}.vmx")
                    if(Constants.RESULT_TYPE.SUCCESS == res.ResultType) {
                        m_aasdk.Log.Debug("addUsbDrive(): Successfully edited the VMX file with USB entries")
                    } else {
                        m_aasdk.Log.Error("addUsbDrive(): Unable to edit the VMX file with USB entries")
                        return false
                    }

                    m_aasdk.Log.Info("addUsbDrive(): Successfully added the USB Drive.")
                } catch(Exception ex) {
                    m_aasdk.Log.Error("addUsbDrive(): Caught exception ${ex.message}")
                    m_aasdk.Log.Error(ex)
                    return false
                } finally {
                    if(null != mySsh) {
                        mySsh.finalize()
                    }
                }
            }
        }
        else {
            m_aasdk.Log.Error("addUsbDrive(): ${m_machineInfo.name} was powered on. Don't proceed with adding usb drive")
            return false
        }
        return true
    }

    protected boolean addUsbLinux(Machine theMach, Boolean useDiffBlock= false){
        m_aasdk.Log.Info("addUsbLinux(): For machine ${theMach.name}")
        String destDir = "/media/usb-drive"
        String mntCmd
        if(theMach.name.toLowerCase().contains('suse')){
            destDir = "/mnt/usb-drive"
            if (useDiffBlock){
                m_aasdk.Log.Info("addUsbLinux(): Mounting the usb drive on /dev/sda3 for ${theMach.name}")
                mntCmd = "sudo mount /dev/sda3 /mnt/usb-drive/ "
            } else {
                m_aasdk.Log.Info("addUsbLinux(): Mounting the usb drive on /dev/sda2 for ${theMach.name}")
                mntCmd = "sudo mount /dev/sda2 /mnt/usb-drive/ "
            }
        } else if(useDiffBlock && theMach.name.toLowerCase().contains('ubu')){
            m_aasdk.Log.Info("addUsbLinux(): Mounting the usb drive on /dev/loop2 for ${theMach.name}")
            mntCmd = "sudo mount /dev/loop2 /media/usb-drive/ "
        }
        else{
            m_aasdk.Log.Info("addUsbLinux(): Mounting the usb drive on /dev/sda1 for ${theMach.name}")
            mntCmd = "sudo mount /dev/sda1 /media/usb-drive/ "
        }
        theMach.execute("sudo mkdir ${destDir}", 120, true)
        AResult mntResult = theMach.execute(mntCmd, 120, true)
        AResult getMntvalue = theMach.execute("sudo bash --login -c \"grep usb-drive /etc/mtab\" ", 120, true)
        theMach.execute("sudo bash --login -c \"echo '${getMntvalue.stdOut}' >> /etc/fstab \" ", 120, true)
        m_aasdk.Log.Info("addUsbLinux(): Rebooting machine ${theMach.name}")
        theMach.reboot(5)

        AResult isMounted
        m_aasdk.Log.Info("mountUsbDrive() Result: ${mntResult.stdOut}")
        if(mntResult.exitCode == 0 && mntResult.resultType == Constants.RESULT_TYPE.SUCCESS) {
            isMounted = theMach.execute("mountpoint ${destDir}", 120, true)
            if(isMounted.stdOut.contains("not")){
                m_aasdk.Log.Error("mountUsbDrive(): Failed to Mount the USB drive on ${theMach.name}. ")
                return false
            }
            else{
                m_aasdk.Log.Info("mountUsbDrive(): Mounted the USB drive on ${m_machineInfo.name}. ")
            }
        }
        else {
            if(!useDiffBlock && (theMach.name.toLowerCase().contains('suse') || theMach.name.toLowerCase().contains('ubu'))){
                m_aasdk.Log.Info("mountUsbDrive(): Retrying the mounting of USB drive on ${m_machineInfo.name}. ")
                addUsbLinux(theMach, useDiffBlock=true)
            } else{
                m_aasdk.Log.Error("mountUsbDrive(): Fialed to Mount the USB drive on ${m_machineInfo.name}. ")
                return false
            }
        }
        return true
    }

    protected boolean setSeLinuxMode(Machine theMach){
        m_aasdk.Log.Info("setSeLinuxMode(): For machine ${theMach.name}")
        String seCmd = 'sudo sed -i "s/SELINUX=permissive/SELINUX=enforcing/ " /etc/selinux/config '

        AResult seResult = theMach.execute(seCmd, 120, true)
        m_aasdk.Log.Info("setSeLinuxMode(): Rebooting machine ${theMach.name}")
        theMach.rebootAndWaitForNra(5)

        AResult seStatus
        m_aasdk.Log.Info("setSeLinuxMode() Result: ${seResult.stdOut}")
        if(seResult.exitCode == 0 && seResult.resultType == Constants.RESULT_TYPE.SUCCESS) {
            seStatus = theMach.execute("sudo sestatus", 120, true)
            if(seStatus.stdOut.contains("permissive")){
                m_aasdk.Log.Warn("setSeLinuxMode(): Failed to set the SeLinux mode on ${theMach.name}. ")

            }
            else{
                m_aasdk.Log.Info("setSeLinuxMode(): set the SeLinux mode on  ${m_machineInfo.name}. ")
            }
        }

        return true
    }

    protected boolean formatUsbDrive(Machine theMach) {
        m_aasdk.Log.Info("formatUsbDrive(): For machine ${theMach.name}")
        if(theMach.isMachineRunning()) {
            // Format the disk
            String diskPartCmd = "diskpart /s ${m_aasdk.Config.getAutomationDir()}\\USBScripts\\diskpart_cmds.txt"
            AResult formatResult = theMach.execute(diskPartCmd, 120, true)
            m_aasdk.Log.Info("formatUsbDrive() Stdout: ${formatResult.stdOut}")
            if(formatResult.exitCode == 0 && formatResult.resultType == Constants.RESULT_TYPE.SUCCESS) {
                if(Constants.OSLANGUAGE.ENGLISH == m_machineInfo.osLanguage) {
                    if(formatResult.stdOut.contains("DiskPart successfully formatted the volume.")) {
                        m_aasdk.Log.Info("formatUsbDrive(): Successfully formatted the USB Drive.")
                    } else {
                        m_aasdk.Log.Warn("formatUsbDrive(): Failed to format the USB drive on ${m_machineInfo.name}. Logged stdout from the disk part cmds run above this log.")
                    }
                } else {
                    m_aasdk.Log.Debug("formatUsbDrive(): ${m_machineInfo.name} is a localized VM, os language = ${m_machineInfo.osLanguage}")
                    if(formatResult.stdOut.contains("100")) {
                        m_aasdk.Log.Info("formatUsbDrive(): Looks like we formatted the USB Drive successfully.")
                    } else {
                        m_aasdk.Log.Warn("formatUsbDrive(): Unable to verify if formatting the USB drive was successful on ${m_machineInfo.name}. Logged stdout from the disk part cmds run above this log.")
                    }
                }
            } else {
                m_aasdk.Log.Warn("formatUsbDrive(): Failed to format the USB drive on ${m_machineInfo.name}, exitCode = ${formatResult.exitCode}. Logged stdout from the disk part cmds run above this log.")
                if(formatResult.stdOut.contains("RESCAN")) {
                    //https://docs.microsoft.com/en-us/troubleshoot/windows-client/deployment/operation-timed-out-error-disk-management-console
                    m_aasdk.Log.Warn("formatUsbDrive(): Ran into a known issue during diskpart. Run commands: sfc /verifyonly and then sfc /scannnow as Administrator on ${m_machineInfo.name} before rerunning this command: ${diskPartCmd}")
                }
            }
        } else {
            m_aasdk.Log.Error("formatUsbDrive(): VM ${m_machineInfo.name} is not powered on")
        }
        return true
    }

    protected boolean uploadUsbScriptsToMachine(Machine theMach) {
        m_aasdk.Log.Info("uploadUsbScriptsToMachine(): For machine ${m_machineInfo.name}")
        if(theMach.isMachineRunning()) {
            String srcDir = m_aasdk.Config.joinPaths(m_aasdk.getConfig().projectRoot, "appLayer", "USBScripts")
            String destDir = m_aasdk.Config.joinPaths(m_aasdk.Config.getAutomationDir(), "USBScripts")
            m_aasdk.Log.Info("uploadUsbScriptsToMachine(): Uploading ${srcDir} to ${destDir}")
            if(!theMach.uploadDirectory(srcDir, destDir, false)) {
                m_aasdk.Log.Error("Unable to upload USBScripts directory to ${m_machineInfo.name}")
                return false
            }
            m_aasdk.Log.Info("uploadUsbScriptsToMachine(): Successfully uploaded USBScripts directory files to ${destDir} on ${m_machineInfo.name}")
        } else {
            m_aasdk.Log.Error("uploadUsbScriptsToMachine(): Failed to power on VM ${m_machineInfo.name}")
            return false
        }
        return true
    }

    protected boolean deleteVMDKEntries() {
        m_aasdk.Log.Info("deleteVMDKEntries(): For machine ${m_machineInfo.name}")
        SshJ mySsh
        try {
            String datastoreName = m_aasdk.Config.getDatastoreName(m_machineInfo.datastoreId)
            if(null == datastoreName || "" == datastoreName) {
                m_aasdk.Log.Warn("datastoreName to remove USB VMDK was null or blank. Bailing out before we do something stupid.")
                return false
            }
            String remoteDestinationDir = "/vmfs/volumes/${datastoreName}/${m_machineInfo.name}"
            m_aasdk.Log.Trace("deleteVMDKEntries(): Directory path on the ESX host is: ${remoteDestinationDir}")
            m_aasdk.Log.Debug("deleteVMDKEntries() using SshJ directly")
            mySsh = getVCenterInstance().getSshJToEsxHost()
            if(null == mySsh) {
                m_aasdk.Log.Error("deleteVMDKEntries(): Failed to getSshJToEsxHost")
                return false
            }
            AResult res = mySsh.execute("cd ${remoteDestinationDir} && rm usb-vmdk*.vmdk")
            if(Constants.RESULT_TYPE.SUCCESS == res.ResultType) {
                m_aasdk.Log.Info("deleteVMDKEntries(): Successfully deleted USB VMDK files")
            } else {
                m_aasdk.Log.Warn("deleteVMDKEntries(): Unable to delete the USB VMDK at ${remoteDestinationDir}")
                return false
            }
            return true
        } catch(Exception ex) {
            m_aasdk.Log.Error(ex.message)
            m_aasdk.Log.Error(ex)
            return false
        } finally {
            if(null != mySsh) {
                mySsh.finalize()
            }
        }
    }

    /**
     * Returns true if the VM can be managed
     * @param VirtualMachine vm
     * @return
     */
    static boolean vmCanBeManaged(VirtualMachine vm) {
        try {
            return vm?.getRuntime()?.connectionState?.toString()?.equals('connected') ?: false
        }
        catch(Exception e){
            //This is where we go when the connection times out in the middle of checking the connection state *facepalm* (Yes this happened)
            m_aasdk.Log.Trace("vmCanBeManaged: Exception encountered with machine: '${vm.name}'. Exception: ${e.message}")
            return false
        }
    }

    boolean wasCloneSuccessful() {
        boolean toRet = false
        if(this.cloneTask != null) {
            m_aasdk.Log.Info("Waiting for VM '${this.m_machineInfo.name}' to clone...")
            String result = null
            this.vmObject = null
            try {
                result = waitForTaskAndCatch(this.cloneTask)
            } catch(Exception e) {
                m_aasdk.Log.Error("Exception while calling cloneTask.waitForTask(): " + e.message)
            } finally {
                this.cloneTask = null
            }

            if(result != Task.SUCCESS) {
                m_aasdk.Log.Error("wasCloneSuccessful(): Unable to clone VM '${this.m_machineInfo.name.toString()}'- result is: ${result}")
            } else {
                m_aasdk.Log.Trace("wasCloneSuccessful(): VM '${this.m_machineInfo.name.toString()}' was cloned: ${result}")
                toRet = true
            }
        } else {
            m_aasdk.Log.Warn("wasCloneSuccessful(): cloneTask was null")
        }
        return toRet
    }

    protected static String waitForTaskAndCatch(Task theTask) {
        String result = "error"
        try {
            if(null != theTask) {
                result = theTask.waitForTask()
            } else {
                m_aasdk.Log.Trace("waitForTaskAndCatch(): theTask was null")
            }
        } catch (RemoteException | InterruptedException ex) {
            m_aasdk.Log.Warn("Exception caught in waitForTaskAndCatch: ${ex.message}")
        }
        return result
    }

    /**
     * Internal task to clone a VM
     * @param targetFolder
     * @return
     */
    protected boolean _cloneVm(String targetFolder) {
        boolean toRet
        if(targetFolder == null) {
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "Target folder is null")
        }

        m_aasdk.Log.Trace("Calling getCloneSourceVmObjectSchemaV3() from _cloneVm()")
        CDAVirtualMachine sourceVmObject = getCloneSourceVmObjectSchemaV3()

        if(sourceVmObject instanceof CDAVirtualMachine && sourceVmObject != null) {
            Folder actualFolder = getVCenterInstance().getFolderFromStringCheckingCache(targetFolder)
            if (null == actualFolder) {
                m_aasdk.Log.Info("Unable to find ${targetFolder}. Let's create it!")
                actualFolder = getVCenterInstance().createFolderStructure(this.fullTargetFolderPath)
                //actualFolder = getFolderFromStringCheckingCache(targetFolder)
            }
            if (null == actualFolder) {
                m_aasdk.Log.Error("Target Folder was null")
                toRet = false
            } else {
                m_aasdk.Log.Info("Source VM Name: ${sourceVmObject.name}")
                m_aasdk.Log.Info("Target Folder:  ${actualFolder.name}")
                m_aasdk.Log.Info("Target VM Name: ${this.m_machineInfo.name.toString()}")

                this.cloneTask = _ActuallyCloneVm(sourceVmObject, actualFolder)
                toRet = this.cloneTask != null
            }
        } else {
            m_aasdk.Log.Error("Source VM object is null")
            toRet = false
        }

        return toRet
    }

    /**
     * Clone a VM or Template
     * @param sourceVm        The to-be-clone VM or Template
     * @param cloneToFolder    The ESX folder where the new VM will reside
     * @return
     */
    protected Task _ActuallyCloneVm(CDAVirtualMachine sourceVm, Folder cloneToFolder, boolean inspectOsNames = false) {
        Task task = null

        // If we're an 'UNKNOWN' os_type AND VMWare says we're Apple... then set the os_type to MAC.
        // This ensures we clone the VM to the correct (apple) host when we don't have a proper machine_info object
        // This is needed when we're called through cloneAllVMsToFolder()
        if(inspectOsNames) {
            String guestFullnameLower = sourceVm.getConfig().getGuestFullName().toLowerCase()
            if(guestFullnameLower.contains("windows") || guestFullnameLower.contains("microsoft")) {
                this.m_machineInfo.os_type = Constants.OSTYPE.WINDOWS
            } else if(guestFullnameLower.contains("apple")) {
                this.m_machineInfo.os_type = Constants.OSTYPE.MAC
            } else {
                this.m_machineInfo.os_type = Constants.OSTYPE.LINUX
            }
        }

        if(!StringUtils.isEmpty(this.m_machineInfo.name) && "TIN" == this.m_machineInfo.name.substring(0, 3) && Constants.OSTYPE.WINDOWS == this.m_machineInfo.os_type) {
            m_aasdk.Log.Info("Clone with Tintri instead")

            Tintri myTin = new Tintri(m_aasdk)

            String clusterName = m_aasdk.Config.getClusterName(this.m_machineInfo.clusterId)
            String datastoreName = m_aasdk.Config.getDatastoreName(this.m_machineInfo.datastoreId)
            String sourceVmName = sourceVm.getName()
            //String sourceVmFolder = "CDA-UpdatedImages-${datastoreName}"
            String sourceVmFolder = sourceVm.getParent().getName() //"CDA-UpdatedImages-${datastoreName}"
            String datastoreFqdn = "${datastoreName}.beaeng.mfeeng.org"
            String destVmPrefix = UUID.randomUUID().toString().substring(0, 8)
            String destVCenterFqdn = m_aasdk.Config.getVCenterHostname()

            String guid = myTin.getVmGuid(sourceVmName, sourceVmFolder, datastoreName)
            if(null == guid) {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.TINTRI, "Unable to get VM GUID for", sourceVmName)
                System.exit(1)
            } else {
                m_aasdk.Log.Info("VM GUID is ${guid}")
            }

            boolean tintriCloneStatus = myTin.cloneVmFromVSphereFolderAndName(sourceVmName, sourceVmFolder, datastoreFqdn, destVmPrefix, destVCenterFqdn, clusterName, cloneToFolder.getName())
            m_aasdk.Log.Info("tintriCloneStatus = ${tintriCloneStatus}")
            if(tintriCloneStatus) {
                CDAVirtualMachine theVM = getVCenterInstance().getCDAVirtualMachine(cloneToFolder, destVmPrefix)
                if(null != theVM) {
                    m_aasdk.Log.Info("Renaming VM ${destVmPrefix} to ${this.m_machineInfo.name}")
                    Task renameTask = theVM.rename_Task(this.m_machineInfo.name)
                    if(Task.SUCCESS == waitForTaskAndCatch(renameTask)) {
                        m_aasdk.Log.Info("VM was renamed. Powering on now...")
                        task = theVM.powerOnVM_Task(null)
                    }
                }
            }
        } else {
            m_aasdk.Log.Info("Clone with VSphere")
            VirtualMachineCloneSpec vmcs = getCloneSpecSingleVm(sourceVm, this.m_machineInfo)
            VirtualMachineRelocateSpec relSpec = getRelocationSpecFromConfig(this.m_machineInfo)

            vmcs.setLocation(relSpec)
            vmcs.setTemplate(false)
            vmcs.setPowerOn(false)

            this.m_machineInfo.imageVersion = sourceVm.getCustomAttribute("imageVersion")
            task = sourceVm.cloneVM_Task(cloneToFolder, this.m_machineInfo.name, vmcs)
        }

        return task
    }

    private static VirtualMachineConfigSpec getCommonConfigSpec(CDAVirtualMachine source_vm, MachineInfo machineInfo) {
        VirtualMachineConfigSpec configSpec = new VirtualMachineConfigSpec()
        configSpec.numCPUs = machineInfo.cpus
        configSpec.numCoresPerSocket = machineInfo.cpus
        configSpec.memoryMB = machineInfo.memory
        String hwVersion = source_vm.getConfig().version
        if(null != hwVersion) {
            int hwVer = Integer.parseInt(hwVersion.replace("vmx-", ""))
            // NestedHV only supported at HW Version 9 and above
            if(hwVer >= 9) {
                configSpec.setNestedHVEnabled(machineInfo.getEnableHardwareVirtualization())
            }
        }

        if(null == configSpec.tools) {
            configSpec.tools = new ToolsConfigInfo()
        }
        configSpec.tools.syncTimeWithHost = true

        return configSpec
    }

    private VirtualMachineCloneSpec getCloneSpecSingleVm(CDAVirtualMachine source_vm, MachineInfo machineInfo) {
        VirtualMachineConfigSpec configSpec = getCommonConfigSpec(source_vm, machineInfo)
        VirtualMachineCloneSpec cloneSpec = new VirtualMachineCloneSpec()
        VirtualDeviceConfigSpec[] allDeviceSpecs = new ArrayList<VirtualDeviceConfigSpec>()

        // Check if Kernel Debugging is enabled to to add an extra NIC
        VirtualDeviceConfigSpec kernalDebug = tryGetKernalDebugNicSpec(machineInfo)
        if(kernalDebug != null){
            allDeviceSpecs += kernalDebug
        }

        allDeviceSpecs += getAllNicSpecsForMachine(source_vm, machineInfo, true)
        allDeviceSpecs += getAllDiskSpecsForMachine(source_vm, machineInfo)

        //Windows arm machines cannot use SCSI disk controllers
        if(Constants.OSTYPE.WINDOWS == machineInfo.getOs_type() && m_aasdk.getConfig().getClusterName(machineInfo.getClusterId()).toUpperCase().contains("ARM")) {
            allDeviceSpecs += replaceSCSIWithSATA(source_vm)
        }

        configSpec.setDeviceChange(allDeviceSpecs)

        OptionValue[] extraConfig = new ArrayList<OptionValue>()
        OptionValue opt1 = new OptionValue()
        // This *must* be prefaced with 'guestinfo.'.  If it's not, we won't be able to read the value from inside the OS
        // http://tech.lazyllama.com/2010/06/22/passing-info-from-powercli-into-your-vm-using-guestinfo-variables/
        opt1.setKey("guestinfo.cda.controller.ip")
        opt1.setValue(m_controllerIP)

        extraConfig += opt1
        //m_aasdk.Log.Trace("Setting extraConfig object in getSimpleCloneSpec(): ${opt1.toString()}")
        //m_aasdk.Log.Trace("Setting extraConfig object in getSimpleCloneSpec(): ${extraConfig.toString()}")
        configSpec.setExtraConfig(extraConfig)
        cloneSpec.setConfig(configSpec)

        if(canCustomizeOS(machineInfo)) {
            cloneSpec.setCustomization(getCustomizationSpecSingleVm(configSpec, machineInfo))
            //We don't really care about sourceVm.checkCustomizationSpec. If the customization spec is bad, let vSphere tell us. Also this function is broken anyways, when adding additional nics it does not validate correctly.
            //sourceVm.checkCustomizationSpec(vmcs.customization)
        }

        return cloneSpec
    }

    private static CustomizationSpec getCustomizationSpecSingleVm(VirtualMachineConfigSpec configSpec, MachineInfo machineInfo) {
        CustomizationSpec customizationSpec = new CustomizationSpec()
        Constants.OSVERSION osVersion = machineInfo.getOs_version()
        Constants.OSTYPE osType = machineInfo.getOs_type()
        String vmName = machineInfo.name.toString()

        CustomizationFixedName hostname_fixed = new CustomizationFixedName()
        hostname_fixed.setName(vmName.replace("_", "-"))

        //FIXME: FedRamp audit: This needs to be looked into further.  Perhaps send the entire MachineInfo into this method?
        Credential defaultCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
        Credential domainCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)
        String domain = domainCreds.getDomain().toUpperCase()
        String username = domainCreds.getUsername()

        if(machineInfo.hasStaticIpAddress()) {
            //TODO::This stuff all needs to be re-sorted out with multiple nics
            CustomizationIPSettings adapter = new CustomizationIPSettings()
            String ipAddressToUse = machineInfo.getIpAddress()
            m_aasdk.Log.Info("Fixed IP: ${ipAddressToUse}")
            CustomizationFixedIp fixedIp = new CustomizationFixedIp()
            fixedIp.setIpAddress(ipAddressToUse)
            adapter.setIp(fixedIp)

            // Only set Domain, DNS, Subnet and Gateway if we want a Static IP.
            adapter.setDnsDomain(domain)
            //adapter.setDnsServerList(dnsList)
            //adapter.setSubnetMask(subnetMask)
            //adapter.setGateway(gatewayList)

            //TODO::This stuff all needs to be re-sorted out with multiple nics
            CustomizationGlobalIPSettings ip_custom = new CustomizationGlobalIPSettings()
            //ip_custom.dnsServerList = dnsList
            //ip_custom.dnsSuffixList = [m_aasdk.getConfig().getDomain()]
            //customizationSpec.globalIPSettings = ip_custom
        }
        else {
            customizationSpec.globalIPSettings = new CustomizationGlobalIPSettings()
        }

        // Create network adapter mappings for each nic
        VirtualDeviceConfigSpec[] nicSpecs = new ArrayList<VirtualDeviceConfigSpec>()
        configSpec.getDeviceChange().each {
            if(it.getDevice() instanceof VirtualEthernetCard){
                nicSpecs += it
            }
        }
        CustomizationAdapterMapping[] adapterMappings = new CustomizationAdapterMapping[nicSpecs.size()]
        for (int i = 0; i < adapterMappings.size(); i++) {
            CustomizationAdapterMapping adapterMapping = new CustomizationAdapterMapping()
            CustomizationIPSettings ipSettings = new CustomizationIPSettings()
            ipSettings.setIp(new CustomizationDhcpIpGenerator())
            adapterMapping.setAdapter(ipSettings)
            adapterMappings[i] = adapterMapping
        }
        customizationSpec.setNicSettingMap(adapterMappings)

        if(Constants.OSTYPE.WINDOWS == osType) {
            // set the hostname
            // CustomizationSysprep custom_ident = (CustomizationSysprep) specItem.spec.identity
            CustomizationSysprep custom_ident = new CustomizationSysprep()
            custom_ident.guiUnattended = new CustomizationGuiUnattended()

            custom_ident.guiUnattended.autoLogon = true
            custom_ident.guiUnattended.autoLogonCount = 1

            custom_ident.guiUnattended.timeZone = 4
            custom_ident.guiUnattended.password = new CustomizationPassword()
            custom_ident.guiUnattended.password.value = defaultCreds.rootPassword
            custom_ident.guiUnattended.password.plainText = true

            //String password = domainCreds.getPassword()

            custom_ident.identification = new CustomizationIdentification()

            custom_ident.identification.domainAdmin = domainCreds.getRootUsername() + "@" + domainCreds.getDomain()

            custom_ident.identification.domainAdminPassword = new CustomizationPassword()
            custom_ident.identification.domainAdminPassword.value = domainCreds.getRootPassword()
            custom_ident.identification.domainAdminPassword.plainText = true
            custom_ident.identification.joinDomain = domainCreds.getDomain()

            custom_ident.userData = new CustomizationUserData()
            custom_ident.userData.computerName = hostname_fixed
            custom_ident.userData.fullName = "MIS"
            custom_ident.userData.orgName = "Interop"

            // For 2K3 and WinXP, we need to provide licensing info to Sysprep
            if(Constants.OSVERSION.WIN2K3 == osVersion) {
                custom_ident.userData.productId = "C9PCT-FWCWW-M9FYF-4K77M-D33HT"
            } else if (Constants.OSVERSION.WINXP == osVersion) {
                custom_ident.userData.productId = "CFHV7-JJ27G-RW3GX-YCRXF-F4KWW"
            } else {
                custom_ident.userData.productId = ""
            }

            String[] commands = new ArrayList<String>()
            custom_ident.guiRunOnce = new CustomizationGuiRunOnce()
            commands += "net localgroup Administrators ${domain}\\${username} /add"

            // Prevent OSes from sleeping on battery
            commands += "powercfg.exe -change -monitor-timeout-dc 0"
            commands += "powercfg.exe -change -standby-timeout-dc 0"
            commands += "powercfg.exe -change -hibernate-timeout-dc 0"

            // Prevent OSes from sleeping on AC power
            commands += "powercfg.exe -change -monitor-timeout-ac 0"
            commands += "powercfg.exe -change -standby-timeout-ac 0"
            commands += "powercfg.exe -change -hibernate-timeout-ac 0"

            // Only necessary for Win8+ for now... but run it for everyone... just because.
            commands += "REG ADD \"HKLM\\Software\\Policies\\Microsoft\\Windows\\Personalization\" /v NoLockScreen /t REG_DWORD /d 1 /f"

            custom_ident.guiRunOnce.setCommandList(commands)

            CustomizationWinOptions custom_options = new CustomizationWinOptions()
            custom_options.changeSID = true

            if(Constants.OSVERSION.WIN2K3 == osVersion) {
                custom_ident.licenseFilePrintData = new CustomizationLicenseFilePrintData()
                custom_ident.licenseFilePrintData.autoMode = CustomizationLicenseDataMode.perServer
                custom_ident.licenseFilePrintData.autoUsers = 5
            }

            customizationSpec.identity = custom_ident
            customizationSpec.options = custom_options
        }
        else if(Constants.OSTYPE.LINUX == osType && (!osVersion.id.contains("MLOS") && !osVersion.id.contains("FED") && !osVersion.id.contains("AMZ") && !osVersion.id.contains("OPSUSE") && !osVersion.id.contains("MINT21X"))) {
            m_aasdk.Log.Info("Do Linux customization")
            CustomizationLinuxPrep linuxIdent = new CustomizationLinuxPrep()
            //linuxIdent.domain = m_aasdk.Config.getDomain()
            linuxIdent.domain = domain
            linuxIdent.hostName = hostname_fixed

            CustomizationLinuxOptions custom_options = new CustomizationLinuxOptions()

            //specItem.spec.identity = linuxIdent
            //specItem.spec.options = custom_options

            customizationSpec.identity = linuxIdent
            customizationSpec.options = custom_options
        } else if(Constants.OSTYPE.MAC == osType) {
            m_aasdk.Log.Info("Do MAC customization")
        }

        return customizationSpec
    }

    protected VirtualDeviceConfigSpec tryGetKernalDebugNicSpec(MachineInfo machineInfo){
        // Check if Kernel Debugging is enabled to to add an extra NIC
        boolean enableKernalDebugging = false
        if(machineInfo.getOs_type() == Constants.OSTYPE.WINDOWS && (machineInfo.getRole() == Constants.ROLE_TYPE.CLIENT || machineInfo.getRole() == Constants.ROLE_TYPE.CONTROLLER) ) {
            m_aasdk.Log.Info("Check if EnableKernelDebugging is set in User Parameters...")
            if(null != Config.nullOrValue(Config.getUserParamItem("EnableKernelDebugging"))) {
                if(Config.getUserParamItem("EnableKernelDebugging").toString().toLowerCase() == "true") {
                    enableKernalDebugging = true
                    m_aasdk.Log.Info("EnableKernelDebugging is true...")
                }
            }
        }
        if(null != Config.nullOrValue(Config.getUserParamItem("KernelDebuggingClients"))) {
            m_aasdk.Log.Info("Check if KernelDebuggingClients is set in User Parameters...")
            String kdClients = Config.getUserParamItem("KernelDebuggingClients").toString().toUpperCase()
            m_aasdk.Log.Info("KernelDebuggingClients: "+kdClients)
            m_aasdk.Log.Info("OSVersion check: "+ machineInfo.getOs_version().toString().toUpperCase())
            if( ! (kdClients.split(",").contains(machineInfo.getOs_version().toString().toUpperCase()) || machineInfo.getName().toUpperCase().contains("CTRL")) ) {
                m_aasdk.Log.Info("KernelDebuggingClients check: FALSE...")
                enableKernalDebugging = false
            }
        }

        if(enableKernalDebugging) {
            m_aasdk.Log.Info("Adding second NIC to allDeviceSpecs...")
            if(machineInfo.getNetworks() != null && machineInfo.getNetworks().size() > 0) {
                int netId = machineInfo.getNetworks()[0] //every machine should have an autmation network at this point right?
                VirtualDeviceConfigSpec nicSpec = createNicSpec(m_aasdk.getConfig().getNetworkName(netId).toString(), "Network Adapter KD", -100, false) //We need an E1000 nic in order to run network kernel debugging
                return nicSpec
            }
        }
        return null
    }

    public ArrayList<VirtualDeviceConfigSpec> getAllNicSpecsForMachine(CDAVirtualMachine source_vm, MachineInfo machineInfo, boolean addAutomationNetwork = true){
        ArrayList<VirtualDeviceConfigSpec> allNetworkDeviceSpecs = new ArrayList<VirtualDeviceConfigSpec>()
        ArrayList<VirtualEthernetCard> nics = new ArrayList<VirtualEthernetCard>()

        if(source_vm != null) {
            ArrayList<VirtualDevice> devices = getDevices(source_vm)
            devices.each{
                if(it instanceof VirtualEthernetCard){
                    nics += it
                }
            }
        }

        ArrayList<com.mcafee.mis.aasdk.common.Network> machineNetworks = new ArrayList<com.mcafee.mis.aasdk.common.Network>()
        boolean hasAutomationNet = false
        for(int i = 0; i < machineInfo.networks.size(); i++){
            com.mcafee.mis.aasdk.common.Network net = Config.getNetwork(machineInfo.networks[i])
            if(net != null) {
                machineNetworks.add(net)
                if(net.Automation) {
                    hasAutomationNet = true
                }
            }
        }
        if(addAutomationNetwork && !hasAutomationNet){
            com.mcafee.mis.aasdk.common.Network automationNetwork = Config.getFirstAutomationNetwork()
            if(automationNetwork != null){
                machineNetworks.add(automationNetwork)
            } else {
                throw new Exception("Unable to find automation network in PBJ for ${machineInfo.name}. Cannot provision pod.")
            }
        }

        boolean createVmxNetThree = (machineInfo.os_type == Constants.OSTYPE.WINDOWS || machineInfo.os_version.id.toLowerCase().contains("ubuntu") || machineInfo.os_version.id.toLowerCase().contains("suse") || machineInfo.m_name.toUpperCase().contains("SIEM") || machineInfo.m_name.toUpperCase().contains("SWG") ||  machineInfo.os_version.id.toLowerCase().contains("mlos") || machineInfo.getRole().delayProvision)
        for(int i = 0; i < machineNetworks.size(); i++){
            if(i < nics.size()) {
                VirtualEthernetCard the_card = nics[i]
                VirtualDeviceConfigSpec deviceSpec = new VirtualDeviceConfigSpec()
                deviceSpec.operation = VirtualDeviceConfigSpecOperation.edit
                VirtualDeviceConnectInfo connectInfo = new VirtualDeviceConnectInfo()
                connectInfo.setConnected(true)
                connectInfo.setStartConnected(true)
                connectInfo.setAllowGuestControl(true)
                the_card.setConnectable(connectInfo)
                the_card.setWakeOnLanEnabled(true)

                // Generate a new MAC address... no matter what.
                the_card.setAddressType("Generated")
                deviceSpec.setDevice(the_card)

                String vlanNetworkName =  machineNetworks[i].Name
                m_aasdk.Log.Info("Preferred Network VLAN: ${vlanNetworkName}")
                VirtualDeviceBackingInfo backingDevice = getVCenterInstance().getNetworkBackingInfo(vlanNetworkName)
                deviceSpec.device.backing = backingDevice
                allNetworkDeviceSpecs += deviceSpec
            } else {
                String adapterName = "Network Adapter ${i + 1}"
                String networkName = machineNetworks[i].Name
                if(networkName == null) {
                    throw new Exception("Unable to networkName for ${adapterName} with networkId \"${machineNetworks[i].Id}\" on ${machineInfo.name}")
                }
                m_aasdk.Log.Info("m_machineInfo.${adapterName}: " + machineNetworks[i].Name)
                m_aasdk.Log.Info("netName: " + networkName)
                allNetworkDeviceSpecs += createNicSpec(networkName, adapterName, i + 1, createVmxNetThree)
            }
        }
        return allNetworkDeviceSpecs
    }

    public static ArrayList<VirtualDeviceConfigSpec> getAllDiskSpecsForMachine(CDAVirtualMachine source_vm, MachineInfo machineInfo) {
        ArrayList<VirtualDeviceConfigSpec> diskSpecs = new ArrayList<VirtualDeviceConfigSpec>()

        ArrayList<VirtualDevice> devices = getDevices(source_vm)
        VirtualDisk theDisk = (VirtualDisk)devices.find{ it -> it instanceof VirtualDisk }
        diskSpecs += createDiskEditSpec(theDisk, machineInfo.getDiskSizeGB(), machineInfo.getRole())
        if (Constants.ROLE_TYPE.CONTROLLER == machineInfo.getRole() && !machineInfo.masterVM.toString().toUpperCase().contains("CTRLVS") && !(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE)) {
            int additionalDiskSizeGb = 50
            int additionalDiskSizeKb = additionalDiskSizeGb * 1024 * 1024
            String diskMode = "persistent"
            String datastoreName = m_aasdk.getConfig().getDatastoreName(machineInfo.datastoreId)
            int cKey = 1000
            VirtualDeviceConfigSpec diskSpec = createDiskSpec(datastoreName, cKey, additionalDiskSizeKb, diskMode, 1, 1, machineInfo.getRole())
            diskSpecs += diskSpec
        }

        return diskSpecs
    }

    public static VirtualDeviceConfigSpec createDiskEditSpec(VirtualDisk theDisk, Integer diskSizeGb, Constants.ROLE_TYPE machineRoleType = Constants.ROLE_TYPE.CLIENT){
        if(null != diskSizeGb) {
            if(null != theDisk) {
                VirtualDeviceConfigSpec deviceSpec = new VirtualDeviceConfigSpec()
                deviceSpec.operation = VirtualDeviceConfigSpecOperation.edit

                int newDiskSizeInKB = diskSizeGb.intValue() * 1024 * 1024
                if(theDisk.capacityInKB < newDiskSizeInKB) {
                    m_aasdk.Log.Trace("createDiskEditSpec: setting disk size ${newDiskSizeInKB}KB")
                    theDisk.capacityInKB = newDiskSizeInKB
                }
                long maxIOPs = m_aasdk.Config.getMaximumAllowedIOPs()
                if (m_aasdk.Config.getIOPsSetPoint() == Constants.IOPS_SET_POINT.CLONE) {
                    maxIOPs = m_aasdk.Config.getMaximumIOPs(machineRoleType)
                }

                StorageIOAllocationInfo sioAlloc = new StorageIOAllocationInfo()
                m_aasdk.Log.Trace("createDiskEditSpec: setting disk IOP limit to ${maxIOPs}")
                sioAlloc.limit = maxIOPs
                theDisk.storageIOAllocation = sioAlloc

                deviceSpec.device = theDisk

                return deviceSpec
            }
        }
        return null
    }

    public static List<VirtualDeviceConfigSpec> replaceSCSIWithSATA(CDAVirtualMachine source_vm) {
        ArrayList<VirtualDevice> devices = getDevices(source_vm)
        List<VirtualDeviceConfigSpec> configSpecs = new ArrayList<>()
        VirtualSCSIController scsiController = null
        VirtualAHCIController sataController = null
        List<VirtualDisk> attachedDisks = new ArrayList<>()

        // Step 1: Find the existing SCSI controller and its attached disks
        for (VirtualDevice device : devices) {
            if (device instanceof VirtualSCSIController) {
                scsiController = (VirtualSCSIController) device
            } else if (device instanceof VirtualAHCIController) {
                sataController = (VirtualAHCIController) device
            }else if (device instanceof VirtualDisk && device.getControllerKey() == (scsiController != null ? scsiController.key : -1)) {
                attachedDisks.add((VirtualDisk) device)
            }
        }

        if (scsiController == null) {
            m_aasdk.Log.Warn("No VirtualSCSIController found. Cannot replace with VirtualSATAController.")
            return configSpecs // Return empty if no SCSI controller is found
        }

        // Step 2: Setup SATA controller
        if(sataController == null){
            sataController = new VirtualAHCIController()
        }
        //sataController.setKey(generateUniqueKey())
        sataController.setBusNumber(0)
        sataController.setKey(-1505)

        VirtualDeviceConfigSpec addSataSpec = new VirtualDeviceConfigSpec()
        addSataSpec.setOperation(VirtualDeviceConfigSpecOperation.add)
        addSataSpec.setDevice(sataController)
        configSpecs.add(addSataSpec)

        // Step 3: Reassign disks to the new SATA controller
        for (VirtualDisk disk : attachedDisks) {
            disk.setControllerKey(sataController.getKey())

            VirtualDeviceConfigSpec editDiskSpec = new VirtualDeviceConfigSpec()
            editDiskSpec.setOperation(VirtualDeviceConfigSpecOperation.edit)
            editDiskSpec.setDevice(disk)
            configSpecs.add(editDiskSpec)
        }

        // Step 4: Remove the SCSI controller is not supported in vcenter at this time. This can only be done after the machine has been cloned. Leaving this code here in case this changes in the future.
//        VirtualDeviceConfigSpec removeScsiSpec = new VirtualDeviceConfigSpec()
//        removeScsiSpec.setOperation(VirtualDeviceConfigSpecOperation.remove)
//        removeScsiSpec.setDevice(scsiController)
//        configSpecs.add(removeScsiSpec)

        return configSpecs
    }

    private VirtualMachineRelocateSpec getRelocationSpecFromConfig(MachineInfo machineInfo) {
        VirtualMachineRelocateSpec spec = new VirtualMachineRelocateSpec()
        String datastoreName = m_aasdk.getConfig().getDatastoreName(machineInfo.datastoreId)
        ManagedObjectReference ds = getVCenterInstance().getDatastore(datastoreName)?.getMOR()
        if(ds == null){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "Unable to find Datastore: ", datastoreName)
        }
        String clusterName = m_aasdk.getConfig().getClusterName(machineInfo.clusterId)
        ManagedObjectReference rp = getVCenterInstance().getResourcePool(clusterName)?.getMOR()
        if(rp == null){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.VSPHERE, "Unable to find Cluster: ", clusterName)
        }

        spec.setDatastore(ds)
        spec.setPool(rp)
        spec.setDiskMoveType("moveAllDiskBackingsAndDisallowSharing")
        return spec
    }

    static VirtualDeviceConfigSpec createScsiSpec(int cKey) {
        VirtualDeviceConfigSpec scsiSpec = new VirtualDeviceConfigSpec()
        scsiSpec.setOperation(VirtualDeviceConfigSpecOperation.add)
        VirtualLsiLogicController scsiCtrl = new VirtualLsiLogicController()
        scsiCtrl.setKey(cKey)
        scsiCtrl.setBusNumber(0)
        scsiCtrl.setSharedBus(VirtualSCSISharing.noSharing)
        scsiSpec.setDevice(scsiCtrl)
        return scsiSpec
    }

    protected static VirtualDevice getSerialPort(ComputeResource computeRes) throws RemoteException {
        VirtualDevice sp = null
        VirtualDevice[] defaultDevices = getDefaultDevices(computeRes)
        for (int i = 0; i < defaultDevices.length; i++) {
            if (defaultDevices[i] instanceof VirtualSIOController) {
                sp = defaultDevices[i]
                break
            }
        }
        return sp
    }

    protected static VirtualDeviceBackingOption getBackingOptionForType(ComputeResource computeRes, String type) throws RemoteException {
        EnvironmentBrowser envBrowser = computeRes.getEnvironmentBrowser()
        VirtualMachineConfigOption cfgOpt = envBrowser.queryConfigOptionEx()
        VirtualDeviceBackingOption backingOption = new VirtualDeviceBackingOption()
        VirtualHardwareOption hwOption = new VirtualHardwareOption()
        VirtualDeviceOption devOption = new VirtualDeviceOption()

        if (cfgOpt == null) {
            throw new Exception("No VirtualMachineConfigOption found in EnvironmentBrowser")
        } else {
            hwOption = cfgOpt.getHardwareOptions()
            if (hwOption == null) {
                throw new Exception("No VirtualHarwareOption found in VirtualMachineConfigOption")
            } else {
                devOption = hwOption.getVirtualDeviceOption().find{it.getType() == "VirtualSerialPort"}
                if (devOption == null) {
                    throw new Exception("No VirtualSerialPort device Option found in VirtualHardwareOption")
                } else {
                    backingOption = devOption.getBackingOption().find{it.getType().toUpperCase().contains(type)}
                }
            }
        }

        if (backingOption == null) {
            throw new Exception("No backingOption found in VirtualDeviceBackingOptions for type: ${type}")
        }
        return backingOption
    }

    static VirtualDeviceConfigSpec createSerialSpec(ComputeResource computeRes, MachineInfo vmInfo, int cKey) {
        VirtualDeviceConfigSpec serialSpec = new VirtualDeviceConfigSpec()
        serialSpec.setOperation(VirtualDeviceConfigSpecOperation.add)

        VirtualSerialPort serialPort = new VirtualSerialPort()
        serialPort.setKey(cKey)

        // check if device and it's backing option is available before adding serial port type
        VirtualDeviceBackingOption backingOption = getBackingOptionForType(computeRes, vmInfo.serialPortDevice.toString())

        if (Constants.SERIAL_PORT_TYPE.PIPE == vmInfo.getSerialPortDevice()) {
            VirtualSerialPortPipeBackingInfo spBackingInfo = new VirtualSerialPortPipeBackingInfo()
            spBackingInfo.setPipeName("Serial pipe 1")
            spBackingInfo.setEndpoint("Server")
            spBackingInfo.setNoRxLoss(true)
            serialPort.setBacking(spBackingInfo)

            Description info = new Description()
            info.setLabel("Serial pipe 1")
            info.setSummary("Serial pipe 1")
            serialPort.setDeviceInfo(info)

            VirtualDeviceConnectInfo conn = new VirtualDeviceConnectInfo()
            conn.setStartConnected(true)
            conn.setAllowGuestControl(true)
            serialPort.setConnectable(conn)

            VirtualDevice port = getSerialPort(computeRes)
            serialPort.setControllerKey(port.key)
            serialPort.setUnitNumber(port.unitNumber)
            serialPort.setSlotInfo(port.slotInfo)

            serialPort.setYieldOnPoll(true)
        } else if (Constants.SERIAL_PORT_TYPE.DEVICE == vmInfo.getSerialPortDevice()) {
            VirtualSerialPortDeviceBackingInfo spBackingInfo = new VirtualSerialPortDeviceBackingInfo()
            spBackingInfo.setDeviceName("Serial port 1")
            spBackingInfo.setUseAutoDetect(true)
            serialPort.setBacking(spBackingInfo)

            Description info = new Description()
            info.setLabel("Serial port 1")
            info.setSummary("Serial port 1")
            serialPort.setDeviceInfo(info)

            VirtualDeviceConnectInfo conn = new VirtualDeviceConnectInfo()
            // if connect at start is selected, vm may prompt with a qustion to connect to SIO which may not be available
            // if connect at start is not enabled, then vm starts without a prompt
            conn.setStartConnected(true)
            conn.setAllowGuestControl(true)
            serialPort.setConnectable(conn)

            VirtualDevice port = getSerialPort(computeRes)
            serialPort.setControllerKey(port.key)
            serialPort.setUnitNumber(port.unitNumber)
            serialPort.setSlotInfo(port.slotInfo)

            serialPort.setYieldOnPoll(true)
        } else {
            throw new Exception("Serial port device type is not supported: ${vmInfo.getSerialPortDevice()}")
        }

        serialSpec.setDevice(serialPort)
        return serialSpec
    }

    static VirtualDeviceConfigSpec createScsiSasSpec(int cKey) {
        VirtualDeviceConfigSpec scsiSpec = new VirtualDeviceConfigSpec()
        scsiSpec.setOperation(VirtualDeviceConfigSpecOperation.add)
        VirtualLsiLogicSASController scsiCtrl = new VirtualLsiLogicSASController()
        scsiCtrl.setKey(cKey)
        scsiCtrl.setBusNumber(0)
        scsiCtrl.setSharedBus(VirtualSCSISharing.noSharing)
        scsiSpec.setDevice(scsiCtrl)
        return scsiSpec
    }

    protected static VirtualDeviceConfigSpec createIsoSpec(ComputeResource computeRes, Datastore ds, String fileName) throws RemoteException {
        if(ds == null){
            throw new Exception("createIsoSpec: function parameter Datastore ds cannot be null!")
        }
        VirtualDeviceConfigSpec cdSpec = new VirtualDeviceConfigSpec()
        cdSpec.setOperation(VirtualDeviceConfigSpecOperation.add)

        VirtualCdrom cdInfo = new VirtualCdrom()
        VirtualCdromIsoBackingInfo iso = new VirtualCdromIsoBackingInfo()
        VirtualDeviceConnectInfo conn = new VirtualDeviceConnectInfo()
        iso.setDatastore(ds.getMOR())
        iso.setFileName(fileName)
        conn.setStartConnected(true)
        cdInfo.setBacking(iso)
        cdInfo.setConnectable(conn)
        VirtualDevice ideController = getIDEController(computeRes)
        cdInfo.setControllerKey(ideController.key)
        cdInfo.setUnitNumber(0)
        cdInfo.setKey(-4)
        cdSpec.setDevice(cdInfo)
        return cdSpec
    }

    protected static VirtualDevice getIDEController(ComputeResource computeRes) throws RemoteException {
        VirtualDevice ideCtlr = null
        VirtualDevice[] defaultDevices = getDefaultDevices(computeRes)
        for (int i = 0; i < defaultDevices.length; i++) {
            if (defaultDevices[i] instanceof VirtualIDEController) {
                ideCtlr = defaultDevices[i]
                break
            }
        }
        return ideCtlr
    }

    protected static VirtualDevice[] getDefaultDevices(ComputeResource computeRes) throws RemoteException {
        EnvironmentBrowser envBrowser = computeRes.getEnvironmentBrowser()
        VirtualMachineConfigOption cfgOpt = envBrowser.queryConfigOptionEx()
        VirtualDevice[] defaultDevs

        if (cfgOpt == null) {
            throw new Exception("No VirtualMachineConfigOption found in EnvironmentBrowser")
        } else {
            defaultDevs = cfgOpt.getDefaultDevice()
            if (defaultDevs == null) {
                throw new Exception("No defaultDevs found in VirtualMachineConfigOption")
            }
        }
        return defaultDevs
    }

    static VirtualDeviceConfigSpec createDiskSpec(String dsName, int cKey, long diskSizeKB, String diskMode, int key = 0, int unitNumber = 0, Constants.ROLE_TYPE theRoleType = Constants.ROLE_TYPE.CLIENT) {
        VirtualDeviceConfigSpec diskSpec = new VirtualDeviceConfigSpec()
        diskSpec.setOperation(VirtualDeviceConfigSpecOperation.add)
        diskSpec.setFileOperation(VirtualDeviceConfigSpecFileOperation.create)

        VirtualDisk vd = new VirtualDisk()
        vd.setCapacityInKB(diskSizeKB)
        //ATD provisioning requires more IOPs so we will not limit IOPs at this point
        if(theRoleType != Constants.ROLE_TYPE.ATDSERVER && theRoleType != Constants.ROLE_TYPE.ATD && theRoleType != Constants.ROLE_TYPE.ATDINSTALL) {
            long maxIOPs = m_aasdk.Config.getMaximumAllowedIOPs()
            if (m_aasdk.Config.getIOPsSetPoint() == Constants.IOPS_SET_POINT.CLONE) {
                maxIOPs = m_aasdk.Config.getMaximumIOPs(theRoleType)
            }

            StorageIOAllocationInfo sioAlloc = new StorageIOAllocationInfo()
            m_aasdk.Log.Trace("createDiskSpec: setting disk IOP limit to ${maxIOPs}")
            sioAlloc.limit = maxIOPs
            vd.storageIOAllocation = sioAlloc
        }

        diskSpec.setDevice(vd)
        vd.setKey(key)
        vd.setUnitNumber(unitNumber)
        vd.setControllerKey(cKey)

        VirtualDiskFlatVer2BackingInfo diskfileBacking = new VirtualDiskFlatVer2BackingInfo()
        String fileName = "["+ dsName +"]"
        diskfileBacking.setFileName(fileName)
        diskfileBacking.setDiskMode(diskMode)
        diskfileBacking.setThinProvisioned(true)
        vd.setBacking(diskfileBacking)

        return diskSpec
    }

    VirtualDeviceConfigSpec createNicSpec(String netName, String nicName, int id, boolean createVmxNetThree = false) throws Exception {
        VirtualDeviceConfigSpec nicSpec = new VirtualDeviceConfigSpec()
        nicSpec.setOperation(VirtualDeviceConfigSpecOperation.add)

        VirtualEthernetCard nic
        if(createVmxNetThree) {
            nic = new VirtualVmxnet3()
        } else {
            nic = new VirtualE1000()
        }
        VirtualDeviceBackingInfo nicBacking = getVCenterInstance().getNetworkBackingInfo(netName)

        Description info = new Description()
        info.setLabel(nicName)
        info.setSummary(netName)
        nic.setDeviceInfo(info)

        // type: "generated", "manual", "assigned" by VC
        nic.setAddressType("generated")
        nic.setBacking(nicBacking)
        nic.setKey(id) //key needs to be unique

        nicSpec.setDevice(nic)
        return nicSpec
    }

    protected static boolean guestToolsAreRunning(CDAVirtualMachine theVM) {
        String toolsRunningStatus = getGuestInfo(theVM).getToolsRunningStatus()
        boolean toRet = "guestToolsRunning" == toolsRunningStatus
        m_aasdk.Log.Trace("toolsAreRunning() = ${toolsRunningStatus} = ${toRet}")
        return toRet
    }

    static boolean canCustomizeOS(MachineInfo machineInfo){
        // OS customization is not supported for the following operating systems
        if(Constants.OSTYPE.MAC == machineInfo.os_type || machineInfo.os_version.id.contains("MLOS") || machineInfo.os_version.id.contains("FED") || machineInfo.os_version.id.contains("AMZ") || machineInfo.os_version.id.contains("OPSUSE") || machineInfo.os_version.id.contains("MINT21X") || machineInfo.os_version.id.contains("BSD") ||
                m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE ||
                machineInfo.os_type == Constants.OSTYPE.LINUX ||
                machineInfo.os_type == Constants.OSTYPE.WINDOWS ||
                (machineInfo.os_type == Constants.OSTYPE.WINDOWS && m_aasdk.getConfig().getClusterName(machineInfo.clusterId).toUpperCase().contains("ARM")) //incase we ever device to customize all windows machines in the future, this is a reminder not to customize Windows Arm
        ) {
            return false
        }
        return true
    }

    private GuestProcessManager getGuestProcessManager(CDAVirtualMachine theVM, int attempts = 3, int sleepTimeMS = Constants.secondsToMilliseonds(10)) {
        GuestProcessManager guestProcMan = null

        GuestOperationsManager guestOpsMan
        while(null == guestOpsMan && attempts <= 3) {
            try {
                guestOpsMan = getServiceInstance().getGuestOperationsManager()
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Exception in getGuestProcessManager: ${ex.getMessage()}")
                m_aasdk.Log.Warn("Sleep ${Constants.secondsToMilliseonds(sleepTimeMS)} seconds and try again (${attempts})")
                Thread.sleep(sleepTimeMS)
                attempts += 1
            }
        }

        if(null != guestOpsMan) {
            attempts = 1
            guestProcMan = guestOpsMan.getProcessManager(theVM)
            while(null == guestProcMan && attempts <= 3) {
                m_aasdk.Log.Warn("Guest Process Manager was null as ${attempts} attempts. Sleep ${Constants.millisecondsToSeconds(sleepTimeMS)} seconds and try again.")
                Thread.sleep(sleepTimeMS)
                attempts += 1
            }
            if(null == guestProcMan) {
                m_aasdk.Log.Warn("Guest Process Manager was still null...")
            }
        } else {
            m_aasdk.Log.Warn("Guest Operations Manager was still null...")
        }
        return guestProcMan
    }

    // See https://pubs.vmware.com/vsphere-55/index.jsp?topic=%2Fcom.vmware.wssdk.apiref.doc%2Fvim.vm.guest.ProcessManager.html for details on the vSphere API we depend on here
    // sleepMilliseconds controls how long to sleep in between each retry
    protected long startProgramInGuest(CDAVirtualMachine vm, Map mapProgramSpec, int retryAmount = 5, int sleepMilliseconds = 5000) {
        long pid = -1
        if (null == vm) {
            m_aasdk.Log.Error("Could not setup VM \"${vm.name}\" at this moment for guest operations")
            return pid
        }

        int retries = 0

        while (-1L == pid  && retries < retryAmount) {
            try {
                // Check if guest is ready for any operation
                if(!getGuestInfo(vm).getGuestOperationsReady()) {
                    m_aasdk.Log.Error("startProgramInGuest() VM \"${vm.name}\" is not available")
                }

                GuestProgramSpec spec = getGuestProgramSpec(mapProgramSpec)
                NamePasswordAuthentication namePassAuth = setNamePasswordAuthentication(mapProgramSpec.get("username").toString(), mapProgramSpec.get("password").toString())

                GuestProcessManager procMan = getGuestProcessManager(vm)
                //m_aasdk.Log.Trace("startProgramInGuest.GuestOpsReady        = ${getGuestInfo(vm).getGuestOperationsReady()}")
                //m_aasdk.Log.Trace("startProgramInGuest.guestToolsAreRunning = ${guestToolsAreRunning(vm)}")
                try {
                    if(null != procMan) {
                        m_aasdk.Log.Trace("startProgramInGuest() Executing ${mapProgramSpec.get("programPath")} ${mapProgramSpec.get("arguments")} on VM ${vm.name}")
                        pid = procMan.startProgramInGuest(namePassAuth, spec)
                    } else {
                        m_aasdk.Log.Warn("Guest Process Manager was null. Unable to call startProgramInGuest()")
                    }
                } catch(e) {
                    m_aasdk.Log.Error("startProgramInGuest() Running ${mapProgramSpec.get("programPath")} on VM \"${vm.name}\" got " + e.getMessage())
                }
            } catch(RemoteException ex) {
                m_aasdk.Log.Warn("RemoteException in startProgramInGuest(): ${ex}")
                m_aasdk.Log.Warn("Retry: ${retries}")
            }
            catch(ConnectException ex) {
                m_aasdk.Log.Warn("ConnectException in startProgramInGuest(): ${ex}")
                m_aasdk.Log.Warn("Retry: ${retries}")
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Exception in startProgramInGuest(): ${ex}")
                m_aasdk.Log.Warn("Retry: ${retries}")
            }
            finally {
                retries++
                if(-1L == pid) {
                    Thread.sleep(sleepMilliseconds)
                }
            }
        }

        return pid
    }

    // If the process is still running or can't be found, this will return -1
    protected int getExitCode(CDAVirtualMachine vm, long process, String userName, String password) {
        int toRet = -1
        GuestProcessInfo info = getGuestProcessInfo(vm, process, userName, password)
        if(null != info) {
            if(null == info.exitCode) {
                m_aasdk.Log.Trace("getExitCode(): Process with PID:${process} is still running.")
            } else {
                toRet = info.exitCode
            }
        } else {
            m_aasdk.Log.Warn("getExitCode(): Unable to find PID in the process list.")
        }
        return toRet
    }

    // If the process is still running, this will return -1
    // If the process cannot be found, this will return -2
    protected int getExitCodeEx(CDAVirtualMachine vm, long process, String userName, String password) {
        GuestProcessInfo info = getGuestProcessInfo(vm, process, userName, password)
        if(null != info) {
            if(null == info.exitCode) {
                m_aasdk.Log.Trace("getExitCode(): Process with PID:${process} is still running.")
                return -1
            } else {
                return info.exitCode
            }
        } else {
            m_aasdk.Log.Warn("getExitCode(): Unable to find PID in the process list.")
            return -2
        }
    }

    private GuestProcessInfo[] getProcessList(CDAVirtualMachine theVM, NamePasswordAuthentication npa, long pid = -1) {
        long[] pidsToQuery = 0L < pid ? [pid] : null
        int MAX_ATTEMPTS = 10
        boolean isDirtyLabPod = Config.isRunningInDirtyLab()
        int sleepTimeInSeconds = 10
        if(isDirtyLabPod) {
            MAX_ATTEMPTS = 100
            sleepTimeInSeconds = 1
        }

        GuestProcessInfo[] procInfos = new ArrayList<GuestProcessInfo>()

        if(!guestToolsAreRunning(theVM)) {
            m_aasdk.Log.Error("VM Tools on VM \"${theVM.getName()}\" are not running...")
            return procInfos
        }

        //m_aasdk.Log.Trace("getProcessList.GuestOpsReady        = ${getGuestInfo(theVM).getGuestOperationsReady()}")
        //m_aasdk.Log.Trace("getProcessList.guestToolsAreRunning = ${guestToolsAreRunning(theVM)}")

        m_aasdk.Log.Trace("getProcessList(${theVM.getName()}) will try ${MAX_ATTEMPTS} times")
        GuestProcessManager procMan = getGuestProcessManager(theVM)
        if(null != procMan) {
            int attempts = 1
            while(procInfos.size() == 0 && attempts <= MAX_ATTEMPTS) {
                try {
                    m_aasdk.Log.Debug("Attempting to list processes for VM ${theVM.getName()}")
                    procInfos = procMan.listProcessesInGuest(npa, pidsToQuery)
                    for(int x = 0; x < procInfos.size(); x++)  {
                        m_aasdk.Log.Trace("procInfos[${x}]: ${toStringMe(procInfos[x])}")
                    }
                } catch(Exception ex) {
                    m_aasdk.Log.Warn("Exception in getProcessList: ${ex.getMessage()}")
                    m_aasdk.Log.Warn("Sleep ${sleepTimeInSeconds} seconds and try again (${attempts})")
                    Thread.sleep(Constants.secondsToMilliseonds(sleepTimeInSeconds))
                } finally {
                    attempts++
                    // This will ensure that we always return something non-null
                    if(null == procInfos) {
                        m_aasdk.Log.Warn("process list procInfos was null, so resetting list and sleeping 10 seconds")
                        procInfos = new ArrayList<GuestProcessInfo>()
                        Thread.sleep(Constants.secondsToMilliseonds(sleepTimeInSeconds))
                    }
                }
            }
        } else {
            m_aasdk.Log.Warn("Could not retrieve GuestProcessManager")
        }
        return procInfos
    }

    protected GuestProcessInfo getGuestProcessInfo(CDAVirtualMachine vm, long process, String userName, String password) {
        if (vm == null) {
            m_aasdk.Log.Error("getGuestProcessInfo(): VM object is null")
            return null
        }

        if (!isSingleVmPoweredOn(vm)) {
            m_aasdk.Log.Error("VM \"${vm.name}\" is not powered on...")
            return null
        }

        GuestProcessInfo info

        NamePasswordAuthentication namePassAuth = setNamePasswordAuthentication(userName, password)
        GuestProcessInfo[] procInfos = getProcessList(vm, namePassAuth, process)
        if(procInfos.size() == 1) {
            info = procInfos[0]
            if(null == info) {
                m_aasdk.Log.Error("getGuestProcessInfo(): Unable to find PID in the process list.")
            }
            return info
        }

        m_aasdk.Log.Warn("Could not retrieve GuestProcessInfo for pid ${process}")
        return null
    }

    protected static NamePasswordAuthentication setNamePasswordAuthentication(String username, String password) {
        NamePasswordAuthentication namePassAuth = new NamePasswordAuthentication()
        namePassAuth.username = username
        namePassAuth.password = password
        namePassAuth.setInteractiveSession(false)
        return namePassAuth
    }

    private static GuestProgramSpec getGuestProgramSpec(Map mapProgramSpec) {
        GuestProgramSpec spec = new GuestProgramSpec()
        //GuestWindowsProgramSpec spec = new GuestWindowsProgramSpec()
        //spec.startMinimized = false
        mapProgramSpec.each {
            if (spec.hasProperty(it.key.toString())) {
                spec."${it.key}" = it.value
            }
        }

        return spec
    }

    static String getSingleVmIpv4Address(CDAVirtualMachine theVM, long timeout) {
        long startTime = System.currentTimeMillis()
        String ipToReturn = null
        int waitSeconds = 2
        int maxTries
        if (timeout <= waitSeconds) {
            maxTries = 1
        } else {
            maxTries = (int)Math.round(timeout / waitSeconds)
        }

        ArrayList<String> allIpsFromVm = getAllVmIpAddresses(theVM)

        int attempts = 1
        while(!m_aasdk.Config.isValidIpv4Address(ipToReturn) && attempts <= maxTries) {
            ipToReturn = allIpsFromVm.find { singleIp ->
                m_aasdk.Log.Trace("singleIp = ${singleIp}")
                if(m_aasdk.Config.isValidIpv4Address(singleIp))
                    return true
            }

            // Break out of the while if/when our ipToReturn is valid
            if(m_aasdk.Config.isValidIpv4Address(ipToReturn)) {
                m_aasdk.Log.Trace("ipToReturn = ${ipToReturn}")
                break
            }

            // Otherwise, sleep and get a new list of
            Thread.sleep(Constants.secondsToMilliseonds(waitSeconds))
            allIpsFromVm = getAllVmIpAddresses(theVM)
            attempts++
        }

        // Ensure we always return a valid IP, or null (IE: not an IPv6 or empty string
        if(!m_aasdk.Config.isValidIpv4Address(ipToReturn)) {
            m_aasdk.Log.Trace("Timeout exceeded. IP ${ipToReturn} was not valid. Returning null")
            ipToReturn = null
        }

        long elapsedTime = System.currentTimeMillis() - startTime
        m_aasdk.Log.Trace("Elapsed Time (IP): " + (elapsedTime / 1000) + " secs ${ipToReturn}")
        return ipToReturn
    }

    static String getSingleVmIpv6Address(CDAVirtualMachine theVM, long timeout) {
        long startTime = System.currentTimeMillis()
        String ipToReturn = null
        int waitSeconds = 2
        int maxTries
        if (timeout <= waitSeconds) {
            maxTries = 1
        } else {
            maxTries = (int)Math.round(timeout / waitSeconds)
        }

        ArrayList<String> allIpsFromVm = getAllVmIpAddresses(theVM)

        int attempts = 1
        while(!m_aasdk.Config.isValidIpv6Address(ipToReturn) && attempts <= maxTries) {
            ipToReturn = allIpsFromVm.find { singleIp ->
                m_aasdk.Log.Trace("singleIp = ${singleIp}")
                if(m_aasdk.Config.isValidIpv6Address(singleIp))
                    return true
            }

            // Break out of the while if/when our ipToReturn is valid
            if(m_aasdk.Config.isValidIpv6Address(ipToReturn)) {
                m_aasdk.Log.Trace("ipToReturn = ${ipToReturn}")
                break
            }

            // Otherwise, sleep and get a new list of
            Thread.sleep(Constants.secondsToMilliseonds(waitSeconds))
            allIpsFromVm = getAllVmIpAddresses(theVM)
            attempts++
        }

        // Ensure we always return a valid IP, or null (IE: not an IPv6 or empty string
        if(!m_aasdk.Config.isValidIpv6Address(ipToReturn)) {
            m_aasdk.Log.Trace("Timeout exceeded. IP ${ipToReturn} was not valid. Returning null")
            ipToReturn = null
        }

        long elapsedTime = System.currentTimeMillis() - startTime
        m_aasdk.Log.Trace("Elapsed Time (IP): " + (elapsedTime / 1000) + " secs ${ipToReturn}")
        return ipToReturn
    }

    static ArrayList<String> getAllVmIpAddresses(CDAVirtualMachine theVM) {
        ArrayList<String> ipAddresses = new ArrayList<String>()

        GuestInfo gi = getGuestInfo(theVM)
        if(isSingleVmPoweredOn(theVM)) {
            if(gi.getIpStack() != null) {
                def nicInfo = gi.getNet()
                if(nicInfo != null) {
                    nicInfo.each {nic ->
                        ipAddresses.addAll(nic.ipAddress.findAll {it != null})
                    }
                }
            } else if(gi.getNet() != null) {
                def nicInfo = gi.getNet()
                if(nicInfo != null) {
                    nicInfo.each {nic ->
                        ipAddresses.addAll(nic.ipAddress.findAll {it != null})
                    }
                }
            } else {
                if(gi.getIpAddress() != null ) {
                    def nicInfo = gi.getIpAddress()
                    if(nicInfo != null) {
                        ipAddresses.add(nicInfo)
                    }
                }
            }
        }

        return ipAddresses
    }

    static ArrayList<NetworkAdapter> getAllNetworkAdapters(CDAVirtualMachine theVM) {
        ArrayList<NetworkAdapter> nics = new ArrayList<NetworkAdapter>()
        GuestInfo gi = getGuestInfo(theVM)
        if(isSingleVmPoweredOn(theVM)) {
            GuestNicInfo[] nicInfo = gi.getNet()
            int retries = 0
            while(null == nicInfo && retries < 10) {
                gi = getGuestInfo(theVM)
                nicInfo = gi.getNet()
                if(nicInfo == null) {
                    m_aasdk.Log.Info("VSphereBase::getAllNetworkAdapters(): No network adapters found, sleeping 10 seconds to give time for machine to boot up...")
                    Thread.sleep(Constants.secondsToMilliseonds(10))
                }
                retries++
            }
            if(nicInfo != null) {
                nicInfo.each {nic ->
                    if(nic.network != null) {
                        nics.add(new NetworkAdapter(nic))
                    }
                }
            } else {
                m_aasdk.Log.Warn("VSphereBase::getAllNetworkAdapters(): No network adapters found after waiting for 1 and a half minutes. Machine might be in an unreachable state.")
            }
        }

        return nics
    }

    protected boolean downloadFileFromGuest(CDAVirtualMachine theVM, NamePasswordAuthentication vmAuth, String guestPath, String localPath) {
        GuestOperationsManager guestOpManger = getServiceInstance().getGuestOperationsManager()
        GuestFileManager fileManagerRef = guestOpManger.getFileManager(theVM)

        //ManagedObjectReference fileManagerRef = (ManagedObjectReference) getHostEntityProps(guestOpManger, new String[] { "fileManager" }).get("fileManager")

        FileTransferInformation fti = fileManagerRef.initiateFileTransferFromGuest(vmAuth, guestPath)
        //long fileSize = fti.getSize()
        String urlToDownload = fti.getUrl()

        def nullTrustManager = [
                checkClientTrusted: { chain, authType ->  },
                checkServerTrusted: { chain, authType ->  },
                getAcceptedIssuers: { null }
        ]

        def nullHostnameVerifier = [
                verify: { hostname, session -> true }
        ]

        if(new File(localPath).exists()) {
            new File(localPath).delete()
        }
        // create the destination directory
        new File(localPath).getParentFile().mkdirs()

        HttpsURLConnection uc
        // download the file
        FileOutputStream outputStream
        try {
            SSLContext sc = SSLContext.getInstance("SSL")
            sc.init(null, [nullTrustManager as X509TrustManager] as TrustManager[], null)
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory())
            HttpsURLConnection.setDefaultHostnameVerifier(nullHostnameVerifier as HostnameVerifier)

            URL url = new URL(urlToDownload)
            m_aasdk.Log.Trace(url)
            uc = (HttpsURLConnection) url.openConnection()

            InputStream inputStream = uc.getInputStream()
            outputStream = new FileOutputStream(localPath)
            outputStream << inputStream
        } catch(Exception ex) {
            m_aasdk.Log.Error("Failed to download file: ${ex.message}")
            return false
        } finally {
            if(outputStream != null) {
                outputStream.close()
            }
            if(uc != null) {
                uc.disconnect()
            }
        }
        return true
    }

    protected boolean uploadLocalFilesToSingleVM(CDAVirtualMachine theVM, String localPath, String guestPath, String adminUser = null, String adminPass = null) throws Exception {
        GuestOperationsManager guestOpManger = getServiceInstance().getGuestOperationsManager()
        GuestFileManager fileManagerRef = guestOpManger.getFileManager(theVM)
        if(null == fileManagerRef) {
            m_aasdk.Log.Debug("Unable to getFileManager(). Cannot upload file.")
            return false
        }

        //ManagedObjectReference fileManagerRef = (ManagedObjectReference) getHostEntityProps(guestOpManger, new String[] { "fileManager" }).get("fileManager")
        NamePasswordAuthentication auth = new NamePasswordAuthentication()
        //auth.setUsername("Administrator")
        if (m_aasdk.Config.isStageOrProdUpgrade() && m_machineInfo.role != Constants.ROLE_TYPE.CONTROLLER) {
            Credential creds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.EPORTALNTLM)
            auth.setUsername("${creds.domain}\\${creds.username}")
            auth.setPassword(creds.password)
            auth.setInteractiveSession(false)
        } else {
            if(StringUtils.isEmpty(adminUser)) {
                adminUser = Constants.OSLANGUAGE_KEYWORDS.getValueFromOSLanguageKeyWords(this.m_machineInfo.osLanguage, "ADMINISTRATOR")
            }
            if(StringUtils.isEmpty(adminPass)) {
                adminPass = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS).rootPassword
            }
            auth.setUsername(adminUser)
            auth.setPassword(adminPass)
            auth.setInteractiveSession(false)
        }

        String guestType = "windows"    //(windows or posix)
        GuestFileAttributes guestFileAttributes
        if (guestType.equalsIgnoreCase("windows")) {
            guestFileAttributes = new GuestWindowsFileAttributes()
        } else {
            guestFileAttributes = new GuestPosixFileAttributes()
        }

        String localFilePath = new File(localPath).getCanonicalPath()
        String guestFilePath = new File(guestPath).getCanonicalPath()
        m_aasdk.Log.Trace("Executing UploadGuestFile guest operation: ${localFilePath} to ${guestFilePath} on ${theVM.getName()}")
        File file = new File(localFilePath)
        if (!file.exists()) {
            m_aasdk.Log.Error("Local file not found: ${localFilePath}")
            return false
        }
        if (file.isDirectory()) {
            m_aasdk.Log.Error("Local path is a directory: ${localFilePath}")
            return false
        }
        long fileSize = file.length()
        m_aasdk.Log.Trace("File size of ${localFilePath} is ${fileSize} bytes")

        String fileUploadUrl
        try {
            fileUploadUrl = fileManagerRef.initiateFileTransferToGuest(auth, guestFilePath, guestFileAttributes, fileSize, true)
        } catch (Exception ex) {
            m_aasdk.Log.Error("Exception caught calling initiateFileTransferToGuest()", ex)
            return false
        }

        URL tempUrlObject = new URL(fileUploadUrl)
        fileUploadUrl = fileUploadUrl.replaceAll("\\*", tempUrlObject.getHost())
        m_aasdk.Log.Trace("Upload to: ${fileUploadUrl}")
        boolean uploadStatus = uploadData(fileUploadUrl, localFilePath, fileSize)
        if(uploadStatus) {
            m_aasdk.Log.Debug("Successfully uploaded file: ${localPath} to ${guestPath}")
        } else {
            m_aasdk.Log.Warn("Unable to upload file: ${localPath} to ${guestPath}")
        }

        return uploadStatus
    }

    private static boolean uploadData(String urlString, String fileName, long fileSize) throws Exception {
        boolean toReturn = true

        def nullTrustManager = [
                checkClientTrusted: { chain, authType ->  },
                checkServerTrusted: { chain, authType ->  },
                getAcceptedIssuers: { null }
        ]

        def nullHostnameVerifier = [
                verify: { hostname, session -> true }
        ]

        SSLContext sc = SSLContext.getInstance("SSL")
        sc.init(null, [nullTrustManager as X509TrustManager] as TrustManager[], null)
        HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory())
        HttpsURLConnection.setDefaultHostnameVerifier(nullHostnameVerifier as HostnameVerifier)

        URL urlSt = new URL(urlString)
        int returnErrorCode = HttpsURLConnection.HTTP_UNAVAILABLE
        try {
            HttpURLConnection conn = (HttpURLConnection) urlSt.openConnection()
            conn.setConnectTimeout(m_uploadConnectTimeout)
            conn.setDoInput(true)
            conn.setDoOutput(true)
            conn.setRequestProperty("Content-Type", "application/octet-stream")
            conn.setRequestMethod("PUT")
            conn.setRequestProperty("Content-Length", Long.toString(fileSize))
            OutputStream out = conn.getOutputStream()
            InputStream ipt = new FileInputStream(fileName)
            byte[] buf = new byte[102400]
            int len
            while((len = ipt.read(buf)) > 0) {
                out.write(buf, 0, len)
            }
            ipt.close()
            out.close()
            returnErrorCode = conn.getResponseCode()
            m_aasdk.Log.Trace("returnErrorCode = ${returnErrorCode}")
            conn.disconnect()
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("ConnectTimeoutException VSphereBase.uploadData()")
            m_aasdk.Log.Debug(ex)
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Exception in uploadData: ${ex}")
            toReturn = false
        } finally {
            if (HttpsURLConnection.HTTP_OK == returnErrorCode) {
                m_aasdk.Log.Debug("uploadData appeared to succeed")
                toReturn &= true
            } else {
                m_aasdk.Log.Warn("uploadData appeared to fail: ${returnErrorCode}")
                toReturn &= false
            }
        }

        return toReturn
    }

    protected static GuestInfo getGuestInfo(CDAVirtualMachine theVM) {
        GuestInfo guestInfo = null
        if(theVM instanceof CDAVirtualMachine) {
            int attempts = 1
            try {
                guestInfo = theVM.getGuest()
            } catch (Exception ignore) {

            }
            while(guestInfo == null && attempts <= 3) {
                m_aasdk.Log.Info("GuestInfo is null. Sleep 5 seconds and try again for the ${attempts} time.")
                Thread.sleep(Constants.secondsToMilliseonds(5))
                attempts++
                try {
                    guestInfo = theVM.getGuest()
                } catch (Exception ex) {
                    m_aasdk.Log.Warn("Exception inside getGuestInfo(): ${ex}")
                }
            }
        } else {
            m_aasdk.Log.Warn("getGuestInfo(): VM object is null")
        }

        if(null == guestInfo) {
            m_aasdk.Log.Warn("GuestInfo was still null.")
        }

        return guestInfo
    }

    protected static String toStringMe(Object obj) {
        String toRet = ""
        final Field[] customFieldDefns = obj.class.getDeclaredFields()

        // Find all the public fields...
        final Field[] values = customFieldDefns.findAll {
            Modifier.isPublic(it.modifiers)
        }
        // Then append them all to our String...
        values.collect {Field f ->
            // This returns the value of the field from the object
            toRet += "${f.name}=${f.get(obj).toString()} "
        }
        return toRet
    }

    protected static ArrayList<String> getBaseImageFolderPaths(MachineInfo theMachineInfo) {
        String srcDatastore = m_aasdk.Config.getDatastoreName(theMachineInfo.datastoreId)
        ArrayList<String> foldersToSearch = new ArrayList<String>()
        if(!StringUtils.isEmpty(m_aasdk.Config.sourceVmFolder)) {
            foldersToSearch.add(m_aasdk.Config.sourceVmFolder)
        } else if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            // TODO: Orbit: Get the real value from the JSON?
            if(!StringUtils.isEmpty(m_aasdk.Config.getBaseImageFolderOverride())) {
                foldersToSearch.add(m_aasdk.Config.getBaseImageFolderOverride())
            }
            foldersToSearch.add("Reference-cda-gold/${srcDatastore}")
            foldersToSearch.add("Reference-cda-gold")
            String folderOverride = m_aasdk.Config.getUserParamItem(Constants.USERPARAM_KEYS.SourceFolderOverride)
            if(!StringUtils.isEmpty(folderOverride)) {
                foldersToSearch.clear()
                foldersToSearch.add(folderOverride)
            }
        } else {
            String srcLang = theMachineInfo.osLanguage.lang.toString()
            if(!StringUtils.isEmpty(m_aasdk.Config.getBaseImageFolderOverride())) {
                foldersToSearch.add("${m_aasdk.Config.getBaseImageFolderOverride()}/${srcDatastore}/${srcDatastore}_${srcLang}")
            }
            foldersToSearch.add("zCDAImages/${srcDatastore}/${srcDatastore}_${srcLang}")
        }
        return foldersToSearch
    }

    protected static String getBaseImageName(MachineInfo machInfo) {
        String masterVm = machInfo.masterVM
        if(StringUtils.isEmpty(machInfo.masterVM) || machInfo.masterVM.toLowerCase() == "iso") {
            m_aasdk.Log.Debug("masterVM is empty or says 'iso' so we have nothing to clone from")
            return null
        }

        String sourceVmName = machInfo.masterVM
        if(m_aasdk.Config.getPodType() != Constants.POD_TYPE.ORBIT_NODE) {
            if(masterVm.startsWith(m_aasdk.Config.getMasterTemplatePrefix()) && masterVm.endsWith(machInfo.osLanguage.lang.toString())) {
                sourceVmName = machInfo.masterVM
            } else {
                if(Constants.OSTYPE.WINDOWS == machInfo.os_type) {
                    sourceVmName = "${m_aasdk.Config.getMasterTemplatePrefix()}-${masterVm}-${machInfo.osEdition.shortName.toString()}-${machInfo.osLanguage.lang.toString()}"
                } else {
                    sourceVmName = "${m_aasdk.Config.getMasterTemplatePrefix()}-${masterVm}-${machInfo.osLanguage.lang.toString()}"
                }
            }
        }
        return sourceVmName
    }

    protected CDAVirtualMachine getCloneSourceVmObjectSchemaV3() {
        CDAVirtualMachine vmToReturn = null

        String sourceVmName = getBaseImageName(this.m_machineInfo)
        if(StringUtils.isEmpty(sourceVmName)) {
            m_aasdk.Log.Debug("getCloneSourceVmObjectSchemaV3(): BaseImageName returned null. We have nothing to clone from in this case.")
            return null
        }

        ArrayList<String> allFoldersToSearch = getBaseImageFolderPaths(this.m_machineInfo)

        for(String folderToSearch : allFoldersToSearch) {
            Folder srcFolder = getVCenterInstance().getFolderFromStringCheckingCache(folderToSearch)
            if(null == srcFolder) {
                m_aasdk.Log.Warn("getCloneSourceVmObjectSchemaV3(): folder not found ${folderToSearch}")
            } else {
                m_aasdk.Log.Debug("getCloneSourceVmObjectSchemaV3(): calling findVmFromFolder(${srcFolder.getName()}, ${sourceVmName})")
                vmToReturn = getVCenterInstance().findVmFromFolder(srcFolder, sourceVmName)
                if(null != vmToReturn) {
                    m_aasdk.Log.Info("getCloneSourceVmObjectSchemaV3(): Found VM ${sourceVmName} in ${folderToSearch}")
                    break
                }
            }
        }

        return vmToReturn
    }

    protected static ArrayList<VirtualDevice> getDevices(CDAVirtualMachine theVm) {
        ArrayList<VirtualDevice> devices = new ArrayList<>()
        int retries = 5
        if(theVm == null){
            return devices
        }
        try {
            while(retries > 0) {
                VirtualMachineConfigInfo vmci = theVm.getConfig()
                if(vmci != null) {
                    devices = vmci.getHardware().getDevice()
                    if(devices != null) {
                        break
                    } else {
                        m_aasdk.Log.Trace("Could not get device. Sleep 5 seconds, let's retry ${retries} more times.")
                        Thread.sleep(Constants.secondsToMilliseonds(5))
                    }
                } else {
                    m_aasdk.Log.Trace("Could not get VM ConfigInfo. Sleep 5 seconds, let's retry ${retries} more times.")
                    Thread.sleep(Constants.secondsToMilliseonds(5))
                }
                retries--
            }

        } catch (Exception ex) {
            m_aasdk.Log.Error("getDevices() threw Exception: ${ex.message}")
        }
        return devices
    }

    static String getManagedObjectReferenceFromFolder(Folder theFold) {
        if(null != theFold) {
            return theFold.getMOR().val.toString()
        }
        return null
    }

    protected static ArrayList<CDAVirtualMachine> findAllVms(Folder rootFolderFold) {
        ArrayList<CDAVirtualMachine> ret = new ArrayList<CDAVirtualMachine>()
        if(rootFolderFold != null) {
            ArrayList<VirtualMachine> tmp = (VirtualMachine[]) new InventoryNavigator(rootFolderFold).searchManagedEntities("VirtualMachine")
            tmp.each {
                if(null != it) {
                    ret.add(new CDAVirtualMachine(it.getServerConnection(), it.getMOR()))
                }
            }
        }
        return ret
    }

    /*
     * The migrateMachine function can be used for a variety of tasks.
     * Not every one of the function parameters needs to be specified, it is fine for destClusterName, destDatastoreName, and destVlanName to be null.
     * This function can be used to swap vm hosts, VLANs, or whole data center migrations.
     * Note: When using this function to swap VLANs, you must specify the destination host too. Migrating a VM to a different network is not supprted without setting the host.
     */
    public boolean migrateMachine(VCenterBase destVC, String destDatacenterName, String destClusterName, String destDatastoreName, String destVlanName) {
        CDAVirtualMachine srcVM = getVmObject()
        if(srcVM != null) {
            powerOffSingleVmEx(srcVM)

            VirtualMachineRelocateSpec relocateSpec = new VirtualMachineRelocateSpec()
            relocateSpec.setService(destVC.GetServiceLocator())

            Folder rootFolder = destVC.getSiRootFolder()
            Folder destFolder = destVC.createFolderStructure(fullTargetFolderPath)
            if(null == destFolder) {
                m_aasdk.Log.Error("Failed to create or find VSphere folder: ${fullTargetFolderPath}")
                return false
            } else {
                m_aasdk.Log.Trace("Successfully found folder: ${fullTargetFolderPath}")
            }
            relocateSpec.setFolder(destFolder.getMOR())

            if(destDatacenterName == null) {
                throw new RuntimeException("migrateMachine(): destination datacenter was not specified!")
            }
            Datacenter destDatacenter = (Datacenter) new InventoryNavigator(rootFolder).searchManagedEntity("Datacenter", destDatacenterName)

            if(destClusterName != null) {
                ClusterComputeResource cluster = (ClusterComputeResource) new InventoryNavigator(destDatacenter).searchManagedEntity("ClusterComputeResource", destClusterName)
                if(cluster == null) {
                    throw new RuntimeException("migrateMachine(): Cluster not found with the name: ${destClusterName}")
                }
                ResourcePool resourcePool = cluster.getResourcePool()
                if(resourcePool == null) {
                    throw new RuntimeException("ResourcePool not found for the cluster!")
                }
                relocateSpec.setHost(null)
                relocateSpec.setPool(resourcePool.getMOR())
            }

            if(destDatastoreName != null) {
                Datastore destDatastore = (Datastore) new InventoryNavigator(destDatacenter).searchManagedEntity("Datastore", destDatastoreName)
                if(destDatastore == null) {
                    throw new RuntimeException("migrateMachine(): Datastore not found with name: ${destDatastoreName}")
                }
                relocateSpec.setDatastore(destDatastore.getMOR())
            }

            if(destVlanName != null) {
                Network destNetwork = destVC.getNetwork(destVlanName)
                if (destNetwork == null) {
                    throw new RuntimeException("migrateMachine(): Network not found with name: " + destVlanName)
                }

                // Update network adapter settings for the new VLAN
                List<VirtualDeviceConfigSpec> deviceChangeList = new ArrayList<>()
                VirtualDevice[] devices = srcVM.getConfig().getHardware().getDevice()
                boolean firstNicUpdated, proxyVlanSet = false
                for (VirtualDevice device : devices) {
                    if (device instanceof VirtualEthernetCard) { //VirtualVmxnet3
                        VirtualDeviceConfigSpec nicSpec = new VirtualDeviceConfigSpec()
                        nicSpec.setOperation(VirtualDeviceConfigSpecOperation.edit)

                        VirtualEthernetCard nic = (VirtualEthernetCard) device
                        VirtualDeviceBackingInfo backingDevice
                        if (m_machineInfo.getRole() == Constants.ROLE_TYPE.CONTROLLER && firstNicUpdated && !proxyVlanSet &&
                                (m_aasdk.Config.getPodType() == Constants.POD_TYPE.DIRTY_LAB || m_aasdk.Config.getPodType() == Constants.POD_TYPE.DIRTY_LAB_AVENGINE)) {
                            String infraVlanName = Config.getInfraVlanName()
                            if (infraVlanName != null) {
                                destNetwork = destVC.getNetwork(infraVlanName)
                                if(destNetwork == null) {
                                    throw new RuntimeException("migrateMachine(): Network not found with name: " + destNetwork)
                                }
                                backingDevice = destVC.getNetworkBackingInfo(infraVlanName)
                            }
                            /* If CTRL has 2 or more NICs, the network for the 1st and 3rd on will be set to the private network in the else block below
                               The 2nd NIC will have the network set to VLAN899 */
                            proxyVlanSet = true
                        } else {
                            backingDevice = destVC.getNetworkBackingInfo(destVlanName)
                        }
                        nic.setBacking(backingDevice)

                        nicSpec.setDevice(nic)
                        deviceChangeList.add(nicSpec)
                        firstNicUpdated = true
                    }
                }
                relocateSpec.setDeviceChange(deviceChangeList.toArray(new VirtualDeviceConfigSpec[0]))
            }

            String timingName = "Migrating Machine: ${m_machineInfo.name}"
            m_aasdk.Log.StartTiming(timingName)
            m_aasdk.Log.Info("Beginning to migrate machine ${m_machineInfo.name}")

            Task task = srcVM.relocateVM_Task(relocateSpec, VirtualMachineMovePriority.highPriority)

            String noStatus = "no-status"
            String unknownStatus = "unkown-status"
            String taskStatus = noStatus
            int exceptionCount = 0
            while(taskStatus == noStatus && exceptionCount < 100) {
                try {
                    m_aasdk.Log.Info("waitForTask called")
                    taskStatus = task.waitForTask() //waitForTask will only return a result when the task status is not waiting or queued. TL;DR it will only return success or failure.
                    m_aasdk.Log.Info("waitForTask result: ${taskStatus}")
                }
                catch (Exception e) {
                    m_aasdk.Log.Error("waitForTask encountered Exception: ${e.getMessage()}. Current exceptionCount: ${exceptionCount}")
                    if(e instanceof SSLHandshakeException) {
                        m_aasdk.Log.Error("SSLHandshakeException encountered. Not taking no for an answer")
                    }
                    if(e instanceof RemoteException) {
                        m_aasdk.Log.Error("RemoteException encountered. Not taking no for an answer")
                    }
                    if(e.getMessage().contains("com.vmware.vim25.ManagedObjectNotFound")) {
                        m_aasdk.Log.Warn("waitForTask encountered ManagedObjectNotFound. Hopefully this means the migration is finished")
                        taskStatus = unknownStatus
                    }
                    Thread.sleep(Constants.secondsToMilliseonds(10))
                    exceptionCount++
                }
            }

            //try to lookup vm in the destination vcenter if the task didn't return a result
            if(taskStatus == unknownStatus) {
                m_vcUrl = destVC.m_vcUrl
                m_VmObject = null
                try {
                    CDAVirtualMachine vm = getVmObject()
                    if(vm == null) {
                        m_aasdk.Log.Error("VM Could not be found in destination vcenter.")
                        taskStatus = noStatus
                    } else {
                        m_aasdk.Log.Info("Found in destination vcenter.")
                        taskStatus = Task.SUCCESS
                    }
                } catch(Exception e) {
                    m_aasdk.Log.Error("Encountered Exception trying to lookup VM destination vcenter. Exception: ${e.getMessage()}")
                    taskStatus = noStatus
                }
            }

            if(taskStatus == noStatus) {
                long taskDur = m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Log.Error("VM migration failed, task status unknown. Time = ${Constants.millisecondsToMinutes(taskDur)} minutes.")
                return false
            }
            else if(taskStatus.equals(Task.SUCCESS)) {
                long taskDur = m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Log.Info("VM successfully migrated to the destination vCenter. Time = ${Constants.millisecondsToMinutes(taskDur)} minutes.")

                // Delete folder the VM was migrated from if there are no more VM's in the folder
                try {
                    VCenterBase vc = getVCenterInstance()
                    Folder toDelete = vc.getFolderFromStringCheckingCache(this.parentFolderForCreateDelete)
                    if(null == toDelete) {
                        m_aasdk.Log.Error("Cannot find Folder: ${this.parentFolderForCreateDelete}")
                    } else {
                        m_aasdk.Helper.fatalOnDenyName(toDelete.getName(), "folder")
                        ArrayList<CDAVirtualMachine> vmsToDelete = findAllVms(toDelete)
                        if(vmsToDelete.size() == 0) {
                            Task removalTask = toDelete.destroy_Task()
                            if(Task.SUCCESS != removalTask.waitForTask()){
                                m_aasdk.Log.Error("Failed to delete pod folder: ${this.parentFolderForCreateDelete}")
                            }
                        }
                    }
                }
                catch(Exception e) {
                    m_aasdk.Log.Warn("Encountered Exception trying to delete folder the VM was migrated from. Exception: ${e.getMessage()}")
                }
                m_vcUrl = destVC.m_vcUrl
                m_VmObject = null
                return true
            }
            else {
                long taskDur = m_aasdk.Log.StopTiming(timingName)
                m_aasdk.Log.Error("VM migration failed: " + task.getTaskInfo().getError().getLocalizedMessage() + ". Time = ${Constants.millisecondsToMinutes(taskDur)} minutes.")
                return false
            }
        }
        else {
            throw new Exception("Could not find source VM to migrate!")
        }
    }
}