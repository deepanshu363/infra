__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

import argparse
from test.get_creds_cda_admin_db import get_cda_admin_and_db_read_only_creds
from utils.logger import Log
from lib.cda.api.services import CdaApi
from datetime import datetime, timedelta
from test.app.cda.api_tests.free_leases_config import config_id, hour_range, minutes_range, remove_all, author_name, \
    remove_by_author_name, remove_by_timestamp, free_up_leases, remove_by_time_range, start_range, end_range, \
    cda_environment
from utils.proteto_exception import ProtetoException
from time import sleep


class FreeLeaseForConfig:
    """
    This Class can be used to get the leases for a given config Id and remove them on basis of several criteria(s)
    which includes removal of leases on the basis of:
        remove_all:             Removes all leases without any criteria
        remove_by_author_name:  Removes all leases triggered by a particular author. This filter needs full username in
                                format: domainName\\UserName. Example: corpzone\\mmishra
        remove_by_timestamp:    Remove all leases by timestamp which falls between current time and current time minus
                                hours, minutes provided.
        remove_by_time_range:   Removes the leases which falls under given time range of start and end time.
    Either of one filter needs to set to True.
    Please refer to config file for more details and setting up theses filter(s)
    """

    def __init__(self, environment='Staging'):
        username, password = get_cda_admin_and_db_read_only_creds.get_jms_admin_cred()
        self.username = username
        self.password = password
        self.environment = environment
        self.api_object = None
        self.log_file = "freed_up_leases.log"

    def setup(self):
        Log.info("-- setup() --")
        try:
            Log.info("Working on specified environment: {}".format(self.environment))
            self.api_object = CdaApi(self.username, self.password, environment=self.environment)
            return 0
        except Exception as err:
            Log.error("Exception occurred in Setup. {}".format(err))
            return ProtetoException("Exception occurred in Setup. {}".format(err))

    def fetch_leases_for_config(self):
        Log.info("-- fetch_leases_for_config() --")
        # Get Leases List for a provided configId
        leases_to_be_deleted = []
        configs = config_id
        if cli_args.config_Id is not None:
            configs = cli_args.config_Id
        for config in range(0, len(configs)):
            Log.debug("Working on configId: {}".format(configs[config]))
            leases_list = self.api_object.get_lease_list(configs[config])
            Log.info(leases_list['response']['Content'])
            Log.info("Total Leases Found for config id {0}: {1}".
                     format(configs[config], len(leases_list['response']['Content'])))
            for i in range(0, len(leases_list['response']['Content'])):
                if leases_list['response']['Content'][i]['status'] == "Running":
                    continue
                lease_guid = leases_list['response']['Content'][i]['jmsID']
                if remove_by_timestamp:
                    current_time = datetime.now()
                    timestamp = leases_list['response']['Content'][i]['Created']
                    timestamp = timestamp.replace("/Date(", "").replace(")/", "")
                    created_time = datetime.fromtimestamp(float(timestamp) / 1000).strftime("%d%m%Y%H%M")
                    time_to_be_compared = (current_time - timedelta(hours=hour_range, minutes=minutes_range)).strftime(
                        "%d%m%Y%H%M")

                    if created_time >= time_to_be_compared:
                        leases_to_be_deleted.append(lease_guid)

                elif remove_by_author_name:
                    if author_name is not None:
                        lease_requestor = leases_list['response']['Content'][i]['leaseRequestor']['FullUserName']
                        if author_name == lease_requestor:
                            leases_to_be_deleted.append(lease_guid)
                        else:
                            Log.debug("No active lease(s) found against the name of User: {0}".format(author_name))
                            exit(1)

                    else:
                        Log.fatal("Remove by Author Name filter is set to True.")
                        return ProtetoException("Please provide Full Username along with domain separated by \"\\\\\" "
                                                "name in the config file")
                elif remove_all:
                    leases_to_be_deleted.append(lease_guid)
                elif remove_by_time_range:
                    if start_range > end_range:
                        Log.fatal("Timerange filter is set to True")
                        return ProtetoException("Start_range in config file should be initial time and end_range should"
                                                " be final time for search criteria, please check and update free_leases_config.py "
                                                "accordingly")
                    lease_timestamp = leases_list['response']['Content'][i]['Created']
                    lease_timestamp = lease_timestamp.replace("/Date(", "").replace(")/", "")
                    created_time = datetime.fromtimestamp(float(lease_timestamp) / 1000).strftime("%d-%m-%Y %H:%M")
                    if end_range >= created_time >= start_range:
                        leases_to_be_deleted.append(lease_guid)
        return leases_to_be_deleted

    def free_leases(self, lease_guid_list):
        try:
            Log.info("-- free_leases() --")
            for i in range(0, len(lease_guid_list)):
                free_lease_response = self.api_object.free_lease(lease_guid_list[i])
                if isinstance(free_lease_response, (ProtetoException, int)) or not free_lease_response['status']:
                    return ProtetoException(free_lease_response)
                self.write_to_file(data="Free Lease API Response: \n")
                self.write_to_file(data=free_lease_response)
                sleep(10)
        except Exception as err:
            return ProtetoException("Error while calling free_lease API. {}".format(err))

    def write_to_file(self, data=None, add_separator=False):
        file_to_write = open(self.log_file, "a+")
        if data is not None:
            file_to_write.write(str(data))
            file_to_write.write("\n")
        if add_separator:
            file_to_write.write("--" * 100)
            file_to_write.write("\n\n")
        file_to_write.close()

    def teardown(self):
        Log.info("-- teardown() --")
        try:
            if self.api_object is not None:
                self.api_object.get_http_connection().close()
        except Exception as err:
            Log.error("Exception while closing the CDA API Connection. {}".format(err))


def parse_cli_data():
    parser = argparse.ArgumentParser(description="Free Leases Input(s)")
    parser.add_argument("-c", "--config_Id", nargs="+", required=False, type=int,
                        help="Config Id for which the leases needs to be found and removed. "
                             "Multiple(Space-separated) Config IDs are allowed. Example: -c 1 2 3")
    parser.add_argument("-e", "--env", required=False, help="CDA Environment")
    input_data = parser.parse_args()
    return input_data


def main(args):
    cda_env = args.env if args.env is not None else cda_environment
    main_obj = FreeLeaseForConfig(environment=cda_env)
    main_obj.setup()
    guid_list = main_obj.fetch_leases_for_config()
    if guid_list is not None and not isinstance(guid_list, ProtetoException):
        Log.debug("Leases that will removed: Count :=> {0}\n {1}".format(len(guid_list), guid_list))
    if free_up_leases:
        Log.debug("Freeing up all the leases...")
        main_obj.free_leases(guid_list)
    main_obj.teardown()


if __name__ == '__main__':
    filter_list = [remove_all, remove_by_author_name, remove_by_timestamp, remove_by_time_range]
    if filter_list.count(True) > 1 or filter_list.count(True) < 1:
        Log.error("AT LEAST ONE and ONLY ONE remove filter can be true, please set either of one to True in the "
                  "config file!")
        exit(1)
    cli_args = parse_cli_data()
    main(cli_args)
