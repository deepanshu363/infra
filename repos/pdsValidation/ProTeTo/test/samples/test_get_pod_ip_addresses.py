import unittest
from lib.cda.api.services import CdaApi
from test.app.cda.unit_tests.input_config.cda_portal_cda_viewer import CdaPortalCred


class TestGetIPAddresses(unittest.TestCase):

    def test_get_ip_add(self):
        job_id = "6d9f68e3-88d6-4c9b-8ccf-9b8eac5133be"
        self.username, self.password = CdaPortalCred.get_cred()
        self.cda_api_obj = CdaApi(self.username, self.password)
        print(self.cda_api_obj.get_ip_addresses(job_id, include_ctrl=True))
        print(self.cda_api_obj.get_pod_machines_info(job_id))

if __name__ == '__main__':
    unittest.main()
