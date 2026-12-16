COMMON_PATHS = [
            absolute_sdk_dir    : "${env.WORKSPACE}\\sdks",
            absolute_zip_dir    : "${env.WORKSPACE}\\zips",
            absolute_source_dir : "${env.WORKSPACE}\\source",
            sdk_dir             : "sdks",
            zip_dir             : "zips",
            source_dir          : "source",
            ens_source_dir      : "",
            buildscripts_dir    : "",
            tools_dir           : "E:\\Tools"
        ]

RTQA                = "RELEASED TO QA (RTQA)"
BUILD_PASSED        = "BUILD PASSED"
SMOKE_TEST_PASSED   = "SMOKE-TEST PASSED"
FVT_PASSED          = "FUNCTIONAL VERIFICATION TEST PASSED"
BVT_PASSED          = "BVT PASSED"
RC                  = "RC"
RTS                 = "RELEASED TO SUPPORT (RTS)"
RTP                 = "RELEASED TO POINT-PRODUCTS (RTP)"
RTW                 = "RELEASED TO WEB (RTW)"


DEFAULT_ORBIT_BUILD_STATE = RTQA

def test1(){
    log.info("test1 called")
}
def test2(){
    log.info("test2 called")
    CheckOutTestRepo()
loadpath="${env.WORKSPACE}/ENS-QA/soakCommon.groovy"
soak_common=load loadpath
log.info("Done with the addgit")
}

def ArchiveSDKs() {
    ziputils.createZip(
        [
            fileName: "sdks.zip",
            input:  "${COMMON_PATHS.absolute_sdk_dir}\\."
        ]
    )

    buildProfile.stashForUpload([includes: "sdks.zip", artifactType: "Build"])
    buildProfile.uploadToArtifactory()
}

JCMCORE_PROJECT_NAME         = "JCMCore"
JCMCORE_COMPONENT_NAME       = JCMCORE_PROJECT_NAME

def GetJCMCoreSDKFileName() {
    return "RepBO_SDK_ECM.zip"
}

def GetJTIScannerSDKFileName() {
    return "JTIScanner_SDK_ECM.zip"
}

def DownloadJCMCoreSDK(Map jcmcore_config, String jcmcore_override) {
    def version = jcmcore_config.version

    if(!utils.isNullOrEmptyString(jcmcore_override) && (version != jcmcore_override)) {
        log.info("JCMCore override is provided which is different from the pinned version.")
        version = jcmcore_override
    }

    log.info("Downloading ${JCMCORE_COMPONENT_NAME} ${version} from Orbit")
    def zipFileName = "RepBO_SDK_ECM.zip"
    def versionMap = VersionStringToMap(version)
    def args = [
           project            : JCMCORE_PROJECT_NAME,
           component          : JCMCORE_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
           packageNumber      : versionMap.package,
           milestone          : (versionMap.build == null && versionMap.package == null) ? (jcmcore_config.milestone == null ? DEFAULT_ORBIT_BUILD_STATE : jcmcore_config.milestone) : null,
           useExactMilestone  : false,
           files              : zipFileName,
           jobType:"Package",
           targetLocation     : COMMON_PATHS.zip_dir
       ]
soak_common.download_artifact(args)
}

def DownloadJTIScannerSDK(Map jcmcore_config, String jcmcore_override) {
    def version = jcmcore_config.version

    if(!utils.isNullOrEmptyString(jcmcore_override) && (version != jcmcore_override)) {
        log.info("JCMCore override is provided which is different from the pinned version.")
        version = jcmcore_override
    }

    log.info("Downloading ${JCMCORE_COMPONENT_NAME} ${version} from Orbit")
    def zipFileName = "JTIScanner_SDK_ECM.zip"
    def versionMap = VersionStringToMap(version)
    def args = [
           project            : JCMCORE_PROJECT_NAME,
           component          : JCMCORE_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
           packageNumber      : versionMap.package,
           milestone          : (versionMap.build == null && versionMap.package == null) ? (jcmcore_config.milestone == null ? DEFAULT_ORBIT_BUILD_STATE : jcmcore_config.milestone) : null,
           useExactMilestone  : false,
           files              : zipFileName,
                      jobType:"Package",
           targetLocation     : COMMON_PATHS.zip_dir
       ]
soak_common.download_artifact(args)
}


def DownloadMECR() {
    buildProfile.addOrbit(
            [
                project : "EPC",
                component : "EPC",
                componentVersion: "8.0.0",
				milestone : "RELEASED TO WEB (RTW)", 
				useExactMilestone : true,				
                //buildNumber : "11855.1",
               // packageNumber : "1",
                files : "Object\\Content\\ENDP_Content_**.zip"
            ])
    String epcTemp1 = ".\\MECR_TMP1"
    String epcTemp2 = ".\\MECR_TMP2"
    String epcTemp3 = ".\\MECR_TMP3"
    String epcTemp4 = ".\\MECR_TMP4"
	String HipsContent = "${ens_common.COMMON_PATHS.ens_source_dir}\\hostips\\Windows\\source\\hiparmor\\content"
    def subzipfile=""
    ziputils.unzipFile([
            fileName: "${env.WORKSPACE}\\ENDP_Content_**.zip",
            targetDir: "${epcTemp1}"
    ])
    dir(epcTemp1){
            subzipfile = findFiles(glob:  "EXP*ENDP_AM_1000.zip")
    }
	//adding env var to update registry with this zip name in TP
	env.mecr_dir = "${subzipfile[0]}"
    
	ziputils.unzipFile([
            fileName: "${epcTemp1}\\${subzipfile[0]}", 
            targetDir: "${epcTemp2}"
    ])
    ziputils.unzipFile([
            fileName: "${epcTemp2}\\metadata.zip",
            targetDir: "${epcTemp3}"
    ])
    ziputils.unzipFile([
            fileName: "${epcTemp2}\\agent-windows.zip",
            targetDir:  "${epcTemp4}"
    ])
	utils.runRobocopy([src: "${epcTemp4}",file: "*",dest: "${HipsContent}"])	
	utils.runRobocopy([src: "${epcTemp4}\\release",file: "*",dest: "${HipsContent}\\x86"])
	utils.runRobocopy([src: "${epcTemp4}\\x64release",file: "*",dest: "${HipsContent}\\x64"])
	utils.runRobocopy([src: "${epcTemp3}",file: "*",dest: "${HipsContent}"])
}

