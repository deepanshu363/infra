__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import get_build_done_url, \
    get_job_id_url, get_log_path_url, get_results_url, get_test_wrapper_url, \
    get_triggered_bls_id_url, get_wrappers_params_url, post_results_url


class AASDKJob:

    @staticmethod
    def get_build_done(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_build_done() --")
        response = http_get_function(url=get_build_done_url)
        return response

    @staticmethod
    def get_job_id(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_job_id() --")
        response = http_get_function(url=get_job_id_url)
        return response

    @staticmethod
    def get_log_path(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_log_path() --")
        response = http_get_function(url=get_log_path_url)
        return response

    @staticmethod
    def get_results_url(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_results_url() --")
        response = http_get_function(url=get_results_url)
        return response

    @staticmethod
    def get_test_wrapper(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_test_wrapper() --")
        response = http_get_function(url=get_test_wrapper_url)
        return response

    @staticmethod
    def get_triggered_bls_id(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_triggered_bls_id() --")
        response = http_get_function(url=get_triggered_bls_id_url)
        return response

    @staticmethod
    def get_wrappers_params(http_get_function):
        """
        :param function http_get_function:
        """
        Log.info("-- get_wrappers_params() --")
        response = http_get_function(url=get_wrappers_params_url)
        return response

    @staticmethod
    def post_results(http_post_method, data):
        """
        Function to post results to the ePortal using AASDk
        Args:
            http_post_method (function): HTTP POST Function
            data (dict): The Test data to be posted.

        Returns:

        """
        Log.info("-- post_results() --")
        response = http_post_method(url=post_results_url, data=data)
        return response
