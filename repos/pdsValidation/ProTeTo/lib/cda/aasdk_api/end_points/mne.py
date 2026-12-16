__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import mne_used_space_encryption


class Mne:

    @staticmethod
    def allow_used_space_encryption(policy_name, http_get_function):
        """
        AASDK API to enable encryption of used space only in the clients with MNE
        Args:
            policy_name (string): The name of the ePO Policy to be modified
            http_get_function (function): HTTP GET request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- allow_used_space_encryption() --")
        if policy_name is not None:
            params = {'policyName': policy_name}
        else:
            params = {}
        response = http_get_function(url=mne_used_space_encryption, params=params)
        return response
