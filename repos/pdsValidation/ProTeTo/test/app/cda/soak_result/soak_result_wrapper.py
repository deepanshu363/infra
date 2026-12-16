__copyright__ = "Copyright 2022, Trellix"
__author__ = "saumya.sheth@trellix.com"

import argparse
import ast
import datetime
import json
import os
import re
import shutil
import subprocess
import time
import requests
from urllib.parse import urlparse

import pandas as pd
from openpyxl import load_workbook
from test.app.cda.soak_result.get_guid import *
from test.app.cda.soak_result.config import *
from test.app.cda.soak_result.create_soak_results import *

from utils.logger import Log


class ConsolidateSoakResult:

    def __init__(self, job_id_data, publish_soak_result, timestamp, env):
        self.job_id_data = job_id_data
        self.publish_soak_result = publish_soak_result
        self.timestamp = timestamp
        self.env = env
        if self.timestamp:
            self.datestring = self.timestamp
        else:
            self.datestring = datetime.datetime.now().strftime("%d_%b_%Y")
        self.result = []

        def prepare_for_parse_generated_excel():
            self.base_path = self.run_create_soak()
            excel_path = self.base_path + soak_result_xls
            workbook = load_workbook(excel_path)
            self.max_col = workbook.active.max_column
            self.max_row = workbook.active.max_row
            self.parse_generated_excel(workbook, "success")
        Log.info("job_id_data:{}".format(job_id_data))
        job1_status = list(job_id_data.values())[0]
        job2_status = list(job_id_data.values())[1]
        if job1_status not in ['no_job', 'still running'] and job2_status not in ['no_job', 'still running']:
            prepare_for_parse_generated_excel()
        elif job1_status == job2_status:
            if self.publish_soak_result == "Yes":
                self.post_to_teams(job1_status)
        else:
            for time,status in self.job_id_data.items():
                if status not in ['no_job', 'still running']:
                    prepare_for_parse_generated_excel()
                else:
                    if self.publish_soak_result == "Yes":
                         self.post_to_teams(status)
                    else:
                        keys = ", ".join([str(k) for k, v in job_data.items() if v in ['no_job', 'still running']])
                        Log.info(
                            'Job status for ' + keys + ' job is ' + self.job_status)
                        exit(1)

    def parse_generated_excel(self, workbook, status):
        Log.info("-- Getting job result --")
        for sheet in workbook.sheetnames:
            sheet_obj = workbook[sheet]
            job_number = int(re.search(r'(?<=_)[^.\s]*', sheet).group()) - 1
            self.result.append([list(self.job_id_data)[job_number]])
            self.result.append([])
            self.data_collector(sheet_obj)
        if self.publish_soak_result == "Yes":
            for f in os.scandir(self.base_path):
                if f.is_dir():
                    dest = soak_shared_drive + self.datestring + '/' + f.name
                    shutil.copytree(f.path, dest, dirs_exist_ok=True)
            self.post_to_teams(status)

    def post_to_teams(self, status):
        Log.info("-- Posting to Teams --")
        if status == "success":
            df = pd.DataFrame(self.result).fillna("")
            df = df.to_html(index=False, header=False, border=2)
            for element in result_post_format:
                df = df.replace(*element)
            for job_id in self.job_id_data:
                df = df.replace('<td>' + job_id, '<td><b>' + job_id + '</b>')
            payload = self.job_success(df)

        elif status == "still running":
            soak_time = ", ".join([str(run_time) for run_time, job_id in job_data.items() if job_id == 'still running'])
            payload = self.job_running(soak_time)

        else:
            soak_jobs = ", ".join([str(run_time) for run_time, job_id in job_data.items() if job_id == 'no_job'])
            payload = self.no_job(soak_jobs)

        try:
            headers = {'Content-Type': 'application/json'}
            url = interoperability_staging_channel
            if self.env == 'Testing':
                url = pdsval_proteto_testing_channel
            response = requests.post(url=url, headers=headers, data=json.dumps(payload))
            Log.info("Response {}".format(response))
            Log.info("-- Successfully Posted to Teams --")
        except Exception as err:
            Log.info("-- Failed to post the Test Status to MSTeams --" + str(err))
            return ProtetoException("Failed to post the Test Status to MSTeams " + str(err))

    def job_success(self, data):
        Log.info("-- Getting Payload for successful job --")
        payload = {
            "@type": "MessageCard",
            "@context": "http://schema.org/extensions",
            "themeColor": "0076D7",
            "summary": "Soak Result",
            "sections": [
                {
                    "activityTitle": "&#x1F6A8; **Soak Result** &#x1F6A8;",
                    "activitySubtitle": r"Logs will be copied to \\\\lvscdalib1\Automation\SoakLogFiles\\" + self.datestring,
                    "activityImage": "",
                    "markdown": True
                },
                {
                    "startGroup": True,
                    "text": data
                }
            ]
        }
        return payload

    @staticmethod
    def job_running(soak_run_time):
        Log.info("-- Getting Payload for still running job --")
        payload = {
            "@type": "MessageCard",
            "@context": "http://schema.org/extensions",
            "themeColor": "0076D7",
            "summary": "Soak Result",
            "sections": [{"activityTitle": "&#x1F6A8; **" + soak_run_time + " Soak is still running...** &#x1F6A8;", "markdown": True}]
        }
        return payload

    @staticmethod
    def no_job(jobs):
        Log.info("-- No Jobs Found --")
        payload = {
            "@type": "MessageCard",
            "@context": "http://schema.org/extensions",
            "themeColor": "0076D7",
            "summary": "Soak Result",
            "sections": [
                {"activityTitle": "&#x1F6A8; **No " + jobs + " Soak jobs Found** &#x1F6A8;", "markdown": True}]
        }
        return payload

    def data_collector(self, sheet_obj):
        Log.info("-- Normalizing data for posting to teams --")
        for row_cells in sheet_obj.iter_rows(max_col=self.max_col - 1):
            collector = []
            for cell in row_cells:
                if cell.value is not None and cell.value.startswith('=HYPERLINK'):
                    ori = urlparse(cell.value)
                    res = re.search('=(.*)&', ori.query)
                    cell.value = cell.value.replace(cell.value, res.group(1))
                collector.append(cell.value)
            if any(collector):
                self.result.append(collector)
        self.result.append(['\n'])

    def run_create_soak(self):
        Log.info("-- Running Create Soak Result Script --")
        dirname = os.path.dirname(os.path.abspath(__file__))
        cmd = ['python', os.path.join(dirname,'create_soak_results.py').replace('\\', '/')] + \
              [self.job_id_data[key] for key in self.job_id_data]
        subprocess.Popen(cmd).wait()
        cwd = os.path.expanduser("~")
        log_path = os.path.join(cwd, 'proteto', 'logs')
        exl_path = max([os.path.join(log_path, d) for d in os.listdir(log_path)], key=os.path.getmtime)
        return exl_path


