import unittest
from lib.cda.aasdk_api.fedramp_api import FedRampApi


class TestFedRampLib(unittest.TestCase):
    def test_harden_clients_end_point(self):
        self.fedramp_api_obj = FedRampApi(pod_num='05P')
        response = self.fedramp_api_obj.do_harden_clients()
        print(response)


if __name__ == '__main__':
    unittest.main()