def GetMECRContentFileName() {
    return "${env.mecr_dir}"
}

def CreateSwidtagFile() {
    int swidStatus = swid.swidBuilder() // https://docs.orbit.corp.entsec.com/public/orbit/prod/vars/swid.html#swidBuilder()
    assert swidStatus == 0 : "Error: Failed to generate swidtag file." // used to fail a build if SWID Tag is not generated - optional.
}


TS_SDK_PROJECT_NAME          = "TSSDK"
TS_SDK_COMPONENT_NAME        = "TS_SDK"

def DownloadTSSDK(Map tssdk_config, String tssdk_override) {
    def version = tssdk_config.version

    if(!utils.isNullOrEmptyString(tssdk_override) && (version != tssdk_override)) {
        log.info("TS_SDK override is provided which is different from the pinned version.")
        version = tssdk_override
    }

    log.info("Downloading ${TS_SDK_COMPONENT_NAME} ${version} from Orbit")
    def versionMap = VersionStringToMap(version,3)
    def zipFileName = "ts_sdk_*_win.zip"
    addOrbitPackage1=
         [
           project            : TS_SDK_PROJECT_NAME,
           component          : TS_SDK_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
            jobType:'Package',
           packageNumber      : versionMap.package,
           milestone          : (versionMap.build == null && versionMap.package == null) ? (tssdk_config.milestone == null ? DEFAULT_ORBIT_BUILD_STATE : tssdk_config.milestone) : null,
           useExactMilestone  : false,
           files              : zipFileName,
           targetLocation     : COMMON_PATHS.zip_dir
       ]
    soak_common.download_artifact(addOrbitPackage1)
}

def GetTSSDKFileName(String version) {
    def versionMap = VersionStringToMap(version,3)
    return "ts_sdk_${versionMap.version}_win.zip"
}

MA_PROJECT_NAME              = "MA"
MA_COMPONENT_NAME            = "MA"
MCTRAY_PROJECT_NAME          = "McTray"

def GetMSA480SDKFileName() {
    return "MSA480SDK.zip"
}
 def GetMASDKWinFileName() {
     return "masdk_win.zip"
 }

def GetMASDK50WinFileName() {
    return "ma_sdk500_win.zip"
}

def DownloadMASDKs(Map ma_config, String ma_override) {
    def version = ma_config.version

    if(!utils.isNullOrEmptyString(ma_override) && (version != ma_override)) {
        log.info("MA override is provided which is different from the pinned version.")
        version = ma_override
    }

    log.info("Downloading ${MA_PROJECT_NAME} ${version} from Orbit")
    def versionMap = VersionStringToMap(version)
    def MSA480SDK       = "MSA480SDK.zip"
    def masdk_win       = "masdk_win.zip"
    def ma_sdk500_win   = "ma_sdk500_win.zip"

   addOrbitPackage2=
         [
           project            : MA_PROJECT_NAME,
           component          : MA_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
           packageNumber      : versionMap.package,
            jobType:'Package',
           milestone          : (versionMap.build == null && versionMap.package == null) ? (ma_config.milestone == null ? DEFAULT_ORBIT_BUILD_STATE : ma_config.milestone) : null,
           useExactMilestone  : false,
           files              : "SDK\\${MSA480SDK},SDK\\${masdk_win},SDK\\${ma_sdk500_win}",
           targetLocation     : COMMON_PATHS.zip_dir
       ]
        soak_common.download_artifact(addOrbitPackage2)
}

def DownloadMASDKsFromECM(Map ma_config, String ma_override) {
    def version = ma_config.version

    if(!utils.isNullOrEmptyString(ma_override) && (version != ma_override)) {
        log.info("MA override is provided which is different from the pinned version.")
        version = ma_override
    }

    log.info("Downloading ${ma_config} ${version} from Artifactory")

    def versionMap = VersionStringToMap(version)
    def MSA480SDK       = "MSA480SDK.zip"
    def masdk_win       = "masdk_win.zip"
    def ma_sdk500_win   = "ma_sdk500_win.zip"

    def artifactoryRoot = "MA-local/MA_${versionMap.version}/b${versionMap.build}.${versionMap.package}/SDK/"

    buildProfile.addArtifactory(
            root   : artifactoryRoot,
            files  : ["${MSA480SDK}", "${masdk_win}", "${ma_sdk500_win}"],
            target : COMMON_PATHS.zip_dir
    )
}

