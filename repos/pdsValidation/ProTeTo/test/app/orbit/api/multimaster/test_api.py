__copyright__ = "Copyright 2020, McAfee"
__author__ = "Munichandra_Yadam@Mcafee.com"

from lib.orbit.api.services import OrbitApi
from utils.logger import Log
from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred
from lib.radar.api.services import RadarApi
from lib.radar.api.endpoints.coverity_endpoint import CoverityEndpoint
from lib.radar.portal.portal import RadarPortal
from test.app.radar.config.get_radar_cred import RadarCred
from lib.radar.portal.product_details import ProductDetails
import os
from time import sleep
from jenkins import Jenkins
from test.app.orbit.api.multimaster.test_api_config import jenkins_server_url, is_latest_version, \
     env_list, env_job, pipelinestart, pipelineend, jenkins_labels, label_job, console_string,  \
    label_provision_job, docker_mount_job, docker_mount_list, service_tests_job, BandP_job, b_types, kill_job, \
    build_triiger_git_job, hook_job, cred_job, build_with_tools, radar_url, product_name, component_name, \
    component_version, environment


def validate_global_evn(orbit_api_obj):
    orbit_api_obj.trigger_jenkins_job(env_job)
    sleep(30)
    build_number = orbit_api_obj.get_build_number(env_job)
    job_console = orbit_api_obj.get_jenkins_job_console(env_job, build_number)
    env_output = job_console.split(pipelinestart)[1].split(pipelineend)[0]
    for i in env_list:
        if i not in env_output:
            Log.info("Jenkins global env variable %s validation is not successful" % (str(i)))


def validate_linux_labels(orbit_api_obj):
    orbit_api_obj.trigger_jenkins_job(label_job)
    sleep(60)
    build_number = orbit_api_obj.get_build_number(label_job)
    job_console = orbit_api_obj.get_jenkins_job_console(label_job, build_number)
    label_output = job_console.split(console_string)[1].split(console_string)[0]
    for i in jenkins_labels:
        if i not in label_output:
            Log.info("Jenkins label %s missing from Jenkins configuration" % (str(i)))

def docker_mount_validation(orbit_api_obj):
    orbit_api_obj.trigger_jenkins_job(docker_mount_job)
    sleep(60)
    build_number = orbit_api_obj.get_build_number(docker_mount_job)
    job_console = orbit_api_obj.get_jenkins_job_console(docker_mount_job, build_number)
    for i in docker_mount_list:
        if i not in job_console:
            Log.info("Mount point ##### %s ###### is missing from docker configuration" % (str(i)))

def basic_tool_validation(orbit_api_obj):
    orbit_api_obj.trigger_jenkins_job(docker_mount_job)
    sleep(60)
    build_number = orbit_api_obj.get_build_number(docker_mount_job)
    job_console = orbit_api_obj.get_jenkins_job_console(docker_mount_job, build_number)
    for i in docker_mount_list:
        if i not in job_console:
            Log.info("Basic tools validation ##### %s ###### is failed" % (str(i)))


def validate_linux_label_provisioning(orbit_api_obj):
    orbit_api_obj.trigger_jenkins_job(label_provision_job)
    sleep(900)
    build_number = orbit_api_obj.get_build_number(label_provision_job)
    job_console = orbit_api_obj.get_jenkins_job_console(label_provision_job, build_number)
    for i in job_console.split('\n'):
        if "Failed in branch" in i:
            mylabel = i.split()
            Log.info("Linux label provision to fail %s" % (str(mylabel[-1])))


def validate_services_tests(orbit_api_obj):
    orbit_api_obj.trigger_jenkins_job(service_tests_job)
    sleep(1800)
    build_number = orbit_api_obj.get_build_number(service_tests_job)
    job_console = orbit_api_obj.get_jenkins_job_console(service_tests_job, build_number)
    for i in job_console.split('\n'):
        if "Failed to connect" in i:
            myservice = i.split()
            Log.info("Service tests failed for %s" % (str(myservice[-5])))

