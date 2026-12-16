__copyright__ = "Copyright 2020, McAfee"
__author__ = "shravan_bommu@mcafee.com"

import os
import socket
from datetime import datetime
import getpass
from plotly import graph_objects
import re
import base64

from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.json_operation import JsonOperation
from utils.splunk_operation import SplunkOperation
from utils.ms_teams import MSTeams

SPLUNK_TEST_TOKEN = "Zjc5MmMyZGItYjg0MS00YTdhLTljMDUtMzFlOTRkOTY1NWM0"
PDSVAL_MSTEAMS_WEB_HOOK = \
    "https://trellix365.webhook.office.com/webhookb2/76d6a789-065e-4f5b-b7c4-2c182721b" \
    "2e6@79a1372c-d71b-4c8f-a8fe-41ecd14a82b7/IncomingWebhook/feee273ba497439aab65fb7c4199" \
    "b934/3168c8af-d0f1-45be-a5eb-627c7161c800"
SPLUNK_URL = "https://ede-splsearch01.ede.bea.lab:8000/en-US/app/PDSVAL/proteto_test" \
             "_results_test?form.field1.earliest=-24h%40h&form.field1.latest=now"


class TestResults(object):
    """
    TestResults class is Results object blueprint of ProTeTo Framework.
    """

    def __init__(self, test_suite_name='', test_id=None):
        """
        TestResults Constructor
        Args:
            test_suite_name (str): name of the test suite(Example: "CDA SOAK TEST"
            test_id (int): id of the test (Example: 12345)
        """
        Log.info("-- TestResults() --")
        self.__test_suite_name = test_suite_name
        self.__test_id = test_id
        self.__start_time = str(datetime.now())
        self.__end_time = ""
        self.__test_cases = []
        self.__status = ""
        self.__username = self.get_username()
        self.__process_id = os.getpid()
        self.__log_path = Log.get_log_path()
        self.__machine_name = socket.gethostname()
        self.__exit_message = ""

    @staticmethod
    def get_username():
        """
        Get Username
        Returns:
            DomainName/Username (Example: CORPZONE/sbommu)
        """
        Log.info("-- get_username() --")
        return str(TestResults.get_domain_name()) + '/' + str(getpass.getuser())

    @staticmethod
    def get_domain_name():
        """
        Get domain name
        Returns:
            Domain Name(Example: CORPZONE))
        """
        Log.info("-- get_domain_name() --")
        if 'userdomain' in os.environ:
            domain_name = os.environ['userdomain']
        else:
            domain_name = None
        domain_full_name = socket.getfqdn().split('.', 1)
        if len(domain_full_name) > 1:
            domain_full_name = domain_full_name[1]
        if domain_name is None:
            return domain_full_name
        return domain_name

    def set_test_suite_name(self, test_name):
        """
        Set the test name (Example: Test POD Reuse functionality)
        Args:
            test_name (str): name of the test suite

        """
        Log.info("-- set_test_suite_name() --")
        self.__test_suite_name = test_name

    def get_test_suite_name(self):
        """
        Return name of the test suite
        Returns:
            test_name (str): name of the test
        """
        Log.info("-- get_test_suite_name() --")
        return self.__test_suite_name

    def set_test_suite_id(self, test_id):
        """
            Set test suite id
        Args:
            test_id (int): test id (Example:12345)

        """
        Log.info("-- set_test_suite_id() --")
        self.__test_id = test_id

    def get_test_suite_id(self):
        """
            GEt test suite id
        Returns:
            test_id (int): test id (Example:12345)
        """
        Log.info("-- get_test_suite_id() --")
        return self.__test_id

    def get_process_id(self):
        """
        Get Process ID
        Returns:
            process_id (Example: 20484)
        """
        Log.info("-- get_process_id() --")
        return self.__process_id

    def set_test_suite_status(self, status=''):
        """
        Setting the test suite test status based on internal test cases results
        Args:
            status (string): test status (Examples: "Pass", "Fail")
        Returns:
            "Pass" :If all internal test cases passed
            "Fail: if anyone of test case failed.
        """
        Log.info("-- set_test_suite_status() --")
        if status != '':
            self.__status = status
            return

        result = self.get_test_suite_status()
        self.__status = result
        return result

    def get_test_suite_status(self):
        """
        get test suite test status based on internal test cases results
        Returns:
            "Pass" :If all internal test cases passed
            "Fail: if anyone of test case failed.
        """
        Log.info("-- get_test_suite_status() --")
        result_obj = self.get_test_suite_data()
        status = self.get_final_test_suite_result(result_obj.get("test_cases"))
        return status

    @staticmethod
    def get_final_test_suite_result(test_cases):
        """
        get test suite test status based on internal test cases results
        Returns:
            "Pass" :If all internal test cases passed
            "Fail: if anyone of test case failed.
        """
        Log.info("-- get_final_test_suite_result() --")
        for test_case in test_cases:
            for k, v in test_case.items():
                if v.get("status").lower() != "pass":
                    return "Fail"
        return "Pass"

    def get_log_path(self):
        """
        Get log path (Example:"C:\\Users\\username\\proteto\\logs\\2020_05_11_13_54_41_619257")
        Returns:
            log_path (str): Status of the Test
        """
        Log.info("-- get_log_path() --")
        return self.__log_path

    def set_machine_name(self, machine_name):
        """
        Set Machine Name where the tests running
        Args:
            machine_name (str): (Example:7FG93717FB435)
        """
        Log.info("-- set_machine_name() --")
        self.__machine_name = machine_name

    def get_machine_name(self):
        """
        Set Machine Name where the tests running
        Returns:
            machine_name (str): (Example:7FG93717FB435)
        """
        Log.info("-- get_machine_name() --")
        return self.__machine_name

    def set_test_suite_exit_message(self, exit_message):
        """
        Set Test Suite Exit Message
        Args:
            exit_message (str): Test Exit message
        """
        Log.info("-- set_test_suite_exit_message() --")
        self.__exit_message = exit_message

    def get_test_suite_exit_message(self):
        """
        Set Test Suite Exit Message
        Returns:
            exit_message (str): Test Exit message
        """
        Log.info("-- get_test_suite_exit_message() --")
        return self.__exit_message

    def add_test_case(self, test_case_name, overwrite = False):
        """
        To add test step id to the TestResults object
        Args:
        test_case_name (str): test_case_name Example: "Delete_Config" , "start_job"
        Returns:
            ste_id (int): (Example : 1 ,2 and 3)
        """
        Log.info("-- add_test_case() --")
        if overwrite is True:
            response = self.check_existing_test_case(test_case_name)
            if response is not None:
                return response

        self.__test_cases.append({len(self.__test_cases) + 1: self.get_skeleton_test_case_dict(test_case_name)})
        test_case_id = len(self.__test_cases)
        return test_case_id

    def check_existing_test_case(self, test_case_name):
        """
        This function helps to check if test_case is already in test suite or not.
        Args:
            test_case_name (str): test case name
        Returns:
            key: if already exist.
            None: if test case doesn't exist.
        """
        test_cases = self.get_test_cases()
        for test_case in test_cases:
            for key,value in test_case.items():
                if value.get("test_case") == test_case_name:
                    return key
        return None

    def get_test_cases(self):
        """
        Get all test step
        Returns:
            __test_cases (list): list of test cases and each test case contains ( step, status,start_time,end_time,
            environment,exit_message}
        """
        Log.info("-- get_test_cases() --")
        return self.__test_cases

    def update_test_case(self, test_case_id, test_case_attr, test_case_data):
        """
        To update the data of already added step_id
        Args:
            test_case_id (int):
            test_case_attr (str):
            test_case_data (str):
       """
        Log.info("-- update_test_case() --")
        for step in self.__test_cases:
            (key, value), = step.items()
            if key == test_case_id:
                value.update({test_case_attr: test_case_data})

    def update_test_case_status(self, test_case_id, status):
        """
        Update Test Case status (Example: Pass, Fail, Timeout and NA)
        Args:
            test_case_id (int): Return value of add_test_step
            status (str): (Example: Pass, Fail, Timeout and NA)
         """
        Log.info("-- update_test_case_status() --")
        Log.info(f"Test Case ID: {test_case_id}, Status: {status}")
        self.update_test_case(test_case_id, "status", status)
        self.update_test_case_end_time(test_case_id)

    def update_test_case_start_time(self, test_case_id):
        """
        Update Test Case Start time. (Overwrites existing time of when add_test_step called)
        Args:
            test_case_id (int): Return value of add_test_step
        """
        Log.info("-- update_test_case_start_time() --")
        self.update_test_case(test_case_id, "start_time", str(datetime.now()))

    def update_test_case_end_time(self, test_case_id):
        """
        Update Test step End time.
        Args:
            test_case_id (int): Return value of add_test_step
        """
        Log.info("-- update_test_case_end_time() --")
        end_time = str(datetime.now())
        Log.info(f"Test Case ID: {test_case_id}, End Time: {end_time}")
        self.update_test_case(test_case_id, "end_time", end_time)

    def update_test_case_environment(self, test_case_id, env):
        """
        Update Test Case environment.
        Args:
            test_case_id (int): Return value of add_test_step
            env (str):environment
        """
        Log.info("-- update_test_case_environment() --")
        self.update_test_case(test_case_id, "environment", env)

    def update_test_case_exit_message(self, test_case_id, exit_msg):
        """
        Update test case exit message
        Args:
            test_case_id (int): Return value of add_test_step
            exit_msg (str): test exit message
        """
        Log.info("-- update_test_case_exit_message() --")
        self.update_test_case(test_case_id, "exit_message", exit_msg)

    def get_test_suite_data(self):
        """
        Get the test result data
        Returns:
            result_data (dict): test_name, test_id, start_time, end_time, test_steps, status, username, process_id
            log_path, machine_name, exit_message
        """
        Log.info("-- get_test_suite_data() --")
        result_data = self.construct_test_suite_data()
        return result_data

    @staticmethod
    def get_skeleton_test_case_dict(test_case_name):
        """
        Get skeleton test Case dict with start time and step name
        Args:
            test_case_name (str): step_name Example: "Delete_Config" , "start_job"

        Returns:
            test_step_dict (dict): Test step dict
        """
        Log.info("-- get_skeleton_test_case_dict() --")
        current_time = str(datetime.now())
        test_step_dict = {'test_case': test_case_name,
                          'status': "",
                          'start_time': str(current_time),
                          'end_time': "",
                          'environment': "",
                          'exit_message': ""}

        return test_step_dict

    def save_test_results(self, publish=False, webhook=PDSVAL_MSTEAMS_WEB_HOOK):
        """
        Save Test Results
        Args:
            publish (Boolean):User input to publish the test results (Example:True, False)
            webhook: User can specify the url of the team channel to which the findings should be posted.
        Returns:
            result_data (dict): test_name, test_id, start_time, end_time, test_steps, status, username, process_id
        """
        # IMPLEMENT SAVE TEST RESULT
        Log.info("-- save_test_results() --")

        self.__end_time = str(datetime.now())
        self.set_test_suite_status()
        result_data = self.get_test_suite_data()

        result_log_path = self.get_log_path()
        result_log_path = os.path.join(result_log_path, 'ProTeTo_Result.json')

        with open(result_log_path, 'w') as fh:
            JsonOperation.put_json(fh, result_data)

        # Will protect this function even if html report creation fails.
        try:
            self.create_html_report(result_data)
        except Exception as err:
            Log.error("Exception while saving html report. {}".format(err))

        if publish is True:
            result = self.publish_test_results(result_data)
            if isinstance(result, ProtetoException):
                Log.error(
                    "There was an exception while publishing the results to Splunk. {}".format(result))

            self.post_test_status_to_ms_teams(data=result_data,webhook=webhook)
        return result_data

    def post_test_status_to_ms_teams(self, data ,webhook):
        Log.step("post_status_to_ms_teams")
        total_tests = len(data['test_cases'])
        failed_tests = self.get_failed_tests(data["test_cases"])
        total_failed_tests = len(failed_tests)
        total_passed_tests = total_tests-total_failed_tests

        if total_tests != 0:
            passed_tests_percentage = (total_passed_tests/total_tests)*100
        else:
            passed_tests_percentage = 0

        tables = [("Summary", {"Pass Percentage": f"{int(passed_tests_percentage)}%",
                   "Number of Passed Tests": f"{total_passed_tests}", "Number of Failed Tests": f"{total_failed_tests}", "Total Number of tests": f"{total_tests}"})]
        lists = [("List of Failed Tests", failed_tests)]

        buttons = [
            {"text": "View detailed results in Splunk", "url": f"{SPLUNK_URL}"}]

        return_message = None
        try:
            teamsobj = MSTeams(webhook)
            if total_failed_tests:
                return_message = teamsobj.send_message(
                    heading=self.get_test_suite_name(),
                    tables=tables,
                    lists=lists,
                    buttons=buttons
                )
            else:
                return_message = teamsobj.send_message(
                    heading=self.get_test_suite_name(),
                    tables=tables,
                    buttons=buttons
                )
        except Exception as err:
            Log.info(
                "-- Failed to post the Test Status to MSTeams --" + str(return_message))
            return ProtetoException("Failed to post the Test Status to MSTeams " + str(err))

    @staticmethod
    def publish_test_results(result_data):
        """
        Publish the test results
        Args:
            result_data (dict): test_name, test_id, start_time, end_time, test_steps, status, username, process_id

        Returns:
            ProTeTo Exception in case of failed to publish the test results
        """
        Log.info("-- publish_test_results() --")
        try:
            token = base64.b64decode(TestResults.__check_test_token()).decode()
            test_cases = result_data['test_cases']
            test_suite_start_time = result_data['start_time']
            test_suite_end_time = result_data['end_time']

            try:
                test_suite_start_time = datetime.strptime(
                    test_suite_start_time, '%Y-%m-%d %H:%M:%S.%f')
                test_suite_end_time = datetime.strptime(
                    test_suite_end_time, '%Y-%m-%d %H:%M:%S.%f')
                test_suite_total_time = str(
                    test_suite_end_time - test_suite_start_time)
                test_suite_start_time = str(test_suite_start_time)
                test_suite_end_time = str(test_suite_end_time)
            except Exception as err:
                Log.debug(
                    "Exception while formatting start and end time of the execution. {}".format(err))
                test_suite_total_time = 'NA'
            test_suite_name = result_data['test_name']
            test_suite_id = result_data['test_id']
            test_suite_status = result_data['status']
            test_suite_user = result_data['username']
            test_suite_exit_message = result_data['exit_message']
            test_suite_machine_name = result_data['machine_name']

            for test_case in test_cases:
                for tc_id, data in test_case.items():
                    data.update({'test_suite_name': test_suite_name, 'test_suite_id': test_suite_id,
                                 'test_suite_status': test_suite_status, 'test_suite_user': test_suite_user,
                                 'test_suite_exit_message': test_suite_exit_message,
                                 'test_suite_machine_name': test_suite_machine_name,
                                 'test_suite_start_time': test_suite_start_time,
                                 'test_suite_end_time': test_suite_end_time,
                                 'test_suite_total_time': test_suite_total_time})
                    SplunkOperation.push_event_data_to_splunk(data, token)
        except Exception as err:
            Log.info("-- Failed to post the Test Results --" + str(result_data))
            return ProtetoException("Failed to post the Test Results " + str(err))

    def get_failed_tests(self, data):
        """
        Create the list of tests which are having the status as failed
        Returns:
            failed_tests (list): 
        """

        Log.info("-- get_failed_tests() --")
        failed_tests = []
        for (index, val) in enumerate(data):
            test_info = val[index+1]
            if test_info['status'] == 'Fail':
                failed_tests.append(test_info['test_case'])
        return failed_tests

    def construct_test_suite_data(self):
        """
        construct post results data
        Returns:
            result_data (dict): test_name, test_id, start_time, end_time, test_steps, status, username, process_id
            log_path, machine_name, exit_message
        """
        Log.info("-- construct_test_suite_data() --")
        result_data = dict()
        result_data.update({"test_name": self.__test_suite_name})
        result_data.update({"test_id": self.__test_id})
        result_data.update({"start_time": self.__start_time})
        result_data.update({"end_time": self.__end_time})
        result_data.update({"test_cases": self.__test_cases})
        result_data.update({"status": self.__status})
        result_data.update({"username": self.__username})
        result_data.update({"process_id": self.__process_id})
        result_data.update({"log_path": self.__log_path})
        result_data.update({"machine_name": self.__machine_name})
        result_data.update({"exit_message": self.__exit_message})

        return result_data

    def create_html_report(self, result_data):
        """
        Internal function that creates an HTML report with Summary of Test Execution

        Args:
            result_data (dict): The dictionary with entire test data

        Returns:
            None
        """
        Log.info("-- create_html_report() --")
        header_color = 'rgb(255,255,255)'
        row_even_color = 'lightgrey'
        row_odd_color = 'white'
        try:
            test_cases = result_data['test_cases']
            total_test_cases = len(test_cases)
            total_pass = 0
            total_fail = 0
            for test_case in test_cases:
                for tc_id, data in test_case.items():
                    if data['status'].lower() == 'pass':
                        total_pass += 1
                    elif data['status'].lower() == 'fail':
                        total_fail += 1

            total_na = total_test_cases - (total_pass + total_fail)
            pass_percent = round((total_pass / total_test_cases) * 100, 2)
            fail_percent = round((total_fail / total_test_cases) * 100, 2)
            na_percent = round((total_na / total_test_cases) * 100, 2)

            start_time = result_data['start_time']
            end_time = result_data['end_time']

            try:
                start_time = datetime.strptime(
                    start_time, '%Y-%m-%d %H:%M:%S.%f')
                end_time = datetime.strptime(end_time, '%Y-%m-%d %H:%M:%S.%f')
                total_time = str(end_time - start_time)
            except Exception as err:
                Log.debug(
                    "Exception while formatting start and end time of the execution. {}".format(err))
                total_time = 'NA'

            test_suite_name = result_data['test_name']
            test_id = result_data['test_id']

            cells = dict(
                values=[['Test Suite Name', 'Test ID', 'Total Test Cases', 'Total Pass', 'Total Fail', 'Total Unknown',
                         'Pass Percentage', 'Fail Percentage', 'Unknown Percentage', 'Execution Time'],
                        [test_suite_name, test_id, total_test_cases, total_pass, total_fail, total_na,
                         '{}%'.format(pass_percent), '{}%'.format(fail_percent), '{}%'.format(na_percent), total_time]],
                align='left', fill_color=[[row_odd_color, row_even_color, row_odd_color, row_even_color,
                                           row_odd_color, row_even_color, row_odd_color, row_even_color,
                                           row_odd_color, row_even_color] * 5],
                font_size=16, height=30, line_color='darkslategray')

            fig = graph_objects.Figure(data=[graph_objects.Table(
                # Ratio for column width

                header=dict(values=['Head', 'Value'], align='left', fill_color=header_color, font_size=20,
                            height=30, line_color='darkslategray'),
                cells=cells)
            ])
            fig.update_layout(title_text='Test Execution Details', title_font_color="blue",
                              title_font_family="Courier New", title_font_size=32)
            table = fig.to_html(full_html=False, include_plotlyjs="cdn")

            colors = ['green', 'red', 'grey']

            fig = graph_objects.Figure(data=[graph_objects.Pie(labels=['Pass', 'Fail', 'Unknown'],
                                                               values=[pass_percent, fail_percent, na_percent])], )
            fig.update_traces(hoverinfo='label+percent', textinfo='value', textfont_size=20,
                              marker=dict(colors=colors, line=dict(color='#000000', width=2)))
            # fig.update_layout(width=750)
            fig.update_layout(title_text='Test Summary', title_font_color="blue",
                              title_font_family="Courier New", title_font_size=32)
            pie = fig.to_html(full_html=False, include_plotlyjs="cdn")

            test_details = """<br/>
            <h2>Test Case Details</h2>
            """

            for test_case in test_cases:
                for tc_id, data in test_case.items():
                    test_case = data['test_case']
                    test_case_status = data['status']
                    try:
                        test_case_time = str(datetime.strptime(data['end_time'], '%Y-%m-%d %H:%M:%S.%f') -
                                             datetime.strptime(data['start_time'], '%Y-%m-%d %H:%M:%S.%f'))
                    except Exception as err:
                        Log.debug("Exception while formatting start and end time of testcase {0}. {1}".format(tc_id,
                                                                                                              err))
                        test_case_time = 'NA'
                    test_case_exit_msg = data['exit_message']
                    if test_case_status.lower() == 'pass':
                        collapsible = '"collapsible"'
                    else:
                        collapsible = '"collapsible fail"'
                    test_details += """
                                    <button type="button" class=""" + collapsible + """ style="margin: 5px;">""" + \
                                    test_case + """</button>
                                        <div class="content" style="margin: 6px;">
                                          <p>Status: """ + test_case_status + """</p>
                                          <p>Time: """ + test_case_time + """</p>
                                          <p>Exit Message: """ + test_case_exit_msg + """</p>
                                        </div>
                                    """
            error_lines = []
            log_path = self.get_log_path()
            for file in os.listdir(log_path):
                match = re.search(r'[\d_]+\.log.*', file)
                if match:
                    file = os.path.join(log_path, file)
                    with open(file, 'r') as fh:
                        lines = fh.readlines()
                        for line in lines:
                            if '-- ERROR --' in line or '-- FAIL --' in line or '-- FATAL --' in line or \
                                    '-- WARN --' in line or '-- WARNING --' in line:
                                error_lines.append(line)

            html = """
            <html><head><title>ProTeTo Test Report</title>
                <style>
                .split {
                    display:inline;
                    width:100%;
                }
                .split.left {
                  float:left;
                  width:50%;
                }
                .split.right {
                  float:right;
                  width:50%;
                }
                </style>
                <style>
                .collapsible {
                  background-color: #1B5E20;
                  color: white;
                  cursor: pointer;
                  padding: 18px;
                  width: 100%;
                  border: none;
                  text-align: left;
                  outline: none;
                  font-size: 15px;
                }

                .collapsible.fail  {
                  background-color: #B71C1C;
                }
                .active, .collapsible:hover {
                  background-color: #555;
                }

                .content {
                  padding: 0 18px;
                  display: none;
                  overflow: hidden;
                  background-color: #f1f1f1;
                }
                </style>
            </head><body>
            <div class="split"><div class="split left">
                 """ + \
                   table + """</div><div class="split right">""" + \
                   pie + """</div> """ + \
                   """</div><br/> """ + \
                   """<div style="display: table;">""" + test_details + """</div>""" + \
                   """<hr><h2>Error Log Snippets</h2><button type="button" class="collapsible fail" 
                   style="margin: 5px;">
                   Click Here</button>""" + \
                   """<div class="content" style="margin: 6px;">
                      <p>""" + "<br/>".join(error_lines) + """</p>
                    </div>
                   <script>
            var coll = document.getElementsByClassName("collapsible");
            var i;

            for (i = 0; i < coll.length; i++) {
              coll[i].addEventListener("click", function() {
                this.classList.toggle("active");
                var content = this.nextElementSibling;
                if (content.style.display === "block") {
                  content.style.display = "none";
                } else {
                  content.style.display = "block";
                }
              });
            }
            </script>
                   </body></html>"""

            report_path = self.get_log_path()
            report_path = os.path.join(report_path, 'report.html')
            with open(report_path, 'w', encoding='utf-8') as fh:
                fh.write(html)
        except Exception as err:
            Log.fatal("Exception while creating the HTML Report. {}".format(err))

    @staticmethod
    def __check_test_token():
        """
        Internal helper function that checks if a test or prod Splunk token is saved in the path where
         this python file is present and return it. By default it return stage token
        Returns:
            Splunk Token
            False if the file is not present or if there is any error.
        """

        token = SPLUNK_TEST_TOKEN
        try:
            current_path = os.path.dirname(os.path.abspath(__file__))
            stage_token_file = os.path.join(
                current_path, 'splunk_stage_token.txt')
            prod_token_file = os.path.join(
                current_path, 'splunk_prod_token.txt')
            if os.path.exists(stage_token_file):
                with open(stage_token_file, 'r') as fp:
                    line = ''.join(fp.readlines()).strip()
                    token = line.split('=')[-1]
                    return token

            if os.path.exists(prod_token_file):
                with open(stage_token_file, 'r') as fp:
                    line = ''.join(fp.readlines()).strip()
                    token = line.split('=')[-1]
                    return token
        except Exception as err:
            Log.warn(
                "There was an exception while checking test token. {}".format(err))

        return token