def DownloadMAStandalone(Map ma_config, String ma_override) {
    def version = ma_config.version

    if(!utils.isNullOrEmptyString(ma_override) && (version != ma_override)) {
        log.info("MA override is provided which is different from the pinned version.")
        version = ma_override
    }

    log.info("Downloading ${MA_PROJECT_NAME} Standalone ${version} from Orbit")

    def versionMap = VersionStringToMap(version)
    // def zipFileName = "MA-WIN ${versionMap.version} Build ${versionMap.build} Package #${versionMap.package} (ENU-LICENSED-RELEASE-MAIN).zip"
    def zipFileName = "MA-WIN ${versionMap.version}*.zip"

    buildProfile.addOrbitPackage(
         [
           project            : MA_PROJECT_NAME,
           component          : MA_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
           packageNumber      : versionMap.package,
           milestone          : (versionMap.build == null && versionMap.package == null) ? (ma_config.milestone == null ? DEFAULT_ORBIT_BUILD_STATE : ma_config.milestone) : null,
           useExactMilestone  : (versionMap.build == null && versionMap.package == null) ? (ma_config.exactmilestone == null ? false : ma_config.exactmilestone) : false,
           files              : zipFileName,
           targetLocation     : COMMON_PATHS.zip_dir
       ]
    )
}

def DownloadMAStandaloneFromECM(Map ma_config, String ma_override) {
    def version = ma_config.version

    if(!utils.isNullOrEmptyString(ma_override) && (version != ma_override)) {
        log.info("MA override is provided which is different from the pinned version.")
        version = ma_override
    }

    log.info("Downloading ${MA_PROJECT_NAME} Standalone ${version} from Artifactory")

    def versionMap = VersionStringToMap(version)
    def zipFileName = "MA-WIN ${versionMap.version} Build ${versionMap.build} Package #${versionMap.package} (ENU-LICENSED-RELEASE-MAIN).zip"

    def artifactoryRoot = "MA-local/MA_${versionMap.version}/b${versionMap.build}.${versionMap.package}/"

    buildProfile.addArtifactory(
        root   : artifactoryRoot,
        files  : ["${zipFileName}"],
        target : COMMON_PATHS.zip_dir
    )
}

def GetMAStandalone(String version) {
    def versionMap = VersionStringToMap(version)
    return "MA-WIN ${versionMap.version} Build ${versionMap.build} Package #${versionMap.package} (ENU-LICENSED-RELEASE-MAIN).zip"
}

def GetMctraySDKFileName(String version) {
    def versionMap = VersionStringToMap(version)
    return "McTray SDK.${versionMap.version}.zip"
}

def DownloadMcTraySDK(String version) {
    log.info("Downloading ${MCTRAY_PROJECT_NAME} ${version} from Artifactory")
    def versionMap = VersionStringToMap(version)
    def zipFileName = "McTray SDK.${versionMap.version}.zip"

    def artifactoryRoot = "MCTRAY-local/McTray_${versionMap.version}/b${versionMap.build}.${versionMap.package}/"

    buildProfile.addArtifactory(
        root   : artifactoryRoot,
        files  : ["${zipFileName}"],
        target : COMMON_PATHS.zip_dir
    )
}

WIN8_SDK_PROJECT_NAME        = "Win8_SDK"
WIN8_SDK_VERSION             = "All"
WIN8_SDK_PROMOTION_STATE     = 20
def DownloadWin8SDK() {

    log.info("Downloading Win8_SDK from 3rdpartybin.git")
    def checkoutFolder = 'winkit_8.0'
    def gitFolder = 'winkit_8.0'
    def sha = buildProfile.addGIT([
            instance: "trellix",
            project   : "/trellix-products/3rdpartybin.git",    
            branch    : 'master',
            extensions: [
                            [
                                $class: 'SparseCheckoutPaths',  
                                sparseCheckoutPaths:[
                                    [
                                        $class    : 'SparseCheckoutPath',
                                        path      : gitFolder
                                    ]
                                ]
                            ]
                        ],
            target    : "${COMMON_PATHS.sdk_dir}\\${checkoutFolder}",
            lfsRepo   : "ECM_3rdpartybin"
        ])

    return [path : "${checkoutFolder}\\${gitFolder.replace('/','\\')}", git_sha: sha]
}

VSCORE_PROJECT_NAME          = "MPT"
VSCORE_COMPONENT_NAME        = "SYSCORE"

def GetVSCoreSDKFileName(String version) {
    def versionMap = VersionStringToMap(version)
    return "SysCore SDK.${versionMap.version}.zip"
}


def DownloadVSCoreSDK(Map vscore_config, String vscore_override) {
    def version = vscore_config.version

    if(!utils.isNullOrEmptyString(vscore_override) && (version != vscore_override)) {
        log.info("VSCore override is provided which is different from the pinned version.")
        version = vscore_override
    }

    log.info("Downloading ${VSCORE_PROJECT_NAME} ${version} from Orbit")
    def versionMap = VersionStringToMap(version)
    def zipFileName = "SysCore SDK.${versionMap.version}.zip"
    addOrbitPackage5=
         [
           project            : VSCORE_PROJECT_NAME,
           component          : VSCORE_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
            jobType:'Package',
           packageNumber      : versionMap.package,
           milestone          : (versionMap.build == null && versionMap.package == null) ? (vscore_config.milestone == null ? DEFAULT_ORBIT_BUILD_STATE : vscore_config.milestone) : null,
           useExactMilestone  : false,
           files              : zipFileName,
           targetLocation     : COMMON_PATHS.zip_dir
       ]
            soak_common.download_artifact(addOrbitPackage5)

}

AMCORE_PROJECT_NAME          = "AMCORE"
AMCORE_COMPONENT_NAME        = "AMCORE"

