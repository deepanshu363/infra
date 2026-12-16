__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"


from requests import Response

from utils.logger import Log
from utils.proteto_exception import ProtetoException
from lib.cda.nra.config import *
from utils.http_connection import HttpConnection
from lib.cda.nra.end_points.remoting import Remoting
from utils.json_operation import JsonOperation


class NRAApi:

    def __init__(self, ip):
        Log.info("-- NRAApi() --", )
        self.__endpoint = nra_url.format(ip)
        self.__http_connection = HttpConnection(endpoint=self.get_endpoint())

    def get_endpoint(self):
        return self.__endpoint

    def get_http_connection(self):
        return self.__http_connection

    def get_status_of_async_call(self, pid, start_time):
        Log.info("-- get_status_of_async_call() --")
        return Remoting.get_status_of_async_call(pid, start_time, self.__do_http_get)

    def downloading_a_file(self, filename):
        Log.info("-- downloading_a_file() --")
        return Remoting.downloading_a_file(filename, self.__do_http_get)

    def nra_sync_execute(self, request_input=None):
        Log.info("-- nra_sync_execute() --")
        return Remoting.nra_sync_execute(request_input, self.__do_http_post)

    def nra_async_execute(self, request_input=None):
        Log.info("-- nra_async_execute() --")
        return Remoting.nra_async_execute(request_input, self.__do_http_post)

    def __do_http_get(self, url, params=None, headers=None):
        Log.info("-- __do_http_get() --")
        return self.__do_http_request('get', url, params=params, headers=headers)

    def __do_http_post(self, url, params=None, headers=None, json=None, data=None):
        Log.info("-- __do_http_post() --")
        return self.__do_http_request('post', url, params=params, headers=headers, json=json, data=data)

    def __do_http_request(self, method, url, params=None, headers=None, json=None, data=None):
        Log.info("-- __do_http_request() --")
        if method == 'get':
            response = self.get_http_connection().get(url, params=params, headers=headers)
        elif method == 'post':
            response = self.get_http_connection().post(url=url, params=params, headers=headers, json=json, data=data)
        else:
            Log.error("Unknown HTTP method " + str(method) + " requested.")
            return 1

        if not isinstance(response, Response):
            Log.error("Error while requesting the web call.")
            return 1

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

    def __del__(self):
        """
        destructor method, this is called when an object is garbage collected.
        Returns:
            None
        """
        if self.get_http_connection().is_active() is True:
            self.get_http_connection().close()
