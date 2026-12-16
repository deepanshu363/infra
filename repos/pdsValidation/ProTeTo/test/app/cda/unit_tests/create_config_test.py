__copyright__ = "Copyright 2020, McAfee"
__author__ = "balu_thomas@mcafee.com"

import unittest

from test.app.cda.unit_tests.input_config.create_config_test_config import input_data, environment
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from lib.cda.portal.portal import CdaPortal
from utils.logger import Log
from utils.proteto_exception import ProtetoException


class CreateConfigTest(unittest.TestCase):

    def test(self):
        Log.info("Running the Test.")
        credentials = CdaPortalCred.get_cred()
        cda_obj = CdaPortal(username=credentials[0], password=credentials[1], environment=environment)
        config_id = cda_obj.create_config(input_data)
        cda_obj.close()
        if isinstance(config_id, ProtetoException):
            Log.error("Creation of Config Failed")
        else:
            Log.info("Config ID: " + config_id)


if __name__ == '__main__':
    unittest.main()