def GetAMCoreSDKFileName(String version) {
    def versionMap = VersionStringToMap(version)
    dir(COMMON_PATHS.zip_dir) {
        def amcoreSDK = findFiles(glob: "Internal CasperCore SDK.${versionMap.version}*.zip")
        log.info("AMCore SDK name :: ${amcoreSDK}")
        if(amcoreSDK.size() > 0) {
            return amcoreSDK[0].name
        }
        else {
            return "Internal CasperCore SDK.${versionMap.version}.zip"
        }
    }
}

def DownloadAMCoreSDK(Map amcore_config, String amcore_override) {
    def version = amcore_config.version

    if(!utils.isNullOrEmptyString(amcore_override) && (version != amcore_override)) {
        log.info("AMCore override is provided which is different from the pinned version.")
        version = amcore_override
    }

    log.info("Downloading ${AMCORE_PROJECT_NAME} ${version} from Orbit")
    def versionMap = VersionStringToMap(version)
    def zipFileName = "Internal CasperCore SDK.${versionMap.version}*.zip"
    def zipInstall32 = "AMCORE_INSTALL.${versionMap.version}.X86_32*.ZIP"
def zipInstallARM  = "AMCORE_INSTALL.${versionMap.version}.ARM_64*.ZIP" // Add this
    def zipInstall64 = "AMCORE_INSTALL.${versionMap.version}.X86_64*.ZIP"
	def OEM_content  = "AMCORE_OEM_CONTENT.${versionMap.version}.CAB"
     addOrbitPackage111=
        [
          project            : AMCORE_PROJECT_NAME,
          component          : AMCORE_COMPONENT_NAME,
          componentVersion   : versionMap.version,
          buildNumber        : versionMap.build,
          packageNumber      : versionMap.package,
          useExactMilestone  : false,
          jobType            :"package",
          files              : "${zipFileName},${zipInstall32},${zipInstall64},${OEM_content},${zipInstallARM}",
          targetLocation     : COMMON_PATHS.zip_dir
        ]
        def retVal =soak_common.download_artifact(addOrbitPackage111)
	bat(returnStatus:true, script:"type \"${COMMON_PATHS.zip_dir}\\AMCORE_INSTALL.${versionMap.version}.X86_32*.ZIP\" > \"${COMMON_PATHS.zip_dir}\\AMCore_Install_32.zip\" ")
	bat(returnStatus:true, script:"type \"${COMMON_PATHS.zip_dir}\\AMCORE_INSTALL.${versionMap.version}.X86_64*.ZIP\" > \"${COMMON_PATHS.zip_dir}\\AMCore_Install_64.zip\" ")
	bat(returnStatus:true, script:"type \"${COMMON_PATHS.zip_dir}\\AMCORE_INSTALL.${versionMap.version}.ARM_64*.ZIP\" > \"${COMMON_PATHS.zip_dir}\\AMCore_Install_ARM64.zip\" ")
	bat(returnStatus:true, script:"type \"${COMMON_PATHS.zip_dir}\\AMCORE_INSTALL.${versionMap.version}.X86_32*.ZIP\" > \"${COMMON_PATHS.sdk_dir}\\AMCore_Install_32.zip\" ")
	bat(returnStatus:true, script:"type \"${COMMON_PATHS.zip_dir}\\AMCORE_INSTALL.${versionMap.version}.X86_64*.ZIP\" > \"${COMMON_PATHS.sdk_dir}\\AMCore_Install_64.zip\" ")
	bat(returnStatus:true, script:"type \"${COMMON_PATHS.zip_dir}\\AMCORE_INSTALL.${versionMap.version}.ARM_64*.ZIP\" > \"${COMMON_PATHS.sdk_dir}\\AMCore_Install_ARM64.zip\" ")
	bat(returnStatus:true, script:"copy \"${COMMON_PATHS.zip_dir}\\AMCORE_OEM_CONTENT.${versionMap.version}.CAB\" \"${COMMON_PATHS.sdk_dir}\\AMCORE_OEM_CONTENT.CAB\" ")
	
}

EPPTOEDR_PROJECT_NAME        = "EppToEdr"
EPPTOEDR_COMPONENT_NAME      = EPPTOEDR_PROJECT_NAME

def GetEppToEdrSDKFileName(String version) {
    def versionMap = VersionStringToMap(version)
    return "e2e-${versionMap.version}.${versionMap.build}-win.zip"
}

def DownloadEppToEdrSDK(Map epptoedr_config, String epptoedr_override) {
    def version = epptoedr_config.version

    if(!utils.isNullOrEmptyString(epptoedr_override) && (version != epptoedr_override)) {
        log.info("EppToEdr override is provided which is different from the pinned version.")
        version = epptoedr_override
    }

    log.info("Downloading ${EPPTOEDR_COMPONENT_NAME} ${version} from Orbit")
    def versionMap = VersionStringToMap(version)
    def zipFileName = "e2e-${versionMap.version}.${versionMap.build}-win.zip"
    addOrbit111=
         [
           project            : EPPTOEDR_PROJECT_NAME,
           component          : EPPTOEDR_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
           milestone          : (versionMap.build == null) ? (epptoedr_config.milestone == null ? DEFAULT_ORBIT_BUILD_STATE : epptoedr_config.milestone) : null,
           useExactMilestone  : (versionMap.build == null) ? (epptoedr_config.exactmilestone == null ? false : epptoedr_config.exactmilestone) : false,
           files              : zipFileName,
           targetLocation     : COMMON_PATHS.zip_dir
       ]
    soak_common.download_artifact(addOrbit111)
}

