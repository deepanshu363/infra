__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from utils.logger import Log
from lib.radar.api.config import get_build_records_url, get_build_record_url, post_build_milestone_url, \
    post_retain_build_permanently, get_console_log_url
from utils.json_operation import JsonOperation


class BuildControllerEndpoint:

    @staticmethod
    def get_build_log(build_record_id, http_get_function):
        """
        This method fetches console log a provided buildRecordID
        Args:
            build_record_id: buildRecordID of the build
            http_get_function: http get request
        Returns:
            response dictionary/json from the API get call

        Raises:
              None
        """
        Log.info("-- get_build_record() --")
        param = {'BuildRecordId': build_record_id}
        return_dict = http_get_function(get_console_log_url, params=param)
        return return_dict

    @staticmethod
    def get_build_record(build_record_id, http_get_function):
        """
        This method fetches build record for a provided buildRecordID
        Args:
            build_record_id: buildRecordID of the build
            http_get_function: http get request

        Returns:
            returns a response dictionary/json from the API get call

        Raises:
            None
        """
        Log.info("-- get_build_record() --")
        param = {'BuildRecordId': build_record_id}
        return_dict = http_get_function(get_build_record_url, params=param)
        return return_dict

    @staticmethod
    def get_build_records(component_name, component_version, limit, promotion_state, job_type, build_number,
                          package_number, milestone_id, milestone_history, http_get_function):
        """
        This method is used to fetch BuildRecords against provided parameters.
        Corresponds to Build/BuildRecords of BuildController in radar-backend project.

        Args:
            component_name: Component Name of the Component in radar.
            component_version(optional): Component Version.
            limit(optional): Limit of record(s) to be fetched.
            promotion_state(optional): Promotion State of the record(s).
            job_type(optional): Job type: Either Build or Package. Defaults to Build.
            build_number(optional): Build Number for which the record needs to be fetched.
            package_number(optional): Package Number for which the record needs to be fetched.
            milestone_id(optional): Milestone ID of the record(s).
            milestone_history(bool) (optional): Milestone History of the record(s).
            http_get_function(optional):  http get request.

        Returns:
            returns a response dictionary/json from the API get call.

        Raises:
            None
        """
        Log.info("-- get_build_records() --")
        if milestone_id is not None and milestone_history is not None:
            param = {'componentName': component_name, 'componentVersion': component_version, 'limit': limit,
                     'promotionState': promotion_state, 'type': job_type, 'buildNumber': build_number,
                     'packageNumber': package_number, 'milestoneId': milestone_id,
                     'milestoneHistory': milestone_history}
        else:
            param = {'componentName': component_name, 'componentVersion': component_version, 'limit': limit,
                     'promotionState': promotion_state, 'type': job_type, 'buildNumber': build_number,
                     'packageNumber': package_number}
        return_dict = http_get_function(get_build_records_url, params=param)
        return return_dict

    @staticmethod
    def post_build_milestone(input_data, http_get_function):
        """
        This method updates build milestone for a provided buildRecordID
        Args:
            input_data: JSON data for updating build milestone
            http_get_function: http get request

        Returns:
            response status code

        Raises:
            None
        """
        Log.info("-- post_build_milestone() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
            print("Input data for POST API: {}".format(input_data))
        response = http_get_function(url=post_build_milestone_url, json=input_data)
        return response

    @staticmethod
    def post_retain_build_permanently(input_data, http_get_function):
        """
        This method marks the build for permanent retention for a provided buildRecordID
        Args:
            input_data: JSON data for updating build milestone
            http_get_function: http get request

        Returns:
            response status

        Raises:
            None
        """
        Log.info("-- post_retain_build_permanently() --")
        if not isinstance(input_data, dict):
            input_data = JsonOperation.get_json(input_data)
        response = http_get_function(url=post_retain_build_permanently, json=input_data)
        return response
