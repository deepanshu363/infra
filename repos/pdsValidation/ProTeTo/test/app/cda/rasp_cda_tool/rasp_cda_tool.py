__copyright__ = 'Copyright 2020, McAfee'
__author__ = 'Shravan_bommu@mcafee.com'

from datetime import datetime, date
from time import sleep, time
import requests
from requests.adapters import HTTPAdapter
import csv
import os
import argparse

from test.app.cda.rasp_cda_tool.config import *
from test.get_creds_cda_admin_db import get_cda_admin_and_db_read_only_creds
from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_thread import ProtetoThread
from lib.cda.api.services import CdaApi
from utils.proteto_exception import ProtetoException
from utils.database import DataBase
from test.app.cda.rasp_cda_tool.wait_for_jms_workers_to_be_ready import wait_for_jms_workers_to_be_ready


class CDAReplayTool:
    """
    CDA Replay tool used to Get Config details from DB using read-only access and filter the duplicates and remove
    MVision,cda upgrade input config list before submitting the lease phase.
    RUN the EMPTY_TEST suite and monitor the lease, generate a detailed report in CSV file to load to Splunk.
    """
    def __init__(self, input_data):
        """
        Args:
            input_data(obj: interval, load, cap_to_run, cap_to_run, start_time and end_time
        """
        Log.info("CDAReplayTool")
        self.interval = input_data.interval
        self.load = input_data.load
        self.cap_to_number_of_leases = input_data.cap_to_number_of_leases
        self.target_jqm_workers = input_data.target_jqm_workers
        self.from_date_time = input_data.from_date_time
        self.to_date_time = input_data.to_date_time
        self.today_date = date.today()
        Log.info("Test Input data is ")
        Log.info("interval: {0}, load: {1}, cap_to_number_of_leases: {2}, target_jqm_workers: {3}, from_date_time: {4},"
                 "to_date_time: {5}".format(self.interval, self.load, self.cap_to_number_of_leases,
                                            self.target_jqm_workers, self.from_date_time,
                                            self.to_date_time))
        try:
            db_username, db_password = get_cda_admin_and_db_read_only_creds.get_cda_sql_db_readonly_cred()
            jms_admin_username, jms_admin_password = get_cda_admin_and_db_read_only_creds.get_jms_admin_cred()
            self.result_object = TestResults(test_suite_name='Replay Test {}'.format(date.today()))
            self.api_object = CdaApi(jms_admin_username, jms_admin_password)
            self.prod_api_object = CdaApi(username=jms_admin_username, password=jms_admin_password,
                                          environment="production")
            self.cda_sql_obj = DataBase('mssql', cda_prod_db_server, dbName, db_username, db_password)
            Log.info("CDA API Objects Created")
            Log.info("CDA SQL Server Object Created")
            self.test_data_list = self.get_configs_from_db()
        except Exception as err:
            Log.error("Exception occurred in Setup. {}".format(err))

    def run_tests(self):
        Log.info("run_tests()")
        Log.info("Fetching Configs from the DB.")
        self.run_replay_on_stage()
        self.get_failed_leases_exit_messages()
        self.generate_and_push_result_file()
        self.tear_down()

    def run_replay_on_stage(self):
        Log.info("run_replay_on_stage")
        config_dict = {}
        try:
            Log.info("Start Leasing the Configs")
            thread_list = []

            for config_data in self.test_data_list:
                config_id = config_data[ConfigIDKey]
                config_name = config_data[ConfigName]
                thread = ProtetoThread(target=self.lease_pods_and_monitor, name="create_" + str(config_id),
                                       args=(config_id, config_name, ))
                thread_list.append(thread)
                config_dict[thread] = {'config_name': config_data}
                thread.start()
                self.wait_for_next_lease()

            Log.info("Submitted all the jobs to lease")
            self.generate_and_push_result_file()

            Log.info("Wait for all Lease/Automation Job to be completed")
            for thread in thread_list:
                Log.info("Waiting for threads to join")
                return_value = thread.join()
                if isinstance(return_value, ProtetoException):
                    Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))
                else:
                    config_dict[thread].update({'config_id': return_value[0], 'job_id': return_value[1],
                                                'pod_number': return_value[2]})
                    Log.info("config_id: {}, pod: {} job thread joined successfully.".format(return_value[0],
                                                                                             return_value[2]))

        except Exception as err:
            Log.error("Exception while running the test. {}".format(err))

    def lease_pods_and_monitor(self, config_id, config_name):
        Log.info("-- create_and_lease() --")
        try:
            lease_job_id = self.lease_config(config_name, config_id)
            if isinstance(lease_job_id, ProtetoException):
                return lease_job_id

            job_status_response = self.get_job_status(config_id, config_name, lease_job_id)
            if isinstance(job_status_response, ProtetoException):
                return job_status_response
            job_status, pod_num = job_status_response
            Log.info("config_id: {}, pod_num: {} job_status: {}".format(config_id, pod_num, job_status))
            return config_id, lease_job_id, pod_num
        except Exception as err:
            return ProtetoException("Exception in create_and_lease function for config {0}. {1}".format(config_name,
                                                                                                        err))

    def lease_config(self, config_name, config_id):
        Log.info("-- lease_config() --")
        try:
            Log.info("Lease the Config ID: {0} for type {1}".format(config_id, "AUTOMATION"))
            create_pod_payload["Config_Id"] = config_id

            lease_response = self.api_object.create_pod(create_pod_payload)
            if lease_response == 1 or not lease_response.get('status'):
                response_string = ''
                if isinstance(lease_response, dict) and 'response' in lease_response:
                    response_string = lease_response.get('response')
                self.update_test_data_list(stage_error, response_string, config_id)
                self.update_test_data_list(stage_job_state, "JOB_NOT_STARTED", config_id)
                return ProtetoException("Error while leasing the config {0}. {1}".format(config_name, response_string))
            lease_response = lease_response.get('response')
            create_job_id = lease_response.get('Content').get('JobGuid')
            Log.info("Lease JOB GUID: " + str(create_job_id))
            Log.info("Lease Job Started for config {}".format(config_name))

            self.update_test_data_list(stage_job_id, create_job_id, config_id)
            return create_job_id
        except Exception as err:
            return ProtetoException("Error while calling createPod API. {}".format(err))

    def get_job_status(self, config_id, config_name, lease_job_id):
        Log.info("-- get_job_status() --")

        try:
            Log.info("Wait for the Lease job to Complete. Max wait period is 15 hours.")
            start_time = datetime.now()
            while True:
                job_status_response = self.api_object.get_job_status(lease_job_id)
                response_string = ''
                if isinstance(job_status_response, dict) and 'response' in job_status_response:
                    response_string = job_status_response.get('response')
                if job_status_response == 1 or not job_status_response.get('status'):
                    self.update_test_data_list(stage_job_state, "Error while checking job status", config_id)
                    self.generate_and_push_result_file()
                    return ProtetoException("Error while checking job status. {}".format(response_string))
                job_status_response = job_status_response.get('response')
                job_status = job_status_response.get('Content').get('Job_Status')
                pod_number = job_status_response.get('Content').get('Pod_Number')
                self.generate_and_push_result_file()
                self.update_test_data_list(stage_job_state, job_status, config_id)
                if job_status.lower() == 'completed_with_error':
                    self.generate_and_push_result_file()
                    return ProtetoException("The lease job failed with error. {}".format(response_string))
                if job_status.lower() == 'cancelled':
                    self.generate_and_push_result_file()
                    return ProtetoException("The lease job Was cancelled.")
                if job_status.lower() == 'completed':
                    break
                if (datetime.now() - start_time).total_seconds() > 54000:
                    self.generate_and_push_result_file()
                    self.update_test_data_list(stage_error, "Timeout while waiting for the job to complete.", config_id)
                    return ProtetoException("Timeout while waiting for the job to complete.")
                sleep(600)

            Log.info("Lease Job Completed for config {}".format(config_name))
            self.generate_and_push_result_file()
            return job_status, pod_number
        except Exception as err:
            self.generate_and_push_result_file()
            return ProtetoException("Error while getting the job status. {}".format(err))

    def get_configs_from_db(self):
        Log.info("-- get_configs_from_db() --")
        db_config_list = []
        count = 300
        table = "[CDA].[dbo].[CDALeases]"
        fields = "[jmsID],[Created],[Solution_ID],[podNumber]"
        operation = "Created BETWEEN '{0}' and '{1}' and Completed = 1 and podGeo = 'BEA'".format(self.from_date_time,
                                                                                                  self.to_date_time)
        query = "SELECT TOP ({0}) {1} FROM {2} WHERE {3}".format(count, fields, table, operation)
        Log.info("SQL Query: {}".format(query))
        cursor_obj = self.cda_sql_obj.execute_query(str(query))
        current_time = time()
        for row in cursor_obj:
            db_config_list.append({test_date: current_time, ConfigName: "", ConfigIDKey: row[2], prod_jmsID: row[0],
                                   prod_job_created_time: row[1], prod_job_state: "", prod_error: "",
                                   stage_job_id: "", stage_job_state: "", stage_error: ""})

        total_fetched = len(db_config_list)
        db_config_list = self.filter_out_deleted_configs_and_cda_soak(db_config_list)
        after_filter_out_del_cnfgs = len(db_config_list)
        db_config_list = self.remove_mvision_and_cda_internal_pod_types(db_config_list)
        after_pod_type_filter_out = len(db_config_list)
        db_config_list = self.remove_duplicates(db_config_list)
        after_removal_duplicates = len(db_config_list)
        final_list_to_run = db_config_list[:self.cap_to_number_of_leases]
        final_list_to_run = self.get_config_name_prod_job_state(final_list_to_run)

        Log.info("Total fetched: {}".format(total_fetched))
        Log.info("After filtering deleted_configs: {}".format(after_filter_out_del_cnfgs))
        Log.info("After filtering POD Types: {}".format(after_pod_type_filter_out))
        Log.info("After filtering duplicates: {}".format(after_removal_duplicates))
        Log.info("Final Configs to run: {}".format(len(final_list_to_run)))
        Log.info("These are the configs to be run:")
        for config in final_list_to_run:
            Log.info("ConfigName: {}, Config_ID: {}".format(config[ConfigName], config[ConfigIDKey]))
        return final_list_to_run

    def get_config_name_prod_job_state(self, final_list_to_run):
        Log.info("get_config_name_prod_job_state")
        update_with_all_data = []

        for job in final_list_to_run:
            try:
                response = self.prod_api_object.get_config(job[ConfigIDKey])
                config_name = response["response"]["Config"]["Name"]
                response = self.prod_api_object.get_job_status(job[prod_jmsID])
                job_state = response["response"]["Content"]["Job_Status"]
                update_with_all_data.append({test_date: job[test_date], ConfigName: config_name,
                                             ConfigIDKey: job[ConfigIDKey], prod_jmsID: job[prod_jmsID],
                                             prod_job_created_time: job[prod_job_created_time],
                                             prod_job_state: job_state, prod_error: "", stage_job_id: "",
                                             stage_job_state: "", stage_error: ""})

            except Exception as err:
                Log.error("Got an exception while getting Config {} details".format(job[ConfigIDKey]))
                Log.error("Exception: {}".format(err))
        return update_with_all_data

    def remove_mvision_and_cda_internal_pod_types(self, db_config_list):
        Log.info("-- remove_mvision_and_cda_internal_pod_types() --")
        for job in db_config_list[:]:
            try:
                response = self.api_object.get_config(job[ConfigIDKey])
                if exclude_mvision_pod_type is True:
                    if response['response']["Config"]["baseMachineTemplate"]["podTypes"][0] == "MVISION_EPO_AWS":
                        Log.info("Deleted MVISION_EPO_AWS: {}".format(job[ConfigIDKey]))
                        db_config_list.remove(job)
                    elif response['response']["Config"]["baseMachineTemplate"]["podTypes"][0] == "CDA_ON_CDA" or \
                            response['response']["Config"]["baseMachineTemplate"]["podTypes"][0] == "CDA_UPGRADE":
                        Log.info("Deleted CDA_ON_CDA Or CDA_UPGRADE: {}".format(job[ConfigIDKey]))
                        db_config_list.remove(job)
            except Exception as err:
                Log.error("Got an exception while getting Config {} details".format(job[ConfigIDKey]))
                Log.error("Exception: {}".format(err))
                db_config_list.remove(job)
                Log.info("Removed config from the test list: {}".format(job[ConfigIDKey]))
        return db_config_list

    @staticmethod
    def remove_duplicates(db_config_list):
        Log.info("-- remove_duplicates() --")
        seen = set()
        new_list = []
        for job in db_config_list:
            config_id = job[ConfigIDKey]
            if config_id not in seen:
                seen.add(config_id)
                new_list.append(job)
        return new_list

    @staticmethod
    def filter_out_deleted_configs_and_cda_soak(db_config_list):
        Log.info("-- filter_out_deleted_configs() and CDA Soak Config--")
        if exclude_deleted_configs is True:
            for job in db_config_list[:]:
                if job[ConfigIDKey] is None or job[ConfigIDKey] == cda_soak_config_id:
                    db_config_list.remove(job)
        return db_config_list

    def get_error_messages_of_failed_pods(self, job_id, environment):
        Log.info("get_error_messages_of_failed_pods()")
        if environment.lower() == "prod":
            response = self.prod_api_object.get_job_status(job_id)
        else:
            response = self.api_object.get_job_status(job_id)
        response_string = ''
        if isinstance(response, dict) and 'response' in response:
            response_string = response.get('response')
        if response == 1 or not response.get('status'):
            return ProtetoException("Error while checking job status. {}".format(response_string))
        response = response.get('response')
        message = response.get('Content').get('Comments')
        return message

    def get_failed_leases_exit_messages(self):
        Log.info("get_failed_leases_exit_messages()")
        for config in self.test_data_list:
            if config[prod_job_state].lower() != "completed":
                message = self.get_error_messages_of_failed_pods(job_id=config[prod_jmsID], environment="prod")
                Log.info("Prod Error Message of Config {0} is {1}".format(config[ConfigIDKey], message))
                self.update_test_data_list(prod_error, message,  config[ConfigIDKey])
            if config[stage_job_state].lower() != "completed":
                if not config[stage_job_id] == "":
                    message = self.get_error_messages_of_failed_pods(job_id=config[stage_job_id], environment="stage")
                    Log.info("Stage Error Message of Config {0} is {1}".format(config[ConfigIDKey], message))
                    self.update_test_data_list(stage_error, message,  config[ConfigIDKey])

    def wait_for_next_lease(self):
        Log.info("-- wait_for_next_lease() --")
        if self.load is True:
            wait_for_jms_workers_to_be_ready(target_workers=self.target_jqm_workers)
        else:
            sleep(self.interval*60)

    def update_test_data_list(self, key, value, config_id):
        Log.info("update_test_data_list()")
        for item, index in zip(self.test_data_list, range(len(self.test_data_list))):
            if item[ConfigIDKey] == config_id:
                self.test_data_list[index][key] = value
                Log.info("Updated test_result_list with Key: {0}, Value: {1}, Config_Id: {2}".
                         format(key, value, config_id))

    def generate_and_push_result_file(self):
        Log.info("-- generate_and_push_result_file() --")
        fields = [test_date, ConfigName, ConfigIDKey, prod_jmsID, prod_job_created_time, prod_job_state, prod_error,
                  stage_job_id, stage_job_state, stage_error]

        replay_results_file = os.path.join(Log.get_log_path(), 'CDA_Replay_Test_{}.csv'.format(self.today_date))

        try:
            with open(replay_results_file, 'w', newline='') as result_file:
                writer = csv.DictWriter(result_file, fieldnames=fields)
                writer.writeheader()
                writer.writerows(self.test_data_list)
        except Exception as err:
            Log.error("Exception occurred while writing to the result file. {}".format(err))
            Log.info("Could not open file! Please close file. Will try in next time")
        self.push_to_splunk()

    def push_to_splunk(self):
        Log.info("-- push_to_splunk() --")
        pass

        url = "%s:%d/services/collector/raw" % (splunk_server, splunk_port)
        header = {"Authorization": "Splunk " + splunk_token}

        with requests.Session() as session:
            splunk_adapter = HTTPAdapter(max_retries=1)
            session.mount(splunk_server, splunk_adapter)
            for record in self.test_data_list:
                Log.info("Payload to Splunk: {}".format(record))
                try:
                    r = session.post(url, data=record, headers=header, verify=False, timeout=5)
                    Log.info("Splunk Response: {}".format(r.json()))
                except requests.exceptions.ProxyError:
                    Log.error("Proxy not configured! Failed to POST data to Splunk.")
                except Exception as err:
                    Log.error("Error: {}".format(err))

    def tear_down(self):
        Log.info("-- tear_down() --")
        self.api_object.get_http_connection().close()
        self.prod_api_object.get_http_connection().close()
        self.cda_sql_obj.close()


