buildProfile = new org.mcafee.orbitbuild()
env.EMAILONLYONFAILURE = 'true'
env.ORBIT_TEST_JOB = 'true' // TODO: Remove in production job
env.skipECM = true
env.BUILDVERSION = "1.0.0"
properties([
        parameters([
                choice(
                    choices: ["develop"],
                        description: 'Git branch for building all components',
                        name: 'gitBranch'
                ),
                string(
                        value: "",
                        description: 'NodeName to retrieve tools (format: mlos3_latest,w2k16-latest-orbit,w2k22-orbit)',
                        name: 'nodeList'
                )
        ])
])
def nodeList = [
    'w2k16_stable','linux-centos6-orbit', 'osx11p65-x12-skyhigh-orbit', 'w10_echelon_latest',
    'linux-centos9x64-orbit-image-builder',
    'w2k16_latest_bfa', 'w2k16-ovf-orbit',
    'w2k16-ens-orbit', 'w2k16-dlp-orbit', 'w2k22-docker-orbit',
    'w2k22-orbit', 'w2k16-base-orbit', 'w2k16-unifiedendpoint-orbit',
    // 'osx12p66-x14-trellix-orbit', 'osx12p66-x14-trellix-skyhigh-orbit',
    // 'osx12p66-x14-unifiedendpoint-orbit', 'osx12p5-x13-orbit',
    // 'osx11p65-x12-skyhigh-orbit','osx11p65-x12-orbit', 'osx11p52-x11-orbit', 'mlos3_latest',
    // 'debian9_latest', 'centos7_latest', 'ubuntu1804_latest',
    // 'rhel81_latest', 'linux-mlos3-orbit', 'linux-RHELS9x64-orbit-image-builder',
    // 'amazon_linux2', 'amazon_linux2023', 'debian10', 'debian11',
    // 'oel6', 'ole7.9_latest', 'rhel7.9', 'rhel72', 'rhel76', 'rhel80',
    // 'rhel9', 'ubuntu1404', 'ubuntu1604', 'ubuntu2204', 'linux-centos6-orbit',
    // 'ubuntu2004', 'linux-centos9x64-orbit-image-builder', 'sles12', 'sles15'
]
if (params.nodeList){
    nodeList=(params.nodeList).split(',').collect { it.trim() }
}
println nodeList 
env.DEBUGLEVEL = params.debugLevel
def triggerTest(nodeName){
    node(nodeName){
    prebuild(){
         buildProfile.addGIT([
                    instance: "trellix",
                    project: "trellix-utilities/orbit-validation.git",
                    branch : "master",
                ])
       def pythonScriptPath = "Tool_Collection/get_version_data.py" // Adjust path as needed

try {
   status=utils.silentCmdWithStatus("python ${pythonScriptPath}")
   if (status==0)
        print "Right"
   else 
        throw Exception("Not working")
} catch (IOException e) {
    println "Error executing Python script: ${e.message}"
}

    } 

    delivery{
        buildProfile.stashForUpload([includes: "report.html", artifactType: "Build",target:nodeName])
        buildProfile.stashForUpload([includes: "summary.yaml", artifactType: "Build",target:nodeName])
        buildProfile.uploadToArtifactory()
        
    }  
}
}

node("mlos3_latest"){
    prebuild(){
    nodeList.each { nodeName ->
    triggerTest(nodeName)
}
buildProfile.publishBuildInfo()
   }

}
