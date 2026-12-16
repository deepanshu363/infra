import unittest
from nose.tools import *
from utils.logger import Log
from utils.test_result import TestResults
from utils.proteto_exception import ProtetoException
from lib.cda.portal.portal import CdaPortal
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from test.app.cda.samples.cda_ui_tests.config import create_config, edit_config


class CDATestUI(unittest.TestCase):

    def setUp(self):
        Log.info("-- setUp() --")
        self.result_object = TestResults(test_suite_name='CDA UI Test')

    def test(self):
        Log.info("-- test_create_config() --")
        create_test_case = self.result_object.add_test_case('CDA Create Config Test')
        username, password = CdaPortalCred.get_cred()
        username, password = "XXXXXX", "XXXXXXXXXX"
        portal = CdaPortal(username, password, check_browser=False)
        portal.get_browser().refresh()
        new_config = portal.create_config(create_config)
        Log.info("new_config:{}".format(new_config))
        portal.close()
        if isinstance(new_config, ProtetoException) or new_config == 0:
            self.result_object.update_test_case_status(create_test_case, 'Fail')
            self.result_object.set_test_suite_status('Fail')
            self.result_object.save_test_results()
            exit(1)
        else:
            Log.info("New Config:{}".format(new_config))
            self.result_object.update_test_case_status(create_test_case, 'Pass')

        Log.info("-- test_edit_config() --")
        edit_test_case = self.result_object.add_test_case('CDA Edit Config Test')
        edit_config.update({"config_id": str(new_config)})
        Log.info("edit_config:{}".format(edit_config))
        portal = CdaPortal(username, password, check_browser=False)
        portal.get_browser().refresh()
        return_value = portal.edit_config(edit_config)
        portal.close()
        if isinstance(return_value, ProtetoException):
            self.result_object.update_test_case_status(edit_test_case, 'Fail')
            self.result_object.set_test_suite_status('Fail')
            self.result_object.save_test_results()
            exit(1)
        else:
            self.result_object.update_test_case_status(edit_test_case, 'Pass')

        Log.info("-- test_delete_config() --")
        delete_test_case = self.result_object.add_test_case('CDA Delete Config Test')
        portal = CdaPortal(username, password, check_browser=False)
        portal.get_browser().refresh()
        return_value = portal.delete_config_by_name(edit_config["config_name"])
        portal.close()
        if isinstance(return_value, ProtetoException) or return_value != 0:
            self.result_object.update_test_case_status(delete_test_case, 'Fail')
            self.result_object.set_test_suite_status('Fail')
            self.result_object.save_test_results()
            exit(1)
        else:
            self.result_object.update_test_case_status(delete_test_case, 'Pass')
            self.result_object.set_test_suite_status('Pass')
            self.result_object.save_test_results()
            return 0


if __name__ == '__main__':
    unittest.main()
