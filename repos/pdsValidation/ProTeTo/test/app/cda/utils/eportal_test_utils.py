__copyright__ = "Copyright 2021, McAfee"
__author__ = "shravan_bommu@mcafee.com"

from time import sleep

from utils.proteto_exception import ProtetoException
from utils.logger import Log
from lib.cda.portal.portal import CdaPortal

HEADLESS = True


class EportalUtils:

    @staticmethod
    def test_extend_lease(url, username, password, config_id, job_id, pod_num, expected_extend_time):
        """
        This method can be used to validate the CDA Extend lease functionality
        Step1: Read Remaining Lease time
        Step2: Extend Lease
        Step3: Read Remaining Lease time
        Step4: Extract days from readings in step1 and step3 and compare with input of no_of_days
        Args:
            url (str): url for the portal
            username (str): Username (Must have the ability to extend the lease)
            password (str): Password
            config_id (str): CDA config ID
            job_id (str): Guid
            pod_num (str): pod number
            expected_extend_time (int): Expected number of days.

        Returns:
            ProtetoException : Fail
            Pass: 0

        """
        Log.step('-- test_extend_lease() --')
        try:
            portal = CdaPortal(username, password, url=url, check_browser=False, headless=HEADLESS)
            days_before_extend = portal.get_remaining_lease_time(config_id=config_id, pod_num=pod_num)
            if isinstance(days_before_extend, ProtetoException):
                Log.error("get_remaining_lease_time Return val: {}".format(days_before_extend))
                return ProtetoException("Exception occurred while Extending the POD {0} using UI Config {1}".
                                        format(pod_num, config_id))
            Log.info('Remaining lease time before extend: {}'.format(days_before_extend))
            portal.close()
            sleep(5)

            portal = CdaPortal(username, password, url=url, check_browser=False, headless=HEADLESS)
            return_val = portal.extend_the_lease(config_id=config_id, job_id=job_id)
            if isinstance(return_val, ProtetoException):
                return ProtetoException("Exception occurred while Extending the POD {0} using UI Config {1}".
                                        format(pod_num, config_id))
            portal.close()
            sleep(5)

            portal = CdaPortal(username, password, url=url, check_browser=False, headless=HEADLESS)
            days_after_extend = portal.get_remaining_lease_time(config_id=config_id, pod_num=pod_num)
            if isinstance(days_before_extend, ProtetoException):
                return ProtetoException("Exception occurred while Extending the POD {0} using UI Config {1}".
                                        format(pod_num, config_id))
            Log.info('Remaining lease time After extend: {}'.format(days_after_extend))
            portal.close()
            sleep(5)
            days_extended = int(days_after_extend.split()[0][:-1]) - int(days_before_extend.split()[0][:-1])
            Log.info("Days Extended: {}".format(days_extended))
            Log.info("Expected Extend days: {}".format(expected_extend_time))
            status = "Pass" if days_extended >= expected_extend_time else "Fail"
            if status == "Fail":
                return ProtetoException("Failed")
            return 0
        except Exception as err:
            Log.error("Exception occurred while testing lease extend, POD {0} using UI Config {1} error {2}".
                      format(pod_num, config_id, err))
            return ProtetoException(
                "Exception occurred while testing lease extend, POD {0} using UI Config {1} error {2}".
                format(pod_num, config_id, err))
