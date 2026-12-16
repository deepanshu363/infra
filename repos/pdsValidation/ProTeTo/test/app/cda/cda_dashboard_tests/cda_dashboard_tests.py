__copyright__ = "Copyright 2023, Trellix"
__author__ = "shravan.bommu@trellix.com"

import unittest
import re

from datetime import datetime

from lib.cda.portal.dashboard import CdaDashboard
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred
from test.get_creds_cda_admin_db import get_cda_admin_and_db_read_only_creds
from test.app.cda.cda_dashboard_tests.config import *
from utils.proteto_exception import ProtetoException


class CDADashboardTests(unittest.TestCase):

    def setUp(self):
        self.username, self.password = CdaPortalCred.get_cred()
        self.admin_username, self.admin_password = get_cda_admin_and_db_read_only_creds.get_jms_admin_cred()

    def test_create_basic_config(self):
        base_config_for_test.update({'config_name': base_config_for_test['config_name'] +
                                                    CDADashboardTests.__get_name_string()})
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        response = self.dashboard.create_config(input_dict=base_config_for_test)
        self.dashboard.clear_filter_name()
        self.dashboard.close()
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.password)
        response = self.dashboard.filter_config_id(response)
        print(response)
        assert response == base_config_for_test['config_name']

    def test_edit_config(self):
        base_config_for_test.update({'config_name': base_config_for_test['config_name'] +
                                                    CDADashboardTests.__get_name_string()})
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        response = self.dashboard.create_config(input_dict=base_config_for_test)
        self.dashboard.clear_filter_name()
        self.dashboard.close()
        base_config_for_test['config_id'] = response
        base_config_for_test['machines_to_add'] = {"Win 10-19H2 x86": {"count": 1}}
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        response = self.dashboard.edit_config(input_dict=base_config_for_test)
        assert response == base_config_for_test['config_id']


################################################ These Are commented ###############################################
    # def test_pod_num_filter(self):
    #     response = self.dashboard.filter_pod_num("AB9")
    #     assert response.config_name == "Mvision ePO soak test"

    # def test_delete_pod(self):
    #     self.dashboard = CdaDashboard(username=self.username, password=self.password)
    #     response = self.dashboard.delete_pod(pod_num="A2W", config_name="Dynamic Endpoint 1.2.0 (Development)")
    #     assert response == 0
################################################ These Are commented ###############################################

    def test_duplicate_template(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs()
        new_config_name = template_for_duplicate_test + CDADashboardTests.__get_name_string()
        response = self.dashboard.duplicate_config_by_name(template_for_duplicate_test, new_config_name,
                                                           is_template=True)
        if isinstance(response, ProtetoException):
            assert False
        else:
            assert True

    def test_duplicate_config(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs()
        new_config_name = config_for_duplicate_test + CDADashboardTests.__get_name_string()
        response = self.dashboard.duplicate_config_by_name(config_for_duplicate_test, new_config_name)
        if isinstance(response, ProtetoException):
            assert False
        else:
            assert True

    def test_all_users_configs(self):
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        response = self.dashboard.show_all_configs(enable=True)
        assert response is True

    def test_all_users_configs_disable(self):
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.show_all_configs(enable=False)
        assert response is False

    def test_include_templates(self):
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        response = self.dashboard.show_templates(enable=True)
        assert response is True

    def test_include_templates_disable(self):
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        self.dashboard.show_templates(enable=True)
        response = self.dashboard.show_templates(enable=False)
        assert response is False

    def test_all_users_pod(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        response = self.dashboard.show_all_users_pods(enable=True)
        assert response is True

    def test_all_users_pod_disable(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_users_pods(enable=True)
        response = self.dashboard.show_all_users_pods(enable=False)
        assert response is False

    def test_all_token_shared_configs(self):
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        response = self.dashboard.show_include_token_shared_configs(enable=True)
        assert response is True

    def test_all_token_shared_configs_disable(self):
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        self.dashboard.show_include_token_shared_configs(enable=True)
        response = self.dashboard.show_include_token_shared_configs(enable=False)
        assert response is False

    def test_include_shared_automations(self):
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        response = self.dashboard.show_include_shared_automations(enable=True)
        assert response is True

    def test_include_shared_automations_disable(self):
        self.dashboard = CdaDashboard(username=self.username, password=self.password)
        self.dashboard.show_include_shared_automations(enable=True)
        response = self.dashboard.show_include_shared_automations(enable=False)
        assert response is False

    def test_all_users_automations(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        response = self.dashboard.show_all_users_automations(enable=True)
        assert response is True

    def test_all_users_automations_disable(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)

        self.dashboard.show_all_users_automations(enable=True)
        response = self.dashboard.show_all_users_automations(enable=False)
        assert response is False

    def test_lease_config_with_config_name(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.lease_config(config_name="Controller Only - Shravan")
        assert response == 0

    def test_lease_config_with_config_id(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.lease_config(config_id=25333)
        assert response == 0

    def test_lease_config_with_config_id_and_config_name(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.lease_config(config_name="Controller Only - Shravan", config_id=25333)
        assert response == 0

    def test_lease_config_with_wrong_config_id(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.lease_config(config_name="Controller Only - Shravan", config_id=25332)
        assert isinstance(response, ProtetoException)

    def test_lease_config_with_wrong_config_name(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.lease_config(config_name="Controller Only - Wrong", config_id=25333)
        assert isinstance(response, ProtetoException)

    def test_lease_config_with_none(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.lease_config()
        assert isinstance(response, ProtetoException)

    def test_test_run_with_config_name(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.test_run(config_name="Controller Only - Shravan")
        assert response == 0

    def test_test_run_with_config_id(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.test_run(config_id=25333)
        assert response == 0

    def test_test_run_with_config_id_and_config_name(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.test_run(config_name="Controller Only - Shravan", config_id=25333)
        assert response == 0

    def test_test_run_with_wrong_config_id(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.test_run(config_name="Controller Only - Shravan", config_id=25332)
        assert isinstance(response, ProtetoException)

    def test_test_run_with_wrong_config_name(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.test_run(config_name="Controller Only - Wrong", config_id=25333)
        assert isinstance(response, ProtetoException)

    def test_test_run_with_none(self):
        self.dashboard = CdaDashboard(username=self.admin_username, password=self.admin_password)
        self.dashboard.show_all_configs(enable=True)
        response = self.dashboard.test_run()
        assert isinstance(response, ProtetoException)

    def tearDown(self):
        self.dashboard.close()

    @staticmethod
    def __get_name_string():
        return '_'.join(re.sub(r'[-\s:.]+', '_', str(datetime.now())).split('_')[:-1])


if __name__ == '__main__':
    unittest.main()
