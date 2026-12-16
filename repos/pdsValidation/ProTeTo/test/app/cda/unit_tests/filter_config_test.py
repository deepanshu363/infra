__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

import unittest

from input_config.filter_config_test_config import config_name, config_id, environment
from input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.portal.portal import CdaPortal
from utils.logger import Log


class FilterConfigTest(unittest.TestCase):

    def setUp(self):
        super(FilterConfigTest, self).setUp()
        credentials = CdaPortalCred.get_cred()
        self.cda_obj = CdaPortal(username=credentials[0], password=credentials[1], environment=environment)
        self.cda_obj.show_all_configs(True)

    def test_by_name(self):
        Log.info("Running test: Filter by Name")
        config_id = self.cda_obj.filter_config_name(config_name)
        Log.info("Config ID: " + str(config_id))

    def test_by_id(self):
        Log.info("Running test: Filter By ID")
        config_name = self.cda_obj.filter_config_id(config_id)
        Log.info("Config Name = " + str(config_name))

    def tearDown(self):
        self.cda_obj.show_all_configs(False)
        self.cda_obj.close()
        super(FilterConfigTest, self).tearDown()


if __name__ == '__main__':
    unittest.main()