HOSTCOMMON_PROJECT_NAME         = "ENSW"
HOSTCOMMON_COMPONENT_NAME       = "HostCommon"

def GetBLFrameworkSDKFileName(String version) {
    def versionMap = VersionStringToMap(version)
    return "BLFrameworkSDK.${versionMap.version}.zip"
}

def GetHostcommonSharedFiles(String version) {
    def versionMap = VersionStringToMap(version)
    return "Shared_Files_${versionMap.version}.zip"
}

def DownloadBLFrameworkSDK(Map blf_config, String blf_override) {
     def version = blf_config.version

    if(!utils.isNullOrEmptyString(blf_override) && (version != blf_override)) {
        log.info("HostCommon override is provided which is different from the pinned version.")
        version = blf_override
    }

    log.info("Downloading ${HOSTCOMMON_COMPONENT_NAME} ${version} from Orbit")
    def versionMap = VersionStringToMap(version)
    def zipFileNames = "BLFrameworkSDK.${versionMap.version}.zip,Shared_Files_${versionMap.version}.zip"
    def args = [
           project            : HOSTCOMMON_PROJECT_NAME,
           component          : HOSTCOMMON_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
           packageNumber      : versionMap.package,
           milestone          : (versionMap.build == null && versionMap.package == null) ? (blf_config.milestone == null ? BUILD_PASSED : blf_config.milestone) : null,
           useExactMilestone  : false,
           files              : zipFileNames,
           jobType            : "Package",
           targetLocation     : COMMON_PATHS.zip_dir
       ]
    soak_common.download_artifact(args)
}

def DownloadHCObjectzip(String version) {
	def zipFileName = "Object.zip"
	def versionMap = VersionStringToMap(version)
    def args = [
           project            : HOSTCOMMON_PROJECT_NAME,
           component          : HOSTCOMMON_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
           packageNumber      : versionMap.package,
		   useExactMilestone  : false,		   
           files              : "Object.zip",
            jobType            : "Package",
           targetLocation     : COMMON_PATHS.zip_dir
       ]
soak_common.download_artifact(args)
    log.info("hostcommon object zip done")
}

REALPROTECT_PROJECT_NAME = "RAPTORCLNT"

def GetRealProtectSDK32FileName(String version) {
   def versionMap = VersionStringToMap(version)
   return "MLProtectSDK32_${versionMap.version}.${versionMap.build}.zip" 
}

def GetRealProtectSDK64FileName(String version) {
   def versionMap = VersionStringToMap(version)
   return "MLProtectSDK64_${versionMap.version}.${versionMap.build}.zip" 
}

def DownloadRealProtectSDK(String version) {
    log.info("Downloading ${REALPROTECT_PROJECT_NAME} ${version} from eCM")
    def versionMap = VersionStringToMap(version)

    def artifactoryRoot = "RPCLIENT-local/RPClient_${versionMap.version}/b${versionMap.build}/"

    buildProfile.addArtifactory(
            root   : artifactoryRoot,
            files  : ["MLProtectSDK32_${versionMap.version}.${versionMap.build}.zip", "MLProtectSDK64_${versionMap.version}.${versionMap.build}.zip"],
            target : COMMON_PATHS.zip_dir
     )
}

GWYR_PROJECT_NAME         = "EndpointFutures"
GWYR_COMPONENT_NAME       = "Remediation-BOAPI"

def GetGWYRSDKFileName(String version) {
    return "GwyrSDK.zip"
}

def DownloadGWYRSDK(Map gwyr_config, String gwyr_override) {
    def version = gwyr_config.version

    if(!utils.isNullOrEmptyString(gwyr_override) && (version != gwyr_override)) {
        log.info("GWYR override is provided which is different from the pinned version.")
        version = gwyr_override
    }

    log.info("Downloading ${GWYR_COMPONENT_NAME} ${version} from Orbit")
    def versionMap = VersionStringToMap(version)
    def zipFileName = "GwyrSDK.zip"
    def args = [
           project            : GWYR_PROJECT_NAME,
           component          : GWYR_COMPONENT_NAME,
           componentVersion   : versionMap.version,
           buildNumber        : versionMap.build,
           milestone          : (versionMap.build == null) ? (gwyr_config.milestone == null ? DEFAULT_ORBIT_BUILD_STATE : gwyr_config.milestone) : null,
           useExactMilestone  : (versionMap.build == null) ? (gwyr_config.exactmilestone == null ? false : gwyr_config.exactmilestone) : false,
           files              : zipFileName,
           targetLocation     : COMMON_PATHS.zip_dir
       ]
soak_common.download_artifact(args)
}

ENSINSTALL_PROJECT_NAME = "ENSInstall"
def GetENSInstallFileName(String version) {
    return "InstallerSDK.zip"
}

def DownloadENSInstallerSDK(String version) {

    log.info("Downloading (checking out) ENSInstall SDK from Git")
    def checkoutFolder = "InstallerSDK"

    def gitFolder = 'ensinstall/InstallSDK' 

    def sha = buildProfile.addGIT([
            instance  : "trellix",
            project   : "/trellix-products/ENS.git",    
            branch    : gitbranch,
            extensions: [
                            [
                                $class: 'SparseCheckoutPaths',  
                                sparseCheckoutPaths:[
                                    [
                                        $class    : 'SparseCheckoutPath',
                                        path      : gitFolder
                                    ]
                                ]
                            ]
                        ],
            target    : "${COMMON_PATHS.sdk_dir}\\${checkoutFolder}",
            lfsRepo   : "ENS-git-lfs-local"
        ])

    // Returns: InstallerSDK\ensinstall\InstallSDK
    return [path : "${checkoutFolder}\\${gitFolder.replace('/','\\')}", git_sha: sha]

}


