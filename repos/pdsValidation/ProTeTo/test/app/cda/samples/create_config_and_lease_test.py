__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com, Shravan_bommu@mcafee.com"

from lib.cda.portal.portal import CdaPortal
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.api.services import CdaApi
from utils.logger import Log
from utils.proteto_exception import ProtetoException

from datetime import datetime
from time import sleep

"""
A test script to create a config and lease it
"""

username, password = CdaPortalCred.get_cred()
cda_obj = CdaPortal(environment='Staging', headless=False)
new_config_id = (cda_obj.create_config({'config_name': "Test-AD-OSX-ProTeTo",
                                        'software': {"ActiveDirectory": {"version": "0.2.0.*"}},
                                        'machines': {'Active Directory': {'count': 1}, "CONTROLLER": {"count": 1},
                                                     "OSX 10.10 Yosemite": {"count": 1},
                                                     "OSX 10.11 El Capitan": {"count": 1},
                                                     "OSX 10.12 Sierra": {"count": 1},
                                                     "OSX 10.13 High Sierra": {"count": 1},
                                                     "OSX 10.14 Mojave": {"count": 1},
                                                     "OSX 10.15 Catalina": {"count": 1},
                                                     'EPO Server': {'count': 1}, 'SQL Server': {'count': 1}
                                                     }
                                        }))


Log.info("Config ID: {}".format(new_config_id))
cda_obj.close()
if isinstance(new_config_id, ProtetoException):
    Log.error("Error while creating the config.")
    exit(1)

cda_api_obj = CdaApi(username, password)


def get_job_status(job_id):
    status_response = cda_api_obj.get_job_status(job_id)
    if status_response.get('status_code') == 404:
        Log.error("Job GUID not found")
        return 404
    if not status_response.get('status'):
        Log.error("Error while checking job status")
        return 1
    status_response = status_response.get('response')
    return_status = status_response.get('Content').get('Job_Status')
    return return_status


create_response = cda_api_obj.create_pod({"Config_Id": new_config_id, "Execute_Inputs": {"Type": "LEASE"}})
if not create_response.get('status'):
    Log.error("Error while leasing the config")
    Log.error(create_response.get('response'))
    exit(2)
create_response = create_response.get('response')
create_job_id = create_response.get('Content').get('JobGuid')
Log.info("Lease JOB ID: " + str(create_job_id))

start_time = datetime.now()
sleep_counter = 0
while True:
    status = get_job_status(create_job_id)
    if status == 404 or status == 1:
        sleep_counter += 1
        if sleep_counter > 4:
            exit(3)
        sleep(20)
        continue
    if str(status).lower() == 'completed':
        break
    elif str(status).lower() == 'completed_with_error':
        exit(4)
    else:
        sleep(300)
    if (datetime.now() - start_time).total_seconds() >= 4800:
        exit(5)
