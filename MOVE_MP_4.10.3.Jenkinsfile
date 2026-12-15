#!Groovy
//Copyright (C)2026 Musarubra US LLC
env.BUILDVERSION = "4.10.3"
env.DEBUGLEVEL = '4'
env.EMAILONLYONFAILURE = 'true'
env.ORBIT_JOB_TYPE = "Build"
env.EMAIL_DL = "gurudatt.sheshadri@trellix.com"
env.BugTrackingProductName = "MOVE Endpoint"
env.BugTrackingProductVersion = "4.10.3"
env.BugTrackingComponents = "MOVE-MP"


buildProfile = new org.mcafee.orbitbuild()

properties(
    [
        buildDiscarder(logRotator(artifactDaysToKeepStr: '2', artifactNumToKeepStr: '', daysToKeepStr: '', numToKeepStr: '')),

        parameters(
            [
                //Build node value
                string(defaultValue: "w2k16-latest-orbit", description: "Project Build Node Label", name: "projNodeLabel"),
                //Configuration Type
                choice(choices: 'Release\nDebug', description: 'Configuration Type', name: "CONFIGURATION_TYPE"),
                //Release Type
                choice(choices: 'Main', description: 'Release Type', name: "RELEASE_TYPE"),
                //Automated Packaging
                booleanParam(defaultValue: false, description: "Automated Packaging", name: "AUTOMATED_PACKAGING"),
                //Package Type
                string(defaultValue: "Licensed", description: "Type of package.", name: "PACKAGE_TYPE"),
                //Release Number
                string(defaultValue: "", description: "Release Number.", name: "RELEASE_NUMBER"),
                //EPO build Override
                //string(defaultValue: "5080", description: "EPO version override in ecm format(eg. 5.3.1.188).", name: "EPO_OVERRIDE"),
		    string(defaultValue: "5080", description: "EPO version override in ecm format(eg. 5.3.1.188).", name: "EPO_OVERRIDE"),
		//string(defaultValue: '5080', description: 'EPO' + ePOOverride, name: 'EPO_OVERRIDE'),
		//VSCORE build Override
                string(defaultValue: "20.3.0.136.9", description: "VSCORE version override in ecm format(eg. 18.9.0.164.4).VSCORE NO MORE IN ECM.USED VSCORE_22.12.0 FROM ARTIFACTORY.CHECK GROOVY", name: "VSCORE_OVERRIDE"),
                //Source Project
                string(defaultValue: "/trellix-products/MOVE-MP", description: "Project Name.", name: "PROJECT"),
                //Source Branch Override
                string(defaultValue: "release/v4.10.3", description: "Source code branch override.", name: "BRANCH_OVERRIDE"),
                //Gnereate OVF package
                booleanParam(defaultValue: false, description: "Generation of OVF package", name: "GENERATE_SVA_OVF?"),
                //AVEngine Branch Override
                string(defaultValue: "branches/5400.rtw", description: "AVEngine code branch override.", name: "AVENGINE_OVERRIDE"),
                //Bullseye Coverage
                booleanParam(defaultValue: false, description: "Run bullseye coverage", name: "RUN_BULLSEYE_ON_UBUNTU"),
                //Coverity Analysis
                booleanParam(defaultValue: false, description: "Run Coverity analysis", name: "RUN_COVERITY_ANALYSIS"),
                //Build On Ubuntu
                booleanParam(defaultValue: true, description: "Build On Ubuntu", name: "WANT_TO_BUILD_ON_UBUNTU_16.04?"),
                //Comments
                text(defaultValue: '', description: 'Build Comments', name: 'COMMENTS')

            ]
        ),
    ]
)
def set_Environment_variables(String workspace) {
    env.JAVA_HOME = "C:\\Tools\\Java\\11"
    env.ANT_HOME = "C:\\Tools\\ANT_1.10.17"
    env.JRE_HOME = "${JAVA_HOME}\\jre"
    env.DEFAULT_DDK_W2k8 = "C:\\Program Files (x86)\\Windows Kits\\10"
    env.DEFAULT_DDK_WIN7 = "C:\\Program Files (x86)\\Windows Kits\\10"
    env.DEFAULT_VS98 = "C:\\Program Files (x86)\\Microsoft Visual Studio\\2019\\Professional\\VC\\Tools\\MSVC\\14.29.30133"
    env.DEFAULT_VSNET = "C:\\Program Files (x86)\\Microsoft Visual Studio\\2019\\Professional\\VC\\Tools\\MSVC\\14.29.30133"
    env.DEFAULT_VSCSDK_ROOT = "${workspace}\\move\\VSCOREDIR\\SDK"
    env.DEFAULT_PLATFORM_SDK = "C:\\Program Files (x86)\\Windows Kits\\10"
    env.DEFAULT_DOXYGEN = "E:\\doxygen"
    env.DEFAULT_ENGSDK_ROOT_X86 = "${workspace}\\avengine\\iwin"
    env.DEFAULT_ENGSDK_ROOT_AMD64 = "${workspace}\\avengine\\ia64"
    env.DEFAULT_INSTALLSHIELD = "E:\\Tools\\InstallShield2019SAB\\System"
    env.SC_INSTALLSHIELD_DIR_NT4 = "E:\\Tools\\InstallShield2019SAB\\System"
    env.SC_VSNET_BASE_DIR = "E:\\Tools\\Microsoft Visual Studio .NET 2003"
    env.ECM_SETUP = "YES"
}

