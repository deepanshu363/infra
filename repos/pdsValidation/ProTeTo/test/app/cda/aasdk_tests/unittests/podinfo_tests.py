__copyright__ = "Copyright 2020, McAfee"
__author__ = "shravan_bommu@mcafee.com"

import sys
import unittest
from utils.logger import Log
from lib.cda.aasdk_api.services import AASDKApi
from test.app.cda.aasdk_tests.unittests.test_data import *


class AASDKPODInfoTests(unittest.TestCase):
    POD_NUM = None

    def tearDown(self):
        Log.info("-- tearDown() --")
        self.aasdkapiobj.close()

    def test_get_servers(self):
        Log.info("-- test_get_servers() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_servers()
        server_list = resp.get('response')
        for server in server_list:
            Log.info(str(server))
            assert(server.get('osType') == 'WINDOWS')
            assert(server.get('domain') == 'cda.bea.lab')

    def test_get_clients(self):
        Log.info("-- test_get_clients() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_clients()
        client_list = resp.get('response')
        for client in client_list:
            Log.info(str(client))
            assert(client.get('osType') == 'WINDOWS')
            assert(client.get('domain') == 'cda.bea.lab')

    def test_get_epo_urls(self):
        Log.info("-- test_get_epo_urls() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_epo_urls()
        epo_details = resp.get('response')
        assert (epo_details[0].get('password') == 'mcst')
        assert (epo_details[0].get('roleType') == 'EPO')
        assert (epo_details[0].get('username') == 'admin')
        epo_url = epo_details[0].get('url')
        epo_url = epo_url[14:]
        assert (epo_url == '.cda.bea.lab:8443')

    def test_get_epo_details(self):
        Log.info("-- test_get_epo_details() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_epo_details()
        epo_details = resp.get('response')
        assert (epo_details[0].get('password') == 'mcst')
        assert (epo_details[0].get('roleType') == 'EPO')
        assert (epo_details[0].get('username') == 'admin')
        epo_url = epo_details[0].get('url')
        epo_url = epo_url[14:]
        assert (epo_url == '.cda.bea.lab:8443')

    def test_get_epo_prefix(self):
        Log.info("-- test_get_epo_prefix() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_epo_prefix()
        epo_details = resp.get('response')
        Log.info("epo_details:{}".format(epo_details))
        assert(epo_details == self.POD_NUM)

    def test_get_pod_config(self):
        Log.info("-- test_get_pod_config() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_pod_config()
        pod_config_details = resp.get('response')
        print(type(pod_config_details))
        Log.info("pod_config_details:{}".format(pod_config_details))

        for data in test_data_get_pod_config:
            assert(data in pod_config_details.keys())

    def test_get_pod_credentials(self):
        Log.info("-- test_get_pod_credentials() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_pod_credentials()
        pod_credentials = resp.get('response')
        Log.info("pod credentials:{}".format(pod_credentials))
        test_data_get_pod_credentials["ePO"]["url"]="https://{}EPO.cda.bea.lab:8443".format(self.POD_NUM)
        for machine in pod_credentials:
            data = test_data_get_pod_credentials.get(machine.get("description"))
            print(machine.get("includeRoot"))
            print(data.get("includeRoot"))
            assert(machine.get("rootUsername") == data.get("rootUsername"))
            assert(machine.get("password") == data.get("password"))
            assert(machine.get("domain") == data.get("domain"))
            assert(machine.get("description") == data.get("description"))
            assert(machine.get("username") == data.get("username"))
            assert(machine.get("includeRoot") == data.get("includeRoot"))
            assert(machine.get("url") == data.get("url"))
            assert(machine.get("hostname") == data.get("hostname"))
            assert(machine.get("rootPassword") == data.get("rootPassword"))

    def test_get_pod_number(self):
        Log.info("-- test_get_pod_number() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_pod_number()
        pod_number= resp.get('response')
        Log.info("pod info:{}".format(pod_number))
        assert(self.POD_NUM == pod_number)

    def test_lease_details(self):
        Log.info("-- test_lease_details() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_lease_details(mvepo=False)
        machines = resp.get('response').get("machines")
        Log.info(machines)
        for machine in machines:
            Log.info("role:{}".format(machine.get('role')))
            assert(machine.get('osType') == "WINDOWS")
            assert(machine.get('role') in ["EPO", "CONTROLLER", "DATABASE", "CLIENT"])

        resp = self.aasdkapiobj.get_lease_details(mvepo=True)
        machines = resp.get('response').get("machines")
        for machine in machines:
            Log.info("role:{}".format(machine.get('role')))
            assert (machine.get('osType') == "WINDOWS")
            assert (machine.get('role') in ["EPO", "CONTROLLER", "DATABASE", "CLIENT"])

        resp = self.aasdkapiobj.get_lease_details()
        machines = resp.get('response').get("machines")
        for machine in machines:
            Log.info("role:{}".format(machine.get('role')))
            assert (machine.get('osType') == "WINDOWS")
            assert (machine.get('role') in ["EPO", "CONTROLLER", "DATABASE", "CLIENT"])

    def test_get_machines(self):
        Log.info("-- test_get_machines() --")
        self.aasdkapiobj = AASDKApi(pod_num=self.POD_NUM)
        resp = self.aasdkapiobj.get_machines(mvepo=False)
        machines = resp.get('response')
        for machine in machines:
            Log.info("role:{}".format(machine.get('role')))
            assert (machine.get('osType') == "WINDOWS")
            assert (machine.get('role') in ["EPO", "CONTROLLER", "DATABASE", "CLIENT"])

        resp = self.aasdkapiobj.get_machines(mvepo=True)
        machines = resp.get('response')
        for machine in machines:
            Log.info("role:{}".format(machine.get('role')))
            assert (machine.get('osType') == "WINDOWS")
            assert (machine.get('role') in ["EPO", "CONTROLLER", "DATABASE", "CLIENT"])

        resp = self.aasdkapiobj.get_machines()
        machines = resp.get('response')
        for machine in machines:
            Log.info("role:{}".format(machine.get('role')))
            assert (machine.get('osType') == "WINDOWS")
            assert (machine.get('role') in ["EPO", "CONTROLLER", "DATABASE", "CLIENT"])


if __name__ == '__main__':

    if len(sys.argv) > 0:
        AASDKPODInfoTests.POD_NUM = sys.argv.pop()
    unittest.main()
