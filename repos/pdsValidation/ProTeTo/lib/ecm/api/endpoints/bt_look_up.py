__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ecm.api.config import bt_look_up_url
from utils.url_strings import UrlStringHandling
from utils.json_operation import JsonOperation


class BTLookUp:

    @staticmethod
    def bt_look_up(input_data, http_get_function):
        """
        Obtains the build details
        Args:
            input_data (dict): A dict with details to identify the build
                ProjectName: Name of the project for which status is being queried
                BuildVersion: Build version of the project
                BuildsCount: Number of builds to be displayed in the output
            http_get_function (function): HTTP GET request function for bt look up URL API.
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
        Log.info("-- bt_look_up() --")
        response = http_get_function(bt_look_up_url, input_data)
        return response
