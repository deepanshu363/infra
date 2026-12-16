__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ecm.api.config import staging_url, production_url
from utils.http_connection import HttpConnection
from utils.proteto_exception import ProtetoException
from lib.ecm.api.endpoints.get_status import BTGetStatus
from lib.ecm.api.endpoints.bt_look_up import BTLookUp
from lib.ecm.api.endpoints.build_request_save import BuildRequestSave
from requests import Response


class EcmApi:
    """
    EcmApi Class representing the interface to ECM APIs. All features and functionality available in Ecm API will be
    represented as functions in this file or any other sub classes.
    """

    def __init__(self, username, password, environment="staging", url=None):
        """
        EcmApi constructor makes ECM API Http Connection ready for the use.
        Args:
            username (string): Username with which we should login to the portal
            password (string): Password of the user.
            environment (string): Environment in which test run, valid values are
                1. dnv
                2. Production
            url (string): Any custom url which should be tested. When url is provided, environment argument
                will not be considered.
        """
        Log.info("-- EcmApi() --")
        if url is not None:
            self.__endpoint = url
        elif environment.lower() == 'production':
            self.__endpoint = production_url
        else:
            self.__endpoint = staging_url
        self.__username = username
        self.__password = password
        self.__http_connection = HttpConnection(endpoint=self.get_endpoint())

    def get_endpoint(self):
        return self.__endpoint

    def get_username(self):
        return self.__username

    def get_password(self):
        return self.__password

    def get_http_connection(self):
        return self.__http_connection

    def services_bt_look_up(self, input_data):
        """
        Obtains the build details for the given parameters
        Args:
            input_data (dict): A dict with details to identify the build
                ProjectName: Name of the project for which status is being queried
                BuildVersion: Build version of the project
                BuildsCount: Number of builds to be displayed in the output
        Returns:
            A text format of containing build details also the status of the http function.
            For example:
            {
                Status: 200 -- Text: MASTERID=508600
                BUILDTYPE=BUILD
                PROJECT=Test-Proj-DNV_1
                VERSION=1.0.0
                LANGUAGE=English
                BUILDNUMBER=186
                CONFIGTYPE=Release
                RELEASETYPE=Main
                EXTRADATA=
                JOBCREATEDDATE=8/5/2020 11:51:27 AM
                CURRENTSTATUS=Build Passed
                CURRENTSTATUSTIME=8/5/2020 11:56:00 AM
                PROMOTIONSTATE=20
                MASTERSTATUS=1
                SOURCE_PATH=\\banfile1.corp.nai.org\DevECM_Delivery\Builds\Test-Proj-DNV_1\1.0.0.ver\Common\186.bld\Source
                OBJECT_PATH=\\banfile1.corp.nai.org\DevECM_Delivery\Builds\Test-Proj-DNV_1\1.0.0.ver\Common\186.bld\Object
                EXPIRED=
                PERMANENT_RETENTION=
                AUTOBVT=0
               }
        """
        Log.info("-- services_bt_look_up() --")
        return BTLookUp.bt_look_up(input_data, self.__do_http_get)

    def services_get_status(self, masterid):
        """
        Gets the status of the Job for the given Master ID.
        Args:
            masterid: A string representing job Master ID.
        Returns:
            A details of the build in the form of text.
            For example:
                MASTERID=1092243
                JOBTYPE=1
                PROJECT=Orb-MOVE-MP
                VERSION=4.8.1
                LANGUAGE=ENGLISH
                BUILDNUMBER=175
                PACKAGENUMBER=9
                CONFIGTYPE=Release
                RELEASETYPE=Main
                JOBCREATEDDATE=8/9/2020 9:58:26 PM
                JOBCREATORNAME=Build Server
                CURRENTSTATUS=Package Passed
                CURRENTSTATUSTIME=8/9/2020 10:02:33 PM
                PROMOTIONSTATE=20
        """
        Log.info("-- services_get_status() --")
        return BTGetStatus.bt_get_status(masterid, self.__do_http_get)

    def services_build_request_save(self, input_data):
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
        Log.info("-- services_build_request_save() --")
        return BuildRequestSave.build_request_save(input_data, self.__do_http_get)

    def __do_http_get(self, url, params=None, headers=None):
        Log.info("-- __do_http_get() --")
        return self.__do_http_request('get', url, params=params, headers=headers)

    def __do_http_post(self, url, params=None, headers=None, json=None):
        Log.info("-- __do_http_post() --")
        return self.__do_http_request('post', url, params=params, headers=headers, json=json)

    def __do_http_request(self, method, url, params=None, headers=None, json=None):
        Log.info("-- __do_http_request() --")
        if params is None:
            params = {'login': self.get_username(), 'pass': self.get_password()}
        else:
            params.update({'login': self.get_username(), 'pass': self.get_password()})
        if method == 'get':
            response = self.get_http_connection().get(url, params=params, headers=headers)
        elif method == 'post':
            response = self.get_http_connection().post(url=url, params=params, headers=headers, json=json)
        else:
            return ProtetoException("Unknown HTTP method " + str(method) + " requested.")

        if not isinstance(response, Response):
            return ProtetoException("Error while requesting the web call.")

        return response

    def __del__(self):
        """
        destructor method, this is called when an object is garbage collected.
        Returns:
            None
        """
        if self.get_http_connection().is_active() is True:
            self.get_http_connection().close()
