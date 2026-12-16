__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

import unittest

from input_config.delete_config_test_config import config_name, environment
from input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.portal.portal import CdaPortal
from utils.logger import Log


class DeleteConfigTest(unittest.TestCase):

    def test_delete_config(self):
        Log.info("Running test: Delete Config")
        credentials = CdaPortalCred.get_cred()
        cda_obj = CdaPortal(username=credentials[0], password=credentials[1], environment=environment)
        cda_obj.delete_config_by_name(config_name)
        cda_obj.close()


if __name__ == '__main__':
    unittest.main()