EPINSTALLTOOLS_NAME = "SysPrep"
def DownloadEPInstallTools(Map epInstallTools_config, String epInstallTools_override) {

   def version = epInstallTools_config.version

    if(!utils.isNullOrEmptyString(epInstallTools_override) && (version != epInstallTools_override)) {
        log.info("EpInstallTools override is provided which is different from the pinned version.")
        version = epInstallTools_override
    }
	def comp_version = version.split(",")[0]
	def build_version = version.split(",")[1]

    log.info("Downloading ${EPINSTALLTOOLS_NAME} $comp_version from Orbit")

    def zipFileName = "Trellix_SysPrep_${comp_version}.${build_version}.zip"

    buildProfile.addOrbit(
    [
		project : "SysPrep",
		component : "SysPrep",
		componentVersion: "1.0.0",
		buildOverride : "${version}",
		files : "${zipFileName}"
    ])

    ziputils.unzipFile([
            fileName: "${env.WORKSPACE}\\${zipFileName}",
            targetDir: "${env.WORKSPACE}\\SysPrepDir"
    ])

}

def GetEpInstallTools(String version) {
    	def comp_version = version.split(",")[0]
		def build_version = version.split(",")[1]
	return "Trellix_SysPrep_${comp_version}.${build_version}.zip" //"EpInstallerTools ${versionMap.version} Build ${versionMap.build} Package #${versionMap.package} (ENU-Licensed-RELEASE-Main).zip"
}

MSA_NAME = "MSA"
def DownloadMSA(Map msa_config, String msa_override) {

   def version = msa_config.version

    if(!utils.isNullOrEmptyString(msa_override) && (version != msa_override)) {
        log.info("MSA override is provided which is different from the pinned version.")
        version = msa_override
    }

    log.info("Downloading ${MSA_NAME} ${version} from eCM")

    def versionMap = VersionStringToMap(version)
    def zipFileName = "MA-WIN ${versionMap.version} Build ${versionMap.build} Package #${versionMap.package} (ENU-LICENSED-RELEASE-MAIN).zip"

    def artifactoryRoot = "MA-local/MA_${versionMap.version}/b${versionMap.build}.${versionMap.package}/"
    
    buildProfile.addArtifactory(
        root   : artifactoryRoot,
        files  : ["${zipFileName}"],
        target : COMMON_PATHS.zip_dir
     )
}

def GetMSAFileName(String version) {
    def versionMap = VersionStringToMap(version)
    return "MA-WIN ${versionMap.version} Build ${versionMap.build} Package #${versionMap.package} (ENU-LICENSED-RELEASE-MAIN).zip"
}

def IsBuild() {
    return env.ORBIT_JOB_TYPE == "Build"
}

def IsPackage() {
    return env.ORBIT_JOB_TYPE == "Package"
}

def IsBuildAndPackage() {
    return env.ORBIT_JOB_TYPE == "BuildAndPackage"
}

def CheckOutCppUnitSDK() {
    def checkoutFolder = "CppUnitSDK"
    def gitFolder = 'CppUnitSdk/1.12.1' 
    def sha = buildProfile.addGIT([
			instance: "trellix",
            project   : "/trellix-products/3rdpartybin.git",	
            branch    : 'master',
            extensions: [
                            [
                                $class: 'SparseCheckoutPaths',  
                                sparseCheckoutPaths:[
                                    [
                                        $class    : 'SparseCheckoutPath',
                                        path      : gitFolder
                                    ]
                                ]
                            ]
                        ],
            target    : "${COMMON_PATHS.sdk_dir}\\${checkoutFolder}",
            lfsRepo   : "ECM_3rdpartybin"
        ])
    
    return [path : "${checkoutFolder}\\${gitFolder.replace('/','\\')}", git_sha: sha]
}

def CheckOutRSASDK() {
    def checkoutFolder    = "RSA_SDK"
    def gitFolder         = 'RSA_SDK/rsa_bsafe/G1'
    def sha = buildProfile.addGIT([
			instance: "trellix",
            project   : "/trellix-products/3rdpartybin.git",
            branch    : 'master',
            extensions: [
                            [
                                $class: 'SparseCheckoutPaths',  
                                sparseCheckoutPaths:[
                                    [
                                        $class    : 'SparseCheckoutPath',
                                        path      : gitFolder
                                    ]
                                ]
                            ]
                        ],
            target    : "${COMMON_PATHS.sdk_dir}\\${checkoutFolder}",
            lfsRepo   : "ECM_3rdpartybin"
        ])
    
    return [path : "${checkoutFolder}\\${gitFolder.replace('/','\\')}", git_sha: sha]
}

def CheckOutCefSDK() {
    def checkoutFolder = "CEF_SDK"
    def gitFolder = 'sdks/CEF/cef_binary_3.1650.1562_windows32'
    def sha = buildProfile.addGIT([
			instance: "trellix",
            project   : "/trellix-products/ENS.git",
            branch    : 'develop',
            extensions: [
                            [
                                $class: 'SparseCheckoutPaths',  
                                sparseCheckoutPaths:[
                                    [
                                        $class    : 'SparseCheckoutPath',
                                        path      : gitFolder
                                    ]
                                ]
                            ]
                        ],
            target    : "${COMMON_PATHS.sdk_dir}\\${checkoutFolder}",
            lfsRepo   : "ENS-git-lfs-local"
        ])
    
    return [path : "${checkoutFolder}\\${gitFolder.replace('/','\\')}", git_sha: sha]
}


