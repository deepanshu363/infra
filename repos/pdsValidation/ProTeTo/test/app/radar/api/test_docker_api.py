__copyright__ = "Copyright 2023, Trellix"
__author__ = "deepanshu.aggawal@trellix.com"

from lib.radar.api.services import RadarApi
from time import sleep
from jenkinsapi.jenkins import Jenkins
from jenkinsapi.build import Build
from jenkinsapi.queue import QueueItem
from lib.orbit.api.services import OrbitApi
from test.app.radar.api.input_config.docker_endpoint_test_config import jenkins_server_url, job_name
from test.app.radar.config.get_radar_cred import RadarCred
from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred
from utils.test_result import TestResults
from utils.logger import Log
import json
import os
dir_path = os.path.dirname(os.path.realpath(__file__))


def create_docker_image():

    create_image_json = dir_path + '\\request_json\\post_create_docker_image.json'
    create_image_test_id = test_result_obj.add_test_case("Create Docker Image")
    create_image_json_response = radarPortalObj.post_create_docker_image(
        create_image_json)
    
    if create_image_json_response['status_code'] == 200:
        test_result_obj.update_test_case_status(
            create_image_test_id, status="Pass")
    else:
        test_result_obj.update_test_case_status(
            create_image_test_id, status="Fail")

    update_image_json_dict = create_image_json_response['response']
    update_image_json_dict['Labels'] = "Testing-mlos3-custom"
    update_image_json_dict['Image'] = "orbit-slave/mlos3:v1.0.0"

    update_image_json = dir_path + '\\request_json\\post_update_docker_image.json'
    with open(update_image_json, 'w') as f:
        json.dump(update_image_json_dict, f)

    update_image_test_id = test_result_obj.add_test_case("Update Docker Image")
    update_image_json_response = radarPortalObj.post_update_docker_image(
        update_image_json)

    if update_image_json_response['status_code'] == 200:
        test_result_obj.update_test_case_status(
            update_image_test_id, status="Pass")
    else:
        test_result_obj.update_test_case_status(
            update_image_test_id, status="Fail")

    radarPortalObj.post_reconfigure_server({"ProductId": 365})
    Log.info(
        '------Sleeping for 40 seconds so that server can reconfigure properly-----')
    sleep(40)

    return update_image_json_dict


def run_jenkins_jobs(update_image_json_dict):
    username, password = OrbitPortalCred.get_cred()
    jenkins = OrbitApi(url='https://jenkins-qa.orbit.corp.entsec.com',
                       username=username, password=password, productname='proteto')

    build_result = jenkins.trigger_jenkins_job('ProTeTo/GeneralTesting/BasicAnyNodeTest', wait=True, params_dict={
        "buildNodeLabel": f"{update_image_json_dict['Labels']}"})

    id = test_result_obj.add_test_case("Run jenkins job")

    if (build_result == 'SUCCESS'):
        Log.info('------Build successful with custom docker image-----')
        test_result_obj.update_test_case_status(id, status="Pass")

    else:
        Log.info('------Build failed with custom docker image-----')
        test_result_obj.update_test_case_status(id, status="Fail")


def delete_docker_image(update_image_json_dict):

    delete_image_json = dir_path + '\\request_json\\post_delete_docker_image.json'

    with open(delete_image_json, 'w') as f:
        json.dump(update_image_json_dict, f)

    delete_image_test_id = test_result_obj.add_test_case("Delete Docker Image")
    delete_image_json_response = radarPortalObj.post_delete_docker_image(
        delete_image_json)
    if delete_image_json_response['status_code'] == 200:
        test_result_obj.update_test_case_status(
            delete_image_test_id, status="Pass")
    else:
        test_result_obj.update_test_case_status(
            delete_image_test_id, status="Fail")


if __name__ == "__main__":
    username, password = RadarCred.get_cred()
    radarPortalObj = RadarApi(username, password)
    test_result_obj = TestResults(test_suite_name='Orbit Docker Testing')
    update_image_json_dict = create_docker_image()
    run_jenkins_jobs(update_image_json_dict)
    delete_docker_image(update_image_json_dict)
    test_result_obj.save_test_results(publish=True)
