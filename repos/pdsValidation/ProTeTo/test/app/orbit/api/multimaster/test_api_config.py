jenkins_server_url = "https://jenkins-qa.orbit.corp.entsec.com/"
environment = "staging"
is_latest_version = False
jenkins_project = "Muni-Testing"
jenkins_project_version = "NA"
jenkins_component = "orbit1"
jenkins_job = "test-env"
env_list = ["ARTIFACTORY_URL:https://artifactory-lvs-stg.corpzone.internalzone.com/artifactory", "DEBUGLEVEL:4",
            "defaultRadarURLBase:http://radar.qa.corp.mcafee.com", "DISABLECOVERITY:false",
            "ENABLE_SUBMISSION_TO_RADAR:true", "ORBIT_BUILD_ENV:staging", "ORBIT_BUILD_ENV_OC:QA", "skipECM:true",
            "SOAK_PROVISIONING:false", "SUBMIT_TO_QA_RADAR:true"]
env_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/test-jenkins-global-env-vars"
pipelinestart = "[Pipeline] echo"
pipelineend = "[Pipeline]"
label_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/get-labels"
cred_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/jenkins-creds"
label_provision_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/provision-labels"
jenkins_labels = ["OrbitBuildNode", "centos6", "centos6_ORST-1224", "centos6_latest", "centos6_stable", "centos7",
                  "centos7_latest", "centos7_stable", "centos8, debian7", "debian7_latest", "debian7_stable",
                  "debian8, debian8_latest", "debian8_stable, debian9", "debian9_latest", "debian9_stable",
                  "golang-latest", "gsds_centos8_latest", "mlos2", "mlos2_dxl_latest", "mlos2_latest", "mlos2_ma_latest",
                  "mlos2_perinola_latest", "mlos2_stable", "mlos3", "mlos3_latest", "mlos3_protex", "mlos3_stable",
                  "mvisiondlp_docker", "orbit_cm", "orbit_cm_avscan", "orbit_cm_critical", "orbit_cm_critical||orbit_cm_latest||orbit_cm",
                  "orbit_cm_latest", "orbit_cm_latest_avscan||orbit_cm_avscan", "orbit_docker", "orbitbuildnode_cm_latest||OrbitBuildNode",
                  "radar-uploader", "ubuntu12", "ubuntu1204_latest", "ubuntu1204_stable", "ubuntu1240", "ubuntu12_ens_latest",
                  "ubuntu12_latest", "ubuntu12_ma_latest", "ubuntu12_stable", "ubuntu13", "ubuntu1304_latest", "ubuntu1304_stable",
                  "ubuntu1340", "ubuntu13_latest", "ubuntu13_stable", "ubuntu14", "ubuntu1404", "ubuntu1404_latest", "ubuntu1404_stable",
                  "ubuntu14_latest", "ubuntu14_stable", "ubuntu16", "ubuntu1604", "ubuntu1604_latest", "ubuntu1604_stable", "ubuntu16_latest",
                  "ubuntu16_moveal_stable", "ubuntu16_stable", "ubuntu18", "ubuntu1804", "ubuntu1804_latest", "ubuntu1804_stable", "ubuntu18_latest",
                  "ubuntu18_stable"]

docker_mount_list = ["coverity", "uvscan", "BullseyeCoverage", "java version", "1.8.0_131", "git version", "cmake version", "gcc (GCC)", "Groovy Version:",
                     "GNU Wget", "curl 7.29.0", "git-lfs/2.4.2"]

console_string = "Testing labels:"
label_provision_string = "Cancelling nested steps due to timeout"
label_provision_string1  = "{suppressed"
docker_mount_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/docker-mount"
job_env = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/job_with_params"
service_tests_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/service-tests"
BandP_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/BandP"
b_types = ["BuildAndPackage", "Build", "Package"]
kill_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/kill-job"
build_triiger_git_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/git-job"
hook_job = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/hook-test1"
build_with_tools = "McAfee/Corporate_Products/Muni-Testing/NA/orbit1/build-along-with-tools"
radar_url = "https://radar.qa.corp.mcafee.com/"
product_name = "Muni-Testing"
component_name = "orbit1"
component_version = "1.0.0"