def JoinPath(String[] paths) {
    return paths.Join("\\")
}

def VersionStringToMap(String version, int versionIndex = 2) {
    def versionArr = version.split("\\.")
    return  [
        version   : versionArr[0..versionIndex].join("."),
        build     : versionArr.size() > (versionIndex + 1) ? versionArr[versionIndex+1] : null,
        package   : versionArr.size() > (versionIndex + 2) ? versionArr[versionIndex+2] : null,
        major     : versionArr[0],
        minor     : versionArr[1],
        patch     : versionArr[2]
    ]
}

def FileNameWithoutExtension(String filename) {
    return filename.substring(0,filename.lastIndexOf("."))
}

def UnzipAllZipsInDir(String directory, String target) {
    dir(directory) {
        def filesFound = findFiles(glob:"*.zip, *.ZIP, *.Zip")
        for(String file: filesFound) {
            log.info("Unzipping ${file}")
            def filename = file.toString()
            def zipTo = filename.substring(0,filename.lastIndexOf("."))
            ziputils.unzipFile([
                fileName: file,
                targetDir: "${target}\\${zipTo}"
            ])
        }
    }
}

def GetUnzipFolderName(String zipFileName) {
    return zipFileName.substring(0,zipFileName.lastIndexOf("."))
}

def IsValidVersionNumber(String version, int minLength = 5, int maxLength=5) {
    if(utils.isNullOrEmptyString(version)) {
        return false;
    }
    else {
        def versionArr = version.split("\\.")
        if(versionArr.size()>=minLength && versionArr.size()<=maxLength) {
            return true
        }
        else {
            return false
        }
    }
}

def FallbackToPinnedVersionIfInvalid(String version, String fallbackValue, int minLength = 3, int maxLength=6) {
    if(utils.isNullOrEmptyString(version)) {
        log.info("No version override provided. Using pinned version ${fallbackValue} from common_config.json")
        return fallbackValue;
    }

    if (IsValidVersionNumber(version, minLength, maxLength) == true) {
        return version
    }
    else {
        log.info("${version} is invalid. Falling back to ${fallbackValue}")
        return fallbackValue
    }
}

