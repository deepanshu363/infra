__copyright__ = "Copyright 2022, Trellix"
__author__ = "Shravan.bommu@trellix.com"

from utils.logger import Log
from utils.proteto_exception import ProtetoException
from lib.cda.bls.config import *
from utils.http_connection import HttpConnection
from utils.json_operation import JsonOperation
from lib.cda.bls.end_points import BLSEndPoints

from requests import Response


class BLSApi:
    """
    BLSApi class is interface BLSEndPoints and test scripts.
    """

    def __init__(self):
        Log.info("-- BLSApi() --", )
        self.__http_connection = HttpConnection(endpoint=bls_url)

    def get_http_connection(self):
        return self.__http_connection

    def get_projects(self):
        return BLSEndPoints.get_projects(self.__do_http_get)

    def get_project_by_name(self, project_name):
        return BLSEndPoints.get_project_by_name(project_name, self.__do_http_get)

    def get_builds(self,  project_name=None, num=None, attr_version=None, promo_state=None):
        return BLSEndPoints.get_builds(self.__do_http_get, project_name=project_name, num=num,
                                       attr_version=attr_version, promo_state=promo_state)

    def get_versions_by_project_name(self, project_id):
        return BLSEndPoints.get_versions_by_project_name(project_id, self.__do_http_get)

    def get_latest_version(self, project_name=None):
        return BLSEndPoints.get_latest_version(self.__do_http_get, project_name=project_name)

    def __do_http_get(self, url, params=None, headers=None):
        Log.info("-- __do_http_get() --")
        return self.__do_http_request('get', url, params=params, headers=headers)

    def __do_http_post(self, url, params=None, headers=None, json=None):
        Log.info("-- __do_http_post() --")
        return self.__do_http_request('post', url, params=params, headers=headers, json=json)

    def __do_http_request(self, method, url, params=None, headers=None, json=None):
        Log.info("-- __do_http_request() --")
        try:
            if method == 'get':
                response = self.get_http_connection().get(url, params=params, headers=headers, verify_ssl=False)
            elif method == 'post':
                response = self.get_http_connection().post(url=url, params=params, headers=headers, json=json)
            else:
                Log.error("Unknown HTTP method " + str(method) + " requested.")
                return ProtetoException("Unknown HTTP method " + str(method) + " requested.")

            if not isinstance(response, Response):
                Log.error("Error while requesting the web call.")
                return ProtetoException("Error while requesting the web call.")
        except Exception as err:
            Log.error("Error while make http request " + str(err))
            return ProtetoException("Error while make http request " + str(err))

        status_code = response.status_code
        if status_code != 404 and status_code != 200:
            return {'status_code': response.status_code, 'status': False, 'response': response.text}

        json = JsonOperation.get_json(response.text)

        if isinstance(json, ProtetoException):
            json = response.text

        if json is None:
            return {'status_code': response.status_code, 'status': None, 'response': response.text}

        if not isinstance(json, (dict, list, str, bool)):
            Log.error("Could not convert response to JSON.")
            return ProtetoException("response text Could not convert response to JSON.")
        if status_code == 404:
            return_dict = {
                'status_code': 404,
                'response': json,
                'status': False
            }
        elif not json:
            return_dict = {
                'status_code': 200,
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
        Function that can be used to close the active http connection
        Returns:
             None
        """
        try:
            self.get_http_connection().close()
        except Exception as err:
            Log.error('Exception while closing AASDK Session. {0)'.format(err))

    def __del__(self):
        """
        destructor method, this is called when an object is garbage collected.
        Returns:
            None
        """
        self.close()
