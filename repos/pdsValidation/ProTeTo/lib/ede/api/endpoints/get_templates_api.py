__copyright__ = "Copyright 2020, McAfee"
__author__ = "Abhi_SRam@McAfee.com"

from utils.logger import Log
from lib.ede.api.config import get_templates


class GetTemplates:

    @staticmethod
    def get_templates_api(http_get_function):
        """
        Obtains the available templates.
        Args:
            http_get_function (function): HTTP GET request function for getting available templates.
        Returns:
            It return a list of available templates in the EDE
            For example:
            ["384","387","390","393"]
        """
        Log.info("-- available_keys_api() --")
        response_txt = http_get_function(get_templates, ssl_verify=False)
        return response_txt