if __name__ == "__main__":

    parser = argparse.ArgumentParser(
        description='''This script accepts optional job id's, if provided it will run the Soak test with specific Job 
        id's and if not provided than by default it will take all Job id's of soak jobs that ran today''')
    parser.add_argument('--job_ids', help='Accepts CDA Job IDs in the form dictionary ex: "{\'abc\':\'123\'}"',
                        type=ast.literal_eval)
    action_choices = ['Yes', 'No']
    parser.add_argument('--publish', choices=action_choices, default=action_choices[1],
                        help='In case if you would like to publish '
                             'Soak Result to Staging/Testing channel set '
                             'publish flag to Yes, Default: No')
    action_choices = ['Production', 'Testing']
    parser.add_argument('--env', choices=action_choices, default=action_choices[0],
                        help='In case if you would like to test '
                             'in Staging/Testing environment'
                             'env flag to Testing, Default: Production')

    def valid_date_format(t):
        try:
            datetime.datetime.strptime(t, "%d_%b_%Y")
            return t
        except ValueError:
            msg = "not a valid date format, please provide in format DD_MMM_YYYY, ex: 01_Jan_2022"
            raise argparse.ArgumentTypeError(msg)
    parser.add_argument('--t', required='--job_ids' in sys.argv, help='If job ids are provided, than please pass '
                                                                      'timestamp to save the logs.'
                                                                      ' Date format is of form DD_MMM_YYYY '
                                                                      'ex: 01_Jan_2022', type=valid_date_format)

    args = parser.parse_args()
    if args.job_ids and len(args.job_ids) > 0:
        job_data = args.job_ids
        Log.info("-- Job ID's provided are {} --".format(job_data))
    else:
        Log.info('Since you had provided no Job ID so falling to default option that will fetch Job ids of '
                 'soak jobs that ran 5 pm yesterday and 1 am today')


        def gather_job_id(job_data, max_retry):
            if -2 in job_data.values():
                if max_retry > 0:
                    Log.info("will retry again after 1 hour")
                    time.sleep(half_hour)
                    max_retry -= 1
                    Log.info("Retrying...")
                    job_data = get_jms_id.get_soak_jms_ids()
                    gather_job_id(job_data, max_retry)
        get_jms_id = GetJmsIdFromSplunk()
        Log.info("-- Getting Job ID's --")
        job_data = get_jms_id.get_soak_jms_ids()
        max_retry = 8
        gather_job_id(job_data, max_retry)
    Log.info("These Job ID's sending for processing: {}".format(job_data))
    obj = ConsolidateSoakResult(job_data, args.publish, args.t, args.env)