def validate_build_and_package_builds(orbit_api_obj):
    b_numer = []
    b_numerf = []
    verify = 1.0
    for i in b_types:
        if i == "Package":
            build_number = orbit_api_obj.get_build_number(BandP_job)
            orbit_build_number = orbit_api_obj.get_build_info(BandP_job, build_number)['displayName']
            orbit_api_obj.trigger_jenkins_job_with_params(BandP_job, i, orbit_build_number)
            sleep(360)
            build_number = orbit_api_obj.get_build_number(BandP_job)
            orbit_build_number = orbit_api_obj.get_build_info(BandP_job, build_number)['displayName']
            b_numer.append(orbit_build_number)

        else:
            orbit_api_obj.trigger_jenkins_job_with_params(BandP_job, i)
            sleep(360)
            build_number = orbit_api_obj.get_build_number(BandP_job)
            orbit_build_number = orbit_api_obj.get_build_info(BandP_job, build_number)['displayName']
            b_numer.append(orbit_build_number)
    for i in b_numer:
        b_numerf.append(float(i))
    test_val = (b_numerf[1] - b_numerf[0]) + (b_numerf[-1] - b_numerf[-2])
    if test_val == verify:
        Log.info(" -------- Different types of builds validation is successful --------")
    else:
        Log.info(" --------- Different types of builds validation is not successful --------")

def kill_jenkins_job(orbit_api_obj):
    orbit_api_obj.trigger_jenkins_job(kill_job)
    sleep(70)
    Log.info("--------- Killing jenkins job --------")
    orbit_api_obj.stop_my_jenkins_job(kill_job)

def validate_build_trigger_git_change(orbit_api_obj):
    test = orbit_api_obj.get_build_number(hook_job)
    orbit_api_obj.trigger_jenkins_job(build_triiger_git_job)
    sleep(130)
    test1 = orbit_api_obj.get_build_number(hook_job)
    if test < test1:
        Log.info("Build trigger validation is successful")
    else:
        Log.info("Build trigger validation is not successful")

def add_jenkins_creds(orbit_api_obj):
    Log.info(" ------ Adding new credentilas to jenkins ------")
    orbit_api_obj.trigger_jenkins_job(cred_job)
    sleep(10)

def build_with_tools_p_b_c(orbit_api_obj):
    Log.info(" ------ Run build with coveriyt, bullseye, protex ------")
    orbit_api_obj.trigger_jenkins_job(build_with_tools)
    sleep(10)




if __name__ == '__main__':
    user_name, user_pass = OrbitPortalCred.get_cred()
    os.environ.setdefault("PYTHONHTTPSVERIFY", "0")
    orbit_api_obj = OrbitApi(user_name, user_pass, environment, jenkins_server_url)
    sleep(3)
    validate_global_evn(orbit_api_obj)
    validate_linux_labels(orbit_api_obj)
    add_jenkins_creds(orbit_api_obj)
    validate_linux_label_provisioning(orbit_api_obj)
    validate_services_tests(orbit_api_obj) - issue
    docker_mount_validation(orbit_api_obj)
    basic_tool_validation(orbit_api_obj)
    validate_build_trigger_git_change(orbit_api_obj)
    kill_jenkins_job(orbit_api_obj)
    validate_build_and_package_builds(orbit_api_obj)
    build_with_tools_p_b_c(orbit_api_obj)
    #create_new_label_on_jenkins(orbit_portal_obj)

    username, password = RadarCred.get_cred()
    radar_portal_obj = RadarPortal(username, password)
    sleep(5)
    build_details = radar_portal_obj.get_latest_build_details(product_name, component_name, component_version)
    build_record_id = build_details['build_record_id']
    radar_api_obj = RadarApi(username, password)
    sleep(5)
    protex_data = radar_api_obj.get_protex_record(build_record_id)
    Log.info(protex_data['response'])
    coverity_data = radar_api_obj.get_coverity_record(build_record_id)
    Log.info(coverity_data['response'])
    bullseye_data = radar_api_obj.get_bullseye_record(build_record_id)
    Log.info(bullseye_data['response'])