def SearchAndReplace(String fileDirectory, String inputName, String outputName, versionInfo) {
	File originalFile = new File("$fileDirectory\\$inputName")
	def lines = originalFile.readLines()

	String buildNumber = versionInfo['_BUILDNUM_']
	String packageNumber = versionInfo['_PACKAGENUM_']

	if(inputName == "VersionInfo.h"){
		println("Replacing $inputName.. located in $fileDirectory")
        
		def newFile = new File("$fileDirectory\\$outputName")
		newFile.withWriter { w -> 
			for (line in lines) {
				String originalLine = line

				line = line.replaceAll(/(#define MSI_BUILD_NUMBER)\s(\d\d\d)/, '$1 ' + buildNumber)
		 		line = line.replaceAll(/(#define MSI_PACKAGE_NUMBER)\s(\d)/, '$1 ' + packageNumber)

				w << line + System.getProperty("line.separator") 

				println("Replacing: $originalLine -> $line")
			}
		}
	}	
}


String getSHAofBranch(String branch){
    global()
    String sha = ""
    withCredentials([usernamePassword(credentialsId: 'git_trellix_cred', passwordVariable: 'TOKEN', usernameVariable: 'user')])
    {
        String cmd = global.path.WIN_GIT_EXE + " ls-remote https://${TOKEN}@github.trellix.com/trellix-products/ENS.git refs/heads/" + branch
        log.info(cmd)
        sha  = utils.silentCmd(cmd)
        if(sha.length() >= 40)
        {
            sha = sha.substring(0,40)
        }
    }
    return sha
}

/**
 *
 * Fires off a call to the github api to create a status on a particular commit. This function should be called,
 * to publish the unit test status to git. 
 *
 * @param state - This can either be "pending" or  "failure" or "success".
 */ 
void publishUnitTestStatusToGit(String state,Integer passTestCount = null,Integer failedTestCount = null,Integer totalTestCount = null,String context,String moduleUrl) {

    global()
    withCredentials([usernamePassword(credentialsId: 'git_trellix_cred', passwordVariable: 'TOKEN', usernameVariable: 'user')])
    {
        String branchName = env.BRANCH_NAME
        gitCommitSha=getSHAofBranch(branchName)
        String auth = "Authorization: token ${TOKEN}"
        String url = "https://github.trellix.com/api/v3/repos/trellix-products/ENS/statuses/${gitCommitSha}"
        String description = ""
        branchName = branchName.replaceAll("/","%%2F")
        String radarURL = moduleUrl + env.BUILDVERSION + "/" + branchName + "/" + env.ORBIT_BUILD_NUMBER
        switch(state) {
            case "pending":
                description = env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + " " + env.KickOffComment+"Unit Tests Execution is in progress"
                break
            case "success":
                description = env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + " " + env.KickOffComment+":"+" "+"All"+" "+passTestCount+" "+"Unit Tests Passed"
                break
            case "failure":
                description = env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER + " " + env.KickOffComment+":"+" "+failedTestCount+"/"+totalTestCount+" "+"Unit Tests failed"
                break
            default:
                error("ERROR: Unknown state was passed in!")
                break
        }
        bat " C:\\Tools\\curl\\curl.exe -H \"${auth}\" -i ${url} -d \"{\\\"state\\\":\\\"${state}\\\", \\\"target_url\\\":\\\"${radarURL}\\\", \\\"description\\\":\\\"${description}\\\", \\\"context\\\":\\\"${context}\\\"}\" "
    }
}

void processCppUnitTestLogAndUpdatePrStatus(String moduleName, String unitTestLog, Integer unitTestResult, String moduleUrl)
{
    // Read  the UnitTest output log and update the status
    def passedUnitTestCount = 0
    def failedUnitTestCount = 0
    def totalUnitTestCount = 0
    def overallUnitTestPassed = false
    def unitTestOutput = ''
    if(fileExists(unitTestLog)) {
        unitTestOutput = readFile(unitTestLog)
        echo "=== Unit Test Output ==="
        echo unitTestOutput
        echo "=== End Of Unit Test Output ==="

        unitTestOutput.split(/\r?\n/).each {
            line -> 
            if(line.contains("OK"))
            {
                passedUnitTestCount++;
                totalUnitTestCount++;
            }
            else if(line.contains("assertion"))
            {
                failedUnitTestCount++;
                totalUnitTestCount++;
            }
        }

        echo "=== Unit Tests Summary ==="
        echo "Total Unit Tests Identified:${totalUnitTestCount}"
        echo "Passed Unit Tests:${passedUnitTestCount}"
        echo "Failed Unit Tests:${failedUnitTestCount}"
        echo "==========================="

        // Determine UT Status

        if(failedUnitTestCount >0)
        {
            overallUnitTestPassed = false
            echo "Overall UnitTests failed due to ${failedUnitTestCount} failures"
        }
        else if(passedUnitTestCount == totalUnitTestCount)
        {
            overallUnitTestPassed = true
            echo "All UnitTests Passed"
        }
    }
    else 
    {
        echo "Unit Test Log File Not Found checking exit code"
        if(unitTestResult==0)
        {
            overallUnitTestPassed = true
            echo "Assuming UnitTest success based on the exit code"
        }
        else
        {
            overallUnitTestPassed = false
            echo "Assuming UnitTest success based on the exit code"
        }
    }

    if(!overallUnitTestPassed)
    {
        publishUnitTestStatusToGit("failure",passedUnitTestCount,failedUnitTestCount,totalUnitTestCount,moduleName,moduleUrl)
        error "Unit tests failed see output for more details"
    }
    else
    {
        publishUnitTestStatusToGit("success",passedUnitTestCount,failedUnitTestCount,totalUnitTestCount,moduleName,moduleUrl)
        echo "Unit Tests Passed Successfully"
    }           

}

void processExeTestLogAndUpdatePrStatus(String moduleName, String unitTestLog, Integer unitTestExe, String moduleUrl)
{
     // Read  the UnitTest output log and update the status
    def passedUnitTestCount = 0
    def failedUnitTestCount = 0
    def totalUnitTestCount = 0
    def overallUnitTestPassed = false
    def unitTestOutput = ''
    if(fileExists(unitTestLog)) {
        unitTestOutput = readFile(unitTestLog)
        echo "=== Unit Test Output ==="
        echo unitTestOutput
        echo "=== End Of Unit Test Output ==="

        unitTestOutput.split(/\r?\n/).each {
            line -> 
            if(line.contains("passed!"))
             {
              passedUnitTestCount++;
              totalUnitTestCount++;
             }
            else if(line.contains("failed"))
             {
              failedUnitTestCount++;
              totalUnitTestCount++;
             }
        }

        echo "=== Unit Tests Summary ==="
        echo "Total Unit Tests Identified:${totalUnitTestCount}"
        echo "Passed Unit Tests:${passedUnitTestCount}"
        echo "Failed Unit Tests:${failedUnitTestCount}"
        echo "==========================="

        // Determine UT Status

        if(failedUnitTestCount >0)
        {
            overallUnitTestPassed = false
            echo "Overall UnitTests failed due to ${failedUnitTestCount} failures"
        }
        else if(passedUnitTestCount == totalUnitTestCount)
        {
            overallUnitTestPassed = true
            echo "All UnitTests Passed"
        }
    }
    else 
    {
        echo "Unit Test Log File Not Found checking exit code"
        if(unitTestExe==0)
        {
            overallUnitTestPassed = true
            echo "Assuming UnitTest success based on the exit code"
        }
        else
        {
            overallUnitTestPassed = false
            echo "Assuming UnitTest success based on the exit code"
        }
    }

    if(!overallUnitTestPassed)
    {
        publishUnitTestStatusToGit("failure",passedUnitTestCount,failedUnitTestCount,totalUnitTestCount,moduleName,moduleUrl)
        error "Unit tests failed see output for more details"
    }
    else
    {
        publishUnitTestStatusToGit("success",passedUnitTestCount,failedUnitTestCount,totalUnitTestCount,moduleName,moduleUrl)
        echo "Unit Tests Passed Successfully"
    }           

}

def IsProductionBranch(String branchName) {
    log.info("Branch Name:" + branchName)
    return (branchName == "develop") || (branchName == "master") || (branchName.matches("^release\\/(.+)"))
}

def CheckOutTestRepo() {
    buildProfile.addGIT([
                project   : "/trellix-utilities/daggarwa-test",
                instance  : "trellix",
                branch    : "master"
            ])
}

return this
