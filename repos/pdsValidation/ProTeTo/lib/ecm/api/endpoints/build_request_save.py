__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ecm.api.config import build_request_save_url
from utils.url_strings import UrlStringHandling
from utils.json_operation import JsonOperation


class BuildRequestSave:

    @staticmethod
    def build_request_save(input_data, http_get_function):
        """
        Obtains the build details
        Args:
            input_data (dict): A dict with details to trigger the build
                R_ProjectName: Name of the project for which status is being queried
                R_Version: Build version of the project
                R_ConfigurationType: Configuration required
                R_ReleaseType: Type of release
        Returns:
            A text format of containing build details also the status of the http function.
            For example:
                <table>
                <tr><td>&nbsp;</td><td></td></tr>
                <tr><td>Submitter Name:</td><td>MICBuild Automation</td></tr>
                <tr><td>Submitter Email:</td><td></td></tr>
                <tr><td>MASTERID=508633</td><td></td></tr>
                </table>
        """
        Log.info("-- build_request_save() --")
        response = http_get_function(build_request_save_url, input_data)
        return response
