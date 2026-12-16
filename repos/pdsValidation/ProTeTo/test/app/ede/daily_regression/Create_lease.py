from lib.cda.api.services import CdaApi
from lib.cda.api.objects.job_status import JobStatus
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from utils.cda_utils.eportal_api_utils import EportalApiUtils
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from time import sleep


def create_pod():
    config_id = 36173
    test_case_name = "Interop internal: Early Detection Environment - ASAP"
    pay_load = {
        "Config_Id": config_id,
        "Execute_Inputs": {
            "Type": "AUTOMATION",
            "Test_Name": test_case_name
        }
    }
    username, password = CdaPortalCred.get_cred()
    cda_api_obj = CdaApi(username, password, environment="Production")
    create_pod_response = EportalApiUtils.lease_config_and_wait_till_end(cda_api_obj, config_id, pay_load, 14400)
    Log.info("POD creation status: {}".format(create_pod_response.status))
    Log.info("POD GUID : {}".format(create_pod_response.guid))
    return create_pod_response


def free_created_lease(job_id):
    username, password = CdaPortalCred.get_cred()
    cda_api_obj = CdaApi(username, password, environment="Production")
    free_response = cda_api_obj.free_lease(job_id)
    return free_response


if __name__ == "__main__":
    success = True
    response = create_pod()
    if isinstance(response, JobStatus) and response.status.lower() == 'completed':
        sleep(60)
    elif isinstance(response, JobStatus) and response.status.lower() == 'completed_with_error':
        success = False
    else:
        raise ProtetoException("Error occurred during test execution, check the logs for more details")
    free_pod_response = free_created_lease(response.guid)

    if free_pod_response.get('status') and success:
        Log.info("Lease successfully freed")
        Log.info("Test case has been successfully executed")
        exit(0)
    else:
        Log.error("Could not execute the test case successfully, check the logs for more details")
        exit(1)
