__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ecm.api.config import bt_get_status_url
from utils.url_strings import UrlStringHandling


class BTGetStatus:

    @staticmethod
    def bt_get_status(masterid, http_get_function):
        """
        Gets the status of the Job for the given Master ID.
        Args:
            masterid: A string representing job Master ID.
            http_get_function: HTTP GET request function for btgetstatus URL API.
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
        Log.info("-- bt_get_status() --")
        param = {"MasterID": masterid}
        response_txt = http_get_function(bt_get_status_url, param)
        return response_txt