def create_parser():
    Log.info('------------------------------ create_parser ------------------------------')
    parser = argparse.ArgumentParser(description='Replay Tool Inputs')

    parser.add_argument("-c", "--cap_to_number_of_leases", required=True, type=int,
                        help="How many configs you want to run in this test")
    parser.add_argument("-f", "--from_date_time", required=True, type=str,
                        help="Start time of replay on stage Example: '11/17/2020 01:00:00'")
    parser.add_argument("-t", "--to_date_time", required=True, type=str,
                        help="End time of replay on stage Example: '11/17/2020 10:00:00'")
    parser.add_argument("-i", "--interval", required=False, type=int,
                        help="Time gap between the each lease submission Note:--interval ", default=20)
    parser.add_argument("-l", "--load", type=bool, metavar='', required=False,
                        help="This option will load on the JQM up to MAX(Currently it is 15)", default=False)
    parser.add_argument("-w", "--target_jqm_workers", type=int, metavar='', required=False,
                        help="This option will load on the JQM up to MAX(Currently it is 15)", default=15)
    input_data = parser.parse_args()
    return input_data


def main(input_data):
    Log.info('------------------------------ Main() ------------------------------')
    replay_tool = CDAReplayTool(input_data)
    replay_tool.run_tests()


if __name__ == '__main__':
    args = create_parser()
    main(args)
