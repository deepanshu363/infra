__copyright__ = "Copyright 2020, McAfee"
__author__ = "Mayank_Mishra@McAfee.com"

from utils.http_connection import HttpConnection
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from lib.radar.api.config import staging_url, production_url, authorization_url
from requests import Response
import requests
from lib.radar.api.endpoints.bom_endpoint import GetBom
from lib.radar.api.endpoints.protex_endpoint import ProtexEndpoint
from lib.radar.api.endpoints.build_controller_endpoint import BuildControllerEndpoint
from lib.radar.api.endpoints.code_coverage_endpoint import BullseyeEndpoint
from lib.radar.api.endpoints.coverity_endpoint import CoverityEndpoint
from lib.radar.api.endpoints.build_configuration_endpoint import BuildConfigurationEndpoint
from lib.radar.api.endpoints.docker_endpoint import DockerEndpoints
from lib.radar.api.endpoints.mm_server_endpoint import MMserverEndpoints
from lib.radar.api.endpoints.interop_endpoint import InterOpEndpoint
from lib.radar.api.endpoints.test_endpoint import TestEndpoint
from utils.json_operation import JsonOperation
from utils.proteto_exception import ProtetoException


class RadarApi:

    def __init__(self, username, password, environment="Staging", url=None, token=None):
        """
        Args:
            token: optional ready-made Radar bearer token (e.g. the Jenkins
                `orbit_radar_cred` password, the same token radar-uploader
                uses). When given, username/password login is skipped.
        """
        Log.info("-- RadarApi() --")
        if url is not None:
            self.__endpoint = url
        elif environment.lower() == 'staging':
            self.__endpoint = staging_url
        else:
            self.__endpoint = production_url
        self.__username = username
        self.__password = password
        if token:
            Log.info("Using supplied Radar token (skipping Membership/Authenticate)")
            self.__token = token[7:].strip() if token.lower().startswith('bearer ') else token
        else:
            self.__token = self.__authorize()
        if self.get_token() == 1:
            ProtetoException('Authentication Failed')
        self.__http_connection = HttpConnection(endpoint=self.get_endpoint())

    def __authorize(self):
        url = self.get_endpoint() + authorization_url
        Log.info("URL for requests: {}".format(url))
        json_data = {
            "username": self.get_username(),
            "password": self.get_password()
        }
        response = requests.post(url=url, json=json_data)
        if response.status_code == 200:
            return response.json().get('Token')
        else:
            Log.error("Error occurred in authentication")
            return 1

    def get_auth_token(self):
        url = self.get_endpoint() + authorization_url
        Log.info("URL for requests: {}".format(url))
        json_data = {
            "username": self.get_username(),
            "password": self.get_password()
        }
        response = requests.post(url=url, json=json_data)
        if response.status_code == 200:
            auth_token = response.json().get('Token')
            auth_expires_time = response.json().get('ExpiryDate')
            auth_token_dict = {'token': auth_token,
                               'expires': auth_expires_time}
            return auth_token_dict
        else:
            Log.error("Error occurred in fetching authentication details")
            return 1

    def get_endpoint(self):
        return self.__endpoint

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def get_token(self):
        return self.__token

    def get_http_connection(self):
        return self.__http_connection

    def get_bom(self, build_record_id):
        """
        This method fetches bom record for a provided buildRecordID

        Args:
            build_record_id: buildRecordID of the build

        Returns:
            response dictionary/json from the API get call

        Raises:
            None
        """
        Log.info("-- get_bom() --")
        return GetBom.get_bom(build_record_id, self.__do_http_get)

    def get_build_log(self, build_record_id):
        """
        This method fetches console log a provided buildRecordID
        Args:
            build_record_id: buildRecordID of the build

        Returns:
            response dictionary/json from the API get call

        Raises:
              None
        """
        Log.info("-- get_build_record() --")
        return BuildControllerEndpoint.get_build_log(build_record_id, self.__do_http_get)

    def get_build_record(self, build_record_id):
        """
        This method fetches build record for a provided buildRecordID
        Args:
            build_record_id: buildRecordID of the build

        Returns:
            response dictionary/json from the API get call

        Raises:
              None
        """
        Log.info("-- get_build_record() --")
        return BuildControllerEndpoint.get_build_record(build_record_id, self.__do_http_get)

    def get_build_records(self, component_name, component_version='', limit='', promotion_state='', job_type='',
                          build_number='', package_number='', milestone_id=None, milestone_history=None):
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

        Returns:
            returns a response dictionary/json from the API get call.

        Raises:
            None

        """
        Log.info("-- get_build_records() --")
        if job_type == '':
            job_type = 'Build'
        return BuildControllerEndpoint.get_build_records(component_name, component_version, limit, promotion_state,
                                                         job_type, build_number, package_number, milestone_id,
                                                         milestone_history, self.__do_http_get)

    def get_coverity_record(self, build_record_id):
        """
        This method fetches coverity scan record for a provided buildRecordID

        Args:
            build_record_id: buildRecordID of the build

        Returns:
            response dictionary/json from the API get call

        Raises:
            None
        """
        Log.info("-- get_coverity_record() --")
        return CoverityEndpoint.get_coverity_record(build_record_id, self.__do_http_get)

    def get_bullseye_record(self, build_record_id):
        """
        This method fetches bullseye build record for a provided buildRecordID

        Args:
            build_record_id: buildRecordID of the build

        Returns:
            response dictionary/json from the API get call

        Raises:
            None
        """
        Log.info("-- get_code_coverage_record() --")
        return BullseyeEndpoint.get_bullseye_record(build_record_id, self.__do_http_get)

    def get_radar_configuration_groups(self):
        """
        This method fetches the Radar Configuration Groups

        Returns:
            response dictionary/json from the API call which list all the available groups in Radar Configuration

        Raises:
            None
        """
        Log.info("-- get_radar_configuration_groups() --")
        return BuildConfigurationEndpoint.get_groups(self.__do_http_get)

    def get_values_for_group(self, group_name):
        """
        This method fetches the values specified for given group name against Radar Configuration Groups

        Args:
            group_name: Group Name whose configuration values needs to be fetched

        Returns:
            response dictionary/json from the API call which list all the values for given group in Radar Configuration

        Raises:
            None
        """
        Log.info("-- get_values_for_group() --")
        return BuildConfigurationEndpoint.get_values_for_group(group_name, self.__do_http_get)

    def get_protex_record(self, build_record_id):
        """
        This method fetches protex scan record for a provided buildRecordID

        Args:
            build_record_id: buildRecordID of the build

        Returns:
            response dictionary/json from the API get call

        Raises:
            None
        """
        Log.info("-- get_protex_record() --")
        return ProtexEndpoint.get_protex_record(build_record_id, self.__do_http_get)

    def post_build_milestone(self, json_path):
        """
        This method updates build milestone for a provided buildRecordID
        Args:
            json_path: path to json file, which contains the buildRecordID, milestone and comment

        Returns:
            response status code

        Raises:
            None
        """
        return BuildControllerEndpoint.post_build_milestone(json_path, self.__do_http_post)

    def post_protex_record(self, json_path):
        """
        This method posts protex scan record for a provided buildRecordID

        Args:
            json_path: path to json file, which contains the protex scan record that needs to be posted

        Returns:
            response status code with the inserted protex record for API post call

        Raises:
            None
        """
        return ProtexEndpoint.post_protex_record(json_path, self.__do_http_post)

    def post_retain_build_permanently(self, json_path):
        """
        This method marks the build for permanent retention for a provided buildRecordID
        Args:
            json_path: path to json file, which contains the buildRecordID of the build which needs to be marked for
            permanent retention

        Returns:
            response status

        Raises:
            None
        """
        return BuildControllerEndpoint.post_retain_build_permanently(json_path, self.__do_http_post)

    def post_create_docker_image(self, json_path):
        """
         This method creates the docker image with label
         Args:
             json_path: JSON data for creating the image
             http_get_function: http get request
         Returns:
             response status code
         Raises:
             None
         """
        return DockerEndpoints.post_create_docker_image(json_path, self.__do_http_post)

    def post_update_docker_image(self, json_path):
        """
         This method updates the docker image with label
         Args:
             json_path: JSON data for updating the image
              http_get_function: http get request
         Returns:
             response status code
         Raises:
             None
        """
        return DockerEndpoints.post_update_docker_image(json_path, self.__do_http_post)

    def post_delete_docker_image(self, json_path):
        """
         This method delete the docker image with label
         Args:
            json_path: JSON data for deleting the image
            http_get_function: http get request
         Returns:
            response status code
         Raises:
            None
        """
        return DockerEndpoints.post_delete_docker_image(json_path, self.__do_http_post)

    def post_reconfigure_server(self, input_data):
        """
        This method reconfigures the existing server
        Args:
           input_data: JSON data to reconfigure the server

        Returns:
            response status

        Raises:
            None
        """
        return MMserverEndpoints.post_reconfigure_server(input_data, self.__do_http_post)

    def post_test_record(self, input_data):
        """Create a Radar Test record (suites + cases + result) on a build.

        Shows on the build's "Test" tab. See TestEndpoint for the payload.

        Returns:
            Response dict; on success the parsed body under 'response'
            carries TestRecordId.
        """
        return TestEndpoint.post_test_record(input_data, self.__do_http_post)

    def post_interop_test_record(self, input_data):
        """Create a Radar InterOp test record on a build (validation reporting).

        Args:
            input_data: dict with keys BuildRecordID, TestType, Platform,
                Architecture, URL, Suites.

        Returns:
            Response dict; on success the parsed body under 'response' carries
            InterOpTestRecordId (used in the follow-up result calls).

        Raises:
            None
        """
        return InterOpEndpoint.post_interop_test_record(input_data, self.__do_http_post)

    def post_interop_test_suite_result(self, input_data):
        """Set the pass/fail counts and result for one suite in a test record.

        Args:
            input_data: dict with keys TestRecordId, TestSuiteName, Passed,
                Failed, Result.

        Returns:
            Response dict (204 No Content on success).

        Raises:
            None
        """
        return InterOpEndpoint.post_interop_test_suite_result(input_data, self.__do_http_post)

    def post_interop_test_record_result(self, input_data):
        """Set the overall verdict for a Radar InterOp test record.

        Args:
            input_data: dict with keys TestRecordID and TestResult
                (one of Passed, Failed, Pending).

        Returns:
            Response dict (204 No Content on success).

        Raises:
            None
        """
        return InterOpEndpoint.post_interop_test_record_result(input_data, self.__do_http_post)

    def __do_http_get(self, url, params=None):
        Log.info("-- __do_http_get() --")
        return self.__do_http_request('get', url, params=params)

    def __do_http_post(self, url, params=None, json=None):
        Log.info("-- __do_http_post() --")
        return self.__do_http_request('post', url, params=params, json=json)

    def __do_http_request(self, method, url, params=None, json=None):
        Log.info("-- __do_http_request() --")

        headers = {'content-type': 'application/json',
                   'Authorization': 'Bearer ' + self.get_token()}

        if method == 'get':
            response = self.get_http_connection().get(url, params=params, headers=headers)
        elif method == 'post':
            response = self.get_http_connection().post(
                url=url, params=params, headers=headers, json=json)
        else:
            Log.error("Unknown HTTP method " + str(method) + " requested.")
            return 1

        if not isinstance(response, Response):
            Log.error("Error while requesting the web call.")
            return 1

        status_code = response.status_code
        if status_code != 404 and status_code != 200:
            return {'status_code': status_code, 'status': False, 'response': response.text}
        json = JsonOperation.get_json(response.text)
        # This is temporary change, it will be reverted after Jenkins MM Testing
        if isinstance(json, ProtetoException):
            return_dict = {
                'status_code': status_code,
                'response': response.text,
                'status': True
            }
            return return_dict

        if status_code == 404:
            return_dict = {
                'status_code': 404,
                'response': json,
                'status': False
            }
        else:
            return_dict = {
                'status_code': 200,
                'response': json,
                'status': True
            }
        return return_dict

    def close(self):
        """
        Function to close the connection with the CDA ePortal API endpoint
        Returns:
            None
        """
        try:
            self.get_http_connection().close()
        except Exception as err:
            Log.error("Exception while closing CDA ePortal API. {}".format(err))

    def __del__(self):
        """
        destructor method, this is called when an object is garbage collected.
        Returns:
            None
        """
        if self.get_http_connection().is_active() is True:
            self.get_http_connection().close()
