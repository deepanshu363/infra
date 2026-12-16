__copyright__ = "Copyright 2020, McAfee"
__author__ = "Shravan_bommu@mcafee.com"

from utils.logger import Log
from lib.cda.aasdk_api.config import set_promotion_state_url


class AASDKBuild:

    @staticmethod
    def set_promotion_state(http_get_method, product_name, product_version, promo_state):
        """
        "This method used to set promotion state in RADAR/ECM using AASDK '/v1/Build/SetPromotionState'"
        Args:
            http_get_method (function): HTTP GET request function
            product_name (str): Build Product name
            product_version (): Build product version
            promo_state (): promo state

        Returns:
            Response
        """
        Log.info("-- set_promotion_state() --")
        params = {"productName": product_name, "productVersion": product_version, "promoState": promo_state}
        response = http_get_method(url=set_promotion_state_url, params = params)
        return response
