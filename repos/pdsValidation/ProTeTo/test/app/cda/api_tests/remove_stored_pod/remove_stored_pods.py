__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

import json
import argparse
from time import sleep

from lib.cda.api.services import CdaApi
from utils.logger import Log
from utils.http_connection import HttpConnection
from utils.proteto_exception import ProtetoException
from test.cda_portal_cred import CdaPortalCred
from test.app.cda.api_tests.remove_stored_pod.remove_stored_pods_config import cda_environment, configs


class RemoveStoredPods:
    def __init__(self, environment="staging"):
        username, password = CdaPortalCred.get_cred()
        self.api_object = CdaApi(username, password, environment=environment)

        Log.info("Working on environment: {0}".format(environment))
        self.rm_url = 'http://cdaappstage001.beaeng.mfeeng.org:9096/RM/v1.0'
        if environment.lower() == "production":
            self.rm_url = 'http://cdaappprod001.beaeng.mfeeng.org:9096/RM/v1.0'
        self.get_stored_pod_url = '/PODReuse/Config/{0}/pods'
        self.release_stored_pod_url = '/PODReuse/Config/{0}/pods/{1}'
        self.rm_proxy = {'http': None, 'https': None}
        self.conn_obj = HttpConnection(endpoint=self.rm_url, proxy_dict=self.rm_proxy)
        self.configs_list = []

    def get_stored_pods(self, config_id, guids_only=False):
        try:
            return_response = self.api_object.get_config(config=config_id)
            if isinstance(return_response, (ProtetoException, int)):
                raise ProtetoException(return_response)
            if "- hotspare -" not in return_response['response']['Config']['Name'].lower() and \
                    return_response['response']['Config']['podType'] == 'ORBIT_NODE':
                Log.fatal("Provided config id is not a Orbit Hotspare, exiting.....")
                exit(1)
            Log.debug("Config Name and Pod Type is Verified, it's a hotspare config and pod type is ORBIT_NODE")
            response = self.conn_obj.get(url=self.get_stored_pod_url.format(config_id))
            if response.status_code != 200:
                raise ProtetoException('Fetching Stored POD Failed.')
            else:
                Log.info("Successfully executed Get Stored POD(s) Query")
                sleep(3)
                if guids_only:
                    guids_list = []
                    json_response = json.loads(response.text)
                    for i in range(len(json_response)):
                        guids_list.append(json_response[i]['Guid'])
                    return guids_list
                return response
        except Exception as err:
            Log.error("Exception while Fetching the Stored POD of {0}. {1}".format(config_id, err))

    def remove_stored_pods(self, config_id, guids_list):
        try:
            Log.debug("Will be removing {0} Stored Pods for config {1}".format(len(guids_list), config_id))
            Log.debug("GUIDS are: {0}".format(guids_list))
            for guid in guids_list:
                response = self.conn_obj.delete(url=self.release_stored_pod_url.format(config_id, guid))
                if response.status_code != 200:
                    raise ProtetoException('Release of Stored POD Failed.')
                else:
                    Log.info("Stored POD with Job Guid {} is released..!".format(guid))
                    sleep(3)
        except Exception as err:
            Log.error("Exception while Releasing the Stored POD of {0}. {1}".format(config_id, err))

    def teardown(self):
        if self.conn_obj is not None:
            self.conn_obj.close()
        if self.api_object is not None:
            self.api_object.close()


def parse_cli_data():
    parser = argparse.ArgumentParser(description="Free Leases Input(s)")
    parser.add_argument("-c", "--config_Name", nargs="+", required=False, type=str,
                        help="Config Name for which the stored pods needs to be found and removed. "
                             "Multiple(Space-separated) Config IDs are allowed. Example: -c w2k8-orbit "
                             "osx10p15-x10-orbit centos7-orbit")
    parser.add_argument("-e", "--env", required=False, help="CDA Environment")
    input_data = parser.parse_args()
    return input_data


def main(args):
    cda_env = args.env if args.env is not None else cda_environment
    main_obj = RemoveStoredPods(environment=cda_env.lower())

    config_id_list = []
    for key, value in configs.items():
        config_id_list.append(value)
    config_id_list.sort()
    if args.config_Name is not None:
        for item in args.config_Name:
            found = False
            for key, value in configs.items():
                if key.endswith(item):
                    main_obj.configs_list.append(value)
                    found = True
            if not found:
                Log.warn("Provided config name: {0} is not found in supported Orbit Nodes List. "
                         "Assuming that hotspare is not needed for this config, skipping hotspare cleanup..."
                         .format(item))
    else:
        main_obj.configs_list = config_id_list

    if len(main_obj.configs_list) > 0:
        for config in main_obj.configs_list:
            Log.step("Fetching and Removing Stored Pods for Config: {0}".format(config))
            guids = main_obj.get_stored_pods(config_id=config, guids_only=True)
            if len(guids) > 0:
                main_obj.remove_stored_pods(config, guids)
            else:
                Log.info("No Stored Pods found for the config if: {0}, skipping..... ".format(config))

    main_obj.teardown()


if __name__ == '__main__':
    cli_args = parse_cli_data()
    main(cli_args)
