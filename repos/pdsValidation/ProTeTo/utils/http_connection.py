__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

import requests
from requests_ntlm import HttpNtlmAuth
from requests.auth import HTTPBasicAuth

from utils.logger import Log


class HttpConnection:
    """
    Class that will host all operations related to HTTP requests. Python requests module will used here to call
    any HTTP Queries.
    """

    def __init__(self, endpoint, username=None, password=None, auth_type=None, timeout=120, proxy_dict=None):
        """
        A HTTP Session will be established once and the same session will be used to call all queries.
        Args:
            endpoint (string): The base address to which we need to connect.
            username (string): *Optional* username
            password (string): *Optional* password of the user
            auth_type (string): *Optional* type of authentication to be used like 'basic', 'ntlm' etc.
            timeout (int): *Default* is 120 seconds
            proxy_dict (dict): *Optional* proxy details to be used if any.
                E.g.: {'http': 'foo.bar:3128', 'http://host.name': 'foo.bar:4012'})
        """
        Log.info("-- HttpConnection() --")
        self.__endpoint = endpoint
        self.__username = username
        self.__password = password
        self.__timeout = timeout
        self.__auth_type = auth_type
        self.__session = requests.Session()
        if username is not None and password is not None:
            if auth_type and auth_type.lower() == 'ntlm':
                self.get_session().auth = HttpNtlmAuth(self.get_username(), self.get_password())
            else:
                self.get_session().auth = HTTPBasicAuth(self.get_username(), self.get_password())
        if proxy_dict is not None:
            self.get_session().proxies = proxy_dict

    def get_session(self):
        return self.__session

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def get_endpoint(self):
        return self.__endpoint

    def get_auth_type(self):
        return self.__auth_type

    def get(self, url, params=None, headers=None, debug_log=True, verify_ssl=True):
        """
        Function that will do HTTP GET and return the data
        Args:
            url (string): The url (excluding the base address) to which request has to be made
            params (dict): *Optional* dict with parameters that has to be sent along with the request.
            headers (dict): *Optional* dict with headers that has to be sent along with the request.
            debug_log (boolean): *Optional* parameter if the response should be logged or not. Defaults to *True*
            verify_ssl (boolean): *Optional* parameter to check for trusted certificate. Defaults to *False*

        Returns:
            Response object
        """
        Log.info("-- get() --")
        response = self.get_session().get(self.get_endpoint() + url, params=params, headers=headers, verify=verify_ssl,
                                          proxies=self.get_session().proxies)
        if debug_log:
            Log.debug("Status: " + str(response.status_code) + " -- Text: " + response.text)
        return response

    def post(self, url, params=None, headers=None, json=None, data=None):
        """
        Function that will do HTTP POST and return the data
        Args:
            url (string): The url (excluding the base address) to which request has to be made
            params (dict): *Optional* dict with parameters that has to be sent along with the request url.
            headers (dict): *Optional* dict with headers that has to be sent along with the request.
            json (dict): *Optional* json dict that has to be sent along with the request.
            data (dict): Data to be send in the body of the request
        Returns:
            Response object
        """
        Log.info("-- post() --")
        response = self.get_session().post(self.get_endpoint() + url, params=params, headers=headers,
                                           json=json, data=data, proxies=self.get_session().proxies)
        Log.debug("Status: " + str(response.status_code) + " -- Text: " + response.text)
        return response

    def put(self, url, params, headers=None):
        """
        Function that will do HTTP PUT and return the data
        Args:
            url (string): The url (excluding the base address) to which request has to be made
            params (dict): *Optional* dict with parameters that has to be sent along with the request.
            headers (dict): *Optional* dict with headers that has to be sent along with the request.

        Returns:
            Response object
        """
        Log.info("-- put() --")
        response = self.get_session().put(self.get_endpoint() + url, data=params, headers=headers,
                                          proxies=self.get_session().proxies)
        Log.debug("Status: " + str(response.status_code) + " -- Text: " + response.text)
        return response

    def delete(self, url, headers=None):
        """
        Function that will do HTTP DELETE and return the data
        Args:
            url (string): The url (excluding the base address) to which request has to be made
            headers (dict): *Optional* dict with headers that has to be sent along with the request.

        Returns:
            Response object
        """
        Log.info("-- delete() --")
        response = self.get_session().delete(self.get_endpoint() + url, headers=headers,
                                             proxies=self.get_session().proxies)
        Log.debug("Status: " + str(response.status_code) + " -- Text: " + response.text)
        return response

    def close(self):
        Log.info("close")
        self.get_session().close()

    def is_active(self):
        Log.info("is_active")
        if len(self.get_session().cookies) >= 1:
            return True
        Log.info("There is no sessions opened")
        return False

    def set_trust_environment(self, state):
        Log.info("set_trust_environment")
        self.get_session().trust_env = state
