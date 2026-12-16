__copyright__ = "Copyright 2022, Trellix"
__author__ = "Shravan.bommu@trellix.com"

from utils.logger import Log
from lib.cda.bls.config import *
from utils.url_strings import UrlStringHandling


class BLSEndPoints:

    @staticmethod
    def get_projects(http_get_function):
        """
        get_projects used to get All projects in BLS
        Args:
            http_get_function (function):  HTTP get function

        Returns:
            response(dict): A dict with keys status, status_code and response_text(api response)
            Example api response: List of dicts with project details.
        """
        Log.info("-- get_projects() --")
        response = http_get_function(url=get_projects_url)
        return response

    @staticmethod
    def get_project_by_name(project_name, http_get_function):
        """
        Get Project details using project id
        Args:
            project_name (str): BLS project name Example:"EPO_Full"
            http_get_function (function):  HTTP get function

        Returns:
            response(dict): A dict with keys status, status_code and response_text(api response)
            Example api response:   {    "BlsProjectId": 28,    "BlsProjectName": "VSE",
                                "UnderSystem": "eCM BeavertonDbServer",    "Location": "ECM Package/VSE",
                    "Description": "VirusScan Enterprise"}
        """
        Log.info("-- get_project_by_name() --")
        get_project_by_name_url = UrlStringHandling.url_join(get_projects_url, str(project_name))
        response = http_get_function(url=get_project_by_name_url)
        return response

    @staticmethod
    def get_builds(http_get_function, project_name=None, num=None, attr_version=None,
                   promo_state=None):
        """
        Get Builds with specified parameter in the Args
        Args:
            http_get_function (function):  HTTP get function
            project_name (name):  BLS project id Example for "EPO_Full"
            num (int): number of builds
            attr_version (Target version): Example: "2.0.0"
            promo_state (int ): Example RTQA :100 , RTW:500
        Return:
            response(dict): A dict with keys status, status_code and response_text(api response)
            Example api response:List of dicts with build details
        """
        Log.info("-- get_builds() --")
        params = {}

        get_builds_url = get_builds_using_name.format(project_name)
        if num is not None:
            params.update(num=num)
        if attr_version is not None:
            params.update({"Attr.Version": attr_version})
        if promo_state is not None:
            params.update({"Attr.PromotionState": promo_state})

        response = http_get_function(url=get_builds_url, params=params)
        return response

    @staticmethod
    def get_versions_by_project_name(project_name, http_get_function):
        """
        Args:
            project_name (str): BLS project id Example:"EPO_Full"
            http_get_function (function):  HTTP get function

        Returns:
            response(dict): A dict with keys status, status_code and response_text(api response)
        """
        Log.info("-- get_versions_by_project_name() --")
        get_versions_url = get_versions_by_project_name.format(project_name)
        response = http_get_function(url=get_versions_url)
        return response

    @staticmethod
    def get_latest_version(http_get_function, project_name=None):
        """

        Args:
            http_get_function (function):  HTTP get function
            project_name: BLS project id Example: "EPO_Full".

        Returns:
            response(dict): A dict with keys status, status_code and response_text(api response)
        """
        Log.info("-- get_latest_version() --")
        get_versions_url = get_versions_by_project_name.format(project_name)
        response = http_get_function(url=get_versions_url)
        latest_version = response.get("response")[-1]
        response["response"] = latest_version
        return response
