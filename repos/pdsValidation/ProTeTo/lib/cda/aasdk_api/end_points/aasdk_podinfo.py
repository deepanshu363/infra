__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import get_servers_url, \
    get_clients_url, get_epo_urls, get_epo_details, get_pod_prefix, \
    get_pod_config, get_pod_credentials, get_pod_number, get_lease_details, \
    get_lease_details_with_param, get_machines_with_param, get_machines, \
    get_servers_url_with_param


class AASDKPODInfo:

    @staticmethod
    def get_servers(http_get_function, param=None):
        """
        :param function http_get_function:
        param:In "machines" array of the json, the virtual MVision ePO machine should listed or not.
        """
        Log.info("-- get_servers() --")
        if param is None:
            return http_get_function(url=get_servers_url)
        else:
            url = str(get_servers_url_with_param) + str(param)
            return http_get_function(url=url)

    @staticmethod
    def get_clients(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_clients() --")
        response = http_get_function(url=get_clients_url)
        return response

    @staticmethod
    def get_epo_urls(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_epo_urls() --")
        response = http_get_function(url=get_epo_urls)
        return response

    @staticmethod
    def get_epo_details(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_epo_details() --")
        response = http_get_function(url=get_epo_details)
        return response

    @staticmethod
    def get_epo_prefix(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_epo_prefix() --")
        response = http_get_function(url=get_pod_prefix)
        return response

    @staticmethod
    def get_pod_config(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_pod_config() --")
        response = http_get_function(url=get_pod_config)
        return response

    @staticmethod
    def get_pod_credentials(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_pod_credentials() --")
        response = http_get_function(url=get_pod_credentials)
        return response

    @staticmethod
    def get_pod_number(http_get_function):
        """
        Args:
            http_get_function ():
        Returns:
        """
        Log.info("-- get_pod_number() --")
        response = http_get_function(url=get_pod_number)
        return response

    @staticmethod
    def get_lease_details(http_get_function, param=None):
        """
        Args:
            http_get_function ():
            param:In "machines" array of the json, the virtual MVision ePO machine should listed or not.
        Returns:
        """
        Log.info("-- get_lease_details() --")
        if param is None:
            return http_get_function(url=get_lease_details)
        else:
            url = str(get_lease_details_with_param) + str(param)
            return http_get_function(url=url)

    @staticmethod
    def get_machines(http_get_function, param=None):
        """
        Args:
            http_get_function ():
            param:In "machines" array of the json, the virtual MVision ePO machine should listed or not.
        Returns:
        """
        Log.info("-- get_machines() --")
        if param is None:
            return http_get_function(url=get_machines)
        else:
            url = str(get_machines_with_param) + str(param)
            return http_get_function(url=url)
