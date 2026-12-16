__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravan.bommu@trellix.com"

from utils.logger import Log
from lib.cda.api.config import is_shareable_url
from utils.json_operation import JsonOperation
from utils.proteto_exception import ProtetoException


class IsShareable:

    @staticmethod
    def is_shareable(config_id, shareable, http_post_function):
        """
        Calls isShareable API
        Args:
            config_id (str, int): Config_id
            shareable: 'true', 'false'
            http_post_function (function): HTTP POST request function for isShareable URL API.

        Returns:
            return_dict (dict): A dict with response from the is_shareable CDA API.
        """

        Log.info("-- is_shareable() --")
        if shareable not in ['true', 'false'] and config_id is not None:
            return ProtetoException("config_id or shareable inputs are incorrect")

        return http_post_function(url=is_shareable_url.format(config_id, shareable))