buildnode(params.projNodeLabel, [cpus:8, memory:16]) {

    println "IP"
    utils.silentCmdWithStatus("ipconfig")
    def BUILDFILES = "move"
    def ENGINEFILES = "${BUILDFILES}\\EngineFiles"
    def VSCOREDIR = "${BUILDFILES}\\VSCOREDIR"
    def EPODIR = "ePO"
    def EPOFILES = "${EPODIR}\\Server"
    def EPOEXTFILES = "${EPOFILES}\\extensions\\installed"
    def ENDPOINTOPTIMIZER = "${BUILDFILES}\\endpoint\\optimizer"
    def WINNITOPTIMIZER = "${ENDPOINTOPTIMIZER}\\package\\winnt"
    def WIN8SUPPORT = "${BUILDFILES}\\endpoint\\win8supportdll"
    def WIN10_X86 = "${ENDPOINTOPTIMIZER}\\epdrv\\win10_x86"
    def WIN10_X64 = "${ENDPOINTOPTIMIZER}\\epdrv\\win10_x64"
    def mvagtdrv_sys_file = "mvagtdrv.sys"
    def buildRoot = "move\\endpoint"
    def broker = "move\\broker"
    def MaXMLx86ServerPath = "move\\endpoint\\optimizer\\package\\winnt\\server\\x86xml"
    def MaXMLx86ClientPath = "move\\endpoint\\optimizer\\package\\winnt\\client\\x86xml"
    def MaXMLx64ClientPath = "move\\endpoint\\optimizer\\package\\winnt\\client\\x64xml"
    def AVAGENT_VISTA32_FILES = [: ]
    def AVAGENT_VISTA64_FILES = [: ]
    def err = null

    //Creating the hashmaps for all the .exe and .dll's for WINNTCOMMON.

    def WINNTCOMMON = [: ]
    WINNTCOMMON.put("mount.exe", "${WINNITOPTIMIZER}\\common")
    WINNTCOMMON.put("checkbinding.exe", "${WINNITOPTIMIZER}\\common")
    WINNTCOMMON.put("eula.rtf", "${WINNITOPTIMIZER}\\common")
    WINNTCOMMON.put("icon32.ico", "${WINNITOPTIMIZER}\\common")
    WINNTCOMMON.put("installericon.ico", "${WINNITOPTIMIZER}\\common")

    def AVSERVER = [: ]
    AVSERVER.put("mvadm.exe", "${WINNITOPTIMIZER}\\AMD64\\Offload_Installer\\staging\\win7")
    AVSERVER.put("mvserver.exe", "${WINNITOPTIMIZER}\\AMD64\\Offload_Installer\\staging\\win7")
    AVSERVER.put("ossvc.map", "${ENDPOINTOPTIMIZER}\\ossvc\\bin\\OBJ_WIN7_AMD64_REL")
    AVSERVER.put("ossvc.pdb", "${ENDPOINTOPTIMIZER}\\ossvc\\bin\\OBJ_WIN7_AMD64_REL")
    AVSERVER.put("move_diagnose.exe", "${ENDPOINTOPTIMIZER}\\move_diagnose_cli\\bin\\OBJ_WIN7_AMD64_REL")

    def AVAGENT_XP32_FILES = [: ]
    AVAGENT_XP32_FILES.put("mvadm.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP32_FILES.put("mvagtsvc.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP32_FILES.put("mvagtdrv.sys", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP32_FILES.put("mvmctraypl.dll", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP32_FILES.put("CreateService.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP32_FILES.put("deleteservice.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP32_FILES.put("helper.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP32_FILES.put("cli.map", "${ENDPOINTOPTIMIZER}\\cli\\bin\\OBJ_WXP_X86_REL")
    AVAGENT_XP32_FILES.put("cli.pdb", "${ENDPOINTOPTIMIZER}\\cli\\bin\\OBJ_WXP_X86_REL")
    AVAGENT_XP32_FILES.put("mvagntpl.map", "${ENDPOINTOPTIMIZER}\\eppl\\bin\\OBJ_WXP_X86_REL")
    AVAGENT_XP32_FILES.put("mvagntpl.pdb", "${ENDPOINTOPTIMIZER}\\eppl\\bin\\OBJ_WXP_X86_REL")
    AVAGENT_XP32_FILES.put("epsvc.map", "${ENDPOINTOPTIMIZER}\\epsvc\\bin\\OBJ_WXP_X86_REL")
    AVAGENT_XP32_FILES.put("epsvc.pdb", "${ENDPOINTOPTIMIZER}\\epsvc\\bin\\OBJ_WXP_X86_REL")
    AVAGENT_XP32_FILES.put("mctray_plugin.map", "${ENDPOINTOPTIMIZER}\\mctray_plugin\\bin\\OBJ_WXP_X86_REL")
    AVAGENT_XP32_FILES.put("mctray_plugin.pdb", "${ENDPOINTOPTIMIZER}\\mctray_plugin\\bin\\OBJ_WXP_X86_REL")

    def AVAGENT_XP64_FILES = [: ]
    AVAGENT_XP64_FILES.put("CreateService.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP64_FILES.put("deleteservice.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP64_FILES.put("mvadm.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP64_FILES.put("mvagtsvc.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP64_FILES.put("mvagtdrv.sys", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP64_FILES.put("mvmctraypl.dll", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\winxp")
    AVAGENT_XP64_FILES.put("cli.map", "${ENDPOINTOPTIMIZER}\\cli\\bin\\OBJ_WNET_AMD64_REL")
    AVAGENT_XP64_FILES.put("cli.pdb", "${ENDPOINTOPTIMIZER}\\cli\\bin\\OBJ_WNET_AMD64_REL")
    AVAGENT_XP64_FILES.put("epdrv.map", "${ENDPOINTOPTIMIZER}\\epdrv\\kmod\\OBJ_WNET_AMD64_REL")
    AVAGENT_XP64_FILES.put("epdrv.pdb", "${ENDPOINTOPTIMIZER}\\epdrv\\kmod\\OBJ_WNET_AMD64_REL")
    AVAGENT_XP64_FILES.put("epsvc.map", "${ENDPOINTOPTIMIZER}\\epsvc\\bin\\OBJ_WNET_AMD64_REL")
    AVAGENT_XP64_FILES.put("epsvc.pdb", "${ENDPOINTOPTIMIZER}\\epsvc\\bin\\OBJ_WNET_AMD64_REL")

    if (params.CONFIGURATION_TYPE == "Debug") {

        AVAGENT_VISTA32_FILES.put("mvadm.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("mvagtsvc.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("mvagtdrv.sys", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("mvmctraypl.dll", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("helper.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("CreateService.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("deleteservice.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("uninstallMPT.exe", "${ENDPOINTOPTIMIZER}\\utils\\uninstallMPT\\bin\\OBJ_WIN7_X86_DBG")
    } else {
        AVAGENT_VISTA32_FILES.put("mvadm.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("mvagtsvc.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("mvagtdrv.sys", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("mvmctraypl.dll", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("helper.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("CreateService.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("deleteservice.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA32_FILES.put("uninstallMPT.exe", "${ENDPOINTOPTIMIZER}\\utils\\uninstallMPT\\bin\\OBJ_WIN7_X86_REL")

    }

    if (params.CONFIGURATION_TYPE == "Debug") {

        AVAGENT_VISTA64_FILES.put("mvadm.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("mvagtsvc.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("mvagtdrv.sys", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("mvmctraypl.dll", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("CreateService.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("deleteservice.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("uninstallMPT.exe", "${ENDPOINTOPTIMIZER}\\utils\\uninstallMPT\\bin\\OBJ_WIN7_X86_DBG")

    } else if (params.CONFIGURATION_TYPE == "Release") {
        AVAGENT_VISTA64_FILES.put("mvadm.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("mvagtsvc.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("mvagtdrv.sys", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("mvmctraypl.dll", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("CreateService.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("deleteservice.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\vista")
        AVAGENT_VISTA64_FILES.put("uninstallMPT.exe", "${ENDPOINTOPTIMIZER}\\utils\\uninstallMPT\\bin\\OBJ_WIN7_X86_REL")
    }


    def AVAGENT_WIN7_FILES_86 = [: ]
    AVAGENT_WIN7_FILES_86.put("mvadm.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_86.put("mvagtsvc.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_86.put("mvagtdrv.sys", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_86.put("mvmctraypl.dll", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_86.put("movecpput.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_86.put("cli.map", "${ENDPOINTOPTIMIZER}\\cli\\bin\\OBJ_WIN7_X86_REL")
    AVAGENT_WIN7_FILES_86.put("cli.pdb", "${ENDPOINTOPTIMIZER}\\cli\\bin\\OBJ_WIN7_X86_REL")
    AVAGENT_WIN7_FILES_86.put("epdrv.map", "${ENDPOINTOPTIMIZER}\\epdrv\\kmod\\OBJ_WIN7_X86_REL")
    AVAGENT_WIN7_FILES_86.put("epdrv.pdb", "${ENDPOINTOPTIMIZER}\\epdrv\\kmod\\OBJ_WIN7_X86_REL")
    AVAGENT_WIN7_FILES_86.put("epsvc.map", "${ENDPOINTOPTIMIZER}\\epsvc\\bin\\OBJ_WIN7_X86_REL")
    AVAGENT_WIN7_FILES_86.put("epsvc.pdb", "${ENDPOINTOPTIMIZER}\\epsvc\\bin\\OBJ_WIN7_X86_REL")

    def AVAGENT_WIN7_FILES_64 = [: ]
    AVAGENT_WIN7_FILES_64.put("mvadm.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_64.put("mvagtsvc.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_64.put("mvagtdrv.sys", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_64.put("mvmctraypl.dll", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_64.put("movecpput.exe", "${WINNITOPTIMIZER}\\AMD64\\Optimizer_Installer\\staging\\win7")
    AVAGENT_WIN7_FILES_64.put("cli.map", "${ENDPOINTOPTIMIZER}\\cli\\bin\\OBJ_WIN7_AMD64_REL")
    AVAGENT_WIN7_FILES_64.put("cli.pdb", "${ENDPOINTOPTIMIZER}\\cli\\bin\\OBJ_WIN7_AMD64_REL")
    AVAGENT_WIN7_FILES_64.put("epdrv.map", "${ENDPOINTOPTIMIZER}\\epdrv\\kmod\\OBJ_WIN7_AMD64_REL")
    AVAGENT_WIN7_FILES_64.put("epdrv.pdb", "${ENDPOINTOPTIMIZER}\\epdrv\\kmod\\OBJ_WIN7_AMD64_REL")
    AVAGENT_WIN7_FILES_64.put("epsvc.map", "${ENDPOINTOPTIMIZER}\\epsvc\\bin\\OBJ_WIN7_AMD64_REL")
    AVAGENT_WIN7_FILES_64.put("epsvc.pdb", "${ENDPOINTOPTIMIZER}\\epsvc\\bin\\OBJ_WIN7_AMD64_REL")


    def AVAGENT32_OBJ_WIN7_X86_REL = [: ]
    AVAGENT32_OBJ_WIN7_X86_REL.put("mvagntpl.pdb", "${ENDPOINTOPTIMIZER}\\eppl\\bin\\OBJ_WIN7_X86_REL")
    AVAGENT32_OBJ_WIN7_X86_REL.put("mvagntpl.dll", "${ENDPOINTOPTIMIZER}\\eppl\\bin\\OBJ_WIN7_X86_REL")
    AVAGENT32_OBJ_WIN7_X86_REL.put("mvagntpl.map", "${ENDPOINTOPTIMIZER}\\eppl\\bin\\OBJ_WIN7_X86_REL")
    AVAGENT32_OBJ_WIN7_X86_REL.put("mctray_plugin.map", "${ENDPOINTOPTIMIZER}\\mctray_plugin\\bin\\OBJ_WIN7_X86_REL")
    AVAGENT32_OBJ_WIN7_X86_REL.put("mctray_plugin.pdb", "${ENDPOINTOPTIMIZER}\\mctray_plugin\\bin\\OBJ_WIN7_X86_REL")

    AVAGENT32_OBJ_WIN7_X86_REL.put("mctray_plugin.dll", "${ENDPOINTOPTIMIZER}\\mctray_plugin\\bin\\OBJ_WIN7_X86_REL")

    AVAGENT32_OBJ_WIN7_X86_REL.put("helper.exe", "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\win7")
    AVAGENT32_OBJ_WIN7_X86_REL.put("MoveVOFFEventParserPlugin.dll", "${ENDPOINTOPTIMIZER}\\eventparser\\bin\\OBJ_WIN7_X86_REL")
    AVAGENT32_OBJ_WIN7_X86_REL.put("MoveVOFFEventParserPlugin.pdb", "${ENDPOINTOPTIMIZER}\\eventparser\\bin\\OBJ_WIN7_X86_REL")


    def UT32_OBJ_WIN7_X86_REL = [: ]
    UT32_OBJ_WIN7_X86_REL.put("ut_targeted_ods.exe", "${BUILDFILES}\\endpoint\\ut\\ut_targeted_ods\\bin\\OBJ_WIN7_X86_REL")
    UT32_OBJ_WIN7_X86_REL.put("osspolicies.exe", "${BUILDFILES}\\endpoint\\ut\\ut_oss_policies\\bin\\OBJ_WIN7_X86_REL")
    UT32_OBJ_WIN7_X86_REL.put("utsvcpolicies.exe", "${BUILDFILES}\\endpoint\\ut\\ut_svc_policies\\bin\\OBJ_WIN7_X86_REL")

    String buildLog = env.BUILD_PARAM_COMPONENT + ".log"
    buildLog = env.WORKSPACE + "/" + buildLog
    buildLog = utils.formatPathForOS(buildLog)

    def job = [: ]

    def version = env.BUILDVERSION.split("\\.")

    // Job Version: Major.Minor.Patch
    job.PROJECT_MAJORVERSION = version[0]
    job.PROJECT_MINORVERSION = version[1]
    job.PROJECT_PATCHVERSION = version[2]

    // vscore version: Major.Minor.Patch.Build.Package



    global()

    /*
    * *************************************************************
        Prebuild Stage
        1. Add GIT dependancy
        2. Add ePO dependancy
        3. Update the version info in extension.properties
        4. Update build.properties
    * *************************************************************
    */

    prebuild() {
        // Checkout source code and dependencies
        println "INFO: Testing from inside of prebuild()."
        // Checkout source code
        println "Checkout source code"
        env.MOVE_BROKER_FILE = "MOVE-AV-MP_SVM_Manager_" + env.BUILDVERSION + "_" + env.ORBIT_BUILD_NUMBER_ONLY + ".zip"
        env.MOVE_SVA_MANAGER_PACKAGE_FILE = "MOVE-AV-MP_SVM_Manager_Pkg." + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER_ONLY + ".zip"
        //Enable the following block of code when the project is migrated to Github

        dir("${BUILDFILES}") {
            buildProfile.addGIT([
                instance: "trellix",
		project: params.PROJECT,
                branch: params.BRANCH_OVERRIDE
            ])
        }

        /*buildProfile.addSVN([
                 project: 'MOVE',
                 branch : params.BRANCH_OVERRIDE,
                 checkoutDir : "move"
         ])*/
        /*
                buildProfile.addSVN([
                        project: 'ENGINE',
                        branch : params.AVENGINE_OVERRIDE,
                        checkoutDir : "avengine"
                ])
          */
        dir("avengine") {
            buildProfile.addGIT([
		instance: "trellix",
                project: "/trellix-products/MOVE-TOOLS",
                branch: "master"
            ])
        }

        println "Download ePO dependencies and create ePO 'installed' location as per eCM"

        //bat 'md epo\\Server\\extensions\\installed\\rs'

        //Creating all the directories Which are related to the epo


buildProfile.addOrbitBuild([
      project         : 'ePO',
      component       : "EPO",
      componentVersion: "5.10.0",
      buildNumber     : params.EPO_OVERRIDE,
      files           : "Object.zip",
      targetLocation  : "ePO",
      useExactMilestone : false
])

utils.unzipFile([
  files: [
    [
      fileName : "ePO\\Object.zip",
      targetDir: "ePO"
    ]
  ]
])

bat "move ePO\\Object\\release ePO\\Release"

/*
        buildProfile.addECM([
            buildOverride: params.VSCORE_OVERRIDE,
            project: 'VSCORE',
            version: '19.1.0',
            buildNumber: '169',
            packageNumber: '4',
            files: [
                ("VSCore*.zip"): "${VSCOREDIR}\\"
            ]
        ])
        utils.unzipFile([
                          files: [
                            [
                              fileName : "${env.WORKSPACE}\\ePO\\Object.zip",
                              targetDir: "${env.WORKSPACE}\\ePO"
                            ]
                          ]
                        ])
*/
       println "Download VSCore content from artifactory"
        buildProfile.addArtifactory([
            files : ["VSCore*.zip"],
            root : "VSCORE-ORBIT-local/VSCORE_22.12.0/b211.5/",
            target : "${VSCOREDIR}\\"
        ])

        //Unzipping all the zip files which have dependencies related to Vscore
        println "Unzip VSCORE dependencies"
        utils.unzipFile(
            [
                files: [
                    [
                        fileName: "${VSCOREDIR}\\VSCore SDK.*.zip",
                        targetDir: "${VSCOREDIR}"
                    ]
                ]
            ]
        )

        //Unzipping all the .zip files and placing them in the same place as the zip files are present.
        println "Unzip EPO dependencies"
      /*  utils.unzipFile(
            [
                files: [
                    [
                        fileName: "${EPOEXTFILES}\\DataChannel\\1.0\\DataChannel.zip",
                        targetDir: "${EPOEXTFILES}\\DataChannel\\1.0\\DataChannel"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\ComputerMgmt\\1.0\\ComputerMgmt.zip",
                        targetDir: "${EPOEXTFILES}\\ComputerMgmt\\1.0\\ComputerMgmt"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\EPOCore\\1.0\\EPOCore.zip",
                        targetDir: "${EPOEXTFILES}\\EPOCore\\1.0\\EPOCore"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\PolicyMgmt\\1.0\\PolicyMgmt.zip",
                        targetDir: "${EPOEXTFILES}\\PolicyMgmt\\1.0\\PolicyMgmt"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\RepositoryMgmt\\1.0\\RepositoryMgmt.zip",
                        targetDir: "${EPOEXTFILES}\\RepositoryMgmt\\1.0\\RepositoryMgmt"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\issue\\1.0\\issue.zip",
                        targetDir: "${EPOEXTFILES}\\issue\\1.0\\issue"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\console\\1.0\\console.zip",
                        targetDir: "${EPOEXTFILES}\\console\\1.0\\console"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\ldap\\1.0\\ldap.zip",
                        targetDir: "${EPOEXTFILES}\\ldap\\1.0\\ldap"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\rs\\1.0\\rs.zip",
                        targetDir: "${EPOEXTFILES}\\rs\\1.0\\rs"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\scheduler\\scheduler.zip",
                        targetDir: "${EPOEXTFILES}\\scheduler\\scheduler"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\Response\\1.0\\response.zip",
                        targetDir: "${EPOEXTFILES}\\Response\\1.0\\response"
                    ],
                    [
                        fileName: "${EPOEXTFILES}\\epo\\Rsd\\rsd.zip",
                        targetDir: "${EPOEXTFILES}\\epo\\Rsd\\rsd"
                    ]
                ]
            ]
        ) */

        println "The Setup is complete"
    }

    compile() {

        set_Environment_variables("${env.WORKSPACE}")

        dir("${BUILDFILES}\\endpoint\\include") {
            utils.searchAndReplace([
                fileToReplace: "ss_defines.h",
                replacementFile: "ss_defines.h",
                input: [_MAJORVER_: job.PROJECT_MAJORVERSION,
                    _MINORVER_: job.PROJECT_MINORVERSION,
                    _SUBMINVER_: job.PROJECT_PATCHVERSION,
                    _BUILDNUM_: env.ORBIT_BUILD_NUMBER_ONLY
                ]
            ])
        }

        println "The build process has started"

        try {
            dir(buildRoot) {
                println "Directory structure:"
                bat 'dir'

                //Taking  care of coverity
                int buildStatus = buildKPIs([
                    buildCommand: "C:\\Tools\\ANT_1.10.17\\bin\\ant.bat -l ${env.WORKSPACE}\\ant.log 2>&1",
                    buildDir: "${env.WORKSPACE}\\move\\endpoint",
                    enableBullseye: params.RUN_BULLSEYE_ON_UBUNTU,
                    enableCoverity: params.RUN_COVERITY_ANALYSIS
                ])
                //String buildCommand = "C:\\Tools\\ANT_1.10.17\\bin\\ant.bat -l ${env.WORKSPACE}\\ant.log 2>&1"
                //utils.silentCmdWithStatus(buildCommand)
            }
        } catch (Exception e) {

            println e
        } finally {
            if (fileExists("${env.WORKSPACE}\\move\\endpoint\\endpointbuildlog.txt")) {
                buildProfile.stashForUpload([includes: "move\\endpoint\\endpointbuildlog.txt"])
            }
            if (fileExists("${env.WORKSPACE}\\move\\endpoint\\endpointbuildlog_x64.txt")) {
                buildProfile.stashForUpload([includes: "move\\endpoint\\endpointbuildlog_x64.txt"])
            }
            if (fileExists("${env.WORKSPACE}\\ant.log")) {
                buildProfile.stashForUpload([includes: "ant.log"])
            }
            buildProfile.uploadToArtifactory()
        }

        //Build the move-mp folder
		buildnode("moveal_ubuntu1804") {
			env.MOVE_BROKER_FILE = "MOVE-AV-MP_SVM_Manager_" + env.BUILDVERSION + "_" + env.ORBIT_BUILD_NUMBER_ONLY + ".zip"
			env.MOVE_SVA_MANAGER_PACKAGE_FILE = "MOVE-AV-MP_SVM_Manager_Pkg." + env.BUILDVERSION + "." + env.ORBIT_BUILD_NUMBER_ONLY + ".zip"

			buildProfile.addGIT([
				  instance: "trellix",
				  project: params.PROJECT,
				  branch : params.BRANCH_OVERRIDE,
				   extensions: [
					[$class: 'SparseCheckoutPaths',  sparseCheckoutPaths:[[$class:'SparseCheckoutPath', path:'broker/']]]
							]

			 ])
			//set_Environment_variables("${env.WORKSPACE}")

			println "The build process has started"

			//Build the move-mp folder

			//Start Building the broker
			println "Changing directory to broker directory"
			//searchandreplace the build.properties.cm to build.properties
			try {

				dir("${env.WORKSPACE}/broker") {
					println "broker directory structure: "
					utils.silentCmdWithStatus("ls -la")
					utils.searchAndReplace([
						fileToReplace: "build.properties.cm",
						replacementFile: "build.properties",
						input: [_MAJORVER_: job.PROJECT_MAJORVERSION,
							_MINORVER_: job.PROJECT_MINORVERSION,
							_PATCHNUM_: job.PROJECT_PATCHVERSION,
							_BUILDNUM_: env.ORBIT_BUILD_NUMBER_ONLY
						]
					])


					int buildStatus = buildKPIs([
						buildCommand: "ant clean dist",
						buildDir: "${env.WORKSPACE}/broker",
						buildLog : "ant_clean_dist.log"

					])
					if (buildStatus == -1) {
						println "The broker build has failed"
					}
					else
					{

						println "Copying the ZIP inside the Release folder"
						utils.silentCmdWithStatus("cp ${env.WORKSPACE}//broker//dist//release//${env.MOVE_BROKER_FILE} ${env.WORKSPACE}//broker//package")

						println "Search and replacing both the xml and the .mcs file"
						dir("${env.WORKSPACE}//broker//package") {

							utils.searchAndReplace([
								fileToReplace: "PkgCatalog.xml",
								replacementFile: "PkgCatalog.xml",
								input: [
									_BUILDNUM_: env.ORBIT_BUILD_NUMBER_ONLY,
									_LICENSESTATUS_: "Licensed"
								]
							])

							utils.searchAndReplace([
								fileToReplace: "SVAMANGR3500-det.mcs",
								replacementFile: "SVAMANGR3500-det.mcs",
								input: [_MAJORVER_: job.PROJECT_MAJORVERSION,
									_MINORVER_: job.PROJECT_MINORVERSION,
									_PATCHNUM_: job.PROJECT_PATCHVERSION,
									_BUILDNUM_: env.ORBIT_BUILD_NUMBER_ONLY
								]
							])
						}

						println "EPO signing the files"
						dir("${env.WORKSPACE}/broker/package/"){
    						    signing.epoSign46([
    							signType: "autopackage",
    							fileToEncrypt: ".mcs",
    							xmlName: "PkgCatalog.xml"
    						])
						}

						println "Creating package zip and Stashing broker build zip and package zip in Linux."
						dir("${env.WORKSPACE}//broker//package") {
							utils.createZip([
								fileName: "${MOVE_SVA_MANAGER_PACKAGE_FILE}",
								input: "*"
							])
						    sh "ls"
						    log.info(env.MOVE_BROKER_FILE)
							log.info(env.MOVE_SVA_MANAGER_PACKAGE_FILE)
						    stash(includes:"${env.MOVE_BROKER_FILE}" , name:"MOVE_BROKER_FILE")
							stash(includes:"${env.MOVE_SVA_MANAGER_PACKAGE_FILE}" , name:"MOVE_SVA_MANAGER_PACKAGE_FILE")

						}

						println "Stashing has been done."

					}
				}

			} catch (Exception e) {
				println "An error has occured while compiling broker code."
				println e
			} finally {
				buildProfile.uploadToArtifactory()
				println "Finally called"
			}
		}

		println "Unstashing stashed file in Windows Artifactory directory."
		dir("Artifactory\\Object\\${params.CONFIGURATION_TYPE}")
		{
			unstash 'MOVE_BROKER_FILE'
			unstash 'MOVE_SVA_MANAGER_PACKAGE_FILE'
		}


        def regexpath = "${BUILDFILES}\\endpoint\\3rdPartyLibraries\\boost_1_82_0\\libs\\regex"

    }

    prepackage() {
        println "Start signing all the files"

        signing.digitalSignSHA256([
            files: [
                "${WINNITOPTIMIZER}\\X86\\Optimizer_Installer\\staging\\vista\\mvagtdrv.sys"
            ]
        ])

        println "INFO: Testing from inside of delivery()."
        println "Artifactory upload"

        dir("Artifactory") {
            println "Stashing the object folder"
            buildProfile.stashForUpload([includes: "**"])
        }

    }

    delivery() {
        buildProfile.uploadToArtifactory()
        buildProfile.publishBuildInfo()
    }
}
