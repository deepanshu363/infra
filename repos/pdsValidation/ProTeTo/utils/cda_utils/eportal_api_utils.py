__copyright__ = "Copyright 2021, McAfee"
__author__ = "shravan_bommu@mcafee.com"

from time import sleep
from datetime import datetime

from utils.proteto_exception import ProtetoException
from utils.logger import Log
from lib.cda.api.objects.job_status import JobStatus


class EportalApiUtils:

    @staticmethod
    def lease_config_and_wait_till_end(api_object, config_id, input_dict=None, timeout=3600):
        """
        A helper function that can lease a config and wait till the job ends or reached a timeout
        Args:
            api_object (object): CdaApi object
            config_id (int or string): The ID of the config to be leased
            input_dict (dict): *Optional* A dict having details to be sent along with createPOD API
            timeout (int): The maximum time in seconds to wait for the job to complete. Defaults to 1 hour

        Returns:
            A lib.cda.api.services.objects.job_status.JobStatus object
            ProtetoException in case of error
        """
        Log.info("-- lease_config_and_wait_till_end() --")
        retry_times = 0
        if input_dict is not None:
            input_dict['Config_Id'] = config_id
        else:
            input_dict = {'Config_Id': config_id, "Execute_Inputs": {"Type": "LEASE"}}
        Log.info(f"createPod Input: {input_dict}")
        lease_response = api_object.create_pod(input_dict)
        if lease_response == 1 or not lease_response.get('status'):
            response_string = lease_response.get('response', '')
            return ProtetoException(f"Error while leasing the config {config_id}. {response_string}")
        lease_response = lease_response.get('response')
        lease_job_id = lease_response['Content']['JobGuid']
        Log.info(f"Lease JOB GUID: {lease_job_id}")
        Log.info(f"Lease Job Started for config {config_id}")

        Log.info(f"Wait for the Lease job to Complete. Max wait period is {round(timeout/3600, 2)} hours.")
        start_time = datetime.now()
        sleep_time = 360
        while True:
            job_status_response = api_object.get_job_status(lease_job_id)
            response_string = job_status_response.get('response', '')
            if job_status_response == 1 or not job_status_response.get('status'):
                Log.error(f"Job ID Got error: {lease_job_id}")
                Log.error(f"job_status_response: {job_status_response}")
                retry_times += 1
                if retry_times == 5:
                    return ProtetoException(f"Error while checking job status. {response_string}")
            job_status_response = JobStatus(job_status_response['response'])
            job_status = job_status_response.status
            if job_status.lower() in ('completed_with_error', 'completed'):
                break
            if (datetime.now() - start_time).total_seconds() > timeout:
                Log.fatal("Timeout while waiting for the job to complete.")
                break
            sleep(sleep_time)
            sleep_time -= 30
            if sleep_time < 60:
                sleep_time = 120
        Log.info("Lease Job Completed for config {}".format(config_id))
        return job_status_response
