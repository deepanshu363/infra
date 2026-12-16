__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import mde_used_sector_encryption, mde_encrypt_client, mde_decrypt_client, mde_disable
from utils.proteto_exception import ProtetoException


class Mde:

    @staticmethod
    def allow_used_sector_encryption(policy_name, http_get_function):
        """
        AASDK API to enable encryption of used space only in the clients with MDE
        Args:
            policy_name (string): The name of the ePO Policy to be modified
            http_get_function (function): HTTP GET request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- allow_used_sector_encryption() --")
        if policy_name is not None:
            params = {'policyName': policy_name}
        else:
            params = {}
        response = http_get_function(url=mde_used_sector_encryption, params=params)
        return response

    @staticmethod
    def encrypt_client(machines, http_get_function):
        """
        AASDK API to encrypt the Clients of a POD
        Args:
            machines (list): The name of the machines to be encrypted.
            http_get_function (function): HTTP GET request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- encrypt_client() --")
        if machines is None:
            params = {}
        elif isinstance(machines, list):
            params = {'machines': ','.join(machines)}
        else:
            return ProtetoException('Expected a list of machines or None, got {0}'.format(type(machines)))
        response = http_get_function(url=mde_encrypt_client, params=params)
        return response

    @staticmethod
    def decrypt_client(machines, http_get_function):
        """
        AASDK API to decrypt the Clients of a POD
        Args:
            machines (list): The name of the machines to be decrypted.
            http_get_function (function): HTTP GET request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- decrypt_client() --")
        if machines is None:
            params = {}
        elif isinstance(machines, list):
            params = {'machines': ','.join(machines)}
        else:
            return ProtetoException('Expected a list of machines or None, got {0}'.format(type(machines)))
        response = http_get_function(url=mde_decrypt_client, params=params)
        return response

    @staticmethod
    def disable_mde(machines, http_get_function):
        """
        AASDK API to disable MDE in the Clients of a POD
        Args:
            machines (list): The name of the machines where MDE should be disabled
            http_get_function (function): HTTP GET request function

        Returns:
            response (dict): A dict with keys status, status_code and response_text(api response) to
            corresponding values
            ProtetoException in case of error

        """
        Log.info("-- disable_mde() --")
        if machines is None:
            params = {}
        elif isinstance(machines, list):
            params = {'machines': ','.join(machines)}
        else:
            return ProtetoException('Expected a list of machines or None, got {0}'.format(type(machines)))
        response = http_get_function(url=mde_disable, params=params)
        return response
